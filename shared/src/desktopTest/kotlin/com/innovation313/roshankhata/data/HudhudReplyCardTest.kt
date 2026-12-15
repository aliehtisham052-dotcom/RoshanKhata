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
 * The reply plan's card identity over a REAL book (docs/reply-plan-design-15dec2026.md, hard rule R1; built 15 Dec 2026): every turn
 * of scripts/experiments/reply/scenarios.tsv is read and answered by the real [AnswerBook] as both screens answer it, and answered a
 * second time with no plan at all; the card the screen draws under the plan is compared with the plain one field by field (every
 * field of [AnswerCard], its own spoken words by what they say). Any difference is a hard zero. So are: a draft, a refusal, an
 * error, a faith or a quiet card given anything but PLAIN (R2); a digit in a plan line (R3); a secret (a phone number) said aloud
 * under any plan, the real speech rule ([AnswerBook.speech]) over the plan's cut (R9); a draft given any plan.
 *
 * The plan each row expects is HudhudReplyScenarioTest's (the harness); here only the hard zeros, which hold over any card. Invented
 * names, numbers and amounts only (lesson 80). NOT RUN where it was written (no Gradle, no Room here): CI's `:shared:desktopTest` is
 * its first run.
 */
class HudhudReplyCardTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (app/src/main/assets/hudhud/sense.bin)" }) }

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private var db: KhataDatabase? = null

    @Before
    fun open() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-reply").toFile()
    }

    @After
    fun close() {
        Access.resetForTest()
        db?.close()
        dir.deleteRecursively()
        TimeZone.setDefault(keptZone)
        Locale.setDefault(keptLocale)
        Currency.symbol = keptSign
    }

    /** Midday, so "today" and "this month" are never a minute from their edge. */
    private val now: Long = DayMath.startOfDay(System.currentTimeMillis()) + 12 * 60 * 60_000L

    /** The scenario file's book, written into a real one: the six men with invented numbers and dealings, Urea and DAP. */
    private fun book(): Pair<KhataDao, HudhudDialogueScenarios.Book> = runBlocking {
        val base = DesktopDatabase.open(dir.resolve("reply.db")).also { db = it }
        val dao = base.ledgerDao()
        val people = listOf("Danish", "Tahir", "Kamran", "Faisal", "Saleem Raza", "Saleem Butt").mapIndexed { i, n ->
            val id = dao.insertParty(Party(name = n, phone = "0300 000000" + (i + 1), createdAt = now - 90 * DAY))
            // A sale on credit twenty days ago and a payment today: a balance, a last payment and today's money in.
            dao.insertEntryWithItems(LedgerEntry(partyId = id, amount = 1_000.0 + 100 * i, isGiven = true, entryNumber = "", timestamp = now - 20 * DAY), emptyList())
            dao.insertEntryWithItems(
                LedgerEntry(partyId = id, amount = 200.0, isGiven = false, entryNumber = "", timestamp = now - 60_000L * (i + 1), paymentMethod = PaymentMethod.CASH),
                emptyList()
            )
            Hudhud.Name(id, n)
        }
        val goods = listOf("Urea" to 4_500.0, "DAP" to 9_800.0).map { (n, price) ->
            Hudhud.Name(dao.insertProduct(Product(name = n, nameKey = ProductName.key(n), normalisedName = ProductName.normalised(n), salePrice = price)), n)
        }
        dao to HudhudDialogueScenarios.Book(people, goods)
    }

    /** The real answer layer, as the screens call it, in the turn's language, for the owner or a cashier. */
    private inner class Real(private val dao: KhataDao, private val book: HudhudDialogueScenarios.Book) : HudhudReplyScenarios.EnvSource {
        private val envs = HashMap<String, HudhudRolesEnv>()
        override val env: AnswerEnv get() = envs.getOrPut("ur-Latn") { HudhudRolesEnv(now, viewer = false, locale = Locale.forLanguageTag("ur-Latn")) }

        private fun envOf(ctx: HudhudReplyScenarios.Ctx): HudhudRolesEnv {
            val e = envs.getOrPut(ctx.lang ?: "ur-Latn") { HudhudRolesEnv(now, viewer = false, locale = Locale.forLanguageTag(ctx.lang ?: "ur-Latn")) }
            ctx.callMe?.let { e.setCallMe(it) }
            return e
        }

        private fun role(ctx: HudhudReplyScenarios.Ctx) {
            Access.resetForTest()
            if (ctx.cashier) {
                Access.switchCounterMode(true)
                Access.signIn(Staff(id = 1, name = "Hamid Khan", monthlySalary = 1.0, role = Role.CASHIER))
            }
        }

        override fun card(ask: Hudhud.Ask, ctx: HudhudReplyScenarios.Ctx): AnswerCard = runBlocking {
            role(ctx)
            AnswerBook.answer(envOf(ctx), dao, ask, dao.partiesWithBalanceOnce())
        }

        override fun chips(heard: String, ask: Hudhud.Ask, card: AnswerCard, ctx: HudhudReplyScenarios.Ctx): List<Hudhud.Ask> {
            role(ctx)
            val topics = ctx.lang?.let { HudhudRealPages.forApp(it) } ?: emptyList()
            return AnswerBook.chipsFor(envOf(ctx), heard, ask, card.options, card.tookAs != null, book.people, book.goods, topics, ctx.lang ?: "ur-Latn")
        }

        override fun say(key: String, arg: String?, ctx: HudhudReplyScenarios.Ctx): String =
            envOf(ctx).let { e -> if (arg == null) e.getString(key) else e.getString(key, arg) }

        override fun speech(card: AnswerCard, ctx: HudhudReplyScenarios.Ctx): String? = AnswerBook.speech(envOf(ctx), card, hideMoney = false)?.text
    }

    @Test
    fun everyScenarioTurnDrawsTheBooksOwnCardAndNoHardZero() {
        val (dao, book) = book()
        val source = Real(dao, book)
        val (_, turns) = HudhudDialogueScenarios.parse(HudhudReplyScenarios.file())
        val talks = HudhudDialogueScenarios.scenarios(turns)
        assertEquals(51, talks.size)
        val played = talks.values.flatMap { HudhudReplyScenarios.play(book, it, source) }
        val zero = played.flatMap { p -> p.hardZero.map { "${p.turn.scenario} line ${p.turn.line} \"${p.turn.said}\" plan ${p.frame.plan}: $it" } }
        assertTrue(zero.joinToString("\n"), zero.isEmpty())
        // Every plan of the design was met over real cards somewhere in the file, so the identity above covers each of them.
        val plans = played.map { it.frame.plan }.toSet()
        assertTrue("plans met: $plans", plans.containsAll(listOf(HudhudReply.Plan.PLAIN, HudhudReply.Plan.BRIEF,
            HudhudReply.Plan.CALM, HudhudReply.Plan.SAME_AGAIN, HudhudReply.Plan.GUIDE, HudhudReply.Plan.DETAIL)))
    }

    @Test
    fun aPhoneNumberIsNeverSaidUnderAnyPlan() {
        val (dao, book) = book()
        val source = Real(dao, book)
        val kamran = book.people.first { it.name == "Kamran" }.id
        val ctx = HudhudReplyScenarios.Ctx("ur-Latn", cashier = false, reverent = false, typed = false, callMe = null, noData = false)
        val card = source.card(Hudhud.Ask.Person(listOf(kamran), Hudhud.Facet.PHONE), ctx)
        assertTrue("the number card holds its number as a secret: ${card.secrets}", card.secrets.isNotEmpty())
        for (speak in HudhudReply.Speak.values()) {
            val frame = HudhudReply.Frame(HudhudReply.Plan.BRIEF, speak = speak)
            val said = HudhudReply.speech(frame, HudhudReply.spoken(card, frame)?.let { source.speech(it, ctx) }) { k, a -> source.say(k, a, ctx) }
            for (secret in card.secrets) assertTrue("$speak said $secret: $said", said == null || secret !in said)
        }
    }

    private companion object {
        const val DAY = 24 * 60 * 60_000L
    }
}
