import free; from free import *
S5=rd('/home/claude/exam_sealed/exam5_s.tsv'); free.SETS['exam5']=[(p[2],'','',p[3] if p[3] in ROLE else '',p[5:12],[x for x in (p[12] if len(p)>12 else '').split('|') if x]) for p in S5]
net=load(['soup.pt']); M=memory(); cm=cmat(net,KS).numpy(); MV=out(net,[(m[0],'','','') for m in M]); K1=np.stack([m[2] for m in MV]); K2=np.stack([m[1] for m in MV]); cid=np.array([KS.index(m[2]) if m[2] else -1 for m in M]); L=[np.array([V[h].index(m[1][j]) for m in M]) for j,h in enumerate(H[:6])]; idx=np.where(cid>=0)[0]
for nme in('exam5','exam3','exam4'):
  Z=free.SETS[nme]; R=out(net,Z)
  for w,wc in((0,0),(.4,2.)):
    c=Co.Counter(); by=Co.defaultdict(list); T=Co.defaultdict(lambda:[0,0,0])
    for z,x in zip(Z,R):
        Q=[q.copy() for q in x[0]]; cs=cm@x[1]
        if w:
            s=K1@x[2]; ix=np.argsort(-s)[:24]; p=np.exp((s[ix]-s[ix[0]])/.04); p/=p.sum()
            for j in range(6): d=np.full(len(V[H[j]]),1e-3); np.add.at(d,L[j][ix],p); Q[j]=Q[j]+w*np.log(d/d.sum())
            b=np.full(len(KS),-1.); np.maximum.at(b,cid[idx],K2[idx]@x[1]); cs=cs+wc*b
        d,u,top=decode(Q); o=np.argsort(-cs); cards={dr:[KS[q] for q in o if CARD[KS[q]]['door']==dr][:3] for dr in('help','term','talk','outside')}; a=dict(**d,top=[tuple(t) for t in top],cards=cards); g=[v.split('|') for v in z[4]]
        ok,sd=mean_right(a,g,z[5]); c['first']+=ok; c['three']+=mean_right(a,g,z[5],3)[0]; c['side']+=sd; by[g[0][0]].append(ok)
        gap=1. if a['door'] in('book','do') else float(np.sort([cs[KS.index(k)] for k in cards[a['door']]])[-1]-np.sort([cs[KS.index(k)] for k in cards[a['door']]])[-2])
        for t in(.7,.8,.9):
            for m in(0,.15,.3):
                if u>=t and gap>=m: T[t,m][0]+=1; T[t,m][1]+=not ok; T[t,m][2]+=sd
    print(nme,'with examples' if w else 'model alone',dict(c),{k:f'{sum(v)}/{len(v)}' for k,v in by.items()},'straight[count,wrong,side]',dict(T),flush=True)
