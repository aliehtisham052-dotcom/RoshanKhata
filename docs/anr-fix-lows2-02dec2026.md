# Roshan Khata: the fix of the low ANR findings L2, L3, L4 and L6 (2 Dec 2026, branch kmp-desktop-16)

Follows `docs/anr-audit-02dec2026.md` (Low list) and `docs/anr-fix-lows-02dec2026.md` (L5, L7-L9 and the test safety
net, whose "Which lows remain" list this closes except L1 and L10). **The Android code here was not compiled**: there is
no Android Gradle build in this environment, so CI is the first compile. The plain-Kotlin classes and their JVM tests were
compiled and run here with Gradle's own Kotlin compiler (lesson 93; `/home/claude/work/anr-lows2/run.sh`): **OK (40 tests,
the 19 new ones with the 21 older ANR and render tests they sit beside)**. Behaviour for the owner is the same: the same
dialogs, the same words, the same files; only the thread that does the disk or pixel work moved.

## L2. The chatbot's reading and a 1.5 s limit

- **Found (read in the code):** the sheet never waits on its thread for the reading: `HudhudSheet.answer`
  (`ui/HudhudSheet.kt:790`) runs `understand` in `withContext(Dispatchers.Default)` inside `host.lifecycleScope.launch`, so
  the screen's thread is suspended-free. There is **no 1.5 s limit there at all** (the audit's "no timeout"). The one
  1.5 s wait that blocks a thread is the phone test pack's drill, `PhoneBudgetRun.Deadline.ask` (`f.get(1500 ms)`,
  `shared/.../PhoneBudgetRun.kt:282`); it is safe only because `PhoneBudgetActivity` runs the whole pack on its own thread
  "phone-pack" (`app/src/devtools/.../PhoneBudgetActivity.kt:120`, dev and debug APKs only, never in the Play bundle).
- **Root cause of the risk:** the limit was planned (`docs/phone-budget-all-meanings.md`, s.181) as
  `withTimeoutOrNull(1500)` around a worker call, "even if the UI thread waits for the answer". A limit written as
  `future.get(ms)` blocks whichever thread asks; the day someone puts it in the sheet's path on main, it is a frozen screen.
- **Fix, with no change in behaviour today:** `ui/EngineDeadline.kt` (new, plain Kotlin and coroutines):
  `suspend fun <T> ask(primary, fallback): Answer<T>`. The reading runs on a worker of its own; the caller **suspends**
  (`withTimeout { done.await() }`), so no thread waits; after `timeoutMs` the caller gets `fallback()`; a late reading is
  interrupted, never read and its worker replaced (a native call that ignores interrupts would otherwise hold the queue);
  a reading that throws is answered by `fallback()`; a cancelled caller (screen gone) cancels the reading and the
  cancellation goes on. **It is not wired into the sheet**: with the current engine there is nothing to fall back to, and a
  limit with no second answer would change the answer (the owner's rule: same answer, same spoken text). When the model
  lands, `HudhudSheet` line 796 becomes `deadline.ask({ understand(...) }, { rulesAnswer(...) })` inside the same
  `withContext(Dispatchers.Default)`.
- **Guard:** `scripts/check_main_thread.py` has a new rule `timed_waits`: any `get/await/join/poll/tryAcquire` with a
  `TimeUnit`, or `awaitTermination`, in `app/src/main` is refused unless listed in `WAITS` with the thread it runs on. Two
  exist and are listed: `PushWake.within` (Firebase's worker thread) and the live line's handshake wait in `OkLines.open`
  (the live runner's IO scope; the nearest `fun` above the line is the listener's `onFailure`, hence that key).
  `scripts/test_check_main_thread.py` plants a `get(1500, ms)`, a latch `await`, an `awaitTermination`, and a comment and a
  string that only mention them (11 planted faults in all, was 8).
- **Tests:** `ui/EngineDeadlineTest` (6, JVM): a 3 s reading with a 300 ms limit leaves a 10 ms heartbeat on the "main"
  stand-in with no gap over 150 ms and answers `rules`; in time = the model's answer and the fallback is never made; the
  reading runs on its own thread; a late reading is interrupted and the next question is not queued behind it (< 200 ms);
  a throwing reading is answered by the fallback; a cancelled caller interrupts the reading and stays cancelled.
  `AnrLows2OffMainTest` (source): the sheet has no `runBlocking`, timed wait or `Deadline`; the pack's `PhoneBudgetRun(` is
  made once and inside its own `Thread({ ... }, "phone-pack").start()`; nothing in the app reaches `PhoneBudgetRun.Deadline`;
  `EngineDeadline` has no blocking call.

## L4. PNG compress and decode on the main thread

- **Found:** the audit's four sites, all on main: `PartyDetailActivity` the entry form's signature, written at every stroke
  (`sigRow.onChanged`, was `:1012`) and read back when a rebuilt screen restores the form (`:2066`); the customer QR share
  (`shareCustomerQr`, was `:4101`; the audit's `:4066-4072` is the same function, whose QR picture itself was already made on IO);
  `SettledCelebration.shareCard` (was `:74-95`).
- **Root cause:** `Bitmap.compress` (a zlib pass over every pixel) and `BitmapFactory.decodeFile` read like cheap helpers
  and sat in click handlers; only the device test's StrictMode (report mode) counted them.
- **Fix:** `ui/ImageFiles.kt` (new): `LINE` (one thread, in order, answers on main: the house's `SpeechLine`) and
  `@WorkerThread writePng / readPng / delete`. The signature's waiting copy is written, deleted and read back **on that
  one line**, so a read-back or delete never overtakes a write still waiting (BC-524: `sigFile.exists()` on main in the form's
  saved state would have said "no file" for a copy still queued, losing the signature on a quick rotation; the check is gone and
  the read-back answers null for a missing file exactly as before). The read-back is put in only if the owner has not signed
  again meanwhile (`!sigRow.changed`). `shareCustomerQr` and `shareCard` draw on main (a View must), write the PNG inside
  `withContext(Dispatchers.IO)`, then open the chooser only if the screen is still there; a write that fails says
  `share_failed` as before. `SettledCelebration` uses the screen's `lifecycleScope` (the process scope if the activity is no
  lifecycle owner).
- **Tests:** `AnrLows2OffMainTest` (source; CI only, like `AnrLowsOffMainTest`): no `.compress(`, `decodeFile(`,
  `FileOutputStream` or `sigFile.exists()/delete()` left in `PartyDetailActivity` / `SettledCelebration`; the exact signature
  wiring; each share's `writePng` inside `withContext(Dispatchers.IO)` before `createChooser`, with the screen check;
  `ImageFiles`' three functions `@WorkerThread`.

## L6. The Hudhud check log's file IO on main

- **Found:** `HudhudVoiceSheet.startCheck` (`:526-543`): Share (`HudhudCheck.share`: read under the log's lock, write the copy,
  open the chooser), Clear (`clear`: delete the file and every copy) and the counts (`counts`: read) ran in click listeners
  and on opening the tools, on main, behind any answer being logged on IO (`@Synchronized`). Tester feature, off by default.
- **Fix:** `HudhudCheck.share` is split into `@WorkerThread copyForShare(context)` (read, sweep, write the copy) and `offer(
  activity, copy)` (main: the chooser and the delayed delete). The sheet: Share runs `copyForShare` in `withContext(IO)`,
  ignores a second tap while one runs, and offers only if the screen is there (else deletes the copy); the counts go through
  `LatestRender` (read on Default, the newest shown); **Clear runs on `AppScope`** (the process's own scope, so the file
  is gone even if the sheet closes meanwhile), and the count and the toast follow once it is.
- **Writes still complete:** `record` was already on IO under the same lock and writes through a temp file and a rename;
  Clear is on the process scope. Unchanged: `markCheck` is still `host.lifecycleScope.launch(Dispatchers.IO)` (see
  recommendations).
- **Tests:** `AnrLows2OffMainTest` (source): `share` no longer exists; every `counts/clear/copyForShare` call in the sheet is
  inside IO, `AppScope.launch` or a `compute = { }`; the clear is on `AppScope` and the count is shown after it; the worker
  half reads and writes, the main half (`offer`) does neither.

## L3. The shop logo decoded on main in onResume

- **Found:** `ShopSheet.paintLogo` -> `BusinessProfile.headerLogo` (prefs, `exists()`, `lastModified()`, `length()`, a
  decode on a cache miss, and `Businesses.active` -> `mkdirs()` for a second shop), from Home's `paintHeaderLine`
  (`MainActivity.kt:830`; the audit's `:771`) and the Khata list (`KhataActivity.kt:1431`), at every onResume, and from the
  shop sheet.
- **Fix:** `ui/OffMainPaint.kt` (new, plain Kotlin): `request(load, paint)` paints the empty look once at the first request
  (the tile is never blank), loads through `LatestRender` (newest asking only, on Default) and paints only when what was
  found is not what the tile shows (same cached bitmap: nothing redrawn, so no flicker when a screen comes back; a
  removed logo paints the storefront glyph again). `ShopSheet.paintLogo(activity, image, glyphPaddingDp)` **keeps its
  signature** and now uses one `OffMainPaint` per tile (a `WeakHashMap`, main thread only; a screen without a lifecycle,
  none in the app, keeps the old synchronous path). `BusinessProfile.headerLogo` and `loadLogo` are `@WorkerThread`
  (every other caller is already on IO or in a PDF/print job).
- **Visible difference:** the first paint of a tile shows the storefront glyph for one frame (a few ms) before a shop's logo
  appears; later resumes keep the logo on screen (no repaint). Nothing else changes.
- **Tests:** `ui/OffMainPaintTest` (6, JVM): the load runs off the main stand-in and a 400 ms load holds it < 100 ms; the empty
  look first, then the logo, both on main; the same logo painted once across three requests; no logo = the glyph once;
  logo A -> B -> removed paints each change; an older slow load never lands over a newer one; a cancelled scope paints
  nothing more. `AnrLows2OffMainTest` (source): `paintLogo`'s only direct `headerLogo(` is the no-lifecycle branch, the
  other is the painter's `load = { }`; `paintLogoNow` only paints; `@WorkerThread` on both BusinessProfile functions;
  both screens still make the same call.

### What the MainActivity call site must change: nothing

`MainActivity.kt:830` (today, in the working copy):

```
com.innovation313.roshankhata.ui.ShopSheet.paintLogo(this@MainActivity, it, 9f)
```

stays exactly as it is (old = new). `paintLogo` itself became asynchronous behind the same signature (`Activity`,
`ImageView`, `Float`), and `AnrLows2OffMainTest` asserts that line, and `KhataActivity.kt:1431`'s
`ShopSheet.paintLogo(this, it, 8f)`, are still there, so a later edit of MainActivity must not introduce a direct
`BusinessProfile.headerLogo` / `loadLogo` call. (The audit's `MainActivity.kt:771` is this same call; the file has grown by
~60 lines since.) If the task that edits MainActivity wants the logo painted only when it can have changed, the existing
`onResume` call is already cheap: after the first load it is a hop to Default, an identity comparison and nothing drawn.

## Guards, ratchets and numbers

- `scripts/check_main_thread.py` (+ `timed_waits`, `WAITS`, its self-test), run: passes; `check_visibility.py`: passes (no
  public signature names an internal type: `EngineDeadline.Answer`, `ImageFiles.LINE` / `SpeechLine`, `OffMainPaint` are all
  public); `check_bug_classes.py`: the register passes, and the five new rows were checked against it (copy of the register
  plus the rows): OK. `anr_guards.py --self-test` OK. `scripts/anr_ratchet.txt` left at `ours=0` (it counts the monkey's ANR
  reports naming the app; nothing here changes what the monkey can show, and it cannot be lowered). `kt_shape.py`: OK on all
  twelve changed or new Kotlin files.
- **28 planted bugs, all killed** (`/home/claude/work/anr-lows2/mutate.py`): the wait made blocking; the late worker not
  replaced; a cancel swallowed; a late reading not interrupted; a timed `get` in the sheet; the pack run off its thread; the
  signature written, compressed, read, deleted or `exists()`-checked on main; the read-back over a newer signature; the QR
  and the card written on main; `compress` inline in the card; `readPng` not for workers; Clear, Share's copy and the
  counts on main; `share` rejoined; `offer` reading the file; the logo decoded on the caller's thread; the painter's load
  on main; `headerLogo` not for workers; the empty look repainted every request; the load on the caller's dispatcher; the
  same logo repainted; a removed logo not shown. (A 29th, "stale load shown" in `LatestRender`, is equivalent: the job
  cancel already stops it, and `LatestRenderTest` holds that class on its own.)

## What CI must prove

1. The app and unit tests compile (the Android edits: `PartyDetailActivity`, `SettledCelebration`, `ShopSheet`,
   `HudhudVoiceSheet`, `HudhudCheck`, `BusinessProfile`, and the new `ImageFiles`, are not compiled here).
2. `AnrLows2OffMainTest` (7), `EngineDeadlineTest` (6), `OffMainPaintTest` (6) pass in build.yml's unit tests; `AnrLowsOffMainTest`
   and `AnrSafetyNetTest` still do.
3. `EveryScreenOpensTest`'s `AnrWatch` StrictMode notice should list fewer app-frame violations: the signature copy,
   `shareCard`/QR share (only when used), the logo decode on Home and Khata, and the check-log reads.
4. On the owner's phone (not provable by CI): sign on the entry form, rotate the phone, the signature is still on the form;
   the settled-account card and the customer QR share open the chooser; Home and Khata show the shop's logo (one frame of
   glyph on the first open of the app); the Hudhud voice settings' Share, Clear and counts.

## Recommendations (not done: outside what was asked)

- `HudhudSheet.markCheck` writes the owner's right/wrong mark on `host.lifecycleScope` (IO): closing the sheet in the same
  moment cancels it. `AppScope.launch` would complete it (one word; `HudhudSheet.kt` was left alone).
- `HudhudCheck.isOn` (a preference's first read) is still on main in `startCheck` and `HudhudSheet.offerCheck`: the same class as
  the other first preference reads.
- Set `StrictModeWatch.FAIL_DEFAULT = true` (docs/anr-fix-lows-02dec2026.md) only after CI's next `AnrWatch` notice shows no
  app-frame violation left at L3, L4, L6 and the first preference reads; L1 and L10 (no StrictMode in the app itself) stay open.
- When the model lands, wire `EngineDeadline` at `HudhudSheet.kt:796` and add that call to `AnrLows2OffMainTest`'s first test.
- `BusinessProfile` also compresses a PNG in `saveLogo`, the stamp and the signature saves: only `saveLogo`'s caller was read
  (`BusinessSettingsActivity` wraps it in `withContext(Dispatchers.IO)`); the other callers were not checked.

Register rows: `/home/claude/work/anr-lows2-bugclass-rows.tsv` (BC-520..524, to be appended to `docs/bug-classes.tsv`).
