"""Tier-2 candidate sanity check (HYPOTHESIS, D-level analytic estimates).

Usage: python tier2_model.py
Reads ../data/elements.json and ../data/recipes.json, writes tier2.csv / tier2.json.

Question: if a tier-2 form REPLACES the two active tier-1 effects that unlock it,
is the candidate at least as strong as the sum of its two parents?

Scenario: same as balance_model.py (rank 1, level 1, target in range, dense cluster
with k = 2 secondary targets, steady state, averaged procs). Utility is not monetised.

IMPORTANT: several tier-2 parameter sets are not yet complete enough to implement
without guessing. Those assumptions are declared explicitly in `assumptions`.
"""
from __future__ import annotations

import csv
import json
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
DATA = HERE.parent / "data"
elements = json.loads((DATA / "elements.json").read_text(encoding="utf-8"))
recipes = json.loads((DATA / "recipes.json").read_text(encoding="utf-8"))
SLIMES = {e["id"]: e for e in elements["baseElements"]}
T2 = {t["id"]: t for t in elements["tier2Candidates"]}
K = 2
FORMS = {f["element"]: f for f in recipes["forms"]}


def period(slime: str) -> int:
    return max(1, round(30.0 / SLIMES[slime]["rate"]))


def aps(slime: str) -> float:
    return 30.0 / period(slime)


def ev(form: str, slime: str) -> tuple[float, list[str]]:
    """Added DPS of the fused tier-2 form itself, or 0 for utility-only forms."""
    D, a = SLIMES[slime]["damage"], aps(slime)
    t = next(x for x in recipes["tier2"] if x["element"] == form)
    p = t["params"]
    notes: list[str] = []
    if form == "thundercloud":
        notes.append("ASSUMPTION splashTargets=2 (param missing in recipes.json)")
        splash = p["splashRatio"] * D * min(K, 2)
        chain = p["chainRatio"] * D * min(K, p["chainTargets"]) / p["everyNth"]
        return (splash + chain) * a, notes
    if form == "aurora":
        ratios = p["bounceRatios"][: min(K, p["maxBounces"])]
        notes.append("ASSUMPTION bounce i uses bounceRatios[i]; no return hit")
        return sum(ratios) * D * a, notes
    if form == "supernova":
        cycle = p["maxCharges"] + 1
        return ((p["primaryRatio"] - 1.0) * D + p["splashRatio"] * D * min(K, p["maxSecondary"])) / cycle * a, notes
    if form == "smog":
        notes.append("ASSUMPTION splashTargets=2 (param missing in recipes.json)")
        splash = p["splashRatio"] * D * min(K, 2)
        mark = p["markBonus"] * D  # steady-state self mark on primary
        return (splash + mark) * a, notes
    if form in ("tree_of_life", "mire"):
        return 0.0, notes + ["utility/control only; not monetised"]
    raise ValueError(form)


def parent_added_dps(slime: str, element: str) -> tuple[list[str], float]:
    """Sum of the two parent recipes' added DPS at k=2 (same formulas as balance_model.py)."""
    out, total = [], 0.0
    D, a = SLIMES[slime]["damage"], aps(slime)
    cand = next(c for c in elements["tier2Candidates"] if c["id"] == element)
    for pid in cand["parents"]:
        g = next((x for x in recipes["grafts"] if x["id"] == pid), None)
        f = next((x for x in recipes["forms"] if x["id"] == pid), None)
        if g is not None:
            p, eff = g["params"], g["effect"]
            if eff == "ignite":
                val = p["ratio"] * D * a
            elif eff in ("chain", "explosion"):
                val = p["ratio"] * D * min(K, p["maxTargets"]) * a
            elif eff == "critical":
                val = p["chance"] * (p["multiplier"] - 1.0) * D * a
            else:
                val = 0.0  # vampirism / gold_vein: utility, no direct DPS
            out.append(g["id"])
            total += val
        elif f is not None:
            p, form = f["params"], f["element"]
            if form == "steam":
                val = p["splashRatio"] * D * min(K, p["maxTargets"]) * a
            elif form == "ash":
                val = p["markBonus"] * D * a
            elif form == "prism":
                bounces = min(K, p["maxBounces"])
                val = (p["bounceRatio"] * D * bounces + (p["returnRatio"] * D if bounces else 0.0)) * a
            elif form == "wildfire":
                val = (p["burnRatio"] * D + p["spreadRatio"] * D * min(K, p["spreadTargets"])) * a
            elif form == "spore":
                val = (p["burstRatio"] * D + p["splashRatio"] * D * min(K, p["maxSplashTargets"])) / p["maxStacks"] * a
            elif form == "storm":
                val = p["strikeRatio"] * D * min(1 + K, p["maxTargets"]) / p["everyNth"] * a
            elif form == "plasma":
                val = p["pierceRatio"] * D * min(K, p["maxTargets"]) * a
            elif form == "solar_flare":
                cycle = p["maxCharges"] + 1
                val = ((p["primaryRatio"] - 1.0) * D + p["splashRatio"] * D * min(K, p["maxSecondary"])) / cycle * a
            elif form == "wither":
                val = p["perStackBonus"] * p["maxStacks"] * D * a
            else:
                val = 0.0  # whirlpool / grove / shadow_bind: utility, no direct DPS
            out.append(f["id"])
            total += val
        else:
            raise ValueError(f"parent not found: {pid}")
    return out, total


rows = []
for t in recipes["tier2"]:
    el = T2[t["element"]]
    slime = t["slime"]
    fused, notes = ev(t["element"], slime)
    parents, parent_dps = parent_added_dps(slime, t["element"])
    rows.append({
        "candidate": t["element"],
        "slime": slime,
        "flowers": "+".join(t["flowers"]),
        "parents": "+".join(parents),
        "tier2_added_dps_k2": round(fused, 3),
        "parents_added_dps_k2": round(parent_dps, 3),
        "delta_added_dps": round(fused - parent_dps, 3),
        "tier2_vs_parents": round(fused / parent_dps, 3) if parent_dps > 0 else None,
        "unlock_supply_note": el["parents"][0] + " + " + el["parents"][1],
        "assumptions": "; ".join(notes) if notes else "",
    })

with (HERE / "tier2.csv").open("w", newline="", encoding="utf-8") as fh:
    w = csv.DictWriter(fh, fieldnames=list(rows[0].keys()))
    w.writeheader()
    w.writerows(rows)

out = {
    "schemaVersion": 1,
    "status": "D_HYPOTHESIS_ANALYTIC",
    "model": "tier-2 replaces both active tier-1 effects",
    "k": K,
    "conclusion": "Under fusion-replacement at k=2 all DPS-bearing candidates are weaker than the sum of their parents; tier-2 must be re-balanced or redefined (e.g. evolution overlay) before implementation.",
    "rows": rows,
}
(HERE / "tier2.json").write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")

for r in rows:
    print(r["candidate"], r["tier2_added_dps_k2"], "parents", r["parents_added_dps_k2"], "ratio", r["tier2_vs_parents"])
print("wrote tier2.csv, tier2.json")
