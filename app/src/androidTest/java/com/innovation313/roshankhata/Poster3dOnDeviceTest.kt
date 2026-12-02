package com.innovation313.roshankhata

import android.content.ContentValues
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.ui.PosterDesigns
import com.innovation313.roshankhata.data.PosterOccasion
import com.innovation313.roshankhata.ui.PosterImage
import com.innovation313.roshankhata.ui.poster3d.CoinFace
import com.innovation313.roshankhata.ui.poster3d.CrateFace
import com.innovation313.roshankhata.ui.poster3d.Hero
import com.innovation313.roshankhata.ui.poster3d.HeroStage
import com.innovation313.roshankhata.ui.poster3d.SealFace
import com.innovation313.roshankhata.ui.poster3d.Studio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Locale

/**
 * The posters' 3D heroes, rendered by Filament on a real Android (11 Oct).
 *
 * Every hero is drawn still, off-screen, at its place's size and checked by
 * numbers: the frame is the size asked for, mostly clear (the poster shows
 * through around it), yet carries a solid object with gold in it. Its poster
 * is then drawn in English and Urdu with the hero in place, and every picture
 * is saved to Download/rtl-proof/ for a person to look at.
 *
 * A phone that cannot run Filament (no OpenGL ES 3.0) skips this; the
 * posters still draw, with flat heroes. So does the emulator's legacy
 * SwiftShader translator (see Studio.isLegacySwiftShader); CI uses ANGLE.
 */
class Poster3dOnDeviceTest {

    private val app: Context = ApplicationProvider.getApplicationContext()

    private fun inLanguage(tag: String): Context {
        val config = Configuration(app.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return app.createConfigurationContext(config)
    }

    @Test
    fun every_hero_renders_in_3d_and_lands_on_its_poster() {
        var ok = false
        Log.i("Poster3D", "starting the engine")
        InstrumentationRegistry.getInstrumentation().runOnMainSync { ok = Studio.engineReady(app) }
        Log.i("Poster3D", "engine available: $ok")
        if (!ok) Log.w("Poster3D", "This device cannot run Filament; the flat heroes are used")
        assumeTrue("Filament not available on this device", ok)
        // CI's emulator runs on ANGLE (swangle_indirect), which takes the full look.
        // The legacy SwiftShader translator draws every material white, and the
        // app shows no 3D there, so there is nothing to check.
        Log.i("Poster3D", "GL driver: ${Studio.glDriver}")
        val lookName = InstrumentationRegistry.getArguments().getString("look")
        assumeTrue("legacy SwiftShader: the app draws flat heroes here", lookName != null || !Studio.isLegacySwiftShader)
        val look = HeroStage.Look.named(lookName)
        Log.i("Poster3D", "look: ${lookName ?: "full"} = $look")

        for (hero in Hero.values()) {
            val r = hero.rect
            val w = r.width().toInt()
            val h = r.height().toInt()
            var stage: HeroStage? = null
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val face = when {
                    hero.face == null -> null
                    hero == Hero.OFFER -> CoinFace.draw(app, 20)
                    // A salon's crate: the proof shows the shop's own glyph, not the model's sprout.
                    hero == Hero.CRATE -> CrateFace.draw("salon")
                    else -> SealFace.draw(app, "Ali Traders", null)
                }
                stage = HeroStage(app, hero, look, face)
                face?.recycle()
            }
            Log.i("Poster3D", "${hero.name}: stage built, rendering the still ${w}x$h")
            val still = runBlocking { withTimeout(30_000L) { withContext(Dispatchers.Main) { stage!!.still(w, h) } } }
            InstrumentationRegistry.getInstrumentation().runOnMainSync { stage!!.destroy() }
            describe(hero.name, still)
            save("hero_${hero.name.lowercase(Locale.ROOT)}.png", still)

            if (lookName == null || lookName == "full") {
                assertEquals(w, still.width)
                assertEquals(h, still.height)
                val px = IntArray(w * h)
                still.getPixels(px, 0, w, 0, 0, w, h)
                var solid = 0
                var gold = 0
                for (p in px) {
                    if (Color.alpha(p) > 200) {
                        solid++
                        // Gold by its hue (red over green over blue, well clear of grey) and
                        // some brightness: lit gold leaf on the seal sits near (155, 125, 65).
                        val r = Color.red(p); val g = Color.green(p); val b = Color.blue(p)
                        if (r > 120 && g > 90 && r > g && g > b && b < r - 50) gold++
                    }
                }
                val clear = px.count { Color.alpha(it) < 10 }
                Log.i("Poster3D", "${hero.name}: $solid solid, $gold gold, $clear clear of ${px.size}")
                assertTrue("${hero.name}: drew too little ($solid solid pixels)", solid > px.size / 60)
                assertTrue("${hero.name}: no gold ($gold)", gold > 200)
                assertTrue("${hero.name}: background not clear ($clear clear pixels)", clear > px.size / 4)
            }

            val occasion = PosterOccasion.values().first { PosterDesigns.hero(it) == hero }
            for (tag in listOf("en", "ur")) {
                val ctx = inLanguage(tag)
                // The coin is struck in the poster's language, as the app does it.
                val heroPic = if (hero == Hero.OFFER && tag != "en") {
                    var st: HeroStage? = null
                    InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        val face = CoinFace.draw(ctx, 20)
                        st = HeroStage(app, hero, look, face)
                        face.recycle()
                    }
                    val pic = runBlocking { withTimeout(30_000L) { withContext(Dispatchers.Main) { st!!.still(w, h) } } }
                    InstrumentationRegistry.getInstrumentation().runOnMainSync { st!!.destroy() }
                    save("hero_${hero.name.lowercase(Locale.ROOT)}_$tag.png", pic)
                    pic
                } else still
                val (bmp, fit) = PosterImage.draw(ctx, PosterImage.Input(
                    occasion = occasion, title = ctx.getString(occasion.title),
                    message = ctx.getString(occasion.message),
                    shopName = if (tag == "ur") "علی ٹریڈرز" else "Ali Traders",
                    phone = "0300 0000000", address = if (tag == "ur") "مین بازار" else "Main Bazaar", logo = null,
                    mark = ctx.getString(R.string.made_with_app), hero = heroPic
                ))
                assertEquals(PosterImage.HEIGHT, bmp.height)
                assertTrue("$tag/${occasion.key}: headline at the floor (${fit.titleSize})", fit.titleSize > 56f)
                save("poster3d_${occasion.key}_$tag.png", bmp)
                bmp.recycle()
                // With nothing at its foot a design may move and grow its hero (PosterBody, 19 Nov 2026): the picture
                // says where, the hero keeps its shape and stays on the picture.
                val (bare, bareFit) = PosterImage.draw(ctx, PosterImage.Input(
                    occasion = occasion, title = ctx.getString(occasion.title),
                    message = ctx.getString(occasion.message),
                    shopName = if (tag == "ur") "علی ٹریڈرز" else "Ali Traders",
                    phone = null, address = null, logo = null, mark = null, hero = heroPic
                ))
                bareFit.hero?.let { place ->
                    assertEquals("$tag/${occasion.key}: the hero lost its shape", r.width() / r.height(), place.width() / place.height(), 0.005f)
                    assertTrue("$tag/${occasion.key}: the hero left the picture ($place)",
                        place.left >= 0f && place.top >= 0f && place.right <= PosterImage.WIDTH && place.bottom <= PosterImage.HEIGHT)
                    assertTrue("$tag/${occasion.key}: the hero shrank", place.height() >= r.height() - 0.5f)
                    save("poster3d_bare_${occasion.key}_$tag.png", bare)
                }
                bare.recycle()
                if (heroPic !== still) heroPic.recycle()
            }
            still.recycle()
        }
    }

    /**
     * The ANR audit of 2 Dec 2026, M2: a change of design destroyed the live 3D stage with three waits for the GPU and
     * built the next one (its model read from assets, its face drawn) on the main thread, and the engine itself started
     * inside the first drawing — seconds while the first frame's shaders compiled (5.3 s on this emulator). Now: five
     * changes 200 ms apart (the arrows tapped quickly) must leave the main thread free — its longest stall, measured
     * by a heartbeat posted every 16 ms, under 700 ms — the last design's live poster must come back with its own
     * hero, and nothing may be left behind: every stage let go is destroyed once the GPU is done ([Studio.lettingGo]
     * back to 0) and, once the screen is closed, no stage is alive ([HeroStage.alive] back to where it was).
     * The follow-up of the same day: the changes stalled 1,406 ms inside Engine.destroyRenderer (each stage had its own
     * renderer; the stages now share [Studio.renderer]), and the screen's close waited 1.6-3.4 s in
     * Studio.surfaceGoing's flushAndWait; the close is now under the same budget.
     */
    @Test
    fun five_design_changes_200ms_apart_keep_the_main_thread_free() {
        com.innovation313.roshankhata.data.BusinessProfile.setBusinessName(app, "Ali Traders")
        // A design with a 3D hero to start on, so the first change lets a live stage go.
        val first = PosterOccasion.values().first { PosterDesigns.hero(it) != null && it != PosterOccasion.NEW_STOCK }
        app.getSharedPreferences("poster", Context.MODE_PRIVATE).edit().putString("occasion", first.key).commit()
        val instr = InstrumentationRegistry.getInstrumentation()
        fun <T> onMain(read: () -> T): T {
            var v: T? = null
            instr.runOnMainSync { v = read() }
            @Suppress("UNCHECKED_CAST")
            return v as T
        }
        fun waitFor(ms: Long, what: () -> Boolean): Boolean {
            val end = SystemClock.elapsedRealtime() + ms
            while (SystemClock.elapsedRealtime() < end) {
                if (onMain(what)) return true
                SystemClock.sleep(100)
            }
            return onMain(what)
        }
        val aliveBefore = onMain { HeroStage.alive }
        val closing = MainWatch()
        ActivityScenario.launch(PosterActivity::class.java).use { scenario ->
            fun proof(): PosterActivity.Proof {
                var p: PosterActivity.Proof? = null
                scenario.onActivity { p = it.proof() }
                return p!!
            }
            // The screen starts the engine itself, after its first frame.
            waitFor(30_000) { Studio.ready }
            Log.i("Poster3D", "GL driver: ${Studio.glDriver}; 3D ready: ${onMain { Studio.ready }}")
            assumeTrue("this device draws the posters flat: no 3D stage to change", onMain { Studio.ready })
            val up = SystemClock.elapsedRealtime() + 60_000
            while (SystemClock.elapsedRealtime() < up && !(proof().liveUp && proof().state.contains("stage=true"))) SystemClock.sleep(100)
            assertTrue("the first design's live 3D poster never came up: ${proof().state}", proof().liveUp && proof().state.contains("stage=true"))

            val watch = MainWatch().apply { start() }
            repeat(5) {
                scenario.onActivity { it.findViewById<android.view.View>(R.id.btnNextDesign).performClick() }
                SystemClock.sleep(200)
            }
            // The last design settles: its live poster comes back (with its own 3D hero when it has one).
            val back = SystemClock.elapsedRealtime() + 30_000
            while (SystemClock.elapsedRealtime() < back && !proof().liveUp) SystemClock.sleep(100)
            SystemClock.sleep(1_000)
            watch.stop()
            val last = proof()
            val chosen = PosterOccasion.byKey(app.getSharedPreferences("poster", Context.MODE_PRIVATE).getString("occasion", null))
            val report = "five changes 200 ms apart: the main thread's longest stall ${watch.longestMs} ms (budget $GAP_BUDGET_MS)" +
                "${if (watch.longestAt.isEmpty()) "" else ", in: ${watch.longestAt}"}; " +
                "now on ${chosen.key}; ${last.state}"
            Log.i("Poster3D", report)
            assertTrue("the last design's live poster never came back: $report", last.liveUp)
            if (PosterDesigns.hero(chosen) != null && chosen != PosterOccasion.NEW_STOCK) {
                assertTrue("the last design has no live 3D stage: $report", last.state.contains("stage=true"))
            }
            assertTrue(report, watch.longestMs < GAP_BUDGET_MS)
            // Every stage let go is destroyed once the GPU has done its work.
            assertTrue("stages let go were never destroyed (${onMain { Studio.lettingGo }} waiting)",
                waitFor(20_000) { Studio.lettingGo == 0 })
            // Closing the screen lets its live stage go with its surface (Studio.surfaceGoing): watched from here.
            closing.start()
        }
        // The screen's end (2 Dec 2026, the follow-up): it waited for the GPU on the main thread (Studio.surfaceGoing's
        // flushAndWait, 1.6-3.4 s on this emulator). The view now keeps its surface until the destroys have run.
        closing.stop()
        val closed = "closing the screen: the main thread's longest stall ${closing.longestMs} ms (budget $GAP_BUDGET_MS)" +
            if (closing.longestAt.isEmpty()) "" else ", in: ${closing.longestAt}"
        Log.i("Poster3D", closed)
        assertTrue(closed, closing.longestMs < GAP_BUDGET_MS)
        // The screen closed: its live stage and any picture's stage are gone too.
        assertTrue("a 3D stage outlived the screen (${onMain { HeroStage.alive }} alive, $aliveBefore before; " +
            "${onMain { Studio.lettingGo }} waiting)",
            waitFor(20_000) { Studio.lettingGo == 0 && HeroStage.alive <= aliveBefore })
    }

    /**
     * The main thread's longest stall while something runs (as BigBookPerfTest's): a thread of its own posts to the
     * main thread every 16 ms and records how late each post ran.
     */
    private class MainWatch {
        private val main = android.os.Handler(android.os.Looper.getMainLooper())
        @Volatile private var running = true
        @Volatile var longestMs = 0L
            private set
        /** The main thread's stack a little into the longest stall (empty when no stall passed 300 ms). */
        @Volatile var longestAt = ""
            private set
        private val thread = Thread {
            while (running) {
                val asked = SystemClock.elapsedRealtime()
                val ran = java.util.concurrent.CountDownLatch(1)
                main.post { ran.countDown() }
                // A stall past 300 ms is caught in the act: the main thread's stack then says WHAT it is doing (a failed run
                // names the call, 2 Dec 2026; the figure alone only said "1050 ms").
                var seen: String? = null
                if (!ran.await(300, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    seen = android.os.Looper.getMainLooper().thread.stackTrace.take(14).joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                    ran.await(10, java.util.concurrent.TimeUnit.SECONDS)
                }
                val late = SystemClock.elapsedRealtime() - asked
                if (late > longestMs) { longestMs = late; if (seen != null) longestAt = seen }
                SystemClock.sleep(16)
            }
        }.apply { name = "main-watch"; isDaemon = true }

        fun start() = thread.start()
        fun stop() { running = false; thread.join(11_000) }
    }

    private companion object {
        /** The audit's budget for a screen's own work on the main thread. */
        const val GAP_BUDGET_MS = 700L
    }

    /**
     * What a frame holds, in the log: a 32×16 grid of brightness (0-9, '.'
     * for clear) and the average colour of the solid pixels. CI pictures
     * cannot always be downloaded; the log always comes back.
     */
    private fun describe(name: String, bmp: Bitmap) {
        val cols = 32
        val rows = 16
        val sb = StringBuilder()
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                val p = bmp.getPixel(x * bmp.width / cols + bmp.width / cols / 2, y * bmp.height / rows + bmp.height / rows / 2)
                if (Color.alpha(p) < 10) sb.append('.')
                else sb.append(((Color.red(p) + Color.green(p) + Color.blue(p)) * 10 / 766).toString())
            }
            Log.i("Poster3D", "$name grid ${"%02d".format(y)} $sb")
            sb.setLength(0)
        }
    }

    private fun save(name: String, bmp: Bitmap) {
        if (Build.VERSION.SDK_INT < 29) return
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/rtl-proof")
        }
        val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        app.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
