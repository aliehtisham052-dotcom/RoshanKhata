package com.innovation313.roshankhata.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import com.innovation313.roshankhata.data.HudhudFlight

/**
 * Hudhud out of his place (25 Dec 2026, the owner): the same bird, with the same clock ([puppet]), drawn over the whole window while he takes
 * a lap ([HudhudFlight]). It never holds the screen up: a finger goes through to what is under it, and only brings him home.
 */
@SuppressLint("ViewConstructor")
internal class HudhudFlightView private constructor(
    context: Context,
    private val puppet: HudhudPuppetView,
    /** Told when he leaves his place and when he is back: the shadow at his feet goes and comes with him. */
    private val away: (Boolean) -> Unit
) : View(context) {

    private var spot = HudhudFlight.Spot(0f, 0f, 0f)
    private val clock = ValueAnimator.ofFloat(0f, 1f).apply { interpolator = LinearInterpolator() }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** Once home, he stays home: a flight ended before it began never begins. */
    private var over = false

    /** The way he faces: his drawing faces right. */
    private var mirrored = false

    private fun begin() {
        if (over) return
        clock.duration = HudhudFlight.LOOP_MS * 2
        clock.addUpdateListener {
            // his own time: his wings, his legs and his way are one (BC-3950)
            val t = puppet.flight
            if (t < 0f) { end(); return@addUpdateListener }
            val here = IntArray(2).also { getLocationInWindow(it) }
            val home = IntArray(2).also { puppet.getLocationInWindow(it) }
            val side = minOf(puppet.width, puppet.height).toFloat()
            // the puppet's own box may be wider than the bird: his square stands in the middle of it
            val x = home[0] - here[0] + (puppet.width - side) / 2f
            val y = home[1] - here[1] + (puppet.height - side) / 2f
            spot = HudhudFlight.lap(t, x, y, side, width.toFloat(), height.toFloat())
            // as he lands he faces the way he stands
            if (t > 0.93f) mirrored = false else if (spot.heading != 0) mirrored = spot.heading < 0
            invalidate()
        }
        clock.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) { end() }
        })
        puppet.alpha = 0f
        away(true)
        clock.start()
    }

    /** How long he is still in the air, in milliseconds; 0 when he is home. */
    fun left(): Long = if (over) 0L else (HudhudFlight.LOOP_MS - (if (clock.isStarted) clock.currentPlayTime else 0L)).coerceAtLeast(1L)

    /** Home at once: the flight is over, or something else wants him or the screen. */
    fun end() {
        puppet.alpha = 1f
        away(false)
        if (over) return
        over = true
        val parent = parent as? ViewGroup ?: return
        clock.cancel()
        // not while the window is in the middle of handing out this very finger or frame
        post { parent.removeView(this) }
        visibility = GONE
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = minOf(puppet.width, puppet.height).toFloat()
        if (side <= 0f || over || !clock.isStarted) return
        canvas.save()
        canvas.translate(spot.x, spot.y)
        canvas.rotate(spot.turn, side / 2f, side / 2f)
        canvas.scale(spot.scale, spot.scale, side / 2f, side / 2f)
        if (mirrored) canvas.scale(-1f, 1f, side / 2f, side / 2f)
        puppet.drawBird(canvas, side)
        canvas.restore()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) end()
        return false
    }

    override fun onDetachedFromWindow() {
        puppet.alpha = 1f
        away(false)
        if (clock.isRunning) clock.cancel()
        super.onDetachedFromWindow()
    }

    companion object {
        /** Starts a lap over [window]; null when the phone's animations are off or he is not on the screen yet, and then he stays. */
        fun start(window: ViewGroup, puppet: HudhudPuppetView, away: (Boolean) -> Unit): HudhudFlightView? {
            if (!Motion.enabled(puppet.context) || puppet.width == 0 || !puppet.isShown) return null
            val v = HudhudFlightView(puppet.context, puppet, away)
            window.addView(v, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            // it has no size until the window has laid it out
            v.post { if (v.parent != null) v.begin() }
            return v
        }
    }
}
