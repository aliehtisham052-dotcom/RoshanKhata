package com.innovation313.roshankhata.data

/**
 * Why a backup to Google Drive did not go up, for the sentence the owner reads (22 Dec 2026, audit H5-08): every failure
 * used to say "Check your internet", a full Google account and an ended sign-in too. [key] is the string's name; [code]
 * is what [OTHER]'s sentence shows ("503", "IOException"), empty for the rest.
 */
data class DriveFailure(val kind: Kind, val code: String = "") {
    enum class Kind { NO_INTERNET, STORAGE_FULL, PERMISSION, SIGN_IN, PHONE_FULL, CLOCK, OTHER }

    val key: String get() = when (kind) {
        Kind.NO_INTERNET -> "drive_backup_failed"
        Kind.STORAGE_FULL -> "drive_fail_storage"
        Kind.PERMISSION -> "drive_fail_permission"
        Kind.SIGN_IN -> "drive_fail_signin"
        Kind.PHONE_FULL -> "drive_fail_phone_full"
        Kind.CLOCK -> "drive_fail_clock"
        Kind.OTHER -> "drive_fail_other"
    }

    companion object {
        /**
         * [status] and [reason]: what Drive answered, when it answered (its HTTP code and its error's own reason word).
         * [signIn]: Google's library said the account must sign in again. Else [cause] and what caused it are read.
         */
        fun of(cause: Throwable?, status: Int? = null, reason: String? = null, signIn: Boolean = false): DriveFailure {
            if (signIn || status == 401) return DriveFailure(Kind.SIGN_IN)
            if (status == 403) return when {
                reason == "storageQuotaExceeded" -> DriveFailure(Kind.STORAGE_FULL)
                // Too many calls at once: nothing is wrong with the permission, and asking for it again mends nothing.
                reason?.contains("RateLimit", ignoreCase = true) == true || reason in setOf("dailyLimitExceeded", "quotaExceeded") -> DriveFailure(Kind.OTHER, "403")
                else -> DriveFailure(Kind.PERMISSION)
            }
            if (status != null) return DriveFailure(Kind.OTHER, status.toString())
            val chain = generateSequence(cause) { it.cause }.take(8).toList()
            if (chain.any { val m = it.message.orEmpty(); "ENOSPC" in m || "No space left" in m }) return DriveFailure(Kind.PHONE_FULL)
            // Google's certificate is "not valid yet" or "expired" only to a phone whose date is wrong: every backup failed, and
            // the owner was sent to look at his internet for ever (24 Dec 2026, BC-3494).
            if (chain.any { it is java.security.cert.CertificateNotYetValidException || it is java.security.cert.CertificateExpiredException }) return DriveFailure(Kind.CLOCK)
            val noNetwork = chain.any {
                it is java.net.UnknownHostException || it is java.net.SocketException || it is java.io.InterruptedIOException ||
                    it is javax.net.ssl.SSLException || it is java.io.EOFException
            }
            if (noNetwork) return DriveFailure(Kind.NO_INTERNET)
            // A connection cut in mid-answer is a plain IOException; a missing file is one too, and is not the network's.
            if (cause is java.io.IOException && chain.none { it is java.io.FileNotFoundException }) return DriveFailure(Kind.NO_INTERNET)
            return DriveFailure(Kind.OTHER, cause?.javaClass?.simpleName?.take(24)?.ifEmpty { null } ?: "?")
        }
    }
}
