"""Analytic balance model for the proposed ELEMENTAL EVOLUTION matrix (hypotheses).

Usage: python balance_model.py
Reads ../data/elements.json and ../data/recipes.json, writes CSV/JSON tables next to this file.

All numbers are D = own analytical model (NOT measured in the live battle simulation).
Common scenario: rank 1, level 1, slime always has a target in range, sustained fire on
the same primary target, dense cluster with k secondary targets inside each effect's
radius. Reported quantity is ADDED DPS in steady state (refreshed DoT, procs every hit or
every Nth hit, average crit). Utility (slow, stun, root, pull, shields, healing, gold,
marks on allies) is NOT converted to DPS and is reported qualitatively.
"""
from __future__ import annotations

import csv
import json
import pathlib
from itertools import combinations

HERE = pathlib.Path(__file__).resolve().parent
DATA = HERE.parent / "data"
elements = json.loads((DATA / "elements.json").read_text(encoding="utf-8"))
recipes = json.loads((DATA / "recipes.json").read_text(encoding="utf-8"))

SLIMES = {e["id"]: e for e in elements["baseElements"]}
FORMS = {f["id"]: f for f in elements["forms"]}
GRAFTS = recipes["grafts"]
LEGACY_IDS = {"fire_nature", "water_electric", "electric_light", "dark_fire", "nature_water", "light_dark"}
KS = [0, 1, 2, 4]
K_DEFAULT = 2
DAMPING = 0.70  # variant: weaker of two effects on one slime acts at 70%


def period(slime: str) -> int:
    return max(1, round(30.0 / SLIMES[slime]["rate"]))


def aps(slime: str) -> float:
    return 30.0 / period(slime)


def base_dps(slime: str) -> float:
    return SLIMES[slime]["damage"] * aps(slime)


# ---------------------------------------------------------------------------
# Effect formulas: added DPS given slime, k secondary targets, params
# Returns (added_dps, note)
# ---------------------------------------------------------------------------
def graft_dps(effect: str, p: dict, slime: str, k: int) -> tuple[float, str]:
    D, rate = SLIMES[slime]["damage"], aps(slime)
    if effect == "ignite":
        total_per_app = p["ratio"] * D * p["durationTicks"] / p.get("tickInterval", 30)
        return p["ratio"] * D, f"sustained burn = {p['ratio']}*D; one application totals {total_per_app:.2f} over {p['durationTicks']} ticks (refresh on each hit, target must live)"
    if effect == "chain":
        return p["ratio"] * D * min(k, p["maxTargets"]) * rate, f"up to {p['maxTargets']} secondary targets within {p['radius']} cells, each {p['ratio']}*D"
    if effect == "critical":
        return p["chance"] * (p["multiplier"] - 1.0) * D * rate, f"{int(round(p['chance'] * 100))}% chance x{p['multiplier']} on the direct hit (expected value)"
    if effect == "explosion":
        return p["ratio"] * D * min(k, p["maxTargets"]) * rate, f"{p['ratio']}*D to up to {p['maxTargets']} secondaries within {p['radius']} cells (design cap; live code uses MAX_ACTIVE until LK-07A.3)"
    if effect == "vampirism":
        return 0.0, f"heal meter += {p['ratio']}*actual hit; +1 HP on full meter (cooldown {p['intervalTicks']} ticks, cap {p['cap']} HP/wave); not converted to DPS"
    if effect == "gold_vein":
        return 0.0, f"+floor({p['ratio']}*rewardGold) gold on a primary kill, cap {p['cap']} gold/run; not converted to DPS"
    raise ValueError(effect)


def form_dps(form: str, p: dict, slime: str, k: int) -> tuple[float, str]:
    D, rate = SLIMES[slime]["damage"], aps(slime)
    if form == "steam":
        return p["splashRatio"] * D * min(k, p["maxTargets"]) * rate, f"splash {p['splashRatio']}*D to up to {p['maxTargets']} other targets; slow {int(round(p['slowRatio'] * 100))}%/{p['slowTicks']} ticks not monetised"
    if form == "ash":
        return p["markBonus"] * D * rate, f"self-only lower bound: +{int(round(p['markBonus'] * 100))}% damage taken on primary for {p['markTicks']} ticks; ally hits and spread to {p['spreadTargets']} target not counted"
    if form == "prism":
        bounces = min(k, p["maxBounces"])
        val = p["bounceRatio"] * D * bounces
        if bounces > 0:
            val += p["returnRatio"] * D
        return val * rate, f"up to {p['maxBounces']} bounces x{p['bounceRatio']}*D in range {p['bounceRange']} + return x{p['returnRatio']}*D once if any bounce"
    if form == "whirlpool":
        return 0.0, f"every {p['everyNth']}th hit pulls target back {p['pullBack']} and slows {int(round(p['slowRatio'] * 100))}% for {p['slowTicks']} ticks; control only"
    if form == "wildfire":
        primary = p["burnRatio"] * D
        spread = p["spreadRatio"] * D * min(k, p["spreadTargets"])
        total = p["burnRatio"] * D * p["burnTicks"] / 30.0 + p["spreadRatio"] * D * p["spreadTicks"] / 30.0 * min(k, p["spreadTargets"])
        return primary + spread, f"sustained: primary burn {p['burnRatio']}*D + spread burn {p['spreadRatio']}*D to up to {p['spreadTargets']} targets; one application totals {total:.2f}; generation-2 chain not counted"
    if form == "grove":
        return 0.0, f"1 shield charge per {p['shieldEveryTicks']} ticks (max {p['maxShield']}), each absorbs {p['absorbPerShield']}; defensive only"
    if form == "spore":
        per_stack = (p["burstRatio"] * D + p["splashRatio"] * D * min(k, p["maxSplashTargets"])) / p["maxStacks"]
        return per_stack * rate, f"1 stack per hit (max {p['maxStacks']}, lives {p['stackTicks']} ticks); burst on {p['maxStacks']}th hit: {p['burstRatio']}*D primary + {p['splashRatio']}*D to up to {p['maxSplashTargets']} others; stun {p['stunTicks']} ticks not monetised"
    if form == "storm":
        targets = min(1 + k, p["maxTargets"])
        return p["strikeRatio"] * D * targets / p["everyNth"] * rate, f"every {p['everyNth']}rd hit: strike {p['strikeRatio']}*D to up to {p['maxTargets']} total targets (primary + others); slow {int(round(p['slowRatio'] * 100))}%/{p['slowTicks']} ticks not monetised"
    if form == "plasma":
        return p["pierceRatio"] * D * min(k, p["maxTargets"]) * rate, f"pierces {p['pierceRatio']}*D to up to {p['maxTargets']} additional targets in a line; needs line geometry"
    if form == "solar_flare":
        cycle = p["maxCharges"] + 1
        return ((p["primaryRatio"] - 1.0) * D + p["splashRatio"] * D * min(k, p["maxSecondary"])) / cycle * rate, f"{p['maxCharges']} normal hits build charges, next hit bursts: primary {p['primaryRatio']}*D + splash {p['splashRatio']}*D to up to {p['maxSecondary']} (one cycle = {cycle} hits)"
    if form == "wither":
        return p["perStackBonus"] * p["maxStacks"] * D * rate, f"steady state at {p['maxStacks']} stacks: +{int(round(p['perStackBonus'] * 100))}% per stack on this slime's hits; ramp-up and 90-tick stack expiry risk not counted"
    if form == "shadow_bind":
        return 0.0, f"every {p['everyNth']}th hit roots for {p['rootTicks']} ticks (icd {p['icdTicks']}); control only"
    raise ValueError(form)


# ---------------------------------------------------------------------------
# 1. Grafts
# ---------------------------------------------------------------------------
graft_rows = []
for g in GRAFTS:
    s = g["slime"]
    vals = {k: graft_dps(g["effect"], g["params"], s, k) for k in KS}
    note = vals[K_DEFAULT][1]
    combo_cost = SLIMES[s]["cost"] + 25
    graft_rows.append({
        "id": g["id"], "slime": s, "flower": g["flower"], "effect": g["effect"],
        "legacy_rule_preserved": g["id"] in LEGACY_IDS, "priority": g["priority"],
        "added_dps_k0": round(vals[0][0], 3), "added_dps_k1": round(vals[1][0], 3),
        "added_dps_k2": round(vals[2][0], 3), "added_dps_k4": round(vals[4][0], 3),
        "base_dps": round(base_dps(s), 3),
        "effective_dps_k2": round(base_dps(s) + vals[2][0], 3),
        "added_ratio_to_base_k2": round(vals[2][0] / base_dps(s), 3),
        "combo_cost_slime_plus_flower": combo_cost,
        "added_dps_per_100_mana_k2": round(100 * vals[2][0] / combo_cost, 2),
        "note": note,
    })

# ---------------------------------------------------------------------------
# 2. Forms
# ---------------------------------------------------------------------------
form_rows = []
for f in recipes["forms"]:
    s = f["slime"]
    vals = {k: form_dps(f["element"], f["params"], s, k) for k in KS}
    note = vals[K_DEFAULT][1]
    combo_cost = SLIMES[s]["cost"] + 25
    form_rows.append({
        "id": f["id"], "slime": s, "flower": f["flower"], "form": f["element"],
        "name_ru": FORMS[f["element"]]["nameRu"], "priority": f["priority"],
        "added_dps_k0": round(vals[0][0], 3), "added_dps_k1": round(vals[1][0], 3),
        "added_dps_k2": round(vals[2][0], 3), "added_dps_k4": round(vals[4][0], 3),
        "base_dps": round(base_dps(s), 3),
        "effective_dps_k2": round(base_dps(s) + vals[2][0], 3),
        "added_ratio_to_base_k2": round(vals[2][0] / base_dps(s), 3),
        "combo_cost_slime_plus_flower": combo_cost,
        "added_dps_per_100_mana_k2": round(100 * vals[2][0] / combo_cost, 2),
        "note": note,
    })

# ---------------------------------------------------------------------------
# 3. Two different flowers around one slime (LK-07A.2 two-effect rule)
# ---------------------------------------------------------------------------
by_slime: dict[str, list[dict]] = {}
for row in graft_rows:
    by_slime.setdefault(row["slime"], []).append({"flower": row["flower"], "kind": "graft", "id": row["id"], "label": row["effect"], "row": row})
for row in form_rows:
    by_slime.setdefault(row["slime"], []).append({"flower": row["flower"], "kind": "form", "id": row["id"], "label": row["form"], "row": row})

pair_rows = []
for s, opts in by_slime.items():
    bd = base_dps(s)
    for a, b in combinations(opts, 2):
        ra, rb = a["row"], b["row"]
        added = {k: ra[f"added_dps_k{k}"] + rb[f"added_dps_k{k}"] for k in KS}
        weaker = min(ra["added_dps_k2"], rb["added_dps_k2"])
        damped = added[2] - weaker * (1 - DAMPING)
        combo_cost = SLIMES[s]["cost"] + 50
        pair_rows.append({
            "slime": s, "flower_a": a["flower"], "flower_b": b["flower"],
            "result_a": a["label"], "result_b": b["label"],
            "kind_a": a["kind"], "kind_b": b["kind"],
            "base_dps": round(bd, 3),
            "added_dps_k1": round(added[1], 3), "added_dps_k2": round(added[2], 3), "added_dps_k4": round(added[4], 3),
            "effective_dps_k2": round(bd + added[2], 3),
            "added_ratio_to_base_k2": round(added[2] / bd, 3),
            "added_dps_k2_damped_70": round(damped, 3),
            "effective_dps_k2_damped_70": round(bd + damped, 3),
            "combo_cost_slime_plus_two_flowers": combo_cost,
            "added_dps_per_100_mana_k2": round(100 * added[2] / combo_cost, 2),
            "added_dps_per_100_mana_k2_damped": round(100 * damped / combo_cost, 2),
        })
pair_rows.sort(key=lambda r: (-r["added_dps_k2"], r["slime"], r["flower_a"], r["flower_b"]))

# ---------------------------------------------------------------------------
# 4. Level / rank scaling (approved LK-07A.2 formulas)
# ---------------------------------------------------------------------------
M = {1: 1.0, 2: 1.65, 3: 2.25}
scale_rows = []
for e in elements["baseElements"]:
    for R in range(1, 11):
        rank_factor = 1.0 + 0.08 * (R - 1)
        for L in (1, 2, 3):
            D = e["damage"] * rank_factor * M[L]
            dps = D * 30.0 / round(30.0 / e["rate"])
            invested = e["cost"] * L
            scale_rows.append({
                "element": e["id"], "rank_R": R, "level_L": L,
                "damage": round(D, 4), "period_ticks": round(30.0 / e["rate"]),
                "nominal_dps": round(dps, 4), "invested_slime_mana": invested,
                "dps_per_100_mana": round(100 * dps / invested, 2),
            })

# ---------------------------------------------------------------------------
# 5. Diagnostics
# ---------------------------------------------------------------------------
g_sorted = sorted(graft_rows, key=lambda r: (-r["added_dps_k2"], r["id"]))
f_sorted = sorted(form_rows, key=lambda r: (-r["added_dps_k2"], r["id"]))
pairs_k2 = sorted(pair_rows, key=lambda r: (-r["added_dps_k2"], r["slime"], r["flower_a"], r["flower_b"]))
pairs_damped = sorted(pair_rows, key=lambda r: (-r["added_dps_k2_damped_70"], r["slime"], r["flower_a"], r["flower_b"]))

def stats(rows: list[dict]) -> dict:
    vals = [r["added_dps_k2"] for r in rows]
    return {"count": len(rows), "zero": sum(1 for v in vals if v == 0), "max": max(vals), "min": min(vals),
            "mean": round(sum(vals) / len(vals), 3)}

def compact_pair(r: dict) -> dict:
    return {"slime": r["slime"], "flowers": [r["flower_a"], r["flower_b"]], "results": [r["result_a"], r["result_b"]],
            "added_dps_k2": r["added_dps_k2"], "effective_dps_k2": r["effective_dps_k2"],
            "ratio_to_base": r["added_ratio_to_base_k2"], "damped_added_k2": r["added_dps_k2_damped_70"],
            "damped_effective_k2": r["effective_dps_k2_damped_70"], "combo_cost": r["combo_cost_slime_plus_two_flowers"],
            "per100": r["added_dps_per_100_mana_k2"]}

summary = {
    "schemaVersion": 1,
    "status": "D_HYPOTHESIS_ANALYTIC",
    "scenario": {
        "k_default": K_DEFAULT, "k_values": KS, "damping_variant": DAMPING,
        "D": "rank 1, level 1, before crit; slime always has a target in range; sustained fire; dense cluster with k secondary targets in each effect radius",
        "quantity": "steady-state ADDED DPS (refreshed DoT, proc averages); utility not monetised",
        "not_monetised": "slow, stun, root, pull, shields, healing, gold, ally damage on marked targets, overkill, target loss",
    },
    "matrix": {"grafts": len(graft_rows), "forms": len(form_rows), "affinities": 6, "total_cells": 36},
    "stats": {"grafts": stats(graft_rows), "forms": stats(form_rows), "pairs": stats(pair_rows)},
    "graft_ranking_k2": [{"id": r["id"], "slime": r["slime"], "flower": r["flower"], "effect": r["effect"], "added_dps_k2": r["added_dps_k2"], "ratio": r["added_ratio_to_base_k2"], "per100": r["added_dps_per_100_mana_k2"]} for r in g_sorted],
    "form_ranking_k2": [{"id": r["id"], "slime": r["slime"], "flower": r["flower"], "form": r["form"], "name_ru": r["name_ru"], "added_dps_k2": r["added_dps_k2"], "ratio": r["added_ratio_to_base_k2"], "per100": r["added_dps_per_100_mana_k2"]} for r in f_sorted],
    "top_pairs_k2": [compact_pair(r) for r in pairs_k2[:12]],
    "top_pairs_damped_70": [compact_pair(r) for r in pairs_damped[:12]],
    "bottom_pairs_k2": [compact_pair(r) for r in pairs_k2[-8:]],
    "level_scaling_R1": [r for r in scale_rows if r["rank_R"] == 1],
    "level_scaling_R10_L1_vs_R1_L3_fire": [r for r in scale_rows if r["element"] == "fire" and ((r["rank_R"] == 10 and r["level_L"] == 1) or (r["rank_R"] == 1 and r["level_L"] == 3))],
}

def write_csv(name: str, rows: list[dict]) -> None:
    with (HERE / name).open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=list(rows[0].keys()))
        w.writeheader()
        w.writerows(rows)

write_csv("grafts.csv", graft_rows)
write_csv("forms.csv", form_rows)
write_csv("pairs.csv", pair_rows)
write_csv("level_scaling.csv", scale_rows)
(HERE / "results.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")

print("stats:", json.dumps(summary["stats"]))
print("grafts top:", [(r["id"], r["added_dps_k2"], r["added_ratio_to_base_k2"]) for r in g_sorted[:6]])
print("grafts bottom:", [(r["id"], r["added_dps_k2"]) for r in g_sorted[-5:]])
print("forms:", [(r["form"], r["slime"], r["added_dps_k2"], r["added_ratio_to_base_k2"]) for r in f_sorted])
print("pairs top:", [(r["slime"], r["result_a"], r["result_b"], r["added_dps_k2"], r["added_ratio_to_base_k2"], r["added_dps_k2_damped_70"]) for r in pairs_k2[:8]])
print("pairs damped top:", [(r["slime"], r["result_a"], r["result_b"], r["added_dps_k2_damped_70"]) for r in pairs_damped[:5]])
print("wrote grafts.csv, forms.csv, pairs.csv, level_scaling.csv, results.json")
