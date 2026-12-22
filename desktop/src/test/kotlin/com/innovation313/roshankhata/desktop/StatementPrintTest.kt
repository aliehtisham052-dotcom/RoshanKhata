package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.EntryItem
import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Paper
import java.awt.print.Printable
import java.io.File
import java.util.Locale
import javax.imageio.ImageIO

/**
 * The statement drawn the way a printer draws it, into a picture, in English
 * and Urdu. The pictures are kept (build/statement-proof) and desktop.yml
 * puts them on the desktop-test pre-release: a statement is checked by
 * looking at it (CLAUDE.md lesson 16), not only by counting pages.
 */
class StatementPrintTest {

    private fun entries(n: Int): List<EntryWithItems> = (1..n).map { i ->
        val e = LedgerEntry(
            id = i.toLong(), partyId = 7, amount = 1000.0 + i * 37, isGiven = i % 3 != 0,
            note = if (i % 4 == 0) "cash" else null, entryNumber = "RK-%06d".format(i),
            timestamp = 1_760_000_000_000L + i * 86_400_000L
        )
        val items = if (i % 2 == 0) listOf(EntryItem(id = i.toLong(), entryId = i.toLong(), itemName = "Urea", quantity = 2.0, unit = "bag")) else emptyList()
        EntryWithItems(e, items)
    }

    private fun format() = PageFormat().apply {
        paper = Paper().apply { setSize(595.0, 842.0); setImageableArea(0.0, 0.0, 595.0, 842.0) }
    }

    private fun render(tag: String, rows: List<EntryWithItems>): List<BufferedImage> {
        val previous = Locale.getDefault()
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        try {
            val s = StatementPrint(desktopWords(locale), tag == "ur", "Al-Noor Seeds", "Ali Raza", "0300 1234567", rows)
            val pages = ArrayList<BufferedImage>()
            var i = 0
            while (true) {
                val img = BufferedImage(1190, 1684, BufferedImage.TYPE_INT_RGB)
                val g = img.createGraphics()
                g.color = java.awt.Color.WHITE
                g.fillRect(0, 0, img.width, img.height)
                g.scale(2.0, 2.0)
                val r = s.print(g, format(), i)
                g.dispose()
                if (r == Printable.NO_SUCH_PAGE) break
                pages += img
                i++
            }
            return pages
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `a statement prints every entry over the right number of pages`() {
        assertEquals(1, render("en", entries(5)).size)
        assertEquals(1, render("en", emptyList()).size)
        val long = entries(61)
        val s = StatementPrint(desktopWords(Locale.ENGLISH), false, "Al-Noor Seeds", "Ali Raza", null, long)
        assertEquals(s.pageCount(), render("en", long).size)
    }

    /**
     * 21 Oct 2026: the page counts were fixed numbers (20 rows, then 26) that
     * did not fit the paper, and entries were drawn below it — a 60-entry
     * statement lost seven. Here every row is on a page exactly once, every
     * page's rows end above the bottom margin, and the closing box fits.
     */
    @Test
    fun `every entry is on a page and nothing runs off the paper`() {
        val bottom = StatementPrint.PAGE_H - 36.0
        for (period in listOf<Long?>(null, 1_759_000_000_000L)) for (n in listOf(0, 1, 15, 16, 17, 18, 35, 36, 37, 60, 61, 200)) {
            val s = StatementPrint(desktopWords(Locale.ENGLISH), false, "Al-Noor Seeds", "Ali Raza", null, entries(n), periodFrom = period)
            val pages = s.pages
            assertEquals((0 until n).toList(), pages.flatMap { it.toList() })
            pages.forEachIndexed { i, r ->
                if (!r.isEmpty()) {
                    val lastBottom = s.firstRowY(i == 0) + (r.count() - 1) * StatementPrint.ROW_H + StatementPrint.ROW_BOTTOM
                    assertTrue("n=$n page ${i + 1} runs off the paper ($lastBottom)", lastBottom <= bottom)
                }
            }
            val closingBottom = s.firstRowY(pages.size == 1) + pages.last().count() * StatementPrint.ROW_H + StatementPrint.CLOSING_H
            assertTrue("n=$n the closing box runs off the paper ($closingBottom)", closingBottom <= bottom)
            // 11 Nov 2026: the closing box takes rows with it, never a page of its own.
            if (n > 1) assertTrue("n=$n the closing box stands alone on its page", !pages.last().isEmpty())
            assertEquals(pages.size, s.pageCount())
        }
    }

    @Test
    fun `the proof pictures, English and Urdu`() {
        val dir = File("build/statement-proof").apply { mkdirs() }
        for (tag in listOf("en", "ur")) {
            val pages = render(tag, entries(24))
            pages.forEachIndexed { i, img -> ImageIO.write(img, "png", File(dir, "statement-$tag-${i + 1}.png")) }
            // Ink on the page, beyond the band: the rows were drawn.
            val img = pages.first()
            var ink = 0
            for (y in 400 until 1200 step 4) for (x in 0 until img.width step 4) if (img.getRGB(x, y) and 0xFFFFFF != 0xFFFFFF) ink++
            assertTrue("$tag page 1 looks empty ($ink inked points)", ink > 500)
        }
    }

    /** T43, 17 Nov 2026: money a supplier handed back says it was money and how it came; goods and old rows do not. */
    @Test
    fun `a supplier's money row says money and its way, goods and old rows do not`() {
        val w = desktopWords(Locale.ENGLISH)
        fun e(kind: String, method: String?, ref: String? = null) = LedgerEntry(
            id = 1, partyId = 7, amount = 500.0, isGiven = false, entryNumber = "RK-000001",
            timestamp = 1_760_000_000_000L, entryKind = kind, paymentMethod = method, paymentRef = ref
        )
        val money = StatementPrint.rowDetail(w, e(com.innovation313.roshankhata.data.EntryKind.MONEY, com.innovation313.roshankhata.data.PaymentMethod.CASH), emptyList())
        assertTrue(money, money.contains("Money") && money.contains("Cash"))
        val goods = StatementPrint.rowDetail(w, e(com.innovation313.roshankhata.data.EntryKind.NORMAL, null), emptyList())
        assertEquals("RK-000001", goods)
        // the pre-8-Nov default Cash on supplier goods stays unsaid
        assertEquals("RK-000001", StatementPrint.rowDetail(w, e(com.innovation313.roshankhata.data.EntryKind.NORMAL, com.innovation313.roshankhata.data.PaymentMethod.CASH), emptyList()))
        // with a reference the way is said once, by the reference
        val withRef = StatementPrint.rowDetail(w, e(com.innovation313.roshankhata.data.EntryKind.MONEY, com.innovation313.roshankhata.data.PaymentMethod.BANK, "TID 4411"), emptyList())
        assertEquals(1, Regex("Bank").findAll(withRef).count())
    }

    /** 22 Dec 2026: a row's goods and note ran off the paper and their end was lost to the customer. */
    @Test
    fun `a long detail wraps inside the margins, en and ur`() {
        val note = "paid half now and the rest after the harvest, as agreed on the phone with his brother"
        val goods = (1..4).map { EntryItem(id = it.toLong(), entryId = 1L, itemName = "Hybrid maize seed premium pack $it", quantity = 12.0 + it, unit = "bag") }
        val rows = entries(40).map { EntryWithItems(it.entry.copy(note = note), goods) }
        for (tag in listOf("en", "ur")) {
            val previous = Locale.getDefault()
            val locale = Locale.forLanguageTag(tag)
            Locale.setDefault(locale)
            try {
                val s = StatementPrint(desktopWords(locale), tag == "ur", "Al-Noor Seeds", "Ali Raza", "0300 1234567", rows)
                val lines = s.detailLines(0)
                assertTrue("$tag: ${lines.size} lines", lines.size in 2..StatementPrint.DETAIL_LINES)
                val g = BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
                g.font = java.awt.Font(PrintFonts.family, java.awt.Font.PLAIN, 8)
                try { lines.forEach { assertTrue("$tag: a line past the margin", PrintFonts.width(g, it) <= 523.0) } } finally { g.dispose() }
                // Taller rows still all stand on a page, once, above its margin.
                assertEquals(rows.indices.toList(), s.pages.flatMap { it.toList() })
                s.pages.forEachIndexed { i, r ->
                    val last = s.firstRowY(i == 0) + r.sumOf { StatementPrint.rowHeight(s.detailLines(it).size) } - StatementPrint.ROW_GAP
                    if (!r.isEmpty()) assertTrue("$tag page ${i + 1} runs off the paper ($last)", last <= StatementPrint.PAGE_H - 36.0)
                }
            } finally { Locale.setDefault(previous) }
        }
    }

    /**
     * RK-268 (22 Dec 2026): the shop's payment QR, signature and seal under the closing bar, as the phone's statement. Every
     * entry is still on a page once and the marks end above the bottom margin, in both directions; the QR only when there is
     * something to pay. The pictures are kept with the other proofs.
     */
    @Test
    fun `the shop's QR, signature and seal print on the last page and fit`() {
        val home = java.nio.file.Files.createTempDirectory("rk-marks").toFile()
        try {
            val images = com.innovation313.roshankhata.desktop.invoice.ProfileImages.forBusiness(home, 1L)
            images.dir.mkdirs()
            fun picture(kind: com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind, w: Int, h: Int, ink: java.awt.Color) {
                val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics(); g.color = ink; g.fillRect(0, 0, w, h); g.dispose()
                ImageIO.write(img, "png", images.file(kind))
            }
            val settings = FileShopSettings(File(home, "shop.properties"))
            val qrInk = java.awt.Color(10, 20, 200)
            val signInk = java.awt.Color(200, 20, 180)
            picture(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.QR, 300, 300, qrInk)
            picture(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.SIGNATURE, 300, 120, signInk)
            val dir = File("build/statement-proof").apply { mkdirs() }
            for (tag in listOf("en", "ur")) for (n in listOf(1, 9, 12, 16, 24, 40)) {
                val locale = Locale.forLanguageTag(tag)
                val previous = Locale.getDefault()
                Locale.setDefault(locale)
                try {
                    val design = com.innovation313.roshankhata.desktop.invoice.Context(desktopWords(locale), settings, images, tag == "ur", locale)
                    val marks = StatementMarks.of(design)!!
                    // A lone "I got" leaves nothing to pay: no QR then.
                    val rows = if (n == 1) entries(3).takeLast(1) else entries(n)
                    val owes = n != 1
                    val s = StatementPrint(desktopWords(locale), tag == "ur", "Al-Noor Seeds", "Ali Raza", "0300 1234567", rows, marks = marks)
                    assertEquals(rows.indices.toList(), s.pages.flatMap { it.toList() })
                    val end = s.firstRowY(s.pages.size == 1) + s.pages.last().count() * StatementPrint.ROW_H + StatementPrint.CLOSING_H + marks.height(owes)
                    assertTrue("$tag n=$n: the marks run off the paper ($end)", end <= StatementPrint.PAGE_H - 36.0)
                    val img = BufferedImage(1190, 1684, BufferedImage.TYPE_INT_RGB)
                    val g = img.createGraphics()
                    g.color = java.awt.Color.WHITE; g.fillRect(0, 0, img.width, img.height); g.scale(2.0, 2.0)
                    assertEquals(Printable.PAGE_EXISTS, s.print(g, format(), s.pageCount() - 1))
                    g.dispose()
                    fun points(c: java.awt.Color) = (0 until img.height step 2).flatMap { y -> (0 until img.width step 2).map { x -> x to y } }
                        .filter { (x, y) -> img.getRGB(x, y) and 0xFFFFFF == c.rgb and 0xFFFFFF }
                    val qr = points(qrInk); val sign = points(signInk)
                    assertEquals("$tag n=$n: the QR only when there is something to pay", owes, qr.isNotEmpty())
                    assertTrue("$tag n=$n: no signature", sign.isNotEmpty())
                    val bottom = (StatementPrint.PAGE_H - 36.0) * 2
                    for ((x, y) in qr + sign) assertTrue("$tag n=$n: a mark outside the margins ($x, $y)", y <= bottom && x in 70..1120)
                    // The signature at the end side, the QR at the start side.
                    assertTrue(tag, if (tag == "ur") sign.maxOf { it.first } < 595 else sign.minOf { it.first } > 595)
                    if (owes) assertTrue(tag, if (tag == "ur") qr.minOf { it.first } > 595 else qr.maxOf { it.first } < 595)
                    if (n == 9 || n == 24) ImageIO.write(img, "png", File(dir, "statement-marks-$tag-$n.png"))
                } finally { Locale.setDefault(previous) }
            }
        } finally { home.deleteRecursively() }
    }
}
