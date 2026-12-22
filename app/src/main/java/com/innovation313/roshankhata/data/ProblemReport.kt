package com.innovation313.roshankhata.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.innovation313.roshankhata.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Letting the owner tell us something is wrong.
 *
 * Without this, a shopkeeper who hits a bug has exactly two options: uninstall,
 * or leave one star. Neither tells us what broke, and the second is permanent.
 * A route straight to the developer costs them thirty seconds and costs us
 * nothing — and it is the only way we ever hear about the bug that made them
 * stop trusting the app.
 *
 * WHAT THIS SENDS: the app version, the phone, the Android version and the
 * app's own state ([ReportFacts]). That is what turns "it crashed" into something fixable.
 *
 * WHAT THIS NEVER SENDS: a single customer name, phone number, or balance. The
 * ledger is the most private thing this app holds — a record of who owes whom,
 * in a business where that is nobody else's affair. It does not leave the phone
 * to help us debug. If a bug cannot be found without it, the bug stays unfound.
 *
 * The email is composed in the owner's own mail app, so they see exactly what
 * is being sent and can delete any of it before it goes. Nothing is transmitted
 * behind their back.
 */
object ProblemReport {

    const val SUPPORT_EMAIL = "innovation313.support@gmail.com"

    /**
     * Technical context, and nothing else.
     *
     * Every line here describes the SOFTWARE or the DEVICE. Not one describes
     * the business, the customers, or the money.
     */
    fun deviceContext(): String = buildString {
        appendLine("---")
        appendLine("App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("---")
    }

    /**
     * [deviceContext] with the app's own state ([ReportFacts], 22 Dec 2026): book format, free storage, language, shop
     * type, last backup, live sync, and how many entries the book has (the count alone, H5-07b). Read off the main thread; what cannot be read is "not known", never a failure.
     */
    suspend fun fullContext(context: Context): String = withContext(Dispatchers.IO) {
        val app = context.applicationContext ?: context
        val sync = runCatching { LiveSync.state(KhataDatabase.get(app).syncSql()).on }.getOrNull()
        deviceContext().trimEnd().removeSuffix("---") + ReportFacts.text(
            schema = KHATA_DB_VERSION,
            freeBytes = runCatching { app.filesDir.usableSpace }.getOrNull(),
            language = context.resources.configuration.locales[0].toLanguageTag(),
            tradeKey = runCatching { BusinessProfile.trade(app) }.getOrNull(),
            lastBackupAt = runCatching { BackupReminder.lastBackupAt(app) }.getOrDefault(0L),
            liveSync = sync,
            entries = runCatching { KhataDatabase.get(app).khataDao().totalEntryCount() }.getOrNull()
        ) + "\n---\n"
    }

    fun compose(context: Context, subject: String, body: String): Intent {
        return Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
    }
}
