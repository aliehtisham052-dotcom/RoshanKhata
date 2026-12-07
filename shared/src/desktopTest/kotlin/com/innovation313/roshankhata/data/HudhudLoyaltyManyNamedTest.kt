// BC-756 (7 Dec 2026). NOT COMPILED OR RUN where it was written (Room and the desktop words need Gradle): CI's :shared:desktopTest is
// its first run. Every API it calls, read in the sources first, and the test its setup is copied from (HudhudPartyBalanceGateTest):
//   AnswerBook.answer(context, dao, ask, parties): AnswerCard; Hudhud.Ask.Counter(facet, window, ids) -> AnswerCounterFacts.loyalty
//   HudhudRolesEnv(clock, viewer) (desktopTest); Access.resetForTest (the owner: REPORTS)
//   DesktopDatabase.open(file); KhataDatabase.khataDao(); KhataDao.insertParty / partiesWithBalanceOnce; Party(name, phone, createdAt)
package com.innovation313.roshankhata.data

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
 * "Asghar Ali ke points" with seven customers of that name (the owner's phone, 7 Dec 2026: same-name customers out of reach): the
 * loyalty card of several named customers listed the first five only (`ids.take(TOP)`), the other two unreachable. Every named
 * customer is a row now, in the order the name search gave (the card scrolls on both platforms). Invented names only.
 */
class HudhudLoyaltyManyNamedTest {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private val books = ArrayList<KhataDatabase>()
    private var now = 0L

    @Before
    fun open() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-many-loyalty").toFile()
        now = DayMath.startOfDay(System.currentTimeMillis()) + 12 * 60 * 60_000L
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

    @Test
    fun everyNamedCustomerIsARowOfTheLoyaltyCard() = runBlocking {
        val db = DesktopDatabase.open(dir.resolve("loyalty.db")).also { books += it }
        val dao = db.khataDao()
        val places = listOf("Kallay", "Totte", "Dhoonga", "Pheeru", "Jhimbo", "Saddo", "Bharang")
        val ids = places.map { p -> dao.insertParty(Party(name = "Asghar Ali $p", phone = "", createdAt = now - 60_000L)) }
        val env = HudhudRolesEnv(now, viewer = false)
        val card = AnswerBook.answer(env, dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, null, ids), dao.partiesWithBalanceOnce())
        assertEquals(ids, card.rows.map { it.partyId })
    }
}
