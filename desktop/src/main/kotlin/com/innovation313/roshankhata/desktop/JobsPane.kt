package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.Counter
import com.innovation313.roshankhata.data.DayNumber
import com.innovation313.roshankhata.data.JobDraft
import com.innovation313.roshankhata.data.JobRow
import com.innovation313.roshankhata.data.JobSlip
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ShopTool
import com.innovation313.roshankhata.data.WhatsAppNumber
import com.innovation313.roshankhata.screens.JobForm
import com.innovation313.roshankhata.screens.JobList
import com.innovation313.roshankhata.screens.SerialFinder
import com.innovation313.roshankhata.screens.ShopToolSwitches
import com.innovation313.roshankhata.screens.jobFailWord
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/**
 * Job cards on the computer (schema 47): the list beside the open card, where the phone goes from one to the other. The list and
 * the form are the shared ones ([JobList], [JobForm]); [onBill] opens the counter with a card's lines.
 */
@Composable
fun JobsPane(dao: KhataDao, parties: List<PartyWithBalance>, words: Words, shopName: String?, reload: Int, onBill: (Long) -> Unit, onChanged: () -> Unit) {
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    val rows by remember { dao.observeJobs() }.collectAsState(emptyList())
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var onHand by remember { mutableStateOf<Map<Long, Double?>>(emptyMap()) }
    var workers by remember { mutableStateOf<List<KhataDao.StaffName>>(emptyList()) }
    var draft by rememberSaveable { mutableStateOf<JobDraft?>(null) }
    var opened by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    // The products' prices hold their tax (the book's setting): a part on a card is taxed as on its bill.
    var taxInside by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    // What waits for "leave it?": another card, or an empty side.
    var leaving by remember { mutableStateOf<(() -> Unit)?>(null) }
    var removing by remember { mutableStateOf<String?>(null) }
    var askingPin by remember { mutableStateOf(false) }
    val removeWord = word(W.audit_job_deleted)
    LaunchedEffect(reload, rows) {
        loadOrFail("Jobs") { withContext(Dispatchers.IO) { products = dao.productsOnce(); onHand = Counter.onHand(dao); workers = dao.sellersOnce()
            taxInside = com.innovation313.roshankhata.data.BookSettings.isOn(dao.settingValue(com.innovation313.roshankhata.data.BookSettings.PRICES_INCLUDE_TAX)) } }
        draft?.pricesIncludeTax = taxInside
        draft?.ticket?.relink(products, onHand)
    }
    fun show(d: JobDraft?) { message = null; d?.pricesIncludeTax = taxInside; opened = d?.snapshot().orEmpty(); draft = d }
    fun leave(then: () -> Unit) { val d = draft; if (d != null && !d.saving && d.snapshot() != opened) leaving = then else if (d?.saving != true) then() }
    fun openCard(id: Long) = saving.run(scope) {
        val d = withContext(Dispatchers.IO) { JobDraft.of(dao, id, products, onHand) }
        show(d)
        if (d == null) message = words.text(W.job_err_gone)
    }
    fun save(d: JobDraft, then: (Long) -> Unit) = saving.run(scope) {
        d.saving = true
        message = null
        // On the app's own scope: F1 in that moment neither cuts the save in half nor leaves it unsaid (BC-3301).
        val r = com.innovation313.roshankhata.data.AppScope.async(Dispatchers.IO) { runCatching { d.save(dao) } }.await()
        d.saving = false
        r.onSuccess { id -> onChanged(); then(id) }.onFailure { message = words.text(jobFailWord(it)) }
    }
    fun remove(d: JobDraft, by: String?) = saving.run(scope) {
        val r = withContext(Dispatchers.IO) { runCatching { dao.deleteJob(d.id, allowedBy = by) } }
        r.onSuccess { onChanged(); show(null) }.onFailure { message = words.text(jobFailWord(it)) }
    }
    fun share(j: JobRow) {
        val text = JobSlip.text(words, shopName.orEmpty(), j)
        val number = j.phone?.let { WhatsAppNumber.of(it) }
        val sent = number != null && runCatching {
            java.awt.Desktop.getDesktop().browse(java.net.URI("https://wa.me/$number?text=" + java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")))
        }.isSuccess
        if (!sent) message = words.text(if (copyText(text)) W.copied else W.save_failed_not_saved)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageHeader(word(W.tool_jobs), word(W.tool_jobs_help))
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.width(if (draft == null) 560.dp else 400.dp).fillMaxHeight().card()) {
                JobList(rows, onNew = { leave { show(JobDraft()) } }, onOpen = { j -> leave { openCard(j.id) } }, modifier = Modifier.fillMaxSize())
            }
            val d = draft
            if (d != null) Box(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxHeight().card()) {
                JobForm(
                    d, products, parties, onHand, workers, onSave = { save(d) { show(null) } }, onChooseDue = { picking = true }, modifier = Modifier.fillMaxSize(),
                    onBill = if (d.isNew) null else ({ save(d) { id -> show(null); onBill(id) } }),
                    onShare = if (d.isNew) null else ({ rows.firstOrNull { it.id == d.id }?.let { share(it) } }),
                    onDelete = if (d.isNew) null else ({ if (Access.can(Access.Permission.VOID)) removing = "" else askingPin = true }),
                    serials = ShopTool.SERIALS in LocalTrade.current.tools, itemHint = LocalTrade.current.itemHint(), message = message
                )
            } else Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { message?.let { StatusText(it, bad = true) } }
        }
    }
    if (picking) DayPicker(draft?.due?.let { DayNumber.millis(it) }, onPick = { at -> draft?.due = DayNumber.of(at); picking = false }, onDismiss = { picking = false })
    leaving?.let { then ->
        AskDialog(title = word(W.form_discard_title), text = word(W.form_discard_msg), confirm = word(W.bp_leave_discard), onConfirm = { leaving = null; then() }, onDismiss = { leaving = null })
    }
    if (askingPin) OverrideDialog(dao, removeWord, onClose = { askingPin = false }) { by -> removing = by }
    removing?.let { by ->
        AskDialog(title = removeWord, text = word(W.job_delete_ask), confirm = word(W.delete), onConfirm = { removing = null; draft?.let { remove(it, by.ifEmpty { null }) } }, onDismiss = { removing = null })
    }
}

/** Whose piece is this, by its number ([SerialFinder]), in the computer's dialog. */
@Composable
fun SerialFinderDialog(dao: KhataDao, onClose: () -> Unit) {
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = word(W.serial_find), state = rememberDialogState(width = fitW(520.dp), height = fitH(560.dp))) {
        DialogFrame(word(W.serial_find), onClose = onClose, scroll = false, footer = { FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD) }) {
            SerialFinder(dao, Modifier.fillMaxSize())
        }
    }
}

/** The owner's switches for the trades' tools ([ShopToolSwitches]). */
@Composable
fun ShopToolsDialog(dao: KhataDao, onChanged: () -> Unit, onClose: () -> Unit) {
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = word(W.tools_title), state = rememberDialogState(width = fitW(560.dp), height = fitH(640.dp))) {
        DialogFrame(word(W.tools_title), onClose = onClose, scroll = false, footer = { FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD) }) {
            ShopToolSwitches(dao, LocalTrade.current.chosen, Modifier.fillMaxSize(), onChanged)
        }
    }
}
