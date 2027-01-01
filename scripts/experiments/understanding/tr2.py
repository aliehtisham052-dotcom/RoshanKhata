import sys,random,time,json,torch,torch.nn as nn,re,glob
from lib import *; from tokenizers import Tokenizer; from transformers import AutoModel
torch.manual_seed(1);random.seed(1);torch.set_num_threads(2)
out=sys.argv[1]; STEPS=int(sys.argv[2])
R='/home/claude/rk_repo/';B=R+'shared/src/jvmSharedTest/resources/hudhud/'
T,bad=templates(); r0=random.Random(7); r0.shuffle(T); nv=max(300,len(T)//20); VA,TR=T[:nv],T[nv:]
M=dict(to_get='bal_total',to_give='bal_sup_total',who_owes_most='bal_most',party_balance='bal_person',party_last_payment='pay_last',party_phone='cus_phone',count_customers='cus_count',goods_stock='stock_item',goods_price='price_item',goods_sold='sale_item_qty',goods_buyers='sale_item_who',goods_suppliers='pur_item_who',low_stock='stock_low',expiring='exp_which',profit='profit_total',sales_today='sale_total',sales_period='sale_total',staff_salary='staff_pay',cheques_status='chq_in',returns_today='ret_total',collected='pay_total',drawer='cash_now',not_paid='pay_not',party_promise='pro_when',deliveries='ord_come',who_are_you='talk_who',abilities='talk_who',maker='talk_who',bye='talk_bye',thanks='talk_bye',praise='talk_bye',hello='talk_hi',salaam='talk_hi',how_are_you='talk_hi',help_howto='help_how',privacy='help_safe',backup_status='help_safe',languages='help_set',entry_gave='do_gave',entry_got='do_got')
MASK=[h in('want','when') for h in H]
bank=[]
for i,l in enumerate(open(B+'bank.tsv',encoding='utf-8')):
    c,t=l.rstrip('\n').split('\t')[:2]
    if c in M: bank.append((t,[-100 if m and L[M[c]]['door']=='book' else v for v,m in zip(LAB(M[c],'none'),MASK)]))
print('templates',len(T),'bad',bad,'bank',len(bank),flush=True)
langs={}
for t in TR: langs.setdefault(t[0],[]).append(t)
ws=dict(zip(['ur-Latn','ur','hi','en','sd','ar','fa','bn','id'],[28,15,11,11,8,7,7,7,7]))
def sample(r):
    if r.random()<0.12: t,l=r.choice(bank); return t,l
    lg=r.choices(list(langs),[ws[k] for k in langs])[0]; _,c,t=r.choice(langs[lg]); t,w=fill(lg,c,t,r); return noise(lg,t,r),LAB(c,w)
tok=Tokenizer.from_file('/home/claude/small/e5/tokenizer.json'); tok.no_padding(); ids=lambda t:tok.encode('query: '+t).ids[:48]
use=set(range(4)); rr=random.Random(3)
for lg,c,t in T:
    for _ in range(3): use.update(ids(noise(lg,fill(lg,c,t,rr)[0],rr)))
for t,_ in bank: use.update(ids(t))
for f in glob.glob(R+'app/src/main/res/values*/strings*.xml'):
    for s in re.findall(r'>([^<]+)<',open(f,encoding='utf-8').read()): use.update(tok.encode(s).ids)
# the plainest pieces of every script, so an unseen word is never lost whole
for k,i in tok.get_vocab().items():
    if len(k.replace('\u2581',''))<=2 or i<12000: use.add(i)
keep=sorted(use); new={k:i for i,k in enumerate(keep)}
enc=AutoModel.from_pretrained('/home/claude/small/e5',dtype=torch.float32); E=enc.embeddings.word_embeddings.weight.data[keep]
enc.resize_token_embeddings(len(keep)); enc.embeddings.word_embeddings.weight.data=E.clone()
class N(nn.Module):
    def __init__(s): super().__init__(); s.e=enc; s.d=nn.Dropout(.1); s.h=nn.ModuleList([nn.Linear(384,len(V[h])) for h in H])
    def forward(s,x,m):
        h=s.e(input_ids=x,attention_mask=m).last_hidden_state; h=s.d((h*m[...,None]).sum(1)/m.sum(1,keepdim=True)); return tuple(k(h) for k in s.h)
net=N(); print('vocab',len(keep),'M',round(sum(p.numel() for p in net.parameters())/1e6,1),flush=True)
def bt(ts):
    a=[[new.get(i,3) for i in ids(t)] for t in ts]; n=max(map(len,a))
    return torch.tensor([b+[1]*(n-len(b)) for b in a]),torch.tensor([[1]*len(b)+[0]*(n-len(b)) for b in a])
vr=random.Random(9); VS=[(lg,c)+fill(lg,c,t,vr) for lg,c,t in VA]
def ev(ts):
    net.eval(); o=[]
    with torch.no_grad():
        for i in range(0,len(ts),64): o+=list(zip(*[q.argmax(1).tolist() for q in net(*bt(ts[i:i+64]))]))
    net.train(); return o
def report():
    o=ev([v[2] for v in VS]); g=[LAB(v[1],v[3]) for v in VS]
    print('UNSEEN TEMPLATES',{h:round(100*sum(a[i]==b[i] for a,b in zip(o,g))/len(g),1) for i,h in enumerate(H)},'all but when',round(100*sum(all(a[i]==b[i] for i in range(6)) for a,b in zip(o,g))/len(g),1),flush=True)
bs=48; dec=[p for n,p in net.e.named_parameters()]
opt=torch.optim.AdamW([{'params':dec,'lr':6e-5},{'params':net.h.parameters(),'lr':1e-3}],weight_decay=.01)
sch=torch.optim.lr_scheduler.LambdaLR(opt,lambda s:min(1,(s+1)/150)*max(.03,1-s/STEPS))
ce=nn.CrossEntropyLoss(ignore_index=-100,label_smoothing=.03); r=random.Random(5); t0=time.time()
for s in range(1,STEPS+1):
    b=[sample(r) for _ in range(bs)]; b.sort(key=lambda z:len(z[0])); x,m=bt([z[0] for z in b]); g=torch.tensor([z[1] for z in b]); q=net(x,m)
    Lo=sum(ce(q[j],g[:,j])*(1.5 if H[j] in('door','about') else 1) for j in range(len(H)) if (g[:,j]>=0).any())
    Lo.backward(); nn.utils.clip_grad_norm_(net.parameters(),1); opt.step(); sch.step(); opt.zero_grad()
    if s==50 or s%250==0: print(s,STEPS,round(Lo.item(),3),round(time.time()-t0),flush=True)
    if s%750==0: report(); torch.save({'sd':net.state_dict(),'keep':keep},out+'.pt')
torch.save({'sd':net.state_dict(),'keep':keep},out+'.pt'); report()
def exam(path,dst):
    S=[l.rstrip('\n').split('\t') for l in open(path,encoding='utf-8')]
    with open(dst,'w',encoding='utf-8') as f:
        for x,p in zip(S,ev([x[2] for x in S])): f.write(x[0]+'\t'+json.dumps({h:V[h][p[i]] for i,h in enumerate(H)})+'\n')
exam('/home/claude/exam_sealed/exam.tsv',out+'.exam.tsv')
