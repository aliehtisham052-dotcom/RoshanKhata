package com.innovation313.roshankhata.screens

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** At or above this text size a screen may lay itself out otherwise than designed; the phone's TextFit.STACK_SCALE. */
private const val LARGE_TEXT = 1.2f

/**
 * Words that may be taller than their place (23 Dec 2026, BC-2768: at 150% the counter's third step was cut through its
 * middle, with no way to reach it): they scroll, and the edge fades into [page] while there is more beyond it. Words that
 * fit are drawn exactly as before.
 */
@Composable
internal fun Modifier.scrollsWithFade(page: Color): Modifier {
    val state = rememberScrollState()
    return drawWithContent {
        drawContent()
        val h = minOf(28.dp.toPx(), size.height / 3)
        val clear = page.copy(alpha = 0f)
        if (state.canScrollForward) drawRect(Brush.verticalGradient(listOf(clear, page), startY = size.height - h, endY = size.height), Offset(0f, size.height - h), Size(size.width, h))
        if (state.canScrollBackward) drawRect(Brush.verticalGradient(listOf(page, clear), startY = 0f, endY = h), Offset.Zero, Size(size.width, h))
    }.verticalScroll(state)
}

/** A line of buttons as tall as its tallest at larger text (BC-2769); each of them takes [evenButton]. */
@Composable
internal fun Modifier.evenLine(): Modifier = if (LocalDensity.current.fontScale >= LARGE_TEXT) height(IntrinsicSize.Min) else this

@Composable
internal fun Modifier.evenButton(): Modifier = if (LocalDensity.current.fontScale >= LARGE_TEXT) fillMaxHeight() else this
