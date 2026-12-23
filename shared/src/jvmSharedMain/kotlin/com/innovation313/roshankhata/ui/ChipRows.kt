package com.innovation313.roshankhata.ui

/** Which of the assistant's questions stand as chips by his answer (23 Dec 2026, BC-2951): two lines at most, the rest behind "More". */
object ChipRows {
    /** While he only greets. */
    const val OPENING = 4
    /** Under an answer: the room is the answer's. */
    const val ANSWER = 3
    /** How far down the list a chip is looked for that fits where a longer one did not. */
    const val CONSIDERED = 10

    /**
     * The places in [widths] (the questions in their order, each as wide as its chip) of those shown, in the order they are drawn: at
     * most [max], in two lines of [room] with [gap] between chips, the "More" chip, [more] wide, last on the second when any is left
     * out. Each takes the first line it fits in; one too long for what is left gives way to the next. [lead]: a chip that stands
     * first (Stop; 0: none). The first question is always shown.
     */
    fun pick(widths: List<Int>, more: Int, gap: Int, room: Int, max: Int, lead: Int = 0): List<Int> {
        fun place(kept: Int): List<Int> {
            val used = intArrayOf(lead, 0)
            val lines = listOf(ArrayList<Int>(), ArrayList<Int>())
            for ((i, w) in widths.withIndex()) {
                if (lines[0].size + lines[1].size == max) break
                val l = (0..1).firstOrNull { used[it] + (if (used[it] > 0) gap else 0) + w <= room - (if (it == 1) kept else 0) } ?: continue
                used[l] += (if (used[l] > 0) gap else 0) + w
                lines[l] += i
            }
            return lines[0] + lines[1]
        }
        if (widths.isEmpty()) return emptyList()
        val all = place(0)
        if (all.size == widths.size) return all
        return place(more + gap).ifEmpty { listOf(0) }
    }

    /** The lines [widths] take, each put on the line while it fits (as the phone's ChipGroup puts them). */
    fun lines(widths: List<Int>, gap: Int, room: Int): Int {
        var lines = 0
        var x = 0
        for (w in widths) {
            if (lines > 0 && x + gap + w <= room) x += gap + w else { lines++; x = w }
        }
        return lines
    }
}
