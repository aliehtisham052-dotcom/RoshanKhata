# Label basis, group P (party reads): 9 meanings in the bank + `who_owes_least` (1 Dec 2026, WS2)

Status: PROPOSED (docs only). Nothing here labels, trains or changes a bank row. Workstream WS2 of
`docs/archive/parallel-plan-all-meanings-01dec2026.md` (approved as D41). Tags: VERIFIED (command or file:line) or ASSUMPTION.
Every example sentence below is INVENTED for this document (Claude-written, `claude-input`), never training or exam data.
Paths: `H` = shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt, `AB` = .../AnswerBook.kt.

## 0. Facts this rests on

| Fact | Value | Source |
|---|---|---|
| Who wrote the bank's labels | Claude (Fable), on the owner's yes; the generator only copies `label<TAB>sentence` | VERIFIED `scripts/gen_hudhud_bank.py` lines 3-4 |
| Bank | 13,374 rows, 65 meanings | VERIFIED command C1 below. Note: the 13,374 rows are `shared/src/jvmSharedTest/resources/hudhud/bank.tsv`; `shared/hudhud/*.tsv` hold 5,850 rows and `more/*.tsv` 8,780 (C2); the bank is both, less held-out and duplicates (generator header) |
| Group P rows | 1,856 in all languages; 412 in ur-Latn or en | VERIFIED C3 |
| The engine's rule reader | C0 reads a sentence into an `Ask`; `labelOf` (H:2212-2314) turns that `Ask` into a bank meaning; the dispatch (H:2339-2436) turns a meaning back into an `Ask` | VERIFIED by reading both blocks |
| Person is decided by Kotlin, not by the label | every P meaning that needs a person passes `named` (H:2370-2376); none takes the person from the label | VERIFIED H:2370-2376 |
| D34 covers only the 4 money-direction meanings | rules 1-5 of `docs/relabel-rule-readout-01dec2026.md` | VERIFIED `docs/decisions-01dec2026.md` line 30 |
| Rule of three | 0 errors in n gives a 95% upper bound of 3/n (500 -> 0.6%, 150 -> 2.0%) | VERIFIED `docs/test-a-quota-and-evaluator-30nov2026.md` lines 34, 181; `docs/hudhud-master-plan-v1.md` line 44. It is NOT written in `docs/g0-gate-report-30nov2026.md` (VERIFIED: `grep -n -i "three\|3/" docs/g0-gate-report-30nov2026.md` finds no rule-of-three line), so this doc cites the two files that carry it |

## 1. The meanings, their basis and rows

Basis codes: R = rule from the engine/app data; R+Hm = rule proposes, a human confirms; R+OW = Apache-2.0 open-weight
model proposes, a human confirms; H = human only. Risk class A for the whole group (skill map rows 23-36).

| # | meaning | dispatch | rows all / ur-Latn+en / other 7 | money rule fires on (of the ur-Latn+en rows) | basis | check |
|---|---|---|---|---|---|---|
| 23 | who_owes_most | H:2362 | 207 / 46 / 161 | 19 | R+Hm | 100% |
| 24 | not_paid | H:2364 | 207 / 46 / 161 | 9 | R+Hm | 100% |
| 25 | likely_payers | H:2366 | 206 / 46 / 160 | 20 | R+Hm | 100% |
| 30 | party_balance | H:2370 | 205 / 45 / 160 | 2 | R+Hm | 100% |
| 32 | party_last_payment | H:2372 | 206 / 46 / 160 | 21 | R+Hm | 100% |
| 33 | party_limit | H:2373 | 206 / 45 / 161 | 8 | R+Hm | 100% |
| 34 | party_promise | H:2374 | 207 / 46 / 161 | 8 | R+Hm | 100% |
| 35 | party_when_pays | H:2376 | 207 / 46 / 161 | 4 | R+Hm | 100% |
| 36 | party_details | H:2375 | 205 / 46 / 159 | 0 | R+Hm | 100% |
| - | who_owes_least | H:2363 | 0 / 0 / 0 (not in the label files) | - | none yet | - |
| | **total** | | **1,856 / 412 / 1,444** | **91** | | |

"Money rule fires on" = rows of this meaning that `scripts/hudhud_bank_relabel_check.py`'s money-direction rules would read as
one of the four M meanings (C4). These are exactly the rows where group P meets group M; they matter most (section 4).
R+OW is NOT chosen for any P meaning: the engine already proposes for all nine languages, and a second machine proposal
does not remove the 100% human read class A needs (ASSUMPTION: Claude's judgement). It stays an option only as an
independent second proposer whose disagreements are shown to the human first.

## 2. The rule per meaning (what in the sentence decides)

The engine's proposal is `labelOf(C0's reading)` (H:2212-2314), run with the learnt sense off (`HudhudSense.ready` false,
H:1121), names filled as `HudhudSenseTest.filled` does. The plain rule below is what the owner reads and says yes to.

Split first (all P): **a person named** (`{NAME}` or a known name) -> one of the `party_*` meanings; **no person** ->
who_owes_most / not_paid / likely_payers. **A money figure with a person and a done verb** is an ENTRY (group M), never P.

| meaning | the sentence decides it when | invented example (yes) | invented counter-example (no, and what it is) |
|---|---|---|---|
| who_owes_most | no person; "who / kaun / kis" + "most / sab se zyada" + owing ("udhaar, baqi, dena hai") | "sab se zyada udhaar kis par hai" | "kul kitna lena hai" (to_get: no "who"); "sab se zyada kis ne khareeda" (goods/sales, not owing) |
| not_paid | no person; who/list + not paid ("nahi diye, abhi tak nahi, payment nahi aayi") | "kin logon ne abhi tak paise nahi diye" | "Bilal ne paise nahi diye" (a person + negation: an entry NEGATED, M, D36 / schema) |
| likely_payers | no person; who + will pay soon ("aaj/is hafte dega, pay karne wale") | "is hafte kaun kaun paise dega" | "Bilal kab dega" (a person: party_when_pays) |
| party_balance | a person + how the account stands ("hisaab, balance, kitna baqi, kitna lena/dena us se") | "Bilal ka hisaab kitna hai" | "Bilal ko 300 diye" (figure + done: entry_gave); "Bilal ka number" (party_phone, group K) |
| party_last_payment | a person + last + payment ("aakhri baar kab/kitna diya, last payment") | "Bilal ne aakhri payment kab ki" | "Bilal ne 300 diye" (entry_got; 21 bank rows of this meaning trip the money rule, C4) |
| party_limit | a person + limit ("limit, hadd, kitna udhaar de sakte hain") | "Bilal ki limit kitni hai" | "Bilal ko 300 udhaar diye" (entry_gave) |
| party_promise | a person + promise ("wada, promise, kaha tha kab dega") | "Bilal ne kya wada kiya tha" | "Bilal kal 300 dega" (statement of the future: KOI NAHI + FUTURE, D36(a), BC-113 guard H:2392) |
| party_when_pays | a person + WHEN he will pay, asked ("kab dega, when will he pay") | "Bilal paise kab dega" | the same statement with a day and no question word (as above) |
| party_details | a person + everything about him ("details, maloomat, poori tafseel, profile") | "Bilal ki poori details dikhao" | "Bilal ka hisaab" (party_balance; the engine itself treats details/balance as close, `HudhudSenseTest.kt` line 61) |
| who_owes_least | no person; who + least owing | "sab se kam udhaar kis par" | not in the label files: no row exists to label (O5 of the plan) |

Not mechanical in Python: every P rule needs the person split (a name list) and the question/statement split, which the
engine decides with `named` and `VoiceQuestion.saysFuture/moneyNotMoved` (H:2392, 2394). A Python copy would be a second
Claude-written rule over Claude-written rows, and class A is read 100% by a person anyway, so no Python rule is added
(VERIFIED decision recorded here; the existing money check already reports the 91 boundary rows, C4).

## 3. Human check size

- Class A: **100%** of the 412 ur-Latn/en rows are read by the owner (or a person he names). Reason: a P label says something
  aloud about one named customer; a sample cannot show zero (rule of three: 0 wrong in a 150 sample still allows 2.0%,
  about 8 wrong rows of 412). Time: the 182 money rows were judged readable in about 15 minutes
  (`docs/bank-relabel-check-01dec2026.md` section 5 item 3); 412 rows scale to about 34 minutes (ASSUMPTION: same pace).
- The 91 boundary rows (section 1) are shown FIRST on the sheet, with the money rule's reading beside the bank label.
- The person and side are NOT checked by this label read (Kotlin decides them, section 0); the sheet shows the meaning only.

## 4. Disagreement rule

1. The human's label wins over the engine's proposal and over the bank's (Claude's) label. Never Claude decides.
2. Human unsure, or "both readings are possible" -> the row is CLARIFY (`ambiguity` != NONE, schema line 24, D31(1)), never
   the likelier reading.
3. Human says the sentence is not shop talk, is broken, or belongs to a meaning outside the label files (e.g. a private note,
   `Facet.NOTE` has no meaning, H:2262) -> the row leaves the pool.
4. A row of a P meaning that the human reads as an M meaning (entry or to_get/to_give) leaves the P pool and is NOT moved to M by
   this check; M's pool is decided under D34 only.
5. Each row's result carries `label=human` (the human changed or confirmed it) or `label=rule` (only where the owner has
   said yes to the rule text above AND the human read agreed); a row with no human read stays out (class A).

## 5. What the owner reads and says yes to (least effort first)

| # | Item | Effort | Unblocks |
|---|---|---|---|
| P-1 | The 10 rule lines of section 2, read in Roman Urdu (section 7), "haan" or "ghalat: ..." per line | about 5 minutes | the engine proposal may be shown as a rule |
| P-2 | The split rule (person named -> party_*, a figure + done verb -> entry) | one yes/no | all P rows |
| P-3 | party_details vs party_balance: keep two meanings, or treat a "details" ask as balance | one yes/no | 91 rows (46 + 45) |
| P-4 | The 91 boundary rows (shown first) | about 8 minutes, ASSUMPTION | the rows nearest group M |
| P-5 | The other 321 ur-Latn/en rows | about 26 minutes, ASSUMPTION | the rest of P in two languages |
| P-6 | Name a native reader for each of ar, fa, bn, id, sd, hi (and say whether he reads ur himself) | names only | 1,444 rows of other languages |

## 6. What stays C0 (no safe label basis today)

- All 1,444 rows in the seven other languages until a reader of that language has read them 100% (class A): the engine
  proposes for all nine languages, but no human can confirm them yet (ASSUMPTION that the owner does not read ar, fa, bn, id,
  sd fluently; he may read ur and hi, P-6 asks).
- `who_owes_least`: 0 rows; nothing to label until O5.
- Every P meaning stays answered by C0 until S1 (scope; P is outside the Fin answer, D41) and S6 (`party_balance` has no gate,
  AB:1187-1203, owner item O3) are green, whatever the labels.

## 7. Owner readout (Roman Urdu)

Har line par "haan" ya "ghalat: ..." likhein. Misaal ke naam aur raqam farzi hain.
1. Jumle mein kisi ka naam ho to sawal usi gahak ka hai (party_...). Naam na ho to sab gahakon ka (kaun sab se zyada, kis ne nahi diye, kaun dega).
2. Naam + raqam + "diye/liye" ho to ye khate ki entry hai, sawal nahi ("Bilal ko 300 diye").
3. "Bilal ka hisaab kitna hai" = party_balance. "Bilal ki poori details" = party_details. Dono alag rakhein ya aik? (P-3)
4. "Bilal ne aakhri payment kab ki" = party_last_payment. "Bilal ki limit" = party_limit. "Bilal ne kya wada kiya tha" = party_promise.
5. "Bilal paise kab dega" (sawal) = party_when_pays; "Bilal kal 300 dega" (khabar) = koi entry nahi, sirf future.
6. "Sab se zyada udhaar kis par hai" = who_owes_most; "kin logon ne abhi tak nahi diye" = not_paid; "is hafte kaun dega" = likely_payers.

## 8. Commands (run from the repo root; read only, no network)

- C1 `wc -l shared/src/jvmSharedTest/resources/hudhud/bank.tsv` -> 13374; labels: `cut -f1 <bank> | sort -u | wc -l` -> 65.
- C2 `cat shared/hudhud/*.tsv | grep -vc '^\s*$\|^#'` -> 5850; same for `shared/hudhud/more/*.tsv` -> 8780.
- C3 `python3 -I /home/claude/work/ws2/count.py "$PWD"` (outside the repo; reads bank + sources via the relabel script's own
  `language_index`, prints rows per meaning: all, ur-Latn, en, either).
- C4 the per-meaning money-rule fires: the same loop over `hudhud_bank_relabel_check.predict` for non-M rows (kept at
  /home/claude/work/ws2); total = the script's own control line: `python3 -I scripts/hudhud_bank_relabel_check.py | grep control`
  -> 2,770 seen, 247 fired (P 91, S 25, K 56, I 75, T 0). Note: `docs/bank-relabel-check-01dec2026.md` section 4 says 242;
  today's run says 247 (VERIFIED by re-running; WS2 did not change `predict` or `control`; the doc predates a later rule edit,
  ASSUMPTION).
