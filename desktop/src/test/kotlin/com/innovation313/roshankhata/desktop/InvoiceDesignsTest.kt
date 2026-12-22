package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns
import com.innovation313.roshankhata.desktop.invoice.InvoiceFonts
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.Locale
import javax.imageio.ImageIO

/**
 * The phone's ten invoice designs drawn on the computer (Phase 10), every
 * one, in English and Urdu, with a made-up shop (never real customers). The
 * first page of each is kept (build/invoice-proof) and desktop.yml puts the
 * pictures on the desktop-test pre-release, to be looked at (lesson 16).
 */
class InvoiceDesignsTest {

    private val items = listOf(
        InvoiceItem(invoiceId = 1, itemName = "Urea", quantity = 10.0, unit = "bag", rate = 4650.0),
        InvoiceItem(invoiceId = 1, itemName = "DAP", quantity = 2.0, unit = "bag", rate = 12800.0),
        InvoiceItem(invoiceId = 1, itemName = "Wheat seed", quantity = 50.0, unit = "kg", rate = 190.0)
    )

    private fun context(tag: String): Context {
        val dir = Files.createTempDirectory("rk-invoice").toFile()
        val settings = FileShopSettings(File(dir, "shop.properties")).apply {
            setBusinessName("Al-Noor Agri Store")
            setBusinessAddress("Main Bazaar, Sample Town")
            setBusinessPhone("0300 0000000")
            setBankName("Sample Bank")
            setBankAccountTitle("Al-Noor Agri Store")
            setTermsAndConditions("Goods once sold are not returned.")
        }
        val locale = Locale.forLanguageTag(tag)
        // The app's own RTL rule (Main: BidiPort.isRtlLocale), so every language is drawn as the app draws it.
        return Context(desktopWords(locale), settings, ProfileImages(File(dir, "pictures")), rtl = com.innovation313.roshankhata.ui.BidiPort.isRtlLocale(locale), locale = locale)
    }

    private fun invoice(design: Int) = Invoice(
        id = 1, invoiceNumber = "INV-0007", customerName = "Sample Customer", customerPhone = "0311 1111111",
        invoiceDate = 1_760_000_000_000L, templateId = design, discountPercent = 5.0, receivedAmount = 20000.0,
        note = "Thank you"
    )

    private fun ink(img: BufferedImage): Int {
        var n = 0
        for (y in 0 until img.height step 3) for (x in 0 until img.width step 3) if (img.getRGB(x, y) and 0xFFFFFF != 0xFFFFFF) n++
        return n
    }

    @Test
    fun `the invoice fonts and the mark are packed with the app`() {
        assertTrue(InvoiceFonts.allPresent())
        assertNotNull(InvoiceDesignsTest::class.java.getResource("/roshan_logo.png"))
    }

    @Test
    fun `every one of the ten designs draws a page with the invoice on it`() {
        val dir = File("build/invoice-proof").apply { mkdirs() }
        assertEquals((1..10).toList(), InvoiceDesigns.NAMES.map { it.first })
        // All nine of the app's languages (21 Oct 2026, the owner: check every language's mirror image).
        for (tag in listOf("en", "ur", "ur-Latn", "sd", "ar", "fa", "hi", "bn", "id")) {
            val previous = Locale.getDefault()
            Locale.setDefault(Locale.forLanguageTag(tag))
            try {
                val ctx = context(tag)
                for (design in 1..10) {
                    val doc = InvoiceDesigns.pages(ctx, invoice(design), items)
                    assertNotNull("design $design ($tag) drew nothing", doc)
                    val img = doc!!.picture(0, 1.5f)
                    val inked = ink(img)
                    assertTrue("design $design ($tag) looks empty: $inked", inked > 800)
                    ImageIO.write(img, "png", File(dir, "invoice-$tag-$design.png"))
                }
            } finally {
                Locale.setDefault(previous)
            }
        }
    }

    /**
     * The documents (schema 40, 29 Oct 2026): a quotation wears its own
     * heading where the invoice says INVOICE, and a delivery challan prints
     * no rate, amount or total — the driver's paper says what went out, never
     * what it costs. Every design, every language; proofs quotation-<lang>.png
     * and challan-<lang>.png beside the invoices'.
     */
    @Test
    fun `a quotation says quotation and a challan prints no prices, in every design`() {
        val dir = File("build/invoice-proof").apply { mkdirs() }
        for (tag in listOf("en", "ur")) {
            val previous = Locale.getDefault()
            Locale.setDefault(Locale.forLanguageTag(tag))
            try {
                val ctx = context(tag)
                val quotationWord = ctx.getString(com.innovation313.roshankhata.words.W.doc_kind_quotation)
                val challanWord = ctx.getString(com.innovation313.roshankhata.words.W.doc_kind_challan)
                val invoiceWord = ctx.getString(com.innovation313.roshankhata.words.W.pdf_label_invoice)
                // Urea's rate and line total, whatever the language groups its digits with.
                val rate = Regex("4\\D?650")
                val lineTotal = Regex("46\\D?500")
                for (design in 1..10) {
                    val quotation = invoice(design).copy(invoiceNumber = "Q-000003", kind = com.innovation313.roshankhata.data.DocKind.QUOTATION, receivedAmount = null)
                    val q = InvoiceDesigns.pages(ctx, quotation, items)!!
                    val qWords = q.finished.flatMap { it.canvas.words }
                    assertTrue("design $design ($tag): the quotation's heading is missing", qWords.any { it.equals(quotationWord, ignoreCase = true) })
                    assertTrue("design $design ($tag): a quotation must not say INVOICE", qWords.none { it.equals(invoiceWord, ignoreCase = true) })
                    assertTrue("design $design ($tag): a quotation prints its rates", qWords.any { rate.containsMatchIn(it) })

                    val challan = invoice(design).copy(invoiceNumber = "DC-000003", kind = com.innovation313.roshankhata.data.DocKind.CHALLAN, receivedAmount = null)
                    val d = InvoiceDesigns.pages(ctx, challan, items)!!
                    val dWords = d.finished.flatMap { it.canvas.words }
                    assertTrue("design $design ($tag): the challan's heading is missing", dWords.any { it.equals(challanWord, ignoreCase = true) })
                    assertTrue("design $design ($tag): a challan printed a rate", dWords.none { rate.containsMatchIn(it) })
                    assertTrue("design $design ($tag): a challan printed a line total", dWords.none { lineTotal.containsMatchIn(it) })
                    assertTrue("design $design ($tag): a challan printed the total word", ctx.getString(com.innovation313.roshankhata.words.W.pdf_label_total) !in dWords)
                    assertTrue("design $design ($tag): a challan still lists its goods", dWords.any { it.contains("Urea") })
                    if (design == 1) {
                        ImageIO.write(q.picture(0, 1.5f), "png", File(dir, "quotation-$tag.png"))
                        ImageIO.write(d.picture(0, 1.5f), "png", File(dir, "challan-$tag.png"))
                    }
                }
            } finally {
                Locale.setDefault(previous)
            }
        }
    }

    @Test
    fun `a long invoice runs onto a second page instead of off the first`() {
        val many = (1..40).map { InvoiceItem(invoiceId = 1, itemName = "Item $it", quantity = 1.0, rate = 100.0) }
        val doc = InvoiceDesigns.pages(context("en"), invoice(1), many)!!
        assertTrue(doc.finished.size >= 2)
    }

    /**
     * RK-261: the plain sheet (drawn when a design cannot be) never looked at the kind. A challan drawn twice, its rates far
     * apart, must be the same picture: whatever is printed, it is not a price. An invoice must not be.
     */
    @Test
    fun `the plain sheet prints no price on a challan and says what it is`() {
        fun sheet(kind: String, rate: Double): Pair<InvoicePrint, BufferedImage> {
            val p = InvoicePrint(desktopWords(Locale.ENGLISH), false, "Al-Noor Traders", null,
                invoice(1).copy(kind = kind, invoiceNumber = "X-000003", receivedAmount = null, note = "Gate two ".repeat(60)),
                listOf(InvoiceItem(invoiceId = 1, itemName = "Urea with a very long name of its own ".repeat(5), quantity = 4.0, unit = "bag", rate = rate)))
            val img = BufferedImage(595, 842, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics().apply { color = java.awt.Color.WHITE; fillRect(0, 0, 595, 842) }
            val page = java.awt.print.PageFormat().apply { paper = java.awt.print.Paper().apply { setSize(595.0, 842.0); setImageableArea(0.0, 0.0, 595.0, 842.0) } }
            assertEquals(java.awt.print.Printable.PAGE_EXISTS, p.print(g, page, 0))
            g.dispose()
            return p to img
        }
        fun same(a: BufferedImage, b: BufferedImage) = (0 until a.height).all { y -> (0 until a.width).all { x -> a.getRGB(x, y) == b.getRGB(x, y) } }
        val challan = com.innovation313.roshankhata.data.DocKind.CHALLAN
        val made = com.innovation313.roshankhata.data.DocKind.INVOICE
        assertTrue("a challan's price changed its sheet", same(sheet(challan, 1.0).second, sheet(challan, 987_654.0).second))
        assertTrue("an invoice's price is on it", !same(sheet(made, 1.0).second, sheet(made, 987_654.0).second))
        assertEquals(desktopWords(Locale.ENGLISH).text(com.innovation313.roshankhata.words.W.doc_kind_challan), sheet(challan, 1.0).first.heading())
    }
}
