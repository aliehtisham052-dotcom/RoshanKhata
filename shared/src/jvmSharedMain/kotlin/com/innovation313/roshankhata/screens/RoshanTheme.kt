package com.innovation313.roshankhata.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The app's colours for the shared Compose screens (KMP Phase 5), the same
 * values as app/src/main/res/values/colors.xml and values-night/colors.xml.
 * A screen asks for a role (ink, surface...), never a hex code, so light and
 * dark stay in one place — as the XML screens do.
 */
@Immutable
data class RoshanColors(
    val pageBg: Color,
    val surface: Color,
    val ink: Color,
    val inkSoft: Color,
    val textMuted: Color,
    val brandGreen: Color,
    val brandGreenText: Color,
    val sectionKhata: Color,
    val onDark: Color,
    /** A balance the customer owes (bal_owed_to_me) and one the shop owes (bal_i_owe). */
    val owedToMe: Color,
    val iOwe: Color,
    /** The You gave button and pill (red_gave; the same in dark). */
    val gaveFill: Color,
    /** The 31-60 day part of the dues-by-age bar: 3:1 and more on the card (RK-217: F2A900 was 2.01:1 on the white one). */
    val agingAmber: Color = Color(0xFFB87900)
) {
    /**
     * The thin line between two rows (RK-217): one role, seen on the page and on a card, by day and at night. The page's
     * own colour was used for it, which on the page is no line at all.
     */
    val line: Color get() = textMuted.copy(alpha = 0.18f)
}

object RoshanPalette {
    val light = RoshanColors(
        pageBg = Color(0xFFF7F6F2),
        surface = Color(0xFFFFFFFF),
        ink = Color(0xFF1A1A18),
        inkSoft = Color(0xFF5F5E5A),
        textMuted = Color(0xFF6B6B66),
        brandGreen = Color(0xFF1B5E3A),
        brandGreenText = Color(0xFF1B5E3A),
        sectionKhata = Color(0xFF1B5E3A),
        onDark = Color(0xFFFFFFFF),
        owedToMe = Color(0xFF8E2226),
        iOwe = Color(0xFF0A5A44),
        gaveFill = Color(0xFFA32D2D)
    )
    val dark = light.copy(
        pageBg = Color(0xFF121513),
        surface = Color(0xFF1E2220),
        ink = Color(0xFFECEAE4),
        inkSoft = Color(0xFFBDBBB4),
        textMuted = Color(0xFFA7A69F),
        brandGreenText = Color(0xFF7FD1A3),
        owedToMe = Color(0xFFFF9C9C),
        iOwe = Color(0xFF7FE3C4),
        agingAmber = Color(0xFFF2A900)
    )
}

val LocalRoshanColors = staticCompositionLocalOf { RoshanPalette.light }

/** The colours for the theme the phone or computer is in (or the owner's choice, [dark]). */
@Composable
fun RoshanTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) RoshanPalette.dark else RoshanPalette.light
    // Material's own parts (text boxes, dialogs, the date picker) take the same
    // light or dark. Without this they stayed in Material's light default: on a
    // computer in dark mode, typed text was near-black on the dark page and
    // could not be seen (19 Oct 2026, the owner's laptop).
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.brandGreenText,
            onPrimary = Color(0xFF0B2A1A),
            background = colors.pageBg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            onSurfaceVariant = colors.textMuted,
            outline = colors.textMuted,
            // The roles left on Material's lilac defaults until 22 Dec 2026 (RK-217): a wrong box, a chip's edge, a card.
            error = colors.owedToMe,
            onError = Color(0xFF3A0B0D),
            outlineVariant = colors.textMuted.copy(alpha = 0.45f),
            surfaceVariant = colors.surface,
            surfaceContainerLowest = colors.surface,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            tertiary = colors.brandGreenText,
            surfaceContainerHigh = colors.surface,
            surfaceContainerHighest = colors.surface,
            // A chosen chip (the counter's payment ways, the return's refund way) in the shop's green,
            // not Material's default lilac (21 Oct 2026, the critical review).
            secondaryContainer = Color(0xFF1F4D36),
            onSecondaryContainer = Color(0xFFD7F5E4)
        )
    } else {
        lightColorScheme(
            primary = colors.brandGreen,
            onPrimary = Color.White,
            background = colors.pageBg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            onSurfaceVariant = colors.textMuted,
            outline = colors.textMuted,
            // The roles left on Material's lilac defaults until 22 Dec 2026 (RK-217): a wrong box, a chip's edge, a card.
            error = colors.owedToMe,
            onError = Color.White,
            outlineVariant = colors.textMuted.copy(alpha = 0.45f),
            surfaceVariant = colors.surface,
            surfaceContainerLowest = colors.surface,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            tertiary = colors.brandGreen,
            surfaceContainerHigh = colors.surface,
            surfaceContainerHighest = colors.surface,
            secondaryContainer = Color(0xFFD7F0E2),
            onSecondaryContainer = Color(0xFF0B3A22)
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalRoshanColors provides colors, content = content)
    }
}
