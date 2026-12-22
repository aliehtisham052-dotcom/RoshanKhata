package com.innovation313.roshankhata

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's own files as text and as layouts, for the tests that hold a rule in the source (22 Dec 2026). Line ends made LF. */
internal object BatchSource {

    private val repo: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/res").isDirectory }

    fun kt(name: String): String =
        File(repo, "app/src/main/java/com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")

    /** [kt] without its comment lines: a comment may name what was taken out. */
    fun code(name: String): String = kt(name).lines()
        .filterNot { val t = it.trimStart(); t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")

    /** The function [name] of [source], from its `fun` to its last brace. */
    fun body(source: String, name: String): String {
        val start = Regex("""\bfun (<[^>]+> )?$name\(""").find(source)?.range?.first ?: error("no function $name")
        var depth = 0
        for (i in source.indexOf('{', start) until source.length) {
            if (source[i] == '{') depth++
            if (source[i] == '}' && --depth == 0) return source.substring(start, i + 1)
        }
        error("unclosed $name")
    }

    fun layout(name: String): Element = xml("layout/$name.xml")

    private fun xml(path: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(repo, "app/src/main/res/$path")).documentElement

    /** Every view of a layout, the root first. */
    fun views(root: Element): List<Element> {
        val all = root.getElementsByTagName("*")
        return listOf(root) + (0 until all.length).map { all.item(it) as Element }
    }

    fun view(layout: String, id: String): Element =
        views(layout(layout)).first { it.getAttribute("android:id").substringAfter('/') == id }

    fun dp(value: String): Float = value.removeSuffix("dp").removeSuffix("sp").toFloat()

    /** A colour's #RRGGBB by day or [night]. */
    fun colour(name: String, night: Boolean): Int {
        val file = if (night) "values-night/colors.xml" else "values/colors.xml"
        val found = views(xml(file)).firstOrNull { it.tagName == "color" && it.getAttribute("name") == name }
            ?: return if (night) colour(name, false) else error("no colour $name")
        return found.textContent.trim().removePrefix("#").takeLast(6).toInt(16)
    }

    /** WCAG contrast of two colours. */
    fun contrast(a: Int, b: Int): Double {
        fun light(c: Int): Double {
            fun part(shift: Int): Double {
                val v = ((c shr shift) and 0xFF) / 255.0
                return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
        }
        val (hi, lo) = listOf(light(a), light(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
