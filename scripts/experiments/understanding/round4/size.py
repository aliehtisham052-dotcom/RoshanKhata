# how big and how heavy on a phone-like run: whole vocabulary, and the vocabulary our nine languages really use
import json,gzip,glob,os,subprocess,sys,time
from r5 import *
import numpy as np
import unicodedata
S='/home/claude/small/src/'; T=[json.loads(x)['text'] for l in('ur','hi','ar','fa','bn','id','en') for x in gzip.open(S+f'massive/{l}.json.gz','rt')]
T+=[json.loads(l)['inputs'] for i,l in enumerate(open(S+'presto_train.jsonl')) if '"hi-IN"' in l or '"en-US"' in l]
T+=[p[1] for f in glob.glob(U+'v2/free/*.tsv')+glob.glob('free/*.tsv') for p in rd(f)]+[r[2] for r in rd(U+'v2/old.tsv')]+[x for f in glob.glob('dia/*.tsv') for p in rd(f) for x in p[1:4]]+[x for c in CARD.values() for x in c['text'].values()]
import subprocess as sp
q=sp.run("curl -sL -m 120 -r 200000000-240000000 https://huggingface.co/datasets/Mavkif/Roman-Urdu-Parl-split/resolve/main/train_set.csv",shell=True,capture_output=True).stdout.decode('utf-8','ignore').split('\n')[1:-1]; T+=q
used=set(json.loads(json.dumps(list(range(10)))))
c=Co.Counter(i for t in T for i in tok.encode(t).ids) if 'Co' in globals() else None
if c is None:
    import collections as Co; c=Co.Counter(i for t in T for i in tok.encode(t).ids)
def script(s):
    return all(ord(ch)<0x250 or 0x600<=ord(ch)<=0x6ff or 0x750<=ord(ch)<=0x77f or 0x900<=ord(ch)<=0x97f or 0x980<=ord(ch)<=0x9ff or ch=='\u2581' for ch in s)
voc=tok.get_vocab(); byscript=sorted({i for w,i in voc.items() if w.startswith('<') or (script(w) and not (w.isascii() and False))})
seen=sorted({i for i,n in c.items()}|set(range(10))); print('sentences',len(T),'pieces met',len(seen),'pieces in our scripts',len(byscript))
json.dump(seen,open('/home/claude/small/r4/seen.json','w'))
net=build(); net.load_state_dict(torch.load('r5.pt'),strict=False); net.eval()
class Out(nn.Module):
    def __init__(s,n,keep): super().__init__(); s.n=n; w=n.e.embeddings.word_embeddings.weight.data[torch.tensor(keep)].clone(); s.n.e.embeddings.word_embeddings=nn.Embedding.from_pretrained(w)
    def forward(s,x,m,p):
        h=s.n.e(input_ids=x,attention_mask=m).last_hidden_state; h=(h*p[...,None]).sum(1)/p.sum(1,keepdim=True); q,a,t=s.n.heads(h); return (*q,a,t,s.n.qv(h))
from onnxruntime.quantization import quantize_dynamic,QuantType
full=net.e.embeddings.word_embeddings.weight.data.clone()
for name,keep in(('whole',list(range(len(full)))),('met',seen)):
    net.e.embeddings.word_embeddings=nn.Embedding.from_pretrained(full); o=Out(net,keep).eval(); x=torch.ones(1,12,dtype=torch.long)*5
    torch.onnx.export(o,(x,torch.ones_like(x),torch.ones(1,12)),f'/tmp/{name}.onnx',input_names=['x','m','p'],dynamic_axes={k:{0:'b',1:'n'} for k in('x','m','p')},opset_version=17,dynamo=False)
    quantize_dynamic(f'/tmp/{name}.onnx',f'/tmp/{name}8.onnx',weight_type=QuantType.QInt8,op_types_to_quantize=['MatMul','Gather']); print(name,len(keep),'pieces; int8 file MB',round(os.path.getsize(f'/tmp/{name}8.onnx')/1e6,1),flush=True)
    print(sp.run([sys.executable,'-c',f'''
import onnxruntime as r,numpy as np,time,resource
import psutil
b=psutil.Process().memory_info().rss
o=r.SessionOptions();o.intra_op_num_threads=1;o.enable_cpu_mem_arena=False
s=r.InferenceSession("/tmp/{name}8.onnx",o);f={{"x":np.full((1,20),7),"m":np.ones((1,20),dtype=np.int64),"p":np.ones((1,20),dtype=np.float32)}}
s.run(None,f);t=time.time()
for _ in range(50):s.run(None,f)
print("memory added MB",round((psutil.Process().memory_info().rss-b)/1e6),"ms",round((time.time()-t)*20,1))'''],capture_output=True,text=True).stdout.strip(),flush=True)
