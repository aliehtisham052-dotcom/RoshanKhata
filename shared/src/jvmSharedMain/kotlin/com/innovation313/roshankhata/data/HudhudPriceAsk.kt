package com.innovation313.roshankhata.data

/** What a price question with a percent works out ([HudhudPriceAsk]). [WHICH]: "20 percent profit" fits two rules, so it is asked back. */
enum class KnowPrice {
    FROM_MARGIN, FROM_MARKUP, AFTER_DISCOUNT, WHICH,
    /** The tax of a sum at the rate the sentence says ([HudhudTaxAsk]): on top of it, already in it, or not said which (asked back). */
    TAX_ON_TOP, TAX_INSIDE, TAX_WHICH
}

/**
 * A price worked from the sentence's own figures (22 Dec 2026, GAPS G4 and G10): "lagat 800 hai 20 feesad margin par qeemat kya
 * rakhun" and "cost 800 sale 1000 discount 10 percent margin kitna rahega". Both were read as the book's low stock and the day's
 * discounts. A strict reader beside [HudhudKnowledge]'s: every word is a role, a percent, the measure, a word that asks the price or a
 * little word, each figure's role is SAID, and the answer says the figures are the sentence's, never the book's. A profit "of 20
 * percent" may be of the cost or of the price: asked, never guessed.
 */
internal object HudhudPriceAsk {

    private const val COST = "c"; private const val COST_AFTER = "C"; private const val SALE = "s"; private const val SALE_AFTER = "S"
    private const val PCT = "%"; private const val MARGIN = "m"; private const val MARKUP = "u"; private const val PROFIT = "p"
    private const val DISCOUNT = "d"; private const val PRICE = "q"; private const val ASK = "a"; private const val MONEY = "r"
    private val OWNERS = setOf(MARGIN, MARKUP, PROFIT, DISCOUNT)

    private val VOCAB: Map<String, List<String>> = mapOf(
        COST to listOf("cost price", "cost", "lagat", "kharid", "khareed", "kharid qeemat", "purchase price", "buying price", "bought for", "bought at", "costs", "لاگت", "خرید", "قیمت خرید", "लागत", "खरीद"),
        COST_AFTER to listOf("ki cheez", "ki chiz", "ka maal", "wali cheez", "ki li", "mein li", "mein kharidi", "mein khareedi", "mein aayi", "ki aayi", "کی چیز", "کا مال", "میں لی", "میں خریدی", "की चीज", "का माल", "में ली", "में खरीदी"),
        SALE to listOf("sale price", "selling price", "sale", "bikri", "farokht", "sell at", "sold at", "sell for", "قیمت فروخت", "فروخت", "बिक्री"),
        SALE_AFTER to listOf("mein bechi", "mein becha", "mein bechta hoon", "mein bechte hain", "mein bechun", "mein bechni", "par bechi", "میں بیچی", "میں بیچتا ہوں", "में बेची", "में बेचता हूं"),
        PCT to listOf("percent", "per cent", "percentage", "feesad", "fisad", "fesad", "فیصد", "प्रतिशत"),
        MARGIN to listOf("margin", "marjin", "مارجن", "मार्जिन"),
        MARKUP to listOf("markup", "mark up", "مارک اپ", "मार्कअप"),
        PROFIT to listOf("munafa", "munafay", "munafe", "profit", "منافع", "मुनाफा", "मुनाफ़ा"),
        DISCOUNT to listOf("discount", "chhoot", "riayat", "رعایت", "ڈسکاؤنٹ", "چھوٹ", "छूट", "डिस्काउंट"),
        PRICE to listOf(
            "qeemat kya rakhun", "qeemat kitni rakhun", "qeemat kya rakhni chahiye", "qeemat kitni rakhni chahiye", "qeemat kya honi chahiye", "qeemat kitni honi chahiye",
            "qeemat kya hogi", "qeemat kitni hogi", "qeemat kya ho", "qeemat nikalo", "qeemat nikal do", "qeemat batao", "sale price kya rakhun", "sale price kitni rakhun", "sale price kya hogi",
            "sale price kitni hogi", "sale price kya ho", "price kya rakhun", "price kitni rakhun", "price kya honi chahiye", "price kya hogi", "rate kya rakhun", "rate kitna rakhun",
            "kitne mein bechun", "kitne mein bechu", "kitne ka bechun", "kitne mein bechni chahiye", "kitne mein bechna chahiye", "kis qeemat par bechun", "kya qeemat rakhun",
            "what price", "what selling price", "what should i sell it for", "what should i sell for", "what should the price be", "what should the selling price be", "what sale price",
            "قیمت کیا رکھوں", "قیمت کتنی رکھوں", "قیمت کیا ہونی چاہیے", "قیمت کیا ہوگی", "کتنے میں بیچوں", "कीमत क्या रखूं", "कीमत कितनी रखूं", "कीमत क्या होनी चाहिए", "कितने में बेचूं"
        ),
        ASK to listOf("kitna", "kitni", "how much", "what", "کتنا", "کتنی", "कितना", "कितनी"),
        MONEY to listOf("rs", "rupay", "rupaye", "rupees", "روپے", "रुपये", "रुपए")
    )

    private val PHRASES: List<Pair<List<String>, String>> by lazy {
        VOCAB.flatMap { (k, l) -> l.map { VoiceQuestion.normalise(it).split(' ').filter { w -> w.isNotEmpty() } to k } }.sortedByDescending { it.first.size }
    }

    private val LITTLE = StrictWords(
        "rakh rakhna rakhun rakhni rakhne kar karun karke doon dun dein du dene denay chahiye chahie par pe baad after then with want wanted will be left if give i at for " +
            "rahega rahegi bachega bachegi rahe bache lag laga lagaun lagane bhi mera meri mujhe hisaab of my is get keep need",
        "رکھ کر دوں دینے چاہیے پر بعد رہے گا بچے گا لگاؤں مجھے حساب", "रख कर दूं देने चाहिए पर बाद रहेगा बचेगा लगाऊं मुझे हिसाब"
    )

    /** [words] of the sentence, each figure as [number] plus its place in [figures]. [little]: the general reader's own little words. */
    fun read(words: List<String>, figures: List<Double?>, number: String, isName: (String) -> Boolean, little: (String) -> Boolean): Hudhud.Ask.Knowledge? {
        if (figures.size !in 2..3 || figures.any { it == null } || words.any(isName)) return null
        val t = ArrayList<String>()
        var i = 0
        while (i < words.size) {
            if (words[i].startsWith(number) && words[i].drop(number.length).let { it.isNotEmpty() && it.all(Char::isDigit) }) { t += words[i]; i++; continue }
            val hit = PHRASES.firstOrNull { (p, _) -> i + p.size <= words.size && p.indices.all { words[i + it] == p[it] } }
            if (hit != null) { t += hit.second; i += hit.first.size } else if (LITTLE.has(words[i]) || little(words[i])) i++ else return null
        }
        val at = t.indices.filter { t[it].startsWith(number) }
        if (at.size != figures.size) return null
        fun value(p: Int) = figures[t[p].drop(number.length).toInt()]!!
        val percents = at.filter { t.getOrNull(it + 1) == PCT }
        val pct = percents.singleOrNull() ?: return null
        val owner = t.getOrNull(pct - 1)?.takeIf { it in OWNERS } ?: t.getOrNull(pct + 2)?.takeIf { it in OWNERS } ?: return null
        fun roleOf(p: Int): String? {
            var j = p + 1
            while (t.getOrNull(j) == MONEY) j++
            when (t.getOrNull(j)) { COST_AFTER -> return COST; SALE_AFTER -> return SALE }
            var k = p - 1
            while (k >= 0 && t[k] == MONEY) k--
            return t.getOrNull(k)?.takeIf { it == COST || it == SALE }
        }
        val money = at.filter { it != pct }
        val cost = money.filter { roleOf(it) == COST }
        val sale = money.filter { roleOf(it) == SALE }
        val percent = value(pct)
        if (owner == DISCOUNT) {
            // The margin, markup or profit left after a discount: both prices said, and what is asked said beside them.
            if (cost.size != 1 || sale.size != 1 || PRICE in t || t.none { it == MARGIN || it == MARKUP || it == PROFIT }) return null
            return asked(KnowPrice.AFTER_DISCOUNT, "K206", value(cost[0]), value(sale[0]), percent)
        }
        // A price from a cost and a wanted margin or markup: the price is asked, and no sale price is given.
        if (PRICE !in t || cost.size != 1 || money.size != 1 || DISCOUNT in t) return null
        val measures = t.filter { it == MARGIN || it == MARKUP || it == PROFIT }.toSet()
        return when (measures) {
            setOf(MARGIN) -> asked(KnowPrice.FROM_MARGIN, "K216", value(cost[0]), null, percent)
            setOf(MARKUP) -> asked(KnowPrice.FROM_MARKUP, "K202", value(cost[0]), null, percent)
            setOf(PROFIT) -> Hudhud.Ask.Knowledge(KnowKind.NEEDS_CLARIFICATION, cost = value(cost[0]), percent = percent, price = KnowPrice.WHICH)
            else -> null
        }
    }

    private fun asked(price: KnowPrice, atom: String, cost: Double, sale: Double?, percent: Double): Hudhud.Ask.Knowledge? =
        HudhudKnowledge.atom(atom)?.let { Hudhud.Ask.Knowledge(KnowKind.CALCULATED, atom = atom, cost = cost, sale = sale, percent = percent, price = price) }
}
