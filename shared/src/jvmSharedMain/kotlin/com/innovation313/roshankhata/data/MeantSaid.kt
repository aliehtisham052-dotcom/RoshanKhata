package com.innovation313.roshankhata.data

import java.util.Calendar

/** What the shop wrote besides its people, goods and staff: read once when the assistant opens, for [MeantSaid] and for the model's [ShopNames]. */
class MeantPlaces(val companies: List<String> = emptyList(), val villages: List<String> = emptyList(), val categories: List<String> = emptyList()) {
    companion object {
        suspend fun of(dao: KhataDao): MeantPlaces {
            val goods = dao.productsOnce()
            fun tidy(l: List<String?>) = l.mapNotNull { it?.trim()?.takeIf { w -> w.length >= 2 } }.distinct()
            return MeantPlaces(tidy(goods.map { it.company }), tidy(dao.factParties().map { it.village }), tidy(goods.map { it.category } + dao.cashCategories()))
        }
    }
}

/** The book as it stands for one question: the names the rules read too, with who is a customer. */
class MeantBook(
    val people: List<Hudhud.Name>, val goods: List<Hudhud.Name>, val staff: List<Hudhud.Name>, val places: MeantPlaces = MeantPlaces(),
    val customer: (Long) -> Boolean? = { true }
) {
    /**
     * The names the model's reader covers: each as written, and a man's first name alone, which is how he is called ("Zorak" for Zorak
     * Khan), unless it is a word of the language.
     */
    val shopNames: ShopNames by lazy {
        fun first(n: String) = n.trim().substringBefore(' ').takeIf { it != n.trim() && it.length >= 3 && !Hudhud.ordinaryWordOf(VoiceQuestion.normalise(it)) }
        ShopNames((people.map { it.name } + people.mapNotNull { first(it.name) }).distinct(), goods.map { it.name }.distinct(), places.companies, places.villages,
            (staff.map { it.name } + staff.mapNotNull { first(it.name) }).distinct())
    }
}

/**
 * What one sentence names beside its [Meaning] (2 Jan 2027): people, goods, staff, a company, a village, a kind of goods, a sum, a bound
 * and days, all found by the engine's own readers in the sentence's words and by nothing else. [slots] gives the part of it that belongs to one
 * meaning: a worker for the staff's questions and a customer for the rest, where one word is both.
 */
class MeantSaid private constructor(
    private val heard: String, private val book: MeantBook, private val now: Long,
    private val people: List<Long>, private val oneOf: Boolean, private val goods: List<Long>, private val staff: List<Long>,
    private val company: String?, private val village: String?, private val category: String?,
    private val over: Double?, private val under: Double?, private val amount: Double?,
    /** Two names, one of them of several men: which is which cannot be said in one question. */
    val muddled: Boolean,
    /** "Us ka", "his" with nobody in the talk he could be. */
    val whose: Boolean
) {

    /** Nobody and nothing of the book was named. */
    val bare: Boolean get() = people.isEmpty() && goods.isEmpty() && staff.isEmpty() && company == null && village == null

    /** [m] over the days the words say, where the rules can read them: a word is surer than a likeness. */
    fun timed(m: Meaning): Meaning {
        if (m.door != "book" && m.card?.startsWith("r_") != true) return m
        val w = VoiceQuestion.windowOf(heard)
        return when {
            days() != null && !(w != null && m.want == "compare") -> m.copy(`when` = "none")
            w != null -> NAMES[w]?.let { m.copy(`when` = it) } ?: m.copy(`when` = "none")
            // A span that is said and nobody can read is asked about, never dropped.
            VoiceQuestion.unsupportedSpan(heard) || VoiceQuestion.datedOf(heard, ::isName) != null -> m.copy(`when` = "other")
            else -> m
        }
    }

    /** Days said that are none of the model's own spans: "the last ten days", "in March", the last six months, the whole book. */
    private fun days(): Pair<Long, Long>? {
        VoiceQuestion.lastCount(heard)?.let { (d, months) ->
            val from = Calendar.getInstance().apply { timeInMillis = DayMath.startOfDay(now); if (months > 0) add(Calendar.MONTH, -months) else add(Calendar.DAY_OF_MONTH, 1 - d) }.timeInMillis
            return from to Hudhud.span(VoiceQuestion.Window.TODAY, now).second
        }
        VoiceQuestion.datedOf(heard, ::isName)?.let { return Hudhud.span(it, now) }
        return VoiceQuestion.windowOf(heard)?.takeIf { it !in NAMES }?.let { Hudhud.span(it, now) }
    }

    private fun isName(w: String): Boolean = Hudhud.wholeWordOf(w, book.people) || Hudhud.wholeWordOf(w, book.goods)

    fun slots(m: Meaning): MeantSlots {
        val records = m.card?.startsWith("r_") == true || m.card == "t_advice_credit"
        if (m.door != "book" && m.door != "do" && !records) return MeantSlots()
        val ofStaff = m.about == "staff" || m.card == "r_commission"
        // "Bayer ki bikri" is the maker's goods, "Bayer ko kitna diya" the account of that name.
        val maker = company != null && people.isNotEmpty() && m.about in MADE && people.all { id -> VoiceQuestion.saysAny(VoiceQuestion.normalise(nameOf(book.people, id)), listOf(company)) }
        val who = if (ofStaff && staff.isNotEmpty() || maker) emptyList() else people
        val span = days()
        val compared = m.want == "compare" && span != null && VoiceQuestion.windowOf(heard)?.let { it in NAMES } == true
        return MeantSlots(
            people = who, oneOf = oneOf && who.isNotEmpty(), goods = goods,
            company = company?.takeIf { (maker || people.none { id -> VoiceQuestion.saysAny(VoiceQuestion.normalise(nameOf(book.people, id)), listOf(it)) }) && goods.none { g -> VoiceQuestion.saysAny(VoiceQuestion.normalise(nameOf(book.goods, g)), listOf(it)) } },
            village = village, category = category?.takeIf { m.about in MADE || m.about == "expense" },
            staff = if (ofStaff || who.isEmpty()) staff else emptyList(),
            amount = if (m.door == "do") VoiceEntry.parse(heard, book.people.map { it.name }).amount else amount.takeIf { over == null && under == null && m.about in SUMS },
            over = over.takeIf { m.door == "book" }, under = under.takeIf { m.door == "book" },
            from = span?.first.takeIf { !compared }, to = span?.second.takeIf { !compared }, spans = if (compared && span != null) listOf(span) else emptyList(),
            by = MeantBy.said(heard).takeIf { m.want == "which" })
    }

    companion object {
        private val NAMES = mapOf(
            VoiceQuestion.Window.TODAY to "today", VoiceQuestion.Window.YESTERDAY to "yesterday", VoiceQuestion.Window.THIS_WEEK to "this_week", VoiceQuestion.Window.LAST_WEEK to "last_week",
            VoiceQuestion.Window.THIS_MONTH to "this_month", VoiceQuestion.Window.LAST_MONTH to "last_month", VoiceQuestion.Window.THIS_YEAR to "this_year", VoiceQuestion.Window.LAST_YEAR to "last_year")
        /** What a company makes or a kind of goods is: bought from it is the account's. */
        private val MADE = setOf("sale", "stock", "expiry", "price", "return", "profit")
        private val SUMS = setOf("payment", "cheque", "sale", "purchase", "expense", "promise")
        /** Words that are a kind of question before they are a kind of goods. */
        private val PLAIN by lazy { "sale sales return returns other others general misc stock payment purchase expense cash".split(" ").toSet() }
        // The bounds of the languages [VoiceQuestion.thresholdOf] does not read.
        private val OVER = listOf("বেশি", "উপরে", "أكثر من", "فوق", "بیشتر از", "بیش از", "بالای", "lebih dari", "di atas", "کان وڌيڪ", "کان مٿي", "کان وڌ")
        private val UNDER = listOf("কম", "নিচে", "أقل من", "تحت", "کمتر از", "زیر", "kurang dari", "di bawah", "کان گهٽ")
        private const val PAISA = 0.005

        internal fun nameOf(list: List<Hudhud.Name>, id: Long): String = list.firstOrNull { it.id == id }?.name.orEmpty()

        /** [old]: the rules' own reading, whose name search also hears a name by its sound; used where no whole word names anybody. [talk]: the talk as it stands. */
        fun of(heard: String, book: MeantBook, old: Hudhud.Ask, firm: Boolean, talk: HudhudDialogue.State, now: Long): MeantSaid {
            val sets = Hudhud.saidNames(heard, book.people, book.goods, people = true)
            var people = sets.flatten().distinct()
            var oneOf = sets.size == 1 && sets[0].size > 1
            val things = Hudhud.saidNames(heard, book.goods, book.people, people = false).flatten().distinct()
            val staff = Hudhud.saidNames(heard, book.staff, emptyList(), people = true).flatten().distinct()
            var goods = things
            if (people.isEmpty() && firm) HudhudDialogue.peopleOf(old)?.let { people = it; oneOf = it.size > 1 }
            if (goods.isEmpty() && firm) HudhudDialogue.goodsOf(old)?.let { goods = it }
            var whose = false
            if (people.isEmpty() && goods.isEmpty() && staff.isEmpty() && HudhudDialogue.withMan(heard, "X", english = true) != null) {
                val man = talk.person?.singleOrNull()
                val item = talk.product?.singleOrNull()
                if (man != null) people = listOf(man) else if (item != null) goods = listOf(item) else whose = true
            }
            val t = VoiceQuestion.normalise(heard)
            fun named(list: List<String>) = list.filter { VoiceQuestion.saysAny(t, listOf(it)) }.maxByOrNull { it.length }
            val money = money(heard, book.goods.filter { it.id in goods }.map { it.name })
            return MeantSaid(heard, book, now, people, oneOf, goods, staff, named(book.places.companies), named(book.places.villages),
                named(book.places.categories.filter { VoiceQuestion.normalise(it) !in PLAIN }), money.first, money.second, money.third,
                muddled = sets.size > 1 && sets.any { it.size > 1 }, whose = whose)
        }

        /** Over, under, and the one sum said in a question; a count of days, of goods, a date, a share or a name's own figure is none of them. */
        private fun money(heard: String, goods: List<String>): Triple<Double?, Double?, Double?> {
            val none = Triple<Double?, Double?, Double?>(null, null, null)
            val spelt = SumWords.spelt(heard)
            VoiceQuestion.thresholdOf(spelt)?.let { b ->
                val at = if (b.inclusive) PAISA else 0.0
                return if (b.above) Triple(b.amount - at, null, null) else Triple(null, b.amount + at, null)
            }
            val left = VoiceEntry.withoutOtherNumbers(VoiceQuestion.withoutDate(SumWords.withoutPercent(spelt)))
            val sum = VoiceQuestion.oneFigure(left) ?: return none
            val digits = sum.toLong().toString()
            if (sum < 10.0 || goods.any { g -> g.contains(digits) } || Regex("(?i)\\btop\\s+\\d").containsMatchIn(left)) return none
            val t = VoiceQuestion.normalise(left)
            return when {
                VoiceQuestion.saysAny(t, OVER) -> Triple(sum, null, null)
                VoiceQuestion.saysAny(t, UNDER) -> Triple(null, sum, null)
                else -> Triple(null, null, sum)
            }
        }
    }
}
