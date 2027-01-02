package com.innovation313.roshankhata

import android.app.Activity
import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.TextSize
import com.innovation313.roshankhata.data.Trade
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The phone on its side (22 Dec 2026, the layout audit's P02: rotation is allowed everywhere and no picture showed it):
 * the screens with a head and a pinned foot, where the least height is left, 360 dp tall. English at the normal size and
 * Urdu at the app's 150% ceiling (TextSize.CEILING: a phone set to 200% is drawn at 150%). Pictures to look at, in
 * Download/screen-proof/side-*; run by screen-proof.sh only. The setup and the saving are ScreenProofKit's. Made-up shop.
 */
@RunWith(Parameterized::class)
class ScreenProofSideTest(
    private val look: String,
    private val language: String,
    private val level: Int,
    private val phoneScale: Float
) {

    private val app: Context get() = ApplicationProvider.getApplicationContext()
    private val ui: UiAutomation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    @Before
    fun ready() {
        ScreenProofKit.apply(app, language, level, phoneScale, dark = false, trade = Trade.AGRI)
        ui.setRotation(UiAutomation.ROTATION_FREEZE_90)
        SystemClock.sleep(1500)
        ScreenProofKit.expectLandscape = true
    }

    @After
    fun back() {
        ui.setRotation(UiAutomation.ROTATION_FREEZE_0)
        ui.setRotation(UiAutomation.ROTATION_UNFREEZE)
        ScreenProofKit.reset(app)
    }

    @Test
    fun theScreensOnTheirSide() {
        val seed = EveryScreenOpensTest.seed(app)
        val big = ScreenProofKit.bigAccount(app)
        fun open(cls: Class<out Activity>, extras: Intent.() -> Unit = {}) = Intent(app, cls).apply(extras)
        // BC-2648: 13 of 18 "sideways" pictures were upright; the freeze was lost after the first screens. It is set again before
        // every picture, and a picture that is not wider than tall fails the test after all the others are taken.
        val upright = ArrayList<String>()
        fun shoot(name: String, intent: Intent, settleMs: Long = 1500, then: ((Activity) -> Unit)? = null) {
            ui.setRotation(UiAutomation.ROTATION_FREEZE_90)
            SystemClock.sleep(700)
            ScreenProofKit.shoot(look, app, "$look-$name", intent, settleMs, then)
            if (ScreenProofKit.lastWasWide == false) upright.add(name)
        }

        shoot("01-home", open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) })
        shoot("02-khata", open(KhataActivity::class.java))
        shoot("03-customer", open(PartyDetailActivity::class.java) { putExtra(PartyDetailActivity.EXTRA_PARTY_ID, big) })
        shoot("05-receipt", open(EntryDetailActivity::class.java) {
            putExtra(EntryDetailActivity.EXTRA_ENTRY_ID, seed.entryId)
            putExtra(EntryDetailActivity.EXTRA_PARTY_NAME, "Test Kisan")
        })
        shoot("07-stock-register", open(InspectorReportActivity::class.java))
        shoot("14-bills", open(BillsActivity::class.java))
        shoot("17-counter", open(CounterSaleActivity::class.java), settleMs = 2500)
        shoot("19-sales-report", open(SalesReportActivity::class.java), settleMs = 2500)
        shoot("28-calculator", open(CalculatorActivity::class.java))
        shoot("01b-todays-work", open(AlertsActivity::class.java))
        // Hudhud's choices and pictures (2 Jan 2027) where there is no room for him.
        try {
            for (scene in listOf(HudhudCardScenes.Scene.CHOICES, HudhudCardScenes.Scene.CHOSEN, HudhudCardScenes.Scene.FACE)) {
                shoot(scene.picture, open(MainActivity::class.java) { putExtra(MainActivity.EXTRA_UNLOCKED, true) }, settleMs = 2500) { a -> HudhudCardScenes.open(a, scene) }
            }
        } finally { HudhudCardScenes.done() }
        org.junit.Assert.assertTrue("pictures taken upright, not on their side: $upright", upright.isEmpty())
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun looks(): List<Array<Any>> = listOf(
            arrayOf("side-en-100", "en", TextSize.NORMAL, 1.0f),
            arrayOf("side-ur-150", "ur", TextSize.LARGEST, 1.15f)
        )
    }
}
