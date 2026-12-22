#!/usr/bin/env python3
"""No new "24 hours x N" arithmetic where a calendar day is meant (H3, the clock audit of 22 Dec 2026).

A day is not 24 hours: a clock change makes one of 23 or 25, "yesterday 11 pm" is 10 hours ago, and "now + 60 x 24 h"
ends in the middle of the sixtieth day. The shared rules are DayMath, DaySpans, MonthWindow and ExpiryWindow. Time that
truly passed (a retry, a file's age) may be counted in hours: say so in a comment on the line, `// 24 h on purpose`.

LINES is what each file had on 22 Dec 2026. It may only go down: a file with more lines than listed fails.

    python3 -I scripts/check_day_arithmetic.py [--root DIR]   # the check
    python3 -I scripts/check_day_arithmetic.py --list         # today's lines, to renew LINES after a batch lowered them
    python3 -I scripts/check_day_arithmetic.py --self-test
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
PRODUCT = ("app/src/main", "shared/src/jvmSharedMain", "shared/src/androidMain", "shared/src/desktopMain", "desktop/src/main")
DAY = re.compile(r"\b24L?\s*\*\s*60L?\s*\*\s*60|\b60L?\s*\*\s*60L?\s*\*\s*(?:1_?000L?\s*\*\s*)?24|\b86_?400(?:_?000)?L?\b|TimeUnit\.DAYS|/\s*DAY(?:_MS)?\b")
PURPOSE = "24 h on purpose"
LINES = {
    "app/src/main/java/AutomationWorker.kt": 1,
    "app/src/main/java/CashFlowActivity.kt": 1,
    "app/src/main/java/CounterSaleActivity.kt": 2,
    "app/src/main/java/KhataActivity.kt": 1,
    "app/src/main/java/PaymentVoice.kt": 1,
    "app/src/main/java/ReportActivity.kt": 1,
    "app/src/main/java/SalesReportActivity.kt": 2,
    "app/src/main/java/SchemesActivity.kt": 1,
    "app/src/main/java/data/BackupAge.kt": 1,
    "app/src/main/java/data/BackupReminder.kt": 1,
    "app/src/main/java/data/CrashLog.kt": 1,
    "app/src/main/java/data/HomeAlerts.kt": 2,
    "app/src/main/java/data/InspectorReport.kt": 1,
    "app/src/main/java/data/LiveRunner.kt": 1,
    "app/src/main/java/data/SyncLog.kt": 1,
    "app/src/main/java/data/UsageLog.kt": 1,
    "app/src/main/java/ui/AppRating.kt": 2,
    "app/src/main/java/ui/FollowUpAdapter.kt": 1,
    "app/src/main/java/ui/PermissionAsk.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/Aging.kt": 2,
    "shared/src/jvmSharedMain/kotlin/data/AnswerAdvisor.kt": 4,
    "shared/src/jvmSharedMain/kotlin/data/AnswerBook.kt": 2,
    "shared/src/jvmSharedMain/kotlin/data/AnswerFacts.kt": 2,
    "shared/src/jvmSharedMain/kotlin/data/Automations.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/BigBookProbe.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/BigBookSeed.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/BookSeals.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/CashFlow.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/CustomerLink.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/DayClose.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/DayMath.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/ExpiryWindow.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/HudhudAlias.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/HudhudRanks.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/HudhudSendLog.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/KhataDao.kt": 2,
    "shared/src/jvmSharedMain/kotlin/data/Lapsed.kt": 3,
    "shared/src/jvmSharedMain/kotlin/data/LiveCloud.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/LiveSync.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/PaymentNotice.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/PaymentRadar.kt": 3,
    "shared/src/jvmSharedMain/kotlin/data/RecycleBinRule.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/ReminderLadder.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/Rfc3161.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/SalesReport.kt": 2,
    "shared/src/jvmSharedMain/kotlin/data/SeasonBook.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/SeasonWindow.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/StockCover.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/SupplierBill.kt": 2,
    "shared/src/jvmSharedMain/kotlin/data/SupplierRates.kt": 1,
    "shared/src/jvmSharedMain/kotlin/data/Waris.kt": 1,
    "shared/src/jvmSharedMain/kotlin/screens/ShiftScreen.kt": 1,
    "desktop/src/main/kotlin/desktop/CashFlowPane.kt": 1,
    "desktop/src/main/kotlin/desktop/CounterSalePane.kt": 1,
    "desktop/src/main/kotlin/desktop/DailyCopies.kt": 1,
    "desktop/src/main/kotlin/desktop/FollowUpPane.kt": 1,
    "desktop/src/main/kotlin/desktop/KhataList.kt": 1,
    "desktop/src/main/kotlin/desktop/Main.kt": 4,
    "desktop/src/main/kotlin/desktop/Reminders.kt": 1,
    "desktop/src/main/kotlin/desktop/SchemesPane.kt": 1,
    "desktop/src/main/kotlin/desktop/Shell.kt": 1,
    "desktop/src/main/kotlin/desktop/StockPane.kt": 1,
    "desktop/src/main/kotlin/desktop/UpdateCheck.kt": 1,
    "desktop/src/main/kotlin/desktop/UsageCounts.kt": 1,
    "desktop/src/main/kotlin/desktop/invoice/InspectorReport.kt": 1,
}


def code_lines(text):
    text = re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), text, flags=re.S)
    return [(n, l) for n, l in enumerate(text.split("\n"), 1) if not l.strip().startswith("//")]


def hits(text):
    return [n for n, l in code_lines(text) if PURPOSE not in l and DAY.search(l.split(" //")[0])]


def key(path, root):
    """The path without the package folders every file shares."""
    return path.relative_to(root).as_posix().replace("com/innovation313/roshankhata/", "")


def found(root):
    return {key(p, root): h for d in PRODUCT for p in sorted((root / d).rglob("*.kt")) if (h := hits(p.read_text(encoding="utf-8")))}


def problems(now, allowed):
    return [f"{f}: {len(h)} lines count days as 24 hours (lines {', '.join(map(str, h))}), {allowed.get(f, 0)} were there. "
            f"Use DayMath, DaySpans, MonthWindow or ExpiryWindow; for time that truly passed write // {PURPOSE}."
            for f, h in sorted(now.items()) if len(h) > allowed.get(f, 0)]


def self_test():
    text = "val a = 3 * 24L * 60 * 60 * 1000\n// 24 * 60 * 60\n/* 86_400_000 */\nval b = 86_400_000L // 24 h on purpose\nval c = gap / DAY\nval d = 1864000"
    assert hits(text) == [1, 5], hits(text)
    assert hits("x / DAYS_SHOWN") == []
    assert hits("60 * 60 * 1000 * 24") == [1]
    assert problems({"a.kt": [1, 5]}, {"a.kt": 2}) == []
    assert problems({"a.kt": [1, 5]}, {"a.kt": 1}) and problems({"new.kt": [9]}, {})
    print("check_day_arithmetic self-test OK")


def main():
    args = sys.argv[1:]
    if "--self-test" in args:
        return self_test()
    root = pathlib.Path(args[args.index("--root") + 1]).resolve() if "--root" in args else ROOT
    now = found(root)
    if not now:
        raise SystemExit("check_day_arithmetic: found nothing at all; the reader is broken")
    if "--list" in args:
        print("\n".join(f'    "{f}": {len(h)},' for f, h in now.items()))
        return
    bad = problems(now, LINES)
    if bad:
        print("\n".join(bad))
        sys.exit(1)
    print(f"day arithmetic OK: {sum(map(len, now.values()))} lines in {len(now)} files, none new.")


if __name__ == "__main__":
    main()
