package com.innovation313.roshankhata.desktop

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.ReminderLadder
import com.innovation313.roshankhata.data.ReminderText
import com.innovation313.roshankhata.data.ShopSettings
import com.innovation313.roshankhata.data.WhatsAppNumber
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import java.io.File
import java.util.Properties

/**
 * Where the computer keeps the reminder ladder ([ReminderLadder], Marhala 4, 25 Oct 2026): one small file per
 * business beside the books, one line per customer in the ladder's own stored form — this computer's count of
 * reminders opened, as the phone keeps its own. Not in the book; the owner's backup carries it (22 Dec 2026, RK-030,
 * FileShopSettings.habits), so a restore writes this file: it is read again when it changed under the window.
 */
class ReminderStore(private val file: File) {
    private var readAt = -1L
    private var unread = false
    private val held = Properties()
    private val props: Properties
        get() {
            val at = file.lastModified()
            if (at != readAt) {
                // A file that could not be read is not an empty one (23 Dec 2026, BC-3215): what was held stays, it is tried
                // again at the next question, and nothing is written over it meanwhile.
                val fresh = Properties()
                unread = runCatching { if (file.exists()) file.inputStream().use { fresh.load(it) } }.isFailure
                if (!unread) { readAt = at; held.clear(); held.putAll(fresh) }
            }
            return held
        }

    @Synchronized
    fun state(partyId: Long): ReminderLadder.State? = ReminderLadder.decode(props.getProperty(partyId.toString()))

    /** One more reminder opened for [partyId] at [balanceNow]. A failed write is passed over: the next one counts again. */
    @Synchronized
    fun record(partyId: Long, balanceNow: Double, now: Long = System.currentTimeMillis(), sent: Int? = null) {
        // The step the owner sent, not only the one offered (3 Nov 2026 audit, M33).
        props.setProperty(partyId.toString(), ReminderLadder.encode(ReminderLadder.next(state(partyId), balanceNow, now, sent)))
        if (unread) return
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.outputStream().use { props.store(it, "Roshan Khata: reminders opened on this computer") }
            // In one move: the old counts stay when the new ones cannot be put in place (RK-057).
            replaceAtomically(tmp, file)
            readAt = file.lastModified()
        }
    }

    /**
     * The customers a reminder was opened for today on this computer (the phone's ReminderLog.openedToday):
     * Follow-up moves them to the foot and stops counting them as "to remind today" (25 Oct 2026, the audit:
     * on Windows that count never went down).
     */
    @Synchronized
    fun openedToday(now: Long = System.currentTimeMillis(), tz: java.util.TimeZone = java.util.TimeZone.getDefault()): Set<Long> {
        fun dayOf(t: Long) = DayMath.dayNumber(t, tz)
        val today = dayOf(now)
        return props.stringPropertyNames().mapNotNull { key ->
            val id = key.toLongOrNull() ?: return@mapNotNull null
            val s = ReminderLadder.decode(props.getProperty(key)) ?: return@mapNotNull null
            id.takeIf { dayOf(s.lastAt) == today }
        }.toSet()
    }

    /**
     * When each customer was last reminded from this computer (the ladder's last time), for Follow-up's
     * "reminded, nothing received since" ([com.innovation313.roshankhata.data.PaymentRequest], 29 Oct 2026).
     */
    @Synchronized
    fun lastReminded(): Map<Long, Long> = props.stringPropertyNames().mapNotNull { key ->
        val id = key.toLongOrNull() ?: return@mapNotNull null
        val s = ReminderLadder.decode(props.getProperty(key)) ?: return@mapNotNull null
        id to s.lastAt
    }.toMap()

    companion object {
        fun forBusiness(home: File, businessId: Long) = ReminderStore(fileOf(home, businessId))

        private fun fileOf(home: File, businessId: Long) = File(home, "reminders_b$businessId.properties")

        /** Another shop's book was put in this one's place: the steps were about its people ([BesideBook]). An open window sees it. */
        internal fun forget(home: File, businessId: Long) {
            val f = fileOf(home, businessId)
            listOf("", ".tmp", ".bak", ".bak.tmp").forEach { File(f.path + it).delete() }
        }
    }
}

/**
 * A payment reminder read over before it goes (Marhala 4; the phone's reminder preview): the ladder's next step
 * chosen (Gentle, Plain, Serious — the owner can pick another), the words in a box he can change, then WhatsApp
 * opens with them; the owner presses send himself. A customer with no number, or a computer that cannot open
 * WhatsApp, is told so here (25 Oct 2026, the audit: the button did nothing at all, silently). The words are
 * the phone's whole message (29 Oct 2026): the sale being chased on its own line and, under a reminder that
 * asks for money, how to pay from the Business Profile (ReminderText.paymentBlock) — read from [settings].
 */
@Composable
fun ReminderDialog(
    partyId: Long,
    name: String,
    phone: String?,
    balance: Double,
    /** The day the customer promised, if any (the gentle step names it), and the sale being chased. */
    facts: ReminderText.Facts,
    shopName: String?,
    settings: ShopSettings,
    store: ReminderStore,
    onClose: () -> Unit
) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val owes = Money.isPositive(balance)
    val state = remember(partyId) { store.state(partyId) }
    var step by remember(partyId) { mutableStateOf(if (owes) ReminderLadder.step(state, balance, System.currentTimeMillis()) else ReminderLadder.GENTLE) }
    val pay = remember(partyId) { if (owes) ReminderText.paymentBlock(words, settings) else "" }
    fun fill(s: Int) = ReminderText.signed(
        ReminderText.body(words, name, balance, facts.promisedDate, s, state?.firstAt, reference = facts.reference, faithWords = DeskFaith.customerWords) + pay, shopName
    )
    var text by remember(partyId) { mutableStateOf(fill(step)) }
    var trouble by remember { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf(false) }
    val number = phone?.let { WhatsAppNumber.of(it) }
    if (asking) {
        // "Did the message go?": Sent counts the reminder, Not sent (or closing the question) records nothing.
        AppDialog(onCloseRequest = onClose, title = word(W.reminder_sent_title), state = rememberDialogState(width = fitW(480.dp), height = fitH(280.dp))) {
            DialogFrame(word(W.reminder_sent_title), onClose = onClose, footer = {
                FluentButton(word(W.reminder_sent_no), onClose, kind = ButtonKind.STANDARD)
                FluentButton(word(W.reminder_sent_yes), {
                    if (owes) store.record(partyId, balance, sent = step)
                    onClose()
                }, kind = ButtonKind.ACCENT)
            }) {
                Text(word(W.reminder_sent_body, com.innovation313.roshankhata.ui.Format.isolate(name)), color = c.ink, fontSize = 14.sp)
            }
        }
        return
    }
    AppDialog(onCloseRequest = onClose, title = word(W.send_reminder), state = rememberDialogState(width = fitW(560.dp), height = fitH(600.dp)),
        // Words the owner changed are asked about before Esc or the ✕ throws them away (RK-244).
        dirty = { text != fill(step) }) {
        DialogFrame(
            title = word(W.send_reminder),
            subtitle = name,
            onClose = onClose,
            footer = {
                CancelButton(onClose, kind = ButtonKind.SUBTLE)
                FluentButton(word(W.open_whatsapp), {
                    if (number == null) { trouble = words.text(W.no_phone_number); return@FluentButton }
                    val opened = runCatching {
                        java.awt.Desktop.getDesktop().browse(java.net.URI("https://wa.me/$number?text=" +
                            java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")))
                    }
                    // Opening the browser/WhatsApp counts nothing (8 Nov 2026, the owner's phone test: a number not on
                    // WhatsApp opened "Invite", nothing was sent, and the reminder was counted all the same). The
                    // owner is asked once; only "Sent" records the ladder's step and "Reminded today".
                    opened.onSuccess { asking = true }.onFailure { trouble = failText(words, it) }
                }, kind = ButtonKind.ACCENT, icon = "ic_action_whatsapp")
            }
        ) {
            if (owes) {
                // The ladder's next step, chosen; another refills the words (as the phone's chips do).
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ReminderLadder.GENTLE to W.reminder_step_gentle, ReminderLadder.PLAIN to W.reminder_step_plain,
                        ReminderLadder.SERIOUS to W.reminder_step_serious).forEach { (s, label) ->
                        FluentPill(word(label), s == step) { if (s != step) { step = s; text = fill(s) } }
                    }
                }
            }
            val spoken = word(W.send_reminder)
            Outlined(
                value = text, onValueChange = { text = it; trouble = null },
                modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp).semantics { contentDescription = spoken },
                singleLine = false
            )
            Text(word(W.reminder_preview_help), color = c.textMuted, fontSize = 12.sp)
            if (number == null) Text(word(W.no_phone_number), color = c.owedToMe, fontSize = 13.sp)
            trouble?.let { Text(it, color = c.owedToMe, fontSize = 13.sp) }
        }
    }
}
