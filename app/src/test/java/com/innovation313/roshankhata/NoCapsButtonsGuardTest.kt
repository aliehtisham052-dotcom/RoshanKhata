package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-198: no button of these screens is in capitals beside sentence-case ones. */
class NoCapsButtonsGuardTest {

    /** The app's button styles that turn capitals off (themes.xml). */
    private val plain = setOf("BackupPrimaryButton", "BackupOutlineButton", "SettingDangerButton", "FilterTile", "FilterSegment")

    @Test fun `every button says it is not in capitals`() {
        for (layout in listOf("activity_report_problem", "item_staff", "sheet_filter", "sheet_settings")) {
            val buttons = BatchSource.views(BatchSource.layout(layout)).filter { it.tagName.endsWith("MaterialButton") }
            assertTrue(layout, buttons.isNotEmpty())
            for (b in buttons) assertTrue(
                "$layout ${b.getAttribute("android:id")}",
                b.getAttribute("android:textAllCaps") == "false" || b.getAttribute("style").removePrefix("@style/") in plain
            )
        }
    }

}
