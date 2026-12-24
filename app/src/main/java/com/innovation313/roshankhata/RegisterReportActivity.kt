package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.data.Digits

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.innovation313.roshankhata.data.Downloads
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.RegisterReport
import com.innovation313.roshankhata.ui.DateRangeFilter
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.PdfShare
import com.innovation313.roshankhata.ui.ReadFailed
import com.innovation313.roshankhata.ui.RegisterWindow
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The sales-and-purchase register for a period the owner names.
 *
 * The counterpart to [InspectorReportActivity], and deliberately the opposite
 * in one way: that screen refuses a date range because stock is a fact about
 * today, while this one is built around a range because a register IS a fact
 * about a period. The default is the current month — the range a supplier or an
 * inspector asks about most often — and any other stretch is one tap away.
 *
 * A SCREEN first and a PDF second, the same order the other reports settled
 * into: the owner sees the totals for the chosen window here before he hands the
 * document to anyone.
 */
class RegisterReportActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    private lateinit var btnRange: MaterialButton
    private lateinit var btnPreview: MaterialButton
    private lateinit var btnDownload: MaterialButton
    private lateinit var btnShare: MaterialButton
    private lateinit var tvSummary: TextView
    private lateinit var tvEmpty: TextView

    /** Which period, and its days as last worked out ([RegisterWindow]): a named one is worked out again on every return. */
    private var kind = RegisterWindow.Kind.MONTH
    private var range: DateRangeFilter.Range = DateRangeFilter.thisMonth()
    /** There is something to print, so the buttons are live; they wait while a PDF is being built. */
    private var hasRows = false
    private var building = false
    private var reading: kotlinx.coroutines.Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register_report)
        ScreenInsets.on(this)

        tvSummary = findViewById(R.id.tvRegSummary)
        tvEmpty = findViewById(R.id.tvRegEmpty)

        btnRange = findViewById(R.id.btnRegRange)
        btnRange.setOnClickListener {
            DateRangeFilter.choose(this, range) { picked ->
                // "All time" is not a meaningful register window; fall back to
                // this month rather than printing the whole book undated.
                kind = when (picked.labelRes) {
                    R.string.range_today -> RegisterWindow.Kind.TODAY
                    R.string.range_yesterday -> RegisterWindow.Kind.YESTERDAY
                    R.string.range_this_week -> RegisterWindow.Kind.WEEK
                    R.string.range_custom -> RegisterWindow.Kind.CUSTOM
                    else -> RegisterWindow.Kind.MONTH
                }
                range = picked
                refreshRange()
                load()
            }
        }

        btnPreview = findViewById(R.id.btnRegPreview)
        btnDownload = findViewById(R.id.btnRegDownload)
        btnShare = findViewById(R.id.btnRegShare)
        btnPreview.setOnClickListener { needExport { buildPdf { file -> PdfShare.open(this, file) } } }
        btnDownload.setOnClickListener { needExport { withDownloadsAccess { buildPdf { file -> saveToDownloads(file) } } } }
        btnShare.setOnClickListener { needExport { buildPdf { file -> PdfShare.shareDirect(this, file) } } }

        savedInstanceState?.getString(STATE_KIND)?.let { name ->
            kind = RegisterWindow.Kind.entries.firstOrNull { it.name == name } ?: RegisterWindow.Kind.MONTH
            range = DateRangeFilter.Range(savedInstanceState.getLong(STATE_FROM), savedInstanceState.getLong(STATE_TO), wordOf(kind))
        }
        refreshRange()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_KIND, kind.name)
        outState.putLong(STATE_FROM, range.from)
        outState.putLong(STATE_TO, range.to)
    }

    override fun onResume() {
        super.onResume()
        refreshRange()
        load()
    }

    private fun wordOf(k: RegisterWindow.Kind): Int = when (k) {
        RegisterWindow.Kind.TODAY -> R.string.range_today
        RegisterWindow.Kind.YESTERDAY -> R.string.range_yesterday
        RegisterWindow.Kind.WEEK -> R.string.range_this_week
        RegisterWindow.Kind.MONTH -> R.string.range_this_month
        RegisterWindow.Kind.CUSTOM -> R.string.range_custom
    }

    private fun refreshRange() {
        val days = RegisterWindow.of(kind, range.from, range.to)
        range = DateRangeFilter.Range(days.first, days.last, wordOf(kind))
        btnRange.text = DateRangeFilter.label(this, range)
    }

    /**
     * The register names every customer, every supplier and what was paid them, so taking it out of the app asks EXPORT and
     * is written in Who did what, as the ledger report does (22 Dec 2026, BC-1872: here all three asked nothing).
     */
    private fun needExport(then: () -> Unit) {
        val p = com.innovation313.roshankhata.data.Access.Permission.EXPORT
        if (com.innovation313.roshankhata.data.Access.can(p)) then()
        else com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, p, com.innovation313.roshankhata.ui.AccessUi.what(this, p)) { _ -> then() }
    }

    /** Told once the file is made, as the ledger report is (BC-3061): a build that failed was written as an export. */
    private suspend fun logExport() = withContext(Dispatchers.IO) {
        runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, detail = "sales and purchase register") }
    }

    private fun load() {
        val r = range
        // One reading at a time: of two quick taps on the period, the older answer could land last (22 Dec 2026).
        reading?.cancel()
        reading = lifecycleScope.launch {
            val d = ReadFailed.read(this@RegisterReportActivity, retry = { load() }) {
                withContext(Dispatchers.IO) { RegisterReport.gather(this@RegisterReportActivity, dao, r.from, r.to) }
            } ?: return@launch
            render(d)
        }
    }

    private fun render(d: RegisterReport.ReportData) {
        tvSummary.text = buildString {
            append(Digits.string(resources, R.string.register_summary_sales, d.sales.size, Format.moneyLtr(d.salesTotal)))
            RegisterReport.leftOutLine(this@RegisterReportActivity, d)?.let { append("\n").append(it) }
            append("\n")
            append(Digits.string(resources, R.string.register_summary_purchases, d.purchases.size, Format.inText(RegisterReport.signed(d.purchaseTotal))))
            if (d.purchasesMissingRate > 0) {
                append("\n")
                append(Digits.quantity(resources, 
                        R.plurals.register_missing_rate,
                        d.purchasesMissingRate, d.purchasesMissingRate
                    ))
            }
        }

        val has = !d.isEmpty
        tvEmpty.visibility = if (has) View.GONE else View.VISIBLE
        // With no goods sold at all the figure left out is still said: the page of sales has a total for these days.
        tvSummary.visibility = if (has || d.leftOut.any) View.VISIBLE else View.GONE
        hasRows = has
        paintButtons()
    }

    /**
     * Preview follows the same rule as the other two: with nothing to
     * report there is nothing to preview either, and a live button that
     * opens an empty document is worse than a grey one. All three wait
     * while a PDF is being built, so a second tap does not build it twice.
     */
    private fun paintButtons() {
        val live = hasRows && !building
        for (b in listOf(btnPreview, btnDownload, btnShare)) {
            b.isEnabled = live
            b.alpha = if (live) 1f else 0.5f
        }
    }

    /** Built fresh on each tap, from the same range the screen is showing. */
    private fun buildPdf(then: (File) -> Unit) {
        if (building) return
        building = true
        paintButtons()
        Toast.makeText(this, R.string.register_generating, Toast.LENGTH_SHORT).show()
        val r = range
        lifecycleScope.launch {
            val file = try {
                withContext(Dispatchers.IO) { RegisterReport.build(this@RegisterReportActivity, dao, r.from, r.to) }
            } finally {
                building = false
                paintButtons()
            }
            if (file == null) {
                Toast.makeText(this@RegisterReportActivity, R.string.register_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            logExport()
            then(file)
        }
    }

    private fun saveToDownloads(file: File) {
        lifecycleScope.launch {
            val where = withContext(Dispatchers.IO) {
                Downloads.save(this@RegisterReportActivity, file, "application/pdf")
            }
            Toast.makeText(
                this@RegisterReportActivity,
                if (where != null) getString(R.string.report_saved_to, where)
                else getString(R.string.file_save_failed),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private companion object {
        const val STATE_KIND = "register_kind"
        const val STATE_FROM = "register_from"
        const val STATE_TO = "register_to"
    }
}
