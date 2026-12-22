package com.innovation313.roshankhata.desktop

import java.io.File

/** A desktop source file as text, for the rules only its source can show (this module draws nothing on the Linux runner). */
internal object DeskSource {
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "app/src/main/java").isDirectory && File(it, "desktop/src/main/kotlin").isDirectory }

    fun text(name: String): String =
        File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/$name").readText().replace("\r\n", "\n")

    /** From [from] up to [to] (both must be there). */
    fun part(name: String, from: String, to: String): String {
        val t = text(name)
        val a = t.indexOf(from).also { require(it >= 0) { "$name: $from" } }
        val b = t.indexOf(to, a + from.length).also { require(it >= 0) { "$name: $to" } }
        return t.substring(a, b)
    }
}
