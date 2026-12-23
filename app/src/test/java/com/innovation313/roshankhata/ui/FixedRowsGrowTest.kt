package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A row that holds words is not a fixed number of dp high (BC-2888, 23 Dec 2026). TextFit lets a button or a label grow with
 * larger text, but leaves containers as they are: at 200%, or in a tall script, the words of the two search rows and of the
 * bar that counts the chosen entries were cut by the row they stand in. Such a row says its height as a least height. Boxes
 * for one or two letters (a customer's initials, the bell's number) keep their size: they are pictures.
 */
class FixedRowsGrowTest {

    private val letters = setOf("tvPreviewInitials", "tvAlertBadge", "tvDetailInitials", "tvInitials", "tvShopRowInitials", "tvContactInitials", "tvLrInitial")

    @Test
    fun `no row of words has a fixed height`() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
        val out = ArrayList<String>()
        for (f in res.listFiles { d -> d.name.startsWith("layout") }!!.flatMap { it.listFiles()!!.toList() }.filter { it.extension == "xml" }) {
            val all = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement
            fun kids(e: Element) = (0 until e.childNodes.length).mapNotNull { e.childNodes.item(it) as? Element }
            fun words(e: Element): List<String> = kids(e).flatMap { k ->
                val name = k.tagName.substringAfterLast('.')
                (if (listOf("TextView", "EditText", "Chip").any(name::endsWith) || (name.endsWith("Button") && !name.startsWith("Image"))) listOf(k.getAttribute("android:id").substringAfter('/')) else emptyList()) + words(k)
            }
            fun walk(e: Element) {
                val fixed = Regex("(\\d+)dp").matchEntire(e.getAttribute("android:layout_height"))?.groupValues?.get(1)?.toInt() ?: 0
                if (fixed >= 18 && kids(e).isNotEmpty()) (words(e) - letters).takeIf { it.isNotEmpty() }?.let { out += "${f.name}: ${e.getAttribute("android:id")} $it" }
                kids(e).forEach(::walk)
            }
            walk(all)
        }
        assertEquals("use wrap_content with android:minHeight", emptyList<String>(), out)
    }
}
