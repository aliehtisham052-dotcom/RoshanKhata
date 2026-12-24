package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException

/** H5-08 (22 Dec 2026): what Drive answered is what the owner reads, not "check your internet" for everything. */
class DriveFailureWordsTest {
    private fun key(cause: Throwable? = null, status: Int? = null, reason: String? = null, signIn: Boolean = false) =
        DriveFailure.of(cause, status, reason, signIn).key

    @Test fun `each reason has its own sentence`() {
        assertEquals("drive_fail_storage", key(status = 403, reason = "storageQuotaExceeded"))
        assertEquals("drive_fail_permission", key(status = 403, reason = "insufficientPermissions"))
        assertEquals("drive_fail_signin", key(status = 401))
        assertEquals("drive_fail_signin", key(signIn = true))
        assertEquals("drive_fail_phone_full", key(IOException("write failed: ENOSPC (No space left on device)")))
        assertEquals("drive_backup_failed", key(java.net.UnknownHostException("no such host")))
        assertEquals("drive_backup_failed", key(IOException("unexpected end of stream")))
        assertEquals("drive_backup_failed", key(RuntimeException(java.net.SocketTimeoutException())))
    }

    @Test fun `too many calls is not a lost permission, and the rest shows its code`() {
        assertEquals(DriveFailure(DriveFailure.Kind.OTHER, "403"), DriveFailure.of(null, 403, "userRateLimitExceeded"))
        assertEquals(DriveFailure(DriveFailure.Kind.OTHER, "503"), DriveFailure.of(null, 503))
        assertEquals(DriveFailure.Kind.OTHER, DriveFailure.of(FileNotFoundException("photos")).kind)
        assertEquals("IllegalStateException", DriveFailure.of(IllegalStateException("x")).code)
    }

    @Test fun `a phone whose date is wrong is not sent to look at its internet`() {
        fun ssl(c: Throwable) = javax.net.ssl.SSLHandshakeException("Chain validation failed").apply { initCause(java.security.cert.CertificateException(c)) }
        assertEquals("drive_fail_clock", key(ssl(java.security.cert.CertificateNotYetValidException())))
        assertEquals("drive_fail_clock", key(IOException(ssl(java.security.cert.CertificateExpiredException()))))
        assertEquals("drive_backup_failed", key(javax.net.ssl.SSLHandshakeException("connection closed")))
        assertEquals(DriveFailure(DriveFailure.Kind.OTHER, "403"), DriveFailure.of(null, 403, "dailyLimitExceeded"))
    }
}
