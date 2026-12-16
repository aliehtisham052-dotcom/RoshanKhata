// Plan item 5B (14 Dec 2026), the figure tests. NOT COMPILED OR RUN where it was written (Room needs Gradle, which a session without
// Maven cannot run): CI's :shared:desktopTest is its first run. The setup is HudhudPaperTwinTest's and AnswerRanksBookTest's, line for
// line (UTC, Locale.US, Currency.symbol, Access.resetForTest, a temporary book from DesktopDatabase.open, HudhudRolesEnv at midday).
//
// What a figure test is: an invented ledger is written by the same DAO calls the screens make, the card is asked through
// AnswerBook.answer, and the number on the card is compared with a number the TEST works out by plain arithmetic from the rows it
// wrote (BigDecimal sums, a filter on the dates). The card's text is read back as a number (num), so the formatter is not what is
// compared, only the figure. Invented names and amounts only.
package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.file.Files
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

abstract class AnswerFigureBase {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private val books = ArrayList<KhataDatabase>()

    protected val hour = 60 * 60_000L
    protected val day = 24 * hour

    /** Midnight at the start of today (UTC) and midday today: the clock every card is asked on. */
    protected var dayStart = 0L
    protected var now = 0L

    /** Midnight at the end of today (the first moment of tomorrow). */
    protected val dayEnd: Long get() = dayStart + day

    /**
     * BC-1422 (16 Dec 2026). The DAO stamps a void (the sale's or the return's voidedAt, and the loyalty floor row) by the real clock, as the
     * app must: a void happens now. A card asked after such a write is asked no earlier than that clock, or a run after midday UTC finds the
     * void after `now` and outside the span. Still today: never past the day's last millisecond.
     */
    protected fun pastTheClock() {
        now = maxOf(now, minOf(System.currentTimeMillis() + 1, dayEnd - 1))
    }

    @Before
    fun openFigureBooks() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-figures").toFile()
        dayStart = DayMath.startOfDay(System.currentTimeMillis())
        now = dayStart + 12 * hour
    }

    @After
    fun closeFigureBooks() {
        Access.resetForTest()
        books.forEach { it.close() }
        dir.deleteRecursively()
        TimeZone.setDefault(keptZone)
        Locale.setDefault(keptLocale)
        Currency.symbol = keptSign
    }

    protected fun book(name: String): KhataDao = DesktopDatabase.open(dir.resolve("$name.db")).also { books += it }.ledgerDao()

    protected fun env(): AnswerEnv = HudhudRolesEnv(now, viewer = false)

    /** The card for [a], asked as the voice asks it: with the book's live parties. */
    protected suspend fun ask(dao: KhataDao, a: Hudhud.Ask): AnswerCard = AnswerBook.answer(env(), dao, a, dao.partiesWithBalanceOnce())

    /** The first moment of this month ([offset] 0) or of a month away from it, in the book's own calendar. */
    protected fun monthEdge(offset: Int): Long = Calendar.getInstance().apply {
        timeInMillis = dayStart
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, offset)
    }.timeInMillis

    // ------------------------------------------------------------------------------------------ the arithmetic of the tests

    /** The decimal sum of [parts] (each written as text, so no binary noise), to the paisa, half up. */
    protected fun dec(vararg parts: String): Double =
        parts.fold(BigDecimal.ZERO) { sum, p -> sum.add(BigDecimal(p)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

    /** A card's text read back as a number: format marks and the sign word dropped, a leading minus kept, the first figure taken. */
    protected fun num(text: String?): Double {
        val clean = text.orEmpty().filter { Character.getType(it) != Character.FORMAT.toInt() }.replace('−', '-').trim()
        val found = Regex("[0-9][0-9,]*(\\.[0-9]+)?").find(clean) ?: error("no figure in: [$clean]")
        val value = found.value.replace(",", "").toDouble()
        return if (clean.startsWith("-")) -value else value
    }

    /** The figure of a line written as "label: value". */
    protected fun lineNum(card: AnswerCard, index: Int): Double = num(card.lines[index].substringAfterLast(": "))

    /** Every figure of a text in its order, format marks dropped: "Paid Rs 3,000.30 of Rs 6,000.60" is 3000.30 and 6000.60 (batch B4). */
    protected fun nums(text: String?): List<Double> {
        val clean = text.orEmpty().filter { Character.getType(it) != Character.FORMAT.toInt() }
        return Regex("[0-9][0-9,]*(\\.[0-9]+)?").findAll(clean).map { it.value.replace(",", "").toDouble() }.toList()
    }

    /** The figures of a line written as "label: count \u00B7 amount", in their order. */
    protected fun lineNums(card: AnswerCard, index: Int): List<Double> = nums(card.lines[index].substringAfterLast(": "))

    // ------------------------------------------------------------------------------------------ the rows of the invented ledgers

    protected fun party(name: String, phone: String? = null, customer: Boolean = true, binned: Boolean = false) =
        Party(name = name, phone = phone, isCustomer = customer, createdAt = now - 90 * day, isDeleted = binned)

    /** One khata entry as the entry form writes it; [loan] is a Qarz-e-Hasna, [kind] an EntryKind. */
    protected suspend fun entry(
        dao: KhataDao, partyId: Long, amount: Double, given: Boolean, at: Long,
        items: List<EntryItem> = emptyList(), kind: String = EntryKind.NORMAL, loan: Boolean = false
    ): Long = dao.insertEntryWithItems(
        LedgerEntry(partyId = partyId, amount = amount, isGiven = given, entryNumber = "", timestamp = at, entryKind = kind, isQarzeHasna = loan),
        items
    )

    protected fun product(
        name: String, unit: String, level: Double? = null, cost: Double? = null, packUnit: String? = null, packSize: Double? = null
    ) = Product(
        name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), defaultUnit = unit,
        lowStockLevel = level, costPrice = cost, packUnit = packUnit, packSize = packSize
    )

    protected fun line(productId: Long?, name: String, qty: Double, unit: String, rate: Double) =
        EntryItem(entryId = 0, itemName = name, quantity = qty, unit = unit, rate = rate, productId = productId)

    /** [costRate] is what the counter wrote on the line when it was rung up (batch B6: the profit of a walk-in ticket reads it). */
    protected fun soldLine(productId: Long?, name: String, qty: Double, unit: String, rate: Double, discount: Double = 0.0, costRate: Double? = null) =
        SaleItem(saleId = 0, productId = productId, itemName = name, quantity = qty, unit = unit, rate = rate, discount = discount, costRate = costRate)

    /** A walk-in counter ticket paid in full in cash (a walk-in must be): the sale's id. */
    protected suspend fun walkIn(
        dao: KhataDao, at: Long, items: List<SaleItem>, paid: Double, discount: Double = 0.0, taxPercent: Double? = null,
        roundToWhole: Boolean = false
    ): Long = dao.postSale(
        Sale(timestamp = at, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = discount, taxPercent = taxPercent),
        items, listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = paid)), roundToWhole = roundToWhole
    )

    /** Runs a suspend body to the end: every test of a figure is one. */
    protected fun blocking(body: suspend () -> Unit) {
        runBlocking { body() }
    }
}
