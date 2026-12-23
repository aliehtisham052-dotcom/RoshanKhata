#!/usr/bin/env python3
"""The owner's emergency switch for live sync: write live.json on the `live-control` release (23 Dec 2026, BC-2645).

Every phone and computer reads https://github.com/<repo>/releases/download/live-control/live.json at most every six hours
(shared/.../data/LiveControl.kt). {"live": false} stops every live-sync round everywhere without an update; no file (404)
or {"live": true} means live. The books are untouched either way. {"seal": false} likewise stops the book seal's time-stamp
requests. This tool only writes that one small file, and only with --apply: without it, it shows what it would do and changes
nothing. Run it only on the owner's yes; the steps are in docs/live-sync-emergency-switch.md.

    python3 scripts/live_switch.py show                      read only: the file as it is now, and what it means
    python3 scripts/live_switch.py off [--seal on|off]       what turning live sync OFF would do (nothing is changed)
    python3 scripts/live_switch.py on  [--seal on|off]       what turning it back ON would do
    python3 scripts/live_switch.py off --apply               do it (needs `gh` signed in as the repository's owner)

Exit 0 = done / shown, 1 = a command failed or the file read back is not the one written, 2 = bad words.
"""
import argparse
import json
import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

REPO = "aliehtisham052-dotcom/RoshanKhata"
TAG = "live-control"
FILE = "live.json"
NOTES = "The live-sync switch (LiveControl): live.json says whether live sync runs. Not an app build."


def url(repo=REPO):
    return "https://github.com/%s/releases/download/%s/%s" % (repo, TAG, FILE)


def make_text(live, seal):
    """The file's whole text. Both keys always written, so nobody has to guess what an absent key means."""
    return json.dumps({"live": bool(live), "seal": bool(seal)}) + "\n"


def meaning(text):
    """What the apps make of a file's text, as LiveControl.parse / parseSeal read it (absent key = allowed)."""
    try:
        d = json.loads(text)
        live = d.get("live", True) is not False and bool(d.get("live", True))
        seal = d.get("seal", True) is not False and bool(d.get("seal", True))
    except (ValueError, AttributeError):
        return "unreadable: the apps keep what they last knew"
    return "live sync %s; time-stamp requests %s" % ("RUNS" if live else "STOPPED", "allowed" if seal else "STOPPED")


def gh(args, **kw):
    return subprocess.run(["gh"] + args, capture_output=True, text=True, **kw)


def read_now(repo=REPO, opener=urllib.request.urlopen):
    try:
        with opener(url(repo), timeout=15) as r:
            return r.read(16 * 1024).decode("utf-8", "replace")
    except Exception as e:  # a 404 is "no file = live"; anything else is only said
        code = getattr(e, "code", None)
        return None if code == 404 else "ERROR %s" % (code or type(e).__name__)


def main(argv=None, out=print, runner=gh, reader=read_now):
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("what", choices=["show", "on", "off"])
    p.add_argument("--seal", choices=["on", "off"], default="on", help="the time-stamp requests (default on)")
    p.add_argument("--repo", default=REPO)
    p.add_argument("--apply", action="store_true", help="really write the file (otherwise nothing is changed)")
    a = p.parse_args(argv)

    now = reader(a.repo)
    out("Now: " + ("no file (404): live sync runs" if now is None else (now.strip() + "  ->  " + meaning(now))))
    if a.what == "show":
        return 0
    text = make_text(a.what == "on", a.seal == "on")
    out("New file: %s  ->  %s" % (text.strip(), meaning(text)))
    out("Phones and computers read it at most every 6 hours, so the stop reaches them within about 6 hours.")
    if not a.apply:
        out("Nothing changed (no --apply). It would run: gh release %s %s -R %s, then upload %s with --clobber."
            % ("view/create", TAG, a.repo, FILE))
        return 0
    with tempfile.TemporaryDirectory() as d:
        f = Path(d) / FILE
        f.write_text(text, encoding="utf-8")
        if runner(["release", "view", TAG, "-R", a.repo]).returncode != 0:
            r = runner(["release", "create", TAG, "-R", a.repo, "--prerelease", "--latest=false", "--title", "Live control", "--notes", NOTES])
            if r.returncode != 0:
                out("Could not create the release: " + (r.stderr or "").strip()[:300]); return 1
        r = runner(["release", "upload", TAG, str(f), "-R", a.repo, "--clobber"])
        if r.returncode != 0:
            out("Could not upload: " + (r.stderr or "").strip()[:300]); return 1
    back = reader(a.repo)
    if back is None or back.strip() != text.strip():
        out("Uploaded, but the public address does not yet show the new file (GitHub may need a minute): run `show` again.")
        return 1
    out("Done: " + meaning(back))
    return 0


if __name__ == "__main__":
    sys.exit(main())
