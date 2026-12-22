"""Guards of the 22 Dec 2026 audit round, run by check_repo_guards.py (one entry point, one Strings step).

Workflows
  merge_gate_jobs_have_full_history (RK-062): a job that runs merge_gate.sh or the v2_exam tests checks out the whole history;
      with one commit the bank provenance test fails, and the Play bundle could not be built at all.
  release_is_archived_by_version (RK-063), aab_requires_device_run (RK-064), version_name_moves (RK-075): the Play workflow keeps
      every release on its own tag, asks for green Strings and On-device runs of the same commit, and compares versionName.
  write_token_runs_no_gradle (RK-037): a job that may write the repository's contents checks nothing out and runs no Gradle,
      Python or emulator: a poisoned library must not be able to replace a release.
  every_workflow_names_permissions (RK-037): no workflow falls back on the repository's default token.
  desktop_release_has_sha256, version_json_is_last (RK-037, RK-072): the MSI's hash is published; version.json goes up last.

Code (by names and brackets, as the other guards: what a helper does elsewhere is not followed)
  no_system_button_words (RK-110): android.R.string has no Roman Urdu.
  balances_say_their_side (RK-009): Format.money drops the sign, so a balance beside no word of who owes whom reads as a debt
      both ways. Places where a heading or the row's list already says it are counted in SIDE_SAID_ELSEWHERE; more is a fault.
      Format.customerBalance (a bare minus) has no caller.
  no_sign_outside_the_seal (RK-120): a + or minus joined on to Format.moneyLtr stands outside its left-to-right seal.
  no_zero_width_in_a_column (RK-148): layout_width 0dp in a vertical LinearLayout draws nothing.
  writes_are_caught (RK-051, RK-052): a DAO write inside lifecycleScope.launch, or a page's plain rememberCoroutineScope(),
      with no catch in it: a full disk ends the app, and Back cancels the write. AppScope, FormGuard, rememberSaveScope.
  compose_dialogs_get_the_keyboard (RK-208): a ComposeView put in a dialog is followed by FormFocus.allowKeyboard.
  type_change_has_its_own_write (RK-078): no screen hands a changed isCustomer to updateParty.
  gated_screens_wait_for_the_pin (H4-01): a screen in AccessUi.SCREENS opens no dialog and no sign-in from onCreate, onStart or
      onResume outside AccessUi.whenAllowed; a tap's own listener is a tap.

    python3 scripts/repo_guards_round3.py --self-test   # each guard on a planted fault
"""
import functools
import os
import pathlib
import re
import sys
import tempfile
import xml.etree.ElementTree as ET

import yaml

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_hudhud_readonly as ro  # noqa: E402  (code_only: comments and strings blanked, places kept; dao_writes)

ROOT = pathlib.Path(__file__).resolve().parent.parent
APP = "app/src/main/java"
DESK = "desktop/src/main/kotlin"
SHARED = "shared/src/jvmSharedMain/kotlin"
KHATA = "/com/innovation313/roshankhata/"
code_only = functools.lru_cache(maxsize=None)(ro.code_only)   # each file is read by several guards


# ---------------------------------------------------------------- workflows

def workflows(root):
    for p in sorted((root / ".github/workflows").glob("*.yml")):
        yield p.name, yaml.safe_load(p.read_text(encoding="utf-8")) or {}


def steps(job):
    return job.get("steps") or []


def merge_gate_jobs_have_full_history(root=ROOT):
    faults = []
    for wf, doc in workflows(root):
        for name, job in (doc.get("jobs") or {}).items():
            if not any(re.search(r"merge_gate\.sh|v2_exam", str(s.get("run", ""))) for s in steps(job)):
                continue
            for s in steps(job):
                if str(s.get("uses", "")).startswith("actions/checkout@") and str((s.get("with") or {}).get("fetch-depth")) != "0":
                    faults.append("%s job %s runs the merge gate on a shallow checkout: fetch-depth: 0 (RK-062)" % (wf, name))
    return faults


def play_workflow(root):
    p = root / ".github/workflows/aab.yml"
    doc = yaml.safe_load(p.read_text(encoding="utf-8"))
    return {n: [str(s.get("run", "")) for s in steps(j)] for n, j in doc["jobs"].items()}


def release_is_archived_by_version(root=ROOT):
    text = "\n".join(play_workflow(root).get("publish", []))
    if "play-v$CODE" in text and "gh release create" in text and "sha256sum" in text:
        return []
    return ["aab.yml's publish job keeps no copy of the release on its own play-v<versionCode> tag with its hashes (RK-063)"]


def aab_requires_device_run(root=ROOT):
    runs = play_workflow(root).get("aab", [])
    asked = [i for i, r in enumerate(runs) if "instrumented.yml" in r and "strings.yml" in r and "status=success" in r and "GITHUB_SHA" in r]
    built = [i for i, r in enumerate(runs) if "bundleRelease" in r]
    if asked and built and asked[0] < built[0]:
        return []
    return ["aab.yml builds the bundle without first asking for green Strings and On-device runs of the same commit (RK-064)"]


def version_name_moves(root=ROOT):
    if any("last_name" in r and "versionName is still" in r for r in play_workflow(root).get("aab", [])):
        return []
    return ["aab.yml does not refuse a new versionCode under the last release's versionName (RK-075)"]


def write_token_runs_no_gradle(root=ROOT):
    faults = []
    for wf, doc in workflows(root):
        top = doc.get("permissions")
        for name, job in (doc.get("jobs") or {}).items():
            perm = job.get("permissions", top)
            if perm != "write-all" and not (isinstance(perm, dict) and perm.get("contents") == "write"):
                continue
            for s in steps(job):
                uses, run = str(s.get("uses", "")), str(s.get("run", ""))
                if re.match(r"actions/checkout@|gradle/|reactivecircus/", uses) or re.search(r"\b(gradlew?|python3?|pip3?|npm|scripts/)\b", run):
                    faults.append("%s job %s may write releases and also runs '%s': build in a contents: read job and hand the "
                                  "result over (RK-037)" % (wf, name, s.get("name") or uses))
    return faults


def every_workflow_names_permissions(root=ROOT):
    return ["%s names no permissions: it runs with the repository's default token (contents: read is enough for most)" % wf
            for wf, doc in workflows(root)
            if "permissions" not in doc and any("permissions" not in j for j in (doc.get("jobs") or {}).values())]


def desktop_publish(root):
    doc = yaml.safe_load((root / ".github/workflows/desktop.yml").read_text(encoding="utf-8"))
    return "\n".join(str(s.get("run", "")) for s in steps(doc["jobs"]["publish"]))


def desktop_release_has_sha256(root=ROOT):
    text = desktop_publish(root)
    if re.search(r'\\?"sha256\\?": *\\?"%s', text) and "SHA-256 of RoshanKhata-Windows-test.msi" in text:
        return []
    return ["desktop.yml publishes the unsigned MSI without its SHA-256 in version.json and the notes (RK-037)"]


def version_json_is_last(root=ROOT):
    sent = [(m.start(), m.group(0)) for m in re.finditer(
        r"^\s*(?:if \[.*?then )?(?:gh release upload desktop-test|put|gh release edit)\s[^\n|]*", desktop_publish(root), re.M)]
    if sent and "version.json" in sent[-1][1] and sum("version.json" in s for _, s in sent) == 1:
        return []
    return ["desktop.yml: version.json is not the last thing put on the release, so an app can be told of a build that is not there (RK-072)"]


# ---------------------------------------------------------------- code

def kotlin(root, *bases):
    for base in bases:
        for p in sorted((root / base).rglob("*.kt")):
            yield p, p.read_text(encoding="utf-8").replace("\r\n", "\n")


def line_of(text, pos):
    return text.count("\n", 0, pos) + 1


def uncommented(text):
    """Comments blanked, strings kept, places kept."""
    blank = code_only(text)
    out = list(text)
    i = 0
    while i < len(text):
        if blank[i] == " " and text.startswith(("//", "/*"), i):
            end = text.find("\n", i) if text.startswith("//", i) else text.find("*/", i) + 2
            end = len(text) if end < 2 else end
            for k in range(i, end):
                if out[k] != "\n":
                    out[k] = " "
            i = end
        elif blank[i] == " " and text[i] in "\"'":
            quote = '"""' if text.startswith('"""', i) else text[i]
            j = i + len(quote)
            while j < len(text) and not text.startswith(quote, j):
                j += 2 if text[j] == "\\" and quote != '"""' else 1
            i = j + len(quote)
        else:
            i += 1
    return "".join(out)


def closing(code, i, pair="{}"):
    """The place after the bracket that closes the one at [i]."""
    depth = 0
    for k in range(i, len(code)):
        depth += (code[k] == pair[0]) - (code[k] == pair[1])
        if depth == 0:
            return k + 1
    return len(code)


def no_system_button_words(root=ROOT):
    return ["%s:%d uses the phone's own word (android.R.string): R.string.ok / R.string.cancel (RK-110)"
            % (p.relative_to(root), line_of(code, m.start()))
            for p, text in kotlin(root, APP) for code in [code_only(text)] for m in re.finditer(r"\bandroid\.R\.string\b", code)]


# A balance printed with no word of its side on the same line, where the page says the side another way. File: (how many, why).
SIDE_SAID_ELSEWHERE = {
    "RecycleBinActivity.kt": (1, "the bin's row, inside its owed-to-me / I-owe sentence"),
    "BinAdapter.kt": (1, "the same sentence"),
    "FollowUpActivity.kt": (1, "the follow-up list holds only people who owe"),
    "FollowUpAdapter.kt": (1, "the same list"),
    "FollowUpPane.kt": (1, "the same list on the computer"),
    "ReminderText.kt": (1, "a reminder goes only to one who owes"),
    "AgingScreen.kt": (1, "dues by age: what is owed to the shop"),
    "AgingPane.kt": (2, "the same page on the computer"),
    "PartyDetailActivity.kt": (3, "the clear-in-full button, the pay sheet and the credit limit are offered only to one who owes"),
    "PdfExport.kt": (2, "the closing box draws its side word on the line under the figure"),
    "Main.kt": (1, "the credit-limit warning: what he owes already"),
}
SIDE = re.compile(r"side|owe|you_will|youWill|advance|isPositive|isNegative|signed", re.I)


def balances_say_their_side(root=ROOT):
    faults = []
    for p, text in kotlin(root, APP, DESK, SHARED):
        if p.name == "Format.kt" or p.name.startswith(("Hudhud", "Answer")):
            continue
        code = code_only(text)
        for m in re.finditer(r"(?<!fun )\bcustomerBalance\s*\(", code):
            faults.append("%s:%d prints a bare minus for a customer who owes: customerBalanceBare and the word of balanceSideWord "
                          "(RK-009)" % (p.relative_to(root), line_of(code, m.start())))
        bare = []
        for m in re.finditer(r"\bFormat\.money(?:Ltr)?\(", code):
            inside = code[m.end():closing(code, m.end() - 1, "()")]
            n = line_of(code, m.start())
            # abs() is written by somebody who says the side himself; points are not a debt.
            if re.search(r"balance\b", inside, re.I) and not re.search(r"\babs\(|points", inside) \
                    and not SIDE.search("\n".join(text.split("\n")[max(0, n - 2):n])):
                bare.append(n)
        allowed = SIDE_SAID_ELSEWHERE.get(p.name, (0, ""))[0]
        if len(bare) > allowed:
            faults.append("%s prints a balance without saying who owes whom (lines %s, %d allowed): add the word of balanceSideWord, or "
                          "name the file in SIDE_SAID_ELSEWHERE with where the page says it (RK-009)"
                          % (p.relative_to(root), ", ".join(map(str, bare)), allowed))
    return faults


SIGN = r"(?:\+|-|−|\\u2212|–)"


def no_sign_outside_the_seal(root=ROOT):
    joined = re.compile(r'"[^"\n]*%s ?"\s*\)?\s*(?:else\s*""\s*\)\s*)?\+\s*(?:[\w.]*\.)?moneyLtr\(|"[^"\n]*%s ?\$\{(?:[\w.]*\.)?moneyLtr\(' % (SIGN, SIGN))
    faults = []
    for p, text in kotlin(root, APP, DESK, SHARED):
        if p.name.startswith(("Hudhud", "Answer")):   # AnswerBook.money: batch H's own
            continue
        code = uncommented(text)
        for m in joined.finditer(code):
            faults.append("%s:%d puts a sign outside Format.moneyLtr's left-to-right seal, so an Urdu line can draw it on the far side: "
                          "Format.ltr(sign + Format.money(x)) (RK-120)" % (p.relative_to(root), line_of(code, m.start())))
    return faults


A = "{http://schemas.android.com/apk/res/android}"


def no_zero_width_in_a_column(root=ROOT):
    faults = []
    for p in sorted((root / "app/src/main/res").glob("layout*/*.xml")):
        for column in ET.parse(p).getroot().iter("LinearLayout"):
            if column.get(A + "orientation") != "vertical":
                continue
            for child in column:
                if re.fullmatch(r"0(\.0)?(dp|dip|px)", child.get(A + "layout_width", "")):
                    faults.append("%s: %s has layout_width 0dp in a vertical LinearLayout, so it is never seen (RK-148)"
                                  % (p.relative_to(root), child.get(A + "id") or child.tag))
    return faults


CAUGHT = re.compile(r"\bcatch\s*\(|\brunCatching\b|\bAppScope\b|\bFormGuard\b|\bCoroutineExceptionHandler\b")


def writes_are_caught(root=ROOT, writes=None):
    writes = (ro.dao_writes() if writes is None else writes) - {"log", "insertAudit", "insertAuditRow"}
    write = re.compile(r"\b(?:dao\w*|khataDao\(\)|ledgerDao\(\))\s*\.\s*(%s)\s*\(" % "|".join(sorted(map(re.escape, writes))))
    faults = []
    for p, text in kotlin(root, APP, DESK):
        code = code_only(text)
        if DESK in str(p.relative_to(root)):
            names = set(re.findall(r"\bval\s+(\w+)\s*=\s*rememberCoroutineScope\s*\(", code))
            say = "a page's plain rememberCoroutineScope(): rememberSaveScope() (RK-051)"
        else:
            names = {"lifecycleScope"}
            say = "lifecycleScope with no catch: AppScope, or FormGuard (RK-052)"
        if not names:
            continue
        for m in re.finditer(r"\b(?:%s)\s*\.\s*launch\b\s*(?:\([^()]*(?:\([^()]*\)[^()]*)*\))?\s*\{" % "|".join(sorted(names)), code):
            body = code[m.end() - 1:closing(code, m.end() - 1)]
            w = write.search(body)
            if w and not CAUGHT.search(body):
                faults.append("%s:%d writes the book (%s) on %s" % (p.relative_to(root), line_of(code, m.end() - 1 + w.start()), w.group(1), say))
    return faults


def compose_dialogs_get_the_keyboard(root=ROOT):
    faults = []
    for p, text in kotlin(root, APP):
        code = code_only(text)
        for m in re.finditer(r"\bval\s+(\w+)\s*=\s*(?:[\w.]+\.)?ComposeView\s*\(", code):
            # From the view to the end of the function it is made in: the next declaration at a member's indent.
            end = re.compile(r"\n {4}(?:\w+ )*fun\b").search(code, m.end())
            rest = code[m.end():end.start() if end else len(code)]
            if re.search(r"\.setView\(\s*%s\b" % m.group(1), rest) and "allowKeyboard" not in rest:
                faults.append("%s:%d puts a Compose form in a dialog without FormFocus.allowKeyboard: its boxes never get the keyboard "
                              "(RK-208)" % (p.relative_to(root), line_of(code, m.start())))
    return faults


def type_change_has_its_own_write(root=ROOT):
    faults = []
    for p, text in kotlin(root, APP, DESK):
        if p.name == "ViewerDao.kt":
            continue
        code = code_only(text)
        for m in re.finditer(r"\bupdateParty\s*\(", code):
            before = code[max(0, m.start() - 4000):closing(code, m.end() - 1, "()")]
            desk = DESK in str(p.relative_to(root))
            if desk or re.search(r"\bisCustomer\s*=(?!=)", before[before.rfind("\n    }\n") + 1:]):
                faults.append("%s:%d hands a whole edited party to updateParty: a supplier made a customer must go through "
                              "changePartyType, or closed days' cash grows; use editParty (RK-078)" % (p.relative_to(root), line_of(code, m.start())))
    return faults


def gated_screens_wait_for_the_pin(root=ROOT):
    table = (root / (APP + KHATA + "ui/AccessUi.kt")).read_text(encoding="utf-8").split("private val SCREENS = mapOf(", 1)[1].split("\n    )", 1)[0]
    faults = []
    starts = re.compile(r"\b(connectDrive|startSignIn|MaterialAlertDialogBuilder|AlertDialog\.Builder|BottomSheetDialog|FeatureIntro\.show)\s*\(|\bDriveAuth\.\w*[sS]ignIn\w*\s*\(")
    held = re.compile(r"(?:\bset\w*Listener|\bwhenAllowed|\bregisterForActivityResult|\bdoAfterTextChanged|\baddCallback)\b\s*(?:\([^{}]*\))?\s*(?:\w+@)?\{")
    for screen in re.findall(r'"(\w+)" to Access\.Permission', table):
        p = root / (APP + KHATA + screen + ".kt")
        if not p.is_file():
            continue
        code = code_only(p.read_text(encoding="utf-8"))
        for f in re.finditer(r"\boverride fun (onCreate|onStart|onResume|onPostCreate)\s*\([^)]*\)\s*\{", code):
            end = closing(code, f.end() - 1)
            body = code[f.end():end]
            while (h := held.search(body)):
                stop = closing(body, h.end() - 1)
                body = body[:h.start()] + re.sub(r"[^\n]", " ", body[h.start():stop]) + body[stop:]
            for m in starts.finditer(body):
                faults.append("%s:%d opens something from %s before the PIN is answered: AccessUi.whenAllowed(this) { } (H4-01)"
                              % (p.relative_to(root), line_of(code, f.end() + m.start()), f.group(1)))
    return faults


GUARDS = [merge_gate_jobs_have_full_history, release_is_archived_by_version, aab_requires_device_run, version_name_moves,
          write_token_runs_no_gradle, every_workflow_names_permissions, desktop_release_has_sha256, version_json_is_last,
          no_system_button_words, balances_say_their_side, no_sign_outside_the_seal, no_zero_width_in_a_column, writes_are_caught,
          compose_dialogs_get_the_keyboard, type_change_has_its_own_write, gated_screens_wait_for_the_pin]


def faults(root=ROOT):
    return [f for g in GUARDS for f in g(root)]


# ---------------------------------------------------------------- self-test

def self_test():
    here = {n: (ROOT / ".github/workflows" / n).read_text(encoding="utf-8") for n in ("aab.yml", "desktop.yml")}
    gate = 'private val SCREENS = mapOf(\n        "BackupActivity" to Access.Permission.BACKUP\n    )\n'
    column = '<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android" android:orientation="%s"><Button android:layout_width="0dp"/></LinearLayout>'

    def tried(guard, files, **kw):
        with tempfile.TemporaryDirectory() as d:
            root = pathlib.Path(d)
            for rel, text in {APP + KHATA + "ui/AccessUi.kt": gate, **files}.items():
                (root / rel).parent.mkdir(parents=True, exist_ok=True)
                (root / rel).write_text(text, encoding="utf-8")
            return len(guard(root, **kw))

    def wf(name, text):
        return {".github/workflows/" + name: text}

    def phone(body, name="XActivity"):
        return {APP + KHATA + name + ".kt": "class X {\n    fun f() {\n        %s\n    }\n}\n" % body}

    def desk(body):
        return {DESK + KHATA + "desktop/XPane.kt": "fun f() {\n    %s\n}\n" % body}

    def cut(name, old, new=""):
        assert old in here[name], (name, old)
        return wf(name, here[name].replace(old, new))

    job = "permissions:\n  contents: read\njobs:\n  a:\n    permissions:\n      contents: %s\n    steps:\n      - %s\n"
    w = {"insertCash", "updateParty"}
    #        guard, a file that must pass, files that must each give a fault
    cases = [
        (merge_gate_jobs_have_full_history, wf("aab.yml", here["aab.yml"]), [cut("aab.yml", "fetch-depth: 0", "fetch-depth: 1")], {}),
        (release_is_archived_by_version, wf("aab.yml", here["aab.yml"]), [cut("aab.yml", "play-v$CODE", "play")], {}),
        (aab_requires_device_run, wf("aab.yml", here["aab.yml"]), [cut("aab.yml", '"instrumented.yml|', '"other.yml|')], {}),
        (version_name_moves, wf("aab.yml", here["aab.yml"]), [cut("aab.yml", "versionName is still", "")], {}),
        (write_token_runs_no_gradle, wf("x.yml", job % ("read", "run: gradle build")),
         [wf("x.yml", job % ("write", "run: gradle build")), wf("x.yml", job % ("write", "uses: actions/checkout@v5")),
          wf("x.yml", job % ("write", "run: python3 scripts/a.py"))], {}),
        (every_workflow_names_permissions, wf("x.yml", job % ("read", "run: ls")), [wf("x.yml", "jobs:\n  a:\n    steps:\n      - run: ls\n")], {}),
        (desktop_release_has_sha256, wf("desktop.yml", here["desktop.yml"]), [cut("desktop.yml", ', "sha256": "%s"'), cut("desktop.yml", "SHA-256 of RoshanKhata-Windows-test.msi")], {}),
        (version_json_is_last, wf("desktop.yml", here["desktop.yml"]),
         [cut("desktop.yml", "          msi_sum=$(", "          put version.json\n          msi_sum=$("), cut("desktop.yml", "put version.json ||", "true ||")], {}),
        (no_system_button_words, phone("a(R.string.ok) // android.R.string.ok"), [phone("a(android.R.string.ok)")], {}),
        (balances_say_their_side, phone("t = Format.customerBalanceBare(p.balance) + word(balanceSideWord(p.balance)); u = you_will_get + Format.money(p.balance)"),
         [phone("t = Format.customerBalance(p.balance)"), phone('t = Format.moneyLtr(row.runningBalance)'), desk("Text(Format.money(m.balance))"),
          phone("a(Format.money(p.balance))\nb(Format.money(q.balance))", "FollowUpActivity")], {}),
        (no_sign_outside_the_seal, phone('t = Format.ltr("+" + Format.money(x)) + " " + Format.moneyLtr(y)'),
         [phone('t = "+" + Format.moneyLtr(x)'), phone('t = (if (a) "+" else "\\u2212") + Format.moneyLtr(x)'), phone('t = "−${Format.moneyLtr(x)}"'),
          phone('t = (if (a) "+" else "") + com.x.Format.moneyLtr(x)')], {}),
        (no_zero_width_in_a_column, {"app/src/main/res/layout/a.xml": column % "horizontal"}, [{"app/src/main/res/layout/a.xml": column % "vertical"}], {}),
        (writes_are_caught, {**phone("AppScope.launch { dao.insertCash(a) }\nlifecycleScope.launch { try { dao.insertCash(a) } catch (e: Exception) { } }\nlifecycleScope.launch { dao.read() }"),
                             **desk("val s = rememberSaveScope()\n    s.launch { dao.insertCash(a) }")},
         [phone("lifecycleScope.launch { withContext(IO) { dao.insertCash(a) } }"), phone("lifecycleScope.launch(Dispatchers.IO) { KhataDatabase.get(this).khataDao().insertCash(a) }"),
          desk("val s = rememberCoroutineScope()\n    s.launch { dao.insertCash(a) }")], {"writes": w}),
        (compose_dialogs_get_the_keyboard, phone("val view = ComposeView(this)\n        val d = B(this).setView(view).show()\n        FormFocus.allowKeyboard(d)"),
         [phone("val view = ComposeView(this)\n        val d = B(this).setView(view).show()")], {}),
        (type_change_has_its_own_write, {**phone("dao.updateParty(p.copy(creditLimit = 5.0))"), **desk("dao.editParty(a, b)")},
         [phone("val q = p.copy(isCustomer = true)\n        dao.updateParty(q)"), desk("dao.updateParty(p)")], {}),
    ]
    for guard, good, bads, kw in cases:
        assert tried(guard, good, **kw) == 0, "%s refuses what is right" % guard.__name__
        for bad in bads:
            assert tried(guard, bad, **kw) > 0, "%s misses a planted fault: %s" % (guard.__name__, str(bad)[:200])
    made = {APP + KHATA + "BackupActivity.kt": "class BackupActivity {\n    override fun onCreate(b: Bundle?) {\n        %s\n    }\n}\n"}
    for body, want in (("AccessUi.whenAllowed(this) { afterIntro { connectDrive() } }", 0), ("btn.setOnClickListener { connectDrive() }", 0),
                       ("afterIntro { connectDrive() }", 1), ("MaterialAlertDialogBuilder(this).show()", 1)):
        assert tried(gated_screens_wait_for_the_pin, {k: v % body for k, v in made.items()}) == want, body
    assert {c[0] for c in cases} | {gated_screens_wait_for_the_pin} == set(GUARDS), "a guard has no planted fault"
    print("repo guards of 22 Dec 2026, self-test: OK (%d guards)" % len(GUARDS))


if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]:
        self_test()
    else:
        found = faults(pathlib.Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else ROOT)
        print("\n".join("FAIL " + f for f in found) or "repo guards of 22 Dec 2026: OK")
        sys.exit(1 if found else 0)
