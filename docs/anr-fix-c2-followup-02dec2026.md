# Roshan Khata: the C2 follow-up, the book's first open kept off the main thread (2 Dec 2026, branch kmp-desktop-16)

Follows `docs/anr-fix-c1-c2-02dec2026.md` (C2, "Honest limits") and `docs/anr-audit-02dec2026.md` (C2: "+ progress dialog,
first `get()` off main"). Android only. **Nothing here was compiled with the Android build**: there is no Android SDK in
this environment. `KhataDatabaseAndroid.kt` was type-checked and run against small stubs of Android and Room (below);
`MainActivity.kt`, `RoshanKhataApp.kt` and the androidTest file compile first on CI.

## What was found

C2 left two limits: (1) the system Home/Recents buttons work during a daily-copy restore, and a `KhataDatabase.get()` on
the main thread then waits on the book's lock for the whole swap; (2) `rebuildMissingBook` folds a whole daily copy inside
`get()`, on whichever thread asks first.

Every caller of `get()` was read (106 calls in 62 files). Room never opens the file on the main thread (every query runs
on IO, `allowMainThreadQueries` only in tests), so the first-open work that can block the main thread is only what `get()`
itself does when the book is not open: wait on `synchronized(KhataDatabaseHolder)` (held by `whileClosed` for a whole
swap) and, inside it, `BookRecovery.recoverIfNeeded` -> `Snapshots.rebuildMissingBook`. On the main thread:

- **Home** (`MainActivity`): `observeTotals` and `observeLate`, started from `onStart`, called `get()` inside
  `lifecycleScope.launch` (Main.immediate), so on the main thread. Its other four calls were already in
  `withContext(Dispatchers.IO)`. `PaymentVoice.openTicket` (from `onCreate`) and `WarisAsk.onHome` read the book on IO.
- **About 40 screens** call `get()` on the main thread when built: `by lazy { KhataDatabase.get(this) }` used in
  `onCreate` (Backup, Bills, Cashbook, Counter, Duplicates, Expiring, Insights, InvoiceEditor, Invoices, LedgerReport,
  Plans, ProductCustomers, RateList, RegisterReport, Report, Schemes, Seasons, SupplierRates, Zakat, Alerts, CashFlow,
  Cheques, FollowUp, ImportContacts, InspectorReport, Khata, PartyDetail, Products, RecycleBin, SalesReport, Staff),
  `val dao = KhataDatabase.get(this)` in `onCreate` (DayBook, EntryDetail, Lapsed, Shift, Aging, Audit, Orders), Counter's
  `viewerCopy`, LiveDevices' `sql()`, EntryDetail's click handlers.
- **Sheets and gates**: `HudhudSheet.open` (`:160`, Home's bar), `ShopSheet` (`:210`, a tap), `AccessUi.dao` (from
  `BaseActivity`: `gateScreen` in `onPostCreate`, `lockGate` in `onResume`, only on a counter phone with nobody signed in
  or a gated screen; `may`/`allowed` from taps).
- **Not on the main thread** (checked): workers, LiveRunner, PushWake, PaymentVoice and the payment listener (IO),
  HomeAlerts, Backup, BookSeals, CustomerLinkSync, ViewerSync, Snapshots' own. `BackgroundWatcher`'s start/stop (Home
  button) only enqueues work and starts or stops LiveRunner: no `get()` on the main thread.

How each is reached while the book is busy:

- **During a restore**: the steps dialog cannot be dismissed and `SnapshotsActivity` itself never calls `get()`; the system
  Home button and the launcher or Recents bring back the same task with SnapshotsActivity on top. A new screen comes only
  through `GateActivity` (a notice, the launcher on a new task) -> LockActivity -> **Home**, which then read the book on the
  main thread (onStart) and forwarded a notice's screen at once.
- **A rebuild at the next start**: Gate -> **Home**, whose onStart `get()` ran the rebuild on the main thread.
- **A rebuild mid-session**: the corruption callback only let the book go; the next `get()` anywhere (often a screen on the
  main thread, or LiveRunner within 4 s) rebuilt it.

## Root cause

`get()` is synchronous with a quick path (the book open: no lock) and a slow path (the book closed: the lock, and maybe a
rebuild) that only shows while the book is closed. The main-thread callers were written for the quick path, and nothing
told a screen that the book was busy or opened it beforehand off the main thread. The lock itself is right: C2 kept the
whole swap under it for data safety (two reviews), so the fix keeps the main thread from being the one that waits, not a
shorter lock.

## The fix (the smallest safe part; the lock, the swap and the rebuild are unchanged)

`app/src/main/java/com/innovation313/roshankhata/data/KhataDatabaseAndroid.kt`:

- `KhataDatabaseHolder.slow` (AtomicInteger): incremented inside the lock around `whileClosed`'s `swap()` (decremented in
  `finally`, still inside the lock) and around `get()`'s `SnapshotSwap.recover` + `BookRecovery.recoverIfNeeded` when the
  book's file is missing (a possible rebuild). Bookkeeping only: no file decision reads it.
- `openNow(context)`: the open book of the active shop or null; never waits, opens or builds.
- `mayWait(context)`: false when the book is open; else true while slow work runs or the file is missing.
- `opened(context)` (suspend): `openNow` or `withContext(Dispatchers.IO) { get(context) }`. The same book `get()` gives,
  built only after the swap or rebuild is done (the lock order is unchanged), never another file, never an empty one.
- `openInBackground(context)`: `get()` on `AppScope.launch(Dispatchers.IO)`. Called by the corruption callback
  (`onMovedAside`), after it lets the book go: the rebuild starts at once on IO instead of in the next caller.
- `prepareInBackground(context)`: on IO, `get()` when the active book's file is missing (a book set aside and not rebuilt,
  a new shop's). Called from `RoshanKhataApp.onCreate`; the file is looked at on IO, nothing is read or opened on main.
- `lastRebuildOnMain()`: whether the last rebuild inside `get()` ran on the main thread (for the on-device test).

`MainActivity.kt` (Home):

- `observeTotals` / `observeLate` take the book with `KhataDatabase.opened(this@MainActivity)`. Every `get()` left in Home
  is inside `withContext(Dispatchers.IO)`.
- `onCreate` asks `mayWait` once (`bookWait`). When true: `holdTapsUntilTheBookOpens()` puts a clear sheet over Home that
  takes every tap (a spinner after 300 ms, TalkBack held off the page beneath), removed in `finally` once `opened()`
  returns or fails; then the rebuild's notice (`tellIfBookWasRebuilt`) is said if Home is resumed (it used to be found by
  onResume because onStart's main-thread `get()` had rebuilt first). A notice's screen (OPENABLE) is opened only after
  `opened()`; with the book open it opens at once, as before.
- When the book is open (the normal case, every screen after the first) nothing changes: `mayWait` is false, no sheet,
  `opened()` returns at once.

`RoshanKhataApp.kt`: one line, `KhataDatabase.prepareInBackground(app)`.

Not changed: `Snapshots.kt`, `SnapshotSwap.kt`, `SnapshotsActivity.kt`, the lock, the swap order, `rebuildMissingBook`,
`BookRecovery.kt`, any screen other than Home.

Data: no row, file, schema or backup format changes. What the owner sees is the same book: Home shows the restored or
rebuilt book once it is open (the on-device tests compare its words with the book's own figure).

## Tests

- `app/src/test/java/com/innovation313/roshankhata/data/BookFirstOpenOffMainTest.kt` (source check, 10 tests):
  `opened` is `openNow` else `get` inside the IO hop only; `openNow`/`mayWait` hold no lock, build or launch, and an open
  book never waits; `get` counts a rebuild as slow work, recovers and rebuilds under the lock before `Room.databaseBuilder`,
  records the thread; `whileClosed` keeps `swap()` inside `synchronized(KhataDatabaseHolder)` (brace scan), counted, the
  count given back in `finally` inside the lock, `Access.signOut()` after; the corruption callback starts
  `openInBackground` after letting go, which runs `get` inside `AppScope.launch(Dispatchers.IO)`; the app calls
  `prepareInBackground`, whose file check is inside the IO launch; **every `KhataDatabase.get(` in Home is inside a
  `withContext(...Dispatchers.IO)` block** (brace scan over code with strings and comments blanked) and both collectors use
  `opened`; `bookWait` is asked and the sheet put on before any notice's screen, the forward awaits `opened`, the sheet is
  removed in `finally`, accessibility restored, the notice said after. **Run here: OK (10 tests)**
  (`/home/claude/work/c2f-jvm/run.sh`, Gradle's own Kotlin compiler, lesson 93).
- `/home/claude/work/c2f-jvm/behaviour/` (run here only; not in the repository, it stubs Android and Room): the REAL
  `KhataDatabaseAndroid.kt` (only `liveMarkOf` cut) with a thread marked as main and a 16 ms heartbeat. 8 tests, OK: while
  a swap holds the book, `opened()` launched on "main" keeps the heartbeat under 200 ms and returns the book built after
  the swap; the control, `get()` on "main" during the same swap, is stuck > 500 ms; a missing book is counted and rebuilt
  once, not on main, and `lastRebuildOnMain()` is false; a rebuild by `get()` on main is recorded as true; a swap that
  throws gives its count back; an open book never waits; `openInBackground` alone rebuilds it off main.
- `app/src/androidTest/java/com/innovation313/roshankhata/BookFirstOpenOnDeviceTest.kt` (2 tests, CI only), with
  `MainThreadWatchdog`:
  `homeOpenedDuringARestoreKeepsTheMainThreadFreeAndShowsTheRestoredBook` — a party with 1,000 given, a copy kept, 500 more
  given after it; `Snapshots.restore` held inside its KEPT step (under the lock); `mayWait` true and the book's name never
  empty; Home launched and held 1.5 s: it wears its no-tap sheet; released: Ok; Home's net balance equals the restored
  book's own figure and differs from the book before the restore, the sheet is gone, the party's balance is 1,000;
  longest main-thread gap < 700 ms.
  `aMissingBookIsRebuiltOffTheMainThreadAndHomeShowsIt` — a party with 700 given, a copy kept, the book set aside with
  `BookRecovery.keepAside` under `whileClosed`; Home launched: gap < 700 ms, `lastRebuildOnMain()` false, Home shows the
  rebuilt book's figure, the book is back under its name, BookRecovery's notice names the copy (so Room never made an empty
  book there first), the party's balance is 700, quick_check ok; a failed run puts the set-aside file back.

### Planted bugs (all caught)

Source check, `/home/claude/work/c2f-jvm/mutate.py` (on a scratch copy; the repository is never written): **14 of 14
caught** — Home's totals back to `get()`; `opened` without the IO hop; a rebuild not counted; the swap moved out of the
lock; the swap's count not given back on a throw; the callback not starting the rebuild; `openInBackground` on Main; the
app not preparing a missing book; the file looked at on main; `mayWait` ignoring a swap; a notice's screen opened before
the book; the sheet never removed; Home never holding taps; the rebuild's notice not said.

Behaviour, `/home/claude/work/c2f-jvm/behaviour/mutate_behaviour.py`: **6 of 6 caught** — `opened` without the IO hop;
the swap not counted; the count not given back on a throw; the rebuild's thread not recorded; `openNow` ignoring the
shop's file; `openInBackground` doing nothing (first missed, then caught after a test of it alone was added).

## Gates run here

- `/home/claude/work/c2-jvm/checks.sh` (the strings.yml checks): passed 38, failed 0 (`check_main_thread.py` included).
- `python3 /home/claude/work/gate/kt_shape.py` on every changed or added `.kt`: OK.
- C2's own JVM tests (`/home/claude/work/c2-jvm/run.sh`: SnapshotSwapTest + SnapshotRestoreLockTest): OK (22 tests).
- The register rows (`/home/claude/work/c2f-bugclass-rows.tsv`, BC-504 to BC-507) pass `check_bug_classes.py`'s rules (0 failures; BC-507 the one OPEN FAULT).

## Honest limits

- **Only Home awaits.** The ~40 screens above still call `get()` on the main thread. They reach the slow path only when the
  book is closed and busy, and the ways in while it is busy go through Home (shielded) — except:
  - a screen Android rebuilds by itself after the process was killed (the back stack restored without Gate or Home) while
    a rebuild is pending: its `get()` waits on main for the rebuild `prepareInBackground` started (or does it);
  - a rebuild mid-session (the corruption callback): it now starts at once on IO, but a screen opened from another screen
    during those seconds waits for it;
  - a counter phone whose session expires during a restore: BaseActivity's `AccessUi.lockGate`/`gateScreen` call
    `AccessUi.dao` -> `get()` on main (AccessUi is outside this task's files).
  A full fix would give every screen an awaited book (a base-class gate before `onCreate` reads it, or a lazily opened
  instance whose open helper waits off main); both touch ~40 screens or the reviewed lock and were judged too large here.
- `mayWait` treats a missing file as slow (also a new shop's book): Home then shows its sheet for the few milliseconds the
  open takes. A restore whose swap starts in the instant after Home asked `mayWait` is not covered (only the owner starts a
  restore, from its own screen).
- **Found, not fixed (BC-507, OPEN FAULT, inferred, not reproduced):** BookRecovery's callback moves the damaged file
  aside under an open Room pool and does not close it (screens hold it). A new pool connection of that stale instance
  opens the book's path by name: before the rebuild it can create an empty book there, which `recoverIfNeeded` then takes
  as the book (the mark dropped, no notice); and when the stale pool's last connection closes (finalizer), SQLite deletes
  `<book>-wal`/`-shm` by name, by then the rebuilt book's log. Starting the rebuild at once narrows the first window; it
  does not change the second. Proposed: in `recoverIfNeeded`, a book file with `user_version` 0 while a rebuild is pending
  is moved aside (never deleted) and the rebuild goes on; and the stale instance kept and closed only after the rebuilt
  book's log is checkpointed, or the app restarted after a set-aside (the computer's BookHealth does the check before any
  open). Needs `BookRecovery.kt`, outside this task.

## Windows

Not the same flaw: the computer opens the book with `BookHealth.open` on `Dispatchers.IO` behind its opening window
(`Main.kt:246-270`), and its daily-copy restore is `BackupCodec.restoreLedger` on IO through the DAO, not a file swap under
a process-wide lock the window's thread waits on. Nothing changed there.

## What CI must prove

1. `app` compiles (first compile of `KhataDatabaseAndroid.kt`'s new functions with the real Room/AppScope, `MainActivity`'s
   sheet and forward, `RoshanKhataApp`'s import) and the androidTest file compiles.
2. `BookFirstOpenOffMainTest` (10) passes; `SnapshotRestoreLockTest` (13) and `SnapshotSwapTest` (9) still pass.
3. `BookFirstOpenOnDeviceTest` (2) passes on the emulator: read the gap figures in its output (budget 700 ms) and that
   `lastRebuildOnMain` is false. If the restore test's gap fails, the watchdog names the line the main thread was stuck on.
4. `SnapshotsOnDeviceTest` (7), `BookCorruptionOnDeviceTest`, `EveryScreenOpensTest`, `ScreenProofPhoneTest` (Home's
   pictures: no sheet or spinner in them) and `BigBookPerfTest` unchanged.
5. Not provable by CI, for the owner's phone: Home opened from a notice while a daily-copy restore runs on a big book (Home
   with its spinner, then the restored figures).

## The data-safety review (2 Dec 2026, a second agent, as an adversary)

Every path by which the off-main first open could hurt the book was read in the code. Verdict: no production defect in
the change; four test gaps closed (below); one older fault widened a little and recorded (BC-507 (c)).

- **(a) An empty book over a real one:** no new path. The rebuild and SnapshotSwap.recover still run inside get(), under
  the lock, before `Room.databaseBuilder`; `prepareInBackground`/`openInBackground` only build the instance (Room opens
  the file on its first query), so no file is made at the app's start. Older: BC-507 (a).
- **(b) A double open or a race with a restore:** none. Every new caller goes through get(); `whileClosed` nulls the
  holder before the counted swap, so `openNow` never hands out the closed book; `rebuildMissingBook` takes no
  `restoreLock` (no lock-order inversion with `Snapshots.restore`: restoreLock then the book's lock, never the reverse).
- **(c) A null or closed book on screen:** Home's sheet goes in `finally`; a book that will not open is said by
  offerRecovery as before. Older: the corruption callback nulls the holder while screens keep the stale instance (BC-507).
- **(d) A write in the first second lost:** none added; the background opens never close an open book (now tested).
- **(e) Shops and live sync:** `openNow` checks the active shop's file; onOpen's units and live-sync letter unchanged (now
  tested). `openNow` reads instance and file without the lock, the same as get()'s quick path (no new race).
- **(f) App lock and first run:** no new path; the sheet goes on after `setContentView` (now tested). Honest limit kept:
  BaseActivity's counter-phone gate still calls get() on main.
- **(g) A new deadlock or ANR:** none found. `opened()` suspends; `mayWait` takes no lock (one file stat on main);
  `openInBackground` from the corruption callback only launches.
- **Low, not fixed:** a notice's screen waiting on `opened()` is lost if Home is recreated (turned) before the book opens
  (`savedInstanceState != null` on the new Home); the owner opens it from the bell.

Tests added: `the background opens only build the book and never close an open book or open its file`, `the book's open
callback still reads the live-sync letter and the units as it opens`, and in Home's test the sheet after
`setContentView`, one `removeView(sheet)` only and the page held off TalkBack; the behaviour harness: background opens
leave an open book open. Planted bugs: `/home/claude/work/c2f-jvm/mutate_review.py`, **14 of 14 caught** (5 were missed
before the tests above); `mutate.py` 14 of 14 and `mutate_behaviour.py` 6 of 6 still caught.
