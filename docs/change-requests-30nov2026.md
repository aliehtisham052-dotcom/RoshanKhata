# Change requests CR-A and CR-B (30 Nov 2026)

**Status 1 Dec 2026, 06:57: CR-A APPLIED as D26 (docs/decisions-01dec2026.md) by Claude under the owner's delegation of that morning; the brief's sentence is corrected by that row. The DRAFT remarks below are history.**

**Status 30 Nov 2026, 23:59: CR-B APPROVED by the owner (recorded as D25 in docs/decisions-30nov2026.md and docs/decision-log.md). CR-A is still a DRAFT, needs the owner's yes. Where the text below says D25 for CR-A and D26 for CR-B, read: CR-B is D25; CR-A will take D26.**

Status of this file: both requests below are DRAFTS. Nothing in the brief, the code, the decision log or any other file has been
changed. Each takes effect only after the owner's explicit yes, recorded as a new decision.

Format and numbering: copied from CR-D18-1 (`docs/test-a-quota-and-evaluator-30nov2026.md` section C: Changes, Why, Impact,
Re-run, Approval line) and the decision files (`docs/decisions-30nov2026.md`, `docs/decision-log.md`). Used so far: change request
CR-D18-1 only; decisions D1-D24. If the owner says yes, the first free decision ids are D25 (for CR-A) and D26 (for CR-B); each
needs one row in `docs/decisions-30nov2026.md` and one in `docs/decision-log.md` (`python3 scripts/hudhud_manifest.py --check`
fails on a decision in one and not the other). "CR-A" and "CR-B" are working names; in the existing pattern they would become
CR-D25-1 and CR-D26-1 once the decisions exist.

Source tags: "brief" = `Kickoff_Brief_Chatbot_Training_30Nov2026.md`, which lives OUTSIDE the repository (owner's upload,
`/mnt/user-data/uploads/6e1623ed-...`); line numbers below are that file's lines as read on 30 Nov 2026. "Read" = read on that
date. "Measured" = run by this session, read-only, output in /tmp.

Naming trap to avoid (found while reading): the brief uses "C" for two different things. "C10" in this file is item 10 of
Section C (decided points, brief line 55). The generative reserve is "C5" of the student LADDER (item 3 of Section C, and brief
line 228). The sealed exam is item 5 of Section C, which other docs call "plan C5" (test-a doc lines 87 and 118). In this file the
reserve is always written "ladder rung C5 (generative reserve)" and the exam "Section C item 5 (sealed Test A)".

---

## CR-A. Leak-check wording: "char 5-gram" becomes "char 3-gram" (DRAFT, needs the owner's yes, nothing applied)

### Current text (exact, brief line 349, last sentence of the "Hifazat (custody)" paragraph in section 7)

> Leak rokne ke liye family-level split ke saath char 5-gram Jaccard filter.

Same idea also appears once as a record of a reviewer's advice (brief line 157, table row "6. DeepSeek chats 1 aur 2.", column
"what was accepted"): "...char 5-gram leakage filter; ...". That row records what a reviewer suggested; it is history, not a
rule, and this request does not touch it. Section C of the brief (decided points) does not mention n-gram size for the leak check.

What the code does (read): `scripts/hudhud_sets.py` line 45 (docstring: "by character 3-grams (Jaccard of the folded sentence's
3-grams, padded with a space, >= NEAR_JACCARD = 0.80)"); line 405 `NEAR_JACCARD = 0.80`; lines 437-439 `_grams(k)` builds
3-character windows of the sentence padded with one space each side; lines 463-499 `near_duplicates()` compares only sentences
of two different families; line 510 prints "Jaccard of 3-grams". `docs/hudhud-training-cycle.md` lines 44-45 already says "Jaccard >= 0.80 with
names, goods and numbers masked" (`hudhud_sets.near_key`), consistent with the code. `docs/archive/training-data-plan-p1-30nov2026.md`
line 19 and lines 120-123 and 219-220 already record the mismatch and say to correct the brief by a change request.

### Proposed text (replaces that one sentence, brief line 349)

> Leak rokne ke liye family-level split ke saath char 3-gram Jaccard filter (>= 0.80, naam, cheez aur raqam mask karke; code:
> scripts/hudhud_sets.py, NEAR_JACCARD).

English meaning: the leak filter between families is character 3-grams, Jaccard at least 0.80, names, goods and numbers masked,
exactly as the code does today. No code changes. The threshold stays 0.80.

### Evidence

1. The mismatch itself: brief line 349 says 5-gram; code lines 45, 405, 437-439 say 3-gram (read, above).
2. Measured by this session (read-only; script `/tmp/leakcheck/measure.py`, which loads `scripts/hudhud_sets.py` without writing
   anywhere in the repository, builds the 18,026 records with the repository's own `records()`, runs the repository's own
   `near_duplicates()` once as shipped (3-gram) and once with only `_grams` swapped for a 5-character window, both at Jaccard >= 0.80,
   names/goods/numbers masked, pairs between different families only):

   | Pairs flagged | 3-gram (code) | 5-gram (brief wording) |
   |---|---|---|
   | all families | 744 | 514 |
   | train x heldout | 94 | 31 |
   | train x owner | 53 | 38 |
   | train x review | 520 | 392 |
   | heldout x review | 37 | 24 |
   | owner x review | 39 | 28 |
   | heldout x owner | 1 | 1 |

   Records: train 13,374; heldout 1,170; owner 1,200; review 2,282 (total 18,026). Pairs found by 5-gram but not by 3-gram: 0.
   Extra pairs found only by 3-gram: 230. These numbers reproduce exactly the figures in `docs/archive/training-data-plan-p1-30nov2026.md`
   lines 121-123 (744 vs 514; train x heldout 94 vs 31; 0 missed; 230 extra). Reproduced, not merely copied.
3. Limits of that measurement (stated plainly): (a) the sealed set is not in the repository (D12), so no sealed sentence was
   compared; the result is for the four repository families only. (b) "0 missed" is what was observed on today's sets, not a
   mathematical guarantee that a 3-gram score is never lower than a 5-gram score for some future pair. (c) Whether the 230 extra
   pairs are real leaks or harmless near-matches was not hand-checked here; a stricter filter costs some false alarms, which only
   means a few more sentences are held out of training, never a leak let through.
4. Why stricter is the safe direction: this rule guards the sealed exam and the dev sets against training sentences that are
   copies with small spelling changes (Roman Urdu spells one word many ways), and 3-grams are less sensitive to a one-letter
   spelling change than 5-grams.

### Changes / Unchanged
- **Changes:** one sentence of the brief (line 349) now names the filter that actually runs.
- **Unchanged:** the code, the 0.80 threshold, the masking, the family-level split, the exam custody rules, every gate, D12, D24.

### Impact
- Brief line 349 (outside the repository): owner replaces the sentence, or Claude does it in the owner's copy after the yes.
- `docs/archive/training-data-plan-p1-30nov2026.md` lines 19, 120-123 and 219-220: the "plan text says 5-grams" remarks become history
  (add "corrected by D25"); no other file in the repository states 5-grams (searched `*.md`, `*.tsv`, `*.py`, `*.kt`).
- New decision row D25 in `docs/decisions-30nov2026.md` and `docs/decision-log.md`.

### Re-run
`python3 scripts/hudhud_manifest.py --check` (after the two decision rows); `python3 scripts/hudhud_sets.py --report` to confirm the
shipped code still prints the 3-gram header (expect the same pair counts as above); nothing else.

### Risk
Low. The only way this goes wrong is if the owner later wants the weaker 5-gram rule: then a 5-gram filter would let through
about 230 pairs that today's rule holds back (on today's sets), and the code would have to change, which is a separate request.
Wording-only; no behaviour changes.

### Who decides
The owner (the brief is his decided-points document: "gate fail hone tak nahi badalte", Section C heading, brief line 44).
Claude's recommendation: yes, keep 3-gram 0.80 and fix the wording.

### Reversible
Yes. It is one sentence; the old sentence is quoted above and can be restored, and the code was never touched.

### Approval line
"I, the owner, approve CR-A (leak filter is char 3-gram Jaccard >= 0.80, brief line 349 corrected). Date ___ Signature ___"

---

## CR-B. Clause C10: Claude-written sentences allowed as INPUT examples only (DRAFT, needs the owner's yes, nothing applied)

### Current text (exact, brief line 55, Section C item 10)

> 10. **AI-terms ka flag:** Anthropic ki Commercial aur Consumer Terms "competing AI models train karne" par pabandi lagati hain. Isliye training data pehle insaani (owner, doosra insaan, dukaandaar ki awaaz) aur rule-based templates; AI se jumle sirf us AI se jis ke terms saaf ijazat dein ya PC par chalne wala Apache 2.0 model; Claude ke likhe training jumle tab tak nahi jab tak saaf jawab na mile. Doosri AI services ke terms abhi verify nahi hue (P0 task 9).

English meaning: Anthropic's terms bar training competing AI models; so training data is first human and rule-based; AI
sentences only from an AI whose terms clearly allow it, or an Apache 2.0 model on the PC; Claude-written training sentences are
NOT used until a clear answer comes. The other AI services' terms were not yet verified. (The brief's own section 7 text, line
509, adds that the owner may instead accept the risk himself: "...ya khud ye risk na len".)

How the repository applies it (read): `docs/archive/training-data-plan-p1-30nov2026.md` line 96 (table row "Rejected": "Claude-written new
sentences (brief C10)"), lines 101-102 (old bank RS-02 kept out of the student pool), lines 211-215 and 221-222 (decisions 1 and
2 taken by Claude under delegation: "Claude-written text stays out until written authorization exists"); `docs/g0-gate-report-30nov2026.md`
lines 91 and 97; `docs/ai-terms-check-30nov2026.md` lines 80-88 (consequences, written before the Support evidence).

### Proposed text (replaces the sentence "Claude ke likhe training jumle tab tak nahi jab tak saaf jawab na mile." only)

> Claude ke likhe jumle sirf INPUT misaal (training example) ke taur par allowed hain, un shartein ke saath: (a) label Claude ka
> faisla kabhi target nahi hota: label rule, owner ya insaan se aata hai (teacher e5 sirf embedding/soft score deta hai, label
> nahi, Section C item 2); (b) ladder rung C5 (generative reserve) aur koi bhi text likhne wala model Claude ke likhe jumlon par kabhi train nahi hota;
> (c) sealed Test A (Section C item 5) ka koi jumla Claude ya kisi training AI ne kabhi nahi likha; (d) Anthropic ki likhi hui
> (formal written) ijazat abhi nahi hai, isliye ye Support article aur Support chat ki padhat par mabni hai (Claude ki raaye, qanooni
> mashwara nahi) aur owner ki zimmedari par; (e) har Claude-likha jumla rights register mein RS-02 jaisi row ke saath, aur
> jawab badalne par foran band.

English meaning of what would change: Claude-written sentences may be used as input examples for the classifiers named in the brief (rung
C1 student, C1b tagger, C2 static embedding, C3/C4 e5 variants) under five conditions:
(a) the label never comes from Claude's own judgement as a training target (rules, owner or human give it; e5 only gives
embeddings or soft scores, because Section C item 2 says the teacher "labels insaani"); (b) never for the generative
reserve (ladder rung C5) or any model that writes text; (c) no sealed Test A sentence is ever written by Claude or by any AI that
writes training data (unchanged); (d) written authorization is still NOT held and the permission rests on the Support article and a
chat agent's reading, at the owner's own responsibility; (e) every such sentence is traceable in the rights register and the use
stops at once if Anthropic's answer or terms change.

Only the one sentence changes. The first half of C10 (human and rule-based data first; other AI only if its terms allow, or an
Apache 2.0 model on the PC; other services' terms unverified until P0 task 9) is kept word for word.

### What stays blocked after the change (nothing here is relaxed)
1. The sealed exam (Test A, Section C item 5, D24): never written by Claude and never by any AI that writes training data;
   never uploaded to any AI; outside the repository (D12). The 150 AI-written exam sentences come from another, non-Claude AI.
2. Ladder rung C5, the small generative reserve: never trained on Claude-written text (that is open-ended text generation, which the
   Support article lists as prohibited). Also applies to any model that generates text.
3. Claude's judgement as a label or target at scale (the article's "using Outputs as training targets for models", which is undefined).
4. Distillation or paraphrase-farming of Claude outputs to imitate Claude; any general assistant or text generator.
5. Third parties: nobody else may be given Claude-written sentences to train with.
6. Anything bigger than a non-generative classifier: the Fin reply itself says moving to text generation or a general assistant
   would be prohibited.
7. Claude-written text inside the sealed-exam firewall: the Test A situation cards chosen by Claude stay out of training (plan
   `docs/archive/training-data-plan-p1-30nov2026.md` lines 104-110 unchanged), and an AI's paraphrase of Claude-written situation lines
   stays an owner question (line 110 and 221-222), not settled here.

### Evidence
1. Current clause and its basis: brief line 55; terms read on official pages 30 Nov 2026, 23:40: `docs/ai-terms-check-30nov2026.md`
   line 76 (Usage Policy, effective 12 Nov 2026: "Use outputs to train an AI model (e.g., 'model scraping' or 'model distillation')
   without prior authorization from Anthropic"; no exception wording), line 77 (Consumer Terms Section 3 item 2, 8 Oct 2025).
2. New evidence 1: Anthropic Support chat with the AI agent "Fin", conversation 215477091632376: `docs/ai-terms-check-30nov2026.md`
   lines 94-99. Summary: narrow non-generative classifier looks permitted; written authorization "shouldn't be needed"; no need
   to delete existing data; text generation or a general assistant would be prohibited; Fin cannot issue formal written
   authorizations. WEIGHT: an AI agent's reading of the published policy, not an authorization.
3. New evidence 2: official Support Center article "Can I use my Outputs to train an AI model?" (support.claude.com, article
   12326764, page dated 16 Mar 2026, fetched 30 Nov 2026): `docs/ai-terms-check-30nov2026.md` lines 100-110. Permitted: training
   "models that don't compete with Anthropic's own models" (examples: specialized classifiers, sentiment analysis, content
   categorization, summarization, semantic search, anomaly detection). Prohibited: competing models, open-ended text generation, "using Outputs
   as training targets for models". It says customers may not train models "without our written permission" and does not say how to
   ask; it says "customers", not Claude.ai or Max by name.
4. The Session's own reading and residual doubts: `docs/ai-terms-check-30nov2026.md` lines 112-119: (1) the Usage Policy has no exception wording
   and only the Support article carries the classifier examples; (2) "training targets" is undefined, safest reading is "Claude-written
   sentences are INPUT examples, labels from rules, teacher or owner"; (3) ladder rung C5 must never be trained on Claude Outputs. Line 119:
   RS-02 becomes "permitted per Support article, residual doubt 1-2"; the six plan decisions stay for now and "relaxing them is the
   owner's call". This CR is that relaxation, put to the owner.
5. Not verified by this session: I did not re-open the Support article or the Usage Policy for this draft; the quotes above are
   the ones already recorded in `docs/ai-terms-check-30nov2026.md`, which says they were fetched on 30 Nov 2026. The Fin chat
   transcript is not in the repository, only its summary.
6. Label wording check (reason for condition (a)): brief Section C item 2 says the teacher e5 "paraphrase ya labels nahi banata.
   Labels insaani." A request that says "labels from the teacher" would contradict it; condition (a) is therefore worded as human or rule
   labels, with e5 as embedding or soft-score teacher only.

### Changes / Unchanged
- **Changes:** one sentence of brief line 55 (C10); the repository's "Rejected: Claude-written new sentences" stance becomes
  "allowed as input examples under conditions (a)-(e)"; the owner may then choose to bring the RS-02 bank (or new Claude-written
  rule-checked sentences) into the student's pool.
- **Unchanged:** all of section "What stays blocked" above; D12, D24, the sealed firewall; the rule that other AI services'
  terms are checked before use (P0 task 9); `sense.bin` and the shipped engine; the owner's custody of the exam.
- **Not changed by this CR even if approved:** nothing is trained or generated by approving it. Claude-written training
  sentences are still produced only on a later, separate instruction.

### Impact
- Brief line 55 (outside the repository).
- `docs/archive/training-data-plan-p1-30nov2026.md`: line 96 (Rejected row), lines 101-102 (RS-02 pool recommendation), lines 211-215
  (decisions 1 and 2), line 221-222 (open question) become "relaxed by D26, conditions (a)-(e)"; the pool's bucket shares
  (sections K1-K7) would then have a possible new Claude row, to be designed separately.
- `docs/ai-terms-check-30nov2026.md` last sections: add one line "relaxed by D26"; `docs/g0-gate-report-30nov2026.md` lines
  91 and 97 (open owner decision 1 gets an answer); `docs/hudhud-rights-register.tsv` row RS-02 (verdict RESTRICTED would be
  updated to say what is now allowed and under which conditions, by the owner's word).
- New decision row D26 in `docs/decisions-30nov2026.md` and `docs/decision-log.md`.
- Privacy and rights: Claude-written sentences contain invented names and numbers only; the rule from the AI-terms file (prompt
  describes the product only as "an AI chatbot inside a business ledger app") is unchanged.

### Re-run
`python3 scripts/hudhud_manifest.py --check` (decision rows, rights register); the leak gate against heldout, owner, review and
sealed sets with the near-duplicate rule of CR-A for any pool row added (`hudhud_cycle.py gate`, run by the owner on his PC);
a count of Claude-written rows per bucket in the data manifest before any training run, and a final check that no sealed
sentence or ladder-rung C5 training file contains a Claude-written row.

### Risk
- Main risk: Anthropic's own words are split. The Usage Policy sentence has no exception; the Support article and a chat agent
  say non-competing specialized classifiers are allowed; no formal written authorization exists. If Anthropic's view differs,
  consequences could range from nothing to an account action; this is a policy and trust risk, not a technical one, and is
  not legal advice. A qualified legal professional should confirm before any large-scale or commercial reliance.
- "Training targets" is undefined. The conditions reduce but do not remove this doubt.
- Mix-up risk: Claude-written text leaking into the sealed exam or into ladder rung C5; mitigated by the firewall rules above.
- Mitigation available at no cost: ask Anthropic Support again for a human or written confirmation (the article gives no
  address; the earlier note says no form was found). Not done by this draft; any such action needs the owner's yes.
- Benefit forgone if refused: nothing breaks; C0 and the human, rule-based and open-weight data routes continue as today.

### Who decides
The owner alone (the brief's decided points change only by him; the policy risk is his to take, as brief line 509 already says:
"...ya khud ye risk na len"). Claude's recommendation: yes, only as written (input examples only; conditions (a)-(e); written
authorization still sought), and keep the sealed exam and ladder rung C5 closed. Claude is not a lawyer and cannot give a ruling;
a qualified professional should confirm for large-scale use.

### Reversible
Yes. The brief sentence can be restored and Claude-written rows can be removed from the pool by their rights-register tag.
Qualification: any model already trained on Claude-written rows would have to be retrained without them if the owner later
reverts, which is why condition (e) requires every such row to be tagged.

### Approval line
"I, the owner, approve CR-B (C10: Claude-written sentences as INPUT examples only, conditions (a)-(e); sealed exam and ladder rung C5 stay closed; written
authorization not held). Date ___ Signature ___"
