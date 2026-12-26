package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.EnemyType;
import com.niqzaz.lazykingdoms.content.WaveCatalog;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * LK-ART-01.2 visual-only hit log and projectile source: the snapshot must expose damage at the
 * exact tick HP drops, never before impact, and must not change combat outcomes.
 */
public class HitVisualTest {
    private static Synergies catalog() throws Exception { return BattleSimulationTest.catalog(); }
    private static Grid straight(int width) {
        var route = new ArrayList<Cell>();
        for (int c = 0; c < width; c++) route.add(new Cell(c, 0));
        return new Grid(width, 4, route, Set.of());
    }
    private static WaveCatalog.Wave wave(WaveCatalog.Group... groups) {
        return new WaveCatalog.Wave("fixture", List.of(groups), 0);
    }
    private static double enemyHp(BattleSimulation s, long id) {
        return s.snapshot().enemies().stream().filter(e -> e.id() == id).mapToDouble(BattleSimulation.EnemyView::hp).findFirst().orElse(-1);
    }

    @Test public void projectileCarriesItsShooterAndHitsAppearExactlyWhenHpDrops() throws Exception {
        var cat = catalog();
        var grid = straight(16);
        var board = new PreparationBoard(grid, 500, Set.of(DefenderType.values()));
        assertEquals(PreparationBoard.Outcome.OK, board.place(DefenderType.FIRE_SLIME, new Cell(0, 1)));
        long shooterId = board.snapshot().units().get(0).id();
        var sim = new BattleSimulation(board, 20, List.of(wave(new WaveCatalog.Group(EnemyType.ORDINARY, 1, 0, 1))), cat, 7L);
        assertTrue(sim.start());
        int guard = 0;
        while (sim.snapshot().shotsFired() == 0 && guard++ < 400) sim.step();
        var shot = sim.snapshot().projectiles().get(0);
        assertEquals("projectile must know its firing unit", shooterId, shot.sourceId());
        assertEquals(DefenderType.FIRE_SLIME, shot.type());
        // In flight: no hit record and no enemy HP change yet.
        double fullHp = 0;
        int ticks = 0;
        while (sim.snapshot().impacts() == 0 && ticks++ < 120) {
            var snap = sim.snapshot();
            assertFalse("no projectile in flight should have registered a hit", snap.projectiles().isEmpty() && snap.impacts() == 0);
            if (snap.enemies().isEmpty()) { sim.step(); continue; }
            if (fullHp == 0) fullHp = snap.enemies().get(0).hp();
            assertEquals("HP must not drop before the impact tick", fullHp, enemyHp(sim, snap.enemies().get(0).id()), 1e-9);
            assertTrue("hit log must stay empty while the projectile flies", snap.hits().isEmpty());
            sim.step();
        }
        assertTrue("impact happened", sim.snapshot().impacts() > 0);
        var impact = sim.snapshot();
        assertEquals(1, impact.hits().size());
        var hit = impact.hits().get(0);
        assertEquals(DefenderType.FIRE_SLIME, hit.source());
        assertTrue(hit.damage() > 0);
        assertEquals(12, hit.ticks()); // same lifetime as pulses: 6 frames × 2 ticks
        double hpAfter = enemyHp(sim, impact.enemies().get(0).id());
        if (hpAfter >= 0) assertEquals("hit damage equals the HP actually removed", fullHp - hpAfter, hit.damage(), 1e-6);
        var enemyPos = grid.positionAt(impact.enemies().get(0).distance());
        assertEquals("hit position follows the target", enemyPos.col(), hit.col(), 1e-9);
        assertEquals(enemyPos.row(), hit.row(), 1e-9);
        // The log ages by exactly one tick per simulation step and expires after 12 ticks.
        sim.step();
        assertEquals(11, sim.snapshot().hits().get(0).ticks());
        for (int i = 0; i < 11; i++) sim.step();
        assertTrue("hit record expires after 12 ticks", sim.snapshot().hits().stream().noneMatch(h -> h.id() == hit.id()));
    }

    private static BattleSimulation runFixture(Synergies cat) throws Exception {
        var grid = straight(16);
        var board = new PreparationBoard(grid, 500, Set.of(DefenderType.values()));
        assertEquals(PreparationBoard.Outcome.OK, board.place(DefenderType.FIRE_SLIME, new Cell(0, 1)));
        var sim = new BattleSimulation(board, 20, List.of(wave(new WaveCatalog.Group(EnemyType.ORDINARY, 2, 0, 2))), cat, 11L);
        assertTrue(sim.start());
        for (int i = 0; i < 300 && sim.phase() == PreparationBoard.Phase.RUNNING; i++) sim.step();
        return sim;
    }

    @Test public void identicalSeedsProduceIdenticalCombatNumbers() throws Exception {
        var cat = catalog();
        // Same battle with the same seed is deterministic and its damage totals stay exact.
        var a = runFixture(cat);
        var b = runFixture(cat);
        assertEquals(a.snapshot().damageDealt(), b.snapshot().damageDealt(), 0);
        assertEquals(a.snapshot().kills(), b.snapshot().kills());
        assertEquals(a.snapshot().tick(), b.snapshot().tick());
        assertTrue("at least one hit was logged in the fixture", a.snapshot().damageDealt() > 0);
    }
}
