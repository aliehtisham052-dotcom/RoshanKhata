package com.innovation313.roshankhata.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.innovation313.roshankhata.data.Access

/**
 * The shop's totals on a counter computer (H4-13, the owner's yes 22 Dec 2026; the phone's FiguresGate): a cashier sees
 * dots for Home's net and its figures, the khata's two totals, the cashbook's sums and what the drawer should hold.
 * [open]: they may be read now. [ask]: a manager's or the owner's PIN for one look, which ends as the page is left or
 * somebody else signs in.
 */
class ShopFigures(val mayAlways: Boolean, private val lent: Boolean, private val setLent: (Boolean) -> Unit) {
    val open: Boolean get() = mayAlways || lent
    fun ask(then: () -> Unit = {}) {
        if (open) then() else Gates.need(Access.Permission.REPORTS) { setLent(true); then() }
    }
    fun shut() = setLent(false)

    /** [text], or dots. */
    fun shown(text: String): String = if (open) text else TOTALS_MASK_SHORT
}

/** Three dots, for a figure in a card of a row. */
internal const val TOTALS_MASK_SHORT = "\u2022 \u2022 \u2022"

@Composable
fun rememberShopFigures(): ShopFigures {
    var lent by remember(Access.current, Access.ownerIn, Access.counterMode) { mutableStateOf(false) }
    return ShopFigures(Access.can(Access.Permission.REPORTS), lent) { lent = it }
}
