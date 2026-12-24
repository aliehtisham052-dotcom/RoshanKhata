package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.innovation313.roshankhata.data.ShopCalendar
import com.innovation313.roshankhata.data.ShopCountry
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.data.ShopSettings
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A Business Profile being typed and not yet saved, kept while the app is open (Marhala 4, part 8 — the audit:
 * leaving the page lost what was typed; the phone asks before it lets typed changes go). Coming back finds it as
 * left, said as unsaved, with Save and Discard. One per business: keyed by that business's settings.
 */
private data class ProfileDraft(val values: Map<String, String>, val currency: String, val country: ShopCountry, val calendar: ShopCalendar.Kind)

/** The details by the names Who did what knows them by. */
private fun ProfileDraft.forLog(): Map<String, String?> = com.innovation313.roshankhata.data.ShopDetailsLog.run {
    linkedMapOf(
        NAME to values[W.business_name], NAME_URDU to values[W.business_name_urdu], ADDRESS to values[W.business_address],
        PHONE to values[W.bp_phone], EMAIL to values[W.bp_email], TAX to values[W.bp_strn], BANK to values[W.invoice_bank_name_hint],
        TITLE to values[W.invoice_bank_title_hint], IBAN to values[W.invoice_bank_iban_hint], WALLET to values[W.invoice_bank_jazzcash_hint],
        TERMS to values[W.invoice_terms], CURRENCY to currency, COUNTRY to country.name, CALENDAR to calendar.name
    )
}

private val profileDrafts = java.util.WeakHashMap<ShopSettings, ProfileDraft>()

/** The longest currency sign: more would push every figure out of its column. */
private const val SIGN_MOST = 5

/**
 * The shop's own details on the computer (KMP Phase 7d; Marhala 4, part 8 — the phone's sections): what is
 * printed on statements, invoices and reports, with the same keys as the phone's Business Profile, so a backup
 * carries them across both ways. The phone's four parts, each with its own help: Identity (names, phone, email,
 * address, the logo, country, currency, calendar), Getting paid (bank, wallet, the payment QR), Invoice &
 * statement (tax number, terms) and Stamp & signature. Saved together with one button; what is typed and not
 * saved waits ([ProfileDraft]). [onChanged] gets the names of the details changed, for Who did what (R5a-08). A picture is deleted only after the owner is told it cannot come back.
 */
@Composable
fun ShopDetailsPane(settings: ShopSettings, images: ProfileImages, onChanged: suspend (String) -> Unit = {}, onSaved: () -> Unit) {
    val c = LocalRoshanColors.current
    // One "version" per save, so the fields re-read what was actually stored (trimmed, blanks to null).
    var version by remember { mutableStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    // The shop's name taken out: every paper would print none, so it is asked first.
    var askNoName by remember { mutableStateOf(false) }

    val hints = mapOf(
        W.business_name to W.business_name_hint, W.business_name_urdu to W.business_name_urdu_hint,
        W.business_address to W.business_address_hint, W.bp_phone to W.bp_phone_hint,
        W.bp_strn to W.invoice_strn_hint, W.invoice_terms to W.invoice_terms_hint
    )
    val stored = remember(version) {
        ProfileDraft(
            linkedMapOf(
                W.business_name to settings.businessName().orEmpty(),
                W.business_name_urdu to settings.businessNameUrdu().orEmpty(),
                W.business_address to settings.businessAddress().orEmpty(),
                W.bp_phone to settings.businessPhone().orEmpty(),
                W.bp_email to settings.businessEmail().orEmpty(),
                W.invoice_bank_name_hint to settings.bankName().orEmpty(),
                W.invoice_bank_title_hint to settings.bankAccountTitle().orEmpty(),
                W.invoice_bank_iban_hint to settings.bankIban().orEmpty(),
                W.invoice_bank_jazzcash_hint to settings.bankJazzCash().orEmpty(),
                W.bp_strn to settings.strn().orEmpty(),
                W.invoice_terms to settings.termsAndConditions().orEmpty()
            ),
            settings.currency(), settings.country(),
            // All three of the phone's calendars (25 Oct 2026, the audit: a Gregorian/Hijri switch turned a
            // Solar Hijri shop Gregorian on its next Save).
            settings.calendar()
        )
    }
    var draft by remember(version) { mutableStateOf(profileDrafts[settings] ?: stored) }
    fun edit(next: ProfileDraft) {
        draft = next
        saved = false
        if (next == stored) profileDrafts.remove(settings) else profileDrafts[settings] = next
    }
    val unsaved = draft != stored

    fun save() {
        val now = draft
        val v = now.values
        val changed = com.innovation313.roshankhata.data.ShopDetailsLog.changed(stored.forLog(), now.forLog())
        // Fourteen small writes, each forced to the disk: off the window's thread, once per click.
        saving.run(scope) {
            withContext(Dispatchers.IO) {
                settings.setBusinessName(v[W.business_name])
                settings.setBusinessNameUrdu(v[W.business_name_urdu])
                settings.setBusinessAddress(v[W.business_address])
                settings.setBusinessPhone(v[W.bp_phone])
                settings.setBusinessEmail(v[W.bp_email])
                settings.setBankName(v[W.invoice_bank_name_hint])
                settings.setBankAccountTitle(v[W.invoice_bank_title_hint])
                settings.setBankIban(v[W.invoice_bank_iban_hint])
                settings.setBankJazzCash(v[W.invoice_bank_jazzcash_hint])
                settings.setStrn(v[W.bp_strn])
                settings.setTermsAndConditions(v[W.invoice_terms])
                settings.setCurrency(now.currency)
                settings.setCountry(now.country)
                settings.setCalendar(now.calendar)
                if (changed.isNotEmpty()) onChanged(changed)
            }
            // Money signs and dates on screen and on paper follow at once.
            settings.refreshDisplay()
            // What was typed while it was being written is still to be saved (23 Dec 2026, R6b-37): it was read over and lost.
            if (draft == now) profileDrafts.remove(settings) else profileDrafts[settings] = draft
            saved = draft == now
            version++
            onSaved()
        }
    }
    @Composable
    fun field(label: String, modifier: Modifier, lines: Boolean = true, help: String? = null) {
        // The wallet field names the shop's country's services (21 Oct 2026).
        val shown = if (label == W.invoice_bank_jazzcash_hint && draft.country.wallets.isNotBlank()) word(W.wallet_hint_country, draft.country.wallets) else word(label)
        FluentField(
            draft.values[label].orEmpty(), { v -> edit(draft.copy(values = draft.values + (label to v))) }, modifier,
            label = shown, placeholder = hints[label]?.let { word(it) }, help = help?.let { word(it) }, singleLine = lines,
            // A phone or wallet number stays left to right in an RTL window (R15, 23 Oct 2026).
            ltr = label == W.bp_phone || label == W.invoice_bank_jazzcash_hint
        )
    }
    val pictures = rememberPictureState(images)
    pictures.onQr = { scope.launch { withContext(Dispatchers.IO) { onChanged(com.innovation313.roshankhata.data.ShopDetailsLog.QR) } } }
    FluentPage(word(W.business_profile), word(W.business_settings_subtitle), actions = {
        if (unsaved) {
            Text(word(W.bp_unsaved), color = Look.warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            FluentButton(word(W.bp_leave_discard), { profileDrafts.remove(settings); draft = stored }, kind = ButtonKind.SUBTLE)
        } else if (saved) Text(word(W.profile_saved), color = Look.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        FluentButton(word(W.save), {
            if (draft.values[W.business_name].isNullOrBlank() && !stored.values[W.business_name].isNullOrBlank()) askNoName = true else save()
        }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = unsaved && !saving.busy)
    }) {
        // Identity: who the shop is, as every sheet prints it.
        Column(Modifier.fillMaxWidth().card().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CardTitle(word(W.bp_section_identity))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                field(W.business_name, Modifier.weight(1f))
                field(W.business_name_urdu, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                field(W.bp_phone, Modifier.weight(1f), help = W.bp_phone_help)
                // The phone's own advice: a shop email is better than a personal one.
                field(W.bp_email, Modifier.weight(1f), help = W.bp_email_help)
            }
            field(W.business_address, Modifier.fillMaxWidth(), lines = false)
            PictureRow(pictures, ProfileImages.Kind.LOGO, W.bp_logo, W.bp_logo_help)
            // The shop's country (21 Oct 2026): one pill per country in a row that scrolls; choosing one
            // also offers its currency when the shop still prints the default sign.
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(word(W.bp_country), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                val locale = java.util.Locale.getDefault()
                PillRow(Modifier.fillMaxWidth()) {
                    ShopCountry.choices(locale).forEach { ctry ->
                        val name = if (ctry == ShopCountry.OTHER) word(W.country_other) else ctry.displayName(locale)
                        FluentPill(name, ctry == draft.country) {
                            if (ctry != draft.country) {
                                // The currency and calendar follow a change of country while they are still the last
                                // country's own or the defaults (10 Nov 2026, the owner: Saudi Arabia chosen after
                                // Bangladesh kept BDT). One the owner set apart stays; both show at once in the draft.
                                val prev = draft.country
                                var next = draft.copy(country = ctry)
                                if (ctry != ShopCountry.OTHER && (next.currency == com.innovation313.roshankhata.data.Currency.DEFAULT || next.currency == prev.currencySign))
                                    next = next.copy(currency = ctry.currencySign)
                                if (ctry != ShopCountry.OTHER && (next.calendar == ShopCalendar.Kind.GREGORIAN || next.calendar == prev.calendar))
                                    next = next.copy(calendar = ctry.calendar)
                                edit(next)
                            }
                        }
                    }
                }
                Text(word(W.bp_country_help), color = c.textMuted, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FluentField(draft.currency, { edit(draft.copy(currency = it.take(SIGN_MOST))) }, Modifier.weight(1f), label = word(W.bp_currency), help = word(W.bp_currency_help))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(word(W.bp_calendar), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    PillRow(Modifier.fillMaxWidth()) {
                        ShopCalendar.Kind.values().forEach { k ->
                            FluentPill(word(calendarWord(k)), draft.calendar == k) { edit(draft.copy(calendar = k)) }
                        }
                    }
                    Text(word(W.bp_calendar_help), color = c.textMuted, fontSize = 12.sp)
                }
            }
        }
        // Getting paid: the payment box on invoices and statements, and the QR.
        Column(Modifier.fillMaxWidth().card().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CardTitle(word(W.bp_section_paid))
            Text(word(W.bp_paid_help), color = c.textMuted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                field(W.invoice_bank_name_hint, Modifier.weight(1f))
                field(W.invoice_bank_title_hint, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                field(W.invoice_bank_iban_hint, Modifier.weight(1f))
                field(W.invoice_bank_jazzcash_hint, Modifier.weight(1f))
            }
            PictureRow(pictures, ProfileImages.Kind.QR, W.bp_qr, W.bp_qr_help_pc)
        }
        // Invoice & statement: what every sheet carries at its foot.
        Column(Modifier.fillMaxWidth().card().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CardTitle(word(W.bp_section_docs))
            field(W.bp_strn, Modifier.fillMaxWidth(0.5f), help = W.bp_strn_help)
            field(W.invoice_terms, Modifier.fillMaxWidth(), lines = false, help = W.bp_terms_help)
        }
        // Stamp & signature, as the phone files them.
        Column(Modifier.fillMaxWidth().card().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(word(W.bp_section_seals))
            // The papers' one seal, as the phone asks it (10 Nov 2026, the owner): the Roshan Khata seal by default,
            // the shop's own stamp when chosen and kept, or none. Saved the moment it is chosen.
            val hasStamp = remember(pictures.version) { images.has(ProfileImages.Kind.STAMP) }
            var seal by remember(settings) { mutableStateOf(settings.sealChoice()) }
            val shown = seal.printed(hasStamp)
            Text(word(W.seal_choice_title), color = c.ink, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            Text(word(W.seal_choice_help_pc), color = c.textMuted, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    com.innovation313.roshankhata.data.SealChoice.APP to W.seal_choice_app,
                    com.innovation313.roshankhata.data.SealChoice.OWN to W.seal_choice_own,
                    com.innovation313.roshankhata.data.SealChoice.NONE to W.seal_choice_none
                ).forEach { (choice, label) ->
                    val usable = choice != com.innovation313.roshankhata.data.SealChoice.OWN || hasStamp
                    FluentPill(word(label), shown == choice, Modifier.alpha(if (usable) 1f else 0.45f)) {
                        // Written first: a full disk is said (the save scope), and the pill stays on what is kept.
                        if (usable) saving.run(scope) { withContext(Dispatchers.IO) { settings.setSealChoice(choice) }; seal = choice }
                    }
                }
            }
            if (!hasStamp) Text(word(W.seal_choice_own_needs), color = c.textMuted, fontSize = 12.sp)
            Text(word(W.bp_seals_help), color = c.textMuted, fontSize = 12.sp)
            PictureRow(pictures, ProfileImages.Kind.SIGNATURE, W.signature, W.no_signature_yet)
            PictureRow(pictures, ProfileImages.Kind.STAMP, W.stamp, W.no_stamp_yet)
        }
    }
    PictureDialogs(pictures)
    if (askNoName) AskDialog(word(W.business_name), word(W.biz_card_enter_name), word(W.save), onConfirm = { askNoName = false; save() }, onDismiss = { askNoName = false })
}

/**
 * The shop's four pictures for its sheets (Phase 10): logo, signature, stamp and payment QR. The text backup
 * carries no pictures (the owner's own rule), so the computer keeps its own, one set per business — which is
 * why deleting one asks first.
 */
private class PictureState(val images: ProfileImages) {
    var version by mutableStateOf(0)
    /** The payment QR was put in, changed or taken out. */
    var onQr: () -> Unit = {}
    /** The picture that could not be kept, or read, and the word that says so: under its own row, not at the page's foot. */
    var problem by mutableStateOf<Pair<ProfileImages.Kind, String>?>(null)
    /** A chosen picture waiting for the owner's crop (the phone's ImageCropActivity). */
    var cropping by mutableStateOf<Pair<ProfileImages.Kind, java.awt.image.BufferedImage>?>(null)
    /** A picture the owner asked to delete, and its name, waiting for his yes. */
    var deleting by mutableStateOf<Pair<ProfileImages.Kind, String>?>(null)
}

@Composable
private fun rememberPictureState(images: ProfileImages) = remember(images) { PictureState(images) }

/** One picture: what it is, its help, and Add / Change / Delete. */
@Composable
private fun PictureRow(state: PictureState, kind: ProfileImages.Kind, title: String, help: String) {
    val c = LocalRoshanColors.current
    // Read off the window's thread; until then the row says Change, not Add, where there is one.
    val read by androidx.compose.runtime.produceState<Pair<Boolean, androidx.compose.ui.graphics.ImageBitmap?>>(state.images.has(kind) to null, state.version, kind, state.images) {
        val bmp = withContext(Dispatchers.IO) { state.images.load(kind)?.image?.toComposeImageBitmap() }
        value = (bmp != null) to bmp
    }
    val (there, picture) = read
    val chooseTitle = word(W.bp_add)
    val name = word(title)
    val scope = rememberSaveScope()
    val opening = rememberSaving()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp).background(Look.subtle, Look.ctl), contentAlignment = Alignment.Center) {
            picture?.let { Image(it, contentDescription = name, modifier = Modifier.size(60.dp)) }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(name, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(word(help), color = c.textMuted, fontSize = 12.sp)
            state.problem?.takeIf { it.first == kind }?.let { StatusText(word(it.second), bad = true) }
        }
        FluentButton(word(if (there) W.bp_change else W.bp_add), icon = "ic_edit", enabled = !opening.busy, onClick = {
            val dialog = java.awt.FileDialog(null as java.awt.Frame?, chooseTitle, java.awt.FileDialog.LOAD)
            startIn(dialog, "Pictures")
            dialog.setFilenameFilter { _, n -> n.lowercase().let { it.endsWith(".png") || it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".bmp") || it.endsWith(".gif") } }
            dialog.file = "*.png;*.jpg;*.jpeg"
            dialog.isVisible = true
            val file = dialog.file
            // A phone's photo takes a moment to read: off the window's thread.
            if (file != null) opening.run(scope) {
                state.problem = null
                val img = withContext(Dispatchers.IO) { runCatching { Photos.readUpright(java.io.File(dialog.directory, file)) }.getOrNull() }
                if (img != null) state.cropping = kind to img else state.problem = kind to W.crop_load_failed
            }
        })
        Spacer(Modifier.width(8.dp))
        if (there) FluentButton(word(W.delete), { state.deleting = kind to name }, kind = ButtonKind.DANGER)
    }
}

/** The crop before a picture is kept, and the question before one is deleted. */
@Composable
private fun PictureDialogs(state: PictureState) {
    // Turned, searched for ink, cut and written off the window's thread: a 12-megapixel photo held it at every press (R6b-38).
    val scope = rememberSaveScope()
    val working = rememberSaving()
    state.cropping?.let { (kind, img) ->
        AppDialog(
            onCloseRequest = { state.cropping = null },
            onPreviewKeyEvent = escCloses { state.cropping = null },
            title = word(W.adjust_crop_title),
            state = androidx.compose.ui.window.rememberDialogState(width = fitW(760.dp), height = fitH(720.dp))
        ) {
            // A logo is kept whole to start; a signature, stamp or QR starts at its ink.
            // A photo taken sideways is turned here; the crop starts again for each turn.
            Column(Modifier.fillMaxSize()) {
            FluentButton(word(W.picture_rotate), {
                working.run(scope) {
                    val turned = withContext(Dispatchers.Default) { quarterTurn(img) }
                    if (state.cropping?.second === img) state.cropping = kind to turned
                }
            }, Modifier.padding(start = 16.dp, top = 10.dp), kind = ButtonKind.STANDARD, enabled = !working.busy)
            androidx.compose.runtime.key(img) {
            Box(Modifier.weight(1f)) {
            val start by androidx.compose.runtime.produceState<java.awt.Rectangle?>(null, img) {
                value = if (kind == ProfileImages.Kind.LOGO) java.awt.Rectangle(0, 0, img.width, img.height) else withContext(Dispatchers.Default) { InkBounds.of(img) }
            }
            start?.let { from -> CropWindowContent(img, from, onUse = { cut ->
                state.cropping = null
                working.run(scope) {
                    val kept = withContext(Dispatchers.IO) {
                        runCatching {
                            val tmp = java.io.File.createTempFile("rk-crop", ".png")
                            try {
                                javax.imageio.ImageIO.write(cut, "png", tmp) && state.images.set(kind, tmp)
                            } finally { tmp.delete() }
                        }.getOrDefault(false)
                    }
                    state.problem = if (kept) null else kind to W.crop_save_failed
                    if (kept && kind == ProfileImages.Kind.QR) state.onQr()
                    state.version++
                }
            }, onCancel = { state.cropping = null }) }
            }
            }
            }
        }
    }
    state.deleting?.let { (kind, name) ->
        AskDialog(name, word(W.pic_delete_body_pc), word(W.delete), onConfirm = {
            // Windows may hold the file: then it is still there, and that is said under its row.
            val gone = state.images.remove(kind)
            state.problem = if (gone) null else kind to W.cash_delete_failed
            if (gone && kind == ProfileImages.Kind.QR) state.onQr()
            state.deleting = null
            state.version++
        }, onDismiss = { state.deleting = null }, danger = true)
    }
}

/** [img] turned a quarter to the right. */
internal fun quarterTurn(img: java.awt.image.BufferedImage): java.awt.image.BufferedImage {
    val out = java.awt.image.BufferedImage(img.height, img.width, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val g = out.createGraphics()
    try {
        g.translate(img.height, 0)
        g.rotate(Math.PI / 2)
        g.drawImage(img, 0, 0, null)
    } finally { g.dispose() }
    return out
}

/** A calendar's name, as the phone's Business Profile says it. */
internal fun calendarWord(kind: ShopCalendar.Kind): String = when (kind) {
    ShopCalendar.Kind.GREGORIAN -> W.calendar_gregorian
    ShopCalendar.Kind.HIJRI -> W.calendar_hijri
    ShopCalendar.Kind.JALALI -> W.calendar_jalali
}
