"""Validates the proposed element matrix and writes data/combinations.csv.

Usage: python validate_matrix.py
No game code is touched; pure research artifact.

Checks:
  1. 6x6 = 36 directed cells, each declared exactly once
  2. kind counts: 18 grafts + 12 tier-1 forms + 6 diagonal affinities
  3. backward compatibility: every legacy rule from assets/content/synergies.json
     keeps the same effect in the same (slime, flower) cell
  4. tier-2 / tier-3 definitions reference known base elements and known forms
  5. all numeric effect params are within declared design ranges
  6. writes combinations.csv and prints reproducible combinatorics / baseline DPS
"""
import csv
import json
import math
import pathlib
import sys

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]
elements = json.loads((HERE / "elements.json").read_text(encoding="utf-8"))
recipes = json.loads((HERE / "recipes.json").read_text(encoding="utf-8"))
legacy = json.loads((ROOT / "assets" / "content" / "synergies.json").read_text(encoding="utf-8"))

base = [e["id"] for e in elements["baseElements"]]
base_by_id = {e["id"]: e for e in elements["baseElements"]}
forms = {f["id"]: f for f in elements["forms"]}
tier2 = {t["id"]: t for t in elements["tier2Candidates"]}
tier3 = {t["id"]: t for t in elements["tier3Candidates"]}
errors = []

EFFECT_RU = {
    "ignite": "Поджог", "chain": "Цепь", "critical": "Критический удар",
    "explosion": "Взрыв", "vampirism": "Исцеление", "gold_vein": "Золотая жила",
}
AFFINITY_RU = {
    "fire": "Чистое пламя", "water": "Чистый поток", "nature": "Чистая природа",
    "electric": "Чистая молния", "light": "Чистый свет", "dark": "Чистая тьма",
}

# --- 1. matrix coverage -------------------------------------------------
cells = {}


def put(slime, flower, rec):
    key = (slime, flower)
    if key in cells:
        errors.append(f"duplicate cell {slime}+{flower} ({cells[key]['id']} and {rec['id']})")
    cells[key] = rec


for g in recipes["grafts"]:
    put(g["slime"], g["flower"], {
        "id": g["id"], "kind": "graft", "effect": g["effect"], "priority": g["priority"],
        "nameRu": EFFECT_RU.get(g["effect"], g["effect"]), "nameEn": g["effect"], "tier": 0,
    })
for f in recipes["forms"]:
    if f["element"] not in forms:
        errors.append(f"form {f['id']}: unknown element {f['element']}")
        continue
    el = forms[f["element"]]
    put(f["slime"], f["flower"], {
        "id": f["id"], "kind": "form", "effect": f["element"], "priority": f["priority"],
        "nameRu": el["nameRu"], "nameEn": el["nameEn"], "tier": 1,
    })
for s in base:
    put(s, s, {
        "id": f"{s}_{s}_resonance", "kind": "affinity", "effect": "pure_resonance", "priority": 0,
        "nameRu": "Чистый резонанс: " + AFFINITY_RU[s], "nameEn": "Pure resonance", "tier": 0,
    })

for s in base:
    for fl in base:
        if (s, fl) not in cells:
            errors.append(f"undeclared cell {s}+{fl}")

counts = {}
for c in cells.values():
    counts[c["kind"]] = counts.get(c["kind"], 0) + 1
expected = {"graft": 18, "form": 12, "affinity": 6}
if counts != expected:
    errors.append(f"kind counts {counts} != {expected}")

# --- 2. backward compatibility with the live catalog --------------------
legacy_rows = []
for rule in legacy["rules"]:
    slime = rule["slime"].removesuffix("_slime")
    flower = rule["flower"].removesuffix("_flower")
    cell = cells.get((slime, flower))
    ok = cell is not None and cell["kind"] == "graft" and cell["effect"] == rule["effectId"]
    legacy_rows.append({
        "id": rule["id"], "cell": f"{slime}+{flower}", "effect": rule["effectId"],
        "matrix_cell": cell["id"] if cell else None, "preserved": ok,
    })
    if not ok:
        errors.append(f"legacy rule {rule['id']} ({slime}+{flower}) not preserved as {rule['effectId']}")
    # existing effect params must match the matrix graft params exactly
    for g in recipes["grafts"]:
        if g["id"] == rule["id"]:
            for k, v in rule["params"].items():
                if g["params"].get(k) != v:
                    errors.append(f"legacy param {rule['id']}.{k}={v} != matrix {g['params'].get(k)}")

# --- 3. tier-2 / tier-3 references --------------------------------------
# A tier-2 candidate is born from one base slime + two distinct flowers. Its `parents`
# must list the recipe IDs of the two tier-1 outcomes that the same slime produces
# with those two flowers (a graft or a form).
recipe_by_id = {g["id"]: g for g in recipes["grafts"]}
recipe_by_id.update({f["id"]: f for f in recipes["forms"]})
for t in recipes["tier2"]:
    if t["slime"] not in base:
        errors.append(f"tier2 {t['id']}: unknown slime {t['slime']}")
    if len(set(t["flowers"])) != 2 or any(fl not in base for fl in t["flowers"]):
        errors.append(f"tier2 {t['id']}: need two distinct base flowers, got {t['flowers']}")
    if t["element"] not in tier2:
        errors.append(f"tier2 {t['id']}: element {t['element']} missing in tier2Candidates")
        continue
    el = tier2[t["element"]]
    if el["slime"] != t["slime"] or sorted(el["flowers"]) != sorted(t["flowers"]):
        errors.append(f"tier2 {t['id']}: element definition slime/flowers mismatch")
    parents = el.get("parents", [])
    covered_flowers = []
    for pid in parents:
        p = recipe_by_id.get(pid)
        if p is None:
            errors.append(f"tier2 {t['id']}: parent {pid} is not a tier-1 recipe id")
            continue
        if p["slime"] != t["slime"] or p["flower"] not in t["flowers"]:
            errors.append(f"tier2 {t['id']}: parent {pid} uses {p['slime']}+{p['flower']}, outside target cell set")
        covered_flowers.append(p["flower"])
    if sorted(covered_flowers) != sorted(t["flowers"]):
        errors.append(f"tier2 {t['id']}: parents must cover both flowers exactly once, got {covered_flowers}")
for t in elements["tier3Candidates"]:
    if t["parent"] not in tier2:
        errors.append(f"tier3 {t['id']}: parent {t['parent']} not in tier2Candidates")
    if t.get("status") != "EXTENDED_ONLY":
        errors.append(f"tier3 {t['id']}: must be EXTENDED_ONLY")

# --- 4. numeric param ranges (design guardrails) ------------------------
def chk(owner, params, ranges):
    for k, (lo, hi) in ranges.items():
        if k not in params:
            errors.append(f"{owner}: missing param {k}")
            continue
        v = params[k]
        if not isinstance(v, (int, float)) or isinstance(v, bool) or not (lo <= v <= hi):
            errors.append(f"{owner}.{k}={v} outside [{lo}, {hi}]")

for g in recipes["grafts"]:
    eff, p = g["effect"], g["params"]
    owner = f"graft {g['id']}"
    if eff == "ignite":
        chk(owner, p, {"ratio": (0.1, 0.6), "tickInterval": (15, 60), "durationTicks": (30, 150)})
    elif eff == "chain":
        chk(owner, p, {"ratio": (0.2, 0.7), "radius": (1.0, 3.0), "maxTargets": (1, 4)})
    elif eff == "critical":
        chk(owner, p, {"chance": (0.05, 0.5), "multiplier": (1.25, 3.0)})
    elif eff == "explosion":
        chk(owner, p, {"ratio": (0.2, 0.6), "radius": (1.0, 2.5), "maxTargets": (1, 6)})
    elif eff == "vampirism":
        chk(owner, p, {"ratio": (0.05, 0.4), "intervalTicks": (30, 120), "cap": (1, 6)})
    elif eff == "gold_vein":
        chk(owner, p, {"ratio": (0.2, 0.8), "cap": (10, 100)})
    else:
        errors.append(f"{owner}: unknown effect {eff}")

for f in recipes["forms"]:
    if f["params"]:
        for k, v in f["params"].items():
            vals = v if isinstance(v, list) else [v]
            for x in vals:
                if not isinstance(x, (int, float)) or isinstance(x, bool) or x < 0:
                    errors.append(f"form {f['id']}.{k}={x} must be non-negative number")
            if isinstance(v, list) and sorted(v) != v:
                errors.append(f"form {f['id']}.{k}={v} must be ascending")

# --- 5. combinatorics formulas -----------------------------------------
from math import comb
stats = {
    "ordered_slime_flower_pairs": len(base) ** 2,
    "unordered_distinct_pairs": comb(len(base), 2),
    "unordered_pairs_with_repetition": comb(len(base) + 1, 2),
    "slime_plus_two_distinct_flowers": len(base) * comb(len(base), 2),
    "slime_plus_two_flowers_with_repetition": len(base) * comb(len(base) + 1, 2),
    "ordered_two_flower_choices": len(base) ** 3,
    "three_distinct_flowers_per_slime": comb(len(base), 3) * len(base),
    "tier1_forms": len(recipes["forms"]),
    "total_tier1_cells_with_grafts_and_affinity": len(cells),
}

# --- 6. analytic baseline (nominal, no crit/secondary) -----------------
rows = []
for e in elements["baseElements"]:
    nominal_period = 30.0 / e["rate"]
    rounded_period = max(1, round(30.0 / e["rate"]))
    dps = e["damage"] * 30.0 / rounded_period
    flower_cost = 25
    rows.append({
        "element": e["id"], "slime_cost": e["cost"], "flower_cost": flower_cost,
        "damage": e["damage"], "rate": e["rate"],
        "nominal_period": round(nominal_period, 3), "rounded_period": rounded_period,
        "nominal_dps": round(dps, 3), "mana_per_dps_slime_only": round(e["cost"] / dps, 3),
        "combo_cost": e["cost"] + flower_cost,
        "combo_mana_per_dps": round((e["cost"] + flower_cost) / dps, 3),
    })

if errors:
    print("VALIDATION ERRORS:")
    for err in errors:
        print(" -", err)
    sys.exit(1)

out = HERE / "combinations.csv"
with out.open("w", newline="", encoding="utf-8") as fh:
    w = csv.writer(fh)
    w.writerow(["cell_id", "slime", "flower", "kind", "result", "tier", "priority", "evidence_status"])
    for s in base:
        for fl in base:
            c = cells[(s, fl)]
            w.writerow([c["id"], s + "_slime", fl + "_flower", c["kind"], c["effect"], c["tier"], c["priority"], "PROPOSED"])

baseline_out = HERE / "balance_baseline.json"
baseline_out.write_text(json.dumps({"schemaVersion": 1, "status": "HYPOTHESIS",
                                    "assumption": "no crit/secondary, rounded period, 1 target always in range",
                                    "rows": rows}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

print("OK: 36/36 cells declared", counts)
print("legacy preserved:", sum(1 for r in legacy_rows if r["preserved"]), "/", len(legacy_rows))
print("combinatorics:", stats)
print("baseline nominal:", rows)
print("wrote", out.name, "and", baseline_out.name)
