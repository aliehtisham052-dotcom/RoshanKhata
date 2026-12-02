# Roshan Khata: the posters' 3D, one renderer for every stage (2 Dec 2026, branch kmp-desktop-16)

Follows `docs/anr-fix-m2-02dec2026.md` (M2). **The Android and instrumented code here was not compiled**: there is no
Android Gradle build in this environment (lesson 93), so CI's build is the first compile. The plain-Kotlin classes and the
JVM tests were compiled and run here with Gradle's own Kotlin compiler (`/home/claude/work/poster-jvm/run.sh`). Filament's
behaviour below was read in its 1.72.1 source (the `v1.72.1` tag on GitHub: Renderer.cpp, Renderer.h, Renderer.java,
Engine.cpp, Engine.java, FrameSkipper.cpp/.h, Fence.cpp, View.cpp, Scene.cpp, SwapChain.cpp, Texture.cpp,
IndirectLight.cpp, MaterialInstance.cpp, Material.cpp, VertexBuffer.cpp, IndexBuffer.cpp, Camera.cpp, gltfio's
AssetLoader.cpp and FilamentAsset.cpp, UiHelper.java), not assumed.

## The facts (CI of commit 3103a0b, emulator API 30)

- `Poster3dOnDeviceTest.five_design_changes_200ms_apart_keep_the_main_thread_free` failed: the main thread's longest
  stall **1,406 ms** (budget 700 ms).
- The stack caught in the stall: `Engine.nDestroyRenderer` <- `Engine.destroyRenderer` <- the `HeroStage.destroy` burial
  (`HeroStage.kt` ~561) <- `Graves.tick:63` <- Studio's sweep.
- Report mode also showed `Studio.surfaceGoing` in `PosterActivity.onDestroy` waiting **1.6-3.4 s** (`flushAndWait`).

## Root cause (read in the code and in Filament's source)

- Every `HeroStage` made its own `Renderer` (`HeroStage.kt:110`, `engine.createRenderer()`) and its burial destroyed it.
- `FRenderer::terminate` (Renderer.cpp:186-205) runs `Fence::waitAndDestroy(engine.createFence())`: the calling thread
  waits for every command given so far. It is the **only** engine destroy that waits: in the files listed above,
  `waitAndDestroy` / `Fence::wait` appear only in Renderer.cpp, Fence.cpp and Engine.cpp's own `flushAndWait`; every
  other `Engine::destroy` is `terminateAndDestroy`, which queues the driver command. `FrameSkipper::terminate` only
  destroys its fences; `FSwapChain::terminate` only queues `destroySwapChain`; gltfio's `~FFilamentAsset` only calls
  `engine->destroy`.
- M2 moved the destroys into a fenced burial (`Studio.later`, `Graves`), so the wait shrank to "what was given since the
  probe fence" — but with the next design's first frame and shaders queued meanwhile, that was still 1.4 s. The M2 source
  check listed `engine.destroyRenderer(renderer)` as a required burial, which pinned the blocking call in place.
- The screen's close: Filament's rule (UiHelper's usage note) is that a surface must outlive the destroy of its swap
  chain, and M2 met it by waiting on the main thread (`flushAndWait`) whenever anything let go was not yet buried —
  which is always the case right after `stage.destroy()` in `onDestroy`.

## The fix

- `ui/poster3d/Studio.kt`
  - `renderer` (public getter) + `rendererOrNull`: the one Renderer, made in the engine's first start step right after
    `Engine.create()` (`startStep` step 0, `newRenderer`), destroyed only in `shutdown` (a start that failed), before the
    engine. `newRenderer` sets the clear every stage set (clear on, transparent black) once.
  - `surfaceGoing(view: TextureView)` replaces `surfaceGoing()`: no wait. It sets a `SurfaceTextureListener` on the view
    whose `onSurfaceTextureDestroyed` answers **false** (TextureView then does not release the SurfaceTexture; the app
    must) and hands `surface.release()` to `later { }` — a burial runs only after a probe fence made after every destroy
    given so far has passed, so the swap chain's destroy has run on the render thread before the surface goes.
  - The header comment says why one renderer, with the Filament facts.
- `ui/poster3d/HeroStage.kt`: `private val renderer: Renderer = Studio.renderer`; its own `setClearOptions` removed (now
  in Studio, the same values); `engine.destroyRenderer(renderer)` removed from the burial. Nothing left in the burial waits.
- `ui/poster3d/Graves.kt`: comment only (no burial waits now; the fence still orders the destroys before the surface's
  release). Logic unchanged.
- `PosterActivity.kt`: `onDestroy` calls `Studio.surfaceGoing(heroView)` after `heroJob?.cancel()` and `stage?.destroy()`
  (the UiHelper is gone from the view before its listener is replaced).

**Same drawn result:** the same views, scenes, lights, models, faces, cameras and capture path; the clear options are the
values each stage set. Filament calls stay on the main thread (unchanged rule).

### Why one renderer is safe here

- Renderer.h (`beginFrame`): a different swap chain per `beginFrame` is allowed; only the FrameInfo history (frame
  timing) "can be lost", and nothing here reads it (no `getFrameInfoHistory`, no dynamic resolution, no display info or
  frame rate options set).
- The stages already shared a renderer between the live view and the stills: the shared picture (`stillPicture`) and the
  video (`PosterVideo`, `frameAt`) capture on the live stage while it draws.
- Every `beginFrame` ... `endFrame` (the live `doFrame`, the still's `begin`, the `pump`) runs in one go on the main thread,
  so two frames never interleave on the one renderer (the source check holds it).

## Tests

- `app/src/test/.../ui/poster3d/SharedRendererTest.kt` (new, 5 source checks, Poster3dOffMainTest's style):
  HeroStage never calls `createRenderer(` / `destroyRenderer(` / `setClearOptions(`, its renderer is `Studio.renderer`, its
  burial has no renderer and no `flushAndWait`; in the whole of `app/src/main/java` only Studio.kt makes and destroys a
  renderer, once each — made in `newRenderer` from step 0 after `Engine.create()` behind `rendererOrNull == null`, destroyed
  in `shutdown` before `engineOrNull?.destroy()`; the shared clear is on and transparent black; 3 `beginFrame` and 3
  `endFrame` in HeroStage, each ended in its own block, no suspension inside a frame; Studio has no `flushAndWait`,
  HeroStage exactly one (a surface that goes on its own); `surfaceGoing(view)` answers false and releases in `later { }`;
  `onDestroy` cancels the build and destroys the stage before `Studio.surfaceGoing(heroView)`.
- `Poster3dOnDeviceTest.five_design_changes_200ms_apart_keep_the_main_thread_free` (CI only): unchanged budget (700 ms) for
  the five changes; **new**: a second heartbeat watches the screen's close (from the end of the scenario block until
  `ActivityScenario` has closed it) and asserts its longest stall is under the same 700 ms, logging the main thread's stack
  when a stall passes 300 ms.
- Run here: **24 of 24** (GravesTest 8, KtxCubeTest 3, SharedRendererTest 5, Poster3dOffMainTest 8 with the patch below).
- **16 planted bugs, all killed** (`/home/claude/work/poster-jvm/mutate.py`, each in a copy of `app/src/main/java`): a stage
  makes its own renderer; the burial destroys the renderer; the studio never makes it; it is made again without the guard;
  shutdown leaks it; destroyed after the engine; a stage sets its own clear; the shared renderer does not clear; the clear
  is not transparent; the close waits for the GPU again; the view releases the surface itself; the surface released at
  once; the listener replaced before the stage goes; another file makes a renderer; a frame ended in a later post; the
  close back to the old no-argument call.
- `kt_shape.py`: OK on all six changed .kt files; `scripts/check_main_thread.py` and `scripts/check_visibility.py` pass.

### Needed outside this change (another file's owner)

`Poster3dOffMainTest` (M2) pins the old code in two of its eight tests and fails without this patch:
`/home/claude/work/poster-offmain-test.patch` (`git apply --check` passes). It drops the
`"engine.createRenderer()" to "engine.destroyRenderer(renderer)"` pair (SharedRendererTest holds the renderer now) and
changes the close's check to `Studio.surfaceGoing(heroView)` after `stage?.destroy()` and a release in `later { }` with no
`flushAndWait`. The M2 mutant script (`/home/claude/work/m2-jvm/mutate.py`) has two anchors that no longer exist (M8, the
renderer's destroy; M15, `Studio.surfaceGoing()`).

## Honest limits

- **Not compiled** (CI first). The Filament and Android symbols used were read in their sources: `Engine.createRenderer`,
  `Engine.destroyRenderer`, `Renderer.setClearOptions`, `Renderer.ClearOptions.clear` / `clearColor` (double[]) — all already
  used in the repo before; `TextureView.setSurfaceTextureListener`, `TextureView.SurfaceTextureListener` (four methods),
  `SurfaceTexture.release` (Android SDK).
- **The frame skipper is shared now.** Filament skips a frame while the frame two before it is still on the GPU
  (FrameSkipper latency 2). A page picture's temporary stage (`heroShot`) used to have a fresh renderer that never refused;
  now its still may be refused while the live stage draws and is asked again every 16 ms up to `WAIT_MS` (20 s), the
  existing retry. A still that never gets a frame turns the page pictures flat (`shotsOff`), as before. The live view's
  frames also retry at the next vsync.
- **The kept SurfaceTexture** relies on TextureView asking `onSurfaceTextureDestroyed` when the view leaves the window and
  honouring false (the listener's documented contract). Frames for the old swap chain still in the command stream (at most
  about two) may queue buffers into a SurfaceTexture nobody consumes; that runs on Filament's render thread, never on main
  (not verified on a device). A GPU that hangs keeps the SurfaceTexture until a fence passes (memory, as for every burial).
- **Other main-thread work per change is unmeasured here:** `ResourceLoader.loadResources` (gltfio decodes a model's
  textures on the calling thread), material instances and texture uploads, `Engine.flush` if the command buffer were full.
  None was in the failing stack; the on-device heartbeat is the evidence.
- A surface that disappears on its own while a UiHelper is attached still waits (`flushAndWait` in
  `onDetachedFromSurface`, UiHelper's rule) — unchanged.

## What CI must prove

1. The app, unit and instrumented sources compile (`Studio.renderer`/`newRenderer`, `surfaceGoing(view)` and its
   anonymous listener, `HeroStage`'s field, the on-device test's second `MainWatch`).
2. With the patch applied: `SharedRendererTest` (5), `Poster3dOffMainTest` (8), `GravesTest` (8), `KtxCubeTest` (3),
   `LiveSizeTest` pass.
3. On the emulator: `Poster3dOnDeviceTest` — read both "longest stall" log lines (the five changes; the close), not only
   the verdict; `every_hero_renders_in_3d_and_lands_on_its_poster` (same solid/gold/clear counts as the last run);
   `PosterVideoOnDeviceTest`, `PosterScreenProofTest` (compare its pictures with the last run's), `EveryScreenOpensTest`.

Register rows: `/home/claude/work/poster-rows.tsv` (BC-580 the per-stage renderer's destroy, BC-581 the close's wait).

## Follow-up: the close stall (CI of 3bd2e42)

**Facts.** The five design changes now pass (the shared renderer). The new close assertion failed: longest stall
**937 ms** (budget 700, was 1.6-3.4 s before 3bd2e42). The one stack taken at 300 ms was in a draw:
`Path.nArcTo` <- ... <- `MaterialShapeDrawable.calculatePath` <- `MaterialShapeDrawable.getOutline` <- `LayerDrawable.getOutline`
— a MaterialButton's background outline being rebuilt (Material 1.12's button background is a LayerDrawable over a
MaterialShapeDrawable; a shape whose corners differ, as in a toggle group, has its outline computed as a path).

**What was read on the main thread during the close (no device here):**
- `ActivityScenario.close()` on API 30 (androidx.test core, `InstrumentationActivityInvoker.finishActivity`): only
  `activity.finish()` on the main thread and two broadcasts; the empty-activity step is for API 29 and below.
- PosterActivity has no `onPause`. `onStop`: `stage?.detach()` (UiHelper detach, `destroySwapChain` + `flush`, no wait);
  BaseActivity's `onStop`: `UsageLog.screenStopped` and `AppLock.Away.bookStopped` (counters only). `onDestroy`: job
  cancels, `stage?.destroy()` (a burial, no wait), `Studio.surfaceGoing(heroView)` (a listener, no wait), then
  `setImageDrawable(null)` on the preview and the design strip's pictures (no draw: the window is removed in the same
  message, `removeViewImmediate`). `AccessUi.screenGone` is one comparison. None of these draws.
- So the 937 ms stall is a traversal/draw of a window in the app's process with Material buttons, not a close callback
  as read. One sample cannot say whose window, why it redrew, or whether the time was the draw at all.

**What was changed (the test only; no app code, on purpose, until the evidence names the work):**
- `Poster3dOnDeviceTest.MainWatch`: a post still waiting after 300 ms is now **sampled every 100 ms** until it runs (up to
  10 s), 48 frames deep. `report()` gives each stall (offset, length, sample count), the **app frames by how many samples
  hold them**, the **message** being handled (the frames above Looper), the **phase** (Choreographer, measure, layout,
  draw, outline, a lifecycle step) and the leaf frames. `logSamples()` writes up to 12 samples per stall to logcat.
  Both watches (the five changes and the close) use it; the five changes' report line carries it too.
- New `CloseLog`: from the moment the close starts, each activity's **lifecycle callbacks timed** with Android 10's
  pre/post callbacks (onPause, onStop, onDestroy of the poster screen; onStart/onResume of what comes back) and each
  window frame whose **main-thread part** (FrameMetrics: input, animation, measure/layout, draw, sync; the
  unknown delay before the frame is logged but not counted to the window) passes 50 ms, for the poster screen's window and any activity resumed meanwhile. It reads the metrics on a thread of
  its own and is removed after the close.
- Assertions: first **the poster screen's own close work** (its longest lifecycle callback or window frame) under
  700 ms, then, unchanged, **every stall on the main thread** during the close under 700 ms. Both messages carry the
  whole attribution. The budget is not loosened.
- Checked here: `kt_shape.py` OK; `MainWatch` (with its outer-companion constants) compiled with Gradle's Kotlin compiler
  and run on a made-up 937 ms stall; `CloseLog` compiled against stubs shaped like Android's `Application`,
  `ActivityLifecycleCallbacks` (with the API 29 default methods), `Window`, `FrameMetrics`, `HandlerThread`. The real
  instrumented compile is CI's.

**Next, from the CI log** (`Poster3D` tag): the "closing:" line, the "close:" lifecycle lines, the "close frame:" lines
and the "closing stall n sample m" lines. If the poster screen's own frame or callback holds the time, the fix goes there
(the window and phase name it). If the stall is another window's frame (the screen that comes back), the first
assertion passes and the second says so with the frame lines — the evidence to keep or re-scope that check honestly.

Register row: `/home/claude/work/poster2-rows.tsv` (BC-582, the one-sample attribution); BC-583/584 are kept for the
cause once the CI log names it.
