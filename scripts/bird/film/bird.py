from eng import *
import math
inv=lambda M,p: (np.linalg.inv(np.vstack([M,[0,0,1]]))[:2,:2]@p.T+np.linalg.inv(np.vstack([M,[0,0,1]]))[:2,2:]).T.astype(f)
ST=P['STAND']
# LISTEN and READ stand on a body that leans: bring them onto the standing one; the lean is put back by the acting
P['LISTEN'],ML,_=fit(P['LISTEN'],ST,(280,300,336,440)); P['READ'],MR,_=fit(P['READ'],ST,(280,300,336,440))
NW['LISTEN']=inv(ML,pts('262,306 244,306 259,271 275,231 277,170 256,165 241,172 226,181 203,209 189,246 178,274 169,293 164,327 169,352 181,371 199,380 216,382 229,380 240,377'))
HD['READ']=inv(MR,HD['READ'])
OPEN=poly('0,0 236,0 236,262 246,300 255,314 262,328 264,345 262,360 255,372 246,373 241,376 239,395 235,412 229,425 200,431 172,441 141,451 114,459 101,464 95,472 60,480 0,480',.7)
LISM=poly('0,0 264,150 283,150 283,190 268,215 262,262 246,296 255,314 262,328 264,345 262,360 255,372 246,373 241,376 239,395 235,412 0,440',.7)
FAR2=FARM*(YY<472)
coat=lambda n: soft(big(green(P[n])&(YY>284)&(YY<452)&(XX>228)&(XX<350),2500))
def outline(p,grow):
    m=np.zeros((S,S),np.uint8); cv2.fillPoly(m,[np.round(p).astype(np.int32)],255); m=cv2.dilate(m,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*grow+1,)*2)); return cv2.GaussianBlur(m,(0,0),.8).astype(f)/255
NL={}; 
for n in('HALF','LEVEL','GLAD','BYE'): NL[n]=cut(P[n],OPEN*(1-coat(n))*(1-1.*(((XX>181)&(YY<224))|((XX>233)&(YY<297)))))
NL['LISTEN']=cut(P['LISTEN'],np.maximum(outline(NW['LISTEN'],4),poly('228,296 255,310 264,332 264,352 254,374 240,376 226,372 222,330',.7))*(1-cv2.dilate(coat('LISTEN'),np.ones((3,3))))*LISM)
def fine(t):
    m=np.zeros((S*4,S*4),np.uint8); cv2.fillPoly(m,[np.round(pts(t)*4).astype(np.int32)],255); return cv2.resize(cv2.GaussianBlur(m,(0,0),2),(S,S),interpolation=cv2.INTER_AREA).astype(f)/255
for t in('247,205 250,194 252,182 253,172 251,168 247,168 243,171 239,177 235,185 234,190 232,189 234,178 234.5,168 233,161.5 260,155 266,205','215,171 221,171.5 224,167 228,163.5 231,162 231,155 210,155','252,198 266,198 266,240 259,240 256.5,230 254,226'): NL['LISTEN']=cut(NL['LISTEN'],1-fine(t))
for n in('STAND','TURNED'): NL[n]=cut(P[n],outline(NW[n],5)*(1-coat(n)))
NL['SALAAM']=cut(P['SALAAM'],outline(SC,3)); NL['COUNT']=cut(P['COUNT'],outline(CC,4))
CL=cv2.dilate(coat('LEVEL'),np.ones((3,3)))
FARW=poly('330,262 330,308 337,330 339,350 339,375 335,400 329,425 326,440 326,472 560,472 560,0 392,0 392,262',.6)
for n in('HALF','LEVEL','GLAD','BYE','LISTEN'):      # threads left standing between the wing and the coat
    al=(NL[n][...,3]>.5).astype(np.uint8); op=cv2.dilate(cv2.morphologyEx(al,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(9,9))),np.ones((3,3))); NL[n]=cut(NL[n],np.where((XX>212)&(YY>(372 if n!='LISTEN' else 356)),cv2.GaussianBlur(op.astype(f),(0,0),.7),1).astype(f))
def rim(im,box):
    a=im[...,3]; e=cv2.GaussianBlur(cv2.erode(a,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(5,5))),(0,0),.6); m=np.where(box,np.minimum(1,e/np.maximum(a,1e-3)),1).astype(f); im=im*m[...,None]
    c=im[...,:3]/np.maximum(im[...,3:],1e-3); w=box&(c.min(2)>.80); w=cv2.GaussianBlur(cv2.dilate(w.astype(np.uint8),np.ones((3,3))).astype(f),(0,0),.7); return im*(1-w)[...,None]
for n in('HALF','LEVEL','GLAD','BYE'): NL[n]=rim(NL[n],(XX>214)&(YY>362))
FL={n:cut(P[n],FARW*(1-CL)*(YY>(300 if n in('STAND','TURNED','HALF') else 278) if n!='GLAD' else 1)) for n in FW}
FARX=1
# the body alone: coat, thighs and tail, nothing of a wing; the legs by themselves behind it
bodyL=cut(P['LEVEL'],(1-OPEN)*np.maximum(1-FAR2,cv2.dilate(coat('LEVEL'),np.ones((3,3))))*(1-HEADM)); bodyH=cut(P['HALF'],(1-OPEN)*(1-FAR2)*(1-HEADM)*(YY>384)*(YY<440)*(XX>226))
BODY=over(bodyL,bodyH)
BODY=over(BODY,cut(P['LISTEN'],soft(green(P['LISTEN'])&(XX>228)&(XX<266)&(YY>366)&(YY<436))))
def ext(im,r,where):      # the same colours carried on a little way underneath the next layer, so that no light comes through a joint
    a=im[...,3]; k=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*r+1,)*2); q=im*(a>.96)[...,None]; w=cv2.GaussianBlur(q,(0,0),r*.55); col=w[...,:3]/np.maximum(w[...,3:],1e-4)
    m=cv2.GaussianBlur(cv2.dilate((a>.96).astype(np.uint8),k).astype(f),(0,0),.8)*where; return over(im,np.dstack([np.clip(col,0,1)*m[...,None],m]))
def close_(im,box):      # the last pin-holes of a cut, inside the outline only
    a=(im[...,3]>.6).astype(np.uint8); c=cv2.morphologyEx(a,cv2.MORPH_CLOSE,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(17,17))).astype(f); m=cv2.erode(P['STAND'][...,3],np.ones((3,3)))
    return ext(im,7,np.maximum(c*poly('222,366 250,358 250,424 222,428',.8),(m>.9)*poly('249,293 264,288 264,326 251,326',.8)))
def wh(s): return poly(s,1.0)
LEGM=poly('232,481 264,481 268,512 268,560 212,560 212,510 236,508',.8)+poly('274,481 304,481 362,512 362,560 272,560',.8); LEGU=poly('238,470 262,470 268,512 268,560 212,560 212,510 236,508',.8)+poly('278,470 302,470 362,512 362,560 272,560',.8)
_c=coat('STAND')>.5; _c=cv2.morphologyEx(_c.astype(np.uint8),cv2.MORPH_CLOSE,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(9,9))); _c=cv2.morphologyEx(_c,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(7,7))); _c=cv2.GaussianBlur(cv2.dilate(_c,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(5,5))).astype(f),(0,0),1.0)
_R=poly('322,304 372,304 372,448 322,448',.01)      # the coat's front edge comes from the standing picture, where no open wing touches it
BODY=np.where(_R[...,None]>.5,cut(P['STAND'],_c),BODY).astype(f)
BODY=ext(BODY,4,wh('326,396 342,396 342,432 326,432')*(cv2.erode(P['STAND'][...,3],np.ones((3,3)))>.9)); LEGS=cut(BODY,LEGU); LEGN=cut(LEGS,(XX<270)*1.); LEGF=cut(LEGS,(XX>=270)*1.); BODY=cut(BODY,1-LEGM)
BODY=ext(BODY,9,wh('240,312 262,306 284,330 284,380 262,380 236,378 236,352')*(cv2.erode(P['STAND'][...,3],np.ones((3,3)))>.95)); BODY=close_(BODY,0); BODY=cut(BODY,1-poly('225,290 248,290 249,304 246,318 244,330 225,330',.9))
_sc=P['STAND'][...,:3]/np.maximum(P['STAND'][...,3:],1e-3); _feath=(_sc[...,2]>_sc[...,1]*1.12)&(_sc[...,2]>.38)      # the brown of the arm, as against coat and trim
_ft=cv2.GaussianBlur(cv2.morphologyEx(_feath.astype(np.uint8),cv2.MORPH_OPEN,np.ones((3,3))).astype(f),(0,0),.6)
_zone=poly('256,281 266,284 300,300 300,404 284,404 262,360 250,330 240,324 238,316 246,302 250,290',.7)
COATEDGE=cut(P['STAND'],_zone*(1-_ft)*np.clip((400-YY)/14,0,1))
BODYB=BODY.copy()
BODY=(P['STAND']*(_zone*(YY<352))[...,None]+BODY*(1-_zone*(YY<352))[...,None]).astype(f)      # his coat with the wing down: the picture's own armhole
STRAP=cut(P['STAND'],poly('252,280 262,284 274,296 268,308 259,315 252,318 243,324 234,322 236,312 246,300 250,290',.7)*(1-_ft))      # with the wing up: that pose's armhole, and only the shoulder from the picture
BODYB=over(STRAP,BODYB)
NL['TURNED']=ext(ext(NL['TURNED'],8,poly('244,319 255,319 260,326 263,336 260,345 244,342',.9)),7,poly('244,319 255,319 260,326 263,336 260,345 244,342',.9))
_box=(XX>222)&(XX<266)&(YY>290)&(YY<322)
_in=poly('250,320 272,320 272,352 262,361 252,361',.8)
for n in('HALF','LEVEL','GLAD','BYE','LISTEN'):      # no scrap of coat travels with a wing; its own feathers fill the armhole
    c_=NL[n][...,:3]/np.maximum(NL[n][...,3:],1e-3); g_=_box&((c_[...,1]>c_[...,2]*.98)|(c_[...,2]<.30)); NL[n]=cut(NL[n],1-cv2.GaussianBlur(cv2.dilate(g_.astype(np.uint8),np.ones((3,3))).astype(f),(0,0),.6))
def tone(im,want):      # brings the colours of one picture to those of the others: want = {part: (L,a,b)}
    al=im[...,3:]; c=(im[...,:3]/np.maximum(al,1e-3)).clip(0,1).astype(f); L=cv2.cvtColor(c,cv2.COLOR_BGR2LAB); a=im[...,3]>.95; o=L.copy()
    M=dict(gold=(L[...,2]>38)&(L[...,1]>4),skin=(L[...,1]>8)&(L[...,2]>14)&(L[...,2]<=38),teal=(L[...,1]<-8)&(L[...,0]<62))
    for k,t in want.items():
        m=M[k]&a
        if m.sum()<120: continue
        d=np.clip((np.array(t,f)-L[m].mean(0))*.9,-9,9); w=cv2.GaussianBlur((M[k]&(im[...,3]>.05)).astype(f),(0,0),1.6)[...,None]; o+=w*d.astype(f)
    return np.dstack([cv2.cvtColor(o.astype(f),cv2.COLOR_LAB2BGR).clip(0,1)*al,al]).astype(f)
_T=dict(STAND=29,TURNED=30,SALAAM=32,COUNT=33,HALF=34,LEVEL=36,GLAD=36,BYE=36,LISTEN=35)
for n,l_ in _T.items(): NL[n]=tone(NL[n],dict(skin=(44.5 if n!='TURNED' else 45.,14,28),teal=(l_,-11.5,3.5)))
for n,l_ in dict(TURNED=35,HALF=41,LEVEL=44,GLAD=46.5,SHOW=43).items(): FL[n]=tone(FL[n],dict(skin=(l_,13.3,27)))
BODYC=BODYB.copy(); _so=poly('242,322 246,317 253,315 260,321 265,332 268,345 267,357 260,370 251,364 246,345',.7); _c=NL['LEVEL'][(XX>248)&(XX<258)&(YY>326)&(YY<352)&(NL['LEVEL'][...,3]>.95)][:,:3].mean(0)
_sh2=(1.02-.30*np.clip((YY-318)/50,0,1))[...,None]; BODYB=over(np.dstack([np.broadcast_to(_c,(S,S,3))*_sh2*_so[...,None],_so]).astype(f),BODYB)      # inside the sleeve it is the arm's own brown, never the coat
HOLEB=over(STRAP,cut(BODYC,poly('250,300 254,283 270,284 300,300 300,384 262,384 259,369 265.5,356 266.5,345 263.5,333 258.5,323 252.5,317',.5)))      # with the wing up the armhole of the coat always lies over the arm
TAILM=poly('0,455 180,455 214,430 236,436 240,455 236,500 0,520',1)
NECK=np.maximum(BODY[...,3]>.9,poly('302,300 311,324 321,322 328,298',.5)).astype(f)*wh('250,270 340,270 340,334 250,334')
def headof(im,clean=False): return ext(cut(im,HEADM*((1-soft(green(im)&(YY>262)&(XX>240)&(XX<350)&(YY<330),.6)) if clean else 1)),11,NECK)
HL={n:headof(P[n],n=='READ') for n in HD}
# READ, COUNT and the like carry the beak past the collar line
for n in('READ','COUNT','SALAAM','SOFT'):
    m=poly('332,262 420,262 420,345 372,345 346,308 334,290' if n=='READ' else '332,262 420,262 420,312 372,312 354,300 345,283 332,279',.8); a=P[n]; HL[n]=over(HL[n],cut(a,m*(1-soft(green(a)|(XX<334),.6))))
HL['SALAAM_HALF'],HL['SALAAM_OPEN'],HL['SOFT_HALF'],HL['SOFT_OPEN']=[headof(P[n]) for n in('SALAAM_HALF','SALAAM_OPEN','SOFT_HALF','SOFT_OPEN')]
for n in('SALAAM_HALF','SALAAM_OPEN','SOFT_HALF','SOFT_OPEN'):      # an open beak hangs past the collar line too: it is carried whole, like the shut one
    m=poly('332,262 420,262 420,336 362,336 350,302 345,283 332,279',.8); a=P[n]; HL[n]=over(HL[n],cut(a,m*(1-soft(green(a)|(XX<332),.6))))
HL['STAND_HALF']=over(cut(EXTRA['BEAK_HALF'],HEADM),HL['STAND']); HL['STAND_OPEN']=over(cut(EXTRA['BEAK_OPEN'],HEADM),HL['STAND'])
def skin_edges(im):      # where the neck stands just above the collar
    c=im[...,:3]/np.maximum(im[...,3:],1e-3); m=(im[...,3]>.6)&(c[...,2]>c[...,1]*1.12)&(c[...,1]>c[...,0]*1.1); L=[];R=[]
    for y in range(270,279):
        x=np.nonzero(m[y,250:344])[0]+250; g_=np.nonzero(np.diff(x)>2)[0]; x=x[:g_[0]+1] if len(g_) and g_[0]>30 else x; L.append(x.min()); R.append(x.max())
    return float(np.median(L)),float(np.median(R))
_s=HL['STAND'].copy(); _l0,_r0=skin_edges(_s); NECKS={}
for n in list(HL):
    if n.startswith('STAND'): continue
    l,r_=skin_edges(HL[n]); a_=l-_l0; b_=(r_-_r0) if n not in('READ','COUNT') else a_; NECKS[n]=(round(a_),round(b_)); y0,y1=(270,284) if n=='PUZZLED' else (279,287)
    q=np.clip((XX-_l0)/(_r0-_l0),0,1); k=np.clip((YY-238)/38,0,1); k=k*k*(3-2*k)*np.clip((352-XX)/20,0,1)
    H=cv2.remap(HL[n],XX+(a_*(1-q)+b_*q)*k,YY,cv2.INTER_CUBIC).clip(0,1); z=np.clip((YY-y0)/(y1-y0),0,1)*np.clip((348-XX)/6,0,1); HL[n]=(H*(1-z)[...,None]+_s*z[...,None]).astype(f)      # collar and throat are one and the same for every face
for n in HL:
    if not n.startswith('STAND'): HL[n]=tone(HL[n],dict(gold=(61.8,13.4,47.6),skin=(42.6,16,30.8),teal=(38.6,-16,9.8)))
base_=lambda n:n.split('_')[0]
ROOT={'STAND':(282,168),'SALAAM':(310,180),'COUNT':(302,188),'PUZZLED':(232,205),'PONDER':(262,175),'SOFT':(285,180),'WARN':(283,172)}; HINGE={'STAND':(353,204),'SALAAM':(370,226),'COUNT':(362,231),'PUZZLED':(290,185),'PONDER':(345,170),'SOFT':(360,218),'WARN':(353,204)}
for n in HD:
    c,g_=(inv(MR,pts('345,205'))[0],inv(MR,pts('390,250'))[0]) if n=='READ' else (f(ROOT[n]),f(HINGE[n])); HD[n]=np.vstack([HD[n],c+(HD[n][9:]-c)*.55,[g_],[c]]).astype(f)
HDR={n:np.vstack([p[:21],p[33:34]]) for n,p in HD.items()}
G2=2; yg,xg=[a[::G2,::G2].astype(np.float64) for a in(YY,XX)]
def tps(src,dst,lam=2.0):
    # a smooth map that takes every dst point to its src point
    n=len(dst); d=np.linalg.norm(dst[:,None]-dst[None],axis=2); K=np.where(d>0,d*d*np.log(d+1e-9),0)+lam*np.eye(n)
    Q=np.hstack([np.ones((n,1)),dst]); A=np.zeros((n+3,n+3)); A[:n,:n]=K; A[:n,n:]=Q; A[n:,:n]=Q.T
    W=np.linalg.solve(A,np.vstack([src,np.zeros((3,2))]))
    mx=W[n,0]+W[n+1,0]*xg+W[n+2,0]*yg; my=W[n,1]+W[n+1,1]*xg+W[n+2,1]*yg
    for i in range(n):
        r2=(xg-dst[i,0])**2+(yg-dst[i,1])**2; u=.5*r2*np.log(r2+1e-9); mx+=W[i,0]*u; my+=W[i,1]*u
    return [cv2.warpAffine(m.astype(f),f([[G2,0,0],[0,G2,0]]),(S,S),flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE) for m in(mx,my)]
for n in FL: FL[n]=ext(FL[n],14,cv2.GaussianBlur((cv2.dilate((BODY[...,3]>.5).astype(np.uint8),np.ones((3,3)))*(XX>316)*(YY>310)*(YY<402)).astype(f),(0,0),.6))
rm=lambda im,mx,my: cv2.remap(im,mx,my,cv2.INTER_CUBIC,borderValue=(0,0,0,0)).clip(0,1)
DIS=cv2.DISOpticalFlow_create(cv2.DISOPTICAL_FLOW_PRESET_MEDIUM); DIS.setFinestScale(1)
def flow(a,b,cap=14):
    g=lambda q:cv2.cvtColor((flat(q)*255).astype(np.uint8),cv2.COLOR_BGR2GRAY); w=DIS.calc(g(a),g(b),None); m=np.linalg.norm(w,axis=2,keepdims=True); w=w*np.minimum(1,cap/(m+1e-6)); return cv2.GaussianBlur(w,(0,0),2.5)
def way(a,b,t,piv):
    # every point swings about the shoulder; it does not cut across
    if piv is None: return a+(b-a)*t
    ra,rb=a-piv,b-piv; la,lb=np.linalg.norm(ra,axis=1),np.linalg.norm(rb,axis=1); aa,ab=np.arctan2(ra[:,1],ra[:,0]),np.arctan2(rb[:,1],rb[:,0])
    d=(ab-aa+math.pi)%(2*math.pi)-math.pi; an=aa+d*t; l=la+(lb-la)*t; c=piv+np.stack([np.cos(an),np.sin(an)],1)*l[:,None]; k=np.clip((np.minimum(la,lb)-14)/20,0,1)[:,None]; return (c*k+(a+(b-a)*t)*(1-k)).astype(f)
def morph(A,B,pa,pb,t,piv=None,cap=14,crest=None,at=.5,soft=(.18,.64)):
    if t<=.004: return A
    if t>=.996: return B
    p=way(pa,pb,t,piv); a=rm(A,*tps(pa,p)); b=rm(B,*tps(pb,p)); w=0. if t<at else 1.; fl=flow(a,b,cap); fr=flow(b,a,cap)
    v=t; a=rm(a,XX-v*fl[...,0],YY-v*fl[...,1]); b=rm(b,XX-(1-v)*fr[...,0],YY-(1-v)*fr[...,1])
    if crest is not None: c=min(1,max(0,(t-soft[0])/soft[1])); c=c*c*(3-2*c); w=(w*(1-crest)+c*crest)[...,None]      # the feathers of the crest go over softly, the face never does
    o=a*(1-w)+b*w
    if crest is not None: al=o[...,3:]; wf_=0. if t<at else 1.; pick=np.where(crest[...,None]>.5,c>=.5,wf_>=.5); k=np.where(pick,b[...,3:],a[...,3:]); o=np.where(al>1e-3,o,np.where(pick,b,a)); z=cv2.GaussianBlur(np.clip(np.abs(a[...,3]-b[...,3])*5-.6,0,1),(0,0),1.)[...,None]; o=(np.where(al>1e-3,o/np.maximum(al,1e-3),0)*k*z+o*(1-z)).astype(f)      # an edge is there or it is not; never see-through
    return o
PN,PF=f([250,336]),f([341,336])
def turn_pts(p,deg,piv,near=24,wide=34):
    q=math.radians(deg); d=p-piv; l=np.linalg.norm(d,axis=1); k=np.clip((l-near)/wide,0,1)*q; c,s_=np.cos(k),np.sin(k); return (piv+np.stack([d[:,0]*c-d[:,1]*s_,d[:,0]*s_+d[:,1]*c],1)).astype(f)
NW['LISD']=turn_pts(NW['LISTEN'],-62,PN)
def lis(t):       # one and the same wing on its way up: nothing is faded
    if t>=.996: return NL['LISTEN']
    p=turn_pts(NW['LISTEN'],-62*(1-t),PN); return rm(NL['LISTEN'],*tps(NW['LISTEN'],p))
NL['LISD']=lis(0)
NW['POINT']=turn_pts(CC,-34,PN,20,30)
def poi(t): return NL['COUNT'] if t<=.004 else rm(NL['COUNT'],*tps(CC,turn_pts(CC,-34*t,PN,20,30)))
NL['POINT']=poi(1)
def whole(im):      # one wing is one piece: whatever is not joined to it is dropped
    a=im[...,3]; n,l,st,_=cv2.connectedComponentsWithStats((a>.22).astype(np.uint8)); 
    if n<=2: return im
    k=st[1:,4].argmax()+1; m=cv2.GaussianBlur(cv2.dilate((l==k).astype(np.uint8),np.ones((5,5))).astype(f),(0,0),1.0); return im*m[...,None]
ONE=np.ones((S,S),f)
def near(a,b='',t=0): return whole(near_(a,b,t))
def far(a,b='',t=0): return whole(far_(a,b,t))
AT=.12
def near_(a,b='',t=0):
    if (a,b)==('LISD','LISTEN'): return lis(t)
    if (a,b)==('COUNT','POINT'): return poi(t)
    if t<=.004 or not b: return NL[a]
    if t>=.996: return NL[b]
    if b in('SALAAM','COUNT') or a in('SALAAM','COUNT'):
        q={'STAND':AC,'SALAAM':SC,'COUNT':CC}; return morph(NL[a],NL[b],q[a],q[b],t,None,14,None,AT)
    return morph(NL[a],NL[b],NW[a],NW[b],t,PN,14,ONE,.5,(.32,.36))
def far_(a,b='',t=0): return FL[a] if t<=.004 or not b else morph(FL[a],FL[b],FW[a],FW[b],t,PF,14,ONE,.5,(.32,.36))
_zc=(np.clip((YY-281)/6,0,1)*np.clip((346-XX)/6,0,1))[...,None]
def head(a,b='',t=0):
    r_=head_(a,b,t); return r_ if t<=.004 or not b else (r_*(1-_zc)+HL['STAND']*_zc).astype(f)
def head_(a,b='',t=0):
    H=HDR if 'READ' in(a,b) else HD
    if t<=.004 or not b: return HL[a]
    pa,pb=H[base_(a)],H[base_(b)]; m=np.zeros((S,S),np.uint8); q=(pa+(pb-pa)*t); n=21 if 'READ' in(a,b) else 33; cv2.fillPoly(m,[np.round(q[9:n]).astype(np.int32)],255)
    m=cv2.dilate(m,np.ones((25,25)))*(YY<=np.interp(XX,[q[n-1,0],q[9,0]],[q[n-1,1]-4,q[9,1]-4])); soft_=cv2.GaussianBlur(m.astype(f)/255,(0,0),5)
    p_=.72 if b=='PONDER' else .28 if a=='PONDER' else .5; return morph(HL[a],HL[b],pa,pb,t,None,6,soft_,p_)
def draw(n=('STAND',),r=('STAND',),h=('STAND',)): 
    H=head(*h); im=over(near(*n),over(cut(H,(XX>334)*1.),over(BODY,over(H,over(far(*r),LEGS))))); return im

LEGF2=cv2.warpAffine(LEGN,f([[1,0,39],[0,1,-1]]),(S,S)); LEGF2=np.dstack([LEGF2[...,:3]*.90,LEGF2[...,3]]).astype(f)
_pf=pts('289,478 297,500 301,521 281,526 300,530 325,538 350,532'); _pn=pts('250,478 249,500 249,519 223,543 241,546 252,538 264,545')+f([39,-1])
LEGAIR=[cut(morph(LEGF,LEGF2,_pf,_pn,t_/12,None,4),(YY>479)*1.) for t_ in range(13)]

LEGNA=cut(LEGN,(YY>479)*1.)
