package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** What of an answer is shown before "Details" (BC-1560). Invented names and figures. */
class HudhudShortTest {
    private val long = "x".repeat(150)
    private fun of(lines: List<String>, ask: Hudhud.Ask? = null, care: Boolean = false, choice: Boolean = false, person: Boolean = false, label: String? = "Heading") =
        HudhudShort.of(label, lines, ask, care, choice, person)

    @Test fun `past the budget the rest waits behind Details`() {
        assertEquals(HudhudShort.Part(listOf("a", "b"), 2), of(listOf("a", "b", "c", "d")))
        assertEquals(HudhudShort.Part(listOf(long), 1), of(listOf(long, long)))
        val two = "One sentence here. " + "y".repeat(230) + "."
        assertEquals(HudhudShort.Part(listOf("One sentence here."), 1), of(listOf(two)))
    }

    @Test fun `one short line over, a warning, a choice and a person's money are never folded`() {
        val four = listOf("a", "b", "c", "d")
        assertEquals(0, of(listOf("a", "b", "c")).folded)
        assertEquals(0, of(four, care = true).folded)
        assertEquals(0, of(four, choice = true).folded)
        assertEquals(0, of(listOf("a", "b", "c", "Balance: Rs 500"), person = true).folded)
        // An explanation has eight texts.
        assertEquals(0, of(four, ask = Hudhud.Ask.Abilities).folded)
    }
}
