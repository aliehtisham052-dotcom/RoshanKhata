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
 *  - A title is met in its common spellings ("Ch", "Chaudhary", "Choudhry"; "Hajji", "Alhaj"; "Miyan", "Mian") and in Urdu and Hindi
 *    letters ("حاجی", "हाजी"). Titles are an explicit list of real titles ([TITLE_GROUPS], Q3, 7 Dec 2026): a word is a title only when
 *    it is one of those spellings, or a fold of four letters or more of one of them ("Choudry"). Words that are polite or ordinary in one
 *    language ("pak", "mas", "jaan"), a place ("Kallay", "Pak Pattan") or a fold of one or two letters ("k", "kh" fold as "Ch" does)
 *    are never a title.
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

    /** Whether [w] is a real title or honorific ([TITLE_GROUPS]), in any of its listed spellings. */
    fun isTitle(w: String): Boolean = titleKey(w) != null

    /**
     * The one name of the title [w] is ("Hajji", "حاجی" and "हाजी" are "haji"), or null when [w] is no title: its spelling as written
     * ([Hudhud.norm]) is listed, or its fold is a listed spelling's fold of four letters or more ("Choudry" is "Chaudhry"). A short fold
     * never makes a title: "Ch" folds to "k", and so do "k", "q" and "kh".
     */
    fun titleKey(w: String): String? {
        val n = Hudhud.norm(w)
        if (n.isEmpty()) return null
        TITLE_BY_SPELLING[n]?.let { return it }
        val f = NameSearch.fold(n)
        return if (f.length >= MIN_TITLE_FOLD) TITLE_BY_FOLD[f] else null
    }

    /** The titles a saved name carries, by their one name ([titleKey]): "Ch Bashir" carries "chaudhry". */
    fun titlesOf(name: String): Set<String> = TITLES_OF.get(name) { nm -> parts(nm).mapNotNullTo(HashSet()) { titleKey(it) } }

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
     * The folded words a saved name may be met by: each part ([parts]) folded, and each two parts side by side said as one ("Noor Kot"
     * said "Noorkot"). Markers and digits are not among them; a title's other spellings are met by [titlesOf].
     */
    fun folds(name: String): Set<String> = FOLDS.get(name) { nm ->
        val ws = parts(nm).filter { p -> p.any { it.isLetter() } && !isMarker(p) }.map { NameSearch.fold(it) }.filter { it.isNotEmpty() }
        val out = HashSet<String>()
        out.addAll(ws)
        for (i in 0 until ws.size - 1) out.add(ws[i] + ws[i + 1])
        out
    }

    /** The digit runs of a saved name ("Adnan 0345"), as ASCII digits. */
    fun nameDigits(name: String): List<String> = parts(name).mapNotNull { asciiDigits(it) }

    /** Whether a said word meets a saved name's word by its fold, a title in another spelling ([titleKey]), or two of its words said as one. */
    fun meetsExactly(said: String, name: String): Boolean {
        val f = NameSearch.fold(said)
        if (f.isEmpty()) return false
        if (f in folds(name)) return true
        val title = titleKey(said) ?: return false
        return title in titlesOf(name)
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

    /**
     * The words beside a first name as what tells same-name customers apart (D68, BC-746), as one pure rule both entry readers use:
     * Hudhud's ([Hudhud]'s private qualified step reads the same way) and the Khata screen's own microphone ([SpokenParties], W2,
     * 7 Dec 2026). [found] is what the search gave; [plain] the name words said; [phones] the phone starts said ([phoneStarts]).
     * Every counted word ([counts]) must be a word of the saved name ([meetsExactly], or across scripts: [acrossName] for a whole
     * name, [acrossText] for one of its words) and every phone start the start of his number or of a digit run in his name:
     *  - exactly one such man: he alone (the form still waits for the owner's Save);
     *  - several: the list narrowed to them, every one of them (no cap), never one of them picked;
     *  - none: within a letter ([meetsNearly]) narrows to a list, never to one man;
     *  - still none: the search's own answer stands, except that one man picked while a said word is plainly another man's word and
     *    not his ("Haji Adnan" against Haji Ahmad) becomes a choice of both — never a guess between two people.
     * Nothing named, or one word said: the search's answer, unchanged. Reads only the names given.
     */
    fun narrow(
        names: List<Hudhud.Name>,
        plain: List<String>,
        found: List<Long>,
        phones: List<String>,
        acrossName: (String, Hudhud.Name) -> Boolean,
        acrossText: (String, String) -> Boolean
    ): List<Long> {
        if (found.isEmpty() || names.isEmpty()) return found
        val said = plain.filter { counts(it) }.distinct()
        if (said.size + phones.size < 2 || said.isEmpty()) return found
        fun all(n: Hudhud.Name, exact: Boolean): Boolean =
            said.all { w -> meetsExactly(w, n.name) || acrossName(w, n) || (!exact && meetsNearly(w, n.name)) } &&
                phones.all { phoneMeets(it, n.name, n.phone) }
        fun inOrder(ids: List<Long>): List<Long> = (found.filter { it in ids } + ids.filter { it !in found }).distinct()
        val exact = names.filter { all(it, true) }.map { it.id }.distinct()
        val single = found.size == 1
        // A name said whole ("Ali Raza", with an "Ali Raza Khan" in the book too) is the search's sure pick and stands.
        fun saidWhole(id: Long) = names.any { n -> n.id == id && parts(n.name)
            .filter { p -> p.any { it.isLetter() } && !isMarker(p) }
            .all { p -> said.any { w -> meetsExactly(w, p) || acrossText(w, p) } } }
        if (single && found[0] in exact) {
            if (saidWhole(found[0])) return found
            val same = names.filter { n -> n.id != found[0] && n.id in exact && said.all { meetsExactly(it, n.name) } &&
                phones.all { phoneMeets(it, n.name, n.phone) } }.map { it.id }.distinct()
            return if (same.isEmpty()) found else inOrder(found + same)
        }
        when {
            exact.size == 1 -> return if (single && found[0] != exact[0]) inOrder(exact + found) else exact
            exact.size >= 2 -> return inOrder(exact)
        }
        val near = names.filter { all(it, false) }.map { it.id }.distinct()
        when {
            near.size >= 2 -> return inOrder(near)
            near.size == 1 -> return if (found == near) found else inOrder(near + found)
        }
        if (!single) return found
        // One man picked though a said word is not his, while it is plainly a word of another's name: a choice of both. Only when the
        // picked name was not itself said whole.
        val picked = names.filter { it.id == found[0] }
        if (saidWhole(found[0])) return found
        val orphan = said.filter { w ->
            picked.none { meetsExactly(w, it.name) || acrossName(w, it) || meetsNearly(w, it.name) } &&
                !HudhudMind.isHardWord(w) && !HudhudMind.isSoftWord(w)
        }
        if (orphan.isEmpty()) return found
        val holders = names.filter { n -> n.id != found[0] && orphan.any { meetsExactly(it, n.name) } }.map { it.id }.distinct()
        return if (holders.isEmpty()) found else (holders + found[0])
    }

    private val PARTS = TextMemo<List<String>>(TextMemo.NAMES_CAP)
    private val FOLDS = TextMemo<Set<String>>(TextMemo.NAMES_CAP)
    private val TITLES_OF = TextMemo<Set<String>>(TextMemo.NAMES_CAP)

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

    /** A fold shorter than this never makes a word a title ([titleKey]): "Ch" folds to "k", as "k", "q" and "kh" do. */
    private const val MIN_TITLE_FOLD = 4

    /**
     * The real titles and honorifics a shop saves beside a name (Q3, 7 Dec 2026), each group one title in its Latin, Urdu, Hindi and
     * Bengali spellings, the first its one name. An explicit list, never "any word said beside a name": "pak" (pure, Pakistan; Indonesian
     * "Mr"), "mas" (Indonesian "brother"), "jaan", "kak" and "bang" are not in it. Not titles either: "Syed" (a family line, not a title)
     * and "Mia" (a given name). "Bhai" is listed so its spellings meet, but as a polite address it never narrows ([POLITE]).
     */
    internal val TITLE_GROUPS: List<List<String>> = listOf(
        listOf("haji", "hajji", "hajee", "haaji", "alhaj", "alhaaj", "حاجی", "حاجي", "الحاج", "हाजी", "হাজী"),
        listOf("ustad", "ustaad", "ustaadh", "ostad", "استاد", "उस्ताद", "ওস্তাদ"),
        listOf("master", "maaster", "ماسٹر", "मास्टर", "মাস্টার"),
        listOf("doctor", "dr", "daktar", "dakter", "ڈاکٹر", "डॉक्टर", "डाक्टर", "डॉ", "ডাক্তার"),
        listOf("malik", "malek", "ملک", "मलिक", "মালিক"),
        listOf(
            "chaudhry", "chaudhary", "choudhry", "chaudhri", "chohdri", "chaudri", "choudhary", "chaudhari", "ch",
            "چوہدری", "چودھری", "چوھدری", "चौधरी", "চৌধুরী"
        ),
        listOf("mian", "miyan", "میاں", "مياں", "मियां", "मियाँ", "মিয়া"),
        listOf("sheikh", "shaikh", "shaykh", "sheik", "شیخ", "شيخ", "शेख", "शेख़", "শেখ"),
        listOf("mistri", "mistry", "mistree", "مستری", "مستري", "मिस्त्री", "মিস্ত্রি"),
        listOf("sain", "saeen", "saien", "سائیں", "سائين", "साईं", "सांई"),
        listOf("baba", "بابا", "बाबा", "বাবা"),
        listOf("bhai", "bhaee", "بھائی", "भाई", "ভাই"),
        listOf("sir", "سر", "सर", "স্যার"),
        listOf("mr", "mister", "مسٹر", "मिस्टर", "মিস্টার"),
        listOf("maulana", "molana", "moulana", "mawlana", "مولانا", "मौलाना"),
        listOf("hafiz", "hafez", "حافظ", "हाफ़िज़", "हाफिज")
    )

    /** Every listed spelling, as [Hudhud.norm] writes it, to its title's one name. */
    private val TITLE_BY_SPELLING: Map<String, String> by lazy {
        val m = HashMap<String, String>()
        for (g in TITLE_GROUPS) for (w in g) Hudhud.norm(w).takeIf { it.isNotEmpty() }?.let { m[it] = g[0] }
        m
    }

    /** Every listed spelling's fold of [MIN_TITLE_FOLD] letters or more, to its title's one name. */
    private val TITLE_BY_FOLD: Map<String, String> by lazy {
        val m = HashMap<String, String>()
        for (g in TITLE_GROUPS) for (w in g) NameSearch.fold(Hudhud.norm(w)).takeIf { it.length >= MIN_TITLE_FOLD }?.let { m[it] = g[0] }
        m
    }
}

/**
 * Who a spoken entry names, for the Khata screen's own microphone (W2, 7 Dec 2026): it decided with the search's confident match
 * alone, so "Haji Adnan ko 500 diye" opened Haji Ahmad's page and "Adnan Kallay Wala ko 500 diye" offered the whole book with no
 * same-name narrowing (the owner's phone: five or six customers of one name, none of them told apart). Now the same steps as
 * Hudhud's entry: the search's sure pick (widened to a choice when the letters meet several names across scripts), else every name
 * near the best, else the names met across scripts ([Hudhud.acrossScriptsOf]); then the place, father's name, title and phone start
 * said ([HudhudQualifier.narrow]). One id: the man (his form still waits for the owner's Save); several: a choice, every one of them,
 * best first; none: nobody named. Pure: reads only what it is given (run it off the main thread: it reads the whole book).
 */
object SpokenParties {

    /** The people met and whether the Khata screen may open one form at once ([sure]) or must show the picker first. */
    class Met(val ids: List<Long>, val sure: Boolean)

    fun of(heard: String, names: List<Hudhud.Name>, words: List<String>): List<Long> = met(heard, names, words).ids

    /**
     * One man is [Met.sure] when the confident match, the cross-script bridge or the narrowing (place, father's name, title,
     * phone start) chose him; a single name that merely scored near the best, with nothing narrowing it, is not sure (review of
     * 85cd8d2, finding 3): the Khata microphone shows it first in the picker instead of opening his form.
     */
    fun met(heard: String, names: List<Hudhud.Name>, words: List<String>): Met {
        // The same names Hudhud's entry weighs (BC-2657): one met by his title alone ("Haji Adnan" and Haji Ahmad) is not offered. Where that leaves
        // nobody, the whole book is asked as before, so no man the microphone met is lost.
        val said = Hudhud.saidBook(names, heard)
        if (said !== names) metIn(heard, said, words).let { if (it.ids.isNotEmpty()) return it }
        return metIn(heard, names, words)
    }

    private fun metIn(heard: String, names: List<Hudhud.Name>, words: List<String>): Met {
        if (names.isEmpty()) return Met(emptyList(), false)
        // Last, a listed name word that is also a word of the language ("اول", "رفیق"), by the book alone (BC-776).
        val lettersMet: List<Long> by lazy { Hudhud.acrossScriptsOf(heard, names) }
        val across: List<Long> by lazy { lettersMet.ifEmpty { Hudhud.conceptNamedIds(heard, names) } }
        if (words.isEmpty()) return Met(across, across.size == 1)
        val confident = NameSearch.confidentMatch(names, words) { it.name }
        val near = if (confident == null) nearBest(names, words) else emptyList()
        // A word of another script names a man by its letters before the fold's sound or start (BC-937: "بہار" was Barkat).
        val found = confident?.let { sure ->
            Hudhud.exactOverNearOf(names, words, if (across.size > 1 && sure.id in across) across else listOf(sure.id))
        } ?: near.takeIf { it.isNotEmpty() }?.let { Hudhud.exactOverNearOf(names, words, it) }
            // The names met across scripts as Hudhud's entry weighs them (BC-945: "फरहान" was Faran here and nobody there).
            ?: lettersMet.takeIf { it.isNotEmpty() }?.let { Hudhud.exactOverNearOf(names, words, it) } ?: across
        // A word met across scripts, asked once per word over the whole book (the book's prepared forms are kept by Hudhud).
        val byWord = HashMap<String, Set<Long>>()
        fun acrossIds(w: String): Set<Long> = byWord.getOrPut(w) { Hudhud.acrossScriptsOf(w, names).toSet() }
        val ids = HudhudQualifier.narrow(
            names, words, found, HudhudQualifier.phoneStarts(heard),
            acrossName = { w, n -> scriptsDiffer(w, n.name) && n.id in acrossIds(w) },
            acrossText = { w, t -> scriptsDiffer(w, t) && Hudhud.acrossScriptsOf(w, listOf(Hudhud.Name(-1L, t))).isNotEmpty() }
        )
        // One name near the best and nothing else said of him. Several near the best that a word of another script's letters narrowed
        // to one ([Hudhud.exactOverNearOf], BC-946: "ফারহান" with Farhan and Farhana) is the man Hudhud's entry drafts: sure.
        val onlyNear = confident == null && near.size == 1 && ids == found && ids.size == 1
        return Met(ids, ids.size == 1 && !onlyNear)
    }

    /**
     * Every name the said words recognise (not merely come near) and that scores close to the best — all of them, however many:
     * best first, then by name, then by id (Hudhud's own rule for an entry, BC-754).
     */
    internal fun nearBest(names: List<Hudhud.Name>, words: List<String>): List<Long> {
        val scored = NameSearch.scoreSpoken(names, words) { it.name }.filter { it.strongHits > 0 }
        val best = scored.firstOrNull()?.score ?: return emptyList()
        if (best <= 0.0) return emptyList()
        return scored.takeWhile { it.score >= best * NEAR_BEST }
            .sortedWith(compareByDescending<NameSearch.Scored<Hudhud.Name>> { it.score }.thenBy { it.item.name.lowercase() }.thenBy { it.item.id })
            .map { it.item.id }.distinct()
    }

    /**
     * Only a Latin word and a word of a name in other letters (or the other way round) can meet across scripts: the cheap question
     * first, so a Latin sentence against a Latin book never asks the bridge.
     */
    private fun scriptsDiffer(w: String, name: String): Boolean {
        val l = latin(w)
        return HudhudQualifier.parts(name).any { latin(it) != l }
    }

    private fun latin(s: String): Boolean = s.none { it in '\u0600'..'\u06FF' || it in '\u0900'..'\u09FF' }

    /** How near the best a name must score to be offered ([nearBest]): Hudhud's own measure. */
    private const val NEAR_BEST = 0.6
}
