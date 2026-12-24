package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.CardLanguage
import com.innovation313.roshankhata.data.ShopSettings
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.desktop.poster.PosterContact
import com.innovation313.roshankhata.desktop.poster.PosterDraw
import com.innovation313.roshankhata.desktop.poster.PosterFields
import com.innovation313.roshankhata.desktop.poster.PosterInput
import com.innovation313.roshankhata.desktop.poster.PosterOccasion
import com.innovation313.roshankhata.desktop.poster.PosterWords
import com.innovation313.roshankhata.desktop.poster.TradeVocab
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.desktopWords
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.Properties
import javax.imageio.ImageIO

/** What the poster form keeps, per business: the language, the design, each design's words and choices. */
private class PosterPrefs(private val file: File) {
    private var p = read()
    private fun read() = Properties().apply { if (file.isFile) file.reader(Charsets.UTF_8).use { load(it) } }
    fun get(key: String): String? = p.getProperty(key)
    /** Writes [values] into the file as it is now: a restore may have changed it under an open page. */
    fun set(values: Map<String, String?>) {
        p = read()
        values.forEach { (k, v) -> if (v == null) p.remove(k) else p.setProperty(k, v) }
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writer(Charsets.UTF_8).use { p.store(it, "Roshan Khata poster") }
        // Swapped in one step (21 Oct 2026): Windows will not rename over a file, and the old way deleted
        // the old one first — a power cut in between left neither.
        replaceAtomically(tmp, file)
    }
}

/** "9:30", "9.30", "21:30" or "8:30 PM" to minutes after midnight; null when it is not a time. */
internal fun posterMinutes(text: String): Int? {
    val m = Regex("""^\s*(\d{1,2})(?:[:.](\d{2}))?\s*(?:([ap])\.?m\.?)?\s*$""", RegexOption.IGNORE_CASE)
        .find(com.innovation313.roshankhata.data.Digits.toLatin(text)) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].ifEmpty { "0" }.toInt()
    if (min !in 0..59) return null
    return when (m.groupValues[3].lowercase(Locale.ROOT)) {
        "a" -> if (h in 1..12) h % 12 * 60 + min else null
        "p" -> if (h in 1..12) (h % 12 + 12) * 60 + min else null
        else -> if (h in 0..23) h * 60 + min else null
    }
}

/**
 * The figure typed in a poster's box when it is within [range]; [blank] for an empty box; null when it is not one the
 * poster can say. It was forced into the range in silence: 95% was printed as 90% (22 Dec 2026, the audit).
 */
internal fun posterNumber(text: String, range: IntRange, blank: Int? = null): Int? =
    if (text.isBlank()) blank else com.innovation313.roshankhata.data.Digits.toLatin(text).trim().toIntOrNull()?.takeIf { it in range }

/** The things a New stock poster names, as typed; only the first [PosterFields.MAX_ITEMS] are printed. */
internal fun posterItems(text: String): List<String> = text.split(',', '،', '\n').map { it.trim() }.filter { it.isNotEmpty() }

private val OFFER_PERCENT = 1..90
private val OFFER_DAYS = 0..30
private val EID_DAYS = 0..10

internal fun posterClock(minutes: Int): String = "%d:%02d".format(Locale.ROOT, minutes / 60, minutes % 60)

/** Weekly holidays as kept ("1,6"), or null when never kept; days outside Calendar's 1..7 are dropped. */
internal fun posterDays(text: String?): Set<Int>? =
    text?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.filter { it in 1..7 }?.toSet()

/** Two times side by side: from and to (a break, the Ramazan day or night, the shop's hours). */
@Composable
private fun TimePair(from: String, onFrom: (String) -> Unit, to: String, onTo: (String) -> Unit, fromHint: String, toHint: String,
                     fromLabel: String = word(W.poster_opens), toLabel: String = word(W.poster_closes)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) { PosterField(from, onFrom, fromLabel, fromHint, error = timeError(from)) }
        Column(Modifier.weight(1f)) { PosterField(to, onTo, toLabel, toHint, error = timeError(to)) }
    }
}

/** Under a time box that holds no time: how to write one. */
@Composable
private fun timeError(text: String): String? = if (posterMinutes(text) == null) word(W.poster_time_bad) else null

/**
 * The phone's Poster & Status on the computer: the same eleven designs
 * (generated from the phone's files, drawn on the gfx stand-in), in any of
 * the app's nine languages as on the phone (21 Oct 2026), the shop's name, phone and logo from its profile. The heroes are
 * drawn flat here (the phone's are 3D). Saved as a 1080 x 1920 picture to
 * put on WhatsApp Status. Drawn on this computer; nothing is uploaded.
 */
@Composable
fun PosterPane(settings: ShopSettings, images: ProfileImages, home: File, businessId: Long, words: Words) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val prefs = remember(businessId) { PosterPrefs(File(home, "poster_b$businessId.properties")) }
    // The poster's own language, the app's when none was chosen (the phone's rule).
    var posterLang by remember(businessId) { mutableStateOf(CardLanguage.of(prefs.get("lang")) ?: CardLanguage.forApp(Locale.getDefault())) }
    val lang = posterLang.code
    val ur = posterLang == CardLanguage.URDU
    val posterWords = remember(lang) { desktopWords(posterLang.locale) }
    fun context() = Context(posterWords, settings, images, posterLang.rtl, posterLang.locale)
    var occasion by remember(businessId) { mutableStateOf(PosterOccasion.byKey(prefs.get("occasion"))) }
    fun k(key: String) = "${occasion.key}.$lang.$key"
    // The design's own words in the poster's language; New stock's follow the shop's trade (NewStockWords, 13 Nov 2026).
    val trade = TradeVocab.key(settings)
    // An Announcement has no words of its own: its boxes start empty with the hint in them (BC-3254: they were filled with
    // the hints, and "Write your heading here" was saved and sent as the poster).
    fun originalTitle(o: PosterOccasion) = if (o.hasWords) o.titleIn(context(), trade) else ""
    fun originalMessage(o: PosterOccasion) = if (o.hasWords) o.messageIn(context(), trade) else ""
    var title by remember(businessId, lang, occasion) { mutableStateOf(prefs.get(k("title")) ?: originalTitle(occasion)) }
    var message by remember(businessId, lang, occasion) { mutableStateOf(prefs.get(k("message")) ?: originalMessage(occasion)) }

    val d = PosterFields()
    fun flag(key: String, def: Boolean) = prefs.get(key)?.toBooleanStrictOrNull() ?: def
    var items by remember(businessId) { mutableStateOf(prefs.get("items").orEmpty()) }
    var eidDays by remember(businessId) { mutableStateOf(prefs.get("eidDays") ?: "0") }
    var ramazanHours by remember(businessId) { mutableStateOf(flag("ramazanHours", d.ramazanHours)) }
    var urgentPhone by remember(businessId) { mutableStateOf(flag("urgentPhone", d.urgentPhone)) }
    var opens by remember(businessId) { mutableStateOf(prefs.get("opens") ?: posterClock(d.opens)) }
    var closes by remember(businessId) { mutableStateOf(prefs.get("closes") ?: posterClock(d.closes)) }
    var prayerBreak by remember(businessId) { mutableStateOf(flag("prayerBreak", d.prayerBreak)) }
    // The times and reasons the phone lets the owner set (25 Oct 2026, the audit: on Windows the Closed, Hours and
    // Ramazan posters printed the defaults — 9:00, a 1:00 to 2:30 break, the country's weekly day off).
    var reason by remember(businessId) { mutableStateOf(prefs.get("reason") ?: d.reason) }
    var reasonText by remember(businessId) { mutableStateOf(prefs.get("reasonText").orEmpty()) }
    var reopen by remember(businessId) { mutableStateOf(prefs.get("reopen") ?: d.reopen) }
    var reopenAt by remember(businessId) { mutableStateOf(prefs.get("reopenAt") ?: posterClock(d.reopenAt)) }
    var breakFrom by remember(businessId) { mutableStateOf(prefs.get("breakFrom") ?: posterClock(d.breakFrom)) }
    var breakTo by remember(businessId) { mutableStateOf(prefs.get("breakTo") ?: posterClock(d.breakTo)) }
    var holidays by remember(businessId) { mutableStateOf(posterDays(prefs.get("holidays")) ?: d.holidays) }
    var dayFrom by remember(businessId) { mutableStateOf(prefs.get("dayFrom") ?: posterClock(d.dayFrom)) }
    var dayTo by remember(businessId) { mutableStateOf(prefs.get("dayTo") ?: posterClock(d.dayTo)) }
    var afterTaraweeh by remember(businessId) { mutableStateOf(flag("afterTaraweeh", d.afterTaraweeh)) }
    var nightFrom by remember(businessId) { mutableStateOf(prefs.get("nightFrom") ?: posterClock(d.nightFrom)) }
    var nightTo by remember(businessId) { mutableStateOf(prefs.get("nightTo") ?: posterClock(d.nightTo)) }
    var offerPercent by remember(businessId) { mutableStateOf(prefs.get("offerPercent") ?: d.offerPercent.toString()) }
    var offerDays by remember(businessId) { mutableStateOf(prefs.get("offerDays") ?: d.offerDays.toString()) }
    var showLogo by remember(businessId) { mutableStateOf(flag("showLogo", d.showLogo)) }
    var showPhone by remember(businessId) { mutableStateOf(flag("showPhone", d.showPhone)) }
    var showAddress by remember(businessId) { mutableStateOf(flag("showAddress", d.showAddress)) }
    var showEmail by remember(businessId) { mutableStateOf(flag("showEmail", d.showEmail)) }
    var onWhatsapp by remember(businessId) { mutableStateOf(flag("onWhatsapp", d.onWhatsapp)) }
    // A WhatsApp number of its own (13 Nov 2026), as typed; fields() keeps it only once it has a phone number's digits.
    var waNumber by remember(businessId) { mutableStateOf(prefs.get("whatsappNumber").orEmpty()) }
    var showMark by remember(businessId) { mutableStateOf(flag("showMark", d.showMark)) }

    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    var messageCut by remember { mutableStateOf(false) }
    var titleCut by remember { mutableStateOf(false) }
    var addressCut by remember { mutableStateOf(false) }
    var told by remember { mutableStateOf<String?>(null) }
    val hasLogo = images.has(ProfileImages.Kind.LOGO)
    val logo = remember(images, showLogo, hasLogo) { if (showLogo && hasLogo) images.load(ProfileImages.Kind.LOGO) else null }
    val shop = (if (ur) settings.businessNameUrdu()?.takeIf { it.isNotBlank() } else null) ?: settings.businessName().orEmpty()

    fun fields() = d.copy(
        items = posterItems(items).take(PosterFields.MAX_ITEMS),
        eidDays = posterNumber(eidDays, EID_DAYS, blank = 0) ?: 0,
        ramazanHours = ramazanHours, urgentPhone = urgentPhone,
        opens = posterMinutes(opens) ?: d.opens, closes = posterMinutes(closes) ?: d.closes, prayerBreak = prayerBreak,
        reason = reason, reasonText = reasonText.trim(), reopen = reopen, reopenAt = posterMinutes(reopenAt) ?: d.reopenAt,
        breakFrom = posterMinutes(breakFrom) ?: d.breakFrom, breakTo = posterMinutes(breakTo) ?: d.breakTo, holidays = holidays,
        dayFrom = posterMinutes(dayFrom) ?: d.dayFrom, dayTo = posterMinutes(dayTo) ?: d.dayTo, afterTaraweeh = afterTaraweeh,
        nightFrom = posterMinutes(nightFrom) ?: d.nightFrom, nightTo = posterMinutes(nightTo) ?: d.nightTo,
        offerPercent = posterNumber(offerPercent, OFFER_PERCENT) ?: d.offerPercent,
        offerDays = posterNumber(offerDays, OFFER_DAYS, blank = 0) ?: 0,
        showLogo = showLogo, showPhone = showPhone, showAddress = showAddress, showEmail = showEmail,
        showMark = showMark, onWhatsapp = onWhatsapp,
        whatsappNumber = PosterContact.kept(waNumber)
    )

    /** Every box this poster shows holds what it can print; until then it is not saved (the preview shows the usual words in its place). */
    fun printable(): Boolean = when (occasion) {
        PosterOccasion.EID_FITR -> posterNumber(eidDays, EID_DAYS, blank = 0) != null
        PosterOccasion.RAMAZAN -> !ramazanHours || (listOf(dayFrom, dayTo, nightTo) + if (afterTaraweeh) emptyList<String>() else listOf(nightFrom)).all { posterMinutes(it) != null }
        PosterOccasion.CLOSED -> reopen.isEmpty() || posterMinutes(reopenAt) != null
        PosterOccasion.HOURS -> (listOf(opens, closes) + if (prayerBreak) listOf(breakFrom, breakTo) else emptyList<String>()).all { posterMinutes(it) != null }
        PosterOccasion.OFFER -> posterNumber(offerPercent, OFFER_PERCENT) != null && posterNumber(offerDays, OFFER_DAYS, blank = 0) != null
        else -> true
    }

    /** [hints]: an empty Announcement shows where its words go, in the preview only (the phone's rule). */
    fun input(hints: Boolean = false): PosterInput {
        val f = fields()
        fun said(text: String, hint: String) = text.trim().ifEmpty { if (hints && occasion == PosterOccasion.CUSTOM) posterWords.text(hint) else "" }
        return PosterInput(
            occasion = occasion, title = said(title, W.poster_custom_title_hint), message = said(message, W.poster_custom_msg_hint), shopName = shop.trim(),
            phone = if (f.showPhone) settings.businessPhone()?.trim()?.takeIf { it.isNotEmpty() } else null,
            address = if (f.showAddress) settings.businessAddress()?.trim()?.takeIf { it.isNotEmpty() } else null,
            logo = logo, mark = if (f.showMark && com.innovation313.roshankhata.data.Branding.ON_POSTERS_AND_CARDS) posterWords.text(W.made_with_app) else null, fields = f,
            email = if (f.showEmail) settings.businessEmail()?.trim()?.takeIf { it.isNotEmpty() } else null,
            whatsapp = f.onWhatsapp
        )
    }

    /** The form as its file keeps it. */
    fun boxes(): Map<String, String?> {
        val o = originalTitle(occasion)
        val m = originalMessage(occasion)
        return mapOf(
                "lang" to lang, "occasion" to occasion.key,
                // Only words the owner changed are kept: an untouched line follows the language.
                k("title") to title.takeIf { it != o }, k("message") to message.takeIf { it != m },
                "items" to items, "eidDays" to eidDays, "ramazanHours" to ramazanHours.toString(),
                "urgentPhone" to urgentPhone.toString(), "opens" to opens, "closes" to closes,
                "prayerBreak" to prayerBreak.toString(), "offerPercent" to offerPercent, "offerDays" to offerDays,
                "showLogo" to showLogo.toString(), "showPhone" to showPhone.toString(), "showAddress" to showAddress.toString(),
                "showEmail" to showEmail.toString(), "onWhatsapp" to onWhatsapp.toString(), "showMark" to showMark.toString(),
                "whatsappNumber" to PosterContact.clean(waNumber).takeIf { it.isNotEmpty() },
                "reason" to reason, "reasonText" to reasonText, "reopen" to reopen, "reopenAt" to reopenAt,
                "breakFrom" to breakFrom, "breakTo" to breakTo, "holidays" to holidays.sorted().joinToString(","),
                "dayFrom" to dayFrom, "dayTo" to dayTo, "afterTaraweeh" to afterTaraweeh.toString(), "nightFrom" to nightFrom, "nightTo" to nightTo
        )
    }

    // What the form was filled with: only what the owner changed since is written, so a page left because a restore put back
    // other choices does not write its old ones over them (R7a-04, the card's rule too).
    var filled by remember(businessId, lang, occasion) { mutableStateOf(boxes()) }

    fun save() {
        val now = boxes()
        val changed = now.filter { (key, v) -> filled[key] != v }
        if (changed.isEmpty()) return
        prefs.set(changed + mapOf("lang" to lang, "occasion" to occasion.key))
        filled = now
    }

    /** [save] and the choice itself, from a click: a full disk or a locked file is said, never thrown out of the window (R7a-03). */
    fun keep(choice: Map<String, String> = emptyMap()): Boolean =
        runCatching { save(); if (choice.isNotEmpty()) prefs.set(choice) }.onFailure { told = failText(words, it) }.isSuccess

    // What was set is kept when the owner leaves the page (Marhala 4, part 8 — the audit: it was saved only on a
    // language or occasion click or a saved picture, so leaving lost it). The newest save, with the newest boxes.
    val saveOnLeave = androidx.compose.runtime.rememberUpdatedState { save() }
    androidx.compose.runtime.DisposableEffect(businessId) { onDispose { runCatching { saveOnLeave.value() } } }

    LaunchedEffect(occasion, lang, title, message, items, eidDays, ramazanHours, urgentPhone, opens, closes, prayerBreak,
        offerPercent, offerDays, showLogo, showPhone, showAddress, showEmail, onWhatsapp, waNumber, showMark, logo, shop,
        reason, reasonText, reopen, reopenAt, breakFrom, breakTo, holidays, dayFrom, dayTo, afterTaraweeh, nightFrom, nightTo) {
        delay(300)
        val ctx = context()
        val inp = input(hints = true)
        picture = withContext(Dispatchers.Default) {
            runCatching {
                PosterDraw.drawn(ctx, inp).let { d ->
                    messageCut = d.messageCut; titleCut = d.titleCut; addressCut = d.addressCut
                    scaled(d.image, 540, 960).toComposeImageBitmap()
                }
            }.getOrNull()
        }
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(0.46f).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PaneTitle(word(W.poster_title), word(W.poster_subtitle))
            Text(word(W.poster_language), color = c.ink, fontWeight = FontWeight.Bold)
            // One pill per language, each in its own script, in a row that scrolls.
            PillRow(Modifier.fillMaxWidth()) {
                CardLanguage.entries.forEach { l ->
                    FluentPill(l.native, l == posterLang) { if (l != posterLang && keep(mapOf("lang" to l.code))) posterLang = l }
                }
            }
            Text(word(W.poster_lang_note), color = c.textMuted, fontSize = 12.sp)
            Text(word(W.poster_choose_design), color = c.ink, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PosterOccasion.offered(DeskFaith.posters, occasion).chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { o ->
                            // The pill names the design in the app's language, New stock's by the shop's trade.
                            val name = (if (o.hasWords) o.titleIn(Context(words, settings, images, false), trade) else word(W.poster_custom))
                                .trimEnd('!', '！', '۔')
                            FluentPill(name, o == occasion) { if (keep(mapOf("occasion" to o.key))) occasion = o }
                        }
                    }
                }
            }
            if (shop.isBlank()) Text(word(W.poster_shop_needed), color = c.owedToMe, fontSize = 13.sp)
            PosterField(title, { title = it }, posterWords.text(W.poster_heading_hint),
                if (occasion.hasWords) "" else posterWords.text(W.poster_custom_title_hint))
            PosterField(message, { message = it }, posterWords.text(W.poster_message_hint),
                if (occasion.hasWords) "" else posterWords.text(W.poster_custom_msg_hint), single = false)
            if (occasion.hasWords) TextButton({
                title = originalTitle(occasion)
                message = originalMessage(occasion)
            }) { Text(word(W.poster_use_original), color = c.brandGreenText) }

            when (occasion) {
                PosterOccasion.NEW_STOCK -> PosterField(items, { items = it }, word(W.poster_items_label), posterWords.text(W.poster_item_hint),
                    // The fifth is not printed: said, not dropped in silence.
                    error = if (posterItems(items).size > PosterFields.MAX_ITEMS) word(W.too_long_not_printed) else null)
                PosterOccasion.EID_FITR -> PosterField(eidDays, { eidDays = it.filter(Char::isDigit).take(3) }, word(W.poster_eid_days),
                    error = if (posterNumber(eidDays, EID_DAYS, blank = 0) == null) word(W.poster_limit_days, EID_DAYS.last) else null)
                PosterOccasion.RAMAZAN -> {
                    Tick(ramazanHours, word(W.poster_ramazan_toggle)) { ramazanHours = it }
                    if (ramazanHours) {
                        Text(word(W.poster_day_label), color = c.ink, fontWeight = FontWeight.SemiBold)
                        TimePair(dayFrom, { dayFrom = it }, dayTo, { dayTo = it }, "10:00", "17:00")
                        Text(word(W.poster_night_label), color = c.ink, fontWeight = FontWeight.SemiBold)
                        Tick(afterTaraweeh, word(W.poster_after_taraweeh)) { afterTaraweeh = it }
                        if (afterTaraweeh) PosterField(nightTo, { nightTo = it }, word(W.poster_closes), "1:00", error = timeError(nightTo))
                        else TimePair(nightFrom, { nightFrom = it }, nightTo, { nightTo = it }, "21:30", "1:00")
                    }
                }
                PosterOccasion.CLOSED -> {
                    // The choices in the app's own words, as the phone's chips (the poster prints its own language).
                    val ctx = Context(words, settings, images, posterLang.rtl, Locale.getDefault())
                    Text(word(W.poster_reason_label), color = c.ink, fontWeight = FontWeight.SemiBold)
                    PillRow(Modifier.fillMaxWidth()) {
                        (PosterFields.Reason.values().map { it.key } + PosterFields.CUSTOM_REASON).forEach { key ->
                            val label = if (key == PosterFields.CUSTOM_REASON) word(W.poster_write_own) else PosterWords.reason(ctx, key) ?: key
                            FluentPill(label, reason == key) { reason = if (reason == key) "" else key }
                        }
                    }
                    if (reason == PosterFields.CUSTOM_REASON) PosterField(reasonText, { reasonText = it }, word(W.poster_reason_hint))
                    Text(word(W.poster_opens_again), color = c.ink, fontWeight = FontWeight.SemiBold)
                    PillRow(Modifier.fillMaxWidth()) {
                        (PosterFields.Reopen.values().map { it.key } + "").forEach { key ->
                            FluentPill(PosterWords.reopenDay(ctx, key) ?: word(W.poster_not_said), reopen == key) { reopen = key }
                        }
                    }
                    if (reopen.isNotEmpty()) PosterField(reopenAt, { reopenAt = it }, word(W.poster_opens), "9:00", error = timeError(reopenAt))
                    Tick(urgentPhone, word(W.poster_urgent_phone)) { urgentPhone = it }
                }
                PosterOccasion.HOURS -> {
                    TimePair(opens, { opens = it }, closes, { closes = it }, "9:00", "20:00", word(W.poster_opens), word(W.poster_closes))
                    Text(word(W.poster_weekly_holiday), color = c.ink, fontWeight = FontWeight.SemiBold)
                    // The choices in the app's own words, as the phone's chips (the poster prints its own language).
                    val ctx = Context(words, settings, images, posterLang.rtl, Locale.getDefault())
                    PillRow(Modifier.fillMaxWidth()) {
                        PosterWords.WEEK.forEach { day ->
                            // Not every day can be a holiday: one stays open (the phone's rule).
                            FluentPill(PosterWords.day(ctx, day, short = true), day in holidays) {
                                holidays = if (day in holidays) holidays - day else if (holidays.size >= 6) holidays else holidays + day
                            }
                        }
                    }
                    Tick(prayerBreak, word(W.poster_prayer_break_toggle)) { prayerBreak = it }
                    // The break's name over its two times, each box named by what it holds ("to" stood as a label, and its
                    // Urdu and Hindi words mean "from" on their own).
                    if (prayerBreak) {
                        Text(word(W.poster_friday_break), color = c.ink, fontWeight = FontWeight.SemiBold)
                        TimePair(breakFrom, { breakFrom = it }, breakTo, { breakTo = it }, "13:00", "14:30", word(W.poster_break_starts), word(W.poster_break_ends))
                    }
                }
                PosterOccasion.OFFER -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) { PosterField(offerPercent, { offerPercent = it.filter(Char::isDigit).take(3) }, word(W.poster_offer_percent) + " %",
                        error = if (posterNumber(offerPercent, OFFER_PERCENT) == null) word(W.poster_limit_percent) else null) }
                    Column(Modifier.weight(1f)) { PosterField(offerDays, { offerDays = it.filter(Char::isDigit).take(3) }, word(W.poster_offer_days_toggle),
                        error = if (posterNumber(offerDays, OFFER_DAYS, blank = 0) == null) word(W.poster_limit_days, OFFER_DAYS.last) else null) }
                }
                else -> {}
            }

            Text(word(W.poster_show_on), color = c.ink, fontWeight = FontWeight.Bold)
            Tick(showLogo && hasLogo, word(if (hasLogo) W.poster_chip_logo else W.biz_card_logo_none), enabled = hasLogo) { showLogo = it }
            Tick(showPhone, word(W.poster_chip_phone)) { showPhone = it }
            // A WhatsApp number of its own (13 Nov 2026), kept with the poster's choices and never in the shop profile.
            // The box stays where it is while "On WhatsApp" goes: once a number is typed the two numbers say it.
            PosterField(waNumber, { waNumber = it.filter { ch -> ch.isDigit() || ch in "+-() " }.take(PosterFields.MAX_NUMBER) },
                word(W.poster_wa_other), ltr = true,
                error = if (waNumber.isNotBlank() && PosterContact.kept(waNumber).isEmpty()) word(W.poster_wa_number_bad) else null)
            if (waNumber.isBlank() || PosterContact.kept(waNumber).isNotEmpty()) Text(word(W.poster_wa_other_help), color = c.textMuted, fontSize = 12.sp)
            if (waNumber.isBlank()) Tick(onWhatsapp, word(W.poster_chip_whatsapp)) { onWhatsapp = it }
            Tick(showAddress, word(W.poster_chip_address)) { showAddress = it }
            Tick(showEmail, word(W.poster_chip_email)) { showEmail = it }
            // Off for now (Branding: the owner, 12 Oct 2026), so the switch is not offered, as on the phone.
            if (com.innovation313.roshankhata.data.Branding.ON_POSTERS_AND_CARDS) Tick(showMark, word(W.poster_show_mark)) { showMark = it }
            if (settings.businessPhone().isNullOrBlank()) Text(word(W.poster_no_phone), color = c.textMuted, fontSize = 12.sp)
            Text(word(W.poster_desktop_flat), color = c.textMuted, fontSize = 12.sp)
        }
        // The button first and the poster in the height left (the audit: under a 711 dp preview, Save was off a
        // laptop's screen).
        Column(Modifier.weight(0.54f).fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val saveTitle = word(W.poster_save_picture)
            val needShop = word(W.poster_shop_needed)
            val needHeading = word(W.poster_heading_needed)
            FluentButton(saveTitle, kind = ButtonKind.ACCENT, icon = "ic_download", enabled = printable(), onClick = save@{
                if (shop.isBlank()) { told = needShop; return@save }
                // On every design (R7a-11): a poster with its headline's place empty is not one to send.
                if (title.isBlank()) { told = needHeading; return@save }
                if (!keep()) return@save
                val file = saveAs(saveTitle, "RoshanKhata_Poster_${occasion.key}", "png", "Pictures") ?: return@save
                val ctx = context()
                val inp = input()
                scope.launch {
                    told = withContext(Dispatchers.IO) {
                        runCatching { writeWhole(file) { part -> check(ImageIO.write(PosterDraw.image(ctx, inp), "png", part)) { "PNG" } } }
                            .map { words.text(W.report_saved_to, file.absolutePath) }.getOrElse { failText(words, it) }
                    }
                }
            })
            // Said beside the picture it is about, before it is saved: the poster only ends in dots.
            if (messageCut) StatusText(word(W.poster_message_cut), bad = true)
            if (titleCut) StatusText(word(W.poster_heading_cut), bad = true)
            if (addressCut) StatusText(word(W.poster_address_cut), bad = true)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
                val ratio = PosterDraw.WIDTH.toFloat() / PosterDraw.HEIGHT
                // As tall as the room allows, never wider than the column or 400 dp.
                val w = minOf(maxWidth, maxHeight * ratio, 400.dp)
                picture?.let {
                    Image(it, contentDescription = word(W.poster_title), modifier = Modifier.width(w).aspectRatio(ratio))
                }
            }
        }
    }
    told?.let { text -> TellDialog(word(W.poster_title), text, { told = null }) }
}

/** A finished poster shrunk for the screen, smoothly (the saved one is full size). */
private fun scaled(img: java.awt.image.BufferedImage, w: Int, h: Int): java.awt.image.BufferedImage {
    val out = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val g = out.createGraphics()
    g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY)
    g.drawImage(img, 0, 0, w, h, null)
    g.dispose()
    return out
}

/** A box of the poster's form; [error]: why what it holds cannot be printed, under it. [ltr]: a phone number, in every language. */
@Composable
private fun PosterField(value: String, onChange: (String) -> Unit, label: String, hint: String = "", single: Boolean = true, error: String? = null, ltr: Boolean = false) =
    FluentField(value, onChange, Modifier.fillMaxWidth(), label = label, placeholder = hint.takeIf { it.isNotEmpty() }, singleLine = single, ltr = ltr, error = error)

/** A tick box whose words tick it too (the audit: only the box itself could be clicked). */
@Composable
private fun Tick(on: Boolean, label: String, enabled: Boolean = true, onChange: (Boolean) -> Unit) = TickRow(on, label, enabled, onChange)
