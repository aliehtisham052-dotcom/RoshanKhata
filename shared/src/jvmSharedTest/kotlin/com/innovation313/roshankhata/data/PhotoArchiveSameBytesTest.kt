package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

/** D-02 (22 Dec 2026): the same photos are the same archive, whenever it is made; a changed photo is not. */
class PhotoArchiveSameBytesTest {
    private lateinit var dir: File

    @Before fun open() { dir = Files.createTempDirectory("rk-photos").toFile() }
    @After fun close() { dir.deleteRecursively() }

    private fun photo(name: String, text: String) = "bills/$name" to File(dir, name).apply { writeText(text); setLastModified(1_700_000_000_000L) }

    private fun bytes(sources: List<Pair<String, File>>) = ByteArrayOutputStream().also { PhotoArchive.zip(sources, it) }.toByteArray()

    @Test fun `two archives of the same photos, seconds apart and in another order, are the same bytes`() {
        val a = photo("bill_1.jpg", "one"); val b = photo("bill_2.jpg", "two")
        val first = bytes(listOf(a, b))
        Thread.sleep(2_100) // a zip's own time steps by two seconds
        assertArrayEquals(first, bytes(listOf(b, a)))
        assertEquals(PhotoArchive.signature(listOf(a, b)), PhotoArchive.signature(listOf(b, a)))
    }

    @Test fun `a photo added, replaced or removed changes the signature`() {
        val a = photo("bill_1.jpg", "one"); val b = photo("bill_2.jpg", "two")
        val was = PhotoArchive.signature(listOf(a, b))
        assertNotEquals("removed", was, PhotoArchive.signature(listOf(a)))
        b.second.setLastModified(1_700_000_100_000L)
        assertNotEquals("written again", was, PhotoArchive.signature(listOf(a, b)))
        assertNull(PhotoArchive.signature(emptyList()))
    }
}
