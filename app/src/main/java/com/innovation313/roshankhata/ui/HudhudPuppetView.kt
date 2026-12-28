package com.innovation313.roshankhata.ui

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudGait
import com.innovation313.roshankhata.data.HudhudFace
import com.innovation313.roshankhata.data.HudhudPicture
import com.innovation313.roshankhata.data.HudhudRig
import java.lang.ref.SoftReference
import java.util.concurrent.Executors

/**
 * Hudhud himself (the owner, 23 Dec 2026: he must react when he is asked, and his act must belong to what was asked; 24 Dec: his own whole pictures, no
 * wing laid on from outside). What he does is [HudhudActing]'s, where it is drawn is [HudhudRig]'s; this only reads his pictures, keeps the clock and draws. Until the
 * first picture is read, off the main thread, the place is empty for a moment; what he was asked to do meanwhile is done then.
 *
 * The clock runs only while something moves and he can be seen: not with the sheet hidden, not between two breaths, not after a minute of
 * rest, and never with the phone's animations off or its battery saver on ([Motion.enabled]); then he stands still, looking what he means.
 */
class HudhudPuppetView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    /** How far his own voice (or his call) opens his beak at a moment (uptime), 0 to 1. */
    var beak: ((Long) -> Float)? = null
    /** Told how high he is in a hop, in this view's own px: his shadow grows smaller. */
    var onRise: ((Float) -> Unit)? = null

    /** What he is doing on the screen, and what the question is about once it is known; the look may come a moment after it. */
    private var now = HudhudActing.Doing.REST
    private var about = HudhudActing.Thought.ANY

    private val acting = HudhudActing(SystemClock.uptimeMillis().toInt() or 1)
    private val rig = HudhudRig()
    private val corners = FloatArray(HudhudRig.CORNERS * 2)
    private val face = HudhudActing.Layer()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private var looks: HudhudLooks.Set? = null
    private var turnAsked = false
    private var waiting: HudhudActing.Act? = null
    private var lastRise = 0f
    /** A phone with little memory (Android's own word for it) draws half the frames: its main thread has the answer to show as well. */
    private val least = if ((context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true) LEAST_LOW_MS else LEAST_MS

    @androidx.annotation.VisibleForTesting internal val pose: HudhudActing.Pose get() = acting.pose
    /** Whether his clock runs or is set to run. */
    @androidx.annotation.VisibleForTesting internal val alive: Boolean get() = ticking || asleep
    @androidx.annotation.VisibleForTesting internal val drawn: Boolean get() = has(HudhudPicture.STAND)

    /** Every picture of him but the turn's is read. */
    @androidx.annotation.VisibleForTesting internal val whole: Boolean get() = HudhudFace.FIRST.all { has(it) }

    private val choreographer = Choreographer.getInstance()
    private var ticking = false
    private var asleep = false
    /** The frame before, in nanoseconds; 0 when the clock starts again. */
    private var before = 0L
    private var sleptAt = 0L
    private val frame = Choreographer.FrameCallback { now -> ticking = false; onFrame(now) }
    private val wake = Runnable { asleep = false; catchUp(); tick() }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        // one that is still being read is waited for; if the phone could not read one, he goes on without it
        acting.ready = { has(it) || looks?.failed == true }
    }

    private fun has(p: HudhudPicture): Boolean = looks?.all?.get(p.ordinal) != null

    // -------------------------------------------------------------------------------------------- what the sheet tells him

    fun doing(next: HudhudActing.Doing) {
        val begins = next == HudhudActing.Doing.THINK && now != next
        now = next
        stir {
            doing(next)
            if (begins && about != HudhudActing.Thought.ANY) think(about)
        }
    }

    /** What the question in hand is about ([HudhudActing.Thought.ANY]: a new one, not known yet). */
    fun think(what: HudhudActing.Thought) {
        about = what
        if (now == HudhudActing.Doing.THINK) stir { think(what) }
    }

    /** What he does with the answer now on show. */
    fun play(act: HudhudActing.Act) {
        if (!drawn) { waiting = act; return }
        if (act == HudhudActing.Act.TAP && !turnAsked) { turnAsked = true; looks?.let { HudhudLooks.read(context, it, HudhudFace.TURN) { } } }
        stir { play(act) }
    }

    /** How loud the owner is, 0 to 1. */
    fun hear(level: Float) { acting.hear(level) }

    /** His call or his voice begins: the beak may open though nothing else moves. */
    fun speaks() { stir { } }

    // -------------------------------------------------------------------------------------------- the clock

    private inline fun stir(change: HudhudActing.() -> Unit) {
        catchUp()
        acting.change()
        if (!moves()) { acting.settle(); told(); invalidate(); return }
        tick()
    }

    /** Seen, and allowed to move. */
    private fun moves(): Boolean = drawn && isAttachedToWindow && isShown && windowVisibility == VISIBLE && Motion.enabled(context)

    private fun tick() {
        if (asleep) { removeCallbacks(wake); asleep = false }
        if (ticking || !moves()) return
        ticking = true
        choreographer.postFrameCallback(frame)
    }

    private fun onFrame(now: Long) {
        if (!moves()) { before = 0L; acting.settle(); told(); invalidate(); return }
        val ms = if (before == 0L) FIRST_MS else (now - before) / 1_000_000f
        // A screen of 90 or 120 frames a second needs no more of him than one of 60.
        if (ms < least) { ticking = true; choreographer.postFrameCallback(frame); return }
        before = now
        after(advance(ms))
    }

    /** What comes after a step: the next frame, a sleep, or nothing until he is stirred. */
    private fun after(next: Float) {
        when {
            next == 0f -> tick()
            next > 0f -> { asleep = true; before = 0L; sleptAt = SystemClock.uptimeMillis(); postDelayed(wake, next.toLong().coerceAtLeast(1L)) }
            else -> { before = 0L; sleptAt = 0L }
        }
    }

    /** One step of [ms] and a new drawing; the clock's own, and the tests'. */
    internal fun advance(ms: Float): Float {
        val open = beak?.invoke(SystemClock.uptimeMillis()) ?: 0f
        acting.say(open)
        val next = acting.step(ms)
        told()
        invalidate()
        return if (open > 0f) 0f else next
    }

    /** The time he slept through, so a breath comes when it is due. */
    private fun catchUp() {
        if (sleptAt == 0L) return
        var left = (SystemClock.uptimeMillis() - sleptAt).coerceIn(0L, LONGEST_SLEEP_MS).toFloat()
        sleptAt = 0L
        while (left > 0f) { acting.step(minOf(left, HudhudActing.MAX_STEP_MS)); left -= HudhudActing.MAX_STEP_MS }
    }

    private fun told() {
        val rise = acting.pose.rise
        if (rise == lastRise) return
        lastRise = rise
        onRise?.invoke(rise * minOf(width, height) / HudhudRig.SIDE)
    }

    private fun halt() {
        choreographer.removeFrameCallback(frame)
        removeCallbacks(wake)
        ticking = false; asleep = false; before = 0L; sleptAt = 0L
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); fetch(); tick() }

    override fun onDetachedFromWindow() { halt(); super.onDetachedFromWindow() }

    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); seen() }

    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); seen() }

    // A view asks its parent's class about visibility while it is still being made.
    private fun seen() {
        @Suppress("SENSELESS_COMPARISON") if (choreographer == null || rig == null) return
        if (isAttachedToWindow && isShown && windowVisibility == VISIBLE) tick() else halt()
    }

    // -------------------------------------------------------------------------------------------- the drawing

    private fun fetch() {
        if (looks != null) return
        val set = HudhudLooks.set()
        looks = set
        if (HudhudFace.FIRST.all { set.all[it.ordinal] != null }) { came(); return }
        HudhudLooks.read(context, set, HudhudFace.FIRST) { came() }
    }

    /** One more picture is there. */
    private fun came() {
        if (!drawn) return
        val act = waiting
        waiting = null
        if (act != null) play(act) else if (moves()) tick() else { acting.settle(); invalidate() }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!drawn || width == 0 || height == 0) return
        val side = minOf(width, height).toFloat()
        canvas.save()
        canvas.translate((width - side) / 2f, (height - side) / 2f)
        drawBird(canvas, side)
        canvas.restore()
    }

    /** Him as he is now, [side] px square, at the canvas's own corner: in his place, or in the air ([HudhudFlightView]). */
    internal fun drawBird(canvas: Canvas, side: Float) {
        if (!drawn) return
        canvas.save()
        canvas.scale(side / HudhudRig.SIDE, side / HudhudRig.SIDE)
        val step = walking
        if (step != null && walker.ready) walker.draw(canvas, step, paint)
        else {
            val pose = acting.pose
            draw(canvas, pose.under, pose)
            if (pose.changing) draw(canvas, pose.over, pose)
        }
        canvas.restore()
    }

    private val walker = HudhudWalker()

    /** Him on a walk, or null: he is himself again. Its pictures are read the first time, and until they are he hops as he stands. */
    var walking: HudhudGait.Pose? = null
        set(v) {
            if (field == null && v == null) return
            field = v
            if (v != null) walker.read(context) { invalidate() }
            invalidate()
        }

    internal val canWalk: Boolean get() = walker.ready

    /** Reads the walk's pictures before the first walk. */
    fun readyToWalk() = walker.read(context) { invalidate() }

    /** One picture of him, and on its face the shut eyes and the beak as they are now. */
    private fun draw(canvas: Canvas, layer: HudhudActing.Layer, pose: HudhudActing.Pose) {
        if (layer.alpha <= 0f) return
        val p = layer.picture
        mesh(canvas, layer, HudhudFace.speaking(p, pose.beak), p, layer.alpha, pose)
        HudhudFace.beak(p, pose.beak)?.let { mesh(canvas, layer, it, p, layer.alpha, pose) }
        if (HudhudFace.lids(p, pose.lid)) mesh(canvas, layer, HudhudFace.shut(p), p, layer.alpha * pose.lid, pose)
    }

    private fun mesh(canvas: Canvas, like: HudhudActing.Layer, what: HudhudPicture, on: HudhudPicture, alpha: Float, pose: HudhudActing.Pose) {
        val all = looks?.all ?: return
        // one that the phone could not read: as he stands, rather than not at all
        val picture = all[what.ordinal] ?: if (what == on) all[HudhudPicture.STAND.ordinal] else null
        picture ?: return
        face.picture = if (all[what.ordinal] != null) what else HudhudPicture.STAND
        face.bend = like.bend; face.dx = like.dx; face.dy = like.dy; face.mirrored = like.mirrored
        rig.corners(face, pose, corners, on)
        paint.alpha = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
        canvas.drawBitmapMesh(picture, HudhudRig.COLS, HudhudRig.ROWS, corners, 0, null, 0, paint)
    }

    private companion object {
        const val FIRST_MS = 16f
        const val LEAST_MS = 14f
        const val LEAST_LOW_MS = 30f
        const val LONGEST_SLEEP_MS = 90_000L
    }
}

/** His pictures ([HudhudPicture]), read one after the other off the main thread; let go by the system when memory is short and no one shows him. */
internal object HudhudLooks {
    class Set { val all = arrayOfNulls<Bitmap>(HudhudPicture.entries.size); var failed = false }

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "hudhud-looks").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    private var kept: SoftReference<Set>? = null

    /** The one set of them, on the main thread; what is not read yet is null in it. */
    fun set(): Set = kept?.get() ?: Set().also { kept = SoftReference(it) }

    /** Reads those of [which] that [into] has not got yet; [then] on the main thread after each one. */
    fun read(context: Context, into: Set, which: List<HudhudPicture>, then: () -> Unit) {
        val assets = context.applicationContext.assets
        // A phone with little memory (Android's own word for it) has them at half the size: a quarter of the memory.
        val low = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
        worker.execute {
            for (p in which) {
                if (into.all[p.ordinal] != null) continue
                // Out of memory is an Error: he goes on with the pictures he has, and the sheet with him.
                val got = try { read(assets, p, low) } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
                main.post { if (got != null) into.all[p.ordinal] = got else into.failed = true; then() }
                if (got == null) break
            }
        }
    }

    @androidx.annotation.WorkerThread
    internal fun read(assets: android.content.res.AssetManager, p: HudhudPicture, small: Boolean = false): Bitmap? =
        assets.open(p.file).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false; if (small) inSampleSize = 2 }) }?.also { it.prepareToDraw() }
}
