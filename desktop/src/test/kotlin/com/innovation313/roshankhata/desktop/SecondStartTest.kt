package com.innovation313.roshankhata.desktop

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2206: a second start brings the open window forward, once, and tells the owner only when nobody answers. */
class SecondStartTest {
    private val dir: File = Files.createTempDirectory("rk-wake").toFile()
    @After fun clean() { dir.deleteRecursively() }

    @Test
    fun `one call wakes once`() {
        assertFalse(SingleInstance.called(dir))
        assertTrue(SingleInstance.call(dir))
        assertTrue(SingleInstance.called(dir))
        assertFalse(SingleInstance.called(dir))
        assertTrue(SingleInstance.answered(dir, 1))
    }

    @Test
    fun `an old call wakes nobody and is cleared`() {
        val now = System.currentTimeMillis()
        SingleInstance.call(dir, now - SingleInstance.WAKE_MS - 1)
        assertFalse(SingleInstance.called(dir, now))
        assertTrue(dir.listFiles()!!.isEmpty())
    }

    @Test
    fun `an open window answers while the second start waits`() {
        SingleInstance.call(dir)
        val window = Thread { Thread.sleep(150); SingleInstance.called(dir) }.apply { start() }
        assertTrue(SingleInstance.answered(dir, 3_000))
        window.join()
    }

    @Test
    fun `nobody there - said, and the call taken back`() {
        SingleInstance.call(dir)
        assertFalse(SingleInstance.answered(dir, 150))
        assertTrue(dir.listFiles()!!.isEmpty())
        assertFalse("no folder to call in", SingleInstance.call(File(dir, "none/there")))
    }
}
