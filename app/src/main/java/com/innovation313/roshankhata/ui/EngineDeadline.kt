package com.innovation313.roshankhata.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * A reading with a time limit that nobody waits for on a thread (2 Dec 2026, the ANR audit's L2). The chatbot's engine is
 * about to get a slower second reader (the model of docs/phone-budget-all-meanings.md: "1,500 ms for one question, then
 * the rules answer"), and a limit written the easy way is `future.get(1500, ms)`: it makes the CALLER wait, and when the
 * caller is the screen's thread that wait is the frozen screen (Play Console's ANR after 5 s of unanswered input). The
 * phone-test pack's own drill ([com.innovation313.roshankhata.data.PhoneBudgetRun.Deadline]) does exactly that, and is
 * safe only because the pack runs it on a thread of its own.
 *
 * [ask] suspends instead: the reading runs on a worker thread of this object's own, the caller's coroutine waits by
 * suspending (its thread is free to do other work, or to be the main thread without a frozen frame), and after
 * [timeoutMs] the caller gets [fallback]'s answer. A reading that comes in late is thrown away, and its worker is
 * interrupted and replaced, because a call that does not look at interrupts (a native one) could never be stopped and
 * would hold the line for every next question.
 *
 * Nothing calls it yet: the sheet's understand call (HudhudSheet, `withContext(Dispatchers.Default) { understand(..) }`)
 * has no limit today, because the engine has no second reader to fall back on and a limit with nothing to fall back
 * to would change the answer (the owner's rule of 2 Dec 2026: the same answer, the same spoken words). When the model
 * lands, it goes through here, with `fallback` = the rules' answer. Plain Kotlin and coroutines (no Android type), so
 * it is tested on the computer (EngineDeadlineTest).
 */
class EngineDeadline(private val timeoutMs: Long, private val name: String = "engine-deadline") : AutoCloseable {

    /** What [ask] gave: [value], and how it came — [late] (the time ran out), [failed] (the reading threw). */
    class Answer<T>(val value: T, val late: Boolean = false, val failed: Boolean = false)

    private var worker: ExecutorService = newWorker()

    /**
     * [primary] on the worker; its answer when it comes within [timeoutMs], else [fallback]'s. [fallback] runs on the
     * caller's own thread, so it must be cheap (the rules' reading is milliseconds). A caller that is cancelled (the
     * screen went away) stops the reading and cancels with it.
     */
    suspend fun <T> ask(primary: () -> T, fallback: () -> T): Answer<T> {
        val done = CompletableDeferred<T>()
        val pool = synchronized(this) { worker }
        val reading: Future<*> = pool.submit(Runnable {
            try {
                done.complete(primary())
            } catch (e: Throwable) {
                done.completeExceptionally(e)
            }
        })
        return try {
            Answer(withTimeout(timeoutMs) { done.await() })
        } catch (e: TimeoutCancellationException) {
            letGo(pool, reading)
            Answer(fallback(), late = true)
        } catch (e: CancellationException) {
            letGo(pool, reading)
            throw e
        } catch (e: Exception) {
            Answer(fallback(), failed = true)
        }
    }

    /** The late (or abandoned) reading is interrupted, never read, and the next one gets a worker of its own. */
    private fun letGo(pool: ExecutorService, reading: Future<*>) {
        reading.cancel(true)
        synchronized(this) {
            if (worker === pool) {
                pool.shutdownNow()
                worker = newWorker()
            }
        }
    }

    override fun close() {
        synchronized(this) { worker.shutdownNow() }
    }

    private fun newWorker(): ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, name).apply { isDaemon = true } }
}
