package com.innovation313.roshankhata.desktop

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-246: with Windows' animation effects off nothing takes time to move. */
class DeskMotionOffTest {

    @After
    fun ask() { DeskMotion.forced = null }

    @Test
    fun `durations are nothing while animations are off`() {
        DeskMotion.forced = false
        assertFalse(DeskMotion.on)
        assertEquals(0, DeskMotion.ms(Motion.PAGE))
        DeskMotion.forced = true
        assertEquals(Motion.PAGE, DeskMotion.ms(Motion.PAGE))
    }

    @Test
    fun `no owned file moves without asking`() {
        for (f in listOf("Motion.kt", "MotionKit.kt", "Fluent.kt", "Panes.kt", "Shell.kt", "Main.kt")) {
            val bare = Regex("""\btween\((?!DeskMotion\.ms\()""").findAll(DeskSource.of(f)).count()
            assertEquals(f, 0, bare)
        }
        assertTrue("|| !DeskMotion.on" in DeskSource.of("StampMoment.kt"))
    }
}
