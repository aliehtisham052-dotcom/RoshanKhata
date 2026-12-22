package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's screen decisions of 22 Dec 2026, held in the source of both platforms: what neither the phone's nor the
 * computer's screens can be drawn for here. Each says the rule and where it is kept.
 */
class OwnerDecisionsSourceTest {

    private fun phone(path: String) = File(StringsFiles.root, "app/src/main/java/com/innovation313/roshankhata/$path").readText()
    private fun pc(path: String) = File(StringsFiles.root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/$path").readText()
    private fun layout(name: String) = File(StringsFiles.root, "app/src/main/res/layout/$name.xml").readText()

    /** RK-182: money the shop owes a worker is green, as in the khata; paid over is red. */
    @Test fun `staff pay wears the khata's colours`() {
        val card = phone("StaffActivity.kt").lines()
        assertTrue(card.single { "R.string.staff_due," in it && "setTextColor" in it }.contains("R.color.bal_i_owe"))
        assertTrue(card.single { "R.string.staff_overpaid," in it && "setTextColor" in it }.contains("R.color.bal_owed_to_me"))
        val pane = pc("StaffPane.kt").lines().single { "color = when { m.due >" in it }
        assertTrue(pane, pane.contains("-> c.iOwe; m.due < -") && pane.contains("-> c.owedToMe; else"))
        val zakat = layout("activity_zakat").substringAfter("@+id/tvPayables").substringBefore("/>")
        assertTrue(zakat.contains("@color/bal_i_owe"))
    }

    /** Salary "Paid on": today until he picks another day, on both. */
    @Test fun `a salary is paid today unless he says otherwise`() {
        assertTrue(phone("StaffActivity.kt").contains("StaffDays.paidAt(payPicked, System.currentTimeMillis())"))
        val pane = pc("StaffPane.kt")
        assertTrue(pane.contains("var paidOn by remember(person, kind) { mutableStateOf(opened) }"))
        assertTrue(pane.contains("val opened = remember(person, kind) { System.currentTimeMillis() }"))
    }

    /** H4-13: a cashier sees dots for the shop's totals and counts the drawer without them. */
    @Test fun `the shop's totals ask who is looking, on every screen that shows them`() {
        assertTrue(phone("MainActivity.kt").contains("val hidden = BalancePrivacy.totalsHidden(this)"))
        val khata = phone("KhataActivity.kt")
        assertEquals(2, Regex("BalancePrivacy\\.totalsHidden\\(this\\)").findAll(khata).count())
        assertFalse(khata.contains("BalancePrivacy.isHidden"))
        val cash = phone("CashbookActivity.kt")
        for (draw in listOf("tvIn.text = Format.money", "tvOut.text = Format.money", "tvNet.text = Format.signedTotal"))
            assertEquals(draw, 1, Regex(Regex.escape(draw)).findAll(cash).count())
        assertTrue(cash.substringAfter("private fun paintTotals()").substringBefore("tvIn.text = Format.money").contains("figuresOpen()"))
        assertTrue(cash.contains("if (blind) return") && cash.contains("if (!blind) breakdownRows("))
        // The look a PIN gave ends as each of the three is left.
        for (s in listOf(phone("MainActivity.kt"), khata, cash))
            assertTrue(s.substringAfter("override fun onPause()").substringBefore("}").contains("BalancePrivacy.takeBack()"))

        assertTrue(pc("HomePane.kt").contains("val hidden = if (totals.mayAlways) eyeShut else !totals.open"))
        assertTrue(pc("KhataList.kt").contains("val dots = hidden || !rememberShopFigures().open"))
        val pane = pc("CashbookPane.kt")
        val cards = pane.substringAfter("val net = income - expense").substringBefore("WayButton(")
        assertEquals(4, Regex("totalsGate\\.shown\\(").findAll(cards).count())
        assertTrue(pane.contains("if (!blind) Text(word(W.dayclose_breakdown") && pane.contains("if (count != null && !blind)"))
    }

    /** H4-25: on a counter a cashier turns no switch, from whichever door it opens. */
    @Test fun `the device's switches ask the owner's PIN`() {
        val more = phone("ui/MoreSheet.kt")
        assertTrue(more.contains("AccessUi.switches(activity) { appLock(activity) }"))
        assertTrue(more.contains("AccessUi.switches(activity) { HudhudGreet.settings(activity) }"))
        assertTrue(more.contains("AccessUi.switches(activity) { AutomationsDialog.open(activity) }"))
        // Hudhud's door: refused for a cashier, with no PIN asked behind him.
        val shown = phone("ui/AutomationsDialog.kt").substringAfter("fun show(activity: Activity) {").substringBefore("open(activity)")
        assertTrue(shown.contains("if (!com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.SETTINGS))"))
        assertTrue(phone("ui/ScreenPrivacyDialog.kt").contains("fun show(activity: Activity) = AccessUi.switches(activity)"))
        val radar = phone("ui/RadarUi.kt")
        assertTrue(radar.contains("fun settings(activity: Activity) = AccessUi.switches(activity)"))
        assertTrue(radar.contains("AccessUi.switches(activity) { set(activity, false); onTurnedOff() }"))
        assertTrue(pc("Automate.kt").contains("= SwitchesGate(onClose) {"))
        val desk = pc("Radar.kt")
        assertTrue(desk.contains("= SwitchesGate(onClose) {"))
        assertTrue(desk.contains("Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { RadarDesk.set(false)"))
    }

    /** H4-26: a new product asks the PIN on the phone as on the computer. */
    @Test fun `adding a product asks on both`() {
        val add = phone("ProductsActivity.kt").substringAfter("private fun addProduct(").substringBefore("val named =")
        assertTrue(add.contains("AccessUi.may(this, dao) { addProduct(barcode) }"))
        assertTrue(pc("RecordsPanes.kt").contains("Gates.edit { editing = com.innovation313.roshankhata.data.Product(name = query.trim()"))
    }

    /** H3-07: with App Lock on, a notice holds no name and no amount. The automations' words: AutomationsBookTest. */
    @Test fun `every notice looks at the lock`() {
        assertTrue(phone("AutomationWorker.kt").contains("override val countsOnly: Boolean get() = runCatching { com.innovation313.roshankhata.data.AppLock.required(app) }.getOrDefault(true)"))
        assertTrue(pc("Automate.kt").contains("override val countsOnly: Boolean get() = prefs.hasPin()"))
        assertTrue(pc("Reminders.kt").contains("trayRows(alerts, prefs.hasPin())"))
        assertTrue(phone("PaymentVoice.kt").contains("val title = if (locked) ctx.getString(R.string.paisa_notif_public)"))
        assertTrue(phone("data/Downloads.kt").contains(".setContentTitle(if (locked) context.getString(R.string.notif_downloads_channel) else name)"))
    }

    /** RK-091: the line stands under an invoice's form on both, and only an invoice's. */
    @Test fun `the invoice form says the khata does not change it`() {
        assertTrue(layout("activity_invoice_editor").contains("@string/invoice_khata_note"))
        assertTrue(phone("InvoiceEditorActivity.kt").contains("R.id.tvInvoiceKhataNote).visibility = if (kind == DocKind.INVOICE)"))
        assertTrue(pc("InvoiceForm.kt").contains("DocKind.INVOICE) Note(word(W.invoice_khata_note))"))
    }
}
