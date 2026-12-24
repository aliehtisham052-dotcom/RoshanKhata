package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.DuplicateDetector
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A customer or supplier, new or edited (KMP Phase 8b), the phone's add and
 * edit dialogs: name, phone, father's name, village, customer or supplier,
 * and (when editing) the credit limit. While typing, a similar party
 * already in the book is named (DuplicateDetector.matchExisting) — it
 * informs and never blocks, as on the phone.
 */
@Composable
fun PartyForm(existing: Party?, book: List<PartyWithBalance>, onSave: (Party) -> Unit, onCancel: () -> Unit, home: java.io.File? = null, businessId: Long = 1L,
    /** The window is writing this party: Save waits, so a double click writes it once (RK-004). */
    busy: Boolean = false
) {
    val c = LocalRoshanColors.current
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(existing?.phone.orEmpty()) }
    var father by rememberSaveable { mutableStateOf(existing?.fatherName.orEmpty()) }
    var village by rememberSaveable { mutableStateOf(existing?.village.orEmpty()) }
    var customer by rememberSaveable { mutableStateOf(existing?.isCustomer ?: true) }
    var limit by rememberSaveable { mutableStateOf(existing?.creditLimit?.let { Calc.trim(it) }.orEmpty()) }
    // The owner's private note (schema 43), on an existing party, as the phone's Edit details has it.
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    // The price list he buys at (schema 47): a price's own right.
    var tier by rememberSaveable { mutableStateOf(existing?.priceTier) }
    var photo by rememberSaveable { mutableStateOf(existing?.photoPath) }
    // A face chosen here is only held; it is copied in on Save (RK-230: it was written over the old one at once, so
    // Cancel left the wrong face, and Remove photo left the picture on the disk).
    var photoSource by rememberSaveable { mutableStateOf<java.io.File?>(null) }
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    val focus = rememberFocusFirstEmpty(name.isNotBlank(), phone.isNotBlank())
    var photoFailed by remember { mutableStateOf(false) }
    val photoTitle = word(W.set_photo)
    // The book's names and numbers worked out once, off the window's thread (25 Nov 2026, BC-306): matchExisting
    // normalised every name of the book on every keystroke. The phone's form uses the same Index (KhataActivity).
    val index by produceState<DuplicateDetector.Index?>(null, book, existing) {
        value = withContext(Dispatchers.Default) {
            DuplicateDetector.Index(book.filter { it.id != existing?.id }.map { DuplicateDetector.Candidate(it.id, it.name, it.phone, it.isCustomer, it.balance) })
        }
    }
    // What an older book already holds is left alone; only what is typed now must look like a number.
    val phoneRefused = phone.trim() != existing?.phone?.trim().orEmpty() && !looksLikePhone(phone)
    val similar = index?.match(name.trim(), phone.trim().ifEmpty { null })
    // In a dialog, Esc and the ✕ ask first once anything differs from how the form opened (17 Nov 2026, audit L005).
    fun formNow(): List<Any?> = listOf(name, phone, father, village, customer, limit, note, photo, photoSource, tier)
    val opened = rememberOpened(formNow())
    FormTyped { typedSince(opened, formNow()) }

    // The limit box by the one rule the phone's limit dialog reads (BC-1392): a figure typed below nought, or words that are no
    // figure, are refused with the reason under the box and Save waits; they were made 500 or "no limit" without a word.
    val limitRead = Calc.limit(limit)
    val limitRefused = existing != null && (limitRead is Calc.Limit.BelowZero || limitRead is Calc.Limit.Unreadable)
    // Its buttons stay in sight under the form (RK-230): on the laptop an edit is taller than the window.
    Column(Modifier.fillMaxSize()) {
    ScrollBox(Modifier.weight(1f).fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 18.dp), spacing = 10) {
        // Inside a dialog its head says it (one title, Marhala 2).
        if (!inDialog()) Text(word(if (existing == null) W.add_party else W.edit_party), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        TwoWay(word(W.customer), word(W.supplier), customer) { customer = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FluentField(name, { name = it }, Modifier.weight(1f), label = word(W.name), focusRequester = focus[0])
            FluentField(phone, { phone = it }, Modifier.weight(1f), label = word(W.phone_optional), leadingIcon = "ic_phone", ltr = true, focusRequester = focus[1],
                // The example of a number is the reason (RK-109): any letters were taken as a phone number.
                error = if (phoneRefused) word(W.bp_phone_hint) else null)
        }
        similar?.let { m ->
            Text(
                m.phone?.let { word(W.add_party_duplicate_with_phone, Format.isolate(m.name), Format.ltr(it)) } ?: word(W.add_party_duplicate_name_only, Format.isolate(m.name)),
                color = c.owedToMe, fontSize = 13.sp
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FluentField(father, { father = it }, Modifier.weight(1f), label = word(W.father_name_optional))
            FluentField(village, { village = it }, Modifier.weight(1f), label = word(W.village_optional))
        }
        if (existing != null && home != null) {
            // A face to know the customer by (the phone's party photo): kept on this computer only.
            val shown = photoSource?.absolutePath ?: photo
            val bmp = Photos.rememberBitmap(shown, 240)
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(72.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.pageBg),
                    contentAlignment = Alignment.Center
                ) {
                    bmp?.let { androidx.compose.foundation.Image(it, contentDescription = word(W.party_photo), modifier = Modifier.size(72.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                }
                FluentButton(word(if (shown == null) W.set_photo else W.change_photo), {
                    Photos.pick(photoTitle)?.let { src ->
                        saving.run(scope) {
                            val readable = withContext(Dispatchers.IO) { Photos.bitmap(src.absolutePath, 64) != null }
                            if (readable) { photoSource = src; photoFailed = false } else photoFailed = true
                        }
                    }
                }, kind = ButtonKind.SUBTLE, enabled = !saving.busy)
                if (shown != null) FluentButton(word(W.remove_photo), { photo = null; photoSource = null; photoFailed = false }, kind = ButtonKind.DANGER)
            }
            Text(word(W.photo_privacy_note_pc), color = c.textMuted, fontSize = 11.sp)
        }
        if (customer && (tier != null || com.innovation313.roshankhata.data.ShopTool.TIERS in LocalTrade.current.tools)) {
            val may = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT)
            Text(word(W.party_price_list), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            WrapRow(Modifier.fillMaxWidth()) {
                (listOf<String?>(null) + com.innovation313.roshankhata.data.PriceTier.ALL).forEach { t ->
                    FluentPill(word(com.innovation313.roshankhata.screens.tierWord(t)), com.innovation313.roshankhata.data.PriceTier.of(tier) == t) { if (may) tier = t }
                }
            }
        }
        if (existing != null) {
            FluentField(limit, { limit = it }, Modifier.fillMaxWidth(), label = word(W.credit_limit), placeholder = word(W.credit_limit_hint),
                // Below nought the box says itself (its sum line, in red); words that are no figure are an error, not a grey hint (RK-237).
                help = word(if (limitRead is Calc.Limit.BelowZero) W.amount_no_minus else W.credit_limit_help),
                error = if (limitRead is Calc.Limit.Unreadable) word(W.enter_valid_amount) else null,
                calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
            FluentField(
                note, { note = it.take(com.innovation313.roshankhata.data.PartyNote.limit(existing?.note)) }, Modifier.fillMaxWidth(),
                label = word(W.party_note_label), help = word(W.party_note_help), singleLine = false
            )
        }
    }
        // Beside the buttons, not up in the form: Save says it, and the form may be scrolled past the photo.
        if (photoFailed) StatusText(word(W.photo_save_failed), bad = true, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
        Rule()
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            CancelButton(onCancel)
            FluentButton(word(W.save), kind = ButtonKind.ACCENT, icon = "ic_check_plain",
                enabled = name.isNotBlank() && !limitRefused && !phoneRefused && !busy && !saving.busy, onClick = {
                fun typed(v: String) = v.trim().ifEmpty { null }
                val base = existing ?: Party(name = name.trim(), isCustomer = customer)
                val party = base.copy(
                    name = name.trim(), phone = typed(phone), fatherName = typed(father), village = typed(village),
                    isCustomer = customer, priceTier = tier,
                    photoPath = if (existing == null) null else photo,
                    // A cleared limit is "no limit", never zero.
                    creditLimit = if (existing == null) null else (limitRead as? Calc.Limit.Set)?.value,
                    note = if (existing == null) null else com.innovation313.roshankhata.data.PartyNote.clean(note, existing.note)
                )
                val source = photoSource
                val face = if (existing != null && home != null) Photos.newPartyFile(home, businessId, existing.id) else null
                if (face == null || (source == null && photo == existing?.photoPath)) onSave(party)
                else saving.run(scope) {
                    when (val kept = withContext(Dispatchers.IO) { keepFace(source, party.photoPath, face) }) {
                        // The old face is still there and nothing was written: said on the form, which stays open.
                        FaceKept.Failed -> photoFailed = true
                        is FaceKept.At -> onSave(party.copy(photoPath = kept.path))
                    }
                }
            })
        }
    }
}

/** What Save did with a party's face ([keepFace]). */
internal sealed interface FaceKept {
    class At(val path: String?) : FaceKept
    object Failed : FaceKept
}

/**
 * The face as the form leaves it, on Save only: [source] copied into [face], a file of its own; or taken off ([path] null);
 * or nothing to do. The face before is not touched here (23 Dec 2026, R6b-42, BC-3424: it was gone before the row was
 * written, so "not saved" was said over a customer whose face had changed): [Photos.withFace] lets go of it after the row.
 */
internal fun keepFace(source: java.io.File?, path: String?, face: java.io.File): FaceKept = when {
    source != null -> if (Photos.save(source, face, max = 600)) FaceKept.At(face.absolutePath) else FaceKept.Failed
    path == null -> FaceKept.At(null)
    else -> FaceKept.At(path)
}

/**
 * Whether [typed] can be a phone number: blank, or digits of any keyboard with the usual marks between them ("0300 1234567",
 * "+92-300-1234567", two numbers with a comma). Letters are refused.
 */
internal fun looksLikePhone(typed: String): Boolean {
    val t = typed.filterNot { Character.getType(it) == Character.FORMAT.toInt() }.trim()
    return t.isEmpty() || (t.count { it.isDigit() } >= 3 && t.all { it.isDigit() || it.isWhitespace() || it in "+-().,/;،*#" })
}

/**
 * What the one question at a type change says (BC-2904, the owner, 23 Dec 2026): [after] is the form's row, [given] what was
 * given to him before that may have been a sale or a payment, [back] the money he handed back while a supplier.
 */
class TypeQuestion(val after: Party, val given: com.innovation313.roshankhata.data.GivenBefore, val back: Double) {
    companion object {
        /** Null: his type is not changed, or there is nothing to ask. */
        suspend fun of(dao: com.innovation313.roshankhata.data.KhataDao, before: Party?, after: Party): TypeQuestion? {
            if (before == null || before.isCustomer == after.isCustomer) return null
            val given = dao.givenBeforeTypeChange(before.id)
            return if (given.count == 0) null else TypeQuestion(after, given, if (after.isCustomer) dao.moneyBackBefore(before.id) else 0.0)
        }
    }
}

/** The phone's question, word for word; closed without an answer it says [TypeAnswer.KEEP][com.innovation313.roshankhata.data.TypeAnswer.KEEP]: no figure of the past moves. */
@Composable
fun TypeQuestionDialog(ask: TypeQuestion, onAnswer: (com.innovation313.roshankhata.data.TypeAnswer) -> Unit) {
    val close = { onAnswer(com.innovation313.roshankhata.data.TypeAnswer.KEEP) }
    val title = word(W.change_party_type)
    AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(520.dp), height = fitH(340.dp))) {
        DialogFrame(title, onClose = close, footer = {
            FluentButton(word(W.party_type_was_payment), { onAnswer(com.innovation313.roshankhata.data.TypeAnswer.PAYMENT) }, kind = ButtonKind.STANDARD)
            FluentButton(word(W.party_type_was_sale), { onAnswer(com.innovation313.roshankhata.data.TypeAnswer.SALE) }, kind = ButtonKind.ACCENT)
        }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(com.innovation313.roshankhata.words.plural(com.innovation313.roshankhata.words.WP.party_type_given_before, ask.given.count, Format.moneyLtr(ask.given.total), ask.given.count),
                    color = LocalRoshanColors.current.ink, fontSize = 14.sp)
                if (com.innovation313.roshankhata.data.Money.isPositive(ask.back)) Text(word(W.party_type_money_back, Format.moneyLtr(ask.back)), color = LocalRoshanColors.current.ink, fontSize = 14.sp)
                Text(word(W.party_type_no_answer), color = LocalRoshanColors.current.textMuted, fontSize = 13.sp)
            }
        }
    }
}
