import torch,torch.nn as nn,os,json
from lib import V,H
from transformers import AutoModel
c=torch.load('m3.pt'); enc=AutoModel.from_pretrained('/home/claude/small/e5',dtype=torch.float32); enc.resize_token_embeddings(len(c['keep']))
class M(nn.Module):
    def __init__(s): super().__init__(); s.e=enc; s.h=nn.ModuleList([nn.Linear(384,len(V[h])) for h in H])
    def forward(s,x,m):
        h=s.e(input_ids=x,attention_mask=m).last_hidden_state; h=(h*m[...,None]).sum(1)/m.sum(1,keepdim=True); return tuple(k(h) for k in s.h)
n=M(); n.load_state_dict(c['sd']); n.eval(); x=torch.ones(1,9,dtype=torch.long)*50; m=torch.ones_like(x)
torch.onnx.export(n,(x,m),'m3.onnx',input_names=['x','m'],output_names=H,dynamic_axes={'x':{0:'b',1:'n'},'m':{0:'b',1:'n'}},dynamo=False)
from onnxruntime.quantization import quantize_dynamic,QuantType
quantize_dynamic('m3.onnx','m3.int8.onnx',weight_type=QuantType.QInt8,per_channel=True); print('MB',os.path.getsize('m3.int8.onnx')/1e6)
import onnxruntime as r,numpy as np
from tokenizers import Tokenizer
tok=Tokenizer.from_file('/home/claude/small/e5/tokenizer.json'); tok.no_padding(); new={k:i for i,k in enumerate(c['keep'])}
s=r.InferenceSession('m3.int8.onnx'); same=0; full={l.split('\t')[0]:json.loads(l.split('\t')[1]) for l in open('m3.exam3.tsv')}
f=open('q3.exam3.tsv','w'); N=0
for l in open('/home/claude/exam_sealed/exam3.tsv',encoding='utf-8'):
    p=l.split('\t'); a=[new.get(i,3) for i in tok.encode('query: '+p[2]).ids[:48]]; o=s.run(None,{'x':np.array([a]),'m':np.ones((1,len(a)),dtype=np.int64)}); z={h:V[h][int(o[i][0].argmax())] for i,h in enumerate(H)}
    f.write(p[0]+'\t'+json.dumps(z)+'\n'); N+=1; same+=all(z[h]==full[p[0]][h] for h in H)
f.close(); print('same as full',same,N)
