"""Builds SOURCES.csv from the fetch log + manifest + a declared usage map.

Usage: python tools/build_sources_csv.py
Run after tools/fetch_sources.py. Every row in SOURCES.csv corresponds to a URL that was
actually requested on 2026-12-21 and answered HTTP 200 (see sources/fetch-log.json).
Evidence levels: A = primary/official, B = reputable secondary (Wikipedia), C = community
wiki/guide, D = own analytics (not in this CSV; see research/synergies/balance and docs).
"""
from __future__ import annotations

import csv
import json
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
BASE = HERE.parent
manifest = json.loads((HERE / "sources_manifest.json").read_text(encoding="utf-8"))
log = json.loads((BASE / "sources" / "fetch-log.json").read_text(encoding="utf-8"))
by_id = {e["id"]: e for e in log["requests"]}
man = {s["id"]: s for s in manifest["sources"]}

# Sources cited in DEEP-SYSTEMS.md in addition to GAMES.md
DEEP = {
    "S101", "S102", "S103", "S104", "S105", "S106", "S107", "S108", "S109", "S110",
    "S112", "S115", "S116", "S117", "S118", "S119", "S120", "S121", "S123", "S124",
    "S126", "S127", "S130", "S131", "S132", "S133", "S134", "S138", "S141", "S142",
    "S144", "S145", "S146", "S147", "S151",
}
UNUSABLE = {"S140"}  # Fandom returned a shell page "We couldn't find an English wiki at this URL"
WEAK_OK = {"S111", "S122", "S125", "S128", "S129", "S135", "S136", "S137", "S139", "S143"}

rows = []
for sid in sorted(by_id, key=lambda x: (x[0], int(x[1:]))):
    e = by_id[sid]
    s = man[sid]
    if sid in UNUSABLE:
        quality = "unusable"
        used = "RESEARCH-PROGRESS.md (not used as evidence)"
    elif e["source_type"] == "wikipedia":
        quality = "summary (intro only)"
        used = "GAMES.md"
    elif sid in WEAK_OK:
        quality = "weak extract"
        used = "GAMES.md" + ("; deep dive" if False else "")
    else:
        quality = "extract ok"
        used = "GAMES.md"
    if sid in DEEP and sid not in UNUSABLE:
        used = "GAMES.md; DEEP-SYSTEMS.md" + ("; games/MAGICA_IO.md" if sid in {"S133", "S134"} else "")
    if e["status"] != "ok":
        quality = "fetch failed"
    rows.append({
        "id": sid,
        "evidence": s["evidence"],
        "source_type": e["source_type"],
        "title": e["title"],
        "topic": s["topic"],
        "url": e["url"],
        "http_status": e["http_status"],
        "fetched_at_utc": e["fetched_at"],
        "sha256_16": e["sha256"],
        "bytes": e["bytes"],
        "extract_chars": e["extract_chars"],
        "extract_file": e["extract_file"],
        "quality": quality,
        "used_in": used,
        "supports": {
            "A": "Первичное описание от разработчика/издателя/площадки",
            "B": "Обзорные сведения (энциклопедия, вторичный источник)",
            "C": "Детали механик из поддерживаемой сообществом вики (зависит от патча)",
        }.get(s["evidence"], ""),
    })

out = BASE / "SOURCES.csv"
with out.open("w", newline="", encoding="utf-8") as fh:
    w = csv.DictWriter(fh, fieldnames=list(rows[0].keys()))
    w.writeheader()
    w.writerows(rows)

from collections import Counter
print("rows:", len(rows))
print("evidence:", dict(Counter(r["evidence"] for r in rows)))
print("type:", dict(Counter(r["source_type"] for r in rows)))
print("quality:", dict(Counter(r["quality"] for r in rows)))
print("http:", dict(Counter(r["http_status"] for r in rows)))
print("wrote", out.name)
