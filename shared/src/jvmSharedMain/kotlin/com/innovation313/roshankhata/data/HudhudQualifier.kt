package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.TextMemo

/**
 * The words that tell two customers of one first name apart (D68, 4 Dec 2026, BC-746): "Adnan Kallay Wala ko 500 diye", "Adnan
 * Shafat se 500 liye", "Ustad Adnan", "Adnan 0345 wala". In the owner's shop same-name customers are kept apart inside the name by
 * the place ("Kallay Walay", "Totte Wala"), the father's name, a title (Ustad, Haji, Mian, Chaudhry) and the start of the phone
 * number. These are the pure word rules [Hudhud] reads them by; nothing here reads or writes the book.
 *
 *  - "wala", "wali", "wale", "walay", "والا", "वाली"... is one marker word, never a qualifier of its own: "Kallay Wala" said and
 *    "Kallay Walay" saved are one place, and "Totte" said alone still meets "Totte Wala".
 *  - A polite address ("bhai", "sahab", "ji") is no qualifier: "Adnan bhai" is every Adnan.
 *  - A title is met in its common spellings ("Ch", "Chaudhary", "Choudhry"; "Hajji", "Alhaj"; "Miyan", "Mian").
 *  - A saved name's bracket prefix ("(Shari)Touseef Adnan") is two words, "shari" and "touseef".
 *  - A phone start is a run of digits (any script) beginning with 0, four digits at least ("0345", "۰۳۴۵", "०३४५"), or with 92.
 */
internal object HudhudQualifier {

    /** One marker word ("wala" and its forms in every script), as [Hudhud.norm] writes it. */
    fun isMarker(w: String): Boolean = Hudhud.norm(w) in MARKERS

    /** A polite address said beside a name, never a word that tells one man from another. */
    fun isPolite(w: String): Boolean = Hudhud.norm(w) in POLITE

    /**
     * Whether a said word may tell one man from another: not a marker, not a polite address, not a little word of the sentence, a
     * letter in it and two letters at least.
     */
    fun counts(w: String): Boolean {
        val n = Hudhud.norm(w)
        if (n.length < 2 || n.none { it.isLetter() }) return false
        return n !in MARKERS && n !in POLITE && n !in LITTLE
    }

    /** A folded title's one spelling ("kaudary" and "k" are "kaudry"); any other word as it is. */
    fun titleOf(folded: String): String = TITLES[folded] ?: folded

    /**
     * The words of a saved name as the matcher reads them: split on anything that is not a letter, a digit or a mark of a letter
     * ("(Shari)Touseef" is "Shari" and "Touseef"), each kept as written.
     */
    fun parts(name: String): List<String> = PARTS.get(name) { nm ->
        val out = ArrayList<String>()
        val b = StringBuilder()
        for (c in nm) {
            val t = Character.getType(c)
            if (c.isLetterOrDigit() || t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt()) b.append(c)
            else if (b.isNotEmpty()) { out.add(b.toString()); b.setLength(0) }
        }
        if (b.isNotEmpty()) out.add(b.toString())
        out
    }

    /**
     * The folded words a saved name may be met by: each part ([parts]) folded, its title's one spelling, and each two parts side by
     * side said as one ("Noor Kot" said "Noorkot"). Markers and digits are not among them.
     */
    fun folds(name: String): Set<String> = FOLDS.get(name) { nm ->
        val ws = parts(nm).filter { p -> p.any { it.isLetter() } && !isMarker(p) }.map { NameSearch.fold(it) }.filter { it.isNotEmpty() }
        val out = HashSet<String>()
        for (w in ws) { out.add(w); out.add(titleOf(w)) }
        for (i in 0 until ws.size - 1) out.add(ws[i] + ws[i + 1])
        out
    }

    /** The digit runs of a saved name ("Adnan 0345"), as ASCII digits. */
    fun nameDigits(name: String): List<String> = parts(name).mapNotNull { asciiDigits(it) }

    /** Whether a said word meets a saved name's word by its fold, a title's spelling, or two of its words said as one. */
    fun meetsExactly(said: String, name: String): Boolean {
        val f = NameSearch.fold(said)
        if (f.isEmpty()) return false
        val book = folds(name)
        return f in book || titleOf(f) in book
    }

    /**
     * Whether a said word comes within one letter of a saved name's word (both four letters or more as folded): "Ahmed" and
     * "Ahmad". Only ever used to narrow a list, never to pick one man alone.
     */
    fun meetsNearly(said: String, name: String): Boolean {
        val f = NameSearch.fold(said)
        if (f.length < 4) return false
        return folds(name).any { it.length >= 4 && withinOne(f, it) }
    }

    /**
     * The phone starts said in a sentence: a run of digits of any script beginning with 0, four to eleven digits ("0345"), or the
     * country code read as 0: "+92345" or "0092345", or a whole number of eleven digits or more beginning with 92. A bare
     * "92300" is an AMOUNT (Rs 92,300), never a phone start, and an amount never begins with 0, so "500" is never one.
     */
    fun phoneStarts(heard: String): List<String> =
        heard.split(' ', ',', '.', '-', '،', '।', '/').mapNotNull { raw ->
            val plus = raw.startsWith("+")
            val d = asciiDigits(if (plus) raw.substring(1) else raw) ?: return@mapNotNull null
            when {
                d.startsWith("0092") && d.length in 7..15 -> "0" + d.substring(4)
                d.startsWith("0") && d.length in 4..11 -> d
                d.startsWith("92") && d.length in 5..13 && (plus || d.length >= 11) -> "0" + d.substring(2)
                else -> null
            }
        }.distinct()

    /** Whether [start] begins the phone number [phone], or a digit run of the saved name ([name]). */
    fun phoneMeets(start: String, name: String, phone: String?): Boolean {
        if (nameDigits(name).any { it.startsWith(start) }) return true
        val p = phone?.let { phoneDigits(it) } ?: return false
        return p.startsWith(start)
    }

    /** A phone number as its digits with the country code read as 0 ("+92 345-1234567" is "03451234567"). */
    fun phoneDigits(phone: String): String? {
        val d = phone.mapNotNull { c -> Character.digit(c, 10).takeIf { it >= 0 }?.let { '0' + it } }.joinToString("")
        if (d.isEmpty()) return null
        return if (d.startsWith("92") && d.length >= 11) "0" + d.substring(2) else d
    }

    /** A word that is digits only (of any script) as ASCII digits, else null. */
    fun asciiDigits(w: String): String? {
        if (w.isEmpty()) return null
        val b = StringBuilder()
        for (c in w) { val d = Character.digit(c, 10); if (d < 0) return null; b.append('0' + d) }
        return b.toString()
    }

    /** Whether two words are one letter apart at most (one change, one added or one left out). */
    fun withinOne(a: String, b: String): Boolean {
        if (a == b) return true
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0; var j = 0; var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) { i++; j++; continue }
            if (++edits > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> { i++; j++ }
            }
        }
        return edits + (a.length - i) + (b.length - j) <= 1
    }

    private val PARTS = TextMemo<List<String>>(TextMemo.NAMES_CAP)
    private val FOLDS = TextMemo<Set<String>>(TextMemo.NAMES_CAP)

    private val MARKERS: Set<String> by lazy {
        listOf(
            "wala", "wali", "wale", "walay", "walaa", "waala", "waali", "waale", "walai", "waley", "waly", "walon", "walo", "walli",
            "vala", "vali", "vale", "valay", "والا", "والی", "والي", "والے", "ولا", "والیاں", "والوں", "वाला", "वाली", "वाले", "वालों",
            "ওয়ালা", "ওয়ালি", "ওয়ালে"
        ).map { Hudhud.norm(it) }.toSet()
    }

    private val POLITE: Set<String> by lazy {
        listOf(
            "bhai", "bhaee", "bhaijan", "bhaijaan", "bhaiya", "bhayya", "sahab", "sahib", "saab", "sb", "ji", "jee", "janab", "jnab",
            "بھائی", "بھائیجان", "صاحب", "جی", "جناب", "भाई", "भैया", "साहब", "साहेब", "जी", "जनाब", "ভাই", "সাহেব", "জি"
        ).map { Hudhud.norm(it) }.toSet()
    }

    /** The little words of a sentence that may be left among a name's words: never a qualifier. */
    private val LITTLE: Set<String> by lazy {
        listOf(
            "ka", "ki", "ke", "kay", "ko", "se", "say", "ne", "nay", "or", "aur", "ya", "to", "hi", "bhi", "de", "di",
            "کا", "کی", "کے", "کو", "سے", "نے", "اور", "یا", "का", "की", "के", "को", "से", "ने", "और", "या"
        ).map { Hudhud.norm(it) }.toSet()
    }

    /** Titles in their common spellings, as folded, to one spelling each. */
    private val TITLES: Map<String, String> by lazy {
        val groups = listOf(
            listOf("chaudhry", "chaudhary", "choudhry", "chaudhri", "chohdri", "chaudri", "choudhary", "ch", "chaudhari"),
            listOf("haji", "hajji", "alhaj", "alhaaj", "hajee"),
            listOf("mian", "miyan", "mian", "mia"),
            listOf("ustad", "ustaad", "ustaadh", "ostad"),
            listOf("sheikh", "shaikh", "shaykh", "sheik"),
            listOf("maulana", "molana", "moulana", "mawlana"),
            listOf("doctor", "dr", "daktar", "dakter"),
            listOf("hafiz", "hafez"),
            listOf("malik", "malek"),
            listOf("syed", "sayyed", "sayed")
        )
        val m = HashMap<String, String>()
        for (g in groups) {
            val one = NameSearch.fold(g[0])
            for (w in g) { val f = NameSearch.fold(w); if (f.isNotEmpty()) m[f] = one }
        }
        m
    }
}
