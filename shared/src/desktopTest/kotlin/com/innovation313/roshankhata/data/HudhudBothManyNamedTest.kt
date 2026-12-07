// BC-795 (7 Dec 2026). NOT COMPILED OR RUN where it was written (Room and the desktop words need Gradle): CI's :shared:desktopTest is
// its first run. Every API it calls, read in the sources first, and the test its setup is copied from (HudhudLoyaltyManyNamedTest):
//   AnswerBook.answer(context, dao, ask, parties): AnswerCard; Hudhud.Ask.Both(first, second), Hudhud.Ask.Parties(ids),
//   Hudhud.Ask.Person(ids, Hudhud.Facet.PHONE), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY) — the asks HudhudBothChoiceTest
//   reads "Asghar Ali ka balance aur aaj ki sale" (and its Urdu and Hindi) as; HudhudRolesEnv(clock, viewer) (desktopTest);
//   Access.resetForTest (the owner: REPORTS); DesktopDatabase.open(file); KhataDao.insertParty / partiesWithBalanceOnce
package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone

/**
 * "Asghar Ali ka balance aur aaj ki sale" with seven customers of that name (the review of 85cd8d2): the card of two questions cut
 * both halves' rows to five, so the choice of the seven offered five and two could not be reached (BC-754's class). Every man of the
 * choice is a row now, in either half, whatever the other half is. Invented names only.
 */
class HudhudBothManyNamedTest {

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
        dir = Files.createTempDirectory("rk-both-many").toFile()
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
    fun everyManOfTheChoiceIsARowOfTheTwoQuestionCard() = runBlocking {
        val db = DesktopDatabase.open(dir.resolve("both.db")).also { books += it }
        val dao = db.khataDao()
        val places = listOf("Kallay", "Totte", "Dhoonga", "Pheeru", "Jhimbo", "Saddo", "Bharang")
        val ids = places.map { p -> dao.insertParty(Party(name = "Asghar Ali $p", phone = "", createdAt = now - 60_000L)) }
        val env = HudhudRolesEnv(now, viewer = false)
        val parties = dao.partiesWithBalanceOnce()
        val sale = Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        for (who in listOf<Hudhud.Ask>(Hudhud.Ask.Parties(ids), Hudhud.Ask.Person(ids, Hudhud.Facet.PHONE))) {
            for (ask in listOf(Hudhud.Ask.Both(who, sale), Hudhud.Ask.Both(sale, who))) {
                val card = AnswerBook.answer(env, dao, ask, parties)
                assertEquals("$ask", ids.toSet(), card.rows.map { it.partyId }.filter { it in ids }.toSet())
                assertTrue("$ask is still a choice", card.choice)
            }
        }
    }
}
