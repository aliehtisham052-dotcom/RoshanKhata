#!/usr/bin/env python3
"""Measures the outline of each of the bird's wing drawings among the parts, for HudhudRig's shapes. Usage: wing_shapes.py <dir of parts.png and parts.tsv>"""
import sys
import numpy as np
from PIL import Image
s=np.array(Image.open(sys.argv[1] + '/parts.png'))
t={l.split('\t')[0]:list(map(int,l.split('\t')[1:])) for l in open(sys.argv[1] + '/parts.tsv')}
# shoulder, direction in degrees (down is +)
W={'near':((231,291),119.0),'gladl':((240,308),None),'fold':((311,284),None),'far':((313,303),None),'gladr':((313,300),None)}
def prof(n):
    x0,y0,w,h,ox,oy=t[n]; a=s[y0:y0+h,x0:x0+w,3]>90; ys,xs=np.nonzero(a); X=xs+ox+.5; Y=ys+oy+.5
    (sx,sy),d=W[n]
    if d is None:
        r=np.hypot(X-sx,Y-sy); far=r>np.percentile(r,70); d=np.degrees(np.arctan2((Y[far]-sy).mean(),(X[far]-sx).mean()))
    c,sn=np.cos(np.radians(d)),np.sin(np.radians(d)); l=(X-sx)*c+(Y-sy)*sn; v=-(X-sx)*sn+(Y-sy)*c; L=np.percentile(l,99.7); u=l/L; lo=[];hi=[]
    for k in range(11):
        m=abs(u-k/10)<.06
        if m.sum()<5: lo.append(lo[-1]*.6);hi.append(hi[-1]*.6); continue
        lo.append(np.percentile(v[m],1)/L);hi.append(np.percentile(v[m],99)/L)
    f=lambda z:np.convolve(np.r_[z[0],z,z[-1]],[.25,.5,.25],'valid').round(3)
    names = dict(near='NEAR', gladl='GLAD_L', fold='FOLD', far='FAR', gladr='GLAD_R'); num = lambda z: ' '.join('%g' % q for q in z)
    print(f"        private val {names[n]} = shape({sx}f, {sy}f, {round(d % 360, 1)}f, {round(L, 1)}f, \"{num(f(np.array(lo)))}\",\n            \"{num(f(np.array(hi)))}\")")
for n in W: prof(n)
