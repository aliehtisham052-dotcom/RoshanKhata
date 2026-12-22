package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.SealChoice
import com.innovation313.roshankhata.data.SealMark
import com.innovation313.roshankhata.desktop.gfx.Canvas
import com.innovation313.roshankhata.desktop.invoice.BusinessProfile
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.InvoiceTemplateKit
import com.innovation313.roshankhata.ui.Format
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage

/**
 * What the shop puts at the foot of a customer's statement, as the phone's does (RK-268, the owner's yes 22 Dec 2026): its
 * payment QR when there is something to pay, its signature over a ruled line, and its one seal (the Roshan Khata seal, its
 * own stamp, or none: Business Profile). Read once for a print job, off the window's thread ([of]); the sizes are the phone's
 * (PdfExport's closing block), so [StatementPrint] can keep room for them before it draws.
 */
class StatementMarks private constructor(
    private val design: Context,
    val qr: BufferedImage?,
    val signature: BufferedImage?,
    val sealed: Boolean
) {
    /** The name under the signature's line; null: the word "Signature". */
    val signedBy: String? get() = BusinessProfile.businessName(design)

    private val signatureH: Double =
        signature?.let { (SIGN_W * it.height / it.width.coerceAtLeast(1)).coerceAtMost(SIGN_H) } ?: 0.0

    /** The room these take under the closing bar; [owes]: there is something to pay, so the QR prints. */
    fun height(owes: Boolean): Double =
        (if (owes && qr != null) QR_HEAD + QR_SIZE + QR_FOOT else 0.0) + when {
            signature != null -> SIGN_TOP + maxOf(signatureH + SIGN_FOOT, if (sealed) InvoiceTemplateKit.SEAL_SIZE - 4.0 else 0.0)
            sealed -> SEAL_TOP + InvoiceTemplateKit.SEAL_SIZE
            else -> 0.0
        }

    /** [img] at its own shape inside the box, its top at [y] and its start at [left]; the height it took. */
    fun picture(g: Graphics2D, img: BufferedImage, left: Double, y: Double, w: Double, h: Double): Double {
        val k = minOf(w / img.width.coerceAtLeast(1), h / img.height.coerceAtLeast(1))
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        val at = java.awt.geom.AffineTransform(k, 0.0, 0.0, k, left + (w - img.width * k) / 2, y)
        g.drawImage(img, at, null)
        return img.height * k
    }

    /** The seal with its middle at ([cx], [cy]) on the page: the day the statement was made, and what it is. */
    fun seal(g: Graphics2D, cx: Double, cy: Double) {
        if (!sealed) return
        val c = Canvas()
        InvoiceTemplateKit.drawDocumentSeal(
            c, design, cx.toFloat(), cy.toFloat(), InvoiceTemplateKit.SEAL_SIZE, Format.dateOnly(System.currentTimeMillis()).uppercase(), "STATEMENT"
        )
        val mine = g.create() as Graphics2D
        try { c.replay(mine) } finally { mine.dispose() }
        // The preview's stamp moment belongs to an invoice (Preview.open): a statement leaves none behind for the next paper.
        SealMark.clear()
    }

    companion object {
        const val QR_SIZE = 120.0
        const val QR_HEAD = 22.0
        const val QR_FOOT = 12.0
        const val SIGN_W = 150.0
        const val SIGN_H = 60.0
        const val SIGN_TOP = 20.0
        /** Under the signature's picture: 6 to its line, 14 to the name, and the name's own foot. */
        const val SIGN_FOOT = 24.0
        const val SEAL_TOP = 16.0

        /** The open shop's marks, or null when it has none to print. Reads pictures: not on the window's thread. */
        fun of(design: Context): StatementMarks? {
            val qr = runCatching { BusinessProfile.loadQr(design)?.image }.getOrNull()
            val signature = runCatching { BusinessProfile.loadSignature(design)?.image }.getOrNull()
            val sealed = InvoiceTemplateKit.sealToPrint(design) != SealChoice.NONE
            return if (qr == null && signature == null && !sealed) null else StatementMarks(design, qr, signature, sealed)
        }
    }
}
