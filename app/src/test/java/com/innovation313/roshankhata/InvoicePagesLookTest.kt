package com.innovation313.roshankhata

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The invoice pages looked at one by one (23 Dec 2026, wp15): what each finding's fix rests on. Plain text, no Android. */
class InvoicePagesLookTest {

    private val main: File = listOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    private fun layout(name: String) = File(main, "res/layout/$name.xml").readText()
    private fun view(xml: String, id: String): String {
        val at = xml.indexOf("android:id=\"@+id/$id\"")
        assertTrue(id, at > 0)
        return xml.substring(xml.lastIndexOf('<', at), xml.indexOf('>', at))
    }

    /** BC-2832: in Urdu a Latin name or number stood across the box from its icon. The phone box is left to right whole, icon too (13 Oct). */
    @Test
    fun `every box of the invoice form keeps its words beside its icon`() {
        val editor = layout("activity_invoice_editor")
        for (id in listOf("etInvoiceCustomer", "etInvoicePhone", "etInvoiceNumber")) {
            val box = view(editor, id)
            assertTrue(id, "android:textAlignment=\"viewStart\"" in box)
        }
        assertTrue("its icon and number stay together", "android:layoutDirection=\"ltr\"" in view(editor, "etInvoicePhone"))
        for (id in listOf("etRowName", "etRowQty", "etRowUnit", "etRowRate"))
            assertTrue(id, "android:textAlignment=\"viewStart\"" in view(layout("item_invoice_editor_row"), id))
    }

    /** BC-2834: the only serif face among the papers has figures that rise and fall; the papers ask for its even ones. */
    @Test
    fun `a paper's figures are of one height`() {
        val kit = File(main, "java/com/innovation313/roshankhata/data/InvoiceTemplateKit.kt").readText()
        assertTrue("if (!mono) fontFeatureSettings = \"lnum\"" in kit.substringAfter("fun paint(").substringBefore("fun solid("))
    }

    /** BC-2835: the statement's words stand under their head, and a row's wash covers all the lines the row takes. */
    @Test
    fun `a statement's rows line up with their head`() {
        val code = File(main, "java/com/innovation313/roshankhata/data/PdfExport.kt").readText().substringAfter("fun buildStatement(")
        assertEquals("nothing but the mark's own margin is drawn at the bare edge", 0, Regex("""drawText\([^\n]*, xDate, """).findAll(code).count())
        val wash = code.lines().single { "washFill)" in it }
        assertTrue(wash, "detailLines.size" in wash)
        assertTrue("measured before it is drawn", code.indexOf("val detailLines") < code.indexOf(wash))
    }

    /** BC-2836: on Android 15 and later a pale strip stood over the green bar of these pages, as RK-140's did. */
    @Test
    fun `the bar of each invoice page is one the insets know`() {
        for ((name, id) in listOf("activity_invoice_editor" to "toolbar", "activity_invoice_settings" to "toolbar", "activity_notebook" to "toolbar",
            "activity_pdf_preview" to "header", "activity_logo_maker" to "header", "activity_entry_detail" to "header"))
            assertTrue(name, Regex("""android:background="@color/(brand_green|section_tools)"""").containsMatchIn(view(layout(name), id)))
    }

    /** BC-2838: a choice among a few looks the same on every page: the chosen one filled green, white words. */
    @Test
    fun `no page draws its choices in Material's own grey`() {
        val style = File(main, "res/values/themes.xml").readText().substringAfter("<style name=\"ChoiceChip\"").substringBefore("</style>")
        assertTrue(style, "@color/poster_chip_bg" in style && "@color/poster_chip_text" in style)
        val bare = File(main, "res/layout").listFiles().orEmpty().filter { f ->
            f.readText().split("<com.google.android.material.chip.Chip").drop(1).any { chip ->
                val tag = chip.substringBefore(">")
                "Widget.MaterialComponents.Chip.Choice" in tag && "chipBackgroundColor" !in tag
            }
        }.map { it.name }
        assertEquals(emptyList<String>(), bare)
    }

    /** BC-2839: an entry's balance breaks before whose it is, and the customer's balance stands with its words. */
    @Test
    fun `a balance and the words that say whose it is are not torn`() {
        val line = "Bal: Rs 1,234,567 \u00b7 I have to get"
        val at = com.innovation313.roshankhata.ui.BalanceWords
        assertEquals(line, at.atDot(line, "I have to get", fits = true))
        assertEquals("Bal: Rs 1,234,567\nI have to get", at.atDot(line, "I have to get", fits = false))
        assertEquals("settled has no side to break at", "Bal: Rs 0", at.atDot("Bal: Rs 0", "", fits = false))
        val page = layout("activity_party_detail")
        assertEquals("the figure is as tall as its words", false, "android:minHeight" in view(page, "tvPartyBalance"))
        val touch = Regex("""android:minHeight="(\d+)dp"""").find(view(page, "balanceCard"))
        assertTrue("the card is what is touched", touch != null && touch.groupValues[1].toInt() >= 48)
        val code = File(main, "java/com/innovation313/roshankhata/PartyDetailActivity.kt").readText()
        assertTrue("findViewById<View>(R.id.balanceCard).setOnClickListener { copyBalance() }" in code)
    }

    /** BC-2840: the form's three steps share one page; each opens at its top, and an empty name is said on its box. */
    @Test
    fun `a step of the invoice form opens at its top and names the box it waits for`() {
        val code = File(main, "java/com/innovation313/roshankhata/InvoiceEditorActivity.kt").readText()
        val step = code.substringAfter("private fun showStep(").substringBefore("private fun goBack(")
        assertTrue("if (turned) {" in step && "R.id.editorScroll).scrollTo(0, 0)" in step)
        assertEquals("said in one place", 1, Regex("Toast.makeText\\(this, R.string.invoice_customer_required").findAll(code).count())
        assertTrue("etCustomer.error = " in code.substringAfter("private fun customerMissing()").substringBefore("}"))
    }

    /** BC-2841: the receipt's values stood on two sides of their column in Urdu, a Latin one at its far end. */
    @Test
    fun `a receipt's values begin on one side`() {
        for (id in listOf("tvParty", "tvEntryNumber", "tvDateTime", "tvNote", "tvGoods", "tvPaymentMethod", "tvBalance"))
            assertTrue(id, "android:textAlignment=\"viewStart\"" in view(layout("activity_entry_detail"), id))
    }

    /** BC-2842: one rule for a chosen choice, on the shared pages and the design filters too: filled green, white words. */
    @Test
    fun `a chosen choice is filled everywhere`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "shared/src").isDirectory }
        val theme = File(root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens/RoshanTheme.kt").readText()
        assertTrue("val ChosenGreen = Color(0xFF1B5E3A)" in theme)
        assertTrue("name=\"brand_green\">#1B5E3A<" in File(main, "res/values/colors.xml").readText())
        assertEquals("by day and at night", 2, Regex("secondaryContainer = (if \\(phone\\) )?ChosenGreen").findAll(theme).count())
        assertTrue("@color/button_green\"" in File(main, "res/drawable/bg_filter_chip.xml").readText().substringAfter("state_selected=\"true\"").substringBefore("</item>"))
        assertTrue("@color/poster_chip_bg" in File(main, "res/values/themes.xml").readText().substringAfter("<style name=\"ChoiceChip\"").substringBefore("</style>"))
    }

    /** BC-2843: with BC-2812 every button is in plain letters; these pages kept capitals beside them. */
    @Test
    fun `no button of these pages is in capitals or stretched`() {
        for ((name, ids) in mapOf("activity_invoice_editor" to listOf("btnBack", "btnNext"), "activity_khata" to listOf("fabAddParty"),
            "activity_party_detail" to listOf("btnFilterEntryDate", "btnGave", "btnGot"), "dialog_add_entry" to listOf("btnBatch", "btnEntrySave"),
            "activity_report" to listOf("btnShareReport"), "activity_entry_detail" to listOf("btnSignature", "btnSeason", "btnKind", "btnAdvice")))
            for (id in ids) view(layout(name), id).let {
                assertTrue("$name/$id", "android:textAllCaps=\"false\"" in it && "android:letterSpacing=\"0\"" in it)
            }
    }

    /** BC-2844: with BC-2815 every note is the one rounded card; only the crop page keeps its strip, edge to edge over the photo. */
    @Test
    fun `no note is a bare stripe`() {
        val stripes = File(main, "res/layout").listFiles().orEmpty().filter { "android:background=\"@color/note_bg\"" in it.readText() }.map { it.name }
        assertEquals(listOf("activity_image_crop.xml"), stripes)
    }

    /** BC-2845: the filled chip on a band of its own green could not be told from the band. */
    @Test
    fun `a chosen chip on the green band wears the gold edge`() {
        assertEquals(false, "\"@style/ChoiceChip\"" in layout("activity_report"))
        assertTrue("@style/ChoiceChip.OnBand" in layout("activity_report"))
        assertTrue("@color/gold_on_dark" in File(main, "res/color/chip_edge_on_band.xml").readText())
        assertTrue("@color/brand_green_dark\" android:state_checked" in File(main, "res/color/chip_bg_on_band.xml").readText())
    }

    /** BC-2954: a chip lays its colour over white paper of its own; a see-through one left white words on white by day. */
    @Test
    fun `no chip's colour is see-through`() {
        val used = File(main, "res").walkTopDown().filter { it.extension == "xml" }.flatMap { f ->
            Regex("""chipBackgroundColor(?:">|=")@color/(\w+)""").findAll(f.readText()).map { it.groupValues[1] } }.toSet()
        assertTrue("$used", "chip_bg_on_band" in used)
        val named = listOf("values", "values-night").flatMap { d ->
            Regex("""<color name="(\w+)">(#\w+|@color/\w+)<""").findAll(File(main, "res/$d/colors.xml").readText()).map { it.groupValues[1] to it.groupValues[2] } }
        fun hexes(name: String): List<String> {
            val own = File(main, "res/color/$name.xml").takeIf { it.isFile }?.readText()
                ?.let { t -> Regex("""android:color="(#\w+|@color/\w+)"""").findAll(t).map { it.groupValues[1] }.toList() }
                ?: named.filter { it.first == name }.map { it.second }
            assertTrue("$name is nowhere", own.isNotEmpty())
            return own.flatMap { if (it.startsWith("#")) listOf(it) else hexes(it.removePrefix("@color/")) }
        }
        val seeThrough = used.associateWith { n -> hexes(n).filter { it.length == 9 && !it.startsWith("#FF", true) } }.filterValues { it.isNotEmpty() }
        assertEquals(emptyMap<String, List<String>>(), seeThrough)
    }
}
