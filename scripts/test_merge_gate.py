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

    def test_the_guards_of_bc_1570_are_planned_and_never_silently_dropped(self):
        cmds = {c: (t, full) for _, c, t, full in mg.EXTRA_GUARDS}
        self.assertIn("bash scripts/relay_php_check.sh", cmds)
        self.assertIn("python3 -I scripts/review_sweep_check.py", cmds)
        # Both scripts exist, so a guard named here cannot point at nothing.
        for c in cmds:
            self.assertTrue((ROOT / c.split()[-1]).is_file(), c)
        have = lambda t: "/bin/" + t
        full = {s["command"]: s for s in mg.add_extras(self.steps, fast=False, tool_present=have)}
        fast = {s["command"]: s for s in mg.add_extras(self.steps, fast=True, tool_present=have)}
        self.assertEqual(full["python3 -I scripts/review_sweep_check.py"]["action"], "run")
        self.assertEqual(fast["python3 -I scripts/review_sweep_check.py"]["action"], "skip")
        self.assertIn("--fast", fast["python3 -I scripts/review_sweep_check.py"]["reason"])
        self.assertEqual(fast["bash scripts/relay_php_check.sh"]["action"], "run")  # cheap: also in --fast
        # A tool that is missing is a SKIPPED step with its reason, never a missing line.
        none = {s["command"]: s for s in mg.add_extras(self.steps, tool_present=lambda t: None)}
        self.assertEqual(none["bash scripts/relay_php_check.sh"]["action"], "skip")
        self.assertIn("php", none["bash scripts/relay_php_check.sh"]["reason"])
        # Added once, like the other extras.
        again = mg.add_extras(mg.add_extras(self.steps, tool_present=have), tool_present=have)
        self.assertEqual([s["command"] for s in again].count("bash scripts/relay_php_check.sh"), 1)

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


class OtherWorkflowTest(unittest.TestCase):
    """Steps taken from workflows other than strings.yml: only the named ones (D1 round 3, review pipeline 4c)."""

    BUILD = """\
jobs:
  b:
    steps:
      - name: Visible
        run: python3 -I scripts/check_visibility.py --self-test && python3 -I scripts/check_visibility.py
      - name: Publish
        run: python3 - <<'PY'
          print("would publish")
          PY
      - name: Gradle
        run: gradle testDebugUnitTest
"""
    WEB = """\
jobs:
  w:
    steps:
      - run: php --version
      - run: bash scripts/test_khata_web.sh
"""

    def texts(self):
        return {wf: (self.BUILD if "build" in wf else self.WEB) for wf, _, _ in mg.OTHER_WORKFLOW_STEPS}

    def test_only_the_named_steps_are_taken(self):
        steps, problems = mg.plan_other_steps(self.texts(), tool_present=lambda t: "/bin/" + t)
        self.assertEqual(problems, [])
        cmds = [s["command"] for s in steps]
        self.assertEqual(cmds, ["python3 -I scripts/check_visibility.py --self-test", "python3 -I scripts/check_visibility.py",
                                "bash scripts/test_khata_web.sh"])
        self.assertTrue(all(s["action"] == "run" for s in steps))
        self.assertTrue(all(":" in s["label"] for s in steps))  # named after its workflow file
        self.assertNotIn("publish", " ".join(cmds))

    def test_a_missing_tool_is_skipped_with_the_reason(self):
        steps, _ = mg.plan_other_steps(self.texts(), tool_present=lambda t: None if t == "php" else "/bin/" + t)
        web = [s for s in steps if "test_khata_web" in s["command"]][0]
        self.assertEqual(web["action"], "skip")
        self.assertIn("php", web["reason"])
        self.assertEqual([s["action"] for s in steps if "visibility" in s["command"]], ["run", "run"])

    def test_a_vanished_step_or_file_is_a_problem_not_a_silent_skip(self):
        texts = self.texts()
        texts[".github/workflows/khata-web.yml"] = "jobs:\n  w:\n    steps:\n      - run: php --version\n"
        steps, problems = mg.plan_other_steps(texts, tool_present=lambda t: "/bin/" + t)
        self.assertEqual(len(problems), 1)
        self.assertIn("khata-web.yml", problems[0])
        del texts[".github/workflows/build.yml"]
        self.assertEqual(len(mg.plan_other_steps(texts)[1]), 2)

    def test_dedupe_by_command(self):
        a = {"command": "python3  x.py"}
        out = mg.dedupe([{"command": "python3 x.py"}, {"command": "bash y.sh"}, {"command": "bash y.sh"}], [a])
        self.assertEqual([s["command"] for s in out], ["bash y.sh"])

    def test_v2_tests_are_extras_and_not_run_twice_with_strings_yml(self):
        cmds = [c for _, c in mg.EXTRA_COMMANDS]
        self.assertIn("python3 -I -m unittest discover -s scripts/experiments/v2_exam", cmds)
        self.assertIn("python3 -I -m unittest discover -s scripts/experiments/v2_bakeoff", cmds)
        strings = mg.plan_steps((ROOT / ".github/workflows/strings.yml").read_text(encoding="utf-8"))
        added = [s["command"] for s in mg.add_extras(strings)]
        for c in cmds:
            self.assertEqual(added.count(c), 1, c)

    def test_real_workflows_give_the_named_steps(self):
        texts = {wf: (ROOT / wf).read_text(encoding="utf-8") for wf, _, _ in mg.OTHER_WORKFLOW_STEPS}
        steps, problems = mg.plan_other_steps(texts, tool_present=lambda t: "/bin/" + t)
        self.assertEqual(problems, [])
        cmds = [s["command"] for s in steps]
        self.assertIn("python3 -I scripts/check_visibility.py", cmds)
        self.assertIn("bash scripts/test_khata_web.sh", cmds)
        self.assertTrue(all(s["action"] == "run" for s in steps))

    def test_the_summary_reminder_names_what_the_gate_does_not_cover(self):
        text = " ".join(mg.NOT_COVERED)
        for word in ("desktopTest", "testDebugUnitTest", "golden", "instrumented", "real devices", "GitHub CI", "BC-1561",
                     "shared Kotlin harness", "Cloudflare Worker", "APK / AAB", "BC-1570", "review sweep"):
            self.assertIn(word, text)

    def test_the_help_text_names_the_steps_run_separately(self):
        for word in ("Run SEPARATELY", "shared_harness/run.sh", "review sweep"):
            self.assertIn(word, mg.__doc__)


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
