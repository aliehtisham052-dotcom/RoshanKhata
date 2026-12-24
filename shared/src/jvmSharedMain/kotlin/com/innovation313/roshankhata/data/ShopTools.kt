package com.innovation313.roshankhata.data

/**
 * The tools only some trades need (24 Dec 2026, the owner's word): shown to the shop types they suit, or when switched on, and
 * nowhere else — a kiryana's screens stay as they are. The owner's own switch wins ([BookSettings.toolKey], it travels with the
 * book); without one, a tool the book already uses shows whatever the trade, so what was written is never out of reach.
 *
 * Only screens ask this. No figure, rule or right changes with it.
 */
enum class ShopTool(val key: String, private val trades: Set<String>) {
    /** Work sold beside goods, never counted as stock ([Product.isService]). */
    SERVICES("services", setOf("TAILOR", "AUTO", "SALON", "MOBILE", "ELECTRONICS", "SOLAR", "FURNITURE")),
    /** Job cards ([JobCard]): an item taken in, promised for a day. */
    JOBS("jobs", setOf("TAILOR", "AUTO", "MOBILE", "ELECTRONICS", "SOLAR", "FURNITURE")),
    /** IMEI and serial numbers with a warranty ([Serials]). */
    SERIALS("serials", setOf("MOBILE", "ELECTRONICS", "SOLAR", "AUTO")),
    /** Wholesale and dealer prices ([PriceTier]). */
    TIERS("tiers", setOf("WHOLESALE", "BUILDING", "HARDWARE", "ELECTRONICS", "MOBILE", "COSMETICS", "STATIONERY")),
    /** All of an item's sizes and colours made at once ([VariantMaker]). */
    VARIANTS("variants", setOf("CLOTHING", "FOOTWEAR", "TAILOR")),
    /** A percent for the worker who sold ([Commission]): no trade's by itself, only switched on or used. */
    COMMISSION("commission", emptySet());

    fun suits(trade: String?): Boolean = trade?.trim()?.uppercase(java.util.Locale.ROOT) in trades
}

/** What the book already holds of each tool ([KhataDao.toolsUsed]). */
data class ToolsUsed(val services: Boolean, val jobs: Boolean, val serials: Boolean, val tiers: Boolean, val variants: Boolean, val commission: Boolean) {
    fun has(t: ShopTool): Boolean = when (t) {
        ShopTool.SERVICES -> services
        ShopTool.JOBS -> jobs
        ShopTool.SERIALS -> serials
        ShopTool.TIERS -> tiers
        ShopTool.VARIANTS -> variants
        ShopTool.COMMISSION -> commission
    }
}

object ShopTools {
    /** One tool: the owner's "1" or "0" first, then the book's own use of it, then the [trade]. */
    fun shows(tool: ShopTool, trade: String?, setting: String?, used: Boolean): Boolean = when (setting) {
        "1" -> true
        "0" -> false
        else -> used || tool.suits(trade)
    }

    /** The tools this shop's screens show. [trade]: the stored name of the shop's trade, null when none was chosen. */
    suspend fun of(dao: KhataDao, trade: String?): Set<ShopTool> {
        val used = dao.toolsUsed()
        return ShopTool.entries.filterTo(LinkedHashSet()) { shows(it, trade, dao.settingValue(BookSettings.toolKey(it)), used.has(it)) }
    }

    /** The owner's own word on [tool]. */
    suspend fun set(dao: KhataDao, tool: ShopTool, on: Boolean) = dao.setSetting(BookSettings.toolKey(tool), if (on) "1" else "0")
}
