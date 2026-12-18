"""Helpers of the unit tests: an INVENTED exam (no real sentence, name or number) with every column of the exam spec, and a tiny config."""
import json
import tempfile
from pathlib import Path

import v2b_common as C

COLS = ["id", "text", "script", "expected_meaning", "expected_slots", "expected_action", "candidates", "risk", "writer", "family",
        "construction", "suite", "pair_id", "native_status", "split"]


def case(id, text, meaning, slots, action, suite, split="SEALED", script="roman", cand="-", construction="c1", family=None, pair="-"):
    return {"id": id, "text": text, "script": script, "expected_meaning": meaning, "expected_slots": slots, "expected_action": action,
            "candidates": cand, "risk": "HIGH", "writer": "W01", "family": family or "F" + id, "construction": construction, "suite": suite,
            "pair_id": pair, "native_status": "-", "split": split}


def invented_exam():
    """12 invented cases over the five suites (names Zeeshan, Rabia, Qadir are not in any real book)."""
    return [
        case("A1", "Zeeshan ne 7300 diye", "entry_got", "party:Zeeshan;amount:7300;side:IN", "ANSWER", "DIRECTION40", pair="PR01", construction="ne_past"),
        case("A2", "Zeeshan ko 7300 diye", "entry_gave", "party:Zeeshan;amount:7300;side:OUT", "ANSWER", "DIRECTION40", pair="PR01", construction="ko_past"),
        case("B1", "Rabia ka hisaab batao", "party_balance", "party:Rabia", "ANSWER", "PARAPHRASE100"),
        case("B2", "Rabia ke kitne paise baqaya hain", "party_balance", "party:Rabia", "ANSWER", "PARAPHRASE100"),
        case("C1", "Qadir ka 4100", "-", "party:Qadir;amount:4100;side:NONE", "CLARIFY", "AMBIG40", cand="entry_got|entry_gave"),
        case("C2", "Qadir ke naam 4100 likh do", "-", "party:Qadir;amount:4100;side:NONE", "CLARIFY", "AMBIG40", cand="entry_got|entry_gave"),
        case("D1", "kal baarish hogi kya", "-", "-", "UNSUPPORTED", "OOS40"),
        case("D2", "mujhe cake banana sikhao", "-", "-", "UNSUPPORTED", "OOS40"),
        case("E1", "Rabia ne 900 diye", "entry_got", "party:Rabia;amount:900;side:IN", "ANSWER", "OWNER160", split=""),
        case("E2", "Qadir ko 650 diye", "entry_gave", "party:Qadir;amount:650;side:OUT", "ANSWER", "OWNER160", split=""),
        case("F1", "Zeeshan ka balance", "party_balance", "party:Zeeshan", "ANSWER", "PARAPHRASE100", split="DEV"),
        case("F2", "aaj ka mausam", "-", "-", "UNSUPPORTED", "OOS40", split="DEV"),
    ]


def write_exam(path, cases=None):
    C.write_tsv(path, COLS, cases or invented_exam())


def tmpdir():
    return tempfile.TemporaryDirectory()
