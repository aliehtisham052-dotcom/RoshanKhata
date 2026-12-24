package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The phone's own half of the sync and heir cures of 24 Dec 2026, which only its source can show without a device. */
class SyncAndHeirSaidTest {

    @Test fun `every answer of the shop's computer is followed by the relay round for the other devices (BC-3486)`() {
        val once = BatchSource.body(BatchSource.code("data/LiveRunner.kt"), "once")
        val answers = once.substringAfter("LiveWire.round(")
        assertTrue(answers.substringAfter("took.refused?.let").substringBefore("LiveSync.noteMark").contains("return beside(60_000L)"))
        assertTrue(answers.substringAfter("LiveWire.Answer.NotHere ->").substringBefore("LiveWire.Answer.Unreachable ->").contains("beside(ROUND_MS * 2)"))
        assertTrue(answers.substringAfter("LiveWire.Answer.Unreachable ->").contains("return beside(ROUND_MS * 2)"))
        assertEquals("one place decides it", 1, Regex("sideDue\\(").findAll(once).count())
    }

    @Test fun `a pairing given up is still said when the phone is picked up again (R3b-13)`() {
        val once = BatchSource.body(BatchSource.code("data/LiveRunner.kt"), "once")
        assertTrue(once.contains("LiveSync.OFF_NOT_ACCEPTED -> Status.NotAccepted"))
        assertTrue(once.contains("LiveSync.disable(sql, LiveSync.OFF_NOT_ACCEPTED)"))
    }

    @Test fun `a refusal that failed from Home says the request is still open (BC-3497)`() {
        val decide = BatchSource.body(BatchSource.code("ui/WarisAsk.kt"), "decide")
        assertTrue(decide.contains("R.string.waris_refuse_failed"))
        assertFalse(decide.contains("R.string.waris_offline"))
        val act = BatchSource.body(BatchSource.code("WarisActivity.kt"), "act")
        assertTrue("kept for the screen after a turn", act.contains("untold.value ="))
    }

    @Test fun `out of memory leaves no phone in helper mode (BC-3496)`() {
        val load = BatchSource.body(BatchSource.code("data/ViewerSync.kt"), "loadParsed")
        assertTrue(load.substringAfterLast("catch (e: ").startsWith("Throwable"))
        assertTrue(load.substringAfterLast("catch (e: ").contains("ViewerMode.leave(ctx)"))
    }

    @Test fun `an archive cut in half still sets the paths of the pictures it brought (BC-3495)`() {
        val zip = BatchSource.body(BatchSource.code("data/BackupImages.kt"), "restoreZip")
        val broken = zip.indexOf("broken = e"); val paths = zip.indexOf("remapBillPhotoPaths(context, dao)"); val thrown = zip.indexOf("broken?.let { throw it }")
        assertTrue("$broken $paths $thrown", broken in 1 until paths && paths < thrown)
    }
}
