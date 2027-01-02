# does a big reader add anything to our trained small one? all lessons read by e5-large, one linear layer a field
import sys; sys.path.insert(0,'/home/claude/small/u'); from r5 import *; from huggingface_hub import snapshot_download; import numpy as np
E=snapshot_download('intfloat/multilingual-e5-large',allow_patterns=['*.json','model.safetensors','sentencepiece*']); n=AutoModel.from_pretrained(E,dtype=torch.float32).eval()
from lib import P as P_
r=random.Random(5); R=[]
def fl(t,lg):
    s=SC[lg]; a,b=r.sample(N[s],2)
    for k,v in(('{name2}',b),('{name}',a),('{item}',r.choice(G[s])),('{company}',r.choice(K[s])),('{village}',r.choice(P_[s])),('{n}','5000'),('{when}',r.choice(W[lg]['this_month'].split('|')))): t=t.replace(k,v)
    return t
fx={q[0]:q for f in glob.glob(U+'v2/audit/done*.tsv') for q in rd(f)}
for f in glob.glob(U+'v2/free/*.tsv'): R+=[(fl(p[1],p[0]),p[2:8]) for p in rd(f) if len(p)==9 and all(p[2+i] in V[h] for i,h in enumerate(H))]
for p in rd(U+'v2/old.tsv'):
    p=fx.get(p[0],p)
    if '{when}' not in p[2] and all(p[3+i] in V[h] for i,h in enumerate(H[:6])): R.append((fl(p[2],p[1]),p[3:9]))
S=rd('/home/claude/exam_sealed/exam4_s.tsv'); S3=rd('/home/claude/exam_sealed/exam3.tsv')
print('lessons',len(R),len(S),len(S3),flush=True)
def em(T):
    o=[None]*len(T); q=sorted(range(len(T)),key=lambda i:len(T[i]))
    with torch.no_grad():
        for i in range(0,len(q),32):
            j=q[i:i+32]; a=[tok.encode('query: '+T[z]).ids[:40] for z in j]; k=max(map(len,a)); x=torch.tensor([b+[1]*(k-len(b)) for b in a]); m=(x!=1).long(); h=n(input_ids=x,attention_mask=m).last_hidden_state; e=F.normalize((h*m[...,None]).sum(1)/m.sum(1,keepdim=True),dim=1)
            for z,v in zip(j,e): o[z]=v
            if i%3200==0: print(i,flush=True)
    return torch.stack(o)
torch.save(dict(Z=em([p[2] for p in S]),Z3=em([p[2] for p in S3]),X=em([a for a,_ in R]),y=[b for _,b in R]),'big.pt'); print('done',flush=True)
