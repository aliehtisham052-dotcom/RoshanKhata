package com.innovation313.roshankhata.data

/** What was handed on for a customer: a reminder opened in WhatsApp, a PDF shared, or a statement shared. */
enum class SentKind { REMINDER, PDF, STATEMENT }

/**
 * One line of the send log (D71, 4 Dec 2026): WHICH customer, WHAT kind, WHEN. Never any message text, so there is nowhere to put
 * one. The app hands the text to WhatsApp (or another app) and cannot see Send, so a mark means "opened" or "shared", never "delivered".
 */
data class SentMark(val partyId: Long, val kind: SentKind, val at: Long)

/**
 * The rules of the per-business send log, pure Kotlin so the phone, the computer and a test all use the same ones: kept 30 days, at most
 * [MAX_MARKS] marks, the same customer and kind within a minute is one mark, and a damaged line is skipped, never an error.
 * The phone's storage is app/.../data/SendLog.kt.
 */
object HudhudSendLog {

    const val KEEP_DAYS = 30
    const val MAX_MARKS = 500

    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val SAME_SEND_MS = 60_000L

    /** Drops marks older than [KEEP_DAYS] days and keeps the newest [MAX_MARKS], oldest first. */
    fun prune(marks: List<SentMark>, now: Long): List<SentMark> {
        val oldest = now - KEEP_DAYS * DAY_MS
        return marks.filter { it.at >= oldest }.sortedBy { it.at }.takeLast(MAX_MARKS)
    }

    /** One line per mark: partyId|KIND|millis. */
    fun encode(marks: List<SentMark>): String =
        marks.joinToString("\n") { it.partyId.toString() + "|" + it.kind.name + "|" + it.at.toString() }

    /** The marks of [text], any malformed line skipped; never throws. */
    fun decode(text: String): List<SentMark> {
        val out = ArrayList<SentMark>()
        for (raw in text.split('\n')) {
            val parts = raw.trim().split('|')
            if (parts.size != 3) continue
            val id = parts[0].trim().toLongOrNull() ?: continue
            val kind = SentKind.values().firstOrNull { it.name == parts[1].trim() } ?: continue
            val at = parts[2].trim().toLongOrNull() ?: continue
            if (at < 0L) continue
            out.add(SentMark(id, kind, at))
        }
        return out
    }

    /** [marks] pruned, with [mark] added; the same customer and kind within 60 seconds stays one mark (the newest time). */
    fun add(marks: List<SentMark>, mark: SentMark, now: Long): List<SentMark> {
        val kept = marks.filter { !(it.partyId == mark.partyId && it.kind == mark.kind && Math.abs(it.at - mark.at) < SAME_SEND_MS) }
        return prune(kept + mark, now)
    }

    /** What a document row says of where it came from ([partyOfDocument]): the khata entry it was made from, the document before it. */
    class DocLink(val sourceEntryId: Long?, val sourceDocId: Long?)

    /** How many documents back [partyOfDocument] follows a chain (a quotation made into an order, a challan, an invoice). */
    const val MAX_CHAIN = 12

    /**
     * The customer a document's PDF is for, for the log (J2, 7 Dec 2026: invoice PDFs were never logged): the khata entry it was made
     * from ([DocLink.sourceEntryId], read by [partyOfEntry]), followed back through the documents it was converted from
     * ([DocLink.sourceDocId], read by [docOf]) at most [MAX_CHAIN] steps (a loop ends there too); 0 when there is none. An invoice's
     * customer name is a typed snapshot (Invoice's own rule: no partyId), so it is never matched to a customer by its letters: a
     * document typed from scratch is not logged rather than logged against the wrong man. Inline, so the two readers may be the
     * database's suspend reads.
     */
    inline fun partyOfDocument(docId: Long, docOf: (Long) -> DocLink?, partyOfEntry: (Long) -> Long?): Long {
        var id = docId
        // A damaged loop of documents ends at the bound like a long chain: nobody's.
        repeat(MAX_CHAIN) {
            if (id <= 0L) return 0L
            val doc = docOf(id) ?: return 0L
            doc.sourceEntryId?.let { e -> return partyOfEntry(e)?.takeIf { it > 0L } ?: 0L }
            id = doc.sourceDocId ?: return 0L
        }
        return 0L
    }

    /** The marks from [dayStart] (included) to [dayEnd] (not included). */
    fun onDay(marks: List<SentMark>, dayStart: Long, dayEnd: Long): List<SentMark> =
        marks.filter { it.at >= dayStart && it.at < dayEnd }
}
