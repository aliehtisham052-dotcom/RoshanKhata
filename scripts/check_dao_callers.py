#!/usr/bin/env python3
"""No KhataDao method may sit there with nothing calling it (H1-10, the coverage audit of 22 Dec 2026).

A DAO method only its own test calls is worse than an unused one: the test is green and the screen does something else.
This reads names, it does not compile. A method is LIVE when code outside KhataDao.kt, the generated ViewerDao.kt and the
tests calls `.name(` or `::name`, or when a live method's body in KhataDao.kt calls it. UNUSED is the list of 22 Dec 2026
and may only get shorter: a new dead method fails, and so does a name here that is live again or gone.

    python3 -I scripts/check_dao_callers.py              # the check
    python3 -I scripts/check_dao_callers.py --list       # every method nothing calls
    python3 -I scripts/check_dao_callers.py --self-test  # planted faults
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DAO = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt"
PRODUCT = ("app/src/main", "app/src/devtools", "shared/src/jvmSharedMain", "shared/src/androidMain",
           "shared/src/desktopMain", "desktop/src/main")
UNUSED = {
    "adjustedPerProduct", "allAuditForBackup", "allEntriesForBackup", "allEntryItemsForBackup", "auditInOrder",
    "cashExpenseOnce", "cashIncomeOnce", "cashbookTotalBetween", "findByBatch", "givenBetween", "highestInvoiceNumber",
    "lastPurchaseRate", "latestAudit", "latestSeal", "observeCashEntries", "observeHeldCount",
    "observeInvoiceCount", "observeInvoicePage", "observeInvoicePageWithLines", "observeReturns", "observeSales",
    "purgeOldEntries", "purgeOldEntryRows", "purgeOldParties", "purgeOldPartyRows", "receivedBetween", "sealById",
    "soldPerProduct", "totalInvoiceCount", "walkInReturnedLinesBetween", "walkInReturnedPerProduct", "walkInSoldLinesBetween",
    "walkInSoldPerProduct",
}
# findByBatch, purgeOldPartyRows and the two walkIn...LinesBetween joined the list as the 22 Dec batches were merged: the money
# batch replaced them (traceBatch, purgeParty, the one profit rule). Take them out with their tests in the next round.
FUN = re.compile(r"(?m)^    (?:(?:abstract|protected|internal|private|override|open|suspend)\s+)*fun\s+(?:<[^>]+>\s*)?(\w+)\s*\(")


def strip(text):
    """Block and whole-line comments blanked, line numbers kept. A trailing // stays only after code with a string."""
    text = re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), text, flags=re.S)
    return re.sub(r"(?m)^\s*//.*$", "", text)


def dead(dao_text, others):
    """The method names of the DAO source that nothing live reaches; [others] are the product's other sources."""
    code = strip(dao_text)
    found = [(m.group(1), m.start()) for m in FUN.finditer(code)]
    names = {n for n, _ in found}
    if not names:
        raise SystemExit("check_dao_callers: found no method in the DAO; the reader is broken")
    bodies = {}
    for (name, at), (_, end) in zip(found, found[1:] + [("", len(code))]):
        bodies[name] = bodies.get(name, "") + code[at:end]
    word = re.compile(r"(?<!\w)(\w+)(?=\s*[({])|::(\w+)")
    calls = {n: {a or b for a, b in word.findall(b)} & names - {n} for n, b in bodies.items()}
    outside = re.compile(r"(?:\.|::)\s*(\w+)")
    live = set()
    for text in others:
        live |= names & set(outside.findall(strip(text)))
    queue = list(live)
    while queue:
        for n in calls[queue.pop()] - live:
            live.add(n)
            queue.append(n)
    return names - live


def problems(gone, listed, names_in_dao):
    out = [f"{n}: nothing calls this KhataDao method. Call it, or delete it with its test." for n in sorted(gone - listed)]
    for n in sorted(listed - gone):
        why = "is called now" if n in names_in_dao else "is gone from KhataDao"
        out.append(f"{n} {why}: take it off UNUSED in scripts/check_dao_callers.py.")
    return out


def self_test():
    dao = """interface KhataDao {
    /** used() is named in a comment only */
    suspend fun used(id: Long)
    suspend fun inner(id: Long)
    suspend fun outer(id: Long) { inner(id) }
    suspend fun lost(id: Long)
    suspend fun chain(id: Long) { lost(id) }
}"""
    assert dead(dao, ["x.used(1); dao.outer(2)"]) == {"lost", "chain"}
    assert dead(dao, ["dao.outer(2)\n// dao.used(1)\n/* dao.chain(1) */"]) == {"used", "lost", "chain"}
    assert dead(dao, ["run(dao::chain); dao.used(1); dao.outer(2)"]) == set()
    names = {"used", "lost"}
    assert problems({"lost"}, {"lost"}, names) == []
    assert problems({"lost"}, set(), names)[0].startswith("lost: nothing calls")
    assert "is called now" in problems(set(), {"used"}, names)[0]
    assert "is gone" in problems(set(), {"old"}, names)[0]
    print("check_dao_callers self-test OK")


def main():
    if "--self-test" in sys.argv:
        return self_test()
    dao_text = (ROOT / DAO).read_text(encoding="utf-8")
    others = [p.read_text(encoding="utf-8") for d in PRODUCT for p in sorted((ROOT / d).rglob("*.kt"))
              if p.name not in ("KhataDao.kt", "ViewerDao.kt")]
    gone = dead(dao_text, others)
    if "--list" in sys.argv:
        print("\n".join(sorted(gone)))
        return
    bad = problems(gone, UNUSED, {m.group(1) for m in FUN.finditer(strip(dao_text))})
    if bad:
        print("\n".join(bad))
        sys.exit(1)
    print(f"DAO callers OK: {len(UNUSED)} methods without a caller, none new.")


if __name__ == "__main__":
    main()
