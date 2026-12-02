package com.innovation313.roshankhata.ui.poster3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The M2 follow-up of 2 Dec 2026 (CI of 3103a0b, emulator API 30): five design changes 200 ms apart stalled the main
 * thread 1,406 ms (budget 700) inside `Engine.nDestroyRenderer` <- `HeroStage.destroy`'s burial <- `Graves.tick`.
 * Filament's `Renderer::terminate` (Renderer.cpp, 1.72.1) waits for every command given so far on the calling thread
 * (`Fence::waitAndDestroy(engine.createFence())`) — the only destroy of the engine's that waits — and every stage made
 * and destroyed its own renderer. Now the studio owns one renderer, made with the engine and destroyed only with it;
 * a stage draws with it and never makes or destroys one. The screen's close waited 1.6-3.4 s in
 * `Studio.surfaceGoing`'s flushAndWait: the view now keeps its SurfaceTexture until a burial releases it.
 *
 * A SOURCE check (Poster3dOffMainTest's style): Filament's calls must stay on the main thread, so the rule is held in
 * the text; Poster3dOnDeviceTest measures the main thread on CI.
 */
class SharedRendererTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private fun read(path: String) = File(root, "com/innovation313/roshankhata/$path").readText()
    private val studio = code(read("ui/poster3d/Studio.kt"))
    private val stage = code(read("ui/poster3d/HeroStage.kt"))
    private val screen = code(read("PosterActivity.kt"))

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

    /** The source without its comment lines (KDoc and // lines), so a comment that names a call is not a call. */
    private fun code(text: String) = text.lines().filterNot {
        val t = it.trim()
        t.startsWith("//") || t.startsWith("*") || t.startsWith("/**")
    }.joinToString("\n")

    private fun count(src: String, call: String) = Regex(Regex.escape(call)).findAll(src).count()

    /** Every Kotlin file of the app with what it says outside comments. */
    private val everyFile: Map<String, String> by lazy {
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }
            .associate { it.relativeTo(root).path to code(it.readText()) }
    }

    @Test fun `a stage never makes or destroys a renderer, it draws with the studio's`() {
        assertEquals("HeroStage makes a renderer of its own again", 0, count(stage, "createRenderer("))
        assertEquals("HeroStage destroys a renderer again (it waits for the GPU on the main thread)", 0, count(stage, "destroyRenderer("))
        assertTrue("the stage's renderer is the studio's", stage.contains("private val renderer: Renderer = Studio.renderer"))
        val bury = block(block(stage, "fun destroy("), "Studio.later {")
        assertFalse(bury.contains("renderer"))
        assertFalse("nothing in a burial waits for the GPU", bury.contains("flushAndWait"))
    }

    @Test fun `the app makes one renderer, with the engine, and destroys it only with the engine`() {
        val makers = everyFile.filterValues { it.contains("createRenderer(") }
        assertEquals("only the studio makes a renderer: ${makers.keys}", setOf("com/innovation313/roshankhata/ui/poster3d/Studio.kt"),
            makers.keys.map { it.replace(File.separatorChar, '/') }.toSet())
        val destroyers = everyFile.filterValues { it.contains("destroyRenderer(") }
        assertEquals("only the studio's shutdown destroys it: ${destroyers.keys}", setOf("com/innovation313/roshankhata/ui/poster3d/Studio.kt"),
            destroyers.keys.map { it.replace(File.separatorChar, '/') }.toSet())
        assertEquals(1, count(studio, "createRenderer("))
        assertEquals(1, count(studio, "destroyRenderer("))
        assertTrue("made inside newRenderer", block(studio, "private fun newRenderer(").contains("createRenderer()"))
        val shutdown = block(studio, "private fun shutdown(")
        assertTrue("destroyed only in shutdown, before the engine", shutdown.indexOf("destroyRenderer(") in 0 until shutdown.indexOf("engineOrNull?.destroy()"))
        assertTrue("shutdown forgets it", shutdown.contains("rendererOrNull = null"))
        // Made in the engine's first step, right after the engine, once.
        val step0 = block(block(studio, "private fun startStep("), "0 ->")
        assertTrue(step0.indexOf("Engine.create()") in 0 until step0.indexOf("newRenderer(engine)"))
        assertTrue(step0.contains("if (rendererOrNull == null) rendererOrNull = newRenderer(engine)"))
        assertTrue(studio.contains("val renderer: Renderer get() = rendererOrNull ?: error("))
    }

    @Test fun `the clear every stage set is set once on the shared renderer`() {
        val made = block(studio, "private fun newRenderer(")
        assertTrue(made.contains("setClearOptions(") && made.contains("clear = true"))
        assertTrue("transparent black, as each stage had it", made.contains("clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)"))
        assertEquals("a stage setting its own clear would change every stage's", 0, count(stage, "setClearOptions("))
    }

    @Test fun `every frame a stage begins is ended in the same block, so frames on the shared renderer never interleave`() {
        assertEquals(3, count(stage, "renderer.beginFrame("))
        assertEquals(3, count(stage, "renderer.endFrame()"))
        val live = block(stage, "override fun doFrame(")
        assertTrue(live.indexOf("renderer.beginFrame(") in 0 until live.indexOf("renderer.endFrame()"))
        val still = block(stage, "val begin = object : Runnable")
        val began = still.indexOf("if (renderer.beginFrame(sc, 0L)) {")
        assertTrue(began >= 0 && block(still.substring(began), "if (renderer.beginFrame(sc, 0L)) {").contains("renderer.endFrame()"))
        assertTrue(block(stage, "val pump = object : Runnable").contains("if (renderer.beginFrame(sc, 0L)) renderer.endFrame()"))
        for (frame in listOf(live, still)) assertFalse("no suspension inside a frame", frame.contains("nextFrame()") || frame.contains("delay("))
    }

    @Test fun `the screen's close keeps the view's surface for a burial instead of waiting for the GPU`() {
        assertEquals("the studio waits for the GPU nowhere", 0, count(studio, "flushAndWait"))
        assertEquals("one flushAndWait in the stage: a surface that goes on its own (UiHelper's rule)", 1, count(stage, "flushAndWait"))
        val going = block(studio, "fun surfaceGoing(view: TextureView)")
        assertTrue(going.contains("view.setSurfaceTextureListener("))
        val destroyed = block(going, "override fun onSurfaceTextureDestroyed(")
        assertTrue("the release waits for a fence the driver passed", destroyed.contains("later { surface.release() }"))
        assertTrue("the view must not release it itself", destroyed.contains("return false"))
        assertFalse(destroyed.contains("return true"))
        val end = block(screen, "override fun onDestroy(")
        assertTrue("the stage (and its UiHelper) goes before the view's listener is replaced",
            end.indexOf("stage?.destroy()") in 0 until end.indexOf("Studio.surfaceGoing(heroView)"))
        assertTrue("the build is cancelled first, so no stage attaches afterwards",
            end.indexOf("heroJob?.cancel()") in 0 until end.indexOf("Studio.surfaceGoing(heroView)"))
        assertFalse(screen.contains("Studio.surfaceGoing()"))
    }
}
