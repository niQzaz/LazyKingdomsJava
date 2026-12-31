"""Audit pairs from tools/replay/analyze.py. No simulation or change to the client."""
import csv, itertools, json, sys
from pathlib import Path
src = Path(sys.argv[1])
plans = "FIRE BURN CHAIN CONTROL MIX MERGE SAVE DUAL PRISM_ONLY".split()
with src.open(encoding="utf-8") as f:
    rows = list(csv.DictReader(f))
assert len(rows) == len({row["code"] for row in rows}) == 64
for r in rows:
    for s in ("rush","siege"):
        r[s] = r[s].split("|") if r[s] else []
        assert set(r[s]) <= set(plans)
    a,b = r["rush"],r["siege"]
    assert (r["twoEach"]=="1") == (min(len(a),len(b))>=2 and not set(a).intersection(b))
def coverage(group):
    return [[sum(x in r["rush"] and y in r["siege"] for r in group) for y in plans] for x in plans]
selected = [r for r in rows if r["twoEach"]=="1"]
def stats(group):
    matrix=coverage(group)
    best=max(map(max,matrix))
    return dict(n=len(group),best=best,leaders=[[p,q] for i,p in enumerate(plans)
        for j,q in enumerate(plans) if matrix[i][j]==best],matrix=matrix)
out=dict(order=plans,all=stats(rows),selected=stats(selected),selectedCodes=[r["code"] for r in selected])
print(json.dumps(out,indent=2))
