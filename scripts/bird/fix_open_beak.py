# Run after build_looks.py, which writes the patches anew.
# The two open beaks had a break in the upper half (a patch of skin colour between the face and the beak).
# The upper half does not move when he talks, so it is taken whole from the closed beak of stand.webp.
import os
import cv2,numpy as np
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','app/src/main/assets/hudhud/bird/')
ST=(80.46,51.20,276.11,450.74); BOX={'beak_half':(250.51,199.31,106.06,51.20),'beak_open':(250.51,199.31,106.97,51.20)}
S=1.85
def canvas(x,y): return (320+(x/3-110)/S, 215+(y/3-70)/S)
pts=[(40,182),(60,194),(150,188),(250,193),(330,208),(400,231),(470,253),(515,270),(526,262),(505,238),(430,188),(330,142),(230,106),(150,98),(100,128)]
stand=cv2.imread(R+'stand.webp',-1).astype(np.float32)
for n,(x,y,w,h) in BOX.items():
    p=cv2.imread(R+n+'.webp',-1).astype(np.float32); ph,pw=p.shape[:2]
    # stand picture resampled onto the patch's own pixel grid
    sx,sy=ST[2]/stand.shape[1],ST[3]/stand.shape[0]
    M=np.float32([[sx*pw/w,0,(ST[0]-x)*pw/w],[0,sy*ph/h,(ST[1]-y)*ph/h]])
    st=cv2.warpAffine(stand,M,(pw,ph),flags=cv2.INTER_CUBIC)
    m=np.zeros((ph*4,pw*4),np.uint8)
    q=np.int32([[((cx-x)*pw/w*4),((cy-y)*ph/h*4)] for cx,cy in (canvas(*a) for a in pts)])
    cv2.fillPoly(m,[q],255); m=cv2.resize(m,(pw,ph),interpolation=cv2.INTER_AREA).astype(np.float32)[...,None]/255.
    out=np.clip(p*(1-m)+st*m,0,255).astype(np.uint8)
    # the patch of skin left standing between the two open halves: it becomes the inside of the mouth
    hsv=cv2.cvtColor(out[...,:3],cv2.COLOR_BGR2HSV)
    yy,xx=np.mgrid[0:ph,0:pw]
    skin=(hsv[...,0]>=8)&(hsv[...,0]<=32)&(hsv[...,2]>95)&(out[...,3]>20)&(xx>pw*.47)&(xx<pw*.64)&(yy>ph*.18)&(yy<ph*.44)&(m[...,0]<.6)
    sk=cv2.dilate(skin.astype(np.uint8),np.ones((2,2),np.uint8)).astype(bool)&(m[...,0]<.6)
    red=(out[...,3]>200)&(((hsv[...,0]<=6)|(hsv[...,0]>=170))&(hsv[...,1]>120)&(hsv[...,2]>25)&(hsv[...,2]<95))
    col=np.median(out[...,:3][red],axis=0)
    soft=cv2.GaussianBlur(sk.astype(np.float32),(0,0),.6)[...,None]; soft=np.maximum(soft,sk[...,None])
    out[...,:3]=np.clip(out[...,:3]*(1-soft)+col*soft,0,255).astype(np.uint8)
    print(n,'mouth pixels painted',int(sk.sum()),col)
    # stray light dots left along the underside of the upper half
    g=cv2.cvtColor(out[...,:3],cv2.COLOR_BGR2GRAY)
    band=cv2.dilate((m[...,0]>.5).astype(np.uint8),np.ones((5,5),np.uint8))-cv2.erode((m[...,0]>.5).astype(np.uint8),np.ones((3,3),np.uint8))
    dots=(band>0)&(out[...,3]>20)&(g>115)&(xx>pw*.42)&(xx<pw*.78)&(yy>ph*.2)&(yy<ph*.5)
    out[...,:3][dots]=col; print(n,'dots',int(dots.sum()))
    cv2.imwrite(R+n+'.webp',out,[cv2.IMWRITE_WEBP_QUALITY,95])
