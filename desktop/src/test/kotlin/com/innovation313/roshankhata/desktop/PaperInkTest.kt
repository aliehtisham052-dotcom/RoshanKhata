package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DocKind
import com.innovation313.roshankhata.data.EntryItem
import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.EntryWithParty
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.PurchaseRegisterRow
import com.innovation313.roshankhata.data.SaleRegisterRow
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.ui.BidiPort
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Paper
import java.awt.print.Printable
import java.io.File
import java.nio.file.Files
import java.util.Locale
import javax.imageio.ImageIO

/**
 * No word of any sheet the computer prints lies on another, crosses a rule, or leaves its band or the paper, in nine
 * languages, with names that climb and hang (BC-2880, 23 Dec 2026). The cards and posters were held to their ink the same
 * day; the statement, registers, reports, lists, the ten invoices and the roll were drawn at the same fixed distances.
 */
class PaperInkTest {

    private class Lang(val tag: String, val shop: String, val name: String, val goods: String, val address: String)

    private val langs = listOf(
        Lang("en", "Al-Noor Traders", "Sample Customer", "Urea", "Main Bazaar, Sample Town"),
        Lang("ur", "گجر ٹریکٹر گیلری", "کھگہ گھی مرچ ایجنسی", "یوریا کھاد", "مین بازار، نمونہ ٹاؤن"),
        Lang("ur-Latn", "Gujjar Agri Store", "Sample Gahak", "Urea khad", "Main Bazaar"),
        Lang("sd", "ڳوٺ ڀليڪار ٻج ڪمپني", "نموني گراهڪ", "يوريا ڀاڻ", "مين بازار"),
        Lang("hi", "श्री कृष्णा ट्रैक्टर्स", "नमूना ग्राहक", "यूरिया खाद", "मेन बाज़ार"),
        Lang("bn", "শ্রী কৃষ্ণ ট্রাক্টর্স", "নমুনা গ্রাহক", "ইউরিয়া সার", "মেইন বাজার"),
        Lang("fa", "فروشگاه گندم گلستان", "مشتری نمونه", "کود اوره", "بازار اصلی"),
        Lang("ar", "مؤسسة النور للأسمدة", "عميل تجريبي", "يوريا", "السوق الرئيسي"),
        Lang("in", "Toko Gunung Jaya", "Pelanggan Contoh", "Pupuk Urea", "Pasar Utama")
    )

    private val day = 86_400_000L
    private val start = 1_760_000_000_000L

    private fun <T> speaking(l: Lang, block: (Words, Boolean) -> T): T {
        val before = Locale.getDefault()
        val locale = Locale.forLanguageTag(l.tag)
        Locale.setDefault(locale)
        try { return block(desktopWords(locale), BidiPort.isRtlLocale(locale)) } finally { Locale.setDefault(before) }
    }

    private fun a4() = PageFormat().apply { paper = Paper().apply { setSize(595.0, 842.0); setImageableArea(0.0, 0.0, 595.0, 842.0) } }

    /** Every page of [p] drawn with the ink pen; the faults, and the pictures when `-Dink.out` names a folder. */
    private fun faultsOf(name: String, p: Printable): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < 6) {
            val img = BufferedImage(1190, 1684, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics().apply { color = Color.WHITE; fillRect(0, 0, 1190, 1684); scale(2.0, 2.0) }
            val ink = PaperInk(g)
            if (p.print(ink, a4(), i) == Printable.NO_SUCH_PAGE) break
            out += ink.faults(595.0, 842.0).map { "$name page ${i + 1}: $it" }
            keep("$name-${i + 1}", img)
            i++
        }
        return out
    }

    private fun keep(name: String, img: BufferedImage) {
        System.getProperty("ink.out")?.let { File(it).mkdirs(); ImageIO.write(img, "png", File(it, "$name.png")) }
    }

    private fun entry(l: Lang, i: Int) = LedgerEntry(
        id = i.toLong(), partyId = 7, amount = if (i % 2 == 0) 46_500.0 + i else 950.0 * i, isGiven = i % 3 != 0,
        note = if (i % 4 == 0) l.goods else null, entryNumber = "RK-%06d".format(i), timestamp = start + i * day
    )

    @Test
    fun `no word touches another on the statement, the registers, the reports and the lists`() {
        val out = ArrayList<String>()
        for (l in langs) speaking(l) { words, rtl ->
            val rows = (1..24).map { i -> EntryWithItems(entry(l, i), if (i % 2 == 0) listOf(EntryItem(id = i.toLong(), entryId = i.toLong(), itemName = l.goods, quantity = 2.0, unit = "bag")) else emptyList()) }
            out += faultsOf("statement-${l.tag}", StatementPrint(words, rtl, l.shop, l.name, "0300 1234567", rows, opening = 1234.0, periodFrom = start))
            val sales = (1..14).map { i -> SaleRegisterRow(date = start + i * day, refNumber = "RK-$i", partyName = if (i % 2 == 0) l.name else "Sample Seeds Co.", itemName = if (i % 3 == 0) "DAP" else l.goods, batchNumber = "EM-2410", quantity = i.toDouble(), unit = "bag", amount = 3700.0 * i, company = l.shop, registrationNumber = null) }
            val buys = (1..9).map { i -> PurchaseRegisterRow(date = start + i * day, billNumber = "SB-10$i", billId = i.toLong(), supplierName = l.name, itemName = l.goods, batchNumber = "CF-25$i", expiryDate = start + 300 * day, quantity = 24.0, unit = "bottle", rate = if (i % 6 == 0) null else 700.0, company = l.shop, registrationNumber = null) }
            out += faultsOf("register-${l.tag}", RegisterPrint(words, rtl, l.shop, l.address + " · STRN 1234567", start, start + 30 * day, sales, buys))
            out += faultsOf("report-${l.tag}", ReportPrint(words, rtl, l.shop, words.text(W.all_settled), reportRows(l)))
            val head = listOf(words.text(W.pdf_rep_col_party), words.text(W.pdf_rep_col_gave), words.text(W.pdf_rep_col_got))
            out += faultsOf("table-${l.tag}", TablePrint(rtl, l.shop, words.text(W.pdf_rep_ledger_title), head, (1..20).map { listOf(if (it % 2 == 0) l.name else l.goods, Format.money(950.0 * it), "–") }, totals = listOf(words.text(W.pdf_reg_total_sales), Format.money(199500.0), "–"), made = madeLine(words)) { p, of -> "$p / $of" })
            out += faultsOf("day-${l.tag}", LinesPrint(words.text(W.pdf_rep_ledger_title), l.shop, (1..40).map { (if (it % 2 == 0) l.name else l.goods) to Format.money(950.0 * it) }, rtl))
        }
        assertTrue("${out.size} faults:\n" + out.joinToString("\n"), out.isEmpty())
    }

    /** The pen itself is held to account: two lines of a tall face at a Latin distance are a fault, and are said. */
    @Test
    fun `the pen sees words that touch, a word over a rule and one off the paper`() {
        val img = BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB)
        val ink = PaperInk(img.createGraphics())
        ink.font = java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, 40)
        ink.drawString("Agpy", 50f, 100f)
        ink.drawString("Tall", 50f, 118f)
        ink.drawLine(40, 104, 200, 104)
        ink.drawString("Far", 380f, 300f)
        val said = ink.faults(400.0, 400.0).joinToString()
        for (w in listOf("touches", "crosses the rule", "leaves the paper")) assertTrue("$w: $said", w in said)
    }

    @Test
    fun `the roll keeps every line of every script clear of the next`() {
        val out = ArrayList<String>()
        for (l in langs) speaking(l) { words, rtl ->
            for (settings in listOf(false, true)) {
                val lines = ThermalReceipt.testLines(words, l.shop) + (1..4).map { ThermalReceipt.Line(if (it % 2 == 0) l.name else l.goods, 22f, amount = Format.money(950.0 * it)) } +
                    ThermalReceipt.Line(words.text(W.pos_grand_total), 26f, bold = true, amount = Format.money(46500.0), doubleRule = true)
                val img = ThermalReceipt.image(lines, rtl, ThermalReceipt.Settings(wide = settings).width)
                keep("roll-${l.tag}-$settings", img)
                // The roll's lines are laid by the face's own height, so what is asked is that nothing is cut at its edges.
                val px = (0 until img.height).flatMap { y -> listOf(img.getRGB(0, y), img.getRGB(img.width - 1, y)) } + (0 until img.width).flatMap { x -> listOf(img.getRGB(x, 0), img.getRGB(x, img.height - 1)) }
                if (px.any { it and 0xFF < 128 }) out += "${l.tag} ${settings}: ink at the roll's edge"
            }
        }
        assertTrue(out.joinToString("\n"), out.isEmpty())
    }

    /** BC-2884: the roll's sums in Urdu began at one edge, 950 far from the last digits of 46,500. */
    @Test
    fun `the sums of a right-to-left roll end under each other`() {
        val img = ThermalReceipt.image(listOf("46,500", "950", "7").map { ThermalReceipt.Line("\u0645\u0627\u0644", 22f, amount = it) }, rtl = true)
        val rows = (0 until img.height).filter { y -> (0 until img.width / 2).any { x -> img.getRGB(x, y) and 0xFF < 128 } }
        val lines = rows.fold(ArrayList<ArrayList<Int>>()) { all, y -> all.apply { if (isEmpty() || last().last() < y - 2) add(arrayListOf(y)) else last() += y } }
        val ends = lines.map { ys -> (0 until img.width / 2).last { x -> ys.any { y -> img.getRGB(x, y) and 0xFF < 128 } } }
        assertTrue("$ends", ends.size == 3 && ends.max() - ends.min() <= 2)
    }

    private fun reportRows(l: Lang): List<EntryWithParty> = (1..20).map { i ->
        val e = entry(l, i)
        EntryWithParty(id = e.id, partyId = 7, amount = e.amount, isGiven = e.isGiven, note = e.note, entryNumber = e.entryNumber, timestamp = e.timestamp, partyName = if (i % 2 == 0) l.name else "Sample Seeds Co.")
    }

    @Test
    fun `no word touches another on the ten invoices`() {
        val out = ArrayList<String>()
        for (l in langs) speaking(l) { words, rtl ->
            val dir = Files.createTempDirectory("rk-ink").toFile()
            val settings = FileShopSettings(File(dir, "shop.properties")).apply {
                setBusinessName(l.shop); setBusinessAddress(l.address); setBusinessPhone("0300 0000000"); setBankName("Sample Bank"); setBankAccountTitle(l.shop)
                setTermsAndConditions(words.text(W.pdf_reg_note_1))
            }
            val ctx = Context(words, settings, ProfileImages(File(dir, "pictures")), rtl, Locale.forLanguageTag(l.tag))
            val items = listOf(
                InvoiceItem(invoiceId = 1, itemName = l.goods, quantity = 10.0, unit = "bag", rate = 4650.0),
                InvoiceItem(invoiceId = 1, itemName = l.name, quantity = 2.0, unit = "bag", rate = 12800.0),
                InvoiceItem(invoiceId = 1, itemName = "DAP", quantity = 50.0, unit = "kg", rate = 190.0)
            )
            for (design in 1..10) for (kind in listOf(null, DocKind.CHALLAN)) {
                val base = Invoice(id = 1, invoiceNumber = "INV-0007", customerName = l.name, customerPhone = "0311 1111111", invoiceDate = start, templateId = design, discountPercent = 5.0, receivedAmount = 20000.0, note = l.goods)
                val doc = InvoiceDesigns.pages(ctx, if (kind == null) base else base.copy(kind = kind, receivedAmount = null), items)!!
                val info = doc.finished[0].info
                val img = BufferedImage(info.pageWidth * 2, info.pageHeight * 2, BufferedImage.TYPE_INT_RGB)
                val g = img.createGraphics().apply { color = Color.WHITE; fillRect(0, 0, img.width, img.height); scale(2.0, 2.0) }
                val ink = PaperInk(g)
                doc.finished[0].canvas.replay(ink)
                val name = "${if (kind == null) "invoice" else "challan"}-${l.tag}-$design"
                out += ink.faults(info.pageWidth.toDouble(), info.pageHeight.toDouble()).map { "$name: $it" }
                keep(name, img)
            }
        }
        assertTrue("${out.size} faults:\n" + out.joinToString("\n"), out.isEmpty())
    }
}
