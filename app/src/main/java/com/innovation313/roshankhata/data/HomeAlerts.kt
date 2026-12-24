package com.innovation313.roshankhata.data

import android.content.Context
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.flow.first

/**
 * What needs the owner's eye today (6 Oct) — worked out on the phone from the
 * ledger itself; no server sends anything. Cheques due today, instalments due
 * or overdue, supplier bills due within three days, stock expiring within 60
 * days, a backup older than a week, and a short week in the cash-flow
 * outlook. Since 7 Oct also the two things the daily worker could only say
 * as a phone notification — an automatic backup that failed, a backup found
 * written by another phone — and, once per update, that the app is new.
 * Everything the owner is told lands here, so the bell is the one list.
 * Read-only.
 */
object HomeAlerts {

    enum class Kind { CHEQUE, PLAN, BILL, EXPIRING, STOCK, DRAWER, BACKUP, BACKUP_FAILED, BACKUP_OTHER_PHONE, CASHFLOW, UPDATED, SYNC, LATE }

    /** One row of the bell: what kind, a title, a quieter line under it, and an optional short tag ("Today", "Late", "Failed"). */
    data class Alert(val kind: Kind, val title: String, val sub: String, val tag: String? = null,
        /** Where the row opens when that is not its kind's own screen (a shop, the daily copies). */
        val door: Class<*>? = null)

    private const val DAY = 24L * 60 * 60 * 1000

    suspend fun compute(context: Context, dao: KhataDao, money: (Double) -> String): List<Alert> {
        val out = ArrayList<Alert>()
        // The ledger's own alerts come from :shared (LedgerAlerts, 20 Oct), so the
        // computer's bell says the same; the cash-flow gap still comes after backup.
        val sql = KhataDatabase.get(context).syncSql()
        val conflicts = runCatching { LiveSync.moneyConflicts(sql) }
        val syncOff = runCatching { LiveSync.offReason(sql) == LiveSync.OFF_RESTORED }
        val ledger = LedgerAlerts.compute(AndroidWords(context), dao, money, conflicts.getOrDefault(0), syncOff.getOrDefault(false),
            syncUnread = conflicts.isFailure || syncOff.isFailure)
            .map { a ->
                val kind = when (a.kind) {
                    LedgerAlerts.Kind.CHEQUE -> Kind.CHEQUE
                    LedgerAlerts.Kind.PLAN -> Kind.PLAN
                    LedgerAlerts.Kind.BILL -> Kind.BILL
                    LedgerAlerts.Kind.EXPIRING -> Kind.EXPIRING
                    LedgerAlerts.Kind.STOCK -> Kind.STOCK
                    LedgerAlerts.Kind.DRAWER -> Kind.DRAWER
                    LedgerAlerts.Kind.CASHFLOW -> Kind.CASHFLOW
                    LedgerAlerts.Kind.SYNC -> Kind.SYNC
                }
                Alert(kind, a.title, a.sub, a.tag)
            }
        out += ledger.filter { it.kind != Kind.CASHFLOW }
        if (Snapshots.unhealthySince(context) > 0L) out += Alert(Kind.BACKUP_FAILED, context.getString(R.string.na_copy_unhealthy),
            context.getString(R.string.na_copy_unhealthy_sub), context.getString(R.string.na_tag_failed))
        // What comes in and goes out of the shop is not a cashier's to read (H4-13), as on the reports themselves.
        val mayReadFigures = Access.can(Access.Permission.REPORTS)
        out += backupMarks(context)
        val parties = dao.partiesWithBalanceOnce()
        // Customers paying later than their habit, as a bell row like the computer's (8 Nov 2026, m44, the owner):
        // Home's own line and Follow-up use the same rule (FollowUpRank.lateByHabit); a named day ahead is not late.
        runCatching {
            val points = LedgerLines.owingOf(dao, parties)
            val promises = dao.observePromises().first().associate { it.partyId to it.due }
            FollowUpRank.lateCount(parties, points, promises)
        }.onFailure {
            // A read that failed is not "nobody is late" (23 Dec 2026, BC-3205), as the shelf's row has said since 24 Nov.
            out += Alert(Kind.LATE, context.getString(R.string.hudhud_read_failed), "", context.getString(R.string.na_tag_failed))
        }.getOrDefault(0).takeIf { it > 0 }?.let { late ->
            out += Alert(Kind.LATE, Digits.quantity(context.resources, R.plurals.home_paying_late, late, late), "")
        }
        // Backup, in order of urgency: another phone holds it, the automatic
        // one failed, or it is simply old. Each clears itself the moment a
        // newer backup exists, because the fact it reports is then past.
        val now = System.currentTimeMillis()
        val stamped = BackupReminder.lastBackupAt(context)
        // A last backup dated after now was stamped by a clock that ran ahead (H3-04): nothing is known of its age, so it
        // counts as old, and no failure or other phone's backup is hidden behind it until that day comes.
        val ahead = stamped > now
        val last = if (ahead) 1L else stamped
        val otherAt = AlertNotes.otherPhoneAt(context)
        val failedAt = AlertNotes.backupFailedAt(context)
        if (otherAt > last) out += Alert(Kind.BACKUP_OTHER_PHONE, context.getString(R.string.notif_backup_other_phone_title),
            context.getString(R.string.na_backup_other_phone_sub))
        else if (failedAt > last) out += Alert(Kind.BACKUP_FAILED, context.getString(R.string.notif_backup_failed_title),
            driveWords(context) ?: context.getString(R.string.na_backup_failed_sub), context.getString(R.string.na_tag_failed))
        // Held because the book shrank to under half of the last upload (21 Dec 2026 review, M2, BC-1572): it used to
        // be silent for days. Opens Backup, where "Back up now" sends this book and resets the comparison.
        else if (BackupShrink.shows(AlertNotes.backupShrankAt(context), last)) out += Alert(Kind.BACKUP_FAILED,
            context.getString(R.string.na_backup_shrank), context.getString(R.string.na_backup_shrank_sub))
        // "Never backed up" waits for a first customer (9 Oct): on a new, empty
        // book it lit the bell with a 1 before the owner had written anything.
        else if (last == 0L) { if (parties.isNotEmpty()) out += Alert(Kind.BACKUP, context.getString(R.string.na_backup_never),
            context.getString(R.string.na_backup_sub)) }
        else if (ahead) out += Alert(Kind.BACKUP, context.getString(R.string.today_backup), context.getString(R.string.na_backup_sub))
        else {
            val days = (DeviceClock.elapsed(last, now) / DAY).toInt()
            if (days >= 7) out += Alert(Kind.BACKUP, context.getString(R.string.na_backup, days.toString()),
                context.getString(R.string.na_backup_sub), context.getString(R.string.na_tag_days, days.toString()))
        }
        if (mayReadFigures) out += ledger.filter { it.kind == Kind.CASHFLOW }
        // Once per update, last: the app is new, and About says what changed.
        if (AlertNotes.updatePending(context)) out += Alert(Kind.UPDATED,
            context.getString(R.string.na_updated, com.innovation313.roshankhata.BuildConfig.VERSION_NAME),
            context.getString(R.string.na_updated_sub))
        return out
    }

    /** Why the last upload to Drive failed, when it is known (H5-08): "check your internet" was said of a full Drive too. */
    private fun driveWords(context: Context): String? = BackupMarks.driveFailure(context)?.let { (key, code) ->
        when (key) {
            "drive_fail_storage" -> context.getString(R.string.drive_fail_storage)
            "drive_fail_permission" -> context.getString(R.string.drive_fail_permission)
            "drive_fail_signin" -> context.getString(R.string.drive_fail_signin)
            "drive_fail_phone_full" -> context.getString(R.string.drive_fail_phone_full)
            "drive_fail_clock" -> context.getString(R.string.drive_fail_clock)
            "drive_fail_other" -> context.getString(R.string.drive_fail_other, code)
            else -> null
        }
    }

    /**
     * What the backups found out about themselves (22 Dec 2026, BackupMarks): a backup that was written but did not read
     * back, the daily copies stopped with their reason, and a shop that is not open whose book is damaged. Each clears
     * itself with the next good one. A kind of its own is not needed: all three are the backup's red row.
     */
    private fun backupMarks(context: Context): List<Alert> {
        val out = ArrayList<Alert>()
        val failed = context.getString(R.string.na_tag_failed)
        if (BackupMarks.unreadableSince(context) != null) out += Alert(Kind.BACKUP_FAILED,
            context.getString(R.string.backup_unreadable_title), context.getString(R.string.backup_unreadable_body), failed)
        BackupMarks.copyFailedSince(context)?.let { (since, reason) ->
            out += Alert(Kind.BACKUP_FAILED,
                context.getString(R.string.copy_failed_title, Format.dateOnly(since)),
                context.getString(if (reason == "copy_failed_space") R.string.copy_failed_space else R.string.copy_failed_other),
                failed, com.innovation313.roshankhata.SnapshotsActivity::class.java)
        }
        BackupMarks.damagedShop(context)?.let { shop ->
            out += Alert(Kind.BACKUP_FAILED, context.getString(R.string.shop_damaged_title, shop), "",
                door = com.innovation313.roshankhata.BusinessSwitchActivity::class.java)
        }
        return out
    }
}
