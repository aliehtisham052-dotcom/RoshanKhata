package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner's answers of 22 Dec 2026 on the phone's screens: what a source reading can hold (the rules have their own tests in :shared). */
class OwnerDecisionsDataSourceTest {

    @Test fun `a file of people is brought in only after customers or suppliers, and can be taken back`() {
        val khata = AppSource.text("KhataActivity.kt")
        assertTrue(khata.contains("is CsvRead.Rows -> askCsvKind(read)"))
        assertTrue(AppSource.body(khata, "private fun askCsvKind(").contains("R.string.import_ask_kind"))
        assertTrue("an undone import does not hold its own file back", khata.contains("dao.partiesHoldingImport()"))
        val undo = AppSource.body(khata, "private fun undoImport(")
        assertTrue(undo.indexOf("Permission.EDIT_BOOK") in 0 until undo.indexOf("dao.undoImport(allowedBy = by)"))
        assertTrue(undo.indexOf("R.string.import_undo_body") in 0 until undo.indexOf("dao.undoImport(allowedBy = by)"))
    }

    @Test fun `a phone that only watches the heirs offers one thing, and asks who may still ask`() {
        val page = AppSource.text("WarisActivity.kt")
        val paint = AppSource.body(page, "private fun paintOwner(")
        assertTrue(paint.contains("for (id in listOf(R.id.btnWarisAddHeir, R.id.btnWarisUpdate))"))
        val ask = AppSource.body(page, "private fun askTakeOver(")
        assertTrue("one no relay holds any more is not ticked", ask.contains("views[h.hid]?.onRelays != 0"))
        assertTrue(ask.contains("takeOver(keep"))
        assertTrue(AppSource.text("ui/WarisAsk.kt").contains("watching.restored"))
        // Erased, a phone that only watches leaves the heirs' copy to the phone that looks after them.
        assertTrue(AppSource.text("data/Businesses.kt").contains("if (it.asking() == null) it.turnOff()"))
    }

    @Test fun `no, my other phone - offered where the question is put, and nothing is asked or run after it`() {
        val home = AppSource.text("ui/WarisAsk.kt")
        assertTrue(AppSource.body(home, "private fun askTakeOver(").contains("R.string.waris_not_this_phone"))
        assertTrue("Home puts no question after it", AppSource.body(home, "fun onHome(").contains("owner.asking()?.left == true"))
        assertTrue(AppSource.body(home, "private fun leave(").contains("leaveToOther()"))
        val page = AppSource.text("WarisActivity.kt")
        val paint = AppSource.body(page, "private fun paintOwner(")
        assertTrue(paint.contains("R.id.btnWarisNotThisPhone"))
        assertTrue("turning off here would take the heirs' way in away on the other phone", paint.contains("listOf(R.id.btnWarisOff, R.id.tvWarisCopy)"))
        assertTrue("a take-over not answered leaves it as it was", AppSource.body(page, "private fun askTakeOver(").contains("setOnCancelListener { asItWas() }"))
        assertTrue(AppSource.body(AppSource.text("data/WarisAndroid.kt"), "private suspend fun ownerSteps(").contains("if (owner.asking()?.left == true) return"))
    }

    @Test fun `the phone another one took over from says so once on Home`() {
        val home = AppSource.text("ui/WarisAsk.kt")
        assertTrue(AppSource.body(home, "fun onHome(").contains("!watching.restored && !watching.told) tellMoved(activity)"))
        val tell = AppSource.body(home, "private fun tellMoved(")
        assertTrue(tell.contains("R.string.waris_ask_moved"))
        assertTrue(tell.contains("movedTold()"))
    }

    @Test fun `an heir's request reaches the phone by push, and the token stays while heirs are looked after`() {
        assertTrue(AppSource.text("data/WakeService.kt").contains("\"rk-waris\" -> PushWake.heirAsked("))
        val off = AppSource.body(AppSource.text("data/PushWake.kt"), "fun off(")
        assertTrue(off.contains("if (!erasing && prefs(context).getBoolean(HEIRS, false)) return"))
        assertTrue(AppSource.text("data/EraseAll.kt").contains("PushWake.off(context, erasing = true)"))
    }

    @Test fun `habits are read from the shop's own files, and a closed shop's are its own`() {
        val habits = AppSource.text("data/PhoneHabits.kt")
        for (f in ShopHabits.FILES) assertTrue(f, habits.contains("getSharedPreferences(\"$f\""))
        assertTrue(AppSource.text("data/BusinessProfile.kt").contains("PhoneHabits.of(context, businessId)"))
        assertFalse(AppSource.text("data/WarisAndroid.kt").contains("secrets = true"))
    }
}
