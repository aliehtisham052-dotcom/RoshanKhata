package com.innovation313.roshankhata.data

import org.json.JSONObject
import java.util.TimeZone

/**
 * The due day of a cheque, a plan, a supplier bill and an invoice, and a batch's expiry day, on a device in another time
 * zone (the owner's yes, 22 Dec 2026). The five columns keep a DAY as its first moment where it was written, so a cheque of
 * 25 December written in Karachi read 24 December in Riyadh, on the list, in the notice and in every "due by today".
 *
 * No column was added. A midnight names its day by itself: seen from Greenwich, the first moment of 25 December falls
 * between 11:00 on the 24th (New Zealand's summer) and 10:59 on the 25th (Hawaii's is 10:00), wherever it was written. So the
 * day is read out of the moment ([dayOf]), and each device keeps the column as ITS OWN midnight of that day ([here]): every
 * screen, query and notice then reads it as it always did. Rows, backups and devices of an older version are read the same
 * way, and they read what this one writes as they always read a midnight.
 *
 *  - [follow] moves the open book's rows when the device's zone is not the one they were written in. Not a change of the
 *    book: live sync is not told, and its fingerprint counts the day ([sign]);
 *  - a backup is read, and a synced row taken, through [here].
 *
 * An expiry day read off a scanned bill was kept as its NOON until 24 Dec 2026. In that column ([AT_NOON]) this device's own
 * noon is left alone, and so is a moment that may be a noon in Britain ([maybeNoon]).
 *
 * An attendance day has its own such rule since 22 Dec ([PlainDay]), beside its unique key; it is not touched here.
 *
 * Left as it is: a moment that already is this device's midnight (in one zone nothing is ever moved), one that is no
 * midnight anywhere, and everything on a device west of Hawaii or on Kiribati's Line Islands, whose midnight could not be
 * read back. Kept as moments on purpose: a bill's and an invoice's own date, which stand with a khata entry's time.
 */
object DueDays {

    /** Table to its due-day column, as the database and a parcel name them. */
    val COLUMNS: Map<String, String> = mapOf(
        "cheques" to "dueDate", "payment_plans" to "nextDueDate", "supplier_bills" to "dueDate",
        "invoices" to "dueDate", "bill_items" to "expiryDate"
    )
    private val AT_NOON = setOf("bill_items")

    /** Every zone of today is a whole number of quarter hours from Greenwich. */
    private const val QUARTER = 15 * 60_000L
    private const val HOUR = 60 * 60_000L

    /** The calendar day (days since 1970) [moment] is the first moment of, or null when it is no midnight. */
    fun dayOf(moment: Long): Long? =
        if (Math.floorMod(moment, QUARTER) != 0L) null else Math.floorDiv(moment + 13 * HOUR, DayMath.DAY)

    private fun maybeNoon(moment: Long): Boolean = Math.floorMod(moment, DayMath.DAY) in 11 * HOUR until 13 * HOUR

    /** [dayOf] for a value of [table]'s due column; null: it is counted and kept as it stands. */
    private fun dayIn(table: String, moment: Long): Long? = if (table in AT_NOON && maybeNoon(moment)) null else dayOf(moment)

    /** This device's first moment of the day [moment] was written for, in [table]'s due column. */
    fun here(table: String, moment: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        val day = dayIn(table, moment) ?: return moment
        val start = DayMath.startOfDay(moment, tz)
        if (start == moment || (table in AT_NOON && moment - start == DayMath.DAY / 2)) return moment
        val noon = day * DayMath.DAY + DayMath.DAY / 2
        val mine = DayMath.startOfDay(noon - tz.getOffset(noon), tz)
        return if (dayIn(table, mine) == day) mine else moment
    }

    /** What the fingerprint counts for a due day, the same on two devices in two zones; null: count the value itself. */
    internal fun sign(table: String, column: String, value: Long): String? =
        if (COLUMNS[table] == column) dayIn(table, value)?.let { "d$it" } else null

    /** A synced row of [table] with its due day as this device keeps it. */
    internal fun inRow(table: String, row: JSONObject?): JSONObject? {
        val column = COLUMNS[table] ?: return row
        val was = (row?.opt(column) as? Number)?.toLong() ?: return row
        val now = here(table, was)
        return if (now == was) row else JSONObject(row.toString()).put(column, now)
    }

    /** The open book's rows written in another zone, moved to this device's midnights; how many days were moved. */
    suspend fun follow(sql: SyncSql): Int {
        if (sql.read { moves(COLUMNS.keys) }.isEmpty()) return 0
        return sql.write {
            // Not a change of the book: the other device keeps its own midnights.
            val synced = rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'sync_mute'", types = "T").isNotEmpty()
            if (synced) exec(UnitWords.MUTE)
            val n = followIn(COLUMNS.keys)
            if (synced) exec(UnitWords.UNMUTE)
            n
        }
    }

    /** [follow] for [tables], inside a transaction that is muted already. */
    internal suspend fun SyncTx.followIn(tables: Collection<String>): Int {
        val all = moves(tables)
        for (m in all) exec("UPDATE `${m.table}` SET `${m.column}` = ? WHERE `${m.column}` = ?", listOf(m.to, m.from))
        return all.size
    }

    private class Move(val table: String, val column: String, val from: Long, val to: Long)

    private suspend fun SyncTx.moves(tables: Collection<String>): List<Move> = tables.flatMap { t ->
        val c = COLUMNS[t] ?: return@flatMap emptyList<Move>()
        rows("SELECT DISTINCT `$c` FROM `$t` WHERE `$c` IS NOT NULL", types = "I").mapNotNull { r ->
            val was = r[0] as Long
            here(t, was).takeIf { it != was }?.let { Move(t, c, was, it) }
        }
    }
}
