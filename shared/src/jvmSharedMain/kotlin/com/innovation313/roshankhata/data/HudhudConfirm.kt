package com.innovation313.roshankhata.data

/**
 * The pure core of Hudhud's confirmed-action door (decisions D66, D67, D76, 4 Dec 2026).
 *
 * Hudhud never changes the book by itself. A change (cancel, edit or move an entry, a rate change, a stock
 * correction, a setting) is first shown exactly ("this entry?"), the owner taps confirm, it is written once and
 * an undo stays. This file only DECIDES and RECORDS: it holds no write of any kind (scripts/check_hudhud_readonly.py
 * reads every Hudhud* file). The write itself, its undo and the storage of the log live outside, on the owner's tap.
 *
 * - A confirmation is bound to its exact content ([fingerprint]) and is short-lived ([TTL_MILLIS]): a changed
 *   payload needs a new tap.
 * - A double tap changes nothing twice: a fingerprint already applied answers [Verdict.Duplicate].
 * - The kill switch turns the whole layer off and is checked first.
 * - After a confirmed write the app reads the book back: "done" only when the book shows it, otherwise "not sure"
 *   (never success on unknown).
 * - A list of what was changed (who, what, when) the owner can read, kept 90 days and at most 200 rows.
 */
enum class ActionKind { ENTRY_CANCEL, ENTRY_MOVE, ENTRY_AMOUNT, RATE_CHANGE, STOCK_FIX, SETTING }

/**
 * One change Hudhud understood and shows the owner.
 * [subject] is the id the change touches; [detail] the exact words shown; [before]/[after] the value the change
 * moves from and to (what the read-back compares); [createdAt] when it was shown (epoch millis).
 */
data class Proposal(
    val kind: ActionKind,
    val subject: Long,
    val detail: String,
    val before: String,
    val after: String,
    val createdAt: Long,
)

object HudhudConfirm {

    /** How long a shown proposal may be confirmed: 5 minutes. At exactly this age it has expired. */
    const val TTL_MILLIS: Long = 5L * 60L * 1000L

    /** The change list keeps 90 days ... */
    const val KEEP_MILLIS: Long = 90L * 24L * 60L * 60L * 1000L

    /** ... and at most this many rows. */
    const val KEEP_MAX: Int = 200

    private const val FNV_OFFSET: Long = -0x340d631b7bdddcdbL   // 0xcbf29ce484222325
    private const val FNV_PRIME: Long = 0x100000001b3L

    /**
     * A stable hash of what the change DOES: kind + subject + before + after (FNV-1a 64, 16 hex digits).
     * [Proposal.detail] and [Proposal.createdAt] are not part of it. Each text is length-prefixed, so moving a
     * character from [Proposal.before] to [Proposal.after] gives a different fingerprint.
     */
    fun fingerprint(p: Proposal): String {
        val text = buildString {
            append(p.kind.name).append('\u0000')
            append(p.subject).append('\u0000')
            append(p.before.length).append(':').append(p.before).append('\u0000')
            append(p.after.length).append(':').append(p.after)
        }
        var h = FNV_OFFSET
        for (b in text.encodeToByteArray()) {
            h = h xor (b.toLong() and 0xffL)
            h *= FNV_PRIME
        }
        return h.toULong().toString(16).padStart(16, '0')
    }

    sealed class Verdict {
        /** Confirmed: the lead may write it once. */
        object Ok : Verdict()
        /** Shown too long ago (or the clock went back): show it again for a new tap. */
        object Expired : Verdict()
        /** The content being confirmed is not the content that was shown: a new tap is needed. */
        object Changed : Verdict()
        /** Already applied: a double tap changes nothing twice. */
        object Duplicate : Verdict()
        /** The kill switch has the whole layer off. */
        object Off : Verdict()
    }

    /**
     * Decides whether [confirming] may be written now. Order: kill switch, changed content, already applied,
     * expiry. [applied] holds the fingerprints written within the TTL (kept by the caller).
     */
    fun check(shown: Proposal, confirming: Proposal, now: Long, applied: Set<String>, switchOn: Boolean): Verdict {
        if (!switchOn) return Verdict.Off
        val fp = fingerprint(shown)
        if (fp != fingerprint(confirming)) return Verdict.Changed
        if (fp in applied) return Verdict.Duplicate
        val age = now - shown.createdAt
        if (age < 0 || age >= TTL_MILLIS) return Verdict.Expired
        return Verdict.Ok
    }

    sealed class ReadBack {
        /** The book shows exactly what was confirmed. */
        object Done : ReadBack()
        /** The book could not be read, or shows something else: say "not sure", never "done". */
        object NotSure : ReadBack()
    }

    /**
     * After a confirmed write: [Done][ReadBack.Done] only when the book was read ([bookNow] non-null) and shows
     * [expectedAfter] (both trimmed). An empty expectation cannot be checked and is [NotSure][ReadBack.NotSure].
     */
    fun readBack(expectedAfter: String, bookNow: String?): ReadBack {
        if (bookNow == null) return ReadBack.NotSure
        val want = expectedAfter.trim()
        if (want.isEmpty()) return ReadBack.NotSure
        return if (bookNow.trim() == want) ReadBack.Done else ReadBack.NotSure
    }

    /** One row of the change list the owner can read. */
    data class Change(
        val at: Long,
        val kind: ActionKind,
        val subject: Long,
        val summary: String,
        val outcome: ReadBack,
    )

    private const val FIELD = '|'
    private const val VERSION = "1"

    /** One line per change: 1|at|kind|subject|D or N|summary, the summary escaped. */
    fun encodeLog(changes: List<Change>): String = buildString {
        for (c in changes) {
            append(VERSION).append(FIELD)
            append(c.at).append(FIELD)
            append(c.kind.name).append(FIELD)
            append(c.subject).append(FIELD)
            append(if (c.outcome is ReadBack.Done) "D" else "N").append(FIELD)
            append(escape(c.summary))
            append('\n')
        }
    }

    /** Reads what [encodeLog] wrote. A malformed line is skipped; this never throws. */
    fun decodeLog(text: String?): List<Change> {
        if (text.isNullOrEmpty()) return emptyList()
        val out = ArrayList<Change>()
        for (line in text.split('\n')) {
            val row = try { decodeLine(line.removeSuffix("\r")) } catch (e: Exception) { null }
            if (row != null) out.add(row)
        }
        return out
    }

    private fun decodeLine(line: String): Change? {
        if (line.isEmpty()) return null
        val parts = line.split(FIELD)
        if (parts.size != 6 || parts[0] != VERSION) return null
        val at = parts[1].toLongOrNull() ?: return null
        val kind = ActionKind.values().firstOrNull { it.name == parts[2] } ?: return null
        val subject = parts[3].toLongOrNull() ?: return null
        val outcome = when (parts[4]) {
            "D" -> ReadBack.Done
            "N" -> ReadBack.NotSure
            else -> return null
        }
        val summary = unescape(parts[5]) ?: return null
        return Change(at, kind, subject, summary, outcome)
    }

    /**
     * The list after adding [c]: rows older than 90 days before [now] dropped, oldest first and newest last,
     * at most [KEEP_MAX] rows (the oldest go first).
     */
    fun keep(changes: List<Change>, c: Change, now: Long): List<Change> {
        val cutoff = now - KEEP_MILLIS
        val fresh = (changes + c).filter { it.at >= cutoff }.sortedBy { it.at }
        return if (fresh.size > KEEP_MAX) fresh.subList(fresh.size - KEEP_MAX, fresh.size).toList() else fresh
    }

    private fun escape(s: String): String = buildString {
        for (ch in s) {
            when (ch) {
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                FIELD -> append("\\p")
                else -> append(ch)
            }
        }
    }

    /** Undoes [escape]; an unknown or cut escape is null (the line is skipped). */
    private fun unescape(s: String): String? {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch != '\\') { sb.append(ch); i++; continue }
            if (i + 1 >= s.length) return null
            when (s[i + 1]) {
                '\\' -> sb.append('\\')
                'n' -> sb.append('\n')
                'r' -> sb.append('\r')
                't' -> sb.append('\t')
                'p' -> sb.append(FIELD)
                else -> return null
            }
            i += 2
        }
        return sb.toString()
    }
}
