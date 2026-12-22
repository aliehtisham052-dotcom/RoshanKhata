package com.innovation313.roshankhata.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Plain-JVM reader of the phone's res folder for the theme tests of 22 Dec 2026 (contrast, touch size, text floor,
 * header ids, slide mirroring). No Android classes, no Robolectric: it reads the XML files as they are, so a colour
 * or a size taken out of the files shows at once. Gradle runs a module's unit tests with the module folder as the
 * working folder; the repo root is tried as well (the hand harness).
 */
object ThemeRes {
    const val ANDROID = "http://schemas.android.com/apk/res/android"
    const val APP = "http://schemas.android.com/apk/res-auto"

    private fun firstDir(vararg candidates: String): File =
        candidates.map { File(it) }.firstOrNull { it.isDirectory }
            ?: error("none of ${candidates.toList()} found from ${File(".").absoluteFile}")

    val res: File = firstDir("src/main/res", "app/src/main/res")
    val java: File = firstDir("src/main/java", "app/src/main/java")
    val allowDir: File = firstDir("src/test/resources", "app/src/test/resources")

    fun text(rel: String): String = File(res, rel).readText(Charsets.UTF_8)

    fun colours(rel: String): Map<String, String> =
        Regex("""<color name="([^"]+)">\s*(#[0-9A-Fa-f]{6,8})""").findAll(text(rel))
            .associate { it.groupValues[1] to it.groupValues[2] }

    val day: Map<String, String> by lazy { colours("values/colors.xml") }
    val night: Map<String, String> by lazy { day + colours("values-night/colors.xml") }

    /** A colour written either as @color/name or as #hex, in the given palette. */
    fun hex(ref: String, palette: Map<String, String>): String =
        if (ref.startsWith("@color/")) palette.getValue(ref.removePrefix("@color/")) else ref

    fun luminance(hex: String): Double {
        val s = hex.removePrefix("#").takeLast(6)
        fun channel(i: Int): Double {
            val v = s.substring(i, i + 2).toInt(16) / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(0) + 0.7152 * channel(2) + 0.0722 * channel(4)
    }

    /** WCAG 2.x contrast ratio, 1 to 21. */
    fun ratio(a: String, b: String): Double {
        val x = luminance(a) + 0.05
        val y = luminance(b) + 0.05
        return maxOf(x, y) / minOf(x, y)
    }

    fun mix(a: String, b: String, t: Double): String {
        val p = a.removePrefix("#").takeLast(6)
        val q = b.removePrefix("#").takeLast(6)
        return "#" + (0..4 step 2).joinToString("") {
            val v = Math.round(p.substring(it, it + 2).toInt(16) * (1 - t) + q.substring(it, it + 2).toInt(16) * t).toInt()
            "%02X".format(v)
        }
    }

    // ---- XML ----

    fun parse(f: File): Element =
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(f).documentElement

    fun all(root: Element): List<Element> {
        val list = root.getElementsByTagName("*")
        return listOf(root) + (0 until list.length).map { list.item(it) as Element }
    }

    fun android(e: Element, name: String): String? = e.getAttributeNS(ANDROID, name).takeIf { it.isNotEmpty() }
    fun app(e: Element, name: String): String? = e.getAttributeNS(APP, name).takeIf { it.isNotEmpty() }
    fun idOf(e: Element): String? = android(e, "id")?.substringAfter('/')

    fun dp(v: String?): Double? = v?.let { Regex("""^(\d+(?:\.\d+)?)dp$""").find(it)?.groupValues?.get(1)?.toDouble() }
    fun sp(v: String?): Double? = v?.let { Regex("""^(\d+(?:\.\d+)?)sp$""").find(it)?.groupValues?.get(1)?.toDouble() }

    fun layouts(): List<File> =
        File(res, "layout").listFiles { f -> f.extension == "xml" }!!.sortedBy { it.name }

    /** themes.xml: style name to its items (item name such as "android:minHeight" to its value). */
    val styles: Map<String, Map<String, String>> by lazy {
        all(parse(File(res, "values/themes.xml"))).filter { it.tagName == "style" }.associate { s ->
            val items = s.getElementsByTagName("item")
            s.getAttribute("name") to (0 until items.length).associate {
                val i = items.item(it) as Element
                i.getAttribute("name") to i.textContent.trim()
            }
        }
    }

    // ---- ratchets: what is wrong today is listed in src/test/resources, a NEW offender fails ----

    private val CONTROLS = setOf(
        "Button", "MaterialButton", "ImageButton", "FloatingActionButton", "ExtendedFloatingActionButton", "CheckBox",
        "RadioButton", "Switch", "SwitchCompat", "SwitchMaterial", "MaterialSwitch", "ToggleButton", "Chip",
        "MaterialCheckBox", "MaterialRadioButton"
    )

    /** "layout|id (or tag)|attribute" of every control that declares a touch side under 48 dp (the audit's own rule). */
    fun smallTouchTargets(): List<String> {
        val out = ArrayList<String>()
        for (f in layouts()) for (e in all(parse(f))) {
            val tag = e.tagName.substringAfterLast('.')
            val clickable = android(e, "clickable") == "true"
            if (tag !in CONTROLS && !clickable) continue
            val style = styles[e.getAttribute("style").removePrefix("@style/")] ?: emptyMap()
            fun own(n: String) = android(e, n) ?: style["android:$n"]
            val key = "${f.name}|${idOf(e) ?: tag}"
            val height = dp(own("layout_height"))
            if (height != null) {
                if (height in 1.0..47.99) out += "$key|layout_height"
            } else {
                val min = dp(own("minHeight"))
                if (min != null && min in 1.0..47.99) out += "$key|minHeight"
            }
            if (tag == "ImageButton" || (clickable && tag in setOf("ImageView", "View"))) {
                val width = dp(own("layout_width"))
                if (width != null && width in 1.0..47.99) out += "$key|layout_width"
            }
        }
        return out
    }

    /** "layout|id (or tag)|attribute" of every text size or auto-size floor under 11 sp in a layout. */
    fun smallText(): List<String> {
        val out = ArrayList<String>()
        for (f in layouts()) for (e in all(parse(f))) {
            val key = "${f.name}|${idOf(e) ?: e.tagName.substringAfterLast('.')}"
            val size = sp(android(e, "textSize"))
            if (size != null && size < 11.0) out += "$key|textSize"
            val floor = sp(android(e, "autoSizeMinTextSize") ?: app(e, "autoSizeMinTextSize"))
            if (floor != null && floor < 11.0) out += "$key|autoSizeMinTextSize"
        }
        return out
    }

    private val HEADER_IDS = setOf("header", "toolbar", "payToolbar")

    /** The layouts of screens that call ScreenInsets.on and have none of header / toolbar / payToolbar. */
    fun headerlessScreens(): List<String> {
        val out = ArrayList<String>()
        for (k in java.walkTopDown().filter { it.isFile && it.extension == "kt" }) {
            val src = k.readText(Charsets.UTF_8)
            if (!src.contains("ScreenInsets.on(")) continue
            val layout = Regex("""setContentView\(R\.layout\.(\w+)\)""").find(src)?.groupValues?.get(1) ?: continue
            val file = File(res, "layout/$layout.xml")
            if (!file.isFile) continue
            if (all(parse(file)).none { idOf(it) in HEADER_IDS }) out += layout
        }
        return out.sorted()
    }

    fun allowList(name: String): List<String> =
        File(allowDir, name).readLines(Charsets.UTF_8).map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

    /** What [found] has beyond [allowed], counting repeats (two small buttons with no id in one layout are two). */
    fun beyond(found: List<String>, allowed: List<String>): List<String> {
        val budget = allowed.groupingBy { it }.eachCount().toMutableMap()
        val extra = ArrayList<String>()
        for (k in found) {
            val left = budget[k] ?: 0
            if (left > 0) budget[k] = left - 1 else extra += k
        }
        return extra
    }
}
