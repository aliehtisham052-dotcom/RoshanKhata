package com.innovation313.roshankhata.ui

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A list worked out off the main thread, the newest asking only (2 Dec 2026, the ANR audit's M3): a customer's 5,000
 * entries searched and sorted at each key, a counter's 60 days of tickets found and written out, took 0.1-1 s of the
 * main thread a key on a low-end phone. [show] asks for a list: after [pause] (typing goes on) the work runs on
 * [work] (Default), and its answer is shown on the scope's own thread (the screen's main thread) — only if no later
 * asking came meanwhile. Each asking cancels the one before it and carries its own number ([asked]); an answer whose
 * number is not the newest is never shown, so an older, slower search cannot overwrite a newer one. The scope is the
 * screen's (lifecycleScope): nothing is shown once the screen is gone.
 *
 * Plain Kotlin and coroutines (no Android type), so it is tested on the computer (LatestRenderTest).
 */
class LatestRender(
    private val scope: CoroutineScope,
    private val work: CoroutineDispatcher = Dispatchers.Default
) {
    private var job: Job? = null
    private var asked = 0L

    /**
     * Works out [compute] off the scope's thread after [pause] ms and hands it to [shown] on the scope's thread, unless
     * a later [show] or [cancel] came first. Call on the scope's thread (the main thread).
     */
    fun <T> show(pause: Long = 0L, compute: () -> T, shown: (T) -> Unit) {
        job?.cancel()
        val mine = ++asked
        job = scope.launch {
            if (pause > 0L) delay(pause)
            val result = withContext(work) { compute() }
            if (mine != asked) return@launch
            shown(result)
        }
    }

    /** Nothing asked so far is shown (a dialog closed under it). */
    fun cancel() {
        asked++
        job?.cancel()
        job = null
    }
}
