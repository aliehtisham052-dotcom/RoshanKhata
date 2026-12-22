package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import java.io.File

/** The phone's own sources and layouts as text, for the tests that hold a screen to a rule no plain JUnit test can run. */
internal object PhoneSources {
    private val main: File = listOf("src/main", "app/src/main").map(::File).first { File(it, "java").isDirectory }

    fun kt(name: String): String = File(main, "java/com/innovation313/roshankhata/$name").readText()
    fun layout(name: String): String = File(main, "res/layout/$name.xml").readText()

    /** Every Kotlin source of the app: its name and its text. */
    fun all(): List<Pair<String, String>> =
        File(main, "java").walkTopDown().filter { it.extension == "kt" }.map { it.name to it.readText() }.toList()

    /** Code only: a comment may name the old call on purpose. */
    fun code(text: String): String = text.lines()
        .filterNot { l -> l.trimStart().let { it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") } }
        .joinToString("\n")

    /** A function's code, from its name to its closing brace (strings holding a brace are not expected in it). */
    fun body(source: String, name: String): String {
        val start = Regex("""fun (<[^>]+> )?$name\(""").find(source)?.range?.first ?: -1
        assertTrue("no function $name", start >= 0)
        var depth = 0
        // Past the parameters first: a default value may hold braces of its own.
        var i = source.indexOf('(', start)
        do { when (source[i]) { '(' -> depth++; ')' -> depth-- }; i++ } while (depth > 0)
        val open = source.indexOf('{', i)
        for (k in open until source.length) when (source[k]) {
            '{' -> depth++
            '}' -> { depth--; if (depth == 0) return code(source.substring(start, k + 1)) }
        }
        error("unclosed $name")
    }

    /** The tag that carries [id] in a layout. */
    fun tag(layout: String, id: String): String {
        val at = layout.indexOf("android:id=\"@+id/$id\"")
        assertTrue("no $id", at >= 0)
        return layout.substring(layout.lastIndexOf('<', at), layout.indexOf('>', at) + 1)
    }
}
