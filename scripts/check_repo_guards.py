#!/usr/bin/env python3
"""Three guards that had a fix and no test (17 Nov 2026, the register's NONE rows).

  publish_jobs_hold_no_secrets (BC-192): a job that publishes a GitHub release (softprops'
      action, `gh release create/upload/edit`) may see no secret but the GITHUB_TOKEN. Signing
      keys and the Firebase file live in the build job; the publish job only takes its artifact.
      A release step added back into a job that holds secrets fails here.
  no_tracked_ignored_files (BC-195): no file git still tracks matches .gitignore (a .pyc left
      tracked was rewritten by every local run). `git ls-files -ci --exclude-standard` is empty.
  shown_bitmaps_never_recycled (BC-235): a bitmap a view was given (setImageBitmap) is never
      recycled by hand, in the same function or, for a field of the screen, anywhere in the file.
      A list row, a pager page or a fading dialog may draw it once more, and a recycled bitmap a
      view still draws ends the app ("Canvas: trying to use a recycled bitmap", Play, 4 Nov 2026,
      the poster's design pager). Let it go to the collector. By name only: an alias (old = shown)
      is not followed, so the rule is also written beside each such place.
  left_margins_name_their_side (BC-237): a view laid over a picture by the picture's own left is
      placed through ui/PlaceAt.params, which hangs it from LEFT | TOP. A FrameLayout hangs a child
      with no gravity from its START, the right edge in an Urdu, Sindhi, Arabic or Farsi window, and
      then never reads leftMargin: the posters' live 3D hero stood beside its place on the owner's
      Urdu phone (19 Nov 2026). No other file of the app sets leftMargin (or rightMargin) in code;
      a start or end margin, which turns with the language on purpose, is not a left margin.
  csv_reads_are_decoded (BC-225): every CsvImport.parse / ProductCsv.parse in the app and the
      computer reads text that CsvImport.decode made from the file's bytes (UTF-16 by its mark,
      UTF-8, else Windows-1252: Excel's "CSV (Comma delimited)"), never readText() or a reader
      that assumes UTF-8.

  test_names_are_jvm_names (BC-287): a test written as a backtick name may hold none of
      : . ; [ ] / < > and backslash — the JVM refuses them in a method name and the module's tests do not
      compile (lesson 38). It slipped through on 25 Nov 2026 ("the first-use question: ...") and
      the Windows and Android builds both failed at :desktop:compileTestKotlin.

  gradle_cache_on_except_release (BC-290): every workflow that sets up Gradle keeps its dependency
      cache on (cache-read-only for anything but main and kmp-* pushes), except aab.yml, the Play
      bundle, which is built from fresh downloads. With the cache off every run fetched every jar
      from Maven Central, and Sonatype's rate limit (429) failed the Android build twice on 25 Nov 2026.

  windows_cancel_asks_first (BC-292): on the computer every Cancel that closes a form is a CancelButton, which asks
      "Discard what you typed?" when the form holds typing, as the phone's FormGuard does (the owner's yes, 25 Nov
      2026). Only two Cancels are plain buttons, by name: the entry form's "put the line back" and the Cancel of the
      discard question itself (AskDialog).

  The sixteen guards of the 22 Dec 2026 audit round (release workflows, balances without their side, writes nobody catches and
      others) stand in repo_guards_round3.py, each with its planted fault, and run from here.

    python3 scripts/check_repo_guards.py         # exit 1 and a line per fault
"""
import os, pathlib, re, subprocess, sys

import yaml

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import repo_guards_round3  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent.parent
PUBLISH = re.compile(r"softprops/action-gh-release|\bgh release (create|upload|edit)\b")
SECRET = re.compile(r"secrets\.([A-Za-z0-9_]+)")


def publish_jobs_hold_no_secrets():
    faults = []
    for wf in sorted((ROOT / ".github/workflows").glob("*.yml")):
        doc = yaml.safe_load(wf.read_text()) or {}
        for name, job in (doc.get("jobs") or {}).items():
            text = yaml.safe_dump(job)
            if not PUBLISH.search(text):
                continue
            held = sorted(set(SECRET.findall(text)) - {"GITHUB_TOKEN"})
            if held:
                faults.append("%s job %s publishes a release and holds %s: publish from a job that only "
                              "takes the build's artifact" % (wf.name, name, ", ".join(held)))
    return faults


def no_tracked_ignored_files():
    out = subprocess.run(["git", "ls-files", "-ci", "--exclude-standard"], cwd=ROOT,
                         capture_output=True, text=True, check=True).stdout.split()
    return ["%s is tracked though .gitignore ignores it: git rm --cached it" % f for f in out]


CSV_PARSE = re.compile(r"\b(CsvImport|ProductCsv)\.parse\s*\(")


def csv_reads_are_decoded():
    faults = []
    for base in ("app/src/main", "desktop/src/main"):
        for p in sorted((ROOT / base).rglob("*.kt")):
            lines = p.read_text().splitlines()
            for i, line in enumerate(lines):
                if not CSV_PARSE.search(line):
                    continue
                near = "\n".join(lines[max(0, i - 12):i + 1])
                if "CsvImport.decode(" not in near:
                    faults.append("%s:%d parses CSV text that CsvImport.decode did not make" %
                                  (p.relative_to(ROOT), i + 1))
    return faults


SHOWN = re.compile(r"\bsetImageBitmap\(([^)]*)\)")
WORD = re.compile(r"[A-Za-z_][A-Za-z0-9_]*")
FIELD = re.compile(r"^ {4}(?:private |internal |protected )?(?:val|var) ([A-Za-z_][A-Za-z0-9_]*)")
FUN = re.compile(r"^\s*(?:private |internal |override |protected |public |inline |suspend )*fun\b")
NOT_NAMES = {"null", "it", "this", "true", "false", "as", "let", "also", "get", "set"}


def shown_bitmaps_never_recycled(root=ROOT):
    faults = []
    for p in sorted((root / "app/src/main").rglob("*.kt")):
        lines = p.read_text().splitlines()
        shown_lines = [i for i, l in enumerate(lines) if SHOWN.search(l)]
        if not shown_lines:
            continue
        fields = {m.group(1) for l in lines for m in [FIELD.match(l)] if m}
        starts = [i for i, l in enumerate(lines) if FUN.match(l)] + [len(lines)]

        def fun_of(i):
            begun = [s for s in starts if s <= i]
            return begun[-1] if begun else 0

        local, everywhere = {}, set()
        for i in shown_lines:
            for arg in SHOWN.findall(lines[i]):
                names = set(WORD.findall(arg)) - NOT_NAMES
                local.setdefault(fun_of(i), set()).update(names)
                everywhere |= names & fields
        for i, l in enumerate(lines):
            if "recycle()" not in l:
                continue
            words = set(WORD.findall(l))
            hit = (words & local.get(fun_of(i), set())) | (words & everywhere)
            if hit:
                faults.append("%s:%d recycles %s, a bitmap a view was given: let it go to the collector" %
                              (p.relative_to(root), i + 1, ", ".join(sorted(hit))))
    return faults


SIDE_MARGIN = re.compile(r"\b(leftMargin|rightMargin)\s*=[^=]")
PLACE_AT = "app/src/main/java/com/innovation313/roshankhata/ui/PlaceAt.kt"


def left_margins_name_their_side(root=ROOT):
    faults = []
    for p in sorted((root / "app/src/main").rglob("*.kt")):
        rel = str(p.relative_to(root))
        if rel == PLACE_AT:
            continue
        for i, l in enumerate(p.read_text().splitlines()):
            code = l.split("//")[0]
            if code.lstrip().startswith("*"):
                continue
            m = SIDE_MARGIN.search(code)
            if m:
                faults.append("%s:%d sets %s in code: place the view with PlaceAt.params (hung from LEFT | TOP), "
                              "or it stands beside its place in a right-to-left window" % (rel, i + 1, m.group(1)))
    if not (root / PLACE_AT).exists() or "Gravity.LEFT" not in (root / PLACE_AT).read_text():
        faults.append("%s must hang its view from Gravity.LEFT" % PLACE_AT)
    return faults


TEST_NAME = re.compile(r"fun\s+`([^`]+)`")
JVM_REFUSED = re.compile(r"[:.;\[\]/<>\\]")


def test_names_are_jvm_names(root=ROOT):
    faults = []
    for base in ("app/src/test", "app/src/androidTest", "shared/src", "desktop/src/test"):
        for p in sorted((root / base).rglob("*.kt")):
            for i, l in enumerate(p.read_text().splitlines()):
                for m in TEST_NAME.finditer(l):
                    bad = JVM_REFUSED.search(m.group(1))
                    if bad:
                        faults.append("%s:%d a test name holds '%s', which the JVM refuses in a method name"
                                      % (p.relative_to(root), i + 1, bad.group(0)))
    return faults


RELEASE_UNCACHED = {"aab.yml"}


def gradle_cache_on_except_release(root=ROOT):
    faults = []
    for p in sorted((root / ".github/workflows").glob("*.yml")):
        jobs = (yaml.safe_load(p.read_text()) or {}).get("jobs") or {}
        for name, job in jobs.items():
            for step in job.get("steps") or []:
                if "setup-gradle" not in str(step.get("uses", "")):
                    continue
                off = str((step.get("with") or {}).get("cache-disabled", "false")).lower() == "true"
                if p.name in RELEASE_UNCACHED and not off:
                    faults.append("%s job %s: the Play bundle must be built with the Gradle cache off" % (p.name, name))
                if p.name not in RELEASE_UNCACHED and off:
                    faults.append("%s job %s turns the Gradle cache off: every run then downloads every jar from "
                                  "Maven Central, which answers 429 (keep cache-read-only for other branches)" % (p.name, name))
    return faults


PLAIN_CANCEL_OK = {("EntryEditor.kt", "goods.putBack()"), ("Fluent.kt", "onDismiss, kind = ButtonKind.STANDARD)"),
                   ("Fluent.kt", "guardedClose(onClick)")}  # the last is CancelButton's own body


def windows_cancel_asks_first(root=ROOT):
    faults = []
    for p in sorted((root / "desktop/src/main/kotlin").rglob("*.kt")):
        for i, l in enumerate(p.read_text().splitlines()):
            if "FluentButton(word(W.cancel)" not in l:
                continue
            if any(p.name == f and mark in l for f, mark in PLAIN_CANCEL_OK):
                continue
            faults.append("%s:%d a Cancel that closes a form is a CancelButton, so typing is never thrown away unasked"
                          % (p.relative_to(root), i + 1))
    return faults


# BC-1210 (15 Dec 2026): a merge left conflict markers in a tracked document (docs/training-window-checkpoint.md) and
# nothing caught it. No tracked text file may hold a line that starts with a conflict marker.
CONFLICT = re.compile(r"^(<{7}|>{7}) |^={7}$")


def no_conflict_markers(root=ROOT):
    faults = []
    out = subprocess.run(["git", "ls-files"], cwd=root, capture_output=True, text=True).stdout.split()
    for rel in out:
        p = root / rel
        if p.suffix not in (".kt", ".kts", ".md", ".tsv", ".txt", ".py", ".sh", ".yml", ".xml", ".json", ".csv"):
            continue
        try:
            lines = p.read_text(encoding="utf-8").splitlines()
        except (UnicodeDecodeError, FileNotFoundError):
            continue
        for i, l in enumerate(lines):
            if CONFLICT.match(l):
                faults.append("%s:%d a merge conflict marker is left in the file" % (rel, i + 1))
    return faults


# BC-306 (25 Nov 2026): grouping or matching the whole book for duplicates is work in proportion to the book; on a
# screen's thread it stalls the window (an ANR on the phone). The whole-book calls run inside a withContext on a
# background dispatcher (an enclosing block, braces matched); matchExisting (per keystroke) is replaced by DuplicateDetector.Index.
WHOLE_BOOK_DUP = re.compile(r"DuplicateDetector\.(find|Index)\(")


BACKGROUND = re.compile(r"withContext\(Dispatchers\.(Default|IO)\)")


def inside_background(lines, i, col):
    """True when the call at lines[i][col] sits inside a block opened on a line holding withContext(Dispatchers.X):
    walks back over the code, matching braces, and looks at each block that is still open at the call."""
    if BACKGROUND.search(lines[i][:col]):
        return True
    depth = 0
    for j in range(i, max(-1, i - 60), -1):
        code = lines[j].split("//")[0]
        if j == i:
            code = code[:col]
        for ch in reversed(code):
            if ch == "}":
                depth += 1
            elif ch == "{":
                if depth == 0:
                    if BACKGROUND.search(code):
                        return True
                    if re.search(r"\bfun\s", code):
                        return False
                else:
                    depth -= 1
    return False


def duplicates_off_the_screen_thread(root=ROOT):
    faults = []
    for base in ("app/src/main", "desktop/src/main"):
        for p in sorted((root / base).rglob("*.kt")):
            lines = p.read_text().splitlines()
            for i, l in enumerate(lines):
                code = l.split("//")[0]
                if code.lstrip().startswith("*"):
                    continue
                rel = p.relative_to(root)
                if "DuplicateDetector.matchExisting(" in code:
                    faults.append("%s:%d calls matchExisting, which normalises the whole book per call: build a "
                                  "DuplicateDetector.Index once, off the screen's thread" % (rel, i + 1))
                m = WHOLE_BOOK_DUP.search(code)
                if m and "Index(emptyList())" not in code and not inside_background(lines, i, m.start()):
                    faults.append("%s:%d groups or indexes the whole book for duplicates outside an enclosing "
                                  "withContext(Dispatchers.Default) block" % (rel, i + 1))
    return faults


# BC-305 (25 Nov 2026): the payment-voice screen asks the system about ten binder questions (notification access,
# packages, installers, SMS and dialer apps). In onResume on the main thread they stalled the screen; every one is
# asked inside a withContext(Dispatchers.IO) block now, and stays so.
PAYMENT_VOICE_SCREEN = "app/src/main/java/com/innovation313/roshankhata/PaymentVoiceActivity.kt"
BINDER_ASKS = re.compile(r"PaymentVoice\.(hasAccess|installed|fromPlay|seen|settleDefaults)\(|(?<!fun )installedFromPlay\(")


def payment_voice_asks_off_main(root=ROOT):
    faults = []
    p = root / PAYMENT_VOICE_SCREEN
    if not p.exists():
        return ["%s is missing" % PAYMENT_VOICE_SCREEN]
    lines = p.read_text().splitlines()
    for i, l in enumerate(lines):
        code = l.split("//")[0]
        m = BINDER_ASKS.search(code)
        if m and not inside_background(lines, i, m.start()):
            faults.append("%s:%d asks the system (a binder call) outside a withContext(Dispatchers.IO) block"
                          % (PAYMENT_VOICE_SCREEN, i + 1))
    return faults


# BC-299 (25 Nov 2026): a day's last moment written as its start + 24 hours - 1 is an hour wrong on a day the clocks
# move (23 or 25 hours long). The calendar decides: DaySpans.calendarDay(t).second - 1.
FIXED_DAY_END = re.compile(r"\+\s*(24L?\s*\*\s*60\s*\*\s*60\s*\*\s*1000L?|86_?400_?000L?)\s*-\s*1\b")


def day_ends_by_the_calendar(root=ROOT):
    faults = []
    for base in ("app/src/main", "desktop/src/main", "shared/src/jvmSharedMain"):
        for p in sorted((root / base).rglob("*.kt")):
            for i, l in enumerate(p.read_text().splitlines()):
                code = l.split("//")[0]
                if FIXED_DAY_END.search(code):
                    faults.append("%s:%d ends a day at its start + 24 hours - 1: use DaySpans.calendarDay(t).second - 1"
                                  % (p.relative_to(root), i + 1))
    return faults


# BC-301 (25 Nov 2026): a zero test written as a literal half paisa (0.004 / 0.005) is wrong for every other coin: a dinar's
# 0.004 reads as nothing, a rupiah's 0.3 as money. Kotlin code asks the money contract (Money.halfCoin, isZero,
# isPositive). Left alone: Money.kt itself, comments, Room's SQL text (it cannot call Kotlin), a price ratio. The
# assistant's answer files wait in HALF_COIN_WAITING until their round ends (a file listed here must still hold one).
HALF_COIN_LITERAL = re.compile(r"(?<![\w.])-?0\.00[45](?![\d\w])")
HALF_COIN_WAITING = set()


def zero_tests_by_the_money_contract(root=ROOT):
    faults = []
    for base in ("app/src/main/java", "desktop/src/main", "shared/src/jvmSharedMain"):
        for p in sorted((root / base).rglob("*.kt")):
            if p.name == "Money.kt" or p.name in HALF_COIN_WAITING:
                continue
            in_sql = False
            for i, l in enumerate(p.read_text().splitlines()):
                quotes = l.count('"""')
                code = l.split("//")[0] if "://" not in l else l
                stripped = code.lstrip()
                sql_line = in_sql or quotes or ('"' in code and re.search(r"ABS\(|SUM\(|HAVING|SELECT|WHERE", code))
                if quotes % 2 == 1:
                    in_sql = not in_sql
                if sql_line or stripped.startswith("*") or stripped.startswith("/*") or "shelf * 0.0005" in code:
                    continue
                if HALF_COIN_LITERAL.search(code):
                    faults.append("%s:%d tests money against a literal half paisa: use Money.halfCoin / isZero / isPositive"
                                  % (p.relative_to(root), i + 1))
    return faults


# BC-302 (25 Nov 2026): Robolectric fetches its Android jars from Maven Central while the tests run, outside Gradle's
# cache, and a 429 failed whole test classes. A workflow that runs the phone's unit tests caches them, except the
# Play bundle's (it builds from nothing on purpose, BC-290).
def robolectric_jars_cached(root=ROOT):
    faults = []
    for p in sorted((root / ".github/workflows").glob("*.yml")):
        if p.name == "aab.yml":
            continue
        text = p.read_text()
        if "testDebugUnitTest" in text and "~/.m2/repository/org/robolectric" not in text:
            faults.append("%s runs the phone's unit tests without caching Robolectric's jars (~/.m2/repository/org/robolectric)"
                          % p.relative_to(root))
    return faults


# BC-307 (25 Nov 2026): the owner's real shop name and village stood in test data and comments of this public repository
# (lesson 80). The phrases are kept here only as SHA-256 fingerprints of two lower-case words, so the guard itself names
# nothing; a two-word run in any tracked text file that hashes to one of them fails. CLAUDE.md is left out: it records
# the 31 Oct decision in its own words.
OWN_PHRASES = {"e6ddc0e6e3b76c4e", "41e3d19c6c3665c7", "e5c715e3751f8ee5", "8df7991edb45fa72"}


def no_real_shop_names(root=ROOT):
    import hashlib, subprocess
    faults = []
    files = subprocess.run(["git", "ls-files"], cwd=root, capture_output=True, text=True).stdout.split()
    for rel in files:
        if rel == "CLAUDE.md" or not rel.endswith((".kt", ".kts", ".py", ".tsv", ".xml", ".md", ".json", ".yml", ".html", ".js", ".php", ".txt")):
            continue
        try:
            words = re.findall(r"[a-z]+", (root / rel).read_text(errors="ignore").lower())
        except OSError:
            continue
        for a, b in zip(words, words[1:]):
            if hashlib.sha256((a + " " + b).encode()).hexdigest()[:16] in OWN_PHRASES:
                faults.append("%s names the owner's real shop or village (lesson 80): use an invented name" % rel)
                break
    return faults


def kotlin_daemon_has_its_heap(root=ROOT):
    """BC-1304: the Kotlin compile daemon has a heap of its own (CI ran out of memory in :desktop:compileKotlin)."""
    text = (root / "gradle.properties").read_text(encoding="utf-8")
    if not re.search(r"(?m)^kotlin\.daemon\.jvmargs=.*-Xmx\d+[mg]", text):
        return ["gradle.properties: kotlin.daemon.jvmargs with an -Xmx is missing (BC-1304)"]
    return []


def main():
    faults = (publish_jobs_hold_no_secrets() + no_tracked_ignored_files() + csv_reads_are_decoded()
              + shown_bitmaps_never_recycled() + left_margins_name_their_side() + test_names_are_jvm_names()
              + gradle_cache_on_except_release()
              + windows_cancel_asks_first() + duplicates_off_the_screen_thread()
              + payment_voice_asks_off_main() + day_ends_by_the_calendar()
              + zero_tests_by_the_money_contract()
              + robolectric_jars_cached()
              + no_real_shop_names() + no_conflict_markers() + kotlin_daemon_has_its_heap()
              + repo_guards_round3.faults(ROOT))
    for f in faults:
        print("FAIL " + f)
    if faults:
        sys.exit(1)
    print("repo guards: release jobs hold no secrets, nothing ignored is tracked, every CSV read is decoded, "
          "no bitmap a view was given is recycled, every left margin names its side, every test name is a JVM name, the Gradle cache is on except for the Play bundle, every Windows Cancel asks first, the duplicate scan and the payment-voice screen's system questions run off the main thread, every day ends by the calendar, every zero test asks the money contract, Robolectric's jars are cached, no real shop name is written, no merge conflict marker is left, the Kotlin daemon has its own heap, and the %d guards of 22 Dec 2026 hold" % len(repo_guards_round3.GUARDS))


if __name__ == "__main__":
    main()
