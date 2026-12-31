"""Aggregate recorded outcomes. No simulation logic or player data."""
import collections as co
import csv
import statistics as stat
import sys
from pathlib import Path

root = Path(sys.argv[1])
def read(name):
    with (root / (name + '.csv')).open(encoding='utf-8') as f:
        return [{k:int(v) if v.lstrip('-').isdigit() else v for k,v in row.items()}
                for row in csv.DictReader(f)]

def groups(data, *cols):
    result = co.defaultdict(list)
    for row in data:
        result[tuple(row[c] for c in cols)].append(row)
    return result

def write(name, fields, data):
    with (root/(name+'.csv')).open('w', newline='',encoding='utf-8') as f:
        out = csv.writer(f)
        out.writerow(fields.split())
        out.writerows(data)

def summary(rows):
    hp = [r['hp'] for r in rows]
    return [len(rows),sum(r['win'] for r in rows),sum(r['leaks']==0 for r in rows),
            round(stat.mean(hp),3),stat.median(hp),min(hp),max(hp),
            round(stat.mean(r['spent'] for r in rows),2),
            round(stat.mean(r['buys'] for r in rows),2),
            round(stat.median(r['ticks'] for r in rows)/30,2)]

matrix, modes, top = read('matrix'),read('modes'),read('max')
regular = [r for r in matrix if r['extra']==0]
challenge = [r for r in modes if r['mode']=='challenge']
garden = [r for r in modes if r['mode']=='endless']
trials = read('trials')+read('siege')+read('siege25')+read('rush25')
plans = list(dict.fromkeys(r['plan'] for r in matrix))
assert len(plans)==9 and len(matrix)==10368 and len(modes)==1314 and len(top)==1296 and len(trials)==3456
for mode in (matrix, modes, top, trials):
    for group in groups(mode,'mode','era','map','seed','extra','rank').values():
        assert sorted(r['plan'] for r in group)==sorted(plans)
        assert all((r['hp']>0)==bool(r['win'])==(r['fatalTypeEntryWave']=='-') for r in group)

table = groups(matrix+top,'era','map','rank','extra','plan')
assert len(table)==(72*2+18)*9 and all(len(g)==8 for g in table.values())
fields = 'n wins perfect meanHP medianHP minHP maxHP meanSpent meanBuyWaves medianSeconds'
write('by-map','era map rank extra plan '+fields,[list(k)+summary(g) for k,g in sorted(table.items())])
write('totals','mode rank extra plan '+fields,
      [list(k)+summary(g) for k,g in sorted(groups(matrix+top+modes+trials,'mode','rank','extra','plan').items())])
decisions = []
for k,g in sorted(groups(regular,'era','map','seed').items()):
    best = [r['plan'] for r in g if r['hp']==max(x['hp'] for x in g)]
    decisions.append([*k,max(r['hp'] for r in g),len(best),'|'.join(best)])
write('ties','era map seed bestHP tied leaders',decisions)
print('ties incl all lost',sum(r[4]>1 for r in decisions),'all lost',sum(r[3]==0 for r in decisions))
print('same funds', {p:summary([r for r in regular if r['plan']==p])[:3] for p in plans})
print('losses',co.Counter(r['fatalTypeEntryWave'].split('/')[0] for r in regular if not r['win']))
print('challenge',[(n,summary([r for r in challenge if r['rank']==n])[:3]) for n in (1,5)])
print('endless',summary(garden)[:3],sum(r['cleared']>=25 for r in garden))
for n in (5,20,25,30,35):
    g=[r for r in read('endless') if r['wave']==n]
    print('wave', n,len(g),round(stat.median(r['ticks'] for r in g)/30,2),'seconds',sum(r['spent']==0 for r in g),'idle purchase slots')
pairs=[]
for (code,),g in sorted(groups([r for r in trials if r['extra']==25],'seed').items()):
    a,b=([r['plan'] for r in g if r['mode']==m and r['leaks']==0] for m in ['RUSH','SIEGE'])
    verdict='gap' if not a or not b else 'shared' if set(a)&set(b) else 'switch'
    pairs.append([code,'|'.join(a),'|'.join(b),verdict,int(verdict=='switch' and min(len(a),len(b))>=2)])
write('pairs','code rush siege result twoEach',pairs)
print('prototype',co.Counter(x[3] for x in pairs),sum(x[4] for x in pairs),'switch with 2+ each')
journeys=[]; special=[]
for i in range(1,6):
    suffix='' if i==1 else str(i)
    prefix='' if i==1 else 'repeats/'
    j = read(prefix+'journey'+suffix)
    sp = read(prefix+'special'+suffix)
    assert len(sp)==3 and sp[-1]['cleared']>=25 and all(r['hp']>0 for r in sp)
    assert {(r['cycle'],r['map']) for r in j if r['win']}=={(e,m) for e in range(1,7) for m in range(1,19)}
    assert len((root/(prefix+'journey'+suffix+'.log')).read_text().splitlines())==6
    journeys+=j; special+=sp
print('campaign',len(journeys),co.Counter(r['plan'] for r in journeys),sum(1-r['win'] for r in journeys),'defeats')
threshold=read('threshold')
assert len(threshold)==64
print('threshold', {k:sum(r['win'] for r in g) for k,g in groups(threshold,'rank','plan').items()})
print('battles',sum(map(len,[matrix,top,modes,trials,journeys,special,threshold])))
