package com.innovation313.roshankhata.data

/**
 * Which way a stock correction goes (22 Dec 2026, RK-144): the reason decides it, not the typist. "5, Damaged" raised the
 * stock by 5, because only a typed minus took goods off. Goods damaged, expired or stolen always leave the shelf; only
 * "Other" goes the way it was typed (which is also how a wrong loss is put back).
 */
object StockAdjust {
    private val LOSSES = setOf(AdjustReason.DAMAGE, AdjustReason.EXPIRED, AdjustReason.THEFT)

    /** [typed] as it is written for [reason]: a loss is always a minus. */
    fun signed(reason: String, typed: Double): Double = if (reason in LOSSES && typed != 0.0) -kotlin.math.abs(typed) else typed
}
