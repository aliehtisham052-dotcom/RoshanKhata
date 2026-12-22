package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-167 and RK-295: accounts wait in the bin until deleted for good; the tile, the help and the messages use one name. */
class BinWordingTest {
    @Test
    fun `a deleted account has no thirty days`() {
        for (f in StringsFiles.folders) {
            val all = StringsFiles.all(f).filterKeys { it == "delete_party_confirm" || it.startsWith("delete_parties_confirm[") }
            assertTrue(f, all.size >= 2)
            for ((k, v) in all) assertFalse("$f $k: $v", v.contains("30"))
        }
    }

    @Test
    fun `the tile is called what the help calls it`() {
        for (f in StringsFiles.folders) {
            val tile = StringsFiles.text(f, "tile_bin")
            assertTrue("$f: $tile", StringsFiles.text(f, "faq_a_delete_pc").contains(tile))
        }
    }

    @Test
    fun `a dismissed pair comes back when something changes, not while it changes`() {
        assertEquals("Jab tak kuch na badle, dobara nahi dikhega.", StringsFiles.text("values-b+ur+Latn", "duplicate_dismissed"))
        assertTrue(StringsFiles.text("values-ur", "duplicate_dismissed").contains("نہ بدلے"))
    }
}
