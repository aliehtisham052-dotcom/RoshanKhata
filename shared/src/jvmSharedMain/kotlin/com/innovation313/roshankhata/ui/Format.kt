package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.UnitWords
import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.EntryItem

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.Currency

object Format {

    private val dateTimeFmt get() = DateWords.formatter("d MMM yyyy, h:mm a")
    private val dateOnlyFmt get() = DateWords.formatter("d MMM yyyy")

    /**
     * Seal a figure that must read left-to-right — a phone number above
     * all — before it goes into a translated sentence.
     *
     * In Urdu, Sindhi, Arabic and Persian the sentence runs right-to-left,
     * and a run of digits split by spaces is reordered piece by piece:
     * "0300 1234567" shows as "1234567 0300", "+92 300 7654321" as
     * "7654321 300 92+". (Checked with the Unicode bidi algorithm, and it is
     * exactly what the owner's Urdu screenshot showed.) Wrapped, the number
     * keeps its own order inside any sentence; in English nothing changes.
     */
    fun ltr(text: String): String = BidiWrap.ltr(text)

    /**
     * A name dropped into a translated sentence, isolated so that brackets
     * or Latin letters in it — "(Pappu)Touseef" inside an Urdu line — are
     * laid out by the name's own direction and do not flip around it.
     */
    fun isolate(text: String): String = BidiWrap.auto(text)

    /**
     * Facts put on one line with a dot between them: "DAP · 5 bag · Batch EM-2410" (BC-2850, 23 Dec 2026).
     *
     * In a line that runs right to left a bare dot does not hold its neighbours apart: a figure after a Latin word joins
     * that word, so the Urdu register read "5 batch · bag EM-2410" and the batch, the bill, the expiry and the quantity
     * wore each other's words. Here each part is sealed in its own direction ([isolate]), and the line opens in the
     * page's direction even when its first word is Latin (the mark [isolate] sets before one). Where the app is read left to right the text is exactly
     * the parts and the dots, whatever script a name is in.
     *
     * For what is shown, printed or sent. What is stored or read back by the app stays a bare join. A line that
     * must be cut to a width goes through [dottedCut], so the cut never takes a seal's closing mark.
     */
    fun dotted(parts: Iterable<String>, dot: String = DOT): String {
        if (!DateWords.readsRightToLeft()) return parts.joinToString(dot)
        return parts.joinToString(dot) { if (it.isBlank()) it else isolate(it) }
    }

    /**
     * [dotted], kept to the room [cut] allows; [cut] gives back a text that fits as it is, and shortens one that does not.
     * Read left to right, the whole line is cut as it always was. Read right to left, the last part that has room is
     * shortened first and sealed after, so every part on the paper is closed.
     */
    fun dottedCut(parts: List<String>, dot: String = DOT, cut: (String) -> String): String {
        val whole = dotted(parts, dot)
        if (!DateWords.readsRightToLeft()) return cut(whole)
        fun fits(line: String) = cut(line) == line
        if (fits(whole)) return whole
        for (last in parts.indices.reversed()) {
            val part = parts[last]
            val bare = unsealed(part)
            val size = bare.codePointCount(0, bare.length)
            fun line(points: Int): String {
                val kept = if (points == size) part else bare.substring(0, bare.offsetByCodePoints(0, points)).trimEnd()
                return dotted(parts.subList(0, last) + (kept + "\u2026"), dot)
            }
            // The longest start of this part that fits; with none, the part before it is the last one.
            var low = 0
            var high = size
            while (low < high) {
                val middle = (low + high + 1) / 2
                if (fits(line(middle))) low = middle else high = middle - 1
            }
            if (low > 0) return line(low)
        }
        return "\u2026"
    }

    /** A line that was cut to its room: a seal the cut left open is closed at its end. Any other line is returned as it is. */
    fun closed(line: String): String = if (openSeals(line).isEmpty()) line else carried(listOf(line)).single()

    /**
     * The lines one text was broken into, each whole in itself: a seal that a break cut in two is closed at the end of
     * its line and opened again on the next. A text without seals (every one read left to right) is returned as it is.
     */
    fun carried(lines: List<String>): List<String> {
        if (lines.none { openSeals(it).isNotEmpty() }) return lines
        var open = ""
        return lines.map { line ->
            val started = if (open.isEmpty()) line else (if (open[0] == LRE) RLM else "") + open + line
            open = openSeals(started)
            // Closed as [isolate] closes one: the page's own direction stands again after it.
            if (open.isEmpty()) started else started + PDF.toString().repeat(open.length) + if (open[0] == LRE) RLM else ""
        }
    }

    /** The seals opened in [line] and not closed in it, outermost first. */
    private fun openSeals(line: String): String {
        val open = StringBuilder()
        for (ch in line) when (ch) {
            LRE, RLE -> open.append(ch)
            PDF -> if (open.isNotEmpty()) open.setLength(open.length - 1)
        }
        return open.toString()
    }

    private const val LRE = '\u202A'
    private const val RLE = '\u202B'
    private const val PDF = '\u202C'
    private const val RLM = "\u200F"
    private const val DOT = " \u00b7 "

    /** [text] without the unseen direction marks: for a file, and for a part before it is shortened. */
    fun unsealed(text: String): String = if (text.none { it in SEALS }) text else text.filterNot { it in SEALS }

    private const val SEALS = "\u200E\u200F\u202A\u202B\u202C\u202D\u202E\u2066\u2067\u2068\u2069"

    /**
     * A party's name on its own line — the list row, the customer screen,
     * the follow-up and promotion lists.
     *
     * Most names carry letters, and letters settle their own direction, so
     * they are returned untouched. A name that is nothing but a number — a
     * contact saved as "+923001234567", which the ? avatar marks — has no
     * letter to say which way it runs, and on an Urdu, Sindhi or Arabic
     * screen the paragraph's own direction takes over: the "+" is pushed to
     * the end and the owner reads "923001234567+". (The phone line under it
     * was already right, because its TextView is pinned LTR; the name's
     * cannot be, or every Urdu name would sit on the wrong side.) So a name
     * without a letter is wrapped LTR the way [ltr] wraps a figure.
     *
     * So is a mark at either end of a name (BC-2831, 23 Dec 2026): the full stop of "Sample Seeds Co." belongs to no
     * language, and in a line that runs right to left it went to the front, ".Sample Seeds Co". Such a name is kept in
     * its own direction, as [isolate] keeps one inside a sentence. Every other name is returned as it is.
     */
    fun name(text: String): String = when {
        text.none { it.isLetter() } -> ltr(text)
        noSide(text.codePointAt(0)) || noSide(text.codePointBefore(text.length)) -> isolate(text)
        else -> text
    }

    /** A character with no direction of its own: a full stop, a bracket, an ampersand. Letters, their marks and digits have one. */
    private fun noSide(code: Int): Boolean = !Character.isLetterOrDigit(code) &&
        Character.getDirectionality(code) != Character.DIRECTIONALITY_LEFT_TO_RIGHT &&
        Character.getType(code).toByte() !in listOf(Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK)

    /**
     * A figure shown alone with its sign ("\u2212 Rs 500"), in the order it is written on every page (BC-2830, 23 Dec
     * 2026; the computer's BC-2585): a plus or minus has no direction of its own, so in an Urdu page it went after the
     * figure, "Rs 500 \u2212". Text that holds a word of a right-to-left language is left as it is.
     */
    fun figure(text: String): String =
        if (text.any {
                val d = Character.getDirectionality(it)
                d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
            }) text else ltr(text)

    /**
     * One or two letters for a customer's avatar — the only copy of this
     * rule, used by the list and by the party screen alike.
     *
     * A bracketed tag is set aside first: "(Pappu)Touseef Ahmed" is Touseef
     * Adnan from Shari, so TA, not "(A" — the bracket itself used to be
     * taken as the first letter. Only letters count, so "M. Ashraf" is MA
     * and "123 Traders" is T. If the tag is all there is, it is used.
     */
    fun initials(name: String): String {
        fun pick(text: String): String? {
            val words = text.split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))
                .map { w -> w.filter { it.isLetter() } }
                .filter { it.isNotEmpty() }
            if (words.isEmpty()) return null
            return (words[0].take(1) + (words.getOrNull(1)?.take(1) ?: "")).uppercase()
        }
        val untagged = name.replace(Regex("\\([^)]*\\)|\\[[^\\]]*]"), " ")
        return pick(untagged) ?: pick(name) ?: "?"
    }

    // [sign]: another shop's own sign, for a figure read from a shop that is not open (23 Oct 2026).
    fun money(value: Double, sign: String = Currency.symbol): String {
        val decimals = Currency.decimals(sign)
        // The sign is the shop's own choice (Profile → Currency); see [Currency].
        // A fraction is printed to the currency's own decimals (21 Oct 2026): 3 for KWD/BHD/OMR, none for IRR/Rp.
        // Rounded to those decimals BEFORE asking whether it is whole (3 Nov 2026 audit, M05): a residue of a
        // sum (2e-14) printed "Rs 0.00", and 3750.9999999 printed "Rs 3,751.00" where 3,751 reads as written.
        val figure = if (!value.isFinite()) "%,.${decimals}f".format(Digits.FIGURES, abs(value)) else {
            val rounded = java.math.BigDecimal.valueOf(abs(value)).setScale(decimals, java.math.RoundingMode.HALF_UP)
            if (decimals == 0 || rounded.signum() == 0 || rounded.stripTrailingZeros().scale() <= 0) "%,.0f".format(Digits.FIGURES, rounded)
            else "%,.${decimals}f".format(Digits.FIGURES, rounded)
        }
        return "$sign " + groupedForReader(figure)
    }

    /**
     * [money] sealed left-to-right with [ltr], for a figure dropped into a
     * translated sentence (29 Oct 2026, the cleanup: four screens each wrote
     * `Format.ltr(Format.money(v))` as a private one-liner). In Urdu, Sindhi,
     * Arabic and Farsi "Rs 1,250" inside an RTL line otherwise lands as
     * "1,250 Rs" or splits around the words beside it. The sign is dropped
     * as [money] drops it; a caller that wants a minus adds its own.
     * The sign and its number never part at a line's end ([unbroken]). A message sent to another person is written with
     * `ltr(money(v))`, which keeps the ordinary space.
     */
    fun moneyLtr(value: Double, sign: String = Currency.symbol): String = inText(money(value, sign))

    /** A figure with its sign, sealed and unbreakable, for a place inside a line of words: [unbroken] under [ltr]. */
    fun inText(figure: String): String = ltr(unbroken(figure))

    /**
     * [figure] with no place a line can end inside it (BC-2981, 23 Dec 2026): [money] writes an ordinary space, so in a
     * sentence at large letters "Rs" stayed at one line's end and its number began the next. The space becomes a
     * no-break one, between a plus or minus and the sign too.
     */
    fun unbroken(figure: String): String = figure.replace(' ', '\u00A0')

    /**
     * Indonesian groups thousands with a dot and marks the decimal with a
     * comma (21 Oct 2026, the nine-language review): "Rp 1,500" reads there
     * as one and a half. Every other language keeps 1,500.00. The digits
     * stay 0-9 either way; only the two marks trade places.
     */
    // One rule with what is typed (Digits.decimalComma, 25 Nov 2026, the covering array): an Indonesian shop with the
    // app in English read "1.250,50" typed but printed "Rp 1,250.50".
    private fun groupedForReader(figure: String, locale: Locale = Locale.getDefault()): String =
        if (com.innovation313.roshankhata.data.Digits.decimalComma(locale)) {
            figure.map { when (it) { ',' -> '.'; '.' -> ','; else -> it } }.joinToString("")
        } else figure

    /**
     * A figure that carries a minus when it IS one, and nothing when it is not.
     *
     * [money] drops the sign on purpose, and everywhere in the ledger that is
     * right: a khata row says which way the money goes in words beside it, so
     * printing a minus as well would say it twice and invite the reader to
     * apply it twice. The calculator has no such words. There 75 − 80 is
     * simply −5, and showing it as 5 is not a formatting choice, it is the
     * wrong answer.
     *
     * No "+" on positives, unlike [signedTotal]: a calculator that answers
     * "+ Rs 155" is announcing a direction nobody asked about.
     *
     * The minus is U+2212, the same character the expression line and the
     * cashbook rows already use, not a hyphen.
     */
    fun signedIfNegative(value: Double): String =
        // Money's half-paisa line (3 Nov 2026 audit): a residue of -2e-14 printed "− Rs 0".
        if (com.innovation313.roshankhata.data.Money.isNegative(value)) "\u2212 ${money(value)}" else money(value)

    /**
     * A plain in-minus-out total, carrying its arithmetic sign.
     *
     * Deliberately NOT [customerBalance], which inverts the sign because a
     * khata balance is read from the shopkeeper's side. A cashbook net is not
     * a balance owed by anyone — it is money in less money out, and it means
     * exactly what the arithmetic says. Inverting it here would turn a
     * shortfall into a surplus on screen.
     *
     * The minus is U+2212, matching the sign the cashbook rows already use,
     * rather than a hyphen that reads as a dash at a glance.
     */
    fun signedTotal(value: Double): String = when {
        // Money's half coin (BC-3057): 0.10 + 0.20 in and 0.30 out showed "+ Rs 0" as the cashbook's net.
        com.innovation313.roshankhata.data.Money.isPositive(value) -> "+ ${money(value)}"
        com.innovation313.roshankhata.data.Money.isNegative(value) -> "− ${money(value)}"
        else -> money(value)
    }

    // signedTotalColourOnDark(value): a colour resource, app ui/FormatColours.kt.

    /**
     * A customer balance with its sign, the shopkeeper's way round.
     *
     * A positive balance means the customer owes the shop — money the owner has
     * to collect — and shows as "- Rs X". A negative balance means the shop owes
     * the customer and shows as "+ Rs X". This is the opposite of a bank
     * statement, and deliberately so: it matches how a dukandaar reads their
     * own khata, and how the apps they already use present it.
     */
    fun customerBalance(value: Double): String {
        val amount = money(value)
        return when {
            // Money.isPositive / isNegative rather than > 0 and < 0. A settled
            // ledger can sit a millionth of a paisa off zero, and the plain
            // comparison put a minus sign in front of a customer who owed
            // nothing — on a figure that printed as Rs 0.
            Money.isPositive(value) -> "- $amount"
            Money.isNegative(value) -> "+ $amount"
            else -> amount
        }
    }

    /**
     * A customer balance as a plain amount, no sign (8 Nov 2026, the owner's phone: the customer page read
     * "- Rs 800" over "You will get", a minus beside the words that say the customer owes). The side's words
     * ([balanceSideWord]) and the colour say which way it runs, as the computer's customer page, the receipt and
     * the statement already do; a sign beside them can only contradict them. Settled is the plain zero amount.
     */
    fun customerBalanceBare(value: Double): String =
        when {
            Money.isNegative(value) -> money(-value)
            Money.isPositive(value) -> money(value)
            else -> money(0.0)
        }

    // customerBalanceColour(value): a colour resource, app ui/FormatColours.kt.

    fun dateTime(millis: Long): String = dateInLine(dateTimeFmt.format(Date(millis)))

    fun dateOnly(millis: Long): String = dateInLine(dateOnlyFmt.format(Date(millis)))

    /**
     * A date (or a clock time) that stays in one piece beside Latin letters (BC-2760, 23 Dec 2026).
     *
     * An Urdu date begins with a figure, and a figure has no direction of its own: after a Latin name it joined the
     * name, so "Test Supplier · 22 نومبر 2026" was drawn with 22 beside the name and its month across the line. The
     * unseen right-to-left mark in front makes the day belong to its own month. Where the app is read left to right
     * the text is returned untouched, so nothing there changes.
     */
    fun dateInLine(date: String): String =
        if (DateWords.readsRightToLeft() && date.firstOrNull()?.isDigit() == true) "\u200F" + date else date

    /** A date in [pattern], as [dateOnly] and [dateTime] give theirs: in one piece beside Latin letters. */
    fun dateIn(pattern: String, millis: Long): String = dateInLine(DateWords.format(pattern, millis))

    /**
     * The same stamp for a customer statement, minus a midnight time.
     *
     * An entry saved with only a date lands on 00:00, and printing
     * "12:00 AM" beside it states a time of day nobody recorded. Every real
     * time of day still prints.
     */
    fun statementStamp(millis: Long): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        val midnight = cal.get(java.util.Calendar.HOUR_OF_DAY) == 0 &&
            cal.get(java.util.Calendar.MINUTE) == 0
        return if (midnight) dateOnly(millis) else dateTime(millis)
    }

    /**
     * "5 bag — Urea", or just "Urea" if no quantity was given.
     * Returns null when nothing was recorded, so the caller can hide the row.
     */
    /**
     * An entry's goods lines as one line of text, in the order they were
     * typed. A single line reads exactly as an entry's goods always have.
     * Null when no line records anything — a money-only entry.
     */
    fun goods(items: List<EntryItem>): String? {
        val parts = items.mapNotNull { goods(it.itemName, it.quantity, it.unit) }
        return if (parts.isEmpty()) null else dotted(parts, "  ·  ")
    }

    fun goods(itemName: String?, quantity: Double?, unit: String?): String? {
        val item = itemName?.trim().orEmpty()
        if (item.isEmpty() && quantity == null) return null

        val qtyPart = quantity?.let { q ->
            // Grouped as the reader groups, as [money] is (23 Oct: Indonesian "1,500 karung" beside
            // "Rp 1.500" read as one and a half).
            val n = qtyFigure(q)
            // The unit in the app's language; what is saved is its key.
            val u = UnitWords.counted(unit, q)
            if (u.isEmpty()) n else "$n $u"
        }

        return when {
            qtyPart != null && item.isNotEmpty() -> "$qtyPart — $item"
            qtyPart != null -> qtyPart
            else -> item
        }
    }

    /**
     * A quantity's figure: whole, or two decimals as it always read, and a third where it has one (a gram, a millilitre). Cut to two,
     * 0.125 kg at 800 = 100 printed as "0.13 kg" on the invoice while the counter's receipt said 0.125 (BC-3055). Less than half a gram
     * shows its six places ([com.innovation313.roshankhata.data.Units.QTY_DECIMALS]), never "0.00".
     */
    private fun qtyFigure(q: Double): String {
        if (q % 1.0 == 0.0 || !q.isFinite()) return groupedForReader("%,.0f".format(Digits.FIGURES, q))
        val exact = java.math.BigDecimal.valueOf(q)
        val cut = exact.setScale(3, java.math.RoundingMode.HALF_UP).let { if (it.signum() == 0) exact.setScale(6, java.math.RoundingMode.HALF_UP) else it }
        val places = if (cut.signum() == 0) 2 else cut.stripTrailingZeros().scale().coerceAtLeast(2)
        return groupedForReader("%,.${places}f".format(Digits.FIGURES, cut))
    }

    /** A percent as printed: the reader's decimal mark ("11,5" in Indonesian), no grouping (8 Nov 2026 review, m78). */
    fun percent(value: Double): String = groupedForReader(plain(value))

    /** Bare number for an input field — no currency symbol, no thousands separator. */
    fun plain(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString()
        // Never E-notation (3 Nov 2026 audit, M42): a fraction of ten million or more pre-filled an edit box as
        // "1.23456785E7".
        else if (value.isFinite()) java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        else value.toString()

    /** A measured time or an estimate: two decimals are enough ("0.38 h", "about 0.03 bags a day"); what is less than that is not made nothing. */
    fun rough(value: Double): Double = (Math.round(value * 100.0) / 100.0).let { if (it == 0.0) value else it }

    /**
     * Quantity and unit alone — "5 bottles", "12.5 litre".
     *
     * Separate from goods(), which folds the item name in too. On a supplier
     * bill the product is already shown on its own line, so goods() would print
     * it twice.
     */
    fun qty(quantity: Double, unit: String?): String {
        // Grouped as the reader groups, as [money] is (23 Oct, Indonesian).
        val n = qtyFigure(quantity)
        val u = UnitWords.counted(unit, quantity)
        return if (u.isEmpty()) n else "$n $u"
    }
}

/** These parts on one line with a dot between them, each in its own direction: [Format.dotted]. */
fun Iterable<String>.dotted(dot: String = " \u00b7 "): String = Format.dotted(this, dot)

/**
 * Two facts with a dot between them, each in its own direction: `name dot amount` is `name + " · " + amount` read left to
 * right, and [Format.dotted] read right to left. A fact that is not there (null) leaves the line as it is. The word binds
 * looser than `+`, so what is added up on either side of it is one fact.
 */
infix fun String.dot(next: Any?): String = if (next == null) this else Format.dotted(listOf(this, next.toString()))

/** [dot] with the wider gap the papers and the screens' second lines use. */
infix fun String.wideDot(next: Any?): String = if (next == null) this else Format.dotted(listOf(this, next.toString()), "  \u00b7  ")
