package com.innovation313.roshankhata.desktop

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.PaymentRadar
import com.innovation313.roshankhata.data.LedgerPoint
import com.innovation313.roshankhata.data.PromiseLog
import com.innovation313.roshankhata.data.ReminderLadder
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Payment Radar on the computer (2 Nov 2026), the phone's RadarUi in the window's own controls: a chip on
 * the customer's account with the dot and the likely days of the next payment, its reasons on a click, and
 * the switch under More (kept in app.properties: each device of a shop says its own). The reading is the
 * shared [PaymentRadar]; the judgement is never on the chip itself.
 */
object RadarDesk {
    private const val KEY = "radar_on"
    private const val SHOP_TTL_MS = 10L * 60 * 1000
    private var prefs: AppPrefs? = null

    /** On unless the owner turned it off on this computer. Compose reads it, so a switch repaints at once. */
    var on by mutableStateOf(true)
        private set

    fun attach(p: AppPrefs) {
        prefs = p
        on = p.prop(KEY)?.toBooleanStrictOrNull() ?: true
    }

    fun set(value: Boolean) {
        prefs?.setProp(KEY, value.toString())
        on = value
    }

    private var shopFor = 0
    private var shopAt = 0L
    private var shopDays: Int? = null

    /** This shop's normal, read again after ten minutes or for another book. */
    suspend fun shopDays(dao: KhataDao): Int? {
        val key = System.identityHashCode(dao)
        val now = System.currentTimeMillis()
        if (key == shopFor && now - shopAt < SHOP_TTL_MS) return shopDays
        val days = withContext(Dispatchers.IO) { runCatching { PaymentRadar.shopTypicalDays(com.innovation313.roshankhata.data.LedgerLines.customers(dao)) }.getOrNull() }
        shopFor = key; shopAt = now; shopDays = days
        return days
    }
}

/** A customer's reading from the entries his account already shows; null when off, a supplier, or nothing yet. */
@Composable
fun rememberRadar(dao: KhataDao, partyId: Long, isCustomer: Boolean, entries: List<EntryWithItems>, promise: Long?): PaymentRadar.Reading? {
    var reading by remember(partyId) { mutableStateOf<PaymentRadar.Reading?>(null) }
    // The owner's and a manager's to read, not a cashier's at the counter (3 Nov 2026 audit, L31).
    val on = RadarDesk.on && isCustomer &&
        com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)
    LaunchedEffect(partyId, entries, promise, on) {
        reading = if (!on) null else runCatching {
            val shop = RadarDesk.shopDays(dao)
            // The promised days written on this computer (PromiseLog), for promises kept and broken.
            val promises = withContext(Dispatchers.IO) { runCatching { PromiseLog.of(dao.promiseLog(partyId)) }.getOrDefault(emptyList()) }
            // Goods bought from him on a bill are no payment (B-08).
            val bills = withContext(Dispatchers.IO) { runCatching { dao.billEntryIdsOf(partyId) }.getOrDefault(emptyList()) }.toHashSet()
            withContext(Dispatchers.Default) {
                PaymentRadar.read(
                    // With their pairing and loan mark (3 Nov 2026 audit, M26/M34), as the phone reads them.
                    entries.map { LedgerPoint(partyId, it.entry.timestamp, it.entry.amount, it.entry.isGiven, id = it.entry.id, pairedEntryId = it.entry.pairedEntryId, isQarzeHasna = it.entry.isQarzeHasna, isOpening = it.entry.entryKind == com.innovation313.roshankhata.data.EntryKind.OPENING, isBill = it.entry.id in bills) },
                    System.currentTimeMillis(), shop, promise, promises
                )
            }
        }.getOrNull()
    }
    return if (on) reading else null
}

@Composable
private fun dotColour(r: PaymentRadar.Reading): Color? = when (r.light) {
    PaymentRadar.Light.GREEN -> Look.leaf
    PaymentRadar.Light.AMBER -> Look.warn
    PaymentRadar.Light.RED -> LocalRoshanColors.current.owedToMe
    PaymentRadar.Light.NONE -> null
}

private fun short(t: Long) = DateWords.format("d MMM", t)

/** The chip: the dot and the likely days of the next payment (else the feature's name); nothing when there is nothing to say. */
@Composable
fun RadarChip(r: PaymentRadar.Reading, onClick: () -> Unit) {
    val dot = dotColour(r) ?: return
    val c = LocalRoshanColors.current
    val shape = RoundedCornerShape(8.dp)
    val from = r.nextFrom
    val to = r.nextTo
    val text = if (from != null && to != null) word(W.radar_next_short, short(from), short(to)) else word(W.radar_title)
    HoverTip(word(W.radar_title)) {
        Row(
            Modifier.atLeastTall(26.dp).clip(shape).background(Look.subtle).press(shape, onClick = onClick).padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // A shape by light, not colour alone (3 Nov 2026 audit, M45): circle, diamond, triangle — and the light
            // in words for a screen reader. Still no word on the face for a customer to read.
            val mark = when (r.light) { PaymentRadar.Light.AMBER -> "\u25C6"; PaymentRadar.Light.RED -> "\u25B2"; else -> "\u25CF" }
            val said = when (r.light) {
                PaymentRadar.Light.GREEN -> word(W.radar_on_time)
                PaymentRadar.Light.AMBER -> word(W.radar_late)
                PaymentRadar.Light.RED -> word(W.radar_very_late)
                PaymentRadar.Light.NONE -> ""
            }
            Text(mark, color = dot, fontSize = 11.sp, modifier = Modifier.semantics { contentDescription = said })
            Text(text, color = c.inkSoft, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Every reason, one line each, in the owner's language (the phone's RadarUi.reasons); [tone] the step that worked. In the
 * computer's words ([DeskWords]): the last line says the reading is worked out on this computer, not "this phone".
 */
@Composable
fun radarReasons(r: PaymentRadar.Reading, promise: Long?, tone: Int = 0): String {
    val words = LocalWords.current
    val desk = remember(words) { DeskWords.of(words) }
    return radarReasonsText(desk, r, promise, tone)
}

/**
 * The Radar's reasons in [words] — the one rule (17 Nov 2026): the reasons dialog above and Hudhud's answer
 * (HudhudDeskEnv.radarReasons, made off the window's thread) both say these lines; there were two copies of it.
 */
fun radarReasonsText(words: Words, r: PaymentRadar.Reading, promise: Long?, tone: Int = 0): String {
    fun days(n: Int) = words.plural(WP.radar_days, n, n)
    val lines = mutableListOf<String>()
    lines += words.text(when (r.light) {
        PaymentRadar.Light.GREEN -> W.radar_on_time
        PaymentRadar.Light.AMBER -> W.radar_late
        PaymentRadar.Light.RED -> W.radar_very_late
        PaymentRadar.Light.NONE -> W.radar_new
    })
    r.typicalDays?.let { lines += words.text(W.radar_typical, days(it)) }
    r.shopDays?.let { lines += words.text(W.radar_shop_typical, days(it)) }
    r.oldestOpenDays?.takeIf { it > 0 }?.let { lines += words.text(W.radar_oldest, days(it)) }
    r.payDay?.let { lines += words.text(W.radar_pay_day, it.toString()) }
    val from = r.nextFrom
    val to = r.nextTo
    if (from != null && to != null) lines += words.text(W.radar_next, short(from), short(to))
    if (r.promiseOverdue && promise != null) lines += words.text(W.radar_promise_passed, Format.dateOnly(promise))
    if (r.behindHabit) lines += words.text(W.radar_behind)
    val promised = r.promisesKept + r.promisesBroken
    if (promised > 0) lines += words.text(W.radar_promises, r.promisesKept.toString(), promised.toString())
    when (tone) {
        ReminderLadder.GENTLE -> W.reminder_step_gentle
        ReminderLadder.PLAIN -> W.reminder_step_plain
        ReminderLadder.SERIOUS -> W.reminder_step_serious
        else -> null
    }?.let { lines += words.text(W.radar_tone, words.text(it)) }
    return lines.joinToString("\n") { "\u2022 $it" } + "\n\n" + words.text(W.radar_private)
}

/**
 * The reasons, read and closed with OK; Turn off stands apart and quiet (RK-238: it was the green button, so finishing the
 * reading switched the Radar off for every customer on this computer).
 */
@Composable
fun RadarDialog(r: PaymentRadar.Reading, promise: Long?, tone: Int = 0, onClose: () -> Unit) {
    val title = word(W.radar_title)
    AppDialog(onCloseRequest = onClose, title = title, state = androidx.compose.ui.window.rememberDialogState(width = fitW(480.dp), height = fitH(420.dp))) {
        DialogFrame(title, onClose = onClose, footerStart = {
            FluentButton(word(W.radar_turn_off), { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { RadarDesk.set(false); onClose() } }, kind = ButtonKind.SUBTLE)
        }, footer = {
            FluentButton(word(W.ok), onClose, kind = ButtonKind.ACCENT)
        }) {
            Text(radarReasons(r, promise, tone), color = LocalRoshanColors.current.ink, fontSize = 14.sp)
        }
    }
}

/** More → Payment Radar: what it is, and the one switch. */
@Composable
fun RadarSettingsDialog(onClose: () -> Unit) = SwitchesGate(onClose) { RadarSwitch(onClose) }

@Composable
private fun RadarSwitch(onClose: () -> Unit) {
    val isOn = RadarDesk.on
    AskDialog(
        title = word(W.radar_title),
        text = word(W.radar_switch_help_pc) + "\n\n" + word(W.radar_private_pc),
        confirm = word(if (isOn) W.radar_turn_off else W.radar_turn_on),
        onConfirm = { RadarDesk.set(!isOn); onClose() },
        onDismiss = onClose,
        height = 340
    )
}
