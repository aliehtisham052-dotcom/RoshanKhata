package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1142 (15 Dec 2026, money): Hudhud's bills card counted a credit bill as unpaid for ever. Invented: Rashid Traders' credit bill
 * of 10,000.50 due yesterday, then 10,000.50 paid to him in cash in the khata: the Bills screen's row said Settled, the card said
 * "1 bill, due today or passed: 1" (mood CARE) and listed the 10,000.50. The card now reads the screen's rule ([BillOwed]); the
 * Room test with the card itself is AnswerFiguresPurchaseTest (CI only).
 */
class BillOwedTest {

    private val endOfToday = 2_000_000L

    @Test fun `a bill paid at once is never owed, whatever the supplier's balance`() {
        assertFalse(BillOwed.stillOwed(true, -5_000.0))
        assertFalse(BillOwed.isDue(true, -5_000.0, endOfToday - 1, endOfToday))
    }

    @Test fun `a credit bill is owed while the supplier is owed, and settled once he is not`() {
        assertTrue(BillOwed.stillOwed(false, -10_000.50))
        assertTrue("one paisa owed is owed", BillOwed.stillOwed(false, -0.01))
        assertFalse("paid in full", BillOwed.stillOwed(false, 0.0))
        assertFalse("residue under half a paisa is nought", BillOwed.stillOwed(false, -0.004))
        assertFalse("paid ahead", BillOwed.stillOwed(false, 250.0))
    }

    @Test fun `due is still owed with its day before the end of today`() {
        assertTrue(BillOwed.isDue(false, -100.0, endOfToday - 1, endOfToday))
        assertFalse("the first moment of tomorrow", BillOwed.isDue(false, -100.0, endOfToday, endOfToday))
        assertFalse("no due day", BillOwed.isDue(false, -100.0, null, endOfToday))
        assertFalse("settled: never due", BillOwed.isDue(false, 0.0, endOfToday - 1, endOfToday))
    }

    private fun source(name: String): String {
        val rel = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/$name"
        return generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }.readText()
    }

    @Test fun `Hudhud's bills card reads the screen's rule, not the paid-at-once flag alone`() {
        val src = source("AnswerFacts.kt")
        val body = src.substringAfter("private suspend fun bills(").substringBefore("\n    }\n")
        assertTrue("the card's unpaid bills are BillOwed.stillOwed's", body.contains("BillOwed.stillOwed(it.isPaidInFull, it.supplierBalance)"))
        assertTrue("its due count is BillOwed.isDue's", body.contains("BillOwed.isDue("))
        assertFalse("isPaidInFull alone says only 'paid at once'", Regex("""filter \{ !it\.isPaidInFull \}""").containsMatchIn(body))
    }

    @Test fun `the Bills screen's row on both platforms says Settled by the same balance test`() {
        val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }
        val phone = File(root, "app/src/main/java/com/innovation313/roshankhata/ui/BillAdapter.kt").readText()
        val desk = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/RecordsPanes.kt").readText()
        assertTrue(phone.contains("if (b.isPaidInFull)") && phone.contains("Money.isNegative(b.supplierBalance)"))
        assertTrue(desk.contains("if (b.isPaidInFull)") && desk.contains("Money.isNegative(b.supplierBalance)"))
    }
}
