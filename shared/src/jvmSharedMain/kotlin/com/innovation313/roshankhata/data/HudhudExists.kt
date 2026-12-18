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
 */
object HudhudExists {

    /**
     * The existence question [said] asks (the sentence with its quiet edges set aside), or null when it is none: [read] is what the
     * readers made of it. The people are the readers' own when they named somebody outright; else the name part read alone, a
     * near name ([Hudhud.Ask.Guessed]) kept apart as [Hudhud.Ask.Exists.near] — never confirmed as the man asked.
     */
    fun of(said: String, read: Hudhud.Ask, names: List<Hudhud.Name>, language: String?): Hudhud.Ask.Exists? {
        val span = nameSpan(said) ?: return null
        // As the card will say it back for "not found": each Latin word with its capital ("zubair khan" is "Zubair Khan").
        val spanText = span.joinToString(" ") { w -> w.replaceFirstChar { if (it in 'a'..'z') it.uppercaseChar() else it } }
        val outright = outright(read)
        if (outright != null) return Hudhud.Ask.Exists(outright, spanText)
        val alone = runCatching { Hudhud.understandInternal(spanText, names, emptyList(), language, emptyList(), null) }.getOrNull()
        outright(alone)?.let { return Hudhud.Ask.Exists(it, spanText) }
        val near = (alone as? Hudhud.Ask.Guessed)?.ask?.let { people(it) }.orEmpty()
        return Hudhud.Ask.Exists(emptyList(), spanText, near.take(MAX_NEAR))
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

    /** Whether [said] is an existence question at all (for tests and the review sweep). */
    fun asks(said: String): Boolean = nameSpan(said) != null

    /**
     * The words of the name in an existence question, as said, or null when [said] is no such question. Words are read as the
     * readers read them ([VoiceQuestion.normalise]).
     */
    internal fun nameSpan(said: String): List<String>? {
        val ws = VoiceQuestion.normalise(said).split(' ').filter { it.isNotEmpty() }
        if (ws.size < 3 || ws.size > 12 || ws.any { w -> w.any { it.isDigit() } }) return null
        return urdu(ws) ?: english(ws)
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
        if (ws.last() !in LINK) return null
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
        ws.takeIf { it.size in 1..4 && it.none { w -> w in NOT_A_NAME || w in LINK || w in BOOK || w in BE } }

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
