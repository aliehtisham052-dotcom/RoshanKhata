package com.innovation313.roshankhata.ui

import androidx.biometric.BiometricPrompt

/**
 * What to do when the phone's own lock ends in an error while App Lock is being turned on or off (22 Dec 2026, RK-197:
 * the sheet knew only the success, so on some PIN-only phones nothing happened and nothing was said).
 *
 * ASK_SCREEN_LOCK is LockActivity's own fallback and is chosen for the one error that screen answers the same way:
 * turning the lock on for an error it closes the app on would shut the owner out at the next opening.
 */
object LockFail {

    enum class Act { CANCELLED, ASK_SCREEN_LOCK, NO_SCREEN_LOCK, SYSTEM_WORDS, UNAVAILABLE }

    /** [secure]: the phone has a PIN, pattern or password. */
    fun of(code: Int, secure: Boolean): Act = when (code) {
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED -> Act.CANCELLED
        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> if (secure) Act.ASK_SCREEN_LOCK else Act.NO_SCREEN_LOCK
        BiometricPrompt.ERROR_NO_BIOMETRICS -> if (secure) Act.UNAVAILABLE else Act.NO_SCREEN_LOCK
        // Too many tries, or left unanswered: the phone says so itself; "not available on this phone" would be untrue.
        BiometricPrompt.ERROR_LOCKOUT,
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
        BiometricPrompt.ERROR_TIMEOUT -> Act.SYSTEM_WORDS
        else -> Act.UNAVAILABLE
    }
}
