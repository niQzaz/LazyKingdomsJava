package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import static com.niqzaz.lazykingdoms.battle.Synergies.Effect;

/**
 * Deterministic 30 Hz simulation.
 *
 * <p>Projectiles are pure-Java homing entities advanced on fixed ticks. Damage, death,
 * rewards and all six legacy effect triggers happen only at impact. The step order is fixed:
 * spawn enemies, advance enemies and resolve leaks, tick existing burn, advance/impact
 * projectiles in creation order, reap deaths, let defenders fire, apply healing, increment
 * tick, finish a wave. An enemy that reaches the heart in the same tick as an incoming
 * projectile therefore escapes first and the projectile is counted as lost.</p>
 */
public final class BattleSimulation {
    public static final int TICKS_PER_SECOND=30, MAX_ACTIVE=80, MAX_PROJECTILES=240, MAX_PULSES=64, MAX_HITS=64, PROJECTILE_LIFETIME_TICKS=90;
    /** First boss alternates a shield and an exposed window; each lasts four simulation seconds. */
    public static final int BOSS_PHASE_TICKS=4*TICKS_PER_SECOND;
    public static int bossPhaseTicks(EnemyType type){return type==EnemyType.GOLEM?3*TICKS_PER_SECOND:BOSS_PHASE_TICKS;}
    public record BossState(boolean shielded,int ticksRemaining) {}
    public record EnemyView(long id,EnemyType type,double distance,double hp,double maxHp,boolean burning,int routeIndex,BossState boss,boolean slowed,boolean exposed) {}
    /** {@code sourceId} is the firing unit id; read-only visual data (attack animation trigger). */
    public record ProjectileView(long id,DefenderType type,double x,double y,long targetId,int ticksLeft,long sourceId) {}
    public record Pulse(Effect effect,double col,double row,int ticks) {}
    /**
     * Visual-only record of one damage application (LK-ART-01.2): position, actual damage dealt,
     * critical flag and remaining visual ticks (12 → 0, two simulation ticks per VFX frame).
     * Never read by rules, balance or tests of combat outcomes; it only drives impact VFX and
     * floating damage numbers from the snapshot.
     */
    public record Hit(long id,DefenderType source,double col,double row,double damage,boolean crit,int ticks) {}
    public record Snapshot(int wave,int waveCount,int heart,int kills,int leaks,int remaining,int tick,
                           List<EnemyView> enemies,List<ProjectileView> projectiles,List<Pulse> pulses,List<Hit> hits,
                           Map<Effect,Integer> effects,int pendingGold,int rewardGold,int healedThisWave,
                           int shotsFired,int impacts,int lostProjectiles,int totalFlightTicks,double overkill,
                           double damageDealt,Map<DefenderType,Double> damageByDefender) {}
    private final class Enemy {
        final long id; final EnemyType type; final double maxHp; final int routeIndex,spawnTick;
        double distance,hp,burnDamage;int burnTicks,slowUntil,exposedUntil;DefenderType burnSource;
        Enemy(long id,WaveCatalog.Spawn spawn,double multiplier,int spawnTick) {
            this.id=id;type=spawn.type();routeIndex=spawn.routeIndex();hp=maxHp=type.hp*multiplier;this.spawnTick=spawnTick;
        }
        // Use the actual spawn tick (not the scheduled tick if the active-enemy cap delayed spawn).
        int phaseTicks(){return waves.ward()==WaveSource.Ward.ASH?BOSS_PHASE_TICKS:bossPhaseTicks(type);}
        boolean shielded(int tick){return type.boss()&&((tick-spawnTick)/phaseTicks())%2==0;}
        BossState bossState(int tick){return type.boss()?new BossState(shielded(tick),phaseTicks()-(tick-spawnTick)%phaseTicks()):null;}
    }
    private static final class Projectile {
        final long id,sourceId; final DefenderType type; final long targetId;
        final double baseDamage; final List<Synergies.Rule> rules; final double speed;
        double x,y; int ticksLeft=PROJECTILE_LIFETIME_TICKS;
        Projectile(long id,long sourceId,DefenderType type,long targetId,double x,double y,double baseDamage,List<Synergies.Rule> rules) {
            this.id=id;this.sourceId=sourceId;this.type=type;this.targetId=targetId;this.x=x;this.y=y;
            this.baseDamage=baseDamage;this.rules=rules;this.speed=type.projectileSpeed();
        }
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
    /**
     * Diagnostic/balance mode reproducing pre-LK-07A instant damage: the shot resolves its impact
     * in the firing tick without spawning a projectile entity. Never enabled by gameplay screens.
     */
    private final boolean instantDamage;
    private final Random rng;
    private final Map<DefenderType,Integer> ranks;
    private final List<Enemy> enemies=new ArrayList<>();
    private final List<Projectile> projectiles=new ArrayList<>();
    private final List<Pulse> pulses=new ArrayList<>();
    private final List<Hit> hits=new ArrayList<>();
    private final Map<Long,Integer> skillCounts=new HashMap<>();
    private final Map<Long,Integer> cooldowns=new HashMap<>();
    private final EnumMap<Effect,Integer> effects=new EnumMap<>(Effect.class);
    private final EnumMap<DefenderType,Double> damageByType=new EnumMap<>(DefenderType.class);
    private Map<Long,Synergies.ActiveAuras> links=Map.of();
    private int heart,wave,tick,spawnIndex,kills,leaks,pendingGold,healed,healReadyTick,healInterval,healCap;
    private int shotsFired,impacts,lostProjectiles,totalFlightTicks;
    private double overkill,damageDealt,blocked;
    public double blockedDamage(){return blocked;}
    private long nextId=1,nextProjectileId=1,nextHitId=1;
    private double accumulator,healMeter;
    public BattleSimulation(PreparationBoard board,int heart,List<WaveCatalog.Wave> waves,Synergies synergies,long seed) {
        this(board,heart,waves,synergies,seed,Map.of());
    }
    public BattleSimulation(PreparationBoard board,int heart,List<WaveCatalog.Wave> waves,Synergies synergies,long seed,Map<DefenderType,Integer> ranks) {
        this(board,heart,WaveSource.fixed(waves),synergies,seed,ranks,false);
    }
    /** Balance-harness entry point: {@code instantDamage=true} reproduces the old instant-hit baseline. */
    public BattleSimulation(PreparationBoard board,int heart,List<WaveCatalog.Wave> waves,Synergies synergies,long seed,Map<DefenderType,Integer> ranks,boolean instantDamage) {
        this(board,heart,WaveSource.fixed(waves),synergies,seed,ranks,instantDamage);
    }
    public BattleSimulation(PreparationBoard board,int heart,WaveSource waves,Synergies synergies,long seed,Map<DefenderType,Integer> ranks) {
        this(board,heart,waves,synergies,seed,ranks,false);
    }
    public BattleSimulation(PreparationBoard board,int heart,WaveSource waves,Synergies synergies,long seed,Map<DefenderType,Integer> ranks,boolean instantDamage) {
        this(board,heart,waves,synergies,seed,ranks,instantDamage,null);
    }
    private final double strength,aura;
    private final int leakBonus;
    public BattleSimulation(PreparationBoard board,int heart,WaveSource waves,Synergies synergies,long seed,
                            Map<DefenderType,Integer> ranks,boolean instantDamage,Recipe elixir) {
        this(board,heart,waves,synergies,seed,ranks,instantDamage,elixir,1,1,Era.SPRING);
    }
    public BattleSimulation(PreparationBoard board,int heart,WaveSource waves,Synergies synergies,long seed,
                            Map<DefenderType,Integer> ranks,boolean instantDamage,Recipe elixir,
                            double attackFactor,double auraFactor,Era era){
        leakBonus=era==Era.MAGIC?1:0;
        if(elixir==Recipe.COMPOST)throw new IllegalArgumentException("Not an elixir");
        strength=attackFactor*(elixir==Recipe.POWER?1.10:1);
        aura=auraFactor*(elixir==Recipe.RESONANCE?1.25:1);
        heart+=Recipe.heartBonus(elixir);
        this.ranks=Map.copyOf(ranks);
        this.instantDamage=instantDamage;
        for(var e:ranks.entrySet())if(e.getKey().flower()||e.getValue()<1||e.getValue()>10)throw new IllegalArgumentException("Invalid battle ranks");
        if(heart<1||waves.count()<1||waves.count()>EndlessWaves.MAX_WAVES) throw new IllegalArgumentException("Invalid battle");
        this.board=Objects.requireNonNull(board);this.heart=heart;maxHeart=heart;this.synergies=Objects.requireNonNull(synergies);rng=new Random(seed);
        this.waves=Objects.requireNonNull(waves);
    }
    public double damage(DefenderType type){return damage(type,DevelopmentRules.MIN_BATTLE_LEVEL);}
    /** Primary base damage = profile rank × local battle level; local level never enters profile ranks. */
    public double damage(DefenderType type,int battleLevel){return strength*DevelopmentRules.damage(type,ranks.getOrDefault(type,1),battleLevel);}
    public record Breach(EnemyType type,int routeIndex,int damage) {}
    private Breach fatalBreach;
    /** Monotonic even when the last hit ends a wave and temporary sprites are cleared. */
    public long hitSequence(){return nextHitId-1;}
    private int leaksBeforeWave;
    public int waveLeaks(){return leaks-leaksBeforeWave;}
    public Breach fatalBreach(){return fatalBreach;}
    public Phase phase() {return board.snapshot().phase();}
    public boolean start() {
        if(wave>=waves.count()||phase()!=Phase.PREP)return false;
        var next=nextWave();
        double scale=waves.hpMultiplier(wave);
        if(!Double.isFinite(scale)||scale<1||scale>8)throw new IllegalArgumentException("Invalid enemy scale");
        if(!board.beginWave())return false;
        schedule=next.schedule();manaReward=next.manaReward();multiplier=scale;
        leaksBeforeWave=leaks;wave++;tick=spawnIndex=0;cooldowns.clear();skillCounts.clear();projectiles.clear();pulses.clear();hits.clear();enemies.clear();accumulator=0;
        links=synergies.resolve(board.snapshot().units());
        healed=healReadyTick=0;healMeter=0;healInterval=90;healCap=0;
        shotsFired=impacts=lostProjectiles=totalFlightTicks=0;overkill=0;damageDealt=0;damageByType.clear();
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
    public RoyalOrder.Mission order(){return waves instanceof RoyalOrder.Mission m?m:null;}
    public boolean endless(){return waves.endless();}
    public int clearedWaves(){return clearedWaves;}
    public boolean canFinishEndless(){return endless()&&phase()==Phase.PREP&&clearedWaves>=EndlessWaves.MIN_FINISH;}
    public boolean finishEndless(){return canFinishEndless()&&board.finishFromPrep();}
    private WaveCatalog.Wave nextWave(){
        if(wave>=waves.count())return null;
        if(cachedIndex!=wave){
            var next=waves.wave(wave);
            if(next.groups().stream().anyMatch(g->g.routeIndex()>=board.grid().routeCount()))
                throw new IllegalArgumentException("Wave references an unknown route");
            cachedNext=next;cachedIndex=wave;
        }
        return cachedNext;
    }
    public Snapshot snapshot() {
        int remaining=wave==0?nextWaveSize():schedule.size()-spawnIndex+enemies.size();
        return new Snapshot(wave,waves.count(),heart,kills,leaks,remaining,tick,
                enemies.stream().map(e->new EnemyView(e.id,e.type,e.distance,Math.max(0,e.hp),e.maxHp,e.burnTicks>0,e.routeIndex,e.bossState(tick),tick<e.slowUntil,tick<e.exposedUntil)).toList(),
                projectiles.stream().map(p->new ProjectileView(p.id,p.type,p.x,p.y,p.targetId,p.ticksLeft,p.sourceId)).toList(),
                List.copyOf(pulses),List.copyOf(hits),Map.copyOf(effects),phase()==Phase.DEFEAT?0:pendingGold,rewardGold(),healed,
                shotsFired,impacts,lostProjectiles,totalFlightTicks,overkill,damageDealt,Map.copyOf(damageByType));
    }
    public int nextWaveSize(){var next=nextWave();return next==null?0:next.groups().stream().mapToInt(WaveCatalog.Group::count).sum();}
    public List<EnemyType> nextWaveTypes(){var next=nextWave();return next==null?List.of():next.groups().stream().map(WaveCatalog.Group::type).distinct().toList();}
    /** The closest live enemy within two road cells of the heart, on its own route. */
    public int threatenedEntry(){
        double nearest=2;
        int entry=-1;
        for(var enemy:enemies){
            double left=board.grid().routeLength(enemy.routeIndex)-enemy.distance;
            if(left<=nearest){nearest=left;entry=enemy.routeIndex;}
        }
        return entry;
    }
    /** Counts by entry index for the upcoming wave, including inactive entrances. */
    public List<Integer> nextWaveEntryCounts(){
        var counts=new int[board.grid().routeCount()];
        var next=nextWave();
        if(next!=null)for(var group:next.groups())counts[group.routeIndex()]+=group.count();
        return Arrays.stream(counts).boxed().toList();
    }
    /** Active aura map captured at wave start; exposed for diagnostics and renderers. */
    public Map<Long,Synergies.ActiveAuras> activeAuras(){return links;}
    public double effectiveRadius(PreparationBoard.Unit unit){
        var current=board.phase()==Phase.PREP?synergies.resolve(board.snapshot().units()):links;
        return unit.type().radius()*radiusFactor(current.get(unit.id()));
    }
    public double radiusFactor(Synergies.ActiveAuras active){
        return boost(Synergies.radiusMultiplier(active));
    }
    // Only the amount above the unbuffed value is an aura contribution.
    private double boost(double multiplier){return aura==1?multiplier:1+(multiplier-1)*aura;}
    public double auraDamage(Synergies.ActiveAuras links){return boost(Synergies.damageMultiplier(links));}
    public double effectiveDamage(PreparationBoard.Unit unit){
        return damage(unit.type(),unit.battleLevel())*auraDamage(links.get(unit.id()));
    }
    /** Only resolved links count. A duplicate or rejected flower cannot trigger the bonus. */
    public static boolean accelerated(int form, Synergies.ActiveAuras active) {
        return form >= 2 && active != null && active.links().size() >= 2;
    }

    /** Simulation and preparation UI use the same integer cooldown at 30 Hz. */
    public static int attackPeriod(DefenderType type, int form, Synergies.ActiveAuras active) {
        if (type.flower()) return 0;
        boolean dual = accelerated(form, active);
        int percent = switch (form) {
            case 1 -> 100;
            case 2 -> dual ? 78 : 90;
            case 3 -> dual ? 73 : 82;
            default -> throw new IllegalArgumentException("Invalid battle form");
        };
        return Math.max(1, (type.periodTicks() * percent + 50) / 100);
    }

    public void step() {
        if(phase()!=Phase.RUNNING) return;
        pulses.replaceAll(p->new Pulse(p.effect,p.col,p.row,p.ticks-1));pulses.removeIf(p->p.ticks<=0);
        hits.replaceAll(h->new Hit(h.id,h.source,h.col,h.row,h.damage,h.crit,h.ticks-1));hits.removeIf(h->h.ticks<=0);
        // 1. Spawn.
        while(spawnIndex<schedule.size()&&schedule.get(spawnIndex).tick()<=tick&&enemies.size()<MAX_ACTIVE)
            enemies.add(new Enemy(nextId++,schedule.get(spawnIndex++),multiplier,tick));
        // 2. Movement and escapes. A heart arrival in this tick precedes projectile impacts.
        for(var it=enemies.iterator();it.hasNext();) {
            var e=it.next();
            double speed=e.type==EnemyType.GOLEM&&((tick-e.spawnTick)/bossPhaseTicks(e.type))%2==1?2*e.type.speed:e.type.speed;
            e.distance+=speed*(tick<e.slowUntil?.75:1)/TICKS_PER_SECOND;
            if(e.distance>=board.grid().routeLength(e.routeIndex)) {
                heart=Math.max(0,heart-e.type.heartDamage-leakBonus);leaks++;it.remove();
                if(heart==0){fatalBreach=new Breach(e.type,e.routeIndex,e.type.heartDamage+leakBonus);break;}
            }
        }
        if(heart==0){
            // A heart arrival in this tick precedes all projectile impacts; already launched
            // projectiles are lost and never apply damage after defeat.
            lostProjectiles+=projectiles.size();projectiles.clear();pulses.clear();hits.clear();
            board.endBattle(false);return;
        }
        // 3. Existing burn ticks before new impacts start a fresh burn.
        for(var e:enemies)if(e.burnTicks>0){hit(e,e.burnDamage,e.burnSource);e.burnTicks--;}
        reap();
        // 4. Homing projectiles and impacts in ascending creation order.
        advanceProjectiles();
        reap();
        // 5. Defenders acquire targets and fire projectiles; damage is not applied here.
        for(var u:board.snapshot().units()) {
            if(u.type().flower())continue;
            int cooldown=cooldowns.getOrDefault(u.id(),0);
            if(cooldown>0){cooldowns.put(u.id(),--cooldown);if(cooldown>0)continue;}
            double x=u.cell().col()+.5,y=u.cell().row()+.5;
            double radius=effectiveRadius(u);
            Enemy target=enemies.stream().filter(e->e.hp>0&&distance(e,x,y)<=radius)
                    .min(Comparator.<Enemy>comparingDouble(this::heartPriority).thenComparingLong(e->e.id)).orElse(null);
            if(target==null)continue;
            if(projectiles.size()>=MAX_PROJECTILES)continue; // bounded ordnance: retry on the next tick
            var auras=links.get(u.id());
            cooldowns.put(u.id(),attackPeriod(u.type(),u.battleLevel(),auras));
            var rules=auras==null?List.<Synergies.Rule>of():auras.rules();
            double base=damage(u.type(),u.battleLevel())*auraDamage(auras);
            if(rules.stream().anyMatch(r->r.effect()==Effect.PURE_RESONANCE))
                effects.merge(Effect.PURE_RESONANCE,1,Integer::sum);
            if(u.type()==DefenderType.THUNDER&&skillCounts.merge(u.id(),1,Integer::sum)%3==0)base*=2;
            if(u.type()==DefenderType.PRISM&&(target.type==EnemyType.HEAVY||target.type==EnemyType.ELITE||target.type.boss()))base*=1.75;
            var projectile=new Projectile(nextProjectileId++,u.id(),u.type(),target.id,x,y,base,rules);
            if(instantDamage){
                var impactPos=position(target);
                projectile.x=impactPos.col();projectile.y=impactPos.row();
                shotsFired++;
                impact(projectile,target,impactPos);
            }else{
                projectiles.add(projectile);shotsFired++;
            }
        }
        if(instantDamage)reap(); // instant kills leave the field in the same tick
        // 6. Healing meter and banked heart points.
        if(heart==maxHeart)healMeter=0;
        if(heart<maxHeart&&healMeter>=1&&healed<healCap&&tick>=healReadyTick){
            heart++;healed++;healMeter=0;healReadyTick=tick+healInterval;
            var finish=board.grid().goal();pulse(Effect.VAMPIRISM,finish.col()+.5,finish.row()+.5);
        }
        tick++;
        // 7. Wave completion: no pending spawns and no living enemies. Any orphaned projectiles are lost.
        if(spawnIndex==schedule.size()&&enemies.isEmpty()){
            lostProjectiles+=projectiles.size();projectiles.clear();pulses.clear();hits.clear();
            clearedWaves=wave;
            if(wave==waves.count())board.endBattle(true);else board.finishNonFinalWave(manaReward);
        }
    }
    private void advanceProjectiles(){
        for(var it=projectiles.iterator();it.hasNext();){
            var p=it.next();
            if(p.ticksLeft<=0){it.remove();lostProjectiles++;continue;}
            Enemy target=findEnemy(p.targetId);
            if(target==null||target.hp<=0){it.remove();lostProjectiles++;continue;}
            p.ticksLeft--;
            Grid.RoutePoint pos=position(target);
            double dx=pos.col()-p.x,dy=pos.row()-p.y,dist=Math.hypot(dx,dy),step=p.speed/TICKS_PER_SECOND;
            if(dist<=step+1e-9){
                p.x=pos.col();p.y=pos.row();it.remove();
                totalFlightTicks+=PROJECTILE_LIFETIME_TICKS-p.ticksLeft;
                impact(p,target,pos);
            }else{
                p.x+=dx/dist*step;p.y+=dy/dist*step;
                // Maximum lifetime: a projectile that has moved PROJECTILE_LIFETIME_TICKS times is lost.
                if(p.ticksLeft<=0){it.remove();lostProjectiles++;}
            }
        }
    }
    private void impact(Projectile p,Enemy target,Grid.RoutePoint pos){
        impacts++;
        double base=p.baseDamage,damage=base;
        Synergies.Rule crit=null;
        for(var rule:p.rules)if(rule.effect()==Effect.CRITICAL){crit=rule;break;}
        // One crit roll per projectile, made at impact and only for a living target.
        boolean critRolled=false;
        if(crit!=null&&rng.nextDouble()<crit.params().chance()){
            damage*=boost(crit.params().multiplier());critRolled=true;pulse(Effect.CRITICAL,pos.col(),pos.row());
        }
        double actual=hit(target,damage,p.type);
        addHit(p.type,pos.col(),pos.row(),actual,critRolled);
        // Species skills never recurse or trigger additional rolls or kill bonuses.
        if(p.type==DefenderType.BUBBLE)target.slowUntil=tick+1+TICKS_PER_SECOND;
        if(p.type==DefenderType.THORN){
            Enemy behind=null;
            for(var e:enemies)if(e.hp>0&&e.routeIndex==target.routeIndex&&e.distance<target.distance
                    &&target.distance-e.distance<=1.5&&(behind==null||e.distance>behind.distance))behind=e;
            if(behind!=null){
                var point=position(behind);
                addHit(p.type,point.col(),point.row(),hit(behind,base*.6,p.type),false);
            }
        }
        if(p.type==DefenderType.ECLIPSE&&skillCounts.merge(p.sourceId,1,Integer::sum)%3==0){
            for(var e:enemies)if(e.hp>0&&distance(e,pos.col(),pos.row())<=1.5)
                e.exposedUntil=tick+2*TICKS_PER_SECOND;
        }
        for(var rule:p.rules){
            switch(rule.effect()){
                case IGNITE -> {
                    if(target.hp>0){
                        double strength=base*rule.params().ratio()*aura/TICKS_PER_SECOND;
                        int duration=target.type==EnemyType.SPECIALIST?Math.max(1,rule.params().durationTicks()/2):rule.params().durationTicks();
                        // Refreshing a stronger burn must not change its element or rank.
                        if(target.burnTicks==0||strength>=target.burnDamage){
                            target.burnDamage=strength;target.burnSource=p.type;
                        }
                        target.burnTicks=duration;pulse(Effect.IGNITE,pos.col(),pos.row());
                    }
                }
                case CHAIN,EXPLOSION -> {
                    int requested=rule.params().maxTargets()<=0?MAX_ACTIVE:rule.params().maxTargets();
                    int cap=rule.effect()==Effect.CHAIN?requested:Math.max(1,Math.min(requested,MAX_ACTIVE));
                    var secondary=enemies.stream().filter(e->e!=target&&e.hp>0&&distance(e,pos.col(),pos.row())<=rule.params().radius())
                            .sorted(Comparator.<Enemy>comparingDouble(e->distance(e,pos.col(),pos.row())).thenComparingLong(e->e.id))
                            .limit(cap).toList();
                    if(!secondary.isEmpty())pulse(rule.effect(),pos.col(),pos.row());
                    for(var e:secondary){
                        double dealt=hit(e,(rule.effect()==Effect.CHAIN?base:damage)*rule.params().ratio()*aura,p.type);
                        var secondaryPos=position(e);
                        addHit(p.type,secondaryPos.col(),secondaryPos.row(),dealt,false);
                    }
                }
                case VAMPIRISM -> {
                    // Shared heart meter, no charging at full HP; at most one banked HP.
                    if(heart<maxHeart){
                        healMeter=Math.min(1,healMeter+actual*rule.params().ratio()*aura);
                        healInterval=rule.params().intervalTicks();healCap=rule.params().cap();
                    }
                }
                case GOLD_VEIN -> {
                    if(target.hp<=0){
                        int bonus=(int)Math.floor(target.type.rewardGold*rule.params().ratio()*aura);
                        int next=Math.min(rule.params().cap(),pendingGold+bonus);
                        if(next>pendingGold){pendingGold=next;pulse(Effect.GOLD_VEIN,pos.col(),pos.row());}
                    }
                }
                case CRITICAL,PURE_RESONANCE -> {}
            }
        }
    }
    private Enemy findEnemy(long id){
        for(var e:enemies)if(e.id==id)return e;
        return null;
    }
    /** Visual-only hit log (same 12-tick lifetime as pulses); never affects combat state. */
    private void addHit(DefenderType source,double col,double row,double damage,boolean crit){
        if(damage<=0)return;
        if(hits.size()>=MAX_HITS)hits.remove(0);
        hits.add(new Hit(nextHitId++,source,col,row,damage,crit,12));
    }
    private void pulse(Effect effect,double col,double row){
        effects.merge(effect,1,Integer::sum);
        if(effect==Effect.PURE_RESONANCE)return;
        if(pulses.size()>=MAX_PULSES)pulses.remove(0);
        pulses.add(new Pulse(effect,col,row,12));
    }
    /** The projectile already includes rank, form, skills and auras. Only replace the rank factor. */
    static double shieldFactor(WaveSource.Ward ward,EnemyType boss,DefenderType source,int rank){
        return switch(ward){
            case NORMAL -> (100-boss.shieldReductionPercent())/100.0;
            case ASH -> source.element()==DefenderType.FIRE_SLIME?.4:1;
            case SMALL -> rank<=3?1:DevelopmentRules.damage(source,3)/DevelopmentRules.damage(source,rank);
        };
    }
    private double hit(Enemy e,double damage,DefenderType source){
        // Resolve defence at damage application, not at launch. This covers direct, critical,
        // ignite, chain and explosion uniformly; metrics/overkill/healing use mitigated damage.
        if(tick<e.exposedUntil)damage*=1.15;
        if(e.shielded(tick)){
            double raw=damage;
            damage*=shieldFactor(waves.ward(),e.type,source,ranks.getOrDefault(source,1));
            blocked+=raw-damage;
        }
        double actual=Math.min(e.hp,damage);
        if(damage>e.hp)overkill+=damage-e.hp;
        e.hp-=actual;
        damageDealt+=actual;
        if(source!=null)damageByType.merge(source,actual,Double::sum);
        return actual;
    }
    // A defender compares remaining path lengths, then enemy IDs. Keep the original
    // comparator for single-route maps to preserve exact deterministic baseline replays.
    private double heartPriority(Enemy e){
        return board.grid().routeCount()==1?-e.distance:board.grid().routeLength(e.routeIndex)-e.distance;
    }
    private Grid.RoutePoint position(Enemy e){return board.grid().positionAt(e.routeIndex,e.distance);}
    private double distance(Enemy e,double x,double y){
        Grid.RoutePoint p=position(e);return Math.hypot(x-p.col(),y-p.row());
    }
    private void reap(){for(var it=enemies.iterator();it.hasNext();)if(it.next().hp<=0){kills++;it.remove();}}
}
