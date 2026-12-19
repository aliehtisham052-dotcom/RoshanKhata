#!/usr/bin/env python3
"""Self-test of the merge gate's parser (scripts/merge_gate_steps.py, BC-1455): the commands it takes from a workflow text,
multi-line `run: |` blocks, compound lines, and each kind it skips (secret, network/install, Gradle, not python/bash), and
that the real strings.yml yields runnable steps.

    python3 -I scripts/test_merge_gate.py
"""
import importlib.util
import pathlib
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
spec = importlib.util.spec_from_file_location("merge_gate_steps", HERE / "merge_gate_steps.py")
mg = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mg)

SAMPLE = """\
name: Sample
on:
  push:
    paths:
      - 'run: python3 not_a_step.py'
jobs:
  parity:
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@abc # v5
      - name: Plain
        run: python3 scripts/check_a.py
      # a comment: run: python3 scripts/commented.py
      - name: Chained
        run: python3 scripts/check_b.py && python3 -I scripts/test_b.py
      - name: Block
        run: |
          pip install --quiet pillow
          # a comment inside the block
          python3 scripts/check_c.py \\
            --flag
          bash scripts/d.sh --self-test
      - name: Install then run
        run: sudo apt-get install -y -q python3-numpy && bash scripts/hudhud_cycle.sh --self-test
      - name: Needs a secret
        env:
          KEY: ${{ secrets.SIGNING_KEY }}
        run: python3 scripts/sign.py
      - name: Gradle
        run: ./gradlew test
      - name: Other tool
        run: echo hello
      - name: Script with an if
        run: |
          if [ -f x ]; then
            python3 scripts/e.py
          fi
      - name: Quoted
        run: "python3 scripts/f.py --check"
"""


class ParserTest(unittest.TestCase):

    def setUp(self):
        self.blocks = mg.extract_run_blocks(SAMPLE)
        self.steps = mg.plan_steps(SAMPLE)
        self.by_cmd = {s["command"]: s for s in self.steps}

    def cmds(self, action):
        return [s["command"] for s in self.steps if s["action"] == action]

    def test_a_path_or_comment_that_looks_like_run_is_not_a_step(self):
        text = " ".join(s["command"] for s in self.steps)
        self.assertNotIn("not_a_step", text)
        self.assertNotIn("commented.py", text)

    def test_single_line_and_quoted_commands(self):
        self.assertEqual(self.by_cmd["python3 scripts/check_a.py"]["action"], "run")
        self.assertEqual(self.by_cmd["python3 scripts/check_a.py"]["label"], "Plain")
        self.assertEqual(self.by_cmd["python3 scripts/f.py --check"]["action"], "run")

    def test_and_chain_is_split_with_a_part_number(self):
        self.assertEqual(self.by_cmd["python3 scripts/check_b.py"]["label"], "Chained [1/2]")
        self.assertEqual(self.by_cmd["python3 -I scripts/test_b.py"]["label"], "Chained [2/2]")

    def test_multi_line_block_comment_and_continuation(self):
        block = [s for s in self.steps if s["label"].startswith("Block")]
        self.assertEqual([s["command"] for s in block],
                         ["pip install --quiet pillow", "python3 scripts/check_c.py --flag", "bash scripts/d.sh --self-test"])
        self.assertEqual([s["action"] for s in block], ["skip", "run", "run"])
        self.assertTrue(block[1]["after_skipped_install"])

    def test_install_and_network_are_skipped_with_a_reason(self):
        self.assertEqual(self.by_cmd["sudo apt-get install -y -q python3-numpy"]["action"], "skip")
        self.assertIn("network", self.by_cmd["sudo apt-get install -y -q python3-numpy"]["reason"])
        self.assertEqual(self.by_cmd["bash scripts/hudhud_cycle.sh --self-test"]["action"], "run")

    def test_secret_gradle_and_other_commands_are_skipped_never_dropped(self):
        self.assertEqual(self.by_cmd["python3 scripts/sign.py"]["action"], "skip")
        self.assertIn("secret", self.by_cmd["python3 scripts/sign.py"]["reason"])
        self.assertEqual(self.by_cmd["./gradlew test"]["action"], "skip")
        self.assertIn("Gradle", self.by_cmd["./gradlew test"]["reason"])
        self.assertEqual(self.by_cmd["echo hello"]["action"], "skip")
        self.assertIn("not a python/bash/sh command", self.by_cmd["echo hello"]["reason"])
        for s in self.steps:
            if s["action"] == "skip":
                self.assertTrue(s["reason"])

    def test_a_block_with_an_if_stays_one_script(self):
        script = [s for s in self.steps if s["label"] == "Script with an if"]
        self.assertEqual(len(script), 1)
        self.assertIn("python3 scripts/e.py", script[0]["command"])
        self.assertIn("\nfi", script[0]["command"])
        self.assertEqual(script[0]["action"], "skip")  # starts with `if`, not python/bash: said, not run half

    def test_fast_skips_only_the_training_cycle_self_test(self):
        fast = {s["command"]: s for s in mg.plan_steps(SAMPLE, fast=True)}
        self.assertEqual(fast["bash scripts/hudhud_cycle.sh --self-test"]["action"], "skip")
        self.assertIn("--fast", fast["bash scripts/hudhud_cycle.sh --self-test"]["reason"])
        self.assertEqual(fast["bash scripts/d.sh --self-test"]["action"], "run")

    def test_extras_are_added_once(self):
        extra = mg.EXTRA_COMMANDS[0][1]
        added = mg.add_extras(self.steps)
        self.assertEqual([s["command"] for s in added].count(extra), 1)
        self.assertEqual(len(mg.add_extras(added)), len(added))  # already there: not run twice

    def test_split_and_respects_quotes(self):
        self.assertEqual(mg.split_and("a && b"), ["a", "b"])
        self.assertEqual(mg.split_and("python3 -c 'a && b'"), ["python3 -c 'a && b'"])

    def test_real_workflow_yields_many_runnable_steps_and_the_known_checks(self):
        steps = mg.plan_steps((ROOT / ".github/workflows/strings.yml").read_text(encoding="utf-8"))
        runnable = [s["command"] for s in steps if s["action"] == "run"]
        self.assertGreater(len(runnable), 30)
        self.assertIn("python3 scripts/check_strings.py", runnable)
        self.assertIn("python3 scripts/check_bug_classes.py", runnable)
        self.assertTrue(any(c.endswith("hudhud_cycle.sh --self-test") for c in runnable))


class NewlineTest(unittest.TestCase):

    def test_newline_check(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = pathlib.Path(tmp) / "x.tsv"
            p.write_bytes(b"a\tb\n")
            self.assertIsNone(mg.newline_problem(p))
            p.write_bytes(b"a\tb")
            self.assertIn("does not end with a newline", mg.newline_problem(p))
            self.assertIsNone(mg.newline_problem(pathlib.Path(tmp) / "missing.tsv"))


class RunTest(unittest.TestCase):

    def test_run_command_statuses(self):
        self.assertEqual(mg.run_command("true", 10)[0], "OK")
        status, out = mg.run_command("echo boom; exit 3", 10)
        self.assertEqual(status, "FAIL")
        self.assertIn("boom", out)
        self.assertEqual(mg.run_command("sleep 5", 1)[0], "TIMEOUT")


if __name__ == "__main__":
    unittest.main(verbosity=1)
