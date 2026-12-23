package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.ui.ProductDetailsDialog
import com.innovation313.roshankhata.ui.TextFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The screens of 22 and 23 Dec 2026 at 150% and 200% text, on 360 and 320 dp phones (BC-2561, BC-2562), and a price's audit line (BC-2560). */
@RunWith(RobolectricTestRunner::class)
class LargeTextPhoneScreensTest {

    /** The room each box has: [sides] outside the line, [gap] between its [n] boxes. */
    private fun column(width: Int, sides: Int, gap: Int, n: Int) = (width - sides - gap * (n - 1)) / n.toFloat()

    @Test fun `a box is stacked before its figure is cut, and never at the normal size`() {
        for (width in listOf(320, 360, 411)) for ((sides, gap, n) in listOf(Triple(48, 8, 3), Triple(96, 12, 2))) {
            val c = column(width, sides, gap, n)
            assertFalse(TextFit.tight(c, 1f))
            for (scale in listOf(1.15f, 1.3f, 1.5f, 2f))
                assertTrue("$width at $scale", TextFit.tight(c, scale) || c - 24 >= TextFit.FIGURE_DP * scale)
        }
        assertTrue(TextFit.tight(column(360, 48, 8, 3), 1.5f))
        assertTrue(TextFit.tight(column(360, 96, 12, 2), 2f))
        assertTrue(TextFit.tight(column(320, 96, 12, 2), 1.5f))
    }

    @Test fun `the forms ask for it`() {
        val invoice = BatchSource.code("InvoiceEditorActivity.kt")
        assertTrue(BatchSource.body(invoice, "addRow").let { "fit.stackWhenTight(" in it && "fit.stackLineWhenLarge(v.findViewById(R.id.tvRowCalc))" in it })
        assertTrue(invoice.contains("fit.stackLineWhenLarge(tvItemsCount)") && invoice.contains("fit.stackWhenTight(btnDate.parent as LinearLayout"))
        assertTrue(BatchSource.body(invoice, "roomWhileTyping").contains("else if (!typing && bars.visibility != View.VISIBLE) bars.visibility = View.VISIBLE"))
        val form = BatchSource.code("ui/ProductDetailsDialog.kt")
        for (id in listOf("etSalePrice", "etCostPrice", "etPackUnit", "etPackPrice")) {
            assertTrue(form.contains("R.id.$id"))
            val line = BatchSource.view("dialog_edit_product", id).parentNode.parentNode as org.w3c.dom.Element
            assertEquals(id, "horizontal", line.getAttribute("android:orientation"))
        }
        assertTrue(BatchSource.body(BatchSource.code("WarisActivity.kt"), "stackActions").contains("maxLines = Int.MAX_VALUE"))
    }

    /** BC-2562: the limit was on the label above the box, so a long label could be cut and the box took anything. */
    @Test fun `a limit on the length stands on a box, never on a label`() {
        val folder = listOf("src/main/res/layout", "app/src/main/res/layout").map { java.io.File(it) }.first { it.isDirectory }
        for (f in folder.listFiles()!!.filter { it.extension == "xml" })
            for (v in BatchSource.views(BatchSource.layout(f.nameWithoutExtension)))
                if (v.tagName == "TextView") assertEquals(f.name + " " + v.getAttribute("android:id"), "", v.getAttribute("android:maxLength"))
        assertEquals("80", BatchSource.view("dialog_edit_product", "etProductName").getAttribute("android:maxLength"))
    }

    @Test fun `a price set where there was none is named, with a dash before it`() {
        val p = Product(name = "Test Spray", nameKey = "testspray", normalisedName = "test spray")
        val names = mapOf(R.string.sale_price_hint to "Cash", R.string.credit_price_hint to "Credit", R.string.product_pack_price to "Pack")
        fun said(a: Product, b: Product) = ProductDetailsDialog.priceChanges(a, b) { names[it] ?: "?" }.map { l -> l.filterNot { it in "\u2066\u2067\u2068\u2069\u200e\u200f\u202a\u202c" } }
        assertEquals(listOf("Cash \u2013 \u2192 1850"), said(p, p.copy(salePrice = 1_850.0)))
        assertEquals("only the one that changed", listOf("Credit 1900 \u2192 2000"), said(p.copy(salePrice = 1_850.0, creditPrice = 1_900.0), p.copy(salePrice = 1_850.0, creditPrice = 2_000.0)))
        assertEquals("a pack's price too", listOf("Pack 500 \u2192 \u2013"), said(p.copy(packPrice = 500.0), p))
        assertEquals(emptyList<String>(), said(p, p.copy(name = "Test Spray 1L")))
    }
}
