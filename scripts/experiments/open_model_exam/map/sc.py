import json,statistics as st
o={l.split('\t')[0]:l.rstrip('\n').split('\t')[1:] for l in open('out.tsv',encoding='utf-8')}
ok={};T=[]
for l in open('set.tsv',encoding='utf-8'):
    i,t,g=l.rstrip('\n').split('\t')
    if i not in o: continue
    T.append(float(o[i][0])); p=json.loads(o[i][1]); bad=[]
    for f in g.split():
        k,v=f.split('='); x=str(p[k]).lower()
        if k in('name','item'): good=v.lower() in x
        elif k=='when': good=v in x or v.replace('_',' ') in x
        else: good=x in v.lower().split('|')
        if not good: bad.append(f'{k}:{x}≠{v}')
    ok.setdefault(i[0],[]).append(not bad)
    if bad: print(i,t,'|',' ; '.join(bad),'|',o[i][1][:200])
print({k:f'{sum(v)}/{len(v)}' for k,v in ok.items()},sum(map(sum,ok.values())),sum(map(len,ok.values())),'median s',st.median(T))
