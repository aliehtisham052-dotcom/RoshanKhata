package com.innovation313.roshankhata.data

/**
 * Three small sums of the book asked in a shopkeeper's words (22 Dec 2026, GAPS G1, G2 and G7), read by the rules alone: what the
 * expenses went on ("is mahine kharch kis cheez par zyada hua", "bijli ka kharch kitna"), one product's margin from its own cost and
 * cash price ("Urea par kitna munafa hota hai": it was answered with the WHOLE shop's profit) and the average sale ("aaj average bill
 * kitna": it was answered with a count of the supplier's bills).
 *
 * Each is a narrower view of an ask the owner's or a manager's alone already ([Hudhud.Ask.Cashbook], [Hudhud.Ask.Goods] of the cost,
 * [Hudhud.Ask.Counter]), so the same gate holds it. Nothing here reads which way money runs, and a sentence that holds a cue of
 * giving, taking, "why" or "how" is left to the reader it had before.
 */
internal object HudhudSmallSums {

    private val EXPENSE = listOf(
        "kharch", "kharcha", "kharche", "kharchay", "kharchon", "akhrajat", "expense", "expenses", "spending",
        "خرچ", "خرچہ", "خرچے", "اخراجات", "खर्च", "ख़र्च", "खर्चा", "खर्चे"
    )

    /** "On what": the split is asked, not the total. */
    private val ON_WHAT = listOf(
        "kis cheez par", "kis cheez pe", "kis cheez ka", "kis cheez mein", "kis kis cheez", "kin cheezon", "kis par", "kis kis par", "kahan kahan", "kahan zyada",
        "kaun sa kharch", "kaun sa kharcha", "kaunsa kharcha", "kaun se kharche", "kis qisam", "category", "categories", "sab se bara kharch", "sab se bara kharcha",
        "sab se zyada kharch", "sab se zyada kharcha", "on what", "what kind", "by kind", "which expense", "which expenses", "biggest expense", "highest expense", "largest expense",
        "کس چیز پر", "کس کس چیز", "کس پر", "کون سا خرچ", "سب سے بڑا خرچ", "سب سے زیادہ خرچ", "किस चीज पर", "किस चीज़ पर", "किस पर", "कौन सा खर्च", "सबसे बड़ा खर्च", "सबसे ज्यादा खर्च"
    )

    /** What a shop commonly spends on: beside the word for expense, the split tells it. */
    private val KINDS: List<List<String>> = listOf(
        listOf("bijli", "electricity", "wapda", "بجلی", "बिजली"), listOf("kiraya", "kiraye", "rent", "کرایہ", "کرائے", "किराया", "किराए"),
        listOf("transport", "ٹرانسپورٹ"), listOf("petrol", "diesel", "fuel", "پٹرول", "पेट्रोल"), listOf("chai", "tea", "چائے", "चाय"),
        listOf("gas"), listOf("internet"), listOf("repair", "marammat")
    )
    private val KIND = KINDS.flatten()

    /** The names one kind of expense goes by ([word]: the one said). */
    fun kindWords(word: String): List<String> = KINDS.firstOrNull { word in it } ?: listOf(word)

    private val MARGIN = listOf(
        "margin", "munafa", "munafay", "munafe", "profit", "bachta", "bachti", "bachat", "مارجن", "منافع", "بچتا", "मार्जिन", "मुनाफा", "मुनाफ़ा", "बचता"
    )

    private val AVERAGE = listOf("average", "avg", "ausat", "ausatan", "اوسط", "اوسطا", "ایوریج", "औसत", "एवरेज")

    private val ONE_SALE = listOf(
        "bill", "bills", "sale", "sales", "bikri", "ticket", "receipt", "invoice", "gahak", "customer", "بل", "سیل", "فروخت", "بکری", "گاہک", "बिल", "सेल", "बिक्री", "ग्राहक"
    )

    /** Words that make the average something else than one sale's: a day's, a cost, an age, a purchase. */
    private val OTHER_AVERAGE = listOf(
        "cost", "lagat", "khareed", "kharid", "purchase", "supplier", "suppliers", "days", "din", "roz", "rozana", "daily", "per day", "per month", "stock", "collection",
        "mahana", "monthly", "margin", "munafa", "profit", "rate", "لاگت", "خرید", "سپلائر", "دن", "روز", "روزانہ", "اسٹاک", "लागत", "खरीद", "सप्लायर", "दिन", "रोज", "स्टॉक"
    )

    /** A word of these and the sentence is another question's: why, how to do it, a comparison, the staff, money given or taken. */
    private val NOT_HERE = listOf(
        "kyun", "kyon", "why", "kaise", "kese", "how do i", "how to", "muqabla", "compare", "farq", "se zyada tha", "likho", "likh do", "likh dein", "add", "daal do",
        "tankhwah", "salary", "staff", "mulazim", "diya", "diye", "liya", "liye", "udhaar", "udhar", "baqaya", "baqi", "cheque",
        "کیوں", "کیسے", "مقابلہ", "لکھو", "لکھ دو", "تنخواہ", "دیا", "لیا", "ادھار", "بقایا", "باقی", "क्यों", "कैसे", "लिखो", "तनख्वाह", "दिया", "लिया", "उधार", "बकाया", "बाकी"
    )

    private val HOW_MUCH = listOf("kitna", "kitni", "kitne", "kya", "how much", "what", "batao", "bataiye", "dikhao", "کتنا", "کتنی", "کتنے", "کیا", "کتنے", "बताओ", "कितना", "कितनी", "कितने", "क्या")

    /** Said of goods SOLD ("Urea bik kar kitna munafa hua"): a sum of the past, not what one unit leaves. */
    private val PAST_SUM = listOf("hua", "hui", "hue", "kamaya", "kamaye", "bika", "biki", "bike", "becha", "bechi", "earned", "made", "sold", "total", "kul", "ہوا", "ہوئی", "کمایا", "بکا", "بیچا", "کل", "हुआ", "कमाया", "बिका", "बेचा", "कुल")

    /** The margin said to be small or large ("Cement pe munafa kam hai") is a remark, not a question of what it is (BC-1106's own case). */
    private val REMARK = listOf("kam", "zyada", "low", "less", "high", "more", "acha", "کم", "زیادہ", "कम", "ज्यादा", "ज़्यादा")

    private fun has(t: String, list: List<String>) = VoiceQuestion.saysAny(t, list)

    /**
     * What the expenses went on, or the average sale, of [heard]; null when it asks neither. [isName]: a word the book knows as a
     * man's or a product's name. Read before the everyday readers, so a figure or a name leaves the sentence to them.
     */
    fun read(heard: String, isName: (String) -> Boolean): Hudhud.Ask? {
        val t = VoiceQuestion.normalise(heard)
        val said = t.split(' ').filter { it.isNotEmpty() }
        if (said.isEmpty() || said.size > MAX_WORDS || said.any { w -> w.any { it.isDigit() } }) return null
        if (has(t, NOT_HERE) || VoiceQuestion.unsupportedSpan(heard)) return null
        if (has(t, EXPENSE) && !has(t, MARGIN) && (has(t, ON_WHAT) || (has(t, KIND) && has(t, HOW_MUCH)))) {
            if (said.any { isName(it) && it !in KIND }) return null
            // "Bijli ka kharch kitna" asks that one kind; "on what" asks the split.
            val one = if (has(t, ON_WHAT)) null else KINDS.filter { has(t, it) }.singleOrNull()?.first()
            return Hudhud.Ask.Cashbook(VoiceQuestion.windowOf(heard) ?: VoiceQuestion.Window.THIS_MONTH, spent = true, kind = one)
        }
        if (said.any(isName)) return null
        if (has(t, AVERAGE) && has(t, ONE_SALE) && !has(t, OTHER_AVERAGE)) {
            return Hudhud.Ask.Counter(Hudhud.CounterFacet.BIGGEST, VoiceQuestion.windowOf(heard) ?: VoiceQuestion.Window.TODAY, average = true)
        }
        return null
    }

    /**
     * One product's margin ("Urea ka margin", "Urea par kitna munafa hota hai"): [product] the ids the sentence names. A span of days or
     * a word of goods sold asks what was earned over it, which this is not: null, and the sentence is read as before.
     */
    fun margin(heard: String, product: List<Long>): Hudhud.Ask? {
        if (product.isEmpty()) return null
        val t = VoiceQuestion.normalise(heard)
        if (t.any { it.isDigit() } || !has(t, MARGIN) || has(t, NOT_HERE) || has(t, PAST_SUM) || has(t, REMARK)) return null
        if (VoiceQuestion.windowOf(heard) != null || VoiceQuestion.unsupportedSpan(heard)) return null
        return Hudhud.Ask.Goods(product, Hudhud.GoodsFacet.COST, margin = true)
    }

    private const val MAX_WORDS = 16
}
