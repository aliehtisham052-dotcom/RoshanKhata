from eval5 import *
J=json.load(open('r5.pt.exam4.json')); S=rd('/home/claude/exam_sealed/exam4_s.tsv')
for t in(0,.6,.7,.8,.85,.9,.95):
    n=r=s=w=0
    for p,a in zip(S,J):
        if a['door'] not in('book','do') or a['sure']<t: continue
        a['top']=[tuple(x) for x in a['top']]; ok,sd=mean_right(a,[x.split('|') for x in p[5:12]],[]); n+=1; r+=ok; s+=sd
    print(t,'answers from the book',n,'right',r,f'{100*r/max(n,1):.1f}%','side wrong',s)
