package com.innovation313.roshankhata.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Reminder history and the card, poster, price-list and invoice choices travel in the owner's own backup (RK-030, 22 Dec 2026). */
class ShopHabitsBackupTest {

    /** A phone's settings, as [PhoneHabits] gives them. */
    private class PhoneLike(private val own: FileShopSettings, var kept: ShopHabits?) : ShopSettings by own {
        override fun habits() = kept ?: ShopHabits()
        override fun setHabits(habits: ShopHabits) { kept = habits }
    }

    private val history = ShopHabits(mapOf(
        ShopHabits.LADDER to mapOf("7" to "s:2,1794000000000,1795000000000,500.0"),
        ShopHabits.SENT to mapOf("marks" to "s:7,PDF,1795000000000"),
        "invoice_feature_settings" to mapOf("tax_enabled" to "b:false"),
        "biz_card" to mapOf("template" to "i:4", "show_logo" to "b:false", "owner" to "s:Kamran"),
        "poster" to mapOf("as_video" to "b:false", "lang_#" to "s:ur")
    ))

    private suspend fun export(dao: KhataDao, s: ShopSettings, secrets: Boolean) =
        java.io.StringWriter().also { BackupCodec.exportTo(dao, "Demo Shop", BackupCodec.profileToJson(s), it, secrets = secrets) }.toString()

    @Test
    fun `out and back the same, and never in a copy for a helper or an heir`() = moneyBook { dao, _ ->
        val dir = Files.createTempDirectory("rk-habits").toFile()
        try {
            val old = PhoneLike(FileShopSettings(File(dir, "shop.properties")), history)
            val profile = BackupCodec.profileToJson(old)
            val text = export(dao, old, secrets = true)
            val new = PhoneLike(FileShopSettings(File(dir, "shop_b3.properties")), null)
            BackupCodec.restoreProfile(new, BackupCodec.parseText(text).second!!.businessProfile!!)
            assertEquals(history, new.kept)
            val helper = export(dao, old, secrets = false)
            assertFalse(helper.contains("habits") || helper.contains("Kamran"))
            assertTrue("the shop's own profile is as it was", profile.has("habits"))
            new.kept = null
            BackupCodec.restoreProfile(new, BackupCodec.parseText(helper).second!!.businessProfile!!)
            assertNull("nothing said, nothing changed", new.kept)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun `the computer keeps the reminder steps and leaves the phone's choices alone`() {
        val dir = Files.createTempDirectory("rk-habits").toFile()
        try {
            val one = FileShopSettings(File(dir, "shop.properties")); val three = FileShopSettings(File(dir, "shop_b3.properties"))
            assertEquals(ShopHabits(), one.habits())
            three.setHabits(history)
            assertTrue(File(dir, "reminders_b3.properties").exists())
            assertFalse(File(dir, "reminders_b1.properties").exists())
            assertEquals(mapOf(ShopHabits.LADDER to history.files.getValue(ShopHabits.LADDER)), three.habits().files)
            // The phone's book pulled again: a reminder sent from here since is not taken back, a later one from there comes.
            val later = "s:" + ReminderLadder.encode(ReminderLadder.State(3, 1_700_000_000_000L, 1_796_000_000_000L, 400.0))
            three.setHabits(ShopHabits(mapOf(ShopHabits.LADDER to mapOf("7" to later, "8" to later))))
            three.setHabits(history)
            assertEquals(mapOf("7" to later, "8" to later), three.habits().files[ShopHabits.LADDER])
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun `a shop finds its own keys under another number, and no path or strange value travels`() {
        assertEquals("fields_#", ShopHabits.carried("fields_1", 1))
        assertEquals("as_video", ShopHabits.carried("as_video", 1))
        assertNull(ShopHabits.carried("fields_11", 1))
        assertNull(ShopHabits.carried("fields_1", 3))
        assertEquals("fields_3", ShopHabits.back("fields_#", 3))
        assertNull(ShopHabits.encode("/data/user/0/pic.jpg"))
        assertNull(ShopHabits.encode("content://media/1"))
        assertNull(ShopHabits.encode(1.5f))
        for (v in listOf<Any>(true, 5, 5L, "s:x")) assertEquals(v, ShopHabits.decode(ShopHabits.encode(v)!!))
        val read = ShopHabits.of(JSONObject("""{"biz_card":{"a":"b:maybe","b":5,"c":"i:7"},"backup_password":{"x":"s:y"}}"""))!!
        assertEquals(mapOf("biz_card" to mapOf("c" to "i:7")), read.files)
        assertNull(ShopHabits.of(null))
    }
}
