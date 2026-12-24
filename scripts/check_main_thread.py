#!/usr/bin/env python3
"""Nothing in app/src/main waits on the main thread's behalf with runBlocking or a sleep (24 Nov 2026, the ANR audit).

  no_blocking_waits (BC-NEW): `runBlocking`, `Thread.sleep` and `SystemClock.sleep` in app/src/main
      are refused unless the file:function is in ALLOWED below, each with the reason it is safe and
      the most hits it may hold. A call that blocks the thread it runs on freezes the screen when that
      thread is the main one (Play Console's ANR: input not answered for 5 s). The justified ones all
      run off the main thread: on Dispatchers.IO, on a thread of their own, or on a worker executor.
      A new one must either go off the main thread without blocking (suspend, withContext) or be
      added here with its reason, so a person reads it once.

  commits_listed (25 Nov 2026, BC-304): every `.commit()` in app/src/main (SharedPreferences.Editor's
      synchronous write, which waits for the disk on the thread it runs on) is in COMMITS below with the
      most it may hold and why it is safe: the callers run it off the main thread, or it must be on disk
      before the next step and runs rarely (once per install, a test helper). A line scan cannot see the
      caller's thread, so a person reads each new one once: either `apply()` (when a lost write costs
      nothing worse than asking again) or off the main thread, or listed here with its reason.

  speech_on_line (2 Dec 2026, the ANR audit's M1, BC-493): every call into the phone's speech engine (its voice list,
      setVoice, speak, stop, shutdown, setSpeechRate/setPitch, its name) and the chime's ringtone is a binder call into
      another process that can wait seconds while it starts. In the files of SPEECH below each must sit in the work
      handed to the file's speech line (`LINE.run { ... }`, or inside the brackets of `LINE.ask( ... )` — its answer,
      after them, runs on main) or in one of the file's helpers, and each helper call must itself be there. Any other
      file of app/src/main that makes a TextToSpeech or gets a ringtone is refused until it does the same and is listed.

  timed_waits (2 Dec 2026, the ANR audit's L2, BC-520): a timed wait that makes the CALLER's thread wait — `future.get(ms, TimeUnit)`,
      `latch.await(n, TimeUnit)`, `queue.poll`/`join`/`tryAcquire` with a TimeUnit, `awaitTermination` — is refused in
      app/src/main unless the file:function is in WAITS below, each with the thread it runs on. A limit written that way
      (the model's 1.5 s limit was planned as `withTimeoutOrNull(1500)` around a worker call and `get`) freezes the
      screen when the caller is the main thread. The way that does not wait on a thread is EngineDeadline.ask
      (ui/EngineDeadline.kt): the caller suspends, a late reading is dropped.

  prefs_on_app_context (2 Dec 2026, the StrictMode watch's preference reads, BC-608; every file since BC-610): in EVERY
      file of app/src/main, every `getSharedPreferences(` is made on the APPLICATION's context
      (`applicationContext.getSharedPreferences(`, `(x.applicationContext ?: x).getSharedPreferences(`, or `app.` where the
      file binds `val app = ....applicationContext`), unless the file:function is in APP_PREFS_OK with its reason. A screen's
      own context checks the shared_prefs folder on the disk the first time each screen asks for each file, on the main
      thread (the watch's first app frame in 442 of 449 cases). And each `*PREFS = "..."` of the files in APP_PREFS — the
      ones read on the way to a first frame (the front door, Home, every screen's BaseActivity steps) — is opened in
      RoshanKhataApp's warmPrefs, on its own thread, before anything else in onCreate: the first read then finds the file
      loaded instead of waiting for the disk.

  images_off_main (2 Dec 2026, the ANR images round, BC-615): a picture made into a file or read from one — every
      `Bitmap.compress(` and `BitmapFactory.decode*(` in app/src/main — is in work handed off the main thread (inside
      `withContext(Dispatchers.IO|Default) { }`, `AppScope.launch/async { }`, a line's `LINE.run { }` / `LINE.ask( )`,
      `Thread( )`, a LatestRender's `compute = { }`, an OffMainPaint's `load = { }` or a form's
      `FormGuard.Pending({ write })`, which FormGuard runs on AppScope) or in a function marked
      `@WorkerThread`, unless the file:function is in PICTURE_WORK below with its callers' thread. And every call to a
      `@WorkerThread` function of the picture keepers in WORKERS (BusinessProfile's QR/signature/stamp/logo, BillPhoto,
      ImageFiles, LogoRename) from another file is in such work or such a function, unless listed in WORKER_CALLS. A
      PNG compress or a decode is tens to hundreds of ms on a low-end phone; written in a click handler or a screen's
      start it held the main thread (the stamp's decode as a PDF opened; the profile's pictures as they were removed).

  disk_off_main (3 Dec 2026, the StrictMode watch's lows, BC-630..BC-633): a function that reads or makes files and is
      marked `@WorkerThread` in DISK_WORKERS (Snapshots.list; PosterActivity's shotFile, which makes its folder;
      PdfPreviewActivity's ownCacheFile, the path check) must stay marked, and every call to it is in work handed off
      the main thread (as images_off_main reads it: withContext(IO|Default), AppScope, a LatestRender's `compute = { }`,
      ...) or in another @WorkerThread function. In the functions of DISK_SCOPES (the screens' own code that used to do
      it inline) no raw file call (`isFile`, `canonicalPath`, `exists()`, `mkdirs()`, `listFiles()`, `length()`,
      `lastModified()`, `cacheDir`, `filesDir`) is outside such work. FIRST_FRAME_READS lists the disk reads kept on the
      main thread on purpose, because they decide a screen's first frame: each must still be where it is listed and
      carry its BC-633 reason in the code, so a moved or removed one is taken off the list, never left to rot.

  A comment line, an import line and a string that only mentions the word are not hits. The function is
  the nearest `fun` above the hit; a hit before any is "<top>".

    python3 scripts/check_main_thread.py         # exit 1 and a line per fault
    python3 scripts/check_main_thread.py --list  # every hit, allowed or not
"""
import pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = "app/src/main"

HIT = re.compile(r"\brunBlocking\b|\bThread\.sleep\b|\bSystemClock\.sleep\b")
COMMIT = re.compile(r"\.commit\(\s*\)")
FUN = re.compile(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*[(<]")

P = "app/src/main/java/com/innovation313/roshankhata/"
# (file, function) -> (most hits, why it is safe)
ALLOWED = {
    (P + "data/Businesses.kt", "delete"):
        (1, "delete() runs on IO (BusinessSwitchActivity launches it on Dispatchers.IO); runBlocking waits there"),
    (P + "data/Businesses.kt", "endSharing"):
        (1, "called from the IO delete/erase paths; waits for the relays' goodbyes with its own 20 s bound"),
    (P + "data/Businesses.kt", "leaveRelays"):
        (1, "same callers as endSharing; withTimeoutOrNull(5 s) inside"),
    (P + "data/PushWake.kt", "within"):
        (1, "runBlocking on the helper's own executor thread; the caller stops waiting at the deadline"),
    (P + "data/LiveRunner.kt", "start"):
        (1, "the news wait's check lambda: runs under runInterruptible on Dispatchers.IO, never on main"),
    (P + "ui/HudhudChirpPlayer.kt", "hold"):
        (1, "the bird call's worker executor holds the track open until it has played; never the main thread"),
    (P + "ui/ReceiptPrinter.kt", "sendNow"):
        (2, "Bluetooth writes paced for a slow printer; documented and called only from the print thread on IO"),
}

# A timed wait on a thread: a Future/latch/queue/thread waited for with a TimeUnit, or an executor's awaitTermination.
TIMED_WAIT = re.compile(r"\.(?:get|await|join|poll|tryAcquire|offer)\([^()]*\bTimeUnit\b|\bawaitTermination\(")
# (file, function) -> (most hits, the thread it waits on and why that is not the main one)
WAITS = {
    (P + "data/PushWake.kt", "within"):
        (1, "Firebase's own background thread (takeCarried/roundNow run from the messaging service's worker, never main); "
            "the work is on an executor of its own and the wait is bounded by `ms`"),
    (P + "data/OkLines.kt", "onFailure"):
        (1, "(the nearest `fun` above the line is the listener's onFailure; the wait is in open()) the live line's "
            "handshake wait, 15 s bound; LiveLines.openLine is reached only from the live runner's own IO "
            "scope (the audit: live sync on its own IO scope)"),
    (P + "data/EraseAll.kt", "wipe"):
        (2, "the erase must see WorkManager's jobs gone before it deletes and restarts; 5 s bound each; its one caller "
            "(BackupActivity) runs it inside withContext(Dispatchers.IO)"),
}

# (file, function) -> (most commit() hits, why it is safe there)
COMMITS = {
    (P + "data/DriveBackup.kt", "backup"):
        (1, "a shop's new number on Drive must be on disk before its file is made there; inside withContext(Dispatchers.IO)"),
    (P + "PaymentVoice.kt", "save"):
        (1, "a payment notice's one-time ticket must be on disk before its form opens (lesson 82); issued on the "
            "listener's Default thread, redeemed on IO (openTicket), cleared on AppScope (setOn) since 25 Nov 2026"),
    (P + "data/Backup.kt", "write"):
        (2, "the backup password and file protection: the next backup must find them; written in BackupActivity's "
            "withContext(Dispatchers.IO) and its result is read (a failure throws)"),
    (P + "data/BookRecovery.kt", "keepAside"):
        (1, "Room's corruption callback, on the thread that opened the damaged book; the note must survive the kill "
            "that often follows; rare"),
    (P + "data/BookRecovery.kt", "recoverIfNeeded"):
        (1, "only after a damaged book was set aside, inside KhataDatabase.get's rebuild (audit 5.3); rare"),
    (P + "data/Businesses.kt", "keep"):
        (1, "every write of the shops' register (the list, the open shop, the highest id), its answer read and a failure thrown "
            "(BC-3361); from create, ensure, rename, delete and switchTo, all off the main thread (AppScope or IO)"),
    (P + "data/DriveBackup.kt", "deviceId"):
        (1, "made once per install, inside the Drive upload's withContext(Dispatchers.IO)"),
    (P + "data/NotebookStore.kt", "delete"):
        (1, "a note is said deleted only once on disk (BC-3152); NotebookActivity calls it inside withContext(Dispatchers.IO)"),
    (P + "data/NotebookStore.kt", "change"):
        (1, "a note is said saved only once on disk (BC-3152); NotebookActivity calls add and edit inside withContext(Dispatchers.IO)"),
    (P + "data/NotebookStore.kt", "restoreFrom"):
        (1, "the restored notebook; Backup.restore runs off the main thread"),
    (P + "data/SetupProgress.kt", "markStarted"):
        (1, "on the main thread, once per install: it must be on disk before the first language is saved, or an "
            "update would take this setup for an old one and skip it"),
    (P + "data/SetupProgress.kt", "markDone"):
        (1, "on the main thread, once per install (Start my khata / Maybe later); a lost 'done' sends the owner back "
            "through the setup"),
    (P + "data/Snapshots.kt", "refreshToday"):
        (1, "from afterSale (AppScope) and beforeLeaving (BusinessSwitchActivity's AppScope); the copy that follows "
            "reads the marker"),
    (P + "data/ViewerMode.kt", "switchOn"):
        (1, "ViewerSync.load on IO; the next line opens the database and must see the role"),
    (P + "data/ViewerMode.kt", "recordCopy"):
        (1, "ViewerSync.load on IO"),
    (P + "data/ViewerMode.kt", "leave"):
        (1, "ViewerSync (IO) and ViewerActivity.leaveNow (AppScope, since 25 Nov 2026)"),
    (P + "data/WarisAndroid.kt", "markHeirCopy"):
        (1, "inside openHeirCopy's withContext(Dispatchers.IO)"),
    (P + "ui/FeatureIntro.kt", "markAllSeen"):
        (1, "a test helper (screen proofs, store pictures); the app's own markSeen uses apply()"),
    (P + "ui/FeatureIntro.kt", "forget"):
        (1, "a test helper (ScreenProofPhoneTest)"),
}


# The preference files read before a screen's first frame (prefs_on_app_context): their getSharedPreferences calls go
# through the application's context, and their PREFS constant is warmed in APP_FILE's warmPrefs.
APP_FILE = P + "RoshanKhataApp.kt"
APP_PREFS = [
    P + "data/Businesses.kt", P + "data/TextSize.kt", P + "data/ScreenSecurity.kt", P + "LanguageActivity.kt",
    P + "ui/HudhudCheck.kt", P + "ui/HudhudSheet.kt", P + "data/ViewerMode.kt", P + "ui/AppLanguage.kt",
    P + "data/UsageLog.kt",
    # BC-611: the front door's and Home's own, and what BaseActivity runs for every screen.
    P + "data/AppLock.kt", P + "data/ThemeMode.kt", P + "data/PrintDigits.kt", P + "data/BusinessProfile.kt",
    P + "data/SetupProgress.kt", P + "data/BalancePrivacy.kt", P + "ui/CoachMarkController.kt", P + "ui/HudhudGreet.kt",
    P + "ui/SealOffer.kt", P + "data/DriveAuth.kt", P + "data/BackupReminder.kt", P + "data/BookRecovery.kt",
    P + "ui/FeatureIntro.kt", P + "MainActivity.kt", P + "ui/AccessUi.kt",
]
# (file, function) -> why a screen's context (or a variable's) is all right there
APP_PREFS_OK = {}
ON_APP = re.compile(r"(?:\bapplicationContext|\.applicationContext\s*\?:\s*\w+\s*\))\s*\.getSharedPreferences\($")
PREFS_CONST = re.compile(r'\b[A-Z_]*PREFS\s*=\s*"([^"]+)"')
APP_BOUND = re.compile(r"\bval\s+app\s*=\s*(?:\w+\.)?applicationContext\b")
ON_APP_VAL = re.compile(r"\bapp\s*\.getSharedPreferences\($")


def prefs_on_app_context(root=ROOT, files=None, app_file=None):
    files = APP_PREFS if files is None else files
    app_file = APP_FILE if app_file is None else app_file
    faults, want = [], []
    for path in sorted((root / SRC).rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        raw = path.read_text(encoding="utf-8", errors="replace")
        text = code_only(raw)
        app_bound = rel == app_file or bool(APP_BOUND.search(text))
        fn = "<top>"
        for n, line in enumerate(text.splitlines(), 1):
            m = FUN.search(line)
            if m:
                fn = m.group(1)
            for c in re.finditer(r"getSharedPreferences\(", line):
                before = line[:c.end()]
                if ON_APP.search(before) or (app_bound and ON_APP_VAL.search(before)) or (rel, fn) in APP_PREFS_OK:
                    continue
                faults.append(f"{rel}:{n} [{fn}] opens a preference file on the caller's own context: a screen's context "
                              f"checks the shared_prefs folder on the disk, on the main thread, the first time each screen "
                              f"asks; use the application's context (applicationContext.getSharedPreferences)")
    for rel in files:
        path = root / rel
        if not path.is_file():
            faults.append(f"{rel}: listed in APP_PREFS but not found; read check_main_thread.py again")
            continue
        raw = path.read_text(encoding="utf-8", errors="replace")
        want += [(rel, c) for c in PREFS_CONST.findall(raw)]
    app = root / app_file
    atext = code_only(app.read_text(encoding="utf-8", errors="replace")) if app.is_file() else ""
    raw_app = app.read_text(encoding="utf-8", errors="replace") if app.is_file() else ""
    warm = fun_span(atext, "warmPrefs")
    if warm is None:
        faults.append(f"{app_file}: no warmPrefs(): the startup preference files are not opened off the main thread")
        return faults
    body = raw_app[warm[0]:warm[1]]
    if "Thread(" not in body:
        faults.append(f"{app_file}: warmPrefs opens the files on the calling thread (the main one): use a Thread of its own")
    on_create = fun_span(atext, "onCreate")
    if on_create is None:
        faults.append(f"{app_file}: no onCreate()")
    else:
        oc = atext[on_create[0]:on_create[1]]
        first_call = re.search(r"\bwarmPrefs\(\)", oc)
        other = re.search(r"\bViewerMode\.init\(", oc)
        if not first_call:
            faults.append(f"{app_file}: onCreate never calls warmPrefs()")
        elif other and other.start() < first_call.start():
            faults.append(f"{app_file}: warmPrefs() comes after the first preference read in onCreate (ViewerMode.init): "
                          f"start the loads first")
    for rel, name in want:
        if f'getSharedPreferences("{name}"' not in body:
            faults.append(f"{rel}: its preference file \"{name}\" is read before a first frame but is not opened in "
                          f"{app_file}'s warmPrefs; its first read waits for the disk on the main thread")
    return faults


# file -> (where the speech code starts, or None for the whole file; the helpers that only the line may call)
SPEECH = {
    P + "ui/HudhudVoice.kt": (None, ["offlineVoices", "planOn"]),
    P + "PaymentVoice.kt": ("class PaymentSpeaker", ["offlineVoice", "urdu", "ring"]),
}

# A call into the engine (or the ringtone service). `t.speak(`: the engine's own speak, not a wrapper of the same name.
ENGINE_CALL = re.compile(r"\.voices\b|\.setVoice\(|\bt\.speak\(|\.stop\(\)|\.shutdown\(\)|\.defaultEngine\b|"
                         r"\.setSpeechRate\(|\.setPitch\(|getRingtone\(|\.play\(\)")
MAKES_ENGINE = re.compile(r"\bTextToSpeech\s*\(|getRingtone\(")


def code_only(text):
    """[text] with comments and string literals blanked (same length, same lines), so only code is read."""
    out, i, n = [], 0, len(text)
    while i < n:
        if text.startswith("/*", i):
            j = text.find("*/", i + 2)
            j = n if j < 0 else j + 2
            out.append(re.sub(r"[^\n]", " ", text[i:j])); i = j
        elif text.startswith("//", i):
            j = text.find("\n", i)
            j = n if j < 0 else j
            out.append(" " * (j - i)); i = j
        elif text[i] == '"':
            j = i + 1
            while j < n and text[j] != '"' and text[j] != "\n":
                j += 2 if text[j] == "\\" else 1
            j = min(j + 1, n)
            out.append('"' + " " * (j - i - 2) + '"' if j - i >= 2 else text[i:j]); i = j
        else:
            out.append(text[i]); i += 1
    return "".join(out)


def closing(text, at):
    """The index just past the bracket that closes the one at [at]."""
    o = text[at]
    c = ")" if o == "(" else "}"
    depth = 0
    for i in range(at, len(text)):
        if text[i] == o:
            depth += 1
        elif text[i] == c:
            depth -= 1
            if depth == 0:
                return i + 1
    return len(text)


def line_work(text):
    """The spans run on the speech line: each LINE.run { ... } and the brackets of each LINE.ask( ... )."""
    spans = []
    for m in re.finditer(r"\bLINE\.run\s*\{", text):
        spans.append((m.end() - 1, closing(text, m.end() - 1)))
    for m in re.finditer(r"\bLINE\.ask\(", text):
        spans.append((m.end() - 1, closing(text, m.end() - 1)))
    return spans


def fun_span(text, name):
    m = re.search(r"\bfun\s+%s\(" % re.escape(name), text)
    if not m:
        return None
    after = closing(text, m.end() - 1)
    brace = text.find("{", after)
    return (m.start(), closing(text, brace)) if brace >= 0 else None


def speech_on_line(root=ROOT, speech=None):
    speech = SPEECH if speech is None else speech
    faults = []
    for path in sorted((root / SRC).rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        raw = path.read_text(encoding="utf-8", errors="replace")
        text = code_only(raw)
        if rel not in speech:
            if MAKES_ENGINE.search(text):
                faults.append(f"{rel} makes a speech engine or gets a ringtone: run its calls on a SpeechLine and list the "
                              f"file in SPEECH (check_main_thread.py)")
            continue
        start_mark, helpers = speech[rel]
        base = text.find(start_mark) if start_mark else 0
        if base < 0:
            faults.append(f"{rel}: '{start_mark}' not found; read SPEECH again")
            continue
        part = text[base:]
        spans = line_work(part)
        for h in helpers:
            sp = fun_span(part, h)
            if sp is None:
                faults.append(f"{rel}: helper {h} not found; read SPEECH again")
            else:
                spans.append(sp)
        if not ENGINE_CALL.search(part):
            faults.append(f"{rel}: no engine call found at all; read SPEECH again")

        def on_line(at):
            return any(a <= at < b for a, b in spans)

        def line_of(at):
            return raw[:base + at].count("\n") + 1

        for m in ENGINE_CALL.finditer(part):
            if not on_line(m.start()):
                faults.append(f"{rel}:{line_of(m.start())} calls the speech engine ({m.group(0)}) off the speech line "
                              f"(binder call on the caller's thread, the main one)")
        for h in helpers:
            for m in re.finditer(r"(?<!fun )\b%s\(" % re.escape(h), part):
                if not on_line(m.start()):
                    faults.append(f"{rel}:{line_of(m.start())} calls {h} (which calls the engine) off the speech line")
    return faults


def code_hits(path, pattern=HIT):
    """(line number, function, text) for each hit that is code: not a comment, an import, or a string."""
    out, fn, in_block = [], "<top>", False
    for n, raw in enumerate(path.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
        line = raw.strip()
        if in_block:
            if "*/" in line:
                in_block = False
            continue
        if line.startswith("/*"):
            if "*/" not in line:
                in_block = True
            continue
        if line.startswith(("//", "*", "import ")):
            continue
        code = re.sub(r'"(?:[^"\\]|\\.)*"', '""', raw)       # strings out
        code = code.split("//")[0]                           # trailing comment out
        m = FUN.search(code)
        if m:
            fn = m.group(1)
        if pattern.search(code):
            out.append((n, fn, line))
    return out


def no_blocking_waits(root=ROOT, listing=False):
    faults, seen = [], {}
    for path in sorted((root / SRC).rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        for n, fn, text in code_hits(path):
            key = (rel, fn)
            seen[key] = seen.get(key, 0) + 1
            if listing:
                print(("allowed " if key in ALLOWED else "REFUSED ") + f"{rel}:{n} [{fn}] {text}")
            if key not in ALLOWED:
                faults.append(f"{rel}:{n} [{fn}] blocks the thread it runs on (runBlocking / sleep): {text}")
            elif seen[key] > ALLOWED[key][0]:
                faults.append(f"{rel}:{n} [{fn}] a further blocking wait beyond the {ALLOWED[key][0]} allowed: {text}")
    return faults


def timed_waits(root=ROOT, listing=False):
    faults, seen = [], {}
    for path in sorted((root / SRC).rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        for n, fn, text in code_hits(path, TIMED_WAIT):
            key = (rel, fn)
            seen[key] = seen.get(key, 0) + 1
            if listing:
                print(("allowed " if key in WAITS else "REFUSED ") + f"{rel}:{n} [{fn}] {text}")
            if key not in WAITS:
                faults.append(f"{rel}:{n} [{fn}] waits on a thread with a time limit (get/await/join with a TimeUnit): "
                              f"a caller on the main thread would freeze; suspend instead (EngineDeadline) or list it in "
                              f"WAITS with the thread it runs on: {text}")
            elif seen[key] > WAITS[key][0]:
                faults.append(f"{rel}:{n} [{fn}] a further timed wait beyond the {WAITS[key][0]} allowed: {text}")
    return faults


def commits_listed(root=ROOT, listing=False):
    faults, seen = [], {}
    for path in sorted((root / SRC).rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        for n, fn, text in code_hits(path, COMMIT):
            key = (rel, fn)
            seen[key] = seen.get(key, 0) + 1
            if listing:
                print(("allowed " if key in COMMITS else "REFUSED ") + f"{rel}:{n} [{fn}] {text}")
            if key not in COMMITS:
                faults.append(f"{rel}:{n} [{fn}] commit() waits for the disk on its thread; apply(), move it off the "
                              f"main thread, or list it in COMMITS with its reason: {text}")
            elif seen[key] > COMMITS[key][0]:
                faults.append(f"{rel}:{n} [{fn}] a further commit() beyond the {COMMITS[key][0]} allowed: {text}")
    return faults


# images_off_main: a picture encoded or decoded.
PICTURE = re.compile(r"\.compress\(\s*(?:android\.graphics\.)?Bitmap\.CompressFormat\b|\bBitmapFactory\.decode\w*\(")
# Work handed off the main thread: the brace or bracket that opens it ends each match.
OFF_MAIN = re.compile(r"\bwithContext\(\s*(?:kotlinx\.coroutines\.)?Dispatchers\.(?:IO|Default)\s*\)\s*\{|"
                      r"\bAppScope\.(?:launch|async)\s*(?:\([^()]*\)\s*)?\{|\bLINE\.run\s*\{|\bLINE\.ask(?:<[^>]*>)?\(|"
                      r"\bThread\s*\(|\bcompute\s*=\s*\{|\bload\s*=\s*\{|"
                      # A form's Save hands its write to FormGuard, which runs it on AppScope (its first lambda only).
                      r"\bFormGuard\.Pending\(\s*\{")
WORKER_MARK = re.compile(r"@(?:androidx\.annotation\.)?WorkerThread\b")
# The picture keepers: object name -> its file. Their @WorkerThread functions are read from the file itself.
WORKERS = {
    "BusinessProfile": P + "data/BusinessProfile.kt",
    "BillPhoto": P + "data/BillPhoto.kt",
    "ImageFiles": P + "ui/ImageFiles.kt",
    "LogoRename": P + "LogoMakerActivity.kt",
    # BC-625..627: the customer's photo and an entry's signature.
    "PartyPhoto": P + "data/PartyPhoto.kt",
    "EntrySignature": P + "data/EntrySignature.kt",
}
# (file, function) -> (most hits, the thread its callers run it on): a compress/decode outside handed-off work.
PICTURE_WORK = {
    (P + "PosterActivity.kt", "loadPhoto"):
        (1, "called only inside onCreate's withContext(Dispatchers.IO) (the poster's own photo)"),
    (P + "data/PdfBranding.kt", "logo"):
        (1, "PdfExport's page drawing, inside the screens' withContext(Dispatchers.IO); decoded once, then kept"),
    (P + "data/PhotoDecode.kt", "readWhole"):
        (2, "from the picture keepers' saves (BillPhoto, BusinessProfile, PartyPhoto — worker threads), "
            "ImageCropActivity's and BillOcr's withContext(Dispatchers.IO)"),
}
# (file, function) -> (most calls, why the caller is off the main thread): a keeper's worker function called outside
# handed-off work. A PDF is drawn by these functions only inside the screens' withContext(Dispatchers.IO).
WORKER_CALLS = {
    (P + "data/PdfExport.kt", "render"):
        (1, "the statement's page drawing, inside the screens' withContext(Dispatchers.IO) (buildStatement)"),
    (P + "data/PdfExport.kt", "balanceInk"):
        (1, "(the nearest fun above is a local helper; the call is buildStatement's own, read once for every pass) "
            "inside the screens' withContext(Dispatchers.IO)"),
    (P + "data/InvoicePdfExport.kt", "buildThermalReceipt"):
        (4, "a PDF build, inside the screens' withContext(Dispatchers.IO)"),
    (P + "data/InvoiceTemplateKit.kt", "drawDocumentSeal"):
        (1, "the documents' seal, drawn inside PDF builds and EntryDetailActivity.withSeal, all inside "
            "withContext(Dispatchers.IO)"),
    (P + "data/InvoiceTemplateKit.kt", "drawHeaderBand"):
        (1, "an invoice's page, inside the PDF build's withContext(Dispatchers.IO)"),
    (P + "data/InvoiceTemplateKit.kt", "totalRow"):
        (1, "(the nearest fun above is a local helper of the invoice's totals) inside the PDF build on IO"),
    (P + "data/InvoiceTemplateKit.kt", "drawTermsAndSignature"):
        (1, "an invoice's page, inside the PDF build's withContext(Dispatchers.IO)"),
    (P + "data/InspectorReport.kt", "stroke"):
        (1, "(the nearest fun above is a local Paint helper) the stock register's PDF build, inside withContext(IO)"),
    (P + "ui/ShopSheet.kt", "paintLogo"):
        (1, "the branch for a screen with no lifecycle of its own (none of the app's); the app's screens load "
            "through OffMainPaint's load = { }"),
}


def _spans(text):
    out = []
    for m in OFF_MAIN.finditer(text):
        out.append((m.end() - 1, closing(text, m.end() - 1)))
    return out


def _fun_at(text, at):
    """(name, marked @WorkerThread) of the nearest `fun` above [at]."""
    last = None
    for m in FUN.finditer(text, 0, at):
        last = m
    if last is None:
        return "<top>", False
    line_start = text.rfind("\n", 0, last.start()) + 1
    if WORKER_MARK.search(text[line_start:last.start()]):
        return last.group(1), True
    # The annotation lines just above the fun (only annotations and blank lines between).
    i = line_start
    while i > 0:
        prev_start = text.rfind("\n", 0, i - 1) + 1
        line = text[prev_start:i - 1].strip()
        if not line:
            i = prev_start
            continue
        if not line.startswith("@"):
            break
        if WORKER_MARK.search(line):
            return last.group(1), True
        i = prev_start
    return last.group(1), False


def worker_functions(root, rel):
    """The names of the functions marked @WorkerThread in [rel]."""
    path = root / rel
    if not path.is_file():
        return None
    text = code_only(path.read_text(encoding="utf-8", errors="replace"))
    names = set()
    for m in FUN.finditer(text):
        name, marked = _fun_at(text, m.end())
        if marked:
            names.add(name)
    return names


def images_off_main(root=ROOT, workers=None, picture_work=None, worker_calls=None, listing=False):
    workers = WORKERS if workers is None else workers
    picture_work = PICTURE_WORK if picture_work is None else picture_work
    worker_calls = WORKER_CALLS if worker_calls is None else worker_calls
    faults, seen_pic, seen_call = [], {}, {}
    names = {}
    for owner, rel in workers.items():
        found = worker_functions(root, rel)
        if not found:
            faults.append(f"{rel}: no @WorkerThread function of {owner} found; read WORKERS (check_main_thread.py) again")
            continue
        names[owner] = (rel, found)
    call = None
    if names:
        call = re.compile(r"\b(%s)\.(\w+)\(" % "|".join(re.escape(o) for o in names))
    for path in sorted((root / SRC).rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        raw = path.read_text(encoding="utf-8", errors="replace")
        text = code_only(raw)
        spans = _spans(text)

        def off(at):
            return any(a <= at < b for a, b in spans)

        for m in PICTURE.finditer(text):
            if off(m.start()):
                continue
            fn, marked = _fun_at(text, m.start())
            if marked:
                continue
            key = (rel, fn)
            seen_pic[key] = seen_pic.get(key, 0) + 1
            n = raw[:m.start()].count("\n") + 1
            if listing:
                print(("allowed " if key in picture_work else "REFUSED ") + f"{rel}:{n} [{fn}] {m.group(0)}")
            if key not in picture_work:
                faults.append(f"{rel}:{n} [{fn}] encodes or decodes a picture ({m.group(0)}) outside work handed off the "
                              f"main thread: move it into withContext(Dispatchers.IO) / AppScope / ImageFiles.LINE, mark "
                              f"the function @WorkerThread and call it there, or list it in PICTURE_WORK with its callers' thread")
            elif seen_pic[key] > picture_work[key][0]:
                faults.append(f"{rel}:{n} [{fn}] a further picture encode/decode beyond the {picture_work[key][0]} allowed")
        if call is None:
            continue
        for m in call.finditer(text):
            owner, fn_called = m.group(1), m.group(2)
            own_rel, worker_names = names[owner]
            if rel == own_rel or fn_called not in worker_names or off(m.start()):
                continue
            fn, marked = _fun_at(text, m.start())
            if marked:
                continue
            key = (rel, fn)
            seen_call[key] = seen_call.get(key, 0) + 1
            n = raw[:m.start()].count("\n") + 1
            if listing:
                print(("allowed " if key in worker_calls else "REFUSED ") + f"{rel}:{n} [{fn}] {owner}.{fn_called}(")
            if key not in worker_calls:
                faults.append(f"{rel}:{n} [{fn}] calls {owner}.{fn_called} (@WorkerThread: a file read or written, a "
                              f"picture decoded or compressed) outside work handed off the main thread; run it in "
                              f"withContext(Dispatchers.IO), on AppScope (a save that must finish), or list it in "
                              f"WORKER_CALLS with the caller's thread")
            elif seen_call[key] > worker_calls[key][0]:
                faults.append(f"{rel}:{n} [{fn}] a further call to a picture keeper's worker function beyond the "
                              f"{worker_calls[key][0]} allowed")
    return faults


# disk_off_main: file -> the @WorkerThread functions in it that read or make files (they must stay marked).
DISK_WORKERS = {
    P + "data/Snapshots.kt": ["list"],
    P + "PosterActivity.kt": ["shotFile"],
    P + "PdfPreviewActivity.kt": ["ownCacheFile"],
}
# Objects whose DISK_WORKERS functions other files call qualified (`Snapshots.list(`).
DISK_OWNERS = {"Snapshots": P + "data/Snapshots.kt"}
# (file, function): screen code that did file work inline; none of it outside work handed off the main thread.
DISK_SCOPES = [
    (P + "PdfPreviewActivity.kt", "onCreate"),
    (P + "SnapshotsActivity.kt", "refresh"),
    (P + "PosterActivity.kt", "heroShot"),
]
DISK_CALL = re.compile(r"\.(?:isFile|isDirectory|canonicalPath|canonicalFile)\b|"
                       r"\.(?:exists|mkdirs|mkdir|listFiles|length|lastModified)\(\)|\bcacheDir\b|\bfilesDir\b")
# (file, function) -> (the read's own code, why a disk read stays on the main thread there: it decides the first frame).
FIRST_FRAME_READS = {
    (P + "BusinessCardActivity.kt", "onCreate"):
        ("val prefs = applicationContext.getSharedPreferences(",
         "the card's language, boxes, switches and design are the first frame; the file's first open in the process "
         "(1 case in the watch); the fix that keeps the frame is RoshanKhataApp's warmPrefs"),
    (P + "data/InvoiceFeatureSettings.kt", "prefs"):
        ("(context.applicationContext ?: context).getSharedPreferences(",
         "the invoice editor's Due date and More options are on its first frame or not; the file's first open "
         "(1 case); the fix that keeps the frame is RoshanKhataApp's warmPrefs"),
}


def disk_off_main(root=ROOT, workers=None, owners=None, scopes=None, first_frame=None):
    workers = DISK_WORKERS if workers is None else workers
    owners = DISK_OWNERS if owners is None else owners
    scopes = DISK_SCOPES if scopes is None else scopes
    first_frame = FIRST_FRAME_READS if first_frame is None else first_frame
    faults = []
    texts = {}

    def read(rel):
        if rel not in texts:
            path = root / rel
            raw = path.read_text(encoding="utf-8", errors="replace") if path.is_file() else None
            texts[rel] = (raw, code_only(raw) if raw is not None else None)
        return texts[rel]

    def check_call(rel, raw, text, spans, at, what):
        if any(a <= at < b for a, b in spans):
            return
        fn, marked = _fun_at(text, at)
        if marked:
            return
        n = raw[:at].count("\n") + 1
        faults.append(f"{rel}:{n} [{fn}] calls {what} (@WorkerThread: it reads or makes files) outside work handed off "
                      f"the main thread; call it inside withContext(Dispatchers.IO), a LatestRender's compute = {{ }}, "
                      f"or from another @WorkerThread function")

    for rel, names in workers.items():
        raw, text = read(rel)
        if raw is None:
            faults.append(f"{rel}: listed in DISK_WORKERS but not found; read check_main_thread.py again")
            continue
        marked = worker_functions(root, rel) or set()
        for name in names:
            if not re.search(r"\bfun\s+%s\(" % re.escape(name), text):
                faults.append(f"{rel}: {name} not found; read DISK_WORKERS again")
            elif name not in marked:
                faults.append(f"{rel}: {name} reads or makes files but is not marked @WorkerThread: a caller on the "
                              f"main thread would not be caught")
        # The file's own calls (a private helper is called unqualified).
        spans = _spans(text)
        for name in names:
            for m in re.finditer(r"(?<![\w.])%s\(" % re.escape(name), text):
                if re.search(r"\bfun\s+$", text[max(0, m.start() - 12):m.start()]):
                    continue
                check_call(rel, raw, text, spans, m.start(), name)
    call = re.compile(r"\b(%s)\.(\w+)\(" % "|".join(re.escape(o) for o in owners)) if owners else None
    if call is not None:
        for path in sorted((root / SRC).rglob("*.kt")):
            rel = path.relative_to(root).as_posix()
            raw, text = read(rel)
            spans = None
            for m in call.finditer(text):
                own = owners[m.group(1)]
                if rel == own or m.group(2) not in workers.get(own, []):
                    continue
                if spans is None:
                    spans = _spans(text)
                check_call(rel, raw, text, spans, m.start(), f"{m.group(1)}.{m.group(2)}")
    for rel, fn in scopes:
        raw, text = read(rel)
        span = fun_span(text, fn) if text is not None else None
        if span is None:
            faults.append(f"{rel}: {fn} not found; read DISK_SCOPES again")
            continue
        spans = _spans(text)
        for m in DISK_CALL.finditer(text, span[0], span[1]):
            if any(a <= m.start() < b for a, b in spans):
                continue
            n = raw[:m.start()].count("\n") + 1
            faults.append(f"{rel}:{n} [{fn}] touches the disk ({m.group(0).strip('.')}) on the main thread: move it into "
                          f"the IO work beside it (the StrictMode watch's class, BC-630..BC-632)")
    for (rel, fn), (needle, why) in first_frame.items():
        raw, text = read(rel)
        span = fun_span(text, fn) if text is not None else None
        if span is None:
            faults.append(f"{rel}: {fn} not found; take it out of FIRST_FRAME_READS or read it again")
            continue
        if needle not in text[span[0]:span[1]]:
            faults.append(f"{rel} [{fn}]: its first-frame read is gone; take it out of FIRST_FRAME_READS")
        if "BC-633" not in raw[span[0]:span[1]]:
            faults.append(f"{rel} [{fn}]: a disk read kept on the main thread must say why in the code (BC-633): {why}")
    return faults


def main():
    listing = "--list" in sys.argv
    faults = (no_blocking_waits(listing=listing) + timed_waits(listing=listing) + commits_listed(listing=listing)
              + speech_on_line() + prefs_on_app_context() + images_off_main(listing=listing) + disk_off_main())
    for f in faults:
        print("FAIL " + f)
    if faults:
        sys.exit(1)
    print("main thread: every runBlocking, sleep and commit() in app/src/main is an allowed one, with its reason; "
          "every timed wait on a thread is a listed one; every speech engine call is on its speech line; the startup preference files are opened on the app's context "
          "and warmed off the main thread; every picture encode/decode and every picture keeper's worker call is off the main thread; the file helpers of "
          "DISK_WORKERS are called off it, and the disk reads kept on it are listed with their reason")


if __name__ == "__main__":
    main()
