package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.JobDraft
import com.innovation313.roshankhata.data.JobRow
import com.innovation313.roshankhata.data.JobSlip
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ReturnMath
import com.innovation313.roshankhata.data.Sale
import com.innovation313.roshankhata.data.SaleItem
import com.innovation313.roshankhata.data.SaleWithLines
import com.innovation313.roshankhata.data.ShopTool
import com.innovation313.roshankhata.screens.JobForm
import com.innovation313.roshankhata.screens.JobList
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.ReturnDraft
import com.innovation313.roshankhata.screens.ReturnForm
import com.innovation313.roshankhata.screens.SerialBoxes
import com.innovation313.roshankhata.screens.SerialFinder
import com.innovation313.roshankhata.screens.ShopToolSwitches
import com.innovation313.roshankhata.screens.VariantForm
import com.innovation313.roshankhata.words.ProvideWords
import com.innovation313.roshankhata.words.desktopWords
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale

/**
 * The trades' forms (schema 47) drawn as a phone holds them, 360 dp wide, in English and Urdu, so that one that cannot be laid out fails here;
 * the pictures lie in build/screen-proof. And the rules the forms keep of themselves.
 */
class TradeToolsFormsTest {
    private val dir = File("build/screen-proof").also { it.mkdirs() }

    private fun draw(name: String, height: Int = 1500, content: @Composable () -> Unit) {
        for (lang in listOf("en", "ur")) {
            val before = Locale.getDefault()
            val locale = Locale.forLanguageTag(lang).also { Locale.setDefault(it) }
            val scene = ImageComposeScene(width = 720, height = height, density = Density(2f, 1f)) {
                DeskTheme(dark = false) { ProvideWords(desktopWords(locale)) {
                    CompositionLocalProvider(LocalLayoutDirection provides if (lang == "ur") LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        Box(Modifier.fillMaxSize().background(LocalRoshanColors.current.pageBg)) { content() }
                    }
                } }
            }
            try {
                scene.render(0)
                repeat(3) { n -> Thread.sleep(200); scene.render(200_000_000L + n * 100_000_000L) }
                val png = scene.render(900_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
                File(dir, "tools-$name-$lang.png").writeBytes(png)
                assertTrue("$name $lang looks empty: ${png.size}", png.size > 6_000)
            } finally { scene.close(); Locale.setDefault(before) }
        }
    }

    private val screen = Product(id = 1, name = "Screen A15", nameKey = "screen a15", normalisedName = "screena15", salePrice = 1_600.0, defaultUnit = "piece")

    private fun card() = JobDraft().apply {
        item = "Samsung A15, black"; fault = "Broken glass, does not charge"; name = "Bilal"; phone = "0300 0000001"; due = 20270115; advance = "500"
        ticket.add(screen, 4.0); ticket.addFree("Labour").rate = "400"
    }

    @Test
    fun `every form is laid out on a phone's width in both directions`() {
        draw("job-form", 2600) { JobForm(card(), listOf(screen), emptyList(), mapOf(1L to 4.0), emptyList(), onSave = {}, onChooseDue = {}, serials = true, onScanSerial = {}) }
        draw("job-form-empty") { JobForm(JobDraft(), emptyList(), emptyList(), emptyMap(), emptyList(), onSave = {}, onChooseDue = {}) }
        fun row(id: Long, state: String, due: Int?, sale: String? = null) = JobRow(id, "J-00000$id", 1, "Bilal", "0300 0000001", "Samsung A15, black", "Broken glass", state, due, 1_798_138_800_000L + id, 2_000.0, 500.0, sale?.let { id }, sale)
        draw("job-list") { JobList(listOf(row(1, "received", 20200101), row(2, "ready", 20270115), row(3, "working", null)), {}, {}) }
        draw("job-list-none", 900) { JobList(emptyList(), {}, {}) }
        draw("serial-boxes", 700) { SerialBoxes(CounterDraft.Line(1, "Phone X", "1", "piece", "30000", product = screen.copy(warrantyMonths = 12), serials = "351111000001\n351111000002"), {}) }
        draw("variants", 1100) { VariantForm(screen, { 0 to emptyList() }, {}) }
        val sold = SaleItem(id = 5, saleId = 1, itemName = "Phone X", quantity = 2.0, rate = 30_000.0, serials = "351111000001\n351111000002")
        draw("return", 1400) { ReturnForm(ReturnDraft(SaleWithLines(Sale(id = 1, saleNumber = "S-000001", subtotal = 60_000.0, grandTotal = 60_000.0, paidTotal = 60_000.0), listOf(sold), emptyList()), emptyMap()), {}, {}) }
        val home = Files.createTempDirectory("rk-tools").toFile(); val db = DesktopDatabase.open(File(home, "khata.db"))
        try {
            draw("switches", 1700) { ShopToolSwitches(db.khataDao(), "MOBILE") }
            draw("serial-find", 700) { SerialFinder(db.khataDao()) }
        } finally { db.close(); home.deleteRecursively() }
    }

    @Test
    fun `a return of one of two pieces waits until the piece is named, and the tick counts itself`() {
        val sold = SaleItem(id = 5, saleId = 1, itemName = "Phone X", quantity = 2.0, rate = 100.0, serials = "AA11\nAA22\nAA33".substringBeforeLast("\n"))
        val d = ReturnDraft(SaleWithLines(Sale(id = 1, saleNumber = "S-000001", subtotal = 200.0, grandTotal = 200.0, paidTotal = 200.0), listOf(sold), emptyList()), emptyMap()).apply { reason = "fault" }
        d.lines[0].qty = "1"
        assertEquals(ReturnMath.Problem.BAD_SERIAL, d.problem)
        d.lines[0].flip("AA22")
        assertNull(d.problem); assertEquals("AA22", d.toItems().single().serials)
        d.lines[0].flip("AA11"); assertEquals("2", d.lines[0].qty); assertNull(d.problem)
        d.lines[0].qty = "1"; assertEquals("two named, one coming back", ReturnMath.Problem.BAD_SERIAL, d.problem)
        // Kept through a rebuilt screen; all of the line needs nobody to say which.
        val again = ReturnDraft(d.sale, emptyMap()).apply { restore(d.snapshot()) }
        assertEquals(setOf("AA11", "AA22"), again.lines[0].serialsBack)
        assertNull(ReturnDraft(d.sale, emptyMap()).apply { reason = "fault"; lines[0].qty = "2" }.problem)
        assertEquals("one is back already", listOf("AA22"), ReturnDraft(d.sale, mapOf(5L to 1.0), 100.0, mapOf(5L to listOf("AA11"))).lines[0].serialsLeft)
    }

    @Test
    fun `a card typed comes back as it was after a rebuilt screen, and its slip says what the customer needs`() {
        val d = card()
        val back = JobDraft.restore(d.snapshot())!!
        assertEquals(d.snapshot(), back.snapshot()); assertEquals(20270115, back.due); assertEquals(500.0, back.advanceNow, 0.0)
        val words = desktopWords(Locale.ENGLISH)
        val row = JobRow(1, "J-000001", 1, "Bilal", null, "Samsung A15", "Glass", "received", 20270115, 0, 2_000.0, 500.0, null, null)
        val slip = JobSlip.text(words, "Al-Noor Mobiles", row)
        for (said in listOf("Al-Noor Mobiles", "J-000001", "Samsung A15", "2,000", "500", "1,500")) assertTrue("$said in $slip", said in slip)
        assertFalse("no price is not a price of nothing", "0" in JobSlip.text(words, "", row.copy(number = "J", total = 0.0, advance = 0.0, due = null, item = "Fan")))
        assertTrue("Samsung A15" in JobSlip.text(words, "", row.copy(state = "ready")))
    }

    @Test
    fun `the job page shows only where the shop has the tool`() {
        assertFalse(TradeKit("KIRYANA").shows(Section.JOBS)); assertTrue(TradeKit("MOBILE").shows(Section.JOBS))
        assertTrue(TradeKit("KIRYANA", tools = setOf(ShopTool.JOBS)).shows(Section.JOBS)); assertFalse("a book with no trade", TradeKit.of(null, null).shows(Section.JOBS))
    }
}
