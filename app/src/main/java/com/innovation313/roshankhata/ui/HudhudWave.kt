package com.innovation313.roshankhata.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.HudhudScene

/** The owner's voice as bars, in the box where he would type ([HudhudScene.bar]); it has no clock of its own ([HudhudGround.onLight]). */
class HudhudWave @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var t = 0f
    private var loud = 0f
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.hudhud_voice_speak); strokeCap = Paint.Cap.ROUND }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun at(time: Float, volume: Float) {
        t = time
        loud = volume
        if (isShown) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val step = width / HudhudScene.BARS.toFloat()
        ink.strokeWidth = step * 0.42f
        val middle = height / 2f
        val most = height * 0.36f
        for (i in 0 until HudhudScene.BARS) {
            val h = HudhudScene.bar(i, t, loud) * most
            val x = step * (i + 0.5f)
            canvas.drawLine(x, middle - h, x, middle + h, ink)
        }
    }
}

/** "Looking…" in gold, a light running over it while he looks ([at]); plain gold where nothing moves. */
class HudhudLooking @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : AppCompatTextView(context, attrs) {

    private val gold = ContextCompat.getColor(context, R.color.hudhud_voice_think)
    private val light = ContextCompat.getColor(context, R.color.hudhud_look_light)
    private val place = Matrix()
    private var run: LinearGradient? = null
    private var long = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        long = w.toFloat()
        run = if (w == 0) null else LinearGradient(0f, 0f, long, 0f, intArrayOf(gold, light, gold), floatArrayOf(0.32f, 0.5f, 0.68f), Shader.TileMode.CLAMP)
        paint.shader = null
    }

    /** [time] in seconds; one pass takes 1.6 s. */
    fun at(time: Float) {
        val g = run ?: return
        if (!isShown) return
        place.setTranslate(long * ((time / 1.6f) % 1f * 1.4f - 0.7f), 0f)
        g.setLocalMatrix(place)
        paint.shader = g
        invalidate()
    }
}
