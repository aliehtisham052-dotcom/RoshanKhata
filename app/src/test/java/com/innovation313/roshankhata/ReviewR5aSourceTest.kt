package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The review of 23 Dec 2026, group R5a (shops, profile, settings, forms): each class is held where the phone's own code does it. */
class ReviewR5aSourceTest {
    private fun code(name: String) = PhoneSources.code(PhoneSources.kt(name))
    private fun body(file: String, name: String) = PhoneSources.body(code(file), name)
    private fun ordered(text: String, vararg parts: String) {
        var at = 0
        for (p in parts) { val i = text.indexOf(p, at); assertTrue("missing after $at: $p", i >= 0); at = i + p.length }
    }

    // BC-3360: a shop is never deleted after Cancel
    @Test fun `the work is locked and said before it starts, and a closed question deletes nothing`() {
        ordered(body("BusinessSwitchActivity.kt", "showDeleteConfirm"), "TypeToConfirm.working(dialog, R.string.deleting_now)", "endSharingThenDelete(")
        ordered(body("BusinessSwitchActivity.kt", "endSharingThenDelete"), "endSharingOf(", "!dialog.isShowing) return@launch", "if (end.left.isEmpty()) { deleteNow(")
        val lock = body("ui/TypeToConfirm.kt", "working")
        for (p in listOf("et.isEnabled = false", "setCancelable(false)", "BUTTON_NEGATIVE)?.isEnabled = false", "isEnabled = false }")) assertTrue(p, p in lock)
        assertTrue("a letter typed again never brings the button back", "et.isEnabled && matches(" in code("ui/TypeToConfirm.kt"))
        assertTrue("the sharing is asked back once", "sharingAsked = true" in body("BusinessSwitchActivity.kt", "deleteNow"))
    }

    // BC-3361: the register of shops says when it was not written
    @Test fun `no write of the register goes unheard`() {
        val shops = code("data/Businesses.kt")
        assertEquals("the one place that commits", 1, Regex("""\.commit\(\)""").findAll(shops).count())
        val keep = body("data/Businesses.kt", "keep")
        ordered(keep, "if (edit.commit()) return", ".apply()", "throw java.io.IOException(")
        assertTrue("an unreadable list is kept aside", "putString(KEY_ASIDE, raw)" in body("data/Businesses.kt", "save"))
        ordered(body("data/Businesses.kt", "rename"), "save(context", "setNameOf(")
    }

    @Test fun `a deleted shop takes down its own notices only, after it may be deleted`() {
        val delete = body("data/Businesses.kt", "delete")
        assertFalse("cancelAll" in delete)
        ordered(delete, "require(canDelete(", "otherShopIds(id)")
    }

    // BC-3362: a shop with no name is never offered the app's
    @Test fun `rename opens with the shop's own name`() =
        assertTrue("promptRename(b.id, Businesses.displayName(this, b))" in body("BusinessSwitchActivity.kt", "showBusinessOptions"))

    // BC-3363: what is in the book is never told as "not saved"
    @Test fun `a window gone with a turned phone turns no saved row into a failed one`() {
        val save = body("ui/FormGuard.kt", "onSaveWrite")
        ordered(save, "pending.write()", "if (failure == null)", "runCatching { pending.onWritten() }", "runCatching { if (dialog.isShowing) dialog.dismiss() }", "onFailed(failure)")
        // Every other form that writes on AppScope and then closes itself: guarded, or the screen is asked first.
        val bare = Regex("""AppScope\.launch[^\n]*\{""")
        for ((name, text) in PhoneSources.all()) for (m in bare.findAll(text)) {
            var i = m.range.last + 1; var depth = 1
            while (depth > 0 && i < text.length) { if (text[i] == '{') depth++; if (text[i] == '}') depth--; i++ }
            val block = PhoneSources.code(text.substring(m.range.first, i))
            for (d in Regex("""dialog\.dismiss\(\)""").findAll(block)) {
                val before = block.substring(0, d.range.first)
                assertTrue("$name: a bare dismiss() after a write", before.endsWith("runCatching { ") || before.endsWith("dialog.isShowing) ") || "activity.isDestroyed) return" in before)
            }
        }
    }

    // BC-3364: no number box drops the comma that marks a fraction
    @Test fun `every number box of every layout and form takes the shop's own decimal mark`() {
        val layouts = java.io.File("src/main/res/layout").listFiles().orEmpty().filter { Regex("numberDecimal|android:digits").containsMatchIn(it.readText()) }
        assertTrue(layouts.size >= 14)
        for (f in layouts) {
            Regex("""android:digits="([^"]*)"""").findAll(f.readText()).forEach { assertEquals("${f.name}: only the pad's characters, which DecimalBoxes widens", "0123456789.+−×÷*/-%", it.groupValues[1]) }
            val opened = PhoneSources.all().filter { "R.layout.${f.nameWithoutExtension}" in it.second }
            assertTrue(f.name, opened.isNotEmpty() && opened.all { "relax(" in it.second || "setContentView(R.layout.${f.nameWithoutExtension}" in it.second })
        }
        assertTrue("setRawInputType keeps the box's own keys", "TYPE_CLASS_PHONE" in body("ui/DecimalBoxes.kt", "widen"))
        assertTrue("a per cent is read as one", "Calc.evalPercent(etDiscount" in code("InvoiceEditorActivity.kt"))
    }

    // BC-3365: the payment code on the papers changes only on his word
    @Test fun `the question comes before the code is replaced, and again after a turned phone`() {
        val screen = code("BusinessSettingsActivity.kt")
        val ask = body("BusinessSettingsActivity.kt", "askQr")
        assertFalse("nothing is replaced or removed by asking", "saveQr(" in ask || "removeQr(" in ask)
        ordered(ask, "qrWaiting = uri", "readQr(", "R.string.qr_confirm_title", "setNegativeButton(R.string.cancel)", "keepQr(uri)")
        assertEquals("one place keeps it", 1, Regex("""BusinessProfile\.saveQr\(""").findAll(screen).count())
        assertTrue("saveQr(" in body("BusinessSettingsActivity.kt", "keepQr"))
        assertTrue("qr_waiting" in body("BusinessSettingsActivity.kt", "onSaveInstanceState") && "getString(\"qr_waiting\")?.let { askQr(" in screen)
    }

    // BC-3366: every way the shop is paid leaves its name in Who did what
    @Test fun `a changed detail is logged wherever it is changed`() {
        val screen = code("BusinessSettingsActivity.kt")
        for (p in listOf("logNames.zip(saved)", "ShopDetailsLog.QR)", "ShopDetailsLog.COUNTRY)", "ShopDetailsLog.CURRENCY)", "ShopDetailsLog.CALENDAR)")) assertTrue(p, p in screen)
        assertEquals("the boxes and their names are one list's length", 11, body("BusinessSettingsActivity.kt", "current").let { Regex("listOf\\(NAME,[^)]*\\)").find(screen)!!.value.split(",").size })
        val pc = java.io.File("../desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/ShopDetailsPane.kt").readText()
        assertTrue("onChanged(changed)" in pc && "ShopDetailsLog.QR" in pc)
    }

    // BC-3367: the profile's page says what the papers print
    @Test fun `the preview follows the country and the header's own rule, and an empty sign is not Rs`() {
        assertTrue("countryChanged()" in body("BusinessSettingsActivity.kt", "chooseCountry"))
        assertTrue("Format.initials(name) else \"R\"" in body("BusinessSettingsActivity.kt", "refreshPreviewText"))
        assertTrue("Format.initials(shopName) else \"R\"" in code("data/InvoiceTemplateKit.kt"))
        ordered(body("BusinessSettingsActivity.kt", "typeCurrency"), "if (sign.isBlank())", "return@onSave false", "setCurrency(")
        assertTrue("the seal is drawn off the main thread", "sealDraw.show(pause" in body("BusinessSettingsActivity.kt", "showSealInPreview"))
    }

    @Test fun `the statement's form warns about each wrong number, on its box`() {
        val form = code("ui/StatementDetails.kt")
        ordered(form, "doubtSaid != seen", "box.error = why")
        assertFalse("warned" in form)
    }

    // BC-3368: a restored logo is not the made one
    @Test fun `another logo put in place takes the made design away`() =
        ordered(code("data/BackupImages.kt"), "logoBefore", "putInPlace(", "!logoBefore.contentEquals(target.readBytes())) BusinessProfile.setLogoDesign(context, null)")

    // BC-3369 (R5b-04 to 08, 02, 10): words that stay true with live sync on, a button that says what it does, a phone kept whole
    @Test fun `no page says the book is on this phone alone or that only one phone writes`() {
        fun words(folder: String, key: String) = Regex("name=\"$key\"[^>]*>([^<]*)<").find(java.io.File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
        assertFalse("only on this phone" in words("values", "waris_off_note"))
        assertFalse("One phone writes" in words("values", "viewer_subtitle"))
        assertFalse("Nothing is uploaded" in words("values", "contacts_point_not_uploaded"))
        for (f in java.io.File("src/main/res").listFiles().orEmpty().filter { java.io.File(it, "strings.xml").exists() && it.name.startsWith("values") })
            assertTrue("${f.name}: the button is named as it is written", words(f.name, "link_goods") in words(f.name, "no_products"))
        assertTrue("@string/alias_clear_all" in PhoneSources.tag(PhoneSources.layout("activity_notebook"), "btnAliasClear"))
    }

    @Test fun `the setup's boxes take what the profile's take`() {
        fun most(layout: String, id: String) = Regex("""maxLength="(\d+)"""").find(PhoneSources.tag(PhoneSources.layout(layout), id))!!.groupValues[1].toInt()
        assertTrue(most("activity_shop_name", "etShopPhone") >= most("activity_business_settings", "etBusinessPhone"))
        assertTrue(most("activity_shop_name", "etShopName") >= most("activity_business_settings", "etBusinessName"))
    }

    // BC-3371 to 3374: the smaller ones, each held where it is done
    @Test fun `what stood beside the replaced book goes with it`() {
        assertTrue("remove(\"excluded_\"" in body("data/Backup.kt", "forgetReminderSteps"))
        assertTrue("excluded_" in code("RateListActivity.kt"))
    }

    @Test fun `a file or picture that failed is said to have failed, and one that is whole is not`() {
        val save = body("data/Downloads.kt", "save")
        ordered(save, "DISPLAY_NAME), null, null, null)", "runCatching { notifyDone(context, kept", "/\$kept\"")
        assertTrue("out.delete(); throw e" in save)
        assertTrue("ImageFiles.writePng(cropped, f)) f else" in code("ImageCropActivity.kt"))
        assertTrue("catch (e: OutOfMemoryError)" in code("data/PhotoDecode.kt") && "catch (e: Exception)" !in code("data/BusinessProfile.kt"))
    }

    @Test fun `pages of choices go with their screen, and a chosen photo can be enlarged`() {
        for (f in listOf("ui/TradePicker.kt", "ui/CountryPicker.kt")) assertTrue(f, "DialogLife.bind(activity, dialog)" in code(f))
        assertTrue("KeptPhoto.zoom(" in body("BillsActivity.kt", "showBillPhoto") && "zoom(activity, bitmap, title)" in body("ui/KeptPhoto.kt", "show"))
        assertTrue("newest?.get() !== bar) return" in code("ui/SavedCard.kt"))
    }

    @Test fun `one rule for a stored text longer than its box`() {
        for (f in listOf("ui/KeptText.kt", "ui/WholeText.kt", "ui/BoxFill.kt")) assertTrue(f, "BoxLimits.roomFor(this" in code(f))
        assertFalse("no limit is thrown away", "filterNot" in code("ui/BoxLimits.kt"))
        for ((l, id) in listOf("dialog_add_entry" to "etItemName", "dialog_add_entry" to "etUnit", "dialog_edit_entry" to "etEditItemName", "dialog_edit_entry" to "etEditUnit"))
            assertTrue("$l $id", "android:maxLength" in PhoneSources.tag(PhoneSources.layout(l), id))
    }
}
