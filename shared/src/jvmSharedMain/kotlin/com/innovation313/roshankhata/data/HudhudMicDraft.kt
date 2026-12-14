package com.innovation313.roshankhata.data

/**
 * What the Khata screen's microphone may fill in (10 Dec 2026, BC-927, the round-5 review's M3): the screen reads the sentence with
 * [VoiceEntry.parse], which takes the first figure and the first name it meets and sees none of Hudhud's gates. "Tariq Butt ne 9000 ke
 * bill ke 4000 diye" opened "I got 9000" (the bill, not the payment); "Farhan ne Usman ki taraf se 900 diye" put the money on Farhan;
 * "Bilal ne 1200 diye, 1300 diye" the first of two figures. Now the same sentence is also read by [Hudhud.understand] — every gate of
 * the assistant's included — and the amount, the side and the man are offered only when that reading is ONE entry that says the same
 * amount, for the same one man (when the screen found one) and the same side (when parse said one). Anything else — two entries,
 * nothing drafted, another figure, another man, the other side — opens the customer's page with the amount EMPTY and no side: the
 * owner types it. Nothing is ever saved here. Shared because it is pure reading; the screen that asks it is the phone's alone (the
 * computer has no microphone entry).
 */
object KhataMicDraft {

    /** What may be filled in: [amount] null means the form opens with the amount empty; [isGiven] null means no side is chosen. */
    data class Draft(val amount: Double?, val isGiven: Boolean?, val agreed: Boolean)

    /**
     * The microphone's [amount] (null or 0: none said), [isGiven] and the one man it chose ([partyId]; null when the owner will pick
     * from a list), checked against Hudhud's own reading of [heard] over [names]. With no amount said (goods with no price: the form asks
     * for the amount) only the side is checked: it is kept when Hudhud's reading is one entry of that side for that man (14 Dec 2026,
     * BC-1003). The side used to be kept unchecked, so a sentence Hudhud withholds — two doers ("Kamran ne maal diya main 2 bori de
     * aaya"), a stranger's goods ("Aslam ne Kamran ko 2 bori urea di", "Kamran ne Aslam ko 2 bori di"), the doubtful lone "n" ("Kamran n
     * 2 bori li"), a third person's goods ("Kamran ne 2 bori mangi, usne Aslam ko 2 bori di") — opened the form on a side.
     */
    fun agreed(heard: String, names: List<Hudhud.Name>, amount: Double?, isGiven: Boolean?, partyId: Long?, language: String?): Draft {
        if ((amount == null || amount <= 0.0) && isGiven == null) return Draft(amount, null, agreed = true)
        val read = try {
            Hudhud.understand(heard, names, emptyList(), language)
        } catch (e: Exception) {
            // A reader that fails decides nothing: the safe default.
            return Draft(null, null, agreed = false)
        }
        if (amount == null || amount <= 0.0) {
            // No figure said: the side only, and only Hudhud's own one entry with no amount of his either (a figure he read and the
            // screen did not is a disagreement).
            val goods = read as? Hudhud.Ask.Entry
            val sameSide = goods != null && !goods.priced && goods.isGiven == isGiven && (partyId == null || goods.ids == listOf(partyId))
            val askedGoods = read as? Hudhud.Ask.DidYouMean
            val sameAskedSide = askedGoods != null && askedGoods.unsure == Hudhud.Unsure.PERSON && partyId == null && askedGoods.options.isNotEmpty() &&
                askedGoods.options.all { o -> o is Hudhud.Ask.Entry && !o.priced && o.isGiven == isGiven }
            return if (sameSide || sameAskedSide) Draft(amount, isGiven, agreed = true) else Draft(amount, null, agreed = false)
        }
        val one = read as? Hudhud.Ask.Entry
        val same = one != null && one.priced && Money.same(one.amount, amount) &&
            (partyId == null || one.ids == listOf(partyId)) && (isGiven == null || one.isGiven == isGiven)
        // Two men the word fits (14 Dec 2026, BC-930, the owner's decision of 12 Dec): Hudhud asks which one ([Hudhud.Unsure.PERSON]);
        // the screen's picker is that question — nothing is drafted until he taps a man, and the entry is then made for that one. So
        // the amount and side are kept for after the tap only when the screen chose nobody itself (its picker shows), and the asked
        // entry is the same amount and side for every man. A man the screen chose where Hudhud asks which: the safe default.
        val asked = read as? Hudhud.Ask.DidYouMean
        val sameAsked = asked != null && asked.unsure == Hudhud.Unsure.PERSON && partyId == null && asked.options.isNotEmpty() &&
            asked.options.all { o -> o is Hudhud.Ask.Entry && o.priced && Money.same(o.amount, amount) && (isGiven == null || o.isGiven == isGiven) }
        // "Rafiq ko 500,600 diye" ([Hudhud.Unsure.AMOUNT], BC-931) is no Entry: the amount is left empty for the owner to type.
        return if (same || sameAsked) Draft(amount, isGiven, agreed = true) else Draft(null, null, agreed = false)
    }
}
