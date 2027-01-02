"""Measure coverage when the player is allowed to swap tactics or reuse them freely.
Run after tools/orders/run.sh, with the path to orders.csv as the only argument.
"""
import csv
import itertools
import json
import sys
from pathlib import Path

def analyze(path):
    with path.open(encoding="utf-8") as file:
        data = list(csv.DictReader(file))
    plans = list(dict.fromkeys(r['plan'] for r in data))
    profiles = list(dict.fromkeys(r['profile'] for r in data))
    seeds = {}
    wards = set()
    for r in data:
        seeds.setdefault(r['road'], r['seed'])
        if r['ward'] != 'NORMAL':
            wards.add((r['road'], r['side']))
    checked = {}
    for p in profiles:
        rows = [r for r in data if r['profile'] == p and r['extra'] == '0'
                and r['seed'] == seeds[r['road']]
                and (r['ward'] != 'NORMAL' or (r['road'], r['side']) not in wards)]
        group = {(r['road'], r['side'], r['plan']): r for r in rows}
        assert len(group) == len(rows) == len(seeds) * 2 * len(plans)
        checked[p] = {}
        for clean in (False, True):
            ok = {k for k,r in group.items() if r['win'] == '1' and (not clean or r['leaks'] == '0')}
            def covers(road, x, y):
                return (road, 'A', x) in ok and (road, 'B', y) in ok
            fixed = [(x,y) for x,y in itertools.product(plans, repeat=2)
                     if all(covers(road, x, y) for road in seeds)]
            pairs = list(itertools.combinations_with_replacement(plans, 2))
            swap = [(x,y) for x,y in pairs
                    if all(covers(road, x, y) or covers(road, y, x) for road in seeds)]
            flexible = [(x,y) for x,y in pairs
                        if all((road, side, x) in ok or (road, side, y) in ok
                               for road in seeds for side in 'AB')]
            checked[p]['clean' if clean else 'win'] = dict(
                fixedOf=len(plans)**2, fixed=len(fixed), unorderedOf=len(pairs),
                swap=len(swap), freely=len(flexible), examples=swap[:3])
    return checked

if __name__ == '__main__':
    print(json.dumps(analyze(Path(sys.argv[1])), indent=2))
