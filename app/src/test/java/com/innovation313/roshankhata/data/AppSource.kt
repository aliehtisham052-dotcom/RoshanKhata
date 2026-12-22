package com.innovation313.roshankhata.data

import java.io.File

/**
 * The phone's sources read as text, for tests that hold an order or a call that a plain JVM cannot run (a worker, a dialog,
 * a Drive upload). Such a test proves that the line is there, not that a phone runs it.
 */
internal object AppSource {
    private val root: File = listOf("src/main", "app/src/main").map(::File).first { File(it, "java").isDirectory }

    fun text(path: String): String = File(root, "java/com/innovation313/roshankhata/$path").readText().replace("\r\n", "\n")

    fun res(path: String): String = File(root, "res/$path").readText().replace("\r\n", "\n")

    /** From [declaration] to the closing brace on its own line at the same indent. */
    fun body(text: String, declaration: String): String {
        val start = text.indexOf(declaration)
        require(start >= 0) { "no $declaration" }
        val indent = text.substring(text.lastIndexOf('\n', start) + 1).takeWhile { it == ' ' }
        val end = text.indexOf("\n$indent}\n", start)
        require(end > start) { "$declaration has no end" }
        return text.substring(start, end)
    }

    /** True when every one of [parts] stands in [text], each after the one before it. */
    fun inOrder(text: String, vararg parts: String): Boolean {
        var at = 0
        for (p in parts) { val i = text.indexOf(p, at); if (i < 0) return false; at = i + p.length }
        return true
    }
}
