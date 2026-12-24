package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.refresh

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.openNow
import com.innovation313.roshankhata.data.opened
import kotlinx.coroutines.launch
import com.innovation313.roshankhata.data.TextSize
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.ui.TextFit

/**
 * What every screen shares: the owner's text size.
 *
 * Every screen in the app extends this rather than AppCompatActivity, so the
 * size chosen once reaches all of them — there is no screen that forgot.
 *
 * The wrapped context is handed to AppCompat's own attachBaseContext, which
 * then applies the per-app language on top of it. The on-device TextSizeTest
 * checks both survive together — size AND language — because that pairing is
 * the part most likely to break in some future AppCompat.
 */
abstract class BaseActivity : AppCompatActivity() {

    /** The last finger-down, for the paper plane's starting point (ui/Motion, 5 Oct). */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            // A tap that finds a counter session ended goes no further: the sign-in sheet comes instead.
            if (idleNow()) return true
            com.innovation313.roshankhata.ui.Motion.lastTap = ev.rawX to ev.rawY
            com.innovation313.roshankhata.ui.Motion.lastTapAt = System.currentTimeMillis()
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        // Back, the volume and the other system keys still work on a locked screen: nothing of the book is behind them.
        if (event.action == android.view.KeyEvent.ACTION_DOWN && idleNow() && !event.isSystem) return true
        return super.dispatchKeyEvent(event)
    }

    /**
     * Something was done on this screen (a tap, a key). On a counter, a
     * manager's or the owner's session idle for five minutes ends here and
     * the sign-in sheet comes back; true when it did, so the tap that found it
     * ended does nothing else (22 Oct 2026, the review: one sign-in to change
     * a price left the cashier with the owner's rights all day).
     *
     * Every touch and key of the screen asks it. A window of its own over the screen (a bottom sheet) does not send
     * its touches through here, so it asks for itself before it answers (22 Dec 2026, contract C9).
     */
    fun idleNow(): Boolean {
        val access = com.innovation313.roshankhata.data.Access
        access.touch()
        // Locked however it came to be (23 Dec 2026, BC-3202): it asked "was somebody signed in just now?", so on a counter
        // locked by anything but the idle minutes every touch went through to the screen.
        if (!access.locked || javaClass.simpleName in BEFORE_THE_BOOK) return false
        com.innovation313.roshankhata.ui.AccessUi.lockGate(this)
        return true
    }

    /**
     * Runs [action] once the phone may write to the public Downloads folder. Android 10 and up need no
     * permission (MediaStore); on 7-9 the storage permission is asked here, at the moment of saving, and
     * [action] runs whatever the answer — a refused permission makes its own save fail and say so, as
     * before (23 Oct 2026, the review: on Android 7-9 no backup or report ever reached Downloads, because
     * the permission was never declared or asked).
     */
    fun withDownloadsAccess(action: () -> Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q ||
            androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) { action(); return }
        afterDownloadsAsk = action
        pendingDownloads = action
        androidx.core.app.ActivityCompat.requestPermissions(
            this, arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_DOWNLOADS
        )
    }

    private var afterDownloadsAsk: (() -> Unit)? = null

    // The permission sheet can outlive this screen (a rotation or a theme change rebuilds it): the answer then
    // arrives at the new instance, which runs the waiting save instead of dropping it (8 Nov 2026 review, m94).
    private var pendingDownloads: (() -> Unit)?
        get() = waitingDownloads
        set(value) { waitingDownloads = value }

    @Deprecated("ActivityCompat's request answers here")
    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_DOWNLOADS) {
            val then = afterDownloadsAsk ?: waitingDownloads
            afterDownloadsAsk = null
            waitingDownloads = null
            then?.invoke()
        }
    }

    /** The text size this screen was built at; see onResume. */
    private var builtAtLevel = -1

    /**
     * On a read-only phone (see [ViewerMode]) a screen that exists only to
     * change the book or its backups does not open at all. Finishing here
     * means it is never shown; the DAO would refuse its writes anyway.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The application's context for the preference reads every screen makes (2 Dec 2026, BC-600's class): a screen's
        // own context checks the shared_prefs folder on the disk the first time it asks for each file, on the main thread.
        // The same file, the same values; the app's context looks each path up once per process.
        com.innovation313.roshankhata.data.PrintDigits.load(applicationContext)
        com.innovation313.roshankhata.ui.AppLanguage.remember(this)
        if (ViewerMode.isOn(this) && ViewerMode.ownerOnly(javaClass)) {
            Toast.makeText(this, R.string.viewer_refused, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    /**
     * The owner's text size, read before the first frame on purpose: a screen drawn first at the phone's size and then
     * at the owner's would jump. The read is the in-memory copy once the app's start has loaded the file in the
     * background (RoshanKhataApp's warm-up) and goes through the application's context (TextSize.prefs, BC-601). The
     * language is AppCompat's own (super.attachBaseContext), from its own store; nothing here writes.
     */
    override fun attachBaseContext(newBase: Context) {
        builtAtLevel = TextSize.level(newBase)
        super.attachBaseContext(TextSize.wrap(newBase))
    }

    /**
     * The size can now be changed from any screen's More list (2 Oct), not
     * only Home's. A screen left in the back stack rebuilds itself when it
     * comes forward at a size it was not built at.
     */
    override fun onResume() {
        super.onResume()
        // A paper plane still in the air when WhatsApp took the screen ends now, not over the list (3 Nov 2026).
        com.innovation313.roshankhata.ui.Motion.settleFlights()
        // The shop may have been switched, restored or loaded since this
        // screen last showed; figures must wear its sign (see Currency).
        Currency.refresh(applicationContext)
        com.innovation313.roshankhata.data.ShopCalendar.refresh(applicationContext)
        if (builtAtLevel >= 0 && builtAtLevel != TextSize.level(this)) {
            builtAtLevel = TextSize.level(this)
            recreate()
            return
        }
        // A counter phone with nobody signed in shows nothing but the sign-in
        // sheet (21 Oct 2026). The doors before the book are left alone.
        // A manager's or the owner's session idle too long has ended first (22 Oct 2026, the review).
        com.innovation313.roshankhata.data.Access.expireIfIdle()
        if (javaClass.simpleName !in BEFORE_THE_BOOK) {
            com.innovation313.roshankhata.ui.AccessUi.inFront(this)
            counterGate()
            // Back on a screen that was left underneath: it may be somebody else's hand now (BC-3201).
            com.innovation313.roshankhata.ui.AccessUi.gateScreen(this)
            com.innovation313.roshankhata.ui.AccessUi.showWaitingCode(this)
            // A look Hudhud changed rebuilt this screen and took his sheet with it: the sheet comes back on this one with
            // the card and its Undo — unless a sign-in is waiting first (14 Nov 2026, HudhudLookDoor).
            if (!com.innovation313.roshankhata.data.Access.locked) com.innovation313.roshankhata.ui.HudhudLookDoor.resume(this)
        }
    }

    /**
     * A counter with nobody signed in: the sign-in sheet over this screen (AccessUi.lockGate, 21 Oct 2026), with the
     * book reached off the main thread (2 Dec 2026, BC-607). The sheet reads the staff through the book's DAO, and
     * AccessUi.dao() is KhataDatabase.get(): on the main thread that waited for a book being rebuilt or swapped by a
     * daily-copy restore, under the book's lock. The book already open (the usual case): the sheet comes exactly as
     * before, in this same onResume, before the first frame. Not open yet: the screen is hidden at once — nothing of
     * the book is shown to whoever holds the counter — the book is opened on IO (KhataDatabase.opened, the same file
     * get() gives), and then the sheet comes; a screen that went meanwhile shows nothing.
     */
    internal fun counterGate() {
        if (!com.innovation313.roshankhata.data.Access.locked) return
        if (KhataDatabase.openNow(this) != null) {
            com.innovation313.roshankhata.ui.AccessUi.lockGate(this)
            return
        }
        val content = findViewById<android.view.View>(android.R.id.content)
        content?.visibility = android.view.View.INVISIBLE
        val app = applicationContext
        lifecycleScope.launch {
            // A book that will not open fails again inside lockGate, as it did before this change.
            runCatching { KhataDatabase.opened(app) }
            if (isFinishing || isDestroyed) return@launch
            if (com.innovation313.roshankhata.data.Access.locked) com.innovation313.roshankhata.ui.AccessUi.lockGate(this@BaseActivity)
            else {
                content?.visibility = android.view.View.VISIBLE
                com.innovation313.roshankhata.ui.AccessUi.gateScreen(this@BaseActivity)
            }
        }
    }

    /**
     * A screen a cashier may not open alone (backups, settings, staff, the
     * bin, the reports) stays hidden until a manager or the owner allows it,
     * and closes if nobody does — checked here so there is no way in that
     * forgot to ask. Asked again each time the screen comes forward (onResume),
     * for whoever holds the phone then.
     */
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (!isFinishing) com.innovation313.roshankhata.ui.AccessUi.gateScreen(this)
    }

    override fun onPause() {
        com.innovation313.roshankhata.ui.AccessUi.notInFront(this)
        super.onPause()
    }

    override fun onDestroy() {
        com.innovation313.roshankhata.ui.AccessUi.screenGone(this)
        super.onDestroy()
    }

    /**
     * App Lock asks again when the app comes back after [com.innovation313.roshankhata.data.AppLock.RELOCK_MS] away
     * (21 Oct 2026, the critical review): it was asked once when the app
     * started, and a phone left unlocked on the counter showed the book to
     * whoever picked it up hours later. Counted across the book's screens, so
     * moving between them is not "away" (AppLock.Away). The doors before the
     * book and Mera Khata do not count (7 Nov 2026, the review's L2: a khata
     * link opened on a phone left on the counter cleared the time away, and
     * Back showed the book unlocked); once due, every one of the book's
     * screens asks until the lock is answered.
     */
    override fun onStart() {
        super.onStart()
        // Every screen, the doors included: the app coming to the front is counted on this phone (Hudhud's check and
        // balance, 13 Nov 2026: UsageLog).
        com.innovation313.roshankhata.data.UsageLog.screenStarted(this)
        if (javaClass.simpleName in BEFORE_THE_BOOK) return
        val away = com.innovation313.roshankhata.data.AppLock.Away
        // The application's context for App Lock's switch (BC-600's class); the same file and value as the screen's.
        val app = applicationContext
        if (away.bookStarted(android.os.SystemClock.elapsedRealtime()) { com.innovation313.roshankhata.data.AppLock.required(app) }) {
            // Single top: two of the book's screens coming on together (a screen opening another) ask once.
            startActivity(
                android.content.Intent(this, LockActivity::class.java)
                    .putExtra(LockActivity.EXTRA_RELOCK, true)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    override fun onStop() {
        super.onStop()
        com.innovation313.roshankhata.data.UsageLog.screenStopped(isChangingConfigurations)
        if (javaClass.simpleName !in BEFORE_THE_BOOK) {
            com.innovation313.roshankhata.data.AppLock.Away.bookStopped(android.os.SystemClock.elapsedRealtime())
        }
    }

    private companion object {
        /** The request code of the Downloads permission (Android 7-9). */
        const val REQ_DOWNLOADS = 7313
        /** The save waiting for the Downloads permission, kept past a rebuilt screen (m94). */
        @Volatile var waitingDownloads: (() -> Unit)? = null
        /** Screens shown before the book opens: the splash's router, App Lock, and the first-run questions. */
        // MeraKhataActivity shows only the shops' pages this phone's owner was sent as a customer, never the book;
        // it asks App Lock itself when the owner has it on (7 Nov 2026).
        val BEFORE_THE_BOOK = setOf("GateActivity", "LockActivity", "LanguageActivity", "ShopTypeActivity", "ShopNameActivity", "MeraKhataActivity")
    }

    /** After setContentView: let fixed-height buttons grow if the text did. */
    override fun onContentChanged() {
        super.onContentChanged()
        TextFit.relax(findViewById(android.R.id.content))
        ViewerMode.lockWriteButtons(this)
    }
}
