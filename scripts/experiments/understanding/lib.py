import random,re,glob
exec(open('/home/claude/small/u/CELLS.py').read())
ABOUT='none balance payment sale purchase stock expiry price expense cash profit cheque instalment return staff order scheme customer promise'.split()
V={'door':'book help do term talk outside'.split(),'about':ABOUT,'want':'none amount quantity count date who which list rate yesno compare reason'.split(),
'pick':'none most least first last'.split(),'side':'none in out'.split(),'not':['no','yes'],
'when':'none today yesterday this_week last_week this_month last_month this_year last_year season other'.split()}
H=list(V)
L={}
for l in C.split('\n'):
    a=l.split('|')[0].split(); L[a[0]]=dict(zip(['about','want','pick','side','not'],a[1:]),door='book')
for l in O.split('\n'):
    a=l.split('|')[0].split(); L[a[0]]=dict(about='none',want='none',pick='none',side=a[2],door=a[1]); L[a[0]]['not']='no'
W={
'ur-Latn':dict(today='aaj|aj|aaj ke din',yesterday='kal|guzre kal|kal ke din',this_week='is hafte|iss hafte|is hafty',last_week='pichle hafte|pichlay hafte|guzre hafte',this_month='is mahine|iss mahine|is maheene|is month',last_month='pichle mahine|pichlay mahine|guzre mahine|last month',this_year='is saal|iss saal|is sal',last_year='pichle saal|pichlay saal|guzre saal',season='is season|is season mein|is fasal par|is fasal mein',other='pichle das din mein|do mahine se|eid ke baad|march mein|teen din se|pichle 15 din|pandra din se|parson|jumme se|ramzan mein|peer ko|1 tareekh se|chaar din pehle'),
'ur':dict(today='آج|آج کے دن',yesterday='کل|گزشتہ روز|کل کے دن',this_week='اس ہفتے',last_week='پچھلے ہفتے|گزشتہ ہفتے',this_month='اس مہینے|اس ماہ',last_month='پچھلے مہینے|گزشتہ ماہ|پچھلے ماہ',this_year='اس سال',last_year='پچھلے سال|گزشتہ سال',season='اس سیزن میں|اس فصل پر|اس فصل میں',other='پچھلے دس دن میں|دو مہینے سے|عید کے بعد|مارچ میں|تین دن سے|پندرہ دن سے|پرسوں|جمعے سے|رمضان میں|پیر کو|یکم سے'),
'hi':dict(today='आज|आज के दिन',yesterday='कल|बीते कल',this_week='इस हफ्ते|इस सप्ताह',last_week='पिछले हफ्ते|पिछले सप्ताह',this_month='इस महीने|इस माह',last_month='पिछले महीने|पिछले माह',this_year='इस साल',last_year='पिछले साल',season='इस सीजन में|इस फसल पर',other='पिछले दस दिन में|दो महीने से|ईद के बाद|मार्च में|तीन दिन से|पंद्रह दिन से|परसों|दिवाली के बाद|सोमवार को|पहली तारीख से'),
'sd':dict(today='اڄ',yesterday='ڪالهه',this_week='هن هفتي',last_week='گذريل هفتي|پوئين هفتي',this_month='هن مهيني',last_month='گذريل مهيني|پوئين مهيني',this_year='هن سال',last_year='گذريل سال',season='هن فصل ۾|هن سيزن ۾',other='ڏهن ڏينهن ۾|ٻن مهينن کان|عيد کان پوءِ|مارچ ۾|ٽن ڏينهن کان|پرينهن|جمعي کان|سومر تي'),
'en':dict(today='today',yesterday='yesterday',this_week='this week',last_week='last week',this_month='this month',last_month='last month',this_year='this year',last_year='last year',season='this season',other='in the last ten days|for two months|since Eid|in March|in three days|since Friday|on Monday|since the first|the day before yesterday|in Ramadan'),
'ar':dict(today='اليوم|النهاردة',yesterday='أمس|امبارح',this_week='هذا الأسبوع|الأسبوع ده',last_week='الأسبوع الماضي|الأسبوع اللي فات',this_month='هذا الشهر|الشهر ده',last_month='الشهر الماضي|الشهر اللي فات',this_year='هذه السنة|هذا العام',last_year='السنة الماضية|العام الماضي',season='هذا الموسم',other='آخر عشرة أيام|من شهرين|بعد العيد|في مارس|من ثلاثة أيام|من يوم الجمعة|يوم الاثنين|في رمضان|أول أمس'),
'fa':dict(today='امروز',yesterday='دیروز',this_week='این هفته',last_week='هفته پیش|هفته گذشته|هفته قبل',this_month='این ماه',last_month='ماه پیش|ماه گذشته|ماه قبل',this_year='امسال',last_year='پارسال|سال گذشته',season='این فصل',other='ده روز اخیر|دو ماهه|بعد از عید|تو فروردین|سه روزه|از جمعه|دوشنبه|تو ماه رمضان|پریروز'),
'bn':dict(today='আজ|আজকে',yesterday='গতকাল|কালকে',this_week='এই সপ্তাহে',last_week='গত সপ্তাহে|আগের সপ্তাহে',this_month='এই মাসে|চলতি মাসে',last_month='গত মাসে|আগের মাসে',this_year='এই বছর|এ বছর',last_year='গত বছর',season='এই মৌসুমে',other='গত দশ দিনে|দুই মাস ধরে|ঈদের পরে|মার্চ মাসে|তিন দিন ধরে|শুক্রবার থেকে|সোমবারে|রমজানে|পরশু'),
'id':dict(today='hari ini',yesterday='kemarin',this_week='minggu ini',last_week='minggu lalu|minggu kemarin',this_month='bulan ini',last_month='bulan lalu|bulan kemarin',this_year='tahun ini',last_year='tahun lalu',season='musim ini',other='sepuluh hari terakhir|sejak dua bulan|setelah lebaran|di bulan maret|tiga hari ini|sejak jumat|hari senin|waktu ramadan|kemarin lusa')}
N={'L':'Akbar,Saleem,Nadeem,Farooq,Zubair,Tariq,Waseem,Iqbal,Shahid,Haji Sahab,Ramzan,Yousaf,Kashif,Arif Butt,Ghulam Rasool,Bashir,Munir,Sajid,Rafiq,Khalid,Asghar,Jameel,Naeem bhai,Chaudhry Anwar,Sana,Rubina,Budi,Siti,Rahman,Joseph,Omar,Hassan,Karim,Agus,Mehdi,Reza,Ravi,Sunil,Pooja'.split(','),
'A':'اکبر,سلیم,ندیم,فاروق,زبیر,طارق,وسیم,اقبال,شاہد,حاجی صاحب,رمضان,یوسف,کاشف,عارف بٹ,بشیر,منیر,ساجد,رفیق,خالد,اصغر,جمیل,چوہدری انور,ثنا,حسن,کریم,عمر,مهدی,رضا,محمود,سعید,ناصر'.split(','),
'D':'अकबर,सलीम,नदीम,फारूक,रवि,सुनील,पूजा,इकबाल,शाहिद,रमेश,सुरेश,यूसुफ,बशीर,मुनीर,साजिद,रफीक,खालिद,महेश,दिनेश,सीता'.split(','),
'B':'আকবর,সেলিম,নাদিম,ফারুক,রহমান,করিম,জামাল,কামাল,রফিক,খালেদ,সুমন,রুবিনা,হাসান,ইকবাল,বশির'.split(',')}
G={'L':'urea,DAP,zinc,cheeni,atta,chawal,ghee,sugar,cement,paint,lawn suit,cotton,chargers,mobile covers,panadol,cough syrup,roundup,NPK,potash,seed,wanda,khal,soap,surf,tea,oil,tiles,pipe,battery,tyre,shoes,biscuit,eggs,milk,beras,gula,minyak'.split(','),
'A':'یوریا,ڈی اے پی,زنک,چینی,آٹا,چاول,گھی,سیمنٹ,رنگ,کپڑا,چارجر,دوائی,بیج,کھاد,صابن,چائے,تیل,ٹائل,پائپ,بیٹری,جوتے,بسکٹ,انڈے,دودھ,رز,سکر,شکر,برنج,روغن'.split(','),
'D':'यूरिया,डीएपी,जिंक,चीनी,आटा,चावल,घी,सीमेंट,पेंट,कपड़ा,चार्जर,दवाई,बीज,खाद,साबुन,चाय,तेल,टाइल,पाइप,बैटरी,जूते,बिस्कुट,दूध'.split(','),
'B':'ইউরিয়া,ডিএপি,জিংক,চিনি,আটা,চাল,ঘি,সিমেন্ট,রং,কাপড়,চার্জার,ওষুধ,বীজ,সার,সাবান,চা,তেল,টাইলস,পাইপ,ব্যাটারি,জুতা,বিস্কুট,ডিম,দুধ'.split(',')}
K={'L':'Engro,FFC,Bayer,Syngenta,Nestle,Unilever,Madina Traders,Kisan Depot,Al Noor Agency,National Foods,Samsung,Gree,Star Textile,Bismillah Traders,Indofood,Square,Tapal'.split(','),
'A':'اینگرو,ایف ایف سی,بائر,نیسلے,یونی لیور,مدینہ ٹریڈرز,کسان ڈپو,النور ایجنسی,نیشنل فوڈز,سام سنگ,بسم اللہ ٹریڈرز,ٹپال'.split(','),
'D':'टाटा,बायर,नेस्ले,यूनिलीवर,इफको,शर्मा ट्रेडर्स,गुप्ता एजेंसी,सैमसंग,पतंजलि'.split(','),'B':'স্কয়ার,ইউনিলিভার,নেসলে,বায়ার,এসিআই,প্রাণ,মদিনা ট্রেডার্স,স্যামসাং'.split(',')}
P={'L':'Kot Ali,Chak 45,Mandi,Nizampur,Rahimabad,Sadar,Kotli,Gulshan'.split(','),'A':'کوٹ علی,چک پینتالیس,منڈی,نظام پور,رحیم آباد,صدر,کوٹلی'.split(','),'D':'रामपुर,सदर,मंडी,नवाबगंज'.split(','),'B':'রামপুর,সদর,নওয়াবগঞ্জ,মিরপুর'.split(',')}
SC={'ur-Latn':'L','en':'L','id':'L','ur':'A','sd':'A','ar':'A','fa':'A','hi':'D','bn':'B'}
LAB=lambda c,w:[V[h].index(w if h=='when' else L[c][h]) for h in H]
def own(lang,t):
    "a period written in the template itself"
    low=' '+t.lower()+' '
    for w in ('last_year','this_year','last_month','this_month','last_week','this_week','season','yesterday','today','other'):
        for x in W[lang][w].split('|'):
            if ' '+x.lower()+' ' in low: return w
def fill(lang,cell,t,r):
    s=SC[lang]; w='none'
    a,b=r.sample(N[s],2)
    if '{when}' in t:
        w=r.choice(['none','none']+V['when'][1:]); t=t.replace('{when}',r.choice(W[lang][w].split('|')) if w!='none' else '')
    else: w=own(lang,t) or 'none'
    n=str(r.choice([150,300,500,750,1000,1500,2000,2500,5000,12000,20000,50000,100000]))
    t=t.replace('{name2}',b).replace('{name}',a).replace('{item}',r.choice(G[s])).replace('{company}',r.choice(K[s])).replace('{village}',r.choice(P[s])).replace('{n}',n)
    if L[cell]['door']!='book': w='none'
    return re.sub(r'\s+',' ',t).strip(),w
def noise(lang,t,r):
    if r.random()<0.25: t=re.sub(r'[?؟।.!,،]','',t)
    if SC[lang]=='L':
        if r.random()<0.3: t=t.lower()
        if r.random()<0.25:
            for a,b in r.sample([('aa','a'),('ee','i'),('oo','u'),('kh','k'),('ai','e'),('ein','en'),('q','k'),('z','s'),('hai','he'),('mein','me'),('nahi','nai'),('kitna','ktna'),('kya','kia'),('se','sy'),('ch','c'),('v','w'),('tt','t')],3): t=t.replace(a,b)
    if r.random()<0.12 and len(t)>8:
        i=r.randrange(1,len(t)-2); t=t[:i]+(t[i+1:] if r.random()<.5 else t[i+1]+t[i]+t[i+2:])
    return t
def templates():
    o=[]; bad=0
    for f in sorted(glob.glob('/home/claude/small/u/data/*.tsv')):
        for l in open(f,encoding='utf-8'):
            p=l.rstrip('\n').split('\t')
            if len(p)!=3 or p[0] not in W or p[1] not in L or re.search(r'\{(?!name2?\}|item\}|company\}|village\}|n\}|when\})',p[2]): bad+=1; continue
            o.append(tuple(p))
    return sorted(set(o)),bad
