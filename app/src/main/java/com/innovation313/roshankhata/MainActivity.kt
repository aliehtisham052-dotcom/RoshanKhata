package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.mayWait
import com.innovation313.roshankhata.data.opened

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.set
import com.innovation313.roshankhata.data.string

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.doOnLayout
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.Businesses
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.ui.CoachMarkController
import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import com.innovation313.roshankhata.ui.dot

/**
 * Home: the net balance at the top, every feature the app has below it.
 *
 * The features used to sit behind a More menu, which in practice meant most
 * shopkeepers never learned the app had a bills book or a Zakat calculator at
 * all. Each one now has a tile on this screen and its own destination; the
 * customer ledger keeps its own screen, one tap away in the bar.
 */
class MainActivity : BaseActivity() {

    private lateinit var tvNetBalance: TextView
    private lateinit var tvHomeLate: TextView
    private lateinit var tvHomeFirst: TextView
    private var lateJob: kotlinx.coroutines.Job? = null
    /** Another person signed in, or the counter locked: the totals are drawn again by who may read them (H4-13). */
    private var removeLock: (() -> Unit)? = null
    private lateinit var ivEye: ImageView

    private var netBalance = 0.0
    private var totalGet = 0.0
    private var totalGive = 0.0

    /** The totals collector, so a stale one is cancelled before a new one starts. */
    private var totalsJob: Job? = null

    /** Which book the figures on screen belong to. Null until the first read. */
    private var totalsBusinessId: Long? = null

    /** The open shop's totals have been read; until then the figure is a dash, never "Rs 0" (BC-3160). */
    private var totalsRead = false

    /** Tile views by label resource — the walkthrough needs them by name. */
    private val featureViews = mutableMapOf<Int, View>()

    /**
     * The language this Home was built in. Changing it from More → Language
     * leaves this screen sitting in the back stack with its old wording, so
     * it checks on the way back and rebuilds itself if the answer moved.
     */
    private var builtInLocale: String? = null

    /**
     * The automations' words for the screen they open, read key by key and typed (3 Nov 2026 audit, L24): only
     * these six ever pass, as true or a time — a crafted bundle from another app is dropped whole.
     */
    private fun openArgs(): Bundle {
        val out = Bundle()
        val args = runCatching { intent.getBundleExtra(EXTRA_OPEN_ARGS) }.getOrNull() ?: return out
        runCatching {
            for (key in listOf(FollowUpActivity.EXTRA_START_QUEUE, CashbookActivity.EXTRA_CLOSE_DAY, OrdersActivity.EXTRA_START_LOW, ChequesActivity.EXTRA_FROM_NOTICE))
                if (args.getBoolean(key, false)) out.putBoolean(key, true)
            for (key in listOf(LedgerReportActivity.EXTRA_FROM, LedgerReportActivity.EXTRA_TO))
                if (args.containsKey(key)) out.putLong(key, args.getLong(key))
        }
        // A payment a wallet app announced passes nothing here: its notice carries a one-time ticket, and
        // PaymentVoice.openTicket gives out what it opens (7 Nov 2026, the payment voice's review, P3).
        return out
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        lightHeaderBars()

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.SidePane.on(this, beside = listOf(R.id.featureFrame), under = listOf(R.id.hudhudGreeting, R.id.hudhudBar))
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        // The book not open yet and slow to come (2 Dec 2026, the C2 follow-up): a daily-copy restore is swapping it,
        // or it is being rebuilt from a daily copy. Every screen Home opens reads it on the main thread, so Home takes
        // no tap until it has opened off the main thread (holdTapsUntilTheBookOpens); its own reads await it (opened).
        val bookWait = KhataDatabase.mayWait(this)
        if (bookWait) holdTapsUntilTheBookOpens()

        // A reminder's screen, now that the gate (and the lock) are behind us.
        // Only the screens reminders open; anything else is ignored.
        if (savedInstanceState == null) {
            OPENABLE.firstOrNull { it.name == runCatching { intent.getStringExtra(EXTRA_OPEN) }.getOrNull() }
                ?.let { target ->
                    // A notice about another shop than the open one (3 Nov 2026 audit, M19): the shop is chosen
                    // first, never the open shop's list shown under the other's words.
                    val about = runCatching { intent.getLongExtra(EXTRA_OPEN_BUSINESS, -1L) }.getOrDefault(-1L)
                    if (about >= 0 && about != com.innovation313.roshankhata.data.Businesses.active(this).id) {
                        startActivity(Intent(this, BusinessSwitchActivity::class.java))
                    } else if (target == PartyDetailActivity::class.java || target == KhataActivity::class.java) {
                        // A payment notice (PaymentVoice): only its one-time ticket opens a form, and the ticket
                        // decides which one (7 Nov 2026, the payment voice's review, P3 and P7).
                        PaymentVoice.openTicket(this, runCatching { intent.getBundleExtra(EXTRA_OPEN_ARGS) }.getOrNull())
                    } else {
                        // Only the automations' own words for the screen (start the queue, last month's window…),
                        // typed (3 Nov 2026 audit, L24): what came through the gate's door, another app's extras among it, is not
                        // passed on to a screen. Opened once the book is (bookWait): that screen reads it on the main thread.
                        val open = { startActivity(Intent(this, target).apply { putExtras(openArgs()) }) }
                        if (!bookWait) open()
                        else lifecycleScope.launch {
                            try {
                                KhataDatabase.opened(this@MainActivity)
                            } catch (e: Exception) {
                                // A book that will not open is said by Home's totals (offerRecovery); the screen opens as before.
                                if (e is kotlinx.coroutines.CancellationException) throw e
                            }
                            if (!isFinishing && !isDestroyed) open()
                        }
                    }
                }
        }

        // The automations' hourly check (31 Oct 2026): scheduled from Home too, for an owner who never opens Khata.
        runCatching { AutomationWorker.schedule(this) }
        // Waris ki Chaabi's run, twice a day since 7 Nov 2026: it does nothing for a phone without a vault or a link.
        runCatching { WarisWorker.schedule(this) }

        tvNetBalance = findViewById(R.id.tvNetBalance)
        tvHomeLate = findViewById(R.id.tvHomeLate)
        tvHomeLate.setOnClickListener {
            startActivity(android.content.Intent(this, FollowUpActivity::class.java))
        }
        tvHomeFirst = findViewById(R.id.tvHomeFirst)
        tvHomeFirst.setOnClickListener { startActivity(android.content.Intent(this, KhataActivity::class.java)) }
        findViewById<View>(R.id.btnHomeSealNo).setOnClickListener {
            com.innovation313.roshankhata.ui.SealOffer.markDone(this)
            findViewById<View>(R.id.cardHomeSeal).visibility = View.GONE
        }
        findViewById<View>(R.id.btnHomeSealOn).setOnClickListener {
            // Answered: it is not offered again, whatever the owner does on the Backup screen.
            com.innovation313.roshankhata.ui.SealOffer.markDone(this)
            findViewById<View>(R.id.cardHomeSeal).visibility = View.GONE
            startActivity(
                android.content.Intent(this, BackupActivity::class.java)
                    .putExtra(BackupActivity.EXTRA_SEAL, true)
            )
        }
        ivEye = findViewById(R.id.ivEye)
        removeLock = com.innovation313.roshankhata.ui.AccessUi.onLock { BalancePrivacy.takeBack(); renderBalance() }

        findViewById<View>(R.id.balanceRow).apply {
            // What it says is set with the figure (renderBalance): a fixed description hid the amount from TalkBack.
            setOnClickListener {
                com.innovation313.roshankhata.ui.FiguresGate.eye(this@MainActivity) { renderBalance() }
            }
        }

        buildFeatureGrid()
        sizeGridTail()
        bindHudhud()
        if (!askTradeIfMissing() && !askCountryOnce()) maybeShowCoachMarks()

        builtInLocale = com.innovation313.roshankhata.ui.LocaleRefresh.tag(this)
    }

    /**
     * Home under a sheet that takes every tap, while the book opens off the main thread (2 Dec 2026, the C2 follow-up).
     * Every screen Home opens, Hudhud's sheet and the shop's sheet call KhataDatabase.get() on the main thread; while a
     * daily-copy restore swaps the book (Home opened from a notice meanwhile) or the book is rebuilt from a daily copy
     * (the first start after a damaged book was set aside), that call would wait seconds on the book's lock. Home is
     * drawn as always; after [BOOK_WAIT_SPINNER_MS] a spinner shows on it, and TalkBack is held off the screen beneath.
     * The sheet goes the moment the book is open (or will not open: Home's totals then say so). Only when [mayWait]
     * said so: an open book never sees it.
     */
    private fun holdTapsUntilTheBookOpens() {
        val content = findViewById<android.view.ViewGroup>(android.R.id.content) ?: return
        val page = content.getChildAt(0)
        val spinner = android.widget.ProgressBar(this).apply { visibility = View.INVISIBLE }
        val sheet = android.widget.FrameLayout(this).apply {
            tag = BOOK_WAIT_TAG
            isClickable = true
            translationZ = 64f * resources.displayMetrics.density
            addView(spinner, android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER))
        }
        content.addView(sheet, android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        val before = page?.importantForAccessibility
        page?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        sheet.postDelayed({ spinner.visibility = View.VISIBLE }, BOOK_WAIT_SPINNER_MS)
        lifecycleScope.launch {
            try {
                KhataDatabase.opened(this@MainActivity)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            } finally {
                content.removeView(sheet)
                if (page != null && before != null) page.importantForAccessibility = before
            }
            // A book rebuilt meanwhile is said now: onResume looked before the rebuild was done (it used to run inside
            // onStart's get(), on this thread, so onResume always found its notice).
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) tellIfBookWasRebuilt()
        }
    }

    /**
     * Hudhud's morning greeting (12 Nov 2026, the owner's rule; ui/HudhudGreet): once a day, the first time Home comes
     * forward after the tour has run, his bubble says the greeting and one line of counts from the bell's own rows
     * ([bell]) and Follow-up's "remind today". Never over his open sheet, never an amount, never aloud.
     */
    private fun greetOnce(bell: Int) {
        val bubble = findViewById<View>(R.id.hudhudGreeting) ?: return
        if (!com.innovation313.roshankhata.ui.HudhudGreet.due(this)) return
        if (!CoachMarkController.hasRun(this) || com.innovation313.roshankhata.ui.HudhudSheet.isOpen()) return
        lifecycleScope.launch {
            val line = try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.innovation313.roshankhata.data.HudhudBook.greetingLine(
                        this@MainActivity, KhataDatabase.get(this@MainActivity).khataDao(), bell
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                return@launch
            }
            if (isFinishing || isDestroyed || !com.innovation313.roshankhata.ui.HudhudGreet.due(this@MainActivity)) return@launch
            // Home was left while the line was read: greeted the next time it comes forward, not behind the owner's back.
            if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return@launch
            com.innovation313.roshankhata.ui.HudhudGreet.greeted(this@MainActivity)
            showGreeting(bubble, com.innovation313.roshankhata.data.HudhudBook.greeting(this@MainActivity), line)
        }
    }

    /** The bubble itself: its words, its two ways out, and a soft rise into place (none with animations off). */
    private fun showGreeting(bubble: View, greeting: String, line: String) {
        val title = findViewById<TextView>(R.id.tvHudhudGreet)
        title.text = greeting
        // The greeting is one line at any text size, shrunk to the bubble as Home's balance is (the 150% proof:
        // "Assalam-o-Alaikum!" broke before its "!", which stood alone on a second line). Shrunk after the layout pass,
        // not inside it (lesson 88): a size set while the bubble was being laid out was drawn on one line but kept two
        // lines' height (a963f5d's proof).
        title.doOnLayout { v -> v.post { com.innovation313.roshankhata.ui.FitOneLine.fit(title, v.width) } }
        findViewById<TextView>(R.id.tvHudhudGreetLine).text = line
        findViewById<View>(R.id.hudhudGreetingCard).setOnClickListener {
            bubble.visibility = View.GONE
            com.innovation313.roshankhata.ui.HudhudSheet.open(this, today = true)
        }
        findViewById<View>(R.id.btnHudhudGreetClose).setOnClickListener { bubble.visibility = View.GONE }
        // The tail points at his head, which is on the reading side's start: turned in right-to-left, as his face is.
        if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            findViewById<View>(R.id.ivHudhudGreetTail)?.scaleX = -1f
        }
        com.innovation313.roshankhata.ui.TextFit.relax(bubble)
        bubble.visibility = View.VISIBLE
        val motion = com.innovation313.roshankhata.ui.Motion
        val himself = salaam()
        if (!motion.enabled(this)) return
        bubble.alpha = 0f
        bubble.translationY = 8f * resources.displayMetrics.density
        bubble.animate().alpha(1f).translationY(0f).setDuration(GREET_RISE_MS).start()
        if (himself) return
        val face = findViewById<View>(R.id.ivHudhudFace) ?: return
        val lift = -4f * resources.displayMetrics.density
        face.animate().translationY(lift).setStartDelay(GREET_RISE_MS).setDuration(180).withEndAction {
            face.animate().translationY(0f).setStartDelay(0).setDuration(260).start()
        }.start()
    }

    /**
     * Once a day he greets in person (31 Dec 2026, HudhudMoments.MORNING): he stands where his face is, beside the bubble, for a moment.
     * The face stays under him, unseen, so a screen reader still finds it; a tap on him does what a tap on the face does.
     */
    private fun salaam(): Boolean {
        val face = findViewById<ImageView>(R.id.ivHudhudFace) ?: return false
        val d = resources.displayMetrics.density
        val side = (82 * d).toInt()
        // The bar counts a child's height with its margins: his is the face's own, so the bar does not grow.
        val at = android.widget.FrameLayout.LayoutParams(side, side, android.view.Gravity.BOTTOM or android.view.Gravity.START).apply {
            marginStart = (2 * d).toInt()
            topMargin = -(26 * d).toInt()
            bottomMargin = (8 * d).toInt()
        }
        com.innovation313.roshankhata.ui.HudhudGuest.stand(
            this, findViewById<android.widget.FrameLayout>(R.id.hudhudBar), com.innovation313.roshankhata.data.HudhudMoments.Place.MORNING, at,
            onTap = { face.performClick() }
        ) { face.imageAlpha = 255 } ?: return false
        face.imageAlpha = 0
        return true
    }

    /**
     * Once a day he stands over the card that says a cheque or goods near their expiry wait (31 Dec 2026, HudhudMoments.DUE): the day's work
     * when it holds them, else the strip. After the morning's greeting, on a later opening; never while the page is scrolled or the tour is due.
     */
    private fun warnOnce(day: com.innovation313.roshankhata.data.Routine.Day, alerts: List<com.innovation313.roshankhata.data.HomeAlerts.Alert>) {
        if (com.innovation313.roshankhata.ui.HudhudGreet.due(this) || !CoachMarkController.hasRun(this)) return
        fun waits(kind: com.innovation313.roshankhata.data.Automations.Kind) =
            day.steps.any { it.kind == kind && it.state == com.innovation313.roshankhata.data.Routine.State.WAITING }
        val cheque = waits(com.innovation313.roshankhata.data.Automations.Kind.CHEQUES)
        val inDay = cheque || waits(com.innovation313.roshankhata.data.Automations.Kind.EXPIRY)
        val chequeRow = alerts.any { it.kind == com.innovation313.roshankhata.data.HomeAlerts.Kind.CHEQUE }
        if (!inDay && !chequeRow && alerts.none { it.kind == com.innovation313.roshankhata.data.HomeAlerts.Kind.EXPIRING }) return
        val card = findViewById<View>(if (inDay) R.id.todayWork else R.id.todayStrip) ?: return
        val page = card.parent as? LinearLayout ?: return
        if (card.visibility != View.VISIBLE || findViewById<View>(R.id.featureScroll).scrollY != 0) return
        val edge = (6 * resources.displayMetrics.density).toInt()
        com.innovation313.roshankhata.ui.HudhudGuest.stand(
            this, page, com.innovation313.roshankhata.data.HudhudMoments.Place.DUE,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = edge; marginEnd = edge },
            at = page.indexOfChild(card),
            line = if (if (inDay) cheque else chequeRow) R.string.hudhud_guest_cheque else R.string.hudhud_guest_expiry
        )
    }

    /**
     * Hudhud's bar at the foot of Home (12 Nov 2026): his face opens his sheet, the box opens it ready to type, the
     * microphone opens it listening. In right-to-left he is turned to face the box. The first few times Home opens he
     * nods once, so the owner sees there is someone to ask ([HUDHUD_NODS], Motion.firstTimes); with the phone's
     * animations off he stands still.
     */
    private fun bindHudhud() {
        val face = findViewById<View>(R.id.ivHudhudFace) ?: return
        face.setOnClickListener { com.innovation313.roshankhata.ui.HudhudSheet.open(this, intro = true) }
        findViewById<View>(R.id.hudhudPill).setOnClickListener {
            com.innovation313.roshankhata.ui.HudhudSheet.open(this, typing = true)
        }
        findViewById<View>(R.id.btnHudhudMic).setOnClickListener {
            com.innovation313.roshankhata.ui.HudhudSheet.open(this, listen = true)
        }
        if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) face.scaleX = -1f
        // His sense is read off the screen's thread a moment after Home opens, so the first question is answered
        // at once (a few hundred kilobytes; 13 Nov 2026).
        face.postDelayed({
            // check() reads the model as warmUp does and, when it is missing, writes it once to the log (BC-254/BC-256): a phone
            // that lost its model is told at start, not at the first question that reads worse.
            if (!isFinishing && !isDestroyed) Thread { com.innovation313.roshankhata.data.HudhudSenseState.check() }.apply {
                priority = Thread.MIN_PRIORITY
                start()
            }
        }, HUDHUD_WARM_AFTER_MS)
        val motion = com.innovation313.roshankhata.ui.Motion
        if (!motion.enabled(this)) return
        face.postDelayed({
            if (isFinishing || isDestroyed || !motion.firstTimes(this, "hudhud_home_nod", HUDHUD_NODS)) return@postDelayed
            val lift = -4f * resources.displayMetrics.density
            face.animate().translationY(lift).setDuration(180).withEndAction {
                face.animate().translationY(0f).setDuration(260).start()
            }.start()
        }, HUDHUD_NOD_AFTER_MS)
    }

    /**
     * One tile in the grid: which screen it opens, and how it is labelled.
     * Kept as data so the rows below read as a list of features rather than
     * a wall of view plumbing.
     */
    private data class Feature(
        val iconRes: Int,
        val labelRes: Int,
        val destination: Class<*>,
        /** The tile's own tint. */
        val tintRes: Int
    )

    /**
     * Build the grid three tiles to a row.
     *
     * The tiles are inflated here rather than <include>d in the layout. An
     * <include> keeps the ids of the layout it pulls in, so twelve copies
     * would have shared one ivFeatureIcon between them — every lookup after
     * the first came back null, which is what crashed Home on open.
     */
    private fun buildFeatureGrid() {
        // Every day (7 Oct): the six a shopkeeper opens daily, in full-size
        // tiles. Everything else is a smaller tile in Business or Tools, four
        // to a row, so the screen is not a wall of sixteen equal buttons.
        // Expiry or Products as the sixth daily tile, by trade (TradeFeatures.expiryDaily, 31 Oct 2026); the other
        // goes first among the Business tiles.
        val expiryDaily = com.innovation313.roshankhata.data.TradeFeatures.expiryDaily(this)
        val expiryTile = Feature(R.drawable.ic_tile_expiring, R.string.tile_expiry, ExpiringActivity::class.java,
            R.color.tile_stock_bg)
        // A product is born the first time its name appears on a bill, so Products keeps Supplier Bills' colour.
        val productsTile = Feature(R.drawable.ic_tile_products, R.string.tile_products, ProductsActivity::class.java,
            R.color.tile_bills_bg)
        val daily = listOf(
            Feature(R.drawable.ic_tile_khata, R.string.nav_khata, KhataActivity::class.java,
                R.color.tile_khata_bg),
            Feature(R.drawable.ic_tile_cashbook, R.string.nav_cashbook, CashbookActivity::class.java,
                R.color.tile_cashbook_bg),
            Feature(R.drawable.ic_tile_cheques, R.string.nav_cheques, ChequesActivity::class.java,
                R.color.tile_cheques_bg),
            // "Supplier bills" again (11 Oct): as "Bills" the word supplier had
            // gone from the whole Home screen, and the owner could not find it.
            Feature(R.drawable.ic_tile_bills, R.string.supplier_bills, BillsActivity::class.java,
                R.color.tile_bills_bg),
            Feature(R.drawable.ic_tile_plans, R.string.nav_plans, PlansActivity::class.java,
                R.color.tile_plans_bg),
            if (expiryDaily) expiryTile else productsTile
        )
        // Business (9 Oct): the selling and the books' story - two rows of four.
        // Every icon on Home is now its own picture: Rate list shared the
        // Products cubes, Cash flow the Insights chart, Poster the Card and
        // Purchase rates the Bills receipt, and the owner could not tell
        // them apart at a glance. Cash flow sits with Insights, the two
        // lists with Products and Invoice, and the Settings tile is gone:
        // the shop's own settings are the first row of the gear's sheet.
        // Order keeps neighbours in different colours, Seasons (agri only)
        // last so a shop without it simply ends a tile early.
        val business = listOf(
            if (expiryDaily) productsTile else expiryTile,
            // The counter (POS Phase 1, 21 Oct) beside the products it sells: moved out of Every day on
            // 24 Oct 2026 — the owner keeps his sales in Khata and did not use it daily.
            Feature(R.drawable.ic_tile_counter, R.string.pos_title, CounterSaleActivity::class.java,
                R.color.tile_cashbook_bg),
            // Work taken in, for the shops that mend and stitch (schema 47, ShopTools).
            Feature(R.drawable.ic_tile_jobs, R.string.tool_jobs, JobsActivity::class.java,
                R.color.tile_stock_bg),
            // Documents since 29 Oct 2026 (schema 40): the invoice and the four documents before it, one tile.
            // Named "Invoice" since 4 Nov 2026: the owner could not find where to make one under "Documents".
            Feature(R.drawable.ic_tile_invoice, R.string.coach_title_invoice, InvoicesActivity::class.java,
                R.color.tile_invoice_bg),
            Feature(R.drawable.ic_tile_price_list, R.string.rate_list_title, RateListActivity::class.java,
                R.color.tile_calc_bg),
            Feature(R.drawable.ic_tile_supplier_rates, R.string.sr_title, SupplierRatesActivity::class.java,
                R.color.tile_zakat_bg),
            // The sales report (POS Phase 7): what sold, to whom, at what profit.
            Feature(R.drawable.ic_tile_sales, R.string.sales_report_title, SalesReportActivity::class.java,
                R.color.tile_insights_bg),
            Feature(R.drawable.ic_tile_insights, R.string.tile_insights, InsightsActivity::class.java,
                R.color.tile_insights_bg),
            Feature(R.drawable.ic_tile_followup, R.string.followup_title, FollowUpActivity::class.java,
                R.color.tile_followup_bg),
            Feature(R.drawable.ic_tile_cashflow, R.string.cf_title, CashFlowActivity::class.java,
                R.color.tile_insights_bg),
            // Seasons are an agri shop's; another trade's grid goes without (4 Oct).
            Feature(R.drawable.ic_tile_season, R.string.tile_seasons, SeasonsActivity::class.java,
                R.color.tile_plans_bg)
        ).filter {
            it.destination != SeasonsActivity::class.java ||
                com.innovation313.roshankhata.data.TradeFeatures.seasons(this)
        }.filter { it.destination != JobsActivity::class.java || com.innovation313.roshankhata.data.ShopTool.JOBS in com.innovation313.roshankhata.data.BusinessProfile.tools(this) }
        // Tools (9 Oct): helpers, three to a row so six make two full rows -
        // at four the last row was two tiles and a gap. Zakat is a
        // calculator, the card and the poster are both what the shop shows
        // its customers, and Backup has a tile of its own rather than only
        // the small chip under the balance.
        val tools = listOf(
            Feature(R.drawable.ic_tile_calc, R.string.calculator, CalculatorActivity::class.java,
                R.color.tile_calc_bg),
            Feature(R.drawable.ic_tile_card, R.string.tile_card, BusinessCardActivity::class.java,
                R.color.tile_card_bg),
            Feature(R.drawable.ic_tile_zakat, R.string.tile_zakat, ZakatActivity::class.java,
                R.color.tile_zakat_bg),
            Feature(R.drawable.ic_tile_poster, R.string.poster_title, PosterActivity::class.java,
                R.color.tile_plans_bg),
            Feature(R.drawable.ic_tile_backup, R.string.tile_backup, BackupActivity::class.java,
                R.color.tile_backup_bg),
            Feature(R.drawable.ic_tile_bin, R.string.tile_bin, RecycleBinActivity::class.java,
                R.color.tile_bin_bg)
        )

        // A read-only phone shows no tile for a screen it may not open.
        val viewer = com.innovation313.roshankhata.data.ViewerMode.isOn(this)
        fun shown(list: List<Feature>) =
            if (!viewer) list
            else list.filterNot { com.innovation313.roshankhata.data.ViewerMode.ownerOnly(it.destination) }

        featureViews.clear()
        com.innovation313.roshankhata.ui.HomeSlides.attach(findViewById(R.id.homeSlides), findViewById(R.id.homeSlideDots))
        run {
            // On the row inside, not on the HorizontalScrollView: a scroller swallows the tap and never clicks (22 Dec 2026).
            findViewById<View>(R.id.todayChips).setOnClickListener { startActivity(Intent(this, AlertsActivity::class.java)) }
            findViewById<TextView>(R.id.tvHomeFooter).text =
                getString(R.string.app_name) + " " + BuildConfig.VERSION_NAME dot getString(R.string.app_tagline)
            findViewById<View>(R.id.btnAlerts).setOnClickListener { startActivity(Intent(this, AlertsActivity::class.java)) }
            // The backup chip (7 Oct): the backup's age, or Continue with Google.
            findViewById<View>(R.id.homeBackupTap).setOnClickListener { startActivity(BackupActivity.connectIntent(this)) }
            // The gear beside the bell: the app's own settings (7 Oct).
            findViewById<View>(R.id.btnMore).setOnClickListener { com.innovation313.roshankhata.ui.MoreSheet.showMenu(this, it) }
            // The shop button (11 Oct): the profile, the Google account and
            // every shop, in one sheet. Before any name is set it goes
            // straight to the profile, where the name is written.
            findViewById<View>(R.id.shopButton).setOnClickListener {
                if (com.innovation313.roshankhata.data.BusinessProfile.businessName(this).isNullOrBlank() &&
                    !com.innovation313.roshankhata.data.ViewerMode.isOn(this)
                ) {
                    startActivity(Intent(this, BusinessSettingsActivity::class.java)
                        .putExtra(BusinessSettingsActivity.EXTRA_FOCUS, BusinessSettingsActivity.FOCUS_NAME))
                } else {
                    com.innovation313.roshankhata.ui.ShopSheet.show(this)
                }
            }
        }
        fillGrid(findViewById(R.id.gridDaily), shown(daily), 3, compact = false)
        fillGrid(findViewById(R.id.gridBusiness), shown(business), 4, compact = true)
        fillGrid(findViewById(R.id.gridTools), shown(tools), 3, compact = true)
        equalizeTileHeights()
    }

    /**
     * One height for every tile in both grids: the tallest tile's own.
     *
     * Each tile measures to fit its label (see createTile), so in a script
     * with tall lines a tile holding a two-line name comes out taller than
     * one holding a single word. A grid of uneven tiles reads as a mistake,
     * so just before the first frame is drawn every tile is set to the
     * tallest height and that frame is skipped — the owner only ever sees the
     * finished, even grid. In English at normal size the tallest tile is the
     * 72dp minimum, so the screen is exactly as it was before.
     */
    private fun equalizeTileHeights() {
        // Two sizes of tile since 7 Oct (full in Every day, compact in
        // Business and Tools): each size is evened out among its own kind.
        val groups = featureViews.values.groupBy { it.getTag(R.id.tile_compact) == true }.values
        if (groups.isEmpty()) return
        val anchor = findViewById<View>(R.id.gridDaily)
        anchor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                anchor.viewTreeObserver.removeOnPreDrawListener(this)
                var changed = false
                groups.forEach { tiles ->
                    val tallest = tiles.maxOf { it.height }
                    if (tallest <= 0) return@forEach
                    tiles.filter { it.layoutParams.height != tallest }.forEach { tile ->
                        tile.layoutParams = tile.layoutParams.apply { height = tallest }
                        changed = true
                    }
                }
                // Skip this frame; the next layout pass draws the even grid.
                return !changed
            }
        })
    }

    private fun fillGrid(container: LinearLayout, features: List<Feature>, columns: Int, compact: Boolean) {
        container.removeAllViews()
        features.chunked(columns).forEach { rowFeatures ->
            val row = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.HORIZONTAL
            }
            rowFeatures.forEach { feature -> row.addView(createTile(feature, compact)) }

            // Pad a short last row with empty weight, so three tiles and two
            // tiles come out the same width instead of the pair stretching.
            //
            // The filler carries the same side margins as a tile. Without
            // them it was 2 x TILE_GAP_DP narrower than the slot it stands
            // in for, LinearLayout shared that space out among the real
            // tiles, and the last row came out wider than the rows above and
            // shifted out of line with them (seen on the Calculator tile, and
            // on the last two business tiles in right-to-left languages).
            val gap = (TILE_GAP_DP * resources.displayMetrics.density).toInt()
            repeat(columns - rowFeatures.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply {
                    marginStart = gap
                    marginEnd = gap
                })
            }
            container.addView(row)
        }
    }

    private fun createTile(feature: Feature, compact: Boolean): View {
        val tile = layoutInflater.inflate(R.layout.item_home_feature, null)
        tile.setTag(R.id.tile_compact, compact)

        // Inflating against a null parent throws away every layout_* attribute
        // in the file — the margin and the height included — and replacing
        // layoutParams here finishes the job. That is why widening the gap in
        // XML twice over changed nothing on screen: the value was being
        // discarded before it was ever measured. Set here instead, where it
        // survives.
        //
        // The height is a MINIMUM now, not a fixed value. 72dp was measured
        // against Latin text: two lines of 10sp fit with room to spare. Arabic,
        // Farsi, Sindhi and Urdu are drawn in a fallback font whose lines are
        // about half as tall again, so the second line of "Business Settings"
        // or "Products & Stock" in those languages was sliced off at the
        // bottom of the card — at normal text size too, not only when enlarged.
        // Each tile now measures its own content; equalizeTileHeights() then
        // gives every tile the tallest one's height, so the grid stays even.
        val gap = (TILE_GAP_DP * resources.displayMetrics.density).toInt()
        tile.minimumHeight = ((if (compact) TILE_HEIGHT_COMPACT_DP else TILE_HEIGHT_DP) * resources.displayMetrics.density).toInt()
        if (compact) {
            // Business / Tools tiles: four to a row, a smaller disc and glyph, a smaller label.
            val d = resources.displayMetrics.density
            tile.findViewById<android.widget.FrameLayout>(R.id.featureIconDisc).layoutParams =
                tile.findViewById<android.widget.FrameLayout>(R.id.featureIconDisc).layoutParams.apply { width = (38 * d).toInt(); height = (38 * d).toInt() }
            tile.findViewById<ImageView>(R.id.ivFeatureIcon).layoutParams =
                tile.findViewById<ImageView>(R.id.ivFeatureIcon).layoutParams.apply { width = (22 * d).toInt(); height = (22 * d).toInt() }
            tile.findViewById<TextView>(R.id.tvFeatureLabel).apply {
                textSize = 10f
                setPadding((4 * d).toInt(), paddingTop, (4 * d).toInt(), paddingBottom)
            }
        }
        tile.layoutParams = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f
        ).apply {
            marginStart = gap
            marginEnd = gap
            topMargin = gap
            bottomMargin = gap
        }
        // Every tile is the same brand-green card now (set in the layout),
        // with the header's bright gold for the icon — the owner's choice, to
        // match the Khata tools. The icon set is drawn white, so it is tinted
        // here rather than thirteen files being redrawn.
        // Two-tone icon in its own colours (6 Oct) on a rounded square in the
        // tile's tint — no colour filter, the drawable carries day and night.
        tile.findViewById<ImageView>(R.id.ivFeatureIcon).setImageResource(feature.iconRes)
        tile.findViewById<android.widget.FrameLayout>(R.id.featureIconDisc).backgroundTintList =
            android.content.res.ColorStateList.valueOf(
                androidx.core.content.ContextCompat.getColor(this@MainActivity, feature.tintRes))
        tile.findViewById<TextView>(R.id.tvFeatureLabel).setText(feature.labelRes)
        tile.setOnClickListener { startActivity(Intent(this, feature.destination)) }
        featureViews[feature.labelRes] = tile
        return tile
    }


    /**
     * Home stops reading the book while it is out of sight (30 Oct 2026, the speed review): its totals and late
     * collectors ran on in the back stack, so every save on a customer's page re-ran whole-book group-bys for a
     * screen nobody saw. onStart starts them again, on the book that is open then.
     */
    /** A cashier's look at the shop's totals ends as the screen is left (H4-13): before the next one draws its own. */
    override fun onPause() {
        BalancePrivacy.takeBack()
        super.onPause()
    }

    override fun onDestroy() {
        removeLock?.invoke()
        super.onDestroy()
    }

    override fun onStop() {
        totalsJob?.cancel()
        lateJob?.cancel()
        // A greeting is said once, as Home comes forward: back on Home later the bubble is not standing there still.
        findViewById<View>(R.id.hudhudGreeting)?.visibility = View.GONE
        super.onStop()
    }

    /**
     * The figures are re-read every time this screen comes forward, not once
     * when it is built.
     *
     * Each business is its own database FILE, and switching closes one and
     * opens another. A collector started in onCreate is bound to whichever
     * file was open then; after a switch it is listening to a shut book and
     * simply goes quiet, leaving whatever number it last read frozen on
     * screen. Clearing the task on every switch is the first guard and the
     * stronger one, but Home should not depend on someone else remembering
     * to do that — it can check for itself, and this is the screen where a
     * wrong figure is most believed.
     */
    override fun onStart() {
        super.onStart()

        // A language picked while this screen waited in the back stack does
        // not reach it by itself. Check first: if it has changed, this
        // instance is about to be replaced and there is no sense reading the
        // ledger for a screen that will not be shown.
        val before = builtInLocale
        builtInLocale = com.innovation313.roshankhata.ui.LocaleRefresh
            .refresh(this, before)
        if (before != null && before != builtInLocale) return

        observeTotals()
    }

    /** Kitab ki Muhar's one-time card (SealOffer): only while the open book's seal is off and it was never answered. */
    private fun showSealOffer() {
        lifecycleScope.launch {
            val show = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    com.innovation313.roshankhata.ui.SealOffer.shouldShow(
                        this@MainActivity,
                        com.innovation313.roshankhata.data.KhataDatabase.get(this@MainActivity).khataDao()
                    )
                }.getOrDefault(false)
            }
            if (isFinishing || isDestroyed) return@launch
            findViewById<View>(R.id.cardHomeSeal).visibility = if (show) View.VISIBLE else View.GONE
        }
    }

    override fun onResume() {
        super.onResume()
        // The eye may have been opened or closed on the Khata screen meanwhile (one setting, 10 Nov 2026).
        renderBalance()
        // A tool switched on here or on the other device, or first used, brings its tile; asked off the main thread.
        lifecycleScope.launch {
            val changed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.BusinessProfile.refreshTools(this@MainActivity, KhataDatabase.get(this@MainActivity).khataDao()) }.getOrDefault(false) }
            if (changed && !isFinishing && !isDestroyed) recreate()
        }
        tellIfBookWasRebuilt()
        // Play's own rating card, after real use and at most once in 120 days (M96); no question of ours before it.
        com.innovation313.roshankhata.ui.AppRating.maybeAsk(this)
        // The bell's count, from the ledger on this phone (HomeAlerts).
        lifecycleScope.launch {
            var day = com.innovation313.roshankhata.data.Routine.Day(emptyList())
            val alerts = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val dao = com.innovation313.roshankhata.data.KhataDatabase.get(this@MainActivity).khataDao()
                    val all = com.innovation313.roshankhata.data.HomeAlerts.compute(this@MainActivity, dao) { Format.moneyLtr(it) }
                    // The day's work, and the bell's rows it does not already say (24 Dec 2026): the page's own two lists.
                    day = com.innovation313.roshankhata.data.HomeRoutine.day(this@MainActivity, dao)
                    com.innovation313.roshankhata.data.HomeRoutine.also(day, all)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
            // A book that could not be read is not "nothing due" (22 Dec 2026): the bell carries a "!" and its screen
            // says so with Try again; Hudhud's greeting, which counts these rows, waits for a read that worked.
            val n = if (alerts == null) 0 else alerts.size + com.innovation313.roshankhata.data.RoutineWords.attention(day)
            findViewById<TextView>(R.id.tvAlertBadge)?.apply {
                visibility = if (n > 0 || alerts == null) View.VISIBLE else View.GONE
                text = if (alerts == null) "!" else if (n > 9) "9+" else n.toString()
            }
            findViewById<View>(R.id.btnAlerts).contentDescription = when {
                alerts == null -> getString(R.string.na_title) + ", " + getString(R.string.read_failed)
                n > 0 -> Digits.string(resources, R.string.bell_count, n)
                else -> getString(R.string.na_title)
            }
            paintWork(day)
            paintToday(alerts.orEmpty())
            if (alerts != null) greetOnce(n)
            warnOnce(day, alerts.orEmpty())
            maybeOfferBackup()
        }
        showSealOffer()
        paintHeaderLine()
        // Returning from another screen, the bar must point at Home again.
        showViewerNote()
        com.innovation313.roshankhata.ui.ZoneNote.paint(this, findViewById(R.id.tvHomeZone))
        // An heir who asked and is neither refused nor allowed: asked every time Home opens (Waris ki Chaabi).
        com.innovation313.roshankhata.ui.WarisAsk.onHome(this)
    }

    /**
     * The backup offer, once, when it means something (9 Oct).
     *
     * It used to be a page of the first run, before the owner had written a
     * single line: a Google sign-in for an empty book, one screen more
     * between him and his ledger. It is asked here instead, the first time
     * Home comes back with a customer in the book, no backup ever taken and
     * no Google account connected - after the tour, never over it. Either
     * answer ends it; the Home chip and the bell still say "Never backed up"
     * until a backup runs.
     */
    private suspend fun maybeOfferBackup() {
        val prefs = applicationContext.getSharedPreferences(OFFER_PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_BACKUP_OFFERED, false)) return
        if (!CoachMarkController.hasRun(this)) return
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) return
        if (com.innovation313.roshankhata.data.DriveAuth.isConnected(this)) return
        if (com.innovation313.roshankhata.data.BackupReminder.lastBackupAt(this) != 0L) return
        val hasCustomer = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.innovation313.roshankhata.data.KhataDatabase.get(this@MainActivity)
                    .khataDao().partiesWithBalanceOnce().isNotEmpty()
            } catch (e: Exception) { false }
        }
        if (!hasCustomer || isFinishing || isDestroyed) return
        prefs.edit().putBoolean(KEY_BACKUP_OFFERED, true).apply()
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(R.string.welcome_title)
            .setMessage(R.string.welcome_body)
            .setPositiveButton(R.string.welcome_connect) { _, _ ->
                startActivity(BackupActivity.connectIntent(this))
            }
            .setNegativeButton(R.string.welcome_skip, null)
            .show()
    }

    /**
     * The light header (P2, 7 Oct) needs a light status bar with dark icons by
     * day, and the reverse by night; the theme's green bar belongs to the
     * green-headed screens.
     */
    private fun lightHeaderBars() {
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        window.statusBarColor = androidx.core.content.ContextCompat.getColor(this, R.color.header_light_top)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !night
    }

    /** The day's work on Home (24 Dec 2026): how much is done, what is next, a tap for the list; gone when the day has none. */
    private fun paintWork(day: com.innovation313.roshankhata.data.Routine.Day) {
        val card = findViewById<View>(R.id.todayWork) ?: return
        val words = com.innovation313.roshankhata.data.AndroidWords(this)
        val rows = com.innovation313.roshankhata.data.RoutineWords.rows(day, words) { "" }
        card.visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
        if (rows.isEmpty()) return
        val next = rows.firstOrNull { it.step === day.next }
            ?: rows.firstOrNull { it.step.state != com.innovation313.roshankhata.data.Routine.State.DONE }
        findViewById<TextView>(R.id.tvTodayNext).text =
            if (next == null) getString(R.string.routine_all_done) else getString(R.string.routine_next, next.title)
        findViewById<TextView>(R.id.tvTodayDone).apply {
            text = com.innovation313.roshankhata.data.RoutineWords.progress(day, words)
            visibility = if (day.total > 0) View.VISIBLE else View.GONE
        }
        com.innovation313.roshankhata.ui.RoutineUi.bars(findViewById(R.id.todayBars), day)
        card.setOnClickListener { startActivity(Intent(this, AlertsActivity::class.java)) }
    }

    /**
     * The Today strip (7 Oct): one chip per kind of alert, with its count —
     * "Cheques · 2", "Late · 1" — the bell's list at a glance. The "updated"
     * notice is not today's work and stays in the bell alone.
     */
    private fun paintToday(alerts: List<com.innovation313.roshankhata.data.HomeAlerts.Alert>) {
        val strip = findViewById<View>(R.id.todayStrip) ?: return
        val chips = findViewById<LinearLayout>(R.id.todayChips)
        while (chips.childCount > 1) chips.removeViewAt(chips.childCount - 1)
        data class Chip(val label: Int, val bg: Int, val fg: Int)
        // An enum is not a value: its constants must be named in full.
        val look = mapOf(
            com.innovation313.roshankhata.data.HomeAlerts.Kind.CHEQUE to Chip(R.string.nav_cheques, R.color.tile_cheques_bg, R.color.fi_teal_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.PLAN to Chip(R.string.na_tag_late, R.color.tile_bills_bg, R.color.fi_gold_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.BILL to Chip(R.string.tile_bills, R.color.tile_stock_bg, R.color.fi_orange_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.EXPIRING to Chip(R.string.tile_expiry, R.color.tile_bin_bg, R.color.fi_red_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.STOCK to Chip(R.string.tile_products, R.color.tile_bills_bg, R.color.fi_gold_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.DRAWER to Chip(R.string.nav_cashbook, R.color.tile_cashbook_bg, R.color.fi_teal_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.BACKUP to Chip(R.string.today_backup, R.color.tile_backup_bg, R.color.fi_teal_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.BACKUP_FAILED to Chip(R.string.today_backup, R.color.tile_bin_bg, R.color.fi_red_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.BACKUP_OTHER_PHONE to Chip(R.string.today_backup, R.color.tile_bin_bg, R.color.fi_red_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.CASHFLOW to Chip(R.string.today_gap, R.color.tile_insights_bg, R.color.fi_blue_b),
            com.innovation313.roshankhata.data.HomeAlerts.Kind.SYNC to Chip(R.string.live_title, R.color.tile_bin_bg, R.color.fi_red_b)
        )
        val d = resources.displayMetrics.density
        alerts.groupBy { it.kind }.forEach { (kind, list) ->
            val c = look[kind] ?: return@forEach
            chips.addView(TextView(this).apply {
                // "Cheques · 2" when there are two; a single item is just its
                // name — "Backup · 1" read as a count of nothing (the owner's
                // note, 7 Oct).
                text = if (list.size > 1) getString(R.string.today_chip, getString(c.label), Format.ltr(list.size.toString()))
                    else getString(c.label)
                textSize = 11f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(androidx.core.content.ContextCompat.getColor(this@MainActivity, c.fg))
                background = androidx.core.content.ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_today_chip)
                backgroundTintList = android.content.res.ColorStateList.valueOf(
                    androidx.core.content.ContextCompat.getColor(this@MainActivity, c.bg))
                setPadding((10 * d).toInt(), (3 * d).toInt(), (10 * d).toInt(), (3 * d).toInt())
                // Its own tap, so TalkBack reads each chip; the strip around it is 48dp high and opens the same list.
                minHeight = (32 * d).toInt()
                gravity = android.view.Gravity.CENTER_VERTICAL
                setOnClickListener { startActivity(Intent(this@MainActivity, AlertsActivity::class.java)) }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            })
        }
        strip.visibility = if (chips.childCount > 1) View.VISIBLE else View.GONE
    }

    /**
     * The backup age under the summary cards, and the shop button
     * (7 Oct). Painted on every resume: a backup taken one screen away, or a
     * business switched, must show the moment Home is back, not after a
     * restart.
     */
    private fun paintHeaderLine() {
        val line = com.innovation313.roshankhata.data.BackupAge.line(this)
        // Until a Google account is connected the chip is the app's sign-in
        // (10 Oct): the Google G and "Continue with Google", one tap to the
        // account picker. The owner found that with the welcome screen gone
        // nothing on the front said the app could connect to Gmail at all.
        // A helper's read-only phone has nothing to back up, so it keeps the age.
        val drive = com.innovation313.roshankhata.data.DriveAuth
        val offerSignIn = !drive.isConnected(this) &&
            !com.innovation313.roshankhata.data.ViewerMode.isOn(this)
        findViewById<android.widget.ImageView>(R.id.ivHomeBackupIcon)?.apply {
            if (offerSignIn) {
                setImageResource(R.drawable.ic_google_g)
                imageTintList = null
            } else {
                setImageResource(R.drawable.ic_feature_backup)
                imageTintList = android.content.res.ColorStateList.valueOf(
                    androidx.core.content.ContextCompat.getColor(this@MainActivity, R.color.backup_ink))
            }
        }
        findViewById<TextView>(R.id.tvHomeBackupAge)?.apply {
            text = if (offerSignIn) getString(R.string.home_backup_to_drive) else line.text
            // On the light header the words are the deep gold whether stale
            // or fresh; stale is bold, fresh is not. The sign-in is bold.
            setTypeface(null, if (offerSignIn || line.stale) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
        // Read aloud with the account, which there is no room to print.
        findViewById<View>(R.id.homeBackupTap)?.contentDescription =
            if (offerSignIn) getString(R.string.home_backup_to_drive)
            else listOfNotNull(line.text, drive.accountName(this)).joinToString(", ")
        // The shop button (11 Oct): the shop's logo and name, and under it
        // what a tap opens - "Profile", or "Profile · Switch shop" when there
        // is more than one. With no name yet it asks for one, on a dashed edge.
        val saved = com.innovation313.roshankhata.data.BusinessProfile.businessName(this@MainActivity)
        val unnamed = saved.isNullOrBlank() && !com.innovation313.roshankhata.data.ViewerMode.isOn(this)
        findViewById<TextView>(R.id.tvHomeTitle)?.text =
            if (unnamed) getString(R.string.shop_add_name) else saved ?: getString(R.string.app_name)
        findViewById<TextView>(R.id.tvHomeSub)?.text = getString(when {
            unnamed -> R.string.shop_add_name_sub
            Businesses.list(this@MainActivity).size > 1 -> R.string.shop_sub_switch
            else -> R.string.shop_sub_profile
        })
        findViewById<View>(R.id.shopButton)?.apply {
            setBackgroundResource(if (unnamed) R.drawable.bg_shop_button_empty else R.drawable.bg_shop_button)
            contentDescription = (findViewById<TextView>(R.id.tvHomeTitle)?.text ?: "").toString() + ", " +
                (findViewById<TextView>(R.id.tvHomeSub)?.text ?: "")
        }
        findViewById<android.widget.ImageView>(R.id.ivShopLogo)?.let {
            com.innovation313.roshankhata.ui.ShopSheet.paintLogo(this@MainActivity, it, 9f)
        }
    }

    /** On a helper's read-only phone: whose copy, how old, tap for a fresh one. */
    private fun showViewerNote() {
        val note = findViewById<TextView>(R.id.tvHomeViewer) ?: return
        val viewer = com.innovation313.roshankhata.data.ViewerMode
        if (!viewer.isOn(this)) {
            note.visibility = View.GONE
            return
        }
        val at = viewer.dataAt(this)
        // The heir's copy of a shop (Waris ki Chaabi) says whose it is; a helper's copy as before.
        val heirOf = com.innovation313.roshankhata.data.WarisAndroid.heirCopyOf(this)
        note.text = if (heirOf != null) getString(R.string.waris_heir_copy_banner, com.innovation313.roshankhata.ui.Format.isolate(heirOf))
        else getString(
            R.string.viewer_banner,
            if (at > 0L) com.innovation313.roshankhata.ui.Format.dateTime(at)
            else getString(R.string.viewer_unknown_time)
        )
        note.visibility = View.VISIBLE
        note.setOnClickListener { startActivity(Intent(this, ViewerActivity::class.java)) }
    }

    /**
     * The same figures the ledger screen shows, read straight from the
     * database so the two can never drift apart.
     *
     * This is also the app's FIRST touch of the database after launch — so
     * it is where a ledger that will not open (corruption, a failed
     * migration) surfaces. Until now that surfaced as a crash, and a crash
     * on launch made the daily copies unreachable in the exact case they
     * were built for. Caught here instead: the owner is told plainly and
     * offered the copies screen, which deliberately never needs the live
     * database to run (see SnapshotsActivity — it works on the files).
     */
    /**
     * "N customers are paying later than usual", from each debtor's own
     * payment habit — the same rule and the same order as the Follow-up
     * screen the note opens. A count only, never an amount, so it shows the
     * same with balances hidden. Started and replaced with the totals (same
     * open book); a failure here only hides the note, since the totals
     * collector is the one that reports a ledger that will not open.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeLate() {
        lateJob?.cancel()
        tvHomeLate.visibility = View.GONE
        lateJob = lifecycleScope.launch {
            try {
                // Off the main thread when the book is not open (opened): a restore's swap or a rebuild holds its lock.
                val dao = KhataDatabase.opened(this@MainActivity).khataDao()
                dao.observePartiesWithBalance()
                    // The owing customers' lines a slice at a time, from these same parties (LedgerLines, 3 Nov 2026:
                    // in one answer they took 10.8 s on CI's emulator for a wholesaler's book).
                    .mapLatest { parties -> parties to com.innovation313.roshankhata.data.LedgerLines.owingOf(dao, parties) }
                    .combine(dao.observePromises()) { (parties, points), promiseRows ->
                        // One count for Home, the phone's bell and the computer (FollowUpRank.lateCount, BC-280): a customer
                        // who named a day still ahead ("after the harvest") is not counted late — same rule as Follow-up.
                        com.innovation313.roshankhata.data.FollowUpRank.lateCount(
                            parties, points, promiseRows.associate { it.partyId to it.due })
                    }
                    .flowOn(Dispatchers.Default)
                    .collectLatest { late ->
                        tvHomeLate.visibility = if (late > 0) View.VISIBLE else View.GONE
                        if (late > 0) {
                            tvHomeLate.text = Digits.quantity(resources, R.plurals.home_paying_late, late, late)
                        }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                tvHomeLate.visibility = View.GONE
            }
        }
    }

    private fun observeTotals() {
        // One collector at a time. Without this, every return to Home would
        // add another, each holding its own database handle.
        totalsJob?.cancel()
        observeLate()

        // If the open book has CHANGED, clear the figures before re-reading.
        // A brief blank is honest; another shop's balance sitting there until
        // the first row arrives is not, and on this screen it would be read
        // as this shop's money.
        val openBusiness = try {
            Businesses.active(this).id
        } catch (e: Exception) {
            null
        }
        if (openBusiness != null && totalsBusinessId != null && openBusiness != totalsBusinessId) {
            totalGet = 0.0
            totalGive = 0.0
            netBalance = 0.0
            totalsRead = false
            renderBalance()
        }
        totalsBusinessId = openBusiness

        totalsJob = lifecycleScope.launch {
            try {
                // The book as it stands once it is open, awaited off the main thread (2 Dec 2026, the C2 follow-up): Home's
                // onStart called get() here on the main thread, which waited on the book's lock for a whole daily-copy
                // restore, or folded a whole daily copy itself when the book was being rebuilt.
                val dao = KhataDatabase.opened(this@MainActivity).khataDao()
                dao.observePartiesWithBalance().collectLatest { parties ->
                    // One rule for every screen's two totals (PartyTotals, 30 Oct 2026).
                    val sides = com.innovation313.roshankhata.data.PartyTotals.of(parties.map { it.balance })
                    tvHomeFirst.visibility = if (parties.isEmpty() && !com.innovation313.roshankhata.data.ViewerMode.isOn(this@MainActivity)) View.VISIBLE else View.GONE
                    totalGet = sides.get
                    totalGive = sides.give
                    netBalance = sides.net
                    totalsRead = true
                    renderBalance()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Cancellation is this screen replacing its own collector, not
                // a ledger that will not open. It is an Exception like any
                // other, so without this it would fall into the branch below
                // and accuse a perfectly healthy database — a recovery dialog
                // every time the owner came back to Home.
                throw e
            } catch (e: Exception) {
                offerRecovery()
            }
        }
    }

    private var recoveryNoticeShown = false

    /**
     * A book SQLite called corrupt was kept aside and the phone opened one rebuilt from the newest whole daily
     * copy, or an empty one (8 Nov 2026 review, C3, [com.innovation313.roshankhata.data.BookRecovery]): said once,
     * with the Daily copies door. Automatic Drive backups wait until this has been read.
     */
    private fun tellIfBookWasRebuilt() {
        if (recoveryNoticeShown) return
        val notice = com.innovation313.roshankhata.data.BookRecovery.notice(this) ?: return
        recoveryNoticeShown = true
        val body = StringBuilder(
            notice.copyAt?.let { getString(R.string.book_recovered_from, Format.dateOnly(it)) }
                ?: getString(R.string.book_recovered_none_phone)
        )
        notice.kept?.let { body.append("\n\n").append(getString(R.string.book_corrupt_kept, it)) }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(R.string.book_recovered_title)
            .setMessage(body.toString())
            .setCancelable(false)
            .setPositiveButton(R.string.daily_copies) { _, _ ->
                com.innovation313.roshankhata.data.BookRecovery.acknowledge(this)
                startActivity(Intent(this, SnapshotsActivity::class.java))
            }
            .setNegativeButton(R.string.close) { _, _ -> com.innovation313.roshankhata.data.BookRecovery.acknowledge(this) }
            .show()
    }

    /**
     * The door that must exist precisely when nothing else works. Restoring
     * a daily copy closes and replaces the database FILE — no Room open is
     * needed on the broken ledger, and today's ledger is kept first, so
     * trying a copy costs nothing even if the copy turns out damaged.
     */
    private fun offerRecovery() {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(R.string.db_broken_title)
            .setMessage(R.string.db_broken_body)
            .setCancelable(false)
            .setPositiveButton(R.string.daily_copies) { _, _ ->
                startActivity(Intent(this, SnapshotsActivity::class.java))
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    /** What each figure last showed, so a change counts from there (2 Oct). Null = not shown yet. */
    private var shownNet: Double? = null
    private var shownGet: Double? = null
    private var shownGive: Double? = null

    private fun renderBalance() {
        val hidden = BalancePrivacy.totalsHidden(this)
        if (hidden) {
            // Hidden figures never animate: a change chip would leak the size.
            tvNetBalance.text = BalancePrivacy.MASK
            shownNet = null; shownGet = null; shownGive = null
        } else if (!totalsRead) {
            tvNetBalance.text = "\u2013"
            shownNet = null; shownGet = null; shownGive = null
        } else {
            // Figures go straight to their value (5 Oct, the owner's call: a
            // count-up showed amounts that were never true). What CHANGED since
            // the last showing rises beside "to get" and "to give" as a chip —
            // each on its own figure, never a net across different people.
            // The two halves (to get / to give) and their change chips moved
            // to the Khata screen with the cards (7 Oct); Home shows the net.
            // The net carries its sign (21 Oct 2026): it was shown without one, so a shop that owes
            // its suppliers more than its customers owe it read as being owed that much.
            tvNetBalance.text = if (Money.isNegative(netBalance)) Format.signedIfNegative(netBalance) else Format.money(netBalance)
            shownNet = netBalance; shownGet = totalGet; shownGive = totalGive
        }
        // Read aloud: the figure and that a tap hides it, or, while hidden, only that a tap shows it - never the figure.
        findViewById<View>(R.id.balanceRow).contentDescription =
            if (hidden) getString(R.string.net_balance) + ", " + getString(R.string.balance_show)
            else getString(R.string.net_balance) + ", " + tvNetBalance.text + ", " + getString(R.string.balance_hide)
        ivEye.setImageResource(
            if (hidden) R.drawable.ic_eye_closed else R.drawable.ic_eye_open
        )
        // The whole figure on one line at any text size (31 Oct 2026): the card's width less its padding and the eye.
        val row = findViewById<View>(R.id.balanceRow)
        row.post {
            val eyeRoom = ivEye.width + ((ivEye.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { it.marginStart + it.marginEnd } ?: 0)
            com.innovation313.roshankhata.ui.FitOneLine.fit(tvNetBalance, row.width - row.paddingStart - row.paddingEnd - eyeRoom, minScale = 0f)
        }
    }

    /**
     * First run only: a short tour of this screen, spotlighting real tiles one
     * at a time. Never a full-screen slide — every step points at the actual
     * card the owner will tap later.
     */
    /**
     * A shop with no trade is asked for one before anything else (31 Oct 2026, the owner: the app is for every
     * shop, not only agriculture). A first run closed on the shop-type page, or a book from before trades,
     * came to Home with none and was silently taken for an agri shop (Trade.DEFAULT): the item and unit hints,
     * the seasons and the harvest days all followed. Windows already required it (TradeKit). The page cannot
     * be closed without a choice; "General shop" fits any. A helper's read-only phone is not asked. Asked
     * here, after App Lock, rather than on the way in: the first-run steps open Home as unlocked.
     *
     * @return true when the page was shown (the tour waits for the next Home).
     */
    private fun askTradeIfMissing(): Boolean {
        if (com.innovation313.roshankhata.data.BusinessProfile.trade(this) != null || com.innovation313.roshankhata.data.ViewerMode.isOn(this)) return false
        com.innovation313.roshankhata.ui.TradePicker.show(this, null, required = true) { trade ->
            com.innovation313.roshankhata.data.BusinessProfile.setTrade(this, trade)
            // Home's tiles, hints and the tour follow the trade: draw Home again with it.
            recreate()
        }
        return true
    }

    /**
     * An older book's country, asked once (5 Nov 2026, the owner's yes to the setup plan). A book
     * set up before the country step (21 Oct 2026), or whose first run was left before it, never
     * saved one, and an unsaved country reads as Pakistan (+92, Rs, NTN/STRN, Rabi/Kharif). The
     * new setup always saves one. Here only the SIM's or the network's country counts - a strong
     * sign, unlike a phone's language region (many Pakistani phones say "English (United
     * States)"): when it names another country the owner is asked once, that country first on the
     * page and Pakistan ticked as what the book has used; when it names Pakistan, Pakistan is saved
     * and nothing is asked. Closing the page keeps Pakistan; Business Profile changes it any time.
     * The currency sign and calendar change only from their defaults, as in Business Profile. A
     * helper's read-only phone is not asked.
     *
     * @return true when the page was shown (the tour waits for the next Home).
     */
    private fun askCountryOnce(): Boolean {
        val bp = com.innovation313.roshankhata.data.BusinessProfile
        val setup = com.innovation313.roshankhata.data.SetupProgress
        if (bp.hasCountry(this) || com.innovation313.roshankhata.data.ViewerMode.isOn(this) || setup.countryAsked(this)) return false
        val region = com.innovation313.roshankhata.ui.DeviceRegion.ofTelephony(this) ?: return false
        val pakistan = com.innovation313.roshankhata.data.ShopCountry.PAKISTAN
        if (region == pakistan.code) {
            bp.setCountry(this, pakistan)
            return false
        }
        setup.markCountryAsked(this)
        com.innovation313.roshankhata.ui.CountryPicker.show(this, current = pakistan, fromPhone = region) { picked ->
            if (isFinishing || isDestroyed) return@show
            val defaultSign = bp.currency(this) == com.innovation313.roshankhata.data.Currency.DEFAULT
            val gregorian = bp.calendar(this) == com.innovation313.roshankhata.data.ShopCalendar.Kind.GREGORIAN
            bp.setCountry(this, picked)
            if (defaultSign && picked != com.innovation313.roshankhata.data.ShopCountry.OTHER &&
                picked.currencySign != com.innovation313.roshankhata.data.Currency.DEFAULT
            ) {
                com.innovation313.roshankhata.data.Currency.set(this, picked.currencySign)
            }
            if (gregorian && picked.calendar != com.innovation313.roshankhata.data.ShopCalendar.Kind.GREGORIAN) {
                com.innovation313.roshankhata.data.ShopCalendar.set(this, picked.calendar)
            }
            // Home's money, hints and dates follow the country: draw Home again with it.
            recreate()
        }
        return true
    }

    private fun maybeShowCoachMarks() {
        if (CoachMarkController.hasRun(this)) return

        val root = findViewById<android.view.ViewGroup>(android.R.id.content)
            .getChildAt(0) as? android.view.ViewGroup ?: return

        // Ten steps in screen order, never back up (9 Oct): the figure, the
        // backup, each of the six daily tiles, then Business and Tools as a
        // section each. The sixteen-step tour had jumped between the grids;
        // a six-step cut then skipped Plans and Expiry for a "See all" step
        // the owner found meaningless. Every tile on screen is now either
        // lit on its own or named in its section's step.
        val steps = listOfNotNull(
            findViewById<View>(R.id.balanceRow)?.let { row ->
                CoachMarkController.Step(
                    target = row,
                    titleRes = R.string.net_balance,
                    descRes = R.string.coach_desc_balance,
                    cornerRadiusDp = 12f,
                    // Tight. "NET BALANCE" sits directly above this row, and a
                    // wider ring lights the caption along with the figure.
                    paddingDp = 3f
                )
            },
            findViewById<View>(R.id.homeBackupTap)?.takeIf { it.visibility == View.VISIBLE }?.let { chip ->
                CoachMarkController.Step(
                    target = chip,
                    titleRes = R.string.coach_title_backup,
                    descRes = R.string.coach_desc_backup,
                    cornerRadiusDp = 12f,
                    paddingDp = 3f
                )
            },
            tileStep(R.string.nav_khata, R.string.coach_title_nav_khata, R.string.coach_desc_nav_khata),
            tileStep(R.string.nav_cashbook, R.string.coach_title_nav_cashbook, R.string.coach_desc_nav_cashbook),
            // Cheques was never in this list (10 Oct): the comment above said
            // six daily tiles and five were listed, so the tour went from
            // Cashbook to Bills over it. Not a double tap, as first thought.
            tileStep(R.string.nav_cheques, R.string.coach_title_nav_cheques, R.string.coach_desc_nav_cheques),
            tileStep(R.string.supplier_bills, R.string.coach_title_bills, R.string.coach_desc_bills),
            tileStep(R.string.nav_plans, R.string.coach_title_nav_plans, R.string.coach_desc_nav_plans),
            if (com.innovation313.roshankhata.data.TradeFeatures.expiryDaily(this))
                tileStep(R.string.tile_expiry, R.string.coach_title_stock, R.string.coach_desc_stock)
            else tileStep(R.string.tile_products, R.string.coach_title_products, R.string.coach_desc_products),
            // The two smaller sections as one step each: the owner is told
            // what lives there, not walked through eight tiles he has not
            // needed yet.
            findViewById<View>(R.id.gridBusiness)?.let { grid ->
                CoachMarkController.Step(grid, R.string.coach_title_business, R.string.coach_desc_business,
                    cornerRadiusDp = 22f, paddingDp = 4f)
            },
            findViewById<View>(R.id.gridTools)?.let { grid ->
                CoachMarkController.Step(grid, R.string.coach_title_tools, R.string.coach_desc_tools,
                    cornerRadiusDp = 22f, paddingDp = 4f)
            }
        )

        if (steps.isEmpty()) return

        // The tour is a nicety, not the app. If anything in it goes wrong on a
        // device we have not seen, mark it done and carry on — a shopkeeper
        // locked out of their own ledger by a broken tutorial is far worse
        // than one who never sees the tutorial.
        // A moment on Home first (9 Oct): straight after the shop-type page the
        // dim fell before the owner had seen the screen it was explaining.
        root.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            try {
                CoachMarkController(this, root, steps, onFinished = {
                    sizeGridTail()
                    // Back to the top, where Home opens: the tour ends low on
                    // Tools and left Home scrolled there, the first row half
                    // under the header (seen in the owner's screenshots).
                    findViewById<android.widget.ScrollView>(R.id.featureScroll)?.smoothScrollTo(0, 0)
                }).start()
            } catch (e: Exception) {
                android.util.Log.e("Home", "walkthrough failed", e)
                CoachMarkController.markRun(this)
            }
        }, TOUR_DELAY_MS)
    }

    private fun tileStep(labelRes: Int, titleRes: Int, descRes: Int): CoachMarkController.Step? =
        featureViews[labelRes]?.let { tile ->
            // The whole tile, icon and label together, with a hair of air
            // round it so the gold ring sits just outside the card's own
            // edge rather than on it (the tile's corner is 18dp; 22dp at
            // 4dp out keeps the two curves concentric).
            CoachMarkController.Step(
                target = tile,
                titleRes = titleRes,
                descRes = descRes,
                cornerRadiusDp = 22f,
                paddingDp = 4f
            )
        }

    /**
     * No extra room under the grid (9 Oct).
     *
     * The sixteen-step tour needed most of a screen of empty space below the
     * last row, so it could lift a Tools tile to the top with its card
     * beneath; during the tour the owner could scroll into that blank page.
     * The tour now ends at the Business and Tools sections, each lit whole, and its card
     * fits below or above them without any scrolling room. The spacer is kept
     * at zero rather than deleted so an older layout id stays valid.
     */
    private fun sizeGridTail() {
        val tail = findViewById<View>(R.id.gridTailSpace) ?: return
        val params = tail.layoutParams
        if (params.height != 0) {
            params.height = 0
            tail.layoutParams = params
        }
    }

    companion object {
        /** The tag of the sheet Home wears while the book opens off the main thread ([holdTapsUntilTheBookOpens]). */
        internal const val BOOK_WAIT_TAG = "home_book_wait"
        /** How long that sheet is clear before its spinner shows (an open that quick is never seen). */
        private const val BOOK_WAIT_SPINNER_MS = 300L

        /** Home asks once to set up backup (maybeOfferBackup). */
        private const val OFFER_PREFS = "home_offers"
        private const val KEY_BACKUP_OFFERED = "backup_offered"

        /** How long Home is seen before the first-run tour dims it. */
        private const val TOUR_DELAY_MS = 600L

        /** Hudhud nods on Home this many times on a phone, then stands still. */
        private const val HUDHUD_NODS = 3
        /** The greeting bubble's rise into place. */
        private const val GREET_RISE_MS = 240L

        /** After the grid has settled (and after the tour's dimming would have begun). */
        private const val HUDHUD_NOD_AFTER_MS = 1200L
        /** His sense is read this long after Home opens, off the screen's thread. */
        private const val HUDHUD_WARM_AFTER_MS = 1500L

        /** Tiles per row in the feature grid. */
        private const val TILE_HEIGHT_COMPACT_DP = 62f

        /** Tile height, in dp. Set here because the layout file's value is
         *  discarded when a tile is inflated against a null parent. */
        private const val TILE_HEIGHT_DP = 72f

        /** Space around each tile, in dp. Neighbours end up twice this apart. */
        private const val TILE_GAP_DP = 5f

        /**
         * Set by the gate. MainActivity is not exported and cannot be launched
         * from outside the app, so this is a routing hint rather than a
         * security boundary — the real boundary is that the gate never starts
         * this activity until the lock has been cleared.
         */
        const val EXTRA_UNLOCKED = "unlocked"

        /** The screen a reminder notification asked for; see ReminderWorker. */
        const val EXTRA_OPEN = "open_screen"

        /** The shop a notice is about (its id); a tap in another shop asks which first. */
        const val EXTRA_OPEN_BUSINESS = "open_business"

        /** Extras for the screen EXTRA_OPEN names, carried through the gate and the lock (Automations). */
        const val EXTRA_OPEN_ARGS = "open_screen_args"

        /** The only screens EXTRA_OPEN may name: the ones reminders open. */
        private val OPENABLE = listOf(
            AlertsActivity::class.java,
            BackupActivity::class.java,
            ChequesActivity::class.java,
            PlansActivity::class.java,
            ExpiringActivity::class.java,
            BusinessSwitchActivity::class.java,
            // The automations' places (31 Oct 2026).
            FollowUpActivity::class.java,
            CashbookActivity::class.java,
            OrdersActivity::class.java,
            LedgerReportActivity::class.java,
            // A payment a wallet app announced (PaymentVoice): the customer's form, or the list to choose from.
            PartyDetailActivity::class.java,
            KhataActivity::class.java,
            // An heir's request (Waris ki Chaabi, 7 Nov 2026): the place to refuse, in the shop it is about.
            WarisActivity::class.java
        )
    }
}
