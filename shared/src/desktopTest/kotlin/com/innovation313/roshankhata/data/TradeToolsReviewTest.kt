package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.screens.ReturnDraft
import com.innovation313.roshankhata.words.desktopWords
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.StringWriter
import java.nio.file.Files
import java.util.Calendar
import java.util.Locale

/** The second look at the trades' tools (25 Dec 2026, BC-3840 to BC-3853): each test fails on the code as it first stood. Made-up names and figures. */
class TradeToolsReviewTest {
    private lateinit var dir: File
    private lateinit var a: KhataDatabase
    private lateinit var b: KhataDatabase
    private val d get() = a.khataDao()

    @Before fun open() {
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-tools2").toFile()
        a = DesktopDatabase.open(File(dir, "a.db")); b = DesktopDatabase.open(File(dir, "b.db"))
    }

    @After fun close() { runCatching { a.close() }; runCatching { b.close() }; dir.deleteRecursively(); Access.resetForTest() }

    private suspend fun KhataDao.make(name: String, price: Double, more: (Product) -> Product = { it }): Product =
        productById((addProduct(more(Product(name = name, nameKey = "", normalisedName = "", salePrice = price, defaultUnit = "piece"))) as ProductAdd.Added).id)!!

    private suspend fun sell(d: KhataDao, now: Long = System.currentTimeMillis(), fill: CounterDraft.() -> Unit): Long {
        val t = CounterDraft().apply(fill)
        assertNull("${t.problem}", t.problem)
        return Counter.post(d, t, now = now)
    }

    private fun noon(y: Int, m: Int, day: Int) = Calendar.getInstance().apply { clear(); set(y, m - 1, day, 12, 0) }.timeInMillis

    // ---- the ticket

    @Test
    fun `the months of warranty typed on a line outlive holding, a job card and a corrected bill`() = runBlocking {
        val fan = d.make("Fan", 5_000.0) { it.copy(warrantyMonths = 12) }
        val t = CounterDraft().apply { add(fan).warranty = "6"; add(d.make("Lamp", 300.0) { it.copy(warrantyMonths = 12) }).warranty = "" }
        val held = Counter.hold(d, t)
        val back = CounterDraft().apply { load(d.saleWithLines(held)!!, productOf = { fan }) }
        assertEquals(listOf("6", ""), back.lines.map { it.warranty })
        val sale = Counter.post(d, back.apply { payRestInCash() }, now = noon(2026, 8, 31))
        assertEquals("the last day of a shorter month", 20270228, d.saleItems(sale).first().warrantyTill)
        val again = CounterDraft().apply { reRing(d.saleWithLines(sale)!!, productOf = { fan }) }
        assertEquals(listOf("6", ""), again.lines.map { it.warranty })
        // A card taken in long ago: opened, saved, parked at the counter and billed, it is six months each time.
        val job = d.saveJob(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, jobItem = "Fan", customerName = "Bilal"),
            listOf(SaleItem(saleId = 0, productId = fan.id, itemName = "Fan", quantity = 1.0, rate = 5_000.0, warrantyTill = 20260731)), now = noon(2026, 1, 31))
        repeat(2) { JobDraft.of(d, job, listOf(fan), emptyMap())!!.save(d) }
        val till = CounterDraft().apply { load(d.saleWithLines(job)!!, productOf = { fan }) }
        assertEquals("6", till.lines.single().warranty)
        assertEquals(job, Counter.hold(d, till))
        assertEquals(20260731, d.saleItems(job).single().warrantyTill)
    }

    @Test
    fun `a warranty that is no number of months stops the ticket and the card, in words`() = runBlocking {
        val fan = d.make("Fan", 5_000.0)
        val t = CounterDraft().apply { add(fan).warranty = "1 saal"; payRestInCash() }
        assertEquals(SaleMath.Problem.BAD_WARRANTY, t.problem)
        t.lines[0].warranty = "۱۲"; assertNull(t.problem)
        t.lines[0].warranty = "0"; assertNull(t.problem)
        assertEquals(JobCard.Problem.BAD_LINE, JobDraft().apply { item = "Fan"; name = "Bilal"; ticket.add(fan).warranty = "700" }.problem)
    }

    @Test
    fun `an advance is taken off the bill of the one who gave it, never off another customer's`() = runBlocking {
        val job = JobDraft().apply { item = "Fan"; name = "Bilal"; advance = "500"; ticket.addFree("Labour").rate = "2000" }.save(d)
        val hamid = d.insertParty(Party(name = "Hamid"))
        val till = CounterDraft().apply { load(d.saleWithLines(job)!!, jobAdvance = d.jobAdvance(job)) }
        assertEquals(1_500.0, till.toCollect, 0.0)
        val bilal = till.partyId
        till.setParty(hamid, "Hamid")
        assertEquals(2_000.0, till.toCollect, 0.0); assertEquals(0.0, till.jobAdvance, 0.0)
        val kept = CounterDraft().apply { assertTrue(restore(till.snapshot())) }
        assertEquals(2_000.0, kept.toCollect, 0.0)
        kept.setParty(bilal, "Bilal"); assertEquals(1_500.0, kept.toCollect, 0.0)
    }

    @Test
    fun `yes to one piece sold before is no yes to the next, a short number is known, and a long ticket is read once`() = runBlocking {
        val phone = d.make("Phone X", 100.0)
        sell(d) { add(phone, qty = 3.0).serials = "A1\nA2\nA3"; payRestInCash() }
        val t = CounterDraft().apply { add(phone, qty = 2.0).serials = "A1\nA2"; payRestInCash() }
        val asked = ArrayList<String>()
        repeat(2) { try { Counter.post(d, t); fail("sold twice") } catch (e: Serials.AlreadySold) { asked += e.piece.serial; t.soldAgain += e.piece.serial } }
        assertEquals(setOf("A1", "A2"), asked.toSet())
        Counter.post(d, t)
        val many = CounterDraft().apply { add(phone, qty = 40.0).serials = (1..39).joinToString("\n") { "NEW%04d".format(Locale.ROOT, it) } + "\nA3"; payRestInCash() }
        try { Counter.post(d, many); fail("sold twice") } catch (e: Serials.AlreadySold) { assertEquals("A3", e.piece.serial) }
    }

    @Test
    fun `the worker signed in is the seller until somebody else or nobody is chosen`() = runBlocking {
        val soap = d.make("Soap", 100.0)
        val imran = d.saveStaffIfNameFree(Staff(name = "Imran", monthlySalary = 1.0, commissionPercent = 2.0))!!
        val saba = d.saveStaffIfNameFree(Staff(name = "Saba", monthlySalary = 1.0, commissionPercent = 3.0))!!
        val t = CounterDraft().apply { sellerHere = imran; add(soap); payRestInCash() }
        val kept = CounterDraft().apply { assertTrue(restore(t.snapshot())) }
        assertNull("not said, so not kept as said", kept.soldBy)
        assertEquals(imran, d.getSale(Counter.post(d, t))!!.soldBy)
        t.clear(); assertEquals("the next ticket too", imran, t.soldBy)
        t.soldBy = saba; assertEquals(saba, CounterDraft().apply { t.add(soap); restore(t.snapshot()); sellerHere = imran }.soldBy)
        t.soldBy = null; assertNull("nobody is an answer", t.soldBy)
        // A bill corrected by another worker stays its seller's.
        val sale = sell(d) { add(soap); soldBy = saba; payRestInCash() }
        assertEquals(saba, CounterDraft().apply { sellerHere = imran; reRing(d.saleWithLines(sale)!!) }.soldBy)
    }

    // ---- a return

    @Test
    fun `one of three pieces with one number written comes back without taking that number`() = runBlocking {
        val battery = d.make("Battery", 100.0)
        val id = sell(d) { add(battery, qty = 3.0).serials = "AA11"; payRestInCash() }
        val full = d.saleWithLines(id)!!
        val form = ReturnDraft(full, emptyMap(), 0.0, Serials.backOf(d, full.items), Serials.piecesOf(d, full.items)).apply { reason = "fault"; lines[0].qty = "1" }
        assertNull("${form.problem}", form.problem)
        d.postReturn(form.toReturn(), form.toItems())
        assertFalse("the customer still has it", Serials.find(d, "AA11").single().isBack)
        suspend fun left() = ReturnDraft(full, d.returnedOfSale(id).associate { it.saleItemId to it.qty }, d.returnedTotalOfSale(id), Serials.backOf(d, full.items), Serials.piecesOf(d, full.items)).apply { reason = "fault" }
        val rest = left().apply { lines[0].qty = "2" }
        assertNull(rest.problem)
        d.postReturn(rest.toReturn(), rest.toItems())
        assertTrue("all that was left", Serials.find(d, "AA11").single().isBack)
    }

    @Test
    fun `a piece ticked on a line sold by the box does not bring the box back`() = runBlocking {
        val pack = d.make("Bulb", 100.0) { it.copy(packUnit = "box", packSize = 3.0) }
        val id = sell(d) { add(pack).apply { switchUnit(100.0); serials = "BB11\nBB22\nBB33" }; payRestInCash() }
        val full = d.saleWithLines(id)!!
        val l = ReturnDraft(full, emptyMap(), 0.0, Serials.backOf(d, full.items), Serials.piecesOf(d, full.items)).lines[0]
        l.flip("BB11")
        assertEquals("", l.qty)
        l.qty = "1"; assertTrue(l.serialsSaid)
    }

    // ---- the card

    @Test
    fun `what the other device wrote on a card while its form was open stays`() = runBlocking {
        for (rebuilt in listOf(false, true)) {
            val id = JobDraft().apply { item = "Fan"; name = "Bilal"; note = "x"; ticket.addFree("Labour").rate = "400"; ticket.addFree("Wire").rate = "50" }.save(d)
            var form = JobDraft.of(d, id, emptyList(), emptyMap())!!
            // The other device: a part more, one line dearer, one taken off, and the step.
            JobDraft.of(d, id, emptyList(), emptyMap())!!.apply {
                ticket.addFree("Bearing").rate = "300"; ticket.lines.first { it.name == "Labour" }.rate = "450"
                ticket.remove(ticket.lines.first { it.name == "Wire" }); state = JobCard.READY; due = 20270115
            }.save(d)
            if (rebuilt) form = JobDraft.restore(form.snapshot())!!
            form.note = "call first"; form.ticket.addFree("Paint").rate = "100"
            form.save(d)
            val s = d.getSale(id)!!
            assertEquals(listOf(JobCard.READY, "call first", 20270115), listOf(s.jobState, s.note, s.jobDue))
            assertEquals(mapOf("Labour" to 450.0, "Bearing" to 300.0, "Paint" to 100.0), d.saleItems(id).associate { it.itemName to it.rate })
            assertEquals(850.0, s.grandTotal, 0.0)
            // What this form did change is written.
            JobDraft.of(d, id, emptyList(), emptyMap())!!.apply { state = JobCard.WORKING; ticket.lines.first { it.name == "Paint" }.rate = "150" }.save(d)
            assertEquals(JobCard.WORKING, d.getSale(id)!!.jobState); assertEquals(900.0, d.getSale(id)!!.grandTotal, 0.0)
        }
    }

    @Test
    fun `an old card still open is listed before the finished ones, and one whose customer is in the bin says so`() = runBlocking {
        fun card(n: String, state: String) = Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, jobItem = n, customerName = "Bilal", jobState = state)
        val old = d.saveJob(card("Old fan", JobCard.WORKING), emptyList(), now = 1_000L)
        repeat(3) { d.saveJob(card("Done $it", JobCard.CLOSED), emptyList(), now = 2_000L + it) }
        assertTrue(d.observeJobs(2).first().any { it.id == old })
        val him = d.insertParty(Party(name = "Hamid"))
        val id = d.saveJob(card("Lamp", JobCard.RECEIVED).copy(partyId = him), emptyList())
        d.softDeleteParty(him)
        try { JobDraft.of(d, id, emptyList(), emptyMap())!!.save(d); fail("written on a binned customer") }
        catch (e: CounterRefused) { assertEquals(CounterRefused.Why.CUSTOMER_BINNED, e.why) }
    }

    // ---- two devices

    private lateinit var aId: LiveSync.Identity
    private lateinit var bId: LiveSync.Identity

    private suspend fun pair() {
        aId = LiveSync.enable(a.syncSql(), install = "i1", name = "Phone")
        bId = LiveSync.enable(b.syncSql(), install = "i2", name = "PC", adopt = aId.book to aId.key)
        LiveSync.putPeer(b.syncSql(), aId.device, name = "Phone", sent = 0, recv = 0); LiveSync.putPeer(a.syncSql(), bId.device, name = "PC", sent = 0, recv = 0)
    }

    private suspend fun peer(sql: SyncSql, device: String) = LiveSync.state(sql).peers.first { it.device == device }

    private suspend fun round() {
        val x = LiveSync.applyFrom(b.syncSql(), LiveSync.export(a.syncSql(), peer(a.syncSql(), bId.device).sent), theirAck = peer(a.syncSql(), bId.device).recv)
        assertTrue("$x", x is LiveSync.Applied.Done)
        val y = LiveSync.applyFrom(a.syncSql(), LiveSync.export(b.syncSql(), peer(a.syncSql(), bId.device).recv), theirAck = peer(b.syncSql(), aId.device).recv)
        assertTrue("$y", y is LiveSync.Applied.Done)
    }

    private suspend fun problems() = listOf(a, b).flatMap { LiveSync.conflicts(it.syncSql()) }.mapNotNull { it.lost?.let { l -> org.json.JSONObject(l).optString("problem") } }.filter { it.isNotEmpty() }

    @Test
    fun `a part put on one card by each of two devices is in its total on both, and the advance is not forgotten`() = runBlocking {
        for (advanceOnA in listOf(true, false)) {
            close(); open(); pair()
            val on = JobDraft().apply { item = "Fan"; name = "Bilal"; ticket.addFree("Labour").rate = "400" }.save(d)
            round(); round()
            val there = b.khataDao().observeJobs().first().single().id
            suspend fun edit(db: KhataDatabase, id: Long, part: String, rate: String, pays: Boolean) = JobDraft.of(db.khataDao(), id, emptyList(), emptyMap())!!.apply {
                ticket.addFree(part).rate = rate; if (pays) advance = "200" else state = JobCard.READY
            }.save(db.khataDao())
            edit(a, on, "Bearing", "300", advanceOnA); edit(b, there, "Wire", "50", !advanceOnA)
            repeat(3) { round() }
            for (db in listOf(a, b)) {
                val row = db.khataDao().observeJobs().first().single()
                assertEquals("$advanceOnA", listOf(750.0, 200.0), listOf(row.total, row.advance))
                assertEquals(3, db.khataDao().saleItems(row.id).size)
            }
            assertEquals(LiveSync.fingerprint(a.syncSql()), LiveSync.fingerprint(b.syncSql()))
        }
    }

    @Test
    fun `one piece sold on two devices is told, one sold again knowingly or brought back is not`() = runBlocking {
        pair()
        val phone = d.make("Phone X", 100.0)
        val first = sell(d) { add(phone, qty = 2.0).serials = "351111000001\n351111000005"; payRestInCash() }
        round(); round()
        val e = b.khataDao(); val there = e.productsOnce().single()
        Counter.post(e, CounterDraft().apply { add(there).serials = "351111000001"; soldAgain = setOf("351111000001"); payRestInCash() })
        repeat(2) { round() }
        assertEquals("he knew of the first bill", emptyList<String>(), problems())
        assertNotEquals(0L, first)
        sell(d) { add(phone).serials = "351111000009"; payRestInCash() }
        sell(e) { add(there).serials = "351111000009"; payRestInCash() }
        repeat(2) { round() }
        assertTrue("${problems()}", LiveSync.PROBLEM_SERIAL in problems())
        for (l in listOf("en", "ur", "hi", "ar")) for (p in listOf(LiveSync.PROBLEM_SERIAL, LiveSync.PROBLEM_HELD_TWICE, LiveSync.PROBLEM_VOID_RETURN, LiveSync.PROBLEM_OVER_RETURN))
            assertNotEquals("$l", p, ConflictWords.value(desktopWords(Locale.forLanguageTag(l)), "problem", p))
    }

    @Test
    fun `two shops' cards of one number are two numbers in the joined book, with their advances`() = runBlocking {
        val e = b.khataDao()
        // One book copied to a second computer in the morning, and a card written on each.
        sell(d) { addFree("Tea").rate = "50"; payRestInCash() }
        val morning = StringWriter(); BackupCodec.exportTo(d, "Al-Noor", org.json.JSONObject(), morning)
        BackupCodec.restoreLedger(e, BackupCodec.parseText(morning.toString()).second!!)
        JobDraft().apply { item = "Fan"; name = "Bilal"; advance = "500" }.save(d)
        JobDraft().apply { item = "Lamp"; name = "Hamid"; advance = "300"; note = "blue" }.save(e)
        val out = StringWriter(); BackupCodec.exportTo(e, "Al-Noor", org.json.JSONObject(), out)
        d.mergeBook(BackupCodec.parseText(out.toString()).second!!, "Al-Noor")
        val rows = d.observeJobs().first()
        assertEquals(2, rows.map { it.number }.toSet().size)
        assertEquals(mapOf("Fan" to 500.0, "Lamp" to 300.0), rows.associate { it.item to it.advance })
        assertTrue(rows.all { it.number.startsWith(JobCard.PREFIX) })
    }

    // ---- the spreadsheet

    @Test
    fun `the products' sheet carries the new prices, the warranty and a service, and an old sheet changes none of them`() = runBlocking {
        val fan = d.make("Fan", 5_000.0) { it.copy(creditPrice = 5_200.0, wholesalePrice = 4_800.0, dealerPrice = 4_700.0, warrantyMonths = 12) }
        d.make("Hair cut", 300.0) { it.copy(isService = true) }
        for (l in listOf("en", "ur-Latn", "ur", "sd", "hi", "ar", "fa", "bn", "in")) {
            val read = ProductCsv.read(ProductCsv.text(d.productsOnce(), ProductCsv.headers(desktopWords(Locale.forLanguageTag(l)))))
            assertEquals(l, 0, read.unreadable)
            val f = read.rows.first { it.name == "Fan" }
            assertEquals(l, listOf<Any?>(5_000.0, 5_200.0, 4_800.0, 4_700.0, 12, null), listOf(f.salePrice, f.creditPrice, f.wholesalePrice, f.dealerPrice, f.warrantyMonths, f.service))
            assertEquals(l, true, read.rows.first { it.name == "Hair cut" }.service)
            b.khataDao().importProducts(ProductCsv.plan(read.rows, b.khataDao().productsOnce()))
            assertEquals(l, listOf(12, null), b.khataDao().productsOnce().sortedBy { it.name }.map { it.warrantyMonths })
        }
        val old = ProductCsv.apply(fan, ProductCsv.parse("name,sale price\nFan,5100\n").single())
        assertEquals(listOf<Any?>(5_100.0, 4_800.0, 4_700.0, 12, false), listOf(old.salePrice, old.wholesalePrice, old.dealerPrice, old.warrantyMonths, old.isService))
        // A nought takes one off; the shop's own price is the one that is no other list's; a lone wholesale price is the price, as before.
        assertNull(ProductCsv.apply(fan, ProductCsv.parse("Name,Dealer price\nFan,0\n").single().copy(dealerPrice = 0.0)).dealerPrice)
        ProductCsv.parse("Name,Wholesale price,Price\nFan,90,100\n").single().let { assertEquals(listOf(100.0, 90.0), listOf(it.salePrice, it.wholesalePrice)) }
        ProductCsv.parse("Name,Wholesale price\nFan,90\n").single().let { assertEquals(listOf(90.0, null), listOf(it.salePrice, it.wholesalePrice)) }
        assertEquals(1, ProductCsv.read("Name,Price,Warranty\nFan,90,1 year\n").unreadable)
    }

    // ---- a big book (wp35's open row)

    @Test
    fun `in a big book a ticket of sixty numbers and the list of cards are still quick`() = runBlocking {
        val phone = d.make("Phone X", 100.0)
        d.make("Case", 1.0)
        val at = System.currentTimeMillis()
        a.syncSql().write {
            exec("WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 40000) INSERT INTO sales (id, saleNumber, timestamp, subtotal, discountAmount, taxAmount, roundOff, grandTotal, paidTotal, status, isDeleted, uid, jobState, heldUid) " +
                "SELECT i, CASE WHEN i <= 2000 THEN 'J-' ELSE 'S-' END || i, $at - i, 100, 0, 0, 0, 100, 100, CASE WHEN i <= 2000 THEN 'held' ELSE 'done' END, 0, 's' || i, CASE WHEN i <= 2000 THEN 'ready' END, CASE WHEN i BETWEEN 2001 AND 3900 THEN 's' || (i - 2000) END FROM n")
            exec("INSERT INTO sale_items (saleId, lineNo, productId, itemName, quantity, rate, discount, isDeleted, uid, serials) SELECT id, 0, ${phone.id}, 'Phone X', 1, 100, 0, 0, 'l' || id, 'IM' || (100000 + id) FROM sales WHERE status = 'done'")
        }
        val t = CounterDraft().apply { add(phone, qty = 60.0).serials = (1..60).joinToString("\n") { "IM9%06d".format(Locale.ROOT, it) }; payRestInCash() }
        var from = System.nanoTime()
        Counter.post(d, t)
        val posted = (System.nanoTime() - from) / 1_000_000
        from = System.nanoTime()
        val jobs = d.observeJobs().first()
        val listed = (System.nanoTime() - from) / 1_000_000
        assertEquals("the hundred not billed yet are all there", 100, jobs.count { !it.isBilled })
        println("big book: ticket of 60 numbers $posted ms, cards $listed ms")
        assertTrue("$posted ms", posted < 8_000); assertTrue("$listed ms", listed < 3_000)
    }

    @Test
    fun `a big book reaches the other device in pages, whole and alike`() = runBlocking {
        pair()
        a.syncSql().write {
            exec("WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 6000) INSERT INTO sales (id, saleNumber, timestamp, subtotal, discountAmount, taxAmount, roundOff, grandTotal, paidTotal, status, isDeleted, uid) " +
                "SELECT i, 'S-' || i, 1000 + i, 100, 0, 0, 0, 100, 100, 'done', 0, 's' || i FROM n")
            exec("INSERT INTO sale_items (saleId, lineNo, itemName, quantity, rate, discount, isDeleted, uid, serials) SELECT id, 0, 'Phone X', 1, 100, 0, 0, 'l' || id, 'IM' || (100000 + id) FROM sales")
        }
        val from = System.nanoTime()
        var sent = 0L; var pages = 0
        while (true) {
            val p = LiveSync.export(a.syncSql(), sent)
            val x = LiveSync.applyFrom(b.syncSql(), p, theirAck = 0)
            assertTrue("$x", x is LiveSync.Applied.Done)
            sent = p.to; pages++
            if (!p.more) break
        }
        val ms = (System.nanoTime() - from) / 1_000_000
        println("big book: 12,000 rows in $pages pages, $ms ms")
        assertTrue("$pages", pages > 1); assertTrue("$ms ms", ms < 60_000)
        assertEquals(LiveSync.fingerprint(a.syncSql()), LiveSync.fingerprint(b.syncSql()))
        assertEquals(emptyList<String>(), problems())
    }
}
