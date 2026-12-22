package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The registers' buttons can be seen and ask before the paper leaves (22 Dec 2026, P3-05, C-01). */
class RegisterLayoutTest {
    @Test fun `no button is zero wide in a column`() {
        for (name in listOf("activity_register_report", "activity_inspector_report")) {
            val doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(PhoneSources.layout(name).byteInputStream())
            val nodes = doc.getElementsByTagName("LinearLayout")
            for (i in 0 until nodes.length) {
                val box = nodes.item(i) as org.w3c.dom.Element
                if (box.getAttribute("android:orientation") != "vertical") continue
                for (k in 0 until box.childNodes.length) {
                    val child = box.childNodes.item(k) as? org.w3c.dom.Element ?: continue
                    assertFalse("$name: ${child.getAttribute("android:id")}", child.getAttribute("android:layout_width") == "0dp")
                }
            }
        }
    }

    @Test fun `preview, download and share ask first`() {
        for (f in listOf("RegisterReportActivity.kt", "InspectorReportActivity.kt")) {
            val s = PhoneSources.code(PhoneSources.kt(f))
            for (b in listOf("btnPreview", "btnDownload", "btnShare")) assertTrue("$f $b", s.contains("$b.setOnClickListener { needExport {"))
        }
    }
}
