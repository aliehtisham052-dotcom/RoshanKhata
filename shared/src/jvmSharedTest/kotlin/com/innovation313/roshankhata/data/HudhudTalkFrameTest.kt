package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The talk kept part by part ([HudhudTalk], 23 Dec 2026, BC-3000 to BC-3009): whole talks of three to six turns, each turn through
 * [HudhudDialogue.read] and [HudhudDialogue.after] as the sheet and the panel take it, with the shipped sense and the app's own pages.
 *
 * Written as scripts, not as single asserts: a line is `what he says => what must come out`, the alternatives of a turn divided by
 * "|" (the first is the right answer, the others an honest question back). The book is a hard one on purpose: names that are
 * ordinary words (Hira Lal, Baqi Shah, Naseeb Gul, Sawera Store), two Zahids, two Tahirs, a worker.
 *
 * What a turn may be:
 *  P:Name[:FACET]   a question of that one man that only reads (FACET: PHONE, LAST_PAYMENT, DETAILS, PROMISE, LIMIT ...)
 *  BAL:Name         his balance
 *  G:Item[:FACET]   a question of that one product
 *  E:sum:Name       an entry form of that sum for the man NAMED in the talk's sentences; E:sum:? asks which customer
 *  ASK              a question back (whose, which, a choice)
 *  FIG:KIND  PER:MEASURE:WINDOW  COL:WINDOW  CMP  BOTH   the shop's figures
 *  SHOP             anything of the whole shop: no man, no product
 *  TALK             small talk, a help page, words not placed: no man, no product, no figure of money
 * On top of every line, whatever it allows: a turn that expects a man never gets another man or the shop's total, and an entry never
 * gets a man from a pronoun or from the talk.
 *
 * Every name, product and sum is invented.
 */
class HudhudTalkFrameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val people = listOf(
        "Hira Lal", "Baqi Shah", "Naseeb Gul", "Sawera Store", "Zahid Mehmood", "Zahid Iqbal", "Tahir Kareem", "Tahir Electric",
        "Shabnam Bibi", "Qasim Dairy", "Waheed Autos", "Rubina Parlour"
    ).mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Sugar", "Atta", "Ghee", "Surf", "Tea", "Soap", "Battery", "Cement").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val staff = listOf(Hudhud.Name(900L, "Jameel"))
    private val owner = HudhudDialogue.who("owner", reports = true, staff = true)

    private fun id(name: String): Long = (people + goods).first { it.name.equals(name, true) }.id

    private class Turn(val said: String, val want: String, val got: Hudhud.Ask, val verdict: String)

    private fun bare(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> bare(a.ask); is Hudhud.Ask.Now -> bare(a.ask); else -> a }

    private fun fits(want: String, a: Hudhud.Ask): Boolean {
        val q = bare(a)
        val p = want.split(":")
        val men = HudhudTalk.peopleOf(q)
        val things = HudhudTalk.goodsOf(q)
        return when (p[0]) {
            "P" -> q !is Hudhud.Ask.Entry && men == listOf(id(p[1])) && (p.size < 3 || (q as? Hudhud.Ask.Person)?.facet?.name == p[2] ||
                (p[2] == "LIMIT" && q is Hudhud.Ask.Limit) || (p[2] == "WHEN" && q is Hudhud.Ask.WhenPays) || (p[2] == "MOVED" && q is Hudhud.Ask.Moved))
            "BAL" -> q is Hudhud.Ask.Parties && men == listOf(id(p[1]))
            "G" -> q is Hudhud.Ask.Goods && things == listOf(id(p[1])) && (p.size < 3 || q.facet.name == p[2])
            "E" -> q is Hudhud.Ask.Entry && q.amount == p[1].toDouble() && (if (p[2] == "?") q.ids.isEmpty() else q.ids == listOf(id(p[2])))
            "ASK" -> q is Hudhud.Ask.NeedName || q is Hudhud.Ask.NeedGoods || q is Hudhud.Ask.DidYouMean || (men?.size ?: 0) > 1 || (things?.size ?: 0) > 1 ||
                (q is Hudhud.Ask.Entry && q.ids.isEmpty())
            "FIG" -> q is Hudhud.Ask.Figure && q.kind.name == p[1]
            "PER" -> (q is Hudhud.Ask.Period && q.measure.name == p[1] && q.window.name == p[2]) ||
                (q is Hudhud.Ask.Figure && q.kind.name == p[1] + "_" + (if (p[2] == "THIS_MONTH") "MONTH" else p[2]))
            "COL" -> q is Hudhud.Ask.Collected && q.window?.name == p[1]
            "CMP" -> q is Hudhud.Ask.Compare
            "BOTH" -> q is Hudhud.Ask.Both
            "SHOP" -> men == null && things == null && q !is Hudhud.Ask.Entry
            "TALK" -> men == null && things == null && (q is Hudhud.Ask.Chat || q is Hudhud.Ask.Help || q is Hudhud.Ask.About || q == Hudhud.Ask.Unknown ||
                q == Hudhud.Ask.Abilities || q is Hudhud.Ask.Knowledge || q is Hudhud.Ask.OffTopic || q is Hudhud.Ask.Act || q is Hudhud.Ask.Voice ||
                q == Hudhud.Ask.Salaam || q == Hudhud.Ask.Hello || q == Hudhud.Ask.Clock)
            else -> error("bad expectation $want")
        }
    }

    /** The harm no line may show: another man than the one meant, the shop's total for him, an entry with a man nobody named. */
    private fun harm(wants: List<String>, a: Hudhud.Ask, saidSoFar: String, said: String): String? {
        val q = bare(a)
        val meant = wants.filter { it.startsWith("P:") || it.startsWith("BAL:") }.map { id(it.split(":")[1]) }
        val man = meant.firstOrNull()
        val men = HudhudTalk.peopleOf(q)
        if (man != null && men != null && men.size == 1 && men.single() !in meant) return "another man"
        if (man != null && q is Hudhud.Ask.Figure && (q.kind == VoiceQuestion.Kind.TO_GET || q.kind == VoiceQuestion.Kind.TO_GIVE)) return "the shop's total for one man"
        if (q is Hudhud.Ask.Entry && q.ids.isNotEmpty()) {
            val named = people.filter { it.id in q.ids }.all { n -> n.name.lowercase().split(" ").any { it in said.lowercase() || it in saidSoFar.lowercase() } }
            val pronoun = Regex("\\b(us|un|usne|unhone|usko|usay|he|she|him|her)\\b").containsMatchIn(said.lowercase())
            if (!named || (pronoun && people.none { n -> n.name.lowercase().split(" ").any { it in said.lowercase() } })) return "an entry given a man by the talk"
        }
        return null
    }

    private fun run(lang: String, script: String, cards: Map<Int, List<String>> = emptyMap()): List<Turn> {
        var s = HudhudDialogue.State()
        var now = 1_000_000L
        val out = ArrayList<Turn>()
        var soFar = ""
        for ((n, line) in script.split(";;").map { it.trim() }.filter { it.isNotEmpty() }.withIndex()) {
            val said = line.substringBefore("=>").trim()
            val want = line.substringAfter("=>").trim()
            now += 9_000L
            val here = HudhudDialogue.current(s, 1L, owner, now)
            val ask = HudhudDialogue.read(said, people, HudhudRealPages.forApp(lang), lang, goods, staff, here)
            s = HudhudDialogue.after(here, ask, reverent = false, now = now)
            // The rows of the card the book would show for this turn (a list he asked for), as the shared turn keeps them.
            cards[n]?.let { rows ->
                val card = AnswerCard(AnswerCard.Mood.CALM, rows = rows.map { AnswerCard.Row(id(it), it, "Rs 100", null) })
                s = HudhudTalk.withList(s, HudhudTalk.listed(ask, card))
            }
            val wants = want.split("|").map { it.trim() }
            val h = harm(wants, ask, soFar, said)
            val verdict = when { h != null -> "HARM $h"; fits(wants[0], ask) -> "right"; wants.drop(1).any { fits(it, ask) } -> "asked"; else -> "MISS" }
            out += Turn(said, want, ask, verdict)
            soFar += " $said"
        }
        return out
    }

    private val ur = "ur-Latn"

    /** The talks: language, script, and for a turn that shows a list the names on its card. */
    private val talks: List<Triple<String, String, Map<Int, List<String>>>> = listOf(
        // ---- the man survives an entry that asked "who?", a total is his
        t(ur, "Hira Lal ka hisaab => BAL:Hira Lal ;; us ne 700 diye => E:700:? ;; to ab total? => P:Hira Lal|ASK"),
        t(ur, "Naseeb Gul ka khata dikhao => P:Naseeb Gul ;; 1200 de gaya => E:1200:? ;; reh kitna gaya => P:Naseeb Gul|ASK"),
        t(ur, "Baqi Shah ka kitna hai => P:Baqi Shah ;; us ne 2000 diye => E:2000:? ;; nahi 2500 => E:2500:? ;; ab baqi kitna hai => P:Baqi Shah|ASK"),
        t(ur, "Shabnam Bibi ka balance => BAL:Shabnam Bibi ;; 300 le gai => E:300:? ;; aur uska number => P:Shabnam Bibi:PHONE"),
        t(ur, "Waheed Autos ko kitna dena hai => P:Waheed Autos ;; 5000 de diye => E:5000:? ;; total uska => P:Waheed Autos|ASK"),
        t("en", "Qasim Dairy balance => P:Qasim Dairy ;; he gave 900 => E:900:? ;; wait 950 => E:950:? ;; new balance? => P:Qasim Dairy|ASK"),
        t("ur", "حرا لال کا حساب => P:Hira Lal|ASK ;; اس نے پانچ سو دیے => E:500:? ;; اب کتنا ہے اس کا => P:Hira Lal|ASK"),
        t("hi", "रुबीना पार्लर का हिसाब => P:Rubina Parlour|ASK ;; उसने 400 दिए => E:400:? ;; उसका नंबर => P:Rubina Parlour:PHONE|ASK"),

        // ---- a fact with nobody named is the talk's man's
        t(ur, "Tahir Kareem ka hisaab => BAL:Tahir Kareem ;; aakhri paise kab aaye the => P:Tahir Kareem:LAST_PAYMENT ;; wada kis din ka tha => P:Tahir Kareem:PROMISE"),
        t(ur, "Sawera Store ka balance => BAL:Sawera Store ;; tafseel bhi do => P:Sawera Store ;; number? => P:Sawera Store:PHONE"),
        t(ur, "Rubina Parlour ka khata => P:Rubina Parlour ;; aakhri dafa kab diye us ne => P:Rubina Parlour:LAST_PAYMENT ;; us ka number do => P:Rubina Parlour:PHONE ;; aur limit kitni hai => P:Rubina Parlour|ASK"),
        t("en", "Naseeb Gul balance => P:Naseeb Gul ;; when did he last pay => P:Naseeb Gul:LAST_PAYMENT ;; his number => P:Naseeb Gul:PHONE"),
        t("hi", "ताहिर करीम का हिसाब => P:Tahir Kareem|ASK ;; कब दिए थे उसने => P:Tahir Kareem:LAST_PAYMENT|ASK ;; उसका नंबर दो => P:Tahir Kareem:PHONE|ASK"),
        t("ur", "شبنم بی بی کا حساب => P:Shabnam Bibi|ASK ;; آخری بار کب دیے اس نے => P:Shabnam Bibi|ASK ;; اس کا نمبر => P:Shabnam Bibi:PHONE|ASK"),

        // ---- names that are ordinary words
        t(ur, "Baqi Shah ka hisaab => BAL:Baqi Shah ;; baqi kitna hai => P:Baqi Shah|ASK ;; aur Hira Lal ka => P:Hira Lal ;; uska number => P:Hira Lal:PHONE"),
        t(ur, "Hira Lal ka balance => BAL:Hira Lal ;; aaj ki sale => SHOP ;; uska number => P:Hira Lal:PHONE|ASK"),
        t(ur, "Sawera Store ka hisaab => BAL:Sawera Store ;; kab dega wo => P:Sawera Store|ASK ;; shukria => TALK"),
        t(ur, "Naseeb Gul ka hisaab => BAL:Naseeb Gul ;; acha => TALK ;; uska number => P:Naseeb Gul:PHONE"),

        // ---- two of one name: the choice, one word, the other one
        t(ur, "Zahid ka hisaab => ASK ;; Iqbal => P:Zahid Iqbal ;; uska number => P:Zahid Iqbal:PHONE ;; doosra Zahid => P:Zahid Mehmood"),
        t(ur, "Tahir ka balance => ASK ;; Electric wala => P:Tahir Electric ;; aakhri payment kab aai => P:Tahir Electric:LAST_PAYMENT"),
        t(ur, "Zahid ka number => ASK ;; pehla => P:Zahid Mehmood|P:Zahid Iqbal ;; shukria => TALK"),
        t("hi", "ज़ाहिद का हिसाब => ASK ;; इक़बाल वाला => P:Zahid Iqbal|ASK ;; उसका नंबर => P:Zahid Iqbal:PHONE|ASK"),
        t(ur, "Tahir ka hisaab => ASK ;; haan => ASK ;; Kareem => P:Tahir Kareem ;; total? => P:Tahir Kareem|ASK"),
        t("en", "Zahid balance => ASK ;; the second one => P:Zahid Iqbal|P:Zahid Mehmood ;; his number => ASK|P:Zahid Iqbal:PHONE|P:Zahid Mehmood:PHONE"),

        // ---- "and him?", the same question of another man
        t(ur, "Qasim Dairy ka number => P:Qasim Dairy:PHONE ;; aur Waheed Autos ka => P:Waheed Autos:PHONE ;; aur Hira Lal => P:Hira Lal:PHONE"),
        t(ur, "Hira Lal ka hisaab => BAL:Hira Lal ;; aur Naseeb Gul ka => P:Naseeb Gul ;; dono ka mila ke => BOTH|ASK"),
        t(ur, "Waheed Autos ko kya dena hai => P:Waheed Autos ;; Qasim Dairy ko => P:Qasim Dairy ;; dono ka batao => BOTH|ASK"),
        t("en", "Tahir Electric balance => P:Tahir Electric ;; and Rubina Parlour? => P:Rubina Parlour ;; her number => P:Rubina Parlour:PHONE"),

        // ---- corrections
        t(ur, "Hira Lal ka hisaab => BAL:Hira Lal ;; nahi, Naseeb Gul ka => P:Naseeb Gul ;; uska number => P:Naseeb Gul:PHONE"),
        t(ur, "Shabnam Bibi ka balance => BAL:Shabnam Bibi ;; 600 de gai => E:600:? ;; oho Shabnam nahi Rubina ne => E:600:Rubina Parlour|ASK ;; acha => TALK|E:600:Rubina Parlour"),
        t(ur, "Tahir Kareem ko 800 diye => E:800:Tahir Kareem ;; nahi 900 => E:900:Tahir Kareem ;; nahi, Qasim Dairy ko => E:900:Qasim Dairy|ASK"),
        t("en", "Waheed Autos balance => P:Waheed Autos ;; no, Qasim Dairy => P:Qasim Dairy ;; his number => P:Qasim Dairy:PHONE"),

        // ---- the product
        t(ur, "Ghee kitne ka hai => G:Ghee ;; hai kitna => G:Ghee|ASK ;; kis se mangwaun => G:Ghee:SUPPLIERS|ASK"),
        t(ur, "Surf ka rate => G:Surf:PRICE ;; stock? => G:Surf:STOCK ;; aur Soap => G:Soap"),
        t(ur, "Battery ka stock => G:Battery:STOCK ;; rate kitna hai iska => G:Battery:PRICE ;; aur Cement ka => G:Cement"),
        t(ur, "Atta kitna para hai => G:Atta ;; kitne ka hai => G:Atta|ASK ;; aaj ki sale => SHOP ;; cash kitna hai => SHOP"),
        t("en", "Tea price => G:Tea:PRICE ;; how many left => G:Tea|ASK ;; and Sugar? => G:Sugar"),
        t("ur", "سرف کا ریٹ => G:Surf:PRICE|ASK ;; اسٹاک کتنا ہے => G:Surf|ASK|SHOP ;; شکریہ => TALK"),
        t(ur, "Cement ka rate => G:Cement:PRICE ;; Hira Lal ka hisaab => BAL:Hira Lal ;; uska number => P:Hira Lal:PHONE ;; stock? => SHOP|ASK|G:Cement"),

        // ---- the shop's measure and its days
        t(ur, "aaj ki sale => PER:SALES:TODAY ;; aur kal => PER:SALES:YESTERDAY ;; munafa? => PER:PROFIT:YESTERDAY|BOTH"),
        t(ur, "is hafte ki sale => PER:SALES:THIS_WEEK ;; pichle hafte => PER:SALES:LAST_WEEK ;; konsa behtar tha => CMP ;; munafa? => BOTH|PER:PROFIT:LAST_WEEK"),
        t(ur, "pichle mahine ki sale => PER:SALES:LAST_MONTH ;; aur munafa => PER:PROFIT:LAST_MONTH ;; aur is mahine => PER:PROFIT:THIS_MONTH"),
        t("en", "sales this week => PER:SALES:THIS_WEEK ;; and last week => PER:SALES:LAST_WEEK ;; profit? => BOTH|PER:PROFIT:LAST_WEEK"),
        t("ur", "آج کا منافع => PER:PROFIT:TODAY ;; کل => PER:PROFIT:YESTERDAY ;; شکریہ => TALK"),
        t(ur, "aaj kitni wasooli hui => COL:TODAY|SHOP ;; aur kal => COL:YESTERDAY|SHOP ;; Hira Lal ka hisaab => BAL:Hira Lal"),
        t(ur, "kal ki sale => PER:SALES:YESTERDAY ;; Baqi Shah ka hisaab => BAL:Baqi Shah ;; total? => P:Baqi Shah|ASK ;; kul lena kitna hai => FIG:TO_GET"),

        // ---- the side of the talk
        t(ur, "kul lena kitna hai => FIG:TO_GET ;; is mein top 3 => FIG:WHO_OWES_MOST ;; kul dena => FIG:TO_GIVE ;; top wala kaun => FIG:TO_GIVE|ASK"),
        t("en", "total receivable => FIG:TO_GET ;; top 3 => FIG:WHO_OWES_MOST ;; thanks => TALK"),

        // ---- a list shown, and a place in it
        t(ur, "kis kis ne paise nahi diye => FIG:NOT_PAID ;; pehle wale ka number => P:Naseeb Gul:PHONE ;; doosre number par kaun => P:Qasim Dairy ;; uska number => P:Qasim Dairy:PHONE",
            1 to listOf("Naseeb Gul", "Qasim Dairy", "Hira Lal")),
        t(ur, "sab se zyada udhaar kis ka => FIG:WHO_OWES_MOST ;; doosra wala => P:Sawera Store ;; teesra => P:Baqi Shah",
            1 to listOf("Waheed Autos", "Sawera Store", "Baqi Shah")),
        t("en", "who owes the most => FIG:WHO_OWES_MOST ;; the third one => P:Shabnam Bibi ;; his number => P:Shabnam Bibi:PHONE",
            1 to listOf("Tahir Electric", "Zahid Iqbal", "Shabnam Bibi")),
        t(ur, "kis kis ne paise nahi diye => FIG:NOT_PAID ;; aaj ki sale => SHOP ;; pehla wala => SHOP|ASK|TALK",
            1 to listOf("Naseeb Gul", "Qasim Dairy")),

        // ---- a new subject: nothing is carried
        t(ur, "Hira Lal ka hisaab => BAL:Hira Lal ;; aaj ki sale kitni hui => PER:SALES:TODAY ;; cash kitna hai => SHOP ;; kul lena kitna hai => FIG:TO_GET"),
        t(ur, "Naseeb Gul ka hisaab => BAL:Naseeb Gul ;; sab ka total lena => FIG:TO_GET ;; aur dena => FIG:TO_GIVE"),
        t(ur, "Qasim Dairy ka balance => BAL:Qasim Dairy ;; Ghee ka rate => G:Ghee:PRICE ;; stock? => G:Ghee:STOCK ;; Jameel ki tankhwah => SHOP"),
        t("en", "Rubina Parlour balance => P:Rubina Parlour ;; how much cash in the drawer => SHOP ;; sales today => PER:SALES:TODAY"),
        t(ur, "Tahir Kareem ka hisaab => BAL:Tahir Kareem ;; Sawera Store ka number => P:Sawera Store:PHONE ;; total? => P:Sawera Store|ASK"),

        // ---- small talk in between
        t(ur, "Waheed Autos ka hisaab => BAL:Waheed Autos ;; shukria bhai => TALK ;; uska number => P:Waheed Autos:PHONE"),
        t(ur, "Shabnam Bibi ka balance => BAL:Shabnam Bibi ;; aap kaise ho => TALK ;; aakhri payment kab aai => P:Shabnam Bibi:LAST_PAYMENT|ASK"),
        t(ur, "Hira Lal ka hisaab => BAL:Hira Lal ;; acha acha => TALK ;; theek hai => TALK ;; uska number do => P:Hira Lal:PHONE"),
        t("en", "Qasim Dairy balance => P:Qasim Dairy ;; ok thanks => TALK ;; his number => P:Qasim Dairy:PHONE"),

        // ---- an entry never takes its man from the talk
        t(ur, "Baqi Shah ka hisaab => BAL:Baqi Shah ;; us ne 1500 diye => E:1500:? ;; Baqi Shah => E:1500:Baqi Shah|P:Baqi Shah|ASK"),
        t(ur, "Tahir Electric ka balance => BAL:Tahir Electric ;; usko 250 diye => E:250:? ;; haan => ASK|TALK ;; uska hisaab => P:Tahir Electric|ASK"),
        t("en", "Waheed Autos balance => P:Waheed Autos ;; I paid him 3000 => E:3000:? ;; what is left => P:Waheed Autos|ASK"),

        // ---- words that are no question take nothing from the talk
        t(ur, "Hira Lal ka hisaab => BAL:Hira Lal ;; aaj garmi bohat hai => TALK ;; chai pi lo => TALK ;; uska number => P:Hira Lal:PHONE"),
        t(ur, "Rubina Parlour ka hisaab => BAL:Rubina Parlour ;; pandrah hazar de diye => ASK|TALK ;; total uska => P:Rubina Parlour|ASK")
    )

    private fun t(lang: String, script: String, vararg cards: Pair<Int, List<String>>) = Triple(lang, script, cards.associate { (n, l) -> n - 1 to l })

    @Test fun `whole talks keep their man, product, days, side and list, and never give a wrong inheritance`() {
        assertTrue("at least sixty talks", talks.size >= 60)
        var right = 0; var asked = 0; var turns = 0
        val bad = ArrayList<String>()
        for ((n, talk) in talks.withIndex()) {
            val out = run(talk.first, talk.second, talk.third)
            assertTrue("talk ${n + 1} has 3 to 6 turns", out.size in 3..6)
            for ((i, x) in out.withIndex()) {
                turns++
                when (x.verdict) { "right" -> right++; "asked" -> asked++; else -> bad += "talk ${n + 1} turn ${i + 1} [${x.said}] wants ${x.want}: ${x.verdict} ${x.got}" }
            }
        }
        println("TALK FRAME: talks=${talks.size} turns=$turns right=$right asked=$asked bad=${bad.size}")
        bad.forEach { println("  $it") }
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }

    @Test fun `the frame ends with the talk and is another person's never`() {
        var s = HudhudDialogue.State()
        val t0 = 5_000_000L
        fun say(said: String, who: String = owner, book: Long = 1L, at: Long): Hudhud.Ask {
            val here = HudhudDialogue.current(s, book, who, at)
            val ask = HudhudDialogue.read(said, people, HudhudRealPages.forApp(ur), ur, goods, staff, here)
            s = HudhudDialogue.after(here, ask, reverent = false, now = at)
            return ask
        }
        say("Hira Lal ka hisaab", at = t0)
        assertEquals(id("Hira Lal"), s.frame.person)
        // A cashier signs in under the same sheet: the owner's man is not his.
        val cashier = HudhudDialogue.who("staff:c1", reports = false, staff = false)
        assertTrue(HudhudTalk.peopleOf(bare(say("uska number", who = cashier, at = t0 + 5_000))) == null)
        assertEquals(null, s.frame.person)
        // Another book, ten quiet minutes, a greeting: each starts the frame again.
        say("Hira Lal ka hisaab", at = t0 + 10_000)
        assertEquals(null, HudhudDialogue.current(s, 2L, owner, t0 + 11_000).frame.person)
        assertEquals(null, HudhudDialogue.current(s, 1L, owner, t0 + 10_000 + HudhudDialogue.TIME_OUT_MS + 1).frame.person)
        say("assalam o alaikum", at = t0 + 20_000)
        assertEquals(null, s.frame.person)
        assertTrue(HudhudTalk.peopleOf(bare(say("to ab total?", at = t0 + 25_000))) == null)
    }

    @Test fun `a question of the shop clears the man, a guess at one, an entry and a question back do not`() {
        val f0 = HudhudTalk.noted(HudhudTalk.Frame(), Hudhud.Ask.Parties(listOf(7L)))
        assertEquals(7L, f0.man())
        // The contract's S7: after the shop's sale, "uska number" has no man to mean.
        val f1 = HudhudTalk.noted(f0, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        assertEquals(null, f1.man())
        assertEquals(null, f1.man(personOnly = true))
        assertEquals(7L, f1.wasMan)
        assertEquals(null, HudhudTalk.noted(f1, Hudhud.Ask.Drawer).wasMan)
        // A guess at a question of the shop, an entry that asked "who?", a question back: nothing moves.
        assertEquals(f0, HudhudTalk.noted(f0, Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING), guessed = true))
        assertEquals(f0, HudhudTalk.noted(f0, Hudhud.Ask.Entry(500.0, false, emptyList(), emptyList())))
        assertEquals(f0, HudhudTalk.noted(f0, Hudhud.Ask.NeedName(Hudhud.Facet.PHONE)))
        // A product asked after the man is the newer subject; the man is still there for "us ne", which only a man can be.
        val g = HudhudTalk.noted(f0, Hudhud.Ask.Goods(listOf(100L), Hudhud.GoodsFacet.PRICE))
        assertEquals(null, g.man())
        assertEquals(7L, g.man(personOnly = true))
        assertEquals(100L, g.item())
    }

    @Test fun `a list is kept only for a list he asked for`() {
        val rows = listOf(1L, 2L, 3L).map { AnswerCard.Row(it, "N$it", "Rs 1", null) }
        val card = AnswerCard(AnswerCard.Mood.CALM, rows = rows)
        assertEquals(3, HudhudTalk.listed(Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID), card).size)
        assertEquals(0, HudhudTalk.listed(Hudhud.Ask.NeedName(Hudhud.Facet.PHONE), card).size)
        assertEquals(0, HudhudTalk.listed(Hudhud.Ask.Parties(listOf(1L, 2L)), card).size)
        // Rows that offer an entry form are a question of the form, never a list to point into.
        val forms = AnswerCard(AnswerCard.Mood.CALM, rows = rows.map { it.copy(amount = 500.0) })
        assertEquals(0, HudhudTalk.listed(Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID), forms).size)
    }
}
