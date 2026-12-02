package com.innovation313.roshankhata.ui.poster3d

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.google.android.filament.Camera
import com.google.android.filament.EntityManager
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.SwapChain
import com.google.android.filament.SwapChainFlags
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.FilamentAsset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.PI
import kotlin.math.sin

/**
 * One poster's 3D hero ([Hero]): its model, a camera, the studio light and a
 * sun that throws the hero's shadow.
 *
 * [attach] shows it live on a transparent TextureView laid over the poster,
 * moving at the screen's rate; [still] draws one frame off-screen for the
 * picture that is shared, always in the resting pose (see [Motion]).
 *
 * Main thread only — see [Studio]. The app makes one with [build], which reads the model's file and draws its face off
 * the main thread and gives the engine its parts one screen frame at a time; [destroy] stops drawing at once and lets
 * the engine's objects go once the GPU is done with them ([Studio.later]) — the ANR audit of 2 Dec 2026, M2. It draws
 * with the studio's one renderer ([Studio.renderer]), which it neither makes nor destroys.
 */
class HeroStage private constructor(
    private val hero: Hero,
    private val look: Look,
    /** The hero's model, already parsed and loaded ([Studio.parse], [Studio.finish]); this stage owns it. */
    private val asset: FilamentAsset,
    /** For a hero with a [Hero.face]: the shop's mark, colour and metal (see SealFace), as pixels. */
    face: Face?,
    /** Whether the hero moves on this phone ([moves]). */
    private val motion: Boolean
) {

    /**
     * Everything on the calling thread at once: for the on-device tests, which build stages inside runOnMainSync.
     * The app uses [build].
     */
    @androidx.annotation.VisibleForTesting
    constructor(context: Context, hero: Hero, look: Look = Look(), face: SealFace.Maps? = null) :
        this(hero, look, Studio.load(context, hero.asset), face?.let { Face.of(it) }, moves(context))

    /** A face's two maps as pixels for the GPU (RGBA, a row after another), copied off the main thread by [build]. */
    class Face(val width: Int, val height: Int, val colour: ByteBuffer, val metalRough: ByteBuffer) {
        companion object {
            /** The maps are only read; the caller still owns (and recycles) them. */
            fun of(maps: SealFace.Maps): Face = Face(maps.colour.width, maps.colour.height, pixels(maps.colour), pixels(maps.metalRough))

            private fun pixels(bmp: Bitmap): ByteBuffer {
                val buf = ByteBuffer.allocateDirect(bmp.byteCount)
                bmp.copyPixelsToBuffer(buf)
                buf.rewind()
                return buf
            }
        }
    }

    /**
     * What the frame uses. Everything is on in the app; the on-device probe
     * switches parts off one at a time to find which one a GPU cannot take.
     */
    data class Look(
        val model: Boolean = true,
        val studioLight: Boolean = true,
        val sun: Boolean = true,
        val shadows: Boolean = true,
        val msaa: Boolean = true,
        val fxaa: Boolean = true,
        val translucent: Boolean = true
    ) {
        companion object {
            fun named(name: String?): Look = when (name) {
                "empty" -> Look(false, false, false, false, false, false, false)
                "model" -> Look(true, false, false, false, false, false, false)
                "translucent" -> Look(true, false, false, false, false, false, true)
                "ibl" -> Look(true, true, false, false, false, false, false)
                "sun" -> Look(true, false, true, false, false, false, false)
                "shadows" -> Look(true, false, true, true, false, false, false)
                "msaa" -> Look(true, false, false, false, true, false, false)
                "fxaa" -> Look(true, false, false, false, false, true, false)
                else -> Look()
            }
        }
    }


    private val engine = Studio.engine
    /**
     * The studio's one renderer ([Studio.renderer]), shared by every stage and never destroyed here: destroying a
     * Renderer waits for the GPU on the calling thread, and each stage had its own until 2 Dec 2026 — 1.4 s on the
     * main thread at a change of design on CI's emulator. Its clear (transparent black) is set once, in Studio.
     */
    private val renderer: Renderer = Studio.renderer
    private val scene = engine.createScene()
    private val cameraEntity = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val view: View = engine.createView()
    private val light = Studio.studioLight()
    private val sun = EntityManager.get().create()
    /** Each moving node with its rest pose and its motions, in the order they apply. */
    private val movers: List<Mover> = hero.motions.groupBy { it.node }.mapNotNull { (node, list) ->
        val entity = asset.getFirstEntityByName(node)
        val inst = if (entity == 0) 0 else engine.transformManager.getInstance(entity)
        if (inst == 0) {
            Log.w(TAG, "${hero.name}: no node \"$node\"")
            null
        } else {
            Mover(inst, engine.transformManager.getTransform(inst, FloatArray(16)), list)
        }
    }
    private val faceTextures = mutableListOf<Texture>()

    /**
     * True once a frame has gone to the live view at the size it now has. The poster screen shows its live layer
     * only then: shown sooner, the layer stood a moment with a hole where the hero is, or with the last design's
     * hero still in the view (the owner, 19 Nov 2026: "first one thing shows, then it blinks into another").
     */
    var liveFrameUp = false
        private set

    /** Told on the main thread each time [liveFrameUp] turns true: after [attach], a new surface, a new size. */
    var onLiveFrame: (() -> Unit)? = null

    private var uiHelper: UiHelper? = null
    private var swapChain: SwapChain? = null
    private var liveW = 0
    private var liveH = 0
    /** The size the view was last projected for, so a frame drawn at any other size is caught. */
    private var projW = 0
    private var projH = 0
    private var running = false
    private var startNanos = 0L
    private var destroyed = false
    /** A frame is owed (new surface or size). With animations off, only owed frames are drawn. */
    private var dirty = true

    init {
        if (look.studioLight) scene.setIndirectLight(light)
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.95f, 0.86f)
            .intensity(hero.sunLux)
            .direction(0.35f, -1.0f, -0.55f)
            .sunAngularRadius(1.6f)
            .castShadows(look.shadows)
            .build(engine, sun)
        if (look.sun) scene.addEntity(sun)
        if (look.model) scene.addEntities(asset.entities)
        view.setShadowingEnabled(look.shadows)
        view.setScene(scene)
        view.setCamera(camera)
        view.setBlendMode(if (look.translucent) View.BlendMode.TRANSLUCENT else View.BlendMode.OPAQUE)
        view.setAntiAliasing(if (look.fxaa) View.AntiAliasing.FXAA else View.AntiAliasing.NONE)
        view.setMultiSampleAntiAliasingOptions(View.MultiSampleAntiAliasingOptions().apply {
            enabled = look.msaa
            sampleCount = 4
        })
        camera.setExposure(16f, 1f / 125f, 100f)
        camera.lookAt(
            hero.eye[0].toDouble(), hero.eye[1].toDouble(), hero.eye[2].toDouble(),
            hero.target[0].toDouble(), hero.target[1].toDouble(), hero.target[2].toDouble(),
            0.0, 1.0, 0.0
        )
        face?.let { applyFace(it) }
        pose(0f, live = false)
        alive++
    }

    private class Mover(val instance: Int, val rest: FloatArray, val motions: List<Motion>)

    private fun project(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        projW = w
        projH = h
        view.setViewport(Viewport(0, 0, w, h))
        camera.setProjection(hero.fov, w.toDouble() / h, 0.1, 50.0, Camera.Fov.VERTICAL)
    }

    /**
     * The hero at [t] seconds. Each part's own motions are applied on top of
     * its rest pose, in the order the hero lists them. A clock reads the
     * phone's time when [live] (or [clockMillis], a video's own time); the
     * shared picture shows the watchmakers' 10:10, the hands framing the face.
     */
    private fun pose(t: Float, live: Boolean, clockMillis: Long? = null) {
        val tm = engine.transformManager
        val m = FloatArray(16)
        val tmp = FloatArray(16)
        val out = FloatArray(16)
        val now = if (live) java.util.Calendar.getInstance().also { c -> clockMillis?.let { c.timeInMillis = it } } else null
        val sec = now?.let { it.get(java.util.Calendar.SECOND) + it.get(java.util.Calendar.MILLISECOND) / 1000f } ?: 36f
        val min = now?.get(java.util.Calendar.MINUTE)?.toFloat()?.plus(sec / 60f) ?: (10f + sec / 60f)
        val hour = now?.get(java.util.Calendar.HOUR)?.toFloat()?.plus(min / 60f) ?: (10f + min / 60f)
        for (mover in movers) {
            android.opengl.Matrix.setIdentityM(m, 0)
            for (mo in mover.motions) {
                val tt = t + mo.phase
                android.opengl.Matrix.setIdentityM(tmp, 0)
                when (mo.kind) {
                    Motion.Kind.BOB ->
                        android.opengl.Matrix.translateM(tmp, 0, 0f, (sin(tt * 2 * PI / mo.period) * mo.amount).toFloat(), 0f)
                    Motion.Kind.SPIN ->
                        android.opengl.Matrix.rotateM(tmp, 0, mo.rest + (if (live) tt else 0f) * mo.amount, mo.axis.x, mo.axis.y, mo.axis.z)
                    Motion.Kind.SWAY ->
                        android.opengl.Matrix.rotateM(tmp, 0,
                            mo.rest + (if (live) (sin(tt * 2 * PI / mo.period) * mo.amount).toFloat() else 0f),
                            mo.axis.x, mo.axis.y, mo.axis.z)
                    // Clockwise seen from the front is a negative turn about +Z.
                    Motion.Kind.HOUR -> android.opengl.Matrix.rotateM(tmp, 0, -hour * 30f, 0f, 0f, 1f)
                    Motion.Kind.MINUTE -> android.opengl.Matrix.rotateM(tmp, 0, -min * 6f, 0f, 0f, 1f)
                    // The second hand ticks, as a quartz clock's does.
                    Motion.Kind.SECOND -> android.opengl.Matrix.rotateM(tmp, 0, -kotlin.math.floor(sec) * 6f, 0f, 0f, 1f)
                }
                if (mo.kind == Motion.Kind.BOB && !live) android.opengl.Matrix.setIdentityM(tmp, 0)
                android.opengl.Matrix.multiplyMM(out, 0, m, 0, tmp, 0)
                System.arraycopy(out, 0, m, 0, 16)
            }
            android.opengl.Matrix.multiplyMM(out, 0, mover.rest, 0, m, 0)
            tm.setTransform(mover.instance, out)
        }
    }

    /** Put the shop's mark on the hero's face material (its base colour and metal). */
    private fun applyFace(face: Face) {
        val name = hero.face ?: return
        val sampler = TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
            TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.CLAMP_TO_EDGE)
        val base = texture(face, face.colour, srgb = true)
        val metal = texture(face, face.metalRough, srgb = false)
        var found = false
        for (mi in asset.instance.materialInstances) {
            if (mi.name != name) continue
            mi.setParameter("baseColorMap", base, sampler)
            mi.setParameter("metallicRoughnessMap", metal, sampler)
            found = true
        }
        if (!found) Log.w(TAG, "${hero.name}: no material \"$name\"")
    }

    private fun texture(face: Face, buf: ByteBuffer, srgb: Boolean): Texture {
        var levels = 1
        while ((face.width shr levels) > 0 && (face.height shr levels) > 0) levels++
        val tex = Texture.Builder()
            .width(face.width).height(face.height).levels(levels)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(if (srgb) Texture.InternalFormat.SRGB8_A8 else Texture.InternalFormat.RGBA8)
            // generateMipmaps refuses a texture not declared for it (found on the CI emulator, 11 Oct).
            .usage(Texture.Usage.DEFAULT or Texture.Usage.GEN_MIPMAPPABLE)
            .build(engine)
        tex.setImage(engine, 0, Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE))
        tex.generateMipmaps(engine)
        faceTextures += tex
        return tex
    }

    private val choreographer = Choreographer.getInstance()
    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            choreographer.postFrameCallback(this)
            if (startNanos == 0L) startNanos = frameTimeNanos
            // With the phone's animations off nothing moves, so nothing is redrawn
            // either: the GPU (a software one on a test emulator) rests.
            if (!motion && !dirty) return
            // The live surface is drawn at its own size, whatever drew last on the shared view (a still, a video
            // frame): a projection left at another size showed the clock twice as large, pushed up and right
            // (the owner's phone, 13 Nov 2026).
            if (liveW > 0 && liveH > 0 && (projW != liveW || projH != liveH)) project(liveW, liveH)
            pose(if (motion) (frameTimeNanos - startNanos) / 1e9f else 0f, live = motion)
            val sc = swapChain ?: return
            if (uiHelper?.isReadyToRender == true && renderer.beginFrame(sc, frameTimeNanos)) {
                renderer.render(view)
                renderer.endFrame()
                dirty = false
                if (!liveFrameUp) {
                    liveFrameUp = true
                    onLiveFrame?.invoke()
                }
            }
        }
    }

    /** Show the hero live on [target], which must sit over the poster with a clear background. */
    fun attach(target: TextureView) {
        detach()
        liveFrameUp = false
        target.isOpaque = false
        val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
        helper.setOpaque(false)
        helper.setRenderCallback(object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface, helper.swapChainFlags)
                dirty = true
                liveFrameUp = false
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    // The surface going away on its own (the view leaving its window): Android destroys it once this
                    // returns, so Filament must have run the destroy first (UiHelper's own usage note). Let go by
                    // [detach] while the view keeps its surface (a change of design, the screen stopping): the destroy
                    // only has to come before the next swap chain on that surface, which the command stream's order
                    // already makes it (the ANR audit's M2: this waited on main, up to the first frame's 5.3 s of
                    // shaders, at every change of design). A screen that ends calls Studio.surfaceGoing, which keeps
                    // the view's SurfaceTexture until that destroy has run.
                    if (letting) engine.flush() else engine.flushAndWait()
                }
                swapChain = null
            }

            override fun onResized(width: Int, height: Int) {
                // Filament's UiHelper says 0 x 0 when it attaches to a TextureView whose surface already exists
                // (onStart after a share, a design swiped to on the same view): the view's own size is then the truth.
                val (w, h) = LiveSize.pick(width, height, target.width, target.height)
                if (w != liveW || h != liveH) liveFrameUp = false
                liveW = w
                liveH = h
                project(w, h)
                dirty = true
            }
        })
        helper.attachTo(target)
        uiHelper = helper
        running = true
        startNanos = 0L
        choreographer.postFrameCallback(frame)
    }

    /** True while [detach] lets the surface go itself (the view keeps it). */
    private var letting = false

    fun detach() {
        liveFrameUp = false
        running = false
        choreographer.removeFrameCallback(frame)
        letting = true
        try {
            uiHelper?.detach()
        } finally {
            letting = false
        }
        uiHelper = null
    }

    /**
     * One frame of the resting hero, [w]×[h], with a clear background, for
     * the shared picture.
     */
    suspend fun still(w: Int, h: Int): Bitmap = capture(w, h, 0f, live = false, clockMillis = null)

    /**
     * The hero moving, at [t] seconds into a video, [w]×[h] with a clear
     * background; a clock shows [clockMillis]. One frame of a Status video
     * (ui/PosterVideo.kt).
     */
    suspend fun frameAt(w: Int, h: Int, t: Float, clockMillis: Long): Bitmap = capture(w, h, t, live = true, clockMillis = clockMillis)

    /**
     * The hero as its live view first shows it, [w]×[h] with a clear background: the moving pose at its start and
     * a clock at the phone's time, or the resting pose on a phone whose animations are off (the live view then
     * rests too). The poster screen's pages and small pictures are drawn with this, so a design is one picture
     * wherever it shows.
     */
    suspend fun asLive(w: Int, h: Int): Bitmap =
        if (motion) frameAt(w, h, 0f, System.currentTimeMillis()) else still(w, h)

    companion object {
        /** Whether the heroes move on this phone: nothing does with the phone's animations off. */
        fun moves(context: Context): Boolean = try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        } catch (e: Exception) {
            true
        }

        /** Stages made and not yet buried (main thread; for the on-device test: no stage is left behind). */
        var alive = 0
            private set

        /**
         * A stage for [hero], for the app (the ANR audit of 2 Dec 2026, M2). Call on the main thread. The model's file
         * is read on IO and [face] (the shop's mark, drawn on a Canvas) is drawn and copied to pixels on Default; the
         * engine is given the model, its buffers and the stage one screen frame apart. Cancelled half way, what was
         * made is let go. Before this, all of it ran on the main thread at every change of design.
         */
        suspend fun build(context: Context, hero: Hero, look: Look = Look(), face: (() -> SealFace.Maps)? = null): HeroStage {
            val app = context.applicationContext
            val model = withContext(Dispatchers.IO) { Studio.readModel(app, hero.asset) }
            val moving = withContext(Dispatchers.IO) { moves(app) }
            val pixels = face?.let { draw ->
                withContext(Dispatchers.Default) {
                    val maps = draw()
                    try {
                        Face.of(maps)
                    } finally {
                        maps.recycle()
                    }
                }
            }
            Studio.nextFrame()
            val asset = Studio.parse(model, hero.asset)
            var owned = true
            try {
                Studio.nextFrame()
                Studio.finish(asset)
                Studio.nextFrame()
                return HeroStage(hero, look, asset, pixels, moving).also { owned = false }
            } finally {
                // Cancelled or refused between the steps: nothing is drawing it, so it can go at once.
                if (owned) Studio.destroyAsset(asset)
            }
        }
    }

    private suspend fun capture(w: Int, h: Int, t: Float, live: Boolean, clockMillis: Long?): Bitmap = suspendCancellableCoroutine { cont ->
        if (destroyed) {
            cont.resumeWithException(IllegalStateException("The 3D stage was let go"))
            return@suspendCancellableCoroutine
        }
        if (!live) Log.d(TAG, "still: swapchain ${w}x$h")
        val sc = engine.createSwapChain(w, h, SwapChainFlags.CONFIG_TRANSPARENT or SwapChainFlags.CONFIG_READABLE)
        val buffer = ByteBuffer.allocateDirect(w * h * 4)
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        // A GPU that never hands the pixels back must not hold the share button
        // (or a test) forever: after WAIT_MS the caller gets an error and draws
        // the flat hero instead. The late callback, if it ever comes, is ignored.
        // The clock starts once the frame is handed over, and the main thread is
        // not blocked meanwhile: on the CI emulator the first frame alone took
        // 5.3 s (shaders compiling), and a cheap phone may be as slow.
        val watchdog = Runnable {
            if (!finished) {
                finished = true
                Log.w(TAG, "readPixels did not return within $WAIT_MS ms")
                engine.destroySwapChain(sc)
                if (cont.isActive) cont.resumeWithException(IllegalStateException("The GPU did not return the picture"))
            }
        }
        val done = Runnable {
            if (finished) return@Runnable
            finished = true
            Log.d(TAG, "still: pixels returned")
            handler.removeCallbacks(watchdog)
            engine.destroySwapChain(sc)
            // Filament hands the rows back top row first, as a Bitmap wants them.
            // (They were flipped here until 11 Oct, which turned every shared
            // hero upside down; the CI pictures showed the crate under its plinth.)
            buffer.rewind()
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(buffer)
            if (cont.isActive) cont.resume(bmp)
        }
        // The frame is begun when the GPU takes it. Until 2 Dec 2026 a refusal was answered with flushAndWait on the
        // main thread (up to four times) — seconds while the first frame's shaders compiled (the ANR audit's M2).
        // Now the work is handed over (flush) and the frame is asked again a screen frame later, for as long as the
        // picture itself is waited for; the stage's projection and pose are set again each time, as the live
        // view's frames in between set their own.
        val giveUpAt = SystemClock.uptimeMillis() + WAIT_MS
        var attempt = 0
        val begin = object : Runnable {
            override fun run() {
                if (finished) return
                if (destroyed) {
                    giveUp("The 3D stage was let go")
                    return
                }
                project(w, h)
                pose(t, live, clockMillis)
                if (renderer.beginFrame(sc, 0L)) {
                    Log.d(TAG, "still: frame begun (attempt $attempt), rendering")
                    renderer.render(view)
                    Log.d(TAG, "still: rendered, reading pixels")
                    renderer.readPixels(0, 0, w, h,
                        Texture.PixelBufferDescriptor(buffer, Texture.Format.RGBA, Texture.Type.UBYTE, 1, 0, 0, w, handler, done))
                    renderer.endFrame()
                    // The frame is recorded; the live view gets its own size back at
                    // once, so its next frames are not drawn at the still's size.
                    project(liveW, liveH)
                    handed()
                } else if (SystemClock.uptimeMillis() < giveUpAt) {
                    attempt++
                    engine.flush()
                    handler.postDelayed(this, 16L)
                } else {
                    giveUp("The GPU did not take a frame")
                }
            }

            private fun giveUp(why: String) {
                finished = true
                handler.removeCallbacks(watchdog)
                engine.destroySwapChain(sc)
                // A stage let go may already be buried: its view and camera are touched no more.
                if (!destroyed) project(liveW, liveH)
                if (cont.isActive) cont.resumeWithException(IllegalStateException(why))
            }

            private fun handed() {
                Log.d(TAG, "still: frame handed to the GPU")
                // How the picture comes back, from Filament 1.72.1's source: readPixels
                // copies into a buffer behind a GPU fence; only driver.tick() checks the
                // fence, and only the Renderer's beginFrame and endFrame call tick; then
                // Engine.flush() hands the finished callback to our handler. So until
                // the picture is back: an empty frame on the still's own swapchain (two
                // ticks) and a flush, every 16 ms. Without it the callback came only
                // when something else happened to render — never, on the CI emulator
                // after the poster screen had used the engine, or on a phone with its
                // animations off (no live frames). Found 12 Oct.
                val pump = object : Runnable {
                    override fun run() {
                        if (finished) return
                        // Let go meanwhile: the caller is told now, not after the whole wait (its view and scene are going).
                        if (destroyed) {
                            giveUp("The 3D stage was let go")
                            return
                        }
                        if (renderer.beginFrame(sc, 0L)) renderer.endFrame()
                        engine.flush()
                        handler.postDelayed(this, 16L)
                    }
                }
                handler.post(pump)
                handler.postDelayed(watchdog, WAIT_MS)
            }
        }
        begin.run()
    }

    /**
     * Stop drawing at once and let the engine's objects go once the GPU is done with them ([Studio.later]). Until
     * 2 Dec 2026 this waited for the GPU on the main thread three times over (the surface's flushAndWait, its own,
     * and destroyRenderer's fence) at every change of design (the ANR audit's M2); after M2 the burial still destroyed
     * the stage's own renderer, whose fence held the main thread 1.4 s on CI. The renderer is the studio's now
     * ([Studio.renderer]) and is not destroyed here: none of the destroys below waits (they queue commands). A screen
     * that ends calls [Studio.surfaceGoing] after this: its view's surface goes with it.
     */
    fun destroy() {
        if (destroyed) return
        destroyed = true
        onLiveFrame = null
        detach()
        Studio.later {
            engine.destroyView(view)
            engine.destroyScene(scene)
            engine.destroyIndirectLight(light)
            engine.destroyEntity(sun)
            EntityManager.get().destroy(sun)
            engine.destroyCameraComponent(cameraEntity)
            EntityManager.get().destroy(cameraEntity)
            Studio.destroyAsset(asset)
            faceTextures.forEach { engine.destroyTexture(it) }
            faceTextures.clear()
            alive--
        }
    }
}

private const val TAG = "Poster3D"

/** How long [HeroStage.still] waits for the GPU once the frame is handed over. */
private const val WAIT_MS = 20_000L

/**
 * The live view's size: what Filament reported, else — 0 x 0, as its UiHelper reports when it attaches to a surface that
 * already exists — the view's own laid-out size. Pure, so a test holds it.
 */
internal object LiveSize {
    fun pick(reportedW: Int, reportedH: Int, viewW: Int, viewH: Int): Pair<Int, Int> =
        if (reportedW > 0 && reportedH > 0) reportedW to reportedH else viewW.coerceAtLeast(0) to viewH.coerceAtLeast(0)
}
