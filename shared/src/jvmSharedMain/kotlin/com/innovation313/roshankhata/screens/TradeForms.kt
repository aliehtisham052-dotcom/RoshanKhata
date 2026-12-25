package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.DayNumber
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.PriceTier
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.Serials
import com.innovation313.roshankhata.data.ShopTool
import com.innovation313.roshankhata.data.ShopTools
import com.innovation313.roshankhata.data.KhataDao.StaffName
import com.innovation313.roshankhata.data.VariantMaker
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * The small forms of the trades' tools (schema 47): parts of a screen, never one of their own width, so the phone and a
 * computer's dialog hold the same ones.
 */

/** The numbers of a line's pieces and their warranty. [onScan]: the phone's camera, which adds what it read. */
@Composable
fun SerialBoxes(line: CounterDraft.Line, onScan: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            line.serials, { line.serials = it }, Modifier.fillMaxWidth().tabLeaves().testTag("posSerials"),
            label = { Text(word(W.serial_label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingText = { Text(word(if (line.serialsOver) W.pos_err_serials_over else W.serial_help)) }, isError = line.serialsOver,
            // A scanner that ends with Enter goes on to the next piece's line.
            singleLine = false, maxLines = 4,
            trailingIcon = onScan?.let { scan -> { TextButton(onClick = scan, modifier = Modifier.testTag("posSerialScan")) { Text(word(W.pos_scan), maxLines = 1, softWrap = false) } } }
        )
        OutlinedTextField(
            line.warranty, { line.warranty = it }, Modifier.fillMaxWidth(), singleLine = true, isError = line.warrantyUnreadable,
            label = { Text(word(W.warranty_months), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
    }
}

/** The worker signed in is the seller until somebody says otherwise ([CounterDraft.sellerHere]); [on]: the shop works out a commission. */
@Composable
fun SellerHere(draft: CounterDraft, on: Boolean, sellers: List<StaffName>) {
    val here = com.innovation313.roshankhata.data.Access.current?.id?.takeIf { me -> on && sellers.any { it.id == me } }
    LaunchedEffect(draft, here) { draft.sellerHere = here }
}

/** Who sold this ticket: one tap, "Nobody" first. */
@Composable
fun SellerPick(draft: CounterDraft, sellers: List<StaffName>, title: String = word(W.pos_sold_by), modifier: Modifier = Modifier) {
    if (sellers.isEmpty()) return
    val c = LocalRoshanColors.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = draft.soldBy == null, onClick = { draft.soldBy = null }, label = { Text(word(W.pos_sold_by_none), maxLines = 1) })
            sellers.forEach { s ->
                FilterChip(selected = draft.soldBy == s.id, onClick = { draft.soldBy = s.id },
                    label = { Text(Format.name(s.name), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) })
            }
        }
    }
}

/** The ticket is a job card's bill: which one, and the advance the account already holds. Nothing for any other ticket. */
@Composable
fun JobOnTicket(draft: CounterDraft, modifier: Modifier = Modifier) {
    val number = draft.jobNumber ?: return
    val c = LocalRoshanColors.current
    Column(modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(word(W.job_bill_of, Format.ltr(number)), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (draft.jobAdvance > 0.0) {
            Text(word(W.job_advance_has, Format.moneyLtr(draft.jobAdvance)), color = c.inkSoft, fontSize = 13.sp)
            Text(word(W.job_to_collect) + ": " + Format.moneyLtr(draft.toCollect.coerceAtLeast(0.0)), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The name of a price list. */
fun tierWord(tier: String?): String = when (PriceTier.of(tier)) {
    PriceTier.WHOLESALE -> W.tier_wholesale
    PriceTier.DEALER -> W.tier_dealer
    else -> W.tier_retail
}

/** Which price list a customer buys at. */
@Composable
fun TierPick(tier: String?, onPick: (String?) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = LocalRoshanColors.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(word(W.party_price_list), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<String?>(null) + PriceTier.ALL).forEach { t ->
                FilterChip(selected = PriceTier.of(tier) == t, onClick = { onPick(t) }, enabled = enabled, label = { Text(word(tierWord(t)), maxLines = 1, softWrap = false) })
            }
        }
    }
}

/** Which piece was sold to whom, by its number, and whether it is still under warranty. */
@Composable
fun SerialFinder(dao: KhataDao, modifier: Modifier = Modifier, onScan: (((String) -> Unit) -> Unit)? = null) {
    val c = LocalRoshanColors.current
    var typed by rememberSaveable { mutableStateOf("") }
    // Null: nothing asked yet, or not read.
    var found by remember { mutableStateOf<List<Serials.Sold>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(typed) {
        failed = false
        if (Serials.key(typed).length < Serials.MIN_PART) { found = null; return@LaunchedEffect }
        kotlinx.coroutines.delay(250)
        try { found = withContext(Dispatchers.IO) { Serials.find(dao, typed) } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { found = null; failed = true }
    }
    val today = remember { DayNumber.of(System.currentTimeMillis()) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            typed, { typed = it }, Modifier.fillMaxWidth().testTag("serialFind"), singleLine = true,
            label = { Text(word(W.serial_label), maxLines = 1, overflow = TextOverflow.Ellipsis) }, supportingText = { Text(word(W.serial_find_hint)) },
            trailingIcon = onScan?.let { scan -> { TextButton(onClick = { scan { typed = it } }) { Text(word(W.pos_scan), maxLines = 1, softWrap = false) } } }
        )
        if (failed) Text(word(W.read_failed), color = c.owedToMe, fontSize = 13.sp)
        found?.let { rows ->
            if (rows.isEmpty()) Text(word(W.serial_none), color = c.textMuted, fontSize = 14.sp)
            rows.take(20).forEach { p ->
                Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(Format.name(p.itemName), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(Format.ltr(p.serial), color = c.inkSoft, fontSize = 13.sp)
                    Text((p.customer?.let { Format.name(it) } ?: word(W.pos_walk_in)) dot p.phone?.let { Format.ltr(it) }, color = c.ink, fontSize = 14.sp)
                    Text(word(W.serial_sold_on, Format.dateOnly(p.soldAt), Format.ltr(p.saleNumber)) dot Format.moneyLtr(p.rate), color = c.inkSoft, fontSize = 13.sp)
                    val back = p.returnedAt
                    if (back != null) Text(word(W.serial_back_on, Format.dateOnly(back), Format.ltr(p.returnNumber.orEmpty())), color = c.inkSoft, fontSize = 13.sp)
                    else {
                        val day = p.warrantyTill?.let { DayNumber.millis(it) }?.let { Format.dateOnly(it) }
                        when (p.covered(today)) {
                            true -> Text(word(W.warranty_till, day.orEmpty()), color = c.brandGreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            false -> Text(word(W.warranty_over, day.orEmpty()), color = c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            null -> Text(word(W.warranty_none), color = c.textMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun toolWords(t: ShopTool): Pair<String, String> = when (t) {
    ShopTool.SERVICES -> W.tool_services to W.tool_services_help
    ShopTool.JOBS -> W.tool_jobs to W.tool_jobs_help
    ShopTool.SERIALS -> W.tool_serials to W.tool_serials_help
    ShopTool.TIERS -> W.tool_tiers to W.tool_tiers_help
    ShopTool.VARIANTS -> W.tool_variants to W.tool_variants_help
    ShopTool.COMMISSION -> W.tool_commission to W.tool_commission_help
}

/** The owner's switches for the trades' tools ([ShopTools]); each is written as it is pressed. */
@Composable
fun ShopToolSwitches(dao: KhataDao, trade: String?, modifier: Modifier = Modifier, onChanged: () -> Unit = {}) {
    val c = LocalRoshanColors.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf<Set<ShopTool>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(trade) { on = withContext(Dispatchers.IO) { runCatching { ShopTools.of(dao, trade) }.getOrNull() }; failed = on == null }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(word(W.tools_help), color = c.inkSoft, fontSize = 13.sp)
        val now = on
        if (now != null) ShopTool.entries.forEach { t ->
            val (name, help) = toolWords(t)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = t in now, role = Role.Switch) { want ->
                    on = if (want) now + t else now - t
                    scope.launch {
                        val written = withContext(Dispatchers.IO) { runCatching { ShopTools.set(dao, t, want) }.isSuccess }
                        failed = !written
                        if (written) onChanged() else on = withContext(Dispatchers.IO) { runCatching { ShopTools.of(dao, trade) }.getOrDefault(now) }
                    }
                }.testTag("tool_" + t.key).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(word(name), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(word(help), color = c.textMuted, fontSize = 12.sp)
                }
                Switch(checked = t in now, onCheckedChange = null)
            }
        }
        if (failed) Text(word(W.save_failed_not_saved), color = c.owedToMe, fontSize = 13.sp)
    }
}

/** An item's sizes and colours typed once and made together ([VariantMaker]). [onMake] writes them and says what was made and what was left out. */
@Composable
fun VariantForm(parent: Product, onMake: suspend (List<String>) -> Pair<Int, List<String>>, onMade: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalRoshanColors.current
    val scope = rememberCoroutineScope()
    var sizes by rememberSaveable { mutableStateOf("") }
    var colours by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var made by remember { mutableStateOf<Pair<Int, List<String>>?>(null) }
    var failed by remember { mutableStateOf(false) }
    val labels = remember(sizes, colours) { VariantMaker.labels(VariantMaker.words(sizes), VariantMaker.words(colours)) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(Format.name(parent.name), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(word(W.tool_variants_help), color = c.textMuted, fontSize = 12.sp)
        OutlinedTextField(sizes, { sizes = it; made = null }, Modifier.fillMaxWidth().tabLeaves().testTag("variantSizes"), label = { Text(word(W.variants_sizes), maxLines = 1, overflow = TextOverflow.Ellipsis) })
        OutlinedTextField(colours, { colours = it; made = null }, Modifier.fillMaxWidth().tabLeaves(), label = { Text(word(W.variants_colours), maxLines = 1, overflow = TextOverflow.Ellipsis) })
        if (labels.size > VariantMaker.MAX) Text(word(W.variants_too_many, VariantMaker.MAX.toString()), color = c.owedToMe, fontSize = 13.sp)
        else if (labels.isNotEmpty() && made == null) {
            Text(word(W.variants_will, labels.size.toString()), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(labels.joinToString(", "), color = c.textMuted, fontSize = 13.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
        made?.let { (n, left) ->
            Text(word(W.variants_made, n.toString()), color = c.brandGreenText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (left.isNotEmpty()) Text(word(W.variants_left, left.joinToString(", ") { Format.isolate(it) }), color = c.inkSoft, fontSize = 13.sp)
        }
        if (failed) Text(word(W.save_failed_not_saved), color = c.owedToMe, fontSize = 13.sp)
        val ready = labels.size in 1..VariantMaker.MAX && !busy && made == null
        Button(onClick = {
            busy = true; failed = false
            scope.launch {
                try { made = onMake(labels); onMade() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { failed = true } finally { busy = false }
            }
        }, enabled = ready, modifier = Modifier.fillMaxWidth().testTag("variantMake"), colors = ButtonDefaults.buttonColors(containerColor = c.brandGreen, contentColor = androidx.compose.ui.graphics.Color.White)) {
            Text(word(W.variants_make), fontWeight = FontWeight.Bold)
        }
    }
}
