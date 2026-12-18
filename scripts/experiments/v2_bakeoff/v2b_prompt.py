"""Prompt of contender 2 (untrained Qwen3-0.6B). Standard library only.

Built from (a) the existing meanings and their short descriptions in docs/hudhud-label-map.tsv (no new taxonomy) and (b) the few
invented sentences of prompt_examples.tsv. Every example is checked with leakcheck.py against the bank, the code-made dev pairs
AND the owner's exam files before a prompt is made; one hit stops the run (an example that is also an exam sentence would
burn the exam). The prompt never names the app or the assistant: it says "the assistant" and "a business ledger app".
"""
import re
from pathlib import Path

from v2b_common import PACK, BANK, DEV_PAIRS, import_exam_tool, load_labels, parse_slots, read_tsv
from v2b_model_io import render_answer

FORBIDDEN_WORDS = ("hudhud", "roshan", "innovation", "billy", "munshi")   # the app, the assistant, the brand: never in a prompt

RULES = """You read ONE short sentence that a shopkeeper said or typed to an assistant inside a business ledger app. The sentence may be in Roman Urdu, Urdu script, Hindi (Devanagari) script, English, or a mix.
Decide what the shopkeeper MEANS and answer with one json object, nothing else.

Rules:
- "meaning" must be exactly one name from the list below, or "none" when nothing in the list fits.
- "action": ANSWER when the meaning is clear; CLARIFY when the sentence could mean two or more things, or leaves out who gave and who got the money (for example only a name and an amount), or says money was NOT given or NOT received (nahi, mat, na); UNSUPPORTED when it is not about the ledger at all.
- "side": OUT when money leaves the shop (the shopkeeper pays or gave), IN when money comes to the shop (the shopkeeper got it), NONE when no money direction is said. Never guess a direction: words such as ne, ko, se, lena, dena, liya, diya, nahi decide it.
- "slots": copy names, goods and amounts EXACTLY as written in the sentence, letter for letter. Never invent, translate or fix one. If the sentence has none, write an empty list. Roles: party (a person or firm), item (goods), amount (a number of money), date.
- "confidence": high, medium or low.
"""


def sanitise(text):
    """Description text of a meaning with every app/assistant name replaced by plain words."""
    t = re.sub(r"(?i)\bwhy he is called hudhud\b", "why the assistant has its name", text)
    t = re.sub(r"(?i)hudhud|roshan\s*khata", "the assistant", t)
    return t


def meaning_list(labels=None):
    labels = labels or load_labels()
    return "\n".join(f"- {l}: {sanitise(t)}" for l, t in labels)


def load_examples(path=None):
    path = Path(path) if path else PACK / "prompt_examples.tsv"
    rows = read_tsv(path, required=("text", "meaning", "slots", "side", "action"))
    return rows


def leak_check_examples(examples, exam_texts=(), near=0.80):
    """Run leakcheck on every example sentence. Returns a list of (example text hit, level, reference) problems; empty = clean.
    References: the bank, the code-made dev pairs, and `exam_texts` (the owner's exam sentences, read only for this check)."""
    lk = import_exam_tool("leakcheck")
    refs = [lk.Reference("bank", lk.read_sentences(BANK)), lk.Reference("pairs", lk.read_sentences(DEV_PAIRS))]
    if exam_texts:
        refs.append(lk.Reference("exam", [("exam", t) for t in exam_texts]))
    cands = [(f"example:{i + 1}", e["text"]) for i, e in enumerate(examples)]
    problems = []
    for origin, text, hits in lk.check(cands, refs, near):
        for ref, level, ref_origin, score in hits:
            if level in ("exact", "normalised", "near"):
                problems.append((origin, level, ref))          # never the sentence of the exam; the origin number only
    return problems


def build_messages(examples, labels=None):
    """[(role, content)] : system with rules and meanings, then one user/assistant turn per example."""
    labels = labels or load_labels()
    system = RULES + "\nMeanings (use these names only):\n" + meaning_list(labels) + "\n\nExamples follow. They are invented."
    msgs = [("system", system)]
    for e in examples:
        slots = [s for s in parse_slots(e["slots"]) if s[0] in ("party", "item", "amount", "date")]
        meaning = e["meaning"] if e["meaning"] != "-" else None
        msgs.append(("user", e["text"]))
        msgs.append(("assistant", render_answer(meaning, e["action"], e["side"], slots, "high")))
    return msgs


def to_qwen_prompt(msgs, sentence):
    """Qwen3 chat format (ChatML) in non-thinking mode: the final turn opens an empty think block, so the model writes the json at once.
    The part before the last user turn is the same for every sentence, so llama.cpp reuses its cache of it."""
    parts = [f"<|im_start|>{role}\n{content}<|im_end|>\n" for role, content in msgs]
    parts.append(f"<|im_start|>user\n{sentence}<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n")
    return "".join(parts)


def check_no_forbidden(prompt_text):
    low = prompt_text.lower()
    return [w for w in FORBIDDEN_WORDS if w in low]
