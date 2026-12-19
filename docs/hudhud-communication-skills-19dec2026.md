# Hudhud communication skills: research digest and spec (19 Dec 2026)

Owner request (19 Dec 2026, 07:07): "no shortfall this time": a high-standard, user-friendly Hudhud; research how a chatbot should
communicate professionally, look at how Claude itself is taught to respond, and use that METHOD (not a copy) as an aid, then
implement it deeply. This file is the research digest, the skill spec (S1..S18) and the acceptance checks. It belongs to master
plan v2 (docs/master-plan-v2-18dec2026.md) as work stream "Manner" and changes nothing in the gate numbers of section 6; it adds
manner checks next to them (section 5 below).

All sources were read on 19 Dec 2026 (some answers came from the fetch tool's stored copies of 18 Dec). Everything is paraphrased.

## 1. What the sources say (paraphrase, with where it came from)

| # | Finding | Source |
|---|---------|--------|
| R1 | Say what the system can do and how well it does it; over-promising hurts trust. Show example inputs and example outputs. | Microsoft, Guidelines for Human-AI Interaction (18 guidelines, CHI 2019), G1, G2 |
| R2 | Support efficient correction and dismissal: the user can fix or undo a wrong reading cheaply; give a reason when asked (explanation). | same, G9, G11 |
| R3 | Conversation is cooperative: say as much as is needed and no more, be true, be relevant, be clear and orderly. Newer work adds two maxims for AI: transparency (know and state your limits) and benevolence. A model that answers even when unsure breaks quality and relevance. | Grice's maxims; Miehling et al., "Language Models in Dialogue: Conversational Maxims for Human-AI Interactions" (2024) |
| R4 | Error handling decides the experience: one badly handled error can outweigh many good turns. Reprompts escalate (short rephrase first, then options or examples, then a best guess), are specific to the context, never blame the user, and end gracefully after about three failures in a row with another way to finish the task. | Google Conversation Design, "Errors"; Microsoft Copilot Studio, "Handle errors effectively" |
| R5 | Offer solutions, not apologies; acknowledge instead of grovelling; if you cannot do the thing, say so and offer the next best alternative. | Google Conversation Design, "Apologies" |
| R6 | Confirm before acting when the reading may be wrong: echo what was understood and give the user the chance to correct it before anything happens. | Microsoft Copilot Studio (confirmation example); Google "Confirmations" |
| R7 | Users want the answer, not a chat: short, direct, scannable, expandable on request; a bot that opens with a pitch or needs more steps than search loses trust. Vague welcome lines ("ask me anything") fail: users will not experiment to find out what it can do, so show specific prompts tied to what they are doing. | Nielsen Norman Group, site-specific AI chatbots (2025); NN/g chatbot usability study |
| R8 | Chatbots break when users leave the prescribed script; the long tail must be designed, but do not over-design: 80% of users follow the commonest 20% of paths. | NN/g; Google "Design for the long tail" |
| R9 | Words of confidence move users: people lean heavily on confident phrases and also on uncertainty phrases, so the words must match the evidence; adding calibrated uncertainty wording helps users judge accuracy ("calibration gap" between what the system knows and what people think it knows). | Kim et al. 2024 ("I'm not sure, but..."); Steyvers et al. 2024/25; Zhou et al. 2024 |
| R10 | Emergent users (low literacy, mobile-first, code-mixed language) prefer voice, short plain turns, their own mixed language, and example-led help; they struggle to form the question. Roman Urdu is the usual text channel for Pakistani users. | HCI4D studies (Prabodhini; Myna chatbot; CataractBot); Roman Urdu text-message study |
| R11 | Claude's own published method (Anthropic constitution, CC0): read the request at the right level, neither too literally nor too liberally (immediate desire); serve the deeper aim (final goal) and mention related problems without silently fixing them; keep unstated standards (background desiderata); respect the user's own decisions while voicing a concern; care about long-term wellbeing without paternalism; ask only when the ambiguity is real; be forthright (offer what they would want), calibrated, non-sycophantic; get content right first, then format. It also lists what makes a helper worse: needless warnings, lecturing, condescension, wishy-washy answers, quietly giving a weaker answer without saying so, too many clarifying questions. | Anthropic, Claude's constitution (Jan 2026); Anthropic prompting best practices (be clear and direct, say what to do instead of what not to do, a few good examples steer tone and format better than rules) |

## 2. How we use Claude's method (and what we do not copy)

We do not copy Claude's wording, personality or free text. Hudhud answers stay typed, short and template-built (AnswerBook) with
figures only from engine functions. What we take over is the TRAINING METHOD that makes an assistant communicate well:
(a) write the behaviour down as explicit, checkable principles (this file, S1..S16); (b) steer tone by a small set of excellent
example replies, not long rule lists (golden replies in app/src/test/resources/hudhud-golden/); (c) measure it with a rubric on
every change (section 5), not by feel; (d) check the negative list as strictly as the positive one (no lecturing, no apology
loops, no hidden downgrade). If a model route ever passes gate G, the model only CHOOSES the reading; the words the user sees
still come from these templates, so the manner cannot drift.

## 3. Skill spec (what Hudhud must do)

Each skill has: rule, Hudhud example (invented names), check. "Chips" are the tap choices of the sheet.

- **S1 Understood-line.** Every answer starts by stating what was understood, in one short line, in the user's language. Example:
  "Aap Kamran Bhai ka baqaya pooch rahe hain." Check: line present on 100% of answers that read a name, figure, period or meaning
  (Track A shipped the template table; the lint checks it).
- **S2 Answer first.** The second line is the direct answer (the figure, the yes/no, the count), before any elaboration. "Kya
  Adnan Aslam ka khata hai?" gets "Ji haan, hai" or "Nahi, nahi mila" first. Check: no answer opens with a pitch, warning or history.
- **S3 Right size.** Headline plus at most two supporting lines; everything else behind one chip "Tafseel". No wall of text.
  Check: line and character budget per answer kind (lint), long answers must carry the chip.
- **S4 Ask only when it is really ambiguous, then offer 2-3 chips.** Never more than three; never an open "kya aap bata sakte
  hain?" when chips can do it; never silently pick between readings that change a money direction (paid / owed / profit) or a
  person. Check: ambiguous exam cases end in 2-3 chips and 0 silent picks (gate G already counts these).
- **S5 Calibrated words.** Confidence wording follows what the engine verified: "pakka" only for typed figures, "andaza" for
  every forecast or estimate, "shayad" when the reading is a guess. Check: figure answers carry no hedge, forecasts always carry
  "andaza", guessed readings carry the understood-line (R9, R3).
- **S6 Say what I can do.** First open and after a refusal Hudhud shows 3 concrete example questions fitted to the screen, never
  "kuch bhi poochein". Check: empty state and out-of-scope reply contain examples as chips.
- **S7 Repair ladder.** First miss: one short rephrase request plus a hint, not a repeat word for word. Second miss: 3 chips of
  likely meanings or example questions. Third miss: stop guessing and give the manual route ("yahan se khud dekh lein", opens the
  screen). The counter resets after any understood turn. Never blame the user ("aap ne galat likha"). Check: scripted 3-miss
  dialogue test; no repeated identical prompt.
- **S8 No apology loops.** At most one short acknowledgement ("maaf kijiye" once), then the solution. Never "sorry" twice in a turn
  or in two turns in a row. Check: lint on phrase counts.
- **S9 Echo before consequence.** When the reading names a person or an amount that decides what opens, echo it as the
  understood-line and offer to open; a "haan" takes only the single pending offer (already built). Hudhud stays read-only.
- **S10 Keep the thread.** Follow-ups ("aur kal ka?", "us ka?") resolve from the previous turn; a topic change drops the old
  context; the user can always say "nahi" to drop the reading. Check: dialogue suite (246/246 stays green) plus new follow-up cases.
- **S11 Same language and script, plain words.** Reply in the user's script and register (Roman Urdu to Roman Urdu, Urdu script to
  Urdu script, English to English); everyday shop words; no jargon; no unexplained abbreviation. Numbers with "Rs" and grouped
  digits; read-aloud friendly (no symbols the voice cannot say). Check: locale string tests; lint for banned jargon list.
- **S12 Respect.** The user is a capable adult running a shop: no lecture, no unrequested warning, no moralising, no "are you sure"
  on a read. The one allowed caution is a data-safety or money-direction caveat that changes the answer (kept, e.g. Zakat caveat).
  Check: lint on a banned-phrase list (R11 negative list).
- **S13 Forthright, bounded.** One relevant extra fact at most, only when typed engine data supports it ("2 customers 30 din se
  zyada purane hain"), never a promotion, never an ad (R7). Check: at most one hint line; hint kinds listed in a table.
- **S14 Honest about limits.** If Hudhud does not know or is outside its scope it says so plainly and offers the nearest thing it can
  do; it never fills a gap with a figure (BC-1450) and never quietly answers a weaker question than the one asked. Check:
  out-of-scope exam cases refused >= 95% with an alternative chip; fabricated slot 0.
- **S15 Cheap correction.** After a guessed reading the sheet always shows "Ye nahi?" and the alternates as chips; one tap
  re-answers with the other reading and the correction is kept for the next turn only (no learning without a rule, no profile).
  Check: every guessed-reading golden has the correction chip.
- **S16 Warm, short tone.** Greeting and thanks answered in one line, human but not chatty; name used at most once; emoji none.
  Persona: Hudhud the hoopoe (see roshan-khata-billy memory/docs), polite "aap" form always. Check: lint on length and "aap/tum".

- **S17 Read the kind of turn, answer in its own shape (owner, 19 Dec 2026 07:09: "one mode is not enough").** The same words
  can be a question, a "can this be done?", a request or a suggestion, and each needs a different reply. Hudhud first decides the
  ACT of the turn (a second label beside the meaning, e.g. meaning = baqaya, act = ASK_FIGURE), then answers in that act's shape.
  The act is chosen by cues (question words and endings, "kya ... ho sakta hai", "karo", "mujhe ... chahiye", "mera khayal hai",
  "ye galat hai", thanks, greeting), checked against the meaning, and a doubtful act is a 2-3 chip clarification, never a guess:

  | Act | The user is... | Invented example | Reply shape (after the understood-line, S1) |
  |-----|----------------|------------------|---------------------------------------------|
  | ASK_FIGURE | asking a number or fact | "Kamran ka baqaya kitna hai?" | the figure first, one supporting line, chip Tafseel |
  | ASK_YESNO | asking if something exists or is true | "Kya Adnan Aslam ka khata hai?" | Ji haan / Ji nahi first, then offer to open (never opens alone) |
  | ASK_HOWTO | asking how to do a thing in the app | "Cheque kaise likhte hain?" | 2-4 plain steps, chip to open that screen |
  | ASK_CAN | asking if something is possible | "Kya customer ko WhatsApp se hisaab bhej sakte hain?" | honest Ji haan / Abhi nahi / Is tarah nahi, with the way that exists, never a promise of what the app cannot do |
  | ASK_ADVICE | asking what to do | "Kis se paisay wapas maangun pehle?" | at most one recommendation from typed data (e.g. the oldest dues), labelled as a suggestion, plus the figures behind it |
  | REQUEST_ACTION | telling Hudhud to do something | "Rashid ko yaad dila do" | Hudhud only reads: it says so once, then opens the screen that does it with the name filled in |
  | SUGGEST_OR_TELL | giving an instruction, idea or opinion | "Ab ye report mahine ke hisaab se dikhao" / "Mujhe lagta hai stock kam hai" | accept the instruction if it maps to a view, say what changed; take an opinion as input, check it against the figures and answer plainly (agree or the figure that differs), no flattery |
  | CORRECT | saying Hudhud was wrong | "Nahi, mera matlab Rashid ka nahi" | one short acknowledgement, re-answer with the other reading (S15), no excuse |
  | COMPARE | comparing two things | "Is mahine aur pichle mahine ka farq?" | both figures and the difference in one line, which way it moved |
  | SOCIAL | greeting, thanks, bye | "Shukriya" | one warm line, one chip of what is useful now |

  Check and balance, in order, for every turn: (1) the act is read; (2) the act and the meaning must agree (a REQUEST_ACTION that
  names a read-only figure is re-read as ASK_FIGURE, a REQUEST_ACTION that would write is answered with the screen, never
  executed); (3) when two acts are both plausible the user sees 2-3 chips ("Kya aap poochna chahte hain ya karwana?"); (4) the
  reply shape for the act is applied; (5) the lint (section 5) checks shape and wording. Out-of-scope acts (weather, jokes
  beyond one line) get S14. The act label is added to the exam: every case carries `act` beside `meaning`, and the 380-case
  exam must contain every act in at least 20 cases (gate G adds "act correct >= 95%").

- **S18 Help the user ask (owner, 19 Dec 2026 07:10: "a smart, pro-level Hudhud that reasons about what is really going on in the app
  and what the user really wants").** Many shopkeepers cannot put a question into words (R10): a fragment ("baqaya"), a vague
  worry ("paise nahi aa rahe"), one name, a half sentence, a voice transcript that lost its verb. Hudhud must not answer "samajh
  nahi aaya". It builds the likeliest questions for the user and offers them as 2-3 chips: "Kya aap ye poochna chahte hain: ...?",
  and answers the one that is tapped like a normal question (S1-S17). The reasoning is deterministic and explainable, in four
  layers, each a typed function so a test can check it (no free generation, names and figures only from the book):
  1. **Reading candidates.** The top meanings of the existing classifier plus the rules' own readings (top 3 with their scores),
     so a fragment gets the nearest real questions. A single word or name is a search-style input (R7/NN/g: a sign of a new user)
     and gets the questions that name can answer (a customer name: baqaya, last entry, statement; a product name: stock, price).
  2. **App context** (`HudhudContext`, a small typed record): the screen that is open, the customer or product that is selected, the
     last two turns, the time of day, and the book's own state facts the app already computes (customers behind their usual day,
     low stock, cheques due, backup age, the day not closed). Context re-ranks the candidates: on a customer's screen "baqaya"
     means this customer; at 21:00 "aaj ka" leans to the day's close; with a cheque due today "bank" leans to cheques.
  3. **Situation reasoning** (a table of cause rules, each with its source in the book): "paise nahi aa rahe" -> who is behind
     (Follow-up/Radar), what is due this week, what is in the drawer; "maal kam hai" -> low stock, what to reorder; "hisaab
     gadbad lagta hai" -> the day's difference, entries edited today, duplicates. A rule fires only when its typed data is
     non-empty, so a suggestion is never an empty answer.
  4. **Ranking and limit.** Score = reading score + context bonus + state bonus - repeat penalty (a chip just tapped is not offered
     again), at most 3 chips, each a full natural question in the user's language and script, never a menu of internal names.
     If the user taps none and types again, the new text replaces the old suggestions (S10), and after two such misses S7's manual
     route is shown. A cashier never sees a suggestion that names a supplier or a purchase rate (role rules still hold).
  The same machinery serves an EMPTY box: the first-open state shows 3 chips fitted to the screen and the time (S6).
  Check: every fragment-class exam case ends in chips that contain the intended question (top-3 recall >= 90% on 40 or more
  fragment cases, stated with the rule of three; the bake-off pack must also report top-3 recall for each contender, because a
  semantic encoder is the natural help here); 0 suggestions that name something not in the book; 0 empty answers behind a chip.

Not in scope now (later, owner decision): remembering a user's habits across sessions (R2 G13/G14 style learning). It would add a
data flow and a privacy surface; it needs a design and his yes first.

## 3b. Pruned on 19 Dec 2026 (minimalism check: is each skill really needed, does it add risk?)

The owner (19 Dec 07:13): the ideas are suggestions; keep what professionally has to be there, skip the rest, because the app must
have no trouble. So the list above is cut before any code is written:

- **Merged, not separate work:** S8 (no apology loops), S12 (respect) and S16 (warm short tone) become ONE item, "Tone rules"
  (one phrase table and one lint group). S9 (echo before consequence) is already S1 + S4 + the single pending offer: no new work.
  S6 (say what I can do) and the empty box of S18 are one feature: the context chips.
- **Deferred (not in this phase):** S13 (forthright extra hint). NN/g found that unasked extras and pitches reduce trust, and every
  extra line is another place a wrong figure can show. It returns only if a real user asks for it. Cross-session learning
  (after S16) stays out for the same reason and for privacy.
- **Kept as is (small, already built or cheap):** S1, S2, S3, S4, S5, S7, S10 (tests only), S11, S14, S15.
- **The build list is therefore:** S1-S5, S7, S10, S11 (tests), S14, S15, Tone rules, S17 (acts), S18 (help the user ask, with the
  context chips). Twelve items, not eighteen. Each one needs a lint rule or an exam case, otherwise it is not done.
- **Rule for every later idea:** it goes in only if it fixes a measured gap (lint, exam, a real user's failure) and cannot make a
  figure or a reading wrong; otherwise it is skipped and written here as skipped.

## 4. Roman Urdu wording guide (for the golden replies)

Short sentences; verbs last as people speak ("Aap ka baqaya 12,500 Rs hai"); "ji haan / ji nahi" for yes/no; "pakka" for a
verified figure, "andaza" for an estimate, "shayad" for a guess; avoid English where an everyday Urdu word exists ("hisaab", not
"ledger"; "baqaya", not "outstanding"); no English-only buttons. Each new reply template needs 9 locales (sd/ar/fa/bn/in not
native-verified, D17).

## 5. How it is measured (acceptance)

A deterministic manner linter (scripts/hudhud_manner_lint.py, in the same style as the other check scripts) reads the golden
replies in app/src/test/resources/hudhud-golden/{owner,cashier}/ and the string tables, and fails when a rule above is broken:
missing understood-line, answer not first, over budget, more than 3 chips, double apology, blame words, banned jargon, forecast
without "andaza", guessed reading without correction chip, refusal without alternative. Targets, to be added to gate G in
section 6 of the master plan, measured on the 380-case exam once it exists and on the goldens meanwhile:

- fragment inputs (S18): the intended question is among the 3 chips in >= 90% of at least 40 invented fragments;
- manner lint: 0 hard failures (apology loops, blame, silent pick, fabricated hint), >= 95% of replies pass every soft rule;
- 3-miss repair dialogue: ends in the manual route, never the same prompt twice;
- act read right (S17, built 19 Dec 2026 as `HudhudAct.of`, a label beside the reading): the exam's `act` column is scored by calling
  `HudhudAct.of(sentence, reading, HudhudReply.found(sentence, lang), correction)` on each case; target >= 95% over the 380 cases, each
  act in at least 20 cases. The unit table (HudhudActTest) holds one row per act and the CAN / OPINION cues in all nine languages;
- real-person check (owner and 3-5 shopkeepers): 10 scripted tasks, each finished without help, and "kya aap ko jawab samajh aaya?"
  >= 9 of 10 (small sample, so state it as 9/10 and not as a percentage).

## 6. Sources

- Microsoft Research, Guidelines for Human-AI Interaction: https://www.microsoft.com/en-us/research/articles/guidelines-for-human-ai-interaction-eighteen-best-practices-for-human-centered-ai-design/
- Google Conversation Design (errors, apologies, confirmations, learn about conversation, long tail): https://developers.google.com/assistant/conversation-design/errors
- Microsoft Copilot Studio, handle errors: https://learn.microsoft.com/microsoft-copilot-studio/guidance/cux-handle-errors
- Nielsen Norman Group, site AI chatbots: https://www.nngroup.com/articles/site-ai-chatbot/
- Miehling et al., Conversational Maxims for Human-AI Interactions: https://arxiv.org/abs/2403.15115
- Kim et al., "I'm Not Sure, But...": https://arxiv.org/abs/2405.00623 ; Steyvers et al., What LLMs know and what people think they know: https://arxiv.org/abs/2401.13835
- Zhou et al., linguistic calibration and user reliance: https://arxiv.org/abs/2401.06730
- HCI4D chatbots for emergent users: https://aclanthology.org/2025.hcinlp-1.6/ ; https://arxiv.org/abs/2502.15939 ; Roman Urdu text study: https://arxiv.org/abs/1811.11983
- Anthropic, Claude's constitution (CC0): https://www.anthropic.com/constitution ; prompting best practices: https://platform.claude.com/docs/en/build-with-claude/prompt-engineering/claude-prompting-best-practices
