# Test A: quota sheet, local evaluator, change request against D18 (30 Nov 2026)

Design only (docs phase): no code, no exam sentence is in this file. "Read" = read in the repository on 30 Nov 2026 at 7eeb7da;
"proposal" = a design choice of this file, not yet a decision. Status 1 Dec 2026: section C (CR-D18-1) was approved by the owner as D24 (30 Nov 2026, 23:01): Test A replaces the sealed set v2 of D18; D32 (Test A opens ONCE at G1, R at G-R) and D39 (a second G1 attempt uses a NEW set, Test A2) govern its use. Sections A, B, D, E and F below keep their 30 Nov wording except where a "Status 1 Dec" note says otherwise.

## A. Quota sheet

**Authors (500 = 400 Roman Urdu + 100 English, as D18's language totals).**

| Source (`source`) | Roman Urdu | English | Total | Rule |
|---|---|---|---|---|
| owner | 100 | 0 | 100 | writes first, never asks Hudhud |
| second_human | 50 | 100 | 150 | never used the test build |
| shopkeeper_voice | 100 | 0 | 100 | 5-10 shopkeepers x 5 voice messages each = 25-50 messages, each cut into 2-4 sentences (25 x 4 or 50 x 2 = 100); names and numbers removed; written permission |
| other_ai (not Claude, not the training-data AI) | 150 | 0 | 150 | the 30% cap exactly (150 of 500: no slack); every sentence human-checked |
| **Total** | **400** | **100** | **500** | |

**Proposal, not a decision (owner's point of 30 Nov 2026: the app is for every shopkeeper, not for one shop):** the owner picks the 50
cards for what ANY shopkeeper could say, not for what happens in his own shop; and the second person, the shopkeepers and the
AI are asked to write in the words of their own trade. The pilot still measures only Roman Urdu + English money direction (plan
C1); the trade breadth of the 500 is a by-product, and the 25-trade claim stays for Test C. Needs the owner's yes before it is a rule.

**Script** (the script of the text the engine receives): Latin 500 (ur-Latn 400, en 100); Arabic and Devanagari 0 inside the 500,
because those would be languages D18 calls "not certified". Voice text that arrives in Urdu or Devanagari script is kept as a
separate, uncounted side pass tagged `script_mismatch` (decision 5, CONFIRMED by the owner on 1 Dec 2026, D42).

**Card layouts** (both give the same author, language and script totals; the per-card mix is a target, the totals are the hard check):

| Layout | Cards x sentences | Hard-negative cards | Ordinary cards | Per-card mix (owner / human2 / shop / AI) |
|---|---|---|---|---|
| 50x10 | 50 x 10 = 500 | 30 (3 per family F01-F10) | 20 | 2 / 3 / 2 / 3 (human2: 2 English, 1 Roman Urdu) |
| 100x5 | 100 x 5 = 500 | 60 (6 per family) | 40 | 50 cards 1/2/1/1 and 50 cards 1/1/1/2 (human2: 1 English each, +1 Roman Urdu on the first 50) |

Rule of three, 95% upper bound for a true rate when 0 errors are seen (3/n): 50 cards 6%; 100 cards 3%; 500 sentences 0.6%
(only if sentences were independent, which cards deny). The wording stays "0 in 500", never "never wrong" (master-plan-v1.md:45).

**Three more rules from the plan (section 7):** (1) English has n=100, below 300, so its figure is written "abhi unknown",
never as a percentage; (2) voice items are a separate track: each keeps five fields (words as spoken, ASR text, normalized
text, what the chatbot understood, expected reading), and ASR errors are counted apart from meaning errors; (3) if voice
sentences fall short, the second human fills the gap, never the AI (the AI share is already exactly 30%).

**Columns.** Existing, unchanged (guide D18): `id writer language sentence meaning person amount side`. New, only what is genuinely new:

| Column | Values | Why it is new |
|---|---|---|
| card_id | C01-C50 or C001-C100 | group for card-wise errors |
| family | F01-F10 hard-negative families (who gave ne/ko, negation, tense, amount vs quantity, date vs amount, refund vs sale, kal past/future, two persons swapped, two statements, part of earlier amount) or G (ordinary) | split by card from training |
| script | Latn / Arab / Deva | writer and language cannot say it |
| source | owner / second_human / shopkeeper_voice / other_ai | `writer` stays the person; source gives the 30% cap |
| tag | semicolon list: direct, reversed, negation, misspelling, short, voice_error, script_mismatch | aggregate-by-tag report |
| checked | y (every other_ai row) or - | AI human-check |

**Sealing checklist.** Not sealed until: every row has id, writer, language, script, source, card_id, family, tag; every `other_ai`
row has checked=y; per source, language, script and layout the counts equal the tables above and the total is 500; no
empty/duplicate id; the leak check has been run **by the owner on his own PC** with `--near-strict` and shows no exact or near
pair (on 30 Nov that check could not be trusted, see the tolerance test in section B; **fixed 1 Dec 2026: the reader now takes the
`sentence` column by name and refuses a column file without that header**, `sealed_records`, scripts/hudhud_sets.py); the SHA-256 is written in the decision log; the owner is named custodian.

## B. Local evaluator (on the owner's PC)

| Piece | Exists? | Evidence |
|---|---|---|
| Read a folder outside the repository; refuse one inside it | Yes (VERIFIED) | `sealed_records`, scripts/hudhud_sets.py:446-459 |
| Exact and near-duplicate counts per family pair, never a sentence | Yes (VERIFIED) | `near_report`, sets.py:503-525: prints "sealed file:line ~ a train sentence (not shown)" |
| Refuse an addition near a sealed sentence, show only file:line | Yes (VERIFIED) | `--sealed` in hudhud_cycle.py:160, 216-227 |
| Manifest refuses a file named like the sealed set | Yes (VERIFIED) | hudhud_manifest.py:198 |
| SHA-256 helper | Yes since 1 Dec 2026 (was "Partly" on 30 Nov) | The evaluator prints the SHA-256 of the sealed file and of the predictions and checks `--expect-sha256` (VERIFIED: scripts/hudhud_testa_eval.py header, read at 7d4e5bf); the cycle/manifest helpers still cover only additions and repository files |
| Run the model on the sealed sentences and score them | Yes since 1 Dec 2026 (was "No" on 30 Nov) | `scripts/hudhud_testa_eval.py` (owner's PC, no network, refuses a path inside the repository; 123 tests, `python3 -I scripts/test_hudhud_testa_eval.py` OK, 1 Dec 2026) |
| Aggregate by tag, card-wise error report, rule-of-three bound, access log | Yes since 1 Dec 2026 (was "No" on 30 Nov) | The same script: per-card, per-family, per-script and per-tag blocks, the per-card rule-of-three bound 3/(cards), and `--access-log` (one line per run, `access.log`) |

New design: (1) a reader that takes columns by header name, skips the header and prints only counts (copy the pattern of
`scripts/hudhud_checklog.py`, which already reads by header names and refuses a folder inside the repository; do not write a
second reader); (2) scoring on the
PC (no network); (3) output = per tag and per family: n, errors, rule-of-three bound, plus errors per card and per source; failed
sentences show only on the owner's screen, Claude receives class/tag only; (4) hash and access log kept as `access.log`
(never `.tsv` or `.txt`: `sealed_records` reads every `*.tsv` and `*.txt` in the sealed folder, sets.py:452-453, and would
read the log as exam sentences): SHA-256 at sealing, then one line per run (who opened it, date, hash, count, hard-zero
result); a changed hash voids the run; (5) an opened
sentence is spent and never re-sealed; Test A opens ONCE, at G1 (D32), and reserve set R is a separate, freshly written set that is never opened at G1 and is opened once at G-R (brief C6, plan section 7). A second G1 attempt is judged on a NEW sealed set, Test A2, not on R and not on Test A (D39). Corrected 30 Nov 2026: an earlier wording sent opened sentences into R, which contradicts the brief.

**Tolerance test (fake file, invented words, /home/claude/work/e3/): the reader of 30 Nov would break on the new sheet. FIXED 1 Dec 2026 (the reader takes the `sentence` column by name; a column file without that header is refused with exit 1, re-run on a fake file on 1 Dec); the text below is the 30 Nov finding, kept as the reason for the fix.** VERIFIED on 30 Nov:
the header row was read as a sentence; and it picked "the column with the most letters", so when `meaning` is longer than
`sentence` it takes the meaning instead (the D18 guide's own S0003 example has this shape). New columns make this worse. The
evaluator must read the `sentence` column by name; the `sets.py` change was a later code phase (done 1 Dec 2026). VERIFIED by an independent
review: on that fake file the checker still printed "hudhud sets OK" with exit 0, and without `--near-strict` near pairs only
print, they never fail, so **a pass on 30 Nov proved nothing** (after the 1 Dec fix a pass means the sealed file was read by column name; near pairs still only print without `--near-strict`). The D18 guide (line 29) says "Claude runs" this check on the
owner's folder; under plan C5 the owner runs it on his own PC, and CR-D18-1 (D24) changes that line.

Hard-zero gates read from plan v1: wrong side, wrong amount, wrong person, a write by Hudhud (D7; "write without Save" is the
same gate, ASSUMPTION), permission leak (nearest existing rows: owner's figure to a cashier, D8; ASSUMPTION that this is meant).

## C. Change request CR-D18-1 (against D18, D12 kept) - APPROVED as D24, 30 Nov 2026, 23:01 (docs/decisions-30nov2026.md)

- **Changes:** 400 owner + 100 second writer becomes 4 sources (table A); one sentence list becomes cards with a family
  split from training; sentence-level counts become card-wise counts; hash, access log, spent-sentence rule added.
  **Unchanged:** 500 total, 400/100 language split, outside the repository (D12), written blind, other languages "not certified".
- **Why:** the owner's own lists were the dev set (D18's reason); one writer and one style gives a narrow exam (new evidence:
  clustered sentences and the voice/script cases the field test shows).
- **Impact:** D18 and D12 rows (decision-log.md) got a new row D24 "supersedes D18 in part" (written as D1-D23 were then used; the manifest
  check needs the row in a `docs/decisions-*.md` and the log; D18's own rows decisions-25nov2026.md:37 and decision-log.md:31 stay,
  marked "superseded in part"); files that state 400 + 100 today and must change: `docs/hudhud-sealed-set-guide.md` lines 9-10
  and 29; `docs/hudhud-model-card-template.md` line 30 (line 55 only says "certified only for ur-Latn and en" and stays);
  `docs/archive/handover-29nov2026.md:99`; `docs/hudhud-rights-register.tsv:14` (RS-05 names 400 owner + 100 second writer; new rows
  are needed for the shopkeepers' voice permission and for the other AI's terms); `docs/work-status.tsv` lines 30 and 55;
  master plan phase 3 (4-20 Dec); the second writer and shopkeepers need Never 4 (no real names) and Never 11 (outside AI gets
  no Hudhud name; D21 name-free pack).
- **Re-run:** `hudhud_manifest.py --check`; `hudhud_sets.py --check --sealed <folder> --near-strict` (the reader is fixed since 1 Dec 2026;
  run by the owner, not by Claude); `hudhud_cycle.py gate
  --additions <empty file> --sealed <folder>` (expect exit 3, no change); the hard-zero and regression sets; and the leakage check
  after every bank addition until release.
- **Approval line:** "I, the owner, approve CR-D18-1 with layout ___ , custodian ___ , second writer ___ , AI ___ . Date ___ Signature ___"

## D. Open decisions (only the owner)

1. Layout: DECIDED (D24, 30 Nov 2026): 50x10 ( bound 6%, more sentences per situation); 100x5 (bound 3%, wider coverage) stays a later option.
2. Second writer, named, who has never used the test build (still open, D24). The custodian is decided: the owner, with an access log (D32).
3. Which non-Claude AI, after reading its terms (does it keep or train on prompts?) and given only the name-free pack.
   **Flag:** a situation card with its meaning, person, amount and side is a label, and plan C5 allows no labels to any AI.
   Give the AI only name-free situation text without those columns, or use an open-weight model run on the PC (plan C10).
4. Shopkeepers: which 5-10, and how permission is recorded without their names.
5. Script-mismatch voice text: uncounted side pass (this file's proposal) or counted inside the 500 (then the language totals change).
6. Multi-language path (owner's direction of 30 Nov 2026, Claude's recommendation; the pilot above is unchanged): see section E.

## E. Beyond the pilot: one sealed exam per language (owner's direction, Claude's recommendation)

**Owner's direction (30 Nov 2026):** the app serves every shopkeeper in many languages and countries, so the goal is every language
and every angle of asking, not one person's view. The pilot (Roman Urdu + English, money direction and payment intent, plan C1)
stays as decided; it is the first exam of the new method, not the limit of the product.

**Recommendation (Claude; the owner said he cannot judge which plan is better and asked Claude to decide):**
1. Test A (500 sentences, section A) stays exactly as approved.
2. Each further language gets its OWN sealed exam, same method: the same 10 hard-negative families and the same situations, written
   by a native speaker of that language (not by Claude), custodian and rules as in D24/D12. A situation such as "A gave me money"
   exists in every language, so the situation list is language-neutral and is reused.
3. Order and size of each language exam are not fixed here; each is decided when its native-speaker writer is found.
   Today the engine reads 9 languages (en, ur-Latn, ur, sd, ar, fa, hi, bn, id), but sd, bn, fa and ar have no native-speaker read
   (D17 "beta", see g0-freeze section 6), so no language other than Roman Urdu and English may be called passed until its own exam is passed.
4. Why not one exam for all languages: a writer who is not a native speaker produces unnatural sentences, and the result would
   look better than it is.

**Training is not the same as the exam (owner's point of 30 Nov 2026, correcting the wording above):** TRAINING needs no native speaker
for every language. It is open and wide: many angles, many trades, many countries, written in each language by several different
sources (the teacher model, other AIs under their terms, public datasets with a checked licence, the owner's own Urdu/English/Roman
Urdu). People from another language may reach the same situation from a different angle, so the training data must NOT be limited to
one person's list of situations. Only the EXAM (the claim "this language passes") needs a native-speaker writer. Until a language has
its own exam it stays "beta / not verified" in every claim, and no accuracy figure for it may be quoted as proven.
The owner does not need to bring speakers of every language now; Roman Urdu, Urdu and English he can direct himself. Who writes
which further language's exam is decided later, one language at a time.

**Training scope (owner's direction of 30 Nov 2026):** the student is NOT trained only on specific questions (his, or the 50 exam
situations). The training questions and answers come from wide, open research across many topics, trades, countries and ways of
asking, and the full professional method is used to build the student (teacher embeddings, human labels, hard-negative families, checks at each
step), not one or two techniques. The exam situations stay separate and sealed; no training sentence may come from them (D12/D24).
Each new source of training text goes through the rights register (licence, privacy, AI terms) before use.

**Situation selection delegated to Claude (owner's word of 30 Nov 2026, 23:19):** the owner is tired and has no time, and said Claude
must judge which situations are possible and run the plan. So Claude chose the 50 exam situations itself from the 100-line pool, by
this rule: 3 per hard-negative family F01-F10 (30), picked to differ from each other (both money directions, past/future, a
third-party payer, quantity versus money, dates versus amounts), plus 20 ordinary ones that any shopkeeper could say, including two
that the app must NOT act on (a religious ruling, the weather). The list is kept outside the repo (`test-a-situations-50.tsv`, 50
lines); its SHA-256 is `68c4be6c0330d9a34e8fabe2f9a7a71bf145a58a4fec34e2175de4d2929e1efa`. **Firewall:** these 50 lines are never used
as seeds to generate training sentences; training uses the other 50 lines and open research (see "Training scope"). The exam
SENTENCES stay unseen by Claude: they are written by the owner, the second person, the shopkeepers and the other AI, and sealed
outside the repo. Cost of this choice (honest): Claude knows which situations the exam covers, so the guard is the firewall plus the
near-duplicate leak check, not secrecy of the situations.

**Status:** direction recorded; no new exam is started. Starting any further language needs the owner's word (and, for non-Claude
writers, the rights and privacy rows as for RS-33/RS-34).

## F. Reserve set R: design (30 Nov 2026) - PROPOSAL, needs the owner's yes; closes the "R design missing" gap of the G0 report

Brief C6: R is a separate small set for release; it is never opened at G1; an opened sentence is never re-sealed. Not written now.
- **Purpose:** the release gate (G-R) must be measured on sentences no earlier run has seen. Test A is "spent" once opened at G1;
  R is the clean exam for the final yes.
- **When it is written:** fresh, shortly before G-R, never earlier (a set written now would be seen by prompts and drift in style).
  Not part of P0, P1 or the training plan.
- **Situations:** NOT the 50 of Test A (they are spent once opened) and NOT the other 50 lines of the pool (training uses those as
  topics). New situation lines are written at that time by the owner and the second person. **Claude does not choose R's situations** (it chose Test A's, and under D25 it also writes training sentences, so a repeated situation could pass the 3-gram check); each Claude-input training row's situation tag is checked against R and Test A on the owner's PC.
- **Writers:** same four-source mix as Test A (owner, second person, shopkeepers, one other AI that is not a training AI), same rules:
  written blind, invented names and numbers, no app name to an outside AI, writers sign the rights rows (RS-33/RS-34 pattern).
- **Size (ASSUMPTION):** 150 sentences, about 30 cards x 5; with zero errors the rule-of-three 95% upper bound is 3/150 = 2.0% per
  sentence for a hard-zero error; because sentences cluster by card (brief Section C item 5), also report the per-card bound, about 3/30 = 10% with 30 cards. Both are stated. Smaller (100) gives 3.0%; the owner picks. Languages as pilot: Roman Urdu and English only.
- **Custody:** outside the repo, owner is custodian, SHA-256 recorded at sealing, `access.log` (never `.tsv`/`.txt`), same local
  evaluator on the owner's PC; sentences and labels never uploaded; Claude receives class/tag counts only.
- **Firewall:** near-duplicate check (3-gram Jaccard 0.80, `hudhud_sets.py`) against training, dev, Test A and every additions file
  before sealing; a near hit is rewritten, never removed from the check.
- **Use rule:** opened once, at G-R. If G-R fails and the student is retrained, R is spent; a new R is written for the next release
  attempt (same as Test A). It is never used to tune.
- **Open for the owner:** size (100 or 150); whether the hard-zero errors at G-R must be 0 of 150 or the bound is only reported (brief
  says hard-zero = 0; the bound is a statement of confidence, not a relaxation).

## G. Exam and evaluator additions RECORDED as proposals 1 Dec 2026 (from a checked outside audit; DESIGN only; ids GA1-GA9 so they do not clash with the gates G0-G4)

Source: the ChatGPT round-1 and round-2 reports of 1 Dec 2026, read by Claude. Only ideas that Claude checked against this repo are
listed (grep of docs, scripts and tests found none of them present). Nothing here changes the approved layout of Test A (50 situation
cards x 10 sentences, section A) or the sealed files; anything that would change Test A itself needs the owner's yes (a change
request). Items that need no change to Test A go into the evaluator, the dev set or the reserve R.

| Id | Addition | Where it lives | Needs the owner's yes? |
|---|---|---|---|
| GA1 | Unseen names and unseen amounts. Only when Test A opens at gate G1 (never before, so the counts cannot shape the pool), the owner's-PC check marks each sealed row "name seen / unseen" and "amount seen / unseen" against the FINAL training pool and prints COUNTS only. The report gives the metrics per stratum. If an unseen stratum has fewer than 100 rows [A: a round number, not derived], the claim "works on unseen names (or amounts)" is not made; the claim is then "not measured". | evaluator `hudhud_testa_eval.py` (report), run on the PC | No (reporting; no sealed sentence is printed) |
| GA2 | Self-correction cards ("500 nahi, 5000 diye": the LAST amount counts). Expected answer: the corrected amount, or CLARIFY if the correction itself is unclear. | Dev set and reserve R first (design in section F); a Test A tag only by a new change request (not yet written) | Test A: yes. Dev and R: no |
| GA3 | Ambiguous amount ("dhai ya teen hazar", "paanch ya saat sau") must CLARIFY; reading either number is a wrong amount (hard-zero). | Same as GA2; the amount parser test T9 of the K2 design already holds the plain forms | Same as GA2 |
| GA4 | Token-F1 and predicted-length ratio printed next to exact-match for every entity field (amount digits as a digit string, person, goods), so a model that predicts a too-long or too-short span is seen, not hidden by a lenient match. Amounts stay exact digit strings (C7). | evaluator report | No |
| GA5 | Per-field ask-back thresholds (amount, person, side, status), set on a SEPARATE calibration split that is never used for training and never inside Test A or R. Test A measures them once, it never sets them. | P1 report and runtime config | No (a threshold change after Test A has opened spends the exam; brief C6) |
| GA6 | Label-blind review sample: 100 random generated rows [A: a round number] are shown to a reviewer WITHOUT the label; the reviewer writes the meaning. Disagreement rate is reported. A Claude agent doing it is a quality check only; it is NOT the D25(a) label basis (Claude judging Claude). A person reading counts. | P1 | No |
| GA7 | ASR-style spoken-text noise cases (dropped, merged and swapped words; number words misheard) in the dev set; a label must not change under such noise. | dev set; generator side is K2 section 12 | No |
| GA8 | Tokenizer parity: golden token-id vectors, Python against Android (already in `docs/pc-runbook-e5-30nov2026.md`), and the token-fragmentation report (K2 section 12.3). | P0-8 and P2 | No |
| GA9 | Physical low-end phone tests (cold start, RAM, P99, battery) are an item of gate G2; the figure comes from a real cheap phone, not an emulator. Which phone: the owner's, later. | G2 | Owner provides the phone at G2 |

Status: recorded as PROPOSALS (brief C16: ideas found mid-programme go to the backlog until the owner or a gate takes them); not built. The source reports are outside AI text (ChatGPT, saved chats); no repo text with the app name was put in them by this work. Honesty notes: (a) GA1 depends on the sealed writers' own names and amounts, so the unseen stratum may be
small; the rule above says what happens then. (b) None of this makes the exam bigger; the 500 sentences stay the 500 sentences.

