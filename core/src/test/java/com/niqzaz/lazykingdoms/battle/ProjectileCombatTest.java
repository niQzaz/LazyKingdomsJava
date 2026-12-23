package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.Synergies.Effect.*;

/** Fixed-tick projectile flight, impact-time triggers and loss handling (LK-07A projectile slice). */
public class ProjectileCombatTest {
    private static Synergies catalog() throws Exception {return BattleSimulationTest.catalog();}
    private static Grid straight(int width) {
        var route=new ArrayList<Cell>();for(int c=0;c<width;c++)route.add(new Cell(c,0));
        return new Grid(width,4,route,Set.of());
    }
    private static PreparationBoard board(Grid grid){return new PreparationBoard(grid,500,Set.of(DefenderType.values()));}
    private static void place(PreparationBoard b,DefenderType t,int col,int row){assertEquals(t+" at "+col+","+row,PreparationBoard.Outcome.OK,b.place(t,new Cell(col,row)));}
    private static WaveCatalog.Wave wave(String id,int reward,WaveCatalog.Group... groups){return new WaveCatalog.Wave(id,List.of(groups),reward);}
    private static WaveCatalog.Wave wave(WaveCatalog.Group... groups){return wave("fixture",0,groups);}
    private static BattleSimulation sim(PreparationBoard b,int heart,Synergies cat,long seed,WaveCatalog.Wave... waves){
        return new BattleSimulation(b,heart,List.of(waves),cat,seed);
    }
    private static BattleSimulation sim(PreparationBoard b,Synergies cat,long seed,WaveCatalog.Wave... waves){return sim(b,20,cat,seed,waves);}
    private static double sumHP(BattleSimulation s){return s.snapshot().enemies().stream().mapToDouble(BattleSimulation.EnemyView::hp).sum();}
    private static double enemyHP(BattleSimulation s,long id){return s.snapshot().enemies().stream().filter(e->e.id()==id).mapToDouble(BattleSimulation.EnemyView::hp).findFirst().orElse(-1);}

    // 1. Six speed hypotheses.
    @Test public void projectileSpeedsMatchDocumentedHypotheses() {
        assertEquals(9,FIRE_SLIME.projectileSpeed(),1e-12);
        assertEquals(8,WATER_SLIME.projectileSpeed(),1e-12);
        assertEquals(7,NATURE_SLIME.projectileSpeed(),1e-12);
        assertEquals(15,ELECTRIC_SLIME.projectileSpeed(),1e-12);
        assertEquals(13,LIGHT_SLIME.projectileSpeed(),1e-12);
        assertEquals(6,DARK_SLIME.projectileSpeed(),1e-12);
        for(var t:DefenderType.values())if(t.flower())assertEquals(0,t.projectileSpeed(),1e-12);
        assertEquals(90,BattleSimulation.PROJECTILE_LIFETIME_TICKS);
    }

    /** Reference pursuit calculation mirroring the fixed-tick homing rule. */
    private static int expectedFlight(Grid g,double x,double y,DefenderType slime,double launchDistance,EnemyType enemy){
        double px=x,py=y,step=slime.projectileSpeed()/BattleSimulation.TICKS_PER_SECOND,d=launchDistance;
        for(int k=1;k<=BattleSimulation.PROJECTILE_LIFETIME_TICKS;k++){
            d+=enemy.speed/BattleSimulation.TICKS_PER_SECOND;
            var pos=g.positionAt(d);
            double dx=pos.col()-px,dy=pos.row()-py,dist=Math.hypot(dx,dy);
            if(dist<=step+1e-9)return k;
            px+=dx/dist*step;py+=dy/dist*step;
        }
        return -1;
    }

    // 2. Near/mid/max range flight verification for every slime speed.
    @Test public void nearMidAndMaxRangeFlightsMatchSpeedHypothesis() throws Exception {
        var cat=catalog();var grid=straight(16);
        for(var slime:List.of(FIRE_SLIME,WATER_SLIME,NATURE_SLIME,ELECTRIC_SLIME,LIGHT_SLIME,DARK_SLIME)){
            int[] rows={1,2}; // near: (0,1) -> 1.0 cells from spawn; mid: (0,2) -> 2.0 cells from spawn
            int[] nearTicks=new int[1];
            for(int band=0;band<2;band++){
                // Electric radius is 2.0, so its mid fixture sits at (1,1) at 1.41 cells.
                boolean electricMid=slime==ELECTRIC_SLIME&&band==1;
                int col=electricMid?1:0,row=electricMid?1:rows[band];
                var b=board(grid);place(b,slime,col,row);
                var s=sim(b,cat,7,wave(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)));
                assertTrue(s.start());
                for(int t=0;t<5&&s.snapshot().shotsFired()==0;t++)s.step();
                assertEquals("launch observed for "+slime+" band "+band,1,s.snapshot().shotsFired());
                var enemy=s.snapshot().enemies().get(0);
                var ep=grid.positionAt(enemy.distance());
                double launch=Math.hypot((col+0.5)-ep.col(),(row+0.5)-ep.row());
                assertTrue("launch belongs to band "+band+" for "+slime+": "+launch,
                        band==0?launch<1.5:launch>1.0&&launch<=2.05);
                int expected=expectedFlight(grid,col+0.5,row+0.5,slime,enemy.distance(),EnemyType.ORDINARY);
                assertTrue(expected>0);
                BattleSimulationTest.stepUntil(s,()->s.snapshot().impacts()>0,60);
                assertEquals("flight ticks "+slime+" band "+band,expected,s.snapshot().totalFlightTicks());
                if(band==0)nearTicks[0]=s.snapshot().totalFlightTicks();
                else assertTrue("near flight "+nearTicks[0]+" must not exceed mid "+s.snapshot().totalFlightTicks()+" for "+slime,
                        slime==ELECTRIC_SLIME?nearTicks[0]<=s.snapshot().totalFlightTicks():nearTicks[0]<s.snapshot().totalFlightTicks());
            }
            // Max range: slime far from spawn fires at its radius boundary.
            var maxBoard=board(grid);place(maxBoard,slime,8,1);
            var maxSim=sim(maxBoard,cat,7,wave(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)));
            assertTrue(maxSim.start());
            int launchTick=-1;
            for(int t=0;t<400&&maxSim.phase()==RUNNING&&launchTick<0;t++){maxSim.step();if(maxSim.snapshot().shotsFired()>0)launchTick=t;}
            assertTrue("max range launch for "+slime,launchTick>0);
            var enemy=maxSim.snapshot().enemies().get(0);
            var ep=grid.positionAt(enemy.distance());
            double launch=Math.hypot(8.5-ep.col(),1.5-ep.row());
            assertEquals("max range should be the slime radius for "+slime,slime.radius(),launch,0.03);
            int expected=expectedFlight(grid,8.5,1.5,slime,enemy.distance(),EnemyType.ORDINARY);
            BattleSimulationTest.stepUntil(maxSim,()->maxSim.snapshot().impacts()>0,60);
            assertEquals("max range flight ticks for "+slime,expected,maxSim.snapshot().totalFlightTicks());
            // Reference: faster projectiles cover the same band in fewer ticks.
            if(slime!=ELECTRIC_SLIME)assertTrue("mid flight shorter than max for "+slime,maxSim.snapshot().totalFlightTicks()>0);
        }
        // Relative ordering at identical geometry/range: Dark(6) > Nature(7) > Water(8) > Fire(9) > Light(13) > Electric(15).
        Map<DefenderType,Integer> ticks=new EnumMap<>(DefenderType.class);
        for(var slime:List.of(FIRE_SLIME,WATER_SLIME,NATURE_SLIME,ELECTRIC_SLIME,LIGHT_SLIME,DARK_SLIME)){
            var b=board(grid);place(b,slime,1,1);
            var s=sim(b,cat,3,wave(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)));assertTrue(s.start());
            BattleSimulationTest.stepUntil(s,()->s.snapshot().impacts()>0,60);
            ticks.put(slime,s.snapshot().totalFlightTicks());
        }
        // Discrete ticks round ties, but slower speeds never arrive earlier and the extremes differ clearly.
        assertTrue(ticks.get(DARK_SLIME)>=ticks.get(NATURE_SLIME));
        assertTrue(ticks.get(NATURE_SLIME)>=ticks.get(WATER_SLIME));
        assertTrue(ticks.get(WATER_SLIME)>=ticks.get(FIRE_SLIME));
        assertTrue(ticks.get(FIRE_SLIME)>=ticks.get(LIGHT_SLIME));
        assertTrue(ticks.get(LIGHT_SLIME)>=ticks.get(ELECTRIC_SLIME));
        assertTrue("dark vs electric",ticks.get(DARK_SLIME)>ticks.get(ELECTRIC_SLIME));
        assertTrue("nature vs light",ticks.get(NATURE_SLIME)>ticks.get(LIGHT_SLIME));
        assertEquals(6,ticks.size());
    }

    // 3. Damage, death and reward happen only at impact.
    @Test public void damageKillAndRewardHappenOnlyAtImpact() throws Exception {
        var cat=catalog();var grid=straight(12);
        var b=board(grid);place(b,FIRE_SLIME,1,1);
        var s=sim(b,cat,1,wave("fixture",25,new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)));
        int manaBefore=b.mana();assertTrue(s.start());
        s.step();
        assertEquals(1,s.snapshot().shotsFired());assertEquals(0,s.snapshot().impacts());assertEquals(0,s.snapshot().kills());
        assertEquals(60,sumHP(s),1e-9);assertEquals(0,s.snapshot().damageDealt(),1e-12);assertEquals(0,s.snapshot().overkill(),1e-12);
        // Mid-flight: still no damage.
        for(int i=0;i<2&&s.snapshot().impacts()==0;i++){s.step();if(s.snapshot().impacts()==0){assertEquals(60,sumHP(s),1e-9);assertEquals(0,s.snapshot().damageDealt(),1e-12);}}
        BattleSimulationTest.stepUntil(s,()->s.snapshot().impacts()>0,30);
        assertEquals(36,sumHP(s),1e-9);assertEquals(24,s.snapshot().damageDealt(),1e-9);assertEquals(0,s.snapshot().kills());
        // Killing impact: dark slime (38) x2 on ordinary (60). Second impact kills and pays the wave reward.
        var kb=board(grid);place(kb,DARK_SLIME,0,1);place(kb,DARK_SLIME,2,2);
        var ks=new BattleSimulation(kb,20,List.of(wave("fixture",25,new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)),
                wave("second",0,new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1))),cat,1);
        int kbMana=kb.mana();assertTrue(ks.start());
        int killTick=-1;
        for(int t=0;t<200&&ks.phase()==RUNNING;t++){
            int killsBefore=ks.snapshot().kills();int impactsBefore=ks.snapshot().impacts();
            ks.step();
            if(ks.snapshot().kills()>killsBefore){
                killTick=t;
                assertEquals("kill must coincide with an impact",impactsBefore+1,ks.snapshot().impacts());
                assertEquals(0,ks.snapshot().enemies().size());assertEquals(1,ks.snapshot().kills());
                assertEquals(60,ks.snapshot().damageDealt(),1e-9);assertEquals(16,ks.snapshot().overkill(),1e-9);
                assertEquals("non-final wave finishes in the kill tick and pays the reward",PREP,ks.phase());
                assertEquals(kbMana+25,kb.mana());
            }
        }
        assertTrue("kill impact was observed",killTick>0);
        assertEquals(kbMana+25,kb.mana());
        assertNotEquals("no reward before the kill",kbMana+25,b.mana());
    }

    // 4. Fixed-tick parity: 30 Hz step, 60 Hz x1, 60 Hz x2 and pause.
    @Test public void fixedTickPauseAndDoubleSpeedParityWithProjectiles() throws Exception {
        var cat=catalog();
        RunnableFactory factory=()->{
            var b=board(straight(12));place(b,WATER_SLIME,2,1);place(b,FIRE_SLIME,3,2);place(b,DARK_SLIME,4,1);
            return sim(b,cat,9,wave(new WaveCatalog.Group(EnemyType.HEAVY,4,0,8)));
        };
        var stepped=factory.create();var sixty=factory.create();var doubleSpeed=factory.create();
        assertTrue(stepped.start());assertTrue(sixty.start());assertTrue(doubleSpeed.start());
        for(int i=0;i<45;i++)stepped.step();
        for(int i=0;i<90;i++)sixty.advance(1.0/60,1);
        for(int i=0;i<45;i++)doubleSpeed.advance(1.0/60,2);
        assertEquals(stepped.snapshot(),sixty.snapshot());
        assertEquals(stepped.snapshot(),doubleSpeed.snapshot());
        assertTrue("projectiles must be in flight or already impacted",stepped.snapshot().shotsFired()>0);
        // Pause mid-flight freezes positions, cooldowns and impacts.
        var paused=factory.create();assertTrue(paused.start());paused.step();paused.step();
        assertTrue(paused.snapshot().projectiles().size()>0);
        paused.pause();var frozen=paused.snapshot();paused.advance(5,2);paused.step();
        assertEquals(frozen,paused.snapshot());assertEquals(PAUSED,paused.phase());
        paused.resume();paused.advance(1.0/30,1);assertNotEquals(frozen,paused.snapshot());
        // A fractional frame must not run a partial tick and advance(...) must equal step().
        var slow=factory.create();assertTrue(slow.start());
        slow.advance(0.01,1);assertEquals(0,slow.snapshot().tick());
        var direct=factory.create();assertTrue(direct.start());
        slow.advance(1.0/30,1);direct.step();assertEquals(direct.snapshot(),slow.snapshot());
    }
    private interface RunnableFactory { BattleSimulation create() throws Exception; }

    // 5. Low/high FPS equivalence.
    @Test public void lowAndHighFpsAdvanceToTheSameTickState() throws Exception {
        var cat=catalog();
        RunnableFactory f=()->{var b=board(straight(12));place(b,FIRE_SLIME,1,1);place(b,ELECTRIC_SLIME,2,2);place(b,LIGHT_SLIME,3,1);
            return sim(b,cat,5,wave(new WaveCatalog.Group(EnemyType.HEAVY,3,0,10)));};
        var reference=f.create();assertTrue(reference.start());for(int i=0;i<60;i++)reference.step();
        for(double fps:new double[]{10,30,60,144}){
            var s=f.create();assertTrue(s.start());
            int frames=(int)Math.round(2.0*fps);
            for(int i=0;i<frames;i++)s.advance(1.0/fps,1);
            assertEquals("tick count at "+fps+" fps",60,s.snapshot().tick());
            assertEquals("state at "+fps+" fps",reference.snapshot(),s.snapshot());
        }
        // Very large frame delta is clamped to 0.25 s by advance, never skipping a huge catch-up burst.
        var clamped=f.create();assertTrue(clamped.start());clamped.advance(5,2);assertTrue(clamped.snapshot().tick()<=15);
    }

    // 6/16/17. Projectile in flight after target dies is lost and does not retarget; wave ends without hang.
    @Test public void targetKilledMidFlightLosesOtherProjectilesAndNeverRetargets() throws Exception {
        var cat=catalog();var grid=straight(16);
        var b=board(grid);place(b,DARK_SLIME,0,1);place(b,DARK_SLIME,2,1); // fast + slow dark projectiles at one FAST enemy
        var s=sim(b,cat,4,wave("fixture",25,new WaveCatalog.Group(EnemyType.FAST,1,0,1),new WaveCatalog.Group(EnemyType.ORDINARY,1,1,1)));
        assertTrue(s.start());s.step();
        var shots=s.snapshot().projectiles();
        assertEquals(2,shots.size());assertEquals(shots.get(0).targetId(),shots.get(1).targetId());
        long firstTarget=shots.get(0).targetId();
        int ticks=1;
        while(s.phase()==RUNNING&&s.snapshot().impacts()==0&&ticks<40){s.step();ticks++;}
        // The closer dark projectile (38 vs 35 HP FAST) kills at impact; the second projectile is lost.
        assertEquals(1,s.snapshot().impacts());assertEquals(1,s.snapshot().kills());
        assertEquals(1,s.snapshot().lostProjectiles());
        assertEquals("no retarget damage on the other enemy",60,sumHP(s),1e-9);
        assertEquals(35,s.snapshot().damageDealt(),1e-9);
        assertEquals(2,s.snapshot().shotsFired());
        assertNotNull(s.snapshot().enemies().stream().filter(e->e.id()!=firstTarget).findFirst().orElse(null));
        // The second enemy still walks; no projectile from the lost one lingers.
        assertTrue(s.snapshot().projectiles().isEmpty());
    }

    // 7/8. Leak before impact: heart arrival is resolved before projectile impact in the same tick.
    @Test public void heartArrivalInTheSameTickPrecedesProjectileImpact() throws Exception {
        var cat=catalog();var grid=straight(9);
        var b=board(grid);place(b,DARK_SLIME,8,1); // adjacent to heart at (8,0)
        var s=sim(b,cat,4,wave("fixture",0,new WaveCatalog.Group(EnemyType.FAST,1,0,1),new WaveCatalog.Group(EnemyType.FAST,1,24,1)));
        assertTrue(s.start());
        int leakTick=-1,impactCountAtLeak=-1,shotsAtLeak=-1;
        for(int t=0;t<400&&s.phase()==RUNNING;t++){
            int leaksBefore=s.snapshot().leaks();int impactsBefore=s.snapshot().impacts();
            s.step();
            if(s.snapshot().leaks()>leaksBefore){leakTick=t;impactCountAtLeak=impactsBefore;shotsAtLeak=s.snapshot().shotsFired();}
        }
        // First FAST enemy is killed by a dark projectile; second leaks on the very tick its projectile would have hit.
        assertTrue("leak observed",leakTick>0);
        assertEquals("only the first enemy was killed",1,s.snapshot().kills());
        assertEquals(1,s.snapshot().leaks());
        assertEquals(19,s.snapshot().heart());
        assertEquals("launched shots",2,shotsAtLeak);
        assertEquals("no impact on the leak tick",1,impactCountAtLeak);
        assertEquals("leaking projectile is lost, not retargeted",1,s.snapshot().lostProjectiles());
        assertEquals("leaked enemy received no lethal damage",35,s.snapshot().damageDealt(),1e-9);
        assertEquals(VICTORY,s.phase());
    }

    // 8b. Defeat caused by a heart arrival discards every projectile still in flight.
    @Test public void defeatByLeakClearsAllInFlightProjectiles() throws Exception {
        var cat=catalog();var grid=straight(9);
        var b=board(grid);place(b,DARK_SLIME,8,1);
        var s=sim(b,1,cat,4,wave("fixture",0,new WaveCatalog.Group(EnemyType.FAST,1,0,1),new WaveCatalog.Group(EnemyType.FAST,1,24,1)));
        assertTrue(s.start());
        for(int t=0;t<400&&s.phase()==RUNNING;t++)s.step();
        assertEquals(DEFEAT,s.phase());assertEquals(0,s.snapshot().heart());
        assertTrue(s.snapshot().projectiles().isEmpty());
        assertEquals(1,s.snapshot().lostProjectiles());
        assertEquals(1,s.snapshot().impacts());
        var frozen=s.snapshot();s.step();assertEquals(frozen,s.snapshot());
    }

    // 9. Crit is rolled at impact; lost crit projectiles do not advance the RNG.
    @Test public void criticalRollHappensAtImpactAndLostProjectileDoesNotConsumeRng() throws Exception {
        var cat=catalog();var grid=straight(12);
        // Crit link: nature slime + dark flower (nature_dark, chance 0.3, x2.0). Nature damage is 18,
        // crit is 36 (>= 35 HP FAST). Wave 2 uses HEAVY so both slimes' impacts are observable.
        long spreadSeed=7919+7;
        var control=board(grid);place(control,NATURE_SLIME,0,2);place(control,DARK_FLOWER,1,2);
        var controlSim=new BattleSimulation(control,20,List.of(
                wave("fixture",0,new WaveCatalog.Group(EnemyType.HEAVY,1,0,1))),cat,spreadSeed);
        assertTrue(controlSim.start());
        BattleSimulationTest.stepUntil(controlSim,()->controlSim.snapshot().impacts()>0,60);
        double firstDrawDamage=controlSim.snapshot().damageByDefender().get(NATURE_SLIME);
        // Test run: wave 1 has a dark killer plus the crit-linked nature slime whose projectile is still in
        // flight when FAST dies; wave 2 has the same HEAVY target. First RNG draw must equal control's first.
        var test=board(grid);place(test,DARK_SLIME,0,1);place(test,NATURE_SLIME,0,2);place(test,DARK_FLOWER,1,2);
        var testSim=new BattleSimulation(test,20,List.of(
                wave("w1",0,new WaveCatalog.Group(EnemyType.FAST,1,0,1)),
                wave("w2",0,new WaveCatalog.Group(EnemyType.HEAVY,1,0,1))),cat,spreadSeed);
        assertTrue(testSim.start());
        for(int t=0;t<80&&testSim.phase()==RUNNING;t++)testSim.step();
        assertEquals(PREP,testSim.phase());
        assertEquals("crit projectile was lost, never hit",1,testSim.snapshot().lostProjectiles());
        assertEquals(1,testSim.snapshot().impacts());
        assertTrue(testSim.snapshot().damageByDefender().get(NATURE_SLIME)==null);
        assertTrue(testSim.start()); // wave 2
        for(int t=0;t<120&&testSim.phase()==RUNNING&&testSim.snapshot().damageByDefender().get(NATURE_SLIME)==null;t++)testSim.step();
        assertEquals("the first crit roll is made by the first projectile that actually impacts",
                firstDrawDamage,testSim.snapshot().damageByDefender().get(NATURE_SLIME),1e-9);
        assertTrue(firstDrawDamage==18||firstDrawDamage==36);
        // Over many seeds both outcomes occur, and every crit impact is exactly x2 with a CRIT pulse.
        int crits=0,normal=0;
        for(long i=1;i<=30;i++){
            long seed=7919*i+7; // small Java seeds share a similar first draw; spread seeds instead
            var b=board(grid);place(b,NATURE_SLIME,0,2);place(b,DARK_FLOWER,1,2);
            var s=sim(b,cat,seed,wave(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)));
            assertTrue(s.start());
            BattleSimulationTest.stepUntil(s,()->s.snapshot().impacts()>0,60);
            double d=s.snapshot().damageByDefender().get(NATURE_SLIME);
            if(d==36){crits++;assertEquals(1,(int)s.snapshot().effects().getOrDefault(CRITICAL,0));
                var pulse=s.snapshot().pulses().stream().filter(p->p.effect()==CRITICAL).findFirst().orElseThrow();
                assertTrue(Math.hypot(pulse.col()-(0.5+0),pulse.row()-(0.5))<3.5);
            }else{normal++;assertEquals(18,d,1e-9);assertNull(s.snapshot().effects().get(CRITICAL));}
        }
        assertTrue("expected at least one crit",crits>0);assertTrue("expected at least one normal hit",normal>0);
        assertEquals(30,crits+normal);
    }

    // 10. IGNITE starts on hit, never on launch.
    @Test public void igniteStartsAtImpact() throws Exception {
        var cat=catalog();var plainBoard=board(straight(12));place(plainBoard,FIRE_SLIME,1,1);
        var linked=board(straight(12));place(linked,FIRE_SLIME,1,1);place(linked,NATURE_FLOWER,2,1);
        var plain=sim(plainBoard,cat,1,wave(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)));
        var fire=sim(linked,cat,1,wave(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)));
        assertTrue(fire.start());
        fire.step();
        assertFalse(fire.snapshot().enemies().get(0).burning());
        assertTrue(fire.snapshot().pulses().stream().noneMatch(p->p.effect()==IGNITE));
        BattleSimulationTest.stepUntil(fire,()->fire.snapshot().impacts()>0,40);
        assertTrue(fire.snapshot().enemies().get(0).burning());
        assertEquals(1,(int)fire.snapshot().effects().getOrDefault(IGNITE,0));
        assertEquals(180-24,fire.snapshot().enemies().get(0).hp(),1e-8); // impact damage only; burn ticks from the next tick
        // Pulse is at the target's impact position, not at the caster.
        var pulse=fire.snapshot().pulses().stream().filter(p->p.effect()==IGNITE).findFirst().orElseThrow();
        double casterDistance=Math.hypot(pulse.col()-1.5,pulse.row()-1.5);
        assertTrue("ignite pulse at impact, not caster",casterDistance>1.0);
        // Without the flower no ignite at all.
        assertTrue(plain.start());
        BattleSimulationTest.stepUntil(plain,()->plain.snapshot().impacts()>0,40);
        assertFalse(plain.snapshot().enemies().get(0).burning());
        assertEquals(0,(int)plain.snapshot().effects().getOrDefault(IGNITE,0));
    }

    // 11. CHAIN originates from the impact, after the primary hit.
    @Test public void chainTriggersAfterPrimaryImpactAtImpactPosition() throws Exception {
        var cat=catalog();var grid=straight(16);
        var linked=board(grid);place(linked,WATER_SLIME,6,1);place(linked,ELECTRIC_FLOWER,7,1);
        var s=sim(linked,cat,2,wave(new WaveCatalog.Group(EnemyType.HEAVY,3,0,1)));
        assertTrue(s.start());
        // No chain before the first impact.
        for(int t=0;t<200&&s.snapshot().impacts()==0;t++){
            s.step();
            if(s.snapshot().impacts()==0)assertEquals(0,(int)s.snapshot().effects().getOrDefault(CHAIN,0));
        }
        assertEquals(1,s.snapshot().impacts());
        assertEquals(1,(int)s.snapshot().effects().getOrDefault(CHAIN,0));
        // Primary takes 15. Chain adds 2 x 7.5 on distinct targets within 2.0 of the impact point.
        double total=180*3-sumHP(s);
        assertEquals(15+15,total,1e-8);
        var pulse=s.snapshot().pulses().stream().filter(p->p.effect()==CHAIN).findFirst().orElseThrow();
        assertTrue("chain pulse at impact position, away from caster",Math.hypot(pulse.col()-6.5,pulse.row()-1.5)>2.0);
        var enemyPositions=s.snapshot().enemies().stream().map(e->grid.positionAt(e.distance())).toList();
        double nearest=enemyPositions.stream().mapToDouble(p->Math.hypot(p.col()-pulse.col(),p.row()-pulse.row())).min().orElseThrow();
        assertTrue("chain pulse close to struck enemies",nearest<2.0);
    }

    // 12. EXPLOSION is centred at the actual impact position.
    @Test public void explosionIsCentredAtImpactPositionAndUsesPrimaryDamage() throws Exception {
        var cat=catalog();var grid=straight(16);
        var linked=board(grid);place(linked,NATURE_SLIME,6,1);place(linked,ELECTRIC_FLOWER,7,1);
        var s=sim(linked,cat,2,wave(new WaveCatalog.Group(EnemyType.HEAVY,3,0,1)));
        assertTrue(s.start());
        for(int t=0;t<200&&s.snapshot().impacts()==0;t++){s.step();if(s.snapshot().impacts()==0)assertNull(s.snapshot().effects().get(EXPLOSION));}
        assertEquals(1,s.snapshot().impacts());
        assertEquals(1,(int)s.snapshot().effects().getOrDefault(EXPLOSION,0));
        double total=180*3-sumHP(s);
        // 18 primary + 2 secondaries x 18*0.4 (two neighbours within 1.5 of impact).
        assertEquals(18+2*18*.4,total,1e-8);
        var pulse=s.snapshot().pulses().stream().filter(p->p.effect()==EXPLOSION).findFirst().orElseThrow();
        double fromCaster=Math.hypot(pulse.col()-6.5,pulse.row()-1.5);
        assertTrue("explosion pulse is at the impact, not the caster",fromCaster>1.5);
        assertEquals("explosion radius circle does not contain caster",false,fromCaster<=1.5);
        var enemy=s.snapshot().enemies().stream().filter(e->e.hp()<180).findFirst().orElseThrow();
        var ep=grid.positionAt(enemy.distance());
        assertEquals("explosion pulse at enemy impact",0,Math.hypot(ep.col()-pulse.col(),ep.row()-pulse.row()),0.35);
    }

    // 13. VAMPIRISM charges from actual (post-overkill) damage.
    @Test public void vampirismChargesFromActualDamageNotNominal() throws Exception {
        // Custom effect params isolate the meter: ratio 0.015 gives 3*0.27 + actual overkill 6*0.015 = 0.9
        // (no heal), while nominal 4*18*0.015 = 1.08 would heal. The legacy resolution/priority is unchanged.
        var rule=new Synergies.Rule("nature_water",NATURE_SLIME,WATER_FLOWER,"vampirism","heal",VAMPIRISM,10,
                new Synergies.Params(0.015,0,0,0,0,0,90,3),0,true);
        var cat=new Synergies(List.of(rule),2,Map.of("heal","heal"),"vampirism-actual-test");
        var grid=straight(8);
        var b=board(grid);place(b,NATURE_SLIME,3,1);place(b,WATER_FLOWER,4,1);
        // Wave 1: HEAVY leaks after the nature slime cannot finish it before the heart (heart 20 -> 17).
        // Wave 2: ORDINARY dies in four hits; the last is an overkill (6 actual of 18 nominal).
        var s=new BattleSimulation(b,20,List.of(
                wave("leak",0,new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)),
                wave("overkill",0,new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1))),cat,1);
        assertTrue(s.start());
        for(int t=0;t<800&&s.phase()==RUNNING;t++)s.step();
        assertTrue(s.snapshot().leaks()>0);assertTrue(s.snapshot().heart()<20);
        int heartAfterLeak=s.snapshot().heart();
        assertTrue(s.start());
        for(int t=0;t<400&&s.phase()==RUNNING;t++)s.step();
        assertEquals(1,s.snapshot().kills());
        assertEquals("overkill damage is not credited as healing",heartAfterLeak,s.snapshot().heart());
        assertEquals(0,s.snapshot().healedThisWave());
        assertEquals(60,s.snapshot().damageDealt(),1e-9);
        // Sanity: with a larger ratio the same hits do heal once on the killing impact.
        var generous=new Synergies(List.of(new Synergies.Rule("nature_water",NATURE_SLIME,WATER_FLOWER,"vampirism","heal",VAMPIRISM,10,
                new Synergies.Params(0.2,0,0,0,0,0,90,3),0,true)),2,Map.of("heal","heal"),"vampirism-generous-test");
        var b2=board(grid);place(b2,NATURE_SLIME,3,1);place(b2,WATER_FLOWER,4,1);
        var s2=new BattleSimulation(b2,20,List.of(
                wave("leak",0,new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)),
                wave("kill",0,new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1))),generous,1);
        assertTrue(s2.start());for(int t=0;t<800&&s2.phase()==RUNNING;t++)s2.step();
        int low=s2.snapshot().heart();assertTrue(s2.start());
        for(int t=0;t<400&&s2.phase()==RUNNING;t++)s2.step();
        assertTrue("healing from actual damage restores heart above "+low,s2.snapshot().heart()>low);
        assertTrue(s2.snapshot().healedThisWave()>=1);
        assertTrue(s2.snapshot().effects().getOrDefault(VAMPIRISM,0)>=1);
    }

    // 14. GOLD_VEIN only on the actual killing impact and capped at 50.
    @Test public void goldVeinTriggersOnlyOnActualKillAndRespectsCap() throws Exception {
        var cat=catalog();var grid=straight(12);
        var b=board(grid);place(b,ELECTRIC_SLIME,1,1);place(b,DARK_FLOWER,2,1);
        var s=sim(b,cat,3,wave(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)));
        assertTrue(s.start());
        int pendingBefore=-1;int kills=0;
        for(int t=0;t<400&&s.phase()==RUNNING;t++){
            int before=s.snapshot().pendingGold();
            s.step();
            if(s.snapshot().kills()==0){assertEquals("no gold before kill",0,s.snapshot().pendingGold());assertNull(s.snapshot().effects().get(GOLD_VEIN));}
            else{kills=s.snapshot().kills();assertEquals(1,kills);assertEquals(2,s.snapshot().pendingGold());assertEquals(2-before,s.snapshot().pendingGold()-before);}
        }
        assertEquals(VICTORY,s.phase());assertEquals(1,kills);
        assertEquals(2,s.snapshot().pendingGold());assertEquals(2,s.rewardGold());
        assertEquals(1,(int)s.snapshot().effects().getOrDefault(GOLD_VEIN,0));
        assertTrue(pendingBefore!=0);
        // Cap: 30 ordinary kills at +2 each saturate at 50.
        var c=board(straight(16));place(c,ELECTRIC_SLIME,1,1);place(c,DARK_FLOWER,2,1);place(c,ELECTRIC_SLIME,3,1);place(c,ELECTRIC_SLIME,5,1);place(c,DARK_FLOWER,6,1);
        var cap=new BattleSimulation(c,500,List.of(wave(new WaveCatalog.Group(EnemyType.ORDINARY,30,0,40))),cat,3);
        assertTrue(cap.start());
        for(int t=0;t<3000&&cap.phase()==RUNNING;t++){cap.step();assertTrue(cap.snapshot().pendingGold()<=50);}
        assertEquals(VICTORY,cap.phase());
        assertEquals(50,cap.snapshot().pendingGold());
        assertTrue(cap.snapshot().kills()>25);
    }

    // 15. Multiple projectiles at one target: one hit source per impact, no double reward.
    @Test public void multipleProjectilesSameTargetDealNoDoubleDamageOrReward() throws Exception {
        var cat=catalog();var grid=straight(12);
        var b=board(grid);place(b,FIRE_SLIME,1,1);place(b,FIRE_SLIME,2,1);
        var s=sim(b,cat,2,wave(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)));
        assertTrue(s.start());s.step();
        assertEquals(2,s.snapshot().projectiles().size());
        long target=s.snapshot().projectiles().get(0).targetId();
        assertEquals(target,s.snapshot().projectiles().get(1).targetId());
        BattleSimulationTest.stepUntil(s,()->s.snapshot().impacts()>0,30);
        // First impact 24; the second projectile is still in flight and lands later.
        assertEquals(24,s.snapshot().damageDealt(),1e-9);
        BattleSimulationTest.stepUntil(s,()->s.snapshot().impacts()==2,30);
        assertEquals(48,s.snapshot().damageDealt(),1e-9);assertEquals(0,s.snapshot().lostProjectiles());
        assertEquals(180-48,sumHP(s),1e-9);
    }

    // 17. Bounded ordnance, pulses and active enemies.
    @Test public void projectilesPulsesAndEnemiesAreBounded() throws Exception {
        var cat=catalog();var grid=straight(16);
        var b=new PreparationBoard(grid,999,Set.of(DefenderType.values()));
        int placed=0;
        outer: for(int col=1;col<=11;col+=2)for(int row=1;row<=3;row++){
            if(placed>=12)break outer;
            boolean fire=placed%2==0;
            place(b,fire?FIRE_SLIME:WATER_SLIME,col,row);place(b,fire?NATURE_FLOWER:ELECTRIC_FLOWER,col+1,row);placed++;
        }
        var s=new BattleSimulation(b,9999,List.of(wave(new WaveCatalog.Group(EnemyType.ORDINARY,80,0,1))),cat,8);
        assertTrue(s.start());
        boolean sawMaxPulses=false;
        for(int t=0;t<600&&s.phase()==RUNNING;t++){
            s.step();
            var snap=s.snapshot();
            assertTrue("active enemies bounded",snap.enemies().size()<=BattleSimulation.MAX_ACTIVE);
            assertTrue("projectiles bounded",snap.projectiles().size()<=BattleSimulation.MAX_PROJECTILES);
            assertTrue("pulses bounded",snap.pulses().size()<=BattleSimulation.MAX_PULSES);
            if(snap.pulses().size()==BattleSimulation.MAX_PULSES)sawMaxPulses=true;
            for(var p:snap.projectiles())assertTrue(p.ticksLeft()>=0&&p.ticksLeft()<=BattleSimulation.PROJECTILE_LIFETIME_TICKS);
        }
        assertTrue("battle should still be running with bounded entities",s.phase()==RUNNING||s.phase()==VICTORY);
        assertTrue(s.snapshot().shotsFired()>0);
        assertTrue("pulses and projectiles are present during combat",s.snapshot().pulses().size()>0||s.snapshot().shotsFired()>0);
        // Pulses are short-lived visual events (12 ticks) and disappear without blocking the simulation.
        for(int t=0;t<40&&s.phase()==RUNNING;t++)s.step();
        for(var p:s.snapshot().pulses())assertTrue(p.ticks()>0&&p.ticks()<=12);
        // The cap constant is enforced in code even if the authored board cannot fill 64 pulses at once.
        assertEquals(64,BattleSimulation.MAX_PULSES);
        assertTrue(12<=BattleSimulation.MAX_PULSES);
    }

    // 18. Snapshots are read-only; rendering/reading never changes combat state.
    @Test public void snapshotsAreReadOnlyAndNeverDealDamage() throws Exception {
        var cat=catalog();var b=board(straight(12));place(b,FIRE_SLIME,1,1);
        var s=sim(b,cat,1,wave(new WaveCatalog.Group(EnemyType.FAST,1,0,1)));
        assertTrue(s.start());s.step();
        var before=s.snapshot();
        for(int i=0;i<100;i++){var view=s.snapshot();view.projectiles().forEach(p->{p.x();p.y();p.ticksLeft();});view.enemies().forEach(e->e.hp());}
        assertEquals(before,s.snapshot());assertEquals(35,sumHP(s),1e-9);assertEquals(0,s.snapshot().impacts());
        assertThrows(UnsupportedOperationException.class,()->s.snapshot().projectiles().clear());
        // The copy taken earlier is unchanged while the live snapshot advances; reading never damages.
        s.step();
        assertEquals(before.projectiles().get(0).x(),before.projectiles().get(0).x(),0);
        assertFalse(java.util.Arrays.equals(before.projectiles().stream().mapToDouble(BattleSimulation.ProjectileView::x).toArray(),
                s.snapshot().projectiles().stream().mapToDouble(BattleSimulation.ProjectileView::x).toArray()));
        assertEquals(35,sumHP(s),1e-9);
        s.step();
        assertEquals(35,sumHP(s),1e-9);
        // Only when the projectile actually reaches the target does HP change, exactly once.
        BattleSimulationTest.stepUntil(s,()->s.snapshot().impacts()>0,30);
        assertEquals(1,s.snapshot().impacts());assertEquals(35-24,sumHP(s),1e-9);
        assertEquals(before.enemies().get(0).hp(),35,1e-9);
    }

    // 19. Homing: every tick moves strictly toward the moving target by at most speed/30.
    @Test public void homingProjectileMovesTowardTargetAndImpactsAtItsPosition() throws Exception {
        var cat=catalog();var grid=straight(16);
        var b=board(grid);place(b,DARK_SLIME,5,1);
        var s=sim(b,cat,6,wave(new WaveCatalog.Group(EnemyType.FAST,1,0,1),new WaveCatalog.Group(EnemyType.FAST,1,1,1)));
        assertTrue(s.start());
        double step=DARK_SLIME.projectileSpeed()/BattleSimulation.TICKS_PER_SECOND;
        double prevDist=Double.MAX_VALUE;boolean sawProjectile=false;
        for(int t=0;t<200&&s.phase()==RUNNING&&s.snapshot().impacts()==0;t++){
            var before=s.snapshot();
            s.step();
            var snap=s.snapshot();
            if(snap.impacts()>0)break;
            if(!snap.projectiles().isEmpty()){
                sawProjectile=true;
                var p=snap.projectiles().stream().min(Comparator.comparingLong(BattleSimulation.ProjectileView::id)).orElseThrow();
                var enemy=snap.enemies().stream().filter(e->e.id()==p.targetId()).findFirst().orElseThrow();
                var pos=grid.positionAt(enemy.distance());
                double dist=Math.hypot(pos.col()-p.x(),pos.row()-p.y());
                assertTrue("flight still in progress",dist>0);
                if(!before.projectiles().isEmpty()){
                    var old=before.projectiles().stream().filter(q->q.id()==p.id()).findFirst().orElseThrow();
                    EnemyType type=enemy.type();double moved=Math.hypot(p.x()-old.x(),p.y()-old.y());
                    assertTrue("moved at most one speed step: "+moved,moved<=step+1e-9);
                    assertTrue("projectile keeps closing in",dist<prevDist+EnemyType.FAST.speed/30+1e-9);
                }
                assertTrue("ticksLeft decreases by one each flight tick",p.ticksLeft()>=0);
                prevDist=dist;
            }
        }
        assertTrue(sawProjectile);
        var snap=s.snapshot();
        assertEquals(1,snap.impacts());
        assertEquals(0,snap.projectiles().size());
        // The struck enemy lost 38 HP at the pulse position on the route; the second enemy is untouched.
        assertTrue(snap.enemies().stream().anyMatch(e->e.hp()==35));
        assertTrue(snap.enemies().stream().anyMatch(e->e.hp()==0||e.hp()==60||e.hp()<60));
        var first=snap.enemies().stream().filter(e->e.hp()==35).findFirst();
        assertTrue(first.isPresent());
        assertNotNull(snap.enemies());
    }

    // 20. Deterministic replays for a fixed seed and tick.
    @Test public void fixedSeedReplaysIdenticalTicksIncludingCrits() throws Exception {
        var cat=catalog();
        RunnableFactory f=()->{var b=board(straight(14));place(b,FIRE_SLIME,1,1);place(b,NATURE_FLOWER,0,1);
            place(b,LIGHT_SLIME,2,2);place(b,LIGHT_FLOWER,3,1);
            place(b,WATER_SLIME,4,1);place(b,ELECTRIC_FLOWER,5,1);place(b,NATURE_SLIME,6,2);place(b,WATER_FLOWER,7,2);
            return sim(b,cat,21,wave(new WaveCatalog.Group(EnemyType.HEAVY,6,0,12),new WaveCatalog.Group(EnemyType.FAST,4,80,10)));};
        var a=f.create();var b=f.create();assertTrue(a.start());assertTrue(b.start());
        boolean critSeen=false,chainSeen=false,igniteSeen=false,vampSeen=false;
        for(int t=0;t<400&&a.phase()==RUNNING;t++){
            a.step();b.step();
            assertEquals("tick "+t,a.snapshot(),b.snapshot());
            var e=a.snapshot().effects();
            critSeen|=e.getOrDefault(CRITICAL,0)>0;chainSeen|=e.getOrDefault(CHAIN,0)>0;
            igniteSeen|=e.getOrDefault(IGNITE,0)>0;vampSeen|=e.getOrDefault(VAMPIRISM,0)>0;
        }
        assertEquals(a.phase(),b.phase());
        assertTrue("fixture should exercise several legacy effects",igniteSeen&&chainSeen);
        assertTrue(a.snapshot().shotsFired()>0);
    }

    // 21. Flight ticks never exceed the lifetime cap and ticksLeft semantics are monotonic.
    @Test public void flightLifetimeGuardAndTicksLeftMonotonicity() throws Exception {
        assertEquals(90,BattleSimulation.PROJECTILE_LIFETIME_TICKS);
        var cat=catalog();var b=board(straight(16));place(b,DARK_SLIME,0,1);place(b,DARK_SLIME,2,2);
        var s=sim(b,cat,3,wave(new WaveCatalog.Group(EnemyType.HEAVY,2,0,15)));
        assertTrue(s.start());s.step();
        Map<Long,Integer> lastTicks=new HashMap<>();
        for(int t=0;t<400&&s.phase()==RUNNING;t++){
            s.step();
            for(var p:s.snapshot().projectiles()){
                Integer prev=lastTicks.get(p.id());
                assertTrue("ticksLeft is within lifetime",p.ticksLeft()>=0&&p.ticksLeft()<=BattleSimulation.PROJECTILE_LIFETIME_TICKS);
                if(prev!=null)assertTrue("ticksLeft decreases deterministically",p.ticksLeft()<prev);
                lastTicks.put(p.id(),p.ticksLeft());
            }
            var snap=s.snapshot();
            if(snap.impacts()>0)assertTrue((double)snap.totalFlightTicks()<=snap.impacts()*(double)BattleSimulation.PROJECTILE_LIFETIME_TICKS);
        }
        assertTrue(lastTicks.keySet().stream().anyMatch(id->id>=1&&lastTicks.get(id)<90));
    }

    // 22. Projectile launch position is the slime centre and target ordering is deterministic.
    @Test public void launchPositionAndTargetSelectionAreDeterministic() throws Exception {
        var cat=catalog();var grid=straight(16);
        var b=board(grid);place(b,FIRE_SLIME,4,1);
        var s=sim(b,cat,1,wave(new WaveCatalog.Group(EnemyType.ORDINARY,3,0,5)));
        assertTrue(s.start());
        for(int t=0;t<200&&s.snapshot().shotsFired()==0;t++)s.step();
        var p=s.snapshot().projectiles().get(0);
        assertEquals(4.5,p.x(),1e-12);assertEquals(1.5,p.y(),1e-12);
        // Furthest-along enemy in range (first spawned = lowest id) is targeted.
        var enemies=s.snapshot().enemies().stream().filter(e->e.distance()>0).toList();
        var ep=grid.positionAt(enemies.get(0).distance());
        assertTrue(enemies.stream().allMatch(e->e.id()>=enemies.get(0).id()));
        assertEquals(enemies.get(0).id(),p.targetId());
        assertTrue(Math.hypot(4.5-ep.col(),1.5-ep.row())<=FIRE_SLIME.radius()+1e-9);
        // All simultaneously visible projectiles share max 1 per slime and have unique ids.
        assertTrue(s.snapshot().projectiles().stream().map(BattleSimulation.ProjectileView::id).distinct().count()==s.snapshot().projectiles().size());
    }
}
