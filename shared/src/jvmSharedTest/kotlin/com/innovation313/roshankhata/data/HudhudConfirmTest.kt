package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pure core of Hudhud's confirmed-action door (D66, D67, D76): it decides and records, never writes. */
class HudhudConfirmTest {

    private val t0 = 1_780_000_000_000L
    private val day = 24L * 60L * 60L * 1000L

    private fun p(
        kind: ActionKind = ActionKind.ENTRY_CANCEL,
        subject: Long = 42L,
        detail: String = "Cancel RK-000042, Rs 500, Aslam?",
        before: String = "live",
        after: String = "cancelled",
        createdAt: Long = t0,
    ) = Proposal(kind, subject, detail, before, after, createdAt)

    // ---- fingerprint ----

    @Test
    fun fingerprintIsStableAndSixteenHexDigits() {
        val a = HudhudConfirm.fingerprint(p())
        assertEquals(a, HudhudConfirm.fingerprint(p()))
        assertEquals(16, a.length)
        assertTrue(a.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun fingerprintChangesWithEveryBoundField() {
        val base = HudhudConfirm.fingerprint(p())
        assertNotEquals(base, HudhudConfirm.fingerprint(p(kind = ActionKind.ENTRY_AMOUNT)))
        assertNotEquals(base, HudhudConfirm.fingerprint(p(subject = 43L)))
        assertNotEquals(base, HudhudConfirm.fingerprint(p(before = "live ")))
        assertNotEquals(base, HudhudConfirm.fingerprint(p(after = "Cancelled")))
        // a character moved from before to after is a different change
        assertNotEquals(
            HudhudConfirm.fingerprint(p(before = "ab", after = "c")),
            HudhudConfirm.fingerprint(p(before = "a", after = "bc")),
        )
        // every kind gives its own fingerprint
        val all = ActionKind.values().map { HudhudConfirm.fingerprint(p(kind = it)) }.toSet()
        assertEquals(ActionKind.values().size, all.size)
    }

    @Test
    fun fingerprintIgnoresDetailAndCreatedAt() {
        val base = HudhudConfirm.fingerprint(p())
        assertEquals(base, HudhudConfirm.fingerprint(p(detail = "yeh entry cancel karein?")))
        assertEquals(base, HudhudConfirm.fingerprint(p(createdAt = t0 + 99_999L)))
    }

    @Test
    fun fingerprintReadsNonLatinText() {
        val urdu = HudhudConfirm.fingerprint(p(before = "ریٹ ۵۰۰", after = "ریٹ ۶۰۰"))
        assertEquals(urdu, HudhudConfirm.fingerprint(p(before = "ریٹ ۵۰۰", after = "ریٹ ۶۰۰")))
        assertNotEquals(urdu, HudhudConfirm.fingerprint(p(before = "ریٹ ۵۰۰", after = "ریٹ ۷۰۰")))
    }

    // ---- check ----

    @Test
    fun aFreshUnchangedProposalIsOk() {
        assertSame(HudhudConfirm.Verdict.Ok, HudhudConfirm.check(p(), p(), t0 + 1_000L, emptySet(), true))
    }

    @Test
    fun expiresAtExactlyTheTtlNotOneMillisecondBefore() {
        val ttl = HudhudConfirm.TTL_MILLIS
        assertEquals(5L * 60L * 1000L, ttl)
        assertSame(HudhudConfirm.Verdict.Ok, HudhudConfirm.check(p(), p(), t0 + ttl - 1, emptySet(), true))
        assertSame(HudhudConfirm.Verdict.Expired, HudhudConfirm.check(p(), p(), t0 + ttl, emptySet(), true))
        assertSame(HudhudConfirm.Verdict.Expired, HudhudConfirm.check(p(), p(), t0 + ttl + 1, emptySet(), true))
    }

    @Test
    fun aClockThatWentBackIsExpiredNotOk() {
        assertSame(HudhudConfirm.Verdict.Expired, HudhudConfirm.check(p(), p(), t0 - 1, emptySet(), true))
    }

    @Test
    fun aChangedPayloadNeedsANewTap() {
        val shown = p()
        assertSame(HudhudConfirm.Verdict.Changed,
            HudhudConfirm.check(shown, p(subject = 43L), t0 + 1, emptySet(), true))
        assertSame(HudhudConfirm.Verdict.Changed,
            HudhudConfirm.check(shown, p(after = "moved"), t0 + 1, emptySet(), true))
        assertSame(HudhudConfirm.Verdict.Changed,
            HudhudConfirm.check(shown, p(kind = ActionKind.ENTRY_MOVE), t0 + 1, emptySet(), true))
        // only the words differ: the same change
        assertSame(HudhudConfirm.Verdict.Ok,
            HudhudConfirm.check(shown, p(detail = "other words"), t0 + 1, emptySet(), true))
    }

    @Test
    fun aDoubleTapChangesNothingTwice() {
        val applied = setOf(HudhudConfirm.fingerprint(p()))
        assertSame(HudhudConfirm.Verdict.Duplicate, HudhudConfirm.check(p(), p(), t0 + 1, applied, true))
        // another change is not caught by it
        assertSame(HudhudConfirm.Verdict.Ok,
            HudhudConfirm.check(p(subject = 7L), p(subject = 7L), t0 + 1, applied, true))
    }

    @Test
    fun theKillSwitchIsCheckedFirst() {
        val applied = setOf(HudhudConfirm.fingerprint(p()))
        assertSame(HudhudConfirm.Verdict.Off, HudhudConfirm.check(p(), p(), t0 + 1, emptySet(), false))
        assertSame(HudhudConfirm.Verdict.Off, HudhudConfirm.check(p(), p(subject = 9L), t0 + 1, emptySet(), false))
        assertSame(HudhudConfirm.Verdict.Off, HudhudConfirm.check(p(), p(), t0 + 1, applied, false))
        assertSame(HudhudConfirm.Verdict.Off,
            HudhudConfirm.check(p(), p(), t0 + HudhudConfirm.TTL_MILLIS * 3, emptySet(), false))
    }

    // ---- read back ----

    @Test
    fun readBackSaysDoneOnlyWhenTheBookShowsIt() {
        assertSame(HudhudConfirm.ReadBack.Done, HudhudConfirm.readBack("cancelled", "cancelled"))
        assertSame(HudhudConfirm.ReadBack.Done, HudhudConfirm.readBack(" Rs 600 ", "Rs 600\n"))
        assertSame(HudhudConfirm.ReadBack.NotSure, HudhudConfirm.readBack("cancelled", null))
        assertSame(HudhudConfirm.ReadBack.NotSure, HudhudConfirm.readBack("cancelled", "live"))
        assertSame(HudhudConfirm.ReadBack.NotSure, HudhudConfirm.readBack("Rs 600", "rs 600"))
        assertSame(HudhudConfirm.ReadBack.NotSure, HudhudConfirm.readBack("", ""))
        assertSame(HudhudConfirm.ReadBack.NotSure, HudhudConfirm.readBack("  ", "  "))
        assertSame(HudhudConfirm.ReadBack.NotSure, HudhudConfirm.readBack("Rs 600", ""))
    }

    // ---- the change list ----

    private fun c(at: Long, summary: String = "Cancelled RK-000042", subject: Long = 42L,
                  kind: ActionKind = ActionKind.ENTRY_CANCEL,
                  outcome: HudhudConfirm.ReadBack = HudhudConfirm.ReadBack.Done) =
        HudhudConfirm.Change(at, kind, subject, summary, outcome)

    @Test
    fun theLogRoundTripsAwkwardText() {
        val log = listOf(
            c(t0, "line one\nline two"),
            c(t0 + 1, "a|b||c", subject = -5L, kind = ActionKind.RATE_CHANGE),
            c(t0 + 2, "tab\there\r\nand back\\slash \\n literal", kind = ActionKind.SETTING,
                outcome = HudhudConfirm.ReadBack.NotSure),
            c(t0 + 3, "ریٹ ۵۰۰ سے ۶۰۰ — असलम 😀", kind = ActionKind.STOCK_FIX),
            c(t0 + 4, "", kind = ActionKind.ENTRY_MOVE),
            c(t0 + 5, "\\", kind = ActionKind.ENTRY_AMOUNT),
        )
        val text = HudhudConfirm.encodeLog(log)
        assertEquals(log.size, text.count { it == '\n' })
        assertEquals(log, HudhudConfirm.decodeLog(text))
    }

    @Test
    fun malformedLinesAreSkippedAndNothingThrows() {
        val good = HudhudConfirm.encodeLog(listOf(c(t0, "kept")))
        val text = listOf(
            "",
            "garbage",
            "1|x|ENTRY_CANCEL|42|D|bad time",
            "1|$t0|NOT_A_KIND|42|D|bad kind",
            "1|$t0|ENTRY_CANCEL|y|D|bad subject",
            "1|$t0|ENTRY_CANCEL|42|Q|bad outcome",
            "2|$t0|ENTRY_CANCEL|42|D|other version",
            "1|$t0|ENTRY_CANCEL|42|D",
            "1|$t0|ENTRY_CANCEL|42|D|extra|field",
            "1|$t0|ENTRY_CANCEL|42|D|bad escape \\x",
            "1|$t0|ENTRY_CANCEL|42|D|cut escape \\",
        ).joinToString("\n") + "\n" + good + "\u0000\u0000|||\n"
        assertEquals(listOf(c(t0, "kept")), HudhudConfirm.decodeLog(text))
        assertEquals(emptyList<HudhudConfirm.Change>(), HudhudConfirm.decodeLog(null))
        assertEquals(emptyList<HudhudConfirm.Change>(), HudhudConfirm.decodeLog(""))
        // Windows line ends are read too
        assertEquals(listOf(c(t0, "kept")), HudhudConfirm.decodeLog(good.replace("\n", "\r\n")))
    }

    @Test
    fun keepAddsNewestLastAndDropsWhatIsOlderThanNinetyDays() {
        val now = t0 + 100L * day
        val old = c(now - 90L * day - 1, "too old")
        val edge = c(now - 90L * day, "exactly ninety days")
        val mid = c(now - 10L * day, "ten days")
        val kept = HudhudConfirm.keep(listOf(mid, old, edge), c(now, "new"), now)
        assertEquals(listOf("exactly ninety days", "ten days", "new"), kept.map { it.summary })
    }

    @Test
    fun keepHoldsAtMostTwoHundredDroppingTheOldest() {
        val now = t0
        var log = emptyList<HudhudConfirm.Change>()
        for (i in 0 until 250) log = HudhudConfirm.keep(log, c(now - 250L + i, "n$i"), now)
        assertEquals(HudhudConfirm.KEEP_MAX, log.size)
        assertEquals(200, log.size)
        assertEquals("n50", log.first().summary)
        assertEquals("n249", log.last().summary)
        // the list survives its own round trip at the cap
        assertEquals(log, HudhudConfirm.decodeLog(HudhudConfirm.encodeLog(log)))
    }
}
