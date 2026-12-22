package com.innovation313.roshankhata.data

import android.content.Context
import com.innovation313.roshankhata.R

/**
 * What the owner must hear of his copies and has nowhere else to read (22 Dec 2026, audit B-02, B-04, D-10): a backup
 * that did not read back, a daily copy that could not be written, a closed shop whose book is damaged. The bell draws
 * them (HomeAlerts); each goes by itself with the next good copy. Per shop, on this phone only, beside the daily
 * copies' own marks (the "snapshots" file, whose per-shop keys go when the shop is deleted).
 */
object BackupMarks {
    private const val PREFS = "snapshots"
    private const val KEY_UNREADABLE = "backup_unreadable"
    private const val KEY_FAILED_AT = "copy_failed_at"
    private const val KEY_FAILED_WHY = "copy_failed_why"

    private const val KEY_DRIVE_WHY = "drive_failed_why"
    private const val KEY_DRIVE_CODE = "drive_failed_code"

    /** Storage is full / anything else: the names of the sentences that say so. */
    const val WHY_SPACE = "copy_failed_space"
    const val WHY_OTHER = "copy_failed_other"

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(base: String, businessId: Long) = BusinessKeys.keyOf(base, businessId)

    /** Since when the open shop's newest backup could not be read back; null when the last one could. */
    fun unreadableSince(ctx: Context): Long? =
        prefs(ctx).getLong(key(KEY_UNREADABLE, Businesses.active(ctx).id), 0L).takeIf { it > 0L }

    /** Since when the open shop's daily copy could not be made, and the string key of why; null when the last one was made. */
    fun copyFailedSince(ctx: Context): Pair<Long, String>? {
        val id = Businesses.active(ctx).id
        val at = prefs(ctx).getLong(key(KEY_FAILED_AT, id), 0L).takeIf { it > 0L } ?: return null
        return at to (prefs(ctx).getString(key(KEY_FAILED_WHY, id), null) ?: WHY_OTHER)
    }

    /** The name of a shop that is not open and whose book was found damaged (BookRecovery rebuilds it when it is opened). */
    fun damagedShop(ctx: Context): String? = BookRecovery.damagedClosedShop(ctx)?.let {
        Businesses.displayName(ctx, it) ?: Digits.string(ctx.resources, R.string.business_numbered, it.id)
    }

    /**
     * Why the open shop's last backup to Drive failed: the string key of the sentence, and the short code
     * [DriveFailure.OTHER]'s sentence takes; null when the last one went up (22 Dec 2026, H5-08).
     */
    fun driveFailure(ctx: Context): Pair<String, String>? {
        val id = Businesses.active(ctx).id
        val why = prefs(ctx).getString(key(KEY_DRIVE_WHY, id), null) ?: return null
        return why to prefs(ctx).getString(key(KEY_DRIVE_CODE, id), null).orEmpty()
    }

    /** Shop [businessId]'s upload failed with [why], or (null) went up. */
    internal fun driveFailed(ctx: Context, businessId: Long, why: DriveFailure?) {
        val w = key(KEY_DRIVE_WHY, businessId)
        val c = key(KEY_DRIVE_CODE, businessId)
        if (why != null) prefs(ctx).edit().putString(w, why.key).putString(c, why.code).apply()
        else if (prefs(ctx).contains(w)) prefs(ctx).edit().remove(w).remove(c).apply()
    }

    /** How the read-back of shop [businessId]'s new backup ended; the first bad day is kept until a good one. */
    internal fun readBack(ctx: Context, businessId: Long, ok: Boolean) {
        val k = key(KEY_UNREADABLE, businessId)
        val p = prefs(ctx)
        if (ok) { if (p.contains(k)) p.edit().remove(k).apply() }
        else if (!p.contains(k)) p.edit().putLong(k, System.currentTimeMillis()).apply()
    }

    /** Shop [businessId]'s daily copy was not written ([why]); the first bad day is kept, the reason is the newest. */
    internal fun copyFailed(ctx: Context, businessId: Long, why: String) {
        val at = key(KEY_FAILED_AT, businessId)
        val p = prefs(ctx)
        p.edit().apply {
            if (!p.contains(at)) putLong(at, System.currentTimeMillis())
            putString(key(KEY_FAILED_WHY, businessId), why)
        }.apply()
    }

    internal fun copyMade(ctx: Context, businessId: Long) {
        val at = key(KEY_FAILED_AT, businessId)
        if (prefs(ctx).contains(at)) prefs(ctx).edit().remove(at).remove(key(KEY_FAILED_WHY, businessId)).apply()
    }
}
