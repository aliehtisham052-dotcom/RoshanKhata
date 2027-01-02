from eval5 import *
J=json.load(open('real.pt.exam4.json')); D='/home/claude/exam_sealed/'; S=rd(D+'exam4_s.tsv'); T=rd(D+'exam4_d.tsv'); f=Co.Counter(); one=Co.Counter(); ex=[]; lat=Co.Counter()
for p,a in zip(S,J):
    a['top']=[tuple(t) for t in a['top']]; g=[x.split('|') for x in p[5:12]]; card=[x for x in p[12].split('|') if x] if len(p)>12 else []; ok=mean_right(a,g,card)[0]; lat[p[1],g[0][0]=='book','n']+=1; lat[p[1],g[0][0]=='book','ok']+=ok
    if ok: continue
    b=[h for h,y in zip(H[:6],g[:6]) if w_(a[h]) not in [w_(z) for z in y]]
    if a['door'] in g[0] and a['door'] not in('book','do'): b=['card']
    elif a['door'] not in g[0]: b=['door']
    f.update(b); one[tuple(b)]+=1; ex.append((p[1],p[2],[a[h] for h in H[:6]],['/'.join(y) for y in g[:6]],card,a['cards'].get(a['door'],'')[:3] if a['cards'] else ''))
print('SINGLES wrong',len(ex),f,one.most_common(14)); print(lat)
for e in ex: print(*e,sep=' | ')
c=Co.Counter()
for p,a in zip(T,J[300:]):
    a['top']=[tuple(t) for t in a['top']]; g=[x.split('|') for x in p[8:15]]; card=[x for x in p[15].split('|') if x] if len(p)>15 else []; act=p[6].split('|'); ok=mean_right(a,g,card)[0] or act[0] in('no','stop')
    if ok and a['act'] in act: continue
    c['act wrong' if a['act'] not in act else 'meaning wrong']+=1
    if not ok: c.update([h for h,y in zip(H[:6],g[:6]) if w_(a[h]) not in [w_(z) for z in y]] or ['card'])
print('TURNS',c)
