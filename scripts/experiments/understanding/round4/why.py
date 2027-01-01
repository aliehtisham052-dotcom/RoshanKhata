# did it fail to learn the lessons, or learn them and fall on new words?
from eval5 import *
import random
net=build(); net.load_state_dict(torch.load('r5.pt'),strict=False); net.eval(); KS=list(CARD); cm=cmat(net,KS); r=random.Random(3)
def rep(n,rows):
    A=read(net,cm,KS,[z[0] for z in rows]); c=Co.Counter()
    for a,z in zip(A,rows):
        g=[[x] for x in z[1]] if z[1] else None
        ok=(a['door']==CARD[z[2]]['door'] and z[2] in a['cards'][CARD[z[2]]['door']][:1]) if z[2] else mean_right(a,g,[])[0]
        if z[3] not in(None,): ok=ok or z[3] in('no','stop'); c['act']+=a['act']==z[3]; ok=ok and a['act']==z[3]
        c['ok']+=ok
    print(n,len(rows),f"{100*c['ok']/len(rows):.1f}%",dict(c),flush=True)
new=[p for f in glob.glob(U+'v2/free/*.tsv') for p in rd(f) if len(p)==9 and '{' not in p[1]]; r.shuffle(new)
rep('lesson: free sentences about the book etc',[((p[1],),p[2:9],None,None) for p in new[:400]])
c=[p for f in glob.glob('free/*.tsv') for p in rd(f)]; r.shuffle(c); rep('lesson: which page/idea/talk',[((p[1],),None,p[2],None) for p in c[:400]])
d=[p for f in glob.glob('dia/*.tsv') for p in rd(f)]; r.shuffle(d); rep('lesson: turns',[((p[3],p[1],p[2]),p[6:13],None,p[4]) for p in d[:400]])
