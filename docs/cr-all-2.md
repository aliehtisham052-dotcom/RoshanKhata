# Change request CR-ALL-2: all 67 meanings in parallel, and the Anthropic scope for groups P, S, K, I, T

**Status 2 Dec 2026:**
- **Part A (the parallel plan replaces the waves): APPROVED by the owner as D41** (1 Dec 2026, about 21:10;
  `docs/decisions-01dec2026.md` line 50, `docs/decision-log.md` line 54). Recorded here for completeness; nothing in part A
  is changed by this file.
- **Part B (scope for groups P, S, K, I, T; plan step S1, owner item O6): DRAFT, owner sends.** Claude sends nothing. The
  message is `docs/archive/scope-request-all-meanings-draft.md`. No decision row exists for part B yet; it gets one when the answer
  comes or the owner signs a per-group line (section 6).

Format copied from CR-A / CR-B (`docs/change-requests-30nov2026.md`) and CR-D18-1 (`docs/test-a-quota-and-evaluator-30nov2026.md`
section C): current text, proposed text, evidence, changes / unchanged, impact, re-run, risk, who decides, reversible,
approval line. Workstream: WS10 of `docs/archive/parallel-plan-all-meanings-01dec2026.md` (line 62). Tags: VERIFIED (file:line) or
ASSUMPTION.

---

## 1. Current text (exact)

- D41, last sentence (`docs/decisions-01dec2026.md` line 50): "Anthropic scope: only group M (money direction) is inside the Fin
  answer today, the other groups wait for the scope question or the owner's accept-risk wording per D25(d)."
- Evidence file (`docs/evidence-anthropic-fin-chat-30nov2026.md` lines 28-29): "the question described a money paid/received
  classifier. D25 is therefore used for the pilot student on the money-direction and payment-intent rows only; the bank's other
  61 meanings (greetings, app questions) stay in C0 unless the full scope is put to Anthropic on this ticket."
- Plan step S1 (`docs/archive/parallel-plan-all-meanings-01dec2026.md` line 76): "Scope: inside Fin scope (M only) or the owner's written
  answer from Anthropic, or the owner's per-group accept-risk in writing (D25 d style)" for P, S, K, I (T only if learnt).

## 2. Proposed (part B)

1. The owner sends `docs/archive/scope-request-all-meanings-draft.md` on the same Support conversation (O6). It describes only "an AI
   chatbot inside a business ledger app" (no app, assistant, brand or person named), the non-generative classifier over 67
   fixed meanings with field tags (side, person slot, product slot, time window, amount), Claude text as INPUT examples only,
   labels from rules and the owner's checks, and asks one yes/no question for groups P, S, K, I, T.
2. The answer is recorded PER GROUP (section 5), and each group's S1 is set by the table in section 4.
3. Until a group's S1 is green, that group uses no `claude-input` row in any training pool. C0 keeps answering it (plan section 3,
   last paragraph). Group M is unchanged (D25, D27, D41).

### Scope: what is asked, and what is not

| Group | Meanings (skill-map rows) | Count | Risk | Asked now | In plain words (as in the draft) |
|---|---|---|---|---|---|
| M | 21, 22, 37, 38 + `transaction_status` | 4 | A | no, already covered (D25); the draft names the two totals so Anthropic can correct it | money given / received; to get / to give |
| P | 23, 24, 25, 30, 32-36 + `who_owes_least` | 10 | A | yes | one customer or supplier: balance, last payment, limit, promise, when he pays, details, who owes most/least, not paid |
| S | 17-20, 26, 27, 59-61 | 9 | B | yes | the shop's money totals |
| K | 28, 29, 31, 39-43, 53-57 | 13 | B/C | yes | goods, stock, cheques, plans, staff, deliveries, activity |
| I | 11-16, 44-52, 58, 62 | 17 | B/C | yes | counts, shop and app information, help |
| T | 1-10, 63-65 + `name_story` | 14 | C | yes, flagged "may stay on rules" | small talk and three animations |
| front door | the nine kinds of `docs/frontdoor-kind-spec.md` | 9 | - | yes, described as "a first step only sorts the kind" | sorts the sentence kind or says "not sure" |

Counts VERIFIED against plan section 1 (4+10+9+13+17+14 = 67). Not asked, never allowed (unchanged, D25 b and c): any
generative model or the generative reserve C5 trained on Claude text; Claude text in a sealed exam (Test A, F, group exams);
Claude's judgement as a label; giving Claude text to a third party.

## 3. Evidence

1. The first answer covered a money paid/received classifier only: evidence file lines 28-29 (VERIFIED, quoted in section 1).
2. The permitted shape is a narrow non-generative classifier; open-ended generation or a general assistant is prohibited; Fin
   cannot issue formal written authorization: `docs/ai-terms-check-30nov2026.md` lines 92-118; evidence file items 1-5.
3. The Support article lists "using Outputs as training targets for models" as prohibited and mentions "written permission"
   without saying how to ask: `docs/ai-terms-check-30nov2026.md` lines 100-110. The draft therefore asks how to get formal
   written permission if the answer is yes.
4. Every reply is the app's own fixed text filled by Kotlin code, and the permission gate is in Kotlin, not the model: skill map
   section 2 point 6 (AG:24-28, AB:706); plan K8. This is why the draft can say truthfully "it never writes the answer".
5. Labels: rules (relabel check, rules 1-5 read and approved by the owner, D34) and human checks; an Apache-2.0 open-weight model
   may only PROPOSE, a person confirms (plan K4, ASSUMPTION that this fits D25 a; the draft states it openly so Anthropic can
   object). The bank's own labels were written by Claude, so every group's rows need the relabel run first (S2;
   `docs/claude-input-rows-30nov2026.md` section 1).
6. Group T looks most like an assistant: plan R4 (ASSUMPTION, Claude's reading, not legal advice); `docs/label-basis-T.md`
   section 0 recommends rule-only.

## 4. Outcome per group, and the fallback if the answer is no or unclear

The answer is read separately for each of P, S, K, I, T (and the front door). The rule:

| Answer for the group | S1 for that group | What the group may use |
|---|---|---|
| Yes, from a person or in writing | green | Claude-written INPUT examples under D25 (a)-(e), unchanged; recorded as a new decision |
| Yes, from the AI agent only (like 30 Nov) | green only with the owner's accept-risk line (below), the same footing D25(d) gave group M | as above |
| **No** | **stays red; accept-risk is NOT offered** (using Claude text against an explicit no would break the terms, not just risk them) | rules-only (C0) **or** human-written examples only |
| Unclear, or no answer within 14 days of sending (ASSUMPTION: a proposed wait, the owner may change it) | red until the owner signs one of the three lines below | accept-risk (D25 d), rules-only (C0), or human-written only |

"Human-written examples only" means: sentences by the owner, a second person or shopkeepers; NO `claude-input` row, and that
includes K2 template rows (`scripts/hudhud_k2_generate.py` was written by Claude, so its rows are tagged `claude-input`,
rights row RS-36) and every `pair` row (D42 c). Sources not under Anthropic's terms (RS-37 Qwen, RS-38 DeepSeek, RS-39 Gemini,
open datasets) follow their own rights rows and are not decided here.

### The three per-group lines (the owner signs ONE per group; Claude fills nothing in)

- **Accept-risk (D25 d wording), only when the answer was unclear, missing, or an AI agent's yes:**
  "I, the owner, accept the risk for group ___: Claude-written sentences are used as INPUT examples only, under D25
  conditions (a)-(e). Anthropic's answer for this group was ___ (unclear / no reply by ___ / AI agent's yes). Formal written
  authorization is not held. This rests on Claude's reading of the published policy, not legal advice, and stops at once if
  Anthropic's answer or terms change. Date ___ Signature ___"
- **Rules-only (C0):** "Group ___ stays rules-only (C0): no learnt sense for it; C0 keeps answering it. Date ___ Signature ___"
- **Human-written only:** "Group ___ is trained on human-written examples only: no `claude-input` row (K2 and pair rows
  included). Date ___ Signature ___"

### Claude's recommendation (decisive; Claude is not a lawyer)

- Send the message (O6) now; it costs nothing and is the only route to a person's answer.
- **T: rules-only (C0) whatever the answer.** It is the most assistant-like group, it holds no data, and C0 already answers it;
  its rows may still serve the front door as coarse "small talk" negatives, which is the front door's own answer.
- **P, S, K, I:** if yes, use under D25. If unclear or no reply in 14 days, the accept-risk line is reasonable: they are the same
  shape as group M (a fixed-meaning classifier whose replies are the app's own code). If **no**, human-written only for P (class A,
  the person guard needs varied real phrasing anyway) and rules-only for S, K, I until human sentences exist.

## 5. Answer record (filled when the answer comes)

| Group | Answer (yes / no / unclear / none) | From (person / AI agent / written) | Date | Line signed (accept-risk / C0 / human-only / none needed) | Decision id |
|---|---|---|---|---|---|
| M two totals | | | | | |
| P | | | | | |
| S | | | | | |
| K | | | | | |
| I | | | | | |
| T | | | | | |
| front door | | | | | |

## 6. Changes / Unchanged

- **Changes (only after the owner acts):** S1 per group becomes green or stays red as section 4 says; the rights register gets one
  row per group (proposed in `/home/claude/work/ws10-rights-rows.tsv`, not applied; status `planned`, `licence_checked` = verify).
- **Unchanged:** part A (D41); D25 conditions (a)-(e) and its scope for group M; D40 hard zeros; G0 still unsigned and no training
  or data generation before it (plan K1); the sealed exams (D24, D32, D39, D43); C5 closed to Claude text; the rule that outside
  text names no app, assistant or person (plan section 6 check 6).
- **Not changed even after a yes:** nothing is trained or generated by this CR. Claude-written rows for P, S, K, I are produced
  only after G0 and on a separate instruction (plan section 2, "after G0" column).

## 7. Impact

- `docs/decision-log.md` and `docs/decisions-*.md`: one new decision row per answer or signed line (the next free id after D43 on
  2 Dec 2026, unless another row took it first); `python3 scripts/hudhud_manifest.py --check` fails if a decision is in one
  file and not the other.
- `docs/hudhud-rights-register.tsv`: the proposed rows, added by WS0 (the integrator) when data for a group starts, not before.
- `docs/evidence-anthropic-fin-chat-30nov2026.md`: stays as is; the new answer gets its own evidence file (no email address).
- `docs/skill-map-all-meanings-01dec2026.md` section 2 point 1 and plan R3: updated by WS0 to point at section 5 here.

## 8. Re-run

`python3 scripts/hudhud_manifest.py --check` after any register row or decision row is added; before any training run, the
count of `claude-input` rows per group and bucket in the gate report must be 0 for every group whose S1 is red
(`docs/claude-input-rows-30nov2026.md` section 2, last point).

## 9. Risk

- **Main risk (part B):** the same split as D25: the Usage Policy sentence has no exception wording, the Support article and an
  AI agent allow non-competing classifiers, and no formal written authorization exists. A wider scope (67 meanings, small
  talk included) moves further from "a money classifier" and closer to what looks like an assistant. Consequences could range
  from nothing to an account action; this is a policy and trust risk, not legal advice; a qualified professional should confirm
  before large-scale or commercial reliance.
- **Sending risk:** low. The message holds no names, no data and no file; the worst case is a "no", which leaves C0 and human
  data routes exactly as today.
- **Mix-up risk:** a `claude-input` row of a red group reaching a pool. Mitigated by the per-group count in section 8 and the
  tagging rules (D25 e).
- **Benefit forgone if all answers are no:** P, S, K, I learn only from human-written sentences, which is slower (plan R6); nothing
  breaks.

## 10. Who decides

The owner alone: he sends the message (Claude does not), and only he may accept the policy risk (D25 d; brief line 509 as quoted
in `docs/change-requests-30nov2026.md` line 123). Claude's recommendation: section 4.

## 11. Reversible

Yes, per group. A group put on accept-risk can be moved to C0 or human-only at any time; its `claude-input` rows are removed by
their tag (D25 e). A model already trained on them would have to be retrained without them, which is why the tags are required.

## 12. Approval line

"I, the owner, have sent the scope message of `docs/archive/scope-request-all-meanings-draft.md` on ___ (date). For each group I will
record Anthropic's answer in section 5 and sign one line of section 4 where it is needed. Date ___ Signature ___"
