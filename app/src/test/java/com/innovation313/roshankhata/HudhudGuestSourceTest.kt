package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hudhud on the other screens (31 Dec 2026, ui/HudhudGuest): where he is called, that he is a guest there, and where he never is. */
class HudhudGuestSourceTest {
    private fun code(name: String) = PhoneSources.code(PhoneSources.kt(name))
    private fun body(file: String, name: String) = PhoneSources.body(code(file), name)
    private val guest = code("ui/HudhudGuest.kt")

    @Test fun `only the agreed places call him`() {
        val callers = PhoneSources.all().filter { (name, text) -> name != "HudhudGuest.kt" && "HudhudGuest." in PhoneSources.code(text) }.map { it.first }.toSet()
        assertEquals(
            setOf("KhataActivity.kt", "ProductsActivity.kt", "BillsActivity.kt", "MainActivity.kt", "HelpActivity.kt", "BackupActivity.kt", "RestoreSteps.kt", "SettledCelebration.kt"),
            callers
        )
    }

    @Test fun `the one rule decides, and a day is used up only when he came`() {
        assertTrue("HudhudMoments.comes(" in guest)
        val stand = body("ui/HudhudGuest.kt", "stand")
        assertTrue(stand.indexOf("if (!comes(activity, place)) return null") in 0 until stand.indexOf("HudhudPrefs.setGuestDay("))
        assertTrue("one of him on a screen", "getTag(R.id.hudhud_guest)" in stand && "setTag(R.id.hudhud_guest, visit)" in stand)
    }

    @Test fun `he goes by himself, on a tap and with the screen`() {
        assertTrue("if (!place.stays) view.postDelayed(leave, HudhudMoments.GUEST_MS)" in guest)
        assertTrue("bird.setOnClickListener { visit.tapped(); onTap() }" in guest)
        assertTrue("override fun onStop(owner: LifecycleOwner) { if (!stands(place)) end() }" in guest)
        assertEquals("only he takes a tap", 1, Regex("setOnClickListener").findAll(guest).count())
    }

    @Test fun `with animations off he is a still picture`() {
        // Every movement of the visit is behind Motion.enabled: his coming, his going, the landing and the room closing.
        assertEquals(4, Regex("""Motion\.enabled\(""").findAll(guest).count())
    }

    @Test fun `each place is wired where it happens`() {
        assertTrue("HudhudGuest.empty(this, findViewById(R.id.emptyBook), findViewById(R.id.emptyBookIcon), bookLoaded && bookEmpty)" in code("KhataActivity.kt"))
        assertTrue("allStock.isEmpty())" in body("ProductsActivity.kt", "draw").substringAfter("HudhudGuest.empty("))
        assertTrue("HudhudGuest.empty(" in body("BillsActivity.kt", "observe"))
        assertTrue("Place.MORNING" in body("MainActivity.kt", "salaam") && "salaam()" in body("MainActivity.kt", "showGreeting"))
        assertTrue("the greeting comes first", "HudhudGreet.due(this)" in body("MainActivity.kt", "warnOnce"))
        assertTrue("HudhudMoments.cleared(" in code("PartyDetailActivity.kt").substringAfter("SettledCelebration.show("))
        assertTrue("if (nought)" in body("ui/SettledCelebration.kt", "show"))
        assertFalse("the card that is sent has no bird", "HudhudGuest" in body("ui/SettledCelebration.kt", "shareCard"))
        val guide = body("KhataActivity.kt", "guideToParty")
        assertTrue("if (id <= 0L || !bookLoaded" in guide && "guideTo(rv, shownParties)" in guide)
    }

    @Test fun `a restore that failed has no nod`() {
        for (file in listOf("BackupActivity.kt", "SnapshotsActivity.kt")) for (l in code(file).lines())
            if ("glad = " in l) assertFalse(l, "restore_not_done" in l || "unhealthy" in l || "failed)" in l.substringBefore("glad"))
    }

    @Test fun `the layouts hold the room he stands in`() {
        for ((layout, id) in listOf(
            "activity_khata" to "emptyBookIcon", "activity_products" to "emptyProductsIcon", "activity_bills" to "emptyBillsIcon",
            "view_settled" to "settledTop", "dialog_restore_steps" to "stepsGuest"
        )) PhoneSources.tag(PhoneSources.layout(layout), id)
    }
}
