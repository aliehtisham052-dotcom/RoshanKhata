# The answer's fields are chosen together: a subject that fixes the side (FIELDS2) cannot carry another (1 Jan 2027, class A of the postmortem)
import numpy as np
from lib import V,H
FIX=dict(sale='in',purchase='out',expense='out',profit='none',cash='none',expiry='none',stock='none',order='none',scheme='none',customer='none'); FIX['return']='none'
FREE=dict(balance=('in','out','none'),payment=('in','out'),cheque=('in','out'),price=('in','out'),instalment=('in','out'),promise=('in','out'),staff=('none','out'))
T=[]
for d in V['door']:
    if d!='book': T+=[(d,'none','none','none',s,'no') for s in (('in','out','none') if d=='do' else ('none',))]
    else:
        for a in V['about'][1:]:
            for w in V['want'][1:]:
                if w=='rate' and a!='price': continue
                for p in V['pick']:
                    for s in ((FIX[a],) if a in FIX else FREE[a]): T+=[(d,a,w,p,s,n) for n in V['not']]
IX=np.array([[V[H[j]].index(t[j]) for j in range(6)] for t in T])
def decode(lp):
    "lp: seven log-probability rows; the best whole answer, and how sure of it against every other that means something else"
    s=sum(lp[j][IX[:,j]] for j in range(6)); b=int(s.argmax()); m=s-s.max(); pr=np.exp(m); pr/=pr.sum()
    o=np.argsort(-s)[:6]
    return {**{H[j]:T[b][j] for j in range(6)},'when':V['when'][int(lp[6].argmax())] if T[b][0]=='book' else 'none'},float(pr[b]),[T[k] for k in o]
