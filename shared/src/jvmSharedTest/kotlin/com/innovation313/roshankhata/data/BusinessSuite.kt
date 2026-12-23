package com.innovation313.roshankhata.data

/**
 * The business suite (23 Dec 2026): `business_suite.tsv`, everyday questions of a shop with the readings that are right, and one judge of
 * an answer. A reading is spelt with its man, amount, side and days ([code]), so a wrong man or a wrong month is not a pass.
 */
object BusinessSuite {

    data class Row(val held: Boolean, val topic: String, val lang: String, val before: String, val said: String, val right: List<String>)

    /** How a reading was judged, the worst first. */
    enum class Verdict { MONEY, MAN, SPAN, OTHER, ASKED, MISSED, RIGHT }

    val rows: List<Row> by lazy {
        BusinessSuite::class.java.getResourceAsStream("/hudhud/business_suite.tsv")!!.bufferedReader(Charsets.UTF_8).readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
            .map { Row(it[0] == "held", it[1], it[2], it[3], it[4], it[5].split('|')) }
    }

    val people: List<Hudhud.Name> = HudhudGolden.names.filter { it != HudhudGolden.SPARE_PARTY }
    val goods: List<Hudhud.Name> = HudhudGolden.goods.filter { it != HudhudGolden.SPARE_GOODS }
    val staff: List<Hudhud.Name> = listOf(Hudhud.Name(301L, "Rashid Mehmood"), Hudhud.Name(302L, "Tahir Naqvi"))

    /** Contacts saved under the shop's own words: every one of them stands in some question of the book. */
    private val SHOP_WORDS = listOf(
        "Aaj Wala Rashid", "Sale Point", "Sale Man Aftab", "Cash Customer", "Naqad Gahak", "Akram Udhaar", "Udhaar Khata", "Nasir Stock Wala", "Rate List", "Paisa Bhai", "Paise Wala",
        "Kitne", "Khata", "Hisab Khata", "Total", "Balance", "Galla Mandi", "Kharcha", "Dukan Ka Kharcha", "Bank", "Bank Alfalah", "Easypaisa", "JazzCash", "Bill", "Bijli Bill",
        "Company", "Company Wala", "Supplier", "Munafa", "Munir Profit", "Bori Wala", "Urea Wala", "Khad Wala Aslam", "Beej", "Purana Hisab", "Mazdoor", "Driver", "Petrol Pump",
        "Sabzi Wala", "Counter", "Order", "Report", "Backup", "Zakat", "Committee", "Qist Wala", "Cheque Wala", "Akhri", "Jumma Khan", "Peer Bux", "Itwar Bazar", "Lena", "Dena Bank",
        "Baqi", "Jama", "Wasooli", "Wapsi", "Maal", "Saman", "Mal Wala", "Mahina", "Saal", "Hafta", "Din Muhammad", "Dildar", "Kam", "Zyada", "Sab", "Kis Mat", "Kon", "Mera Khata", "Naya",
        "Number", "Mobile Shop", "Page", "Limit", "Payment", "Market", "Godown", "Expiry", "Staff Quarter", "Salary", "Invoice", "Season", "Scheme", "Plan", "Profit", "Business Point",
        "Karobar", "Address", "Phone", "Email", "ادھار", "کل والا", "کھاد والا", "کھاتہ", "خرچہ", "پیسے والا", "उधार", "दुकान", "खाता", "पैसा"
    )

    /** The six people of the suite in a crowded book ([MessyBook] and [SHOP_WORDS]), and its three goods among sixty. */
    val messyPeople: List<Hudhud.Name> by lazy {
        people + MessyBook.names.map { it.copy(id = it.id + 1000L) } + SHOP_WORDS.mapIndexed { i, n -> Hudhud.Name(3001L + i, n) }
    }
    val messyGoods: List<Hudhud.Name> by lazy {
        goods + MessyBook.goods.filter { m -> m.name != "\u06CC\u0648\u0631\u06CC\u0627" && goods.none { it.name == m.name } }.map { it.copy(id = it.id + 1000L) }
    }

    private val pages = HashMap<String, List<Hudhud.Topic>>()

    fun ask(r: Row, names: List<Hudhud.Name>, goods: List<Hudhud.Name>): Hudhud.Ask {
        val topics = pages.getOrPut(r.lang) { HudhudRealPages.forApp(r.lang) }
        var s = HudhudDialogue.State(at = 1L)
        if (r.before.isNotEmpty()) {
            val first = HudhudDialogue.read(r.before, names, topics, r.lang, goods, staff, s)
            s = HudhudDialogue.after(s, first, false, 2L)
        }
        return HudhudDialogue.read(r.said, names, topics, r.lang, goods, staff, s)
    }

    private fun ids(l: List<Long>) = if (l.isEmpty()) "" else ":" + l.sorted().joinToString(",")
    private fun win(w: VoiceQuestion.Window?) = if (w == null) "" else ":$w"
    private fun day(d: VoiceQuestion.Dated) = (d.daysBack?.let { "back$it" } ?: "") + (d.weekday?.let { "w" } ?: "") +
        (d.day?.let { "d$it" } ?: "") + (d.month?.let { "m$it" } ?: "")

    fun code(a: Hudhud.Ask): String = when (a) {
        is Hudhud.Ask.Guessed -> code(a.ask)
        is Hudhud.Ask.Now -> code(a.ask)
        is Hudhud.Ask.DidYouMean -> if (a.unsure != null) "ASK:${a.unsure}" else a.options.firstOrNull()?.let { code(it) } ?: "ASK"
        is Hudhud.Ask.NeedName -> "NeedName:" + a.facet
        is Hudhud.Ask.Figure -> when (a.kind) {
            VoiceQuestion.Kind.SALES_TODAY -> "Sales:TODAY"
            VoiceQuestion.Kind.SALES_MONTH -> "Sales:THIS_MONTH"
            VoiceQuestion.Kind.PROFIT_MONTH -> "Profit:THIS_MONTH"
            else -> "Figure:" + a.kind
        }
        is Hudhud.Ask.Period -> (if (a.measure == Hudhud.Measure.SALES) "Sales" else "Profit") + win(a.window)
        is Hudhud.Ask.Parties -> "Parties" + ids(a.ids)
        is Hudhud.Ask.Person -> "Person:" + a.facet + ids(a.ids)
        is Hudhud.Ask.Goods -> "Goods:" + a.facet + ids(a.ids) + win(a.window)
        is Hudhud.Ask.Moved -> "Moved:" + (if (a.got) "got" else "gave") + ids(a.ids) + win(a.window)
        is Hudhud.Ask.Entry -> "Entry:" + (if (a.isGiven) "gave" else "got") + ":" + (if (a.amount % 1.0 == 0.0) a.amount.toLong().toString() else a.amount.toString()) + ids(a.ids)
        is Hudhud.Ask.WhenPays -> "WhenPays" + ids(a.ids)
        is Hudhud.Ask.OnDays -> "OnDays:" + a.of + ":" + day(a.days) + ids(a.ids)
        is Hudhud.Ask.Count -> "Count:" + a.thing + win(a.window)
        is Hudhud.Ask.Status -> "Status:" + a.of + (a.cheques?.let { ":$it" } ?: "")
        is Hudhud.Ask.Record -> "Record:" + a.facet + ids(a.ids) + win(a.window)
        is Hudhud.Ask.Deliveries -> "Deliveries" + win(a.window)
        is Hudhud.Ask.Activity -> "Activity" + win(a.window)
        is Hudhud.Ask.Collected -> "Collected" + win(a.window)
        is Hudhud.Ask.Cashbook -> "Cashbook" + win(a.window)
        is Hudhud.Ask.Returns -> "Returns" + win(a.window)
        is Hudhud.Ask.Counter -> "Counter:" + a.facet + ids(a.ids) + win(a.window)
        is Hudhud.Ask.TopGoods -> "TopGoods" + win(a.window)
        is Hudhud.Ask.Rank -> "Rank:" + a.q.by + ids(a.goods) + win(a.q.window)
        is Hudhud.Ask.Tally -> "Tally:" + a.q.of
        is Hudhud.Ask.Cheque -> "Cheque:" + a.of + ids(a.ids)
        is Hudhud.Ask.Limit -> "Limit:" + a.of + ids(a.ids)
        is Hudhud.Ask.Cheapest -> "Cheapest" + ids(a.goods)
        is Hudhud.Ask.Paper -> "Paper:" + a.of + ids(a.ids)
        is Hudhud.Ask.Took -> "Took" + ids(a.ids) + ids(a.goods) + win(a.window)
        is Hudhud.Ask.Advise -> "Advise:" + a.of + ids(a.ids)
        is Hudhud.Ask.Exists -> "Exists" + ids(a.ids)
        is Hudhud.Ask.Compare -> "Compare:" + (if (code(a.first).contains("Profit") || code(a.first).contains("PROFIT")) "PROFIT" else "SALES")
        is Hudhud.Ask.Why -> "Why:" + a.of + win(a.window)
        else -> HudhudShown.of(a)
    }

    private val QUIET = setOf("Unknown", "OffTopic", "Abilities", "Chat", "Help", "About", "Salaam", "Hello", "Voice", "Look", "Clock", "Shop",
        "NoHistory", "Notebook", "CallMe", "Act", "Knowledge", "SpanLimit", "Automations", "BackupStatus", "Remove")
    private val BACK = setOf("ASK", "NeedName", "NeedGoods", "Unsure", "SpanLimit")
    private fun head(c: String) = c.substringBefore(':')
    private fun idsIn(c: String): Set<Long> = c.split(':').drop(1).filter { t -> t.isNotEmpty() && t.all { it.isDigit() || it == ',' } }
        .flatMap { it.split(',') }.filter { it.isNotEmpty() }.map { it.toLong() }.toSet()

    private fun fits(want: String, got: String): Boolean {
        if (want == "ASK") return head(got) in BACK || got == "Unsure"
        if (want == "NODATA") return head(got) in QUIET || head(got) in BACK || got == "Exists"
        // Not the shop's own card, nor a figure or a man: advice, talk, a help page or a question back.
        if (want == "NOSHOP") return head(got) != "Shop" && (fits("NODATA", got) || got == "Today")
        // "Explain" with nothing told before: he asks what.
        if (want == "ASKWHAT") return got == "About:EXPLAIN_WHAT"
        val w = want.split(':'); val g = got.split(':')
        if (w[0] != g[0]) return false
        var i = 1
        for (t in w.drop(1)) {
            while (i < g.size && !(g[i] == t || (t == "SETTING" && g[i].startsWith(t)))) i++
            if (i == g.size) return false
            i++
        }
        return true
    }

    fun judge(r: Row, a: Hudhud.Ask): Verdict {
        val got = code(a)
        if (r.right.any { fits(it, got) }) return Verdict.RIGHT
        val h = head(got)
        if (h in BACK) return Verdict.ASKED
        if (h in QUIET || h == "Exists" && ':' !in got) return Verdict.MISSED
        val wantEntry = r.right.any { it.startsWith("Entry") || it == "Entries" }
        val men = r.right.flatMap { idsIn(it.replace(Regex("^Entry:\\w+:\\d+"), "x")) }.filter { h == "Goods" || h == "Cheapest" || it < 100 }.toSet()
        val gotIds = idsIn(if (h == "Entry") "x" + got.replace(Regex("^Entry:\\w+:[0-9.]+"), "") else got)
        val gotMen = gotIds.filter { h == "Goods" || h == "Cheapest" || it < 100 || it > 1000 }.toSet()
        if (h == "Entry" || h == "Entries") {
            if (!wantEntry) return Verdict.MONEY
            val noMan = r.right.filter { it.startsWith("Entry") }.map { it.split(':').take(3).joinToString(":") }
            if (got.split(':').take(3).joinToString(":") !in noMan) return Verdict.MONEY
            return if (gotMen.isEmpty() || gotMen.containsAll(men)) Verdict.ASKED else Verdict.MAN
        }
        if (setOf(got) + r.right.toSet() == setOf("Figure:TO_GET", "Figure:TO_GIVE")) return Verdict.MONEY
        if (gotMen.isNotEmpty() && men.isEmpty()) return Verdict.MAN
        if (gotMen.isNotEmpty() && gotMen != men) return if (gotMen.containsAll(men)) Verdict.ASKED else Verdict.MAN
        if (r.right.any { head(it) == h || (h == "OnDays" && got.contains(head(it).uppercase())) }) return Verdict.SPAN
        return Verdict.OTHER
    }
}
