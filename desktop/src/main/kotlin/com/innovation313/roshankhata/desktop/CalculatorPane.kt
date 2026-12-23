package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/**
 * The sum on the calculator and its last three answers (the phone's calculator keeps three), kept while the
 * app is open, so leaving for the Khata and coming back finds them where they were.
 */
internal object CalcMemory {
    var text by mutableStateOf("")
    val history = mutableStateListOf<String>()

    /**
     * The box holds the answer "=" just gave, not a figure being typed (22 Dec 2026, the audit): 850 x 4 = shows 3400, and
     * the next sum's 5 was glued on as 34005, which "Add to a khata" would have carried.
     */
    var settled by mutableStateOf(false)
        private set

    /** One key of the pad. After "=" a digit or a dot starts afresh; an operator, % or ⌫ goes on from the answer. */
    fun press(k: String) {
        when (k) {
            "AC" -> { text = ""; settled = false }
            "⌫" -> { text = text.dropLast(1); settled = false }
            "=" -> settle()
            else -> { text = if (settled && startsAfresh(k)) k else text + k; settled = false }
        }
    }

    /** What the keyboard made of the box: the same rule, for one character added at the end of a settled answer. */
    fun typed(now: String) {
        val before = text
        val added = if (settled && now.length == before.length + 1 && now.startsWith(before)) now.substring(before.length) else null
        text = if (added != null && startsAfresh(added)) added else now
        settled = false
    }

    private fun startsAfresh(k: String) = k.all { it.isDigit() || it == '.' || it == '٫' }

    /**
     * Puts the answer in place of the sum, so the next sum can build on it; a real sum (not "3400 = 3400")
     * goes in the history, the oldest of four dropped.
     */
    fun settle() {
        val typed = text
        val value = Calc.evalPad(typed) ?: return
        if (value.isNaN() || value.isInfinite()) return
        val answer = Calc.trim(value)
        if (typed.trim() != answer) {
            history += "$typed = ${Format.ltr(Format.signedIfNegative(value))}"
            while (history.size > 3) history.removeAt(0)
            // Only a real sum is counted, as on the phone (Hudhud's "calculator" answer, 17 Nov 2026).
            DeskUsage.calculated()
        }
        text = answer
        settled = true
    }
}

/**
 * The calculator on the computer (KMP Phase 7p; Marhala 4, part 7 — the page frame and the rest of the phone's
 * CalculatorActivity): the phone's pad and the keyboard (Enter or "=" works it out), the same evaluator as every
 * amount box (Calc.evalPad: percent, Urdu and Persian digits), the answer live with its minus when it is one,
 * the last three sums, Copy, and "Add to a khata" — [onKhata] asks whose, and that customer's entry opens filled
 * in, saved only when the owner saves it (the phone's way; an amount of nothing or less goes nowhere). Wide: the
 * figure beside the pad; narrow: one column.
 */
@Composable
fun CalculatorPane(onKhata: ((Double) -> Unit)? = null) {
    val c = LocalRoshanColors.current
    val text = CalcMemory.text
    val result = Calc.evalPad(text)?.takeIf { !it.isNaN() && !it.isInfinite() }
    var refused by remember { mutableStateOf(false) }
    // The phone's keys in the phone's order (11 Nov 2026, the owner: the order of the phones most shops carry).
    val keys = listOf(
        listOf("AC", "%", "⌫", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("00", "0", ".", "=")
    )
    val press = { k: String -> CalcMemory.press(k) }
    // Ready for the keyboard when the page opens: the box wanted a click first.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { focus.requestFocus() } }
    /** What Copy did, until the figure changes. */
    var copied by remember(result) { mutableStateOf<Boolean?>(null) }
    FluentPage(word(W.calculator), null) {
        // Laid out for the window it is in (25 Oct 2026, the audit: on a laptop the bottom row — % C ⌫ = —
        // and Copy were cut off, with 400 dp empty beside the pad). Left to right in every language, as the
        // phone's display and keypad are (layoutDirection="ltr"): in Urdu the pad was mirrored (÷ 9 8 7) and a
        // typed "12500+3700*2" read "2*12500+3700".
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
        ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 760.dp
            val keyHeight = if (wide) 54.dp else 48.dp
            val display: @Composable (Modifier) -> Unit = { m ->
                Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Outlined(text, { CalcMemory.typed(it) }, singleLine = true, label = { Text(word(W.amount)) },
                        modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                            val equals = (e.key == Key.Equals && !e.isShiftPressed) || e.key == Key.NumPadEquals
                            val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                            if (e.type != KeyEventType.KeyDown) false
                            else if (equals || enter) { CalcMemory.settle(); true }
                            // Esc clears a sum, as AC does; with nothing to clear it is the window's.
                            else if (e.key == Key.Escape && CalcMemory.text.isNotEmpty()) { CalcMemory.press("AC"); true }
                            else false
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, textAlign = TextAlign.End))
                    // Past Calc.MAX_ABS a figure is no longer exact to the paisa (12 Nov 2026): said, never a wrong last digit.
                    val tooBig = result == null && Calc.tooBig(text)
                    if (tooBig) Text(word(W.calc_too_big, Format.ltr(Format.signedIfNegative(Calc.MAX_ABS))), Modifier.fillMaxWidth(),
                        color = c.owedToMe, fontSize = 15.sp, textAlign = TextAlign.End)
                    else Text(result?.let { Format.ltr(Format.signedIfNegative(it)) } ?: "", Modifier.fillMaxWidth(), color = c.ink, fontSize = 30.sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    copied?.let { ok -> StatusText(word(if (ok) W.copied else W.copy_failed_clip), bad = !ok) }
                    // The last three sums, oldest first, as the phone shows them.
                    CalcMemory.history.forEach { line ->
                        Text(line, Modifier.fillMaxWidth(), color = c.textMuted, fontSize = 13.sp, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        FluentButton(word(W.copy_details), {
                            result?.let { copied = copyText(Calc.trim(it)) }
                        }, kind = ButtonKind.STANDARD, icon = "ic_copy", enabled = result != null)
                        if (onKhata != null) FluentButton(word(W.calc_add_to_khata), {
                            val v = result
                            if (v != null) { if (v > 0.0) onKhata(v) else refused = true }
                        }, kind = ButtonKind.ACCENT, icon = "ic_khata_add", enabled = result != null)
                    }
                }
            }
            if (wide) {
                Row(Modifier.widthIn(max = 900.dp).card().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    display(Modifier.weight(1f))
                    CalcPad(keys, keyHeight, press, Modifier.width(380.dp))
                }
            } else {
                Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    display(Modifier.fillMaxWidth())
                    CalcPad(keys, keyHeight, press, Modifier.fillMaxWidth())
                }
            }
        }
        }
    }
    if (refused) TellDialog(word(W.calculator), word(W.calc_khata_positive), { refused = false })
}

/** The phone's pad: five rows of four round keys, each [keyHeight] across, centred in its column. */
@Composable
private fun CalcPad(keys: List<List<String>>, keyHeight: androidx.compose.ui.unit.Dp, onKey: (String) -> Unit, modifier: Modifier) {
    val c = LocalRoshanColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val op = k in listOf("÷", "×", "−", "+")
                    val muted = k in listOf("AC", "%", "⌫")
                    val shape = androidx.compose.foundation.shape.CircleShape
                    Box(Modifier.weight(1f).height(keyHeight), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(keyHeight).clip(shape)
                                .background(
                                    when {
                                        k == "=" -> Look.accent
                                        op -> Look.subtle
                                        muted -> Look.line
                                        else -> Look.layerAlt
                                    }, shape
                                )
                                .border(1.dp, Look.line, shape)
                                .press(shape, name = spoken(k)) { onKey(k) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(k, color = if (k == "=") Look.onAccent else c.ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

/** A key's sign as words, for a screen reader; null for a key that says itself (a digit). */
@Composable
private fun spoken(k: String): String? = when (k) {
    "⌫" -> word(W.calc_settled_key_delete)
    "÷" -> word(W.cd_divide)
    "×" -> word(W.cd_multiply)
    "−" -> word(W.cd_minus)
    "+" -> word(W.cd_plus)
    "=" -> word(W.cd_equals)
    else -> null
}
