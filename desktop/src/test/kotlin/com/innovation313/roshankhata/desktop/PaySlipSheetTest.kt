package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.PaySlip
import com.innovation313.roshankhata.data.Payroll
import com.innovation313.roshankhata.data.Staff
import com.innovation313.roshankhata.data.StaffPayment
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Printable
import java.util.Calendar
import java.util.Locale

/** R4-14: the computer's salary slip says the phone's lines, figure for figure, on one sheet. Invented name and sums. */
class PaySlipSheetTest {
    private val from = Calendar.getInstance().apply { clear(); set(2026, 10, 1) }.timeInMillis
    private val person = Staff(id = 1, name = "Test Worker", monthlySalary = 30_000.0)
    private val month = Payroll.month(30_000.0, 30, listOf(Payroll.ABSENT, Payroll.ABSENT, Payroll.HALF), listOf(
        StaffPayment(staffId = 1, amount = 5_000.0, kind = Payroll.ADVANCE, timestamp = from),
        StaffPayment(staffId = 1, amount = 20_000.0, kind = Payroll.SALARY, timestamp = from)
    ))

    @Test
    fun `the slip's lines are the month's own figures`() {
        val said = PaySlip.message(desktopWords(Locale.ENGLISH), "Sample Shop", person, month, from).lines()
        assertEquals(6, said.size)
        assertEquals("Sample Shop", said.first())
        assertTrue(said[1], said[1].contains("Test Worker") && said[1].contains("2026"))
        assertEquals("Absent 2 · Half day 1 · Paid leave 0", said[3])
        assertTrue(said[4], said[4].contains(Format.moneyLtr(27_500.0)) && said[4].contains(Format.moneyLtr(5_000.0)) && said[4].contains(Format.moneyLtr(20_000.0)))
        assertEquals("Still to pay: " + Format.moneyLtr(2_500.0), said[5])
    }

    @Test
    fun `it is one sheet, left to right and right to left`() {
        for ((lang, rtl) in listOf("en" to false, "ur" to true)) {
            val sheet = paySlipSheet(desktopWords(Locale.forLanguageTag(lang)), rtl, "Sample Shop", person, month, from)
            val g = BufferedImage(595, 842, BufferedImage.TYPE_INT_RGB).createGraphics()
            assertEquals(Printable.PAGE_EXISTS, sheet.print(g, PageFormat(), 0))
            assertEquals(Printable.NO_SUCH_PAGE, sheet.print(g, PageFormat(), 1))
            g.dispose()
        }
    }

    @Test
    fun `the Staff page offers it and the phone sends the same`() {
        assertTrue("paySlipSheet(words, rtl, shopName, person, m, from)" in DeskSource.of("StaffPane.kt"))
    }
}
