package com.innovation313.roshankhata.ui

/**
 * How large, and on how many lines, a text that must be read whole is drawn (23 Dec 2026, BC-2563).
 *
 * Android's own auto-size stops at its floor and then lets the line break at the space: "Rs 1,238,067" showed "Rs" alone and
 * "SAYA TERIMA" showed "SAYA", with nothing to say that a part was missing. The order here: one line at the designed size;
 * one line smaller, down to [floor]; more lines, broken at spaces only (a text with lines of its own, a tab's name over its
 * count, keeps them); and, for a word wider than the whole room, smaller
 * than the floor. Never a cut and never an ellipsis: "Rs 1,23…" reads as another sum. Plain arithmetic, tested without a phone.
 */
object WholeFit {

    class Fit(val size: Float, val lines: Int)

    /** [width]: how wide a text is at a size. A text that fits as designed is left exactly so. */
    fun of(text: String, room: Float, design: Float, floor: Float, step: Float, width: (String, Float) -> Float): Fit {
        if (room <= 0f || text.isBlank()) return Fit(design, 1)
        val least = minOf(floor, design)
        val sizes = generateSequence(design) { s -> if (s <= least) null else maxOf(least, s - step) }
        val own = text.split('\n')
        sizes.firstOrNull { s -> own.all { width(it, s) <= room } }?.let { return Fit(it, own.size) }
        val words = text.split(' ', '\n').filter { it.isNotEmpty() }
        fun whole(size: Float) = words.all { width(it, size) <= room }
        sizes.firstOrNull(::whole)?.let { return Fit(it, own.sumOf { l -> lines(l, room, it, width) }) }
        var size = least
        while (size > 1f && !whole(size)) size *= 0.95f
        return Fit(size, own.sumOf { lines(it, room, size, width) })
    }

    private fun lines(text: String, room: Float, size: Float, width: (String, Float) -> Float): Int {
        var n = 1
        var line = ""
        for (w in text.split(' ').filter { it.isNotEmpty() }) {
            val next = if (line.isEmpty()) w else "$line $w"
            if (width(next, size) <= room) line = next else { n++; line = w }
        }
        return n
    }
}
