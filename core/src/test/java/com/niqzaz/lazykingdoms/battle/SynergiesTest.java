package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import org.junit.Test;
import java.util.*;
import java.nio.file.*;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.Synergies.Effect.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase.*;

public class SynergiesTest {
    private Synergies catalog() throws Exception{return BattleSimulationTest.catalog();}
    private PreparationBoard.Unit unit(long id,DefenderType type,int col,int row){return new PreparationBoard.Unit(id,type,new Cell(col,row),type.cost());}
    private static boolean linked(Synergies c,List<PreparationBoard.Unit> units,long id){
        var a=c.resolve(units).get(id);return a!=null&&!a.links().isEmpty();
    }
    @Test public void allSixDirectedPairsAndDiagonal() throws Exception {
        var c=catalog();
        // LK-07A.3a catalog: 6 legacy + 12 grafts + 6 pure resonances.
        assertEquals(24,c.rules().size());
        assertEquals("elemental-evolution-lk07a3a",c.ruleSetId());
        assertEquals(2,c.maxActive());
        var legacy=c.rules().stream().filter(Synergies.Rule::legacy).toList();
        assertEquals(6,legacy.size());
        assertEquals(6,new HashSet<>(legacy.stream().map(Synergies.Rule::effect).toList()).size());
        for(var r:legacy){
            var s=unit(1,r.slime(),2,2);var f=unit(2,r.flower(),3,3);
            var auras=c.resolve(List.of(s,f)).get(1L);
            assertEquals(1,auras.links().size());
            assertEquals(r,auras.links().get(0).rule());
            assertFalse(linked(c,List.of(s,unit(3,r.flower(),4,3)),1));
            assertFalse(linked(c,List.of(s,unit(4,r.slime(),3,2)),1));
        }
        assertFalse(linked(c,List.of(unit(1,FIRE_SLIME,1,1),unit(2,WATER_FLOWER,1,2)),1));
    }
    @Test public void oneAuraPriorityDistanceRowColIndependentOfOrder() throws Exception {
        var c=catalog();var s=unit(1,FIRE_SLIME,2,2);
        var left=unit(2,NATURE_FLOWER,1,2);var upper=unit(3,NATURE_FLOWER,2,1);var diagonal=unit(4,NATURE_FLOWER,1,1);
        var a=List.of(s,left,upper,diagonal);
        var auras=c.resolve(a).get(1L);
        assertEquals(1,auras.links().size());assertEquals(3,auras.links().get(0).flower().id());
        var reversed=new ArrayList<>(a);Collections.reverse(reversed);
        assertEquals(c.resolve(a),c.resolve(reversed));assertEquals(1,c.resolve(a).size());
        assertEquals(2,c.resolve(List.of(s,left,unit(8,NATURE_FLOWER,3,2))).get(1L).links().get(0).flower().id());
        var r=c.rules().stream().filter(x->x.id().equals("fire_nature")).findFirst().orElseThrow();
        var higher=new Synergies.Rule("high",FIRE_SLIME,WATER_FLOWER,IGNITE,r.priority()+1,r.params());
        var custom=new Synergies(List.of(r,higher));
        assertEquals(5,custom.resolve(List.of(s,left,unit(5,WATER_FLOWER,3,3))).get(1L).links().get(0).flower().id());
    }
    @Test public void previewIsTransactionalAndFlowerCanLinkMany() throws Exception {
        var c=catalog();var units=List.of(unit(1,FIRE_SLIME,1,0),unit(2,FIRE_SLIME,3,0));
        var links=c.preview(units,NATURE_FLOWER,new Cell(2,1),-1);
        assertEquals(2,links.size());assertEquals(2,units.size());assertFalse(linked(c,units,1));assertFalse(linked(c,units,2));
        var placed=new ArrayList<>(units);placed.add(unit(3,NATURE_FLOWER,2,1));
        var resolved=c.resolve(placed);
        assertEquals(1,resolved.get(1L).links().size());assertEquals(1,resolved.get(2L).links().size());
        assertTrue(c.preview(placed,NATURE_FLOWER,new Cell(7,3),3).isEmpty());
        assertEquals(2,c.resolve(placed).size());
    }
    @Test public void forecastReportsLossAndGainForMovingFlower() throws Exception{
        var c=catalog();var old=List.of(unit(1,FIRE_SLIME,0,0),unit(2,NATURE_FLOWER,1,0),unit(3,FIRE_SLIME,5,0));
        var delta=c.changes(old,NATURE_FLOWER,new Cell(4,0),2);
        assertEquals(2,delta.size());
        assertEquals(1,delta.get(0).slime().id());
        assertFalse(delta.get(0).before().isEmpty());assertTrue(delta.get(0).after().isEmpty());
        assertEquals(3,delta.get(1).slime().id());
        assertTrue(delta.get(1).before().isEmpty());assertFalse(delta.get(1).after().isEmpty());
        assertEquals(1,c.resolve(old).size());
    }
    @Test public void invalidCatalogRejected() throws Exception {
        var r=catalog().rules().get(0);
        assertThrows(IllegalArgumentException.class,()->new Synergies(List.of(r,r)));
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse("{\"schemaVersion\":2}"));
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse("{\"schemaVersion\":3}"));
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse("{\"schemaVersion\":2,\"ruleSetId\":\"x\",\"maxActive\":1,\"effects\":[],\"rules\":[]}"));
        assertThrows(IllegalArgumentException.class,()->new Synergies.Params(Double.NaN,90,0,0,0,0,0,0));
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse("{\"schemaVersion\":1,\"rules\":[{\"id\":\"bad\",\"slime\":\"fire_slime\",\"flower\":\"nature_flower\",\"effectId\":\"ignite\",\"priority\":10,\"params\":{\"ratio\":0.35}}]}"));
    }
    record Run(PreparationBoard board,BattleSimulation sim){}
    private Run run(DefenderType slime,DefenderType flower,int heart,List<WaveCatalog.Group> groups,long seed) throws Exception {
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var b=new PreparationBoard(level.grid(),500,Set.of(DefenderType.values()));
        b.place(slime,new Cell(1,0));if(flower!=null)b.place(flower,new Cell(2,0));
        var sim=new BattleSimulation(b,heart,List.of(new WaveCatalog.Wave("fixture",groups,0)),catalog(),seed);
        assertTrue(sim.start());return new Run(b,sim);
    }
    private static int effects(BattleSimulation sim,Synergies.Effect e){return sim.snapshot().effects().getOrDefault(e,0);}
    private static double sumHP(BattleSimulation sim){return BattleSimulationTest.sumHP(sim);}
    private static void untilImpacts(BattleSimulation sim,int count){BattleSimulationTest.stepUntil(sim,()->sim.snapshot().impacts()>=count,600);}
    private void finish(BattleSimulation sim){for(int n=0;n<10000&&sim.phase()==RUNNING;n++)sim.step();assertNotEquals(RUNNING,sim.phase());}
    @Test public void criticalSeededChanceAndExactDoubleDamage() throws Exception{
        var g=List.of(new WaveCatalog.Group(EnemyType.HEAVY,3,0,1));
        long seed=4096;assertTrue(new Random(seed).nextDouble()<.30);
        var a=run(ELECTRIC_SLIME,LIGHT_FLOWER,20,g,seed);var b=run(ELECTRIC_SLIME,LIGHT_FLOWER,20,g,seed);var no=run(ELECTRIC_SLIME,null,20,g,seed);
        untilImpacts(a.sim,1);untilImpacts(b.sim,1);untilImpacts(no.sim,1);
        assertEquals(12,sumHP(no.sim)-sumHP(a.sim),1e-8);assertEquals(1,effects(a.sim,CRITICAL));assertEquals(a.sim.snapshot(),b.sim.snapshot());
        // No crit effect before impact, even though the projectile is already in flight.
        var probe=run(ELECTRIC_SLIME,LIGHT_FLOWER,20,g,seed);probe.sim.step();
        assertEquals(0,effects(probe.sim,CRITICAL));assertEquals(180,sumHP(probe.sim),1e-9);assertEquals(1,probe.sim.snapshot().projectiles().size());
        for(int i=0;i<75;i++){a.sim.step();b.sim.step();}
        assertEquals(a.sim.snapshot(),b.sim.snapshot());
    }
    @Test public void explosionPrimaryRatioNoRecursion() throws Exception{
        var g=List.of(new WaveCatalog.Group(EnemyType.HEAVY,4,0,1));
        var linked=run(DARK_SLIME,FIRE_FLOWER,20,g,1);var plain=run(DARK_SLIME,null,20,g,1);
        untilImpacts(linked.sim,1);untilImpacts(plain.sim,1);
        assertEquals(3*38*.4,sumHP(plain.sim)-sumHP(linked.sim),1e-7);
        assertEquals(1,effects(linked.sim,EXPLOSION));assertEquals(1,linked.sim.snapshot().shotsFired());
        assertEquals(1,linked.sim.snapshot().impacts());
    }
    @Test public void healingUsesActualDamageAndSharedWaveCap() throws Exception{
        var g=List.of(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1),new WaveCatalog.Group(EnemyType.ORDINARY,12,450,90));
        var linked=run(NATURE_SLIME,WATER_FLOWER,20,g,1);
        int last=-1000,count=0;
        while(linked.sim.phase()==RUNNING){
            int before=linked.sim.snapshot().heart();linked.sim.step();
            var snap=linked.sim.snapshot();
            if(snap.heart()>before){assertTrue(snap.tick()-last>=90);last=snap.tick();count++;}
            assertTrue(snap.heart()<=20);assertTrue(snap.healedThisWave()<=3);
            if(snap.tick()>3000)fail("not terminal");
        }
        assertEquals(3,count);assertEquals(3,effects(linked.sim,VAMPIRISM));
    }
    @Test public void goldOnlyPrimaryKillsVictoryAndCap() throws Exception{
        var g=List.of(new WaveCatalog.Group(EnemyType.ORDINARY,30,0,120));
        var linked=run(LIGHT_SLIME,DARK_FLOWER,20,g,1);
        // No gold is credited on launch; only a killing impact books the bonus.
        linked.sim.step();assertEquals(0,linked.sim.snapshot().pendingGold());assertTrue(linked.sim.snapshot().projectiles().size()>0);
        for(int n=0;n<1000;n++){linked.sim.step();assertEquals(0,linked.sim.rewardGold());}
        assertTrue(linked.sim.snapshot().pendingGold()>0);finish(linked.sim);
        assertEquals(VICTORY,linked.sim.phase());assertEquals(50,linked.sim.rewardGold());
        var finalState=linked.sim.snapshot();linked.sim.step();assertEquals(finalState,linked.sim.snapshot());
        var fail=run(LIGHT_SLIME,DARK_FLOWER,1,List.of(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1),new WaveCatalog.Group(EnemyType.HEAVY,4,180,1)),1);
        for(int i=0;i<150;i++)fail.sim.step();assertEquals(2,fail.sim.snapshot().pendingGold());assertEquals(0,fail.sim.rewardGold());
        finish(fail.sim);assertEquals(DEFEAT,fail.sim.phase());assertEquals(0,fail.sim.rewardGold());assertEquals(0,fail.sim.snapshot().pendingGold());
    }

    @Test public void authoredTestGardenWinningLayoutTriggersAllSix() throws Exception {
        var l=LevelLayout.parse(Files.readString(Path.of("../assets/levels/synergy_garden.json")));
        var waves=WaveCatalog.parse(Files.readString(Path.of("../assets/levels/waves.json")),l.waveIds());
        var c=catalog();var b=new PreparationBoard(l.grid(),l.startingMana(),Set.of(DefenderType.values()));
        Map<String,int[]> slots=Map.of("fire_nature",new int[]{0,0,1,0},"water_electric",new int[]{4,1,5,1},
                "electric_light",new int[]{5,3,6,3},"dark_fire",new int[]{0,3,1,3},
                "nature_water",new int[]{6,1,7,1},"light_dark",new int[]{3,0,2,0});
        for(var r:c.rules())if(r.legacy()){
            int[] p=slots.get(r.id());assertNotNull("legacy slot for "+r.id(),p);
            assertEquals(PreparationBoard.Outcome.OK,b.place(r.slime(),new Cell(p[0],p[1])));
            assertEquals(PreparationBoard.Outcome.OK,b.place(r.flower(),new Cell(p[2],p[3])));
        }
        var sim=new BattleSimulation(b,20,waves,c,42);
        for(int n=0;n<3;n++){assertTrue(sim.start());finish(sim);}
        assertEquals(VICTORY,sim.phase());
        var snap=sim.snapshot();
        assertTrue(snap.heart()>0);assertEquals(13,snap.heart());
        assertEquals(Set.of(IGNITE,CHAIN,CRITICAL,EXPLOSION,VAMPIRISM,GOLD_VEIN),snap.effects().keySet());
        assertTrue(sim.rewardGold()>0);assertTrue(sim.rewardGold()<=50);
    }
}
