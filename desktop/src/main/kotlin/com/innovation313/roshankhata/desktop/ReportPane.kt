package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.EntryWithParty
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerCsv
import com.innovation313.roshankhata.data.PartyWhen
import com.innovation313.roshankhata.data.ReportWindow
import com.innovation313.roshankhata.data.dayAfter
import com.innovation313.roshankhata.data.dayBefore
import com.innovation313.roshankhata.screens.LocalRoshanColors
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The owner's own days, asked as the phone asks them: the first day, then the last (its whole day). Leaving the
 * second keeps "from that day on" ([onWindow] with no end); a last day before the first is refused
 * ([onRefused]) and the window stays as it was. Leaving the first changes nothing.
 */
@Composable
internal fun TwoDayPicker(from: Long?, till: Long?, onWindow: (first: Long, last: Long?) -> Unit, onRefused: () -> Unit, onClose: () -> Unit) {
    var first by remember { mutableStateOf<Long?>(null) }
    val start = first
    if (start == null) {
        DayPicker(initial = from, title = word(W.pick_start_date), onPick = { first = it }, onDismiss = onClose)
    } else {
        DayPicker(
            initial = till ?: start, title = word(W.pick_end_date),
            onPick = { day ->
                val end = dayAfter(day) - 1
                if (end < start) onRefused() else onWindow(start, end)
                onClose()
            },
            onDismiss = { onWindow(start, null); onClose() }
        )
    }
}

/**
 * What was read, with the window it was read for (22 Dec 2026, the audit): the chips change at once and the rows only when
 * the read ends, so a sheet made in between said "Today" over the whole month's entries. Paper and Excel take their
 * heading from [window], never from the chips, and wait while it is not the one asked for ([answers]).
 */
internal data class Windowed<out W, out T>(val window: W, val rows: T)

/** What may be printed or exported now: the rows read for [asked], or null while another window's stand on the page. */
internal fun <W, T> LoadState<Windowed<W, T>>.answers(asked: W): Windowed<W, T>? =
    (this as? LoadState.Ready)?.value?.takeIf { it.window == asked }

/** The Khata Report's window: its first moment, its last (inclusive), each null when open, and the chip it came from. */
internal data class ReportAsk(val from: Long?, val till: Long?, val period: ReportWindow)

/** The report's entries with every sum the page shows, worked out once with the read, off the window's thread. */
internal class ReportRead(val entries: List<EntryWithParty>) {
    val gave = entries.filter { it.isGiven }.sumOf { it.amount }
    val got = entries.filter { !it.isGiven }.sumOf { it.amount }
    val partyIds: Set<Long> = entries.mapTo(HashSet()) { it.partyId }
    /** Newest first on screen, for glancing, by day; the files go oldest first, for working. */
    val byDay: List<Pair<Long, List<EntryWithParty>>> =
        entries.sortedByDescending { it.timestamp }.groupBy { com.innovation313.roshankhata.data.DayMath.startOfDay(it.timestamp) }.toList()
}

/** The Khata Report's chips, the phone's: no "yesterday". */
private val KHATA_PERIODS = listOf(ReportWindow.TODAY, ReportWindow.WEEK, ReportWindow.MONTH, ReportWindow.ALL, ReportWindow.CUSTOM)

/**
 * The Khata Report on the computer (KMP Phase 7e; Marhala 4, part 7 — the phone's 24 Oct redesign, the owner:
 * "local si, generic si"): every entry across every party in a window chosen by one-tap chips (Today, This
 * week, This month, All, Custom — the first day, then the last; one bound alone is a window), opening on this
 * month; a summary card (the window, how many entries and parties, gave against got as a share bar, the two
 * totals); the entries grouped by day under a heading with that day's count. Deliberately no all-parties net,
 * for the window or a day: one man's sale and another man's payment belong to nobody's account. Then the PDF
 * (the preview, to save or print) or Excel (CSV, the accountant's copy, the phone's text).
 */
@Composable
fun ReportPane(
    dao: KhataDao, words: Words, rtl: Boolean, shopName: String?, reload: Int,
    parties: List<com.innovation313.roshankhata.data.PartyWithBalance> = emptyList(),
    /** A window to open on (the monthly automation's click: last month), its first and last millisecond. */
    startWindow: Pair<Long, Long>? = null, onStartedWindow: () -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    var period by remember { mutableStateOf(ReportWindow.MONTH) }
    // The window: [from] its first moment, [till] its last (inclusive); null is open on that side.
    var from by remember { mutableStateOf(ReportWindow.MONTH.window()?.first) }
    var till by remember { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf(false) }
    var load by remember { mutableStateOf<LoadState<Windowed<ReportAsk, ReportRead>>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    var refused by remember { mutableStateOf(false) }

    LaunchedEffect(startWindow) {
        startWindow?.let { (s, e) -> period = ReportWindow.CUSTOM; from = s; till = e; onStartedWindow() }
    }
    val asked = ReportAsk(from, till, period)
    LaunchedEffect(asked, reload, again) {
        // The rows on the page stay, dimmed, until the new window's are read; a first or a failed read shows the ring.
        if (load !is LoadState.Ready) load = LoadState.Reading
        // A running window (today, this week, this month, all) reads up to the moment it is read (D15-25, BC-1410): an entry dated
        // later is on the page once its time comes; the owner's own days are whole.
        val readTo = if (period == ReportWindow.CUSTOM || period == ReportWindow.YESTERDAY) till ?: Long.MAX_VALUE
            else com.innovation313.roshankhata.data.MonthWindow.doneUpTo(till, System.currentTimeMillis())
        load = loadOrFail("Khata report") {
            val rows = withContext(Dispatchers.IO) { dao.entriesInRange(asked.from ?: 0L, readTo) }
            Windowed(asked, withContext(Dispatchers.Default) { ReportRead(rows) })
        }
    }
    fun choose(p: ReportWindow) {
        when (p) {
            ReportWindow.CUSTOM -> { picking = true; return }
            ReportWindow.ALL -> { from = null; till = null }
            else -> p.window()?.let { (s, e) -> from = s; till = e }
        }
        period = p
    }
    OnNewDay { if (period != ReportWindow.CUSTOM) choose(period) }
    // Asked each time (DateWords keeps one per thread): the language and calendar in use now are the ones printed.
    val dayFmt = DateWords.formatter("d MMM yyyy")
    // The pill's words: the window's two days, an open end read as today (the phone's windowLabel).
    val windowLabel = run {
        val s = from
        val e = till
        when {
            s == null && e == null -> word(W.range_label_all)
            s == null -> word(W.ledger_report_till, dayFmt.format(Date(e!!)))
            else -> {
                val first = dayFmt.format(Date(s))
                val last = dayFmt.format(Date(e ?: System.currentTimeMillis()))
                if (first == last) first else "$first – $last"
            }
        }
    }
    // What the PDF calls the window its rows were read for (the phone's rangeLabel).
    fun rangeLabel(w: ReportAsk): String {
        val s = w.from
        val e = w.till
        return when {
            s == null && e == null -> words.text(W.range_all)
            s != null && e != null -> dayFmt.format(Date(s)) + " – " + dayFmt.format(Date(e))
            s != null -> words.text(W.ledger_report_from, dayFmt.format(Date(s)))
            else -> words.text(W.ledger_report_till, dayFmt.format(Date(e!!)))
        }
    }

    // Every party's entries leave the book: EXPORT asked and the audit log told, as the Khata page's
    // own export does (25 Oct 2026, the audit: the page needed only REPORTS, so a cashier let in by a
    // manager's PIN could carry the whole book's entries off).
    fun exportCsv(rows: List<EntryWithParty>) = Gates.need(com.innovation313.roshankhata.data.Access.Permission.EXPORT) export@{
        val file = saveAs(words.text(W.export_excel), "RoshanKhata_Report_" + SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ENGLISH).format(Date()), "csv") ?: return@export
        scope.launch {
            notice = runCatching {
                withContext(Dispatchers.IO) {
                    writeWhole(file) { it.writeText(LedgerCsv.text(rows, words), Charsets.UTF_8) }
                    runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, detail = file.name) }
                }
                words.text(W.report_saved_to, file.absolutePath)
            }.getOrElse { words.text(W.ledger_report_failed) }
        }
    }
    val shown = (load as? LoadState.Ready)?.value
    // Only the asked window's own rows leave the page.
    val current = load.answers(asked)?.takeIf { it.rows.entries.isNotEmpty() }
    FluentPage(word(W.ledger_report_title), windowLabel, scroll = false, actions = {
        FluentButton(word(W.export_excel), { current?.let { exportCsv(it.rows.entries) } }, icon = "ic_download", enabled = current != null)
        FluentButton(word(W.pdf_preview), {
            // L82 (8 Nov 2026 review): the PDF carries the same entries as the CSV, so it asks EXPORT too, and is written in
            // Who did what as the phone's is.
            current?.let { l ->
                val range = rangeLabel(l.window)
                scope.launch {
                    exportSheet(dao, words.text(W.ledger_report_title) + " · " + range) {
                        StatementPrint.show(ReportPrint(words, rtl, shopName ?: words.text(W.app_name), range, l.rows.entries), words.text(W.ledger_report_title))
                    }
                }
            }
        }, kind = ButtonKind.ACCENT, icon = "ic_pdf_doc", enabled = current != null)
    }) {
        PillRow {
            KHATA_PERIODS.forEach { p -> FluentPill(word(p.word), p == period) { choose(p) } }
        }
        if (shown == null) {
            LoadBox(load, { again++ }) { }
            return@FluentPage
        }
        val r = shown.rows
        val entries = r.entries
        val gave = r.gave
        val got = r.got
        // Another window's rows, still here while the new one is read, are seen to be old.
        val fade = Modifier.alpha(if (shown.window == asked) 1f else 0.45f)
        // The summary: the window (a click picks days), how many entries and parties, gave against got, the totals.
        Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(Look.accentTint).press(RoundedCornerShape(16.dp)) { picking = true }.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Glyph("ic_calendar", Look.accent, 14)
                    Text(windowLabel, color = Look.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.weight(1f))
                val suppliers = remember(r, parties) { parties.count { !it.isCustomer && it.id in r.partyIds } }
                val customers = r.partyIds.size - suppliers
                Text(
                    plural(WP.pdf_stmt_entries, entries.size, entries.size) dot plural(WP.customer_count, customers, customers) dot
                        (if (suppliers > 0) plural(WP.supplier_count, suppliers, suppliers) else null),
                    color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = fade
                )
            }
            // Each side's share of the window's money; with no money there is nothing to share out.
            val total = gave + got
            if (total > 0.0) {
                Row(fade.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Look.subtle)) {
                    if (gave > 0.0) Box(Modifier.weight((gave / total).toFloat()).fillMaxHeight().background(c.owedToMe))
                    if (got > 0.0) Box(Modifier.weight((got / total).toFloat()).fillMaxHeight().background(Look.accent))
                }
            }
            Row(fade.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(word(W.i_gave), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    MoneyText(Format.money(gave), c.owedToMe)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(word(W.i_got), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    MoneyText(Format.money(got), Look.accent)
                }
            }
        }
        if (entries.isEmpty()) {
            EmptyState("ic_list_all", word(W.ledger_report_empty), null, Modifier.weight(1f))
        } else ListCard(fade.weight(1f)) {
            val today = remember(entries) { PartyWhen.TODAY.window()?.first ?: 0L }
            val yesterday = dayBefore(today)
            val timeFmt = DateWords.formatter("h:mm a")
            ListBox(modifier = Modifier.fillMaxSize()) {
                r.byDay.forEach { (day, rows) ->
                    item(key = "d$day") {
                        Row(
                            Modifier.fillMaxWidth().background(Look.layerAlt).padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val name = when (day) {
                                today -> word(W.range_today)
                                yesterday -> word(W.range_yesterday)
                                else -> null
                            }
                            Text(listOfNotNull(name, dayFmt.format(Date(day))).dotted(), Modifier.weight(1f), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(plural(WP.pdf_stmt_entries, rows.size, rows.size), color = c.textMuted, fontSize = 12.sp, maxLines = 1)
                        }
                        Rule()
                    }
                    items(rows, key = { it.id }) { e ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Avatar(e.partyName, 34, id = e.partyId)
                            Column(Modifier.weight(1f)) {
                                Text(Format.name(e.partyName), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = listOfNotNull(timeFmt.format(Date(e.timestamp)), e.entryNumber.takeIf { it.isNotBlank() }?.let { Format.ltr(it) }, e.note?.takeIf { it.isNotBlank() })
                                Text(sub.dotted(), color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Format.money(e.amount), color = if (e.isGiven) c.owedToMe else Look.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                if (e.isGiven) Tag(word(W.i_gave), c.owedToMe, Look.getTint) else Tag(word(W.i_got), Look.accent, Look.accentTint)
                            }
                        }
                        Rule()
                    }
                }
            }
        }
    }

    if (picking) TwoDayPicker(from, till, onWindow = { s, e -> from = s; till = e; period = ReportWindow.CUSTOM }, onRefused = { refused = true }, onClose = { picking = false })
    if (refused) TellDialog(word(W.ledger_report_title), word(W.invalid_range), { refused = false })
    notice?.let { text -> TellDialog(word(W.export_excel), text, { notice = null }) }
}
