# marks the app's own reader on a sealed set; prints numbers only, never a sentence
import sys,collections as Co,subprocess
BIN,EX=sys.argv[1:3]; MODE=sys.argv[3] if len(sys.argv)>3 else 'names'; D='/home/claude/exam_sealed/'; ROLE=('customer','supplier','staff')
rd=lambda f:[l.rstrip('\n').split('\t') for l in open(f,encoding='utf-8')]
H='door about want pick side not when'.split(); w=lambda v:'rows' if v in('who','which','list') else v
S=rd(D+EX+'_s.tsv'); T=rd(D+EX+'_d.tsv'); NC=EX!='exam5'
rows=[(p[0],p[2],'','',p[3] if p[3] in ROLE else '',p[-1] if NC else '') for p in S]+[(p[0],p[4],p[2],p[3],p[5] if p[5] in ROLE else '',p[-1] if NC else '') for p in T]
open(D+'.in.tsv','w').write(''.join('\t'.join(r)+'\n' for r in rows))
subprocess.run(['java','-Xmx600m','-cp','out:/home/claude/kc/kotlinc/lib/kotlin-stdlib.jar','MainKt',BIN,D+'.in.tsv','/tmp/ex_out.tsv',MODE],check=True,stderr=subprocess.DEVNULL)
O={r[0]:r for r in rd('/tmp/ex_out.tsv')}
def reads(r): return [(float(x.split(';')[0]),x.split(';')[1:]) for x in r[3:]]
def one(m,g,card):
    d=m[0]
    if d not in g[0]: return False,False
    if d=='book':
        bad=[h for h,v,gg in zip(H[1:6],m[1:6],g[1:6]) if w(v) not in [w(y) for y in gg]]; return not bad,'side' in bad and {m[4],g[4][0]}=={'in','out'}
    if d=='do': return m[4] in g[4],{m[4],g[4][0]}=={'in','out'}
    return (not card or m[6] in card),False
S0,T0=S,T
for PART,S,T in ([('everyday',[p for p in S0 if p[0][0]=='E'],[p for p in T0 if int(p[0][1:])<=100]),('hard',[p for p in S0 if p[0][0]=='H'],[p for p in T0 if int(p[0][1:])>100])] if EX=='exam7' else [('all',S,T)]):
    print('##',PART)
    c=Co.Counter(); by=Co.defaultdict(list); cut=Co.Counter()
    for p in S:
        g=[x.split('|') for x in p[5:12]]; card=[x for x in p[12].split('|') if x]; r=reads(O[p[0]]); ok,sd=one(r[0][1],g,card); th=any(one(m,g,card)[0] for _,m in r[:3])
        c['first']+=ok; c['three']+=th; c['side']+=sd; by[p[1]].append(ok); by['door '+g[0][0]].append(ok)
        if NC: by['name written' if p[-1].strip() else 'no name given'].append(ok)
        for t in(.6,.7,.8,.85,.9,.95):
            if r[0][0]>=t: cut[t,'n']+=1; cut[t,'bad']+=not ok; cut[t,'side']+=sd
    print(f"{EX} {MODE}: singles first {c['first']}/{len(S)}={100*c['first']/len(S):.1f}% three {c['three']}={100*c['three']/len(S):.1f}% side {c['side']}"); print({k:f'{sum(v)}/{len(v)}' for k,v in sorted(by.items())})
    print('straight when sure:',{t:(cut[t,'n'],cut[t,'bad'],cut[t,'side']) for t in(.6,.7,.8,.85,.9,.95)})
    n=Co.Counter(); ba=Co.defaultdict(list)
    for p in T:
        g=[x.split('|') for x in p[8:15]]; card=[x for x in (p[15] if len(p)>15 else '').split('|') if x]; r=O[p[0]]; act=p[6].split('|'); q=reads(r); ok,sd=one(q[0][1],g,card); a=r[1] in act; mo=ok or act[0] in('no','stop')
        n['act']+=a; n['meaning']+=mo; n['both']+=a and mo; n['side']+=sd; ba[act[0]].append(a and mo)
    print('turns',len(T),dict(n),{k:f'{sum(v)}/{len(v)}' for k,v in ba.items()})

