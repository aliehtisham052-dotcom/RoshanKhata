package com.innovation313.roshankhata.data

/**
 * "Does X have an account?" (master plan v2, track A, 19 Dec 2026): "Kya Adnan Aslam ka khata hai?", "Adnan ka account hai?", "kya
 * Adnan ka khata mojood hai", "Adnan ka khata hai ke nahi", "کیا عدنان کا کھاتہ ہے؟", "क्या अदनान का खाता है?", "does Adnan have an
 * account?". Until now every one of them was read as the man's balance ([Hudhud.Ask.Parties]: his card with its Open button), and
 * a name the book does not hold as "whose?" or the book's status. Now it is asked as what it is ([Hudhud.Ask.Exists]): yes or no,
 * and the account is OFFERED as a tap, never opened by itself.
 *
 * A narrow rule over the whole sentence, after the readers ([of]): the frame is "<name> ka/ki/ke khata|account [mojood|bana|khula]
 * hai [ke nahi|ya nahi|na|kya]" (with "kya" in front or not) in Roman Urdu, Urdu and Hindi script, and three English frames. The name
 * part is one to four words, none a word that asks something of its own (kitna, balance, number, uska, aaj, a figure): "Adnan ka
 * khata kholo", "Adnan ka khata band hai?", "Adnan ka kitna khata hai", "dukaan ka digital khata hai ya kuch aur" stay as before.
 * Nothing is learnt and no meaning of the bank is added: the reading is the readers' own, only its kind is changed.
 *
 * 19 Dec 2026 (batch b1): the same question in Sindhi, Farsi, Arabic, Bengali and Indonesian (BC-1447; beta until a native reader
 * has read them, D17), and the verbless "kya Zubair ka account" of a name the book does not hold (BC-1446): "not found", never the
 * book's status; with a man of the book it keeps the readers' reading.
 */
object HudhudExists {

    /**
     * The existence question [said] asks (the sentence with its quiet edges set aside), or null when it is none: [read] is what the
     * readers made of it. The people are the readers' own when they named somebody outright; else the name part read alone, a
     * near name ([Hudhud.Ask.Guessed]) kept apart as [Hudhud.Ask.Exists.near] — never confirmed as the man asked.
     */
    fun of(said: String, read: Hudhud.Ask, names: List<Hudhud.Name>, language: String?): Hudhud.Ask.Exists? {
        val frame = frameOf(said) ?: return null
        val outright = outright(read)
        // "kya Zubair ka account" with no verb (BC-1446): only when the readers named nobody, so a book's man keeps his reading.
        if (frame.bare && outright != null) return null
        val span = frame.spans.first()
        // As the card will say it back for "not found": each Latin word with its capital ("zubair khan" is "Zubair Khan").
        fun text(ws: List<String>) = ws.joinToString(" ") { w -> w.replaceFirstChar { if (it in 'a'..'z') it.uppercaseChar() else it } }
        if (outright != null) return Hudhud.Ask.Exists(outright, text(span))
        // Each way of reading the name part (a joined case mark set aside or kept: Arabic "لعدنان", Bengali "আদনানের"), first first.
        var near: List<Long> = emptyList()
        for (ws in frame.spans) {
            val alone = runCatching { Hudhud.understandInternal(text(ws), names, emptyList(), language, emptyList(), null) }.getOrNull()
            outright(alone)?.let { return Hudhud.Ask.Exists(it, text(ws)) }
            if (near.isEmpty()) near = (alone as? Hudhud.Ask.Guessed)?.ask?.let { people(it) }.orEmpty()
        }
        // A bare or other-language frame whose name part is only words of the language ("বিক্রির হিসাব আছে": the sales') names nobody
        // asked: the readers' own reading.
        if (frame.loose && span.all { Hudhud.ordinaryWordOf(it) }) return null
        return Hudhud.Ask.Exists(emptyList(), text(span), near.take(MAX_NEAR))
    }

    /** At most this many near names offered when nobody of that name is found. */
    const val MAX_NEAR = 3

    /** The people a reading named outright: his balance or his details (the readers' own reading of these sentences). */
    private fun outright(a: Hudhud.Ask?): List<Long>? = when (a) {
        is Hudhud.Ask.Parties -> a.ids
        is Hudhud.Ask.Person -> a.ids
        else -> null
    }?.distinct()?.takeIf { it.isNotEmpty() }

    private fun people(a: Hudhud.Ask): List<Long> = when (a) {
        is Hudhud.Ask.Parties -> a.ids
        is Hudhud.Ask.Person -> a.ids
        else -> emptyList()
    }.distinct()

    /** Whether [said] is an existence question at all (for tests and the review sweep); the verbless frame (BC-1446) is not counted. */
    fun asks(said: String): Boolean = frameOf(said)?.bare == false

    /**
     * The words of the name in an existence question, as said, or null when [said] is no such question. Words are read as the
     * readers read them ([VoiceQuestion.normalise]).
     */
    internal fun nameSpan(said: String): List<String>? = frameOf(said)?.takeIf { !it.bare }?.spans?.first()

    /**
     * An existence question's name part: [spans] the ways of reading it, the likeliest first (a joined case mark set aside, then
     * kept); [bare] for the verbless "kya NAME ka khata" (BC-1446), taken only when the readers named nobody.
     */
    private class Frame(val spans: List<List<String>>, val bare: Boolean = false, val loose: Boolean = true)

    private fun frameOf(said: String): Frame? {
        val ws = VoiceQuestion.normalise(said).split(' ').filter { it.isNotEmpty() }
        if (ws.size < 2 || ws.size > 12 || ws.any { w -> w.any { it.isDigit() } }) return null
        if (ws.size >= 3) (urdu(ws) ?: english(ws))?.let { return Frame(listOf(it), loose = false) }
        // The five more languages (BC-1447, 19 Dec 2026; beta until a native reader has read them, D17).
        (sindhi(ws) ?: farsi(ws) ?: arabic(ws) ?: bengali(ws) ?: indonesian(ws))?.let { return it }
        return bare(ws)?.let { Frame(listOf(it), bare = true) }
    }

    /**
     * "kya Zubair ka account", "کیا زبیر کا کھاتہ", "क्या ज़ुबैर का खाता" (BC-1446): the question word in front, the account word last,
     * no verb. Asked of a name the book does not hold it was the book's status; it is the existence question's "not found".
     */
    private fun bare(all: List<String>): List<String>? {
        if (all.size < 4 || all.first() !in FRONT || (all.last() !in BOOK && all.last() !in BARE_BOOK)) return null
        var ws = all.drop(1).dropLast(1)
        if (ws.isNotEmpty() && ws.last() in ANY) ws = ws.dropLast(1)
        if (ws.isEmpty() || ws.last() !in LINK) return null
        ws = ws.dropLast(1)
        if (ws.isNotEmpty() && ws.last() in NAME_WORD) ws = ws.dropLast(1)
        return name(ws)
    }

    /** Sindhi: "[ڇا] NAME جو [ڪو] کاتو آهي [يا نه]". */
    private fun sindhi(all: List<String>): Frame? {
        var ws = all
        if (ws.firstOrNull() in SD_FRONT) ws = ws.drop(1)
        val be = ws.indexOfLast { it in SD_BE }
        if (be < 2) return null
        if (ws.drop(be + 1).let { it.isNotEmpty() && SD_TAILS.none { t -> t == it } }) return null
        ws = ws.take(be)
        while (ws.isNotEmpty() && ws.last() in EXIST) ws = ws.dropLast(1)
        if (ws.isEmpty() || ws.last() !in SD_BOOK) return null
        ws = ws.dropLast(1)
        if (ws.isNotEmpty() && ws.last() in ANY) ws = ws.dropLast(1)
        if (ws.isEmpty() || ws.last() !in SD_LINK) return null
        return name(ws.dropLast(1))?.let { Frame(listOf(it)) }
    }

    /**
     * Farsi: "[آیا] NAME حساب دارد [یا نه]", "[آیا] برای NAME حساب هست", "[آیا] حساب NAME وجود دارد", "حساب به نام NAME هست".
     */
    private fun farsi(all: List<String>): Frame? {
        var ws = all
        if (ws.firstOrNull() in FA_FRONT) ws = ws.drop(1)
        for (t in FA_TAILS) if (ws.size > t.size && ws.takeLast(t.size) == t) { ws = ws.dropLast(t.size); break }
        if (ws.size < 2 || ws.last() !in FA_HAVE) return null
        ws = ws.dropLast(1)
        if (ws.isNotEmpty() && ws.last() in FA_EXIST) ws = ws.dropLast(1)
        if (ws.isEmpty()) return null
        val span = when {
            ws.last() in FA_BOOK -> ws.dropLast(1).let { if (it.firstOrNull() in FA_FOR) it.drop(1) else it }
            ws.first() in FA_BOOK -> ws.drop(1).let { r -> FA_NAMED.firstOrNull { n -> r.size > n.size && r.take(n.size) == n }?.let { r.drop(it.size) } ?: r }
            else -> return null
        }
        return name(span)?.let { Frame(listOf(it)) }
    }

    /**
     * Arabic: "هل يوجد حساب لعدنان", "هل عندي حساب باسم عدنان", "هل لعدنان حساب", "هل عند عدنان حساب", "هل عدنان له حساب",
     * "هل حساب عدنان موجود". The joined "ل" (for) is set aside first, kept as the second reading (a name may begin with it).
     */
    private fun arabic(all: List<String>): Frame? {
        var ws = all
        if (ws.firstOrNull() !in AR_FRONT) return null
        ws = ws.drop(1)
        var existed = false
        while (ws.isNotEmpty() && ws.last() in AR_EXIST) { ws = ws.dropLast(1); existed = true }
        val book = ws.indexOfFirst { it in AR_BOOK }
        if (book < 0) return null
        val before = ws.take(book)
        val after = ws.drop(book + 1)
        fun joinedFor(span: List<String>): Frame? {
            if (span.isEmpty()) return null
            val first = span.first()
            val bare = if (first.length >= 4 && first.startsWith("ل")) listOf(first.drop(1)) + span.drop(1) else null
            val spans = listOfNotNull(bare?.let { name(it) }, name(span))
            return if (spans.isEmpty()) null else Frame(spans)
        }
        return when {
            // ... حساب ل|باسم NAME, after "there is" or "I have" (or nothing).
            after.isNotEmpty() && before.all { it in AR_THERE } -> when {
                after.first() in AR_NAMED -> name(after.drop(1))?.let { Frame(listOf(it)) }
                before.isEmpty() -> if (existed) name(after)?.let { Frame(listOf(it)) } else null
                else -> joinedFor(after)
            }
            // لNAME حساب, عند NAME حساب, NAME له حساب.
            after.isEmpty() && before.isNotEmpty() -> {
                var b = before
                if (b.first() in AR_AT) b = b.drop(1)
                if (b.isNotEmpty() && b.last() in AR_HIS) b = b.dropLast(1)
                if (b.any { it in AR_THERE || it in AR_AT || it in AR_HIS }) null else joinedFor(b)
            }
            else -> null
        }
    }

    /** Bengali: "[কি] আদনানের [কোনো] খাতা আছে [কি]", "আদনান নামে কোনো খাতা আছে". The joined "-er" set aside, then kept. */
    private fun bengali(all: List<String>): Frame? {
        var ws = all
        if (ws.firstOrNull() in BN_ASK) ws = ws.drop(1)
        if (ws.lastOrNull() in BN_ASK) ws = ws.dropLast(1)
        if (ws.size < 3 || ws.last() !in BN_BE) return null
        ws = ws.dropLast(1)
        if (ws.last() !in BN_BOOK) return null
        ws = ws.dropLast(1)
        if (ws.isNotEmpty() && ws.last() in BN_ANY) ws = ws.dropLast(1)
        if (ws.isNotEmpty() && ws.last() in BN_NAMED) return name(ws.dropLast(1))?.let { Frame(listOf(it)) }
        if (ws.isEmpty() || ws.any { it in OTHER_TONGUES || it in NOT_A_NAME }) return null
        val last = ws.last()
        val stripped = BN_OF.filter { last.endsWith(it) && last.length > it.length + 1 }.map { ws.dropLast(1) + last.dropLast(it.length) }
        val spans = (stripped + listOf(ws)).mapNotNull { name(it) }.distinct()
        return if (spans.isEmpty() || stripped.isEmpty()) null else Frame(spans)
    }

    /** Indonesian: "apakah Adnan punya akun", "apakah ada akun untuk Adnan", "ada akun atas nama Adnan". */
    private fun indonesian(all: List<String>): Frame? {
        var ws = all
        if (ws.firstOrNull() in ID_FRONT) ws = ws.drop(1)
        val book = ws.indexOfFirst { it in ID_BOOK }
        if (book < 1) return null
        val before = ws.take(book).let { if (it.lastOrNull() in ID_ONE) it.dropLast(1) else it }
        val after = ws.drop(book + 1)
        if (before.size >= 2 && before.last() in ID_HAVE && after.isEmpty()) return name(before.dropLast(1))?.let { Frame(listOf(it)) }
        if (before == listOf("ada") && after.isNotEmpty()) {
            val n = ID_FOR.firstOrNull { f -> after.size > f.size && after.take(f.size) == f }
            return name(if (n != null) after.drop(n.size) else after)?.let { Frame(listOf(it)) }
        }
        return null
    }

    /** "[kya] NAME [naam] ka khata [mojood] hai [ke nahi]" in Roman Urdu, Urdu and Hindi script. */
    private fun urdu(all: List<String>): List<String>? {
        var ws = all
        // What may stand after "hai": "ke nahi", "ya nahi", "na", "kya"…, longest first.
        val be = ws.indexOfLast { it in BE }
        if (be < 0) return null
        val after = ws.drop(be + 1)
        if (after.isNotEmpty() && TAILS.none { it == after }) return null
        ws = ws.take(be)
        // What may stand between the account word and "hai": "mojood", "bana hua", "khula".
        while (ws.isNotEmpty() && ws.last() in EXIST) ws = ws.dropLast(1)
        if (ws.size < 3 || ws.last() !in BOOK) return null
        ws = ws.dropLast(1)
        if (ws.last() in ANY) ws = ws.dropLast(1)
        if (ws.isEmpty() || ws.last() !in LINK) return null
        ws = ws.dropLast(1)
        if (ws.isNotEmpty() && ws.last() in NAME_WORD) ws = ws.dropLast(1)
        if (ws.isNotEmpty() && ws.first() in FRONT) ws = ws.drop(1)
        return name(ws)
    }

    /** "does NAME have an account", "is there an account for NAME", "do I have an account for NAME", "NAME has an account". */
    private fun english(ws: List<String>): List<String>? {
        fun bookAt(i: Int): Int? {
            var k = i
            if (k < ws.size && ws[k] in EN_ARTICLE) k++
            return if (k < ws.size && ws[k] in BOOK) k + 1 else null
        }
        // does NAME have|has [an] account
        if (ws.first() == "does") {
            val h = ws.indexOfFirst { it == "have" || it == "has" }
            if (h > 1 && bookAt(h + 1) == ws.size) return name(ws.subList(1, h))
        }
        // is there [an|any] account for|of|under NAME ; do i|we|you have [an] account for|of NAME
        val start = when {
            ws.size > 2 && ws[0] == "is" && ws[1] == "there" -> bookAt(2)
            ws.size > 3 && ws[0] == "do" && ws[1] in EN_WHO && ws[2] == "have" -> bookAt(3)
            else -> null
        }
        if (start != null && start < ws.size && ws[start] in EN_FOR) {
            var rest = ws.drop(start + 1)
            if (rest.size > 2 && rest[0] == "the" && rest[1] == "name" && rest[2] == "of") rest = rest.drop(3)
            return name(rest)
        }
        // NAME has|have [an] account
        val h = ws.indexOfFirst { it == "has" || it == "have" }
        if (h >= 1 && ws[0] !in EN_NOT_NAME && bookAt(h + 1) == ws.size) return name(ws.subList(0, h))
        return null
    }

    /** One to four words, none a word that asks something of its own or points at somebody without naming him. */
    private fun name(ws: List<String>): List<String>? =
        ws.takeIf { it.size in 1..4 && it.none { w -> w in NOT_A_NAME || w in LINK || w in BOOK || w in BE || w in OTHER_TONGUES } }

    private fun set(vararg w: String): Set<String> = w.map { VoiceQuestion.normalise(it) }.toSet()

    private val FRONT = set("kya", "kia", "kiya", "کیا", "क्या")
    private val LINK = set("ka", "ki", "ke", "kaa", "kay", "کا", "کی", "کے", "का", "की", "के")
    private val BOOK = set(
        "khata", "khaata", "khatta", "khatha", "khaatha", "account", "acount", "akaunt", "accounts",
        "کھاتہ", "کھاتا", "کھاتے", "اکاؤنٹ", "اکاونٹ", "खाता", "अकाउंट", "एकाउंट"
    )
    private val EXIST = set(
        "mojood", "maujood", "mojud", "maujud", "majood", "bana", "bna", "hua", "hoa", "huwa", "khula", "khola",
        "موجود", "بنا", "ہوا", "کھلا", "मौजूद", "बना", "हुआ", "खुला"
    )
    private val BE = set("hai", "he", "hy", "h", "ہے", "है")
    private val NAME_WORD = set("naam", "nam", "name", "نام", "नाम")
    private val TAILS: List<List<String>> = listOf(
        "ke nahi", "ki nahi", "kay nahi", "k nahi", "ke nahin", "ya nahi", "ya nahin", "ke nai", "ya nai", "na", "naa", "kya", "kia",
        "یا نہیں", "کہ نہیں", "کے نہیں", "کہ نہیں؟", "نا", "کیا", "या नहीं", "कि नहीं", "के नहीं", "ना", "क्या"
    ).map { t -> VoiceQuestion.normalise(t).split(' ').filter { it.isNotEmpty() } }.distinct()

    private val EN_ARTICLE = set("a", "an", "any")
    private val EN_FOR = set("for", "of", "under", "with", "named")
    private val EN_WHO = set("i", "we", "you")
    private val EN_NOT_NAME = set("who", "which", "it", "he", "she", "this", "that", "everyone", "everybody", "nobody", "somebody", "someone")

    /** The verbless frame's account words besides [BOOK] (BC-1446): "kya Zubair ka hisaab". */
    private val BARE_BOOK = set("hisaab", "hisab", "hesab", "حساب", "हिसाब")
    private val ANY = set("koi", "کوئی", "कोई", "ڪو", "ڪوئي")

    // Sindhi (BC-1447).
    private val SD_FRONT = set("ڇا")
    private val SD_BE = set("آهي", "آهن")
    private val SD_LINK = set("جو", "جي", "جا", "جون")
    private val SD_BOOK = set("کاتو", "ڪاتو", "کاتا", "ڪاتا", "کاتي", "ڪاتي", "اڪائونٽ", "اکائونٽ", "حساب")
    private val SD_TAILS: List<List<String>> = listOf("يا نه", "يا ناهي", "ڪ نه", "نه").map { words(it) }

    // Farsi (BC-1447).
    private val FA_FRONT = set("آیا")
    private val FA_HAVE = set("دارد", "داره", "دارند", "دارن", "هست", "است", "هستش")
    private val FA_EXIST = set("وجود", "موجود")
    private val FA_BOOK = set("حساب", "حسابی", "اکانت", "کاتا", "دفتر")
    private val FA_FOR = set("برای", "واسه")
    private val FA_NAMED: List<List<String>> = listOf("به نام", "بنام", "با نام").map { words(it) }
    private val FA_TAILS: List<List<String>> = listOf("یا نه", "یا خیر", "یا نیست").map { words(it) }

    // Arabic (BC-1447).
    private val AR_FRONT = set("هل")
    private val AR_BOOK = set("حساب", "حسابا", "الحساب")
    private val AR_EXIST = set("موجود", "مفتوح", "مسجل")
    private val AR_THERE = set("يوجد", "هناك", "هنالك", "عندي", "لدي", "عندنا", "لدينا", "لديك", "عندك", "في")
    private val AR_NAMED = set("باسم", "بإسم", "لـ", "الى", "إلى", "ل")
    private val AR_AT = set("عند", "لدى", "لدي")
    private val AR_HIS = set("له", "عنده", "لديه")

    // Bengali (BC-1447): the genitive endings, longest first.
    private val BN_ASK = set("কি", "কী", "কিনা", "তো")
    private val BN_BE = set("আছে", "রয়েছে")
    private val BN_BOOK = set("খাতা", "হিসাব", "হিসেব", "অ্যাকাউন্ট", "একাউন্ট", "অ্যাকাউন্টটা")
    private val BN_ANY = set("কোনো", "কোন", "একটা", "একটি")
    private val BN_NAMED = set("নামে")
    private val BN_OF = listOf("দের", "ের", "এর", "র").map { VoiceQuestion.normalise(it) }

    // Indonesian (BC-1447).
    private val ID_FRONT = set("apakah", "apa", "apkh")
    private val ID_BOOK = set("akun", "rekening", "buku", "catatan", "bon")
    private val ID_ONE = set("sebuah", "satu")
    private val ID_HAVE = set("punya", "memiliki", "mempunyai", "ada")
    private val ID_FOR: List<List<String>> = listOf("untuk", "atas nama", "milik", "bernama", "dengan nama", "nama").map { words(it) }

    /** The other languages' asking, pointing and little words, never a name part: "من", "این", "চেক", "saya", "ini". */
    private val OTHER_TONGUES = set(
        "ڪيترو", "منهنجو", "منهنجي", "هن", "ان", "ڪنهن",
        "من", "تو", "او", "این", "آن", "چقدر", "کی", "کدام", "چه", "چند", "همه", "کل", "یک", "یه", "شما", "ما",
        "هذا", "هذه", "كم", "من", "ما", "لي", "لك", "أي", "اي", "شو", "كل", "جديد",
        "আমার", "আমি", "তার", "এই", "ওই", "কার", "কত", "নতুন", "সব", "আপনার", "তোমার",
        "saya", "aku", "kamu", "anda", "dia", "ini", "itu", "siapa", "berapa", "baru", "semua", "ada", "punya",
        "aap", "ap", "tum", "tera", "teri", "tere", "hum", "hamara", "hamari", "hamare", "un", "unka", "unki", "unke", "in", "inka", "jis",
        "آپ", "تم", "تیرا", "ہم", "ہمارا", "ہماری", "انکا", "ان", "आप", "तुम", "तेरा", "हम", "हमारा", "उन", "उनका", "इन", "इनका"
    )

    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }

    /** Words that ask something of their own, or point at somebody without naming him: the sentence is the readers' as before. */
    private val NOT_A_NAME = set(
        "kitna", "kitni", "kitne", "kab", "kahan", "kaun", "kon", "kis", "kya", "kyun", "kaise", "balance", "baqi", "baaqi", "baqaya",
        "hisaab", "hisab", "udhaar", "udhar", "number", "raqam", "paise", "payment", "mera", "meri", "mere", "apna", "apni", "apne",
        "uska", "uski", "uske", "us", "iska", "iski", "iske", "is", "ye", "yeh", "woh", "wo", "koi", "kisi", "sab", "aaj", "kal",
        "dukaan", "dukan", "shop", "digital", "naya", "nayi", "purana", "band", "total", "my", "your", "his", "her", "the", "this",
        "that", "any", "new", "khata", "account",
        "کتنا", "کتنی", "کب", "کون", "کس", "میرا", "میری", "اس", "اسکا", "یہ", "وہ", "کوئی", "آج", "کل", "بیلنس", "حساب", "ادھار",
        "कितना", "कितनी", "कब", "कौन", "किस", "मेरा", "मेरी", "उस", "इस", "यह", "वह", "कोई", "आज", "कल", "बैलेंस", "हिसाब", "उधार"
    )
}
