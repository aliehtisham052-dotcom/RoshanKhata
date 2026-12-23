#!/usr/bin/env python3
"""scripts/live_switch.py against stand-ins for gh and the public address (23 Dec 2026, BC-2645). Invented repo, no network."""
import json
import pathlib
import sys
import types
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import live_switch as ls  # noqa: E402


class Fake:
    """A pretend GitHub: the release may or may not exist; uploads land in `public`."""

    def __init__(self, exists=True, public=None, fail=None):
        self.exists, self.public, self.fail, self.calls = exists, public, fail, []

    def run(self, args):
        self.calls.append(args)
        ok = types.SimpleNamespace(returncode=0, stderr="")
        bad = types.SimpleNamespace(returncode=1, stderr="refused")
        if self.fail and args[:2] == self.fail:
            return bad
        if args[:2] == ["release", "view"]:
            return ok if self.exists else bad
        if args[:2] == ["release", "create"]:
            self.exists = True
            return ok
        if args[:2] == ["release", "upload"]:
            self.public = pathlib.Path(args[3]).read_text()
            return ok
        raise AssertionError(args)

    def read(self, repo):
        return self.public


def go(fake, *argv):
    lines = []
    code = ls.main(list(argv) + ["--repo", "made/up"], out=lines.append, runner=fake.run, reader=fake.read)
    return code, "\n".join(lines)


class LiveSwitch(unittest.TestCase):
    def test_the_file_says_both_things_and_the_apps_read_it_so(self):
        self.assertEqual({"live": False, "seal": True}, json.loads(ls.make_text(False, True)))
        self.assertIn("STOPPED", ls.meaning('{"live": false}'))
        self.assertIn("RUNS", ls.meaning('{"live": true}'))
        self.assertIn("RUNS", ls.meaning("{}"))  # an absent key allows, as LiveControl does
        self.assertIn("time-stamp requests STOPPED", ls.meaning('{"live": true, "seal": false}'))
        self.assertIn("unreadable", ls.meaning("not json"))

    def test_without_apply_nothing_is_changed(self):
        f = Fake()
        code, said = go(f, "off")
        self.assertEqual(0, code)
        self.assertEqual([], f.calls)
        self.assertIn("Nothing changed", said)

    def test_show_only_reads(self):
        f = Fake(public='{"live": false, "seal": true}')
        code, said = go(f, "show")
        self.assertEqual((0, []), (code, f.calls))
        self.assertIn("STOPPED", said)
        self.assertIn("no file (404)", go(Fake(public=None), "show")[1])

    def test_off_writes_the_file_and_reads_it_back(self):
        f = Fake(exists=True)
        code, said = go(f, "off", "--apply")
        self.assertEqual(0, code, said)
        self.assertEqual({"live": False, "seal": True}, json.loads(f.public))
        self.assertIn("--clobber", f.calls[-1])
        self.assertIn("Done: live sync STOPPED", said)

    def test_the_release_is_made_when_there_is_none_and_never_becomes_the_latest(self):
        f = Fake(exists=False)
        self.assertEqual(0, go(f, "off", "--apply")[0])
        made = next(c for c in f.calls if c[:2] == ["release", "create"])
        self.assertIn("--prerelease", made)
        self.assertIn("--latest=false", made)

    def test_on_and_a_stopped_seal_are_written_as_asked(self):
        f = Fake()
        go(f, "on", "--seal", "off", "--apply")
        self.assertEqual({"live": True, "seal": False}, json.loads(f.public))

    def test_a_refused_upload_is_a_failure_not_a_done(self):
        f = Fake(fail=["release", "upload"])
        code, said = go(f, "off", "--apply")
        self.assertEqual(1, code)
        self.assertNotIn("Done", said)

    def test_a_public_address_that_still_shows_the_old_file_is_not_a_done(self):
        f = Fake(public='{"live": true, "seal": true}\n')
        f.read = lambda repo: '{"live": true, "seal": true}\n'
        code, said = go(f, "off", "--apply")
        self.assertEqual(1, code)
        self.assertIn("does not yet show", said)


if __name__ == "__main__":
    unittest.main()
