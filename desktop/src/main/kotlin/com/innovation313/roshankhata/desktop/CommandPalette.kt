package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/**
 * One box that reaches everything (Ctrl+K, 22 Dec 2026): 34 pages, the everyday tasks, every customer, supplier and
 * product, by any part of the name as the app's search reads names. With nothing typed it is the list of the keyboard's
 * shortcuts. It only goes to a page or opens the form a button opens: every PIN is asked where it always is, and no money
 * is shown in it.
 */
internal object CommandPalette {
    /** In this order when two answer equally well. */
    enum class Kind { TASK, PAGE, PARTY, PRODUCT }

    /** [also]: other names it answers to (the page's name in English and Roman Urdu), never shown. [keys]: its shortcut, shown. */
    class Row(val kind: Kind, val label: String, val sub: String? = null, val keys: String? = null, phone: String? = null, also: List<String> = emptyList(), val icon: String? = null, val go: () -> Unit) {
        val names: List<NameSearch.Key> = listOf(NameSearch.Key(label, phone)) + also.filter { it.isNotBlank() && it != label }.map { NameSearch.Key(it, null) }
    }

    private const val PER_KIND = 8

    /** The rows that answer [typed], best first, at most [PER_KIND] customers and as many products; with nothing typed the tasks and pages as they stand. */
    fun find(rows: List<Row>, typed: String): List<Row> {
        val q = NameSearch.Query(typed)
        if (q.isEmpty) return rows.filter { it.kind == Kind.TASK || it.kind == Kind.PAGE }
        val scored = rows.mapNotNull { r ->
            r.names.filter { NameSearch.matches(it, q) }.minOfOrNull { NameSearch.rank(it, q) }?.let { r to it }
        }.sortedWith(compareBy({ it.second }, { it.first.kind.ordinal }, { it.first.label.length }))
        val many = IntArray(Kind.entries.size)
        return scored.map { it.first }.filter { many[it.kind.ordinal]++ < PER_KIND }
    }
}

@Composable
internal fun CommandPaletteDialog(rows: List<CommandPalette.Row>, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    var typed by remember { mutableStateOf("") }
    val found = remember(rows, typed) { CommandPalette.find(rows, typed) }
    var lit by remember(typed) { mutableStateOf(0) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { focus.requestFocus() } }
    // The lit row stays in sight as the arrows move it.
    LaunchedEffect(lit, found) { if (found.isNotEmpty()) runCatching { list.scrollToItem((litRow(lit, found.size) - 3).coerceAtLeast(0)) } }
    // Closed first: what it opens may be a dialog of its own.
    fun go(row: CommandPalette.Row) { onClose(); row.go() }
    val title = word(W.palette_title)
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = title, state = rememberDialogState(width = fitW(640.dp), height = fitH(620.dp))) {
        DialogFrame(title, onClose = onClose, scroll = false, footer = { FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD) }) {
            FluentField(
                typed, { typed = it },
                Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown || found.isEmpty()) false
                    else when (e.key) {
                        Key.DirectionDown -> { lit = litRow(lit + 1, found.size); true }
                        Key.DirectionUp -> { lit = litRow(lit - 1, found.size); true }
                        Key.Enter, Key.NumPadEnter -> { go(found[litRow(lit, found.size)]); true }
                        else -> false
                    }
                },
                placeholder = word(W.palette_hint), leadingIcon = "ic_search"
            )
            if (found.isEmpty()) Text(word(W.palette_none), Modifier.padding(12.dp), color = c.textMuted, fontSize = 14.sp)
            else ListBox(state = list, modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
                itemsIndexed(found) { i, r ->
                    val on = i == litRow(lit, found.size)
                    Row(
                        Modifier.fillMaxWidth().background(if (on) Look.accentTint else Color.Transparent, Look.ctl).press(selected = on) { go(r) }.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        r.icon?.let { Glyph(it, if (on) Look.accent else c.inkSoft, 16) }
                        Column(Modifier.weight(1f)) {
                            Text(r.label, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            r.sub?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        r.keys?.let { KeyCap(it) }
                    }
                }
            }
        }
    }
}
