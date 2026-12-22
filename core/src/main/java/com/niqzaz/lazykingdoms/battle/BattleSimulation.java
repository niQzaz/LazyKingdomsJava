package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import static com.niqzaz.lazykingdoms.battle.Synergies.Effect;

/** Deterministic 30 Hz simulation; primary and bounded secondary hits never recurse. */
public final class BattleSimulation {
    public static final int TICKS_PER_SECOND=30, MAX_ACTIVE=80;
    public record EnemyView(long id,EnemyType type,double distance,double hp,double maxHp,boolean burning) {}
    public record Shot(double fromX,double fromY,double toX,double toY,DefenderType type,int ticks) {}
    public record Pulse(Effect effect,double col,double row,int ticks) {}
    public record Snapshot(int wave,int waveCount,int heart,int kills,int leaks,int remaining,int tick,
                           List<EnemyView> enemies,List<Shot> shots,List<Pulse> pulses,
                           Map<Effect,Integer> effects,int pendingGold,int rewardGold,int healedThisWave) {}
    private static final class Enemy {
        final long id; final EnemyType type; final double maxHp;
        double distance,hp,burnDamage;int burnTicks;
        Enemy(long id,EnemyType type,double multiplier) {this.id=id;this.type=type;hp=maxHp=type.hp*multiplier;}
    }
    private final PreparationBoard board;
    private final int maxHeart;
    private final WaveSource waves;
    private WaveCatalog.Wave cachedNext;
    private int cachedIndex=-1;
    private List<WaveCatalog.Spawn> schedule=List.of();
    private int manaReward,clearedWaves;
    private double multiplier=1;
    private final Synergies synergies;
    private final Random rng;
    private final Map<DefenderType,Integer> ranks;
    private final List<Enemy> enemies=new ArrayList<>();
    private final List<Shot> shots=new ArrayList<>();
    private final List<Pulse> pulses=new ArrayList<>();
    private final Map<Long,Integer> cooldowns=new HashMap<>();
    private final EnumMap<Effect,Integer> effects=new EnumMap<>(Effect.class);
    private Map<Long,Synergies.Link> links=Map.of();
    private int heart,wave,tick,spawnIndex,kills,leaks,pendingGold,healed,healReadyTick,healInterval,healCap;
    private long nextId=1;
    private double accumulator,healMeter;
    public BattleSimulation(PreparationBoard board,int heart,List<WaveCatalog.Wave> waves,Synergies synergies,long seed) {
        this(board,heart,waves,synergies,seed,Map.of());
    }
    public BattleSimulation(PreparationBoard board,int heart,List<WaveCatalog.Wave> waves,Synergies synergies,long seed,Map<DefenderType,Integer> ranks) {
        this(board,heart,WaveSource.fixed(waves),synergies,seed,ranks);
    }
    public BattleSimulation(PreparationBoard board,int heart,WaveSource waves,Synergies synergies,long seed,Map<DefenderType,Integer> ranks) {
        this.ranks=Map.copyOf(ranks);
        for(var e:ranks.entrySet())if(e.getKey().flower()||e.getValue()<1||e.getValue()>10)throw new IllegalArgumentException("Invalid battle ranks");
        if(heart<1||waves.count()<1||waves.count()>EndlessWaves.MAX_WAVES) throw new IllegalArgumentException("Invalid battle");
        this.board=Objects.requireNonNull(board);this.heart=heart;maxHeart=heart;this.synergies=Objects.requireNonNull(synergies);rng=new Random(seed);
        this.waves=Objects.requireNonNull(waves);
    }
    public double damage(DefenderType type){return damage(type,DevelopmentRules.MIN_BATTLE_LEVEL);}
    /** Primary base damage = profile rank × local battle level; local level never enters profile ranks. */
    public double damage(DefenderType type,int battleLevel){return DevelopmentRules.damage(type,ranks.getOrDefault(type,1),battleLevel);}
    public Phase phase() {return board.snapshot().phase();}
    public boolean start() {
        if(wave>=waves.count()||phase()!=Phase.PREP)return false;
        var next=nextWave();
        double scale=waves.hpMultiplier(wave);
        if(!Double.isFinite(scale)||scale<1||scale>8)throw new IllegalArgumentException("Invalid enemy scale");
        if(!board.beginWave())return false;
        schedule=next.schedule();manaReward=next.manaReward();multiplier=scale;
        wave++;tick=spawnIndex=0;cooldowns.clear();shots.clear();pulses.clear();accumulator=0;
        links=synergies.resolve(board.snapshot().units());
        healed=healReadyTick=0;healMeter=0;healInterval=90;healCap=0;
        return true;
    }
    public void pause() {if(phase()==Phase.RUNNING){board.pause();accumulator=0;}}
    public void resume() {if(phase()==Phase.PAUSED){board.resume();accumulator=0;}}
    public void advance(double seconds,int speed) {
        if(phase()!=Phase.RUNNING||!Double.isFinite(seconds)||seconds<0||(speed!=1&&speed!=2)) return;
        accumulator+=Math.min(.25,seconds)*speed*TICKS_PER_SECOND;
        while(accumulator>=1-1e-9&&phase()==Phase.RUNNING) {accumulator=Math.max(0,accumulator-1);step();}
    }
    /** Only a successful terminal run may offer a settlement bonus to the future wallet. */
    public int rewardGold(){return phase()==Phase.VICTORY?pendingGold:0;}
    public boolean endless(){return waves.endless();}
    public int clearedWaves(){return clearedWaves;}
    public boolean canFinishEndless(){return endless()&&phase()==Phase.PREP&&clearedWaves>=EndlessWaves.MIN_FINISH;}
    public boolean finishEndless(){return canFinishEndless()&&board.finishFromPrep();}
    private WaveCatalog.Wave nextWave(){
        if(wave>=waves.count())return null;
        if(cachedIndex!=wave){cachedNext=waves.wave(wave);cachedIndex=wave;}
        return cachedNext;
    }
    public Snapshot snapshot() {
        int remaining=wave==0?nextWaveSize():schedule.size()-spawnIndex+enemies.size();
        return new Snapshot(wave,waves.count(),heart,kills,leaks,remaining,tick,
                enemies.stream().map(e->new EnemyView(e.id,e.type,e.distance,Math.max(0,e.hp),e.maxHp,e.burnTicks>0)).toList(),
                List.copyOf(shots),List.copyOf(pulses),Map.copyOf(effects),phase()==Phase.DEFEAT?0:pendingGold,rewardGold(),healed);
    }
    public int nextWaveSize(){var next=nextWave();return next==null?0:next.groups().stream().mapToInt(WaveCatalog.Group::count).sum();}
    public List<EnemyType> nextWaveTypes(){var next=nextWave();return next==null?List.of():next.groups().stream().map(WaveCatalog.Group::type).distinct().toList();}
    public void step() {
        if(phase()!=Phase.RUNNING) return;
        shots.replaceAll(s->new Shot(s.fromX,s.fromY,s.toX,s.toY,s.type,s.ticks-1));shots.removeIf(s->s.ticks<=0);
        pulses.replaceAll(p->new Pulse(p.effect,p.col,p.row,p.ticks-1));pulses.removeIf(p->p.ticks<=0);
        while(spawnIndex<schedule.size()&&schedule.get(spawnIndex).tick()<=tick&&enemies.size()<MAX_ACTIVE)
            enemies.add(new Enemy(nextId++,schedule.get(spawnIndex++).type(),multiplier));
        for(var it=enemies.iterator();it.hasNext();) {
            var e=it.next();e.distance+=e.type.speed/TICKS_PER_SECOND;
            if(e.distance>=board.grid().routeLength()) {
                heart=Math.max(0,heart-e.type.heartDamage);leaks++;it.remove();
                if(heart==0)break;
            }
        }
        if(heart==0){board.endBattle(false);return;}
        for(var e:enemies)if(e.burnTicks>0){hit(e,e.burnDamage);e.burnTicks--;}
        reap();
        for(var u:board.snapshot().units()) {
            if(u.type().flower())continue;
            int cooldown=cooldowns.getOrDefault(u.id(),0);
            if(cooldown>0){cooldowns.put(u.id(),--cooldown);if(cooldown>0)continue;}
            double x=u.cell().col()+.5,y=u.cell().row()+.5;
            Enemy target=enemies.stream().filter(e->e.hp>0&&distance(e,x,y)<=u.type().radius())
                    .min(Comparator.<Enemy>comparingDouble(e->-e.distance).thenComparingLong(e->e.id)).orElse(null);
            if(target==null)continue;
            cooldowns.put(u.id(),u.type().periodTicks());
            var pos=board.grid().positionAt(target.distance);
            shots.add(new Shot(x,y,pos.col(),pos.row(),u.type(),6));
            var link=links.get(u.id());var rule=link==null?null:link.rule();
            double baseDamage=damage(u.type(),u.battleLevel());
            double damage=baseDamage;
            if(rule!=null&&rule.effect()==Effect.CRITICAL&&rng.nextDouble()<rule.params().chance()){
                damage*=rule.params().multiplier();pulse(Effect.CRITICAL,pos.col(),pos.row());
            }
            double actual=hit(target,damage);
            if(rule!=null)switch(rule.effect()){
                case IGNITE -> {
                    if(target.hp>0){
                        double strength=baseDamage*rule.params().ratio()/TICKS_PER_SECOND;
                        int duration=target.type==EnemyType.SPECIALIST?Math.max(1,rule.params().durationTicks()/2):rule.params().durationTicks();
                        target.burnDamage=target.burnTicks>0?Math.max(strength,target.burnDamage):strength;
                        target.burnTicks=duration;pulse(Effect.IGNITE,pos.col(),pos.row());
                    }
                }
                case CHAIN,EXPLOSION -> {
                    var secondary=enemies.stream().filter(e->e!=target&&e.hp>0&&distance(e,pos.col(),pos.row())<=rule.params().radius())
                        .sorted(Comparator.<Enemy>comparingDouble(e->distance(e,pos.col(),pos.row())).thenComparingLong(e->e.id))
                        .limit(rule.effect()==Effect.CHAIN?rule.params().maxTargets():MAX_ACTIVE).toList();
                    if(!secondary.isEmpty())pulse(rule.effect(),pos.col(),pos.row());
                    for(var e:secondary){
                        hit(e,(rule.effect()==Effect.CHAIN?baseDamage:damage)*rule.params().ratio());
                        var p=board.grid().positionAt(e.distance);shots.add(new Shot(pos.col(),pos.row(),p.col(),p.row(),u.type(),6));
                    }
                }
                case VAMPIRISM -> {
                    // Shared heart meter, no charging at full HP; at most one banked HP.
                    if(heart<maxHeart){
                        healMeter=Math.min(1,healMeter+actual*rule.params().ratio());
                        healInterval=rule.params().intervalTicks();healCap=rule.params().cap();
                    }
                }
                case GOLD_VEIN -> {
                    if(target.hp<=0){
                        int bonus=(int)Math.floor(target.type.rewardGold*rule.params().ratio());
                        int next=Math.min(rule.params().cap(),pendingGold+bonus);
                        if(next>pendingGold){pendingGold=next;pulse(Effect.GOLD_VEIN,pos.col(),pos.row());}
                    }
                }
                case CRITICAL -> {}
            }
            reap();
        }
        if(heart==maxHeart)healMeter=0;
        if(heart<maxHeart&&healMeter>=1&&healed<healCap&&tick>=healReadyTick){
            heart++;healed++;healMeter=0;healReadyTick=tick+healInterval;
            var finish=board.grid().positionAt(board.grid().routeLength());pulse(Effect.VAMPIRISM,finish.col(),finish.row());
        }
        tick++;
        if(spawnIndex==schedule.size()&&enemies.isEmpty()){
            shots.clear();pulses.clear();
            clearedWaves=wave;
            if(wave==waves.count())board.endBattle(true);else board.finishNonFinalWave(manaReward);
        }
    }
    private void pulse(Effect effect,double col,double row){
        effects.merge(effect,1,Integer::sum);pulses.add(new Pulse(effect,col,row,12));
    }
    private double hit(Enemy e,double damage){double actual=Math.min(e.hp,damage);e.hp-=actual;return actual;}
    private double distance(Enemy e,double x,double y){
        Grid.RoutePoint p=board.grid().positionAt(e.distance);return Math.hypot(x-p.col(),y-p.row());
    }
    private void reap(){for(var it=enemies.iterator();it.hasNext();)if(it.next().hp<=0){kills++;it.remove();}}
}
