package com.innovation313.roshankhata.data

/**
 * What a note teaches Hudhud (D75, 4 Dec 2026): a WORD he means ("mal = Urea"), a way he is ADDRESSed, a MANNER he wants, or a
 * standing shop FACT.
 */
enum class NoteKind { WORD, ADDRESS, MANNER, FACT }

/** One note of the shop's notebook. [id] never changes once given; [text] is as the owner saved it, already cleaned. */
data class Note(val id: Long, val kind: NoteKind, val text: String, val createdAt: Long, val updatedAt: Long)

/**
 * The rules of the per-business notebook (D75), pure Kotlin so the phone, the computer and a test all use the same ones: at most
 * [MAX_CHARS] characters a note (trimmed, spaces collapsed, never blank), at most [MAX_NOTES] notes (the next one is REFUSED, an old one
 * is never dropped to make room), and never anything that looks like a PIN, password, OTP, CVV or a card/account number ([refuses]).
 * There is no automatic add: a note exists only because the owner tapped save. A damaged stored line is skipped, never an error.
 * The phone's storage is app/.../data/NotebookStore.kt.
 */
object HudhudNotebook {

    const val MAX_CHARS = 300
    const val MAX_NOTES = 100

    /** How an add or an edit ended. Only [Added] and [Edited] changed the list. */
    sealed class Result {
        data class Added(val note: Note) : Result()
        data class Edited(val note: Note) : Result()
        /** Nothing but spaces. */
        object Blank : Result()
        /** Longer than [MAX_CHARS] after cleaning. */
        object TooLong : Result()
        /** Already [MAX_NOTES] notes. */
        object Full : Result()
        /** Looks like a PIN, password, OTP, CVV or a card/account number ([refuses]). */
        object Refused : Result()
        /** No note has that id. */
        object Missing : Result()
        /** The phone could not read or write its notebook (NotebookStore); nothing changed. */
        object Failed : Result()
    }

    /** Trimmed, every run of whitespace (newlines and tabs too) made one space. */
    fun clean(text: String): String {
        val sb = StringBuilder(text.length)
        var space = false
        for (c in text.trim()) {
            if (c.isWhitespace()) {
                space = true
            } else {
                if (space && sb.isNotEmpty()) sb.append(' ')
                space = false
                sb.append(c)
            }
        }
        return sb.toString()
    }

    /** The words that announce a secret; a run of 3+ digits within [SECRET_GAP] characters after one is refused. */
    private val SECRET_WORDS = listOf("password", "passcode", "pin", "otp", "cvv", "پاسورڈ", "پن", "पासवर्ड", "पिन")
    private const val SECRET_GAP = 12
    private const val SECRET_DIGITS = 3
    /** A run this long or longer is a card, IBAN or account number, never a phone number (11-12 digits). */
    private const val CARD_DIGITS = 13

    /**
     * True when [text] must never be kept: a run of [CARD_DIGITS] or more digits (single spaces or dashes allowed between them, so
     * "4111 1111 1111 1111" counts as 16), or one of the secret words (pin, password, passcode, otp, cvv, and پن, پاسورڈ, पिन, पासवर्ड)
     * followed within [SECRET_GAP] characters by a run of [SECRET_DIGITS] or more digits. A shop phone number ("03001234567", 11 digits)
     * is allowed. Any script's digits count (Urdu ۰-۹ too).
     */
    fun refuses(text: String): Boolean {
        val runs = digitRuns(text)
        if (runs.any { it.digits >= CARD_DIGITS }) return true
        val lower = text.lowercase()
        for (word in SECRET_WORDS) {
            var from = 0
            while (true) {
                val at = lower.indexOf(word, from)
                if (at < 0) break
                from = at + 1
                val end = at + word.length
                if (!isBoundary(lower, at - 1) || !isBoundary(lower, end)) continue
                if (runs.any { it.start >= end && it.start - end <= SECRET_GAP && it.digits >= SECRET_DIGITS }) return true
                // "4821 mera ATM PIN hai", "1234 is my password": the figure said first is as much a secret (R8c-20).
                if (runs.any { it.end <= at && at - it.end <= SECRET_GAP && it.digits in SECRET_DIGITS..8 }) return true
            }
        }
        return false
    }

    private class Run(val start: Int, val end: Int, val digits: Int)

    /** The digit runs of [text]: digits, with one space or dash allowed between two digits. */
    private fun digitRuns(text: String): List<Run> {
        val out = ArrayList<Run>()
        var i = 0
        while (i < text.length) {
            if (!text[i].isDigit()) { i++; continue }
            val start = i
            var digits = 0
            while (i < text.length) {
                if (text[i].isDigit()) {
                    digits++; i++
                } else if ((text[i] == ' ' || text[i] == '-') && i + 1 < text.length && text[i + 1].isDigit()) {
                    i++
                } else break
            }
            out.add(Run(start, i, digits))
        }
        return out
    }

    /** True when [i] is outside [s] or not part of a word (a letter, a digit or a joining mark), so "pin" in "shopping" is no word. */
    private fun isBoundary(s: String, i: Int): Boolean {
        if (i < 0 || i >= s.length) return true
        val c = s[i]
        if (c.isLetterOrDigit()) return false
        val t = Character.getType(c)
        return t != Character.NON_SPACING_MARK.toInt() && t != Character.COMBINING_SPACING_MARK.toInt()
    }

    private fun lengthOf(text: String) = text.codePointCount(0, text.length)

    /** What is wrong with [cleaned] as a note's text, or null when it may be kept. */
    private fun problem(cleaned: String): Result? = when {
        cleaned.isEmpty() -> Result.Blank
        lengthOf(cleaned) > MAX_CHARS -> Result.TooLong
        refuses(cleaned) -> Result.Refused
        else -> null
    }

    /** [notes] with a new note of [kind] and [text] (cleaned) at the end, or [notes] unchanged and why not. */
    fun add(notes: List<Note>, kind: NoteKind, text: String, now: Long): Pair<List<Note>, Result> {
        val cleaned = clean(text)
        problem(cleaned)?.let { return notes to it }
        if (notes.size >= MAX_NOTES) return notes to Result.Full
        // Never an id a note had before, as long as the clock moves forward: a screen holding a deleted note's id cannot reach a new one.
        val id = maxOf((notes.maxOfOrNull { it.id } ?: 0L) + 1L, now, 1L)
        val note = Note(id, kind, cleaned, now, now)
        return (notes + note) to Result.Added(note)
    }

    /** [notes] with note [id]'s text (and [kind], when given) changed, in place; its id and createdAt stay. */
    fun edit(notes: List<Note>, id: Long, text: String, now: Long, kind: NoteKind? = null): Pair<List<Note>, Result> {
        val old = notes.firstOrNull { it.id == id } ?: return notes to Result.Missing
        val cleaned = clean(text)
        problem(cleaned)?.let { return notes to it }
        val note = old.copy(kind = kind ?: old.kind, text = cleaned, updatedAt = now)
        return notes.map { if (it.id == id) note else it } to Result.Edited(note)
    }

    /** [notes] without note [id] (unchanged when there is none). */
    fun delete(notes: List<Note>, id: Long): List<Note> = notes.filter { it.id != id }

    /** One line per note: id|KIND|createdAt|updatedAt|text, the text escaped (\\ \n \r \t and \p for |) so any character survives. */
    fun encode(notes: List<Note>): String =
        notes.joinToString("\n") { n ->
            n.id.toString() + "|" + n.kind.name + "|" + n.createdAt.toString() + "|" + n.updatedAt.toString() + "|" + escape(n.text)
        }

    /**
     * The notes of [text], oldest line first. A malformed line, a repeated id, a blank, too long or refused text is skipped; at most
     * [MAX_NOTES] are kept (the first ones). Never throws.
     */
    fun decode(text: String): List<Note> {
        val out = ArrayList<Note>()
        val seen = HashSet<Long>()
        try {
            for (raw in text.split('\n')) {
                if (out.size >= MAX_NOTES) break
                val parts = raw.removeSuffix("\r").split('|', limit = 5)
                if (parts.size != 5) continue
                val id = parts[0].trim().toLongOrNull() ?: continue
                val kind = NoteKind.values().firstOrNull { it.name == parts[1].trim() } ?: continue
                val created = parts[2].trim().toLongOrNull() ?: continue
                val updated = parts[3].trim().toLongOrNull() ?: continue
                val body = unescape(parts[4]) ?: continue
                if (id <= 0L || created < 0L || updated < 0L) continue
                if (body.isBlank() || lengthOf(body) > MAX_CHARS || refuses(body)) continue
                if (!seen.add(id)) continue
                out.add(Note(id, kind, body, created, updated))
            }
        } catch (e: Exception) {
            // A damaged notebook gives what was read before the damage, never an error.
        }
        return out
    }

    private fun escape(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (c in s) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '|' -> sb.append("\\p")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    /** The text of an escaped field, or null when it holds a raw separator or an unknown or cut-off escape. */
    private fun unescape(s: String): String? {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '|' || c == '\n' || c == '\r') return null
            if (c != '\\') { sb.append(c); i++; continue }
            if (i + 1 >= s.length) return null
            when (s[i + 1]) {
                '\\' -> sb.append('\\')
                'n' -> sb.append('\n')
                'r' -> sb.append('\r')
                't' -> sb.append('\t')
                'p' -> sb.append('|')
                else -> return null
            }
            i += 2
        }
        return sb.toString()
    }
}

/**
 * Hudhud reading the owner's notebook when asked (7 Dec 2026, BC-807, D75): a plain search, read only. A note matches when every word
 * asked is one of its words, or begins one of them with three letters or more ("urea" finds "Urea-wala"), compared as Hudhud hears words
 * ([VoiceQuestion.normalise]: case, marks and the Devanagari nukta set aside). No word asked: every note. Newest first (the last
 * changed). Nothing in a note is obeyed: it is shown as he wrote it (D76).
 */
object HudhudNotebookSearch {
    /** Notes shown on one card; the rest are counted. */
    const val SHOWN = 5

    fun find(notes: List<Note>, words: List<String>): List<Note> {
        val asked = words.map { VoiceQuestion.normalise(it) }.filter { it.isNotEmpty() }
        val newest = notes.sortedWith(compareByDescending<Note> { it.updatedAt }.thenByDescending { it.id })
        if (asked.isEmpty()) return newest
        return newest.filter { n ->
            val own = VoiceQuestion.normalise(n.text).split(' ').filter { it.isNotEmpty() }
            asked.all { a -> own.any { w -> w == a || (a.length >= 3 && w.startsWith(a)) } }
        }
    }
}
