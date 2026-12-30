package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.*;
import java.util.*;
import org.junit.Test;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Outcome.OK;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static org.junit.Assert.*;

public class FormTempoTest {
    private static final Cell MAIN=new Cell(1,1), COPY=new Cell(3,1), LEFT=new Cell(0,1), RIGHT=new Cell(2,1);
    private static final Map<DefenderType,Integer> RANKS=Map.of(FIRE_SLIME,10);

    private PreparationBoard setup(int form,DefenderType second) {
        var path=List.of(new Cell(0,0),new Cell(1,0),new Cell(2,0),new Cell(3,0),new Cell(4,0));
        var board=new PreparationBoard(new Grid(5,3,path,Set.of()),300,Set.of(DefenderType.values()),RANKS);
        assertEquals(OK,board.place(FIRE_SLIME,MAIN));
        if(form>=2)assertEquals(OK,board.place(FIRE_SLIME,MAIN));
        if(form==3){
            assertEquals(OK,board.place(FIRE_SLIME,COPY));
            assertEquals(OK,board.place(FIRE_SLIME,COPY));
            assertEquals(OK,board.combine(board.at(COPY).id(),board.at(MAIN).id()));
        }
        assertEquals(OK,board.place(NATURE_FLOWER,LEFT));
        if(second!=null)assertEquals(OK,board.place(second,RIGHT));
        return board;
    }

    private BattleSimulation battle(PreparationBoard board) throws Exception {
        var wave=new WaveCatalog.Wave("tempo",List.of(new WaveCatalog.Group(EnemyType.WARDEN,1,0,1)),0);
        return new BattleSimulation(board,20,List.of(wave,wave),BattleSimulationTest.catalog(),42,RANKS);
    }

    private void checkPeriod(BattleSimulation sim,int expected) {
        assertTrue(sim.start());
        sim.step();
        assertEquals(1,sim.snapshot().shotsFired());
        assertEquals(0,sim.snapshot().impacts());
        for(int i=1;i<expected;i++)sim.step();
        assertEquals(1,sim.snapshot().shotsFired());
        sim.pause();
        var paused=sim.snapshot();
        sim.step();
        assertEquals(paused,sim.snapshot());
        sim.resume();
        sim.step();
        assertEquals(2,sim.snapshot().shotsFired());
    }

    @Test public void baseAndDualCadenceUseActualFireTicks() throws Exception {
        checkPeriod(battle(setup(1,ELECTRIC_FLOWER)),30);
        checkPeriod(battle(setup(2,null)),27);
        checkPeriod(battle(setup(2,ELECTRIC_FLOWER)),23);
        checkPeriod(battle(setup(3,null)),25);
        checkPeriod(battle(setup(3,ELECTRIC_FLOWER)),22);
    }

    @Test public void duplicateAndUnsupportedFlowersCannotAccelerate() throws Exception {
        checkPeriod(battle(setup(3,NATURE_FLOWER)),25);
        checkPeriod(battle(setup(2,DARK_FLOWER)),27);
    }

    @Test public void sellingSecondFlowerRemovesBonusBeforeNextWave() throws Exception {
        var board=setup(3,ELECTRIC_FLOWER);
        var sim=battle(board);
        checkPeriod(sim,22);
        BattleSimulationTest.stepUntil(sim,()->sim.phase()==PreparationBoard.Phase.PREP,1500);
        assertEquals(OK,board.remove(board.at(RIGHT).id()));
        checkPeriod(sim,25);
    }

    @Test public void everySpeciesHasMonotonePeriodsAndUnchangedBase() throws Exception {
        var b=setup(2,ELECTRIC_FLOWER);
        var links=BattleSimulationTest.catalog().resolve(b.snapshot().units()).get(b.at(MAIN).id());
        for(var type:DefenderType.values()){
            assertEquals(type.periodTicks(),BattleSimulation.attackPeriod(type,1,links));
            if(type.flower())continue;
            for(int form=2;form<=3;form++){
                int ordinary=BattleSimulation.attackPeriod(type,form,null);
                int dual=BattleSimulation.attackPeriod(type,form,links);
                assertTrue(dual>0&&dual<ordinary&&ordinary<BattleSimulation.attackPeriod(type,form-1,null));
            }
        }
    }
}
