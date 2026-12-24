package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules of review R4 (23 Dec 2026) that only the phone's wiring can break. */
class ReviewR4SourceTest {

    private fun code(name: String) = PhoneSource.kotlin(name)

    @Test fun `Saved is said once the pay is in the book, not before`() {
        val form = PhoneSource.body(code("StaffActivity.kt"), "handOver")
        val commit = form.indexOf("commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.insertStaffPaymentAudited(")
        assertTrue(commit > 0 && form.indexOf("SavedCard.show") > commit)
    }

    @Test fun `every staff write of the phone is the gated one, with who allowed the page`() {
        val s = code("StaffActivity.kt")
        assertFalse(s.contains("dao.insertStaff(") || s.contains("dao.insertStaffPayment(") || s.contains("dao.updateStaff("))
        for (w in listOf("saveStaffIfNameFree", "editStaff", "markAttendance", "clearAttendance", "insertStaffPaymentAudited", "deleteStaffPaymentAudited"))
            for (call in Regex("dao\\.$w\\(.*").findAll(s)) assertTrue(call.value, Regex("\\bby\\b").containsMatchIn(call.value))
    }

    @Test fun `the owner's file is read off the main thread`() {
        val load = PhoneSource.body(code("ViewerActivity.kt"), "loadFromFile")
        val io = load.indexOf("withContext(Dispatchers.IO) {")
        assertTrue(io > 0 && load.indexOf("BackupImages.readCopy(") > io)
    }

    @Test fun `each daily notice picks its words by its own count`() {
        val s = code("ReminderWorker.kt")
        for ((word, field) in listOf("cheques" to "cheques", "plans" to "plans", "expiry" to "expiring")) {
            assertTrue(word, s.contains("R.plurals.notif_${word}_body, here.$field, here.$field)"))
            assertTrue("$word, another shop", Regex("R\\.plurals\\.notif_${word}_body_named, due\\.$field, shop, due\\.$field\\b").containsMatchIn(s))
        }
    }

    @Test fun `an old backup is told on the seventh day`() {
        val s = code("data/HomeAlerts.kt")
        assertTrue(s.contains("val days = (DeviceClock.elapsed(last, now) / DAY).toInt()\n            if (days >= 7) out +="))
    }

    @Test fun `a day's count is kept under the phone's own day`() {
        val key = code("data/UsageLog.kt").substringAfter("private fun dayKey(").substringBefore("\n\n")
        assertTrue(key.contains("SimpleDateFormat(\"yyyyMMdd\", Locale.ROOT)"))
        assertFalse("in the phone's zone, as the midnights it is asked by", key.contains("timeZone") || key.contains("UTC"))
    }

    @Test fun `the one recovery code is kept until it is written down, and shown to the owner only`() {
        val s = code("ui/AccessUi.kt")
        val made = PhoneSource.body(s, "newOwnerPin")
        assertTrue("kept before anything can lose it", made.indexOf("waitingCode = code") in 1 until made.indexOf("if (gone)"))
        val show = PhoneSource.body(s, "showWaitingCode")
        assertTrue(show.contains("if (!justSet && !Access.isOwner && allowedOn(activity) != Access.OWNER) return"))
        assertTrue("it goes with the session", show.contains("onLock { if (shown.isShowing) shown.dismiss() }"))
        assertFalse("never on the disk", s.contains("putString(\"waitingCode") || s.contains("putString(KEY_CODE"))
        assertEquals("forgotten only by \"I have written it down\"", 1, Regex("waitingCode = null").findAll(s.substringAfter("fun showWaitingCode")).count())
    }

    @Test fun `a read-only phone's refusal leaves the form free, and an old exit is noted once`() {
        val save = PhoneSource.body(code("ui/FormGuard.kt"), "onSaveWrite")
        val refused = save.substringAfter("catch (e: CancellationException) {").substringBefore("throw e")
        assertTrue(refused.contains("writing.remove(dialog)") && refused.contains("busy(false)") && refused.contains("NonCancellable"))
        val exits = PhoneSource.body(code("data/CrashLog.kt"), "noteExits")
        assertTrue(exits.contains("prefs.getLong(KEY_NOTED, 0L)") && exits.contains("setLastModified(r.time)"))
    }

    @Test fun `what could not be read is said`() {
        val bell = code("data/HomeAlerts.kt")
        assertTrue(bell.contains("syncUnread = conflicts.isFailure || syncOff.isFailure"))
        assertTrue(bell.contains("R.string.hudhud_read_failed"))
        assertTrue(code("AutomationWorker.kt").contains("onFailed = { _, e -> noteFailed(ctx, e) }"))
        assertTrue(code("ViewerActivity.kt").contains("if (bytes == null) Toast.makeText(this@ViewerActivity, R.string.viewer_photos_unread"))
    }

    @Test fun `the account picked for the owner's Drive book outlives a turned phone`() {
        val s = code("ViewerActivity.kt")
        assertTrue(s.contains("pendingAccount = savedInstanceState?.getString(STATE_ACCOUNT)"))
        assertTrue(PhoneSource.body(s, "onSaveInstanceState").contains("outState.putString(STATE_ACCOUNT, it)"))
    }
}
