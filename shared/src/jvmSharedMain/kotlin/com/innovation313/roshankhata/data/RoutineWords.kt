package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import java.util.Calendar

/**
 * [Routine]'s steps in the owner's words, once for the phone's page, Home's strip and the computer (24 Dec 2026). A sum that is
 * not this person's to see is null in the step itself and leaves only the count; [money] writes the rest, as dots while the eye
 * is shut.
 */
object RoutineWords {

    /** One step as it is shown: [action] is its button's words, null for a step that only opens its page. */
    data class Row(val step: Routine.Step, val title: String, val lines: List<String>, val action: String? = null, val tag: String? = null)

    /** The day's work, without the notes: a batch that expires in the coming weeks is no work (the bell's own row says it). */
    fun rows(day: Routine.Day, words: Words, money: (Double) -> String): List<Row> =
        day.steps.filter { it.state != Routine.State.NOTE }.map { row(it, words, money) }

    /** Whether the bell's [kind] still stands under "Also worth a look": the list does not say it, or has it only as a note. */
    fun also(day: Routine.Day, kind: LedgerAlerts.Kind): Boolean =
        !Routine.says(day, kind) || (kind == LedgerAlerts.Kind.EXPIRING &&
            day.steps.any { it.kind == Automations.Kind.EXPIRY && it.state == Routine.State.NOTE })

    /** What the bell counts of the list: the steps that wait and those that could not be read. */
    fun attention(day: Routine.Day): Int = day.steps.count { it.state == Routine.State.WAITING || it.state == Routine.State.FAILED }

    /** Every step done and none still to come this evening. */
    fun allDone(day: Routine.Day): Boolean = day.finished && day.steps.none { it.state == Routine.State.LATER }

    fun progress(day: Routine.Day, words: Words): String = words.text(W.routine_progress, day.done.toString(), day.total.toString())

    fun title(kind: Automations.Kind, words: Words): String = words.text(when (kind) {
        Automations.Kind.COLLECT -> W.auto_collect_title
        Automations.Kind.CHEQUES -> W.auto_cheques_title
        Automations.Kind.REORDER -> W.auto_reorder_title
        Automations.Kind.EXPIRY -> W.auto_expiry_expired_title
        Automations.Kind.DAY_END -> W.dayclose_button
        Automations.Kind.MONTH -> kind.word
    })

    private fun row(step: Routine.Step, words: Words, money: (Double) -> String): Row {
        val title = title(step.kind, words)
        return when (step.state) {
            Routine.State.FAILED -> Row(step, title, listOf(words.text(W.read_failed)), words.text(W.try_again), words.text(W.na_tag_failed))
            Routine.State.DONE -> Row(step, title, listOf(doneLine(step, words)))
            else -> waiting(step, title, words, money)
        }
    }

    private fun doneLine(step: Routine.Step, words: Words): String = when (step.kind) {
        Automations.Kind.COLLECT -> words.text(W.routine_reminded, step.done.toString())
        Automations.Kind.CHEQUES -> words.text(W.routine_settled, step.done.toString())
        Automations.Kind.REORDER -> words.text(W.routine_on_order, step.done.toString())
        Automations.Kind.EXPIRY -> words.text(W.routine_written_off, step.done.toString())
        Automations.Kind.DAY_END, Automations.Kind.MONTH -> words.text(W.routine_counted)
    }

    private fun waiting(step: Routine.Step, title: String, words: Words, money: (Double) -> String): Row = when (val d = step.detail) {
        is Routine.Detail.Collect -> Row(step, title, listOf(
            d.total?.let { words.plural(WP.auto_collect_body, step.waiting, step.waiting, money(it)) }
                ?: words.plural(WP.auto_collect_count, step.waiting, step.waiting),
            names(d.names), words.text(W.routine_messages_ready)
        ).filter { it.isNotEmpty() }, words.text(W.routine_start))
        is Routine.Detail.Cheques -> {
            val into = d.receivedTotal
            val out = d.issuedTotal
            val lines = if (into == null || out == null) listOf(words.plural(WP.notif_cheques_body, step.waiting, step.waiting))
            else listOfNotNull(
                if (d.received > 0) words.plural(WP.auto_cheques_in_body, d.received, d.received, money(into)) else null,
                if (d.issued > 0) words.plural(WP.auto_cheques_out_body, d.issued, d.issued, money(out)) else null
            )
            Row(step, title, (lines + names(d.names)).filter { it.isNotEmpty() }, words.text(W.routine_see_cheques),
                words.text(if (d.late > 0) W.na_tag_late else W.na_tag_today))
        }
        is Routine.Detail.Reorder -> Row(step, title,
            listOf(words.text(W.routine_low, step.waiting.toString()), names(d.names), words.text(W.routine_order_ready)).filter { it.isNotEmpty() },
            words.text(W.routine_see_order))
        is Routine.Detail.Expiry -> Row(step, title, listOfNotNull(
            d.first?.let { b ->
                words.text(W.routine_batch, Format.isolate(b.productName), b.batchNumber?.takeIf { it.isNotBlank() }?.let { Format.isolate(it) } ?: "-",
                    Format.isolate(Format.qty(b.quantity, b.unit)))
            },
            if (d.expired > 1) words.plural(WP.auto_expiry_more, d.expired - 1, d.expired - 1) else null
        ), words.text(W.routine_see_batch))
        is Routine.Detail.DayEnd -> {
            val sales = d.sales
            val received = d.received
            val drawer = d.drawer
            if (step.state == Routine.State.LATER) Row(step, title, listOf(words.text(W.routine_from, hourWord(d.hour))))
            else Row(step, title, listOfNotNull(
                when {
                    d.yesterdayOpen -> words.text(W.z_yesterday_open)
                    sales != null && received != null && drawer != null -> words.text(W.auto_dayend_body, money(sales), money(received), signed(drawer, money))
                    else -> null
                },
                if (d.yesterdayOpen) null else words.text(W.auto_dayend_uncounted)
            ), title)
        }
        null -> Row(step, title, emptyList())
    }

    private fun signed(v: Double, money: (Double) -> String): String =
        if (Money.isNegative(v)) Format.ltr("\u2212\u00A0" + money(v)) else money(v)

    private fun names(all: List<String>): String = all.joinToString(", ") { Format.isolate(it) }

    /** An hour in the shop's clock ("9:00 PM", or "21:00" where the country writes 24 hours). */
    private fun hourWord(hour: Int): String =
        DateWords.format("h:mm a", Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0) }.timeInMillis)
}
