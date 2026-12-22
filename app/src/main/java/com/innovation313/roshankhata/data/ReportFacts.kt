package com.innovation313.roshankhata.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What a problem report says about the app's own state, beside its version and the phone (22 Dec 2026, H5-07): enough to
 * answer "it closed by itself", and nothing of the book. No name, number or amount has a way in: the
 * text is put together from these seven values alone, how many entries the book has as a bare count (H5-07b, the owner's
 * yes 22 Dec 2026), the shop type only as the app's own key for it (a shop type the
 * owner wrote himself is "OTHER", never his words). Plain Kotlin; [ProblemReport] reads the values.
 */
object ReportFacts {

    fun text(schema: Int, freeBytes: Long?, language: String, tradeKey: String?, lastBackupAt: Long, liveSync: Boolean?, entries: Int? = null): String =
        listOf(
            "Book format: $schema",
            "Free storage: " + (freeBytes?.let { "${it / (1024 * 1024)} MB" } ?: "not known"),
            "App language: $language",
            "Shop type: " + when {
                tradeKey.isNullOrBlank() -> "not chosen"
                KEY.matches(tradeKey.trim()) -> tradeKey.trim()
                else -> "OTHER"
            },
            "Last backup: " + if (lastBackupAt > 0L) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(lastBackupAt)) else "never",
            "Live sync: " + when (liveSync) { true -> "on"; false -> "off"; null -> "not known" },
            "Entries: " + (entries ?: "not known")
        ).joinToString("\n")

    /** One of the app's own shop-type keys as they are written: AGRI, MOBILE_SHOP. */
    private val KEY = Regex("[A-Z][A-Z_]{1,29}")
}
