package com.innovation313.roshankhata.desktop

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** A small file of the computer that is there and cannot be read is not an empty one (BC-3489); half-way books are swept (BC-3493). */
class DeskFilesUnreadTest {
    private val home = Files.createTempDirectory("rk-unread").toFile()
    @After fun clean() { home.deleteRecursively() }

    /** A folder at the file's name: it exists, and reading it fails, as a file held by a virus scanner does. */
    private fun held(f: File) { f.delete(); f.mkdirs() }

    @Test fun `this computer's id is never made anew while the file is held, and comes back from its copy when it is damaged`() {
        val f = File(home, "live.install")
        val id = LiveDesk.install(home)
        assertEquals(id, LiveDesk.install(home))
        held(f)
        assertEquals("from its copy", id, LiveDesk.install(home))
        val copy = File(f.path + ".bak")
        copy.delete()
        held(f)
        assertTrue("no new id", runCatching { LiveDesk.install(home) }.isFailure)
        assertTrue("nor is one written", f.isDirectory && !copy.exists())
        f.delete()
        f.writeText(id)
        assertEquals(id, LiveDesk.install(home))
        f.writeBytes(ByteArray(32))
        assertEquals("cut by a power loss", id, LiveDesk.install(home))
        assertNotEquals(id, LiveDesk.install(Files.createTempDirectory(home.toPath(), "other").toFile()))
    }

    @Test fun `another book's mark is not lost to a file that could not be read`() {
        val f = File(home, "live.marks")
        LiveDesk.marks(home, "khata.db").put("one", 5)
        LiveDesk.marks(home, "khata_b2.db").put("two", 9)
        val whole = f.readBytes()
        held(f)
        LiveDesk.marks(home, "khata.db").put("one", 6)
        f.delete(); f.writeBytes(whole)
        assertEquals(9L, LiveDesk.marks(home, "khata_b2.db").get("two"))
        f.writeBytes(ByteArray(40))
        assertEquals("from its copy", 5L, LiveDesk.marks(home, "khata.db").get("one"))
    }

    @Test fun `the link notes wait for their file and keep what stood in it`() {
        val f = File(home, "customer_link.properties")
        DeskLinkPlace(f).putAll(mapOf("clinkstop|x" to "1", "clinkw|khata.db" to "me"))
        val whole = f.readBytes()
        held(f)
        val p = DeskLinkPlace(f)
        p.put("clinksent|y", "h")
        p.put("clinkw|khata.db", "a new one")
        assertTrue("not written over", f.isDirectory)
        assertEquals("h", p.get("clinksent|y"))
        f.delete(); f.writeBytes(whole)
        assertEquals("1", p.get("clinkstop|x"))
        assertEquals("h", p.get("clinksent|y"))
        assertEquals("the writer it always was", "me", p.get("clinkw|khata.db"))
        p.put("clinksent|z", "k")
        DeskLinkPlace(f).let { again -> assertEquals("h", again.get("clinksent|y")); assertEquals("1", again.get("clinkstop|x")); assertNull(again.get("none")) }
    }

    @Test fun `whole books left half way by a power cut go at the next opening`() {
        val from = File(home, "from-phone").apply { mkdirs() }; val to = File(home, "to-phone").apply { mkdirs() }
        val left = listOf(File(from, "rk-pair-1.part"), File(from, "rk-phone-2.part"), File(to, "rk-give-3.part"), File(to, "rk-pull-4.part"))
        left.forEach { it.writeText("a whole book") }
        val other = File(to, "notes.txt").apply { writeText("not one") }
        PhoneSync.clearIncoming(home)
        for (f in left) assertFalse(f.name, f.exists())
        assertTrue(other.exists())
    }
}
