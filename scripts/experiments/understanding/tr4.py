import sys,random,time,json,os,torch,torch.nn as nn,re,glob,copy,numpy as np
from lib import *; from dec import decode; from tokenizers import Tokenizer; from transformers import AutoModel
torch.manual_seed(2);random.seed(2);torch.set_num_threads(2)
out=sys.argv[1]; STEPS=int(sys.argv[2])
def rd(f): return [l.rstrip('\n').split('\t') for l in open(f,encoding='utf-8')]
fixd={r[0]:r for f in glob.glob('v2/audit/done*.tsv') for r in rd(f)}
OLDF,TMP=[],[]
for r in rd('v2/old.tsv'):
    r=fixd.get(r[0],r)
    if r[3]=='drop': continue
    w=r[9]; z=(r[1],r[2],[V[h].index(r[3+i]) if r[3+i] in V[h] else 0 for i,h in enumerate(H)]);
    (TMP if '{when}' in r[2] or w=='{when}' or int(r[0])>=5843 else OLDF).append(z)
NEW=[]
for f in sorted(glob.glob('v2/free/*.tsv')):
    for p in rd(f):
        if len(p)==9 and p[0] in W and all(p[2+i] in V[h] for i,h in enumerate(H)): NEW.append((p[0],p[1],[V[h].index(p[2+i]) for i,h in enumerate(H)]))
g3=lambda t:{t[i:i+3] for i in range(len(t)-2)}
EX=[g3(l.split('\t')[2].lower()) for e in glob.glob('/home/claude/exam_sealed/*.tsv') for l in open(e,encoding='utf-8')]
near=lambda t:(lambda a:any(len(a&b)>=.75*len(a|b) for b in EX))(g3(t.lower()))
n0=len(OLDF)+len(TMP)+len(NEW); OLDF,TMP,NEW=[[z for z in S if not near(z[1])] for S in(OLDF,TMP,NEW)]
r0=random.Random(7); r0.shuffle(NEW); k=len(NEW)//20; FV,NEW=NEW[:k],NEW[k:]
MIS={}
for lg in W:
    f=f'v2/mis/{lg}.tsv'
    if os.path.exists(f):
        for p in rd(f):
            if len(p)==2 and p[0] and p[1] and p[0]!=p[1]: MIS.setdefault(lg,{}).setdefault(p[0].lower().strip(),[]).append(p[1].strip())
print('old free',len(OLDF),'templates',len(TMP),'new',len(NEW),'kept for a look',len(FV),'dropped near an exam',n0-len(OLDF)-len(TMP)-len(NEW)-len(FV),'mishearings',{k:sum(map(len,v.values())) for k,v in MIS.items()},flush=True)
def mishear(lg,t,r):
    m=MIS.get(lg)
    if not m or r.random()>.22: return t
    w=t.split(); c=[i for i,x in enumerate(w) if x.lower().strip('?,.؟،।') in m]
    if c: i=r.choice(c); w[i]=r.choice(m[w[i].lower().strip('?,.؟،।')])
    return ' '.join(w)
def slot(z,r):
    lg,t,l=z; s=SC[lg]; a,b=r.sample(N[s],2); l=list(l)
    if '{when}' in t:
        w=r.choice(['none','none']+V['when'][1:]); t=t.replace('{when}',r.choice(W[lg][w].split('|')) if w!='none' else ''); l[6]=V['when'].index(w if l[0]==0 else 'none')
    for k,v in (('{name2}',b),('{name}',a),('{item}',r.choice(G[s])),('{company}',r.choice(K[s])),('{village}',r.choice(P[s])),('{n}',str(r.choice([150,300,500,1000,1500,2000,5000,12000,20000,50000])))): t=t.replace(k,v)
    return noise(lg,mishear(lg,re.sub(r'\s+',' ',t).strip(),r),r),l
POOL=[{},{},{}]
for P_,S in zip(POOL,(NEW,OLDF,TMP)):
    for z in S: P_.setdefault(z[0],[]).append(z)
ws=dict(zip(['ur-Latn','ur','hi','en','sd','ar','fa','bn','id'],[24,14,11,11,8,9,8,7,8]))
def sample(r):
    p=r.choices(POOL,[.45,.35,.2])[0]; lg=r.choices(list(p),[ws[k] for k in p])[0]; return slot(r.choice(p[lg]),r)
tok=Tokenizer.from_file('/home/claude/small/e5/tokenizer.json'); tok.no_padding(); ids=lambda t:tok.encode('query: '+t).ids[:48]
c0=torch.load('m2.pt'); use=set(c0['keep']); rr=random.Random(3)
for z in OLDF+TMP+NEW+FV:
    for _ in range(3): use.update(ids(slot(z,rr)[0]))
for m in MIS.values():
    for v in m.values():
        for x in v: use.update(ids(x))
keep=sorted(use); new={k:i for i,k in enumerate(keep)}; old={k:i for i,k in enumerate(c0['keep'])}
enc=AutoModel.from_pretrained('/home/claude/small/e5',dtype=torch.float32); E=enc.embeddings.word_embeddings.weight.data[keep].clone()
E2=c0['sd']['e.embeddings.word_embeddings.weight']
for i,k_ in enumerate(keep):
    if k_ in old: E[i]=E2[old[k_]]
enc.resize_token_embeddings(len(keep)); c0['sd']['e.embeddings.word_embeddings.weight']=E
class Net(nn.Module):
    def __init__(s): super().__init__(); s.e=enc; s.d=nn.Dropout(.1); s.h=nn.ModuleList([nn.Linear(384,len(V[h])) for h in H])
    def forward(s,x,m):
        h=s.e(input_ids=x,attention_mask=m).last_hidden_state; h=s.d((h*m[...,None]).sum(1)/m.sum(1,keepdim=True)); return tuple(k(h) for k in s.h)
net=Net(); net.load_state_dict(c0['sd'],strict=False); ema=copy.deepcopy(net.state_dict()); print('vocab',len(keep),'M',round(sum(p.numel() for p in net.parameters())/1e6,1),flush=True)
def bt(ts):
    a=[[new.get(i,3) for i in ids(t)] for t in ts]; n=max(map(len,a)); return torch.tensor([b+[1]*(n-len(b)) for b in a]),torch.tensor([[1]*len(b)+[0]*(n-len(b)) for b in a])
def ev(ts):
    bak=copy.deepcopy(net.state_dict()); net.load_state_dict(ema); net.eval(); o=[]
    with torch.no_grad():
        for i in range(0,len(ts),64):
            Q=[q.log_softmax(1).numpy() for q in net(*bt(ts[i:i+64]))]; o+=[decode([q[j] for q in Q]) for j in range(len(ts[i:i+64]))]
    net.load_state_dict(bak); net.train(); return o
FVT=[slot(z,random.Random(i)) for i,z in enumerate(FV)]
def report():
    o=ev([t for t,_ in FVT]); print('UNSEEN NEW',{h:round(100*sum(a[0][h]==V[h][l[i]] for a,(_,l) in zip(o,FVT))/len(FVT),1) for i,h in enumerate(H)},'all but when',round(100*sum(all(a[0][h]==V[h][l[i]] for i,h in enumerate(H[:6])) for a,(_,l) in zip(o,FVT))/len(FVT),1),flush=True)
report()
opt=torch.optim.AdamW([{'params':net.e.parameters(),'lr':5e-5},{'params':net.h.parameters(),'lr':7e-4}],weight_decay=.01)
sch=torch.optim.lr_scheduler.LambdaLR(opt,lambda s:min(1,(s+1)/100)*max(.03,1-s/STEPS)); ce=nn.CrossEntropyLoss(label_smoothing=.03); r=random.Random(5); t0=time.time(); s0=0; bs=48
if os.path.exists(out+'.ck'):
    c=torch.load(out+'.ck',weights_only=False); net.load_state_dict(c['n']); ema=c['ema']; opt.load_state_dict(c['o']); sch.load_state_dict(c['s']); s0=c['i']; r=random.Random(s0); print('resumed',s0,flush=True)
for s in range(s0+1,STEPS+1):
    b=[sample(r) for _ in range(bs)]; b.sort(key=lambda z:len(z[0])); x,m=bt([z[0] for z in b]); g=torch.tensor([z[1] for z in b]); q=net(x,m)
    Lo=sum(ce(q[j],g[:,j])*w for j,w in enumerate((1.5,1.8,1.1,1,1.2,1,.7)))
    Lo.backward(); nn.utils.clip_grad_norm_(net.parameters(),1); opt.step(); sch.step(); opt.zero_grad()
    if s%4==0:
        for k_,v in net.state_dict().items():
            if v.dtype.is_floating_point: ema[k_].mul_(.985).add_(v,alpha=.015)
            else: ema[k_]=v.clone()
    if s==50 or s%250==0: print(s,STEPS,round(Lo.item(),3),round(time.time()-t0),flush=True)
    if s%500==0: torch.save({'n':net.state_dict(),'ema':ema,'o':opt.state_dict(),'s':sch.state_dict(),'i':s},out+'.ck')
    if s%1000==0: report()
torch.save({'sd':ema,'keep':keep},out+'.pt'); report()
for e in sorted(glob.glob('/home/claude/exam_sealed/exam*.tsv')):
    S=rd(e); n=os.path.basename(e)[:-4]
    with open(f'{out}.{n}.tsv','w',encoding='utf-8') as f:
        for x,(a,u,top) in zip(S,ev([x[2] for x in S])): f.write(x[0]+'\t'+json.dumps({**a,'sure':round(u,3),'top':top})+'\n')
