# "Think again" trial, 2 Jan 2027: the same encoder reads the sentence TOGETHER with each of its own first meanings and scores the pair.
# Trained on lessons only (rows near any exam dropped); scored on exams 3, 4, 5 and the probe, all already seen = dev figures, never a final claim.
import sys,pickle; sys.path.insert(0,'/home/claude/small/r4'); sys.argv=sys.argv
import free; from free import *
S5=rd('/home/claude/exam_sealed/exam5_s.tsv'); free.SETS['exam5']=[(p[2],'','',p[3] if p[3] in ROLE else '',p[5:12],[x for x in (p[12] if len(p)>12 else '').split('|') if x]) for p in S5]
SETS=free.SETS; D='/home/claude/small/r9/'
AB=dict(balance='udhaar, balance still owed',payment='payment, money paid or received, adaigi',sale='sale, goods sold, bikri',purchase='purchase, goods bought, khareedari',stock='stock left in the shop, maal',expiry='expiry of goods',price='price, rate of an item',expense='shop expense, kharcha',cash='cash in the drawer, galla',profit='profit or loss, munafa',cheque='cheque',instalment='instalment, qist',**{'return':'goods returned, wapsi'},staff='staff, salary, mulazim',order='order',scheme='committee, scheme, points',customer='customer details, gahak',promise='promised date of payment, wada')
WA=dict(amount='how much money, kitni raqam',quantity='how many goods, kitna maal',count='how many times or people, kitne',date='when, which date, kab',who='which ones, who, list',which='which ones, who, list',list='which ones, who, list',rate='at what rate',yesno='yes or no, whether it happened',compare='compare two, more or less',reason='why, explain the reason')
PI=dict(most='the most, biggest',least='the least, smallest',first='the first, oldest',last='the last, latest')
SI={'balance':('others owe me, lena hai','I owe others, dena hai'),'payment':('received from someone, wusool','paid to someone, ada kiya'),'cheque':('received from someone','given to someone'),'price':('the price I sell at','the price I buy at'),'instalment':('others pay me','I pay'),'promise':('others promised me','I promised'),'staff':('','money given to staff')}
def mt(m):
    d,a,w,p,s,n=m
    if d=='do': return 'write a new entry in the khata'+(': money or goods coming to me, wusool' if s=='in' else ': money or goods going from me, udhaar diya' if s=='out' else '')
    t=AB[a]+'; '+WA[w]
    if p!='none': t+='; '+PI[p]
    if s!='none' and a in SI: t+='; '+SI[a][s=='out']
    return t+('; NOT done, missing, nahi' if n=='yes' else '')
def ct(k): c=CARD[k]; x=c['text']; return c['door']+': '+c['name'][:120]+(' | '+x['ur-Latn'][:110] if 'ur-Latn' in x else '')
def key(m,c): return ('do',m[4]) if m[0]=='do' else (m[0],c) if m[0]!='book' else ('book',m[1],w_(m[2]),*m[3:6])
import dec
def cand(Q,cs,n=6):
    "joint first list: whole meanings and cards together, each with its log score"
    s=sum(Q[j][dec.IX[:,j]] for j in range(6)); o=np.argsort(-s)[:16]; out={}
    for i in o:
        m=dec.T[i]
        if m[0] in('book','do'):
            k=key(m,None); out[k]=(max(out[k][0],s[i]),m,None) if k in out else (float(s[i]),m,None)
        else:
            ks=[q for q in range(len(KS)) if CARD[KS[q]]['door']==m[0]]; l=cs[ks]/.05; l=l-np.logaddexp.reduce(l)
            for q in np.argsort(-l)[:4]: out[(m[0],KS[ks[q]])]=(float(s[i]+l[q]),m,KS[ks[q]])
    return sorted(out.values(),key=lambda z:-z[0])[:n]
def right(m,c,g,card):
    a=dict(zip(H,(*m,'none')),top=[],cards={d:[c] for d in('help','term','talk','outside')}); return mean_right(a,g,card)
if __name__=='__main__':
    net=load(['soup.pt']); cm=cmat(net,KS).numpy(); t0=time.time(); DEV={}
    for k,v in SETS.items(): DEV[k]=[(z,cand(x[0],cm@x[1])) for z,x in zip(v,out(net,v))]
    for k,v in DEV.items(): print(k,len(v),'first',sum(right(c[0][1],c[0][2],[x.split('|') for x in z[4]],z[5])[0] for z,c in v),[ (n,sum(any(right(q[1],q[2],[x.split('|') for x in z[4]],z[5])[0] for q in c[:n]) for z,c in v)) for n in(2,3,4,6)],flush=True)
    M=memory(); print('lessons',len(M),flush=True); R=[]; hit=0
    for m,x in zip(M,out(net,[(m[0],'','','') for m in M])):
        c=cand(x[0],cm@x[1]); g=key(m[1],m[2]); hit+=key(c[0][1],c[0][2])==g; R.append((m[0],m[1],m[2],[(q[1],q[2],q[0]) for q in c if key(q[1],q[2])!=g]))
    print('first model right on its own lessons',hit,len(M),round(time.time()-t0)); pickle.dump((DEV,R),open(D+'c.pkl','wb'))
