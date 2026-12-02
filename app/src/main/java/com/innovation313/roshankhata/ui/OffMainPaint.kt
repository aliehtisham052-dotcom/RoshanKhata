package com.innovation313.roshankhata.ui

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * A picture in a tile that is loaded off the main thread and painted when it is ready (2 Dec 2026, the ANR audit's L3:
 * the shop's logo was decoded from its file on the main thread each time Home or the Khata list came back, a decode of
 * up to the logo's size plus three disk reads). [request] is meant to be called as often as the screen likes (every
 * onResume): the first call paints the empty look at once, so the tile is never blank; every call then loads
 * through [LatestRender] (newest asking only, on Default, answer on the scope's own thread) and paints only when what
 * was found is not already what the tile shows (the same cached bitmap: nothing is redrawn, so a screen coming back
 * does not flicker the empty look in between). A picture that was removed paints the empty look again.
 *
 * Plain Kotlin and coroutines (no Android type), so it is tested on the computer (OffMainPaintTest). Its methods
 * are for the scope's thread (the main one).
 */
class OffMainPaint<T : Any>(scope: CoroutineScope, work: CoroutineDispatcher = Dispatchers.Default) {
    private val latest = LatestRender(scope, work)
    private var painted = false
    private var shown: T? = null

    /**
     * [paint] is called with null for the empty look (once, on the first request, before anything loads), and with
     * what [load] found when that differs from what is shown. [load] runs off the scope's thread.
     */
    fun request(load: () -> T?, paint: (T?) -> Unit) {
        if (!painted) {
            painted = true
            shown = null
            paint(null)
        }
        latest.show(compute = load) { found ->
            if (found !== shown) {
                shown = found
                paint(found)
            }
        }
    }

    /** Nothing asked so far is painted any more. */
    fun cancel() = latest.cancel()
}
