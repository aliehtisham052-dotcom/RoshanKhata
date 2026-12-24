package com.innovation313.roshankhata.data

/**
 * The automatic Drive backup's "the book shrank" guard, as a pure rule (21 Dec 2026 review, M2; BC-1572).
 *
 * 8 Nov 2026 (C3): an automatic backup never puts a much smaller book over the last upload, because a book
 * rebuilt after corruption could be near empty. But a book also shrinks for the owner's own reasons — a restore
 * of an older copy, an emptied bin — and then every automatic backup was skipped without a word. Two rules fix
 * that: the remembered count is reset whenever the owner shrank the book himself ([DriveBackup.ownerShrank]),
 * and a skip for this reason leaves a bell row ([shows]) until a newer backup exists.
 */
object BackupShrink {
    /** A book that held fewer entries than this at the last upload is never held back. */
    const val MIN_COUNT_GUARD = 10

    /** True when [count] entries now is below half of [before], the count of the last upload. */
    fun tooFar(before: Int, count: Int): Boolean = before >= MIN_COUNT_GUARD && count.toLong() * 2 < before

    /** Photo archives smaller than this are never held: a few pictures. */
    const val MIN_PHOTO_BYTES = 300_000L

    /**
     * The same for the photos (23 Dec 2026, BC-3023), by their bytes: an archive of one picture replaced one of four hundred,
     * after a restore whose photos had failed on a weak line. [there]: what Drive holds; [here]: this phone's photos.
     */
    fun photosTooFar(there: Long, here: Long): Boolean = there >= MIN_PHOTO_BYTES && here * 2 < there

    /** Whether the two names are two shops: both said, and not one name written twice. */
    fun otherShop(there: String?, here: String?): Boolean {
        fun n(s: String?) = s.orEmpty().trim().lowercase().replace(Regex("[\\s\\p{Z}]+"), " ")
        return n(there).isNotEmpty() && n(here).isNotEmpty() && n(there) != n(here)
    }

    /** The bell shows the "automatic backup paused" row while the newest such skip is later than the newest backup. */
    fun shows(shrankAt: Long, lastBackupAt: Long): Boolean = shrankAt > 0L && shrankAt > lastBackupAt
}
