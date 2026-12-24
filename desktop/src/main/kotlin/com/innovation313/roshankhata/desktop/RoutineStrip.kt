package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Automations
import com.innovation313.roshankhata.data.Routine
import com.innovation313.roshankhata.data.RoutineWords
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/** The page a step's tile and click belong to. */
internal fun routineSection(kind: Automations.Kind): Section = when (kind) {
    Automations.Kind.COLLECT -> Section.FOLLOWUP
    Automations.Kind.CHEQUES -> Section.CHEQUES
    Automations.Kind.REORDER -> Section.ORDERS
    Automations.Kind.EXPIRY -> Section.EXPIRY
    Automations.Kind.DAY_END -> Section.CASHBOOK
    Automations.Kind.MONTH -> Section.REPORT
}

/**
 * "Aaj ka kaam" on the computer (24 Dec 2026, [Routine]): the phone's list as one card, the steps beside each other where the
 * window has the room and one under the other where it has not (or the text is large), each with the button of its prepared
 * place. Home shows it over its cards, the bell's window on top of its rows. Nothing at all when the day has no step.
 */
@Composable
internal fun RoutineCard(day: Routine.Day, hidden: Boolean, onStep: (Routine.Step) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val rows = RoutineWords.rows(day, words) { if (hidden) TOTALS_MASK else Format.moneyLtr(it) }
    if (rows.isEmpty()) return
    Column(modifier.fillMaxWidth().clip(Look.card).background(Look.layer).border(1.dp, Look.strokeCard, Look.card)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(word(W.routine_title), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (day.total > 0) {
                Text(RoutineWords.progress(day, words), color = Look.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(day.total) { i ->
                        Box(Modifier.width(18.dp).height(4.dp).background(if (i < day.done) Look.accent else Look.strokeCard, RoundedCornerShape(2.dp)))
                    }
                }
            }
            Text(word(if (RoutineWords.allDone(day)) W.routine_all_done else W.routine_promise), Modifier.weight(1f), color = c.textMuted, fontSize = 12.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Rule()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            if (maxWidth / rows.size >= 175.dp * scale) Row(Modifier.fillMaxWidth().padding(6.dp)) {
                rows.forEach { r -> StepCell(r, r.step === day.next, onStep, Modifier.weight(1f)) }
            } else Column(Modifier.fillMaxWidth().padding(6.dp)) {
                rows.forEach { r -> StepCell(r, r.step === day.next, onStep, Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
private fun StepCell(r: RoutineWords.Row, now: Boolean, onStep: (Routine.Step) -> Unit, modifier: Modifier) {
    val c = LocalRoshanColors.current
    val done = r.step.state == Routine.State.DONE
    Row(
        modifier.clip(Look.ctl).press(Look.ctl) { onStep(r.step) }.padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (done) Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { Glyph("ic_check_circle", Look.accent, 24) }
        else TileBadge(routineSection(r.step.kind), 32, 18)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(r.title, color = if (done) c.textMuted else c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            r.tag?.let { Text(it, color = c.owedToMe, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            r.lines.forEach { Text(it, color = c.inkSoft, fontSize = 12.sp, maxLines = 4, overflow = TextOverflow.Ellipsis) }
            r.action?.let { FluentButton(it, { onStep(r.step) }, Modifier.padding(top = 4.dp), kind = if (now) ButtonKind.ACCENT else ButtonKind.STANDARD) }
        }
    }
}
