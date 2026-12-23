package com.innovation313.roshankhata.ui

import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView

/**
 * A picture that fits its room and can be enlarged: two fingers, or a double tap, which also puts it back (RK-172, 23 Dec
 * 2026: a photo and a paper's small print could not be looked at closely). One tap is still a click.
 */
class ZoomImageView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : AppCompatImageView(context, attrs) {

    private val shown = Matrix()
    private var zoom = 1f
    private var edgeX = 0f
    private var edgeY = 0f

    init { scaleType = ScaleType.MATRIX }

    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { zoomTo(ZoomMath.zoom(zoom, d.scaleFactor), d.focusX, d.focusY); return true }
    })
    private val taps = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapConfirmed(e: MotionEvent) = performClick()
        override fun onDoubleTap(e: MotionEvent): Boolean { zoomTo(if (zoom > 1f) 1f else ZoomMath.STEP, e.x, e.y); return true }
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean { edgeX -= dx; edgeY -= dy; lay(); return true }
    })

    override fun setImageDrawable(drawable: Drawable?) { super.setImageDrawable(drawable); reset() }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { super.onSizeChanged(w, h, oldw, oldh); reset() }

    @android.annotation.SuppressLint("ClickableViewAccessibility") // performClick is called for a single tap, above.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        pinch.onTouchEvent(event)
        if (!pinch.isInProgress) taps.onTouchEvent(event)
        return true
    }

    /** The size at which the whole picture is seen. */
    private fun fit(): Float {
        val d = drawable ?: return 0f
        if (d.intrinsicWidth <= 0 || d.intrinsicHeight <= 0 || width <= 0 || height <= 0) return 0f
        return minOf(width.toFloat() / d.intrinsicWidth, height.toFloat() / d.intrinsicHeight)
    }

    private fun zoomTo(next: Float, x: Float, y: Float) {
        val factor = next / zoom
        edgeX = ZoomMath.round(edgeX, x, factor)
        edgeY = ZoomMath.round(edgeY, y, factor)
        zoom = next
        lay()
    }

    // Asked by the superclass's constructor too, before the fields above are there.
    @Suppress("SENSELESS_COMPARISON")
    private fun reset() { if (shown == null) return; zoom = 1f; edgeX = 0f; edgeY = 0f; lay() }

    private fun lay() {
        val d = drawable ?: return
        val s = fit() * zoom
        if (s <= 0f) return
        edgeX = ZoomMath.edge(edgeX, d.intrinsicWidth * s, width.toFloat())
        edgeY = ZoomMath.edge(edgeY, d.intrinsicHeight * s, height.toFloat())
        shown.setScale(s, s)
        shown.postTranslate(edgeX, edgeY)
        imageMatrix = shown
    }
}
