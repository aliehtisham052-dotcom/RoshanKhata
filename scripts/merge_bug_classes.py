#!/usr/bin/env python3
"""Resolve a git conflict in docs/bug-classes.tsv (BC-1301).

Every row of both sides is kept by its id and the conflict markers are removed. When one id is on both
sides, a closed row (its class column does not start with OPEN) is never replaced by an OPEN row: an
older branch merged late must not reopen a class a newer batch closed. Otherwise the later side wins.

  python3 scripts/merge_bug_classes.py              resolve docs/bug-classes.tsv in place
  python3 scripts/merge_bug_classes.py --self-test  run the built-in cases (CI)
"""
import re
import sys

MARK = re.compile(r'^(<{7} |>{7} |={7}$|\|{7} )')
ID = re.compile(r'^BC-\d+$')


def is_open(line):
    f = line.split('\t')
    return len(f) > 2 and f[2].startswith('OPEN')


def merge(text):
    out, seen, in_base = [], {}, False
    for line in text.split('\n'):
        if line.startswith('||||||| '):
            in_base = True
            continue
        if MARK.match(line):
            in_base = False
            continue
        if in_base:  # diff3 base section: the common ancestor, never kept
            continue
        key = line.split('\t')[0]
        if ID.match(key):
            if key in seen:
                if is_open(line) and not is_open(out[seen[key]]):
                    continue
                out[seen[key]] = line
                continue
            seen[key] = len(out)
        out.append(line)
    return '\n'.join(out)


def self_test():
    head = 'id\tarea\tclass'
    fixed = 'BC-9\tui\tFIXED (batch B): x'
    old_open = 'BC-9\tui\tOPEN FAULT: x'
    new_text = 'BC-9\tui\tFIXED (batch C): x, wording'
    cases = [
        # an older OPEN row on the incoming side does not reopen a closed class
        (f'{head}\n<<<<<<< HEAD\n{fixed}\n=======\n{old_open}\n>>>>>>> wip\n', [fixed]),
        # a closed row on the incoming side closes an open one
        (f'{head}\n<<<<<<< HEAD\n{old_open}\n=======\n{fixed}\n>>>>>>> b\n', [fixed]),
        # two closed rows: the later side wins
        (f'{head}\n<<<<<<< HEAD\n{fixed}\n=======\n{new_text}\n>>>>>>> c\n', [new_text]),
        # rows only on one side are all kept; diff3 base is dropped
        (f'{head}\n<<<<<<< HEAD\nBC-1\tui\tOPEN FAULT: a\n||||||| base\nBC-0\tui\tOPEN FAULT: z\n=======\nBC-2\tui\tFIXED: b\n>>>>>>> d\n',
         ['BC-1\tui\tOPEN FAULT: a', 'BC-2\tui\tFIXED: b']),
    ]
    bad = 0
    for i, (text, want) in enumerate(cases, 1):
        got = [l for l in merge(text).split('\n') if ID.match(l.split('\t')[0])]
        if got != want or any(MARK.match(l) for l in merge(text).split('\n')):
            bad += 1
            print(f'case {i}: got {got!r}, want {want!r}')
    print(f'merge_bug_classes self-test: {len(cases) - bad} of {len(cases)} OK')
    return 1 if bad else 0


if __name__ == '__main__':
    if '--self-test' in sys.argv:
        sys.exit(self_test())
    p = 'docs/bug-classes.tsv'
    with open(p, encoding='utf-8') as f:
        text = f.read()
    with open(p, 'w', encoding='utf-8') as f:
        f.write(merge(text))
