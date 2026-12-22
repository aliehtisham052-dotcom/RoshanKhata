package com.innovation313.roshankhata.ui

/**
 * What a money box on the Zakat page holds (22 Dec 2026, RK-181). A box that could not be read counted as nought
 * without a word, and a figure typed below nought lowered the wealth, so the page answered "no Zakat" from a mistyped
 * sum. Now such a box gives no figure at all: the page shows a dash and says why. The Zakat rule itself is not here
 * and is not changed. Plain Kotlin.
 */
sealed class ZakatBox {

    /** A figure to count; an empty box is nought. */
    data class Figure(val value: Double) : ZakatBox()
    /** Typed below nought. */
    object BelowZero : ZakatBox()
    /** Bigger than the app can hold exactly. */
    object TooBig : ZakatBox()
    /** A sum still being typed ("5000+"): no figure yet, but nothing wrong with the box. */
    object Unfinished : ZakatBox()
    object Unreadable : ZakatBox()

    companion object {
        fun of(text: String): ZakatBox {
            if (text.isBlank()) return Figure(0.0)
            if (Calc.typedBelowZero(text)) return BelowZero
            Calc.evalPad(text)?.let { return Figure(it) }
            if (Calc.tooBig(text)) return TooBig
            val start = text.trim().trimEnd('+', '-', '\u2212', '*', '\u00d7', '/', '\u00f7')
            if (start.length < text.trim().length && (start.isEmpty() || Calc.evalPad(start) != null)) return Unfinished
            return Unreadable
        }
    }
}
