# the owner's 2D pictures on one 560 canvas (their own pixels)
import cv2,numpy as np,re,os
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','..','')
S=560; Z=560/512
PIC={}
for m in re.finditer(r'^\s+([A-Z_]+)\(([\d.]+)f, ([\d.]+)f, ([\d.]+)f, ([\d.]+)f(.*)\)[,;]',open(R+'scripts/bird/pictures/places.txt').read(),re.M):
    PIC[m[1]]=tuple(float(m[i]) for i in(2,3,4,5))
def load(n):
    im=cv2.imread(f'{R}scripts/bird/pictures/{n.lower()}.webp',cv2.IMREAD_UNCHANGED).astype(np.float32)/255
    im[...,:3]*=im[...,3:]; x,y,w,h=[q*Z for q in PIC[n]]
    M=np.float32([[w/im.shape[1],0,x],[0,h/im.shape[0],y]])
    return cv2.warpAffine(im,M,(S,S),flags=cv2.INTER_CUBIC).clip(0,1)
BG=np.float32([.910,.941,.922])[::-1]
def flat(im,bg=BG): return (im[...,:3]+(1-im[...,3:])*bg).clip(0,1)
def grid(im,z=1.6):
    a=(cv2.resize(flat(im),None,fx=z,fy=z,interpolation=cv2.INTER_CUBIC)*255).astype(np.uint8)
    for k in range(0,S,20):
        c=(120,120,255) if k%100==0 else (215,215,215); cv2.line(a,(int(k*z),0),(int(k*z),a.shape[0]),c,1); cv2.line(a,(0,int(k*z)),(a.shape[1],int(k*z)),c,1)
        if k%40==0: cv2.putText(a,str(k),(int(k*z)+1,10),0,.38,(0,0,200),1); cv2.putText(a,str(k),(1,int(k*z)+4),0,.38,(0,0,200),1)
    return a
