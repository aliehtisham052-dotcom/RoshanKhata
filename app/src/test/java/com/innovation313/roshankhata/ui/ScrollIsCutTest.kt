package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A list or a scrolling answer never stands straight inside a view that does not cut its children (23 Dec 2026, BC-2710, the owner's
 * phone): Hudhud's sheet had clipChildren off for the round button's halo, so a long answer ran on under the check row, the chips and
 * the box, words over words. Read from every layout file, so no screen can bring it back.
 */
class ScrollIsCutTest {

    private val scrolling = listOf("ScrollView", "RecyclerView", "ViewPager", "ViewPager2", "ListView")

    private fun faults(xml: Element): List<String> {
        val out = ArrayList<String>()
        fun walk(e: Element) {
            val kids = (0 until e.childNodes.length).mapNotNull { e.childNodes.item(it) as? Element }
            for (k in kids) {
                if (e.getAttribute("android:clipChildren") == "false" && scrolling.any { k.tagName.substringAfterLast('.').endsWith(it) }) {
                    out += k.getAttribute("android:id").ifEmpty { k.tagName }
                }
                walk(k)
            }
        }
        walk(xml)
        return out
    }

    private fun parse(text: String) = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(text.byteInputStream()).documentElement

    @Test
    fun `no layout lets a scrolling part run past its own edge`() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
        val files = res.listFiles { f -> f.name.startsWith("layout") }!!.flatMap { it.listFiles()!!.toList() }.filter { it.extension == "xml" }
        assertTrue("the layouts were found", files.size > 50)
        assertEquals(emptyList<String>(), files.flatMap { f -> faults(parse(f.readText())).map { "${f.name}: $it" } })
    }

    @Test
    fun `the check finds the fault it is for`() {
        val a = "xmlns:android=\"http://schemas.android.com/apk/res/android\""
        val bad = "<LinearLayout $a android:clipChildren=\"false\"><ScrollView android:id=\"@+id/x\"/></LinearLayout>"
        val good = "<LinearLayout $a android:clipChildren=\"false\"><FrameLayout><ScrollView android:id=\"@+id/x\"/></FrameLayout></LinearLayout>"
        assertEquals(listOf("@+id/x"), faults(parse(bad)))
        assertEquals(emptyList<String>(), faults(parse(good)))
    }
}
