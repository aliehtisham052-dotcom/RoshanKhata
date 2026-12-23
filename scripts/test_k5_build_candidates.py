#!/usr/bin/env python3
"""The card builder writes the app's own sentences (BC-2610, 23 Dec 2026): a rerun of k5_build_candidates.py brought back two the app
had mended. Every card whose exception is in the app under the same id and concept must say what the app says. Writes no file.

    python3 -I scripts/test_k5_build_candidates.py
"""
import importlib.util
import pathlib
import re
import unittest

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
spec = importlib.util.spec_from_file_location("k5", HERE / "k5_build_candidates.py")
k5 = importlib.util.module_from_spec(spec)
spec.loader.exec_module(k5)


class BuilderSaysWhatTheAppSays(unittest.TestCase):
    def test_no_old_sentence(self):
        xml = (ROOT / "app/src/main/res/values/strings.xml").read_text(encoding="utf-8")
        said = {k: v.replace("\\'", "'").replace('\\"', '"').replace("&amp;", "&")
                for k, v in re.findall(r'<string name="(hudhud_kn_\w+)">(.*?)</string>', xml, re.S)}
        atoms = {}
        for line in (ROOT / "shared/hudhud/knowledge/atoms.tsv").read_text(encoding="utf-8").splitlines():
            if line and not line.startswith("#"):
                c = line.split("\t")
                atoms[c[0]] = c
        checked = 0
        for r in k5.build():
            a = atoms.get(r["id"])
            if not a or a[2] != r["concept"]:
                continue
            for i, field in ((3, "title"), (4, "definition"), (5, "example"), (6, "exception")):
                self.assertEqual(said.get(a[i], a[i]), r[field], f"{r['id']} {field}")
                checked += 1
        self.assertGreater(checked, 200)


if __name__ == "__main__":
    unittest.main()
