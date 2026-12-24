package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.RateList
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word

/**
 * The price list on the computer (KMP Phase 7k): every product with a cash
 * or credit price, narrowed by company, on the phone's shared RateList rules
 * (unpriced products left off and counted, a column with no price at all
 * dropped). Printed, or saved as PDF, through Windows' print dialog.
 */
@Composable
fun RateListPane(dao: KhataDao, words: Words, rtl: Boolean, shopName: String?) {
    val c = LocalRoshanColors.current
    val productsRead by remember { dao.observeProducts() }.collectAsState(null)
    val products = productsRead.orEmpty()
    var company by remember { mutableStateOf<String?>(null) }
    val companies = RateList.companies(products)
    val rows = RateList.rows(products, company, emptySet())
    val cols = RateList.columns(rows, wantCash = true, wantCredit = true)
    val shown = RateList.visible(rows, cols)
    val unpriced = RateList.unpricedCount(products)
    // The products with no price, one click from their form (the count's own rule), and the one opened.
    var pricing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<com.innovation313.roshankhata.data.Product?>(null) }
    var editingBy by remember { mutableStateOf<String?>(null) }
    editing?.let { ProductEditDialog(dao, it, editingBy) { editing = null } }
    if (pricing && editing == null) {
        val close = { pricing = false }
        val title = word(W.rate_list_unpriced_title)
        AppDialog(onCloseRequest = close, title = title, state = rememberDialogState(width = fitW(480.dp), height = fitH(560.dp))) {
            DialogFrame(title, onClose = close, scroll = false, footer = { FluentButton(word(W.close), close, kind = ButtonKind.STANDARD) }) {
                ListBox(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(RateList.unpriced(products), key = { it.id }) { p ->
                        Text(Format.name(p.name), Modifier.fillMaxWidth().press { Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by -> editingBy = by; editing = p } }.padding(horizontal = 8.dp, vertical = 11.dp), color = c.ink, fontSize = 14.sp)
                        Rule()
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { PaneTitle(word(W.rate_list_title), word(W.rate_list_heading_default)) }
            FluentButton(word(W.ledger_pdf_button), kind = ButtonKind.ACCENT, icon = "ic_pdf_doc", enabled = shown.isNotEmpty(), onClick = {
                val headers = listOfNotNull(
                    words.text(W.name),
                    if (cols.cash) words.text(W.sale_price_hint) else null,
                    if (cols.credit) words.text(W.credit_price_hint) else null
                )
                val table = shown.map { r ->
                    listOfNotNull(
                        r.name + (com.innovation313.roshankhata.data.UnitWords.label(r.unit).let { u -> if (u.isEmpty()) "" else " ($u)" }),
                        if (cols.cash) r.cash?.let { Format.money(it) } ?: "–" else null,
                        if (cols.credit) r.credit?.let { Format.money(it) } ?: "–" else null
                    )
                }
                StatementPrint.show(
                    TablePrint(rtl, shopName ?: words.text(W.app_name), words.text(W.rate_list_heading_default) wideDot
                        company, headers, table, made = madeLine(words)) { p, of -> words.text(W.pdf_stmt_page, p, of) },
                    words.text(W.rate_list_title)
                )
            })
        }
        if (companies.isNotEmpty()) {
            PillRow(Modifier.fillMaxWidth()) {
                (listOf<String?>(null) + companies).forEach { co -> FluentPill(co ?: word(W.filter_type_all), co == company) { company = co } }
            }
        }
        // A button that does what the phone's line promises (RK-254: "Tap here" stood where nothing could be clicked).
        if (unpriced > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(word(W.rate_list_unpriced_title) + ": " + unpriced, Modifier.weight(1f, fill = false), color = c.textMuted, fontSize = 12.sp)
            FluentButton(word(W.add_prices), { pricing = true }, kind = ButtonKind.STANDARD)
        }
        if (productsRead == null) LoadBox(LoadState.Reading, onRetry = {}) { }
        else if (shown.isEmpty()) {
            Text(word(W.rate_list_none_pc), Modifier.padding(top = 24.dp), color = c.textMuted, fontSize = 15.sp)
        } else {
            ListBox(modifier = Modifier.fillMaxSize().card()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(word(W.name), Modifier.weight(1f), color = c.textMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        if (cols.cash) Text(word(W.sale_price_hint), Modifier.width(textWide(130, 1.6f).dp), color = c.textMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                        if (cols.credit) Text(word(W.credit_price_hint), Modifier.width(textWide(130, 1.6f).dp), color = c.textMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    }
                    Rule()
                }
                items(shown, key = { it.productId }) { r ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Format.name(r.name), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            val sub = listOfNotNull(r.company, com.innovation313.roshankhata.data.UnitWords.label(r.unit).takeIf { it.isNotEmpty() })
                            if (sub.isNotEmpty()) Text(sub.dotted("  ·  "), color = c.textMuted, fontSize = 12.sp)
                        }
                        if (cols.cash) Text(r.cash?.let { Format.money(it) } ?: "–", Modifier.width(textWide(130, 1.6f).dp).lastDigit(0), color = c.ink, fontSize = 15.sp, textAlign = TextAlign.End)
                        if (cols.credit) Text(r.credit?.let { Format.money(it) } ?: "–", Modifier.width(textWide(130, 1.6f).dp).lastDigit(1), color = c.owedToMe, fontSize = 15.sp, textAlign = TextAlign.End)
                    }
                    Rule()
                }
            }
        }
    }
}
