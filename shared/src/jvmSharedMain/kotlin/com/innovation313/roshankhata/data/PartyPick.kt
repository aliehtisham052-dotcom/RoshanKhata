package com.innovation313.roshankhata.data

/**
 * Which account a form's name box means (22 Dec 2026, RK-003). Cheques and plans looked the typed name up and took the
 * first match, so of two men called Kamran Ali the first always won: a cheque for the second was posted to the first, and
 * opening the second's cheque only to correct the bank moved it. The box now keeps the id of the row that was picked, and
 * a name two accounts share is refused until one of them is.
 *
 * Plain Kotlin, so the rule has a test of its own (SamePartyNameFormTest); [com.innovation313.roshankhata.ui.PartyBox]
 * is its box on the screen.
 */
object PartyPick {

    sealed interface Found {
        /** Exactly this account. */
        data class One(val party: PartyWithBalance) : Found
        /** The name belongs to more than one account and none was picked. */
        data class Many(val name: String) : Found
        /** No account has this name. */
        object None : Found
    }

    /**
     * The account [typed] means. [pickedId] is the row chosen from the list (or the account the record already has); it
     * counts only while the box still says that account's name.
     */
    fun resolve(parties: List<PartyWithBalance>, typed: String, pickedId: Long?): Found {
        val name = typed.trim()
        if (name.isEmpty()) return Found.None
        val same = parties.filter { it.name.trim().equals(name, ignoreCase = true) }
        same.firstOrNull { it.id == pickedId }?.let { return Found.One(it) }
        return when (same.size) {
            0 -> Found.None
            1 -> Found.One(same[0])
            else -> Found.Many(same[0].name.trim())
        }
    }
}
