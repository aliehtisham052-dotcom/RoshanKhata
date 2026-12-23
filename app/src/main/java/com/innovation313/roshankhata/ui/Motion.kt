package com.innovation313.roshankhata.ui

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import android.view.animation.LinearInterpolator
import android.widget.TextView

/**
 * The app's few animations, in one place (2 Oct). Every one of them is
 * feedback for something that happened — never decoration — and every one
 * stands down when the phone's animation scale is 0 ("Remove animations"):
 * the end state is shown at once instead.
 */
object Motion {

    /**
     * The app-wide rule for celebrations (2 Oct): delight wears thin, so a
     * celebration plays in full only its first [times] showings, then gives
     * way to a quiet confirmation. Counts per [key], on this phone.
     */
    fun firstTimes(context: Context, key: String, times: Int): Boolean {
        val prefs = (context.applicationContext ?: context).getSharedPreferences("motion_counts", Context.MODE_PRIVATE)
        val shown = prefs.getInt(key, 0)
        // Past the limit there is nothing left to count: Home opened a thousand times is not a thousand writes (22 Dec 2026, MOT-09).
        if (shown >= times) return false
        prefs.edit().putInt(key, shown + 1).apply()
        return true
    }

    /**
     * A small "it is done" tap felt in the hand (2 Oct): CONFIRM on Android
     * 11+, a key tap before. The phone's own touch-feedback setting decides
     * whether it is felt at all; no permission is involved.
     */
    fun confirm(view: android.view.View) {
        view.performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM
            else android.view.HapticFeedbackConstants.VIRTUAL_KEY
        )
    }

    /** "Saved ✓" for a moment in [view], then [after]; a fade, or nothing with animations off. */
    fun flashSaved(view: TextView, saved: CharSequence, after: () -> Unit) {
        if (!enabled(view.context)) { after(); return }
        view.animate().cancel()
        view.text = saved
        view.alpha = 0f
        view.animate().alpha(1f).setDuration(250).withEndAction {
            view.postDelayed({
                view.animate().alpha(0f).setDuration(200).withEndAction {
                    after()
                    view.animate().alpha(1f).setDuration(200).start()
                }.start()
            }, 1800)
        }.start()
    }

    /**
     * False when the owner turned animations off on the phone, or when the phone did so itself: a battery saver takes every
     * animation's time to nothing without touching the setting (23 Dec 2026, BC-2921), and one that starts again when it ends
     * would then start again on every frame.
     */
    fun enabled(context: Context): Boolean = (android.os.Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()) && runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }.getOrDefault(true)

    // ---------- Listening, and sending (5 Oct) ----------

    /**
     * Rings spreading from [button] while the phone listens. Starts on the
     * tap, so it shows before the phone's own listening screen comes up (and
     * behind it, on phones whose listener is a half-sheet). [stopPulse] when
     * the answer comes back.
     */
    fun pulse(button: android.view.View) {
        stopPulse(button)
        if (!enabled(button.context) || !button.isLaidOut) return
        val root = button.rootView as? android.view.ViewGroup ?: return
        // The rings take the glyph's colour, not the fill's (7 Oct): the mic
        // sits on a pale green square now, and rings in that pale green were
        // invisible on the white sheet. The glyph is the dark tone of the
        // same hue by day and the light tone by night, so it shows on either.
        val mb = button as? com.google.android.material.button.MaterialButton
        val color = mb?.iconTint?.defaultColor?.takeIf { android.graphics.Color.alpha(it) > 0 }
            ?: mb?.backgroundTintList?.defaultColor?.takeIf { android.graphics.Color.alpha(it) > 0 }
            ?: androidx.core.content.ContextCompat.getColor(button.context, com.innovation313.roshankhata.R.color.brand_green)
        val span = (maxOf(button.width, button.height) * 2.2f).toInt()
        val rings = PulseRings(button.context, color, maxOf(button.width, button.height) / 2f * 0.9f)
        val a = IntArray(2).also { button.getLocationInWindow(it) }
        val o = IntArray(2).also { root.getLocationInWindow(it) }
        val cx = a[0] - o[0] + button.width / 2
        val cy = a[1] - o[1] + button.height / 2
        rings.layout(cx - span / 2, cy - span / 2, cx + span / 2, cy + span / 2)
        root.overlay.add(rings)
        rings.go()
        button.setTag(com.innovation313.roshankhata.R.id.motion_pulse, rings)
    }

    fun stopPulse(button: android.view.View) {
        val rings = button.getTag(com.innovation313.roshankhata.R.id.motion_pulse) as? PulseRings ?: return
        rings.stop()
        (button.rootView as? android.view.ViewGroup)?.overlay?.remove(rings)
        button.setTag(com.innovation313.roshankhata.R.id.motion_pulse, null)
    }

    /**
     * The golden paper plane (3 Nov 2026; PlaneFlight has the choreography). It lifts out of [from] — the
     * button that sent it, from its icon when it has one — else from the owner's last tap, else from the
     * foot of the screen (a tap in a dialog, or long ago). [then] runs at [PlaneFlight.OPEN_AT] (280 ms),
     * so WhatsApp opens while the plane leans away; the 5 Oct flight waited 488 ms. A small tap is felt
     * as it lifts. With animations off, [then] runs at once.
     */
    fun paperPlane(activity: android.app.Activity, from: android.view.View? = null, then: () -> Unit) {
        val root = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
        if (root == null || !enabled(activity) || !root.isLaidOut) { then(); return }
        val o = IntArray(2).also { root.getLocationOnScreen(it) }
        val origin = from?.takeIf { it.isAttachedToWindow && it.isLaidOut && it.isShown }?.let { iconCentre(it) }
        val tap = lastTap.takeIf { System.currentTimeMillis() - lastTapAt < 1500 }
        val sx = (origin?.first ?: tap?.first ?: (o[0] + root.width / 2f)) - o[0]
        val sy = (origin?.second ?: tap?.second ?: (o[1] + root.height * 0.85f)) - o[1]
        val rtl = root.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val flight = PlaneFlight(activity, if (rtl) root.width - sx else sx, sy, rtl)
        flight.layout(0, 0, root.width, root.height)
        root.overlay.add(flight)
        if (from != null) confirm(from)
        var sent = false
        val run = android.animation.ValueAnimator.ofFloat(0f, PlaneFlight.TOTAL_MS).apply {
            duration = PlaneFlight.TOTAL_MS.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener {
                flight.ms = it.animatedValue as Float
                if (!sent && flight.ms >= PlaneFlight.OPEN_AT) { sent = true; then() }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!sent) { sent = true; then() }
                    root.overlay.remove(flight)
                    flights.remove(animation)
                }
            })
        }
        flights.add(run)
        run.start()
    }

    /**
     * Flights still running when a screen comes back (BaseActivity.onResume): ended at once. WhatsApp opens
     * in the middle of the flight; a phone that held the frames while it was away must not show the rest of
     * a plane over the list on the way back.
     */
    fun settleFlights() {
        if (flights.isEmpty()) return
        flights.toList().forEach { it.end() }
    }

    private val flights = mutableSetOf<android.animation.Animator>()

    /** Where a button's icon sits on the screen (raw px): its start icon for a MaterialButton, else its middle. */
    private fun iconCentre(view: android.view.View): Pair<Float, Float> {
        val at = IntArray(2).also { view.getLocationOnScreen(it) }
        val mid = at[1] + view.height / 2f
        val button = view as? com.google.android.material.button.MaterialButton
        if (button?.icon != null && button.iconSize > 0) {
            val rtl = view.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
            val x = if (rtl) at[0] + view.width - view.paddingStart - button.iconSize / 2f
                else at[0] + view.paddingStart + button.iconSize / 2f
            return x to mid
        }
        return at[0] + view.width / 2f to mid
    }

    /** Where the owner last touched the screen (raw px), kept by BaseActivity. */
    @Volatile internal var lastTap: Pair<Float, Float>? = null
    @Volatile internal var lastTapAt = 0L
}
