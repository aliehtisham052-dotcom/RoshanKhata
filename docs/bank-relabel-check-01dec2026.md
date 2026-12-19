# Rule-based relabel check of the bank's money-direction rows (1 Dec 2026)

Status: a check, not a decision. It changes no bank row and trains nothing. Counts below were produced on 1 Dec 2026 by
`python3 -I scripts/hudhud_bank_relabel_check.py` (tests: `python3 -I scripts/test_hudhud_bank_relabel_check.py`, 15 pass).

## 1. Why, and what was checked

- The bank (`shared/src/jvmSharedTest/resources/hudhud/bank.tsv`, 13,374 rows) was written WITH its labels by Claude
  (`scripts/gen_hudhud_bank.py`, header lines 3-4). D25 condition (a) and the kickoff brief say labels come from rules, the owner
  or humans. So a bank row may enter the pilot student's pool only after a rule or a human has re-checked its label.
- Scope is pilot option A (`docs/archive/pilot-payment-intent-scope-01dec2026.md`): `entry_gave`, `entry_got`, `to_get`, `to_give`, in
  Roman Urdu (`ur-Latn`) and English (`en`) only. The language of a bank row is not in bank.tsv; the script finds it from the
  bank's own sources (`shared/hudhud/<lang>.tsv` and `more/`), by label + sentence.
- Meanings (label map + annotation guide section 2), always from the shop's side: `entry_gave` = the shop handed money or goods
  on credit out; `entry_got` = the shop received money; `to_get` = the ask "how much will the shop get"; `to_give` = "how much
  will the shop give". Two readings that surprise a newcomer, both per the guide: "Ali ne 500 diye" is `entry_got` (ne marks the
  payer), and "Ali took 500 on credit" / "Ali ne 800 ka maal udhaar liya" is `entry_gave` (the shop gave goods on credit).

## 2. The rule (simple, ordered, no AI)

- A sentence with a figure or `{NAME}` is read as an ENTRY (gave or got). One with neither is read as a FIGURE ask (to_get or
  to_give). The rules are ordered regexes on the lower-cased words; the first that fires decides; its id is printed.
- Entry, Roman Urdu: got = "NAME se / ki taraf se ... mile, aaye, wasool, liye"; "NAME ne ... diye, jama, wapas, adaigi, bheje";
  "NAME ... de gaya". gave = "NAME ko ... diye / diya / udhaar / qarz"; "main ne ... diye"; "NAME ke khate mein / par ... udhaar,
  likh, charha"; "NAME ... udhaar liya / le gaya".
- Entry, English: got = "NAME paid / deposited / cleared / returned / gave me"; "got, received, collected ... from NAME";
  "payment ... came from NAME". gave = "I gave / lent / sold ...", "gave NAME ...", "given ... to NAME", "NAME took / borrowed",
  "write / add / put ... udhaar / credit ... NAME".
- Figure: to_get = "others owe me" (owe me, "X ne ... dena hai mujhe", pay me), lena, milne, wasool, receivable, to get, to collect,
  outstanding, stuck, bahar; to_give = dena, dene, payable, "I owe", zimme, qarza, "mujh par", to pay, debt, liabilities.
  A last, weaker pass reads the counter-party only (customers, gahak -> to_get; suppliers, companies, dealers -> to_give).
- Output per row: AGREE (rule predicts the bank's label), DISAGREE (rule predicts another label), ABSTAIN (no rule fires).
  A second, separate flag marks an ENTRY row with a `transaction_status` cue (question, negation, condition, future), because
  only a DONE statement may open a draft (label schema). It is a pointer, never a label change.

## 3. Real counts (bank.tsv, 1 Dec 2026)

Rows per label per language, then the verdicts:

| Language | Label | Rows | AGREE | DISAGREE | ABSTAIN |
|---|---|---|---|---|---|
| ur-Latn | entry_gave | 23 | 23 | 0 | 0 |
| ur-Latn | entry_got | 23 | 23 | 0 | 0 |
| ur-Latn | to_get | 22 | 21 | 0 | 1 |
| ur-Latn | to_give | 22 | 22 | 0 | 0 |
| en | entry_gave | 23 | 23 | 0 | 0 |
| en | entry_got | 23 | 23 | 0 | 0 |
| en | to_get | 22 | 21 | 0 | 1 |
| en | to_give | 22 | 21 | 0 | 1 |
| **Total** | | **182** | **179** | **0** | **3** |

- 182 matches the earlier measured Roman Urdu + English money-direction total in the scope note. Per language: ur-Latn 90
  (89 / 0 / 1), en 90 (88 / 0 / 2); the other 2 rows are sentences present in both languages' sources ("total receivable",
  "total payable"), both AGREE.
- The other 643 rows of the four meanings (825 in all nine languages) are in other languages and are not checked here.
- Entry rows with a status cue (question, negation, condition, future): 0 of 92.
- Held-out set (`heldout.tsv`, never in the bank, 8 rows per language): 16 of 16 AGREE. Too few rows to say more than "no alarm".

### The 10 example DISAGREE rows: there are none

The rule found no DISAGREE row in the bank. Instead, here are the 3 ABSTAIN rows (Claude-written bank text), then what the rule
does on sentences it did not see (section 4).

| Verdict | Language | Bank label | Sentence | Why the rule stays silent |
|---|---|---|---|---|
| ABSTAIN | en | to_get | total udhaar in market | "udhaar" with no side word (the guide's "bare word of debt", no stated side) |
| ABSTAIN | ur-Latn | to_get | sab ka udhaar jama karo kitna banta hai | same: no lena / dena / customer word |
| ABSTAIN | en | to_give | how much I oh in total | typo for "owe" |

The first two are real side-ambiguity: a shopkeeper could mean either side, and the annotation guide says such a row must never
be used as a money-direction test. A human should decide them (keep with a side, or drop from the pilot pool).

## 4. How far the rule reaches (honest numbers)

- **Sensitivity (does a wrong label get caught?)** With every one of the 182 labels flipped in memory (gave<->got,
  to_get<->to_give): 179 are caught as DISAGREE, 3 as ABSTAIN, 0 missed. So a pure direction flip would not slip through.
- **Paraphrase probe (does the rule read unseen wording?)** 28 invented sentences written after the rules, labelled by Claude
  (so not human truth): 15 AGREE, 1 DISAGREE, 12 ABSTAIN. The one DISAGREE is "Ali paid nothing, I gave 500" (bank-style label
  entry_gave; the rule reads "Ali paid" as entry_got): a mixed sentence, and a negation. The ABSTAINs are wording the bank does
  not use ("paid 500 to Ali", "pending from buyers", "amount due from clients", "kitna udhaar chukana hai", "ko 500 wapas kiye").
  Reading: high precision, low recall off the bank's own phrasing. The probe is in the test file so the numbers can be rerun.
- **Control (is the rule a classifier of the meaning?)** No. Of 2,770 rows of OTHER meanings in ur-Latn/en, a direction rule
  fires on 247 (re-measured 1 Dec 2026 by running the script at HEAD; an earlier text said 242) (for example `who_owes_most` "who owes me the most" -> to_get, `collected` "aaj kitne paise wasool hue" -> to_get,
  `party_last_payment` -> entry_got). Those rows are never checked, but it means a row that belongs to a neighbouring meaning
  (who_owes_most, collected, not_paid) and was mislabelled to_get would still AGREE here. The check sees direction only.

## 5. What a human must review

1. The 3 ABSTAIN rows above (2 are true side-ambiguity; 1 is a typo row).
2. The rule list itself (about 35 regexes in `scripts/hudhud_bank_relabel_check.py`, ids `ur.*`, `en.*`, `fig.*`). The rule is
   Claude-written code, so under D25 (a) the owner (or a second human) should read it once and accept it as "the rule"; otherwise
   the check is Claude judging Claude.
3. All 182 rows are short; a native reader can scan them in about 15 minutes. Priority classes, where a keyword rule and a
   shopkeeper may differ: "Ali took 500" and "Ali ne ... udhaar liya" (entry_gave by the guide, easy to read as "got");
   "Ali 15000 de gaya hai" (entry_got, "de gaya" is a loose cue); `to_get`/`to_give` rows that name the other party ("market ka
   kitna dena hai mujhe", "logon ne kul kitna dena hai mujhe" - read as to_give / to_get by the rule, either side can be argued).
4. The meaning boundary the rule cannot see: to_get vs `who_owes_most` / `collected` / `not_paid`, and entry rows that are really a
   sale (`sold goods worth 1500 to Ali on credit`) rather than a plain entry. A person reads the label map for those.
5. Before the rows enter the pool, the owner decides what an AGREE means: this document treats it as "a keyword rule found no
   conflict", never "label verified".

## 6. Limits (do not skip)

- The rules are heuristics written AFTER reading these very rows (and tuned on them: three rules were added and one tightened after the
  first run, for "put ... on Ali's account", "mujh par ... udhaar", and "pay me"). So 179 of 182 is an optimistic figure for this
  bank only. The bank is also very regular (about 25 near-templates per meaning), which makes agreement easy.
- AGREE is not proof. If the bank's author and the rule's author (both Claude) share one misreading, both agree and nothing
  flags it. The sensitivity run (every label flipped in memory is caught) follows directly from the 179 AGREE: the rule reads only the sentence, so it adds no second proof. It shows the rule does not ignore direction words; it does not show the labels are right.
- The language of a row comes from the bank's source files, not from reading the sentence. A row not found in any source is
  dropped from the counts (none was in scope).
- Not covered: the 7 other languages, the other bank meanings, `transaction_status` as a label (only the cue flag), person and
  amount fields, and Kotlin behaviour (no Kotlin was run).
- Nothing was written to the bank. The DISAGREE/ABSTAIN file (`--out`) carries sentence text, so write it outside the repo.

## 7. Reproduce

    python3 -I scripts/hudhud_bank_relabel_check.py                          # counts, sensitivity, control
    python3 -I scripts/hudhud_bank_relabel_check.py --out /tmp/relabel.tsv   # + the non-AGREE rows (outside the repo)
    python3 -I scripts/hudhud_bank_relabel_check.py --bank shared/src/jvmSharedTest/resources/hudhud/heldout.tsv
    python3 -I scripts/test_hudhud_bank_relabel_check.py

## 8. Standing under D25 (added after the independent review, 1 Dec 2026)

This script is Claude's own rule run over Claude's own rows. It is a FLIP DETECTOR and a pointer for a person, NOT the "rule or human"
label basis that D25 (a) and brief C item 2 ask for. A row may take `label=rule` in the additions file only after the owner (or a person
he names) has read this rule once and accepted it, or has checked the row himself. Until then the money-direction bank rows stay out of
the pilot pool, as the pilot-scope doc says.

**Update 1 Dec 2026, 07:12 (D34):** the owner has read rules 1-5 and said yes. The money-direction bank rows may now take `label=rule` where
this script's rules decide them (AGREE); the 3 ABSTAIN rows and any row a rule flips stay out until a person checks them. Rule 6 (shop words
missing from the list) is still open: when he adds words, the rule file is changed and the check re-run. Still true: the script was written
after reading these rows, so its 179/0/3 figure is optimistic; a person's spot check of a sample is the honest next check.

