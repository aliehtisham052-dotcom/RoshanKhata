package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1143 / D15-02 (15 Dec 2026, F74): the assistant's plans card counted an open plan as due by its day alone; the bell and the
 * daily notice also asked that something is left to pay. Invented: Kashif Dairy's open plan of 1,200.40, due yesterday, paid up
 * by an instalment that came in by live sync (nothing closes it): the card said "due today or passed: 1", the bell said nothing.
 * One rule now, [PlanProgress.isDueBefore], read by all three. The Room test with the card is AnswerFiguresPlanTest (CI only).
 */
class PlanDueRuleTest {

    private val end = 2_000_000L

    private fun plan(total: Double, paid: Double, due: Long?) =
        PlanProgress(1, 1, "Kashif Dairy", total, null, paid, due, null, false)

    @Test fun `due is a day before the end and something left to pay`() {
        assertTrue(plan(1_200.40, 0.0, end - 1).isDueBefore(end))
        assertTrue("one paisa left is left", plan(1_200.40, 1_200.39, end - 1).isDueBefore(end))
        assertFalse("paid up", plan(1_200.40, 1_200.40, end - 1).isDueBefore(end))
        assertFalse("paid over", plan(1_200.40, 1_500.0, end - 1).isDueBefore(end))
        assertFalse("a residue under half a paisa is nothing left", plan(100.0, 99.996, end - 1).isDueBefore(end))
        assertFalse("the first moment of the end", plan(1_200.40, 0.0, end).isDueBefore(end))
        assertFalse("no day set: never due", plan(1_200.40, 0.0, null).isDueBefore(end))
    }

    @Test fun `left to pay is the bell's half-coin test`() {
        assertTrue(plan(800.80, 0.0, null).leftToPay)
        assertFalse(plan(1_250.10 + 2_500.20, 3_750.30, null).leftToPay)
        assertEquals(0.0, plan(400.0, 450.50, null).remaining, 0.0)
    }

    private fun source(name: String): String {
        val rel = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/$name"
        return generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }.readText()
    }

    @Test fun `the bell, the daily count and the card read the one rule`() {
        val bell = source("LedgerAlerts.kt")
        assertTrue("the daily count", bell.substringAfter("suspend fun dueCounts").substringBefore("suspend fun compute").contains("it.isDueBefore(t1)"))
        assertTrue("the bell's rows", bell.substringAfter("suspend fun compute").contains("openPlansOnce().filter { it.isDueBefore(t1) }"))
        val card = source("AnswerFacts.kt").substringAfter("private suspend fun plans(").substringBefore("\n    }\n")
        assertTrue("the card", card.contains("it.isDueBefore(endOfToday)"))
        // No copy of the day test left beside it: a plan's due is asked in one place.
        for ((name, text) in listOf("LedgerAlerts.kt" to bell, "AnswerFacts.kt plans" to card)) {
            assertFalse(name, text.contains("(it.nextDueDate ?: Long.MAX_VALUE) <"))
        }
    }

    private fun file(rel: String): String =
        generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }.readText()

    /**
     * BC-1160 (15 Dec 2026): the Plans screen's row on the phone (PlanAdapter) and on the computer (RecordsPanes) said "Overdue" in red
     * by the day alone, for Kashif Dairy's open plan already paid up (0.00 left). Both rows now ask the one rule, and neither keeps
     * its own day test.
     */
    @Test fun `both Plans rows read the one rule, a paid-up open plan is never overdue`() {
        val phone = file("app/src/main/java/com/innovation313/roshankhata/ui/PlanAdapter.kt")
        val desk = file("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/RecordsPanes.kt")
        for ((name, text) in listOf("phone row" to phone, "computer row" to desk)) {
            assertTrue(name, text.contains("p.isDueBefore(System.currentTimeMillis())"))
            assertFalse(name, Regex("""due\s*<\s*System\.currentTimeMillis\(\)""").containsMatchIn(text))
        }
        val now = 2_000_000L
        assertFalse("paid up, due yesterday", plan(1_200.40, 1_200.40, now - 86_400_000L).isDueBefore(now))
        assertTrue("still owed, due yesterday", plan(1_200.40, 600.20, now - 86_400_000L).isDueBefore(now))
    }
}
