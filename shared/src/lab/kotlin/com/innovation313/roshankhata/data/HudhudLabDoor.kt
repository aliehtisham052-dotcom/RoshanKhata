package com.innovation313.roshankhata.data

/**
 * The lab build's one door into the assistant's engine (23 Dec 2026; w23/wp22_LAB.md): what a language model made of a sentence
 * becomes a question the engine itself asks of the book. ONLY in the lab build: this folder is a source folder of :shared with
 * -PkhataLab=true and of nothing else, so the app that goes to people has neither the file nor a call to it.
 *
 * It stands in the engine's package because what it needs ([Hudhud.askFor], [Hudhud.labelOf]) is the engine's own business; no line of
 * the engine is changed for it. What the model may give is a meaning and words copied from the sentence. The person, the product, the
 * amount and the days are found by the engine's own rules, and every refusal of those rules stands.
 */
object HudhudLabDoor {

    /**
     * What the model said, already held to its contract: [label] a meaning of the label map or null, [answers] false when it asked back or
     * refused, [side] OUT / IN / NONE, the first name, item and amount it copied (each standing in the sentence), [sure] false for "low".
     */
    data class Said(
        val label: String?, val answers: Boolean = true, val side: String = "NONE",
        val party: String? = null, val item: String? = null, val amount: Double? = null, val sure: Boolean = true
    )

    private val ENTRY = setOf("entry_gave", "entry_got")

    internal fun inner(a: Hudhud.Ask): Hudhud.Ask = when (a) {
        is Hudhud.Ask.Guessed -> inner(a.ask)
        is Hudhud.Ask.Now -> inner(a.ask)
        else -> a
    }

    /** The meaning of a reading, as the label map names it; null when it has none there. */
    fun meaning(a: Hudhud.Ask): String? = Hudhud.labelOf(inner(a))

    /** The customers or suppliers a reading is about; empty for none. */
    fun people(a: Hudhud.Ask): List<Long> = when (val x = inner(a)) {
        is Hudhud.Ask.Entry -> x.ids
        is Hudhud.Ask.Parties -> x.ids
        is Hudhud.Ask.Person -> x.ids
        is Hudhud.Ask.WhenPays -> x.ids
        is Hudhud.Ask.Moved -> x.ids
        else -> emptyList()
    }

    /** The same reading asked of [ids] instead. */
    internal fun of(a: Hudhud.Ask, ids: List<Long>): Hudhud.Ask = when (val x = inner(a)) {
        is Hudhud.Ask.Entry -> x.copy(ids = ids)
        is Hudhud.Ask.Parties -> x.copy(ids = ids)
        is Hudhud.Ask.Person -> x.copy(ids = ids)
        is Hudhud.Ask.WhenPays -> x.copy(ids = ids)
        is Hudhud.Ask.Moved -> x.copy(ids = ids)
        else -> x
    }

    /** What a follow-up may be told of the talk: the last question's meaning and the one man it was about. Nothing of the book else. */
    fun before(s: HudhudDialogue.State, names: List<Hudhud.Name>): Pair<String, String?>? {
        val label = s.about?.let { meaning(it) } ?: return null
        return label to s.person?.singleOrNull()?.let { id -> names.firstOrNull { it.id == id }?.name }
    }

    /**
     * The question [said] asks of the book, or null when the engine's rules do not accept it. [heard]: the sentence itself, which every
     * rule reads again.
     */
    fun ask(
        said: Said, heard: String, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?, goods: List<Hudhud.Name>,
        s: HudhudDialogue.State = HudhudDialogue.State()
    ): Hudhud.Ask? {
        val label = said.label ?: return null
        if (!said.answers || !said.sure) return null
        if (label in ENTRY) return entry(said, heard, names, topics, language, goods)
        val a = Hudhud.askFor(label, heard, names, topics, language, goods)
        // The man: as the engine finds him in the sentence; else by the words the model copied; else the man of the talk.
        if (label.startsWith("party_") && (a == null || people(a).isEmpty())) {
            val ids = said.party?.let { man(it, names) }?.takeIf { it.isNotEmpty() }
                ?: s.person?.takeIf { it.size == 1 && (said.party == null || man(said.party, names).isEmpty() && sameAsTalk(said.party, it.first(), names)) }
            if (ids != null) personal(label, ids)?.let { return it }
        }
        if (a == null && label.startsWith("goods_")) {
            val ids = (said.item ?: said.party)?.let { product(it, goods) }.orEmpty().ifEmpty { s.product.orEmpty() }
            val facet = GOODS[label]
            if (ids.isNotEmpty() && facet != null) return Hudhud.Ask.Goods(ids, facet, null)
        }
        return a
    }

    /**
     * Money said as a fact. Which way it went is taken from the engine's reading of the WORDS: asked for both ways, the engine answers
     * the same way twice when the words say it. When it does not, the label alone would decide: that is asked back, never taken.
     */
    private fun entry(
        said: Said, heard: String, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?, goods: List<Hudhud.Name>
    ): Hudhud.Ask? {
        val gave = Hudhud.askFor("entry_gave", heard, names, topics, language, goods)
        val got = Hudhud.askFor("entry_got", heard, names, topics, language, goods)
        if (gave is Hudhud.Ask.DidYouMean && gave.unsure != null) return gave
        if (gave is Hudhud.Ask.Entries && gave == got) return gave
        if (gave !is Hudhud.Ask.Entry || got !is Hudhud.Ask.Entry) return null
        val ids = gave.ids.ifEmpty { said.party?.let { man(it, names) }.orEmpty() }
        if (gave.isGiven == got.isGiven) return gave.copy(ids = ids)
        return Hudhud.Ask.DidYouMean(listOf(gave.copy(ids = ids), got.copy(ids = ids)), Hudhud.Unsure.SIDE)
    }

    /** Whom these words name, by the engine's own search: the words alone are asked for his balance. */
    internal fun man(words: String, names: List<Hudhud.Name>): List<Long> =
        (Hudhud.askFor("party_balance", "$words ka balance", names, emptyList(), null, emptyList()) as? Hudhud.Ask.Parties)?.ids.orEmpty()

    private fun product(words: String, goods: List<Hudhud.Name>): List<Long> =
        (Hudhud.askFor("goods_price", "$words ka rate", emptyList(), emptyList(), null, goods) as? Hudhud.Ask.Goods)?.ids.orEmpty()

    /** The model wrote the talk's own man back (the name it was told), though the sentence says only "his". */
    private fun sameAsTalk(words: String, id: Long, names: List<Hudhud.Name>): Boolean =
        names.firstOrNull { it.id == id }?.name?.trim().equals(words.trim(), ignoreCase = true)

    private val GOODS = mapOf(
        "goods_price" to Hudhud.GoodsFacet.PRICE, "goods_stock" to Hudhud.GoodsFacet.STOCK,
        "goods_suppliers" to Hudhud.GoodsFacet.SUPPLIERS, "goods_buyers" to Hudhud.GoodsFacet.BUYERS
    )

    private fun personal(label: String, ids: List<Long>): Hudhud.Ask? = when (label) {
        "party_balance" -> Hudhud.Ask.Parties(ids)
        "party_when_pays" -> Hudhud.Ask.WhenPays(ids)
        "party_phone" -> Hudhud.Ask.Person(ids, Hudhud.Facet.PHONE)
        "party_last_payment" -> Hudhud.Ask.Person(ids, Hudhud.Facet.LAST_PAYMENT)
        "party_limit" -> Hudhud.Ask.Person(ids, Hudhud.Facet.LIMIT)
        "party_promise" -> Hudhud.Ask.Person(ids, Hudhud.Facet.PROMISE)
        "party_details" -> Hudhud.Ask.Person(ids, Hudhud.Facet.DETAILS)
        else -> null
    }
}
