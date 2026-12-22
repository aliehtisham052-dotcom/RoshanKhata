package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-285: what happened is read out by itself, a refusal at once. */
class StatusTextLiveTest {

    @Test
    fun `the line is a live region`() {
        assertTrue("liveRegion = if (bad) LiveRegionMode.Assertive else LiveRegionMode.Polite" in DeskSource.function("DeskKit.kt", "fun StatusText("))
        assertTrue("StatusText(it, bad = true)" in DeskSource.function("Fluent.kt", "fun FluentField("))
    }
}
