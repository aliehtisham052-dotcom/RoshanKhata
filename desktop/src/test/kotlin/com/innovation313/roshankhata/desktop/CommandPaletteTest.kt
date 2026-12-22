package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.desktop.CommandPalette.Kind
import com.innovation313.roshankhata.desktop.CommandPalette.Row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ctrl+K: what is typed finds the page, the task, the person or the product, in the order the eye expects. */
class CommandPaletteTest {
    private fun row(k: Kind, label: String, phone: String? = null, also: List<String> = emptyList()) = Row(k, label, phone = phone, also = also) {}
    private val rows = listOf(
        row(Kind.TASK, "I Gave"), row(Kind.PAGE, "Cheques", also = listOf("Cheque")), row(Kind.PAGE, "کیش بک", also = listOf("Cashbook", "Cash book")),
        row(Kind.PARTY, "Bilal Test", phone = "0300 1234567"), row(Kind.PARTY, "Hina Cheque Test"), row(Kind.PRODUCT, "Test Cheque Paper"), row(Kind.PRODUCT, "Bilal Soap", also = listOf("6291041500213"))
    )
    private fun labels(q: String) = CommandPalette.find(rows, q).map { it.label }

    @Test
    fun `nothing typed - the tasks and pages, no names of customers`() {
        assertEquals(listOf("I Gave", "Cheques", "کیش بک"), labels("  "))
    }

    @Test
    fun `the page before the person before the product`() {
        assertEquals(listOf("Cheques", "Hina Cheque Test", "Test Cheque Paper"), labels("cheque"))
        assertEquals("both begin with it: the person", listOf("Bilal Test", "Bilal Soap"), labels("bilal"))
    }

    @Test
    fun `a page answers to its other names, a person to his number, a product to its barcode`() {
        assertEquals("کیش بک", labels("cashbook").first())
        assertEquals(listOf("Bilal Test"), labels("0300123"))
        assertTrue(labels("6291041500213").contains("Bilal Soap"))
        assertEquals(emptyList<String>(), labels("zzzzzz"))
    }

    @Test
    fun `a long book gives eight of a kind and still the page`() {
        val many = List(400) { row(Kind.PARTY, "Cash Test $it") } + row(Kind.PAGE, "Cash flow")
        val found = CommandPalette.find(many, "cash")
        assertEquals(9, found.size)
        assertEquals("Cash flow", found.first().label)
    }

    @Test
    fun `it shows no balance and asks every PIN where it is asked`() {
        val s = DeskSource.part("Main.kt", "if (showPalette) {", "CommandPaletteDialog(rows)")
        assertFalse(s.contains("balance") || s.contains("Format.money"))
        assertTrue(s.contains("Gates.edit { bin = true }"))
        assertTrue("the page's own gate stands behind it", DeskSource.of("Main.kt").contains("LockedPage(need)"))
        assertTrue(DeskSource.of("Main.kt").contains("Key.K -> palette"))
    }
}
