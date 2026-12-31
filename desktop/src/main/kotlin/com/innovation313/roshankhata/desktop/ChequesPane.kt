package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Cheque
import com.innovation313.roshankhata.data.ChequeStatus
import com.innovation313.roshankhata.data.ChequeWithParty
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Cheques on the computer (KMP Phase 7c), the phone's rules: a cheque is not
 * money until it clears. Pending ones first, soonest due on top. Clearing
 * posts the payment to the party's ledger in one transaction
 * ([KhataDao.clearCheque]); bounced and cancelled post nothing and can be
 * put back to pending; only a pending cheque may be edited.
 */
@Composable
fun ChequesPane(
    dao: KhataDao, parties: List<PartyWithBalance>, words: Words,
    /** The app's folder on this computer, where the cheques' pictures are kept (schema 43). */
    home: java.io.File,
    /** The pictures the other businesses' books point at, so a changed picture is never deleted from under them. */
    otherBooks: suspend () -> Set<String>? = { emptySet() },
    onLedgerChanged: () -> Unit
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val savingForm = rememberSaving()
    // A cheque that was not cleared, bounced, cancelled or put back (RK-251): it was believed done.
    var notSettled by remember { mutableStateOf<String?>(null) }
    // A cheque's picture (schema 43): shown large with Change and Remove, or chosen for one that has none — whatever
    // its state; a bounced cheque's picture, with the bank's memo, is the one most worth keeping.
    var viewingPhoto by remember { mutableStateOf<ChequeWithParty?>(null) }
    var photoProblem by remember { mutableStateOf<String?>(null) }
    val pickTitle = word(W.cheque_photo)
    fun setPhoto(id: Long, path: String?) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { Photos.purgingOrphans(dao, home, otherBooks) { dao.setChequePhotoPath(id, path) } }.isSuccess
            }
            if (!ok) photoProblem = words.text(W.photo_save_failed)
        }
    }
    fun pickFor(id: Long) {
        val src = Photos.pick(pickTitle) ?: return
        scope.launch {
            val path = withContext(Dispatchers.IO) { Photos.keep(home, src) }
            if (path == null) photoProblem = words.text(W.photo_save_failed) else setPhoto(id, path)
        }
    }
    val chequesRead by remember { dao.observeCheques() }.collectAsState(null)
    val cheques = chequesRead.orEmpty()
    var form by rememberSaveable { mutableStateOf<ChequeForm?>(null) }
    // A correction of a cheque another device settled meanwhile is not written; said (17 Nov 2026, L023).
    var editRefused by remember { mutableStateOf(false) }
    var acting by remember { mutableStateOf<ChequeWithParty?>(null) }
    var clearing by remember { mutableStateOf<ChequeWithParty?>(null) }
    var deleting by remember { mutableStateOf<ChequeWithParty?>(null) }
    var bouncing by remember { mutableStateOf<ChequeWithParty?>(null) }
    /** A cleared cheque whose clearing is to be taken back, and whose PIN allowed it. */
    var takingBack by remember { mutableStateOf<Pair<ChequeWithParty, String?>?>(null) }

    // The stamp (3 Nov 2026, the owner's mockup "Cheque — cleared / bounced stamp"): while it lands on the
    // cheque's row the list stays as it was; then the row leaves its tab and the rows below rise into its place.
    var frozen by remember { mutableStateOf<List<ChequeWithParty>?>(null) }
    var stamping by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    // Which stamp is the latest: an earlier one ending never cuts a later one short.
    val stampTurn = remember { intArrayOf(0) }

    /**
     * Writes [write] at once; once it is written the stamp lands, and only then does the list move on. Not written —
     * another device settled it meanwhile, or the write failed — is said, and nothing is stamped.
     */
    fun stamped(ch: ChequeWithParty, status: Int, after: () -> Unit = {}, write: suspend () -> Boolean) {
        val turn = ++stampTurn[0]
        frozen = cheques
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { runCatching { write() } }
                val refused = settleRefusal(result)
                if (refused != null) notSettled = words.text(refused)
                else {
                    after()
                    // With Windows' animations off there is no stamp to wait for: the row moves on at once.
                    if (DeskMotion.on) {
                        if (turn == stampTurn[0]) stamping = ch.id to status
                        kotlinx.coroutines.delay(CHEQUE_STAMP_MS)
                    }
                }
            } finally {
                if (turn == stampTurn[0]) {
                    stamping = null
                    frozen = null
                }
            }
        }
    }

    fun settle(ch: ChequeWithParty, status: Int?) {
        // Only from the state that allows it, in one transaction (25 Oct 2026, the audit): a cheque the
        // phone cleared meanwhile is never marked bounced here, so its payment cannot be posted twice.
        if (status != null) {
            stamped(ch, status) { dao.settleCheque(ch.id, status) }
            return
        }
        scope.launch {
            // Back to pending is refused for another reason than "no longer pending": it is said as not saved.
            val back = withContext(Dispatchers.IO) { runCatching { dao.settleCheque(ch.id, null) }.getOrDefault(false) }
            if (!back) notSettled = words.text(W.save_failed_not_saved)
        }
    }

    val pending = cheques.count { it.status == ChequeStatus.PENDING }
    // Due by today, received and written apart: one is a walk to the bank, the other money to have there.
    val (toBank, toPay) = cheques.filter { it.status == ChequeStatus.PENDING && daysUntil(it.dueDate) <= 0 }.partition { it.isReceived }
    val summary = when {
        toBank.isNotEmpty() || toPay.isNotEmpty() -> word(W.due_cheques_split, toBank.size, toPay.size)
        cheques.isEmpty() -> word(W.due_summary_empty)
        pending == 0 -> word(W.due_summary_all_settled)
        else -> word(W.due_summary_pending, pending)
    }
    // The Figma screen's three pills: pending, cleared, bounced (cancelled rides with bounced).
    var shownStatus by remember { mutableStateOf(ChequeStatus.PENDING) }
    val shown = (frozen ?: cheques).filter { ch ->
        when (shownStatus) {
            ChequeStatus.PENDING -> ch.status == ChequeStatus.PENDING
            ChequeStatus.CLEARED -> ch.status == ChequeStatus.CLEARED
            else -> ch.status == ChequeStatus.BOUNCED || ch.status == ChequeStatus.CANCELLED
        }
    }
    FluentPage(word(W.cheques), summary, scroll = false, actions = {
        FluentButton(word(W.add_cheque), { form = ChequeForm(null) }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
    }) {
        WrapRow {
            FluentPill(word(W.cheque_pending) dot pending, shownStatus == ChequeStatus.PENDING) { shownStatus = ChequeStatus.PENDING }
            FluentPill(word(W.cheque_cleared), shownStatus == ChequeStatus.CLEARED) { shownStatus = ChequeStatus.CLEARED }
            FluentPill(word(W.cheque_bounced), shownStatus == ChequeStatus.BOUNCED) { shownStatus = ChequeStatus.BOUNCED }
        }
        if (chequesRead == null) LoadBox(LoadState.Reading, onRetry = {}) { }
        else if (cheques.isEmpty()) {
            EmptyState("ic_tile_cheques", word(W.no_cheques), word(W.cheque_not_money_yet), Modifier.weight(1f)) {
                FluentButton(word(W.add_cheque), { form = ChequeForm(null) }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
            }
        } else if (shown.isEmpty()) {
            // Each tab says what it has none of (25 Oct 2026, the audit: an empty Cleared tab said "All settled").
            EmptyState("ic_tile_cheques", word(when (shownStatus) {
                ChequeStatus.PENDING -> W.due_summary_all_settled
                ChequeStatus.CLEARED -> W.cheque_none_cleared
                else -> W.cheque_none_bounced
            }), null, Modifier.weight(1f))
        } else ListCard(Modifier.weight(1f)) {
            TableHead(listOf(word(W.customer) to 0, word(W.cheque_number_hint).substringBefore("(").trim() to textWide(160, 1.1f), word(W.date_label) to textWide(170, 1.1f), word(W.amount) to textWide(120)), endAligned = setOf(3))
            ListBox(modifier = Modifier.weight(1f).fillMaxWidth()) {
                itemsIndexed(shown, key = { _, it -> it.id }) { i, ch ->
                    ChequeRow(ch, i, stamp = stamping?.takeIf { it.first == ch.id }?.second, modifier = Modifier.animateItem(
                        fadeInSpec = androidx.compose.animation.core.tween(DeskMotion.ms(200)),
                        placementSpec = androidx.compose.animation.core.tween(DeskMotion.ms(260), easing = DeskMotion.Standard),
                        fadeOutSpec = androidx.compose.animation.core.tween(DeskMotion.ms(200), easing = DeskMotion.StandardAccelerate)
                    )) { acting = ch }
                }
            }
        }
        if (toBank.isNotEmpty() || toPay.isNotEmpty()) HudhudGuest(com.innovation313.roshankhata.data.HudhudMoments.Place.DUE, line = word(W.hud_desk_due))
    }

    // The cheque's actions, then each question, in the app's own dialogs (Marhala 4: Material's had no frame of ours).
    acting?.let { ch ->
        val pending = ch.status == ChequeStatus.PENDING
        val canReopen = ch.status == ChequeStatus.BOUNCED || ch.status == ChequeStatus.CANCELLED
        AppDialog(onCloseRequest = { acting = null }, title = word(W.cheque_actions), state = rememberDialogState(width = fitW(460.dp), height = fitH(540.dp))) {
            DialogFrame(Format.name(ch.partyName), subtitle = chequeLine(ch), onClose = { acting = null },
                footer = { CancelButton({ acting = null }, kind = ButtonKind.STANDARD) }) {
                Column {
                    val Action: @Composable (String, Color, () -> Unit) -> Unit = { text, color, onClick ->
                        ActionRow(text, color) { acting = null; onClick() }
                    }
                    if (pending) {
                        // Edit only while pending: once cleared, the amount is also a ledger entry.
                        Action(word(W.edit_cheque), c.ink) { Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by -> form = ChequeForm(ch, by) } }
                        Action(word(W.mark_cleared), c.iOwe) { clearing = ch }
                        Action(word(W.mark_bounced), c.owedToMe) { bouncing = ch }
                        Action(word(W.mark_cancelled), c.ink) { settle(ch, ChequeStatus.CANCELLED) }
                    } else if (canReopen) {
                        // Bounced and cancelled never posted anything: back to pending moves no money.
                        Action(word(W.cheque_reopen), c.ink) { settle(ch, null) }
                    } else if (ch.status == ChequeStatus.CLEARED) {
                        // Its payment goes to the bin: whoever may change the book, or a PIN (B-10).
                        Action(word(W.cheque_take_back), c.owedToMe) { Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by -> takingBack = ch to by } }
                    }
                    // Its picture (schema 43), whatever its state.
                    if (!ch.photoPath.isNullOrBlank()) Action(word(W.view_photo), c.ink) { viewingPhoto = ch }
                    else Action(word(W.attach_photo), c.ink) { Gates.edit { pickFor(ch.id) } }
                    // L89 (8 Nov 2026 review): asked first, and written in who did what.
                    Action(word(W.delete_cheque), c.owedToMe) { Gates.edit { deleting = ch } }
                }
            }
        }
    }
    deleting?.let { ch ->
        AskDialog(
            word(W.delete_cheque), word(W.cheque_delete_confirm), word(W.delete_cheque), subtitle = chequeLine(ch), danger = true,
            onConfirm = {
                deleting = null
                scope.launch {
                    withContext(Dispatchers.IO) { dao.deleteChequeAudited(ch.id) }
                }
            },
            onDismiss = { deleting = null }
        )
    }
    clearing?.let { ch ->
        AskDialog(
            word(W.mark_cleared), word(W.cleared_confirm, Format.isolate(ch.partyName)), word(W.mark_cleared),
            subtitle = chequeLine(ch),
            onConfirm = {
                clearing = null
                val note = buildString {
                    append(words.text(W.cheque_note_prefix, ch.chequeNumber?.takeIf { it.isNotBlank() }?.let { "#$it" }.orEmpty()).trim())
                    ch.bankName?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                }
                stamped(ch, ChequeStatus.CLEARED, after = onLedgerChanged) { dao.clearCheque(ch.id, note) != null }
            },
            onDismiss = { clearing = null }
        )
    }
    bouncing?.let { ch ->
        AskDialog(
            word(W.mark_bounced), word(W.bounced_confirm), word(W.mark_bounced),
            subtitle = chequeLine(ch), danger = true,
            onConfirm = { bouncing = null; settle(ch, ChequeStatus.BOUNCED) },
            onDismiss = { bouncing = null }
        )
    }
    takingBack?.let { (ch, by) ->
        fun takeBack(bounced: Boolean) {
            takingBack = null
            scope.launch {
                val done = withContext(Dispatchers.IO) { runCatching { dao.takeBackClearing(ch.id, bounced, allowedBy = by) }.getOrDefault(false) }
                if (done) onLedgerChanged()
                notSettled = words.text(if (done) W.cheque_taken_back else W.save_failed_not_saved)
            }
        }
        AppDialog(onCloseRequest = { takingBack = null }, title = word(W.cheque_take_back), state = rememberDialogState(width = fitW(520.dp), height = fitH(340.dp))) {
            DialogFrame(word(W.cheque_take_back), subtitle = chequeLine(ch), onClose = { takingBack = null },
                footer = {
                    CancelButton({ takingBack = null }, kind = ButtonKind.STANDARD)
                    FluentButton(word(W.cheque_reopen), { takeBack(false) }, kind = ButtonKind.STANDARD)
                    FluentButton(word(W.mark_bounced), { takeBack(true) }, kind = ButtonKind.DANGER)
                }) {
                Text(word(W.cheque_take_back_message, Format.isolate(ch.partyName), Format.moneyLtr(ch.amount)), color = c.ink, fontSize = 14.sp)
            }
        }
    }
    form?.let { f ->
        val closeForm = { if (!savingForm.busy) form = null }
        AppDialog(
            onCloseRequest = closeForm,
            onPreviewKeyEvent = escCloses(closeForm),
            title = word(if (f.existing == null) W.add_cheque else W.edit_cheque),
            state = rememberDialogState(width = fitW(620.dp), height = fitH(640.dp))
        ) {
            Box(Modifier.fillMaxSize()) {
                ChequeEditor(
                    existing = f.existing,
                    parties = parties,
                    saving = savingForm.busy,
                    onSave = { cheque, photo ->
                        savingForm.run(scope) {
                            val kept = withContext(Dispatchers.IO) {
                                val old = f.existing
                                if (old == null) {
                                    // The cheque's picture is copied in only now, with the cheque (a form left leaves nothing).
                                    // With its row in Who did what (RK-036).
                                    val path = photo?.let { Photos.keep(home, it) }
                                    withPicture(path) { dao.insertChequeAudited(cheque.copy(photoPath = path)) }
                                    photo == null || path != null
                                } else {
                                    // Only while it is still pending, decided in the DAO with the gate and its row in
                                    // Who did what (17 Nov 2026, L023): status, settledAt, its entry and createdAt stay.
                                    if (!dao.editPendingCheque(cheque.copy(id = old.id), f.by)) editRefused = true
                                    true
                                }
                            }
                            form = null
                            if (!kept) photoProblem = words.text(W.photo_save_failed)
                        }
                    },
                    onCancel = closeForm
                )
            }
        }
    }
    viewingPhoto?.let { ch ->
        PhotoDialog(
            word(W.cheque_photo), ch.photoPath, onClose = { viewingPhoto = null },
            onChange = { viewingPhoto = null; Gates.edit { pickFor(ch.id) } },
            onRemove = { viewingPhoto = null; Gates.edit { setPhoto(ch.id, null) } }
        )
    }
    photoProblem?.let { TellDialog(word(W.cheque_photo), it, onClose = { photoProblem = null }) }
    notSettled?.let { TellDialog(word(W.cheques), it, onClose = { notSettled = null }) }
    if (editRefused) TellDialog(word(W.edit_cheque), word(W.cheque_edit_not_pending), onClose = { editRefused = false })
}

@Composable
private fun ActionRow(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text,
        Modifier.fillMaxWidth().press(onClick = onClick).padding(vertical = 12.dp),
        color = color, fontSize = 16.sp
    )
}

/** The form's subject: a new cheque (null) or one being edited. */
/** [by]: who let a cashier correct [existing] (a manager's PIN), checked again by the DAO (L023). */
private class ChequeForm(val existing: ChequeWithParty?, val by: String? = null)

/** A cheque said in one line under a dialog's title: its number, bank, amount and day. */
private fun chequeLine(ch: ChequeWithParty): String = listOfNotNull(
    ch.chequeNumber?.takeIf { it.isNotBlank() }?.let { Format.ltr("#$it") },
    ch.bankName?.takeIf { it.isNotBlank() },
    Format.money(ch.amount),
    Format.dateOnly(ch.dueDate)
).dotted()

/** Why a settled cheque was not: null when it was written, else the word to say (RK-251). */
internal fun settleRefusal(result: Result<Boolean>): String? = when {
    result.isFailure -> W.save_failed_not_saved
    result.getOrDefault(false) -> null
    else -> W.cheque_edit_not_pending
}

/** How long a stamp is on its row before the list moves on: it lands, is held to be read, and fades. */
private const val CHEQUE_STAMP_MS = 180L + 560L + 180L + 40L

@Composable
private fun ChequeRow(ch: ChequeWithParty, index: Int, stamp: Int?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    // While the stamp lands, the row wears the status it was given (its tag turns under the stamp).
    val status = stamp ?: ch.status
    val pending = status == ChequeStatus.PENDING
    val (statusWord, statusColour, statusTint) = when (status) {
        ChequeStatus.PENDING -> Triple(W.cheque_pending, Look.warn, Look.warnTint)
        ChequeStatus.CLEARED -> Triple(W.cheque_cleared, Look.accent, Look.accentTint)
        ChequeStatus.BOUNCED -> Triple(W.cheque_bounced, c.owedToMe, Look.getTint)
        else -> Triple(W.cheque_cancelled, c.textMuted, Look.subtle)
    }
    Column(modifier) {
    Box {
    // Settled cheques stay as a record: soft ink and their status tag, never faded under what can be read (RK-136).
    val quiet = !pending && stamp == null
    Row(
        Modifier.fillMaxWidth().press(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(ch.partyName, 32, index, rounded = true, id = ch.partyId)
            Column {
                Text(Format.name(ch.partyName), color = if (quiet) c.inkSoft else c.ink, fontSize = 14.sp, fontWeight = if (quiet) FontWeight.Normal else FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(word(if (ch.isReceived) W.cheque_received else W.cheque_issued), color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.width(textWide(160, 1.1f).dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(ch.chequeNumber?.takeIf { it.isNotBlank() }?.let { Format.ltr("#$it") } ?: "—", Modifier.weight(1f, fill = false), color = c.ink, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                // Its picture is kept (schema 43).
                if (!ch.photoPath.isNullOrBlank()) Glyph("ic_camera", c.textMuted, 14)
            }
            ch.bankName?.takeIf { it.isNotBlank() }?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
        Column(Modifier.width(textWide(170, 1.1f).dp)) {
            Text(Format.dateOnly(ch.dueDate), color = c.ink, fontSize = 13.sp, maxLines = 1)
            if (pending) {
                // The due date is what sends the owner to the bank today.
                val days = daysUntil(ch.dueDate)
                Text(
                    when {
                        days == 0 -> word(W.due_today)
                        days > 0 -> plural(WP.due_in_days, days, days)
                        else -> plural(WP.overdue_by_days, -days, -days)
                    },
                    color = if (days <= 0) c.owedToMe else c.textMuted, fontSize = 12.sp, fontWeight = if (days <= 0) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2
                )
            } else Tag(word(statusWord), statusColour, statusTint)
        }
        MoneyText(
            Format.money(ch.amount), if (quiet) c.inkSoft else if (ch.isReceived) Look.accent else c.owedToMe, Modifier.width(textWide(120).dp).lastDigit(),
            sizes = listOf(14, 12, 11, 10), weight = if (quiet) FontWeight.Normal else FontWeight.SemiBold, align = androidx.compose.ui.text.style.TextAlign.End
        )
    }
    if (stamp != null) ChequeStamp(stamp, Modifier.align(Alignment.Center))
    }
    Rule()
    }
}

/**
 * The stamp itself (the owner's mockup): CLEARED in green, BOUNCED in red, CANCELLED in grey, a little turned. It
 * lands in 180 ms from half again its size, an echo of its edge spreads and fades behind it, it is held to be read
 * and fades before the row leaves.
 */
@Composable
private fun ChequeStamp(status: Int, modifier: Modifier) {
    val c = LocalRoshanColors.current
    val (wordName, ink) = when (status) {
        ChequeStatus.CLEARED -> W.cheque_cleared to Look.accent
        ChequeStatus.BOUNCED -> W.cheque_bounced to c.owedToMe
        else -> W.cheque_cancelled to c.textMuted
    }
    val land = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val echo = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val leave = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        launch { land.animateTo(1f, androidx.compose.animation.core.tween(180, easing = DeskMotion.EmphasizedDecelerate)) }
        launch { echo.animateTo(1f, androidx.compose.animation.core.tween(300, delayMillis = 120, easing = DeskMotion.Standard)) }
        launch { leave.animateTo(1f, androidx.compose.animation.core.tween(180, delayMillis = 180 + 560, easing = DeskMotion.StandardAccelerate)) }
    }
    val text = word(wordName).uppercase()
    // Spaced capitals read as a stamp in Latin letters; joined scripts are never spaced apart.
    val shape = RoundedCornerShape(8.dp)
    Box(modifier.graphicsLayer { rotationZ = -10f }) {
        Box(
            Modifier.matchParentSize().graphicsLayer {
                val k = 1f + 0.14f * echo.value
                scaleX = k; scaleY = k
                alpha = if (echo.value > 0f) 0.35f * (1f - echo.value) else 0f
            }.border(3.dp, ink, shape)
        )
        Text(
            text,
            Modifier.graphicsLayer {
                val k = 1.5f - 0.5f * land.value
                scaleX = k; scaleY = k
                alpha = land.value * (1f - leave.value)
            }.border(3.dp, ink, shape).padding(horizontal = 12.dp, vertical = 3.dp),
            color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
            letterSpacing = spacedLetters(text, 2f)
        )
    }
}

/** Whole days from today to [due], negative once overdue. */
private fun daysUntil(due: Long): Int {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val day = Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(today, day).toInt()
}

@Composable
private fun ChequeEditor(
    existing: ChequeWithParty?,
    parties: List<PartyWithBalance>,
    /** Being written: Save and Cancel wait. */
    saving: Boolean,
    /** The cheque, and for a new one the picture chosen (schema 43), copied in when it is written. */
    onSave: (Cheque, java.io.File?) -> Unit,
    onCancel: () -> Unit
) {
    val c = LocalRoshanColors.current
    var partyId by rememberSaveable { mutableStateOf(existing?.partyId) }
    var search by rememberSaveable { mutableStateOf("") }
    var received by rememberSaveable { mutableStateOf(existing?.isReceived ?: true) }
    var amountText by rememberSaveable { mutableStateOf(existing?.amount?.let { Calc.trim(it) } ?: "") }
    var number by rememberSaveable { mutableStateOf(existing?.chequeNumber.orEmpty()) }
    var bank by rememberSaveable { mutableStateOf(existing?.bankName.orEmpty()) }
    val focus = rememberFocusFirstEmpty(amountText.isNotBlank(), bank.isNotBlank(), number.isNotBlank())
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var due by rememberSaveable { mutableStateOf(existing?.dueDate) }
    var photo by rememberSaveable { mutableStateOf<java.io.File?>(null) }
    var picking by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val amount = Calc.evalMoney(amountText)
    val needParty = word(W.select_party_first)
    val needAmount = word(Calc.amountWord(amountText))     // a figure typed below nought says so (BC-1392)
    val needDate = word(W.pick_date_first)

    // Esc and the ✕ ask first once anything differs from how the form opened (17 Nov 2026, audit L005); the party search
    // box is a way to choose, not something kept.
    fun formNow(): List<Any?> = listOf(partyId, received, amountText, number, bank, note, due, photo)
    val opened = rememberOpened(formNow())
    FormTyped { !saving && typedSince(opened, formNow()) }
    // The cheque's rule is said whole in the form (25 Oct 2026, the audit: as the subtitle it was cut to one line).
    DialogFrame(
        word(if (existing == null) W.add_cheque else W.edit_cheque), existing?.let { Format.name(it.partyName) },
        onClose = onCancel,
        footerStart = { problem?.let { StatusText(it, bad = true) } },
        footer = {
            CancelButton(onCancel, enabled = !saving)
            FluentButton(word(W.save), kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving, onClick = {
                val pid = partyId
                val date = due
                when {
                    pid == null -> problem = needParty
                    amount == null -> problem = needAmount
                    date == null -> problem = needDate
                    else -> onSave(
                        Cheque(
                            partyId = pid,
                            amount = amount,
                            isReceived = received,
                            chequeNumber = number.trim().ifEmpty { null },
                            bankName = bank.trim().ifEmpty { null },
                            dueDate = date,
                            note = note.trim().ifEmpty { null }
                        ),
                        photo
                    )
                }
            })
        }
    ) {
        Text(word(W.cheque_not_money_yet), color = c.textMuted, fontSize = 12.5.sp)
        TwoWay(word(W.cheque_received), word(W.cheque_issued), received) { received = it }
        // Who: picked from the book, so the cheque lands on a real party.
        PartyPicker(parties, partyId, { partyId = it; problem = null }, word(W.customer), word(W.cheque_party_hint), Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            FluentField(amountText, { amountText = it; problem = null }, Modifier.weight(1f), label = word(W.amount), prefix = com.innovation313.roshankhata.data.Currency.symbol, big = true, help = amount?.let { Format.money(it) } ?: (if (Calc.typedBelowZero(amountText)) word(W.amount_no_minus) else " "), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY, focusRequester = focus[0])
            DateBox(word(W.pick_due_date), due?.let { Format.dateOnly(it) }, word(W.pick_due_date), { picking = true }, Modifier.weight(1f), tall = true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FluentField(bank, { bank = it }, Modifier.weight(1f), label = word(W.bank_name_hint), focusRequester = focus[1])
            FluentField(number, { number = it }, Modifier.weight(1f), label = word(W.cheque_number_hint), focusRequester = focus[2])
        }
        FluentField(note, { note = it }, Modifier.fillMaxWidth(), label = word(W.note_optional), singleLine = false)
        // A new cheque's picture (schema 43); one already written changes it from its own actions.
        if (existing == null) FormPhoto(word(W.cheque_photo), photo) { photo = it }
    }

    if (picking) {
        DayPicker(due, onPick = { due = it; problem = null; picking = false }, onDismiss = { picking = false })
    }
}
