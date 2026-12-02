# Evidence: Anthropic Support (Fin AI Agent) answer on the wider scope, 2 Dec 2026

Channel: claude.ai Help -> Contact support, "Feature Question/How To". Answered by **Fin AI Agent (AI Agent, not a person)**.
Conversation ID: 215477121023973. Sent by the owner himself on 2 Dec 2026 ~11:20 PKT; pasted to Claude by the owner.
No email address or personal data recorded here. The app and the assistant are not named in the question.

## The question (as sent)

Hello,
This is a follow-up to my earlier question in this conversation. Your earlier reply said that training a tiny on-device classifier that decides whether a sentence means "money paid" or "money received" looks permitted. Before I go further, I would like a clear answer, ideally from a person on your team, on a wider scope.
What I am building: an AI chatbot inside a business ledger app for small shops. It runs offline on the phone and computer; nothing is sent to a server. Every reply the user sees is fixed text from the app, filled with figures from the user's own ledger.
How Claude-written text would be used:
- Only as INPUT example sentences (different ways a shopkeeper might ask something), with invented names and numbers. No real customer data.
- Labels never come from Claude. They come from fixed rules and my own checks.
- Claude-written text is never shared with anyone and is tagged so I can remove it at any time.
My questions:
1. May I use Claude-written example sentences, as above, to train a small non-generative classifier over 67 fixed meanings of my app (balances, sales, stock, payments, app help, small talk)?
2. May I use Claude-written example sentences, as above, to fine-tune a small open-licence model that runs only inside my app as a business assistant for my users? It would not be offered as a general chatbot or as a service to others.
Please answer yes or no for each question. If yes, may I keep your reply as written permission, or how do I request formal written permission?
Thank you.

## The answer (word for word)

Hi Ehtisham,
1.⁠ Yes. A small, non-generative classifier that sorts sentences into fixed categories is the kind of specialized tool our policies allow.⁠ Our policy lists classifiers and content categorization systems as permitted uses of Claude's Outputs.⁠ You also own the Outputs you generate, and your invented example sentences with no real customer data don't change that. ⁠
2.⁠ No, that isn't covered. Fine-tuning a model to act as a business assistant for your users moves toward a model for open-ended text generation, and using Outputs as training targets for models is prohibited. ⁠ Our Terms also don't allow training competing AI models without Anthropic's express approval.⁠ Your plan to keep it in-app only doesn't change that.⁠ The exception for fine-tuning in our terms applies only to Anthropic's own Fine-Tuning Services, not to training third-party models on Claude Outputs.⁠
On written permission: The sources don't describe a process for requesting formal written approval, and I can't issue permission myself.⁠ For question 1, the published policy already permits that use, so you can rely on it. ⁠
I hope that helps you move forward with your ledger app.

## Reading (Claude, for the owner's decision; not a decision itself)

- Q1 (non-generative classifier over 67 fixed meanings, Claude text as input examples only): **Yes**, by the AI agent, citing the
  published policy (classifiers and content categorisation are permitted uses of Outputs). Under D25(d) an AI-agent answer is a
  reading, not an authorization: it covers groups M, P, S, K, I and T only after the owner's accept line (docs/cr-all-2.md s.4-5).
- Q2 (fine-tuning a small open-licence model as an in-app business assistant on Claude-written sentences): **No**. Version 2 must use
  no Claude-written text as training data; Claude may still design, code, test and review it.
- Written permission: no process is described; the agent cannot issue permission.
