"""The shell inside the release workflows, run here against a stand-in for `gh` (22 Dec 2026, RK-063, 064, 072, 073, 075).

These steps had no test: a mistake in one is found on the release day, or never. Each test takes the step's own text out of
the workflow, so it checks what CI will run. Nothing here reaches the network: `gh` is a small script that answers from a
folder and writes down what it was asked.
"""
import hashlib
import json
import os
import pathlib
import subprocess
import tempfile
import unittest

import yaml

ROOT = pathlib.Path(__file__).resolve().parent.parent
MINE, THEIRS = "a" * 40, "b" * 40

GH = r'''#!/usr/bin/env python3
import hashlib, json, os, pathlib, re, sys
d = pathlib.Path(os.environ["FAKE"]); a = sys.argv[1:]
with open(d / "asked", "a") as f: f.write(json.dumps(a) + "\n")
say = json.loads((d / "say.json").read_text())
if a[:2] == ["release", "upload"]:
    for p in [x for x in a[3:] if not x.startswith("--")]:
        name = os.path.basename(p)
        left = say.get("fail", {}).get(name, 0)
        if left:
            say["fail"][name] = left - 1; (d / "say.json").write_text(json.dumps(say)); sys.exit(1)
        body = pathlib.Path(p).read_bytes()
        if name in say.get("cut", []):
            say["cut"].remove(name); (d / "say.json").write_text(json.dumps(say)); body = body[:-1]
        (d / "store").mkdir(exist_ok=True); (d / "store" / name).write_bytes(body)
elif a[:2] == ["release", "view"]:
    if a[2] not in say["releases"]: sys.exit(1)
    if "--jq" in a and "assets" in a:
        name = re.search(r'name == "([^"]+)"', a[a.index("--jq") + 1]).group(1)
        p = d / "store" / name
        if p.is_file(): print("uploaded %d sha256:%s" % (p.stat().st_size, hashlib.sha256(p.read_bytes()).hexdigest()))
    elif "--jq" in a: print(say["releases"][a[2]])
elif a[:2] == ["release", "download"]:
    if not say.get("current"): sys.exit(1)
    print('{"version": "1.6.1", "commit": "%s"}' % say["current"])
elif a[0] == "api":
    if "/compare/" in a[1]: print(say.get("compare", ""))
    else: print(say["runs"][a[1].split("/workflows/")[1].split("/")[0]])
'''


def step(workflow, job, name):
    doc = yaml.safe_load((ROOT / ".github/workflows" / workflow).read_text(encoding="utf-8"))
    return next(s for s in doc["jobs"][job]["steps"] if s.get("name") == name)["run"]


class Shell(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        self.d = pathlib.Path(t.name)
        (self.d / "bin").mkdir()
        (self.d / "bin/gh").write_text(GH)
        (self.d / "bin/gh").chmod(0o755)
        self.work = self.d / "work"
        self.work.mkdir()

    def run_step(self, script, say, **env):
        (self.d / "say.json").write_text(json.dumps({"releases": {}, **say}))
        full = {**os.environ, "PATH": "%s:%s" % (self.d / "bin", os.environ["PATH"]), "FAKE": str(self.d), "PUT_WAIT": "0",
                "GITHUB_SHA": MINE, "GITHUB_REPOSITORY": "made/up", "GITHUB_REF_NAME": "kmp-x", "GITHUB_EVENT_NAME": "push",
                "GITHUB_RUN_NUMBER": "77", "GITHUB_ENV": str(self.d / "env"), "GITHUB_OUTPUT": str(self.d / "out"), **env}
        # As GitHub runs a `run:` with no shell named.
        r = subprocess.run(["bash", "-e", "-c", script], cwd=self.work, env=full, capture_output=True, text=True)
        self.said = r.stdout + r.stderr
        return r.returncode

    def asked(self):
        p = self.d / "asked"
        return [json.loads(l) for l in p.read_text().splitlines()] if p.is_file() else []


class WindowsPublish(Shell):
    script = step("desktop.yml", "publish", "Put the MSI on the desktop-test pre-release")

    def publish(self, say, **env):
        for name, text in (("RoshanKhata-Windows-test.msi", "msi bytes"), ("RoshanKhata-Windows-store.msix", "msix"), ("version.txt", "1.6.9")):
            (self.work / name).write_text(text)
        (self.work / "proof").mkdir(exist_ok=True)
        (self.work / "proof/home.png").write_text("png")
        return self.run_step(self.script, {"releases": {"desktop-test": ""}, **say}, **env)

    def uploads(self):
        return [os.path.basename(p) for a in self.asked() if a[:2] == ["release", "upload"] for p in a[3:] if not p.startswith("--")]

    def test_a_newer_commit_goes_up_and_the_version_file_is_last(self):
        for compare in ("behind", "identical", ""):
            self.assertEqual(0, self.publish({"current": THEIRS, "compare": compare}), self.said)
        self.assertEqual("version.json", self.uploads()[-1])
        said = json.loads((self.d / "store/version.json").read_text())
        self.assertEqual({"version": "1.6.9", "commit": MINE, "sha256": hashlib.sha256(b"msi bytes").hexdigest()}, said)
        notes = next(a for a in self.asked() if a[:2] == ["release", "edit"])
        self.assertIn(said["sha256"], " ".join(notes))
        self.assertIn("Get-FileHash .\\RoshanKhata-Windows-test.msi", " ".join(notes))

    def test_an_older_or_another_line_of_work_does_not(self):
        for compare in ("ahead", "diverged"):
            self.assertEqual(0, self.publish({"current": THEIRS, "compare": compare}), self.said)
            self.assertEqual([], self.uploads(), compare)

    def test_by_hand_another_line_of_work_may_but_an_older_one_never(self):
        self.publish({"current": THEIRS, "compare": "ahead"}, GITHUB_EVENT_NAME="workflow_dispatch")
        self.assertEqual([], self.uploads())
        self.publish({"current": THEIRS, "compare": "diverged"}, GITHUB_EVENT_NAME="workflow_dispatch")
        self.assertIn("version.json", self.uploads())

    def test_a_failed_or_cut_upload_is_tried_again(self):
        msi = "RoshanKhata-Windows-test.msi"
        self.assertEqual(0, self.publish({"fail": {msi: 1}, "cut": [msi]}), self.said)
        self.assertEqual(3, self.uploads().count(msi))
        self.assertEqual("msi bytes", (self.d / "store" / msi).read_text())

    def test_an_msi_that_never_arrives_leaves_the_version_file_alone(self):
        self.assertEqual(1, self.publish({"fail": {"RoshanKhata-Windows-test.msi": 9}}))
        self.assertNotIn("version.json", self.uploads())

    def test_a_picture_that_fails_is_only_said(self):
        self.assertEqual(0, self.publish({"fail": {"home.png": 9}}), self.said)
        self.assertIn("::warning::", self.said)
        self.assertEqual("version.json", self.uploads()[-1])


class PlayVersion(Shell):
    script = step("aab.yml", "aab", "versionCode is new for Play")

    def judge(self, code, name, notes=None, same="false"):
        (self.work / "app").mkdir(exist_ok=True)
        (self.work / "app/build.gradle.kts").write_text('        versionCode = %s\n        versionName = "%s"\n' % (code, name))
        return self.run_step(self.script, {"releases": {} if notes is None else {"release-aab": notes}}, SAME_VERSION=same)

    def test_the_first_run_knows_what_is_on_play(self):
        self.assertEqual(1, self.judge(4, "1.2.0"))
        self.assertIn("versionName is still 1.2.0", self.said)
        self.assertEqual(1, self.judge(3, "1.3.0"))
        self.assertEqual(0, self.judge(4, "1.3.0", "old notes with no number"), self.said)
        self.assertIn("code=4\nname=1.3.0", (self.d / "out").read_text())

    def test_the_name_moves_with_the_code(self):
        notes = "versionCode: 4\nversionName: 1.3.0\n"
        self.assertEqual(1, self.judge(5, "1.3.0", notes))
        self.assertEqual(0, self.judge(5, "1.3.1", notes), self.said)
        self.assertEqual(1, self.judge(4, "1.3.1", notes))
        self.assertEqual(0, self.judge(4, "1.3.0", notes, same="true"), self.said)


class PlayProof(Shell):
    script = step("aab.yml", "aab", "This commit passed Strings and On-device tests")

    def test_both_must_have_passed(self):
        self.assertEqual(0, self.run_step(self.script, {"runs": {"strings.yml": 1, "instrumented.yml": 2}}), self.said)
        for runs in ((0, 1), (1, 0), (0, 0)):
            self.assertEqual(1, self.run_step(self.script, {"runs": dict(zip(("strings.yml", "instrumented.yml"), runs))}))
        self.assertIn("Strings, On-device tests", self.said)
        filters = {a[1].split("/workflows/")[1].split("/")[0]: a[a.index("--jq") + 1] for a in self.asked()}
        self.assertIn('contains("(API 30)")', filters["instrumented.yml"])
        self.assertTrue(all(MINE in a[1] and "status=success" in a[1] for a in self.asked()))


class PlayArchive(Shell):
    script = step("aab.yml", "publish", "Keep this release on its own tag")

    def keep(self, releases):
        for folder, name in (("out-aab", "RoshanKhata-release.aab"), ("r8-map", "mapping.txt")):
            (self.work / folder).mkdir(exist_ok=True)
            (self.work / folder / name).write_text(name)
        self.assertEqual(0, self.run_step(self.script, {"releases": releases}, CODE="4", NAME="1.3.0"), self.said)
        return next(a for a in reversed(self.asked()) if a[:2] == ["release", "create"])

    def test_a_release_keeps_its_bundle_map_hashes_and_commit(self):
        made = self.keep({})
        self.assertEqual("play-v4", made[2])
        self.assertEqual({"keep/RoshanKhata-1.3.0-4.aab", "keep/r8-map-4.zip", "keep/SHA256SUMS.txt"}, {x for x in made if x.startswith("keep/")})
        self.assertEqual(MINE, made[made.index("--target") + 1])
        sums = (self.work / "keep/SHA256SUMS.txt").read_text()
        self.assertIn(hashlib.sha256(b"RoshanKhata-release.aab").hexdigest(), sums)
        self.assertEqual(2, len(sums.splitlines()))
        self.assertIn("versionCode: 4", (self.work / "notes.txt").read_text())

    def test_an_archive_is_never_overwritten(self):
        self.assertEqual("play-v4-run77", self.keep({"play-v4": ""})[2])


if __name__ == "__main__":
    unittest.main()
