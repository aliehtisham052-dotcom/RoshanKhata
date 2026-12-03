#!/usr/bin/env python3
"""Is G0 signed? One answer for every program that could train on real data (T1, 4 Dec 2026; C0's review finding).

The owner's standing rule: NO training run of any kind on real data before he signs G0 (docs/g0-gate-report-30nov2026.md, owner
item 4). Until now only text said so. The sign a program can read is the one D29 already defines: the rollback tag
`hudhud-g0-30nov2026`, an ANNOTATED tag the integrator creates on the signing commit only after the owner's own G0 sentence in
chat. No marker file, no flag, no environment variable can stand in for it (a file is easy to make by mistake; an agent never
makes the tag). G0 counts as signed only when:
  * the tag exists in this checkout as an annotated tag (a lightweight tag is refused: D29 says annotated), and
  * the tagged commit is HEAD or an ancestor of HEAD (training code from before the signature cannot claim it).
Anything else, and every failure to ask git (not installed, not a checkout, a timeout), is NOT signed: fail closed.

On the owner's PC the tag must be in his checkout: it is pushed (or fetched) only after his yes (D29); until then his checkout
says NOT SIGNED, which is right.

    python3 -I scripts/hudhud_g0.py            # exit 0 "G0 SIGNED", 2 "G0 NOT SIGNED: <reason>"

Callers: scripts/hudhud_train_pilot.py (rows, train, predict), scripts/hudhud_cycle.py (`g0-check`, `apply`). Their tests run on
invented fixtures with the caller's own module switch (never from a command line); that switch is never this module's.
"""
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TAG = "hudhud-g0-30nov2026"


def _git(root, *args):
    try:
        r = subprocess.run(["git", "-C", str(root), *args], capture_output=True, timeout=30)
    except (OSError, subprocess.SubprocessError):
        return None
    return r


def g0_problem(root=ROOT):
    """None when G0 is signed for this checkout's HEAD; else the reason (never a traceback, never fails open)."""
    r = _git(root, "cat-file", "-t", f"refs/tags/{TAG}")
    if r is None:
        return "git cannot be run here, so the G0 signature cannot be confirmed (fail closed)"
    if r.returncode != 0:
        return f"the rollback tag {TAG} is not in this checkout (it is made only at the owner's G0 signature, D29)"
    if r.stdout.decode(errors="replace").strip() != "tag":
        return f"{TAG} is not an annotated tag (D29: the signing commit carries an annotated tag)"
    c = _git(root, "rev-parse", "--verify", f"refs/tags/{TAG}^{{commit}}")
    h = _git(root, "rev-parse", "--verify", "HEAD^{commit}")
    if c is None or h is None or c.returncode != 0 or h.returncode != 0:
        return "the tagged commit or HEAD cannot be named (fail closed)"
    a = _git(root, "merge-base", "--is-ancestor", c.stdout.decode().strip(), h.stdout.decode().strip())
    if a is None or a.returncode not in (0, 1):
        return "git could not say whether the signed commit is behind HEAD (fail closed)"
    if a.returncode == 1:
        return f"HEAD is not at or after the commit tagged {TAG}"
    return None


def main(argv):
    why = g0_problem(ROOT)
    if why:
        print(f"G0 NOT SIGNED: {why}")
        return 2
    print("G0 SIGNED")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
