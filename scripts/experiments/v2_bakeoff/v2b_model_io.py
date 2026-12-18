"""What the language model is asked to write and how its answer is checked (contender 2). Standard library only.

The model must answer with ONE json object (a grammar forces the shape, so the reply cannot be anything else):

  {"meaning": <a label of the label map or "none">, "action": "ANSWER"|"CLARIFY"|"UNSUPPORTED", "side": "OUT"|"IN"|"NONE",
   "slots": [{"role": "party"|"item"|"amount"|"date", "text": <words copied from the sentence>}], "confidence": "high"|"medium"|"low"}

`grammar_gbnf(labels)` is the llama.cpp grammar for it; `json_schema(labels)` is the same shape as a json schema (documentation and
tests). `parse_model_output` turns the raw text into one prediction row and says whether the output was valid.
"""
import json

from v2b_common import (ACTIONS, MEANING_SIDE, NONE_MEANING, OPPOSITE, SIDES, SLOT_ROLES, make_prediction)

NONE_WORD = "none"
CONFIDENCE_WORDS = ("high", "medium", "low")


def json_schema(labels):
    return {
        "type": "object",
        "properties": {
            "meaning": {"enum": list(labels) + [NONE_WORD]},
            "action": {"enum": list(ACTIONS)},
            "side": {"enum": list(SIDES)},
            "slots": {"type": "array", "items": {"type": "object", "properties": {
                "role": {"enum": list(SLOT_ROLES)}, "text": {"type": "string"}}, "required": ["role", "text"]}},
            "confidence": {"enum": list(CONFIDENCE_WORDS)},
        },
        "required": ["meaning", "action", "side", "slots", "confidence"],
    }


def _alt(words):
    return " | ".join('"%s"' % w for w in words)


def grammar_gbnf(labels):
    """GBNF grammar (llama.cpp) of the answer. Keys come in a fixed order; whitespace is at most one space, so the model cannot
    stall in blanks; a string is any run of characters but a quote or a backslash, or an escaped character."""
    return "\n".join([
        'root ::= "{" ws "\\"meaning\\":" ws meaning "," ws "\\"action\\":" ws action "," ws "\\"side\\":" ws side "," ws '
        '"\\"slots\\":" ws slots "," ws "\\"confidence\\":" ws conf ws "}"',
        'meaning ::= "\\"" (%s) "\\""' % _alt(list(labels) + [NONE_WORD]),
        'action ::= "\\"" (%s) "\\""' % _alt(ACTIONS),
        'side ::= "\\"" (%s) "\\""' % _alt(SIDES),
        'conf ::= "\\"" (%s) "\\""' % _alt(CONFIDENCE_WORDS),
        'role ::= "\\"" (%s) "\\""' % _alt(SLOT_ROLES),
        'slots ::= "[" ws (slot (ws "," ws slot)*)? ws "]"',
        'slot ::= "{" ws "\\"role\\":" ws role "," ws "\\"text\\":" ws string ws "}"',
        'string ::= "\\"" ([^"\\\\\\x00-\\x1f] | "\\\\" ["\\\\/bfnrt])* "\\""',
        'ws ::= " "?',
        "",
    ])


def render_answer(meaning, action, side, slots, confidence="high"):
    """The exact json text the model is taught to write (used for the few-shot examples and by the fake model)."""
    return json.dumps({"meaning": meaning or NONE_WORD, "action": action, "side": side,
                       "slots": [{"role": r, "text": t} for r, t in slots], "confidence": confidence}, ensure_ascii=False)


def parse_model_output(case_id, raw, labels, confidence_map, guard_side_conflict=True, latency_ms=""):
    """(prediction row, valid). Never raises: anything wrong gives the safe fallback (UNSUPPORTED, no meaning, valid 0).

    Checks: well formed json; every enum value allowed; slot texts are strings. A reply that says ANSWER with meaning "none" is
    invalid. With guard_side_conflict a money meaning whose own side differs from the side the model wrote (entry_gave with side IN)
    is turned into CLARIFY: the sentence was read two ways, so the app asks (note side_conflict)."""
    bad = lambda note: (make_prediction(case_id, NONE_MEANING, (), "UNSUPPORTED", 0.0, latency_ms, 0, note), False)
    try:
        d = json.loads(raw)
    except (TypeError, ValueError):
        return bad("not_json")
    if not isinstance(d, dict):
        return bad("not_object")
    meaning, action, side, slots, conf = (d.get(k) for k in ("meaning", "action", "side", "slots", "confidence"))
    if meaning != NONE_WORD and meaning not in labels:
        return bad("bad_meaning")
    if action not in ACTIONS:
        return bad("bad_action")
    if side not in SIDES:
        return bad("bad_side")
    if conf not in confidence_map:
        return bad("bad_confidence")
    if not isinstance(slots, list):
        return bad("bad_slots")
    out_slots = []
    for s in slots:
        if not (isinstance(s, dict) and s.get("role") in SLOT_ROLES and isinstance(s.get("text"), str)):
            return bad("bad_slot")
        if s["text"].strip():
            out_slots.append((s["role"], " ".join(s["text"].split())))
    if action == "ANSWER" and meaning == NONE_WORD:
        return bad("answer_without_meaning")
    meaning_out = NONE_MEANING if meaning == NONE_WORD else meaning
    note = ""
    own = MEANING_SIDE.get(meaning_out)
    if guard_side_conflict and action == "ANSWER" and own in OPPOSITE and side in OPPOSITE and own != side:
        action, note = "CLARIFY", "side_conflict"
    out_slots.append(("side", side))
    return make_prediction(case_id, meaning_out, out_slots, action, confidence_map[conf], latency_ms, 1, note), True
