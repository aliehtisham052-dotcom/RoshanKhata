from eval5 import *
import torch
J=json.load(open('r5.pt.exam4.json')); D='/home/claude/exam_sealed/'; S=rd(D+'exam4_s.tsv'); T=rd(D+'exam4_d.tsv'); A,B=J[:300],J[300:]
for a in J: a['top']=[tuple(t) for t in a['top']]
# the round 3 model on the same singles: what it can be asked
c=torch.load(U+'m3.pt'); n3=Net(AutoModel.from_pretrained(E5,dtype=torch.float32)); w=n3.e.embeddings.word_embeddings.weight.data; keep=c['keep']; w[torch.tensor(keep)]=c['sd'].pop('e.embeddings.word_embeddings.weight'); n3.load_state_dict(c['sd'],strict=False); n3.eval(); ks=set(keep)
def rd3(t):
    a=[i if i in ks else 3 for i in tok.encode('query: '+t).ids[:48]]; x=torch.tensor([a]); h=n3.e(input_ids=x,attention_mask=torch.ones_like(x)).last_hidden_state.mean(1); return decode([k(h)[0].log_softmax(0).detach().numpy() for k in n3.h])
res=Co.Counter()
for p,a in zip(S,A):
    g=[x.split('|') for x in p[5:12]]; d,u,top=rd3(p[2]); b=dict(**d,top=top,cards={})
    for nme,z in(('round3',b),('last',a)):
        ok,sd=mean_right(z,g,[]); res[nme,'door' ]+=z['door'] in g[0]; res[nme,'door and meaning, no card']+=ok; res[nme,'side']+=sd
        if g[0][0]=='book': res[nme,'book']+=ok
    cd=[x for x in p[12].split('|') if x]
    if cd:
        res['cards']+=1; k=a['cards'].get(cd and CARD[cd[0]]['door']); res['card first']+=any(x in cd for x in k[:1]); res['card in three']+=any(x in cd for x in k)
        h=CARD[cd[0]]['hold']; res['taught' if not h else 'hidden']+=1; res[('taught' if not h else 'hidden')+' first']+=any(x in cd for x in k[:1])
for k,v in res.items(): print(k,v)
x=Co.Counter()
for p,a in zip(T,B):
    act=p[6].split('|'); g=[v.split('|') for v in p[8:15]]; card=[v for v in p[15].split('|') if v] if len(p)>15 else []
    ok=a['act'] in act and (act[0] in('no','stop','yes','more','again') or mean_right(a,g,card)[0]); x[act[0]]+=ok; x['n '+act[0]]+=1; x['all']+=ok
    if a['act'] not in act: x[act[0]+'>'+a['act']]+=1
print(x)
for p,a in zip(T,B):
    if p[6] in('no_but','yes','pick') and p[1] in('ur-Latn','en') and not(a['act']==p[6] and mean_right(a,[v.split('|') for v in p[8:15]],[])[0]): print(p[6],'|',p[2],'|',p[3],'|',p[4],'||',a['act'],[a[h] for h in H],'!=',p[8:15])
