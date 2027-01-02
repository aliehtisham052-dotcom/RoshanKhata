# the app remembers the last meaning; the model only has to move what changed. No training: the earlier meaning's odds are added to the new ones with a weight
import sys; from eval5 import *; torch.set_num_threads(1)
net=build(); net.load_state_dict(torch.load(sys.argv[1]),strict=False); net.eval(); KS=list(CARD); cm=cmat(net,KS); T=rd('/home/claude/exam_sealed/exam4_d.tsv')
def lp(items):
    o=[]
    with torch.no_grad():
        for i in range(0,len(items),40):
            h=net.pool([ids(*z) for z in items[i:i+40]]); q,a,t=net.heads(h); o+=[([x[j].log_softmax(0).numpy() for x in q],a[j].softmax(0).numpy(),(net.qv(h[j:j+1])@cm.T)[0].numpy()) for j in range(len(h))]
    return o
now=lp([(p[4],p[2],p[3],p[5] if p[5] in ROLE else '') for p in T]); prev=lp([(p[2] or p[3],) for p in T]); bot=lp([(p[3] or p[2],) for p in T])
def score(b,which='prev',idx=None,acts=('change','no_but','more','again','yes'),verb=False):
    n=0; c=Co.Counter()
    for i,p in enumerate(T):
        if idx is not None and i%2!=idx: continue
        q,a,cs=now[i]; act=ACT[int(a.argmax())]; g=[x.split('|') for x in p[8:15]]; card=[x for x in p[15].split('|') if x] if len(p)>15 else []; ga=p[6].split('|')
        B=b.get(act,0); src=bot[i] if act in('yes','pick') else prev[i]
        Q=[x+B*y for x,y in zip(q,src[0])] if B else q
        d,u,top=decode(Q); o=np.argsort(-(cs+(.3*B*src[2] if act in('more','again','yes') else 0))); aa=dict(**d,top=top,cards={dr:[KS[k] for k in o if CARD[KS[k]]['door']==dr][:3] for dr in('help','term','talk','outside')})
        ok=act in ga and (ga[0] in('no','stop') or mean_right(aa,g,card)[0]); n+=ok; c[ga[0]]+=ok
    return (n,dict(c)) if verb else n
print('as it was',score({},verb=True))
grid=(0,.15,.3,.5,.8,1.2,2,4)
def tune(idx):
    b={}
    for act in('change','no_but','more','again','yes','pick'):
        b[act]=max(grid,key=lambda v:(score({**b,act:v},idx=idx),-v))
    return b
b0,b1=tune(0),tune(1); print('weights',b0,b1); print('honest: each half scored with the weight found on the other',score(b0,idx=1)+score(b1,idx=0),'of',len(T)); print('both halves together (flattering)',score(tune(None),verb=True))
