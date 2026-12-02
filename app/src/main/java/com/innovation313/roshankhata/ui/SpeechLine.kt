package com.innovation313.roshankhata.ui

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * One thread of its own for the phone's speech engine (2 Dec 2026, the ANR audit's M1). Every call into a TextToSpeech
 * — its voice list, setVoice, speak, stop, shutdown — is a binder call into the engine's own process, and that process
 * may be starting, loading a voice or busy with another app: the call then waits seconds. On the main thread that
 * wait is the screen frozen (Play Console's ANR after 5 s of unanswered input). Hudhud's voice ([HudhudVoice]) and
 * the payment voice (PaymentSpeaker) hand those calls to a line instead; the state they keep stays on the main thread
 * and only answers come back to it ([toMain]).
 *
 * One thread, so the engine hears its calls in the order they were given: a stop asked before a speak reaches the
 * engine before it, as when both ran on the main thread. Plain Kotlin (no Android type), so it is tested on the
 * computer (SpeechLineTest).
 */
class SpeechLine(name: String, private val toMain: (Runnable) -> Unit) {

    private val worker: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, name).apply { isDaemon = true } }

    /** Runs [work] on the line, after everything given before it. A failure in it is its own: the line goes on. */
    fun run(work: () -> Unit) {
        worker.execute {
            try {
                work()
            } catch (e: Exception) {
                // An engine that went away mid-call throws; the next call is still answered.
            }
        }
    }

    /**
     * Runs [work] on the line and gives what it found to [answer] on the main thread; [otherwise] when it failed, so
     * the one who asked always hears back.
     */
    fun <T> ask(otherwise: T, work: () -> T, answer: (T) -> Unit) {
        worker.execute {
            val found = try {
                work()
            } catch (e: Exception) {
                otherwise
            }
            toMain(Runnable { answer(found) })
        }
    }
}
