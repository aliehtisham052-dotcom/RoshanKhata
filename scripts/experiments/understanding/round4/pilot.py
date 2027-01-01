import sys,random,json,glob,time,torch,torch.nn.functional as F,re,collections as Co
sys.path.insert(0,'/home/claude/small/u')
import os; os.chdir('/home/claude/small/u')
from lib import *; from cards import C
from tokenizers import Tokenizer; from transformers import AutoModel
torch.manual_seed(1);random.seed(1);torch.set_num_threads(2)
HOLD=sys.argv[1].split(','); STEPS=int(sys.argv[2]); E='/home/claude/small/e5'
tok=Tokenizer.from_file(E+'/tokenizer.json'); tok.no_padding(); net=AutoModel.from_pretrained(E,dtype=torch.float32); net.embeddings.word_embeddings.weight.requires_grad=False
rd=lambda f:[l.rstrip('\n').split('\t') for l in open(f,encoding='utf-8')]
T=[]
for f in sorted(glob.glob('v2/free/*.tsv')): T+=[(p[0],p[1],p[3] if p[2]=='book' else p[2]) for p in rd(f)]
T+=[(r[1],r[2],r[4] if r[3]=='book' else r[3]) for r in rd('v2/old.tsv') if int(r[0])<5843]
def fill(lg,t,r):
    s=SC[lg]; a,b=r.sample(N[s],2)
    if '{when}' in t: t=t.replace('{when}',r.choice(r.choice([v for v in W[lg].values()]).split('|')))
    for k,v in (('{name2}',b),('{name}',a),('{item}',r.choice(G[s])),('{company}',r.choice(K[s])),('{village}',r.choice(P[s])),('{n}',str(r.choice([300,500,1500,5000])))): t=t.replace(k,v)
    return t
def emb(ts,p):
    a=[tok.encode(p+t).ids[:56] for t in ts]; n=max(map(len,a)); x=torch.tensor([b+[1]*(n-len(b)) for b in a]); m=torch.tensor([[1]*len(b)+[0]*(n-len(b)) for b in a])
    h=net(input_ids=x,attention_mask=m).last_hidden_state; return F.normalize((h*m[...,None]).sum(1)/m.sum(1,keepdim=True),dim=-1)
ALL=list(C); SEEN=[c for c in ALL if c not in HOLD]
EX=[(p[1],p[2],p[4].split('|') if p[3]=='book' else p[3].split('|')) for p in rd('/home/claude/exam_sealed/exam3.tsv')]
rr=random.Random(4); H_=[(l,fill(l,t,rr),[c]) for l,t,c in T if c in HOLD]; rr.shuffle(H_); H_=H_[:400]
def test(tag):
    net.eval()
    with torch.no_grad():
        cv=torch.stack([F.normalize(emb(C[c],'passage: ').mean(0),dim=0) for c in ALL])
        def run(S): return torch.cat([emb([s[1] for s in S[i:i+64]],'query: ')@cv.T for i in range(0,len(S),64)])
        for n,S in (('exam3 subjects it was taught',[s for s in EX if s[2][0] not in HOLD]),('exam3 never taught',[s for s in EX if s[2][0] in HOLD]),('400 never taught',H_)):
            q=run(S); o=q.topk(3,1).indices; r1=sum(ALL[a[0]] in s[2] for a,s in zip(o.tolist(),S)); r3=sum(any(ALL[k] in s[2] for k in a) for a,s in zip(o.tolist(),S))
            print(tag,n,f'{r1}/{len(S)} = {100*r1/len(S):.1f}%  in first three {100*r3/len(S):.1f}%',{h:Co.Counter(ALL[a[0]] for a,s in zip(o.tolist(),S) if s[2][0]==h).most_common(4) for h in HOLD} if 'never' in n else '',flush=True)
    net.train()
test('untrained')
B={c:[] for c in SEEN}
for l,t,c in T:
    if c in B: B[c].append((l,t))
opt=torch.optim.AdamW([p for p in net.parameters() if p.requires_grad],lr=5e-5,weight_decay=.01); r=random.Random(9); t0=time.time()
for s in range(1,STEPS+1):
    for g in opt.param_groups: g['lr']=5e-5*min(1,s/50)*max(.05,1-s/STEPS)
    cs=[r.choice(SEEN) for _ in range(40)]; q=emb([fill(*r.choice(B[c]),r) for c in cs],'query: ')
    k=emb([r.choice(C[c]) for c in SEEN],'passage: '); y=torch.tensor([SEEN.index(c) for c in cs])
    l=F.cross_entropy(q@k.T/.05,y); l.backward(); torch.nn.utils.clip_grad_norm_(net.parameters(),1); opt.step(); opt.zero_grad()
    if s%100==0: print(s,round(l.item(),3),round(time.time()-t0),flush=True)
    if s in(200,STEPS): test(f'step {s}')
