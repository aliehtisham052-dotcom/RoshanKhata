package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.shape.MaterialShapeDrawable
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.graphics.ColorUtils
import com.innovation313.roshankhata.data.ThemeMode
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.BillItem
import com.innovation313.roshankhata.data.CashEntry
import com.innovation313.roshankhata.data.Cheque
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.Scheme
import com.innovation313.roshankhata.data.SchemeMath
import com.innovation313.roshankhata.data.SupplierBill
import com.innovation313.roshankhata.data.TextSize
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Every screen in the app opens, survives a rotation, and survives the owner
 * switching to WhatsApp and back — on a real Android, with real data in the
 * ledger.
 *
 * DeviceSmokeTest covers the first-run path (splash, language). This covers
 * everything after it: one test per screen, so a crash names the screen it
 * happened on instead of "the app crashed somewhere".
 *
 * The ledger is seeded once with a small shop's worth of data — a customer
 * with given/got entries and goods, a supplier with a bill whose item expires
 * soon, a pending cheque, a cash-book line, an invoice. An empty ledger only
 * ever shows empty states; most crashes live in the code that draws real rows.
 *
 * What this asserts is deliberately narrow: no crash. A screen that finishes
 * itself (for example the crop screen opened without a picture) is a pass —
 * that is its designed behaviour, not a failure. It does not check what is on
 * screen; the owner's own phone testing covers that, and a test that fails
 * whenever a label moves is a test people learn to ignore.
 *
 * Not here, on purpose:
 *  - GateActivity, LanguageActivity: DeviceSmokeTest.
 *  - LockActivity: only reachable with App Lock on and a fingerprint enrolled;
 *    on an emulator with neither, its biometric prompt errors and it closes
 *    the whole task (finishAffinity) by design, which would end the run.
 *
 * Every language, not only English (1 Oct). The owner reads English, Urdu
 * and Roman Urdu but cannot check Sindhi, Persian or Arabic by eye, and a
 * screen that only breaks in one of those would reach a user unseen. So each
 * screen also runs once in each of the five other languages, and there it is
 * checked for two things a person who cannot read the language would miss:
 *  - the reading direction: right-to-left for Urdu, Sindhi, Persian and
 *    Arabic, left-to-right for Roman Urdu;
 *  - no raw placeholder (%1$s, %d) left showing, the sign of a translation
 *    whose arguments do not match the code that fills it.
 * The placeholder check runs in English too.
 */
@RunWith(Parameterized::class)
class EveryScreenOpensTest(
    private val screen: String,
    private val intentFor: (Context, Seed) -> Intent,
    private val textSize: Int,
    private val dark: Boolean,
    /** BCP-47 tag, or "" for the device default (English on the emulator). */
    private val language: String
) {

    /** Row ids the screens that open one record need. */
    data class Seed(
        val customerId: Long,
        val supplierId: Long,
        val entryId: Long,
        val invoiceId: Long,
        val productId: Long
    )

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun readyToUse() {
        // Past the first-run language picker, as every returning owner is.
        // Same prefs file and key as LanguageActivity (private there).
        context.getSharedPreferences("language", Context.MODE_PRIVATE)
            .edit().putBoolean("chosen", true).commit()
        // The setup finished and the shop's country saved (5 Nov 2026): Home does not ask an older book's
        // country over the screens (this emulator's SIM says US).
        context.getSharedPreferences("setup", Context.MODE_PRIVATE).edit().putBoolean("done", true).commit()
        com.innovation313.roshankhata.data.BusinessProfile.setCountry(context, com.innovation313.roshankhata.data.ShopCountry.PAKISTAN)

        // A runtime-permission dialog is another app's window: the screen
        // underneath never reaches RESUMED and the launch would time out,
        // which reads as a hang in our code when it is not.
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        val pkg = context.packageName
        ui.grantRuntimePermission(pkg, Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= 33) {
            ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        }

        TextSize.setLevel(context, textSize)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            ThemeMode.set(context, if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
            AppCompatDelegate.setApplicationLocales(
                if (language.isEmpty()) LocaleListCompat.getEmptyLocaleList()
                else LocaleListCompat.forLanguageTags(language)
            )
        }
    }

    @After
    fun normalSize() {
        TextSize.setLevel(context, TextSize.NORMAL)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            ThemeMode.set(context, ThemeMode.LIGHT)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
    }

    /**
     * Under StrictMode and the main-thread watchdog (the ANR audit of 2 Dec 2026, "Tests to add" 1 and 2): every case
     * logs one line under StrictModeWatch.TAG — the app's own disk, network and slow calls on the main thread while
     * the screen opened, turned and came back, and the main thread's longest silence — which the on-device workflow's
     * ANR step sums into an annotation. REPORT mode: nothing here fails on them yet (StrictModeWatch's comment says
     * which known lows would; `-e strictFail true` makes the StrictMode part fail).
     */
    @Test
    fun opensRotatesAndComesBack() {
        val seed = seed(context)
        val strict = StrictModeWatch().start()
        val watchdog = MainThreadWatchdog().start()
        var done = false
        try {
            openRotateAndComeBack(seed)
            done = true
        } finally {
            val gap = watchdog.stop()
            // A case that already failed keeps its own failure: the StrictMode report must not replace it.
            if (done) strict.stopAndReport(screen, "gap=${gap.longestGapMs}ms at=${gap.appFrames(2).joinToString(" <- ").ifEmpty { "-" }}")
            else runCatching { strict.stop() }
        }
    }

    private fun openRotateAndComeBack(seed: Seed) {
        ActivityScenario.launch<Activity>(intentFor(context, seed)).use { scenario ->
            // A crash anywhere below takes the app process down and fails
            // this test with the stack trace; the asserts only guard against
            // a screen stuck in a state it should never be left in.
            if (scenario.state == Lifecycle.State.DESTROYED) return

            // In dark mode the screen must actually BE dark: night resources
            // resolved, and the page colour it draws on a dark one.
            if (dark) scenario.onActivity { activity ->
                val night = activity.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK
                assertEquals("$screen: not in night mode", Configuration.UI_MODE_NIGHT_YES, night)
                val page = ContextCompat.getColor(activity, R.color.page_bg)
                assertTrue("$screen: page colour is not dark", ColorUtils.calculateLuminance(page) < 0.1)

                // Every visible piece of text must stand out from what is
                // actually behind it. The owner found text that vanished
                // into its own background in dark mode (header subtitles,
                // the Add Party / Add Entry pills); this measures it on
                // every screen instead of waiting to be spotted.
                val faint = mutableListOf<String>()
                ContrastCheck.text(activity.findViewById(android.R.id.content), page, faint)
                ContrastCheck.iconsAndBorders(activity.findViewById(android.R.id.content), page, faint)
                assertTrue("$screen: text too faint in dark mode: ${faint.take(8).joinToString("; ")}", faint.isEmpty())
            }

            scenario.onActivity { activity -> checkLanguage(activity) }

            scenario.recreate()                              // rotation / dark mode / font size
            if (scenario.state == Lifecycle.State.DESTROYED) return

            scenario.moveToState(Lifecycle.State.CREATED)    // owner switches app
            scenario.moveToState(Lifecycle.State.RESUMED)    // and comes back
            assertTrue(
                "$screen is ${scenario.state} after coming back to it",
                scenario.state == Lifecycle.State.RESUMED ||
                    scenario.state == Lifecycle.State.DESTROYED
            )
            // The rebuilt screen must still be in the same language.
            if (scenario.state == Lifecycle.State.RESUMED) {
                scenario.onActivity { activity -> checkLanguage(activity) }
            }
        }
    }

    /** Direction for the language under test, and no raw placeholder on screen. */
    private fun checkLanguage(activity: Activity) {
        val root = activity.findViewById<View>(android.R.id.content)
        if (language.isNotEmpty()) {
            val wantRtl = language in RTL_LANGUAGES
            val isRtl = root.layoutDirection == View.LAYOUT_DIRECTION_RTL
            assertEquals(
                "$screen: reading direction in '$language' is " + (if (isRtl) "right-to-left" else "left-to-right"),
                wantRtl, isRtl
            )
        }
        val raw = mutableListOf<String>()
        collectRawPlaceholders(root, raw)
        assertTrue("$screen: placeholder left unfilled: ${raw.take(5).joinToString(" | ")}", raw.isEmpty())
    }

    private fun collectRawPlaceholders(view: View, out: MutableList<String>) {
        if (view.visibility != View.VISIBLE) return
        if (view is TextView && view !is EditText) {
            val text = view.text?.toString().orEmpty()
            if (PLACEHOLDER.containsMatchIn(text)) out += text.take(60)
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) collectRawPlaceholders(view.getChildAt(i), out)
    }



    companion object {

        /** The app's other languages; English is the default rows below. */
        private val LANGUAGES = listOf("ur", "ur-Latn", "sd", "fa", "ar")
        private val RTL_LANGUAGES = setOf("ur", "sd", "fa", "ar")

        /** A format argument that reached the screen unfilled: %s, %d, %1$s, %2$d. */
        private val PLACEHOLDER = Regex("%(\\d+\\$)?[sd]")

        @Volatile
        private var seeded: Seed? = null

        /** Once per run: every screen reads the same shop. */
        @Synchronized
        fun seed(context: Context): Seed {
            seeded?.let { return it }
            val dao = KhataDatabase.get(context).khataDao()
            val day = 24L * 60 * 60 * 1000
            // The picture tests read this shop too: one fixed time of day (BC-2642), never ahead of the phone's clock.
            val now = ScreenProofKit.now

            val result = runBlocking {
                val customer = dao.insertParty(
                    Party(name = "Test Kisan", phone = "03000000000", village = "Test Village")
                )
                val supplier = dao.insertParty(Party(name = "Test Supplier", isCustomer = false))

                val entry = dao.insertEntry(
                    LedgerEntry(
                        partyId = customer, amount = 5000.0, isGiven = true,
                        entryNumber = "RK-900001", timestamp = now - 3 * day,
                        itemName = "Test Urea", quantity = 2.0, unit = "bag"
                    )
                )
                dao.insertEntry(
                    LedgerEntry(
                        partyId = customer, amount = 1500.0, isGiven = false,
                        entryNumber = "RK-900002", timestamp = now - day
                    )
                )

                // A picture's path on each (schema 43): the rows wear the camera, the screens open with it. No file
                // behind either — a picture not on this phone is said, never an error.
                dao.insertCheque(
                    Cheque(
                        partyId = customer, amount = 2000.0, isReceived = true,
                        chequeNumber = "000123", dueDate = now + day, photoPath = "/proof/bills/bill_cheque.jpg"
                    )
                )

                dao.insertCashEntry(
                    CashEntry(amount = 300.0, isIncome = false, category = "Test kharcha", photoPath = "/proof/bills/bill_receipt.jpg")
                )

                // Goods in from the supplier, one item close to expiry — so
                // the bills, products, stock and expiring screens all have a row.
                dao.insertSupplierBill(
                    entry = null,
                    bill = SupplierBill(partyId = supplier, billNumber = "B-1", totalAmount = 4000.0),
                    items = listOf(
                        BillItem(
                            billId = 0, productName = "Test Spray", quantity = 4.0,
                            unit = "bottle", rate = 1000.0, batchNumber = "T1",
                            expiryDate = now + 10 * day
                        )
                    )
                )
                val product = dao.findOrCreateProduct(name = "Test Spray", defaultUnit = "bottle")

                // A company scheme the supplier's bill counts towards (Schemes draws a card with its progress and the
                // slab reached; 24 Nov 2026, capability matrix): 2% back once 3,000 is bought, the bill is 4,000.
                dao.saveScheme(
                    Scheme(
                        name = "Test season scheme", partyId = supplier,
                        startDate = now - 30 * day, endDate = now + 30 * day,
                        measure = SchemeMath.BY_VALUE, rewardKind = SchemeMath.PERCENT, target1 = 3000.0, reward1 = 2.0
                    )
                )

                val invoice = dao.saveInvoiceWithItems(
                    Invoice(customerName = "Test Kisan", customerPhone = "03000000000"),
                    listOf(InvoiceItem(invoiceId = 0, itemName = "Test Spray", quantity = 1.0, rate = 1200.0))
                )

                Seed(customer, supplier, entry, invoice, product.id)
            }
            seeded = result
            return result
        }

        /**
         * A one-page PDF in the app's own cache, which is the only place PdfPreviewActivity opens a file from
         * (made-up words; 24 Nov 2026, capability matrix). Written once per call: the screen only reads it.
         */
        private fun previewPdf(): String {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val file = java.io.File(context.cacheDir, "proof_preview.pdf")
            val doc = android.graphics.pdf.PdfDocument()
            val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create())
            page.canvas.drawText("Test statement", 60f, 90f, android.graphics.Paint().apply { textSize = 24f })
            doc.finishPage(page)
            file.outputStream().use { doc.writeTo(it) }
            doc.close()
            return file.absolutePath
        }

        private inline fun <reified T : Activity> open(
            name: String,
            noinline extras: Intent.(Seed) -> Unit = {}
        ): Array<Any> = arrayOf(
            name,
            { c: Context, s: Seed -> Intent(c, T::class.java).apply { extras(s) } }
        )

        /**
         * Every screen at normal size, at the largest text size this app
         * offers — where fixed-height buttons are relaxed at runtime (TextFit)
         * and the most layout code runs that normal size never does — in dark
         * mode, and once in each of the app's other five languages.
         */
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun screens(): List<Array<Any>> = baseScreens().flatMap { row ->
            listOf(
                arrayOf(row[0], row[1], TextSize.NORMAL, false, ""),
                arrayOf("${row[0]} @ largest text", row[1], TextSize.LARGEST, false, ""),
                arrayOf("${row[0]} @ dark", row[1], TextSize.NORMAL, true, "")
            ) + LANGUAGES.map { lang ->
                arrayOf("${row[0]} @ $lang", row[1], TextSize.NORMAL, false, lang)
            }
        }

        private fun baseScreens(): List<Array<Any>> = listOf(
            open<ShopTypeActivity>("Shop type"),
            open<MainActivity>("Home") { putExtra(MainActivity.EXTRA_UNLOCKED, true) },
            open<KhataActivity>("Khata list"),
            open<PartyDetailActivity>("Customer khata") {
                putExtra(PartyDetailActivity.EXTRA_PARTY_ID, it.customerId)
            },
            open<PartyDetailActivity>("Supplier khata") {
                putExtra(PartyDetailActivity.EXTRA_PARTY_ID, it.supplierId)
            },
            open<EntryDetailActivity>("Entry receipt") {
                putExtra(EntryDetailActivity.EXTRA_ENTRY_ID, it.entryId)
                putExtra(EntryDetailActivity.EXTRA_PARTY_NAME, "Test Kisan")
            },
            open<ReportActivity>("Customer statement") {
                putExtra(ReportActivity.EXTRA_PARTY_ID, it.customerId)
            },
            open<LedgerReportActivity>("Ledger report"),
            open<InspectorReportActivity>("Inspector report"),
            open<RegisterReportActivity>("Register report"),
            open<InsightsActivity>("Insights"),
            open<LapsedActivity>("Stopped coming"),
            open<CashFlowActivity>("Cash flow"),
            open<AlertsActivity>("Alerts"),
            open<SupplierRatesActivity>("Purchase rates"),
            open<CashbookActivity>("Cashbook"),
            open<DayBookActivity>("Day book"),
            // Opened with no link: the empty list (a link would leave a shop in the phone's list for later tests).
            open<MeraKhataActivity>("Mera Khata"),
            open<ChequesActivity>("Cheques"),
            open<PlansActivity>("Payment plans"),
            open<BillsActivity>("Supplier bills"),
            open<ProductsActivity>("Products"),
            open<RateListActivity>("Rate list"),
            open<PosterActivity>("Poster"),
            open<StaffActivity>("Staff"),
            open<ProductCustomersActivity>("Product customers") {
                putExtra(ProductCustomersActivity.EXTRA_PRODUCT_ID, it.productId)
                putExtra(ProductCustomersActivity.EXTRA_PRODUCT_NAME, "Test Spray")
            },
            open<ExpiringActivity>("Expiring stock"),
            open<InvoicesActivity>("Invoices"),
            open<InvoiceEditorActivity>("New invoice"),
            open<InvoiceEditorActivity>("Edit invoice") {
                putExtra(InvoiceEditorActivity.EXTRA_INVOICE_ID, it.invoiceId)
            },
            open<InvoiceSettingsActivity>("Invoice settings"),
            open<PaymentVoiceActivity>("Payment voice"),
            open<FollowUpActivity>("Follow-up"),
            open<ZakatActivity>("Zakat"),
            open<CalculatorActivity>("Calculator"),
            open<RecycleBinActivity>("Recycle bin"),
            open<DuplicateCustomersActivity>("Duplicate customers"),
            open<ImportContactsActivity>("Import contacts"),
            open<BusinessSettingsActivity>("Business settings"),
            open<BusinessSwitchActivity>("Business switcher"),
            open<BusinessCardActivity>("Business card"),
            open<SnapshotsActivity>("Snapshots"),
            open<SealsActivity>("Kitab ki Muhar"),
            open<BackupActivity>("Backup"),
            open<LiveDevicesActivity>("Live sync devices"),
            open<ViewerActivity>("Helper's phone"),
            open<WarisActivity>("Waris ki Chaabi"),
            open<NotebookActivity>("Notebook"),
            open<ImageCropActivity>("Image crop (no picture)"),
            open<AboutActivity>("About"),
            open<HelpActivity>("Help"),
            open<ReportProblemActivity>("Report a problem"),
            // The five the capability matrix had no proof for (24 Nov 2026): Who did what over the seeded book's own
            // audit rows, the shift screen with no shift open, the seeded scheme's card, the seasons the seeded credit
            // sale falls in, and a one-page PDF in the preview.
            open<AuditActivity>("Who did what"),
            open<ShiftActivity>("Shifts and time clock"),
            open<SchemesActivity>("Company schemes"),
            open<SeasonsActivity>("Seasons"),
            open<PdfPreviewActivity>("PDF preview") {
                putExtra(PdfPreviewActivity.EXTRA_PATH, previewPdf())
                putExtra(PdfPreviewActivity.EXTRA_TITLE, "Test statement")
            }
        )
    }
}
