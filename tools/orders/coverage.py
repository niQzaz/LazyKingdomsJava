"""Build ordered-pair coverage from actual plans and roads. Keep wins distinct from zero leaks."""
import csv, itertools, json, statistics, sys
from pathlib import Path

src=Path(sys.argv[1])
with src.open(encoding="utf-8") as f:
    data=list(csv.DictReader(f))
roads=list(dict.fromkeys(r['road'] for r in data))
plans=list(dict.fromkeys(r['plan'] for r in data))
original=list(dict.fromkeys(r['plan'] for r in data if r['original']=='true'))
common={r['plan'] for r in data if r['common']=='true'}
seed={road:next(r['seed'] for r in data if r['road']==road) for road in roads}
profiles=list(dict.fromkeys(r['profile'] for r in data))
wards={(r['road'],r['side']) for r in data if r['ward']!='NORMAL'}
def live(r):
    return r['ward']!='NORMAL' or (r['road'],r['side']) not in wards

def solve(rows,mode):
    groups={}
    for r in rows:
        k=(r['road'],r['seed'],r['side'])
        assert r['plan'] not in groups.setdefault(k,{})
        groups[k][r['plan']]=r
    assert groups and all(set(bucket)==set(plans) for bucket in groups.values())
    pairs=list(dict.fromkeys((k[0],k[1]) for k in groups))
    assert len(pairs)*2==len(groups)
    def good(r):
        return r['win']=='1' and (mode=='win' or r['leaks']=='0')
    passes={k:{p for p,r in g.items() if good(r)} for k,g in groups.items()}
    def summary(order):
        matrix=[[sum(x in passes[a,b,'A'] and y in passes[a,b,'B'] for a,b in pairs)
            for y in order] for x in order]
        best=max(map(max,matrix))
        leaders=[[x,y] for i,x in enumerate(order) for j,y in enumerate(order) if matrix[i][j]==best]
        return dict(n=len(order)**2,best=best,leaders=leaders,full=len(leaders) if best==len(pairs) else 0,
            same=[x for i,x in enumerate(order) if matrix[i][i]==len(pairs)],matrix=matrix)
    return dict(roads=len(pairs),commonCounts={':'.join(k):len(g&common) for k,g in passes.items()},
            original=summary(original),expanded=summary(plans))
result=dict(plans=plans,original=original,common=sorted(common),seeds=seed,runs=len(data),series={},sides=[])
for profile in profiles:
    public=[r for r in data if r['profile']==profile and r['extra']=='0' and r['seed']==seed[r['road']]]
    cases={'client':[r for r in public if live(r)]}
    if any(not live(r) for r in public):cases['ordinary']=[r for r in public if r['ward']=='NORMAL']
    for extra,cond in [('minus5',lambda r:r['extra']=='-5'),('holdout',lambda r:r['seed']!=seed[r['road']])]:
        group=[r for r in data if r['profile']==profile and live(r) and cond(r)]
        if group:cases[extra]=group
    for name,rows in cases.items():
        key=profile+'_'+name
        result['series'][key]={m:solve(rows,m) for m in ['win','clean']}
        for road,side in itertools.product(roads,'AB'):
            block=[r for r in rows if r['road']==road and r['side']==side]
            won=[r for r in block if r['win']=='1']
            clean=[r for r in won if r['leaks']=='0']
            def spread(r,k,div=1):
                vals=[int(row[k])/div for row in r]
                return [round(f(vals),2) for f in (min,statistics.median,max)] if vals else []
            result['sides'].append(dict(series=key,road=road,side=side,n=len(block),wins=len(won),clean=len(clean),
                    basicClean=sum(r['plan'] in common for r in clean),secondsWin=spread(won,'ticks',30),
                    spent=spread(block,'spent'),leaks=spread(block,'leaks'),solutions=[r['plan'] for r in clean] if name!='holdout' else []))
        c=result['series'][key]['clean']
        w=result['series'][key]['win']['expanded']
        print(key,'clean best',c['expanded']['best'],'/',c['roads'],'basic min',min(c['commonCounts'].values()),
              'win best',w['best'],'full pairs',w['full'],'same',w['same'])
for p in profiles:
    case=result['series'][p+'_client']['clean']
    assert min(case['commonCounts'].values())>=2, p
    assert case['expanded']['best']<case['roads'],p
with src.with_name('coverage.json').open('w',encoding='utf-8') as out:
    json.dump(result,out,ensure_ascii=False,separators=(',',':'))
