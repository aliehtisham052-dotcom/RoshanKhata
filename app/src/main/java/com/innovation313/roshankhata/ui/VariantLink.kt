package com.innovation313.roshankhata.ui

/**
 * Which main product a product's form says it is a variant of (22 Dec 2026, BC-1871). The main products are read after the
 * form opens; a Save before that, or a name that matched none of them, cut the product off its main one in silence.
 *
 * Plain Kotlin (no Android type), so it is tested on the computer (VariantLinkKeptTest).
 */
object VariantLink {

    /** [parentId] to keep on the product; [unmatched]: the name typed is no product here, so the form must say so. */
    data class Answer(val parentId: Long?, val unmatched: Boolean = false)

    /**
     * [opened] is what the box held once the main products were in ([loaded]); [typed] what it holds now; [was] the
     * product's own link. Not loaded, or not touched: the link stays. Emptied: none. Else the product of that name.
     */
    fun of(loaded: Boolean, opened: String, typed: String, was: Long?, mains: List<Pair<Long, String>>): Answer {
        val name = typed.trim()
        return when {
            !loaded || name == opened.trim() -> Answer(was)
            name.isEmpty() -> Answer(null)
            else -> mains.firstOrNull { it.second.trim().equals(name, ignoreCase = true) }
                ?.let { Answer(it.first) } ?: Answer(null, unmatched = true)
        }
    }
}
