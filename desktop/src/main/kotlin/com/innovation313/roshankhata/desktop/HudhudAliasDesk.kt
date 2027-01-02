package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.Alias
import com.innovation313.roshankhata.data.AliasBook
import com.innovation313.roshankhata.data.AliasKind
import com.innovation313.roshankhata.data.AliasStore
import com.innovation313.roshankhata.data.FileAliasStorage
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudAliasWords
import com.innovation313.roshankhata.data.MeaningModel
import com.innovation313.roshankhata.data.MeantModel
import com.innovation313.roshankhata.data.MeantStore
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The shop's own words on the computer (plan section 15.5, wired 14 Dec 2026): where each business keeps its list, the question
 * under an answer (the offer after a which-man tap, M1-04's "is 'X' still NAME?"), and the list itself (see, delete one, delete
 * all). The rules are the shared ones ([AliasBook], [AliasStore], [HudhudAliasRead]); only the panel's look is the computer's.
 *
 * Every read and write of the list is off the window's thread (Dispatchers.IO), and the golden set a yes reads (seconds, the full
 * set here) runs on Dispatchers.Default. Teaching or changing a word is the owner's alone (SETTINGS, owner-only), as the phone's
 * notebook is.
 */
object DeskAliases {
    /** One lock for every store of this computer: the panel and the list never interleave a change (the phone's AliasPrefs rule). */
    private val lock = Any()

    /** Business [id]'s list, in its own file ([Businesses.aliasFile]). Makes nothing on the disk until a word is kept. */
    fun store(businesses: Businesses, id: Long): AliasStore = AliasStore(FileAliasStorage(businesses.aliasFile(id)), lock)

    /** Whether the shop's words may be taught, confirmed or deleted now: the owner (the computer holds no helper's copy). */
    fun mayTeach(): Boolean = !Access.locked && Access.can(Access.Permission.SETTINGS)
}

/**
 * The understanding model on the computer (2 Jan 2027, [MeantRead]): the phone's own file as a resource (/hudhud/meaning.bin), loaded when the
 * panel first opens; without it the rules answer alone. What the owner's clicks teach is kept in the open business's own file, as its words are.
 */
object DeskMeant {
    private val lock = Any()

    fun store(businesses: Businesses, id: Long): MeantStore = MeantStore(FileAliasStorage(businesses.meantFile(id)), lock)

    /** Never on the window's thread: the file is some 40 MB. */
    fun prepare() = MeantModel.prepare(timed = false) { DeskMeant::class.java.getResourceAsStream("/hudhud/meaning.bin")?.let { MeaningModel.load(it) } }
}

/**
 * The question under an answer: [text] with No and Yes; after the yes, [reply] alone (kept, or why not). [busy] while the yes is
 * being checked (the golden set).
 */
@Composable
internal fun AliasAskRow(text: String, reply: String?, busy: Boolean, onYes: () -> Unit, onNo: () -> Unit) {
    val c = LocalRoshanColors.current
    Column(Modifier.fillMaxWidth().card().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(reply ?: text, color = c.ink, fontSize = 14.sp)
        if (reply == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                FluentButton(word(W.hudhud_alias_no), onNo, kind = ButtonKind.STANDARD, enabled = !busy)
                FluentButton(word(W.hudhud_alias_yes), onYes, kind = ButtonKind.ACCENT, enabled = !busy)
            }
        }
    }
}

/**
 * The list of the shop's words, under the panel (P155-4), shown on the owner's click: each word with the row it stands for and,
 * when it is due, M1-04's question with its Yes; Delete on each and Delete all, each asked first. [names], [goods], [staff]: the
 * open book, which says whether a word's row is still itself.
 */
@Composable
internal fun AliasListSection(store: AliasStore, words: Words, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>) {
    val c = LocalRoshanColors.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<Pair<Alias, AliasBook.State>>>(emptyList()) }
    var asking by remember { mutableStateOf<Alias?>(null) }
    var clearing by remember { mutableStateOf(false) }
    // The list has been read since it was opened (22 Dec 2026, W4-24: it said "empty" while the file was still being read).
    var loaded by remember { mutableStateOf(false) }
    // What the last change came to, and whether it was made: a failure is never written in the green of done (W4-26).
    var told by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(open, version, names, goods) {
        if (!open) return@LaunchedEffect
        rows = withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            store.all().map { it to AliasBook.stateOf(it, now, names, goods) }
        }
        loaded = true
    }

    fun nameNow(a: Alias): String? = (if (a.kind == AliasKind.PARTY) names else goods).firstOrNull { it.id == a.targetId }?.name

    /**
     * A change to the list, off the window's thread: [work] makes it and returns the line to show and whether it was made; the list is read again after
     * it. Nothing when the owner is not signed in (the session may have ended while the list stood open).
     */
    fun change(work: () -> Pair<String, Boolean>) {
        if (busy || !DeskAliases.mayTeach()) return
        busy = true
        scope.launch {
            told = withContext(Dispatchers.IO) { work() }
            busy = false
            version++
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FluentButton(word(W.alias_list_title), { open = !open; told = null }, kind = ButtonKind.SUBTLE)
    }
    if (open) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(word(W.alias_list_note), color = c.textMuted, fontSize = 12.sp)
        // Digits 0-9 in every language (the app's rule): Int.toString, never a localised format.
        if (loaded) Text(word(W.alias_list_count, rows.size.toString(), AliasBook.MAX_ALIASES.toString()), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        told?.let { (line, done) -> Text(line, color = if (done) c.brandGreenText else Look.warn, fontSize = 12.sp) }
        if (loaded && rows.isEmpty()) Text(word(W.alias_list_empty), color = c.textMuted, fontSize = 13.sp)
        rows.forEach { (a, state) ->
            val now = nameNow(a)
            val line = when (state) {
                AliasBook.State.ACTIVE -> now ?: a.targetName
                AliasBook.State.GONE -> words.text(W.alias_state_gone)
                else -> HudhudAliasWords.reconfirm(words, a, now ?: a.targetName, Format::isolate)
            }
            Row(Modifier.fillMaxWidth().card().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(a.shown, color = c.brandGreenText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(line, color = c.ink, fontSize = 13.sp)
                }
                if (state != AliasBook.State.ACTIVE && state != AliasBook.State.GONE) {
                    FluentButton(word(W.hudhud_alias_yes), {
                        change {
                            val r = store.reconfirm(a.id, System.currentTimeMillis(), names, goods, staff)
                            HudhudAliasWords.result(words, a.shown, now ?: a.targetName, r, Format::isolate) to (r is AliasBook.Result.Reconfirmed)
                        }
                    }, kind = ButtonKind.STANDARD, enabled = !busy)
                }
                FluentButton(word(W.delete), { asking = a }, kind = ButtonKind.SUBTLE, enabled = !busy)
            }
        }
        if (rows.isNotEmpty()) FluentButton(word(W.alias_clear_all), { clearing = true }, kind = ButtonKind.SUBTLE, enabled = !busy)
    }

    asking?.let { a ->
        AskDialog(
            title = word(W.alias_delete_title),
            text = Format.isolate(a.shown) + " = " + Format.isolate(nameNow(a) ?: a.targetName),
            confirm = word(W.delete),
            onConfirm = { asking = null; change { store.delete(a.id).let { words.text(if (it) W.alias_deleted else W.alias_delete_failed) to it } } },
            onDismiss = { asking = null },
            danger = true
        )
    }
    if (clearing) {
        AskDialog(
            title = word(W.alias_clear_title),
            text = word(W.alias_clear_body),
            confirm = word(W.delete),
            onConfirm = { clearing = false; change { store.clearAll().let { words.text(if (it) W.alias_cleared else W.alias_delete_failed) to it } } },
            onDismiss = { clearing = false },
            danger = true
        )
    }
}
