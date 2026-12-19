# Wide-variety input sentences: plan, label path and firewall (9 Dec 2026)

Design note. Claude wrote the sentences as INPUT examples only (D25, tag `claude-input`). This note commits no sentence: the
sentence files live OUTSIDE the repository (`/home/claude/work/claude-input/`) and nothing here trains anything. Nothing
enters a training pool before G0 is signed (D85). "The app" and "the chatbot" only; no product name in any sentence.

## 1. What is allowed, and by which decision

| Rule | Source | What it means here |
|---|---|---|
| Claude text as INPUT only; label never Claude's; never in sealed Test A or reserve R; never for a generative model | D25 (a)-(e) | Every row tagged `claude-input`; the files have NO label column |
| Label basis for money-direction rows | D34 (owner read and approved relabel rules 1-5) | The only label a row can get is what `scripts/hudhud_bank_relabel_check.py` says |
| Pilot meanings | D27 option A | `entry_gave`, `entry_got`, `to_get`, `to_give` + `transaction_status` |
| to_get / to_give are QUESTIONS; a statement of an owing is KOI NAHI, status FUTURE | D36 (a) | "X se 500 lene hain" is a hard negative, never `to_get` |
| Names as `{NAME}` placeholders | D36 (c), bank rule (lesson 80) | No real or invented name is typed; the generator fills names later |
| Leak rules | D26, D37 | 3-gram Jaccard >= 0.80 refuses; word Jaccard / edit similarity drop same-label, report other-label |
| Trainable languages now | brief C1 | ur-Latn and en ONLY |

## 2. Scope today: two trainable lists and one preview list

- **Trainable candidates (after the label path below and G0):** ur-Latn and en.
- **Preview, NOT FOR TRAINING:** Urdu script, Hindi, Sindhi, Bengali, Arabic, Farsi, Indonesian. Brief C1 does not cover them
  and their native read is pending: D82 gives these languages a separate model review only (no native reader exists for sd,
  bn, ar, fa, id), which is "not native-verified" by its own wording. The preview file says NOT-FOR-TRAINING on every row and in
  its header. It exists so that the matrix is ready when the scope widens; it is not leak-checked and not rule-checked (the
  D34 rules are Latin-script rules).

## 3. The matrix (language x region style x tone x task)

Task = a situation of `docs/scenario-study-09dec2026.md` (situations only; no source text copied). 24 situations used:

| Group | Situations | Role |
|---|---|---|
| Money facts (positives) | B01 credit sale, B02 full payment, B03 part payment, B04 cash lent, B05 advance, B06 paid supplier, B10 method (wallet/bank), D10 past payment told late | Candidates for `entry_gave` / `entry_got` |
| Total asks (positives) | A04 total to receive, A05 total to pay | Candidates for `to_get` / `to_give` |
| Hard negatives | D01 has X paid (question), D05 future promise and owing statement, D06 not paid, D07 conditional, B13 goods not money (units), B08 third-party payer, B09 two people / transfer, B11 second currency, M01 two amounts, J07 self-correction, F07 refund/return, B14 paid in kind, D11 status unstated, A02 which way (out of the pilot) | Never a positive label |

| Axis | ur-Latn values | en values |
|---|---|---|
| Region style | pk-generic, pk-punjab, pk-karachi, pk-kpk, pk-sindh, pk-seraiki, pk-gulf (diaspora), pk-uk (diaspora) | generic, pk-en, in-en, bd-en, ng-en, ke-en, uae-en, uk-en, us-en |
| Tone | neutral, polite, formal, hurried, rude, joking, elderly, young | the same eight |
| Style | plain, dialect (Punjabi/Seraiki/Sindhi verbs: "ditte", "lai gaya", "ghin gaya", "deesi"), code-switch ("payment receive ho gaye", "credit pe liya") | plain, dialect (pidgin "don pay", Indian "only", "has made payment"), code-switch (wallet names, "udhaar", "khata") |
| Amount forms | digits, "2,000", "rs 700", "5k", "3 hazar", "teen hazar", "paanch sau", "dhai hazar", "1.5 lakh", "pandra sau" | digits, "1,500", "2k", "3.5k", "five hundred", "50 thousand"; "rs", "lakh" only for pk/in/bd/generic |
| Spelling noise (K7, <= 30%) | voice-typing variants ("diey", "hzar", "udhar", "pese", "gae"); never on ne/ko/se, nahi, kal, tense, agar, kya | "recieved", "pymt", "a/c", "pls", "2day" |

Counts as written (VERIFIED from the files on 9 Dec 2026, after the leak drops of section 6):

| File | Rows | Positives | Hard negatives | Spelling-noise rows | Tones / regions / situations |
|---|---|---|---|---|---|
| wide-ur-latn.tsv | 1,612 | 1,010 | 602 | 382 (23.7%) | 8 / 8 / 24 |
| wide-en.tsv | 769 | 493 | 276 | 94 (12.2%) | 8 / 9 / 24 |
| preview-other-languages.tsv | 94 (ur 15, hi 15, sd 12, bn 13, ar 13, fa 12, id 14) | - | - | - | NOT FOR TRAINING |

Columns: `id, language, tone, region_style, situation, style, source(=claude-input), sentence`. No label column. Every body was
written by hand (280 Roman Urdu, 168 English); a seeded builder adds a tone/region opener or closer, an amount form and, for a
share of rows, spelling noise; each body appears at most 8 times (ur) or 7 times (en), below the D36 (c) per-frame cap.
Instruction openers ("darj kar dein", "please make an entry") are never put on a question; "chalo kuch to aaya"-type closers
only on payment facts.

## 4. How a row gets its label (D34 rules only)

1. The repository's rule (`predict`, `status_cues` of `scripts/hudhud_bank_relabel_check.py`, imported, not copied) reads the
   sentence. No rule fires: **ABSTAIN**. Two rules name different labels: **RULES-SPLIT**. Both are ask-back candidates or are
   dropped; neither ever gets a Claude label.
2. A rule fires and no HOLD fires: **RULE-LABEL**, class `label=rule`.
3. HOLD cues only WITHHOLD a label, never set one: any status cue on an entry row (question, negated, conditional, future);
   units without a money word; a second currency; two persons or a kinship/agent payer; two figures; self-correction; refund or
   return; cheque (pending, scenario B10/D04); owing statement (D36 a); promise or condition words the status list lacks
   ("jayega", "wada", "once", "he'll"); number words in a sentence the rule reads as a total ask; a **noise flip** (the rule
   gives another label once the spelling noise is undone); a hard-negative situation tag; a situation whose direction the
   rule contradicts. HELD rows are hard-negative material whose label needs a status rule a person has approved (section 7).
4. `transaction_status` is NOT set by these files: the STATUS_CUES list is a pointer in the script, not an approved rule.

Result (VERIFIED, 9 Dec 2026, 2,381 rows kept):

| Language | RULE-LABEL | HELD | ABSTAIN | RULES-SPLIT | Rule labels given |
|---|---|---|---|---|---|
| ur-Latn (1,612) | 647 | 291 | 670 | 4 | entry_got 321, entry_gave 191, to_get 70, to_give 65 |
| en (769) | 355 | 142 | 272 | 0 | entry_got 184, entry_gave 103, to_get 37, to_give 31 |

Findings for the rule (pointers for a person, D34 rule 6 is still open):
- 18 rows (ur 16, en 2) would have been labelled the WRONG way or as a fact although they are hard negatives, and only the
  situation cross-check held them: "logon ne mujhe kitna dena hai" read as `to_give` (word order the `fig.get.ne_dena_mujhe`
  rule misses); "X ne aaj phir 500 ka udhaar kiya" read as `entry_got` (`ur.got.ne_paid` takes "kiya"); "X ke 500 chuka diye"
  read as `entry_got` (`ur.got.ne_bare_verb`); "X brought back the item, money back" read as `entry_got`.
- 2 rows flipped by spelling noise alone: "supplier X ko 1200 ada kar diey" falls from `ur.gave.ko` to `ur.got.generic`.
  The noise-flip hold catches this class without any situation tag.
- About 40% of rows ABSTAIN, mostly dialect verbs ("ditte", "lai gaya", "deesi"), "don pay", "has made payment", "paid X
  for the stock". This is the rule's honest reach, not a gap to be filled by Claude's judgement.

## 5. Firewall: never sealed, never reserve, never measured

- No path containing sealed, reserve, situations or test-a was opened, searched or named while writing; the sentences were
  written from the scenario study's situation list only and were never shaped after any exam item.
- The sentence files stay outside the repository and are not committed; only this note is.
- Leak gate (section 6) ran against the measured sets (held-out, owner, review) in this sandbox. The sealed Test A and reserve R
  were NOT CHECKED here (they are the owner's, off this machine): before any training run the owner's PC runs
  `hudhud_cycle.py gate --leak-only --additions ROWS --sealed .. --reserve ..` and `hudhud_claude_input_ledger.py --check` on
  the RULE-LABEL rows, and compares the situation tags with the sealed 50 (a 3-gram check cannot see a repeated situation).
- Never in C5 or any text-writing model (D25 b); never given to an outside party or AI. Stopping rule: remove by the
  `claude-input` tag (docs/claude-input-rows-30nov2026.md section 4).

## 6. Leak gate result (VERIFIED, 9 Dec 2026)

`python3 -I scripts/hudhud_cycle.py gate --leak-only --additions <2,400 rows> --out build/wide-variety-leak` (the documented
leak-only path of `hudhud_cycle.sh`'s gate; no `--sealed`/`--reserve`, said as NOT CHECKED in its report):
- 2,400 written (ur-Latn 1,620, en 780); **19 rows dropped** (ur 8, en 11): 21 near-duplicate hits (3-gram) and 1 exact hit
  on measured sentences, 2 same-label D37 hits, 1 English row with no letter once `{NAME}` is removed (several hits can fall
  on one row). Kept: ur-Latn 1,612, en 769.
- 10 rows (ur 9, en 1) carry a D37 word/edit hit against a row with another or no label: REPORTED and kept, marked
  `report-d37` in the results file for a person to decide.

## 7. What is open

1. **Owner (unavoidable for the hard negatives only):** a 5-minute read of a STATUS rule, like D34's readout: "nahi/not/hasn't
   = NEGATED; dega/will/kal ... dega/promised = FUTURE; agar/if/once/jab = CONDITIONAL; kya/did/?/ya nahi = QUESTION; a
   statement of an owing = KOI NAHI, FUTURE". Until he says yes, the 433 HELD rows stay out of the pool and only the 1,002
   RULE-LABEL rows (meaning only) can go forward after G0.
2. Claude (no owner action): put the four rule weaknesses of section 4 to the rule-6 list, each with a test, before the rule
   labels any new row; the 946 ABSTAIN/SPLIT rows wait for those rules or for a human reader.
3. The preview list waits for brief C1 to widen and a native read (D82 is a model review, not that).
