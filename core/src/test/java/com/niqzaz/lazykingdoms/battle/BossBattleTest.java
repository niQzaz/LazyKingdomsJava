package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.*;
import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.content.EnemyType.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase.*;

public class BossBattleTest {
    private static Cell c(int x,int y){return new Cell(x,y);}
    private static Grid grid(int width,boolean two){
        var a=new ArrayList<Cell>();var b=new ArrayList<Cell>();
        for(int x=0;x<width;x++){a.add(c(x,0));b.add(c(x,1));}
        b.add(c(width-1,0));
        return two?Grid.withRoutes(width,3,List.of(a,b),Set.of()):new Grid(width,3,a,Set.of());
    }
    private static PreparationBoard board(Grid grid){return new PreparationBoard(grid,600,Set.of(DefenderType.values()),Map.of());}
    private static WaveCatalog.Wave wave(WaveCatalog.Group... groups){return new WaveCatalog.Wave("boss_fixture",List.of(groups),0);}
    private static WaveCatalog.Group boss(int n,int tick,int interval,int route){return new WaveCatalog.Group(BOSS,n,tick,interval,route);}
    private static Synergies empty(){
        // Catalogs cannot be empty; this recipe is never active in these fixtures.
        return new Synergies(List.of(rule(FIRE_SLIME,NATURE_FLOWER,Synergies.Effect.IGNITE,new Synergies.Params(.35,90,0,0,0,0,0,0))));
    }
    private static BattleSimulation battle(PreparationBoard b,int heart,WaveCatalog.Wave w,Synergies synergies,boolean instant){
        return new BattleSimulation(b,heart,List.of(w),synergies,42,Map.of(),instant);
    }
    private static void place(PreparationBoard b,DefenderType type,int x,int y){assertEquals(PreparationBoard.Outcome.OK,b.place(type,c(x,y)));}
    private static BattleSimulation.EnemyView first(BattleSimulation s){return s.snapshot().enemies().stream().filter(e->e.type()==BOSS).findFirst().orElseThrow();}
    private static void advanceTo(BattleSimulation s,int tick){while(s.snapshot().tick()<tick&&s.phase()==RUNNING)s.step();assertEquals(tick,s.snapshot().tick());}
    private static void finish(BattleSimulation s){for(int i=0;i<5000&&s.phase()==RUNNING;i++)s.step();assertNotEquals(RUNNING,s.phase());}
    private static Synergies.Rule rule(DefenderType slime,DefenderType flower,Synergies.Effect effect,Synergies.Params params){
        return new Synergies.Rule("boss_fixture_rule",slime,flower,effect,1,params);
    }
    @Test public void actualSpawnHasIndependentFourSecondWindows(){
        var b=board(grid(32,true));place(b,NATURE_FLOWER,0,2);
        var s=battle(b,20,wave(boss(1,0,1,0),boss(1,60,1,1)),empty(),false);
        assertTrue(s.start());s.step();
        assertEquals(new BattleSimulation.BossState(true,119),first(s).boss());
        advanceTo(s,119);assertEquals(new BattleSimulation.BossState(true,1),first(s).boss());
        advanceTo(s,120);assertEquals(new BattleSimulation.BossState(false,120),first(s).boss());
        var second=s.snapshot().enemies().get(1);assertEquals(1,second.routeIndex());
        assertEquals(new BattleSimulation.BossState(true,60),second.boss());
        advanceTo(s,240);assertEquals(new BattleSimulation.BossState(true,120),first(s).boss());
        assertEquals(new BattleSimulation.BossState(false,60),s.snapshot().enemies().get(1).boss());
    }
    @Test public void projectileUsesShieldAtImpactNotAtFiring(){
        var b=board(grid(32,false));place(b,WATER_SLIME,3,2);
        var s=battle(b,20,wave(boss(1,0,1,0)),empty(),false);assertTrue(s.start());
        Map<Long,Boolean> launchShield=new HashMap<>();
        boolean crossed=false;int shieldHits=0,openHits=0;
        for(int i=0;i<250;i++){
            var before=s.snapshot();s.step();var after=s.snapshot();
            for(var p:after.projectiles())launchShield.putIfAbsent(p.id(),before.tick()<120||before.tick()>=240);
            int impacts=after.impacts()-before.impacts();
            if(impacts>0){
                assertEquals(1,impacts);
                boolean shield=before.tick()<120||before.tick()>=240;
                double amount=after.damageDealt()-before.damageDealt();
                assertEquals(shield?7.5:15,amount,1e-8);
                assertEquals(amount,after.hits().get(after.hits().size()-1).damage(),1e-8);
                if(shield)shieldHits++;else openHits++;
                if(!shield&&before.projectiles().stream().anyMatch(p->Boolean.TRUE.equals(launchShield.get(p.id()))&&after.projectiles().stream().noneMatch(q->q.id()==p.id())))crossed=true;
            }
        }
        assertTrue(shieldHits>0&&openHits>0);assertTrue("projectile crossed shield boundary",crossed);
    }
    @Test public void shieldAlsoMitigatesBurnAndOpenWindowRestoresItsDamage(){
        var b=board(grid(32,false));place(b,FIRE_SLIME,1,1);place(b,NATURE_FLOWER,0,1);
        var cat=new Synergies(List.of(rule(FIRE_SLIME,NATURE_FLOWER,Synergies.Effect.IGNITE,new Synergies.Params(1,90,0,0,0,0,0,0))));
        var s=battle(b,20,wave(boss(1,0,1,0)),cat,true);assertTrue(s.start());s.step();
        assertEquals(588,first(s).hp(),1e-8);s.step();assertEquals(587.6,first(s).hp(),1e-8);
        advanceTo(s,119);double hp=first(s).hp();s.step();assertEquals(.4,hp-first(s).hp(),1e-8);
        hp=first(s).hp();s.step();assertEquals(24.8,hp-first(s).hp(),1e-8);
    }
    @Test public void criticalIsMitigatedAfterMultiplier(){
        var b=board(grid(32,false));place(b,FIRE_SLIME,0,1);place(b,LIGHT_FLOWER,1,1);
        var cat=new Synergies(List.of(rule(FIRE_SLIME,LIGHT_FLOWER,Synergies.Effect.CRITICAL,new Synergies.Params(0,0,0,0,1,2,0,0))));
        var s=battle(b,20,wave(boss(1,0,1,0)),cat,true);assertTrue(s.start());s.step();
        assertEquals(576,first(s).hp(),1e-8);assertTrue(s.snapshot().hits().get(0).crit());assertEquals(24,s.snapshot().damageDealt(),1e-8);
    }
    @Test public void bossReceivesMitigatedChainAndExplosionAcrossRoutes(){
        for(var effect:List.of(Synergies.Effect.CHAIN,Synergies.Effect.EXPLOSION)){
            var b=board(grid(32,true));place(b,FIRE_SLIME,0,2);place(b,ELECTRIC_FLOWER,1,2);
            var cat=new Synergies(List.of(rule(FIRE_SLIME,ELECTRIC_FLOWER,effect,new Synergies.Params(.5,0,2,2,0,0,0,0))));
            var s=battle(b,20,wave(new WaveCatalog.Group(ORDINARY,1,0,1,0),boss(1,0,1,1)),cat,true);
            assertTrue(s.start());s.step();
            assertEquals(36,s.snapshot().enemies().get(0).hp(),1e-8);
            assertNull(s.snapshot().enemies().get(0).boss());assertEquals(594,first(s).hp(),1e-8);
            assertEquals(30,s.snapshot().damageDealt(),1e-8);
        }
    }
    @Test public void bossArrivalDamagesHeartOnceWithoutForcedDefeat(){
        for(int heart:new int[]{8,20}){
            var b=board(grid(4,true));place(b,NATURE_FLOWER,0,2);
            var s=battle(b,heart,wave(boss(1,0,1,1)),empty(),false);assertTrue(s.start());finish(s);
            assertEquals(heart==8?DEFEAT:VICTORY,s.phase());assertEquals(heart-8,s.snapshot().heart());
            assertEquals(1,s.snapshot().leaks());assertEquals(0,s.snapshot().kills());assertEquals(0,s.snapshot().rewardGold());
            var snap=s.snapshot();s.step();assertEquals(snap,s.snapshot());
        }
    }
    @Test public void queuedBossStartsShieldWhenActuallySpawned(){
        var b=board(grid(6,true));place(b,NATURE_FLOWER,0,2);
        var s=battle(b,200,wave(new WaveCatalog.Group(ORDINARY,80,0,1,0),boss(1,79,1,1)),empty(),false);
        assertTrue(s.start());advanceTo(s,80);assertEquals(80,s.snapshot().enemies().size());
        assertTrue(s.snapshot().enemies().stream().noneMatch(e->e.type()==BOSS));
        for(int i=0;i<200&&s.snapshot().enemies().stream().noneMatch(e->e.type()==BOSS);i++)s.step();
        assertEquals(new BattleSimulation.BossState(true,119),first(s).boss());
    }
    @Test public void pauseAndSpeedPreserveBossState(){
        var a=board(grid(32,false));var b=board(grid(32,false));place(a,NATURE_FLOWER,0,2);place(b,NATURE_FLOWER,0,2);
        var w=wave(boss(1,0,1,0));var s=battle(a,20,w,empty(),false);var t=battle(b,20,w,empty(),false);
        assertTrue(s.start());assertTrue(t.start());
        for(int i=0;i<119;i++)s.step();for(int i=0;i<119;i++)t.step();
        s.pause();var before=s.snapshot();s.advance(.25,2);s.step();assertEquals(before,s.snapshot());
        s.resume();for(int i=0;i<240;i++)s.advance(1.0/60,1);for(int i=0;i<120;i++)t.advance(1.0/60,2);
        assertEquals(s.snapshot(),t.snapshot());assertFalse(first(s).boss().shielded());
        s.step();assertTrue(first(s).boss().shielded());
    }
    @Test public void goldVeinRewardsOnlyActualBossKillOnce(){
        var b=board(grid(32,false));
        for(int x=0;x<8;x++)place(b,LIGHT_SLIME,x,1);
        for(int x=1;x<8;x+=2)place(b,DARK_FLOWER,x,2);
        var cat=new Synergies(List.of(rule(LIGHT_SLIME,DARK_FLOWER,Synergies.Effect.GOLD_VEIN,new Synergies.Params(.5,0,0,0,0,0,0,50))));
        var s=new BattleSimulation(b,20,List.of(wave(boss(1,0,1,0))),cat,42,Map.of(LIGHT_SLIME,10),true);
        assertTrue(s.start());finish(s);assertEquals(VICTORY,s.phase());assertEquals(1,s.snapshot().kills());
        assertEquals(10,s.snapshot().rewardGold());var result=s.snapshot();s.step();assertEquals(result,s.snapshot());
    }
    @Test public void authoredBossEncounterIsPlayableAndDoesNotAlterOldModes()throws Exception{
        var dir=Path.of("../assets/levels");
        var level=LevelLayout.parse(Files.readString(dir.resolve("boss_garden.json")));
        var waves=WaveCatalog.parse(Files.readString(dir.resolve("boss_waves.json")),level.waveIds());
        assertEquals(2,level.grid().routeCount());assertEquals(320,level.startingMana());assertEquals(5,waves.get(0).schedule().size());
        var b=new PreparationBoard(level.grid(),level.startingMana(),Set.of(DefenderType.values()),Map.of());
        // Coverage near the junction, allowing the boss to survive its first shield window.
        for(int[] p:new int[][]{{3,2},{3,4},{5,2},{6,2},{8,2},{5,4}})place(b,FIRE_SLIME,p[0],p[1]);
        place(b,NATURE_FLOWER,5,1);place(b,NATURE_FLOWER,6,4);
        var synergies=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        var s=new BattleSimulation(b,level.heartHP(),waves,synergies,42);
        assertEquals(List.of(BOSS,ORDINARY),s.nextWaveTypes());assertEquals(List.of(1,4),s.nextWaveEntryCounts());
        assertTrue(s.start());advanceTo(s,120);assertFalse(first(s).boss().shielded());finish(s);
        assertEquals(VICTORY,s.phase());assertEquals(5,s.snapshot().kills());assertEquals(20,s.snapshot().heart());
        for(var map:CampaignLevel.values()){
            var old=LevelLayout.parse(Files.readString(dir.resolve(map.id+".json")));
            var bosses=WaveCatalog.parse(Files.readString(dir.resolve("waves.json")),old.waveIds()).stream()
                    .flatMap(w->w.groups().stream()).map(WaveCatalog.Group::type).filter(EnemyType::boss).toList();
            assertEquals(map.number()==8?List.of(BOSS):map.number()==12?List.of(GOLEM):map.number()==18?List.of(WARDEN):List.of(),bosses);
        }
        for(int i=0;i<EndlessWaves.MAX_WAVES;i++)assertTrue(new EndlessWaves().wave(i).groups().stream().noneMatch(g->g.type()==BOSS));
        assertTrue(ChallengeGenerator.generate(42).waves().stream().flatMap(w->w.groups().stream()).noneMatch(g->g.type()==BOSS));
    }
    @Test public void golemDashesOnlyWhileUnshielded(){
        var b=board(grid(32,false));place(b,NATURE_FLOWER,0,1);
        var sim=battle(b,20,wave(new WaveCatalog.Group(GOLEM,1,0,1)),empty(),false);
        assertTrue(sim.start());advanceTo(sim,90);
        var e=sim.snapshot().enemies().get(0);assertFalse(e.boss().shielded());
        assertEquals(1.5,e.distance(),1e-8);assertEquals(90,e.boss().ticksRemaining());
        advanceTo(sim,180);e=sim.snapshot().enemies().get(0);
        assertTrue(e.boss().shielded());assertEquals(4.5,e.distance(),1e-8);
        finish(sim);assertEquals(8,sim.snapshot().heart());
    }
    @Test public void crystalWardenHasStrongerShieldAndFourSecondWindows(){
        var b=board(grid(32,false));place(b,FIRE_SLIME,0,1);
        var sim=battle(b,20,wave(new WaveCatalog.Group(WARDEN,1,0,1)),empty(),true);
        assertTrue(sim.start());sim.step();
        assertEquals(1250-24*.35,sim.snapshot().enemies().get(0).hp(),1e-8);
        assertEquals(new BattleSimulation.BossState(true,119),sim.snapshot().enemies().get(0).boss());
        advanceTo(sim,120);assertEquals(new BattleSimulation.BossState(false,120),sim.snapshot().enemies().get(0).boss());
        var hp=sim.snapshot().enemies().get(0).hp();sim.step();
        assertEquals(24,hp-sim.snapshot().enemies().get(0).hp(),1e-8);
        advanceTo(sim,240);assertTrue(sim.snapshot().enemies().get(0).boss().shielded());
        var leak=board(grid(4,false));place(leak,NATURE_FLOWER,0,1);
        var lost=battle(leak,20,wave(new WaveCatalog.Group(WARDEN,1,0,1)),empty(),false);
        assertTrue(lost.start());finish(lost);assertEquals(6,lost.snapshot().heart());assertEquals(1,lost.snapshot().leaks());
    }
    @Test public void endlessDistributesEveryPackAndAlternatesBosses(){
        for(int entries:new int[]{2,3}){
            var garden=new EndlessWaves(entries);
            for(int i=0;i<garden.count();i++){
                var spawns=garden.wave(i).schedule();
                assertEquals(entries,spawns.stream().map(WaveCatalog.Spawn::routeIndex).distinct().count());
                assertEquals(new EndlessWaves().wave(i).schedule().size()+((i+1)%10==0?1:0),spawns.size());
                if((i+1)%10==0)assertEquals((i+1)%20==0?GOLEM:BOSS,spawns.get(spawns.size()-1).type());
            }
        }
    }
}
