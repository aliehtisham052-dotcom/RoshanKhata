from eval5 import *
S=rd('/home/claude/small/r7/probe/probe.tsv'); KS=list(CARD)
for m in sys.argv[1:]:
    net=build(); net.load_state_dict(torch.load(m),strict=False); net.eval(); A=read(net,cmat(net,KS),KS,[(p[1],) for p in S]); c=Co.Counter()
    for k,(p,a) in enumerate(zip(S,A)):
        g=[x.split('|') for x in p[2:9]]; part='opposite side' if k<180 else 'opposite not' if k<240 else 'rare kinds'
        for t in(1,3): c[part,t]+=mean_right(a,g,[],t)[0]; c['all',t]+=mean_right(a,g,[],t)[0]
        c['side wrong']+=mean_right(a,g,[])[1]; c['not wrong']+=a['not'] not in g[5]
    print(m,len(S),dict(c),flush=True)
