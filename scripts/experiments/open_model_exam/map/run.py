import time,json,sys
from llama_cpp import Llama,LlamaGrammar
llm=Llama(model_path='/home/claude/gem/gemma.gguf',n_ctx=4096,n_threads=2,n_batch=512,swa_full=True,verbose=False)
E={"door":["book","help","do","talk"],"about":"balance payment sale purchase stock expiry bill cheque installment expense cash profit staff invoice return order price scheme promise customer product backup setting entry message none".split(),"want":"amount quantity count date who which list reason compare none".split(),"pick":"most least last first all none".split(),"side":["in","out","none"]}
q='"\\""'
def alt(v): return '('+' | '.join('"\\"%s\\""'%x for x in v)+')'
g='root ::= "{" '+' "," '.join(['"\\"%s\\":" %s'%(k,alt(v)) for k,v in E.items()]+['"\\"not\\":" ("true" | "false")']+['"\\"%s\\":" str'%k for k in('name','item','when')])+' "}"\nstr ::= "\\"" [^"\\\\\\n]{0,40} "\\""\n'
gr=LlamaGrammar.from_string(g,verbose=False); S=open('map.txt',encoding='utf-8').read()
out=open('out.tsv','w',encoding='utf-8')
for l in open('set.tsv',encoding='utf-8'):
    i,t,gold=l.rstrip('\n').split('\t'); t0=time.time()
    r=llm.create_chat_completion([{'role':'system','content':S},{'role':'user','content':t}],grammar=gr,max_tokens=120,temperature=0)
    out.write(f"{i}\t{time.time()-t0:.1f}\t{r['choices'][0]['message']['content']}\n"); out.flush()
print('DONE')
