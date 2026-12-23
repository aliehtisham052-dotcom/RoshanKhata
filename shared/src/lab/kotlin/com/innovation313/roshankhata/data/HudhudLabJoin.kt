package com.innovation313.roshankhata.data

/** Whose reading answers in the lab build: the owner's own switch. */
enum class LabMode { BOTH, TODAY, MODEL }

/**
 * Today's reader and the model put together (the rule of w23/wp22_LAB.md; ONLY in the lab build, as [HudhudLabDoor]). It chooses between
 * two readings and never makes a third: no figure, no name and no side is written here.
 */
object HudhudLabJoin {

    enum class Why {
        /** Both read the same. */
        AGREE,
        /** Today's reader was not sure and the model's reading was accepted. */
        MODEL,
        /** Today's reading stands. */
        TODAY,
        /** Today's stands and the model read another meaning: said in the line, its answer one tap away ([Joined.other]). */
        TODAY_OTHER,
        ASKED_SIDE, ASKED_PERSON, ASKED_AMOUNT,
        /** The switch is on the model alone and it gave nothing the rules accept. */
        NOTHING
    }

    data class Joined(val ask: Hudhud.Ask, val why: Why, val other: Hudhud.Ask? = null)

    private val BALANCE = setOf("to_get", "to_give")

    /**
     * A reading today's engine does not stand on: not understood, a guess, a choice of meanings, "whose?", small talk. A refusal (off the
     * book, a medicine, a tax), a command to his voice and a goodbye are firm.
     */
    internal fun weak(a: Hudhud.Ask): Boolean = when (a) {
        Hudhud.Ask.Unknown, Hudhud.Ask.Abilities, Hudhud.Ask.Salaam, Hudhud.Ask.Hello -> true
        is Hudhud.Ask.Guessed, is Hudhud.Ask.NeedName, is Hudhud.Ask.NeedGoods -> true
        is Hudhud.Ask.DidYouMean -> a.unsure == null || a.unsure == Hudhud.Unsure.KIND
        is Hudhud.Ask.Chat -> a.talk != Hudhud.Talk.BYE
        else -> false
    }

    /** [asked]: the model's reading as the engine accepts it ([HudhudLabDoor.ask]), null for none. [said]: what it said, null for no answer. */
    fun join(mode: LabMode, today: Hudhud.Ask, said: HudhudLabDoor.Said?, asked: Hudhud.Ask?, names: List<Hudhud.Name> = emptyList()): Joined {
        if (mode == LabMode.TODAY) return Joined(today, Why.TODAY)
        if (mode == LabMode.MODEL) return if (asked == null) Joined(Hudhud.Ask.Unknown, Why.NOTHING) else Joined(asked, Why.MODEL)
        if (said == null || asked == null) return Joined(today, Why.TODAY)
        val mine = HudhudLabDoor.inner(today)
        if (weak(today)) return when {
            asked == mine -> Joined(mine, Why.AGREE)
            // "Whose?" from both is one question.
            asked is Hudhud.Ask.NeedName || asked is Hudhud.Ask.NeedGoods -> Joined(today, Why.TODAY)
            else -> Joined(asked, Why.MODEL)
        }
        if (mine is Hudhud.Ask.Entry) return money(mine, said, names)
        val a = HudhudLabDoor.meaning(mine)
        val b = said.label
        // What is owed to the shop and what the shop owes: the same question with the money the other way.
        if (a in BALANCE && b in BALANCE && a != b) {
            return Joined(Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE)),
                Hudhud.Unsure.SIDE), Why.ASKED_SIDE)
        }
        if (a == null || a != b) {
            // A draft is never put over a question the engine read firmly, not even a tap away.
            return if (asked is Hudhud.Ask.Entry || asked is Hudhud.Ask.Entries || HudhudLabJoin.weak(asked)) Joined(today, Why.TODAY)
            else if (asked == mine) Joined(today, Why.AGREE) else Joined(today, Why.TODAY_OTHER, asked)
        }
        return person(mine, said, names)?.let { Joined(it, Why.ASKED_PERSON) } ?: Joined(today, Why.AGREE)
    }

    /** An entry today's engine reads: the model may only make it ask, never change it. */
    private fun money(e: Hudhud.Ask.Entry, said: HudhudLabDoor.Said, names: List<Hudhud.Name>): Joined {
        if (said.label != "entry_gave" && said.label != "entry_got") return Joined(e, Why.TODAY)
        val given = said.label == "entry_gave"
        if (given != e.isGiven) {
            return Joined(Hudhud.Ask.DidYouMean(listOf(e.copy(isGiven = true), e.copy(isGiven = false)), Hudhud.Unsure.SIDE), Why.ASKED_SIDE)
        }
        person(e, said, names)?.let { return Joined(it, Why.ASKED_PERSON) }
        val n = said.amount
        if (n != null && n > 0.0 && e.priced && n != e.amount) {
            return Joined(Hudhud.Ask.DidYouMean(listOf(e, e.copy(amount = n)), Hudhud.Unsure.AMOUNT), Why.ASKED_AMOUNT)
        }
        return Joined(e, Why.AGREE)
    }

    /** "Which man?" when each reader names one man and not the same one; null when they do not disagree. */
    private fun person(mine: Hudhud.Ask, said: HudhudLabDoor.Said, names: List<Hudhud.Name>): Hudhud.Ask? {
        val one = HudhudLabDoor.people(mine).singleOrNull() ?: return null
        val two = said.party?.let { HudhudLabDoor.man(it, names) }?.singleOrNull() ?: return null
        if (one == two) return null
        return Hudhud.Ask.DidYouMean(listOf(mine, HudhudLabDoor.of(mine, listOf(two))), Hudhud.Unsure.PERSON, men = listOf(one, two))
    }

    /** The two sums of a question [Why.ASKED_AMOUNT], which AnswerBook has no card for; null for any other. */
    fun sums(a: Hudhud.Ask?): List<Hudhud.Ask.Entry>? =
        (a as? Hudhud.Ask.DidYouMean)?.takeIf { it.unsure == Hudhud.Unsure.AMOUNT && it.figures.isEmpty() }?.options?.filterIsInstance<Hudhud.Ask.Entry>()?.takeIf { it.size == 2 }
}
