package com.innovation313.roshankhata.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.WorkerThread
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A QR payload as a bitmap, ready for a screen or a shared PNG.
 *
 * Plain black on white and nothing decorative on the code itself — a QR at a
 * shop counter is scanned off paper that has lived in a pocket, or off a
 * cracked screen at whatever brightness is left by evening. Error correction
 * M gives a scuffed print a fighting chance without bloating the module
 * count the way H would.
 */
object QrImage {

    /**
     * [of] on the Default dispatcher, for a screen (the ANR audit of 2 Dec 2026, L5): zxing's encode and a pixel loop
     * over a 720-900 px square (518,400-810,000 pixels, set one by one) took tens to hundreds of milliseconds of the
     * main thread on a low-end phone, before the dialog could show. The caller shows the picture on the main thread,
     * only while its screen and its question are still there.
     */
    suspend fun make(payload: String, sizePx: Int = 800): Bitmap = withContext(Dispatchers.Default) { of(payload, sizePx) }

    /** Blocking: never on the main thread. A screen asks through [make]; a background job may call it directly. */
    @WorkerThread
    fun of(payload: String, sizePx: Int = 800): Bitmap {
        val matrix = QRCodeWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                // The quiet border scanners rely on. Kept in the bitmap itself
                // so a shared PNG scans even when something crops it tight.
                EncodeHintType.MARGIN to 2
            )
        )
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            val row = y * matrix.width
            for (x in 0 until matrix.width) {
                pixels[row + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.RGB_565).apply {
            setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        }
    }
}
