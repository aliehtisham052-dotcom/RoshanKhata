package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The phone round of 22 Dec 2026 (Home, Khata, the customer page, the entry forms), held by its SOURCE and layouts: each
 * class below is one finding of the audit, and fails when its fix is taken out. Plain JUnit, no screen is drawn.
 */
private object PhoneASource {
    val java: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    val res: File = File(java.absoluteFile.parentFile, "res")

    fun kt(name: String): String = File(java, "com/innovation313/roshankhata/$name").readText()
    fun raw(layout: String): String = File(res, "layout/$layout.xml").readText()

    /** Every element of a layout, in the order written. */
    fun views(layout: String): List<Element> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "layout/$layout.xml"))
        val all = doc.getElementsByTagName("*")
        return (0 until all.length).map { all.item(it) as Element }
    }

    fun view(layout: String, id: String): Element =
        views(layout).firstOrNull { it.getAttribute("android:id") == "@+id/$id" } ?: throw AssertionError("$layout has no $id")

    /** The text of a function, from its name to the closing brace at its own indent. */
    fun body(source: String, declaration: String): String {
        val at = source.indexOf(declaration)
        assertTrue("no $declaration", at >= 0)
        val line = source.lastIndexOf('\n', at) + 1
        val indent = source.substring(line).takeWhile { it == ' ' }
        val end = source.indexOf("\n$indent}\n", at)
        return source.substring(at, end)
    }

    fun dp(value: String): Float? = value.removeSuffix("dp").takeIf { value.endsWith("dp") }?.toFloatOrNull()
    fun sp(value: String): Float? = value.removeSuffix("sp").takeIf { value.endsWith("sp") }?.toFloatOrNull()

    /** The layouts of this round's screens, forms and rows. */
    val layouts = listOf(
        "activity_entry_detail", "activity_import_contacts", "activity_khata", "activity_main", "activity_party_detail",
        "activity_shop_name", "dialog_add_entry", "dialog_add_party", "dialog_business_name", "dialog_credit_limit",
        "dialog_edit_entry", "dialog_edit_party", "dialog_note_edit", "dialog_party_type", "dialog_reminder_preview",
        "dialog_trade_picker", "dialog_type_confirm", "item_alert_row", "item_business", "item_contact", "item_entry",
        "item_home_slide", "item_party", "view_coach_tip", "view_saved_card"
    )
}

/** RK-009: a balance is never printed by money() alone, nor with the "- " that reads as the shop owing. */
class BalanceSaysItsSideSourceTest {
    @Test
    fun `the four phone places give the balance its side`() {
        assertTrue(PhoneASource.kt("DuplicateCustomersActivity.kt").contains("BalanceWords.line(this, m.balance)"))
        assertTrue(PhoneASource.kt("ui/DuplicateGroupAdapter.kt").contains("BalanceWords.line(ctx, m.balance)"))
        assertTrue(PhoneASource.kt("BusinessSwitchActivity.kt").contains("BalanceWords.line(this, summary.netBalance,"))
        val form = PhoneASource.kt("PartyDetailActivity.kt")
        assertTrue(form.contains("BalanceWords.line(this, before)"))
        assertTrue(form.contains("BalanceWords.line(this, before + EntryEffect.onBalance("))
    }
}

class BalanceSideWordsEverywhereTest {
    @Test
    fun `no phone screen writes the signed customer balance`() {
        for (f in PhoneASource.java.walk().filter { it.extension == "kt" }) {
            val called = f.readLines().filterNot { it.trim().startsWith("*") || it.trim().startsWith("//") }
                .any { it.contains("Format.customerBalance(") }
            assertFalse("${f.name} prints a balance with a bare sign", called)
        }
    }
}

class RunningBalanceSideTest {
    @Test
    fun `an entry row says who owes after it, in that side's colour`() {
        val row = PhoneASource.kt("ui/EntryAdapter.kt")
        assertTrue(row.contains("R.string.running_balance_side"))
        assertTrue(row.contains("BalanceWords.side(ctx, row.runningBalance)"))
        assertTrue(row.contains("Format.customerBalanceColour(row.runningBalance)"))
        assertFalse(row.contains("running_balance_short"))
    }
}

/** RK-011: gave or got is a word on the row and in what TalkBack reads, not a colour. */
class EntryRowSideWordTest {
    @Test
    fun `the row shows and speaks its side`() {
        val side = PhoneASource.view("item_entry", "tvEntrySide")
        assertTrue(PhoneASource.sp(side.getAttribute("android:textSize"))!! >= 12f)
        val row = PhoneASource.kt("ui/EntryAdapter.kt")
        assertTrue(row.contains("holder.tvEntrySide.setText(if (e.isGiven) R.string.you_gave else R.string.you_got)"))
        val spoken = row.substringAfter("holder.itemView.contentDescription = ").substringBefore(".joinToString")
        for (part in listOf("tvDateTime.text", "tvEntrySide.text", "tvAmount.text", "tvRunningBalance.text")) assertTrue(part, spoken.contains(part))
    }
}

/** RK-082: the twin and the limit are asked over the open form, one Save at a time, and the form closes on the write. */
class EntryFormAsksFirstTest {
    private val source = PhoneASource.kt("PartyDetailActivity.kt")

    @Test
    fun `save goes through the form guard and never closes the form itself`() {
        assertFalse(source.contains("if (trySave()) dialog.dismiss()"))
        val wired = source.substringAfter("requestSave = { dialog.getButton(")
        assertTrue(wired.contains("FormGuard.onSaveWrite("))
        assertTrue(wired.contains("if (checking || !dialog.isShowing) return@onSaveWrite\n            checking = true"))
    }

    @Test
    fun `the write is handed on only after both questions`() {
        val save = PhoneASource.body(source, "fun trySave(")
        assertTrue(save.contains("checkTwinThenSave(entry, paidNow, stay = { stay() }) {"))
        assertTrue(save.substringAfter("checkTwinThenSave(").contains("commit(newEntryWrite("))
        assertFalse("nothing is inserted outside the guarded write", save.contains("insertEntryWithItemsAudited"))
        assertEquals(1, Regex("dao\\.insertEntryWithItemsAudited\\(").findAll(source).count())
    }

    @Test
    fun `paid now adds nothing to the balance that is warned about`() {
        val gate = PhoneASource.body(source, "private fun afterTwinCheck(")
        assertTrue(gate.contains("currentBalance + EntryEffect.onBalance(entry.amount, entry.isGiven, paidNow, entry.rateType)"))
        assertTrue(source.contains("cbPaidNow.setOnCheckedChangeListener { _, _ -> onAmountChanged() }"))
    }
}

class EntryWarningKeepsFormTest {
    private val source = PhoneASource.kt("PartyDetailActivity.kt")

    @Test
    fun `cancel on either warning comes back to the form`() {
        for (question in listOf("private suspend fun checkTwinThenSave(", "private fun warnOverLimit(")) {
            val asked = PhoneASource.body(source, question)
            assertTrue(question, asked.contains(".setNegativeButton(R.string.cancel) { _, _ -> stay() }"))
            assertTrue(question, asked.contains(".setOnCancelListener { stay() }"))
        }
        assertTrue("a refused PIN too", PhoneASource.body(source, "private fun warnOverLimit(").contains("cancelled = stay"))
    }

    @Test
    fun `an entry already in the book is never a failed write`() {
        val write = PhoneASource.body(source, "private fun newEntryWrite(").substringAfter("dao.insertEntryWithItemsAudited(").substringBefore("billPhotoInWrite = null")
        assertTrue(write.contains("runCatching { com.innovation313.roshankhata.data.EntrySignature.save("))
        assertTrue(write.substringBefore("dao.setHarvestPromise(").contains("runCatching {\n            // Paid up"))
    }
}

/** RK-084: the cash undo asks for itself; may() left its permission for the next change. */
class UndoCashAsksOnceTest {
    @Test
    fun `the undo runs inside allowed`() {
        val undo = PhoneASource.body(PhoneASource.kt("PartyDetailActivity.kt"), "private fun offerUndoCash(")
        assertTrue(undo.contains("AccessUi.allowed(this, dao, p,"))
        assertFalse(undo.contains("AccessUi.may("))
    }
}

/** RK-092: the amount box wears the shop's own sign. */
class EntryFormCurrencyTest {
    @Test
    fun `the sign is set in code and no layout flashes Rs 0`() {
        PhoneASource.view("dialog_add_entry", "tvAmountCurrency")
        assertTrue(PhoneASource.kt("PartyDetailActivity.kt").contains("(R.id.tvAmountCurrency).text = com.innovation313.roshankhata.data.Currency.symbol"))
        for (l in listOf("activity_main", "activity_entry_detail")) assertFalse(l, PhoneASource.raw(l).contains("android:text=\"Rs 0\""))
    }
}

/** RK-093: the CSV preview wears the list's colours: money to collect is red, money owed out is green. */
class CsvPreviewColourTest {
    @Test
    fun `the preview uses the balance colours`() {
        val preview = PhoneASource.body(PhoneASource.kt("KhataActivity.kt"), "private fun showCsvPreview(")
        assertTrue(preview.contains("val tvGet = line(14f, R.color.bal_owed_to_me"))
        assertTrue(preview.contains("val tvGive = line(14f, R.color.bal_i_owe"))
        assertTrue(preview.contains("if (owed) R.color.bal_owed_to_me else if (owing) R.color.bal_i_owe"))
        assertFalse(preview.contains("R.color.green_got_text"))
    }

    /** H2-01, H2-02: which column was read is the first line, a refusal says why, and the last rows are shown too. */
    @Test
    fun `the preview says where the balance came from`() {
        val khata = PhoneASource.kt("KhataActivity.kt")
        assertTrue(khata.contains("CsvImport.read(bytes)"))
        assertFalse(khata.contains("CsvImport.parse("))
        val preview = PhoneASource.body(khata, "private fun showCsvPreview(")
        assertTrue(preview.indexOf("R.string.import_balance_from") in 0 until preview.indexOf("body.addView(tvCount)"))
        assertTrue(preview.contains("R.string.import_balance_sides") && preview.contains("rows.takeLast(3)"))
        for (why in listOf("import_columns_unclear", "import_is_excel", "import_not_a_list")) assertTrue(why, khata.contains("R.string.$why"))
    }
}

/** RK-095: a turned phone keeps the corrected day, batch, way of paying and signature of an open Edit form. */
class EditEntryRotationTest {
    private val source = PhoneASource.kt("EntryDetailActivity.kt")

    @Test
    fun `what is not a text box is kept and put back`() {
        val kept = source.substringAfter("editExtras = {").substringBefore("\n        }\n")
        for (key in listOf("X_TIME", "X_BATCH_PICKED", "X_BATCH", "X_METHOD", "X_SIG_CHANGED", "X_SIG_FILE")) {
            assertTrue("$key is kept", kept.contains(key))
            assertTrue("$key is read back", Regex("extras\\??\\.(get\\w+)\\($key").containsMatchIn(source))
        }
        assertTrue("not while the form is being written", source.contains("if (!editDraft.writing) editExtras?.let"))
        assertTrue(source.contains("var chosenTime = extras?.getLong(X_TIME, e.timestamp) ?: e.timestamp"))
    }

    @Test
    fun `picks, order and days survive on the lists`() {
        val party = PhoneASource.kt("PartyDetailActivity.kt")
        for (key in listOf("STATE_SORT", "STATE_FROM", "STATE_SELECTED")) assertTrue(key, Regex("\\.(put|get)\\w+\\($key").findAll(party).count() >= 2)
        assertTrue(PhoneASource.kt("KhataActivity.kt").contains("b.getLongArray(\"k_picked\")"))
        assertTrue(PhoneASource.kt("ImportContactsActivity.kt").contains("getStringArrayList(KEY_PICKED)"))
    }

    /** H3-05: a range chosen as "this month" is worked out again each time the list is read. */
    @Test
    fun `a named range is read as it is now`() {
        // The Khata list has no day filter any more (RK-111, the owner's yes 22 Dec 2026).
        assertFalse(PhoneASource.kt("KhataActivity.kt").contains("DateRangeFilter"))
        assertTrue(PhoneASource.kt("PartyDetailActivity.kt").contains("val range = entryDateRange.current()"))
    }
}

/** RK-097: a HorizontalScrollView swallows the tap, so the row inside it and every chip carry it. */
class TodayStripTapTest {
    @Test
    fun `the strip's row and its chips open notifications`() {
        val home = PhoneASource.kt("MainActivity.kt")
        assertFalse(home.contains("(R.id.todayStrip).setOnClickListener"))
        assertTrue(home.contains("(R.id.todayChips).setOnClickListener { startActivity(Intent(this, AlertsActivity::class.java)) }"))
        assertTrue(PhoneASource.body(home, "private fun paintToday(").contains("setOnClickListener { startActivity(Intent(this@MainActivity, AlertsActivity::class.java)) }"))
        assertTrue(PhoneASource.dp(PhoneASource.view("activity_main", "todayChips").getAttribute("android:minHeight"))!! >= 48f)
    }
}

/** RK-098: Home reads its figure, and only while it is shown. */
class HomeBalanceSpokenTest {
    @Test
    fun `the figure is spoken when shown and never when hidden`() {
        val paint = PhoneASource.body(PhoneASource.kt("MainActivity.kt"), "private fun renderBalance()")
        val spoken = paint.substringAfter("(R.id.balanceRow).contentDescription =").substringBefore("ivEye.")
        val hidden = spoken.substringAfter("if (hidden)").substringBefore("\n            else")
        assertTrue(hidden.contains("R.string.balance_show") && !hidden.contains("tvNetBalance"))
        val shown = spoken.substringAfter("\n            else")
        assertTrue(shown.contains("tvNetBalance.text") && shown.contains("R.string.balance_hide"))
    }
}

class SpokenStateTest {
    @Test
    fun `the bell says its count and the ticks say selected`() {
        assertTrue(PhoneASource.kt("MainActivity.kt").contains("Digits.string(resources, R.string.bell_count, n)"))
        assertTrue(PhoneASource.kt("ui/ContactAdapter.kt").contains("setStateDescription(holder.row, if (row.isSelected)"))
        val khata = PhoneASource.body(PhoneASource.kt("KhataActivity.kt"), "private fun renderFilterState()")
        assertTrue(khata.contains("setStateDescription(box, if (on)"))
    }
}

/** RK-288: a picked customer is told by a tick and in words, not by a tint. */
class SelectedStateSpokenTest {
    @Test
    fun `a picked row wears a tick and says so`() {
        PhoneASource.view("item_party", "ivPicked")
        val row = PhoneASource.kt("ui/PartyAdapter.kt")
        assertTrue(row.contains("holder.itemView.isSelected = picked"))
        assertTrue(row.contains("holder.ivPicked.visibility = if (picked)"))
        assertTrue(row.contains("setStateDescription(holder.itemView, if (picked) ctx.getString(R.string.state_selected) else null)"))
    }
}

/** RK-098: the camera on the face is the one way to a photo that exists: a real target with a name. */
class AvatarBadgeTargetTest {
    @Test
    fun `the badge is named and its touch room is 48dp`() {
        val badge = PhoneASource.view("activity_party_detail", "ivAvatarCameraBadge")
        assertEquals("@string/cd_change_photo", badge.getAttribute("android:contentDescription"))
        assertTrue(PhoneASource.dp(badge.getAttribute("android:layout_width"))!! + 16f >= 48f)
        assertTrue(PhoneASource.kt("PartyDetailActivity.kt").contains("head.touchDelegate = android.view.TouchDelegate(r, v)"))
    }
}

/** RK-104: a book that could not be read is said, with Try again; never an empty list. */
class AlertsReadFailedTest {
    @Test
    fun `both readers tell a failed read from an empty one`() {
        val screen = PhoneASource.body(PhoneASource.kt("AlertsActivity.kt"), "private fun fill()")
        assertTrue(screen.indexOf("ReadFailedRow.add(list)") in 0 until screen.indexOf("alerts.isEmpty()"))
        val home = PhoneASource.body(PhoneASource.kt("MainActivity.kt"), "override fun onResume()")
        assertFalse(home.contains("catch (e: Exception) { emptyList() }"))
        assertTrue(home.contains("if (alerts == null) \"!\""))
        assertTrue(PhoneASource.raw("view_read_failed_row").contains("@string/try_again"))
        assertTrue(PhoneASource.kt("NotebookActivity.kt").contains("if (wordsFailed) ReadFailedRow.add(list) { reload() }"))
    }
}

/** H4-13 and H3-04: no figures of the shop for a cashier in the bell, and a backup dated ahead of now is an old one. */
class BellRoleTest {
    private val bell = PhoneASource.kt("data/HomeAlerts.kt")

    @Test
    fun `the cash-flow row needs the reports permission wherever it is added`() {
        assertTrue(bell.contains("val mayReadFigures = Access.can(Access.Permission.REPORTS)"))
        val added = bell.lines().filter { it.contains("it.kind == Kind.CASHFLOW") }
        assertTrue(added.isNotEmpty() && added.all { it.trim().startsWith("if (mayReadFigures)") })
    }

    @Test
    fun `a last backup in the future hides nothing`() {
        assertTrue(bell.contains("val ahead = stamped > now"))
        assertTrue(bell.contains("val last = if (ahead) 1L else stamped"))
        assertTrue(bell.contains("DeviceClock.elapsed(last, now)"))
    }

    @Test
    fun `what the backups found out has its rows`() {
        for (mark in listOf("BackupMarks.unreadableSince(context)", "BackupMarks.copyFailedSince(context)", "BackupMarks.damagedShop(context)")) assertTrue(mark, bell.contains(mark))
    }
}

/** H4-12: the first signature is free; replacing one asks and is written in Who did what. */
class SignatureRetakeGateTest {
    @Test
    fun `a signature already there is replaced only by whoever may change the book`() {
        val source = PhoneASource.kt("EntryDetailActivity.kt")
        val take = PhoneASource.body(source, "private fun takeSignature()")
        assertTrue(take.contains("if (signed) com.innovation313.roshankhata.ui.AccessUi.edit(this@EntryDetailActivity, dao) { drawSignature(replaces = true) }"))
        val draw = PhoneASource.body(source, "private fun drawSignature(")
        assertTrue(draw.contains("if (saved && replaces)") && draw.contains("AuditAction.SIGNATURE_REPLACED"))
    }
}

/** RK-206: which way a line went is always said; the shop's own words come after it. */
class MeraKhataLineSideTest {
    @Test
    fun `took or paid leads every line`() {
        val card = PhoneASource.kt("MeraKhataActivity.kt")
        assertFalse(card.contains("l.words ?: getString("))
        assertTrue(card.contains("side, l.words?.takeIf { it.isNotBlank() }"))
    }
}

/** RK-117: every box has a name that stays when it is filled, and the keyboard's key says what comes next. */
class EveryInputNamedTest {
    private fun boxes(layout: String) = PhoneASource.views(layout).filter { it.tagName.endsWith("EditText") || it.tagName.endsWith("AutoCompleteTextView") }

    @Test
    fun `each box has a label tied to it, a named frame or a hint`() {
        for (layout in PhoneASource.layouts) {
            val labels = PhoneASource.views(layout).map { it.getAttribute("android:labelFor").substringAfter('/') }.toSet()
            for (box in boxes(layout)) {
                val id = box.getAttribute("android:id").substringAfter('/')
                val framed = (box.parentNode as? Element)?.tagName?.endsWith("TextInputLayout") == true
                assertTrue("$layout: $id has no name", id in labels || framed || box.hasAttribute("android:hint") || id == "etAmount")
            }
        }
        for ((layout, ids) in mapOf(
            "dialog_add_party" to listOf("etName", "etPhone", "etFatherName", "etVillage"),
            "dialog_edit_party" to listOf("etEditName", "etEditPhone", "etEditFatherName", "etEditVillage", "etEditNote"),
            "dialog_add_entry" to listOf("etNote", "etItemName", "etUnit", "etQuantity", "etRate"),
            "dialog_reminder_preview" to listOf("etMessage")
        )) for (id in ids) assertTrue("$layout: $id", PhoneASource.raw(layout).contains("android:labelFor=\"@+id/$id\""))
    }

    @Test
    fun `a limit never cuts what the book already holds`() {
        for (screen in listOf("PartyDetailActivity.kt", "EntryDetailActivity.kt")) {
            assertFalse(screen, Regex("(etNote|etEditNote|etPaymentRef|etVillage|etFather|etPhone)\\.setText\\((e|party)\\.").containsMatchIn(PhoneASource.kt(screen)))
        }
        assertTrue(PhoneASource.kt("ui/BoxFill.kt").contains("BoxLimits.roomFor(this, whole.length)\n    setText(whole)"))
        assertTrue(PhoneASource.kt("ui/BoxLimits.kt").contains("it.max < longest) InputFilter.LengthFilter(longest)"))
    }
}

class ImeActionDeclaredTest {
    @Test
    fun `every one-line box declares its key and a search box a search key`() {
        for (layout in PhoneASource.layouts) for (box in PhoneASource.views(layout)) {
            if (!box.tagName.endsWith("EditText") && !box.tagName.endsWith("AutoCompleteTextView")) continue
            if (box.getAttribute("android:inputType").contains("textMultiLine")) continue
            // The set-up page chains its own boxes (FormFocus.chain).
            if (layout == "activity_shop_name") continue
            val id = box.getAttribute("android:id").substringAfter('/')
            val action = box.getAttribute("android:imeOptions")
            assertTrue("$layout: $id declares no keyboard action", action.contains("action"))
            if (id.contains("Search")) assertTrue("$layout: $id", action.contains("actionSearch"))
        }
    }
}

/** RK-289, RK-108, RK-279: no height that cuts enlarged text, 48dp for a finger, 11sp the smallest word. */
class FixedHeightTextTest {
    @Test
    fun `the bell's count grows with its text`() {
        val badge = PhoneASource.view("activity_main", "tvAlertBadge")
        assertEquals("wrap_content", badge.getAttribute("android:layout_height"))
        assertEquals("18dp", badge.getAttribute("android:minHeight"))
        assertEquals("wrap_content", PhoneASource.view("dialog_add_entry", "calcBack").getAttribute("android:layout_height"))
    }

    @Test
    fun `no word is set under 11sp or may shrink under it`() {
        for (layout in PhoneASource.layouts) for (v in PhoneASource.views(layout)) for (a in listOf("android:textSize", "app:autoSizeMinTextSize")) {
            val size = PhoneASource.sp(v.getAttribute(a)) ?: continue
            assertTrue("$layout ${v.getAttribute("android:id")} $a=$size", size >= 11f)
        }
        // The totals are drawn whole whatever their size (WholeTextView, BC-2563): 12 sp is its floor for every other text.
        for (id in listOf("tvTotalGet", "tvTotalGive")) assertEquals("com.innovation313.roshankhata.ui.WholeTextView", PhoneASource.view("activity_khata", id).tagName)
    }

    @Test
    fun `buttons of these layouts are 48dp for a finger`() {
        for (layout in PhoneASource.layouts) for (v in PhoneASource.views(layout)) {
            val id = v.getAttribute("android:id").substringAfter('/')
            // Hudhud's own bar on Home belongs to his files.
            if (!v.tagName.endsWith("Button") || v.tagName.endsWith("RadioButton") || id.contains("Hudhud")) continue
            for (a in listOf("android:layout_height", "android:layout_width", "android:minHeight")) {
                val size = PhoneASource.dp(v.getAttribute(a)) ?: continue
                if (size > 0f) assertTrue("$layout: $id $a=$size", size >= 48f)
            }
        }
    }
}

/** A-06: two old bills of one day share 00:00, so the earliest row is the last of the book's order, not the smallest time. */
class StatementOpeningFromLastRowTest {
    @Test
    fun `the opening balance is taken from the last row`() {
        val source = PhoneASource.kt("PartyDetailActivity.kt")
        assertTrue(source.contains("openingBalance = allRows.lastOrNull()?.let { r ->"))
        assertFalse(source.contains("allRows.minByOrNull"))
    }
}

/** H4-07: of a customer and a supplier only the customer's account can be the one kept, or closed days' cash would move. */
class MergeKeepsTheCustomerTest {
    @Test
    fun `a mixed group offers only the customers to keep`() {
        val merge = PhoneASource.body(PhoneASource.kt("DuplicateCustomersActivity.kt"), "private fun reviewGroup(")
        assertTrue(merge.contains("val mayStay = if (mixed) group.members.filter { it.isCustomer } else group.members"))
        assertTrue(merge.contains("confirmMerge(group, group.members.indexOf(mayStay[chosen]))"))
        assertTrue(merge.contains("R.string.merge_different_kinds"))
    }
}
