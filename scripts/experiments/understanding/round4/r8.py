# The last training (1 Jan 2027): one reader for meaning, for the talk (what was said before), for the tone, and for WHICH help page / business idea / kind of talk,
# the last by comparing with the written meaning (a card), so a card never taught with a sentence can still be found.
import sys,os,glob,json,random,time,copy,re
sys.path.insert(0,'/home/claude/small/u'); sys.path.insert(0,'/home/claude/small/p'); U='/home/claude/small/u/'
import torch,torch.nn as nn,torch.nn.functional as F
from lib import *; from real import maker; from dec import decode; from cards import C as SUB; from tokenizers import Tokenizer; from transformers import AutoModel
torch.set_num_threads(2); torch.manual_seed(4); random.seed(4)
ACT='new yes no no_but change more pick again stop'.split(); TONE='calm angry sad happy hurry'.split(); ROLE={'customer':'gahak','supplier':'company','staff':'mulazim'}
CARD=json.load(open('cards.json')); E5='/home/claude/small/e5'
rd=lambda f:[l.rstrip('\n').split('\t') for l in open(f,encoding='utf-8')]
tok=Tokenizer.from_file(E5+'/tokenizer.json'); tok.no_padding(); enc1=lambda t,n:tok.encode(t,add_special_tokens=False).ids[:n]
def ids(now,prev='',bot='',role=''):
    "[CLS] query: now [SEP] role [SEP] prev [SEP] bot [SEP]; only the words said now are pooled, read in the light of the rest"
    a=[0]+enc1('query: '+now,48)+[2]; k=len(a)
    if role: a+=enc1(ROLE[role],4)+[2]
    if prev: a+=enc1(prev,22)+[2]
    if bot: a+=enc1(bot,24)+[2]
    return a,k
class Net(nn.Module):
    def __init__(s,e): super().__init__(); s.e=e; s.d=nn.Dropout(.1); s.h=nn.ModuleList([nn.Linear(384,len(V[h])) for h in H]); s.act=nn.Linear(384,len(ACT)); s.tone=nn.Linear(384,len(TONE)); s.q=nn.Linear(384,384); s.c=nn.Linear(384,384)
    def pool(s,b):
        if len(b)>12:
            o=sorted(range(len(b)),key=lambda i:len(b[i][0])); m=len(b)//3; g=[o[:m],o[m:2*m],o[2*m:]]; y=torch.cat([s.pool1([b[i] for i in q]) for q in g]); return y[torch.tensor([o.index(i) for i in range(len(b))])]
        return s.pool1(b)
    def pool1(s,b):
        n=max(len(a) for a,_ in b); x=torch.tensor([a+[1]*(n-len(a)) for a,_ in b]); m=torch.tensor([[1]*len(a)+[0]*(n-len(a)) for a,_ in b]); p=torch.tensor([[1.]*k+[0.]*(n-k) for _,k in b])
        h=s.e(input_ids=x,attention_mask=m).last_hidden_state; return (h*p[...,None]).sum(1)/p.sum(1,keepdim=True)
    def heads(s,h): h=s.d(h); return [k(h) for k in s.h],s.act(h),s.tone(h)
    def qv(s,h): return F.normalize(s.q(h),dim=1)
    def cv(s,ts): return F.normalize(s.c(s.pool([((lambda a:(a,len(a)))([0]+enc1('passage: '+t,40)+[2])) for t in ts])),dim=1)
def build():
    e=AutoModel.from_pretrained(E5,dtype=torch.float32); n=Net(e); c=torch.load(U+'m3.pt'); sd=c['sd']; w=e.embeddings.word_embeddings.weight.data; w[torch.tensor(c['keep'])]=sd.pop('e.embeddings.word_embeddings.weight')
    r=n.load_state_dict(sd,strict=False); assert all(k.startswith(('act','tone','q.','c.','e.embeddings.word')) for k in r.missing_keys),r.missing_keys
    for l in(n.q,n.c): nn.init.eye_(l.weight); nn.init.zeros_(l.bias)
    e.embeddings.word_embeddings.weight.requires_grad=False; return n
SUBJ={'s_'+k:v for k,v in SUB.items()}
def ctext(k,r=None):
    if k in SUBJ: return r.choice(SUBJ[k]) if r else SUBJ[k]
    t=CARD[k]['text']; v=[x for x in t.values()]+[CARD[k]['name']]
    return r.choice(v) if r else v
def cmat(net,ks):
    out=[]
    with torch.no_grad():
        for k in ks:
            v=ctext(k); out.append(F.normalize(net.cv(v[:10]).mean(0),dim=0))
    return torch.stack(out)
if __name__=='__main__':
    OUT=sys.argv[1]; STEPS=int(sys.argv[2]); BS=36; SHARE=float(sys.argv[3])
    g3=lambda t:{t[i:i+3] for i in range(len(t)-2)}
    EX=[]
    for f in glob.glob('/home/claude/exam_sealed/*.tsv'):
        for p in rd(f):
            i=p[2:5] if '_d' in os.path.basename(f) else p[2:3]
            if not os.path.basename(f).startswith('judge'): EX+=[g3(x.lower()) for x in (i[2:] if len(i)==3 else i) if len(x)>12]
    EX+=[g3(p[1].lower()) for p in rd('/home/claude/small/r7/probe/probe.tsv') if len(p[1])>12]
    near=lambda t:(lambda a:len(t)>12 and any(len(a&b)>=.75*len(a|b) for b in EX))(g3(t.lower()))
    fixd={r[0]:r for f in glob.glob(U+'v2/audit/done*.tsv') for r in rd(f)}; P={k:{} for k in('new','old','tmp','card','dia')}
    def add(k,lg,z): P[k].setdefault(lg,[]).append(z)
    n=d=0
    CARD.clear(); CARD.update(json.load(open('cards_all.json')))
    def lab(v): return [V[h].index(x) for h,x in zip(H,v)]
    for f in glob.glob(U+'v2/free/*.tsv'):
        for p in rd(f):
            if len(p)==9 and all(p[2+i] in V[h] for i,h in enumerate(H)):
                if near(p[1]): d+=1
                else: add('new',p[0],(p[1],lab(p[2:9]))); n+=1
    for f in glob.glob('/home/claude/small/r7/gap/*.tsv'):
        for p in rd(f):
            if len(p)==9 and all(p[2+i] in V[h] for i,h in enumerate(H)):
                if near(p[1]): d+=1
                else: P.setdefault('gap',{}).setdefault(p[0],[]).append((p[1],lab(p[2:9]))); n+=1
    for r in rd(U+'v2/old.tsv'):
        r=fixd.get(r[0],r); w=r[9]
        if near(r[2]): d+=1; continue
        add('tmp' if '{when}' in r[2] or int(r[0])>=5843 else 'old',r[1],(r[2],[V[h].index(r[3+i]) if r[3+i] in V[h] else 0 for i,h in enumerate(H)])); n+=1
    for f in glob.glob('free/*.tsv')+glob.glob('/home/claude/small/r8/free/*.tsv'):
        for p in rd(f):
            if near(p[1]): d+=1; continue
            assert not CARD[p[2]]['hold'],p[2]
            add('card',p[0],(p[1],p[2],TONE.index(p[3]))); n+=1
    for f in glob.glob('dia/*.tsv')+glob.glob('/home/claude/small/r8/dia/*.tsv'):
        for p in rd(f):
            if near(p[3]): d+=1; continue
            add('dia',p[0],(p[3],p[1],p[2],ACT.index(p[4]),TONE.index(p[5]),lab(p[6:13]))); n+=1
    MIS={}
    for f in glob.glob(U+'v2/mis/*.tsv'):
        for p in rd(f):
            if len(p)==2 and p[0] and p[1] and p[0]!=p[1]: MIS.setdefault(os.path.basename(f)[:-4],{}).setdefault(p[0].lower().strip(),[]).append(p[1].strip())
    print('rows',n,'dropped near an exam',d,{k:sum(map(len,v.values())) for k,v in P.items()},flush=True)
    def mis(lg,t,r):
        m=MIS.get(lg,{}); w=t.split(); c=[i for i,x in enumerate(w) if x.lower().strip('?,.؟،।') in m]
        if c and r.random()<.2: i=r.choice(c); w[i]=r.choice(m[w[i].lower().strip('?,.؟،।')])
        return ' '.join(w)
    AND={'ur-Latn':['aur ','acha ',''],'ur':['اور ',''],'hi':['और ',''],'en':['and ','what about ',''],'sd':['۽ ',''],'ar':['و',''],'fa':['و ',''],'bn':['আর ',''],'id':['kalau ','terus ','']}
    def fill(lg,z,r):
        t,l=z; s=SC[lg]; a,b=r.sample(N[s],2); l=list(l); role=''
        if '{when}' in t:
            w=r.choice(['none','none']+V['when'][1:]); t=t.replace('{when}',r.choice(W[lg][w].split('|')) if w!='none' else ''); l[6]=V['when'].index(w if l[0]==0 else 'none')
        if '{company}' in t and '{name}' not in t: role='supplier'
        elif '{name}' in t and '{company}' not in t: role='staff' if V['about'][l[1]]=='staff' else 'customer'
        for k,v in (('{name2}',b),('{name}',a),('{item}',r.choice(G[s])),('{company}',r.choice(K[s])),('{village}',r.choice(P_[s])),('{n}',str(r.choice([150,300,500,1000,1500,2000,5000,12000,20000,50000])))): t=t.replace(k,v)
        return re.sub(r'\s+',' ',t).strip(),l,role if r.random()<.6 else ''
    from lib import P as P_
    ws=dict(zip(['ur-Latn','ur','hi','en','sd','ar','fa','bn','id'],[25,14,11,11,9,9,8,7,7])); CK=[k for k in CARD if not CARD[k]['hold']]; SK=list(SUBJ)
    none=lambda door:[V['door'].index(door)]+[0]*6
    make=maker(P,fill,V,ACT,W,near)
    def sample(r):
        if r.random()<SHARE:
            lg=r.choices(list(P['new']),[ws[x] for x in P['new']])[0]; t,pv,bt,ro,l,a=make(lg,r); cd=None
            if l[0]=='card': cd=l[1]; l=none(CARD[cd]['door'])
            return ids(noise(lg,mis(lg,t,r),r),pv,bt,ro),l,a,-100,cd
        k=r.choices(['new','old','tmp','card','dia','gap'],[.16,.08,.05,.29,.24,.18])[0]; lg=r.choices(list(P[k]),[ws[x] for x in P[k]])[0]; z=r.choice(P[k][lg])
        if k=='card': # meaning of a page, an idea, a kind of talk
            t=noise(lg,mis(lg,z[0],r),r); dr=r.choice(P['dia'][lg]) if r.random()<.25 else None
            return ids(t,*(dr[1:3] if dr else ())),none(CARD[z[1]]['door']),0 if dr else -100,z[2],z[1]
        if k=='dia':
            if r.random()<.25: # a bare period after any question of the book changes only the period
                y=r.choice(P[r.choice(['new','old'])][lg])
                if y[1][0]==0 and y[1][6]==0:
                    t,l,ro=fill(lg,y,r); w=r.choice(V['when'][1:]); l[6]=V['when'].index(w); return ids(r.choice(AND[lg])+r.choice(W[lg][w].split('|')),t,z[2],ro),l,ACT.index('change'),-100,None
            return ids(noise(lg,mis(lg,z[0],r),r),z[1],z[2]),z[5],z[3],z[4],None
        t,l,ro=fill(lg,z,r); t=noise(lg,mis(lg,t,r),r); dr=r.choice(P['dia'][lg]) if r.random()<.25 else None
        s='s_'+(V['about'][l[1]] if l[0]==0 else V['door'][l[0]])
        return ids(t,*(dr[1:3] if dr else ('','')),ro),l,0 if dr else -100,-100,s if r.random()<.15 else None
    net=build(); net.load_state_dict(torch.load('gap.pt'),strict=False); ema=copy.deepcopy({k:v for k,v in net.state_dict().items() if 'word_emb' not in k})
    lay=[p for q,p in net.named_parameters() if q.startswith('e.') and p.requires_grad]; hd=[p for q,p in net.named_parameters() if not q.startswith('e.')]
    opt=torch.optim.AdamW([{'params':lay,'lr':3e-5},{'params':hd,'lr':2e-4}],weight_decay=.01); sch=torch.optim.lr_scheduler.LambdaLR(opt,lambda s:min(1,(s+1)/100)*max(.03,1-s/STEPS))
    ce=nn.CrossEntropyLoss(label_smoothing=.03); cx=nn.CrossEntropyLoss(); r=random.Random(6); s0=0; t0=time.time()
    if os.path.exists(OUT+'.ck'):
        c=torch.load(OUT+'.ck',weights_only=False); net.load_state_dict(c['n'],strict=False); ema=c['ema']; opt.load_state_dict(c['o']); sch.load_state_dict(c['s']); s0=c['i']; r=random.Random(s0); print('resumed',s0,flush=True)
    for s in range(s0+1,STEPS+1):
        b=[sample(r) for _ in range(BS)]; h=net.pool([z[0] for z in b]); q,a,t=net.heads(h); g=torch.tensor([z[1] for z in b]); L=sum(ce(q[j],g[:,j])*w for j,w in enumerate((1.5,1.8,1.1,1,1.3,1,.8)))
        ya=torch.tensor([z[2] for z in b]); yt=torch.tensor([z[3] for z in b])
        if (ya>=0).any(): L=L+1.5*cx(a,ya)
        if (yt>=0).any(): L=L+.5*cx(t,yt)
        pos=sorted({z[4] for z in b if z[4]}); cards=pos+r.sample([k for k in CK+SK if k not in pos],min(10,len(CK)))
        iq=[i for i,z in enumerate(b) if z[4]]; y=torch.tensor([cards.index(b[i][4]) for i in iq]); sc=net.qv(h[iq])@net.cv([ctext(k,r) for k in cards]).T/.05
        for a_,i in enumerate(iq): # a subject's card and a page on the same matter are not each other's wrong answer
            own=b[i][4].startswith('s_')
            for c_,k in enumerate(cards):
                if k!=b[i][4] and k.startswith('s_')!=own and not(k in('s_help','s_term','s_talk','s_outside') and CARD.get(b[i][4],{}).get('door')!=k[2:]): sc[a_,c_]=sc[a_,c_]-1e4
        L=L+1.2*cx(sc,y); L.backward(); nn.utils.clip_grad_norm_([p for p in net.parameters() if p.requires_grad],1); opt.step(); sch.step(); opt.zero_grad()
        if s%4==0:
            for k_,v in net.state_dict().items():
                if k_ in ema: ema[k_]=ema[k_].mul_(.985).add_(v,alpha=.015) if v.dtype.is_floating_point else v.clone()
        if s in(10,50) or s%200==0: print(s,STEPS,round(L.item(),3),round(time.time()-t0),flush=True)
        if s==STEPS//4: torch.save(ema,OUT+'.q.pt')
        if s%400==0: torch.save({'n':{k:v for k,v in net.state_dict().items() if 'word_emb' not in k},'ema':ema,'o':opt.state_dict(),'s':sch.state_dict(),'i':s},OUT+'.ck')
    torch.save(ema,OUT+'.pt'); print('done',round(time.time()-t0),flush=True)
