package com.innovation313.roshankhata.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudVoiceMode
import kotlin.math.PI
import kotlin.math.sin

/**
 * The light Hudhud stands in (23 Dec 2026, BC-2954, option C of wp27_5_perch.png; the owner: the brown bar under him looked
 * unprofessional): a soft round glow behind him and a soft floor under his feet, no line anywhere. It takes the colours of the halo round
 * the microphone (listening green, thinking gold, speaking a lighter green) and breathes slowly while he listens, thinks or speaks; at
 * rest it is still. By night his own warm light is in it, fading out before its edge.
 *
 * Its gradients are made once for a size and then only scaled and tinted, so a frame is three ovals. The clock runs only while the view
 * and its window are on screen and the phone lets things move ([Motion.enabled]); without it each look is drawn still.
 */
class HudhudGround @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    /** His stage beside this view: the light follows its place and size. */
    var stage: View? = null
        set(v) {
            field?.removeOnLayoutChangeListener(moved)
            field = v
            v?.addOnLayoutChangeListener(moved)
        }
    private val moved = OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }

    private var phase = HudhudVoiceMode.Phase.IDLE
    private var tint = colour(phase)
    /** How deep he breathes: 0 at rest, 1 while he does something; eased, so nothing jumps when a look begins or ends. */
    private var depth = 0f
    private var t = 0f
    private var clock: ValueAnimator? = null
    private var ease: ValueAnimator? = null

    private val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val warm = ContextCompat.getColor(context, R.color.hudhud_glow)
    private val halo = soft(if (night) 0.30f else 0.26f, 0.5f)
    private val floor = soft(if (night) 0.50f else 0.42f, 0.48f)
    private val warmth = soft(1f, 0.5f).apply { colorFilter = PorterDuffColorFilter(warm or OPAQUE, PorterDuff.Mode.SRC_IN); alpha = Color.alpha(warm) }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        tinted()
    }

    fun show(p: HudhudVoiceMode.Phase) {
        if (p == phase) return
        phase = p
        val to = colour(p)
        val deep = if (p == HudhudVoiceMode.Phase.IDLE) 0f else 1f
        ease?.cancel()
        if (!onScreen()) { settle(to, deep); return }
        val from = tint
        val was = depth
        ease = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = EASE_MS
            interpolator = MotionKit.STANDARD
            addUpdateListener {
                val k = it.animatedValue as Float
                tint = mix.evaluate(k, from, to) as Int
                depth = was + (deep - was) * k
                tinted()
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (ease !== animation) return
                    ease = null
                    settle(to, deep)
                }
            })
            start()
        }
        sync()
    }

    private fun settle(to: Int, deep: Float) {
        tint = to
        depth = deep
        tinted()
        sync()
        invalidate()
    }

    private fun colour(p: HudhudVoiceMode.Phase): Int = ContextCompat.getColor(
        context,
        when (p) {
            HudhudVoiceMode.Phase.LISTENING -> R.color.hudhud_voice_listen
            HudhudVoiceMode.Phase.THINKING -> R.color.hudhud_voice_think
            HudhudVoiceMode.Phase.SPEAKING, HudhudVoiceMode.Phase.IDLE -> R.color.hudhud_voice_speak
        }
    )

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }

    override fun onDetachedFromWindow() { ease?.end(); stopClock(); super.onDetachedFromWindow() }

    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }

    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    private fun onScreen(): Boolean = isAttachedToWindow && isShown && windowVisibility == VISIBLE && Motion.enabled(context)

    /** The clock runs only while he breathes and is seen. */
    private fun sync() {
        val want = (phase != HudhudVoiceMode.Phase.IDLE || depth > 0f) && onScreen()
        if (want == (clock != null)) return
        if (!want) { stopClock(); invalidate(); return }
        clock = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = BREATH_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                t = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopClock() {
        clock?.cancel()
        clock = null
        t = 0f
    }

    private fun tinted() {
        val filter = PorterDuffColorFilter(tint or OPAQUE, PorterDuff.Mode.SRC_IN)
        halo.colorFilter = filter
        floor.colorFilter = filter
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = stage ?: return
        if (s.width == 0 || s.height == 0) return
        val fit = HudhudFeet.Fit(s.width.toFloat(), s.height.toFloat())
        val him = fit.px * HudhudFeet.DRAWING
        val x = s.left + s.width / 2f
        val ground = s.top + fit.y(HudhudFeet.GROUND)
        // Half way at rest: he breathes out from there and in again.
        val breath = 0.5f + 0.5f * depth * sin(2.0 * PI * t).toFloat()
        val size = 0.94f + 0.12f * breath
        val light = ((0.55f + 0.45f * breath) * 255).toInt()
        canvas.save()
        canvas.clipRect(0, 0, width, height)
        if (warmth.alpha > 0) oval(canvas, x, s.top + s.height / 2f, s.width / 2f, s.height / 2f, warmth)
        halo.alpha = light
        oval(canvas, x, ground - him * 0.444f, him * 0.694f * size, him * 0.694f * size, halo)
        floor.alpha = light
        oval(canvas, x, ground, him * 0.639f * size, him * 0.132f * size, floor)
        canvas.restore()
    }

    private companion object {
        /** One breath: slower than the halo round the microphone, so the two never beat together. */
        const val BREATH_MS = 3_200L
        const val EASE_MS = 240L
        const val OPAQUE = 0xFF000000.toInt()
        val mix = ArgbEvaluator()
    }
}

/**
 * The small shadow at each of Hudhud's feet (BC-2954), where his drawing has them ([HudhudFeet]); smaller and fainter as he rises ([lift]),
 * from the ground under him.
 */
class HudhudFootShadow @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var stage: View? = null
        set(v) {
            field?.removeOnLayoutChangeListener(moved)
            field = v
            v?.addOnLayoutChangeListener(moved)
        }
    private val moved = OnLayoutChangeListener { s, _, _, _, _, _, _, _, _ ->
        pivotX = s.left + s.width / 2f - left
        pivotY = s.top + HudhudFeet.Fit(s.width.toFloat(), s.height.toFloat()).y(HudhudFeet.GROUND) - top
        invalidate()
    }
    private val colour = ContextCompat.getColor(context, R.color.hudhud_shadow)
    private val dark = soft(1f, 0.62f).apply { colorFilter = PorterDuffColorFilter(colour or 0xFF000000.toInt(), PorterDuff.Mode.SRC_IN) }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** Two shadows that never lie on each other: a hop may fade them without a layer of their own. */
    override fun hasOverlappingRendering(): Boolean = false

    /** He is [px] above his ground, in his stage's own px. */
    fun lift(px: Float) {
        val s = stage ?: return
        val high = HudhudFeet.Fit(s.width.toFloat(), s.height.toFloat()).px * HudhudActing.MAX_RISE
        val k = if (high <= 0f) 1f else 1f - 0.45f * (px / high).coerceIn(0f, 1f)
        scaleX = k
        scaleY = k
        alpha = k
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = stage ?: return
        if (s.width == 0 || s.height == 0) return
        val fit = HudhudFeet.Fit(s.width.toFloat(), s.height.toFloat())
        val him = fit.px * HudhudFeet.DRAWING
        dark.alpha = Color.alpha(colour)
        for (f in HudhudFeet.BOTH)
            oval(canvas, s.left - left + fit.x(f.middle), s.top - top + fit.y(f.sole), (f.right - f.left) / 2f * fit.px * 1.35f, him * 0.03f, dark)
    }
}

/** A round light one px wide, white and see-through at its edge, [core] at its middle and [half] of that at 0.6; drawn at any size by [oval]. */
private fun soft(core: Float, half: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    fun white(a: Float) = Color.argb((a * 255).toInt(), 255, 255, 255)
    shader = RadialGradient(0f, 0f, 1f, intArrayOf(white(core), white(core * half), white(0f)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
}

private fun oval(canvas: Canvas, x: Float, y: Float, rx: Float, ry: Float, paint: Paint) {
    canvas.save()
    canvas.translate(x, y)
    canvas.scale(rx, ry)
    canvas.drawCircle(0f, 0f, 1f, paint)
    canvas.restore()
}
