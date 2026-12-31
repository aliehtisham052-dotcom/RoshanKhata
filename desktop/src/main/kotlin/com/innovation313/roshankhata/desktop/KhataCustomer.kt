package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PartyWhen
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.QrTag
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.balanceColour
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Several entries of the open account chosen to delete (the phone's select mode, Marhala 4): which are ticked,
 * and what the bar's buttons do. The book keeps it, so its question and the bin's answer are the window's.
 */
class EntryPick(
    val chosen: Set<Long>,
    val onToggle: (Long) -> Unit,
    val onAll: (List<Long>) -> Unit,
    val onDelete: () -> Unit,
    val onCancel: () -> Unit
)

/**
 * The chosen party's account as the owner's mockup draws it (Marhala 4, 25 Oct 2026, in place of the shared
 * PartyLedgerScreen's Material page): the face, name and phone, the balance with its side in words; the
 * promised day and the season record as chips; I gave · F2, I got · F3 and the account's tools; then the
 * entries as a ledger — what, I gave, I got and the balance after each, day by day (the phone's running
 * balance). The search finds notes, goods, numbers and amounts (entryMatches); the days and the order are the
 * owner's to choose. 25 Oct 2026, the audit: the WhatsApp bar and the search sat above the name and the
 * balance, and the entries said neither what was sold nor where the account stood after each.
 *
 * The phone's customer page in full (the audit's list): who he is under the name (s/o, village); the balance
 * copied as a ready line by a click on it; the promised day changed from its chip (or ⋮); the customer's QR
 * card; several entries chosen and deleted at once ([pick]).
 */
@Composable
fun CustomerPane(
    party: PartyWithBalance,
    face: ImageBitmap?,
    /** Newest first, as the book reads them, with their goods lines. */
    entries: List<EntryWithItems>,
    /** "s/o Muhammad · Khichi": whichever of the father's name and the village are known, or null. */
    identity: String?,
    /** The day they promised, said ("Promised: 15 Nov"), and the season record, one line a season. */
    promise: String?,
    seasons: List<String>,
    onGave: () -> Unit,
    onGot: () -> Unit,
    onRemind: () -> Unit,
    onStatement: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onEntry: (LedgerEntry) -> Unit,
    /** The promised day's chooser; its chip opens it, and ⋮ too when [promiseInMenu] (the phone: agri shops). */
    onPromise: () -> Unit,
    promiseInMenu: Boolean,
    onQr: () -> Unit,
    /** Several entries being chosen to delete, or null; [onPickEntries] starts it. */
    pick: EntryPick?,
    onPickEntries: () -> Unit,
    modifier: Modifier = Modifier,
    /** The Payment Radar's reading (rememberRadar) and the promised day it weighs; null shows no chip. */
    radar: com.innovation313.roshankhata.data.PaymentRadar.Reading? = null,
    radarPromise: Long? = null,
    /** The reminder step he last paid after (ReminderLadder.learned), said among the reasons; 0 when not learnt. */
    radarTone: Int = 0,
    /**
     * The owner's private note (schema 43), or null: only that there is one shows, as a chip; its words open on a
     * click, as the Radar's reasons do — the customer may be looking at the screen across the counter.
     */
    note: String? = null,
    /** ⋮ → Send khata link (17 Nov 2026, audit L022; the phone's menu, after Customer QR); null shows no row. */
    onKhataLink: (() -> Unit)? = null,
    /** A payment has just brought this account to nought ([DeskVisits.cleared]): Hudhud is glad of it, at the page's foot. */
    cleared: Boolean = false
) {
    val c = LocalRoshanColors.current
    val shape = RoundedCornerShape(16.dp)
    var readingNote by remember(party.id) { mutableStateOf(false) }
    if (readingNote && note != null) NoteDialog(party.name, note, onEdit = { readingNote = false; onEdit() }) { readingNote = false }
    var explainingRadar by remember(party.id) { mutableStateOf(false) }
    if (explainingRadar && radar != null) RadarDialog(radar, radarPromise, radarTone) { explainingRadar = false }
    var query by remember(party.id) { mutableStateOf("") }
    var oldestFirst by remember(party.id) { mutableStateOf(false) }
    var days by remember(party.id) { mutableStateOf(PartyWhen.ALL) }
    // The balance after each entry, in the book's order (oldest first): gave adds, got takes off — the party's
    // own balance rule (partiesWithBalance), so the newest row's figure is the balance above.
    // Summed as decimals, so 0.10 + 0.20 − 0.30 is a settled 0, never a residue printed as 0.00.
    val after = remember(entries) {
        var run = java.math.BigDecimal.ZERO
        entries.map { it.entry }.sortedWith(compareBy({ it.timestamp }, { it.id })).associate { e ->
            val amount = java.math.BigDecimal.valueOf(e.amount)
            run = if (e.isGiven) run + amount else run - amount
            e.id to run.toDouble()
        }
    }
    // The three figure columns as wide as their longest figure (RK-226): in a fixed width its last digits vanished.
    val widths = ledgerWidths(entries, after)
    val goodsOf = remember(entries) { entries.associate { w -> w.entry.id to w.items.mapNotNull { it.itemName }.joinToString(" ") } }
    val window = days.window()
    // The search, the days and the order worked out off the window's thread (2 Dec 2026, the ANR audit's M3 found it on
    // the phone; here each key filtered and formatted a 5,000-line account on the thread that draws). A newer key, day
    // or order restarts the work and the older answer is never shown (produceState's effect is cancelled); null until
    // the first answer for this account, so its rows never show under another account's head.
    val worked: LedgerShown? = key(party.id) {
        produceState<LedgerShown?>(null, entries, goodsOf, query, oldestFirst, days) {
            value = withContext(Dispatchers.Default) { ledgerShown(entries, goodsOf, window, query, oldestFirst) }
        }.value
    }
    val shown = worked?.rows ?: emptyList()
    // The phone's tap on the balance: a ready line about it on the clipboard, and the side's words say so a moment.
    val clipLine = when {
        Money.isPositive(party.balance) -> word(W.copy_balance_owed, Format.isolate(party.name), Format.ltr(Format.money(party.balance)))
        Money.isNegative(party.balance) -> word(W.copy_balance_i_owe, Format.isolate(party.name), Format.ltr(Format.money(-party.balance)))
        else -> word(W.copy_balance_settled, Format.isolate(party.name), Format.ltr(Format.money(0.0)))
    }
    var copied by remember(party.id) { mutableStateOf(false) }
    var copyFailed by remember(party.id) { mutableStateOf(false) }
    if (copyFailed) CopyFailedDialog(clipLine) { copyFailed = false }
    LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
    Column(modifier.fillMaxSize().clip(shape).background(Look.layer).border(1.dp, Look.strokeCard, shape)) {
        // The head: who, how they stand, and what can be done.
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 13.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PartyFace(party, face, 44)
                Column(Modifier.weight(1f)) {
                    Text(Format.name(party.name), color = c.ink, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(party.phone?.takeIf { it.isNotBlank() }?.let { Format.ltr(it) }, word(if (party.isCustomer) W.customer else W.supplier))
                            .dotted(),
                        color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    identity?.let { Text(it, color = c.textMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                HoverTip(word(W.copy_details)) {
                    Column(
                        Modifier.clip(RoundedCornerShape(10.dp)).press(RoundedCornerShape(10.dp)) {
                            // "Copied" only when Windows took it (RK-239): another program can hold the clipboard.
                            if (copyText(clipLine)) copied = true else copyFailed = true
                        }.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(Format.money(kotlin.math.abs(party.balance)), color = balanceColour(party.balance), fontSize = 21.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        val tint = when {
                            Money.isPositive(party.balance) -> Look.getTint
                            Money.isNegative(party.balance) -> Look.chosen
                            else -> Look.subtle
                        }
                        Text(if (copied) "✓  " + word(W.copied) else word(sideOf(party.balance)),
                            Modifier.background(tint, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 2.dp),
                            color = if (Money.isZero(party.balance)) c.inkSoft else balanceColour(party.balance), fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }
            val radarShown = radar != null && radar.light != com.innovation313.roshankhata.data.PaymentRadar.Light.NONE
            if (promise != null || seasons.isNotEmpty() || radarShown || note != null) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Payment Radar (2 Nov 2026): the dot and the likely days; its reasons on a click.
                    if (radarShown && radar != null) RadarChip(radar) { explainingRadar = true }
                    // "Pays after the harvest" only where the shop has seasons; any other shop's promise is a promised payment (31 Oct 2026).
                    promise?.let { p -> HoverTip(word(if (LocalTrade.current.seasons) W.harvest_promise_menu else W.cf_kind_promised)) { AccountChip(p, Look.warn, Look.warnTint, "ic_calendar", onPromise) } }
                    seasons.forEach { AccountChip(it, Look.olive, Look.oliveTint, null) }
                    if (note != null) AccountChip(word(W.party_note_label), c.inkSoft, Look.subtle, "ic_note_small") { readingNote = true }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                WayButton(word(W.i_gave), "F2", "ic_arrow_gave", Look.gaveFill, Modifier.weight(1f), onGave)
                WayButton(word(W.i_got), "F3", "ic_arrow_got", Look.gotFill, Modifier.weight(1f), onGot)
                TintAction("ic_action_whatsapp", word(W.send_reminder), Look.leaf, Look.leafTint, size = 40, onClick = onRemind)
                TintAction("ic_pdf_doc", word(W.statement_pdf), Look.clay, Look.clayTint, size = 40, onClick = onStatement)
                TintAction("ic_edit", word(W.edit_party), c.inkSoft, Look.subtle, size = 40, onClick = onEdit)
                Box {
                    var open by remember { mutableStateOf(false) }
                    TintAction("ic_more_vert", word(W.more_options), c.inkSoft, Look.subtle, size = 40) { open = true }
                    // The phone's customer menu, in its order (Edit and Statement have their own buttons here).
                    DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Look.layer) {
                        DropdownMenuItem(text = { Text(word(W.customer_qr), color = c.ink, fontSize = 14.sp) }, onClick = { open = false; onQr() })
                        if (onKhataLink != null) {
                            DropdownMenuItem(text = { Text(word(W.clink_menu), color = c.ink, fontSize = 14.sp) }, onClick = { open = false; onKhataLink() })
                        }
                        if (promiseInMenu) {
                            DropdownMenuItem(text = { Text(word(W.harvest_promise_menu), color = c.ink, fontSize = 14.sp) }, onClick = { open = false; onPromise() })
                        }
                        DropdownMenuItem(text = { Text(word(W.select_entries_to_delete), color = c.ink, fontSize = 14.sp) },
                            onClick = { open = false; onPickEntries() }, enabled = entries.isNotEmpty())
                        HorizontalDivider(color = Look.line)
                        DropdownMenuItem(text = { Text(word(W.delete_party), color = c.owedToMe, fontSize = 14.sp) }, onClick = { open = false; onDelete() })
                    }
                }
            }
        }
        HorizontalDivider(color = Look.strokeCard)
        // The account's own search, its days and its order.
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 9.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FluentField(value = query, onValueChange = { query = it }, placeholder = word(W.search_entries), leadingIcon = "ic_search", modifier = Modifier.weight(1f))
            Box {
                var open by remember { mutableStateOf(false) }
                TintAction("ic_calendar", if (days == PartyWhen.ALL) word(W.filter_by_date) else word(days.word), Look.slate, Look.slateTint,
                    active = days != PartyWhen.ALL) { open = true }
                DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Look.layer) {
                    PartyWhen.entries.forEach { w ->
                        DropdownMenuItem(text = {
                            Text((if (w == days) "✓  " else "     ") + word(w.word), color = if (w == days) c.brandGreenText else c.ink, fontSize = 14.sp,
                                fontWeight = if (w == days) FontWeight.Bold else FontWeight.Normal)
                        }, onClick = { open = false; days = w })
                    }
                }
            }
            FluentButton(word(if (oldestFirst) W.sort_oldest else W.sort_newest), { oldestFirst = !oldestFirst }, kind = ButtonKind.STANDARD, icon = "ic_sort_arrows")
        }
        // Choosing several (the phone's select mode): how many, Select all (the entries shown), Delete, Cancel.
        // What is deleted is what is seen: a tick the search or the days now hide is taken off, never binned unseen.
        // Only once the list is worked out: before that nothing is seen yet, and no tick is taken off for it.
        if (pick != null && worked != null) {
            val visible = remember(shown) { shown.mapTo(HashSet()) { it.entry.id } }
            LaunchedEffect(visible, pick.chosen) {
                if (!visible.containsAll(pick.chosen)) pick.onAll(pick.chosen.filter { it in visible })
            }
        }
        pick?.let { p ->
            KhataSelectBar(
                p.chosen.size,
                onAll = { p.onAll(shown.map { it.entry.id }) },
                onDelete = p.onDelete,
                onCancel = p.onCancel,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }
        LedgerHead(widths)
        if (worked == null) {
            // Being worked out: the room the list takes, nothing said yet.
            Spacer(Modifier.fillMaxWidth().weight(1f))
        } else if (shown.isEmpty()) {
            Text(
                word(if (entries.isEmpty()) W.party_entries_hint else W.entries_no_match),
                Modifier.fillMaxWidth().weight(1f).padding(32.dp),
                color = c.textMuted, fontSize = 14.sp, textAlign = TextAlign.Center
            )
        } else {
            val byDay = worked.byDay
            ListBox(modifier = Modifier.fillMaxWidth().weight(1f)) {
                byDay.forEach { (day, rows) ->
                    item(key = "day-$day") { DayHead(rows.first().entry.timestamp, rows.size) }
                    items(rows, key = { it.entry.id }) { w ->
                        val id = w.entry.id
                        LedgerRow(w, after[id] ?: 0.0, widths, picking = pick != null, ticked = pick?.chosen?.contains(id) == true) {
                            if (pick != null) pick.onToggle(id) else onEntry(w.entry)
                        }
                    }
                }
            }
        }
        if (cleared) HudhudGuest(com.innovation313.roshankhata.data.HudhudMoments.Place.CLEARED, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), word(W.hud_desk_cleared))
    }
}

/** When nobody is chosen yet: what the right side is for (25 Oct 2026, the audit: it stood empty). */
@Composable
fun NoPartyChosen(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.fillMaxSize().clip(shape).background(Look.layer).border(1.dp, Look.strokeCard, shape)) {
        EmptyState("ic_tile_khata", word(W.nav_khata), word(W.khata_pick_party))
    }
}

/**
 * The customer's own QR card (the phone's Customer QR, Marhala 4): the code that opens this account when it is
 * held to the counter's scanner, the name above it for the owner. Saved as a picture it is the code alone — the
 * name would tell anyone it is forwarded to whose it is; the code tells nobody, it opens only inside this book.
 * A customer from an old backup without a code is given one, saved before it is drawn, so a card never carries
 * a code the book does not know.
 */
@Composable
fun CustomerQrDialog(dao: KhataDao, partyId: Long, name: String, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    var picture by remember(partyId) { mutableStateOf<java.awt.image.BufferedImage?>(null) }
    // What happened last: the file it was saved to, or why it was not (then said in red).
    var said by remember(partyId) { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(partyId) {
        withContext(Dispatchers.IO) {
            runCatching {
                val p = dao.getParty(partyId) ?: error("party $partyId")
                val token = p.qrToken ?: QrTag.newToken().also { fresh -> dao.setPartyQrToken(p.id, fresh) }
                PhoneSync.qr(QrTag.payload(token), 520)
            }
        }.onSuccess { picture = it }.onFailure { said = failText(words, it) to true }
    }
    val shownPicture = remember(picture) { picture?.toComposeImageBitmap() }
    val saveTitle = word(W.customer_qr_save_picture)
    AppDialog(onCloseRequest = onClose, title = word(W.customer_qr), state = rememberDialogState(width = fitW(440.dp), height = fitH(580.dp))) {
        DialogFrame(
            title = word(W.customer_qr),
            subtitle = Format.name(name),
            onClose = onClose,
            footer = {
                CancelButton(onClose, kind = ButtonKind.SUBTLE)
                FluentButton(saveTitle, {
                    val img = picture ?: return@FluentButton
                    // Asks before an existing picture is replaced, and writes the new one whole or not at all (RK-271).
                    val file = saveAs(saveTitle, "RoshanKhata_QR", "png", folder = "Pictures") ?: return@FluentButton
                    saving.run(scope) {
                        said = withContext(Dispatchers.IO) {
                            runCatching { writeWhole(file) { tmp -> check(javax.imageio.ImageIO.write(img, "png", tmp)) { "png" } } }
                                .map { words.text(W.report_saved_to, file.absolutePath) to false }
                                .getOrElse { failText(words, it) to true }
                        }
                    }
                }, kind = ButtonKind.ACCENT, icon = "ic_download", enabled = picture != null && !saving.busy)
            }
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(268.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, Look.strokeCard, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center) {
                    shownPicture?.let { Image(it, contentDescription = word(W.customer_qr), modifier = Modifier.size(252.dp)) }
                }
            }
            Text(word(W.customer_qr_hint), color = c.textMuted, fontSize = 12.5.sp)
            said?.let { (text, trouble) -> Text(text, color = if (trouble) c.owedToMe else c.inkSoft, fontSize = 12.5.sp) }
        }
    }
}

/** The ledger's column heads: what, I gave, I got, the balance after it. */
@Composable
private fun LedgerHead(widths: LedgerWidths) {
    val head = Look.warn
    Row(
        Modifier.fillMaxWidth().background(Look.layerAlt).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HeadCell(word(W.details), Modifier.weight(1f), false, head)
        HeadCell(word(W.i_gave), Modifier.width(widths.figure), true, head)
        HeadCell(word(W.i_got), Modifier.width(widths.figure), true, head)
        HeadCell(word(W.pdf_stmt_balance), Modifier.width(widths.balance), true, head)
    }
    HorizontalDivider(color = Look.line)
}

@Composable
private fun HeadCell(text: String, m: Modifier, end: Boolean, color: Color) = Text(
    text.uppercase(), m, color = color, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = spacedLetters(text, 0.7f),
    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (end) TextAlign.End else TextAlign.Start
)

/** A day's heading: Today, Yesterday or the day, and how many entries it holds. */
@Composable
private fun DayHead(at: Long, count: Int) {
    val c = LocalRoshanColors.current
    val zone = java.time.ZoneId.systemDefault()
    val day = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today = java.time.LocalDate.now(zone)
    val near = day == today || day == today.minusDays(1)
    // Asked each time, as DateWords says: it keeps its own formatters, and the shop's calendar or clock may change.
    val date = DateWords.formatter("EEE, d MMM").format(java.util.Date(at))
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 9.dp, bottom = 3.dp), verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(dayWords(at), color = Look.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(if (near) date dot plural(WP.pdf_stmt_entries, count, count) else plural(WP.pdf_stmt_entries, count, count), color = c.textMuted, fontSize = 11.sp, maxLines = 1)
    }
}

/**
 * One entry: what it was (the goods, else how it was paid, else its note), when and its number, the two sides and
 * the balance after. While several are being chosen ([picking]) a tick stands before it and a click ticks it.
 */
@Composable
private fun LedgerRow(w: EntryWithItems, balanceAfter: Double, widths: LedgerWidths, picking: Boolean, ticked: Boolean, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    val e = w.entry
    val goods = w.orderedItems().filter { !it.itemName.isNullOrBlank() }.joinToString(", ") { i ->
        i.itemName!!.trim() dot i.quantity?.let { q -> Format.qty(q, i.unit) }
    }
    val note = e.note?.trim()?.takeIf { it.isNotEmpty() }
    // A property of a class in another module is never smart-cast: read into a val first.
    val method = e.paymentMethod
    val title = when {
        goods.isNotEmpty() -> goods
        method != null -> (PaymentMethod.said(LocalWords.current, method, e.paymentRef) ?: method) dot note
        note != null -> note
        else -> word(if (e.isGiven) W.i_gave else W.i_got)
    }
    val time = DateWords.formatter("h:mm a").format(java.util.Date(e.timestamp))
    val sub = listOfNotNull(
        time,
        e.entryNumber.takeIf { it.isNotBlank() }?.let { Format.ltr(it) },
        note.takeIf { goods.isNotEmpty() },
        if (e.isQarzeHasna) word(W.pdf_stmt_qarze_hasna) else null,
        if (e.entryKind == com.innovation313.roshankhata.data.EntryKind.OPENING) word(W.pdf_stmt_opening) else null
    ).dotted()
    val none = c.textMuted.copy(alpha = 0.55f)
    Row(
        Modifier.fillMaxWidth().background(eased(if (ticked) Look.chosen else Color.Transparent))
            .then(if (ticked) Modifier.border(1.5.dp, Look.accent) else Modifier)
            .press(role = if (picking) Role.Checkbox else Role.Button, selected = if (picking) ticked else null, onClick = onClick)
            .padding(start = if (picking) 6.dp else 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (picking) Checkbox(checked = ticked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = c.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(if (e.isGiven) figure(e.amount) else "—", Modifier.width(widths.figure).lastDigit(0), color = if (e.isGiven) c.owedToMe else none,
            fontSize = 13.sp, fontWeight = if (e.isGiven) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        Text(if (!e.isGiven) figure(e.amount) else "—", Modifier.width(widths.figure).lastDigit(1), color = if (!e.isGiven) c.iOwe else none,
            fontSize = 13.sp, fontWeight = if (!e.isGiven) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        Text(figure(balanceAfter, signed = true), Modifier.width(widths.balance).lastDigit(2),
            color = c.inkSoft, fontSize = 12.5.sp, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = Look.line)
}

/**
 * A figure in the ledger's columns: the amount without the currency sign (the head says what it is). [signed]: the
 * balance column, where money the shop owes carries its minus — inside the left-to-right run, so an Urdu line
 * reads −500 and not 500−. A residue below half a paisa is a settled 0.
 */
private fun figure(v: Double, signed: Boolean = false): String {
    val minus = signed && Money.isNegative(v)
    val m = Format.money(if (Money.isZero(v)) 0.0 else v)
    return Format.ltr((if (minus) "−" else "") + m.substringAfter(' ', m))
}

/** The owner's private note read (schema 43): its words, and Edit details to change them. Never printed anywhere. */
@Composable
private fun NoteDialog(name: String, note: String, onEdit: () -> Unit, onClose: () -> Unit) {
    val title = word(W.party_note_label)
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = title,
        state = androidx.compose.ui.window.rememberDialogState(width = fitW(500.dp), height = fitH(380.dp))) {
        DialogFrame(title, subtitle = Format.name(name), onClose = onClose, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
            FluentButton(word(W.edit_details), onEdit, kind = ButtonKind.ACCENT, icon = "ic_edit")
        }) {
            Text(note, color = LocalRoshanColors.current.ink, fontSize = 14.sp)
            Text(word(W.party_note_help), color = LocalRoshanColors.current.textMuted, fontSize = 12.sp)
        }
    }
}

/** A small fact under the name: the promised day (a click changes it), a season paid on time. */
@Composable
private fun AccountChip(text: String, ink: Color, tint: Color, icon: String?, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.atLeastTall(26.dp).clip(shape).background(tint)
            .then(if (onClick != null) Modifier.press(shape, onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        icon?.let { Glyph(it, ink, 13) }
        Text(text, color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

/** I gave / I got (and the cashbook's Money in / out): the way's colour, its arrow, its words and its key, if any. */
@Composable
internal fun WayButton(text: String, key: String?, icon: String, fill: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.atLeastTall(40.dp).clip(RoundedCornerShape(12.dp)).background(fill)
            // By night an edge keeps the button's shape on the dark card (RK-247), and the hover darkens the lighter fill
            // instead of paling it, so that the white words stay at 4.5:1 and more.
            .then(if (isDark()) Modifier.border(1.dp, Look.edge, RoundedCornerShape(12.dp)) else Modifier)
            .press(RoundedCornerShape(12.dp), wash = if (isDark()) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.12f), onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Glyph(icon, Color.White, 16)
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        if (key != null) {
            Spacer(Modifier.width(8.dp))
            Text(key, Modifier.border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp),
                color = if (isDark()) Color.White else Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/** L33 (8 Nov 2026): the figure columns grow with the text size (sp text in fixed dp columns was cut at 130%+). */
private val LEDGER_FIGURE: androidx.compose.ui.unit.Dp
    @Composable get() = 80.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
private val LEDGER_BALANCE: androidx.compose.ui.unit.Dp
    @Composable get() = 84.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)

/** How wide the ledger's figure columns are: each side's figures, and the balance after. */
internal class LedgerWidths(val figure: androidx.compose.ui.unit.Dp, val balance: androidx.compose.ui.unit.Dp)

/** The columns wide enough for this account's longest figures, never narrower than they were, nor so wide that the words go. */
@Composable
private fun ledgerWidths(entries: List<EntryWithItems>, after: Map<Long, Double>): LedgerWidths {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val base = androidx.compose.material3.LocalTextStyle.current
    val least = LEDGER_FIGURE
    val leastBalance = LEDGER_BALANCE
    val amount = remember(entries) { longestFigure(entries.map { it.entry.amount }) }
    val balance = remember(after) { longestFigure(after.values) }
    return remember(amount, balance, density, base, least, leastBalance) {
        fun room(text: String, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight) = with(density) {
            measurer.measure(text, base.merge(androidx.compose.ui.text.TextStyle(fontSize = size, fontWeight = weight)), softWrap = false, maxLines = 1).size.width.toDp()
        } + 2.dp
        LedgerWidths(
            room(figure(amount), 13.sp, FontWeight.Bold).coerceIn(least, least * 1.5f),
            room(figure(balance, signed = true), 12.5.sp, FontWeight.Normal).coerceIn(leastBalance, leastBalance * 1.5f)
        )
    }
}

/** Of [values], the one that takes the most room written as a figure: its digits, their commas, its decimals and its minus. */
internal fun longestFigure(values: Collection<Double>): Double {
    fun length(v: Double): Int {
        val whole = kotlin.math.abs(v)
        var digits = 1
        var left = whole / 10
        while (left >= 1.0 && digits < 18) { digits++; left /= 10 }
        return digits + (digits - 1) / 3 + (if (whole % 1.0 != 0.0) 3 else 0) + (if (v < 0) 1 else 0)
    }
    return values.maxByOrNull { length(it) } ?: 0.0
}

/** The clipboard would not take [text] (RK-239): said, with the words there to select and Copy to try again. */
@Composable
internal fun CopyFailedDialog(text: String, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val title = word(W.copy_details)
    AppDialog(onCloseRequest = onClose, title = title, state = rememberDialogState(width = fitW(480.dp), height = fitH(300.dp))) {
        DialogFrame(title, onClose = onClose, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
            FluentButton(title, { if (copyText(text)) onClose() }, kind = ButtonKind.ACCENT)
        }) {
            StatusText(word(W.copy_failed_clip), bad = true)
            androidx.compose.foundation.text.selection.SelectionContainer { Text(text, color = c.ink, fontSize = 14.sp) }
        }
    }
}

/** An account's entries as the page shows them: [rows] in order, and the same rows under their days ([byDay]). */
internal class LedgerShown(val rows: List<EntryWithItems>, val byDay: List<Pair<java.time.LocalDate, List<EntryWithItems>>>)

/**
 * The entries of an account the page's search ([entryMatches]), days ([window]) and order keep, grouped by day. On
 * Dispatchers.Default (CustomerPane): reads only its arguments.
 */
internal fun ledgerShown(
    entries: List<EntryWithItems>, goodsOf: Map<Long, String>, window: LongRange?, query: String, oldestFirst: Boolean
): LedgerShown {
    val rows = entries.filter { w -> (window == null || w.entry.timestamp in window) && entryMatches(w.entry, goodsOf[w.entry.id], query) }
        .let { l -> if (oldestFirst) l.sortedWith(compareBy({ it.entry.timestamp }, { it.entry.id })) else l }
    val zone = java.time.ZoneId.systemDefault()
    return LedgerShown(rows, rows.groupBy { java.time.Instant.ofEpochMilli(it.entry.timestamp).atZone(zone).toLocalDate() }.toList())
}
