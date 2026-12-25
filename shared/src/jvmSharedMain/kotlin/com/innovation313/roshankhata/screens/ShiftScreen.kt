package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LineMath
import com.innovation313.roshankhata.data.Shift
import com.innovation313.roshankhata.data.ShiftDrawer
import com.innovation313.roshankhata.data.ShiftMath
import com.innovation313.roshankhata.data.ShiftRefused
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shifts at the counter (21 Oct 2026, the critical review), the same on the
 * phone and the computer. The person signed in opens their shift with the
 * float counted into the drawer and closes it with the cash counted out; what
 * should be there ([ShiftMath.expected]) is the float plus their own cash
 * sales less their own cash refunds, and a difference needs its reason, as
 * the day's close does ([KhataDao.closeShift] refuses it otherwise). The owner
 * and a manager see every open shift and may close one left open; the hours
 * on the clock come from the same rows (the time clock).
 *
 * A cashier sees dots for his shift's figures and closes it blind (the owner's yes 22 Dec 2026, as the drawer of Close the
 * day, H4-13): what should be there and by how much his count differs are not said, only that a reason is needed once he
 * closes. [lent]: a manager's or the owner's PIN showed them for this look; [onLook] asks for it (null: no way to ask).
 */
@Composable
fun ShiftScreen(dao: KhataDao, modifier: Modifier = Modifier, lent: Boolean = false, onLook: (() -> Unit)? = null, onChanged: () -> Unit = {}) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val scope = rememberCoroutineScope()
    val me = Access.userName
    val seeAll = Access.can(Access.Permission.REPORTS)
    val figuresOpen = seeAll || lent
    fun shown(figure: String) = if (figuresOpen) figure else FIGURE_DOTS
    val open by remember { dao.observeOpenShifts() }.collectAsState(emptyList())
    val recent by remember { dao.observeShifts(60) }.collectAsState(emptyList())
    val mine = open.firstOrNull { it.user == me }
    // What is typed here outlives a rotation (RK-126): a counted drawer and its reason were empty after the phone turned.
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    val closing: Shift? = open.firstOrNull { it.id == chosen } ?: mine
    var floatText by rememberSaveable { mutableStateOf("") }
    var countedText by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    // Whose drawer the two boxes above were typed for: another shift starts them empty. Not a key of theirs, because the
    // open shifts are not read yet in a rebuilt screen's first frame and the typing would be dropped there.
    var typedFor by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(closing?.id) {
        val id = closing?.id ?: return@LaunchedEffect
        if (typedFor != null && typedFor != id) { countedText = ""; reason = "" }
        typedFor = id
    }
    var told by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // The close was refused for want of a reason: its box stays until the shift is closed (RK-212).
    var askReason by remember(closing?.id) { mutableStateOf(false) }
    // The drawer of the shift being closed (RK-212): null until it is read, so no figure stands there before it is known, and
    // read again whenever a sale, a return, an entry or a cashbook row is written, here or by another device.
    var drawer by remember(closing?.id) { mutableStateOf<Read<ShiftDrawer>>(Read.Loading) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(closing?.id, again) {
        val s = closing ?: return@LaunchedEffect
        drawer = Read.Loading
        dao.observeBellSources().conflate()
            .map { ShiftMath.drawer(dao, s, System.currentTimeMillis()) }
            .asRead().flowOn(Dispatchers.IO).collect { drawer = it }
    }
    fun who(user: String?) = user?.let { Format.name(it) } ?: words.text(W.access_owner)
    // Sums as every money box takes them (21 Oct 2026: "5000+1200" here was refused).
    fun amount(text: String): Double? = com.innovation313.roshankhata.ui.Calc.evalPad(text)?.takeIf { it >= 0.0 }

    FigureColumns { Column(
        modifier.fillMaxWidth().background(c.pageBg).verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        told?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

        // ---- The shift on the counter now: open one, or close it ----
        Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(words.text(W.shift_of, who(closing?.user ?: me)), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (closing == null) {
                Text(word(W.shift_none), color = c.textMuted, fontSize = 13.sp)
                Text(word(W.shift_float_help), color = c.inkSoft, fontSize = 13.sp)
                CalcField(floatText, { floatText = it }, Modifier.fillMaxWidth(), label = word(W.dc_opening))
                val float = amount(floatText)
                Button(
                    onClick = {
                        float?.let { f ->
                            busy = true
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { runCatching { dao.openShift(Shift(user = me, device = com.innovation313.roshankhata.data.NumberMark.mark, openingFloat = LineMath.round(f))) } }
                                // Only the refusal that says so is "already open" (RK-142); anything else was not saved. The float stays typed.
                                told = r.fold({ floatText = ""; words.text(W.audit_shift_opened) }, { e ->
                                    words.text(if ((e as? ShiftRefused)?.why == ShiftRefused.Why.ALREADY_OPEN) W.shift_already_open else W.save_failed_not_saved)
                                })
                                busy = false; onChanged()
                            }
                        }
                    },
                    enabled = float != null && !busy,
                    // The words grey with the button (31 Oct 2026's lesson, RK-217): white on the disabled grey could not be read.
                    colors = ButtonDefaults.buttonColors(containerColor = c.brandGreen, contentColor = Color.White)
                ) { Text(word(W.shift_open), fontWeight = FontWeight.Bold) }
            } else {
                Text(words.text(W.shift_opened_at, Format.dateTime(closing.openedAt)), color = c.textMuted, fontSize = 13.sp)
                val now = (drawer as? Read.Ready)?.value
                if (now == null) ReadBox(drawer, onRetry = { again++ }) {}
                else {
                    // The close's own rule ([ShiftMath.expectedOf]): the figure shown is the figure kept.
                    val expected = ShiftMath.expectedOf(now)
                    Figure(word(W.dc_opening), shown(Format.money(closing.openingFloat)))
                    Figure(word(W.shift_cash_sales), shown(Format.money(now.taken)))
                    Figure(word(W.shift_cash_refunds), shown(if (now.back > 0.0) "−" + Format.money(now.back) else Format.money(0.0)))
                    // A named person's cash by hand; the owner's shift has none to show (his rows carry no name).
                    if (closing.user != null) {
                        Figure(word(W.z_cash_in), shown(Format.money(now.handIn)))
                        Figure(word(W.z_cash_out), shown(if (now.handOut > 0.0) "−" + Format.money(now.handOut) else Format.money(0.0)))
                    }
                    HorizontalDivider(color = c.line)
                    // With its minus, as the day report prints it (RK-210): a refund out of an empty drawer is − Rs 500.
                    Figure(word(W.z_expected), shown(Format.signedIfNegative(expected)), bold = true)
                    if (!figuresOpen && onLook != null) LookButton(onLook)
                    CalcField(countedText, { countedText = it }, Modifier.fillMaxWidth(), label = word(W.dc_counted))
                    val counted = amount(countedText)
                    val difference = counted?.let { LineMath.round(it - expected) }
                    // Not while he may not read the figures: the row, or the reason's box coming and going as he types, would tell him.
                    val differs = figuresOpen && difference != null && com.innovation313.roshankhata.data.Money.isNotZero(difference)
                    if (difference != null && differs) Figure(word(W.z_variance), signed(difference), color = if (difference < 0) c.owedToMe else c.iOwe, bold = true)
                    if (differs || askReason)
                        OutlinedTextField(reason, { reason = it }, Modifier.fillMaxWidth().tabLeaves(), label = { Text(word(W.z_variance_reason)) })
                    val needsReason = counted != null && ShiftMath.needsReason(expected, counted, reason)
                    Button(
                        onClick = {
                            counted?.let { n ->
                                busy = true
                                val id = closing.id
                                val shift = closing
                                scope.launch {
                                    // Read once more at the close: a ticket written since the figure was drawn is shown, with
                                    // the reason's box, instead of a refusal that has no box to answer in.
                                    val fresh = readOf { ShiftMath.drawer(dao, shift, System.currentTimeMillis()) }
                                    if (fresh is Read.Ready) drawer = fresh
                                    if (fresh is Read.Ready && ShiftMath.needsReason(ShiftMath.expectedOf(fresh.value), n, reason)) {
                                        askReason = true
                                        told = words.text(W.z_variance_reason)
                                        busy = false
                                        return@launch
                                    }
                                    val r = withContext(Dispatchers.IO) { runCatching { dao.closeShift(id, n, reason) } }
                                    told = r.fold({ s ->
                                        countedText = ""; reason = ""; chosen = null
                                        words.text(W.shift_closed) dot if (figuresOpen) words.text(W.z_variance) + ": " + signed(s.difference ?: 0.0) else null
                                    }, { e ->
                                        // The reason by its type, never by an English sentence (RK-142); what is typed stays.
                                        val noReason = (e as? ShiftRefused)?.why == ShiftRefused.Why.REASON_NEEDED
                                        if (noReason) askReason = true
                                        words.text(if (noReason) W.z_variance_reason else W.save_failed_not_saved)
                                    })
                                    busy = false; onChanged()
                                }
                            }
                        },
                        enabled = counted != null && (!needsReason || !figuresOpen) && !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = c.brandGreen, contentColor = Color.White)
                    ) { Text(word(W.shift_close), fontWeight = FontWeight.Bold) }
                }
                if (chosen != null) OutlinedButton(onClick = { chosen = null }) { Text(word(W.cancel), color = c.ink) }
            }
        }

        // ---- Everyone's open shifts: the owner and a manager may close one left open ----
        val others = open.filter { it.id != closing?.id }
        if (seeAll && others.isNotEmpty()) {
            Section(word(W.shift_open_now))
            others.forEach { s ->
                Row(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(who(s.user), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(words.text(W.shift_opened_at, Format.dateTime(s.openedAt)) dot Format.moneyLtr(s.openingFloat), color = c.textMuted, fontSize = 12.sp)
                        if (largeText()) OutlinedButton(onClick = { chosen = s.id }) { Text(word(W.shift_close), color = c.ink) }
                    }
                    if (!largeText()) OutlinedButton(onClick = { chosen = s.id }) { Text(word(W.shift_close), color = c.ink) }
                }
            }
        }

        // ---- The time clock: hours per person over the last seven days ----
        val shown = if (seeAll) recent else recent.filter { it.user == me }
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val hours = ShiftMath.hours(shown.filter { it.openedAt >= weekAgo })
        if (hours.isNotEmpty()) {
            Section(word(W.shift_week_hours))
            Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(10.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                hours.entries.sortedByDescending { it.value }.forEach { (user, h) -> Figure(who(user), words.text(W.shift_hours, Format.qty(Format.rough(h), null))) }
            }
        }

        // ---- Recent shifts: each with its float, what should have been there, what was, and the difference ----
        val closed = shown.filter { !it.isOpen }
        if (closed.isNotEmpty()) {
            Section(word(W.shift_recent))
            if (closing == null && !figuresOpen && onLook != null) LookButton(onLook)
            closed.forEach { s ->
                Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(10.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(who(s.user), Modifier.weight(1f), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(words.text(W.shift_hours, Calc.trim(Math.round((s.hours ?: 0.0) * 100.0) / 100.0)), color = c.inkSoft, fontSize = 13.sp)
                    }
                    Text(Format.dateTime(s.openedAt) + " – " + Format.dateTime(s.closedAt ?: s.openedAt), color = c.textMuted, fontSize = 12.sp)
                    Figure(word(W.z_expected), shown(Format.signedIfNegative(s.expected ?: 0.0)))
                    Figure(word(W.dc_counted), shown(Format.money(s.counted ?: 0.0)))
                    val d = s.difference ?: 0.0
                    if (figuresOpen && com.innovation313.roshankhata.data.Money.isNotZero(d)) Figure(word(W.z_variance), signed(d), color = if (d < 0) c.owedToMe else c.iOwe, bold = true)
                    s.note?.let { Text(it, color = c.inkSoft, fontSize = 12.sp) }
                }
            }
        }
    } }
}

/** Three dots, for a figure the person signed in may not read (the phone's BalancePrivacy.MASK_SHORT). */
private const val FIGURE_DOTS = "\u2022 \u2022 \u2022"

/** A cashier's way to the figures: a manager's or the owner's PIN for one look. */
@Composable
private fun LookButton(onLook: () -> Unit) =
    OutlinedButton(onClick = onLook) { Text(word(W.shift_figures_show), color = LocalRoshanColors.current.ink) }

/** A difference with its sign: short is "−", over is "+". */
private fun signed(d: Double): String = Format.unbroken((if (d < 0) "−" else if (d > 0) "+" else "") + Format.money(kotlin.math.abs(d)))

@Composable
private fun Section(title: String) {
    val c = LocalRoshanColors.current
    Text(title, Modifier.padding(top = 6.dp), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}

/** Text so large that a figure beside its label leaves the label a few letters (the bin's rule, lesson 58). */
@Composable
private fun largeText(): Boolean = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f

@Composable
private fun Figure(label: String, figure: String, color: Color? = null, bold: Boolean = false) {
    val c = LocalRoshanColors.current
    if (largeText()) {
        Column(Modifier.fillMaxWidth()) {
            Text(label, color = c.inkSoft, fontSize = 13.sp)
            Text(Format.figure(figure), Modifier.wholeFigure(), color = color ?: c.ink, fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = c.inkSoft, fontSize = 13.sp)
        Text(Format.figure(figure), Modifier.lastDigit().wholeFigure(), color = color ?: c.ink, fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}
