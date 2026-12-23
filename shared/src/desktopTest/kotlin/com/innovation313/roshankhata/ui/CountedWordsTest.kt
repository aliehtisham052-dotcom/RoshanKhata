package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** One of a thing is said as one (BC-2889, 23 Dec 2026): the bell said "1 items low on stock". */
class CountedWordsTest {

    @Test
    fun `one item, one person, one supplier`() {
        val en = desktopWords(Locale.ENGLISH)
        assertEquals("1 item is low on stock", en.plural(WP.na_low_stock, 1, 1))
        assertEquals("3 items low on stock", en.plural(WP.na_low_stock, 3, 3))
        assertEquals("1 person \u00b7 Rs 50 to collect", en.plural(WP.followup_people, 1, 1, "Rs 50"))
        assertEquals("Clear this bill of 1 item?", en.plural(WP.clear_ticket_ask, 1, 1))
        assertTrue("It has 1 item and" in en.plural(WP.ticket_found_text, 1, 1, "today"))
        assertTrue("\u0686\u06cc\u0632 \u06c1\u06d2" in desktopWords(Locale.forLanguageTag("ur")).plural(WP.ticket_found_text, 1, 1, "x"))
    }

    /** The counted English strings that are still one string, each never shown for one, or low on the list. A new one fails. */
    @Test
    fun `no new counted sentence is a single string`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }
        val text = File(root, "app/src/main/res/values/strings.xml").readText()
        val counted = Regex("%(?:\\d\\$)?[sd] (?:\\w+ )?(?:entries|customers|lines|items|days|bags|bills|cheques|people|suppliers|photos|rows|products|invoices|orders|payments|reminders)\\b")
        val found = Regex("<string name=\"(\\w+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL).findAll(text)
            .filter { counted.containsMatchIn(it.groupValues[2]) && !it.groupValues[1].startsWith("hudhud_") }.map { it.groupValues[1] }.toSortedSet()
        assertEquals(sortedSetOf<String>(), (found - LEFT).toSortedSet())
    }

    private val LEFT = setOf(
        // Never one: fixed windows of 7 to 90 days, and a backup a week old or more.
        "cf_days", "na_backup", "na_tag_days", "pdf_insp_sum_expiring", "pdf_insp_batch_expiry_note", "entry_due_in_days", "srep_dead_help",
        // Two or more counts in one sentence, or seen once in a while: on the list of low ones (w23/wp21_REPORT.md).
        "restore_warning_message", "business_delete_confirm_body", "business_delete_confirm_body_pc", "products_import_plan", "products_import_clash", "products_imported",
        "products_labels_assign", "stock_valuation_known", "merge_preview", "merge_changed", "merge_written_twice", "merge_cheque_bounced", "merge_cheque_taken_back", "merge_done",
        "merge_returned_twice", "na_sync_conflict"
    )
}
