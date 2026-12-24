package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import com.innovation313.roshankhata.data.CardOwn
import com.innovation313.roshankhata.data.ShopSettings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.innovation313.roshankhata.desktop.card.CardTemplates
import com.innovation313.roshankhata.desktop.gfx.Canvas
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.desktopWords
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Printable
import java.io.File
import java.util.Locale
import java.util.Properties
import javax.imageio.ImageIO

/**
 * The phone's Business Card on the computer (Phase 10): the same twenty-four
 * designs (CardTemplates, generated from the phone's file and drawn on the
 * gfx stand-in), in any of the app's nine languages (21 Oct 2026; Urdu, Sindhi,
 * Arabic and Farsi drawn in the design's mirror), the shop's logo when it has one.
 * Saved as a picture to send, or printed as a sheet of ten at true size
 * (3.5 x 2 inches) to cut. Drawn on this computer; nothing is uploaded.
 */
object CardDraw {
    /** The layout width of a 3.5 x 2 inch card: its height is the designs' own 700, and nothing is stretched on paper. */
    const val PAPER_W = 1225

    /**
     * The still card, every moving part at rest. The designs are drawn in fixed pixels for a card [CardTemplates.H] high,
     * so a sharper picture is the same drawing [scale] times larger, never a larger card given to the design (BC-3250:
     * the print and the preview asked for 2100 and 1800 px across, and got a card with its words at 57% and its middle empty).
     */
    fun image(template: CardTemplates.Template, data: CardTemplates.CardData, scale: Double = 1.0, across: Int = CardTemplates.W): BufferedImage {
        val w = Math.round(across * scale).toInt()
        val h = Math.round(CardTemplates.H * scale).toInt()
        val canvas = Canvas(w, h)
        canvas.scale(w / across.toFloat(), h / CardTemplates.H.toFloat())
        template.draw(canvas, data, across, CardTemplates.H, -1f)
        return canvas.picture(w, h)
    }

    /** The card as the preview shows it: the saved picture's own drawing, sharper. */
    fun preview(template: CardTemplates.Template, data: CardTemplates.CardData): BufferedImage = image(template, data, 1.5)

    /** The card as it is printed at 3.5 x 2 inches: 600 dots an inch. */
    fun paper(template: CardTemplates.Template, data: CardTemplates.CardData): BufferedImage = image(template, data, 12 / 7.0, PAPER_W)
}

/** Ten cards at true size on one sheet, with thin cut marks, for the shop's own printer. */
class CardSheet(private val card: BufferedImage) : Printable {
    override fun print(graphics: Graphics, format: PageFormat, pageIndex: Int): Int {
        if (pageIndex > 0) return Printable.NO_SUCH_PAGE
        val g = graphics as Graphics2D
        val cw = 3.5 * 72
        val ch = 2.0 * 72
        val cols = 2
        val rows = 5
        val left = (format.width - cols * cw) / 2
        val top = (format.height - rows * ch) / 2
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        for (r in 0 until rows) for (c in 0 until cols) {
            val x = left + c * cw
            val y = top + r * ch
            val at = java.awt.geom.AffineTransform()
            at.translate(x, y)
            at.scale(cw / card.width, ch / card.height)
            g.drawImage(card, at, null)
        }
        g.color = java.awt.Color(0, 0, 0, 90)
        g.stroke = java.awt.BasicStroke(0.3f)
        for (r in 0..rows) g.draw(java.awt.geom.Line2D.Double(left - 10, top + r * ch, left + cols * cw + 10, top + r * ch))
        for (c in 0..cols) g.draw(java.awt.geom.Line2D.Double(left + c * cw, top - 10, left + c * cw, top + rows * ch + 10))
        return Printable.PAGE_EXISTS
    }
}

/** What the card form keeps, per business, beside the shop's own settings. */
internal class CardPrefs(private val file: File) {
    private var p = read()
    private fun read() = Properties().apply { if (file.isFile) file.reader(Charsets.UTF_8).use { load(it) } }
    fun get(key: String, def: String = "") = p.getProperty(key) ?: def
    fun kept(key: String): String? = p.getProperty(key)

    /** Writes [values] into the file as it is now (a restore may have changed it under an open page); a null takes its key out. */
    fun set(values: Map<String, String?>) {
        val now = read()
        values.forEach { (k, v) -> if (v == null) now.remove(k) else now.setProperty(k, v) }
        if (now == p && file.isFile) return
        p = now
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writer(Charsets.UTF_8).use { p.store(it, "Roshan Khata card") }
        // Swapped in one step (21 Oct 2026): Windows will not rename over a file, and the old way deleted
        // the old one first — a power cut in between left neither.
        replaceAtomically(tmp, file)
    }
}

@Composable
fun BusinessCardPane(
    settings: ShopSettings, images: ProfileImages, home: File, businessId: Long, words: Words,
    /** The shop's own name changed here: the window's header reads it again. */
    onShopName: () -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val prefs = remember(businessId) { CardPrefs(File(home, "card_b$businessId.properties")) }
    var lang by remember(businessId) { mutableStateOf(CardLanguage.of(prefs.get("lang", "")) ?: CardLanguage.forApp(Locale.getDefault())) }
    fun k(key: String) = lang.key(key)
    // The card's own words, in the card's language (not the app's).
    val cardWords = remember(lang) { desktopWords(lang.locale) }
    // English and Urdu are the shop's own two names (statements use them too);
    // the other languages keep theirs with the card, a Latin one starting from the English.
    fun storedName(): String = when (lang) {
        CardLanguage.ENGLISH -> settings.businessName().orEmpty()
        CardLanguage.URDU -> settings.businessNameUrdu().orEmpty()
        else -> CardOwn.shown(prefs.kept(k("name")), if (lang.latin) settings.businessName() else "")
    }
    remember(businessId) { CardTemplates.init(Context(words, settings, images, false)); 0 }

    // The English card starts from the shop's own address; the others are typed in their own script.
    fun profileAddress(l: CardLanguage) = if (l == CardLanguage.ENGLISH) settings.businessAddress() else ""

    // What the name box was filled with: a box nobody touched never writes the shop's name (CardOwn.rename).
    var filledName by remember(lang) { mutableStateOf(storedName()) }
    var name by remember(lang) { mutableStateOf(filledName) }
    var type by remember(lang) { mutableStateOf(prefs.get(k("type"))) }
    var owner by remember(lang) { mutableStateOf(prefs.get(k("owner"))) }
    var address by remember(lang) { mutableStateOf(CardOwn.shown(prefs.kept(k("address")), profileAddress(lang))) }
    var tagline by remember(lang) { mutableStateOf(prefs.get(k("tagline"))) }
    var qrMessage by remember(lang) { mutableStateOf(com.innovation313.roshankhata.data.CardQrMessage.shown(prefs.get(k("qr"), "\u0000").takeIf { it != "\u0000" }, cardWords.text(if (DeskFaith.customerWords) W.biz_card_qr_message_default else W.biz_card_qr_message_plain))) }
    var phone by remember { mutableStateOf(CardOwn.shown(prefs.kept("phone"), settings.businessPhone())) }
    var whatsapp by remember { mutableStateOf(prefs.get("whatsapp")) }
    var waSame by remember { mutableStateOf(prefs.get("wa_same", "true") == "true") }
    var email by remember { mutableStateOf(CardOwn.shown(prefs.kept("email"), settings.businessEmail())) }
    var web by remember { mutableStateOf(prefs.get("web")) }
    var showMark by remember { mutableStateOf(prefs.get("mark", "true") == "true") }
    var showLogo by remember { mutableStateOf(prefs.get("logo", "true") == "true") }
    var template by remember { mutableStateOf(prefs.get("template", CardTemplates.all.first().id.toString()).toIntOrNull() ?: CardTemplates.all.first().id) }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    var leftOut by remember { mutableStateOf(0) }
    var told by remember { mutableStateOf<String?>(null) }
    val logo = remember(images, showLogo) { if (showLogo) images.load(ProfileImages.Kind.LOGO) else null }

    fun data() = CardTemplates.CardData(
        name = name.trim().ifEmpty { cardWords.text(W.biz_card_name_hint) },
        type = type.trim(), owner = owner.trim(), phone = phone.trim(), address = address.trim(),
        // The app's name stays off cards for now (Branding: the owner, 12 Oct 2026); the phone's rule here too.
        footer = if (showMark && com.innovation313.roshankhata.data.Branding.ON_POSTERS_AND_CARDS) cardWords.text(W.made_with_app) else "",
        whatsapp = if (waSame) phone.trim() else whatsapp.trim(),
        email = email.trim(), web = web.trim(), tagline = tagline.trim(), qrMessage = qrMessage.trim(),
        logo = logo, rtl = lang.rtl, nastaliq = lang.nastaliq
    )

    /** The page's own lines and choices, as the card's file keeps them. */
    fun boxes(): Map<String, String?> = mapOf(
        k("type") to type.trim(), k("owner") to owner.trim(), k("tagline") to tagline.trim(), k("qr") to qrMessage.trim(), "whatsapp" to whatsapp.trim(),
        "wa_same" to waSame.toString(), "web" to web.trim(), "mark" to showMark.toString(), "logo" to showLogo.toString(), "template" to template.toString()
    )
    /** The boxes that follow the Profile until the owner writes his own (BC-3251). */
    fun shared(): Map<String, String> = mapOf("phone" to phone, "email" to email, k("address") to address)
    fun profileOf(key: String): String? = when (key) { "phone" -> settings.businessPhone(); "email" -> settings.businessEmail(); else -> profileAddress(lang) }

    // What the page (or its language) was filled with, and what the file held then: only what the owner changed is written,
    // so a page left because a restore put back other choices does not write its old boxes over them (R7a-04).
    var filled by remember(lang) { mutableStateOf(boxes() + shared()) }
    var held by remember(lang) { mutableStateOf(shared().mapValues { prefs.kept(it.key) }) }

    fun save() {
        // The shop's own two names live in Business Profile (owner-only SETTINGS): the card writes them only
        // for someone allowed to change them, and never a blank one (25 Oct 2026, the audit: a box left
        // empty was saved on a language or design click, and the shop's name was erased).
        val typed = name.trim()
        val mayRename = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.SETTINGS)
        fun renamed(now: String?) = if (mayRename) CardOwn.rename(typed, filledName, now) else null
        val own: Map<String, String?> = when (lang) {
            CardLanguage.ENGLISH -> {
                renamed(settings.businessName())?.let { settings.setBusinessName(it); filledName = it; onShopName() }
                emptyMap()
            }
            CardLanguage.URDU -> {
                renamed(settings.businessNameUrdu())?.let { settings.setBusinessNameUrdu(it); filledName = it }
                emptyMap()
            }
            // A box left empty never erases the name the card had in this language either.
            else -> if (typed.isEmpty()) emptyMap() else mapOf(k("name") to CardOwn.toKeep(typed, if (lang.latin) settings.businessName() else ""))
        }
        // The number, email and address only where they differ from the Profile's, so a changed one reaches the card (BC-3251).
        val keep = shared().mapValues { (key, text) -> CardOwn.toKeep(text, filled[key].orEmpty(), held[key], profileOf(key)) }
        val changed = boxes().filter { (key, v) -> filled[key] != v } + keep.filter { (key, v) -> held[key] != v } +
            (if (typed != filledName.trim()) own else emptyMap())
        if (changed.isEmpty()) return
        prefs.set(changed + ("lang" to lang.code))
        filled = boxes() + shared()
        held = keep
        if (own.isNotEmpty()) filledName = typed
    }

    /** [save] from a click: a full disk or a locked file is said, never thrown out of the window (R7a-03). */
    fun keep(): Boolean = runCatching { save() }.onFailure { told = failText(words, it) }.isSuccess

    // What was typed is kept when the owner leaves the page (Marhala 4, part 8 — the audit: it was saved only on a
    // language or design click, a picture or a print, so leaving lost it). The newest save, with the newest boxes.
    // With no name too (22 Dec 2026, the audit: owner, address and email were lost with it); save() keeps the old name then.
    val saveOnLeave = androidx.compose.runtime.rememberUpdatedState { save() }
    androidx.compose.runtime.DisposableEffect(businessId) { onDispose { runCatching { saveOnLeave.value() } } }

    LaunchedEffect(template, lang, name, type, owner, address, tagline, qrMessage, phone, whatsapp, waSame, email, web, showMark, logo) {
        delay(250)
        val d = data()
        val t = CardTemplates.byId(template)
        picture = withContext(Dispatchers.Default) { runCatching { CardDraw.preview(t, d).toComposeImageBitmap() }.getOrNull() }
        leftOut = withContext(Dispatchers.Default) { runCatching { t.leftOut(d) }.getOrDefault(0) }
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(0.42f).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PaneTitle(word(W.biz_card), word(W.biz_card_sub))
            Text(word(W.biz_card_language), color = c.ink, fontWeight = FontWeight.Bold)
            // One pill per language, each in its own script, in a row that scrolls.
            PillRow(Modifier.fillMaxWidth()) {
                CardLanguage.entries.forEach { l ->
                    FluentPill(l.native, l == lang) { if (l != lang && keep()) { lang = l; runCatching { prefs.set(mapOf("lang" to l.code)) } } }
                }
            }
            Text(word(W.biz_card_language_note), color = c.textMuted, fontSize = 12.sp)
            Text(word(W.biz_card_sec_own), color = c.ink, fontWeight = FontWeight.Bold)
            // This language's own lines are typed in its direction, as on the phone.
            CompositionLocalProvider(LocalLayoutDirection provides if (lang.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The shop's own two names belong to its Profile: read here, not typed, without that permission (R7b-02).
                    val locked = lang in setOf(CardLanguage.ENGLISH, CardLanguage.URDU) && filledName.isNotBlank() &&
                        !com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.SETTINGS)
                    FluentField(name, { name = it }, Modifier.fillMaxWidth(), label = cardWords.text(W.biz_card_l_name), placeholder = cardWords.text(W.biz_card_ex_name),
                        help = if (locked) word(W.access_page_owner_only) else null, enabled = !locked)
                    Field(type, { type = it }, cardWords.text(W.biz_card_l_type), cardWords.text(W.biz_card_ex_type))
                    Field(owner, { owner = it }, cardWords.text(W.biz_card_l_owner), cardWords.text(W.biz_card_ex_owner))
                    Field(address, { address = it }, cardWords.text(W.biz_card_l_address), cardWords.text(W.biz_card_ex_address))
                    Field(tagline, { tagline = it }, cardWords.text(W.biz_card_l_tagline), cardWords.text(W.biz_card_ex_tagline))
                    Field(qrMessage, { qrMessage = it }, cardWords.text(W.biz_card_l_qr), cardWords.text(W.biz_card_ex_qr))
                }
            }
            Text(word(W.biz_card_sec_shared), color = c.ink, fontWeight = FontWeight.Bold)
            Field(phone, { phone = it }, word(W.biz_card_l_call), word(W.biz_card_ex_phone), ltr = true)
            TickRow(waSame, word(W.biz_card_l_wa_same)) { waSame = it }
            if (!waSame) Field(whatsapp, { whatsapp = it }, word(W.biz_card_l_whatsapp), word(W.biz_card_ex_phone), ltr = true)
            Field(email, { email = it }, word(W.biz_card_l_email), word(W.biz_card_ex_email), ltr = true)
            Field(web, { web = it }, word(W.biz_card_l_web), word(W.biz_card_ex_web), ltr = true)
            if (com.innovation313.roshankhata.data.Branding.ON_POSTERS_AND_CARDS) TickRow(showMark, word(W.biz_card_show_mark)) { showMark = it }
            val hasLogo = images.has(ProfileImages.Kind.LOGO)
            TickRow(showLogo, word(if (hasLogo) W.biz_card_show_logo else W.biz_card_logo_none), enabled = hasLogo) { showLogo = it }
            Text(word(W.biz_card_note_pc), color = c.textMuted, fontSize = 12.sp)
        }
        Column(Modifier.weight(0.58f).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            picture?.let {
                // Drawn at twice the size it is shown, and only ever scaled down (21 Oct 2026: 900 px stretched over a
                // 760 dp card on a 125% screen looked soft).
                Image(it, contentDescription = word(W.biz_card), modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().aspectRatio(CardTemplates.W.toFloat() / CardTemplates.H),
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val saveTitle = word(W.biz_card_save_picture)
                val enterName = word(W.biz_card_enter_name)
                FluentButton(saveTitle, kind = ButtonKind.ACCENT, icon = "ic_download", onClick = save@{
                    if (name.isBlank()) { told = enterName; return@save }
                    if (!keep()) return@save
                    val file = saveAs(saveTitle, "RoshanKhata_Card", "png", "Pictures") ?: return@save
                    val d = data()
                    val t = CardTemplates.byId(template)
                    scope.launch {
                        told = withContext(Dispatchers.IO) {
                            runCatching { writeWhole(file) { part -> check(ImageIO.write(CardDraw.image(t, d), "png", part)) { "PNG" } } }
                                .map { words.text(W.report_saved_to, file.absolutePath) }.getOrElse { failText(words, it) }
                        }
                    }
                })
                FluentButton(word(W.print_short), kind = ButtonKind.STANDARD, icon = "ic_print", onClick = print@{
                    if (name.isBlank()) { told = enterName; return@print }
                    keep()
                    val d = data()
                    val t = CardTemplates.byId(template)
                    scope.launch {
                        val card = withContext(Dispatchers.Default) { CardDraw.paper(t, d) }
                        StatementPrint.show(CardSheet(card), words.text(W.biz_card))
                    }
                })
            }
            // Said, as on the poster (BC-3270): a line with no room was left off the card without a word.
            if (leftOut > 0) StatusText(word(W.biz_card_lines_left_out), bad = true)
            Text(word(W.biz_card_template), color = c.ink, fontWeight = FontWeight.Bold)
            // The designs by name, the chosen one filled, as the phone's picker.
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CardTemplates.all.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { t ->
                            FluentPill(word(t.labelRes), t.id == template) { template = t.id; keep() }
                        }
                    }
                }
            }
            Spacer(Modifier.padding(bottom = 20.dp))
        }
    }
    told?.let { text -> TellDialog(word(W.biz_card), text, { told = null }) }
}

/** [ltr]: a number or an address of the web, left to right in an RTL window too (it read backwards while it was typed). */
@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, hint: String, ltr: Boolean = false) =
    FluentField(value, onChange, Modifier.fillMaxWidth(), label = label, placeholder = hint, ltr = ltr)
