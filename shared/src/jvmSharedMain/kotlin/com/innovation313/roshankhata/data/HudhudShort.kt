package com.innovation313.roshankhata.data

/**
 * What of an answer is shown at first (BC-1560, spec S3, 24 Dec 2026), one rule for the phone and Windows. The heading and the big
 * figure always; then lines up to the budgets of S3 (three texts, 240 letters; an explanation eight and 700); the rest opens in
 * place under "Details". Rows are never cut: they are the answer itself.
 *
 * Never folded: a warning (a CARE card), a choice to be made, a greeting or small talk, a money line on one person's card, the owner's own note, and a
 * single short line (a button to hide one line costs what the line costs).
 */
object HudhudShort {

    /** [lines]: shown at first; [folded]: how many lines (or the rest of a long one) wait behind "Details"; 0: the card is whole. */
    data class Part(val lines: List<String>, val folded: Int)

    private const val TEXTS = 3
    private const val TEXTS_LONG = 8
    private const val LETTERS = 240
    private const val LETTERS_LONG = 700
    private const val LINE = 200
    private const val LINE_LONG = 330
    private val SENTENCE_END = Regex("(?<=[.!?\u06D4\u0964\u061F])\\s+")
    private val MONEY = Regex("(Rs|\u0631\u0648\u067E|\u20A8|\u20B9)\\.?[\\s\u00A0]?\\p{Nd}")

    fun of(label: String?, lines: List<String>, ask: Hudhud.Ask?, care: Boolean, choice: Boolean, person: Boolean): Part {
        val whole = Part(lines, 0)
        val asked = (ask as? Hudhud.Ask.Guessed)?.ask ?: ask
        if (lines.isEmpty() || care || choice || asked is Hudhud.Ask.DidYouMean || asked is Hudhud.Ask.Chat ||
            // What the owner wrote himself is told as he wrote it; a number kept in it is only shown, and he says so.
            asked is Hudhud.Ask.Person && asked.facet == Hudhud.Facet.NOTE) return whole
        val long = asked is Hudhud.Ask.Help || asked is Hudhud.Ask.Knowledge || asked is Hudhud.Ask.About || asked == Hudhud.Ask.Abilities ||
            asked is Hudhud.Ask.Why || asked is Hudhud.Ask.Shop || asked is Hudhud.Ask.Paper || asked is Hudhud.Ask.Automations
        val texts = (if (long) TEXTS_LONG else TEXTS) - (if (label == null) 0 else 1)
        val letters = (if (long) LETTERS_LONG else LETTERS) - (label?.length ?: 0)
        val one = if (long) LINE_LONG else LINE
        var used = 0
        var fit = 0
        while (fit < lines.size && fit < texts && lines[fit].length <= one && used + lines[fit].length <= letters) used += lines[fit++].length
        if (fit == lines.size) return whole
        // Over by one line only, and short enough: the line stays.
        if (fit == lines.size - 1 && lines.last().length <= one && used + lines.last().length <= letters) return whole
        val shown: List<String>
        val folded: Int
        if (fit > 0) {
            shown = lines.take(fit)
            folded = lines.size - fit
        } else {
            // The first line alone is past the budget: its first sentences; one long sentence stays whole.
            val head = StringBuilder()
            for (s in lines[0].split(SENTENCE_END)) {
                if (head.isNotEmpty() && head.length + 1 + s.length > minOf(one, letters)) break
                if (head.isNotEmpty()) head.append(' ')
                head.append(s)
            }
            val cut = head.length < lines[0].trim().length
            shown = listOf(if (cut) head.toString() else lines[0])
            folded = (if (cut) 1 else 0) + lines.size - 1
        }
        if (folded == 0 || person && lines.drop(shown.size).any { MONEY.containsMatchIn(it) }) return whole
        return Part(shown, folded)
    }
}
