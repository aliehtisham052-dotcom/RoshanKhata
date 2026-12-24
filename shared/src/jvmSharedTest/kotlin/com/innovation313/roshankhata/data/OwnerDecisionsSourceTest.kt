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

    private fun phone(path: String) = File(StringsFiles.root, "app/src/main/java/com/innovation313/roshankhata/$path").readText().replace("\r\n", "\n")
    private fun pc(path: String) = File(StringsFiles.root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/$path").readText().replace("\r\n", "\n")
    private fun layout(name: String) = File(StringsFiles.root, "app/src/main/res/layout/$name.xml").readText().replace("\r\n", "\n")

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
        assertTrue(more.contains("AccessUi.hudhudSettings(activity) { HudhudVoiceSheet.show(activity) }"))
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
        assertTrue(add.contains("ProductDetailsDialog.edit(this, dao, typed) { by ->"))
        assertTrue(pc("RecordsPanes.kt").contains("Permission.EDIT_BOOK) { by ->\n                            editing = com.innovation313.roshankhata.data.Product(name = query.trim()"))
    }

    /**
     * RK-111, the owner's yes for both (22 Dec 2026): the Khata list has no day filter. A customer's own entries keep theirs.
     * The phone's half: PhoneEntryAndHomeSourceTest.
     */
    @Test fun `the computer's Khata list has no day filter`() {
        for (f in listOf("Main.kt", "KhataList.kt", "KhataControls.kt")) assertFalse(f, Regex("PartyWhen|filter_by_date").containsMatchIn(pc(f)))
        assertTrue(pc("KhataCustomer.kt").contains("PartyWhen.entries.forEach"))
    }

    /** 22 Dec 2026: every door to a product's form for a change asks first, and hands on whose PIN it was. The computer's: ProductPriceAuditTest. */
    @Test fun `changing a product asks on the phone, by every door`() {
        val doors = listOf("ProductsActivity.kt", "RateListActivity.kt", "BillsActivity.kt")
        File(StringsFiles.root, "app/src/main/java").walkTopDown().filter { it.name.endsWith(".kt") && it.name != "ProductDetailsDialog.kt" }.forEach { f ->
            if (f.readText().contains(Regex("ProductDetailsDialog\\.show\\("))) assertTrue("${f.name}: a new door to a product's form", f.name in doors)
        }
        val products = phone("ProductsActivity.kt")
        val edit = products.substringAfter("private fun openEditForm(").substringBefore("/**")
        assertTrue(edit.indexOf("ProductDetailsDialog.edit(this, dao, typed) { by ->") in 0 until edit.indexOf("ProductDetailsDialog.show("))
        assertTrue(edit.contains("allowedBy = by"))
        assertEquals("the edit and Add", 2, Regex("ProductDetailsDialog\\.show\\(").findAll(products).count())
        val price = phone("RateListActivity.kt").substringAfter("private fun editPrice(").substringBefore("private fun restore()")
        assertTrue(price.contains("ProductDetailsDialog.edit(this, dao, typed) { by ->") && price.contains("allowedBy = by"))
        val bills = phone("BillsActivity.kt")
        assertTrue(bills.contains("ProductDetailsDialog.edit(this, dao) { by -> fillLabelDetails(incomplete, 0, guesses, by) }"))
        assertTrue(bills.contains("ProductDetailsDialog.edit(this@BillsActivity, dao, sv) { by ->"))
        assertEquals(2, Regex("ProductDetailsDialog\\.show\\(").findAll(bills).count())
        val form = phone("ui/ProductDetailsDialog.kt")
        assertTrue(form.contains("dao.editProduct(product, updated, allowedBy = allowedBy)") && form.contains("keep?.allowedBy = allowedBy"))
    }

    /**
     * BC-2560: the PIN that opens one product opens its prices too, on an edit and on Add, and Who did what names whose it
     * was; the one PIN of the bill's run of label forms does not.
     */
    @Test fun `the product's PIN opens its prices on the phone`() {
        val form = phone("ui/ProductDetailsDialog.kt")
        assertTrue(form.contains("(pinOpensPrices && !allowedBy.isNullOrBlank())"))
        assertTrue(form.contains("changes.joinToString(\", \") + com.innovation313.roshankhata.data.Access.allowedNote(allowedBy)"))
        assertTrue(form.contains("dao.addProduct(fresh, allowedBy)"))
        // What the shop paid stays shut with the PIN too: a cashier would read it.
        assertTrue(form.contains("isEnabled = mayPrice && maySeeCost") && form.lines().any { it.trim() == "val maySeeCost = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)" })
        assertTrue(phone("ProductsActivity.kt").contains("keep = formKeep, typedBefore = typed, allowedBy = by)"))
        assertEquals("both of the bill's doors", 2, Regex("pinOpensPrices = false").findAll(phone("BillsActivity.kt")).count())
    }

    /** 22 Dec 2026: a cashier's shift is dots and closed blind; a PIN shows it for one look, which each platform ends. */
    @Test fun `a cashier's shift figures ask who is looking`() {
        val s = File(StringsFiles.root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens/ShiftScreen.kt").readText()
        assertTrue(s.contains("val figuresOpen = seeAll || lent"))
        val bare = s.lines().filter { "Figure(word(W." in it && "shown(" !in it }
        // The two differences alone are drawn as they are, and only when the figures are open.
        assertEquals(bare.toString(), 2, bare.size)
        assertTrue(bare.all { "W.z_variance)" in it } && s.contains("val differs = figuresOpen && difference != null") && s.contains("if (figuresOpen && com.innovation313.roshankhata.data.Money.isNotZero(d)) Figure("))
        assertTrue("a shut Save would tell him his count is off", s.contains("(!needsReason || !figuresOpen)"))
        assertTrue(s.contains("words.text(W.shift_closed) dot if (figuresOpen)"))
        val page = phone("ShiftActivity.kt")
        assertTrue(page.contains("onLook = { FiguresGate.look(this, dao) { lent = true } }"))
        assertTrue(page.substringAfter("override fun onPause()").substringBefore("}").contains("shut()") && page.contains("AccessUi.onLock { shut() }"))
        assertTrue(pc("CounterSalePane.kt").contains("lent = shiftFigures.open, onLook = { shiftFigures.ask() }"))
    }

    /** 22 Dec 2026: Close the day is blind for a cashier on both, and shows the books' figures while a PIN's look lasts, on both. */
    @Test fun `a PIN's look opens Close the day on both`() {
        assertTrue(phone("CashbookActivity.kt").contains("val blind = !com.innovation313.roshankhata.data.BalancePrivacy.figuresOpen()"))
        val pane = pc("CashbookPane.kt")
        assertTrue(pane.contains("DayCloseDialog(dao, figuresOpen = totalsGate.open)") && pane.contains("val blind = !figuresOpen"))
        assertTrue(pane.contains("if (totalsGate.open) Modifier else Modifier.press { totalsGate.ask() }"))
    }

    /** 22 Dec 2026: Hudhud's settings ask a manager's or the owner's PIN by every door, his words "speak slower" included. */
    @Test fun `Hudhud's settings ask who is changing them`() {
        val sheet = phone("ui/HudhudSheet.kt")
        assertTrue(sheet.substringAfter("private fun openSettings()").substringBefore("HudhudVoiceSheet.show(").contains("if (!HudhudGate.hudhud()) { show(settingsRefused(), speak = false); return }"))
        assertTrue(sheet.substringAfter("private fun show(a: HudhudBook.Answer").trimStart().substringBefore("return").contains("if (paceRefused(a.voice))"))
        assertTrue(sheet.contains("mayPersonal || !HudhudGate.hudhud()"))
        // BC-2602, decided 23 Dec 2026: quiet and on again ask nobody's PIN (a call or a customer at the counter); only the pace does.
        assertTrue(sheet.contains("(c == Hudhud.VoiceChange.SLOWER || c == Hudhud.VoiceChange.FASTER) && !HudhudGate.hudhud()"))
        val pane = pc("HudhudPane.kt")
        assertEquals("each choice is asked for", 2, Regex("Gates\\.need\\(Access\\.Permission\\.HUDHUD\\) \\{\\s*env\\.setFaithMode\\(").findAll(pane).count())
        assertEquals(2, Regex("env\\.setFaithMode\\(").findAll(pane).count())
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
