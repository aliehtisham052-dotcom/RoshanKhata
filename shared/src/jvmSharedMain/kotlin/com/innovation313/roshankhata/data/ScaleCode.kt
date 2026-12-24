package com.innovation313.roshankhata.data

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A weighing scale's label (21 Oct 2026, the critical review): the scale
 * prints an EAN-13 of its own — a two-digit prefix ("21" unless the book says
 * otherwise), the item's five-digit scale code, five digits of weight in
 * grams (or of price, in paisa/cents, on a scale set to print prices), and
 * the check digit. The product it names is the one whose barcode is that
 * scale code. A code that is some product's own barcode is that product
 * first; only an unknown code is read as a scale label.
 */
object ScaleCode {

    /**
     * How this shop's scale prints: its prefix, whether the five value digits
     * are a price instead of grams, and how many of those digits come after
     * the decimal point (21 Oct 2026, the owner: "for every country"). A scale
     * in a cents/paisa currency prints 01250 for 12.50 (2); one set to whole
     * rupees, riyals or rupiah prints 01250 for 1,250 (0); a dinar scale may
     * print three. The owner picks what his labels show.
     */
    data class Rule(val prefix: String = DEFAULT_PREFIX, val price: Boolean = false, val decimals: Int = DEFAULT_DECIMALS)

    /** What a label says: the item's scale code, and its weight in kilograms or its price. */
    data class Label(val code: String, val kilograms: Double?, val price: Double?)

    /**
     * One weighed line: how much, at what rate (the shelf's, or the label's
     * price spread over the weight), and the shelf's rate it was read at — so
     * a label whose money is not the shelf's is a price change ([CounterDraft.repriced]).
     */
    data class Line(val product: Product, val quantity: Double, val rate: Double, val shelf: Double = rate)

    const val DEFAULT_PREFIX = "21"
    const val DEFAULT_DECIMALS = 2

    /** The decimals a book's setting names: 0 to 3, else the default. */
    fun decimalsOf(v: String?): Int = v?.trim()?.toIntOrNull()?.takeIf { it in 0..3 } ?: DEFAULT_DECIMALS

    fun rule(prefix: String?, price: String?, decimals: String? = null): Rule =
        Rule(prefix?.trim()?.takeIf { it.length == 2 && it.all(Char::isDigit) && it.startsWith("2") } ?: DEFAULT_PREFIX, BookSettings.isOn(price), decimalsOf(decimals))

    suspend fun rule(dao: KhataDao): Rule =
        rule(dao.settingValue(BookSettings.SCALE_PREFIX), dao.settingValue(BookSettings.SCALE_PRICE), dao.settingValue(BookSettings.SCALE_PRICE_DECIMALS))

    /** What "01250" on a price label reads as with [decimals]: for the settings' example. */
    fun example(decimals: Int): Double = 1250 / Math.pow(10.0, decimals.toDouble())

    /** The label, when [code] is one: 13 digits, this scale's prefix, its check digit right. */
    fun read(code: String, rule: Rule): Label? {
        val c = Digits.toLatin(code.trim())
        if (c.length != 13 || !c.all(Char::isDigit) || !c.startsWith(rule.prefix) || !Barcodes.isValidEan(c)) return null
        val item = c.substring(2, 7)
        val value = c.substring(7, 12).toInt()
        return if (rule.price) Label(item, null, value / Math.pow(10.0, rule.decimals.toDouble())) else Label(item, value / 1000.0, null)
    }

    /** The product whose barcode is the label's scale code, with or without its leading zeros. */
    fun productOf(products: List<Product>, item: String): Product? {
        val bare = item.trimStart('0')
        return products.firstOrNull { p -> !p.isDeleted && p.barcode != null && Digits.toLatin(p.barcode.trim()).let { it == item || it.trimStart('0') == bare } }
    }

    /**
     * The whole reading: the product and how much of it. A weight label is
     * that many kilograms at the shelf's [rateOf]; a price label is the
     * weight that price buys (to the gram), at the rate that makes the line
     * come to the label's price exactly: a derived rate keeps [Cost.RATE_DECIMALS] (BC-3053; cut to two
     * decimals, one label in four came a coin or more off). Null when the code is not a label
     * of a product this book has.
     */
    fun line(code: String, rule: Rule, products: List<Product>, rateOf: (Product) -> Double): Line? {
        val label = read(code, rule) ?: return null
        val product = productOf(products, label.code) ?: return null
        val shelf = rateOf(product)
        label.kilograms?.let { kg -> return if (kg > 0.0) Line(product, kg, shelf, shelf) else null }
        val price = label.price ?: return null
        if (price <= 0.0) return null
        if (shelf <= 0.0) return Line(product, 1.0, price, shelf)
        val kg = BigDecimal.valueOf(price / shelf).setScale(3, RoundingMode.HALF_UP).toDouble().coerceAtLeast(0.001)
        return Line(product, kg, Cost.roundRate(price / kg), shelf)
    }
}
