#!/usr/bin/env python3
"""The two rules check_strings.py gained on 23 Dec 2026, each shown catching the line that was wrong (BC-2760, BC-2764)."""
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import check_strings  # noqa: E402


def file_of(*lines: str) -> pathlib.Path:
    f = tempfile.NamedTemporaryFile("w", suffix=".xml", delete=False, encoding="utf-8")
    with f:
        f.write("<resources>" + "".join(lines) + "</resources>")
    return pathlib.Path(f.name)


class CheckStringsTest(unittest.TestCase):

    def direction(self, text: str, name: str = "a", folder: str = "values-ur"):
        return check_strings.direction_failures(folder, file_of(f'<string name="{name}">{text}</string>'))

    def test_a_line_led_by_a_name_or_latin_letters_is_caught(self):
        self.assertEqual(1, len(self.direction("%1$s کا حساب")))
        self.assertEqual(1, len(self.direction("Google کے ساتھ جاری رکھیں")))
        self.assertEqual([], self.direction("\\u200F%1$s کا حساب"))
        self.assertEqual([], self.direction("حساب %1$s"))
        # A figure takes the line's own direction; a line with no Urdu word in it is the name's.
        self.assertEqual([], self.direction("%1$d گاہک"))
        self.assertEqual([], self.direction("%1$s · %2$s"))
        self.assertEqual([], self.direction("Google %1$s", folder="values-hi"))

    def test_a_number_range_is_caught(self):
        self.assertEqual(1, len(self.direction("ربیع %1$d-%2$02d")))
        self.assertEqual(1, len(self.direction("دن 31–60")))
        self.assertEqual([], self.direction("دن \\u206631–60\\u2069"))

    def test_turn_off_and_close_must_differ(self):
        same = file_of('<string name="close">بند کریں</string>', '<string name="radar_turn_off">بند کریں</string>')
        self.assertEqual(1, len(check_strings.turn_off_failures("values-ur", same)))
        other = file_of('<string name="close">بند کریں</string>', '<string name="radar_turn_off">آف کریں</string>')
        self.assertEqual([], check_strings.turn_off_failures("values-ur", other))


if __name__ == "__main__":
    unittest.main()
