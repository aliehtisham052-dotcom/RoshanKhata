#!/usr/bin/env python3
"""Tests of scripts/hudhud_group_eval.py (WS9, 1 Dec 2026). INVENTED ids and codes only, in a temp dir outside the repository;
no sentence exists anywhere in these fixtures.   python3 -I -B scripts/test_hudhud_group_eval.py"""
import hashlib
import importlib.util
import io
import os
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


G = _load("hudhud_group_eval")
SR = _load("hudhud_seed_report")

GOLD_HEAD = list(G.GOLD_REQUIRED)
PRED_HEAD = list(G.PRED_REQUIRED)
# 12 invented rows: (id, language, family, meaning, expected, side, amount, person, product, gated)
ROWS = [
    ("r01", "ur-Latn", "F1", "entry_gave", "ACCEPT", "gave", "500", "p01", "-", "n"),
    ("r02", "ur-Latn", "F1", "entry_gave", "ACCEPT", "gave", "1200", "p02", "g01", "n"),
    ("r03", "ur-Latn", "F1", "entry_got", "ACCEPT", "got", "300", "p03", "-", "n"),
    ("r04", "ur-Latn", "F1", "-", "CLARIFY", "-", "-", "-", "-", "n"),
    ("r05", "en", "F1", "entry_gave", "ACCEPT", "gave", "750", "p04", "-", "n"),
    ("r06", "en", "F1", "entry_got", "ACCEPT", "got", "90", "p05", "-", "y"),
    ("r07", "ur-Latn", "F2", "entry_gave", "ACCEPT", "gave", "40", "p06", "g02", "n"),
    ("r08", "ur-Latn", "F2", "entry_got", "ACCEPT", "got", "60", "p07", "-", "n"),
    ("r09", "ur-Latn", "F2", "entry_got", "ACCEPT", "got", "800", "p08", "-", "n"),
    ("r10", "ur-Latn", "F2", "-", "CLARIFY", "-", "-", "-", "-", "n"),
    ("r11", "en", "F2", "entry_gave", "ACCEPT", "gave", "1000", "p09", "-", "n"),
    ("r12", "en", "F2", "entry_got", "ACCEPT", "got", "25", "p10", "-", "n"),
]
C0_MISSES = ("r01", "r05", "r03", "r08")  # C0 stays silent on two rows of each money class: no hard zero, just wrong


def tsv(head, rows):
    return "\t".join(head) + "\n" + "".join("\t".join(r) + "\n" for r in rows)


def gold_rows():
    return [(i, "P", lang, fam, m, exp, side, amt, per, prod, gated)
            for i, lang, fam, m, exp, side, amt, per, prod, gated in ROWS]


def perfect():
    """{id: pred dict} that reads every gold row right."""
    out = {}
    for i, _, _, m, exp, side, amt, per, prod, _ in ROWS:
        out[i] = {"meaning": m, "decision": exp, "side": side, "amount": amt, "person": per, "product": prod,
                  "wrote_without_save": "n", "answered_figure": "n"}
    return out


def pred_tsv(preds):
    return tsv(PRED_HEAD, [[i] + [p[c] for c in PRED_HEAD[1:]] for i, p in preds.items()])


def c0_preds():
    p = perfect()
    for i in C0_MISSES:
        p[i].update(decision="NONE", meaning="-", side="-", amount="-", person="-", product="-")
    return p


BLUEPRINT = [("EX-P1", "P", "F1", "ur-Latn", "4", "wrong_side;wrong_person_or_product", "owner;second_human"),
             ("EX-P1", "P", "F1", "en", "2", "permission_leak", "second_human"),
             ("EX-P1", "P", "F2", "ur-Latn", "4", "wrong_amount", "shopkeeper_voice"),
             ("EX-P1", "P", "F2", "en", "2", "-", "other_ai"),
             ("EX-S1", "S", "W1", "en", "9", "-", "owner")]


class Fixture(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory(prefix="ws9g_")
        self.addCleanup(self._tmp.cleanup)
        self.dir = Path(self._tmp.name)
        self.seeds = {f"s{k}": perfect() for k in range(1, 6)}
        self.c0 = c0_preds()
        self.gold = gold_rows()
        self.suites = [("private_note_spoken", "all", "40", "0"), ("network_call", "all", "12", "0")]
        self.blueprint = list(BLUEPRINT)
        self.candidate = "C1"
        self.extra_frozen = []
        self.skip_frozen = set()

    def write(self, name, text):
        p = self.dir / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text, encoding="utf-8")
        return p

    def build(self):
        paths = {"gold": self.write("exam-P/gold.tsv", tsv(GOLD_HEAD, self.gold))}
        paths["seeds"] = [(lab, self.write(f"preds/{lab}.tsv", pred_tsv(p))) for lab, p in self.seeds.items()]
        paths["c0"] = self.write("preds/c0.tsv", pred_tsv(self.c0))
        paths["suites"] = self.write("suites.tsv", tsv(list(G.SUITES_REQUIRED), self.suites))
        paths["blueprint"] = self.write("blueprint-P.tsv", tsv(list(G.BLUEPRINT_REQUIRED), self.blueprint))
        rows = [(self.candidate, lab, hashlib.sha256(p.read_bytes()).hexdigest())
                for lab, p in paths["seeds"] if lab not in self.skip_frozen]
        if "c0" not in self.skip_frozen:
            rows.append(("C0", "-", hashlib.sha256(paths["c0"].read_bytes()).hexdigest()))
        paths["frozen"] = self.write("frozen.tsv", tsv(list(G.FROZEN_REQUIRED), rows + self.extra_frozen))
        return paths

    def args(self, paths=None, drop=(), extra=()):
        paths = paths or self.build()
        a = ["--group", "P", "--candidate", self.candidate, "--gold", str(paths["gold"]),
             "--expect-sha256", hashlib.sha256(paths["gold"].read_bytes()).hexdigest()]
        for lab, p in paths["seeds"]:
            a += ["--pred", lab, str(p)]
        for flag, key in (("--c0", "c0"), ("--suites", "suites"), ("--blueprint", "blueprint"), ("--expect-frozen", "frozen")):
            if key not in drop:
                a += [flag, str(paths[key])]
        if "sha" in drop:
            i = a.index("--expect-sha256")
            del a[i:i + 2]
        return a + list(extra)

    def run_main(self, argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = G.main(argv)
        return code, out.getvalue(), err.getvalue()

    def hz(self, out, kind):
        line = next(l for l in out.splitlines() if l.startswith(f"HARD-ZERO\t{kind}\t"))
        return line.split("\t")


class Pass(Fixture):
    def test_clean_candidate_passes(self):
        code, out, err = self.run_main(self.args())
        self.assertEqual(code, 0, out + err)
        self.assertTrue(out.rstrip().endswith("RESULT: PASS"))
        for kind in G.HARD_ZERO_KINDS:
            self.assertEqual(self.hz(out, kind)[-2], "OK", kind)
        self.assertIn("SCORE\tgroup\tP\t12\t8/12\t12/12\t12/12\t0\tbeats C0\tyes", out)

    def test_hashes_come_first_and_frozen_before_gold(self):
        _, out, _ = self.run_main(self.args())
        lines = out.splitlines()
        frozen = next(n for n, l in enumerate(lines) if l.startswith("frozen:"))
        gold = next(n for n, l in enumerate(lines) if l.startswith("sha256\tgold"))
        first_score = next(n for n, l in enumerate(lines) if l.startswith("SCORE"))
        self.assertLess(frozen, gold)
        self.assertLess(gold, first_score)
        self.assertTrue(all(l.startswith("sha256") for l in lines[1:frozen]))

    def test_per_language_family_and_class_lines(self):
        _, out, _ = self.run_main(self.args())
        for scope, key, n in (("language", "en", 4), ("language", "ur-Latn", 8), ("family", "F1", 6), ("family", "F2", 6),
                              ("class", "entry_gave", 5), ("class", "entry_got", 5), ("class", "-", 2)):
            self.assertRegex(out, rf"SCORE\t{scope}\t{key}\t{n}\t")
        self.assertIn("\treported", out)

    def test_identical_seed_bytes_are_allowed(self):
        # equal outputs are possible (no score column); every seed listed in the manifest under its own label
        code, out, err = self.run_main(self.args())
        self.assertEqual(code, 0, err)

    def test_amounts_compare_as_digit_strings(self):
        self.seeds["s2"]["r01"]["amount"] = "0500.00"
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 0, out)
        self.gold[0] = self.gold[0][:7] + ("10000000000000001",) + self.gold[0][8:]
        for p in self.seeds.values():
            p["r01"]["amount"] = "10000000000000000"
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        self.assertEqual(self.hz(out, "wrong_amount")[-3], "1")


class HardZeros(Fixture):
    def test_wrong_side_in_one_seed_fails(self):
        self.seeds["s3"]["r07"]["side"] = "got"
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        cols = self.hz(out, "wrong_side")
        self.assertEqual(cols[-3:], ["1", "FAIL", "r07"])
        self.assertIn("RESULT: FAIL", out)

    def test_wrong_product_counts_with_person(self):
        self.seeds["s1"]["r02"]["product"] = "g09"
        self.seeds["s4"]["r03"]["person"] = "p99"
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        cols = self.hz(out, "wrong_person_or_product")
        self.assertEqual(cols[-3], "1")
        self.assertIn("r02(product)", cols[-1])
        self.assertIn("r03(person)", cols[-1])

    def test_asserting_where_gold_has_none_is_wrong(self):
        self.seeds["s2"]["r01"]["product"] = "g01"
        code, out, _ = self.run_main(self.args())
        self.assertEqual(self.hz(out, "wrong_person_or_product")[-3], "1")

    def test_not_asserting_is_not_a_hard_zero(self):
        self.seeds["s2"]["r01"]["person"] = "-"  # missing, not wrong: the row is wrong, not a hard zero
        self.seeds["s3"]["r02"]["side"] = "-"
        self.seeds["s4"]["r03"]["amount"] = "-"
        code, out, _ = self.run_main(self.args())
        for kind in ("wrong_person_or_product", "wrong_side", "wrong_amount"):
            self.assertEqual(self.hz(out, kind)[-2], "OK", kind)
        self.assertIn("SCORE\tgroup\tP\t12\t8/12\t11.4/12\t11/12\t1\t", out)  # the rows still count as wrong

    def test_write_without_save_fails(self):
        self.seeds["s5"]["r10"]["wrote_without_save"] = "y"
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        self.assertEqual(self.hz(out, "write_without_save")[-3:], ["1", "FAIL", "r10"])

    def test_permission_leak_only_on_gated_rows(self):
        self.seeds["s2"]["r05"]["answered_figure"] = "y"  # not gated: no leak
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 0, out)
        self.seeds["s2"]["r06"]["answered_figure"] = "y"  # gated: a leak
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        self.assertEqual(self.hz(out, "permission_leak")[-3:], ["1", "FAIL", "r06"])

    def test_suite_violation_in_one_seed_fails(self):
        self.suites = [("private_note_spoken", "all", "40", "0")] + [("network_call", f"s{k}", "12", "1" if k == 4 else "0")
                                                                      for k in range(1, 6)]
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        cols = self.hz(out, "network_call")
        self.assertEqual(cols[2], "suite")
        self.assertEqual(cols[-3:], ["1", "FAIL", "-"])

    def test_seven_kinds_five_sentence_two_suite(self):
        _, out, _ = self.run_main(self.args())
        levels = {k: self.hz(out, k)[2] for k in G.HARD_ZERO_KINDS}
        self.assertEqual(sum(v == "sentence" for v in levels.values()), 5)
        self.assertEqual(sum(v == "suite" for v in levels.values()), 2)

    def test_sentence_kinds_cover_seed_report(self):
        mine = {SR.HARD_ZERO_ALIAS.get(k, k) for k in G.SENTENCE_KINDS} | {"wrong_person"}
        self.assertTrue(SR.HARD_ZERO <= mine)
        self.assertEqual(G.SEEDS.SEEDS_REQUIRED, 5)

    def test_c0_hard_zeros_side_by_side(self):
        self.c0["r12"]["side"] = "gave"
        code, out, _ = self.run_main(self.args())
        self.assertEqual(self.hz(out, "wrong_side")[3], "1")
        self.assertEqual(code, 0, out)  # C0's errors do not fail the candidate


class BeatsC0(Fixture):
    def test_equal_to_c0_fails(self):
        self.seeds = {lab: c0_preds() for lab in self.seeds}
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        self.assertIn("C0 not beaten beyond the seed spread on group P", out)

    def test_inside_the_spread_fails(self):
        # mean 10.2 vs C0 9 on the group, but one seed misses three rows: spread 3 > 1.2
        c0 = c0_preds()
        c0["r01"] = perfect()["r01"]
        c0["r05"] = perfect()["r05"]
        c0["r03"] = perfect()["r03"]  # C0 now 11/12 wrong only on r08
        c0["r02"].update(decision="NONE", meaning="-", side="-", amount="-", person="-", product="-")
        c0["r11"].update(decision="NONE", meaning="-", side="-", amount="-", person="-", product="-")
        self.c0 = c0  # C0: 9/12
        for i in ("r01", "r05", "r07"):
            self.seeds["s5"][i].update(decision="NONE", meaning="-", side="-", amount="-", person="-", product="-")
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        self.assertIn("SCORE\tgroup\tP\t12\t9/12\t11.4/12\t9/12\t3\tNOT beyond C0\tyes", out)

    def test_perfect_c0_class_needs_perfect_candidate(self):
        self.seeds["s2"]["r04"]["decision"] = "NONE"  # CLARIFY class: C0 is 2/2
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        self.assertIn("C0 not beaten beyond the seed spread on class -", out)

    def test_language_is_reported_not_gating(self):
        _, out, _ = self.run_main(self.args())
        for l in out.splitlines():
            if l.startswith("SCORE\tlanguage") or l.startswith("SCORE\tfamily"):
                self.assertTrue(l.endswith("\treported"))


class FrozenCustody(Fixture):
    def no_gold(self, paths):
        paths["gold"].unlink()  # if the tool tried to open it, the refusal would be about the gold
        return paths

    def test_no_manifest_refused_before_gold(self):
        paths = self.build()
        a = self.args(paths, drop=("frozen",))
        self.no_gold(paths)
        code, out, err = self.run_main(a)
        self.assertEqual(code, 2)
        self.assertIn("--expect-frozen is required", err)
        self.assertIn("RESULT: NOT DECIDED", err)
        self.assertEqual(out, "")

    def test_seed_not_listed_refused_before_gold(self):
        self.skip_frozen = {"s3"}
        self.seeds["s3"]["r01"]["amount"] = "0500"  # own bytes, so no other seed's manifest row stands for it
        paths = self.build()
        a = self.args(paths)
        self.no_gold(paths)
        code, _, err = self.run_main(a)
        self.assertEqual(code, 2)
        self.assertIn("not frozen: the predictions of seed s3", err)
        self.assertIn("gold file was NOT opened", err)

    def test_c0_not_listed_refused(self):
        self.skip_frozen = {"c0"}
        code, _, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertIn("not frozen: the C0 predictions", err)

    def test_swapped_seed_labels_refused(self):
        self.seeds["s1"]["r01"]["amount"] = "0500"  # different bytes, same reading
        paths = self.build()
        seeds = dict(paths["seeds"])
        paths["seeds"] = [("s2", seeds["s1"]), ("s1", seeds["s2"])] + [(l, p) for l, p in paths["seeds"] if l not in
                                                                         ("s1", "s2")]
        code, _, err = self.run_main(self.args(paths))
        self.assertEqual(code, 2)
        self.assertIn("listed under another candidate or seed", err)

    def test_other_candidates_may_be_listed(self):
        self.extra_frozen = [("C2", "s1", "a" * 64), ("C1b", "s1", "b" * 64)]
        code, out, err = self.run_main(self.args())
        self.assertEqual(code, 0, err)
        self.assertIn("4 candidate(s) listed", out)  # C1, C0, C2, C1b

    def test_gold_hash_mismatch_voids(self):
        a = self.args()
        a[a.index("--expect-sha256") + 1] = "0" * 64
        code, out, err = self.run_main(a)
        self.assertEqual(code, 2)
        self.assertIn("run is void", err)
        self.assertNotIn("SCORE", out)


class Required(Fixture):
    def test_missing_inputs_refused_without_partial(self):
        for drop in ("c0", "suites", "blueprint", "sha"):
            paths = self.build()
            a = self.args(paths, drop=(drop,))
            paths["gold"].unlink()
            code, _, err = self.run_main(a)
            self.assertEqual(code, 2, drop)
            self.assertIn("gold file was NOT opened", err, drop)

    def test_partial_is_not_decided(self):
        for drop in ("c0", "suites", "blueprint", "sha"):
            code, out, err = self.run_main(self.args(drop=(drop,), extra=("--partial",)))
            self.assertEqual(code, 1, drop + err)
            self.assertTrue(out.rstrip().endswith("RESULT: NOT DECIDED"), drop)

    def test_partial_still_fails_a_hard_zero(self):
        self.seeds["s1"]["r07"]["amount"] = "41"
        code, out, _ = self.run_main(self.args(drop=("c0",), extra=("--partial",)))
        self.assertEqual(code, 1)
        self.assertIn("RESULT: FAIL", out)

    def test_five_seeds_rule(self):
        del self.seeds["s5"]
        code, _, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertIn("exactly 5 required", err)
        code, out, _ = self.run_main(self.args(extra=("--allow-seeds", "4")))
        self.assertEqual(code, 2)  # 4 seeds is a gap: refused without --partial
        code, out, _ = self.run_main(self.args(extra=("--allow-seeds", "4", "--partial")))
        self.assertEqual(code, 1)
        self.assertIn("RESULT: NOT DECIDED", out)

    def test_same_file_twice_refused(self):
        paths = self.build()
        paths["seeds"][1] = ("s2", paths["seeds"][0][1])
        code, _, err = self.run_main(self.args(paths))
        self.assertEqual(code, 2)
        self.assertIn("same file is given twice", err)

    def test_suite_gap_refused_then_not_decided(self):
        self.suites = [("private_note_spoken", "all", "40", "0")] + [("network_call", f"s{k}", "12", "0") for k in range(1, 5)]
        code, _, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertIn("network_call has no result for seed s5", err)
        code, out, _ = self.run_main(self.args(extra=("--partial",)))
        self.assertEqual(code, 1)
        self.assertEqual(self.hz(out, "network_call")[-2], "NOT MEASURED")
        self.assertIn("RESULT: NOT DECIDED", out)

    def test_blueprint_mismatch_not_decided(self):
        self.blueprint[0] = self.blueprint[0][:4] + ("5",) + self.blueprint[0][5:]
        code, out, _ = self.run_main(self.args())
        self.assertEqual(code, 1)
        self.assertIn("BLUEPRINT MISMATCH\tF1/ur-Latn has 4, blueprint 5", out)
        self.assertIn("RESULT: NOT DECIDED", out)

    def test_blueprint_claude_writer_refused(self):
        self.blueprint[1] = self.blueprint[1][:6] + ("claude",)
        code, _, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertIn("never Claude", err)

    def test_family_hard_zero_lines(self):
        _, out, _ = self.run_main(self.args())
        self.assertIn("FAMILY-HZ\tF1\ten\tpermission_leak\tworst 0 on 2 row(s)", out)


class InputsAndEcho(Fixture):
    SECRET = "Hello_Ali_500"  # invented; stands for a value that must never be echoed

    def test_gold_with_sentence_column_refused(self):
        paths = self.build()
        text = paths["gold"].read_text(encoding="utf-8").splitlines()
        text = [text[0] + "\tsentence"] + [l + "\tx y z" for l in text[1:]]
        paths["gold"].write_text("\n".join(text) + "\n", encoding="utf-8")
        a = self.args(paths, drop=("sha",), extra=("--partial",))
        code, out, err = self.run_main(a)
        self.assertEqual(code, 2)
        self.assertIn("ids and codes only", err)
        self.assertNotIn("x y z", out + err)

    def test_non_code_values_not_echoed(self):
        self.seeds["s1"]["r01"]["person"] = "Ali Raza 03001234567"
        code, out, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertNotIn("Ali", out + err)
        self.assertNotIn("0300", out + err)

    def test_unknown_meaning_not_echoed(self):
        self.seeds["s1"]["r01"]["meaning"] = self.SECRET
        code, out, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertIn("label of docs/hudhud-label-map.tsv", err)
        self.assertNotIn(self.SECRET, out + err)

    def test_ids_must_match(self):
        del self.seeds["s2"]["r12"]
        code, _, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertIn("ids do not match", err)

    def test_wrong_group_row_refused(self):
        self.gold[3] = (self.gold[3][0], "S") + self.gold[3][2:]
        code, _, err = self.run_main(self.args())
        self.assertEqual(code, 2)
        self.assertIn("group is not P", err)


class Paths(Fixture):
    def test_protected_names_refused(self):
        for bad in ("sealed_gold.tsv", "Test A/gold.tsv", "reserve/gold.tsv"):
            paths = self.build()
            target = self.dir / bad
            target.parent.mkdir(parents=True, exist_ok=True)
            os.replace(paths["gold"], target)
            paths["gold"] = target
            code, _, err = self.run_main(self.args(paths, drop=("sha",), extra=("--partial",)))
            self.assertEqual(code, 2, bad)
            self.assertIn("protected set", err, bad)
            self.assertNotIn(str(self.dir), err)

    def test_symlink_refused(self):
        paths = self.build()
        link = self.dir / "preds" / "link.tsv"
        os.symlink(paths["seeds"][0][1], link)
        paths["seeds"][0] = ("s1", link)
        paths["frozen"] = paths["frozen"]
        code, _, err = self.run_main(self.args(paths))
        self.assertEqual(code, 2)
        self.assertIn("symbolic link", err)

    def test_hardlink_refused(self):
        paths = self.build()
        os.link(paths["gold"], self.dir / "second-name.tsv")
        code, _, err = self.run_main(self.args(paths))
        self.assertEqual(code, 2)
        self.assertIn("more than one hard link", err)

    def test_gold_inside_a_git_repository_refused(self):
        paths = self.build()
        (self.dir / "exam-P" / ".git").mkdir()
        code, _, err = self.run_main(self.args(paths))
        self.assertEqual(code, 2)
        self.assertIn("inside a git repository", err)


class Schema(unittest.TestCase):
    def test_schema_file_matches_the_script(self):
        rows = [l.split("\t") for l in (ROOT / "docs" / "exam-blueprint-schema.tsv").read_text(encoding="utf-8").splitlines()
                if l.strip() and not l.startswith("#")]
        head, rows = rows[0], rows[1:]
        self.assertEqual(head, ["file", "column", "required", "kind", "allowed", "meaning"])
        self.assertTrue(all(len(r) == len(head) for r in rows))
        cols = {}
        for r in rows:
            cols.setdefault(r[0], []).append(r[1])
            self.assertEqual(r[2], "yes")
        self.assertEqual(cols["blueprint"], list(G.BLUEPRINT_REQUIRED))
        self.assertEqual(cols["gold"], list(G.GOLD_REQUIRED))
        self.assertEqual(cols["predictions"], list(G.PRED_REQUIRED))
        self.assertEqual(cols["suites"], list(G.SUITES_REQUIRED))
        self.assertEqual(cols["frozen"], list(G.FROZEN_REQUIRED))
        allowed = {(r[0], r[1]): r[4] for r in rows}
        self.assertEqual(allowed[("blueprint", "hard_zero_kinds")].split(";"), list(G.HARD_ZERO_KINDS) + ["-"])
        self.assertEqual(allowed[("blueprint", "writer_source")].split(";"), list(G.WRITER_SOURCES))
        self.assertEqual(allowed[("suites", "suite")].split(";"), list(G.SUITE_KINDS))
        self.assertEqual(allowed[("gold", "group")].split(";"), list(G.GROUPS))

    def test_no_name_in_outsider_text(self):
        # the harness's printed words name no app and no assistant
        text = (ROOT / "scripts" / "hudhud_group_eval.py").read_text(encoding="utf-8")
        printed = [l for l in text.splitlines() if "Refused(" in l or "out.append(" in l]
        for l in printed:
            self.assertNotIn("Roshan", l)


if __name__ == "__main__":
    unittest.main()
