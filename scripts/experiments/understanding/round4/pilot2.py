# same sentences, same steps: numbered classes only (heads) against meaning cards + sentences; nothing hidden
import sys,re
MODE=sys.argv[1]; s=open('pilot.py').read().replace("HOLD=sys.argv[1].split(','); STEPS=int(sys.argv[2])","HOLD=[]; STEPS=700")
if MODE=='heads':
    s=s.replace("ALL=list(C)","W0=torch.nn.Parameter(F.normalize(torch.randn(len(C),384),dim=1)); ALL=list(C)")
    s=s.replace("cv=torch.stack([F.normalize(emb(C[c],'passage: ').mean(0),dim=0) for c in ALL])","cv=F.normalize(W0,dim=1)")
    s=s.replace("k=emb([r.choice(C[c]) for c in SEEN],'passage: ')","k=F.normalize(W0,dim=1)")
    s=s.replace("opt=torch.optim.AdamW([p for p in net.parameters() if p.requires_grad],lr=5e-5,weight_decay=.01)","opt=torch.optim.AdamW([{'params':[p for p in net.parameters() if p.requires_grad]},{'params':[W0]}],lr=5e-5,weight_decay=.01)")
    s=s.replace("for g in opt.param_groups: g['lr']=5e-5*min(1,s/50)*max(.05,1-s/STEPS)","for g,b_ in zip(opt.param_groups,(5e-5,2e-3)): g['lr']=b_*min(1,s/50)*max(.05,1-s/STEPS)")
s=s.replace("for n,S in (('exam3 subjects it was taught',[s for s in EX if s[2][0] not in HOLD]),('exam3 never taught',[s for s in EX if s[2][0] in HOLD]),('400 never taught',H_)):","for n,S in (('exam3 all',EX),):")
exec(s)
