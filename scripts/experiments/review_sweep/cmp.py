import sys,re
# cmp.py base new : lists readings that changed; marks DRAFT changes
def load(p):
    out=[]
    for l in open(p,encoding='utf-8').read().split('\n'):
        if '\t=> ' in l:
            s,r=l.split('\t=> ',1); out.append((s,r))
    return out
a=load(sys.argv[1]); b=load(sys.argv[2])
assert len(a)==len(b),(len(a),len(b))
def drafts(r): return re.findall(r'Entry\((\d+),(GAVE|GOT),(\[[^\]]*\])',r)
n=0;bad=0
for (s,x),(_,y) in zip(a,b):
    if x==y: continue
    n+=1
    dx,dy=drafts(x),drafts(y)
    tag='DRAFT' if dx!=dy and dy and 'DYM' not in y else 'other'
    if tag=='DRAFT': bad+=1
    print(f'{tag}\t{s}\n\tBASE {x}\n\tNEW  {y}')
print(f'# changed {n}, draft-changes {bad}',file=sys.stderr)
