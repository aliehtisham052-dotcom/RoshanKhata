# Pilot scope: which meanings count as "money direction" and "payment intent" (DECIDED as option A, D27, 1 Dec 2026; written as a proposal)

Status: DECIDED as option A (D27, docs/decisions-01dec2026.md, 1 Dec 2026, under the owner's delegation). Was: PROPOSAL for the owner's G0 decision. Nothing here trains anything. It closes the open item "list of payment-intent
meanings" (training-data plan, scope note after D25). Facts below were counted from the repo on 1 Dec 2026.

## 1. Why this list is needed

- Brief C item 1: the pilot is Roman Urdu + English, "paise ka rukh aur payment intent".
- D25 + the Anthropic Fin chat were about a money classifier only. So the pilot student may use Claude-input rows only for the
  meanings listed here. The other bank meanings stay in C0 (the current engine) unless the wider scope is put to Anthropic.
- The brief never defines "payment intent". The label map (docs/hudhud-label-map.tsv) has no meaning of that name. So this
  document proposes a definition; it does not claim one exists.

## 2. Proposed definition

- Money direction (4 meanings, fixed by the brief and the label map):
  `entry_gave` (shop handed money, a fact), `entry_got` (shop received money, a fact), `to_get` (the READ question "what will
  the shop get", i.e. "how much do customers owe me in total", "kitna lena hai?"), `to_give` (the READ question "what will the
  shop give", "kitna dena hai?").
  Note of 1 Dec 2026 (D36a, decisions-01dec2026.md; clarification only, no change of option A): `to_get` and `to_give` are
  QUESTIONS in the bank (e.g. bank.tsv lines 157-163 [V]), so in the pilot they carry transaction_status QUESTION. A STATEMENT of an
  owing ("{N} se 500 lene hain", "{N} ko 500 dene hain") is NOT `to_get`/`to_give`: its meaning is KOI NAHI (no draft entry
  opens) and its transaction_status is FUTURE.
  Bank rows (all 9 languages): 207, 207, 205, 206. The earlier measured Roman Urdu + English money-direction total is 182.
- Payment intent (proposal): the question "is this sentence a payment that happened, a promise, a refusal, a condition or an
  ask?". The label schema already holds this as the field `transaction_status`
  (DONE / FUTURE / NEGATED / CONDITIONAL / QUESTION / UNSTATED, docs/label-schema-30nov2026.md line 22). Only DONE may open a
  draft entry. So "payment intent" = the `transaction_status` dimension on top of money direction, NOT new bank meanings.
- Payment-related READ meanings (candidates, owner to accept or drop; these answer questions about payments, they never
  open a draft): `not_paid` (207), `party_last_payment` (206), `party_when_pays` (207), `likely_payers` (206), `collected` (207).

## 3. Two options for the owner

| Option | Pilot meanings | Effect |
|---|---|---|
| A (smaller, nearer to Fin's wording) | the 4 money-direction meanings + `transaction_status` | Tightest fit to "money classifier". Fewest rows. |
| B (wider) | A + the 5 payment READ meanings above | Better coverage of how people ask about payments. Wider than Fin's wording, so it carries the same residual risk as D25 (no formal written authorization). |

Claude's recommendation: **A** for the first pilot, and add the 5 read meanings only after G0 is signed and only if Test A
shows they are needed. Reason: it keeps the use inside the scope that was actually asked of Anthropic Support, and the
payment READ meanings are already handled by C0 rules.

## 4. What this does NOT change

- Labels stay human or rule-made (brief C item 2). The bank's labels were written by Claude, so the relabel check (rule or
  human) on these rows is still required before any use (training-data plan, "Update after D25"). Status 1 Dec 2026: the check is built (`scripts/hudhud_bank_relabel_check.py`) and its rules 1-5 were read and approved by the owner (D34); rule 6 is open and not a condition.
- Sealed Test A and reserve R never contain Claude-written sentences (D25 condition c).
- Kotlin guards still decide the money entities; the owner presses Save.

## 5. Decision (was: needed)

Decided 1 Dec 2026: option A is the pilot meaning list (D27, `docs/decisions-01dec2026.md`; the five payment READ meanings stay in C0 and join only after Test A shows a need and the wider scope has been put to Anthropic). Until the label check and the other G0 items are done, the pilot still trains nothing from the bank.
