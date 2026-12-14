// 2 Dec 2026 (D44.1, BC-588). Every API this file calls, read in the sources first:
//   Hudhud.understand(heard, names, topics, language, goods): Ask                     Hudhud.kt (understand)
//   Hudhud.Ask.DidYouMean(options, unsure) / Entry(amount, isGiven, ids, nameWords, day); Hudhud.Unsure.SIDE
//   AnswerBook.answer(env, dao, ask, parties): AnswerCard (suspend)                     AnswerBook.kt (answer, unsure, entrySide, entry)
//   AnswerBook.chipsFor(env, heard, ask, options, guessed, names, products, topics, language)   AnswerBook.kt
//   AnswerCard.label / lines / options / optionLabels / openParty / openWith / rows; OpenWith.EntryForm(amount, isGiven, time)
//   AnswerEnv.getString(name, args) ; W.hudhud_ask_entry_side, W.i_gave, W.i_got, W.viewer_refused
//   HudhudRolesEnv(clock, viewer, locale) (desktopTest) ; DesktopDatabase.open(file) ; KhataDao.insertParty / partiesWithBalanceOnce
//   Access.resetForTest() ; Currency.symbol / Currency.DEFAULT ; Format.moneyLtr
// Room is needed (DesktopDatabase), so this runs under Gradle (:shared:desktopTest), not the shared harness.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone

/**
 * D44.1 on the card: a name and an amount with no way said ("Ali Raza 500") is asked "500 — diye ya liye?" with the khata's two ways
 * as chips ("Main Ne Diya" / "Main Ne Liya"), the man named under the question, nothing drafted before a tap; each chip, tapped,
 * opens his entry form filled in on that way with the same amount (two men of one name: which man is asked next, BC-930). A
 * helper's read-only copy is told it cannot write and offered no chip. Nothing is written to the book by any of it.
 *
 * Invented names only (lesson 80).
 */
class HudhudEntrySideCardTest {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private val books = ArrayList<KhataDatabase>()
    private val now = DayMath.startOfDay(System.currentTimeMillis()) + 12 * 60 * 60_000L

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    @Before
    fun open() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-entry-side").toFile()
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

    private class Shop(val dao: KhataDao, val raza: Long, val khan: Long, val names: List<Hudhud.Name>)

    private suspend fun shop(): Shop {
        val db = DesktopDatabase.open(dir.resolve("side.db")).also { books += it }
        val dao = db.khataDao()
        val raza = dao.insertParty(Party(name = "Ali Raza", createdAt = now - 90L * 24 * 60 * 60_000L))
        val khan = dao.insertParty(Party(name = "Ali Khan", createdAt = now - 90L * 24 * 60 * 60_000L))
        return Shop(dao, raza, khan, listOf(Hudhud.Name(raza, "Ali Raza"), Hudhud.Name(khan, "Ali Khan")))
    }

    private fun read(s: String, shop: Shop): Hudhud.Ask = Hudhud.understand(s, shop.names, emptyList(), "ur-Latn")

    @Test
    fun `the side question shows its own words, the man, and the two ways as chips, drafting nothing`() = runBlocking {
        val shop = shop()
        val env = HudhudRolesEnv(now, viewer = false)
        val ask = read("Ali Raza 500", shop)
        assertTrue("asked, not drafted: $ask", ask is Hudhud.Ask.DidYouMean && ask.unsure == Hudhud.Unsure.SIDE)
        val parties = shop.dao.partiesWithBalanceOnce()
        val card = AnswerBook.answer(env, shop.dao, ask, parties)
        assertEquals(env.getString(W.hudhud_ask_entry_side, Format.moneyLtr(500.0)), card.label)
        assertEquals(listOf("Ali Raza"), card.lines)
        assertEquals(2, card.options.size)
        assertEquals(listOf(env.getString(W.i_gave), env.getString(W.i_got)), card.options.map { card.optionLabels[it] })
        // Nothing to write yet: no form, no party opened, no rows with an amount.
        assertNull(card.openWith)
        assertNull(card.openParty)
        assertTrue(card.rows.none { it.amount != null })
        // The chips under the card are the two ways, first, as the panel and the sheet build them.
        val chips = AnswerBook.chipsFor(env, "Ali Raza 500", ask, card.options, card.tookAs != null, shop.names, emptyList(), emptyList(), "ur-Latn")
        assertEquals(card.options, chips.take(2))
        // The book is as it was.
        assertTrue(shop.dao.partiesWithBalanceOnce().all { it.balance == 0.0 })
    }

    @Test
    fun `each chip drafts its own way with the same amount on the same man`() = runBlocking {
        val shop = shop()
        val env = HudhudRolesEnv(now, viewer = false)
        val parties = shop.dao.partiesWithBalanceOnce()
        val card = AnswerBook.answer(env, shop.dao, read("Ali Raza 500", shop), parties)
        val ways = card.options.map { chip ->
            val tapped = AnswerBook.answer(env, shop.dao, chip, parties)
            assertEquals(shop.raza, tapped.openParty)
            val form = tapped.openWith as OpenWith.EntryForm
            assertEquals(500.0, form.amount, 0.0)
            form.isGiven
        }
        assertEquals(listOf(true, false), ways)
        assertTrue(shop.dao.partiesWithBalanceOnce().all { it.balance == 0.0 })
    }

    @Test
    fun `two men of one name - each chip asks which man, and only the man tapped gets the entry`() = runBlocking {
        // BC-930 (the owner's decision of 12 Dec 2026; until 14 Dec each chip opened a picker with the amount on every row): the way
        // is asked first, then which man, nothing pre-filled; the man tapped gets the entry on that way with the same amount.
        val shop = shop()
        val env = HudhudRolesEnv(now, viewer = false)
        val parties = shop.dao.partiesWithBalanceOnce()
        val card = AnswerBook.answer(env, shop.dao, read("Ali 500", shop), parties)
        assertEquals(emptyList<String>(), card.lines)
        assertEquals(2, card.options.size)
        for ((chip, given) in card.options.zip(listOf(true, false))) {
            val tapped = AnswerBook.answer(env, shop.dao, chip, parties)
            assertTrue("a choice of the men", tapped.choice)
            assertTrue("nothing pre-filled before the man is chosen", tapped.rows.none { it.amount != null })
            assertNull(tapped.openWith)
            assertEquals(setOf(shop.raza, shop.khan), tapped.rows.map { it.partyId }.toSet())
            for (r in tapped.rows) {
                val e = r.ask as Hudhud.Ask.Entry
                assertEquals(listOf(r.partyId), e.ids)
                assertEquals(given, e.isGiven)
                assertEquals(500.0, e.amount, 0.0)
                val drafted = AnswerBook.answer(env, shop.dao, e, parties)
                assertEquals(r.partyId, drafted.openParty)
                val form = drafted.openWith as OpenWith.EntryForm
                assertEquals(500.0, form.amount, 0.0)
                assertEquals(given, form.isGiven)
            }
        }
        assertTrue(shop.dao.partiesWithBalanceOnce().all { it.balance == 0.0 })
    }

    @Test
    fun `a read-only copy is told it cannot write and offered no chip`() = runBlocking {
        val shop = shop()
        val env = HudhudRolesEnv(now, viewer = true)
        val card = AnswerBook.answer(env, shop.dao, read("Ali Raza 500", shop), shop.dao.partiesWithBalanceOnce())
        assertEquals(listOf(env.getString(W.viewer_refused)), card.lines)
        assertTrue(card.options.isEmpty())
        assertNull(card.openWith)
    }

    @Test
    fun `the figure side question keeps its own words and chips`() = runBlocking {
        val shop = shop()
        val env = HudhudRolesEnv(now, viewer = false)
        val card = AnswerBook.answer(env, shop.dao, read("kitna qarz baqi hai", shop), shop.dao.partiesWithBalanceOnce())
        assertEquals(env.getString(W.hudhud_ask_side), card.label)
        assertEquals(listOf(env.getString(W.i_have_to_get), env.getString(W.i_have_to_give)), card.options.map { card.optionLabels[it] })
    }
}
