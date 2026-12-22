#!/usr/bin/env python3
"""A named test class ran, whole, in this run (RK-070, 22 Dec 2026).

HudhudGoldenAnswersTest skips itself near midnight, on the 1st of a month and on the first day of the shop's week: about
one day in six, and Gradle calls that a success. ci_junit_summary.py says it and never fails, on purpose; this is the check
that does: the class must be in the JUnit XML with every test passed.

    python3 -I scripts/check_must_run.py HudhudGoldenAnswersTest app/build/test-results/testDebugUnitTest [more folders]
    python3 -I scripts/check_must_run.py --warn HudhudGoldenAnswersTest ...    # say it, exit 0 (build.yml)
    python3 -I scripts/check_must_run.py --self-test
"""
import importlib.util
import pathlib
import sys
import tempfile

# -I leaves this folder off the import path, so the reader is loaded by its place.
_spec = importlib.util.spec_from_file_location("ci_junit_summary", pathlib.Path(__file__).resolve().parent / "ci_junit_summary.py")
summary = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(summary)


def problem(name, folders):
    rows, _, _ = summary.collect(folders)
    mine = [v for (_, full), v in rows.items() if full.split(".")[-1] == name]
    if not mine:
        return "%s is not in the results: it did not run" % name
    tests, passed, skipped, failed = (sum(v[i] for v in mine) for i in range(4))
    if skipped or failed or not passed:
        return ("%s: %d of %d tests passed, %d skipped, %d failed. Its answers were not checked in this run; it skips near "
                "midnight, on the 1st of a month and on the first day of the week: run again on another day"
                % (name, passed, tests, skipped, failed))
    return None


def self_test():
    def folder(d, body):
        p = pathlib.Path(d) / "TEST-x.xml"
        p.write_text("<testsuite>%s</testsuite>" % body)
        return [d]

    ran, skipped = '<testcase classname="a.b.GoldTest" name="one"/>', '<testcase classname="a.b.GoldTest" name="two"><skipped/></testcase>'
    with tempfile.TemporaryDirectory() as d:
        assert problem("GoldTest", folder(d, ran)) is None
        assert "1 skipped" in problem("GoldTest", folder(d, ran + skipped))
        assert "1 failed" in problem("GoldTest", folder(d, '<testcase classname="a.b.GoldTest" name="t"><failure/></testcase>'))
        assert "did not run" in problem("GoldTest", folder(d, '<testcase classname="a.b.NotGoldTest" name="t"/>'))
        assert "did not run" in problem("GoldTest", [d + "/none"])
    print("must-run self-test: OK")


def main(argv):
    if argv == ["--self-test"]:
        self_test()
        return 0
    warn = "--warn" in argv
    argv = [a for a in argv if a != "--warn"]
    if len(argv) < 2:
        print(__doc__)
        return 2
    why = problem(argv[0], argv[1:])
    if why:
        print("::%s title=A test that must run::%s" % ("warning" if warn else "error", why))
        return 0 if warn else 1
    print(argv[0] + " ran whole")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
