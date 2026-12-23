package com.innovation313.roshankhata.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudMotion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/**
 * Hudhud's movements as they run on a view (23 Dec 2026, MOT-11, BC-2609): HudhudMotionTest holds the arithmetic, nothing ran
 * [HudhudActs] itself. Whatever he was doing, he ends in his own place with his wings as the drawing has them.
 */
@RunWith(RobolectricTestRunner::class)
class HudhudActsTest {

    private lateinit var activity: Activity
    private lateinit var stage: View
    private lateinit var shadow: View
    private lateinit var acts: HudhudActs
    private val wings = ArrayList<Boolean?>()

    /** The phone's own speed of animations; the test runner has them off, as a battery saver has. */
    private fun speed(scale: Float) = ValueAnimator::class.java.getDeclaredMethod("setDurationScale", Float::class.javaPrimitiveType).run { isAccessible = true; invoke(null, scale) }

    @Before fun open() {
        speed(1f)
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        stage = View(activity)
        shadow = View(activity)
        activity.setContentView(FrameLayout(activity).apply {
            addView(stage, FrameLayout.LayoutParams(200, 200))
            addView(shadow, FrameLayout.LayoutParams(100, 20))
        })
        pass(50)
        // Without a size and a window he plays nothing, and every test below would pass on a still bird.
        assertTrue(stage.isAttachedToWindow && stage.width > 0)
        acts = HudhudActs(stage, shadow) { wings += it }
    }

    @After fun close() { acts.stop(); speed(0f) }

    /** Time goes by as on a phone, a frame at a time: one long jump gave the animation its first frame only, and "he did not move" (CI, 23 Dec 2026). */
    private fun pass(ms: Long) {
        var left = ms
        while (left > 0) {
            val step = minOf(16L, left)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step))
            left -= step
        }
    }

    private fun inHisPlace() {
        assertEquals(0f, stage.translationX, 0.001f)
        assertEquals(0f, stage.translationY, 0.001f)
        assertEquals(0f, stage.rotation, 0.001f)
        assertEquals(1f, stage.scaleY, 0.001f)
        assertEquals(1f, shadow.scaleX, 0.001f)
    }

    @Test fun `every act moves him and brings him back`() {
        for (act in HudhudMotion.Act.values()) {
            wings.clear()
            acts.play(act)
            assertTrue("$act", acts.busy)
            pass(act.millis / 6)
            assertTrue("$act: he did not move", stage.translationY != 0f || stage.translationX != 0f)
            pass(act.millis + 200)
            assertFalse("$act", acts.busy)
            inHisPlace()
            assertNull("$act: his wings stayed as the act had them", wings.last())
        }
    }

    @Test fun `a second act takes over from the first`() {
        acts.play(HudhudMotion.Act.DANCE)
        pass(200)
        acts.play(HudhudMotion.Act.LITTLE_HOP)
        assertTrue(acts.busy)
        pass(HudhudMotion.Act.LITTLE_HOP.millis + 200)
        assertFalse("the dance went on", acts.busy)
        inHisPlace()
    }

    @Test fun `a change of what he is doing ends an act at once`() {
        acts.play(HudhudMotion.Act.FLAP)
        pass(400)
        acts.interrupt()
        assertFalse(acts.busy)
        assertNull(wings.last())
        pass(HudhudMotion.INTERRUPT_MS + 100)
        inHisPlace()
    }

    @Test fun `stop puts him in his place whatever he was doing`() {
        acts.loop(HudhudActs.Loop.LOOK)
        pass(700)
        assertTrue("he did not sway", stage.rotation != 0f)
        acts.stop()
        inHisPlace()
        acts.attend(1f)
        assertTrue("he did not lean", stage.rotation != 0f)
        acts.play(HudhudMotion.Act.HOP)
        pass(200)
        acts.stop()
        assertFalse(acts.busy)
        inHisPlace()
    }

    @Test fun `with the phone's animations off nothing moves`() {
        Settings.Global.putFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            acts.play(HudhudMotion.Act.FLAP)
            acts.loop(HudhudActs.Loop.LOOK)
            acts.attend(1f)
            pass(500)
            assertFalse(acts.busy)
            inHisPlace()
        } finally {
            Settings.Global.putFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }
    }

    /** A battery saver leaves the setting at 1 and gives every animation no time: a loop that starts again at its end never rested (BC-2921). */
    @Test fun `with a battery saver nothing moves and nothing starts over`() {
        speed(0f)
        acts.loop(HudhudActs.Loop.LOOK)
        acts.play(HudhudMotion.Act.FLAP)
        pass(500)
        assertFalse(acts.busy)
        inHisPlace()
    }

    @Test fun `each act he is asked for has its movement`() {
        assertEquals(listOf(HudhudMotion.Act.FLAP, HudhudMotion.Act.DANCE, HudhudMotion.Act.HOP),
            listOf(Hudhud.Move.FLY, Hudhud.Move.DANCE, Hudhud.Move.JUMP).map { acts.of(it) })
    }
}
