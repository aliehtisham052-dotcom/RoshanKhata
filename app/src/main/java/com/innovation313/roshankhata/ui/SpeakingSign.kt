package com.innovation313.roshankhata.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.R

/**
 * "Hudhud is speaking" in the phone's shade, with a button that stops him (23 Dec 2026, BC-2745): a media session and its MediaStyle
 * notification, Android's own classes. No permission, no service and no library: media-session notifications are exempt from the
 * notification permission (developer.android.com, "Notification runtime permission", Exemptions). A foreground service is for sound that
 * must go on in the background; he speaks while his sheet is open and at most [AWAY_MS] after it is left, so there is none.
 *
 * Whether a small capsule by the front camera shows it too is the phone maker's own choice of apps; nothing here can ask for it.
 *
 * What it says is the assistant's name and one of two fixed lines ([SpeakingFlow.Kind]): never a word of the answer. The lock screen and a
 * car's screen read the session's own words whatever the notification's visibility says, so those are the same fixed lines.
 *
 * Every call to the phone runs on [LINE], never on the main thread; [onStop] comes back on the main thread.
 */
class SpeakingSign(context: Context, private val onStop: () -> Unit) {

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val board = Shade()
    private val flow = SpeakingFlow({ LINE.run(it) }, board)

    fun speaking(kind: SpeakingFlow.Kind, longestMs: Long) {
        stopAsked = onStop
        flow.speaking(kind, longestMs)
    }

    fun quiet() {
        if (stopAsked === onStop) stopAsked = null
        flow.quiet()
    }

    /** Whether the sign really stands in the shade now, as the phone tells it; [then] hears on the main thread. */
    fun standing(then: (Boolean) -> Unit) = LINE.ask(false, { board.up() }, then)

    private inner class Shade : SpeakingFlow.Board {

        private var session: MediaSession? = null
        private val manager: NotificationManager? get() = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        /** The screen went dark: he does not speak on into a locked phone. */
        private val dark = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onStop()
        }

        fun up(): Boolean = session != null && manager?.activeNotifications.orEmpty().any { it.id == ID }

        override fun put(kind: SpeakingFlow.Kind, longestMs: Long) {
            take()
            val shade = manager ?: return
            // From Android 13 a media session's notification needs no permission; before it, notifications turned off are off.
            if (Build.VERSION.SDK_INT < 33 && !shade.areNotificationsEnabled()) return
            val words = AppLanguage.context(app)
            val name = words.getString(R.string.hudhud_name)
            val what = words.getString(if (kind == SpeakingFlow.Kind.KHATA) R.string.hudhud_sign_khata else R.string.hudhud_sign_answer)
            try {
                if (Build.VERSION.SDK_INT >= 26) shade.createNotificationChannel(channel(words))
                val s = MediaSession(app, "speech").also { session = it }
                s.setCallback(object : MediaSession.Callback() {
                    override fun onPause() = onStop()
                    override fun onStop() = this@SpeakingSign.onStop()
                }, main)
                if (Build.VERSION.SDK_INT >= 26) s.setPlaybackToLocal(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                s.setMetadata(
                    MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, name).putString(MediaMetadata.METADATA_KEY_ARTIST, what).build()
                )
                // Only what stops him: no play, no next, so nothing is offered once he is quiet.
                s.setPlaybackState(
                    PlaybackState.Builder().setActions(PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP)
                        .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build()
                )
                s.isActive = true
                shade.notify(ID, notification(words, name, what, s, longestMs))
                ContextCompat.registerReceiver(app, dark, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
            } catch (e: Exception) {
                // A phone that refuses it (a session limit, a maker's own rule): he speaks on without the sign.
                take()
            }
        }

        override fun take() {
            val s = session ?: return
            session = null
            // The session first: while it lives, Android 13+ keeps its card although the notification is gone.
            runCatching { s.isActive = false }
            runCatching { s.release() }
            runCatching { manager?.cancel(ID) }
            runCatching { app.unregisterReceiver(dark) }
        }

        private fun notification(words: Context, name: String, what: String, session: MediaSession, longestMs: Long): Notification {
            val stop = PendingIntent.getBroadcast(app, ID, Intent(app, SpeakingStopReceiver::class.java), FLAGS)
            fun plain() = builder().setSmallIcon(R.drawable.ic_stat_notify).setColor(ContextCompat.getColor(app, R.color.brand_green)).setContentTitle(name)
            val b = plain()
                .setContentText(what)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(plain().setContentText(words.getString(R.string.hudhud_speaking)).build())
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setLocalOnly(true)
                .setDeleteIntent(stop)
                .addAction(Notification.Action.Builder(Icon.createWithResource(app, R.drawable.ic_stop_listening), words.getString(R.string.followup_queue_stop), stop).build())
                .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0))
            back()?.let { b.setContentIntent(it) }
            // Should the app be killed in the middle, the phone itself takes it down; before Android 8 it can be swept away instead.
            if (Build.VERSION.SDK_INT >= 26) b.setOngoing(true).setTimeoutAfter(longestMs)
            return b.build()
        }

        @Suppress("DEPRECATION")
        private fun builder(): Notification.Builder =
            if (Build.VERSION.SDK_INT >= 26) Notification.Builder(app, CHANNEL) else Notification.Builder(app).setPriority(Notification.PRIORITY_LOW)

        /** Back to the app as its icon brings it back: the screen that is open, with his sheet on it, never a new one. */
        private fun back(): PendingIntent? {
            val icon = app.packageManager.getLaunchIntentForPackage(app.packageName)?.component ?: return null
            val open = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(icon)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            return PendingIntent.getActivity(app, ID, open, FLAGS)
        }

        @androidx.annotation.RequiresApi(26)
        private fun channel(words: Context) =
            NotificationChannel(CHANNEL, words.getString(R.string.hudhud_sign_channel), NotificationManager.IMPORTANCE_LOW).apply {
                description = words.getString(R.string.hudhud_sign_channel_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
    }

    companion object {
        /** Left while he speaks, he may finish for this long, with this sign up and the sound his (HudhudSheet.inBackground). */
        const val AWAY_MS = 45_000L

        private const val CHANNEL = "assistant_speaking"
        private const val ID = 7401
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private val LINE = SpeechLine("hudhud-sign") { Handler(Looper.getMainLooper()).post(it) }

        /** Who stops when the shade's own button is pressed; null when nobody speaks. Main thread. */
        internal var stopAsked: (() -> Unit)? = null

        /** Takes a sign down that its app did not live to take down. */
        internal fun sweep(context: Context) {
            val app = context.applicationContext
            LINE.run { (app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(ID) }
        }
    }
}

/** The shade's Stop, before Android 13 and wherever a maker's shade shows the notification's own button. Not exported. */
class SpeakingStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SpeakingSign.stopAsked?.invoke() ?: SpeakingSign.sweep(context)
    }
}
