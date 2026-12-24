package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AuditAction
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.JOptionPane

/*
 * What every Windows page shares (22 Dec 2026, the audit): one scope a failed save cannot escape, one latch that
 * stops a second click, one way to show a list that is loading or could not be read, one money figure that is never
 * cut, one clipboard, one save dialog, one gated export, and the scroll bars. A page uses these and writes none of its own.
 */

/** The window's own folder and words for the helpers here that are not composables; set once by Main. */
object DeskKit {
    /** Where errors.log is; null in a test, and then nothing is written. */
    @Volatile var home: File? = null
    @Volatile var words: Words? = null

    /** A write failed and the owner has not been told yet: [SaveFailedHost] says it, whichever page he is on by then. */
    internal var saveFailed by mutableStateOf(false)

    /** Its own words where the reason is known (a bill refused after its page was left); null says "not saved". */
    internal var failedWords by mutableStateOf<String?>(null)

    /** [what] said by the window, for a page that is no longer there to say it. */
    fun tellFailed(what: String) { failedWords = what; saveFailed = true }

    /** Written to errors.log and said once ([SaveFailedHost]); a cancelled job is no failure. */
    fun writeFailed(where: String, e: Throwable) {
        if (e is CancellationException) return
        note(where, e)
        saveFailed = true
    }

    /** Written to errors.log only (a read that failed, which its own page says). */
    fun note(where: String, e: Throwable) {
        if (e is CancellationException) return
        home?.let { runCatching { CrashLog.write(it, where, e) } }
    }
}

// ---- Saving ----

/** [base] made safe for writes: one failed write neither ends the app nor stops the scope's later ones. */
internal fun saveScope(base: CoroutineScope, onFailed: (Throwable) -> Unit): CoroutineScope = CoroutineScope(
    base.coroutineContext.minusKey(Job) + SupervisorJob(base.coroutineContext[Job]) +
        CoroutineExceptionHandler { _, e -> if (e !is CancellationException) onFailed(e) }
)

/**
 * The scope for every click that writes the book (contract C1; the 8 Nov M81 fix covered only the window's own): a
 * write that fails (disk full, an antivirus holding the file) goes to errors.log and the owner is told "not saved",
 * where a plain rememberCoroutineScope let it reach the window.
 */
@Composable
fun rememberSaveScope(): CoroutineScope {
    val base = rememberCoroutineScope()
    return remember(base) { saveScope(base) { DeskKit.writeFailed("Save", it) } }
}

/** Says a failed save once; the window draws it above every page (Main). */
@Composable
fun SaveFailedHost() {
    if (DeskKit.saveFailed) TellDialog(word(W.app_name), DeskKit.failedWords ?: word(W.save_failed_not_saved), { DeskKit.saveFailed = false; DeskKit.failedWords = null }, height = 280)
}

/** The one "being saved" latch of a form (contract C1): its Save is `enabled = !saving.busy`. */
class Saving {
    var busy: Boolean by mutableStateOf(false)
}

@Composable
fun rememberSaving(): Saving = remember { Saving() }

/**
 * Runs [block] once: [Saving.busy] is set here, in the click itself, before anything is launched, so the second click
 * of a double click finds it set and does nothing. It is let go when the work is over however it ended, also when the
 * page was left before it began. [onFail] runs first when [block] throws (keep the form open); the failure then goes
 * on to [scope], which for [rememberSaveScope] writes it down and says "not saved".
 */
fun Saving.run(scope: CoroutineScope, onFail: () -> Unit = {}, block: suspend () -> Unit) {
    if (busy) return
    busy = true
    scope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            onFail()
            throw e
        }
    }.invokeOnCompletion { busy = false }
}

/**
 * [write] fills a file beside [target], which then takes its place in one move: a failure leaves the old file whole and
 * no half-written one behind. For what the owner saves where he chose; the app's own settings use [replaceAtomically],
 * which also keeps the version before.
 */
fun writeWhole(target: File, write: (File) -> Unit) {
    val tmp = File.createTempFile("rk-", ".part", target.absoluteFile.parentFile)
    try {
        write(tmp)
        try {
            java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        tmp.delete()
    }
}

/** [write] with the picture just copied in at [path]: a write that fails takes the copy with it, or each new try left another (R6a-31). */
suspend fun <T> withPicture(path: String?, write: suspend () -> T): T = try {
    write()
} catch (e: Throwable) {
    path?.let { runCatching { File(it).delete() } }
    throw e
}

// ---- Reading ----

/** A list or a report being read (contract C5): not read yet, could not be read, or read. Empty is a [Ready] one. */
sealed interface LoadState<out T> {
    data object Reading : LoadState<Nothing>
    data object Failed : LoadState<Nothing>
    data class Ready<out T>(val value: T) : LoadState<T>
}

/** [read] as a [LoadState]: a failure is written to errors.log and becomes [LoadState.Failed], never an empty list. */
suspend fun <T> loadOrFail(where: String, read: suspend () -> T): LoadState<T> = try {
    LoadState.Ready(read())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    DeskKit.note(where, e)
    LoadState.Failed
}

/** [state] drawn: a quiet ring, or that the book could not be read with Try again, or [content]. */
@Composable
fun <T> LoadBox(state: LoadState<T>, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    when (state) {
        is LoadState.Ready -> content(state.value)
        LoadState.Reading -> Row(
            Modifier.fillMaxWidth().padding(24.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Look.accent, strokeWidth = 2.dp)
            Text(word(W.loading_quiet), color = LocalRoshanColors.current.textMuted, fontSize = 13.sp)
        }
        LoadState.Failed -> Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusText(word(W.read_failed), bad = true)
            FluentButton(word(W.try_again), onRetry)
        }
    }
}

// ---- Words and figures ----

/** Which of [widths] (one per size, the largest first) is the first to fit [room]; the last when none does. */
internal fun firstThatFits(widths: List<Int>, room: Int): Int =
    widths.indexOfFirst { it <= room }.let { if (it < 0) widths.lastIndex else it }

/** The size (sp) at which a figure fits [room]: the first of [sizes] that does, else the last one made smaller until it does. */
internal fun wholeSize(sizes: List<Int>, widths: List<Int>, room: Int): Float {
    val at = firstThatFits(widths, room)
    // Two parts in a hundred less than the sum says: letters do not shrink quite evenly.
    return if (widths[at] <= room || room <= 0) sizes[at].toFloat() else (sizes[at] * room * 0.98f / widths[at]).coerceAtLeast(1f)
}

/**
 * A figure with its sign ("− Rs 500") as it is written, whatever the page's direction: in an Urdu window the sign stood
 * after the figure ("500 Rs −", BC-2585). Text that holds a word of a right-to-left language is left as it is.
 */
internal fun figureLtr(text: String): String =
    if (text.any { Character.getDirectionality(it) == Character.DIRECTIONALITY_RIGHT_TO_LEFT || Character.getDirectionality(it) == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC }) text
    else com.innovation313.roshankhata.ui.Format.ltr(text)

/**
 * A money figure on one line, always whole (contract C5; the rule of both platforms, 23 Dec 2026): the largest of [sizes]
 * (sp, the largest first) that fits the room it is given, and where even the smallest does not, smaller still. A figure
 * cut at its end reads as a smaller figure. Its sign stays before it ([figureLtr]).
 */
@Composable
fun MoneyText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    sizes: List<Int> = listOf(22, 18, 16, 14),
    weight: FontWeight = FontWeight.SemiBold,
    align: TextAlign? = null
) {
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    var size by remember(sizes) { mutableFloatStateOf(sizes[0].toFloat()) }
    val said = figureLtr(text)
    Text(
        said,
        modifier.layout { measurable, constraints ->
            // No bound (a sideways scroll, a width being asked for): nothing to fit into, so nothing is decided.
            if (constraints.hasBoundedWidth) {
                val widths = sizes.map { s ->
                    measurer.measure(
                        said, base.merge(TextStyle(fontSize = s.sp, fontWeight = weight)), softWrap = false, maxLines = 1,
                        layoutDirection = layoutDirection, density = this
                    ).size.width
                }
                val fit = wholeSize(sizes, widths, constraints.maxWidth)
                if (fit != size) size = fit
            }
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        },
        color = color, fontSize = size.sp, fontWeight = weight, textAlign = align,
        maxLines = 1, softWrap = false
    )
}

/** What just happened, in words a screen reader says by itself (contract C5): a refusal at once ([bad]), the rest in turn. */
@Composable
fun StatusText(text: String, bad: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.semantics { liveRegion = if (bad) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        color = if (bad) LocalRoshanColors.current.owedToMe else Look.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
    )
}

/** A tick box joined to its words (contract C5): one Tab stop, one click target, read out as one thing. */
@Composable
fun TickRow(on: Boolean, label: String, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = LocalRoshanColors.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Row(
        Modifier.clip(Look.ctl)
            .focusRing(focused && enabled, Look.ctl)
            .toggleable(on, interactionSource = source, indication = ripple(), enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 32.dp).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(on, onCheckedChange = null, enabled = enabled)
        Text(label, color = if (enabled) c.ink else c.textMuted, fontSize = 14.sp)
    }
}

// ---- Scroll bars ----

/** The app's scroll bar: 8 dp, the control edge's grey, so it is seen by night too. */
@Composable
fun deskScrollbarStyle(): ScrollbarStyle = LocalScrollbarStyle.current.copy(
    thickness = 8.dp, shape = RoundedCornerShape(4.dp),
    unhoverColor = Look.edge.copy(alpha = 0.55f), hoverColor = Look.edge
)

/** A scrolling column with its bar on the end side (contract C5). The bar shows only while there is more to see. */
@Composable
fun ScrollBox(
    modifier: Modifier = Modifier,
    state: ScrollState = rememberScrollState(),
    padding: PaddingValues = PaddingValues(0.dp),
    spacing: Int = 0,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(state).padding(padding),
            verticalArrangement = Arrangement.spacedBy(spacing.dp),
            content = content
        )
        // As tall as the content's box, never the reason for its height (a short list in a card stays short).
        Box(Modifier.matchParentSize()) {
            VerticalScrollbar(
                rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 1.dp),
                style = deskScrollbarStyle()
            )
        }
    }
}

/** A lazy list with its bar on the end side (contract C5): [content] is the list's own items. */
@Composable
fun ListBox(
    state: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(0.dp),
    spacing: Int = 0,
    content: LazyListScope.() -> Unit
) {
    Box(modifier) {
        com.innovation313.roshankhata.screens.FigureColumns { LazyColumn(Modifier.fillMaxWidth(), state = state, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(spacing.dp), content = content) }
        Box(Modifier.matchParentSize()) {
            VerticalScrollbar(
                rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 1.dp),
                style = deskScrollbarStyle()
            )
        }
    }
}

// ---- Clipboard, files, exports ----

/**
 * [s] on the clipboard; false when Windows would not give it (contract C5: another program can hold it for a moment, so
 * three short tries). Say "copied" only on true; on false [W.copy_failed_clip].
 */
fun copyText(s: String): Boolean = copyText(s, pauseMs = 60) { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(it), null) }

internal fun copyText(s: String, pauseMs: Long, put: (String) -> Unit): Boolean {
    repeat(3) { i ->
        if (runCatching { put(s) }.isSuccess) return true
        if (i < 2 && pauseMs > 0) runCatching { Thread.sleep(pauseMs) }
    }
    return false
}

/** A file as Explorer's own Copy puts it on the clipboard: a list of one, and nothing else (no path as text to be pasted into a chat by mistake). */
internal class CopiedFile(private val file: File) : java.awt.datatransfer.Transferable {
    override fun getTransferDataFlavors(): Array<java.awt.datatransfer.DataFlavor> = arrayOf(java.awt.datatransfer.DataFlavor.javaFileListFlavor)
    override fun isDataFlavorSupported(flavor: java.awt.datatransfer.DataFlavor?): Boolean = flavor == java.awt.datatransfer.DataFlavor.javaFileListFlavor
    override fun getTransferData(flavor: java.awt.datatransfer.DataFlavor?): Any {
        if (!isDataFlavorSupported(flavor)) throw java.awt.datatransfer.UnsupportedFlavorException(flavor)
        return listOf(file)
    }
}

/** [file] itself on the clipboard, for Ctrl+V in a chat, a mail or a folder; false as [copyText], or when it is not there. Off the window's thread. */
fun copyFile(file: File): Boolean = file.isFile && copyText(file.absolutePath, pauseMs = 60) { Toolkit.getDefaultToolkit().systemClipboard.setContents(CopiedFile(file.absoluteFile), null) }

/** [name] with the ending [ext] ("csv" or ".csv") once, whatever case it was typed in. */
internal fun withEnding(name: String, ext: String): String {
    val end = "." + ext.removePrefix(".")
    return if (name.endsWith(end, ignoreCase = true)) name else name + end
}

/**
 * Windows' save dialog (contract C5): [title], starting in the user's [folder] with [name]. The ending [ext] is added
 * when it was not typed; Windows asked only about the name as typed, so a file that then exists is asked about here
 * ("dues" would have written over "dues.csv" in silence). "No" goes back to the dialog. Null: cancelled.
 */
fun saveAs(title: String, name: String, ext: String, folder: String = "Documents"): File? {
    var start = withEnding(name, ext)
    var dir: String? = null
    while (true) {
        val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE)
        if (dir == null) startIn(dialog, folder) else dialog.directory = dir
        dialog.file = start
        dialog.isVisible = true
        val typed = dialog.file ?: return null
        val file = File(dialog.directory, withEnding(typed, ext))
        if (file.name == typed || !file.exists() || replaceAllowed(title, file.name)) return file
        dir = dialog.directory
        start = file.name
    }
}

private fun replaceAllowed(title: String, name: String): Boolean {
    val words = DeskKit.words
    val ask = words?.text(W.file_replace_ask, name) ?: "$name already exists. Replace it?"
    val answers = arrayOf(words?.text(W.ok) ?: "OK", words?.text(W.cancel) ?: "Cancel")
    return JOptionPane.showOptionDialog(
        null, ask, title, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, null, answers, answers[1]
    ) == 0
}

/**
 * A sheet that leaves the book (contract C5): the export right first (a manager's PIN when the signed-in user has not
 * got it), then a line in Who did what naming [name], then [show]. Refused: nothing is written and nothing is shown.
 */
suspend fun exportSheet(dao: KhataDao, name: String, show: suspend () -> Unit) {
    if (!Gates.await(Access.Permission.EXPORT)) return
    withContext(Dispatchers.IO) {
        try {
            dao.log(AuditAction.EXPORT, Access.userName, detail = name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DeskKit.note("Export audit row", e)
        }
    }
    show()
}
