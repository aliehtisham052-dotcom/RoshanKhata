package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.CashFlow
import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Payroll
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cash flow on the computer (KMP Phase 7r; Marhala 4, part 7 — the page frame), the phone's CashFlowActivity on
 * the same shared CashFlow: what is due in (plan instalments, cheques, harvest promises) and out (supplier bills,
 * cheques issued) over the next 30, 60 or 90 days, week by week, and the first week the shop runs short — said
 * on a red card, or a green one when no week does.
 */
@Composable
fun CashFlowPane(dao: KhataDao, reload: Int) {
    val c = LocalRoshanColors.current
    var days by remember { mutableStateOf(30) }
    var state by remember { mutableStateOf<LoadState<Pair<List<CashFlow.Item>, Int>>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(reload, again) {
        val read = loadOrFail("Cash flow") {
            // One loader with the bell and the assistant (CashFlow.load, BC-285).
            withContext(Dispatchers.IO) { CashFlow.load(dao, dao.partiesWithBalanceOnce()) }
        }
        if (read is LoadState.Ready || state !is LoadState.Ready) state = read
    }
    FluentPage(word(W.cf_title), word(W.cf_subtitle)) {
        val read = state
        if (read !is LoadState.Ready) { LoadBox(read, onRetry = { state = LoadState.Reading; again++ }) { }; return@FluentPage }
        val (all, undated) = read.value
        val o = CashFlow.outlook(all, undated, Payroll.dayOf(System.currentTimeMillis()), days)
        PillRow {
            listOf(30, 60, 90).forEach { d -> FluentPill(word(W.cf_days, d.toString()), d == days) { days = d } }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            FigureCard(word(W.cf_in), Format.money(o.coming), Look.accent, Modifier.weight(1f), icon = "ic_arrow_got", tint = Look.accentTint)
            FigureCard(word(W.cf_out), Format.money(o.going), c.owedToMe, Modifier.weight(1f), icon = "ic_arrow_gave", tint = Look.getTint)
        }
        // The first week that runs short, on red; none, on green.
        val short = o.gapWeek != null
        Text(
            o.gapWeek?.let { word(W.cf_gap, DateWords.format("d MMM", it.from), Format.moneyLtr(o.gap)) } ?: word(W.cf_no_gap),
            Modifier.fillMaxWidth().background(if (short) Look.getTint else Look.accentTint, Look.card).padding(horizontal = 16.dp, vertical = 12.dp),
            color = if (short) c.owedToMe else Look.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
        ListCard(Modifier.fillMaxWidth()) {
            o.weeks.forEach { w ->
                val spanDays = (com.innovation313.roshankhata.data.DayMath.dayNumber(w.to) - com.innovation313.roshankhata.data.DayMath.dayNumber(w.from)).toInt() // by the calendar: a week the clocks change in is 7 days (R6b-49)
                WeekRow(
                    word(W.cf_week, DateWords.format("d MMM", w.from), DateWords.format("d MMM", w.to - 1)),
                    // The last week is short when the period is not a whole number of weeks (30 days: 2 days left over).
                    if (spanDays in 1..6) word(W.cf_partial, plural(WP.radar_days, spanDays, spanDays)) else null,
                    w.coming, w.going, short = w == o.gapWeek
                )
            }
        }
        val seasons = LocalTrade.current.seasons
        ListCard(Modifier.fillMaxWidth()) {
            fun kind(k: CashFlow.Kind) = when (k) {
                CashFlow.Kind.PLAN -> W.cf_kind_plan
                CashFlow.Kind.CHEQUE_IN -> W.cf_kind_cheque_in
                // "After harvest" only where the shop has crop seasons (31 Oct 2026): any shop can promise a day.
                CashFlow.Kind.HARVEST -> if (seasons) W.cf_kind_harvest else W.cf_kind_promised
                CashFlow.Kind.BILL -> W.cf_kind_bill
                CashFlow.Kind.CHEQUE_OUT -> W.cf_kind_cheque_out
            }
            listOf(W.cf_overdue to o.overdue, W.cf_ahead to o.items).forEach { (head, list) ->
                if (list.isNotEmpty()) Heading(word(head))
                list.forEach { i ->
                    Line(
                        Format.name(i.name), word(kind(i.kind)) dot DateWords.format("d MMM yyyy", i.date),
                        (if (i.kind.isIn) "+" else "\u2212") + Format.money(i.amount), if (i.kind.isIn) Look.accent else c.owedToMe
                    )
                }
            }
            if (all.isEmpty()) Text(word(W.cf_empty), Modifier.padding(16.dp), color = c.textMuted)
        }
        Text(
            word(W.cf_note) + if (o.undatedBills > 0) "\n" + word(W.cf_undated, o.undatedBills.toString()) else "",
            color = c.textMuted, fontSize = 12.sp
        )
    }
}

/**
 * One week as the phone draws it (8 Nov 2026, the owner's test: "Coming in" small grey beside a bold black "Going
 * out"): coming in green and going out red at the same weight, then the week's net; a week with nothing in it
 * is in soft ink, never faded under what can be read (RK-136), and the week the shop runs short is red.
 */
@Composable
private fun WeekRow(title: String, partial: String?, coming: Double, going: Double, short: Boolean) {
    val c = LocalRoshanColors.current
    val net = coming - going
    val empty = coming <= com.innovation313.roshankhata.data.Money.halfCoin && going <= com.innovation313.roshankhata.data.Money.halfCoin
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (short) c.owedToMe else if (empty) c.inkSoft else c.ink, fontSize = 14.sp, fontWeight = if (empty) FontWeight.Normal else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            partial?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        WeekFigure(word(W.cf_in), (if (coming > com.innovation313.roshankhata.data.Money.halfCoin) "+" else "") + Format.money(coming), if (empty) c.inkSoft else Look.accent)
        WeekFigure(word(W.cf_out), (if (going > com.innovation313.roshankhata.data.Money.halfCoin) "\u2212" else "") + Format.money(going), if (empty) c.inkSoft else c.owedToMe)
        WeekFigure(
            word(W.cf_net), (if (net > com.innovation313.roshankhata.data.Money.halfCoin) "+" else if (net < -com.innovation313.roshankhata.data.Money.halfCoin) "\u2212" else "") + Format.money(kotlin.math.abs(net)),
            if (net > com.innovation313.roshankhata.data.Money.halfCoin) Look.accent else if (net < -com.innovation313.roshankhata.data.Money.halfCoin) c.owedToMe else c.inkSoft
        )
    }
    Rule()
}

@Composable
private fun WeekFigure(label: String, value: String, colour: Color) {
    Column(Modifier.width(textWide(120).dp), horizontalAlignment = Alignment.End) {
        Text(label, color = LocalRoshanColors.current.textMuted, fontSize = 11.sp, maxLines = 1)
        MoneyText(value, colour, sizes = listOf(14, 12, 11, 10), weight = FontWeight.Bold)
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, Modifier.fillMaxWidth().background(Look.layerAlt).padding(horizontal = 16.dp, vertical = 8.dp), color = LocalRoshanColors.current.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Rule()
}

@Composable
private fun Line(title: String, sub: String?, amount: String, colour: Color) {
    val c = LocalRoshanColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            sub?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Text(figureLtr(amount), color = colour, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
    Rule()
}
