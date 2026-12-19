import sys
import unittest
from fractions import Fraction
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import number_words as N
import validate_exam_cases as V


def P(s):
    return N.parse_amount(s)


class NumberWordsTest(unittest.TestCase):
    def test_roman_urdu_forms(self):
        for words, value in [("paanch sau", 500), ("do hazar", 2000), ("dhai hazar", 2500), ("dhai sau", 250), ("sawa lakh", 125000),
                             ("sawa do hazar", 2250), ("saadhe teen hazar", 3500), ("saarhe teen hazar", 3500), ("dedh hazar", 1500),
                             ("derh sau", 150), ("paune do lakh", 175000), ("chhe sau chalees", 640), ("saat sau pachaas", 750),
                             ("chaar hazar aath sau", 4800), ("ek lakh pachas hazar", 150000), ("do crore", 20000000), ("sau", 100),
                             ("aadha lakh", 50000), ("pachees hazar", 25000), ("barah sau", 1200), ("das hazar", 10000), ("teen", 3)]:
            self.assertEqual(P(words), value, words)

    def test_other_scripts(self):
        for words, value in [("پانچ سو", 500), ("دو ہزار", 2000), ("ساڑھے تین ہزار", 3500), ("ڈیڑھ ہزار", 1500), ("ڈھائی سو", 250),
                             ("چھ سو چالیس", 640), ("سات سو پچاس", 750), ("पाँच सौ", 500), ("पांच सौ", 500), ("दो हज़ार", 2000), ("दो हजार", 2000),
                             ("साढ़े तीन हज़ार", 3500), ("डेढ़ हज़ार", 1500), ("ढाई सौ", 250), ("छह सौ चालीस", 640), ("सवा लाख", 125000),
                             ("پچاس ہزار", 50000), ("पचास हज़ार", 50000)]:
            self.assertEqual(P(words), value, words)

    def test_digits_english_and_k(self):
        for words, value in [("5000", 5000), ("5,000", 5000), ("1,00,000", 100000), ("۵۰۰۰", 5000), ("५०००", 5000), ("5k", 5000), ("2.5k", 2500),
                             ("5 hazar", 5000), ("2.5 lakh", 250000), ("saadhe 5 hazar", 5500), ("five hundred", 500), ("two thousand five hundred", 2500),
                             ("twenty five", 25), ("one lakh", 100000), ("Five-Hundred", 500)]:
            self.assertEqual(P(words), value, words)

    def test_not_a_number(self):
        for words in ["", "Kamran", "saadhe", "sath", "do teen", "hello 500", "paanch sau Kamran"]:
            self.assertIsNone(P(words), words)

    def test_numbers_in_a_sentence(self):
        got = N.numbers_in_text("Kamran ne paanch sau aur Hina ko do hazar diye")
        self.assertEqual(got, {Fraction(500), Fraction(2000)})
        self.assertEqual(N.numbers_in_text("do hazar paanch sau"), {Fraction(2500)})            # one number, not 2000 and 500
        self.assertEqual(N.numbers_in_text("Kamran ke paas 7 din hain"), {Fraction(7)})
        self.assertEqual(N.numbers_in_text("हीना ने पाँच सौ दिए"), {Fraction(500)})

    def test_value_not_spelling(self):
        self.assertTrue(N.same_value_in_text("5000", "Kamran ne paanch hazar diye"))
        self.assertTrue(N.same_value_in_text("paanch hazar", "Kamran ne 5,000 diye"))
        self.assertTrue(N.same_value_in_text("500", "Hina ko پانچ سو diye"))
        self.assertTrue(N.same_value_in_text("2500", "Hina ko dhai hazar diye"))
        self.assertTrue(N.same_value_in_text("250", "ढाई सौ"))
        # negatives: a number the sentence does not say stays fabricated
        self.assertFalse(N.same_value_in_text("6000", "Kamran ne paanch hazar diye"))
        self.assertFalse(N.same_value_in_text("2000", "Hina ko do hazar paanch sau diye"))
        self.assertFalse(N.same_value_in_text("500", "Hina ko paanch hazar diye"))
        self.assertFalse(N.same_value_in_text("5", "Hina ko paanch hazar diye"))
        self.assertFalse(N.same_value_in_text("Kamran", "Kamran ne paanch hazar diye"))

    def test_word_table_has_no_conflicts(self):
        keys = {}
        for value, forms in N.SMALL.items():
            for f in forms.split("|"):
                if f.endswith("3") and f[:-1].isalpha():
                    continue
                k = N._roman_key(N._fold(f))
                self.assertEqual(keys.setdefault(k, value), value, f)
        for k in keys:
            self.assertNotIn(k, N._MULT)
        self.assertEqual(sorted(set(keys.values()))[:3], [1, 2, 3])
        self.assertEqual(set(range(1, 100)), set(keys.values()))

    def test_generator_amounts_all_read(self):
        import gen_direction_pairs as g
        for value, roman, urdu, deva in g.AMOUNTS:
            for form in (roman, urdu, deva, str(value)):
                self.assertEqual(P(form), value, form)

    def test_validator_uses_this_reader(self):
        self.assertIs(V.number_words, N)


if __name__ == "__main__":
    unittest.main()
