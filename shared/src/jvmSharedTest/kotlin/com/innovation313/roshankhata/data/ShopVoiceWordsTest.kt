package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-242 (the owner's yes, 22 Dec 2026): the app's labels speak with the shop's own voice, "I gave" and "I got" (Maine diya,
 * Maine liya), in every language. The button said "I gave" and the form it opened "You gave". A paper the customer reads is
 * told from the reader's side ([ReceiptBalance]) and Hudhud speaks for himself: neither is held to this.
 */
class ShopVoiceWordsTest {

    /** The labels that name a side of the khata, on a screen the shop reads. */
    private val labels = listOf(
        "you_gave", "you_got", "i_gave", "i_got", "you_will_get", "you_will_give", "i_have_to_get", "i_have_to_give",
        "copy_balance_owed", "copy_balance_i_owe", "bill_owe_amount", "bill_owe_overdue", "bin_party_i_owe", "you_owe_others",
        "stat_you_owe", "credit_limit_current", "sort_i_owe_most_hint", "auto_month_body",
        "pdf_rep_total_gave", "pdf_rep_total_got", "pdf_rep_col_gave", "pdf_rep_col_got", "entry_header_gave", "entry_header_got",
        // 23 Dec 2026 (BC-2541): what was left, a figure of the khata said as "owes you" / "you owe them".
        "followup_empty", "plan_you_owe_them", "home_gave_got_count", "auto_month_desc", "import_csv_owes_me", "import_csv_i_owe"
    )

    /** A label with a form for each count. */
    private val counted = listOf("followup_summary")

    /** "You" and "your" in each language, as whole words. */
    private val you = mapOf(
        "values" to "you|your", "values-b+ur+Latn" to "aap|tum|tu", "values-ur" to "آپ|تم", "values-sd" to "توهان|تون",
        "values-fa" to "شما|دادید|گرفتید", "values-ar" to "عليك|لك|أعطيتَ|أخذتَ", "values-in" to "anda",
        "values-hi" to "आप|आपने|आपको|आपका|आपकी", "values-bn" to "আপনি|আপনার|আপনাকে"
    )

    @Test
    fun `no side of the khata is said to the shop as you`() {
        for (folder in StringsFiles.folders) {
            val word = Regex("(?<![\\p{L}\\p{M}])(?:${you.getValue(folder)})(?![\\p{L}\\p{M}])", RegexOption.IGNORE_CASE)
            for (key in labels) {
                val text = StringsFiles.text(folder, key)
                assertFalse("$folder $key: $text", word.containsMatchIn(text))
            }
            for (key in counted) {
                val forms = StringsFiles.all(folder).filterKeys { it.startsWith("$key[") }
                assertTrue("$folder $key", forms.isNotEmpty())
                for ((form, text) in forms) assertFalse("$folder $form: $text", word.containsMatchIn(text))
            }
            // The credit-limit question speaks to the owner ("the limit you set"), but whose money it is, it says plainly.
            val first = StringsFiles.text(folder, "limit_warning_message").substringBefore("\\n")
            assertFalse("$folder limit_warning_message: $first", word.containsMatchIn(first))
        }
    }

    @Test
    fun `an open entry's title uses its button's own verb`() {
        // Arabic took another verb for "got" and Bengali a passive one (23 Dec 2026).
        val verb = mapOf("values-ar" to ("أعطيت" to "استلمت"), "values-bn" to ("দিয়েছি" to "পেয়েছি"), "values-fa" to ("دادم" to "گرفتم"))
        for ((folder, words) in verb) for ((button, title, w) in listOf(
            Triple("i_gave", "entry_header_gave", words.first), Triple("i_got", "entry_header_got", words.second)
        )) {
            assertTrue("$folder $button", StringsFiles.text(folder, button).contains(w))
            assertTrue("$folder $title", StringsFiles.text(folder, title).contains(w))
        }
    }

    @Test
    fun `Hudhud tells the owner his side as you`() {
        for (folder in StringsFiles.folders) {
            val word = Regex("(?<![\\p{L}\\p{M}])(?:${you.getValue(folder)})(?![\\p{L}\\p{M}])", RegexOption.IGNORE_CASE)
            for (key in listOf("hudhud_side_get", "hudhud_side_give")) {
                val text = StringsFiles.text(folder, key)
                assertTrue("$folder $key: $text", word.containsMatchIn(text))
            }
        }
    }

    /**
     * BC-2600 (23 Dec 2026): a counter label reworded for the counter changed what Hudhud says ("Walk-in customer" became "Customer
     * without a khata", "Voided" became "Sale voided" on a voided RETURN). His answers read his own words, never these labels.
     */
    @Test
    fun `Hudhud's answers read no label of the counter or of the khata's sides`() {
        val dir = java.io.File(StringsFiles.root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data")
        val lent = Regex("\\bW\\.(pos_walk_in|pos_voided|z_cash_out|you_will_get|you_will_give)\\b")
        val files = dir.listFiles { f -> f.name.startsWith("Answer") || f.name.startsWith("Hudhud") }!!
        assertTrue("too few files: ${files.size}", files.size > 20)
        for (f in files) assertFalse("${f.name}: ${lent.find(f.readText())?.value}", lent.containsMatchIn(f.readText()))
        assertEquals("Walk-in customer", StringsFiles.text("values", "hudhud_walk_in"))
        assertEquals("Voided", StringsFiles.text("values", "hudhud_voided"))
        assertEquals("Aam gahak", StringsFiles.text("values-b+ur+Latn", "hudhud_walk_in"))
        for (folder in StringsFiles.folders) for (key in listOf("hudhud_walk_in", "hudhud_voided", "hudhud_cash_out", "hudhud_name_refused"))
            assertTrue("$folder $key", StringsFiles.text(folder, key).isNotBlank())
    }

    /** BC-2790 (23 Dec 2026): voiding a RETURN told the counter "Sale voided" on the phone and on the computer. */
    @Test
    fun `a voided return is said as a return on both counters`() {
        for ((path, refusal) in listOf(
            "app/src/main/java/com/innovation313/roshankhata/CounterSaleActivity.kt" to "returnVoidRefusal(",
            "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/CounterSalePane.kt" to "returnVoidRefusal("
        )) {
            val told = java.io.File(StringsFiles.root, path).readText().substringAfter(refusal).substringBefore("pos_return_void_shift_closed")
            assertTrue(path, "audit_return_voided" in told)
            assertFalse(path, Regex("\\bpos_voided\\b").containsMatchIn(told))
        }
        for (folder in StringsFiles.folders)
            assertFalse(folder, StringsFiles.text(folder, "audit_return_voided") == StringsFiles.text(folder, "audit_sale_voided"))
    }

    @Test
    fun `the button and the form it opens say the same words`() {
        for (folder in StringsFiles.folders) for ((form, button) in listOf("you_gave" to "i_gave", "you_got" to "i_got")) {
            assertEquals("$folder $form", StringsFiles.text(folder, button).lowercase(), StringsFiles.text(folder, form).lowercase())
        }
    }

    @Test
    fun `Roman Urdu writes maine, one word`() {
        val roman = StringsFiles.all("values-b+ur+Latn")
        assertEquals("Maine Diya", roman["i_gave"])
        assertEquals("Maine Liya", roman["i_got"])
        for ((key, text) in roman) assertFalse("$key: $text", Regex("\\bmain ne\\b", RegexOption.IGNORE_CASE).containsMatchIn(text))
        assertTrue(roman.getValue("party_entries_hint").contains("Maine Diya"))
    }
}
