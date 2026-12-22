package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * H5-01 (22 Dec 2026): which backups the policy calls locked are the ones [BackupProtection] locks. The policy said the Google
 * Drive copy was, for a month after the owner's decision D14 had taken the password off it. A way added to the enum, or one
 * whose protection changes, fails here until section 8 of both pages says it.
 */
class PolicyBackupLockWordsTest {

    private val english = PolicyText.section("privacy-policy.html", 8)
    private val urdu = PolicyText.section("privacy-policy-ur.html", 8)
    private val openEnglish = english.substringAfter("Not locked by the app:", "")
    private val openUrdu = urdu.substringAfter("جسے ایپ لاک نہیں کرتی:", "")
    private val lockedEnglish = english.substringBefore("Not locked by the app:").substringAfter("Backup password:", "")
    private val lockedUrdu = urdu.substringBefore("جسے ایپ لاک نہیں کرتی:").substringAfter("بیک اپ پاس ورڈ:", "")

    @Test
    fun `every way a backup leaves the device is on the right side, in both languages`() {
        for (way in BackupProtection.Way.entries) {
            val (en, ur) = when (way) {
                BackupProtection.Way.DRIVE -> "Google Drive backup and its photos" to "گوگل ڈرائیو کا بیک اپ اور اس کی تصویریں"
                BackupProtection.Way.HELPER_FILE -> "file you make for a helper" to "مددگار کے لیے بنائیں"
                BackupProtection.Way.DOWNLOADS -> "file you save" to "فائل آپ محفوظ کریں"
                BackupProtection.Way.SHARE -> "share" to "شیئر کریں"
                BackupProtection.Way.TO_COMPUTER, BackupProtection.Way.FOR_PHONE -> "send to your other device" to "دوسری ڈیوائس کو بھیجیں"
                BackupProtection.Way.BACK_UP_NOW, BackupProtection.Way.OUTSIDE_FOLDER ->
                    "computer puts in the folder you chose" to "کمپیوٹر آپ کے چنے ہوئے فولڈر میں رکھے"
                // Inside the app's own folder: it leaves nothing, and section 7 is about it.
                BackupProtection.Way.DAILY_COPY -> { assertFalse(way.leavesDevice); continue }
            }
            val locked = BackupProtection.wanted(way, filesProtected = true)
            assertEquals("$way, English, among the locked", locked, lockedEnglish.contains(en))
            assertEquals("$way, Urdu, among the locked", locked, lockedUrdu.contains(ur))
            assertEquals("$way, English, among the open", !locked, openEnglish.contains(en))
            assertEquals("$way, Urdu, among the open", !locked, openUrdu.contains(ur))
        }
    }

    @Test
    fun `the lock is on by default, and the Drive copy rests on the Google account`() {
        assertTrue(lockedEnglish.contains("on by default"))
        assertTrue(lockedUrdu.contains("شروع سے چالو"))
        assertTrue(openEnglish.contains("protected by your Google account"))
        assertTrue(openUrdu.contains("حفاظت آپ کا Google اکاؤنٹ کرتا ہے"))
    }
}
