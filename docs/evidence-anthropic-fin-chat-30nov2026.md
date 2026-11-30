# Evidence: Anthropic Support chat with the AI agent "Fin" (30 Nov 2026)

Kept as the record behind D25 (docs/decisions-30nov2026.md). The owner's email address is left out on purpose.
- **Where:** Anthropic Support chat (Technical Issues/Errors), conversation ID 215477091632376; the chat also arrives as an email titled
  "Re: License authorization request #215477091632376" (a "Rate your conversation" survey only, 30 Nov 2026, 23:54; no new content).
- **Who answered:** Fin AI Agent (an AI agent, not a person). Fin states it cannot issue formal written authorizations.
- **Owner's question (sent about 23:40, 30 Nov 2026), summary:** independent developer and paying Claude Max subscriber; a tiny on-device
  classifier (about 2 MB) that decides whether a short sentence means money paid or received; it does not generate text, is not general
  purpose or conversational, and does not replace Claude; sentences written by Claude (invented names and numbers only) were already used as
  training and test text; asks for written confirmation, or prior authorization, for what was done and what is planned, and what to do
  with the data if not allowed.
- **Fin's answer, as received (the owner pasted it):**
  1. "Based on what you describe, this use looks permitted, and written authorization shouldn't be needed."
  2. Using Outputs to train models that do not compete with Anthropic's own is allowed; specialized classifiers and tools are listed as fine
     (content categorization, sentiment analysis, information extraction); a tiny on-device classifier that labels sentences as money paid or
     received fits that description (does not generate text, not conversational, does not replace Claude).
  3. Prohibited: models that compete with Anthropic's own, such as general-purpose chatbots or models for open-ended text generation; a narrow
     non-generative tool stays on the permitted side.
  4. No need to delete the data already created, since it is the same kind of use; if the project moves toward text generation or a general
     assistant, that would be prohibited.
  5. "I can't issue formal written authorizations myself, but this reply covers what our published policies say about your use case."
- **Weight:** an AI agent's reading of the published policy. It supports D25; it is NOT a formal written authorization. Cross-checked the same day
  against the official Support Center article 12326764 (dated 16 Mar 2026): see docs/ai-terms-check-30nov2026.md (last two sections).
  Difference noted: Fin lists "information extraction"; the article text read lists sentiment analysis, content categorization,
  summarization, semantic search and anomaly detection.
- **Open:** a human or written confirmation has not been requested yet (the owner can reply on the same ticket). If Anthropic's answer or terms
  change, D25 is revisited and the tagged rows are removed (docs/claude-input-rows-30nov2026.md).
- **Scope asked versus scope used (added 1 Dec 2026):** the question described a money paid/received classifier. D25 is therefore used for the pilot student on the
  money-direction and payment-intent rows only; the bank's other 61 meanings (greetings, app questions) stay in C0 unless the full scope is put to Anthropic on this ticket.
