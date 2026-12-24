package com.innovation313.roshankhata.data

import android.content.Context
import com.innovation313.roshankhata.R

/** [DriveFailure] as the owner reads it, one place for the Backup screen and the notice (22 Dec 2026, audit H5-08). */
object DriveFailureWords {
    fun text(context: Context, why: DriveFailure): String = when (why.kind) {
        DriveFailure.Kind.NO_INTERNET -> context.getString(R.string.drive_backup_failed)
        DriveFailure.Kind.STORAGE_FULL -> context.getString(R.string.drive_fail_storage)
        DriveFailure.Kind.PERMISSION -> context.getString(R.string.drive_fail_permission)
        DriveFailure.Kind.SIGN_IN -> context.getString(R.string.drive_fail_signin)
        DriveFailure.Kind.PHONE_FULL -> context.getString(R.string.drive_fail_phone_full)
        DriveFailure.Kind.CLOCK -> context.getString(R.string.drive_fail_clock)
        DriveFailure.Kind.OTHER -> context.getString(R.string.drive_fail_other, why.code)
    }
}
