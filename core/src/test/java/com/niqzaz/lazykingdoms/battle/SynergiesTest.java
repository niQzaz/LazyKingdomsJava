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
    @Test public void allSixDirectedPairsAndDiagonal() throws Exception {
        var c=catalog();assertEquals(6,c.rules().size());
        assertEquals(6,new HashSet<>(c.rules().stream().map(Synergies.Rule::effect).toList()).size());
        for(var r:c.rules()){
            var s=unit(1,r.slime(),2,2);var f=unit(2,r.flower(),3,3);
            assertEquals(r,c.resolve(List.of(s,f)).get(1L).rule());
            assertTrue(c.resolve(List.of(s,unit(3,r.flower(),4,3))).isEmpty());
            assertTrue(c.resolve(List.of(s,unit(4,r.slime(),3,2))).isEmpty());
        }
        assertTrue(c.resolve(List.of(unit(1,FIRE_SLIME,1,1),unit(2,WATER_FLOWER,1,2))).isEmpty());
    }
    @Test public void oneAuraPriorityDistanceRowColIndependentOfOrder() throws Exception {
        var c=catalog();var s=unit(1,FIRE_SLIME,2,2);
        var left=unit(2,NATURE_FLOWER,1,2);var upper=unit(3,NATURE_FLOWER,2,1);var diagonal=unit(4,NATURE_FLOWER,1,1);
        var a=List.of(s,left,upper,diagonal);
        assertEquals(3,c.resolve(a).get(1L).flower().id());var reversed=new ArrayList<>(a);Collections.reverse(reversed);
        assertEquals(c.resolve(a),c.resolve(reversed));assertEquals(1,c.resolve(a).size());
        assertEquals(2,c.resolve(List.of(s,left,unit(8,NATURE_FLOWER,3,2))).get(1L).flower().id());
        var r=c.rules().get(0);
        var higher=new Synergies.Rule("high",FIRE_SLIME,WATER_FLOWER,IGNITE,r.priority()+1,r.params());
        var custom=new Synergies(List.of(r,higher));
        assertEquals(5,custom.resolve(List.of(s,left,unit(5,WATER_FLOWER,3,3))).get(1L).flower().id());
    }
    @Test public void previewIsTransactionalAndFlowerCanLinkMany() throws Exception {
        var c=catalog();var units=List.of(unit(1,FIRE_SLIME,1,0),unit(2,FIRE_SLIME,3,0));
        var links=c.preview(units,NATURE_FLOWER,new Cell(2,1),-1);
        assertEquals(2,links.size());assertEquals(2,units.size());assertTrue(c.resolve(units).isEmpty());
        var placed=new ArrayList<>(units);placed.add(unit(3,NATURE_FLOWER,2,1));
        assertEquals(2,c.resolve(placed).size());
        assertTrue(c.preview(placed,NATURE_FLOWER,new Cell(7,3),3).isEmpty());
        assertEquals(2,c.resolve(placed).size());
    }
    @Test public void forecastReportsLossAndGainForMovingFlower() throws Exception{
        var c=catalog();var old=List.of(unit(1,FIRE_SLIME,0,0),unit(2,NATURE_FLOWER,1,0),unit(3,FIRE_SLIME,5,0));
        var delta=c.changes(old,NATURE_FLOWER,new Cell(4,0),2);
        assertEquals(2,delta.size());
        assertEquals(1,delta.get(0).slime().id());assertNotNull(delta.get(0).before());assertNull(delta.get(0).after());
        assertEquals(3,delta.get(1).slime().id());assertNull(delta.get(1).before());assertNotNull(delta.get(1).after());
        assertEquals(1,c.resolve(old).size());
    }
    @Test public void invalidCatalogRejected() throws Exception {
        var r=catalog().rules().get(0);
        assertThrows(IllegalArgumentException.class,()->new Synergies(List.of(r,r)));
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse("{\"schemaVersion\":2}"));
        assertThrows(IllegalArgumentException.class,()->new Synergies.Params(Double.NaN,90,0,0,0,0,0,0));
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
    private static double sumHP(BattleSimulation sim){return sim.snapshot().enemies().stream().mapToDouble(BattleSimulation.EnemyView::hp).sum();}
    private void finish(BattleSimulation sim){for(int n=0;n<10000&&sim.phase()==RUNNING;n++)sim.step();assertNotEquals(RUNNING,sim.phase());}
    @Test public void criticalSeededChanceAndExactDoubleDamage() throws Exception{
        var g=List.of(new WaveCatalog.Group(EnemyType.HEAVY,3,0,1));
        long seed=4096;assertTrue(new Random(seed).nextDouble()<.30);
        var a=run(ELECTRIC_SLIME,LIGHT_FLOWER,20,g,seed);var b=run(ELECTRIC_SLIME,LIGHT_FLOWER,20,g,seed);var no=run(ELECTRIC_SLIME,null,20,g,seed);
        a.sim.step();b.sim.step();no.sim.step();
        assertEquals(12,sumHP(no.sim)-sumHP(a.sim),1e-8);assertEquals(1,effects(a.sim,CRITICAL));assertEquals(a.sim.snapshot(),b.sim.snapshot());
        for(int i=0;i<75;i++){a.sim.step();b.sim.step();}
        assertEquals(a.sim.snapshot(),b.sim.snapshot());
    }
    @Test public void explosionPrimaryRatioNoRecursion() throws Exception{
        var g=List.of(new WaveCatalog.Group(EnemyType.HEAVY,4,0,1));
        var linked=run(DARK_SLIME,FIRE_FLOWER,20,g,1);var plain=run(DARK_SLIME,null,20,g,1);
        for(int i=0;i<=DARK_SLIME.periodTicks();i++){linked.sim.step();plain.sim.step();}
        assertEquals(3*38*.4,sumHP(plain.sim)-sumHP(linked.sim),1e-7);
        assertEquals(1,effects(linked.sim,EXPLOSION));assertEquals(4,linked.sim.snapshot().shots().size());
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
        int[][] positions={{0,0},{1,0},{4,1},{5,1},{5,3},{6,3},{0,3},{1,3},{6,0},{5,0},{3,0},{2,0}};
        int i=0;for(var r:c.rules())for(var type:List.of(r.slime(),r.flower())){
            var p=positions[i++];assertEquals(PreparationBoard.Outcome.OK,b.place(type,new Cell(p[0],p[1])));
        }
        var sim=new BattleSimulation(b,20,waves,c,42);
        for(int n=0;n<3;n++){assertTrue(sim.start());finish(sim);}
        assertEquals(VICTORY,sim.phase());assertEquals(13,sim.snapshot().heart());
        assertEquals(Set.of(IGNITE,CHAIN,CRITICAL,EXPLOSION,VAMPIRISM,GOLD_VEIN),sim.snapshot().effects().keySet());
        assertTrue(sim.rewardGold()>0);assertTrue(sim.rewardGold()<=50);
    }
}

