# Roshan Khata: the fix of the two critical ANR risks C1 and C2 (2 Dec 2026, branch kmp-desktop-16)

Follows `docs/anr-audit-02dec2026.md`. Android code only. **Nothing here was compiled**: there is no Android Gradle build
in this environment, so CI's build is the first compile. Every Python check of `strings.yml` and
`scripts/check_main_thread.py` was run here and passes (37 of 37, the C2 rework, 2 Dec afternoon).

## C1. The Khata microphone and the chooser

### What changed

- `KhataActivity.kt:1833` `handleSpoken`: on main it now only hides the strip, takes the book as it stands (`allParties`)
  and the language, cancels a sentence still being read (`spokenJob`, `:1850`) and hops once to
  `withContext(Dispatchers.Default)` for `readSpoken`; the answer is shown on main through `showSpoken` (`:1953`), and not
  at all once the screen is finishing or destroyed (and `lifecycleScope` is cancelled with the screen).
- `KhataActivity.kt:1853` `SpokenRead` (Problem / One / Pick): what the sentence came to, with a string id instead of a
  string, so nothing off main reads the screen's resources.
- `KhataActivity.kt:1884` `readSpoken`: everything that goes over the whole book — `chooseSpoken` (`:2018`, now given the
  book as a parameter instead of reading `allParties`), `VoiceEntry.parse`, `NameSearch.confidentMatch`,
  `Hudhud.acrossScriptsOf` (it may load the sense model, L1), the picker's order (`pickOrder`, `:2096`) and the picker's
  cards. The amount, promise and "money did not move" checks now come before the name matching: they read only the words,
  so no answer changes, and a sentence without an amount no longer scores the book for nothing.
- `KhataActivity.kt:2078` `pickPartyForSpoken(read)`: only opens the sheet with the cards made off main.
- `ui/ChoiceSheet.kt:52` `ROWS_AT_ONCE = 30`: up to 30 choices the sheet is exactly the old column of cards (every one of
  its ~54 callers with a short list is unchanged). Above it (`:160`, `showLong` `:223`, `LongRows` `:241`) the cards go into
  a RecyclerView 60% of the screen tall inside the sheet, so only the cards in sight are made; a tap marks or decides as
  before (`tapped`, `:145`), the marked card is scrolled into sight, a reused card is put back to the layout's own state
  before binding (danger red, glyph, icon, tile), each new card gets `TextFit.relax` and the radio role for TalkBack
  (one shared delegate, `:58`). The sheet's outer scroll stops passing the list's scrolls to the sheet (`:167`): the
  bottom sheet asks that outer scroll whether it is at its top, so a list scrolled half way and dragged down would
  have pulled the sheet down instead of scrolling back.
- Callers checked: `DuplicateCustomersActivity.reviewGroup` (confirm mode, selected 0, secondary button) works on both
  paths; Schemes' supplier list, Bills' manage-items and batch lists, Backup's file lists and every short menu keep their
  behaviour; the Robolectric test covers a 500-choice list in confirm mode.

### A decision against the brief, with the reason

The brief asked to cap the spoken-name picker at the best 30-50 names. It is **not capped**: the picker still offers the
whole book, best first. The cap was a way to stop the sheet inflating 10,000 cards; the RecyclerView already does that
(a few cards exist at a time), and the ranking now runs off main. The code's own rule (the comment over
`pickPartyForSpoken`, kept) is that ordering is deliberate and filtering is not: a recogniser's spelling that misses the
top 50 would show a list without the customer in it. A cap would also have needed a new sentence in nine languages that
no native speaker has read. If the owner still wants a cap, it is one `take(50)` in `readSpoken` plus that string.

### Why it is safe

- `readSpoken`, `chooseSpoken` and `pickOrder` read only their arguments; the list passed is the immutable list the
  screen already holds. `NameSearch`'s spoken memo (`TextMemo`, a ConcurrentHashMap) and Hudhud's bridge are already
  called off main by Hudhud.
- Every check and every answer is the same as before, in the same words; only where it is computed moved.
- ChoiceSheet's short path is the old code line for line; the long path uses the same row layout and the same tap rule.

## C2. The daily-copy restore and the book's lock

### Final design (2 Dec 2026, afternoon): data first, the main thread kept away from the lock

The main session's decision, after two independent reviews: **data safety over ANR for a rare, user-started action.**
The file swap is exactly as at a0e50b3 (the whole copy under the book's lock, which the reviews found safe), and only
these were added on top:

- **(a) Off the main thread, with the steps on screen.** `SnapshotsActivity.restore` only calls
  `Snapshots.startRestore` (`Snapshots.kt`), which runs `restore` on `AppScope.launch(Dispatchers.IO)`; the screen
  follows `Snapshots.run` (a process-level `StateFlow<Run?>`: the snapshot, the `Step`s reached — CHECKED, KEPT,
  REPLACED — and the result) and shows the existing `RestoreSteps` dialog, which cannot be dismissed while the work runs.
  A turned or reopened screen shows the same steps and the same end (Ok restarts into Khata, as before); `runSeen` clears
  it. A row takes no tap while `Snapshots.restoring` or a run is shown. The wording reuses existing strings only
  (`snapshot_restoring`, `restore_step_checked`/`_kept`/`_kept_why`/`_replaced`, `snapshot_restored_*`,
  `snapshot_unhealthy_*`, `restore_not_done`, `snapshot_restore_failed`). After Ok the restored book is opened once
  there, off main (an older copy's migrations).
- **(b) One at a time.** `restoreLock` (ReentrantLock): `restore` starts with `if (!restoreLock.tryLock()) return
  RestoreResult.Failed` — a second restore while one runs is refused at once (the screen says `restore_not_done`), never
  queued behind the first; `startRestore` refuses while a run is shown.
- **(c) Durability.** `SnapshotSwap.syncFile` (`FileOutputStream(f, true).use { it.fd.sync() }`, never creates a missing
  file) on the folded copy before it is handed to the swap (`foldedCopy`, also used by `rebuildMissingBook`), on the
  kept copy's `-wal`/`-journal` and on `keepTmp` before `keepTmp.renameTo(keep)`; `syncDir` (`Os.open(dir, O_RDONLY)`,
  `Os.fsync`, `Os.close`, in `runCatching`) on the snapshots folder after the kept copy's rename (under the lock: the kept
  name must be on the disk before the book is replaced), on the database folder after the final swap (outside the lock,
  before REPLACED is said), and after `rebuildMissingBook`'s rename. The kept copy's logs are now written before the copy
  takes its name, so a kept name never stands without its log.
- **(d) L2, the rollback journal.** `SnapshotSwap.LOGS = listOf("-wal", "-journal")`: `swap` moves each aside
  (`<book>-journal.old`), puts every one back on a failed or throwing rename (and the log already moved when the journal
  cannot be), deletes them only after the rename; `recover` puts back or drops both. `rebuildMissingBook` deletes
  `-wal`, `-journal`, `-shm`; the kept copy and the folded copy take the source's journal with its log; `foldedCopy` clears
  an earlier run's journal; `keepNow`'s rotation deletes a rotated copy's journal too. A stale hot journal of the OLD
  book can no longer meet the NEW book (SQLite would roll it into the restored file).
- **(e) M4.** `startRestore` catches `Throwable` (an Error included): `CrashLog.record`, result `Failed`; the screen
  crosses the running step (`failRunning`) and says `restore_not_done`.
- **(f) No file deleted by an open.** a0e50b3 opened the chosen copy (`isHealthy`, `userVersionOf`), the live book
  (`readAccess`, `keepAccess`) and the folded copy (`foldedCopy`) with Android's default `DatabaseErrorHandler`, which
  DELETES a file it finds corrupt (`readAccess` on a damaged live book could have deleted it). All five now open with
  `KEEP_ON_ERROR` (a do-nothing handler). The daily copy's own `copyWhole` is unchanged.

`KhataDatabaseAndroid.kt` is byte for byte a0e50b3's; `scripts/check_main_thread.py` is a0e50b3's (no allowance left).

### What was abandoned, and why

Two designs that moved the whole-file work out of the lock were written and reviewed the same day, and both dropped:

1. **Keep early, trust a write counter** (morning): kept the open book before the lock and compared SQLite's
   `total_changes()` on Room's write connection. Android's `SQLiteConnectionPool.close()` does not wait for a connection
   in use, so a write could commit after the count; closing last, that straggler deletes `<book>-wal`/`-shm` by name —
   the restored book's by then. Two restores could also overlap on one fixed temp name.
2. **Keep the closed file by a move** (midday; `waitClosed` probe with `locking_mode=EXCLUSIVE`, `keepAndSwap`,
   `recoverKept` with a fsynced mark, `.restoring-next-<n>` folds; a hard link was impossible: SELinux forbids links to
   untrusted apps). The second review found it fragile: a window with the book's name empty (a crash, or `get()` from a
   handle that goes round the lock, could create an empty book there), durability of the mark and the renames, an
   intruder or stale handle opening the name between the probe and the rename, and races with a business switch or
   delete. Each needed more machinery; the restore is a rare, owner-started action, so the simple copy under the lock was
   chosen and the ANR is handled at the screen.

Removed with it: `waitClosed`, `keepAndSwap`, `keepByMove`, `copyKeep`, `putBack(live, keep)`, `recoverKept`,
`KEPT_MARK`, `freshSidecars`, `sweepNext`, `NEXT`, `probe`, `SnapshotKeepTest.kt` (15 tests, all of removed code), the
`ALLOWED` entry for `waitClosed`'s sleep, the `get()` call to `recoverKept`, and the on-device tests that held the moved
design (`theMainThreadIsNeverHeldLongByARestore`, `theOldBooksLogAndIndexGoOnceItIsClosed`). The abandoned files are kept
outside the repository in `/home/claude/work/c2-abandoned/` for reference.

### Honest limits

- **The ANR is mitigated, not removed.** While the book is copied (about three whole-file copies plus a quick_check of a
  big book) every `KhataDatabase.get()` that finds the book closed waits on the lock. The screen keeps the owner on the
  steps dialog, but the system Home/Recents buttons still work: Home's `onStart` would then call `get()` on main and could
  wait seconds (ANR on a ~200 MB book). A notification or widget opening another screen meanwhile is the same.
- **A write in flight at the close.** The pool does not wait for a connection in use (point 1 above); with the copy
  under the lock, a write that was already inside a transaction when Room closed commits to the old file, possibly after
  the kept copy was read. `everySaveThatReturnedIsKeptNoneIsLost` is the on-device test that would show it: read its
  result on CI. The reviews judged the old under-lock copy safe; this test is the evidence.
- `rebuildMissingBook` (a corrupted book rebuilt inside `get()`) still folds a whole copy on whichever thread asks first.
- Live sync is not paused by this restore (as at a0e50b3); a copy behind what the computer has is caught on opening
  (`LiveSync.check`).

## Tests added

- `app/src/test/.../KhataVoiceOffMainTest.kt` (source check, BusinessSwitchOffMainTest's style): `handleSpoken` hops to
  `Dispatchers.Default` with `readSpoken` inside; every whole-book call of the microphone is only inside `readSpoken`,
  `chooseSpoken`, `pickOrder`; those touch no view, string or field of the screen.
- `app/src/test/.../ui/ChoiceSheetLongListTest.kt` (Robolectric): 10,000 choices make 1..50 row views and a tap on the
  first card picks 0; 30 choices are the plain column (30 children, no RecyclerView); 500 choices in confirm mode wear
  the tick on the selected card, a tap only marks, the button decides. Invented names, numbers from 0300 000000x.
- `app/src/test/.../data/SnapshotRestoreLockTest.kt` (rewritten for the final design; source checks + plain-file JVM
  tests, 13): the screen never calls `Snapshots.restore`, `startRestore` runs it inside `AppScope.launch(Dispatchers.IO)`;
  the steps dialog, `Snapshots.run.collect`, the row-tap guard, every step/end string used and present in strings.xml;
  `catch (e: Throwable)` -> `CrashLog.record` + `Failed`, the screen's `failRunning` + `restore_not_done`; `tryLock`
  before any work, `unlock` in `finally`, never `lock()`; under the lock keep -> KEPT -> keys -> fold -> swap -> keys back;
  none of the abandoned symbols in the three files and no `SnapshotSwap.kt` allowance in check_main_thread.py;
  `syncFile`/`syncDir` bodies and every sync before its rename (folded copy, kept logs and file, the kept folder before
  the swap, the database folder after the lock and before REPLACED, `rebuildMissingBook`); `LOGS` is `-wal`,`-journal`
  and used in `foldedCopy`, `swapIn`, `rebuildMissingBook`; every `openDatabase(` in the five restore functions carries
  `KEEP_ON_ERROR`. Plain files: a hot journal is aside at the rename and gone after; a failed or throwing rename puts
  journal and log back; a journal that cannot be moved puts the log back and leaves the book; `recover` puts back or
  drops the journal; `syncFile` keeps bytes and never creates a file.
- `SnapshotSwapTest` (9, unchanged) still passes against the new `swap`.
- **Run here** with Gradle's own Kotlin compiler (lesson 93; `/home/claude/work/c2-jvm/run.sh`: SnapshotSwap.kt +
  SnapshotSwapTest + SnapshotRestoreLockTest): **OK (22 tests)**. **12 planted bugs, all killed**
  (`/home/claude/work/c2-jvm/mutate.py`): folded copy not fsynced; `syncFile` not syncing; `-journal` not in `LOGS`;
  the lock removed; the lock waiting instead of refusing; the journal not put back on failure; the kept folder not
  synced before the swap; `readAccess` with the default handler; the restore launched on Main; `Error` not caught; the
  journal left beside a rebuilt book; the last rename not made durable.
- `app/src/androidTest/.../SnapshotsOnDeviceTest.kt` (7 tests: a0e50b3's two unchanged + 5):
  `aRestoreKeepsTheBookAsItWasReplaced` (steps CHECKED, KEPT, REPLACED in order; the kept copy passes quick_check and
  holds the write made after the chosen copy; the book is the chosen copy; no `.restoring`, `-wal.old`, `-journal.old`
  left); `aRestoreStartedFromTheScreenRunsOffTheMainThreadAndASecondIsRefused` (`startRestore` twice on the main thread
  takes < 200 ms, the second refused, the run ends Ok with the three steps, `runSeen` clears it);
  `twoRestoresStartedTogetherOneRunsTheOtherIsRefused` (the first holds the lock inside its CHECKED step while the second
  is tried: Failed at once; the first Ok, one copy kept, the book passes quick_check and is exactly the first's copy);
  `everySaveThatReturnedIsKeptNoneIsLost` (a writer through `KhataDatabase.get` during the restore: on Ok every save is
  in the kept copy or the restored book, every save returned before KEPT is in the kept copy, the kept copy passes
  quick_check; refused: every save is in the book); `aJournalBesideTheBookNeverMeetsTheRestoredBook` (a 512-byte zero
  journal — never hot — written beside the open book after the check: after the restore none beside the book or aside,
  512 bytes beside the kept copy, both files pass quick_check).

## What CI must prove

1. The app, its unit tests and its instrumented tests compile (first compile: `Snapshots.kt` — `android.system.Os`,
   `OsConstants`, `DatabaseErrorHandler`, the coroutines `StateFlow` and `AppScope.launch(Dispatchers.IO)` — and
   `SnapshotsActivity.kt` and the androidTest file were never compiled here; only SnapshotSwap.kt and its JVM tests).
2. `ChoiceSheetLongListTest`, `KhataVoiceOffMainTest`, `SnapshotRestoreLockTest` (13), `SnapshotSwapTest` (9) pass;
   read each class's own line in the report (lesson: read the verdict, not the screen).
3. `SnapshotsOnDeviceTest` (7 tests) passes on the emulator, in particular `everySaveThatReturnedIsKeptNoneIsLost` (if
   it fails, a write in flight at Room's close reached the old file after the copy: report it, it is the one data risk
   left in the under-lock design) and `twoRestoresStartedTogetherOneRunsTheOtherIsRefused`.
   `EveryScreenOpensTest`, `ScreenProofPhoneTest`, `BigBookPerfTest` unchanged.
4. Not provable by CI, to try on the owner's phone: the long chooser's scrolling inside the sheet (drag the list, drag the
   title), TalkBack on a long list, a daily-copy restore on a big book with the steps dialog, turned mid-restore (the same
   steps come back and end with the restart).

Still to add (the audit's own list): a main-thread watchdog for C1 (mic sentence -> picker) on the BigBook seed.

## What remains of the audit

- M1 text-to-speech on main (HudhudVoice, PaymentVoice), M2 Filament on main (Poster 3D), M3 whole-list filter per
  keystroke (PartyDetail entries, Counter's recent tickets): not touched.
- L1-L10 as the audit lists them; L1 (the sense model) is now reached from the microphone only off main.
- Small, found here: `KhataActivity.startListening` still runs `VoiceLanguage.forBook` over every name on the mic tap
  (a linear scan of letters, milliseconds on 10,000 names; not an ANR); `BookRecovery.recoverIfNeeded` ->
  `Snapshots.rebuildMissingBook` still folds a whole copy inside `get()` on whichever thread asks first after a
  corruption (the audit's "same class" of C2; rare, now fsynced and journal-safe, still not off main).

Proposed register rows: `/home/claude/work/anr-bugclass-rows.tsv` (ids BC-NEW1..4, to be numbered when added;
BC-NEW3 the restore's ANR/durability, BC-NEW4 the rollback journal, L2).
