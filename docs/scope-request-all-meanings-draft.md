# Draft: scope question for Anthropic Support, all meaning groups (2 Dec 2026, WS10)

Status: DRAFT, the OWNER sends it himself. Claude sends nothing, opens no form and contacts no one. Record: CR-ALL-2 part B
(`docs/cr-all-2.md`). Plan: WS10 and owner item O6 of `docs/parallel-plan-all-meanings-01dec2026.md`; S1 of its section 3.

## Before sending (owner's checklist)

1. Send it as a reply on the same Support conversation as the first question (ticket 215477091632376, per
   `docs/evidence-anthropic-fin-chat-30nov2026.md`), so the earlier answer is in the same thread. If the reply box only
   reaches the AI agent again, add one line asking for a person (the message already asks).
2. The text names neither the app, nor the assistant, nor the brand, nor any person. Keep it that way: it says only
   "an AI chatbot inside a business ledger app". Do not paste screenshots, file names, the repository link or any sentence
   from the bank.
3. Paste Anthropic's answer, word for word, into a new evidence file beside the 30 Nov one (no email address), then tell
   Claude: the answer is recorded per group in `docs/cr-all-2.md` section 5 as a new decision row.
4. Nothing changes before the answer. Until then only group M (money direction) uses Claude-written input examples (D25, D41).

Wording facts behind the draft (each VERIFIED in the file named): 67 meanings in six groups (plan section 1); the classifier
is non-generative and the app's code writes every reply (skill map section 2 points 2 and 6; plan K7, K8); labels from rules
and humans only, never Claude (D25 a, `docs/decisions-30nov2026.md` line 11); an open-licence model may only propose a label
that a person confirms (plan K4, stated here so Anthropic sees the whole label path); sealed exams by people only, never Claude
(D25 c, D43); no generative model trained on Claude text (D25 b); every Claude-written row tagged and removable (D25 e,
`docs/claude-input-rows-30nov2026.md`); group T is recommended to stay on fixed rules (plan R4, `docs/label-basis-T.md` s.0).
The first question described a money paid/received classifier only (evidence file lines 28-29); group M's two total
questions ("how much do I have to get / to give") are therefore named in the draft so Anthropic can say if they were not covered.

---

## The message (plain English, copy from here)

**Subject:** Follow-up on my earlier question: a wider scope for the same small non-generative classifier

Hello,

Thank you for your earlier reply on this conversation. You said that training a tiny on-device classifier that decides
whether a sentence means "money paid" or "money received" looks permitted. Before I go further, I would like to check a
wider scope with you. If possible, I would be grateful if a person on your team could read this.

**What I am building**

- An AI chatbot inside a business ledger app for small shops. It runs offline, on the phone and on the computer. Nothing is
  sent to a server.
- The learnt part is a small classifier. It does not generate text. It reads one short sentence from the shop owner and
  picks one of 67 fixed meanings (for example "how much does this customer owe?"). A first step only sorts the kind of
  sentence (a data question, a new entry, a question about the app, small talk, out of scope, or "not sure").
- It also tags a few fields in the sentence: the side (money given or received), which words are a person's name, which
  words are a product, a time window (for example "this week"), and an amount.
- It never writes the answer. Every reply the user sees is a fixed text written in the app, filled with figures that the
  app's own code reads from the user's own ledger on the device. When the classifier is not sure, the app asks the user
  again or falls back to fixed rules. A new entry is only a draft until the user presses Save.

**How Claude-written text is used**

- Only as INPUT example sentences, with invented names and numbers. No real customer data.
- The label of an example never comes from Claude. Labels come from fixed rules in the app's code and from the shop owner's
  own checks. In some cases an open-licence model on my own computer may propose a label, and a person checks it before it
  is used.
- Claude-written text is never used as a label or training target, never appears in the sealed test sets (people write
  those), is never given to anyone else, and is never used to train any model that generates text.
- Every Claude-written sentence is tagged, so I can remove all of them at once if your answer changes.

**What your earlier reply covered (as I understand it)**

- The money-direction group: "I gave money / goods to X", "I received money from X", and the two totals "how much do I have
  to get" and "how much do I have to give". Please tell me if the two totals were not covered.

**What I am asking about now: the same use for five more groups of fixed meanings**

- **P, questions about one customer or supplier:** their balance, their last payment, their credit limit, the payment date
  they promised, when they usually pay, details of their account, who owes the most or the least, who has not paid.
- **S, the shop's money totals:** today's summary, sales today or in a period, profit, money collected, cash in the drawer,
  the cash book for today, returns today, a summary of the whole book.
- **K, goods, stock, cheques and staff:** an item's price or stock, who supplies or buys an item, how much of it was sold,
  items about to expire, low stock, a customer's saved phone number, cheque status, instalment plans, staff salary,
  deliveries, recent activity.
- **I, counts, shop and app information, help:** how many customers, products, bills, invoices or entries (today), the shop's
  details, backup status, the date and time, what the app is, its languages and privacy, and "how do I do X" help pages.
- **T, small talk and actions:** greetings, thanks, goodbye, "how are you", "who are you", "what can you do", praise, and
  three short on-screen animations. Here the classifier would only recognise the kind of sentence; every reply is a fixed
  line. I may keep this group on fixed rules only.

**My question**

Under your policies, may I use Claude-written sentences as input examples, with labels from rules and human checks as
described above, to train this non-generative classifier for groups P, S, K, I and T?

Please answer **yes or no**. If the answer differs between groups, please say which groups are yes.

If the answer is yes: may I keep your reply as the written permission your Support article mentions, or is there another way
I should ask for formal written permission?

Thank you for your help.

---

## Notes for Claude when the answer comes (not part of the message)

- Read the answer per group and fill `docs/cr-all-2.md` section 5. A "yes" from the AI agent has the weight D25(d) gave the
  first answer (a reading, not an authorization); a "yes" from a person or in writing is stronger and is recorded as such.
- A clear "no" for a group closes accept-risk for that group (`docs/cr-all-2.md` section 4).
- If the answer says the money-direction totals (to get / to give) were not covered, that is a change to D25's scope for
  group M and goes to the owner first.
