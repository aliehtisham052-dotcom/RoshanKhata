package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.innovation313.roshankhata.screens.calcKeys
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.data.WhenWords
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/*
 * Fluent controls (1.10.0): the Figma mockups of 20 Oct drawn as Windows 11
 * draws its own — 32 dp controls with 4 dp corners, cards with 8 dp corners and
 * a 1 px edge, a label above a text box, one accent button per page. Every
 * pane reaches for these instead of Material's taller defaults.
 */

/** A button's kind: the one filled accent button, the standard outlined one, or a quiet one with no edge. */
enum class ButtonKind { ACCENT, STANDARD, SUBTLE, DANGER }

/**
 * The Cancel of a form or a question (25 Nov 2026, the owner's yes: as the phone's FormGuard asks). It closes through
 * the dialog's guard ([guardedClose]): at once when nothing was typed, else after "Discard what you typed?". A Cancel
 * that is not a close (the entry form's "put the line back") stays a plain [FluentButton].
 */
@Composable
fun CancelButton(onClick: () -> Unit, modifier: Modifier = Modifier, kind: ButtonKind = ButtonKind.STANDARD, enabled: Boolean = true) =
    FluentButton(word(W.cancel), guardedClose(onClick), modifier, kind = kind, enabled = enabled)

/**
 * A button: 32 tall (40 [tall]), the phone's 8 dp corners, bold 14 sp words,
 * an optional glyph ([icon], one of the phone's white glyphs) before them. The
 * accent one is the phone's deep green with a gold edge.
 */
@Composable
fun FluentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.STANDARD,
    icon: String? = null,
    enabled: Boolean = true,
    tall: Boolean = false,
    /**
     * Something at the button's far end after its words (the counter's F12 key, Marhala 4): the button then
     * fills the width it is given, the words at its start and this at its end.
     */
    trailing: (@Composable () -> Unit)? = null
) {
    val c = LocalRoshanColors.current
    // In a dialog's footer the accent button is the dialog's answer to Ctrl+Enter ([DialogAnswer]).
    val answer = LocalDialogAnswer.current
    if (answer != null && kind == ButtonKind.ACCENT) {
        val click = androidx.compose.runtime.rememberUpdatedState(if (enabled) onClick else null)
        androidx.compose.runtime.DisposableEffect(answer) {
            val read = { click.value }
            answer.add(read)
            onDispose { answer.remove(read) }
        }
    }
    val fill = when (kind) {
        ButtonKind.ACCENT -> Look.action
        ButtonKind.STANDARD -> Look.control
        ButtonKind.SUBTLE -> Color.Transparent
        ButtonKind.DANGER -> Look.getTint
    }
    val words = when (kind) {
        ButtonKind.ACCENT -> Look.onAction
        ButtonKind.DANGER -> c.owedToMe
        else -> c.ink
    }
    val wash = if (kind == ButtonKind.ACCENT) Color.Black.copy(alpha = 0.14f) else Look.hover
    Row(
        modifier.heightIn(min = if (tall) 40.dp else 32.dp)
            .clip(Look.ctl)
            .background(eased(if (enabled) fill else Look.subtle))
            // The phone's primary button: the chosen green with its darker edge (the owner's pick, 2 Jan 2027).
            .then(
                when {
                    kind == ButtonKind.STANDARD -> Modifier.border(1.dp, Look.edge, Look.ctl)
                    kind == ButtonKind.ACCENT && enabled -> Modifier.border(1.dp, Look.actionEdge, Look.ctl)
                    else -> Modifier
                }
            )
            .press(Look.ctl, wash = wash, enabled = enabled, onClick = onClick)
            .padding(start = if (icon != null) 10.dp else 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) Glyph(icon, if (enabled) words else c.textMuted, 16)
        Text(text, color = if (enabled) words else c.textMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

/** A square button holding one glyph, 32 dp ([size] for the header's 36); [tip] is its words for the hover tip. */
@Composable
fun IconAction(icon: String, tip: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null, filled: Boolean = false, size: Int = 32) {
    val c = LocalRoshanColors.current
    HoverTip(tip) {
        Box(
            modifier.size(size.dp).clip(Look.ctl)
                .background(if (filled) Look.accentTint else Look.control)
                .border(1.dp, if (filled) Look.accent else Look.edge, Look.ctl)
                .press(Look.ctl, name = tip, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Glyph(icon, tint ?: if (filled) Look.accent else c.inkSoft, if (size >= 36) 19 else 18) }
    }
}

/** A small round count on a button's corner (the bell's alerts). */
@Composable
fun Badge(count: Int, modifier: Modifier = Modifier) {
    val c = LocalRoshanColors.current
    if (count <= 0) return
    Text(
        if (count > 99) "99+" else count.toString(),
        modifier.background(c.gaveFill, CircleShape).padding(horizontal = 5.dp, vertical = 1.dp),
        color = Color.White, fontSize = heldSp(10f, 1.3f), fontWeight = FontWeight.Bold
    )
}

/** A choice pill: 28 tall, round, filled with the accent when [on]. */
@Composable
fun FluentPill(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    Text(
        text,
        modifier.clip(CircleShape).background(eased(if (on) Look.pickedFill else Look.subtle))
            .then(if (on) Modifier.border(1.dp, Look.actionEdge, CircleShape) else Modifier)
            .press(CircleShape, wash = if (on) Color.Black.copy(alpha = 0.12f) else Look.hover, selected = on, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = if (on) Look.onPicked else c.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
    )
}

/** A card: the layer colour, 8 dp corners, a 1 px edge, a whisper of shadow. */
@Composable
fun FluentCard(modifier: Modifier = Modifier, padding: Int = 16, content: @Composable () -> Unit) {
    Box(modifier.clip(Look.card).background(Look.layer).border(1.dp, Look.strokeCard, Look.card).padding(padding.dp)) { content() }
}

/** A card's title row: bold 16 sp, with anything on the end side. */
@Composable
fun CardTitle(text: String, end: (@Composable () -> Unit)? = null) {
    val c = LocalRoshanColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        end?.invoke()
    }
}

/**
 * A page's head, as every Figma screen: the title at 28 sp with its line under
 * it, then the page's own actions on the end side (the last one the accent).
 */
@Composable
fun PageHeader(title: String, subtitle: String?, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}) {
    // Inside the window its top row draws the head (Marhala 2): written there once composed, nothing here.
    val head = LocalPageHead.current
    if (head != null) {
        androidx.compose.runtime.SideEffect { head.title = title; head.subtitle = subtitle; head.actions = actions }
        return
    }
    val c = LocalRoshanColors.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, color = c.inkSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        actions()
    }
}

/**
 * A Fluent text box: a 12 sp label above, a 32 dp box with 4 dp corners, the
 * accent line along its foot while it has the focus, and a help line under it.
 */
@Composable
fun FluentField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    help: String? = null,
    prefix: String? = null,
    leadingIcon: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    big: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    enabled: Boolean = true,
    /** Shown as dots (a PIN). */
    password: Boolean = false,
    /**
     * Calc mode (21 Oct 2026): the running total under the box while it holds
     * a sum, worked out on Enter / "=" and when the cursor leaves.
     */
    calc: com.innovation313.roshankhata.screens.CalcKind? = null,
    /**
     * Left to right whatever the page's direction (a phone number, R15 23 Oct
     * 2026): digits alone take the paragraph's direction, so in an RTL window
     * "0300 1234567" read "1234567 0300" while it was typed.
     */
    ltr: Boolean = false,
    /** Takes the cursor when the form opens (point 22): see [FocusFirstEmpty]. */
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    /** What is wrong with what was typed (a wrong PIN, a refused figure): red words under a red edge, read out at once. */
    error: String? = null,
    /** The round box of Hudhud's panel (31 Dec 2026): 48 dp, round ends, its edge green while it has the cursor (no line along its foot). */
    round: Boolean = false
) {
    val c = LocalRoshanColors.current
    val shape = if (round) CircleShape else Look.ctl
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    // A page's search box is where Ctrl+F goes ([PageHead.find]); a dialog's is not the page's.
    val head = LocalPageHead.current.takeIf { leadingIcon == "ic_search" && LocalDialogChrome.current == null }
    val ownFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val cursor = focusRequester ?: ownFocus.takeIf { head != null }
    androidx.compose.runtime.DisposableEffect(head, cursor) {
        if (head != null) head.find = cursor
        onDispose { if (head != null && head.find === cursor) head.find = null }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        label?.let { Text(it, color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Column(
            Modifier.fillMaxWidth().clip(shape).background(if (enabled) Look.control else Look.subtle)
                .border(if (error != null || (round && focused)) 1.5.dp else 1.dp, eased(if (error != null) c.owedToMe else if (focused) Look.accent else Look.edge), shape)
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = if (big || round) 48.dp else 32.dp)
                    .padding(start = if (round) 20.dp else 10.dp, end = if (round) 6.dp else 10.dp).padding(vertical = if (singleLine) 0.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                leadingIcon?.let { Glyph(it, c.inkSoft, 16) }
                prefix?.let { Text(it, color = c.inkSoft, fontSize = if (big) 16.sp else 14.sp, fontWeight = FontWeight.SemiBold) }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, color = c.textMuted, fontSize = if (big) 20.sp else 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier.fillMaxWidth().then(if (cursor != null) Modifier.focusRequester(cursor) else Modifier).then(enterRunsDone(singleLine, keyboardActions))
                            .then(if (singleLine) Modifier else tabLeaves())
                            // The label is a text of its own above the box: a screen reader heard "edit" and the figure, never what of.
                            .semantics { (label ?: placeholder)?.let { contentDescription = it } }.then(
                            if (calc != null) Modifier.calcKeys({ value }, calc, onValueChange) else Modifier
                        ),
                        textStyle = TextStyle(
                            color = c.ink, fontSize = if (big) 22.sp else 14.sp, fontWeight = if (big) FontWeight.SemiBold else FontWeight.Normal,
                            textDirection = if (ltr) androidx.compose.ui.text.style.TextDirection.Ltr else androidx.compose.ui.text.style.TextDirection.Unspecified
                        ),
                        cursorBrush = SolidColor(Look.accent),
                        singleLine = singleLine,
                        interactionSource = source,
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        enabled = enabled,
                        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation()
                            else androidx.compose.ui.text.input.VisualTransformation.None
                    )
                }
                trailing?.invoke()
            }
            // Fluent's focus line: 2 dp of accent along the foot of the box.
            if (!round) Box(Modifier.fillMaxWidth().height(2.dp).background(eased(if (focused) Look.accent else Color.Transparent)))
        }
        // While the box holds a sum, its total takes the help line's place (a box whose help is
        // already its figure would otherwise say it twice).
        // A figure typed below nought in a box that reads a magnitude says why in its place (BC-1412, calcLine).
        val sumLine = calc?.let { com.innovation313.roshankhata.screens.calcLine(value, it) }
        val refusedLine = calc?.let { com.innovation313.roshankhata.screens.CalcText.refused(value, it) } == true
        if (sumLine != null) Text(sumLine, color = if (refusedLine) c.owedToMe else Look.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = if (refusedLine) 2 else 1)
        else if (error == null) help?.let { Text(it, color = c.textMuted, fontSize = 12.sp) }
        error?.let { StatusText(it, bad = true) }
    }
}

/**
 * Enter runs a one-line box's Done on the computer, exactly once (Marhala 4, part 10): whether Compose's own Enter
 * reaches onDone depends on the IME action a box names, and the PIN boxes named none, so a typed PIN could wait for a
 * click. The key is taken here, before the box sees it, so Done never runs twice. Boxes without a Done are untouched
 * (a sum box works its sum out on Enter itself).
 */
private fun enterRunsDone(singleLine: Boolean, actions: KeyboardActions): Modifier {
    val done = actions.onDone ?: return Modifier
    if (!singleLine) return Modifier
    val scope = object : androidx.compose.foundation.text.KeyboardActionScope {
        override fun defaultKeyboardAction(imeAction: androidx.compose.ui.text.input.ImeAction) {}
    }
    return Modifier.onPreviewKeyEvent { e ->
        val enter = e.key == androidx.compose.ui.input.key.Key.Enter || e.key == androidx.compose.ui.input.key.Key.NumPadEnter
        if (enter && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) { done.invoke(scope); true } else false
    }
}

/** Tab leaves a box of several lines for the next control (Shift+Tab for the one before); Compose types a tab into it. */
@Composable
private fun tabLeaves(): Modifier {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    return Modifier.onPreviewKeyEvent { e ->
        if (e.key != androidx.compose.ui.input.key.Key.Tab || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) false
        else {
            focus.moveFocus(if (e.isShiftPressed) androidx.compose.ui.focus.FocusDirection.Previous else androidx.compose.ui.focus.FocusDirection.Next)
            true
        }
    }
}

/** The initials of a name on a tinted disc, [size] across; [index] picks one of four tints. */
@Composable
fun Avatar(name: String, size: Int = 36, index: Int = 0, rounded: Boolean = false, id: Long? = null) {
    val c = LocalRoshanColors.current
    val tints = listOf(
        Look.accentTint to Look.accent,
        Look.giveTint to Look.give,
        Look.getTint to c.owedToMe,
        Look.warnTint to Look.warn
    )
    // [id]: the party's own colours, the Khata list's (Marhala 4, the audit: by the row's place they moved as a
    // list was sorted or filtered); [index] only where there is no party.
    val (fill, ink) = if (id != null) Look.avatar(id) else tints[((index % tints.size) + tints.size) % tints.size]
    // [rounded]: the phone's soft square (the owner's mockup of 25 Oct 2026) instead of a circle.
    Box(Modifier.size(size.dp).background(fill, if (rounded) RoundedCornerShape((size * 0.3f).dp) else CircleShape), contentAlignment = Alignment.Center) {
        Text(Format.initials(name), color = ink, fontSize = heldSp(size * 0.36f, 1.15f), fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Letters set apart, for Latin capitals only (BC-2885, 23 Dec 2026). Urdu, Sindhi, Farsi and Arabic letters join, Hindi's
 * hang from one line and Bengali's too: set apart they come to pieces, and the phone never does it (Android leaves those
 * scripts alone), so its headings read well while the computer's fell apart.
 */
fun spacedLetters(text: String, sp: Float): androidx.compose.ui.unit.TextUnit =
    if (text.all { it.code < 0x0250 || !it.isLetter() }) sp.sp else 0.sp

/** A table's header row: 12 sp bold labels on the subtle fill. [columns]: each label with its width in dp (0 fills). */
@Composable
fun TableHead(columns: List<Pair<String, Int>>, endAligned: Set<Int> = emptySet()) {
    val c = LocalRoshanColors.current
    Row(Modifier.fillMaxWidth().background(Look.subtle).padding(horizontal = 16.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        columns.forEachIndexed { i, (label, w) ->
            Text(
                label, if (w > 0) Modifier.width(w.dp) else Modifier.weight(1f),
                color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = if (i in endAligned) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start
            )
        }
    }
}

/** A table's header row whose columns share the width by weight, for rows laid out with Modifier.weight. */
@Composable
fun WeightedHead(columns: List<Pair<String, Float>>, endAligned: Set<Int> = emptySet()) {
    val c = LocalRoshanColors.current
    Row(Modifier.fillMaxWidth().background(Look.subtle).padding(horizontal = 12.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        columns.forEachIndexed { i, (label, w) ->
            Text(
                label, Modifier.weight(w), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = if (i in endAligned) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start
            )
        }
    }
}

/** The quiet line between rows and under a card's title. */
@Composable
fun Rule() { HorizontalDivider(color = Look.line) }

/** The words of an icon-only control as its hover tip. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HoverTip(text: String, content: @Composable () -> Unit) {
    val c = LocalRoshanColors.current
    androidx.compose.foundation.TooltipArea(
        tooltip = {
            Text(
                text,
                Modifier.background(c.ink, Look.ctl).padding(horizontal = 10.dp, vertical = 6.dp),
                color = c.surface, fontSize = 12.sp
            )
        },
        delayMillis = 400
    ) { content() }
}

/** A key's name in a small outlined box ("Ctrl K"). */
@Composable
fun KeyCap(text: String) {
    val c = LocalRoshanColors.current
    Text(text, Modifier.border(1.dp, Look.edge, Look.ctl).padding(horizontal = 5.dp, vertical = 1.dp), color = c.textMuted, fontSize = 11.sp, maxLines = 1, softWrap = false)
}

/** Space between a header's actions. */
@Composable
fun Gap(w: Int = 8) { Spacer(Modifier.width(w.dp)) }

// ---- Page and dialog frames (Phase 2, 20 Oct): every pane on the same rhythm as the Figma screens ----

/**
 * A page as the Figma screens draw one: 24 dp from the sides, the head (title,
 * its line, the actions on the end side), then the content 16 dp apart. [scroll]
 * false when the content holds its own list (LazyColumn) and must fill the height.
 */
@Composable
fun FluentPage(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    scroll: Boolean = true,
    actions: @Composable () -> Unit = {},
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    if (scroll) ScrollBox(modifier.fillMaxSize(), padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 18.dp), spacing = 16) {
        PageHeader(title, subtitle, actions = actions)
        content()
    } else Column(modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PageHeader(title, subtitle, actions = actions)
        content()
    }
}

/** A card holding rows (a list, a table): no padding of its own, clipped, the rows draw their own dividers. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(modifier.clip(Look.card).background(Look.layer).border(1.dp, Look.strokeCard, Look.card), content = content)
}

/** A card's head row inside a [ListCard]: the title, a count or note on the end side, the line under it. */
@Composable
fun ListHead(title: String, end: String? = null, endContent: (@Composable () -> Unit)? = null) {
    val c = LocalRoshanColors.current
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        end?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 1, softWrap = false) }
        endContent?.invoke()
    }
    Rule()
}

/**
 * An empty page's middle (the Figma empty state): the section's tile on a soft
 * disc, a 20 sp line, two lines of why, and the one action that fills it.
 * [guest]: a list Hudhud welcomes the owner to: he stands at the words' start side, or in the tile's place where the page is narrow.
 */
@Composable
fun EmptyState(icon: String, title: String, text: String?, modifier: Modifier = Modifier, guest: Boolean = false, action: (@Composable () -> Unit)? = null) {
    val him = com.innovation313.roshankhata.data.HudhudMoments.Place.EMPTY
    val welcomed = remember(guest) { guest && DeskGuests.comes(him) }
    if (!welcomed) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EmptyWords(title, text, Modifier.padding(32.dp), { EmptyTile(icon) }, action) }
        return
    }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (maxWidth < 560.dp) EmptyWords(title, text, Modifier.padding(32.dp), { HudhudGuest(him) }, action)
        else Row(Modifier.padding(32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            HudhudGuest(him)
            EmptyWords(title, text, Modifier.weight(1f, fill = false), { EmptyTile(icon) }, action)
        }
    }
}

/** The section's tile on its soft disc. */
@Composable
private fun EmptyTile(icon: String) {
    Box(Modifier.size(88.dp).background(Look.accentTint, CircleShape), contentAlignment = Alignment.Center) {
        tileIcon(icon)?.let { Image(it, contentDescription = null, modifier = Modifier.size(44.dp)) }
    }
}

/** The words of an [EmptyState] under their [head], and the action. */
@Composable
private fun EmptyWords(title: String, text: String?, modifier: Modifier, head: @Composable () -> Unit, action: (@Composable () -> Unit)?) {
    val c = LocalRoshanColors.current
    Column(modifier.widthIn(max = 480.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        head()
        Text(title, color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        text?.let { Text(it, color = c.inkSoft, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 20.sp) }
        action?.let { Spacer(Modifier.height(4.dp)); it() }
    }
}

/**
 * The inside of a DialogWindow drawn as a Fluent ContentDialog: the title
 * with its line and the close cross, the body (scrolling), and the footer
 * band with the buttons on the end side. [onClose] is the cross and Esc.
 */
@Composable
fun DialogFrame(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
    footerStart: (@Composable () -> Unit)? = null,
    /**
     * False for a body that scrolls itself — the shared forms (ReturnForm,
     * StockCountForm, ShiftScreen) and anything with a LazyColumn. A scrolling
     * body inside this frame's own scroll is measured with no height limit:
     * a nested verticalScroll throws, and a weighted LazyColumn gets no
     * height at all (21 Oct 2026, found reading the return dialog).
     */
    scroll: Boolean = true,
    footer: @Composable () -> Unit,
    body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val c = LocalRoshanColors.current
    // This frame's head is the dialog's one title and ✕ (Marhala 2): the dialog draws none of its own.
    OwnDialogHead()
    Column(Modifier.fillMaxSize().background(Look.layer)) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let { Text(it, color = c.inkSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            // The frame's ✕ asks first when the form holds typing, as Esc does (L005): it named the close, not the question.
            val closeAsked = guardedClose(onClose)
            Box(Modifier.size(32.dp).clip(Look.ctl).press(Look.ctl, name = word(W.close), onClick = closeAsked), contentAlignment = Alignment.Center) { Glyph("ic_close", c.inkSoft, 14) }
        }
        if (scroll) ScrollBox(
            Modifier.weight(1f).fillMaxWidth(),
            padding = androidx.compose.foundation.layout.PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
            spacing = 14, content = body
        ) else Column(
            Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = body
        )
        Rule()
        // One line while its buttons fit; at large text they wrap, never one pushed out of the dialog (D01).
        ButtonBand(Modifier.fillMaxWidth().background(Look.layerAlt).padding(horizontal = 24.dp, vertical = 12.dp), start = footerStart) {
            androidx.compose.runtime.CompositionLocalProvider(LocalDialogAnswer provides LocalDialogChrome.current?.answer) { footer() }
        }
    }
}

/** A line of a figure in a card: its label small, the figure in its colour, a count or note under it. */
@Composable
fun FigureCard(label: String, amount: String, color: Color, modifier: Modifier = Modifier, under: String? = null, icon: String? = null, tint: Color? = null,
    /** A small square of this colour before the label: the key to a chart's colours (dues by age). */
    swatch: Color? = null) {
    val c = LocalRoshanColors.current
    Column(modifier.clip(Look.card).background(Look.layer).border(1.dp, Look.strokeCard, Look.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Box(Modifier.size(26.dp).background(tint ?: Look.subtle, Look.ctl), contentAlignment = Alignment.Center) { Glyph(icon, color, 14) }
            if (swatch != null) Box(Modifier.size(12.dp).background(swatch, RoundedCornerShape(3.dp)))
            Text(label, color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MoneyText(amount, color)
        under?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/**
 * When something was, said shortly as the mockup does (Home's dealings, the backup chip): Today 9:40 AM,
 * Yesterday 5:15 PM, Thu 4:10 PM, 12 Oct 6:20 PM — the shared [WhenWords] rule in the window's words.
 */
@Composable
fun whenWords(at: Long): String =
    WhenWords.whenWords(at, System.currentTimeMillis(), com.innovation313.roshankhata.words.LocalWords.current)

/** A quiet note line under a head: 12 sp, muted. */
@Composable
fun Note(text: String) { Text(text, color = LocalRoshanColors.current.textMuted, fontSize = 12.sp) }

/** A small status tag: words on a tint (Pending, Cleared, Bounced...). */
@Composable
fun Tag(text: String, color: Color, tint: Color) {
    Text(text, Modifier.background(tint, Look.ctl).padding(horizontal = 8.dp, vertical = 2.dp), color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
}

/** A day shown in a Fluent box with the calendar glyph; a click opens the picker. [tall] matches a big amount box beside it. */
@Composable
fun DateBox(label: String?, value: String?, placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier, tall: Boolean = false) =
    ChoiceBox(label, value, placeholder, onClick, modifier, tall, icon = "ic_calendar")

/**
 * A choice shown in a Fluent box (a supplier, a day): the label above, what is chosen — else [placeholder], muted —
 * and the [icon] at the end; a click opens the list or the picker (Marhala 4: the scheme form's whole supplier
 * list stood open in the form).
 */
@Composable
fun ChoiceBox(label: String?, value: String?, placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier, tall: Boolean = false, icon: String = "ic_chevron_down") {
    val c = LocalRoshanColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        label?.let { Text(it, color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Row(
            Modifier.fillMaxWidth().atLeastTall(if (tall) 48.dp else 32.dp).clip(Look.ctl).background(Look.control).border(1.dp, Look.edge, Look.ctl)
                .press(Look.ctl, name = label?.let { it + ": " + (value ?: placeholder) }, onClick = onClick).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(value ?: placeholder, Modifier.weight(1f), color = if (value != null) c.ink else c.textMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Glyph(icon, c.inkSoft, if (icon == "ic_calendar") 16 else 14)
        }
    }
}

/**
 * A party picked from the book for a form (a cheque, a plan, a bill): the chosen
 * one as a row with its avatar and a Change button; otherwise a search box with
 * the matches under it (NameSearch, the app's one rule).
 */
@Composable
fun PartyPicker(
    parties: List<com.innovation313.roshankhata.data.PartyWithBalance>,
    chosenId: Long?,
    onPick: (Long?) -> Unit,
    label: String,
    hint: String,
    modifier: Modifier = Modifier,
    /** The search box takes the cursor as the form opens: only where the party is the form's first question. */
    focusFirst: Boolean = false
) {
    val c = LocalRoshanColors.current
    var search by remember { mutableStateOf("") }
    val chosen = parties.firstOrNull { it.id == chosenId }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (chosen != null) {
            Row(
                Modifier.fillMaxWidth().clip(Look.ctl).background(Look.accentTint).border(1.dp, Look.accent, Look.ctl).padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Avatar(chosen.name, 28, id = chosen.id)
                Column(Modifier.weight(1f)) {
                    Text(Format.name(chosen.name), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // The balance with its side's words, as the khata says it (Marhala 4: "- Rs 5,000" said nothing of
                    // which way it ran); a settled account says so.
                    val side = com.innovation313.roshankhata.words.word(com.innovation313.roshankhata.screens.balanceSideWord(chosen.balance))
                    val owed = if (com.innovation313.roshankhata.data.Money.isZero(chosen.balance)) side else Format.moneyLtr(chosen.balance) + " " + side
                    Text(
                        listOfNotNull(chosen.phone?.takeIf { !samePhone(it, chosen.name) }?.let { Format.ltr(it) }, owed).dotted(),
                        color = c.inkSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                FluentButton(com.innovation313.roshankhata.words.word(com.innovation313.roshankhata.words.W.edit), { onPick(null) }, kind = ButtonKind.SUBTLE)
            }
        } else {
            val first = if (focusFirst) rememberFocusFirstEmpty(false)[0] else null
            FluentField(search, { search = it }, Modifier.fillMaxWidth(), placeholder = hint, leadingIcon = "ic_search", focusRequester = first)
            val q = search.trim().lowercase()
            val matching = parties.filter { com.innovation313.roshankhata.ui.NameSearch.matches(it.name, it.phone, q) }
            val shown = matching.take(50)
            ScrollBox(Modifier.fillMaxWidth().heightIn(max = 200.dp).clip(Look.ctl).background(Look.layer).border(1.dp, Look.strokeCard, Look.ctl)) {
                shown.forEachIndexed { i, p ->
                    Row(
                        Modifier.fillMaxWidth().press { onPick(p.id) }.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Avatar(p.name, 26, id = p.id)
                        Text(Format.name(p.name), Modifier.weight(1f), color = c.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        p.phone?.takeIf { !samePhone(it, p.name) }?.let { Text(Format.ltr(it), color = c.textMuted, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                    }
                    if (i < shown.lastIndex) Rule()
                }
            }
            // The list stops at fifty names: how many of how many, so a name not in it is searched for, not given up.
            if (matching.size > shown.size) Note("${shown.size} / ${matching.size}")
        }
    }
}

/**
 * A row of pills that scrolls sideways, with Windows' own scrollbar under it
 * while it does not fit (25 Oct 2026, the audit: the language, country and
 * report pills ran off the edge with no sign that more were there).
 */
@Composable
fun PillRow(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val state = rememberScrollState()
    Column(modifier) {
        Row(Modifier.fillMaxWidth().horizontalScroll(state), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
        if (state.maxValue in 1 until Int.MAX_VALUE) {
            androidx.compose.foundation.HorizontalScrollbar(
                androidx.compose.foundation.rememberScrollbarAdapter(state),
                Modifier.fillMaxWidth().padding(top = 3.dp)
            )
        }
    }
}

/** A card's modifier: the layer colour, 8 dp corners, the 1 px edge — for a list or a block that is not a [FluentCard]. */
@Composable
fun Modifier.card(): Modifier = this.clip(Look.card).background(Look.layer).border(1.dp, Look.strokeCard, Look.card)

/**
 * Material's OutlinedTextField in Fluent's clothes (4 dp corners, the accent
 * on focus, the control fill), for the forms not yet rewritten on [FluentField]:
 * the same call shape, so a pane changes one word.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun Outlined(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = androidx.compose.material3.LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    /** Calc mode, as on [FluentField]: the running total, worked out on Enter / "=" / leaving. */
    calc: com.innovation313.roshankhata.screens.CalcKind? = null
) {
    val c = LocalRoshanColors.current
    val sumLine = calc?.let { com.innovation313.roshankhata.screens.calcLine(value, it) }
    val refusedLine = calc?.let { com.innovation313.roshankhata.screens.CalcText.refused(value, it) } == true
    androidx.compose.material3.OutlinedTextField(
        value = value, onValueChange = onValueChange,
        modifier = (if (calc != null) modifier.calcKeys({ value }, calc, onValueChange) else modifier).then(if (singleLine) Modifier else tabLeaves()),
        enabled = enabled, readOnly = readOnly,
        textStyle = textStyle, label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
        supportingText = supportingText ?: sumLine?.let { line -> { Text(line, color = if (refusedLine) c.owedToMe else Look.accent, fontWeight = FontWeight.SemiBold, maxLines = if (refusedLine) 2 else 1) } },
        isError = isError, visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = singleLine, maxLines = maxLines, minLines = minLines,
        shape = Look.ctl,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Look.accent,
            unfocusedBorderColor = Look.edge,
            focusedLabelColor = Look.accent,
            unfocusedLabelColor = c.inkSoft,
            cursorColor = Look.accent,
            focusedContainerColor = Look.control,
            unfocusedContainerColor = Look.control,
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink
        )
    )
}

/**
 * A dialog window's size, no larger than the screen it opens on (21 Oct 2026,
 * the critical review): 29 of the 46 dialogs were taller than a 1366x768
 * laptop at 125% shows, and their Save buttons sat under the taskbar. Java's
 * usable screen (taskbar left out) is in the same units as a window's dp.
 */
fun fitH(h: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp =
    minOf(h, (usableScreen().height - 24).coerceAtLeast(320).dp)

fun fitW(w: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp =
    minOf(w, (usableScreen().width - 24).coerceAtLeast(360).dp)

private fun usableScreen(): java.awt.Rectangle =
    runCatching { java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
        .getOrDefault(java.awt.Rectangle(0, 0, 1366, 728))

/**
 * A question in the app's own dialog (Marhala 4, the audit: 58 questions were Material's, some with no title):
 * the dialog's one title and ✕, the question, Cancel and the one answer — red when it removes or undoes.
 */
@Composable
fun AskDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    danger: Boolean = false,
    height: Int = 280,
    /**
     * A word the owner must type exactly (case-sensitive; trimmed of edge spaces only) before the button works
     * (8 Nov 2026, the owner's phone test, point 24): deleting for good is never one stray click.
     */
    requireWord: String? = null
) {
    var typed by remember { mutableStateOf("") }
    val matches = requireWord == null || typed.trim() == requireWord.trim()
    AppDialog(onCloseRequest = onDismiss, title = title, state = rememberDialogState(width = fitW(480.dp), height = fitH((height + if (requireWord != null) 90 else 0).dp))) {
        DialogFrame(title, subtitle = subtitle, onClose = onDismiss, footer = {
            FluentButton(word(W.cancel), onDismiss, kind = ButtonKind.STANDARD)
            FluentButton(confirm, { if (matches) onConfirm() }, kind = if (danger) ButtonKind.DANGER else ButtonKind.ACCENT, enabled = matches)
        }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text, color = LocalRoshanColors.current.ink, fontSize = 14.sp)
                if (requireWord != null) {
                    FluentField(typed, { typed = it }, Modifier.fillMaxWidth(), label = word(W.business_delete_type_hint, requireWord))
                }
            }
        }
    }
}

/** Something said in the app's own dialog, with one OK (Marhala 4: the Material ones had no frame of the app's). */
@Composable
fun TellDialog(title: String, text: String, onClose: () -> Unit, height: Int = 260, guest: Boolean = false) {
    AppDialog(onCloseRequest = onClose, title = title, state = rememberDialogState(width = fitW(480.dp), height = fitH(height.dp))) {
        // Nothing to type here: Enter is OK.
        LocalDialogChrome.current?.answer?.plainEnter = true
        DialogFrame(title, onClose = onClose, footer = { FluentButton(word(W.ok), onClose, kind = ButtonKind.ACCENT) }) {
            // [guest]: a backup ended well, and Hudhud nods beside the words.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (guest) HudhudGuest(com.innovation313.roshankhata.data.HudhudMoments.Place.BACKUP, keepRoom = true)
                Text(text, Modifier.weight(1f), color = LocalRoshanColors.current.ink, fontSize = 14.sp)
            }
        }
    }
}

/**
 * Point 22 (8 Nov 2026): a form opens with the cursor in the first box that is still empty, not on the title or
 * nowhere. [firstEmpty] is the index of that box among [count]; the form gives each box its requester
 * (`requesters[i]`) and this asks the right one once the form is on screen.
 */
@Composable
fun rememberFocusFirstEmpty(vararg filled: Boolean): List<androidx.compose.ui.focus.FocusRequester> {
    val requesters = remember(filled.size) { List(filled.size) { androidx.compose.ui.focus.FocusRequester() } }
    val initial = remember { filled.toList() }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val i = initial.indexOfFirst { !it }.let { if (it < 0) 0 else it }
        kotlinx.coroutines.delay(60)
        runCatching { requesters[i].requestFocus() }
    }
    return requesters
}
