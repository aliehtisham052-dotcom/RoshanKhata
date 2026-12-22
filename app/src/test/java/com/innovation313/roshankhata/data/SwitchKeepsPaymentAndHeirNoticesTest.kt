package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H3-18 (22 Dec 2026): opening another shop takes down only the notices that are about a shop. */
class SwitchKeepsPaymentAndHeirNoticesTest {
    @Test fun `a switch names the ids it takes down`() {
        val go = AppSource.body(AppSource.text("data/Businesses.kt"), "fun switchTo(")
        assertFalse(go.contains("cancelAll()"))
        assertTrue(go.contains("ReminderWorker.OPEN_SHOP_IDS") && go.contains("AutomationWorker.IDS") && go.contains("ReminderWorker.otherShopIds(id)"))
    }
}
