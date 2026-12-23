package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.screens.figurePlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-2884 and BC-2885 (23 Dec 2026): on the screens too a column of money stands under its last digit in a page read right to
 * left, and letters are set apart only where a script allows it. The papers had been put right one by one; the source rules
 * here fail on the next table or heading that is written without its rule.
 */
class FigureColumnsTest {

    @Test
    fun `every figure ends where the widest ends, and the widest keeps the column's edge`() {
        // A column of 120 with figures 80, 50 and 12 wide: the left edge is its end.
        val ends = listOf(80, 50, 12).map { own -> figurePlace(own, 80, 120, 120).let { (w, x) -> assertEquals(120, w); x + own } }
        assertEquals(listOf(80, 80, 80), ends)
        // A figure with no column of its own (a label beside it): the box is as wide as the widest, never wider than its room.
        assertEquals(80 to 30, figurePlace(50, 80, 0, 300))
        assertEquals(60 to 10, figurePlace(50, 80, 0, 60))
        // Before anything wider is seen a figure keeps its place.
        assertEquals(50 to 0, figurePlace(50, 0, 0, 300))
    }

    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }

    private fun compose(): List<File> = listOf("desktop/src/main/kotlin", "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens")
        .flatMap { File(root, it).walk().filter { f -> f.extension == "kt" } }

    @Test
    fun `a money cell at its column's end has the rule of the last digit`() {
        val bare = ArrayList<String>()
        for (f in compose()) f.readLines().forEachIndexed { i, line ->
            if ("TextAlign.End" in line && Regex("Format\\.(money|qty|signed)|\\bfigure\\(").containsMatchIn(line) && "lastDigit" !in line && NOT_A_COLUMN.none { it in line }) bare += "${f.name}:${i + 1}"
        }
        assertTrue("write Modifier.lastDigit(column) after the cell's width: $bare", bare.isEmpty())
    }

    /** One figure that stands alone, with none over or under it. */
    private val NOT_A_COLUMN = listOf("W.cd_change")

    @Test
    fun `only spacedLetters sets letters apart`() {
        val bare = ArrayList<String>()
        for (f in compose()) f.readLines().forEachIndexed { i, line ->
            Regex("letterSpacing\\s*=\\s*([^,)]+)").findAll(line).forEach { m ->
                val v = m.groupValues[1].trim()
                if (!v.startsWith("0.sp") && !v.startsWith("spacedLetters") && "/gfx/" !in f.invariantSeparatorsPath && "/poster/" !in f.invariantSeparatorsPath &&
                    "/card/" !in f.invariantSeparatorsPath && "/invoice/" !in f.invariantSeparatorsPath) bare += "${f.name}:${i + 1} $v"
            }
        }
        assertTrue("$bare", bare.isEmpty())
    }
}
