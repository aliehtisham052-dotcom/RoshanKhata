package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Automations.Kind
import com.innovation313.roshankhata.data.Routine.State
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Calendar
import java.util.TimeZone

/**
 * The day's list on a real book (23 Dec 2026, [Routine]): one order, each count the one its own page or notice gives, ticked by
 * what the book says, nothing for a helper's phone, no sums for a cashier, a failed reading said as that, and not a row written.
 * Invented names and numbers; a fixed Wednesday in Karachi, so no hour of the real clock can make a run differ.
 */
class RoutineBookTest {

    private lateinit var dir: File
    private lateinit var db: KhataDatabase
    private val dao get() = db.khataDao()
    private val zone = TimeZone.getTimeZone("Asia/Karachi")
    private lateinit var zoneBefore: TimeZone
    private val day = 24L * 60 * 60 * 1000

    private fun at(d: Int, hour: Int, minute: Int = 0) =
        Calendar.getInstance(zone).apply { clear(); set(2026, 11, d, hour, minute) }.timeInMillis

    private val morning = at(23, 10)
    private val evening = at(23, 21, 30)
    private val owner = Routine.Viewer(none = false, figures = true)
    private val cashier = Routine.Viewer(none = false, figures = false)

    @Before
    fun open() {
        zoneBefore = TimeZone.getDefault()
        TimeZone.setDefault(zone)
        dir = Files.createTempDirectory("rk-routine").toFile()
        db = DesktopDatabase.open(dir.resolve("khata.db"))
    }

    @After
    fun close() {
        db.close()
        dir.deleteRecursively()
        TimeZone.setDefault(zoneBefore)
        Access.resetForTest()
    }

    private suspend fun read(now: Long = morning, who: Routine.Viewer = owner, reminded: Set<Long> = emptySet(), hour: Int = 21) =
        Routine.read(dao, who, reminded, radar = false, closingHour = hour, now = now, tz = zone)

    private fun Routine.Day.of(kind: Kind) = steps.firstOrNull { it.kind == kind }

    private fun product(name: String, low: Double?) = Product(
        name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), defaultUnit = "bottle",
        salePrice = 1000.0, lowStockLevel = low
    )

    private class Shop(val supplier: Long, val first: Long, val second: Long, val spray: Long, val cheque: Long)

    /**
     * A full morning: two who promised yesterday (18,000 and 4,000), one cheque of 5,000 to bank, a product under its level,
     * and a batch of another that expired ten days ago. The sale is of yesterday 11:00 and in no drawer (credit).
     */
    private suspend fun shop(): Shop {
        val supplier = dao.insertParty(Party(name = "Test Supplier", isCustomer = false))
        val first = dao.insertParty(Party(name = "Test Customer A", phone = "03000000001", harvestPromise = at(22, 9)))
        val second = dao.insertParty(Party(name = "Test Customer B", phone = "03000000002", harvestPromise = at(22, 9)))
        val spray = dao.insertProduct(product("Test Spray", low = 10.0))
        val seed = dao.insertProduct(product("Test Seed", low = null))
        dao.insertSupplierBill(
            null, SupplierBill(partyId = supplier, billDate = morning - 40 * day, totalAmount = 0.0),
            listOf(
                BillItem(billId = 0, productName = "Test Spray", quantity = 25.0, unit = "bottle", rate = 700.0, productId = spray),
                BillItem(billId = 0, productName = "Test Seed", quantity = 6.0, unit = "bottle", rate = 300.0, productId = seed,
                    batchNumber = "T-1", expiryDate = at(13, 0))
            )
        )
        dao.insertEntryWithItems(
            LedgerEntry(partyId = first, amount = 18_000.0, isGiven = true, entryNumber = "", timestamp = at(22, 11)),
            listOf(EntryItem(entryId = 0, itemName = "Test Spray", quantity = 18.0, unit = "bottle", rate = 1000.0, productId = spray))
        )
        dao.insertEntry(LedgerEntry(partyId = second, amount = 4_000.0, isGiven = true, entryNumber = "", timestamp = at(22, 12)))
        val cheque = dao.insertCheque(Cheque(partyId = first, amount = 5_000.0, isReceived = true, dueDate = at(23, 0)))
        return Shop(supplier, first, second, spray, cheque)
    }

    @Test
    fun `an empty book has nothing to do, and that is not a finished day`() = runBlocking {
        val d = read(evening)
        assertTrue(d.steps.toString(), d.empty)
        assertFalse("nothing was done, so no 'all done'", d.finished)
        assertNull(d.next)
    }

    @Test
    fun `the morning's steps come in one order, each waiting`() = runBlocking {
        shop()
        val d = read()
        assertEquals(listOf(Kind.COLLECT, Kind.CHEQUES, Kind.REORDER, Kind.EXPIRY), d.steps.map { it.kind })
        assertTrue(d.steps.toString(), d.steps.all { it.state == State.WAITING })
        assertEquals(listOf(2, 1, 1, 1), d.steps.map { it.waiting })
        assertEquals(0, d.done)
        assertEquals(4, d.total)
        assertEquals(Kind.COLLECT, d.next?.kind)
    }

    @Test
    fun `every figure is the one its own notice and page give`() = runBlocking {
        shop()
        dao.insertCashEntry(CashEntry(isIncome = true, amount = 2_500.0, category = "Sale", timestamp = at(23, 9)))
        val d = read()
        val c = Automations.collect(dao, emptySet(), morning, zone)
        val who = d.of(Kind.COLLECT)!!
        assertEquals(c.count, who.waiting)
        assertEquals(Routine.Detail.Collect(c.names, c.likely, c.total), who.detail)
        assertEquals(22_000.0, c.total, 0.001)
        val q = Automations.cheques(dao, morning, zone)
        assertEquals(Routine.Detail.Cheques(q.received, q.receivedTotal, q.issued, q.issuedTotal, q.late, q.names), d.of(Kind.CHEQUES)!!.detail)
        assertEquals(Routine.Detail.Reorder(Automations.reorder(dao, morning).map { it.name }), d.of(Kind.REORDER)!!.detail)
        assertEquals(Automations.expiring(dao, morning).first(), (d.of(Kind.EXPIRY)!!.detail as Routine.Detail.Expiry).first)
        val e = Automations.dayEnd(dao, morning, zone)
        assertEquals(Routine.Detail.DayEnd(e.sales, e.received, e.drawer, yesterdayOpen = false, hour = 21), d.of(Kind.DAY_END)!!.detail)
        assertEquals("drawer by Close the day's own rule", DayCloseMath.drawerByTheBooks(dao, morning).expected, e.drawer, 0.001)
    }

    @Test
    fun `reminders opened today tick the first step`() = runBlocking {
        val s = shop()
        val half = read(reminded = setOf(s.first)).of(Kind.COLLECT)!!
        assertEquals(State.WAITING, half.state)
        assertEquals(1, half.waiting)
        assertEquals(1, half.done)
        val whole = read(reminded = setOf(s.first, s.second)).of(Kind.COLLECT)!!
        assertEquals(State.DONE, whole.state)
        assertEquals(2, whole.done)
        // Somebody reminded who was not due at all is no work of today's list.
        val c = dao.insertParty(Party(name = "Test Customer C", phone = "03000000003"))
        dao.insertEntry(LedgerEntry(partyId = c, amount = 900.0, isGiven = true, entryNumber = "", timestamp = at(22, 13)))
        assertEquals(1, read(reminded = setOf(s.first, c)).of(Kind.COLLECT)!!.done)
    }

    @Test
    fun `a cheque settled today ticks its step, one settled before today does not`() = runBlocking {
        val s = shop()
        dao.insertCheque(Cheque(partyId = s.first, amount = 700.0, isReceived = true, dueDate = at(20, 0), status = ChequeStatus.CLEARED, settledAt = at(21, 12)))
        assertEquals(0, read().of(Kind.CHEQUES)!!.done)
        assertNotNull(dao.clearCheque(s.cheque, "Test", now = at(23, 11)))
        val step = read(at(23, 12)).of(Kind.CHEQUES)!!
        assertEquals(State.DONE, step.state)
        assertEquals(1, step.done)
        assertNull("the day after, it is over", read(at(24, 10)).of(Kind.CHEQUES))
    }

    @Test
    fun `a cheque banked before its day was never today's work`() = runBlocking {
        val s = shop()
        dao.insertCheque(Cheque(partyId = s.first, amount = 700.0, isReceived = true, dueDate = at(28, 0), status = ChequeStatus.CLEARED, settledAt = at(23, 9)))
        assertEquals(0, read().of(Kind.CHEQUES)!!.done)
    }

    @Test
    fun `an order that carries the low product ticks its step, a closed one does not`() = runBlocking {
        val s = shop()
        val line = PurchaseOrderItem(orderId = 0, productId = s.spray, itemName = "Test Spray", quantity = 13.0, unit = "bottle")
        // A new order is always a draft; closing it is its own step.
        assertTrue(dao.setOrderStatusAudited(dao.saveOrder(PurchaseOrder(partyId = s.supplier), listOf(line)), OrderStatus.CLOSED))
        assertEquals(State.WAITING, read().of(Kind.REORDER)!!.state)
        dao.saveOrder(PurchaseOrder(partyId = s.supplier), listOf(line))
        val step = read().of(Kind.REORDER)!!
        assertEquals(State.DONE, step.state)
        assertEquals(1, step.done)
    }

    @Test
    fun `an expired batch written off today ticks its step`() = runBlocking {
        shop()
        val batch = Automations.expiring(dao, morning).single()
        val seed = dao.productsOnce().single { it.name == "Test Seed" }
        dao.insertAdjustment(StockAdjustment(productId = seed.id, timestamp = at(23, 11), quantity = -6.0, unit = "bottle",
            reason = AdjustReason.EXPIRED, billItemId = batch.itemId))
        val step = read(at(23, 12)).of(Kind.EXPIRY)!!
        assertEquals(State.DONE, step.state)
        assertEquals(1, step.done)
    }

    @Test
    fun `a batch that expires in the coming weeks is a note, not a task`() = runBlocking {
        val supplier = dao.insertParty(Party(name = "Test Supplier", isCustomer = false))
        val seed = dao.insertProduct(product("Test Seed", low = null))
        dao.insertSupplierBill(null, SupplierBill(partyId = supplier, billDate = morning - 40 * day, totalAmount = 0.0),
            listOf(BillItem(billId = 0, productName = "Test Seed", quantity = 6.0, unit = "bottle", rate = 300.0, productId = seed, expiryDate = morning + 30 * day)))
        val d = read()
        assertEquals(State.NOTE, d.of(Kind.EXPIRY)!!.state)
        assertEquals(0, d.total)
        assertNull(d.next)
        assertFalse(d.finished)
        assertFalse("there is a note to show", d.empty)
        // On its last day it can still be sold; the day after, it is work.
        assertEquals(State.NOTE, read(morning + 30 * day).of(Kind.EXPIRY)!!.state)
        assertEquals(State.WAITING, read(morning + 31 * day).of(Kind.EXPIRY)!!.state)
    }

    @Test
    fun `closing the day waits for its hour, then for the count`() = runBlocking {
        dao.insertCashEntry(CashEntry(isIncome = true, amount = 2_500.0, category = "Sale", timestamp = at(23, 9)))
        assertEquals(State.LATER, read(morning).of(Kind.DAY_END)!!.state)
        assertEquals("later is not counted as undone", 0, read(morning).total)
        assertEquals(State.LATER, read(at(23, 20, 59)).of(Kind.DAY_END)!!.state)
        assertEquals(State.WAITING, read(evening).of(Kind.DAY_END)!!.state)
        assertEquals("the owner's own closing hour", State.WAITING, read(at(23, 19), hour = 18).of(Kind.DAY_END)!!.state)
        dao.saveDayCloseRow(DayClose(day = DayCloseMath.businessDayOf(evening, zone), opening = 0.0, cashIn = 2_500.0, cashOut = 0.0, counted = 2_500.0, closedAt = evening))
        val d = read(at(23, 22))
        assertEquals(State.DONE, d.of(Kind.DAY_END)!!.state)
        assertTrue(d.finished)
    }

    @Test
    fun `yesterday's drawer left open waits from the morning, by the bell's own rule`() = runBlocking {
        dao.insertCashEntry(CashEntry(isIncome = true, amount = 1_500.0, category = "Sale", timestamp = at(22, 15)))
        val step = read(morning).of(Kind.DAY_END)!!
        assertEquals(State.WAITING, step.state)
        assertTrue((step.detail as Routine.Detail.DayEnd).yesterdayOpen)
        assertTrue(LedgerAlerts.yesterdayOpen(dao, morning, zone))
        dao.saveDayCloseRow(DayClose(day = DayCloseMath.businessDayOf(at(22, 21), zone), opening = 0.0, cashIn = 1_500.0, cashOut = 0.0, counted = 1_500.0, closedAt = at(22, 21)))
        assertFalse(LedgerAlerts.yesterdayOpen(dao, morning, zone))
        assertNull(read(morning).of(Kind.DAY_END))
    }

    @Test
    fun `a cashier sees the steps and the names, never a sum`() = runBlocking {
        shop()
        dao.insertCashEntry(CashEntry(isIncome = true, amount = 2_500.0, category = "Sale", timestamp = at(23, 9)))
        val mine = read(evening)
        val his = read(evening, cashier)
        assertEquals(mine.steps.map { Triple(it.kind, it.state, it.waiting) }, his.steps.map { Triple(it.kind, it.state, it.waiting) })
        val c = his.of(Kind.COLLECT)!!.detail as Routine.Detail.Collect
        assertNull(c.total)
        assertEquals(2, c.names.size)
        val q = his.of(Kind.CHEQUES)!!.detail as Routine.Detail.Cheques
        assertNull(q.receivedTotal); assertNull(q.issuedTotal)
        val e = his.of(Kind.DAY_END)!!.detail as Routine.Detail.DayEnd
        assertNull(e.sales); assertNull(e.received); assertNull(e.drawer)
        // Whatever is added to a detail later: no sum of this book may be in what a cashier's list is made of.
        for (sum in listOf("22000.0", "5000.0", "18000.0", "2500.0")) assertFalse(sum, sum in his.steps.toString())
    }

    @Test
    fun `a helper's phone and a counter nobody signed in to get no list`() = runBlocking {
        shop()
        assertTrue(Routine.Viewer.now(readOnly = true).none)
        assertTrue(read(who = Routine.Viewer.now(readOnly = true)).empty)
        val me = Routine.Viewer.now(readOnly = false)
        assertFalse(me.none); assertTrue(me.figures)
        Access.switchCounterMode(true)
        assertTrue(read(who = Routine.Viewer.now(readOnly = false)).empty)
        Access.signIn(Staff(name = "Test Cashier", monthlySalary = 0.0, role = Role.CASHIER))
        assertEquals(cashier, Routine.Viewer.now(readOnly = false))
        Access.signIn(Staff(name = "Test Manager", monthlySalary = 0.0, role = Role.MANAGER))
        assertEquals(owner, Routine.Viewer.now(readOnly = false))
    }

    /** The book with one read broken: what a busy or damaged file does. */
    private fun broken(method: String, with: Throwable): KhataDao = java.lang.reflect.Proxy.newProxyInstance(
        KhataDao::class.java.classLoader, arrayOf(KhataDao::class.java)
    ) { _, m, args ->
        if (m.name == method) throw with
        try { m.invoke(dao, *(args ?: emptyArray())) } catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
    } as KhataDao

    @Test
    fun `a reading that failed is said as failed, and the others still stand`() = runBlocking {
        shop()
        val told = ArrayList<Kind>()
        val d = Routine.read(broken("pendingChequesOnce", IllegalStateException("busy")), owner, emptySet(), radar = false, now = morning, tz = zone,
            onFailed = { k, _ -> told += k })
        assertEquals(State.FAILED, d.of(Kind.CHEQUES)!!.state)
        assertEquals(listOf(Kind.CHEQUES), told)
        assertEquals(State.WAITING, d.of(Kind.COLLECT)!!.state)
        assertFalse("the bell's own cheque rows stay", Routine.says(d, LedgerAlerts.Kind.CHEQUE))
        assertFalse(d.finished)
    }

    @Test
    fun `a cancelled reading is no failed reading`() = runBlocking {
        try {
            Routine.read(broken("pendingChequesOnce", CancellationException("left the page")), owner, emptySet(), radar = false, now = morning, tz = zone)
            fail("the cancellation was swallowed")
        } catch (_: CancellationException) {
        }
    }

    @Test
    fun `the bell's row is dropped only where the list says it`() = runBlocking {
        val none = read()
        LedgerAlerts.Kind.entries.forEach { assertFalse(it.name, Routine.says(none, it)) }
        assertFalse(Routine.saysLate(none))
        shop()
        val d = read()
        assertEquals(
            setOf(LedgerAlerts.Kind.CHEQUE, LedgerAlerts.Kind.STOCK, LedgerAlerts.Kind.EXPIRING),
            LedgerAlerts.Kind.entries.filter { Routine.says(d, it) }.toSet()
        )
        assertTrue(Routine.saysLate(d))
    }

    @Test
    fun `reading the day writes nothing`() = runBlocking {
        shop()
        val writes = ArrayList<String>()
        val watched = java.lang.reflect.Proxy.newProxyInstance(KhataDao::class.java.classLoader, arrayOf(KhataDao::class.java)) { _, m, args ->
            if (Regex("^(insert|update|delete|save|set|clear|settle|record|log|restore|wipe|add|move|mark|cancel|close|adopt)").containsMatchIn(m.name)) writes += m.name
            try { m.invoke(dao, *(args ?: emptyArray())) } catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
        } as KhataDao
        val before = dao.ordersCount() to dao.allChequesForBackup()
        Routine.read(watched, owner, emptySet(), radar = true, now = evening, tz = zone)
        assertTrue(writes.toString(), writes.isEmpty())
        assertEquals(before, dao.ordersCount() to dao.allChequesForBackup())
    }

    private suspend fun KhataDao.ordersCount(): Int = allOrdersForBackup().size

    @Test
    fun `the order holds every automation but the month's report`() {
        assertEquals(Kind.entries.toSet() - Kind.MONTH, Routine.ORDER.toSet())
        assertEquals(Routine.ORDER.size, Routine.ORDER.toSet().size)
        assertEquals("the drawer is counted last", Kind.DAY_END, Routine.ORDER.last())
    }

    private val words = com.innovation313.roshankhata.words.desktopWords(java.util.Locale.ENGLISH)
    private fun said(day: Routine.Day) = RoutineWords.rows(day, words) { "SUM" }

    @Test
    fun `the words name the work, its button and its sums, and a cashier gets no sum`() = runBlocking {
        shop()
        val mine = said(read())
        assertEquals(listOf("Collect today", "Cheques due", "Order the low stock", "Expired stock on the shelf"),
            mine.map { it.title }.filter { it != "Close the day" })
        assertTrue(mine.toString(), mine.first().lines.first() == "2 customers to remind today · SUM" && mine.first().action == "Start reminding")
        assertTrue("a cheque says its sum", mine[1].lines.any { it.contains("SUM") })
        for (r in said(read(who = cashier)) + said(read(now = evening, who = cashier)))
            assertFalse(r.toString(), r.lines.any { it.contains("SUM") })
    }

    @Test
    fun `what the list says is not said again under it, and a batch that expires later stays the bell's row`() = runBlocking {
        shop()
        val day = read()
        assertFalse(RoutineWords.also(day, LedgerAlerts.Kind.CHEQUE) || RoutineWords.also(day, LedgerAlerts.Kind.STOCK))
        assertTrue(RoutineWords.also(day, LedgerAlerts.Kind.BILL) && RoutineWords.also(day, LedgerAlerts.Kind.PLAN))
        val note = Routine.Day(listOf(Routine.Step(Kind.EXPIRY, State.NOTE)))
        assertTrue(RoutineWords.also(note, LedgerAlerts.Kind.EXPIRING))
        assertTrue("a note is no work", said(note).isEmpty() && RoutineWords.attention(note) == 0)
        val evening = Routine.Day(listOf(Routine.Step(Kind.COLLECT, State.DONE, done = 1), Routine.Step(Kind.DAY_END, State.LATER)))
        assertFalse("the day is not over while its drawer is to be counted", RoutineWords.allDone(evening))
    }

    private class Marks(val hours: Map<Kind, Int> = emptyMap()) : Automations.Settings {
        val said = mutableMapOf<Kind, Long>()
        override fun isOn(kind: Kind) = true
        override fun hour(kind: Kind) = hours[kind] ?: kind.defaultHour
        override fun lastSaid(kind: Kind) = said[kind]
        override fun setSaid(kind: Kind, stamp: Long) { said[kind] = stamp }
    }

    private suspend fun notices(marks: Marks, now: Long) = Automations.noticesDue(
        dao, marks, words, money = { "SUM" }, date = { "DAY" }, monthName = { "MONTH" }, remindedToday = emptySet(), now = now, tz = zone
    )

    @Test
    fun `one morning notice stands for all of the morning, once`() = runBlocking {
        shop()
        val marks = Marks()
        val one = notices(marks, at(23, 9, 5)).single { it.kind != Kind.MONTH }
        assertEquals("Today's work", one.title)
        assertEquals(listOf(Kind.COLLECT, Kind.CHEQUES, Kind.REORDER, Kind.EXPIRY), one.parts)
        assertEquals(one.body, 4, one.body.lines().size)
        assertTrue("ten o'clock's are not said a second time", notices(marks, at(23, 10, 5)).none { it.kind != Kind.MONTH })
    }

    @Test
    fun `one the owner set for the afternoon keeps its hour and its own place`() = runBlocking {
        shop()
        val marks = Marks(mapOf(Kind.REORDER to 16))
        assertEquals(listOf(Kind.COLLECT, Kind.CHEQUES, Kind.EXPIRY), notices(marks, at(23, 9, 5)).first().parts)
        val later = notices(marks, at(23, 16, 5)).single()
        assertTrue(later.kind == Kind.REORDER && later.parts.isEmpty() && later.title == "Order the low stock")
    }

    @Test
    fun `a counter's notice carries no sum`() = runBlocking {
        shop()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 7, name = "Test Cashier", monthlySalary = 0.0, role = Role.CASHIER))
        val all = notices(Marks(), at(23, 9, 5)).filter { it.kind != Kind.MONTH }
        assertTrue(all.isNotEmpty() && all.none { it.body.contains("SUM") })
    }
}
