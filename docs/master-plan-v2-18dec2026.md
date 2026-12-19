# Master plan v2, 18 Dec 2026 (owner's yes: 18 Dec 23:58; replaces the "retrain per sentence" loop)

Every name, amount and sentence in this file is invented. The app and the assistant are never named to an outside AI.

## 1. Aim (one paragraph)

The assistant must understand what a shopkeeper MEANS (new wording, spelling, script, code-mix), say back what it understood, answer
with figures only from the app engine, offer the next step, and ask with 2-3 taps when unsure. Wrong money side = 0. Base app stays
about 24.5 MB; any model is an optional separate download (at most about 0.5 GB), never in the base app. Read-only: every entry still
needs the owner's confirmation.

## 2. Why the old loop failed (so it is not repeated)

`sense.bin` (15-seed perceptron, 434,933 bytes) picks one of 65 fixed meanings from word and n-gram features. It cannot open new
meanings and, for new wording, it guesses. More sentences in the same bank moved owner lists inside the seed noise (D15-26: window 5
NO-SHIP). So: NO more sentence-by-sentence training. Training of the classifier stops; v1 stays as the permanent fallback.

## 3. Six tracks, one exam, one decision

| Track | What | Model | Depends on |
|---|---|---|---|
| A | Answer style: restate first, answer, short explanation, one offer, 2-3 tap choices; yes/no for "does X have an account" (never open silently). Phone + desktop together | Opus | reply-plan-design-15dec2026 (build steps), turnframe-state-contract |
| B | Exam and data discipline: code-made direction pairs (dev/regression ONLY), provenance sidecar for the bank, v2 exam spec (about 380 cases), leak checker | Sonnet | none |
| C | Laptop bake-off pack: baseline vs untrained Qwen3-0.6B Q4 (llama.cpp, grammar JSON, existing meanings plus slots) vs fine-tuned small multilingual encoder trained on CODE-MADE and owner-written data; same exam, same day | Sonnet builds, Opus reviews | B |
| D | Knowledge cards: exact licence, attribution, access date per distinct source (sidecar register, no code change); advice vs figures stay separate | Sonnet | none |
| E | Next-step offers (rules now), forecast ("andaza") and recommendation rules: figures from the engine only, a forecast is labelled an estimate, never a fact; a learned ranker only after C passes and with consented data | Opus design, Sonnet strings | A |
| F | Safety and release: feature flag, shadow mode, rollback, timeout/cancel, one inference at a time, unload on idle, 16 KB page check, ANR watch, size record of native runtime, signed manifest and SHA-256 | Opus | C result |

One branch rule: only `kmp-desktop-16` changes in the main tree. Agents work in their own worktree and branch, commit WIP, keep a
`CHECKPOINT.md`; the lead merges one at a time and pushes. No force push, no history rewrite.

## 4. Order (what first, what after)

1. A, B and D start together (no file overlap: A = engine/UI/strings, B = scripts/experiments/v2_exam + sidecar docs, D = docs register).
2. C starts when B has the exam spec and the dev pairs.
3. E starts when A is merged (it reuses the reply plan lead/tail/chips).
4. F's design is written now; its code only after the C decision.
5. Decision gate G (section 6). Only the winner of C is integrated; the others stop.

## 5. Rules that never change

- No file of the owner's real sentences (`/home/claude/work/owner-dev`) and no sealed Test A is opened or copied; the laptop pack
  reads them locally and sends nothing out.
- No training text written by Claude or by any AI service whose terms forbid it. Allowed: code-made data from our own grammars,
  owner-written or consented sentences, openly licensed sources with the licence recorded, output of open-weight models whose
  licence allows it (record which). The Anthropic support ruling (2 Dec 2026): a classifier on Claude-written text is allowed; an
  open model fine-tuned as an assistant on Claude-written outputs is not. This is checked again before any encoder training.
- Code-made data (rows of `scripts/experiments/v2_exam/direction_pairs_dev.tsv`): its data-use rule is written once, in the DATA-USE RULE
  header line of that file (BC-1452); this plan does not restate it. Synthetic scores prove nothing: only human-written,
  construction-held-out cases count.
- Figures come only from typed engine functions. The model proposes a meaning and slots; Kotlin validates, resolves names, decides.
- Never normalise away nahi, mat, na, lena, dena, liya, diya, ne, ko, se.
- Sonnet and Opus only (no Fable, no Haiku). No paid tool or credit without a separate yes. APK, MSI, tags need the owner's separate yes.
- Bugs found on the way are registered as classes in `docs/bug-classes.tsv` (validator `scripts/check_bug_classes.py`) and fixed in
  batches, except harm to real data in the released app or a fault that blocks the work.
- A fact that can change (model size, licence, runtime support) is checked on its official page before it is used.

## 6. Gate G: the laptop bake-off (kill conditions in numbers)

Exam: owner's 160 (stay on his laptop), about 100 unseen paraphrases written by others, 40 money-direction contrasts, 40
ambiguous, 40 out-of-scope. Thresholds are frozen before the sealed run and never tuned on it.

GO needs ALL: unseen paraphrase meaning >= 90%; owner sentences >= 95%; wrong money direction 0; fabricated slot/amount/ID 0;
ambiguity correctly clarified >= 95%; out-of-scope refused >= 95%; false-confident <= 1%; invalid output unhandled 0.
Any wrong direction is NO-GO. 85-89% = one fresh retest. With 40 direction cases, 0 errors only bounds the rate at about 7%
(rule of three), so the direction suite is grown to 200+ before any release.
Device gates later (4 GB phone): p95 <= 8 s, process peak <= 1.2 GB, no OOM/ANR; hard timeout 12 s. These are targets, not measured.
Two model attempts at most (Qwen route, then encoder route). If both fail, the current engine is improved with data and guards and the
model search stops.

## 7. Reuse, do not redo

`docs/reply-plan-design-15dec2026.md` (design for A, section 13 has the build steps), `docs/turnframe-state-contract.md`,
`docs/bakeoff-14dec2026.md` (char n-gram and fastText challengers were already measured on the same bank: do not repeat),
`docs/hudhud-master-plan-v1.md` (floors and hard-zero gates still apply), `docs/capability-contracts.tsv`,
`docs/hudhud-glossary.tsv` (475 rows) and `HudhudAliasGate.kt` (spelling aliases exist), `HudhudDialogue.State`.

## 8. Correction recorded

On 17 Dec I said the app had no "what I understood" line. It has `hudhud_took_as` ("Samjha: X") but only on GUESSED answers
(`AnswerBook.guessed`). Track A therefore extends it to every substantive answer. The yes/no "does X have an account" answer is
confirmed absent (no existence Ask in `shared/src/jvmSharedMain`).

## 9. Owner items (cannot be done by Claude)

About 100 unseen paraphrases written by people other than him; 40 ambiguous; 40 out-of-scope; running the laptop pack (it reads only
his local files); a Hanafi scholar for the flagged cards and BC-1390; native readers for the non-verified locales; a real-phone test
of A (5 questions will be given); his separate yes before any APK or MSI.

## 10. Status log (the lead updates this; agents keep their own CHECKPOINT.md)

- 18 Dec: plan written; baseline commit 22fa59ab on `kmp-desktop-16`.
- 19 Dec: tracks A (Opus), B (Sonnet), D (Sonnet) dispatched, each in its own worktree and branch.
- 19 Dec: Track B finished and merged (fast-forward, bb93fb3f): 297 code-made dev rows (dev/regression only), bank provenance sidecar
  (13,374 rows: 13,369 AI-written pool, 5 unknown, 0 owner), exam spec (380 cases), leakcheck, case validator; 51 python tests OK;
  BC-1445 registered (19 duplicate bank rows, open). Rule-of-three for 40 cases is 3/40 = 7.5%, not "about 7%".
- 19 Dec: Track A finished and merged (0a26e3d3): restate line on every answer, existence yes/no (Ask.Exists, never opens silently), one next-step offer; strings in 9 locales (5 not native-verified). Bug classes renumbered BC-1446..1449 (BC-1445 is Track B's). Checked at merge: type check 2920 (= baseline), full harness OK 2057 tests, patch gates 16, strings OK. CI and a real-phone test still to come; goldens Exists.txt are hand-predicted (copy from the CI artifact if bytes differ).
- 19 Dec: Track D waits for a web-fetch permission (only the owner can answer it).
- 19 Dec: Track D merged (licence register: 65 sources, 25 keep / 28 permission / 12 replace; 103 cards, none person-reviewed). Track C merged (laptop pack `scripts/experiments/v2_bakeoff`, 79 tests; Qwen3-0.6B Q4_K_M third-party 397 MB, official repo only Q8_0 639 MB; BC-1450..1454).
- 19 Dec: Merge gate learned (BC-1455): harness + type check + patch gates are NOT enough; run every `run:` line of strings.yml too. CI Strings failed twice for real (HudhudExists.kt not in docs/hudhud-version-parts.tsv; a test phone not on the invented list); fixed in 1ff31369, Strings green.
- 19 Dec: Track E (remind / reorder / andaza / month answers; BC-1480..1486) is HELD on branch `v2-e-merged`, not on kmp-desktop-16. Full harness passes with it (2068 tests), but it changes the gold of 4 frozen sets (owner_set +Remind on 3 rows, owner_1000 and review_d/review_o: 5 rows moved to Remind/Reorder) and the hash pins `REVIEW_SHA_W2` / `SHA_W3` in scripts/hudhud_review_gold.py say 'measure the noise again first'. Needs the owner's yes: re-measure the seed noise on the changed sets (then pin the new hashes), or keep the sets frozen and drop the rule for those sentences.
- 19 Dec (later): Track E merged into v2-ge. The noise of the unchanged bank was measured again on the changed sets (D15-27): no bound grew (worst loss against shipped owner_set 4, owner_1000 0, held-out 4, review_d 5, review_o 4; wrong side 0), shipped counts 161 / 818 / 1120 / 1047 / 1075, so only the hash pins REVIEW_SHA_W2 / SHA_W3 were re-pinned; the thresholds stay.
