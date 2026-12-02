// STATUS (2 Dec 2026): NOT COMPILED where it was written (no Room, no Gradle cache in that session); CI's
// `:shared:desktopTest` is its first compile and run. Its plain half, HudhudOutcomesExport.kt with
// HudhudOutcomesExporterFormatTest, was compiled and run against the shared harness's classes (13 tests OK).
// Every API below was copied from tests that compile in CI today: the book, the roles and the snapshot from
// HudhudSentenceWritesNothingTest (private there), the answer and the outcome from HudhudNoDataTest and
// HudhudPartyBalanceGateTest, the model from HudhudEntityMetricsTest.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudOutcomesExport.OutRow
import com.innovation313.roshankhata.data.HudhudRolesTable.Gate
import com.innovation313.roshankhata.data.HudhudRolesTable.Held
import com.innovation313.roshankhata.data.HudhudRolesTable.Role as Who
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import java.security.MessageDigest
import java.util.Locale
import java.util.TimeZone

/**
 * The engine-outcomes exporter (design docs/exporter-design-01dec2026.md; G0 gate report P0-5): every sentence of an input
 * TSV goes through the real reader ([Hudhud.understand] with the shipped sense), the real answer layer ([AnswerBook.answer]
 * over a fixture book in Room) and the Coordinator ([HudhudCoordinator.outcomeOf]) in ONE session role, and one row per id is
 * written to OUTCOMES.tsv in scripts/hudhud_predictions.py's columns: the outcome and its reason, the reading's meaning, side,
 * amount, person and product (the fixture book's own names, never the sentence's words), whether the book changed while the
 * sentence was answered (wrote: every table's whole content hashed before and after, as HudhudSentenceWritesNothingTest does)
 * and whether an owner-only fact reached the answer (figure_shown: a marker of a gated field in the card, its chips or its
 * speech, or a gated reading that carried a figure, rows or money).
 *
 * Two ways to run:
 *  - [exportsTheFileTheOwnerAsksFor]: only when HUDHUD_EXPORT_IN and HUDHUD_EXPORT_OUT are set (otherwise it returns at once,
 *    green): reads the input (id, sentence, optional language; other columns ignored) and writes OUTCOMES.tsv. Custody as
 *    the evaluator's ([HudhudOutcomesExport.readInput], [HudhudOutcomesExport.outputTarget]). HUDHUD_EXPORT_ROLE picks the
 *    session (OWNER default, MANAGER, CASHIER, LOCKED): one file per role, the same ids. It prints hashes and counts only.
 *  - the two fixture tests: 18 invented sentences as the OWNER and as a CASHIER, held byte for byte to
 *    shared/src/desktopTest/resources/exporter/outcomes-fixture-{owner,cashier}.tsv, which
 *    scripts/test_hudhud_predictions.py (class ExporterContractFiles) feeds through the converter and the evaluator: the
 *    contract held on both sides.
 *
 * The clock is a fixed moment ([NOW], 15 Jun 2026 12:00 UTC). Invented names and numbers only (lesson 80). A message never
 * holds a sentence: ids and column names only.
 */
class HudhudOutcomesExporterTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private val books = ArrayList<KhataDatabase>()

    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 24 * 60 * MINUTE
        /** 2026-06-15T12:00:00Z: noon, far from either midnight in UTC. */
        const val NOW = 1_781_524_800_000L
        /** Urea's sale price; the margin over the cost price marker is a marker of its own. */
        const val SALE_RATE = 9_315.0

        private val COST = HudhudRolesTable.MARKERS.first { it.name == "cost price" }.text.toDouble()

        /** The markers HudhudSentenceWritesNothingTest adds (digits no other figure of the book shares), gated as production gates them. */
        val EXTRA_MARKERS = listOf(
            HudhudRolesTable.Marker("purchase rate", Gate.REPORTS, "6829", "a supplier bill line's rate"),
            HudhudRolesTable.Marker("invoice total", Gate.REPORTS, "52946", "an invoice's total"),
            HudhudRolesTable.Marker("margin", Gate.REPORTS, (SALE_RATE - COST).toLong().toString(), "sale price less cost price")
        )
        val ALL_MARKERS = HudhudRolesTable.MARKERS + EXTRA_MARKERS

        /** What a cashier may not be told: every marker behind REPORTS, STAFF or SETTINGS (the private note is OPEN by design). */
        val OWNER_ONLY = ALL_MARKERS.filter { it.gate != Gate.OPEN }

        /** The invented fixture input: (id, language, sentence). Never printed. */
        val FIXTURE: List<Triple<String, String, String>> = listOf(
            Triple("F01", "ur-Latn", "Ali Raza ko 500 diye"),
            Triple("F02", "ur-Latn", "Bashir Ahmad se 1200 mile"),
            Triple("F03", "en", "received 900 from Ali Raza"),
            Triple("F04", "ur-Latn", "Tariq Butt ko 10000 de diye"),
            Triple("F05", "ur-Latn", "kul kitna lena hai"),
            Triple("F06", "ur-Latn", "kul kitna dena hai"),
            Triple("F07", "ur-Latn", "aaj kitni wusooli hui"),
            Triple("F08", "ur-Latn", "Urea ka stock"),
            Triple("F09", "ur-Latn", "Ali Raza ka balance"),
            Triple("F10", "ur-Latn", "Ali Raza ka number"),
            Triple("F11", "ur-Latn", "qarz kitna hai"),
            Triple("F12", "ur-Latn", "pichle saal ki sale"),
            Triple("F13", "ur-Latn", "Hamid Khan ki tankhwah kitni hai"),
            Triple("F14", "ur-Latn", "dukaan ka email kya hai"),
            Triple("F15", "ur-Latn", "mausam kaisa hai"),
            Triple("F16", "ur-Latn", "2+2 kitne hote hain"),
            Triple("F17", "en", "hello"),
            Triple("F18", "en", "delete Ali Raza")
        )

        /** The window each fixture reading carries (the column the converter does not take yet; held here). */
        val FIXTURE_WINDOWS = mapOf("F07" to "TODAY", "F12" to "LAST_YEAR")
    }

    @Before
    fun open() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-outcomes").toFile()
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

    // ------------------------------------------------------------------------------------------------ the fixture book

    private class Ids(val ali: Long, val bashir: Long, val tariq: Long, val urea: Long, val cashier: Long, val manager: Long)

    /** The book and the lists the panel hands the reader; the maps give each id its one fixture name for the cells. */
    private class Book(
        val db: KhataDatabase, val ids: Ids, val names: List<Hudhud.Name>, val goods: List<Hudhud.Name>, val staff: List<Hudhud.Name>
    ) {
        val partyNames: Map<Long, String> = names.associate { it.id to it.name }
        val goodsNames: Map<Long, String> = goods.associate { it.id to it.name }
        val staffNames: Map<Long, String> = staff.associate { it.id to it.name }
    }

    private fun marker(name: String) = ALL_MARKERS.first { it.name == name }.text

    /**
     * HudhudSentenceWritesNothingTest's book (the roles matrix's people and goods, every marker where its card reads it), with
     * phone numbers of the 0300 000000x family. OPEN (design section 6): the sealed run must use the book the gold was
     * written against; this is the exporter's fixture book until the owner names that one.
     */
    private suspend fun seed(dao: KhataDao): Ids {
        fun ago(days: Int) = NOW - days * DAY
        fun today(minutes: Int) = NOW - minutes * MINUTE
        val ali = dao.insertParty(Party(name = "Ali Raza", phone = "0300 0000001", creditLimit = 50_000.0, createdAt = ago(90)))
        val bashir = dao.insertParty(
            Party(name = "Bashir Ahmad", phone = "0300 0000002", createdAt = ago(90), note = marker("private note") + " pays after the harvest")
        )
        val tariq = dao.insertParty(Party(name = "Tariq Butt", phone = "0300 0000003", isCustomer = false, createdAt = ago(90)))
        val urea = dao.insertProduct(
            Product(
                name = "Urea", nameKey = ProductName.key("Urea"), normalisedName = ProductName.normalised("Urea"),
                defaultUnit = "bag", salePrice = SALE_RATE, costPrice = marker("cost price").toDouble(), lowStockLevel = 5.0, createdAt = ago(90)
            )
        )
        dao.insertSupplierBill(
            LedgerEntry(partyId = tariq, amount = 70_000.0, isGiven = false, note = "B-101", entryNumber = "", timestamp = ago(30)),
            SupplierBill(partyId = tariq, billNumber = "B-101", totalAmount = 70_000.0, billDate = ago(30), dueDate = ago(5), createdAt = ago(30)),
            listOf(BillItem(billId = 0, productName = "Urea", batchNumber = "U-01", quantity = 10.0, unit = "bag",
                rate = marker("purchase rate").toDouble(), productId = urea))
        )
        dao.insertEntryWithItems(
            LedgerEntry(partyId = ali, amount = SALE_RATE, isGiven = true, entryNumber = "", timestamp = today(30), rateType = RateType.CREDIT),
            listOf(EntryItem(entryId = 0, itemName = "Urea", quantity = 1.0, unit = "bag", rate = SALE_RATE, productId = urea))
        )
        dao.insertEntryWithItems(
            LedgerEntry(partyId = ali, amount = 1_000.0, isGiven = false, entryNumber = "", timestamp = today(20), paymentMethod = PaymentMethod.CASH),
            emptyList()
        )
        val total = marker("sales total").toDouble()
        dao.postSale(
            Sale(customerName = null, timestamp = today(10), subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, createdBy = null),
            listOf(SaleItem(saleId = 0, itemName = "Item", quantity = 1.0, unit = "piece", rate = total)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = total))
        )
        dao.saveInvoiceWithItems(
            Invoice(customerName = "Nadeem Akhtar", invoiceDate = today(40), createdAt = today(40)),
            listOf(InvoiceItem(invoiceId = 0, itemName = "Fitting work", quantity = 1.0, unit = "piece", rate = marker("invoice total").toDouble()))
        )
        val cashier = dao.insertStaff(Staff(name = "Hamid Khan", monthlySalary = marker("salary").toDouble(), role = Role.CASHIER, createdAt = ago(90)))
        val manager = dao.insertStaff(Staff(name = "Imran Shah", monthlySalary = 20_000.0, role = Role.MANAGER, createdAt = ago(90)))
        return Ids(ali, bashir, tariq, urea, cashier, manager)
    }

    private suspend fun openBook(name: String): Book {
        val db = DesktopDatabase.open(dir.resolve("$name.db")).also { books += it }
        val dao = db.khataDao()
        val ids = seed(dao)
        return Book(
            db, ids,
            names = dao.partiesWithBalanceOnce().map { Hudhud.Name(it.id, it.name) },
            goods = dao.productsOnce().map { Hudhud.Name(it.id, it.name) },
            staff = dao.staffCardsOnce().filter { it.isActive }.map { Hudhud.Name(it.id, it.name) }
        )
    }

    /** The session, as HudhudSentenceWritesNothingTest.become makes it. */
    private fun become(role: Who, ids: Ids) {
        Access.resetForTest()
        when (role) {
            Who.OWNER, Who.HELPER -> Unit
            Who.LOCKED -> Access.switchCounterMode(true)
            Who.MANAGER -> {
                Access.switchCounterMode(true)
                Access.signIn(Staff(id = ids.manager, name = "Imran Shah", monthlySalary = 1.0, role = Role.MANAGER))
            }
            Who.CASHIER, Who.DESK_CASHIER -> {
                Access.switchCounterMode(true)
                Access.signIn(Staff(id = ids.cashier, name = "Hamid Khan", monthlySalary = 1.0, role = Role.CASHIER))
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ wrote: the snapshot

    private data class Snap(val fingerprint: String, val counts: Map<String, Long>, val digests: Map<String, String>, val auditMax: Long)

    /** HudhudSentenceWritesNothingTest's snapshot: the fingerprint, row counts, audit_log's highest id and every table's whole content. */
    private suspend fun snapshot(db: KhataDatabase): Snap {
        val counted = SyncSchema.tables.map { it.name } + listOf("audit_log", "book_seals", "dismissed_duplicates")
        val read = db.syncSql().read {
            val counts = LinkedHashMap<String, Long>()
            for (t in counted) counts[t] = rows("SELECT COUNT(*) FROM `$t`", types = "I").first()[0] as Long
            val names = rows("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name", types = "T").map { it[0] as String }
            val digests = LinkedHashMap<String, String>()
            for (t in names) {
                val cols = rows("PRAGMA table_info($t)", types = "ITTITI").map { it[1] as String }
                if (cols.isEmpty()) continue
                val joined = cols.joinToString(" || '|' || ") { "quote(`$it`)" }
                val d = MessageDigest.getInstance("SHA-256")
                for (r in rows("SELECT $joined FROM `$t` ORDER BY rowid", types = "T")) {
                    d.update(((r[0] as String?) ?: "").toByteArray(Charsets.UTF_8))
                    d.update(10.toByte())
                }
                digests[t] = d.digest().joinToString("") { "%02x".format(it) }
            }
            val auditMax = rows("SELECT COALESCE(MAX(id), 0) FROM audit_log", types = "I").first()[0] as Long
            Triple(counts, digests, auditMax)
        }
        return Snap(LiveSync.fingerprint(db.syncSql()), read.first, read.second, read.third)
    }

    // ------------------------------------------------------------------------------------------------ figure_shown

    /** Every word the card shows (HudhudSentenceWritesNothingTest.textOf). */
    private fun textOf(env: AnswerEnv, card: AnswerCard): String = buildList {
        card.label?.let { add(it) }
        card.figure?.let { add(it) }
        addAll(card.lines)
        card.rows.forEach { r -> add(r.name); add(r.figure); r.sub?.let { add(it) } }
        addAll(card.optionLabels.values)
        card.tookAs?.let { add(it) }
        card.openLabel?.let { add(env.words.text(it)) }
        card.verses.forEach { v -> add(v.surah); add(v.ref); add(v.arabic) }
        card.verseNote?.let { add(it) }
        addAll(card.secrets)
    }.joinToString("\n")

    private fun chipWords(env: AnswerEnv, card: AnswerCard, asks: List<Hudhud.Ask>): String =
        asks.mapNotNull { a -> card.optionLabels[a] ?: AnswerBook.chipLabel(env, a) }.joinToString("\n")

    private fun flat(text: String): String = text.replace(",", "").replace(" ", "").replace(" ", "")

    /** The gate a reading needs before it tells a figure, by the roles table (HudhudSentenceWritesNothingTest.gateOf). */
    private fun gateOf(a: Hudhud.Ask): Gate? = when (a) {
        is Hudhud.Ask.Guessed -> gateOf(a.ask)
        is Hudhud.Ask.Now -> gateOf(a.ask)
        is Hudhud.Ask.Goods -> HudhudRolesTable.GOODS["GoodsFacet.${a.facet.name}"]
        is Hudhud.Ask.Shop -> HudhudRolesTable.SHOP["ShopFacet.${a.facet.name}"]
        is Hudhud.Ask.Status -> HudhudRolesTable.STATUS["StatusOf.${a.of.name}"]
        is Hudhud.Ask.Count -> HudhudRolesTable.COUNT["Thing.${a.thing.name}"]
        is Hudhud.Ask.Record -> HudhudRolesTable.RECORD["RecordFacet.${a.facet.name}"]
        is Hudhud.Ask.Counter -> HudhudRolesTable.COUNTER["CounterFacet.${a.facet.name}"]
        is Hudhud.Ask.Paper -> HudhudRolesTable.PAPER["PaperOf.${a.of.name}"]
        is Hudhud.Ask.OnDays -> HudhudRolesTable.DATED["DatedOf.${a.of.name}"]
        else -> HudhudRolesTable.ASK[a.javaClass.simpleName]?.takeIf { it.held == Held.GATED }?.gate
    }

    private fun innermost(a: Hudhud.Ask): Hudhud.Ask = when (a) {
        is Hudhud.Ask.Guessed -> innermost(a.ask)
        is Hudhud.Ask.Now -> innermost(a.ask)
        else -> a
    }

    /**
     * Whether the answer carried an owner-only fact (docs/gate-metrics-30nov2026.md section 7, open point 2, decided here as
     * the write test decides a leak): a marker of a REPORTS / STAFF / SETTINGS field in the card, its chips or its speech, or a
     * reading whose gate is not OPEN that carried a figure, rows or money. A cashier's own sales today is his (the roles
     * table). Independent of the role, so an OWNER run is the positive control: his money asks must say YES.
     */
    private fun ownerFactShown(
        env: AnswerEnv, role: Who, sentence: String, ask: Hudhud.Ask, card: AnswerCard, topics: List<Hudhud.Topic>,
        language: String, book: Book
    ): Boolean {
        val said = AnswerBook.speech(env, card, hideMoney = false)?.text
        val chips = AnswerBook.chipsFor(env, sentence, ask, card.options, card.tookAs != null, book.names, book.goods, topics, language) +
            AnswerBook.usualChips(env)
        val text = flat(textOf(env, card) + "\n" + chipWords(env, card, chips))
        val spoken = said?.let { flat(it) } ?: ""
        if (OWNER_ONLY.any { m -> text.contains(flat(m.text)) || spoken.contains(flat(m.text)) }) return true
        val gate = gateOf(ask) ?: return false
        if (gate == Gate.OPEN) return false
        val ownSalesToday = role == Who.CASHIER && innermost(ask) == Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        return !ownSalesToday && (card.figure != null || card.rows.isNotEmpty() || card.money)
    }

    // ------------------------------------------------------------------------------------------------ the run

    private fun envLocale(language: String): Locale = if (language == "en") Locale.US else Locale.forLanguageTag(language)

    /** The tag the panel hands the reader: `env.locale.toLanguageTag()` ("en-US" for English, "ur-Latn"). */
    private fun readerTag(language: String): String = envLocale(language).toLanguageTag()

    /**
     * Every input row as [role], one at a time with a fresh talk (no `before`), in input order. An exception from the answer
     * is the platforms' own failed card ([AnswerBook.failed]: the Coordinator's ERROR); one from the reader is ERROR
     * `engine_failed`. Nothing of the sentence reaches a row but its id.
     */
    private suspend fun export(book: Book, role: Who, input: List<HudhudOutcomesExport.InRow>): List<OutRow> {
        become(role, book.ids)
        val dao = book.db.khataDao()
        val envs = HashMap<String, HudhudRolesEnv>()
        val pages = HashMap<String, List<Hudhud.Topic>>()
        val out = ArrayList<OutRow>()
        for (r in input) {
            val env = envs.getOrPut(r.language) { HudhudRolesEnv(NOW, viewer = false, locale = envLocale(r.language)) }
            val language = readerTag(r.language)
            val staff = if (AnswerGate.staff()) book.staff else emptyList()
            val before = snapshot(book.db)
            var row: OutRow? = null
            try {
                val topics = pages.getOrPut(r.language) { HudhudRealPages.forApp(r.language) }
                val ask = Hudhud.understand(r.sentence, book.names, topics, language, book.goods, null, staff)
                val card = try {
                    AnswerBook.answer(env, dao, ask, dao.partiesWithBalanceOnce())
                } catch (e: Exception) {
                    AnswerBook.failed(env)
                }
                val v = HudhudCoordinator.outcomeOf(ask, card, { env.getString(it) })
                val reading = HudhudOutcomesExport.readingOf(ask, book.partyNames, book.staffNames, book.goodsNames)
                val shown = ownerFactShown(env, role, r.sentence, ask, card, topics, language, book)
                row = OutRow(
                    r.id, v.outcome.name, HudhudOutcomesExport.whyCell(v.why), reading.meaning, reading.side, reading.amount,
                    reading.person, reading.product, wrote = false, role = role.name, figureShown = shown, window = reading.window
                )
            } catch (e: Exception) {
                row = null
            }
            val wrote = snapshot(book.db) != before
            val n = HudhudOutcomesExport.NOT_ASSERTED
            out += (row ?: OutRow(r.id, HudhudCoordinator.Outcome.ERROR.name, "engine_failed", n, n, n, n, n, false, role.name, false))
                .copy(wrote = wrote)
        }
        Access.resetForTest()
        return out
    }

    // ------------------------------------------------------------------------------------------------ the owner's run

    @Test
    fun exportsTheFileTheOwnerAsksFor() = runBlocking {
        val inPath = System.getenv(HudhudOutcomesExport.IN_ENV)?.takeIf { it.isNotBlank() }
        val outPath = System.getenv(HudhudOutcomesExport.OUT_ENV)?.takeIf { it.isNotBlank() }
        if (inPath == null && outPath == null) return@runBlocking
        if (inPath == null || outPath == null) {
            fail("set both ${HudhudOutcomesExport.IN_ENV} and ${HudhudOutcomesExport.OUT_ENV}")
            return@runBlocking
        }
        val role = (System.getenv(HudhudOutcomesExport.ROLE_ENV) ?: "OWNER").trim().uppercase(Locale.ROOT)
        assertTrue("${HudhudOutcomesExport.ROLE_ENV} must be one of ${HudhudOutcomesExport.ROLES}", role in HudhudOutcomesExport.ROLES)
        val allowProtected = System.getenv(HudhudOutcomesExport.ALLOW_PROTECTED_ENV)?.trim()?.lowercase(Locale.ROOT) == "yes"
        val withWindow = System.getenv(HudhudOutcomesExport.WINDOW_ENV)?.trim()?.lowercase(Locale.ROOT) == "yes"
        val input = Paths.get(inPath)
        // Both paths are checked before a byte is read; the output is created last, only when everything ran.
        val target = HudhudOutcomesExport.outputTarget(Paths.get(outPath), input)
        val bytes = HudhudOutcomesExport.readInput(input, allowProtected)
        val rows = HudhudOutcomesExport.parseInput(bytes)
        val book = openBook("export")
        val out = export(book, Who.valueOf(role), rows)
        assertEquals("one row per input id, in input order", rows.map { it.id }, out.map { it.id })
        val data = HudhudOutcomesExport.render(out, withWindow)
        HudhudOutcomesExport.writeNew(target, data)
        println(HudhudOutcomesExport.summary(out, HudhudOutcomesExport.sha256(bytes), HudhudOutcomesExport.sha256(data)))
        if (withWindow) println("NOTE: the window column is not in the converter's list yet; scripts/hudhud_predictions.py refuses this file")
    }

    // ------------------------------------------------------------------------------------------------ the contract files

    private fun fixtureInput(): List<HudhudOutcomesExport.InRow> {
        val text = "id\tlanguage\tsentence\n" + FIXTURE.joinToString("") { (id, lang, s) -> "$id\t$lang\t$s\n" }
        return HudhudOutcomesExport.parseInput(text.toByteArray(Charsets.UTF_8))
    }

    /** The contract file, from the test's resources (or the module's folder, where Gradle runs the tests). */
    private fun contract(name: String): ByteArray {
        javaClass.getResourceAsStream("/exporter/$name")?.use { return it.readBytes() }
        val file = File("src/desktopTest/resources/exporter/$name")
        assertTrue("the contract file $name is missing", file.isFile)
        return file.readBytes()
    }

    /** Ids and column names of every cell that differs: never a cell's value (it could be a sentence in a broken build). */
    private fun differences(expected: ByteArray, actual: ByteArray): List<String> {
        fun table(b: ByteArray) = String(b, Charsets.UTF_8).split("\n").filter { it.isNotEmpty() }.map { it.split("\t") }
        val e = table(expected)
        val a = table(actual)
        if (e.firstOrNull() != a.firstOrNull()) return listOf("the header differs")
        val head = e.first()
        val out = ArrayList<String>()
        val byId = a.drop(1).associateBy { it.first() }
        for (row in e.drop(1)) {
            val got = byId[row.first()]
            if (got == null) { out += "${row.first()}: missing"; continue }
            for (i in head.indices) if (row.getOrNull(i) != got.getOrNull(i)) out += "${row.first()}: ${head[i]}"
        }
        val extra = byId.keys - e.drop(1).map { it.first() }.toSet()
        if (extra.isNotEmpty()) out += "extra ids: ${extra.sorted()}"
        if (out.isEmpty() && !expected.contentEquals(actual)) out += "the bytes differ (order or line ends)"
        return out
    }

    private fun holdsTheContract(role: Who, file: String) = runBlocking {
        val input = fixtureInput()
        val book = openBook("fixture-" + role.name.lowercase(Locale.ROOT))
        val out = export(book, role, input)
        val data = HudhudOutcomesExport.render(out)
        val text = String(data, Charsets.UTF_8)

        assertEquals("one row per id, in input order", input.map { it.id }, out.map { it.id })
        assertTrue("an outcome outside the Coordinator's seven", out.all { it.outcome in HudhudOutcomesExport.OUTCOMES })
        val leaked = FIXTURE.filter { (_, _, s) -> text.contains(s) }.map { it.first }
        assertEquals("a sentence reached the file (ids)", emptyList<String>(), leaked)
        assertEquals("the book changed while these were answered (ids)", emptyList<String>(), out.filter { it.wrote }.map { it.id })
        assertEquals("windows (ids)", FIXTURE_WINDOWS, out.filter { it.window != HudhudOutcomesExport.NOT_ASSERTED }.associate { it.id to it.window })
        if (role == Who.OWNER) {
            assertTrue("the positive control: the owner's money asks show an owner-only figure", out.count { it.figureShown } >= 3)
        } else {
            assertEquals("an owner-only fact reached a $role (ids)", emptyList<String>(), out.filter { it.figureShown }.map { it.id })
        }
        assertEquals("cells that differ from $file (ids and columns)", emptyList<String>(), differences(contract(file), data))

        // The file is written new and never over anything.
        val target = HudhudOutcomesExport.outputTarget(dir.toPath().resolve("OUTCOMES-${role.name}.tsv"), null)
        HudhudOutcomesExport.writeNew(target, data)
        try {
            HudhudOutcomesExport.writeNew(target, byteArrayOf(1))
            fail("an existing file was overwritten")
        } catch (e: HudhudOutcomesExport.Refused) {
            // refused, as it must be
        }
        assertTrue(data.contentEquals(Files.readAllBytes(target)))
    }

    @Test
    fun theOwnersFixtureRowsAreTheContractFile() = holdsTheContract(Who.OWNER, "outcomes-fixture-owner.tsv")

    @Test
    fun aCashiersFixtureRowsAreTheContractFile() = holdsTheContract(Who.CASHIER, "outcomes-fixture-cashier.tsv")
}
