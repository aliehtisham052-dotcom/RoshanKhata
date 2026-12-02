package com.innovation313.roshankhata.ui.poster3d

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Fence
import com.google.android.filament.IndirectLight
import com.google.android.filament.Renderer
import com.google.android.filament.Texture
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume

/**
 * The one Filament engine the posters' 3D heroes share (11 Oct).
 *
 * Filament is Google's physically based renderer: gold reflects a studio,
 * a glossy plinth shows its highlight, an edge catches the light — the look
 * a flat Canvas drawing cannot give. It runs on the GPU, so the hero turns
 * at the screen's own rate.
 *
 * The studio light is a dark room with a warm softbox overhead and two strip
 * lights, built in code (store/poster3d/make_env.py) and prefiltered by
 * Filament's own cmgen into assets/poster3d/studio_ibl.ktx. Its irradiance
 * spherical harmonics are below, copied from the same cmgen run.
 *
 * Every engine call happens on the main thread: Filament's Java objects are not
 * thread-safe, and the engine does its heavy work on its own render thread
 * anyway. If the phone cannot run it (no OpenGL ES 3.0, a missing native
 * library), [available] says no and the posters draw their heroes flat.
 *
 * Why the main thread, and not a thread of the 3D's own (the ANR audit of 2 Dec 2026, M2, read in Filament 1.72.1's
 * source): `FEngine`'s constructor records the creating thread (`mMainThreadId`) and adopts it into the engine's job
 * system ("We're assuming we're on the main thread here"); `Engine::shutdown` refuses any other thread; an Engine "is
 * not thread-safe", so every call must come from one thread; and UiHelper's surface callbacks and the Choreographer
 * frames that draw the live view arrive on the main thread. So the engine calls stay here, and what is not an engine
 * call goes off it: the GL driver probe and the studio light's file ([start], on IO), a model's file
 * ([readModel], on IO; see HeroStage.build), the faces' drawing (Default). The engine's own steps are split one per
 * screen frame ([start], HeroStage.build), and nothing is destroyed while the GPU is still busy ([later]).
 *
 * One [renderer] for every stage (2 Dec 2026, the M2 follow-up): Filament's `Renderer::terminate` (Renderer.cpp,
 * 1.72.1) makes the thread that destroys a Renderer wait for every command given before it
 * (`Fence::waitAndDestroy(engine.createFence())`), and each stage had its own, destroyed at every change of design —
 * CI's emulator caught the main thread 1.4 s inside `Engine.nDestroyRenderer` (budget 700 ms). It is the only destroy
 * of the engine's that waits (Engine.cpp's other `destroy` calls only queue the command), so the renderer is made
 * with the engine and destroyed only with it ([shutdown]); a stage draws with it and never destroys it. A Renderer may
 * be given another swap chain at each `beginFrame` (Renderer.h: only its frame-timing history is lost, which nothing
 * here reads), the stages already shared theirs between the live view and the stills, and every `beginFrame` …
 * `endFrame` here runs in one go on this thread, so two frames never interleave.
 */
object Studio {

    private const val TAG = "Poster3D"

    /** cmgen's irradiance for studio_ibl.ktx: 9 bands × RGB, pre-scaled. */
    private val SH = floatArrayOf(
        0.628030f, 0.596639f, 0.514248f,
        0.720666f, 0.680821f, 0.595977f,
        0.230869f, 0.191480f, 0.168671f,
        0.030540f, 0.046721f, 0.073494f,
        0.015781f, 0.019485f, 0.025639f,
        0.270893f, 0.250696f, 0.219152f,
        -0.103289f, -0.090106f, -0.078189f,
        0.025889f, 0.032267f, 0.043185f,
        -0.145832f, -0.138433f, -0.122793f
    )
    const val IBL_INTENSITY = 30_000f

    private var tried = false
    private var engineOrNull: Engine? = null
    private var rendererOrNull: Renderer? = null
    private var materials: UbershaderProvider? = null
    private var loader: AssetLoader? = null
    private var resources: ResourceLoader? = null
    private var reflections: Texture? = null

    val engine: Engine get() = engineOrNull ?: error("Studio not started")

    /**
     * The one Renderer every stage draws with, live and still: made with the engine, destroyed only with it — its
     * destroy waits for the GPU on this thread (see above). Its settings are every stage's: cleared to transparent
     * black at each frame ([newRenderer]); a stage that wanted another clear would set it before its own beginFrame.
     */
    val renderer: Renderer get() = rendererOrNull ?: error("Studio not started")

    private fun newRenderer(e: Engine): Renderer = e.createRenderer().apply {
        setClearOptions(Renderer.ClearOptions().apply {
            clear = true
            clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        })
    }

    /**
     * The GL driver this phone would give Filament, e.g. "Adreno (TM) 610 |
     * OpenGL ES 3.2 V@0502.0". Read once through a throwaway 1×1 context.
     */
    val glDriver: String by lazy { readGlDriver() }

    /**
     * The Android emulator's legacy GL translator ("Google SwiftShader",
     * OpenGL ES 3.0, -gpu swiftshader_indirect). Filament does not survive it
     * (checked on the CI emulator, 11 Oct): lit materials come out flat white,
     * the FXAA and translucent-blit shaders fail to compile and abort the app,
     * and shadow maps take the whole emulator down. The same emulator on
     * ANGLE (-gpu swangle_indirect, OpenGL ES 3.1) renders the full poster
     * correctly, as do real phone GPUs, so only this one driver gets flat heroes.
     */
    val isLegacySwiftShader: Boolean by lazy {
        glDriver.contains("SwiftShader", ignoreCase = true) && !glDriver.contains("ANGLE", ignoreCase = true)
    }

    private fun readGlDriver(): String {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        return try {
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return ""
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            val wanted = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            if (!EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, count, 0) || count[0] == 0) return ""
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            surface = EGL14.eglCreatePbufferSurface(display, configs[0],
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return ""
            "${GLES20.glGetString(GLES20.GL_RENDERER)} | ${GLES20.glGetString(GLES20.GL_VERSION)}"
        } catch (t: Throwable) {
            ""
        } finally {
            // The display stays initialised: it is shared with Filament and the UI.
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        }
    }

    private const val EGL_OPENGL_ES3_BIT = 0x40

    /**
     * True when the posters should show their 3D heroes on this phone. Starts the engine on the calling thread at
     * once if it is not up: for tests. The app starts it with [start] and asks [ready].
     */
    fun available(context: Context): Boolean {
        if (isLegacySwiftShader) {
            Log.i(TAG, "legacy SwiftShader translator ($glDriver): posters draw flat")
            return false
        }
        return engineReady(context)
    }

    /**
     * True once [start] (or [available]) has started the engine and this phone draws 3D. Starts nothing: false
     * until then, so a design asked before the engine is up is drawn flat and asked again once it is.
     */
    val ready: Boolean get() = tried && engineOrNull != null && !isLegacySwiftShader

    /**
     * True once the engine is up; false on a phone that cannot start it.
     * Unlike [available] this ignores [isLegacySwiftShader], so the on-device
     * test can still check the parts of the frame that driver does take.
     * Every step at once, on the calling thread (the engine's): for tests. The app uses [start].
     */
    fun engineReady(context: Context): Boolean {
        if (!tried) {
            try {
                val cube = lazy { readLight(context) }
                for (step in 0 until STEPS) startStep(step) { cube.value }
                tried = true
            } catch (t: Throwable) {
                failed(t)
            }
        }
        return engineOrNull != null
    }

    /** The engine's start, one step per screen frame; each step is done once whoever does it. */
    private const val STEPS = 4

    private fun startStep(step: Int, cube: () -> KtxCube) {
        when (step) {
            0 -> {
                if (engineOrNull == null) {
                    Gltfio.init()
                    engineOrNull = Engine.create()
                }
                // Only queues commands (no wait); made once, never per stage.
                if (rendererOrNull == null) rendererOrNull = newRenderer(engine)
            }
            1 -> if (materials == null) materials = UbershaderProvider(engine)
            2 -> {
                if (loader == null) loader = AssetLoader(engine, materials!!, EntityManager.get())
                if (resources == null) resources = ResourceLoader(engine)
            }
            3 -> if (reflections == null) reflections = Ktx.upload(engine, cube())
        }
    }

    private fun readLight(context: Context): KtxCube =
        KtxCube.read(context.assets.open("poster3d/studio_ibl.ktx").use { it.readBytes() })

    private fun failed(t: Throwable) {
        Log.w(TAG, "3D unavailable, posters draw flat", t)
        shutdown()
        tried = true
    }

    private val starting = Mutex()

    /**
     * Start the engine for the app, on the main thread, after the screen has drawn a frame (the ANR audit's M2: it
     * started inside the first design's drawing, the GL probe and the 0.5 MB light file included). The GL driver
     * probe and the light's file are read on IO; the engine's four steps run one per frame, each after that frame is
     * drawn, so a touch is answered between them. False on a phone that draws flat ([available]'s answer). A start
     * cancelled half way is finished by the next one; two at once share one.
     */
    suspend fun start(context: Context): Boolean {
        if (tried) return ready
        val app = context.applicationContext
        nextFrame()
        val cube = withContext(Dispatchers.IO) {
            // The throwaway EGL context and the file: neither is an engine call.
            if (isLegacySwiftShader) null else readLight(app)
        }
        if (cube == null) {
            Log.i(TAG, "legacy SwiftShader translator ($glDriver): posters draw flat")
            return false
        }
        starting.withLock {
            if (tried) return ready
            try {
                for (step in 0 until STEPS) {
                    nextFrame()
                    startStep(step) { cube }
                }
                tried = true
            } catch (c: kotlinx.coroutines.CancellationException) {
                // Left as far as it got; the next start (or engineReady) does the rest.
                throw c
            } catch (t: Throwable) {
                failed(t)
            }
        }
        return ready
    }

    private val main by lazy { Handler(Looper.getMainLooper()) }

    /**
     * Resumes on the main thread once the next screen frame has been drawn: the frame callback runs before that
     * frame's drawing, so the resume is posted behind it.
     */
    suspend fun nextFrame() {
        val choreographer = Choreographer.getInstance()
        suspendCancellableCoroutine<Unit> { cont ->
            val after = Runnable { if (cont.isActive) cont.resume(Unit) }
            val frame = Choreographer.FrameCallback { main.post(after) }
            choreographer.postFrameCallback(frame)
            cont.invokeOnCancellation {
                choreographer.removeFrameCallback(frame)
                main.removeCallbacks(after)
            }
        }
    }

    // ------------------------------------------------------------------ letting go

    private val graves = Graves(
        probe = { val e = engine; e.createFence().also { e.flush() } },
        passed = { f ->
            when (f.wait(Fence.Mode.DONT_FLUSH, 0)) {
                Fence.FenceStatus.CONDITION_SATISFIED -> true
                Fence.FenceStatus.TIMEOUT_EXPIRED -> false
                else -> null
            }
        },
        drop = { f -> engineOrNull?.destroyFence(f) },
        now = { SystemClock.uptimeMillis() },
        failed = { t -> Log.w(TAG, "a 3D part could not be let go", t) }
    )
    private var sweeping = false
    private val sweep = object : Runnable {
        override fun run() {
            if (engineOrNull != null && graves.tick()) main.postDelayed(this, SWEEP_MS) else sweeping = false
        }
    }
    private const val SWEEP_MS = 16L

    /**
     * Run [bury] — the engine's destroy calls for something let go — once the GPU has done the work given before it
     * ([Graves]); main thread. The caller has already stopped drawing it. Until then it holds its memory, never the
     * main thread.
     */
    fun later(bury: () -> Unit) {
        val e = engineOrNull ?: return bury()
        graves.add(bury)
        e.flush()
        if (!sweeping) {
            sweeping = true
            main.post(sweep)
        }
    }

    /**
     * The screen showing the 3D on [view] is ending; call after its stage is destroyed (no UiHelper on [view] any
     * more). Its surface goes once the view leaves the window, and a swap chain whose destroy a stage gave the engine
     * without waiting ([HeroStage.detach]) may still be on the render thread's list. Filament's rule is that the
     * surface outlives that destroy. Until 2 Dec 2026 this waited for it on the main thread (`flushAndWait`: 1.6-3.4 s
     * on CI's emulator while the first shaders compiled). Now the view is told to keep its SurfaceTexture
     * (`onSurfaceTextureDestroyed` answers false, TextureView's documented way: the app then releases it) and the
     * release is a burial ([later]): it runs once a fence made after every destroy given so far has passed, so the
     * swap chain is gone first, and the main thread never waits. Once per screen.
     */
    fun surfaceGoing(view: TextureView) {
        view.setSurfaceTextureListener(object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {}
            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                later { surface.release() }
                return false
            }
        })
    }

    /** Burials still waiting for the GPU (for the on-device test: none once it is idle). */
    val lettingGo: Int get() = graves.waiting

    /** A fresh light for one scene (each scene owns its IndirectLight). */
    fun studioLight(): IndirectLight =
        IndirectLight.Builder()
            .reflections(reflections!!)
            .irradiance(3, SH)
            .intensity(IBL_INTENSITY)
            .build(engine)

    /**
     * Load a .glb from assets with its textures, all on the calling thread; the caller adds its entities to a scene.
     * For tests (HeroStage's test constructor); the app reads the file off the main thread (HeroStage.build).
     */
    fun load(context: Context, path: String): FilamentAsset = parse(readModel(context, path), path).also { finish(it) }

    /** A .glb's bytes from assets, ready for the engine: no engine call, so off the main thread (IO). */
    fun readModel(context: Context, path: String): ByteBuffer {
        val bytes = context.assets.open(path).use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes)
        buffer.rewind()
        return buffer
    }

    /** The model's entities and materials from [readModel]'s bytes (engine thread). */
    fun parse(model: ByteBuffer, path: String): FilamentAsset = loader!!.createAsset(model) ?: error("Could not read $path")

    /** The model's buffers and textures handed to the engine (engine thread). */
    fun finish(asset: FilamentAsset) {
        resources!!.loadResources(asset)
        asset.releaseSourceData()
    }

    fun destroyAsset(asset: FilamentAsset) {
        loader?.destroyAsset(asset)
    }

    private fun shutdown() {
        try {
            resources?.destroy(); loader?.destroy(); materials?.destroyMaterials(); materials?.destroy()
            reflections?.let { engineOrNull?.destroyTexture(it) }
            // The renderer's one destroy: only with the engine (a start that failed), never per stage.
            rendererOrNull?.let { engineOrNull?.destroyRenderer(it) }
            engineOrNull?.destroy()
        } catch (_: Throwable) {
        }
        resources = null; loader = null; materials = null; reflections = null; rendererOrNull = null; engineOrNull = null
    }
}
