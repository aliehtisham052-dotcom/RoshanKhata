#!/usr/bin/env python3
"""Did any screen change? Compares two sets of proof pictures and makes a sheet (before | after | diff) per changed one.

    python3 scripts/screen_diff.py BEFORE AFTER --out DIR [--artifact NAME] [--approvals FILE]

BEFORE and AFTER are each one of:
    50959822313          a GitHub Actions run id: its picture artifacts, through `gh run download` (read only)
    release:desktop-test the pictures now on a release (each run replaces them: save a baseline before you push)
    path/to/folder       pictures on disk (a saved baseline), or a .zip of them
--save DIR keeps the AFTER set as a folder, to be the next baseline.

It writes DIR/changes.csv (the most changed first), DIR/sheets/*.png and DIR/approvals.csv (one line per changed screen,
to be filled with yes). It says that a screen CHANGED, never that it is better or worse: a person looks and says so.
An approval holds for one exact pair of pictures; change the screen again and it must be looked at again.

Exit: 0 nothing changed, or every change is approved; 1 there are changes to look at; 2 it could not compare (no pictures,
an unreadable one, a failed download): never read 2 as "no change".
"""
import argparse, csv, hashlib, json, re, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path

import cv2
import numpy as np

REPO = "aliehtisham052-dotcom/RoshanKhata"
WRAPPERS = {"proof", "screen-proof", "desktop-release", "store-screenshots", "release"}
MAX_PICTURE = 60_000_000  # a zip entry larger than this is not a screenshot


class CannotCompare(Exception):
    pass


def run(cmd, **kw):
    try:
        r = subprocess.run(cmd, capture_output=True, **kw)
    except FileNotFoundError:
        raise CannotCompare(f"{cmd[0]} is not installed")
    if r.returncode:
        why = re.sub(r"(https?://[^\s?\"]+)\?[^\s\"]*", r"\1", r.stderr.decode(errors="replace").strip())  # no signed links in a log
        raise CannotCompare(f"{' '.join(cmd[:4])} failed: {why[:500]}")
    return r.stdout


def unzip_pictures(folder):
    """The artifacts hold a zip inside the zip. Only pictures come out, and only inside [folder]."""
    for z in sorted(folder.rglob("*.zip")):
        inside = z.with_name("_zip_" + z.stem)
        with zipfile.ZipFile(z) as f:
            for i in f.infolist():
                if i.filename.lower().endswith(".png") and i.file_size <= MAX_PICTURE:
                    f.extract(i, inside)


def fetch(source, artifact, repo, tmp):
    p = Path(source)
    if source.isdigit():
        cmd = ["gh", "run", "download", source, "--repo", repo, "-D", str(tmp)]
        run(cmd + (["-n", artifact] if artifact else []))
    elif source.startswith("release:"):
        tag = source.split(":", 1)[1]
        rel = json.loads(run(["gh", "api", f"repos/{repo}/releases/tags/{tag}"]))
        lines = run(["gh", "api", "--paginate", f"repos/{repo}/releases/{rel['id']}/assets?per_page=100",
                     "--jq", ".[]|[.id,.name]|@tsv"]).decode().splitlines()
        for line in lines:
            asset, name = line.split("\t")
            if name.lower().endswith((".png", ".zip")):
                (tmp / Path(name).name).write_bytes(run(["gh", "api", "-H", "Accept: application/octet-stream",
                                                        f"repos/{repo}/releases/assets/{asset}"]))
    elif p.is_dir():
        return p
    elif p.suffix == ".zip" and p.is_file():
        shutil.copy(p, tmp / p.name)
    else:
        raise CannotCompare(f"{source}: not a run id, release:TAG, folder or zip")
    unzip_pictures(tmp)
    return tmp


def pictures(root):
    """name -> file. The look's folder stays in the name (the same screen is drawn in several); wrappers go."""
    out = {}
    for f in sorted(root.rglob("*.png")):
        parts = list(f.relative_to(root).parts)
        while len(parts) > 1 and (parts[0] in WRAPPERS or parts[0].startswith("_zip_")):
            parts.pop(0)
        name = "/".join(parts)
        if name in out:
            raise CannotCompare(f"two pictures are both called {name}: {out[name]} and {f}")
        out[name] = f
    if not out:
        raise CannotCompare(f"no pictures in {root} (a failed run uploads an empty zip)")
    return out


def read(f):
    im = cv2.imdecode(np.frombuffer(f.read_bytes(), np.uint8), cv2.IMREAD_COLOR)
    if im is None:
        raise CannotCompare(f"{f}: not a readable picture")
    return im


def pad(im, h, w):
    return cv2.copyMakeBorder(im, 0, h - im.shape[0], 0, w - im.shape[1], cv2.BORDER_CONSTANT, value=(200, 0, 200))


def ssim_map(a, b):
    a, b = (cv2.cvtColor(x, cv2.COLOR_BGR2GRAY).astype(np.float32) for x in (a, b))
    blur = lambda x: cv2.GaussianBlur(x, (11, 11), 1.5)
    ma, mb = blur(a), blur(b)
    va, vb, cov = blur(a * a) - ma * ma, blur(b * b) - mb * mb, blur(a * b) - ma * mb
    return ((2 * ma * mb + 6.5025) * (2 * cov + 58.5225)) / ((ma ** 2 + mb ** 2 + 6.5025) * (va + vb + 58.5225))


def compare(a, b, tolerance):
    """share of pixels changed, likeness (1 = same), biggest colour step, boxes round what changed, the mask."""
    h, w = max(a.shape[0], b.shape[0]), max(a.shape[1], b.shape[1])
    pa, pb = pad(a, h, w), pad(b, h, w)
    step = cv2.absdiff(pa, pb).max(axis=2)
    mask = (step > tolerance).astype(np.uint8)
    boxes = []
    if mask.any():
        joined = cv2.dilate(mask, np.ones((15, 15), np.uint8))
        _, _, stats, _ = cv2.connectedComponentsWithStats(joined)
        boxes = sorted(([int(v) for v in s[:4]] for s in stats[1:]), key=lambda s: -s[2] * s[3])
    return 100 * float(mask.mean()), float(ssim_map(pa, pb).mean()), int(step.max()), boxes, mask, pa, pb


def sheet(name, pa, pb, mask, boxes, facts, out):
    shown = cv2.addWeighted(cv2.cvtColor(cv2.cvtColor(pb, cv2.COLOR_BGR2GRAY), cv2.COLOR_GRAY2BGR), 0.35,
                            np.full_like(pb, 255), 0.65, 0)
    shown[mask > 0] = (0, 0, 220)
    for x, y, bw, bh in boxes[:40]:
        cv2.rectangle(shown, (x, y), (x + bw, y + bh), (0, 140, 255), 2)
    cols = []
    for title, im in (("BEFORE", pa), ("AFTER", pb), ("CHANGED (red)", shown)):
        bar = np.full((40, im.shape[1], 3), 40, np.uint8)
        cv2.putText(bar, title, (10, 28), cv2.FONT_HERSHEY_SIMPLEX, 0.8, (255, 255, 255), 2, cv2.LINE_AA)
        cols += [np.vstack([bar, im]), np.full((im.shape[0] + 40, 8, 3), 40, np.uint8)]
    body = np.hstack(cols[:-1])
    head = np.full((44, body.shape[1], 3), 255, np.uint8)
    cv2.putText(head, f"{name}   {facts}", (10, 30), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 0, 0), 2, cv2.LINE_AA)
    cv2.imwrite(str(out), np.vstack([head, body]))


def approved(path):
    if not path:
        return set()
    with open(path, newline="", encoding="utf-8") as f:
        return {(r["screen"], r["pair"]) for r in csv.DictReader(f) if r["ok"].strip().lower() == "yes"}


def pair_id(*files):
    return hashlib.sha256(b"|".join(hashlib.sha256(f.read_bytes()).digest() if f else b"-" for f in files)).hexdigest()[:16]


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("before")
    ap.add_argument("after")
    ap.add_argument("--out", required=True, type=Path)
    ap.add_argument("--artifact", help="only this artifact of a run (screen-proof, desktop-release, store-screenshots)")
    ap.add_argument("--repo", default=REPO)
    ap.add_argument("--only", help="only pictures whose name matches this regular expression")
    ap.add_argument("--tolerance", type=int, default=6, help="a colour step this small (of 255) is not a change")
    ap.add_argument("--approvals", type=Path, help="an approvals.csv filled in earlier")
    ap.add_argument("--save", type=Path, help="keep the AFTER pictures in this new folder")
    a = ap.parse_args(argv)
    try:
        with tempfile.TemporaryDirectory() as t1, tempfile.TemporaryDirectory() as t2:
            return work(a, Path(t1), Path(t2))
    except (CannotCompare, OSError, zipfile.BadZipFile, KeyError, re.error) as e:
        print(f"screen_diff: COULD NOT COMPARE: {e}", file=sys.stderr)
        return 2


def work(a, t1, t2):
    if a.out.exists() and any(a.out.iterdir()):
        raise CannotCompare(f"{a.out} is not empty; old sheets would mix with the new")
    before = pictures(fetch(a.before, a.artifact, a.repo, t1))
    after = pictures(fetch(a.after, a.artifact, a.repo, t2))
    if a.save:
        for n, f in after.items():
            (a.save / n).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(f, a.save / n)
    if a.only:
        before, after = ({n: f for n, f in d.items() if re.search(a.only, n)} for d in (before, after))
        if not before and not after:
            raise CannotCompare(f"no picture's name matches {a.only}")
    ok = approved(a.approvals)
    (a.out / "sheets").mkdir(parents=True, exist_ok=True)
    rows, same = [], 0
    for n in sorted(before.keys() | after.keys()):
        fa, fb = before.get(n), after.get(n)
        row = dict(screen=n, state="", changed_pct=100.0, likeness=0.0, max_step=255, places=0, biggest="", sheet="", pair=pair_id(fa, fb))
        if not (fa and fb):
            row["state"] = "MISSING" if fa else "new"
            im = read(fa or fb)
            blank = np.full_like(im, 235)
            pa, pb = (im, blank) if fa else (blank, im)
            mask, boxes = np.zeros(im.shape[:2], np.uint8), []
        else:
            ia, ib = read(fa), read(fb)
            if ia.shape == ib.shape and np.array_equal(ia, ib):
                same += 1
                continue
            pct, like, step, boxes, mask, pa, pb = compare(ia, ib, a.tolerance)
            state = "SIZE" if ia.shape != ib.shape else "changed" if mask.any() else "faint"
            row.update(state=state, changed_pct=round(pct, 4), likeness=round(like, 5), max_step=step, places=len(boxes),
                       biggest="x{} y{} {}x{}".format(*boxes[0]) if boxes else "")
        out = a.out / "sheets" / (n.replace("/", "__"))
        sheet(n, pa, pb, mask, boxes, f"{row['state']}  {row['changed_pct']}% of pixels, likeness {row['likeness']}", out)
        row["sheet"] = f"sheets/{out.name}"
        rows.append(row)
    order = {"MISSING": 0, "SIZE": 1}
    rows.sort(key=lambda r: (order.get(r["state"], 2), -r["changed_pct"], r["screen"]))
    for r in rows:
        r["ok"] = "yes" if (r["screen"], r["pair"]) in ok else ""
    fields = ["screen", "state", "changed_pct", "likeness", "max_step", "places", "biggest", "sheet", "pair", "ok"]
    for name, cols in (("changes.csv", fields), ("approvals.csv", ["screen", "pair", "ok"])):
        with open(a.out / name, "w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, cols, extrasaction="ignore")
            w.writeheader()
            w.writerows(rows)
    waiting = [r for r in rows if not r["ok"]]
    print(f"{len(before)} before, {len(after)} after: {same} identical, {len(rows)} to look at, {len(rows) - len(waiting)} of them approved")
    for r in waiting[:25]:
        print(f"  {r['state']:8}{r['changed_pct']:9.4f}%  likeness {r['likeness']:.4f}  {r['screen']}")
    if len(waiting) > 25:
        print(f"  ... and {len(waiting) - 25} more in {a.out / 'changes.csv'}")
    return 1 if waiting else 0


if __name__ == "__main__":
    sys.exit(main())
