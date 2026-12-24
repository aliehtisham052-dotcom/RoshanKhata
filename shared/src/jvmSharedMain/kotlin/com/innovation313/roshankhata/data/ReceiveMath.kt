package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * The goods of an order read from their boxes, one rule for both platforms and for the order form (RK-209, 22 Dec 2026).
 * Until then a quantity or rate that could not be read was passed over or counted as nothing: 10 bags at 4,500 and 5 at
 * "3200+" went to the supplier's khata as Rs 45,000. Now it stops the Save and names the item.
 *
 * A blank or zero quantity means the item did not arrive. A blank rate is allowed, but said first ([noRate]).
 */
object ReceiveMath {

    /** One item with its boxes as typed. */
    class Line(val name: String, val quantity: String, val rate: String)

    enum class Why { UNREADABLE, NO_NAME }

    /** Why Save waits: [item] is the line's name, or its place ("#2") when it has none. */
    data class Problem(val item: String, val why: Why = Why.UNREADABLE)

    /** Something typed that is no figure a quantity or rate can hold: not readable, or below nought. Blank and 0 are not. */
    fun unreadable(text: String): Boolean = text.isNotBlank() && (Calc.evalPad(text)?.let { it < 0.0 && Calc.typedBelowZero(text) } ?: true)

    fun problem(lines: List<Line>): Problem? {
        lines.forEachIndexed { i, l ->
            val name = l.name.trim()
            // "Add item" opens a line with a quantity of 1: left so, it was never written.
            if (name.isEmpty() && l.rate.isBlank() && (l.quantity.isBlank() || l.quantity.trim() == "1")) return@forEachIndexed
            if (unreadable(l.quantity) || unreadable(l.rate)) return Problem(name.ifEmpty { "#" + (i + 1) })
            if (name.isEmpty()) return Problem("#" + (i + 1), Why.NO_NAME)
        }
        return null
    }

    /** The items that arrived with no rate written: they add nothing to what is owed. A rate of 0 is a free item, said on purpose. */
    fun noRate(lines: List<Line>): List<String> =
        lines.filter { (Calc.evalAmount(it.quantity) ?: 0.0) > 0.0 && it.rate.isBlank() }.map { it.name.trim() }

    /** What the lines come to: each to the shop's coin, as the bill made of them counts its own (BC-3057). */
    fun total(lines: List<Line>): Double =
        LineMath.round(lines.sumOf { LineMath.lineTotal(Calc.evalAmount(it.quantity) ?: 0.0, Calc.evalAmount(it.rate) ?: 0.0) ?: 0.0 })

    /** [p] in the reader's words, for either platform's form. */
    fun say(words: Words, p: Problem): String = when (p.why) {
        Why.UNREADABLE -> words.text(W.line_unreadable, p.item)
        Why.NO_NAME -> p.item + ": " + words.text(W.pos_err_empty_name)
    }
}
