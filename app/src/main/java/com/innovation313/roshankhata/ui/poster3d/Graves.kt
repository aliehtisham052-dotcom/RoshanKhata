package com.innovation313.roshankhata.ui.poster3d

/**
 * Engine objects a 3D stage let go, destroyed only once the GPU has done the work given before them (the ANR audit
 * of 2 Dec 2026, M2). Plain Kotlin: the fence, the clock and the burials are given, so a JVM test holds the rule.
 * Called only on the engine's thread (the main thread, see [Studio]).
 *
 * Why: Filament's `Renderer::terminate` (filament/src/details/Renderer.cpp, 1.72.1) waits for every command given so
 * far — `Fence::waitAndDestroy(engine.createFence())` — and `Engine.flushAndWait` waits the same way. A stage destroyed
 * while the GPU was busy (the first frame's shaders took 5.3 s on the CI emulator) held the main thread that long, on
 * every change of design. Here a probe fence is made; once it has passed the driver had caught up, and burying at
 * once leaves destroyRenderer's own wait only what was given since — a frame or two. A probe that took longer than
 * [FRESH_MS] to pass says the driver is busy: a new probe is made instead, so a burial does not wait behind a long
 * frame. After [GIVE_UP_MS] the next probe to pass buries anyway, so a GPU that is always busy cannot hold them for
 * ever. A fence that has not passed is never dropped. Burials run in the order given; one that throws does not stop
 * the rest.
 *
 * Since the same day's follow-up the stages share one Renderer ([Studio.renderer]) that is never buried, so no burial
 * waits at all; the fence still keeps a let-go stage's parts, and a closing screen's SurfaceTexture
 * ([Studio.surfaceGoing]), until the render thread has run every destroy given before them.
 */
internal class Graves<F : Any>(
    /** Make a fence after everything given so far, and hand the commands to the driver. */
    private val probe: () -> F,
    /** True once [F] has passed, false not yet, null when the fence failed (it never will). */
    private val passed: (F) -> Boolean?,
    /** Destroy a fence that has passed. */
    private val drop: (F) -> Unit,
    private val now: () -> Long,
    private val failed: (Throwable) -> Unit = {}
) {
    private class Grave(val bury: () -> Unit, val at: Long)

    private val graves = ArrayDeque<Grave>()
    private var fence: F? = null
    private var fenceAt = 0L
    /** How many of the oldest graves [fence] was made after. */
    private var covers = 0

    /** How many burials wait (for the on-device test: none is left once the GPU is idle). */
    val waiting: Int get() = graves.size

    fun add(bury: () -> Unit) {
        graves.addLast(Grave(bury, now()))
    }

    /** One look. True while there is reason to look again. */
    fun tick(): Boolean {
        if (graves.isEmpty() && fence == null) return false
        val f = fence
        if (f == null) {
            fence = probe()
            fenceAt = now()
            covers = graves.size
            return true
        }
        // A failed fence will never pass; waiting on it would hold the graves for ever.
        if (passed(f) == false) return true
        drop(f)
        fence = null
        val fresh = now() - fenceAt <= FRESH_MS
        val overdue = graves.isNotEmpty() && now() - graves.first().at >= GIVE_UP_MS
        if (fresh || overdue) {
            repeat(minOf(covers, graves.size)) {
                val g = graves.removeFirst()
                try {
                    g.bury()
                } catch (t: Throwable) {
                    failed(t)
                }
            }
        }
        covers = 0
        return graves.isNotEmpty()
    }

    companion object {
        /** A probe that passed within this long says the driver is keeping up. */
        const val FRESH_MS = 250L
        /** After this long the graves are buried at the next probe that passes, busy or not. */
        const val GIVE_UP_MS = 3_000L
    }
}
