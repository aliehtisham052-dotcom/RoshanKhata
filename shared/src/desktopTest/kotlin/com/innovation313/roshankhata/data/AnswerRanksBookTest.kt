package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone

/**
 * Round 4's cards over a real book (4 Dec 2026, BC-663..BC-669; docs/answers-round4-04dec2026.md): the D57/D59 rankings and the
 * D61 counts read the right rows, name their days, never add units, and a cashier (D46) is told only that the owner may see them —
 * the customers' sale figures and how many owe are the shop's. The goods' counts stay open, as the Products page is.
 *
 * Invented names only (lesson 80). NOT RUN where it was written (no Gradle, no Room here): CI's `:shared:desktopTest` is its first
 * run; a failure names the card, read the answer code before blaming the test.
 */
class AnswerRanksBookTest {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private val books = ArrayList<KhataDatabase>()

    @Before
    fun open() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-ranks").toFile()
    }

    @After
    fun close() {
        Access.resetForTest()
        books.forEach { it.close() }
        dir.deleteRecursively()
        TimeZone.setDefault(keptZone)
        Locale.setDefault(keptLocale)
        Currency.symbol = keptSign
    }

    private companion object {
        const val HOUR = 60 * 60_000L
        const val DAY = 24 * HOUR
    }

    /** Midday, so "today" is never an hour from its edge. */
    private val now: Long = DayMath.startOfDay(System.currentTimeMillis()) + 12 * HOUR
    private val env get() = HudhudRolesEnv(now, viewer = false)

    private class Ids(val ali: Long, val bashir: Long, val kamran: Long, val sulphur: Long, val urea: Long)

    private fun product(name: String, unit: String, company: String?, category: String?) =
        Product(name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), defaultUnit = unit,
            company = company, category = category)

    /** Ali owes from 60 days ago and paid nothing since (D49) and buys most today; Bashir buys second; Kamran is settled. */
    private suspend fun seed(dao: KhataDao): Ids {
        val ali = dao.insertParty(Party(name = "Ali Raza", phone = "0300 0000001", createdAt = now - 90 * DAY))
        val bashir = dao.insertParty(Party(name = "Bashir Ahmad", phone = "0300 0000002", createdAt = now - 90 * DAY))
        val kamran = dao.insertParty(Party(name = "Kamran Traders", phone = "0300 0000003", createdAt = now - 90 * DAY))
        dao.insertParty(Party(name = "Nasir Traders", phone = "0300 0000004", isCustomer = false, createdAt = now - 90 * DAY))
        val sulphur = dao.insertProduct(product("Sulphur", "bag", "Engro", "Pesticide"))
        val urea = dao.insertProduct(product("Urea", "bag", null, "Fertilizer"))
        dao.insertProduct(product("Mystery", "pcs", null, null))
        fun e(p: Long, amount: Double, given: Boolean, at: Long) = LedgerEntry(partyId = p, amount = amount, isGiven = given, entryNumber = "", timestamp = at)
        fun line(product: Long, name: String, qty: Double, unit: String, rate: Double) =
            EntryItem(entryId = 0, itemName = name, quantity = qty, unit = unit, rate = rate, productId = product)
        dao.insertEntryWithItems(e(ali, 5_000.0, true, now - 60 * DAY), emptyList())
        dao.insertEntryWithItems(e(ali, 9_000.0, true, now - HOUR), listOf(line(sulphur, "Sulphur", 3.0, "bag", 3_000.0)))
        dao.insertEntryWithItems(e(bashir, 4_000.0, true, now - 2 * HOUR), listOf(line(sulphur, "Sulphur", 4.0, "bag", 1_000.0)))
        dao.insertEntryWithItems(e(bashir, 900.0, true, now - 3 * HOUR), listOf(line(sulphur, "Sulphur", 50.0, "kg", 18.0)))
        dao.insertEntryWithItems(e(kamran, 1_000.0, true, now - 20 * DAY), emptyList())
        dao.insertEntryWithItems(e(kamran, 1_000.0, false, now - 10 * DAY), emptyList())
        return Ids(ali, bashir, kamran, sulphur, urea)
    }

    private fun book(name: String): KhataDatabase = DesktopDatabase.open(dir.resolve("$name.db")).also { books += it }

    @Test
    fun theOwnerIsToldTheRankingsWithTheirFiguresAndDays() = runBlocking {
        val dao = book("owner").ledgerDao()
        val ids = seed(dao)
        val parties = dao.partiesWithBalanceOnce()
        val today = VoiceQuestion.Window.TODAY
        val biggest = AnswerFacts.rank(env, dao, VoiceQuestion.Rank(VoiceQuestion.RankBy.BIGGEST_BUYER, window = today), emptyList(), parties)
        assertEquals(listOf(ids.ali, ids.bashir), biggest.rows.map { it.partyId })
        assertTrue("the days are named: ${biggest.lines}", biggest.lines.isNotEmpty())
        // D57: Ali owes from 60 days ago with no payment in 30: left out of the best, said as such.
        val best = AnswerFacts.rank(env, dao, VoiceQuestion.Rank(VoiceQuestion.RankBy.BEST, window = today), emptyList(), parties)
        assertEquals(listOf(ids.bashir), best.rows.map { it.partyId })
        assertTrue(best.lines.any { it == env.getString(W.hudhud_rank_best_note, 1) })
        // D59: one item by its own unit, the kilos never added to the bags.
        val item = AnswerFacts.rank(env, dao, VoiceQuestion.Rank(VoiceQuestion.RankBy.ONE_ITEM, window = today), listOf(ids.sulphur), parties)
        assertEquals(listOf(ids.bashir, ids.ali), item.rows.map { it.partyId })
        assertTrue("other units said apart: ${item.lines}", item.lines.any { it.contains("kg") || it.contains(UnitWords.label("kg")) })
        // Who pays quickest: Kamran paid his one credit back in 10 days, too few to tell (3 needed).
        val quick = AnswerFacts.rank(env, dao, VoiceQuestion.Rank(VoiceQuestion.RankBy.QUICKEST_PAYER), emptyList(), parties)
        assertTrue(quick.rows.isEmpty())
        assertTrue(quick.lines.contains(env.getString(W.hudhud_rank_quick_few, HudhudRanks.MIN_PAID_BACK)))
    }

    @Test
    fun theCountsAreCountsOfTheirOwnKind() = runBlocking {
        val dao = book("counts").ledgerDao()
        seed(dao)
        val parties = dao.partiesWithBalanceOnce()
        val toGet = AnswerFacts.tally(env, dao, VoiceQuestion.Tally(VoiceQuestion.TallyOf.CUSTOMERS_TO_GET), emptyList(), parties)
        assertEquals("Ali and Bashir owe; the supplier is not a customer", "2", toGet.figure)
        assertFalse("a count is no money", toGet.money)
        val zero = AnswerFacts.tally(env, dao, VoiceQuestion.Tally(VoiceQuestion.TallyOf.CUSTOMERS_ZERO), emptyList(), parties)
        assertEquals("1", zero.figure)
        val pest = AnswerFacts.tally(env, dao, VoiceQuestion.Tally(VoiceQuestion.TallyOf.PESTICIDES), emptyList(), parties)
        assertEquals("1", pest.figure)
        assertTrue(pest.lines.any { it.startsWith(env.getString(W.hudhud_tally_no_category)) })
    }

    @Test
    fun aCashierIsToldOnlyThatTheOwnerSeesRankingsAndOwingCounts() = runBlocking {
        val dao = book("cashier").ledgerDao()
        val ids = seed(dao)
        val parties = dao.partiesWithBalanceOnce()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 2, name = "Hamid Khan", monthlySalary = 1.0, role = Role.CASHIER))
        val refused = env.getString(W.hudhud_owner_only)
        for (by in VoiceQuestion.RankBy.values()) {
            val goods = if (by == VoiceQuestion.RankBy.ONE_ITEM) listOf(ids.sulphur) else emptyList()
            val card = AnswerFacts.rank(env, dao, VoiceQuestion.Rank(by), goods, parties)
            assertTrue("$by: ${card.lines}", card.lines == listOf(refused))
            assertTrue("$by: no rows to a cashier", card.rows.isEmpty())
            assertNull("$by: no figure to a cashier", card.figure)
        }
        for (of in listOf(VoiceQuestion.TallyOf.CUSTOMERS_TO_GET, VoiceQuestion.TallyOf.CUSTOMERS_ZERO)) {
            val card = AnswerFacts.tally(env, dao, VoiceQuestion.Tally(of), emptyList(), parties)
            assertEquals("$of", listOf(refused), card.lines)
            assertNull("$of", card.figure)
        }
        // The customers' count stays, how many owe is held back (D46).
        val count = AnswerFacts.count(env, dao, Hudhud.Thing.CUSTOMERS, null, parties)
        assertEquals("3", count.figure)
        assertTrue(count.lines.isEmpty())
        // The goods' counts are the Products page's, open to all.
        val pest = AnswerFacts.tally(env, dao, VoiceQuestion.Tally(VoiceQuestion.TallyOf.PESTICIDES), emptyList(), parties)
        assertEquals("1", pest.figure)
    }

    @Test
    fun aCashierAskingThroughTheDoorIsRefusedEveryRankingAndOwingCount() = runBlocking {
        val dao = book("door").ledgerDao()
        val ids = seed(dao)
        val parties = dao.partiesWithBalanceOnce()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 2, name = "Hamid Khan", monthlySalary = 1.0, role = Role.CASHIER))
        val refused = env.getString(W.hudhud_owner_only)
        for (by in VoiceQuestion.RankBy.values()) {
            val ask = Hudhud.Ask.Rank(VoiceQuestion.Rank(by), if (by == VoiceQuestion.RankBy.ONE_ITEM) listOf(ids.sulphur) else emptyList())
            assertEquals("$by", listOf(refused), AnswerBook.answer(env, dao, ask, parties).lines)
        }
        for (of in listOf(VoiceQuestion.TallyOf.CUSTOMERS_TO_GET, VoiceQuestion.TallyOf.CUSTOMERS_ZERO))
            assertEquals("$of", listOf(refused), AnswerBook.answer(env, dao, Hudhud.Ask.Tally(VoiceQuestion.Tally(of)), parties).lines)
    }
}
