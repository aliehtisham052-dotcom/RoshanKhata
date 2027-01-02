# Talk lessons built from how real people correct, refuse and cancel (kinds and their shares counted in PRESTO, mine.py), said about the shop's book,
# plus what people really ask a helper that is NOT the shop's business (MASSIVE, PRESTO, Hinglish-TOP).
import json,gzip,re,random,collections as Co
L9='ur-Latn ur hi en sd ar fa bn id'.split(); S_='/home/claude/small/src/'
def T(s): # one line a language, options by |
    return {l:[x.strip() for x in row.split('|')] for l,row in zip(L9,s.strip().split('\n'))}
# correction words; the first of each line are the commonest in the real counts (plain "no" ~55%, "I mean" ~20%, "oh/wait no", "sorry")
NO=T('''nahi|nahi nahi|nahi yaar|are nahi|oh nahi|nahi ruko|nahi mera matlab|nahi bhai|na na|ghalat samjhe|yeh nahi|nahi yeh nahi pucha|sorry|nai
نہیں|نہیں نہیں|ارے نہیں|اوہ نہیں|نہیں رکو|نہیں میرا مطلب|نہ نہ|یہ نہیں|غلط سمجھے|نہیں بھائی|معاف کرنا|نہیں یار
नहीं|नहीं नहीं|अरे नहीं|ओह नहीं|नहीं रुको|नहीं मेरा मतलब|ना ना|ये नहीं|गलत समझे|नहीं भाई|सॉरी|नहीं यार
no|no no|no i mean|no wait|oops i meant|sorry i mean|not that|wait no|actually no|no sorry|nope|wrong
نه|نه نه|اڙي نه|نه بيهو|نه منهنجو مطلب|هي نه|غلط سمجهيو|نه يار|معاف ڪجو
لا|لا لا|لا مو هيك|لا قصدي|لا لا استنى|مش ده|غلط|آسف قصدي|لأ|لا مو هذا
نه|نه نه|نه بابا|نه صبر کن|نه منظورم|این نه|اشتباه فهمیدی|ببخشید منظورم|نه این نبود
না|না না|আরে না|ও না|না দাঁড়ান|না মানে|এটা না|ভুল বুঝছেন|না ভাই|সরি
bukan|bukan bukan|eh bukan|bukan maksudku|tunggu bukan|salah|maaf maksudku|enggak|bukan itu|nggak bang''')
MID=T('''nahi|nahi nahi|matlab|mera matlab|are nahi|oh nahi|sorry|nahi ruko|balke|na na
نہیں|نہیں نہیں|مطلب|میرا مطلب|ارے نہیں|اوہ نہیں|بلکہ|نہیں رکو
नहीं|नहीं नहीं|मतलब|मेरा मतलब|अरे नहीं|ओह नहीं|सॉरी|नहीं रुको|बल्कि
no|i mean|actually|no i mean|oops i meant|no wait|sorry|wait|no actually
نه|نه نه|مطلب|منهنجو مطلب|اڙي نه|بلڪ
لا|لا لا|قصدي|يعني|آسف|لا استنى|بل
نه|نه نه|یعنی|منظورم|ببخشید|نه صبر کن|بلکه
না|না না|মানে|আরে না|সরি|না দাঁড়ান
bukan|eh bukan|maksudku|eh|maaf|tunggu''')
WANT=T('''|mujhe yeh batao|main pooch raha tha|main ne pucha tha|mera matlab tha|yeh batao|main keh raha hoon|
|مجھے یہ بتاؤ|میں پوچھ رہا تھا|میں نے پوچھا تھا|میرا مطلب تھا|یہ بتاؤ|
|मुझे ये बताओ|मैं पूछ रहा था|मैंने पूछा था|मेरा मतलब था|ये बताओ|
|i asked|i was asking|i meant|tell me|what i want is|
|مون کي هي ٻڌايو|مان پڇي رهيو هوس|مون پڇيو هو|منهنجو مطلب هو|
|أنا بسأل|أنا سألت|قصدي كان|قلي|أقصد|
|من پرسیدم|داشتم می‌پرسیدم|منظورم این بود|بگو|
|আমি জিগাইছি|আমি জানতে চাইছি|আমার কথা ছিল|এটা বলেন|
|saya tanya|maksud saya|yang saya tanya|kasih tahu|''')
STOP=T('''rehne do|chhoro rehne do|chalo chhoro|chhoro|jaane do|cancel karo|nahi chahiye|chalo rehne do nahi chahiye|abhi nahi|abhi rehne do|kuch nahi|ab zaroorat nahi|mat dikhao|band karo yeh|cancel kar do|baad mein dekhte hain|theek hai cancel karo|bas chhor do|phir kabhi|irada badal gaya
رہنے دو|چھوڑو رہنے دو|چلو چھوڑو|جانے دو|کینسل کرو|نہیں چاہیے|ابھی نہیں|ابھی رہنے دو|کچھ نہیں|اب ضرورت نہیں|مت دکھاؤ|بعد میں دیکھتے ہیں|بس چھوڑ دو|پھر کبھی|ارادہ بدل گیا
रहने दो|छोड़ो रहने दो|चलो छोड़ो|जाने दो|कैंसिल करो|नहीं चाहिए|अभी नहीं|अभी रहने दो|कुछ नहीं|अब जरूरत नहीं|मत दिखाओ|इसे रद्द करो|बाद में देखते हैं|ओह नहीं रहने दो|ठीक है कैंसिल करो|फिर कभी
never mind|nevermind|forget it|cancel that|cancel|just cancel it|i changed my mind|i don't need it anymore|leave it|no stop|forget about it|don't do anything|nothing|scratch that|actually never mind|drop it|later maybe|not now
رهڻ ڏيو|ڇڏيو|ڇڏ رهڻ ڏي|وڃڻ ڏيو|ڪينسل ڪريو|نه گهرجي|هاڻي نه|ڪجهه نه|هاڻي ضرورت ناهي|پوءِ ڏسنداسين|بس ڇڏي ڏيو|وري ڪڏهن
خلاص|خلاص انسى|سيبك منها|الغي|بلاش|ما عاد أحتاج|مو الحين|اتركها|ولا شي|غيرت رأيي|بعدين|خليها|لا خلاص مو لازم
ولش کن|بی‌خیال|بیخیالش|لغو کن|نمی‌خوام|الان نه|هیچی|دیگه لازم نیست|بعدا|نظرم عوض شد|بذار باشه|نشون نده
থাক|বাদ দেন|আচ্ছা থাক|ছাড়েন|বাতিল করেন|লাগবে না|এখন না|কিছু না|আর দরকার নাই|পরে দেখব|থাক লাগব না|দেখাইয়েন না
nggak usah|sudah lupakan|batal|batalkan|nggak jadi|tidak perlu|nanti saja|gak usah deh|biarkan saja|tidak ada|berubah pikiran|udah gak butuh''')
NOT=T('''nahi|ji nahi|nahi yeh nahi|yeh nahi|ghalat|yeh ghalat hai|na|bilkul nahi|nahi yaar yeh nahi|yeh to main ne pucha hi nahi|ghalat jawab hai|nai bhai
نہیں|جی نہیں|یہ نہیں|نہیں یہ نہیں|غلط|یہ غلط ہے|نہ|بالکل نہیں|یہ تو میں نے پوچھا ہی نہیں|غلط جواب ہے
नहीं|जी नहीं|ये नहीं|नहीं ये नहीं|गलत|ये गलत है|ना|बिलकुल नहीं|ये तो मैंने पूछा ही नहीं|गलत जवाब है
no|nope|not that|no that's wrong|wrong|that's not it|not what i asked|no that is not what i meant|nah|incorrect
نه|جي نه|هي نه|نه هي نه|غلط|هي غلط آهي|بلڪل نه|اهو ته مون پڇيو ئي نه|غلط جواب
لا|لا مو هذا|مش ده|غلط|هذا غلط|لأ|مو هيك|ما سألت عن هذا|أبدا لا|جواب غلط
نه|نه این نه|این نیست|غلطه|اشتباهه|نخیر|اصلا اینو نپرسیدم|نه بابا این نه
না|জি না|এটা না|না এটা না|ভুল|এটা ভুল|একদম না|এইটা তো জিগাই নাই|ভুল উত্তর
bukan|tidak|bukan itu|salah|itu salah|nggak|bukan itu yang saya tanya|enggak bukan|jawabannya salah''')
YES=T('''haan|ji haan|ji|haan yehi|ji yehi|bilkul|haan bhai|theek samjhe|han wohi|haan batao|sahi|hmm haan|ji bilkul yehi|ok haan|haan dikhao|jee
ہاں|جی ہاں|جی|ہاں یہی|بالکل|ٹھیک سمجھے|ہاں وہی|ہاں بتاؤ|صحیح|جی بالکل|ہاں دکھاؤ
हाँ|जी हाँ|जी|हाँ यही|बिलकुल|सही समझे|हाँ वही|हाँ बताओ|सही|जी बिलकुल|हाँ दिखाओ
yes|yeah|yep|yes that one|exactly|right|that's it|yes please|correct|sure|ok yes|yes show me
ها|جي ها|جي|ها اهو ئي|بلڪل|صحيح سمجهيو|ها ٻڌايو|صحيح|ها ڏيکاريو
ايوه|نعم|أيوا هذا|بالضبط|صح|إي|تمام هذا هو|اه هو ده|نعم وريني
آره|بله|آره همین|دقیقا|درسته|همینه|آره بگو|بله لطفا|آره نشون بده
হ্যাঁ|জি|হ্যাঁ এইটাই|ঠিক|একদম|হ এইটা|ঠিক বুঝছেন|হ্যাঁ বলেন|জি দেখান
ya|iya|betul|iya itu|benar|tepat|ya tolong|iya yang itu|iya tampilkan''')
AGAIN=T('''phir se batao|dobara batao|kya kaha|suna nahi|ek dafa phir|dobara bolo|samajh nahi aayi phir se bolo|phir se
پھر سے بتاؤ|دوبارہ بتاؤ|کیا کہا|سنا نہیں|ایک دفعہ پھر|دوبارہ بولو
फिर से बताओ|दोबारा बताओ|क्या कहा|सुना नहीं|एक बार फिर|दोबारा बोलो
say that again|repeat please|what did you say|i didn't hear|once more|come again|pardon
وري ٻڌايو|ٻيهر ٻڌايو|ڇا چيو|ٻڌو نه|هڪ ڀيرو وري|ٻيهر چئو
عيد|قول تاني|شو قلت|ما سمعت|مرة ثانية|إيش قلت|كررها
دوباره بگو|چی گفتی|نشنیدم|یه بار دیگه|تکرار کن
আবার বলেন|কী বললেন|শুনি নাই|আরেকবার|আরেকবার বলেন
ulangi|apa tadi|nggak dengar|sekali lagi|coba ulang|tadi bilang apa''')
MORE=T('''kaise|kyun|tafseel batao|tafseel se|poori tafseel dikhao|is mein kya kya hai|yeh kaise bana|hisaab kholo is ka|kahan se aaya yeh|zara khol kar batao|misaal do|aur batao is ka
کیسے|کیوں|تفصیل بتاؤ|پوری تفصیل دکھاؤ|اس میں کیا کیا ہے|یہ کیسے بنا|کہاں سے آیا یہ|ذرا کھول کر بتاؤ
कैसे|क्यों|पूरी जानकारी दो|इसमें क्या क्या है|ये कैसे बना|कहाँ से आया ये|ज़रा खोल कर बताओ|और बताओ इसका
how|why|give me the details|break it down|how did you get that|what is in it|explain that|where does that come from|tell me more about that
ڪيئن|ڇو|تفصيل ٻڌايو|هن ۾ ڇا ڇا آهي|هي ڪيئن ٺهيو|ڪٿان آيو هي|کولي ٻڌايو
كيف|ليش|ليه|التفاصيل|وضح أكثر|من وين طلع هالرقم|إيش فيه بالضبط|اشرح
چطور|چرا|جزئیات بگو|بیشتر توضیح بده|از کجا اومد|توش چیه|بازش کن
কীভাবে|কেন|বিস্তারিত বলেন|এর মধ্যে কী কী আছে|এইটা কেমনে হইল|খুলে বলেন|আরও বলেন
kok bisa|kenapa|rinciannya|jelaskan|dari mana angkanya|isinya apa saja|lebih detail dong''')
FIRST=T('''pehla|pehla wala|pehli|number ek|pehle wala dikhao|1|upar wala
پہلا|پہلا والا|پہلی|نمبر ایک|اوپر والا
पहला|पहला वाला|पहली|नंबर एक|ऊपर वाला
first|the first one|number one|first one please|1
پهريون|پهريون وارو|نمبر هڪ|مٿيون
الأول|الأولى|رقم واحد|أول واحد
اولی|اول|شماره یک|همون اولی
প্রথমটা|এক নম্বর|প্রথম|উপরেরটা
yang pertama|pertama|nomor satu|yang atas''')
SECOND=T('''doosra|doosra wala|doosri|number do|doosre wala dikhao|2|neeche wala|aakhri wala
دوسرا|دوسرا والا|دوسری|نمبر دو|نیچے والا
दूसरा|दूसरा वाला|दूसरी|नंबर दो|नीचे वाला
second|the second one|number two|the other one|2|the last one
ٻيو|ٻيو وارو|نمبر ٻه|هيٺيون
الثاني|الثانية|رقم اثنين|التاني
دومی|دوم|شماره دو|همون دومی
দ্বিতীয়টা|দুই নম্বর|পরেরটা|নিচেরটা
yang kedua|kedua|nomor dua|yang bawah''')
ASK=T('''Kya aap yeh pooch rahe hain: {x}|Aap ka matlab: {x}?|Shayad aap yeh pooch rahe hain: {x}
کیا آپ یہ پوچھ رہے ہیں: {x}|آپ کا مطلب: {x}؟
क्या आप ये पूछ रहे हैं: {x}|आपका मतलब: {x}?
Are you asking: {x}|Did you mean: {x}?|Maybe you mean: {x}
ڇا توهان هي پڇي رهيا آهيو: {x}|توهان جو مطلب: {x}؟
هل تقصد: {x}|قصدك: {x}؟
منظورت اینه: {x}|آیا می‌پرسید: {x}
আপনি কি জানতে চান: {x}|আপনি কি এটা বলছেন: {x}
Maksudnya: {x}|Apakah Anda bertanya: {x}''')
OR=T('''{x}, ya {y}?|1) {x} 2) {y}
{x}، یا {y}؟|1) {x} 2) {y}
{x}, या {y}?|1) {x} 2) {y}
{x}, or {y}?|1) {x} 2) {y}
{x}، يا {y}؟|1) {x} 2) {y}
{x}، أو {y}؟|1) {x} 2) {y}
{x}، یا {y}؟|1) {x} 2) {y}
{x}, নাকি {y}?|1) {x} 2) {y}
{x}, atau {y}?|1) {x} 2) {y}''')
AND=T('''aur|acha aur|aur haan||to phir
اور|اچھا اور||تو پھر
और|अच्छा और||तो फिर
and|what about|and what about|how about|
۽|چڱو ۽|
و|طيب و|وشو عن|
و|خب|پس|
আর|আচ্ছা আর|তাহলে|
kalau|terus|lalu|kalau yang''')
# a bare subject word: everything else of the earlier question stays or takes that subject's plain form
SUB=dict(sale=T('bikri|sale|farokht\nبکری|فروخت|سیل\nबिक्री|सेल\nsales|the sales\nوڪرو|سيل\nالمبيعات|البيع\nفروش\nবিক্রি|বেচা\npenjualan|jualan'),expense=T('kharcha|kharche|dukan ka kharcha\nخرچہ|خرچے\nखर्चा|खर्च\nexpenses|the spending\nخرچ|خرچو\nالمصاريف|المصروف\nخرج|هزینه\nখরচ|খরচা\npengeluaran|biaya'),
 payment=T('wasooli|paise kitne aaye|recovery\nوصولی|پیسے کتنے آئے\nवसूली|पैसे कितने आए\ncollections|money received\nوصولي|پئسا ڪيترا آيا\nالتحصيل|كم دفعوا لي\nوصولی|چقدر پول گرفتم\nআদায়|কত টাকা আদায় হলো\nuang masuk|pelunasan'),purchase=T('khareedari|maal kitne ka aaya\nخریداری|مال کتنے کا آیا\nखरीदारी|माल कितने का आया\npurchases|what i bought\nخريداري|مال ڪيتري جو آيو\nالمشتريات|كم اشتريت\nخرید|چقدر خریدم\nকেনা|কত টাকার মাল কিনছি\npembelian|belanja barang'),
 profit=T('munafa|nafa|bachat\nمنافع|نفع\nमुनाफा|नफा\nprofit|the profit\nمنافعو|نفعو\nالربح|المكسب\nسود\nলাভ|মুনাফা\nuntung|laba'),stock=T('stock|maal kitna para hai\nسٹاک|مال کتنا پڑا ہے\nस्टॉक|माल कितना पड़ा है\nstock|what is in stock\nاسٽاڪ|مال ڪيترو پيو آهي\nالمخزون|البضاعة الموجودة\nموجودی|چقدر جنس دارم\nস্টক|মাল কত আছে\nstok|sisa barang'),
 balance=T('udhaar|baqaya|lena kitna hai\nادھار|بقایا|لینا کتنا ہے\nउधार|बकाया|लेना कितना है\nwhat they owe me|the dues\nاوڌر|باقي|وٺڻو ڪيترو آهي\nالديون اللي لي|الباقي على الناس\nطلب من|بدهی مشتری‌ها\nবাকি|পাওনা\npiutang|utang pelanggan'),cheque=T('cheque|cheque wale\nچیک\nचेक\ncheques\nچيڪ\nالشيكات\nچک‌ها\nচেক\ncek|giro'))
OUT=T('''jo mujhe dene hain|aur jo main ne dena hai|mere zimme kitna hai|company ko kitna dena hai
جو مجھے دینے ہیں|میرے ذمے کتنا ہے|کمپنی کو کتنا دینا ہے
जो मुझे देने हैं|मेरे ऊपर कितना है|कंपनी को कितना देना है
what i owe|the ones i have to pay|how much do i owe suppliers
جيڪي مون کي ڏيڻا آهن|منهنجي ذمي ڪيترو آهي
اللي علي أنا|كم علي للشركات|اللي لازم أدفعه
اونایی که من باید بدم|من چقدر بدهکارم
আমার যা দিতে হবে|আমি কত দেনা|কোম্পানি কত পাবে
yang harus saya bayar|utang saya berapa|utang ke pemasok''')
TOPW=dict(most=T('''sab se zyada kis ka|sab se zyada kis ne|sab se bara
سب سے زیادہ کس کا|سب سے زیادہ کس نے
सबसे ज्यादा किसका|सबसे ज्यादा किसने
who has the most|the highest one|who is top
سڀ کان وڌيڪ ڪنهن جو|سڀ کان وڌيڪ ڪنهن
مين أكثر واحد|أعلى واحد
بیشترین مال کیه|از همه بیشتر کی
সবচেয়ে বেশি কার|সবচেয়ে বেশি কে
siapa yang paling banyak|yang terbesar'''),least=T('''sab se kam kis ka|sab se kam kis ne
سب سے کم کس کا|سب سے کم کس نے
सबसे कम किसका|सबसे कम किसने
who has the least|the lowest one
سڀ کان گهٽ ڪنهن جو
مين أقل واحد|أقل واحد
کمترین مال کیه|از همه کمتر کی
সবচেয়ে কম কার|সবচেয়ে কম কে
siapa yang paling sedikit|yang terkecil'''))
for n,t in list(globals().items()):
    if isinstance(t,dict) and n.isupper() and n not in('SUB','TOPW'): assert set(t)==set(L9),(n,len(t))
for g in(SUB,TOPW):
    for k,t in g.items(): assert set(t)==set(L9),(k,len(t))
def outside(near):
    O=Co.defaultdict(list); M={'ur':'ur','hi':'hi','ar':'ar','fa':'fa','bn':'bn','id':'id','en':'en'}
    ok=re.compile(r'^(play_|iot_|weather_|transport_|cooking_|news_|recommendation_|takeaway_|music_query|music_settings|qa_factoid|qa_stock|qa_currency)')
    for l in M:
        for x in gzip.open(S_+f'massive/{l}.json.gz','rt'):
            j=json.loads(x); it=j['label']
            if ok.match(it): O[l].append(j['text'])
    import pyarrow.parquet as q
    for x in q.read_table(S_+'ht.parquet').to_pylist():
        if x['domain'] in('music','weather','navigation','event'): O['ur-Latn'].append(x['cs_query'])
    KEEP={'Find_parking','Order_ride','Cancel_ride','BuyEventTickets','Play_game','Take_photo','Record_video','Start_exercise','Stop_exercise','Log_nutrition','Get_health_stats','Get_security_price','Pause_exercise','Resume_exercise','Log_exercise'}
    for x in open(S_+'presto_train.jsonl'):
        if '"hi-IN"' in x or '"en-US"' in x:
            j=json.loads(x)
            if j['targets'].split(' (')[0].strip() in KEEP and not j['metadata']['previous_turns']: O['hi' if '"hi-IN"' in x else 'en'].append(j['inputs'])
    r=random.Random(1)
    for l in O: O[l]=sorted({t for t in O[l] if 8<len(t)<110}); r.shuffle(O[l]); O[l]=[t for t in O[l][:1500] if not near(t)]
    return dict(O)
def maker(P,fill,V,ACT,W,near):
    O=outside(near); print('outside sentences',{k:len(v) for k,v in O.items()},flush=True)
    wi=lambda w:V['when'].index(w); ab=lambda l:V['about'][l[1]]; none=lambda d:[V['door'].index(d)]+[0]*6
    common=Co.defaultdict(Co.Counter)
    for k in('new',):
        for lg in P[k]:
            for t,l in P[k][lg]:
                if l[0]==0 and l[3]==0 and l[5]==0: common[ab(l)][tuple(l[:6])]+=1
    WA=V['want'].index('amount')
    base={k:list(c.most_common(1)[0][0])+[0] for k,c in common.items()}
    for k in('sale','expense','payment','purchase','profit','balance'): base[k][2]=WA
    low=lambda t,r:t.rstrip('?؟।. ') if r.random()<.5 else t
    def make(lg,r):
        "-> now, prev, bot, role, label, act"
        def q(book=True):
            for _ in range(40):
                t,l,ro=fill(lg,r.choice(P[r.choices(['new','old','tmp'],[.6,.3,.1])[0]][lg]),r)
                if not book or l[0]==0: return t,l,ro
            return t,l,ro
        A=lambda w:ACT.index(w); c=lambda t:r.choices(t[lg],[3]+[1]*(len(t[lg])-1))[0]
        k=r.choices(['no_but','nb_when','within','within_when','change_sub','change_out','change_top','pick','pick_say','yes','no','stop','again','more','outside','new'],[16,6,8,5,10,4,5,9,4,7,5,6,4,8,9,6])[0]
        t,l,ro=q(); guess=c(ASK).format(x=t); lines=P['dia'][lg]; bot=r.choice([guess,guess,r.choice(lines)[2]])
        if k=='no_but' and r.random()<.2: z=r.choice(P['card'][lg]); x=' '.join(y for y in(c(NO),r.choice(WANT[lg])) if y); return f'{x} {low(z[0],r)}',t,bot,'',('card',z[1]),A('no_but')
        if k=='no_but':
            t2,l2,_=q(); x=' '.join(z for z in(c(NO),r.choice(WANT[lg])) if z); return f'{x}{r.choice([" ",", "])}{low(t2,r)}',t,bot,'',l2,A('no_but')
        if k=='within': t2,l2,_=q(); return f'{low(t,r)} {c(MID)} {t2}','','','',l2,-100
        if k in('nb_when','within_when','change_top','change_out','change_sub') :
            for _ in range(30):
                if l[6]==0 and l[3]==0: break
                t,l,ro=q()
            guess=c(ASK).format(x=t)
        if k=='nb_when': w=r.choice(V['when'][1:]); m=list(l); m[6]=wi(w); return f'{c(NO)} {r.choice(W[lg][w].split("|"))}',t,guess,ro,m,A('no_but')
        if k=='within_when': w,w1=r.sample(V['when'][1:],2); m=list(l); m[6]=wi(w); return f'{r.choice(W[lg][w1].split("|"))} {c(MID)} {r.choice(W[lg][w].split("|"))} {t}','','',ro,m,-100
        if k=='change_sub':
            s=r.choice([x for x in SUB if x!=ab(l) and x in base]); m=list(base[s]); w=0
            if r.random()<.5: n=r.choice(V['when'][1:]); w=wi(n); t=r.choice(W[lg][n].split('|'))+' '+t
            m[6]=w if s not in('stock',) else 0; rej=r.random()<.3; return f'{c(NO) if rej else r.choice(AND[lg])} {c(SUB[s])}'.strip()+r.choice(['?','']),t,guess if rej else bot,'',m,A('no_but' if rej else 'change')
        if k=='change_out': m=list(base['balance']); m[4]=V['side'].index('out'); return f'{r.choice(AND[lg])} {c(OUT)}'.strip(),r.choice([t]),bot,'',m,A('change')
        if k=='change_top':
            d=r.choice(['most','most','least']); m=list(l)
            if V['about'][m[1]] not in('balance','sale','payment','profit'): m=list(base['balance'])
            m[2]=V['want'].index('who'); m[3]=V['pick'].index(d)
            if m[1]!=l[1]: t=[x for x in P['new'][lg] if x[1][:6]==m[:2]+[base['balance'][2]]+[0]+m[4:6]]; t=fill(lg,r.choice(t),r)[0] if t else None
            if t: return f'{r.choice(AND[lg])} {c(TOPW[d])}'.strip(),t,bot,'',m,A('change')
            t,l,ro=q(); k='more'
        if k in('pick','pick_say'):
            t2,l2,_=q(); one=r.random()<.5; b=r.choice(OR[lg]).format(x=low(t,r),y=low(t2,r)); m=l if one else l2
            if k=='pick': return c(FIRST if one else SECOND),'',b,'',m,A('pick')
            return low(t if one else t2,r),'',b,'',m,A('pick')
        if k=='yes': return c(YES),r.choice(['',q()[0]]),guess,'',l,A('yes')
        if k=='no': return c(NOT),t,guess,'',none('talk'),A('no')
        if k=='stop': return ' '.join(z for z in(r.choice(['','',c(NO)]) if r.random()<.3 else '',c(STOP)) if z),t,bot,'',none('talk'),A('stop')
        if k=='again': return c(AGAIN),t,bot,'',l,A('again')
        if k=='more': return c(MORE),t,bot,'',l,A('more')
        if k=='outside' and O.get(lg): return r.choice(O[lg]),*((t,bot) if r.random()<.5 else ('','')),'',none('outside'),A('new')
        t2,l2,_=q(False); return t2,t,bot,'',l2,A('new')
    return make
