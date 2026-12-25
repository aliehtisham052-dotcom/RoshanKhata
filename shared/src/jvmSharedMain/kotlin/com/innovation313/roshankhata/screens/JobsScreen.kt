package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.DayNumber
import com.innovation313.roshankhata.data.JobCard
import com.innovation313.roshankhata.data.JobDraft
import com.innovation313.roshankhata.data.JobRow
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/** How far a job is, as a W name. */
fun jobStateWord(state: String): String = when (state) {
    JobCard.WORKING -> W.job_state_working
    JobCard.READY -> W.job_state_ready
    JobCard.CLOSED -> W.job_state_closed
    else -> W.job_state_received
}

fun jobProblemWord(p: JobCard.Problem): String = when (p) {
    JobCard.Problem.NO_ITEM -> W.job_err_item
    JobCard.Problem.NO_CUSTOMER -> W.job_err_customer
    JobCard.Problem.BAD_LINE -> W.job_err_line
    JobCard.Problem.BAD_ADVANCE -> W.job_err_advance
    JobCard.Problem.BILLED, JobCard.Problem.GONE -> W.job_err_gone
}

/** A job write that failed, in words (a W name): its own reason, the counter's, else "not saved". */
fun jobFailWord(e: Throwable): String = if (e is JobCard.Refused) jobProblemWord(e.problem) else counterFailWord(e, W.save_failed_not_saved)

/** The job cards: the open ones by the day they are promised for, a search, and a new one. */
@Composable
fun JobList(rows: List<JobRow>, onNew: () -> Unit, onOpen: (JobRow) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalRoshanColors.current
    var all by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val today = remember(rows) { DayNumber.of(System.currentTimeMillis()) }
    val shown = remember(rows, all, query) {
        val q = query.trim().lowercase()
        JobCard.sorted(rows.filter { all || !it.isDone }).filter { j ->
            q.isEmpty() || NameSearch.matches(j.customer.orEmpty(), j.phone, q) || NameSearch.matches(j.item.orEmpty(), null, q) || j.number.lowercase().contains(q)
        }
    }
    Column(modifier) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onNew, modifier = Modifier.fillMaxWidth().testTag("jobNew"), colors = ButtonDefaults.buttonColors(containerColor = c.brandGreen, contentColor = Color.White)) {
                Text(word(W.job_new), fontWeight = FontWeight.Bold)
            }
            if (rows.isNotEmpty()) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(word(W.search_parties), maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !all, onClick = { all = false }, label = { Text(word(W.job_filter_open) + " (" + rows.count { !it.isDone } + ")", maxLines = 1, softWrap = false) })
                    FilterChip(selected = all, onClick = { all = true }, label = { Text(word(W.job_filter_all), maxLines = 1, softWrap = false) })
                }
            }
        }
        if (shown.isEmpty()) Box(Modifier.fillMaxWidth().weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
            Text(word(if (rows.isEmpty()) W.job_none else W.no_matching_parties), color = c.textMuted, fontSize = 15.sp, textAlign = TextAlign.Center)
        } else LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { j ->
                Column(
                    Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).clickable { onOpen(j) }.padding(14.dp).testTag("job_" + j.number),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Format.name(j.item.orEmpty()), Modifier.weight(1f), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (Money.isPositive(j.total)) Text(Format.money(j.total), Modifier.wholeFigure(), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Text(Format.ltr(j.number) dot j.customer?.let { Format.name(it) } dot j.phone?.let { Format.ltr(it) }, color = c.inkSoft, fontSize = 13.sp)
                    j.fault?.let { Text(it, color = c.textMuted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    val late = j.isLate(today)
                    val stands = j.saleNumber?.let { word(W.job_billed, Format.ltr(it)) } ?: word(jobStateWord(j.state))
                    val day = if (j.isDone) null else j.due?.let { DayNumber.millis(it) }?.let { Format.dateOnly(it) }
                    Text(
                        stands dot day dot (if (late) word(W.job_late) else null),
                        color = when { late -> c.owedToMe; j.state == JobCard.READY && !j.isDone -> c.brandGreenText; else -> c.inkSoft }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * One job card, new or opened: who, what, the work, the day, parts and labour, the advance, how far it is, and its bill.
 * The host writes it ([onSave]) and opens what is the platform's own: the day picker, the camera, the counter.
 */
@Composable
fun JobForm(
    draft: JobDraft, products: List<Product>, parties: List<PartyWithBalance>, onHand: Map<Long, Double?>, workers: List<KhataDao.StaffName>,
    onSave: () -> Unit, onChooseDue: () -> Unit, modifier: Modifier = Modifier,
    /** Saves the card, then opens the counter with it; null on a new one until it is saved. */
    onBill: (() -> Unit)? = null, onShare: (() -> Unit)? = null, onDelete: (() -> Unit)? = null,
    serials: Boolean = false, onScanSerial: ((CounterDraft.Line) -> Unit)? = null, itemHint: String? = null, message: String? = null
) {
    val c = LocalRoshanColors.current
    val billed = draft.billedBy
    var query by remember { mutableStateOf("") }
    val matches = remember(query, products) { if (query.isBlank()) emptyList() else CounterDraft.search(products, query, 6) }
    Column(modifier) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (billed != null) Text(word(W.job_billed, Format.ltr(billed)), color = c.brandGreenText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            else if (!draft.isNew) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JobCard.STATES.forEach { s ->
                    FilterChip(selected = draft.state == s, onClick = { draft.state = s }, label = { Text(word(jobStateWord(s)), maxLines = 1, softWrap = false) }, modifier = Modifier.testTag("jobState_$s"))
                }
            }
            val open = billed == null
            OutlinedTextField(draft.item, { draft.item = it }, Modifier.fillMaxWidth().testTag("jobItem"), enabled = open, singleLine = true, label = { Text(word(W.job_item), maxLines = 1, overflow = TextOverflow.Ellipsis) })
            OutlinedTextField(draft.fault, { draft.fault = it }, Modifier.fillMaxWidth().tabLeaves(), enabled = open, maxLines = 4, label = { Text(word(W.job_fault), maxLines = 1, overflow = TextOverflow.Ellipsis) })
            // The customer: a name typed, with the shop's own customers of that name one tap away.
            OutlinedTextField(draft.name, { draft.name = it; if (draft.ticket.partyId != null) draft.customer(null) }, Modifier.fillMaxWidth().testTag("jobCustomer"), enabled = open && !draft.customerFixed,
                singleLine = true, label = { Text(word(W.customer), maxLines = 1, overflow = TextOverflow.Ellipsis) })
            val needle = draft.name.trim().lowercase()
            if (open && draft.ticket.partyId == null && needle.length >= 2) {
                val near = remember(needle, parties) { parties.filter { it.isCustomer && NameSearch.matches(it.name, it.phone, needle) }.take(4) }
                if (near.isNotEmpty()) Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp))) {
                    near.forEachIndexed { i, p ->
                        Text(Format.name(p.name) dot p.phone?.let { Format.ltr(it) }, Modifier.fillMaxWidth().clickable { draft.customer(p) }.heightIn(min = 48.dp).padding(14.dp), color = c.ink, fontSize = 14.sp)
                        if (i < near.lastIndex) HorizontalDivider(color = c.line)
                    }
                }
            }
            OutlinedTextField(draft.phone, { draft.phone = it }, Modifier.fillMaxWidth(), enabled = open, singleLine = true, label = { Text(word(W.phone_optional), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                // Left to right in any language: in Urdu "0300 0000001" was drawn "0000001 0300" (BC-3901).
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr,
                    textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(word(W.job_due), Modifier.weight(1f), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onChooseDue, enabled = open, modifier = Modifier.testTag("jobDue")) {
                    Text(draft.due?.let { DayNumber.millis(it) }?.let { Format.dateOnly(it) } ?: word(W.job_due_none), color = c.brandGreenText)
                }
            }
            Text(word(W.job_lines), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            draft.ticket.lines.forEach { line ->
                Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Room between the name and its amount: "Rs 400" sat against the box (BC-3902).
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (line.productId == null) OutlinedTextField(line.name, { line.name = it }, Modifier.weight(1f), enabled = open, singleLine = true, label = { Text(itemHint ?: word(W.item_name_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) })
                        else Column(Modifier.weight(1f)) {
                            Text(Format.name(line.name), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            line.shortBy?.let { Text(word(W.pos_stock_low, com.innovation313.roshankhata.ui.Calc.trim(line.onHand ?: 0.0)), color = c.owedToMe, fontSize = 12.sp) }
                        }
                        Text(Format.money(line.total), Modifier.wholeFigure(), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        if (open) RemoveButton(line.name.ifBlank { word(W.item_name_hint) }) { draft.ticket.remove(line) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalcField(line.qty, { line.qty = it }, Modifier.weight(1f), kind = CalcKind.QUANTITY, label = word(W.pos_col_qty), enabled = open)
                        CalcField(line.rate, { line.rate = it }, Modifier.weight(1f), label = word(W.pos_col_rate), enabled = open)
                    }
                    if (open && serials && line.product?.isService != true) SerialBoxes(line, onScanSerial?.let { scan -> { scan(line) } })
                }
            }
            if (open) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("jobAddLine"), singleLine = true, label = { Text(word(W.add_line), maxLines = 1, overflow = TextOverflow.Ellipsis) })
                if (query.isNotBlank()) Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp))) {
                    matches.forEach { p ->
                        Row(Modifier.fillMaxWidth().clickable { draft.ticket.add(p, onHand[p.id]); query = "" }.heightIn(min = 48.dp).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(Format.name(p.name), Modifier.weight(1f), color = c.ink, fontSize = 14.sp)
                            CounterDraft.priceOf(p, draft.ticket.hasParty, draft.ticket.tier)?.let { Text(Format.money(it), Modifier.wholeFigure(), color = c.ink, fontSize = 14.sp, maxLines = 1, softWrap = false) }
                        }
                        HorizontalDivider(color = c.line)
                    }
                    // Labour, or a part the products do not have: as typed.
                    Text("+ " + query.trim(), Modifier.fillMaxWidth().clickable { draft.ticket.addFree(query); query = "" }.heightIn(min = 48.dp).padding(14.dp).testTag("jobFreeLine"), color = c.brandGreenText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (draft.ticket.lines.isNotEmpty()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(word(W.pos_grand_total), Modifier.weight(1f), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(Format.money(draft.ticket.totals.grandTotal), Modifier.wholeFigure(), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            if (open) SellerPick(draft.ticket, workers, word(W.job_worker))
            if (draft.customerFixed) Text(word(W.job_advance_has, Format.moneyLtr(draft.advanceBefore)), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            else if (open) {
                CalcField(draft.advance, { draft.advance = it }, Modifier.fillMaxWidth().testTag("jobAdvance"), label = word(W.job_advance))
                if (draft.advanceNow > 0.0) {
                    val words = LocalWords.current
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentMethod.ALL.forEach { m -> FilterChip(selected = draft.method == m, onClick = { draft.method = m }, label = { Text(PaymentMethod.label(words, m), fontSize = 12.sp, maxLines = 1, softWrap = false) }) }
                    }
                    Text(word(W.job_advance_help), color = c.textMuted, fontSize = 12.sp)
                }
            }
            OutlinedTextField(draft.note, { draft.note = it }, Modifier.fillMaxWidth().tabLeaves(), enabled = open, maxLines = 3, label = { Text(word(W.note_label), maxLines = 1, overflow = TextOverflow.Ellipsis) })
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onShare != null) OutlinedButton(onClick = onShare) { Text(word(W.job_share), color = c.ink, maxLines = 1, softWrap = false) }
                if (onDelete != null && open) TextButton(onClick = onDelete, modifier = Modifier.testTag("jobDelete")) { Text(word(W.delete), color = c.owedToMe, maxLines = 1, softWrap = false) }
            }
        }
        if (billed == null) Column(Modifier.fillMaxWidth().background(c.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val problem = draft.problem
            // Said once something is written: an empty form needs no telling off.
            val said = message ?: problem?.takeIf { listOf(draft.item, draft.name, draft.advance).any { it.isNotBlank() } || draft.ticket.lines.isNotEmpty() }?.let { word(jobProblemWord(it)) }
            said?.let { Text(it, color = c.owedToMe, fontSize = 13.sp, modifier = Modifier.testTag("jobProblem")) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onBill != null && draft.state != JobCard.CLOSED) OutlinedButton(onClick = onBill, enabled = problem == null && !draft.saving && draft.ticket.lines.isNotEmpty(), modifier = Modifier.weight(1f).testTag("jobBill")) {
                    Text(word(W.job_make_bill), maxLines = 2, textAlign = TextAlign.Center)
                }
                Button(onClick = onSave, enabled = problem == null && !draft.saving, modifier = Modifier.weight(1f).testTag("jobSave"), colors = ButtonDefaults.buttonColors(containerColor = c.brandGreen, contentColor = Color.White)) {
                    Text(word(W.save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
