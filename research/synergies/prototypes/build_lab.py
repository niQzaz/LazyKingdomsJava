"""Builds the self-contained prototypes/elemental-lab.html from template + data.

Usage: python prototypes/build_lab.py
Inputs: ../data/elements.json, ../data/synergies-v2.proposal.json,
        ../balance/results.json, ../balance/tier2.json, lab-template.html, lab-core.js
Output: elemental-lab.html (no network, no external assets).
"""
from __future__ import annotations

import json
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
BASE = HERE.parent
DATA = BASE / "data"
BAL = BASE / "balance"

elements = json.loads((DATA / "elements.json").read_text(encoding="utf-8"))
proposal = json.loads((DATA / "synergies-v2.proposal.json").read_text(encoding="utf-8"))
results = json.loads((BAL / "results.json").read_text(encoding="utf-8"))
tier2 = json.loads((BAL / "tier2.json").read_text(encoding="utf-8"))
template = (HERE / "lab-template.html").read_text(encoding="utf-8")
core = (HERE / "lab-core.js").read_text(encoding="utf-8")

added = {}
for key in ("graft_ranking_k2", "form_ranking_k2"):
    for row in results[key]:
        added[row["id"]] = row["added_dps_k2"]

data = {
    "base": elements["baseElements"],
    "forms": elements["forms"],
    "affinities": elements["affinities"],
    "tier2": elements["tier2Candidates"],
    "tier3": elements["tier3Candidates"],
    "effects": proposal["effects"],
    "rules": proposal["rules"],
    "grid": {"cols": 8, "rows": 4},
    "maxMana": 140,
    "flowerCost": 25,
    "addedDps": added,
    "balance": {
        "scenario": results["scenario"],
        "stats": results["stats"],
        "grafts": results["graft_ranking_k2"],
        "forms": results["form_ranking_k2"],
        "pairsTop": results["top_pairs_k2"],
        "pairsDamped": results["top_pairs_damped_70"],
        "pairsBottom": results["bottom_pairs_k2"],
        "levelR1": results["level_scaling_R1"],
        "tier2": tier2["rows"],
    },
}

payload = "const LAB_DATA = " + json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/") + ";\n" + core + "\n"
if template.count("/*__LAB_PAYLOAD__*/") != 1:
    raise SystemExit("template marker /*__LAB_PAYLOAD__*/ must occur exactly once")
html = template.replace("/*__LAB_PAYLOAD__*/", payload)
out = HERE / "elemental-lab.html"
out.write_text(html, encoding="utf-8", newline="\n")
print("wrote", out.name, len(html.encode("utf-8")), "bytes; rules", len(data["rules"]), "addedDps entries", len(added))
