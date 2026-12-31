package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

public class BattleSimulationTest {
    static Synergies catalog() throws Exception {return SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));}
    record Run(PreparationBoard board,BattleSimulation sim){}
    static double sumHP(BattleSimulation sim){return sim.snapshot().enemies().stream().mapToDouble(BattleSimulation.EnemyView::hp).sum();}
    static void stepUntil(BattleSimulation sim,BooleanSupplier condition,int maxTicks){
        for(int i=0;i<maxTicks&&sim.phase()==RUNNING&&!condition.getAsBoolean();i++)sim.step();
        assertTrue("condition not reached in "+maxTicks+" ticks",condition.getAsBoolean());
    }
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
        // Primary damage is now booked only when the first projectile reaches the target.
        stepUntil(base.sim,()->base.sim.snapshot().impacts()>0,40);
        stepUntil(rank2.sim,()->rank2.sim.snapshot().impacts()>0,40);
        stepUntil(level3.sim,()->level3.sim.snapshot().impacts()>0,40);
        double baseHp=sumHP(base.sim),rankHp=sumHP(rank2.sim),levelHp=sumHP(level3.sim);
        assertEquals(24,180-baseHp,1e-9);
        assertEquals(25.92,180-rankHp,1e-9);
        assertEquals(54,180-levelHp,1e-9);
        assertEquals(58.32,DevelopmentRules.damage(FIRE_SLIME,2,3),1e-9);
        assertEquals(24,level3.sim.damage(FIRE_SLIME),1e-9);
        assertEquals(54,level3.sim.damage(FIRE_SLIME,3),1e-9);
        // No damage before impact: the first tick only launches the projectile.
        var probe=levelFixture(1,1);probe.sim.start();probe.sim.step();
        assertEquals(180,sumHP(probe.sim),1e-9);assertEquals(1,probe.sim.snapshot().shotsFired());assertEquals(0,probe.sim.snapshot().impacts());
    }

    @Test public void burnRefreshAndSpecialistResistance() throws Exception {
        var normal=fixture(FIRE_SLIME,NATURE_FLOWER,EnemyType.HEAVY,1);
        var resist=fixture(FIRE_SLIME,NATURE_FLOWER,EnemyType.SPECIALIST,1);
        assertTrue(normal.sim.start());assertTrue(resist.sim.start());
        // No damage before impact: the spawn and launch tick happen first.
        normal.sim.step();resist.sim.step();
        assertEquals(180,sumHP(normal.sim),1e-9);assertEquals(0,normal.sim.snapshot().impacts());
        assertEquals(100,sumHP(resist.sim),1e-9);assertEquals(0,resist.sim.snapshot().impacts());
        stepUntil(normal.sim,()->normal.sim.snapshot().impacts()>0,40);
        stepUntil(resist.sim,()->resist.sim.snapshot().impacts()>0,40);
        assertTrue(normal.sim.snapshot().enemies().get(0).burning());
        assertEquals(156,sumHP(normal.sim),1e-8);
        assertEquals(76,sumHP(resist.sim),1e-8);
        assertEquals(1,(int)normal.sim.snapshot().effects().getOrDefault(Synergies.Effect.IGNITE,0));
        double before=sumHP(normal.sim);
        normal.sim.step();assertEquals(before-24*.35/30,sumHP(normal.sim),1e-8);
    }
    @Test public void waterChainHitsTwoDistinctTargetsWithoutRecursion() throws Exception {
        var linked=fixture(WATER_SLIME,ELECTRIC_FLOWER,EnemyType.HEAVY,4);
        var plain=fixture(WATER_SLIME,null,EnemyType.HEAVY,4);
        linked.sim.start();plain.sim.start();
        for(int i=0;i<60;i++){linked.sim.step();plain.sim.step();}
        double linkedHP=sumHP(linked.sim),plainHP=sumHP(plain.sim);
        // Every impact adds at most two secondary targets at 50% of base damage (2 x 7.5).
        double extra=plainHP-linkedHP;
        assertTrue("chain extra damage should be positive: "+extra,extra>0);
        assertEquals(0,Math.round(extra/(WATER_SLIME.damage()*.5))*WATER_SLIME.damage()*.5-extra,1e-8);
        assertEquals(0,extra/(WATER_SLIME.damage()*.5)-Math.rint(extra/(WATER_SLIME.damage()*.5)),1e-8);
        for(int i=0;i<20;i++){linked.sim.step();plain.sim.step();}
        assertTrue(linked.sim.snapshot().shotsFired()>=2);
        assertTrue(linked.sim.snapshot().effects().getOrDefault(Synergies.Effect.CHAIN,0)>=1);
    }

    @Test public void suggestedOpeningIsLegalAndBurns() throws Exception {
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var board=new PreparationBoard(level.grid(),140,Set.of(FIRE_SLIME,NATURE_FLOWER),Map.of());
        var rules=catalog();
        for(var card:List.of(FIRE_SLIME,NATURE_FLOWER,FIRE_SLIME)){
            var before=board.snapshot();
            var hint=FirstBattle.suggest(board,rules.resolve(before.units()));
            assertEquals(before,board.snapshot());
            assertEquals(card,hint.card());
            assertEquals(PreparationBoard.Outcome.OK,board.place(card,hint.cell()));
        }
        var links=rules.resolve(board.snapshot().units());
        assertTrue(links.values().stream().anyMatch(a->a.has(Synergies.Effect.IGNITE)));
        assertNull(FirstBattle.suggest(board,links).card());
        assertEquals(35,board.mana());
        var waves=WaveCatalog.parse(Files.readString(Path.of("../assets/levels/waves.json")),level.waveIds());
        var r=new Run(board,new BattleSimulation(board,20,waves,rules,42));
        finish(r);finish(r);finish(r);
        assertEquals(VICTORY,r.sim.phase());
        assertNull(r.sim.fatalBreach());
    }

    @Test public void adviceUsesActualLoadoutAndBalance() throws Exception {
        var grid=run(false).board.grid();
        var low=new PreparationBoard(grid,64,Set.of(FIRE_SLIME,NATURE_FLOWER));
        low.place(FIRE_SLIME,new Cell(2,0));
        assertNull(FirstBattle.suggest(low,Map.of()).card());
        var solo=new PreparationBoard(grid,140,Set.of(FIRE_SLIME));
        solo.place(FIRE_SLIME,new Cell(2,0));
        assertEquals(FIRE_SLIME,FirstBattle.suggest(solo,Map.of()).card());
        var reverse=run(false).board;
        var next=FirstBattle.suggest(reverse,Map.of());
        reverse.place(next.card(),next.cell());
        assertTrue(catalog().resolve(reverse.snapshot().units()).values().stream().anyMatch(a->a.has(Synergies.Effect.IGNITE)));
    }

    @Test public void fatalBreachIdentifiesTheFinalEnemyOnly() throws Exception {
        var board=run(false).board;
        var waves=List.of(new WaveCatalog.Wave("loss",List.of(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,30),
                new WaveCatalog.Group(EnemyType.HEAVY,1,10,30)),0));
        var r=new Run(board,new BattleSimulation(board,4,waves,catalog(),42));
        finish(r);
        assertEquals(DEFEAT,r.sim.phase());
        assertEquals(new BattleSimulation.Breach(EnemyType.HEAVY,0,3),r.sim.fatalBreach());
        assertTrue(FirstBattle.loss(r.sim.fatalBreach(),board).contains("Цветы не стреляют"));
        assertNull(run(false).sim.fatalBreach());
    }

    @Test public void actualImpactSurvivesWaveCleanupAtBothSpeeds() throws Exception {
        for(int speed:new int[]{1,2}){
            var b=run(true).board;
            var wave=new WaveCatalog.Wave("one",List.of(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)),0);
            var sim=new BattleSimulation(b,20,List.of(wave),catalog(),77);
            assertTrue(sim.start());
            boolean flight=false;
            for(int frame=0;frame<1000&&sim.phase()==RUNNING;frame++){
                sim.advance(1.0/60,speed);
                var snap=sim.snapshot();
                if(snap.impacts()==0 && !snap.projectiles().isEmpty()){
                    flight=true;
                    assertEquals(0,sim.hitSequence());
                    assertEquals(60,snap.enemies().get(0).hp(),1e-8);
                }
                assertEquals((long)snap.impacts(),sim.hitSequence());
            }
            assertTrue(flight);
            assertEquals(VICTORY,sim.phase());
            assertEquals(3L,sim.hitSequence());
            assertTrue(sim.snapshot().hits().isEmpty());
            sim.advance(.2,speed);
            assertEquals(3L,sim.hitSequence());
        }
    }

    @Test public void nearHeartAndLeakCountsFollowCurrentWave() throws Exception {
        var r=run(false);
        assertTrue(r.sim.start());
        assertEquals(-1,r.sim.threatenedEntry());
        stepUntil(r.sim,()->r.sim.threatenedEntry()==0,600);
        assertEquals(0,r.sim.waveLeaks());
        r.sim.pause();r.sim.advance(.25,2);assertEquals(0,r.sim.threatenedEntry());r.sim.resume();
        stepUntil(r.sim,()->r.sim.phase()==PREP,1200);
        assertEquals(5,r.sim.waveLeaks());
        assertEquals(-1,r.sim.threatenedEntry());
        assertTrue(r.sim.start());
        assertEquals(0,r.sim.waveLeaks());
        assertEquals(5,r.sim.snapshot().leaks());
    }

    @Test public void inspectionTracksResonanceBetweenWaves() throws Exception {
        var r=run(true);
        var unit=r.board.at(new Cell(2,0));
        assertEquals(2.5,r.sim.effectiveRadius(unit),1e-8);
        finish(r);
        assertEquals(PreparationBoard.Outcome.OK,r.board.place(FIRE_FLOWER,new Cell(1,0)));
        assertEquals(2.75,r.sim.effectiveRadius(unit),1e-8);
        assertTrue(r.sim.start());
        assertEquals(2.75,r.sim.effectiveRadius(unit),1e-8);
    }
}
