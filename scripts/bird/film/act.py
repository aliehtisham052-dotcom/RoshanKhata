from bird import *
import json,os,glob
from functools import lru_cache
FPS=24
ease=lambda x:(lambda t:t*t*(3-2*t))(min(1,max(0,x)))
CH={'O':['STAND','TURNED','HALF','LEVEL','GLAD','BYE'],'L':['STAND','TURNED','HALF','LEVEL','LISD','LISTEN'],'S':['STAND','SALAAM'],'C':['STAND','COUNT','POINT'],'W':['STAND','TURNED','HALF','SHOW']}
@lru_cache(90)
def nearL(c,k,hold=True):
    u=snap(k/100) if hold else k/100; K=CH[c]; i=min(len(K)-2,int(u)); return near(K[i],K[i+1],u-i)
@lru_cache(90)
def farL(c,k,hold=True):
    u=snap(k/100) if hold else k/100; K=CH[c][:5]; i=min(len(K)-2,int(u)); return far(K[i],K[i+1],u-i)
@lru_cache(60)
def headL(a,b,k,bk):
    bk={1:2,3:4}.get(bk,bk)      # only the owner's own mouths: shut, half, open; never a mix of two
    t=snap(k/100)
    if bk and t in(0,1):
        n=a if t==0 else b; n='STAND' if n=='STAND' else n
        if n+'_HALF' in HL:
            q=[HL[n],None,HL[n+'_HALF'],None,HL[n+'_OPEN']]
            if q[bk] is not None: return q[bk]
            x=q[bk-1],q[bk+1]; fl=flow(x[0],x[1],8); fr=flow(x[1],x[0],8); A=rm(x[0],XX-.5*fl[...,0],YY-.5*fl[...,1]); B=rm(x[1],XX-.5*fr[...,0],YY-.5*fr[...,1]); return B*.5+A*.5
    return head(a,b,t)
EYE=EXTRA['EYE']; FRONT=(np.clip((XX-330)/8,0,1)*np.clip((YY-228)/8,0,1)).astype(f)
def snap(u): return u      # the shape goes through every step; morph() itself never mixes two pictures
def lidded(H,k):
    if k<=.02: return H
    m=np.clip((190+40*k-YY)/2+.5,0,1); return over(cut(EYE,m),H)
def rotmap(x,y,deg,cx,cy,w=1):
    a=np.radians(deg)*w; c,s=np.cos(a),np.sin(a); dx,dy=x-cx,y-cy; return cx+dx*c+dy*s, cy-dx*s+dy*c     # inverse of a clockwise turn by deg
FAR_OWN,FAR_LONG=40.,.84
KNEE=12.
@lru_cache(None)
def pin(c,side):      # how far a wing's root has crept up from the shoulder at each step; it is taken back by just that much
    U=np.arange(0,(len(CH[c])-1 if side=='n' else 4)+.01,.25); o=[]
    for u in U:
        L=(nearL if side=='n' else farL)(c,int(round(u*100))); X=range(236,244,2) if side=='n' else range(346,354,2); o.append(np.median([np.nonzero((L[290 if side=='n' else 270:,x,3]>.5))[0].min(initial=60)+(290 if side=='n' else 270) for x in X]))
    v=np.maximum(0,(317.5 if side=='n' else FARTOP)-np.array(o)); v=np.convolve(np.pad(v,1,mode='edge'),[.25,.5,.25],'valid'); return U,v
FARTOP=300.
def sink(c,side,u): U,v=pin(c,side); return float(np.interp(u,U,v)) if c in'OLW' else 0.
def bird(P,W,H,scale=1.0,x=0.,y=0.,rot=0.,mirror=False):
    """P: near=(chain,u) far=(chain,u) head=(a,b,t) beak 0-4 lid 0-1 lean nod dz breath tail legs(deg) tuck. x,y: where the middle of his feet stands"""
    g=P.get; pad=int(300*scale); X0,X1=max(0,int(x-330*scale)),min(W,int(x+330*scale)); Y0,Y1=max(0,int(y-600*scale)),min(H,int(y+90*scale))
    out=np.zeros((H,W,4),f)
    if X1<=X0 or Y1<=Y0: return out
    ox,oy=np.meshgrid(np.arange(X0,X1,dtype=f),np.arange(Y0,Y1,dtype=f)); qx=(ox-x)/scale; qy=(oy-y)/scale
    if mirror: qx=-qx
    qx=qx+282; qy=qy+534
    if rot: qx,qy=rotmap(qx,qy,rot,275,380)
    lx,ly=qx,qy
    air=min(1,abs(g('legs',0))/5)*(1-min(1,g('tuck',0)*2)) if g('legs',0) else 0.; dzg=g('dz',0)*(1-air); kn=min(1,max(0,dzg)/40)*KNEE      # kn: how far the far thigh swings forward when he bends
    def bend(x_,y_,T,A,far_=False):      # a leg from the thigh to the ankle, wherever the thigh has gone; the foot itself does not stir
        a=math.radians(g('lean',0)); dx,dy=T[0]-268,T[1]-470; tx=268+dx*math.cos(a)-dy*math.sin(a)+(kn if far_ else 0); ty=470+dx*math.sin(a)+dy*math.cos(a)+dzg
        L_=max(3.,A[1]-ty); t=np.clip((y_-(A[1]-L_))/L_,0,1); return x_-(tx-T[0])*(1-t), np.where(y_>=A[1],y_,np.where(y_>A[1]-L_-5,T[1]+t*(A[1]-T[1]),-50.))
    def leg(cx,own=0.,long=1.):
        # in the air both legs hang side by side from level hips and trail by the same angle; on the ground they are the picture's own
        k=min(1,g('tuck',0)*2); a=math.radians(g('lean',0)); dx,dy=cx-268,10.; hx=cx+(268+dx*math.cos(a)-dy*math.sin(a)-cx)*k; hy=480.
        ax,ay=rotmap(qx,qy,g('legs')+own*k,hx,hy); z=1-(1-.80*long)*g('tuck',0); return cx+(ax-hx)/z,480+(ay-hy)/z
    ux,uy=qx,qy-g('dz',0)
    ux,uy=rotmap(ux,uy,g('lean',0),268,470)
    lv=g('level',0)*g('lean',0); WN_,WF_=(rotmap(ux,uy,-lv,250,336),rotmap(ux,uy,-lv,341,336)) if lv else ((ux,uy),(ux,uy))      # the wings stay level with the ground, not with the leaning body
    br=1+.007*g('breath',0); w=np.exp(-((uy-375)/60)**2); ux=292+(ux-292)/(1+(br-1)*w); uy=uy+.9*g('breath',0)*np.clip((440-uy)/160,0,1)
    tw=np.clip((236-ux)/60,0,1)*(uy>405); tx,ty=rotmap(ux,uy,g('tail',0),236,446,tw)
    if kn>.05: tx=tx-kn*np.clip((uy-442)/38,0,1)*np.clip((ux-kn*.5-262)/14,0,1)
    hw=np.clip((296-uy)/62,0,1); hw=hw*hw*(3-2*hw); hx,hy=rotmap(ux,uy,g('nod',0),292,292,hw)
    S_=lambda im,a,b: cv2.remap(im,a.astype(f),b.astype(f),cv2.INTER_CUBIC,borderValue=(0,0,0,0)).clip(0,1)
    a,b,t=g('head',('STAND','STAND',0)); hk=int(round(t*50))*2; Hh=headL(a,b,hk,int(g('beak',0)))
    if (a if hk==0 else b if hk==100 else '')=='STAND': Hh=lidded(Hh,g('lid',0))
    nc,nu=g('near',('O',0)); fc,fu=g('far',('O',0)); nu=min(max(nu,0),len(CH[nc])-1); fu=min(max(fu,0),min(4,len(CH[fc])-1))
    def wing(fn,c,u):      # only a fast wing is blurred; the bird himself, his face and his glasses stay sharp
        v=g('speed',0.) or g('speedn' if fn is nearL else 'speedf',0.); wx,wy=WN_ if fn is nearL else WF_
        sd='n' if fn is nearL else 'f'
        if abs(v)<.05: return S_(fn(c,int(round(u*50))*2),wx,wy-sink(c,sd,u))
        o=0; m_=len(CH[c])-1 if fn is nearL else 4
        for q in np.linspace(-.5,.5,11): o=o+S_(fn(c,int(round(min(max(u+q*v,0),m_)*50))*2,False),wx,wy-sink(c,sd,min(max(u+q*v,0),m_)))/11
        return o
    NT_,NA_,FT_,FA_=(250,481),(249,519),(289,481),(301,521)
    if g('tuck',0)>0: L=over(S_(LEGNA,*leg(250)),S_(LEGAIR[int(round(12*ease(g('tuck',0)*1.15)))],*leg(289,0.,1.)))
    else:
        sy=qy-g('dz',0)*air; r_=lambda cx: rotmap(qx,sy,g('legs',0),cx,480); L=over(S_(LEGN,*bend(*r_(250),NT_,NA_)),S_(LEGF,*bend(*r_(288),FT_,FA_,True)))
    F_=wing(farL,fc,fu); Hq=S_(Hh,hx,hy); up=nc in'OL' and nu>=.14; B=S_(BODYB if up else BODY,tx,ty); Hf=S_(cut(Hh,FRONT),hx,hy); N=wing(nearL,nc,nu)
    E_=S_((HOLEB if nu>=1.45 else STRAP) if up else COATEDGE,ux,uy) if nc in'OLW' else None; N=over(E_,N) if E_ is not None else N
    out[Y0:Y1,X0:X1]=over(N,over(Hf,over(B,over(Hq,over(F_,L))))); return out
# ---- a wing is timed by the way its tip really goes, so no step of the way is quicker than the rest
@lru_cache(None)
def tipway(c,side):
    K=CH[c] if side=='n' else CH[c][:5]; piv=PN if side=='n' else PF; T_={'STAND':AC,'SALAAM':SC,'COUNT':CC,'POINT':NW.get('POINT')} if c in'SC' else NW if side=='n' else FW; o=[0.]; u=[0.]
    for i,(a,b) in enumerate(zip(K,K[1:])):
        pv=None if c in'SC' and b!='POINT' else piv; q=T_[a]
        for j in range(1,11): w=way(T_[a],T_[b],j/10,pv); o.append(o[-1]+float(np.percentile(np.linalg.norm(w-q,axis=1),85))); u.append(i+j/10); q=w
    return np.array(u),np.array(o)
PACE=21.      # px of the 560 picture per frame, on the average of a gesture
def glide(c,side,keys,T,pace=PACE):
    U,O=tipway(c,side); to=lambda u:float(np.interp(u,U,O)); mj=lambda x:x*x*x*(10-15*x+6*x*x); sub=16; dt=1/FPS/sub; w=2*math.pi*5.; aim0=to(keys[0][1]); a=b=aim0; t0=0.; D=1.; i=0; x=aim0; v=0.; o=[]
    for n in range(int(round(T*FPS))+1):
        o.append(float(np.interp(x,O,U)))
        for s in range(sub):
            t=(n*sub+s)*dt; now=a+(b-a)*mj(min(1,max(0,(t-t0)/D)))
            while i+1<len(keys) and keys[i+1][0]<=t:
                i+=1; a=now; b=to(keys[i][1]); t0=t; D=max(.26,abs(b-a)/pace/FPS); now=a
            v+=(w*w*(now-x)-2*.95*w*v)*dt; x+=v*dt
    return o
# ---- how things move: every part follows its aim like a weight on a spring
def spring(keys,T,fr=2.2,z=.78,sub=16):
    x=v=0.; x=keys[0][1]; o=[]; dt=1/FPS/sub; w=2*math.pi*fr; i=0
    for n in range(int(round(T*FPS))+1):
        o.append(x)
        for s in range(sub):
            t=(n*sub+s)*dt
            while i+1<len(keys) and keys[i+1][0]<=t: i+=1
            v+=(w*w*(keys[i][1]-x)-2*z*w*v)*dt; x+=v*dt
    return o
def blink(t,at):
    b=0
    for c in at: d=t-c; b=max(b,ease(1+d/.08) if -.08<d<=0 else ease(1-d/.13) if 0<d<.13 else 0)
    return b
def syll(t,spans):
    for a,z in spans:
        if a<t<z:
            u=t-a; e=min(1,(z-t)/.12); return int(round(min(4,max(0,1.9+1.7*math.sin(2*math.pi*3.3*u)+1.1*math.sin(2*math.pi*5.1*u+1)))*e))
    return 0
def clip(T,flap=False,near=None,far=None,head=None,lean=None,nod=None,dz=None,tail=None,blinks=(),talk=(),wig=None,hfr=None):
    """one act as a list of poses, one a frame"""
    n=int(round(T*FPS)); O=[]
    go=lambda sd,q: (q[0],spring(q[1],T,2.3 if sd=='n' else 2.2,.88)) if flap else (q[0],glide(q[0],sd,q[1],T))
    nr=go('n',near or ('O',[(0,0)])); fr=go('f',far or ('O',[(0,0)]))
    if near and far and near==far: fr=(fr[0],nr[1])      # both wings do the same thing at the same moment
    ln=spring(lean or [(0,0)],T,1.5,.85); nd=spring(nod or [(0,0)],T,2.4,.7); d=spring(dz or [(0,0)],T,2.4,.62); tl=spring(tail or [(0,0)],T,1.6,.45); hd=head or [(0,'STAND')]
    def spd(sd,q):      # a wing that goes quicker than the eye follows is drawn with its own sweep, like in the air
        if flap: return [0.]*n
        U,O=tipway(q[0],sd); return [(q[1][min(n,i+1)]-q[1][max(0,i-1)])/2*.42*min(1,max(0,(abs(np.interp(q[1][min(n,i+1)],U,O)-np.interp(q[1][max(0,i-1)],U,O))/2-16)/8)) for i in range(n)]
    sn,sf=spd('n',nr),spd('f',fr)
    for i in range(n):
        t=i/FPS; a=b=hd[0][1]; h=0
        for (t0,n0),(t1,n1) in zip(hd,hd[1:]):
            if t>=t1: a,b,h=n0,n1,ease((t-t1)/(.50 if {n0,n1}&{'PONDER','WARN','SOFT'} else .40))
        P=dict(speedn=sn[i],speedf=sf[i],near=(nr[0],nr[1][i]),far=(fr[0],fr[1][i]),head=(a,b,h),lean=ln[i],nod=nd[i]+.5*math.sin(2*math.pi*t/3.1),dz=d[i],tail=tl[i]+1.6*math.sin(2*math.pi*t/2.7),breath=math.sin(2*math.pi*t/2.9),lid=blink(t,blinks),beak=syll(t,talk))
        if wig: wig(P,t)
        O.append(P)
    return O
