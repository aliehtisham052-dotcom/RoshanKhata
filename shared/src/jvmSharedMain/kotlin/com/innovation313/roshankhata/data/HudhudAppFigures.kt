package com.innovation313.roshankhata.data

/**
 * How THIS app works out its own figures (module 9 of the knowledge atoms, K901 to K932; 22 Dec 2026): "munafa kaise banta hai",
 * "stock ki maliyat mein kya shamil hai", "munafe ki jagah dash kyun hai". The words of each card are written from the Formula Book.
 *
 * Read only after [HudhudKnowledge]'s own reader found nothing, and as strictly (lesson 121): every word of the sentence must be one
 * card's topic, a cue that asks HOW a figure is made or what it means, or a little word that asks nothing. A figure, a name of the
 * book, a span of days or any other word and it says nothing, so "is mahine ka munafa", "Kamran ka baqaya" and "munafa kitna hua" stay
 * the book's figures. It tells no figure of the shop, so every role may read a card. A card that is not ACTIVE answers nothing
 * ([HudhudKnowledge.atom]), and the sentence is read as before.
 */
internal object HudhudAppFigures {

    /** What a sentence asks of a topic: how it is made up, what it means, why it looks so, how two differ. */
    private enum class Cue { BUILT, MEANS, WHY, DIFF }

    /**
     * One card's words: [topics] need a cue of [cues] beside them; [whole] phrases are the question already ("ghanti kya batati hai").
     * Roman Urdu, English, Urdu and Hindi; a card is reached in the other five languages from the chips under its neighbours.
     */
    private class Words(val id: String, val topics: List<String>, val whole: List<String> = emptyList(), val cues: Set<Cue> = setOf(Cue.BUILT, Cue.MEANS))

    private val CUES: Map<Cue, List<String>> = mapOf(
        Cue.BUILT to listOf(
            "kaise banta hai", "kaise banti hai", "kaise bante hain", "kaise banta", "kaise banti", "kaise nikalta hai", "kaise nikalti hai",
            "kaise nikalte hain", "kaise nikalta", "kaise nikalti", "kaise ginta hai", "kaise ginti hai", "kaise ginte hain", "kaise ginta",
            "kis hisaab se nikalta hai", "kis hisaab se nikalti hai", "kis hisaab se banta hai", "kis hisaab se banti hai",
            "kis tarah banta hai", "kis tarah banti hai", "kis tarah nikalta hai", "mein kya kya shamil hai", "mein kya shamil hai",
            "mein kya kya aata hai", "mein kya aata hai", "mein kya kya ginta hai", "mein kya ginta hai", "kaise kaam karta hai",
            "kaise kaam karti hai", "how is", "how are", "how does", "how do you", "worked out", "calculated", "counted", "made up",
            "work out", "calculate", "what is included in", "what is counted in", "what goes into", "what does include", "include", "work",
            "کیسے بنتا ہے", "کیسے بنتی ہے", "کیسے نکلتا ہے", "کیسے نکلتی ہے", "کیسے گنا جاتا ہے", "کس حساب سے نکلتا ہے", "کس حساب سے بنتا ہے",
            "میں کیا کیا شامل ہے", "میں کیا شامل ہے", "میں کیا آتا ہے", "کیسے کام کرتا ہے",
            "कैसे बनता है", "कैसे बनती है", "कैसे निकलता है", "कैसे निकलती है", "कैसे गिना जाता है", "किस हिसाब से निकलता है",
            "में क्या क्या शामिल है", "में क्या शामिल है", "में क्या आता है", "कैसे काम करता है"
        ),
        Cue.MEANS to listOf(
            "ka kya matlab hai", "ka matlab kya hai", "ka matlab", "kya hota hai", "kya hoti hai", "kya hote hain", "kise kehte hain",
            "what does", "mean", "meaning of", "means", "کا کیا مطلب ہے", "کا مطلب", "کیا ہوتا ہے", "کیا ہوتی ہے", "کسے کہتے ہیں",
            "का क्या मतलब है", "का मतलब", "क्या होता है", "क्या होती है", "किसे कहते हैं"
        ),
        Cue.WHY to listOf("kyun hai", "kyun aata hai", "kyun dikhta hai", "kyun", "why is", "why", "کیوں ہے", "کیوں", "क्यों है", "क्यों"),
        Cue.DIFF to listOf("mein farq", "mein kya farq hai", "farq", "difference between", "difference", "میں کیا فرق ہے", "میں فرق", "فرق", "में क्या फ़र्क़ है", "में फर्क", "फर्क", "अंतर")
    )

    private val CARDS: List<Words> = listOf(
        Words("K901", listOf("net balance", "khalis baqaya", "khalis balance", "net baqaya", "kul baqaya", "total balance", "خالص بقایا", "خالص بیلنس", "نیٹ بیلنس", "کل بقایا", "शुद्ध बकाया", "शुद्ध बैलेंस", "नेट बैलेंस", "कुल बकाया")),
        Words("K902", listOf("lena hai aur dena hai", "lena aur dena", "lene aur dene", "to get and to give", "لینا ہے اور دینا ہے", "لینا اور دینا", "लेना है और देना है", "लेना और देना"), cues = setOf(Cue.BUILT, Cue.MEANS, Cue.DIFF)),
        Words("K903", listOf("kisi ka baqaya", "ek shakhs ka baqaya", "ek gahak ka baqaya", "kisi gahak ka baqaya", "party ka baqaya", "customer ka balance", "a customer s balance", "a party s balance", "کسی کا بقایا", "ایک شخص کا بقایا", "ایک گاہک کا بقایا", "किसी का बकाया", "एक ग्राहक का बकाया")),
        Words("K904", listOf("running balance", "chalta hua baqaya", "chalta hua balance", "چلتا ہوا بقایا", "چلتا ہوا بیلنس", "चलता हुआ बकाया"), whole = listOf("baqaya kaise badalta hai", "balance kaise badalta hai", "بقایا کیسے بدلتا ہے", "बकाया कैसे बदलता है", "how does a balance change")),
        Words("K905", listOf("munafa", "profit", "منافع", "मुनाफ़ा", "मुनाफा")),
        Words("K906", listOf("sales report ka munafa", "sales report ka profit", "gross profit aur net profit", "gross aur net profit", "majmui munafa aur khalis munafa", "majmui aur khalis munafa", "gross profit and net profit", "gross and net profit", "profit in the sales report", "سیلز رپورٹ کا منافع", "مجموعی منافع اور خالص منافع", "مجموعی اور خالص منافع", "सेल्स रिपोर्ट का मुनाफा", "सकल मुनाफा और शुद्ध मुनाफा"), cues = setOf(Cue.BUILT, Cue.MEANS, Cue.DIFF)),
        Words("K907", listOf("munafe ki jagah dash", "munafa ki jagah dash", "profit ki jagah dash", "munafe mein dash", "munafa dash", "profit dash", "a dash in profit", "profit a dash", "profit shown as a dash", "منافع کی جگہ ڈیش", "मुनाफे की जगह डैश"), cues = setOf(Cue.WHY, Cue.MEANS)),
        Words("K908", listOf("munafe ka kharch", "munafe ke kharch", "profit ke kharche", "expenses in profit", "منافع کا خرچ", "منافع کے خرچ", "मुनाफे के खर्च"), whole = listOf("munafe mein kaun sa kharch ginta hai", "munafe se kaun sa kharch katta hai", "munafe mein kaun sa kharch", "profit mein kaun sa kharcha ginta hai", "which expenses come off the profit", "which expenses are counted in profit", "منافع میں کون سا خرچ", "मुनाफे में कौन सा खर्च")),
        Words("K909", listOf("stock ki maliyat", "stock ki qeemat", "stock value", "maal ki maliyat", "اسٹاک کی مالیت", "اسٹاک کی قیمت", "स्टॉक का मूल्य", "स्टॉक की कीमत")),
        Words("K910", listOf("stock ke din", "stock kitne din chalega", "maal kitne din chalega", "days of stock left", "how long the stock lasts", "اسٹاک کتنے دن چلے گا", "स्टॉक कितने दिन चलेगा"), cues = setOf(Cue.BUILT)),
        Words("K911", listOf("order ki miqdaar", "order ki miqdar", "order quantity", "reorder quantity", "suggested order", "آرڈر کی مقدار", "ऑर्डर की मात्रा")),
        Words("K912", listOf("cheque ki halat", "cheque ki halatein", "pending cheque", "due cheque", "cheque states", "cheque status", "چیک کی حالت", "ڈیو چیک", "चेक की हालत", "ड्यू चेक")),
        Words("K913", emptyList(), whole = listOf("cheque se baqaya kab badalta hai", "cheque clear hone par baqaya kab badalta hai", "cheque clear karne par kya hota hai", "cheque likhne se baqaya badalta hai", "when does a cheque change the balance", "what happens when a cheque is cleared", "چیک سے بقایا کب بدلتا ہے", "चेक से बकाया कब बदलता है")),
        Words("K914", listOf("qist plan", "plan ka hisaab", "instalment plan", "installment plan", "قسط پلان", "क़िस्त प्लान", "किस्त प्लान")),
        Words("K915", listOf("due plan", "due qist", "plan due", "plan that is due", "ڈیو پلان", "ڈیو قسط", "ड्यू प्लान", "ड्यू किस्त"), whole = listOf("plan kab due hota hai", "when is a plan due", "پلان کب ڈیو ہوتا ہے", "प्लान कब ड्यू होता है")),
        Words("K916", listOf("purana udhaar", "udhaar kitna purana hai", "old dues", "how old dues are", "پرانا ادھار", "ادھار کتنا پرانا ہے", "पुराना उधार"), cues = setOf(Cue.BUILT)),
        Words("K917", listOf("payment radar", "radar", "پیمنٹ ریڈار", "ریڈار", "पेमेंट रडार", "रडार")),
        Words("K918", listOf("der se dene wale", "late payers", "late payer", "late wale", "دیر سے دینے والے", "लेट देने वाले", "देर से देने वाले"), whole = listOf("late payer kaun ginta hai", "der se dene walon mein kaun ginta hai", "who is counted as a late payer")),
        Words("K919", listOf("udhaar mein ek shakhs ka hissa", "ek shakhs ka hissa", "sab se bare gahak ka hissa", "one party s share", "one customer s share", "ایک شخص کا حصہ", "एक व्यक्ति का हिस्सा")),
        Words("K920", listOf("galla", "galle ka hisaab", "galle ka cash", "cash in the drawer", "drawer", "galle mein kitna hona chahiye ye", "گلہ", "گلے کا حساب", "गल्ला", "गल्ले का हिसाब")),
        Words("K921", listOf("day close ka farq", "galla kam", "galla zyada", "drawer short", "drawer over", "day close difference", "ڈے کلوز کا فرق", "डे क्लोज का फर्क"), cues = setOf(Cue.BUILT, Cue.MEANS)),
        Words("K922", listOf("cashbook ka farq", "cashbook ka net", "cashbook net", "cashbook ka jor", "کیش بک کا فرق", "कैशबुक का फर्क")),
        Words("K923", listOf("supplier ko dena", "supplier ka baqaya", "suppliers ka baqaya", "supplier dues", "what i owe suppliers", "سپلائر کو دینا", "سپلائر کا بقایا", "सप्लायर को देना", "सप्लायर का बकाया")),
        Words("K924", listOf("order aur bill", "order aur supplier bill", "purchase order aur bill", "purchase order", "purchase order and a bill", "purchase order and bill", "order and a bill", "order and bill", "آرڈر اور بل", "پرچیز آرڈر", "ऑर्डर और बिल"), cues = setOf(Cue.DIFF, Cue.MEANS)),
        Words("K925", listOf("points ka hisaab", "points", "loyalty points", "پوائنٹس کا حساب", "پوائنٹس", "पॉइंट्स का हिसाब", "पॉइंट्स"), cues = setOf(Cue.BUILT)),
        Words("K926", listOf("wapsi ki raqam", "wapsi ka hisaab", "return ka hisaab", "return amount", "a return", "واپسی کی رقم", "واپسی کا حساب", "वापसी की रकम", "वापसी का हिसाब"), cues = setOf(Cue.BUILT)),
        Words("K927", listOf("mahine ki tankhwah", "tankhwah", "staff ki tankhwah", "salary", "a month s salary", "مہینے کی تنخواہ", "تنخواہ", "महीने की तनख्वाह", "तनख्वाह"), cues = setOf(Cue.BUILT)),
        Words("K928", listOf("agle tees din ka cash", "agle mahine ka cash andaza", "cash flow ka andaza", "cash flow outlook", "کیش فلو کا اندازہ", "कैश फ्लो का अंदाजा")),
        Words("K929", listOf("mahine ka muqabla", "pichhle mahine se muqabla", "is mahine ka pichhle mahine se muqabla", "month comparison", "مہینے کا مقابلہ", "महीने का मुकाबला")),
        Words("K930", emptyList(), whole = listOf("recycle bin ka hisaab kaise hota hai", "recycle bin ki entry total mein ginti hai", "recycle bin wali entry baqaye mein ginti hai", "kya recycle bin ki entry total mein ginti hai", "are recycle bin entries counted", "do recycle bin entries count in the total", "ری سائیکل بن کی انٹری ٹوٹل میں گنتی ہے")),
        Words("K931", listOf("bell", "ghanti", "the bell", "گھنٹی", "घंटी"), whole = listOf("ghanti kya batati hai", "bell kya batati hai", "what does the bell tell", "گھنٹی کیا بتاتی ہے", "घंटी क्या बताती है"), cues = setOf(Cue.BUILT)),
        Words("K932", listOf("andaza aur hisaab", "andaza aur asal", "andaza", "estimate and a recorded figure", "estimate and actual", "an estimate", "اندازہ اور حساب", "اندازہ", "अंदाज़ा और हिसाब", "अंदाजा"), cues = setOf(Cue.DIFF, Cue.MEANS))
    )

    /** The cards told beside each of these: the nearest of the app's own figures, at most three. */
    private val BESIDE: Map<String, List<String>> = mapOf(
        "K901" to listOf("K902", "K903", "K916"), "K902" to listOf("K901", "K903", "K923"), "K903" to listOf("K904", "K902", "K913"),
        "K904" to listOf("K903", "K913", "K930"), "K905" to listOf("K908", "K907", "K906"), "K906" to listOf("K905", "K907", "K908"),
        "K907" to listOf("K905", "K909", "K906"), "K908" to listOf("K905", "K927", "K922"), "K909" to listOf("K910", "K911", "K907"),
        "K910" to listOf("K911", "K909", "K932"), "K911" to listOf("K910", "K924", "K909"), "K912" to listOf("K913", "K928", "K931"),
        "K913" to listOf("K912", "K903", "K904"), "K914" to listOf("K915", "K903", "K928"), "K915" to listOf("K914", "K931", "K928"),
        "K916" to listOf("K918", "K917", "K919"), "K917" to listOf("K918", "K932", "K916"), "K918" to listOf("K917", "K916", "K919"),
        "K919" to listOf("K916", "K902", "K918"), "K920" to listOf("K921", "K922", "K928"), "K921" to listOf("K920", "K922"),
        "K922" to listOf("K920", "K908", "K921"), "K923" to listOf("K902", "K924", "K901"), "K924" to listOf("K911", "K923"),
        "K925" to listOf("K926", "K903"), "K926" to listOf("K908", "K925"), "K927" to listOf("K908", "K905"),
        "K928" to listOf("K932", "K920", "K912"), "K929" to listOf("K905", "K932"), "K930" to listOf("K901", "K904"),
        "K931" to listOf("K912", "K915", "K928"), "K932" to listOf("K910", "K917", "K928")
    )

    /** From a general word to how this app works it out: the first chip under the general card, so all nine languages reach these. */
    private val FROM_GENERAL: Map<String, String> = mapOf(
        "K101" to "K902", "K102" to "K923", "K103" to "K901", "K104" to "K919", "K112" to "K905", "K207" to "K906", "K208" to "K905",
        "K209" to "K909", "K301" to "K905", "K306" to "K928", "K401" to "K910", "K402" to "K911", "K502" to "K916", "K510" to "K912",
        "K511" to "K913", "K807" to "K926", "K808" to "K925"
    )

    /** The ids of the app's own cards to name under [id]'s card: first, or alone for a card of this module. */
    fun beside(id: String?): List<String> = BESIDE[id] ?: listOfNotNull(FROM_GENERAL[id])

    private class Phrase(val words: List<String>, val card: Words?, val cue: Cue?, val whole: Boolean)

    /** Every phrase as normalised words, longest first. */
    private val PHRASES: List<Phrase> by lazy {
        fun split(s: String) = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }
        val out = ArrayList<Phrase>()
        for (c in CARDS) {
            c.topics.forEach { out += Phrase(split(it), c, null, false) }
            c.whole.forEach { out += Phrase(split(it), c, null, true) }
        }
        for ((cue, list) in CUES) list.forEach { out += Phrase(split(it), null, cue, false) }
        out.filter { it.words.isNotEmpty() }.sortedByDescending { it.words.size }
    }

    /** More words than this is a sentence about something else. */
    private const val MAX_WORDS = 16

    /** The card [words] (normalised, the calling words gone) asks, or null. [little]: a word that asks nothing. */
    fun read(words: List<String>, isName: (String) -> Boolean, little: (String) -> Boolean): Hudhud.Ask.Knowledge? {
        if (words.isEmpty() || words.size > MAX_WORDS || words.any(isName)) return null
        val cards = LinkedHashSet<Words>()
        val cues = LinkedHashSet<Cue>()
        var whole = false
        var i = 0
        while (i < words.size) {
            val hit = PHRASES.firstOrNull { p -> i + p.words.size <= words.size && p.words.indices.all { words[i + it] == p.words[it] } }
            if (hit != null) {
                hit.card?.let { cards += it }
                hit.cue?.let { cues += it }
                whole = whole || hit.whole
                i += hit.words.size
            } else if (little(words[i])) i++
            else return null
        }
        val card = cards.singleOrNull() ?: return null
        if (!whole && (cues.isEmpty() || !card.cues.containsAll(cues))) return null
        return HudhudKnowledge.atom(card.id)?.let { Hudhud.Ask.Knowledge(it.kind, atom = it.id) }
    }
}
