// WS5 (2 Dec 2026, the offline-chatbot programme's guard tests). NOT COMPILED OR RUN where it was written (Room and the desktop
// words need Gradle): CI's :shared:desktopTest is its first run. Every API this file calls, read in the sources first, and the
// test it is copied from:
//   AnswerBook.answer(context, dao, ask, parties): AnswerCard                     AnswerBook.kt:171
//   AnswerBook.money(v: Double): String                                           AnswerBook.kt:1780 (as HudhudNoDataTest)
//   AnswerBook.side(context, balance): String (internal)                          AnswerBook.kt:1206
//   AnswerBook.named / pick (what Parties answers: one man's balance, or rows)     AnswerBook.kt:1187-1203 / 1055-1063
//   the refusal lines: figure 706-707, period 795-796, whenPays 996-997, drawer 1262-1264 (AnswerBook.kt);
//     collected 1223, activity 1169, cashbook 1333, goods SUPPLIERS 388, goods SOLD 442, ownerOnly 39-40, ownerExact 43-44,
//     salaries 1121 (AnswerFacts.kt); book() get/give lines behind reports() 1109-1110 (AnswerFacts.kt)
//   AnswerFacts.line(label, value) = label + ": " + Format.isolate(value)        AnswerFacts.kt:47
//   HudhudCoordinator.outcomeOf(ask, card, text) / Outcome / Verdict.why; REFUSALS maps both refusal words to "role"
//                                                                                 HudhudCoordinator.kt:83, 32, 38, 41-43
//   AnswerEnv.getString(name, vararg args)                                        AnswerEnv.kt:24
//   HudhudRolesEnv(clock, viewer, locale = Locale.US) (desktopTest)               HudhudRolesEnv.kt:15-20
//   Access.resetForTest / switchCounterMode / signIn(staff)                       Access.kt:465 / 171 / 110
//   Staff(id, name, monthlySalary, role); Role.CASHIER, Role.MANAGER              Staff.kt:18-33; Staff.kt:49-52
//   DesktopDatabase.open(file); KhataDatabase.khataDao()                          DesktopDatabase.kt:136; KhataDatabase.kt:72
//   KhataDao.insertParty / insertProduct / insertEntryWithItems / partiesWithBalanceOnce
//                                                                                 KhataDao.kt:17 / 2681 / 3514 / 2927
//   Party(name, phone, createdAt), LedgerEntry(partyId, amount, isGiven, entryNumber, timestamp, paymentMethod) — as
//     HudhudNoDataTest; Product(name, nameKey, normalisedName, defaultUnit, salePrice, costPrice, lowStockLevel, createdAt),
//     ProductName.key / normalised (Product.kt:241) — as HudhudRolesMatrixTest.seed
//   Hudhud.Ask.Figure / Period / WhenPays / Collected / Drawer / Activity / Cashbook / Goods / Status / Parties / Person,
//     Hudhud.Measure.SALES, Hudhud.GoodsFacet, Hudhud.StatusOf, Hudhud.Facet.PHONE, VoiceQuestion.Kind / Window
//                                                                                 Hudhud.kt:30-345; VoiceQuestion.kt:19
// The setup (UTC, Locale.US, Currency.symbol, Access.resetForTest, a temporary book) is HudhudNoDataTest's, line for line.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudCoordinator.Outcome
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
import kotlin.math.abs

/**
 * The permission gate per meaning (docs/skill-map-all-meanings-01dec2026.md, the "gate / note" column; parallel plan row WS5):
 * every meaning whose answer the code puts behind a gate refuses a signed-in cashier with the owner-only WORDS — the exact line
 * the answer layer writes (`hudhud_owner_only`, or `hudhud_owner_only_exact` for the owner's own staff facts), no figure, no rows,
 * and the Coordinator's REFUSE "role". HudhudRolesMatrixTest already holds that a gated kind carries no figure, no rows and no
 * money; this file holds the refusal itself per meaning, so a gate that answered "nothing" or "no record" instead of "only the
 * owner may see this" is caught, and a learnt meaning that lands on any of these asks still meets the gate.
 *
 * Controls: the owner (counter mode off) is never refused any of them; a manager is refused only the owner's own (staff).
 *
 * And the one class A read that is NOT gated: `party_balance` ([Hudhud.Ask.Parties] of one; AnswerBook.named has no gate) — the
 * owner's O3 answer (D46, 2 Dec 2026) is that a cashier sees the asked customer's balance. The choice card of two people
 * (AnswerBook.pick) no longer shows a cashier each one's balance (D46, BC-815).
 *
 * Invented names and figures only (lesson 80).
 */
class HudhudPartyBalanceGateTest {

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
        dir = Files.createTempDirectory("rk-ws5-gate").toFile()
        // Midday, so "today" and "this month" are never a minute from their edge (HudhudNoDataTest's clock).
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
    }

    private class Ids(val ali: Long, val asad: Long, val seed: Long)

    private fun book(name: String): KhataDatabase = DesktopDatabase.open(dir.resolve("$name.db")).also { books += it }

    /** Two customers (one owes the shop, the shop owes the other) and one product with a cost. */
    private suspend fun seed(dao: KhataDao): Ids {
        val ali = dao.insertParty(Party(name = "Gate Test Ali", phone = "0300 0000008", createdAt = now - 90 * DAY))
        val asad = dao.insertParty(Party(name = "Gate Test Asad", phone = "0300 0000009", createdAt = now - 90 * DAY))
        dao.insertEntryWithItems(LedgerEntry(partyId = ali, amount = 700.0, isGiven = true, entryNumber = "", timestamp = now - 60_000L), emptyList())
        dao.insertEntryWithItems(
            LedgerEntry(partyId = asad, amount = 300.0, isGiven = false, entryNumber = "", timestamp = now - 90_000L, paymentMethod = PaymentMethod.CASH),
            emptyList()
        )
        val seed = dao.insertProduct(
            Product(
                name = "Gate Test Seed", nameKey = ProductName.key("Gate Test Seed"), normalisedName = ProductName.normalised("Gate Test Seed"),
                defaultUnit = "bag", salePrice = 100.0, costPrice = 60.0, lowStockLevel = 1.0, createdAt = now - 90 * DAY
            )
        )
        return Ids(ali, asad, seed)
    }

    private fun owner() = Access.resetForTest()

    private fun cashier() {
        Access.resetForTest()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 41, name = "Gate Test Cashier", monthlySalary = 1.0, role = Role.CASHIER))
    }

    private fun manager() {
        Access.resetForTest()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 42, name = "Gate Test Manager", monthlySalary = 1.0, role = Role.MANAGER))
    }

    /** A meaning of the label map, the ask the rules make of it (docs/hudhud-label-map.tsv, rules_ask), and its refusal's word. */
    private class Gated(val meaning: String, val ask: Hudhud.Ask, val refusal: String)

    private fun gated(ids: Ids): List<Gated> {
        val only = W.hudhud_owner_only
        return listOf(
            Gated("sales_period", Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH), only),
            Gated("sales_period", Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.THIS_MONTH), only),
            Gated("profit", Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH), only),
            Gated("to_get", Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), only),
            Gated("to_give", Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE), only),
            Gated("who_owes_most", Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), only),
            Gated("who_owes_least", Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST), only),
            Gated("not_paid", Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID), only),
            Gated("expiring", Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING), only),
            Gated("likely_payers", Hudhud.Ask.WhenPays(emptyList()), only),
            Gated("party_when_pays", Hudhud.Ask.WhenPays(listOf(ids.ali)), only),
            Gated("collected", Hudhud.Ask.Collected(null), only),
            Gated("drawer", Hudhud.Ask.Drawer, only),
            Gated("activity", Hudhud.Ask.Activity(null), only),
            Gated("cashbook_today", Hudhud.Ask.Cashbook(null), only),
            Gated("goods_suppliers", Hudhud.Ask.Goods(listOf(ids.seed), Hudhud.GoodsFacet.SUPPLIERS), only),
            Gated("goods_sold", Hudhud.Ask.Goods(listOf(ids.seed), Hudhud.GoodsFacet.SOLD), only),
            // Staff is the owner's own screen (STAFF, not REPORTS): the exact-owner words, a manager refused too.
            Gated("staff_salary", Hudhud.Ask.Status(Hudhud.StatusOf.STAFF), W.hudhud_owner_only_exact)
        )
    }

    private suspend fun ask(env: AnswerEnv, dao: KhataDao, a: Hudhud.Ask): AnswerCard = AnswerBook.answer(env, dao, a, dao.partiesWithBalanceOnce())

    /** What is wrong with [card] as the refusal [g] must be; empty when it is exactly that refusal. */
    private fun notRefused(env: AnswerEnv, g: Gated, card: AnswerCard): List<String> {
        val out = ArrayList<String>()
        val words = env.getString(g.refusal)
        if (card.lines != listOf(words)) out += "${g.meaning} ${g.ask}: lines ${card.lines}, not only '$words'"
        if (card.figure != null) out += "${g.meaning} ${g.ask}: a figure '${card.figure}'"
        if (card.rows.isNotEmpty()) out += "${g.meaning} ${g.ask}: ${card.rows.size} rows"
        if (card.money) out += "${g.meaning} ${g.ask}: marked as money"
        val v = HudhudCoordinator.outcomeOf(g.ask, card, { env.getString(it) })
        if (v.outcome != Outcome.REFUSE || v.why != "role") out += "${g.meaning} ${g.ask}: Coordinator ${v.outcome}/${v.why}, not REFUSE/role"
        return out
    }

    @Test
    fun everyGatedMeaningRefusesACashierWithTheOwnerOnlyWords() = runBlocking {
        val db = book("cashier")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        cashier()
        val bad = ArrayList<String>()
        for (g in gated(ids)) bad += notRefused(env, g, ask(env, dao, g.ask))
        assertEquals("a gated meaning was not refused to a cashier with the owner-only words", emptyList<String>(), bad)
    }

    @Test
    fun theOwnersOwnStaffFactsRefuseAManagerTooAndOnlyThose() = runBlocking {
        val db = book("manager")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        manager()
        val bad = ArrayList<String>()
        for (g in gated(ids)) {
            val card = ask(env, dao, g.ask)
            if (g.refusal == W.hudhud_owner_only_exact) {
                bad += notRefused(env, g, card)
            } else if (card.lines.contains(env.getString(W.hudhud_owner_only))) {
                // A manager holds REPORTS: a REPORTS meaning refused to him means the gate asks the wrong permission.
                bad += "${g.meaning} ${g.ask}: a manager was refused a REPORTS meaning"
            }
        }
        assertEquals("a manager's refusals are not exactly the owner's own facts", emptyList<String>(), bad)
    }

    @Test
    fun theOwnerIsRefusedNoneOfThem() = runBlocking {
        // The control: a refusal test that cannot see an answer proves nothing.
        val db = book("owner")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        owner()
        val refusals = setOf(env.getString(W.hudhud_owner_only), env.getString(W.hudhud_owner_only_exact))
        val refused = gated(ids).mapNotNull { g ->
            val card = ask(env, dao, g.ask)
            if (card.lines.any { it in refusals }) "${g.meaning} ${g.ask}: ${card.lines}" else null
        }
        assertEquals("the owner was refused", emptyList<String>(), refused)
    }

    @Test
    fun aCashierAskingTodaysSaleIsToldHisOwnNotRefused() = runBlocking {
        // sales_today is the one Figure a cashier is answered (his own counter tickets, the owner's T5, AnswerBook.kt:704-705):
        // not a refusal. Listed so the gate list above is complete on purpose, not by omission.
        val db = book("own-sales")
        val dao = db.khataDao()
        seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        cashier()
        val card = ask(env, dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        assertFalse("today's sale was refused to the cashier: ${card.lines}", card.lines.contains(env.getString(W.hudhud_owner_only)))
    }

    @Test
    fun theBookSummaryKeepsItsTotalsFromACashier() = runBlocking {
        // book_summary is answered to everyone; only its two money lines (to get, to give) are behind reports()
        // (AnswerFacts.kt:1109-1110). A partial gate: the card answers, the totals are not on it.
        val db = book("summary")
        val dao = db.khataDao()
        seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        val get = env.getString(W.hudhud_side_get) + ":"
        val give = env.getString(W.hudhud_side_give) + ":"
        val summary = Hudhud.Ask.Status(Hudhud.StatusOf.BOOK)
        owner()
        val ownerLines = ask(env, dao, summary).lines
        assertTrue("control: the owner's summary has the to-get line: $ownerLines", ownerLines.any { it.startsWith(get) })
        assertTrue("control: the owner's summary has the to-give line: $ownerLines", ownerLines.any { it.startsWith(give) })
        cashier()
        val cashierLines = ask(env, dao, summary).lines
        assertTrue("the cashier's summary answers", cashierLines.isNotEmpty())
        assertFalse("the cashier is told the shop's to-get total: $cashierLines", cashierLines.any { it.startsWith(get) || it.startsWith(give) })
    }

    // ------------------------------------------------------------------------------------------------ party_balance: UNGATED today

    @Test
    fun partyBalanceIsUngatedTodayACashierHearsOneCustomersBalance() = runBlocking {
        // BY THE OWNER'S DECISION (D46, 2 Dec 2026, O3: "a cashier sees only the asked customer's balance"): a cashier asking one
        // customer's balance is told the figure and its side, exactly as the owner is (AnswerBook.named asks no gate).
        val db = book("balance")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        val p = dao.partiesWithBalanceOnce().first { it.id == ids.ali }
        assertEquals("the seed: Ali's balance is the 700 he was given", 700.0, abs(p.balance), 0.005)
        val a = Hudhud.Ask.Parties(listOf(ids.ali))

        owner()
        val asOwner = ask(env, dao, a)
        cashier()
        val asCashier = ask(env, dao, a)

        assertEquals(AnswerBook.money(abs(p.balance)), asCashier.figure)
        assertEquals(listOf(AnswerBook.side(env, p.balance)), asCashier.lines)
        assertEquals("the cashier hears what the owner hears", asOwner.figure, asCashier.figure)
        assertEquals(asOwner.lines, asCashier.lines)
        assertTrue(asCashier.money)
        val v = HudhudCoordinator.outcomeOf(a, asCashier, { env.getString(it) })
        assertEquals(Outcome.ACCEPT, v.outcome)
    }

    @Test
    fun aChoiceOfTwoPeopleNamesThemWithoutTheirBalancesToACashier() = runBlocking {
        // FLIPPED by the owner's D46 (2 Dec 2026, O3: "a cashier sees only the asked customer's balance"; BC-815). A first name two
        // customers share is read as both (HudhudGroupGuardsTest); the answer is AnswerBook.pick: a row per person, his balance and
        // side only with REPORTS. The cashier's rows name them; the one he taps is then the asked customer (the test above). The
        // owner still sees each balance (the control). The Coordinator counts the choice card as ACCEPT, not CLARIFY (rows, no
        // figure) — an evaluator that counts "asked back" from the Coordinator does not see this ask-back (note for WS6/WS9).
        val db = book("pick")
        val dao = db.khataDao()
        val ids = seed(dao)
        val env = HudhudRolesEnv(now, viewer = false)
        val parties = dao.partiesWithBalanceOnce()
        val both = listOf(ids.ali, ids.asad)
        for (a in listOf(Hudhud.Ask.Parties(both), Hudhud.Ask.Person(both, Hudhud.Facet.PHONE))) {
            cashier()
            val card = ask(env, dao, a)
            assertNull("$a: a choice has no single figure", card.figure)
            assertEquals("$a: one row per person", both.toSet(), card.rows.map { it.partyId }.toSet())
            for (r in card.rows) {
                assertEquals("$a: ${r.name}'s balance is not shown to the cashier (D46)", "", r.figure)
                assertNull("$a: ${r.name}'s side is not shown to the cashier (D46)", r.sub)
            }
            assertEquals("$a", Outcome.ACCEPT, HudhudCoordinator.outcomeOf(a, card, { env.getString(it) }).outcome)
            owner()
            for (r in ask(env, dao, a).rows) {
                val p = parties.first { it.id == r.partyId }
                assertEquals("$a: the owner sees ${p.name}'s balance", AnswerBook.money(abs(p.balance)), r.figure)
            }
        }
    }
}
