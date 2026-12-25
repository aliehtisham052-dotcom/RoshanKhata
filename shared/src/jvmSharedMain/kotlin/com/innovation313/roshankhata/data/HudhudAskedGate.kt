package com.innovation313.roshankhata.data

/**
 * Is a figure of the shop ASKED at all (23 Dec 2026, BC-2975)? One money word was enough to open that figure: "munafa aur bikri mein kya farq
 * hai" gave this month's profit, "riayat deni chahiye ya nahi" today's discounts. This gate stands after every reader: a reading that shows the
 * shop's own figures is kept only when the sentence can be asking for one. It is closed by a question of meaning or difference, of how a thing is
 * worked out or where it is done, of advice ("should I", "karun?"), of leave or ability ("can my staff see"), of another man's shop, and by talk of
 * the day that asks nothing. Pure rules over the words, in Roman Urdu, Urdu, Hindi and English, with the plain words of the other languages. It
 * never opens anything: it returns what the sentence is instead (what he can do, or not understood), or null when the reading stands.
 */
internal object HudhudAskedGate {

    private fun set(s: String): Set<String> = s.split(' ', '\n').filter { it.isNotBlank() }.map { VoiceQuestion.normalise(it) }.toSet()
    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }
    private fun unwrap(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> unwrap(a.ask); is Hudhud.Ask.Now -> unwrap(a.ask); else -> a }

    /** The readings that show the shop's own figures, whoever is asked about nobody by name. */
    private fun shopFigure(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Figure, is Hudhud.Ask.Period, is Hudhud.Ask.Counter, is Hudhud.Ask.Today, is Hudhud.Ask.Activity, is Hudhud.Ask.Cashbook, is Hudhud.Ask.Collected,
        is Hudhud.Ask.Drawer, is Hudhud.Ask.Returns, is Hudhud.Ask.Deliveries, is Hudhud.Ask.Status -> true
        is Hudhud.Ask.Both -> shopFigure(unwrap(a.first)) && shopFigure(unwrap(a.second))
        else -> false
    }

    fun of(said: String, read: Hudhud.Ask, before: Hudhud.Ask? = null): Hudhud.Ask? {
        val a = unwrap(read)
        // "Aaj koi nahi aaya", "aaj gaari nahi aayi" (R8d-17): the day complained of, or a thing that did not come; no worker's absence.
        if (a is Hudhud.Ask.Record && a.facet == Hudhud.RecordFacet.ATTENDANCE && a.ids.isEmpty() && words(said).let { w -> NotWords.verbDenied(w) && w.none { it in WORKER } })
            // "Kis ka cheque nahi aaya": the cheques, never who of the staff is away.
            return if (words(said).any { HudhudMind.meaningOf(it).contains(HudhudMind.C.CHEQUE) }) Hudhud.Ask.Record(Hudhud.RecordFacet.CHEQUE, emptyList()) else if (words(said).any { it in NOBODY }) Hudhud.Ask.Chat(Hudhud.Talk.LOW) else Hudhud.Ask.Unknown
        val w = words(said)
        // "Urea kis ne nahi li", "kis supplier se maal nahi aaya", "kya nahi bika" (R8e-03): the list of those that did is the opposite of what is asked.
        if (NotWords.verbDenied(w) && listOfDone(a, w)) return Hudhud.Ask.Unknown
        // "Aaj kitne customers aaye", "kitne naye customers bane" (R8d-04, R8e-06): the book does not count them; all he has is told as all he has.
        if (a is Hudhud.Ask.Count && (a.thing == Hudhud.Thing.CUSTOMERS || a.thing == Hudhud.Thing.SUPPLIERS) && read !is Hudhud.Ask.Now && (w.any { it in NEW_OR_CAME } || NotWords.verbDenied(w)))
            return Hudhud.Ask.Now(Hudhud.Ask.Count(a.thing, null))
        if (a is Hudhud.Ask.WhenPays && a.ids.isNotEmpty() && w.none { it in WHEN_SAID } && w.indices.any { it > 0 && NotWords.at(w, it) }) return Hudhud.Ask.Parties(a.ids)
        if (!shopFigure(a)) return null
        if (w.any { x -> x.any { it.isDigit() } } && a !is Hudhud.Ask.Today) return null
        return when {
            // The drawer's own difference (counted against the books) is a figure he has.
            w.indices.any { w[it] in DIFFERENCE && w.getOrNull(it - 1) !in OF } && a !is Hudhud.Ask.Counter && a !is Hudhud.Ask.Drawer -> Hudhud.Ask.Unknown
            workedOut(w) || where(w) -> Hudhud.Ask.Unknown
            advice(w) && !(todo(w) && (page(a) || a is Hudhud.Ask.Today && w.any { it in LOOK })) -> Hudhud.Ask.Unknown
            // The day complained of ("aaj koi nahi aaya", "aaj dil nahi lag raha"): heard, never counted.
            (a is Hudhud.Ask.Today && w.size > 1 && w.none { it in DAY_ASKED || VoiceQuestion.keywordsIn(it).isNotEmpty() && VoiceQuestion.windowOf(it) == null } ||
                (a is Hudhud.Ask.Deliveries || a is Hudhud.Ask.Activity) && w.any { it in NOBODY }) && w.any { it in LOW_DAY } -> Hudhud.Ask.Chat(Hudhud.Talk.LOW)
            ability(w) -> Hudhud.Ask.Abilities
            othersShop(w) -> Hudhud.Ask.Unknown
            // "Kal kitni sale hogi": tomorrow's sale is in no book; this month's was told for it.
            measureOf(a) == Of.SALES && w.any { it in KAL } && w.any { it in WILL } && w.none { it in WAS } -> Hudhud.Ask.Unknown
            // Whether goods will be taken back or come one day is no list of what was.
            (a is Hudhud.Ask.Returns || a is Hudhud.Ask.Deliveries || a is Hudhud.Ask.Counter) && w.any { it in WILL } -> Hudhud.Ask.Unknown
            // The day's account is only for a sentence that asks for it: "aaj dil nahi lag raha" says the day and asks nothing.
            a is Hudhud.Ask.Today && w.size > 1 && w.none { it in DAY_ASKED || VoiceQuestion.keywordsIn(it).isNotEmpty() && VoiceQuestion.windowOf(it) == null } -> Hudhud.Ask.Unknown
            (a is Hudhud.Ask.Deliveries || a is Hudhud.Ask.Activity) && w.any { it in NOBODY } -> Hudhud.Ask.Unknown
            // A guess of the learnt sense with no word of the shop's figures in the sentence.
            // Not for one word alone ("collections", "kas") nor in a talk ("nahi, cash"): there the word is the whole question.
            read is Hudhud.Ask.Guessed && a !is Hudhud.Ask.Today && w.size > (if (before == null) 1 else 2) && w.none { it in SHOP_SAID || VoiceQuestion.keywordsIn(it).isNotEmpty() || HudhudMind.meaningOf(it).isNotEmpty() && VoiceQuestion.windowOf(it) == null } -> Hudhud.Ask.Unknown
            else -> null
        }
    }

    /** What was taken, sold, bought, came or came back: figures of a thing done, with nothing in them of what was not. */
    private fun listOfDone(a: Hudhud.Ask, w: List<String>): Boolean = when (a) {
        is Hudhud.Ask.Rank, is Hudhud.Ask.Returns, is Hudhud.Ask.Deliveries, is Hudhud.Ask.Took, is Hudhud.Ask.TopGoods -> true
        is Hudhud.Ask.Period, is Hudhud.Ask.Figure -> measureOf(a) == Of.SALES && w.any { it in WHAT } && w.none { it in MANY }
        is Hudhud.Ask.Goods -> a.facet == Hudhud.GoodsFacet.BUYERS || a.facet == Hudhud.GoodsFacet.SUPPLIERS || a.facet == Hudhud.GoodsFacet.LAST_IN || a.facet == Hudhud.GoodsFacet.SOLD
        is Hudhud.Ask.Activity, is Hudhud.Ask.OnDays -> w.any { it in WHOM_ALL } || w.any { it in WHAT }
        else -> false
    }
    private val NEW_OR_CAME by lazy { set("naye naya nayay new aaye aaya came bane bana added joined نئے نیا آئے بنے नए नया आए बने baru datang নতুন جدد جديد جدید") }
    private val WHEN_SAID by lazy { set("kab when کب कब متى") }

    /** "Aaj kya dekhna chahiye", "expire hone se pehle kya bechun": what is there to do, which a list of the shop answers; no advice on a sum. */
    private fun todo(w: List<String>): Boolean = w.indices.any { i -> (w[i] in WHAT || w[i] in HOW) && i + 1 < w.size }
    private fun page(a: Hudhud.Ask): Boolean = a is Hudhud.Ask.Status || a is Hudhud.Ask.Drawer || a is Hudhud.Ask.Cashbook || a is Hudhud.Ask.Counter ||
        a == Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING)
    private val WORKER by lazy { set("staff worker workers mulazim mulazmeen mazdoor attendance hazri hazir haazir haazri haziri chhutti chhuttiyan leave log logon ghair ghairhazir chutti absent present kaun kon who employee employees karigar larka larke munshi " +
        "عملہ ملازم ملازمین مزدور حاضری حاضر غیر غیرحاضر چھٹی کون اسٹاف سٹاف کاریگر لڑکا منشی स्टाफ कर्मचारी मज़दूर मजदूर हाज़िरी हाजिरी हाज़िर हाजिर छुट्टी कौन ग़ैरहाज़िर الموظف الموظفين حضور غياب غائب من کارمند کارمندان حاضر غایب عملو ملازم حاضري ڪير গরহাজির হাজিরা কর্মচারী কে অনুপস্থিত উপস্থিত karyawan absen hadir siapa pegawai") }
    private val LOOK by lazy { set("dekhna dekhun dekhoon دیکھنا دیکھوں देखना देखूं देखूँ") }
    private val WHAT by lazy { set("kya what کیا क्या") }
    private val OF by lazy { set("ka ki of کا کی का की") }
    /** Words of the shop's figures the keyword lists hold in one form only. */
    private val SHOP_SAID by lazy { set("cash nakad naqad galla gallay baqaye baqayay kami کیش نقد گلہ بقائے کمی कैश नकद गल्ला बकाये कमी") }

    /**
     * The term whose meaning is asked ("munafa aur bikri mein kya farq hai", "profit kaise nikalta hai"), as the knowledge cards are asked for it,
     * or null: the card explains, where the figure said nothing of it.
     */
    fun term(said: String): String? {
        val w = words(said)
        if (w.none { it in DIFFERENCE } && !workedOut(w)) return null
        return TERMS.firstOrNull { (_, l) -> w.any { it in l } }?.first
    }
    private val TERMS by lazy { listOf(
        "margin" to set("margin مارجن मार्जिन"), "munafa" to set("munafa profit faida laba untung منافع فائدہ الربح ربح سود मुनाफा लाभ फायदा লাভ মুনাফা"),
        "udhaar" to set("udhaar udhar credit ادھار उधार"), "stock" to set("stock اسٹاک स्टॉक")) }

    /** The page where a thing is done ("discount kahan dete hain", "batch number kahan likhte hain"), or null. */
    fun page(said: String): String? {
        val w = words(said)
        return if (!where(w)) null else PLACES.firstOrNull { (_, l) -> w.any { it in l } }?.first
    }
    private val PLACES by lazy { listOf(
        "intro_counter" to set("discount riayat riyayat رعایت ڈسکاؤنٹ छूट रियायत डिस्काउंट"), "intro_cashbook" to set("kharcha kharch expense خرچہ خرچ खर्चा खर्च"),
        "screen_products" to set("batch expiry stock price rate qeemat بیچ ایکسپائری اسٹاک ریٹ قیمت बैच एक्सपायरी स्टॉक रेट कीमत"), "intro_staff" to set("tankhwah salary تنخواہ तनख्वाह"),
        "screen_khata" to set("udhaar udhar entry ادھار انٹری उधार एंट्री")) }

    private val DIFFERENCE by lazy { set("farq faraq difference فرق फर्क फ़र्क الفرق beda bedanya perbedaan পার্থক্য تفاوت") }

    /** "Kaise nikalta hai", "kese banta hai", "how is it worked out". */
    private fun workedOut(w: List<String>): Boolean = w.any { it in HOW } && w.any { it in WORKED }
    private val HOW by lazy { set("kaise kese kesay kaisay how کیسے कैसे كيف چطور bagaimana gimana কিভাবে কীভাবে ڪيئن") }
    private val WORKED by lazy { set("nikalta nikalte nikalti nikalna nikalen nikaltay banta banti bante lagate lagta calculate calculated worked نکلتا نکالتے نکلتی نکالنا بنتا بنتی لگاتے निकलता निकालते निकालना बनता लगाते dihitung menghitung") }

    /** "Kahan se dete hain", "kahan daalte hain": where in the app a thing is done; "paise kahan gaye" asks where the money went. */
    private fun where(w: List<String>): Boolean = w.indices.any { i -> w[i] in WHERE && (i + 1 until w.size).any { w[it] in DONE_THERE } }
    private val WHERE by lazy { set("kahan kahaan kidhar where کہاں کدھر कहाँ कहां किधर أين کجا") }
    private val DONE_THERE by lazy { set("dete deta dalte daalte dalta daalta likhte likhta lagate lagta lagana dalna daalna dena likhna set enter put دیتے ڈالتے ڈالنا لکھتے لکھنا لگاتے لگانا دینا देते डालते डालना लिखते लिखना लगाते लगाना देना") }

    /**
     * Advice asked: "deni chahiye", "karna chahiye ya nahi", "shuru karun?", "should I". "Chahiye" after a thing ("aaj ki sale chahiye") wants the
     * thing, and "kitne lene chahiye" asks the sum.
     */
    private fun advice(w: List<String>): Boolean {
        if (w.zipWithNext().any { (a, b) -> a == "should" && (b == "i" || b == "we") || (a == "shall" && b == "i") }) return true
        // "Kis ko phone karna chahiye" asks who, and the list answers it; "udhaar kis ko dena chahiye" asks for advice, and no list does.
        if (w.any { it in WHO }) return w.any { it in CHAHIYE } && w.any { it in FAVOUR } && w.none { it in TAKING }
        for (i in w.indices) {
            if (w[i] in CHAHIYE && i > 0 && w[i - 1].let { p -> INFINITIVE.any { p.endsWith(it) } && p.length > 3 } && !(w[i - 1] in LENA_DENA && w.none { it in FAVOUR })) return true
            if (w[i] in SHALL_I || (w[i].length > 4 && (w[i].endsWith("aun") || w[i].endsWith("aoon") || ASKING_ENDS.any { e -> w[i].endsWith(e) }))) return true
        }
        return false
    }
    private val WHO by lazy { set("kis kin jis jin kaun kon who whom کس کن جس جن کون किस किन जिस जिन कौन") }
    /** "پکاؤں", "बढ़ाऊँ": what shall I do (as the normaliser writes them). */
    private val ASKING_ENDS by lazy { listOf("پکاؤں", "ائوں", "जाऊँ", "जाऊं").map { VoiceQuestion.normalise(it).takeLast(3) }.toSet() }
    private val CHAHIYE by lazy { set("chahiye chahye chaiye chahiay چاہیے چاہئے चाहिए चाहिये") }
    private val INFINITIVE by lazy { listOf("na", "ni", "ne", "نا", "نی", "نے", "ना", "नी", "ने") }
    private val LENA_DENA by lazy { set("lena lene leni dena dene deni aana aane milna milne milni hona hone honi aani لینا لینے لینی دینا دینے دینی آنا آنے ملنا ملنے ملنی ہونا ہونے ہونی آنی लेना लेने लेनी देना देने देनी आना आने मिलना मिलनी होना होने होनी आनी") }
    private val TAKING by lazy { set("lena lene leni wasool wasooli yaad لینا لینے وصول یاد लेना लेने वसूल याद") }
    private val LOW_DAY by lazy { set("nahi nahin na mushkil thak thaka udas pareshan bore manda sust nobody slow tired boring sad نہیں تھک اداس پریشان مندا سست नहीं थक उदास परेशान मंदा सुस्त capek sepi lelah bosan sedih تعبت ملل خسته") }
    private val FAVOUR by lazy { set("discount riayat riyayat udhaar udhar credit qarz rayat رعایت ڈسکاؤنٹ ادھار قرض छूट रियायत डिस्काउंट उधार") }
    private val SHALL_I by lazy { set("karun karoon karu karoo doon dun loon lun rakhun rakhoon becun bechun bechoon kharidun کروں دوں لوں رکھوں بیچوں خریدوں करूं करूँ दूं दूँ लूं लूँ रखूं रखूँ बेचूं बेचूँ") }

    /**
     * Leave or ability: "can my staff see", "dekh sakte ho", "sab hota hai kya". Asked to tell or show ("can you tell me today's sale", "bata sakte
     * ho"), or to be shown ("can I see my profit"), it is the figure that is wanted.
     */
    private fun ability(w: List<String>): Boolean {
        val can = w.indices.firstOrNull { w[it] in CAN && (w[it] != "may" || w.getOrNull(it + 1).let { x -> x in OTHERS || x == "i" || x == "we" }) } ?: -1
        if (can >= 0 && (w.none { it in TELLS } || w.getOrNull(can + 1) in OTHERS)) return true
        return w.any { it in THIS_APP } && w.zipWithNext().any { (a, b) -> a in HAPPENS && b in IS }
    }
    private val CAN by lazy { set("can may sakta sakte sakti saktay سکتا سکتے سکتی सकता सकते सकती bisa bisakah") }
    private val OTHERS by lazy { set("my anyone anybody someone staff customer customers") }
    private val TELLS by lazy { set("tell show give see get know have check calculate find bata batao bataen dikha dikhao suna nikal de mil بتا دکھا سنا نکال دے مل बता दिखा सुना निकाल दे मिल kasih lihat tunjukkan") - set("") }
    private val THIS_APP by lazy { set("is app ismein isme software system اس ایپ इस ऐप") }
    private val HAPPENS by lazy { set("hota hoti hote ہوتا ہوتی ہوتے होता होती होते") }
    private val IS by lazy { set("hai hain ہے ہیں है हैं") }

    /** Another man's shop or pay: the book holds none of it. */
    private fun othersShop(w: List<String>): Boolean = w.any { it in NEIGHBOUR }
    private val NEIGHBOUR by lazy { set("padosi parosi padosan parosan padosiyon parosiyon neighbour neighbor neighbours neighbors neighbour's پڑوسی پڑوسن پڑوسیوں ہمسایہ ہمسائے पड़ोसी पड़ोसन पड़ोस पाडोसी padosan parosan pados paros padosan پڑوس tetangga الجار جاري پاسوان পাশের প্রতিবেশী همسایه") }

    private val WILL by lazy { set("legi lega lenge degi dega denge hogi hoga ayegi ayega aayegi aayega will لے گی گا لیگی دے گی ہوگی ہوگا آئے लेगी लेगा देगी देगा होगी होगा आएगी आएगा गी गा گی گے") - set("لے دے آئے") }
    private val WAS by lazy { set("hui hua hue thi tha ہوئی ہوا تھی تھا हुई हुआ थी था") }
    private val NOBODY by lazy { set("nobody koi کوئی कोई none") }
    private val DAY_ASKED by lazy { set("kya kaisa kaisi kaise kesa kesi how what kitna kitni kitne hisab hisaab summary khulasa report haal batao bata dikhao dikha sunao suna show tell give kaam karna yaad reminder today's todays update khata khaata roznamcha bahi " +
        "کھاتہ کھاتا روزنامچہ بہی खाता रोज़नामचा रोजनामचा बही کیا کیسا کیسی کیسے کتنا کتنی کتنے حساب خلاصہ رپورٹ حال بتاؤ بتا دکھاؤ دکھا سناؤ سنا کام یاد क्या कैसा कैसी कैसे कितना कितनी कितने हिसाब सारांश रिपोर्ट हाल बताओ दिखाओ सुनाओ काम याद ملخص ماذا كيف خلاصه چه چطور " +
        "ringkasan apa bagaimana gimana laporan আজকের হিসাব সারাংশ কী কি কেমন اڄ ڇا خلاصو حساب ڪيئن") }

    // ------------------------------------------------------------------------------------------ the right thing, the wrong fact

    /**
     * The reading [said] should have, or null when [read] stands (BC-2976, BC-2977, 23 Dec 2026). The product or the measure was found and the fact
     * or the days were lost: "kitne nikle", "bech diye", "bike" is what was SOLD; "kis se lete hain", "kaun sa supplier deta hai" is who it comes
     * FROM; "sab se thore", "lowest" is never the biggest; "pehli tareekh se aaj tak" is this month; two spans with "zyada ya kam" are compared; a
     * season or a feast is no span he can turn into dates, so the spans he has are offered.
     */
    fun right(said: String, read: Hudhud.Ask, before: Hudhud.Ask? = null): Hudhud.Ask? {
        val a = unwrap(read)
        val w = words(said)
        if (w.size !in 2..14) return null
        // The one word that names the matter ("biaya", "مخارج", "faktur pembelian"), where the reading is of another (BC-3881).
        HudhudMeantWord.of(said, w, read)?.let { return it }
        fun on(s: Set<String>) = w.any { it in s }
        val goods = HudhudDialogue.goodsOf(a).orEmpty().ifEmpty { (a as? Hudhud.Ask.Rank)?.goods.orEmpty() }
        if (goods.isNotEmpty() && HudhudDialogue.peopleOf(a) == null) {
            val facet = (a as? Hudhud.Ask.Goods)?.facet
            val fromWhom = w.indices.any { w[it] in WHOM && w.getOrNull(it + 1) in FROM } && on(TAKES) || on(WHICH_ONE) && (on(SELLER) || on(US)) && on(GIVES)
            if (fromWhom && facet != Hudhud.GoodsFacet.SUPPLIERS && facet != Hudhud.GoodsFacet.LAST_IN) return Hudhud.Ask.Goods(goods, Hudhud.GoodsFacet.SUPPLIERS)
            // "Urea kitni khareedi is mahine" (R8e-12): how many came in, not at what price; his last purchase is what he has.
            if (facet == Hudhud.GoodsFacet.COST && on(MANY) && on(BOUGHT_IT) && !on(AT_WHAT)) return Hudhud.Ask.Goods(goods, Hudhud.GoodsFacet.LAST_IN)
            if ((facet == Hudhud.GoodsFacet.OVERVIEW || facet == Hudhud.GoodsFacet.STOCK) && on(MANY) && wentOut(w) && !on(LEFT) && !on(WHOM_ALL))
                return Hudhud.Ask.Goods(goods, Hudhud.GoodsFacet.SOLD, VoiceQuestion.windowOf(said) ?: VoiceQuestion.Window.YESTERDAY.takeIf { on(KAL) })
        }
        // Arabic "كم دخل اليوم" (R8e-20): how much came in, never the till nor what the shop owes.
        if ((a is Hudhud.Ask.Drawer || a is Hudhud.Ask.Figure) && on(CAME_IN_AR) && on(HOW_MANY_AR)) VoiceQuestion.windowOf(said)?.let { return Hudhud.Ask.Collected(it) }
        // "Usko kitna diya" after what he paid this month (R8e-10): the same days, the other way.
        val then = before?.let { unwrap(it) } as? Hudhud.Ask.Moved
        if (then != null && a is Hudhud.Ask.Parties && a.ids.size == 1 && w.size <= 6 && on(MANY) && VoiceQuestion.windowOf(said) == null) {
            if (on(TO_HIM) && on(GAVE_IT)) return Hudhud.Ask.Moved(a.ids, then.window, false)
            if (on(BY_HIM) && on(GAVE_IT)) return Hudhud.Ask.Moved(a.ids, then.window, true)
        }
        // "Urea ka kitna udhaar baqi hai" (R8e-07): the khata is kept by man, not by product; the bags left are no answer to a sum of money.
        if (a is Hudhud.Ask.Goods && a.facet == Hudhud.GoodsFacet.STOCK && on(CREDIT_SAID) && !on(STOCK_SAID)) return Hudhud.Ask.Unknown
        // "Kitne mazdoor hain": the staff, never the customers (R8d-08).
        if (a is Hudhud.Ask.Count && a.thing == Hudhud.Thing.CUSTOMERS && on(LABOUR)) return Hudhud.Ask.Count(Hudhud.Thing.STAFF, null)
        // "Kiraya kitna diya", "bijli ka bill kitna aaya" (R8e-11): that kind's own expense, never the whole cashbook.
        if (a is Hudhud.Ask.Cashbook && !a.spent && on(UTILITY) && on(MANY)) (HudhudSmallSums.read("$said kharcha") { false } ?: HudhudSmallSums.read(w.filter { it !in GAVE_IT }.joinToString(" ") + " kharcha") { false })?.let { return it }
        // "Sab se kam bikne wali cheez" (R8e-22): least sold is not low on the shelf, and he has no such list.
        if (a == Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK) && on(SUPER) && on(LITTLE_ONE) && on(SELLING)) return Hudhud.Ask.Unknown
        if (a == Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST) && smallest(w)) return Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST)
        // "Kis kis ne dena bhula diya": those who have not paid, never what the shop owes.
        if (a == Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE) && on(FORGOT) && on(WHICH_ONE)) return Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
        val days = VoiceQuestion.windowOf(said)
        // "Kis ki payment late hai" (BC-1128, the owner's word of 24 Dec 2026): those he is to get from, no side asked; a named man keeps his page.
        // The shop's own side in it (BC-3801, the owner, 24 Dec 2026): what he owes, never who owes him; neither said: asked.
        if (lateFrom(a)) VoiceQuestion.lateSide(said)?.let { side ->
            val owes = Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
            val owed = Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
            return when (side) {
                VoiceQuestion.LateSide.SHOP_OWES -> owes
                VoiceQuestion.LateSide.OWED_TO_SHOP -> owed
                VoiceQuestion.LateSide.UNCLEAR -> Hudhud.Ask.DidYouMean(listOf(owed, owes), Hudhud.Unsure.SIDE)
            }
        }
        if (lateFrom(a) && VoiceQuestion.whosePaymentLate(said)) return Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
        // "Kamran ki pichle mahine kitni entries" (BC-3734, R8e-05): counted over the days said, never the whole book's.
        if (a is Hudhud.Ask.Person && a.facet == Hudhud.Facet.ENTRIES && a.window == null && days != null && days != VoiceQuestion.Window.ALL_TIME) return a.copy(window = days)
        // "Parson kitna udhaar diya" (BC-3734, R8d-19): the dealings of that day, never all that is to get today.
        if (a == Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET) && on(CREDIT_SAID) && on(GAVE_IT) && on(MANY) && !on(LEFT)) {
            VoiceQuestion.datedOf(said)?.let { return Hudhud.Ask.OnDays(Hudhud.DatedOf.ACTIVITY, it) }
            if (days != null && !days.isLong) return Hudhud.Ask.Activity(days)
        }
        // "شام لال نے کتنا دیا" (R8b-14): the evening at the head of a man's name is no part of the day; his account, not today's payment.
        if (a is Hudhud.Ask.Moved && a.window == VoiceQuestion.Window.TODAY && w[0] in EVENING && w.getOrNull(2) in NAME_ENDS) return Hudhud.Ask.Parties(a.ids)
        val measure = measureOf(a) ?: return seasonOfGoods(a, w)
        fun over(x: VoiceQuestion.Window): Hudhud.Ask = when (measure) {
            Of.SALES -> Hudhud.Ask.Period(Hudhud.Measure.SALES, x)
            Of.PROFIT -> Hudhud.Ask.Period(Hudhud.Measure.PROFIT, x)
            Of.CASHBOOK -> Hudhud.Ask.Cashbook(x)
            Of.COLLECTED -> Hudhud.Ask.Collected(x)
        }
        if (w.indices.any { i -> w[i] in FIRST_DAY && (w.getOrNull(i + 1) in FROM || w.getOrNull(i + 1) in DATE_WORD && w.getOrNull(i + 2) in FROM) } && on(TILL)) return over(VoiceQuestion.Window.THIS_MONTH)
        if (on(SEASON) && VoiceQuestion.datedOf(said) == null) return Hudhud.Ask.SpanLimit(listOf(VoiceQuestion.Window.THIS_WEEK, VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.Window.LAST_MONTH).map { over(it) }, false)
        if (a is Hudhud.Ask.Both) return null
        // "Is mahine udhaar sale kitni hui": all the sales were told for those on credit. The dealings of the days, as for one day ("aaj udhaar sale").
        if (measure == Of.SALES && on(CREDIT_SAID) && !on(AND_SAID) && days != null && !days.isLong) return Hudhud.Ask.Activity(days)
        // "Har hafte kitni sale hoti hai" (BC-3734, R8b-13): what each week brings is no figure he has; the spans he has are offered.
        if (w.indices.any { w[it] in EACH && w.getOrNull(it + 1) in SPAN_UNIT }) return Hudhud.Ask.SpanLimit(listOf(VoiceQuestion.Window.THIS_WEEK, VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.Window.LAST_MONTH).map { over(it) }, false)
        if (on(MORE) || on(LESS)) {
            val at = w.indexOfFirst { it in FROM || it == "than" }
            if (at > 0 && (measure == Of.SALES || measure == Of.PROFIT)) {
                val left = VoiceQuestion.windowOf(w.subList(0, at).joinToString(" "))
                val right = VoiceQuestion.windowOf(w.drop(at + 1).joinToString(" "))
                // "Is month last month se zyada": both spans stand before "se"; the nearer one to it is what is compared with.
                val spans = VoiceQuestion.Window.entries.filter { it in BOTH_SAID && SPAN_WORDS.getValue(it).any { p -> " $p " in " " + w.joinToString(" ") + " " } }
                if (spans.size == 2) return Hudhud.Ask.Compare(over(spans[0]), over(spans[1]))
                val only = left ?: VoiceQuestion.Window.YESTERDAY.takeIf { w.subList(0, at).any { it in KAL } }
                val now = NOW_OF[only]
                if (only != null && right == null && now != null) return Hudhud.Ask.Compare(over(now), over(only))
            }
        }
        return null
    }

    /** The readings a question of whose payment is late may have come to by a wrong or an unsure way; never a named one, an entry or a page. */
    private fun lateFrom(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.DidYouMean -> a.unsure == Hudhud.Unsure.SIDE && a.options.all { it is Hudhud.Ask.Figure }
        is Hudhud.Ask.Figure -> a.kind == VoiceQuestion.Kind.NOT_PAID || a.kind == VoiceQuestion.Kind.TO_GET || a.kind == VoiceQuestion.Kind.TO_GIVE || a.kind == VoiceQuestion.Kind.WHO_OWES_MOST
        is Hudhud.Ask.WhenPays -> a.ids.isEmpty()
        is Hudhud.Ask.NeedName -> true
        is Hudhud.Ask.Collected, is Hudhud.Ask.Activity, Hudhud.Ask.Unknown -> true
        else -> false
    }

    private enum class Of { SALES, PROFIT, CASHBOOK, COLLECTED }
    private fun measureOf(a: Hudhud.Ask): Of? = when (a) {
        is Hudhud.Ask.Period -> if (a.measure == Hudhud.Measure.SALES) Of.SALES else if (a.measure == Hudhud.Measure.PROFIT) Of.PROFIT else null
        is Hudhud.Ask.Figure -> when (a.kind) { VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> Of.SALES; VoiceQuestion.Kind.PROFIT_MONTH -> Of.PROFIT; else -> null }
        is Hudhud.Ask.Cashbook -> Of.CASHBOOK
        is Hudhud.Ask.Collected -> Of.COLLECTED
        is Hudhud.Ask.Both -> measureOf(unwrap(a.first)).takeIf { it == measureOf(unwrap(a.second)) }
        else -> null
    }

    private fun seasonOfGoods(a: Hudhud.Ask, w: List<String>): Hudhud.Ask? {
        if (a !is Hudhud.Ask.Goods || a.facet != Hudhud.GoodsFacet.SOLD || a.window != null || w.none { it in SEASON }) return null
        return Hudhud.Ask.SpanLimit(listOf(VoiceQuestion.Window.THIS_WEEK, VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.Window.LAST_MONTH).map { a.copy(window = it) }, false)
    }

    private fun wentOut(w: List<String>): Boolean = w.any { it in SOLD_VERB } || w.zipWithNext().any { (x, y) -> x in SELL_STEM && y in DONE } || w.last() in GONE || w.getOrNull(w.size - 2) in GONE && w.last() in IS
    private fun smallest(w: List<String>): Boolean = w.any { it in LEAST_ONE } || w.any { it in LITTLE_ONE } && w.any { it in SUPER } && w.none { it in MORE }

    private val AND_SAID by lazy { set("aur or and se vs اور سے और से") }
    private val EVENING by lazy { set("sham shaam شام शाम") }
    private val NAME_ENDS by lazy { set("ne ko se ka ki ke نے کو سے کا کی کے ने को से का की के") }
    private val EACH by lazy { set("har every each ہر हर") }
    private val SPAN_UNIT by lazy { set("din roz hafte hafta mahine mahina saal day week month year دن روز ہفتے ہفتہ مہینے مہینہ سال दिन रोज़ हफ्ते हफ़्ते महीने साल") }
    private val CAME_IN_AR by lazy { set("دخل") }
    private val HOW_MANY_AR by lazy { set("كم") }
    private val TO_HIM by lazy { set("ko usko کو اسکو को उसको") }
    private val BY_HIM by lazy { set("ne usne نے اسنے ने उसने") }
    private val GAVE_IT by lazy { set("diya diye di دیا دیے دی दिया दिए दी") }
    private val CREDIT_SAID by lazy { set("udhaar udhar ادھار उधार credit") }
    private val STOCK_SAID by lazy { set("stock bori bag bags اسٹاک بوری स्टॉक बोरी") }
    private val LABOUR by lazy { set("mazdoor mazdooron labour labor مزدور مزدوروں मज़दूर मजदूर") }
    private val UTILITY by lazy { set("kiraya kiraye rent bijli electricity petrol diesel gas pani internet mazdoori کرایہ بجلی پٹرول ڈیزل گیس مزدوری किराया बिजली पेट्रोल डीज़ल गैस मज़दूरी") }
    private val SELLING by lazy { set("bikne bikta bikti bikte biki bika sold selling بکنے بکتا بکتی बिकने बिकता बिकती") }
    private val BOUGHT_IT by lazy { set("khareeda khareedi khareede kharida kharidi kharide bought buy خریدا خریدی خریدے खरीदा खरीदी खरीदे") }
    private val AT_WHAT by lazy { set("rate price qeemat ka ki ke mein ریٹ قیمت کا کی کے میں रेट कीमत का की के में") }
    private val WHOM by lazy { set("kis kin کس کن किस किन") }
    private val WHOM_ALL by lazy { set("kis kin kisne kaun kon who کس کن کسنے کون किस किन किसने कौन") }
    private val FROM by lazy { set("se say sy سے से") }
    private val TAKES by lazy { set("lete leta lena lene li liya liye lein mangwate mangwaya khareedte khareeda kharida لیتے لیتا لی لیا لیے لیں منگواتے منگوایا خریدتے خریدا लेते लेता ली लिया लिए मंगवाते मंगवाया खरीदते खरीदा") }
    private val WHICH_ONE by lazy { set("kaun kon konsa konsi konse kaunsa kis who which کون کونسا کونسی کس कौन कौनसा कौनसी किस") }
    private val SELLER by lazy { set("supplier suppliers byopari beopari biopari dealer company wholesaler سپلائر بیوپاری ڈیلر کمپنی सप्लायर व्यापारी ब्योपारी डीलर कंपनी") }
    private val US by lazy { set("hamein humein hame hamen us ہمیں हमें") }
    private val GIVES by lazy { set("deta deti dete bhejta bhejte supply supplies gives دیتا دیتی دیتے بھیجتا بھیجتے देता देती देते भेजता भेजते") }
    private val MANY by lazy { set("kitna kitne kitni how many much کتنا کتنے کتنی कितना कितने कितनी") }
    private val SOLD_VERB by lazy { set("nikle nikli nikla nikal bike bika biki beche becha bechi sold نکلے نکلی نکلا بکے بکا بکی بیچے بیچا بیچی निकले निकली निकला बिके बिका बिकी बेचे बेचा बेची") - set("nikal") }
    private val SELL_STEM by lazy { set("bech bik nikal بیچ بک نکل बेच बिक निकल") }
    private val DONE by lazy { set("diye diya di chuke chuka chuki gaye gaya gayi دیے دیا دی چکے چکا چکی گئے گیا گئی दिए दिया दी चुके चुका चुकी गए गया गई") }
    private val GONE by lazy { set("gaye gayi gaya گئے گئی گیا गए गई गया") }
    private val LEFT by lazy { set("bach bache bachi bacha baqi pari para pare reh left khatam aaye aaya aayi le بچ بچے بچی بچا باقی پڑی پڑے رہ ختم آئے آیا آئی لے बचे बची बचा बाकी पड़ी पड़े रह खत्म आए आया आई ले बच") }
    private val KAL by lazy { set("kal کل कल") }
    private val LEAST_ONE by lazy { set("least lowest smallest minimum sabsekam") }
    private val LITTLE_ONE by lazy { set("kam thora thore thori thoda thode thodi chota chhota کم تھوڑا تھوڑے تھوڑی چھوٹا कम थोड़ा थोड़े थोड़ी छोटा") }
    private val SUPER by lazy { set("sab sabse سب सब सबसे") }
    private val MORE by lazy { set("zyada zyaada ziada more higher زیادہ ज्यादा ज़्यादा") }
    private val LESS by lazy { set("kam less کم कम") }
    private val FORGOT by lazy { set("bhool bhula bhuli bhoole forgot بھول بھلا भूल भुला") }
    private val FIRST_DAY by lazy { set("1 pehli yakum yakam first یکم پہلی पहली") }
    private val DATE_WORD by lazy { set("tareekh tarikh date تاریخ तारीख") }
    private val TILL by lazy { set("tak till until now تک तक") }
    private val SEASON by lazy { set("garmi garmiyon garmiyan sardi sardiyon sardiyan eid ramzan ramadan muharram barsaat گرمی گرمیوں سردی سردیوں عید رمضان محرم برسات गर्मी गर्मियों सर्दी सर्दियों ईद रमज़ान रमजान बरसात") }
    private val NOW_OF by lazy { mapOf(VoiceQuestion.Window.YESTERDAY to VoiceQuestion.Window.TODAY, VoiceQuestion.Window.LAST_WEEK to VoiceQuestion.Window.THIS_WEEK, VoiceQuestion.Window.LAST_MONTH to VoiceQuestion.Window.THIS_MONTH) }
    private val SPAN_WORDS by lazy { mapOf(
        VoiceQuestion.Window.THIS_WEEK to listOf("is hafte", "is week", "this week", "اس ہفتے", "इस हफ्ते"), VoiceQuestion.Window.LAST_WEEK to listOf("pichle hafte", "last week", "pichle week", "پچھلے ہفتے", "पिछले हफ्ते"),
        VoiceQuestion.Window.THIS_MONTH to listOf("is mahine", "is month", "this month", "اس مہینے", "इस महीने"), VoiceQuestion.Window.LAST_MONTH to listOf("pichle mahine", "last month", "pichle month", "پچھلے مہینے", "पिछले महीने")
    ).mapValues { (_, l) -> l.map { VoiceQuestion.normalise(it) } } }
    private val BOTH_SAID by lazy { SPAN_WORDS.keys }

    /**
     * A sentence that stops before it asks: a man's name with its case word and a bare "jo", or a joining word with nothing after ("Kamran ko jo",
     * "wo jo", "aur agar"). Short sentences only; Sindhi's "جو" is "of", so in Arabic letters the word before it must be an Urdu case word.
     */
    fun brokenOff(w: List<String>): Boolean {
        if (w.size !in 2..6 || w.any { x -> x.any { it.isDigit() } }) return false
        val last = w.last()
        val prev = w[w.size - 2]
        if (last in WHO_THAT) return last != JO_URDU || prev in URDU_MARKS
        return w.size <= 4 && last in JOINING && w.none { VoiceQuestion.keywordsIn(it).isNotEmpty() }
    }
    private val JO_URDU by lazy { VoiceQuestion.normalise("جو") }
    private val WHO_THAT by lazy { set("jo joh jis jisne jisko جو جس जो जिस") }
    private val URDU_MARKS by lazy { set("کو نے سے کا کی کے وہ") }
    private val JOINING by lazy { set("agar lekin magar kyunke kyunki اگر لیکن مگر کیونکہ अगर लेकिन मगर क्योंकि") }
}
