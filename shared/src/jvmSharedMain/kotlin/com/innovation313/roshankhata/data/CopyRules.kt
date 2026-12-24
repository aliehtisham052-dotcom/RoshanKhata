package com.innovation313.roshankhata.data

/**
 * Which kept copy of the book is the newest, and how many stay (24 Dec 2026, R3a-19, R3a-38). Plain Kotlin, one rule for
 * the phone's Snapshots and the computer's DailyCopies.
 */
object CopyRules {
    /** Copies that stay while the book is under half of what a kept copy holds: the last good ones may be among them. */
    const val KEEP_SHRUNK = 30

    /**
     * When a copy was really made: the moment its own name carries ([named], a copy kept before a restore or a merge), else
     * the file's time while it falls on the copy's day ([dayStart]), else that day's first moment.
     *
     * A day's copy is written again all day long. Counted as midnight it stood behind the copy kept before that day's
     * restore, so a book damaged in the evening was rebuilt from the book the restore had replaced.
     */
    fun madeAt(named: Long?, dayStart: Long, fileTime: Long): Long =
        named ?: fileTime.takeIf { DayMath.startOfDay(it) == dayStart } ?: dayStart

    /**
     * How many days' copies stay when the book now holds [now] entries and the copies there hold [held]: [usual], or
     * [KEEP_SHRUNK] while one of them holds more than twice as many. Goes back by itself once those have gone.
     */
    fun keep(now: Int, held: Collection<Int>, usual: Int): Int =
        if (BackupShrink.tooFar(held.maxOrNull() ?: 0, now)) KEEP_SHRUNK else usual

    /** The counts file beside the copies: "name<TAB>entries" a line. What cannot be read is left out. */
    fun readCounts(text: String): Map<String, Int> = text.lineSequence().mapNotNull { line ->
        val at = line.lastIndexOf('\t')
        if (at <= 0) null else line.substring(at + 1).trim().toIntOrNull()?.let { line.substring(0, at) to it }
    }.toMap()

    fun writeCounts(counts: Map<String, Int>): String = counts.entries.joinToString("") { "${it.key}\t${it.value}\n" }
}
