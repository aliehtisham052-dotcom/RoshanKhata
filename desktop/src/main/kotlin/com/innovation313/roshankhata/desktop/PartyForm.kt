package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
fun PartyForm(existing: Party?, book: List<PartyWithBalance>, onSave: (Party) -> Unit, onCancel: () -> Unit, home: java.io.File? = null, businessId: Long = 1L) {
    val c = LocalRoshanColors.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var father by remember { mutableStateOf(existing?.fatherName.orEmpty()) }
    var village by remember { mutableStateOf(existing?.village.orEmpty()) }
    var customer by remember { mutableStateOf(existing?.isCustomer ?: true) }
    var limit by remember { mutableStateOf(existing?.creditLimit?.let { Calc.trim(it) }.orEmpty()) }
    // The owner's private note (schema 43), on an existing party, as the phone's Edit details has it.
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var photo by remember { mutableStateOf(existing?.photoPath) }
    val focus = rememberFocusFirstEmpty(name.isNotBlank(), phone.isNotBlank())
    var photoVersion by remember { mutableStateOf(0) }
    var photoFailed by remember { mutableStateOf(false) }
    val photoTitle = word(W.set_photo)
    // The book's names and numbers worked out once, off the window's thread (25 Nov 2026, BC-306): matchExisting
    // normalised every name of the book on every keystroke. The phone's form uses the same Index (KhataActivity).
    val index by produceState<DuplicateDetector.Index?>(null, book, existing) {
        value = withContext(Dispatchers.Default) {
            DuplicateDetector.Index(book.filter { it.id != existing?.id }.map { DuplicateDetector.Candidate(it.id, it.name, it.phone, it.isCustomer, it.balance) })
        }
    }
    val similar = index?.match(name.trim(), phone.trim().ifEmpty { null })
    // In a dialog, Esc and the ✕ ask first once anything differs from how the form opened (17 Nov 2026, audit L005).
    fun formNow(): List<Any?> = listOf(name, phone, father, village, customer, limit, note, photo, photoVersion)
    val opened = rememberOpened(formNow())
    FormTyped { typedSince(opened, formNow()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Inside a dialog its head says it (one title, Marhala 2).
        if (!inDialog()) Text(word(if (existing == null) W.add_party else W.edit_party), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        TwoWay(word(W.customer), word(W.supplier), customer) { customer = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FluentField(name, { name = it }, Modifier.weight(1f), label = word(W.name), focusRequester = focus[0])
            FluentField(phone, { phone = it }, Modifier.weight(1f), label = word(W.phone_optional), leadingIcon = "ic_phone", ltr = true, focusRequester = focus[1])
        }
        similar?.let { m ->
            Text(
                m.phone?.let { word(W.add_party_duplicate_with_phone, m.name, Format.ltr(it)) } ?: word(W.add_party_duplicate_name_only, m.name),
                color = c.owedToMe, fontSize = 13.sp
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FluentField(father, { father = it }, Modifier.weight(1f), label = word(W.father_name_optional))
            FluentField(village, { village = it }, Modifier.weight(1f), label = word(W.village_optional))
        }
        if (existing != null && home != null) {
            // A face to know the customer by (the phone's party photo): kept on this computer only.
            val bmp = remember(photo, photoVersion) { Photos.bitmap(photo, 240) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(72.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.pageBg),
                    contentAlignment = Alignment.Center
                ) {
                    bmp?.let { androidx.compose.foundation.Image(it, contentDescription = word(W.party_photo), modifier = Modifier.size(72.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                }
                TextButton({
                    Photos.pick(photoTitle)?.let { src ->
                        val target = Photos.partyFile(home, businessId, existing.id)
                        if (Photos.save(src, target, max = 600)) { photo = target.absolutePath; photoVersion++; photoFailed = false } else photoFailed = true
                    }
                }) { Text(word(if (bmp == null) W.set_photo else W.change_photo), color = c.brandGreenText) }
                if (photo != null) FluentButton(word(W.remove_photo), { photo = null }, kind = ButtonKind.DANGER)
            }
            if (photoFailed) Text(word(W.photo_save_failed), color = c.owedToMe, fontSize = 12.sp)
            Text(word(W.photo_privacy_note), color = c.textMuted, fontSize = 11.sp)
        }
        // The limit box by the one rule the phone's limit dialog reads (BC-1392): a figure typed below nought, or words that are no
        // figure, are refused with the reason under the box and Save waits; they were made 500 or "no limit" without a word.
        val limitRead = Calc.limit(limit)
        val limitRefused = existing != null && (limitRead is Calc.Limit.BelowZero || limitRead is Calc.Limit.Unreadable)
        if (existing != null) {
            FluentField(limit, { limit = it }, Modifier.fillMaxWidth(), label = word(W.credit_limit), placeholder = word(W.credit_limit_hint),
                help = word(when (limitRead) { is Calc.Limit.BelowZero -> W.amount_no_minus; is Calc.Limit.Unreadable -> W.enter_valid_amount; else -> W.credit_limit_help }),
                calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
            FluentField(
                note, { note = it.take(com.innovation313.roshankhata.data.PartyNote.MAX) }, Modifier.fillMaxWidth(),
                label = word(W.party_note_label), help = word(W.party_note_help), singleLine = false
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            CancelButton(onCancel)
            FluentButton(word(W.save), kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = name.isNotBlank() && !limitRefused, onClick = {
                fun typed(v: String) = v.trim().ifEmpty { null }
                val base = existing ?: Party(name = name.trim(), isCustomer = customer)
                onSave(
                    base.copy(
                        name = name.trim(), phone = typed(phone), fatherName = typed(father), village = typed(village),
                        isCustomer = customer,
                        photoPath = if (existing == null) null else photo,
                        // A cleared limit is "no limit", never zero.
                        creditLimit = if (existing == null) null else (limitRead as? Calc.Limit.Set)?.value,
                        note = if (existing == null) null else com.innovation313.roshankhata.data.PartyNote.clean(note)
                    )
                )
            })
        }
    }
}
