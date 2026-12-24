package com.innovation313.roshankhata

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.innovation313.roshankhata.data.AndroidWords
import com.innovation313.roshankhata.data.Automations
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.ReminderLog
import com.innovation313.roshankhata.data.ShopCalendar
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.refresh
import com.innovation313.roshankhata.ui.Format
import java.util.concurrent.TimeUnit

/**
 * The automations on the phone (31 Oct 2026, [Automations]): once an hour, whatever is due by the owner's
 * hours is said as a notification whose tap opens the place to act — Follow-up with its reminder queue
 * started, Close the day, a low-stock order draft, last month's Khata Report, Expiry. Hourly so each comes
 * near its hour without asking Android for exact alarms; [Automations.due] says each at most once a day (the
 * month's once a month), late rather than twice. No network: everything is read from the open shop's book.
 * A helper's read-only phone says nothing (the book is the owner's, as [ReminderWorker] keeps it).
 */
class AutomationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = com.innovation313.roshankhata.ui.AppLanguage.context(applicationContext)
        if (ViewerMode.isOn(ctx)) return Result.success()
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return Result.success()
        Currency.refresh(ctx)
        ShopCalendar.refresh(ctx)
        ensureChannel(ctx)
        // The owner blocked this one channel: nothing he could see, so nothing is marked as said (22 Dec 2026, H3-20);
        // the daily sweep then speaks of the cheques and the expiry itself.
        if (!canSpeak(ctx)) return Result.success()
        dropStaleDailyNotices(ctx)
        // The shop this run is about, read ONCE before the book is opened (24 Nov 2026, stage 4, BC-NEW): the said-marks
        // and the notice's shop were read from the active shop later, so a switch in between wrote one shop's notices
        // under another's name. A switch while the book opens ends the run; the next hour's run is that shop's own.
        val shop = com.innovation313.roshankhata.data.Businesses.active(ctx).id
        val dao = KhataDatabase.get(ctx).khataDao()
        if (com.innovation313.roshankhata.data.Businesses.active(ctx).id != shop) return Result.success()
        com.innovation313.roshankhata.ui.ZoneNote.followDueDays(ctx)
        dropSettled(ctx, dao)
        // L96 (8 Nov 2026 review): the words come from ctx, but DateWords reads the default locale — a phone in English
        // with the app in Urdu said last month's name in English. The default follows the app's language for this run.
        val previous = java.util.Locale.getDefault()
        runCatching { java.util.Locale.setDefault(ctx.resources.configuration.locales[0]) }
        val notices = try { runCatching {
            Automations.noticesDue(
                dao, AndroidAutomationSettings(ctx, shop), AndroidWords(ctx),
                money = { Format.moneyLtr(it) },
                date = { Format.dateIn("d MMM", it) },
                monthName = { DateWords.format("MMMM yyyy", it) },
                remindedToday = ReminderLog.openedToday(ctx),
                radar = com.innovation313.roshankhata.ui.RadarUi.on(ctx),
                onFailed = { _, e -> noteFailed(ctx, e) }
            )
        }.onFailure { if (it !is kotlinx.coroutines.CancellationException) noteFailed(ctx, it) }.getOrDefault(emptyList()) } finally { java.util.Locale.setDefault(previous) }
        // Still the same shop after the reading? Else these are another shop's figures and nothing is said.
        if (com.innovation313.roshankhata.data.Businesses.active(ctx).id != shop) return Result.success()
        notices.forEach { post(ctx, it, shop) }
        return Result.success()
    }

    /**
     * A notice whose figures could not be read (23 Dec 2026, BC-3205: it never came and left no trace anywhere): in the
     * phone's own record, which Report a Problem can carry. Once a day, for the worker tries again every hour and the
     * record keeps only a few.
     */
    private fun noteFailed(ctx: Context, e: Throwable) {
        val day = System.currentTimeMillis() / 86_400_000L // 24 h on purpose
        if (failedDay == day) return
        failedDay = day
        com.innovation313.roshankhata.data.CrashLog.record(ctx, e)
    }

    /** Milliseconds until the working day ends (04:00, DayCloseMath.businessDayOf's line), at least an hour. */
    private fun untilDayEnds(now: Long = System.currentTimeMillis()): Long {
        val c = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            if (get(java.util.Calendar.HOUR_OF_DAY) >= 4) add(java.util.Calendar.DAY_OF_YEAR, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 4); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        return maxOf(60L * 60 * 1000, c.timeInMillis - now)
    }

    /**
     * Android 7.x has no setTimeoutAfter (API 26): a day's notice posted before the working day began (04:00) is taken
     * down here, on the hourly run (8 Nov 2026 review, m70). Newer Androids time them out themselves.
     */
    private fun dropStaleDailyNotices(ctx: Context) {
        if (android.os.Build.VERSION.SDK_INT >= 26) return
        runCatching {
            val now = System.currentTimeMillis()
            val dayStart = com.innovation313.roshankhata.data.DayMath.startOfDay(now)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val dailyIds = Automations.Kind.values().filter { !it.monthly }.map { ID_BASE + it.ordinal } + ID_ROUTINE
            nm.activeNotifications.filter { it.id in dailyIds && it.postTime < dayStart }.forEach { nm.cancel(it.id) }
        }
    }

    /**
     * A cheque cleared or a batch written off after its notice was given takes the notice with it (22 Dec 2026, H3-17), by
     * the count the daily sweep and the bell go by. A count that cannot be read takes nothing down.
     */
    private suspend fun dropSettled(ctx: Context, dao: com.innovation313.roshankhata.data.KhataDao) {
        val due = runCatching { com.innovation313.roshankhata.data.LedgerAlerts.dueCounts(dao) }.getOrNull() ?: return
        val shade = NotificationManagerCompat.from(ctx)
        if (due.cheques == 0) runCatching { shade.cancel(ID_BASE + Automations.Kind.CHEQUES.ordinal) }
        if (due.expiring == 0) runCatching { shade.cancel(ID_BASE + Automations.Kind.EXPIRY.ordinal) }
        // The morning's one notice goes when nothing on the day's list waits any more; read only while it hangs there.
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (runCatching { nm.activeNotifications.any { it.id == ID_ROUTINE } }.getOrDefault(false)) {
            val day = runCatching { com.innovation313.roshankhata.data.HomeRoutine.day(ctx, dao) }.getOrNull()
            if (day != null && com.innovation313.roshankhata.data.RoutineWords.attention(day) == 0) runCatching { shade.cancel(ID_ROUTINE) }
        }
    }

    /**
     * What the notice says. The closing summary and the month's report are figures of the whole shop: on a phone whose
     * user may not see the reports (a counter with a cashier or nobody signed in) the notice only says to open the app
     * (22 Dec 2026, H4-13).
     */
    private fun bodyOf(ctx: Context, n: Automations.Notice): String =
        if ((n.kind == Automations.Kind.DAY_END || n.kind == Automations.Kind.MONTH) &&
            !com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)
        ) ctx.getString(R.string.notif_open_to_see) else n.body

    private fun post(ctx: Context, n: Automations.Notice, shop: Long) {
        val body = bodyOf(ctx, n)
        // The morning's one notice opens the day's list; one of its own opens its prepared place.
        val (target, args) = if (n.parts.isNotEmpty()) AlertsActivity::class.java to Bundle() else doorOf(n.kind)
        // Through the gate, as every reminder goes: the lock first, Home under it, the place on top. Not
        // CLEAR_TASK (3 Nov 2026 audit, M16): it wiped a half-rung ticket or a half-typed entry under it. The
        // shop the notice is about rides along (M19): a tap after a switch asks which shop first.
        val intent = Intent(ctx, GateActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN, target.name)
            .putExtra(MainActivity.EXTRA_OPEN_ARGS, args)
            .putExtra(MainActivity.EXTRA_OPEN_BUSINESS, shop)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val id = if (n.parts.isNotEmpty()) ID_ROUTINE else ID_BASE + n.kind.ordinal
        val pending = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(ContextCompat.getColor(ctx, R.color.brand_green))
            .setContentTitle(n.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            // Names and cash stay off the lock screen (3 Nov 2026 audit, M22): its public face is the title alone.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(ctx, CHANNEL_ID).setSmallIcon(R.drawable.ic_stat_notify)
                    .setColor(ContextCompat.getColor(ctx, R.color.brand_green)).setContentTitle(n.title).build()
            )
            // A day's notice is gone with its working day (04:00): yesterday's "to collect" is not today's (M21).
            // The month's stays three days (22 Dec 2026, H3-17).
            .setTimeoutAfter(if (n.kind.monthly) MONTH_STAYS_MS else untilDayEnds())
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission taken back between the check and the post.
        }
    }

    companion object {
        /** The day a failed reading was last written down (noteFailed), in this process. */
        @Volatile private var failedDay = -1L

        private const val CHANNEL_ID = "automations"
        private const val WORK_NAME = "automations_hourly"
        /** Clear of ReminderWorker's bands (1001-4999). */
        private const val ID_BASE = 6001
        /** The morning's one notice; clear of the kinds' own ids. */
        private const val ID_ROUTINE = 6050
        private const val MONTH_STAYS_MS = 3L * 24 * 60 * 60 * 1000 // 24 h on purpose

        /** The ids these notices are given under, for a shop switch that takes them down. */
        internal val IDS: List<Int> get() = Automations.Kind.values().map { ID_BASE + it.ordinal } + ID_ROUTINE

        /** The place an automation prepares: its notice's tap and its step on the day's list (AlertsActivity) open the same. */
        internal fun doorOf(kind: Automations.Kind): Pair<Class<out android.app.Activity>, Bundle> {
            val args = Bundle()
            val target = when (kind) {
                Automations.Kind.COLLECT -> { args.putBoolean(FollowUpActivity.EXTRA_START_QUEUE, true); FollowUpActivity::class.java }
                // The cheque list itself; the flag only keeps its first-open sheet out of the way of what the owner came for.
                Automations.Kind.CHEQUES -> { args.putBoolean(ChequesActivity.EXTRA_FROM_NOTICE, true); ChequesActivity::class.java }
                Automations.Kind.DAY_END -> { args.putBoolean(CashbookActivity.EXTRA_CLOSE_DAY, true); CashbookActivity::class.java }
                Automations.Kind.REORDER -> { args.putBoolean(OrdersActivity.EXTRA_START_LOW, true); OrdersActivity::class.java }
                Automations.Kind.MONTH -> {
                    // The month the notice is about, fixed now: a tap next week still opens that month.
                    val (from, to) = Automations.lastMonth(System.currentTimeMillis())
                    args.putLong(LedgerReportActivity.EXTRA_FROM, from); args.putLong(LedgerReportActivity.EXTRA_TO, to)
                    LedgerReportActivity::class.java
                }
                Automations.Kind.EXPIRY -> ExpiringActivity::class.java
            }
            return target to args
        }

        /** False when the owner blocked this channel in the phone's settings; one not made yet is not blocked. */
        internal fun canSpeak(ctx: Context): Boolean =
            NotificationManagerCompat.from(ctx).getNotificationChannelCompat(CHANNEL_ID)?.importance != NotificationManagerCompat.IMPORTANCE_NONE

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, ctx.getString(R.string.auto_title), NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { description = ctx.getString(R.string.auto_help) }
                )
            }
        }

        /** Idempotent: safe on every launch. */
        fun schedule(ctx: Context) {
            val request = PeriodicWorkRequestBuilder<AutomationWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request) // UPDATE: a changed interval or constraint reaches installed phones (3 Nov 2026 audit, L17)
        }
    }
}

/** The automations' switches, hours and "last said" marks on this phone ([Automations.Settings]). */
class AndroidAutomationSettings(
    context: Context,
    /** The shop the said-marks belong to; a background run passes the one it captured before opening the book. */
    private val shop: Long = com.innovation313.roshankhata.data.Businesses.active(context.applicationContext).id
) : Automations.Settings {
    private val prefs = context.applicationContext.getSharedPreferences("automations", Context.MODE_PRIVATE)
    override fun isOn(kind: Automations.Kind) = prefs.getBoolean("on_${kind.key}", true)
    override fun hour(kind: Automations.Kind) = prefs.getInt("hour_${kind.key}", kind.defaultHour)
    // When each was last said, per shop (3 Nov 2026 audit, M19): one mark for the phone meant a shop opened later
    // that day never heard its own notices. The switches and hours stay the phone's.
    private fun saidKey(kind: Automations.Kind) = "said_${kind.key}_b$shop"
    override fun lastSaid(kind: Automations.Kind): Long? =
        if (prefs.contains(saidKey(kind))) prefs.getLong(saidKey(kind), 0L) else null
    private val app = context.applicationContext
    /** The lock asks before the app opens, so the shade gives counts only (H3-07); a status that cannot be read is taken as locked. */
    override val countsOnly: Boolean get() = runCatching { com.innovation313.roshankhata.data.AppLock.required(app) }.getOrDefault(true)
    override fun setSaid(kind: Automations.Kind, stamp: Long) { prefs.edit().putLong(saidKey(kind), stamp).apply() }
    fun setOn(kind: Automations.Kind, on: Boolean) { prefs.edit().putBoolean("on_${kind.key}", on).apply() }
    fun setHour(kind: Automations.Kind, hour: Int) { prefs.edit().putInt("hour_${kind.key}", hour.coerceIn(0, 23)).apply() }
}
