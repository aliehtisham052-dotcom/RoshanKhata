package com.innovation313.roshankhata.ui

import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.PaymentSpeaker
import com.innovation313.roshankhata.PaymentVoice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.Collections
import java.util.Locale

/**
 * The ANR audit of 2 Dec 2026, M1, driven: an engine whose voice list and setVoice each take [SLOW_MS] (a speech
 * engine still starting), put in through `engineMaker`. Hudhud's voice and the payment voice must hand those calls to
 * their speech line — the main thread (Robolectric's main looper, run here by `idle()`) is never held — and still
 * come to the same answer: the plan with the phone's voice, the words spoken once. A stop before the engine took the
 * voice ends the answer once and nothing is spoken; an engine let go mid-question gives no answer. Invented words only.
 */
@RunWith(AndroidJUnit4::class)
class HudhudVoiceSlowEngineTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val made = Collections.synchronizedList(ArrayList<SlowEngine>())
    private val hudhudMaker = HudhudVoice.engineMaker
    private val paymentMaker = PaymentSpeaker.engineMaker

    /** An engine that is slow in exactly the calls the audit named, and notes every call and its thread. */
    class SlowEngine(context: Context, val init: TextToSpeech.OnInitListener) : TextToSpeech(context, null) {
        val calls: MutableList<String> = Collections.synchronizedList(ArrayList())
        @Volatile var slowThread: Thread? = null
        private val voice = Voice("en-us-x-test-local", Locale.US, Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())

        override fun getVoices(): MutableSet<Voice> {
            slowThread = Thread.currentThread()
            calls += "voices"
            Thread.sleep(SLOW_MS)
            return mutableSetOf(voice)
        }

        override fun setVoice(voice: Voice?): Int {
            slowThread = Thread.currentThread()
            calls += "setVoice"
            Thread.sleep(SLOW_MS)
            return SUCCESS
        }

        override fun speak(text: CharSequence?, queueMode: Int, params: Bundle?, utteranceId: String?): Int {
            calls += "speak:$text"
            return SUCCESS
        }

        override fun stop(): Int {
            calls += "stop"
            return SUCCESS
        }

        override fun shutdown() {
            calls += "shutdown"
        }
    }

    @Before
    fun slowEngines() {
        HudhudVoice.engineMaker = { c, l -> SlowEngine(c, l).also { made += it } }
        PaymentSpeaker.engineMaker = { c, l -> SlowEngine(c, l).also { made += it } }
    }

    @After
    fun realEngines() {
        HudhudVoice.engineMaker = hudhudMaker
        PaymentSpeaker.engineMaker = paymentMaker
    }

    /** Runs what is due on the main thread and says how long that held it. */
    private fun mainHeldMs(): Long {
        val t = System.nanoTime()
        shadowOf(Looper.getMainLooper()).idle()
        return (System.nanoTime() - t) / 1_000_000
    }

    /** Runs the main thread now and then until [done], each run under [MAIN_BUDGET_MS]; false at [limitMs]. */
    private fun until(limitMs: Long = 10_000, done: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + limitMs
        while (System.currentTimeMillis() < end) {
            val held = mainHeldMs()
            assertTrue("the main thread was held $held ms", held < MAIN_BUDGET_MS)
            if (done()) return true
            Thread.sleep(20)
        }
        return false
    }

    /** The engine is up: Android's answer reaches the main thread. */
    private fun engineUp(): SlowEngine {
        val engine = made.last()
        engine.init.onInit(TextToSpeech.SUCCESS)
        return engine
    }

    @Test
    fun `the plan and the speech never hold the main thread and come to the same answer`() {
        val voice = HudhudVoice(context)
        var plan: HudhudVoice.Plan? = null
        var planned = false
        voice.plan { p -> plan = p; planned = true }
        val engine = engineUp()
        assertTrue("no plan", until { planned })
        assertNotNull("the phone's voice was not found", plan)
        assertEquals("en-us-x-test-local", plan!!.voice.name)
        assertNotSame("the voice list was read on the main thread", Looper.getMainLooper().thread, engine.slowThread)

        var failed = 0
        voice.speak("Test Customer owes 500", plan!!, object : HudhudVoice.Listener {
            override fun onFailed() { failed++ }
        })
        assertTrue("the words were never spoken", until { engine.calls.any { it.startsWith("speak:") } })
        assertNotSame("the voice was set on the main thread", Looper.getMainLooper().thread, engine.slowThread)
        assertEquals(0, failed)
        assertEquals(1, engine.calls.count { it.startsWith("speak:") })
        // The engine heard the voice before the words: the order given.
        assertTrue(engine.calls.indexOf("setVoice") in 0 until engine.calls.indexOfFirst { it.startsWith("speak:") })
        voice.shutdown()
    }

    @Test
    fun `a stop before the engine took the voice ends the answer once and nothing is spoken`() {
        val voice = HudhudVoice(context)
        var plan: HudhudVoice.Plan? = null
        voice.plan { p -> plan = p }
        val engine = engineUp()
        assertTrue(until { plan != null })
        var done = 0
        var failed = 0
        voice.speak("Test Customer paid 300", plan!!, object : HudhudVoice.Listener {
            override fun onDone() { done++ }
            override fun onFailed() { failed++ }
        })
        assertTrue(mainHeldMs() < MAIN_BUDGET_MS)
        voice.stop()
        // The setVoice still running on the line comes back to an answer that was stopped: dropped.
        Thread.sleep(SLOW_MS + 300)
        until(1_000) { false }
        assertEquals("the stopped answer heard its end", 1, done)
        assertEquals(0, failed)
        assertFalse("a stopped answer was spoken", engine.calls.any { it.startsWith("speak:") })
        voice.shutdown()
    }

    @Test
    fun `an engine let go while its voices were read gives no answer`() {
        val voice = HudhudVoice(context)
        var answered = false
        voice.plan { answered = true }
        val engine = engineUp()
        assertTrue(mainHeldMs() < MAIN_BUDGET_MS)
        voice.shutdown()
        Thread.sleep(SLOW_MS + 300)
        until(1_000) { false }
        assertFalse("an answer came for an engine let go", answered)
        assertTrue("the engine was not let go after what was asked of it", until { engine.calls.lastOrNull() == "shutdown" })
    }

    @Test
    fun `an engine let go while it was starting does not answer for the next one`() {
        val voice = HudhudVoice(context)
        voice.plan { }
        val first = made.last()
        voice.shutdown()
        var answered = false
        voice.plan { answered = true }
        assertEquals("a second engine was not made", 2, made.size)
        // The first one's answer comes late: the second is not up yet, so nobody is answered.
        first.init.onInit(TextToSpeech.SUCCESS)
        until(2_000) { false }
        assertFalse("the engine still starting was taken for ready", answered)
        engineUp()
        assertTrue("the engine that is up gave no plan", until { answered })
        voice.shutdown()
    }

    @Test
    fun `the payment voice speaks without holding the main thread`() {
        val speaker = PaymentSpeaker(context)
        speaker.announce(PaymentVoice.Voice.APP) { "Rs 500 received" }
        val engine = engineUp()
        assertTrue("the payment was never said", until { engine.calls.any { it.startsWith("speak:") } })
        assertNotSame(Looper.getMainLooper().thread, engine.slowThread)
        assertEquals(listOf("voices", "setVoice", "speak:Rs 500 received"), engine.calls.filter { it != "stop" })
        speaker.shutdown()
    }

    private companion object {
        /** A speech engine still starting (the audit's "seconds while it starts"). */
        const val SLOW_MS = 1_500L

        /** The longest the main thread may be held by one run of what is due: well under the engine's wait. */
        const val MAIN_BUDGET_MS = 500L
    }
}
