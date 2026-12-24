package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/** What the labels go on and how many of each: the A4 sheet opens in the preview as before, a roll goes to its printer. */
@Composable
internal fun LabelDialog(products: List<Product>, onFail: () -> Unit, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    var paper by remember { mutableStateOf(LabelPaper.last(DesktopDatabase.home())) }
    var typed by remember { mutableStateOf("1") }
    val copies = LabelPaper.copies(typed, products.size)
    val title = word(W.products_labels)
    fun go() {
        val n = copies ?: return
        LabelPaper.keep(DesktopDatabase.home(), paper)
        onClose()
        val name = words.text(W.label_sheet_title)
        if (paper.roll) runCatching { StatementPrint.printRoll(LabelSheet(products, n, paper), paper, name) { onFail() } }.onFailure { DeskKit.note("Labels", it); onFail() }
        else StatementPrint.show(LabelSheet(products, n, paper), name)
    }
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = title, state = rememberDialogState(width = fitW(560.dp), height = fitH(420.dp))) {
        DialogFrame(title, onClose = onClose, footer = {
            CancelButton(onClose, kind = ButtonKind.STANDARD)
            FluentButton(word(if (paper.roll) W.print_short else W.pdf_preview), ::go, kind = ButtonKind.ACCENT, enabled = copies != null)
        }) {
            Text(word(W.labels_paper), color = c.inkSoft, fontSize = 13.sp)
            LabelPaper.entries.forEach { p ->
                TickRow(paper == p, if (p.roll) word(W.labels_roll, p.wide.toInt().toString(), p.high.toInt().toString()) else word(W.labels_sheet), true) { paper = p }
            }
            FluentField(typed, { typed = it.take(2) }, Modifier.width(220.dp).padding(top = 8.dp), label = word(W.labels_copies))
            // Why the button does not press: too many at once (R7a-29), said with the most that go.
            if (copies == null && typed.isNotBlank() && LabelPaper.tooMany(typed, products.size)) Text(word(W.labels_too_many, LabelPaper.MOST), Modifier.padding(top = 4.dp), color = c.owedToMe, fontSize = 13.sp)
            // A product with no code prints a label with no bars: said before the paper is used (R7a-30).
            val bare = products.count { !LabelSheet.hasBars(it.barcode) }
            if (bare > 0) Text(word(W.labels_no_code, bare), Modifier.padding(top = 4.dp), color = c.textMuted, fontSize = 13.sp)
            copies?.let { Text(word(W.labels_total, it * products.size), Modifier.padding(top = 4.dp), color = c.textMuted, fontSize = 13.sp) }
            if (paper.roll) Text(word(W.labels_roll_help), Modifier.fillMaxWidth().padding(top = 8.dp), color = c.textMuted, fontSize = 12.sp)
        }
    }
}
