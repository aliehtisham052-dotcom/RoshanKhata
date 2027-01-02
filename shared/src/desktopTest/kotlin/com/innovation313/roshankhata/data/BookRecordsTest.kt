package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.BookRecords.Found
import com.innovation313.roshankhata.data.BookRecords.PictureOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-3961: the records that are shown, not added up, over a real book: pictures, warranties, repairs, who did what, prices for each
 * kind of buyer. What is in the recycle bin is never shown, and a cashier is refused what his own screens do not show him.
 */
class BookRecordsTest : AnswerFigureBase() {

    private fun <T> Found<T>.rows(): List<T> = (this as Found.Rows<T>).rows

    @Test
    fun aPictureIsFoundByWhoseItIsAndNeverOutOfTheBin() = blocking {
        val dao = book("pictures")
        val aslam = dao.insertParty(party("Aslam").copy(photoPath = "aslam.jpg"))
        val bare = dao.insertParty(party("Rashid"))
        dao.insertParty(party("Binned", binned = true).copy(photoPath = "gone.jpg"))
        val bill = dao.insertEntryWithItems(
            LedgerEntry(partyId = aslam, amount = 900.0, isGiven = true, entryNumber = "", timestamp = now - day, billPhotoPath = "bill.jpg"), emptyList())
        dao.softDeleteEntry(dao.insertEntryWithItems(
            LedgerEntry(partyId = aslam, amount = 5.0, isGiven = true, entryNumber = "", timestamp = now - day, billPhotoPath = "deleted.jpg"), emptyList()))
        dao.insertCheque(Cheque(partyId = bare, amount = 700.0, isReceived = true, dueDate = now + day, photoPath = "cheque.jpg"))

        assertEquals(listOf("aslam.jpg", "cheque.jpg", "bill.jpg"), BookRecords.pictures(dao).rows().map { it.path })
        val his = BookRecords.pictures(dao, setOf(PictureOf.PERSON), setOf(aslam)).rows().single()
        assertEquals("aslam.jpg", his.path); assertEquals("Aslam", his.who)
        val entry = BookRecords.pictures(dao, setOf(PictureOf.ENTRY), setOf(aslam), BookEngine.Span(now - 2 * day, now)).rows().single()
        assertEquals(bill, entry.id); assertEquals(900.0, entry.amount!!, 0.0)
        assertTrue("a man with no picture has none", BookRecords.pictures(dao, setOf(PictureOf.PERSON), setOf(bare)).rows().isEmpty())
    }

    @Test
    fun aWarrantyHoldsThroughItsLastDayAndEndsWhenThePieceComesBack() = blocking {
        val dao = book("warranty")
        val till = DayNumber.of(now)
        val sale = walkIn(dao, now - 30 * day, listOf(soldLine(null, "Battery", 1.0, "pc", 5_000.0).copy(warrantyTill = till, serials = "AB12"), soldLine(null, "Wire", 1.0, "pc", 50.0)), 5_050.0)
        val one = BookRecords.warranties(dao).rows().single()
        assertEquals("Battery", one.item); assertEquals("AB12", one.serials)
        assertTrue("its last day", one.holdsOn(now)); assertFalse("the day after", one.holdsOn(now + day))
        val line = dao.saleItems(sale).first { it.itemName == "Battery" }
        dao.postReturn(SaleReturn(saleId = sale, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = 5_000.0, reason = "fault"), listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "", quantity = 1.0, rate = 0.0, serials = "AB12")))
        assertTrue("brought back", BookRecords.warranties(dao).rows().isEmpty())
    }

    @Test
    fun aRepairIsToldByWhereItStands() = blocking {
        val dao = book("jobs")
        suspend fun job(item: String, state: String) = dao.saveJob(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, jobItem = item, customerName = "Bilal", jobState = state), emptyList(), now = now)
        job("Fan", JobCard.READY); job("Mobile", JobCard.WORKING); job("Iron", JobCard.CLOSED)
        assertEquals(listOf("Fan"), BookRecords.jobs(dao, state = JobCard.READY).rows().map { it.item })
        assertEquals(setOf("Fan", "Mobile"), BookRecords.jobs(dao).rows().map { it.item }.toSet())
    }

    @Test
    fun aBuyersPriceThatIsNotWrittenIsNotMadeUp() = blocking {
        val dao = book("prices")
        val urea = dao.insertProduct(product("Urea", "bori").copy(salePrice = 4_600.0, dealerPrice = 4_300.0))
        val p = BookRecords.prices(dao, setOf(urea)).rows().single()
        assertEquals(4_300.0, p.dealer!!, 0.0); assertEquals(null, p.wholesale)
    }

    @Test
    fun aCashierIsRefusedWhatHisScreensDoNotShow() = blocking {
        val dao = book("cashier")
        val aslam = dao.insertParty(party("Aslam").copy(photoPath = "aslam.jpg"))
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 9, name = "Hamid", monthlySalary = 1.0, role = Role.CASHIER))
        assertEquals(Found.Refused, BookRecords.pictures(dao))
        assertEquals(Found.Refused, BookRecords.prices(dao, setOf(1L)))
        assertEquals(Found.Refused, BookRecords.history(dao, "parties", aslam))
        assertEquals(Found.Refused, BookRecords.commission(dao, BookEngine.Span.ALL))
        Access.signIn(Staff(id = 10, name = "Munir", monthlySalary = 1.0, role = Role.MANAGER))
        assertEquals(1, BookRecords.pictures(dao).rows().size)
        assertEquals("who did what is the owner's alone", Found.Refused, BookRecords.history(dao, "parties", aslam))
    }
}
