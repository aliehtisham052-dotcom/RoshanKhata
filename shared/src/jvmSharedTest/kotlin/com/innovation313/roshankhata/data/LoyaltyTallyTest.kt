package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1271 (15 Dec 2026, batch F1): a return's points rows are told as taken back and given back, never as spent and earned. Invented figures,
 * worked out by hand (the rule is 2 points for every 100). The real-database test is AnswerFiguresLoyaltyTest (CI only).
 */
class LoyaltyTallyTest {

    /** Hamid (id 1) earns 20.00 on 1,000.00 and returns the whole ticket: 20.00 earned, nothing spent, 20.00 taken back, nothing left. */
    @Test fun `a return's claw-back is taken back, not spent`() {
        val t = LoyaltyTally.ofOne(1, listOf(PointMove(1, 20.0, false), PointMove(1, -20.0, true)))
        assertEquals(20.0, t.earned, 0.0)
        assertEquals("he spent no point", 0.0, t.spent, 0.0)
        assertEquals(20.0, t.takenBack, 0.0)
        assertEquals(0.0, t.givenBack, 0.0)
        assertEquals("the balance it leaves", 0.0, t.net, 0.0)
    }

    /**
     * Ali (id 2): 12.50 old points; a ticket of 1,000.00 less 5.00 paid with 10 points earns 995.00 x 2 / 100 = 19.90; the whole ticket comes back:
     * 19.90 taken back, 10.00 given back. Before the fix: earned 42.40 (12.50 + 19.90 + 10.00) and spent 29.90 (10.00 + 19.90).
     */
    @Test fun `points spent on a returned ticket come back as given back, not earned`() {
        val rows = listOf(PointMove(2, 12.5, false), PointMove(2, -10.0, false), PointMove(2, 19.9, false), PointMove(2, -19.9, true), PointMove(2, 10.0, true))
        val t = LoyaltyTally.ofOne(2, rows)
        assertEquals("12.50 + 19.90", 32.4, t.earned, 0.0)
        assertEquals(10.0, t.spent, 0.0)
        assertEquals(19.9, t.takenBack, 0.0)
        assertEquals(10.0, t.givenBack, 0.0)
        assertEquals("32.40 - 10.00 - 19.90 + 10.00", 12.5, t.net, 0.0)
        assertEquals("the plain sum of the rows is the same balance", 12.5, LoyaltyTally.sum(rows.map { it.points }), 0.0)
    }

    /** The sums are exact decimals: 0.1 + 0.2 is 0.30, never 0.30000000000000004; 5,000.50 of points add as written. */
    @Test fun `the sums are exact to two places`() {
        val t = LoyaltyTally.ofOne(3, listOf(PointMove(3, 0.1, false), PointMove(3, 0.2, false), PointMove(3, 5_000.5, false)))
        assertEquals(5_000.8, t.earned, 0.0)
        assertEquals("5000.8", t.earned.toString())
    }

    /** Most earned first; a return's rows do not lift a customer's earned; one whose rows add to nothing of any kind is left out. */
    @Test fun `the ranking is by points earned on tickets`() {
        val rows = listOf(
            PointMove(1, 20.0, false), PointMove(1, -20.0, true),                       // Hamid: 20.00 earned, 20.00 taken back
            PointMove(2, 12.5, false), PointMove(2, 10.0, true),                        // Bilal: 12.50 earned, 10.00 given back (before: 22.50 earned)
            PointMove(4, 0.0, false)                                                    // a nought row says nothing
        )
        val tally = LoyaltyTally.of(rows)
        assertEquals(listOf(1L, 2L), tally.map { it.partyId })
        assertEquals(listOf(20.0, 12.5), tally.map { it.earned })
        assertEquals(10.0, tally[1].givenBack, 0.0)
        assertTrue(LoyaltyTally.of(emptyList()).isEmpty())
    }

    /**
     * BC-1321 (15 Dec 2026, batch F2). Bilal (id 5): ticket A earned 20.00; he spent all 20 on ticket B, which earned 2.00; A is voided, its rows go, and a
     * row of +18.00 (no ticket, written by the void) keeps him at nought. Before: earned 20.00 (2.00 + 18.00). Now: earned 2.00, spent 20.00, kept 18.00.
     */
    @Test fun `a void's floor row is kept from going below nought, not earned`() {
        val rows = listOf(PointMove(5, -20.0, false), PointMove(5, 2.0, false), PointMove(5, 18.0, false, byVoid = true))
        val t = LoyaltyTally.ofOne(5, rows)
        assertEquals(2.0, t.earned, 0.0)
        assertEquals(20.0, t.spent, 0.0)
        assertEquals(18.0, t.keptByVoid, 0.0)
        assertEquals(0.0, t.takenBack, 0.0)
        assertEquals(0.0, t.givenBack, 0.0)
        assertEquals("2.00 - 20.00 + 18.00: nothing left, as his balance", 0.0, t.net, 0.0)
        assertEquals(LoyaltyTally.sum(rows.map { it.points }), t.net, 0.0)
        val rank = LoyaltyTally.of(rows + listOf(PointMove(6, 18.0, false, byVoid = true)))
        assertEquals("a customer with only a floor row is still listed, with nothing earned", listOf(5L, 6L), rank.map { it.partyId })
        assertEquals(listOf(2.0, 0.0), rank.map { it.earned })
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

    /** The card and the receipt tell a return's row by the same rule: a return of the same ticket bears its note. */
    @Test fun `the card and the receipt read a return's row by one rule`() {
        val dao = file("$data/KhataDao.kt")
        val rule = "EXISTS (SELECT 1 FROM sale_returns r WHERE r.saleId = loyalty.saleId AND r.returnNumber = loyalty.note)"
        val moves = sql(dao, "pointMovesBetween")
        assertTrue(moves, moves.contains("$rule AS byReturn"))
        val own = sql(dao, "ownLoyaltyOfSale")
        assertTrue(own, own.contains("NOT $rule"))
        val card = file("$data/AnswerCounterFacts.kt").substringAfter("suspend fun loyalty(").substringBefore("suspend fun writtenOff(")
        assertTrue(card.contains("dao.pointMovesBetween("))
        assertTrue(card.contains("LoyaltyTally."))
        assertFalse("the card no longer adds every negative row as spent", card.contains("tallyPoints") || card.contains("pointRowsBetween"))
        assertTrue(card.contains("W.hudhud_l_points_taken_back") && card.contains("W.hudhud_l_points_given_back"))
        assertTrue("BC-1321: the void's row has its own words", card.contains("W.hudhud_l_points_kept_by_void"))
        val receipt = file("$data/Loyalty.kt").substringAfter("suspend fun onReceipt(")
        assertTrue("a reprinted ticket shows its own points, not its returns': $receipt", receipt.contains("dao.ownLoyaltyOfSale(sale.id)"))
    }

    /**
     * Batch F2 (15 Dec 2026). BC-1320: one customer's card reads his rows by his id, all of them (the read of the whole shop stopped at 5,000 in no order).
     * BC-1321: a row is a void's floor row when it has no ticket, adds points and bears the number of a voided ticket of the same customer. BC-1270: the
     * points cards read no row of a customer in the Recycle Bin and name nobody there.
     */
    @Test fun `one customer's rows by his id, a void's row by its note, and no binned customer`() {
        val dao = file("$data/KhataDao.kt")
        val void = "(loyalty.saleId IS NULL AND loyalty.points > 0 AND EXISTS (SELECT 1 FROM sales s WHERE s.saleNumber = loyalty.note " +
            "AND s.status = 'void' AND s.partyId = loyalty.partyId)) AS byVoid"
        val moves = sql(dao, "pointMovesBetween")
        assertTrue(moves, moves.contains(void))
        assertTrue("BC-1270: a binned customer's rows are out", moves.contains("partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)"))
        val his = sql(dao, "pointMovesOfPartyBetween")
        assertTrue(his, his.contains(void))
        assertTrue(his.contains("partyId = :partyId"))
        assertFalse("no row limit for one customer", his.contains("LIMIT"))
        assertTrue(sql(dao, "livePartyName").contains("isDeleted = 0"))
        val card = file("$data/AnswerCounterFacts.kt").substringAfter("suspend fun loyalty(").substringBefore("suspend fun writtenOff(")
        assertTrue(card.contains("LoyaltyTally.ofOne(id, dao.pointMovesOfPartyBetween(id, from, to))"))
        assertFalse("BC-1320: no one-customer read of the whole shop", card.contains("ofOne(id, dao.pointMovesBetween("))
        assertFalse("BC-1270: every name on a points card asks the bin", card.contains("getPartyName("))
        assertTrue(card.contains("livePartyName("))
    }
}
