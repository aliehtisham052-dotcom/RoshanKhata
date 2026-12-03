package com.innovation313.roshankhata.data

/**
 * What the Recycle Bin may let go of by itself, one rule for the phone and the computer (D54, the owner, 3 Dec 2026:
 * he fears an account being deleted and the proof lost).
 *
 * - A deleted ACCOUNT (a customer or supplier, parties.isDeleted = 1) never leaves the bin by itself, and neither does
 *   any entry under it. It goes only when the owner chooses Delete forever for it and answers two questions, the
 *   second naming the account, its balance and its entry count (or Empty bin, which asks the same second question
 *   naming every account it would take).
 * - A single deleted entry (deleted on its own while its account is alive) keeps the 30 days. So do the cashbook
 *   lines, cheques, bills and documents the bin lists (their own sweep, [KhataDao.purgeBinKinds], keeps what belongs
 *   to an account in the bin: its cheques and bills are swept only while their party is alive).
 * - Restoring is unchanged: an account comes back with the entries whose deletedAt equals its own deletedAt
 *   ([KhataDao.restoreEntriesOfParty]).
 *
 * Which entries were deleted WITH the account: [KhataDao.softDeleteParties] bins a party and its live entries under one
 * `now`, so an entry whose deletedAt equals the party's deletedAt belongs to the account's deletion ([Held.WITH_ACCOUNT]).
 * An entry deleted on its own earlier keeps its own, earlier deletedAt ([Held.EARLIER_UNDER_ACCOUNT]). While the
 * account is in the bin both are kept (the sweep's SQL takes only entries whose party is alive), and both go with the
 * account when the owner deletes it forever (the cascade on partyId). When the account is restored, an earlier one
 * stays in the bin as a single entry, with the deletedAt it always had.
 *
 * Plain Kotlin: no Room, no Android, so the decision is tested in the JVM (RecycleBinRuleTest).
 */
object RecycleBinRule {
    /** Single entries and the bin's other kinds are kept this long, then swept. */
    const val RETENTION_DAYS = 30L
    const val DAY_MS = 24L * 60 * 60 * 1000
    const val RETENTION_MS = RETENTION_DAYS * DAY_MS

    /** Why a binned row is in the bin, for the keep-or-sweep rule. */
    enum class Held {
        /** A deleted customer or supplier: kept until the owner deletes it forever. */
        ACCOUNT,
        /** An entry binned together with its account (its deletedAt is the account's). */
        WITH_ACCOUNT,
        /** An entry deleted on its own before its account was deleted: kept while the account is in the bin. */
        EARLIER_UNDER_ACCOUNT,
        /** An entry deleted on its own while its account is alive: the 30 days. */
        ALONE
    }

    /** Which [Held] an entry is: [partyBinned] and [partyDeletedAt] are its account's. */
    fun entryHeld(entryDeletedAt: Long?, partyBinned: Boolean, partyDeletedAt: Long?): Held = when {
        !partyBinned -> Held.ALONE
        entryDeletedAt != null && partyDeletedAt != null && entryDeletedAt == partyDeletedAt -> Held.WITH_ACCOUNT
        else -> Held.EARLIER_UNDER_ACCOUNT
    }

    /** Rows binned before this moment are past their 30 days at [now]. */
    fun cutoff(now: Long): Long = now - RETENTION_MS

    /**
     * Whether the bin's own sweep (no person asked) may erase a row of kind [held] binned at [deletedAt]. Only a single
     * entry, and only past its 30 days. An account and everything under it: never.
     */
    fun sweepMay(held: Held, deletedAt: Long?, cutoff: Long): Boolean =
        held == Held.ALONE && deletedAt != null && deletedAt < cutoff
}
