package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Which kept copy is the newest, how many stay, and what a copy may blank (24 Dec 2026, R3a-19, 38, 37, 12). */
class CopyRulesTest {
    private val day = DayMath.startOfDay(1_799_000_000_000L)
    private val hour = 3_600_000L

    @Test fun `the evening's copy of a day is newer than the one kept before that day's restore`() {
        val kept = CopyRules.madeAt(day + 14 * hour, day, day + 14 * hour)
        assertEquals(day + 18 * hour, CopyRules.madeAt(null, day, day + 18 * hour))
        assertEquals("kept first", listOf(day + 18 * hour, kept), listOf(kept, CopyRules.madeAt(null, day, day + 18 * hour)).sortedDescending())
        assertEquals("a file synced again a week later says nothing", day, CopyRules.madeAt(null, day, day + 170 * hour))
    }

    @Test fun `a book that shrank keeps its old copies until they are gone`() {
        assertEquals(30, CopyRules.keep(3, listOf(3, 2400, 2390), usual = 7))
        assertEquals(7, CopyRules.keep(1300, listOf(2400), usual = 7))
        assertEquals("the big ones have gone", 7, CopyRules.keep(40, listOf(3, 12, 40), usual = 7))
        assertEquals(7, CopyRules.keep(0, emptyList(), usual = 7))
        val counts = mapOf("2027-01-04.txt" to 12, "2027-01-05.txt" to 0)
        assertEquals(counts, CopyRules.readCounts(CopyRules.writeCounts(counts)))
        assertEquals(mapOf("a" to 1), CopyRules.readCounts("a\t1\nbroken\nb\tx\n"))
    }

    @Test fun `two namesakes here, one in the copy, never one number for both`() {
        fun who(uid: String) = ReattachMap.Who(uid, ReattachMap.partyKey("Kamran", "0300 1234567"))
        fun rows(vararg p: Pair<Long, ReattachMap.Who>) = ReattachMap.Rows(emptyMap(), p.toMap())
        val ids = ReattachMap.partyIds(rows(1L to who("u1"), 2L to who("u2")), rows(8L to who("u1")))
        assertEquals(8L, ids(1)); assertNull("his photo is set aside, not written over the other's", ids(2))
        val old = ReattachMap.partyIds(rows(1L to who("u1"), 2L to who("u2")), rows(8L to who("")))
        assertNull(old(1)); assertNull(old(2))
    }

    @Test fun `a copy from before the IBAN leaves it, another shop's copy does not`() {
        val dir = Files.createTempDirectory("rk-blank").toFile()
        try {
            fun shop(name: String, iban: String?, address: String?) = FileShopSettings(File(dir, "${Uid.next()}.properties")).apply {
                setBusinessName(name); setBankIban(iban); setBusinessAddress(address)
            }
            fun copyOf(s: ShopSettings) = BackupCodec.profileOf(BackupCodec.profileToJson(s).toString())
            val here = shop("Demo Feed", "PK00DEMO1", "Old Road")
            BackupCodec.restoreProfile(here, copyOf(shop("demo  feed", null, "New Road")))
            assertEquals("PK00DEMO1" to "New Road", here.bankIban() to here.businessAddress())
            // Another shop's book put here: its papers must not ask for payment into this one's account.
            BackupCodec.restoreProfile(here, copyOf(shop("Demo Seeds", null, null)))
            assertEquals("Demo Seeds", here.businessName()); assertNull(here.bankIban()); assertNull(here.businessAddress())
            val undone = shop("Demo Feed", "PK00DEMO1", null)
            BackupCodec.restoreProfile(undone, copyOf(shop("Demo Feed", null, null)), exact = true)
            assertNull("taken as it stood", undone.bankIban())
        } finally { dir.deleteRecursively() }
    }
}
