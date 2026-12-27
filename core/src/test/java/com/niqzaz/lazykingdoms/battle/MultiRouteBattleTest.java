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

public class MultiRouteBattleTest {
    private static Cell c(int x,int y){return new Cell(x,y);}
    private static Grid parallel(int width){
        var a=new ArrayList<Cell>();var b=new ArrayList<Cell>();
        for(int x=0;x<width;x++){a.add(c(x,0));b.add(c(x,2));}
        a.add(c(width-1,1));b.add(c(width-1,1));
        return Grid.withRoutes(width,3,List.of(a,b),Set.of());
    }
    private static Grid unequal(){
        var a=new ArrayList<Cell>();a.add(c(0,1));
        var b=new ArrayList<Cell>();
        for(int x=0;x<6;x++){a.add(c(x,2));b.add(c(x,0));}
        a.add(c(5,1));b.add(c(5,1));
        return Grid.withRoutes(6,3,List.of(a,b),Set.of());
    }
    private static PreparationBoard board(Grid grid){
        return new PreparationBoard(grid,500,Set.of(DefenderType.values()),Map.of());
    }
    private static BattleSimulation battle(PreparationBoard board,int heart,WaveCatalog.Wave... waves)throws Exception{
        var cat=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        return new BattleSimulation(board,heart,List.of(waves),cat,42);
    }
    private static WaveCatalog.Wave wave(WaveCatalog.Group... groups){return new WaveCatalog.Wave("fixture",List.of(groups),35);}
    private static WaveCatalog.Group group(int route,int count){return new WaveCatalog.Group(ORDINARY,count,0,1,route);}
    private static void place(PreparationBoard b,DefenderType type,Cell c){assertEquals(PreparationBoard.Outcome.OK,b.place(type,c));}
    private static void finish(BattleSimulation s,int limit){
        for(int i=0;i<limit&&s.phase()==RUNNING;i++)s.step();
        assertNotEquals("wave must finish",RUNNING,s.phase());
    }
    @Test public void roadOfAnyRouteRejectsPlacementAndBadWaveIsAtomic()throws Exception{
        var b=board(parallel(5));var before=b.snapshot();
        assertEquals(PreparationBoard.Outcome.ROAD,b.place(FIRE_SLIME,c(1,2)));
        assertEquals(PreparationBoard.Outcome.ROAD,b.place(FIRE_SLIME,c(4,1)));
        assertEquals(before,b.snapshot());place(b,NATURE_FLOWER,c(0,1));before=b.snapshot();
        var sim=battle(b,20,wave(group(2,1)));
        assertThrows(IllegalArgumentException.class,sim::start);
        assertEquals(before,b.snapshot());assertEquals(PREP,sim.phase());
    }
    @Test public void shorterRemainingRouteWinsAndProjectilesAndChainUseActualPositions()throws Exception{
        var b=board(unequal());place(b,FIRE_SLIME,c(1,1));place(b,ELECTRIC_FLOWER,c(2,1));
        var sim=battle(b,20,wave(group(0,1),group(1,1)));
        assertEquals(List.of(1,1),sim.nextWaveEntryCounts());assertTrue(sim.start());sim.step();
        var first=sim.snapshot();
        assertEquals(List.of(0,1),first.enemies().stream().map(BattleSimulation.EnemyView::routeIndex).toList());
        assertEquals(ORDINARY.hp,first.enemies().get(0).hp(),0);assertEquals(ORDINARY.hp,first.enemies().get(1).hp(),0);
        assertEquals(first.enemies().get(1).id(),first.projectiles().get(0).targetId());
        for(int i=0;i<30&&sim.snapshot().impacts()==0;i++)sim.step();
        var hit=sim.snapshot();assertEquals(1,hit.impacts());assertEquals(2,hit.hits().size());
        for(var e:hit.enemies()){
            var pos=b.grid().positionAt(e.routeIndex(),e.distance());
            var damage=hit.hits().stream().filter(h->Math.abs(h.col()-pos.col())<1e-8&&Math.abs(h.row()-pos.row())<1e-8).findFirst().orElseThrow();
            assertEquals(ORDINARY.hp-e.hp(),damage.damage(),1e-8);
        }
        assertTrue(hit.enemies().get(1).hp()<hit.enemies().get(0).hp());
    }
    @Test public void equalRemainingDistanceUsesStableEnemyId()throws Exception{
        var b=board(parallel(5));place(b,FIRE_SLIME,c(0,1));
        var sim=battle(b,20,wave(group(1,1),group(0,1)));
        assertTrue(sim.start());sim.step();
        assertEquals(0,sim.snapshot().enemies().get(0).routeIndex());
        assertEquals(sim.snapshot().enemies().get(0).id(),sim.snapshot().projectiles().get(0).targetId());
    }
    @Test public void simultaneousLeaksShareHeartAndDefeatPrecedesVictory()throws Exception{
        for(int heart:new int[]{2,3}){
            var b=board(parallel(5));place(b,NATURE_FLOWER,c(0,1));
            var sim=battle(b,heart,wave(group(0,1),group(1,1)));assertTrue(sim.start());finish(sim,500);
            assertEquals(2,sim.snapshot().leaks());assertEquals(heart-2,sim.snapshot().heart());
            assertEquals(heart==2?DEFEAT:VICTORY,sim.phase());
            var end=sim.snapshot();sim.step();assertEquals(end,sim.snapshot());
        }
    }
    @Test public void shorterRouteLeaksBeforeLongerOne()throws Exception{
        var b=board(unequal());place(b,NATURE_FLOWER,c(1,1));
        var sim=battle(b,20,wave(group(0,1),group(1,1)));assertTrue(sim.start());
        for(int i=0;i<250&&sim.snapshot().leaks()==0;i++)sim.step();
        assertEquals(1,sim.snapshot().leaks());assertEquals(19,sim.snapshot().heart());
        assertEquals(0,sim.snapshot().enemies().get(0).routeIndex());finish(sim,300);
        assertEquals(18,sim.snapshot().heart());assertEquals(VICTORY,sim.phase());
    }
    @Test public void boundedSpawnQueueDoesNotLoseEnemiesAcrossRoutes()throws Exception{
        var b=board(parallel(128));place(b,NATURE_FLOWER,c(0,1));
        var sim=battle(b,500,wave(group(0,80),group(1,80)));assertTrue(sim.start());
        for(int i=0;i<100;i++)sim.step();
        assertEquals(80,sim.snapshot().enemies().size());assertEquals(160,sim.snapshot().remaining());
        while(sim.phase()==RUNNING&&sim.snapshot().tick()<9000){
            sim.step();assertTrue(sim.snapshot().enemies().size()<=BattleSimulation.MAX_ACTIVE);
        }
        assertEquals(VICTORY,sim.phase());assertEquals(160,sim.snapshot().leaks());assertEquals(340,sim.snapshot().heart());
        assertEquals(0,sim.snapshot().remaining());
    }
    @Test public void pauseAndFrameRateParityAcrossRoutes()throws Exception{
        var a=board(unequal());var b=board(unequal());
        place(a,FIRE_SLIME,c(1,1));place(b,FIRE_SLIME,c(1,1));
        var w=wave(group(0,4),group(1,4));var s=battle(a,20,w);var t=battle(b,20,w);
        assertTrue(s.start());assertTrue(t.start());
        for(int i=0;i<60;i++)s.advance(1.0/60,1);
        for(int i=0;i<30;i++)t.advance(1.0/60,2);
        assertEquals(s.snapshot(),t.snapshot());s.pause();var old=s.snapshot();s.advance(1,2);s.step();assertEquals(old,s.snapshot());
        s.resume();s.step();t.step();assertEquals(s.snapshot(),t.snapshot());
    }
}
