package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

/** D-15 (22 Dec 2026): a picture from an archive takes the old one's place only once it is whole. */
class PictureReplaceKeepsOldTest {
    private lateinit var dir: File
    private lateinit var old: File

    @Before fun open() {
        dir = Files.createTempDirectory("rk-picture").toFile()
        old = File(dir, "sig_7.png").apply { writeText("the old signature") }
    }
    @After fun close() { dir.deleteRecursively() }

    @Test fun `a whole picture replaces the old one`() {
        assertEquals(3L, PhotoArchive.putInPlace("new".byteInputStream(), old, room = 100))
        assertEquals("new", old.readText())
        assertEquals("nothing left beside it", 1, dir.list()!!.size)
    }

    @Test fun `an archive that breaks off half way leaves the old one`() {
        val broken = object : InputStream() {
            private var n = 0
            override fun read(): Int = if (n++ < 5) 65 else throw IOException("cut")
        }
        try { PhotoArchive.putInPlace(broken, old, room = 100); fail("it threw") } catch (_: IOException) {}
        assertEquals("the old signature", old.readText())
        assertEquals(1, dir.list()!!.size)
    }

    @Test fun `one that is too large leaves the old one`() {
        assertNull(PhotoArchive.putInPlace("far too long".byteInputStream(), old, room = 4))
        assertEquals("the old signature", old.readText())
        assertEquals(1, dir.list()!!.size)
    }

    @Test fun `a first picture makes its folder`() {
        val first = File(dir, "bills/bill_1.jpg")
        PhotoArchive.putInPlace("new".byteInputStream(), first, room = 100)
        assertTrue(first.isFile)
    }
}
