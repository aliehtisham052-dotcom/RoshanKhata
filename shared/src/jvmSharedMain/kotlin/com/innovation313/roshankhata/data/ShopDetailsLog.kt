package com.innovation313.roshankhata.data

/**
 * What of the shop's details was changed, for Who did what (23 Dec 2026, R5a-08): only the statement's small form wrote a row, so a
 * wallet number changed in the profile itself, on the phone or the computer, left no trace. The names of the boxes, never what is in
 * them: an account number has no place in a list a helper may read.
 */
object ShopDetailsLog {
    const val NAME = "name"; const val NAME_URDU = "name in Urdu"; const val ADDRESS = "address"; const val PHONE = "phone"; const val EMAIL = "email"
    const val TAX = "tax number"; const val BANK = "bank"; const val TITLE = "title"; const val IBAN = "iban"; const val WALLET = "wallet"
    const val TERMS = "terms"; const val QR = "payment QR"; const val COUNTRY = "country"; const val CURRENCY = "currency"; const val CALENDAR = "calendar"

    /** The names whose value differs between [before] and [after] (blank and missing are one), in [after]'s order; "" when none does. */
    fun changed(before: Map<String, String?>, after: Map<String, String?>): String =
        after.filter { (name, value) -> value?.trim().orEmpty() != before[name]?.trim().orEmpty() }.keys.joinToString(", ")
}
