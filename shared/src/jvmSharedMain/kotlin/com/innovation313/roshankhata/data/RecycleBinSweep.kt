package com.innovation313.roshankhata.data

/**
 * The bin's own sweep, the one both platforms run when the bin (phone) or the book (computer) opens — no person asked
 * for it, so it takes only what [RecycleBinRule] lets go by itself (D54, 3 Dec 2026):
 *  - with [kindsDue], the cashbook lines, cheques, bills and documents binned before [cutoff] ([KhataDao.purgeBinKinds];
 *    a binned account's cheques and bills are not touched there), first, since a bill takes the entries it owned;
 *  - the entries binned on their own before [cutoff] whose account is alive ([KhataDao.purgeOldEntries]).
 * Never an account: [KhataDao.purgeOldParties] is not called by any automatic path any more (until 3 Dec 2026 it erased
 * every account 30 days after its deletion, with all its entries). An account goes only through Delete forever
 * ([KhataDao.purgeFromBin]) or Empty bin ([KhataDao.emptyBin]), each after the second question.
 *
 * Callers run it off the main thread and wrap it in their photo rule (the phone's BillPhoto.purgingOrphans, the
 * computer's Photos.purgingOrphans), so a swept row's picture goes with it and a kept account's stays.
 */
suspend fun KhataDao.binSweep(cutoff: Long, kindsDue: Boolean) {
    if (kindsDue) purgeBinKinds(cutoff, false)
    purgeOldEntries(cutoff)
}
