package com.innovation313.roshankhata.ui

import android.content.Context
import android.os.Looper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.ChequeStatus
import com.innovation313.roshankhata.data.ChequeWithParty
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * The ANR audit of 2 Dec 2026, L9: the cheque list's diff now runs on a thread of its own. What the owner sees must
 * be what it was: the newest list wins (an older diff landing late is dropped), and while a stamp holds the list
 * (hold / stamp / releaseNow) nothing moves under it, a diff that lands meanwhile included. Invented cheques.
 */
@RunWith(AndroidJUnit4::class)
class ChequeAdapterDiffTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun cheque(id: Long, status: Int = ChequeStatus.PENDING) = ChequeWithParty(
        id = id, partyId = 1L, partyName = "Test Customer $id", partyPhone = null, amount = 100.0 * id,
        isReceived = true, chequeNumber = "00$id", bankName = null, dueDate = 0L, status = status, note = null
    )

    private fun attached(): ChequeAdapter {
        val adapter = ChequeAdapter { }
        RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            this.adapter = adapter
        }
        return adapter
    }

    private fun ids(a: ChequeAdapter): List<Long> = (0 until a.itemCount).map { a.getItemId(it) }

    /** Lets the diff thread finish and its answer run on the main looper (Robolectric's, paused). */
    private fun settle(a: ChequeAdapter, until: (List<Long>) -> Boolean = { false }, ms: Long = 2_000L) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            if (until(ids(a))) return
            Thread.sleep(10)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun theNewestListWinsAndAnOlderDiffNeverOverwritesIt() {
        val a = attached()
        a.submit(listOf(cheque(1), cheque(2), cheque(3)))
        assertEquals("the first list is shown at once", listOf(1L, 2L, 3L), ids(a))
        a.submit(listOf(cheque(3), cheque(2), cheque(1)))
        a.submit(listOf(cheque(2), cheque(4)))
        settle(a, until = { it == listOf(2L, 4L) })
        settle(a, ms = 200L)
        assertEquals("the newest list, not the one before it", listOf(2L, 4L), ids(a))
    }

    @Test
    fun aDiffThatLandsWhileAStampHoldsWaitsAndComesAfterTheRelease() {
        val a = attached()
        a.submit(listOf(cheque(1), cheque(2)))
        // A list on its way (its diff on the other thread) when the owner taps: the stamp's row must not move.
        a.submit(listOf(cheque(2), cheque(1, ChequeStatus.CLEARED)))
        a.hold()
        settle(a, ms = 300L)
        assertEquals("nothing moved while the stamp holds the list", listOf(1L, 2L), ids(a))
        a.releaseNow()
        settle(a, until = { it == listOf(2L, 1L) })
        assertEquals("the waiting list comes once released", listOf(2L, 1L), ids(a))
    }

    @Test
    fun aListThatArrivesDuringTheHoldIsTheOneShownAfterIt() {
        val a = attached()
        a.submit(listOf(cheque(1), cheque(2)))
        a.hold()
        a.submit(listOf(cheque(2), cheque(1, ChequeStatus.BOUNCED)))
        a.submit(listOf(cheque(5)))
        settle(a, ms = 200L)
        assertEquals(listOf(1L, 2L), ids(a))
        a.stamp(1L, ChequeStatus.BOUNCED) // no row on screen in this test: released at once
        settle(a, until = { it == listOf(5L) })
        assertEquals("the newest list that came during the hold", listOf(5L), ids(a))
    }
}
