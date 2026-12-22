package com.innovation313.roshankhata.data

/**
 * Which row each kept picture belonged to before a restore, as one small text file (22 Dec 2026, audit D-14). The map
 * lived only in memory: an app killed between the restore's commit and the plan of the renames left every signature and
 * face under its old number, on whichever row has that number in the restored book. Written before the restore, it is
 * read at the next start and the work is finished. Plain Kotlin, so every step is tested on the JVM.
 */
object ReattachMap {

    /** What identifies the book's rows: an entry's uid, a customer's name and phone ([partyKey]), each by row id. */
    class Rows(val entryUid: Map<Long, String>, val partyKey: Map<Long, String>)

    fun partyKey(name: String?, phone: String?): String =
        name.orEmpty().trim().lowercase().replace(Regex("\\s+"), " ") + "|" + phone.orEmpty().filter(Char::isDigit).takeLast(10)

    private const val END = "end"

    fun encode(rows: Rows): String = buildString {
        for ((id, uid) in rows.entryUid) append("e\t").append(id).append('\t').append(uid).append('\n')
        for ((id, key) in rows.partyKey) append("p\t").append(id).append('\t').append(key).append('\n')
        append(END).append('\n')
    }

    /** Null when [text] is not a whole map (its last line is missing). */
    fun decode(text: String): Rows? {
        val entries = HashMap<Long, String>()
        val parties = HashMap<Long, String>()
        var whole = false
        for (line in text.lineSequence()) {
            if (line == END) { whole = true; break }
            val parts = line.split('\t', limit = 3)
            val id = parts.getOrNull(1)?.toLongOrNull() ?: return null
            val value = parts.getOrNull(2) ?: return null
            when (parts[0]) { "e" -> entries[id] = value; "p" -> parties[id] = value; else -> return null }
        }
        return if (whole) Rows(entries, parties) else null
    }

    /**
     * Whether every row of [before] still stands under its own number in [now]: the restore never committed, or put the
     * same rows back. No picture has to move then. (This is why no mark inside the restore's transaction is needed.)
     */
    fun unmoved(before: Rows, now: Rows): Boolean =
        before.entryUid.all { now.entryUid[it.key] == it.value } && before.partyKey.all { now.partyKey[it.key] == it.value }

    /** An entry's number in [now] for its number in [before], by its uid; null when it is not there. */
    fun entryIds(before: Rows, now: Rows): (Long) -> Long? {
        val at = now.entryUid.entries.associate { it.value to it.key }
        return { old -> before.entryUid[old]?.let { at[it] } }
    }

    /** The same for a customer, by name and phone; a key two customers share is a match for neither. */
    fun partyIds(before: Rows, now: Rows): (Long) -> Long? {
        val at = now.partyKey.entries.groupBy { it.value }.filterValues { it.size == 1 }.mapValues { it.value.single().key }
        return { old -> before.partyKey[old]?.let { at[it] } }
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
