package com.innovation313.roshankhata.data

/**
 * One item in its sizes and colours, made at once (24 Dec 2026): "Kurta" in S, M, L and Red, Blue is six products under the
 * main one ([Product.parentId], schema 36), each with its own stock, barcode and price, as every variant is. Only the typing is new.
 */
object VariantMaker {
    /** At most this many at a time: a paste of the wrong box is stopped, not written. */
    const val MAX = 60

    /** The words of a box: parted by commas or lines, each once. */
    fun words(text: String): List<String> =
        text.split(',', '،', ';', '؛', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

    /** Every size with every colour, "M Red"; one box alone gives its own words. */
    fun labels(sizes: List<String>, colours: List<String>): List<String> = when {
        colours.isEmpty() -> sizes
        sizes.isEmpty() -> colours
        else -> sizes.flatMap { s -> colours.map { c -> "$s $c" } }
    }

    /** The products [labels] become under [parent]: its price, unit, tax and warranty, and no barcode or stock of its own. */
    fun of(parent: Product, labels: List<String>): List<Product> = labels.map { l ->
        val name = parent.name.trim() + " " + l
        parent.copy(
            id = 0, uid = Uid.next(), name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name),
            parentId = parent.id, variant = l, barcode = null, otherNames = null, registrationNumber = null,
            createdAt = System.currentTimeMillis(), isDeleted = false, deletedAt = null
        )
    }
}
