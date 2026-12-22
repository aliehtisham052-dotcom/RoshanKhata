package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.PartyWithBalance

/**
 * Which account a typed supplier name means (22 Dec 2026, BC-1860). The bill form took the first account with that
 * name, so with two men called Kamran Ali the second one's bill always went into the first one's khata. The row he
 * tapped in the list decides; a name typed by hand decides only when one account carries it.
 *
 * Plain Kotlin (no Android type), so it is tested on the computer (SupplierPickTest).
 */
object SupplierPick {

    sealed interface Found {
        class One(val party: PartyWithBalance) : Found
        /** No account has this name: a first bill from a new supplier. */
        object None : Found
        /** More than one account has it and none was picked: the owner says which. */
        object Which : Found
    }

    /** [pickedId] is the row tapped in the list; it counts only while the box still holds that account's name. */
    fun of(typed: String, pickedId: Long?, parties: List<PartyWithBalance>): Found {
        val same = parties.filter { sameName(it.name, typed) }
        same.firstOrNull { it.id == pickedId }?.let { return Found.One(it) }
        return when (same.size) {
            0 -> Found.None
            1 -> Found.One(same[0])
            else -> Found.Which
        }
    }

    fun sameName(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)
}
