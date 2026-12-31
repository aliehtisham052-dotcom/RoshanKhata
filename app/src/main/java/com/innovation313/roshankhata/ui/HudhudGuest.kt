package com.innovation313.roshankhata.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.doOnNextLayout
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.data.HudhudMoments
import com.innovation313.roshankhata.data.HudhudMoments.Place

/**
 * Hudhud on a screen that is not his own (31 Dec 2026, the owner's plan): small, in room of his own, so he never covers a name, an amount, a
 * button or a box. Where he comes and how often is [HudhudMoments]'s; this stands him there, lets him do the place's act, and takes him away:
 * after [HudhudMoments.GUEST_MS] where he is a guest, at once on a tap on him or when the screen is left. One of him on a screen at a time.
 *
 * Only he takes a tap, never the room around him. A screen reader passes him by and reads the line beside him. With the phone's animations
 * off he is a still picture. What the owner chose is read from the "hudhud" file, which the app's start has already read in the background.
 */
object HudhudGuest {

    /** His side in a place of his own, and beside a title or a tick. */
    const val SIDE_DP = 96
    const val SMALL_DP = 84

    /** A window lower than this (a phone on its side) has no room for him above a list's first words. */
    private const val LOW_DP = 480
    private const val LIT_MS = 1_600L
    private const val COME_MS = 220L
    private const val GO_MS = 200L

    /** One coming of his: [end] takes him away. */
    class Visit internal constructor(
        internal val place: Place,
        private val activity: ComponentActivity,
        private val view: View,
        /** He stands in a page that closes up behind him, rather than in room that is kept. */
        private val folds: Boolean,
        private val after: () -> Unit
    ) {
        internal var over = false
            private set
        /** The owner tapped him away. */
        internal var sentAway = false
            private set

        private val leave = Runnable { end(softly = true) }

        private val life = object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { if (!stands(place)) end() }
            override fun onDestroy(owner: LifecycleOwner) = end()
        }

        /** His window is closed (a dialog's button): there is nothing left to take away. */
        private val window = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) { if (!over) close() }
        }

        internal fun begin() {
            activity.lifecycle.addObserver(life)
            view.addOnAttachStateChangeListener(window)
            if (!place.stays) view.postDelayed(leave, HudhudMoments.GUEST_MS)
        }

        internal fun tapped() { sentAway = true; end() }

        /** He goes: at once, or [softly] when his time is up. */
        fun end(softly: Boolean = false) {
            if (over) return
            close()
            if (!softly || !view.isShown || !Motion.enabled(activity)) { take(); return }
            view.animate().cancel()
            view.animate().alpha(0f).setDuration(GO_MS).withEndAction { if (folds) fold() else take() }.start()
        }

        private fun close() {
            over = true
            view.removeCallbacks(leave)
            view.removeOnAttachStateChangeListener(window)
            activity.lifecycle.removeObserver(life)
            after()
        }

        private fun take() { (view.parent as? ViewGroup)?.removeView(view) }

        /** The page closes up gently, so nothing under a finger jumps. */
        private fun fold() {
            val room = view.layoutParams
            ValueAnimator.ofInt(view.height, 0).apply {
                duration = GO_MS
                addUpdateListener { room.height = it.animatedValue as Int; view.layoutParams = room }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) = take()
                })
                start()
            }
        }
    }

    /** He is part of the screen here: still there when the owner comes back to it. */
    private fun stands(place: Place): Boolean = place == Place.EMPTY || place == Place.HELP

    /** Whether he comes to [place] now, by [HudhudMoments]' rule and the owner's own choice. */
    fun comes(activity: Activity, place: Place): Boolean = HudhudMoments.comes(
        place, on = true, less = HudhudPrefs.less(activity),
        today = DayMath.dayNumber(System.currentTimeMillis()), last = HudhudPrefs.guestDay(activity, place)
    )

    /**
     * Stands him in [room] at [at] (-1: last), laid out by [params], with [line] (a string, or 0) beside him. Null when he does not come: not
     * his day, his sheet is open, the screen is not on show, he is here already, or he was tapped away from this very place.
     * [onTap]: done after a tap on him has sent him away. [after]: he is gone, however he went.
     */
    fun stand(
        activity: Activity, room: ViewGroup, place: Place, params: ViewGroup.LayoutParams,
        at: Int = -1, line: Int = 0, onTap: () -> Unit = {}, after: () -> Unit = {}
    ): Visit? {
        if (activity !is ComponentActivity || activity.isFinishing || activity.isDestroyed) return null
        val page = activity.findViewById<View>(android.R.id.content) ?: return null
        val before = page.getTag(R.id.hudhud_guest) as? Visit
        if (before != null && (!before.over || (before.sentAway && before.place == place && stands(place)))) return null
        if (!stands(place) && (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || HudhudSheet.isOpen())) return null
        if (!comes(activity, place)) return null

        val bird = HudhudPuppetView(activity)
        // He looks the way the screen is read, as his face on Home does.
        if (activity.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) bird.scaleX = -1f
        val view = if (line == 0) bird else beside(activity, bird, line)
        val visit = Visit(place, activity, view, folds = line != 0, after = after)
        bird.setOnClickListener { visit.tapped(); onTap() }
        page.setTag(R.id.hudhud_guest, visit)
        room.addView(view, at, params)
        visit.begin()
        if (place.daily) HudhudPrefs.setGuestDay(activity, place, DayMath.dayNumber(System.currentTimeMillis()))
        if (Motion.enabled(activity)) {
            view.alpha = 0f
            view.animate().alpha(1f).setDuration(COME_MS).start()
        }
        // Once he is on the screen: an act asked of him before that is only its last picture.
        bird.post { if (!visit.over) bird.play(place.act) }
        return visit
    }

    /** Him and his one line, side by side from the reading start. */
    private fun beside(activity: Activity, bird: View, line: Int): View {
        val d = activity.resources.displayMetrics.density
        val side = (SIDE_DP * d).toInt()
        return LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(bird, LinearLayout.LayoutParams(side, side))
            addView(TextView(activity).apply {
                setText(line)
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(activity, R.color.ink))
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = (8 * d).toInt() })
            TextFit.relax(this)
        }
    }

    /**
     * A list with nothing in it yet: he stands in [icon]'s place above the list's own words and button, and goes when [empty] is no longer so.
     * Not on a low window, where the words and the button need the room.
     */
    fun empty(activity: Activity, box: LinearLayout, icon: View, empty: Boolean) {
        if (!empty) {
            (activity.findViewById<View>(android.R.id.content)?.getTag(R.id.hudhud_guest) as? Visit)?.takeIf { it.place == Place.EMPTY }?.end()
            return
        }
        if (activity.resources.configuration.screenHeightDp < LOW_DP) return
        val side = (SIDE_DP * activity.resources.displayMetrics.density).toInt()
        stand(activity, box, Place.EMPTY, LinearLayout.LayoutParams(side, side), at = box.indexOfChild(icon)) { icon.visibility = View.VISIBLE } ?: return
        icon.visibility = View.GONE
    }

    /** The help screen: he sits above the questions and says nothing. */
    fun help(activity: Activity, page: LinearLayout) {
        if (activity.resources.configuration.screenHeightDp < LOW_DP) return
        val side = (SIDE_DP * activity.resources.displayMetrics.density).toInt()
        stand(activity, page, Place.HELP, LinearLayout.LayoutParams(side, side).apply { gravity = Gravity.CENTER_HORIZONTAL }, at = 0)
    }

    /** A dialog's title with him at its end, nodding; null when he does not come, and the dialog keeps its plain title. */
    fun heading(activity: Activity, words: Int): View? {
        val d = activity.resources.displayMetrics.density
        val side = (SMALL_DP * d).toInt()
        val slot = FrameLayout(activity)
        stand(activity, slot, Place.BACKUP, FrameLayout.LayoutParams(side, side)) ?: return null
        return LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative((24 * d).toInt(), (12 * d).toInt(), (16 * d).toInt(), 0)
            addView(TextView(activity).apply {
                setText(words)
                textSize = 20f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(activity, R.color.ink))
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                ViewCompat.setAccessibilityHeading(this, true)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(slot, LinearLayout.LayoutParams(side, side))
            TextFit.relax(this)
        }
    }

    /**
     * Shows where somebody is: the row at [position] comes to the top of [rv] and is lit for a moment, room opens over it, and he lands on its
     * top edge. The room is his own, so no other row is under him. He goes with the first touch of the list; [after] tells it.
     */
    fun guide(activity: Activity, rv: RecyclerView, position: Int, after: () -> Unit = {}): Visit? {
        val page = activity.findViewById<View>(android.R.id.content) as? FrameLayout ?: return null
        val rows = rv.layoutManager as? LinearLayoutManager ?: return null
        val side = (SIDE_DP * activity.resources.displayMetrics.density).toInt()
        val gap = Gap(position)
        var touch: RecyclerView.OnItemTouchListener? = null
        val visit = stand(
            activity, page, Place.GUIDE, FrameLayout.LayoutParams(side, side, Gravity.TOP or Gravity.START)
        ) { touch?.let { rv.removeOnItemTouchListener(it) }; gap.close(rv); after() }
        if (visit != null) {
            gap.px = side
            rv.addItemDecoration(gap)
            touch = object : RecyclerView.SimpleOnItemTouchListener() {
                override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                    // Never in the middle of the list's own handing out of the touch.
                    if (e.actionMasked == MotionEvent.ACTION_DOWN) rv.post { visit.end() }
                    return false
                }
            }.also { rv.addOnItemTouchListener(it) }
        }
        rows.scrollToPositionWithOffset(position, 0)
        // Not seen until his place is known.
        val bird = if (visit == null) null else page.getChildAt(page.childCount - 1) as? HudhudPuppetView
        bird?.visibility = View.INVISIBLE
        rv.doOnNextLayout {
            rv.post {
                val row = rv.findViewHolderForAdapterPosition(position)?.itemView
                if (row == null) { visit?.end(); return@post }
                light(row)
                if (bird == null || visit == null || visit.over) return@post
                val r = IntArray(2).also { row.getLocationInWindow(it) }
                val p = IntArray(2).also { page.getLocationInWindow(it) }
                val rtl = row.layoutDirection == View.LAYOUT_DIRECTION_RTL
                bird.layoutParams = FrameLayout.LayoutParams(side, side, Gravity.TOP or Gravity.START).apply {
                    marginStart = (if (rtl) p[0] + page.width - r[0] - row.width else r[0] - p[0]) - page.paddingStart
                    topMargin = r[1] - p[1] - page.paddingTop - (side * HudhudFeet.GROUND / HudhudFeet.DRAWING).toInt()
                }
                bird.visibility = View.VISIBLE
                bird.play(Place.GUIDE.act)
                if (Motion.enabled(activity)) {
                    bird.translationY = -side / 4f
                    bird.animate().translationY(0f).setDuration(COME_MS).start()
                }
            }
        }
        rv.requestLayout()
        return visit
    }

    /** The room over the row he stands on. */
    private class Gap(private val position: Int) : RecyclerView.ItemDecoration() {
        var px = 0

        override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            outRect.set(0, if (parent.getChildAdapterPosition(view) == position) px else 0, 0, 0)
        }

        /** It closes gently, so the row under a finger does not jump. */
        fun close(rv: RecyclerView) {
            if (!rv.isAttachedToWindow || !Motion.enabled(rv.context)) { rv.post { rv.removeItemDecoration(this) }; return }
            ValueAnimator.ofInt(px, 0).apply {
                duration = GO_MS
                addUpdateListener { px = it.animatedValue as Int; if (!rv.isComputingLayout) rv.invalidateItemDecorations() }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) { rv.post { rv.removeItemDecoration(this@Gap) } }
                })
                start()
            }
        }
    }

    /** [row] outlined in the app's green for [LIT_MS]; its own look is not touched. */
    private fun light(row: View) {
        val d = row.resources.displayMetrics.density
        val edge = GradientDrawable().apply {
            cornerRadius = 14 * d
            setStroke((2 * d).toInt().coerceAtLeast(1), ContextCompat.getColor(row.context, R.color.brand_green))
            setBounds(0, 0, row.width, row.height)
        }
        row.overlay.add(edge)
        row.postDelayed({ row.overlay.remove(edge) }, LIT_MS)
    }
}
