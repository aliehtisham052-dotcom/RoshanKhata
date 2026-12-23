package com.innovation313.roshankhata.data

import java.util.Locale

/** The rows of "Maine kya poocha", the lab build's own list of what the owner asked (ONLY in the lab build, as [HudhudLabDoor]). */
object HudhudLabList {
    const val KEEP = 500
    private const val HEAD = "id\ttime\tasked\thudhud\tby\tmodel\tseconds\tresult\tmark"

    private fun cell(s: String) = s.replace(Regex("[\\t\\r\\n]+"), " ").trim()

    /** The rows with one more, the newest [KEEP] kept; and its number. */
    fun added(rows: List<String>, time: String, heard: String, today: String, by: String, model: String, seconds: Double?, why: String): Pair<List<String>, Int> {
        val id = (rows.lastOrNull()?.substringBefore('\t')?.toIntOrNull() ?: 0) + 1
        val row = listOf(id.toString(), time, cell(heard), cell(today), cell(by), cell(model), seconds?.let { String.format(Locale.US, "%.1f", it) } ?: "-", why, "-")
        return (rows + row.joinToString("\t")).takeLast(KEEP) to id
    }

    /** The owner's mark on row [id]; a second tap changes it. */
    fun marked(rows: List<String>, id: Int, right: Boolean): List<String> =
        rows.map { if (it.substringBefore('\t') == id.toString()) it.substringBeforeLast('\t') + "\t" + (if (right) "RIGHT" else "WRONG") else it }

    fun count(rows: List<String>, mark: String): Int = rows.count { it.endsWith("\t$mark") }

    /** What Copy puts on the clipboard. */
    fun text(rows: List<String>): String = (listOf(HEAD) + rows).joinToString("\n")
}
