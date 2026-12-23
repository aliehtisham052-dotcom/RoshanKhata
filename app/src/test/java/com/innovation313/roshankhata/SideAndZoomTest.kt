package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.ZoomMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** BC-2564 (a phone on its side), BC-2565 (the add button over a row), BC-2566 (a menu that cannot be seen), RK-172 (zoom). */
class SideAndZoomTest {

    @Test fun `what stands beside the header is everything the layout hung under it`() {
        for ((screen, layout) in listOf("KhataActivity.kt" to "activity_khata", "PartyDetailActivity.kt" to "activity_party_detail", "MainActivity.kt" to "activity_main")) {
            val code = BatchSource.code(screen)
            val call = code.substringAfter("SidePane.on(this,").substringBefore("\n")
            assertTrue("$screen: before the insets", code.indexOf("SidePane.on(this,") in 0 until code.indexOf("ScreenInsets.on(this)"))
            val root = BatchSource.layout(layout)
            val kids = (0 until root.childNodes.length).mapNotNull { root.childNodes.item(it) as? Element }
            for (k in kids) {
                val id = k.getAttribute("android:id").substringAfter('/')
                // The add button hangs from the end alone; FabDock gives it the list's side.
                if (id == "header" || k.getAttribute("app:layout_constraintStart_toStartOf") != "parent") continue
                assertTrue("$layout: $id", "R.id.$id" in call)
            }
        }
    }

    @Test fun `every page with an add button over a list docks it at larger text`() {
        for (page in listOf("Khata", "Bills", "Products", "Cashbook", "Cheques", "Plans")) {
            val code = BatchSource.code(page + "Activity.kt")
            assertTrue(page, code.indexOf("FabDock.on(this,") in 0 until code.indexOf("ScreenInsets.on(this)"))
        }
        assertTrue(BatchSource.code("ui/FabDock.kt").contains("split || fontScale >= TextFit.STACK_SCALE"))
    }

    @Test fun `a menu on a dark bar is white, and its list keeps the app's own colours`() {
        for (l in listOf("activity_counter_sale", "activity_sales_report", "activity_day_book")) {
            val bar = BatchSource.view(l, "toolbar")
            assertEquals(l, "@style/ToolbarInk", bar.getAttribute("app:theme"))
            assertEquals(l, "@style/Theme.RoshanKhata", bar.getAttribute("app:popupTheme"))
        }
    }

    @Test fun `a picture never leaves its room`() {
        assertEquals("smaller: in the middle", 30f, ZoomMath.edge(-400f, 40f, 100f), 0f)
        assertEquals(0f, ZoomMath.edge(12f, 250f, 100f), 0f)
        assertEquals(-150f, ZoomMath.edge(-900f, 250f, 100f), 0f)
        assertEquals(-60f, ZoomMath.edge(-60f, 250f, 100f), 0f)
        assertEquals(1f, ZoomMath.zoom(1.2f, 0.1f), 0f)
        assertEquals(ZoomMath.MOST, ZoomMath.zoom(4f, 3f), 0f)
        // The point under the fingers stays: 40 at edge -10 is 50 into the picture; twice as large it is 100 in.
        assertEquals(40f, ZoomMath.round(-10f, 40f, 2f) + 100f, 0f)
    }

    @Test fun `both viewers can be enlarged`() {
        assertEquals("com.innovation313.roshankhata.ui.ZoomImageView", BatchSource.view("dialog_photo_viewer", "ivFullPhoto").tagName)
        val preview = BatchSource.code("PdfPreviewActivity.kt")
        assertTrue(preview.contains("rv.addOnItemTouchListener(ZoomAsk())") && preview.contains("keep = false"))
        assertTrue("it opens a second time", preview.contains("onDismiss = { zooming = false }"))
    }
}
