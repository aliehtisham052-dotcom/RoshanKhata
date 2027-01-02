# teacher test: big reader's linear heads, our small model, and both together, on exams 3 and 4 (book questions, six fields)
from eval5 import *
b=torch.load('big.pt'); X,Z,Z3=b['X'],b['Z'],b['Z3']; mu,sd=X.mean(0),X.std(0); X=(X-mu)/sd; Z=(Z-mu)/sd; Z3=(Z3-mu)/sd; torch.manual_seed(1)
LP={}
for wd in(1e-3,1e-2):
    L=nn.ModuleList([nn.Linear(X.shape[1],len(V[h])) for h in H[:6]]); Y=torch.tensor([[V[h].index(v) for h,v in zip(H,y)] for y in b['y']]); op=torch.optim.AdamW(L.parameters(),lr=1e-3,weight_decay=wd*100); 
    for ep in range(14):
        for i in torch.randperm(len(X)).split(256):
            op.zero_grad(); l=sum(F.cross_entropy(f(F.dropout(X[i],.3)),Y[i,j]) for j,f in enumerate(L)); l.backward(); op.step()
    LP[wd]=[[f(z).log_softmax(1).detach().numpy() for f in L] for z in(Z,Z3)]
net=build(); net.load_state_dict(torch.load('real.pt'),strict=False); net.eval()
def small(T):
    o=[]
    with torch.no_grad():
        for i in range(0,len(T),48): q,_,_=net.heads(net.pool([ids(t) for t in T[i:i+48]])); o.append([x.log_softmax(1).numpy() for x in q])
    return [np.concatenate([y[j] for y in o]) for j in range(7)]
S4=rd('/home/claude/exam_sealed/exam4_s.tsv'); S3=rd('/home/claude/exam_sealed/exam3.tsv'); print('exam3 columns',len(S3[0]),[x if i!=2 else '..' for i,x in enumerate(S3[0])])
for nme,S,k,off in(('exam4',S4,0,5),('exam3',S3,1,int(sys.argv[1]) if len(sys.argv)>1 else 5)):
    s=small([p[2] for p in S]); G_=[[x.split('|') for x in p[off:off+7]] for p in S]; idx=[i for i,g in enumerate(G_) if g[0][0] in('book','do')]
    for lab,w,wd in[('small alone',0,1e-3)]+[(f'small + big x{w} wd{wd}',w,wd) for wd in LP for w in(.3,.6,1.)]+[('big alone',None,1e-2)]:
        n=m=sd_=0
        for i in idx:
            Q=[LP[wd][k][j][i] if w is None else s[j][i]+w*LP[wd][k][j][i] for j in range(6)]+[s[6][i]]; d,u,top=decode(Q); a=dict(**d,top=[tuple(t) for t in top],cards={}); n+=mean_right(a,G_[i],[])[0]; m+=mean_right(a,G_[i],[],3)[0]; sd_+=mean_right(a,G_[i],[])[1]
        print(nme,lab,n,'of',len(idx),'in three',m,'side wrong',sd_,flush=True)
