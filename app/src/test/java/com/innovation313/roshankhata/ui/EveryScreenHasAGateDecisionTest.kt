package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.Access
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * RK-033 (22 Dec 2026): every screen of the manifest is either gated (AccessUi's SCREENS) or named here as open, with the
 * reason. The register, the lapsed customers and the day book were open to a cashier only because nobody had written them
 * down. A new screen fails here until it is decided.
 */
class EveryScreenHasAGateDecisionTest {

    private val open = mapOf(
        "GateActivity" to "the front door, before the book",
        "LockActivity" to "App Lock, before the book",
        "LanguageActivity" to "the app's words, no figure of the shop",
        "ShopTypeActivity" to "first-run question, before the book",
        "ShopNameActivity" to "first-run question, before the book",
        "MeraKhataActivity" to "pages other shops sent this phone's owner, never the book",
        "MainActivity" to "Home: each tile's screen has its own gate",
        "KhataActivity" to "the cashier's daily work; deleting and importing ask on their own",
        "PartyDetailActivity" to "the cashier's daily work; editing, deleting and sending out ask on their own",
        "EntryDetailActivity" to "one entry; editing and deleting ask on their own",
        "CashbookActivity" to "the cashier's daily work; corrections and the day report ask on their own",
        "BillsActivity" to "entering a supplier's bill; editing and deleting ask on their own",
        "ChequesActivity" to "the cashier's daily work; changes ask on their own",
        "PlansActivity" to "the cashier's daily work; closing and deleting ask on their own",
        "InvoicesActivity" to "documents; changes ask on their own",
        "InvoiceEditorActivity" to "a new document; saving over an old one asks on its own",
        "CounterSaleActivity" to "the till; voids, returns, discounts and prices ask on their own",
        "ShiftActivity" to "the cashier's own shift",
        "JobsActivity" to "job cards, a counter's daily work as a held ticket is; removing one asks VOID on its own",
        "OrdersActivity" to "purchase orders; receiving and changes ask on their own",
        "ProductsActivity" to "the goods list; prices, stock changes, export and stock value ask on their own",
        "ProductCustomersActivity" to "who may want one product: names, no totals",
        "ExpiringActivity" to "batches near their date, no money total",
        "RateListActivity" to "selling prices, made to be shown",
        "InspectorReportActivity" to "the stock register an inspector may ask the counter for; no money",
        "SeasonsActivity" to "the crop calendar: names and dates, open on the computer too",
        "SchemesActivity" to "company offers; changes ask on their own",
        "FollowUpActivity" to "whom to ring today, the cashier's work",
        "AlertsActivity" to "the bell: each row opens a screen with its own gate",
        "CalculatorActivity" to "sums",
        "BusinessCardActivity" to "the shop's own card, made to be shown",
        "PosterActivity" to "posters, made to be shown",
        "LogoMakerActivity" to "drawing a logo",
        "ImageCropActivity" to "cropping a picture the screen before it chose",
        "PdfPreviewActivity" to "a page the screen before it made, behind that screen's gate",
        "NotebookActivity" to "the assistant's notes; changes ask on their own",
        "HelpActivity" to "help",
        "AboutActivity" to "about the app",
        "ReportProblemActivity" to "a problem report the sender reads first"
    )

    private fun file(rel: String): File =
        generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }

    private val manifest: List<String> by lazy {
        Regex("""<activity\b[^>]*?android:name="([^"]+)"""", RegexOption.DOT_MATCHES_ALL)
            .findAll(file("app/src/main/AndroidManifest.xml").readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), ""))
            .map { it.groupValues[1].substringAfterLast('.') }.toList()
    }

    private val gated: Map<String, String> by lazy {
        val table = file("app/src/main/java/com/innovation313/roshankhata/ui/AccessUi.kt").readText()
            .substringAfter("private val SCREENS = mapOf(").substringBefore("\n    )")
        Regex(""""(\w+)" to Access\.Permission\.(\w+)""").findAll(table).associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test fun `every screen is gated or named open, never both and never neither`() {
        assertTrue("the manifest was not read", manifest.size > 50)
        assertEquals("no decision for", emptyList<String>(), manifest.filter { it !in gated && it !in open })
        assertEquals("gated and called open", emptyList<String>(), manifest.filter { it in gated && it in open })
        assertEquals("named here or in SCREENS but gone from the manifest", emptyList<String>(), (gated.keys + open.keys).filter { it !in manifest })
    }

    @Test fun `the shop's figures ask REPORTS`() {
        for (screen in listOf("RegisterReportActivity", "LapsedActivity", "DayBookActivity", "SalesReportActivity", "InsightsActivity")) {
            assertEquals(screen, Access.Permission.REPORTS.name, gated[screen])
        }
    }
}
