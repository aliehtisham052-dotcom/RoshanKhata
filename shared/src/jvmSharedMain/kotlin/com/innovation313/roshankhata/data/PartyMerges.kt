package com.innovation313.roshankhata.data

/**
 * Who was merged into whom, read back from Who did what (H1-05, the owner's yes 22 Dec 2026). A seal's leaf holds the
 * customer's uid; merging two records of one man gives his old entries the kept record's uid, so an honest sealed entry
 * read as changed. [KhataDao.mergeParties] writes one row a merge: refId = the kept customer, detail = "12:uid,15:uid"
 * (before 22 Dec 2026 "12,15", the ids alone, whose uids are still on their records in the bin until they are purged).
 */
object PartyMerges {

    fun detail(merged: List<Pair<Long, String?>>): String =
        merged.joinToString(",") { (id, uid) -> if (uid.isNullOrBlank()) id.toString() else "$id:$uid" }

    /** The customers a merge row names: id to uid, the uid null in an old row. */
    fun read(detail: String?): List<Pair<Long, String?>> = detail.orEmpty().split(',').mapNotNull { part ->
        val id = part.substringBefore(':').trim().toLongOrNull() ?: return@mapNotNull null
        id to part.substringAfter(':', "").trim().takeIf { it.isNotEmpty() }
    }

    /** The uids of everyone merged into customer [partyId], those merged into them before included; nearest merge first. */
    suspend fun uidsInto(dao: KhataDao, partyId: Long): List<String> {
        val into = dao.partyMergeRows().groupBy { it.refId }
        val out = LinkedHashSet<String>()
        val seen = hashSetOf(partyId)
        val next = ArrayDeque(listOf(partyId))
        while (next.isNotEmpty()) {
            for (row in into[next.removeFirst()].orEmpty()) for ((id, uid) in read(row.detail)) {
                (uid ?: dao.getParty(id)?.uid)?.let { out += it }
                if (seen.add(id)) next += id
            }
        }
        return out.toList()
    }
}
