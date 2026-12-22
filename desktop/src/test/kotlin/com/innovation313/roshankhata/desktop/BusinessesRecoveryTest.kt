package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.FileShopSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** A power cut that blanks the list of shops loses no shop (22 Dec 2026, the audit). Made-up names. */
class BusinessesRecoveryTest {

    private fun inHome(work: (File) -> Unit) {
        val home = Files.createTempDirectory("rk-shops").toFile()
        try { work(home) } finally { home.deleteRecursively() }
    }

    private fun book(f: File) = f.writeBytes("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) + ByteArray(84))

    @Test
    fun `a blank list is read from the one kept before it`() = inHome { home ->
        val b = Businesses(home)
        b.create("Noor Seeds")
        b.create("Green Fields")
        val list = home.resolve("businesses.properties")
        // What a cut leaves of a file whose data never reached the disk.
        list.writeBytes(ByteArray(list.length().toInt()))
        assertTrue("the shop kept in the list before", Businesses(home).list().any { it.name == "Noor Seeds" })
    }

    @Test
    fun `books no list names are found and listed again`() = inHome { home ->
        book(home.resolve("khata_b2.db"))
        FileShopSettings(home.resolve("shop_b2.properties")).setBusinessName("Noor Seeds")
        home.resolve("khata_b3.db").writeText("not a book")
        val b = Businesses(home)
        assertEquals(listOf(1L), b.list().map { it.id })
        val found = b.unlisted()
        assertEquals("only a real book", listOf(2L), found.map { it.id })
        assertEquals("Noor Seeds", found.single().name)
        b.addBack(found)
        val again = Businesses(home)
        assertEquals(listOf(1L, 2L), again.list().map { it.id })
        assertEquals("Noor Seeds", again.list().last().name)
        assertTrue("its number is never given to a new shop", again.create("Hill Store").id > 2L)
        assertTrue(again.unlisted().isEmpty())
    }

    @Test
    fun `a shop deleted here is not offered back, and no copy of the list names it`() = inHome { home ->
        val b = Businesses(home)
        val id = b.create("Noor Seeds").id
        b.dbFile(id).writeText("x")
        b.delete(id)
        book(b.dbFile(id))
        assertTrue(Businesses(home).unlisted().isEmpty())
        val kept = home.listFiles().orEmpty().filter { it.name.startsWith("businesses.properties") }
        assertTrue("its name is left in ${kept.map { it.name }}", kept.none { it.readText().contains("Noor Seeds") })
    }
}
