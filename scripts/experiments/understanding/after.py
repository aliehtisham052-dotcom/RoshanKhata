import json
w=lambda v:'rows' if v in('who','which','list') else v
SIDE=dict(sale='in',purchase='out',expense='out',profit='none',cash='none',price='none',expiry='none',stock='none',order='none',scheme='none') # FIELDS.md's own rule, written before any exam
SIDE['return']='none'
def run(e,o,derive):
    R=[]
    A={l.split('\t')[0]:json.loads(l.split('\t')[1]) for l in open(o)}
    for l in open('/home/claude/exam_sealed/'+e,encoding='utf-8'):
        x=l.rstrip('\n').split('\t'); g=dict(zip('door about want pick side not'.split(),[v.strip().split('|') for v in x[3:9]])); a=dict(A[x[0]])
        if derive and a['door']=='book' and a['about'] in SIDE: a['side']=SIDE[a['about']]
        need=['door']+(['about','want','pick','side','not'] if 'book' in g['door'] and a['door']=='book' else ['side'] if 'do' in g['door'] and a['door']=='do' else [])
        bad=[h for h in need if w(a[h]) not in map(w,g[h])]
        R.append((a['sure'],not bad,'side' in bad and {a['side'],g['side'][0]}=={'in','out'},a['door'],'about' in bad))
    return R
for d in (0,1):
    for e,o in(('exam.tsv','m2.exam.tsv'),('exam2.tsv','m2.exam2.tsv')):
        R=run(e,o,d); print('side by rule' if d else 'as is',e,'right',sum(r[1] for r in R),'money side',sum(r[2] for r in R),'of them do',sum(r[2] and r[3]=='do' for r in R),'with right subject',sum(r[2] and not r[4] for r in R))
for t in (.5,.6,.7,.8,.85,.9):
    print(t,[ (e,len(S),round(100*sum(r[1] for r in S)/len(S),1),'money',sum(r[2] for r in S)) for e,o in(('old','m2.exam.tsv'),('new','m2.exam2.tsv')) for S in [[r for r in run('exam.tsv' if e=='old' else 'exam2.tsv',o,1) if r[0]>=t]]])
