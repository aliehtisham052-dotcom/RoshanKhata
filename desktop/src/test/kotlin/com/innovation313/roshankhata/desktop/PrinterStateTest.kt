package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.EscPos
import com.innovation313.roshankhata.desktop.ThermalReceipt.Trouble
import javax.print.attribute.HashAttributeSet
import javax.print.attribute.standard.PrinterIsAcceptingJobs
import javax.print.attribute.standard.PrinterState
import javax.print.attribute.standard.PrinterStateReason
import javax.print.attribute.standard.PrinterStateReasons
import javax.print.attribute.standard.QueuedJobCount
import javax.print.attribute.standard.Severity
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2205: what Windows knows of the receipt printer is said before a receipt is sent into a queue nobody sees; and the drawer's two wires. */
class PrinterStateTest {
    private fun of(jobs: Int = 0, accepting: Boolean = true, state: PrinterState? = null, vararg reasons: PrinterStateReason) =
        ThermalReceipt.stateOf(HashAttributeSet().apply {
            add(QueuedJobCount(jobs))
            add(if (accepting) PrinterIsAcceptingJobs.ACCEPTING_JOBS else PrinterIsAcceptingJobs.NOT_ACCEPTING_JOBS)
            state?.let { add(it) }
            if (reasons.isNotEmpty()) add(PrinterStateReasons().apply { reasons.forEach { put(it, Severity.ERROR) } })
        })

    @Test
    fun `a printer nothing is said against is printed to`() {
        assertNull(of()); assertNull("the receipt before this one", of(jobs = 1)); assertNull(of(state = PrinterState.IDLE))
        assertNull("a driver that says nothing at all", ThermalReceipt.stateOf(HashAttributeSet()))
    }

    @Test
    fun `off, no paper, stuck and a full queue are told apart`() {
        assertEquals(Trouble.OFF, of(accepting = false)!!.trouble)
        assertEquals(Trouble.OFF, of(reasons = arrayOf(PrinterStateReason.SHUTDOWN))!!.trouble)
        assertEquals("the reason before the plain no", Trouble.NO_PAPER, of(accepting = false, reasons = arrayOf(PrinterStateReason.MEDIA_EMPTY))!!.trouble)
        assertEquals(Trouble.STUCK, of(reasons = arrayOf(PrinterStateReason.MEDIA_JAM))!!.trouble)
        assertEquals(Trouble.STUCK, of(state = PrinterState.STOPPED)!!.trouble)
        assertEquals(3, of(jobs = 3)!!.also { assertEquals(Trouble.WAITING, it.trouble) }.waiting)
    }

    @Test
    fun `the drawer's pulse - the usual one unchanged, the other wire, the longer push`() {
        val s = ThermalReceipt.Settings(drawer = true)
        assertArrayEquals(EscPos.DRAWER_KICK, ThermalReceipt.pulse(s))
        assertArrayEquals(byteArrayOf(0x1B, 0x70, 1, 0x19, 0xFA.toByte()), ThermalReceipt.pulse(s.copy(otherPin = true)))
        assertArrayEquals(byteArrayOf(0x1B, 0x70, 0, 100, 0xFA.toByte()), ThermalReceipt.pulse(s.copy(longPulse = true)))
        assertArrayEquals("the shared bytes are not changed", byteArrayOf(0x1B, 0x70, 0, 0x19, 0xFA.toByte()), EscPos.DRAWER_KICK)
    }

    @Test
    fun `the last bill is marked a copy and opens no drawer`() {
        val s = paneSource("CounterSalePane.kt").between("fun reprint()", "var askHold")
        assertTrue(s.contains("W.receipt_copy_mark") && s.contains("direct = true") && !s.contains("cash = "))
    }
}
