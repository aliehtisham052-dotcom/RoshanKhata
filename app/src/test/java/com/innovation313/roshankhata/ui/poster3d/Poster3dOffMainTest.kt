package com.innovation313.roshankhata.ui.poster3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR audit of 2 Dec 2026, M2: the posters' 3D (Filament) did its heavy work on the main thread — the engine and
 * the GL probe started inside the first design's drawing, every model and the studio light read from assets there,
 * the shop's mark drawn there, and every change of design destroyed the stage with three waits for the GPU
 * (the surface's flushAndWait, destroy's own, destroyRenderer's fence) and built the next at once; the first frame's
 * shaders took 5.3 s on CI. A SOURCE check, as KhataVoiceOffMainTest: Filament's engine calls must stay on the thread
 * that created the engine (the main one; see Studio), so the check holds what moved off it, that nothing waits for the
 * GPU where it need not, that rapid changes build only the last design, and that every engine object made has its
 * destroy. Poster3dOnDeviceTest measures the main thread on CI.
 */
class Poster3dOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private fun read(path: String) = File(root, "com/innovation313/roshankhata/$path").readText()
    private val studio = read("ui/poster3d/Studio.kt")
    private val stage = read("ui/poster3d/HeroStage.kt")
    private val screen = read("PosterActivity.kt")

    /** The text from [marker] to the brace that closes the first block opened after it. */
    private fun block(src: String, marker: String): String {
        val start = src.indexOf(marker)
        assertTrue("not found: $marker", start >= 0)
        var i = src.indexOf('{', start)
        var depth = 0
        while (i < src.length) {
            when (src[i]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return src.substring(start, i + 1)
            }
            i++
        }
        error("no end for $marker")
    }

    private fun code(text: String) = text.lines().filterNot { it.trim().startsWith("//") || it.trim().startsWith("*") }.joinToString("\n")

    @Test fun `the engine starts after a frame, its probe and file read on IO, a step per frame`() {
        val start = code(block(studio, "suspend fun start("))
        val io = block(start, "withContext(Dispatchers.IO)")
        assertTrue("the GL probe runs inside the IO hop", io.contains("isLegacySwiftShader"))
        assertTrue("the light's file is read inside the IO hop", io.contains("readLight("))
        assertTrue("a frame is drawn before anything", start.indexOf("nextFrame()") in 0 until start.indexOf("withContext(Dispatchers.IO)"))
        val steps = block(start, "for (step in 0 until STEPS)")
        assertTrue("each engine step after its own frame", steps.indexOf("nextFrame()") in 0 until steps.indexOf("startStep("))
        assertFalse("start reads no file outside the IO hop", start.replace(io, "").contains("assets"))
        val resume = code(block(studio, "suspend fun nextFrame("))
        assertTrue("the resume is posted behind the frame's drawing", resume.contains("main.post(after)"))
    }

    @Test fun `the poster screen never starts the engine or builds a stage on the main thread at once`() {
        val c = code(screen)
        for (sync in listOf("Studio.available(", "Studio.engineReady(", "Studio.load(", "HeroStage(this", "HeroStage(app")) {
            assertFalse("PosterActivity calls $sync", c.contains(sync))
        }
        assertTrue(c.contains("Studio.start(this@PosterActivity)"))
        assertTrue("heroOf asks without starting", code(block(screen, "private fun heroOf(")).contains("Studio.ready"))
        assertTrue(code(block(screen, "private suspend fun newStage(")).contains("HeroStage.build("))
        // The engine starts before the pictures are drawn, as before (they show the 3D hero, never a flat one first).
        val load = code(block(screen, "override fun onCreate("))
        assertTrue(load.indexOf("Studio.start(") in 0 until load.indexOf("loaded = true"))
    }

    @Test fun `a stage is built with its files read on IO, its face drawn on Default, a step per frame`() {
        val build = code(block(stage, "suspend fun build("))
        assertTrue(block(build, "val model = withContext(Dispatchers.IO)").contains("Studio.readModel("))
        val default = block(build, "withContext(Dispatchers.Default)")
        assertTrue("the face is drawn off the main thread", default.contains("draw()") && default.contains("Face.of("))
        val parse = build.indexOf("Studio.parse(")
        val finish = build.indexOf("Studio.finish(")
        val make = build.indexOf("HeroStage(hero")
        assertTrue(parse in 0 until finish && finish < make)
        assertTrue("a frame between the steps", build.substring(parse, finish).contains("Studio.nextFrame()"))
        assertTrue(build.substring(finish, make).contains("Studio.nextFrame()"))
        assertTrue("a half-built model is let go", build.substringAfterLast("finally").contains("if (owned) Studio.destroyAsset(asset)"))
        // The one constructor that reads on the calling thread is for the tests.
        val testOnly = stage.substring(stage.indexOf("@androidx.annotation.VisibleForTesting"), stage.indexOf("Studio.load(context"))
        assertTrue(testOnly.contains("constructor(context: Context"))
        assertTrue("the primary constructor is private", stage.contains("class HeroStage private constructor("))
    }

    @Test fun `nothing waits for the GPU on the main thread where it need not`() {
        val c = code(stage)
        assertEquals("one flushAndWait, for a surface that goes", 1, Regex("flushAndWait\\(").findAll(c).count())
        val detached = code(block(stage, "override fun onDetachedFromSurface("))
        assertTrue(detached.contains("if (letting) engine.flush() else engine.flushAndWait()"))
        val detach = code(block(stage, "fun detach("))
        assertTrue(detach.contains("letting = true") && block(detach, "finally").contains("letting = false"))
        val destroy = code(block(stage, "fun destroy("))
        assertFalse(destroy.contains("flushAndWait"))
        assertTrue("the engine's objects go later", destroy.contains("Studio.later {"))
        val capture = code(block(stage, "private suspend fun capture("))
        assertFalse("a refused frame is asked again, not waited for", capture.contains("flushAndWait"))
        val begin = block(capture, "val begin = object : Runnable")
        assertTrue(begin.contains("engine.flush()") && begin.contains("handler.postDelayed(this, 16L)"))
        assertTrue("the still's projection and pose are set again before each try",
            begin.indexOf("project(w, h)") in 0 until begin.indexOf("renderer.beginFrame(sc"))
        assertTrue(begin.contains("if (!destroyed) project(liveW, liveH)"))
        assertTrue("a let-go stage ends its picture at once", block(capture, "val pump = object : Runnable").contains("giveUp("))
    }

    @Test fun `the burial waits for a fence the driver has passed`() {
        val graves = code(studio.substring(studio.indexOf("private val graves = Graves("), studio.indexOf("private var sweeping")))
        assertTrue(graves.contains("createFence()") && graves.contains("flush()"))
        assertTrue("polled, never waited for", graves.contains("f.wait(Fence.Mode.DONT_FLUSH, 0)"))
        assertTrue(graves.contains("destroyFence("))
        val later = code(block(studio, "fun later("))
        assertTrue(later.contains("graves.add(bury)") && later.contains("main.post(sweep)"))
    }

    @Test fun `every engine object a stage makes is destroyed when it is let go`() {
        val bury = code(block(block(stage, "fun destroy("), "Studio.later {"))
        val made = mapOf(
            "engine.createScene()" to "engine.destroyScene(scene)",
            "engine.createView()" to "engine.destroyView(view)",
            "engine.createCamera(cameraEntity)" to "engine.destroyCameraComponent(cameraEntity)",
            "private val cameraEntity = EntityManager.get().create()" to "EntityManager.get().destroy(cameraEntity)",
            "Studio.studioLight()" to "engine.destroyIndirectLight(light)",
            "private val sun = EntityManager.get().create()" to "EntityManager.get().destroy(sun)",
            ".build(engine, sun)" to "engine.destroyEntity(sun)",
            "private val asset: FilamentAsset" to "Studio.destroyAsset(asset)",
            "faceTextures += tex" to "faceTextures.forEach { engine.destroyTexture(it) }"
        )
        for ((make, destroy) in made) {
            assertTrue("HeroStage no longer makes $make: update this list", stage.contains(make))
            assertTrue("$make is never destroyed", bury.contains(destroy))
        }
        assertTrue("the count of stages alive goes down with the burial", bury.contains("alive--"))
        assertTrue(code(stage).contains("alive++"))
        // Swap chains: the live one goes with its surface, each still's on every way out.
        val c = code(stage)
        assertEquals(2, Regex("createSwapChain\\(").findAll(c).count())
        val capture = code(block(stage, "private suspend fun capture("))
        assertTrue("done, the watchdog and a give-up each destroy the still's swap chain",
            Regex("engine\\.destroySwapChain\\(sc\\)").findAll(capture).count() >= 3)
        assertTrue(code(block(stage, "override fun onNativeWindowChanged(")).contains("engine.destroySwapChain(it)"))
    }

    @Test fun `rapid design changes build only the last design and a replaced stage goes`() {
        val update = code(block(screen, "private fun updateHero("))
        assertFalse("updateHero destroys through retireStage only", update.contains("stage?.destroy()"))
        assertTrue(update.contains("retireStage()"))
        val replaced = block(update, "if (heroJob != null && heroJobKey != wantKey)")
        assertTrue("a build for another design is cancelled", replaced.contains("heroJob?.cancel()"))
        val job = block(update, "heroJob = lifecycleScope.launch")
        assertTrue("changes closer than SETTLE_MS build nothing", job.indexOf("delay(SETTLE_MS)") in 0 until job.indexOf("newStage("))
        assertTrue("a stage finished after its job was replaced is let go", block(job, "if (heroJob !== me)").contains("made?.destroy()"))
        assertTrue("its arrival shows the live layer", job.contains("maybeShowLive()"))
        val retire = code(block(screen, "private fun retireStage("))
        assertTrue(retire.contains("stage?.destroy()") && retire.contains("stage = null"))
        assertTrue("the live layer waits for a hero on its way",
            code(block(screen, "private fun maybeShowLive(")).contains("if (stage == null && heroJob != null) return"))
    }

    @Test fun `the screen's end and its sharing follow the stage being built`() {
        val destroy = code(block(screen, "override fun onDestroy("))
        assertTrue(destroy.contains("heroJob?.cancel()"))
        assertTrue("the surface goes with the screen: kept until a swap chain let go on it is destroyed",
            destroy.indexOf("stage?.destroy()") in 0 until destroy.indexOf("Studio.surfaceGoing(heroView)"))
        val going = code(block(studio, "fun surfaceGoing("))
        // The 2 Dec 2026 follow-up: the view keeps its SurfaceTexture for a burial; nobody waits (SharedRendererTest).
        assertTrue("the release is a burial, never a wait", going.contains("later { surface.release() }") && !going.contains("flushAndWait"))
        val share = code(block(screen, "private fun sharePoster("))
        assertTrue("the picture sent waits for the hero on its way", share.indexOf("heroJob?.join()") in 0 until share.indexOf("makeVideo("))
        assertTrue(code(screen).contains("heroOverlay = heroComing()"))
    }
}
