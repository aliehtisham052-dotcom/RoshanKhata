package com.innovation313.roshankhata.screens

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp

/**
 * A money figure of a shared screen on one line (lesson 58): the largest of [sizes] (sp, the largest first) that fits
 * its room, so "Rs" is never parted from its number and no digit is cut. Where the first size fits it is the plain Text
 * it was; where even the last does not fit, all of it is drawn smaller ([wholeFigure]), never "Rs 1,23…", which reads as
 * another sum (23 Dec 2026, BC-2563). The computer's own tables have the same rule in DeskKit's MoneyText.
 */
@Composable
fun FitFigure(text: String, color: Color, sizes: List<Int>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    var step by remember(sizes) { mutableIntStateOf(0) }
    Text(
        text,
        modifier.layout { measurable, constraints ->
            // No bound (its width being asked for): nothing to fit into, so nothing is decided.
            if (constraints.hasBoundedWidth) {
                val fit = sizes.indexOfFirst { s ->
                    measurer.measure(
                        text, base.merge(TextStyle(fontSize = s.sp, fontWeight = FontWeight.Bold)), softWrap = false, maxLines = 1,
                        layoutDirection = layoutDirection, density = this
                    ).size.width <= constraints.maxWidth
                }.let { if (it < 0) sizes.lastIndex else it }
                if (fit != step) step = fit
            }
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }.wholeFigure(),
        color = color, fontSize = sizes[step.coerceIn(0, sizes.lastIndex)].sp, fontWeight = FontWeight.Bold,
        maxLines = 1, softWrap = false
    )
}
