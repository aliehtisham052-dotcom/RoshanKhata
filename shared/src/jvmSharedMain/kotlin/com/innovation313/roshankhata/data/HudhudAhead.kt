package com.innovation313.roshankhata.data

/**
 * Forecast and recommendation questions (master plan v2 track E, 19 Dec 2026; docs/forecast-recommendation-rules-19dec2026.md): what
 * the app already works out for its own screens, asked in words. Three narrow classes, each a frame over the WHOLE sentence after the
 * readers ([of], like [HudhudExists]): only the kind of question changes, nothing is learnt and no meaning of the bank is added.
 *
 *  - [Kind.REMIND] "Aaj kis se paisa maangun?", "kis ko reminder bhejun", "who should I remind today?" -> [Hudhud.Ask.Remind]: Follow-up's
 *    own "remind today" ([Automations.collect], [FollowUpRank]). Before: the money still owed ([VoiceQuestion.Kind.NOT_PAID]) or who
 *    usually pays now ([Hudhud.Ask.WhenPays] with nobody), neither of which is whom to remind.
 *  - [Kind.REORDER] "Kya mangwana chahiye?", "what should I order?" -> [Hudhud.Ask.Reorder]: the lines the Orders screen's own "order the
 *    low stock" button would draft ([Automations.reorder]). Before: the low shelf alone ([Hudhud.StatusOf.LOW_STOCK]), which stays the
 *    reading of "stock kam kya hai" and now offers the order list next.
 *  - [Kind.MONTH] "Is mahine kaisa raha?", "how was last month?" -> the month's profit, the engine's own figure ([VoiceQuestion.Kind.
 *    PROFIT_MONTH], or [Hudhud.Ask.Period] of last month). Before: small talk ("how are you") or a guess at the sales.
 *
 * Every frame is held to a closed vocabulary: a sentence with any word outside its class's words (a name, a product, a figure, a measure
 * such as "sale" or "kharcha", a past tense, a negation) is left to the readers as before. A reading that names somebody or a product is
 * never turned.
 */
object HudhudAhead {

    enum class Kind { REMIND, REORDER, MONTH }

    /**
     * The question [said] asks, turned from the readers' [read] when [said] is one of the three classes; null: the readers' reading
     * stands. A reading of somebody or of a product is never turned (the class words hold no name, but a book name may spell like one).
     */
    fun of(said: String, read: Hudhud.Ask): Hudhud.Ask? {
        val k = kindOf(said) ?: return null
        if (namesSomething(read)) return null
        return when (k) {
            Kind.REMIND -> Hudhud.Ask.Remind
            Kind.REORDER -> Hudhud.Ask.Reorder()
            Kind.MONTH -> if (lastMonth(said)) Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH)
                else Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH)
        }
    }

    /** Whether [said] is one of the classes at all (for tests and the review sweep). */
    fun asks(said: String): Boolean = kindOf(said) != null

    /** The class [said] belongs to, or null. */
    fun kindOf(said: String): Kind? {
        val ws = VoiceQuestion.normalise(said).split(' ').filter { it.isNotEmpty() }
        if (ws.size < 2 || ws.size > 14 || ws.any { w -> w.any { it.isDigit() } }) return null
        if (ws.any { it in NOT }) return null
        return when {
            remind(ws) -> Kind.REMIND
            reorder(ws) -> Kind.REORDER
            month(ws) -> Kind.MONTH
            else -> otherLanguage(ws)
        }
    }

    /**
     * BC-1484 (19 Dec 2026): the three classes in Sindhi, Arabic, Farsi, Bengali and Indonesian — as whole short sentences only: the
     * sentence, less a word for today or now and a closing politeness, must BE one of the class's phrases (no name, no figure, no other
     * word can ride along). Not native-verified (D17): the phrases are the plain forms; a native list may add more.
     */
    private fun otherLanguage(ws: List<String>): Kind? {
        val core = ws.filter { it !in OTHER_FILLERS }.joinToString(" ")
        if (core.isEmpty()) return null
        return OTHER_PHRASES.entries.firstOrNull { (_, phrases) -> core in phrases }?.key
    }

    private val OTHER_FILLERS: Set<String> by lazy { set(
        "اڄ", "هاڻي", "مهرباني", "اليوم", "الآن", "من فضلك", "لو سمحت", "امروز", "الان", "لطفا", "لطفاً", "আজ", "এখন", "দয়া করে",
        "sekarang", "tolong"
    ) }

    private val OTHER_PHRASES: Map<Kind, Set<String>> by lazy { mapOf(
        Kind.REMIND to listOf(
            "ڪنهن کان پئسا گهران", "ڪنهن کي ياد ڏياريان", "ڪنهن کي ياد ڏيارڻو آهي",
            "ممن أطلب المال", "من أذكر", "من يجب أن أذكر", "لمن أرسل تذكير", "لمن أرسل تذكيرا",
            // BC-1521 (recommended, done under his general instruction of 23 Dec 2026): "from whom should I ask money today" is whom to remind, as in the other languages.
            "از چه کسی پول بخواهم", "از کی پول بخواهم", "از چه کسی پول بگیرم",
            "به چه کسی یادآوری کنم", "به چه کسی یادآوری بفرستم",
            "কার কাছে টাকা চাইব", "কাকে মনে করিয়ে দেব", "কাকে রিমাইন্ডার পাঠাব",
            "siapa yang harus saya tagih", "siapa yang perlu diingatkan", "siapa yang harus saya ingatkan"
        ).map { VoiceQuestion.normalise(it) }.toSet(),
        Kind.REORDER to listOf(
            "ڇا گهرايان", "ڇا گهرائڻو آهي", "ڪهڙو مال گهرايان",
            "ماذا أطلب", "ماذا يجب أن أطلب", "ما الذي يجب أن أطلبه",
            "چه چیزی سفارش بدهم", "چه سفارش بدهم", "چه باید سفارش بدهم",
            "কী অর্ডার করব", "কী আনাতে হবে", "কী অর্ডার দিতে হবে",
            "apa yang harus saya pesan", "apa yang perlu dipesan", "barang apa yang harus dipesan"
        ).map { VoiceQuestion.normalise(it) }.toSet(),
        Kind.MONTH to listOf(
            "هي مهينو ڪيئن رهيو", "گذريل مهينو ڪيئن رهيو",
            "كيف كان هذا الشهر", "كيف كان الشهر الماضي",
            "این ماه چطور بود", "ماه گذشته چطور بود", "ماه پیش چطور بود",
            "এই মাস কেমন গেল", "গত মাস কেমন গেল",
            "bagaimana bulan ini", "bagaimana bulan lalu"
        ).map { VoiceQuestion.normalise(it) }.toSet()
    ) }

    private fun namesSomething(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Guessed -> namesSomething(a.ask)
        is Hudhud.Ask.Now -> namesSomething(a.ask)
        is Hudhud.Ask.Goods -> true
        else -> !HudhudDialogue.peopleOf(a).isNullOrEmpty()
    }

    // ------------------------------------------------------------------------------------------------------------- the frames

    /**
     * "kis (se|ko) … maangun | reminder bhejun | yaad dilaun | wasooli karun", "who should I remind / collect from". With "first" ("pehle
     * kis se paise maangun", "who do I ask for money first") the money forms are whom to CHASE first ([Hudhud.AdviseOf.CHASE], dues by
     * age) and are left to that reader; only a reminder said with "first" is Follow-up's ("kis ko pehle yaad dilana chahiye").
     */
    private fun remind(ws: List<String>): Boolean {
        if (ws.any { it !in REMIND_WORDS }) return false
        val who = ws.any { it in WHO } || ws.any { it in EN_WHO }
        if (!who) return false
        val reminder = (ws.any { it in REMINDER } && ws.any { it in SEND }) || (ws.any { it in YAAD } && ws.any { it in DILA }) ||
            (ws.any { it in EN_WHO } && (ws.contains("remind") || ws.contains("reminder")))
        val money = ws.any { it in ASK_MONEY } || (ws.any { it in COLLECT } && ws.any { it in DO }) ||
            (ws.any { it in EN_WHO } && ((ws.contains("collect") && ws.contains("from")) ||
                (ws.contains("ask") && ws.contains("for") && ws.any { it in EN_MONEY })))
        return reminder || (money && ws.none { it in FIRST })
    }

    /** "kya (kya) mangwana hai | chahiye", "kya order karna hai", "what should I order / reorder / restock". */
    private fun reorder(ws: List<String>): Boolean {
        if (ws.any { it !in REORDER_WORDS }) return false
        val what = ws.any { it in WHAT }
        val roman = what && (ws.any { it in MANGWA } || (ws.any { it in ORDER } && ws.any { it in DO_ORDER }))
        val english = ws.contains("what") && ws.any { it in EN_ORDER } && ws.any { it in EN_MODAL }
        return roman || english
    }

    /** "is | pichle mahine kaisa raha | guzra | chal raha hai", "how was | how did this | last month (go)". */
    private fun month(ws: List<String>): Boolean {
        if (ws.any { it !in MONTH_WORDS }) return false
        if (ws.none { it in MONTH_WORD } || ws.none { it in THIS || it in LAST }) return false
        val roman = ws.any { it in HOW } && ws.any { it in WENT }
        val english = ws.contains("how") && ws.any { it in EN_WENT }
        return roman || english
    }

    private fun lastMonth(said: String): Boolean =
        VoiceQuestion.normalise(said).split(' ').any { it in LAST } || VoiceQuestion.normalise(said).let { s -> OTHER_LAST.any { it in s } }

    /** "Last month" in the other languages' month phrases (BC-1484). */
    private val OTHER_LAST: List<String> by lazy {
        listOf("گذريل مهينو", "الشهر الماضي", "ماه گذشته", "ماه پیش", "গত মাস", "bulan lalu").map { VoiceQuestion.normalise(it) }
    }

    // ------------------------------------------------------------------------------------------------------------- the words

    private fun set(vararg w: String): Set<String> = w.map { VoiceQuestion.normalise(it) }.toSet()

    /** A negation anywhere: the sentence is the readers' (never normalised away, master plan v2 section 5). */
    private val NOT = set("nahi", "nahin", "nai", "mat", "na", "not", "don't", "dont", "never", "نہیں", "مت", "نہ", "नहीं", "मत", "ना")

    /** Words any frame may carry beside its own: politeness, "me", "today", "now", the verb "to be", "tell me". */
    private val COMMON = set(
        "aaj", "aj", "ab", "abhi", "mujhe", "mjhe", "main", "mai", "mein", "me", "hum", "ham", "humein", "hamein", "hai", "hain", "he", "hy",
        "chahiye", "chahie", "chaiye", "chahye", "bhai", "yaar", "yar", "ji", "jee", "zara", "please", "plz", "pls", "batao", "bataen",
        "bataein", "bata", "bataiye", "btao", "do", "dein", "den", "sir", "saheb", "sahab", "sab", "sabse", "pehle", "pahle",
        "today", "now", "please", "tell", "me", "i", "we", "my", "our", "the", "a",
        "آج", "اب", "ابھی", "مجھے", "میں", "ہم", "ہمیں", "ہے", "ہیں", "چاہیے", "چاہئے", "بھائی", "یار", "جی", "ذرا", "بتاؤ", "بتائیں", "سب", "پہلے",
        "आज", "अब", "अभी", "मुझे", "मैं", "मै", "हम", "हमें", "है", "हैं", "चाहिए", "भाई", "यार", "जी", "ज़रा", "बताओ", "बताइए", "बताएं", "सब", "पहले"
    )

    // REMIND
    private val WHO = set(
        "kis", "kisse", "kisko", "kise", "kin", "kinse", "kinko", "kinhe", "kaun", "kon", "kaunse", "konse", "kaun-se", "kis-kis",
        "کس", "کسے", "کسکو", "کن", "کنہیں", "کون", "کونسے",
        "किस", "किसे", "किसको", "किससे", "किन", "किन्हें", "कौन", "कौनसे"
    )
    private val EN_WHO = set("who", "whom")
    private val LINK = set("se", "sy", "say", "ko", "kw", "سے", "کو", "से", "को")
    private val MONEY = set(
        "paisa", "paise", "paisay", "pese", "pesay", "paison", "raqam", "rakam", "payment", "udhaar", "udhar", "baqaya", "baqi", "wasooli",
        "پیسہ", "پیسے", "رقم", "پیمنٹ", "ادھار", "بقایا", "पैसा", "पैसे", "रकम", "पेमेंट", "उधार", "बकाया"
    )
    private val ASK_MONEY = set(
        "maangun", "mangun", "maangoon", "mangoon", "maangu", "mangu", "maangon", "mangon", "maangna", "mangna", "maangni", "mangni",
        "maangne", "mangne", "maango",
        "مانگوں", "مانگو", "مانگوں؟", "مانگنا", "مانگنی", "مانگنے",
        "मांगूं", "मांगू", "माँगूँ", "मांगूँ", "मांगना", "मांगनी", "मांगने", "मांगो"
    )
    private val REMINDER = set("reminder", "reminders", "remainder", "request", "ریمائنڈر", "ریمانڈر", "ریکوئسٹ", "रिमाइंडर", "रिक्वेस्ट")
    /** "First": with a money form it asks whom to chase first (dues by age), another reader's. */
    private val FIRST = set("pehle", "pahle", "pehlay", "sabse", "sab", "first", "پہلے", "सबसे", "पहले", "सब")
    private val SEND = set(
        "bhejun", "bhejoon", "bheju", "bhejon", "bhejna", "bhejni", "bhejne", "bhejo", "dun", "doon", "du", "dena", "deni", "dene",
        "karun", "karoon", "karu", "karna", "send",
        "بھیجوں", "بھیجو", "بھیجنا", "بھیجنی", "بھیجنے", "دوں", "دینا", "دینی", "کروں", "کرنا",
        "भेजूं", "भेजूँ", "भेजू", "भेजना", "भेजनी", "भेजने", "भेजो", "दूं", "दूँ", "देना", "देनी", "करूं", "करूँ", "करना"
    )
    private val YAAD = set("yaad", "yad", "یاد", "याद")
    private val DILA = set(
        "dilana", "dilani", "dilane", "dilaun", "dilaoon", "dilau", "dilaon", "dihani", "dehani", "karwani", "karwana", "karani", "karana",
        "دلانا", "دلانی", "دلانے", "دلاؤں", "دہانی", "کروانی", "کروانا",
        "दिलाना", "दिलानी", "दिलाने", "दिलाऊं", "दिलाऊँ", "दिहानी", "करवानी", "करवाना"
    )
    private val COLLECT = set("wasooli", "wasoolī", "vasooli", "wasool", "ugrahi", "tagada", "taqaza", "takaza", "وصولی", "وصول", "تقاضا", "तकाजा", "वसूली", "वसूल")
    private val DO = set("karun", "karoon", "karu", "karna", "karni", "karne", "کروں", "کرنا", "کرنی", "کرنے", "करूं", "करूँ", "करना", "करनी", "करने")
    private val EN_MONEY = set("money", "payment", "payments", "dues")
    private val EN_REMIND = set(
        "who", "whom", "should", "do", "to", "remind", "reminder", "reminders", "send", "a", "collect", "from", "ask", "for", "money",
        "payment", "payments", "dues", "need", "needs", "first", "today", "i", "we", "can", "must"
    )
    private val REMIND_WORDS = COMMON + WHO + EN_WHO + LINK + MONEY + ASK_MONEY + REMINDER + SEND + YAAD + DILA + COLLECT + DO + EN_REMIND +
        set("customer", "customers", "gahak", "grahak", "گاہک", "ग्राहक", "wapas", "wapis", "واپس", "वापस", "zaroori", "zaruri", "zarori",
            "ضروری", "ज़रूरी", "ki", "کی", "की")

    // REORDER
    private val WHAT = set("kya", "kia", "kiya", "kaun", "kon", "konsa", "kaunsa", "konsi", "kaunsi", "کیا", "کون", "کونسا", "کونسی", "क्या", "कौन", "कौनसा", "कौनसी")
    private val MANGWA = set(
        "mangwana", "mangwani", "mangwane", "mangwaun", "mangwaoon", "mangwau", "mangwaon", "mangvana", "mangvani", "mangwaana",
        "منگوانا", "منگوانی", "منگوانے", "منگواؤں", "मंगवाना", "मंगवानी", "मंगवाने", "मंगवाऊं", "मंगवाऊँ", "मँगवाना"
    )
    private val ORDER = set("order", "aarder", "ardar", "آرڈر", "ऑर्डर", "आर्डर")
    private val DO_ORDER = set(
        "karna", "karni", "karne", "karun", "karoon", "karu", "dena", "deni", "dun", "doon", "banana", "banani", "bhejna",
        "کرنا", "کرنی", "کروں", "دینا", "بنانا", "करना", "करनी", "करूं", "करूँ", "देना", "बनाना"
    )
    private val EN_ORDER = set("order", "reorder", "restock", "re-order", "ordered", "reordered", "restocked")
    private val EN_MODAL = set("should", "to", "need", "needs", "must")
    private val REORDER_WORDS = COMMON + WHAT + MANGWA + ORDER + DO_ORDER + set(
        "kya-kya", "cheez", "cheezen", "cheezein", "maal", "mal", "saman", "samaan", "stock", "dukaan", "dukan", "liye", "ke", "ka", "ki",
        "چیز", "چیزیں", "مال", "سامان", "اسٹاک", "سٹاک", "دکان", "لیے", "کے", "का", "की", "के", "चीज़", "चीज", "चीजें", "माल", "सामान", "स्टॉक", "दुकान", "लिए",
        "what", "should", "to", "need", "needs", "must", "order", "reorder", "restock", "re-order", "do", "i", "we", "for", "the", "shop",
        "be", "ordered", "now", "next", "items", "stock"
    )

    // MONTH
    private val MONTH_WORD = set("mahine", "mahina", "maheene", "mahiney", "mahinay", "month", "مہینے", "مہینہ", "महीने", "महीना")
    private val THIS = set("is", "iss", "ye", "yeh", "this", "اس", "یہ", "इस", "यह")
    private val LAST = set("pichle", "pichhle", "pichlay", "pichley", "guzishta", "last", "پچھلے", "گزشتہ", "पिछले")
    private val HOW = set("kaisa", "kesa", "kaisi", "kesi", "kaise", "kese", "کیسا", "کیسی", "کیسے", "कैसा", "कैसी", "कैसे")
    private val WENT = set(
        "raha", "rahi", "rahe", "guzra", "guzri", "gaya", "gayi", "chala", "chali", "chal", "tha", "thi",
        "رہا", "رہی", "گزرا", "گیا", "چلا", "چل", "تھا", "रहा", "रही", "गुज़रा", "गुजरा", "गया", "चला", "चल", "था"
    )
    private val EN_WENT = set("was", "did", "go", "going", "is")
    private val MONTH_WORDS = COMMON + MONTH_WORD + THIS + LAST + HOW + WENT + EN_WENT + set(
        "ka", "ki", "ke", "kaam", "karobar", "kaarobar", "business", "dukaan", "dukan", "hamara", "mera", "apna", "hisaab", "hisab",
        "کا", "کی", "کے", "کام", "کاروبار", "دکان", "ہمارا", "میرا", "का", "की", "के", "काम", "कारोबार", "धंधा", "दुकान", "हमारा", "मेरा",
        "how", "was", "did", "go", "going", "this", "last", "month", "the", "shop", "business", "so", "far", "it", "has", "been"
    )
}
