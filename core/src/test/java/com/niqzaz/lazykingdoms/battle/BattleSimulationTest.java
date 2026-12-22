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
    static Synergies catalog() throws Exception {return SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies.json")));}
    record Run(PreparationBoard board,BattleSimulation sim){}
    Run run(boolean attack) throws Exception {
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var waves=WaveCatalog.parse(Files.readString(Path.of("../assets/levels/waves.json")),level.waveIds());
        var board=new PreparationBoard(level.grid(),140,Set.of(DefenderType.values()));
        if(attack){for(var c:List.of(new Cell(2,0),new Cell(3,3),new Cell(6,1)))assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,c));}
        else board.place(NATURE_FLOWER,new Cell(0,0));
        return new Run(board,new BattleSimulation(board,20,waves,catalog(),42));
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
        var wave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(EnemyType.HEAVY,2,0,7),new WaveCatalog.Group(EnemyType.SPECIALIST,1,8,3)),0);
        assertEquals(List.of(0,7,8),wave.schedule().stream().map(WaveCatalog.Spawn::tick).toList());
        assertEquals(3,EnemyType.HEAVY.heartDamage);assertEquals(2,EnemyType.SPECIALIST.heartDamage);
        assertThrows(IllegalArgumentException.class,()->new WaveCatalog.Group(EnemyType.FAST,0,0,2));
    }

    private Run fixture(DefenderType slime,DefenderType flower,EnemyType type,int count) throws Exception {
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var board=new PreparationBoard(level.grid(),140,Set.of(DefenderType.values()));
        board.place(slime,new Cell(1,0));
        if(flower!=null)board.place(flower,new Cell(2,0));
        var wave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(type,count,0,1)),0);
        return new Run(board,new BattleSimulation(board,20,List.of(wave),catalog(),42));
    }
    private Run levelFixture(int copies,int rank) throws Exception {
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var board=new PreparationBoard(level.grid(),500,Set.of(DefenderType.values()));
        for(int i=0;i<copies;i++)assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,new Cell(1,0)));
        var wave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)),0);
        return new Run(board,new BattleSimulation(board,20,List.of(wave),catalog(),42,Map.of(FIRE_SLIME,rank)));
    }
    @Test public void localLevelAndProfileRankScalePrimaryDamageIndependently() throws Exception {
        var base=levelFixture(1,1);var rank2=levelFixture(1,2);var level3=levelFixture(3,1);
        base.sim.start();rank2.sim.start();level3.sim.start();
        base.sim.step();rank2.sim.step();level3.sim.step();
        double baseHp=base.sim.snapshot().enemies().get(0).hp();
        double rankHp=rank2.sim.snapshot().enemies().get(0).hp();
        double levelHp=level3.sim.snapshot().enemies().get(0).hp();
        assertEquals(24,180-baseHp,1e-9);
        assertEquals(25.92,180-rankHp,1e-9);
        assertEquals(54,180-levelHp,1e-9);
        assertEquals(58.32,DevelopmentRules.damage(FIRE_SLIME,2,3),1e-9);
        assertEquals(24,level3.sim.damage(FIRE_SLIME),1e-9);
        assertEquals(54,level3.sim.damage(FIRE_SLIME,3),1e-9);
    }

    @Test public void burnRefreshAndSpecialistResistance() throws Exception {
        var normal=fixture(FIRE_SLIME,NATURE_FLOWER,EnemyType.HEAVY,1);
        var resist=fixture(FIRE_SLIME,NATURE_FLOWER,EnemyType.SPECIALIST,1);
        assertTrue(normal.sim.start());assertTrue(resist.sim.start());
        normal.sim.step();resist.sim.step();
        assertTrue(normal.sim.snapshot().enemies().get(0).burning());
        assertEquals(156,normal.sim.snapshot().enemies().get(0).hp(),1e-8);
        assertEquals(76,resist.sim.snapshot().enemies().get(0).hp(),1e-8);
        normal.sim.step();assertEquals(156-24*.35/30,normal.sim.snapshot().enemies().get(0).hp(),1e-8);
    }
    @Test public void waterChainHitsTwoDistinctTargetsWithoutRecursion() throws Exception {
        var linked=fixture(WATER_SLIME,ELECTRIC_FLOWER,EnemyType.HEAVY,4);
        var plain=fixture(WATER_SLIME,null,EnemyType.HEAVY,4);
        linked.sim.start();plain.sim.start();
        for(int i=0;i<26;i++){linked.sim.step();plain.sim.step();}
        double linkedHP=linked.sim.snapshot().enemies().stream().mapToDouble(BattleSimulation.EnemyView::hp).sum();
        double plainHP=plain.sim.snapshot().enemies().stream().mapToDouble(BattleSimulation.EnemyView::hp).sum();
        assertEquals(15,plainHP-linkedHP,1e-8);
        assertEquals(3,linked.sim.snapshot().shots().size());
    }
}
