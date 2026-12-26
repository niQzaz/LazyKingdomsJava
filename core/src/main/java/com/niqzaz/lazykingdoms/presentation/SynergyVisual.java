package com.niqzaz.lazykingdoms.presentation;

import com.niqzaz.lazykingdoms.battle.Synergies;
import java.util.List;

/**
 * Pure (Gdx-free) rules of the LK-ART-01.1 synergy visual language and of the frame timing used by
 * {@link BoardRenderer}. Nothing here touches the simulation: the renderer feeds it the
 * authoritative snapshot (pulses/hits ticks, projectile age) and the resolved links, so every
 * decision is deterministic, independent of the frame rate and unit-testable on a plain JVM.
 */
public final class SynergyVisual {
    private SynergyVisual() {}

    /** Four visual states of a slime, derived only from its accepted links. */
    public enum State { NORMAL, ACTIVE_IGNITE, COMBINED_IGNITE_CRITICAL, OTHER }

    // ---- Synergy language (LK-ART-01.1) ----
    public static final int ACTIVATION_FRAMES = 6;
    public static final float ACTIVATION_FRAME_SECONDS = 0.06f;
    public static final float ACTIVATION_SECONDS = ACTIVATION_FRAMES * ACTIVATION_FRAME_SECONDS; // 0.36 s one-shot
    public static final int RING_OUTER_RX = 102, RING_OUTER_RY = 27;   // canvas px, contour of the outer ring
    public static final int RING_INNER_RX = 66, RING_INNER_RY = 17;    // canvas px, contour of the combined inner ring
    public static final float BADGE_ANGLE_DEGREES = 58f;
    public static final float BADGE_GAP = 0.42f;
    public static final float BADGE_TO_SPRITE = 24f / 128f;            // 24 px badge on a 128 px unit (field preview)

    // ---- Animation timing ----
    public static final int IDLE_FRAMES = 6;
    public static final float IDLE_FRAME_SECONDS = 0.13f;              // 0.78 s breathing loop
    public static final int ATTACK_FRAMES = 7;
    public static final float ATTACK_FRAME_SECONDS = 0.07f;            // 0.49 s one-shot
    public static final int PROJECTILE_FRAMES = 4;
    public static final int IMPACT_FRAMES = 6;
    public static final int VFX_TICKS = 12;                            // pulse/hit lifetime: 2 ticks (66 ms) per frame

    /** normal — no ring; active — exactly one IGNITE link; combined — exactly IGNITE + CRITICAL; other — fallback. */
    public static State stateOf(List<Synergies.Link> links) {
        if (links == null || links.isEmpty()) return State.NORMAL;
        if (links.size() == 1) return links.get(0).rule().effect() == Synergies.Effect.IGNITE ? State.ACTIVE_IGNITE : State.OTHER;
        boolean ignite = false, critical = false;
        for (var link : links) {
            if (link.rule().effect() == Synergies.Effect.IGNITE) ignite = true;
            if (link.rule().effect() == Synergies.Effect.CRITICAL) critical = true;
        }
        return links.size() == 2 && ignite && critical ? State.COMBINED_IGNITE_CRITICAL : State.OTHER;
    }

    /** Number of ground rings: none for normal, one per accepted link otherwise (at most two, ever). */
    public static int ringCount(State state, int linkCount) {
        return state == State.NORMAL ? 0 : Math.max(1, Math.min(2, linkCount));
    }

    /**
     * Approved ring sprite for a link set, or {@code null} when only the temporary procedural
     * fallback (same 102×27 / 66×17 contour, effect colour) exists. Chain, explosion, vampirism,
     * gold_vein, pure_resonance and non ignite+critical combined pairs are such fallbacks (LK-ART-02).
     */
    public static String ringSpriteId(List<Synergies.Link> links) {
        State state = stateOf(links);
        if (state == State.ACTIVE_IGNITE) return "ring_aura_ignite";
        if (state == State.COMBINED_IGNITE_CRITICAL) return "ring_combined_ignite_critical";
        if (state == State.OTHER && links.size() == 1 && links.get(0).rule().effect() == Synergies.Effect.CRITICAL)
            return "ring_aura_critical";
        return null;
    }

    /** Registry sprite id of the compact badge for an effect, or {@code null} for future forms. */
    public static String badgeSpriteId(Synergies.Effect effect) {
        if (effect == null) return null;
        return switch (effect) {
            case IGNITE -> "badge_ignite"; case CRITICAL -> "badge_critical"; case CHAIN -> "badge_chain";
            case EXPLOSION -> "badge_explosion"; case VAMPIRISM -> "badge_vampirism";
            case GOLD_VEIN -> "badge_gold_vein"; case PURE_RESONANCE -> "badge_pure_resonance";
            default -> null;
        };
    }

    /** Registry animation key of the one-shot activation flash for a state, or {@code null}. */
    public static String activationAnimation(State state) {
        return switch (state) {
            case ACTIVE_IGNITE -> "activation_ignite_once6";
            case COMBINED_IGNITE_CRITICAL -> "activation_combined_once6";
            default -> null;
        };
    }

    /** Idle loops on shared visual time, so every slime of the same kind breathes in step (stable batching). */
    public static int idleFrame(float visualTime, int frames) {
        if (frames <= 1 || !(visualTime > 0f)) return 0;
        return Math.floorMod((int) Math.floor(visualTime / IDLE_FRAME_SECONDS + 1e-4f), frames);
    }

    /** Attack is a one-shot: negative elapsed means idle; the frame clamps to the last one while finishing. */
    public static int attackFrame(float elapsed, int frames) {
        if (elapsed < 0f || frames <= 0) return -1;
        return Math.min(frames - 1, (int) Math.floor(elapsed / ATTACK_FRAME_SECONDS + 1e-4f));
    }

    public static float attackSeconds(int frames) { return frames * ATTACK_FRAME_SECONDS; }

    /** Projectile loop from the simulation age in ticks (0 = the tick it was fired), two ticks per frame. */
    public static int projectileFrame(int ageTicks, int frames) {
        if (frames <= 1) return 0;
        return Math.max(0, ageTicks / 2) % frames;
    }

    /** Impact one-shot from snapshot ticks remaining: ticks 12..11 → frame 0, ticks 2..1 → last frame. */
    public static int impactFrame(int ticksLeft, int frames) {
        if (frames <= 0) return 0;
        return Math.min(frames - 1, Math.max(0, VFX_TICKS - ticksLeft) / 2);
    }

    public static int activationFrame(float elapsed) {
        return Math.min(ACTIVATION_FRAMES - 1, Math.max(0, (int) Math.floor(elapsed / ACTIVATION_FRAME_SECONDS + 1e-4f)));
    }

    /** Floating damage number: rises for the whole 12-tick lifetime and fades during the last third. */
    public static float damageRise(int ticksLeft) {
        float age = (VFX_TICKS - Math.max(0, Math.min(VFX_TICKS, ticksLeft))) / (float) VFX_TICKS;
        return 0.12f + age * 0.30f;
    }

    public static float damageAlpha(int ticksLeft) {
        return Math.max(0f, Math.min(1f, ticksLeft / 4f));
    }
}
