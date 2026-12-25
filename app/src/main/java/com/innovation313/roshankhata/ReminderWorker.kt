package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.refresh

import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.openOther

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.data.Digits

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.innovation313.roshankhata.data.BackupReminder
import com.innovation313.roshankhata.data.Businesses
import com.innovation313.roshankhata.data.SweepRule
import com.innovation313.roshankhata.data.ChequeStatus
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.DriveBackup
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.AlertNotes
import com.innovation313.roshankhata.data.KhataDatabase
import java.util.Calendar
import java.util.concurrent.TimeUnit
import com.innovation313.roshankhata.ui.dot

/**
 * A once-a-day sweep over what the owner already trusts the app to know:
 * pending cheques past their written date, payment plans whose agreed day has
 * arrived, stock inside its 60-day expiry window, and the week-old backup
 * nudge. Everything is computed on the phone from the local database — no
 * server, no network, and nothing fires unless there is genuinely something
 * to say. One notification per topic, never one per item, so a busy week
 * cannot turn the shade into spam.
 */
class ReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // The app's language, not the phone's: on Android 12 and lower the
        // application context keeps the phone's (23 Oct review, R10).
        val ctx = com.innovation313.roshankhata.ui.AppLanguage.context(applicationContext)
        Currency.refresh(ctx) // notifications print money; wear the shop's sign
        com.innovation313.roshankhata.data.ShopCalendar.refresh(ctx)
        // A helper's read-only phone holds a copy, not the book. Reminders
        // are the owner's to send, from the phone that keeps the book.
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(ctx)) return Result.success()
        // Notifications off is the owner's "no" to being told things — not to the automatic backup
        // (21 Oct 2026, the critical review: with notifications off, the Drive backup never ran).
        val canNotify = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        if (canNotify) ensureChannel(ctx)

        // The shop, then its book: the backup and its bell notes are this shop's (23 Oct 2026, the review).
        val businessId = com.innovation313.roshankhata.data.Businesses.active(ctx).id
        val dao = KhataDatabase.get(ctx).khataDao()
        com.innovation313.roshankhata.ui.ZoneNote.followDueDays(ctx) // before a day is counted as due

        // Automatic backup last, and as a job of its own (22 Dec 2026, audit D-06): the notices below need no network and
        // take a moment; an upload can take minutes and be cut short by the system. Offline, with it switched off or with
        // no account, there is none this run (the change-triggered backup waits for a network itself).
        val backupNext = com.innovation313.roshankhata.data.AutoBackup.online(ctx) && DriveBackup.autoBackup(ctx, businessId) &&
            com.innovation313.roshankhata.data.DriveAuth.accountName(ctx) != null
        try {
            // The owner said no to notifications (or has not said yes yet): the rest are notifications.
            if (canNotify) sweep(ctx, dao, businessId)
        } finally {
            if (backupNext) com.innovation313.roshankhata.data.AutoBackup.daily(ctx)
        }
        // With a backup on its way the nudge is that job's to give, after it: it may be needless by then.
        if (canNotify && !backupNext) nudge(ctx, dao, businessId)
        return Result.success()
    }

    /** The notices read from the phone's own books: cheques, plans and stock near expiry, the open shop's and the others'. */
    private suspend fun sweep(ctx: Context, dao: KhataDao, businessId: Long) {
        // The shop that is open: its own screens can show every one of these,
        // so each notification lands on the list it is about.
        val here = countDue(dao)
        // A count gone to nothing takes its notice with it (3 Nov 2026 audit, M21): yesterday's "2 cheques" stood.
        // Said by the Cheque reminders automation when it is on, with the amounts and who (the same sentence
        // the Expiry one fixed, M14: the daily sweep and the automation each said it); then the sweep's own
        // line is taken down too, so a notice posted before the owner turned the automation on does not stay. Only when
        // the automation has said it today or still will (22 Dec 2026, H3-06): a phone asleep through its hours heard neither.
        val automations = AndroidAutomationSettings(ctx, businessId)
        val canSpeak = AutomationWorker.canSpeak(ctx)
        val now = System.currentTimeMillis()
        val chequesByAutomation = com.innovation313.roshankhata.data.SweepRule
            .automationSpeaks(com.innovation313.roshankhata.data.Automations.Kind.CHEQUES, automations, now, canSpeak)
        cancelIfNone(ctx, ID_CHEQUES, if (chequesByAutomation) 0 else here.cheques)
        val expiryByAutomation = com.innovation313.roshankhata.data.SweepRule
            .automationSpeaks(com.innovation313.roshankhata.data.Automations.Kind.EXPIRY, automations, now, canSpeak)
        cancelIfNone(ctx, ID_PLANS, here.plans)
        cancelIfNone(ctx, ID_EXPIRY, if (expiryByAutomation) 0 else here.expiring)
        if (here.cheques > 0 && !chequesByAutomation) notify(
            ctx, ID_CHEQUES, AlertsActivity::class.java,
            ctx.getString(R.string.notif_cheques_title),
            Digits.quantity(ctx.resources, R.plurals.notif_cheques_body, here.cheques, here.cheques),
            business = businessId
        )
        if (here.plans > 0) notify(
            ctx, ID_PLANS, AlertsActivity::class.java,
            ctx.getString(R.string.notif_plans_title),
            Digits.quantity(ctx.resources, R.plurals.notif_plans_body, here.plans, here.plans),
            business = businessId
        )
        // Said by the 10:00 Expiry automation when it is on, with the batch and its day (M14: said twice before).
        if (here.expiring > 0 && !expiryByAutomation) notify(
            ctx, ID_EXPIRY, AlertsActivity::class.java,
            ctx.getString(R.string.notif_expiry_title),
            Digits.quantity(ctx.resources, R.plurals.notif_expiry_body, here.expiring, here.expiring),
            business = businessId
        )

        // EVERY OTHER SHOP. Until now the sweep saw only the open one, so a
        // cheque due in a shop the owner had not opened for a week passed in
        // silence — the money was the same money, the book was just closed.
        // Each shop is read through its own short-lived handle
        // (KhataDatabase.openOther) so the singleton the open screens use is
        // never disturbed, and closed again immediately.
        //
        // These notifications name the shop and open the business switcher,
        // not the cheque list: the cheque list can only ever show the shop
        // that is currently open, so sending the owner there would show them
        // the wrong book. Switching first is the step that actually helps.
        // The shop read once, at the start (3 Nov 2026 audit, L18): read again here, a switch during the upload
        // counted the old shop twice and the new one never.
        val openId = businessId
        for (biz in Businesses.list(ctx)) {
            if (biz.id == openId) continue
            // A shop whose file cannot be opened or read (a corrupt file, a
            // migration that is not written yet) must not take down the sweep
            // for the shops that CAN be read.
            var due: Due? = null
            var other: KhataDatabase? = null
            try {
                other = KhataDatabase.openOther(ctx, biz)
                if (other != null) due = countDue(other.khataDao())
            } catch (_: Exception) {
                due = null
            } finally {
                other?.close()
            }
            if (due == null) continue
            cancelIfNone(ctx, ID_CHEQUES_BUSINESS + biz.id.toInt(), due.cheques)
            cancelIfNone(ctx, ID_PLANS_BUSINESS + biz.id.toInt(), due.plans)
            cancelIfNone(ctx, ID_EXPIRY_BUSINESS + biz.id.toInt(), due.expiring)

            val shop = Businesses.displayName(ctx, biz)
                ?: Digits.string(ctx.resources, R.string.business_numbered, biz.id)
            if (due.cheques > 0) notify(
                ctx, ID_CHEQUES_BUSINESS + biz.id.toInt(), BusinessSwitchActivity::class.java,
                ctx.getString(R.string.notif_cheques_title),
                Digits.quantity(ctx.resources, 
                    R.plurals.notif_cheques_body_named, due.cheques, shop, due.cheques
                )
            )
            if (due.plans > 0) notify(
                ctx, ID_PLANS_BUSINESS + biz.id.toInt(), BusinessSwitchActivity::class.java,
                ctx.getString(R.string.notif_plans_title),
                Digits.quantity(ctx.resources, 
                    R.plurals.notif_plans_body_named, due.plans, shop, due.plans
                )
            )
            if (due.expiring > 0) notify(
                ctx, ID_EXPIRY_BUSINESS + biz.id.toInt(), BusinessSwitchActivity::class.java,
                ctx.getString(R.string.notif_expiry_title),
                Digits.quantity(ctx.resources, 
                    R.plurals.notif_expiry_body_named, due.expiring, shop, due.expiring
                )
            )
        }
    }

    /** Takes a notice down when what it counted is gone. */
    private fun cancelIfNone(ctx: Context, id: Int, count: Int) {
        if (count == 0) runCatching { NotificationManagerCompat.from(ctx).cancel(id) }
    }

    /** What one shop's book owes the owner's attention today. */
    private data class Due(val cheques: Int, val plans: Int, val expiring: Int)

    /**
     * The same three questions asked of ANY shop's book, open or not.
     *
     * Pulled out of doWork so the closed shops are judged by exactly the rule
     * the open one is, rather than a second copy that drifts from it.
     */
    private suspend fun countDue(dao: KhataDao): Due {
        // The bell's own rules (LedgerAlerts.dueCounts, 3 Nov 2026 audit, M14): the notice counted every dated bill
        // line as expiring — sold out, written off, years past — and plans with nothing left, so the bell it
        // opened showed none of it.
        val due = com.innovation313.roshankhata.data.LedgerAlerts.dueCounts(dao)
        return Due(due.cheques, due.plans, due.expiring)
    }

    companion object {
        private const val CHANNEL_ID = "reminders"
        private const val WORK_NAME = "daily_reminders"
        private const val ID_CHEQUES = 1001
        private const val ID_PLANS = 1002
        private const val ID_EXPIRY = 1003
        internal const val ID_BACKUP = 1004

        /**
         * Base for the per-business backup nudges. Well clear of the fixed ids
         * above so that adding a shop can never overwrite the cheque or expiry
         * notification — the id is the base plus the business's own number.
         */
        private const val ID_BACKUP_BUSINESS = 1100

        /**
         * The same idea for the other three topics, one band each so a shop's
         * cheque nudge can never overwrite its own expiry nudge, nor another
         * shop's. The gap of 1000 leaves far more room than any owner will
         * ever need shops.
         */
        private const val ID_CHEQUES_BUSINESS = 2000
        private const val ID_PLANS_BUSINESS = 3000
        private const val ID_EXPIRY_BUSINESS = 4000

        /** The open shop's own notices, for a shop switch that takes them down. */
        internal val OPEN_SHOP_IDS = listOf(ID_CHEQUES, ID_PLANS, ID_EXPIRY, ID_BACKUP)

        /** The notices given of shop [id] while another was open. */
        internal fun otherShopIds(id: Long): List<Int> =
            listOf(ID_CHEQUES_BUSINESS, ID_PLANS_BUSINESS, ID_EXPIRY_BUSINESS, ID_BACKUP_BUSINESS).map { it + id.toInt() }

        /**
         * The nudge's wording for the open shop.
         *
         * With one shop the plain sentence is right and naming it would be noise.
         * With several it is the only useful part: "your last backup" leaves the
         * owner unable to tell which book is unprotected, which is exactly the
         * confusion reported.
         */
        private fun backupBody(
            ctx: Context,
            businesses: List<Businesses.Business>,
            openId: Long
        ): String {
            if (businesses.size <= 1) return ctx.getString(R.string.notif_backup_body)
            val shop = businesses.firstOrNull { it.id == openId }
                ?.let { Businesses.displayName(ctx, it) }
                ?: Digits.string(ctx.resources, R.string.business_numbered, openId)
            return ctx.getString(R.string.notif_backup_body_named, shop)
        }

        internal fun notify(
            ctx: Context, id: Int, target: Class<*>, title: String, body: String,
            /** The shop the notice is about, when it opens that shop's own screen (3 Nov 2026 audit, M19). */
            business: Long? = null
        ) {
            // Through the gate, never straight to the screen. Opened directly, the
            // screen skipped App Lock (Backup, with Erase all data, opened with no
            // fingerprint) and stood alone in its task, so Back closed the app.
            // The gate checks the lock, the home screen opens, and the screen the
            // reminder is about opens on top of it: Back lands on the home screen.
            // Not CLEAR_TASK (3 Nov 2026 audit, M16): it wiped a half-rung ticket or a half-typed entry under it.
            val intent = Intent(ctx, GateActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN, target.name)
                .apply { if (business != null) putExtra(MainActivity.EXTRA_OPEN_BUSINESS, business) }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pending = PendingIntent.getActivity(
                ctx, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setColor(ContextCompat.getColor(ctx, R.color.brand_green))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setSilent(SweepRule.quiet(System.currentTimeMillis()))
                // A shop's name and counts only behind the lock (3 Nov 2026 audit, M22): its public face is the title.
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(
                    NotificationCompat.Builder(ctx, CHANNEL_ID).setSmallIcon(R.drawable.ic_stat_notify)
                        .setColor(ContextCompat.getColor(ctx, R.color.brand_green)).setContentTitle(title).build()
                )
                .build()
            try {
                NotificationManagerCompat.from(ctx).notify(id, notification)
            } catch (_: SecurityException) {
                // Permission revoked between the check and the post; nothing to do.
            }
        }

        /**
         * The weekly nudge. The same rule the home screen uses: data exists, and a week of silence since the last backup
         * (or never backed up at all). Given by the sweep, or after the daily backup by [DailyBackupWorker], so it goes
         * quiet once the uploads do their job.
         */
        internal suspend fun nudge(ctx: Context, dao: KhataDao, openId: Long) {
            val businesses = Businesses.list(ctx)

            // The open shop keeps the fuller rule, because its book can
            // actually be counted here.
            if (BackupReminder.isReminderDue(ctx, dao.totalEntryCount() > 0)) notify(
                ctx, ID_BACKUP, AlertsActivity::class.java,
                ctx.getString(R.string.notif_backup_title),
                backupBody(ctx, businesses, openId),
                business = openId
            )

            // Every other shop is asked only for its timestamp — opening each
            // database from a background worker to count entries is not worth
            // the risk. Without this a closed shop could sit unprotected for
            // months and never be mentioned, which is the whole reason the
            // owner asked. Each gets its own notification id so one shop's
            // nudge cannot replace another's.
            for (biz in businesses) {
                if (biz.id == openId) continue
                if (!BackupReminder.isLapsedBackup(ctx, biz.id)) continue
                val shop = Businesses.displayName(ctx, biz)
                    ?: Digits.string(ctx.resources, R.string.business_numbered, biz.id)
                // The switcher, not Backup (3 Nov 2026 audit, M20): Backup backs up the OPEN shop, so the shop
                // named here stayed unprotected while another was backed up.
                notify(
                    ctx, ID_BACKUP_BUSINESS + biz.id.toInt(), BusinessSwitchActivity::class.java,
                    ctx.getString(R.string.notif_backup_title),
                    ctx.getString(R.string.notif_backup_body_named, shop)
                )
            }
        }

        /** [body] under the open shop's name when there is more than one shop (22 Dec 2026, H3-19). */
        internal fun ofShop(ctx: Context, businessId: Long, body: String): String {
            val all = Businesses.list(ctx)
            if (all.size <= 1) return body
            val biz = all.firstOrNull { it.id == businessId } ?: return body
            return (Businesses.displayName(ctx, biz) ?: Digits.string(ctx.resources, R.string.business_numbered, businessId)) dot body
        }

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = ctx.getSystemService(NotificationManager::class.java)
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        ctx.getString(R.string.notif_channel_name),
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = ctx.getString(R.string.notif_channel_desc)
                    }
                )
            }
        }

        /** Idempotent: safe to call on every launch. */
        fun schedule(ctx: Context) {
            // No network needed (3 Nov 2026 audit, M17): the sweep's cheque, plan and expiry notices are read from
            // the book on the phone, and a phone offline for days heard none of them. Its backup checks for a
            // network itself ([AutoBackup.online]) and is skipped without one.
            val constraints = Constraints.Builder().build()

            val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                // The same wait at every launch: UPDATE counts it from the day the work was first asked for, so a newly
                // worked-out one would bring the first sweep forward each time the app opens.
                .setInitialDelay(BackupReminder.sweepFirstDelay(ctx), TimeUnit.MILLISECONDS)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    1, TimeUnit.HOURS
                )
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
            )
        }
    }
}

/**
 * The daily automatic backup, asked for by the sweep once its notices are out ([com.innovation313.roshankhata.data.AutoBackup.daily]).
 * If it is enabled, connected, due, and the ledger has changed, this uploads silently. Success is deliberately quiet: the
 * backup screen shows the new "last backup" time. Only a genuine failure is worth interrupting the owner. It is not
 * retried by itself: the next closing of the app and the next day's sweep ask again (22 Dec 2026, H1-11).
 */
class DailyBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = com.innovation313.roshankhata.ui.AppLanguage.context(applicationContext)
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(ctx)) return Result.success()
        val canNotify = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        if (canNotify) ReminderWorker.ensureChannel(ctx)
        // The shop, then its book: the backup and its bell notes are this shop's (23 Oct 2026, the review).
        val businessId = Businesses.active(ctx).id
        val dao = KhataDatabase.get(ctx).khataDao()
        // A backup that throws — the phone's storage full, the commonest real failure — is a failed backup, said as one.
        val result = try { DriveBackup.autoBackupIfDue(ctx, dao, businessId = businessId) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                com.innovation313.roshankhata.data.BackupMarks.driveFailed(ctx, businessId, DriveBackup.failureOf(e))
                DriveBackup.AutoResult.Failed(e)
            }
        when (result) {
            is DriveBackup.AutoResult.Failed -> {
                AlertNotes.backupFailed(ctx, businessId)
                if (canNotify) ReminderWorker.notify(
                    ctx, ReminderWorker.ID_BACKUP, AlertsActivity::class.java,
                    ctx.getString(R.string.notif_backup_failed_title),
                    ReminderWorker.ofShop(ctx, businessId, failedWords(ctx, result.cause)),
                    business = businessId
                )
            }
            is DriveBackup.AutoResult.OtherPhone ->
                // Not a failure to retry: another phone wrote this shop's
                // backup last, and only the owner may replace it. Said once
                // per occurrence; the backup screen explains and asks.
                if (DriveBackup.firstNoticeOf(ctx, result.conflict, businessId)) {
                    AlertNotes.otherPhone(ctx, businessId)
                    if (canNotify) ReminderWorker.notify(
                        ctx, ReminderWorker.ID_BACKUP, AlertsActivity::class.java,
                        ctx.getString(R.string.notif_backup_other_phone_title),
                        ReminderWorker.ofShop(ctx, businessId, ctx.getString(R.string.notif_backup_other_phone_body)),
                        business = businessId
                    )
                } else if (canNotify) ReminderWorker.nudge(ctx, dao, businessId)
            // Skipped or backed up: nothing to say of it; the weekly nudge where it is still due.
            else -> if (canNotify) ReminderWorker.nudge(ctx, dao, businessId)
        }
        return Result.success()
    }

    /** The reason, when it is one the owner can act on; else the notice's own sentence, as before. */
    private fun failedWords(ctx: Context, cause: Throwable?): String = when {
        cause is DriveBackup.Unreadable -> ctx.getString(R.string.backup_unreadable_body)
        cause is com.innovation313.roshankhata.data.BackupPassword.Unavailable -> ctx.getString(R.string.notif_backup_failed_body)
        else -> com.innovation313.roshankhata.data.DriveFailureWords.text(ctx, DriveBackup.failureOf(cause))
    }
}
