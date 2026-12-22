package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-232: a button that is only a picture has a spoken name. */
class IconOnlyNamedTest {

    @Test
    fun `icon buttons and the closing crosses are named`() {
        assertTrue("name = tip" in DeskSource.function("Fluent.kt", "fun IconAction("))
        assertTrue("name = word(W.close)" in DeskSource.function("Fluent.kt", "fun DialogFrame("))
        assertTrue("name = word(W.close)" in DeskSource.function("Shell.kt", "fun DialogHead("))
        assertTrue("name = if (compact)" in DeskSource.function("Shell.kt", "fun BackupChip("))
    }

    @Test
    fun `the assistant's button is not the search glass, and its picture is there`() {
        assertTrue("IconAction(\"ic_ask_chat\"" in DeskSource.of("Shell.kt"))
        assertTrue(TileIcons.xml("ic_ask_chat", dark = false)!!.contains("pathData"))
    }

    @Test
    fun `the header leaves the title its room on a laptop`() {
        val dp = androidx.compose.ui.unit.Dp(1f)
        val actions = headerActionsMax(dp * 841, roomy = false, fontScale = 1f)
        // 841 less the padding, the gaps, the cloud, four icons and Add customer.
        assertTrue("title keeps 160 dp", 841 - 108 - 42 - 144 - 136 - actions.value >= 160f)
        assertEquals(dp * 1500 * 0.42f, headerActionsMax(dp * 1500, roomy = true, fontScale = 1f))
    }
}
