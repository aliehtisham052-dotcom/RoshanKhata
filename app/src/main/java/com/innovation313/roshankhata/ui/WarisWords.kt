package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Waris

/** The relays' own reason in words, for Waris ki Chaabi's screen and Home's question alike; null when there is no better word. */
object WarisWords {
    fun why(why: Waris.Why): Int? =
        when (why) {
            Waris.Why.HALTED -> R.string.waris_halted
            Waris.Why.FULL -> R.string.waris_full
            Waris.Why.BUSY -> R.string.waris_busy_today
            Waris.Why.TOO_BIG -> R.string.waris_too_big
            Waris.Why.BAD_CODE -> R.string.waris_code_wrong
            Waris.Why.PASS -> R.string.waris_removed_you
            Waris.Why.WAITING -> R.string.waris_not_open_yet
            Waris.Why.NO_COPY -> R.string.waris_no_copy
            Waris.Why.OFFLINE -> R.string.waris_offline
            else -> null
        }
}
