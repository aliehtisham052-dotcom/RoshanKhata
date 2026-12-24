package com.innovation313.roshankhata.data

/**
 * What to do when this device's clock was, or is, wrong (22 Dec 2026, audit H3-01 to H3-04). A dead battery or a hand
 * on the settings puts a clock years ahead or back for a day; what is stamped meanwhile stays wrong after the clock is
 * put right. Each rule here errs on the side that keeps data. Plain Kotlin, one place for the phone and the computer.
 */
object DeviceClock {
    private const val DAY_MS = 24L * 60 * 60 * 1000 // 24 h on purpose

    /**
     * How long ago [last] was, for "is it due again?". A [last] in the future was stamped by a clock that ran ahead:
     * nothing can be said of its age, so it counts as long ago (due now), never as "not due" until that day comes.
     */
    fun elapsed(last: Long, now: Long): Long = if (last > now) Long.MAX_VALUE else now - last

    /**
     * Which of [all] go so that [keep] stay, by when each was written; never [made], the one just written: with the clock
     * behind it is by its time the oldest of all, and it was deleted the moment it was made (23 Dec 2026, BC-3019).
     */
    fun <T> beyond(all: List<T>, made: T, keep: Int, at: (T) -> Long): List<T> =
        all.filter { it != made }.sortedByDescending(at).drop((keep - 1).coerceAtLeast(0))

    /** A clock is put right by a little all day long: this much in the future is only that. */
    private const val SLACK_MS = 10L * 60 * 1000

    /**
     * [elapsed] for a wait counted in seconds or minutes (23 Dec 2026, BC-3011): a [last] a few minutes ahead is a clock
     * nudged into place, so just now; one further ahead was stamped by a clock that ran wrong, and the wait is over.
     */
    fun since(last: Long, now: Long): Long = if (last > now && last - now <= SLACK_MS) 0L else elapsed(last, now)

    /**
     * The moment the recycle bin counts its days from: [now], but never later than a day after the book's own newest
     * entry ([newestEntry], 0 = none). A clock years ahead would otherwise put everything past its 30 days at once.
     */
    fun binNow(now: Long, newestEntry: Long): Long =
        if (newestEntry > 0L) minOf(now, newestEntry + DAY_MS) else now

    /**
     * Whether the clock reads EARLIER than the book it is in: the newest entry is more than a day ahead of [now]. A
     * copy dated in the future says nothing by itself (it may come from one day with the clock ahead).
     */
    fun isBehind(now: Long, newestEntry: Long): Boolean = newestEntry > now + DAY_MS

    /**
     * Copies in the order a damaged book is rebuilt from: the ones dated up to [today] as they stand (newest first),
     * then the ones dated after it, by the newest entry each really holds. Days are "yyyyMMdd", so they compare as text.
     * [newestEntryOf] opens a copy, so it is asked only of those dated after today.
     */
    fun <T> rebuildOrder(newestFirst: List<T>, today: String, dayOf: (T) -> String, newestEntryOf: (T) -> Long): List<T> {
        val (ahead, usual) = newestFirst.partition { dayOf(it) > today }
        if (ahead.isEmpty()) return usual
        return usual + ahead.map { it to newestEntryOf(it) }.sortedByDescending { it.second }.map { it.first }
    }

    /**
     * Which daily copies ([days], "yyyyMMdd") may go so that [keep] stay. Never [today]'s, the one just written. None
     * at all while the clock is [behind] and a copy is dated after today: by name today's copy would be the oldest and
     * every good one newer than it. A copy dated after today while the clock is right is left alone and not counted.
     */
    fun copiesToDrop(days: List<String>, today: String, keep: Int, behind: Boolean): List<String> {
        if (behind && days.any { it > today }) return emptyList()
        return days.filter { it < today }.sortedDescending().drop((keep - 1).coerceAtLeast(0))
    }
}
