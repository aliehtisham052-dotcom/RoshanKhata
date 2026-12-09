// BC-479 (9 Dec 2026). NOT COMPILED OR RUN where it was written (Room and the desktop words need Gradle): CI's :shared:desktopTest
// is its first run. Every API this file calls was read in the sources first, and the setup is HudhudPartyBalanceGateTest's, line
// for line (UTC, Locale.US, Currency.symbol, Access.resetForTest, a temporary book, HudhudRolesEnv, the cashier/owner sign-ins).
//   AnswerBook.answer(context, dao, ask, parties); AnswerBook.money(v); AnswerCard(label, figure, lines, rows, spoken, choice)
//   AnswerBook.pick (the choice card; its rows carry a balance only with REPORTS since aeb0fae, BC-815)
//   AnswerFacts.person (one man's fact; his own balance by D46, a supplier's only with REPORTS: BC-828, BC-864)
//   Hudhud.Ask.Parties / Person / Moved / Took / OnDays / Limit / Advise / Remove / Entry / WhenPays / Cheque / Paper / Counter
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
import kotlin.math.abs

/**
 * D46(1) (the owner, 2 Dec 2026, O3): a cashier sees only the balance of the customer he asked about — never the shop's totals,
 * and never the balance of a customer he did not ask about. The register's BC-479 said the choice card of a first name two people
 * share showed a cashier every candidate's balance, "even when he asked for a phone number". This class holds the whole class, for
 * every ask that carries the ids a name was read as (not only Parties and Person, which HudhudPartyBalanceGateTest holds):
 *
 *  (a) one customer named, balance asked: the cashier is told that customer's balance (D46 allows it) and no other man's figure;
 *  (b) a first name two customers and a supplier share: whatever was asked (balance, phone, last entry, what he paid or took, his
 *      limit, his pace, an entry to draft, a delete), no card carries any of the three balances — not as the figure, in a line, in
 *      a row's figure or under it, in the heading, or in the words said aloud;
 *  (c) one customer named and something else than his balance asked (phone, the day he started, his private note): none of his
 *      amounts is on the card; and one supplier named, any fact: never the shop's payable to him.
 *
 * The control: the owner's choice card shows each candidate's balance (the markers are real, so a card without them proves the
 * gate and not a typo). On the code before aeb0fae the choice card's rows carried `money(abs(balance))` for everyone, so (b) fails
 * there. Invented names and figures only (lesson 80): the balances 7,345, 2,961 and 5,813 are chosen to collide with no date,
 * phone or entry number of the seed.
 */
class HudhudCashierChoiceGateTest {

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
        dir = Files.createTempDirectory("rk-bc479-gate").toFile()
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
        const val KHAN = 7345.0
        const val RAZA = 2961.0
        const val TRADERS = 5813.0
    }

    private class Ids(val khan: Long, val raza: Long, val traders: Long, val seed: Long) {
        val all get() = listOf(khan, raza, traders)
    }

    private fun book(name: String): KhataDatabase = DesktopDatabase.open(dir.resolve("$name.db")).also { books += it }

    /**
     * Three people one first name names: a customer who owes the shop, a customer the shop owes, and a supplier the shop owes
     * (his goods came on the book as "I got"). One product, so "when did Bilal take the seed" has something to ask of.
     */
    private suspend fun seed(dao: KhataDao): Ids {
        val khan = dao.insertParty(Party(name = "Choice Bilal Khan", phone = "0300 0000002", createdAt = now - 90 * DAY))
        val raza = dao.insertParty(Party(name = "Choice Bilal Raza", phone = "0300 0000003", createdAt = now - 90 * DAY))
        val traders = dao.insertParty(Party(name = "Choice Bilal Traders", phone = "0300 0000004", isCustomer = false, createdAt = now - 90 * DAY))
        dao.insertEntryWithItems(LedgerEntry(partyId = khan, amount = KHAN, isGiven = true, entryNumber = "", timestamp = now - 60_000L), emptyList())
        dao.insertEntryWithItems(
            LedgerEntry(partyId = raza, amount = RAZA, isGiven = false, entryNumber = "", timestamp = now - 90_000L, paymentMethod = PaymentMethod.CASH),
            emptyList()
        )
        dao.insertEntryWithItems(LedgerEntry(partyId = traders, amount = TRADERS, isGiven = false, entryNumber = "", timestamp = now - 120_000L), emptyList())
        val seed = dao.insertProduct(
            Product(
                name = "Choice Test Seed", nameKey = ProductName.key("Choice Test Seed"), normalisedName = ProductName.normalised("Choice Test Seed"),
                defaultUnit = "bag", salePrice = 100.0, costPrice = 60.0, lowStockLevel = 1.0, createdAt = now - 90 * DAY
            )
        )
        return Ids(khan, raza, traders, seed)
    }

    private fun owner() = Access.resetForTest()

    private fun cashier() {
        Access.resetForTest()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 41, name = "Choice Test Cashier", monthlySalary = 1.0, role = Role.CASHIER))
    }

    private suspend fun ask(env: AnswerEnv, dao: KhataDao, a: Hudhud.Ask): AnswerCard = AnswerBook.answer(env, dao, a, dao.partiesWithBalanceOnce())

    /** Every way [v] can be written on a card: the card's own money words, and the figure with and without its grouping. */
    private fun marks(v: Double): List<String> {
        val whole = abs(v).toLong()
        return listOf(AnswerBook.money(abs(v)), String.format(Locale.US, "%,d", whole), whole.toString())
    }

    /** Everything the card shows or says, as text. */
    private fun textOf(env: AnswerEnv, card: AnswerCard): List<String> =
        listOfNotNull(card.label, card.figure, card.spoken?.invoke(env)) + card.lines +
            card.rows.flatMap { listOfNotNull(it.name, it.figure, it.sub) }

    /** The [values] [card] shows or says, by the first mark that betrays each; empty when it shows none. */
    private fun leaked(env: AnswerEnv, card: AnswerCard, values: List<Double>): List<String> {
        val text = textOf(env, card)
        return values.mapNotNull { v -> marks(v).firstOrNull { m -> text.any { it.contains(m) } }?.let { "$v as '$it'" } }
    }

    /** Every ask that carries the ids a spoken name was read as, with [ids] as those ids. */
    private fun asksOf(ids: List<Long>, product: Long): List<Hudhud.Ask> =
        listOf<Hudhud.Ask>(Hudhud.Ask.Parties(ids)) +
            Hudhud.Facet.values().map { Hudhud.Ask.Person(ids, it) } +
            listOf(
                Hudhud.Ask.Moved(ids, VoiceQuestion.Window.ALL_TIME, true),
                Hudhud.Ask.Moved(ids, VoiceQuestion.Window.ALL_TIME, false),
                Hudhud.Ask.OnDays(Hudhud.DatedOf.PAID, VoiceQuestion.Dated(daysBack = 0), ids),
                Hudhud.Ask.OnDays(Hudhud.DatedOf.TOOK, VoiceQuestion.Dated(daysBack = 0), ids),
                Hudhud.Ask.Took(ids, listOf(product)),
                Hudhud.Ask.WhenPays(ids),
                Hudhud.Ask.Advise(Hudhud.AdviseOf.MORE_CREDIT, ids),
                Hudhud.Ask.Cheque(Hudhud.ChequeAsk.KIND, ids),
                Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, ids),
                Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, null, ids),
                Hudhud.Ask.Remove(ids),
                Hudhud.Ask.Entry(500.0, true, ids, listOf("bilal")),
                Hudhud.Ask.Entry(500.0, false, ids, listOf("bilal"))
            ) +
            Hudhud.LimitAsk.values().map { Hudhud.Ask.Limit(it, ids) }

    @Test
    fun aChoiceOfAFirstNameShowsACashierNoCandidatesBalanceWhateverHeAsked() = runBlocking {
        // (b): the choice card, and every other card an ask of several ids makes, for every fact he could have asked.
        val db = book("choice")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        cashier()
        val bad = ArrayList<String>()
        for (a in asksOf(ids.all, ids.seed)) {
            val card = ask(env, dao, a)
            leaked(env, card, listOf(KHAN, RAZA, TRADERS)).forEach { bad += "$a: $it" }
        }
        assertEquals("a card of several people told a cashier a balance he did not ask for (D46, BC-479)", emptyList<String>(), bad)
    }

    @Test
    fun theOwnersChoiceCardStillShowsEachBalance() = runBlocking {
        // The control: the same choice to the owner shows every candidate's balance, so the markers above are real ones.
        val db = book("owner")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        owner()
        for (a in listOf(Hudhud.Ask.Parties(ids.all), Hudhud.Ask.Person(ids.all, Hudhud.Facet.PHONE))) {
            val card = ask(env, dao, a)
            assertTrue("$a: a choice card", card.choice)
            assertEquals("$a: one row each", ids.all.toSet(), card.rows.map { it.partyId }.toSet())
            assertEquals("$a: the owner sees every balance", emptyList<Double>(),
                listOf(KHAN, RAZA, TRADERS).filter { v -> leaked(env, card, listOf(v)).isEmpty() })
        }
    }

    @Test
    fun oneCustomerNamedTellsTheCashierHisBalanceAndNobodyElses() = runBlocking {
        // (a): D46 — the asked customer's balance is told (needed to collect); the other two are on no card about him.
        val db = book("one")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        cashier()
        val balance = ask(env, dao, Hudhud.Ask.Parties(listOf(ids.khan)))
        assertEquals("the asked customer's balance (D46)", AnswerBook.money(KHAN), balance.figure)
        val bad = ArrayList<String>()
        for (a in asksOf(listOf(ids.khan), ids.seed)) {
            leaked(env, ask(env, dao, a), listOf(RAZA, TRADERS)).forEach { bad += "$a: $it" }
        }
        assertEquals("a card about one customer told the cashier another man's balance", emptyList<String>(), bad)
    }

    @Test
    fun oneCustomerAskedSomethingElseCarriesNoneOfHisAmounts() = runBlocking {
        // (c): asked his phone, the day he started dealing or his note, the cashier is told that and no amount of his.
        val db = book("other-fact")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        cashier()
        val bad = ArrayList<String>()
        for (f in listOf(Hudhud.Facet.PHONE, Hudhud.Facet.SINCE, Hudhud.Facet.NOTE)) {
            val a = Hudhud.Ask.Person(listOf(ids.khan), f)
            leaked(env, ask(env, dao, a), listOf(KHAN, RAZA, TRADERS)).forEach { bad += "$a: $it" }
        }
        assertEquals("a fact that is not his balance carried an amount", emptyList<String>(), bad)
        val phone = ask(env, dao, Hudhud.Ask.Person(listOf(ids.khan), Hudhud.Facet.PHONE))
        assertTrue("the phone asked is told: ${phone.figure}", phone.figure.orEmpty().contains("0000002"))
    }

    @Test
    fun oneSupplierNamedNeverTellsTheCashierWhatTheShopOwesHim() = runBlocking {
        // (c) for a supplier: his balance is the shop's payable (BC-828, BC-864) — on no card of any fact asked of him alone.
        val db = book("supplier")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        cashier()
        val bad = ArrayList<String>()
        for (a in asksOf(listOf(ids.traders), ids.seed)) {
            leaked(env, ask(env, dao, a), listOf(KHAN, RAZA, TRADERS)).forEach { bad += "$a: $it" }
        }
        assertEquals("a card about the supplier told the cashier the shop's payable", emptyList<String>(), bad)
    }
}
