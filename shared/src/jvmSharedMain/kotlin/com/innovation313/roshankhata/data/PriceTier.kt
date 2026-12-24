package com.innovation313.roshankhata.data

/**
 * Which price list a customer buys at (schema 47): the ordinary one, wholesale or dealer ([Party.priceTier]). Kept as a key,
 * never a word. A product with no price of that list is sold at its ordinary one, so a list half filled in never sells at nothing.
 */
object PriceTier {
    const val WHOLESALE = "wholesale"
    const val DEALER = "dealer"
    val ALL = listOf(WHOLESALE, DEALER)

    /** [key] as this version knows it; anything else is the ordinary list. */
    fun of(key: String?): String? = key?.takeIf { it in ALL }

    /** [product]'s own price on [tier]'s list, per its unit; null when it has none there (or [tier] is the ordinary list). */
    fun own(product: Product, tier: String?): Double? = when (of(tier)) {
        WHOLESALE -> product.wholesalePrice
        DEALER -> product.dealerPrice
        else -> null
    }?.takeIf { it > 0.0 }

    /** [product] as a customer of [tier]'s list is priced: his own price in place of the cash and the credit one, where the list has it. For a form that offers the product's prices; never written back. */
    fun forCustomer(product: Product, tier: String?): Product = own(product, tier)?.let { product.copy(salePrice = it, creditPrice = it) } ?: product

    /**
     * What one [unit] of [product] costs on [tier]'s list, [unitRate] being the unit's price there. A pack: the unit's price times its
     * size, and never more than the pack's own ordinary price — a carton marked down for everybody is not dearer for a dealer.
     */
    fun rateFor(product: Product, unit: String?, unitRate: Double, tier: String?): Double {
        if (own(product, tier) == null || !Units.isPack(product, unit)) return Units.rateFor(product, unit, unitRate)
        val bySize = LineMath.round(unitRate * product.packSize!!)
        return product.packPrice?.takeIf { it > 0.0 }?.let { minOf(it, bySize) } ?: bySize
    }
}
