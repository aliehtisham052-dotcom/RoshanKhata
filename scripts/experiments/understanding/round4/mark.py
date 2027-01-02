# does he understand every kind of shop alike: the same lessons' frames, filled with each trade's own goods he was never given
import sys; sys.path.insert(0,'/home/claude/small/r9'); from think import *; import os
if os.environ.get('CARDS'): CARD.clear(); CARD.update(json.load(open(os.environ['CARDS']))); KS[:]=list(CARD)
TR=dict(agri='confidor,sulphur,wanda bag,tractor oil,maize seed,spray pump',kiryana='daal mash,besan,ketchup,sewiyan,haldi packet,naswar',medical='paracetamol,insulin,drip set,bandage,brufen syrup,thermometer',mobile='iphone back cover,tempered glass,powerbank,sim jacket,data cable,handsfree',hardware='hinges,screwdriver,nut bolt,silicon tube,saw blade,door lock',dairy='khoya,lassi,paneer,desi ghee dabba,dahi,cream',tailor='astar,buttons,zip,sherwani,thread cone,shalwar suit',auto='brake shoe,clutch plate,mobil oil,spark plug,air filter,headlight',furniture='sofa set,dining table,almirah,foam mattress,bed side,office chair',salon='facial kit,hair color,wax,nail polish,shampoo sachet,hair cut',solar='inverter,panel 550 watt,lithium battery,charge controller,dc wire,stand',general='plastic balti,thermos,notebook,toy car,umbrella,wall clock',clothing='khaddar suit,dupatta,jeans,kurta,bed sheet,shawl',footwear='peshawari chappal,joggers,sandals,school shoes,sole,khussa',electronics='led tv,washing machine,fridge,ceiling fan,iron,juicer',restaurant='biryani,karahi,naan,zinger burger,raita,chai',bakery='patties,cake,rusk,cream roll,bun,khatai',meat='mutton,chicken,keema,kaleji,beef,fish',produce='aloo,pyaz,tamatar,kela,saib,adrak',stationery='geometry box,register,marker,chart paper,ball pen,glue stick',cosmetics='lipstick,face wash,perfume,kajal,sunblock,foundation',building='eent,bajri,rait,saria,marble,grill',fuel='petrol,diesel,lpg cylinder,kerosene,engine oil,cng kit',wholesale='carton,tin dabba,bulk chini,tissue petti,detergent bora,jam ki petti',other='patang,aquarium,bird cage,cricket bat,guitar,bicycle')
MODEL=sys.argv[1]; net=load(MODEL.split('+')); cm=cmat(net,KS).numpy(); fx={q[0]:q for f in glob.glob(U+'v2/audit/done*.tsv') for q in rd(f)}; TS=set(dec.T); L=[]
for f in glob.glob(U+'v2/free/*.tsv')+glob.glob('/home/claude/small/r7/gap/*.tsv'): L+=[(p[0],p[1],tuple(p[2:8])) for p in rd(f) if len(p)==9 and '{item}' in p[1] and p[0] in('ur-Latn','en','id') and tuple(p[2:8]) in TS]
r=random.Random(2); L=r.sample(L,min(400,len(L))); print('frames',len(L),Co.Counter(x[0] for x in L))
def score(fill_):
    X=out(net,[(fl(t.replace('{item}',fill_(i)),lg,random.Random(i)),'','','') for i,(lg,t,_) in enumerate(L)]); return sum(key(*cand(x[0],cm@x[1])[0][1:])==key(m,None) for x,(_,_,m) in zip(X,L))
OUT_={'tent service':'shamiana,degh,chandni,stage light','printing press':'panaflex,wedding card,brochure,visiting card','gym':'protein tub,dumbbell,membership,skipping rope','academy':'admission form,test series,monthly tuition,prospectus','marriage hall':'hall booking,valet,floral arch,buffet','car wash':'body polish,vacuum,foam wash,dashboard spray','florist':'gajra,rose bouquet,haar,lily stem','courier':'small parcel,cod delivery,flyer bag,document packet','optics':'bifocal lens,frame,contact lens,lens solution','gas station shop':'coolant,tyre foam,ice cream,energy drink','handicraft':'ajrak,clay pot,blue pottery,ralli','vet clinic':'calf starter,deworming dose,horse shoe,ear tag','bookmaker of shoes':'welt,insole,eyelet,heel tip','scrap dealer':'copper scrap,raddi,old battery,iron kabar','fishing gear':'reel,fishing net,hook,float'}
AO=[]
for k,v in OUT_.items(): v=v.split(','); sc=score(lambda i:v[i%len(v)]); AO.append(sc)
print('15 trades outside the list, mean',sum(AO)/len(AO),'of',len(L),'lowest',min(zip(AO,OUT_)))
print('goods he was taught',score(lambda i:G['L'][i%len(G['L'])]))
for k,v in TR.items(): v=v.split(','); sc=score(lambda i:v[i%len(v)]); AV=globals().setdefault('AV',[]); AV.append(sc); print(k,sc,end=' | ',flush=True)
print('\nmean over 25 trades',sum(AV)/len(AV),'of',len(L))
print(); DEV,_=pickle.load(open(D+'c.pkl','rb')); by=Co.defaultdict(list); T=Co.Counter()
FN=dict(exam5='exam5_s',exam4='exam4_s',exam3='exam3',probe=None)
for k,v in SETS.items():
    lg=[p[1] for p in rd(f'/home/claude/exam_sealed/{FN[k]}.tsv')] if FN[k] else [p[0] for p in rd('/home/claude/small/r7/probe/probe.tsv')]
    for z,x,l in zip(v,out(net,v),lg):
        c=cand(x[0],cm@x[1]); g=[y.split('|') for y in z[4]]; ok,sd=right(c[0][1],c[0][2],g,z[5]); T[k]+=ok; T['all']+=ok; T['side']+=sd; T['three']+=any(right(q[1],q[2],g,z[5])[0] for q in c[:3]); by[l if len(l)<8 else 'probe'].append(ok)
print(MODEL,'DEV first of 1560',dict(T)); print({k:f'{sum(v)}/{len(v)}={100*sum(v)/len(v):.0f}%' for k,v in sorted(by.items())})

HD='/home/claude/small/r9/hold/'; h=[p for p in rd(HD+'slang.tsv')+rd(HD+'rec_near.tsv')]; X=out(net,[(fl(p[1],p[0],random.Random(i)),'','','') for i,p in enumerate(h)]); ok=[key(*cand(x[0],cm@x[1])[0][1:])==key(tuple(p[2:8]),None) if p[2] in('book','do') else cand(x[0],cm@x[1])[0][1][0]==p[2] for p,x in zip(h,X)]
print('slang and near, held out',sum(ok),len(ok))
if 'r_photo' in CARD:
    h=[p for f in glob.glob(HD+'rec_*.tsv') if 'near' not in f for p in rd(f)]; X=out(net,[(p[1],'','','') for p in h]); C_=[cand(x[0],cm@x[1]) for x in X]; print('new records, held out: first',sum(c[0][2]==p[2] for p,c in zip(h,C_)),'three',sum(any(q[2]==p[2] for q in c[:3]) for p,c in zip(h,C_)),'of',len(h))
T5=rd('/home/claude/exam_sealed/exam5_d.tsv'); B=read(net,torch.tensor(cm),KS,[(p[4],p[2],p[3],p[5] if p[5] in ROLE else '') for p in T5]); ok=0
for p,a in zip(T5,B):
    g=[x.split('|') for x in p[8:15]]; cd=[x for x in p[15].split('|') if x] if len(p)>15 else []; act=p[6].split('|'); ok+=a['act'] in act and (mean_right(a,g,cd)[0] or act[0] in('no','stop'))
print('turns exam5',ok,'of',len(T5))

h=rd(HD+'svc.tsv'); sv=[p[1] for p in rd('/home/claude/small/r9/service/services.tsv')]; X=out(net,[(fl(p[1].replace('{item}',sv[i%len(sv)]) if p[0] in('ur-Latn','en','id') else p[1],p[0],random.Random(i)),'','','') for i,p in enumerate(h)]); print('service, held out',sum(key(*cand(x[0],cm@x[1])[0][1:])==key(tuple(p[2:8]),None) if p[2] in('book','do') else cand(x[0],cm@x[1])[0][1][0]==p[2] for p,x in zip(h,X)),'of',len(h))
