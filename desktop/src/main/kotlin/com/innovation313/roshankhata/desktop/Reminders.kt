package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.LedgerAlerts
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import java.awt.SystemTray
import java.awt.TrayIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.imageio.ImageIO

/**
 * The phone's ReminderWorker on the computer (20 Oct): once a day, what the
 * bell holds (cheques due, plans whose day has come, stock expiring, bills)
 * and a backup older than a week are said out loud as a Windows
 * notification from the tray, so the owner hears of them without opening
 * the bell. One notification per day, never one per item; nothing when
 * there is nothing to say. Everything is computed from the local book;
 * no network. On a computer without a tray (rare on Windows) it says nothing.
 */
object Reminders {

    const val BACKUP_WEEK_MS = 7L * 24 * 60 * 60 * 1000

    private var tray: TrayIcon? = null

    /** The tray icon, made on first use and kept while the app runs. Null where Windows gives no tray. */
    private fun icon(title: String): TrayIcon? {
        tray?.let { return it }
        if (!SystemTray.isSupported()) return null
        return runCatching {
            val img = Reminders::class.java.getResourceAsStream("/roshan_khata_icon.png")!!.use { ImageIO.read(it) }
            TrayIcon(img, title).apply {
                isImageAutoSize = true
                // A click on the icon or on its notification: the place the last notification named (Automations).
                addActionListener { onClick?.let { java.awt.EventQueue.invokeLater(it) } }
            }.also { SystemTray.getSystemTray().add(it); tray = it }
        }.getOrNull()
    }

    /** Takes the icon off the tray; called when the window closes so nothing of the app lingers. */
    fun remove() {
        tray?.let { t -> runCatching { SystemTray.getSystemTray().remove(t) } }
        tray = null
    }

    /** What a click on the tray does now: the last automation's page (null: nothing). */
    @Volatile private var onClick: (() -> Unit)? = null

    /**
     * A Windows notification [title] / [text]; a click on it runs [open] (the automations' page), if given. False when
     * there is no icon to show it from: nobody saw it, and it is not to be marked as said (23 Dec 2026, BC-3214).
     */
    fun show(appName: String, title: String, text: String, open: (() -> Unit)? = null): Boolean {
        val t = icon(appName) ?: return false
        // Each notice's own click, none for one that names no page (3 Nov 2026 audit, M19): the daily notice took
        // whichever automation's page came last.
        onClick = open
        java.awt.EventQueue.invokeLater { runCatching { t.displayMessage(title, text, TrayIcon.MessageType.INFO) } }
        return true
    }

    /** A shop switch: the notices said were the other shop's, and a click no longer opens its page (M19). */
    fun forgetClick() { onClick = null }

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())

    /**
     * Today's reminder, once, in one notification: the alerts' titles, then
     * the backup nudge when the newest copy is over a week old or there is
     * none (two notices back to back from one tray icon could leave only the
     * second, 22 Dec 2026). [prefs] remembers the day, for each shop, so a second opening
     * of the app the same day says nothing again.
     */
    fun daily(prefs: AppPrefs, words: Words, alerts: List<LedgerAlerts.Alert>, lastBackupAt: Long?, businessId: Long = 1L, open: (() -> Unit)? = null) {
        val day = today()
        // Nobody could see it without a tray: the day is not used up.
        if (prefs.remindedDay(businessId) == day || !SystemTray.isSupported()) return
        val appName = words.text(W.app_name)
        val (title, text) = dailyNotice(words, trayRows(alerts, prefs.hasPin()), lastBackupAt) ?: return
        if (show(appName, title, text, open)) prefs.setRemindedDay(day, businessId)
    }

    /** The bell's rows as the tray says them: their titles (no name is in one); with App Lock on, not the cash gap, whose title is an amount (H3-07). */
    internal fun trayRows(alerts: List<LedgerAlerts.Alert>, locked: Boolean): List<String> =
        alerts.filter { !locked || it.kind != LedgerAlerts.Kind.CASHFLOW }.map { it.title }

    /** The daily notice's title and text, or null when there is nothing to say. */
    internal fun dailyNotice(words: Words, alerts: List<String>, lastBackupAt: Long?, now: Long = System.currentTimeMillis()): Pair<String, String>? {
        val lines = alerts.take(4) + (if (alerts.size > 4) listOf("+${alerts.size - 4}") else emptyList())
        val old = lastBackupAt == null || now - lastBackupAt > BACKUP_WEEK_MS
        if (lines.isEmpty() && !old) return null
        val title = words.text(if (lines.isEmpty()) W.notif_backup_title else W.home_today)
        return title to (lines + (if (old) listOf(backupLine(words, lastBackupAt)) else emptyList())).joinToString("\n")
    }

    /** What an old or missing backup is said as: a book never backed up is not told of a week since its last one. */
    internal fun backupLine(words: Words, lastBackupAt: Long?): String =
        words.text(if (lastBackupAt == null) W.summary_backup_never else W.notif_backup_body_pc)
}
