import json
w=lambda v:'rows' if v in('who','which','list') else v
H=['door','about','want','pick','side','not','when']
def ok(a,g):
  need=['door']+(['about','want','pick','side','not'] if 'book' in g['door'] and a['door']=='book' else ['side'] if 'do' in g['door'] and a['door']=='do' else [])
  bad=[h for h in need if w(a[h]) not in [w(v) for v in g[h]]]
  return not bad,'side' in bad and {a['side'],g['side'][0]}=={'in','out'}
def load(e):
  G={l.split('\t')[0]:(l.split('\t')[2],dict(zip(H,[v.strip().split('|') for v in l.rstrip('\n').split('\t')[3:10]]))) for l in open(f'/home/claude/exam_sealed/{e}.tsv',encoding='utf-8')}
  return [(json.loads(l.split('\t')[1]),*G[l.split('\t')[0]]) for l in open(f'm3.{e}.tsv',encoding='utf-8')]
D={'dev':load('exam')+load('exam2'),'exam3':load('exam3')}
for n,S in D.items():
  for t in(0,.4,.5,.6,.7,.8,.85,.9,.95):
    A=[ok(a,g) for a,_,g in S if a['sure']>=t]; print(n,t,f'answered {len(A)}/{len(S)} right {sum(x for x,_ in A)/len(A):.1%} wrong {sum(not x for x,_ in A)} side {sum(y for _,y in A)}')
a=D['exam3'][0][0]; print(a['top'][:2])
def top(k):
  return sum(any(ok(z,g)[0] for z in [a]+[dict(zip(H,t[0] if isinstance(t[0],list) else t)) if isinstance(t,list) else t for t in a['top'][:k]]) for a,_,g in D['exam3'])
try: print('right in top',{k:top(k) for k in(1,2,3)})
except Exception as e: print('top',e)
for a,s,g in D['exam3']:
  o,y=ok(a,g)
  if y or(not o and a['sure']>=.8): print('SIDE' if y else '',a['sure'],s,'|',*[f"{h}:{a[h]}!={'/'.join(g[h])}" for h in H[:6] if a[h] not in g[h]])
