package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-173 and RK-292: one spelling per word, and "idhar udhar" (here and there) never becomes "idhar udhaar" (here, credit). */
class GlossaryTest {

    private val exempt = Regex(
        "^(csv_col_|hudhud_(faith|story|chat|greet|hello|intro|chip|tab|voice|mic|about_prophet|qarz_note|no_history|kn_k70|kn_refuse_loan)" +
            "|poster_(jumma|eid|ramazan|milad)|include_doubtful_help|zakat_|above_nisab|below_nisab).*"
    )

    private fun hits(folder: String, words: List<String>): List<String> {
        val letter = "[\\p{L}\\p{M}]"
        val each = words.map { Regex("(?<!$letter)$it(?!$letter)", RegexOption.IGNORE_CASE) }
        return StringsFiles.all(folder).filterKeys { !exempt.matches(it) }.flatMap { (k, v) ->
            val plain = v.replace("\\n", " ")
            each.mapNotNull { r -> r.find(plain)?.let { "$folder $k: ${it.value}" } }
        }
    }

    @Test
    fun `no money moves here and there, and not into credit`() {
        val roman = StringsFiles.all("values-b+ur+Latn")
        assertTrue(roman.getValue("duplicate_merge_confirm_message").contains("koi paisa idhar udhar nahi hota"))
        assertTrue(roman.getValue("change_party_type_help").contains("koi raqam idhar udhar nahi hoti"))
        assertEquals(emptyList<String>(), hits("values-b+ur+Latn", listOf("idhar udhaar")))
    }

    @Test
    fun `the words that lost stay out`() {
        val lost = mapOf(
            "values-b+ur+Latn" to listOf("yeh", "woh", "gaahak", "customers?", "mohar", "bohot", "ziyada", "usay", "maalik", "pichle", "laagat", "nahin", "tor par"),
            "values-ur" to listOf("سٹیٹمنٹ", "منیجر", "بکری", "شے", "میعاد", "کھاتا"),
            "values-hi" to listOf("व्हाट्सऐप", "उत्पाद", "डिस्काउंट", "मोहर", "वैकल्पिक"),
            "values-in" to listOf("Skema", "Entri", "Aktifkan"),
            "values-bn" to listOf("হোয়াটসঅ্যাপ", "উইন্ডোজ"),
            "values-sd" to listOf("گوگل")
        )
        assertEquals(emptyList<String>(), lost.flatMap { (f, w) -> hits(f, w) })
    }
}
