import sys,subprocess
N='Naveed Gulzar Hashim Felix Anton اسلم सुरेंद्र جابر জলিল কামরান کامران اڪبر'.split()
G='chai patti|sabun|pipe|صابن|साबुन|lamps|زيت|صابونة|সাবান|صابون|صابڻ|lemari'.split('|'); CR={'لجابر':'جابر','জলিলকে':'জলিল'}
H='door about want pick side not when'.split(); R=[l.rstrip('\n').split('\t') for l in open('twins.tsv',encoding='utf-8')]
W='/home/claude/w/ex/'; f=open('/tmp/tw.tsv','w')
q=[]
for i,r in enumerate(R):
    for j in(1,3): q.append((f'{i}-{j}',r[0],r[j]))
import re
src=open(W+'Main.kt').read()
def names(s): return ' ; '.join(['person: '+n for n in N if n in s]+['goods: '+g for g in G if re.search(r'(?<!\w)'+g+r'(?!\w)',s)])
f.write(''.join('\t'.join((a,s,'','','',names(s)))+'\n' for a,l,s in q)); f.close()
subprocess.run(['java','-Xmx600m','-cp','out:/home/claude/kc/kotlinc/lib/kotlin-stdlib.jar','MainKt',sys.argv[1],'/tmp/tw.tsv','/tmp/tw_out.tsv','names'],check=True,cwd=W,stderr=subprocess.DEVNULL)
O={l.split('\t')[0]:l.rstrip('\n').split('\t') for l in open('/tmp/tw_out.tsv',encoding='utf-8')}
ok=one=0; bad=sure=0
for i,r in enumerate(R):
    z=[]
    for j in(1,3):
        m=O[f'{i}-{j}'][3].split(';'); p=float(m[0]); m=dict(zip(H,m[1:])); m['not']=m['not'].replace('no','none'); miss=[g for g in r[j+1].split() if m[g.split('=')[0]] not in g.split('=')[1].split('|')]
        z.append(not miss)
        if miss:
            bad+=1; sure+=p>=.85; print(f'{p:.2f}',r[0],r[j],'| want',miss,'got',' '.join(m.values()))
    ok+=all(z)
print(sys.argv[1],'pairs right',ok,'of',len(R),'sentences wrong',bad,'of them sure >=.85',sure)
