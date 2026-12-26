package com.niqzaz.lazykingdoms.presentation;

import com.niqzaz.lazykingdoms.battle.Synergies;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks the LK-ART-01.1 activation flash per slime as a 360 ms one-shot (6 frames × 60 ms).
 *
 * <p>It consumes only the <em>actual</em> resolved links of the board (never the placement
 * forecast), so a projected link can never start a flash. A flash starts only when the visual
 * state of a slime really changes to {@code ACTIVE_IGNITE} or {@code COMBINED_IGNITE_CRITICAL};
 * recomputing the same state on every frame does not restart or loop it. Deactivation clears the
 * flash in the same frame, because the flash is derived from the current state each call.</p>
 */
public final class SynergyVisualTracker {
    public enum Flash { NONE, IGNITE, COMBINED_IGNITE_CRITICAL }

    private static final class Entry {
        SynergyVisual.State state = SynergyVisual.State.NORMAL;
        String linkKey = "";
        Flash flash = Flash.NONE;
        float elapsed;
    }

    private final Map<Long, Entry> entries = new HashMap<>();
    private int activeFlashes;

    /**
     * @param actual       the resolved links of the board ({@code Synergies.resolve} / RevisionCache)
     * @param visualDelta  seconds of battle visual time since the previous frame (0 on pause/overlay)
     */
    public void update(Map<Long, Synergies.ActiveAuras> actual, float visualDelta) {
        float dt = Math.max(0f, visualDelta);
        for (Entry entry : entries.values()) advance(entry, dt);
        int flashes = 0;
        entries.keySet().removeIf(id -> actual == null || !actual.containsKey(id));
        if (actual != null) {
            for (var e : actual.entrySet()) {
                List<Synergies.Link> links = e.getValue() == null ? List.of() : e.getValue().links();
                SynergyVisual.State state = SynergyVisual.stateOf(links);
                String key = linkKey(links);
                Entry entry = entries.get(e.getKey());
                if (entry == null) {
                    entry = new Entry();
                    entry.state = state;
                    entry.linkKey = key;
                    entries.put(e.getKey(), entry);
                    if (state != SynergyVisual.State.NORMAL) start(entry, state);
                } else if (!entry.linkKey.equals(key)) {
                    boolean stateChanged = entry.state != state;
                    entry.state = state;
                    entry.linkKey = key;
                    if (stateChanged) {
                        if (state == SynergyVisual.State.NORMAL) entry.flash = Flash.NONE; // deactivation: no leftover flash
                        else start(entry, state);
                    }
                }
                if (entry.flash != Flash.NONE) flashes++;
            }
        }
        activeFlashes = flashes;
    }

    private static void advance(Entry entry, float dt) {
        if (entry.flash == Flash.NONE) return;
        entry.elapsed += dt;
        if (entry.elapsed >= SynergyVisual.ACTIVATION_SECONDS - 1e-6f) {
            entry.elapsed = 0f;
            entry.flash = Flash.NONE; // one-shot finished: after that only the permanent indicators remain
        }
    }

    private static void start(Entry entry, SynergyVisual.State state) {
        entry.flash = switch (state) {
            case ACTIVE_IGNITE -> Flash.IGNITE;
            case COMBINED_IGNITE_CRITICAL -> Flash.COMBINED_IGNITE_CRITICAL;
            default -> Flash.NONE; // other effects have no approved activation art (LK-ART-02)
        };
        entry.elapsed = 0f;
    }

    private static String linkKey(List<Synergies.Link> links) {
        if (links == null || links.isEmpty()) return "";
        StringBuilder key = new StringBuilder();
        for (var link : links) key.append(link.rule().id()).append('@').append(link.flower().id())
                .append(':').append(link.flower().cell().col()).append('x').append(link.flower().cell().row()).append(';');
        return key.toString();
    }

    /** 0..5 while a one-shot flash is playing, -1 otherwise. */
    public int flashFrame(long slimeId) {
        Entry entry = entries.get(slimeId);
        if (entry == null || entry.flash == Flash.NONE) return -1;
        return SynergyVisual.activationFrame(entry.elapsed);
    }

    public Flash flash(long slimeId) {
        Entry entry = entries.get(slimeId);
        return entry == null ? Flash.NONE : entry.flash;
    }

    public int activeFlashes() { return activeFlashes; }

    public void clear() {
        entries.clear();
        activeFlashes = 0;
    }
}
