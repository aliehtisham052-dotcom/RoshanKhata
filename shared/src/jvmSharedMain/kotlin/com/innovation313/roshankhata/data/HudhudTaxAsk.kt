package com.innovation313.roshankhata.data

/**
 * The tax on a bill at the rate the owner says ("5000 ke bill par 17 percent tax kitna banega"; B-12, recommended, done under his general instruction of 23 Dec 2026, BC-2695): the
 * sum and the percent are the sentence's own, no rate is known or kept, and when the sentence does not say whether the tax is in the sum or on
 * top of it he asks first. A strict reader: one sum, one percent, the word tax, and little words; any other word leaves the sentence as it was,
 * so a man, a product or an entry is never read as a tax.
 */
internal object HudhudTaxAsk {

    /** The counter's highest rate ([SaleMath.MAX_RATE]; the reader is built without the tables, so BusinessSuiteTest holds the two equal). */
    const val MAX_SUM = 1_000_000_000.0

    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }
    private fun set(text: String): Set<String> = text.split(' ', '\n').filter { it.isNotBlank() }.flatMap { words(it) }.toSet()

    private val TAX: Set<String> by lazy { set("tax taxes gst vat ٹیکس टैक्स जीएसटी") }
    private val PERCENT: Set<String> by lazy { set("percent percentage feesad fisad fesad فیصد प्रतिशत फीसदी") }
    private val INSIDE: Set<String> by lazy { set("shamil included include inclusive including andar شامل اندر शामिल अंदर") }
    private val ON_TOP: Set<String> by lazy { set("upar ooper oopar alag extra plus top exclusive excluded اوپر الگ ऊपर अलग") }
    private val NOT: Set<String> by lazy { set("nahi nahin not without baghair bina نہیں بغیر नहीं बिना") }
    private val LITTLE: Set<String> by lazy { set("""
        ka ke ki ko par pe per mein me se hai hain ho hoga hogi banega banta bane bana kitna kitni kya batao nikalo nikaal do dein laga kar lagao lagega lagaun bill raqam rupay rs rupees sales total mila milakar aur sab
        sale amount the of on in a at is what how much will be with for to and it calculate my this work out add added
        کا کے کی کو پر میں سے ہے ہیں ہوگا بنے گا بنتا کتنا کتنی کیا بتاؤ نکالو دو لگا کر لگاؤ بل رقم روپے سیلز ٹوٹل اور
        का के की को पर में से है हैं होगा बनेगा बनता कितना कितनी क्या बताओ निकालो दो लगा कर लगाओ बिल रकम रुपये टोटल और
    """) }

    /** Included or on top, as the words say it; null when they do not (or say both, or deny one). */
    private fun way(w: List<String>): KnowPrice? {
        val a = w.any { it in INSIDE }
        val b = w.any { it in ON_TOP }
        if (a == b || w.any { it in NOT }) return null
        return if (a) KnowPrice.TAX_INSIDE else KnowPrice.TAX_ON_TOP
    }

    fun read(heard: String): Hudhud.Ask.Knowledge? {
        val text = Regex("(?<=\\d)\\s*[%٪]").replace(Digits.toLatin(heard), " percent ").replace(Regex("(?<=\\d)[,٬](?=\\d)"), "")
        val w = text.trim().split(Regex("\\s+")).flatMap { t -> if (Regex("\\d+(\\.\\d+)?").matches(t.trim('?', '؟', ',', '.'))) listOf(t.trim('?', '؟', ',', '.')) else words(t) }
        if (w.size !in 4..18 || w.none { it in TAX }) return null
        val figures = w.indices.filter { w[it][0].isDigit() }
        if (figures.size != 2) return null
        val pct = figures.singleOrNull { w.getOrNull(it + 1) in PERCENT } ?: return null
        if (w.indices.any { i -> i !in figures && w[i] !in TAX && w[i] !in PERCENT && w[i] !in INSIDE && w[i] !in ON_TOP && w[i] !in NOT && w[i] !in LITTLE }) return null
        val percent = w[pct].toDoubleOrNull() ?: return null
        val sum = w[figures.first { it != pct }].toDoubleOrNull() ?: return null
        if (percent <= 0.0 || percent > 100.0 || sum <= 0.0 || sum > MAX_SUM) return null
        return of(sum, percent, way(w))
    }

    fun of(sum: Double, percent: Double, way: KnowPrice?): Hudhud.Ask.Knowledge =
        Hudhud.Ask.Knowledge(if (way == null) KnowKind.NEEDS_CLARIFICATION else KnowKind.CALCULATED, sale = sum, percent = percent, price = way ?: KnowPrice.TAX_WHICH)

    /** "Shamil hai", "on top" said to the question he asked: the same sum with the way said; null: not an answer to it. */
    fun answered(heard: String, told: Hudhud.Ask?): Hudhud.Ask? {
        val k = told as? Hudhud.Ask.Knowledge ?: return null
        val sum = k.sale
        val percent = k.percent
        if (k.price != KnowPrice.TAX_WHICH || sum == null || percent == null) return null
        val w = words(heard)
        if (w.isEmpty() || w.size > 7 || w.any { it !in INSIDE && it !in ON_TOP && it !in LITTLE && it !in TAX }) return null
        return way(w)?.let { of(sum, percent, it) }
    }
}
