package com.innovation313.roshankhata.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import com.innovation313.roshankhata.data.HudhudScene

/**
 * The page behind the whole of Hudhud's sheet and the light behind him ([HudhudScene], the film of 31 Dec 2026), its top corners rounded by
 * [corner] px as the sheet's own are. Every gradient is made once; a frame only moves and fades them, so a frame of light is a few ovals.
 * [light] is stepped by [HudhudGround], the one clock; here it is only drawn.
 */
class HudhudSceneDrawable(night: Boolean, private val corner: Float, private val density: Float) : Drawable() {

    private val look = HudhudScene.look(night)
    val light = HudhudScene.Light(night)

    /** Where his feet are, px from the top; less than 0: he is not here, and there is no light either. */
    var ground = -1f
        set(v) {
            if (v == field) return
            field = v
            invalidateSelf()
        }

    private val frame = Path()
    private val page = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spots = Array(light.count) { i ->
        val c = light.colour(i)
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val fall = IntArray(HudhudScene.SOFT.size) { k -> Color.argb((Color.alpha(c) * HudhudScene.SOFT[k] + 0.5f).toInt(), Color.red(c), Color.green(c), Color.blue(c)) }
            shader = RadialGradient(0f, 0f, 1f, fall, HudhudScene.SOFT_AT, Shader.TileMode.CLAMP)
        }
    }

    override fun onBoundsChange(bounds: Rect) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        frame.reset()
        if (w <= 0f || h <= 0f) return
        // Its foot runs past the bottom edge: only the top is round.
        frame.addRoundRect(RectF(0f, 0f, w, h + corner), corner, corner, Path.Direction.CW)
        page.shader = LinearGradient(0f, 0f, 0f, h, look.page, HudhudScene.PAGE_AT, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.clipRect(0f, 0f, w, h)
        canvas.drawPath(frame, page)
        if (ground >= 0f) {
            // Under the round corners: a light never shows outside them.
            canvas.clipRect(0f, corner, w, h)
            val dp = minOf(w, HudhudScene.WIDE * HudhudScene.WIDEST * density) / HudhudScene.WIDE
            for (i in 0 until light.count) {
                val a = (light.alpha[i] * 255f + 0.5f).toInt()
                if (a <= 0) continue
                spots[i].alpha = a
                canvas.save()
                canvas.translate(w / 2f + light.x[i] * dp, (if (i == light.rising) h else ground) + light.y[i] * dp)
                canvas.scale(light.rx[i] * dp, light.ry[i] * dp)
                canvas.drawCircle(0f, 0f, 1f, spots[i])
                canvas.restore()
            }
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
