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
        "pdf_rep_total_gave", "pdf_rep_total_got", "pdf_rep_col_gave", "pdf_rep_col_got", "entry_header_gave", "entry_header_got"
    )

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
