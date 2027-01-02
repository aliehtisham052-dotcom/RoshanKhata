package com.innovation313.roshankhata

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.TextSize
import com.innovation313.roshankhata.data.Trade
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.ui.HudhudSheet
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Nothing in Hudhud's sheet stands on anything else (23 Dec 2026, BC-2742; the owner's phone, BC-2710): the real sheet on a real Android
 * with a long list and a long text, at the top, in the middle and at the end of its scroll, with the check row down and up. What can be
 * SEEN of every word and button is measured in the window's own pixels ([View.getGlobalVisibleRect] cuts by a parent only where that
 * parent really cuts), and no two may share any. The pictures of 22 Dec showed the fault and nobody looked; this looks.
 *
 * English and Urdu, day and night, on a 360 dp and a 320 dp wide phone and on its side, from 85% text to the phone's own 200%
 * (the app's own size left at normal, which passes the phone's through whole: TextSize.wrap). Made-up customers. Each state's picture is
 * kept for a person to look at (scripts/screen-proof.sh publishes them under states-…).
 */
@RunWith(Parameterized::class)
class HudhudSheetOverlapOnDeviceTest(
    private val name: String,
    private val language: String,
    private val widthDp: Int,
    private val percent: Int,
    private val dark: Boolean,
    private val side: Boolean
) {

    private val app: Context get() = ApplicationProvider.getApplicationContext()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun shell(command: String) {
        // Read to its end, so the command has run before the next line.
        android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }

    @Before
    fun ready() {
        shell(if (side) "wm size 1280x720" else "wm size 720x1280")
        shell("wm density ${720 * 160 / widthDp}")
        ScreenProofKit.apply(app, language, if (percent == 85) TextSize.SMALL else TextSize.NORMAL, if (percent == 85) 1f else percent / 100f, dark = dark, trade = Trade.KIRYANA)
        runBlocking {
            val dao = KhataDatabase.get(app).khataDao()
            val known = dao.partiesWithBalanceOnce().map { it.name }.toSet()
            for ((i, who) in PEOPLE.withIndex()) if (who !in known) {
                val id = dao.insertParty(Party(name = who, phone = "0300000010$i"))
                dao.insertEntry(LedgerEntry(partyId = id, amount = 1_234_567.0 + i, isGiven = true, entryNumber = "RK-97110$i", timestamp = System.currentTimeMillis()))
            }
        }
    }

    @After
    fun back() {
        ScreenProofKit.reset(app)
        shell("wm size reset")
        shell("wm density reset")
    }

    private fun onMain(work: () -> Unit) = instrumentation.runOnMainSync(work)

    private fun waitFor(ms: Long, check: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + ms
        while (SystemClock.uptimeMillis() < end) {
            var ok = false
            onMain { ok = check() }
            if (ok) return true
            SystemClock.sleep(100)
        }
        return false
    }

    private fun label(v: View): String {
        val id = if (v.id == View.NO_ID) v.javaClass.simpleName else runCatching { v.resources.getResourceEntryName(v.id) }.getOrDefault("?")
        return id + ((v as? TextView)?.text?.take(14)?.let { "\"$it\"" } ?: "")
    }

    /** Every word, button and box that can be seen, and his sky as one piece (he stands on his perch in it on purpose). */
    private fun pieces(root: View): List<Pair<String, Rect>> {
        val out = ArrayList<Pair<String, Rect>>()
        fun walk(v: View) {
            if (v.visibility != View.VISIBLE) return
            if (v.id == R.id.hudSky || v is TextView || v is ImageButton) {
                val r = Rect()
                val empty = v is TextView && v.text.isNullOrBlank() && v.hint.isNullOrBlank()
                if (!empty && v.getGlobalVisibleRect(r) && !r.isEmpty) out += label(v) to r
            } else if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        return out
    }

    private fun overlaps(root: View): List<String> {
        val all = pieces(root)
        val out = ArrayList<String>()
        for (i in all.indices) for (j in i + 1 until all.size) {
            val both = Rect(all[i].second)
            // One pixel may be shared by rounding.
            if (both.intersect(all[j].second) && both.width() > 1 && both.height() > 1) out += "${all[i].first} ${all[i].second} on ${all[j].first} ${all[j].second}"
        }
        return out
    }

    private fun root(sheet: BottomSheetDialog): View = sheet.findViewById<View>(R.id.hudSky)!!.parent as View

    /** Asks [question] by what the screen's language calls it, waits for its card and hands the sheet over; closes it after. */
    private fun asked(question: Int, then: (BottomSheetDialog) -> Unit) {
        val home = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_UNLOCKED, true)
        ActivityScenario.launch<Activity>(home).use { scenario ->
            var sheet: BottomSheetDialog? = null
            scenario.onActivity { a -> sheet = HudhudSheet.open(a, ask = a.getString(question), speak = false) }
            assertNotNull("the sheet did not open", sheet)
            val s = sheet!!
            val scroll = s.findViewById<NestedScrollView>(R.id.hudScroll)!!
            assertTrue("no long answer came", waitFor(10_000) { scroll.canScrollVertically(1) && s.findViewById<View>(R.id.btnHudOpen)!!.visibility == View.VISIBLE })
            SystemClock.sleep(600)
            then(s)
            onMain { s.dismiss() }
        }
    }

    /** The sheet at its top, middle and end: nothing on anything else; [state]'s picture kept. */
    private fun clear(sheet: BottomSheetDialog, state: String) {
        val scroll = sheet.findViewById<NestedScrollView>(R.id.hudScroll)!!
        onMain { scroll.scrollTo(0, 0) }
        SystemClock.sleep(200)
        instrumentation.uiAutomation.takeScreenshot()?.let { ScreenProofKit.save(app, "states-$name", "$state.png", it) }
        for (part in listOf(0f, 0.5f, 1f)) onMain {
            scroll.scrollTo(0, ((scroll.getChildAt(0).height - scroll.height).coerceAtLeast(0) * part).toInt())
            assertEquals("$name, $state, scrolled to $part", emptyList<String>(), overlaps(root(sheet)))
        }
    }

    /**
     * The choices as rows, the one tapped with its answer in it, and the pictures the book keeps (2 Jan 2027, [HudhudCardScenes]): nothing
     * stands on anything, every row is at least 48 dp to touch, and a tap opens the answer in its own row with the others still under it.
     */
    @Test
    fun theChoicesAndThePicturesStandOnNothing() {
        val home = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_UNLOCKED, true)
        try {
            ActivityScenario.launch<Activity>(home).use { scenario ->
                HudhudSheet.arrived = true
                for (scene in HudhudCardScenes.Scene.values()) {
                    if (scene == HudhudCardScenes.Scene.CHOSEN) continue
                    var opened: BottomSheetDialog? = null
                    scenario.onActivity { a -> opened = HudhudCardScenes.open(a, scene) }
                    val sheet = opened!!
                    val part = if (scene == HudhudCardScenes.Scene.CHOICES) R.id.hudOptions else R.id.hudPictures
                    assertTrue("$name: no card for $scene", waitFor(15_000) { sheet.findViewById<ViewGroup>(part)!!.let { it.visibility == View.VISIBLE && it.childCount > 0 } })
                    SystemClock.sleep(1200)
                    clear(sheet, scene.picture)
                    if (scene == HudhudCardScenes.Scene.CHOICES) chosen(sheet)
                    onMain { sheet.dismiss() }
                    assertTrue(waitFor(5_000) { !HudhudSheet.isOpen() })
                }
            }
        } finally { HudhudCardScenes.done() }
    }

    private fun chosen(sheet: BottomSheetDialog) {
        val density = sheet.context.resources.displayMetrics.density
        fun tall(rows: List<View>) = rows.forEach { assertTrue("$name: a row ${it.height / density} dp high", it.height >= 47.5f * density) }
        // The heading, three choices, "none of these".
        onMain { val all = HudhudCardScenes.rows(sheet); assertEquals(name, 5, all.size); tall(all.drop(1)); all[1].performClick() }
        val head = sheet.findViewById<ViewGroup>(R.id.hudOpened)!!
        assertTrue("$name: the answer did not open in its row", waitFor(15_000) { head.visibility == View.VISIBLE && sheet.findViewById<View>(R.id.tvHudFigure)!!.isShown })
        SystemClock.sleep(900)
        clear(sheet, HudhudCardScenes.Scene.CHOSEN.picture)
        onMain { val left = HudhudCardScenes.rows(sheet); assertEquals("$name: the other choices", 2, left.size); tall(left); head.getChildAt(0).performClick() }
        assertTrue("$name: the row did not close", waitFor(5_000) { head.visibility == View.GONE && HudhudCardScenes.rows(sheet).size == 5 })
    }

    /**
     * The sheet's states one after another in one sheet, as an owner meets them: his greeting, a short word, a list, a long text, an entry's
     * form, a question back, which of two men, words he cannot place, and a matter of faith with its verses and the tabs.
     */
    @Test
    fun everyStateStandsOnNothing() {
        val faith = com.innovation313.roshankhata.ui.HudhudPrefs.faithMode(app)
        com.innovation313.roshankhata.ui.HudhudPrefs.setFaithMode(app, com.innovation313.roshankhata.data.FaithMode.REVEALED)
        try {
            val home = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_UNLOCKED, true)
            ActivityScenario.launch<Activity>(home).use { scenario ->
                // He stands there at once: his flight in is not what is looked at here.
                HudhudSheet.arrived = true
                var opened: BottomSheetDialog? = null
                scenario.onActivity { a -> opened = HudhudSheet.open(a, speak = false) }
                val sheet = opened!!
                SystemClock.sleep(1200)
                clear(sheet, "01-greeting")
                val states = listOf(
                    "02-short" to "kaise ho", "03-list" to sheet.context.getString(R.string.vq_who_owes_most), "04-long-text" to sheet.context.getString(R.string.faq_q_backup),
                    "05-entry" to "Zarnosh Traders ko 500 diye", "06-choice" to "Zarnosh Traders 500", "07-which-man" to "Saleem ko 500 diye",
                    "08-not-understood" to "qwrt zxcv plmk", "09-verses" to "tawheed kya hai", "10-back-to-the-shop" to "Zarnosh Traders ka kitna baqaya hai"
                )
                for ((state, words) in states) {
                    onMain {
                        sheet.findViewById<TextView>(R.id.etHudAsk)!!.text = words
                        sheet.findViewById<View>(R.id.btnHudMic)!!.performClick()
                    }
                    // His question over the card, and the round button awake again: the answer is there.
                    assertTrue("$name: no answer to $state", waitFor(15_000) {
                        sheet.findViewById<TextView>(R.id.tvHudHeard)!!.text.contains(words.take(8)) && sheet.findViewById<View>(R.id.btnHudMic)!!.alpha == 1f &&
                            sheet.findViewById<TextView>(R.id.tvHudState)!!.text.isBlank()
                    })
                    SystemClock.sleep(900)
                    clear(sheet, state)
                    // An answer reads from its start: only the greeting stands in the middle (BC-3921).
                    onMain {
                        val lines = sheet.findViewById<TextView>(R.id.tvHudLines)!!
                        val laid = lines.layout
                        if (lines.isShown && laid != null) for (i in 0 until laid.lineCount) {
                            assertTrue("$name, $state: line $i is in the middle", laid.getParagraphAlignment(i) != android.text.Layout.Alignment.ALIGN_CENTER)
                        }
                    }
                }
                onMain { sheet.dismiss() }
            }
        } finally {
            com.innovation313.roshankhata.ui.HudhudPrefs.setFaithMode(app, faith)
        }
    }

    /**
     * With his voice on: a phone that has a voice shows him speaking, one without says so on the card; either way nothing stands on
     * anything. The shade's picture is kept too, for a person to look at; once the sheet closes nothing of his is left in the shade.
     */
    @Test
    fun speakingOrNoVoiceStandsOnNothing() {
        val home = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_UNLOCKED, true)
        ActivityScenario.launch<Activity>(home).use { scenario ->
            var opened: BottomSheetDialog? = null
            scenario.onActivity { a -> opened = HudhudSheet.open(a, ask = a.getString(R.string.faq_q_backup), speak = true) }
            val sheet = opened!!
            SystemClock.sleep(6000)
            clear(sheet, "11-speaking-or-no-voice")
            shell("cmd statusbar expand-notifications")
            SystemClock.sleep(1500)
            instrumentation.uiAutomation.takeScreenshot()?.let { ScreenProofKit.save(app, "states-$name", "12-shade.png", it) }
            shell("cmd statusbar collapse")
            onMain { sheet.dismiss() }
            val shade = app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            assertTrue("$name: his sign outlived the sheet", waitFor(5000) { shade.activeNotifications.none { it.notification.channelId == "assistant_speaking" } })
        }
    }

    private fun checkAll(sheet: BottomSheetDialog, what: String) {
        val scroll = sheet.findViewById<NestedScrollView>(R.id.hudScroll)!!
        val check = sheet.findViewById<View>(R.id.hudCheckRow)!!
        for (row in listOf(View.GONE, View.VISIBLE)) {
            onMain { check.visibility = row }
            instrumentation.waitForIdleSync()
            SystemClock.sleep(400)
            for (part in listOf(0f, 0.5f, 1f)) {
                var faults = emptyList<String>()
                onMain {
                    scroll.scrollTo(0, ((scroll.getChildAt(0).height - scroll.height).coerceAtLeast(0) * part).toInt())
                    faults = overlaps(root(sheet))
                }
                assertEquals("$name, $what, check row ${row == View.VISIBLE}, scrolled to $part", emptyList<String>(), faults)
            }
            // Scrolled to, the card's own button is whole, so it can be tapped.
            onMain {
                val open = sheet.findViewById<View>(R.id.btnHudOpen)!!
                open.requestRectangleOnScreen(Rect(0, 0, open.width, open.height), true)
                val seen = Rect()
                assertTrue("$name, $what: the button is out of reach", open.getGlobalVisibleRect(seen))
                assertTrue("$name, $what: the button is cut: $seen of ${open.width}x${open.height}", seen.width() >= open.width - 1 && seen.height() >= open.height - 1)
                scroll.scrollTo(0, 0)
            }
        }
    }

    @Test
    fun aLongListStandsOnNothing() = asked(R.string.vq_who_owes_most) { checkAll(it, "list") }

    @Test
    fun aLongTextStandsOnNothing() = asked(R.string.faq_q_backup) { checkAll(it, "text") }

    /** The first chip is in sight at the reading start, right to left too (BC-2743). */
    @Test
    fun theChipsRowOpensAtItsStart() = asked(R.string.vq_who_owes_most) { sheet ->
        onMain {
            val row = sheet.findViewById<ViewGroup>(R.id.hudChips)!!
            val first = row.getChildAt(0)
            assertTrue("$name: more than two lines of chips", (0 until row.childCount).map { row.getChildAt(it).top }.distinct().size <= 2)
            // Under the card at large text: scrolled down to, never sideways.
            sheet.findViewById<NestedScrollView>(R.id.hudScroll)!!.let { it.scrollTo(0, it.getChildAt(0).height) }
            val seen = Rect()
            assertTrue("$name: the first chip is out of sight", first.getGlobalVisibleRect(seen))
            assertTrue("$name: the first chip is cut", seen.width() >= minOf(first.width, row.width) - 1)
        }
    }

    /** The answer has room: at least a third of the sheet, whatever the text size; and the round button's halo reaches nothing beside it. */
    @Test
    fun theAnswerHasRoomAndTheHaloIsClear() = asked(R.string.vq_who_owes_most) { sheet ->
        onMain {
            val answer = sheet.findViewById<View>(R.id.hudAnswerFrame)!!
            val whole = root(sheet)
            // On its side the phone is short and his sky is gone already.
            if (!side) assertTrue("$name: ${answer.height} of ${whole.height}", answer.height * 3 >= whole.height)
            fun on(v: View) = Rect().also { r -> val at = IntArray(2); v.getLocationInWindow(at); r.set(at[0], at[1], at[0] + v.width, at[1] + v.height) }
            val halo = on(sheet.findViewById(R.id.hudVoiceRing)!!)
            assertTrue("$name: the halo runs into the box", !Rect.intersects(halo, on(sheet.findViewById(R.id.etHudAsk)!!)))
            assertTrue("$name: the halo runs out of the sheet", on(whole).contains(halo))
            val more = sheet.findViewById<View>(R.id.hudMore)!!
            if (more.parent === whole) assertTrue("$name: the halo runs into the chips", !Rect.intersects(halo, on(more)))
        }
    }

    /** What he asks back is answered without scrolling: each choice and the way out whole on the screen, at every text size, and no other chip. */
    @Test
    fun theChoicesAreAlwaysInSight() {
        val home = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_UNLOCKED, true)
        ActivityScenario.launch<Activity>(home).use { scenario ->
            var sheet: BottomSheetDialog? = null
            scenario.onActivity { a -> sheet = HudhudSheet.open(a, ask = "Zarnosh Traders 500", speak = false) }
            val choices = sheet!!.findViewById<ViewGroup>(R.id.hudChoices)!!
            assertTrue("$name: he did not ask which way", waitFor(10_000) { choices.isShown && choices.childCount == 3 })
            SystemClock.sleep(600)
            onMain {
                for (i in 0 until choices.childCount) {
                    val c = choices.getChildAt(i)
                    val seen = Rect()
                    assertTrue("$name: choice $i is out of sight", c.getGlobalVisibleRect(seen))
                    assertTrue("$name: choice $i is cut", seen.width() >= c.width - 1 && seen.height() >= c.height - 1)
                }
                assertTrue("$name: general chips stand by the question", !sheet!!.findViewById<View>(R.id.hudMore)!!.isShown)
                assertEquals(name, emptyList<String>(), overlaps(root(sheet!!)))
                sheet!!.dismiss()
            }
        }
    }

    /** The check itself: with the cut taken away, as it was on 22 Dec, it finds the fault. */
    @Test
    fun theCheckFindsTheFaultItIsFor() = asked(R.string.faq_q_backup) { sheet ->
        onMain {
            (sheet.findViewById<View>(R.id.hudScroll)!!.parent as ViewGroup).clipChildren = false
            assertTrue("the old fault was not seen", overlaps(root(sheet)).isNotEmpty())
        }
    }

    companion object {
        private val PEOPLE = listOf("Zarnosh Traders", "Qeemat Brothers", "Test Bakery Lane Two", "Test Dairy Corner", "Test Tailor Master", "Saleem Khan", "Saleem Akhtar")

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun looks(): List<Array<Any>> {
            fun look(language: String, width: Int, percent: Int, dark: Boolean = false, side: Boolean = false) =
                arrayOf<Any>("$language-$width-$percent${if (dark) "-night" else ""}${if (side) "-side" else ""}", language, width, percent, dark, side)
            return listOf(
                look("en", 360, 85), look("en", 360, 100, dark = true), look("en", 360, 150), look("en", 320, 200),
                look("ur", 360, 100), look("ur", 360, 150, dark = true), look("ur", 320, 200, dark = true), look("en", 360, 100, side = true), look("ur", 360, 100, side = true)
            )
        }
    }
}
