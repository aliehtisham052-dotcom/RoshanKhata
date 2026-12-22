package com.innovation313.roshankhata.desktop

import java.awt.Graphics2D
import java.awt.print.PageFormat

/**
 * How an A4 sheet lands on the paper a printer really has (22 Dec 2026, the audit): the whole sheet, foot included. It was
 * scaled by the width alone, so on Letter paper — wider than A4 but shorter — the last lines of a full page, the closing
 * balance among them, fell below what the printer can reach. One rule for every sheet the app lays out on A4.
 */
internal object PaperScale {
    const val A4_W = 595.0
    const val A4_H = 842.0

    /** The largest scale at which the whole A4 sheet stays inside [width] x [height] points; never below a sliver. */
    fun of(width: Double, height: Double): Double = minOf(width / A4_W, height / A4_H).coerceAtLeast(0.01)

    /** [g] set so that A4 points draw inside [format]'s printable area, the sheet centred across it. */
    fun apply(g: Graphics2D, format: PageFormat) {
        val scale = of(format.imageableWidth, format.imageableHeight)
        g.translate(format.imageableX + (format.imageableWidth - A4_W * scale) / 2, format.imageableY)
        g.scale(scale, scale)
    }
}
