package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-188: a code to be scanned is never taller than 60% of the screen, and the page keeps clear of the bars. */
class WarisQrFitsTest {

    @Test fun `the code is capped by the screen's height and the bars get their room`() {
        val show = BatchSource.body(BatchSource.code("WarisActivity.kt"), "showCodeDialog")
        assertTrue(show.contains("screen.heightPixels * QR_SHARE"))
        assertTrue(show.contains("width = side; height = side"))
        assertTrue(show.contains("setOnApplyWindowInsetsListener(page)"))
        assertTrue(BatchSource.code("WarisActivity.kt").contains("QR_SHARE = 0.6f"))
        assertEquals("center_horizontal", BatchSource.view("dialog_waris_qr", "ivQrCode").getAttribute("android:layout_gravity"))
    }

}
