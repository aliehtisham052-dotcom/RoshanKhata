package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.Digits

/**
 * A tiny, safe arithmetic evaluator for amount fields, so the owner can type
 * "500+300" or "1200-150" or "12*40" straight into the box and have it total
 * itself — the sum they'd otherwise do on a separate calculator first.
 *
 * It handles + - * / with correct precedence and decimals, and nothing else:
 * no variables, no functions, no code. Anything it can't parse returns null,
 * and the caller falls back to a plain number. This is deliberately not a
 * general expression engine — a ledger only ever needs four operators.
 */
object Calc {

    /**
     * Evaluate an expression that may contain percentages and the pad's own
     * symbols, and is otherwise [eval]'s business.
     *
     * This is what every amount field and the calculator screen should call.
     * [eval] itself is left alone: it is the same four-operator evaluator it
     * always was, and percentages are rewritten into plain arithmetic before
     * it ever sees them.
     */
    fun evalPad(input: String): Double? = eval(resolvePercent(normalize(input)))

    /**
     * Evaluate a pad expression as an AMOUNT — a magnitude, never a sign.
     *
     * Every amount box in the app (Khata entry, Cashbook, Cheques, Plans) is
     * a scratch pad for reaching a total, not a signed ledger figure: which
     * way the money moves is chosen elsewhere (I Gave/I Got, Income/Expense,
     * Received/Issued), same as [Format.money] already drops the sign when
     * IT prints an amount, for the same reason.
     *
     * Typed in the natural but "backwards" order — "7926-35554" meaning
     * "the difference between these two" rather than "7926 minus 35554" —
     * [evalPad] alone returns -27628, which every caller's `amount <= 0`
     * check then silently rejected: the live preview under the box (which
     * calls [Format.money], so already showed the correct 27,628) and the
     * Save button disagreed, with no error explaining why Save refused to
     * fire. This is the one place that difference is resolved, so every
     * caller sees the same number the box already promised.
     *
     * Returns null for unparseable input OR a result of exactly zero —
     * zero is still not an amount to save.
     *
     * A figure TYPED below nought ("-500", "−500", "Rs -500", "-500-200") is
     * refused too, null (BC-1392, 16 Dec 2026, batch G figures): it was made
     * 500 without a word, so an owner who typed −500 meaning a correction
     * had 500 written the other way. No box that reads this takes a sign
     * (the boxes that do, the stock correction and the invoice's round-off,
     * read [evalPad] themselves); the caller says why with [amountWord].
     * A sum that only comes out backwards ("7926-35554") is still the
     * difference, as above: its total is shown under the box before Save.
     */
    fun evalAmount(input: String): Double? =
        if (typedBelowZero(input)) null
        else evalPad(input)?.let { kotlin.math.abs(it) }?.takeIf { it > 0.0 } // L69 undone 8 Nov: quantities (0.125 kg) go through here too; money is rounded when written

    /**
     * [evalAmount] of a box that holds MONEY, to the shop's coin as the book writes it; null when nothing is left of it (R2a-19, BC-3107:
     * "0.004" passed as an amount, was rounded as it was written, and an entry of Rs 0 stood in the khata). Quantities and rates do not
     * come here.
     */
    fun evalMoney(input: String): Double? = evalAmount(input)?.let { com.innovation313.roshankhata.data.Money.round(it) }?.takeIf { it > 0.0 }

    /**
     * Whether the box holds a figure typed below nought: it starts with a
     * minus and comes out below nought (BC-1392). "-500+800" is a sum that
     * comes to 300 and is not; "7926-35554" does not start with a minus.
     */
    fun typedBelowZero(input: String): Boolean {
        val n = normalize(input)
        if (!n.startsWith("-")) return false
        val v = eval(resolvePercent(n)) ?: return false
        return v < 0.0
    }

    /**
     * Whether any of a form's boxes holds a figure typed below nought (BC-1443): the one check every Save
     * that reads magnitudes asks before it writes, on the phone and the computer alike, so a refused box
     * stops the Save with amount_no_minus instead of being skipped (a dropped line, a line with no rate,
     * an emptied total). A null or blank box is no minus.
     */
    fun anyBelowZero(vararg boxes: String?): Boolean = boxes.any { it != null && typedBelowZero(it) }

    /** [anyBelowZero] over a list of boxes (each line's quantity and rate). */
    fun anyBelowZero(boxes: Iterable<String?>): Boolean = boxes.any { it != null && typedBelowZero(it) }

    /**
     * The words an amount box shows when [evalAmount] refused it: "write it
     * without a minus" for a figure typed below nought, else "enter a valid
     * amount" (string names, as words.W holds them).
     */
    fun amountWord(input: String): String =
        if (typedBelowZero(input)) "amount_no_minus" else "enter_valid_amount"

    /** What a credit-limit box holds (BC-1392): no limit, a limit, or a figure refused and why. */
    sealed class Limit {
        object None : Limit()
        data class Set(val value: Double) : Limit()
        object BelowZero : Limit()
        object Unreadable : Limit()
    }

    /**
     * The credit-limit box, read by one rule on the phone (the limit dialog)
     * and the computer (the party form), BC-1392: an empty box, nought or
     * less than half a coin is no limit (a real choice that undoes a limit);
     * a figure typed below nought, or a sum that comes out below it, is
     * refused (the computer made "-500" 500; the phone silently REMOVED the
     * limit, as it did for words it could not read); anything else is the
     * limit as [CreditLimit.of] keeps it.
     */
    fun limit(input: String?): Limit {
        val t = input?.trim().orEmpty()
        if (t.isEmpty()) return Limit.None
        if (typedBelowZero(t)) return Limit.BelowZero
        val v = evalPad(t) ?: return Limit.Unreadable
        if (v.isNaN() || v.isInfinite()) return Limit.Unreadable
        if (v < 0.0) return Limit.BelowZero
        return com.innovation313.roshankhata.data.CreditLimit.of(v)?.let { Limit.Set(it) } ?: Limit.None
    }


    /**
     * The pad prints × ÷ − for looks; the evaluator wants * / -. Digits from
     * an Arabic or Persian keyboard (٢٧٦, ۲۷۶) become 0-9 first, see [Digits].
     *
     * And the ways a shopkeeper writes a figure by hand (21 Oct 2026), which
     * were refused or misread until then: thousands commas ("1,500",
     * "1,50,000" — the app prints amounts that way itself), "x" for times
     * ("12x450"), a sum finished with "=" ("500+300="), the rupee's "/-"
     * ("500/-") and a leading "Rs" (or "Rp").
     */
    fun normalize(text: String): String {
        var s = Digits.toLatin(text).replace('\u00d7', '*').replace('\u00f7', '/').replace('\u2212', '-')
            .replace('x', '*').replace('X', '*').replace(" ", "")
        s = s.replace(Regex("^(?i)(rs\\.?|rp\\.?|\u20a8)"), "")
        s = s.replace(Regex("/-(?=$|[-+*/%=])"), "")
        s = if (dotGroups()) indonesian(s) else s.replace(Regex("(?<=\\d),(?=\\d)"), "")
        return s.trimEnd('=')
    }

    /**
     * Indonesian writes 1.250,50 (22 Oct 2026, the review: "12,5" was read as
     * 125 and "1.250,50" as 1.2505): a comma between digits marks the
     * fraction, and then every dot before three digits groups thousands; two
     * or more dot groups ("1.250.000") can only be thousands. A lone dot is
     * left a decimal point ("1.125" is one and an eighth), because the app's
     * own figures in these boxes are written that way — except before three
     * digits that end in 0 ("50.000", "2.250"): the app never ends a fraction
     * with a 0 ([Format.plain]), so only a person typing thousands writes
     * that. What is read is shown back under the box for the owner to see.
     */
    private fun indonesian(text: String): String {
        var t = text
        if (Regex("\\d,\\d").containsMatchIn(t)) {
            t = t.replace(Regex("(?<=\\d)\\.(?=\\d{3})"), "").replace(Regex("(?<=\\d),(?=\\d)"), ".")
        }
        t = t.replace(Regex("\\d{1,3}(?:\\.\\d{3}){2,}(?![\\d.])")) { it.value.replace(".", "") }
        return t.replace(Regex("(?<![\\d.])([1-9]\\d{0,2})\\.(\\d\\d0)(?![\\d.])")) { it.groupValues[1] + it.groupValues[2] }
    }

    /** The reader's language groups thousands with a dot ([Format.money] prints it so). */
    private fun dotGroups(): Boolean = Digits.decimalComma()

    /**
     * A box that holds a PERCENT — a tax rate, a discount in percent — where
     * "17" and "17%" both mean seventeen. In an amount box a lone "17%" is a
     * hundredth, as on a calculator, so these boxes are read here instead
     * (21 Oct 2026: "17%" in the counter's Tax % box gave 0.17% tax).
     */
    fun evalPercent(input: String): Double? = eval(resolvePercent(normalize(input).removeSuffix("%")))

    /**
     * A rupee discount that may also be written as a share of [base]
     * (21 Oct 2026): "10%" off a 2,500 line is 250, "250" is 250. Until then
     * "10%" in a discount box came to Rs 0.10. A magnitude; null when the box
     * does not hold a figure.
     */
    fun evalDiscount(input: String, base: Double): Double? {
        val t = normalize(input)
        val bare = t.removeSuffix("%")
        if (t.endsWith("%") && bare.isNotEmpty() && bare.all { it.isDigit() || it == '.' }) {
            val p = bare.toDoubleOrNull() ?: return null
            // One rule with every other figure (Money.percentOf): decimals, the shop's coin, half up. It was
            // kotlin.math.round(base * p) / 100: banker's rounding to a whole cent, so KWD lost its third decimal.
            return com.innovation313.roshankhata.data.Money.percentOf(base, p)
        }
        // A discount typed below nought is refused, never made positive (BC-1411): the box says why (amountWord).
        if (typedBelowZero(input)) return null
        return evalPad(input)?.let { kotlin.math.abs(it) }
    }

    /**
     * What a box that may hold a sum is worth, as a magnitude, nought kept (an empty drawer counted at closing, "received: 0"), the
     * phone's CalcPad.figure: null for a blank or unreadable box and for a figure typed below nought (BC-1411: "-500" in the day close's
     * count or an invoice's received box was made 500 without a word). A sum typed backwards is its difference, as [evalAmount] reads it.
     */
    fun figure(text: CharSequence?): Double? {
        val t = text?.toString() ?: return null
        if (typedBelowZero(t)) return null
        return evalPad(t)?.let { kotlin.math.abs(it) }
    }

    /**
     * What "=" on the pad writes in a box, or null when it writes nothing (BC-3051). A sum is written as a magnitude ("7926-35554" is
     * 27628), but a figure typed below nought is left as it stands with its red line: "=" made a refused "-500" an accepted 500. A box
     * that may hold a minus ([signed]: the invoice's round-off charge) keeps it: "=" on -0.40 raised the bill by 0.80.
     */
    fun equalsText(typed: String, signed: Boolean = false): String? {
        val v = evalPad(typed) ?: return null
        if (signed) return trim(v)
        return if (typedBelowZero(typed)) null else trim(kotlin.math.abs(v))
    }

    /**
     * Rewrite percentages into plain arithmetic.
     *
     * What a percentage resolves to depends on the operator in front of it,
     * the way it is read aloud behind a counter:
     *
     *   500*32%   the 32% of 500                 160
     *   3500-32%  3500 less 32% of itself       2380
     *   3500+32%  3500 plus 32% of itself       4620
     *
     * After * and / it is simply a hundredth. After + and - it is taken of the
     * running total to its left, which is what makes a discount come out the
     * way it does on paper.
     */
    fun resolvePercent(input: String): String = resolvePercentWithin(input, MAX_ABS)

    private fun resolvePercentWithin(input: String, limit: Double): String {
        var out = input
        while (true) {
            val at = out.indexOf('%')
            if (at < 0) return out

            val numStart = out.lastIndexOfAny(charArrayOf('+', '-', '*', '/'), at - 1) + 1
            val number = out.substring(numStart, at).toDoubleOrNull() ?: return out

            val opIndex = numStart - 1
            val op = if (opIndex >= 0) out[opIndex] else ' '
            val base = if (opIndex > 0) evalWithin(out.substring(0, opIndex), limit) else null

            val replacement = when {
                (op == '+' || op == '-') && base != null -> trim(base * number / 100.0)
                else -> trim(number / 100.0)
            }
            out = out.substring(0, numStart) + replacement + out.substring(at + 1)
        }
    }

    /** Drop a trailing .0 so a whole number reads as one. */
    fun trim(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        // Never E-notation (3 Nov 2026 audit, M42): 11111111.01 read "1.111111101E7", which the pad then refused.
        else if (value.isFinite()) java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        else value.toString()

    /**
     * Evaluate a plain-number or arithmetic string. "500" -> 500.0,
     * "500+300" -> 800.0, "1200-150" -> 1050.0. Returns null if the text isn't
     * a clean number-or-expression, so callers can keep their existing
     * "invalid amount" handling.
     */
    fun eval(input: String): Double? = evalWithin(input, MAX_ABS)

    /**
     * The largest figure, either way, a box or the calculator takes (12 Nov 2026, the handover: a 15-16 digit
     * figure came out with its last digit wrong). A Double holds about 15-16 significant digits, so 9,999,999,
     * 999,999.99 — thirteen digits and the paisa — is the most that is always exact to the paisa; anything
     * bigger is refused (null, the box's own "not a figure") rather than shown a little wrong. Every number
     * typed, every step of the sum and its answer are held to it, so 9999999999999*1000/1000 is refused too.
     */
    const val MAX_ABS: Double = 9_999_999_999_999.99

    /**
     * True when [input] would be a figure but for [MAX_ABS] — what the calculator says instead of a blank
     * answer ("Too large…"). The pad's own symbols, percent and handwriting are read as [evalPad] reads them.
     */
    fun tooBig(input: String): Boolean {
        val text = runCatching { resolvePercentWithin(normalize(input), Double.MAX_VALUE) }.getOrNull() ?: return false
        if (evalWithin(text, MAX_ABS) != null) return false
        return evalWithin(text, Double.MAX_VALUE) != null
    }

    private fun evalWithin(input: String, limit: Double): Double? {
        val text = Digits.toLatin(input).trim().replace(" ", "")
        if (text.isEmpty()) return null

        // Fast path: a plain number (possibly decimal). No math to do. Never "NaN", "Infinity" or a figure
        // too large to hold (22 Oct 2026, the review: they passed here and crashed the counter's sums).
        text.toDoubleOrNull()?.let { return it.takeIf { v -> v.isFinite() && kotlin.math.abs(v) <= limit } }

        // Only digits, decimal points and the four operators are allowed.
        if (!text.all { it.isDigit() || it == '.' || it in "+-*/" }) return null

        return try {
            Parser(text, limit).parse().takeIf { it.isFinite() && kotlin.math.abs(it) <= limit }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * A minimal recursive-descent parser: expr = term (('+'|'-') term)*,
     * term = factor (('*'|'/') factor)*, factor = number | '(' expr ')'.
     * Parentheses aren't offered in the UI but cost nothing to support.
     */
    private class Parser(val s: String, val limit: Double) {
        var pos = 0

        fun parse(): Double {
            val v = expr()
            if (pos != s.length) throw IllegalArgumentException("trailing input")
            return v
        }

        private fun expr(): Double {
            var v = term()
            while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]
                val r = term()
                v = held(if (op == '+') v + r else v - r)
            }
            return v
        }

        private fun term(): Double {
            var v = factor()
            while (pos < s.length && (s[pos] == '*' || s[pos] == '/')) {
                val op = s[pos++]
                val r = factor()
                v = held(if (op == '*') v * r else v / r)
            }
            return v
        }

        private fun factor(): Double {
            if (pos < s.length && s[pos] == '(') {
                pos++ // '('
                val v = expr()
                if (pos >= s.length || s[pos] != ')') throw IllegalArgumentException("missing )")
                pos++ // ')'
                return v
            }
            // Allow a leading minus for negative numbers.
            val start = pos
            if (pos < s.length && s[pos] == '-') pos++
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            val token = s.substring(start, pos)
            return held(token.toDoubleOrNull() ?: throw IllegalArgumentException("bad number '$token'"))
        }

        /** Every number and every step within [limit]: past it a Double is no longer exact to the paisa. */
        private fun held(v: Double): Double =
            if (v.isFinite() && kotlin.math.abs(v) <= limit) v else throw IllegalArgumentException("out of range")
    }
}
