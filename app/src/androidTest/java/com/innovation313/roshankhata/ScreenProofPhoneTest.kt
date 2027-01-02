package com.innovation313.roshankhata

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.TextSize
import com.innovation313.roshankhata.data.ThemeMode
import com.innovation313.roshankhata.data.Trade
import com.innovation313.roshankhata.ui.CoachMarkController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Pictures of the phone's screens to LOOK at (31 Oct 2026, the owner: "aap mujhse behtar screen dekh rahe ho" —
 * he has no time to open every screen again and again). EveryScreenOpensTest proves nothing crashes; it cannot see a
 * figure cut to "Rs", a word broken a letter a line, or text gone dark on dark. These are taken on the owner's own
 * width (screen-proof.sh sets the emulator to 360 dp) in four looks: English at 150% text by day for a kiryana, Urdu
 * at 150% by night for an agri shop, Bengali at normal size by night for a clothes shop, Indonesian at 85% by day
 * for a pharmacy. They are saved to Download/screen-proof/<look>/ and the screen-proof workflow puts them on the
 * `screen-proof` pre-release. The book is the made-up shop EveryScreenOpensTest seeds, plus one large account so the
 * totals show seven digits. No real name or number.
 */
@RunWith(Parameterized::class)
class ScreenProofPhoneTest(
    private val look: String,
    private val language: String,
    private val level: Int,
    private val phoneScale: Float,
    private val dark: Boolean,
    private val trade: Trade
) {

    private val app: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun ready() = ScreenProofKit.apply(app, language, level, phoneScale, dark, trade)

    @After
    fun back() = ScreenProofKit.reset(app)

    @Test
    fun theScreens() {
        val seed = EveryScreenOpensTest.seed(app)
        val big = bigAccount()
        fun open(cls: Class<out Activity>, extras: Intent.() -> Unit = {}) = Intent(app, cls).apply(extras)

        shoot("01-home", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) })
        shoot("02-khata", open(KhataActivity::class.java))
        shoot("03-customer", open(PartyDetailActivity::class.java) { putExtra(PartyDetailActivity.EXTRA_PARTY_ID, big) })
        shoot("04-add-entry", open(PartyDetailActivity::class.java) {
            putExtra(PartyDetailActivity.EXTRA_PARTY_ID, big)
            putExtra(PartyDetailActivity.EXTRA_VOICE_AMOUNT, 1234567.0)
            putExtra(PartyDetailActivity.EXTRA_VOICE_IS_GIVEN, true)
        }, settleMs = 2500)
        shoot("05-receipt", open(EntryDetailActivity::class.java) {
            putExtra(EntryDetailActivity.EXTRA_ENTRY_ID, seed.entryId)
            putExtra(EntryDetailActivity.EXTRA_PARTY_NAME, "Test Kisan")
        })
        shoot("06-ledger-report", open(LedgerReportActivity::class.java))
        shoot("07-stock-register", open(InspectorReportActivity::class.java))
        shoot("08-sales-register", open(RegisterReportActivity::class.java))
        shoot("09-insights", open(InsightsActivity::class.java), settleMs = 2500)
        shoot("10-cash-flow", open(CashFlowActivity::class.java))
        shoot("11-cashbook", open(CashbookActivity::class.java))
        shoot("12-cheques", open(ChequesActivity::class.java))
        shoot("13-plans", open(PlansActivity::class.java))
        shoot("14-bills", open(BillsActivity::class.java))
        shoot("15-products", open(ProductsActivity::class.java))
        shoot("16-rate-list", open(RateListActivity::class.java))
        shoot("17-counter", open(CounterSaleActivity::class.java), settleMs = 2500)
        shoot("18-orders", open(OrdersActivity::class.java))
        shoot("18b-jobs", open(JobsActivity::class.java))
        shoot("19-sales-report", open(SalesReportActivity::class.java), settleMs = 2500)
        shoot("20-expiring", open(ExpiringActivity::class.java))
        shoot("21-invoices", open(InvoicesActivity::class.java))
        shoot("22-invoice-editor", open(InvoiceEditorActivity::class.java) { putExtra(InvoiceEditorActivity.EXTRA_INVOICE_ID, seed.invoiceId) })
        shoot("23-follow-up", open(FollowUpActivity::class.java))
        shoot("24-business-profile", open(BusinessSettingsActivity::class.java))
        shoot("25-backup", open(BackupActivity::class.java))
        shoot("26-staff", open(StaffActivity::class.java))
        shoot("27-zakat", open(ZakatActivity::class.java))
        shoot("28-calculator", open(CalculatorActivity::class.java))
        shoot("01b-todays-work", open(AlertsActivity::class.java))
        // The day book (3 Nov 2026): the day report's figures over the day's every entry.
        shoot("37-day-book", open(DayBookActivity::class.java), settleMs = 2000)
        shoot("38-lapsed", open(LapsedActivity::class.java), settleMs = 2000)
        // A feature's first-open sheet (1 Nov 2026), as the owner meets it.
        com.innovation313.roshankhata.ui.FeatureIntro.forget(app, com.innovation313.roshankhata.ui.FeatureIntro.Topic.CHEQUES)
        shoot("29-intro-cheques", open(ChequesActivity::class.java), settleMs = 2000)
        // The card after Save and the entry wearing "New" (1 Nov 2026).
        val newest = runBlocking { KhataDatabase.get(app).khataDao().observeEntries(big).first().maxByOrNull { it.timestamp }?.id }
        statementProof(big)
        shoot("30-saved-card", open(PartyDetailActivity::class.java) { putExtra(PartyDetailActivity.EXTRA_PARTY_ID, big) }, settleMs = 1200) { a ->
            val d = a as PartyDetailActivity
            newest?.let { d.showNewEntry(it) }
            com.innovation313.roshankhata.ui.SavedCard.show(
                d, d.getString(R.string.saved), d.getString(R.string.i_gave) + " \u00b7 Rs 600 \u00b7 RK-900103",
                anchor = d.findViewById(R.id.bottomBarContainer), onUndo = {}, onShare = {}, millis = 15000
            )
        }
        // The 3 Nov 2026 animations, as each ends (this emulator runs with animations off, so every one is drawn in
        // its last state): their words at 150%, in Urdu, by night, on the phone's own width.
        shoot("32-restore-steps", open(BackupActivity::class.java)) { a ->
            val r = a.resources
            val steps = com.innovation313.roshankhata.ui.RestoreSteps.show(
                a, a.getString(R.string.restoring),
                a.getString(R.string.restore_backup_of, com.innovation313.roshankhata.ui.Format.dateTime(ScreenProofKit.now - DAY)),
                listOf(
                    // The counts as the restore says them (RestoreSteps.counts: figures in 0-9), not a line of the proof's own.
                    com.innovation313.roshankhata.ui.RestoreSteps.Step(
                        a.getString(R.string.restore_step_checked), com.innovation313.roshankhata.ui.RestoreSteps.counts(r, 1240, 86, 12)
                    ),
                    com.innovation313.roshankhata.ui.RestoreSteps.Step(a.getString(R.string.restore_step_kept), a.getString(R.string.restore_step_kept_why)),
                    com.innovation313.roshankhata.ui.RestoreSteps.Step(a.getString(R.string.restore_step_replaced)),
                    com.innovation313.roshankhata.ui.RestoreSteps.Step(a.getString(R.string.restore_step_photos))
                )
            )
            steps.done(0); steps.done(1); steps.done(2); steps.skipped(3, a.getString(R.string.restore_step_no_photos))
            steps.finish(a.getString(R.string.restore_done), a.getString(R.string.restore_no_images), a.getString(R.string.restore_open_book)) {}
        }
        shoot("33-doc-converted", open(InvoicesActivity::class.java)) { a ->
            val kinds = com.innovation313.roshankhata.data.DocKind
            com.innovation313.roshankhata.ui.DocConvertedSheet.show(
                a,
                listOf(
                    com.innovation313.roshankhata.data.DocChain.Node(kinds.QUOTATION, "Q-000012"),
                    com.innovation313.roshankhata.data.DocChain.Node(kinds.SALES_ORDER, "SO-000008"),
                    com.innovation313.roshankhata.data.DocChain.Node(kinds.CHALLAN, null),
                    com.innovation313.roshankhata.data.DocChain.Node(kinds.INVOICE, null)
                ),
                { k -> a.getString(com.innovation313.roshankhata.data.WordIds.string(kinds.wordKey(k))) },
                // The line as the convert says it (DocConvertedSheet.line), money in the shop's own format.
                com.innovation313.roshankhata.ui.DocConvertedSheet.line(a.resources, BIG_NAME, 3, 1_234_567.0, kinds.SALES_ORDER),
                onOpen = {},
                // The new document to the customer's chat (3 Nov 2026), shown as the convert shows it.
                onSend = {}
            )
        }
        shoot("34-pdf-making", open(PartyDetailActivity::class.java) { putExtra(PartyDetailActivity.EXTRA_PARTY_ID, big) }) { a ->
            com.innovation313.roshankhata.ui.PdfMaking.start(a).page(2, 5)
        }
        // The price check (3 Nov 2026): a made-up product's two prices, its shelf and its place.
        shoot("36-price-check", open(ProductsActivity::class.java)) { a ->
            val product = com.innovation313.roshankhata.data.Product(
                id = 987_654, name = "Confidor 250 ml", nameKey = "confidor 250 ml", normalisedName = "confidor 250 ml",
                company = "Test Co.", defaultUnit = "bottle", salePrice = 1_250.0, creditPrice = 1_350.0,
                barcode = "8964000123457", note = "Rack 3, store room"
            )
            val stock = com.innovation313.roshankhata.data.Stock.ProductStock(product.id, product.name, 30.0, 6.0, 0.0, "bottle", "bottle")
            com.innovation313.roshankhata.ui.PriceCheckSheet.show(a, product, stock, onBuyers = {}, onEdit = {})
        }
        // The setup (5 Nov 2026, the owner's approved mockup): its three steps and the country page, as an owner
        // walking back through them sees them - the language and trade in use marked, the shop's details filled.
        val setup = app.getSharedPreferences("setup", Context.MODE_PRIVATE)
        setup.edit().putBoolean("started", true).putBoolean("done", false).commit()
        try {
            shoot("39-setup-language", open(LanguageActivity::class.java))
            shoot("40-setup-shop-type", open(ShopTypeActivity::class.java))
            shoot("41-setup-details", open(ShopNameActivity::class.java))
            // The phone box with the country's calling code in front, scrolled into sight.
            shoot("43-setup-phone", open(ShopNameActivity::class.java)) { a ->
                val phone = a.findViewById<android.view.View>(R.id.shopPhoneBox)
                phone.requestRectangleOnScreen(android.graphics.Rect(0, 0, phone.width, phone.height + 400), true)
            }
            shoot("42-setup-country", open(ShopNameActivity::class.java)) { a ->
                a.findViewById<android.view.View>(R.id.btnShopCountry).performClick()
            }
        } finally {
            setup.edit().putBoolean("done", true).commit()
        }
        // The setting sheet in both states (9 Nov 2026): On with its red outlined turn-off button, Off with the filled
        // green turn-on one - the owner's photo showed a grey fill and a bar behind "Turn off".
        for (on in listOf(true, false)) {
            shoot(if (on) "44-setting-sheet-on" else "45-setting-sheet-off", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }) { a ->
                com.innovation313.roshankhata.ui.SettingSheet.show(
                    a,
                    icon = R.drawable.ic_menu_radar,
                    tile = R.color.tile_followup_bg,
                    title = a.getString(R.string.radar_title),
                    on = on,
                    summary = a.getString(R.string.radar_switch_help),
                    more = a.getString(R.string.radar_private),
                    actionLabel = a.getString(if (on) R.string.radar_turn_off else R.string.radar_turn_on),
                    danger = on
                ) {}
            }
        }
        // Heir Access (9 Nov 2026): the three steps, the caution and "Books I am heir to".
        shoot("46-heir-access", open(WarisActivity::class.java), settleMs = 2000)
        // The logo maker's two steps (10 Nov 2026): the designs, then the round seal opened large to be changed.
        shoot("47-logo-maker", open(LogoMakerActivity::class.java), settleMs = 2500)
        shoot("48-logo-edit", open(LogoMakerActivity::class.java), settleMs = 2500) { a ->
            val rv = a.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvLogos)
            rv.findViewHolderForAdapterPosition(3)?.itemView?.performClick()
        }
        // The seal with shops named in every script and at every length (11 Nov 2026): joined letters stay joined,
        // a long name stays inside its band. Made-up names (lesson 80).
        save("49-seal-names.png", sealNames())
        // The made logos with a tall Urdu name (BC-2881) and the price list's figures one under the other (BC-2882).
        save("49-logos-tall-names.png", com.innovation313.roshankhata.LogoInkOnDeviceTest.sheet(app))
        save("49-price-list-figures.png", com.innovation313.roshankhata.LogoInkOnDeviceTest.prices(app))
        // Hudhud (12 Nov 2026): an answer with its customers (his own chip's words, asked as typed) and a help page, on
        // his sheet over Home, silent. Home's own picture (01) shows his bar.
        shoot("50-hudhud-answer", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }) { a ->
            com.innovation313.roshankhata.ui.HudhudSheet.open(a, ask = a.getString(R.string.vq_who_owes_most), speak = false)
        }
        shoot("51-hudhud-help", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }) { a ->
            com.innovation313.roshankhata.ui.HudhudSheet.open(a, ask = a.getString(R.string.faq_q_backup), speak = false)
        }
        // Marhala 2 (12 Nov 2026): the morning greeting on Home, today's summary, an entry said as a fact (the made-up
        // customer's name) and when he will pay, each on his sheet, silent.
        com.innovation313.roshankhata.ui.HudhudGreet.forget(app)
        shoot("52-hudhud-greeting", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }, settleMs = 2500)
        com.innovation313.roshankhata.ui.HudhudGreet.greeted(app)
        shoot("53-hudhud-today", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }) { a ->
            com.innovation313.roshankhata.ui.HudhudSheet.open(a, today = true, speak = false)
        }
        shoot("54-hudhud-entry", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }) { a ->
            com.innovation313.roshankhata.ui.HudhudSheet.open(a, ask = "$BIG_NAME ko 500 diye", speak = false)
        }
        shoot("55-hudhud-radar", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }) { a ->
            com.innovation313.roshankhata.ui.HudhudSheet.open(a, ask = "$BIG_NAME kab dega", speak = false)
        }
        // A long answer (23 Dec 2026, BC-2742): the list and the text above with the check row up, at the top and at the end of the
        // scroll, where the owner saw words over words.
        for ((name, words) in listOf("long-list" to R.string.vq_who_owes_most, "long-text" to R.string.faq_q_backup)) for (end in listOf(false, true)) {
            shoot("55-hudhud-$name${if (end) "-end" else ""}", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }) { a ->
                val sheet = com.innovation313.roshankhata.ui.HudhudSheet.open(a, ask = a.getString(words), speak = false)
                val scroll = sheet?.findViewById<androidx.core.widget.NestedScrollView>(R.id.hudScroll)
                scroll?.postDelayed({
                    sheet.findViewById<android.view.View>(R.id.hudCheckRow)?.visibility = android.view.View.VISIBLE
                    if (end) scroll.postDelayed({ scroll.scrollTo(0, scroll.getChildAt(0).height) }, 200)
                }, 900)
            }
        }
        // The choices as rows, one of them open, and the pictures the book keeps (2 Jan 2027), made up, in every look; the last with Home's
        // balance hidden.
        try {
            for (scene in HudhudCardScenes.Scene.values()) {
                shoot(scene.picture, open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }, settleMs = 2500) { a -> HudhudCardScenes.open(a, scene) }
            }
            BalancePrivacy.setHidden(app, true)
            shoot("66-hudhud-pictures-hidden", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }, settleMs = 2500) { a ->
                HudhudCardScenes.open(a, HudhudCardScenes.Scene.BILLS)
            }
        } finally {
            BalancePrivacy.setHidden(app, false)
            HudhudCardScenes.done()
        }
        // The five screens the capability matrix had no picture of (24 Nov 2026): who did what over the seeded book's own
        // audit rows, the shift screen with no shift open, the seeded company scheme's card, the seasons the credit sale
        // falls in, and the statement's first page in the in-app preview (the file statementProof made, so the preview
        // draws a real statement; skipped, not faked, when that one could not be made).
        shoot("56-audit", open(AuditActivity::class.java), settleMs = 2000)
        shoot("57-shifts", open(ShiftActivity::class.java), settleMs = 2000)
        shoot("58-schemes", open(SchemesActivity::class.java), settleMs = 2000)
        shoot("59-seasons", open(SeasonsActivity::class.java), settleMs = 2000)
        statementFile?.let { f ->
            shoot("60-pdf-preview", open(PdfPreviewActivity::class.java) {
                putExtra(PdfPreviewActivity.EXTRA_PATH, f.absolutePath)
                putExtra(PdfPreviewActivity.EXTRA_TITLE, BIG_NAME)
            }, settleMs = 2500)
        }
        shoot("35-live-roads", open(BackupActivity::class.java)) { a ->
            val roads = a.findViewById<com.innovation313.roshankhata.ui.LiveTrafficView>(R.id.liveTraffic)
            roads.visibility = android.view.View.VISIBLE
            roads.road = com.innovation313.roshankhata.ui.LiveTrafficView.Road.DOWN
            a.findViewById<android.widget.TextView>(R.id.tvLiveWaiting).apply {
                text = com.innovation313.roshankhata.data.Digits.quantity(a.resources, R.plurals.live_changes_waiting, 3, 3)
                visibility = android.view.View.VISIBLE
            }
            // The live card is far down the Backup screen: brought into the picture.
            roads.post { roads.requestRectangleOnScreen(android.graphics.Rect(0, -200, roads.width, roads.height + 600), true) }
        }
    }

    /** The statement PDF statementProof made, kept for the preview's picture (null until made, or when it could not be). */
    private var statementFile: java.io.File? = null

    /** The customer statement's first page as the customer gets it (2 Nov 2026), drawn from its PDF. */
    private fun statementProof(party: Long) {
        try {
            val dao = KhataDatabase.get(app).khataDao()
            val entries = runBlocking { dao.observeEntries(party).first() }.sortedBy { it.timestamp }
            var bal = 0.0
            val rows = entries.map { e ->
                bal += if (e.isGiven) e.amount else -e.amount
                com.innovation313.roshankhata.data.PdfExport.StatementRow(e, bal)
            }
            // The whole sheet as a filled profile prints it (2 Nov 2026): the shop's address and
            // phone, How to pay and the call-us line show only when the profile has them. Made-up
            // details, put back as they were once drawn.
            val bp = com.innovation313.roshankhata.data.BusinessProfile
            val before = listOf(bp.businessAddress(app), bp.businessPhone(app), bp.bankName(app), bp.bankIban(app), bp.bankJazzCash(app))
            bp.setBusinessAddress(app, "Main Bazar, Test City"); bp.setBusinessPhone(app, "03000000000")
            bp.setBankName(app, "Test Bank"); bp.setBankIban(app, "PK00TEST0000000000000000"); bp.setBankJazzCash(app, "03000000002")
            val file = (try {
                com.innovation313.roshankhata.data.PdfExport.buildStatement(
                    context = app, partyName = BIG_NAME, partyPhone = "03000000001", rows = rows,
                    closingBalance = bal, businessName = "Al-Noor Traders",
                    payBy = ScreenProofKit.now + 10 * DAY,
                    partyIdentity = com.innovation313.roshankhata.data.PdfExport.identityOf(app, runBlocking { dao.getParty(party) })
                )
            } finally {
                bp.setBusinessAddress(app, before[0]); bp.setBusinessPhone(app, before[1])
                bp.setBankName(app, before[2]); bp.setBankIban(app, before[3]); bp.setBankJazzCash(app, before[4])
            }) ?: return
            statementFile = file
            android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                android.graphics.pdf.PdfRenderer(fd).use { r ->
                    r.openPage(0).use { pg ->
                        val bmp = Bitmap.createBitmap(pg.width * 2, pg.height * 2, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        pg.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        save("31-statement.png", bmp)
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ScreenProof", "$look/statement failed", e)
        }
    }

    /** A customer with seven-figure dealings (ScreenProofKit; made-up name). */
    private fun bigAccount(): Long = ScreenProofKit.bigAccount(app)

    private fun shoot(name: String, intent: Intent, settleMs: Long = 1500, then: ((Activity) -> Unit)? = null) =
        ScreenProofKit.shoot(look, app, name, intent, settleMs, then)

    private fun sealNames(): Bitmap {
        val names = listOf(
            "AL-NOOR TRADERS", "AL-NOOR GENERAL STORE AND WHOLESALE TRADERS",
            "النور ٹریڈرز", "النور جنرل اسٹور اینڈ ہول سیل ٹریڈرز", "अल-नूर ट्रेडर्स", "আল-নূর ট্রেডার্স"
        )
        val side = 420
        val bmp = Bitmap.createBitmap(side * 3, side * 2, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)
        names.forEachIndexed { i, n ->
            com.innovation313.roshankhata.data.InvoiceTemplateKit.drawRecordSeal(
                c, side * (i % 3) + side / 2f, side * (i / 3) + side / 2f, side * 0.86f, "11 NOV 2026", "INV-000005", top = n
            )
        }
        com.innovation313.roshankhata.data.SealMark.clear()
        return bmp
    }

    private fun save(name: String, bmp: Bitmap) = ScreenProofKit.save(app, look, name, bmp)

    companion object {
        private const val BIG_NAME = ScreenProofKit.BIG_NAME
        private const val DAY = ScreenProofKit.DAY

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun looks(): List<Array<Any>> = listOf(
            // 1.15 x LARGEST (1.30) = the app's 150% ceiling.
            arrayOf("en-150-day-kiryana", "en", TextSize.LARGEST, 1.15f, false, Trade.KIRYANA),
            arrayOf("ur-150-night-agri", "ur", TextSize.LARGEST, 1.15f, true, Trade.AGRI),
            arrayOf("bn-100-night-clothing", "bn", TextSize.NORMAL, 1.0f, true, Trade.CLOTHING),
            arrayOf("in-85-day-medical", "id", TextSize.SMALL, 1.0f, false, Trade.MEDICAL)
        )
    }
}
