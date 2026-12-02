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
        val closeLog = CloseLog(app.applicationContext as android.app.Application)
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
                "now on ${chosen.key}; ${last.state}; ${watch.report(watch.startedNs)}"
            Log.i("Poster3D", report)
            watch.logSamples("five changes")
            assertTrue("the last design's live poster never came back: $report", last.liveUp)
            if (PosterDesigns.hero(chosen) != null && chosen != PosterOccasion.NEW_STOCK) {
                assertTrue("the last design has no live 3D stage: $report", last.state.contains("stage=true"))
            }
            assertTrue(report, watch.longestMs < GAP_BUDGET_MS)
            // Every stage let go is destroyed once the GPU has done its work.
            assertTrue("stages let go were never destroyed (${onMain { Studio.lettingGo }} waiting)",
                waitFor(20_000) { Studio.lettingGo == 0 })
            // Closing the screen lets its live stage go with its surface (Studio.surfaceGoing): watched from here, with
            // each activity's lifecycle callbacks and window frames logged, so a stall is put to whose work it was.
            scenario.onActivity { closeLog.start(it) }
            closing.start()
        }
        // The screen's end (2 Dec 2026, the follow-up): it waited for the GPU on the main thread (Studio.surfaceGoing's
        // flushAndWait, 1.6-3.4 s on this emulator). The view now keeps its surface until the destroys have run.
        // The first run after that saw 937 ms, one stack at 300 ms in a MaterialShapeDrawable outline: one sample says
        // where a stall happened to be, so the stall is now sampled every 100 ms and set beside the lifecycle and frame log.
        closing.stop()
        // Frame metrics come a moment after their frame; the screen underneath has drawn by then too.
        SystemClock.sleep(CLOSE_SETTLE_MS)
        instr.runOnMainSync { closeLog.stop() }
        closing.logSamples("closing")
        closeLog.log()
        val why = "${closing.report(closeLog.t0)} || ${closeLog.summary()}"
        val closed = "closing the screen: the main thread's longest stall ${closing.longestMs} ms (budget $GAP_BUDGET_MS)" +
            "${if (closing.longestAt.isEmpty()) "" else ", in: ${closing.longestAt}"}; $why"
        Log.i("Poster3D", closed)
        // The screen's own work first: its lifecycle callbacks and its window's frames while it closed.
        val own = closeLog.worst("PosterActivity")
        assertTrue("the poster screen's own close work took ${own.second} ms (${own.first}), budget $GAP_BUDGET_MS; $why",
            own.second < GAP_BUDGET_MS)
        // Then everything on the main thread while it closed, whoever's it was (the budget is the same).
        assertTrue(closed, closing.longestMs < GAP_BUDGET_MS)
        // The screen closed: its live stage and any picture's stage are gone too.
        assertTrue("a 3D stage outlived the screen (${onMain { HeroStage.alive }} alive, $aliveBefore before; " +
            "${onMain { Studio.lettingGo }} waiting)",
            waitFor(20_000) { Studio.lettingGo == 0 && HeroStage.alive <= aliveBefore })
    }

    /**
     * The main thread's stalls while something runs (as BigBookPerfTest's): a thread of its own posts to the main thread
     * every 16 ms and records how late each post ran. A post still waiting after [SAMPLE_FROM_MS] is a stall caught in
     * the act: the main thread's stack is sampled then and every [SAMPLE_EVERY_MS] until the post runs (2 Dec 2026: a
     * single stack at 300 ms named where a 937 ms stall happened to be, not what it spent its time on), and [report]
     * says which frames the samples share — the app's own, the message being handled, the phase (traversal, lifecycle).
     */
    private class MainWatch {
        class Stall(val startNs: Long) {
            @Volatile var ms = 0L
            val samples = mutableListOf<List<StackTraceElement>>()
        }

        private val main = android.os.Handler(android.os.Looper.getMainLooper())
        @Volatile private var running = true
        @Volatile var startedNs = 0L
            private set
        @Volatile var longestMs = 0L
            private set
        /** The longest stall's first sample (empty when no stall passed [SAMPLE_FROM_MS]). */
        @Volatile var longestAt = ""
            private set
        val stalls: MutableList<Stall> = java.util.Collections.synchronizedList(mutableListOf())
        private val thread = Thread {
            val mainThread = android.os.Looper.getMainLooper().thread
            while (running) {
                val asked = System.nanoTime()
                val ran = java.util.concurrent.CountDownLatch(1)
                main.post { ran.countDown() }
                var stall: Stall? = null
                if (!ran.await(SAMPLE_FROM_MS, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    val st = Stall(asked)
                    do {
                        st.samples.add(mainThread.stackTrace.toList())
                    } while (!ran.await(SAMPLE_EVERY_MS, java.util.concurrent.TimeUnit.MILLISECONDS) &&
                        System.nanoTime() - asked < SAMPLE_FOR_NS)
                    ran.await(10, java.util.concurrent.TimeUnit.SECONDS)
                    st.ms = (System.nanoTime() - asked) / 1_000_000
                    stalls += st
                    stall = st
                }
                val late = (System.nanoTime() - asked) / 1_000_000
                if (late > longestMs) {
                    longestMs = late
                    longestAt = stall?.samples?.firstOrNull()?.let { short(it, 14) } ?: ""
                }
                SystemClock.sleep(16)
            }
        }.apply { name = "main-watch"; isDaemon = true }

        fun start() {
            startedNs = System.nanoTime()
            thread.start()
        }

        fun stop() { running = false; thread.join(11_000) }

        /**
         * What the stalls' samples share, [t0] the time the offsets count from: each stall (when, how long, how many
         * samples); the app's frames by how many samples hold them; the message the main thread was handling (the
         * frames just above Looper); the phase (traversal: measure, layout, draw; or a lifecycle step); the leaf frame.
         */
        fun report(t0: Long): String {
            val all = synchronized(stalls) { stalls.toList() }
            if (all.isEmpty()) return "no stall over $SAMPLE_FROM_MS ms"
            val samples = all.flatMap { it.samples }
            val app = samples.flatMap { s -> s.filter { it.className.startsWith("com.innovation313") }.map { frame(it) }.distinct() }
            val phase = samples.flatMap { s -> s.map { "${it.className.substringAfterLast('.')}.${it.methodName}" }.filter { it in PHASES }.distinct() }
            return "${all.size} stall(s): " + all.joinToString { "+${(it.startNs - t0) / 1_000_000} ms for ${it.ms} ms (${it.samples.size} samples)" } +
                " | app frames: " + top(app, 8).ifEmpty { "none" } +
                " | message: " + top(samples.map { messageOf(it) }, 4) +
                " | phase: " + top(phase, 10).ifEmpty { "none" } +
                " | leaf: " + top(samples.mapNotNull { it.firstOrNull()?.let { e -> frame(e) } }, 5) +
                " | of ${samples.size} samples"
        }

        /** Every sample in the log, deep enough to see the view or the callback (logcat is the CI's artifact). */
        fun logSamples(what: String) {
            val all = synchronized(stalls) { stalls.toList() }
            all.forEachIndexed { i, st ->
                st.samples.take(SAMPLES_LOGGED).forEachIndexed { j, s ->
                    Log.i("Poster3D", "$what stall ${i + 1} (${st.ms} ms) sample ${j + 1}: ${short(s, 48)}")
                }
            }
        }

        private companion object {
            fun frame(e: StackTraceElement) = "${e.className.substringAfterLast('.')}.${e.methodName}:${e.lineNumber}"
            fun short(s: List<StackTraceElement>, n: Int) = s.take(n).joinToString(" <- ") { frame(it) }
            fun top(keys: List<String>, n: Int) = keys.groupingBy { it }.eachCount().entries
                .sortedByDescending { it.value }.take(n).joinToString("; ") { "${it.key} x${it.value}" }

            /** The message being handled: the two frames above Looper's loop (the handler and what it runs). */
            fun messageOf(s: List<StackTraceElement>): String {
                val i = s.indexOfFirst { it.className == "android.os.Looper" }
                if (i <= 0) return "?"
                return (maxOf(0, i - 3) until i).reversed().joinToString(" > ") { frame(s[it]) }
            }

            val PHASES = setOf(
                "Choreographer.doFrame", "Choreographer.doCallbacks",
                "ViewRootImpl.performTraversals", "ViewRootImpl.performMeasure", "ViewRootImpl.performLayout",
                "ViewRootImpl.performDraw", "ViewRootImpl.draw", "ViewRootImpl.dispatchResized", "ViewRootImpl.doDie",
                "ThreadedRenderer.draw", "ThreadedRenderer.updateRootDisplayList", "ThreadedRenderer.destroyHardwareResources",
                "View.updateDisplayListIfDirty", "View.rebuildOutline", "View.setBackgroundBounds", "View.dispatchWindowFocusChanged",
                "TransactionExecutor.execute", "ActivityThread.handlePauseActivity", "ActivityThread.handleStopActivity",
                "ActivityThread.handleDestroyActivity", "ActivityThread.handleResumeActivity", "ActivityThread.handleStartActivity",
                "ActivityThread.handleWindowVisibility", "ActivityThread.handleTopResumedActivityChanged",
                "Instrumentation.callActivityOnPause", "Instrumentation.callActivityOnStop", "Instrumentation.callActivityOnDestroy"
            )
        }
    }

    /**
     * What the main thread does for each activity while the screen closes (2 Dec 2026): each lifecycle callback's own
     * time (Android 10's pre and post callbacks around it) and each window frame whose main-thread part passes
     * [FRAME_LOGGED_MS] (FrameMetrics: input, animation, measure and layout, draw, sync; the unknown delay before it is
     * shown but not counted, as it is other work) — the poster
     * screen's and the one that comes back under it. Start and stop on the main thread.
     */
    private class CloseLog(private val app: android.app.Application) : android.app.Application.ActivityLifecycleCallbacks {
        class Frame(val who: String, val atMs: Long, val mainMs: Long, val parts: String)

        /** When the close began ([start]): the log's offsets and the watch's count from here. */
        @Volatile var t0 = System.nanoTime()
            private set
        private val events: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
        /** Each callback's main-thread time, "PosterActivity.onStop" to ms. */
        private val spent: MutableMap<String, Long> = java.util.Collections.synchronizedMap(LinkedHashMap())
        private val frames: MutableList<Frame> = java.util.Collections.synchronizedList(mutableListOf())
        private val began = HashMap<String, Long>()
        private var metricsThread: android.os.HandlerThread? = null
        private var metricsHandler: android.os.Handler? = null
        private val watched = mutableListOf<Pair<android.view.Window, android.view.Window.OnFrameMetricsAvailableListener>>()

        private fun at(ns: Long) = (ns - t0) / 1_000_000
        private fun name(a: android.app.Activity) = a.javaClass.simpleName

        fun start(poster: android.app.Activity) {
            t0 = System.nanoTime()
            val t = android.os.HandlerThread("close-frames").apply { start() }
            metricsThread = t
            metricsHandler = android.os.Handler(t.looper)
            app.registerActivityLifecycleCallbacks(this)
            watch(poster)
        }

        fun stop() {
            app.unregisterActivityLifecycleCallbacks(this)
            for ((w, l) in watched) runCatching { w.removeOnFrameMetricsAvailableListener(l) }
            watched.clear()
            metricsThread?.quitSafely()
            metricsThread = null
            metricsHandler = null
        }

        private fun watch(a: android.app.Activity) {
            val handler = metricsHandler ?: return
            if (Build.VERSION.SDK_INT < 26 || watched.any { it.first === a.window }) return
            val who = name(a)
            val l = android.view.Window.OnFrameMetricsAvailableListener { _, m, _ ->
                val parts = PARTS.map { (id, n) -> n to m.getMetric(id) / 1_000_000 }
                // The frame's own main-thread work; "delay" (the main thread busy with something else before the frame
                // began) is shown, not counted to this window.
                val mainMs = parts.filter { it.first != "delay" }.sumOf { it.second }
                if (mainMs >= FRAME_LOGGED_MS) frames += Frame(who, at(m.getMetric(android.view.FrameMetrics.INTENDED_VSYNC_TIMESTAMP)),
                    mainMs, parts.filter { it.second > 0 }.joinToString(" ") { "${it.first} ${it.second}" })
            }
            runCatching {
                a.window.addOnFrameMetricsAvailableListener(l, handler)
                watched += a.window to l
            }
        }

        private fun pre(a: android.app.Activity, what: String) {
            val now = System.nanoTime()
            began["${name(a)}.$what"] = now
            events += "+${at(now)} ${name(a)}.$what"
        }

        private fun post(a: android.app.Activity, what: String) {
            val k = "${name(a)}.$what"
            val from = began.remove(k) ?: return
            val now = System.nanoTime()
            val ms = (now - from) / 1_000_000
            spent[k] = (spent[k] ?: 0L) + ms
            events += "+${at(now)} $k done, $ms ms"
        }

        /** The poster screen's (or [who]'s) longest piece of close work: a lifecycle callback or a frame of its window. */
        fun worst(who: String): Pair<String, Long> {
            val calls = synchronized(spent) { spent.filterKeys { it.startsWith("$who.") }.map { it.key to it.value } }
            val drawn = synchronized(frames) { frames.filter { it.who == who }.map { "frame at +${it.atMs} ms (${it.parts})" to it.mainMs } }
            return (calls + drawn).maxByOrNull { it.second } ?: ("nothing measured" to 0L)
        }

        fun summary(): String =
            "callbacks: " + synchronized(spent) { spent.entries.joinToString { "${it.key} ${it.value} ms" } }.ifEmpty { "none seen" } +
                " | frames over $FRAME_LOGGED_MS ms: " +
                synchronized(frames) { frames.joinToString { "${it.who} +${it.atMs} ms main ${it.mainMs} ms (${it.parts})" } }.ifEmpty { "none" }

        fun log() {
            synchronized(events) { events.forEach { Log.i("Poster3D", "close: $it") } }
            synchronized(frames) { frames.forEach { Log.i("Poster3D", "close frame: ${it.who} +${it.atMs} ms main ${it.mainMs} ms (${it.parts})") } }
        }

        override fun onActivityPreCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) = pre(activity, "onCreate")
        override fun onActivityPostCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) = post(activity, "onCreate")
        override fun onActivityPreStarted(activity: android.app.Activity) = pre(activity, "onStart")
        override fun onActivityPostStarted(activity: android.app.Activity) = post(activity, "onStart")
        override fun onActivityPreResumed(activity: android.app.Activity) = pre(activity, "onResume")
        override fun onActivityPostResumed(activity: android.app.Activity) = post(activity, "onResume")
        override fun onActivityPrePaused(activity: android.app.Activity) = pre(activity, "onPause")
        override fun onActivityPostPaused(activity: android.app.Activity) = post(activity, "onPause")
        override fun onActivityPreStopped(activity: android.app.Activity) = pre(activity, "onStop")
        override fun onActivityPostStopped(activity: android.app.Activity) = post(activity, "onStop")
        override fun onActivityPreDestroyed(activity: android.app.Activity) = pre(activity, "onDestroy")
        override fun onActivityPostDestroyed(activity: android.app.Activity) = post(activity, "onDestroy")

        override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
        override fun onActivityStarted(activity: android.app.Activity) {}
        // The screen that comes back under the poster screen: its frames are logged too.
        override fun onActivityResumed(activity: android.app.Activity) = watch(activity)
        override fun onActivityPaused(activity: android.app.Activity) {}
        override fun onActivityStopped(activity: android.app.Activity) {}
        override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
        override fun onActivityDestroyed(activity: android.app.Activity) {}

        private companion object {
            val PARTS = listOf(
                android.view.FrameMetrics.UNKNOWN_DELAY_DURATION to "delay",
                android.view.FrameMetrics.INPUT_HANDLING_DURATION to "input",
                android.view.FrameMetrics.ANIMATION_DURATION to "anim",
                android.view.FrameMetrics.LAYOUT_MEASURE_DURATION to "layout",
                android.view.FrameMetrics.DRAW_DURATION to "draw",
                android.view.FrameMetrics.SYNC_DURATION to "sync"
            )
        }
    }

    private companion object {
        /** The audit's budget for a screen's own work on the main thread. */
        const val GAP_BUDGET_MS = 700L
        /** A heartbeat post this late is a stall: the main thread's stack is sampled from then on. */
        const val SAMPLE_FROM_MS = 300L
        const val SAMPLE_EVERY_MS = 100L
        /** A stall is sampled for at most this long (the heartbeat still waits for its post). */
        const val SAMPLE_FOR_NS = 10_000_000_000L
        /** Samples of each stall written to the log. */
        const val SAMPLES_LOGGED = 12
        /** A window frame whose main-thread part passes this is logged while the screen closes. */
        const val FRAME_LOGGED_MS = 50L
        /** After the close: frame metrics arrive a moment after their frame. */
        const val CLOSE_SETTLE_MS = 700L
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
