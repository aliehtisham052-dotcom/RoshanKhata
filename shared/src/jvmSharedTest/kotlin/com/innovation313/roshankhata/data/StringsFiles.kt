package com.innovation313.roshankhata.data

import java.io.File

/** The nine strings.xml files as written, for the tests that hold their words (22 Dec 2026). A plural's form is "name[quantity]". */
internal object StringsFiles {

    val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "app/src/main/res").isDirectory && File(it, "shared/src").isDirectory }

    val folders: List<String> = listOf(
        "values", "values-b+ur+Latn", "values-ur", "values-sd", "values-fa", "values-ar", "values-in", "values-hi", "values-bn"
    )

    private val one = Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
    private val many = Regex("<plurals name=\"([^\"]+)\"[^>]*>(.*?)</plurals>", RegexOption.DOT_MATCHES_ALL)
    private val form = Regex("<item quantity=\"(\\w+)\">(.*?)</item>", RegexOption.DOT_MATCHES_ALL)

    private val read: Map<String, Map<String, String>> by lazy {
        folders.associateWith { folder ->
            val text = File(root, "app/src/main/res/$folder/strings.xml").readText()
            val out = LinkedHashMap<String, String>()
            for (m in one.findAll(text)) out[m.groupValues[1]] = m.groupValues[2]
            for (m in many.findAll(text)) for (i in form.findAll(m.groupValues[2])) {
                out[m.groupValues[1] + "[" + i.groupValues[1] + "]"] = i.groupValues[2]
            }
            out
        }
    }

    fun all(folder: String): Map<String, String> = read.getValue(folder)

    fun text(folder: String, key: String): String =
        all(folder)[key] ?: throw AssertionError("$folder has no $key")
}
