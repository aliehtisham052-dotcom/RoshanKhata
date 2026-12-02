# Roshan Khata: ANR audit of the Android app (2 Dec 2026, read-only, branch kmp-desktop-16)

Read-only audit by an Opus agent; no file changed, nothing built or run on a device. Labels: VERIFIED (read in the code),
INFERRED (code plus library behaviour), ASSUMPTION (a time estimate not measured). Follows `docs/anr-audit-24nov2026.md`;
items fixed there are not re-reported. `python3 scripts/check_main_thread.py` exited 0 (every runBlocking, sleep and commit()
is allow-listed). Book size used: `BigBookSeed.kt:34-40` (10,000 customers, a 5,000-line customer, 20,000 tickets; the CI big
book is 196 MB, `KhataActivity.kt:520`).

**Result: 2 critical, 3 medium, 10 low.**

## Critical

### C1. Khata microphone: whole-book scoring and a non-scrolling picker on the main thread (VERIFIED code; time ASSUMPTION)
Trigger: mic on the Khata list, an amount said, the name not matched with confidence. The ActivityResult callback
(`KhataActivity.kt:1617-1639`) runs `handleSpoken` on main: `chooseSpoken` scores every party per recogniser candidate
(`:1952-1958`); `VoiceEntry.parse(heard, allParties.map{it.name})` (`:1837`) normalises every name word (`VoiceEntry.kt:280`;
NFD + ~15 replaces, 3 regex, `VoiceQuestion.kt:340-348`); `confidentMatch` scores every party again (`:1852`);
`acrossScriptsOf` (`:1856`) runs over every party and can load the sense model (L1); `pickPartyForSpoken` sorts and ranks the
whole book (`:2019-2024`); `ChoiceSheet.show` (`:2030`) inflates one row per party into a plain LinearLayout
(`ChoiceSheet.kt:94-136`; `mark()` walks every row per tap). ASSUMPTION: 0.3-1 ms a row on a low-end phone = 3-10 s for
10,000 parties. Same class: `DuplicateCustomersActivity.kt:105-118` (groups of 400-3,000 under one number).
Fix: parse, score and rank in one `withContext(Dispatchers.Default)` reusing `searchKeys` (`KhataActivity.kt:500`); cap the
picker at the top 30-50 names plus a search box; ChoiceSheet as a RecyclerView above ~30 options.
Test: BigBook instrumented run with a main-thread watchdog (longest gap < 100 ms); Robolectric: ChoiceSheet with 10,000
options creates <= ~50 row views; source check that `handleSpoken` hops to Default.

### C2. The database lock held across whole-book file copies while main-thread code waits (VERIFIED code; time ASSUMPTION)
`KhataDatabase.get()` takes `synchronized(KhataDatabaseHolder)` whenever the book is not open (`KhataDatabaseAndroid.kt:32-34`);
`whileClosed` runs its whole swap inside it (`:151-157`). Under it: `Snapshots.restore` -> `whileClosed { swapIn }`
(`Snapshots.kt:141`), copying the live book (`:172`), `foldedCopy` copying the snapshot + WAL checkpoint + `PRAGMA quick_check`
(`:187`, `:257-271`), `readAccess`/`keepAccess` (`:181`, `:196`). Waiting on main: Home `onStart` `observeTotals`/`observeLate`
(`MainActivity.kt:822`, `:873`, Main.immediate), the Hudhud sheet setup (`HudhudSheet.kt:160`), ~25 screens with
`by lazy { KhataDatabase.get(this) }` (e.g. `KhataActivity.kt:223`). Restore shows only a toast (`SnapshotsActivity.kt:75-80`),
so Back to Home during it is possible. ASSUMPTION: 196 MB copied ~3 times + quick_check = 5-20 s.
Same class: `BookRecovery.recoverIfNeeded` inside `get()` (`KhataDatabaseAndroid.kt:48`) rebuilds a whole book
(`BookRecovery.kt:74-87` -> `Snapshots.kt:151-160`) on whichever thread asks first after a corruption (24 Nov item 5.3).
Fix: do every copy, fold and quick_check into `.restoring` before taking the lock; hold it only for close + rename
(`SnapshotSwap.swap`); a non-cancelable progress dialog during restore; warm the first `get()` on IO from Gate or Home.
Test: instrumented restore of a 50 MB+ book on IO while `get()` is called via `runOnMainSync` (< 100 ms); source check that
`swapIn`'s copies sit outside `whileClosed`.

## Medium

- **M1. Text-to-speech on main.** `HudhudVoice.withEngine` is documented "Main thread" (`HudhudVoice.kt:182-207`); every
  spoken answer calls `voice.plan()` (`HudhudSheet.kt:1062`) -> `t.voices` (`HudhudVoice.kt:453`) and `t.setVoice` every time
  (`:277`). Payment voice: listener scope Main.immediate (`PaymentListenerService.kt:27`); `t.voices` (`PaymentVoice.kt:635`),
  `t.setVoice` (`:670`), Ringtone play (`:683-687`) on main. These wait on the speech engine's process (seconds while it starts).
  Fix: a HandlerThread for all TTS calls, cache the voice list per engine start, `setVoice` only on change. Test: a fake engine
  whose voice list sleeps 2 s; watchdog gap < 100 ms.
- **M2. Poster 3D (Filament) on main.** Engine start (`Studio.kt:131-145`, EGL probe `:84-111`), model load (`Studio.kt:159-167`,
  `HeroStage.kt:85`), `engine.flushAndWait()` in destroy/detach/capture (`HeroStage.kt:442`, `:293`, `:406`);
  `PosterActivity.updateHero` destroys and rebuilds on main per design change (`PosterActivity.kt:1589-1612`); first frame
  5.3 s on the CI emulator per the comment at `HeroStage.kt:362-368`. Fix: assets on IO, `flush()` + deferred destroy, engine
  after the first frame. Test: `Poster3dOnDeviceTest` switching design 5 times at 200 ms, watchdog gap < 700 ms.
- **M3. Whole-list filter and format per keystroke on main.** `PartyDetailActivity.renderEntries` (`:3039-3075`, collector
  `:739-758`), ~0.1-0.5 s per keystroke on the 5,000-line customer; `CounterSaleActivity.showRecent` `refresh()` (`:546-566`),
  60 days of tickets, ~0.2-1 s. `BigBookPerfTest` guards only the Khata list's keystroke. Fix: precompute on Default, filter
  with debounce (as `KhataActivity.kt:1135-1147`). Test: both screens in `BigBookPerfTest` with a 50 ms budget.

## Low

1. L1. Sense model can load on, or block, main: lazy (`RoshanKhataApp.kt:53-59`), warmed 1.5 s after Home on a MIN_PRIORITY
   thread (`MainActivity.kt:240-248`, `:1177`), else loaded inside `synchronized` by the first caller (`HudhudSense.kt:134-139`);
   C1 reaches it from main via `ordinaryWord` -> `knowsWord` (`Hudhud.kt:4595-4596`, `:4619-4620`). Asset 434,933 bytes, 641,177
   unzipped (measured); `decode` boxes every value (`HudhudSense.kt:330-337`).
2. L2. Hudhud understand has no timeout (`HudhudSheet.kt:790-801`); matters once e5 lands (WS8: one executor, 1.5 s timeout,
   rules fallback).
3. L3. Logo decoded on main in onResume (`BusinessProfile.kt:643-652` from `MainActivity.kt:771`, `KhataActivity.kt:1431`).
4. L4. PNG compress/decode on main: `SettledCelebration.kt:74-95`, `PartyDetailActivity.kt:4066-4072`, `:1004-1007`, `:2057-2058`.
5. L5. QR generation on main: `BackupActivity.kt:1163` (720 px), `WarisActivity.kt:347` (900 px) via `QrImage.kt:21-43`.
6. L6. Hudhud check log IO on main under its lock (`HudhudVoiceSheet.kt:531`, `:536`, `:543` -> `HudhudCheck.kt:71-130`; tester
   feature, off by default).
7. L7. Install-referrer call on main (`InstallSource.kt:50`; first run only, splash timeout fallback).
8. L8. Server socket bind and interface listing on main (`LiveReceive.kt:66-71`; rare).
9. L9. Cheque list diff on main (`ChequeAdapter.kt:58`; small lists).
10. L10. No StrictMode in app, shared or desktop sources and no debug source set; the CI monkey's ANR count
    (`instrumented.yml`, ~line 280) is a notice only.

## Already well guarded (VERIFIED)

Main-thread guard in CI (`strings.yml:306-308`), `allowMainThreadQueries` only in `app/src/test`; PIN PBKDF2 (120,000 rounds,
`PinHash.kt:21`) checked on Default (`AccessUi.kt:72-75`), recovery code on Default (`:357`), owner PIN set on IO (`:387`),
staff PIN hashed on IO (`StaffActivity.kt:323`, `:336`), backup seal (600,000 rounds, `BackupSeal.kt:60`) on IO only; Keystore
only from IO paths and sync transactions; Firebase wake-ups with 9 s / 11 s limits (`PushWake.kt:105-191`, `:268-281`), live sync
on its own IO scope; no manifest receivers, CoroutineWorkers, expedited WarisWorker with foreground info; `Application.onCreate`
reads preferences only; Khata list ranks/sums/folds on Default; Home, Follow-up, Insights read on IO/Default; avatars on IO;
`BigBookPerfTest` budgets (first row 2 s, keystroke 50 ms, customer screen 1.5 s); Hudhud reads on IO and understands on Default,
answer rows capped at 5; ML Kit, printing, backup export/restore/Drive and poster video off main.

## Tests to add

1. A main-thread watchdog in androidTest (post every 16 ms, record the longest gap; 100 ms for actions, 700 ms for screen opens,
   on the BigBook seed) — covers C1, C2, M1-M3.
2. StrictMode in the test runner (disk, slow calls, network; fail on app frames), `EveryScreenOpensTest` under it — L3-L5, C2.
3. Source checks like `BusinessSwitchOffMainTest`: `handleSpoken` on Default; ChoiceSheet virtualized or capped; no `.compress(`
   or `decodeFile(` in Activities outside `withContext`; `swapIn`'s copies outside `whileClosed`.
4. Make monkey ANRs fail CI, or ratchet the count so it can only go down.

## Top-10 fixes, most critical first

1. C1 (also the duplicate-merge chooser). 2. C2 (+ progress dialog, first `get()` off main). 3. M1. 4. M3. 5. M2.
6. Watchdog + StrictMode test setup. 7. L1. 8. L2. 9. L3-L5. 10. L6-L10.
