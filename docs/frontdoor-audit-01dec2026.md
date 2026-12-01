# Front-door audit: how the engine decides WHAT KIND of sentence it heard (1 Dec 2026)

Read-only audit, branch `kmp-desktop-16`. No code changed. Paths below are under
`shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/` unless written in full; test sets under
`shared/src/jvmSharedTest/resources/hudhud/`. Every claim is tagged VERIFIED (file:line or command) or ASSUMPTION.
Engine behaviour on new sentences was NOT run (no Gradle used here): predictions of what it would do are ASSUMPTION.

## 0. Facts first

| Fact | Value | Tag |
|---|---|---|
| `Ask` subtypes | 55 (`Hudhud.kt:30-333`) | VERIFIED (`sed -n 30,334p Hudhud.kt \| grep -cE ": Ask\(\)"`) |
| `Talk` values | 8: HOW_ARE_YOU, WHO_ARE_YOU, THANKS, BYE, PRAISE, FINE, CAN_TALK, ADDRESS | VERIFIED `Hudhud.kt:426-432` |
| Sense labels | 65, none for advice, why, trend, unknown, off-topic or "unclear" | VERIFIED `cut -f1 bank.tsv \| sort -u \| wc -l` = 65; grep for advi/why/trend/unknown/off/unclear = 0 |
| Outcome values | ACCEPT, CLARIFY, SAFE_GUESS, REFUSE, DRAFT, NO_DATA, ERROR | VERIFIED `HudhudCoordinator.kt:32` |
| Explicit "kind" stage | none. Kind is a by-product of which reader fires first | VERIFIED `Hudhud.kt:506-528`, `2441-2633` |

## 1. Kinds the engine really distinguishes vs the owner's six

| Owner's kind | Ask/Talk types that carry it today | Where | Gap |
|---|---|---|---|
| (a) Data lookup (figures, balances, stock) | Figure, Period, OnDays, Parties, Person, Goods, Count, Status, Drawer, Cashbook, Collected, Activity, Returns, Deliveries, Counter, Record, Paper, TopGoods, Today, Qarz, BackupStatus, Moved, Took, WhenPays, Compare, Both | `Hudhud.kt:32-306` | Covered, many types. VERIFIED |
| (b) Advice / reasoning | Advise (CHASE, NEXT_30, MORE_CREDIT, CONCENTRATION, MAGIC), Trend, Why, Knowledge | `Hudhud.kt:283, 306, 319, 330`; enum `350` | Only via STRICT readers: every word must be the reader's own (`HudhudAdviceAsk.kt:11`, `read` at `:425`). Any extra word -> falls through to lookup readers. The sense has no advice label (sect. 0). VERIFIED |
| (c) Details of one party | Person(facet), Parties, NeedName | `Hudhud.kt:107, 35, 170`; facet enum `365` | Covered, but a name with no recognised facet becomes `Parties` (balance) by default (`Hudhud.kt:2633`). VERIFIED |
| (d) About the shopkeeper or the assistant | Shop(facet), About(topic incl. OWNER_NAME), CallMe, Chat(WHO_ARE_YOU) | `Hudhud.kt:113, 116, 222, 395` | No type for "personal" questions to/about the shopkeeper ("aap shaadi shuda ho?", "aap ki dukan kab se hai?") beyond shop profile fields. VERIFIED (enum lists); behaviour on such sentences ASSUMPTION |
| (e) Casual talk | Chat(Talk), Salaam, Hello, Act, Voice, Abilities | `Hudhud.kt:47, 50, 85, 91, 187, 193` | `talk()` accepts only a sentence made WHOLLY of talk/stop/filler/greeting words (`Hudhud.kt:4926-4927`); thanks/bye only if courtesy-only (`:4920`). One extra word (a name, "yaar Ali") -> not talk. VERIFIED |
| (f) Unclear -> ask back | DidYouMean(unsure=SIDE), NeedName, NeedGoods, SpanLimit, Unknown, Guessed, OffTopic | `Hudhud.kt:94, 101, 152, 161, 170, 208, 243` | Ask-back exists only for SIDE, WHO, WHICH ITEM, SPAN. There is no "I could not tell what kind of sentence this is" ask-back; `Unknown` -> REFUSE "not_understood" (`HudhudCoordinator.kt:109`). `Guessed` answers anyway (SAFE_GUESS, `:94`). VERIFIED |

Also present, outside the six: Entry/Entries (a draft to write, DRAFT), Help (how-to page), Look/Voice (app controls),
OffTopic (refuse or calculator). VERIFIED `HudhudCoordinator.kt:104-110`.

## 2. Who decides the kind today

### 2a. Rules (fixed order in `byRules`, `Hudhud.kt:2441-2633`) - first reader that fires wins. VERIFIED
1. `HudhudKnowledge.read` (`:2451`) 2. supplier-owed (`:2454`) 3. story (`:2463`) 4. past talk (`:2465`)
5. `HudhudWhyAsk.read` (`:2468`) 6. `HudhudAdviceAsk.read` (`:2471`) 7. more-credit (`:2474`) 8. `HudhudEveryday` (`:2482`)
9. how-to Help (`:2485`) 10. delete order (`:2488`) 11. voice/act/call-me/look (`:2491-2500`) 12. `talk()` (`:2501`)
13. calling only -> Chat(ADDRESS) (`:2505-2508`) 14. faith (`:2511`) 15. aboutHim (`:2515`) 16. entry by amount+verb (`:2530`)
17. counter, record, feature readers (`:2556-2568`) 18. named person -> Person/Moved/**Parties** (`:2590-2633`).
Before `byRules`: `shapeAsked` (bare amount, in-stock, `:569`) and whole-name masking (`byWholeName`, `:650`).
After: `sideAsked` (D15 side question, `:550`), machine-order guard (`:524`), `offTopic` (`:953`).

### 2b. Sense model (`HudhudSense`, `sense.bin` at `app/src/main/assets/hudhud/sense.bin`). VERIFIED
- Averaged-perceptron ensemble over word pieces, 65 labels (`HudhudSense.kt:14-37, 180`); called in `understandRead`
  (`Hudhud.kt:1122-1126`) with names replaced by the placeholder `qqname`/`qqitem` (`HudhudSense.kt:46-48`).
- `decide` (`Hudhud.kt:1859-2093`) merges rules and sense by the rules' "ground" (`groundOf`, `:1737-1743`):
  NONE (Unknown, DidYouMean, NeedName, Guessed...) -> sense answers at p>=0.60, `Guessed` at p>=0.30 (`:2077-2085`);
  WEAK/MEDIUM (Hello, Parties, Shop, Help) -> sense wins at p>=0.30 (`:2087-2091`);
  FIRM -> sense wins only at p>=0.99 (`:2092`). Thresholds `:1749-1765`.
- About 25 rule-owned types are exempt from the sense (`:1866-2066`, e.g. Advise, Trend, Why, Knowledge at `:2061-2063`).
- The sense ALWAYS outputs one of 65 labels; it has no abstain or "other" class. Abstention is only "score < 0.30".
  VERIFIED (sect. 0 + `:2084`).

### 2c. Where a name or word match wins over intent. VERIFIED unless tagged
| Point | What happens | Line |
|---|---|---|
| Named person, no facet, no figure | -> `Parties(named)` = his balance, whatever the rest of the sentence was (advice, chat, complaint) | `Hudhud.kt:2633` |
| Talk with any non-talk word | `talk()` returns null; reading continues to name/figure readers | `Hudhud.kt:4926-4927` |
| Strict advice/why readers | one unknown word (e.g. "yaar") disqualifies; sentence falls to lookup | `HudhudAdviceAsk.kt:11` |
| Sense placeholder | a word the book knows as a name becomes `qqname` before the sense reads it, so the sense is pushed toward party labels | `Hudhud.kt:1124`, `senseNameSlot :691-692` |
| WEAK/MEDIUM ground | a single-name `Parties` reading is overridden by a sense at only 0.30 | `Hudhud.kt:1740, 2087` |
| Vocative words | "bhai, jaan, dost, sahab, boss, yaar..." are callings (`Hudhud.kt:5206-5222`); a customer named "Saleem Bhai" or "Dost Muhammad" collides. Guarded partly by `nameAlone`/`namedSurely` (`:1783-1850`) | partial guard |
| Off-topic | refused only on a fixed word list `OFF_BOOK` and only when no name/product/entry verb is present (`:953-976`) | name beats off-topic |
Existing guards that already put kind before name: whole-name masking (`:650-657`), machine-order guard (`:524`),
bare-amount side question (`:527, 571`), note reader (`:1866`). The design below generalises them.

## 3. What the measured sets contain, and what 92% / 81.3% / 79.5% do NOT measure

Commands (run from `shared/src/jvmSharedTest/resources/hudhud`). All VERIFIED by these commands on 1 Dec 2026.

| # | Command | Result |
|---|---|---|
| C1 | `cut -f2 heldout.tsv \| grep -cE '^(hello\|salaam\|how_are_you\|who_are_you\|thanks\|bye\|praise\|can_talk)$'` | **144** of 1,170 held-out rows are pure chit-chat (8 labels x 18) |
| C2 | same with `^(act_jump\|act_fly\|act_dance\|abilities)$` | 72 more rows: acts and "what can you do" |
| C1b | talk rows also holding a ledger word (`grep -ciE 'balance\|sale\|hisaab\|khata\|udhaar\|stock\|paisa\|payment'`) | **0**: no "casual + data" mixed row in held-out |
| C4 | `cut -f2 heldout.tsv \| grep -ciE 'advi\|why\|trend\|clarif\|unknown\|off_topic\|chase'` | **0** advice, why, unclear or off-topic rows in held-out |
| C3 | answers containing Chat/Unknown/OffTopic/Advise/Trend/Why/Knowledge/DidYouMean/Guessed (`awk -F'\t' '{print $NF}' \| grep -cE ...`) | owner_set 3 (L089, L090, L099); owner_1000 52 (40 rows allow `Chat` as one alternative, 12 `Trend`, 2 `Why`) |
| C5 | rows with a casual word (`grep -ciE '\b(yaar\|yar\|bhai\|janab\|shukriya\|thanks\|salaam\|salam\|kaise ho\|acha\|ok\|please)\b'`) | owner_set 1; owner_1000 7 (4 of them are "achha" = "best", not casual) |
| C6 | rows with any non-ASCII character (`LC_ALL=C grep -c '[^ -~]'`) | owner_set 0, owner_1000 0: both are Roman Urdu only |
| C7/C8 | rows with an English ledger word (balance, sale, stock, profit, payment, customer, today, month, bill, cash, total...) | held-out ur-Latn 22 of 130; owner_set 59; owner_1000 214 (mixed Roman Urdu/English, by this word list) |
| C9 | rows that accept MORE THAN ONE answer (`cut -f4 \| grep -c '\|'`) | owner_1000 **864/1000**; owner_set **162/200** |
| C10 | rows whose accepted answers span more than one KIND (awk below, grouping: HELP / TALK / ASKBACK / ADVICE / ENTRY / LOOKUP) | owner_set **50/200**; owner_1000 **604/1000** |

C10 command: `grep -v '^#' owner_1000.tsv | awk -F'\t' -f kind.awk`, where `kind.awk` maps an answer's head
(`sub(/[:(].*/,"")`) to: Help->HELP; Chat,Salaam,Hello,Abilities,About,Voice,Act,CallMe,Look->TALK;
NeedName,NeedGoods,DidYouMean,Unknown,SpanLimit,OffTopic->ASKBACK; Advise,Trend,Why,Knowledge,Compare->ADVICE;
Entry,Entries->ENTRY; else LOOKUP; and counts rows with >1 distinct kind. The grouping is mine (ASSUMPTION); the count
under it is VERIFIED. Example: K0981 "Samajh nahi aaya" accepts `Voice|Chat|Abilities|Help|About:APP` (VERIFIED).

So the figures do NOT measure (VERIFIED from C1-C10, conclusion is inference):
1. **Kind choice on mixed sentences** - held-out has 0 rows mixing talk with a name or a figure; chit-chat there is pure.
2. **Advice vs lookup** - 0 advice rows in held-out; 14 owner_1000 rows only as an accepted alternative.
3. **Ask-back when the kind is unclear** - no row expects "ask what kind"; owner_1000 row K0981 accepts five readings.
4. **Kind precision on owner lists** - for 604/1000 and 50/200 rows a reading of the WRONG kind still scores right.
5. **Name-like common words** - held-out fills every name as "Ali Raza"/"Urea" (`HudhudSenseTest.kt:34-40`); the
   test book holds "Saleem Bhai" and "Tariq Butt" (`:19-22`) but no row tests "bhai"/"butt" used as plain words.
6. **Script mixing** - owner lists have 0 non-Latin rows; held-out rows are one language each by construction.
7. **Voice noise** (dropped words, wrong homophones, run-on) - no set is labelled for it (no column).
8. **Personal questions to the shopkeeper** - no label or answer type exists (sect. 1 row d).
The 92% (1,080/1,170), 81.3% (813/1,000) and 79.5% (159/200) are "did the reading match an allowed answer",
mostly on single-kind sentences. They are not a kind-decision accuracy, and not false-accept rates. VERIFIED baseline
values `docs/g0-freeze-30nov2026.md:58-60`.

## 4. Proposed front door (design only, not built)

**Stage 0 - Kind.** Before any name, number or reader runs, decide one of:
LOOKUP, ADVICE, PARTY_DETAIL, ABOUT_SELF (shopkeeper/assistant), TALK, ENTRY (a money statement to draft),
APP_HELP, OFF_BOOK, **ABSTAIN**.
- Inputs: the sentence with names and numbers MASKED to neutral tokens (reuse `MASK_WORDS`, `Hudhud.kt:671`),
  so a name cannot vote on the kind.
- Deciders, in this order: (1) hard rules that are already strict and owner-approved (story, faith, machine order,
  note, why/advice strict readers, D15 side words, D34 relabel rules); (2) a kind classifier (the sense retrained
  with ~9 kind labels plus an explicit OTHER class, or the e5 embedding route of the training programme); (3) margin
  check: top kind below a calibrated score, or top-two within a calibrated margin -> ABSTAIN. Thresholds come from
  calibration on the new set, not invented here (ASSUMPTION about method).
- **ABSTAIN -> ask back** with chips: "Hisaab dekhna hai, mashwara chahiye, ya baat kar rahe hain?" Outcome CLARIFY
  with a new reason `kind` (beside `side`, `whose`, `which_item`, `span` at `HudhudCoordinator.kt:96-102`).

**The rule:** a name, product or amount may be USED only after Stage 0 says LOOKUP, PARTY_DETAIL, ADVICE(with
party) or ENTRY. In TALK, ABOUT_SELF, APP_HELP and OFF_BOOK the masked words stay masked; a name may be echoed
back politely, never opened as an account. This generalises the existing masking (`:650`) and kills `:2633`'s
"name with nothing else -> balance" default except when the kind is LOOKUP/PARTY_DETAIL.

**Mapping onto existing Ask types** (no type removed; Stage 0 only narrows which readers may run):
| Kind | Readers allowed after Stage 0 | Ask types |
|---|---|---|
| LOOKUP | figure, counter, record, feature, everyday, goods | Figure, Period, OnDays, Count, Status, Drawer, Cashbook, Collected, Activity, Returns, Deliveries, Counter, TopGoods, Today, Qarz, BackupStatus, Compare, Both |
| PARTY_DETAIL | name search, facet, took/moved/whenPays | Parties, Person, Moved, Took, WhenPays, Paper, Record, NeedName |
| ADVICE | why, advice, knowledge (strict readers loosened to "advice kind + their key words") | Why, Trend, Advise, Knowledge |
| ABOUT_SELF | aboutHim, shop facets, callMe, story, faith | About, Shop, CallMe, Chat(WHO_ARE_YOU) + new "personal: not in the book" reply |
| TALK | talk(), acts, voice, look | Chat(Talk), Salaam, Hello, Act, Voice, Look, Abilities |
| ENTRY | voice entry, two entries, D15/D34 side rules | Entry, Entries, DidYouMean(SIDE) |
| APP_HELP | how-to | Help |
| OFF_BOOK | offTopic | OffTopic |
| ABSTAIN | none | new `DidYouMean(unsure = KIND)` (extend `Unsure`, `Hudhud.kt:341`) -> CLARIFY |
A sentence with two kinds ("shukriya, Ali ka balance?") is split by the existing `bothOf` path or answered by its
data kind with the courtesy acknowledged (ASSUMPTION: the owner decides which).

## 5. The test set the front door needs

Label basis (D25, `docs/decisions-30nov2026.md:11`): labels come from a RULE a person read and approved, or from a
HUMAN (the owner). Claude may write INPUT sentences only, each tagged `claude-input`; Claude's judgement is never the
label. No sealed Test A / reserve sentence is written by Claude (D25c). Names are invented (D31).
New column proposed for `docs/label-schema-30nov2026.md`: `kind` (the nine values above), with ABSTAIN allowed as gold.

| Family | Example inputs (invented) | Gold kind | Label basis |
|---|---|---|---|
| F1 casual + friendly word | "yaar aaj to garmi bohat hai", "bhai jaan chai pi lo", "Hudhud dost kya haal" | TALK (or OFF_BOOK) | owner reads and says yes |
| F2 name-like common words (book holds "Saleem Bhai", "Dost Muhammad", "Butt", "Jan") | "bhai sun", "dost ki shaadi hai", "jan nikal gayi kaam se" | TALK / ABSTAIN, never PARTY_DETAIL | rule: no surname/facet word + owner yes |
| F3 advice as a question | "Ali ko aur udhaar dena theek hai yaar?", "sale kaise barhaun?", "kis ko pehle phone karun bhai" | ADVICE | owner |
| F4 personal question about the shopkeeper | "aap ki shaadi hui hai?", "aap kahan se ho?", "aap ki dukan kitni purani hai?" | ABOUT_SELF | owner (also decides reply: profile field vs "not in the book") |
| F5 mixed Roman Urdu / English / script | "Ali ka balance batao please", "today ki sale kitni", "علی ka hisaab" | LOOKUP / PARTY_DETAIL | rule (existing readers' word lists) + owner spot check |
| F6 voice-dictation noise | "ali raza ka ballance", "aaj ki sail", "um haan woh Ali ka... kitna" | same kind as clean twin | rule: twin of a labelled clean row + owner yes on the pairing |
| F7 truly unclear | "woh wala", "phir se", "Ali", "500" (alone) | ABSTAIN -> ask back | rule (no verb, no facet, no kind word) + owner yes |
| F8 two kinds in one | "shukriya, ab Ali ka balance", "kaise ho, aaj ki sale?" | LOOKUP/PARTY_DETAIL (+ courtesy) | owner |

Size proposal (ASSUMPTION, to be set by calibration): 30-50 rows per family per language group (Roman Urdu first,
then Urdu script, English), plus each family's "hard negatives" (same words, other kind).
**What a person must read and say yes to:** (1) the nine-kind list and its definitions; (2) every F1-F4 and F8 gold
label row by row (no rule can label intent there); (3) the F2/F6/F7 rules as written rules (as D34 did for side
rules); (4) the ask-back wording and chips; (5) the reply policy for ABOUT_SELF personal questions; (6) the
threshold for ABSTAIN after calibration (false-clarify cost vs false-accept cost).
Metrics: per-kind confusion matrix, **false accept of kind** (wrong kind answered) reported apart from false clarify,
as `count/denominator` per language (format of `docs/gate-metrics-30nov2026.md:14-30`).

## 6. Open risks

1. **More questions back.** ABSTAIN will ask on sentences that today get a lucky right answer; false clarify rises
   (ASSUMPTION). Needs the owner's tolerance number.
2. **Regression on current sets.** Readers now reached by name first (`:2633`) may lose rows in owner_set/owner_1000;
   the floors 159/813 (`HudhudOwnerSetTest.kt:66-67`) may need re-baselining with the owner's yes (ASSUMPTION).
3. **Sense has no OTHER class** (sect. 0): a kind classifier built from the same 65-label bank inherits that; an
   explicit OTHER/ABSTAIN class needs new human-labelled rows (D25).
4. **Label leakage through lenient answers** (C9/C10): keep the new set single-gold per row, or kind precision is not
   measurable again.
5. **Vocative/name collision** is data-dependent: a book with "Bhai" in many names behaves differently from the test
   book (VERIFIED list `Hudhud.kt:5206-5222`; impact ASSUMPTION).
6. **Owner time.** Families F1-F4, F8 need human labels; this is the bottleneck, not compute (ASSUMPTION).
7. **Strict readers loosened for ADVICE** could pull lookup sentences into advice; guard with hard negatives (F3).
8. **Phone speed.** One extra classifier pass; current median 6.1-6.8 ms off-phone (`docs/g0-freeze-30nov2026.md:64`),
   phone cost not measured (ASSUMPTION it stays small).
