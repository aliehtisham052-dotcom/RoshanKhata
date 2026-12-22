package com.innovation313.roshankhata.screens

import java.io.File

/** The shared screens' own source, for the checks that need no drawing (a composable cannot run in this module's tests). */
internal object SharedScreenSource {
    private val dir: File = generateSequence(File(".").absoluteFile) { it.parentFile }
        .map { File(it, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens") }
        .first { it.isDirectory }

    fun text(name: String): String = File(dir, name).readText()

    /** Every screen file with its comment lines taken out, so a word in a comment is never read as code. */
    val all: Map<String, String> by lazy {
        dir.listFiles().orEmpty().filter { it.extension == "kt" }.associate { f ->
            f.name to f.readLines().filterNot { l -> l.trimStart().let { it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") } }.joinToString("\n")
        }
    }

    /** Each call of [name] in [code], from its name to the bracket that closes its arguments. */
    fun calls(code: String, name: String): List<String> = Regex("(?<![A-Za-z.])" + Regex.escape(name) + "\\(").findAll(code).map { m ->
        var depth = 0
        var i = m.range.last
        while (i < code.length) {
            if (code[i] == '(') depth++ else if (code[i] == ')' && --depth == 0) break
            i++
        }
        code.substring(m.range.first, minOf(i + 1, code.length))
    }.toList()

    /** The part of [code] from [from] up to [to]. */
    fun between(code: String, from: String, to: String): String {
        val i = code.indexOf(from)
        check(i >= 0) { "not found: $from" }
        val j = code.indexOf(to, i + from.length)
        check(j >= 0) { "not found: $to" }
        return code.substring(i, j)
    }
}
