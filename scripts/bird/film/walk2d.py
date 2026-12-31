from acts import *
def png(p): q=cv2.imread(p,-1).astype(f)/255; q[...,:3]*=q[...,3:]; return q
SIDE=P['SIDE']; J_=json.load(open('walk.json'))
# lay the rendered bird on the owner's side picture: same feet, same height
def box(im): ys,xs=np.nonzero(im[...,3]>.5); return xs.min(),xs.max(),ys.min(),ys.max()
r0=png('w/w000.png'); a=box(SIDE); b=box(r0); SC3=(a[3]-a[2])/(b[3]-b[2])
def place3(im,dx=0): return cv2.warpAffine(im,f([[SC3,0,DX+dx],[0,SC3,a[3]-3-SC3*b[3]]]),(S+60,S),flags=cv2.INTER_AREA if SC3<.75 else cv2.INTER_CUBIC).clip(0,1)
def feetx(im): m=im[...,3]>.5; y=box(im)[3]; xs=np.nonzero(m[y-22:y])[1]; return xs.mean()
DX=feetx(SIDE)-SC3*feetx(r0)
# colours of the picture: the same mean and spread of each channel over the bird, most of the way
def stats(im): m=im[...,3]>.95; lab=cv2.cvtColor((im[...,:3]).clip(0,1),cv2.COLOR_BGR2LAB)[m]; return lab.mean(0),lab.std(0)
_t=place3(r0)[:,:S]; (m3,s3),(m2,s2d)=stats(_t),stats(SIDE)
def grade(im):
    al=im[...,3:]; c=np.where(al>1e-3,im[...,:3]/np.maximum(al,1e-3),0).astype(f); l=cv2.cvtColor(c.clip(0,1),cv2.COLOR_BGR2LAB); l=l*(1-.85)+((l-m3)*np.clip(s2d/s3,.8,1.25)+m2)*.85; return np.dstack([cv2.cvtColor(l.astype(f),cv2.COLOR_LAB2BGR).clip(0,1)*al,al]).astype(f)
def crest3(im):      # the crest of the render: its open gaps are closed with feather in the shade, and it is as light as in the picture
    H_,W_=im.shape[:2]; yy,xx=np.mgrid[0:H_,0:W_].astype(f); a=im[...,3]; zone=(yy>78)&(yy<172)&(xx>225)
    op=(a<.6).astype(np.uint8); n_,l_,st_,ce_=cv2.connectedComponentsWithStats(op,connectivity=4); c=np.ones_like(op); gap=np.zeros_like(op)      # only what is shut in on every side, low down between the feathers
    for q in range(1,n_):
        if q!=l_[0,0] and 5<=st_[q,4]<500 and 100<ce_[q][1]<166 and ce_[q][0]>225: gap|=(l_==q).astype(np.uint8)
    el=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(5,5))
    col=im[...,:3]/np.maximum(a[...,None],1e-3); lab=cv2.cvtColor(col.clip(0,1).astype(f),cv2.COLOR_BGR2LAB); pale=((a>.6)&zone&(yy<166)&(lab[...,2]<24)&(lab[...,1]>-6)&(lab[...,0]>58)).astype(np.uint8)      # the pale rims beside the gaps
    hole=cv2.dilate(gap,cv2.getStructuringElement(cv2.MORPH_CROSS,(3,3))); g_=((a>.9)&(lab[...,1]>8)&(lab[...,2]>32)&(cv2.dilate(hole.astype(np.uint8),np.ones((5,5)))==0)).astype(f)[...,None]      # filled with the gold of the feathers round it, in the shade
    fill=cv2.GaussianBlur(col*g_,(0,0),7)/np.maximum(cv2.GaussianBlur(g_,(0,0),7)[...,None],1e-3)*f([.55,.68,.76])
    hole=hole|((cv2.dilate(gap,el)>0)&(lab[...,0]>60)&(lab[...,2]<34)).astype(np.uint8)
    k=cv2.GaussianBlur(hole.astype(f),(0,0),.7)[...,None]; al=np.maximum(a,cv2.GaussianBlur((hole>0).astype(f),(0,0),.7))[...,None]; col=col*(1-k)+fill*k
    lab=cv2.cvtColor(col.clip(0,1).astype(f),cv2.COLOR_BGR2LAB); w=np.clip((172-yy)/24,0,1)*np.clip((lab[...,1]-2)/8,0,1)*np.clip((lab[...,2]-12)/12,0,1); w=cv2.GaussianBlur(w,(0,0),1.); L_=lab[...,0]; lab[...,0]=L_*(1-w)+(54.5+(L_-48)*.84)*w; lab[...,2]+=2.5*w; col=cv2.cvtColor(lab.astype(f),cv2.COLOR_LAB2BGR).clip(0,1)
    return np.dstack([col*al,al]).astype(f)
def rimsoft(im): a=im[...,3:]; b=cv2.GaussianBlur(im,(0,0),.75); return np.where((cv2.dilate(a,np.ones((3,3)))-cv2.erode(a,np.ones((3,3))))[...,None]>.3,b,im).astype(f)      # no saw teeth along the outline
@lru_cache(8)
def w3d(i): return rimsoft(crest3(grade(place3(png(f'w/w{i:03d}.png')))))
# from the three-quarter picture to the side one, led by the whole bird's own points
B2=pts('244,318 187,457 200,416 272,360 262,400 338,310 347,350 343,400 325,430 308,447 262,440 240,440 95,484 105,503 145,465 245,480 250,520 225,540 262,540 290,480 306,520 350,532 278,524')
B3=pts('250,315 162,460 185,415 298,350 288,405 322,310 338,350 335,400 322,428 312,440 268,430 245,440 32,482 38,502 60,476 248,482 254,520 236,532 292,535 272,480 288,515 332,524 262,516')
HS=pts('430,242 325,218 303,228 306,206 340,204 240,222 326,262 262,282 324,298 326,162 316,100 302,74 268,57 230,73 208,95 195,110 178,138 170,160 172,172 180,195 190,212')
LS=np.vstack([HD['STAND'][:21],B2]); LT=np.vstack([HS,B3])
BODYSOFT=(np.clip((YY-262)/16,0,1)).astype(f)      # the coat, wing and legs go over in three frames; the face changes once
@lru_cache(40)
def turnto(k): return morph(over(over(cut(P['STAND'],1-FARM*(YY<440)*(XX>338)),P['STAND']),P['STAND']*0),SIDE,LS,LT,k/20,None,8,BODYSOFT,.5,(.36,.28))
def join3(t):      # the picture into the rendered bird: shapes first, colours in between
    A=np.zeros((S,S+60,4),f); A[:,:S]=SIDE; B=w3d(0)
    if t<=0: return A
    if t>=1: return B
    g=lambda q:cv2.cvtColor((flat(q)*255).astype(np.uint8),cv2.COLOR_BGR2GRAY); fl=DIS.calc(g(A),g(B),None); fr=DIS.calc(g(B),g(A),None); fl,fr=[cv2.GaussianBlur(q,(0,0),4) for q in(fl,fr)]
    yy,xx=np.mgrid[0:S,0:S+60].astype(f); w=0. if t<.5 else 1.; a=cv2.remap(A,xx-t*fl[...,0],yy-t*fl[...,1],1); b=cv2.remap(B,xx-(1-t)*fr[...,0],yy-(1-t)*fr[...,1],1); m=np.clip((t-.25)/.5,0,1); m=m*m*(3-2*m); fc=(np.clip((285-yy)/12,0,1)*np.clip((xx-225)/10,0,1)*np.clip((yy-176)/8,0,1))[...,None]; q=m*(1-fc)+w*fc; o=a*(1-q)+b*q; al=(a if t<.5 else b)[...,3:]; return (np.where(o[...,3:]>1e-3,o/np.maximum(o[...,3:],1e-3),0)*al).astype(f)
def put(im,W,H,scale,x,y,mirror=False,fx=282.,rot=0):      # a whole bird picture onto the frame, feet at x,y
    M=f([[scale*(-1 if mirror else 1),0,x-(scale*fx)*(-1 if mirror else 1)],[0,scale,y-scale*534]]); return cv2.warpAffine(im,M,(W,H),flags=cv2.INTER_AREA if scale<.7 else cv2.INTER_CUBIC).clip(0,1)
