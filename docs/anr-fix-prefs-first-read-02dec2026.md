# ANR fix: the preference files' first read off the main thread (2 Dec 2026, BC-600..BC-609)

## Facts first (CI StrictMode watch, report mode, commit a8852e1)

- 449 test cases watched; 449 with the app's own disk work on the main thread.
- DiskReadViolation 6,366; DiskWriteViolation 898.
- First app frame of a case: `Businesses.prefs (Businesses.kt:50)` 394, `TextSize.level (TextSize.kt:48)` 29,
  `ScreenSecurity.isBlocked (ScreenSecurity.kt:54)` 11, `LanguageActivity$Companion.isChosen (LanguageActivity.kt:60)` 8;
  a DiskWriteViolation in `BaseActivity.attachBaseContext`.
- Note: the watch's "first" is one key of a HashMap, not the earliest violation in time. The counts say which lines
  are common, not the order they ran in.

## Root cause

Each of those frames is a `getSharedPreferences(` line, not a `getX(` line. So the disk work happened inside
`getSharedPreferences` itself:

1. **The path lookup, once per screen.** `ContextImpl.getSharedPreferences(name)` keeps its table of preference paths
   per ContextImpl, and every Activity has its own ContextImpl. The first time a screen asks for a file, Android runs
   `getPreferencesDir()` → `ensurePrivateDirExists()` → `File.exists()` on `shared_prefs`. That is a BlockGuard disk
   read on the caller's thread. Every `KhataDatabase.get(activity)` reaches `Businesses.prefs(activity)` through
   `activeDbFile`, so nearly every screen paid it.
2. **The first load.** Opening a file starts its load on a loader thread. The first read waits for that load and
   reports it as a disk read on the reading thread (`awaitLoadedLocked`).

The application's context keeps one table for the whole process. Android also caches one `SharedPreferencesImpl` per
file for the whole process. Opening a file on the application's context therefore gives the same file, the same values
and the same in-memory copy.

## What moved off the main thread

- `RoshanKhataApp.warmPrefs()` is the first call in `onCreate`. On a thread of its own (`prefs-warm`) it opens the 14
  files read on the way to a first frame: businesses, viewer_mode, text_size, screen_security, language, setup,
  app_language, theme, print_digits, access_device, roshan_khata_prefs, usage_log, hudhud_check and hudhud. It also
  opens the open shop's `business_profile_b<id>`. It waits on that thread for each load (`contains(WARM_KEY)`). It is
  read-only: nothing is written, and a file that is not on the disk is not made.
- These now open their files on the application's context: `Businesses.prefs`, `TextSize.prefs`,
  `ScreenSecurity.prefs`, `LanguageActivity.prefs` (and Continue's write) and HudhudSheet's own switches.
  `BaseActivity` passes `applicationContext` to `PrintDigits.load`, `Currency.refresh`, `ShopCalendar.refresh` and
  `AppLock.required`, which every screen runs. `BiometricManager` takes the application's context itself, so App Lock
  gives the same answer.
- `HudhudSheet.offerCheck` reads `HudhudCheck.isOn` inside the IO block that writes the row. When the switch is off,
  no row is written and nothing is shown, as before.
- `HudhudSheet.markCheck` writes on `AppScope`. On the screen's scope, a mark tapped just before Back was lost while
  the card already said "marked".
- `BaseActivity.counterGate()` handles a locked counter.
  - Book already open: the sign-in sheet comes at once, as before, before the first frame.
  - Book not open: the screen is hidden at once. The book is opened through `KhataDatabase.opened` (on IO), then the
    sheet comes. A screen that went meanwhile shows nothing.
  - `AccessUi.dao()`'s `get()` then finds the book open, which is memory only now that `Businesses.prefs` is on the
    application's context.

## What stays on the main thread, and why

- **The text size in `attachBaseContext`, the screen-privacy flag and the reads in `Application.onCreate`** (viewer
  role, counter lock, currency, theme). These decide the first frame. Read later, the first screen would be drawn at
  the wrong size or language, or without FLAG_SECURE, and then jump. The reads now find their files loaded or loading.
  In a fresh process, the reads inside `Application.onCreate` can still wait for the rest of their own file's load,
  but all the loads now run in parallel.
- **AppCompat's per-app language store.** The DiskWriteViolation inside `super.attachBaseContext` is AppCompat's own
  work with `autoStoreLocales` below Android 13. It reads its locale file and writes or deletes it when the stored and
  requested languages differ. This is not the app's code, and it is not changed. Taking it over would mean storing
  the language ourselves, which changes how the language survives an update.
  Not checked on a device: which of AppCompat's two writes it is.

## Data safety

- No `commit()` became `apply()`. The shop switch (`KEY_ACTIVE`), the registry (`KEY_LIST`) and the highest id still
  wait for the disk, on IO (`switchOffMain`, AppScope callers).
- App Lock, the screen-privacy switch and the counter's lock read the same file and value through a different context.
  Their writes are unchanged.
- The warm-up writes nothing (held by a test).

## Proof

- `app/src/test/.../PrefsFirstReadOffMainTest` (a source check, 8 tests). It ran locally with Gradle's Kotlin compiler:
  23 of 23 planted mutants were caught.
- `scripts/check_main_thread.py` has a new rule, `prefs_on_app_context`. Its self-test (`test_check_main_thread.py`)
  plants 9 more faults; all are caught.
- The real proof is the CI StrictMode watch. Expect the per-screen `getSharedPreferences` frames above to drop.

## Second round: every file (BC-610..BC-612)

- **BC-610: every preference file is now opened on the application's context.** That is every `getSharedPreferences(` in
  app/src/main, across 34 more files: App Lock, ThemeMode, PrintDigits, BusinessProfile, SetupProgress, BalancePrivacy,
  Motion, FeatureIntro, CoachMarkController, HudhudGreet, SealOffer, RadarUi, PermissionAsk, TextReceipt, AlertNotes,
  BackupReminder, BookRecovery, DriveAuth, DriveBackup, InvoiceFeatureSettings, PosterFields, ReminderLog,
  ReminderLadderAndroid, Snapshots, WarisAndroid, Businesses.forgetLeftovers, and the screens MainActivity,
  BusinessCardActivity, EntryDetailActivity, PosterActivity, RateListActivity and RecycleBinActivity.
  - Helpers write `(context.applicationContext ?: context)`; screens write `applicationContext`.
  - The app has no device-protected storage, so these are the same files.
  - check_pref_names still reads every name, because the first argument is unchanged.
  - The rule `prefs_on_app_context` now covers every file; it no longer uses a list. `app.getSharedPreferences(` passes
    only where the file binds `val app = ....applicationContext`, or in RoshanKhataApp.
- **BC-611: the warm-up now also opens what the front door and Home read before their first frame.** These are
  balance_privacy, coach_marks, home_offers, seal_offer, backup_reminder, book_recovery and feature_intro.
  - `APP_PREFS` now lists 29 files whose `*PREFS = "..."` must be warmed. The constant rule also reads names like
    `OFFER_PREFS`.
- **BC-612: Hudhud's settings read the check-log switch on IO.**
  - The switch takes no tap until the switch is read, because a tap before then would be overwritten by the reading.
  - It then shows the saved state without the slide, and only then listens.
- **Durability is unchanged.**
  - No `commit()` became `apply()`. SetupProgress's two `commit()` calls stay and are held by a test.
  - Snapshots, BookRecovery and DriveBackup write exactly as before, only through the other context.
- **Proof.**
  - PrefsFirstReadOffMainTest now has 12 tests, including one that walks every app file.
  - In a copy of the tree, 12 of 12 more planted mutants are caught.
  - `test_check_main_thread.py` plants 26 faults in all; every one is caught.

## Left

- shared/ has no `getSharedPreferences` call (grep, 2 Dec 2026), so this class has nothing left there.
- Reads that decide the first frame stay on the main thread on purpose. They now usually find their file in memory.
