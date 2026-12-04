package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone

/**
 * D74 (BC-726, the C1 review's L6): a staff member removed from the list is still answered when he is NAMED (his marks are facts and
 * the card says he was removed), is not in a list of "everyone", and a month's pay with nobody named says in one line how many
 * removed people also had marks or payments that month, never a guessed figure for them. Invented names only. NOT RUN where it was
 * written (no Gradle, no Room here): CI's `:shared:desktopTest` is its first run.
 */
class HudhudRemovedStaffBookTest {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var keptSign: String
    private val books = ArrayList<KhataDatabase>()

    @Before
    fun open() {
        keptZone = TimeZone.getDefault(); keptLocale = Locale.getDefault(); keptSign = Currency.symbol
        TimeZone.setDefault(TimeZone.getTimeZone("UTC")); Locale.setDefault(Locale.US); Currency.symbol = Currency.DEFAULT
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-removed-staff").toFile()
    }

    @After
    fun close() {
        Access.resetForTest()
        books.forEach { it.close() }
        dir.deleteRecursively()
        TimeZone.setDefault(keptZone); Locale.setDefault(keptLocale); Currency.symbol = keptSign
    }

    private val now: Long = DayMath.startOfDay(System.currentTimeMillis()) + 12 * 60 * 60_000L
    private val env get() = HudhudRolesEnv(now, viewer = false)

    private fun book(name: String): KhataDatabase = DesktopDatabase.open(dir.resolve("$name.db")).also { books += it }

    private class Ids(val removed: Long, val kept: Long)

    private suspend fun seed(dao: KhataDao): Ids {
        val removed = dao.insertStaff(Staff(name = "Aslam Gill", monthlySalary = 20_000.0, isActive = false))
        val kept = dao.insertStaff(Staff(name = "Irfan Dar", monthlySalary = 18_000.0, isActive = true))
        val day = Payroll.monthRange(now).first
        dao.markAttendance(StaffAttendance(staffId = removed, day = day, status = Payroll.ABSENT))
        dao.markAttendance(StaffAttendance(staffId = kept, day = day, status = Payroll.LEAVE))
        return Ids(removed, kept)
    }

    @Test
    fun aRemovedPersonNamedIsAnsweredAndSaidToBeRemoved() = runBlocking {
        val dao = book("named").ledgerDao()
        val ids = seed(dao)
        val card = AnswerFacts.leaves(env, dao, listOf(ids.removed), VoiceQuestion.Window.THIS_MONTH)
        assertEquals("1", card.figure)
        assertTrue(card.lines.contains(env.getString(W.hudhud_staff_removed)))
        assertFalse("a removed man is not the 'no staff' card", card.lines.contains(env.getString(W.staff_none)))
    }

    @Test
    fun nobodyNamedListsOnlyThePeopleOnTheList() = runBlocking {
        val dao = book("everyone").ledgerDao()
        seed(dao)
        val card = AnswerFacts.leaves(env, dao, emptyList(), VoiceQuestion.Window.THIS_MONTH)
        assertEquals("1", card.figure)
        assertFalse(card.lines.contains(env.getString(W.hudhud_staff_removed)))
    }

    @Test
    fun aMonthsPayCountsTheRemovedWhoHadMarksInOneLineAndGivesThemNoFigure() = runBlocking {
        val dao = book("month").ledgerDao()
        seed(dao)
        val card = AnswerFacts.staffMonth(env, dao, VoiceQuestion.Window.THIS_MONTH)
        assertTrue(card.lines.contains(env.getString(W.hudhud_staff_removed_month, 1)))
        assertEquals("only the man on the list has a row", 1, card.rows.size)
    }
}
