package com.innovation313.roshankhata.data

import java.io.File

/** The two privacy pages as plain text, for the tests that hold them to the code. */
internal object PolicyText {

    val PAGES = listOf("privacy-policy.html", "privacy-policy-ur.html")

    private val root: File = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "docs/${PAGES[0]}").isFile }

    private fun plain(html: String) = html.replace(Regex("<[^>]+>"), "").replace(Regex("\\s+"), " ")

    fun all(page: String): String = plain(File(root, "docs/$page").readText())

    /** Section [n], from its heading to the next one. */
    fun section(page: String, n: Int): String =
        plain(Regex("<h2>$n\\. .*?(?=<h2>|\\z)", RegexOption.DOT_MATCHES_ALL).find(File(root, "docs/$page").readText())!!.value)

    /** A file of the shared module's data package. */
    fun source(name: String): String =
        File(root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/$name").readText()

    fun kotlin(vararg folders: String): Sequence<File> =
        folders.asSequence().flatMap { File(root, it).walkTopDown() }.filter { it.extension == "kt" }
}
