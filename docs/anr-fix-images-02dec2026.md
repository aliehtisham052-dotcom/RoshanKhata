# ANR fix: pictures and their files off the main thread (2 Dec 2026)

The ANR audit's picture area: the shop's QR, signature, stamp and logo (`data/BusinessProfile.kt`), bill photos
(`data/BillPhoto.kt`) and the screens that save, load or remove them. Rows BC-615..BC-619. CI only: Android code is
compiled on CI, not here (lesson 93); the source checks below were compiled and run here with Gradle's own Kotlin
compiler.

## What the code was doing (read in the code first)

| Site | Thread before | What it did |
|---|---|---|
| `ui/StampMoment.play` (a just-made PDF opens, the shop's own stamp chosen) | **main** | `BusinessProfile.loadStamp`: a decode of a PNG up to 1000 px |
| `BusinessSettingsActivity`: remove QR (2 places), signature, stamp, logo | **main** | file delete + flag |
| `BillPhoto.delete` from 20 screen places (PartyDetail 8, Cashbook 5, Cheques 5, Bills 1, InvoiceEditor 1) | **main** | `canonicalFile` (a stat per folder) + unlink |
| `BusinessSettingsActivity.saveQr/Signature/Stamp/Logo`, `LogoMakerActivity.save`, `LogoRename.apply` | IO / Default, on the screen's `lifecycleScope` | decode, PNG, write |
| `BusinessProfile.save*` | (worker) | `FileOutputStream(target)` straight over the good file; `compress`'s Boolean ignored, flag set "present" anyway |
| `BillPhoto.save` | IO | `compress`'s Boolean ignored; a half-written JPEG kept and its path put on the entry |
| `BillPhoto.load` (EntryDetail, Bills, KeptPhoto) | IO already | CI's StrictMode count of `BillPhoto.load` on main is `StrictModeWatchTest`'s own probe (it calls it on main on purpose), not an app path |

Every other `Bitmap.compress` / `BitmapFactory.decode*` in app/src/main was already inside IO/Default work (receipts,
cards, the heir card, the price list, the crop, the poster, the PDF builders, the invoice previews).

## What changed

- **StampMoment:** a seal that is the shop's own stamp is read on IO through the screen's lifecycleScope, then strikes
  on main (`strike`), only if the screen is still there; the Roshan Khata seal strikes at once as before.
- **Removes:** on `AppScope.async { ... }.await()` from the screen's coroutine; the row is redrawn from the disk after it
  (so it never shows "removed" before it is), the QR's "removed" toast after it.
- **Saves:** on `AppScope.async` (finish if the owner leaves; "saved"/"not saved" said after, only while the screen is
  there). The crop's cache copy (`cache/crop_<time>.png`) is removed once the picture is kept. The logo maker and the
  Save-time rename draw into a temp file of their own (they shared `logo_maker/logo.png`) and remove it in `finally`.
- **Whole or nothing (`ImageFiles.replacePng`, new):** the PNG goes to `File.createTempFile(".<name>.", ".tmp", <same folder>)`,
  is `fd.sync()`ed when compress says whole, then `renameTo` the target (one step on the same folder); any failure
  removes the new file and leaves the old picture. `BusinessProfile.save*` return false (flag untouched) unless whole.
- **BillPhoto:** `delete` hands `deleteNow` to AppScope (bill files are named by their time and never rewritten, so
  nothing races it; a removal lost to a killed process leaves an orphan file, never a book row); the purges, already
  on IO, call `deleteNow`. `save` reads compress's answer and removes a file it could not write whole.
- `@WorkerThread` on every load/save/remove of the four pictures, `BillPhoto.save/saveInto/load/deleteNow`,
  `LogoRename.apply`, `ImageFiles.replacePng`.

## Guards

- `scripts/check_main_thread.py::images_off_main` (in `main()`): every `Bitmap.compress(` and `BitmapFactory.decode*(`
  in app/src/main is inside `withContext(Dispatchers.IO|Default) { }`, `AppScope.launch/async { }`, `LINE.run/ask`,
  `Thread(`, `compute = { }` or `load = { }`, or in a `@WorkerThread` function, unless listed in `PICTURE_WORK` with its
  callers' thread (3 entries after the second part: the poster's photo, PdfBranding, PhotoDecode). Every call to a `@WorkerThread` function of `WORKERS` (BusinessProfile, BillPhoto, ImageFiles, LogoRename, PartyPhoto, EntrySignature,
  read from their sources) from another file is in the same kind of work or listed in `WORKER_CALLS` (9 entries: the PDF
  builders' local helpers, ShopSheet's no-lifecycle branch). Self-test: 9 planted faults + a new file's four forms
  (`scripts/test_check_main_thread.py`, 38 plants in all).
- `app/src/test/.../AnrImagesOffMainTest.kt` (7 source checks): replacePng's order (temp, compress, sync, rename,
  delete on failure); the four saves guard before the flag; the four pictures' functions are @WorkerThread; the profile
  screen's 15 picture calls are all inside IO/AppScope work and speak after the write; the logo maker on AppScope with a
  temp file of its own; the stamp read once, on IO, checked against a gone screen; BillPhoto's delete on AppScope, the
  purges in place, the save's whole-or-removed path, and every screen's BillPhoto.load/save inside IO.

Mutants planted in a copy of the tree, all caught by the test: 11 of 11 (the half-written rename, the QR marked saved
after a failed write, the stamp saved on the screen's IO, the logo removed on main, the stamp decoded on main, the bill
delete on the caller's thread, a failed bill save keeping its file, the shared fixed logo file, BillPhoto.load
unmarked, the stamp striking on a gone screen, the logo maker's save not awaited). In a copy of the checker: 5 of 5
(AppScope work not seen, @WorkerThread ignored, keepers' calls not scanned, no cap on a listed function, decode not a
picture).

## Left, with the reason

- **Existence checks on main** (`hasQr/hasSignature/hasStamp/hasLogo`, `logoDesign`): one `File.exists` stat each, no
  decode — ShopSheet.completeness (the shop sheet), LogoMakerActivity.onCreate, BusinessSettingsActivity's logo button and
  Save, CounterSaleActivity's settings dialog, PosterActivity (the poster agent's file). StrictMode counts them as disk
  reads; microseconds on a warm folder. A cached "exists" would need the flag-and-file rule (setImageFlagsFromDisk) kept
  in step; not done in this round.
- **BackupImages' restore** writes each picture straight to its target (on IO, inside a restore that keeps the book
  first).
- **ShopSheet**'s branch for a screen with no lifecycle decodes on the caller's thread; no screen of the app takes it
  (AnrLows2OffMainTest holds that branch as it is).
- `StrictModeWatchTest` keeps calling `BillPhoto.load` on main: it is the probe that proves the watch works.
- `PartyPhoto.exists` on main (the face's tap, the photo sheet): one stat, then remembered per customer (`onDisk`).
- A temp file left by a process killed between create and rename stays in its folder (a few hundred KB at most, named
  `.<name>.<n>.tmp`); the image backup leaves `.tmp` out of the photos folder, and the signature folder and the
  profile pictures were already read by name.

## Second part, the same day (BC-625..BC-627)

The class listed as left above, fixed:

- **`ImageFiles.replace(bitmap, file, format, quality)`** is the one whole-or-nothing step (`replacePng` calls it with
  PNG, 100). After the rename it syncs the folder: Java cannot open a folder on Android (FileInputStream and FileChannel
  refuse a directory), so `syncFolder` uses `android.system.Os.open(dir, O_RDONLY, 0)`, `Os.fsync`, `Os.close` (API 21,
  minSdk 24) in try/finally. Best effort: the rename has happened and the picture is whole either way, so a refusal
  (an unusual file system) is not a failed save. Not tried on a phone.
- **PartyPhoto.save** (BC-625): `ImageFiles.replace(scaled, target, JPEG, 85)`; not whole → null, the old photo and the
  cache untouched. `BackupImages.collectFiles` leaves `.tmp` files of the photos folder out (it packed every file).
- **EntrySignature.save** (BC-626): `replacePng` or `throw IOException` — the old `copyTo` fallback could leave half a
  signature on an entry; the callers' `runCatching` (EntryDetail's Save and form, PartyDetail's add and edit) now hear
  a failure as before.
- **Off main** (BC-627): the photo sheet's Remove on AppScope (redrawn and said after it); the customer list keeps the
  initials for a context with no lifecycle instead of decoding on the scroll's thread; `@WorkerThread` on PartyPhoto's
  load/save/remove/transferOnMerge and EntrySignature's load/save/delete/signedAt. `images_off_main`'s keepers gain
  PartyPhoto and EntrySignature (their four `PICTURE_WORK` entries are gone: checked now, not trusted), and a form's
  `FormGuard.Pending({ write })` counts as handed off (FormGuard runs it on AppScope; its `onWritten` lambda does not).
- Tests: AnrImagesOffMainTest 7 → 9 (15 with AnrLows2OffMainTest, all OK here). Self-test: 42 plants (3 new image
  plants, a form's write passed and its onWritten refused). Mutants: 20 of 20 in the tree copy (9 new: no folder sync,
  the folder's fd not closed on a failed sync, a photo cached after a failed write, a silent signature failure, a temp
  photo packed into a backup, the photo removed on main, the list decoding on its thread, remove unmarked, the format
  ignored); 7 of 7 in the checker (2 new for FormGuard).
