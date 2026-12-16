package com.innovation313.roshankhata.data

/**
 * The golden gate (plan section 15.5, item 3): before a word the owner confirmed becomes an alias, about two hundred invented
 * sentences ([HudhudGolden.rows]) are read WITH it, against a small invented book; if any of them reads differently from its kept
 * reading, the alias is refused ([AliasBook.Result.Harmful]). A word of the language taken for somebody's name ("ko", "bhai",
 * "sale", "the") would change those sentences, so it can never be learnt, whatever was tapped.
 *
 * It runs on the device, reads nothing of the shop (the book here is [HudhudGolden]'s own) and sends nothing anywhere. It reads
 * every row, so it is called off a screen's own thread ([AliasStore.confirm]).
 */
object HudhudAliasGate {

    /** [safe]: no row changed. [checked]: rows read; [changed]: rows that read differently; [example]: the first of them. */
    data class Verdict(val safe: Boolean, val checked: Int, val changed: Int, val example: String? = null)

    /**
     * Whether [said] (as [AliasBook.normalise] writes it) may stand for a row of [kind]. It is tried as an alias of the golden
     * book's own spare row ([HudhudGolden.SPARE_PARTY], [HudhudGolden.SPARE_GOODS], rows no sentence names). [full] false reads
     * only the rows that say the word: the others are read by the very same path with or without an alias ([Hudhud.gated] returns
     * the plain reading when no alias is said), so their readings cannot change — for a caller that has run [selfCheck] once.
     */
    fun check(said: String, kind: AliasKind, full: Boolean = true): Verdict {
        val norm = AliasBook.normalise(said)
        if (norm.isEmpty()) return Verdict(false, 0, 0, null)
        // BC-1061: a word of the language is never read as a man at all ([HudhudAlias.resolve] refuses it at every use), so the rows
        // could not show its harm any more; the gate says its no outright, with the word as the example.
        if (AliasBook.plainWords(norm)) return Verdict(false, 0, 1, norm)
        // D15-08: a crop word is never a customer's alias.
        if (kind == AliasKind.PARTY && AliasBook.cropWords(norm)) return Verdict(false, 0, 1, norm)
        val target = if (kind == AliasKind.PARTY) HudhudGolden.SPARE_PARTY else HudhudGolden.SPARE_GOODS
        val alias = Alias(1L, kind, target.id, norm, norm, target.name, 0L, 0L, 0L, true)
        val aliases = listOf(alias)
        var checked = 0
        var changed = 0
        var example: String? = null
        for ((sentence, kept) in HudhudGolden.rows) {
            if (!full && !HudhudAlias.said(sentence, aliases)) continue
            checked++
            val got = try {
                HudhudGolden.shown(Hudhud.understand(sentence, HudhudGolden.names, emptyList(), null, HudhudGolden.goods, null, emptyList(), aliases))
            } catch (e: Exception) {
                "EXC"
            }
            if (got != kept) { changed++; if (example == null) example = sentence }
        }
        return Verdict(changed == 0, checked, changed, example)
    }

    /** [selfCheck] came back empty once in this run of the app ([quick]); never set back, never set by a failed check. */
    @Volatile
    private var sound = false

    /**
     * [check] in its quick mode, kept to [full]'s precondition (wired 14 Dec 2026 for the phone, P155-3 pending a phone measurement):
     * the first call of a run of the app reads the whole set with no alias ([selfCheck]); once that reads as kept, only the rows
     * that say the word are read. An engine whose set does not read as kept (a model not loaded) is checked in full every time, so
     * it refuses rather than passes. Seconds the first time: never on a screen's own thread.
     */
    fun quick(said: String, kind: AliasKind): Verdict {
        if (!sound) {
            if (selfCheck().isNotEmpty()) return check(said, kind, full = true)
            sound = true
        }
        return check(said, kind, full = false)
    }

    /**
     * BC-1061 (14 Dec 2026, the independent review's C1): the golden rows only catch a word they happen to say. "bank", "khad",
     * "qarz", "kul udhaar", "kal ka" are said by none of them and passed, and then turned "bank mein kitna hai" or "kul udhaar kitna
     * hai" into one customer's balance. So the word is first read ALONE, in a book with nobody and nothing in it, in the frames a
     * name is said in: whose balance, money given to, money got from (aaye, mile), when he pays, how much (a product: its stock,
     * its price). A word that
     * is free to be somebody's reads there as a name nobody holds — "whose?" is asked, the draft has nobody and exactly these words
     * as its name. A word that MEANS something reads otherwise (the drawer, the shop's total, a product asked for, a day's figure)
     * and is refused. The frames are in the word's own script. Returns the first frame that read as something, or null.
     * Asked by [AliasBook.add] before the golden rows, on the words that are not the row's own name.
     */
    internal fun means(norm: String, kind: AliasKind): String? {
        val span = norm.split(' ').filter { it.isNotEmpty() }
        val all = frames(norm, kind)
        for ((i, frame) in all.withIndex()) {
            val read = try {
                Hudhud.understand(frame, emptyList(), emptyList(), null, emptyList(), null, emptyList())
            } catch (e: Exception) {
                return frame
            }
            val sure = (read as? Hudhud.Ask.Guessed)?.ask ?: read
            val rule = if (kind == AliasKind.PARTY) PARTY_RULES[i] else Rule.WHOSE
            when (rule) {
                // "<word> ka stock" of a man: refused only when the word is read as goods asked for ("khad ka stock": which
                // fertiliser?). A nickname is not understood there at all, or falls to the shelf; neither is a meaning.
                Rule.GOODS -> if (read !is Hudhud.Ask.Guessed && (sure is Hudhud.Ask.NeedGoods || sure is Hudhud.Ask.Goods)) return frame
                // "X kitna hai" says no only on a reading it is sure of: a nickname with a describing word ("kala seth kitna hai")
                // is only guessed to be the shop's figure, and such a nickname is kept today; "kul udhaar kitna hai" is the figure.
                // BC-1397 (16 Dec 2026, batch H): "sure" by the rules too — a sense's certainty alone is re-rolled by every retrain (window 4's
                // candidate was sure "kala seth kitna hai" and "mithu kitna hai" were the shop's figure and refused the shop's own nicknames).
                Rule.SURE -> if (read !is Hudhud.Ask.Guessed && rulesMean(frame) && !asksWhichOrAddress(sure, read, kind, span, frame)) return frame
                Rule.WHOSE -> if (!asksWhichOrAddress(sure, read, kind, span, frame)) return frame
            }
        }
        return null
    }

    /**
     * The frame's reading asked whose, or took the word for one Hudhud is called by ("dost ka balance", "ustad ka balance", "master ji
     * ka balance": a friend, a master addressed). An address is no meaning of the ledger, and a kept word never speaks over it
     * ([HudhudAlias.asksWhich] is false there), so "ustad ko 500 diye" may still name the mechanic the shop calls Ustad.
     */
    private fun asksWhichOrAddress(sure: Hudhud.Ask, read: Hudhud.Ask, kind: AliasKind, span: List<String>, frame: String): Boolean {
        if (kind == AliasKind.PARTY && sure is Hudhud.Ask.Chat && sure.talk == Hudhud.Talk.ADDRESS) return true
        val owned = frame.split(' ').getOrNull(span.size)?.let { Hudhud.norm(it) in HudhudAlias.OF } == true
        return HudhudAlias.asksWhich(read, kind, span, owned)
    }

    /** The rules alone read [frame] as something asked (no unknown, no "whose?", no talk): the word means something there. */
    private fun rulesMean(frame: String): Boolean {
        val r = Hudhud.byRules(frame, emptyList(), emptyList(), null, emptyList())
        return r != Hudhud.Ask.Unknown && r !is Hudhud.Ask.NeedName && r !is Hudhud.Ask.Chat && r !is Hudhud.Ask.NeedGoods
    }

    private enum class Rule { WHOSE, SURE, GOODS }

    /** By position in each script's party frames: whose balance, given to, came from (aaye, mile), when he pays, how much, his "stock". */
    private val PARTY_RULES = listOf(Rule.WHOSE, Rule.WHOSE, Rule.WHOSE, Rule.WHOSE, Rule.WHOSE, Rule.SURE, Rule.GOODS)

    /**
     * The sentences a candidate is read in, in its own script ([means]): a man's, then a product's. The brief of the review's C1:
     * "X ka balance", "X ko 500 diye", "X se 500 aaye", "X kitna hai", "X ka stock" (and "se 500 mile", "kab dega"; a product's
     * stock and rate).
     */
    internal fun frames(norm: String, kind: AliasKind): List<String> {
        val c = norm.firstOrNull { it.isLetter() } ?: return emptyList()
        val block = Character.UnicodeBlock.of(c)
        val forms = when {
            block == Character.UnicodeBlock.DEVANAGARI ->
                if (kind == AliasKind.PARTY) listOf("%s का बैलेंस", "%s को 500 दिए", "%s से 500 आए", "%s से 500 मिले", "%s कब देगा", "%s कितना है", "%s का स्टॉक")
                else listOf("%s का स्टॉक", "%s का रेट")
            block == Character.UnicodeBlock.ARABIC || block == Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_A ||
                block == Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_B ->
                if (kind == AliasKind.PARTY) listOf("%s کا بیلنس", "%s کو 500 دیے", "%s سے 500 آئے", "%s سے 500 ملے", "%s کب دے گا", "%s کتنا ہے", "%s کا اسٹاک")
                else listOf("%s کا اسٹاک", "%s کا ریٹ")
            else ->
                if (kind == AliasKind.PARTY) listOf("%s ka balance", "%s ko 500 diye", "%s se 500 aaye", "%s se 500 mile", "%s kab dega", "%s kitna hai", "%s ka stock")
                else listOf("%s ka stock", "%s ka rate")
        }
        return forms.map { it.replace("%s", norm) }
    }

    /** The golden set read with no alias: the rows that do not read as kept (none on a sound engine with its model loaded). */
    fun selfCheck(): List<String> = HudhudGolden.rows.filter { (sentence, kept) ->
        val got = try {
            HudhudGolden.shown(Hudhud.understand(sentence, HudhudGolden.names, emptyList(), null, HudhudGolden.goods, null, emptyList()))
        } catch (e: Exception) {
            "EXC"
        }
        got != kept
    }.map { it.first }
}
