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
        val band = CardTemplates.byId(5)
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
