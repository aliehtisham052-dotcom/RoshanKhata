package com.innovation313.roshankhata.data

/** A phone number typed the way a country's people type it, as the world dials it. */
object DialledPhone {
    /**
     * [typed] (0-9, no + or 00 in front) with [code] before it, the national 0 dropped: "0300 1234567" is "+92 300 1234567". A number
     * that already starts with the country's code and holds a whole number after it only lacks the plus (23 Dec 2026, R5a-20:
     * "923001234567" was printed on every invoice as "+92 923001234567", which nobody can ring). Null when nothing is left.
     */
    fun full(typed: String, code: String): String? {
        val text = typed.trim()
        val digits = text.filter { it in '0'..'9' }
        if (hasCode(digits, code)) return "+$text"
        val national = text.removePrefix("0").trimStart()
        return if (national.isEmpty()) null else "+$code $national"
    }

    /**
     * Whether [digits] already start with the country's [code]. Eleven and more: no country's own number is that long without
     * its 0, and a ten-digit Indian mobile may start with 91.
     */
    fun hasCode(digits: String, code: String): Boolean =
        code.isNotEmpty() && digits.startsWith(code) && digits.length >= 11 && digits.length - code.length >= 8
}
