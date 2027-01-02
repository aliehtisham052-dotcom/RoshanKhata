package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow

/*
 * The harness's stand-ins for the book behind the answers (Room, which is not compiled here): only what the engine's files name. The
 * engine's tests read no book, and the numbers below are the real files' own (Cheque.kt, Staff.kt, BookFacts.kt, SeasonBook.kt); what rests
 * on them is tested in the module's desktopTest.
 */
class Product(
    val id: Long, val name: String, val defaultUnit: String?, val packUnit: String?, val packSize: Double?, val packPrice: Double?,
    val salePrice: Double?, val creditPrice: Double?, val wholesalePrice: Double?, val dealerPrice: Double?
)
class AuditLog
class JobRow(val state: String, val saleId: Long?, val partyId: Long?)
object JobCard { const val CLOSED = "CLOSED" }
object ChequeStatus { const val PENDING = 0 }
object Payroll { const val ABSENT = 2 }
object BookFacts { const val MISSED = 1; const val AHEAD = 0; const val WAITING = 0; const val CAME = 1 }
object LineMath { fun round(value: Double): Double = Money.round(value, Currency.decimals()) }

object DaySpans {
    fun dayStartAfter(t: Long, days: Int, tz: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(tz).apply { timeInMillis = DayMath.startOfDay(t, tz); add(Calendar.DAY_OF_MONTH, days) }.timeInMillis
}

interface KhataDao {
    class StaffCard(val id: Long, val name: String, val isActive: Boolean)
    suspend fun recordPictures(): List<BookRecords.Picture>
    suspend fun recordWarranties(): List<BookRecords.Warranty>
    suspend fun recordHistory(table: String, id: Long): List<AuditLog>
    suspend fun productsOnce(): List<Product>
    fun observeJobs(): Flow<List<JobRow>>
}

object AnswerGate {
    fun reports(): Boolean = false
    fun staff(): Boolean = false
}

object Commission {
    suspend fun between(dao: KhataDao, from: Long, to: Long): Map<Long, Double> = emptyMap()
}

object SeasonBook {
    /** [rabi]: October of [year] to March. */
    data class Season(val rabi: Boolean, val year: Int) {
        fun next(): Season = if (rabi) Season(false, year + 1) else Season(true, year)
    }

    fun seasonOf(millis: Long, tz: TimeZone = TimeZone.getDefault()): Season {
        val c = Calendar.getInstance(tz).apply { timeInMillis = millis }
        val y = c.get(Calendar.YEAR)
        return when (c.get(Calendar.MONTH) + 1) { in 10..12 -> Season(true, y); in 1..3 -> Season(true, y - 1); else -> Season(false, y) }
    }

    fun seasonStart(s: Season, tz: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(tz).apply { clear(); set(s.year, if (s.rabi) Calendar.OCTOBER else Calendar.APRIL, 1, 0, 0, 0) }.timeInMillis
}
