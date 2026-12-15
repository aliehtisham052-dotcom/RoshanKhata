package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal

/**
 * BC-1312 and BC-1313 (15 Dec 2026, batch F2): the returns cards' tallies, worked by hand with invented returns. The real-database tests are in
 * AnswerFiguresReturnsTest (Room, CI only); this file runs in the shared harness.
 */
class ReturnTalliesTest {

    /** [lineTotal] is the line's own total worked by hand (quantity x the paid rate, to the paisa), as [ReturnGoodsLine.priced] makes it with SaleMath. */
    private fun line(ret: Long, id: Long, no: Int, name: String, qty: Double, lineTotal: Double, total: Double, unit: String? = "bag") =
        ReturnTallies.Priced(returnId = ret, lineId = id, lineNo = no, name = name, unit = unit, quantity = qty, lineTotal = lineTotal, returnTotal = total)

    private fun dec(vararg v: Double): Double = v.fold(BigDecimal.ZERO) { s, x -> s.add(BigDecimal.valueOf(x)) }.toDouble()

    /**
     * Bilal's ticket of 3 bags at 100.00 less 20.00 (280.00, a bag paid 93.3333): two single-bag returns of 93.33 each, then the last bag, which credits what
     * is left of the ticket, 280.00 - 186.66 = 93.34. Before: the goods card said 186.67 after two returns (2 x 93.3333) where the returns card said 186.66.
     */
    @Test fun `the goods of a return are worth what the return credited`() {
        val paid = 93.33 // 1 x 93.3333, to the paisa
        val two = ReturnTallies.goods(listOf(line(1, 11, 0, "Urea", 1.0, paid, 93.33), line(2, 12, 0, "Urea", 1.0, paid, 93.33)))
        assertEquals(listOf(93.33, 93.33), two.map { it.worth })
        assertEquals("two returns of 93.33", 186.66, dec(*two.map { it.worth }.toDoubleArray()), 0.0)
        val three = ReturnTallies.goods(listOf(line(1, 11, 0, "Urea", 1.0, paid, 93.33), line(2, 12, 0, "Urea", 1.0, paid, 93.33),
            line(3, 13, 0, "Urea", 1.0, paid, 93.34)))
        assertEquals("the last bag takes the remainder", listOf(93.33, 93.33, 93.34), three.map { it.worth })
        assertEquals("3 bags worth the ticket", 280.0, dec(*three.map { it.worth }.toDoubleArray()), 0.0)
        val tally = HudhudCounter.tallyGoods(three)
        assertEquals(1, tally.size)
        assertEquals(3.0, tally.single().qty, 0.0)
        assertEquals(280.0, tally.single().worth, 1e-9)
    }

    /**
     * Shazia's ticket of Urea, Seed and Spray at 100.00 each less 100.00 (200.00, each paid 66.6667) comes back whole in one return of 200.00. Each line alone
     * is 66.67 (200.01 for three); the last line on the return (by its place, whatever order the rows are read in) takes 200.00 - 133.34 = 66.66.
     */
    @Test fun `a return's lines add to its total, the last line taking the remainder`() {
        val paid = 66.67 // 1 x 66.6667, to the paisa
        val rows = listOf(line(7, 73, 2, "Spray", 1.0, paid, 200.0, "bottle"), line(7, 71, 0, "Urea", 1.0, paid, 200.0), line(7, 72, 1, "Seed", 1.0, paid, 200.0))
        val worth = ReturnTallies.goods(rows).associate { it.name to it.worth }
        assertEquals(66.67, worth.getValue("Urea"), 0.0)
        assertEquals(66.67, worth.getValue("Seed"), 0.0)
        assertEquals("the third line on the return", 66.66, worth.getValue("Spray"), 0.0)
        assertEquals(200.0, dec(*worth.values.toDoubleArray()), 0.0)
        // Two lines with the same place: the row id decides, as the return's own order.
        val tie = ReturnTallies.goods(listOf(line(8, 82, 0, "B", 1.0, paid, 133.33), line(8, 81, 0, "A", 1.0, paid, 133.33)))
        assertEquals(listOf(66.66, 66.67), listOf(tie.first { it.name == "B" }.worth, tie.first { it.name == "A" }.worth))
        // A return with no receipt: its lines are its total already; nothing moves.
        val plain = ReturnTallies.goods(listOf(line(9, 91, 0, "Pin", 2.0, 60.0, 5_060.50), line(9, 92, 1, "Cap", 1.0, 5_000.50, 5_060.50)))
        assertEquals(listOf(60.0, 5_000.50), plain.map { it.worth })
    }

    /** The reasons counted in SQL by spelling, then joined, say what the card said when it tallied the returns one by one ([HudhudCounter.tallyReasons]). */
    @Test fun `the reasons joined from the SQL counts are the reasons tallied one by one`() {
        val spellings = listOf("Damaged", "damaged ", "DAMAGED", "Wrong item", "wrong  item", "", "Torn", "Expired")
        val rnd = java.util.Random(1215)
        data class R(val id: Long, val at: Long, val reason: String, val total: Double)
        repeat(40) { round ->
            val rows = (1..(5 + rnd.nextInt(60))).map { i ->
                R(i.toLong(), 1_000L * rnd.nextInt(50), spellings[rnd.nextInt(spellings.size)], (1 + rnd.nextInt(500_000)) / 100.0)
            }
            // The card's old read: newest first (time, then id), one pair a return.
            val one = HudhudCounter.tallyReasons(rows.sortedWith(compareByDescending<R> { it.at }.thenByDescending { it.id }).map { it.reason to it.total })
            // The new read: GROUP BY reason, with MAX(timestamp) and MAX(id) as the SQL gives them.
            val counts = rows.groupBy { it.reason }.map { (reason, g) ->
                ReasonCount(reason, g.size, g.sumOf { it.total }, g.maxOf { it.at }, g.maxOf { it.id })
            }.shuffled(rnd)
            val joined = ReturnTallies.reasons(counts)
            assertEquals("round $round: the same reasons", one.map { it.reason.lowercase() }.toSet(), joined.map { it.reason.lowercase() }.toSet())
            assertEquals("round $round: the same counts in the same order", one.map { it.count }, joined.map { it.count })
            for (t in one) {
                val j = joined.first { it.reason.equals(t.reason, ignoreCase = true) }
                assertEquals("round $round: ${t.reason}", t.count, j.count)
                assertEquals("round $round: ${t.reason}", t.worth, j.worth, 0.001)
            }
        }
        // The spelling shown is the newest met: "damaged " (newest) shows as "damaged".
        val shown = ReturnTallies.reasons(listOf(ReasonCount("Damaged", 1, 93.33, 10, 1), ReasonCount("damaged ", 1, 186.67, 20, 2), ReasonCount("Wrong item", 1, 250.25, 30, 3)))
        assertEquals(listOf("damaged", "Wrong item"), shown.map { it.reason })
        assertEquals(listOf(2, 1), shown.map { it.count })
        assertEquals(280.0, shown.first().worth, 0.0)
    }

    /** The ways in a fixed order whatever order SQL gives: the most handed back first. */
    @Test fun `the ways are the most handed back first`() {
        val ways = ReturnTallies.ways(listOf(WayCount("ACCOUNT", 1, 93.33, 0.0), WayCount("CASH", 2, 436.92, 350.25)))
        assertEquals(listOf("CASH", "ACCOUNT"), ways.map { it.refundMethod })
    }

    // ------------------------------------------------------------------------------------- the readers, held on their text

    private fun file(rel: String): String {
        val f = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }
        return f.readText().replace("\r\n", "\n")
    }

    private val data = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"

    private fun sql(dao: String, name: String): String {
        val fn = Regex("""fun\s+$name\(""").find(dao) ?: error("no fun $name")
        val at = dao.lastIndexOf("@Query(", fn.range.first)
        val body = dao.substring(at + "@Query(".length, fn.range.first)
        return Regex("\"\"\"(.*?)\"\"\"|\"((?:[^\"\\\\]|\\\\.)*)\"", RegexOption.DOT_MATCHES_ALL).findAll(body)
            .joinToString(" ") { it.groupValues[1].ifEmpty { it.groupValues[2] } }.replace(Regex("\\s+"), " ").trim()
    }

    private val bin = "(r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))"

    /** BC-1313: the counts are SQL counts over the whole span, with the row readers' own filters and no row limit; the cards count nothing from a capped read. */
    @Test fun `the reasons, ways and voided cards count in SQL with no row limit`() {
        val dao = file("$data/KhataDao.kt")
        for (name in listOf("returnReasonsBetween", "returnWaysBetween")) {
            val q = sql(dao, name)
            assertFalse("$name: no row limit", q.contains("LIMIT"))
            assertTrue("$name counts", q.contains("COUNT(*) AS n"))
            assertTrue("$name: finished returns of the span", q.contains("r.isDeleted = 0 AND r.status = 'done' AND r.timestamp >= :from AND r.timestamp < :to"))
            assertTrue("$name: a binned customer's return is left out, a walk-in's kept", q.contains(bin))
        }
        val voidedSales = sql(dao, "voidedSalesCount")
        assertFalse(voidedSales.contains("LIMIT"))
        assertTrue(voidedSales.contains("s.status = 'void'") && voidedSales.contains("COALESCE(s.voidedAt, s.timestamp) >= :from"))
        assertTrue(voidedSales.contains("(s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))"))
        val voidedReturns = sql(dao, "voidedReturnsCount")
        assertFalse(voidedReturns.contains("LIMIT"))
        assertTrue(voidedReturns.contains("r.status = 'void'") && voidedReturns.contains(bin))

        val facts = file("$data/AnswerCounterFacts.kt")
        val voided = facts.substringAfter("suspend fun voided(").substringBefore("suspend fun returnReasons(")
        assertTrue(voided.contains("dao.voidedSalesCount(from, to)") && voided.contains("dao.voidedReturnsCount(from, to)"))
        assertFalse("rows only for the newest few", voided.contains(", 200)"))
        val reasons = facts.substringAfter("suspend fun returnReasons(").substringBefore("suspend fun returnWays(")
        assertTrue(reasons.contains("ReturnTallies.reasons(dao.returnReasonsBetween(from, to))"))
        assertTrue("the rows are the newest few", reasons.contains("dao.returnsWhyBetween(from, to, TOP)"))
        val ways = facts.substringAfter("suspend fun returnWays(").substringBefore("suspend fun returnGoods(")
        assertTrue(ways.contains("dao.returnWaysBetween(from, to)"))
        assertFalse(ways.contains("returnsWhyBetween"))
        assertFalse("no capped read is left", facts.contains("RETURN_READ"))
    }

    /** BC-1312: the goods card prices the lines by [ReturnTallies.goods], never quantity x rate. */
    @Test fun `the goods card prices the lines as the returns did`() {
        val goods = file("$data/AnswerCounterFacts.kt").substringAfter("suspend fun returnGoods(").substringBefore("// ----")
        assertTrue(goods.contains("ReturnTallies.goods(lines.map { it.priced() })"))
        assertTrue("the line's total is the return's own rule", file("$data/SaleReturn.kt").contains("SaleMath.lineTotal(quantity, rate), returnTotal)"))
        assertFalse(goods.contains("it.quantity * it.rate"))
        val q = sql(file("$data/KhataDao.kt"), "returnedGoodsBetween")
        assertTrue("each line carries its return and the return's total", q.contains("i.returnId AS returnId") && q.contains("r.total AS returnTotal"))
        assertTrue("newest return first, its lines in their order", q.contains("ORDER BY r.timestamp DESC, r.id DESC, i.lineNo, i.id"))
    }
}
