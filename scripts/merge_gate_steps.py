#!/usr/bin/env python3
"""The local merge gate: every python/bash check CI's Strings job runs, plus the extras below (BC-1455, D1 round 3).

Twice a merge lost time because CI's Strings job runs about 40 checks (every `run:` line of .github/workflows/strings.yml)
that the local merge gate did not. This reads strings.yml itself, so a check added there is run here with no second list to
keep. It never skips silently: a command that needs a secret, the network, an install or Gradle is printed as SKIPPED with
the reason. Run it through scripts/merge_gate.sh (same arguments):

    scripts/merge_gate.sh              # every step, 900 s each
    scripts/merge_gate.sh --fast       # without `hudhud_cycle.sh --self-test` (the slow one)
    scripts/merge_gate.sh --list       # print the steps, run nothing
    scripts/merge_gate.sh --timeout 300
    scripts/merge_gate.sh --help       # this text

Time: --fast is about 2.5 minutes (measured 116 s before the extras below, 150 s after), the full run adds the
training-cycle self-test (about 4 minutes) and, only after an engine change, the review sweep (4-6 minutes more).

One line per step: OK / FAIL / TIMEOUT / SKIPPED, seconds, the command. A failing step's last lines follow its line. Exit 0
when no step failed, 1 when one did, 2 on a usage error or when the workflow yielded no runnable step (a parser that finds
nothing must not pass). Standard library only; no network; steps run one after another from the repository root.

Extra steps (not in strings.yml, or in it under another spelling; a duplicate of a workflow command is not run twice):
  - python3 -I scripts/shared_harness/patch_gates.py --check
  - python3 -I scripts/hudhud_version_parts.py --check (CI runs it only inside the slow cycle self-test, which --fast skips: a push went red, 23 Dec 2026)
  - the v2 exam builder's and the v2 bake-off's unit tests (strings.yml runs them too; kept here so removing them from the
    workflow cannot drop them from the gate)
  - no KhataDao method without a caller (scripts/check_dao_callers.py, H1-10): the list of 22 Dec 2026 may only get shorter
  - no new "24 hours x N" day arithmetic (scripts/check_day_arithmetic.py, H3): each file's count may only go down
  - docs/bug-classes.tsv ends with a newline (an appended row once got glued to the last row; Track F, 19 Dec 2026).
  - the hosting relay (web/relay, PHP) against scripts/test_relay.py on a local server, a few seconds; needs php, else SKIPPED (BC-1570 b)
  - the review sweep no-flip guard, FULL gate only (scripts/review_sweep_check.py): when the engine, the sense or the sweep's corpus
    differ from the recorded baseline it compiles the engine and reads about 10,000 sentences (4-6 minutes) and fails on a changed money
    draft; when nothing differs it says so in a second. --fast lists it SKIPPED (BC-1570 a)

Steps read from OTHER workflows (OTHER_WORKFLOW_STEPS: only the named, plain python/bash steps, never a whole file, because
those files also publish, sign and upload; a step that vanished from its workflow is a FAIL, not a silent skip):
  - build.yml: the visibility check (no public signature names an internal type), a few seconds
  - khata-web.yml: scripts/test_khata_web.sh (the customer page's PHP server and view.js; needs php and node, else SKIPPED)

Run SEPARATELY (heavy, not in this gate; the lead runs them when the files they cover changed):
  - the shared Kotlin harness and the type check: bash scripts/shared_harness/run.sh (about 2,100 tests; the gate only
    checks its file lists)
  - the training-cycle self-test (left out by --fast, run by the full gate)
  - the Cloudflare Worker's and Supabase's relay tests (cloud-worker.yml, relays.yml's Supabase job: they need wrangler / Deno and a
    Postgres), the APK checks (check_16kb.py, check_phone_pack.py --bundle: need an APK or AAB)
  - the five frozen sets' floors are the harness's (above), not the sweep's: the sweep is a wide net over invented sentences

What a green gate does NOT cover is printed at the end of every run (Gradle desktopTest, app testDebugUnitTest and the
golden answers, instrumented/emulator tests, real devices; and: read GitHub CI after every push, BC-1561).
"""
import os
import pathlib
import re
import shlex
import shutil
import signal
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parent.parent
WORKFLOW = ROOT / ".github/workflows/strings.yml"
REGISTER = ROOT / "docs/bug-classes.tsv"
DEFAULT_TIMEOUT = 900
RUNNABLE = {"python3", "python", "bash", "sh"}
FAST_SKIPS = ("hudhud_cycle.sh --self-test",)
EXTRA_COMMANDS = [
    ("Calibration gates match decide (extra)", "python3 -I scripts/shared_harness/patch_gates.py --check"),
    ("Every assistant file is in the version list (extra)", "python3 -I scripts/hudhud_version_parts.py --check"),
    ("The v2 exam builder's tests (extra)", "python3 -I -m unittest discover -s scripts/experiments/v2_exam"),
    ("The v2 bake-off's tests (extra)", "python3 -I -m unittest discover -s scripts/experiments/v2_bakeoff"),
    ("No KhataDao method without a caller: self-test (extra)", "python3 -I scripts/check_dao_callers.py --self-test"),
    ("No KhataDao method without a caller (extra)", "python3 -I scripts/check_dao_callers.py"),
    ("No new 24-hour day arithmetic: self-test (extra)", "python3 -I scripts/check_day_arithmetic.py --self-test"),
    ("No new 24-hour day arithmetic (extra)", "python3 -I scripts/check_day_arithmetic.py"),
    ("Day arithmetic and data-flow words: planted faults (extra)", "python3 -I scripts/test_day_and_flow_checks.py"),
]
# (label, command, tools it needs on PATH, full gate only). BC-1570: a guard that needs a tool this machine may lack is SKIPPED with the
# reason, and one that is slow (the review sweep compiles the engine) runs only in the full gate; both are printed, never dropped.
EXTRA_GUARDS = [
    ("The hosting relay answers as the app expects (extra)", "bash scripts/relay_php_check.sh", ("php",), False),
    ("The review sweep: no money draft moved (extra)", "python3 -I scripts/review_sweep_check.py", ("java",), True),
]
# (workflow file, text a command of the wanted step contains, tools the step needs on PATH). Only these steps are taken from
# these files; every other step of them (publish, sign, upload, Gradle, APK) is not a plain local check.
OTHER_WORKFLOW_STEPS = [
    (".github/workflows/build.yml", "scripts/check_visibility.py", ()),
    (".github/workflows/khata-web.yml", "scripts/test_khata_web.sh", ("php", "node")),
]
NOT_COVERED = (
    "NOT covered by this gate: Gradle desktopTest (shared + desktop), the app's testDebugUnitTest and the Hudhud golden "
    "answers, instrumented / emulator tests, real devices.",
    "NOT covered either (BC-1570): the shared Kotlin harness and the type check (bash scripts/shared_harness/run.sh, about 25 minutes), "
    "the Cloudflare Worker's and Supabase's relay tests, and the APK / AAB checks (check_16kb.py, check_phone_pack.py --bundle).",
    "Covered since BC-1570: the hosting relay (relay_php_check.sh) and, in the full gate after an engine change, the review sweep "
    "(review_sweep_check.py).",
    "After EVERY push read GitHub CI (Windows app, Android CI, On-device tests, Strings) before saying done (BC-1561).",
)
TAIL_LINES = 15

RUN_KEY = re.compile(r"^(?P<indent>\s*)(?P<dash>-\s+)?run:\s*(?P<value>.*?)\s*$")
STEP_START = re.compile(r"^(?P<indent>\s*)-\s+\S")
NAME_KEY = re.compile(r"^\s*(?:-\s+)?name:\s*(?P<value>.*?)\s*$")
COMPOUND_START = re.compile(r"^(if|for|while|until|case|then|else|elif|do|done|fi|esac|\{|\(|function)\b|^[{(]")
ENV_ASSIGN = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*=")
NETWORK_WORDS = {"sudo", "apt", "apt-get", "pip", "pip3", "npm", "npx", "yarn", "curl", "wget", "gh", "docker", "brew"}
GRADLE_WORDS = {"gradle", "./gradlew", "gradlew"}


def _unquote(value):
    if len(value) >= 2 and value[0] == value[-1] and value[0] in "'\"":
        return value[1:-1]
    return value


def _indent(line):
    return len(line) - len(line.lstrip(" "))


def _is_blank_or_comment(line):
    s = line.strip()
    return not s or s.startswith("#")


def _logical_lines(block):
    """Join backslash continuations; drop blank and comment lines."""
    out, cur = [], ""
    for raw in block:
        s = raw.strip()
        if not cur and (not s or s.startswith("#")):
            continue
        if s.endswith("\\"):
            cur += s[:-1].rstrip() + " "
            continue
        cur += s
        out.append(cur)
        cur = ""
    if cur.strip():
        out.append(cur.strip())
    return out


def extract_run_blocks(text):
    """Every `run:` of a workflow text, in order: {name, line, lines (logical shell lines), uses_secrets}.

    No YAML library: a `run:` key is a line `run: x` or `- run: x`; `run: |` / `run: >` takes the more-indented lines after
    it. The step's name is its `name:` key; a step whose own text holds `secrets.` is marked (it needs a secret)."""
    lines = text.split("\n")
    blocks = []
    for i, line in enumerate(lines):
        if line.lstrip().startswith("#"):
            continue
        m = RUN_KEY.match(line)
        if not m:
            continue
        key_indent = len(m.group("indent")) + (len(m.group("dash")) if m.group("dash") else 0)
        value = m.group("value")
        if re.match(r"^[|>][+-]?\d*$", value):
            body = []
            for nxt in lines[i + 1:]:
                if nxt.strip() and _indent(nxt) <= key_indent:
                    break
                body.append(nxt)
            dedent = min((_indent(b) for b in body if b.strip()), default=0)
            body = [b[dedent:] if b.strip() else "" for b in body]
            logical = _logical_lines(body)
            # A block with if/for/heredoc lines is one script, not one command per line.
            if any(COMPOUND_START.match(x) or "<<" in x for x in logical):
                logical = ["\n".join(b.rstrip() for b in body).strip()]
        else:
            logical = _logical_lines([_unquote(value)])
        # The step this key belongs to: back to its "- " marker, forward to the next step marker.
        start, marker_indent = i, None
        if m.group("dash"):
            marker_indent = len(m.group("indent"))
        else:
            for j in range(i - 1, -1, -1):
                sm = STEP_START.match(lines[j])
                if sm and len(sm.group("indent")) < key_indent:
                    start, marker_indent = j, len(sm.group("indent"))
                    break
        end = len(lines)
        if marker_indent is not None:
            for j in range(i + 1, len(lines)):
                if lines[j].strip() and not lines[j].lstrip().startswith("#") and _indent(lines[j]) <= marker_indent:
                    end = j
                    break
        step_lines = [l for l in lines[start:end] if not l.lstrip().startswith("#")]
        name = ""
        for l in step_lines:
            nm = NAME_KEY.match(l)
            if nm:
                name = _unquote(nm.group("value"))
                break
        blocks.append({"name": name or f"run at line {i + 1}", "line": i + 1, "lines": logical,
                       "uses_secrets": any("secrets." in l for l in step_lines)})
    return blocks


def split_and(command):
    """Split on a top-level `&&` (outside quotes); a script with other operators is kept whole by the caller."""
    parts, cur, quote, i = [], "", None, 0
    while i < len(command):
        c = command[i]
        if quote:
            cur += c
            if c == quote:
                quote = None
        elif c in "'\"":
            quote = c
            cur += c
        elif command.startswith("&&", i):
            parts.append(cur.strip())
            cur = ""
            i += 1
        else:
            cur += c
        i += 1
    if cur.strip():
        parts.append(cur.strip())
    return parts


def first_word(command):
    try:
        words = shlex.split(command, comments=False, posix=True)
    except ValueError:
        words = command.split()
    for w in words:
        if not ENV_ASSIGN.match(w):
            return w
    return ""


def classify(command, uses_secrets=False):
    """('run', '') for a python/bash/sh command that needs nothing outside the checkout, else ('skip', reason)."""
    word = first_word(command)
    if uses_secrets or "secrets." in command:
        return "skip", "needs a secret (not available locally)"
    if "${{" in command:
        return "skip", "uses a workflow expression (${{ }}), no local value"
    if word in GRADLE_WORDS or "gradlew" in word:
        return "skip", "needs Gradle (slow, run by the build jobs)"
    if word in NETWORK_WORDS:
        return "skip", f"`{word}` installs or needs the network (CI prepares its machine; locally already installed or not wanted)"
    if os.path.basename(word) in RUNNABLE:
        return "run", ""
    return "skip", f"not a python/bash/sh command (`{word or '?'}`)"


def plan_steps(text, fast=False):
    """The ordered plan: [{label, command, action ('run'|'skip'), reason, after_skipped_install}] from a workflow text."""
    steps = []
    for blk in extract_run_blocks(text):
        installed_skipped = False
        for logical in blk["lines"]:
            parts = [logical] if ("\n" in logical or "||" in logical or ";" in logical or "|" in logical) else split_and(logical)
            for k, part in enumerate(parts):
                action, reason = classify(part, blk["uses_secrets"])
                if action == "run" and fast and any(s in part for s in FAST_SKIPS):
                    action, reason = "skip", "--fast leaves out the slow training-cycle self-test"
                label = blk["name"] + (f" [{k + 1}/{len(parts)}]" if len(parts) > 1 else "")
                steps.append({"label": label, "command": part, "action": action, "reason": reason,
                              "after_skipped_install": installed_skipped and action == "run"})
                if action == "skip" and first_word(part) in ("pip", "pip3", "apt", "apt-get", "sudo"):
                    installed_skipped = True
    return steps


def norm(command):
    return " ".join(command.split())


def plan_other_steps(texts, tool_present=shutil.which):
    """([steps], [problems]) from the named steps of other workflows: {file: text}. A wanted step that is missing is a problem
    (the gate must not quietly stop covering it); a tool that is not installed makes the step SKIPPED with the reason."""
    steps, problems = [], []
    for wf, needle, tools in OTHER_WORKFLOW_STEPS:
        name = pathlib.PurePosixPath(wf).name
        text = texts.get(wf)
        if text is None:
            problems.append(f"{wf} cannot be read")
            continue
        found = False
        for blk in extract_run_blocks(text):
            for logical in blk["lines"]:
                if needle not in logical:
                    continue
                found = True
                parts = [logical] if ("\n" in logical or "||" in logical or ";" in logical or "|" in logical) else split_and(logical)
                for k, part in enumerate(parts):
                    action, reason = classify(part, blk["uses_secrets"])
                    missing = [t for t in tools if tool_present(t) is None]
                    if action == "run" and missing:
                        action, reason = "skip", f"{', '.join(missing)} not installed here (CI has it); install it to run this step"
                    label = f"{name}: {blk['name']}" + (f" [{k + 1}/{len(parts)}]" if len(parts) > 1 else "")
                    steps.append({"label": label, "command": part, "action": action, "reason": reason,
                                  "after_skipped_install": False})
        if not found:
            problems.append(f"{wf} no longer has the step with `{needle}` that the gate takes from it (update OTHER_WORKFLOW_STEPS)")
    return steps, problems


def dedupe(steps, existing):
    """The steps whose command is not already in `existing` (compared with spaces collapsed)."""
    have = {norm(s["command"]) for s in existing}
    out = []
    for s in steps:
        if norm(s["command"]) not in have:
            have.add(norm(s["command"]))
            out.append(s)
    return out


def add_extras(steps, fast=False, tool_present=shutil.which):
    have = {norm(s["command"]) for s in steps}
    out = list(steps)
    for label, command in EXTRA_COMMANDS:
        if norm(command) in have:
            continue
        out.append({"label": label, "command": command, "action": "run", "reason": "", "after_skipped_install": False})
    for label, command, tools, full_only in EXTRA_GUARDS:
        if norm(command) in have:
            continue
        action, reason = "run", ""
        missing = [t for t in tools if tool_present(t) is None]
        if full_only and fast:
            action, reason = "skip", f"--fast leaves it out (run `{command}` or the full gate after an engine change)"
        elif missing:
            action, reason = "skip", f"{', '.join(missing)} not installed here; install it to run this guard"
        out.append({"label": label, "command": command, "action": action, "reason": reason, "after_skipped_install": False})
    return out


def newline_problem(path):
    """None when the file ends with a newline (or is missing: another check says so), else the message."""
    try:
        data = pathlib.Path(path).read_bytes()
    except OSError:
        return None
    if data and not data.endswith(b"\n"):
        return (f"{pathlib.Path(path).name} does not end with a newline: a row appended to it would be glued to the last row "
                f"(add one newline at the end of the file)")
    return None


def run_command(command, timeout):
    """(status 'OK'|'FAIL'|'TIMEOUT', output) of one command run by bash from the repository root, in its own process group."""
    proc = subprocess.Popen(["bash", "-c", command], cwd=str(ROOT), stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True, errors="replace", start_new_session=True)
    try:
        out, _ = proc.communicate(timeout=timeout)
    except subprocess.TimeoutExpired:
        try:
            os.killpg(proc.pid, signal.SIGKILL)
        except OSError:
            pass
        out, _ = proc.communicate()
        return "TIMEOUT", out or ""
    return ("OK" if proc.returncode == 0 else "FAIL"), out or ""


def tail(output, n=TAIL_LINES):
    lines = [l for l in output.splitlines() if l.strip()]
    return "\n".join("    | " + l for l in lines[-n:])


def main(argv):
    fast, list_only, timeout = False, False, DEFAULT_TIMEOUT
    args = list(argv)
    while args:
        a = args.pop(0)
        if a in ("--help", "-h"):
            print(__doc__)
            return 0
        if a == "--fast":
            fast = True
        elif a == "--list":
            list_only = True
        elif a == "--timeout" and args and args[0].isdigit() and int(args[0]) > 0:
            timeout = int(args.pop(0))
        else:
            print("usage: merge_gate.sh [--fast] [--list] [--timeout SECONDS] [--help]")
            return 2
    try:
        text = WORKFLOW.read_text(encoding="utf-8")
    except OSError:
        print(f"{WORKFLOW} cannot be read")
        return 2
    steps = plan_steps(text, fast)
    texts = {}
    for wf, _, _ in OTHER_WORKFLOW_STEPS:
        try:
            texts[wf] = (ROOT / wf).read_text(encoding="utf-8")
        except OSError:
            pass
    other, problems = plan_other_steps(texts)
    steps = add_extras(steps + dedupe(other, steps), fast)
    runnable = [s for s in steps if s["action"] == "run"]
    if not runnable:
        print("the workflow gave no runnable step: the parser must have broken (refusing to pass)")
        return 2
    counts = {"OK": 0, "FAIL": 0, "TIMEOUT": 0, "SKIPPED": 0, "LISTED": 0}
    total_start = time.monotonic()
    print(f"merge gate: {len(runnable)} step(s) to run, {len(steps) - len(runnable)} skipped, timeout {timeout} s each"
          f"{', --fast' if fast else ''}, root {ROOT}")

    def report(status, secs, step, extra=""):
        counts[status] += 1
        print(f"{status:<8} {secs:6.1f}s  {step['label']} :: {step['command'].splitlines()[0][:110]}{extra}", flush=True)

    for problem in problems:
        report("FAIL", 0.0, {"label": "gate coverage (extra)", "command": "other-workflow step lookup"}, "\n    | " + problem)
    for step in steps:
        if step["action"] == "skip":
            report("SKIPPED", 0.0, step, f"\n           reason: {step['reason']}")
            continue
        if list_only:
            report("LISTED", 0.0, step)
            continue
        t0 = time.monotonic()
        status, output = run_command(step["command"], timeout)
        secs = time.monotonic() - t0
        if status == "FAIL" and step["after_skipped_install"] and "ModuleNotFoundError" in output:
            missing = re.findall(r"No module named '?([\w.]+)", output)
            report("SKIPPED", secs, step, f"\n           reason: dependency not installed locally ({', '.join(missing) or '?'}); "
                                         f"CI installs it with a step this gate skipped")
            continue
        extra = ""
        if status == "TIMEOUT":
            extra = f"  (killed after {timeout} s)"
        report(status, secs, step, extra + (("\n" + tail(output)) if status != "OK" else ""))
    # The extra: the register ends with a newline.
    t0 = time.monotonic()
    problem = newline_problem(REGISTER)
    step = {"label": "docs/bug-classes.tsv ends with a newline (extra)", "command": "in-process byte check"}
    report("FAIL" if problem else "OK", time.monotonic() - t0, step, ("\n    | " + problem) if problem else "")
    total = time.monotonic() - total_start
    bad = counts["FAIL"] + counts["TIMEOUT"]
    print(f"merge gate {'FAILED' if bad else 'OK'}: {counts['OK']} OK, {counts['FAIL']} FAIL, {counts['TIMEOUT']} TIMEOUT, "
          f"{counts['SKIPPED']} SKIPPED{', ' + str(counts['LISTED']) + ' LISTED (not run)' if counts['LISTED'] else ''}, {total:.0f} s")
    for line in NOT_COVERED:
        print(f"  reminder: {line}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
