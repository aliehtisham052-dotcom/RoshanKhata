# Roshan Khata: the fix of the medium ANR risk M2, the posters' 3D on the main thread (2 Dec 2026, branch kmp-desktop-16)

Follows `docs/anr-audit-02dec2026.md` (M2) and the pattern of `docs/anr-fix-c1-c2-02dec2026.md`. **The Android and
instrumented code here was not compiled**: there is no Android Gradle build in this environment, so CI's build is the
first compile. The two new plain-Kotlin classes (`Graves`, `KtxCube`) and the three JVM test classes were compiled and run
here with Gradle's own Kotlin compiler (lesson 93; `/home/claude/work/m2-jvm/run.sh`): **OK (19 tests)**. Every check of
`strings.yml` passes (37 of 37). Filament's own behaviour below was read in its 1.72.1 source (Engine.cpp,
Renderer.cpp, Fence.java, UiHelper.java), not assumed.

## What was found (read in the code)

- **Engine start inside the first drawing.** `PosterActivity.heroOf` called `Studio.available`, which on first use ran the
  EGL probe (a throwaway GL context, `Studio.readGlDriver`), `Engine.create`, the ubershader materials, the asset
  loaders and read + parsed the 0.5 MB studio light (`studio_ibl.ktx`) — all on the main thread, at the first
  `updateHero`/page picture.
- **Every stage built on main.** `HeroStage`'s constructor read its .glb from assets (35-700 KB), and
  `PosterActivity.newStage` drew the seal/coin/crate face (two 512x512 Canvas bitmaps) on main before it.
- **Every change of design destroyed on main with three waits for the GPU.** `updateHero` -> `stage.destroy()` ->
  `detach()` -> UiHelper -> `onDetachedFromSurface` -> `engine.flushAndWait()`; then `destroy`'s own
  `engine.flushAndWait()`; then `engine.destroyRenderer`, whose `FRenderer::terminate` itself does
  `Fence::waitAndDestroy(engine.createFence())` (waits for every command given so far). With the first frame's shaders
  compiling on the render thread (5.3 s on the CI emulator, `HeroStage.kt` comment) each wait was that long.
- **The page pictures did the same.** `heroShot` built a temporary stage per design (first run) and destroyed it the same
  way; a refused still frame was retried with `engine.flushAndWait()` up to four times (`capture`).
- **No coalescing.** Five arrow taps built and destroyed up to five live stages.

## Root cause

Filament's engine calls must stay on one thread, and here that thread is the main one by necessity, not by accident:
`FEngine`'s constructor records the creating thread (`mMainThreadId`) and adopts it into the engine's job system
("We're assuming we're on the main thread here"); `Engine::shutdown` refuses any other thread
(`FILAMENT_CHECK_PRECONDITION(ThreadUtils::isThisThread(mMainThreadId))`); an Engine "is not thread-safe"; and UiHelper's
surface callbacks and the Choreographer frames that draw the live view arrive on main. The code was written as "main
thread only" (correct for the engine calls) and so also did there what is NOT an engine call — file reads, the GL probe,
Canvas drawing — and it waited for the GPU (`flushAndWait`, destroyRenderer's fence) where nothing required a wait.

**Honest statement:** the engine calls themselves (create, createAsset, loadResources, texture upload, render) still
run on the main thread — they must. What moved is everything else, and the waits.

## The fix

- `ui/poster3d/Studio.kt`
  - `start(context)` (`:211`): the app's one way to start the engine. Waits a drawn frame (`nextFrame`, `:247`: the
    Choreographer callback posts the resume behind that frame's drawing), runs the GL probe and reads+parses the light
    on `Dispatchers.IO`, then the engine's four steps (`startStep`, `:178`: Engine.create; materials; loaders; the light's
    upload) each after its own frame, under a Mutex; a cancelled start is finished by the next one. `ready` (`:154`)
    answers without starting anything. `available`/`engineReady` stay for the tests (all steps at once).
  - `readModel` (`:326`, IO), `parse` (`:334`), `finish` (`:337`): the .glb's bytes vs. the engine's two steps.
    `load` (all three on the calling thread) is now only the tests' path.
  - `later(bury)` (`:288`) + `Graves` (new `Graves.kt`): engine objects a stage let go are destroyed once a probe fence
    (`createFence` + `flush`, polled with `wait(DONT_FLUSH, 0)`, never blocking) has passed **within 250 ms of being made**
    (the driver is keeping up, so destroyRenderer's own fence wait covers at most a frame or two); a probe that took
    longer is replaced; after 3 s the next probe to pass buries anyway; a fence not passed is never dropped; burials in
    order, one that throws does not stop the rest. Swept every 16 ms on main while anything waits.
  - `surfaceGoing()` (`:304`): when the screen ends, its view's surface goes; if anything let go is not yet buried, one
    `flushAndWait` so no swap chain's destroy is still pending (Filament's rule for a surface that goes).
- `ui/poster3d/KtxCube.kt` (new, plain Kotlin): the KTX parse, off main; `Ktx.upload` is the engine part.
- `ui/poster3d/HeroStage.kt`
  - `build(...)` (`:406`, the app's way): model read on IO, face drawn and copied to pixels on Default (`Face`), then
    `parse` / `finish` / the stage's own objects one frame apart; cancelled half way, the model is destroyed. The
    old public constructor is now `@VisibleForTesting` (`:62`, the on-device tests build inside `runOnMainSync`).
  - `destroy()` (`:555`): stops drawing and detaches at once; every engine object goes in `Studio.later` (renderer,
    view, scene, IBL, sun entity and component, camera component and entity, the asset, face textures). `alive` counts
    stages made and not yet buried (for the on-device leak check).
  - `onDetachedFromSurface` (`:318`): `flush()` when `detach()` lets the surface go itself (the TextureView keeps its
    SurfaceTexture; the destroy only has to precede the next swap chain on it, which the command stream's order does),
    `flushAndWait()` when the surface goes on its own (Filament's usage note).
  - `capture` (`:435`): a refused frame is asked again 16 ms later after `flush()`, for up to `WAIT_MS` (20 s), with the
    still's projection and pose set again before each try (the live view's frames now run in between); a stage let go
    meanwhile ends the picture at once and touches its view no more.
- `PosterActivity.kt`
  - `onCreate`: `Studio.start(this)` (`:321`) before `loaded = true` (pictures still show the 3D hero, never flat first).
  - `heroOf`: `Studio.ready` instead of `Studio.available` (never starts the engine).
  - `updateHero` (`:1625`): a stage for another key is retired (`retireStage`, `:1609`), a build for another key
    cancelled; a new build waits `SETTLE_MS` (150 ms, the picture's own typing pause) then `newStage` (`:1586`, suspend,
    face inputs read on main, drawn off it); a build replaced as it finished is destroyed, never shown; on failure the
    design is drawn flat as before. `heroComing()` (`:1603`) keeps the live picture's hero hole while the 3D is on its
    way; `maybeShowLive` (`:551`) waits for it (the build's arrival asks again) — no flat-then-3D blink.
  - `sharePoster` joins the build first (`:1851`), so the picture sent is the 3D one, as before.
  - `onDestroy`: cancels the build, destroys the stage, `Studio.surfaceGoing()` (`:2023`).

Same drawn result: the same model, light, face pixels (the same Canvas code, the same `copyPixelsToBuffer`), the same
camera, look, pose and capture path; the pages and small pictures use the same `asLive` stills.

## Tests

- `app/src/test/.../ui/poster3d/Poster3dOffMainTest.kt` (8, source checks, KhataVoiceOffMainTest's style): start's probe
  and file inside the IO hop, a frame before it and before each engine step, the resume posted behind the frame; the
  poster screen never calls `Studio.available/engineReady/load` or the test constructor, uses `Studio.start` before
  `loaded` and `Studio.ready` in `heroOf`; `build` reads on IO, draws on Default, frames between parse/finish/stage, the
  model destroyed in `finally`; exactly one `flushAndWait` in HeroStage (the surface that goes), none in `destroy` or
  `capture`, the retry re-projects before `beginFrame`; the burial polls a `DONT_FLUSH, 0` fence; every engine object a
  stage makes has its destroy in the burial (10 pairs) and both swap chains their destroys; updateHero cancels, settles,
  destroys a replaced build, waits in `maybeShowLive`; onDestroy cancels and calls `surfaceGoing` after the destroy;
  sharing joins the build.
- `GravesTest` (8, plain JVM): nothing buried before the probe passes and the probe is not replaced while waiting; a
  fresh probe buries in order; a stale one is replaced; an always-busy driver still lets go after 3 s; graves added after
  a probe wait for their own; a throwing burial does not stop the rest; a failed fence does not hold them for ever; idle
  asks for nothing.
- `KtxCubeTest` (3, plain JVM, the real `studio_ibl.ktx`): header by hand, each level's face size, first and sixth face
  bytes at their file offsets, every byte of the file accounted for; a non-cube and a big-endian file refused.
- `Poster3dOnDeviceTest.five_design_changes_200ms_apart_keep_the_main_thread_free` (CI only): opens the poster screen on
  a 3D design, waits for its live 3D poster, then 5 arrow taps 200 ms apart under a main-thread heartbeat (posted every
  16 ms, BigBookPerfTest's `MainWatch`); asserts the longest stall < 700 ms, the last design's live poster back (with a
  live stage when it has a 3D hero), `Studio.lettingGo` back to 0, and after the screen closes `HeroStage.alive` back to
  where it was. Skipped where the device draws flat (legacy SwiftShader, no GLES 3).
- **15 planted bugs, all killed** (`/home/claude/work/m2-jvm/mutate.py`): destroy waits for the GPU again; a detached
  surface always waited for; a refused still frame waited for; the light read on main; the model read on main; graves
  buried before the fence passes; a stale probe buries; the renderer never destroyed; a build for another design not
  cancelled; no settle; heroOf starting the engine; KTX level size wrong; a replaced stage not let go; the screen's end
  not waiting for a let-go surface; engine steps without a frame between.

## Honest limits

- **Engine calls are still on main** (create, materials, loaders, light upload, createAsset, loadResources, the stage's
  objects, rendering). Split one per frame, but each step's own cost is unmeasured here; `Engine.create` waits for the
  render thread's GL context. The on-device heartbeat is the evidence.
- **A burial can still wait** inside `destroyRenderer` for what was given after its probe (bounded by the 250 ms
  freshness rule; after 3 s of a driver that is always busy it buries anyway and may wait for that frame).
- **The screen's end waits once** (`Studio.surfaceGoing`) when something let go is not yet buried — up to whatever the GPU
  still has (e.g. leaving during the very first shader compile). Needed: Android releases the TextureView's surface right
  after `onDestroy`. A surface that disappears on its own (UiHelper attached) still waits too (Filament's rule).
- **A GPU that hangs** leaves let-go stages unburied (memory, not the main thread); before, it froze the screen.
- **The flush-only detach relies on** the TextureView keeping its SurfaceTexture while the activity is attached (it is
  released on detach from the window; the existing 0x0-size note at `onResized` is the evidence it survives a stop). If
  a device releases it earlier, Filament would destroy an EGL surface on an abandoned window (an EGL error, logged).
- A capture cancelled by its caller (the screen closed mid-share) still pumps until the picture or the 20 s watchdog,
  as before; a stage let go meanwhile now ends it at once.
- `SETTLE_MS` adds 150 ms before a new live stage is built (invisible in Design: the page shows the same picture and the
  live layer waits for the pager to rest; in Words/Send the hero spot stays empty that much longer after a language,
  name or percent change — it already stood empty until the first frame).
- The constructor-built stage of a test (`HeroStage(context, ...)`) still reads on the calling thread, on purpose.

## What CI must prove

1. The app, unit and instrumented sources compile (first compile of `Studio.start`/`nextFrame`/`later`/`surfaceGoing`,
   `Fence` use, `HeroStage.build`/`Face`/the private primary + `@VisibleForTesting` secondary constructor, the capture
   runnable, PosterActivity's `heroJob`, the anonymous-function face drawers).
2. `GravesTest` (8), `KtxCubeTest` (3), `Poster3dOffMainTest` (8), `LiveSizeTest` pass — read each class's line.
3. On the emulator: `Poster3dOnDeviceTest` — `every_hero_renders_in_3d_and_lands_on_its_poster` (the drawn result is
   unchanged: same solid/gold/clear counts as before) and `five_design_changes_200ms_apart_keep_the_main_thread_free`
   (read its "longest stall" log line, not only the verdict; if it fails, the report names the design and state);
   `PosterVideoOnDeviceTest` (frames through the new capture); `PosterScreenProofTest`
   (`a_new_design_never_shows_through_the_last`: the reveal still waits for the hero; compare its pictures with the
   last run's), `EveryScreenOpensTest`, `KeyboardOnDeviceTest`.
4. Not provable on CI: a real phone's first open (engine steps' cost), leaving the screen during the first shader
   compile, rotation mid-build, a low-end GPU.

Proposed register row: `/home/claude/work/anr-m2-bugclass-rows.tsv` (id BC-495, to be numbered when added).
