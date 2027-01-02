import sys; sys.path.insert(0,'/home/claude/small/r9'); from think import *
torch.manual_seed(1); STEPS=int(sys.argv[1]); OUT=sys.argv[2]; BQ=12; NC=4
DEV,R=pickle.load(open(D+'c.pkl','rb'))
tx=lambda m,c: ct(c) if c else mt(m)
def pair(t,role,m,c): a=[0]+enc1('query: '+t,48)+[2]+(enc1(ROLE[role],4)+[2] if role else [])+[2]+enc1(tx(m,c),56)+[2]; return a,len(a)
net=load(['soup.pt']); net.e.embeddings.word_embeddings.weight.requires_grad=False; net.r=nn.Linear(384,1); nn.init.zeros_(net.r.weight); nn.init.zeros_(net.r.bias)
lay=[p for q,p in net.named_parameters() if q.startswith('e.') and p.requires_grad]; opt=torch.optim.AdamW([{'params':lay,'lr':4e-5},{'params':net.r.parameters(),'lr':1e-3}],weight_decay=.01); sch=torch.optim.lr_scheduler.LambdaLR(opt,lambda s:min(1,(s+1)/60)*max(.05,1-s/STEPS))
def score(ps):
    o=sorted(range(len(ps)),key=lambda i:len(ps[i][0])); y=np.zeros(len(ps))
    with torch.no_grad():
        for i in range(0,len(o),64): y[o[i:i+64]]=net.r(net.pool1([ps[j] for j in o[i:i+64]]))[:,0].numpy()
    return y
def dev(s):
    net.eval(); Z=[(k,z,c[:NC]) for k in DEV for z,c in DEV[k]]; f=score([pair(z[0],z[3],m,c) for k,z,cs in Z for _,m,c in cs]); i=0; X=[]
    for k,z,cs in Z:
        g=[x.split('|') for x in z[4]]; y=f[i:i+len(cs)]; i+=len(cs); y=y-np.logaddexp.reduce(y); X.append((k,np.array([q[0] for q in cs]),y,[right(q[1],q[2],g,z[5]) for q in cs]))
    def tot(a,idx):
        c=Co.Counter()
        for j in idx: k,p,y,r=X[j]; b=int(np.argmax(p+a*y)); c[k]+=r[b][0]; c['all']+=r[b][0]; c['side']+=r[b][1]
        return c
    G=(0,.1,.2,.3,.5,.7,1,1.5,2.5,1000); n=range(len(X)); h=[[j for j in n if j%2==q] for q in(0,1)]; b=[max(G,key=lambda a:tot(a,h[q])['all']) for q in(0,1)]
    print('DEV',s,{a:tot(a,n)['all'] for a in G},'| base',dict(tot(0,n)),'| honest halves',b,dict(tot(b[0],h[1])+tot(b[1],h[0])),flush=True); net.train()
r=random.Random(3); gold=lambda q:(q[1],q[2]); R0=len(R); TS=set(dec.T); R=[q for q in R if len(q[3])>=NC-1 and (q[2] or (q[1][0] in('book','do') and tuple(q[1]) in TS))]; [tx(m,c) for q in R for m,c in [q[1:3]]+[n[:2] for n in q[3]]]; print('lessons used',len(R),'of',R0,flush=True)
# a lesson where the first model went wrong is drawn more often
wt=[2.5 if q[3] and q[3][0][2]>-.9 else 1. for q in R]; cum=np.cumsum(wt).tolist(); t0=time.time(); net.train(); al=0
for s in range(1,STEPS+1):
    b=r.choices(R,cum_weights=cum,k=BQ); ps=[]
    for t,m,c,neg in b: ps.append(pair(t,'',(*m[:5],m[5]),c)); ps+=[pair(t,'',n[0],n[1]) for n in neg[:NC-1]]
    y=net.r(net.d(net.pool(ps))).view(BQ,NC); L=F.cross_entropy(y,torch.zeros(BQ,dtype=torch.long)); L.backward(); nn.utils.clip_grad_norm_(net.parameters(),1); opt.step(); sch.step(); opt.zero_grad(); al=L.item() if s==1 else .98*al+.02*L.item()
    if s in(10,100) or s%100==0: print(s,round(al,3),round(time.time()-t0),flush=True)
    if s%400==0: dev(s); torch.save({k:v for k,v in net.state_dict().items() if 'word_emb' not in k},D+OUT+'.pt')
