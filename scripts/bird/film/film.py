from walk2d import *
from PIL import Image,ImageDraw,ImageFont,ImageColor
import sys,subprocess
W,H=720,1280; R_=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','..','')+'app/src/main/res/font/'
FB=lambda z:ImageFont.truetype(R_+'manrope_bold.ttf',z); FR=lambda z:ImageFont.truetype(R_+'manrope_regular.ttf',z)
GR,GD,GO,PA,INK,SOFT_,LG=(27,94,58),(19,66,40),(212,160,42),(247,246,242),(26,26,24),(95,94,90),(231,242,234)
def _aa(d,b,fill,outline,width,shape,r=0):      # drawn four times as large and brought down: no stairs on a curve
    im=d._image; x0,y0,x1,y1=[int(math.floor(v)) if j<2 else int(math.ceil(v)) for j,v in enumerate(b)]; w,h=x1-x0+3,y1-y0+3; Z=4
    def mask(q):
        m=Image.new('L',(w*Z,h*Z),0); e=ImageDraw.Draw(m); z=((b[0]-x0+1+q)*Z,(b[1]-y0+1+q)*Z,(b[2]-x0+1-q)*Z,(b[3]-y0+1-q)*Z)
        if z[2]>z[0] and z[3]>z[1]: e.ellipse(z,fill=255) if shape=='o' else e.rounded_rectangle(z,max(0,(r-q)*Z),fill=255)
        return m.resize((w,h),Image.LANCZOS if 0 else Image.BOX)
    for col,q in((outline,0),(fill,width if outline else 0)):
        if col is None: continue
        c=ImageColor.getrgb(col) if isinstance(col,str) else tuple(col); m=mask(q)
        if im.mode=='RGBA': im.alpha_composite(Image.merge('RGBA',[Image.new('L',m.size,v) for v in c[:3]]+[m]),(max(0,x0-1),max(0,y0-1)),(max(0,1-x0),max(0,1-y0)))
        else: im.paste(c[:3],(x0-1,y0-1),m)
def rr(d,b,r,fill=None,outline=None,width=0): _aa(d,b,fill,outline,width,'r',r)
def dot(d,b,fill): _aa(d,b,fill,None,0,'o')
def toF(im): return cv2.cvtColor(np.asarray(im.convert('RGB')),cv2.COLOR_RGB2BGR).astype(f)/255
def shadow(bg,x,y,s,k=1.,wide=1.):
    a=np.zeros((H,W),f); cv2.ellipse(a,(int(x+6*s),int(y)),(int(100*s*wide),int(13*s)),0,0,360,1.,-1); a=cv2.GaussianBlur(a,(0,0),9*s+1)*.30*k; return bg*(1-a[...,None])+f([.16,.24,.18])*a[...,None]
def onto(bg,im): return im[...,:3]+bg*(1-im[...,3:])
@lru_cache(64)
def plain(no,title,sub):
    im=Image.new('RGB',(W,H),(232,240,235)); d=ImageDraw.Draw(im)
    for y in range(H):
        t=y/H; d.line((0,y,W,y),fill=(int(238-14*t),int(243-8*t),int(238-11*t)))
    d.ellipse((-140,1030,W+140,1290),fill=(214,226,218)); w=d.textlength(title,font=FB(46)); d.text((W/2,120),title,font=FB(46),fill=GR,anchor='mm'); d.text((W/2,178),sub,font=FR(27),fill=SOFT_,anchor='mm'); d.text((W/2,60),no,font=FB(22),fill=GO,anchor='mm'); return toF(im)
FL_Y=1110; FX=352; SB=1.22
def stand_scene(name,no,title,sub):
    for i,p in enumerate(A[name]):
        bg=plain(no,title,sub); y=p.get('y',0)*SB; bg=shadow(bg,FX,FL_Y,SB,1+y/260); bg=onto(bg,bird(p,W,H,SB,FX,FL_Y+y)); yield numbers(bg,i/24) if name=='count' else bg
def numbers(bg,t):      # the count itself, one figure at each touch of the wing
    for n,a in enumerate(CNT):
        k=ease((t-a+.06)/.22); o=min(1,k*1.6)*ease((2.95-t)/.28)
        if o<=.01: continue
        z=(34+6*max(0,1-abs(t-a-.12)/.14))*(.62+.38*k); x,y=(560,610,650)[n],(905,800,690)[n]; L=Image.new('RGBA',(120,120),(0,0,0,0)); d=ImageDraw.Draw(L); dot(d,(60-z,60-z,60+z,60+z),GR); d.text((60,60),str(n+1),font=FB(int(z*1.15)),fill='white',anchor='mm')
        q=np.asarray(L).astype(f)/255; al=q[...,3:]*o; bg=bg.copy(); r_=bg[y-60:y+60,x-60:x+60]; bg[y-60:y+60,x-60:x+60]=r_*(1-al[:,:r_.shape[1]])+q[:,:r_.shape[1],2::-1]*al[:,:r_.shape[1]]
    return bg
NW3=json.load(open('walk.json')); WX=[q*584.6*SC3 for q in NW3['x']]; WN=NW3['n']
def walkframes(): # (picture, how far he has come) of the whole walk with the turn at both ends
    o=[(turnto(k),0,282.) for k in(1.5,3.5,5.5,7.5,9,10.2,11.6,13.5,15.5,17.5,19.2,20)]+[(join3(t),0,None) for t in(.2,.35,.48,.6,.75,1)]
    o+=[(w3d(i),WX[i],None) for i in range(1,WN)]+[(join3(t),WX[-1],None) for t in(.75,.6,.48,.35,.2,0)]+[(turnto(k),WX[-1],282.) for k in(19.2,17.5,15.5,13.5,11.6,10.2,9,7.5,5.5,3.5,1.5)]; return o
def soft_marks(bg,off): return bg
def walk_scene(no,title,sub,s=.77,x0=226):
    base=dict(near=('O',0),far=('O',0),head=('STAND','STAND',0))
    for i in range(8): yield onto(shadow(plain(no,title,sub),x0,FL_Y,s),bird(dict(base,breath=i/20),W,H,s,x0,FL_Y))
    for im,dx,_ in walkframes(): x=x0+dx*s; yield onto(shadow(plain(no,title,sub),x,FL_Y,s,1,1.1),put(im,W,H,s,x,FL_Y))
    for i in range(12): yield onto(shadow(plain(no,title,sub),x,FL_Y,s),bird(dict(base,lid=blink(i/24,(.2,))),W,H,s,x,FL_Y))
def flown(T,path,sc,t,mirror=False,n=3):       # the bird in the air, with the blur a fast wing has
    vx=(path(min(T-1e-3,t+.05))[0]-path(max(0,t-.05))[0])/.10/sc(t); p=fly(t,T,vx); x,y=path(t); o=bird(p,W,H,sc(t),x,y-p['bob']*sc(t),mirror=mirror)
    return o
def fly_scene(no,title,sub):
    T=4.4; s=.74; base=dict(near=('O',0),far=('O',0),head=('STAND','STAND',0)); x0=218
    pre=clip(.90,dz=[(0,0),(.08,30),(.76,-4)],near=('O',[(0,0),(.04,4)]),far=('O',[(0,0),(.04,4)]),lean=[(0,0),(.08,7),(.72,3)],nod=[(0,0),(.1,-6)],tail=[(0,0),(.1,10)])
    for p in pre: yield onto(shadow(plain(no,title,sub),x0,FL_Y,s),bird(p,W,H,s,x0,FL_Y))
    XS=f([0,.12,.35,.6,.82,1]); xs=f([x0,238,315,400,452,470]); ys=f([0,-190,-470,-430,-190,0])
    def c(v,t):
        u=min(.9999,max(0,t/T)); i=int(np.searchsorted(XS,u,'right')-1); h=XS[i+1]-XS[i]; k=(u-XS[i])/h; m=lambda j:0 if j in(0,len(v)-1) else (v[j+1]-v[j-1])/(XS[j+1]-XS[j-1]); return (2*k**3-3*k*k+1)*v[i]+(k**3-2*k*k+k)*h*m(i)+(3*k*k-2*k**3)*v[i+1]+(k**3-k*k)*h*m(i+1)
    path=lambda t:(c(xs,t),FL_Y+c(ys,t)*(1 if t<T else 0))
    for i in range(int(T*24)): t=i/24; x,y=path(t); k=max(.15,1+(y-FL_Y)/520); yield onto(shadow(plain(no,title,sub),x,FL_Y,s,k,1.2-.3*k),flown(T,path,lambda q:s,t))
    post=clip(.9,dz=[(0,0),(.01,26),(.22,0)],near=('O',[(0,3.9),(.03,0)]),far=('O',[(0,3.9),(.03,0)]),lean=[(0,0),(.02,4),(.3,0)],nod=[(0,3),(.05,-3),(.4,0)],tail=[(0,10),(.05,0)],blinks=(.7,))
    for p in post: yield onto(shadow(plain(no,title,sub),470,FL_Y,s),bird(p,W,H,s,470,FL_Y))
# ------------------------------------------------------------------ inside the app (a sample screen, invented names)
def screen(no,title,why):
    im=Image.new('RGB',(W,H),PA); d=ImageDraw.Draw(im); d.rectangle((0,0,W,118),fill=GD); d.text((W/2,38),no,font=FB(20),fill=(255,218,107),anchor='mm'); d.text((W/2,80),title,font=FB(33),fill='white',anchor='mm'); d.text((W/2,150),why,font=FR(24),fill=SOFT_,anchor='mm'); return im,d
def card(d,b,fill='white',line=(222,226,220)): rr(d,b,22,fill=fill,outline=line,width=2)
def row(d,y,name,amt,col,hot=False): card(d,(36,y,W-36,y+92),fill=LG if hot else 'white',line=GR if hot else (222,226,220)); dot(d,(56,y+18,112,y+74),LG if not hot else 'white'); d.text((84,y+46),name[0],font=FB(28),fill=GR,anchor='mm'); d.text((132,y+46),name,font=FB(27),fill=INK,anchor='lm'); d.text((W-60,y+46),amt,font=FB(27),fill=col,anchor='rm')
def pop(im,draw,b,k,cx,cy):      # draws the whole thing full size and lets it grow out of (cx,cy)
    if k<=.02: return
    x0,y0,x1,y1=b; m=6; L=Image.new('RGBA',(x1-x0+2*m,y1-y0+2*m),(0,0,0,0)); draw(ImageDraw.Draw(L),x0-m,y0-m)
    if k<1: L=L.resize((max(2,int(L.width*k)),max(2,int(L.height*k))),Image.LANCZOS)
    im.paste(L,(int(cx+(x0-m-cx)*k),int(cy+(y0-m-cy)*k)),L)
def bubble(im,b,t,z=27,k=1.):
    def dr(d,ox,oy):
        rr(d,(b[0]-ox,b[1]-oy,b[2]-ox,b[3]-oy),24,fill='white',outline=GR,width=3)
        for j,l in enumerate(t.split('\n')): d.text((b[0]+28-ox,b[1]+24+j*38-oy),l,font=FB(z),fill=INK)
    pop(im,dr,b,k,b[0]+30,b[3])
RED,GRE=(163,45,45),(15,110,86)
def morning():
    NT=18; MS=13
    s=.62; fy=1050; x0=-75; T=[]; wf=walkframes()
    def bg(k,tail=0):
        im,d=screen('APP KE ANDAR  1','Subah ka salaam','Din mein sirf aik baar, Home par'); 
        for j,(a,b,c) in enumerate((('Lena hai','Rs 84,500',GRE),('Dena hai','Rs 21,000',RED))): card(d,(36+j*330,200,36+j*330+318,330)); d.text((60+j*330,238),a,font=FR(25),fill=SOFT_,anchor='lm'); d.text((60+j*330,288),b,font=FB(34),fill=c,anchor='lm')
        for j,n in enumerate(('Khata','Cashbook','Bills','Maal','Plans','Expiry')): x=36+(j%3)*220; y=360+(j//3)*150; card(d,(x,y,x+208,y+136)); rr(d,(x+76,y+22,x+132,y+78),16,fill=LG); d.text((x+104,y+106),n,font=FB(23),fill=INK,anchor='mm')
        d.line((0,fy+4,W,fy+4),fill=(214,220,212),width=3); rr(d,(36,1096,W-36,1176),40,fill='white',outline=(200,212,202),width=2); d.text((70,1136),'Hisaab poochein…',font=FR(26),fill=SOFT_,anchor='lm'); bubble(im,(392,770,694,930),'Assalam o alaikum!\nAaj 3 wasooliyan\nbaqi hain.',25,k); return toF(im)
    B0=bg(0); 
    for _ in range(6): yield onto(B0,put(wf[NT][0],W,H,s,-900,fy))
    for j,(im,dx,_) in enumerate(wf[NT+MS:]): x=x0+dx*s-46*max(0,1-j/16)**1.5; yield onto(shadow(B0,x,fy,s,1,1.1),put(im,W,H,s,x,fy))
    for i,p in enumerate(A['salaam']): yield onto(shadow(bg(ease((i-10)/7)),x,fy,s),bird(p,W,H,s,x,fy))
    for p in A['stand'][:22]: yield onto(shadow(bg(1),x,fy,s),bird(p,W,H,s,x,fy))
def ask():
    QW=60+int(FB(27).getlength('Ali Raza ka baqaya kitna?'))
    s=.78; fy=1110; x=250
    def bg(q,dots,k):
        im,d=screen('APP KE ANDAR  2','Sawal aur jawab','Sunta hai, sochta hai, phir khate se batata hai'); 
        def dr(d,ox,oy): rr(d,(W-36-QW-ox,200-oy,W-36-ox,272-oy),26,fill=GR); d.text((W-66-ox,236-oy),'Ali Raza ka baqaya kitna?',font=FB(27),fill='white',anchor='rm')
        pop(im,dr,(W-36-QW,200,W-36,272),q,W-36,272)
        if dots>=0: rr(d,(36,300,170,366),26,fill='white',outline=(200,212,202),width=2); [dot(d,(66+j*28,326-(6 if int(dots*6)%3==j else 0),80+j*28,340-(6 if int(dots*6)%3==j else 0)),GR) for j in range(3)]
        base=im.copy() if 0<k<1 else None
        if k>0:
            y=300+int(24*(1-k)); card(d,(36,y,W-36,y+200)); d.text((66,y+44),'Ali Raza ka baqaya',font=FR(26),fill=SOFT_,anchor='lm'); d.text((66,y+98),'Rs 12,500',font=FB(46),fill=GRE,anchor='lm'); d.text((66,y+156),'2 udhaar, 1 wasooli  ·  poora khata dekhein',font=FR(24),fill=GR,anchor='lm')
        if base is not None: im=Image.blend(base,im,k); d=ImageDraw.Draw(im)
        d.line((0,fy+4,W,fy+4),fill=(214,220,212),width=3); return toF(im)
    for i,p in enumerate(A['listen']): yield onto(shadow(bg(ease((i-14)/8),-1,0),x,fy,s),bird(p,W,H,s,x,fy))
    for i,p in enumerate(A['think'][2:]): yield onto(shadow(bg(1,i/24,0),x,fy,s),bird(p,W,H,s,x,fy))
    for i,p in enumerate(A['tell']): yield onto(shadow(bg(1,-1,ease((i-3)/8)),x,fy,s),bird(p,W,H,s,x,fy))
ROWS=[('Imran','Rs 4,200',GRE),('Ali Raza','Rs 12,500',GRE),('Kashif','Rs 900',GRE),('Naeem','Rs 7,000',RED)]
def guide_():
    s0,s1=.42,.42; y0=1110; x0=250; T=2.8; x1,y1=410,556
    def bg(hot):
        im,d=screen('APP KE ANDAR  3','Raasta dikhana','Aap poochein "Kashif kahan hai", woh urr kar wahan jata hai'); [row(d,(190,296,664,770)[j],n,a,c,hot and j==2) for j,(n,a,c) in enumerate(ROWS)]; d.line((0,y0+4,W,y0+4),fill=(214,220,212),width=3); return toF(im)
    B0,B1=bg(False),bg(True); y1=662
    pre=clip(.90,dz=[(0,0),(.08,30),(.76,-4)],near=('O',[(0,0),(.04,4)]),far=('O',[(0,0),(.04,4)]),lean=[(0,0),(.08,7),(.72,3)],nod=[(0,0),(.1,-6)],tail=[(0,0),(.1,10)])
    for p in pre: yield onto(shadow(B0,x0,y0,s0),bird(p,W,H,s0,x0,y0))
    def path(t): u=t/T; return x0+(x1-x0)*ease(u/.42),y0+(y1-46-y0)*ease((u-.02)/.80)+46*ease((u-.72)/.28)
    for i in range(int(T*24)): t=i/24; k=ease(t/T); yield onto(shadow(B0,path(t)[0],y0,s0,max(0,1-3*k)),flown(T,path,lambda q:s0+(s1-s0)*ease(q/T),t))
    post=clip(.75,dz=[(0,0),(.01,24),(.22,0)],near=('O',[(0,3.9),(.03,0)]),far=('O',[(0,3.9),(.03,0)]),lean=[(0,0),(.02,4),(.3,0)],nod=[(0,3),(.05,-3),(.4,0)],tail=[(0,10),(.05,0)])
    for p in post: yield onto(shadow(B0,x1,y1,s1,.7),bird(p,W,H,s1,x1,y1))
    for i,p in enumerate(A['tell']): yield onto(shadow(B0+(B1-B0)*ease((i-4)/6),x1,y1,s1,.7),bird(p,W,H,s1,x1,y1))
def cleared():
    s=.80; fy=1110; x=352
    def bg(v,k,hot=1.):
        if v==0 and hot<1: return bg(0,1)*hot+bg(-1,0)*(1-hot)
        im,d=screen('APP KE ANDAR  4','Hisaab barabar','Gahak ka baqaya sifar ho to khushi'); card(d,(36,200,W-36,400),fill=LG if v==0 else 'white',line=GR if v==0 else (222,226,220)); d.text((W/2,244),'Kashif ka baqaya',font=FR(27),fill=SOFT_,anchor='mm'); d.text((W/2,310),f'Rs {max(0,v):,}',font=FB(58),fill=GRE,anchor='mm')
        if k>0: d.text((W/2,370),'Hisaab barabar',font=FB(26),fill=GR,anchor='mm')
        d.line((0,fy+4,W,fy+4),fill=(214,220,212),width=3); return toF(im)
    for i,p in enumerate(A['read'][:44]): yield onto(shadow(bg(int(round(900*(1-ease((i-10)/28))/50)*50) or -1,0),x,fy,s),bird(p,W,H,s,x,fy))
    n=6
    for i in range(n): p=dict(A['read'][43]); a=i/n; p['head']=('STAND','READ',1-ease(a)); p['nod']*=1-a; p['lean']*=1-a; yield onto(shadow(bg(0,1,ease((i+1)/n)),x,fy,s),bird(p,W,H,s,x,fy))
    for p in A['glad']: y=p.get('y',0)*s; yield onto(shadow(bg(0,1),x,fy,s,1+y/200),bird(p,W,H,s,x,fy+y))
def empty():
    s=.80; fy=1000; x=250
    def bg(k):
        im,d=screen('APP KE ANDAR  5','Khali khata','Naye aadmi ko pehla qadam dikhata hai'); d.text((W/2,300),'Abhi koi gahak nahi',font=FB(34),fill=INK,anchor='mm'); d.text((W/2,350),'Pehla gahak likhein, hisaab shuru.',font=FR(27),fill=SOFT_,anchor='mm'); d.line((0,fy+4,W,fy+4),fill=(214,220,212),width=3); q=4*k; rr(d,(400-q,1080-q,684+q,1164+q),42,fill=GR); d.text((542,1122),'+  Naya gahak',font=FB(29),fill='white',anchor='mm'); return toF(im)
    for i,p in enumerate(A['tell']): yield onto(shadow(bg(max(0,math.sin(i/24*2*math.pi*1.1)) if 14<i<72 else 0),x,fy,s),bird(p,W,H,s,x,fy))
def due():
    s=.80; fy=1110; x=352
    def bg(k):
        im,d=screen('APP KE ANDAR  6','Zaroori khabar','Expiry ya cheque ki tareekh qareeb ho, din mein aik baar'); y=200-int(20*(1-k)); base=im.copy()
        if k>0: card(d,(36,y,W-36,y+170),fill=(253,244,220),line=GO); d.text((66,y+50),'3 cheezon ki expiry qareeb hai',font=FB(30),fill=(92,74,22),anchor='lm'); d.text((66,y+112),'Sab se pehli: 12 din baqi  ·  dekhein',font=FR(26),fill=(92,74,22),anchor='lm'); im=Image.blend(base,im,min(1,k)); d=ImageDraw.Draw(im)
        d.line((0,fy+4,W,fy+4),fill=(214,220,212),width=3); return toF(im)
    for i,p in enumerate(A['warn']): yield onto(shadow(bg(ease(i/8)),x,fy,s),bird(p,W,H,s,x,fy))
def quiet():
    s=.44; fy=1010; x=590
    def bg(txt,cur):
        im,d=screen('APP KE ANDAR  7','Kaam ke waqt khamosh','Jab aap likh rahe hon, woh baitha rehta hai, bolta nahi'); d.text((60,220),'Nayi entry',font=FB(34),fill=INK)
        for y,a,b in((290,'Gahak','Imran'),(420,'Raqam',txt+('|' if cur else ''))): d.text((60,y),a,font=FR(24),fill=SOFT_); card(d,(48,y+34,W-48,y+110),line=GR if a=='Raqam' else (222,226,220)); d.text((76,y+72),b,font=FB(30),fill=INK,anchor='lm')
        d.line((0,fy+4,W,fy+4),fill=(214,220,212),width=3); rr(d,(48,1060,W-48,1144),42,fill=GR); d.text((W/2,1102),'Save (aap khud dabayein)',font=FB(28),fill='white',anchor='mm'); return toF(im)
    q=clip(4.6,dz=[(0,0),(.15,39),(4.0,39)],lean=[(0,0),(.15,5),(.6,0)],nod=[(0,0),(.2,5),(.7,0),(2.0,3),(3.0,-2)],tail=[(0,0),(.2,16)],near=('O',[(0,0),(.1,.7),(.5,0)]),far=('O',[(0,0),(.1,.7),(.5,0)]),blinks=(1.1,2.3,3.4))
    for i,p in enumerate(q): t=i/24; n=max(0,min(5,int((t-1.2)/.4))); yield onto(shadow(bg('4,200'[:n],int(t*2)%2==0),x,fy,s),bird(p,W,H,s,x,fy))
K='KIRDAR  '
SC=[(lambda k=k,n=n,t=t,u=u:stand_scene(k,K+str(n),t,u)) for n,(k,t,u) in enumerate((('stand','Khara rehna','Saans, palak, taj ka jhool'),('salaam','Salaam','Par seene par, thora jhuk kar'),('listen','Sunna','Aap ki taraf jhuk kar, "ji ji"'),('think','Sochna','Oopar dekh kar yaad karna'),('read','Parhna','Khata satar satar dekhna'),('count','Ginna','Par saamne utha kar: aik, do, teen'),('tell','Batana','Doosre par se dikhana aur bolna'),('puzzled','Uljhan','Samajh na aaye to dobara poochna'),('warn','Khabardar','Sanjeeda chehra, aik par aage'),('soft','Hamdardi','Naram aankhein, dheemi baat'),('glad','Khushi','Poore par, teen halki uchhal'),('sit','Baithna aur uthna','Fursat mein baith jana')),1)]
SC+=[lambda:walk_scene(K+'13','Chalna','Chalte chalte aap ki taraf dekhna'),lambda:fly_scene(K+'14','Urna','Jhukna, uchhalna, urna, naram utarna'),lambda:stand_scene('bye',K+'15','Alvida','Khula par hila kar')]
SC+=[morning,ask,guide_,cleared,empty,due,quiet]
if __name__=='__main__':
    os.makedirs('fr',exist_ok=True); step=int(os.environ.get('STEP','1'))
    for a in sys.argv[1:]:
        k=int(a)
        for i,q in enumerate(SC[k]()):
            if i%step==0: cv2.imwrite(f'fr/{k:02d}_{i:04d}.jpg',(q*255).clip(0,255).astype(np.uint8),[1,97])
        print('scene',k,i+1,flush=True)
