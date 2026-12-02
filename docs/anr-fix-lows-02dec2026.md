# Roshan Khata: the fix of the low ANR findings L5, L7, L8, L9 and the ANR test safety net (2 Dec 2026, branch kmp-desktop-16)

Follows `docs/anr-audit-02dec2026.md` (Low list, "Tests to add") and the house pattern of `docs/anr-fix-c1-c2-02dec2026.md`
(work off the main thread, the answer shown on main, a stale answer never shown, bound to the screen's life). **The
Android, Robolectric and instrumented code here was not compiled**: there is no Android Gradle build in this environment,
so CI is the first compile. The two plain-JVM source-check classes were compiled and run here with Gradle's own Kotlin
compiler (lesson 93; `/home/claude/work/anr-lows/run.sh`): **OK (11 tests)**. Behaviour for the owner is the same: the same
dialogs, the same words, the same order; only the thread that does the heavy part moved.

## L5. QR pictures drawn on the main thread

- **Found:** `WarisActivity.showCode` (owner's and heir's codes, 900 px) and `BackupActivity.showReceive` (the "take a
  shop's book" window, 720 px) called `QrImage.of` while building the dialog. The heir's code (`showHeirCode`) also opened
  the book on main (`WarisAndroid.heir` -> `KhataDatabase.get`, which waits while a restore holds the book, C2's class).
  The other two callers (customer QR in PartyDetailActivity, the Waris card share) were already on IO.
- **Root cause:** `QrImage.of` reads like a cheap getter; it is zxing's encode plus a pixel loop setting 518,400-810,000
  pixels one by one (tens to hundreds of ms on a low-end phone), called inline where the dialog was built.
- **Fix:** `ui/QrImage.kt:30` `suspend fun make(payload, size)` = `withContext(Dispatchers.Default) { of(...) }`; `of` is
  `@WorkerThread` (`:33`). Waris: `showCode` (`:348`) cancels the previous `codeJob` (`:67`), draws through `make`, and
  shows the dialog (`showCodeDialog`, `:358`, the old body unchanged but for the bitmap) only while the screen is there;
  `showHeirCode` (`:507`) reads the heir's code on IO. Backup: see L8 (same window).
- **Stale-safe:** a newer code cancels the older job, so a slower older picture is never shown over it; `lifecycleScope`
  ends with the screen; `isFinishing || isDestroyed` is checked before any dialog.

## L8. Interface listing and server socket bind on the main thread

- **Found:** `BackupActivity.showReceive` -> `LiveReceive.open` (`data/LiveReceive.kt:72`): `NetworkInterface
  .getNetworkInterfaces()` (`lanAddresses`, `:51`) and `ServerSocket().bind(...)` on main.
- **Root cause:** `open` returns the QR text synchronously, so the screen called it inline; nothing said it blocks.
- **Fix:** `showReceive` (`BackupActivity.kt:1142`) runs `receive.open` in `withContext(Dispatchers.IO)` (`:1155`), then
  `QrImage.make(it, 720)` (`:1163`), then builds the same dialog with the same buttons and the same 15-minute expiry.
  `open` and `lanAddresses` are `@WorkerThread`. Three cases the move created are handled: a second tap while the code is
  being made opens nothing more (`receiveOpening`, `:1206`); the screen going while it is made closes the port
  (`CancellationException` -> `receive.close()`, and `isFinishing || isDestroyed` -> `close()`); no WiFi says
  `live_receive_no_wifi` as before. `LiveRunner.deviceName()` still reads on main (Build fields only).

## L7. Install-referrer call on the main thread

- **Found:** `InstallSource.checkOnce` (`data/InstallSource.kt`), first run only, from GateActivity under the splash.
- **Root cause:** `onInstallReferrerSetupFinished` is called by the library on the main thread (its service connection);
  `client.installReferrer` is a blocking binder call into Play's process. The two-second fallback is a main-thread
  `postDelayed`, so it could not fire while main was blocked: the "timeout" did not protect what it was meant to.
- **Fix:** the referrer read, the preference write and `endConnection` run on a daemon thread "install-referrer" (`:55`);
  then `main.post { finish() }` — after the flag is in the preferences, so the route reads it as before. The fallback
  (`:47`) is unchanged and now always able to fire; `then()` still runs once, on main.

## L9. Cheque list diff on the main thread

- **Found:** `ChequeAdapter.show` ran `DiffUtil.calculateDiff` on main at every change (small lists today; O(N+D²)).
- **Root cause:** a plain RecyclerView.Adapter with a hand-written synchronous diff (it needs the stamp's hold), not a
  ListAdapter, so it never had AsyncListDiffer's background diff. ListAdapter was not used: its own list swap would bypass
  the hold and the "first list / day turned -> full rebind" rule.
- **Fix:** `show` (`ui/ChequeAdapter.kt:56`) numbers each list (`shown`, `:40`); the first list, a turned day or no
  RecyclerView still rebinds at once, as before; otherwise the diff runs on one daemon thread (`DIFFS`, `:297`;
  `DIFFS.execute`, `:66`) and comes back through `main.post` to `landed` (`:78`), which drops it unless it is the newest,
  and — if a stamp began meanwhile — parks the list in `waiting` (unless a newer one already waits). `items` changes in
  the same main-thread step as `dispatchUpdatesTo`, so the RecyclerView and the adapter never disagree.
- **Unchanged:** `submit`, `hold`, `stamp`, `releaseNow`, `endHold` are character for character as before (a test holds
  them); the stamp still lands on the row the owner tapped; a settled cheque still glides below the pending ones.

## The ANR test safety net

- **(a) `MainThreadWatchdog`** (`app/src/androidTest/.../MainThreadWatchdog.kt`): a beat posted on main every 16 ms; the
  longest gap between beats (plus a gap still open at stop); a sampler thread keeps the main thread's stack at the worst
  moment past 100 ms; `Result.assertGapUnder(budget, what)` fails with the app's frames; `during { }` for one block. Usable
  by any ActivityScenario test (not inside Espresso/Compose idling — a beat always due within 16 ms). Its own test:
  `MainThreadWatchdogTest` (a 400 ms hold measured and its stack kept; a 250 ms hold fails a 100 ms budget; idle beats;
  starting on main refused).
- **(b) `StrictModeWatch`** (`.../StrictModeWatch.kt`): ThreadPolicy on main with `detectDiskReads/DiskWrites/Network/
  CustomSlowCalls` and a `penaltyListener` (API 28+; CI's emulator is 30); only violations with an app frame count
  (`com.innovation313.`, the androidTest classes left out); the old policy is put back. Applied to **every case of
  `EveryScreenOpensTest`** together with the watchdog; each case logs one `AnrWatch` line (count, kinds, first app frame,
  longest main-thread gap). **REPORT mode** (`FAIL_DEFAULT = false`; `-e strictFail true` makes it fail) because failing
  outright would turn CI red on known lows: L3 (logo decoded in Home's/Khata's onResume), L4 (PNG decode on the customer
  screen, SettledCelebration), L6 (Hudhud check log), and preference files read the first time on main across the
  screens (INFERRED from the code; CI's first count will say which). Its own test: `StrictModeWatchTest` (BillPhoto.load
  on main is seen with its line; a test-only read is not counted; policy put back; fail mode fails; frame filter).
- **(c) The monkey's ANR ratchet** (`scripts/anr_guards.py`, `scripts/anr_ratchet.txt`, one new step in
  `instrumented.yml`, "ANR ratchet (monkey) and StrictMode report", `if: always()`): `device-check.sh` counted every
  `NOT RESPONDING` line as a notice. Five green runs read on 2 Dec 2026 (46815598969, 46797204504, 46686455142,
  46675336357, 46648686094): 1-2 reports each, **all System UI or the launcher, none the app's**. So the ratchet counts the
  reports naming `com.innovation313.` and fails above `ours=0`; the system's own are counted and annotated, never failed
  on; below the number it says to lower it. The step runs the script's self-test first (18 checks). The same step sums
  the `AnrWatch` lines from the per-test logcat files under `androidTest-results` into two notices (StrictMode by kind and
  first frame; the six longest main-thread silences by screen) — put in this step because only this step of the workflow
  could be edited; it never fails.

## Tests and numbers

- `app/src/test/.../AnrLowsOffMainTest.kt` (7, source checks): every `QrImage.of(` in the app outside QrImage.kt is inside
  `withContext(IO/Default)`; `make` on Default; Waris cancels the older code, checks the screen, reads the heir's code on
  IO; `receive.open` on IO, the port closed on cancel and on a gone screen, one window at a time, no other LiveReceive
  opened on main; the referrer, its preference write and `endConnection` inside the thread, the fallback before
  `startConnection`, the flag written before `finish` is posted; one `calculateDiff`, inside `DIFFS.execute`, one
  `dispatchUpdatesTo`, only in `landed`, with the stale and hold rules; the five hold/stamp functions verbatim.
- `app/src/test/.../AnrSafetyNetTest.kt` (4): ratchet `ours` within `CEILING = 0`; the workflow step (always, self-test
  first, the monkey's file, no `|| true`); EveryScreenOpensTest under both watches, the four detections, report mode,
  the shared tag `AnrWatch`; the watchdog's 16 ms beat and longest-gap rule.
- `app/src/test/.../ui/ChequeAdapterDiffTest.kt` (Robolectric, 3; CI only): the newest list wins over an older late diff;
  a diff landing during a hold waits and comes after `releaseNow`; the newest list that came during a hold is shown after
  `stamp`.
- `MainThreadWatchdogTest` (4), `StrictModeWatchTest` (4): on the emulator (CI only).
- Run here: AnrLowsOffMainTest + AnrSafetyNetTest **OK (11 tests)**; `anr_guards.py --self-test` OK.
- **18 planted bugs, all killed** (`/home/claude/work/anr-lows/mutate.py`): Waris QR on main; older code not cancelled;
  `receive.open` on main; port left open on cancel; `make` on Main; referrer on main; splash fallback dropped; cheque diff
  on main; stale diff shown; rows moved under a stamp; hold no longer capped; ratchet raised to 1; ratchet step `|| true`;
  screens not under StrictMode; network not detected; watchdog keeping the last gap not the longest; ratchet counting the
  system's ANRs as ours; ratchet passing one above.

## Limits

- Nothing Android was compiled here. `LiveReceive.close()` (socket close + a cache file delete) still runs on main from
  the dialog's buttons (small; reordering it could race a new window's file). `GateActivity` still reads preferences on
  main (the router's own job). StrictMode counts are per distinct (kind, first app frame) per case, not per occurrence.
- The ratchet holds the monkey's 4,000 events with one seed; an ANR the monkey never reaches is not held. ANRs in the
  instrumented phase (Android's dropbox) are not counted by the ratchet.
- The StrictMode/gap notices depend on AGP's per-test logcat files under `androidTest-results`; if CI does not keep them
  the notice says "no AnrWatch lines found" (then add the `AnrWatch:I` tag to `device-check.sh`'s logcat filter).

## What CI must prove

1. The app, unit tests and instrumented tests compile (all Android edits here are uncompiled).
2. `AnrLowsOffMainTest` (7), `AnrSafetyNetTest` (4), `ChequeAdapterDiffTest` (3) pass in build.yml's unit tests.
3. On the emulator: `MainThreadWatchdogTest` (4) and `StrictModeWatchTest` (4) pass; `EveryScreenOpensTest` still passes
   every case (603 run before) within the 80-minute limit (adds ~0.2 s a case); the new step prints "ANR ratchet" with
   `ours` 0 and the system count, and the two report-mode notices with real `AnrWatch` counts.
4. On the owner's phone (not provable by CI): the Waris codes, the take-a-shop's-book window, the first-run splash, and a
   cheque's stamp look and behave as before.

## Which lows remain, and why

- **L1** sense model loading on/under main: `Hudhud.kt`, `HudhudSense`, `MainActivity.kt` are locked by other agents
  (Hudhud engine work); C1 already reaches it only off main.
- **L2** Hudhud understand has no timeout: `HudhudSheet.kt` locked; matters once e5 lands (WS8 plan: one executor, 1.5 s
  timeout, rules fallback).
- **L3** logo decoded on main in onResume: `BusinessProfile.kt`, `MainActivity.kt`, `KhataActivity.kt` locked.
- **L4** PNG compress/decode on main: `PartyDetailActivity.kt` locked (three of four sites); `SettledCelebration.kt` is
  free and could be done next on its own.
- **L6** Hudhud check log IO under its lock: `HudhudVoiceSheet.kt`, `HudhudCheck.kt` locked (tester feature, off by default).
- **L10** partly closed: the monkey count is now a ratchet and every screen runs under StrictMode in tests (report mode).
  Still open: no StrictMode in the app itself (no debug source set to put it in), and the test StrictMode reports instead
  of failing until L3, L4, L6 and the first preference reads are off main; then set `FAIL_DEFAULT = true`.

Register rows: `/home/claude/work/anr-lows-bugclass-rows.tsv` (BC-496..6, to be numbered when added).
