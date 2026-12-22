package com.innovation313.roshankhata.ui

/**
 * What each key of the Calculator screen does to the sum on it (22 Dec 2026, RK-186: after "850 x 4 =" the answer 3400
 * was still a number being typed, so the next sum's 5 made it 34005, and "Add to a khata" would have carried that).
 *
 * An answer "=" gave is [settled]: a digit, 00 or the dot starts afresh, an operator or % builds on it, and back edits
 * it. The expression is in the evaluator's own syntax (* and /). Plain Kotlin, no screen in it.
 */
class CalcKeys(expression: String = "", settled: Boolean = false) {

    var expression: String = expression
        private set

    var settled: Boolean = settled
        private set

    /** The digits typed since the last operator: what a percent key acts on. */
    private fun currentNumber(): String = expression.takeLastWhile { it.isDigit() || it == '.' }

    /** A digit, "00" or ".". */
    fun digit(text: String) {
        if (settled) { expression = ""; settled = false }
        // One decimal point per number, or the evaluator rejects the lot.
        if (text == "." && currentNumber().contains(".")) return
        // A digit after "32%" would read as part of that number when the percentage is resolved; the % has to be
        // closed off first.
        if (expression.endsWith("%")) return
        expression += text
    }

    fun operator(symbol: String) {
        if (expression.isEmpty()) {
            // A leading minus is a negative number; the others have nothing to act on.
            if (symbol == "-") expression = symbol
            return
        }
        settled = false
        // Replace a trailing operator rather than stacking a second one.
        expression = if (expression.last() in "+-*/") expression.dropLast(1) + symbol else expression + symbol
    }

    /** Marks the number being typed (or the answer) as a percentage; the sign stays in the sum. */
    fun percent() {
        if (currentNumber().isEmpty() || expression.endsWith("%")) return
        settled = false
        expression += "%"
    }

    fun back() {
        settled = false
        expression = expression.dropLast(1)
    }

    fun clear() {
        settled = false
        expression = ""
    }

    /** "=": the sum gives way to its [answer]. */
    fun settle(answer: String) {
        expression = answer
        settled = true
    }
}
