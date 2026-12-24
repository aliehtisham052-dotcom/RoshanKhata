package com.innovation313.roshankhata.data

/**
 * "Not" and "without", one list for every reader (24 Dec 2026, BC-3542). Each reader kept its own few spellings, so "500 nai diye", "500 nae
 * diye", Bengali "দেয় নাই", Arabic "ما دفع" and "500 diye bina chala gaya" were drafted as money that had moved. Here every spelling of the nine
 * languages stands once. A word that is always "not" counts anywhere ([SURE]); one that is something else too ("nai" new, "na", Indonesian "ga",
 * Arabic "ما") only straight beside a verb of money or goods ([BY_VERB]); "without" denies the verb it stands beside.
 */
internal object NotWords {
    private fun set(s: String): Set<String> = s.split(' ', '\n').filter { it.isNotBlank() }.map { VoiceQuestion.normalise(it) }.toSet()

    private val SURE by lazy { set("nahi nahin nhi nahee nahe nahii nahein naheen nehi nahn nhin nhe nae never not didnt dint didn didnot hasnt havent doesnt dont cannot cant wont wasnt " +
        "نہیں نہی نھیں نھی نئیں نہین نہيں ہرگز نه ڪونه کونه ڪين نٿو نٿي نٿا नहीं नही नहि नहिं नहीँ नाहीं না নাই নেই নি কখনোই " +
        "tidak tidk tdk belum blm blum nggak ngga enggak engga gak gk ndak kagak bukan لم لن لا هرگز هیچوقت") }

    /** "Not" only beside a verb. */
    private val BY_VERB by lazy { set("nai ni na nah naa mat no نئی نا نہ مت ना न मत नई नइ ga tak ما مو مش موش") }
    /** "500 thori diye", "500 kahan diye", "almost paid 500": said of money that did not move; a question otherwise. */
    private val HARDLY by lazy { set("thori thodi thoree kahan kahaan almost nearly تھوڑی کہاں थोड़ी थोडी कहाँ कहां") }
    /** "Didn't" as the search writes it: "didn t". */
    private val APOSTROPHE by lazy { set("didn doesn hasn haven don won isn wasn weren couldn can") }

    private val WITHOUT by lazy { set("bina bena baghair bagair bagher bagher bagheir without بغیر بغير بنا بدون बिना बग़ैर बगैर बगेर ছাড়া tanpa") }
    /** "Without" after its verb; before one it is "made" ("رسید بنا دی"). */
    private val MADE by lazy { VoiceQuestion.normalise("بنا") }
    /** The word that stands before its verb only ("without paying", "tanpa bayar"); the others stand on either side ("diye bina", "bina diye"). */
    private val WITHOUT_BEFORE by lazy { set("without tanpa بدون") }

    /** Money or goods given, paid, taken, sent, come, sold or bought: the verbs a "not" denies. */
    private val MOVED by lazy { set("diye diya di dia die dete deta deti liye liya li lia lie lete leta mile mila mili bheje bheja bheji aaye aaya aayi aye aya ayi ada chukaye chukaya lautaye lautaya lautai jama karaye karwaye " +
        "pay paid paying give gave giving given take took taken received receive get got send sent return returned sold bought come came " +
        "bika biki bike becha beche bechi kharida kharide kharidi khareeda khareede khareedi mangwaya mangwaye mangwai wapas " +
        "دیے دیا دی دئیے دئے دیئے لیے لیا لی لئے ملے ملا ملی بھیجے بھیجا آئے آیا آئی ادا چکائے لوٹائے جمع بکا بکی بکے بیچا بیچی بیچے خریدا خریدی خریدے منگوایا منگوائی واپس " +
        "दिए दिया दी दिये लिए लिया ली लिये मिले मिला मिली भेजे भेजा आए आया आई आये अदा चुकाए लौटाए जमा बिका बिकी बिके बेचा बेची बेचे खरीदा खरीदी खरीदे ख़रीदा मंगवाया वापस " +
        "ڏنا ڏنو ڏني ڏنائين ورتا ورتو مليا مليو موڪليا آيا آيو দেয় দেন দিয়েছে দিয়েছেন দিল দিলেন দিই নেয় নেন নিয়েছে নিয়েছেন নিল পাই পেয়েছি দিয়ে এসেছে এল বিক্রি কিনেছে কিনি " +
        "bayar membayar dibayar kasih memberi terima menerima ambil mengambil kirim setor lunas beli jual datang terjual") }
    private val INDONESIAN_ONLY by lazy { set("ga tak") }
    private val INDONESIAN_VERB by lazy { set("bayar membayar dibayar kasih memberi terima menerima ambil mengambil kirim setor lunas beli jual datang terjual") }

    /** Arabic verbs of money in the past, after "ما" or with it round them ("مدفعش"). */
    private val ARABIC_STEM = listOf("دفع", "سدد", "عط", "اخد", "اخذ", "خذ", "خد", "استلم", "سلم", "رجع", "جاب", "وصل", "حول", "قبض", "ارسل", "بعث", "اشتر", "شر", "باع", "بع").map { VoiceQuestion.normalise(it) }
    private val ARABIC_NOT by lazy { set("ما مو مش موش") }
    private val SHIN = VoiceQuestion.normalise("ش")

    /** Farsi writes "not" into the verb. */
    private val FARSI by lazy { set("نکرد نکرده نکردم نکردند نکردیم نکرده‌است نیاورد نیاورده نیاوردم نیاوردند نداد ندادم ندادند ندادیم نداده ندادن نگرفت نگرفتم نگرفته نگرفتند نپرداخت نپرداخته نپرداختم نپرداختند نفرستاد نفرستاده نریخت نریخته نشد نشده نزد نزده نخرید نخریدم نخریده نفروخت نفروخته نیامد نیامده نرسید نرسیده") }
    /** Bengali writes it on the end ("দেয়নি"). */
    private val BENGALI_END = VoiceQuestion.normalise("নি")

    private fun arabicVerb(x: String): Boolean = ARABIC_STEM.any { x.startsWith(it) || x.length > 3 && x.drop(1).startsWith(it) }
    private fun roundVerb(x: String): Boolean = x.length > 4 && x.startsWith("م") && x.endsWith(SHIN) && ARABIC_STEM.any { x.drop(1).removePrefix("ا").startsWith(it) }

    /** The words that are always "not", for the readers that look a word up in a list of their own. */
    val always: Set<String> get() = SURE

    private fun words(t: String): List<String> = VoiceQuestion.normalise(t).split(' ').filter { it.isNotEmpty() }

    /** Whether the word at [i] is a "not" where it stands. */
    fun at(w: List<String>, i: Int): Boolean {
        val x = w[i]
        if (x in FARSI || roundVerb(x)) return true
        if (x.length > 4 && x.endsWith(BENGALI_END) && x[0] in '\u0980'..'\u09FF' && x.dropLast(BENGALI_END.length).let { s -> MOVED.any { it.startsWith(s) } || s.length < 5 }) return true
        if (x in SURE || x in APOSTROPHE && w.getOrNull(i + 1) == "t") return true
        if (x !in BY_VERB) return false
        val next = w.getOrNull(i + 1)
        val prev = w.getOrNull(i - 1)
        return when {
            x in ARABIC_NOT -> next != null && arabicVerb(next)
            x in INDONESIAN_ONLY -> next in INDONESIAN_VERB
            else -> next in MOVED || prev in MOVED && i == w.lastIndex
        }
    }

    /** The sentence says a "not" somewhere (never "abhi tak", never "nai motor"). */
    fun said(w: List<String>): Boolean = w.indices.any { at(w, it) }
    fun said(t: String): Boolean = said(words(t))

    /** Without the giving: "500 diye bina chala gaya", "without paying 500", "بغیر دیے". Not "bina bataye 500 diye", which is money given. */
    fun without(w: List<String>): Boolean = w.indices.any { i -> w[i] in WITHOUT && (w[i] != MADE && w.getOrNull(i + 1).let { it in MOVED || it != null && arabicVerb(it) } || w[i] !in WITHOUT_BEFORE && w.getOrNull(i - 1) in MOVED) }

    /** A clause whose giving or taking is denied: nothing moved, so nothing is drafted from it. */
    fun movedNot(t: String): Boolean = words(t).let { w -> said(w) || without(w) || w.zipWithNext().any { (a, b) -> a in HARDLY && b in MOVED } }

    /** "Pasand nahi aaya", "samajh nahi aayi": the verb is of liking or knowing, not of goods or money. */
    private val LIKED by lazy { set("pasand samajh nazar yaad kaam pata maloom rang پسند سمجھ نظر یاد کام पसंद समझ नज़र याद काम") }

    /** A "not" on the verb that is asked ("Urea kis ne nahi li", "kya nahi bika", "maal nahi aaya"): never a "nahi, ..." that answers or corrects. */
    fun verbDenied(w: List<String>): Boolean = w.indices.any { i -> i > 0 && at(w, i) && w[i - 1] !in LIKED && (w.getOrNull(i + 1) in MOVED || i == w.lastIndex && w[i - 1] in MOVED || w[i] in FARSI || roundVerb(w[i]) || w[i] in ARABIC_NOT) }
}
