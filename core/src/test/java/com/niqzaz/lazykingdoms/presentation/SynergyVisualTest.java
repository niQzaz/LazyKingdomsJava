package com.niqzaz.lazykingdoms.presentation;

import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

/** Pure LK-ART-01.1 synergy visual language and animation timing (no GL context). */
public class SynergyVisualTest {
    private static Synergies.Rule rule(Synergies.Effect effect) {
        Synergies.Params params = switch (effect) {
            case IGNITE -> new Synergies.Params(0.3, 90, 0, 0, 0, 0, 0, 0);
            case CRITICAL -> new Synergies.Params(0, 0, 0, 0, 0.3, 2, 0, 0);
            case CHAIN -> new Synergies.Params(0.5, 0, 1.5, 2, 0, 0, 0, 0);
            default -> null;
        };
        DefenderType slime = DefenderType.FIRE_SLIME;
        DefenderType flower = effect == Synergies.Effect.CRITICAL ? DefenderType.LIGHT_FLOWER
                : effect == Synergies.Effect.CHAIN ? DefenderType.ELECTRIC_FLOWER : DefenderType.NATURE_FLOWER;
        return new Synergies.Rule("r_" + effect.name().toLowerCase(), slime, flower, effect, 10, params);
    }
    private static Synergies.Link link(Synergies.Effect effect, long flowerId, int col, int row) {
        var slime = new PreparationBoard.Unit(1, DefenderType.FIRE_SLIME, new Cell(2, 2), 40, 1);
        var flower = new PreparationBoard.Unit(flowerId, rule(effect).flower(), new Cell(col, row), 25, 1);
        return new Synergies.Link(slime, flower, rule(effect));
    }

    @Test public void fourStatesFromAcceptedLinksOnly() {
        assertEquals(SynergyVisual.State.NORMAL, SynergyVisual.stateOf(List.of()));
        assertEquals(SynergyVisual.State.NORMAL, SynergyVisual.stateOf(null));
        List<Synergies.Link> ignite = List.of(link(Synergies.Effect.IGNITE, 2, 3, 2));
        assertEquals(SynergyVisual.State.ACTIVE_IGNITE, SynergyVisual.stateOf(ignite));
        List<Synergies.Link> combined = List.of(link(Synergies.Effect.IGNITE, 2, 3, 2), link(Synergies.Effect.CRITICAL, 3, 1, 1));
        assertEquals(SynergyVisual.State.COMBINED_IGNITE_CRITICAL, SynergyVisual.stateOf(combined));
        // Reversed order still combined.
        assertEquals(SynergyVisual.State.COMBINED_IGNITE_CRITICAL, SynergyVisual.stateOf(List.of(combined.get(1), combined.get(0))));
        // Two non ignite+critical links are a documented fallback state, never "combined".
        List<Synergies.Link> chain = List.of(link(Synergies.Effect.CHAIN, 2, 3, 2), link(Synergies.Effect.CRITICAL, 3, 1, 1));
        assertEquals(SynergyVisual.State.OTHER, SynergyVisual.stateOf(chain));
        assertEquals(SynergyVisual.State.OTHER, SynergyVisual.stateOf(List.of(link(Synergies.Effect.CHAIN, 2, 3, 2))));
    }

    @Test public void ringAndBadgeLanguageMatchesLkArt011() {
        assertEquals(0, SynergyVisual.ringCount(SynergyVisual.State.NORMAL, 0));
        assertEquals(1, SynergyVisual.ringCount(SynergyVisual.State.ACTIVE_IGNITE, 1));
        assertEquals(2, SynergyVisual.ringCount(SynergyVisual.State.COMBINED_IGNITE_CRITICAL, 2));
        assertEquals(2, SynergyVisual.ringCount(SynergyVisual.State.OTHER, 2));
        assertEquals(1, SynergyVisual.ringCount(SynergyVisual.State.OTHER, 1));
        assertEquals("ring_aura_ignite", SynergyVisual.ringSpriteId(List.of(link(Synergies.Effect.IGNITE, 2, 3, 2))));
        assertEquals("ring_aura_critical", SynergyVisual.ringSpriteId(List.of(link(Synergies.Effect.CRITICAL, 2, 3, 2))));
        assertEquals("ring_combined_ignite_critical", SynergyVisual.ringSpriteId(List.of(
                link(Synergies.Effect.IGNITE, 2, 3, 2), link(Synergies.Effect.CRITICAL, 3, 1, 1))));
        // Effects without approved ring art keep the temporary procedural fallback (null sprite id).
        assertNull(SynergyVisual.ringSpriteId(List.of(link(Synergies.Effect.CHAIN, 2, 3, 2))));
        assertNull(SynergyVisual.ringSpriteId(List.of(link(Synergies.Effect.CHAIN, 2, 3, 2), link(Synergies.Effect.CRITICAL, 3, 1, 1))));
        assertNull(SynergyVisual.ringSpriteId(List.of()));
        assertEquals("badge_ignite", SynergyVisual.badgeSpriteId(Synergies.Effect.IGNITE));
        assertEquals("badge_critical", SynergyVisual.badgeSpriteId(Synergies.Effect.CRITICAL));
        for (var effect : List.of(Synergies.Effect.IGNITE, Synergies.Effect.CRITICAL, Synergies.Effect.CHAIN, Synergies.Effect.EXPLOSION,
                Synergies.Effect.VAMPIRISM, Synergies.Effect.GOLD_VEIN, Synergies.Effect.PURE_RESONANCE))
            assertNotNull(effect.name(), SynergyVisual.badgeSpriteId(effect));
        assertNull(SynergyVisual.badgeSpriteId(Synergies.Effect.STEAM));
        assertEquals("activation_ignite_once6", SynergyVisual.activationAnimation(SynergyVisual.State.ACTIVE_IGNITE));
        assertEquals("activation_combined_once6", SynergyVisual.activationAnimation(SynergyVisual.State.COMBINED_IGNITE_CRITICAL));
        assertNull(SynergyVisual.activationAnimation(SynergyVisual.State.OTHER));
        assertNull(SynergyVisual.activationAnimation(SynergyVisual.State.NORMAL));
        // LK-ART-01.1 timing: 6 × 60 ms = 360 ms one-shot.
        assertEquals(0.36f, SynergyVisual.ACTIVATION_SECONDS, 1e-6f);
        assertEquals(0.13f, SynergyVisual.IDLE_FRAME_SECONDS, 1e-6f);
        assertEquals(0.07f, SynergyVisual.ATTACK_FRAME_SECONDS, 1e-6f);
        assertEquals(0.1875f, SynergyVisual.BADGE_TO_SPRITE, 1e-6f); // 24 px badge on a 128 px unit
        assertEquals(58f, SynergyVisual.BADGE_ANGLE_DEGREES, 0f);
        assertEquals(0.42f, SynergyVisual.BADGE_GAP, 1e-6f);
    }

    @Test public void frameTimingIsDeterministicAndFpsIndependent() {
        assertEquals(0, SynergyVisual.idleFrame(0f, 6));
        assertEquals(0, SynergyVisual.idleFrame(0.129f, 6));
        assertEquals(1, SynergyVisual.idleFrame(0.13f, 6));
        assertEquals(5, SynergyVisual.idleFrame(0.65f, 6));
        assertEquals(0, SynergyVisual.idleFrame(0.78f, 6)); // loops
        // Attack: one-shot clamps on the last frame; negative elapsed is idle (-1).
        assertEquals(-1, SynergyVisual.attackFrame(-0.01f, 7));
        assertEquals(0, SynergyVisual.attackFrame(0f, 7));
        assertEquals(1, SynergyVisual.attackFrame(0.07f, 7));
        assertEquals(6, SynergyVisual.attackFrame(0.42f, 7));
        assertEquals(6, SynergyVisual.attackFrame(0.48f, 7));
        assertEquals(0.49f, SynergyVisual.attackSeconds(7), 1e-6f);
        // Projectile: frame from simulation age (2 ticks = 66.7 ms per frame).
        assertEquals(0, SynergyVisual.projectileFrame(0, 4));
        assertEquals(0, SynergyVisual.projectileFrame(1, 4));
        assertEquals(1, SynergyVisual.projectileFrame(2, 4));
        assertEquals(3, SynergyVisual.projectileFrame(6, 4));
        assertEquals(0, SynergyVisual.projectileFrame(8, 4));
        assertEquals(0, SynergyVisual.projectileFrame(-5, 4));
        // Impact: 12 tick lifetime, 6 frames, 2 ticks per frame.
        assertEquals(0, SynergyVisual.impactFrame(12, 6));
        assertEquals(0, SynergyVisual.impactFrame(11, 6));
        assertEquals(1, SynergyVisual.impactFrame(10, 6));
        assertEquals(5, SynergyVisual.impactFrame(2, 6));
        assertEquals(5, SynergyVisual.impactFrame(1, 6));
        assertEquals(0, SynergyVisual.impactFrame(99, 6));
        // Activation: 0..5 then finished.
        assertEquals(0, SynergyVisual.activationFrame(0f));
        assertEquals(1, SynergyVisual.activationFrame(0.06f));
        assertEquals(2, SynergyVisual.activationFrame(0.13f));
        assertEquals(5, SynergyVisual.activationFrame(0.30f));
        assertEquals(5, SynergyVisual.activationFrame(0.359f));
        // Damage numbers rise and fade with the same 12-tick lifetime.
        assertTrue(SynergyVisual.damageRise(12) < SynergyVisual.damageRise(6));
        assertTrue(SynergyVisual.damageRise(1) > SynergyVisual.damageRise(12));
        assertEquals(1f, SynergyVisual.damageAlpha(12), 1e-6f);
        assertEquals(0.5f, SynergyVisual.damageAlpha(2), 1e-6f);
        assertEquals(0f, SynergyVisual.damageAlpha(0), 1e-6f);
    }
}
