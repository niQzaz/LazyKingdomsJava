package com.niqzaz.lazykingdoms.presentation;

import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Activation flash is a 360 ms one-shot on real state changes only: no restart, no loop, timely removal. */
public class SynergyVisualTrackerTest {
    private static final long SLIME = 1;
    private static Synergies.Rule rule(Synergies.Effect effect, String id) {
        Synergies.Params params = switch (effect) {
            case IGNITE -> new Synergies.Params(0.3, 90, 0, 0, 0, 0, 0, 0);
            case CRITICAL -> new Synergies.Params(0, 0, 0, 0, 0.3, 2, 0, 0);
            case CHAIN -> new Synergies.Params(0.5, 0, 1.5, 2, 0, 0, 0, 0);
            default -> throw new IllegalArgumentException(effect.name());
        };
        DefenderType flower = effect == Synergies.Effect.CRITICAL ? DefenderType.LIGHT_FLOWER
                : effect == Synergies.Effect.CHAIN ? DefenderType.ELECTRIC_FLOWER : DefenderType.NATURE_FLOWER;
        Synergies.Rule r = new Synergies.Rule(id, DefenderType.FIRE_SLIME, flower, effect, 10, params);
        return r;
    }
    private static Synergies.Link link(Synergies.Effect effect, long flowerId, int col, int row) {
        var slime = new PreparationBoard.Unit(SLIME, DefenderType.FIRE_SLIME, new Cell(2, 2), 40, 1);
        var flower = new PreparationBoard.Unit(flowerId, rule(effect, "x").flower(), new Cell(col, row), 25, 1);
        String id = switch (effect) {
            case IGNITE -> "fire_nature"; case CRITICAL -> "fire_light"; default -> "fire_electric";
        };
        return new Synergies.Link(slime, flower, rule(effect, id));
    }
    private static final Synergies.Link IGNITE = link(Synergies.Effect.IGNITE, 2, 3, 2);
    private static final Synergies.Link CRITICAL = link(Synergies.Effect.CRITICAL, 3, 1, 1);
    private static final Synergies.Link CHAIN = link(Synergies.Effect.CHAIN, 4, 2, 3);

    private static Map<Long, Synergies.ActiveAuras> map(Synergies.Link... links) {
        var m = new LinkedHashMap<Long, Synergies.ActiveAuras>();
        m.put(SLIME, new Synergies.ActiveAuras(List.of(links), List.of()));
        return m;
    }

    @Test public void normalStartsNothingAndNeverShowsFlash() {
        var tracker = new SynergyVisualTracker();
        for (int i = 0; i < 100; i++) tracker.update(map(), 0.016f);
        assertEquals(SynergyVisualTracker.Flash.NONE, tracker.flash(SLIME));
        assertEquals(-1, tracker.flashFrame(SLIME));
        assertEquals(0, tracker.activeFlashes());
    }

    @Test public void activeLinkFlashesExactlySixFramesOfSixtyMsThenStops() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(), 0f);
        tracker.update(map(IGNITE), 0f);                      // actual state change → flash starts
        assertEquals(SynergyVisualTracker.Flash.IGNITE, tracker.flash(SLIME));
        assertEquals(0, tracker.flashFrame(SLIME));
        int[] expected = {0, 1, 2, 3, 4, 5};
        for (int frame = 1; frame < 6; frame++) {
            tracker.update(map(IGNITE), 0.06f);
            assertEquals("frame " + frame, expected[frame], tracker.flashFrame(SLIME));
            assertEquals(SynergyVisualTracker.Flash.IGNITE, tracker.flash(SLIME));
        }
        tracker.update(map(IGNITE), 0.06f);                   // 6 × 0.06 s = 0.36 s → one-shot finished
        assertEquals(SynergyVisualTracker.Flash.NONE, tracker.flash(SLIME));
        assertEquals(-1, tracker.flashFrame(SLIME));
        for (int i = 0; i < 200; i++) tracker.update(map(IGNITE), 0.05f); // 10 more seconds: no loop, no restart
        assertEquals(SynergyVisualTracker.Flash.NONE, tracker.flash(SLIME));
        assertEquals(-1, tracker.flashFrame(SLIME));
    }

    @Test public void recomputingSameStateDoesNotRestartTheFlash() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(), 0f);
        tracker.update(map(IGNITE), 0f);
        tracker.update(map(IGNITE), 0.10f);                   // frame 1
        assertEquals(1, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE), 0.10f);                   // frame 3, NOT reset to 1
        assertEquals(3, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE), 0.10f);                   // frame 5
        assertEquals(5, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE), 0.10f);                   // 0.40 s → done
        assertEquals(-1, tracker.flashFrame(SLIME));
    }

    @Test public void frozenVisualTimePausesButDoesNotCancelTheOneShot() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(), 0f);
        tracker.update(map(IGNITE), 0f);
        tracker.update(map(IGNITE), 0.06f);
        assertEquals(1, tracker.flashFrame(SLIME));
        for (int i = 0; i < 120; i++) tracker.update(map(IGNITE), 0f); // paused frames
        assertEquals(1, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE), 0.30f);                   // 0.36 s → done
        assertEquals(-1, tracker.flashFrame(SLIME));
    }

    @Test public void combinedPairStartsItsOwnFlashWhenCriticalIsAdded() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(), 0f);
        tracker.update(map(IGNITE), 0f);
        tracker.update(map(IGNITE), 0.12f);
        assertEquals(SynergyVisualTracker.Flash.IGNITE, tracker.flash(SLIME));
        tracker.update(map(IGNITE, CRITICAL), 0f);            // active → combined: state changed
        assertEquals(SynergyVisualTracker.Flash.COMBINED_IGNITE_CRITICAL, tracker.flash(SLIME));
        assertEquals(0, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE, CRITICAL), 0.30f);
        assertEquals(5, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE, CRITICAL), 0.06f);
        assertEquals(-1, tracker.flashFrame(SLIME));
        assertEquals(SynergyVisualTracker.Flash.NONE, tracker.flash(SLIME));
        // Same pair recomputed: permanent state stays, no new flash.
        for (int i = 0; i < 50; i++) tracker.update(map(IGNITE, CRITICAL), 0.03f);
        assertEquals(-1, tracker.flashFrame(SLIME));
    }

    @Test public void removingCriticalReturnsToActiveWithNewIgniteFlash() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(IGNITE, CRITICAL), 0f);
        tracker.update(map(IGNITE, CRITICAL), 0.36f);
        assertEquals(-1, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE), 0f);                      // combined → active: state changed
        assertEquals(SynergyVisualTracker.Flash.IGNITE, tracker.flash(SLIME));
        assertEquals(0, tracker.flashFrame(SLIME));
    }

    @Test public void deactivationRemovesStaleFlashImmediately() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(), 0f);
        tracker.update(map(IGNITE), 0f);
        tracker.update(map(IGNITE), 0.06f);
        assertEquals(1, tracker.flashFrame(SLIME));
        tracker.update(map(), 0f);                            // flower removed / link lost
        assertEquals(SynergyVisualTracker.Flash.NONE, tracker.flash(SLIME));
        assertEquals(-1, tracker.flashFrame(SLIME));
        assertEquals(0, tracker.activeFlashes());
        // Re-linking later is a real change and starts a fresh flash once.
        tracker.update(map(IGNITE), 0f);
        assertEquals(0, tracker.flashFrame(SLIME));
        tracker.update(map(IGNITE), 0.36f);
        assertEquals(-1, tracker.flashFrame(SLIME));
    }

    @Test public void flowerSwapWithSameEffectRestartsOnlyWhenStateReallyChanges() {
        var tracker = new SynergyVisualTracker();
        var natureA = link(Synergies.Effect.IGNITE, 2, 3, 2);
        var natureB = link(Synergies.Effect.IGNITE, 5, 2, 3);
        tracker.update(map(natureA), 0f);
        tracker.update(map(natureA), 0.36f);
        assertEquals(-1, tracker.flashFrame(SLIME));
        // Same effect, different flower unit: the visual state (ACTIVE_IGNITE) did not change → no flash.
        tracker.update(map(natureB), 0f);
        assertEquals(-1, tracker.flashFrame(SLIME));
    }

    @Test public void otherEffectsHaveNoApprovedFlashButStayTracked() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(CHAIN), 0f);
        assertEquals(SynergyVisualTracker.Flash.NONE, tracker.flash(SLIME));
        assertEquals(-1, tracker.flashFrame(SLIME));
        // chain → ignite is a real state change: the approved ignite flash plays.
        tracker.update(map(IGNITE), 0f);
        assertEquals(SynergyVisualTracker.Flash.IGNITE, tracker.flash(SLIME));
        // ignite → chain: fallback state, no leftover flash.
        tracker.update(map(CHAIN), 0f);
        assertEquals(SynergyVisualTracker.Flash.NONE, tracker.flash(SLIME));
        assertEquals(-1, tracker.flashFrame(SLIME));
    }

    @Test public void removedSlimeDropsItsTrackingEntryAndClearResetsEverything() {
        var tracker = new SynergyVisualTracker();
        tracker.update(map(IGNITE), 0f);
        assertEquals(1, tracker.activeFlashes());
        tracker.update(Map.of(), 0f);
        assertEquals(-1, tracker.flashFrame(SLIME));
        assertEquals(0, tracker.activeFlashes());
        tracker.update(map(IGNITE), 0f);
        tracker.clear();
        assertEquals(-1, tracker.flashFrame(SLIME));
        assertEquals(0, tracker.activeFlashes());
        tracker.update(map(IGNITE), 0f);
        assertEquals(0, tracker.flashFrame(SLIME));
    }
}
