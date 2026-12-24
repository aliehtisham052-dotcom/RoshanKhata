package com.innovation313.roshankhata.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * The business card as a moving card (9 Nov 2026): the card's own animation (the phase the live
 * preview loops through) recorded into a silent 4-second H.264 MP4 at the card's picture size
 * (1200 x 700), 30 frames a second. One full turn of the phase over the clip, so it loops without a
 * jump when WhatsApp plays it as a GIF.
 *
 * Written by [VideoFile], as [PosterVideo]'s is (the phone's own MediaCodec, no library).
 */
object CardVideo {

    const val FPS = 30
    const val SECONDS = 4
    /** Frames in the clip: fps * seconds, never fewer. */
    const val FRAMES = FPS * SECONDS
    private const val BITRATE = 4_000_000

    /** True when [template] changes with the phase (or carries the shine band): a still card has nothing to record. */
    fun moves(template: CardTemplates.Template, data: CardTemplates.CardData): Boolean {
        if (template.shine) return true
        val w = 300
        val h = w * CardTemplates.H / CardTemplates.W
        val a = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        return try {
            for ((bmp, t) in listOf(a to 0.25f, b to 0.5f)) {
                val c = Canvas(bmp)
                val s = w.toFloat() / CardTemplates.W
                c.scale(s, s)
                template.draw(c, data, CardTemplates.W, CardTemplates.H, t)
            }
            !a.sameAs(b)
        } catch (e: Exception) {
            false
        } finally {
            a.recycle()
            b.recycle()
        }
    }

    /** Make the clip into [out]. [onProgress] gets 0..100 on the main thread. */
    suspend fun make(
        template: CardTemplates.Template,
        data: CardTemplates.CardData,
        out: File,
        onProgress: (Int) -> Unit = {}
    ): File = withContext(Dispatchers.Default) {
        val width = CardTemplates.W
        val height = CardTemplates.H
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            VideoFile(width, height, FPS, BITRATE, out).use { video ->
                val canvas = Canvas(bmp)
                for (n in 0 until FRAMES) {
                    coroutineContext.ensureActive()
                    // One full turn of the preview's phase over the clip: the last frame leads into the first.
                    val phase = n / FRAMES.toFloat()
                    bmp.eraseColor(0)
                    canvas.save()
                    template.draw(canvas, data, width, height, phase)
                    if (template.shine) CardPreviewView.drawShine(canvas, phase)
                    canvas.restore()
                    video.add(bmp, n)
                    withContext(Dispatchers.Main) { onProgress((n + 1) * 100 / FRAMES) }
                }
                video.finish(FRAMES)
            }
        } finally {
            bmp.recycle()
        }
        out
    }
}
