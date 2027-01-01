# Same rule as score.py. Fixed on 1 Jan 2027 before the exam was written or any answer to it known.
# A row is right when: door is right; on a book question also about, want, pick, side and not; on "do" also side. 'when' is told apart (the app has its own reader of days).
# who / which / list are one: each is answered with the same rows. A side is a money fault when in is taken for out or out for in.
import sys,json
def main(p):
    o={l.split('\t')[0]:json.loads(l.split('\t')[1]) for l in open(p,encoding='utf-8')}; n=ok=side=wn=wk=tn=tk=0; by={}; miss={}
    show=len(sys.argv)>2
    for l in open('/home/claude/exam_sealed/exam3.tsv',encoding='utf-8'):
        x=l.rstrip('\n').split('\t'); g=dict(zip(['door','about','want','pick','side','not','when'],[v.strip().split('|') for v in x[3:10]])); a=o.get(x[0]) or {}
        w=lambda v:'rows' if v in('who','which','list') else v
        need=['door']+(['about','want','pick','side','not'] if 'book' in g['door'] and a.get('door')=='book' else ['side'] if 'do' in g['door'] and a.get('door')=='do' else [])
        bad=[h for h in need if (w(a.get(h)) not in [w(v) for v in g[h]] if h=='want' else a.get(h) not in g[h])]
        n+=1; ok+=not bad; by.setdefault(x[1],[]).append(not bad); by.setdefault('door '+g['door'][0],[]).append(not bad)
        for h in bad: miss[h]=miss.get(h,0)+1
        if 'side' in bad and {a.get('side'),g['side'][0]}=={'in','out'}: side+=1
        if 'book' in g['door']: wn+=1; wk+=a.get('when') in g['when']
        if show and bad: print(x[0],x[1],x[2],'|',' '.join(f"{h}:{a.get(h)}!={'/'.join(g[h])}" for h in bad))
    print(f'RIGHT {ok}/{n} = {100*ok/n:.1f}%  money side wrong {side}  when {wk}/{wn}'); print({k:f'{sum(v)}/{len(v)}' for k,v in by.items()}); print('faults',miss)
main(sys.argv[1])
