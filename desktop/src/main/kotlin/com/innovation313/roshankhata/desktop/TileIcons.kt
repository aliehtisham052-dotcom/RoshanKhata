package com.innovation313.roshankhata.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.loadXmlImageVector
import org.xml.sax.InputSource
import java.io.StringReader

/**
 * The phone's Home tile icons on the computer. The vector files and
 * colors.xml (day and night) are copied from app/src/main/res at build time
 * (desktop/build.gradle.kts, syncTileIcons); the icons' @color names are
 * resolved here, night over day as Android does, before the vector is read.
 */
object TileIcons {

    private fun read(path: String): String? =
        TileIcons::class.java.classLoader.getResourceAsStream(path)?.use { it.readBytes().toString(Charsets.UTF_8) }

    private val colourLine = Regex("""<color\s+name="([^"]+)"\s*>\s*([^<\s]+)\s*</color>""")

    private fun table(path: String): Map<String, String> =
        read(path)?.let { text -> colourLine.findAll(text).associate { it.groupValues[1] to it.groupValues[2] } } ?: emptyMap()

    private val day by lazy { table("tiles/values/colors.xml") }
    private val night by lazy { day + table("tiles/values-night/colors.xml") }

    /** A colour by name, following @color/ references; null when it is not a plain #hex in the end. */
    fun hex(name: String, dark: Boolean): String? {
        val t = if (dark) night else day
        var v: String? = t[name]
        var hops = 0
        while (v != null && v.startsWith("@color/") && hops++ < 5) v = t[v.removePrefix("@color/")]
        return v?.takeIf { it.startsWith("#") }
    }

    fun color(name: String, dark: Boolean): Color? = hex(name, dark)?.let { h ->
        val s = h.removePrefix("#")
        val argb = when (s.length) {
            6 -> 0xFF000000 or s.toLong(16)
            8 -> s.toLong(16)
            else -> return null
        }
        Color(argb.toInt())
    }

    /** The vector's text with every @color/x made a #hex in the theme's colours. */
    fun xml(icon: String, dark: Boolean): String? = read("tiles/drawable/$icon.xml")
        // The few header glyphs (storefront, bell, eye) are drawn in Android's own white.
        ?.replace("@android:color/white", "#FFFFFFFF")?.replace("@android:color/black", "#FF000000")
        ?.replace(Regex("@color/(\\w+)")) { m -> hex(m.groupValues[1], dark) ?: "#FF888888" }
}

/**
 * The phone's icons that point along the reading direction (android:autoMirrored
 * on the phone, which Compose's XML loader does not read): drawn flipped in a
 * right-to-left window (21 Oct 2026), as the phone draws them.
 */
val MIRRORED_ICONS = setOf("ic_chevron_right", "ic_arrow_forward", "ic_arrow_back", "ic_undo", "ic_hudhud_send")

/** Whether [icon] is drawn flipped now: a direction icon in a right-to-left window. */
@Composable
fun iconFlipped(icon: String): Boolean =
    icon in MIRRORED_ICONS && androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl

private val drawn = java.util.concurrent.ConcurrentHashMap<Triple<String, Boolean, androidx.compose.ui.unit.Density>, java.util.Optional<androidx.compose.ui.graphics.vector.ImageVector>>()

/** The icon [icon] (ic_tile_khata ...) as a painter in the system's light or dark, or null when missing. */
@Composable
fun tileIcon(icon: String): Painter? {
    val dark = isDark()
    val density = LocalDensity.current
    // Read and parsed once for the app, not for every row that comes into sight (R6b-57).
    val vector = remember(icon, dark, density) {
        drawn.getOrPut(Triple(icon, dark, density)) {
            java.util.Optional.ofNullable(TileIcons.xml(icon, dark)?.let { runCatching { loadXmlImageVector(InputSource(StringReader(it)), density) }.getOrNull() })
        }.orElse(null)
    } ?: return null
    return rememberVectorPainter(vector)
}
