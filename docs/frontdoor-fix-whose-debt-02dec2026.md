# Front-door fix: whose debt a question asks about (2 Dec 2026)

Status: PROPOSED (not committed, not pushed). Register rows BC-620..BC-624 (staged in /home/claude/work/vq-rows.tsv). Only
`shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/VoiceQuestion.kt` (VQ) changed, plus the new test
`shared/src/desktopTest/kotlin/com/innovation313/roshankhata/data/VoiceQuestionWhoseDebtTest.kt` (15 tests). Hudhud.kt was not
touched (section 6 has what is left for it). Every figure was MEASURED with the shared harness's method (lesson 93) on frozen
scratch copies: first of HEAD 6b66f95, then again of HEAD cc0e13d (the readings of the two HEADs' row dumps are byte-identical);
each copy has settings.gradle.kts and app/src/main/assets/hudhud/sense.bin (RowDump stops with "no sense.bin" otherwise). Every
sentence and name is invented; no sealed, test-a or owner-set file was opened.

## 0. Facts first

| Fact | HEAD cc0e13d | This change |
|---|---|---|
| held-out strict | 1080/1170 | 1080/1170 |
| owner_set | 159/200 | 159/200 |
| owner_1000 | 813/1000 | **814/1000** (K0309: About OWNER_NAME -> Figure TO_GET, now right) |
| review_d / review_o | 1047/1047, 1074/1074 | 1047/1047, 1074/1074 |
| Rows whose reading changed (all 4,491 rows of the five sets) | - | **1** (the row above, better) |
| Casual-name review probe (7 books, 2,610 readings) | - | **0** changed (byte-identical) |
| This fix's probe (211 sentences x 2 books = 422 readings) | - | 205 changed, every one better or same (section 4); **0 worse** |
| New wrong side / amount / person | - | **0** |
| Planted bugs | - | section 5 |

## 1. Root cause

Whose debt a sentence asks about was decided by keyword lists, never by the grammar that says who owes.

- **Supplier (BC-620).** `supplierOwed` took any supplier/company money sentence as the shop's payable; `payableSaid` and
  `payableAsked` then held that against the sense and the rules. "mere suppliers ke zimme kitne paise hain" (my suppliers owe how
  much) was TO_GIVE. A supplier's balance runs either way: the owner pays an advance, the goods cost less, the supplier owes him.
  "zimme" was in no list, and a party holding the money ("suppliers ke paas", "logon par") was read only with "mera/mere".
- **The owner's own credit (BC-621).** `MY_DEBT` had "mera qarz" and "mere zimme" but not "mera udhaar"; "udhaar" alone is the
  shop's credit given, so "mera zaati udhaar kitna hai" was TO_GET. A plain phrase could not simply be added: "mere paise udhaar
  hain", "mera udhaar par diya maal", "mera udhaar logon par", "mera udhaar ek party ke paas" are the shop's money out.
- **How many vs how much (BC-622).** With no VQ reading, Hudhud's `book` rule CUSTOMER + HOW_MANY -> Count fired on "kitne" even in
  "customers ke zimme kitne paise hain", and the sense's count_customers label agreed.
- **The shop as the doer of a loan (BC-623).** `sideUnsure` treats every bare loan as two-sided (BC-318) without reading the doer
  and the verb: "maine kitna qarz liya" asked "lene hain ya dene?"; "maine kitna udhaar liya" was TO_GET (the wrong side).
- **Late payers (BC-624, from agent B's HEAD finding).** "der se paise dene wale", "customers late to pay" were TO_GIVE by the
  keywords "dene" and "to pay"; they are customers who owe and pay late (D49: not paid).

## 2. The change (VQ only)

| Rule | Where | What |
|---|---|---|
| Grammar first | `classify`, right after NOT_PAID | `grammarOwes(t)`: OTHERS -> TO_GET (WHO_OWES_MOST / WHO_OWES_LEAST with a most/least word); SHOP -> TO_GIVE. Before any side keyword or party word. |
| X ke zimme | `zimmeOwes` | The first "zimme" said: "my/our/own" right before it (mere, meray, hamare, humare, Punjabi sade/saade, apne, میرے, ہمارے, ساڈے, मेरे, हमारे) -> SHOP; else the word before its link (ke/kay/k, Punjabi de, کے, دے, के, दे) is the owner: "my" -> SHOP, a pronoun (us, is, un, aap, tum, اس, आप...) -> null (the rest decides), anyone else -> OTHERS. Spellings: zimme, zimmay, zimmey, zime, zimay, zimma, jimme..., ذمے, ذمہ, ذمّے, जिम्मे (the nukta goes in `normalise`). A named man ("Ali Raza ke zimme") is still his account (the name is read first in Hudhud). |
| A party holds the money | `heldBy` | A party word (customers, gahak, log, suppliers, company, kis...) before "ke paas", or before "par/pe/upar", with a money or debt word, and no word of giving or getting -> OTHERS. "dukaan ke paas" (a place), "mere paas" (the shop's cash) and "customers ke paas kitna maal hai" (goods) are no holder. |
| mera udhaar | `myUdhaar` | mera/hamara/sada (+ zaati/apna/niji) + udhaar/qarz, and nothing after it that makes it the shop's money out (par/pe/mein/diya/gaya/paas), no holder, no other giver, no money coming back (wapas, milega), no "lena", no customer word -> SHOP. |
| Loan by the shop | `loanBy` | A loan or credit word, the shop's own "maine/humne/میں نے/मैंने" and no other doer: liya/li -> SHOP, diya/di -> OTHERS. Qarz-e-Hasna is left out (its own question). |
| How many people | `countsPeople` | "kitne" straight before a word of people with no "kitne paise / kitni raqam / kitna / how much": the grammar gives way (a count stays a count), but `supplierOwed` and `payableSaid` still use the grammar (`saidOwes`): "kitne suppliers ke zimme paise hain" is never the shop's payables. |
| Supplier keyword | `supplierOwed`, `payableSaid` | Never the shop's payable when the grammar says the others owe. |
| Side said | `sideSaid` | True when the grammar says the side, so the sense never turns it and the side is never asked. |
| Late payers | `latePayers` | A word of lateness (`LATE`) and a payer's form (dene wale, dete, pay, payers, دینے والے, देने वाले) and not the shop as payer (I, we, maine, mujhe, میں نے, मुझे...) -> NOT_PAID. |

Not changed on purpose: `ALL` (keywords never a name), `MY_DEBT`, `sideStated`, `owedToTheShop`, `owedByTheShop` (changes to the
last three were planted out and survived: the grammar branch already decides first, so they were removed as dead weight).

## 3. Existing decisions held

D44 M4 "ustad kitne paise dene hain" -> the shop's TO_GIVE (tested). BC-318 "kitna qarz baqi hai", "kitna qarz liya hai" (no
doer) still ask the side. "supplier ka baqaya kitna hai", "suppliers ke kitne paise dene hain", "kis supplier ko nahi diya" stay
TO_GIVE; "supplier se kitne lene hain", "log mujhe kitna denge", "logon ke paas mere kitne paise hain" stay TO_GET (tested).

## 4. The probe: HEAD vs this change (tools/p1.txt 192 + tools/p2.txt 19 sentences, 2 books each, 205 of 422 readings changed)

| HEAD -> new | n | Verdict |
|---|---|---|
| Count(CUSTOMERS) -> TO_GET ("customers ke zimme/paas/par kitne paise", all scripts, garbles) | 44 | better (money asked) |
| TO_GIVE -> TO_GET (suppliers/company ke zimme / ke paas / ke upar, "mera qarz logon par") | 40 | better (wrong side fixed) |
| TO_GET -> TO_GIVE (mera/hamara (zaati) udhaar, 3 scripts; maine udhaar liya; humare zimme baqi) | 34 | better (wrong side fixed) |
| DidYouMean(side) -> TO_GIVE / TO_GET (maine/humne qarz liya / diya, Urdu, Hindi; mera zaati qarz) | 24 | better (side stated) |
| TO_GIVE -> NOT_PAID (late payers, 3 scripts) | 11 | better (wrong side fixed) |
| Guessed(X) -> X (logon ke zimme, apne zimme...) | 10 | same side, now sure |
| Guessed(TO_GIVE) -> TO_GET (supplieron ke zimme, किस के ज़िम्मे) | 5 | better |
| NOT_PAID / Guessed(NOT_PAID) -> TO_GET (kis kis ke zimme, customers de zimme) | 8 | same side (the total instead of the follow-up line) |
| Collected, WhenPays, Status(STAFF), Unknown, Count(PRODUCTS/SUPPLIERS) -> TO_GET / TO_GIVE / NOT_PAID | 22 | better (a money question read as money, right side) |
| WHO_OWES_MOST -> WHO_OWES_LEAST ("kis ke zimme sab se kam") | 2 | better |
| NOT_PAID -> TO_GIVE (Punjabi "saade zimme kinne paise ne") | 2 | better |
| TO_GIVE -> Count(SUPPLIERS) ("kitne suppliers ke zimme paise hain") | 2 | better (no wrong side; KNOWN GAP: a count of all suppliers, not of those who owe) |
| TO_GIVE -> NeedName ("company ke paas kitne paise hain" in a book with a "... Company") | 1 | same/better (asks whose) |

## 5. Planted bugs

The run: /home/claude/work/agentG/tools/mut.sh (engine + the four jvmSharedTest helpers + this test; the file put back each time),
lists tools/muts.sh (round 1) and tools/muts2.sh (round 2).

- Round 1, 30 mutants: 22 killed. Survivors: S6 (sideStated), O1 (owedToTheShop), O2 (owedByTheShop) were dead code: removed from
  the change. Z3 (link-then-"my" owner), S1 (supplierOwed guard), S2 (payableSaid guard), L4 (Qarz-e-Hasna out of loanBy), H4
  (holder needs money) got sentences that kill them.
- Round 2, 10 mutants (the five above, H5 debt words as money for a holder, LP1-LP3 late payers, C3): 9 killed (Z3, S1, S2, L4, H4,
  H5, LP1, LP3 at once; LP2 "late word off" after "paise dene wale kaun hain" was added). C3 (`payableSaid` reading `grammarOwes`
  instead of `saidOwes`) survives as an EQUIVALENT mutant: S1's guard in `supplierOwed` already gives the same answer.
- Every grammar rule has at least one killing test: zimmeOwes (Z1-Z7), supplierOwed/payableSaid (S1, S2), the classify branches
  (S4, S5), sideSaid (S3), countsPeople (C1, C2), myUdhaar (U1-U4), loanBy (L1-L4), heldBy (H1-H5), latePayers (LP1-LP3).

## 6. Harness runs (full, run.sh, every jvmSharedTest Hudhud*/Voice* + the listed desktopTest files)

| Tree | Result |
|---|---|
| HEAD cc0e13d as is | 1090 run, 2 failures: HudhudCasualNameTest "positives - a question about the man a call word names still opens him" and "a number after a thank-you or greeting is an entry" (HEAD's own: the committed VoiceEntry change d7b632f vs HEAD's committed copy of that test; the working tree's copy of the test is newer) |
| cc0e13d + this change, VoiceQuestionWhoseDebtTest listed in desktop_tests.txt | 1105 run, the same 2 failures, nothing else; the 15 new tests pass |

The new test compiles with the engine and the four jvmSharedTest helpers alone (HudhudRealPages, HudhudShown, HudhudEntities,
HudhudModelTest for the shipped sense): it belongs in `scripts/shared_harness/desktop_tests.txt`.

## 7. Left (not this fix)

- **Hudhud.kt (recommended, not made):** "customers ke kitne paise hain", "customers ke paas kitna maal hai" with no side said are
  still Count(CUSTOMERS): `book` (cc0e13d Hudhud.kt `m.has(HudhudMind.C.CUSTOMER) && m.has(HudhudMind.C.HOW_MANY) -> return
  Ask.Count(Thing.CUSTOMERS)`) and the sense's count_customers label (`"count_customers" -> Ask.Count(...)` in the label map) both
  fire on "kitne". Measured on a scratch copy: gating only `book` with `!m.has(HudhudMind.C.MONEY)` does not help (the sense's
  count_customers still wins in `decide`) and moved "suppliers ke kitne paise hain" from TO_GIVE to Count(SUPPLIERS). Both places
  need the gate, and the money-without-side case should ask the side (`DidYouMean([TO_GET, TO_GIVE], Unsure.SIDE)`).
- "maine der se paise diye", "i pay late" read NOT_PAID by the sense (the shop paid late; classify reads nothing): Hudhud's
  `decide` needs a guard like the F17 "a giving said is never not paid" rule for the shop as doer.
- "mere paas logon ke kitne paise hain" (theirs with me = TO_GIVE) reads Drawer; "mera qarz wapas kis ne kiya" reads TO_GIVE
  (HEAD's; who returned my loan).
- "mera kul udhaar kitna hai" stays TO_GET (one filler between "mera" and "udhaar" is not read as the owner's debt: ambiguous).
- No figure is "what the suppliers owe the shop" alone: "suppliers ke zimme" answers the shop's whole TO_GET.
