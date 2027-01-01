import json
g={l.split('\t')[0]:json.loads(l.rstrip('\n').split('\t')[2]) for l in open('/home/claude/gem/map/out.tsv',encoding='utf-8')}
c={'e5':[0,0,0],'gemma':[0,0,0]}
for l in open('full.set.tsv',encoding='utf-8'):
    i,t,w,o,_=l.rstrip('\n').split('\t'); w=dict(z.split('=') for z in w.split()); o=dict(z.split('=') for z in o.split())
    for n,p in(('e5',o),('gemma',g[i])):
        d=p['door'] in w['door'].split('|'); a='about' not in w or p['about']==w['about']
        c[n][0]+=d; c[n][1]+=d and a; c[n][2]+= i[0]=='t' and d
print('door, door+about, talk of 10',c)
import onnxruntime as r,os,time,resource
from onnxruntime.quantization import quantize_dynamic,QuantType
quantize_dynamic('full.onnx','q.onnx',weight_type=QuantType.QInt8); print('MB',os.path.getsize('q.onnx')/1e6)
