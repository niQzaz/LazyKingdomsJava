package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;

/** Single authoritative 30 Hz simulation. Visual events never cause damage. */
public final class BattleSimulation {
    public static final int TICKS_PER_SECOND=30, MAX_ACTIVE=80;
    public record EnemyView(long id,EnemyType type,double distance,double hp,boolean burning) {}
    public record Shot(double fromX,double fromY,double toX,double toY,DefenderType type,int ticks) {}
    public record Snapshot(int wave,int waveCount,int heart,int kills,int leaks,int remaining,int tick,
                           List<EnemyView> enemies,List<Shot> shots) {}
    private static final class Enemy {
        final long id; final EnemyType type;
        double distance,hp,burnDamage;int burnTicks;
        Enemy(long id,EnemyType type) {this.id=id;this.type=type;hp=type.hp;}
    }
    private final PreparationBoard board;
    private final List<List<WaveCatalog.Spawn>> waves;
    private final List<Integer> manaRewards;
    private final List<Enemy> enemies=new ArrayList<>();
    private final List<Shot> shots=new ArrayList<>();
    private final Map<Long,Integer> cooldowns=new HashMap<>();
    private int heart,wave,tick,spawnIndex,kills,leaks;
    private long nextId=1;
    private double accumulator;
    public BattleSimulation(PreparationBoard board,int heart,List<WaveCatalog.Wave> waves) {
        if(heart<1||waves.isEmpty()) throw new IllegalArgumentException("Invalid battle");
        this.board=board;this.heart=heart;this.waves=waves.stream().map(WaveCatalog.Wave::schedule).toList();
        manaRewards=waves.stream().map(WaveCatalog.Wave::manaReward).toList();
    }
    public Phase phase() {return board.snapshot().phase();}
    public boolean start() {
        if(wave>=waves.size()||!board.beginWave()) return false;
        wave++;tick=spawnIndex=0;cooldowns.clear();shots.clear();accumulator=0;return true;
    }
    public void pause() {if(phase()==Phase.RUNNING){board.pause();accumulator=0;}}
    public void resume() {if(phase()==Phase.PAUSED){board.resume();accumulator=0;}}
    public void advance(double seconds,int speed) {
        if(phase()!=Phase.RUNNING||!Double.isFinite(seconds)||seconds<0||(speed!=1&&speed!=2)) return;
        accumulator+=Math.min(.25,seconds)*speed*TICKS_PER_SECOND;
        while(accumulator>=1-1e-9&&phase()==Phase.RUNNING) {accumulator=Math.max(0,accumulator-1);step();}
    }
    public Snapshot snapshot() {
        int remaining=wave==0?waves.get(0).size():waves.get(wave-1).size()-spawnIndex+enemies.size();
        return new Snapshot(wave,waves.size(),heart,kills,leaks,remaining,tick,
                enemies.stream().map(e->new EnemyView(e.id,e.type,e.distance,Math.max(0,e.hp),e.burnTicks>0)).toList(),List.copyOf(shots));
    }
    public int nextWaveSize() {return wave<waves.size()?waves.get(wave).size():0;}
    public List<EnemyType> nextWaveTypes() {return wave<waves.size()?waves.get(wave).stream().map(WaveCatalog.Spawn::type).distinct().toList():List.of();}
    public void step() {
        if(phase()!=Phase.RUNNING) return;
        shots.replaceAll(s->new Shot(s.fromX,s.fromY,s.toX,s.toY,s.type,s.ticks-1));
        shots.removeIf(s->s.ticks<=0);
        var schedule=waves.get(wave-1);
        while(spawnIndex<schedule.size()&&schedule.get(spawnIndex).tick()<=tick&&enemies.size()<MAX_ACTIVE)
            enemies.add(new Enemy(nextId++,schedule.get(spawnIndex++).type()));
        for (var it=enemies.iterator();it.hasNext();) {
            var e=it.next();e.distance+=e.type.speed/TICKS_PER_SECOND;
            if(e.distance>=board.grid().routeLength()) {heart=Math.max(0,heart-e.type.heartDamage);leaks++;it.remove();if(heart==0) break;}
        }
        if(heart==0){board.endBattle(false);return;}
        for(var e:enemies) if(e.burnTicks>0){e.hp-=e.burnDamage;e.burnTicks--;}
        reap();
        var units=board.snapshot().units();
        for(var u:units) {
            if(u.type().flower()) continue;
            int cooldown=cooldowns.getOrDefault(u.id(),0);
            if(cooldown>0) {cooldown--;cooldowns.put(u.id(),cooldown);if(cooldown>0)continue;}
            double x=u.cell().col()+.5,y=u.cell().row()+.5;
            Enemy target=enemies.stream().filter(e->e.hp>0&&distance(e,x,y)<=u.type().radius())
                    .min(Comparator.<Enemy>comparingDouble(e->-e.distance).thenComparingLong(e->e.id)).orElse(null);
            if(target==null) continue;
            boolean fire=u.type()==DefenderType.FIRE_SLIME;
            double damage=fire?24:15;
            cooldowns.put(u.id(),fire?30:25);
            var position=board.grid().positionAt(target.distance);
            shots.add(new Shot(x,y,position.col(),position.row(),u.type(),6));
            target.hp-=damage;
            boolean paired=units.stream().anyMatch(f->f.type()==(fire?DefenderType.NATURE_FLOWER:DefenderType.ELECTRIC_FLOWER)
                    &&Math.abs(f.cell().col()-u.cell().col())<=1&&Math.abs(f.cell().row()-u.cell().row())<=1);
            if(paired&&fire&&target.hp>0) {
                target.burnTicks=target.type==EnemyType.SPECIALIST?45:90;target.burnDamage=damage*.35/TICKS_PER_SECOND;
            } else if(paired&&!fire) {
                enemies.stream().filter(e->e!=target&&e.hp>0&&distance(e,position.col(),position.row())<=2)
                    .sorted(Comparator.<Enemy>comparingDouble(e->distance(e,position.col(),position.row())).thenComparingLong(e->e.id))
                    .limit(2).forEach(e->{e.hp-=damage*.5;var p=board.grid().positionAt(e.distance);shots.add(new Shot(position.col(),position.row(),p.col(),p.row(),u.type(),6));});
            }
            reap();
        }
        tick++;
        if(spawnIndex==schedule.size()&&enemies.isEmpty()) {
            shots.clear();
            if(wave==waves.size())board.endBattle(true);else board.finishNonFinalWave(manaRewards.get(wave-1));
        }
    }
    private double distance(Enemy e,double x,double y) {
        Grid.RoutePoint p=board.grid().positionAt(e.distance);
        return Math.hypot(x-p.col(),y-p.row());
    }
    private void reap() {for(var it=enemies.iterator();it.hasNext();)if(it.next().hp<=0){kills++;it.remove();}}
}
