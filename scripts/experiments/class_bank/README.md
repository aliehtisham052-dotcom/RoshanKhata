# Class bank (14 Dec 2026)

`heldout_classes.tsv`: the 51 held-out rows still not read right after BC-1101..BC-1112 (held-out 1119/1170), grouped by root
cause for the plan's single training window (Marhala 7). No new per-shape rule is written for them before that window.

Columns: class_id, kind_expected, kind_read (label read, with row counts), stage (kind / meaning / held / guard),
example_invented (an invented sentence of the class, never a held-out sentence), heldout_rows, fix_route
(data for retrain / existing guard / Kotlin contract).
Two more columns: status (OPEN, or FIXED-<commit> when closed with proof) and register_id (the class's OPEN FAULT row in
docs/bug-classes.tsv, BC-1113..BC-1132).
