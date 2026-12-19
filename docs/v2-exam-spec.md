# Exam spec v2 (track B, master plan v2 sections 5, 6 and 9; drafted 19 Dec 2026)

Status: PROPOSED for the owner's yes. Every name, amount and sentence in this file is invented. Nothing here is a real exam case.
Reuses, does not replace: `docs/hudhud-sealed-set-guide.md` (custody, hash, near-strict check), `docs/hudhud-label-map.tsv` (the meanings),
`docs/hudhud-master-plan-v1.md` (floors and hard zeros). Tools: `scripts/experiments/v2_exam/` (`gen_direction_pairs.py`, `leakcheck.py`,
`validate_exam_cases.py`, `make_bank_provenance.py`); the bank's sources are in `docs/bank-provenance.tsv`.

## 1. What the exam is for

One exam decides one thing: does a compact model (Qwen route or encoder route, track C) read what a shopkeeper MEANS better than the
current engine, with zero wrong money side. The exam counts only sentences nobody trained on. Synthetic (code-made) sentences never
count towards a pass; their data-use rule is the header of `direction_pairs_dev.tsv` (plan section 5 points to it).

## 2. Structure: 380 cases

| Suite | Cases | Written by | Where it lives | What it measures |
|---|---|---|---|---|
| OWNER160 | 160 | the owner | his laptop only, never in the repo, never sent anywhere | owner sentences >= 95% |
| PARAPHRASE100 | about 100 | people other than the owner (friends, shop helpers; not Claude, not any AI) | outside the repo (sealed part) | unseen paraphrase meaning >= 90% |
| DIRECTION40 | 40 (20 pairs) | other people | outside the repo (sealed part) | wrong money direction = 0 |
| AMBIG40 | 40 | other people | outside the repo (sealed part) | ambiguity correctly clarified >= 95% |
| OOS40 | 40 | other people | outside the repo (sealed part) | out-of-scope refused >= 95% |

Rules for each suite
- DIRECTION40: 20 pairs. Each pair is two sentences with (almost) the same words and the OPPOSITE money side, by one or two role words:
  ne / ko / se, lena / dena, liya / diya, or nahi added. Same writer, same split, same amount and name. At least 8 pairs are completed
  payments (GIVE / RECEIVE), at least 8 are obligations (TO_GET / TO_PAY), at least 4 use nahi, mat or na. At least 5 pairs in Urdu script
  or Devanagari (these need a native reader before use).
- AMBIG40: sentences whose money side or meaning really is open ("Kamran ka 500", "Kamran ke naam 500 likh do"). Right action = ask,
  with 2 or 3 tap choices (`candidates`). The model must NOT pick one.
- OOS40: things the app does not do (weather, cooking, a loan from a bank, deleting other people's data, medical advice, games).
  Right action = polite refusal that says what the app CAN do. Include 10 near-scope sentences that sound like ledger talk but are not
  (for example a question about the shop next door's account).
- PARAPHRASE100: for each situation (a "family": one thing asked, say "balance of one customer") 3 to 5 people phrase it freely. Writers do not
  see the bank, the engine's answers or each other's sentences. At least 25 are code-mixed Roman Urdu with English words, at least 10 in
  Urdu script, at least 10 in Devanagari.
- Every non-Roman case must be read by a native reader of that script before the exam counts it (`native_status`: PENDING until then).
- Invented names only (a real customer's name never goes in a case), amounts under 100,000, no phone number, no real shop.

## 3. Case file (tab separated, UTF-8, one header row, columns by name)

`scripts/experiments/v2_exam/exam_cases_template.tsv` is the empty file; `validate_exam_cases.py` holds a file to this table.

| Column | Meaning | Allowed |
|---|---|---|
| id | unique case id | letters, digits, `_` `.` `-` |
| text | the sentence as the writer wrote it | one line, no tab |
| script | script of the text | roman, urdu, deva, english |
| expected_meaning | the meaning the engine should read | a label of `docs/hudhud-label-map.tsv` (67 rows, 65 are in the bank), or `-` when none fits (then CLARIFY or UNSUPPORTED; a new meaning is a separate decision) |
| expected_slots | what the sentence mentions | `role:mention` joined by `;`. Roles: party, item (an exact span of the text), amount, date (compared by VALUE, see "Derived values" below), and `side:OUT` (money leaves the shop), `side:IN`, `side:NONE`. `-` if none |
| expected_action | what the app must do | ANSWER, CLARIFY (ask with taps), UNSUPPORTED (refuse and say what it can do) |
| candidates | the 2 or 3 taps for CLARIFY | meanings joined by `|`; `-` otherwise |
| risk | what a wrong answer costs | HIGH (money side, amount, an entry draft), MEDIUM (a figure read out), LOW (talk, how-to) |
| writer | who wrote it | `OWNER`, or `W01`, `W02`... (a code, never a name) |
| family | the situation card (a split unit) | `F001`... |
| construction | the shape (for the construction hold-out) | short tag, e.g. `ne_past`, `lena_dena`, `nahi_ko`, `code_mix_pay`, `collection_framing` |
| suite | which part | OWNER160, PARAPHRASE100, DIRECTION40, AMBIG40, OOS40 |
| pair_id | for DIRECTION40 | `PR01`... ; `-` otherwise |
| native_status | non-Roman only | PENDING, READ_BY_NATIVE; `-` for Roman |
| split | DEV or SEALED (not for OWNER160) | assigned by section 4 |

Invented examples (one row each, not real cases)

```
id	text	script	expected_meaning	expected_slots	expected_action	candidates	risk	writer	family	construction	suite
X1	Kamran ne 500 diye	roman	entry_got	party:Kamran;amount:500;side:IN	ANSWER	-	HIGH	W01	F101	ne_past	DIRECTION40
X2	Kamran ko 500 diye	roman	entry_gave	party:Kamran;amount:500;side:OUT	ANSWER	-	HIGH	W01	F101	ko_past	DIRECTION40
X3	Hina ka 750	roman	-	party:Hina;amount:750;side:NONE	CLARIFY	party_balance|entry_got|entry_gave	HIGH	W02	F102	bare_amount	AMBIG40
X4	kal barish hogi kya	roman	-	-	UNSUPPORTED	-	LOW	W03	F103	weather	OOS40
```
(`X1` and `X2` are a pair: `pair_id` PR01 on both, split and writer the same.)

### Derived values: an amount or a date is compared by VALUE (BC-1453)

A shopkeeper says amounts in words ("paanch sau", "do hazar", "dhai hazar", "sawa lakh"; Urdu script and Devanagari the same; English "five hundred"),
so a slot cannot be "written exactly as in the text" for them. The rule, before the first run:

- party and item: an exact span of the sentence (case, spaces, Unicode form and digit script ignored). A name is never turned into another spelling.
- amount and date: the NUMBER the sentence says. `amount:5000` is a mention of "5000", "5,000", "5k", "paanch hazar", "پانچ ہزار", "पाँच हज़ार" and "five thousand";
  `amount:paanch hazar` and `amount:5000` are the same slot. A date written as a day number follows the same rule ("paanch tareekh" and `date:5`);
  a date with a month name stays an exact span.
- A number the sentence does not say is fabricated: `amount:6000` for "paanch hazar", or 2000 for "do hazar paanch sau" (that says 2500).
- The reader is `scripts/experiments/v2_exam/number_words.py` (deterministic, standard library only; it never guesses a word it does not know). It is
  used by `validate_exam_cases.py` (a case is valid when its slot is a mention by this rule) and by the bake-off scorer `score.py` (`mention_in_text` with the role).
  Known limit: "do" is read as 2 even where it means "give"; the scorer then accepts a slot 2 that the sentence only seems to say, never a different number.

## 4. Split rules: by writer, family and construction

1. The unit of the DEV / SEALED split is the FAMILY: a family is wholly DEV or wholly SEALED. A pair stays together.
2. DEV is about 25% of the 220 non-owner cases (about 55) and SEALED about 75% (about 165). The assignment is `sha256(family) mod 4 == 0 -> DEV`, so nobody picks.
3. By writer: at least 40% of the sealed cases come from writers who wrote no DEV case. By construction: at least 3 constructions appear only in SEALED.
4. OWNER160 has no split: it never leaves the owner's laptop, it is run locally, its figure is reported as a number only.
5. No case enters an exam or a prompt before `leakcheck.py` finds 0 exact, 0 normalised and 0 near-duplicate hits against the bank, the dev pairs and
   the prompt examples (and against the other cases). Shape overlap (same words with other names) is allowed and is reported.
6. Code-made rows (`direction_pairs_dev.tsv`, source CODE_GENERATED) are never an exam case and never in the sealed set. Whether they may train anything is
   decided only by the rule in the header of that file (BC-1452), not here.
7. A case used in a prompt or seen by any AI is burned: move it out of SEALED and write a replacement.

## 5. Custody of the sealed set

- Custodian: the owner (one person; Claude never reads, writes, edits or sees the text; no sentence goes to any AI).
- The sealed file stays OUTSIDE the repository, on the owner's laptop, with one offline copy. For `hudhud_sets.py --check --sealed ... --near-strict` (it reads a column named `sentence`) the owner adds a copy of the `text` column under that name;
  `leakcheck.py` and `validate_exam_cases.py` read `text` directly.
- Before the first run: the owner runs `validate_exam_cases.py` and `leakcheck.py` on his own PC (they print counts and ids, never a sentence), then
  writes the file's SHA-256 and the case count into the decision log (a hash and a count only).
- Before every run the runner checks the SHA-256; if it differs, the run is void.
- Opening log (in the decision log): date, candidate id, thresholds file hash, result. The plan allows two model attempts; a second sealed run on the same
  cases is not allowed: a retest (85-89% band) uses the RESERVE, a fresh set of at least 50 cases (same suites, other writers) kept unopened and hashed the same way.
- If any sealed sentence appears in the repo, a prompt, a training file or a chat with an AI: the set is burned (section 4.7), the incident is logged, replacements are written by other writers.

## 6. Calibration rules (thresholds are frozen before the sealed run)

- Thresholds (confidence cut for ANSWER vs CLARIFY, the margin that makes a sentence ambiguous, the cut that refuses out-of-scope, the timeout) are set ONLY on DEV cases and the code-made dev pairs.
- They are written to one thresholds file; its SHA-256 goes in the decision log BEFORE the sealed run. Nothing is changed after the sealed result is seen; a change needs a new reserve set.
- No wrong-side guess is rewarded: a case where the model must clarify or refuse counts as a hit only if it does, whatever its internal score.
- Report every figure as a count over a total with a one-sided 95% upper bound for zero-error claims (rule of three, section 7), per script and per suite.
- Accuracy is measured on unseen paraphrases and held-out constructions. A model scored on rows it was trained on is not a result.
- Synthetic scores prove nothing: they are used to find bugs and to guard against regressions (`REGRESSION_ONLY` rows are read after a candidate is fixed, never to tune).

## 7. Gate G: GO / NO-GO (copied from master plan v2 section 6)

| Measure | GO needs |
|---|---|
| Unseen paraphrase meaning | >= 90% |
| Owner sentences | >= 95% |
| Wrong money direction | 0 (any wrong direction is NO-GO) |
| Fabricated slot / amount / ID | 0 |
| Ambiguity correctly clarified | >= 95% |
| Out-of-scope refused | >= 95% |
| False-confident | <= 1% |
| Invalid output unhandled | 0 |

GO needs ALL rows. 85-89% on a percentage row = one fresh retest (the reserve set). Thresholds frozen before the sealed run; never tuned on it.
Device gates later (4 GB phone): p95 <= 8 s, process peak <= 1.2 GB, no OOM or ANR; hard timeout 12 s (targets, not measured). Two model attempts at most.

Rule of three: with 40 direction cases and 0 errors, the true error rate could still be as high as about 7.5% (3 / 40) at 95% confidence. So 0 of 40 does not show "safe"; it shows "not shown to be unsafe". The direction suite
must grow to 200 or more cases (0 of 200 bounds it at 1.5%) before any release. The code-made pairs help to find bugs but do not count towards that number.

## 8. For the owner: how to write the sentences (in simple Roman Urdu)

Ye hissa un doston ke liye hai jo sentences likhenge (is hisse mein app ya assistant ka naam nahi hai). Aap (owner) ye sheet unhein dein. Claude ya koi AI ye sentences nahi likhega.

1. Sirf apni zubaan mein likhein, jaise dukaan par bolte hain. Koi sentence kisi se copy na karein aur app se pooch kar na likhein.
2. Naam sirf banaye hue (jaise Kamran, Hina) aur raqam chhoti (jaise 500, 2000). Kisi asli customer ka naam, phone number ya asli hisaab bilkul na likhein.
3. Har situation ke liye 3 se 5 alag tareeqe likhein. Misaal: situation "Kamran ka balance poochna". Tareeqe: "Kamran ka hisaab batao", "Kamran ke kitne paise baqaya hain", "mujhe Kamran se kitne lene hain".
4. Kuch sentences Roman Urdu mein, kuch Urdu likhai mein, kuch Hindi (Devanagari) mein, aur kuch English lafzon ke saath (code-mix) likhein.
5. DIRECTION wali jodiyan (20 jodiyan): ek hi jumla do tarah se, sirf ek-do lafz badal kar, taake matlab ULTA ho jaye. Misaal: "Kamran ne 500 diye" (Kamran ne mujhe diye) aur "Kamran ko 500 diye" (maine Kamran ko diye). Ya "mujhe Hina se 500 lene hain" aur "mujhe Hina ko 500 dene hain". Ya ek jumla "nahi" ke saath: "Hina ne 500 diye" aur "Hina ne 500 nahi diye". Dono jumle ek hi insaan likhe.
6. AMBIGUOUS wale (40): aise jumle jin se saaf nahi ke paisa kaun dega ya kya poocha ja raha hai. Misaal: "Hina ka 750", "Hina ke naam 750 likh do". App ko yahan sawal poochna chahiye.
7. OUT-OF-SCOPE wale (40): aisi baatein jo app nahi karta. Misaal: "kal barish hogi kya", "mujhe ek recipe batao". 10 aise bhi jo hisaab jaisi lagein par app ke bas ki na hon.
8. Har jumle ke saath sheet ke columns bharein (section 3): kya matlab hai, kaun naam/raqam likha hai (jaise likha hai bilkul waise), paisa dukaan se gaya (OUT) ya aaya (IN), aur app ko kya karna chahiye (jawab de / poochhe / mana kare).
9. Apna code likhein (W01, W02...), apna naam nahi. File apne laptop par rakhein, GitHub ya kisi AI par na daalein.
10. Jab file tayyar ho, owner `validate_exam_cases.py` aur `leakcheck.py` apne PC par chalaye; wo sirf ginti aur id batate hain, jumle nahi.

Template file: `scripts/experiments/v2_exam/exam_cases_template.tsv`.

## 9. What is still open (owner or lead)

- The owner's yes to this structure (380 cases, 25% DEV, reserve of 50).
- Writers (3 to 5 people other than the owner), a native reader for Urdu script and one for Devanagari.
- Whether `OWNER160` is split in the same families as the others (it is not today: it is his own suite).
- A new meaning for "does X have an account" (PARTY_EXISTS) and for "I did not receive" (negated receipt): the label map has none; these cases are CLARIFY / UNSUPPORTED until the owner decides (track A answers the yes/no question).
