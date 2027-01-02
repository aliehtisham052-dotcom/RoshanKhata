package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.maybeToday
import androidx.lifecycle.repeatOnLifecycle
import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.ui.ChoiceSheet
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.written
import com.innovation313.roshankhata.data.BusinessProfile
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.innovation313.roshankhata.data.QrTag
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.DuplicateDetector
import com.innovation313.roshankhata.data.VoiceEntry
import com.innovation313.roshankhata.data.VoiceLanguage
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.PartyAdapter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot

/**
 * Roshan Khata — Innovation-313
 * Home: customers and suppliers with their outstanding balances.
 */
class KhataActivity : BaseActivity() {

    companion object {
        /** The most of a customers' CSV the phone reads (17 Nov 2026, L009); past it the file is refused, never cut. */
        private const val CSV_MAX_BYTES = 16 * 1024 * 1024
        /** How long after coming back the list's first update is still "the customer just written to moving". */
        private const val RETURN_WINDOW_MS = 3000L
        /** How long after the list's first rows the day's safety copy starts ([startDailyCopy]). */
        private const val DAILY_COPY_DELAY_MS = 4_000L

        /**
         * An amount brought from the calculator (13 Oct): the next customer
         * tapped opens with an entry already filled in with it, to check and
         * save there. Never saved from here.
         */
        const val EXTRA_CARRY_AMOUNT = "carry_amount"

        /**
         * A payment a wallet or bank app announced, whose customer was not clear (PaymentVoice, 5 Nov 2026):
         * the carried amount opens as "I got" ([EXTRA_CARRY_GOT]) with the note, way of paying and reference
         * ([EXTRA_CARRY_NOTE], [EXTRA_CARRY_METHOD], [EXTRA_CARRY_REF]) on the customer the owner taps, and the
         * search box starts on the sender's name when several matched ([EXTRA_CARRY_SEARCH]). Never saved here.
         */
        const val EXTRA_CARRY_GOT = "carry_got"
        const val EXTRA_CARRY_NOTE = "carry_note"
        const val EXTRA_CARRY_METHOD = "carry_method"
        const val EXTRA_CARRY_REF = "carry_ref"
        const val EXTRA_CARRY_SEARCH = "carry_search"
    }

    /** The calculator's answer waiting for a customer, or 0 for none. */
    private var carryAmount = 0.0
    /** The carried amount came IN (a payment a wallet app announced), not the calculator's "I gave". */
    private var carryGot = false
    private var carryBar: com.google.android.material.snackbar.Snackbar? = null

    private lateinit var adapter: PartyAdapter
    private lateinit var etSearch: EditText

    /** Everything from the DB. The list on screen is a view onto this. */
    private var allParties: List<PartyWithBalance> = emptyList()

    /**
     * Whether the book has arrived from the database yet.
     *
     * [allParties] is empty for two entirely different reasons — a shop with
     * no customers in it, and a shop whose customers are still on their way —
     * and everything that reads the list treats both the same. For the
     * microphone that is not harmless: four of the owner's twenty test
     * entries were spoken in the second after opening the screen, matched
     * against nothing, and came back "no customer of that name" about
     * customers who were sitting in the book all along.
     */
    private var bookLoaded = false

    /** Who the list is to show until it has, then where Hudhud stands: his visit, whose row, and its place. */
    private var guideParty = 0L
    private var guided: com.innovation313.roshankhata.ui.HudhudGuest.Visit? = null
    private var guidedId = 0L
    private var guidedAt = -1

    /**
     * What is actually on screen after searching, filtering and sorting.
     *
     * Kept because "Select all" has to mean the rows the owner can see. A shop
     * with a thousand customers who has searched down to four expects all to
     * be four.
     */
    private var shownParties: List<PartyWithBalance> = emptyList()

    /** Customers picked for deleting. Empty means nothing is being picked. */
    private val selectedIds = mutableSetOf<Long>()

    /** True from a rebuilt screen's onCreate until the book is read and its picks are shown again. */
    private var picksRestored = false

    private lateinit var selectionBar: View
    private lateinit var tvSelectedCount: TextView
    private lateinit var btnSelectAll: com.google.android.material.button.MaterialButton

    // Newest dealing first. Sorting A-Z buried the customer just served
    // somewhere in the middle of the alphabet.
    private var sortMode = SortMode.RECENT


    /** The real figure. The view may be showing a mask over it. */

    private enum class SortMode { NAME_AZ, NAME_ZA, OWES_MOST, I_OWE_MOST, RECENT }

    /**
     * Which side of the ledger the list is showing.
     *
     * ALL is the default and shows everyone, newest dealing first — the order
     * the shop actually works in. The other two come from tapping the summary
     * boxes above the list: a shopkeeper looking at "I have to get" wants the
     * people behind that figure, not a total.
     */
    private enum class SideFilter { ALL, TO_GET, TO_GIVE, SETTLED }
    private var sideFilter = SideFilter.ALL

    // Customer vs supplier. A separate axis from the side filter (get/give):
    // the owner can ask "which suppliers do I owe" by combining the two. ALL
    // keeps everyone, as before, so nothing changes until they choose.
    private enum class TypeFilter { ALL, CUSTOMERS, SUPPLIERS }
    private var typeFilter = TypeFilter.ALL

    /**
     * Which list is on screen: tab, side and sort. When it changes the
     * owner asked for a different list, so it replaces the old one at once
     * (13 Oct). Animating the difference made the old names drift across and
     * slide away behind the new ones, which read as the list floating.
     */
    private var shownView: List<Any>? = null
    private var partyAnimator: RecyclerView.ItemAnimator? = null

    /**
     * When this screen came back into view (13 Nov 2026): the list's first update after that — the customer just
     * written to moving up — is put in place without the reorder animation, which ran into the fold-back's own
     * moving of that row and left rows lying over each other; the rows are made plain once it has landed.
     */
    private var cameBackAt = 0L
    private var resumedBefore = false
    private var customerCount = 0
    private var supplierCount = 0

    /** A tab's two lines: its name, then the count smaller and lighter. */
    private fun tabLabel(name: String, count: Int): CharSequence {
        val n = String.format(Digits.latinIn(), "%,d", count)
        val out = android.text.SpannableStringBuilder(name).append('\n')
        val start = out.length
        out.append(n)
        out.setSpan(android.text.style.RelativeSizeSpan(0.86f), start, out.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        out.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), start, out.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return out
    }

    /** The tabs show which type is on, and how many of each the book holds. */
    private fun paintTypeTabs() {
        val all = findViewById<TextView>(R.id.tabTypeAll) ?: return
        val cust = findViewById<TextView>(R.id.tabTypeCustomers) ?: return
        val supp = findViewById<TextView>(R.id.tabTypeSuppliers) ?: return
        // Name on top, count under it (13 Oct): "Customers · 1207" on one line
        // was cut to "Customers · 1..." on a phone, so the count — the point
        // of putting it there — was the part that vanished.
        all.text = tabLabel(getString(R.string.filter_account_all), customerCount + supplierCount)
        cust.text = tabLabel(getString(R.string.filter_type_customers), customerCount)
        supp.text = tabLabel(getString(R.string.filter_type_suppliers), supplierCount)
        all.isSelected = typeFilter == TypeFilter.ALL
        cust.isSelected = typeFilter == TypeFilter.CUSTOMERS
        supp.isSelected = typeFilter == TypeFilter.SUPPLIERS
        listOf(all to TypeFilter.ALL, cust to TypeFilter.CUSTOMERS, supp to TypeFilter.SUPPLIERS).forEach { (v, t) ->
            androidx.core.view.ViewCompat.setAccessibilityDelegate(v, object : androidx.core.view.AccessibilityDelegateCompat() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: androidx.core.view.accessibility.AccessibilityNodeInfoCompat) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = "android.widget.Tab"
                    info.isSelected = typeFilter == t
                }
            })
        }
    }

    private lateinit var tvTotalGet: TextView
    private lateinit var tvTotalGive: TextView
    /** Another person signed in, or the counter locked: the totals are drawn again by who may read them (H4-13). */
    private var removeLock: (() -> Unit)? = null
    private lateinit var tvPartySummary: TextView
    private lateinit var backupDot: View
    private var totalGet = 0.0
    private var totalGive = 0.0
    private var totalSettled = 0
    private lateinit var tvEmpty: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("k_sort", sortMode.name)
        outState.putString("k_side", sideFilter.name)
        outState.putString("k_type", typeFilter.name)
        // Customers ticked for deleting are not un-ticked by a turned phone (22 Dec 2026).
        if (selectedIds.isNotEmpty()) outState.putLongArray("k_picked", selectedIds.toLongArray())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        com.innovation313.roshankhata.ui.RowToScreen.send(this)
        super.onCreate(savedInstanceState)
        // The list's tab, side and order survive a rotation (8 Nov 2026 review, m92); the search already did.
        savedInstanceState?.let { b ->
            runCatching { b.getString("k_sort")?.let { sortMode = SortMode.valueOf(it) } }
            runCatching { b.getString("k_side")?.let { sideFilter = SideFilter.valueOf(it) } }
            runCatching { b.getString("k_type")?.let { typeFilter = TypeFilter.valueOf(it) } }
            b.getLongArray("k_picked")?.let { selectedIds.addAll(it.toList()); picksRestored = selectedIds.isNotEmpty() }
        }

        setContentView(R.layout.activity_khata)
        // The light header (P2, 7 Oct): a light status bar by day, dark by night.
        run {
            val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            window.statusBarColor = ContextCompat.getColor(this, R.color.header_light_top)
            androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !night
        }
        onBackPressedDispatcher.addCallback(this, selectionBack)

        // The day's ledger snapshot is started once the list has its first rows (startDailyCopy, 3 Nov 2026).
        lifecycleScope.launch(Dispatchers.IO) {
            // The voice diagnostic log is gone, but the files it already wrote
            // are still on the phones it wrote them on — spoken customer names
            // and amounts, sitting in app storage. Deleting the code does not
            // delete those, so they are cleared here, once, on the next open.
            // Cheap to leave in: after the first run there is nothing to find.
            java.io.File(applicationContext.filesDir, "voicelog").deleteRecursively()
            java.io.File(applicationContext.cacheDir, "voicelogs").deleteRecursively()
        }

        // Edge-to-edge, the mechanism proven on this very screen — now shared
        // by every screen from ScreenInsets so there is one implementation to
        // keep right instead of a copy per Activity.
        com.innovation313.roshankhata.ui.SidePane.on(this, beside = listOf(R.id.selectionBar, R.id.rvParties, R.id.shimmerParties, R.id.emptyBook, R.id.deleteStrip))
        com.innovation313.roshankhata.ui.FabDock.on(this, R.id.fabAddParty, R.id.rvParties)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        supportActionBar?.setDisplayShowTitleEnabled(false)

        // Asked now rather than on the first tap, so the microphone opens at
        // once and in the right language.
        askPhoneWhatItSpeaks()

        tvTotalGet = findViewById(R.id.tvTotalGet)
        tvTotalGive = findViewById(R.id.tvTotalGive)
        tvPartySummary = findViewById(R.id.tvPartySummary)
        backupDot = findViewById(R.id.backupDot)
        // The ⋮ menu (7 Oct): Home first, then the settings; it replaced the bottom bar.
        findViewById<View>(R.id.btnMore).setOnClickListener {
            com.innovation313.roshankhata.ui.MoreSheet.showMenu(this, it, homeFirst = true)
        }
        tvEmpty = findViewById(R.id.tvEmpty)
        // A slow phone shows placeholder rows rather than a blank page; a fast
        // one never sees them (only if the book is not in after 150 ms).
        findViewById<View>(R.id.shimmerParties).postDelayed({
            if (!bookLoaded && !isFinishing) findViewById<View>(R.id.shimmerParties).visibility = View.VISIBLE
        }, 150)

        val rv: RecyclerView = findViewById(R.id.rvParties)
        adapter = PartyAdapter(
            onClick = { party ->
                // While picking, a tap adds or removes. Otherwise it opens the
                // customer as it always did.
                if (selectedIds.isEmpty()) openParty(party) else toggleSelected(party)
            },
            onLongClick = { party -> toggleSelected(party) },
            isSelected = { id -> id in selectedIds }
        )
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        partyAnimator = rv.itemAnimator

        selectionBar = findViewById(R.id.selectionBar)

        carryAmount = intent.getDoubleExtra(EXTRA_CARRY_AMOUNT, 0.0)
        carryGot = runCatching { intent.getBooleanExtra(EXTRA_CARRY_GOT, false) }.getOrDefault(false)
        if (carryAmount > 0.0) {
            carryBar = com.google.android.material.snackbar.Snackbar.make(
                findViewById(android.R.id.content),
                getString(R.string.calc_pick_party, Format.moneyLtr(carryAmount)),
                com.google.android.material.snackbar.Snackbar.LENGTH_INDEFINITE
            ).setAction(R.string.cancel) { finish() }
                .setAnchorView(R.id.fabAddParty)
                .also { it.show() }
        }
        tvSelectedCount = findViewById(R.id.tvSelectedCount)
        btnSelectAll = findViewById(R.id.btnSelectAll)

        btnSelectAll.setOnClickListener {
            // What is on screen, not what is in the book. If the owner has
            // searched or filtered down to a handful, "all" means that handful
            // — selecting a thousand customers they cannot see would be a
            // trap, not a convenience.
            val visible = shownParties.map { it.id }
            if (selectedIds.containsAll(visible)) selectedIds.clear()
            else selectedIds.addAll(visible)
            renderSelection()
        }

        findViewById<View>(R.id.btnDeleteSelected).setOnClickListener {
            confirmDeleteSelected()
        }
        findViewById<View>(R.id.btnCloseSelection).setOnClickListener { clearSelection() }

        findViewById<View>(R.id.btnScanQr).setOnClickListener { scanCustomerCard() }

        com.innovation313.roshankhata.ui.FabRest.on(this, R.id.fabAddParty, R.id.rvParties)
        findViewById<ExtendedFloatingActionButton>(R.id.fabAddParty).setOnClickListener {
            showAddPartyChoice()
        }
        findViewById<View>(R.id.btnEmptyAdd).setOnClickListener { showAddPartyChoice() }

        etSearch = findViewById(R.id.etSearchParties)
        // While a name is typed the shop's row, tabs, totals and tools step aside for the results.
        com.innovation313.roshankhata.ui.SearchRoom.watch(etSearch, listOf(
            findViewById(R.id.businessHeaderRow), findViewById(R.id.typeTabs), findViewById(R.id.rowTotals), findViewById(R.id.rowTools)
        ))

        // No dropdown. It floated over the list while the list narrowed
        // underneath it, so the same customer appeared twice — once in a panel
        // and once in a row — and the owner had to work out which to tap. The
        // list itself is the answer; typing narrows it and the row is right
        // there.
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = render()
        })
        // A payment whose sender matched several customers: the list starts narrowed to that name.
        if (carryAmount > 0.0 && savedInstanceState == null) {
            runCatching { intent.getStringExtra(EXTRA_CARRY_SEARCH) }.getOrNull()
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { etSearch.setText(it.take(60)) }
        }

        // The shop button (11 Oct): the same sheet as Home's - the profile,
        // the Google account and every shop. It replaces the name that
        // switched shops and the person icon that edited the shop.
        findViewById<View>(R.id.businessNameTap).setOnClickListener {
            com.innovation313.roshankhata.ui.ShopSheet.show(this)
        }

        // All / Customers / Suppliers, one tap each (11 Oct).
        listOf(
            R.id.tabTypeAll to TypeFilter.ALL,
            R.id.tabTypeCustomers to TypeFilter.CUSTOMERS,
            R.id.tabTypeSuppliers to TypeFilter.SUPPLIERS
        ).forEach { (id, type) ->
            findViewById<View>(id).setOnClickListener {
                if (typeFilter != type) {
                    typeFilter = type
                    render()
                }
            }
        }

        // The backup icon opens the Backup screen (time of last backup, restore),
        // the way the owner asked — a header icon rather than a "Backup due" line.
        findViewById<MaterialButton>(R.id.btnHeaderBackup).setOnClickListener {
            startActivity(BackupActivity.connectIntent(this))
        }

        // One filter door. It opens a sheet with Account (all / clear / to-get
        // / to-give) and Type (all / customers / suppliers) together, replacing
        // the three separate header buttons that used to do these jobs.
        findViewById<MaterialButton>(R.id.btnOpenFilter).setOnClickListener { showFilterSheet() }

        // The whole-ledger report, now a SCREEN first (LedgerReportActivity):
        // totals and rows visible live, with the PDF built from there. This
        // button used to jump straight to a date dialog and a sight-unseen
        // PDF; the document is now the takeaway of a page already read.
        findViewById<MaterialButton>(R.id.btnLedgerPdf).setOnClickListener {
            startActivity(Intent(this, LedgerReportActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btnVoiceEntry).setOnClickListener { startListening() }

        findViewById<MaterialButton>(R.id.btnSortParties).apply {
            setOnClickListener { showSortDialog() }
            // An icon now; a long-press says what it is (API 26+ natively,
            // TooltipCompat makes it work from minSdk 24).
            androidx.appcompat.widget.TooltipCompat.setTooltipText(this, getString(R.string.sort))
        }

        // The two summary boxes are still filters. Tapping one shows the people
        // behind that figure; tapping it again puts everyone back. (The settled
        // box is gone; its filter now lives in the filter sheet as "clear".)
        findViewById<View>(R.id.boxTotalGet).setOnClickListener {
            sideFilter = if (sideFilter == SideFilter.TO_GET) SideFilter.ALL else SideFilter.TO_GET
            render()
        }
        findViewById<View>(R.id.boxTotalGive).setOnClickListener {
            sideFilter = if (sideFilter == SideFilter.TO_GIVE) SideFilter.ALL else SideFilter.TO_GIVE
            render()
        }

        // Show which box is doing the filtering. Without this a shortened list
        // looks like customers have gone missing rather than been narrowed.
        renderFilterState()

        // The eye (10 Nov 2026): the totals showed dots here with no way to open them. One setting with Home's
        // eye (BalancePrivacy), so the two screens always agree.
        findViewById<View>(R.id.btnEyeTotals).setOnClickListener {
            com.innovation313.roshankhata.ui.FiguresGate.eye(this) { renderPrivacy() }
        }
        renderPrivacy()
        removeLock = com.innovation313.roshankhata.ui.AccessUi.onLock { BalancePrivacy.takeBack(); renderPrivacy() }

        observeData()

        builtInLocale = com.innovation313.roshankhata.ui.LocaleRefresh.tag(this)
    }

    /**
     * The language this ledger was built in. It can be changed from this
     * screen's own menu, which leaves this instance in the back stack with
     * its old wording until it checks for itself.
     */
    private var builtInLocale: String? = null

    override fun onStart() {
        super.onStart()
        builtInLocale = com.innovation313.roshankhata.ui.LocaleRefresh
            .refresh(this, builtInLocale)
    }

    private fun observeData() {
        // Read only while the screen is on show (30 Oct 2026, the speed review): kept in the back stack under a
        // customer's page, it re-read the whole book on every save made there.
        lifecycleScope.launch { repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            dao.observePartiesWithBalance().collectLatest { list ->
                allParties = list

                // The book has arrived at least once. Until it has, this list
                // is empty for the same reason a page is blank before it is
                // printed, and the microphone must not read anything into
                // that — see startListening().
                bookLoaded = true
                findViewById<View>(R.id.shimmerParties).visibility = View.GONE

                // The two box totals: everything owed TO the shop (positive
                // balances, money to collect) and everything the shop owes OUT
                // (negative balances). Shown as two figures and never netted:
                // a number owed to one man and a number owed by another do
                // not cancel, and the header no longer pretends they do.
                // Money.isPositive / isNegative / isZero rather than > 0,
                // < 0 and == 0.0: a settled ledger can land a millionth of a
                // paisa off zero, and the three plain comparisons would put
                // that customer in a total AND leave them out of the settled
                // count, while the screen printed Rs 0 either way.
                val sums = withContext(Dispatchers.Default) {
                    var get = 0.0; var give = 0.0; var settled = 0
                    for (p in list) when {
                        Money.isPositive(p.balance) -> get += p.balance
                        Money.isNegative(p.balance) -> give -= p.balance
                        // Someone with no entry yet has settled nothing; his row says "no entry yet" (BC-2767).
                        p.isSettled -> settled++
                    }
                    Triple(get, give, settled)
                }
                totalGet = sums.first
                totalGive = sums.second
                totalSettled = sums.third
                renderTotals()
                renderPartySummary(list)
                render()
                if (picksRestored) {
                    picksRestored = false
                    // Someone gone meanwhile is not carried as picked: the count must be the rows that will go.
                    selectedIds.retainAll(list.mapTo(HashSet()) { it.id })
                    renderSelection()
                }
                startDailyCopy()

                // The search keys for this book, folded once, off the main thread (P1, 7 Oct) — see NameSearch.Key.
                // After the list is drawn, not before (3 Nov 2026, the speed work): only a typed search reads them,
                // and on a 10,000-name book folding them held back the first row. Until they are ready a search
                // matches by the plain rule (rank's fallback, the same answer), and a search already typed is
                // ranked again once they are.
                searchKeys = withContext(Dispatchers.Default) {
                    HashMap<Long, NameSearch.Key>(list.size * 2).also { m ->
                        for (p in list) m[p.id] = NameSearch.Key(p.name, p.phone)
                    }
                }
                if (etSearch.text.isNotEmpty()) render()
            }
        } }

        setupReminders()
    }

    private var dailyCopyStarted = false

    /**
     * The day's ledger snapshot (Snapshots.maybeToday), at most once a day, off the main thread. Here rather than
     * in the Application class so it runs when the ledger is actually opened, on the screen that owns the data.
     *
     * Started a few seconds AFTER the list has its first rows (3 Nov 2026, the speed work): the copy holds the
     * book's one write connection while the whole file is copied, and Room's first read of the list waits for that
     * connection to set up its change triggers. On CI's big book (196 MB) the day's first open showed its first row
     * after 3.8 s instead of 1.9 s. On AppScope, so leaving the screen does not cancel the day's copy.
     */
    private fun startDailyCopy() {
        if (dailyCopyStarted) return
        dailyCopyStarted = true
        val app = applicationContext
        com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(DAILY_COPY_DELAY_MS)
            com.innovation313.roshankhata.data.Snapshots.maybeToday(app)
            // The book's seal (Kitab ki Muhar, 4 Nov 2026): once a day while the owner keeps it on, after the copy
            // has let go of the write connection; its time-stamp requests wait on the network, never on the screen.
            com.innovation313.roshankhata.data.BookSeals.maybeToday(app)
        }
    }

    /**
     * Daily reminders (cheques due, instalments, expiring stock, backup nudge).
     * Scheduling is idempotent. On Android 13+ notifications need a runtime
     * permission — asked exactly once, and a "no" is remembered and respected.
     */
    private fun setupReminders() {
        ReminderWorker.ensureChannel(this)
        ReminderWorker.schedule(this)
        AutomationWorker.ensureChannel(this)
        AutomationWorker.schedule(this)
        // Never on a helper's read-only phone, which is told nothing (3 Nov 2026 audit, M24).
        if (!com.innovation313.roshankhata.data.ViewerMode.isOn(this)) {
            // One asker for every screen (16 Nov 2026): the reason once a week after a "no", else Android's question.
            com.innovation313.roshankhata.ui.PermissionAsk.notificationsWithReason(this)
        }
    }

    /**
     * Two ways in: pull from the phone's contacts, or type it in.
     * Manual entry is listed second but works identically — nobody is forced
     * to hand over their contact list to use the app.
     */
    private fun showAddPartyChoice() {
        val options = listOf(
            ChoiceSheet.buyers(getString(R.string.import_contacts)),
            ChoiceSheet.edit(getString(R.string.add_manually)),
            // Customers and their balances from another khata app's CSV (17 Nov 2026, L009): the computer had it alone.
            ChoiceSheet.file(getString(R.string.import_csv))
        )

        // The last import can be taken back while someone it brought in is still in the book (the owner, 22 Dec 2026).
        lifecycleScope.launch {
            val undoable = withContext(Dispatchers.IO) { runCatching { dao.lastImportCount() }.getOrDefault(0) }
            if (isFinishing || isDestroyed) return@launch
            val all = if (undoable > 0) options + ChoiceSheet.Option(getString(R.string.import_undo)) else options
            ChoiceSheet.show(this@KhataActivity, getString(R.string.add_party), all) { which ->
                when (which) {
                    0 -> importContacts.launch(Intent(this@KhataActivity, ImportContactsActivity::class.java))
                    1 -> showAddPartyDialog()
                    2 -> importCustomers()
                    3 -> undoImport()
                }
            }
        }
    }

    /** The last import's people back to the Recycle Bin ([KhataDao.undoImport]), after the count is read and a yes. */
    private fun undoImport() {
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) return
        // Who gave the PIN goes on with the write, which checks it and names him in Who did what.
        val edit = com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK
        com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, edit, com.innovation313.roshankhata.ui.AccessUi.what(this, edit)) { by ->
            lifecycleScope.launch {
                val people = withContext(Dispatchers.IO) { runCatching { dao.lastImportCount() }.getOrDefault(0) }
                if (isFinishing || isDestroyed || people == 0) return@launch
                MaterialAlertDialogBuilder(this@KhataActivity)
                    .setTitle(R.string.import_undo)
                    .setMessage(Digits.string(resources, R.string.import_undo_body, people))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.import_undo) { _, _ ->
                        lifecycleScope.launch {
                            // On the app's scope: leaving the page never cuts it, and it is one transaction in any case.
                            val done = runCatching {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { dao.undoImport(allowedBy = by) }
                            }.getOrNull()
                            if (isFinishing || isDestroyed) return@launch
                            val words = if (done == null) getString(R.string.save_failed_not_saved) else listOfNotNull(
                                Digits.string(resources, R.string.import_undone, done.first),
                                if (done.second > 0) Digits.string(resources, R.string.import_undone_left, done.second) else null
                            ).joinToString("\n\n")
                            MaterialAlertDialogBuilder(this@KhataActivity)
                                .setTitle(if (done == null) R.string.import_undo else R.string.import_undone_title)
                                .setMessage(words).setPositiveButton(R.string.ok, null).show()
                        }
                    }
                    .show()
            }
        }
    }

    /** The contacts page; its "Add manually" comes back here to the form it names (it only closed the page before). */
    private val importContacts = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result -> if (result.resultCode == ImportContactsActivity.RESULT_ADD_BY_HAND) showAddPartyDialog() }

    /** The file is read only after the gate, and nothing is written before the owner's "Bring them in". */
    private val pickCustomersCsv = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri: android.net.Uri? -> if (uri != null) readCustomersCsv(uri) }

    /**
     * Customers from another app's CSV, as the computer brings them in (17 Nov 2026, audit L009): name, phone and
     * balance become one customer each with one opening entry (EntryKind.OPENING: owed, never a sale on the import
     * day), all in one transaction ([KhataDao.importOpeningBalances], which writes the import in Who did what).
     * Bringing balances in changes the book: whoever may change it, a cashier with a manager's PIN (EDIT_BOOK), as
     * the computer's Gates.need does. Never on a helper's read-only copy.
     */
    private fun importCustomers() {
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) return
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao, com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { importCustomers() }) return
        pickCustomersCsv.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/csv",
            "application/vnd.ms-excel", "application/octet-stream", "*/*"))
    }

    private sealed class CsvRead {
        class Rows(
            val read: com.innovation313.roshankhata.data.CsvImport.Read,
            /** Who is in the book and in its bin now: what comes in hangs on whether the file's people are customers or suppliers. */
            val book: List<com.innovation313.roshankhata.data.PartyWithBalance>,
            val bin: List<com.innovation313.roshankhata.data.Party>
        ) : CsvRead()
        /** Not brought in, with the reason: an Excel file, not a list, or a balance column the file does not name. */
        class Refused(val read: com.innovation313.roshankhata.data.CsvImport.Read) : CsvRead()
        object Empty : CsvRead()
        object TooBig : CsvRead()
        /** The file, or the book beside it, could not be read. */
        object Failed : CsvRead()
    }

    private fun readCustomersCsv(uri: android.net.Uri) {
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    // Read up to the cap and no further: a phone's memory is not the computer's (16 MB of names and
                    // figures is far past any shop's list).
                    val bytes = contentResolver.openInputStream(uri)!!.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            if (out.size() > CSV_MAX_BYTES) return@runCatching CsvRead.TooBig
                        }
                        out.toByteArray()
                    }
                    // Read as the computer reads it (UTF-16 by its mark, UTF-8, else Windows-1252: BC-225), and with the
                    // column the balance came from (H2-01, H2-02): a guess is shown to the owner, never made in silence.
                    val list = com.innovation313.roshankhata.data.CsvImport.read(bytes)
                    if (list.why != null) CsvRead.Refused(list)
                    else if (list.rows.isEmpty()) CsvRead.Empty
                    else CsvRead.Rows(list, dao.observePartiesWithBalance().first(), dao.partiesHoldingImport())
                }.getOrElse { android.util.Log.w("KhataImport", "the file was not read", it); CsvRead.Failed }
            }
            if (isFinishing || isDestroyed) return@launch
            when (read) {
                is CsvRead.Rows -> askCsvKind(read)
                else -> MaterialAlertDialogBuilder(this@KhataActivity)
                    .setTitle(R.string.import_csv)
                    .setMessage(when (read) {
                        is CsvRead.Refused -> refusedWords(read.read)
                        is CsvRead.TooBig -> getString(R.string.import_csv_too_big)
                        // Permission gone, a cloud file offline, the book not read: not "no column of names" (R2a-26, BC-3112).
                        is CsvRead.Failed -> getString(R.string.import_csv_not_read)
                        else -> getString(R.string.import_csv_empty)
                    })
                    .setPositiveButton(R.string.ok, null)
                    .show()
            }
        }
    }

    /** Customers or suppliers: asked first when the file does not say (the owner, 22 Dec 2026); every one came in a customer. */
    private fun askCsvKind(file: CsvRead.Rows) {
        fun go(customers: Boolean) {
            lifecycleScope.launch {
                val incoming = withContext(Dispatchers.Default) {
                    com.innovation313.roshankhata.data.CsvImport.incoming(file.read.rows, file.book, file.bin).asKind(customers)
                }
                if (!isFinishing && !isDestroyed) showCsvPreview(incoming, file.read)
            }
        }
        if (!com.innovation313.roshankhata.data.CsvImport.asksKind(file.read.rows)) { go(true); return }
        ChoiceSheet.show(this, getString(R.string.import_ask_kind), listOf(
            ChoiceSheet.Option(getString(R.string.filter_type_customers)), ChoiceSheet.Option(getString(R.string.filter_type_suppliers))
        )) { which -> go(which == 0) }
    }

    /** Why a file is not brought in, in words that say what to do about it. */
    private fun refusedWords(read: com.innovation313.roshankhata.data.CsvImport.Read): String = when (read.why) {
        com.innovation313.roshankhata.data.CsvImport.Why.UNCLEAR_COLUMNS ->
            getString(R.string.import_columns_unclear, read.figureColumns.joinToString(", ") { Format.isolate(it) })
        com.innovation313.roshankhata.data.CsvImport.Why.EXCEL -> getString(R.string.import_is_excel)
        else -> getString(R.string.import_not_a_list)
    }

    /**
     * Before anything is written (the computer's ImportPreviewDialog): how many come in, what is to get and to give —
     * two figures, never one net — those already in the book left as they are, balances that could not be read, the
     * file's sign chosen by the owner (it flips what is shown at once), and the first and last rows with their side in
     * words. Above them all, which column of the file the balance was read from.
     */
    private fun showCsvPreview(
        incoming: com.innovation313.roshankhata.data.CsvImport.Incoming,
        read: com.innovation313.roshankhata.data.CsvImport.Read
    ) {
        val fresh = incoming.fresh
        val dp = resources.displayMetrics.density
        fun ink(id: Int) = androidx.core.content.ContextCompat.getColor(this, id)
        fun line(size: Float = 14f, colour: Int = R.color.ink, bold: Boolean = false) = TextView(this).apply {
            textSize = size
            setTextColor(ink(colour))
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, (3 * dp).toInt(), 0, (3 * dp).toInt())
        }
        val body = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            val side = (22 * dp).toInt()
            setPadding(side, (8 * dp).toInt(), side, (8 * dp).toInt())
        }
        val tvCount = line(15f, bold = true)
        // The list's own colours: money to collect is red, money owed out green (22 Dec 2026; they were the other way).
        val tvGet = line(14f, R.color.bal_owed_to_me, bold = true)
        val tvGive = line(14f, R.color.bal_i_owe, bold = true)
        val sides = read.sides
        val from = when {
            sides != null -> getString(R.string.import_balance_sides, Format.isolate(sides.first), Format.isolate(sides.second))
            else -> read.balanceFrom?.let { getString(R.string.import_balance_from, Format.isolate(it)) }
        }
        if (from != null) body.addView(line(14f, bold = true).apply { text = from })
        body.addView(tvCount); body.addView(tvGet); body.addView(tvGive)
        fun note(words: String) = body.addView(line(13f, R.color.text_muted).apply { text = words })
        fresh.count { it.isCustomer == false }.takeIf { it > 0 }?.let { note(Digits.string(resources, R.string.import_suppliers, it)) }
        if (read.totalsLeftOut > 0) note(Digits.string(resources, R.string.import_total_rows, read.totalsLeftOut))
        if (incoming.sameName > 0) note(Digits.string(resources, R.string.import_same_name, incoming.sameName))
        if (incoming.inBin.isNotEmpty()) note(Digits.string(resources, R.string.import_in_bin, incoming.inBin.size))
        if (incoming.twice.isNotEmpty()) note(getString(R.string.import_twice,
            incoming.twice.take(5).joinToString(", ") {
                val side = if (com.innovation313.roshankhata.data.Money.isPositive(it.balance)) R.string.you_will_get
                    else if (com.innovation313.roshankhata.data.Money.isNegative(it.balance)) R.string.you_will_give else R.string.settled
                "${Format.isolate(it.name)} " + Format.moneyLtr(kotlin.math.abs(it.balance)) dot getString(side)
            } +
                if (incoming.twice.size > 5) " \u2026" else ""))
        if (incoming.skipped > 0) body.addView(line(13f, R.color.text_muted).apply {
            text = Digits.string(resources, R.string.import_csv_skipped, incoming.skipped)
        })
        // Balances not read as figures come in at 0: said before anything is written (3 Nov 2026 audit, M40).
        fresh.count { it.unreadable }.takeIf { it > 0 }?.let { n ->
            body.addView(line(13f, R.color.red_gave_text, bold = true).apply { text = Digits.string(resources, R.string.import_csv_unreadable, n) })
        }
        body.addView(line(14f).apply { text = getString(R.string.import_csv_sign); setPadding(0, (10 * dp).toInt(), 0, 0) })
        val rbOwesMe = RadioButton(this).apply { id = View.generateViewId(); text = getString(R.string.import_csv_owes_me); isChecked = true }
        val rbIOwe = RadioButton(this).apply { id = View.generateViewId(); text = getString(R.string.import_csv_i_owe) }
        val group = RadioGroup(this).apply { orientation = android.widget.LinearLayout.VERTICAL; addView(rbOwesMe); addView(rbIOwe) }
        body.addView(group)
        body.addView(View(this).apply { setBackgroundColor(ink(R.color.page_line)) },
            android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, dp.toInt().coerceAtLeast(1)).apply {
                topMargin = (8 * dp).toInt(); bottomMargin = (4 * dp).toInt()
            })
        val rowsBox = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
        body.addView(rowsBox)

        fun show(rows: List<com.innovation313.roshankhata.data.CsvImport.Row>) {
            tvCount.text = Digits.quantity(resources, if (rows.isNotEmpty() && rows.all { it.isCustomer == false }) R.plurals.supplier_count else R.plurals.customer_count, rows.size, rows.size)
            tvGet.text = getString(R.string.you_will_get) + "  " + Format.moneyLtr(rows.filter { it.balance > 0 }.sumOf { it.balance })
            tvGive.text = getString(R.string.you_will_give) + "  " + Format.moneyLtr(rows.filter { it.balance < 0 }.sumOf { -it.balance })
            rowsBox.removeAllViews()
            // The last rows as well as the first: a total, or a column that slipped half way down, sits at the end.
            val few = rows.size <= 6
            fun put(some: List<com.innovation313.roshankhata.data.CsvImport.Row>) = some.forEach { r ->
                // The name on its own line above the figure: a long name beside a figure on a 360 dp phone at 150% text
                // gets a few letters' width (lessons 58, 61).
                rowsBox.addView(line(14f).apply { text = Format.name(r.name) })
                val owed = com.innovation313.roshankhata.data.Money.isPositive(r.balance)
                val owing = com.innovation313.roshankhata.data.Money.isNegative(r.balance)
                rowsBox.addView(line(13f, if (owed) R.color.bal_owed_to_me else if (owing) R.color.bal_i_owe else R.color.text_muted).apply {
                    text = listOfNotNull(
                        r.phone?.let { Format.ltr(it) },
                        Format.moneyLtr(kotlin.math.abs(r.balance)) dot
                            getString(if (owed) R.string.you_will_get else if (owing) R.string.you_will_give else R.string.settled)
                    ).dotted("  \u00B7  ")
                })
            }
            put(if (few) rows else rows.take(3))
            if (!few) {
                rowsBox.addView(line(13f, R.color.text_muted, bold = true).apply { text = getString(R.string.import_last_rows) })
                put(rows.takeLast(3))
            }
        }
        val signed = { com.innovation313.roshankhata.data.CsvImport.signed(fresh, rbOwesMe.isChecked) }
        show(signed())
        group.setOnCheckedChangeListener { _, _ -> show(signed()) }

        val scroll = android.widget.ScrollView(this).apply { addView(body) }
        com.innovation313.roshankhata.ui.TextFit.relax(scroll)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.import_csv)
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            // Wired after show(): the dialog closes once the customers are in the book; a write that fails keeps it.
            .setPositiveButton(R.string.import_csv_go, null)
            .show().also { form ->
                form.setCanceledOnTouchOutside(false)
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
                    // Every row already in the book: nothing to bring in, and no empty import in Who did what. Said, not a
                    // greyed button (lesson 10).
                    if (fresh.isEmpty()) {
                        Toast.makeText(this, Digits.string(resources, R.string.import_csv_skipped, incoming.skipped), Toast.LENGTH_LONG).show()
                        return@onSaveWrite
                    }
                    val rows = signed()
                    val note = getString(R.string.pdf_stmt_opening)
                    var added = 0
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ added = dao.importOpeningBalances(rows, note) }) {
                        if (!isFinishing && !isDestroyed) {
                            Toast.makeText(this, Digits.string(resources, R.string.import_csv_done, added), Toast.LENGTH_LONG).show()
                        }
                    })
                }
            }
    }

    private fun showAddPartyDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_add_party, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etName: EditText = view.findViewById(R.id.etName)
        val etPhone: EditText = view.findViewById(R.id.etPhone)
        val etFatherName: EditText = view.findViewById(R.id.etFatherName)
        val etVillage: EditText = view.findViewById(R.id.etVillage)
        val rbCustomer: RadioButton = view.findViewById(R.id.rbCustomer)
        val tvWarning: TextView = view.findViewById(R.id.tvAddPartyDuplicateWarning)
        val cbNoShare: CheckBox = view.findViewById(R.id.cbAddNoEntryShare)
        view.findViewById<RadioGroup>(R.id.rgType).setOnCheckedChangeListener { _, checkedId ->
            cbNoShare.visibility = if (checkedId == R.id.rbCustomer) View.VISIBLE else View.GONE
        }

        // The book, loaded once when the dialog opens rather than re-queried
        // on every keystroke — nothing in it changes while this dialog is up,
        // so one snapshot is both correct and cheap to check against.
        // An index of the book's names and numbers (24 Nov 2026, the ANR audit): matchExisting normalised every
        // name of the book on the main thread at each pause in typing. Built once, off the main thread.
        var bookSnapshot = DuplicateDetector.Index(emptyList())
        lifecycleScope.launch {
            val parties = dao.observePartiesWithBalance().first()
            bookSnapshot = withContext(Dispatchers.Default) { DuplicateDetector.Index(parties.map {
                DuplicateDetector.Candidate(
                    partyId = it.id,
                    name = it.name,
                    phone = it.phone,
                    isCustomer = it.isCustomer,
                    balance = it.balance
                )
            }) }
            // A first check right after the book loads, in case the owner
            // had already typed something while it was still on its way.
            checkAddPartyDuplicateLive(etName, etPhone, tvWarning, bookSnapshot)
        }

        // Debounced rather than checked on every single character — a quiet
        // 350ms pause after the last keystroke is enough to feel instant
        // without re-checking mid-word on every letter typed.
        val debounceHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var pendingCheck: Runnable? = null
        val liveWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                pendingCheck?.let { debounceHandler.removeCallbacks(it) }
                val check = Runnable {
                    checkAddPartyDuplicateLive(etName, etPhone, tvWarning, bookSnapshot)
                }
                pendingCheck = check
                debounceHandler.postDelayed(check, 350)
            }
        }
        etName.addTextChangedListener(liveWatcher)
        etPhone.addTextChangedListener(liveWatcher)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_party)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .show().also { form ->
              com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
              // 8 Nov 2026 review (L63): a missing name kept the form open; Back/outside ask before discarding.
              com.innovation313.roshankhata.ui.FormGuard.guard(this, form, typed = {
                  listOf(etName, etPhone, etFatherName, etVillage).any { it.text.toString().isNotBlank() }
              })
              // The cursor in the first empty box, keyboard up (8 Nov 2026, the owner's focus rule).
              com.innovation313.roshankhata.ui.FormFocus.focusFirstEmpty(listOf(etName, etPhone, etFatherName, etVillage), true, form.window)
              // The form stays until the customer is in the book (22 Dec 2026): Cancel on "already exists" used to come
              // after the form had closed, and lost all four boxes.
              var asking = false
              com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
                if (asking) return@onSaveWrite
                val name = etName.text.toString().trim()
                if (name.isEmpty()) {
                    etName.error = getString(R.string.enter_name)
                    etName.requestFocus()
                    return@onSaveWrite
                }
                val phone = etPhone.text.toString().trim().ifEmpty { null }
                val isCustomer = rbCustomer.isChecked
                val party = Party(
                    name = name,
                    phone = phone,
                    fatherName = etFatherName.text.toString().trim().ifEmpty { null },
                    village = etVillage.text.toString().trim().ifEmpty { null },
                    isCustomer = isCustomer,
                    noEntryShare = isCustomer && cbNoShare.isChecked
                )
                val write = com.innovation313.roshankhata.ui.FormGuard.Pending(write = { dao.insertPartyAudited(party) })
                asking = true
                lifecycleScope.launch {
                    // A match on the number or the name is worth raising, but
                    // it is not the app's decision.
                    //
                    // Three different things look identical from here: two
                    // different men both called Ahmad, one man whose shop and
                    // land the owner keeps as separate accounts, and the same
                    // customer entered twice by mistake. Only the shopkeeper
                    // knows which. Opening the existing account silently gets
                    // the first two wrong; creating a second one silently gets
                    // the third wrong. So it asks.
                    //
                    // The number is checked first: a man goes in as "Bilal"
                    // one week and "Bilal Bhai" the next, but the number he
                    // answers on does not change.
                    val existing = try {
                        (phone?.let { dao.findPartyByPhone(it) }) ?: dao.findPartyByName(name)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        asking = false
                        com.innovation313.roshankhata.data.AppFailures.report(e)
                        return@launch
                    }
                    if (existing == null) {
                        asking = false
                        commit(write)
                        return@launch
                    }
                    confirmDuplicate(existing, onClosed = { asking = false }) { openExisting ->
                        if (openExisting) {
                            form.dismiss()
                            openParty(existing.toRow())
                        } else commit(write)
                    }
                }
              }
            }
    }

    /**
     * The quiet, non-blocking heads-up while still typing. Save time runs
     * its own, stricter check (exact name/phone match) with a dialog that
     * actually stops the save — this one only ever informs; it never
     * disables Save or interrupts typing, because the near-match here can
     * be a false alarm the strict check at Save would not raise at all.
     */
    private fun checkAddPartyDuplicateLive(
        etName: EditText,
        etPhone: EditText,
        tvWarning: TextView,
        book: DuplicateDetector.Index
    ) {
        val name = etName.text.toString().trim()
        val phone = etPhone.text.toString().trim().ifEmpty { null }
        val match = book.match(name, phone)

        if (match == null) {
            tvWarning.visibility = View.GONE
            return
        }

        tvWarning.text = match.phone?.let {
            getString(R.string.add_party_duplicate_with_phone, Format.isolate(match.name), Format.ltr(it))
        } ?: getString(R.string.add_party_duplicate_name_only, Format.isolate(match.name))
        tvWarning.visibility = View.VISIBLE
    }

    /**
     * Ask whether a near-match is the same customer.
     *
     * Shows the number alongside the name, because that is what tells two
     * Ahmads apart at a glance — and the shopkeeper reading it already knows
     * which of theirs is which.
     */
    private fun confirmDuplicate(existing: Party, onClosed: () -> Unit, onChoice: (openExisting: Boolean) -> Unit) {
        // Each sealed in its own direction: an English name or a number inside an Urdu sentence kept its order.
        val name = Format.isolate(existing.name)
        val detail = existing.phone?.let { "$name\n${Format.ltr(it)}" } ?: name

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.party_exists_title)
            .setMessage(getString(R.string.party_exists_message, detail))
            .setPositiveButton(R.string.open_existing) { _, _ -> onChoice(true) }
            .setNegativeButton(R.string.create_new_anyway) { _, _ -> onChoice(false) }
            .setNeutralButton(R.string.cancel, null)
            .setOnDismissListener { onClosed() }
            .show()
    }

    /** The list row shape, for a party fetched on its own. */
    private fun Party.toRow() = PartyWithBalance(
        id = id,
        name = name,
        phone = phone,
        isCustomer = isCustomer,
        photoPath = photoPath,
        creditLimit = creditLimit,
        // Filled in by the detail screen from the ledger itself; these are
        // only here because the row type carries them.
        balance = 0.0,
        lastActivity = 0L
    )

    /**
     * Scan a customer's card and open their ledger.
     *
     * The scanner is Google Play services' own — its UI, its camera session,
     * its models — which is why this app still declares no camera permission.
     * The trade is stated in the failure message: a phone without Play
     * services cannot scan, and is told so instead of shown nothing.
     *
     * Three outcomes, each with its own words:
     * - a card of ours whose customer is on the books → their ledger opens.
     * - a QR that is not ours (a payment code, a link, another shop's card)
     *   → "not a customer card". QrTag decides this, and its tests hold the
     *   line: a near-miss on an identity is a miss.
     * - a card of ours with no living customer — deleted, or another phone's
     *   book → "no customer answers to it". Distinct from the second case,
     *   because the owner holding a card they themselves issued deserves to
     *   know the card is fine and the customer is what's missing.
     *
     * Cancelling the scanner is not an outcome and says nothing.
     */
    private fun scanCustomerCard() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { barcode ->
                val token = QrTag.parse(barcode.rawValue)
                if (token == null) {
                    Toast.makeText(this, R.string.qr_not_ours, Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }
                lifecycleScope.launch {
                    val party = withContext(Dispatchers.IO) { dao.partyByQrToken(token) }
                    if (party == null) {
                        Toast.makeText(
                            this@KhataActivity, R.string.qr_no_customer, Toast.LENGTH_LONG
                        ).show()
                    } else {
                        startActivity(
                            Intent(this@KhataActivity, PartyDetailActivity::class.java)
                                .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, party.id)
                        )
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, R.string.qr_scan_failed, Toast.LENGTH_LONG).show()
            }
    }

    /** Add or drop one customer from the selection. */
    private fun toggleSelected(party: PartyWithBalance) {
        if (!selectedIds.remove(party.id)) selectedIds.add(party.id)
        renderSelection()
    }

    /** The bar, the count, and the rows, kept saying the same thing. */
    private fun renderSelection() {
        val picking = selectedIds.isNotEmpty()
        selectionBack.isEnabled = picking
        selectionBar.visibility = if (picking) View.VISIBLE else View.GONE
        // The one action alone across the foot while choosing (10 Nov 2026); Add party steps aside meanwhile.
        // A helper's read-only phone has no delete button (ViewerMode), so no empty strip either.
        val delete = findViewById<com.google.android.material.button.MaterialButton>(R.id.btnDeleteSelected)
        findViewById<View>(R.id.deleteStrip).visibility =
            if (picking && delete.visibility != View.GONE) View.VISIBLE else View.GONE
        findViewById<ExtendedFloatingActionButton>(R.id.fabAddParty).apply {
            if (picking) hide() else if (allParties.isNotEmpty()) show()
        }
        if (picking) {
            delete.text = Digits.string(resources, R.string.move_selected_to_bin, selectedIds.size)
            tvSelectedCount.text = Digits.quantity(resources, R.plurals.n_selected, selectedIds.size, selectedIds.size)
            val visible = shownParties.map { it.id }
            btnSelectAll.setText(
                if (visible.isNotEmpty() && selectedIds.containsAll(visible)) R.string.clear_all
                else R.string.select_all
            )
        }
        adapter.notifyDataSetChanged()
    }

    /** Leave selection without deleting anything. */
    private fun clearSelection() {
        if (selectedIds.isEmpty()) return
        selectedIds.clear()
        renderSelection()
    }

    // Back gets out of a selection before it leaves the screen. Someone who
    // has picked forty customers and wants out should not have to tap forty
    // times or risk the Delete button to escape.
    /**
     * Back handling that works on every Android version. On Android 16+ an app
     * targeting API 36 never receives onBackPressed(), so an override there is
     * silently skipped. This callback goes through the OnBackPressedDispatcher
     * instead, and it is enabled only while there is something for Back to undo,
     * so predictive back (13+) knows when Back will leave the screen.
     */
    private val selectionBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = clearSelection()
    }

    /**
     * Deleting is never destructive — everything goes to the Recycle Bin,
     * entries and all, and can be restored for thirty days.
     *
     * The confirmation says how many, and says what they are worth. A ledger's
     * worst loss is not a deleted row, it is quietly losing sight of money
     * owed: remove a customer who owes eighty thousand and the shop's totals
     * simply drop by eighty thousand, with nothing on screen to say why. Both
     * directions are named separately, because money owed *to* someone is the
     * more serious of the two to forget — that one is somebody else's.
     */
    private fun confirmDeleteSelected() {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { confirmDeleteSelected() }) return
        val picked = allParties.filter { it.id in selectedIds }
        if (picked.isEmpty()) return

        val sides = com.innovation313.roshankhata.data.PartyTotals.of(picked.map { it.balance })
        val toCollect = sides.get
        val toPay = sides.give
        val owing = picked.count { Money.isNotZero(it.balance) }

        val message = buildString {
            append(Digits.quantity(resources, 
                R.plurals.delete_parties_confirm, picked.size, picked.size
            ))
            if (owing > 0) {
                append("\n\n")
                append(
                    Digits.quantity(resources, 
                        R.plurals.delete_parties_owing,
                        owing,
                        owing,
                        Format.moneyLtr(toCollect),
                        Format.moneyLtr(toPay)
                    )
                )
            }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(Digits.quantity(resources, R.plurals.delete_parties_title, picked.size, picked.size))
            .setMessage(message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    // All-or-nothing inside one transaction, under one
                    // timestamp: a crash partway leaves the ledger untouched,
                    // and a restore brings back exactly what one delete took.
                    // A customer with posted counter tickets stays (22 Oct 2026, the review): said by name.
                    var kept: List<Long> = emptyList()
                    // Not written (told already): the choice stays, to try again (BC-3100).
                    if (!AppScope.written { kept = dao.softDeleteParties(picked.map { it.id }) }) return@launch
                    clearSelection()
                    if (kept.isNotEmpty()) {
                        val names = picked.filter { it.id in kept }.joinToString(", ") { androidx.core.text.BidiFormatter.getInstance().unicodeWrap(it.name) }
                        MaterialAlertDialogBuilder(this@KhataActivity)
                            .setTitle(R.string.entry_linked_title)
                            .setMessage(getString(R.string.party_has_tickets, names))
                            .setPositiveButton(R.string.ok, null)
                            .show()
                    } else {
                        Toast.makeText(this@KhataActivity, R.string.moved_to_bin, Toast.LENGTH_SHORT)
                            .show()
                    }
                }
            }
            .show()
    }

    /**
     * Filter, then sort. Search matches name or number — and the number match
     * strips separators from both sides, so "3001234" finds "0300-123 4567"
     * the way a person would expect it to.
     */
    /** The last query rendered, so the list jumps to the top only when the typing changed. */
    private var lastQuery = ""

    /** Every live customer's name, prepared for search once per book (P1). */
    private var searchKeys: Map<Long, NameSearch.Key> = emptyMap()

    /** The render in flight; a new keystroke cancels the last one's work. */
    private var renderJob: kotlinx.coroutines.Job? = null

    /**
     * Filtering, ranking and sorting the book happen OFF the main thread (P1
     * of the scaling work, 7 Oct). On the owner's 1,205 customers this took a
     * few milliseconds a keystroke; on ten thousand it held the keyboard.
     * The main thread now only hands the list to the adapter.
     */
    private fun render() {
        val q = NameSearch.Query(etSearch.text.toString())
        val book = allParties
        val keys = searchKeys
        val side = sideFilter
        val type = typeFilter
        val sort = sortMode
        renderJob?.cancel()
        renderJob = lifecycleScope.launch {
            val sorted = withContext(Dispatchers.Default) {
                rank(book, keys, q, side, type, sort)
            }
            show(sorted, q.text, listOf(type, side, sort))
        }
    }

    private fun rank(
        allParties: List<PartyWithBalance>,
        keys: Map<Long, NameSearch.Key>,
        q: NameSearch.Query,
        sideFilter: SideFilter,
        typeFilter: TypeFilter,
        sortMode: SortMode
    ): List<PartyWithBalance> {
        val query = q.text
        val filtered = if (q.isEmpty) {
            allParties
        } else {
            allParties.filter { p ->
                val k = keys[p.id]
                if (k != null) NameSearch.matches(k, q) else NameSearch.matches(p.name, p.phone, query)
            }
        }

        // The side, if one is chosen. Settled sits as its own choice
        // now rather than only falling out of the other two by elimination —
        // the owner asked to be able to see exactly who is at zero, not just
        // infer it from who is missing from the other two lists.
        val bySide = when (sideFilter) {
            SideFilter.ALL -> filtered
            SideFilter.TO_GET -> filtered.filter { Money.isPositive(it.balance) }
            SideFilter.TO_GIVE -> filtered.filter { Money.isNegative(it.balance) }
            // The one the owner would notice first: a customer who has
            // squared up belongs here, and a residue too small to pay was
            // keeping them out.
            // By the count's own rule (R2a-25, BC-3112): "3 settled" stood over 8 rows, five with no entry yet.
            SideFilter.SETTLED -> filtered.filter { it.isSettled }
        }

        // Then customer vs supplier, if one is chosen. Independent of the side
        // above, so "suppliers I owe" is side=TO_GIVE + type=SUPPLIERS.
        val byType = when (typeFilter) {
            TypeFilter.ALL -> bySide
            TypeFilter.CUSTOMERS -> bySide.filter { it.isCustomer }
            TypeFilter.SUPPLIERS -> bySide.filter { !it.isCustomer }
        }

        return if (query.isNotEmpty()) {
            // While searching, the chosen sort steps aside for relevance —
            // by the same rule the contacts screen uses.
            byType.sortedWith(
                compareBy<PartyWithBalance> { p ->
                    val k = keys[p.id]
                    if (k != null) NameSearch.rank(k, q) else NameSearch.rank(p.name, query)
                }.thenBy { keys[it.id]?.lower ?: it.name.lowercase() }
            )
        } else when (sortMode) {
            SortMode.NAME_AZ -> com.innovation313.roshankhata.data.NameOrder.sortedBy(byType) { it.name }
            SortMode.NAME_ZA -> com.innovation313.roshankhata.data.NameOrder.sortedByDescending(byType) { it.name }
            // "Owes me most" means the largest positive balance at the top.
            SortMode.OWES_MOST -> byType.sortedByDescending { it.balance }
            // "I owe most" is the mirror: the most negative balance first.
            SortMode.I_OWE_MOST -> byType.sortedBy { it.balance }
            SortMode.RECENT -> byType.sortedByDescending { it.lastActivity }
        }
    }

    /** The ranked list, back on the main thread. */
    private fun show(sorted: List<PartyWithBalance>, query: String, view: List<Any>) {
        shownParties = sorted
        val rv = findViewById<RecyclerView>(R.id.rvParties)
        val swap = shownView != null && shownView != view
        shownView = view
        val justBack = android.os.SystemClock.uptimeMillis() - cameBackAt < RETURN_WINDOW_MS
        // A new list: no moves or fades. The same list updated (a balance, a
        // new entry): the usual gentle animation, put back here — except the
        // first update after coming back from a customer (cameBackAt).
        rv.itemAnimator = if (swap || justBack) null else partyAnimator
        // A typed search starts at the top (7 Oct). submitList keeps whatever
        // scroll the list had, so the best match — now ranked first — could
        // sit above the viewport while the owner read the third-best.
        val scrollUp = query.isNotEmpty() && query != lastQuery
        lastQuery = query
        // His row moved or left the list (a search, a sort): he goes too.
        if (guided != null && sorted.getOrNull(guidedAt)?.id != guidedId) guided?.end()
        adapter.submitList(sorted) {
            if (scrollUp || swap) rv.scrollToPosition(0)
            // The update landed while the fold-back may still be running: every row plain once it is over.
            if (justBack) com.innovation313.roshankhata.ui.RowToScreen.settle(rv)
        }
        renderFilterState()
        paintTypeTabs()

        val bookEmpty = allParties.isEmpty()
        findViewById<View>(R.id.emptyBook).visibility =
            if (bookEmpty || sorted.isEmpty()) View.VISIBLE else View.GONE
        // An empty book: Hudhud stands where the icon was, above the first button (31 Dec 2026).
        com.innovation313.roshankhata.ui.HudhudGuest.empty(this, findViewById(R.id.emptyBook), findViewById(R.id.emptyBookIcon), bookLoaded && bookEmpty)
        // The icon and the Add button belong to an empty book; a search
        // with no match gets the plain line only.
        findViewById<View>(R.id.btnEmptyAdd).visibility = if (bookEmpty) View.VISIBLE else View.GONE
        // One Add Party at a time: on an empty book the card's button is the
        // action, and the floating one underneath it read as a second copy
        // (the owner's screenshot, 10 Oct). It returns with the first row.
        findViewById<ExtendedFloatingActionButton>(R.id.fabAddParty).apply {
            if (bookEmpty) hide() else show()
        }
        tvEmpty.setText(when {
            bookEmpty -> R.string.no_parties_yet
            // Nothing was searched for: it is the tab, the side or the days that left the list empty.
            query.isEmpty() -> R.string.filter_nothing_found
            else -> R.string.no_matching_parties
        })
    }

    /** Hudhud's sheet closed after an answer about customer [id]: the list, if it is on show and holds the row, points to it. */
    fun guideToParty(id: Long) {
        if (id <= 0L || !bookLoaded || selectedIds.isNotEmpty() || isFinishing || isDestroyed) return
        val rv = findViewById<RecyclerView>(R.id.rvParties)
        rv.post {
            if (isFinishing || isDestroyed || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return@post
            guided?.end()
            guideParty = id
            guideTo(rv, shownParties)
        }
    }

    /** The row asked for, once: brought to the top, lit, and Hudhud on its edge; nothing when it is not in the list. */
    private fun guideTo(rv: RecyclerView, sorted: List<PartyWithBalance>) {
        val id = guideParty
        guideParty = 0L
        val at = sorted.indexOfFirst { it.id == id }
        if (at < 0 || isFinishing || isDestroyed) return
        guidedId = id
        guidedAt = at
        guided = com.innovation313.roshankhata.ui.HudhudGuest.guide(this, rv, at) { guided = null }
    }

    /**
     * Dim whichever boxes are not filtering. Fading the others is quieter
     * than outlining the active one, and it reads at a glance: one box
     * bright, the list belongs to it.
     */
    private fun renderFilterState() {
        val get = findViewById<View>(R.id.boxTotalGet) ?: return
        val give = findViewById<View>(R.id.boxTotalGive) ?: return
        val dim = 0.45f
        when (sideFilter) {
            SideFilter.ALL -> { get.alpha = 1f; give.alpha = 1f }
            SideFilter.TO_GET -> { get.alpha = 1f; give.alpha = dim }
            SideFilter.TO_GIVE -> { get.alpha = dim; give.alpha = 1f }
            // Settled is chosen from the filter sheet now, not a box; dim both
            // so it is clear the list has been narrowed to zero-balance accounts.
            SideFilter.SETTLED -> { get.alpha = dim; give.alpha = dim }
        }
        // The fade alone said nothing to TalkBack: each box is a button, and says when the list is its own.
        for ((box, on) in listOf(get to (sideFilter == SideFilter.TO_GET), give to (sideFilter == SideFilter.TO_GIVE))) {
            box.isSelected = on
            androidx.core.view.ViewCompat.setStateDescription(box, if (on) getString(R.string.state_selected) else null)
        }
    }

    /**
     * Customer / supplier / all — the second filter axis, kept as its own
     * simple chooser (the same single-choice pattern as sort) rather than a
     * heavier sheet. The button's own label shows the current choice so the
     * owner can see at a glance that a filter is on.
     */
    /**
     * The filter sheet. Account (which side of the ledger) and Type (customer
     * or supplier) chosen together in one sheet — the arrangement the owner
     * asked for, replacing the three loose header buttons. The chips start on
     * the current selection, so opening the sheet shows what is already active;
     * the choices are applied only when Apply is tapped, so half-made changes
     * never disturb the list underneath.
     */
    private fun showFilterSheet() {
        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.sheet_filter, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        sheet.setContentView(view)

        fun col(id: Int) = ContextCompat.getColor(this, id)
        val chosenFill = col(R.color.button_green)
        val chosenEdge = col(R.color.accent_edge)
        val chosenInk = col(R.color.accent_ink)
        val strokePx = (1.5f * resources.displayMetrics.density).toInt()

        // How an option looks when it is NOT chosen: the colours of the thing
        // it filters for. Chosen, every option looks the same — the chosen green,
        // dark words — so the eye finds the active one in both groups at once.
        data class Look(val fill: Int, val text: Int, val edge: Int)
        fun paint(b: MaterialButton, chosen: Boolean, idle: Look) {
            b.backgroundTintList = android.content.res.ColorStateList.valueOf(if (chosen) chosenFill else idle.fill)
            b.strokeColor = android.content.res.ColorStateList.valueOf(if (chosen) chosenEdge else idle.edge)
            b.strokeWidth = strokePx
            b.setTextColor(if (chosen) chosenInk else idle.text)
            b.iconTint = android.content.res.ColorStateList.valueOf(if (chosen) chosenInk else idle.text)
            b.isSelected = chosen
        }

        // Account: All / Clear / I have to give / I have to get.
        // "Clear" means a clear account — the parties standing at zero
        // (SETTLED). It was once wired to ALL, so choosing it changed
        // nothing on the list; the owner found it. Each tile now stands for
        // exactly one filter.
        val neutral = Look(col(R.color.summary_settled_bg), col(R.color.ink), col(R.color.filter_neutral_stroke))
        val accountOpts = listOf(
            Triple(R.id.optAccAll, SideFilter.ALL, neutral),
            Triple(R.id.optAccClear, SideFilter.SETTLED, neutral),
            Triple(R.id.optAccGive, SideFilter.TO_GIVE,
                Look(col(R.color.summary_give_bg), col(R.color.bal_i_owe), col(R.color.filter_give_stroke))),
            Triple(R.id.optAccGet, SideFilter.TO_GET,
                Look(col(R.color.summary_get_bg), col(R.color.bal_owed_to_me), col(R.color.filter_get_stroke)))
        )
        var pickedSide = sideFilter
        fun paintAccount() = accountOpts.forEach { (id, side, look) ->
            paint(view.findViewById(id), side == pickedSide, look)
        }
        accountOpts.forEach { (id, side, _) ->
            view.findViewById<MaterialButton>(id).setOnClickListener {
                pickedSide = side
                paintAccount()
            }
        }
        paintAccount()

        // Type: one segmented control. Unchosen segments are plain text on
        // the pale green track (brand_green_text: 6.75:1 by day, and by night too — brand_green stayed dark on the
        // night track, 1.69:1, 31 Oct 2026).
        val segIdle = Look(android.graphics.Color.TRANSPARENT, col(R.color.brand_green_text), android.graphics.Color.TRANSPARENT)
        val typeOpts = listOf(
            R.id.optTypeAll to TypeFilter.ALL,
            R.id.optTypeCustomers to TypeFilter.CUSTOMERS,
            R.id.optTypeSuppliers to TypeFilter.SUPPLIERS
        )
        var pickedType = typeFilter
        fun paintType() = typeOpts.forEach { (id, t) ->
            paint(view.findViewById(id), t == pickedType, segIdle)
        }
        typeOpts.forEach { (id, t) ->
            view.findViewById<MaterialButton>(id).setOnClickListener {
                pickedType = t
                paintType()
            }
        }
        paintType()

        // Choices apply only on Apply, so half-made changes never disturb
        // the list underneath.
        view.findViewById<MaterialButton>(R.id.btnApplyFilter).setOnClickListener {
            sideFilter = pickedSide
            typeFilter = pickedType
            render()
            sheet.dismiss()
        }

        // Opened whole (22 Dec 2026, RK-188): half open, its last tiles were under the fold at large text.
        sheet.behavior.skipCollapsed = true
        sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        sheet.show()
    }

    private fun showSortDialog() {
        val options = arrayOf(
            getString(R.string.sort_name_az),
            getString(R.string.sort_name_za),
            getString(R.string.sort_owes_most),
            getString(R.string.sort_i_owe_most),
            getString(R.string.sort_recent_activity)
        )

        // The chooser sheet (10 Oct): each order with its own tile and a line
        // on what it puts at the top. Same order as SortMode.
        val hints = intArrayOf(
            R.string.sort_name_az_hint, R.string.sort_name_za_hint, R.string.sort_owes_most_hint,
            R.string.sort_i_owe_most_hint, R.string.sort_recent_activity_hint
        )
        val choices = options.mapIndexed { i, label ->
            when (i) {
                0 -> ChoiceSheet.Option(label, getString(hints[i]), glyph = getString(R.string.sort_glyph_az), glyphSp = 13f)
                1 -> ChoiceSheet.Option(label, getString(hints[i]), glyph = getString(R.string.sort_glyph_za), glyphSp = 13f)
                2 -> ChoiceSheet.Option(label, getString(hints[i]), icon = R.drawable.ic_arrow_got,
                    iconTint = R.color.bal_owed_to_me, tile = R.color.summary_get_bg)
                3 -> ChoiceSheet.Option(label, getString(hints[i]), icon = R.drawable.ic_arrow_gave,
                    iconTint = R.color.bal_i_owe, tile = R.color.summary_give_bg)
                else -> ChoiceSheet.Option(label, getString(hints[i]), icon = R.drawable.ic_calendar,
                    iconTint = R.color.tile_insights_fg, tile = R.color.tile_insights_bg)
            }
        }
        ChoiceSheet.show(this, getString(R.string.sort_by), choices, sortMode.ordinal) { which ->
            sortMode = SortMode.values()[which]
            render()
        }
    }

    /** A cashier's look at the shop's totals ends as the screen is left (H4-13): before the next one draws its own. */
    override fun onPause() {
        BalancePrivacy.takeBack()
        super.onPause()
    }

    override fun onDestroy() {
        removeLock?.invoke()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (resumedBefore) cameBackAt = android.os.SystemClock.uptimeMillis()
        resumedBefore = true
        // A row that grew into a ledger is shown again even if its fold-back was cut short.
        com.innovation313.roshankhata.ui.RowToScreen.settle(findViewById(R.id.rvParties))
        // Balance hidden or shown on Home while this screen sat in the back
        // stack: follow it now, since this screen has no eye of its own.
        renderPrivacy()

        // The business name is re-read here, not just in onCreate. Editing it
        // happens one tap away in Profile, and coming back from Profile
        // resumes this screen rather than recreating it — so a name set there
        // stayed invisible here until the app was restarted, which read as
        // "the app ignored what I saved".
        findViewById<TextView>(R.id.tvBusinessName).apply {
            val saved = BusinessProfile.businessName(this@KhataActivity)
            text = if (saved.isNullOrBlank()) getString(R.string.app_name) else saved
        }
        findViewById<android.widget.ImageView>(R.id.ivBusinessLogo)?.let {
            com.innovation313.roshankhata.ui.ShopSheet.paintLogo(this, it, 8f)
        }

        // Returning from the Backup screen changes the backup age but not the
        // ledger, so the flow that builds the summary line never fires. Repaint
        // it here or the figure stays stale exactly when it just became true.
        paintSummary()
    }

    /**
     * Show the net balance, or a mask over it.
     *
     * This runs on every update, not just on the tap — so a balance that
     * changes while hidden STAYS hidden. Revealing the figure the moment an
     * entry lands would defeat the whole point, and it would do so at the exact
     * moment the owner is holding the phone where someone can see it.
     */
    /**
     * Fill the two summary boxes. Called from BOTH the party-list stream (which
     * has just computed the totals) and renderPrivacy (for the eye toggle). An
     * earlier version only filled them from the old net-balance stream, which
     * ran BEFORE the party list had set the totals, and left the boxes at zero;
     * that stream is gone with the net figure it existed for.
     */
    /**
     * One line under the search: total customers, and how many with an
     * outstanding balance have gone quiet for 30+ days — the ones worth a
     * reminder. Both counts come straight from the live list, so they always
     * agree with what's on screen.
     */
    private fun renderPartySummary(list: List<com.innovation313.roshankhata.data.PartyWithBalance>) {
        val count = list.size
        val suppliers = list.count { !it.isCustomer }
        customerCount = count - suppliers
        supplierCount = suppliers
        paintTypeTabs()
        val cutoff = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        val overdue = list.count { Money.isPositive(it.balance) && it.lastActivity in 1 until cutoff }

        // Counts go through Digits, not getQuantityString, so that Bengali,
        // Sindhi and Persian read 1205 in the same 0-9 the amounts use.
        // Customers and suppliers counted apart (11 Oct): "1206 customers"
        // counted the suppliers in too.
        val customersOnly = count - suppliers
        val countText = Digits.quantity(resources, R.plurals.customer_count, customersOnly, customersOnly) wideDot
            (if (suppliers > 0) Digits.quantity(resources, R.plurals.supplier_count, suppliers, suppliers) else null)
        val withCount = if (overdue > 0) {
            Digits.quantity(
                resources, R.plurals.summary_with_overdue, overdue, countText, overdue
            )
        } else {
            countText
        }

        // The settled count used to have its own box up top; it lives on this
        // line now. totalSettled is counted over the whole book. When every
        // customer is settled, showing "1165 customers · 1165 settled" repeats
        // the same number and reads badly — so say "all settled" instead; show
        // a figure only when some (but not all) are settled.
        val base = when {
            totalSettled == 0 -> withCount
            count > 0 && totalSettled >= count ->
                withCount wideDot getString(R.string.all_settled)
            else ->
                withCount wideDot Digits.string(resources, R.string.settled_count, totalSettled)
        }

        // Backup rides here again, and the reversal is deliberate. It was
        // moved off this line to a header icon at the owner's own request —
        // but three things have changed since. There are two shops now, so
        // "is it backed up" became "WHICH shop is backed up", which an icon
        // cannot answer. The weekly nudge turned out to be unreliable for
        // months, because the manual Drive button never recorded that it had
        // run. And the ledger lives only on this phone, so a backup is not a
        // feature here, it is the whole safety net.
        //
        tvPartySummary.text = base
    }

    /**
     * Paint the backup age, beside the balance.
     *
     * Separate from building the summary because the two change at different
     * moments. The counts change when the book changes; the backup age changes
     * when the owner backs up — which happens on ANOTHER screen, and returning
     * from it does not touch the ledger, so the flow that builds the summary
     * never fires. That is why the figure was missing after a backup as well
     * as before one. onResume calls this, and only this.
     *
     * TODAY SHOWS THE CLOCK TIME, not the word "today". Between a morning
     * backup and an evening one, "today" is the one answer that does not
     * settle the question actually being asked — is what I wrote an hour ago
     * safe? A time answers that; a day does not. Older than today the reverse
     * holds, and nobody needs the minute a backup was taken last week.
     *
     * Quiet while it is fresh, gold and bold at a week or never: a warning
     * that always looks the same stops being read.
     */
    /** The backup time last painted; a newer one flashes "Backed up ✓" (2 Oct). */
    private var paintedBackupAt: Long? = null

    private fun paintSummary() {
        // The words live on the Home header (BackupAge). Here the whole
        // message is a red dot on the backup button: there when the backup
        // is a week old or has never been taken, gone when it is fresh. A
        // backup just taken flashes "Backed up ✓" on the summary line once.
        val line = com.innovation313.roshankhata.data.BackupAge.line(this)
        val last = line.at
        val justBackedUp = paintedBackupAt != null && last > (paintedBackupAt ?: 0L)
        paintedBackupAt = last
        backupDot.visibility = if (line.stale) View.VISIBLE else View.GONE
        if (justBackedUp) {
            val before = tvPartySummary.text
            com.innovation313.roshankhata.ui.Motion.flashSaved(tvPartySummary, getString(R.string.backup_saved_flash)) {
                tvPartySummary.text = before
            }
        }
    }

    private fun renderTotals() {
        val hidden = BalancePrivacy.totalsHidden(this)
        tvTotalGet.text = if (hidden) BalancePrivacy.MASK else Format.money(totalGet)
        tvTotalGive.text = if (hidden) BalancePrivacy.MASK else Format.money(totalGive)
    }

    /**
     * The two boxes, masked or not. The toggle itself lives on Home; this
     * screen only follows the saved choice.
     */
    private fun renderPrivacy() {
        renderTotals()
        val hidden = BalancePrivacy.totalsHidden(this)
        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnEyeTotals).apply {
            setIconResource(if (hidden) R.drawable.ic_eye_closed else R.drawable.ic_eye_open)
            // What a tap will do, read aloud and on a long press.
            contentDescription = getString(if (hidden) R.string.show_balance else R.string.hide_balance)
            androidx.core.view.ViewCompat.setTooltipText(this, contentDescription)
        }
    }

    /** "I gave" or "I got", asked where neither was said: the entry form has no way to change it (R2a-24, BC-3112). */
    private fun askSide(name: String, go: (Boolean) -> Unit) {
        ChoiceSheet.show(this, Format.isolate(name), listOf(
            ChoiceSheet.Option(getString(R.string.i_gave), icon = R.drawable.ic_arrow_gave, iconTint = R.color.bal_owed_to_me, tile = R.color.summary_get_bg),
            ChoiceSheet.Option(getString(R.string.i_got), icon = R.drawable.ic_arrow_got, iconTint = R.color.bal_i_owe, tile = R.color.summary_give_bg)
        )) { which -> go(which == 0) }
    }

    /**
     * One way into a party's ledger.
     *
     * Two paths to the same screen would eventually drift apart — one gaining a
     * check or an extra the other lacked — and the difference would show up as a
     * bug nobody could reproduce, because it would depend on how the owner got
     * there.
     */
    private fun openParty(party: PartyWithBalance) {
        val intent = Intent(this, PartyDetailActivity::class.java)
            .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, party.id)
        if (carryAmount > 0.0) {
            // From the calculator: which way it went is asked here (R2a-24, BC-3112), since the form cannot be switched
            // and 500 received opened as "I gave"; back from the form returns to the calculator rather than to this list.
            if (!carryGot) {
                askSide(party.name) { given ->
                    intent.putExtra(PartyDetailActivity.EXTRA_VOICE_AMOUNT, carryAmount).putExtra(PartyDetailActivity.EXTRA_VOICE_IS_GIVEN, given)
                    carryBar?.dismiss()
                    startActivity(intent)
                    finish()
                }
                return
            }
            intent.putExtra(PartyDetailActivity.EXTRA_VOICE_AMOUNT, carryAmount)
                .putExtra(PartyDetailActivity.EXTRA_VOICE_IS_GIVEN, false)
            if (carryGot) {
                // A payment that came in: its note, way and reference go on the form with it.
                for ((from, to) in listOf(
                    EXTRA_CARRY_NOTE to PartyDetailActivity.EXTRA_PREFILL_NOTE,
                    EXTRA_CARRY_METHOD to PartyDetailActivity.EXTRA_PREFILL_METHOD,
                    EXTRA_CARRY_REF to PartyDetailActivity.EXTRA_PREFILL_REF
                )) runCatching { this.intent.getStringExtra(from) }.getOrNull()?.let { intent.putExtra(to, it) }
            }
            carryBar?.dismiss()
            startActivity(intent)
            finish()
            return
        }
        // The row on screen, if this customer has one, grows into the ledger.
        val row = shownParties.indexOfFirst { it.id == party.id }
            .takeIf { it >= 0 }?.let { findViewById<RecyclerView>(R.id.rvParties).findViewHolderForAdapterPosition(it)?.itemView }
        com.innovation313.roshankhata.ui.RowToScreen.start(this, intent, row)
    }

    // ---------- speaking an entry ----------

    /**
     * Ask the system to listen, in Urdu.
     *
     * RecognizerIntent rather than SpeechRecognizer: the system's own app does
     * the recording, so this app never needs the microphone permission and
     * never holds the audio. Urdu is requested; the recogniser falls back on
     * its own if the phone has no Urdu pack.
     */
    private val listen = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        com.innovation313.roshankhata.ui.Motion.stopPulse(findViewById(R.id.btnVoiceEntry))
        // Every candidate, not just the winner. The app still acts on the
        // first — that behaviour is unchanged — but the rest are what tell us
        // whether a missed entry was misheard or merely mis-chosen, and until
        // now they were read and dropped in the same breath.
        val candidates = result.data
            ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val confidences = result.data
            ?.getFloatArrayExtra(android.speech.RecognizerIntent.EXTRA_CONFIDENCE_SCORES)
            ?.toList()

        if (candidates.isEmpty()) {
            Toast.makeText(this, R.string.voice_not_understood, Toast.LENGTH_SHORT).show()
        } else {
            handleSpoken(candidates, confidences)
        }
    }

    /**
     * What this phone's recogniser can actually listen in, or null until it
     * has answered. Asked once per process — the answer does not change while
     * the app is open, and a shopkeeper tapping the microphone should not wait
     * on a broadcast.
     */
    private var speechLanguages: List<String>? = null

    /**
     * The language tag handed to the recogniser last time, or null when the
     * phone was left to its own setting. Kept only so the diagnostic record
     * can say what was asked for — a sentence heard in the wrong language
     * reads exactly like a sentence heard badly.
     */
    private var lastVoiceLanguage: String? = null

    /** The app's own language, as a BCP-47 tag: "ur", "ur-Latn", "en", … */
    private fun appLanguageTag(): String {
        val chosen = AppCompatDelegate.getApplicationLocales()
        if (!chosen.isEmpty) chosen[0]?.let { return it.toLanguageTag() }
        return resources.configuration.locales[0].toLanguageTag()
    }

    /**
     * Ask the phone which languages it can hear.
     *
     * Sent early and answered in the background, so the answer is usually
     * waiting by the time the microphone is tapped. If it is not, the intent
     * still goes out with the preferred tag — the same guess as before, but
     * now only a guess until the phone says otherwise.
     */
    private fun askPhoneWhatItSpeaks() {
        if (speechLanguages != null) return
        try {
            // Addressed to the recogniser that answers it (23 Oct 2026, the review): the bare
            // implicit broadcast reaches no app's manifest receiver on Android 8+, so the answer
            // never came. getVoiceDetailsIntent names the receiver the WEB_SEARCH activity
            // declares (manifest <queries> lets Android 11+ see it); null means none does,
            // and the old guess stands.
            val ask = android.speech.RecognizerIntent.getVoiceDetailsIntent(this)
                ?: Intent(android.speech.RecognizerIntent.ACTION_GET_LANGUAGE_DETAILS)
            sendOrderedBroadcast(
                ask,
                null,
                object : android.content.BroadcastReceiver() {
                    override fun onReceive(context: android.content.Context?, intent: Intent?) {
                        speechLanguages = getResultExtras(true)?.getStringArrayList(
                            android.speech.RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES
                        )
                    }
                },
                null, RESULT_OK, null, null
            )
        } catch (e: Exception) {
            // A phone with no recogniser at all cannot answer. startListening
            // already handles that case where the owner can see it.
        }
    }

    private fun startListening() {
        // A new sentence starts: an older one still being read must not open its picker over this one (review, 2 Dec 2026).
        spokenJob?.cancel()
        // Say so rather than answer out of an empty book. This costs the owner
        // a second at worst; the alternative cost them a whole spoken sentence
        // and then told them a customer they trade with every week does not
        // exist. It also decided the listening language off a book of nobody,
        // since forBook below reads the very list that has not arrived.
        //
        // Deliberately not a disabled button: if the book never arrives the
        // microphone still answers and still says why, rather than sitting
        // dead with nothing to explain it.
        if (!bookLoaded) {
            Toast.makeText(this, R.string.voice_book_loading, Toast.LENGTH_SHORT).show()
            return
        }

        // Which language the customers are written in decides this, not which
        // language the menus are in. See VoiceLanguage.forBook.
        val chosenTag = VoiceLanguage.forBook(appLanguageTag(), allParties.map { it.name })
        val choice = VoiceLanguage.choose(chosenTag, speechLanguages)

        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            // Left off entirely when nothing suitable was found, so the phone
            // falls back to its own setting rather than to a language of this
            // app's choosing.
            choice.tag?.let {
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, it)
            }
            // Ask for the runners-up as well. The app acts on the first either
            // way; the others exist so a missed entry can be told apart from a
            // misheard one instead of both looking the same from here.
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
        }

        lastVoiceLanguage = choice.tag

        // Listening in a language the owner did not pick is not something to
        // do quietly. Without this the app would appear to be broken, when in
        // fact the phone simply does not carry their language.
        if (!choice.exact) {
            // The language's name in the app's language, never a raw tag such as "ur-PK";
            // no tag at all means the phone listens in its own setting.
            val heard = choice.tag?.let { tag ->
                val inApp = java.util.Locale.forLanguageTag(appLanguageTag())
                java.util.Locale.forLanguageTag(tag).getDisplayLanguage(inApp).takeIf { it.isNotBlank() } ?: tag
            }
            Toast.makeText(
                this,
                if (heard != null) getString(R.string.voice_language_missing, heard)
                else getString(R.string.voice_language_missing_phone),
                Toast.LENGTH_LONG
            ).show()
        }

        val openBox = {
            try {
                com.innovation313.roshankhata.ui.Motion.pulse(findViewById(R.id.btnVoiceEntry))
                listen.launch(intent)
            } catch (e: android.content.ActivityNotFoundException) {
                com.innovation313.roshankhata.ui.Motion.stopPulse(findViewById(R.id.btnVoiceEntry))
                // Some phones ship without a recogniser at all. Say so rather than
                // leaving a button that does nothing.
                Toast.makeText(this, R.string.voice_unavailable, Toast.LENGTH_LONG).show()
            }
        }

        // Where the words are made out (25 Nov 2026, the owner's decision D10): this box is the phone's speech service,
        // which listens online unless the phone has the language's pack. So: the pack is there — the box is asked to
        // prefer it, silently; no pack and nothing chosen yet — the owner is asked once, in the same words as the
        // assistant's microphone (Google's online recogniser, "your voice goes to Google", or type instead), and the
        // answer is the phone's for both; a "type instead" (or a phone that has said so in the voice settings) opens
        // nothing, so the entry is typed. Audio never goes online without that yes. ListenChoice is the one rule.
        val mode = com.innovation313.roshankhata.ui.ListenChoiceStore.mode(this)
        com.innovation313.roshankhata.ui.HudhudEars.hasPack(this, chosenTag) { packInstalled ->
            if (isFinishing || isDestroyed) return@hasPack
            val noVoice = { Toast.makeText(this, R.string.hudhud_listen_local_none, Toast.LENGTH_LONG).show() }
            when (
                com.innovation313.roshankhata.ui.ListenChoice.box(
                    packInstalled, mode,
                    com.innovation313.roshankhata.ui.HudhudEars.networkUp(this),
                    com.innovation313.roshankhata.ui.HudhudEars.canHear(this)
                )
            ) {
                com.innovation313.roshankhata.ui.ListenChoice.Box.LOCAL -> {
                    intent.putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    openBox()
                }
                com.innovation313.roshankhata.ui.ListenChoice.Box.ONLINE -> openBox()
                com.innovation313.roshankhata.ui.ListenChoice.Box.ASK -> {
                    val asked = com.innovation313.roshankhata.ui.ListenAsk.show(
                        this,
                        onYes = {
                            com.innovation313.roshankhata.ui.ListenChoiceStore.set(
                                this, com.innovation313.roshankhata.ui.ListenChoice.answered(yesOnline = true)
                            )
                            openBox()
                        },
                        onNo = {
                            com.innovation313.roshankhata.ui.ListenChoiceStore.set(
                                this, com.innovation313.roshankhata.ui.ListenChoice.answered(yesOnline = false)
                            )
                            noVoice()
                        },
                        onCancel = {}
                    )
                    if (asked == null) noVoice()
                }
                // A yes already given but no network: the box says so itself, as it always did.
                com.innovation313.roshankhata.ui.ListenChoice.Box.TYPE ->
                    if (mode == com.innovation313.roshankhata.ui.ListenChoice.Mode.ONLINE) openBox() else noVoice()
            }
        }
    }

    /**
     * Show what was understood and let the owner decide.
     *
     * Nothing is written here. The entry opens pre-filled on the party's own
     * screen, where every check the app already makes — the credit limit
     * warning above all — still runs before anything is saved. A microphone in
     * a busy shop is not a witness to trust with someone's money.
     *
     * Read off the main thread (2 Dec 2026, the ANR audit C1): choosing the candidate, reading the sentence, the
     * confident match, the names met across scripts and the picker's order each go over every name in the book — on a
     * wholesaler's 10,000 customers seconds of the screen not answering. [readSpoken] does all of it in one hop to
     * Dispatchers.Default with the book as it stood when the sentence came back; only what it decided is shown here, on
     * the main thread, and not at all once the screen has gone. A new sentence replaces one still being read.
     */
    private fun handleSpoken(
        candidates: List<String>,
        confidences: List<Float>?
    ) {
        // A new sentence replaces the last one's answer, whatever it was.
        hideVoiceStrip()
        val book = allParties
        val language = lastVoiceLanguage
        spokenJob?.cancel()
        spokenJob = lifecycleScope.launch {
            val read = withContext(Dispatchers.Default) { readSpoken(candidates, book, language).let { withProducts(it, language) } }
            if (isFinishing || isDestroyed) return@launch
            showSpoken(read)
        }
    }

    /** The sentence being read off the main thread ([handleSpoken]); a new one cancels it. */
    private var spokenJob: kotlinx.coroutines.Job? = null

    /** What one spoken sentence came to: decided by [readSpoken] off the main thread, shown by [showSpoken] on it. */
    private sealed class SpokenRead {
        abstract val heard: String

        /** Nothing to open: [problem] (a string of this app) says why. */
        class Problem(override val heard: String, val problem: Int) : SpokenRead() {
            override val goods: String? get() = null
        }

        /**
         * The goods said (BC-827, as Hudhud's BC-816 entry), for the form's note; with no price said [amount] is 0.0 and the form opens
         * with the amount EMPTY and asks for it. Null: no goods were said.
         */
        abstract val goods: String?

        /** One customer, named with confidence: the strip offers his page. */
        class One(
            override val heard: String,
            val party: PartyWithBalance,
            val amount: Double,
            val isGiven: Boolean?,
            val time: Long?,
            override val goods: String? = null
        ) : SpokenRead()

        /** The figure without a sure name: the whole book, best first ([pickOrder]), each with its card. */
        class Pick(
            override val heard: String,
            val amount: Double,
            val isGiven: Boolean?,
            val time: Long?,
            val choices: List<PartyWithBalance>,
            val cards: List<ChoiceSheet.Option>,
            override val goods: String? = null
        ) : SpokenRead()
    }

    /**
     * A read with goods said ([SpokenRead.goods]) with the book's products named in its note, as Hudhud's ("2 bori urea", BC-827):
     * the products are read only then, off the main thread with the rest. A small figure may be how many of one ("3 urea diye", BC-3730): then
     * the amount is empty and asked for. Any other read is returned as it was.
     */
    private suspend fun withProducts(read: SpokenRead, language: String?): SpokenRead {
        val said = when (read) { is SpokenRead.One -> read.amount; is SpokenRead.Pick -> read.amount; is SpokenRead.Problem -> return read }
        if (read.goods == null && said !in 1.0..999.0) return read
        val words = runCatching { dao.productsOnce() }.getOrDefault(emptyList())
            .flatMap { p -> p.name.split(' ') }.map { VoiceEntry.spokenKey(it) }.filter { it.length >= 3 }.toSet()
        if (words.isEmpty()) return read
        val isProduct: (String) -> Boolean = { VoiceEntry.spokenKey(it) in words }
        val note = VoiceEntry.goodsSaid(read.heard, isProduct) ?: return read
        val amount = if (VoiceEntry.onlyCounts(read.heard, language, isProduct)) 0.0 else said
        return when (read) {
            is SpokenRead.One -> SpokenRead.One(read.heard, read.party, amount, read.isGiven, read.time, note)
            is SpokenRead.Pick -> SpokenRead.Pick(read.heard, amount, read.isGiven, read.time, read.choices, read.cards, note)
            is SpokenRead.Problem -> read
        }
    }

    /**
     * The sentence read against [parties] — the book as it stood when it was heard. Runs on Dispatchers.Default: it
     * touches no view, no string of the screen and no field of it (the screen's list may change meanwhile; this reads
     * only its arguments).
     */
    private fun readSpoken(candidates: List<String>, parties: List<PartyWithBalance>, language: String?): SpokenRead {
        val usedIndex = chooseSpoken(candidates, parties, language)
        val heard = candidates[usedIndex]

        val parsed = VoiceEntry.parse(heard, parties.map { it.name }, language)

        // A local, for the smart cast: VoiceEntry's result is from the shared module.
        val spokenAmount = parsed.amount
        // The day the sentence said ("kal", "parson", "12/11"), as the moment the form opens on (16 Nov 2026); null: now.
        val spokenTime = parsed.day?.let { com.innovation313.roshankhata.data.Hudhud.entryTime(it) }
        // Goods said with a count and no price, the way said ("Ali ko 2 bori urea di"; BC-827): as Hudhud (BC-816), the form opens with
        // the amount EMPTY and the goods in its note — a count is never the amount, and a question or no way said opens nothing. With a
        // price said, the goods go in the note beside it, as Hudhud's form.
        val goods = if (parsed.question) null else VoiceEntry.goodsSaid(heard)
        if ((spokenAmount == null || spokenAmount <= 0.0) && (goods == null || parsed.isGiven == null)) {
            return SpokenRead.Problem(heard, R.string.voice_no_amount)
        }
        val amount = spokenAmount?.takeIf { it > 0.0 } ?: 0.0
        // A promise is no entry (16 Nov 2026, BC-113 on the Khata microphone too): "Ali kal 500 dega" is money he will pay,
        // not money that came, and it opened "I got 500" on today's page. Hudhud reads the same sentence by the same rule.
        // Read per clause (BC-934): "Owais ne 700 diye, baqi kal dega" is the 700 paid today; only its rest is the promise.
        if (com.innovation313.roshankhata.data.VoiceQuestion.laterMoneyOnly(heard)) {
            // The shop's own payment still to make ("Kal Ali ko 500 dunga", "I will pay Ali tomorrow") is not the
            // customer's promise: no promised day to set on his page, only an entry to write when the shop pays (BC-361).
            val shopPays = com.innovation313.roshankhata.data.VoiceQuestion.shopWillPay(heard)
            return SpokenRead.Problem(heard, if (shopPays) R.string.voice_future_shop else R.string.voice_future_promise)
        }
        // Money that did not move is no entry either (Marhala 1, BC-321/BC-322, the Khata microphone as Hudhud): "Ali ne 500
        // nahi diye" opened "I got 500", "Ali se 500 lene hain" an entry on the wrong side. The same rule Hudhud reads by.
        if (com.innovation313.roshankhata.data.VoiceQuestion.moneyNotMoved(heard)) {
            return SpokenRead.Problem(heard, R.string.voice_not_moved)
        }

        // Who was named, decided by the same measure that orders the picker.
        //
        // This used to come from the reader's own matcher, which keeps a
        // name's consonants and nothing else. To it "Ahsaan" and "Hassan" are
        // one name — h-s-n either way — so "Maine Ahsaan Munshi ko 5000 diya"
        // wrote five thousand rupees against Hassan without asking, in a book
        // that had no Ahsaan in it at all. Two matchers meant two answers, and
        // the weaker one was making the decision that mattered.
        //
        // Now there is one, and it only answers when a word was genuinely
        // recognised and the winner is clearly ahead. Anything short of that
        // falls through to the picker below, which is one tap.
        //
        // (Asked only once the sentence holds an entry: every check above is a pure reading of the words, so the order
        // changes no answer, and a sentence with no amount no longer scores the whole book for nothing.)
        val spokenWords = VoiceEntry.nameWords(heard, parties.map { it.name })
        // The second step (17 Nov 2026, audit L037): a name saved in Roman letters and said in Urdu, Hindi or Bengali letters
        // ("بشیر" for "Bashir") is met across scripts by Hudhud's own guarded bridge. The third (W2, 7 Dec 2026): customers of one
        // first name are told apart by what was said beside it — the place, the father's name, a title, the phone's start ("Adnan
        // Kallay Wala", "Haji Adnan", "Adnan 0345 wala") — by the same shared rule as Hudhud's entry ([SpokenParties]). It used to
        // decide with the confident match alone: "Haji Adnan ko 500 diye" opened Haji Ahmad's page. One met is the man (his form
        // still waits for Save); several are offered first in the picker, every one of them, never guessed.
        val book = parties.map { com.innovation313.roshankhata.data.Hudhud.Name(it.id, it.name, it.phone) }
        val met = com.innovation313.roshankhata.data.SpokenParties.met(heard, book, spokenWords)
        val byId = parties.associateBy { it.id }
        val first = met.ids.mapNotNull { byId[it] }
        // One man only when chosen surely; a lone name that merely scored near the best goes first in the picker (never a guess).
        val party = if (met.sure) first.singleOrNull() else null
        // The amount and the side are offered only when Hudhud's own reading of the sentence, every gate of his included, is one entry
        // of that amount for that man and that side (10 Dec 2026, BC-927): "Tariq ne 9000 ke bill ke 4000 diye" opened "I got 9000",
        // "Farhan ne Usman ki taraf se 900 diye" put it on Farhan. Otherwise the page opens with the amount EMPTY and no side chosen.
        val draft = com.innovation313.roshankhata.data.KhataMicDraft.agreed(
            heard, book, amount.takeIf { it > 0.0 }, parsed.isGiven, party?.id, language
        )
        val safeAmount = draft.amount ?: 0.0
        val safeSide = if (draft.agreed) parsed.isGiven else null

        if (party == null) {
            // The figure was heard but the name was not. Offer the list rather
            // than the door: a shop with a hundred customers has said the hard
            // part already, and a dead end here would send them back to typing
            // the whole entry. The whole book, never cut: the names met first.
            if (parties.isEmpty()) return SpokenRead.Problem(heard, R.string.voice_no_party)
            val choices = pickOrder(heard, parties, first = first)
            // Each name with its phone beneath, so two "Aslam"s can be told apart (10 Oct).
            val cards = choices.map { p ->
                ChoiceSheet.person(Format.isolate(p.name), p.phone?.takeIf { it.isNotBlank() }?.let { Format.ltr(it) })
            }
            return SpokenRead.Pick(heard, safeAmount, safeSide, spokenTime, choices, cards, goods)
        }
        return SpokenRead.One(heard, party, safeAmount, safeSide, spokenTime, goods)
    }

    /**
     * The amount of a spoken entry as the form's extras, as Hudhud's phone path puts them (HudhudPhoneEnv's EntryForm, BC-827): an
     * amount said is the amount; none (goods with no price) asks for it, the goods in the note. Nothing is ever saved here.
     */
    private fun voiceAmountExtras(intent: Intent, amount: Double, goods: String?) {
        if (amount > 0.0) intent.putExtra(PartyDetailActivity.EXTRA_VOICE_AMOUNT, amount)
        else intent.putExtra(PartyDetailActivity.EXTRA_VOICE_ASK_AMOUNT, true)
        goods?.let { intent.putExtra(PartyDetailActivity.EXTRA_PREFILL_NOTE, it) }
    }

    /** What [readSpoken] decided, on the main thread. */
    private fun showSpoken(read: SpokenRead) {
        when (read) {
            is SpokenRead.Problem -> showSpokenProblem(read.heard, getString(read.problem))
            is SpokenRead.Pick -> pickPartyForSpoken(read)
            is SpokenRead.One -> {
                val party = read.party
                val direction = when (read.isGiven) {
                    true -> getString(R.string.i_gave)
                    false -> getString(R.string.i_got)
                    // Unsaid: asked as he opens it ([askSide]); guessing would put the money on the wrong side.
                    null -> "—"
                }
                // No price said (BC-827): the goods in place of an amount, never "Rs 0"; no amount kept (BC-927): a dash, typed on the form.
                val what = if (read.amount > 0.0) Format.moneyLtr(read.amount) else Format.isolate(read.goods ?: "—")
                showVoiceStrip(
                    heard = read.heard,
                    summary = party.name wideDot what wideDot direction wideDot
                        read.time?.let { Format.dateOnly(it) },
                    // Waving the strip away is the clearest signal there is that the
                    // confident match was the wrong customer: there is no way to
                    // change the party once the entry has opened on their page, so an
                    // owner who was handed a stranger has nothing else to do here.
                    onOpen = {
                        val open = { given: Boolean ->
                            startActivity(
                                Intent(this, PartyDetailActivity::class.java)
                                    .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, party.id)
                                    .putExtra(PartyDetailActivity.EXTRA_VOICE_IS_GIVEN, given)
                                    .apply { voiceAmountExtras(this, read.amount, read.goods) }
                                    .apply { read.time?.let { putExtra(PartyDetailActivity.EXTRA_VOICE_TIME, it) } }
                            )
                        }
                        read.isGiven?.let(open) ?: askSide(party.name, open)
                    }
                )
            }
        }
    }

    /**
     * Which of the recogniser's answers to act on.
     *
     * It offers up to five and this app used to take the first, on the
     * assumption that first meant best. Three logs of real entries say
     * otherwise. The list is not even ordered by the recogniser's own
     * confidence — one attempt used a candidate scored 0.70 while the third in
     * the list stood at 0.75 — and the first is often the one that lost the
     * end of the sentence: "Maine Memorial School" was acted on and refused
     * for having no amount, while every other candidate carried the 5000.
     * Another attempt heard "Kripa", which answers nobody in the book, when
     * three of its five candidates said "khurpa", which fifty customers carry.
     *
     * So each candidate is asked what it would actually produce, and the one
     * that produces a whole entry wins. An amount is what makes an entry
     * possible at all, so it outweighs everything; a direction is worth a
     * little; and beyond that the candidate whose words answer somebody in
     * this book beats the one whose words answer nobody.
     *
     * Confidence is deliberately not consulted. The recogniser gives the
     * truncated variant the HIGHER score — 0.89 for "Maine Memorial School"
     * against 0.83 for the sentence that had the figure in it — so trusting it
     * would sharpen exactly the wrong edge.
     *
     * Ties keep the recogniser's own order, so nothing changes for the many
     * sentences whose candidates differ only in how the verb was spelled.
     */
    private fun chooseSpoken(candidates: List<String>, parties: List<PartyWithBalance>, language: String?): Int {
        if (candidates.size < 2) return 0
        val names = parties.map { it.name }
        return VoiceEntry.bestCandidate(candidates, names, language) { words ->
            NameSearch.scoreSpoken(parties, words) { it.name }
                .firstOrNull()?.score ?: 0.0
        }
    }

    /**
     * Show what was understood as one strip under the search box.
     *
     * It was a full dialog before — a title, three lines and two spread
     * buttons, laid over the very list it described. A shopkeeper confirming
     * a figure they just spoke needs to read one line, not dismiss a window.
     */
    private fun showVoiceStrip(
        heard: String,
        summary: String,
        onOpen: () -> Unit,
        onDismiss: () -> Unit = {}
    ) {
        val strip = findViewById<View>(R.id.voiceStrip)
        findViewById<TextView>(R.id.tvVoiceSummary).text = summary
        findViewById<TextView>(R.id.tvVoiceHeard).text = getString(R.string.voice_heard, heard)

        findViewById<MaterialButton>(R.id.btnVoiceOpen).setOnClickListener {
            strip.visibility = View.GONE
            onOpen()
        }
        findViewById<MaterialButton>(R.id.btnVoiceDismiss).setOnClickListener {
            strip.visibility = View.GONE
            onDismiss()
        }
        strip.visibility = View.VISIBLE
    }

    /** Take the strip down — a new sentence replaces the last one's answer. */
    private fun hideVoiceStrip() {
        findViewById<View>(R.id.voiceStrip).visibility = View.GONE
    }

    /**
     * Which customer did they mean?
     *
     * Shown when the amount was understood and the name could not be pinned
     * down with enough confidence to write against someone's money.
     *
     * The whole book is here, every time. What changes is the order: the
     * names that answer what was spoken come first, judged by the same rule
     * the search box uses, and everything else follows. Ordering rather than
     * filtering is deliberate — a spoken name arrives spelled however the
     * recogniser chose, and a filter that guesses wrong does not show a worse
     * list, it shows a list without the customer in it and tells the owner
     * something untrue about their own book.
     *
     * The order and the cards are made off the main thread ([readSpoken], [pickOrder]); the sheet makes only the cards
     * in sight ([ChoiceSheet.ROWS_AT_ONCE]: a long list is a RecyclerView), so the whole book stays offered without the
     * 10,000 cards a wholesaler's book used to inflate before the sheet could show (2 Dec 2026, the ANR audit C1).
     */
    private fun pickPartyForSpoken(read: SpokenRead.Pick) {
        val choices = read.choices
        // No price said (BC-827): the goods in the question in place of an amount, as Hudhud's picker.
        val what = if (read.amount > 0.0) Format.moneyLtr(read.amount) else Format.isolate(read.goods.orEmpty())
        ChoiceSheet.show(this, getString(R.string.voice_which_party, what), read.cards) { which ->
            val chosen = choices[which]
            val open = { given: Boolean ->
                startActivity(
                    Intent(this, PartyDetailActivity::class.java)
                        .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, chosen.id)
                        .apply { voiceAmountExtras(this, read.amount, read.goods) }
                        .putExtra(PartyDetailActivity.EXTRA_VOICE_IS_GIVEN, given)
                        .apply { read.time?.let { putExtra(PartyDetailActivity.EXTRA_VOICE_TIME, it) } }
                )
            }
            read.isGiven?.let(open) ?: askSide(chosen.name, open)
        }
    }

    /**
     * The picker's order (off the main thread, [readSpoken]): names met across scripts first ([first], L037), then the
     * whole book ranked by what was spoken, the most recently dealt with first among equals.
     */
    private fun pickOrder(heard: String, parties: List<PartyWithBalance>, first: List<PartyWithBalance>): List<PartyWithBalance> {
        val spoken = VoiceEntry.nameWords(heard, parties.map { it.name })
        val ranked = NameSearch.rankSpoken(
            parties.sortedByDescending { it.lastActivity },
            spoken
        ) { it.name }
        val firstIds = first.map { it.id }.toSet()
        return first + ranked.filter { it.id !in firstIds }
    }

    private fun showSpokenProblem(heard: String, problem: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.voice_problem_title)
            .setMessage("$problem\n\n" + getString(R.string.voice_heard, heard))
            .setPositiveButton(R.string.ok, null)
            .show()
    }
}
