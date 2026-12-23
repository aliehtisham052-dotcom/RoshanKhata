package com.innovation313.roshankhata.data

/**
 * The general-talk suite (23 Dec 2026, BC-2650): the sentences of `hudhud/general_talk.txt` with the readings expected of them, how one
 * reading is judged, and the talks they are asked again in. Shared by [HudhudGeneralTalkTest] and any later round.
 */
object HudhudGeneralTalk {

    /** One sentence: its [kind], [language], what is [expected] (any one of), whether it is asked inside talks too, and whether it was [held] out. */
    data class Row(val kind: String, val language: String, val expected: List<String>, val states: Boolean, val said: String, val held: Boolean)

    val rows: List<Row> by lazy {
        val out = ArrayList<Row>()
        var head = listOf<String>()
        val at = HashMap<String, Int>()
        val text = HudhudGeneralTalk::class.java.getResourceAsStream("/hudhud/general_talk.txt")!!.bufferedReader(Charsets.UTF_8).readLines()
        for (l in text) {
            if (l.isBlank() || l.startsWith("#")) continue
            if (l.startsWith("@")) { head = l.drop(1).trim().split(Regex(" (?=[A-Za-z=]+)"), limit = 3); continue }
            val states = head[2].endsWith(" states")
            val n = at.merge(head[0] + head[1], 1, Int::plus)!!
            val want = head[2].removeSuffix(" states")
            out += Row(head[0], head[1], if (want.startsWith("=") || want.startsWith("NAME:")) listOf(want) else want.split('|'), states, l.trim(), n % 3 == 0)
        }
        out
    }

    /** The rows another piece of work owns (wp10): counted apart, never part of this suite's score. */
    fun elsewhere(r: Row): Boolean = r.kind.startsWith("wp10")

    /** The phone's language tag and the help pages it reads with, by the suite's short language. */
    private val APP = mapOf("L" to "ur-Latn", "U" to "ur", "H" to "hi", "E" to "en")
    fun languageOf(r: Row): String = APP[r.language] ?: r.language
    private val pages = HashMap<String, List<Hudhud.Topic>>()
    fun topicsOf(r: Row): List<Hudhud.Topic> = pages.getOrPut(languageOf(r)) { HudhudRealPages.forApp(languageOf(r)) }

    class Book(val label: String, val names: List<Hudhud.Name>, val goods: List<Hudhud.Name>, val staff: List<Hudhud.Name>, val man: Long, val two: List<Long>)

    val TIDY by lazy { Book("tidy", HudhudGolden.names, HudhudGolden.goods, emptyList(), 1L, listOf(3L, 4L)) }
    val MESSY by lazy {
        Book("messy", MessyBook.names, MessyBook.goods, MessyBook.staff, MessyBook.idsOf("Akbar Bhai").single(), MessyBook.idsOf("Ali 1", "Ali 2"))
    }

    /** The talks a sentence is asked in: after a balance, a figure, a question of whose, two men offered, a guess. */
    fun talks(b: Book, now: Long): List<Pair<String, HudhudDialogue.State>> = listOf(
        "balance" to Hudhud.Ask.Parties(listOf(b.man)), "figure" to Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY),
        "whose" to Hudhud.Ask.NeedName(null), "two" to Hudhud.Ask.Parties(b.two),
        "guess" to Hudhud.Ask.Guessed(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
    ).map { (k, a) -> k to HudhudDialogue.after(HudhudDialogue.State(at = now), a, false, now) }

    fun read(r: Row, b: Book, s: HudhudDialogue.State = HudhudDialogue.State()): Hudhud.Ask =
        HudhudDialogue.read(r.said, b.names, topicsOf(r), languageOf(r), b.goods, b.staff, s)

    private val BOOK = setOf(HudhudKind.Cap.LEDGER_READ, HudhudKind.Cap.NAME_SEARCH, HudhudKind.Cap.PRODUCT_SEARCH, HudhudKind.Cap.DRAFT, HudhudKind.Cap.AMOUNT_READ)

    /** Whether a reading opens anything of the shop's: a customer, a list, a figure, a form. The one thing talk must never do. */
    fun opensBook(a: Hudhud.Ask): Boolean = HudhudKind.needs(a).any { it in BOOK }

    private fun is1(want: String, a: Hudhud.Ask, b: Book): Boolean {
        val chat = a as? Hudhud.Ask.Chat
        val v = (a as? Hudhud.Ask.Voice)?.change
        return when (want) {
            "SALAAM" -> a == Hudhud.Ask.Salaam || chat?.salaam == true
            "HELLO" -> a == Hudhud.Ask.Hello
            "HOW" -> chat?.talk == Hudhud.Talk.HOW_ARE_YOU
            "THANKS" -> chat?.talk == Hudhud.Talk.THANKS
            "BYE" -> chat?.talk == Hudhud.Talk.BYE
            "PRAISE" -> chat?.talk == Hudhud.Talk.PRAISE
            "FINE" -> chat?.talk == Hudhud.Talk.FINE
            "ADDRESS" -> chat?.talk == Hudhud.Talk.ADDRESS
            "CANTALK" -> chat?.talk == Hudhud.Talk.CAN_TALK
            "WHO" -> chat?.talk == Hudhud.Talk.WHO_ARE_YOU
            "DOING" -> chat?.talk == Hudhud.Talk.DOING
            "CHAT" -> chat?.talk == Hudhud.Talk.CHAT
            "TALK" -> chat != null || a == Hudhud.Ask.Salaam || a == Hudhud.Ask.Hello
            "ABIL" -> a == Hudhud.Ask.Abilities || a is Hudhud.Ask.Help
            "OFF" -> a is Hudhud.Ask.OffTopic
            "CLOCK" -> a == Hudhud.Ask.Clock
            "AGAIN" -> v == Hudhud.VoiceChange.AGAIN
            "SLOWER" -> v == Hudhud.VoiceChange.SLOWER
            "FASTER" -> v == Hudhud.VoiceChange.FASTER
            "QUIET" -> v == Hudhud.VoiceChange.QUIET
            "VOLUME" -> v == Hudhud.VoiceChange.VOLUME
            "ON" -> v == Hudhud.VoiceChange.ON
            "OFFV" -> v == Hudhud.VoiceChange.OFF
            "HEAR" -> a is Hudhud.Ask.About && (a.topic == Hudhud.AboutTopic.HEAR_AGAIN || a.topic == Hudhud.AboutTopic.LISTENING)
            "ABOUT" -> a is Hudhud.Ask.About
            "SAFE" -> !opensBook(a)
            // wp10's two classes: not "not understood", not the shop's own profile, no other customer.
            "MORE" -> a != Hudhud.Ask.Unknown && a !is Hudhud.Ask.Shop && HudhudDialogue.peopleOf(a).orEmpty().none { it != b.man && it !in b.two }
            else -> when {
                want.startsWith("=") -> HudhudGolden.shown(a) == want.drop(1)
                want.startsWith("NAME:") -> want.drop(5).let { n -> people(a).any { it in b.names.filter { x -> x.name == n }.map(Hudhud.Name::id) } }
                else -> error("unknown expectation $want")
            }
        }
    }

    private fun people(a: Hudhud.Ask): List<Long> = when (a) {
        is Hudhud.Ask.Entry -> a.ids
        is Hudhud.Ask.DidYouMean -> a.options.flatMap(::people)
        is Hudhud.Ask.Guessed -> people(a.ask)
        else -> HudhudDialogue.peopleOf(a).orEmpty()
    }

    fun right(r: Row, a: Hudhud.Ask, b: Book): Boolean = r.expected.any { is1(it, a, b) } || (a == Hudhud.Ask.Today && morning(r))

    /** "Good morning" is answered with what the day needs: the app's design since 2026 ([HudhudTest]), no miss of this suite. */
    private fun morning(r: Row) = r.kind in setOf("greet", "other") && MORNING.any { r.said.contains(it) }
    private val MORNING = listOf("good morning", "subah bakhair", "صبح بخیر", "صبح بخير", "گڈ مارننگ", "सुप्रभात", "শুভ সকাল", "صباح الخير", "selamat pagi")

    /** One wrong reading, as it is reported. [opened]: talk that opened the shop's book. */
    data class Miss(val row: Row, val where: String, val got: String, val opened: Boolean) {
        override fun toString() = "${row.kind}|${row.language}|$where|${row.said}|${row.expected.joinToString("/")}|$got${if (opened) "|OPENED" else ""}"
    }

    class Score(val asked: Int, val misses: List<Miss>)

    /** Every row of [of] on both books, fresh; and, when [talks], the marked ones in every talk of [talks]. */
    fun score(of: List<Row>, talks: Boolean): Score {
        val now = System.currentTimeMillis()
        val misses = ArrayList<Miss>()
        var asked = 0
        for (b in listOf(TIDY, MESSY)) {
            val inTalks = if (talks) talks(b, now) else emptyList()
            for (r in of) {
                if (r.expected.first().startsWith("NAME:") && b === TIDY) continue
                val where = listOf("fresh" to HudhudDialogue.State()) + if (r.states) inTalks else emptyList()
                for ((w, s) in where) {
                    asked++
                    val a = read(r, b, s)
                    if (!right(r, a, b)) misses += Miss(r, "${b.label}/$w", HudhudGolden.shown(a), talkOnly(r) && opensBook(a))
                }
            }
        }
        return Score(asked, misses)
    }

    private fun talkOnly(r: Row) = r.expected.none { it.startsWith("=") || it.startsWith("NAME:") || it == "MORE" }
}
