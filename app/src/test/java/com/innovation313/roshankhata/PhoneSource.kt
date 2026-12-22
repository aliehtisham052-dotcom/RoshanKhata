package com.innovation313.roshankhata

import java.io.File

/** The phone's own source, read by tests that hold a rule no JVM test can run (a screen's wiring, a layout's shape). */
internal object PhoneSource {
    private fun root(): File = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/res/layout").isDirectory }

    /** A Kotlin file under com/innovation313/roshankhata, its line ends made one kind (the Windows runner's are CRLF). */
    fun kotlin(name: String): String =
        File(root(), "app/src/main/java/com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")

    fun layout(name: String): String = File(root(), "app/src/main/res/layout/$name.xml").readText().replace("\r\n", "\n")

    fun everyKotlin(): List<File> =
        File(root(), "app/src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    /** The function called [name], from its `fun` to the next member of the class. */
    fun body(source: String, name: String): String {
        val from = source.indexOf("fun $name(").also { check(it >= 0) { "no fun $name" } }
        val next = Regex("\n    (?:/\\*\\*|(?:private |override |internal |@)|fun |companion )").find(source, from)
        return source.substring(from, next?.range?.first ?: source.length)
    }
}
