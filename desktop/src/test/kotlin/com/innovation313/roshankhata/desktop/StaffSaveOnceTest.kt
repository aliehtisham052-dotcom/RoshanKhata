package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DayCloseMath
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

/** A double click saves one worker, and the pay form's day and month rules (22 Dec 2026, the audit). */
class StaffSaveOnceTest {

    private fun at(s: String) = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH).parse(s)!!.time

    @Test
    fun `the second click of a double click writes nothing`() = runBlocking {
        val saving = Saving()
        val written = ArrayList<String>()
        val slow = CompletableDeferred<Unit>()
        kotlinx.coroutines.coroutineScope {
            saving.run(this) { slow.await(); written += "Kamran" }
            saving.run(this) { written += "Kamran again" }
            assertTrue("busy from the click itself", saving.busy)
            slow.complete(Unit)
        }
        assertEquals(listOf("Kamran"), written)
        assertFalse(saving.busy)
    }

    @Test
    fun `the forms go through the latch and the one-transaction save`() {
        val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop/StaffPane.kt"
        val src = listOf(java.io.File(rel), java.io.File("desktop/$rel")).first { it.isFile }.readText()
        assertTrue(src.contains("dao.saveStaffIfNameFree("))
        assertFalse("a write outside the latch", src.contains("scope.launch"))
        assertFalse("the whole row is never written back", src.contains("dao.updateStaff("))
    }

    @Test
    fun `money handed over on another day stays in that day's drawer`() {
        val now = at("2026-12-01 10:15")
        assertEquals("today is now", now, paidMoment(at("2026-12-01 00:00"), now))
        val before = paidMoment(at("2026-11-28 00:00"), now)
        assertEquals("the drawer's working day is the day picked", DayCloseMath.dayOf(at("2026-11-28 12:00")), DayCloseMath.businessDayOf(before))
    }

    @Test
    fun `no month and no day ahead of today`() {
        val now = at("2026-12-10 10:00")
        assertFalse(mayStepOn(monthEnd = at("2027-01-01 00:00"), now = now))
        assertTrue(mayStepOn(monthEnd = at("2026-12-01 00:00"), now = now))
        assertEquals(now, lastMarkable(at("2027-01-01 00:00"), now))
        assertEquals(at("2026-12-01 00:00") - 1, lastMarkable(at("2026-12-01 00:00"), now))
    }
}
