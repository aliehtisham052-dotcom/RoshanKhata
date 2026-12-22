package com.innovation313.roshankhata.desktop

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** RK-281: the computer's night tints are the phone's, read from the phone's own colors.xml. */
class PhoneWindowsPaletteTest {

    @Test
    fun `each night ink and tint is the phone's`() {
        val pairs: List<Pair<String, Color>> = listOf(
            "tile_card_fg" to LookPalette.VIOLET_DARK, "tile_card_bg" to LookPalette.VIOLET_TINT_DARK,
            "tile_insights_fg" to LookPalette.SLATE_DARK, "tile_insights_bg" to LookPalette.SLATE_TINT_DARK,
            "tile_stock_fg" to LookPalette.CLAY_DARK, "tile_stock_bg" to LookPalette.CLAY_TINT_DARK,
            "tile_bin_fg" to LookPalette.ROSE_DARK, "tile_bin_bg" to LookPalette.ROSE_TINT_DARK,
            "tile_followup_fg" to LookPalette.OLIVE_DARK, "tile_followup_bg" to LookPalette.OLIVE_TINT_DARK,
            "tile_khata_bg" to LookPalette.ACCENT_TINT_DARK, "tile_insights_bg" to LookPalette.GIVE_TINT_DARK,
            "tile_bills_bg" to LookPalette.WARN_TINT_DARK
        )
        for ((name, ours) in pairs) assertEquals(name, TileIcons.color(name, dark = true), ours)
    }
}
