package com.innovation313.roshankhata.data

/**
 * Whose paper is it, when the paper keeps only a name (BC-877, 14 Dec 2026).
 *
 * An invoice keeps the customer's name as it was written, never a link to his account (Invoice.customerName). When two customers
 * share that name, the name alone cannot say which man an invoice was written to, and the last-invoice card once showed the
 * newest invoice of the name, with its lines and rates, as the chosen man's even when it was the other man's.
 *
 * The one fact an invoice may carry that tells them apart is the phone printed on it (Invoice.customerPhone). [ownerOf] compares
 * that phone with the chosen man's phone and the other same-name men's phones, digits only, the last ten (so "0300 0000005" and
 * "+92 300 0000005" are one number). It answers [Owner.MINE] only when the invoice's phone is his and nobody else's; any doubt is
 * [Owner.UNKNOWN], and an unknown paper is never shown as his: a wrong person's invoice is worse than "can't tell" (lesson 151).
 * Pure Kotlin, so the phone, the computer and a test use the same rule.
 */
object HudhudPaperOwner {

    enum class Owner { MINE, OTHER, UNKNOWN }

    /** The fewest digits a phone must have to be compared at all; a shorter one tells nobody apart. */
    const val MIN_DIGITS = 7

    /** The comparable key of a phone: its digits, the last ten; null when it has fewer than [MIN_DIGITS]. */
    fun phoneKey(phone: String?): String? {
        val digits = phone?.mapNotNull { c -> Character.digit(c, 10).takeIf { it >= 0 } }?.joinToString("") ?: return null
        return if (digits.length < MIN_DIGITS) null else digits.takeLast(10)
    }

    /**
     * Whose is a paper whose printed phone is [paperPhone], asked of the man whose phone is [mine], when [others] are the phones of
     * the other customers who share his name.
     */
    fun ownerOf(paperPhone: String?, mine: String?, others: List<String?>): Owner {
        val paper = phoneKey(paperPhone) ?: return Owner.UNKNOWN
        val his = phoneKey(mine)
        val theirs = others.mapNotNull { phoneKey(it) }.toSet()
        return when {
            his != null && paper == his && paper !in theirs -> Owner.MINE
            paper in theirs && paper != his -> Owner.OTHER
            else -> Owner.UNKNOWN
        }
    }

    /**
     * Whether a paper is provably NOT the man's, with no same-name customer in the book (the review of BC-877, M2): the other Ali Raza
     * may have been deleted, or a walk-in typed with the same name. When the man keeps a phone and the paper prints a different valid
     * phone, it is not his.
     */
    fun provablyNotHis(paperPhone: String?, mine: String?): Boolean {
        val paper = phoneKey(paperPhone) ?: return false
        val his = phoneKey(mine) ?: return false
        return paper != his
    }

    /** The trimmed, lower-cased form a written name is compared in (as the last-invoice card always did). */
    fun nameKey(name: String): String = name.trim().lowercase(java.util.Locale.ROOT)
}
