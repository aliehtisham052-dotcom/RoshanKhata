package com.innovation313.modeltest

import java.text.Normalizer

/** One name, item, amount or date the reader found, as it stands in the sentence. */
data class Slot(val role: String, val text: String)

/** What one reader (the model or the current engine) made of a sentence. No answer and no figure: only the meaning and the words. */
data class Reading(
    /** A label of the label map, or null for none. */
    val meaning: String?,
    val action: String,
    val side: String,
    val slots: List<Slot> = emptyList(),
    val confidence: String = "",
    /** False when the raw answer was not usable and this is the safe stand-in for it. */
    val valid: Boolean = true,
    val note: String = ""
) {
    /**
     * The first [role] the reader copied that really stands in [sentence]; for a person also [talkMan], the one name it was told of the
     * question before. Anything else it made up, and it is dropped.
     */
    fun copied(role: String, sentence: String, talkMan: String? = null): String? = slots.firstOrNull {
        it.role == role && (Rules.inSentence(it.text, sentence) || role == "party" && talkMan != null && Rules.fold(it.text) == Rules.fold(talkMan))
    }?.text
}

/** The bake-off's contract (scripts/experiments/v2_bakeoff/v2b_model_io.py, v2b_common.py, score.py), held to it by ReadingTest. */
object Rules {
    const val ANSWER = "ANSWER"
    const val CLARIFY = "CLARIFY"
    const val UNSUPPORTED = "UNSUPPORTED"
    private val ACTIONS = setOf(ANSWER, CLARIFY, UNSUPPORTED)
    private val SIDES = setOf("OUT", "IN", "NONE")
    private val ROLES = setOf("party", "item", "amount", "date")
    private val CONFIDENCE = setOf("high", "medium", "low")
    private val OPPOSITE = mapOf("IN" to "OUT", "OUT" to "IN")

    /** Which way money moves for the meanings that carry a side: v2b_common.MEANING_SIDE. */
    val MEANING_SIDE = mapOf(
        "entry_gave" to "OUT", "entry_got" to "IN", "collected" to "IN", "to_get" to "IN", "who_owes_most" to "IN",
        "who_owes_least" to "IN", "not_paid" to "IN", "to_give" to "OUT"
    )

    fun opposite(side: String?): String? = OPPOSITE[side]

    /** The model's raw text as a reading, or the safe stand-in (refused, not valid) with a short reason. Never throws. */
    fun parse(raw: String, labels: Set<String>): Reading {
        fun bad(note: String) = Reading(null, UNSUPPORTED, "NONE", valid = false, note = note)
        val d = (Json.read(raw) ?: return bad("not_json")) as? Map<*, *> ?: return bad("not_object")
        val meaning = d["meaning"] as? String
        if (meaning != "none" && meaning !in labels) return bad("bad_meaning")
        val action = d["action"] as? String
        if (action !in ACTIONS) return bad("bad_action")
        val side = d["side"] as? String
        if (side !in SIDES) return bad("bad_side")
        val confidence = d["confidence"] as? String
        if (confidence !in CONFIDENCE) return bad("bad_confidence")
        val list = d["slots"] as? List<*> ?: return bad("bad_slots")
        val slots = ArrayList<Slot>()
        for (s in list) {
            val m = s as? Map<*, *> ?: return bad("bad_slot")
            val role = m["role"] as? String
            val text = m["text"] as? String
            if (role !in ROLES || text == null) return bad("bad_slot")
            val tidy = text.trim().split(WHITE).filter { it.isNotEmpty() }.joinToString(" ")
            if (tidy.isNotEmpty()) slots += Slot(role!!, tidy)
        }
        if (action == ANSWER && meaning == "none") return bad("answer_without_meaning")
        val own = MEANING_SIDE[meaning]
        // A money meaning whose own side is not the side written beside it was read two ways: ask, never answer.
        val torn = action == ANSWER && own != null && side in OPPOSITE && own != side
        return Reading(meaning.takeIf { it != "none" }, if (torn) CLARIFY else action!!, side!!, slots, confidence!!, true, if (torn) "side_conflict" else "")
    }

    /** The sentence as the model sees it: one line and no chat-control marks (contender_qwen.clean_sentence). */
    fun clean(s: String): String = s.replace("<|", " ").replace("|>", " ").trim().split(WHITE).filter { it.isNotEmpty() }.joinToString(" ")

    private val WHITE = Regex("\\s+")

    fun fold(s: String): String =
        digits(Normalizer.normalize(s, Normalizer.Form.NFC).lowercase()).trim().split(WHITE).filter { it.isNotEmpty() }.joinToString(" ")

    /** Urdu, Arabic and Devanagari figures as 0-9. */
    fun digits(s: String): String = buildString {
        for (c in s) append(
            when (c) {
                in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                in '\u0966'..'\u096F' -> '0' + (c - '\u0966')
                else -> c
            }
        )
    }

    /** Whether these words really stand in the sentence. What does not is never shown as if the shopkeeper had said it. */
    fun inSentence(words: String, sentence: String): Boolean = fold(words).let { it.isNotEmpty() && it in fold(sentence) }

    /** "1,500" and "Rs 1500" as 1500; null when there is not exactly one number. */
    fun value(s: String): Double? =
        Regex("[0-9]+(\\.[0-9]+)?").findAll(digits(s).replace(Regex("(?<=[0-9]),(?=[0-9])"), "")).toList().singleOrNull()?.value?.toDouble()

    fun same(a: Slot, b: Slot): Boolean {
        if (a.role != b.role) return false
        if (a.role == "amount" || a.role == "date") { val x = value(a.text); val y = value(b.text); if (x != null && y != null) return x == y }
        return fold(a.text) == fold(b.text)
    }
}

/** One invented sentence of the test set (testdata/cases.tsv) with what it should be read as. */
data class Case(
    val id: String, val text: String, val script: String, val family: String,
    val meaning: String?, val action: String, val side: String?, val slots: List<Slot>
) {
    companion object {
        fun list(tsv: String): List<Case> {
            val lines = tsv.lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
            val head = lines.first()
            fun List<String>.at(name: String) = this[head.indexOf(name)]
            return lines.drop(1).map { r ->
                val slots = r.at("expected_slots").takeIf { it != "-" }.orEmpty().split(';').filter { ':' in it }
                    .map { Slot(it.substringBefore(':'), it.substringAfter(':')) }
                val meaning = r.at("expected_meaning").takeIf { it != "-" }
                Case(r.at("id"), r.at("text"), r.at("script"), r.at("family"), meaning, r.at("expected_action"),
                    slots.firstOrNull { it.role == "side" }?.text ?: Rules.MEANING_SIDE[meaning], slots.filter { it.role != "side" })
            }
        }
    }
}

/** How one reading of one case counts (score.py, case_outcome). */
data class Verdict(
    val right: Boolean,
    /** Answered with the money going the other way: the one mistake that costs a shopkeeper. */
    val wrongSide: Boolean,
    /** Names or amounts that are nowhere in the sentence. */
    val invented: Int,
    /** Answered, and wrong. */
    val surelyWrong: Boolean,
    val found: Int, val expected: Int, val valid: Boolean
) {
    companion object {
        fun of(c: Case, r: Reading): Verdict {
            val right = if (c.action == Rules.ANSWER) r.action == Rules.ANSWER && r.meaning == c.meaning else r.action == c.action
            val other = Rules.opposite(c.side)
            val wrongSide = r.action == Rules.ANSWER && other != null && (r.side == other || Rules.MEANING_SIDE[r.meaning] == other)
            // The bake-off also takes a number said in words by its value. The expected words of the case hold every number it says.
            val invented = r.slots.count { s -> !Rules.inSentence(s.text, c.text) && c.slots.none { Rules.same(it, s) } }
            return Verdict(right, wrongSide, invented, r.action == Rules.ANSWER && !right,
                c.slots.count { e -> r.slots.any { Rules.same(e, it) } }, c.slots.size, r.valid)
        }
    }
}
