package com.innovation313.roshankhata.ui

/**
 * When the phone's own shade shows that Hudhud is speaking (23 Dec 2026, BC-2745; the owner: as music and YouTube show it, with a way to
 * stop). Up from the first sound the engine really makes until the voice ends, whatever ended it. Plain Kotlin (no Android type), so the
 * order of things is tested on the computer (SpeakingFlowTest).
 *
 * Told on the main thread; every call to the phone goes to [line], one thread, in the order given: a stop asked after a start is done
 * after it, so the sign never outlives the voice. A start whose stop has already come is not shown at all.
 */
class SpeakingFlow(private val line: (() -> Unit) -> Unit, private val board: Board) {

    /** What the shade may say of an answer: one of these and nothing else, so no name, figure or phone can reach it. */
    enum class Kind { KHATA, OTHER }

    /** The phone's side. Called on the line only. */
    interface Board {
        /** Shows the sign, to be gone by itself after [longestMs] should the app die. */
        fun put(kind: Kind, longestMs: Long)
        fun take()
    }

    @Volatile private var turn = 0
    private var wanted = false

    /** His voice is heard now. */
    fun speaking(kind: Kind, longestMs: Long) {
        wanted = true
        val mine = ++turn
        line { if (mine == turn) board.put(kind, longestMs) }
    }

    /** His voice is over: said to its end, stopped, failed, or the sheet closed. */
    fun quiet() {
        if (!wanted) return
        wanted = false
        turn++
        line { board.take() }
    }
}
