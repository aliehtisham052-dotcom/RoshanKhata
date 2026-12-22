package com.innovation313.roshankhata.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The computer's motion (1.8.3, the owner asked for a professional feel): short
 * and quiet, as Windows' own controls. A colour change takes [QUICK] ms, a page
 * [PAGE] ms; nothing bounces or spins, so a slow laptop stays quick.
 */
object Motion {
    const val QUICK = 160
    const val PAGE = 200
}

/** A colour that eases to its new value instead of jumping (a pill chosen, a row opened); at once where Windows' animations are off. */
@Composable
fun eased(target: Color): Color = animateColorAsState(target, tween(DeskMotion.ms(Motion.QUICK)), label = "eased").value

/**
 * The ring of the control the keyboard is on (22 Dec 2026, the audit: only the ripple's 10% wash showed it, 1.2:1 where
 * WCAG asks 3:1): 2 dp of the accent along the edge, and inside it a line that shows on an accent fill, where the
 * accent's own ring cannot — the gold edge by day (4.77:1 on the green), the dark ink on the night's light green, where
 * gold would be 1.1:1. LookContrastTest holds both.
 */
@Composable
fun Modifier.focusRing(focused: Boolean, shape: Shape): Modifier {
    if (!focused) return this
    val outer = Look.accent
    val inner = Look.ringOnFill
    return drawWithContent {
        drawContent()
        inset(1.dp.toPx()) { drawOutline(shape.createOutline(size, layoutDirection, this), outer, style = Stroke(2.dp.toPx())) }
        inset(2.75.dp.toPx()) { drawOutline(shape.createOutline(size, layoutDirection, this), inner, style = Stroke(1.5.dp.toPx())) }
    }
}

/**
 * Something to click, as a mouse expects it: the hand pointer, a soft wash while
 * the pointer is over it, the ripple on a click. Put it after the control's own
 * fill so the wash lies over the fill and under the words. [wash]: the hover
 * colour, darker for a filled button.
 *
 * And as the keyboard and a screen reader expect it (22 Dec 2026): a ring while the keyboard is on it ([focusRing]),
 * what it is ([role]), whether it is the chosen one of its row ([selected]; null: not a choice), and its [name] where
 * it shows a picture and no words.
 */
@Composable
fun Modifier.press(
    shape: Shape = RectangleShape,
    wash: Color = Look.hover,
    enabled: Boolean = true,
    role: Role = Role.Button,
    selected: Boolean? = null,
    name: String? = null,
    onClick: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val over = animateColorAsState(if (hovered && enabled) wash else Color.Transparent, tween(DeskMotion.ms(Motion.QUICK)), label = "hover").value
    return this.clip(shape)
        .focusRing(focused && enabled, shape)
        .hoverable(source, enabled)
        .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
        .background(over, shape)
        .then(
            if (selected == null && name == null) Modifier
            else Modifier.semantics {
                selected?.let { this.selected = it }
                name?.let { contentDescription = it }
            }
        )
        .clickable(interactionSource = source, indication = ripple(), enabled = enabled, role = role, onClick = onClick)
}
