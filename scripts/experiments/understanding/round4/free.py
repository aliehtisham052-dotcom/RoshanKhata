# four ways that need no training, measured on the dev sets only (exam 4, exam 3, probe); exam 5 stays shut. Weights found on even rows are scored on odd rows and the other way round
import sys; from eval5 import *; import itertools
torch.set_num_threads(2)
CARD.clear(); CARD.update(json.load(open('cards_all.json'))); KS=list(CARD)
def load(ps):
    sd=[torch.load(p) for p in ps]; av={k:(sum(s[k].float() for s in sd)/len(sd) if sd[0][k].dtype.is_floating_point else sd[0][k]) for k in sd[0]}
    n=build(); n.load_state_dict(av,strict=False); n.eval(); return n
S4=rd('/home/claude/exam_sealed/exam4_s.tsv'); D4=rd('/home/claude/exam_sealed/exam4_d.tsv'); S3=rd('/home/claude/exam_sealed/exam3.tsv'); PR=rd('/home/claude/small/r7/probe/probe.tsv')
SETS={'exam4':[(p[2],'','',p[3] if p[3] in ROLE else '',p[5:12],[x for x in p[12].split('|') if x]) for p in S4],'exam3':[(p[2],'','','',p[3:10],[]) for p in S3],'probe':[(p[1],'','','',p[2:9],[]) for p in PR]}
# memory of taught sentences: the same rows the training used, names filled in
g3=lambda t:{t[i:i+3] for i in range(len(t)-2)}
import r5
def fl(t,lg,r):
    from lib import P as P_
    s=SC[lg]; a,b=r.sample(N[s],2)
    for k,v in(('{name2}',b),('{name}',a),('{item}',r.choice(G[s])),('{company}',r.choice(K[s])),('{village}',r.choice(P_[s])),('{n}','5000'),('{when}','')): t=t.replace(k,v)
    return re.sub(r'\s+',' ',t).strip()
def memory():
    r=random.Random(1); M=[]; fx={q[0]:q for f in glob.glob(U+'v2/audit/done*.tsv') for q in rd(f)}
    for f in glob.glob(U+'v2/free/*.tsv')+glob.glob('/home/claude/small/r7/gap/*.tsv'): M+=[(fl(p[1],p[0],r),tuple(p[2:8]),None) for p in rd(f) if len(p)==9 and all(p[2+i] in V[h] for i,h in enumerate(H))]
    for p in rd(U+'v2/old.tsv'):
        p=fx.get(p[0],p)
        if all(p[3+i] in V[h] for i,h in enumerate(H[:6])): M.append((fl(p[2],p[1],r),tuple(p[3:9]),None))
    for f in glob.glob('free/*.tsv')+glob.glob('/home/claude/small/r8/free/*.tsv'): M+=[(p[1],(CARD[p[2]]['door'],'none','none','none','none','no'),p[2]) for p in rd(f)]
    EX=[g3(z[0].lower()) for v in SETS.values() for z in v if len(z[0])>12]
    inv=Co.defaultdict(set)
    for i,e in enumerate(EX):
        for t in e: inv[t].add(i)
    def near(t):
        a=g3(t.lower()); c=Co.Counter(i for x in a for i in inv.get(x,())); return any(n>=.75*len(a|EX[i]) for i,n in c.most_common(3))
    return [m for m in M if not near(m[0])]
SP={'ur-Latn':[('nn','tn')]}
def norm(t):
    w=dict(kinna='kitna',kinne='kitne',kinni='kitni',ae='hai',ne='ne',nu='ko',da='ka',di='ki',de='ke',ton='se',kehra='kaunsa',kithe='kahan',kadon='kab',ch='mein',te='par',kal='kal',hun='ab',sanu='humein',mainu='mujhe',oh='woh',ki='ki',koi='koi',gall='baat',karna='karna',hega='hai',nai='nahi',ni='nahi',h='hai',hy='hai',he='hai',k='ke',kia='kya',kiya='kya',mene='maine',men='mein',me='mein',ny='ne',thy='the')
    return ' '.join(w.get(x.lower(),x) for x in t.split())
def out(net,items):
    o=[]
    with torch.no_grad():
        for i in range(0,len(items),48):
            h=net.pool([ids(*z[:4]) for z in items[i:i+48]]); q,a,t=net.heads(h); o+=[([x[j].log_softmax(0).numpy() for x in q],net.qv(h[j:j+1])[0].numpy(),F.normalize(h[j],dim=0).numpy()) for j in range(len(h))]
    return o
def run(name,net,knn=True):
    cm=cmat(net,KS).numpy(); R={k:out(net,v) for k,v in SETS.items()}; RN={k:out(net,[(norm(z[0]),*z[1:4]) for z in v]) for k,v in SETS.items()}
    if knn:
        M=memory(); MV=out(net,[(m[0],'','','') for m in M]); K1=np.stack([m[2] for m in MV]); K2=np.stack([m[1] for m in MV]); cid=np.array([KS.index(m[2]) if m[2] else -1 for m in M]); L=[np.array([V[h].index(m[1][j]) for m in M]) for j,h in enumerate(H[:6])]; print(name,'memory rows',len(M),flush=True)
        NB={k:[(lambda s:(lambda i:(i,s[i]))(np.argsort(-s)[:24]))(K1@x[2]) for x in v] for k,v in R.items()}; CB={}
        idx=np.where(cid>=0)[0]
        for k,v in R.items():
            CB[k]=[]
            for x in v: s=K2[idx]@x[1]; b=np.full(len(KS),-1.); np.maximum.at(b,cid[idx],s); CB[k].append(b)
    def score(w,wc,wn,half=None,keys=SETS):
        tot=Co.Counter()
        for k in keys:
            for i,z in enumerate(SETS[k]):
                if half is not None and i%2!=half: continue
                Q=[x.copy() for x in R[k][i][0]]; cs=cm@R[k][i][1]
                if wn: Q=[a+wn*b for a,b in zip(Q,RN[k][i][0])]; cs=cs+wn*(cm@RN[k][i][1])
                if w:
                    ix,sm=NB[k][i]; p=np.exp((sm-sm[0])/.04); p/=p.sum()
                    for j in range(6): d=np.full(len(V[H[j]]),1e-3); np.add.at(d,L[j][ix],p); Q[j]=Q[j]+w*np.log(d/d.sum())
                if wc: cs=cs+wc*CB[k][i]
                d,u,top=decode(Q); o=np.argsort(-cs); a=dict(**d,top=[tuple(t) for t in top],cards={dr:[KS[q] for q in o if CARD[KS[q]]['door']==dr][:3] for dr in('help','term','talk','outside')}); g=[x.split('|') for x in z[4]]
                ok,sd=mean_right(a,g,z[5]); tot[k]+=ok; tot[k+' three']+=mean_right(a,g,z[5],3)[0]; tot['side']+=sd; tot['all']+=ok
        return tot
    print(name,'as it is',dict(score(0,0,0)),flush=True)
    for wn in(.5,1.): print(name,'spelling read twice',wn,dict(score(0,0,wn)),flush=True)
    if knn:
        grid=list(itertools.product((0,.1,.2,.4,.7),(0,.5,1.,2.)))
        best=[max(grid,key=lambda g:score(*g,0,h)['all']) for h in(0,1)]; t=score(*best[0],0,1)+score(*best[1],0,0); print(name,'with examples, weights',best,'honest',dict(t),flush=True)
        for g in((.2,1.),(.4,1.),(.4,2.)): print(name,'with examples',g,dict(score(*g,0)),flush=True)
if __name__=='__main__':
    for a in sys.argv[1:]: run(a,load(a.split('+')))
