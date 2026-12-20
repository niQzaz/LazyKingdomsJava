package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

public class BattleSimulationTest {
    record Run(PreparationBoard board,BattleSimulation sim){}
    Run run(boolean attack) throws Exception {
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var waves=WaveCatalog.parse(Files.readString(Path.of("../assets/levels/waves.json")),level.waveIds());
        var board=new PreparationBoard(level.grid(),140,Set.of(FIRE_SLIME,NATURE_FLOWER,WATER_SLIME,ELECTRIC_FLOWER));
        if(attack){for(var c:List.of(new Cell(2,0),new Cell(3,3),new Cell(6,1)))assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,c));}
        else board.place(NATURE_FLOWER,new Cell(0,0));
        return new Run(board,new BattleSimulation(board,20,waves));
    }
    void finish(Run r) {
        assertTrue(r.sim.start());
        for(int t=0;t<2000&&r.sim.phase()==RUNNING;t++)r.sim.step();
        assertNotEquals(RUNNING,r.sim.phase());
    }
    @Test public void threeWaveVictoryManaAndTerminal() throws Exception {
        var r=run(true);
        finish(r);assertEquals(PREP,r.sim.phase());assertEquals(55,r.board.mana());
        finish(r);assertEquals(PREP,r.sim.phase());assertEquals(90,r.board.mana());
        r.board.place(FIRE_SLIME,new Cell(5,3));
        finish(r);assertEquals(VICTORY,r.sim.phase());assertEquals(50,r.board.mana());
        assertEquals(26,r.sim.snapshot().kills()+r.sim.snapshot().leaks());
        var state=r.sim.snapshot();r.sim.step();assertEquals(state,r.sim.snapshot());assertFalse(r.sim.start());
    }
    @Test public void undefendedDefeatAndFreshRetry() throws Exception {
        var r=run(false);finish(r);assertEquals(15,r.sim.snapshot().heart());
        finish(r);assertEquals(6,r.sim.snapshot().heart());finish(r);
        assertEquals(DEFEAT,r.sim.phase());assertEquals(0,r.sim.snapshot().heart());assertEquals(20,r.sim.snapshot().leaks());
        var fresh=run(true);assertEquals(20,fresh.sim.snapshot().heart());assertEquals(0,fresh.sim.snapshot().wave());
    }
    @Test public void fixedTickPauseDoubleSpeedParity() throws Exception {
        var a=run(true);var b=run(true);a.sim.start();b.sim.start();
        for(int i=0;i<60;i++)a.sim.advance(1.0/60,1);
        for(int i=0;i<30;i++)b.sim.advance(1.0/60,2);
        assertEquals(a.sim.snapshot(),b.sim.snapshot());
        a.sim.pause();var old=a.sim.snapshot();a.sim.advance(8,2);a.sim.step();assertEquals(old,a.sim.snapshot());
        a.sim.resume();a.sim.step();assertNotEquals(old,a.sim.snapshot());
    }
    @Test public void allArchetypesAndSequentialSchedule() {
        var wave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(EnemyType.HEAVY,2,7),new WaveCatalog.Group(EnemyType.SPECIALIST,1,3)));
        assertEquals(List.of(0,7,8),wave.schedule().stream().map(WaveCatalog.Spawn::tick).toList());
        assertEquals(3,EnemyType.HEAVY.heartDamage);assertEquals(2,EnemyType.SPECIALIST.heartDamage);
        assertThrows(IllegalArgumentException.class,()->new WaveCatalog.Group(EnemyType.FAST,0,2));
    }
}
