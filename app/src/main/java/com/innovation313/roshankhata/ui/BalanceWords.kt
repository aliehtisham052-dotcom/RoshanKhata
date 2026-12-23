package com.innovation313.roshankhata.ui

import android.content.Context
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.screens.balanceSideWord

/**
 * A balance with the words that say who owes whom (22 Dec 2026): "Rs 500 \u00b7 You will get". [Format.money] drops the
 * sign, so a balance printed by it alone read the same for a debt and for an advance; and a "- " beside it reads as the
 * shop owing. One rule for every phone screen: the bare figure ([Format.customerBalanceBare]) and its side's words
 * ([balanceSideWord]), as the Khata list shows them.
 */
object BalanceWords {

    /**
     * The balance and whose it is on one line where that [fits], else the words whole on their own line (BC-2839,
     * 23 Dec 2026): it broke wherever the room ended, "\u00b7 I have to" and "get" under it.
     */
    internal fun atDot(line: String, side: String, fits: Boolean): String {
        val tail = " \u00b7 $side"
        return if (fits || side.isBlank() || !line.endsWith(tail)) line else line.removeSuffix(tail) + "\n" + side
    }

    /** "You will get", "You will give" or "Settled". */
    fun side(context: Context, balance: Double): String = context.getString(WordIds.string(balanceSideWord(balance)))

    /** The figure and its side on one line. [sign]: another shop's own currency, for a figure of a shop that is not open. */
    fun line(context: Context, balance: Double, sign: String = Currency.symbol): String =
        Format.ltr(Format.money(if (Money.isZero(balance)) 0.0 else balance, sign)) wideDot side(context, balance)
}
