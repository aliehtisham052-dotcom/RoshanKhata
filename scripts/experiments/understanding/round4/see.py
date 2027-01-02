import sys; sys.path.insert(0,'/home/claude/small/r9'); from think import *
DEV,R=pickle.load(open(D+'c.pkl','rb'))
f=lambda q:('/'.join(x for x in q[1] if x not in('none','no')) if not q[2] else q[2])
for k in('exam5','exam3'):
    c=Co.Counter(); ex=[]
    for z,cs in DEV[k]:
        g=[x.split('|') for x in z[4]]; r=[right(q[1],q[2],g,z[5])[0] for q in cs]
        if r[0]: continue
        if True not in r: c['not in six']+=1; continue
        j=r.index(True); a,b=cs[0],cs[j]; d=[h for h,x,y in zip(H,a[1],b[1]) if w_(x)!=w_(y)]; d=['page'] if not d else d; c['+'.join(d)]+=1; ex.append((z[0],f(a),'->',f(b),round(a[0]-b[0],1)))
    print(k,c.most_common()); [print(*e,sep=' | ') for e in ex[:45]]
