package com.innovation313.roshankhata.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.innovation313.roshankhata.ui.NameSearch

/**
 * A product the shop actually deals in.
 *
 * WHY THIS TABLE EXISTS. Until now a product was a piece of free text written
 * twice: [BillItem.productName] on the way in, [LedgerEntry.itemName] on the
 * way out, with nothing joining them. So "urea", "Urea" and "Urea 50kg" were
 * three unrelated strings, and three questions an agri dealer must be able to
 * answer had no answer at all:
 *
 *  - how much of this is left, bought minus sold
 *  - who bought this last season, so they can be told it is in again
 *  - which customers received a batch, when that batch turns out to be bad
 *
 * The last one is not convenience. A licensed pesticide dealer records batch
 * numbers when stock arrives; if the trail stops at the counter, a recall
 * cannot reach the farmers who bought it.
 *
 * NOTHING IS TAKEN AWAY. The free text stays exactly where it is and keeps
 * working; [LedgerEntry.productId] and [BillItem.productId] are nullable and
 * every row written before today keeps a null. This table is an anchor that
 * text can be tied to, not a replacement for it, and an owner who never opens
 * a product screen loses nothing.
 */
@Entity(
    tableName = "products",
    indices = [
        Index(value = ["nameKey"], unique = true),
        Index(value = ["normalisedName"]),
        Index(value = ["barcode"]),
        Index(value = ["parentId"]),
        Index("uid")
    ]
)
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    /** As the dealer writes it, and what they will always be shown. */
    val name: String,

    /**
     * The name reduced to the one thing that is unarguably the same name:
     * itself, trimmed, in lower case. UNIQUE, so "Urea" and "urea " cannot
     * become two products.
     *
     * See [ProductName.key].
     */
    val nameKey: String,

    /**
     * The name run through the app's own spelling-folding. Indexed, and
     * deliberately NOT unique.
     *
     * The fold is built for Pakistani names and treats g and j, v and b, q and
     * k as the same sound. That is right for finding a customer and wrong for
     * refusing a product: two genuinely different brands that happen to fold
     * together would make the second one impossible to create, and the owner
     * would be told their real product does not exist. So this column only
     * ever SUGGESTS — "did you mean Urea?" — and never blocks.
     */
    val normalisedName: String,

    /**
     * Pesticide, seed, fertiliser, feed — the dealer's own words, not a fixed
     * list. Left free text on purpose: seasons will be hung off this later,
     * and a list decided here would be a list that does not fit their shop.
     */
    val category: String? = null,

    /** Bottle, litre, kg, bag, packet — what this is normally counted in. */
    val defaultUnit: String? = null,

    /**
     * Engro, FMC, Syngenta, Bayer — who makes it.
     *
     * An agri dealer stocks a dozen companies at once and thinks in them:
     * "how much Engro do I have left", "what did I buy from Bayer this
     * season". Kept separate from [category] because they answer different
     * questions — category is what the thing IS, company is who made it.
     */
    val company: String? = null,

    // ---- Agriculture Department compliance ----
    //
    // A pesticide dealer in Punjab can be inspected without warning and has
    // to show a stock register naming, for every product, what it actually
    // is: its registration, its active ingredient, its formulation. The
    // ledger has never held any of that, so an inspection has always meant
    // paperwork kept somewhere else.
    //
    // All four are nullable and none is ever required to save a product. A
    // shop selling only feed or seed should never be made to fill in a
    // pesticide registration number, and a dealer adding a product mid-sale
    // should not be stopped by a form. They are filled in when the owner has
    // the label in hand, and what is filled in is what the reports can show.

    /** Pesticide, Fertilizer, Seed — which register this belongs in. */
    val productType: String? = null,

    /**
     * EC, WP, SC, GR, SL, WG, DP, SP, AS — how the pesticide is formulated.
     * Printed on every label and asked for by name in an inspection.
     */
    val formulation: String? = null,

    /**
     * The DRAP / Agriculture Department registration number of the product.
     * Free text: the format has changed over the years and an old stock's
     * number must still be recordable exactly as the label prints it.
     */
    val registrationNumber: String? = null,

    /**
     * The active ingredient as the label states it — "Chlorpyrifos 40% EC",
     * "Urea 46% N". This is the column an inspector actually reads; the trade
     * name alone does not tell them what is in the bottle.
     */
    val technicalName: String? = null,

    // ---- What it sells for ----
    //
    // Two rates, because an agri dealer genuinely has two. Cash off the
    // counter is one price; the same bag on udhar until the crop is sold is
    // another, and the difference is the cost of waiting. A shop that quotes
    // one figure for both is either losing the wait or overcharging the man
    // who paid today.
    //
    // Both nullable, both optional, and NOTHING is calculated from them
    // without the owner asking. The ledger's arithmetic is untouched: an
    // entry's amount is still only ever what was typed into the amount box.
    // These rates offer a figure; they never write one.

    /** Counter price, paid now. Per [defaultUnit]. */
    val salePrice: Double? = null,

    /**
     * Udhar price, paid later. Per [defaultUnit].
     *
     * Kept apart from [salePrice] rather than derived from it by some
     * percentage: the markup is a judgement about a particular product and a
     * particular season, not a formula, and an app that guessed it would be
     * quoting prices the owner never set.
     */
    val creditPrice: Double? = null,

    val note: String? = null,

    val createdAt: Long = System.currentTimeMillis(),

    /**
     * Soft delete, like everything else here. A product is never removed from
     * the table, because ledger entries and bill items point at it by id and a
     * hard delete would leave them pointing at nothing.
     */
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,

    // ---- The counter (POS Phase 1, v32) ----

    /**
     * The barcode on the pack (EAN-13, UPC, a QR, the shop's own label) —
     * what a scanner reads to ring the product up. Trimmed, as scanned. Unique
     * among live products, checked by [KhataDao.productByBarcode] before a
     * save rather than by the database, so a binned product's code can be
     * reused. Null for everything not sold by scanning.
     */
    val barcode: String? = null,

    /**
     * What one [defaultUnit] costs the shop, as the owner keeps it — the
     * figure a sale's profit is measured against. Null = unknown; the counter
     * then falls back to the last purchase rate on a supplier bill, and to
     * nothing if there is none. Never calculated here.
     */
    val costPrice: Double? = null,

    /** Warn when stock falls to this or below. Null = never warn. */
    val lowStockLevel: Double? = null,

    // ---- Packs, tax and variants (schema 36) ----

    /**
     * A bigger unit this product is also bought or sold in — carton, bori,
     * dozen — and how many [defaultUnit] are in one. Stock counts in
     * [defaultUnit]: a bill of 3 cartons of 12 is 36 pieces on the shelf.
     * Both null for a product with one unit.
     */
    val packUnit: String? = null,
    val packSize: Double? = null,

    /** What one [packUnit] sells for, when it is not [salePrice] × [packSize] (a carton is often cheaper). */
    val packPrice: Double? = null,

    /**
     * The sales tax on this product, in percent (17.0 = 17%). Null = no tax,
     * or the tax the counter types on the whole ticket. Whether the price
     * already holds it is the book's setting ([BookSettings.PRICES_INCLUDE_TAX]).
     */
    val taxRate: Double? = null,

    /**
     * A variant's parent (a size, a colour, a pack of the same product): the
     * product it belongs to, and what tells it apart ("1 litre", "Red", "XL").
     * Each variant is a product of its own — its own barcode, price and stock —
     * so everything else in the app counts it as it counts any product.
     */
    val parentId: Long? = null,
    val variant: String? = null,
    /**
     * The other names the shop knows this product by (schema 45, 16 Nov 2026, the audit's T34): the same goods written
     * in another script or as people say them — "یوریا, यूरिया" for "Urea" — separated by commas or new lines
     * ([ProductFind.otherNamesOf]). The Products search, the price check and the assistant find the product by any of
     * them. Not a secret: a helper's copy carries them. Null on every product written before the column.
     */
    val otherNames: String? = null,
    /** Work, not goods (schema 47): stitching, a repair, a haircut. It is sold as any product is and never counted as stock ([Stock.of]). */
    @ColumnInfo(defaultValue = "0") val isService: Boolean = false,
    /** What a wholesale and a dealer customer pay per [defaultUnit] ([PriceTier], schema 47). Null: the ordinary price. */
    val wholesalePrice: Double? = null,
    val dealerPrice: Double? = null,
    /** How many months the shop stands behind a piece it sells (schema 47); null or 0 = no warranty. */
    val warrantyMonths: Int? = null,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next()
)

/** What [KhataDao.addProduct] did: the row's id, or which live product already holds the name or barcode. */
sealed class ProductAdd {
    data class Added(val id: Long) : ProductAdd()
    data class NameTaken(val name: String) : ProductAdd()
    data class BarcodeTaken(val name: String) : ProductAdd()
}

/**
 * The two keys a product name is looked up by, in one place.
 *
 * [key] is what uniqueness rests on. [normalised] is what similarity rests on,
 * and it deliberately delegates to [NameSearch.fold] rather than growing a
 * second folder of its own — two definitions of "the same name" in one app is
 * how a search box and a matcher end up disagreeing with each other.
 */
object ProductName {

    /**
     * Exact identity: trimmed, lower case, inner spacing evened out.
     *
     * The space is asked letter by letter, never by a pattern's "\\s" (23 Dec 2026, BC-3010): on Android that means every
     * Unicode space, on the computer the plain ones only. A name pasted with a no-break space was one product on the phone
     * and two on the computer, and the computer's backup then would not go into the phone at all.
     */
    fun key(name: String): String = buildString(name.length) {
        for (c in name.trim()) if (!c.isWhitespace()) append(c) else if (last() != ' ') append(' ')
    }.lowercase()

    /** The key a computer gave [name] before 23 Dec 2026, when it is another one: the product stands in the book under it. */
    fun oldKey(name: String): String? = name.trim().lowercase().replace(Regex("[ \\t\\n\\u000B\\f\\r]+"), " ").takeIf { it != key(name) }

    /**
     * The key a restored product keeps. It is worked out from the name, never taken on trust; but where the file's own key
     * says the same name in an older device's spacing it stays, for its book may hold both as two products and one refused
     * row would refuse the whole backup.
     */
    fun restoredKey(name: String, inFile: String?): String = inFile?.takeIf { it == oldKey(name) } ?: key(name)

    /** Similarity only. Never used to refuse a product. */
    fun normalised(name: String): String =
        key(name).split(' ').joinToString("") { NameSearch.fold(it) }
}
