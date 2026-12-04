package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone

/**
 * BC-727 (CI of 5074d19, 4 Dec 2026): "how many owe more than 10,000" built its heading from the sentence, then looked the sentence
 * up as a string KEY and threw "no string Customers who owe more than Rs 10,000" — three roles-matrix tests failed on CI. The heading
 * of a threshold count is words, never a key. Invented names only. CI's `:shared:desktopTest` is the run.
 */
class HudhudThresholdBookTest {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private val books = ArrayList<KhataDatabase>()

    @Before
    fun open() {
        keptZone = TimeZone.getDefault(); keptLocale = Locale.getDefault(); keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC")); Locale.setDefault(Locale.US); Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-threshold").toFile()
    }

    @After
    fun close() {
        Access.resetForTest()
        books.forEach { it.close() }
        dir.deleteRecursively()
        TimeZone.setDefault(keptZone); Locale.setDefault(keptLocale); Currency.symbol = keptSign
    }

    private val now: Long = DayMath.startOfDay(System.currentTimeMillis()) + 12 * 60 * 60_000L
    private val env get() = HudhudRolesEnv(now, viewer = false)

    @Test
    fun aThresholdCountIsHeadedWithItsFigureAndCountsPeople() = runBlocking {
        val dao = DesktopDatabase.open(dir.resolve("t.db")).also { books += it }.ledgerDao()
        val big = dao.insertParty(Party(name = "Hamid Rafi", phone = "0300 0000001", createdAt = now))
        val small = dao.insertParty(Party(name = "Sajid Nawaz", phone = "0300 0000002", createdAt = now))
        dao.insertEntryWithItems(LedgerEntry(partyId = big, amount = 15_000.0, isGiven = true, entryNumber = "", timestamp = now - 1000), emptyList())
        dao.insertEntryWithItems(LedgerEntry(partyId = small, amount = 4_000.0, isGiven = true, entryNumber = "", timestamp = now - 1000), emptyList())
        val card = AnswerFacts.tally(env, dao, VoiceQuestion.Tally(VoiceQuestion.TallyOf.CUSTOMERS_TO_GET, 10_000.0, true), emptyList(),
            dao.partiesWithBalanceOnce())
        assertEquals(env.getString(W.hudhud_tally_over, AnswerBook.money(10_000.0)), card.label)
        assertEquals("only Hamid owes over 10,000: one person, not rupees", "1", card.figure)
    }
}
