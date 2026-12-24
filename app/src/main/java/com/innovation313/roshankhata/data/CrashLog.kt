package com.innovation313.roshankhata.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File

/**
 * When the app dies, the reason is written down — on the phone, nowhere else.
 *
 * "The app closed by itself" is a report that cannot be fixed. The stack trace
 * that was on the screen for a millisecond is the entire difference between
 * guessing and knowing, so it is saved to the app's private files the moment
 * a crash happens, before the process is allowed to end.
 *
 * What this deliberately is NOT: a crash reporter. Nothing is uploaded, ever.
 * The record sits on the phone until the owner opens Report a Problem, where
 * the latest one is placed into the email body they can read in full before
 * sending — the same rule as the rest of that screen: no second, silent
 * channel. An owner who never reports is never phoned home about.
 */
object CrashLog {

    private const val KEEP = 5
    private const val DIR = "crashlogs"
    private const val KEY_NOTED = "last_exit_noted"

    /** Install once, from the Application. Chains to the system handler. */
    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                write(context, thread, throwable)
            } catch (_: Exception) {
                // The recorder must never make the crash worse.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /**
     * A failure the app survived (23 Oct 2026: a background save that threw,
     * see AppFailures) written down the same way, so Report a Problem can
     * still carry it. Never throws.
     */
    fun record(context: Context, e: Throwable) {
        try {
            write(context, Thread.currentThread(), e)
        } catch (_: Exception) {
        }
    }

    private fun write(context: Context, thread: Thread, e: Throwable) {
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        // L95 (8 Nov 2026 review): ENGLISH digits, so the names sort the same on an Arabic or Farsi phone.
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ENGLISH).format(java.util.Date())
        File(dir, "crash-$stamp.txt").writeText(buildString {
            appendLine("Time: $stamp")
            appendLine("Thread: ${thread.name}")
            appendLine("App: ${com.innovation313.roshankhata.BuildConfig.VERSION_NAME} (${com.innovation313.roshankhata.BuildConfig.VERSION_CODE})")
            appendLine("Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            appendLine()
            // Each message cleaned (3 Nov 2026 audit, L25): a record goes out with Report a Problem, and a message can
            // carry what was typed — a phone number, an amount, a name in a path.
            appendLine(LogText.trace(e))
        })
        prune(dir)
    }

    private fun prune(dir: File) {
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(KEEP)?.forEach { it.delete() }
    }

    /** One past exit of the app's process, as the system reports it (H5-07). */
    internal data class ExitRow(val reason: Int, val time: Long, val importance: Int)

    /** The three exits that leave no stack trace in [write]: a freeze, a native crash and the system's low-memory kill. */
    internal fun exitName(reason: Int): String? = when (reason) {
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        else -> null
    }

    /** Those of [rows] worth a note and newer than the last one noted ([after], a time in ms). */
    internal fun toNote(rows: List<ExitRow>, after: Long): List<ExitRow> =
        rows.filter { exitName(it.reason) != null && it.time > after }

    /** Reason, time, importance. No trace and no system description: either could carry what was typed. */
    internal fun exitText(r: ExitRow): String = buildString {
        appendLine("Exit: ${exitName(r.reason)}")
        appendLine("Time: " + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ENGLISH).format(java.util.Date(r.time)))
        appendLine("Importance: ${r.importance}")
    }

    /**
     * Freezes and system kills leave no record (22 Dec 2026, H5-07): the crash handler never runs for them. On Android 11+
     * the system keeps the last exits of the process; the newest few that were an ANR, a native crash or a low-memory
     * kill, and are newer than the last one noted, are written to the same folder (exit-<time>.txt) and under the same
     * KEEP. Does disk work: call it off the main thread (from the Application's background start-up). Never throws.
     */
    fun noteExits(context: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val rows = am.getHistoricalProcessExitReasons(null, 0, 5).map { ExitRow(it.reason, it.timestamp, it.importance) }
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val last = dir.listFiles()
                ?.mapNotNull { Regex("""exit-(\d+)\.txt""").matchEntire(it.name)?.groupValues?.get(1)?.toLongOrNull() }
                ?.maxOrNull() ?: 0L
            // The last one noted is remembered apart (23 Dec 2026, BC-3217): its note may have been pushed out by newer
            // records, and the same old freeze was then written again with today's date, as the week's newest. Each note is
            // dated by its exit.
            val prefs = context.applicationContext.getSharedPreferences(DIR, Context.MODE_PRIVATE)
            val seen = maxOf(last, prefs.getLong(KEY_NOTED, 0L))
            for (r in toNote(rows, seen).sortedBy { it.time }) {
                File(dir, "exit-${r.time}.txt").apply { writeText(exitText(r)); setLastModified(r.time) }
                prefs.edit().putLong(KEY_NOTED, r.time).apply()
            }
            prune(dir)
        } catch (_: Exception) {
            // The recorder must never make anything worse.
        }
    }

    /**
     * The newest crash record from the last week, trimmed to fit an email
     * body, or null when there is nothing to tell.
     */
    fun latestText(context: Context, maxChars: Int = 3500): String? {
        val dir = File(context.filesDir, DIR)
        val newest = dir.listFiles()?.maxByOrNull { it.lastModified() } ?: return null
        if (System.currentTimeMillis() - newest.lastModified() > 7L * 24 * 60 * 60 * 1000) {
            return null
        }
        val text = runCatching { newest.readText() }.getOrNull() ?: return null
        return if (text.length <= maxChars) text else text.take(maxChars) + "\n… (trimmed)"
    }
}
