package com.innovation313.roshankhata.data

/**
 * Two records of one customer became one, and the card printed for the merged-away record is still in his pocket (BC-2934):
 * it opens the kept record. The book's setting "card:<the token on that card>" holds the kept record's uid, so it goes with
 * a backup and a live sync, and stands after the merged-away record is purged. An older app keeps the setting and does not read it.
 *
 * Written by [KhataDao.mergeParty], read by [KhataDao.partyByQrToken] (the phone's camera and the computer's scanner both).
 */
object CardFollow {
    const val PREFIX = "card:"

    /** Merges on two devices apart can leave a card on a record itself merged on: followed this many steps, never round and round. */
    private const val STEPS = 20

    /** An old merge's row in Who did what and the record's own bin time are one transaction's. */
    private const val SAME_MERGE_MS = 60_000L

    suspend fun merged(dao: KhataDao, loser: Party, survivor: Party) {
        val to = survivor.uid ?: return
        // Cards that led to the one merged away now lead on: a second merge.
        loser.uid?.let { from -> for (s in dao.allSettingsForBackup()) if (s.key.startsWith(PREFIX) && s.value == from) dao.setSetting(s.key, to) }
        loser.qrToken?.let { dao.setSetting(PREFIX + it, to) }
    }

    /** Back from the bin he is a customer of his own again, and his card is his. */
    suspend fun restored(dao: KhataDao, party: Party?) {
        val key = PREFIX + (party?.qrToken ?: return)
        if (dao.settingValue(key) != null) dao.setSetting(key, null)
    }

    /** The live customer the card of a merged-away record leads to, or null: his record was deleted, not merged. */
    suspend fun find(dao: KhataDao, token: String): Party? {
        var next: String? = dao.settingValue(PREFIX + token) ?: before(dao, token)
        val seen = HashSet<String>()
        while (next != null && seen.size < STEPS && seen.add(next)) {
            val p = dao.partyByUidAny(next) ?: return null
            if (!p.isDeleted) return p
            next = p.qrToken?.let { dao.settingValue(PREFIX + it) ?: before(dao, it) }
        }
        return null
    }

    /**
     * A merge made before the setting was written, on this device: its row in Who did what names the kept record. Only when
     * the record went into the bin with that merge; restored and deleted since, his card leads nowhere.
     */
    private suspend fun before(dao: KhataDao, token: String): String? {
        val gone = dao.partyByQrTokenAny(token)?.takeIf { it.isDeleted } ?: return null
        val at = gone.deletedAt ?: return null
        val row = dao.partyMergeRows().lastOrNull { row ->
            kotlin.math.abs(row.timestamp - at) < SAME_MERGE_MS && PartyMerges.read(row.detail).any { (id, uid) -> if (uid != null) uid == gone.uid else id == gone.id }
        } ?: return null
        return row.refId?.let { dao.getParty(it) }?.uid
    }
}
