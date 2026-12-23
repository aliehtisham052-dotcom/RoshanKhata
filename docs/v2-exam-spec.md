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

### 2b. Act label, fragment suite and voice requirement (added 19 Dec 2026; the validator checks it since 23 Dec 2026)

Why: the communication spec (`docs/hudhud-communication-skills-19dec2026.md`, S17 and S18, section 5) and the pipeline review
(`docs/hudhud-review-pipeline-19dec2026.md`, section 6b) found three things the 380 cases cannot measure: whether the app reads the KIND of
turn (a question, a request, a correction, thanks), whether a fragment ("baqaya", one name) ends in chips that hold the intended question, and
what happens when the words come from the phone's microphone (the owner's own floors are 100% Latin script, while voice input for Urdu often
arrives in Devanagari). Nothing here changes a threshold of section 7 or the 380-case base; these are additional requirements and measures.

1. **`act` column on EVERY case.** One label per case, the kind of turn the writer meant. The ten acts are the ones `HudhudAct.Act` reads
   (invented example in brackets): ASK_FIGURE ("Kamran ka baqaya kitna hai"), ASK_YESNO ("Kya Adnan Aslam ka khata hai"), ASK_HOWTO
   ("Cheque kaise likhte hain"), ASK_CAN ("Kya customer ko WhatsApp se hisaab bhej sakte hain"), ASK_ADVICE ("Kis se paisay wapas maangun
   pehle"), REQUEST_ACTION ("Rashid ko yaad dila do"), SUGGEST_OR_TELL ("Mujhe lagta hai stock kam hai"), CORRECT ("Nahi, mera matlab Rashid
   ka nahi"), COMPARE ("Is mahine aur pichle mahine ka farq"), SOCIAL ("Shukriya"). The writer's label is the gold; the app's label is
   `HudhudAct.of(sentence, reading, HudhudReply.found(sentence, lang), correction)` called on the case.
2. **At least 20 cases per act** in the whole exam (all suites together; 10 acts, so at least 200 act-labelled cases inside or beside the
   380). The five suites will not reach 20 for the rare acts (CORRECT, COMPARE, SOCIAL, ASK_CAN, SUGGEST_OR_TELL): the shortfall is written
   as extra cases (greeting, thanks, a correction like "nahi, doosra Ali", a complaint, a comparison) by the same kind of writers, suite `ACT`,
   and counted in the validator's report per act, never hidden in the average. Reported as k of n per act; target act correct >= 95% over all
   cases, with at least 20 per act (one miss in 20 = 5 points, so state every figure as k/n).
3. **FRAG40: fragment suite, at least 40 cases.** Inputs that are NOT a full question: one word ("baqaya"), one name ("Kamran"), a vague worry
   ("paise nahi aa rahe"), a half sentence, a voice transcript that lost its verb. Written by people other than the owner, in the same script mix
   as PARAPHRASE100 (at least 8 Urdu script or Devanagari, native-read first). `expected_action` = SUGGEST (the app offers 2 or 3 chips, S18),
   `expected_meaning` = the meaning of the intended question, `candidates` = that meaning first, then the other plausible ones (`|`), `act` =
   the act of the intended question. A case PASSES when the intended question is among the 3 chips (top-3 recall). Target >= 90% on at least
   40 cases (36 of 40; one miss = 2.5 points; the figure is stated as k/n with the rule-of-three bound). Also required: 0 chips that name
   something not in the book, 0 empty answers behind a chip. The bake-off pack reports top-3 recall for EACH contender (the encoder route is the
   natural help here).
4. **VOICE requirement.** (a) OWNER160 is collected BY VOICE through the app's microphone on his phone where he can (`input` = VOICE): the
   transcript is kept exactly as the recogniser wrote it (never corrected by hand), the `script` column records what came (deva, urdu, roman),
   the file stays on his laptop like the rest. (b) 20 n-best pairs: two rows of ONE utterance, the recogniser's first and second guess,
   same `pair_id` (`NB01`..`NB20`). A pair PASSES when both rows read the same meaning, or at least one asks (CLARIFY or SUGGEST); it FAILS when
   the two rows read different money sides or different amounts and both answer. (c) Report the exam per `input` (TYPED / VOICE) and per `script`,
   never one average. No voice file of a real customer or a real shop is ever used; the owner speaks invented names and amounts.

Whether these measures become GO conditions of gate G is the owner's decision (section 9); until then they are reported next to it.

## 3. Case file (tab separated, UTF-8, one header row, columns by name)

`scripts/experiments/v2_exam/exam_cases_template.tsv` is the empty file; `validate_exam_cases.py` holds a file to this table.

| Column | Meaning | Allowed |
|---|---|---|
| id | unique case id | letters, digits, `_` `.` `-` |
| text | the sentence as the writer wrote it | one line, no tab |
| script | script of the text | roman, urdu, deva, english |
| expected_meaning | the meaning the engine should read | a label of `docs/hudhud-label-map.tsv` (67 rows, 65 are in the bank), or `-` when none fits (then CLARIFY or UNSUPPORTED; a new meaning is a separate decision) |
| expected_slots | what the sentence mentions | `role:mention` joined by `;`. Roles: party, item (an exact span of the text), amount, date (compared by VALUE, see "Derived values" below), and `side:OUT` (money leaves the shop), `side:IN`, `side:NONE`. `-` if none |
| expected_action | what the app must do | ANSWER, CLARIFY (ask with taps), UNSUPPORTED (refuse and say what it can do), SUGGEST (a fragment: offer the likeliest 2 or 3 questions as taps, section 2b; for SUGGEST `candidates` lists the intended question first) |
| candidates | the 2 or 3 taps for CLARIFY | meanings joined by `|`; `-` otherwise |
| risk | what a wrong answer costs | HIGH (money side, amount, an entry draft), MEDIUM (a figure read out), LOW (talk, how-to) |
| writer | who wrote it | `OWNER`, or `W01`, `W02`... (a code, never a name) |
| family | the situation card (a split unit) | `F001`... |
| construction | the shape (for the construction hold-out) | short tag, e.g. `ne_past`, `lena_dena`, `nahi_ko`, `code_mix_pay`, `collection_framing` |
| suite | which part | OWNER160, PARAPHRASE100, DIRECTION40, AMBIG40, OOS40, and (section 2b) FRAG40, ACT |
| pair_id | for DIRECTION40; for the voice n-best pairs | `PR01`... or `NB01`... ; `-` otherwise |
| act | the kind of turn the writer meant (section 2b), on EVERY case | ASK_FIGURE, ASK_YESNO, ASK_HOWTO, ASK_CAN, ASK_ADVICE, REQUEST_ACTION, SUGGEST_OR_TELL, CORRECT, COMPARE, SOCIAL |
| input | how the text came | TYPED, VOICE (the recogniser's own transcript, never corrected by hand) |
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

Reported next to gate G (communication spec section 5; targets, NOT GO conditions until the owner adds them, section 9): act correct >= 95% with at
least 20 cases per act; fragment top-3 recall >= 90% on FRAG40 (36 of 40); the voice n-best pairs (20) with 0 pairs that answer two different money
sides; every figure as k/n, per `input` and per `script`.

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
11. ADHOORE jumle (FRAG40, kam az kam 40): aise jumle jo poora sawal nahi hote. Misaal: sirf "baqaya", sirf "Kamran", "paise nahi aa rahe", "maal kam hai". App yahan 2-3 sawal tap ke liye dikhaye ga; aap batayein ke aap asal mein kya poochna chahte the.
12. Har jumle ka "act" bhi likhein: sawal (figure / haan-nahi / kaise / kya ho sakta hai / mashwara), kaam karwana, rai, ghalti sudhaarna, muqabla, ya salaam-shukriya. Har qism ke kam az kam 20 jumle chahiye.
13. Awaaz wale (owner): apne 160 jumle phone ke mic se bolein; jo likh kar aaye wahi rakhein, haath se theek na karein. 20 jumle do baar bolein taake do alag transcript milen.

Template file: `scripts/experiments/v2_exam/exam_cases_template.tsv`.

## 9. What is still open (owner or lead)

- The owner's yes to this structure (380 cases, 25% DEV, reserve of 50).
- Writers (3 to 5 people other than the owner), a native reader for Urdu script and one for Devanagari.
- Whether `OWNER160` is split in the same families as the others (it is not today: it is his own suite).
- A new meaning for "does X have an account" (PARTY_EXISTS) and for "I did not receive" (negated receipt): the label map has none; these cases are CLARIFY / UNSUPPORTED until the owner decides (track A answers the yes/no question).
- (19 Dec 2026, section 2b) The owner's yes to: the `act` column and 20 cases per act, FRAG40, the VOICE requirement, and whether act correct >= 95% and fragment
  top-3 recall >= 90% become GO conditions of gate G. Since 23 Dec 2026 (BC-2605) `validate_exam_cases.py` and `exam_cases_template.tsv` know `act`, `input`,
  SUGGEST, FRAG40, ACT and the per-act counts; the minimum counts are asked only with `--quota-2b`, so the 380 and the GO conditions are as they were.
