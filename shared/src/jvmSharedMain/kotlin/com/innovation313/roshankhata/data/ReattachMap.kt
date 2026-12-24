package com.innovation313.roshankhata.data

/**
 * Which row each kept picture belonged to before a restore, as one small text file (22 Dec 2026, audit D-14). The map
 * lived only in memory: an app killed between the restore's commit and the plan of the renames left every signature and
 * face under its old number, on whichever row has that number in the restored book. Written before the restore, it is
 * read at the next start and the work is finished. Plain Kotlin, so every step is tested on the JVM.
 */
object ReattachMap {

    /** A customer or supplier: his own uid ("" when the row has none) and his name and phone as one key ([partyKey]). */
    data class Who(val uid: String, val key: String)

    /** What identifies the book's rows, by row id: an entry's uid, and who each customer or supplier is. */
    class Rows(val entryUid: Map<Long, String>, val parties: Map<Long, Who>)

    fun partyKey(name: String?, phone: String?): String =
        name.orEmpty().trim().lowercase().replace(Regex("\\s+"), " ") + "|" + Digits.phoneTail(phone)

    private const val END = "end"

    fun encode(rows: Rows): String = buildString {
        for ((id, uid) in rows.entryUid) append("e\t").append(id).append('\t').append(uid).append('\n')
        for ((id, who) in rows.parties) append("p\t").append(id).append('\t').append(who.uid).append('\t').append(who.key).append('\n')
        append(END).append('\n')
    }

    /** Null when [text] is not a whole map (its last line is missing). */
    fun decode(text: String): Rows? {
        val entries = HashMap<Long, String>()
        val parties = HashMap<Long, Who>()
        var whole = false
        for (line in text.lineSequence()) {
            if (line == END) { whole = true; break }
            val parts = line.split('\t', limit = 3)
            val id = parts.getOrNull(1)?.toLongOrNull() ?: return null
            val value = parts.getOrNull(2) ?: return null
            when (parts[0]) {
                "e" -> entries[id] = value
                "p" -> parties[id] = Who(value.substringBefore('\t'), value.substringAfter('\t', ""))
                else -> return null
            }
        }
        return if (whole) Rows(entries, parties) else null
    }

    /**
     * Whether every row of [before] still stands under its own number in [now]: the restore never committed, or put the
     * same rows back. No picture has to move then. (This is why no mark inside the restore's transaction is needed.)
     */
    fun unmoved(before: Rows, now: Rows): Boolean =
        before.entryUid.all { now.entryUid[it.key] == it.value } && before.parties.all { now.parties[it.key] == it.value }

    /**
     * Whether [now] is the same shop's book as [before], older or newer: a customer or supplier stands in both, by uid. A
     * book with nobody in it, or one from before uids were kept, is taken for the same.
     */
    fun sameBook(before: Rows, now: Rows): Boolean {
        val were = before.parties.values.map { it.uid }.filter { it.isNotEmpty() }.toSet()
        val are = now.parties.values.map { it.uid }.filter { it.isNotEmpty() }
        return were.isEmpty() || are.isEmpty() || are.any { it in were }
    }

    /** An entry's number in [now] for its number in [before], by its uid; null when it is not there. */
    fun entryIds(before: Rows, now: Rows): (Long) -> Long? {
        val at = now.entryUid.entries.associate { it.value to it.key }
        return { old -> before.entryUid[old]?.let { at[it] } }
    }

    /**
     * The same for a customer: by his uid (22 Dec 2026, H4-23: one renamed since the backup lost his photo), else, in a book
     * without them, by name and phone; a key two customers share is a match for neither. That holds on both sides (24 Dec
     * 2026, R3a-37): of two namesakes here with one of them in the copy, both got his number, and one photo wrote over the other.
     */
    fun partyIds(before: Rows, now: Rows): (Long) -> Long? {
        val byUid = now.parties.entries.filter { it.value.uid.isNotEmpty() }.associate { it.value.uid to it.key }
        val byKey = now.parties.entries.groupBy { it.value.key }.filterValues { it.size == 1 }.mapValues { it.value.single().key }
        val taken = before.parties.values.mapNotNull { byUid[it.uid] }.toSet()
        val left = before.parties.values.filter { it.uid !in byUid }.groupingBy { it.key }.eachCount()
        return { old -> before.parties[old]?.let { byUid[it.uid] ?: byKey[it.key]?.takeIf { to -> to !in taken && left[it.key] == 1 } } }
    }

    /** Of [rows], only what tells the pictures [names] apart (kept beside those set aside, so a later restore can bring them back). */
    fun only(rows: Rows, names: List<String>, pattern: Regex): Rows {
        val ids = names.mapNotNull { pattern.find(it)?.groupValues?.get(1)?.toLongOrNull() }.toSet()
        return Rows(rows.entryUid.filterKeys { it in ids }, rows.parties.filterKeys { it in ids })
    }

    /**
     * The renames for the pictures [names] of one folder: (name, new name) for each that [pattern] reads a number from.
     * One whose row is gone goes to the [aside] folder, and so does one whose new name is taken by a picture that does
     * not move ([movable] false: made after the map was written, so it is on its right row already).
     */
    fun moves(
        names: List<String>, pattern: Regex, newName: (Long) -> String, newIdOf: (Long) -> Long?, aside: String,
        movable: (String) -> Boolean = { true }
    ): List<Pair<String, String>> {
        val (going, staying) = names.filter { pattern.matches(it) }.partition(movable)
        return going.mapNotNull { name ->
            val old = pattern.find(name)?.groupValues?.get(1)?.toLongOrNull() ?: return@mapNotNull null
            val to = newIdOf(old)?.let(newName)?.takeIf { it !in staying }
            name to (to ?: "$aside/$name")
        }
    }
}
