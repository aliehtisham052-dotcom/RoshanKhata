#!/usr/bin/env python3
"""Khata Lab's hooks in the assistant's sheet, put into a COPY of the app's sources at build time (w23/wp22_LAB.md).

    python3 app/src/lab/tools/patch_sheet.py app/src/main/java OUT

OUT gets every source file as it is, and ui/HudhudSheet.kt with the lines below added. The files in the repository are never changed, so
the app that goes to people holds nothing of the lab. Each anchor must stand in the sheet exactly once: when the sheet was changed
there, the lab build stops here and says which, instead of building a lab that asks nobody.
"""
import shutil
import sys
from pathlib import Path

SHEET = "com/innovation313/roshankhata/ui/HudhudSheet.kt"
LAB = "com.innovation313.roshankhata.lab."
HOOKS = [  # (anchor, what stands in its place)
    ("com.innovation313.roshankhata.data.HudhudAliasRead.read(candidates, names, topics, language, products, staff, state, aliases)",
     LAB + "LabReader.read(ctx, candidates, names, topics, language, products, staff, state, aliases)"),
    ("HudhudBook.answerCard(ctx, dao, ask, known)", LAB + "LabReader.card(ctx, ask, HudhudBook.answerCard(ctx, dao, ask, known))"),
    ("        private fun stopJob(why: Int) {\n", "        private fun stopJob(why: Int) {\n            " + LAB + "LabReader.stop()\n"),
    ("                offerCheck(result.heard, result.ask, given, input)\n",
     "                offerCheck(result.heard, result.ask, given, input)\n                " + LAB +
     "LabStrip.after(result.answer, result.ask, input == CheckLog.Input.VOICE || input == CheckLog.Input.TYPED)\n"),
    ("            host.lifecycle.addObserver(lifeWatch)\n",
     "            host.lifecycle.addObserver(lifeWatch)\n            " + LAB + "LabStrip.attach(host, view) { words, ask -> chip(words, ask) }\n"),
    ("            closed = true\n", "            closed = true\n            " + LAB + "LabStrip.detach(host)\n"),
]


def patched(text):
    for old, new in HOOKS:
        if text.count(old) != 1:
            raise SystemExit(f"HudhudSheet.kt changed: this stands in it {text.count(old)} times, not once: {old.strip()[:90]}")
        text = text.replace(old, new)
    return text


if __name__ == "__main__":
    src, out = Path(sys.argv[1]), Path(sys.argv[2])
    shutil.rmtree(out, ignore_errors=True)
    shutil.copytree(src, out)
    (out / SHEET).write_text(patched((src / SHEET).read_text(encoding="utf-8")), encoding="utf-8")
    print(f"khata lab: {len(HOOKS)} hooks in the copied sheet")
