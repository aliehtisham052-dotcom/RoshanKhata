package com.innovation313.roshankhata.ui

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudFigure
import com.innovation313.roshankhata.data.HudhudGait
import com.innovation313.roshankhata.data.HudhudPack
import java.lang.ref.SoftReference
import java.util.concurrent.Executors

/**
 * Hudhud himself (the owner, 23 Dec 2026: he must react when he is asked, and his act must belong to what was asked; 24 Dec: his own whole pictures, no
 * wing laid on from outside; 31 Dec: as in the film he approved). What he does is [HudhudActing]'s, where it is drawn is [HudhudFigure]'s; this only reads his pieces,
 * keeps the clock and draws. Until he can stand, his pieces read off the main thread, the place is empty for a moment; what he was asked to do meanwhile is done then.
 *
 * The clock runs only while something moves and he can be seen: not with the sheet hidden, not between two breaths, not after a minute of
 * rest, and never with the phone's animations off or its battery saver on ([Motion.enabled]); then he stands still, looking what he means.
 */
class HudhudPuppetView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    /** How far his own voice (or his call) opens his beak at a moment (uptime), 0 to 1. */
    var beak: ((Long) -> Float)? = null
    /** Told how high he is in a hop, in this view's own px: his shadow grows smaller. */
    var onRise: ((Float) -> Unit)? = null
    /** Told of every new pose, before it is drawn: his shadow is his own shape (31 Dec 2026). */
    var onPose: (() -> Unit)? = null

    /** What he is doing on the screen, and what the question is about once it is known; the look may come a moment after it. */
    private var now = HudhudActing.Doing.REST
    private var about = HudhudActing.Thought.ANY

    private val acting = HudhudActing(SystemClock.uptimeMillis().toInt() or 1)
    private var figure: HudhudFigure? = null
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private var shelf: HudhudPieces.Shelf? = null
    private var waiting: HudhudActing.Act? = null
    private var lastRise = 0f
    /** A phone with little memory (Android's own word for it) draws half the frames: its main thread has the answer to show as well. */
    private val least = if ((context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true) LEAST_LOW_MS else LEAST_MS

    internal val pose: HudhudFigure.Pose get() = acting.pose
    /** Whether his clock runs or is set to run. */
    @androidx.annotation.VisibleForTesting internal val alive: Boolean get() = ticking || asleep
    /** His flight's own time ([HudhudActing.flight]). */
    internal val flight: Float get() = acting.flight
    internal val drawn: Boolean get() = shelf?.stands == true

    /** What he is going through now. */
    @androidx.annotation.VisibleForTesting internal val going: String get() = acting.track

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
        // the pieces of a movement that is still being read are waited for, as he stands
        acting.ready = { track -> shelf?.let { HudhudPieces.want(context, it, track) { came() } } == true }
    }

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
        onPose?.invoke()
        val rise = acting.pose.rise
        if (rise == lastRise) return
        lastRise = rise
        onRise?.invoke(rise * minOf(width, height) / HudhudFigure.SIDE)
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
        @Suppress("SENSELESS_COMPARISON") if (choreographer == null || paint == null) return
        if (isAttachedToWindow && isShown && windowVisibility == VISIBLE) tick() else halt()
    }

    // -------------------------------------------------------------------------------------------- the drawing

    private fun fetch() {
        if (shelf != null) return
        val set = HudhudPieces.shelf()
        shelf = set
        if (set.stands) { came(); return }
        HudhudPieces.open(context, set) { came() }
    }

    /** More of his pieces are there. */
    private fun came() {
        if (!drawn) return
        if (acting.pack == null) { val pack = shelf?.pack; acting.pack = pack; figure = pack?.let { HudhudFigure(it) } }
        val act = waiting
        waiting = null
        if (act != null) play(act) else if (moves()) tick() else { acting.settle(); told(); invalidate() }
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
        canvas.scale(side / HudhudFigure.SIDE, side / HudhudFigure.SIDE)
        val step = walking?.let { shelf?.walk?.get(it.picture) } ?: if (walking != null) lastStep else null
        // on a walk he is one whole picture, and nothing else of him is drawn
        if (step != null) { lastStep = step; paint.alpha = 255; canvas.drawBitmap(step.picture, null, step.at, paint) } else figure?.let { drawFigure(canvas, it) }
        canvas.restore()
    }

    private fun drawFigure(canvas: Canvas, him: HudhudFigure) {
        val all = shelf?.all ?: return
        him.lay(acting.pose)
        for (i in 0 until him.count) {
            val part = him[i]
            val picture = all[part.name] ?: continue
            paint.alpha = (part.alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
            canvas.drawBitmapMesh(picture, HudhudFigure.COLS, HudhudFigure.ROWS, part.corners, 0, null, 0, paint)
        }
    }

    // -------------------------------------------------------------------------------------------- the walk

    /** A whole picture of him on the walk, and its place in his 512 units. */
    internal class Step(val picture: Bitmap, val at: RectF)
    private var lastStep: Step? = null

    /** Him on a walk, or null: he is himself again. */
    var walking: HudhudGait.Pose? = null
        set(v) {
            if (field == null && v == null) return
            field = v
            if (v == null) { lastStep = null; shelf?.walk?.clear() }
            onPose?.invoke()
            invalidate()
        }

    /** The way over [units] of his 512, or null: he cannot walk yet. Its first pictures are read at once. */
    fun way(units: Float): HudhudGait.Way? {
        val set = shelf ?: return null
        val pack = set.pack ?: return null
        return HudhudGait.way(pack, units).also { HudhudPieces.walk(context, set, HudhudGait.soon(it, 0f)) { invalidate() } }
    }

    /** Whether the picture he needs at [ms] of [way] is there; the next ones are read meanwhile. */
    fun walks(way: HudhudGait.Way, ms: Float): Boolean {
        val set = shelf ?: return false
        val soon = HudhudGait.soon(way, ms)
        HudhudPieces.walk(context, set, soon) { invalidate() }
        return set.walk[soon[0]] != null || lastStep != null
    }

    private companion object {
        const val FIRST_MS = 16f
        const val LEAST_MS = 14f
        const val LEAST_LOW_MS = 30f
        const val LONGEST_SLEEP_MS = 90_000L
    }
}

/**
 * His pieces, read off the main thread from his one pack; let go by the system when memory is short and no one shows him. Only the pieces he stands
 * with and those of his last few movements are kept: all of them at once would be some 60 MB, one movement is 2 to 10.
 */
internal object HudhudPieces {
    class Shelf {
        /** In the order they were last used, the oldest first. */
        val all = object : LinkedHashMap<String, Bitmap>(64, 0.75f, true) {}
        val walk = HashMap<String, HudhudPuppetView.Step>()
        @Volatile var pack: HudhudPack? = null
        internal val needs = HashMap<String, Set<String>>()
        internal val asked = HashSet<String>()
        var stands = false
        internal var opening = false
        internal val waiting = ArrayList<() -> Unit>()
    }

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "hudhud-looks").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    private var kept: SoftReference<Shelf>? = null

    /** The one shelf of them, on the main thread. */
    fun shelf(): Shelf = kept?.get() ?: Shelf().also { kept = SoftReference(it) }

    // A phone with little memory (Android's own word for it) has them at half the size: a quarter of the memory.
    private fun low(context: Context) = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true

    /** Reads his pack and the pieces he stands with; [then] on the main thread when he can stand. */
    fun open(context: Context, into: Shelf, then: () -> Unit) {
        into.waiting += then
        if (into.opening) return
        into.opening = true
        val assets = context.applicationContext.assets
        val low = low(context)
        worker.execute {
            // Out of memory is an Error: his place stays empty, and the screen goes on without him.
            val got = try {
                val pack = into.pack ?: assets.open(HudhudPack.FILE).use { HudhudPack.read(it) }.also { into.pack = it }
                HudhudFigure.FIRST.filter { pack.piece(it) != null }.associateWith { read(pack, it, low) }
            } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
            main.post {
                into.opening = false
                val whole = got != null && got.values.all { it != null }
                if (whole) { got?.forEach { (n, b) -> if (b != null) into.all[n] = b }; into.stands = true }
                val told = into.waiting.toList(); into.waiting.clear()
                if (whole) told.forEach { it() }
            }
        }
    }

    /** Whether every piece of the movement [track] is there; if not they are read, and [then] is told on the main thread. */
    fun want(context: Context, from: Shelf, track: String, then: () -> Unit): Boolean {
        if (!from.stands) return false
        val names = from.needs[track]
        if (names != null && names.all { from.all[it] != null }) return true
        if (!from.asked.add(track)) return false
        val pack = from.pack ?: return false
        val low = low(context)
        val have = from.all.keys.toSet()
        worker.execute {
            val need = names ?: HudhudFigure.needs(pack, track)
            val got = HashMap<String, Bitmap>()
            val whole = try {
                need.all { n -> n in have || read(pack, n, low)?.let { got[n] = it } != null }
            } catch (e: Exception) { false } catch (e: OutOfMemoryError) { false }
            main.post {
                from.needs[track] = need
                from.asked -= track
                if (whole) { from.all += got; trim(from, need); then() }
            }
        }
        return false
    }

    /** The oldest go first; never one he stands with, nor one of the movement just read. */
    private fun trim(from: Shelf, keep: Set<String>) {
        var size = from.all.values.sumOf { it.allocationByteCount.toLong() }
        val each = from.all.entries.iterator()
        while (size > MOST_BYTES && each.hasNext()) {
            val e = each.next()
            if (e.key in keep || e.key in HudhudFigure.FIRST) continue
            size -= e.value.allocationByteCount
            each.remove()
        }
    }

    /** Reads the walk's pictures [soon] needed, and lets go of the others. */
    fun walk(context: Context, into: Shelf, soon: List<String>, then: () -> Unit) {
        val pack = into.pack ?: return
        if (into.walk.size > MOST_STEPS) into.walk.keys.retainAll(soon.toSet())
        val low = low(context)
        for (n in soon) {
            if (into.walk[n] != null || !into.asked.add(n)) continue
            worker.execute {
                val got = try { read(pack, n, low) } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
                val p = pack.piece(n)
                main.post {
                    into.asked -= n
                    if (got != null && p != null) { into.walk[n] = HudhudPuppetView.Step(got, RectF(p.x, p.y, p.x + p.w, p.y + p.h)); then() }
                }
            }
        }
    }

    @androidx.annotation.WorkerThread
    internal fun read(pack: HudhudPack, name: String, small: Boolean = false): Bitmap? {
        val p = pack.piece(name) ?: return null
        val b = pack.picture(p)
        return BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inScaled = false; if (small) inSampleSize = 2 })?.also { it.prepareToDraw() }
    }

    private const val MOST_BYTES = 24_000_000L
    private const val MOST_STEPS = 16
}
