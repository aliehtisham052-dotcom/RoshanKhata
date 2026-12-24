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
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudRig
import java.lang.ref.SoftReference
import java.util.concurrent.Executors

/**
 * Hudhud himself (wp33, 23 Dec 2026; the owner: he must react when he is asked, and his act must belong to what was asked). One picture of his parts, cut
 * from his own drawings, drawn as small meshes: what he does is [HudhudActing]'s, where each part is [HudhudRig]'s, and this only keeps the clock and
 * draws. Until the picture is read, off the main thread, the place is empty for a moment; what he was asked to do meanwhile is done then.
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
    private val parts = HudhudRig.Part.entries
    private val corners = Array(parts.size) { FloatArray(parts[it].corners * 2) }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private var pictures: Array<Bitmap>? = null
    private var asked = false
    private var waiting: HudhudActing.Act? = null
    private var lastRise = 0f
    /** A phone with little memory (Android's own word for it) draws half the frames: its main thread has the answer to show as well. */
    private val least = if ((context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true) LEAST_LOW_MS else LEAST_MS

    @androidx.annotation.VisibleForTesting internal val pose: HudhudActing.Pose get() = acting.pose
    /** Whether his clock runs or is set to run. */
    @androidx.annotation.VisibleForTesting internal val alive: Boolean get() = ticking || asleep
    @androidx.annotation.VisibleForTesting internal val drawn: Boolean get() = pictures != null

    private val choreographer = Choreographer.getInstance()
    private var ticking = false
    private var asleep = false
    /** The frame before, in nanoseconds; 0 when the clock starts again. */
    private var before = 0L
    private var sleptAt = 0L
    private val frame = Choreographer.FrameCallback { now -> ticking = false; onFrame(now) }
    private val wake = Runnable { asleep = false; catchUp(); tick() }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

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
        if (pictures == null) { waiting = act; return }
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
    private fun moves(): Boolean = pictures != null && isAttachedToWindow && isShown && windowVisibility == VISIBLE && Motion.enabled(context)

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
        if (pictures != null || asked) return
        asked = true
        HudhudParts.get(context) { got ->
            asked = false
            pictures = got
            if (got == null) return@get
            val act = waiting
            waiting = null
            if (act != null) play(act) else { if (!moves()) acting.settle(); invalidate(); tick() }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pics = pictures ?: return
        if (width == 0 || height == 0) return
        val side = minOf(width, height).toFloat()
        canvas.save()
        canvas.translate((width - side) / 2f, (height - side) / 2f)
        canvas.scale(side / HudhudRig.SIDE, side / HudhudRig.SIDE)
        val pose = acting.pose
        for (i in parts.indices) {
            val part = parts[i]
            val at = corners[i]
            if (!rig.corners(part, pose, at)) continue
            val alpha = rig.alpha(part, pose)
            if (alpha <= 0f) continue
            paint.alpha = (alpha * 255f + 0.5f).toInt()
            canvas.drawBitmapMesh(pics[i], part.cols, part.rows, at, 0, null, 0, paint)
        }
        canvas.restore()
    }

    private companion object {
        const val FIRST_MS = 16f
        const val LEAST_MS = 14f
        const val LEAST_LOW_MS = 30f
        const val LONGEST_SLEEP_MS = 90_000L
    }
}

/** The one picture of his parts, read once off the main thread and cut into its parts; let go by the system when memory is short. */
internal object HudhudParts {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "hudhud-parts").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var kept: SoftReference<Array<Bitmap>>? = null

    /** The parts, in [HudhudRig.Part]'s order: at once when they are kept, else a moment later on the main thread; null when the phone cannot give the memory. */
    fun get(context: Context, then: (Array<Bitmap>?) -> Unit) {
        kept?.get()?.let { then(it); return }
        val res = context.applicationContext.resources
        worker.execute {
            // Out of memory is an Error: he is not drawn then, and the sheet goes on without him.
            val got = kept?.get() ?: try { cut(res) } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
            if (got != null) kept = SoftReference(got)
            main.post { then(got) }
        }
    }

    @androidx.annotation.WorkerThread
    internal fun cut(res: android.content.res.Resources): Array<Bitmap> {
        val sheet = requireNotNull(BitmapFactory.decodeResource(res, R.drawable.hudhud_parts, BitmapFactory.Options().apply { inScaled = false }))
        // Two parts may share one place on the sheet (the lids of both eyes): one picture for both.
        val made = HashMap<Long, Bitmap>()
        val out = HudhudRig.Part.entries.map { p -> made.getOrPut(p.sx.toLong() shl 32 or p.sy.toLong()) { Bitmap.createBitmap(sheet, p.sx, p.sy, p.w, p.h) } }
        sheet.recycle()
        for (b in made.values) b.prepareToDraw()
        return out.toTypedArray()
    }
}
