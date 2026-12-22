package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** One absence marked on a phone in Karachi and on a computer set to another zone is one day, not two (22 Dec 2026, H3-11). */
class AttendanceTwoZonesTest {
    private val zone = TimeZone.getDefault()
    @After fun back() = TimeZone.setDefault(zone)

    private fun set(id: String) = TimeZone.setDefault(TimeZone.getTimeZone(id))
    private fun day(m: Int, d: Int) = Calendar.getInstance().apply { clear(); set(2026, m - 1, d) }.timeInMillis
    private fun dates(marks: List<StaffAttendance>) = marks.map { Calendar.getInstance().run { timeInMillis = it.day; "${get(Calendar.DAY_OF_MONTH)}/${get(Calendar.MONTH) + 1} ${get(Calendar.HOUR_OF_DAY)}h" } }.sorted()
    private suspend fun december(dao: KhataDao) = Payroll.monthRange(day(12, 15)).let { (from, to, _) -> dao.observeAttendanceBetween(from, to).first() }

    @Test
    fun `the same date is one row in every zone`() = moneyBook { dao, _ ->
        set("Asia/Karachi")
        val worker = dao.insertStaff(Staff(name = "Bilal", monthlySalary = 30_000.0))
        dao.markAttendance(StaffAttendance(staffId = worker, day = day(12, 1), status = Payroll.ABSENT))
        for (z in listOf("Asia/Riyadh", "UTC", "Asia/Jakarta", "America/New_York", "Asia/Karachi")) {
            set(z)
            assertEquals(z, listOf("1/12 0h"), dates(december(dao)))
            dao.markAttendance(StaffAttendance(staffId = worker, day = day(12, 1), status = Payroll.ABSENT))
            val statuses = december(dao).map { it.status }
            assertEquals("$z: one day's pay", 29_032.26, Payroll.month(30_000.0, 31, statuses, emptyList()).earned, 0.001)
        }
        assertEquals(1, dao.allAttendanceForBackup().size)
        dao.markAttendance(StaffAttendance(staffId = worker, day = day(11, 30), status = Payroll.HALF))
        dao.markAttendance(StaffAttendance(staffId = worker, day = day(12, 2), status = Payroll.LEAVE))
        set("Asia/Dhaka")
        assertEquals(listOf("1/12 0h", "2/12 0h"), dates(december(dao)))
        dao.clearAttendance(worker, day(12, 1))
        assertEquals(listOf("2/12 0h"), dates(december(dao)))
    }

    @Test
    fun `two rows that a sync brought together count once`() = moneyBook { dao, _ ->
        set("Asia/Karachi"); val karachi = day(12, 1)
        set("Asia/Riyadh"); val riyadh = day(12, 1)
        val worker = dao.insertStaff(Staff(name = "Bilal", monthlySalary = 30_000.0))
        dao.saveAttendanceRow(StaffAttendance(staffId = worker, day = karachi, status = Payroll.ABSENT, uid = "a"))
        dao.saveAttendanceRow(StaffAttendance(staffId = worker, day = riyadh, status = Payroll.ABSENT, uid = "b"))
        assertEquals(1, december(dao).size)
        dao.markAttendance(StaffAttendance(staffId = worker, day = riyadh, status = Payroll.HALF))
        assertEquals(listOf(Payroll.HALF), dao.allAttendanceForBackup().map { it.status })
    }

    @Test
    fun `a zone past plus twelve keeps its own days`() {
        set("Pacific/Tongatapu")
        assertEquals(day(12, 1), PlainDay.here(day(12, 1)))
        assertEquals(PlainDay.number(day(12, 1)) + 1, PlainDay.number(day(12, 2)))
    }
}
