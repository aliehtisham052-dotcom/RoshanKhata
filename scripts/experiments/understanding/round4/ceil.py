# does a bigger reader carry more? the same lessons, readers left as they are, one simple layer on top
import sys,os; sys.path.insert(0,'/home/claude/small/u'); from r5 import *
import numpy as np
M=sys.argv[1]
new=[(p[1],p[3] if p[2]=='book' else p[2]) for f in sorted(glob.glob(U+'v2/free/*.tsv')) for p in rd(f) if len(p)==9 and '{' not in p[1]]
EX=[(p[2],(p[6] if p[5]=='book' else p[5]).split('|')) for p in rd('/home/claude/exam_sealed/exam4_s.tsv')]
if M=='small': E='/home/claude/small/e5'
else:
    from huggingface_hub import snapshot_download; E=snapshot_download(f'intfloat/multilingual-e5-{M}',allow_patterns=['*.json','model.safetensors','sentencepiece*'])
from transformers import AutoTokenizer
n=AutoModel.from_pretrained(E,dtype=torch.float32).eval()
def em(T):
    o=[]
    with torch.no_grad():
        for i in range(0,len(T),32):
            a=[tok.encode('query: '+t).ids[:48] for t in T[i:i+32]]; k=max(map(len,a)); x=torch.tensor([b+[1]*(k-len(b)) for b in a]); m=(x!=1).long(); h=n(input_ids=x,attention_mask=m).last_hidden_state; o.append(F.normalize((h*m[...,None]).sum(1)/m.sum(1,keepdim=True),dim=1))
    return torch.cat(o)
t0=time.time(); X=em([a for a,_ in new]); Z=em([a for a,_ in EX]); K=sorted({b for _,b in new}); y=torch.tensor([K.index(b) for _,b in new]); mu=X.mean(0); sd=X.std(0); X=(X-mu)/sd; Z=(Z-mu)/sd
best=0
for wd in(.03,.1,.3,1.):
    l=nn.Linear(X.shape[1],len(K)); op=torch.optim.LBFGS(l.parameters(),max_iter=120)
    def c(): op.zero_grad(); L=F.cross_entropy(l(X),y)+wd*(l.weight**2).sum()/len(X)*10; L.backward(); return L
    op.step(c); p=l(Z).argmax(1).tolist(); s=sum(K[i] in g for i,(_,g) in zip(p,EX)); print(M,len(new),'lessons; penalty',wd,'subject right',s,'of',len(EX),flush=True)
print(round(time.time()-t0),'s')
