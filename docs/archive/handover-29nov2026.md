# Handover — Hudhud training plan, Marhalas 0–10 (25–29 Nov 2026)

Branch `kmp-desktop-16`, last commit `1d24c70` (CI all green on it: build, instrumented, msi, proof, keyboard 30 and 35,
parity, publish). Test APK: the `kmp-test` pre-release, built from that commit. Nothing below was tried on a real phone.
Never push to `main`. No real customer names or numbers in this public repository (lesson 80).

## 1. Khulasa (Roman Urdu, for the owner)

- Hudhud Training Master Plan v1 ke Marhala 0 se 10 tak sab kaam ho gaya aur push ho chuka hai; Marhala 8 ka retrain aur
  sealed set (D18) aap ke hissay ka intezar kar rahe hain.
- Samajh ki percentage taqreeban nahi badli (aap ki 200 wali list 159, 1,000 wali 812 se 813). Asal behtari paise ki
  safety mein hai: ghalat side (lene/dene ulta) 4 se 0, aur Urdu/Hindi mein likha maal na milna 30 se 0.
- 26 Nov ko (subah 11:04, aap ke check log ki pehli qatarein; fix ki commit 11:23 par) aap ki shikayat ("Urea ka stock
  poochha, company ke naam aa gaye") ki wajah mili aur theek hui (BC-408): Hudhud sawal sahi samajh raha tha, ghalti
  jawab ke card mein thi. (Is handover mein pehle "29 Nov" likha tha: ghalat tha; commit aur register 26 Nov ke hain.)
- Ab sab se zaroori: aap ka **2 din ka phone test** aur **check log**. Us ke baghair retrain nahi hoga.
- Test APK (sirf ye ek link):
  https://github.com/aliehtisham052-dotcom/RoshanKhata/releases/download/kmp-test/RoshanKhata-kmp-test.apk

## 2. The owner's decisions in this chat

| Id | Decision | Where |
|---|---|---|
| D15–D21 | All "yes" (ask first when side/amount/person is unsure; business knowledge in 8 modules with source and date; sd/bn/fa/ar called beta; sealed set v2 of 500; concentration share only; plan v1 is the base; repository stays public) | `docs/decisions-25nov2026.md` |
| timeline | No phase kept for 2027; Marhalas 5–10 done now; D16's limits unchanged | same file, "26 November 2026 (03:44)" |
| D22 | OpenStax replaced as a source; `check_knowledge_atoms.py` refuses it | same file, `docs/decision-log.md` |
| D23 | Zakat kept as it is: the page, no ruling of Hudhud's own, rulings to a qualified Hanafi scholar | same |
| APK rule | Testing uses the `kmp-test` link; give ONE link only | owner's memory |
| Phone test | Yes, 2 days, about 70 real questions a day, mark wrong answers, share the check log at night | not yet done |
| Sealed set | The owner will look at it later; Claude never writes its sentences | D18 |

Standing rules that apply to everything below: Roman Urdu replies; facts and figures first; say before acting; fix by
severity; helpers (agents) only with his permission (given in this chat); no Fable; no paid tools; "Innovation 313" in
English; never name the app or Hudhud to outside AI services.

## 3. What was built, by Marhala

| M | What | Key files | Register |
|---|---|---|---|
| 0 | Decisions, plan in the repo, the baseline | `docs/hudhud-master-plan-v1.md`, `docs/hudhud-baseline-25nov2026.md` | M0 |
| 1 | Money first: a side/amount/person that is not certain is asked ("lene hain ya dene?"); "nahi diye", "dunga" are no entry | `HudhudMoneyFirstTest`, BC-318..325, 336 | M1 PARTIAL |
| 2 | Check-log triage tools (names masked, outside the repo), on-device speed test | `scripts/hudhud_checklog.py`, `docs/hudhud-field-test-guide.md` | M2 PARTIAL |
| 3 | Calibration (report only), offline gate, near-duplicate scan, model card template | `docs/hudhud-calibration-25nov2026.md`, `scripts/check_hudhud_offline.py` | M3 PARTIAL |
| 5 | The model decision: logistic regression and a linear SVM measured against the perceptron ensemble; **ensemble stays** | `docs/hudhud-learners-26nov2026.md`, `scripts/archive/finished-experiments/hudhud_learners.sh` | M5 DONE |
| 6 | Label map (65 labels in the bank, 67 in the code: `check_label_map.py`), Coordinator outcomes (ACCEPT, CLARIFY, SAFE_GUESS, REFUSE, DRAFT, NO_DATA), certainty per part, "no record" is never "Rs 0" | `HudhudCoordinator`, `HudhudCertainty`, `docs/hudhud-label-map.tsv` | M6 DONE |
| 7 | The talk as one state on both platforms: "no, the other Ali", follow-ups, yes/no/cancel | `HudhudDialogue`, BC-381..388 | M7 DONE |
| 8 (prep) | The training cycle as one reviewed command; its self-test is in Strings CI | `scripts/hudhud_cycle.sh`, `docs/hudhud-training-cycle.md` | M8 PARTIAL |
| 9 | Business knowledge: 8 modules, 30 atoms, each with source and date; margin, markup, break-even (F65–F69) | `HudhudKnowledge`, `AnswerKnowledge`, `PriceMath`, `shared/hudhud/knowledge/atoms.tsv` | M9 DONE |
| 10 | Advice: "should I give him more credit" (three facts, "the decision is yours", never yes/no); credit concentration (share only, D19); profit why with margin and buyers; the joke at the dues | `HudhudAdviceAsk`, `HudhudAdviceRules`, `AnswerAdvisor`, BC-395..402 | M10 DONE |
| 11 | Goods saved in Latin met by their Urdu, Arabic-script, Hindi, Bengali spelling | `HudhudGoodsScriptsTest`, BC-350..352 | M11 PARTIAL |
| 12 | Governance: data manifest, rights register, decision log | `scripts/hudhud_manifest.py` | M12 PARTIAL |
| S1 | Speed: a name index; 1,000 names p50 34 → 6.4 ms, 10,000 names 387 → 28 ms | `HudhudNameIndexTest`, BC-353..358 | S1 DONE |
| 26 Nov (late morning) | One name that is several products ("Urea" for Urea Sona, Fatima, Engro) answers the stock or price asked, a row each with its company, a total when every shelf is known and in one unit | `HudhudGoodsTotal`, `AnswerFacts.severalGoods`, BC-408 | — |

## 4. Figures (same sentences before and after; measured on a quiet machine)

| | 25 Nov | 26 Nov (after M7–M10) |
|---|---|---|
| Owner's 200 | 159 | 159 |
| Owner's 1,000 | 812 | 813 |
| Held-out 1,170 strict / lenient | 1,081 / 1,097 | 1,080 / 1,096 |
| Review D held rows | 1,046 | 1,047 |
| Review O held rows | 1,074 | 1,074 |
| Wrong side / amount / person / product | 4 on the side | 0 everywhere |
| Median read, held-out | 5.4 ms | 6.1 ms |
| Shared tests | — | 1,044 (after BC-408; run again 29 Nov with `scripts/shared_harness/run.sh`: OK, 92 classes, 1,044 tests) |
| Bug-class register | — | 355 classes, every one with its test |

`sense.bin` (434,933 bytes, SHA-256 `d79eab4b…6b5a`) was **not retrained** in this period; every gain is rules.
Floors are this build's figures: raise them, never lower them.

## 5. Why the percentage did not move, and what that teaches

The learnt sense is retrained only from a **proven mistake in the owner's own check log** (decided 25 Nov: no synthetic
retrain). Without that log the phases built the frame (map, coordinator, dialogue, knowledge, advice) and fixed money
safety by rules. The 29 Nov Urea case shows the other lesson: the tests held only "what did Hudhud understand", not
"what card does a shop with several brands of one item get". Such faults are found on a real book on a real phone.
A bug is an example of a class: find the root cause, list every related phrasing/screen, fix them all (his rule of 13 Nov).

## 6. How to work in this repository (what the next session must do)

1. Read `CLAUDE.md` (the 26 Nov night section and lessons 163–169 are the newest) and this file.
2. Local checks: `scripts/shared_harness/run.sh` (verdict is the summary line in `build/shared-harness/tout.txt`),
   `scripts/hudhud_baseline.sh --no-seeds`, `bash scripts/merge_gate.sh` (its list must match `strings.yml`).
3. Helpers each get their own `git worktree`, exclusive files, and never push; the lead merges (`docs/bug-classes.tsv`
   conflicts: keep both sides, check there are no duplicate ids) and pushes once to `kmp-desktop-16` only.
4. Read CI through check-run annotations on the GitHub API, not logs. A failed job may be re-run with
   `actions/runs/{id}/rerun-failed-jobs` (the MSI's ScreenProofTest has been flaky once).
5. Every new bug class goes into `docs/bug-classes.tsv` with its test (format: tests as `path::ClassName`, found as
   `YYYY-MM-DD`). A new golden answer is hand-written by the render rules and verified by CI's Robolectric run.
6. Before a retrain: `scripts/hudhud_cycle.sh`, measure two other seeds first (lesson 163), re-derive thresholds if the
   model's kind changes (lesson 165).

## 7. What is waiting, and for whom

| Waiting for | Item |
|---|---|
| The owner | The 2-day phone test and the check log (then Marhala 8's retrain; triage with `scripts/hudhud_checklog.py`, classes only, no rows copied: lesson 120) |
| The owner + a second writer | Sealed set v2: 400 Roman Urdu + 100 English sentences, written without seeing Hudhud's answers, kept in the owner's folder (D12, D18). **Changed 30 Nov 2026 by D24 (Test A): 50 cards x 10 sentences from the owner 100, a second person 150, shopkeepers' voice 100 and another AI 150; see docs/test-a-quota-and-evaluator-30nov2026.md** |
| A qualified Hanafi scholar | The Zakat and Qarz-e-Hasna atoms (K504, K701–K703) and the faith/story texts |
| A native reader | The new Sindhi, Bengali, Farsi and Arabic strings (called "beta", D17) |
| A person | Five rights-register licences to verify (RS-02, RS-10, RS-13, RS-16 and the new sources' reuse terms); all 30 knowledge atoms are still "reviewed_by pending", so cards say "general guidance" |
| The owner's call | A LICENSE file; whether to ship logistic regression later (better calibrated, needs thresholds re-derived) |

## 8. Known gaps (honest)

- Nothing was tried on a real phone, real printer or real wallet notice; CI and the harness only.
- Several-product answers: only stock and price answer for all of them; other facts (cost, suppliers, buyers) still
  offer a choice whose rows now ask that same fact of the one tapped. A "total" excludes products never traded.
- A product named in Urdu/Hindi/Arabic script for a Latin-saved product is met only through the shop's own "other names"
  and the guarded bridge; the loose route meets ordinary words (lessons 139–140).
- Spelled-out amounts in Bengali, Arabic, Farsi, Sindhi await a native check; a wrong figure is worse than a miss.
- Seven RTL lint notes appear on every build (same count before and after this work; the build passes).
- Marhala 3's per-meaning confidence gates were measured and **not** adopted (cost 8–11 owner rows, fixed no wrong side).

## 8b. The owner's first check log (29 Nov 2026 11:14; classes only, invented names, no row copied: lesson 120)

Read with `scripts/hudhud_checklog.py` (log kept outside the repository): 10 answers, all spoken, 6 marked wrong, none
right, 4 unmarked. **This is not the 2-day test** (about 140 answers): too few to retrain on. Eight rows are from 26 Nov
(before the BC-408 build) and two from 29 Nov 11:13. Readings from the rows, **not yet reproduced in the harness**:

- "How much Urea is in my stock" spoken, answered "which one do you mean?" (two product ids): the BC-408 class, 26 Nov
  rows, before the fix build. Whether it is still so on the current build is to be asked of the owner's phone.
- An ordinary word of friendship ("yaar") in a question about the app ("do you need the internet?") read as a customer
  whose name holds that word (e.g. a customer "Yar Khan"): a balance card for a settled customer. Class: lessons 139–140's
  "ordinary word named a man", here through a spoken filler.
- "Can you work as my business assistant for me" read as a money entry (Rs 1, "I took") asking which customer: a
  capability question read as a draft; the likely cause is "ek" (one) taken as the amount and "liye" (for) as "liya"
  (took). Money-first asked for the person, but guessed the side and amount.
- A lone nickname the book does not hold (e.g. "Chhotu") answered with the book's overview instead of "no such customer".
- A name said alone ("Ehtisham Ali") with five same-named customers asked "who?" once and took one customer the next
  time: to be looked at on the owner's phone.
- "What are you doing" answered with the list of what Hudhud can tell (marked wrong).

## 9. Recommendations

1. Run the phone test with questions he really asks in the shop; mark Wrong at once; share the log each night.
2. After the log: one retrain through `hudhud_cycle.sh`, with the owner's own wrong readings classed (not copied) first.
3. Add a "real shop" seed to the golden tests: several brands of one item, a product with no unit, a name in two scripts.
4. Have a scholar read the 4 Zakat/Qarz atoms and a native read the four beta languages before removing "beta".
5. Keep ANR (Play Console's vitals) among the top priorities in all later work.
