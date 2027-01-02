package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.AnswerBook
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.AnswerEnv
import com.innovation313.roshankhata.data.BookRecords
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.HudhudCardLook
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Two things on Hudhud's card on the computer (2 Jan 2027, the phone's ui/HudhudCards.kt): the choices of a question he is not sure of, as
 * rows to click, the answer opening in the one clicked; and the pictures the book keeps, shown large by the app's own window
 * ([PhotoDialog]). What both platforms draw alike is [HudhudCardLook].
 */

/** The card with the choices, the question it answered, and the choice whose answer is open (null: none). */
data class DeskChoosing(val card: AnswerCard, val ask: Hudhud.Ask?, val opened: Hudhud.Ask? = null)

/** A card the panel opens on in place of its greeting, with the question over it (the screen proofs' made-up cards). */
class DeskFirst(val asked: String, val card: AnswerCard, val choosing: DeskChoosing? = null)

private val ROW = RoundedCornerShape(16.dp)
private val PICTURE = RoundedCornerShape(14.dp)

/** The choices: a heading and every row, then "none of these"; or the opened one with [answer] in it, and the others quieter under it. */
@Composable
internal fun HudhudChoiceRows(
    c: DeskChoosing, env: AnswerEnv, onPick: (Hudhud.Ask, String) -> Unit, onNone: (String) -> Unit, onFold: () -> Unit, answer: @Composable () -> Unit
) {
    val colours = LocalRoshanColors.current
    val words = remember(c.card, env) { HudhudDeskEnv.labelled(env, c.card.options, c.card) }
    val open = c.opened
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (open == null) {
            CardHead(c.card.label ?: word(W.hudhud_card_pick), HudhudCardLook.hint(c.card.lines, word(W.hudhud_card_pick_hint_pc)))
            answer()
        } else Column(
            Modifier.fillMaxWidth().clip(ROW).background(Look.control).border(2.dp, Look.actionEdge, ROW).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HoverTip(word(W.hudhud_card_close)) {
                ChoiceLine(open, words.firstOrNull { it.first == open }?.second.orEmpty(), Modifier.fillMaxWidth().press(ROW, onClick = onFold), open = true)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Look.line))
            answer()
        }
        HudhudCardLook.rest(words, words.firstOrNull { it.first == open }).forEach { (ask, label) ->
            ChoiceLine(
                ask, label,
                Modifier.fillMaxWidth().clip(ROW).background(Look.control).border(1.dp, Look.strokeCard, ROW).press(ROW) { onPick(ask, label) }
                    .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                quiet = open != null
            )
        }
        if (open == null) {
            val none = word(W.hudhud_card_none)
            Box(Modifier.fillMaxWidth().press(ROW) { onNone(none) }.heightIn(min = 44.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                Text(none, color = colours.textMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun CardHead(title: String?, hint: String) {
    val c = LocalRoshanColors.current
    Column(Modifier.fillMaxWidth()) {
        title?.takeIf { it.isNotBlank() }?.let { Text(it, Modifier.semantics { heading() }, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        Text(hint, color = c.textMuted, fontSize = 13.sp)
    }
}

/** A choice's line: the green tile with its kind, its words, the arrow (turned up where its answer is open). */
@Composable
private fun ChoiceLine(ask: Hudhud.Ask, label: String, modifier: Modifier, open: Boolean = false, quiet: Boolean = false) {
    val c = LocalRoshanColors.current
    val tile = RoundedCornerShape(10.dp)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(34.dp).alpha(if (quiet) 0.75f else 1f).clip(tile).background(Look.action).border(1.dp, Look.actionEdge, tile),
            contentAlignment = Alignment.Center
        ) { Glyph(glyphOf(ask), Look.onAction, 20) }
        Text(label, Modifier.weight(1f), color = if (quiet) c.inkSoft else c.ink, fontSize = 15.sp)
        if (open) Box(Modifier.rotate(180f)) { Glyph("ic_chevron_down", c.brandGreenText, 22) } else Glyph("ic_chevron_right", c.brandGreenText, 22)
    }
}

private fun glyphOf(ask: Hudhud.Ask): String = when (HudhudCardLook.glyph(ask)) {
    HudhudCardLook.Glyph.GET -> "ic_hudhud_opt_get"
    HudhudCardLook.Glyph.TIME -> "ic_hudhud_opt_time"
    HudhudCardLook.Glyph.GOODS -> "ic_hudhud_opt_goods"
    HudhudCardLook.Glyph.ASK -> "ic_hudhud_opt_ask"
}

/**
 * One customer's own picture beside his name, with the card's own lines and figure and the two buttons; [onKhata] null: no page to open.
 * [hidden]: Home's balance is hidden, so the picture and the amounts are not drawn; a click is the owner's own asking, and shows the picture.
 */
@Composable
internal fun HudhudPersonPicture(card: AnswerCard, p: BookRecords.Picture, hidden: Boolean, onKhata: (() -> Unit)?) {
    val c = LocalRoshanColors.current
    val said = LocalWords.current
    var large by remember(p) { mutableStateOf(false) }
    val name = p.who?.takeIf { it.isNotBlank() }?.let(Format::isolate) ?: card.label ?: word(W.party_photo)
    val picture = rememberPicture(p.path, 260, hidden)
    fun shy(text: String) = if (hidden) HudhudCardLook.hide(text) else text
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, color = c.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            (listOfNotNull(card.label.takeUnless { HudhudCardLook.sameName(it, name) }) + card.lines).forEach { Text(shy(it), color = c.textMuted, fontSize = 13.sp) }
            card.figure?.let { Text(if (hidden && card.money) HudhudCardLook.MASK else shy(it), color = owedColour(card.owed, hidden), fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            PictureNote(picture, hidden)
        }
    }
    val face: @Composable () -> Unit = { PictureBox(picture, hidden, "ic_person", word(W.view_photo), 112.dp, 112.dp) { large = true } }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (LocalDensity.current.fontScale >= 1.5f) { face(); words(Modifier.fillMaxWidth()) }
        else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { face(); words(Modifier.weight(1f)) }
        WrapRow(Modifier.fillMaxWidth(), lineGap = 8.dp) {
            if (hidden || !picture.missing) FluentButton(word(W.hudhud_card_enlarge), { large = true }, kind = ButtonKind.ACCENT)
            if (onKhata != null) FluentButton(word(card.openLabel ?: W.hudhud_card_khata), onKhata)
        }
    }
    if (large) PhotoDialog(HudhudCardLook.large(p) { said.text(it) }, p.path) { large = false }
}

/** Money owed in the khata's own two colours; a hidden figure keeps the card's, so its colour says nothing either. */
@Composable
private fun owedColour(owed: Boolean?, hidden: Boolean) =
    if (owed == null || hidden) Look.accent else if (owed) LocalRoshanColors.current.owedToMe else LocalRoshanColors.current.iOwe

/** The pictures as rows, the newest first: a small copy, what it is of, its day, its amount; a click shows it large. */
@Composable
internal fun HudhudPictureRows(card: AnswerCard, hidden: Boolean) {
    val said = LocalWords.current
    var many by remember(card) { mutableStateOf(HudhudCardLook.AT_ONCE) }
    var large by remember(card) { mutableStateOf<BookRecords.Picture?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardHead(card.label, word(W.hudhud_card_newest_pc))
        card.pictures.take(many).forEach { p -> PictureRow(p, card.pictures, hidden) { large = p } }
        if (card.pictures.size > many) FluentButton(word(W.more_options), { many += HudhudCardLook.AT_ONCE }, kind = ButtonKind.SUBTLE)
    }
    large?.let { p -> PhotoDialog(HudhudCardLook.large(p) { said.text(it) }, p.path) { large = null } }
}

@Composable
private fun PictureRow(p: BookRecords.Picture, all: List<BookRecords.Picture>, hidden: Boolean, onLarge: () -> Unit) {
    val c = LocalRoshanColors.current
    val said = LocalWords.current
    val picture = rememberPicture(p.path, 160, hidden)
    val opens = hidden || !picture.missing
    Row(
        Modifier.fillMaxWidth().clip(ROW).background(Look.control).border(1.dp, Look.strokeCard, ROW)
            .then(if (opens) Modifier.press(ROW, onClick = onLarge) else Modifier).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PictureBox(picture, hidden, "ic_image", null, 48.dp, 60.dp, null)
        Column(Modifier.weight(1f)) {
            Text(HudhudCardLook.title(p) { said.text(it) }, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            HudhudCardLook.sub(p, all)?.let { Text(it, color = c.textMuted, fontSize = 13.sp) }
            p.amount?.let { Text(if (hidden) HudhudCardLook.MASK else AnswerBook.money(it), color = owedColour(p.owed, hidden), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            PictureNote(picture, hidden)
        }
        if (opens) Glyph("ic_chevron_right", c.brandGreenText, 22)
    }
}

/** A picture as far as it is read: [missing] only once it was looked for and is not on this computer. */
private class ReadPicture(val bitmap: ImageBitmap? = null, val missing: Boolean = false)

/** Read small and off the window's thread ([Photos.bitmap]); not at all while [hidden]. */
@Composable
private fun rememberPicture(path: String, max: Int, hidden: Boolean): ReadPicture {
    val read by produceState(ReadPicture(), path, max, hidden) {
        value = ReadPicture()
        if (!hidden) value = withContext(Dispatchers.IO) { Photos.bitmap(path, max) }.let { ReadPicture(it, missing = it == null) }
    }
    return read
}

@Composable
private fun PictureNote(p: ReadPicture, hidden: Boolean) {
    val words = if (hidden) word(W.hudhud_card_hidden) else if (p.missing) word(W.photo_missing) else return
    Text(words, color = LocalRoshanColors.current.textMuted, fontSize = 12.sp)
}

/** The picture in its rounded place, or a quiet glyph: not read yet, not on this computer, or hidden. */
@Composable
private fun PictureBox(p: ReadPicture, hidden: Boolean, glyph: String, name: String?, wide: Dp, high: Dp, onClick: (() -> Unit)?) {
    val shape: Shape = PICTURE
    Box(
        Modifier.width(wide).height(high).clip(shape).background(Look.accentTint).border(1.dp, Look.strokeCard, shape)
            .then(if (onClick != null && (hidden || !p.missing)) Modifier.press(shape, name = name, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (p.bitmap != null) Image(p.bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Glyph(if (hidden) "ic_eye_closed" else glyph, Look.accent, if (wide > 80.dp) 52 else 24)
    }
}
