package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The review of money and reports (23 Dec 2026) where the rule stands in a screen: read in the source, the phone and the computer beside each other. */
class MoneyTwinsReviewSourceTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    private fun phone(p: String) = File(root, "app/src/main/java/com/innovation313/roshankhata/$p").readText()
    private fun pc(p: String) = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/$p").readText()
    private fun shared(p: String) = File(root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/$p").readText()
    private fun has(s: String, vararg parts: String) = parts.forEach { assertTrue(it, s.contains(it)) }

    @Test fun `BC-3050 no register prints a sale's row without its sign`() {
        for (s in listOf(phone("data/RegisterReport.kt"), pc("RegisterPane.kt"), pc("RegisterPrint.kt")))
            assertFalse(Regex("Format\\.money\\((s|it)\\.amount\\)").containsMatchIn(s))
    }

    @Test fun `BC-3051 the pad writes only what equalsText says`() {
        val pad = phone("ui/CalcPad.kt")
        has(pad, "Calc.equalsText(typed, field in signed)", "bindKeys(pad, root, signed, target)")
        assertFalse(pad.contains("Calc.trim(kotlin.math.abs(result))"))
    }

    @Test fun `BC-3052 the points said are the points spent`() {
        for (s in listOf(shared("screens/CounterSaleScreen.kt"), pc("CounterSalePane.kt"))) has(s, "Calc.trim(draft.pointsSpent), Format.moneyLtr(draft.pointsValue)")
    }

    @Test fun `BC-3054 both forms open at what was agreed`() {
        has(phone("InvoiceEditorActivity.kt"), "EntryInvoice.agreed(", "discountAmount = agreed.discountAmount", "chargeAmount = agreed.additionalChargeAmount")
        has(pc("Main.kt"), "EntryInvoice.agreed(")
        has(pc("InvoiceForm.kt"), "from?.discountAmount", "from?.additionalChargeAmount")
    }

    @Test fun `BC-3056 both Insights pages read the net that may be unknown`() {
        for (s in listOf(phone("InsightsActivity.kt"), pc("InsightsPane.kt"))) { has(s, "now.netOrNull"); assertFalse(s.contains("now.netAfterExpenses")) }
    }

    @Test fun `BC-3058 a challan shows no price in a list, a view or the bin`() {
        has(phone("ui/InvoiceAdapter.kt"), "DocKind.showsPrices(inv.kind)"); has(phone("ui/BinAdapter.kt"), "DocKind.showsPrices(item.kind)")
        has(phone("InvoicesActivity.kt"), "if (!prices) return@buildString")
        has(pc("RecordsPanes.kt"), "DocKind.showsPrices(i.kind)", "DocKind.showsPrices(kindNow)"); has(pc("BinKinds.kt"), "DocKind.showsPrices(d.kind)")
    }

    @Test fun `BC-3059 not read is not no`() {
        assertFalse(phone("InvoiceEditorActivity.kt").contains("invoiceNumberUsed(number) > 0 }.getOrDefault("))
        has(phone("CashbookActivity.kt"), "null -> R.string.cash_delete_failed")
        has(phone("CounterSaleActivity.kt"), "if (all == null) { toast(R.string.read_failed)", "R.string.pos_returns_none")
    }

    @Test fun `BC-3060 the shared text of the sales report and the day book asks EXPORT`() {
        has(phone("SalesReportActivity.kt"), "needExport { shareText() }", "needExport { saveCsv.launch(")
        has(phone("DayBookActivity.kt").substringAfter("private fun share()").substringBefore("private fun shareText()"), "Access.Permission.EXPORT", "AccessUi.allowed(")
        // Its neighbour, right already, with no test of its own (BC-3070).
        assertEquals(3, Regex("set[A-Za-z]*\\(?.*\\{\\s*needExport \\{").findAll(phone("LedgerReportActivity.kt").substringAfter("btnPreview.setOnClickListener").let { "btnPreview.setOnClickListener$it" }).count())
    }

    @Test fun `BC-3061 an export is written down once the file is made`() {
        for (f in listOf("RegisterReportActivity.kt", "InspectorReportActivity.kt")) {
            assertFalse(phone(f).substringAfter("private fun needExport").substringBefore("private suspend fun logExport").contains("dao.log("))
            assertTrue(Regex("logExport\\(\\)\\s+then\\(file\\)").containsMatchIn(phone(f)))
        }
    }

    @Test fun `BC-3062 the open ticket is not read back over itself`() {
        has(phone("CounterSaleActivity.kt"), "if (draft.heldId == held[i].id && draft.lines.isNotEmpty()) return@launch", "CounterDraft.byCode(products, code)")
        has(pc("CounterSalePane.kt"), "if (draft.heldId == h.id && draft.lines.isNotEmpty())", "ScanBurst.product(products, q)")
        has(pc("ScanBurst.kt"), "CounterDraft.byCode(products, code)")
        has(shared("screens/CounterSaleScreen.kt"), ".sumOf { it.baseQty }")
    }

    @Test fun `BC-3067 a backwards pair starts at its day's first moment`() {
        has(phone("ui/DateRangeFilter.kt"), "Range(dayStart(y2, m2, d2), dayEnd(y, m, d)")
    }

    @Test fun `BC-3070 the places that were right stay right`() {
        assertTrue("the logo off the main thread", Regex("withContext\\(Dispatchers\\.IO\\) \\{\\s*dao\\.productsOnce\\(\\) to BusinessProfile\\.loadLogo").containsMatchIn(phone("RateListActivity.kt")))
        has(phone("CashbookActivity.kt"), "if (done) R.string.photo_saved else R.string.photo_save_failed")
        has(phone("InsightsActivity.kt"), "Lapsed.list(dao).size }.getOrNull()", "lapsed == null -> \"–\"")
        has(phone("SeasonsActivity.kt"), "R.plurals.season_pace_after, d, s.clearedCustomers, s.customers, d")
    }
}
