#!/usr/bin/env python3
"""Tests for scripts/check_visibility.py (BC-503): each way a public signature can name an internal type is caught,
and each way it cannot is not blamed."""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_visibility as cv  # noqa: E402


def tree(files):
    d = tempfile.mkdtemp()
    for name, text in files.items():
        path = os.path.join(d, "app/src/main/java/x", name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(text)
    return d


CUBE = "package x\n\ninternal class KtxCube(val size: Int)\n"


class CheckVisibilityTest(unittest.TestCase):
    def test_the_ktx_upload_shape_is_caught(self):
        d = tree({"Cube.kt": CUBE, "Ktx.kt": "package x\n\nobject Ktx {\n    fun upload(engine: Any, cube: KtxCube): Int = cube.size\n}\n"})
        self.assertEqual([(f[1], f[2]) for f in cv.scan(d)], [(4, "KtxCube")])

    def test_internal_private_and_protected_members_are_fine(self):
        for word in ("internal", "private", "protected"):
            d = tree({"Cube.kt": CUBE, "Ktx.kt": f"package x\n\nopen class Ktx {{\n    {word} fun upload(cube: KtxCube): Int = cube.size\n}}\n"})
            self.assertEqual(cv.scan(d), [], word)

    def test_an_internal_holder_is_fine(self):
        d = tree({"Cube.kt": CUBE, "Ktx.kt": "package x\n\ninternal object Ktx {\n    fun upload(cube: KtxCube): Int = cube.size\n}\n"})
        self.assertEqual(cv.scan(d), [])

    def test_a_public_top_level_function_is_caught(self):
        d = tree({"Cube.kt": CUBE, "T.kt": "package x\n\nfun top(c: KtxCube): Int = c.size\n"})
        self.assertEqual([f[1] for f in cv.scan(d)], [3])

    def test_a_return_type_counts(self):
        d = tree({"Cube.kt": CUBE, "R.kt": "package x\n\nobject R {\n    fun make(n: Int): KtxCube = KtxCube(n)\n}\n"})
        self.assertEqual(len(cv.scan(d)), 1)

    def test_a_body_that_only_uses_the_type_is_fine(self):
        d = tree({"Cube.kt": CUBE, "Ktx.kt": "package x\n\nobject Ktx {\n    fun cubemap(bytes: ByteArray): Int = KtxCube(bytes.size).size\n}\n"})
        self.assertEqual(cv.scan(d), [])

    def test_a_name_also_declared_elsewhere_is_not_guessed(self):
        d = tree({"Cube.kt": CUBE, "Other.kt": "package x\n\nclass Holder {\n    class KtxCube\n}\n",
                  "Ktx.kt": "package x\n\nobject Ktx {\n    fun upload(cube: KtxCube): Int = 1\n}\n"})
        self.assertEqual(cv.scan(d), [])

    def test_the_repo_itself_is_clean(self):
        root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
        self.assertEqual(cv.scan(root), [])

    def test_the_built_in_self_test_passes(self):
        self.assertEqual(cv.self_test(), 0)


if __name__ == "__main__":
    unittest.main()
