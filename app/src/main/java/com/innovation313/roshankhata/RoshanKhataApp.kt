package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.refresh
import com.innovation313.roshankhata.data.prepareInBackground

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.innovation313.roshankhata.data.AutoBackup
import com.innovation313.roshankhata.data.CrashLog
import com.innovation313.roshankhata.data.ScreenSecurity

/**
 * Install the crash recorder before anything else runs, so even a fault in the
 * very first screen leaves a record behind — and hold the one window flag that
 * must not be allowed to miss a screen.
 *
 * ALMOST nothing else belongs here. The last time this file carried app-wide UI
 * behaviour, a single mistake in it cut every screen at once, and the rule
 * since has been that screens are wired one by one, visibly, in their own
 * onCreate. That rule stands.
 *
 * Screen privacy is a deliberate exception, for two reasons:
 *
 *  - It is a SECURITY flag, and the failure modes are not symmetrical. Wiring
 *    it into twenty-four activities by hand means that the day a twenty-fifth
 *    is added and the line is forgotten, there is a screen that silently leaks
 *    the ledger into the recent-apps switcher — and nothing fails, nothing
 *    looks wrong, and no test catches it. Here it cannot be forgotten, because
 *    no activity can opt out of being created.
 *
 *  - It is a window flag, not layout, theme or content. It cannot make a screen
 *    render wrongly; the worst it can do is blank a thumbnail.
 *
 * And it is wrapped, so even that worst case cannot stop a screen opening: if
 * setting a flag ever throws on some device, the ledger still comes up. A
 * privacy flag is not worth an app that will not start.
 */
class RoshanKhataApp : Application() {

    private companion object {
        /** A key no file holds: contains() only waits for the file's load. */
        const val WARM_KEY = "__warm__"
    }

    override fun onCreate() {
        super.onCreate()
        // First: the preference files every start and every screen reads begin loading from the disk on a thread of their
        // own (2 Dec 2026, BC-600), so the main thread finds them in memory instead of waiting for the disk.
        warmPrefs()
        com.innovation313.roshankhata.data.ViewerMode.init(this)
        // Printed sheets' digits, for PDFs a background job makes before any screen opens.
        com.innovation313.roshankhata.data.PrintDigits.load(this)
        // Who may do what on this phone: counter mode and the wrong-PIN count live on the device.
        com.innovation313.roshankhata.ui.AccessUi.install(this)
        com.innovation313.roshankhata.data.Currency.refresh(this)
        com.innovation313.roshankhata.data.ShopCalendar.refresh(this)
        // Hudhud's sense (13 Nov 2026): what was learnt from the bank, shipped as an asset and read on the first
        // question (Home warms it up a moment after it opens). Nothing is read here.
        // A model that is missing or will not decode is told once in the log and marks him rules-only
        // (HudhudSenseState, stage 7 F3), instead of being a silent, dumber Hudhud.
        val appAssets = assets
        com.innovation313.roshankhata.data.HudhudSenseState.sink = { android.util.Log.w("RoshanKhata", it) }
        com.innovation313.roshankhata.data.HudhudSense.useModel(
            com.innovation313.roshankhata.data.HudhudSenseState.reading("hudhud/sense.bin") {
                appAssets.open("hudhud/sense.bin").use { it.readBytes() }
            }
        )
        // What kind of thing was said (24 Dec 2026, BC-3880): read on the first sentence too. Without it he goes on as before it was there.
        com.innovation313.roshankhata.data.HudhudUtterance.useModel { appAssets.open("hudhud/kind.bin").use { it.readBytes() } }
        CrashLog.install(this)
        // Freezes and system kills leave no Java exception, so the crash file above never hears of them: what Android itself
        // noted about the last closes is written beside it (22 Dec 2026, H5-07). Off the main thread, and never in the way.
        val noting = this
        Thread { runCatching { CrashLog.noteExits(noting) } }.start()
        // Live sync's passed-over failures go to their own small file, never shown as a crash (23 Oct 2026).
        com.innovation313.roshankhata.data.SyncLog.install(this)
        // Pictures a restore was renaming when the app was killed get their names back (23 Oct 2026, R39). Off the main thread.
        val app = this
        Thread { com.innovation313.roshankhata.data.ImageReattach.recover(app) }.start()
        // A book set aside as damaged and not rebuilt yet is rebuilt from its daily copy here, on IO, before the first
        // screen asks for it (2 Dec 2026, the C2 follow-up: the rebuild ran inside the first get(), Home's on the main
        // thread). Nothing is read or opened here; a book already on the disk is left alone.
        com.innovation313.roshankhata.data.KhataDatabase.prepareInBackground(app)
        // Statements, invoices, receipts and cards shared more than a day ago leave the app's cache (22 Dec 2026, RK-039).
        // On a thread of its own (CacheSweep.atStart); a sweep that fails never stops the start.
        runCatching { com.innovation313.roshankhata.data.CacheSweep.atStart(this) }
        // A background save that fails (23 Oct 2026, the review): written down and said — "not saved" —
        // instead of the whole app closing with the entry's dialog already gone as if it were saved.
        com.innovation313.roshankhata.data.AppFailures.report = { e -> saveFailed(e) }
        // Before any screen is built, so the first frame is already in the
        // owner's chosen theme.
        runCatching { com.innovation313.roshankhata.data.ThemeMode.apply(this) }
        registerActivityLifecycleCallbacks(ScreenSecurityCallbacks())
        registerActivityLifecycleCallbacks(BackgroundWatcher(this))
    }

    /**
     * The preference files read on the way to the first frame, opened off the main thread (2 Dec 2026, BC-600; the CI
     * StrictMode watch: all 449 cases did the app's own disk work on the main thread, 6366 reads — the first app frame a
     * preference file's first use in 394 + 29 + 11 + 8 of them).
     *
     * Opening a file (getSharedPreferences) starts its load from the disk on a loader thread; the first READ waits for that
     * load on whichever thread reads, and on the main thread that wait is a disk read. Opened here first, through the
     * application's context — the one every reader in the app uses since BC-610 — the path is looked up once and the load is under way, usually done, before the
     * first screen asks. Nothing is read into the app and nothing is written: the same files, the same values, the same
     * single in-memory copy (Android caches one per file for the whole process). A file not on the disk yet is not made.
     *
     * Must stay on the main thread, said here once: what Application.onCreate itself reads below (the viewer role, the
     * counter's lock, the currency, the theme) and what attachBaseContext reads (the text size) decide the first frame —
     * read later, the first screen would be drawn wrong and then jump. Those reads now usually find the file loaded.
     */
    private fun warmPrefs() {
        val app = this
        runCatching {
            Thread({
                runCatching {
                    val files = listOf(
                        app.getSharedPreferences("businesses", MODE_PRIVATE),
                        app.getSharedPreferences("viewer_mode", MODE_PRIVATE),
                        app.getSharedPreferences("text_size", MODE_PRIVATE),
                        app.getSharedPreferences("screen_security", MODE_PRIVATE),
                        app.getSharedPreferences("language", MODE_PRIVATE),
                        app.getSharedPreferences("setup", MODE_PRIVATE),
                        app.getSharedPreferences("app_language", MODE_PRIVATE),
                        app.getSharedPreferences("theme", MODE_PRIVATE),
                        app.getSharedPreferences("print_digits", MODE_PRIVATE),
                        app.getSharedPreferences("access_device", MODE_PRIVATE),
                        app.getSharedPreferences("roshan_khata_prefs", MODE_PRIVATE),
                        app.getSharedPreferences("usage_log", MODE_PRIVATE),
                        app.getSharedPreferences("hudhud_check", MODE_PRIVATE),
                        app.getSharedPreferences("hudhud", MODE_PRIVATE),
                        // Read by Home and the front door before their first frame (2 Dec 2026, BC-611): the balance's
                        // mask, the tour and Home's one-time offers, the seal offer, the backup note, a book set aside,
                        // and the first-open sheets of the other screens.
                        app.getSharedPreferences("balance_privacy", MODE_PRIVATE),
                        app.getSharedPreferences("coach_marks", MODE_PRIVATE),
                        app.getSharedPreferences("home_offers", MODE_PRIVATE),
                        app.getSharedPreferences("seal_offer", MODE_PRIVATE),
                        app.getSharedPreferences("backup_reminder", MODE_PRIVATE),
                        app.getSharedPreferences("book_recovery", MODE_PRIVATE),
                        app.getSharedPreferences("feature_intro", MODE_PRIVATE)
                    )
                    // Waits here, on this thread, for each load to finish (contains() reads nothing anyone needs).
                    files.forEach { it.contains(WARM_KEY) }
                    // The open shop's own profile, when it is not Business 1's (its currency, calendar and country).
                    val shop = com.innovation313.roshankhata.data.Businesses.active(app).id
                    if (shop != 1L) app.getSharedPreferences("business_profile_b$shop", MODE_PRIVATE).contains(WARM_KEY)
                }
            }, "prefs-warm").start()
        }
    }

    /** Memory is short: the assistant's understanding model is the largest thing kept in memory, and it is let go first ([com.innovation313.roshankhata.data.MeantPhone]). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        com.innovation313.roshankhata.data.MeantPhone.trim(level)
    }

    /** What [com.innovation313.roshankhata.data.AppFailures] does on the phone: the record, the log line, the toast. */
    private fun saveFailed(e: Throwable) {
        // No fault of the app's: the row was deleted or changed on the other device while its form was open (BC-3302).
        if (e is com.innovation313.roshankhata.data.EditRefused) {
            val said = if (e.why == com.innovation313.roshankhata.data.EditRefused.Why.GONE) R.string.edit_refused_gone else R.string.edit_refused_changed
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                runCatching { android.widget.Toast.makeText(inAppLanguage(), said, android.widget.Toast.LENGTH_LONG).show() }
            }
            return
        }
        CrashLog.record(this, e)
        // The cleaned trace, never the exception itself: its message can carry what was typed, and a bug report file
        // keeps logcat (22 Dec 2026, RK-043).
        android.util.Log.e("RoshanKhata", "A background write failed\n" + com.innovation313.roshankhata.data.LogText.trace(e))
        // The commonest real cause on a small phone: no room left for SQLite to grow its file.
        val full = generateSequence(e) { it.cause }.any {
            it is android.database.sqlite.SQLiteFullException || it.message?.contains("SQLITE_FULL") == true
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            runCatching {
                android.widget.Toast.makeText(
                    inAppLanguage(),
                    if (full) R.string.save_failed_storage_full else R.string.save_failed_not_saved,
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    /** This app's context in the language the owner chose in the app (the Application's own may still be the phone's). */
    private fun inAppLanguage(): android.content.Context {
        val chosen = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
        if (chosen.isEmpty) return this
        val conf = android.content.res.Configuration(resources.configuration)
        conf.setLocales(android.os.LocaleList.forLanguageTags(chosen.toLanguageTags()))
        return createConfigurationContext(conf)
    }

    /**
     * Notice when the app leaves the screen, so the ledger can be backed up.
     *
     * The rule at the top of this file says app-wide behaviour does not belong
     * here, and this is the second deliberate exception, for the same shape of
     * reason as the first: there is no screen that owns "the app was closed".
     * Wiring it into one activity would miss every other way out, and wiring it
     * into all of them would be the exact fragility the rule guards against.
     *
     * Counting started activities rather than using ProcessLifecycleOwner keeps
     * a dependency out for a behaviour this small. A rotation stops one
     * activity and starts the next, so the count can touch zero for a moment;
     * onActivityStopped ignores that through isChangingConfigurations, because rotating is not leaving.
     *
     * It only ENQUEUES work. Nothing is uploaded on this thread, nothing
     * blocks the app closing, and every condition worth checking is checked
     * later, in the worker.
     */
    private class BackgroundWatcher(private val app: Application) :
        Application.ActivityLifecycleCallbacks {

        private var started = 0

        override fun onActivityStarted(activity: Activity) {
            started++
            // Live sync with the computer runs only while the app is on the screen (22 Oct 2026).
            if (started == 1) runCatching {
                // The live line's socket (23 Oct 2026): OkHttp's WebSocket, set once before the first round.
                com.innovation313.roshankhata.data.LiveLines.maker = com.innovation313.roshankhata.data.OkLines
                com.innovation313.roshankhata.data.LiveRunner.start(app)
            }
        }

        override fun onActivityStopped(activity: Activity) {
            started--
            if (started <= 0) {
                started = 0
                // A rotation or theme change stops the old activity before the new one starts, so the count
                // does reach zero for a moment; that is not leaving the app (8 Nov 2026, L142/m95).
                if (activity.isChangingConfigurations) return
                runCatching { com.innovation313.roshankhata.data.LiveRunner.stop() }
                runCatching { AutoBackup.onAppBackgrounded(app) }
                // The customers' khata pages that changed go to the hosting in a while (7 Nov 2026; nothing when
                // nothing changed, and never more than one send waiting).
                runCatching { com.innovation313.roshankhata.data.CustomerLinkSync.soon(app) }
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
        override fun onActivityResumed(activity: Activity) {}
        override fun onActivityPaused(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        override fun onActivityDestroyed(activity: Activity) {}
    }

    private class ScreenSecurityCallbacks : Application.ActivityLifecycleCallbacks {

        /**
         * Before the first frame is drawn, so nothing is ever captured in the
         * gap between a screen appearing and the flag arriving.
         */
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            runCatching { ScreenSecurity.hideFromRecents(activity) }
            runCatching { ScreenSecurity.applyTo(activity) }
            runCatching { ScreenSecurity.plainCard(activity) }
        }

        /**
         * Again here, so flipping the switch takes effect without a restart,
         * and so a screen that set its own bar colours in onCreate still
         * leaves a plain card in the switcher (see ScreenSecurity.plainCard).
         */
        override fun onActivityResumed(activity: Activity) {
            runCatching { ScreenSecurity.applyTo(activity) }
            runCatching { ScreenSecurity.plainCard(activity) }
        }

        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityPaused(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        override fun onActivityDestroyed(activity: Activity) {}
    }
}
