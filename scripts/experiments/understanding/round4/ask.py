# how often can it answer straight away, and how often is that wrong: exam 3 (500) and the new probe, by model
from eval5 import *
S3=[(p[2],p[3:10]) for p in rd('/home/claude/exam_sealed/exam3.tsv')]; PR=[(p[1],p[2:9]) for p in rd('/home/claude/small/r7/probe/probe.tsv')]; KS=list(CARD)
for m in sys.argv[1:]:
    net=build(); net.load_state_dict(torch.load(m),strict=False); net.eval(); cm=cmat(net,KS)
    for nme,S in(('exam3',S3),('probe',PR)):
        A=read(net,cm,KS,[(t,) for t,_ in S]); G_=[[x.split('|') for x in g] for _,g in S]; R=[(a['sure'],*mean_right(a,g,[]),mean_right(a,g,[],3)[0]) for a,g in zip(A,G_)]
        print(m,nme,'first',sum(r[1] for r in R),'three',sum(r[3] for r in R),'side wrong',sum(r[2] for r in R),'of',len(R),'| straight answers at sure>=t:',[(t,sum(r[0]>=t for r in R),'wrong',sum(r[0]>=t and not r[1] for r in R),'side',sum(r[0]>=t and r[2] for r in R)) for t in(.6,.7,.8,.85,.9)],flush=True)
