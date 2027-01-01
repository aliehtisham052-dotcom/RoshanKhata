# Marking of exam 4. Written and hashed on 1 Jan 2027 before the exam existed.
# A single is right when: door right; book: also about, want (who/which/list are one), pick, side, not; do: also side; help, term, talk, outside: the named card is the first one found.
# A turn of a talk is right when: act right, and, unless the act is no or stop, the meaning is right as above (card only where the exam names one).
# 'when' and tone are told apart. Money side wrong = in taken for out or out for in.
import sys,json,numpy as np,collections as Co
from r5 import *
w_=lambda v:'rows' if v in('who','which','list') else v
def read(net,cm,KS,items):
    out=[]; net.eval()
    with torch.no_grad():
        for i in range(0,len(items),48):
            h=net.pool([ids(*z) for z in items[i:i+48]]); q,a,t=net.heads(h); lp=[x.log_softmax(1).numpy() for x in q]; c=(net.qv(h)@cm.T).numpy(); ap=a.softmax(1).numpy()
            for j in range(len(h)):
                d,u,top=decode([x[j] for x in lp]); o=np.argsort(-c[j]); cards={dr:[KS[k] for k in o if CARD[KS[k]]['door']==dr][:3] for dr in('help','term','talk','outside')}
                out.append(dict(**d,sure=u,top=top,act=ACT[int(ap[j].argmax())],act_sure=float(ap[j].max()),tone=TONE[int(t[j].argmax())],cards=cards,csim=float(c[j].max()),v=h[j].numpy()))
    return out
def mean_right(a,g,card,top=1):
    def one(x):
        dr=x[0]
        if dr not in g[0]: return False,False
        if dr=='book':
            bad=[h for h,v,gg in zip(H[1:6],x[1:6],g[1:6]) if (w_(v) not in [w_(y) for y in gg])]; return not bad,'side' in bad and {x[4],g[4][0]}=={'in','out'}
        if dr=='do': return x[4] in g[4],{x[4],g[4][0]}=={'in','out'}
        return (not card or any(k in card for k in a['cards'][dr][:top])),False
    x0=tuple(a[h] for h in H[:6]); r=[one(x) for x in ([x0]+[tuple(t) for t in a['top'] if tuple(t)!=x0][:top-1])]
    return any(z for z,_ in r),r[0][1]
def main(pt,ex='exam4'):
    net=build(); net.load_state_dict(torch.load(pt),strict=False); net.eval(); KS=list(CARD); cm=cmat(net,KS); D='/home/claude/exam_sealed/'; res={}
    S=rd(D+ex+'_s.tsv'); A=read(net,cm,KS,[(p[2],'','',p[3] if p[3] in ROLE else '') for p in S]); tot=Co.Counter(); by=Co.defaultdict(list)
    for p,a in zip(S,A):
        g=[x.split('|') for x in p[5:12]]; card=[x for x in p[12].split('|') if x] if len(p)>12 else []
        for k in(1,2,3): tot[k]+=mean_right(a,g,card,k)[0]
        ok,sd=mean_right(a,g,card); tot['side']+=sd; by[p[1]].append(ok); by['door '+g[0][0]].append(ok); tot['tone']+=a['tone'] in p[4].split('|')
        if card and CARD[card[0]]['hold']: by['card never taught'].append(ok); by['card never taught, first three'].append(mean_right(a,g,card,3)[0])
        if g[0][0]=='book': by['when'].append(a['when'] in g[6])
        for t in(.7,.8,.9):
            if a['sure']>=t and (not card or a['door']==g[0][0] or 1): tot[f'sure{t}']+=1; tot[f'sure{t} right']+=ok; tot[f'sure{t} side']+=sd
    print(f"SINGLES first {tot[1]}/{len(S)} = {100*tot[1]/len(S):.1f}%  within two {tot[2]}  within three {tot[3]}  money side wrong {tot['side']}  tone {tot['tone']}"); print({k:f'{sum(v)}/{len(v)}' for k,v in by.items()}); print({k:v for k,v in tot.items() if str(k).startswith('sure')})
    T=rd(D+ex+'_d.tsv'); B=read(net,cm,KS,[(p[4],p[2],p[3],p[5] if p[5] in ROLE else '') for p in T]); c=Co.Counter(); ba=Co.defaultdict(list)
    for p,a in zip(T,B):
        g=[x.split('|') for x in p[8:15]]; card=[x for x in p[15].split('|') if x] if len(p)>15 else []; act=p[6].split('|'); ok,sd=mean_right(a,g,card)
        ao=a['act'] in act; mo=ok or act[0] in('no','stop'); c['act']+=ao; c['meaning']+=mo; c['both']+=ao and mo; c['side']+=sd and act[0] not in('no','stop'); c['tone']+=a['tone'] in p[7].split('|'); ba[act[0]].append(ao and mo); c['m3']+=mo or mean_right(a,g,card,3)[0]
    print(f'TALK {len(T)}',dict(c)); print({k:f'{sum(v)}/{len(v)}' for k,v in ba.items()}); print('ALL',tot[1]+c['both'],len(S)+len(T),f"{100*(tot[1]+c['both'])/(len(S)+len(T)):.1f}%")
    json.dump([{k:v for k,v in a.items() if k!='v'} for a in A+B],open(f'{pt}.{ex}.json','w'),default=str)
    # learning the shop's own way of saying: once he says yes, the saying is kept as a point of meaning; the same way of saying is known next time, other sentences are left alone
    M=rd(D+ex+'_m.tsv'); q=lambda t:np.stack([a['v']/np.linalg.norm(a['v']) for a in read(net,cm,KS,[(x,) for x in t])]); mem=q([p[2] for p in M]); g=[[x.split('|') for x in p[3:10]] for p in M]
    before=[read(net,cm,KS,[(p[k],) for p in M]) for k in(2,10,11)]; oth=np.stack([a['v']/np.linalg.norm(a['v']) for a in A]); OB=[p[5:12] for p in S]
    print('MEMORY before learning: the saying',sum(mean_right(a,y,[])[0] for a,y in zip(before[0],g)),'reworded',sum(mean_right(a,y,[])[0] for k in(1,2) for a,y in zip(before[k],g)),'of',len(M),2*len(M))
    for t in(.80,.85,.90,.93):
        r=w=0
        for k in(1,2):
            s=np.stack([a['v']/np.linalg.norm(a['v']) for a in before[k]])@mem.T
            for i,row in enumerate(s):
                j=int(row.argmax())
                if row[j]>=t:
                    same=all(set(x)&set(y) for x,y in zip(g[j][:6],g[i][:6])); r+=same; w+=not same
                elif mean_right(before[k][i],g[i],[])[0]: r+=1
        hit=(oth@mem.T); bad=sum(1 for i,row in enumerate(hit) if row.max()>=t and not (set(g[int(row.argmax())][1])&set(OB[i][1].split('|'))) )
        print(' alike >=',t,'after one yes, reworded right',r,'of',2*len(M),'taken for another saying',w,'| other questions pulled wrong',bad,'of',len(S))
if __name__=='__main__': main(*sys.argv[1:])
