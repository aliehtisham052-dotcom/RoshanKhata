#!/usr/bin/env python3
"""Self-test of check_main_thread.py (2 Dec 2026, the ANR audit's M1): the real tree passes, and each planted fault —
a speech engine call moved back to the main thread, a helper that calls the engine called off the line, an engine call
put in an answer (which runs on main), a new file making its own engine, a sleep, a commit(), a startup preference file
opened on a screen's own context or left out of the app's warm-up (BC-608), a picture encoded or decoded or a picture
keeper's worker function called on the main thread (BC-615), a file helper called or a raw file call made on the main
thread, or a first-frame read left without its reason (BC-630..BC-633) — is caught. Works on a copy
of the files in a temporary folder; the repository is never touched.

    python3 -I scripts/test_check_main_thread.py     # exit 1 and a line per test that failed
"""
import pathlib
import shutil
import sys
import tempfile

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import check_main_thread as cmt  # noqa: E402

ROOT = HERE.parent
P = cmt.P
FILES = ([P + "ui/HudhudVoice.kt", P + "PaymentVoice.kt", P + "ui/SpeechLine.kt"] + cmt.APP_PREFS + [cmt.APP_FILE]
         + sorted(set(cmt.WORKERS.values()))
         + [P + "BusinessSettingsActivity.kt", P + "ui/StampMoment.kt", P + "ui/KeptPhoto.kt", P + "ui/SettledCelebration.kt",
            P + "data/EntrySignature.kt", P + "data/PdfBranding.kt", P + "PartyDetailActivity.kt", P + "EntryDetailActivity.kt", P + "ui/PartyAdapter.kt"])
FILES += sorted(cmt.DISK_WORKERS) + [rel for rel, _ in cmt.DISK_SCOPES] + [rel for rel, _ in cmt.FIRST_FRAME_READS]
FILES = list(dict.fromkeys(FILES))


def copy_tree(tmp):
    for f in FILES:
        dst = tmp / f
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy(ROOT / f, dst)


def plant(tmp, rel, old, new):
    path = tmp / rel
    text = path.read_text(encoding="utf-8")
    assert old in text, f"{rel}: the text to change is gone: {old!r} — read this test again"
    path.write_text(text.replace(old, new, 1), encoding="utf-8")


def all_faults(tmp):
    return (cmt.speech_on_line(tmp) + cmt.no_blocking_waits(tmp) + cmt.commits_listed(tmp) + cmt.timed_waits(tmp)
            + cmt.prefs_on_app_context(tmp) + cmt.images_off_main(tmp))


PLANTS = [
    ("an engine stop back on the main thread", P + "ui/HudhudVoice.kt",
     "tts?.let { t -> LINE.run { t.stop() } }", "runCatching { tts?.stop() }", "off the speech line"),
    ("the plan's voice list read on the main thread", P + "ui/HudhudVoice.kt",
     "LINE.ask(null, { planOn(t, want) }) { p -> if (asked == engineTurn) then(p) }", "then(planOn(t, want))",
     "calls planOn"),
    ("an engine call in an answer, which runs on main", P + "ui/HudhudVoice.kt",
     "{ ok -> taken(id, ok) }", "{ ok -> t.stop(); taken(id, ok) }", "off the speech line"),
    ("the chime played on the main thread", P + "PaymentVoice.kt",
     "LINE.run { ring() }", "ring()", "calls ring"),
    ("the payment voice set on the main thread", P + "PaymentVoice.kt",
     "            LINE.run {\n                if (asked != engineTurn) return@run\n",
     "            run {\n                if (asked != engineTurn) return@run\n", "off the speech line"),
]


# BC-608: (what, file, old, new, the words the fault must carry)
PREF_PLANTS = [
    ("the shops' registry opened on a screen's context again", P + "data/Businesses.kt",
     "(context.applicationContext ?: context).getSharedPreferences(PREFS", "context.getSharedPreferences(PREFS",
     "on the caller's own context"),
    ("the text size opened on a screen's context again", P + "data/TextSize.kt",
     "(context.applicationContext ?: context).getSharedPreferences(PREFS", "context.getSharedPreferences(PREFS",
     "on the caller's own context"),
    ("the chatbot sheet's switches opened on its screen", P + "ui/HudhudSheet.kt",
     "host.applicationContext.getSharedPreferences(PREFS", "host.getSharedPreferences(PREFS", "on the caller's own context"),
    ("the language mark opened on a screen's context again", P + "LanguageActivity.kt",
     "(context.applicationContext ?: context).getSharedPreferences(PREFS", "context.getSharedPreferences(PREFS",
     "on the caller's own context"),
    ("the text size left out of the warm-up", cmt.APP_FILE,
     'app.getSharedPreferences("text_size", MODE_PRIVATE),\n', "", '"text_size" is read before a first frame'),
    ("the screen-privacy switch left out of the warm-up", cmt.APP_FILE,
     'app.getSharedPreferences("screen_security", MODE_PRIVATE),\n', "", '"screen_security" is read before a first frame'),
    ("the warm-up run on the main thread", cmt.APP_FILE, "Thread({", "run({", "use a Thread of its own"),
    ("the warm-up started after the first read", cmt.APP_FILE,
     "        warmPrefs()\n        com.innovation313.roshankhata.data.ViewerMode.init(this)\n",
     "        com.innovation313.roshankhata.data.ViewerMode.init(this)\n        warmPrefs()\n", "comes after the first"),
    ("the warm-up never called", cmt.APP_FILE, "        warmPrefs()\n", "", "never calls warmPrefs"),
    # BC-610/611: every file, and the front door's and Home's own files.
    ("App Lock's switch opened on a screen's context again", P + "data/AppLock.kt",
     "(context.applicationContext ?: context).getSharedPreferences(PREFS", "context.getSharedPreferences(PREFS",
     "on the caller's own context"),
    ("Home's offers opened on the screen", P + "MainActivity.kt",
     "applicationContext.getSharedPreferences(OFFER_PREFS", "getSharedPreferences(OFFER_PREFS", "on the caller's own context"),
    ("the balance mask left out of the warm-up", cmt.APP_FILE,
     'app.getSharedPreferences("balance_privacy", MODE_PRIVATE),\n', "", '"balance_privacy" is read before a first frame'),
    ("Home's offers left out of the warm-up (an OFFER_PREFS constant)", cmt.APP_FILE,
     'app.getSharedPreferences("home_offers", MODE_PRIVATE),\n', "", '"home_offers" is read before a first frame'),
]


# BC-615: (what, file, old, new, the words the fault must carry)
IMAGE_PLANTS = [
    ("the shop's own stamp decoded on main as a PDF opens", P + "ui/StampMoment.kt",
     "withContext(Dispatchers.IO) {\n                runCatching { com.innovation313.roshankhata.data.BusinessProfile.loadStamp(app) }",
     "run {\n                runCatching { com.innovation313.roshankhata.data.BusinessProfile.loadStamp(app) }",
     "calls BusinessProfile.loadStamp"),
    ("the signature removed on main", P + "BusinessSettingsActivity.kt",
     "AppScope.async { BusinessProfile.removeSignature(app) }.await()", "BusinessProfile.removeSignature(app)",
     "calls BusinessProfile.removeSignature"),
    ("the QR saved on main", P + "BusinessSettingsActivity.kt",
     "AppScope.async { BusinessProfile.saveStamp(app, uri).also { forgetCrop(app, uri) } }.await()",
     "BusinessProfile.saveQr(app, uri)", "calls BusinessProfile.saveQr"),
    ("the logo redrawn on main on Save", P + "BusinessSettingsActivity.kt",
     "AppScope.async { LogoRename.apply(screen, newName) }.await()", "LogoRename.apply(screen, newName)",
     "calls LogoRename.apply"),
    ("a bill photo decoded on main", P + "ui/KeptPhoto.kt",
     "withContext(Dispatchers.IO) { BillPhoto.load(path) }", "BillPhoto.load(path)", "calls BillPhoto.load"),
    ("the settled card's PNG written on main", P + "ui/SettledCelebration.kt",
     "withContext(Dispatchers.IO) { ImageFiles.writePng(bitmap, file) }", "ImageFiles.writePng(bitmap, file)",
     "calls ImageFiles.writePng"),
    ("the QR's loader no longer marked for worker threads (its decode is then on its caller's thread)",
     P + "data/BusinessProfile.kt", "    @WorkerThread\n    fun loadQr(", "    fun loadQr(", "[loadQr] encodes or decodes"),
    ("a bill's JPEG written by an unmarked function", P + "data/BillPhoto.kt",
     "    @WorkerThread\n    private fun saveInto(", "    private fun saveInto(", "[saveInto] encodes or decodes"),
    ("a second decode in a listed function", P + "data/PdfBranding.kt",
     "        cached?.let { return it }\n",
     "        cached?.let { return it }\n        BitmapFactory.decodeFile(\"x\")?.let { return it }\n",
     "a further picture encode/decode"),
    # BC-625..627
    ("a customer's photo removed on main", P + "PartyDetailActivity.kt",
     "AppScope.async { PartyPhoto.remove(app, partyId) }.await()", "PartyPhoto.remove(app, partyId)",
     "calls PartyPhoto.remove"),
    ("a list's photo decoded on the scroll's thread again", P + "ui/PartyAdapter.kt",
     "                if (bmp != null && holder.ivAvatar.tag == item.id) showPhoto(bmp)\n            }\n",
     "                if (bmp != null && holder.ivAvatar.tag == item.id) showPhoto(bmp)\n            } ?: PartyPhoto.load(ctx, item.id)?.let { showPhoto(it) }\n",
     "calls PartyPhoto.load"),
    ("the photo's loader no longer marked for worker threads", P + "data/PartyPhoto.kt",
     "    @WorkerThread\n    fun load(", "    fun load(", "[load] encodes or decodes"),
]


# BC-630..BC-633 (disk_off_main): (what, file, old, new, the words the fault must carry)
DISK_PLANTS = [
    ("the daily copies listed on the main thread again", P + "SnapshotsActivity.kt",
     "listing.show(compute = { Snapshots.list(app) }) { items ->", "run { val items = Snapshots.list(app)",
     "calls Snapshots.list"),
    ("Snapshots.list no longer marked for a worker", P + "data/Snapshots.kt",
     "    @androidx.annotation.WorkerThread\n    fun list(", "    fun list(", "list reads or makes files but is not marked"),
    ("a new main-thread helper in Snapshots that lists the copies", P + "data/Snapshots.kt",
     "    sealed class RestoreResult {", "    fun count(context: Context) = list(context).size\n\n    sealed class RestoreResult {",
     "[count] calls list"),
    ("the hero's picture file found on the main thread", P + "PosterActivity.kt",
     "            val (file, kept) = if (clock) null to null else withContext(Dispatchers.IO) {\n"
     "                val f = shotFile(key, moving, w, h)",
     "            val f0 = shotFile(key, moving, w, h)\n"
     "            val (file, kept) = if (clock) null to null else withContext(Dispatchers.IO) {\n"
     "                val f = f0", "calls shotFile"),
    ("the hero's folder made on the main thread", P + "PosterActivity.kt",
     "            val (file, kept) = if (clock)", "            shotDir().mkdirs()\n            val (file, kept) = if (clock)",
     "touches the disk (mkdirs()"),
    ("shotFile no longer marked for a worker", P + "PosterActivity.kt",
     "    @androidx.annotation.WorkerThread\n    private fun shotFile(", "    private fun shotFile(",
     "shotFile reads or makes files but is not marked"),
    ("the PDF's path checked on the main thread again", P + "PdfPreviewActivity.kt",
     "if (path == null) {", "if (path == null || !File(path).isFile) {", "touches the disk (isFile"),
    ("the PDF's cache folder read on the main thread", P + "PdfPreviewActivity.kt",
     "        tvPage = findViewById(R.id.tvPreviewPage)\n",
     "        tvPage = findViewById(R.id.tvPreviewPage)\n        val inCache = cacheDir.canonicalPath\n",
     "touches the disk (cacheDir"),
    ("the path check called outside IO", P + "PdfPreviewActivity.kt",
     "val checked = withContext(Dispatchers.IO) { ownCacheFile(path) }", "val checked = ownCacheFile(path)",
     "calls ownCacheFile"),
    ("a first-frame read left on main without its reason", P + "data/InvoiceFeatureSettings.kt",
     "(3 Dec 2026, BC-633)", "(3 Dec 2026)", "must say why in the code (BC-633)"),
    ("a first-frame read moved but still listed", P + "BusinessCardActivity.kt",
     "        val prefs = applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)",
     "        val prefs = cardPrefs()", "its first-frame read is gone"),
]


def disk_checks(tmp, failed):
    for name, rel, old, new, says in DISK_PLANTS:
        copy_tree(tmp)
        plant(tmp, rel, old, new)
        faults = cmt.disk_off_main(tmp)
        if not any(says in f for f in faults):
            failed.append(f"not caught: {name} (faults: {faults})")
    # A comment or a string that names the calls is not a call; the real tree and a clean copy pass.
    copy_tree(tmp)
    plant(tmp, P + "SnapshotsActivity.kt", "        val app = applicationContext\n",
          "        val app = applicationContext\n        // Snapshots.list(this) and file.isFile said in a comment\n"
          "        val words = \"Snapshots.list(app) cacheDir.canonicalPath\"\n")
    plant(tmp, P + "PdfPreviewActivity.kt", "        if (path == null) {",
          "        // File(path).isFile, cacheDir and ownCacheFile(path) said in a comment\n        if (path == null) {")
    if cmt.disk_off_main(tmp):
        failed.append("a comment or a string was taken for disk work: " + "; ".join(cmt.disk_off_main(tmp)))
    if cmt.disk_off_main(ROOT):
        failed.append("the real tree has disk work on the main thread: " + "; ".join(cmt.disk_off_main(ROOT)))


def image_checks(tmp, failed):
    for name, rel, old, new, says in IMAGE_PLANTS:
        copy_tree(tmp)
        plant(tmp, rel, old, new)
        faults = cmt.images_off_main(tmp)
        if not any(says in f for f in faults):
            failed.append(f"not caught: {name} (faults: {faults})")
    copy_tree(tmp)
    pic = tmp / (P + "ui/NewShare.kt")
    pic.write_text("package x\nfun share(b: android.graphics.Bitmap, o: java.io.OutputStream) {\n"
                   "    b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o)\n}\n"
                   "fun look(p: String) = android.graphics.BitmapFactory.decodeFile(p)\n", encoding="utf-8")
    got = cmt.images_off_main(tmp)
    for fn in ("share", "look"):
        if not any(f"[{fn}] encodes or decodes" in f for f in got):
            failed.append(f"not caught: a new file's picture work on its caller's thread in {fn} (faults: {got})")
    pic.write_text("package x\nsuspend fun share(b: android.graphics.Bitmap, o: java.io.OutputStream) =\n"
                   "    withContext(Dispatchers.IO) { b.compress(Bitmap.CompressFormat.PNG, 100, o) }\n"
                   "@WorkerThread\nfun look(p: String) = BitmapFactory.decodeFile(p)\n"
                   "@androidx.annotation.WorkerThread fun inline(p: String) = BitmapFactory.decodeFile(p)\n"
                   "@WorkerThread\n@Suppress(\"x\")\n\nfun stacked(p: String) = BitmapFactory.decodeFile(p)\n"
                   "fun later(p: String) { AppScope.launch { BitmapFactory.decodeFile(p) } }\n"
                   "fun lined(p: String) { ImageFiles.LINE.ask(null, { BitmapFactory.decodeFile(p) }) { } }\n"
                   "// b.compress(Bitmap.CompressFormat.PNG, 100, o) said in a comment\n"
                   "val words = \"BitmapFactory.decodeFile(p)\"\n", encoding="utf-8")
    got = cmt.images_off_main(tmp)
    if got:
        failed.append("handed-off work, a @WorkerThread function, a comment or a string was refused: " + "; ".join(got))
    pic.unlink()
    # A form's write runs on AppScope (FormGuard), its onWritten on main: only the first lambda is handed off.
    form = tmp / (P + "ui/NewForm.kt")
    form.write_text("package x\nfun keep(a: Context, b: Bitmap) {\n"
                    "    commit(FormGuard.Pending({ EntrySignature.save(a, 1, b) }, { EntrySignature.delete(a, 1) }))\n}\n",
                    encoding="utf-8")
    got = cmt.images_off_main(tmp)
    if any("EntrySignature.save" in f for f in got):
        failed.append("a form's write (FormGuard runs it on AppScope) was refused: " + "; ".join(got))
    if not any("[keep] calls EntrySignature.delete" in f for f in got):
        failed.append(f"not caught: a signature removed in a form's onWritten, which runs on main (faults: {got})")
    form.unlink()
    # A keeper whose file holds no worker function at all is said, not passed in silence.
    got = cmt.images_off_main(tmp, workers={"KeptPhoto": P + "ui/KeptPhoto.kt"})
    if not any("no @WorkerThread function of KeptPhoto" in f for f in got):
        failed.append(f"not caught: a keeper with no worker function (faults: {got})")
    if cmt.images_off_main(ROOT):
        failed.append("the real tree has a picture on the main thread: " + "; ".join(cmt.images_off_main(ROOT)))


def main():
    failed = []
    real = cmt.speech_on_line(ROOT)
    if real:
        failed.append("the real tree has faults: " + "; ".join(real))
    with tempfile.TemporaryDirectory() as d:
        tmp = pathlib.Path(d)
        copy_tree(tmp)
        if all_faults(tmp):
            failed.append("an unchanged copy has faults: " + "; ".join(all_faults(tmp)))
        for name, rel, old, new, says in PLANTS:
            copy_tree(tmp)
            plant(tmp, rel, old, new)
            faults = cmt.speech_on_line(tmp)
            if not any(says in f for f in faults):
                failed.append(f"not caught: {name} (faults: {faults})")
        # A new file that makes its own engine.
        copy_tree(tmp)
        extra = tmp / (P + "ui/NewSpeaker.kt")
        extra.write_text("package x\nclass NewSpeaker(app: android.content.Context) {\n"
                         "    val tts = android.speech.tts.TextToSpeech(app, null)\n}\n", encoding="utf-8")
        if not any("makes a speech engine" in f for f in cmt.speech_on_line(tmp)):
            failed.append("not caught: a new file making its own speech engine")
        # A word in a comment or a string is not a call.
        extra.write_text("package x\n// TextToSpeech(app, null) and t.voices, said in a comment\n"
                         "val words = \"TextToSpeech(app) t.speak(\"\n", encoding="utf-8")
        if cmt.speech_on_line(tmp):
            failed.append("a comment or a string was taken for a call: " + "; ".join(cmt.speech_on_line(tmp)))
        extra.unlink()
        # A timed wait on a thread (L2): a future waited for with a limit, a latch, an executor's awaitTermination.
        waiter = tmp / (P + "ui/Waiter.kt")
        waiter.write_text("package x\nfun ask(f: java.util.concurrent.Future<String>): String {\n"
                          "    return f.get(1500, java.util.concurrent.TimeUnit.MILLISECONDS)\n}\n"
                          "fun hold(l: java.util.concurrent.CountDownLatch) {\n    l.await(15, TimeUnit.SECONDS)\n}\n"
                          "fun stop(e: java.util.concurrent.ExecutorService) {\n    e.awaitTermination(1, TimeUnit.SECONDS)\n}\n"
                          "// f.get(5, TimeUnit.SECONDS) in a comment\nval s = \"x.get(5, TimeUnit.SECONDS)\"\n", encoding="utf-8")
        got = cmt.timed_waits(tmp)
        for fn in ("ask", "hold", "stop"):
            if not any(f"[{fn}] waits on a thread" in f for f in got):
                failed.append(f"not caught: a timed wait in {fn} (faults: {got})")
        if len(got) != 3:
            failed.append("a comment or a string was taken for a timed wait: " + "; ".join(got))
        waiter.unlink()
        # The listed ones are listed: the real tree has no refused timed wait.
        if cmt.timed_waits(ROOT):
            failed.append("the real tree has a refused timed wait: " + "; ".join(cmt.timed_waits(ROOT)))
        # BC-608: a startup preference file on a screen's context, or not warmed, is caught; a comment is not a call.
        for name, rel, old, new, says in PREF_PLANTS:
            copy_tree(tmp)
            plant(tmp, rel, old, new)
            faults = cmt.prefs_on_app_context(tmp)
            if not any(says in f for f in faults):
                failed.append(f"not caught: {name} (faults: {faults})")
        copy_tree(tmp)
        plant(tmp, P + "data/TextSize.kt", "    fun setLevel(",
              "    // context.getSharedPreferences(PREFS) said in a comment\n    fun setLevel(")
        if cmt.prefs_on_app_context(tmp):
            failed.append("a comment was taken for a preference open: " + "; ".join(cmt.prefs_on_app_context(tmp)))
        if cmt.prefs_on_app_context(ROOT):
            failed.append("the real tree opens a startup preference file badly: " + "; ".join(cmt.prefs_on_app_context(ROOT)))
        # BC-610: a file outside the startup list is held too; `app.` passes only where it is bound to the app's context.
        copy_tree(tmp)
        other = tmp / (P + "ui/NewPrefs.kt")
        other.write_text("package x\nfun read(context: android.content.Context) =\n"
                         "    context.getSharedPreferences(\"x\", 0)\n", encoding="utf-8")
        if not any("NewPrefs.kt" in f and "[read]" in f for f in cmt.prefs_on_app_context(tmp)):
            failed.append("not caught: a file outside the startup list opening on its caller's context")
        other.write_text("package x\nfun read(context: android.content.Context): Boolean {\n"
                         "    val app = context.applicationContext\n    return app.getSharedPreferences(\"x\", 0).contains(\"k\")\n}\n",
                         encoding="utf-8")
        if any("NewPrefs.kt" in f for f in cmt.prefs_on_app_context(tmp)):
            failed.append("an `app` bound to the application's context was refused")
        other.write_text("package x\nfun read(app: android.content.Context) =\n    app.getSharedPreferences(\"x\", 0)\n",
                         encoding="utf-8")
        if not any("NewPrefs.kt" in f for f in cmt.prefs_on_app_context(tmp)):
            failed.append("not caught: an `app` that is any context the caller gave")
        other.unlink()
        image_checks(tmp, failed)
        disk_checks(tmp, failed)
        copy_tree(tmp)
        # The older two checks still catch theirs.
        sleeper = tmp / (P + "ui/Sleeper.kt")
        sleeper.write_text("package x\nfun nap() {\n    Thread.sleep(500)\n}\nfun keep(e: android.content.SharedPreferences.Editor) {\n"
                           "    e.commit()\n}\n", encoding="utf-8")
        got = all_faults(tmp)
        if not any("[nap] blocks" in f for f in got):
            failed.append("not caught: a sleep")
        if not any("[keep] commit()" in f for f in got):
            failed.append("not caught: a commit()")
    for f in failed:
        print("FAIL " + f)
    if failed:
        sys.exit(1)
    print(f"test_check_main_thread: OK ({len(PLANTS) + len(PREF_PLANTS) + len(IMAGE_PLANTS) + len(DISK_PLANTS) + 12} planted faults caught; a comment, the real "
          f"tree and a clean copy pass)")


if __name__ == "__main__":
    main()
