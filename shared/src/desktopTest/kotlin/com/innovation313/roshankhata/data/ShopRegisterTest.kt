package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-3361 (R5a-18): one row that cannot be read hides itself, not every shop after the first. */
class ShopRegisterTest {
    private val first = "roshan_khata.db"
    private fun row(id: Long, name: String) = """{"id":$id,"name":"$name","file":"${if (id == 1L) first else "roshan_khata_b$id.db"}"}"""
    private fun ids(raw: String?) = ShopRegister.read(raw, first).rows.map { it.id }

    @Test fun `no list yet is one shop, and nothing is damaged`() {
        val r = ShopRegister.read(null, first)
        assertEquals(listOf(1L), r.rows.map { it.id }); assertFalse(r.damaged)
    }

    @Test fun `what is written is read back whole`() {
        val rows = listOf(ShopRegister.Row(1, null, first), ShopRegister.Row(2, "Noor \"Seeds\"", "roshan_khata_b2.db"), ShopRegister.Row(13, "نور", "roshan_khata_b13.db"))
        val back = ShopRegister.read(ShopRegister.write(rows), first)
        assertEquals(rows.map { Triple(it.id, it.name, it.file) }, back.rows.map { Triple(it.id, it.name, it.file) }); assertFalse(back.damaged)
    }

    @Test fun `a bad row in the middle leaves the others`() {
        val raw = "[${row(1, "")},{\"id\":\"two\",\"name\":\"B\"},${row(3, "C")}]"
        assertEquals(listOf(1L, 3L), ids(raw)); assertTrue(ShopRegister.read(raw, first).damaged)
        assertEquals(listOf(1L, 3L), ids("[${row(1, "")},null,${row(3, "C")}]"))
    }

    @Test fun `text that is no list is one shop, and says so`() {
        for (raw in listOf("", "{", "nonsense")) { assertEquals(raw, listOf(1L), ids(raw)); assertTrue(raw, ShopRegister.read(raw, first).damaged) }
    }

    @Test fun `the first shop is put back, and the others stay`() = assertEquals(listOf(1L, 2L), ids("[${row(2, "B")}]"))

    @Test fun `two rows never open one book`() {
        assertEquals(listOf(1L, 2L), ids("[${row(1, "")},${row(2, "B")},{\"id\":4,\"name\":\"D\",\"file\":\"roshan_khata_b2.db\"}]"))
        assertEquals(listOf(1L, 2L), ids("[${row(1, "")},${row(2, "B")},{\"id\":2,\"name\":\"D\",\"file\":\"roshan_khata_b9.db\"}]"))
    }

    @Test fun `a book off the list keeps its number`() =
        assertEquals(12L, ShopRegister.highestIn(listOf(first, "roshan_khata_b3.db", "roshan_khata_b12.db", "roshan_khata_b40.db-wal", "viewer.db")))
}
