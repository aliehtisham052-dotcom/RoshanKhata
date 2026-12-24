package com.innovation313.roshankhata.desktop

/**
 * What the shop's labels are printed on (22 Dec 2026): a sheet of A4 cut by hand, as before, or a roll in a label printer
 * (Xprinter, TSC and the like through its own Windows driver), one label to a page. Sizes in millimetres.
 */
internal enum class LabelPaper(val wide: Double, val high: Double, val cols: Int, val rows: Int) {
    A4(50.0, 25.0, 4, 11), ROLL_50_25(50.0, 25.0, 1, 1), ROLL_40_30(40.0, 30.0, 1, 1), ROLL_38_25(38.0, 25.0, 1, 1), ROLL_58_40(58.0, 40.0, 1, 1);

    val roll: Boolean get() = cols * rows == 1
    val perPage: Int get() = cols * rows

    /** A label's size in points. */
    val w: Double get() = wide * PT
    val h: Double get() = high * PT

    fun pages(labels: Int): Int = (labels + perPage - 1) / perPage

    /** Where label [i] of a page begins, in points: the A4 grid in the middle of its sheet; a roll's own corner. */
    fun at(i: Int): Pair<Double, Double> =
        if (roll) 0.0 to 0.0
        else (PaperScale.A4_W - cols * w) / 2 + (i % cols) * w to (PaperScale.A4_H - rows * h) / 2 + (i / cols) * h

    /** A roll's label in what its driver says it can print on ([room] points): its own size, made smaller only when it must be, never larger. */
    fun fit(roomW: Double, roomH: Double): Double = minOf(1.0, roomW / w, roomH / h).coerceAtLeast(0.05)

    /**
     * The page a roll prints on (BC-3259): the printer's own label, all of it. Java's default page carries an inch of margin on
     * every side whatever the paper, so a 50 x 25 mm label had no room left and was drawn at a twentieth of its size. The
     * margins are the app's: none, or those the printer itself keeps ([checked], the same page as the driver allows it) when
     * they leave the label nearly whole.
     */
    fun page(own: java.awt.print.PageFormat, checked: java.awt.print.PageFormat? = null): java.awt.print.PageFormat {
        val sheet = (own.clone() as java.awt.print.PageFormat).apply {
            paper = own.paper.apply { setImageableArea(0.0, 0.0, width, height) }
        }
        val real = checked?.takeIf { kotlin.math.abs(it.width - sheet.width) < 2 && kotlin.math.abs(it.height - sheet.height) < 2 }
        return if (real != null && fit(real.imageableWidth, real.imageableHeight) >= NEARLY_WHOLE) real else sheet
    }

    companion object {
        private const val NEARLY_WHOLE = 0.85
        private const val PT = 72.0 / 25.4
        /** At most this many labels at once: a slip of the finger is not a whole roll. */
        const val MOST = 2_000

        /** The copies typed: 1 to 99 of each and never more than [MOST] in all; null for anything else. */
        fun copies(typed: String, products: Int): Int? =
            com.innovation313.roshankhata.data.Digits.toLatin(typed.trim()).takeIf { t -> t.length in 1..2 && t.all { it in '0'..'9' } }?.toInt()?.takeIf { it > 0 && it.toLong() * products <= MOST }

        /** The number typed is a good one, and only the products are too many for it. */
        fun tooMany(typed: String, products: Int): Boolean = copies(typed, products) == null && copies(typed, 0) != null

        private fun file(home: java.io.File) = java.io.File(home, "label_paper.txt")

        /** The one used last on this computer. */
        fun last(home: java.io.File): LabelPaper = runCatching { valueOf(file(home).readText().trim()) }.getOrDefault(A4)
        fun keep(home: java.io.File, p: LabelPaper) { runCatching { file(home).writeText(p.name) } }
    }
}
