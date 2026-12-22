package com.innovation313.roshankhata

import java.io.File

/** The app's own source text, for the guards a Robolectric run cannot give (22 Dec 2026). */
internal object PhoneDSource {
    private val main: File = listOf("src/main", "app/src/main").map(::File).first { File(it, "java").isDirectory }
    fun kt(path: String): String = File(main, "java/com/innovation313/roshankhata/$path").readText()
    fun layouts(): List<File> = File(main, "res/layout").listFiles()!!.sortedBy { it.name }

    /** The function [name] with its body, up to the brace that closes it. */
    fun body(source: String, name: String): String {
        val start = Regex("""fun (\w+\.)?$name\(""").find(source)?.range?.first ?: error("no function $name")
        var depth = 0
        for (i in source.indexOf('{', start) until source.length) when (source[i]) {
            '{' -> depth++
            '}' -> if (--depth == 0) return source.substring(start, i + 1)
        }
        error("unclosed $name")
    }
}
