package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** No money rule in these files counts in hundredths whatever the shop's money is (A-13, 22 Dec 2026): a dinar has a thousand
 * fils and a rupiah no coin at all. */
class NoFixedPaisaSourceTest {

    private val data = File("src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data")

    @Test
    fun `no fixed hundred and no fixed half paisa`() {
        val fixed = Regex("""\* 100(\.0)?\)|/ 100\.0|0\.005""")
        for (name in listOf("SeasonBook.kt", "Staff.kt", "RestoreCheck.kt", "KhataDao.kt")) {
            val bad = data.resolve(name).readLines().withIndex().filter { (_, l) -> !l.trimStart().startsWith("*") && !l.trimStart().startsWith("//") && fixed.containsMatchIn(l) }
            assertEquals("$name: " + bad.joinToString { "${it.index + 1}: ${it.value.trim()}" }, 0, bad.size)
        }
    }

    @Test
    fun `a dinar's third decimal is kept, in a season and in a salary`() {
        val was = Currency.symbol
        Currency.symbol = "KWD"
        try {
            val book = SeasonBook.book(listOf(SeasonBook.Line(partyId = 1, timestamp = MONEY_DAY, amount = 0.125, isGiven = true, seasonKey = null)))
            assertEquals(0.125, book.single().given, 0.0)
            assertEquals(33.333, StaffMath.month(100.0, 30, List(20) { StaffMath.ABSENT }, emptyList()).earned, 0.0)
        } finally { Currency.symbol = was }
    }

    @Test
    fun `an entry of a coin's difference is no twin in rupees and a rupiah's fraction is one`() = moneyBook { dao, _ ->
        val p = dao.party("Kamran Test")
        dao.gave(p, 100.0)
        assertNull(dao.sameDayTwin(p, 100.01, true, MONEY_DAY - 1, MONEY_DAY + 1))
        assertNotNull(dao.sameDayTwin(p, 100.3, true, MONEY_DAY - 1, MONEY_DAY + 1, halfCoin = 0.5))
    }
}
