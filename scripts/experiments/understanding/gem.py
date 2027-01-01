import json,time
from llama_cpp import Llama,LlamaGrammar
import lib
llm=Llama(model_path='/home/claude/gem/gemma.gguf',n_ctx=4096,n_threads=2,n_batch=512,swa_full=True,verbose=False)
alt=lambda v:'('+' | '.join('"\\"%s\\""'%x for x in v)+')'
gr=LlamaGrammar.from_string('root ::= "{" '+' "," '.join('"\\"%s\\":" %s'%(k,alt(v)) for k,v in lib.V.items())+' "}"\n',verbose=False)
S=open('FIELDS.md',encoding='utf-8').read()+'''
Examples:
"Saleem se kitne paise lene hain" {"door":"book","about":"balance","want":"amount","pick":"none","side":"in","not":"no","when":"none"}
"which company did we buy the most from last month" {"door":"book","about":"purchase","want":"which","pick":"most","side":"out","not":"no","when":"last_month"}
"kaun se gahak is hafte nahi aaye" {"door":"book","about":"sale","want":"who","pick":"none","side":"in","not":"yes","when":"this_week"}
"app ka rang kaise badlun" {"door":"help","about":"none","want":"none","pick":"none","side":"none","not":"no","when":"none"}
"Saleem ko 300 ki cheeni di likh lo" {"door":"do","about":"none","want":"none","pick":"none","side":"out","not":"no","when":"none"}
"kya haal hai" {"door":"talk","about":"none","want":"none","pick":"none","side":"none","not":"no","when":"none"}
Reply with the JSON only.'''
out=open('gemma.exam.tsv','w',encoding='utf-8'); T=[]
for l in open('/home/claude/exam_sealed/exam.tsv',encoding='utf-8'):
    x=l.rstrip('\n').split('\t'); t0=time.time()
    r=llm.create_chat_completion([{'role':'system','content':S},{'role':'user','content':x[2]}],grammar=gr,max_tokens=120,temperature=0)
    T.append(time.time()-t0); out.write(f"{x[0]}\t{r['choices'][0]['message']['content']}\n"); out.flush()
print('DONE mean s',sum(T)/len(T))
