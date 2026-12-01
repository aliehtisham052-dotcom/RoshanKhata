#!/usr/bin/env python3
"""Per-class JUnit XML summary for the CI log (reporting only; moved out of build.yml on 1 Dec 2026 so it has a test).

Usage:  python3 -I scripts/ci_junit_summary.py <result dir> [<result dir> ...]

Gradle prints no test names on success, so a test that was SKIPPED (assumeTrue: first day of a month, too close to
midnight) looked the same as a pass in the log. This prints, for each test class, tests / passed / skipped / failed,
and lists every skipped test by name (no per-test names for passes). The "module" column is the first path component
of the directory argument (app/build/... -> app). Rows are keyed on the FULL classname, so two classes with the same
short name in different packages stay two rows. One malformed XML never discards the others. The table goes to stdout
and, when $GITHUB_STEP_SUMMARY is set, to that file as markdown. Reporting only: main() always returns 0, even on a crash.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

HEADER = 'module class(package) tests passed skipped failed'


def module_of(directory):
    parts = [p for p in os.path.normpath(directory).split(os.sep) if p not in ('', '.')]
    return parts[0] if parts else ''


def collect(directories):
    """-> (rows {(module, fullclass): [tests, passed, skipped, failed]}, skipped names, unreadable file names)"""
    rows = {}
    skipped = []
    unreadable = []
    for d in directories:
        mod = module_of(d)
        for f in sorted(glob.glob(os.path.join(glob.escape(d), '*.xml'))):
            # each file in its own try: one malformed XML never discards the others (only its file name is reported)
            try:
                cases = list(ET.parse(f).getroot().iter('testcase'))
            except Exception:
                unreadable.append(os.path.basename(f))
                continue
            for tc in cases:
                full = tc.get('classname', '')
                r = rows.setdefault((mod, full), [0, 0, 0, 0])
                r[0] += 1
                if tc.find('skipped') is not None:
                    r[2] += 1
                    skipped.append(mod + ':' + full + '.' + (tc.get('name') or ''))
                elif tc.find('failure') is not None or tc.find('error') is not None:
                    r[3] += 1
                else:
                    r[1] += 1
    return rows, skipped, unreadable


def render(rows, skipped, unreadable):
    total = [sum(v[i] for v in rows.values()) for i in range(4)]
    lines = [HEADER]
    for (mod, full), v in sorted(rows.items()):
        short = full.split('.')[-1]
        pkg = full[:-len(short) - 1] if '.' in full else ''
        lines.append('%s %s(%s) %d %d %d %d' % (mod, short, pkg or '-', v[0], v[1], v[2], v[3]))
    lines.append('TOTAL tests=%d passed=%d skipped=%d failed=%d' % tuple(total))
    if total[0] == 0:
        lines.append('WARNING: TOTAL tests is 0: no test result was read (the tests did not run, or every XML was unreadable)')
    for n in unreadable:
        lines.append('WARNING: could not parse ' + n)
    lines.append('SKIPPED TESTS (%d):' % len(skipped))
    lines += ['  ' + n for n in skipped]
    return '\n'.join(lines)


def summarize(directories):
    return render(*collect(directories))


def main(argv=None, environ=None):
    environ = os.environ if environ is None else environ
    try:
        text = summarize(sys.argv[1:] if argv is None else argv)
        print(text)
        out = environ.get('GITHUB_STEP_SUMMARY')
        if out:
            with open(out, 'a') as fh:
                fh.write('## Per-class test summary\n```\n' + text + '\n```\n')
    except BaseException as e:  # reporting only: whatever happens, the CI step must not fail
        print('WARNING: summary step could not read the test XML: ' + type(e).__name__)
    return 0


if __name__ == '__main__':
    main()
    sys.exit(0)
