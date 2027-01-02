package com.innovation313.roshankhata

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.TextSize
import com.innovation313.roshankhata.data.ThemeMode
import com.innovation313.roshankhata.data.Trade
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.ui.CoachMarkController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue

/**
 * What the two screen-proof tests share (24 Nov 2026): ScreenProofPhoneTest (four looks, every screen) and
 * ScreenProofLangTest (every language at 85/100/150% text, six layout-heavy screens). The seeding, the "returning owner"
 * prefs, the language / text size / theme switching, the made-up large account, the screenshot and its saving live here
 * once, so a change to how a look is set up is made in one place (lesson 128). Moved from ScreenProofPhoneTest unchanged.
 */
object ScreenProofKit {

    const val BIG_NAME = "Test Wholesale Customer"
    const val DAY = 24L * 60 * 60 * 1000

    /**
     * One fixed "now" for every picture of a run (23 Dec 2026, BC-2642): 12:00 of the device's day (before noon, the start of
     * the hour the run began in), so the seeded entries' times of day and the restore line's date are the same in every run
     * and scripts/screen_diff.py sees only real changes. screen-proof.sh also holds the device's own date still. The same
     * function as desktop/src/test/.../ProofClock.kt, which its test (ProofClockTest) holds; taken once, so a run that
     * crosses an hour has one clock.
     */
    fun anchor(real: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Long {
        val c = java.util.Calendar.getInstance(zone).apply {
            timeInMillis = real
            set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        val hourStart = c.timeInMillis
        c.set(java.util.Calendar.HOUR_OF_DAY, 12)
        val noon = c.timeInMillis
        return if (real >= noon) noon else hourStart
    }

    val now: Long by lazy { anchor(System.currentTimeMillis()) }

    /** The old @Before of ScreenProofPhoneTest: a returning owner's prefs, the made-up shop, then the look. */
    fun apply(app: Context, language: String, level: Int, phoneScale: Float, dark: Boolean, trade: Trade) {
        app.getSharedPreferences("language", Context.MODE_PRIVATE).edit().putBoolean("chosen", true).commit()
        // A returning owner: the setup finished (5 Nov 2026, SetupProgress) and the shop's country saved, so
        // Home does not ask an older book's country over the pictures (this emulator's SIM says US).
        app.getSharedPreferences("setup", Context.MODE_PRIVATE).edit().putBoolean("done", true).commit()
        BusinessProfile.setCountry(app, com.innovation313.roshankhata.data.ShopCountry.PAKISTAN)
        app.getSharedPreferences("welcome", Context.MODE_PRIVATE).edit().putBoolean("welcome_seen", true).commit()
        app.getSharedPreferences("home_offers", Context.MODE_PRIVATE).edit().putBoolean("backup_offered", true).commit()
        CoachMarkController.markRun(app)
        // The pictures are of the screens, not of their first-open sheets (one sheet has its own picture).
        com.innovation313.roshankhata.ui.FeatureIntro.markAllSeen(app)
        // Nor of Hudhud's morning greeting, which has its own picture (52).
        com.innovation313.roshankhata.ui.HudhudGreet.greeted(app)
        BalancePrivacy.setHidden(app, false)
        BusinessProfile.setTrade(app, trade)
        BusinessProfile.setBusinessName(app, "Al-Noor Traders")
        // Made-up shop details, so the statement's band and How to pay show (no real number).
        BusinessProfile.setBusinessPhone(app, "0300 0000000")
        BusinessProfile.setBusinessAddress(app, "Main Bazar")
        BusinessProfile.setBankName(app, "Test Bank")
        BusinessProfile.setBankIban(app, "PK00 TEST 0000 0000 0000")
        BusinessProfile.setBankJazzCash(app, "0300 0000001")
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        ui.grantRuntimePermission(app.packageName, Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        // The phone's own text size, under the app's (TextSize multiplies the two, 85%-150%).
        setPhoneFontScale(app, phoneScale)
        TextSize.setLevel(app, level)
        // What every picture of this look must be drawn at, checked before each one (BC-2649).
        expectedFontScale = TextSize.effective(phoneScale, level)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            ThemeMode.set(app, if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
            AppCompatDelegate.setApplicationLocales(
                if (language == "en") LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(language)
            )
        }
    }

    /** The font scale every picture of the current look must be drawn at; null when no look is set. */
    @Volatile var expectedFontScale: Float? = null

    /** True for the sideways look: the activity must be in landscape before its picture is taken. */
    @Volatile var expectLandscape = false

    /**
     * The phone's own text size, and a wait until this process has really been told (BC-2649). The old code closed the shell
     * command's pipe without reading it and slept 500 ms: when a look followed another in the same process, the screen was
     * opened while the process still had the old scale, so "ur-150-night-agri" was drawn at 1.0 x 1.30 = 130%, not 1.15 x
     * 1.30 = 150%. The command's output is read to its end (so it has run) and the process's own configuration is polled.
     */
    fun setPhoneFontScale(app: Context, scale: Float) {
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun put(value: Float) = ui.executeShellCommand("settings put system font_scale $value").use { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).readBytes()
        }
        val until = SystemClock.elapsedRealtime() + 60_000
        while (SystemClock.elapsedRealtime() < until) {
            put(scale)
            val told = SystemClock.elapsedRealtime() + 8_000
            while (SystemClock.elapsedRealtime() < told) {
                if (Math.abs(app.resources.configuration.fontScale - scale) < 0.005f) return
                SystemClock.sleep(200)
            }
            // The setting stood but this process was not told (23 Dec 2026, CI run of ae81860c: still 1.0 after 15 s on a busy
            // emulator). Writing the same value again is no change and tells nobody, so another value goes in between.
            put(if (scale == 1.0f) 1.05f else 1.0f)
            SystemClock.sleep(1_000)
        }
        throw AssertionError("the phone's text size did not become $scale in 60 s (is ${app.resources.configuration.fontScale})")
    }

    /** The old @After: the phone's size, theme and language back to the plain ones. */
    fun reset(app: Context) {
        setPhoneFontScale(app, 1.0f)
        expectedFontScale = null
        expectLandscape = false
        TextSize.setLevel(app, TextSize.NORMAL)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            ThemeMode.set(app, ThemeMode.LIGHT)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
    }

    /** A customer with seven-figure dealings, so every total on the way is wide (made-up name). */
    fun bigAccount(app: Context): Long = runBlocking {
        val dao = KhataDatabase.get(app).khataDao()
        dao.partiesWithBalanceOnce().firstOrNull { it.name == BIG_NAME }?.let { return@runBlocking it.id }
        // A private note (schema 43): its chip under the name on 03-customer.
        val id = dao.insertParty(Party(name = BIG_NAME, phone = "03000000001", village = "Test Village", note = "Test note: pays on the 10th"))
        val now = ScreenProofKit.now
        dao.insertEntry(LedgerEntry(partyId = id, amount = 2_345_678.0, isGiven = true, entryNumber = "RK-900101", timestamp = now - 5 * DAY, note = "Test sale"))
        dao.insertEntry(LedgerEntry(partyId = id, amount = 1_111_111.0, isGiven = false, entryNumber = "RK-900102", timestamp = now - DAY))
        id
    }

    /** The picture was wider than tall (BC-2648): what a sideways look needs to know. Null: no picture was taken. */
    @Volatile var lastWasWide: Boolean? = null

    /** How long what was opened over the screen has before its picture; a scene of two steps asks for more and puts it back. */
    var afterMs = 1500L

    fun shoot(look: String, app: Context, name: String, intent: Intent, settleMs: Long = 1500, then: ((Activity) -> Unit)? = null) {
        lastWasWide = null
        try {
            ActivityScenario.launch<Activity>(intent).use {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                SystemClock.sleep(settleMs)
                // A wrongly labelled set fails here, before its picture is taken (BC-2649).
                var seen = 0f; var landscape = false
                fun look() = it.onActivity { a ->
                    seen = a.resources.configuration.fontScale
                    landscape = a.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                }
                look()
                // The phone turned back by itself between two screens (23 Dec 2026, CI: the second English one, the third Urdu one): it is
                // turned again, the other way first since the same way is no change, before the look is judged.
                var tries = 0
                while (landscape != expectLandscape && expectLandscape && tries++ < 4) {
                    val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
                    ui.setRotation(android.app.UiAutomation.ROTATION_FREEZE_0)
                    SystemClock.sleep(700)
                    ui.setRotation(android.app.UiAutomation.ROTATION_FREEZE_90)
                    SystemClock.sleep(1800)
                    look()
                }
                expectedFontScale?.let { want ->
                    assertTrue("$look/$name is drawn at font scale $seen, the look says $want", Math.abs(seen - want) < 0.011f)
                }
                assertTrue("$look/$name is ${if (landscape) "sideways" else "upright"}, the look says ${if (expectLandscape) "sideways" else "upright"}", landscape == expectLandscape)
                if (then != null) {
                    it.onActivity { a -> then(a) }
                    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                    SystemClock.sleep(afterMs)
                }
                val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                assertTrue("no picture for $name", bmp != null && bmp.width > 0)
                lastWasWide = bmp.width > bmp.height
                save(app, look, "$name.png", bmp)
            }
        } catch (e: AssertionError) {
            throw e
        } catch (e: Exception) {
            // One screen that cannot open must not cost the others' pictures; its name says it is missing.
            android.util.Log.e("ScreenProof", "$look/$name failed", e)
        }
    }

    /** Saved to Download/screen-proof/<look>/<name>; screen-proof.sh pulls the folder and the workflow publishes it. */
    fun save(app: Context, look: String, name: String, bmp: Bitmap) {
        if (Build.VERSION.SDK_INT < 29) return
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/screen-proof/$look")
        }
        val resolver = app.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
