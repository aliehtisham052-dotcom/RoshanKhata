package com.innovation313.roshankhata.data

/**
 * Which stage a miss went wrong at, as far as the gold data can tell (Marhala 2, plan step "stage tag on every miss").
 * REPORT ONLY: the baseline prints it; no test gates on a count. Pure functions of labels, never of a sentence.
 *
 * What the gold rows hold: held-out has a meaning label (plus {NAME}/{ITEM} slots and a digit amount); the owner's lists hold
 * the readings that are right ("Figure:TO_GET|Figure:NOT_PAID"); a review row holds the reading it had when judged OK. So only
 * these can be told apart: a reading asked back or unknown (HELD), another meaning (KIND_OR_MEANING), another facet of the
 * same family (SAME_FAMILY), the other side of the money (SLOT_SIDE), another span (SPAN); and, in a row whose label is right,
 * a wrong side, amount, person, product or span ([Slot]). Normalization, dialogue, query contract, formula and renderer are
 * NOT separable: no row stores the cleaned sentence, the turn, the query or the answer text, only the final reading.
 */
object HudhudStages {
    enum class Stage { HELD, KIND_OR_MEANING, SAME_FAMILY, SLOT_SIDE, SPAN, NO_GOLD, OTHER }
    enum class Slot { SIDE, AMOUNT, PERSON, PRODUCT, DAYS }

    private val heldKinds = setOf("Unsure", "Unknown", "DidYouMean", "NeedName", "NeedGoods", "needs_name", "(none)")

    private fun family(r: String) = r.substringBefore(':')
    private fun isHeld(r: String) = family(r) in heldKinds

    /**
     * The stage of a reading [got] that is not right for a row whose right readings are [expected] (a reading starting with any
     * of them, or exactly one of them when [exact], as the review sets and the held-out labels are). Null when it is right.
     * [sideOf] / [windowOf] say the side and the span a reading names (the shown spelling by default; the held-out labels pass their own).
     */
    fun classify(
        expected: List<String>, got: String, exact: Boolean = false,
        sideOf: (String) -> HudhudEntities.Side? = HudhudEntities::sideOfShown,
        windowOf: (String) -> VoiceQuestion.Window? = HudhudEntities::windowOfShown,
    ): Stage? {
        if (expected.isEmpty() || got.isBlank()) return Stage.OTHER
        if (expected.any { if (exact) got == it else got.startsWith(it) }) return null
        if (isHeld(got) && expected.none { isHeld(it) }) return Stage.HELD
        val gs = sideOf(got)
        if (gs != null && expected.any { sideOf(it)?.opposite == gs }) return Stage.SLOT_SIDE
        val gw = windowOf(got)
        if (gw != null && expected.any { e -> windowOf(e).let { it != null && it != gw } }) return Stage.SPAN
        if (expected.any { family(it) == family(got) && family(it).isNotEmpty() }) return Stage.SAME_FAMILY
        return Stage.KIND_OR_MEANING
    }

    /** The slots a reading got wrong (only "wrong": the other side, amount, person, product or span; a choice or a missing one is not). */
    fun wrongSlots(wrong: Collection<Slot>): List<Slot> = Slot.values().filter { it in wrong }
}
