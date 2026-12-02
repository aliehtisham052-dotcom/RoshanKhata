# ANR fix: the StrictMode watch's last app frames (3 Dec 2026, BC-630..BC-634, branch kmp-desktop-16)

## Facts first (CI StrictMode watch, report mode, emulator API 30, commit 2a8bb5d)

- 449 test cases watched; 342 with the app's own disk work on the main thread (449 before the preference fix,
  `docs/anr-fix-prefs-first-read-02dec2026.md`). DiskReadViolation 1,425 (was 6,347), DiskWriteViolation 898.
- First app frames left, and what this round did with each:

| First app frame | Cases | Kind | Done |
|---|---|---|---|
| `BaseActivity.attachBaseContext` (`BaseActivity.kt:132`) | 323 | DiskWrite | Not app code: AppCompat's language store. Investigated, not changed (below) |
| `Snapshots.list` (`Snapshots.kt:87`) | 8 | DiskRead | Moved to IO (BC-630) |
| `PdfPreviewActivity.onCreate` (`:107`) | 2 | DiskRead | Moved to IO (BC-631) |
| `PosterActivity.shotFile` (`:1757`) | 2 | DiskRead/Write | Moved to IO (BC-632) |
| `BusinessCardActivity.onCreate` (`:110`) | 1 | DiskRead | Stays, decides the first frame (BC-633) |
| `InvoiceFeatureSettings.prefs` (`:32`) | 1 | DiskRead | Stays, decides the first frame (BC-633) |

**The Android code was not compiled here.** There is no Android Gradle build in this environment (lesson 93), so CI is
the first compile. The new JVM test was compiled and run here with Gradle's own Kotlin compiler.

## What moved off the main thread

### BC-630: the daily copies' list (`SnapshotsActivity.refresh`)

- **Found:** `Snapshots.list` reads the open shop (`Businesses.active`: preferences), lists `files/snapshots` and calls
  `length()` on each file. The screen called it inline in `onCreate` and again after a restore that did not replace the
  book. Line 87 is the `f.length()` line.
- **Fix:** `refresh()` asks a `LatestRender(lifecycleScope, Dispatchers.IO)` (the existing helper). The list is read on IO
  with the application's context. Rows and the empty words are shown on main, the newest asking only, and nothing is
  shown once the screen is gone. `Snapshots.list` is now `@WorkerThread`. So is `rebuildMissingBook`, which reads it.
  The rebuild runs inside `KhataDatabase.get` and the screens wait for it through `KhataDatabase.opened`. Nothing in it
  changed.
- **The restore's order and lock are untouched:**
  - `list` takes no lock, as before.
  - `restore`, `restoreLock`, `startRestore`, `SnapshotSwap` and `whileClosed` are not edited.
  - A row still takes no tap while a restore runs or its end waits to be read.
  - The list after a failed restore is asked from the end's button. `Snapshots.run` holds the end only after
    `restore()` has returned, with every rename done.
  - Opening the screen during a restore lists the folder beside the restore, as the main-thread read did before.
- **Visible difference:** for a few ms the screen shows its header with neither rows nor the empty words. The layout
  already hides the empty words. Then the same rows come.

### BC-631: the PDF preview's path check (`PdfPreviewActivity.onCreate`)

- **Found:** `!f.isFile || !f.canonicalPath.startsWith(cacheDir.canonicalPath)` ran in `onCreate`. That is a stat and
  two `realpath` calls, and `cacheDir` itself stats its folder.
- **Fix:** `@WorkerThread ownCacheFile(path)` runs the same check, inside the screen's existing
  `lifecycleScope.launch` on `withContext(Dispatchers.IO)`, before anything of the file:
  - A path that fails it calls `finish()` and nothing more.
  - `file` is set only after the check passes.
  - Share and "open in another app" are wired only after that.
  - The renderer then opens as before.
  - A missing path still closes the screen at once.
- **Visible difference:** none for the app's own PDFs, which always pass. A path that fails, which no caller makes,
  now shows the screen's empty frame for a moment before it closes. Before, it closed before its first frame.

### BC-632: the poster hero's kept picture (`PosterActivity.heroShot`)

- **Found:** `shotFile` ran `File(shotDir().apply { mkdirs() }, ...)` and `cacheDir` on main. The read and the write of
  the same file were already on IO.
- **Fix:** the file is named, and its folder made, in the same `withContext(Dispatchers.IO)` that reads the kept picture:
  `val (file, kept) = if (clock) null to null else withContext(IO) { shotFile(...) to decode }`. That is one hop, as
  before. `shotFile` is `@WorkerThread` and still makes the folder. The same file, the same picture, the same write. A
  clock's picture is still never kept on disk. The 3D stage, the hero's live view and its close code are untouched.
  The destructuring was compiled here against a stub, because a Pair of `null to null` and `File to Bitmap?` is
  `Pair<File?, Bitmap?>`.

## What stays on the main thread, and why (BC-633)

- `BusinessCardActivity.onCreate` reads `business_card<suffix>`. The card's language, every box, the switches and the
  design are the first frame. A form drawn blank and then filled would jump and would fire its watchers.
- `InvoiceFeatureSettings.prefs` reads `invoice_feature_settings<suffix>`. The invoice editor's `onCreate` decides with
  it whether Due date and More options are on the first frame.
- Both are on the application's context already (BC-610). The disk work is the file's first open in the process: one
  stat of `shared_prefs`, then its load. That is 1 case each.
- **The fix that keeps the first frame:** open both files, for the open shop's suffix, in `RoshanKhataApp.warmPrefs`. It
  was not done here because RoshanKhataApp is outside this change's files.
- Each site says this in a comment marked BC-633. `check_main_thread.py`'s `FIRST_FRAME_READS` lists both and fails when
  one moves (so the list is cleaned) or loses its reason.

## `BaseActivity.attachBaseContext`: AppCompat's own language store (BC-634, investigated only)

- **The manifest:** `androidx.appcompat.app.AppLocalesMetadataHolderService`, `android:enabled="false"`, meta-data
  `autoStoreLocales = true` (`AndroidManifest.xml`, about line 522). AppCompat 1.7.0 (`app/build.gradle.kts:308`).
- **AppCompat's documented behaviour:** the `setApplicationLocales` reference says that opting into automatic storage
  "will cause a blocking diskRead and diskWrite strictMode violation". The per-app language guide says it "causes a
  blocking read on the main thread".
- **The code:** read from androidx-main. The 1.7.0 sources jar could not be fetched here, because Google's Maven host
  was refused by the proxy. AppCompat's release notes list no change to locale storage from 1.6.0 to 1.8.0.
  - `AppCompatDelegateImpl.attachBaseContext2` calls `AppCompatDelegate.syncRequestedAndStoredLocales` on the caller's
    thread (main) whenever `autoStoreLocales` is on. That is inside our `super.attachBaseContext`, hence the app frame
    at line 132.
  - Below Android 13 it does three things:
    - **Read, once per process:** when no languages are requested and none were read yet, it reads the record file
      `files/androidx.appcompat.app.AppCompatDelegate.application_locales_record_file`
      (`AppLocalesStorageHelper.readLocales`) and keeps the result in a static. Later screens do not read it again.
      A record that is present but empty is deleted there, which is a write.
    - **Write, when the requested languages differ from the stored ones:** `persistLocales` writes the record, one
      XML element of about 100 bytes such as `<locales application_locales="ur" />`. For the phone's own language it
      deletes the record instead.
    - **Not this path:** when `setApplicationLocales` is called while an AppCompat screen lives (`applyAppLocales`),
      AppCompat stores the languages on its own serial worker thread instead.
  - On Android 13+ the system stores the language. AppCompat only syncs once, on a worker.
- **Why 323 cases:** the instrumented tests call `AppCompatDelegate.setApplicationLocales` in `@Before` and `@After`,
  through `runOnMainSync`, between screens. EveryScreenOpensTest does, and so do 19 more call sites in 11 other test
  files. No AppCompat screen is alive at that moment, so the worker path is not taken. The case's first screen then
  writes or deletes the record in `attachBaseContext` on main. That is once per language change, plus the
  once-per-process read.
  **In the field** the language is set in one place, `LanguageActivity.choose`, while that screen lives. So the write
  goes to AppCompat's worker. What remains on main is the one small read on each cold start.
- **Not checked on a device:** which of read, write or delete each of the 323 cases is. The watch keeps only the
  first app frame and the kind.
- **Recommendation:** keep `autoStoreLocales` and the language storage as they are. Storing it ourselves would change
  how the owner's language survives an update and the move to Android 13. The cost is one read of a ~100-byte file per
  process, and a write only after a language change. To make the watch count only the app's own work, the watch
  (`StrictModeWatch`, androidTest, outside this change) can leave out violations whose stack holds
  `AppCompatDelegate.syncRequestedAndStoredLocales`, or count them apart as "AppCompat language store". That is the
  same treatment the watch already gives library-only stacks. Expected after that: about 323 fewer app DiskWrites.
- **Guard:** `StrictModeLowsOffMainTest` holds the following:
  - the holder service with `autoStoreLocales` true and `enabled` false;
  - `attachBaseContext` applying the language only through `super.attachBaseContext`, with no
    `setApplicationLocales`, file open or delete of its own;
  - no app file touching AppCompat's record or its helper;
  - `LanguageActivity` as the one place that sets the language.

## Guards and tests

- `scripts/check_main_thread.py` has a new rule, `disk_off_main`:
  - The file helpers in `DISK_WORKERS` must stay marked `@WorkerThread`: `Snapshots.list`,
    `PosterActivity.shotFile` and `PdfPreviewActivity.ownCacheFile`.
  - Every call to them is in work handed off the main thread, or in another `@WorkerThread` function. Calls from other
    files count too (`Snapshots.list(`). "Handed off" is the same set `images_off_main` reads.
  - The screen functions in `DISK_SCOPES` (PdfPreview's `onCreate`, Snapshots' `refresh`, Poster's `heroShot`) make no
    raw file call outside such work: `isFile`, `canonicalPath`, `exists()`, `mkdirs()`, `listFiles()`, `length()`,
    `lastModified()`, `cacheDir` and `filesDir`.
  - `FIRST_FRAME_READS` is as described in BC-633 above.
  - `scripts/test_check_main_thread.py` plants 11 more faults (53 in all), and a comment or a string that names the
    calls is not a hit.
- `app/src/test/.../StrictModeLowsOffMainTest` is a JVM source check with 6 tests. It ran here: **OK (6 tests)**. The
  neighbouring source checks still pass after these edits:

  | Test | Result |
  |---|---|
  | SnapshotRestoreLockTest + SnapshotSwapTest | 22 |
  | Poster3dOffMainTest | 8 |
  | SharedRendererTest | 5 |
  | AnrLowsOffMainTest | 7 |
  | AnrLows2OffMainTest | 7 |
  | AnrSafetyNetTest | 4 |
  | PrefsFirstReadOffMainTest | 12 |

- **Planted bugs:** 26 of 26 were killed (`/home/claude/work/sm-lows/mutate.py`, on a copy of `app/src/main`). They
  cover these groups:
  - **The daily copies' list:** read on main; not on IO; the screen captured in the IO lambda; the empty words
    inverted; rows not submitted; no list after a failed restore; `list` or the rebuild unmarked; `list` taking a lock;
    the restore no longer one at a time.
  - **The PDF preview:** the path checked on main; the cache check weakened; the check called outside IO; a failed
    check keeping the screen; Share wired before the check; `ownCacheFile` unmarked.
  - **The poster hero:** `shotFile` on main; the folder no longer made; the kept picture decoded on main; a clock's
    picture kept; the folder made on main.
  - **BC-633:** either reason removed.
  - **BC-634:** the AppCompat store switched off; the app writing a file in `attachBaseContext`; a second place setting
    the language.
- Other checks run here: `kt_shape` OK on all 7 changed Kotlin files. `check_visibility`, `check_repo_guards`,
  `check_pref_names` and `anr_guards --self-test` pass. The five register rows were checked against a copy of
  `docs/bug-classes.tsv`: OK, 525 classes.

## What CI must prove

1. The app and its unit tests compile. The changed files are SnapshotsActivity, Snapshots, PdfPreviewActivity,
   PosterActivity, BusinessCardActivity (a comment only) and InvoiceFeatureSettings (a comment only).
2. `StrictModeLowsOffMainTest` (6) passes, and SnapshotRestoreLockTest, SnapshotsOnDeviceTest and
   BookFirstOpenOnDeviceTest still do.
3. The StrictMode watch has no `Snapshots.list`, `PdfPreviewActivity.onCreate` or `PosterActivity.shotFile` first
   frames, which is 12 cases fewer. The two BC-633 frames and AppCompat's 323 remain until the steps above are done.
4. **On the owner's phone:**
   - Daily copies opens with its list, and an empty folder says so.
   - A failed snapshot restore shows the list again.
   - Every PDF preview opens, and Share and "Open in another app" work.
   - The poster's 3D designs show their picture on the second open, from the cache.
