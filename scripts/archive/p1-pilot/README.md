# P1 pilot (1-4 Dec 2026), archived 19 Dec 2026

Teacher/student e5 pilot, K2 frame generator, Test A evaluator and their tests. Master plan v2 (18 Dec) stopped that
training loop and no real data was ever trained with these files. They are kept (history kept with `git mv`) because the
bug register's guard/tests columns still name them as evidence.

They are NOT run by any workflow or self-test any more. They find the repository root and their sibling modules from their
own folder, so to run one again copy it back into `scripts/`. `scripts/hudhud_token_report.py` stayed in `scripts/`
because the live `test_hudhud_cycle_hardening.py` loads it.
