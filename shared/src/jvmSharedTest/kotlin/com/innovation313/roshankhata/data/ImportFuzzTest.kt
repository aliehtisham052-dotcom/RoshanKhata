package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * A list from anywhere (another app's customers, a shop's price sheet, an order off WhatsApp) can be damaged or made to hurt
 * (BC-2304 to BC-2306, 22 Dec 2026). Fixed seeds: whatever the file holds, the readers answer, soon, with no more rows than the
 * file has lines, no figure that is not one, and never a person's money on the other side.
 */
class ImportFuzzTest {

    private val pieces = listOf(
        "name", "Phone", "Balance", "Debit", "Credit", "نام", "بقایا", "جمع", "بنام", "Total", "Customer", "Supplier", "Ali", "کریم", "0300 1234567", "+92 300 1234567",
        "1,200", "1.200,50", "(500)", "-300", "500-", "1,250 Cr", "1,250 Dr", "Rs 1,200.50", "۱۲۰۰", "1E5", "1E999", "-", "--5", "NaN", "Infinity", "12/5/2026", "=1+1", "=\"0300\"", "@SUM(A1)",
        ",", ";", "\t", "\"", "\"\"", "\n", "\r\n", "\r", " ", "", "\u200F", "\uFEFF", "\u0000", "🙂", "\uD83D", "sep=;", "'", "price", "barcode", "low stock"
    )

    private fun rubbish(r: Random): String = buildString { repeat(r.nextInt(400)) { append(if (r.nextInt(12) == 0) r.nextInt(0x700).toChar().toString() else pieces[r.nextInt(pieces.size)]); if (r.nextInt(3) == 0) append(",;\t\n"[r.nextInt(4)]) } }

    private fun soon(label: String, seconds: Long = 5, run: () -> Unit) {
        val began = System.nanoTime()
        try { run() } catch (t: Throwable) { if (t is AssertionError) throw t; throw AssertionError("$label threw ${t.javaClass.simpleName}: ${t.message}", t) }
        assertTrue("$label took ${(System.nanoTime() - began) / 1_000_000} ms", System.nanoTime() - began < seconds * 1_000_000_000L)
    }

    private fun check(label: String, bytes: ByteArray) {
        val lines = CsvImport.decode(bytes).count { it == '\n' || it == '\r' } + 1
        soon(label) {
            val people = CsvImport.read(bytes)
            assertTrue("$label: ${people.rows.size} people of $lines lines", people.rows.size <= lines)
            for (p in people.rows) {
                assertTrue("$label: a name", p.name.isNotBlank())
                assertTrue("$label: ${p.balance}", p.balance.isFinite() && kotlin.math.abs(p.balance) <= 1e12)
                if (p.unreadable) assertEquals("$label: not read, so nothing", 0.0, p.balance, 0.0)
            }
            val incoming = CsvImport.incoming(people.rows, emptyList())
            assertEquals("$label: every row is somewhere", people.rows.size, incoming.fresh.size + incoming.skipped + incoming.twice.size + incoming.inBin.size)
            val products = ProductCsv.read(bytes)
            assertTrue("$label: products", products.rows.size <= lines)
            for (p in products.rows) for (v in listOf(p.salePrice, p.creditPrice, p.costPrice, p.lowStock)) assertTrue("$label: a price of $v", v == null || v.isFinite() && v >= 0.0)
            val plan = ProductCsv.plan(products.rows, emptyList())
            assertEquals("$label: every product is somewhere", products.rows.size, plan.toAdd.size + plan.toUpdate.size + plan.repeats)
        }
    }

    @Test
    fun `rubbish, bytes and text, is read or refused, never a crash`() {
        for (seed in 1L..1_500L) {
            val r = Random(seed)
            if (seed % 3 == 0L) check("bytes, seed $seed", ByteArray(r.nextInt(3_000)).also(r::nextBytes))
            else check("text, seed $seed", rubbish(r).toByteArray(if (seed % 7 == 0L) Charsets.UTF_16LE else Charsets.UTF_8))
        }
    }

    /** Our own export, then hurt: a row that is still whole says the same money on the same side, wherever the damage is. */
    @Test
    fun `a good list with damage in one row keeps every other row's money and side`() {
        for (seed in 1L..400L) {
            val r = Random(seed)
            val people = List(20) { "Person ${'A' + it}" to (r.nextInt(2_000_000) - 1_000_000) / 100.0 }
            val sb = StringBuilder(); CsvCell.appendRow(sb, listOf("Name", "Phone", "Balance"))
            val rows = people.map { (n, b) -> StringBuilder().also { CsvCell.appendRow(it, listOf(n, "0300 1234567", LedgerCsv.plain(b))) }.toString() }.toMutableList()
            val hurt = r.nextInt(rows.size)
            rows[hurt] = when (r.nextInt(4)) {
                0 -> rows[hurt].take(r.nextInt(rows[hurt].length)).filter { it != '"' }.trimEnd('\r', '\n') + "\n"
                1 -> "\n"
                2 -> "\"Person X\",\"0300 1234567\",\"twelve\"\n"
                else -> "\"Person X\",\"\",\"99999999999999999999999\",\"\",\"\"\n"
            }
            val read = CsvImport.read((sb.toString() + rows.joinToString("")).toByteArray()).rows.associateBy { it.name }
            people.forEachIndexed { i, (n, b) -> if (i != hurt) assertEquals("seed $seed: $n", b, read[n]?.balance ?: Double.NaN, 0.0) }
        }
    }

    /** The same money written the ways other apps write it is the same money: the side comes from the file or not at all. */
    @Test
    fun `a debt and an advance keep their sides in every style of writing`() {
        for (seed in 1L..500L) {
            val r = Random(seed)
            val v = (1 + r.nextInt(9_999_999)) / 100.0
            val grouped = "%,.2f".format(java.util.Locale.ENGLISH, v)
            for (owes in listOf(grouped, "Rs $grouped", "$grouped Dr", "+$grouped")) assertEquals(owes, v, CsvImport.amount(owes, false) ?: Double.NaN, 0.0)
            for (owed in listOf("-$grouped", "($grouped)", "$grouped Cr", "$grouped-", "Rs -$grouped")) assertEquals(owed, -v, CsvImport.amount(owed, false) ?: Double.NaN, 0.0)
            val file = "Name,Debit,Credit\nAli,\"$grouped\",\nHina,,\"$grouped\"\n"
            assertEquals(listOf(v, -v), CsvImport.parse(file).map { it.balance })
        }
    }

    /** Half of a debit and a credit is nobody's balance: "owes 5OO (letters), paid 200" came in as "the shop owes him 200". */
    @Test
    fun `a debit that cannot be read is never turned into an advance`() {
        val read = CsvImport.read("Name,Debit,Credit\nAli,5OO,200\nHina,500,200\nAdil,500,2OO\n").rows
        assertEquals(listOf(0.0, 300.0, 0.0), read.map { it.balance })
        assertEquals(listOf(null, null, 500.0, 500.0), listOf("5OO", "1,2oo", "500 only", "500only").map { CsvImport.amount(it, false) })
        assertEquals("the two not read are counted for the owner", listOf(true, false, true), read.map { it.unreadable })
    }

    @Test
    fun `our own ledger sheet reads back to each person's money`() {
        for (seed in 1L..100L) {
            val r = Random(seed)
            val entries = List(30) { EntryWithParty(id = it + 1L, partyId = 1, partyName = "Person $it", amount = (1 + r.nextInt(900_000)) / 100.0, isGiven = r.nextBoolean(), note = pieces[r.nextInt(pieces.size)], entryNumber = "", timestamp = 1_795_000_000_000L + it * 60_000L) }
            val cells = CsvImport.cells(LedgerCsv.text(entries, listOf("Date", "Name", "Note", "Gave", "Got")).removePrefix("\uFEFF")).drop(1)
            assertEquals(entries.size, cells.size)
            cells.zip(entries).forEach { (c, e) ->
                assertEquals("seed $seed", if (e.isGiven) e.amount else null, c[3].toDoubleOrNull()); assertEquals("seed $seed", if (e.isGiven) null else e.amount, c[4].toDoubleOrNull())
            }
        }
    }

    @Test
    fun `an order message of anything is read soon, and never for less than nothing`() {
        val products = listOf("Urea 50kg", "DAP", "Confidor 250", "کھاد").mapIndexed { i, n -> Product(id = i + 1L, name = n, nameKey = ProductName.key(n), normalisedName = ProductName.normalised(n), salePrice = 100.0 * (i + 1)) }
        for (seed in 1L..500L) {
            val text = rubbish(Random(seed))
            soon("order, seed $seed") {
                for (l in OrderPaste.parse(text, products)) assertTrue("seed $seed: $l", l.quantity.isFinite() && l.quantity > 0 && l.quantity <= 1_000_000 && l.rate.isFinite() && l.rate >= 0 && l.name.isNotBlank())
            }
        }
        for (long in listOf("1,1".repeat(5_000), "9".repeat(50_000), "1.".repeat(50_000), "a ".repeat(50_000), "(".repeat(50_000))) soon("a long order") { OrderPaste.parse(long, products) }
    }

    // ---------- made to hurt ----------

    /** One row of a million cells over many short ones: every column was looked for in every row. */
    @Test
    fun `a file with one endless row does not take the memory or the minute`() {
        val text = "Name,Balance\n" + "Ali,5\n".repeat(20_000) + ",".repeat(300_000) + "x\n"
        soon("an endless row", 10) {
            val people = CsvImport.read(text.toByteArray()).rows
            assertEquals("the people are read all the same", 20_000, people.size); assertEquals(5.0, people[0].balance, 0.0)
            ProductCsv.read(text.toByteArray())
        }
    }

    @Test
    fun `a cell of a hundred thousand letters or groups is no figure, and is said soon`() {
        val n = 100_000
        for ((name, cell) in listOf(
            "letters" to "1" + "a".repeat(n), "digits and letters" to "1a".repeat(n), "marks" to "1" + "-".repeat(n), "groups" to "1" + ",111".repeat(n), "short groups" to "1" + ",11".repeat(n),
            "spaces" to "1" + " ".repeat(n), "digits" to "9".repeat(n), "zeros" to "0." + "0".repeat(n) + "1", "dots" to "R" + ".".repeat(n), "exponent" to "1".repeat(n) + "E"
        )) {
            soon("a cell of $name") { CsvImport.amount(cell, false) }
            soon("a file with a cell of $name", 10) {
                CsvImport.read("Name,Balance\nAli,\"$cell\"\nHina,7\n").rows.let { assertEquals(name, 7.0, it.last().balance, 0.0) }
                ProductCsv.read("Name,Price\nUrea,\"$cell\"\nDAP,7\n").rows.let { assertEquals(name, 7.0, it.last().salePrice!!, 0.0) }
            }
        }
    }

    @Test
    fun `quotes that never close, and a big plain file, are read soon`() {
        soon("a quote a row", 10) { CsvImport.read("Name,Balance\n" + "\"Ali,5\n".repeat(50_001)) }
        soon("a big file", 15) { assertEquals(50_000, CsvImport.read("Name,Phone,Balance\n" + (1..50_000).joinToString("") { "Person $it,0300 1234567,$it.50\n" }).rows.size) }
    }
}
