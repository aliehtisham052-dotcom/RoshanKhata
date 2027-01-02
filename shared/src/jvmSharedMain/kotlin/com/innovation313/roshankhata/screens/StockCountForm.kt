package com.innovation313.roshankhata.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Stock
import com.innovation313.roshankhata.data.StockCount
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * A stock count (POS Phase 6): every product with what the book says, and a
 * box for what was found. Only boxes filled in are counted; a blank box is
 * "not counted today", never zero. The same form on the phone and inside
 * the computer's dialog; the host writes it ([KhataDao.recordCount]).
 *
 * A count is true of the moment the shelf was counted, and the till goes on selling while the rest is counted (23 Dec
 * 2026, R6b-06, BC-3422: what was sold before Save came back as stock). So each line keeps what the book had moved when its
 * figure was typed ([StockCount.moved]), and the host keeps the book's side up to date while the form is open ([follow]).
 */
class CountDraft(stock: List<Stock.ProductStock>, moved: Map<Long, Double> = emptyMap()) {
    class Line(stock: Stock.ProductStock, moved: Double?) {
        /** What the book says now. */
        var stock by mutableStateOf(stock)
            internal set
        /** What the book has moved now, and had when this shelf's figure was typed. */
        internal var moved: Double? = moved
        internal var movedThen: Double? = null
        /** What the book said when this shelf was counted; shown beside the count in place of what it says now. */
        internal var bookThen by mutableStateOf<Double?>(null)
        val book: Double? get() = if (stock.onHand == null) null else bookThen ?: stock.onHand
        private var typed by mutableStateOf("")
        var counted: String
            get() = typed
            set(v) {
                if (v == typed) return
                typed = v
                movedThen = if (v.isBlank()) null else moved
                bookThen = if (v.isBlank()) null else stock.onHand
            }
        // A shelf found empty is counted as 0 (21 Oct 2026: evalAmount turns 0 into "nothing typed",
        // so an empty shelf was skipped and the book kept its old figure). Never below zero.
        // Not where the book cannot say what it holds (units that do not convert, 22 Oct 2026, the review):
        // a count there was written as if the book held 0.
        val value: Double? get() = if (stock.onHand == null) null
            else counted.takeIf { it.isNotBlank() }?.let { Calc.evalPad(it) }?.takeIf { it >= 0.0 && it.isFinite() }
        /** Typed, and not a count: it was left out of what is saved without a word (RK-209, "1o" bags among 40 products). */
        val unread: Boolean get() = stock.onHand != null && counted.isNotBlank() && value == null
    }
    /** Being written: Save waits, so two taps never write the count twice (RK-213). The host sets it before it launches and clears it after. */
    var saving by mutableStateOf(false)
    val lines = com.innovation313.roshankhata.data.NameOrder.sortedBy(stock) { it.name }.map { Line(it, moved[it.productId]) }
    var note by mutableStateOf("")
    fun counts(): Map<Long, Double> = lines.mapNotNull { l -> l.value?.let { l.stock.productId to it } }.toMap()

    /** What the book had moved when each of [counts] was typed ([KhataDao.recordCount]'s movedThen). */
    fun movedThen(): Map<Long, Double> = lines.mapNotNull { l -> l.movedThen?.takeIf { l.value != null }?.let { l.stock.productId to it } }.toMap()

    /** The book as it stands now, for the shelves still to be counted. */
    fun update(stock: List<Stock.ProductStock>, moved: Map<Long, Double>) {
        val now = stock.associateBy { it.productId }
        for (l in lines) now[l.stock.productId]?.let { l.stock = it; l.moved = moved[it.productId] }
    }

    /** Runs while the form is open: every sale, bill or return written meanwhile, here or on another device, is read. */
    suspend fun follow(dao: KhataDao) {
        dao.observeBatchMoves().conflate().catch { }.collect {
            val stock = try { withContext(Dispatchers.IO) { Stock.of(dao).let { it to StockCount.moved(dao, it) } } }
                catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            stock?.let { update(it.first, it.second) }
        }
    }

    /** The products whose count cannot be read; Save waits while there is one. */
    fun unread(): List<String> = lines.filter { it.unread }.map { it.stock.name }

    /** What is typed, flat: the note, then "productId=counted|moved|book" for each shelf counted so far (M88; its moment, BC-3422). */
    fun snapshot(): List<String> = listOf(note) + lines.filter { it.counted.isNotBlank() }
        .map { it.stock.productId.toString() + "=" + it.counted + "|" + (it.movedThen ?: "") + "|" + (it.bookThen ?: "") }

    /** Puts a snapshot back; products that are gone are skipped. Returns how many shelves came back. */
    fun restore(saved: List<String>): Int {
        note = saved.firstOrNull().orEmpty()
        var n = 0
        saved.drop(1).forEach { e ->
            val i = e.indexOf('=')
            if (i > 0) lines.firstOrNull { it.stock.productId.toString() == e.substring(0, i) }?.let { l ->
                // The last two parts are the moment it was counted; a form kept before them has none, and is counted as of now.
                val parts = e.substring(i + 1).split("|")
                val moment = parts.size >= 3
                l.counted = if (moment) parts.dropLast(2).joinToString("|") else e.substring(i + 1)
                if (moment) { l.movedThen = parts[parts.size - 2].toDoubleOrNull(); l.bookThen = parts.last().toDoubleOrNull() }
                n++
            }
        }
        return n
    }

    companion object {
        /** A count of the book as it stands. */
        suspend fun open(dao: KhataDao): CountDraft = Stock.of(dao).let { CountDraft(it, StockCount.moved(dao, it)) }
    }
}

@Composable
fun StockCountForm(draft: CountDraft, onSave: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalRoshanColors.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    // Worked out when the search changes, not on every key typed in a count box (RK-218).
    val shown = remember(q, draft) { if (q.isEmpty()) draft.lines else draft.lines.filter { NameSearch.matches(it.stock.name, null, q) } }
    val unread = draft.unread()
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), label = { Text(word(W.search_products), maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true)
        // The help and the note scroll with the products (RK-215): fixed, they and the keyboard left the list a line or two.
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
            item(key = "help") { Text(word(W.stock_count_help), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = c.inkSoft, fontSize = 13.sp) }
            if (shown.isEmpty() && q.isNotEmpty()) item(key = "none") {
                Text(word(W.products_no_match), Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp), color = c.textMuted, fontSize = 14.sp)
            }
            items(shown, key = { it.stock.productId }) { l ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(0.4f)) {
                        Text(l.stock.name, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(word(W.po_book) + ": " + (l.book?.let { Calc.trim(it) } ?: "?") + (com.innovation313.roshankhata.data.UnitWords.label(l.stock.unit).let { u -> if (u.isEmpty()) "" else " $u" }), color = c.textMuted, fontSize = 12.sp)
                    }
                    // A share of the row, not 124 dp (30 Oct 2026, the phone audit: "Dihitung" and the Farsi label were clipped).
                    if (l.stock.onHand == null) Text(word(W.stock_units_differ), Modifier.weight(0.6f), color = c.textMuted, fontSize = 12.sp)
                    else CalcField(l.counted, { l.counted = it }, Modifier.weight(0.6f), kind = CalcKind.QUANTITY, label = word(W.stock_counted_hint),
                        error = if (l.unread) word(W.enter_valid_amount) else null)
                }
                HorizontalDivider(color = c.line)
            }
            item(key = "note") {
                OutlinedTextField(draft.note, { draft.note = it }, Modifier.fillMaxWidth().padding(8.dp), label = { Text(word(W.note_optional)) }, singleLine = true)
            }
        }
        // Said by name here too: the box itself may be scrolled away or filtered out.
        unread.firstOrNull()?.let { Text(word(W.line_unreadable, it), Modifier.padding(horizontal = 16.dp), color = c.owedToMe, fontSize = 13.sp) }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel) { Text(word(W.cancel), color = c.ink) }
            Spacer(Modifier.weight(1f))
            Button(onClick = { if (!draft.saving) onSave() }, enabled = draft.counts().isNotEmpty() && unread.isEmpty() && !draft.saving, colors = actionColors(), border = actionEdge(draft.counts().isNotEmpty() && unread.isEmpty() && !draft.saving)) {
                Text(word(W.save), fontWeight = FontWeight.Bold) // greyed with the button when disabled (31 Oct 2026)
            }
        }
    }
}
