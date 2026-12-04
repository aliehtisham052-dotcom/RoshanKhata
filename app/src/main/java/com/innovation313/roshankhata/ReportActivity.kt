package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.ui.BrandDatePickerDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.PartyPhoto
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.PdfExport
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.ui.EntryAdapter
import com.innovation313.roshankhata.ui.EntryRow
import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * A party's ledger over a chosen period.
 *
 * The distinction that matters here: the three totals describe the WINDOW, but
 * the closing balance describes the WHOLE ACCOUNT. A customer who owes 50,000
 * still owes 50,000 even if they happened to pay nothing last week — reporting
 * a period's net as though it were the balance would be a false statement, and
 * this document is shareable.
 */
class ReportActivity : BaseActivity() {

    companion object {
        const val EXTRA_PARTY_ID = "party_id"
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }

    private var partyId: Long = 0
    private var partyName: String = ""
    private var partyPhone: String? = null

    private lateinit var adapter: EntryAdapter
    private lateinit var tvRangeLabel: TextView
    private lateinit var tvTotalGave: TextView
    private lateinit var tvTotalGot: TextView
    private lateinit var tvNetChange: TextView
    private lateinit var tvClosingNote: TextView
    private lateinit var tvEmpty: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    /** Every row, chronologically, with true running balances. */
    private var allRows: List<EntryRow> = emptyList()

    /** Whole-ledger closing balance. Independent of any window. */
    private var closingBalance: Double = 0.0

    private var rangeStart: Long? = null
    private var rangeEnd: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        partyId = intent.getLongExtra(EXTRA_PARTY_ID, 0)
        if (partyId == 0L) {
            finish()
            return
        }

        tvRangeLabel = findViewById(R.id.tvRangeLabel)
        tvTotalGave = findViewById(R.id.tvTotalGave)
        tvTotalGot = findViewById(R.id.tvTotalGot)
        tvNetChange = findViewById(R.id.tvNetChange)
        tvClosingNote = findViewById(R.id.tvClosingNote)
        tvEmpty = findViewById(R.id.tvReportEmpty)

        adapter = EntryAdapter(
            onClick = { /* read-only report — tapping does nothing here */ },
            onLongClick = { /* read-only here — a report is not the place to delete */ }
        )
        val rv: RecyclerView = findViewById(R.id.rvReport)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        findViewById<ChipGroup>(R.id.chipRange).setOnCheckedStateChangeListener { _, ids ->
            when (ids.firstOrNull()) {
                R.id.chipAll -> setRange(null, null)
                R.id.chipToday -> setRange(startOfDay(System.currentTimeMillis()), null)
                // The last 7 and 30 days counting today (21 Oct 2026: "7 days ago" from midnight was 8 days).
                R.id.chipWeek -> setRange(startOfDay(System.currentTimeMillis() - 6 * DAY_MS), null)
                R.id.chipMonth -> setRange(startOfDay(System.currentTimeMillis() - 29 * DAY_MS), null)
                R.id.chipCustom -> pickCustomRange()
            }
        }

        findViewById<MaterialButton>(R.id.btnShareReport).setOnClickListener { shareReport() }

        load()
    }

    private var partyIsCustomer = true

    private fun load() {
        lifecycleScope.launch {
            dao.getParty(partyId)?.let { p ->
                partyName = p.name
                partyPhone = p.phone
                partyIsCustomer = p.isCustomer
                findViewById<TextView>(R.id.tvReportTitle).text =
                    getString(R.string.report_title, p.name)
            }
        }

        lifecycleScope.launch {
            dao.observeEntriesWithItems(partyId).collectLatest { newestFirst ->
                val oldestFirst = newestFirst.reversed()

                var running = 0.0
                allRows = oldestFirst.map { ew ->
                    val e = ew.entry
                    running += if (e.isGiven) e.amount else -e.amount
                    EntryRow(e, running, ew.orderedItems())
                }.reversed()

                // The account's true position, regardless of the window chosen.
                closingBalance = running

                render()
            }
        }
    }

    private fun setRange(start: Long?, end: Long?) {
        rangeStart = start
        rangeEnd = end
        render()
    }

    private fun pickCustomRange() {
        val cal = Calendar.getInstance()

        BrandDatePickerDialog(
            this,
            { _, y1, m1, d1 ->
                val start = Calendar.getInstance().apply {
                    set(y1, m1, d1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                BrandDatePickerDialog(
                    this,
                    { _, y2, m2, d2 ->
                        // End of the chosen day, not its start — otherwise a
                        // same-day range would show nothing, which would look
                        // like data loss rather than an off-by-one.
                        val end = Calendar.getInstance().apply {
                            set(y2, m2, d2, 23, 59, 59)
                            set(Calendar.MILLISECOND, 999)
                        }.timeInMillis

                        if (end < start) {
                            Toast.makeText(this, R.string.invalid_range, Toast.LENGTH_LONG).show()
                            return@BrandDatePickerDialog
                        }

                        setRange(start, end)
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).apply { setTitle(getString(R.string.pick_end_date)) }.show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).apply { setTitle(getString(R.string.pick_start_date)) }.show()
    }

    private fun rowsInRange(): List<EntryRow> {
        val start = rangeStart
        val end = rangeEnd

        return allRows.filter { row ->
            val t = row.entry.timestamp
            (start == null || t >= start) && (end == null || t <= end)
        }
    }

    private fun render() {
        val rows = rowsInRange()
        adapter.submit(rows)

        tvEmpty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE

        val gave = rows.filter { it.entry.isGiven }.sumOf { it.entry.amount }
        val got = rows.filter { !it.entry.isGiven }.sumOf { it.entry.amount }

        tvTotalGave.text = Format.money(gave)
        tvTotalGot.text = Format.money(got)

        // Net change is a signed figure — gave minus got, the same formula
        // the ledger's own running balance uses — so it takes the same
        // colour convention as the party balance instead of one fixed
        // colour that ignores which way the number leans: red for what is
        // owed to the shop, green for what the shop owes back, neutral
        // when the two sides cancel out.
        val net = gave - got
        tvNetChange.text = Format.money(net)
        tvNetChange.setTextColor(
            ContextCompat.getColor(
                this,
                when {
                    net > 0 -> R.color.bal_owed_to_me_on_dark
                    net < 0 -> R.color.bal_i_owe_on_dark
                    else -> R.color.white
                }
            )
        )

        tvRangeLabel.text = when {
            rangeStart == null -> getString(R.string.range_label_all)
            else -> getString(
                R.string.range_label,
                Format.dateOnly(rangeStart!!),
                Format.dateOnly(rangeEnd ?: System.currentTimeMillis())
            )
        }

        // Spell out the difference between the window and the account, so the
        // owner never mistakes one for the other.
        tvClosingNote.text = if (rangeStart == null) {
            getString(R.string.closing_note_all, Format.moneyLtr(closingBalance))
        } else {
            getString(R.string.closing_note_range, Format.moneyLtr(closingBalance))
        }
    }

    private fun shareReport() {
        val rows = rowsInRange()
        if (rows.isEmpty()) {
            Toast.makeText(this, R.string.no_entries_in_range, Toast.LENGTH_SHORT).show()
            return
        }

        // Its pages as they are made, when making takes longer than a moment (3 Nov 2026, the owner's mockup).
        val making = com.innovation313.roshankhata.ui.PdfMaking.start(this)
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                PdfExport.buildStatement(
                    context = this@ReportActivity,
                    onPage = { done, all -> making.page(done, all) },
                    partyName = partyName,
                    partyPhone = partyPhone,
                    rows = rows.map { PdfExport.StatementRow(it.entry, it.runningBalance, it.items) },
                    // What the account stood at before the earliest row
                    // printed here. Derived from that row's own running
                    // balance by undoing its entry, so it holds whichever way
                    // the list happens to be sorted, and is exactly zero on a
                    // statement that starts at the beginning of the ledger.
                    openingBalance = rows.minByOrNull { it.entry.timestamp }?.let { r ->
                        r.runningBalance - if (r.entry.isGiven) r.entry.amount else -r.entry.amount
                    } ?: 0.0,
                    // The whole account's balance, never the window's net —
                    // this PDF goes to the customer.
                    closingBalance = closingBalance,
                    isCustomer = partyIsCustomer,
                    // The promised day, said under what is owed (2 Nov 2026).
                    payBy = dao.getParty(partyId)?.harvestPromise,
                    partyIdentity = PdfExport.identityOf(this@ReportActivity, dao.getParty(partyId)),
                    businessName = BusinessProfile.businessName(this@ReportActivity),
                    paymentQr = BusinessProfile.loadQr(this@ReportActivity),
                    // Only if the owner has turned it on. Off by default.
                    partyPhoto = if (BusinessProfile.photoOnStatement(this@ReportActivity)) {
                        PartyPhoto.load(this@ReportActivity, partyId)
                    } else {
                        null
                    }
                )
            }

            if (file == null) {
                making.failed()
                Toast.makeText(this@ReportActivity, R.string.statement_failed, Toast.LENGTH_LONG)
                    .show()
                return@launch
            }

            making.done {
                com.innovation313.roshankhata.ui.PdfShare.presentStatement(
                    this@ReportActivity, file,
                    isCustomer = partyIsCustomer,
                    closingBalance = closingBalance,
                    titleRes = R.string.pdf_ready_title,
                    remake = { shareReport() },
                    sentParty = partyId
                )
            }
        }
    }

    private fun startOfDay(millis: Long): Long = DayMath.startOfDay(millis)
}
