package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.desktop.gfx.PdfDocument
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale

/** RK-275 (22 Dec 2026), read from the words each design really draws; the phone draws by the same source. Invented names. */
class InvoiceFitTest {

    private val dir = Files.createTempDirectory("rk-fit").toFile()
    private val context = Context(
        desktopWords(Locale.ENGLISH),
        FileShopSettings(File(dir, "shop.properties")).apply {
            setBusinessName("Al-Noor Agri Store"); setBankAccountTitle("Al-Noor Agri Store and Wholesale Dealers")
        },
        ProfileImages(File(dir, "pictures")), rtl = false, locale = Locale.ENGLISH
    )
    private val longName = "Kamran Brothers General Store and Wholesale Dealers of Sample Town"

    private fun invoice(design: Int, charge: Double? = null, label: String? = null) = Invoice(
        id = 1, invoiceNumber = "INV-000007", customerName = longName, invoiceDate = 1_760_000_000_000L,
        templateId = design, additionalChargeAmount = charge, additionalChargeLabel = label
    )

    private fun lines(n: Int) = (1..n).map { InvoiceItem(invoiceId = 1, itemName = "Item $it", quantity = 1.0, unit = "kg", rate = 10.0) }
    private fun words(doc: PdfDocument, page: Int) = doc.finished[page].canvas.words
    private fun draw(inv: Invoice, items: List<InvoiceItem>) = InvoiceDesigns.pages(context, inv, items)!!

    @Test fun `a long customer's name is never one line under the invoice's number`() {
        for (design in 1..9) {
            val all = words(draw(invoice(design), lines(2)), 0)
            assertTrue("design $design prints the name's start", all.any { it.contains("Kamran Brothers") })
            assertTrue("design $design prints the name in one run", all.none { it.contains(longName) })
        }
    }

    @Test fun `sixty lines are numbered on every sheet, one sheet carries no number`() {
        for (design in 1..9) {
            val doc = draw(invoice(design), lines(60))
            val pages = doc.finished.size
            assertTrue("design $design took $pages page", pages > 1)
            for (p in 0 until pages) {
                val want = context.getString(W.pdf_stmt_page, p + 1, pages)
                assertEquals("design $design, sheet ${p + 1}", 1, words(doc, p).count { it.contains(want) })
            }
            val one = draw(invoice(design), lines(2))
            assertTrue("design $design", words(one, 0).none { it.contains(context.getString(W.pdf_stmt_page, 1, 1)) })
        }
    }

    @Test fun `a round-off down shows the subtotal it was taken from`() {
        val subtotal = context.getString(W.pdf_label_subtotal)
        for (design in 1..10) {
            assertTrue("design $design", words(draw(invoice(design, -4.0, "Round off"), lines(2)), 0).any { it.contains(subtotal) })
            assertTrue("design $design repeats the total as a subtotal", words(draw(invoice(design), lines(2)), 0).none { it.contains(subtotal) })
        }
    }

    @Test fun `a charge's long name is cut before its figure`() {
        val label = "Loading, unloading and freight charges from the wholesale market to the shop"
        for (design in 1..10) assertTrue("design $design", words(draw(invoice(design, 500.0, label), lines(2)), 0).none { it.contains(label) })
    }

    @Test fun `a batch is printed under its item in every design, only when written, and no figure moves for it`() {
        val batch = context.getString(W.batch_label, "SMP-0417")
        for (design in 1..10) {
            val plain = words(draw(invoice(design), lines(3)), 0)
            val with = words(draw(invoice(design), lines(3).mapIndexed { i, l -> if (i == 1) l.copy(batchNumber = "SMP-0417") else l }), 0)
            assertEquals("design $design", 1, with.count { batch in it })
            assertEquals("design $design: the rest is word for word as without it", plain, with.filter { batch !in it })
            assertEquals("design $design: a blank one prints nothing", plain, words(draw(invoice(design), lines(3).map { it.copy(batchNumber = "  ") }), 0))
        }
        // Sixty lines each with a batch still end above the foot, on numbered sheets.
        val many = draw(invoice(1), lines(60).map { it.copy(batchNumber = "SMP-0417") })
        assertEquals(60, many.finished.indices.sumOf { p -> words(many, p).count { batch in it } })
        assertTrue(many.finished.size > draw(invoice(1), lines(60)).finished.size)
    }
}
