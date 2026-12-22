package com.innovation313.roshankhata.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.LinearInterpolator
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudMotion

/**
 * Hudhud's movements on his one perch (redrawn 22 Dec 2026, BC-1593; the owner: he flew about with no meaning, and two perches stood empty).
 * He never leaves his place. Two kinds, and only one at a time:
 *  - a [loop] of what he is doing: a breath now and then at rest and while he speaks, a slow sway while he looks in the book; while
 *    he listens he leans towards the voice ([attend]);
 *  - an [play]ed act, asked for by the owner ("urr ke dikhao", a tap on him) or the small hop of good news.
 *
 * What he does comes before how he plays: any change of what he is doing calls [interrupt], and the act is back in its place within
 * [HudhudMotion.INTERRUPT_MS]. (Before, a five-second flight went on over "Listening".) An act the owner asks for takes over from one
 * already playing; it was dropped without a word. The arithmetic and its limits are [HudhudMotion]'s, tested there.
 *
 * Nothing here touches the phone's haptics (that is the finger's own tap, HudhudSheet.tapped) and nothing repeats for ever: a loop is a
 * minute long, a rest then stays still. With the phone's animations off nothing moves at all.
 */
class HudhudActs(
    /** His stage: the whole of him moves with it. */
    private val stage: View,
    /** His shadow on the perch, a soft oval; null for none. */
    private val shadow: View?,
    /** His wings during an act: raised, folded, or (null) back to the drawing of what he is doing. */
    private val wings: (Boolean?) -> Unit
) {
    /** What he does over and over while a look lasts. */
    enum class Loop { NONE, REST, SPEAK, LOOK }

    /** The band is low (the keyboard is up): he moves less. */
    var compact = false

    /** Whether an act is playing. */
    val busy: Boolean get() = act != null

    private var act: ValueAnimator? = null
    private var looping: ValueAnimator? = null
    private var loop = Loop.NONE
    private var level = 0f

    private val density: Float get() = stage.resources.displayMetrics.density
    private val forward: Float get() = if (stage.layoutDirection == View.LAYOUT_DIRECTION_RTL) -1f else 1f

    /** The act a question asked for. */
    fun of(move: Hudhud.Move): HudhudMotion.Act = when (move) {
        Hudhud.Move.FLY -> HudhudMotion.Act.FLAP
        Hudhud.Move.DANCE -> HudhudMotion.Act.DANCE
        Hudhud.Move.JUMP -> HudhudMotion.Act.HOP
    }

    /** Plays [which] from his place and back to it; one already playing ends first. */
    fun play(which: HudhudMotion.Act) {
        if (!Motion.enabled(stage.context) || stage.width == 0 || !stage.isAttachedToWindow) return
        endAct()
        stopLoop()
        fromHisFeet()
        val size = if (compact) COMPACT_SHARE else 1f
        var raised: Boolean? = null
        val a = ValueAnimator.ofFloat(0f, which.millis.toFloat()).apply {
            duration = which.millis
            interpolator = LinearInterpolator()
            addUpdateListener {
                val p = HudhudMotion.at(which, (it.animatedValue as Float).toLong())
                stage.translationX = p.xDp * size * density * forward
                stage.translationY = -p.riseDp * size * density
                stage.rotation = p.turn * forward
                stage.scaleY = p.scaleY
                ground(p.riseDp / HudhudMotion.MAX_RISE_DP)
                if (p.wingsUp != raised) {
                    raised = p.wingsUp
                    wings(p.wingsUp)
                }
            }
        }
        a.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (act !== animation) return
                act = null
                home()
                startLoop()
            }
        })
        act = a
        a.start()
    }

    /** What he is doing changed: an act ends now, back to his place in a moment. */
    fun interrupt() {
        if (act == null) return
        endAct()
        stage.animate().translationX(0f).translationY(0f).rotation(0f).scaleY(1f).setStartDelay(0)
            .setDuration(HudhudMotion.INTERRUPT_MS).setInterpolator(MotionKit.STANDARD).withEndAction { startLoop() }.start()
        ground(0f)
    }

    /** What he does over and over from now ([Loop.NONE]: nothing). The same one again changes nothing. */
    fun loop(which: Loop) {
        if (which == loop) return
        loop = which
        stopLoop()
        if (act == null) {
            settle()
            startLoop()
        }
    }

    /** He leans towards the voice he hears, from his feet, smoothed so he does not tremble with every sound. */
    fun attend(heard: Float) {
        if (act != null || !Motion.enabled(stage.context)) return
        level = level * 0.7f + heard.coerceIn(0f, 1f) * 0.3f
        fromHisFeet()
        stage.rotation = forward * HudhudMotion.leanDegrees(level)
    }

    /** The microphone closed: he sits back. */
    fun sitBack() {
        level = 0f
        if (act == null) settle()
    }

    /** Everything ends at once, in his place: the sheet closes, or the screen goes to the background. */
    fun stop() {
        endAct()
        stopLoop()
        stage.animate().cancel()
        home()
    }

    /** The loop goes on after [stop] (the screen is in front again). */
    fun resume() {
        if (act == null && looping == null) startLoop()
    }

    // ------------------------------------------------------------------------------------------- inside

    private fun endAct() {
        val a = act ?: return
        act = null
        a.cancel()
        wings(null)
    }

    private fun stopLoop() {
        val l = looping ?: return
        looping = null
        l.cancel()
        stage.scaleY = 1f
    }

    private fun startLoop() {
        val which = loop
        if (which == Loop.NONE || looping != null || !Motion.enabled(stage.context) || !stage.isAttachedToWindow) return
        fromHisFeet()
        val l = ValueAnimator.ofFloat(0f, HudhudMotion.STILL_AFTER_MS.toFloat()).apply {
            duration = HudhudMotion.STILL_AFTER_MS
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = (it.animatedValue as Float).toLong()
                when (which) {
                    Loop.REST -> stage.scaleY = HudhudMotion.breathScale(t, HudhudMotion.REST_EVERY_MS)
                    Loop.SPEAK -> stage.scaleY = HudhudMotion.breathScale(t, HudhudMotion.SPEAK_EVERY_MS)
                    Loop.LOOK -> stage.rotation = forward * HudhudMotion.swayDegrees(t)
                    Loop.NONE -> Unit
                }
            }
        }
        l.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (looping !== animation) return
                looping = null
                // A long answer or a long look goes on; a rest is over after its minute and he stays still.
                if (which != Loop.REST) startLoop()
            }
        })
        looping = l
        l.start()
    }

    /** Upright again, gently. */
    private fun settle() {
        if (stage.rotation == 0f) return
        if (!Motion.enabled(stage.context)) { stage.rotation = 0f; return }
        stage.animate().rotation(0f).setStartDelay(0).setDuration(SIT_BACK_MS).setInterpolator(MotionKit.STANDARD).start()
    }

    private fun home() {
        stage.translationX = 0f
        stage.translationY = 0f
        stage.rotation = 0f
        stage.scaleY = 1f
        ground(0f)
        wings(null)
    }

    private fun fromHisFeet() {
        if (stage.width == 0) return
        stage.animate().cancel()
        stage.pivotX = stage.width / 2f
        stage.pivotY = stage.height.toFloat()
    }

    /** His shadow: smaller and fainter the higher he is ([up] 0 on the perch, 1 at his highest). */
    private fun ground(up: Float) {
        val s = shadow ?: return
        val k = 1f - 0.45f * up.coerceIn(0f, 1f)
        s.scaleX = k
        s.scaleY = k
        s.alpha = k
    }

    private companion object {
        const val COMPACT_SHARE = 0.5f
        const val SIT_BACK_MS = 220L
    }
}
