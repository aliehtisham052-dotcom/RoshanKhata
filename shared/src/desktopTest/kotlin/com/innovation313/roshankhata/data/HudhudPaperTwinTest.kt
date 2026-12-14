// BC-876 (9 Dec 2026). NOT COMPILED OR RUN where it was written (Room and the desktop words need Gradle): CI's :shared:desktopTest
// is its first run. Every API this file calls was read in the sources first, and the setup is HudhudCashierChoiceGateTest's, line
// for line (UTC, Locale.US, Currency.symbol, Access.resetForTest, a temporary book, HudhudRolesEnv, the cashier/owner sign-ins).
//   AnswerBook.answer(context, dao, ask, parties); AnswerCard(choice, rows); AnswerCard.Row(partyId, ask)
//   AnswerFacts.paper (the newest bill, order or invoice of the named; a choice first when the name named several, BC-876)
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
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
 * BC-876: "Twin Ali Raza ki last invoice" with two customers of that name showed the newest invoice of either, with its item rates, as
 * if it were the one man's; the last bill and the last order of a name two suppliers share did the same. Now a paper asked of several
 * people is a choice first: one row each, every row asking the same paper of that one man, and (BC-815) no balance on the rows for a
 * cashier. On the code before, the card was the newest paper's ("choice" false), so the first test fails there. Invented names only.
 */
class HudhudPaperTwinTest {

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
        dir = Files.createTempDirectory("rk-bc876-twin").toFile()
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

    private companion object {
        const val DAY = 24 * 60 * 60_000L
        const val FIRST = 4637.0
        const val SECOND = 3859.0
    }

    private fun book(name: String): KhataDatabase = DesktopDatabase.open(dir.resolve("$name.db")).also { books += it }

    private suspend fun twins(dao: KhataDao, customers: Boolean): List<Long> {
        val a = dao.insertParty(Party(name = "Twin Ali Raza", phone = "0300 0000005", isCustomer = customers, createdAt = now - 90 * DAY))
        val b = dao.insertParty(Party(name = "Twin Ali Raza", phone = "0300 0000006", isCustomer = customers, createdAt = now - 80 * DAY))
        dao.insertEntryWithItems(LedgerEntry(partyId = a, amount = FIRST, isGiven = true, entryNumber = "", timestamp = now - 60_000L), emptyList())
        dao.insertEntryWithItems(LedgerEntry(partyId = b, amount = SECOND, isGiven = true, entryNumber = "", timestamp = now - 90_000L), emptyList())
        return listOf(a, b)
    }

    private suspend fun ask(env: AnswerEnv, dao: KhataDao, a: Hudhud.Ask): AnswerCard = AnswerBook.answer(env, dao, a, dao.partiesWithBalanceOnce())

    @Test
    fun aPaperOfANameTwoShareIsAChoiceWhoseRowsAskThatPaperOfEach() = runBlocking {
        for ((kind, customers) in listOf(Hudhud.PaperOf.INVOICE to true, Hudhud.PaperOf.BILL to false, Hudhud.PaperOf.ORDER to false)) {
            val db = book("twin-$kind")
            val dao = db.khataDao()
            val ids = twins(dao, customers)
            val env = HudhudRolesEnv(now, viewer = false)
            Access.resetForTest()
            val card = ask(env, dao, Hudhud.Ask.Paper(kind, ids))
            assertTrue("$kind: a choice first, never the newest paper of either", card.choice)
            assertEquals("$kind: one row each", ids.toSet(), card.rows.map { it.partyId }.toSet())
            for (r in card.rows) assertEquals("$kind: the row asks the same paper of him", Hudhud.Ask.Paper(kind, listOf(r.partyId)), r.ask)
        }
    }

    /**
     * BC-877 (14 Dec 2026; written in the sandbox with no Gradle, so CI's :shared:desktopTest is its first run): after the choice,
     * the last invoice of ONE of two same-name customers is told only when its printed phone is his. The other man's newer invoice
     * is never his; an invoice with no phone cannot be told, and the card says so instead of showing it.
     */
    @Test
    fun theLastInvoiceOfOneOfTwoSameNameCustomersIsHisByThePhoneOrNone() = runBlocking {
        val db = book("bc877")
        val dao = db.khataDao()
        val (a, b) = twins(dao, customers = true)
        val env = HudhudRolesEnv(now, viewer = false)
        Access.resetForTest()
        dao.insertInvoice(Invoice(invoiceNumber = "INV-877-A", customerName = "Twin Ali Raza", customerPhone = "0300-0000005", invoiceDate = now - 5 * DAY))
        dao.insertInvoice(Invoice(invoiceNumber = "INV-877-B", customerName = "Twin Ali Raza", customerPhone = "+92 300 0000006", invoiceDate = now - 1 * DAY))
        val his = ask(env, dao, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, listOf(a)))
        assertEquals("his own invoice, not the other man's newer one", "INV-877-A", his.figure?.filter { it.isLetterOrDigit() || it == '-' })
        val other = ask(env, dao, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, listOf(b)))
        assertEquals("INV-877-B", other.figure?.filter { it.isLetterOrDigit() || it == '-' })

        val db2 = book("bc877-nophone")
        val dao2 = db2.khataDao()
        val (c) = twins(dao2, customers = true)
        dao2.insertInvoice(Invoice(invoiceNumber = "INV-877-X", customerName = "Twin Ali Raza", customerPhone = null, invoiceDate = now - DAY))
        val unsure = ask(env, dao2, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, listOf(c)))
        assertTrue("an invoice no phone tells apart is not shown as his", unsure.figure == null && unsure.lines.none { it.contains("INV-877-X") })
        assertTrue("the card says why", unsure.lines.contains(env.getString(W.hudhud_invoice_name_shared)))
    }

    @Test
    fun theChoiceShowsACashierNeitherBalance() = runBlocking {
        val db = book("cashier")
        val dao = db.khataDao()
        val ids = twins(dao, customers = true)
        val env = HudhudRolesEnv(now, viewer = false)
        Access.resetForTest()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 42, name = "Twin Test Cashier", monthlySalary = 1.0, role = Role.CASHIER))
        val card = ask(env, dao, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, ids))
        val text = listOfNotNull(card.label, card.figure) + card.lines + card.rows.flatMap { listOfNotNull(it.name, it.figure, it.sub) }
        for (v in listOf(FIRST, SECOND)) {
            assertTrue("a cashier's choice row told $v (BC-815)", text.none { it.contains(AnswerBook.money(v)) || it.contains("4,637") || it.contains("3,859") })
        }
    }
}
