package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-232: a control that shows a picture and no words says its name, and a choice says it is chosen. */
class IconNameSourceTest {

    @Test
    fun `pictures have names`() {
        assertTrue(DeskSource.text("KhataList.kt").contains("name = tip, onClick = onClick"))
        assertTrue(DeskSource.text("EntryEditor.kt").contains("press(Look.ctl, name = word(W.close), onClick = closeAsked)"))
        assertTrue(DeskSource.text("HomePane.kt").contains("name = eye) { if (totals.mayAlways) onHidden(!eyeShut)"))
        assertTrue(DeskSource.text("EntryReceipt.kt").contains("name = word(W.view_bill_photo)"))
    }

    @Test
    fun `choices say which is chosen`() {
        val list = DeskSource.text("KhataList.kt")
        assertTrue(list.contains("role = Role.Tab, selected = on"))
        assertTrue(list.contains("press(Look.card, selected = on)"))
        assertTrue(DeskSource.text("TradeKit.kt").contains("selected = on) { chosen = key }"))
        assertTrue(DeskSource.text("EntryReceipt.kt").contains("selected = on) { onPick(i) }"))
    }
}
