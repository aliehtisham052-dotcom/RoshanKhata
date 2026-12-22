package com.innovation313.roshankhata.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.HudhudVoiceMode

/**
 * The one voice indicator (8 Dec 2026, the owner: "pata nahi chalta kab sun raha hai"; and "premium, like the big assistants"):
 * a calm halo drawn around Hudhud's round microphone button, behind it, with one look per [HudhudVoiceMode.Phase]:
 *  - LISTENING: a soft green halo that swells with the owner's voice (the recogniser's level, smoothed — never trembling)
 *    and one slow ring breathing outwards; dimmer and still while the microphone is getting ready ([armed] false), so he
 *    can see the moment it really hears;
 *  - THINKING: a short gold arc turning slowly around the button (the hoopoe's crest gold);
 *  - SPEAKING: two green rings rising gently out of the button, as sound;
 *  - IDLE: nothing at all.
 * One small view, a few circles a frame, drawn only while something shows and it is on screen; one ValueAnimator (the
 * phone's own frame clock) runs only then. With the phone's animations off ([Motion.enabled]: "Remove animations" sets the
 * animator scale to 0) each look is drawn still — the halo, the ring or the arc in place — and nothing moves.
 * Colours are the app's (values and values-night: hudhud_voice_listen / _think / _speak), so night mode has its own.
 */
class HudhudVoiceRing @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var phase = HudhudVoiceMode.Phase.IDLE
    private var armed = false
    private var level = 0f
    private var shownLevel = 0f
    private var t = 0f
    private var moving = false
    private var animator: ValueAnimator? = null

    private val listen = ContextCompat.getColor(context, R.color.hudhud_voice_listen)
    private val think = ContextCompat.getColor(context, R.color.hudhud_voice_think)
    private val speak = ContextCompat.getColor(context, R.color.hudhud_voice_speak)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcBox = RectF()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        // A halo is no touch target: taps go to the button over it.
        isClickable = false
        isFocusable = false
    }

    /** What to show; [armed]: the microphone is really open (else getting ready). Cheap to call on every change. */
    fun show(p: HudhudVoiceMode.Phase, armed: Boolean) {
        val changed = p != phase || armed != this.armed
        phase = p
        this.armed = armed
        if (p != HudhudVoiceMode.Phase.LISTENING) level = 0f
        if (changed) {
            syncMotion()
            invalidate()
        }
    }

    /** The owner's voice, 0 to 1 (the recogniser's level); smoothed in [onDraw], drawn only while listening. */
    fun setLevel(value: Float) {
        level = value.coerceIn(0f, 1f)
        // Still (animations off), the halo follows the voice in steps the owner can see; moving, the next frame takes it.
        if (!moving && phase == HudhudVoiceMode.Phase.LISTENING) invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncMotion()
    }

    override fun onDetachedFromWindow() {
        stopMotion()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncMotion()
    }

    /**
     * The window itself hidden or shown (review, 8 Dec 2026): the app sent to the background hides the window without any view's
     * own visibility changing, and the frame clock kept ticking there.
     */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        syncMotion()
    }

    /** The frame clock runs only while something shows, the view and its window are on screen and the phone lets things move. */
    private fun syncMotion() {
        val want = phase != HudhudVoiceMode.Phase.IDLE && isAttachedToWindow && isShown && windowVisibility == VISIBLE &&
            Motion.enabled(context)
        if (want == moving) return
        if (want) {
            moving = true
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = CYCLE_MS
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    t = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else stopMotion()
    }

    private fun stopMotion() {
        moving = false
        animator?.cancel()
        animator = null
        t = 0f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (phase == HudhudVoiceMode.Phase.IDLE) return
        val cx = width / 2f
        val cy = height / 2f
        val outer = minOf(cx, cy)
        val button = outer * BUTTON_SHARE
        val room = outer - button
        val d = resources.displayMetrics.density
        when (phase) {
            HudhudVoiceMode.Phase.LISTENING -> {
                // The voice, smoothed: rises quickly, falls slowly (no tremble with every sound).
                shownLevel += (level - shownLevel) * (if (level > shownLevel) RISE else FALL)
                val reach = if (armed) shownLevel else 0f
                fill.color = withAlpha(listen, if (armed) 0.22f + 0.18f * reach else 0.12f)
                canvas.drawCircle(cx, cy, button + room * (0.35f + 0.65f * reach), fill)
                if (armed) {
                    // One slow ring breathing outwards (still: drawn at half its way).
                    val k = if (moving) t else 0.5f
                    stroke.strokeWidth = 1.5f * d
                    stroke.color = withAlpha(listen, 0.55f * (1f - k))
                    canvas.drawCircle(cx, cy, button + room * k, stroke)
                }
            }
            HudhudVoiceMode.Phase.THINKING -> {
                stroke.strokeWidth = 2.5f * d
                stroke.color = withAlpha(think, 0.25f)
                val r = button + room * 0.45f
                canvas.drawCircle(cx, cy, r, stroke)
                stroke.color = think
                arcBox.set(cx - r, cy - r, cx + r, cy + r)
                canvas.drawArc(arcBox, 360f * t - 90f, ARC_DEG, false, stroke)
            }
            HudhudVoiceMode.Phase.SPEAKING -> {
                stroke.strokeWidth = 1.5f * d
                for (i in 0 until WAVES) {
                    val k = if (moving) (t + i.toFloat() / WAVES) % 1f else (i + 1f) / (WAVES + 1f)
                    stroke.color = withAlpha(speak, 0.6f * (1f - k))
                    canvas.drawCircle(cx, cy, button + room * k, stroke)
                }
            }
            HudhudVoiceMode.Phase.IDLE -> Unit
        }
    }

    private fun withAlpha(color: Int, a: Float): Int = (color and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

    private companion object {
        /** One breath of the rings and one turn of the arc: calm, not busy. */
        const val CYCLE_MS = 1600L
        /** The round button's share of the halo's radius: 56 dp in 96 (52 in 72 until 22 Dec 2026: ten dp of halo did not tell listening from rest). */
        const val BUTTON_SHARE = 56f / 96f
        const val ARC_DEG = 70f
        const val WAVES = 2
        const val RISE = 0.35f
        const val FALL = 0.08f
    }
}
