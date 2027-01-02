# what real people say when they correct themselves or the assistant (PRESTO, Google, CC BY 4.0)
import json,re,collections as C
R=[json.loads(l) for l in open('/home/claude/small/src/presto_train.jsonl') if '"hi-IN"' in l or '"en-US"' in l]
MK={'hi-IN':set('नहीं नही ना सॉरी माफ मतलब रुको बल्कि ओह अरे उफ़ उफ गलत'.split()),'en-US':set('no not wait sorry mean meant actually oops instead rather scratch'.split())}
w=lambda t:re.sub(r"[,.?!।;:\-–]",' ',t).lower().split()
for l in MK:
    B=C.Counter(); T=C.Counter(); S=C.Counter(); ex=C.defaultdict(list)
    for x in R:
        m=x['metadata']
        if m['locale']!=l: continue
        ph=m['linguistic_phenomena']; u=w(x['inputs'])
        if ph=='cancel-action': S[' '.join(u)]+=1
        if ph in('within-turn-correction','correct-argument','correct-action'):
            i=[k for k,t in enumerate(u) if t in MK[l]]
            if i:
                a,b=i[0],i[0]
                for k in i[1:]:
                    if k-b<=3: b=k
                (B if ph=='within-turn-correction' else T)[' '.join(u[a:b+1])]+=1
                if ph!='within-turn-correction': ex[' '.join(u[a:b+1])].append(x['inputs'])
    print(l,'within:',B.most_common(45)); print('next turn:',T.most_common(40)); print('cancel:',S.most_common(90)); print([v[0] for v in list(ex.values())[:25]])
