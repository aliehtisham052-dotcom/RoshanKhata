# the approved film's own pieces and movements, for the phone and the computer: one file, bird.pack
import struct,io,json,sys
from walk2d import *
from film import walkframes,NW3
import film
K=512/560.; Q=82
E=[]      # name, x,y,w,h in the 512 drawing, webp bytes
def add(name,im,dy=0.,q=Q,scale=K):
    a=im[...,3]; ys,xs=np.nonzero(a>.02)
    if len(ys)==0: return
    x0,x1,y0,y1=max(0,xs.min()-2),min(im.shape[1],xs.max()+3),max(0,ys.min()-2),min(im.shape[0],ys.max()+3); c=im[y0:y1,x0:x1]
    w,h=max(2,round((x1-x0)*scale*1.09375)),max(2,round((y1-y0)*scale*1.09375)); c=cv2.resize(c,(w,h),interpolation=cv2.INTER_AREA) if (w,h)!=(x1-x0,y1-y0) else c
    al=c[...,3:]; s=np.where(al>1e-3,c[...,:3]/np.maximum(al,1e-3),0); o=np.dstack([s,al]).clip(0,1); from PIL import Image as I
    b=io.BytesIO(); I.fromarray((o[...,[2,1,0,3]]*255+.5).astype(np.uint8),'RGBA').save(b,'WEBP',quality=q,alpha_quality=88,method=6); E.append((name,x0*K,(y0+dy)*K,(x1-x0)*K,(y1-y0)*K,b.getvalue()))
grid=lambda a,b,s:[round(a+i*s,3) for i in range(int(round((b-a)/s))+1)]
ST_=dict(nO=grid(0,5,.2),nL=grid(3.2,5,.2),nS=grid(.125,1,.125),nC=grid(.125,1,.125)+[1.1,1.2,1.3],fO=grid(0,4,.2),fW=grid(2.2,3,.2))
ang={}
def tipang(c,sd,u):
    KK=CH[c] if sd=='n' else CH[c][:5]; piv=PN if sd=='n' else PF; T_={'STAND':AC,'SALAAM':SC,'COUNT':CC,'POINT':NW['POINT']} if c in'SC' else NW if sd=='n' else FW; i=min(len(KK)-2,int(u)); p=way(T_[KK[i]],T_[KK[i+1]],u-i,None if c in'SC' and KK[i+1]!='POINT' else piv); return p
for k,us in ST_.items():
    sd,c=k[0],k[1]; prev=None; A_=[]
    for u in us:
        im=(nearL if sd=='n' else farL)(c,int(round(u*100))); add(f'{k}{int(round(u*1000)):04d}',im,sink(c,sd,u))
        p=tipang(c,sd,u); piv=PN if sd=='n' else PF
        if prev is None: A_.append(0.)
        else:
            d0,d1=prev-piv,p-piv; w=np.linalg.norm(d0,axis=1)*np.linalg.norm(d1,axis=1); cr=(d0[:,0]*d1[:,1]-d0[:,1]*d1[:,0]).sum(); dt=(d0*d1).sum(); A_.append(A_[-1]+math.degrees(math.atan2(cr,dt)))
        prev=p
    ang[k]=[round(a,2) for a in A_]
HEADS=['SALAAM','READ','COUNT','PUZZLED','PONDER','WARN','SOFT']
def hadd(n,H):
    add(n,H); f_=cut(H,FRONT)
    if (f_[...,3]>.05).sum()>30: add(n+'+',f_)
hadd('hSTAND0000',HL['STAND']); hadd('hSTAND0000_1',HL['STAND_HALF']); hadd('hSTAND0000_2',HL['STAND_OPEN']); add('eye',EYE)
for h in HEADS:
    for t in(.125,.25,.375,.5,.625,.75,.875,1.): hadd(f'h{h}{int(t*1000):04d}',headL('STAND',h,int(round(t*100)),0) if t<1 else HL[h])
for h in('SALAAM','SOFT'): hadd(f'h{h}1000_1',HL[h+'_HALF']); hadd(f'h{h}1000_2',HL[h+'_OPEN'])
add('body',BODY); add('bodyUp',BODYB); add('edge',COATEDGE); add('strap',STRAP); add('hole',HOLEB); add('legNear',LEGN); add('legFar',LEGF); add('legNearAir',LEGNA)
for i in(0,2,4,6,8,10,12): add(f'legAir{i:02d}',LEGAIR[i])
# the walk: whole birds, his feet at (282,534) of the 560 drawing
n0=len(E)
for i,k in enumerate((2,4.5,7,9,10.2,12,14.5,17,19)): add(f'wTurn{i:02d}',turnto(k))
for i,t in enumerate((0,.35,.6)): add(f'wJoin{i:02d}',join3(t))
print('walk n',WN:=NW3['n'],NW3.keys()); X=[q*584.6*SC3*K for q in NW3['x']]
E0=len(E); LO=int(sys.argv[1]) if len(sys.argv)>1 else 32
for i in range(LO): add(f'wStep{i:02d}',w3d(i),q=78)
for i in range(10): add(f'wEnd{i:02d}',w3d(94+i),q=78)
X=X[:LO+1]+[X[LO]+X[94+i]-X[94] for i in range(10)]
# the acts, 24 frames a second: near chain,u far chain,u head,t beak lid lean nod dz tail breath rise legs
C_='OLSCW'; H_=['STAND']+HEADS; T={}
def track(ps):
    o=[]
    for p in ps:
        a,b,t=p['head']; h,t=(b,t) if a=='STAND' else (a,1-t) if b=='STAND' else (b,1.); h=h if t>0 else 'STAND'
        o.append([C_.index(p['near'][0]),max(0,p['near'][1]),C_.index(p['far'][0]),max(0,p['far'][1]),H_.index(h),t if h!='STAND' else 0,p.get('beak',0)/2.,p.get('lid',0),p.get('lean',0),p.get('nod',0),p.get('dz',0)*K,p.get('tail',0),p.get('breath',0),-p.get('y',0)*K,p.get('legs',0) or 0,p.get('tuck',0)])
    return o
for n,a in A.items(): T[n]=track(a)
up=dict(near=('O',[(0,0),(.04,4)]),far=('O',[(0,0),(.04,4)]))
T['takeoff']=track(clip(.90,dz=[(0,0),(.08,30),(.76,-4)],lean=[(0,0),(.08,7),(.72,3)],nod=[(0,0),(.1,-6)],tail=[(0,0),(.1,10)],**up))
T['fly']=track([fly(.88+i/24,4.4,60) for i in range(54)])      # 53 frames: five beats of .44 s, it closes on itself
T['land']=track(clip(.9,dz=[(0,0),(.01,26),(.22,0)],near=('O',[(0,3.9),(.03,0)]),far=('O',[(0,3.9),(.03,0)]),lean=[(0,0),(.02,4),(.3,0)],nod=[(0,3),(.05,-3),(.4,0)],tail=[(0,10),(.05,0)],blinks=(.7,)))
for k,v in T.items(): print(k,len(v),end=' ')
meta=dict(v=1,fps=24,kn=KNEE*K,heads=H_,chains=C_,steps=ST_,angles=ang,walk=dict(turn=9,join=3,step=LO,x=[round(v,2) for v in X[:LO+1]]),tracks={k:[[round(float(q),3) for q in f_] for f_ in v] for k,v in T.items()})
# file: 'HUDP', count, then for each: name, 4 floats, length; then the pictures; then the movements as int16/1000
def s_(b,t): t=t.encode(); b.write(struct.pack('>B',len(t))+t)
o=io.BytesIO(); o.write(b'HUDP'); o.write(struct.pack('>HH',1,len(E)))
for n,x,y,w,h,d in E: s_(o,n); o.write(struct.pack('>ffffI',x,y,w,h,len(d)))
o.write(struct.pack('>H',len(ST_)))
for k,us in ST_.items():
    s_(o,k); o.write(struct.pack('>H',len(us))); [o.write(struct.pack('>ff',u,a)) for u,a in zip(us,ang[k])]
o.write(struct.pack('>H',len(H_))); [s_(o,h) for h in H_]
o.write(struct.pack('>HHHH',9,3,LO,len(X))); [o.write(struct.pack('>f',v)) for v in X]
o.write(struct.pack('>H',len(T)))
for k,v in T.items():
    s_(o,k); o.write(struct.pack('>HB',len(v),16))
    for fr in v: o.write(struct.pack('>16h',*[int(max(-32000,min(32000,round(q*(1000 if j<8 or j in(12,15) else 100))))) for j,q in enumerate(fr)]))
for e in E: o.write(e[5])
open('bird.pack','wb').write(o.getvalue()); json.dump(meta,open('bird_meta.json','w'))
sz=lambda p:sum(len(e[5]) for e in E if e[0].startswith(p))/1e3
print('\npieces',len(E),'total KB',len(o.getvalue())/1e3,{p:round(sz(p)) for p in('n','f','h','w','b','l','e','s')})
