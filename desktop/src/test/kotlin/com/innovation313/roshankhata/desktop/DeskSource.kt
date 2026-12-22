package com.innovation313.roshankhata.desktop

import java.io.File

/** The computer's own source, for the rules a test can only read (Compose's drawing is not run here). */
internal object DeskSource {
    private const val AT = "src/main/kotlin/com/innovation313/roshankhata/desktop"
    val module: File = listOf(File("."), File("desktop")).first { File(it, AT).isDirectory }
    fun of(name: String): String = File(module, "$AT/$name").readText(Charsets.UTF_8).replace("\r\n", "\n")

    /** [name]'s function from its `fun` line to the next line that starts a declaration at the margin. */
    fun function(file: String, head: String): String =
        of(file).substringAfter(head, "").also { check(it.isNotEmpty()) { "$head is not in $file" } }.substringBefore("\n}\n")
}
