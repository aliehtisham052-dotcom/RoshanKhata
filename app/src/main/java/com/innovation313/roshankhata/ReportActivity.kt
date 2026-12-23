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
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.MonthWindow
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.screens.balanceSideWord
import com.innovation313.roshankhata.ui.EntryAdapter
import com.innovation313.roshankhata.ui.EntryRow
import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import com.innovation313.roshankhata.ui.dot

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
        private const val STATE_PERIOD = "report_period"
        private const val STATE_START = "report_start"
        private const val STATE_END = "report_end"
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

    /** The period in force; the chips follow it (22 Dec 2026, RK-126, RK-127), and a rebuilt screen keeps it. */
    private enum class Period(val chip: Int) {
        ALL(R.id.chipAll), TODAY(R.id.chipToday), WEEK(R.id.chipWeek), MONTH(R.id.chipMonth), CUSTOM(R.id.chipCustom)
    }
    private var period = Period.ALL

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PERIOD, period.name)
        rangeStart?.let { outState.putLong(STATE_START, it) }
        rangeEnd?.let { outState.putLong(STATE_END, it) }
    }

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

        // The chips are set from [period], never by the rebuilt screen on its own: restored one by one they passed
        // through other periods on the way, and Custom opened its picker by itself.
        val restored = savedInstanceState?.getString(STATE_PERIOD)?.let { n -> Period.values().firstOrNull { it.name == n } }
        if (savedInstanceState != null && restored == Period.CUSTOM) {
            period = Period.CUSTOM
            rangeStart = savedInstanceState.getLong(STATE_START, 0L)
            rangeEnd = if (savedInstanceState.containsKey(STATE_END)) savedInstanceState.getLong(STATE_END) else null
        } else if (restored != null) {
            window(restored)
        }
        Period.values().forEach { findViewById<View>(it.chip).isSaveEnabled = false }
        showChip()
        findViewById<ChipGroup>(R.id.chipRange).setOnCheckedStateChangeListener { _, ids ->
            val p = Period.values().firstOrNull { it.chip == ids.firstOrNull() }
            // Custom is asked by its tap below, not by being chosen: chosen already, a second tap changed nothing.
            if (p != null && p != Period.CUSTOM && p != period) { window(p); render() }
        }
        findViewById<View>(R.id.chipCustom).setOnClickListener { pickCustomRange() }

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
                    getString(R.string.report_title, Format.isolate(p.name))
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

    /** A named period: its first day, open to now. */
    private fun window(p: Period) {
        val now = System.currentTimeMillis()
        period = p
        rangeEnd = null
        rangeStart = when (p) {
            Period.ALL -> null
            // The last 7 and 30 days counting today (21 Oct 2026: "7 days ago" from midnight was 8 days).
            Period.WEEK -> startOfDay(now - 6 * DAY_MS)
            Period.MONTH -> startOfDay(now - 29 * DAY_MS)
            Period.TODAY, Period.CUSTOM -> startOfDay(now)
        }
    }

    /** The chip of the period in force: after a custom range is chosen, and when its picker is left without one. */
    private fun showChip() = findViewById<ChipGroup>(R.id.chipRange).check(period.chip)

    private fun setCustom(start: Long, end: Long) {
        period = Period.CUSTOM
        rangeStart = start
        rangeEnd = end
        showChip()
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

                        setCustom(start, end)
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).apply { setTitle(getString(R.string.pick_end_date)); setOnDismissListener { showChip() } }.show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).apply { setTitle(getString(R.string.pick_start_date)); setOnDismissListener { showChip() } }.show()
    }

    private fun rowsInRange(): List<EntryRow> {
        val start = rangeStart
        // Today and the last 7 and 30 days end at now, worked out at each reading (22 Dec 2026, H5-10b), as the Khata
        // Report's do: an entry dated ahead is not in them until its time comes. All is the whole account.
        val end = if (period == Period.ALL || period == Period.CUSTOM) rangeEnd else MonthWindow.doneUpTo(rangeEnd)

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
                    Money.isPositive(net) -> R.color.red_gave_on_dark
                    Money.isNegative(net) -> R.color.bal_i_owe_on_dark
                    else -> R.color.white
                }
            )
        )
        // The side in words too, as the computer says it (22 Dec 2026, RK-010): the figure carries no sign.
        findViewById<TextView>(R.id.tvNetChangeSide).apply {
            text = sideWord(net)
            setTextColor(tvNetChange.textColors)
        }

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
        // With its side (RK-010): an advance of Rs 5,000 read exactly as a debt of Rs 5,000.
        val closing = Format.moneyLtr(closingBalance) dot sideWord(closingBalance)
        tvClosingNote.text = getString(if (rangeStart == null) R.string.closing_note_all else R.string.closing_note_range, closing)
    }

    /** "You will get" / "You will give" / "Settled": the one shared rule, as the customer's page and the computer say it. */
    private fun sideWord(balance: Double): String = getString(WordIds.string(balanceSideWord(balance)))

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
                    // balance by undoing its entry, and is exactly zero on a
                    // statement that starts at the beginning of the ledger.
                    // The LAST row of the newest-first list (22 Dec 2026, RK-013): of two entries stamped the same
                    // moment, the earliest time alone picked the later one and printed an opening that never was.
                    openingBalance = rows.lastOrNull()?.let { r ->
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
