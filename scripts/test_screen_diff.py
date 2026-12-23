#!/usr/bin/env python3
"""screen_diff.py on made-up pictures: what changed is found, what did not is not, and a broken set is never "no change"."""
import csv, sys, tempfile, unittest, zipfile
from pathlib import Path

import cv2
import numpy as np

sys.path.insert(0, str(Path(__file__).parent))
import screen_diff


def screen(words="Rs 28,950", x=30, colour=(58, 94, 27)):
    im = np.full((400, 300, 3), 245, np.uint8)
    cv2.rectangle(im, (15, 20), (285, 110), colour, -1)
    cv2.putText(im, words, (x, 75), cv2.FONT_HERSHEY_SIMPLEX, 1, (255, 255, 255), 2, cv2.LINE_AA)
    return im


class ScreenDiff(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        self.t = Path(t.name)
        self.put("a", "en/home.png", screen())
        self.put("a", "ur/home.png", screen())

    def put(self, where, name, im):
        f = self.t / where / name
        f.parent.mkdir(parents=True, exist_ok=True)
        cv2.imwrite(str(f), im)

    def go(self, *extra, after="b", out="o"):
        code = screen_diff.main([str(self.t / "a"), str(self.t / after), "--out", str(self.t / out), *map(str, extra)])
        f = self.t / out / "changes.csv"
        return code, list(csv.DictReader(f.read_text(encoding="utf-8").splitlines())) if f.exists() else None

    def test_same(self):
        self.put("b", "en/home.png", screen()); self.put("b", "ur/home.png", screen())
        self.assertEqual((0, []), self.go())

    def test_moved_words_are_found_and_the_other_look_is_not_blamed(self):
        self.put("b", "en/home.png", screen(x=34)); self.put("b", "ur/home.png", screen())
        code, rows = self.go()
        self.assertEqual((1, ["en/home.png"]), (code, [r["screen"] for r in rows]))
        self.assertTrue((self.t / "o" / rows[0]["sheet"]).exists())

    def test_one_shade_of_colour_is_listed_as_faint(self):
        self.put("b", "en/home.png", screen(colour=(60, 96, 29))); self.put("b", "ur/home.png", screen())
        code, rows = self.go()
        self.assertEqual((1, "faint"), (code, rows[0]["state"]))

    def test_missing_first_then_size_then_most_changed(self):
        self.put("a", "x/big.png", screen()); self.put("a", "x/small.png", screen())
        self.put("b", "ur/home.png", np.vstack([screen(), screen()]))
        self.put("b", "x/big.png", 255 - screen()); self.put("b", "x/small.png", screen(words="Rs 28,951"))
        self.put("b", "x/new.png", screen())
        code, rows = self.go()
        self.assertEqual(1, code)
        self.assertEqual(["en/home.png", "ur/home.png"], [r["screen"] for r in rows[:2]])
        self.assertEqual(["MISSING", "SIZE"], [r["state"] for r in rows[:2]])
        self.assertLess([r["screen"] for r in rows].index("x/big.png"), [r["screen"] for r in rows].index("x/small.png"))

    def test_an_approval_holds_for_that_picture_only(self):
        self.put("b", "en/home.png", screen(x=34)); self.put("b", "ur/home.png", screen())
        self.go()
        ap = self.t / "o" / "approvals.csv"
        ap.write_text(ap.read_text().rstrip("\r\n,") + ",yes\n")
        self.assertEqual(0, self.go("--approvals", ap, out="o2")[0])
        self.put("b", "en/home.png", screen(x=40))
        self.assertEqual(1, self.go("--approvals", ap, out="o3")[0])

    def test_the_zip_inside_and_the_empty_zip(self):
        self.put("b", "en/home.png", screen()); self.put("b", "ur/home.png", screen())
        with zipfile.ZipFile(self.t / "good.zip", "w") as z:
            for f in (self.t / "b").rglob("*.png"):
                z.write(f, "screen-proof/" + str(f.relative_to(self.t / "b")))
        self.assertEqual(0, self.go(after="good.zip")[0])
        with zipfile.ZipFile(self.t / "empty.zip", "w") as z:
            z.writestr("screen-proof/", "")
        self.assertEqual((2, None), self.go(after="empty.zip", out="o2"))

    def test_an_unreadable_picture_is_an_error(self):
        self.put("b", "ur/home.png", screen())
        (self.t / "b/en").mkdir(parents=True); (self.t / "b/en/home.png").write_bytes(b"not a picture")
        self.assertEqual(2, self.go()[0])

    def test_old_sheets_are_never_mixed_in(self):
        self.put("b", "en/home.png", screen(x=34)); self.put("b", "ur/home.png", screen())
        self.go()
        self.assertEqual(2, self.go()[0])


if __name__ == "__main__":
    unittest.main()
