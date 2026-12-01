# Claude-written input rows: tagging and firewall (D25 condition e), 30 Nov 2026

D25 lets Claude-written sentences be INPUT examples only. This file says how every such row stays traceable and out of the places it must never
reach. Written as DESIGN ONLY on 30 Nov (no code changed then); the tooling was built on 1 Dec 2026, see section 6.

## 1. What counts as a Claude-input row
- The 13,374-row bank behind `sense.bin` and review sets D and O (rights row RS-02, written by Claude in earlier sessions; its LABELS are Claude's too, `scripts/gen_hudhud_bank.py:3-4`).
- Any sentence Claude writes in P1 or later (situation-based, per the training-data plan), and any rewording of one by another model.
- Rows with cycle source `checklog-class` or `synthetic` (written by Claude, `scripts/hudhud_cycle.py:23-24`) and every `pair` row (a `parent=` token never clears it, 1 Dec 2026): all of these are Claude-input, whatever their tag today.
- NOT: the owner's, shopkeepers', second person's or open-dataset rows; the sealed Test A and reserve R (they contain no Claude-WRITTEN sentences; the Test A situation cards were chosen by Claude, see the firewall in the training-data plan).

## 2. How a row is tagged (uses columns that already exist)
- New P1 additions file (`language<TAB>meaning<TAB>sentence<TAB>source<TAB>class`, scripts/hudhud_cycle.py): `source` = `claude-input`.
  Status 1 Dec 2026: `claude-input` is now in the cycle's allowed sources (`SOURCES` = claude-input, checklog-class, synthetic, pair; class required for claude-input, checklog-class and pair); on 30 Nov the list had no `claude-input`.
- The old bank has two columns only; it stays tagged as a whole by its manifest row and rights row RS-02, which D25 says is updated at G0 signing.
- Before any training run: count rows per source and per bucket and write it in the gate report (D25 re-run list in docs/change-requests-30nov2026.md).

## 3. Where Claude-input rows may NOT appear (checks to run, by the owner's PC or CI)
1. Sealed Test A and reserve R: the leak check (3-gram Jaccard 0.80) already refuses near-copies; plus a rule that no sealed or R sentence
   carries a Claude source. Writers are the owner, a second person, shopkeepers and one non-Claude AI.
2. Ladder rung C5 (generative reserve) and any text-writing model: its training file lists sources; none may be `claude-input`, `checklog-class`, `synthetic`, any `pair` row, or the old bank.
3. Labels: a Claude-input row's label must be set or re-checked by a rule or a human before training; the bank's existing labels are Claude's and count only as a suggestion
   (brief C item 2: labels are human; e5 gives embeddings only). Never Claude's judgement used as a training target.
4. Outside parties: no Claude-input row is given to another person or service for training.

## 4. Stopping rule (reversal)
If Anthropic says no, or its terms change: stop adding, remove all `claude-input` rows and the RS-02 bank from the pool by their tag, retrain the student
(the shipped C0 engine is unchanged by this file). Cost: one retrain per affected candidate.

## 5. Open (P1 tasks, no owner action)
- DONE 1 Dec 2026 (section 6): `claude-input` is an allowed source and the ledger check (`scripts/hudhud_claude_input_ledger.py`) refuses it, and `checklog-class`, `synthetic` and every `pair` row, in sealed, R and C5 files.
- Situation check: every Claude-input row carries its situation tag; the tags are compared with the sealed 50 on the owner's PC (a 3-gram sentence check cannot catch a repeated situation).
- Scope: for the pilot student only the money-direction and payment-intent meanings of the bank are used (training-data plan, scope note).
- Confirm class by class that bank labels are rule or annotation based (training-data plan, "Update after D25").

## 6. Built on 1 Dec 2026 (tooling only; no Claude-input row exists yet)

- `scripts/hudhud_cycle.py`: the source `claude-input` (class required); `checklog-class`, `synthetic` and every `pair` row (fail-safe since 1 Dec 2026: an unverifiable parent never removes the tag)
  count as Claude-input; the count is in the gate text, `gate.json`, `verdict.md` and `cycle-manifest.tsv`; `label=claude` is refused.
- `scripts/hudhud_claude_input_ledger.py --check`: D25 (a), (b), (c) against the sealed, reserve and generative folders given
  (outside the repo, read by header name, never printed). It FAILS when no protected folder is given (`--allow-no-protected` says
  plainly that the firewall was not checked). `hudhud_cycle.sh` runs it whenever the additions carry Claude-input rows
  (`--sealed`, `--reserve`, `--generative`).
- Honest limit: `label=rule|human|owner|annotation` and `parent=human|owner` are tokens the row's writer types. Nothing proves them, so since 1 Dec 2026 a declared `parent=` never takes a `pair` row out of the Claude-input count or out of the sealed/reserve/generative checks.
  A row that carries one is accepted by the ledger only because a person is supposed to have signed it off: before any training run the owner
  (or the person he names) reads the rows that declare a non-Claude label basis. The relabel check of the bank
  (docs/bank-relabel-check-01dec2026.md) is a pointer for that person, not that sign-off; its rules 1-5 were read and approved by the owner (D34, 1 Dec 2026), so they may serve as the "rule or human" label basis for the bank's money-direction rows (rule 6 is still open).
