package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.WholeFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File

/**
 * BC-2563: at 150% text Khata's "I have to get" showed "Rs" and no figure, and the Indonesian "SAYA TERIMA" showed "SAYA":
 * one line, auto-sized to its floor, broken at the space. No money, and no word of an action, is shown in part.
 */
class MoneyShownWholeTest {

    private val repo = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/res").isDirectory }
    private val layouts = File(repo, "app/src/main/res/layout").listFiles()!!.filter { it.extension == "xml" }
        .associate { it.nameWithoutExtension to BatchSource.views(BatchSource.layout(it.nameWithoutExtension)) }

    private fun Element.id() = getAttribute("android:id").substringAfter('/')
    private fun Element.whole() = tagName.startsWith("com.innovation313.roshankhata.ui.Whole")
    /** One line, an ellipsis or auto-size: each can leave a part out. */
    private fun Element.limited() = getAttribute("android:maxLines") == "1" || getAttribute("android:singleLine") == "true" ||
        getAttribute("android:ellipsize").isNotEmpty() || getAttribute("app:autoSizeTextType") == "uniform"

    /** What is written, to the end of its line, or of the line its last bracket closes on. */
    private fun statement(s: String, from: Int): String {
        var depth = 0
        var i = from
        while (i < s.length && !(s[i] == '\n' && depth <= 0)) { if (s[i] == '(' || s[i] == '{') depth++; if (s[i] == ')' || s[i] == '}') depth--; i++ }
        return s.substring(from, i)
    }

    /** The views money is written into, read from the code: `findViewById(R.id.x).text = ... Format.money(...)`, or a variable of it. */
    private fun moneyViews(): Map<String, Set<String>> {
        val out = HashMap<String, MutableSet<String>>()
        val money = Regex("""Format\.(money|signed|customerBalance)|CustomerPage\.money""")
        File(repo, "app/src/main/java").walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            val s = f.readText()
            val ids = Regex("""(\w+)(?:\s*:\s*\w+)?\s*=\s*[\w.]*findViewById(?:<[\w.]+>)?\(R\.id\.(\w+)\)""").findAll(s)
                // One name can stand for two views of a file (tvTitle): each is held to the rule.
                .groupBy({ it.groupValues[1] }, { it.groupValues[2] })
            for (m in Regex("""(?:findViewById(?:<[\w.]+>)?\(R\.id\.(\w+)\)|(\w+))\.text\s*=\s*""").findAll(s)) {
                if (!money.containsMatchIn(statement(s, m.range.last + 1))) continue
                for (id in m.groupValues[1].takeIf { it.isNotEmpty() }?.let { listOf(it) } ?: ids[m.groupValues[2]].orEmpty())
                    out.getOrPut(id) { HashSet() }.addAll(Regex("""R\.layout\.(\w+)""").findAll(s).map { it.groupValues[1] })
            }
        }
        return out
    }

    @Test fun `no view that money is written into can leave a part of it out`() {
        val seen = HashSet<String>()
        val bad = ArrayList<String>()
        for ((id, inLayouts) in moneyViews()) for (l in inLayouts) for (v in layouts[l].orEmpty()) if (v.id() == id) {
            seen += id
            // The calculator's answer has a box of a fixed height and its own test (CalcDisplayFitTest); Home's balance shares its
            // line with the eye and is fitted by FitOneLine, with no least size (tested below).
            if (!v.whole() && v.limited() && id != "tvResult" && id != "tvNetBalance") bad += "$l/$id"
        }
        assertTrue("the reading of the code finds them: $seen", seen.containsAll(listOf("tvTotalGet", "tvPartyBalance", "tvLrEntryAmount", "tvStatOwe", "tvBalance", "tvEntryTitle")))
        assertEquals(emptyList<String>(), bad)
    }

    @Test fun `a whole view carries nothing that would limit it`() {
        val whole = layouts.flatMap { (l, vs) -> vs.filter { it.whole() }.map { l to it } }
        assertTrue(whole.size > 50)
        assertEquals(emptyList<String>(), whole.filter { it.second.limited() }.map { "${it.first}/${it.second.id()}" })
        for (id in listOf("btnGave", "btnGot", "btnDeleteSelected")) {
            val b = BatchSource.view("activity_party_detail", id)
            assertEquals(id, "com.innovation313.roshankhata.ui.WholeButton", b.tagName)
            assertEquals("it may grow", "wrap_content", b.getAttribute("android:layout_height"))
        }
        val home = BatchSource.code("MainActivity.kt")
        assertTrue("Home's balance has no least size", home.contains("eyeRoom, minScale = 0f)"))
    }

    @Test fun `no button is auto-sized on one line, and larger text lifts every button's limit`() {
        val sized = layouts.filterKeys { it != "activity_calculator" }.flatMap { (l, vs) ->
            vs.filter { it.tagName.endsWith("Button") && it.getAttribute("app:autoSizeTextType") == "uniform" }.map { "$l/${it.id()}" } }
        assertEquals(emptyList<String>(), sized)
        assertTrue(BatchSource.body(BatchSource.code("ui/TextFit.kt"), "walk").contains("view.maxLines = Int.MAX_VALUE"))
    }

    @Test fun `the shared screens draw their one-line money whole`() {
        val bad = ArrayList<String>()
        File(repo, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens").listFiles()!!.filter { it.extension == "kt" }.forEach { f ->
            Regex("""Text\((?:[^()]|\((?:[^()]|\([^()]*\))*\))*\)""").findAll(f.readText()).map { it.value }
                .filter { Regex("Format\\.(money|signed|customerBalance)").containsMatchIn(it) && "maxLines = 1" in it && "wholeFigure()" !in it }
                .forEach { bad += f.name + ": " + it.take(60) }
        }
        assertEquals(emptyList<String>(), bad)
        assertTrue(!File(repo, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens/FitFigure.kt").readText().contains("overflow = TextOverflow.Ellipsis"))
    }

    // ---------- the rule itself, with letters as wide as a bold Latin digit (wider than most) ----------

    private val wide = { t: String, size: Float -> t.sumOf { if (it in " .,\u2212-") 0.28 else 0.62 }.toFloat() * size }

    private fun check(what: String, text: String, room: Float, scale: Float, design: Float, floor: Float = 12f) {
        val fit = WholeFit.of(text, room, design * scale, floor * scale, 0.5f * scale, wide)
        val at = "$what \"$text\" at $scale in $room dp"
        assertTrue(at, fit.size > 0f && fit.size <= design * scale)
        // Drawn as Android draws it: broken at spaces only. Every piece fits, so nothing falls off and no figure is parted.
        for (w in text.split(' ')) assertTrue(at, wide(w, fit.size) <= room)
        if (fit.lines == 1) assertTrue(at, wide(text, fit.size) <= room)
        if (wide(text, design * scale) <= room) assertEquals("$at: as designed", design * scale, fit.size, 0f)
    }

    private val amounts = listOf("Rs 0", "Rs 1,238,067", "\u2212 Rs 1,238,067.50", "Rs 99,99,99,999.99", "Rp 999.999.999.999,99", "KWD 99,999,999.999")

    @Test fun `every amount to a hundred crore is whole at 85 to 200 percent on 320 to 411 dp`() {
        for (width in listOf(320f, 360f, 411f)) for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) for (a in amounts) {
            // Khata's two totals: the page's 24, the gap of 10, the box's 18, the arrow's 40.
            check("Khata total", a, (width - 24 - 10) / 2 - 18 - 40, scale, 15f)
            check("customer's balance", a, width - 28 - 24 - 48, scale, 21f)
            check("price check, half a sheet", a, (width - 40 - 12) / 2 - 24, scale, 22f)
            check("three tiles", a, (width - 32 - 16) / 3 - 20, scale, 18f)
        }
    }

    @Test fun `I gave and I got keep every word in all nine languages`() {
        val folders = File(repo, "app/src/main/res").listFiles()!!.filter { it.name.startsWith("values") && File(it, "strings.xml").isFile }
        val said = folders.mapNotNull { d ->
            val s = File(d, "strings.xml").readText()
            fun word(k: String) = Regex("<string name=\"$k\"[^>]*>([^<]*)</string>").find(s)?.groupValues?.get(1)
            word("i_gave")?.let { gave -> d.name to listOf(gave, word("i_got")!!) }
        }
        assertEquals(said.map { it.first }.toString(), 9, said.size)
        for ((lang, words) in said) for (w in words) for (width in listOf(320f, 360f, 411f)) for (scale in listOf(0.85f, 1f, 1.5f, 2f))
            // The bar's 32, the gap of 12, the button's own 32, its arrow and the room beside it 22.
            check(lang, w.uppercase(), (width - 32 - 12) / 2 - 32 - 22, scale, 14f)
    }

    @Test fun `a tab's count stands under its name, whatever the name`() {
        val tab = WholeFit.of("Suppliers of all\n1", 78f, 19.5f, 18f, 0.75f, wide)
        assertTrue(tab.lines >= 3 || tab.size < 19.5f)
        assertEquals(2, WholeFit.of("All\n3", 78f, 13f, 12f, 0.5f, wide).lines)
        assertEquals(13f, WholeFit.of("All\n3", 78f, 13f, 12f, 0.5f, wide).size, 0f)
    }

    @Test fun `the two that were seen`() {
        val total = WholeFit.of("Rs 1,238,067", 75f, 22.5f, 18f, 0.75f, wide)
        assertEquals("the sign over its figure", 2, total.lines)
        val got = WholeFit.of("SAYA TERIMA", 104f, 21f, 18f, 0.75f, wide)
        assertEquals(2, got.lines)
    }
}
