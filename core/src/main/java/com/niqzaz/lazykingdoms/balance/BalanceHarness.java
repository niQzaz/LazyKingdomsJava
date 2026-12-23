package com.niqzaz.lazykingdoms.balance;

import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Outcome.OK;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/**
 * Pure-Java balance harness comparing four combat baselines on real authored content:
 * A = old instant damage with the single-aura legacy catalog,
 * B = homing projectiles with the single-aura legacy catalog (no new synergies),
 * C = homing projectiles with two auras on the legacy six recipes,
 * D = homing projectiles with two auras and the full 24-rule LK-07A.3a catalog (grafts + resonances).
 *
 * <p>No Gdx runtime is started; catalogs are read through the same content loaders used by the game.
 * Every scenario is played by the same deterministic placement bot, so the only variable is the
 * combat baseline. Output: balance-results.csv, balance-results.json and summary.md.</p>
 */
public final class BalanceHarness {
    private static final List<DefenderType> ALL_SLIMES = List.of(FIRE_SLIME, WATER_SLIME, NATURE_SLIME, ELECTRIC_SLIME, LIGHT_SLIME, DARK_SLIME);
    private static final List<DefenderType> ALL_FLOWERS = List.of(NATURE_FLOWER, ELECTRIC_FLOWER, LIGHT_FLOWER, WATER_FLOWER, FIRE_FLOWER, DARK_FLOWER);

    private BalanceHarness() {}

    // ------------------------------------------------------------------ baselines

    enum Baseline {
        A("A", "instant damage + legacy six, single aura", true, 6, 1),
        B("B", "homing projectiles + legacy six, single aura (no new synergies)", false, 6, 1),
        C("C", "homing projectiles + two auras + 18 graft recipes (legacy six + 12 grafts, no resonances)", false, 18, 2),
        D("D", "homing projectiles + two auras + 18 grafts + 6 pure resonances = full 24-rule catalog", false, 24, 2);
        final String id, description;
        final boolean instant;
        final int rules, maxActive;
        Baseline(String id, String description, boolean instant, int rules, int maxActive) {
            this.id = id; this.description = description; this.instant = instant; this.rules = rules; this.maxActive = maxActive;
        }
    }

    static final class Catalogs {
        final Synergies singleLegacy, dualGrafts, full;
        Catalogs(Path root) throws IOException {
            Synergies v1 = SynergyCatalog.parse(Files.readString(root.resolve("assets/content/synergies.json")));
            Synergies v2 = SynergyCatalog.parse(Files.readString(root.resolve("assets/content/synergies-v2.json")));
            if (v1.rules().size() != 6) throw new IllegalStateException("Expected 6 legacy v1 rules, got " + v1.rules().size());
            if (v2.rules().size() != 24) throw new IllegalStateException("Expected 24 v2 rules, got " + v2.rules().size());
            singleLegacy = new Synergies(v1.rules(), 1, Map.of(), "legacy-single-lk07a3a");
            // Two full aura slots over the 18 graft recipes. Pure resonances are the only rules removed,
            // so C -> D isolates the resonance layer (+25% base damage, +10% radius on six pure pairs).
            // Two slots over only the legacy six would equal B: each legacy slime has exactly one legacy flower.
            var grafts = v2.rules().stream().filter(r -> r.effect() != Synergies.Effect.PURE_RESONANCE).toList();
            if (grafts.size() != 18) throw new IllegalStateException("Expected 18 graft rules, got " + grafts.size());
            dualGrafts = new Synergies(grafts, 2, Map.of(), "grafts-dual-lk07a3a");
            full = v2;
        }
        Synergies forBaseline(Baseline b) {
            return switch (b) { case A, B -> singleLegacy; case C -> dualGrafts; case D -> full; };
        }
    }

    // ------------------------------------------------------------------ scenarios

    static final class Scenario {
        final String id, mode, levelId, kind;
        final Grid grid;
        final int startingMana, heartHP;
        final Set<DefenderType> unlocked;
        final List<WaveCatalog.Wave> waves;        // campaign / trial
        final WaveSource waveSource;               // endless (null otherwise)
        final int maxWaves, tickCap;
        final long seed;
        final boolean exitOnly;
        Scenario(String id, String mode, String levelId, Grid grid, int startingMana, int heartHP,
                 Set<DefenderType> unlocked, List<WaveCatalog.Wave> waves, WaveSource waveSource, int maxWaves, int tickCap, long seed) {
            this(id, mode, levelId, grid, startingMana, heartHP, unlocked, waves, waveSource, maxWaves, tickCap, seed, false);
        }
        Scenario(String id, String mode, String levelId, Grid grid, int startingMana, int heartHP,
                 Set<DefenderType> unlocked, List<WaveCatalog.Wave> waves, WaveSource waveSource, int maxWaves, int tickCap, long seed, boolean exitOnly) {
            this.id = id; this.mode = mode; this.levelId = levelId; this.kind = waveSource == null ? "fixed" : "endless";
            this.grid = grid; this.startingMana = startingMana; this.heartHP = heartHP; this.unlocked = Set.copyOf(unlocked);
            this.waves = waves == null ? List.of() : List.copyOf(waves); this.waveSource = waveSource;
            this.maxWaves = maxWaves; this.tickCap = tickCap; this.seed = seed; this.exitOnly = exitOnly;
        }
        int rewardAt(int clearedIndex) {
            if (waveSource != null) return clearedIndex >= EndlessWaves.MAX_WAVES - 1 ? 0 : 35;
            return waves.get(clearedIndex).manaReward();
        }
        List<DefenderType> slimeOrder() {
            var order = new ArrayList<DefenderType>();
            for (var s : ALL_SLIMES) if (unlocked.contains(s)) order.add(s);
            return order;
        }
    }

    static List<Scenario> scenarios(Path root) throws IOException {
        var list = new ArrayList<Scenario>();
        // Campaign: cumulative unlocks exactly as a first-time player progresses.
        Set<DefenderType> unlocked = new HashSet<>(List.of(FIRE_SLIME, NATURE_FLOWER));
        for (var level : CampaignLevel.values()) {
            var layout = LevelLayout.parse(Files.readString(root.resolve("assets/levels/" + level.id + ".json")));
            var waves = WaveCatalog.parse(Files.readString(root.resolve("assets/levels/waves.json")), layout.waveIds());
            list.add(new Scenario("campaign:" + level.id, "campaign", level.id, layout.grid(), layout.startingMana(), layout.heartHP(),
                    unlocked, waves, null, waves.size(), 40_000, 424242L));
            // Same level, mana, waves and unlocks, but the bot may only build around the final approach to the Heart.
            list.add(new Scenario("exit:" + level.id, "campaign_exit", level.id, layout.grid(), layout.startingMana(), layout.heartHP(),
                    unlocked, waves, null, waves.size(), 40_000, 424242L, true));
            unlocked.addAll(level.unlocks);
        }
        // Endless on representative maps with the full roster; stop after 20 cleared waves or defeat.
        Set<DefenderType> all = Set.of(DefenderType.values());
        for (String map : List.of("quiet_path", "two_turns", "hill_roots", "twilight_garden")) {
            var layout = LevelLayout.parse(Files.readString(root.resolve("assets/levels/" + map + ".json")));
            list.add(new Scenario("endless:" + map, "endless", map, layout.grid(), layout.startingMana(), layout.heartHP(),
                    all, null, new EndlessWaves(), 50, 200_000, 424242L));
        }
        // Seeded trials (challenge generator): twelve fixed seeds.
        for (long seed : new long[]{1, 7, 42, 99, 123, 2024, 2025, 2026, 4242, 12345, 54321, 999999999L}) {
            var plan = ChallengeGenerator.generate(seed);
            list.add(new Scenario("trial:seed-" + seed, "trial", ChallengeGenerator.LEVEL_ID, plan.grid(), 140, 20,
                    all, plan.waves(), null, plan.waves().size(), 40_000, seed));
        }
        return list;
    }

    // ------------------------------------------------------------------ deterministic bot

    static final class Bot {
        final Synergies cat;
        final boolean exitOnly;
        int slimesPlaced, flowersPlaced, upgrades;
        Bot(Synergies cat, boolean exitOnly) { this.cat = cat; this.exitOnly = exitOnly; }

        void spend(PreparationBoard board, Scenario sc) {
            var order = sc.slimeOrder();
            boolean progress = true;
            while (progress) {
                progress = tryNewPair(board, order);
                if (!progress) progress = tryExtraFlower(board);
                if (!progress) progress = tryUpgrade(board);
            }
        }

        private double coverage(Grid grid, Cell cell, double radius) {
            double score = 0;
            if (exitOnly) {
                // Only the last four route centres count for the exit-defence policy.
                var route = grid.route();
                for (int i = Math.max(0, route.size() - 4); i < route.size(); i++) {
                    var p = route.get(i);
                    double d = Math.hypot(p.col() + .5 - (cell.col() + .5), p.row() + .5 - (cell.row() + .5));
                    if (d <= radius) score += 1 + (radius - d) * .01;
                }
                return score;
            }
            for (int c = 0; c < grid.width(); c++) for (int r = 0; r < grid.height(); r++) {
                if (!grid.road(new Cell(c, r))) continue;
                double d = Math.hypot(c + .5 - (cell.col() + .5), r + .5 - (cell.row() + .5));
                if (d <= radius) score += 1 + (radius - d) * .01;
            }
            return score;
        }

        private List<Synergies.Rule> rulesForAll(DefenderType slime, PreparationBoard board) {
            var rules = new ArrayList<Synergies.Rule>();
            for (var r : cat.rules()) if (r.slime() == slime && board.unlocked(r.flower())) rules.add(r);
            rules.sort(Comparator.<Synergies.Rule>comparingInt(r -> r.legacy() ? 0 : 1)
                    .thenComparing(Comparator.comparingInt(Synergies.Rule::priority).reversed())
                    .thenComparing(Synergies.Rule::id));
            return rules;
        }

        private List<Cell> adjacent(PreparationBoard board, Cell centre, DefenderType placing) {
            var cells = new ArrayList<Cell>();
            for (int dc = -1; dc <= 1; dc++) for (int dr = -1; dr <= 1; dr++) {
                if (dc == 0 && dr == 0) continue;
                var c = new Cell(centre.col() + dc, centre.row() + dr);
                if (board.canPlace(placing, c) == OK) cells.add(c);
            }
            cells.sort(Comparator.comparingInt(Cell::col).thenComparingInt(Cell::row));
            return cells;
        }

        private static int totalLinks(Synergies.ActiveAuras auras) {
            return auras == null ? 0 : auras.links().size();
        }

        private static int totalLinks(Map<Long,Synergies.ActiveAuras> map) {
            int n = 0;
            for (var a : map.values()) n += totalLinks(a);
            return n;
        }

        /** Subjective player value of one aura so the bot prefers real effects over a bare resonance. */
        private static double effectWeight(Synergies.Effect e) {
            return switch (e) {
                case IGNITE -> 1.0; case CHAIN -> 1.2; case CRITICAL -> 1.1; case EXPLOSION -> 1.1;
                case VAMPIRISM -> 0.8; case GOLD_VEIN -> 0.6; case PURE_RESONANCE -> 0.9; default -> 0;
            };
        }

        private static double linkScore(Synergies.ActiveAuras auras) {
            if (auras == null) return 0;
            double s = 0;
            for (var l : auras.links()) s += effectWeight(l.rule().effect());
            return s;
        }

        private static double linkScore(Map<Long,Synergies.ActiveAuras> map) {
            double s = 0;
            for (var a : map.values()) s += linkScore(a);
            return s;
        }

        /** Best slime + flower pair for the next slime in rotation, measured by resulting active links. */
        private boolean tryNewPair(PreparationBoard board, List<DefenderType> order) {
            if (order.isEmpty()) return false;
            var units = board.snapshot().units();
            int slimes = 0;
            for (var u : units) if (!u.type().flower()) slimes++;
            double before = linkScore(cat.resolve(units));
            // Synthetic ids above every real board id keep hypothetical resolve free of collisions.
            final long probeSlimeId = Long.MAX_VALUE - 1;
            for (int i = 0; i < order.size(); i++) {
                var slime = order.get((slimes + i) % order.size());
                if (board.mana() < slime.cost()) continue;
                var rules = rulesForAll(slime, board);
                if (rules.isEmpty()) continue;
                var cells = new ArrayList<Cell>();
                for (int c = 0; c < board.grid().width(); c++) for (int r = 0; r < board.grid().height(); r++) {
                    var cell = new Cell(c, r);
                    if (board.canPlace(slime, cell) == OK) cells.add(cell);
                }
                cells.sort(Comparator.<Cell>comparingDouble(c -> -coverage(board.grid(), c, slime.radius()))
                        .thenComparingInt(Cell::col).thenComparingInt(Cell::row));
                int examined = 0;
                for (var cell : cells) {
                    if (++examined > 12) break;
                    Synergies.Rule bestRule = null; Cell bestSpot = null; double bestGain = 0;
                    var withSlime = new ArrayList<>(units);
                    withSlime.add(new PreparationBoard.Unit(probeSlimeId, slime, cell, slime.cost()));
                    for (var rule : rules) {
                        var flower = rule.flower();
                        if (board.mana() < slime.cost() + flower.cost()) continue;
                        for (var spot : adjacent(board, cell, flower)) {
                            var after = cat.hypothetical(withSlime, flower, spot, -1);
                            double gain = linkScore(after) - before;
                            if (gain > bestGain + 1e-9 || (Math.abs(gain - bestGain) <= 1e-9 && gain > 0 && bestSpot != null
                                    && (spot.col() < bestSpot.col() || (spot.col() == bestSpot.col() && spot.row() < bestSpot.row())))) {
                                bestGain = gain; bestRule = rule; bestSpot = spot;
                            }
                        }
                    }
                    if (bestGain > 0) {
                        if (board.place(slime, cell) != OK) throw new IllegalStateException("Validated slime placement failed");
                        if (board.place(bestRule.flower(), bestSpot) != OK) throw new IllegalStateException("Validated flower placement failed");
                        slimesPlaced++; flowersPlaced++;
                        return true;
                    }
                }
            }
            return false;
        }

        /** Add a flower to a partially covered slime; the best spot may serve several slimes at once. */
        private boolean tryExtraFlower(PreparationBoard board) {
            var units = board.snapshot().units();
            var before = cat.resolve(units);
            double beforeScore = linkScore(before);
            var slimes = new ArrayList<PreparationBoard.Unit>();
            for (var u : units) if (!u.type().flower() && totalLinks(before.get(u.id())) < cat.maxActive()) slimes.add(u);
            slimes.sort(Comparator.<PreparationBoard.Unit>comparingInt(u -> totalLinks(before.get(u.id())))
                    .thenComparingLong(PreparationBoard.Unit::id));
            Synergies.Rule bestRule = null; PreparationBoard.Unit bestSlime = null; Cell bestSpot = null; double bestGain = 0;
            for (var slime : slimes) {
                for (var flower : ALL_FLOWERS) {
                    if (!board.unlocked(flower) || board.mana() < flower.cost()) continue;
                    Synergies.Rule rule = null;
                    for (var r : cat.rules()) if (r.slime() == slime.type() && r.flower() == flower) { rule = r; break; }
                    if (rule == null) continue;
                    for (var spot : adjacent(board, slime.cell(), flower)) {
                        var after = cat.hypothetical(units, flower, spot, -1);
                        double gain = linkScore(after) - beforeScore;
                        if (gain > bestGain + 1e-9) { bestGain = gain; bestRule = rule; bestSlime = slime; bestSpot = spot; }
                    }
                }
            }
            if (bestGain <= 0 || bestSpot == null) return false;
            if (board.place(bestRule.flower(), bestSpot) != OK) return false;
            if (Math.abs(linkScore(cat.resolve(board.snapshot().units())) - (beforeScore + bestGain)) > 1e-9)
                throw new IllegalStateException("Forecast/actual link mismatch for extra flower");
            flowersPlaced++;
            return true;
        }

        private boolean tryUpgrade(PreparationBoard board) {
            var units = new ArrayList<>(board.snapshot().units());
            units.sort(Comparator.comparingLong(PreparationBoard.Unit::id));
            for (var unit : units) {
                if (unit.type().flower() || unit.battleLevel() >= 3) continue;
                var quote = board.quote(unit.type(), unit.cell());
                if (quote.outcome() != OK || !quote.merge() || quote.price() > board.mana()) continue;
                // Keep a reserve for the next new slime + flower pair; upgrades use only surplus income.
                if (board.mana() - quote.price() < 65) continue;
                if (board.place(unit.type(), unit.cell()) != OK) continue;
                upgrades++;
                return true;
            }
            return false;
        }
    }

    // ------------------------------------------------------------------ results

    public static final class Row {
        public String scenario, mode, levelId, baseline, baselineDescription, outcome;
        public long seed;
        public int wavesCleared, heartHP, heartMax, kills, leaks;
        public double damageDealt, overkill, avgFlightSec, manaEfficiency, manaSpent, manaStart, manaFinal;
        public int shots, impacts, lostProjectiles, flightTicksTotal, slimesPlaced, flowersPlaced, upgrades, activeAurasAtEnd, unitsAtEnd;
        public Map<String, Integer> effects = new LinkedHashMap<>();
        public Map<String, Integer> ruleActivations = new LinkedHashMap<>();
        public Map<String, Double> damageByDefender = new LinkedHashMap<>();
        public String toCsv() {
            var sb = new StringBuilder();
            sb.append(scenario).append(',').append(mode).append(',').append(levelId).append(',').append(baseline).append(',')
              .append(outcome).append(',').append(seed).append(',').append(wavesCleared).append(',').append(heartHP).append(',').append(heartMax)
              .append(',').append(kills).append(',').append(leaks).append(',').append(fmt(damageDealt)).append(',').append(fmt(overkill))
              .append(',').append(shots).append(',').append(impacts).append(',').append(lostProjectiles).append(',').append(flightTicksTotal)
              .append(',').append(fmt(avgFlightSec)).append(',').append(fmt(manaStart)).append(',').append(fmt(manaSpent)).append(',')
              .append(fmt(manaFinal)).append(',').append(fmt(manaEfficiency)).append(',').append(slimesPlaced).append(',').append(flowersPlaced)
              .append(',').append(upgrades).append(',').append(unitsAtEnd).append(',').append(activeAurasAtEnd);
            for (var e : EFFECT_COLUMNS) sb.append(',').append(effects.getOrDefault(e, 0));
            for (var s : ALL_SLIMES) sb.append(',').append(fmt(damageByDefender.getOrDefault(s.id(), 0.0)));
            return sb.toString();
        }
    }

    static final List<String> EFFECT_COLUMNS = List.of("ignite", "chain", "critical", "explosion", "vampirism", "gold_vein", "pure_resonance");
    static String csvHeader() {
        var sb = new StringBuilder("scenario,mode,level_id,baseline,outcome,seed,waves_cleared,heart_hp,heart_max,kills,leaks,damage_dealt,overkill,"
                + "shots,impacts,lost_projectiles,flight_ticks_total,avg_flight_sec,mana_start,mana_spent,mana_final,mana_efficiency,"
                + "slimes_placed,flowers_placed,upgrades,units_at_end,active_auras_at_end");
        for (var e : EFFECT_COLUMNS) sb.append(",activations_").append(e);
        for (var s : ALL_SLIMES) sb.append(",dmg_").append(s.id());
        return sb.toString();
    }

    static Row run(Scenario sc, Baseline baseline, Catalogs catalogs) {
        Synergies cat = catalogs.forBaseline(baseline);
        var board = new PreparationBoard(sc.grid, sc.startingMana, sc.unlocked);
        BattleSimulation sim = sc.waveSource == null
                ? new BattleSimulation(board, sc.heartHP, sc.waves, cat, sc.seed, Map.of(), baseline.instant)
                : new BattleSimulation(board, sc.heartHP, sc.waveSource, cat, sc.seed, Map.of(), baseline.instant);
        var bot = new Bot(cat, sc.exitOnly);
        double dmg = 0, overkill = 0; int shots = 0, impacts = 0, lost = 0, flight = 0, cleared = 0, reward = 0;
        var dmgType = new EnumMap<DefenderType, Double>(DefenderType.class);
        var rules = new LinkedHashMap<String, Integer>();
        String outcome = "TIMEOUT";
        int guardWaves = 0;
        while (guardWaves++ < sc.maxWaves + 2) {
            bot.spend(board, sc);
            var resolved = cat.resolve(board.snapshot().units());
            for (var a : resolved.values()) for (var l : a.links()) rules.merge(l.rule().id(), 1, Integer::sum);
            if (!sim.start()) { outcome = "NO_START"; break; }
            int ticks = 0;
            while (sim.phase() == Phase.RUNNING && ticks < sc.tickCap) { sim.step(); ticks++; }
            var snap = sim.snapshot();
            dmg += snap.damageDealt(); overkill += snap.overkill(); shots += snap.shotsFired(); impacts += snap.impacts();
            lost += snap.lostProjectiles(); flight += snap.totalFlightTicks();
            for (var e : snap.damageByDefender().entrySet()) dmgType.merge(e.getKey(), e.getValue(), Double::sum);
            if (sim.phase() == Phase.RUNNING) { outcome = "TIMEOUT"; break; }
            cleared++;
            if (sim.phase() == Phase.PREP) {
                reward += sc.rewardAt(cleared - 1);
                if (sc.waveSource != null && cleared >= sc.maxWaves) { outcome = "STOP"; break; }
                continue;
            }
            outcome = sim.phase() == Phase.VICTORY ? "WIN" : "LOSS";
            break;
        }
        var row = new Row();
        row.scenario = sc.id; row.mode = sc.mode; row.levelId = sc.levelId; row.baseline = baseline.id;
        row.baselineDescription = baseline.description; row.outcome = outcome; row.seed = sc.seed;
        row.wavesCleared = cleared; row.heartHP = sim.snapshot().heart(); row.heartMax = sc.heartHP;
        row.kills = sim.snapshot().kills(); row.leaks = sim.snapshot().leaks();
        row.damageDealt = dmg; row.overkill = overkill; row.shots = shots; row.impacts = impacts; row.lostProjectiles = lost;
        row.flightTicksTotal = flight; row.avgFlightSec = impacts == 0 ? 0 : flight / (double) impacts / BattleSimulation.TICKS_PER_SECOND;
        row.manaStart = sc.startingMana; row.manaFinal = board.mana(); row.manaSpent = Math.max(0, sc.startingMana + reward - board.mana());
        row.manaEfficiency = row.manaSpent <= 0 ? 0 : dmg / row.manaSpent;
        row.slimesPlaced = bot.slimesPlaced; row.flowersPlaced = bot.flowersPlaced; row.upgrades = bot.upgrades;
        var end = sim.snapshot();
        for (var e : Synergies.Effect.values()) if (!e.form()) row.effects.put(e.name().toLowerCase(Locale.ROOT), end.effects().getOrDefault(e, 0));
        row.ruleActivations = rules;
        for (var t : ALL_SLIMES) row.damageByDefender.put(t.id(), dmgType.getOrDefault(t, 0.0));
        row.unitsAtEnd = board.snapshot().units().size();
        row.activeAurasAtEnd = (int) cat.resolve(board.snapshot().units()).values().stream().mapToLong(a -> a.links().size()).sum();
        return row;
    }

    // ------------------------------------------------------------------ reporting

    static String fmt(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) return Long.toString((long) Math.rint(v));
        return String.format(Locale.ROOT, "%.4f", v);
    }
    static String jsonNum(double v) { return fmt(v); }
    static String jsonStr(String s) {
        if (s == null) return "null";
        var sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) { case '"' -> sb.append("\\\""); case '\\' -> sb.append("\\\\"); case '\n' -> sb.append("\\n"); case '\r' -> sb.append("\\r"); case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); } }
        }
        return sb.append('"').toString();
    }

    static final class Summary {
        String baseline, description; int runs, wins, losses, stops, timeouts; double avgWaves, avgHeart, avgDamage, avgManaEfficiency,
                avgLeaks, lostRatio, weightedAvgFlightSec, totalDamage, totalOverkill, totalShots, totalImpacts, totalLost;
        Map<String, Integer> effectTotals = new LinkedHashMap<>();
        Map<String, Double> defenderShares = new LinkedHashMap<>();
        Map<String, double[]> byMode = new LinkedHashMap<>(); // wins, runs, avgHeart, avgDamage
    }

    static Summary summarize(List<Row> rows, Baseline b) {
        var s = new Summary(); s.baseline = b.id; s.description = b.description;
        for (var r : rows) {
            if (!r.baseline.equals(b.id)) continue;
            s.runs++; s.avgWaves += r.wavesCleared; s.avgHeart += r.heartHP; s.avgDamage += r.damageDealt; s.avgManaEfficiency += r.manaEfficiency;
            s.avgLeaks += r.leaks; s.totalDamage += r.damageDealt; s.totalOverkill += r.overkill; s.totalShots += r.shots; s.totalImpacts += r.impacts; s.totalLost += r.lostProjectiles;
            switch (r.outcome) { case "WIN" -> s.wins++; case "LOSS" -> s.losses++; case "STOP" -> s.stops++; default -> s.timeouts++; }
            for (var e : EFFECT_COLUMNS) s.effectTotals.merge(e, r.effects.getOrDefault(e, 0), Integer::sum);
            for (var t : ALL_SLIMES) s.defenderShares.merge(t.id(), r.damageByDefender.getOrDefault(t.id(), 0.0), Double::sum);
            var m = s.byMode.computeIfAbsent(r.mode, k -> new double[4]);
            m[0] += "WIN".equals(r.outcome) || "STOP".equals(r.outcome) ? 1 : 0; m[1] += 1; m[2] += r.heartHP; m[3] += r.damageDealt;
        }
        int n = Math.max(1, s.runs);
        s.avgWaves /= n; s.avgHeart /= n; s.avgDamage /= n; s.avgManaEfficiency /= n; s.avgLeaks /= n;
        s.lostRatio = s.totalShots == 0 ? 0 : s.totalLost / (double) s.totalShots;
        s.weightedAvgFlightSec = s.totalImpacts == 0 ? 0 : weightedFlight(rows, b.id);
        for (var e : s.defenderShares.entrySet()) e.setValue(s.totalDamage <= 0 ? 0 : e.getValue() / s.totalDamage);
        return s;
    }
    private static double weightedFlight(List<Row> rows, String baseline) {
        long ticks = 0; long impacts = 0;
        for (var r : rows) if (r.baseline.equals(baseline)) { ticks += r.flightTicksTotal; impacts += r.impacts; }
        return impacts == 0 ? 0 : ticks / (double) impacts / BattleSimulation.TICKS_PER_SECOND;
    }

    static void writeReports(Path out, List<Row> rows, List<Scenario> scenarios) throws IOException {
        Files.createDirectories(out);
        var csv = new StringBuilder(csvHeader()).append('\n');
        for (var r : rows) csv.append(r.toCsv()).append('\n');
        Files.writeString(out.resolve("balance-results.csv"), csv.toString(), StandardCharsets.UTF_8);

        var summaries = new LinkedHashMap<String, Summary>();
        for (var b : Baseline.values()) summaries.put(b.id, summarize(rows, b));

        var json = new StringBuilder();
        json.append("{\n  \"schemaVersion\": 1,\n  \"ruleSetId\": \"elemental-evolution-lk07a3a\",\n  \"status\": \"LOCAL_SIMULATION\",\n");
        json.append("  \"note\": \"Projection and impact models use the real fixed-step BattleSimulation; baseline A enables the diagnostic instantDamage mode. All rows are deterministic with the seeded bot.\",\n");
        json.append("  \"baselines\": [\n");
        int bi = 0;
        for (var b : Baseline.values()) {
            json.append("    {\"id\": ").append(jsonStr(b.id)).append(", \"description\": ").append(jsonStr(b.description)).append(", \"instant\": ").append(b.instant)
                .append(", \"rules\": ").append(b.rules).append(", \"maxActive\": ").append(b.maxActive).append("}").append(++bi < 4 ? ",\n" : "\n");
        }
        json.append("  ],\n  \"scenarios\": [\n");
        for (int i = 0; i < scenarios.size(); i++) {
            var sc = scenarios.get(i);
            json.append("    {\"id\": ").append(jsonStr(sc.id)).append(", \"mode\": ").append(jsonStr(sc.mode)).append(", \"levelId\": ").append(jsonStr(sc.levelId))
                .append(", \"waves\": ").append(sc.maxWaves).append(", \"startingMana\": ").append(sc.startingMana).append(", \"heartHP\": ").append(sc.heartHP).append(", \"seed\": ").append(sc.seed).append("}")
                .append(i + 1 < scenarios.size() ? ",\n" : "\n");
        }
        json.append("  ],\n  \"rows\": [\n");
        for (int i = 0; i < rows.size(); i++) {
            var r = rows.get(i);
            json.append("    {\"scenario\": ").append(jsonStr(r.scenario)).append(", \"mode\": ").append(jsonStr(r.mode)).append(", \"levelId\": ").append(jsonStr(r.levelId))
                .append(", \"baseline\": ").append(jsonStr(r.baseline)).append(", \"outcome\": ").append(jsonStr(r.outcome)).append(", \"seed\": ").append(r.seed)
                .append(", \"wavesCleared\": ").append(r.wavesCleared).append(", \"heartHP\": ").append(r.heartHP).append(", \"heartMax\": ").append(r.heartMax)
                .append(", \"kills\": ").append(r.kills).append(", \"leaks\": ").append(r.leaks).append(", \"damageDealt\": ").append(jsonNum(r.damageDealt))
                .append(", \"overkill\": ").append(jsonNum(r.overkill)).append(", \"shots\": ").append(r.shots).append(", \"impacts\": ").append(r.impacts)
                .append(", \"lostProjectiles\": ").append(r.lostProjectiles).append(", \"flightTicksTotal\": ").append(r.flightTicksTotal)
                .append(", \"avgFlightSec\": ").append(jsonNum(r.avgFlightSec)).append(", \"manaStart\": ").append(jsonNum(r.manaStart))
                .append(", \"manaSpent\": ").append(jsonNum(r.manaSpent)).append(", \"manaFinal\": ").append(jsonNum(r.manaFinal))
                .append(", \"manaEfficiency\": ").append(jsonNum(r.manaEfficiency)).append(", \"slimesPlaced\": ").append(r.slimesPlaced)
                .append(", \"flowersPlaced\": ").append(r.flowersPlaced).append(", \"upgrades\": ").append(r.upgrades).append(", \"unitsAtEnd\": ").append(r.unitsAtEnd)
                .append(", \"activeAurasAtEnd\": ").append(r.activeAurasAtEnd).append(", \"activations\": {");
            int ei = 0;
            for (var e : r.effects.entrySet()) json.append(++ei > 1 ? ", " : "").append(jsonStr(e.getKey())).append(": ").append(e.getValue());
            json.append("}, \"ruleActivations\": {");
            int ri = 0;
            for (var e : r.ruleActivations.entrySet()) json.append(++ri > 1 ? ", " : "").append(jsonStr(e.getKey())).append(": ").append(e.getValue());
            json.append("}, \"damageByDefender\": {");
            int di = 0;
            for (var e : r.damageByDefender.entrySet()) json.append(++di > 1 ? ", " : "").append(jsonStr(e.getKey())).append(": ").append(jsonNum(e.getValue()));
            json.append("}}").append(i + 1 < rows.size() ? ",\n" : "\n");
        }
        json.append("  ],\n  \"summary\": [\n");
        int si = 0;
        for (var s : summaries.values()) {
            json.append("    {\"baseline\": ").append(jsonStr(s.baseline)).append(", \"description\": ").append(jsonStr(s.description)).append(", \"runs\": ").append(s.runs)
                .append(", \"wins\": ").append(s.wins).append(", \"losses\": ").append(s.losses).append(", \"stops\": ").append(s.stops).append(", \"timeouts\": ").append(s.timeouts)
                .append(", \"avgWavesCleared\": ").append(jsonNum(s.avgWaves)).append(", \"avgHeartHP\": ").append(jsonNum(s.avgHeart))
                .append(", \"avgDamageDealt\": ").append(jsonNum(s.avgDamage)).append(", \"avgManaEfficiency\": ").append(jsonNum(s.avgManaEfficiency))
                .append(", \"avgLeaks\": ").append(jsonNum(s.avgLeaks)).append(", \"lostRatio\": ").append(jsonNum(s.lostRatio))
                .append(", \"weightedAvgFlightSec\": ").append(jsonNum(s.weightedAvgFlightSec)).append(", \"totalDamageDealt\": ").append(jsonNum(s.totalDamage))
                .append(", \"totalOverkill\": ").append(jsonNum(s.totalOverkill)).append(", \"totalShots\": ").append(s.totalShots).append(", \"totalImpacts\": ").append(s.totalImpacts)
                .append(", \"totalLostProjectiles\": ").append(s.totalLost).append(", \"effectTotals\": {");
            int ei = 0;
            for (var e : s.effectTotals.entrySet()) json.append(++ei > 1 ? ", " : "").append(jsonStr(e.getKey())).append(": ").append(e.getValue());
            json.append("}, \"defenderDamageShares\": {");
            int di = 0;
            for (var e : s.defenderShares.entrySet()) json.append(++di > 1 ? ", " : "").append(jsonStr(e.getKey())).append(": ").append(jsonNum(e.getValue()));
            json.append("}, \"byMode\": {");
            int mi = 0;
            for (var e : s.byMode.entrySet()) {
                double[] v = e.getValue();
                json.append(++mi > 1 ? ", " : "").append(jsonStr(e.getKey())).append(": {\"wins\": ").append((int) v[0]).append(", \"runs\": ").append((int) v[1])
                    .append(", \"avgHeartHP\": ").append(jsonNum(v[2] / Math.max(1, v[1]))).append(", \"avgDamageDealt\": ").append(jsonNum(v[3] / Math.max(1, v[1]))).append("}");
            }
            json.append("}}").append(++si < summaries.size() ? ",\n" : "\n");
        }
        json.append("  ]\n}\n");
        Files.writeString(out.resolve("balance-results.json"), json.toString(), StandardCharsets.UTF_8);

        Files.writeString(out.resolve("summary.md"), markdown(rows, scenarios, summaries), StandardCharsets.UTF_8);
    }

    static String markdown(List<Row> rows, List<Scenario> scenarios, Map<String, Summary> summaries) {
        var sb = new StringBuilder();
        sb.append("# LK-07A.3a balance simulation (local, deterministic)\n\n");
        sb.append("Status: LOCAL_SIMULATION — generated by `:core:balance` from the real fixed-step `BattleSimulation`.\n\n");
        sb.append("Baselines:\n\n| id | description |\n|---|---|\n");
        for (var s : summaries.values()) sb.append("| ").append(s.baseline).append(" | ").append(s.description).append(" |\n");
        sb.append("\nScenarios: ").append(scenarios.size()).append(" (campaign ").append(scenarios.stream().filter(x -> x.mode.equals("campaign")).count())
          .append(", exit-defence campaign variants ").append(scenarios.stream().filter(x -> x.mode.equals("campaign_exit")).count())
          .append(", endless ").append(scenarios.stream().filter(x -> x.mode.equals("endless")).count())
          .append(", seeded trials ").append(scenarios.stream().filter(x -> x.mode.equals("trial")).count()).append("). Rows: ").append(rows.size()).append(".\n\n");
        sb.append("## Overall by baseline\n\n| baseline | runs | wins | losses | stops | timeouts | avg waves | avg heart HP | avg damage | avg mana efficiency | avg leaks | lost projectile ratio | weighted avg flight, s |\n|---|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (var s : summaries.values()) {
            sb.append("| ").append(s.baseline).append(" | ").append(s.runs).append(" | ").append(s.wins).append(" | ").append(s.losses).append(" | ").append(s.stops).append(" | ").append(s.timeouts)
              .append(" | ").append(fmtD(s.avgWaves)).append(" | ").append(fmtD(s.avgHeart)).append(" | ").append(fmtD(s.avgDamage)).append(" | ").append(fmtD(s.avgManaEfficiency))
              .append(" | ").append(fmtD(s.avgLeaks)).append(" | ").append(fmtD(s.lostRatio)).append(" | ").append(fmtD(s.weightedAvgFlightSec)).append(" |\n");
        }
        sb.append("\n## By mode\n\n| baseline | mode | wins/runs | avg heart HP | avg damage |\n|---|---|---|---|---|\n");
        for (var s : summaries.values()) for (var e : s.byMode.entrySet()) {
            double[] v = e.getValue();
            sb.append("| ").append(s.baseline).append(" | ").append(e.getKey()).append(" | ").append((int) v[0]).append("/").append((int) v[1])
              .append(" | ").append(fmtD(v[2] / Math.max(1, v[1]))).append(" | ").append(fmtD(v[3] / Math.max(1, v[1]))).append(" |\n");
        }
        sb.append("\n## Campaign per level\n\n| level | baseline | outcome | waves | heart | damage | mana spent | efficiency | lost shots | effects (burn/chain/crit/explosion/heal/gold/resonance) |\n|---|---|---|---|---|---|---|---|---|---|\n");
        for (var sc : scenarios) if (sc.mode.equals("campaign")) for (var r : rows) if (r.scenario.equals(sc.id)) {
            var e = r.effects;
            sb.append("| ").append(sc.levelId).append(" | ").append(r.baseline).append(" | ").append(r.outcome).append(" | ").append(r.wavesCleared).append("/").append(sc.maxWaves)
              .append(" | ").append(r.heartHP).append("/").append(r.heartMax).append(" | ").append(fmtD(r.damageDealt)).append(" | ").append(fmtD(r.manaSpent))
              .append(" | ").append(fmtD(r.manaEfficiency)).append(" | ").append(r.lostProjectiles).append(" | ")
              .append(e.getOrDefault("ignite", 0)).append("/").append(e.getOrDefault("chain", 0)).append("/").append(e.getOrDefault("critical", 0)).append("/")
              .append(e.getOrDefault("explosion", 0)).append("/").append(e.getOrDefault("vampirism", 0)).append("/").append(e.getOrDefault("gold_vein", 0)).append("/")
              .append(e.getOrDefault("pure_resonance", 0)).append(" |\n");
        }
        sb.append("\n## Exit-defence campaign variants, Endless and trials\n\n| scenario | baseline | outcome | waves | heart | damage | efficiency | avg flight, s |\n|---|---|---|---|---|---|---|---|---|\n");
        for (var sc : scenarios) if (!sc.mode.equals("campaign")) for (var r : rows) if (r.scenario.equals(sc.id)) {
            sb.append("| ").append(r.scenario).append(" | ").append(r.baseline).append(" | ").append(r.outcome).append(" | ").append(r.wavesCleared).append("/").append(sc.maxWaves)
              .append(" | ").append(r.heartHP).append("/").append(r.heartMax).append(" | ").append(fmtD(r.damageDealt)).append(" | ").append(fmtD(r.manaEfficiency))
              .append(" | ").append(fmtD(r.avgFlightSec)).append(" |\n");
        }
        sb.append("\n## Synergy activations (total across runs)\n\n| baseline | ignite | chain | critical | explosion | vampirism | gold vein | resonance |\n|---|---|---|---|---|---|---|---|\n");
        for (var s : summaries.values()) {
            sb.append("| ").append(s.baseline);
            for (var e : EFFECT_COLUMNS) sb.append(" | ").append(s.effectTotals.getOrDefault(e, 0));
            sb.append(" |\n");
        }
        sb.append("\n## Defender damage share (all slimes, share of total damage)\n\n| baseline | fire | water | nature | electric | light | dark |\n|---|---|---|---|---|---|---|\n");
        for (var s : summaries.values()) {
            sb.append("| ").append(s.baseline);
            for (var t : ALL_SLIMES) sb.append(" | ").append(fmtD(s.defenderShares.getOrDefault(t.id(), 0.0)));
            sb.append(" |\n");
        }
        sb.append("\n## Rule activations at wave start for baseline D (links accepted per wave, summed)\n\n");
        var ruleTotals = new TreeMap<String, Integer>();
        for (var r : rows) if (r.baseline.equals("D")) for (var e : r.ruleActivations.entrySet()) ruleTotals.merge(e.getKey(), e.getValue(), Integer::sum);
        for (var e : ruleTotals.entrySet()) if (e.getValue() > 0) sb.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        sb.append("\n## Interpretation limits\n\n- These are bot-driven local simulations, not owner acceptance or live device measurements.\n");
        sb.append("- Baseline A uses the diagnostic `instantDamage` mode of the same simulation, so burn ticks, crit rolls and wave timing remain directly comparable.\n");
        sb.append("- The bot is identical across baselines: same deterministic placement policy, same seeds, same unlock progression.\n");
        sb.append("- Baseline C uses two aura slots over the 18 graft recipes and excludes the six pure resonances; C -> D isolates the resonance layer. Two slots over only the legacy six would equal B because every legacy slime has exactly one legacy flower.\n");
        sb.append("- Exit-defence variants reuse each campaign level, mana and waves unchanged, but the bot may only build in range of the last four road centres. These variants expose projectile travel effects that the coverage-optimal bot hides on the short authored routes.\n");
        sb.append("- Endless runs stop at 50 cleared waves; STOP means survival to the cap, not the victory screen.\n");
        return sb.toString();
    }
    static String fmtD(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    // ------------------------------------------------------------------ entry point

    public static List<Row> generate(Path root, Path out) throws IOException {
        var catalogs = new Catalogs(root);
        var scenarios = scenarios(root);
        var rows = new ArrayList<Row>();
        for (var sc : scenarios) for (var b : Baseline.values()) rows.add(run(sc, b, catalogs));
        if (out != null) writeReports(out, rows, scenarios);
        return rows;
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path out = Path.of(args.length > 1 ? args[1] : root.resolve("docs/evidence/lk07a3a/balance").toString()).toAbsolutePath().normalize();
        var rows = generate(root, out);
        long winsA = rows.stream().filter(r -> r.baseline.equals("A") && r.outcome.equals("WIN")).count();
        long winsD = rows.stream().filter(r -> r.baseline.equals("D") && r.outcome.equals("WIN")).count();
        System.out.println("Balance: " + rows.size() + " rows -> " + out);
        System.out.println("Quick check: baseline A wins=" + winsA + ", baseline D wins=" + winsD);
    }
}
