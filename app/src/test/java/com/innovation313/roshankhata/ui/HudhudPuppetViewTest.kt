package com.innovation313.roshankhata.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioTrack
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudActing.Act
import com.innovation313.roshankhata.data.HudhudActing.Doing
import com.innovation313.roshankhata.data.HudhudChirp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/**
 * Hudhud on a real view (wp33, 24 Dec 2026, BC-2990 to 2993), stepped by hand: HudhudActingTest holds what he does, this holds that the phone draws it, that
 * his clock stops when nobody sees him or nothing may move, and that his call sounds.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HudhudPuppetViewTest {

    private lateinit var activity: Activity
    private lateinit var him: HudhudPuppetView

    /** The phone's own speed of animations; the test runner has them off, as a battery saver has. */
    private fun speed(scale: Float) = ValueAnimator::class.java.getDeclaredMethod("setDurationScale", Float::class.javaPrimitiveType).run { isAccessible = true; invoke(null, scale) }

    /**
     * A shelf of its own for every test (BC-3924). The app has one for as long as it lives; a test that ends while a movement is being read drops the
     * message that brings it, and on a shelf handed on that movement stayed "being read" for good: the ledger, asked for in the first test, never came.
     */
    private fun ownShelf() = HudhudPieces::class.java.getDeclaredField("kept").run { isAccessible = true; set(HudhudPieces, null) }

    private fun pass(ms: Long) {
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(minOf(16L, left))); left -= 16L }
    }

    private fun put() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        him = HudhudPuppetView(activity)
        activity.setContentView(FrameLayout(activity).apply { addView(him, FrameLayout.LayoutParams(SIDE, SIDE)) })
        // His parts are read on a thread of their own.
        val end = System.currentTimeMillis() + 20_000
        while (!him.drawn && System.currentTimeMillis() < end) { pass(16); Thread.sleep(10) }
        assertTrue("his pieces were not read", him.drawn)
        assertTrue(him.isAttachedToWindow && him.width == SIDE && him.isShown)
    }

    // Frames come by the clock: unpaused, each one is given at once and moves the time itself, and a clock that listens on never lets a test end.
    @Before fun moving() { ownShelf(); speed(1f); ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)) }
    @After fun still() { speed(0f) }

    private fun picture(): Bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).also { him.draw(Canvas(it)) }
    private fun sole(b: Bitmap, f: HudhudFeet.Foot) = (b.height - 1 downTo 0).first { y -> (f.left.toInt()..f.right.toInt()).any { x -> b.getPixel(x, y) ushr 24 > 60 } }

    @Test fun `he stands on his feet where his shadow is`() {
        put()
        val b = picture()
        for (f in HudhudFeet.BOTH) assertEquals("the foot at ${f.middle}", f.sole, sole(b, f).toFloat(), 3f)
        assertTrue("his body", b.getPixel(250, 300) ushr 24 > 250)
        assertEquals("nothing round him", 0, b.getPixel(4, 4) ushr 24)
    }

    /** Asks for the pieces of [act] and waits until the thread that reads them has brought them. */
    private fun does(act: Act) {
        him.play(act)
        val end = System.currentTimeMillis() + 20_000
        while (act != Act.PLAIN && him.pose.straight && System.currentTimeMillis() < end) {
            pass(16); him.advance(16f); Thread.sleep(10)
            // The test's clock runs ahead of the thread that reads: he may have let the act be before its pieces came (BC-3922). Asked once more.
            if (him.going.isEmpty() && act != Act.SIT) him.play(act)
        }
    }

    @Test fun `every act moves him on the screen and brings him back`() {
        put()
        for (act in Act.entries) {
            if (act == Act.NOD) continue
            does(act)
            assertTrue("$act: he did not move", act == Act.PLAIN || !him.pose.straight)
            if (act == Act.SIT) him.play(Act.SIT)
            repeat(400) { him.advance(50f); if (it % 40 == 0) pass(16) }
            assertEquals("$act: he hangs in the air", 0f, him.pose.rise, 0.5f)
            assertTrue("$act: he does not stand again", him.pose.straight)
        }
    }

    @Test fun `his shadow is told how high he hops, and comes back`() {
        put()
        var high = 0f; var last = -1f
        him.onRise = { high = maxOf(high, it); last = it }
        does(Act.HOP)
        repeat(300) { him.advance(16f) }
        assertTrue("$high", high in 20f..60f)
        assertEquals(0f, last, 0.01f)
    }

    @Test fun `his clock stops when he is not seen and goes on when he is`() {
        put()
        him.doing(Doing.LISTEN)
        pass(100)
        assertTrue(him.alive)
        him.visibility = View.GONE
        assertFalse("hidden, his clock ran on", him.alive)
        him.play(Act.LEDGER)
        assertFalse(him.alive)
        him.visibility = View.VISIBLE
        assertTrue(him.alive)
        (him.parent as FrameLayout).removeView(him)
        assertFalse("taken off the screen, his clock ran on", him.alive)
    }

    @Test fun `with the animations off or a battery saver on he stands still and looks what he means`() {
        put()
        for (saver in listOf(true, false)) {
            if (saver) speed(0f) else Settings.Global.putFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
            try {
                him.doing(Doing.LISTEN); him.doing(Doing.REST)
                him.play(Act.WARN)
                val end = System.currentTimeMillis() + 20_000
                while (him.pose.headWay < 0.9f && System.currentTimeMillis() < end) { pass(16); Thread.sleep(5) }
                assertFalse(him.alive)
                assertTrue("he looks grave", him.pose.headWay > 0.9f)
                val was = picture()
                pass(1_000)
                assertTrue("he moved", was.sameAs(picture()))
            } finally {
                speed(1f); Settings.Global.putFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }
        }
    }

    @Test fun `his beak opens with the sound and is shut without it`() {
        put()
        var loud = 0.8f
        him.beak = { loud }
        him.doing(Doing.SPEAK)
        repeat(20) { him.advance(16f) }
        assertTrue("${him.pose.beak}", him.pose.beak == 2)
        loud = 0f
        repeat(60) { him.advance(16f) }
        assertTrue("${him.pose.beak}", him.pose.beak == 0)
    }

    /** R8a-01: the call's track was refused before its sound was written, so no call was ever heard. */
    @Test fun `his call really sounds`() {
        for (kind in HudhudChirp.Kind.entries) {
            var began = false
            var track: AudioTrack? = null
            val samples = HudhudChirp.samples(kind)
            HudhudChirpPlayer.hold(samples, 1, { began = true }, { track = it; assertEquals(AudioTrack.PLAYSTATE_PLAYING, it.playState) })
            assertTrue("$kind did not sound", began)
            assertNotNull(track)
        }
    }

    private companion object { const val SIDE = 512 }
}
