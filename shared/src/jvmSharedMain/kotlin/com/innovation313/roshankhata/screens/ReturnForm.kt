package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.ReturnMath
import com.innovation313.roshankhata.data.SaleReturn
import com.innovation313.roshankhata.data.SaleReturnItem
import com.innovation313.roshankhata.data.SaleWithLines
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/**
 * Goods back against a sale (POS Phase 3): each sold line with how many
 * are coming back (what was sold and what already came back under it), the
 * reason, and how the value goes back — money in a method, or credit left
 * on the account. The same form on the phone and inside the computer's
 * dialog frame; the host posts it ([ReturnDraft.toReturn]).
 */
class ReturnDraft(val sale: SaleWithLines, returnedSoFar: Map<Long, Double>, private val returnedMoney: Double = 0.0,
    /** Per sold line, the numbers already back ([com.innovation313.roshankhata.data.Serials.backOf]). */
    serialsBack: Map<Long, List<String>> = emptyMap(),
    /** Per sold line with numbers, the pieces in one of its unit ([com.innovation313.roshankhata.data.Serials.piecesOf]); 1 where none is given. */
    pieces: Map<Long, Double> = emptyMap()) {
    class Line(val item: com.innovation313.roshankhata.data.SaleItem, val left: Double, private val sale: com.innovation313.roshankhata.data.Sale, private val inOne: Double = 1.0) {
        var qty by mutableStateOf("")
        val qtyValue: Double get() = Calc.evalAmount(qty) ?: 0.0
        /** Typed, and not a quantity: the line was left out of the return without a word (RK-209). */
        val unread: Boolean get() = com.innovation313.roshankhata.data.ReceiveMath.unreadable(qty)
        /** Per unit as paid for: the line's own discount and its share of the ticket's spread over it (the DAO's own rule). */
        val rate: Double get() = ReturnMath.paidRate(sale, item)
        val total: Double get() = com.innovation313.roshankhata.data.SaleMath.lineTotal(qtyValue, rate)

        /** The numbers of the pieces still with the customer (schema 47), and the ones he brought. */
        var serialsLeft by mutableStateOf<List<String>>(emptyList())
        var serialsBack by mutableStateOf<Set<String>>(emptySet())
        fun flip(n: String) {
            serialsBack = if (n in serialsBack) serialsBack - n else serialsBack + n
            // A piece ticked is a piece coming back: the quantity follows while it says less. Not on a line sold by the box, where one
            // piece ticked would bring back twelve (BC-3844): there the quantity is typed.
            if (inOne == 1.0 && qtyValue < serialsBack.size) qty = Calc.trim(serialsBack.size.toDouble())
        }
        /**
         * The whole of what is left is back, or every piece that came is ticked or may be one sold with no number: nobody is left to say
         * which. Never more ticks than pieces (BC-3844).
         */
        val serialsSaid: Boolean get() {
            val back = qtyValue * inOne
            if (serialsBack.size > back + 1e-9) return false
            return qtyValue <= 0.0 || serialsLeft.isEmpty() || qtyValue + 1e-9 >= left || serialsBack.size + (left * inOne - serialsLeft.size).coerceAtLeast(0.0) + 1e-9 >= back
        }
    }

    val lines: SnapshotStateList<Line> = mutableStateListOf<Line>().apply {
        sale.items.forEach { i ->
            add(Line(i, com.innovation313.roshankhata.data.ReturnedLines.soldLeft(i.quantity, returnedSoFar[i.id] ?: 0.0), sale.sale, pieces[i.id] ?: 1.0).also { l ->
                l.serialsLeft = com.innovation313.roshankhata.data.Serials.less(i.serials, serialsBack[i.id].orEmpty())
            })
        }
    }
    var reason by mutableStateOf("")
    /** Being posted: the button waits, so a double tap never writes the return twice (21 Oct 2026). */
    var posting by mutableStateOf(false)
    var refundMethod by mutableStateOf(if (sale.sale.partyId != null) SaleReturn.ACCOUNT else PaymentMethod.CASH)
    var refundText by mutableStateOf("")
    /**
     * This return's own identity from the moment its form opens (RK-046): it goes with the kept form and onto the row, so
     * the same return posted again after a rebuilt screen is the one already written, not a second refund.
     */
    var uid: String = com.innovation313.roshankhata.data.Uid.next()
        private set

    /** The items whose quantity cannot be read; the return waits while there is one. */
    fun unread(): List<String> = lines.filter { it.unread }.map { it.item.itemName }

    /**
     * What is typed, flat: the reason, the refund box, how the refund is paid and the return's identity as tagged fields
     * (RK-046: a cash refund came back "on the account" after a rotation), then "saleItemId=qty" per line with a quantity
     * (M88). A form kept before the tags still reads.
     */
    fun snapshot(): List<String> = listOf(reason, refundText, "$KEPT_METHOD=$refundMethod", "$KEPT_UID=$uid") + lines.filter { it.qty.isNotBlank() }.map { it.item.id.toString() + "=" + it.qty } +
        lines.flatMap { l -> l.serialsBack.map { KEPT_SERIAL + l.item.id + "=" + it } }

    fun restore(saved: List<String>) {
        reason = saved.getOrNull(0).orEmpty()
        refundText = saved.getOrNull(1).orEmpty()
        saved.drop(2).forEach { e ->
            val i = e.indexOf('=')
            val value = e.substring(i + 1)
            when (if (i > 0) e.substring(0, i) else "") {
                // Only a way this ticket may be refunded: a walk-in has no account to keep it on.
                KEPT_METHOD -> { if (value in PaymentMethod.ALL || (value == SaleReturn.ACCOUNT && hasParty)) refundMethod = value; return@forEach }
                KEPT_UID -> { if (value.isNotBlank()) uid = value; return@forEach }
            }
            if (e.startsWith(KEPT_SERIAL) && i > 0) {
                lines.firstOrNull { KEPT_SERIAL + it.item.id == e.substring(0, i) }?.let { if (value in it.serialsLeft) it.serialsBack = it.serialsBack + value }
                return@forEach
            }
            if (i > 0) lines.firstOrNull { it.item.id.toString() == e.substring(0, i) }?.let { it.qty = e.substring(i + 1) }
        }
    }

    val hasParty: Boolean get() = sale.sale.partyId != null
    /** The DAO's own figure: the last of the ticket back credits exactly what is left of it (3 Nov 2026 audit, M07). */
    val total: Double get() = ReturnMath.totalFor(toItems(), sale.sale, lines.associate { it.item.id to it.left }, returnedMoney)
    /**
     * The money handed back: what is typed, or the whole return when the box is
     * empty. Something typed that is not a figure is refused below, not taken
     * as the whole (21 Oct 2026: "1,2o0" refunded the full total unseen).
     */
    val refund: Double get() = if (refundMethod == SaleReturn.ACCOUNT) 0.0 else if (refundText.isBlank()) total else (Calc.evalAmount(refundText) ?: -1.0)

    fun toItems(): List<SaleReturnItem> = lines.filter { it.qtyValue > 0.0 }.map { l ->
        SaleReturnItem(
            returnId = 0, saleItemId = l.item.id, productId = l.item.productId, itemName = l.item.itemName,
            quantity = l.qtyValue, unit = l.item.unit, rate = l.rate, billItemId = l.item.billItemId,
            serials = l.serialsBack.takeIf { it.isNotEmpty() }?.joinToString("\n")
        )
    }

    val problem: ReturnMath.Problem?
        get() = ReturnMath.check(toItems(), refundMethod, refund, total, hasParty, reason, lines.associate { it.item.id to it.left })
            ?: ReturnMath.Problem.BAD_SERIAL.takeIf { lines.any { !it.serialsSaid } }

    fun toReturn(createdBy: String? = com.innovation313.roshankhata.data.Access.userName) = SaleReturn(
        saleId = sale.sale.id, partyId = sale.sale.partyId, customerName = sale.sale.customerName,
        total = total, refundMethod = refundMethod, refundAmount = refund, reason = reason.trim(), createdBy = createdBy, uid = uid
    )

    private companion object {
        const val KEPT_METHOD = "method"
        const val KEPT_UID = "uid"
        const val KEPT_SERIAL = "serial#"
    }
}

fun returnProblemWord(p: ReturnMath.Problem): String = when (p) {
    ReturnMath.Problem.NO_LINES -> W.pos_err_no_lines
    ReturnMath.Problem.BAD_QUANTITY -> W.pos_err_quantity
    ReturnMath.Problem.OVER_SOLD -> W.pos_err_over_sold
    ReturnMath.Problem.BAD_REFUND -> W.pos_err_refund
    ReturnMath.Problem.WALK_IN_NEEDS_CASH -> W.pos_err_walk_in_cash
    ReturnMath.Problem.NO_REASON -> W.pos_err_reason
    ReturnMath.Problem.BAD_METHOD -> W.pos_err_payment
    ReturnMath.Problem.BAD_SERIAL -> W.pos_err_serial_back
}

/**
 * A failed counter write (a sale, a hold, a void, a return) in words, as a W
 * name (23 Oct 2026, the review): the reason where it is one the counter
 * knows, else [fallback] — never the exception's English message or another
 * screen's sentence. Both counters use it.
 */
fun counterFailWord(e: Throwable, fallback: String): String = when (e) {
    is com.innovation313.roshankhata.data.SaleMath.Refused -> problemWord(e.problem)
    is ReturnMath.Refused -> returnProblemWord(e.problem)
    is com.innovation313.roshankhata.data.CounterRefused -> when (e.why) {
        com.innovation313.roshankhata.data.CounterRefused.Why.CUSTOMER_BINNED -> W.pos_customer_binned
        com.innovation313.roshankhata.data.CounterRefused.Why.HELD_GONE -> W.pos_held_gone
        com.innovation313.roshankhata.data.CounterRefused.Why.NOT_POSTED -> W.pos_ticket_not_posted
        com.innovation313.roshankhata.data.CounterRefused.Why.NOT_THIS_TICKET -> fallback
        com.innovation313.roshankhata.data.CounterRefused.Why.NOT_ALLOWED -> W.access_denied
    }
    else -> fallback
}

/** A refused void in words (W names), on both counters; [VoidRefusal.NOT_DONE] and anything else is [fallback]. */
fun voidRefusalWord(r: com.innovation313.roshankhata.data.SaleMath.VoidRefusal?, fallback: String): String = when (r) {
    com.innovation313.roshankhata.data.SaleMath.VoidRefusal.HAS_RETURNS -> W.pos_void_has_returns
    com.innovation313.roshankhata.data.SaleMath.VoidRefusal.DAY_CLOSED -> W.pos_void_day_closed
    com.innovation313.roshankhata.data.SaleMath.VoidRefusal.SHIFT_CLOSED -> W.pos_void_shift_closed
    else -> fallback
}

@Composable
fun ReturnForm(draft: ReturnDraft, onPost: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, message: String? = null) {
    val c = LocalRoshanColors.current
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(word(W.pos_return_of, draft.sale.sale.saleNumber) dot (draft.sale.sale.customerName?.let { Format.name(it) } ?: word(W.pos_walk_in)), color = c.inkSoft, fontSize = 13.sp)
        draft.lines.forEach { l ->
            Row(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(0.55f)) {
                    Text(l.item.itemName, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(word(W.pos_return_qty_help, Calc.trim(l.item.quantity), Calc.trim(l.item.quantity - l.left)) dot Format.moneyLtr(l.rate), color = c.textMuted, fontSize = 12.sp)
                }
                // A share of the row, not 112 dp (30 Oct 2026, the phone audit: in the phone's dialog the fixed box kept
                // ~44 dp for the figure and "Miqdar" was clipped).
                CalcField(l.qty, { l.qty = it }, Modifier.weight(0.45f), kind = CalcKind.QUANTITY, label = word(W.pos_col_qty), enabled = l.left > 0.0,
                    error = if (l.unread) word(W.enter_valid_amount) else null)
            }
            // Sold with numbers: which piece is on the counter now.
            if (l.serialsLeft.isNotEmpty()) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(word(W.return_which), color = c.inkSoft, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    l.serialsLeft.forEach { n -> FilterChip(selected = n in l.serialsBack, onClick = { l.flip(n) }, label = { Text(Format.ltr(n), fontSize = 12.sp, maxLines = 1, softWrap = false) }) }
                }
            }
        }
        OutlinedTextField(draft.reason, { draft.reason = it }, Modifier.fillMaxWidth(), label = { Text(word(W.pos_return_reason)) }, singleLine = true)
        Text(word(W.pos_return_refund) dot Format.moneyLtr(draft.total), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        // The ways to refund scroll sideways (30 Oct 2026, the phone audit: six chips need ~576 dp; the phone's dialog has ~280).
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (draft.hasParty) FilterChip(selected = draft.refundMethod == SaleReturn.ACCOUNT, onClick = { draft.refundMethod = SaleReturn.ACCOUNT }, label = { Text(word(W.pos_refund_account), fontSize = 12.sp, maxLines = 1, softWrap = false) })
            PaymentMethod.ALL.forEach { m ->
                FilterChip(selected = draft.refundMethod == m, onClick = { draft.refundMethod = m }, label = { Text(methodWord(m), fontSize = 12.sp, maxLines = 1, softWrap = false) })
            }
        }
        if (draft.refundMethod != SaleReturn.ACCOUNT) {
            CalcField(draft.refundText, { draft.refundText = it }, Modifier.fillMaxWidth(), label = word(W.amount), placeholder = Format.money(draft.total))
        }
        message?.let { Text(it, color = c.owedToMe, fontSize = 13.sp) }
        val unread = draft.unread()
        unread.firstOrNull()?.let { Text(word(W.line_unreadable, it), color = c.owedToMe, fontSize = 13.sp) }
        val problem = draft.problem
        if (problem != null && draft.toItems().isNotEmpty()) Text(word(returnProblemWord(problem)), color = c.textMuted, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel) { Text(word(W.cancel), color = c.ink) }
            Spacer(Modifier.weight(1f))
            Button(onClick = { if (!draft.posting) onPost() }, enabled = problem == null && unread.isEmpty() && !draft.posting, colors = actionColors(), border = actionEdge(problem == null && unread.isEmpty() && !draft.posting)) {
                // The words take the button's own content colour, so a disabled button greys them too (31 Oct 2026:
                // white on the disabled grey read 1.39:1).
                Text(word(W.pos_return), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun methodWord(m: String): String = PaymentMethod.label(LocalWords.current, m)
