package com.innovation313.roshankhata.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.innovation313.roshankhata.ui.poster3d.HeroStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * A poster as a short Status video (12 Oct): the still poster with its 3D
 * hero moving and its 2D motion (stars, glint, neon, aurora) on top, as in
 * the live preview — H.264 in an MP4, 720 × 1280, 30 frames a second, no
 * sound. WhatsApp plays it on Status as it is.
 *
 * Made with the phone's own encoder (MediaCodec) and muxer, no extra
 * library. Each frame is drawn in full, turned into YUV and given its own
 * time stamp, so the video plays at the right speed however long the phone
 * takes to draw it.
 */
object PosterVideo {

    const val WIDTH = 720
    const val HEIGHT = 1280
    const val FPS = 30
    private const val BITRATE = 5_000_000
    private const val TAG = "PosterVideo"

    /**
     * Make the video into [out].
     *
     * [base] is the poster with the hero's place left empty when there is a
     * [stage] (its hero is drawn into [heroRect] frame by frame), or the whole
     * poster when there is none. [motion] is the 2D layer. [onProgress] gets
     * 0..100 on the main thread.
     */
    suspend fun make(
        base: Bitmap,
        stage: HeroStage?,
        heroRect: RectF?,
        motion: PosterMotion.Spec,
        seconds: Float,
        out: File,
        onProgress: (Int) -> Unit = {}
    ): File {
        val frames = (seconds * FPS).toInt().coerceAtLeast(1)
        val clockStart = System.currentTimeMillis()
        // All of it off the main thread (BC-3266: the encoder was made, started and stopped, and the file's index written,
        // where the screen draws); only the hero is asked for there.
        withContext(Dispatchers.Default) {
            val canvasBmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val cache = PosterMotion.Cache()
            var hero: Bitmap? = null
            try {
                VideoFile(WIDTH, HEIGHT, FPS, BITRATE, out).use { video ->
                    val canvas = Canvas(canvasBmp)
                    val scale = WIDTH / PosterKit.W
                    val filter = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                    val heroW = heroRect?.width()?.times(scale)?.toInt() ?: 0
                    val heroH = heroRect?.height()?.times(scale)?.toInt() ?: 0
                    for (n in 0 until frames) {
                        coroutineContext.ensureActive()
                        val t = n / FPS.toFloat()
                        if (stage != null && heroRect != null) {
                            // The hero at this moment, from the GPU (main thread).
                            val now = withContext(Dispatchers.Main) {
                                try {
                                    stage.frameAt(heroW, heroH, t, clockStart + (t * 1000).toLong())
                                } catch (e: Exception) {
                                    Log.w(TAG, "frame $n: no hero", e)
                                    null
                                }
                            }
                            // One the GPU did not give: the one before it stands on. None at all: the still picture is sent,
                            // never a poster with a hole where its crate or its clock stands (R7b-14).
                            if (now != null) { hero?.recycle(); hero = now }
                            if (hero == null) error("The hero could not be drawn")
                        }
                        canvas.save()
                        canvas.scale(scale, scale)
                        canvas.drawBitmap(base, null, RectF(0f, 0f, PosterKit.W, PosterKit.H), filter)
                        hero?.let { h -> if (heroRect != null) canvas.drawBitmap(h, null, heroRect, filter) }
                        PosterMotion.draw(canvas, motion, t, cache)
                        canvas.restore()
                        video.add(canvasBmp, n)
                        withContext(Dispatchers.Main) { onProgress((n + 1) * 100 / frames) }
                    }
                    video.finish(frames)
                }
            } finally {
                hero?.recycle()
                canvasBmp.recycle()
                cache.clear()
            }
        }
        return out
    }
}
