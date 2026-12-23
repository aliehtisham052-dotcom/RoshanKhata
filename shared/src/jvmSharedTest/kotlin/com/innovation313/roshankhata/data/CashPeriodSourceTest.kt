package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** BC-2950 on both screens: one rule for the figures and the list, the drawer's figure outside it, a cashier's dots as they were. */
class CashPeriodSourceTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    private fun read(p: String) = File(root, p).readText()

    @Test fun `phone and computer read the period from one place`() {
        val phone = read("app/src/main/java/com/innovation313/roshankhata/CashbookActivity.kt")
        val pc = read("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/CashbookPane.kt")
        for (s in listOf(phone, pc)) {
            assertTrue(s.contains("CashTotals.observePage(dao") && s.contains("CashTotals.observe(dao, period ="))
            assertFalse("no second list beside the period's", s.contains("dao.observeCashPage("))
            assertTrue("the drawer asks for no period", s.contains("DayCloseMath.drawerByTheBooks(dao)"))
        }
        // The figures go through the one painter that puts dots for a cashier.
        assertTrue(phone.contains("period.flatMapLatest") && phone.contains(".collectLatest { totals = it; paintTotals() }"))
        val xml = read("app/src/main/res/layout/activity_cashbook.xml")
        assertEquals(4, Regex("ChoiceChip\\.OnBand").findAll(xml).count())
        assertTrue("the days of the period stand with the figures", xml.indexOf("tvCashPeriod") < xml.indexOf("tvCashIn"))
    }
}
