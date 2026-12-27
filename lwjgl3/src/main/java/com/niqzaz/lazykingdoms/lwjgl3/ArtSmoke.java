package com.niqzaz.lazykingdoms.lwjgl3;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.niqzaz.lazykingdoms.LazyKingdomsGame;
import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.presentation.BoardRenderer;
import com.niqzaz.lazykingdoms.presentation.SynergyVisual;
import com.niqzaz.lazykingdoms.world.Cell;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Opt-in desktop evidence run for LK-ART-01.2 (launched with {@code --art-smoke}).
 *
 * <p>It drives the real game (no mock screens) in the synergy test garden with a throw-away save
 * directory, saves real back-buffer screenshots to {@code evidence/lk_art_01_2} and records
 * renderer diagnostics into {@code metrics.json}. The same scenario is run with {@code --legacy}
 * (procedural renderer, {@code -Dlk.legacyRender=true}) into {@code .../legacy} for side-by-side
 * comparison. The script asserts the visual state machine on every step: links, the 360 ms
 * one-shot activation flash (starts once, stops, never restarts from a forecast), attack trigger,
 * projectile flight without premature damage, impact-time HP drop and damage numbers.</p>
 */
final class ArtSmoke extends ApplicationAdapter {
    private static final String PASS = "ArtSmoke PASS";
    private LazyKingdomsGame game;
    private Path saveDir, evidenceDir;
    private boolean legacy;
    private int step;
    private long waitStart;

    // ---- Evidence collected into metrics.json ------------------------------------------------
    private final Map<String, String> states = new LinkedHashMap<>();
    private final Map<String, String> flashWatches = new LinkedHashMap<>();
    private final Map<String, double[]> probes = new LinkedHashMap<>();
    private final List<String> waveLog = new ArrayList<>();
    private final Set<String> waveSeen = new java.util.HashSet<>();
    private final Map<Long, Double> firstHp = new LinkedHashMap<>();
    private final List<String> checks = new ArrayList<>();
    private int waveTicks;
    private String waveVerdict = "";

    // ---- Activation flash watcher -------------------------------------------------------------
    private long watchId;
    private String watchKind, watchPrefix;
    private final TreeSet<Integer> flashFrames = new TreeSet<>();
    private long flashQuietFromNs;
    private long denseQuietFromNs;

    @Override public void create() {
        try { saveDir = Files.createTempDirectory("lk-art-smoke-"); }
        catch (IOException e) { throw new IllegalStateException(e); }
        legacy = Boolean.getBoolean("lk.legacyRender");
        String dir = System.getProperty("lk.evidenceDir", "../evidence/lk_art_01_2");
        evidenceDir = Path.of(dir).toAbsolutePath().normalize();
        try { Files.createDirectories(evidenceDir); }
        catch (IOException e) { throw new IllegalStateException(e); }
        game = new LazyKingdomsGame(saveDir);
        game.create();
        // Probe geometry shared with the QA script (world units, y-up: row 0 is the top row of the 4-row grid).
        probes.put("slime_2_2_centre", centre(2, 2));
        probes.put("slime_2_2_ground", ground(2, 2));
        probes.put("slime_2_2_badge_r", badge(2, 2, 0, 1));
        probes.put("slime_2_2_ring_tip_r", new double[]{centre(2, 2)[0] + BoardRenderer.RING_OUTER_RX * 0.92, centre(2, 2)[1] - BoardRenderer.GROUND_OFFSET});
        probes.put("slime_2_2_ring_tip_l", new double[]{centre(2, 2)[0] - BoardRenderer.RING_OUTER_RX * 0.92, centre(2, 2)[1] - BoardRenderer.GROUND_OFFSET});
        probes.put("combined_6_1_ground", ground(6, 1));
        probes.put("combined_6_1_badge_r", badge(6, 1, 0, 2));
        probes.put("combined_6_1_badge_l", badge(6, 1, 1, 2));
        probes.put("slime_6_3_ground", ground(6, 3));
        probes.put("slime_6_3_badge_r", badge(6, 3, 0, 1));
        probes.put("slime_6_1_centre", centre(6, 1));
        probes.put("flower_6_0_centre", centre(6, 0));
    }

    private static double[] centre(int col, int row) { return new double[]{col + 0.5, 4 - 1 - row + 0.5}; }
    private static double[] ground(int col, int row) { double[] c = centre(col, row); return new double[]{c[0], c[1] - BoardRenderer.GROUND_OFFSET}; }
    private static double[] badge(int col, int row, int index, int count) {
        double[] g = ground(col, row);
        float bs = BoardRenderer.SPRITE_SIZE * SynergyVisual.BADGE_TO_SPRITE;
        float[] c = BoardRenderer.badgeCentre((float) g[0], (float) g[1], index, count, bs);
        return new double[]{c[0], c[1]};
    }

    @Override public void resize(int w, int h) { game.resize(w, h); }
    @Override public void pause() { game.pause(); }
    @Override public void resume() { game.resume(); }
    @Override public void dispose() { game.dispose(); }

    @Override public void render() {
        game.render();
        switch (step++) {
            // ------------------------------------------------------------------ home -> test garden
            case 0 -> {
                shot("00-home"); // Board metrics exist only after the garden opens.
                click("labs"); game.render();
                click("Тест синергий");
            }
            case 1 -> {
                verify(screenClass().equals("PreparationScreen"), "Expected the synergy garden screen, got " + screenClass());
                verify(renderer().legacy() == legacy, "Renderer legacy flag " + renderer().legacy() + " != expected " + legacy);
                text("asset-status", "PNG 57 / 131"); text("asset-status", "fallback");
                require("reset"); require("slow"); mana(540);
                verify(board().snapshot().units().isEmpty(), "Fresh garden must be empty");
                shot("01-garden-empty"); record("garden-empty");
            }

            // ------------------------------------------------------------------ three fire slime levels, no synergy
            case 2 -> {
                placeNow("fire_slime", 0, 0); placeNow("fire_slime", 0, 0); placeNow("fire_slime", 4, 0); placeNow("fire_slime", 4, 0); cell(4, 0); cell(0, 0); // lv 3
                placeNow("fire_slime", 3, 0); placeNow("fire_slime", 3, 0);                                     // lv 2
                placeNow("fire_slime", 0, 3);                                                                   // lv 1, no flower
                verify(board().at(new Cell(0, 0)).battleLevel() == 3, "Expected lv3 fire slime at (0,0)");
                verify(board().at(new Cell(3, 0)).battleLevel() == 2, "Expected lv2 fire slime at (3,0)");
                verify(board().at(new Cell(0, 3)).battleLevel() == 1, "Expected lv1 fire slime at (0,3)");
                mana(260);
                verifyLinks(0, 0); verifyLinks(3, 0); verifyLinks(0, 3);
                verify(renderer().activeActivationFlashes() == 0, "No activation flash may play without a link");
                shot("02-slimes-lv1-lv2-lv3-no-synergy"); record("slimes-no-synergy");
            }

            // ------------------------------------------------------------------ active IGNITE: one ring, one badge, one 360 ms flash
            case 3 -> {
                placeNow("fire_slime", 2, 2);                       // lv1 fire slime, still without a link
                verifyLinks(2, 2);
                verify(renderer().activeActivationFlashes() == 0, "Plain slime must not flash");
                click("nature_flower"); game.render(); cell(3, 3);  // first real link: ignite
                mana(195);
                verifyLinks(2, 2, "fire_nature");
                long id = unitId(2, 2);
                verify("IGNITE".equals(renderer().activationFlashKind(id)), "Expected IGNITE activation flash, got " + renderer().activationFlashKind(id));
                verify(renderer().activationFlashFrame(id) == 0, "Activation flash must start at frame 0, got " + renderer().activationFlashFrame(id));
                verify(renderer().activeActivationFlashes() == 1, "Exactly one slime is activating");
                shot("03-ignite-active"); record("ignite-active");
                beginFlashWatch(id, "IGNITE", "03-ignite-active");
            }
            case 4 -> {
                if (!watchFlashDone()) { step--; return; }
                finishFlashWatch();
                verifyLinks(2, 2, "fire_nature");
                verify(renderer().activationFlashFrame(unitId(2, 2)) == -1, "Flash must not loop after 360 ms");
                // Passive states stay untouched: lv3/lv2/lv1 have no flowers, no rings, no badges.
                verifyLinks(0, 0); verifyLinks(3, 0); verifyLinks(0, 3);
                shot("04-ignite-after-flash"); record("ignite-after-flash");
            }

            // ------------------------------------------------------------------ combined IGNITE + CRITICAL: two rings, two badges, combined flash
            case 5 -> {
                placeNow("fire_slime", 6, 1);
                placeNow("nature_flower", 7, 1);                    // intermediate ACTIVE_IGNITE (real state change)
                long id = unitId(6, 1);
                verifyLinks(6, 1, "fire_nature");
                verify("IGNITE".equals(renderer().activationFlashKind(id)), "Adding nature first must start the IGNITE flash");
                click("light_flower"); game.render(); cell(5, 1);   // second accepted link: ignite + critical
                verifyLinks(6, 1, "fire_nature,fire_light");
                verify("COMBINED_IGNITE_CRITICAL".equals(renderer().activationFlashKind(id)),
                        "Expected COMBINED_IGNITE_CRITICAL flash, got " + renderer().activationFlashKind(id));
                verify(renderer().activationFlashFrame(id) == 0, "Combined flash must restart at frame 0 on the state change, got " + renderer().activationFlashFrame(id));
                verify(renderer().activeActivationFlashes() == 1, "Only the combined slime may be flashing now");
                verify(renderer().activationFlashFrame(unitId(2, 2)) == -1, "The settled ignite slime must not re-flash on another slime's state change");
                shot("05-combined-active"); record("combined-active");
                beginFlashWatch(id, "COMBINED_IGNITE_CRITICAL", "05-combined-active");
            }
            case 6 -> {
                if (!watchFlashDone()) { step--; return; }
                finishFlashWatch();
                verifyLinks(6, 1, "fire_nature,fire_light");
                verify(renderer().activationFlashFrame(unitId(6, 1)) == -1, "Combined flash must stop after 360 ms");
                shot("06-combined-after-flash"); record("combined-after-flash");
            }

            // ------------------------------------------------------------------ deactivation: removing the flower drops ring, badge and any flash at once
            case 7 -> {
                cell(3, 3);                                          // inspect the nature flower
                require("remove");
                click("remove"); game.render();                      // remove it -> link lost
                verify(board().at(new Cell(3, 3)) == null, "Flower at (3,3) was not removed");
                verifyLinks(2, 2);
                verify(renderer().activationFlashFrame(unitId(2, 2)) == -1, "Deactivation must not leave a running flash");
                verify(renderer().activeActivationFlashes() == 0, "Deactivation must clear the flash in the same frame");
                verifyLinks(6, 1, "fire_nature,fire_light");         // the combined pair is untouched
                shot("07-ignite-deactivated"); record("deactivated");
            }

            // ------------------------------------------------------------------ a second, independent active slime
            case 8 -> {
                placeNow("fire_slime", 6, 3);
                placeNow("nature_flower", 7, 3);
                long id = unitId(6, 3);
                verifyLinks(6, 3, "fire_nature");
                verifyLinks(2, 2);
                verify("IGNITE".equals(renderer().activationFlashKind(id)), "Second active slime must flash IGNITE");
                verify(renderer().activationFlashFrame(id) == 0, "Second active slime flash must start at frame 0");
                verify(renderer().activeActivationFlashes() == 1, "Only the newly linked slime may flash");
                verify(renderer().activationFlashFrame(unitId(6, 1)) == -1, "Old combined slime must stay settled");
                shot("08-second-active"); record("second-active");
                beginFlashWatch(id, "IGNITE", "08-second-active");
            }
            case 9 -> {
                if (!watchFlashDone()) { step--; return; }
                finishFlashWatch();
                verifyLinks(6, 3, "fire_nature"); verifyLinks(6, 1, "fire_nature,fire_light");
                verify(renderer().activationFlashFrame(unitId(6, 3)) == -1, "Second active flash must stop after 360 ms");
                shot("09-second-active-after-flash"); record("second-active-after-flash");
                Gdx.graphics.setWindowedMode(1000, 650);
            }

            // ------------------------------------------------------------------ compact and small layouts (real resize)
            case 10 -> {
                require("slimes-tab"); require("flowers-tab"); mana(52);
                verify(board().snapshot().units().size() == 9, "Compact resize must keep all 9 units");
                // State must survive compact layout: the fireworks/tabs do not touch links or flashes.
                verifyLinks(2, 2); verifyLinks(6, 1, "fire_nature,fire_light"); verifyLinks(6, 3, "fire_nature");
                verify(renderer().activeActivationFlashes() == 0, "Old flashes must not replay after resize");
                shot("10-compact-1000x650"); record("compact-1000x650");
                Gdx.graphics.setWindowedMode(800, 520);
            }
            case 11 -> {
                require("slimes-tab"); require("flowers-tab");
                verify(board().snapshot().units().size() == 9, "Small resize must keep all 9 units");
                shot("11-small-800x520"); record("small-800x520");
                Gdx.graphics.setWindowedMode(1024, 576);
            }
            case 12 -> {
                verify(board().snapshot().units().size() == 9, "Resize must keep all 9 units");
                shot("12-medium-1024x576"); record("medium-1024x576");
                Gdx.graphics.setWindowedMode(1280, 720);
            }
            case 13 -> {
                require("asset-status"); mana(52);
                verify(stage().getRoot().findActor("slimes-tab") == null, "1280x720 must be the wide layout again");
                record("pre-wave-1280x720");
                waveSeen.clear(); waveLog.clear(); firstHp.clear(); waveTicks = 0; waveVerdict = "";
                click("slow"); game.render(); click("start");
            }

            // ------------------------------------------------------------------ wave: attack -> flight -> impact (HP + number)
            case 14 -> {
                require("remaining"); if (!watchWave()) { step--; return; }
                completeWave();
            }
            case 15 -> {
                click("reset"); game.render();
                verify(board().snapshot().units().isEmpty(), "Reset must clear the board");
                verify(board().mana() == 540, "Reset must restore 540 mana, got " + board().mana());
                buildDenseField();
                verify(board().snapshot().units().size() == 12, "Dense field must hold 12 units, got " + board().snapshot().units().size());
                mana(5);
                denseQuietFromNs = 0;
            }
            case 16 -> {
                // Let every activation flash of the freshly built field finish; the settled frame is the evidence.
                if (renderer().legacy()) {
                    if (denseQuietFromNs == 0) denseQuietFromNs = System.nanoTime() + 500_000_000L;
                    if (System.nanoTime() < denseQuietFromNs) { step--; return; }
                    denseQuietFromNs = 0;
                } else if (renderer().activeActivationFlashes() > 0) {
                    denseQuietFromNs = 0; step--; return;
                } else {
                    if (denseQuietFromNs == 0) denseQuietFromNs = System.nanoTime() + 250_000_000L;
                    if (System.nanoTime() < denseQuietFromNs) { step--; return; }
                }
                verifyLinks(1, 0, "fire_nature,fire_light");
                verifyLinks(5, 0, "fire_nature,fire_electric");
                verifyLinks(1, 3, "fire_nature,fire_light");
                verifyLinks(5, 3, "fire_nature");
                verifyLinks(0, 2, "water_nature");
                verify(renderer().activeActivationFlashes() == 0, "Dense field flashes must be finished before the settled screenshot");
                shot("15-dense-field-1280x720"); record("dense-field-1280x720");
                Gdx.graphics.setWindowedMode(1024, 576);
            }
            case 17 -> {
                verify(board().snapshot().units().size() == 12, "Dense field must survive resize");
                shot("16-dense-field-1024x576"); record("dense-field-1024x576");
                Gdx.graphics.setWindowedMode(800, 520);
            }
            case 18 -> {
                verify(board().snapshot().units().size() == 12, "Dense field must survive the small resize");
                shot("17-dense-field-800x520"); record("dense-field-800x520");
                writeMetrics();
                Gdx.app.log("LK-ART-01.2", PASS + " (" + (legacy ? "legacy procedural" : "manner B art") + "): " + checks.size()
                        + " checks, " + states.size() + " captured states, flash watches " + flashWatches.keySet()
                        + ", wave: " + waveVerdict + ", evidence " + evidenceDir);
                Gdx.app.exit();
            }
            default -> throw new IllegalStateException("Unexpected art smoke step " + (step - 1));
        }
    }

    // =========================================================================================
    // Scenario building blocks
    // =========================================================================================
    private void buildDenseField() {
        // 12 units, 535 of 540 mana: three combined pairs, one mixed IGNITE+CHAIN fallback, one active
        // IGNITE and a water slime with an approved CRITICAL ring; non-fire units keep procedural art.
        placeNow("fire_slime", 1, 0); placeNow("fire_slime", 1, 0); placeNow("fire_slime", 4, 0); placeNow("fire_slime", 4, 0); cell(4, 0); cell(1, 0); // lv3
        placeNow("nature_flower", 2, 0); placeNow("light_flower", 0, 0);                           // combined on (1,0)
        placeNow("fire_slime", 5, 0); placeNow("fire_slime", 5, 0);                                // lv2
        placeNow("nature_flower", 6, 0); placeNow("electric_flower", 4, 1);                        // ignite + chain fallback on (5,0)
        placeNow("fire_slime", 1, 3); placeNow("nature_flower", 0, 3); placeNow("light_flower", 2, 3); // combined on (1,3)
        placeNow("fire_slime", 5, 3); placeNow("nature_flower", 4, 3);                             // active ignite on (5,3)
        placeNow("water_slime", 0, 2);                                                              // water + nature -> critical (approved ring)
        verify(board().at(new Cell(1, 0)).battleLevel() == 3, "Dense field: lv3 fire slime expected at (1,0)");
        verify(board().at(new Cell(5, 0)).battleLevel() == 2, "Dense field: lv2 fire slime expected at (5,0)");
    }

    // ---- Activation flash watcher ------------------------------------------------------------
    private void beginFlashWatch(long id, String kind, String prefix) {
        watchId = id; watchKind = kind; watchPrefix = prefix; flashFrames.clear(); flashQuietFromNs = 0;
        if (renderer().legacy()) return;
        verify(kind.equals(renderer().activationFlashKind(id)), "Flash kind mismatch at start: " + renderer().activationFlashKind(id));
        verify(renderer().activationFlashFrame(id) == 0, "Flash frame 0 must already be drawn when the state change is committed");
        flashFrames.add(0);
    }

    private boolean watchFlashDone() {
        BoardRenderer r = renderer();
        if (r.legacy()) {
            // The legacy diagnostic renderer has no activation flash; wait a fixed time so the frame is settled.
            if (flashQuietFromNs == 0) flashQuietFromNs = System.nanoTime() + 450_000_000L;
            return System.nanoTime() >= flashQuietFromNs;
        }
        int frame = r.activationFlashFrame(watchId);
        if (frame >= 0) {
            verify(watchKind.equals(r.activationFlashKind(watchId)), "Flash kind changed mid one-shot: " + r.activationFlashKind(watchId));
            if (flashFrames.add(frame) && frame >= 1) {
                shot(watchPrefix + "-flash-0" + frame); record(watchPrefix + "-flash-0" + frame);
            }
            flashQuietFromNs = 0;
            return false;
        }
        verify(!flashFrames.isEmpty(), "Activation flash never played for unit " + watchId);
        if (flashQuietFromNs == 0) {
            flashQuietFromNs = System.nanoTime();
            verify(r.activeActivationFlashes() == 0, "Another activation flash is still playing (" + r.activeActivationFlashes() + ")");
        }
        return System.nanoTime() - flashQuietFromNs >= 250_000_000L;
    }

    private void finishFlashWatch() {
        List<Integer> frames = new ArrayList<>(flashFrames);
        boolean played = legacy || (frames.size() >= 4 && frames.get(0) == 0 && frames.get(frames.size() - 1) <= 5);
        verify(played, "Activation flash must be a 6-frame one-shot starting at frame 0, observed " + frames);
        String entry = "{\"kind\":\"" + (legacy ? "NONE_LEGACY" : watchKind) + "\",\"frames\":" + frames
                + ",\"distinct\":" + frames.size() + ",\"oneShotCompleted\":" + (!legacy) + "}";
        flashWatches.put(watchPrefix, entry);
        check((legacy ? "legacy " : "") + watchPrefix + ": activation flash frames " + frames + " then stopped");
    }

    // ---- Wave watcher -------------------------------------------------------------------------
    private boolean watchWave() {
        BattleSimulation sim = battle();
        BattleSimulation.Snapshot s = sim.snapshot();
        if (++waveTicks > 1200) throw new IllegalStateException("Wave watcher timed out, seen=" + waveSeen);
        if (s.impacts() == 0) {
            verify(s.hits().isEmpty(), "A hit was logged before any impact");
            for (var e : s.enemies()) {
                Double hp = firstHp.putIfAbsent(e.id(), e.hp());
                verify(hp == null || Math.abs(hp - e.hp()) < 1e-9, "Enemy HP changed before the impact tick");
            }
        }
        // 1) Attack one-shot starts exactly when a fire slime's new projectile appears.
        if (!waveSeen.contains("flight")) {
            for (var p : s.projectiles()) {
                if (p.type() != DefenderType.FIRE_SLIME || p.sourceId() <= 0) continue;
                int attackFrame = renderer().attackFrameOf(p.sourceId());
                if (!renderer().legacy() && attackFrame < 0) continue; // lv2/lv3 have no attack frames (by design)
                verify(s.impacts() == 0 && s.hits().isEmpty(), "Projectile in flight must precede every impact");
                shot("13-wave-attack-projectile"); record("wave-flight");
                waveLog.add("flight: tick=" + s.tick() + " shooterId=" + p.sourceId() + " attackFrame=" + attackFrame
                        + " projectileId=" + p.id() + " projectileAgeTicks=" + (BattleSimulation.PROJECTILE_LIFETIME_TICKS - p.ticksLeft())
                        + " impacts=" + s.impacts() + " hits=" + s.hits().size() + " projectiles=" + s.projectiles().size()
                        + " enemiesFullHp=" + firstHp);
                waveSeen.add("flight");
                break;
            }
        }
        // 2) Mid-flight frame while nothing has been hit yet.
        if (waveSeen.contains("flight") && !waveSeen.contains("mid") && s.impacts() == 0 && s.hits().isEmpty()) {
            for (var p : s.projectiles()) {
                int age = BattleSimulation.PROJECTILE_LIFETIME_TICKS - p.ticksLeft();
                if (p.type() == DefenderType.FIRE_SLIME && age >= 4) {
                    shot("13b-wave-projectile-mid"); record("wave-projectile-mid");
                    waveLog.add("mid: tick=" + s.tick() + " projectileId=" + p.id() + " ageTicks=" + age
                            + " frame=" + SynergyVisual.projectileFrame(age, 4) + " impacts=" + s.impacts() + " hits=" + s.hits().size());
                    waveSeen.add("mid");
                    break;
                }
            }
        }
        // 3) Impact tick: the first hit record, HP drop and damage number share this snapshot.
        if (!waveSeen.contains("impact") && s.impacts() > 0) {
            verify(!s.hits().isEmpty(), "Impact without a hit record");
            shot("14-wave-impact-hp-damage"); record("wave-impact");
            var grid = board().grid();
            StringBuilder desc = new StringBuilder("impact: tick=" + s.tick() + " impacts=" + s.impacts() + " hits=[");
            for (var h : s.hits()) {
                desc.append("{id=").append(h.id()).append(" src=").append(h.source()).append(" dmg=").append(round(h.damage(), 2))
                        .append(" crit=").append(h.crit()).append(" ticks=").append(h.ticks())
                        .append(" at=").append(round(h.col(), 2)).append(',').append(round(h.row(), 2)).append("}");
            }
            desc.append("] enemies=[");
            for (var e : s.enemies()) {
                desc.append("{id=").append(e.id()).append(" hp=").append(round(e.hp(), 2)).append('/').append(round(e.maxHp(), 2)).append("}");
            }
            desc.append("] kills=").append(s.kills()).append(" damageDealt=").append(round(s.damageDealt(), 2));
            waveLog.add(desc.toString());
            // The hit that this frame reports must match a real HP drop of its target (or its kill).
            var primary = s.hits().get(0);
            Double before = firstHp.get(firstEnemyIdAt(primary, grid));
            if (before != null) {
                double remaining = Double.NaN;
                for (var e : s.enemies()) {
                    var p = grid.positionAt(e.routeIndex(),e.distance());
                    if (Math.abs(p.col() - primary.col()) < 0.06 && Math.abs(p.row() - primary.row()) < 0.06) { remaining = e.hp(); break; }
                }
                if (!Double.isNaN(remaining)) {
                    verify(before - remaining >= primary.damage() - 1e-6,
                            "HP drop " + (before - remaining) + " is smaller than the logged hit damage " + primary.damage());
                    waveVerdict += "hpDroppedBy=" + round(before - remaining, 2) + " (" + round(primary.damage(), 2) + " primary) ";
                } else {
                    verify(s.kills() > 0, "Hit target vanished without a kill");
                    waveVerdict += "targetKilled ";
                }
            }
            waveVerdict += "hits=" + s.hits().size() + " impacts=" + s.impacts() + " firstHitDamage=" + round(primary.damage(), 2)
                    + " crit=" + primary.crit();
            waveSeen.add("impact");
        }
        return waveSeen.contains("flight") && waveSeen.contains("impact");
    }

    private long firstEnemyIdAt(BattleSimulation.Hit hit, com.niqzaz.lazykingdoms.world.Grid grid) {
        // Hit coordinates are the target position at impact; match the enemy that currently sits there.
        for (var e : battle().snapshot().enemies()) {
            var p = grid.positionAt(e.routeIndex(),e.distance());
            if (Math.abs(p.col() - hit.col()) < 0.06 && Math.abs(p.row() - hit.row()) < 0.06) return e.id();
        }
        // Killed target: fall back to the first enemy we tracked.
        return firstHp.isEmpty() ? -1 : firstHp.keySet().iterator().next();
    }

    private void completeWave() {
        verify(waveSeen.contains("flight"), "Attack/projectile frame was not captured");
        verify(waveSeen.contains("impact"), "Impact frame was not captured");
        var s = battle().snapshot();
        verify(s.impacts() > 0 && !s.hits().isEmpty(), "Wave must end the capture with a real impact and hit record");
        check((legacy ? "legacy " : "") + "wave: attack + projectile before any impact, then impact tick frame ("
                + waveLog.size() + " log rows)");
    }

    // =========================================================================================
    // Helpers (same input path as FoundationSmoke: real viewport projection + scene2d actors)
    // =========================================================================================
    private Object screenField(String name) {
        try { var f = game.getScreen().getClass().getDeclaredField(name); f.setAccessible(true); return f.get(game.getScreen()); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private String screenClass() { return game.getScreen() == null ? "null" : game.getScreen().getClass().getSimpleName(); }
    private BattleSimulation battle() { return (BattleSimulation) screenField("battle"); }
    private PreparationBoard board() { return (PreparationBoard) screenField("board"); }
    private BoardRenderer renderer() { return (BoardRenderer) screenField("renderer"); }

    private Synergies.ActiveAuras auraFor(int col, int row) {
        var unit = board().at(new Cell(col, row));
        if (unit == null) throw new IllegalStateException("No unit at " + col + "," + row);
        var cache = (Synergies.RevisionCache) screenField("auraCache");
        var auras = cache.resolve(board()).get(unit.id());
        return auras == null ? new Synergies.ActiveAuras(List.of(), List.of()) : auras;
    }
    private String linksAt(int col, int row) {
        return auraFor(col, row).links().stream().map(l -> l.rule().id()).collect(java.util.stream.Collectors.joining(","));
    }
    private void verifyLinks(int col, int row, String... expected) {
        String actual = linksAt(col, row);
        String want = String.join(",", expected);
        verify(actual.equals(want), "Links at (" + col + "," + row + ") expected [" + want + "] but was [" + actual + "]");
    }
    private long unitId(int col, int row) {
        var u = board().at(new Cell(col, row));
        if (u == null) throw new IllegalStateException("No unit at " + col + "," + row);
        return u.id();
    }
    private static void verify(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private void check(String text) { checks.add(text); }

    private void placeNow(String card, int col, int row) {
        click(card); game.render(); cell(col, row);
    }

    private Stage stage() { return (Stage) ((InputMultiplexer) Gdx.input.getInputProcessor()).getProcessors().get(1); }
    private Actor require(String name) {
        Actor actor = stage().getRoot().findActor(name);
        if (actor == null || !actor.isVisible()) throw new IllegalStateException("Missing actor: " + name + " at step " + step);
        return actor;
    }
    private void text(String name, String part) {
        String actual = ((Label) require(name)).getText().toString();
        if (!actual.contains(part)) throw new IllegalStateException("Expected " + part + " in " + actual + " at step " + step);
    }
    private void mana(int value) { text("mana", "Мана: " + value + " "); }
    private Vector2 actorPoint(String name) {
        Actor actor = require(name);
        return stage().stageToScreenCoordinates(actor.localToStageCoordinates(new Vector2(actor.getWidth() / 2, actor.getHeight() / 2)));
    }
    private void click(String name) {
        if ((name.endsWith("_slime") || name.endsWith("_flower")) && stage().getRoot().findActor(name) == null) {
            Vector2 tab = actorPoint(name.endsWith("_flower") ? "flowers-tab" : "slimes-tab");
            touch(tab, tab); game.render();
        }
        Vector2 p = actorPoint(name);
        touch(p, p);
    }
    private Vector2 point(int col, int row) {
        // Project through the real independent viewport so layout constants are never duplicated here.
        var viewport = (Viewport) screenField("world");
        Vector2 p = viewport.project(new Vector2(col + .5f, viewport.getWorldHeight() - row - .5f));
        return new Vector2(p.x, Gdx.graphics.getHeight() - p.y);
    }
    private void cell(int col, int row) {
        Vector2 p = point(col, row);
        touch(p, p); game.render();
        if (stage().getRoot().findActor("confirm") != null) throw new IllegalStateException("Unexpected confirm button after instant tap at step " + (step - 1));
    }
    private void touch(Vector2 from, Vector2 to) {
        var input = Gdx.input.getInputProcessor();
        if (!input.touchDown(Math.round(from.x), Math.round(from.y), 0, Input.Buttons.LEFT))
            throw new IllegalStateException("Touch not handled at step " + step + " " + from);
        if (!from.equals(to)) input.touchDragged(Math.round(to.x), Math.round(to.y), 0);
        input.touchUp(Math.round(to.x), Math.round(to.y), 0, Input.Buttons.LEFT);
    }

    // =========================================================================================
    // Evidence: real back-buffer screenshots + metrics
    // =========================================================================================
    private void shot(String name) {
        FileHandle handle = new FileHandle(evidenceDir.resolve(name + ".png").toFile());
        Pixmap pixels = ScreenUtils.getFrameBufferPixmap(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        try { PixmapIO.writePNG(handle, pixels, -1, true); }
        finally { pixels.dispose(); }
    }

    private void record(String name) {
        BoardRenderer r = renderer();
        Viewport w = (Viewport) screenField("world");
        var b = battle().snapshot();
        var sb = new StringBuilder("{");
        sb.append("\"legacy\":").append(r.legacy());
        sb.append(",\"window\":[").append(Gdx.graphics.getWidth()).append(',').append(Gdx.graphics.getHeight()).append(']');
        sb.append(",\"backBuffer\":[").append(Gdx.graphics.getBackBufferWidth()).append(',').append(Gdx.graphics.getBackBufferHeight()).append(']');
        sb.append(",\"worldRect\":[").append(w.getScreenX()).append(',').append(w.getScreenY()).append(',')
                .append(w.getScreenWidth()).append(',').append(w.getScreenHeight()).append(']');
        sb.append(",\"worldSize\":[").append(round(w.getWorldWidth(), 2)).append(',').append(round(w.getWorldHeight(), 2)).append(']');
        sb.append(",\"spriteDraws\":").append(r.lastSpriteDraws());
        sb.append(",\"batchPasses\":").append(r.lastBatchPasses());
        sb.append(",\"shapePasses\":").append(r.lastShapePasses());
        sb.append(",\"artTextures\":").append(r.artTextures());
        sb.append(",\"artSprites\":").append(r.artSprites());
        sb.append(",\"artAnimations\":").append(r.artAnimations());
        sb.append(",\"renderMicros\":").append(r.lastRenderMicros());
        sb.append(",\"avgRenderMicros\":").append(round(r.averageRenderMicros(), 2));
        sb.append(",\"maxRenderMicros\":").append(r.maxRenderMicros());
        sb.append(",\"units\":").append(board().snapshot().units().size());
        sb.append(",\"projectiles\":").append(b.projectiles().size());
        sb.append(",\"hits\":").append(b.hits().size());
        sb.append(",\"enemies\":").append(b.enemies().size());
        sb.append(",\"activeFlashes\":").append(r.activeActivationFlashes());
        sb.append(",\"heapUsedBytes\":").append(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
        sb.append('}');
        states.put(name, sb.toString());
    }

    private void writeMetrics() {
        StringBuilder sb = new StringBuilder("{\n");
        sb.append("  \"stage\":\"LK-ART-01.2\",\n");
        sb.append("  \"mode\":\"").append(legacy ? "legacy" : "art").append("\",\n");
        sb.append("  \"legacyRender\":").append(legacy).append(",\n");
        sb.append("  \"agentNote\":\"Screenshots and metrics are captured by the game process itself; the implementing agent cannot view images, visual acceptance belongs to the owner.\",\n");
        sb.append("  \"java\":\"").append(esc(System.getProperty("java.version", "?"))).append("\",\n");
        sb.append("  \"os\":\"").append(esc(System.getProperty("os.name", "?") + " " + System.getProperty("os.version", "?"))).append("\",\n");
        sb.append("  \"glRenderer\":\"").append(esc(Gdx.gl.glGetString(com.badlogic.gdx.graphics.GL20.GL_RENDERER))).append("\",\n");
        sb.append("  \"glVersion\":\"").append(esc(Gdx.gl.glGetString(com.badlogic.gdx.graphics.GL20.GL_VERSION))).append("\",\n");
        sb.append("  \"evidenceDir\":\"").append(esc(evidenceDir.toString())).append("\",\n");
        sb.append("  \"flashWatches\":{\n");
        int i = 0;
        for (var e : flashWatches.entrySet()) sb.append("    \"").append(esc(e.getKey())).append("\":").append(e.getValue()).append(++i < flashWatches.size() ? ",\n" : "\n");
        sb.append("  },\n");
        sb.append("  \"wave\":{\"log\":[");
        for (int k = 0; k < waveLog.size(); k++) sb.append(k == 0 ? "\n    \"" : ",\n    \"").append(esc(waveLog.get(k) == null ? "" : waveLog.get(k))).append('"');
        sb.append("\n  ],\"verdict\":\"").append(esc(waveVerdict)).append("\",\"ticksWatched\":").append(waveTicks).append("},\n");
        sb.append("  \"checks\":[");
        for (int k = 0; k < checks.size(); k++) sb.append(k == 0 ? "\n    \"" : ",\n    \"").append(esc(checks.get(k))).append('"');
        sb.append("\n  ],\n");
        sb.append("  \"probesWorld\":{");
        int p = 0;
        for (var e : probes.entrySet()) {
            sb.append(++p == 1 ? "\n    " : ",\n    ").append('"').append(esc(e.getKey())).append("\":[").append(round(e.getValue()[0], 4)).append(',').append(round(e.getValue()[1], 4)).append(']');
        }
        sb.append("\n  },\n");
        sb.append("  \"states\":{\n");
        int s = 0;
        for (var e : states.entrySet()) sb.append("    \"").append(esc(e.getKey())).append("\":").append(e.getValue()).append(++s < states.size() ? ",\n" : "\n");
        sb.append("  },\n");
        Runtime rt = Runtime.getRuntime();
        sb.append("  \"final\":{\"heapUsedBytes\":").append(rt.totalMemory() - rt.freeMemory())
                .append(",\"heapTotalBytes\":").append(rt.totalMemory()).append(",\"heapMaxBytes\":").append(rt.maxMemory()).append("}\n");
        sb.append("}\n");
        try { Files.writeString(evidenceDir.resolve("metrics.json"), sb.toString(), StandardCharsets.UTF_8); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "").replace("\t", " ");
    }
    private static String round(double v, int digits) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "null";
        return String.format(Locale.ROOT, "%." + digits + "f", v);
    }
    @SuppressWarnings("unused")
    private static long unusedWaitAnchor() { return 0L; }
    @SuppressWarnings("unused")
    private long waitStartField() { return waitStart; }
}
