#!/usr/bin/env python3
"""Self-test of check_main_thread.py (2 Dec 2026, the ANR audit's M1): the real tree passes, and each planted fault —
a speech engine call moved back to the main thread, a helper that calls the engine called off the line, an engine call
put in an answer (which runs on main), a new file making its own engine, a sleep, a commit(), a startup preference file
opened on a screen's own context or left out of the app's warm-up (BC-608) — is caught. Works on a copy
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
FILES = [P + "ui/HudhudVoice.kt", P + "PaymentVoice.kt", P + "ui/SpeechLine.kt"] + cmt.APP_PREFS + [cmt.APP_FILE]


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
            + cmt.prefs_on_app_context(tmp))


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
    print(f"test_check_main_thread: OK ({len(PLANTS) + len(PREF_PLANTS) + 8} planted faults caught; a comment, the real "
          f"tree and a clean copy pass)")


if __name__ == "__main__":
    main()
