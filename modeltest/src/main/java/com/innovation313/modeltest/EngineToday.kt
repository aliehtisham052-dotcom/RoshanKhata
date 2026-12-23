package com.innovation313.modeltest

import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudEntities
import com.innovation313.roshankhata.data.HudhudSense
import com.innovation313.roshankhata.data.HudhudShown

/**
 * The engine in use today, reading the same sentence on the invented book. Its own source files are compiled into this app
 * (tools/prepare.py); nothing of it is written again here. What its reading counts as is the bake-off's rule
 * (ExamBaselineDump.kt and contender_baseline.py), but for the refusals named in [read].
 */
class EngineToday(sense: ByteArray, pagesTsv: String, bookTsv: String) {
    private val names: List<Hudhud.Name>
    private val goods: List<Hudhud.Name>
    private val topics: List<Hudhud.Topic>

    init {
        HudhudSense.use(HudhudSense.decode(sense) ?: error("the engine's learnt file could not be read"))
        val book = bookTsv.lines().filter { it.isNotBlank() }.map { it.split('\t') }
        names = book.filter { it[0] == "party" }.map { Hudhud.Name(it[1].toLong(), it[2]) }
        goods = book.filter { it[0] == "item" }.map { Hudhud.Name(it[1].toLong(), it[2]) }
        topics = pagesTsv.lines().filter { it.isNotBlank() }.map { l -> l.split('\t').let { Hudhud.Topic(it[0], it[1], it[2], Hudhud.isFeaturePage(it[0])) } }
    }

    fun read(sentence: String): Reading {
        val got = Hudhud.understand(sentence, names, topics, null, goods)
        val (ask, guessed) = unwrap(got)
        val shown = HudhudShown.of(got)
        val action = when {
            ask is Hudhud.Ask.DidYouMean || ask is Hudhud.Ask.NeedName || shown.startsWith("Unsure:") -> Rules.CLARIFY
            // Fairer than the bake-off's converter, which takes only Unknown for a refusal: "that is not a matter of the book" is one too.
            ask is Hudhud.Ask.Unknown || ask is Hudhud.Ask.OffTopic -> Rules.UNSUPPORTED
            ask is Hudhud.Ask.Knowledge && ask.kind.name == "UNSUPPORTED" -> Rules.UNSUPPORTED
            else -> Rules.ANSWER
        }
        var side = "NONE"
        var ids = emptyList<Long>()
        val slots = ArrayList<Slot>()
        when (ask) {
            is Hudhud.Ask.Entry -> {
                side = if (ask.isGiven) "OUT" else "IN"
                ids = ask.ids
                if (ask.amount > 0) slots += Slot("amount", if (ask.amount == Math.rint(ask.amount)) ask.amount.toLong().toString() else ask.amount.toString())
            }
            is Hudhud.Ask.Parties -> ids = ask.ids
            else -> HudhudEntities.sideOfShown(shown)?.let {
                side = if (it == HudhudEntities.Side.IN || it == HudhudEntities.Side.RECEIVE) "IN" else "OUT"
            }
        }
        val people = ids.mapNotNull { id -> names.firstOrNull { it.id == id } }.map { Slot("party", it.name) }
        return Reading(Hudhud.labelOf(got), action, side, people + slots, note = if (guessed) "guess" else "")
    }

    private fun unwrap(a: Hudhud.Ask): Pair<Hudhud.Ask, Boolean> = when (a) {
        is Hudhud.Ask.Guessed -> unwrap(a.ask).first to true
        is Hudhud.Ask.Now -> unwrap(a.ask)
        else -> a to false
    }
}
