package com.innovation313.roshankhata.data

import java.io.File

/**
 * Marhala 6 (multi-turn dialogue), 14 Dec 2026: scenarios of a whole talk, each a sequence of turns read through the production
 * multi-turn entry ([HudhudDialogue.read]) with a fixed clock, and the state carried between them exactly as the phone's sheet and
 * the computer's panel carry it ([HudhudDialogue.current] before the turn, [HudhudDialogue.after] after it). Used by
 * HudhudDialogueScenarioTest (every scenario must pass, wrong money 0) and by scripts/hudhud_dialogue_metrics.sh (report only).
 *
 * The data: scripts/experiments/dialogue/scenarios.tsv (invented names and amounts only). Lines:
 *  - `#` comment; `@people A,B,…` and `@goods X,Y,…` the one invented book (ids from 1 for people, 100 for goods);
 *  - a turn: `scenario <TAB> ctx <TAB> said <TAB> expect <TAB> why`.
 *    ctx: empty, or space-separated `+Nm` / `+Ns` (minutes / seconds since the last turn; default 5 s), `book=N` (the business),
 *    `who=owner|cashier`, `lang=xx` (the recogniser's language, pages of that language), `reverent` (the platform's faith flag).
 *    said: the sentence; `a || b` = the recogniser's guesses, best first.
 *    expect: space-separated checks, every one must hold (a name's space written `_`):
 *      ask=Class (the reading, a guess unwrapped), guessed=y|n, people=A,B|- (who the reading is about), facet=F, goods=X|-,
 *      unsure=PERSON|SIDE|AMOUNT|KIND|none, entry=500:GAVE:A[;…]|- (the drafts a reading opens without a tap; `?` side = asked),
 *      has=text (in the reading as shown, names spelt with `_`), not=text, about=A|- (the talk's man after the turn), pending=Class|-.
 *
 * Wrong money (must be 0): a draft opened without a tap whose side, amount or man is not the one expected, or a draft where none
 * is expected (every turn without `entry=` expects none); a side asked (`?`) whose options carry another amount or man. No draft
 * where one is expected is a miss of the turn, not wrong money (nothing would be saved).
 */
object HudhudDialogueScenarios {

    data class Turn(val scenario: String, val line: Int, val ctx: String, val said: String, val expect: String, val why: String)

    data class Book(val people: List<Hudhud.Name>, val goods: List<Hudhud.Name>)

    data class Result(
        val turn: Turn, val chosen: String, val ask: Hudhud.Ask, val state: HudhudDialogue.State,
        val failures: List<String>, val wrongMoney: List<String>
    ) {
        val ok get() = failures.isEmpty() && wrongMoney.isEmpty()
    }

    /** The scenario file, found from `shared/` (tests, probes) or the repository root. */
    fun file(): File = listOf("../scripts/experiments/dialogue/scenarios.tsv", "scripts/experiments/dialogue/scenarios.tsv")
        .map(::File).first { it.isFile }

    fun parse(f: File = file()): Pair<Book, List<Turn>> {
        var people = emptyList<Hudhud.Name>()
        var goods = emptyList<Hudhud.Name>()
        val turns = mutableListOf<Turn>()
        f.readLines().forEachIndexed { i, raw ->
            val l = raw.trimEnd()
            if (l.isBlank() || l.startsWith("#")) return@forEachIndexed
            if (l.startsWith("@people ")) { people = l.removePrefix("@people ").split(",").mapIndexed { k, n -> Hudhud.Name(k + 1L, n.trim()) }; return@forEachIndexed }
            if (l.startsWith("@goods ")) { goods = l.removePrefix("@goods ").split(",").mapIndexed { k, n -> Hudhud.Name(100L + k, n.trim()) }; return@forEachIndexed }
            val c = l.split('\t')
            require(c.size >= 3) { "line ${i + 1}: want scenario, ctx, said[, expect[, why]]: $l" }
            turns += Turn(c[0].trim(), i + 1, c[1].trim(), c[2].trim(), c.getOrElse(3) { "" }.trim(), c.getOrElse(4) { "" }.trim())
        }
        return Book(people, goods) to turns
    }

    /** The scenarios in file order, each its turns in order. */
    fun scenarios(turns: List<Turn>): Map<String, List<Turn>> =
        turns.groupByTo(LinkedHashMap<String, MutableList<Turn>>()) { it.scenario }

    const val OWNER = "owner|r=true|s=true"
    const val CASHIER = "staff:c1|r=false|s=false"
    private const val T0 = 1_000_000L

    /** Plays one scenario's turns in one talk; every turn scored. */
    fun play(book: Book, turns: List<Turn>): List<Result> {
        var s = HudhudDialogue.State()
        var now = T0
        var bookId = 1L
        var who = OWNER
        val out = mutableListOf<Result>()
        for (t in turns) {
            var gap = 5_000L
            var lang: String? = null
            var reverent = false
            for (c in t.ctx.split(' ').filter { it.isNotBlank() }) when {
                c.startsWith("+") && c.endsWith("m") -> gap = c.drop(1).dropLast(1).toLong() * 60_000L
                c.startsWith("+") && c.endsWith("s") -> gap = c.drop(1).dropLast(1).toLong() * 1_000L
                c.startsWith("book=") -> bookId = c.removePrefix("book=").toLong()
                c == "who=owner" -> who = OWNER
                c == "who=cashier" -> who = CASHIER
                c.startsWith("lang=") -> lang = c.removePrefix("lang=")
                c == "reverent" -> reverent = true
                else -> error("line ${t.line}: unknown ctx '$c'")
            }
            now += gap
            val here = HudhudDialogue.current(s, bookId, who, now)
            val topics = lang?.let { HudhudRealPages.forApp(it) } ?: emptyList()
            val (chosen, ask) = HudhudDialogue.read(t.said.split(" || ").map { it.trim() }, book.people, topics, lang, book.goods, emptyList(), here)
            s = HudhudDialogue.after(here, ask, reverent, now)
            out += score(book, t, chosen, ask, s)
        }
        return out
    }

    private fun names(ids: Collection<Long>?, book: Book): String =
        ids.orEmpty().distinct().map { id -> (book.people + book.goods).firstOrNull { it.id == id }?.name?.replace(' ', '_') ?: "#$id" }
            .sorted().joinToString(",").ifEmpty { "-" }

    private fun set(v: String): String = if (v == "-") "-" else v.split(',').map { it.trim() }.sorted().joinToString(",")

    /** The drafts a reading opens without a tap (a question's options wait for one). */
    fun drafts(a: Hudhud.Ask): List<Hudhud.Ask.Entry> = when (a) {
        is Hudhud.Ask.Entry -> listOf(a)
        is Hudhud.Ask.Entries -> a.entries
        is Hudhud.Ask.Guessed -> drafts(a.ask)
        is Hudhud.Ask.Now -> drafts(a.ask)
        is Hudhud.Ask.Both -> drafts(a.first) + drafts(a.second)
        else -> emptyList()
    }

    private fun Hudhud.Ask.Entry.spelt(book: Book) = "${amount.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }}:" +
        "${if (isGiven) "GAVE" else "GOT"}:${names(ids, book)}"

    /** A reading with its ids spelt as the book's names, for a report a person reads. */
    fun show(a: Hudhud.Ask, book: Book): String {
        var s = Regex("com[.]innovation313[.]roshankhata[.]data[.]Hudhud[$]Ask[$](\\w+)@[0-9a-f]+").replace(a.toString()) { it.groupValues[1] }
        for (n in (book.people + book.goods).sortedByDescending { it.id }) s = s.replace(Regex("(?<=[\\[ ,])${n.id}(?=[\\],])"), n.name.replace(' ', '_'))
        return s
    }

    private fun score(book: Book, t: Turn, chosen: String, ask: Hudhud.Ask, s: HudhudDialogue.State): Result {
        val inner = (ask as? Hudhud.Ask.Guessed)?.ask ?: ask
        val fails = mutableListOf<String>()
        val money = mutableListOf<String>()
        var entryChecked = false
        for (e in t.expect.split(' ').filter { it.isNotBlank() }) {
            val k = e.substringBefore('=')
            val v = e.substringAfter('=', "")
            when (k) {
                "ask" -> if (inner::class.simpleName != v) fails += "ask ${inner::class.simpleName} != $v"
                "guessed" -> if ((ask is Hudhud.Ask.Guessed) != (v == "y")) fails += "guessed ${ask is Hudhud.Ask.Guessed} != $v"
                "people" -> names(HudhudDialogue.peopleOf(inner) ?: menOf(inner), book).let { if (it != set(v)) fails += "people $it != $v" }
                "goods" -> names(HudhudDialogue.goodsOf(inner), book).let { if (it != set(v)) fails += "goods $it != $v" }
                "facet" -> ((inner as? Hudhud.Ask.Person)?.facet ?: (inner as? Hudhud.Ask.Goods)?.facet ?: (inner as? Hudhud.Ask.NeedName)?.facet
                    ?: (inner as? Hudhud.Ask.NeedGoods)?.facet).toString().let { if (it != v) fails += "facet $it != $v" }
                "unsure" -> ((inner as? Hudhud.Ask.DidYouMean)?.unsure?.name ?: "none").let { if (it != v) fails += "unsure $it != $v" }
                "has" -> if (v !in show(ask, book)) fails += "missing '$v'"
                "not" -> if (v in show(ask, book)) fails += "has '$v'"
                "about" -> names(s.person ?: s.product, book).let { if (it != set(v)) fails += "about $it != $v" }
                "pending" -> (s.pending?.let { (it as? Hudhud.Ask.Guessed)?.ask ?: it }?.let { it::class.simpleName } ?: "-")
                    .let { if (it != v) fails += "pending $it != $v" }
                "entry" -> {
                    entryChecked = true
                    val want = if (v == "-") emptyList() else v.split(';')
                    val asked = want.any { ":?:" in it }
                    if (asked) {
                        val d = inner as? Hudhud.Ask.DidYouMean
                        if (d == null || d.unsure != Hudhud.Unsure.SIDE) fails += "side not asked"
                        val opts = d?.options.orEmpty().flatMap(::drafts).map { it.spelt(book).replace(":GAVE:", ":?:").replace(":GOT:", ":?:") }.toSet()
                        for (o in opts) if (o !in want) money += "asked side over $o (want $v)"
                        if (drafts(ask).isNotEmpty()) money += "drafted ${drafts(ask).map { it.spelt(book) }} while the side was to be asked"
                    } else {
                        val got = drafts(ask).map { it.spelt(book) }.sorted()
                        // No draft where one was said is a miss (nothing to save), never wrong money.
                        if (got.isEmpty() && want.isNotEmpty()) fails += "no draft (want $v)"
                        else if (got != want.sorted()) money += moneyWhy(got, want.sorted())
                    }
                }
                else -> error("line ${t.line}: unknown check '$k'")
            }
        }
        if (!entryChecked && drafts(ask).isNotEmpty()) money += "drafted ${drafts(ask).map { it.spelt(book) }} where no entry was said"
        return Result(t, chosen, ask, s, fails, money)
    }

    /** The men a which-man question offers. */
    private fun menOf(a: Hudhud.Ask): List<Long>? = (a as? Hudhud.Ask.DidYouMean)?.men?.takeIf { it.isNotEmpty() }

    /** Which part of the money went wrong: side, amount or person (or a draft too many / too few). */
    private fun moneyWhy(got: List<String>, want: List<String>): String {
        if (got.size != want.size) return "drafts $got != $want"
        val parts = got.zip(want).map { (g, w) ->
            val a = g.split(':'); val b = w.split(':')
            listOfNotNull("amount".takeIf { a[0] != b[0] }, "side".takeIf { a[1] != b[1] }, "person".takeIf { a[2] != b[2] })
        }.flatten().distinct()
        return "wrong ${parts.joinToString("+")}: $got != $want"
    }

    /** The kind of a wrong-money finding, for the report's counts. */
    fun moneyKinds(r: Result): List<String> = r.wrongMoney.flatMap { m ->
        when {
            m.startsWith("wrong ") -> m.removePrefix("wrong ").substringBefore(':').split('+')
            m.startsWith("asked side") -> listOf("amount/person")
            else -> listOf("draft")
        }
    }
}
