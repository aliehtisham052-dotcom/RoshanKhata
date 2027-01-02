package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/** What a shop's own word stands for: a customer or supplier of the book, or one of its products. */
enum class AliasKind { PARTY, GOODS }

/**
 * One word (or a few) of the shop's own that the owner confirmed stands for one row of his book (plan section 15.5, 14 Dec 2026):
 * "Pappu" is the customer with id 7, "DAP wali bori" the product with id 12. It is kept by ID, never as free text.
 *
 * [said]: the words as a sentence is read ([Hudhud.norm]), single spaces between them — the only thing ever compared, and only whole.
 * [shown]: the words as he confirmed them, for his own list. [targetName]: the book's name of [targetId] when he confirmed; the
 * alias is used only while the book still writes that name ([AliasBook.stateOf]), so an id that came to mean somebody else (another
 * phone's book, a merge, a rename) can never be answered for. [confirmed]: false once it has to be asked again ([AliasBook.sweep]).
 */
data class Alias(
    val id: Long, val kind: AliasKind, val targetId: Long, val said: String, val shown: String, val targetName: String,
    val createdAt: Long, val confirmedAt: Long, val lastUsedAt: Long, val confirmed: Boolean = true
)

/**
 * The rules of the per-shop alias list (plan section 15.5), pure Kotlin like [HudhudNotebook] so the phone, the computer and a test
 * share them. The owner's binding decisions it holds:
 *  - learning happens ONLY from an explicit confirmation of the owner: nothing here adds an alias on its own, and nothing is learnt
 *    from what was merely said or tapped;
 *  - an alias unused for six months ([RECONFIRM_AFTER_DAYS]) asks for confirmation again before it is used (M1-04);
 *  - no model is trained or changed: an alias is a row of a list, read by plain rules;
 *  - the list only names WHO: it never holds an amount, a side or a sentence, and the engine never writes the ledger.
 *
 * Limits: at most [MAX_ALIASES] (the next is REFUSED, an old one is never dropped to make room), at most [MAX_WORDS] words and
 * [MAX_CHARS] characters, no digit (a figure is money, never a name), nothing [HudhudNotebook.refuses], never a single word of the
 * language ("bhai", "kal"), never the whole of a name the book already holds, and never a word that changes any reading of the
 * golden set ([HudhudAliasGate]). A damaged stored line is skipped, never an error.
 */
object AliasBook {

    const val MAX_ALIASES = 200
    const val MAX_WORDS = 4
    const val MAX_CHARS = 40
    /** M1-04: six months. 183 days, so a calendar half-year never falls short. */
    const val RECONFIRM_AFTER_DAYS = 183L
    private const val DAY_MS = 86_400_000L
    /** [touch] writes at most once in this long: a word said twenty times a day is one write. */
    private const val TOUCH_EVERY_MS = DAY_MS

    /** How an add ended. Only [Added] and [Reconfirmed] changed the list. */
    sealed class Result {
        data class Added(val alias: Alias) : Result()
        /** The same words already stood for the same row: confirmed again, its clock started again. */
        data class Reconfirmed(val alias: Alias) : Result()
        object Blank : Result()
        /** More than [MAX_CHARS] characters or [MAX_WORDS] words. */
        object TooLong : Result()
        /** A digit in it: a figure is never a name. */
        object HasDigits : Result()
        /** Looks like a PIN, password, OTP or card number ([HudhudNotebook.refuses]). */
        object Refused : Result()
        /** Already [MAX_ALIASES]. */
        object Full : Result()
        /** The same words already stand for another row ([other]); he removes that one first. */
        data class Clash(val other: Alias) : Result()
        /** The words are the whole of a name the book holds: the book's own name always wins, so there is nothing to learn. */
        object BookName : Result()
        /** One plain word of the language ("bhai", "ko", "kal"): never a name of its own. */
        object OrdinaryWord : Result()
        /** The row is not in the book given. */
        object NoTarget : Result()
        /** The golden set read differently with it ([HudhudAliasGate]): [changed] rows of [checked], the first of them [example]. */
        data class Harmful(val changed: Int, val checked: Int, val example: String) : Result()
        /** The device could not read or write its list; nothing changed. */
        object Failed : Result()
        /** No alias has that id. */
        object Missing : Result()
    }

    /** Whether an alias may be used now, and if not, why. */
    enum class State {
        ACTIVE,
        /** Not used (nor confirmed) for [RECONFIRM_AFTER_DAYS]: asked again first (M1-04). */
        UNUSED,
        /** The book no longer writes the row's name as it was confirmed: asked again first. */
        RENAMED,
        /** The row is no longer in the book: only removing it is offered. */
        GONE,
        /** Marked to be asked again ([sweep]) and not yet answered. */
        UNCONFIRMED
    }

    /** The words of [text] as a sentence is read, single spaces between: the form an alias is kept and compared in. */
    fun normalise(text: String): String = Hudhud.norm(text).split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    private fun lengthOf(text: String) = text.codePointCount(0, text.length)

    /**
     * BC-1061 (14 Dec 2026, the independent review's C1): words that are never a shop's own word for a man or a product, whatever the
     * golden set says of them. The golden gate only compares the sentences it holds, so a word none of them says passed it: "usko" (and
     * "اسکو") confirmed for a customer put him into "usko 500 diye", "easypaisa" into "easypaisa se 500 aaye", "bank" (in three scripts)
     * turned "bank mein kitna hai" into his balance, "kul udhaar" the whole shop's figure into his. Refused, in Roman Urdu, Urdu and
     * Hindi script and English: a phrase made only of the language's own words ([Hudhud.ordinaryWordOf], every word, not only a single
     * one), and any phrase holding a word that points (he, him, that one), a way of paying, a day, a weekday or a month, a number or a
     * measure. Asked when a word is kept ([add]), when it is confirmed again ([reconfirm]) and at every use ([HudhudAlias.resolve]), so
     * a list restored from a file or kept by an older build is held to it too.
     */
    fun plainWords(norm: String, own: Hudhud.Name? = null): Boolean {
        // A word of the row's own name is his to be called by, whatever else it means ("Ramzan" of Ramzan Ali, "Peer" of Peer Bakhsh).
        val all = norm.split(' ').filter { it.isNotEmpty() }
        if (all.isEmpty()) return true
        val ws = if (own == null) all else all.filter { !Hudhud.wholeWordOf(it, listOf(own)) }
        if (ws.isEmpty()) return false
        // His own name with the words a man is called by ("saleem bhai" of Saleem Raza, "rashid sahab"): his, not the language's.
        if (ws.size < all.size && ws.all { it in HudhudAlias.CALLED_BY }) return false
        if (ws.all { Hudhud.ordinaryWordOf(it) || it in HudhudAlias.CALLED_BY || it in PLAIN_TOO || it in NEVER }) return !framed(norm)
        // ... or a no, a verb of writing or of money, the book, a linking word ("saleem khate likho", "nahi saleem": BC-1063).
        return ws.any { w -> w in NEVER || w in HudhudAlias.NOT_A_CALL || (try { VoiceQuestion.datedOf(w) != null } catch (e: Exception) { true }) }
    }

    /**
     * D15-08 (the owner, 15 Dec 2026): a crop or the field ("fasal", "gandum", "کپاس", "धान") is never a customer's alias. A farmer is
     * called by his crop in passing ("fasal achi hui to 6000 de dega"), so the word would put him into every sentence about the crop.
     * Refused for a customer or supplier ([AliasKind.PARTY]) when the words beside his own name are crop words and the language's
     * own words only ("fasal", "kapas wala", "گندم والا"); a phrase with a word of its own ("kapas wala Bashir" of Bashir Ahmad is
     * his own name) is read as before. Asked where [plainWords] is: when a word is kept, confirmed again, offered and used.
     */
    fun cropWords(norm: String, own: Hudhud.Name? = null): Boolean {
        val all = norm.split(' ').filter { it.isNotEmpty() }
        val ws = if (own == null) all else all.filter { !Hudhud.wholeWordOf(it, listOf(own)) }
        if (ws.none { it in CROPS }) return false
        return ws.all { it in CROPS || Hudhud.ordinaryWordOf(it) || it in HudhudAlias.CALLED_BY || it in PLAIN_TOO || it in NEVER }
    }

    /**
     * The trade's crop words (D15-08), Roman Urdu, Urdu and Hindi script and English. Not the vegetables: "sabzi wala" is the man who
     * sells them, a nickname a shop keeps (HudhudAliasReviewTableTest).
     */
    private val CROPS: Set<String> by lazy {
        wordSet(listOf(
            "fasal", "fasl", "fasle", "faslen", "faslon", "fasalen", "crop", "crops", "harvest", "kheti", "khet", "khait", "gandum", "kanak",
            "wheat", "chawal", "chaawal", "dhan", "dhaan", "munji", "monji", "rice", "paddy", "makai", "makki", "maize", "corn", "kapas",
            "phutti", "cotton", "ganna", "ganne", "kamad", "sugarcane", "sarson", "mustard", "chana", "chane", "bajra", "jowar", "aloo",
            "alu", "potato", "chara", "bhoosa", "bhusa", "toori", "moong", "mash", "masoor",
            "فصل", "فصلیں", "فصلوں", "کھیتی", "کھیت", "گندم", "کنک", "چاول", "دھان", "مونجی", "مکئی", "کپاس", "پھٹی", "گنا", "گنے",
            "کماد", "سرسوں", "چنا", "چنے", "باجرہ", "جوار", "آلو", "چارہ", "بھوسہ", "توڑی", "مونگ", "ماش", "مسور",
            "फसल", "फ़सल", "फसलें", "फ़सलें", "खेती", "खेत", "गेहूं", "गेहूँ", "चावल", "धान", "मक्का", "मक्की", "कपास", "गन्ना", "गन्ने",
            "सरसों", "चना", "चने", "बाजरा", "ज्वार", "आलू", "चारा", "भूसा", "मूंग", "मसूर"
        ))
    }

    /**
     * BC-1063 (C3): a word of ANOTHER row's name inside the alias ("tahir bhai" kept for Kamran, "rashid" for Kamran while two Rashids
     * are in the book). A word the target's own name holds is his to be called by ("saleem" for Saleem Raza: the choice among the
     * Saleems, [HudhudAlias.Mode.CHOSEN]); a word only other rows hold would name them, and the alias could never be used.
     */
    fun namesAnother(norm: String, target: Hudhud.Name, all: List<Hudhud.Name>): Boolean =
        norm.split(' ').filter { it.isNotEmpty() }.any { w ->
            !Hudhud.wholeWordOf(w, listOf(target)) && Hudhud.wholeWordOf(w, all.filter { it.id != target.id || it.name != target.name })
        }

    /** Pointing, paying and time: a phrase that holds one of these is never kept. */
    /**
     * A phrase of two or more plain words that still reads, alone in an empty book, as a name nobody holds ("chhote wale", "the small
     * one": [HudhudAliasGate.means]) and holds no word that points, pays or tells time. One plain word alone is never kept.
     */
    private fun framed(norm: String): Boolean {
        val ws = norm.split(' ').filter { it.isNotEmpty() }
        // ... nor one that counts, measures, links or acts.
        if (ws.size < 2 || ws.any { it in NEVER || it in PLAIN_TOO || it in HudhudAlias.NOT_A_CALL }) return false
        return try { HudhudAliasGate.means(norm, AliasKind.PARTY) == null } catch (e: Exception) { false }
    }

    private val NEVER: Set<String> by lazy { wordSet(NEVER_POINT_PAY + NEVER_TIME) }

    /** What money is spent on, numbers and measures: plain words, refused when the phrase is nothing else ("ek hazar", "do bori"). */
    private val PLAIN_TOO: Set<String> by lazy { wordSet(PLAIN_SPENT_COUNTED) }

    private fun wordSet(l: List<String>): Set<String> = l.flatMap { normalise(it).split(' ') }.filter { it.isNotEmpty() }.toSet()

    private val NEVER_POINT_PAY: List<String> by lazy {
        listOf(
            // he, him, his, that one, this one, they — Roman Urdu, Urdu, Hindi, English
            "woh", "wo", "voh", "vo", "yeh", "ye", "yah", "us", "is", "un", "in", "usko", "usse", "usne", "uska", "uski", "uske", "use",
            "isko", "isse", "isne", "iska", "iski", "iske", "ise", "unko", "unse", "unka", "unki", "unke", "unhone", "unhon", "unhen", "inko",
            "inka", "inki", "inke", "inhone", "wohi", "wahi", "yehi", "yahi", "main", "mein", "mera", "meri", "mere", "mujhe", "mujhko",
            "hum", "ham", "hamara", "humara", "tum", "tumhara", "aap", "aapka", "apna", "apni", "apne", "khud", "kaun", "kon", "kis", "kisi",
            "koi", "sab", "sabko", "sabka", "saara", "sara", "saari", "sare", "saare", "poora", "pura", "poori", "puri", "poore", "kul", "tamam",
            "he", "him", "his", "she", "her", "they", "them", "their", "it", "this", "that", "these", "those", "i", "me", "my", "we", "our",
            "you", "your", "who", "whom", "whose", "all", "everyone", "everybody", "someone", "anyone", "nobody",
            "وہ", "یہ", "اس", "ان", "اسے", "انہیں", "اسکو", "اسکا", "اسکی", "اسکے", "اسنے", "انکو", "انکا", "انکی", "انکے", "انہوں", "وہی",
            "یہی", "میں", "میرا", "میری", "میرے", "مجھے", "ہم", "ہمارا", "تم", "آپ", "اپنا", "اپنی", "اپنے", "کون", "کس", "کسی", "کوئی", "سب",
            "سارا", "ساری", "سارے", "پورا", "پوری", "پورے", "کل", "تمام",
            "वह", "वो", "यह", "ये", "उस", "इस", "उन", "इन", "उसको", "उसे", "उसने", "उसका", "उसकी", "उसके", "उससे", "इसको", "इसे", "इसने",
            "इसका", "इसकी", "इसके", "उनको", "उन्हें", "उनका", "उनकी", "उनके", "उन्होंने", "वही", "यही", "मैं", "मेरा", "मेरी", "मेरे", "मुझे",
            "हम", "हमारा", "तुम", "आप", "अपना", "अपनी", "अपने", "कौन", "किस", "किसी", "कोई", "सब", "सारा", "सारी", "सारे", "पूरा", "पूरी", "पूरे",
            "कुल", "तमाम",
            // anybody: a man, a customer, people
            "aadmi", "admi", "banda", "bande", "bandi", "log", "shakhs", "insaan", "insan", "customer", "customers", "gahak", "gaahak",
            "grahak", "graahak", "party", "supplier", "person", "people", "guy", "آدمی", "بندہ", "بندے", "لوگ", "شخص", "گاہک", "کسٹمر", "پارٹی",
            "سپلائر", "आदमी", "बंदा", "बंदे", "लोग", "शख्स", "ग्राहक", "गाहक", "कस्टमर", "पार्टी", "सप्लायर",
            // a way of paying, the drawer, the bank
            "cash", "naqd", "naqad", "nakad", "nagad", "bank", "online", "cheque", "check", "chek", "wallet", "jazzcash", "jazz", "easypaisa",
            "easypesa", "raast", "rast", "card", "transfer", "account", "udhaar", "udhar", "qarz", "qarza", "karz", "karza", "loan", "advance",
            "discount", "balance", "baqi", "baqaya", "bill", "munafa", "nuqsan", "nuksan", "profit", "loss", "sale", "stock", "rate",
            "کیش", "نقد", "بینک", "آن لائن", "آنلائن", "چیک", "والٹ", "جاز کیش", "جازکیش", "ایزی پیسہ", "ایزیپیسہ", "راست", "کارڈ", "ٹرانسفر",
            "اکاؤنٹ", "ادھار", "قرض", "قرضہ", "ایڈوانس", "ڈسکاؤنٹ", "بیلنس", "باقی", "بقایا", "بل", "منافع", "نقصان", "سیل", "اسٹاک", "ریٹ",
            "कैश", "नकद", "नक़द", "नगद", "बैंक", "ऑनलाइन", "चेक", "वॉलेट", "जैज़कैश", "ईज़ीपैसा", "रास्त", "कार्ड", "ट्रांसफर", "अकाउंट", "उधार",
            "क़र्ज़", "कर्ज", "कर्ज़", "एडवांस", "डिस्काउंट", "बैलेंस", "बाकी", "बाक़ी", "बकाया", "बिल", "मुनाफा", "मुनाफ़ा", "नुकसान", "नुक़सान",
            "सेल", "स्टॉक", "रेट"
        )
    }

    private val PLAIN_SPENT_COUNTED: List<String> by lazy {
        listOf(
            // what money is spent on or called: a draft "dehari 800 di" has the word where a name would be
            "kiraya", "kiraye", "bhara", "bijli", "gas", "pani", "dehari", "dihari", "mazdoori", "tankhwah", "tankhah", "salary", "fees",
            "fee", "kharcha", "kharch", "kharche", "theka", "theke", "petrol", "diesel", "chai", "khana", "kameti", "committee", "zakat",
            "sadqa", "tax", "commission", "rent", "wages", "expense", "qist", "kist", "installment", "wasooli", "vasooli", "payment",
            // the home its spending is for ("ghar ka kharcha"): refused by the golden rows before BC-1061, held here since they no longer can
            "ghar", "گھر", "घर",
            "کرایہ", "کرائے", "بھاڑا", "بجلی", "گیس", "پانی", "دیہاڑی", "مزدوری", "تنخواہ", "فیس", "خرچہ", "خرچ", "ٹھیکہ", "پٹرول", "ڈیزل",
            "چائے", "کھانا", "کمیٹی", "زکوٰۃ", "زکوة", "صدقہ", "ٹیکس", "کمیشن", "قسط", "وصولی",
            "किराया", "किराये", "भाड़ा", "बिजली", "गैस", "पानी", "दिहाड़ी", "मजदूरी", "मज़दूरी", "तनख्वाह", "तनख़्वाह", "फीस", "फ़ीस", "खर्चा",
            "खर्च", "ठेका", "पेट्रोल", "डीजल", "डीज़ल", "चाय", "खाना", "कमेटी", "ज़कात", "सदका", "टैक्स", "कमीशन", "किस्त", "क़िस्त", "वसूली",
            // a number, a part, a measure
            "ek", "aik", "do", "teen", "char", "chaar", "panch", "paanch", "chhe", "cheh", "saat", "aath", "nau", "das", "gyarah", "barah",
            "bees", "tees", "chalis", "chalees", "pachas", "pachaas", "saath", "sattar", "assi", "nabbe", "sau", "so", "hazar", "hazaar",
            "lakh", "lac", "crore", "karor", "arab", "adha", "aadha", "adhi", "aadhi", "pauna", "paune", "pona", "pone", "sawa", "sava",
            "dedh", "derh", "dhai", "dhaai", "sadhe", "saadhe", "dugna", "dozen", "darjan", "darzan", "kilo", "kg", "gram", "man", "mann",
            "maund", "ser", "tola", "litre", "liter", "ml", "bori", "bora", "bag", "katta", "katte", "thaila", "thaile", "packet", "pack",
            "dabba", "dabbe", "peti", "carton", "piece", "pcs", "adad", "meter", "gaz", "foot", "feet", "inch", "acre", "kanal", "marla",
            "rupay", "rupaye", "rupees", "rupee", "rs", "paisa", "paise", "paisay", "raqam", "one", "two", "three", "four", "five", "six",
            "seven", "eight", "nine", "ten", "twenty", "thirty", "forty", "fifty", "hundred", "thousand", "million", "half", "quarter",
            "double", "ایک", "دو", "تین", "چار", "پانچ", "چھ", "سات", "آٹھ", "نو", "دس", "بیس", "تیس", "چالیس", "پچاس", "ساٹھ", "ستر", "اسی",
            "نوے", "سو", "ہزار", "لاکھ", "کروڑ", "ارب", "آدھا", "آدھی", "پونا", "پونے", "سوا", "ڈیڑھ", "ڈھائی", "ساڑھے", "درجن", "کلو", "گرام",
            "من", "سیر", "تولہ", "لیٹر", "بوری", "بورا", "کٹا", "تھیلا", "پیکٹ", "ڈبہ", "پیٹی", "عدد", "میٹر", "گز", "فٹ", "ایکڑ", "کنال", "مرلہ",
            "روپے", "روپیہ", "پیسہ", "پیسے", "رقم",
            "एक", "दो", "तीन", "चार", "पांच", "पाँच", "छह", "छः", "सात", "आठ", "नौ", "दस", "बीस", "तीस", "चालीस", "पचास", "साठ", "सत्तर",
            "अस्सी", "नब्बे", "सौ", "हजार", "हज़ार", "लाख", "करोड़", "अरब", "आधा", "आधी", "पौना", "पौने", "सवा", "डेढ़", "ढाई", "साढ़े", "दर्जन",
            "किलो", "ग्राम", "मन", "सेर", "तोला", "लीटर", "बोरी", "बोरा", "कट्टा", "थैला", "पैकेट", "डिब्बा", "पेटी", "अदद", "मीटर", "गज",
            "फुट", "एकड़", "कनाल", "मरला", "रुपये", "रुपए", "रुपया", "पैसा", "पैसे", "रकम", "रक़म"
        )
    }

    private val NEVER_TIME: List<String> by lazy {
        listOf(
            // a day, a weekday, a month, a span
            "aaj", "aj", "kal", "parson", "parso", "tarson", "tarsoon", "narson", "abhi", "ab", "subah", "dopahar", "dopehar", "shaam",
            "sham", "raat", "din", "hafta", "hafte", "mahina", "mahine", "maheena", "maheene", "saal", "sal", "baras", "pichla", "pichle",
            "pichli", "agla", "agle", "agli", "guzishta", "peer", "pir", "somwar", "mangal", "mangalwar", "budh", "budhwar", "jumerat",
            "jumeraat", "juma", "jumma", "hafta", "sanichar", "shanivar", "itwar", "itwaar", "ravivar", "today", "yesterday", "tomorrow",
            "day", "week", "month", "year", "morning", "evening", "night", "last", "next", "previous", "ago", "monday", "tuesday",
            "wednesday", "thursday", "friday", "saturday", "sunday", "mon", "tue", "wed", "thu", "fri", "sat", "sun", "january", "february",
            "march", "april", "may", "june", "july", "august", "september", "october", "november", "december", "jan", "feb", "mar", "apr",
            "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec", "ramzan", "ramadan", "eid", "muharram",
            "آج", "کل", "پرسوں", "ابھی", "اب", "صبح", "دوپہر", "شام", "رات", "دن", "ہفتہ", "ہفتے", "مہینہ", "مہینے", "سال", "پچھلا", "پچھلے",
            "پچھلی", "اگلا", "اگلے", "اگلی", "گزشتہ", "پیر", "منگل", "بدھ", "جمعرات", "جمعہ", "اتوار", "جنوری", "فروری", "مارچ", "اپریل", "مئی",
            "جون", "جولائی", "اگست", "ستمبر", "اکتوبر", "نومبر", "دسمبر", "رمضان", "عید",
            "आज", "कल", "परसों", "अभी", "अब", "सुबह", "दोपहर", "शाम", "रात", "दिन", "हफ्ता", "हफ़्ता", "हफ्ते", "हफ़्ते", "महीना", "महीने",
            "साल", "पिछला", "पिछले", "पिछली", "अगला", "अगले", "अगली", "सोमवार", "मंगलवार", "मंगल", "बुधवार", "बुध", "गुरुवार", "शुक्रवार",
            "शनिवार", "रविवार", "इतवार", "जनवरी", "फरवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर",
            "नवंबर", "दिसंबर", "रमज़ान", "ईद"
        )
    }

    /**
     * [list] with [said] standing for row [targetId] of [kind], or [list] unchanged and why not. [names] and [goods] are the open
     * book (the row's name is read from them, never from the caller). [gate] is the golden set ([HudhudAliasGate.check]); it reads
     * about two hundred sentences, so this is never called on a screen's own thread.
     */
    fun add(
        list: List<Alias>, kind: AliasKind, targetId: Long, said: String, now: Long,
        names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList(), staff: List<Hudhud.Name> = emptyList(),
        gate: (String, AliasKind) -> HudhudAliasGate.Verdict = { s, k -> HudhudAliasGate.check(s, k) }
    ): Pair<List<Alias>, Result> {
        val shown = HudhudNotebook.clean(said)
        val norm = normalise(shown)
        if (norm.isEmpty()) return list to Result.Blank
        val words = norm.split(' ')
        if (lengthOf(shown) > MAX_CHARS || words.size > MAX_WORDS) return list to Result.TooLong
        if (shown.any { it.isDigit() }) return list to Result.HasDigits
        if (HudhudNotebook.refuses(shown)) return list to Result.Refused
        val target = (if (kind == AliasKind.PARTY) names else goods).firstOrNull { it.id == targetId } ?: return list to Result.NoTarget
        if ((names + goods + staff).any { normalise(it.name) == norm }) return list to Result.BookName
        // BC-1061: the language's own words, a word that points, a way of paying, a day, a number or a measure — never a shop word.
        if (plainWords(norm, target)) return list to Result.OrdinaryWord
        // D15-08: a crop word is never a customer's.
        if (kind == AliasKind.PARTY && cropWords(norm, target)) return list to Result.OrdinaryWord
        // BC-1063: a word of another row's name would name that row.
        if (namesAnother(norm, target, names + goods + staff)) return list to Result.BookName
        // BC-1061: the word alone, in a book with nobody in it, must read as a name nobody holds (the row's own name words are his).
        framesSay(norm, target, kind)?.let { return list to it }
        val same = list.firstOrNull { it.said == norm }
        if (same != null && (same.kind != kind || same.targetId != targetId)) return list to Result.Clash(same)
        if (same == null && list.size >= MAX_ALIASES) return list to Result.Full
        val verdict = try { gate(norm, kind) } catch (e: Exception) { return list to Result.Failed }
        if (!verdict.safe) return list to Result.Harmful(verdict.changed, verdict.checked, verdict.example.orEmpty())
        if (same != null) {
            val again = same.copy(shown = shown, targetName = target.name, confirmedAt = now, lastUsedAt = now, confirmed = true)
            return list.map { if (it.id == same.id) again else it } to Result.Reconfirmed(again)
        }
        val id = maxOf((list.maxOfOrNull { it.id } ?: 0L) + 1L, now, 1L)
        val alias = Alias(id, kind, targetId, norm, shown, target.name, now, now, now, true)
        return (list + alias) to Result.Added(alias)
    }

    /**
     * Alias [id] confirmed again by the owner (M1-04's question answered yes): its clock starts again and the row's name is taken as
     * the book writes it now. [Result.NoTarget] when the row has left the book, [Result.BookName] when the book now holds its words.
     */
    fun reconfirm(
        list: List<Alias>, id: Long, now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList(),
        staff: List<Hudhud.Name> = emptyList()
    ): Pair<List<Alias>, Result> {
        val old = list.firstOrNull { it.id == id } ?: return list to Result.Missing
        val target = (if (old.kind == AliasKind.PARTY) names else goods).firstOrNull { it.id == old.targetId } ?: return list to Result.NoTarget
        if ((names + goods + staff).any { normalise(it.name) == old.said }) return list to Result.BookName
        // BC-1061, BC-1062: a word kept by an older build or brought back by a file is held to today's rules before it speaks again.
        if (plainWords(old.said, target)) return list to Result.OrdinaryWord
        if (old.kind == AliasKind.PARTY && cropWords(old.said, target)) return list to Result.OrdinaryWord
        if (namesAnother(old.said, target, names + goods + staff)) return list to Result.BookName
        framesSay(old.said, target, old.kind)?.let { return list to it }
        val again = old.copy(targetName = target.name, confirmedAt = now, lastUsedAt = now, confirmed = true)
        return list.map { if (it.id == id) again else it } to Result.Reconfirmed(again)
    }

    /**
     * The words of [norm] that are not [target]'s own name, read alone in an empty book ([HudhudAliasGate.means]): [Result.Harmful]
     * with the frame that read as something, [Result.Failed] when the reader failed, null when every frame asked whose.
     */
    private fun framesSay(norm: String, target: Hudhud.Name, kind: AliasKind): Result? {
        val ws = norm.split(' ').filter { it.isNotEmpty() }
        val others = ws.filter { !Hudhud.wholeWordOf(it, listOf(target)) }
        // Beside his own name, the words a man is called by say nothing of their own ("saleem bhai" of Saleem Raza).
        val foreign = (if (others.size < ws.size) others.filter { it !in HudhudAlias.CALLED_BY } else others).joinToString(" ")
        if (foreign.isEmpty()) return null
        val frame = try { HudhudAliasGate.means(foreign, kind) } catch (e: Exception) { return Result.Failed }
        return frame?.let { Result.Harmful(1, HudhudAliasGate.frames(foreign, kind).size, it) }
    }

    /** [list] without alias [id]. */
    fun delete(list: List<Alias>, id: Long): List<Alias> = list.filter { it.id != id }

    /** The owner's "clear all": nothing is kept. */
    fun clearAll(): List<Alias> = emptyList()

    /** [list] with alias [id] marked used at [now]; the same list when it was marked within a day (nothing to write). */
    fun touch(list: List<Alias>, id: Long, now: Long): List<Alias> {
        val a = list.firstOrNull { it.id == id } ?: return list
        if (now - a.lastUsedAt in 0 until TOUCH_EVERY_MS) return list
        if (now < a.lastUsedAt) return list
        return list.map { if (it.id == id) it.copy(lastUsedAt = now) else it }
    }

    /** Whether [a] may be used at [now] against the open book, and if not, why ([State]). */
    fun stateOf(a: Alias, now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList()): State {
        val target = (if (a.kind == AliasKind.PARTY) names else goods).firstOrNull { it.id == a.targetId } ?: return State.GONE
        if (!a.confirmed) return State.UNCONFIRMED
        if (normalise(target.name) != normalise(a.targetName)) return State.RENAMED
        val last = maxOf(a.lastUsedAt, a.confirmedAt)
        if (now - last >= RECONFIRM_AFTER_DAYS * DAY_MS) return State.UNUSED
        return State.ACTIVE
    }

    /** The aliases the engine may be given at [now] ([Hudhud.understand]'s `aliases`): the [State.ACTIVE] ones only. */
    fun usable(list: List<Alias>, now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList()): List<Alias> =
        list.filter { stateOf(it, now, names, goods) == State.ACTIVE }

    /** The aliases to ask the owner about again, each with why (never [State.ACTIVE]). */
    fun due(list: List<Alias>, now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList()): List<Pair<Alias, State>> =
        list.map { it to stateOf(it, now, names, goods) }.filter { it.second != State.ACTIVE }

    /**
     * [list] with every alias that is due marked unconfirmed, so that a clock set back, or the row's old name coming back, cannot
     * bring it into use without the owner's yes. The same list when nothing is newly due.
     */
    fun sweep(list: List<Alias>, now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList()): List<Alias> {
        var changed = false
        val out = list.map { a ->
            val s = stateOf(a, now, names, goods)
            if (a.confirmed && (s == State.UNUSED || s == State.RENAMED)) { changed = true; a.copy(confirmed = false) } else a
        }
        return if (changed) out else list
    }

    /** One line per alias: id|KIND|targetId|createdAt|confirmedAt|lastUsedAt|C or U|said|shown|targetName, the texts escaped. */
    fun encode(list: List<Alias>): String = list.joinToString("\n") { a ->
        listOf(
            a.id.toString(), a.kind.name, a.targetId.toString(), a.createdAt.toString(), a.confirmedAt.toString(),
            a.lastUsedAt.toString(), if (a.confirmed) "C" else "U", escape(a.said), escape(a.shown), escape(a.targetName)
        ).joinToString("|")
    }

    /**
     * The aliases of [text]. A malformed line, a repeated id, repeated words, or words the rules would refuse today (blank, too long,
     * a digit, a secret, not in the kept form) is skipped; at most [MAX_ALIASES] are kept (the first ones). Never throws. The golden
     * set is NOT run here (a restore must not take minutes): what comes in from a copy was confirmed and gated when it was made, and
     * is still held to the book's names at every use ([stateOf], [HudhudAlias.resolve]).
     */
    fun decode(text: String): List<Alias> {
        val out = ArrayList<Alias>()
        val ids = HashSet<Long>()
        val saids = HashSet<String>()
        try {
            for (raw in text.split('\n')) {
                if (out.size >= MAX_ALIASES) break
                val p = raw.removeSuffix("\r").split('|')
                if (p.size != 10) continue
                val id = p[0].trim().toLongOrNull() ?: continue
                val kind = AliasKind.values().firstOrNull { it.name == p[1].trim() } ?: continue
                val target = p[2].trim().toLongOrNull() ?: continue
                val created = p[3].trim().toLongOrNull() ?: continue
                val confirmedAt = p[4].trim().toLongOrNull() ?: continue
                val used = p[5].trim().toLongOrNull() ?: continue
                val confirmed = when (p[6].trim()) { "C" -> true; "U" -> false; else -> continue }
                val said = unescape(p[7]) ?: continue
                val shown = unescape(p[8]) ?: continue
                val name = unescape(p[9]) ?: continue
                if (id <= 0L || target <= 0L || created < 0L || confirmedAt < 0L || used < 0L) continue
                if (said.isBlank() || said != normalise(said) || said.split(' ').size > MAX_WORDS) continue
                if (lengthOf(shown) > MAX_CHARS || lengthOf(said) > MAX_CHARS * 2 || lengthOf(name) > 300) continue
                if (said.any { it.isDigit() } || HudhudNotebook.refuses(shown) || HudhudNotebook.refuses(name)) continue
                if (!ids.add(id) || !saids.add(said)) continue
                out.add(Alias(id, kind, target, said, shown, name, created, confirmedAt, used, confirmed))
            }
        } catch (e: Exception) {
            // A damaged list gives what was read before the damage, never an error.
        }
        return out
    }

    private fun escape(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (c in s) when (c) {
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            '|' -> sb.append("\\p")
            else -> sb.append(c)
        }
        return sb.toString()
    }

    private fun unescape(s: String): String? {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '|' || c == '\n' || c == '\r') return null
            if (c != '\\') { sb.append(c); i++; continue }
            if (i + 1 >= s.length) return null
            when (s[i + 1]) {
                '\\' -> sb.append('\\')
                'n' -> sb.append('\n')
                'r' -> sb.append('\r')
                't' -> sb.append('\t')
                'p' -> sb.append('|')
                else -> return null
            }
            i += 2
        }
        return sb.toString()
    }
}

/**
 * Where a device keeps one shop's alias list: one text ([AliasBook.encode]'s form). The phone's is SharedPreferences
 * (app/.../data/AliasPrefs.kt), the computer's a file (desktopMain FileAliasStorage); a test keeps it in memory.
 */
interface AliasStorage {
    /** The stored text; empty when there is none. May throw: [AliasStore] catches. */
    fun read(): String
    /** Replaces the stored text. May throw: [AliasStore] catches. */
    fun write(text: String)
}

/**
 * One shop's alias list over its [storage] (the pattern of the phone's NotebookStore): every change is read, changed by
 * [AliasBook]'s rules, written back, under one lock ([lock]: shared by every store of one device); every failure is caught — the list must never crash the app. Nothing here
 * adds an alias on its own: [confirm] runs only from the owner's tap on the offer or on the list's screen.
 */
class AliasStore(private val storage: AliasStorage, private val lock: Any = Any()) {

    private fun load(): List<Alias> = AliasBook.decode(storage.read())

    /** Every alias kept, in the order confirmed; empty when nothing can be read. */
    fun all(): List<Alias> = synchronized(lock) { try { load() } catch (e: Exception) { emptyList() } }

    /**
     * The aliases [Hudhud.understand] may be given now. Those newly due (six months unused, the row renamed) are marked first
     * ([AliasBook.sweep]), so they stay out until the owner answers.
     */
    fun usable(now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList()): List<Alias> = synchronized(lock) {
        try {
            val list = load()
            val swept = AliasBook.sweep(list, now, names, goods)
            if (swept !== list) storage.write(AliasBook.encode(swept))
            AliasBook.usable(swept, now, names, goods)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** The aliases to ask the owner about again, with why. */
    fun due(now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList()): List<Pair<Alias, AliasBook.State>> =
        synchronized(lock) { try { AliasBook.due(load(), now, names, goods) } catch (e: Exception) { emptyList() } }

    /**
     * The owner said yes to "[said] = this row": kept, or why not. Reads the golden set ([gate]: the full set unless the caller
     * names [HudhudAliasGate.quick]): never on a screen's own thread.
     *
     * The golden set takes seconds, so it is read OUTSIDE the lock (14 Dec 2026, wiring P155-1): a question asked meanwhile reads
     * the list at once instead of waiting for it. The list's own rules are asked first under the lock with the gate's yes assumed
     * (an everyday word, a book name, a full list is refused without reading the set at all); then the set is read; then the
     * whole add runs again under the lock on the list as it is by then, with that verdict (the gate depends only on the words and
     * the kind, never on the list).
     */
    fun confirm(
        kind: AliasKind, targetId: Long, said: String, now: Long,
        names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList(), staff: List<Hudhud.Name> = emptyList(),
        gate: (String, AliasKind) -> HudhudAliasGate.Verdict = { s, k -> HudhudAliasGate.check(s, k) }
    ): AliasBook.Result {
        val assumed = HudhudAliasGate.Verdict(true, 0, 0, null)
        val first = synchronized(lock) {
            try { AliasBook.add(load(), kind, targetId, said, now, names, goods, staff) { _, _ -> assumed }.second } catch (e: Exception) { AliasBook.Result.Failed }
        }
        if (first !is AliasBook.Result.Added && first !is AliasBook.Result.Reconfirmed) return first
        val verdict = try { gate(AliasBook.normalise(HudhudNotebook.clean(said)), kind) } catch (e: Exception) { return AliasBook.Result.Failed }
        return change { AliasBook.add(it, kind, targetId, said, now, names, goods, staff) { _, _ -> verdict } }
    }

    /** The owner said yes again to alias [id] (M1-04). */
    fun reconfirm(
        id: Long, now: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name> = emptyList(), staff: List<Hudhud.Name> = emptyList()
    ): AliasBook.Result = change { AliasBook.reconfirm(it, id, now, names, goods, staff) }

    /** Alias [id] answered a question just now ([HudhudAlias.used]); written at most once a day. */
    fun touch(id: Long, now: Long): Boolean = synchronized(lock) {
        try {
            val list = load()
            val next = AliasBook.touch(list, id, now)
            if (next !== list) storage.write(AliasBook.encode(next))
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Removes alias [id]; true when it was there and is gone. */
    fun delete(id: Long): Boolean = synchronized(lock) {
        try {
            val list = load()
            if (list.none { it.id == id }) return@synchronized false
            storage.write(AliasBook.encode(AliasBook.delete(list, id)))
            true
        } catch (e: Exception) {
            false
        }
    }

    /** The owner's "clear all": true when nothing is kept any more. */
    fun clearAll(): Boolean = synchronized(lock) {
        try {
            storage.write(AliasBook.encode(AliasBook.clearAll()))
            true
        } catch (e: Exception) {
            false
        }
    }

    /** The list as a backup carries it; null when it cannot be read (the backup then carries none). */
    fun backupText(): String? = synchronized(lock) { try { AliasBook.encode(load()) } catch (e: Exception) { null } }

    /**
     * The list replaced by a backup's ([text], checked again by [AliasBook.decode]). BC-1062 (14 Dec 2026, the review's C2): every
     * word comes back NOT confirmed. A file is text anybody can edit, and a copy made by an older build was kept under older rules;
     * [AliasBook.decode] checks only the form. A restored word therefore names nobody until the owner is asked "X = this man, still?"
     * and says yes ([HudhudAliasRead.askAgain], [reconfirm], which holds it to today's rules).
     */
    fun restoreFrom(text: String): Boolean = synchronized(lock) {
        try {
            storage.write(AliasBook.encode(AliasBook.decode(text).map { it.copy(confirmed = false) }))
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Every kept word marked to be asked again (BC-1062): the book under the list was replaced by a file that carried no list of its
     * own (an older copy, a helper's, the computer's), so the ids the words were confirmed for may now be other rows.
     */
    fun unconfirmAll(): Boolean = synchronized(lock) {
        try {
            val list = load()
            if (list.any { it.confirmed }) storage.write(AliasBook.encode(list.map { it.copy(confirmed = false) }))
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun change(step: (List<Alias>) -> Pair<List<Alias>, AliasBook.Result>): AliasBook.Result = synchronized(lock) {
        try {
            val (list, result) = step(load())
            if (result !is AliasBook.Result.Added && result !is AliasBook.Result.Reconfirmed) return@synchronized result
            storage.write(AliasBook.encode(list))
            result
        } catch (e: Exception) {
            AliasBook.Result.Failed
        }
    }
}

/**
 * How the engine uses a confirmed alias (plan section 15.5). The sentence is read as it always was first; then at most ONE alias,
 * found as an exact run of whole words, may say who was meant. The rules, each held by HudhudAliasTest:
 *  1. Exact only: the said words equal the alias's words, whole and in order ([Hudhud.norm]); never a near spelling, a part of a
 *     word, a fold or another script's letters.
 *  2. Never in a kind that may not open a name (a meaning, business knowledge, talk, off the book, what he can do, about himself),
 *     nor in a sentence asked back for its kind or past the length guard: the plain reading stands.
 *  3. The book wins. Words that are the whole of a book name are that name. Words the book does not hold at all are read as if he
 *     had said the row's own name ([Mode.NAMED]). Words several men of the book share ("Saleem" with a Saleem Raza and a Saleem
 *     Butt) only choose among the men the engine itself found, and only the confirmed one ([Mode.CHOSEN]) — never a man the
 *     reading did not already hold. Anything else: the plain reading.
 *  4. Who, never how much: the entries the aliased reading drafts must be the plain reading's entries exactly (amount, way, day,
 *     goods) with only the man filled in; if anything else of the money differs, the plain reading stands. An alias alone never
 *     makes a draft.
 *  5. The row must be in the book given, under the name it was confirmed with.
 * Two different aliases in one sentence, or one said twice, are not resolved (the plain reading stands): one question, one word.
 */
object HudhudAlias {

    enum class Mode { NAMED, CHOSEN }

    /** A sentence an alias resolved: the reading, its kind decision, the alias, how, and the sentence as it was read. */
    class Resolved(val ask: Hudhud.Ask, val kind: HudhudKind.KindDecision, val alias: Alias, val mode: Mode, val readAs: String)

    private class Match(val alias: Alias, val from: Int, val size: Int)

    private val BLOCKING = setOf(HudhudKind.Reason.A_MIXED, HudhudKind.Reason.A_GATE_ERROR, HudhudKind.Reason.A_TOO_LONG, HudhudKind.Reason.A_CAP_VIOLATION)

    private fun mayName(kd: HudhudKind.KindDecision): Boolean = kd.data && kd.reasonCode !in BLOCKING

    /** The alias [heard] is resolved by, and how (for the screen: whose name to show as "taken as", which alias to [AliasStore.touch]). */
    fun used(
        heard: String, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?, goods: List<Hudhud.Name>,
        before: Hudhud.Ask?, staff: List<Hudhud.Name>, aliases: List<Alias>
    ): Resolved? {
        if (aliases.isEmpty() || matchOf(heard, aliases) == null) return null
        val plain = Hudhud.gated(heard, names, topics, language, goods, before, staff)
        return resolve(heard, names, goods, staff, aliases, plain) { s -> Hudhud.gated(s, names, topics, language, goods, before, staff) }
    }

    /** Whether one of [aliases] is said in [heard] as an exact run of whole words (the cheap look before any second reading). */
    fun said(heard: String, aliases: List<Alias>): Boolean = matchOf(heard, aliases) != null

    private val SPACES = Regex("\\s+")

    private fun tokens(heard: String): List<String> = heard.trim().split(SPACES).filter { it.isNotEmpty() }

    /** The one alias said in [heard], or null: none, or more than one place (the longest of overlapping ones counts as one). */
    private fun matchOf(heard: String, aliases: List<Alias>): Match? {
        if (aliases.isEmpty()) return null
        val nt = tokens(heard).map { Hudhud.norm(it) }
        val found = ArrayList<Match>()
        for (a in aliases) {
            if (!a.confirmed) continue
            val w = a.said.split(' ').filter { it.isNotEmpty() }
            if (w.isEmpty() || w.size > nt.size) continue
            for (i in 0..nt.size - w.size) if (w.indices.all { nt[i + it] == w[it] }) found.add(Match(a, i, w.size))
        }
        if (found.isEmpty()) return null
        val longest = found.maxByOrNull { it.size } ?: return null
        // Every other match must lie inside the longest ("dap" inside "dap wali bori"); else two words were said: not resolved.
        if (found.any { it !== longest && !(it.from >= longest.from && it.from + it.size <= longest.from + longest.size) }) return null
        if (found.count { it.size == longest.size } > 1) return null
        return longest
    }

    /**
     * [plain] (the reading of [heard] with no alias) resolved by one of [aliases], or null when none may speak (the caller keeps
     * [plain]). [read] reads another sentence exactly as [plain] was read.
     */
    internal fun resolve(
        heard: String, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>, aliases: List<Alias>,
        plain: Pair<Hudhud.Ask, HudhudKind.KindDecision>, read: (String) -> Pair<Hudhud.Ask, HudhudKind.KindDecision>
    ): Resolved? {
        val m = matchOf(heard, aliases) ?: return null
        // Rule 2: the kind was decided on the sentence he said.
        if (!mayName(plain.second)) return null
        val a = m.alias
        // BC-1061: a word that could never be kept today (a list from a file, an older build) names nobody.
        val own = if (a.kind == AliasKind.PARTY) names else goods
        // Rule 5.
        val target = own.firstOrNull { it.id == a.targetId } ?: return null
        // BC-1061: a word that could never be kept today (a list from a file, an older build) names nobody.
        if (AliasBook.plainWords(a.said, target)) return null
        if (a.kind == AliasKind.PARTY && AliasBook.cropWords(a.said, target)) return null
        if (AliasBook.normalise(target.name) != AliasBook.normalise(a.targetName)) return null
        val canon = AliasBook.normalise(target.name).split(' ').filter { it.isNotEmpty() }
        if (canon.isEmpty() || canon.any { w -> w.any { it.isDigit() } }) return null
        val raw = tokens(heard)
        val nt = raw.map { Hudhud.norm(it) }
        val span = nt.subList(m.from, m.from + m.size)
        val all = names + goods + staff
        // Rule 3: the whole of a book name is that name.
        if (all.any { AliasBook.normalise(it.name) == a.said }) return null
        // A book name's word right beside it ("Pappu Butt", "Saleem Raza") is a name said in full: the book reads it.
        val sameKind = if (a.kind == AliasKind.PARTY) names + staff else goods
        val beside = listOfNotNull(nt.getOrNull(m.from - 1), nt.getOrNull(m.from + m.size)).filter { it.isNotEmpty() }
        if (beside.any { Hudhud.wholeWordOf(it, sameKind) }) return null
        val touches = span.any { Hudhud.wholeWordOf(it, all) }
        val made: Hudhud.Ask
        val kind: HudhudKind.KindDecision
        val mode: Mode
        val readAs: String
        if (!touches) {
            // BC-1061 (the review's C1): only where the plain reading asked "whose?" (or "which product?"). A reading that already
            // answers — the shop's total, the drawer, a count, a list, another man's balance — is never replaced by a word.
            if (!asksWhich(plain.first, a.kind, span, nt.getOrNull(m.from + m.size) in OF)) return null
            // A word beside it that the language does not know is more of a name ("kala seth" where only "seth" was confirmed):
            // somebody else may be meant, and the question "whose?" stands.
            if (beside.any { w -> w.any { it.isLetter() } && w !in CALLED_BY && !Hudhud.ordinaryWordOf(w) }) return null
            // The book does not hold these words: read as if he had said the row's own name.
            val tail = raw[m.from + m.size - 1].takeLastWhile { !it.isLetterOrDigit() && !isMark(it) }
            readAs = (raw.subList(0, m.from) + listOf(target.name.trim() + tail) + raw.subList(m.from + m.size, raw.size)).joinToString(" ")
            val (r, kd) = read(readAs)
            if (!mayName(kd)) return null
            val ids = if (a.kind == AliasKind.PARTY) people(r) else goodsIn(r)
            if (a.targetId !in ids) return null
            val holders = own.filter { nm -> canon.all { Hudhud.wholeWordOf(it, listOf(nm)) } }.map { it.id }.toSet()
            made = narrow(r, a.targetId, holders, a.kind)
            kind = kd
            mode = Mode.NAMED
        } else {
            // Words the book holds: only a choice among the men the engine itself found, and only a customer's.
            if (a.kind != AliasKind.PARTY) return null
            if (span.any { Hudhud.wholeWordOf(it, goods + staff) }) return null
            val holders = names.filter { nm -> span.all { Hudhud.wholeWordOf(it, listOf(nm)) } }
            if (holders.size < 2 || holders.none { it.id == a.targetId }) return null
            // A man whose whole name is these words is the man said (two of them: the engine's own question stands).
            if (holders.any { AliasBook.normalise(it.name).split(' ').size <= span.size }) return null
            readAs = heard
            made = narrow(plain.first, a.targetId, holders.map { it.id }.toSet(), AliasKind.PARTY)
            kind = plain.second
            mode = Mode.CHOSEN
        }
        if (made == plain.first) return null
        // Rule 4: who, never how much.
        if (money(made) != money(plain.first)) return null
        return Resolved(made, kind, a, mode, readAs)
    }

    /**
     * BC-1061: whether the plain reading [p] is still waiting for a row to be named — the only place an alias the book does not hold
     * may speak ([Mode.NAMED]). "Pappu ka balance" asks whose ([Hudhud.Ask.NeedName]); "Pappu ko 500 diye" is a draft with nobody in
     * it, whose name words are the alias (and the words one calls a man by: "Pappu bhai"); "Pappu kab dega" a promise of nobody.
     * Not waiting: "kul udhaar kitna hai" (the shop's figure), "bank mein kitna hai" (the drawer), "peer ko Tahir ne kitna diya"
     * (Tahir's), "khad ka stock" (which product?) — there the word, even confirmed, stays a word.
     */
    internal fun asksWhich(p: Hudhud.Ask, kind: AliasKind, span: List<String>, owned: Boolean): Boolean = when (p) {
        is Hudhud.Ask.Guessed -> asksWhich(p.ask, kind, span, owned)
        is Hudhud.Ask.Now -> asksWhich(p.ask, kind, span, owned)
        is Hudhud.Ask.DidYouMean ->
            (p.unsure == Hudhud.Unsure.SIDE || p.unsure == Hudhud.Unsure.AMOUNT) && p.options.isNotEmpty() && p.options.all { asksWhich(it, kind, span, owned) }
        is Hudhud.Ask.Entries -> kind == AliasKind.PARTY && p.entries.isNotEmpty() && p.entries.all { asksWhich(it, kind, span, owned) }
        // A draft with nobody in it, whose name words hold the alias: it is still asking whose (the money is held as said, rule 4).
        is Hudhud.Ask.Entry -> kind == AliasKind.PARTY && p.ids.isEmpty() && p.nameWords.map { Hudhud.norm(it) }.containsAll(span)
        // "<word> ka khata dikhao", "<word> ka balance": a name the reader did not know falls to the whole book (a product's to the
        // shelf) — only straight before "ka/ki/ke", where a name stands; "poora hisab", "bank wala hisab" are not that.
        is Hudhud.Ask.Status -> owned && p.cheques == null &&
            (if (kind == AliasKind.PARTY) p.of == Hudhud.StatusOf.BOOK else p.of == Hudhud.StatusOf.LOW_STOCK)
        is Hudhud.Ask.NeedName -> kind == AliasKind.PARTY
        // "<word> kaun hai": a name the reader did not know was taken for "who are you".
        is Hudhud.Ask.Chat -> kind == AliasKind.PARTY && p.talk == Hudhud.Talk.WHO_ARE_YOU && !p.salaam
        is Hudhud.Ask.WhenPays -> kind == AliasKind.PARTY && p.ids.isEmpty()
        is Hudhud.Ask.NeedGoods -> kind == AliasKind.GOODS
        is Hudhud.Ask.Goods -> kind == AliasKind.GOODS && p.ids.isEmpty()
        // A product's word the book does not hold is not understood at all ("sunehri bori ka rate"): nothing is answered yet.
        Hudhud.Ask.Unknown -> kind == AliasKind.GOODS
        else -> false
    }

    /** "Of": the word after a name in "X ka balance", in three scripts. */
    internal val OF: Set<String> by lazy { listOf("ka", "ki", "ke", "کا", "کی", "کے", "का", "की", "के").map { Hudhud.norm(it) }.toSet() }

    /** Words a man is called by beside his name or his alias ("Pappu bhai", "Pappu sahab"): they say nothing of their own in a draft. */
    internal val CALLED_BY: Set<String> by lazy {
        listOf(
            "bhai", "bhaijan", "bhaijaan", "bhaiya", "bhayya", "sahab", "sahib", "saab", "sb", "ji", "jee", "janab", "sir", "mian", "miyan",
            "بھائی", "صاحب", "جی", "جناب", "میاں", "भाई", "साहब", "साहिब", "जी", "जनाब", "मियां"
        ).map { Hudhud.norm(it) }.toSet()
    }

    private fun isMark(c: Char): Boolean {
        val t = Character.getType(c)
        return t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt()
    }

    /** Every customer or supplier a reading names, however deep. */
    private fun people(a: Hudhud.Ask): Set<Long> = when (a) {
        is Hudhud.Ask.Entries -> a.entries.flatMap { it.ids }.toSet()
        is Hudhud.Ask.DidYouMean -> a.options.flatMap { people(it) }.toSet() + a.men
        is Hudhud.Ask.Both -> people(a.first) + people(a.second)
        is Hudhud.Ask.Compare -> people(a.first) + people(a.second)
        is Hudhud.Ask.Guessed -> people(a.ask)
        is Hudhud.Ask.Now -> people(a.ask)
        else -> HudhudDialogue.peopleOf(a).orEmpty().toSet()
    }

    /** Every product a reading names, however deep. */
    private fun goodsIn(a: Hudhud.Ask): Set<Long> = when (a) {
        is Hudhud.Ask.DidYouMean -> a.options.flatMap { goodsIn(it) }.toSet()
        is Hudhud.Ask.Both -> goodsIn(a.first) + goodsIn(a.second)
        is Hudhud.Ask.Compare -> goodsIn(a.first) + goodsIn(a.second)
        is Hudhud.Ask.Guessed -> goodsIn(a.ask)
        is Hudhud.Ask.Now -> goodsIn(a.ask)
        else -> HudhudDialogue.goodsOf(a).orEmpty().toSet()
    }

    /** [ids] as the alias leaves them: the one row, when they are a choice among [holders] that holds it; else as they were. */
    private fun one(ids: List<Long>, id: Long, holders: Set<Long>): List<Long> =
        if (ids.distinct().size >= 2 && id in ids && ids.all { it in holders }) listOf(id) else ids

    /**
     * [a] with a choice among [holders] (the rows the said words could be) answered by [id]. Only a list that IS such a choice is
     * touched: two men named apart, or a man the words do not fit, stay as read. A "which man?" question ([Hudhud.Unsure.PERSON])
     * whose men are that choice is answered by the confirmed man's own option.
     */
    private fun narrow(a: Hudhud.Ask, id: Long, holders: Set<Long>, kind: AliasKind): Hudhud.Ask {
        fun n(x: Hudhud.Ask): Hudhud.Ask = narrow(x, id, holders, kind)
        if (kind == AliasKind.GOODS) return when (a) {
            is Hudhud.Ask.Goods -> a.copy(ids = one(a.ids, id, holders))
            is Hudhud.Ask.Took -> a.copy(goods = one(a.goods, id, holders))
            is Hudhud.Ask.Guessed -> Hudhud.Ask.Guessed(n(a.ask))
            is Hudhud.Ask.Now -> Hudhud.Ask.Now(n(a.ask))
            else -> a
        }
        return when (a) {
            is Hudhud.Ask.Parties -> Hudhud.Ask.Parties(one(a.ids, id, holders))
            is Hudhud.Ask.Person -> a.copy(ids = one(a.ids, id, holders))
            is Hudhud.Ask.WhenPays -> a.copy(ids = one(a.ids, id, holders))
            is Hudhud.Ask.Moved -> a.copy(ids = one(a.ids, id, holders))
            is Hudhud.Ask.Entry -> a.copy(ids = one(a.ids, id, holders))
            is Hudhud.Ask.Entries -> a.copy(entries = a.entries.map { it.copy(ids = one(it.ids, id, holders)) })
            is Hudhud.Ask.Guessed -> Hudhud.Ask.Guessed(n(a.ask))
            is Hudhud.Ask.Now -> Hudhud.Ask.Now(n(a.ask))
            is Hudhud.Ask.DidYouMean -> when (a.unsure) {
                Hudhud.Unsure.PERSON -> {
                    val at = a.men.indexOf(id)
                    if (at >= 0 && at < a.options.size && a.men.distinct().size >= 2 && a.men.all { it in holders }) a.options[at] else a
                }
                Hudhud.Unsure.SIDE, Hudhud.Unsure.AMOUNT -> a.copy(options = a.options.map { n(it) })
                else -> a
            }
            else -> a
        }
    }

    /** The money a reading drafts, with nobody in it: each entry's amount, way, day, goods and rate, as a set. */
    private fun money(a: Hudhud.Ask): Set<String> = when (a) {
        is Hudhud.Ask.Entry -> setOf("${a.amount}|${a.isGiven}|${a.day}|${a.goods}|${a.rate}|${a.suppliers}")
        is Hudhud.Ask.Entries -> a.entries.flatMap { money(it) }.toSet()
        is Hudhud.Ask.DidYouMean -> a.options.flatMap { money(it) }.toSet()
        is Hudhud.Ask.Both -> money(a.first) + money(a.second)
        is Hudhud.Ask.Guessed -> money(a.ask)
        is Hudhud.Ask.Now -> money(a.ask)
        else -> emptySet()
    }

    /**
     * The offer after a "which man?" tap (plan section 15.5, item 4): the owner was asked which of several men a word meant
     * ([question], [Hudhud.Unsure.PERSON]) and tapped [chosen]. The words he had said for the man and the man, to be offered as
     * "remember: 'X' = name?" — or null when there is nothing safe to remember: the words are not known, are the whole of a book
     * name, are one plain word of the language, are already kept, the list is full, or a helper's phone. NOTHING is learnt here: the
     * alias exists only after he taps yes and [AliasStore.confirm] (with the golden set) accepts it.
     */
    fun offerAfterTap(
        question: Hudhud.Ask, chosen: Long, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>,
        kept: List<Alias>
    ): Offer? {
        val q = question as? Hudhud.Ask.DidYouMean ?: return null
        if (q.unsure != Hudhud.Unsure.PERSON || chosen !in q.men || q.men.distinct().size < 2) return null
        val target = names.firstOrNull { it.id == chosen } ?: return null
        val heardWords = saidFor(q.options.getOrNull(q.men.indexOf(chosen)) ?: return null) ?: return null
        // BC-1063 (the review's C3): the entry's name words also hold what was said AROUND the name — the "nahi" of a correction
        // ("nahi, Saleem ne 300 diye" offered "nahi saleem"), the command and its book ("Saleem ke khate mein 700 likho" offered
        // "saleem khate likho"). Only the words that could call a man are offered: not a no, a verb, the book, the language's own words.
        val w = AliasBook.normalise(heardWords.joinToString(" ")).split(' ')
            .filter { it.isNotEmpty() && (Hudhud.wholeWordOf(it, listOf(target)) || (it !in NOT_A_CALL && !Hudhud.ordinaryWordOf(it))) }
        val said = w.joinToString(" ")
        if (w.isEmpty() || w.size > AliasBook.MAX_WORDS || said.length > AliasBook.MAX_CHARS || said.any { it.isDigit() }) return null
        if ((names + goods + staff).any { AliasBook.normalise(it.name) == said }) return null
        if (AliasBook.plainWords(said, target)) return null
        if (AliasBook.cropWords(said, target)) return null
        if (AliasBook.namesAnother(said, target, names + goods + staff)) return null
        if (kept.any { it.said == said }) return null
        if (kept.size >= AliasBook.MAX_ALIASES) return null
        return Offer(said, AliasKind.PARTY, chosen, target.name)
    }

    /** A no, a verb of writing or of money, the book: said around a name, never part of what a man is called (BC-1063). */
    internal val NOT_A_CALL: Set<String> by lazy {
        listOf(
            "nahi", "nahin", "nai", "na", "no", "not", "nope", "galat", "ghalat", "wrong", "haan", "han", "yes", "likho", "likh", "likhna",
            "likhdo", "likhen", "likhein", "likhiye", "karo", "kar", "kardo", "karen", "karna", "daalo", "dalo", "daal", "dal", "darj",
            "chadhao", "charhao", "add", "write", "enter", "note", "save", "banao", "bana", "de", "do", "dena", "diya", "diye", "di", "le",
            "lo", "lena", "liya", "liye", "li", "mila", "mile", "mili", "aaya", "aaye", "aayi", "bheja", "bheje", "wapas", "batao", "bata",
            "dikhao", "dikha", "khata", "khate", "khaata", "khaate", "khatay", "khaatay", "account", "hisab", "hisaab", "ledger", "entry",
            "mein", "me", "main", "par", "pe", "ko", "ka", "ki", "ke", "se", "ne", "aur", "or", "and",
            "نہیں", "نہ", "غلط", "ہاں", "لکھو", "لکھ", "لکھیں", "کرو", "کر", "ڈالو", "درج", "دیا", "دیے", "دیئے", "دی", "لیا", "لیے", "لئے",
            "ملا", "ملے", "آیا", "آئے", "بتاؤ", "کھاتہ", "کھاتے", "حساب", "میں", "پر", "کو", "کا", "کی", "کے", "سے", "نے", "اور",
            "नहीं", "नही", "ना", "गलत", "हाँ", "हां", "लिखो", "लिख", "लिखें", "करो", "कर", "डालो", "दर्ज", "दिया", "दिए", "दिये", "दी", "लिया",
            "लिए", "लिये", "मिला", "मिले", "आया", "आए", "बताओ", "खाता", "खाते", "हिसाब", "में", "पर", "को", "का", "की", "के", "से", "ने", "और"
        ).map { Hudhud.norm(it) }.filter { it.isNotEmpty() }.toSet()
    }

    /** The name words an option's entry was said with ([Hudhud.Ask.Entry.nameWords]); null when it has none. */
    private fun saidFor(a: Hudhud.Ask): List<String>? = when (a) {
        is Hudhud.Ask.Entry -> a.nameWords.takeIf { it.isNotEmpty() }
        is Hudhud.Ask.Entries -> a.entries.firstNotNullOfOrNull { it.nameWords.takeIf { w -> w.isNotEmpty() } }
        is Hudhud.Ask.DidYouMean -> a.options.firstNotNullOfOrNull { saidFor(it) }
        is Hudhud.Ask.Guessed -> saidFor(a.ask)
        else -> null
    }

    /** What may be offered to be remembered: [said] (as kept) stands for row [targetId], shown by its [targetName]. */
    data class Offer(val said: String, val kind: AliasKind, val targetId: Long, val targetName: String)
}

/**
 * The words of the alias cards (plan section 15.5, item 4), one place for the phone and the computer. [isolate] is the screen's
 * own wrapping of a name inside a sentence of another direction (Format.isolate); the words said and the name are never mixed
 * into the sentence without it.
 */
object HudhudAliasWords {
    /** "Remember: 'X' = name?" — the offer after a which-man tap ([HudhudAlias.offerAfterTap]); yes and no are the app's own buttons. */
    fun offer(w: Words, o: HudhudAlias.Offer, isolate: (String) -> String = { it }): String =
        w.text(W.hudhud_alias_offer, isolate(o.said), isolate(o.targetName))

    /**
     * What the card says after the owner's yes: kept, asked again and kept, or why not. A list that could not be written, a full
     * list and words that already stand for another row say so (14 Dec 2026): "an everyday word" was said for all three.
     */
    fun result(w: Words, said: String, targetName: String, r: AliasBook.Result, isolate: (String) -> String = { it }): String = when (r) {
        is AliasBook.Result.Added, is AliasBook.Result.Reconfirmed -> w.text(W.hudhud_alias_saved, isolate(said), isolate(targetName))
        is AliasBook.Result.Failed -> w.text(W.hudhud_alias_failed, isolate(said))
        is AliasBook.Result.Full -> w.text(W.hudhud_alias_full, AliasBook.MAX_ALIASES.toString())
        is AliasBook.Result.Clash -> w.text(W.hudhud_alias_clash, isolate(said), isolate(r.other.targetName))
        else -> w.text(W.hudhud_alias_refused, isolate(said))
    }

    /** M1-04's question for an alias that is due ([AliasBook.due]): "Is 'X' still name?" */
    fun reconfirm(w: Words, a: Alias, nameNow: String, isolate: (String) -> String = { it }): String =
        w.text(W.hudhud_alias_reconfirm, isolate(a.shown), isolate(nameNow))

    /** The line under an answer an alias resolved ([HudhudAlias.used]): "'X' taken as name" — he always sees whom it was read as. */
    fun takenAs(w: Words, a: Alias, isolate: (String) -> String = { it }): String =
        w.text(W.hudhud_alias_taken_as, isolate(a.shown), isolate(a.targetName))
}

/**
 * How the assistant screens (the phone's sheet, the computer's panel) read a sentence with the shop's confirmed words (plan
 * section 15.5, P155-1, wired 14 Dec 2026): one rule for both, so the two cannot drift.
 *
 * The owner's P155-2 (may a confirmed word skip the which-man question?) is NOT decided, so BC-930 stands unchanged: two or more
 * men the words fit are always asked, and nothing is drafted until he taps one. Until his yes:
 *  - an alias is TAKEN ([Result.taken]) only where it chose nobody: the words are not the book's ([HudhudAlias.Mode.NAMED]) and the
 *    row's own name said in their place reads to exactly the same thing (the alias put one man's name in; the reading itself
 *    narrowed to him). Twins of one full name: the plain reading.
 *  - where the alias would choose among men the reading held ([HudhudAlias.Mode.CHOSEN], "Saleem" with a Saleem Raza and a Saleem
 *    Butt), the which-man question is kept whole, with the confirmed man as its FIRST row ([Result.first]); any other choice
 *    ("Saleem ka balance" listing both) keeps the plain reading.
 * With no alias said, the plain reading, read once: a shop with no list reads exactly as before.
 */
object HudhudAliasRead {

    /**
     * What to answer: [heard] and [ask]. [taken]: the alias that named the man (the screen shows "'X' taken as NAME" and marks it
     * used). [first]: the alias whose man was put first in a which-man question (marked used; the question is still asked).
     */
    class Result(val heard: String, val ask: Hudhud.Ask, val taken: Alias? = null, val first: Alias? = null,
        /** A turn of the talk itself ([HudhudDialogue.heard]), no question of its own. */
        val turn: Boolean = false)

    /** [HudhudDialogue.read] of [candidates] in the talk [s], with [aliases] ([AliasStore.usable]) by the rule above. */
    fun read(
        candidates: List<String>, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>, s: HudhudDialogue.State, aliases: List<Alias>
    ): Result {
        val said = HudhudDialogue.heard(candidates, names, topics, language, goods, staff, s)
        val plain = said.said to said.ask
        val kept = Result(said.said, said.ask, turn = said.turn)
        // The cheap look first: a sentence that says no alias pays for no second reading.
        if (aliases.isEmpty() || candidates.none { HudhudAlias.said(it, aliases) }) return kept
        val with = HudhudDialogue.read(candidates, names, topics, language, goods, staff, s, aliases)
        // A turn of the talk (yes, no, "the other one") is answered without aliases: the same reading.
        if (with == plain) return kept
        val before = HudhudDialogue.before(candidates.first(), s)
        val used = HudhudAlias.used(with.first, names, topics, language, goods, before, staff, aliases) ?: return kept
        return when (used.mode) {
            HudhudAlias.Mode.NAMED -> {
                val asNamed = Hudhud.understand(used.readAs, names, topics, language, goods, before, staff)
                if (asNamed == used.ask && with.second == used.ask) Result(with.first, with.second, taken = used.alias) else kept
            }
            HudhudAlias.Mode.CHOSEN ->
                if (plain.first == with.first) firstIn(plain.second, used.alias.targetId)?.let { Result(plain.first, it, first = used.alias) } ?: kept
                else kept
        }
    }

    /** [a], a which-man question ([Hudhud.Unsure.PERSON]) whose men hold [man], with [man] first and the rest in their order; else null. */
    internal fun firstIn(a: Hudhud.Ask, man: Long): Hudhud.Ask? {
        val q = a as? Hudhud.Ask.DidYouMean ?: return null
        if (q.unsure != Hudhud.Unsure.PERSON || q.men.size != q.options.size || q.men.distinct().size < 2) return null
        val at = q.men.indexOf(man)
        if (at < 0) return null
        val order = listOf(at) + q.men.indices.filter { it != at }
        return q.copy(options = order.map { q.options[it] }, men = order.map { q.men[it] })
    }

    /**
     * M1-04's question for [heard]: the first alias it says that must be confirmed again before it is used (six months unused, its
     * row renamed, or marked so), with the row's name as the book writes it NOW; null when none. A row gone from the book is not
     * asked (only removing it is offered, on the list). [due]: [AliasStore.due]'s list.
     */
    fun askAgain(heard: String, due: List<Pair<Alias, AliasBook.State>>, names: List<Hudhud.Name>, goods: List<Hudhud.Name>): Pair<Alias, String>? {
        for ((a, state) in due) {
            if (state == AliasBook.State.ACTIVE || state == AliasBook.State.GONE) continue
            val row = (if (a.kind == AliasKind.PARTY) names else goods).firstOrNull { it.id == a.targetId } ?: continue
            // Marked unconfirmed by the sweep, it is still the owner's word: looked for as if confirmed, only to ask.
            if (HudhudAlias.said(heard, listOf(a.copy(confirmed = true)))) return a to row.name
        }
        return null
    }

    /**
     * The question of the alias row under an answer, the same on the phone and the computer: [Offer] after a which-man tap
     * ("remember: 'X' = NAME?", plan 15.5 item 4) or [Again], M1-04's question for a word due ("is 'X' still NAME?"). [names],
     * [goods], [staff]: the open book when it was asked, which the yes is checked against.
     */
    sealed class Card(val names: List<Hudhud.Name>, val goods: List<Hudhud.Name>, val staff: List<Hudhud.Name>) {
        class Offer(val offer: HudhudAlias.Offer, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>) : Card(names, goods, staff)
        class Again(val alias: Alias, val nameNow: String, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>) : Card(names, goods, staff)
    }

    /**
     * The row's question after an answer, or null. [tap]: the which-man question and the man the owner tapped in it (the answer is
     * that tap's); else [heard] is a sentence he asked, and a word of it that is due is asked about again. Reads [store] (the
     * device's disk): never on a screen's own thread. Whether this person may teach the shop's words at all (the owner, not a
     * helper's read-only copy) is the screen's to decide before calling.
     */
    fun cardAfter(
        tap: Pair<Hudhud.Ask, Long>?, heard: String, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>,
        store: AliasStore, now: Long
    ): Card? {
        if (tap != null) {
            val offer = HudhudAlias.offerAfterTap(tap.first, tap.second, names, goods, staff, store.all()) ?: return null
            return Card.Offer(offer, names, goods, staff)
        }
        val (alias, nameNow) = askAgain(heard, store.due(now, names, goods), names, goods) ?: return null
        return Card.Again(alias, nameNow, names, goods, staff)
    }

    /** The row's words for [card]. */
    fun text(w: Words, card: Card, isolate: (String) -> String = { it }): String = when (card) {
        is Card.Offer -> HudhudAliasWords.offer(w, card.offer, isolate)
        is Card.Again -> HudhudAliasWords.reconfirm(w, card.alias, card.nameNow, isolate)
    }

    /**
     * The owner tapped yes on [card]: the offer kept through [gate] (the golden set: seconds), or the word confirmed again. Never on
     * a screen's own thread; never throws.
     */
    fun yes(
        store: AliasStore, card: Card, now: Long,
        gate: (String, AliasKind) -> HudhudAliasGate.Verdict = { s, k -> HudhudAliasGate.check(s, k) }
    ): AliasBook.Result = try {
        when (card) {
            is Card.Offer -> store.confirm(card.offer.kind, card.offer.targetId, card.offer.said, now, card.names, card.goods, card.staff, gate)
            is Card.Again -> store.reconfirm(card.alias.id, now, card.names, card.goods, card.staff)
        }
    } catch (e: Exception) {
        AliasBook.Result.Failed
    }

    /** The row's words after the yes: kept, or why not. */
    fun yesText(w: Words, card: Card, r: AliasBook.Result, isolate: (String) -> String = { it }): String = when (card) {
        is Card.Offer -> HudhudAliasWords.result(w, card.offer.said, card.offer.targetName, r, isolate)
        is Card.Again -> HudhudAliasWords.result(w, card.alias.shown, card.nameNow, r, isolate)
    }

    /**
     * The owner tapped no on [card]. An offer: nothing is kept (nothing was). M1-04's question answered no: the word no longer means
     * that row, so it is deleted (else it would be asked again at every use); true when the list changed. Never on a screen's own
     * thread.
     */
    fun no(store: AliasStore, card: Card): Boolean = when (card) {
        is Card.Offer -> false
        is Card.Again -> store.delete(card.alias.id)
    }
}
