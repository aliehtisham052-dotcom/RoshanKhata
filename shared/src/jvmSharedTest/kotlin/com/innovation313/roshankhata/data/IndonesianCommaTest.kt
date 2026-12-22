package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-304 (X2b-25): a comma after a figure is a comma; a full stop cut "40.000, stok 300.000" in two. */
class IndonesianCommaTest {
    @Test
    fun `no sentence is cut after a figure`() {
        val cut = Regex("\\d\\. [a-z]")
        assertEquals(emptyList<String>(), StringsFiles.all("values-in").filterValues { cut.containsMatchIn(it) }.keys.toList())
        assertTrue(StringsFiles.text("values-in", "hudhud_kn_k105_ex").contains("40.000, stok 300.000"))
    }
}
