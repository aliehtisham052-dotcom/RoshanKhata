import sys,random,time,json,torch,torch.nn as nn,re,glob
from parts import *; from tokenizers import Tokenizer; from transformers import AutoModel
torch.manual_seed(1);random.seed(1);torch.set_num_threads(2)
out=sys.argv[1]; ep=int(sys.argv[2]); drop=set(sys.argv[3].split(',')) if len(sys.argv)>3 else set()
R='/home/claude/rk_repo/';B=R+'shared/src/jvmSharedTest/resources/hudhud/'
rd=lambda p:[l.rstrip('\n').split('\t') for l in open(p,encoding='utf-8') if l.strip() and l[0]!='#']
held=[(r[1],r[2],r[0]) for r in rd(B+'heldout.tsv')]; no={h[1].lower() for h in held}
tr=[(r[0],r[1]) for r in rd(B+'bank.tsv')]+[(r[1],r[2]) for f in('w1','w2','w5') for r in rd(R+f'docs/archive/w5-class-bank/additions-{f}.tsv') if len(r)>2]
tr=sorted({x for x in tr if x[0] in P and x[1].lower() not in no and x[0] not in drop})
tok=Tokenizer.from_file('../e5/tokenizer.json'); tok.no_padding()
ids=lambda t:tok.encode('query: '+t).ids[:40]
# vocabulary: what the sentences and the app's own words in every language use
use=set(range(4))
for _,t in tr: use.update(ids(t))
for f in glob.glob(R+'app/src/main/res/values*/strings*.xml'):
    for s in re.findall(r'>([^<]+)<',open(f,encoding='utf-8').read()): use.update(tok.encode(s).ids)
keep=sorted(use); new={k:i for i,k in enumerate(keep)}
enc=AutoModel.from_pretrained('../e5',dtype=torch.float32); E=enc.embeddings.word_embeddings.weight.data[keep]
enc.resize_token_embeddings(len(keep)); enc.embeddings.word_embeddings.weight.data=E.clone()
class N(nn.Module):
    def __init__(s):
        super().__init__(); s.e=enc; s.h=nn.ModuleList([nn.Linear(384,len(v)) for v in V+[I]])
    def forward(s,x,m):
        h=s.e(input_ids=x,attention_mask=m).last_hidden_state; h=(h*m[...,None]).sum(1)/m.sum(1,keepdim=True)
        return tuple(k(h) for k in s.h)
net=N(); print('train',len(tr),'vocab',len(keep),'params M',sum(p.numel() for p in net.parameters())/1e6,flush=True)
def bt(ts):
    a=[[new.get(i,3) for i in ids(t)] for t in ts]; n=max(map(len,a))
    return torch.tensor([b+[1]*(n-len(b)) for b in a]),torch.tensor([[1]*len(b)+[0]*(n-len(b)) for b in a])
def lab(k): return [V[i].index(v) if v!='?' else -100 for i,v in enumerate(P[k])]+[I.index(k)]
def ev(ts):
    net.eval(); o=[]
    with torch.no_grad():
        for i in range(0,len(ts),64):
            r=net(*bt(ts[i:i+64])); o+=list(zip(*[q.argmax(1).tolist() for q in r]))
    net.train(); return o
bs=32; steps=ep*len(tr)//bs
opt=torch.optim.AdamW([{'params':net.e.parameters(),'lr':5e-5},{'params':net.h.parameters(),'lr':1e-3}],weight_decay=.01)
sch=torch.optim.lr_scheduler.LambdaLR(opt,lambda s:min(1,(s+1)/100)*max(0.02,1-s/steps))
ce=nn.CrossEntropyLoss(ignore_index=-100); t0=time.time(); s=0
def report():
    o=ev([h[1] for h in held]); g=[lab(h[0]) for h in held]
    r={n:round(100*sum(a[i]==b[i] for a,b in zip(o,g) if b[i]>=0)/max(1,sum(b[i]>=0 for b in g)),1) for i,n in enumerate(H+['meaning'])}
    print('HELD',r)
    print('held all parts',round(100*sum(all(a[i]==b[i] or b[i]<0 for i in range(7)) for a,b in zip(o,g))/len(g),1))
    for d in sorted(drop):
        z=[(a,b) for a,b,h in zip(o,g,held) if h[0]==d]; print('NEVER TAUGHT',d,{n:f'{sum(a[i]==b[i] for a,b in z)}/{len(z)}' for i,n in enumerate(H) if z[0][1][i]>=0},'all',sum(all(a[i]==b[i] or b[i]<0 for i in range(7)) for a,b in z))
    sys.stdout.flush()
for e in range(ep):
    random.shuffle(tr)
    for i in range(0,len(tr)-bs,bs):
        b=tr[i:i+bs]; x,m=bt([q[1] for q in b]); g=torch.tensor([lab(q[0]) for q in b]); r=net(x,m)
        L=0
        for j,q in enumerate(r):
            if (g[:,j]>=0).any(): L=L+ce(q,g[:,j])
        L.backward(); nn.utils.clip_grad_norm_(net.parameters(),1); opt.step(); sch.step(); opt.zero_grad(); s+=1
        if s in(20,100) or s%200==0: print(s,steps,round(L.item(),3),round(time.time()-t0),flush=True)
    report()
torch.save({'sd':net.state_dict(),'keep':keep},out+'.pt')
S=[l.rstrip('\n').split('\t') for l in open('/home/claude/gem/map/set.tsv',encoding='utf-8')]
o=ev([x[1] for x in S]); d=a=an=0
with open(out+'.set.tsv','w') as f:
    for x,p in zip(S,o):
        q={n:V[i][p[i]] for i,n in enumerate(H)}; w=dict(z.split('=') for z in x[2].split()); k=q['door'] in w['door'].split('|'); d+=k
        if 'about' in w: an+=1; a+=q['about']==w['about']
        f.write('\t'.join([x[0],x[1],x[2],' '.join(f'{n}={v}' for n,v in q.items()),I[p[7]]])+'\n')
print('SET70 door',d,len(S),'about',a,an)
x,m=bt(['aslam ka khata batao']); net.eval(); torch.onnx.export(net,(x,m),out+'.onnx',input_names=['x','m'],output_names=H+['meaning'],dynamic_axes={'x':{0:'b',1:'n'},'m':{0:'b',1:'n'}},dynamo=False)
