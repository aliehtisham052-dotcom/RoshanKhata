package com.innovation313.roshankhata

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AndroidWords
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.Counter
import com.innovation313.roshankhata.data.DayNumber
import com.innovation313.roshankhata.data.JobDraft
import com.innovation313.roshankhata.data.JobRow
import com.innovation313.roshankhata.data.JobSlip
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ShopTool
import com.innovation313.roshankhata.data.TradeVocab
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.data.WhatsAppNumber
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.screens.JobForm
import com.innovation313.roshankhata.screens.JobList
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.RoshanTheme
import com.innovation313.roshankhata.screens.jobFailWord
import com.innovation313.roshankhata.ui.AccessUi
import com.innovation313.roshankhata.words.ProvideWords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Job cards on the phone (schema 47): the list, one card's form, and "Make the bill", which opens the counter with the card's
 * lines ([CounterSaleActivity]). The forms are the shared ones; this holds what is Android's: the day picker, the camera, the share.
 */
class JobsActivity : BaseActivity() {

    private val dao: KhataDao by lazy { KhataDatabase.get(this).khataDao() }
    private var rows by mutableStateOf<List<JobRow>>(emptyList())
    private var products by mutableStateOf<List<Product>>(emptyList())
    private var parties by mutableStateOf<List<PartyWithBalance>>(emptyList())
    private var onHand by mutableStateOf<Map<Long, Double?>>(emptyMap())
    private var workers by mutableStateOf<List<KhataDao.StaffName>>(emptyList())
    private var tools by mutableStateOf<Set<ShopTool>>(emptySet())
    /** The products' prices hold their tax (the book's setting): a part on a card is taxed as on its bill. */
    private var taxInside = false
    /** The card on the form; null = the list. */
    private var draft by mutableStateOf<JobDraft?>(null)
    /** The form as it opened: Back asks only once something was typed. */
    private var opened: List<String> = emptyList()
    private var message by mutableStateOf<String?>(null)
    private val keep by lazy { com.innovation313.roshankhata.ui.PrefsDraftKeep(this, "job_draft") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_jobs)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { back() }
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = back()
        })
        keep.clearOnFreshStart(savedInstanceState)
        // A form that was open when the screen was turned comes back as it was typed; its products are found again in reload().
        if (savedInstanceState != null) keep.read()?.let { JobDraft.restore(it) }?.let { open(it) }
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val words = AndroidWords(this)
        findViewById<ComposeView>(R.id.jobsCompose).setContent {
            RoshanTheme(dark = dark, phone = true) {
                ProvideWords(words) {
                    val page = Modifier.fillMaxSize().background(LocalRoshanColors.current.pageBg)
                    val d = draft
                    if (d == null) JobList(rows, onNew = { if (!ViewerMode.refuse(this)) open(JobDraft()) }, onOpen = { openCard(it.id) }, modifier = page)
                    else {
                        LaunchedEffect(d) { snapshotFlow { d.snapshot() }.collect { keep.write(it) } }
                        JobForm(
                            d, products, parties, onHand, workers, onSave = { save(d) { back(sure = true) } }, onChooseDue = { chooseDue(d) }, modifier = page,
                            onBill = if (d.isNew) null else ({ save(d) { id -> bill(id) } }),
                            onShare = if (d.isNew) null else ({ share(d) }), onDelete = if (d.isNew) null else ({ delete(d.id) }),
                            serials = ShopTool.SERIALS in tools, onScanSerial = { line -> scan { code -> line.serials = listOf(line.serials.trim(), code).filter { it.isNotEmpty() }.joinToString("\n") } },
                            itemHint = TradeVocab.itemHint(this), message = message
                        )
                    }
                }
            }
        }
        lifecycleScope.launch { dao.observeJobs().collect { rows = it } }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val goods = dao.productsOnce(); val people = dao.partiesWithBalanceOnce(); val shelf = Counter.onHand(dao)
                    val staff = dao.sellersOnce(); val on = com.innovation313.roshankhata.data.ShopTools.of(dao, BusinessProfile.trade(this@JobsActivity))
                    val inside = com.innovation313.roshankhata.data.BookSettings.isOn(dao.settingValue(com.innovation313.roshankhata.data.BookSettings.PRICES_INCLUDE_TAX))
                    withContext(Dispatchers.Main) { products = goods; parties = people; onHand = shelf; workers = staff; tools = on; taxInside = inside; draft?.pricesIncludeTax = inside; draft?.ticket?.relink(goods, shelf) }
                }
            }
        }
    }

    private fun open(d: JobDraft) {
        message = null
        d.pricesIncludeTax = taxInside
        opened = d.snapshot()
        draft = d
    }

    private fun openCard(id: Long) {
        lifecycleScope.launch {
            val d = withContext(Dispatchers.IO) { runCatching { JobDraft.of(dao, id, products, onHand) }.getOrNull() }
            if (isFinishing || isDestroyed) return@launch
            if (d == null) Toast.makeText(this@JobsActivity, R.string.job_err_gone, Toast.LENGTH_LONG).show() else open(d)
        }
    }

    /** From a card back to the list, asking before typed words are lost; from the list, away. */
    private fun back(sure: Boolean = false) {
        val d = draft ?: run { finish(); return }
        if (d.saving) return
        if (!sure && d.snapshot() != opened) {
            MaterialAlertDialogBuilder(this).setTitle(R.string.form_discard_title)
                .setNegativeButton(R.string.bp_leave_keep, null).setPositiveButton(R.string.bp_leave_discard) { _, _ -> back(sure = true) }.show()
            return
        }
        keep.write(null)
        draft = null
    }

    /** Written on the app's own scope, once however often Save is pressed; [then] on this screen with the card's id. */
    private fun save(d: JobDraft, then: (Long) -> Unit) {
        if (d.saving || ViewerMode.refuse(this)) return
        d.saving = true
        message = null
        val book = dao
        val work = AppScope.async {
            try { runCatching { d.save(book) } } finally { withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) { d.saving = false } }
        }
        lifecycleScope.launch {
            val r = work.await()
            if (isFinishing || isDestroyed) return@launch
            r.onSuccess { id -> reload(); then(id) }.onFailure { e ->
                android.util.Log.w("RoshanKhata", "job not saved: " + com.innovation313.roshankhata.data.LogText.trace(e))
                message = getString(WordIds.string(jobFailWord(e)))
            }
        }
    }

    private fun bill(id: Long) {
        back(sure = true)
        startActivity(Intent(this, CounterSaleActivity::class.java).putExtra(EXTRA_JOB, id))
    }

    private fun delete(id: Long) {
        AccessUi.allowed(this, dao, Access.Permission.VOID, getString(R.string.audit_job_deleted)) { by ->
            MaterialAlertDialogBuilder(this).setMessage(R.string.job_delete_ask).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete) { _, _ ->
                    val work = AppScope.async { runCatching { dao.deleteJob(id, allowedBy = by) } }
                    lifecycleScope.launch {
                        val r = work.await()
                        if (isFinishing || isDestroyed) return@launch
                        r.onSuccess { back(sure = true) }.onFailure { message = getString(WordIds.string(jobFailWord(it))) }
                    }
                }.show()
        }
    }

    /** The slip, or "it is ready", to the customer's WhatsApp when he has a number, else to whatever the owner picks. */
    private fun share(d: JobDraft) {
        val row = rows.firstOrNull { it.id == d.id } ?: return
        val text = JobSlip.text(AndroidWords(this), BusinessProfile.businessName(this).orEmpty(), row)
        val sent = row.phone?.let { WhatsAppNumber.of(it) }?.let {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$it?text=" + Uri.encode(text)))) }.isSuccess
        } ?: false
        if (!sent) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), getString(R.string.job_share)))
    }

    private fun chooseDue(d: JobDraft) {
        val cal = java.util.Calendar.getInstance()
        d.due?.let { DayNumber.millis(it) }?.let { cal.timeInMillis = it }
        com.innovation313.roshankhata.ui.BrandDatePickerDialog(this, { _, y, m, day -> d.due = y * 10_000 + (m + 1) * 100 + day },
            cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).show()
    }

    private fun scan(then: (String) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).enableAutoZoom().build()
        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { b -> b.rawValue?.trim()?.takeIf { it.isNotEmpty() }?.let(then) }
            .addOnFailureListener { Toast.makeText(this, R.string.qr_scan_failed, Toast.LENGTH_LONG).show() }
    }

    companion object {
        /** The card whose bill the counter opens with. */
        const val EXTRA_JOB = "job"
    }
}
