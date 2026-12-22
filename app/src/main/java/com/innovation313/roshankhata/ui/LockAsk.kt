package com.innovation313.roshankhata.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.AppLock

/** Asks the phone's own lock once and runs [ask]'s `then` only on its yes; every other end is said ([LockFail]). */
object LockAsk {

    fun ask(activity: Activity, title: CharSequence, then: () -> Unit) {
        val host = activity as? FragmentActivity ?: run { say(activity, R.string.app_lock_unavailable); return }
        val prompt = BiometricPrompt(host, ContextCompat.getMainExecutor(host),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = then()

                override fun onAuthenticationError(code: Int, message: CharSequence) {
                    if (host.isFinishing || host.isDestroyed) return
                    val keyguard = host.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    when (LockFail.of(code, keyguard?.isDeviceSecure == true)) {
                        LockFail.Act.CANCELLED -> Unit
                        LockFail.Act.ASK_SCREEN_LOCK -> askScreenLock(host, keyguard, title, then)
                        LockFail.Act.NO_SCREEN_LOCK -> say(host, R.string.app_lock_no_screen_lock)
                        LockFail.Act.SYSTEM_WORDS ->
                            if (message.isBlank()) say(host, R.string.app_lock_unavailable)
                            else Toast.makeText(host, message, Toast.LENGTH_LONG).show()
                        LockFail.Act.UNAVAILABLE -> say(host, R.string.app_lock_unavailable)
                    }
                }
            })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(host.getString(R.string.lock_subtitle))
                .setAllowedAuthenticators(AppLock.AUTHENTICATORS)
                .build()
        )
    }

    /** The system's own confirm screen, as LockActivity asks it (L59): only its OK counts. */
    private fun askScreenLock(host: FragmentActivity, keyguard: KeyguardManager?, title: CharSequence, then: () -> Unit) {
        @Suppress("DEPRECATION")
        val ask = keyguard?.createConfirmDeviceCredentialIntent(title, host.getString(R.string.lock_subtitle))
            ?: run { say(host, R.string.app_lock_unavailable); return }
        var launcher: ActivityResultLauncher<android.content.Intent>? = null
        val made = host.activityResultRegistry.register(
            "app_lock_confirm", ActivityResultContracts.StartActivityForResult()
        ) { r ->
            launcher?.unregister()
            if (r.resultCode == Activity.RESULT_OK) then()
        }
        launcher = made
        runCatching { made.launch(ask) }.onFailure {
            made.unregister()
            say(host, R.string.app_lock_unavailable)
        }
    }

    private fun say(context: Context, words: Int) = Toast.makeText(context, words, Toast.LENGTH_LONG).show()
}
