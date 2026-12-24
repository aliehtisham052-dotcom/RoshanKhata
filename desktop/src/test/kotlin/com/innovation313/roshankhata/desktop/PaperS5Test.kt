package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.desktop.card.CardTemplates
import com.innovation313.roshankhata.desktop.gfx.Paint
import com.innovation313.roshankhata.desktop.gfx.PdfDocument
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.DocumentPrint
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.awt.print.Printable
import java.io.File
import java.nio.file.Files
import java.util.Locale

/** Papers of the computer (24 Dec 2026): the statement's reach and pay lines, a long roll on A4, a long name on the band. Invented data. */
class PaperS5Test {
    private val reach = StatementReach("Main Bazaar, Sample Town", "0300-0000001", "Sample Bank", "Demo Traders", "PK00SMPL0000000000000001", "0300-0000002")

    private fun entries(n: Int) = (1..n).map { i ->
        EntryWithItems(LedgerEntry(id = i.toLong(), partyId = 7, amount = 1000.0 + i * 37, isGiven = i % 3 != 0, entryNumber = "RK-%06d".format(i), timestamp = 1_760_000_000_000L + i * 86_400_000L), emptyList())
    }

    private fun <T> speaking(tag: String, block: (Locale) -> T): T {
        val before = Locale.getDefault(); val l = Locale.forLanguageTag(tag)
        Locale.setDefault(l)
        try { return block(l) } finally { Locale.setDefault(before) }
    }

    /** BC-3265. Nothing said touches anything else and nothing leaves the paper, however full the last page is, in every language. */
    @Test fun `the statement says how to reach and pay the shop, whole, on every length`() {
        val dir = File("build/statement-proof").apply { mkdirs() }
        val soon = System.currentTimeMillis() + 5 * 86_400_000L
        for (tag in listOf("en", "ur", "ur-Latn", "sd", "hi", "ar", "fa", "bn", "id")) speaking(tag) { l ->
            for (n in listOf(3, 12, 13, 14, 15, 16, 17, 30)) {
                val s = StatementPrint(desktopWords(l), tag in setOf("ur", "sd", "ar", "fa"), "Demo Traders", "Kamran Sample", "0300-0000009", entries(n), reach = reach, payBy = soon)
                assertEquals((0 until n).toList(), s.pages.flatMap { it.toList() })
                for (p in 0 until s.pageCount()) {
                    val img = BufferedImage(1190, 1684, BufferedImage.TYPE_INT_RGB)
                    val g = img.createGraphics().apply { color = Color.WHITE; fillRect(0, 0, 1190, 1684); scale(2.0, 2.0) }
                    val ink = PaperInk(g)
                    assertEquals(Printable.PAGE_EXISTS, s.print(ink, StatementPrint.a4(), p))
                    val faults = ink.faults(595.0, 842.0)
                    assertTrue("$tag n=$n page ${p + 1}: $faults", faults.isEmpty())
                    if (p == s.pageCount() - 1) {
                        // The last 36 points under the page's work are the margin: the closing block never runs into it.
                        val low = (1612 until 1684).any { y -> (0 until 1190 step 3).any { x -> img.getRGB(x, y) and 0xFFFFFF != 0xFFFFFF } }
                        assertTrue("$tag n=$n runs into the margin", !low)
                        if (n == 12 && tag in setOf("en", "ur")) javax.imageio.ImageIO.write(img, "png", File(dir, "statement-reach-$tag.png"))
                    }
                }
            }
        }
    }

    @Test fun `only a customer who owes is told how to pay`() {
        fun said(isCustomer: Boolean, rows: List<EntryWithItems>) =
            StatementPrint(desktopWords(Locale.ENGLISH), false, "Demo Traders", "Kamran Sample", null, rows, isCustomer = isCustomer, reach = reach).payLines.map { it.first }
        val owing = said(true, entries(2))
        assertTrue("$owing", owing.any { it.contains("PK00SMPL0000000000000001") } && owing.any { it.contains("0300-0000002") } && owing.any { it.contains("RK-000002") })
        for (none in listOf(said(false, entries(2)), said(true, entries(3).takeLast(1)))) assertTrue("$none", none.isEmpty())
    }

    private fun shopContext(): Context {
        val tmp = Files.createTempDirectory("rk-s5").toFile()
        val st = FileShopSettings(File(tmp, "s.properties"))
        st.setBusinessName("Demo Traders"); st.setBankName("Sample Bank"); st.setBankIban("PK00SMPL0000000000000001")
        return Context(desktopWords(Locale.ENGLISH), st, ProfileImages(tmp), false, Locale.ENGLISH)
    }

    /** Pictures of two papers differ: something was drawn on one that is not on the other. */
    private fun ink(img: BufferedImage, rows: IntRange, wanted: (Color) -> Boolean): Int =
        rows.sumOf { y -> (0 until img.width).count { x -> wanted(Color(img.getRGB(x, y))) } }

    /** BC-3253: on all ten designs a cancelled paper is not the valid one, and it asks for no money. */
    @Test fun `a cancelled paper says so on every design`() = speaking("en") {
        val ctx = shopContext()
        val items = listOf(com.innovation313.roshankhata.data.InvoiceItem(invoiceId = 1, itemName = "Urea", quantity = 10.0, unit = "bag", rate = 4650.0))
        for (design in 1..10) {
            val valid = com.innovation313.roshankhata.data.Invoice(id = 1, invoiceNumber = "INV-0007", customerName = "Kamran Sample", invoiceDate = 1_760_000_000_000L, templateId = design)
            val gone = valid.copy(status = com.innovation313.roshankhata.data.DocStatus.CANCELLED)
            fun drawn(i: com.innovation313.roshankhata.data.Invoice) = com.innovation313.roshankhata.desktop.invoice.InvoicePdfExport.build(ctx, i, items)!!.picture(0, 1f)
            val a = drawn(valid); val b = drawn(gone)
            // The word's own band: red under an A4 head, white on black across a roll.
            val mark: (Color) -> Boolean = if (design == 10) { c -> c.red < 40 && c.green < 40 && c.blue < 40 } else { c -> c.red > 140 && c.red - c.green > 70 && c.red - c.blue > 70 }
            assertTrue("design $design", ink(b, 0..150, mark) > ink(a, 0..150, mark) + 300)
            assertTrue("design $design asks for money", com.innovation313.roshankhata.desktop.invoice.InvoiceTemplateKit.let { it.asksMoney(valid) && !it.asksMoney(gone) && !it.asksMoney(valid.copy(kind = com.innovation313.roshankhata.data.DocKind.CREDIT_NOTE)) })
        }
    }

    /** BC-3255, BC-3256, BC-3257: words at the picture's two edges are words cut off. */
    @Test fun `no poster's long goods, address or heading reaches the picture's edge`() = speaking("en") {
        val ctx = shopContext()
        val address = "Shop 14, Block C, Main Boulevard Commercial Market, near the Old Water Tank, Sample Town, Sample District"
        fun poster(address: String?, items: List<String>) = com.innovation313.roshankhata.desktop.poster.PosterDraw.drawn(ctx, com.innovation313.roshankhata.desktop.poster.PosterInput(
            com.innovation313.roshankhata.desktop.poster.PosterOccasion.NEW_STOCK, "New stock", "Come and see", "Demo Traders", "0300-0000001", address, null, null,
            com.innovation313.roshankhata.desktop.poster.PosterFields(items = items)))
        val plain = poster(null, emptyList())
        for ((what, p) in listOf("address" to poster(address, emptyList()), "goods" to poster(null, listOf("Basmati rice twenty five", "Cooking oil of five litre", "Red chilli half a kilo a", "Green tea of ninety bags")))) {
            var changed = 0
            for (y in 0 until 1920) for (x in (0 until 30) + (1050 until 1080)) if (plain.image.getRGB(x, y) != p.image.getRGB(x, y)) changed++
            assertEquals("$what at the edge", 0, changed)
            assertTrue("$what: nothing is cut", !p.addressCut)
        }
        val long = com.innovation313.roshankhata.desktop.poster.PosterDraw.drawn(ctx, com.innovation313.roshankhata.desktop.poster.PosterInput(
            com.innovation313.roshankhata.desktop.poster.PosterOccasion.EID_FITR, "Our shop is moving to a new place near the main bazaar gate", "Open", "Demo Traders", null, null, null, null))
        assertTrue("sixty letters stand on two lines", !long.titleCut)
    }

    /** BC-3259: Java's default page keeps 72 points on every side of a 50 x 25 mm label. */
    @Test fun `a roll's label is drawn on the whole label, not inside an inch of margin`() {
        val r = LabelPaper.ROLL_50_25
        val own = java.awt.print.PageFormat().apply { paper = java.awt.print.Paper().apply { setSize(r.w, r.h); setImageableArea(72.0, 72.0, 1.0, 1.0) } }
        val page = r.page(own)
        assertEquals(1.0, r.fit(page.imageableWidth, page.imageableHeight), 1e-6)
        assertEquals(0.0, page.imageableX, 1e-6)
        val driver = java.awt.print.PageFormat().apply { paper = java.awt.print.Paper().apply { setSize(r.w, r.h); setImageableArea(4.0, 0.0, r.w - 8.0, r.h) } }
        assertEquals("a printer's own small margin is kept", 4.0, r.page(own, driver).imageableX, 1e-6)
    }

    /** BC-3254, BC-3260, BC-3261: rules a form keeps, read in its source. */
    @Test fun `hints are not printed, a payment is not invoiced, a register's company is named again`() {
        val poster = DeskSource.of("PosterPane.kt")
        assertTrue(poster.contains("fun originalTitle(o: PosterOccasion) = if (o.hasWords) o.titleIn(context(), trade) else \"\""))
        assertTrue(poster.contains("if (title.isBlank()) { told = needHeading; return@save }"))
        assertTrue(DeskSource.of("EntryReceipt.kt").contains("e.isGiven && !e.isDeleted && (isCustomer || invoiceId != null)"))
        assertTrue(DeskSource.of("invoice/InspectorReport.kt").contains("lefts = breakTable(s3, n3, cols); band()"))
    }

    /** BC-3278. */
    @Test fun `a roll longer than the sheet goes on over the next at its own size, no line cut or lost`() {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(226, 1500, 1).create())
        val ink = Paint().apply { textSize = 10f }
        for (i in 0 until 100) page.canvas.drawText("line $i", 10f, 20f + i * 14.5f, ink)
        doc.finishPage(page)
        val print = DocumentPrint(doc)
        val rows = ArrayList<Int>()
        var sheets = 0
        while (true) {
            val img = BufferedImage(595, 842, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics().apply { color = Color.WHITE; fillRect(0, 0, 595, 842) }
            if (print.print(g, StatementPrint.a4(), sheets) == Printable.NO_SUCH_PAGE) break
            // Lines of print on this sheet: runs of rows with ink.
            var inside = false; var lines = 0
            for (y in 0 until 842) {
                val dark = (0 until 226).any { x -> img.getRGB(x, y) and 0xFF < 0x80 }
                if (dark && !inside) lines++
                inside = dark
            }
            rows += lines; sheets++
        }
        assertEquals("$rows", 2, sheets)
        assertEquals("$rows", 100, rows.sum())
    }

    /** BC-3277. */
    @Test fun `a word wider than the line goes on under it, nothing of it lost`() {
        val g = BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
        g.font = Font(PrintFonts.family, Font.PLAIN, 8)
        val code = "BATCH0123456789".repeat(6)
        val lines = PrintFonts.wrap(g, "Urea $code", 250.0, 6)
        assertTrue("$lines", lines.none { it.contains("\u2026") } && lines.all { PrintFonts.width(g, it) <= 250.0 })
        assertEquals("Urea$code", lines.joinToString("").filter { it.isLetterOrDigit() })
        assertTrue("only what the lines cannot hold ends in dots", PrintFonts.wrap(g, code, 100.0, 2).last().contains("\u2026"))
    }

    private fun card(name: String, address: String = "Main Bazar") = CardTemplates.CardData(
        name = name, type = "General store", owner = "Kamran Sample", phone = "0300 0000001", address = address,
        footer = "", whatsapp = "0300 0000001", email = "shop@example.com", web = "", tagline = "", qrMessage = "")

    private fun fonts() {
        val tmp = Files.createTempDirectory("rk-s5").toFile()
        CardTemplates.init(Context(desktopWords(Locale.ENGLISH), FileShopSettings(File(tmp, "s.properties")), ProfileImages(tmp), false))
    }

    /** BC-3269, BC-3271. */
    @Test fun `a double space costs a name nothing, and the band says a long name whole`() {
        fonts()
        for (t in CardTemplates.all) {
            fun said(name: String) = t.ink(card(name), CardTemplates.W, CardTemplates.H).lines.map { it.words }
            assertEquals("design ${t.id}", said("Demo General Store and Wholesale Traders"), said("Demo  General Store and Wholesale Traders"))
        }
        val band = CardTemplates.byId(105)
        val long = "AL-NOOR GENERAL STORE AND WHOLESALE TRADERS OF SAMPLE TOWN"
        val lines = band.ink(card(long), CardTemplates.W, CardTemplates.H).lines.map { it.words }
        assertTrue("$lines", long.split(" ").all { w -> lines.any { l -> w in l.split(" ") } })
    }

    /** BC-3270: what the preview says is what the drawing left out. */
    @Test fun `the owner is told of lines that found no room`() {
        fonts()
        for (t in CardTemplates.all) assertEquals(t.ink(card("Demo Traders"), CardTemplates.W, CardTemplates.H).dropped, t.leftOut(card("Demo Traders")))
        assertTrue(DeskSource.of("BusinessCardPane.kt").contains("if (leftOut > 0) StatusText(word(W.biz_card_lines_left_out), bad = true)"))
        assertTrue(DeskSource.of("Main.kt").contains("reach = StatementReach.of(settings), payBy ="))
    }
}
