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
