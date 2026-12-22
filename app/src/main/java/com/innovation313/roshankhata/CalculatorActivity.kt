package com.innovation313.roshankhata

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import com.google.android.material.appbar.MaterialToolbar
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.CalcKeys
import com.innovation313.roshankhata.ui.CalcRoom
import com.innovation313.roshankhata.ui.Format

/**
 * A four-function calculator with a percent key, for the sums a shopkeeper
 * does beside the ledger rather than inside it.
 *
 * The arithmetic is [Calc.eval] — the same evaluator the amount fields use, so
 * a sum worked out here and a sum typed into an entry can never disagree.
 * Percent is resolved here instead, by rewriting the expression before it is
 * handed over: the evaluator is load-bearing for five screens where money is
 * entered, and a calculator key is not worth the risk of changing it.
 */
class CalculatorActivity : BaseActivity() {

    private lateinit var tvExpression: TextView
    private lateinit var tvResult: TextView
    private lateinit var tvHistory: TextView

    /** Sums settled with "=" on this visit, oldest first; three are shown. */
    private val history = ArrayList<String>()

    /** The sum on the screen and what each key does to it. */
    private var keys = CalcKeys()

    /** What the owner has typed, in evaluator syntax (* and / rather than × and ÷). */
    private val expression: String get() = keys.expression

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calculator)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        if (beside) keysBeside()
        roundKeys()

        tvExpression = findViewById(R.id.tvExpression)
        tvResult = findViewById(R.id.tvResult)
        tvHistory = findViewById(R.id.tvHistory)
        savedInstanceState?.let {
            keys = CalcKeys(it.getString(STATE_EXPRESSION).orEmpty(), it.getBoolean(STATE_SETTLED))
            it.getStringArrayList(STATE_HISTORY)?.let { h -> history.addAll(h) }
        }

        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCalcToKhata)
            .setOnClickListener { answer()?.let { toKhata(it) } }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCalcCopy)
            .setOnClickListener { answer()?.let { copy(it) } }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCalcShare)
            .setOnClickListener { answer()?.let { share(it) } }

        digit(R.id.btn0, "0"); digit(R.id.btn1, "1"); digit(R.id.btn2, "2")
        digit(R.id.btn3, "3"); digit(R.id.btn4, "4"); digit(R.id.btn5, "5")
        digit(R.id.btn6, "6"); digit(R.id.btn7, "7"); digit(R.id.btn8, "8")
        digit(R.id.btn9, "9"); digit(R.id.btnDot, ".")
        digit(R.id.btn00, "00")

        operator(R.id.btnPlus, "+")
        operator(R.id.btnMinus, "-")
        operator(R.id.btnMultiply, "*")
        operator(R.id.btnDivide, "/")

        findViewById<Button>(R.id.btnClear).setOnClickListener {
            keys.clear()
            render()
        }
        findViewById<Button>(R.id.btnBack).setOnClickListener {
            keys.back()
            render()
        }
        findViewById<Button>(R.id.btnPercent).setOnClickListener { appendPercent() }
        findViewById<Button>(R.id.btnEquals).setOnClickListener { settle() }

        render()
    }

    private fun digit(id: Int, text: String) {
        findViewById<Button>(id).setOnClickListener {
            keys.digit(text)
            render()
        }
    }

    private fun operator(id: Int, symbol: String) {
        findViewById<Button>(id).setOnClickListener {
            keys.operator(symbol)
            render()
        }
    }

    /**
     * Mark the number being typed as a percentage. The % stays in the
     * expression and on the display — replacing it with a decimal the moment
     * it was pressed turned "32%" into "0.32" on screen, which is not what
     * anybody typed and not what they meant.
     *
     * What it resolves to depends on the operator in front of it, the way a
     * shopkeeper reads it aloud:
     *
     *   500 × 32%   the 32% of 500                    160
     *   3500 − 32%  3500 less 32% of itself          2380
     *   3500 + 32%  3500 plus 32% of itself          4620
     *
     * A bare "32%" with nothing before it is 0.32.
     */
    private fun appendPercent() {
        keys.percent()
        render()
    }

    /**
     * Replace the expression with its result: an operator builds on it, a digit starts the next sum (RK-186). A sum
     * that comes to nothing readable stays as typed.
     */
    private fun settle() {
        val value = Calc.evalPad(expression) ?: return
        val typed = display(expression)
        val answer = Calc.trim(value)
        // Only a real sum goes in the history, not "3400 = 3400" — and only a real sum is counted (Hudhud, 13 Nov 2026).
        if (typed.trim() != answer) {
            history += "$typed = ${Format.signedIfNegative(value)}"
            while (history.size > 3) history.removeAt(0)
            com.innovation313.roshankhata.data.UsageLog.calculated(this)
        }
        keys.settle(answer)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_EXPRESSION, expression)
        outState.putBoolean(STATE_SETTLED, keys.settled)
        outState.putStringArrayList(STATE_HISTORY, history)
    }

    /** The answer on screen, or null (with nothing done) when there is none to use. */
    private fun answer(): Double? = Calc.evalPad(expression)?.takeIf { !it.isNaN() && !it.isInfinite() }

    /**
     * The answer onto a customer's khata (13 Oct): the ledger opens to pick
     * who, and that customer's entry form opens filled in with it. Nothing is
     * saved until the owner checks it there and taps Save, as with a spoken
     * entry. A khata amount is never negative or zero, so those do nothing.
     */
    private fun toKhata(value: Double) {
        if (value <= 0.0) {
            android.widget.Toast.makeText(this, R.string.calc_khata_positive, android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(
            android.content.Intent(this, KhataActivity::class.java)
                .putExtra(KhataActivity.EXTRA_CARRY_AMOUNT, value)
        )
    }

    private fun copy(value: Double) {
        val clip = getSystemService(android.content.ClipboardManager::class.java) ?: return
        clip.setPrimaryClip(android.content.ClipData.newPlainText(getString(R.string.calculator), Calc.trim(value)))
        // Android 13 and later show their own "copied" confirmation.
        if (android.os.Build.VERSION.SDK_INT < 33) {
            android.widget.Toast.makeText(this, R.string.copied, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun share(value: Double) {
        // A sum still on screen is sent whole; a settled answer goes with
        // the sum that made it, when that sum is the last one in the history.
        val shown = Format.signedIfNegative(value)
        val pending = expression.drop(1).any { it in "+-*/%" }
        val line = when {
            pending -> "${display(expression)} = $shown"
            history.lastOrNull()?.endsWith("= $shown") == true -> history.last()
            else -> shown
        }
        val send = android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, line)
        startActivity(android.content.Intent.createChooser(send, getString(R.string.share)))
    }

    private fun render() {
        tvExpression.text = display(expression)
        // The newest digits stay in sight when even the smallest size cannot hold the whole sum (RK-187).
        tvExpression.post { tvExpression.bringPointIntoView(tvExpression.text.length) }
        val value = Calc.evalPad(expression)
        // signedIfNegative, not money: money() strips the sign for ledger
        // rows that state their direction in words, and this screen states
        // nothing. 75 − 80 read back as "Rs 5" — the right digits with the
        // meaning reversed, which on a shop counter is worse than no answer.
        // Past Calc.MAX_ABS a figure is no longer exact to the paisa (12 Nov 2026): say so, never a blank or a wrong last digit.
        // A figure stays on one line and shrinks to it; the sentence may take three.
        tvResult.maxLines = if (value != null) 1 else 3
        tvResult.text = when {
            value != null -> Format.signedIfNegative(value)
            Calc.tooBig(expression) -> getString(R.string.calc_too_big, Format.signedIfNegative(Calc.MAX_ABS))
            else -> ""
        }
        showHistory()
        val usable = value != null && !value.isNaN() && !value.isInfinite()
        listOf(R.id.btnCalcToKhata, R.id.btnCalcCopy, R.id.btnCalcShare).forEach {
            findViewById<android.view.View>(it).isEnabled = usable
        }
    }

    /** How many of the last sums there is room for ([shareRoom]). */
    private var historyRoom = 3

    private fun showHistory() {
        tvHistory.maxLines = maxOf(1, historyRoom)
        // Fewer lines than sums: the newest are the ones kept.
        tvHistory.text = history.takeLast(maxOf(1, historyRoom)).joinToString("\n")
        tvHistory.visibility = if (history.isEmpty() || historyRoom == 0) android.view.View.GONE else android.view.View.VISIBLE
    }

    /** On its side the phone has no height for the display over the keys: they stand side by side ([CalcRoom.beside]). */
    private val beside: Boolean
        get() = resources.configuration.let { CalcRoom.beside(it.screenWidthDp, it.screenHeightDp) }

    /**
     * The pad takes the right half under the toolbar; the display and its buttons the left half. Left and right by name:
     * the display and the pad are left to right in every language, so "start" would part them from the buttons in Urdu.
     */
    private fun keysBeside() {
        val none = ConstraintLayout.LayoutParams.UNSET
        val parent = ConstraintLayout.LayoutParams.PARENT_ID
        fun move(id: Int, change: ConstraintLayout.LayoutParams.() -> Unit) {
            val v = findViewById<android.view.View>(id)
            v.layoutParams = (v.layoutParams as ConstraintLayout.LayoutParams).apply {
                startToStart = none; endToEnd = none
                leftToLeft = parent
                change()
            }
        }
        move(R.id.keypad) {
            rightToRight = parent
            topToBottom = R.id.toolbar
            matchConstraintDefaultWidth = ConstraintLayout.LayoutParams.MATCH_CONSTRAINT_PERCENT
            matchConstraintPercentWidth = 0.5f
            horizontalBias = 1f
        }
        move(R.id.display) { rightToLeft = R.id.keypad }
        move(R.id.calcActions) {
            rightToLeft = R.id.keypad
            bottomToTop = none; bottomToBottom = parent
            bottomMargin = (10 * resources.displayMetrics.density).toInt()
        }
    }

    /**
     * Each key as tall as it is wide, so its full radius draws a circle (11 Nov 2026, the owner: round keys as on his
     * phone's own calculator). Its side is its share of the row, never more than a tenth of the screen's height, and
     * never so much that the display loses its room on a short phone ([CalcRoom], 22 Dec 2026); the width a key does
     * not take is shared equally either side of it, so the circles stay in even columns. Worked out again whenever the
     * room changes (the bars' room comes after the first layout, a split window later still).
     */
    private fun roundKeys() {
        val pad = findViewById<android.widget.LinearLayout>(R.id.keypad)
        val root = pad.parent as android.view.View
        var last = ""
        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val inner = root.height - root.paddingTop - root.paddingBottom
            val now = "${pad.width}/$inner/${findViewById<android.view.View>(R.id.toolbar).height}/${findViewById<android.view.View>(R.id.calcActions).height}"
            if (pad.width > 0 && inner > 0 && now != last) {
                last = now
                // Not inside the layout pass that called this: a size asked for there is dropped.
                root.post { shareRoom(pad, inner) }
            }
        }
    }

    /** Gives the keys, the answer's box and the last sums their share of [inner] px. */
    private fun shareRoom(pad: android.widget.LinearLayout, inner: Int) {
        val d = resources.displayMetrics.density
        val rows = (0 until pad.childCount).mapNotNull { pad.getChildAt(it) as? android.widget.LinearLayout }
        val cell = rows.firstOrNull()?.let { (it.width - it.paddingStart - it.paddingEnd) / 4f } ?: return
        val display = findViewById<android.view.View>(R.id.display)
        fun outside(v: android.view.View): Int =
            v.height + (v.layoutParams as android.view.ViewGroup.MarginLayoutParams).let { it.topMargin + it.bottomMargin }
        val margins = (display.layoutParams as android.view.ViewGroup.MarginLayoutParams).topMargin + pad.paddingTop + pad.paddingBottom
        val room = (inner - outside(findViewById(R.id.toolbar)) - outside(findViewById(R.id.calcActions)) - margins) / d
        val padRoom = (inner - outside(findViewById(R.id.toolbar)) - pad.paddingTop - pad.paddingBottom) / d
        val sideDp = if (beside) CalcRoom.keySideBeside(cell / d, padRoom)
            else CalcRoom.keySide(cell / d, resources.displayMetrics.heightPixels / d, room)
        val side = (sideDp * d).toInt()
        val sideGap = ((cell - side) / 2f).toInt().coerceAtLeast(0)
        rows.forEach { row ->
            for (i in 0 until row.childCount) {
                (row.getChildAt(i).layoutParams as android.widget.LinearLayout.LayoutParams).apply {
                    height = side
                    marginStart = sideGap; marginEnd = sideGap
                    topMargin = (4 * d).toInt(); bottomMargin = (4 * d).toInt()
                }
            }
            row.requestLayout()
        }

        // Beside the keys the display has the whole height under the toolbar, less its own margin and buttons.
        val over = if (beside) room + (pad.paddingTop + pad.paddingBottom) / d else room - CalcRoom.padHeight(sideDp)
        val text = over - (display.paddingTop + display.paddingBottom) / d
        val scale = resources.configuration.fontScale
        val answer = CalcRoom.answerHeight(text, ANSWER_LINE * scale)
        tvResult.layoutParams = tvResult.layoutParams.apply { height = (answer * d).toInt() }
        historyRoom = CalcRoom.historyLines(text, answer, SUM_LINE * scale, HISTORY_LINE * scale)
        showHistory()
        tvExpression.post { tvExpression.bringPointIntoView(tvExpression.text.length) }
    }

    /** Evaluator syntax in, keypad symbols out — nobody types an asterisk. */
    private fun display(text: String): String =
        text.replace("*", " × ").replace("/", " ÷ ")
            .replace("+", " + ").replace("-", " − ")

    private companion object {
        const val STATE_EXPRESSION = "calc_expression"
        const val STATE_SETTLED = "calc_settled"
        const val STATE_HISTORY = "calc_history"

        /** One line of the answer (26 sp), of the sum (34 sp, with its gap) and of the history (15 sp), in dp at the normal text size. */
        const val ANSWER_LINE = 36f
        const val SUM_LINE = 54f
        const val HISTORY_LINE = 24f
    }
}
