package com.innovation313.roshankhata.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-140 / RK-199 (22 Dec 2026): ScreenInsets pads a screen's header band by the status bar. Screens whose band is a
 * toolbar (R.id.toolbar; payToolbar on the Paisa aaya ki awaaz screen) had no R.id.header, so ScreenInsets treated
 * them as headerless and padded the whole page: a pale strip over the dark band on Android 15+. It now takes the
 * toolbar ids as the header. The screens that still have no id at all (the batches that own those layouts give them
 * @+id/header) are on src/test/resources/theme_allow_header.txt, a list that only shrinks.
 */
class HeaderIdGuardTest {
    private val insets = File(ThemeRes.java, "com/innovation313/roshankhata/ui/ScreenInsets.kt").readText(Charsets.UTF_8)

    @Test
    fun screenInsetsTakesToolbarAndPayToolbarAsTheHeader() {
        assertTrue(insets.contains("findViewById(R.id.header)"))
        assertTrue("R.id.toolbar is a header", insets.contains("findViewById(R.id.toolbar)"))
        assertTrue("R.id.payToolbar is a header", insets.contains("findViewById(R.id.payToolbar)"))
    }

    @Test
    fun aFixedHeightToolbarGrowsByTheStatusBarSoItsTitleIsNotSqueezed() {
        // payToolbar is actionBarSize high; padding alone would leave 32 dp for its title.
        assertTrue(insets.contains("baseHeight + bars.top"))
    }

    @Test
    fun noLayoutHasTwoHeaderIdsSoTheLookupIsNeverAmbiguous() {
        val twice = ThemeRes.layouts().filter { f ->
            ThemeRes.all(ThemeRes.parse(f)).mapNotNull { ThemeRes.idOf(it) }.filter { it in setOf("header", "toolbar", "payToolbar") }.toSet().size > 1
        }.map { it.name }
        assertTrue("layouts with more than one header id: $twice", twice.isEmpty())
    }

    @Test
    fun everyScreenThatCallsScreenInsetsHasAHeaderIdUnlessItIsOnTheShrinkingList() {
        val extra = ThemeRes.beyond(ThemeRes.headerlessScreens(), ThemeRes.allowList("theme_allow_header.txt"))
        assertTrue("screens that call ScreenInsets.on with no header, toolbar or payToolbar id: $extra", extra.isEmpty())
    }
}
