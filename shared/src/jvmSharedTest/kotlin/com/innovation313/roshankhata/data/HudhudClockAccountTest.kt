package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * BC-1520 (19 Dec 2026): a sentence that says the account or money is never told the date. Levantine Arabic "شو رصيد اليوم" (what is
 * today's balance) was read as the clock: the rules read nothing and the sense guessed the date at 0.68; "ما هو رصيد اليوم" was the
 * rules' own clock reading. Now the clock reader and the sense's date guess both stand down when a word means the account or money.
 * The date questions themselves keep the clock. Measured: the five frozen sets read byte-identically before and after.
 */
class HudhudClockAccountTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Ali Raza", "Bashir Ahmad").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, lang: String? = "ar") = Hudhud.understand(s, names, emptyList(), lang, emptyList())

    @Test fun `today's balance is never the date`() {
        for (s in listOf("شو رصيد اليوم", "شو رصيد اليوم؟", "ما هو رصيد اليوم", "كم رصيد اليوم", "رصيد اليوم"))
            assertNotEquals(s, Hudhud.Ask.Clock, read(s))
        assertEquals(Hudhud.Ask.Status(Hudhud.StatusOf.BOOK), read("ما هو رصيد اليوم"))
    }

    @Test fun `the date and the time keep the clock`() {
        for (s in listOf("شو التاريخ اليوم", "شو الساعة")) assertEquals(s, Hudhud.Ask.Clock, read(s))
        assertEquals(Hudhud.Ask.Clock, read("aaj kya tareekh hai", "ur-Latn"))
    }
}
