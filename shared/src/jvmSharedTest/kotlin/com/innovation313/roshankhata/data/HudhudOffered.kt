package com.innovation313.roshankhata.data

/**
 * What an entry reading offers, for the tests that ask which men a sentence comes to, or which drafts (14 Dec 2026, BC-930): one entry,
 * the side asked first (each chip the same men), or which man asked ([Hudhud.Unsure.PERSON], the owner's decision of 12 Dec 2026) —
 * the one entry every option makes, offered to its [Hudhud.Ask.DidYouMean.men], nothing drafted until one is tapped. One spelling for
 * the tests that weigh the name step or the draft gates (lesson 128: no second copy); the question itself is held by
 * HudhudSameFirstNameEntryTest.
 */
object HudhudOffered {

    /** The entry [a] offers, with every man it offers (a which-man question: its men, in its order); null when it offers none. */
    fun entry(a: Hudhud.Ask): Hudhud.Ask.Entry? = when (a) {
        is Hudhud.Ask.Entry -> a
        is Hudhud.Ask.Guessed -> entry(a.ask)
        is Hudhud.Ask.DidYouMean -> when (a.unsure) {
            Hudhud.Unsure.PERSON -> (a.options.firstOrNull() as? Hudhud.Ask.Entry)?.copy(ids = a.men)
            Hudhud.Unsure.AMOUNT -> null
            else -> a.options.firstOrNull() as? Hudhud.Ask.Entry
        }
        else -> null
    }

    /**
     * The drafts [a] leads to as (amount, shop gave, men): one entry, each of several, each way of a side asked; a which-man question is
     * the drafts of one option with the man asked as every man offered (the entry waits for the tap, it is not one per man).
     */
    fun drafts(a: Hudhud.Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Hudhud.Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Hudhud.Ask.Entries -> a.entries.map { Triple(it.amount, it.isGiven, it.ids) }
        is Hudhud.Ask.Guessed -> drafts(a.ask)
        is Hudhud.Ask.DidYouMean -> if (a.unsure == Hudhud.Unsure.PERSON) {
            val first = a.men.firstOrNull()
            a.options.firstOrNull()?.let { o -> drafts(o).map { d -> if (d.third == listOf(first)) d.copy(third = a.men) else d } }.orEmpty()
        } else a.options.filterIsInstance<Hudhud.Ask.Entry>().filter { it.priced }.map { Triple(it.amount, it.isGiven, it.ids) }
        else -> emptyList()
    }
}
