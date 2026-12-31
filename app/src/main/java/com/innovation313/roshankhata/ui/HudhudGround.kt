package com.innovation313.roshankhata.ui

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudFigure
import com.innovation313.roshankhata.data.HudhudScene
import com.innovation313.roshankhata.data.HudhudVoiceMode

/**
 * Hudhud's shadow on the ground, and the clock of the light behind him (31 Dec 2026, the film the owner approved; [HudhudScene] has the
 * numbers, [HudhudSceneDrawable] draws the light on the page).
 *
 * The shadow is his own outline: he is drawn once more, [HudhudScene.SHADE] px small, made soft and laid on the ground, so it opens when his
 * wings do. The owner's word is that the screen never sticks, so it gives way by itself: at most 30 of it a second; never on a phone with
 * little memory; and where the first few take longer than [DEAR_NS] each, never again on that phone while the app runs. There a plain soft
 * oval lies under him instead, and a look's light comes, stands still and goes, with no clock in between.
 */
class HudhudGround @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    /** His stage beside this view: his shadow follows its place and size. */
    var stage: View? = null
        set(v) {
            field?.removeOnLayoutChangeListener(moved)
            field = v
            v?.addOnLayoutChangeListener(moved)
        }
    private val moved = OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }

    /** Himself, whose outline is the shadow; and the page the light is on. */
    var him: HudhudPuppetView? = null
    var page: HudhudSceneDrawable? = null
        set(v) {
            field = v
            v?.light?.loops = !weak
        }

    /** A phone with little memory (Android's own word for it). */
    private val weak = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    // -------------------------------------------------------------------------------------------- the light

    /** Told at every step of the light: what else moves with it (the bars of the voice, the gold on "Looking…"). */
    var onLight: ((HudhudScene.Light) -> Unit)? = null

    private var ticking = false
    private var before = 0L
    private val tick = Runnable { ticking = false; onTick() }

    fun show(p: HudhudVoiceMode.Phase) {
        page?.light?.show(p)
        go()
    }

    /** How loud the owner is, 0 to 1. */
    fun hear(level: Float) { page?.light?.hear(level) }

    /** The light goes on as long as it has more to show and is seen; else it stands as it would end up. */
    private fun go() {
        val on = page ?: return
        if (!seen() || !Motion.enabled(context)) { halt(); on.light.settle(); on.invalidateSelf(); onLight?.invoke(on.light); return }
        if (ticking || !on.light.moving) return
        ticking = true
        before = SystemClock.uptimeMillis()
        postOnAnimation(tick)
    }

    private fun onTick() {
        val on = page ?: return
        if (!seen()) { on.light.settle(); return }
        val now = SystemClock.uptimeMillis()
        if (now - before >= LIGHT_MS) {
            on.light.step((now - before).toFloat())
            on.invalidateSelf()
            onLight?.invoke(on.light)
            before = now
        }
        if (on.light.moving) { ticking = true; postOnAnimation(tick) }
    }

    private fun halt() { removeCallbacks(tick); ticking = false }

    private fun seen() = isAttachedToWindow && isShown && windowVisibility == VISIBLE

    override fun onAttachedToWindow() { super.onAttachedToWindow(); go() }

    override fun onDetachedFromWindow() { halt(); removeCallbacks(late); super.onDetachedFromWindow() }

    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); if (isAttachedToWindow) go() }

    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); if (isAttachedToWindow) go() }

    // -------------------------------------------------------------------------------------------- his shadow

    private val side = HudhudScene.SHADE
    private val small: Bitmap? = if (weak) null else try { Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888) } catch (e: OutOfMemoryError) { null }
    private val into = small?.let { Canvas(it) }
    private val px = IntArray(if (small == null) 0 else side * side)
    private val spare = IntArray(px.size)
    private val lies = Matrix()
    private val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val colour = HudhudScene.look(night).shadow
    private val dark = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { colorFilter = PorterDuffColorFilter(colour or 0xFF000000.toInt(), PorterDuff.Mode.SRC_IN) }
    private val plain = soft(1f, 0.55f).apply { colorFilter = PorterDuffColorFilter(colour or 0xFF000000.toInt(), PorterDuff.Mode.SRC_IN) }
    private var made = false
    private var last = 0L
    private var waits = false
    private val late = Runnable { waits = false; shade() }

    /** How high the whole of him is carried over his ground (a flight across the page), px, and which way he looks. */
    private var lift = 0f
    private var heading = 1
    /** He is not in his place (a lap about the screen): no shadow here. */
    var away = false
        set(v) { if (v != field) { field = v; invalidate() } }

    fun aloft(px: Float, heading: Int) {
        if (px == lift && heading == this.heading) return
        lift = px
        this.heading = if (heading < 0) -1 else 1
        invalidate()
    }

    /** He has a new pose: his shadow is made again, not more often than [SHADE_MS]; the last pose is never left out. */
    fun shade() {
        if (small == null || dear || !seen()) return
        val now = SystemClock.uptimeMillis()
        if (now - last < SHADE_MS) {
            if (!waits) { waits = true; postDelayed(late, SHADE_MS - (now - last)) }
            return
        }
        last = now
        val bird = him ?: return
        val canvas = into ?: return
        val from = System.nanoTime()
        small.eraseColor(Color.TRANSPARENT)
        bird.drawBird(canvas, side.toFloat())
        small.getPixels(px, 0, side, 0, 0, side, side)
        HudhudScene.shade(px, spare, side * HudhudFeet.GROUND / HudhudFeet.DRAWING)
        small.setPixels(px, 0, side, 0, 0, side, side)
        cost(System.nanoTime() - from)
        made = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = stage ?: return
        if (away || s.width == 0 || s.height == 0 || him?.drawn != true) return
        val fit = HudhudFeet.Fit(s.width.toFloat(), s.height.toFloat())
        val high = fit.px * HudhudFeet.DRAWING
        val x = s.left + s.width / 2f
        val y = s.top + fit.y(HudhudFeet.GROUND)
        val rise = (him?.pose?.rise ?: 0f) / HudhudFigure.SIDE + lift / high
        val left = HudhudScene.shadeLeft(rise)
        val picture = small
        if (picture == null || dear || !made) {
            plain.alpha = (Color.alpha(colour) * 0.8f * left).toInt()
            oval(canvas, x, y, high * 0.24f * (0.6f + 0.4f * left), high * 0.035f, plain)
            return
        }
        // One px of the small picture on the page; it lies down on the ground from his feet, leaning to the right.
        val one = high / side
        val sole = side * HudhudFeet.GROUND / HudhudFeet.DRAWING
        lies.setTranslate(-side / 2f, -sole)
        lies.postScale(one * heading, one * HudhudScene.SHADE_HIGH)
        lies.postSkew(-HudhudScene.SHADE_LEAN, 0f)
        lies.postTranslate(x + lift * HudhudScene.SHADE_HIGH, y)
        dark.alpha = (Color.alpha(colour) * left).toInt()
        canvas.drawBitmap(picture, lies, dark)
    }

    internal companion object {
        const val LIGHT_MS = 30L
        const val SHADE_MS = 32L
        /** So many are timed, and may take so long each on the average. */
        private const val TIMED = 12
        private const val DEAR_NS = 3_500_000L
        private var count = 0
        private var total = 0L
        /** His own shadow costs this phone too much: the plain one from now on. */
        internal var dear = false
            private set

        internal fun cost(ns: Long) {
            if (dear || count >= TIMED) return
            // The first ones are slow on every phone (the code is not made ready yet).
            count++
            if (count <= TIMED / 3) return
            total += ns
            if (count == TIMED && total / (TIMED - TIMED / 3) > DEAR_NS) dear = true
        }

        @androidx.annotation.VisibleForTesting internal fun forget() { count = 0; total = 0L; dear = false }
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

    /** The whole of him is carried [px] over his ground, [high] his own height: his feet are not on it. */
    fun aloft(px: Float, high: Float) { alpha = if (high <= 0f) 1f else (1f - px / (high * 0.18f)).coerceIn(0f, 1f) }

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
