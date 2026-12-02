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
