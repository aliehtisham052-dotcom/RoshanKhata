#!/usr/bin/env python3
"""Hudhud only READS. This check fails when any of his files calls a write.

The owner's rule (14 Nov 2026): Hudhud brings the information and puts the
thing in front of him; saving, sending, deleting or changing is the owner's
own tap, on the screen that already has its checks (PIN gates, "are you sure",
the form's own validation). Hudhud never writes a row, never sends a message
and never changes a setting of the book on his own.

The one exception the owner approved (14 Nov 2026, tier LOOK): at the owner's
own word he may change how the app LOOKS - the text size and the theme - and
every change carries its Undo. That is one door, ui/HudhudLookDoor.kt, and
rule 4 below keeps every other setting out of his hands: language, the shop's
profile, Automations, Payment Radar and the rest are opened for the owner,
never changed by him.

What is enforced, in every Kotlin file whose name starts with "Hudhud" or
"Answer" (the phone's, the shared module's and the computer's), comments and
strings left out:

  1. No call to a write method of KhataDao. A write is the DAO's own rule
     (scripts/gen_viewer_dao.py: @Insert/@Update/@Delete/@Upsert, a @Query
     that starts with UPDATE/DELETE/INSERT/REPLACE, or a default method that
     calls one, followed through).
  2. No raw SQL write: execSQL, SyncSql writes, openHelper.writableDatabase,
     runInTransaction, beginTransaction.
  3. No send: SmsManager, sendTextMessage, sendBroadcast of anything but the
     app's own, startActivity of ACTION_SEND / ACTION_SENDTO / wa.me /
     whatsapp: links, and no direct HTTP (HttpURLConnection, OkHttp): the
     voice and the book never leave the phone through him.
  4. No change to a setting of the app: TextSize.setLevel, ThemeMode.set and
     a screen's recreate() only inside HudhudLookDoor.kt; ThemeMode.apply,
     AppCompatDelegate's setters (theme, language) and BusinessProfile's
     setters nowhere.

  5. No write reached through a helper (22 Dec 2026, audit F-12): a function of
     another file that his files call by its object's name (`Helper.name(`) and
     that itself calls a DAO write on a `dao`, followed through its own file and
     the helpers it calls. Judged by names, as rules 1 to 4 are.

A real exception is written down below, by file, with its reason, and is read
in review: it is never a way to let him save. Run from the repository root:

    python3 scripts/check_hudhud_readonly.py
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent

# What the rule allows, by file and name, with the reason. Empty is the goal.
ALLOWED = {
    # The owner's own check of a test build: his tap on Share hands the list of his questions and Hudhud's answers
    # to Android's share sheet, and HE picks where it goes. Nothing is sent without that tap; nothing of the book.
    ("HudhudCheck.kt", "sending something to another app"):
        "More -> Hudhud's settings -> Share: the owner's own tap, through the share sheet",
}

# The one file that may change the look (text size, theme) and rebuild the screen it changed.
SETTINGS_DOOR = "HudhudLookDoor.kt"

# Settings of the app Hudhud may not write: (pattern, what it is, the file that may, if any).
SETTING_WRITERS = [
    (r"\bTextSize\.setLevel\s*\(", "changing the text size", SETTINGS_DOOR),
    (r"\bThemeMode\.set\s*\(", "changing the theme", SETTINGS_DOOR),
    (r"\.recreate\s*\(", "rebuilding a screen", SETTINGS_DOOR),
    (r"\bThemeMode\.apply\s*\(", "changing the theme", None),
    (r"\bAppCompatDelegate\.set\w+\s*\(", "changing the theme or the language", None),
    (r"\bBusinessProfile\.set\w+\s*\(", "changing the shop's profile", None),
]

# Helpers his files may call though they write, with the reason (file, object, function).
HELPERS_ALLOWED = {}

# Names that are the DAO's and also a maths function's: a call on one of these receivers is the maths.
MATH_RECEIVERS = ("StrictMath.", "Math.", "kotlin.math.")

SEND_AND_RAW = [
    (r"\bexecSQL\s*\(", "raw SQL write"),
    (r"\bwritableDatabase\b", "writable database"),
    (r"\brunInTransaction\s*\(", "a transaction of his own"),
    (r"\bbeginTransaction\s*\(", "a transaction of his own"),
    (r"\bSyncSql\b", "the sync door's raw SQL"),
    (r"\bSmsManager\b", "sending a text"),
    (r"\bsendTextMessage\s*\(", "sending a text"),
    (r"\bACTION_SEND(?:TO|_MULTIPLE)?\b", "sending something to another app"),
    (r"wa\.me/", "a WhatsApp link"),
    (r"whatsapp://", "a WhatsApp link"),
    (r"\bHttpURLConnection\b", "his own network call"),
    (r"\bOkHttpClient\b", "his own network call"),
    (r"\bHttpClient\b", "his own network call"),
]


def dao_writes():
    """The DAO's own write rule, loaded from gen_viewer_dao.py without running its generation."""
    text = (ROOT / "scripts/gen_viewer_dao.py").read_text()
    cut = text.index("_all, _names = write_names(src)")
    ns = {"__name__": "gen_viewer_dao_rules", "__file__": str(ROOT / "scripts/gen_viewer_dao.py")}
    exec(compile(text[:cut], "gen_viewer_dao.py", "exec"), ns)
    _, writes = ns["write_names"](ns["src"])
    return writes


def code_only(text):
    """The file with comments and string literals blanked, line numbers kept."""
    out, i, n = [], 0, len(text)
    while i < n:
        if text.startswith("//", i):
            j = text.find("\n", i)
            j = n if j < 0 else j
            out.append(" " * (j - i))
            i = j
        elif text.startswith("/*", i):
            j = text.find("*/", i + 2)
            j = n if j < 0 else j + 2
            out.append(re.sub(r"[^\n]", " ", text[i:j]))
            i = j
        elif text.startswith('"""', i):
            j = text.find('"""', i + 3)
            j = n if j < 0 else j + 3
            out.append(re.sub(r"[^\n]", " ", text[i:j]))
            i = j
        elif text[i] == '"':
            j = i + 1
            while j < n and text[j] != '"':
                j += 2 if text[j] == "\\" else 1
            j = min(j + 1, n)
            out.append(re.sub(r"[^\n]", " ", text[i:j]))
            i = j
        elif text[i] == "'" and i + 2 < n and (text[i + 2] == "'" or text[i + 1] == "\\"):
            j = text.find("'", i + 2 if text[i + 1] != "\\" else i + 3)
            j = i + 1 if j < 0 else j + 1
            out.append(" " * (j - i))
            i = j
        else:
            out.append(text[i])
            i += 1
    return "".join(out)


# Files that are Hudhud's though their names do not say so: what he counts and how he hears a figure question.
ALSO = ("UsageLog.kt", "VoiceQuestion.kt")


def hudhud_files():
    found = []
    for base in ("app/src/main", "shared/src/jvmSharedMain", "shared/src/androidMain", "shared/src/desktopMain", "desktop/src/main"):
        found += sorted((ROOT / base).rglob("Hudhud*.kt"))
        # His answers, shared by the phone and the computer since 16 Nov 2026 (AnswerBook, AnswerFacts, ...), and the
        # computer's own panel (desktop): the same rule holds there.
        found += sorted((ROOT / base).rglob("Answer*.kt"))
        for name in ALSO:
            found += sorted((ROOT / base).rglob(name))
    return found


PLAIN_CALL = re.compile(r"(?<![\w.])([a-z]\w*)\s*\(")
CALL = re.compile(r"\b([A-Z]\w*)\.([a-z]\w*)\s*\(")


def functions(code):
    """Each function of a file by name: the text of its body (a block, or what follows '=' to the next blank or 'fun')."""
    out = {}
    for m in re.finditer(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)\s*\(", code):
        i, depth = m.end() - 1, 0
        while i < len(code):
            depth += {"(": 1, ")": -1}.get(code[i], 0)
            i += 1
            if depth == 0:
                break
        brace, equals = code.find("{", i), code.find("=", i)
        if brace >= 0 and (equals < 0 or brace < equals):
            j, depth = brace, 0
            while j < len(code):
                depth += {"{": 1, "}": -1}.get(code[j], 0)
                j += 1
                if depth == 0:
                    break
        else:
            nxt = re.compile(r"\n\s*(?:\w+\s+)*fun\s|\n}\s*\n").search(code, i)
            j = nxt.start() if nxt else len(code)
        out[m.group(1)] = out.get(m.group(1), "") + code[i:j]
    return out


def helper_writes(writes, own, sources):
    """Calls from Hudhud's files into another file's object that reach a DAO write. sources: {file name: its text}, own: his files' names."""
    home, bodies = {}, {}
    for name, code in sources.items():
        for obj in re.findall(r"\bobject\s+([A-Z]\w*)", code):
            home.setdefault(obj, name)
        if name not in own:
            bodies[name] = None
    write = re.compile(r"\bdao(?:\(\))?\.(" + "|".join(sorted(map(re.escape, writes), key=len, reverse=True)) + r")\s*\(")
    memo = {}

    def reaches(name, fn, seen):
        if (name, fn) in memo:
            return memo[(name, fn)]
        if name in bodies and bodies[name] is None:
            bodies[name] = functions(code_only(sources[name]))
        if (name, fn) in seen or fn not in bodies.get(name, {}):
            return None
        seen = seen | {(name, fn)}
        body = bodies[name][fn]
        found = None
        hit = write.search(body)
        if hit:
            found = f"{name} {fn}() calls dao.{hit.group(1)}()"
        if not found:
            for other in sorted(set(PLAIN_CALL.findall(body))):
                if other != fn and other in bodies[name]:
                    found = reaches(name, other, seen)
                    if found:
                        break
        if not found:
            for obj, sub in sorted(set(CALL.findall(body))):
                if home.get(obj) and home[obj] not in own:
                    found = reaches(home[obj], sub, seen)
                    if found:
                        break
        memo[(name, fn)] = found
        return found

    out = []
    for name in sorted(own):
        code = code_only(sources.get(name, ""))
        for m in CALL.finditer(code):
            obj, fn = m.groups()
            where = home.get(obj)
            if not where or where in own or (where, obj, fn) in HELPERS_ALLOWED:
                continue
            why = reaches(where, fn, frozenset())
            if why:
                out.append(f"{name}:{code.count(chr(10), 0, m.start()) + 1}: {obj}.{fn}() writes through a helper ({why})")
    return out


def self_test():
    """A planted write behind one and two helpers is found; a reading helper is not."""
    src = {
        "HudhudX.kt": "class A { fun a() { Two.go(dao) } fun b() { Reads.go(dao) } }",
        "Two.kt": "object Two { fun go(dao: D) { One.save(dao) } }",
        "One.kt": "object One { fun save(dao: D) { inner(dao) } private fun inner(dao: D) = dao.insertParty(1) }",
        "Reads.kt": "object Reads { fun go(dao: D) = dao.partiesOnce() }",
    }
    got = helper_writes({"insertParty"}, {"HudhudX.kt"}, src)
    if len(got) != 1 or "Two.go()" not in got[0]:
        sys.exit(f"self-test of the helper rule failed: {got}")


def main():
    self_test()
    writes = dao_writes()
    if len(writes) < 50:
        sys.exit(f"only {len(writes)} DAO writes found: the rule in gen_viewer_dao.py has changed, read it")
    problems = []
    files = hudhud_files()
    if len(files) < 15:
        sys.exit(f"only {len(files)} Hudhud files found: the folders moved, update this check")
    for path in files:
        rel = path.relative_to(ROOT)
        code = code_only(path.read_text())
        lines = code.split("\n")
        for name in sorted(writes):
            pat = re.compile(r"(?<![\w.])(?:\w+\.)*" + re.escape(name) + r"\s*\(")
            for no, line in enumerate(lines, 1):
                if pat.search(line) and re.search(r"[.\s(]" + re.escape(name) + r"\s*\(", " " + line):
                    # a function Hudhud DEFINES with the same name is not a call to the DAO
                    if re.search(r"\bfun\s+(?:\w+\.)?" + re.escape(name) + r"\s*\(", line):
                        continue
                    if (path.name, name) in ALLOWED:
                        continue
                    if any(re.search(re.escape(m) + re.escape(name) + r"\s*\(", line) for m in MATH_RECEIVERS):
                        continue
                    problems.append(f"{rel}:{no}: calls the DAO write {name}()")
        for pat, why in SEND_AND_RAW:
            for no, line in enumerate(lines, 1):
                if re.search(pat, line) and (path.name, why) not in ALLOWED:
                    problems.append(f"{rel}:{no}: {why}")
        for pat, why, door in SETTING_WRITERS:
            if path.name == door:
                continue
            for no, line in enumerate(lines, 1):
                if re.search(pat, line):
                    problems.append(f"{rel}:{no}: {why} (only {door or 'the owner'} may)" if door else f"{rel}:{no}: {why}")
    sources = {}
    for base in ("app/src/main", "shared/src/jvmSharedMain", "shared/src/androidMain", "shared/src/desktopMain", "desktop/src/main"):
        for f in (ROOT / base).rglob("*.kt"):
            sources[f.name] = sources.get(f.name, "") + "\n" + f.read_text(encoding="utf-8")
    problems += helper_writes(writes, {f.name for f in files}, sources)
    if problems:
        print("Hudhud may only read. These lines write, send or reach out:")
        for p in problems:
            print("  " + p)
        print("\nHe brings the answer and opens the screen; the owner's own tap saves. "
              "See scripts/check_hudhud_readonly.py.")
        sys.exit(1)
    if not any(f.name == SETTINGS_DOOR for f in files):
        sys.exit(f"{SETTINGS_DOOR} not found: the one door for the look moved, update this check")
    print(f"{len(files)} Hudhud files checked against {len(writes)} DAO writes: none writes, sends or reaches out; "
          f"only {SETTINGS_DOOR} changes the look")


if __name__ == "__main__":
    main()
