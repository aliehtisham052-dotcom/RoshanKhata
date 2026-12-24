package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.desktop.gfx.PdfDocument
import com.innovation313.roshankhata.desktop.invoice.DocumentPrint
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.awt.print.Printable
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * The pages of anything the app prints, whatever drew them (1.8.4): a Printable
 * laid out on A4 (statements, reports, tables, the card sheet) or one of the
 * phone's invoice designs, whose pages keep their own size (the thermal roll is
 * narrow). Sizes are in points; a page is drawn at any scale for the preview,
 * the PDF and the tests alike, so all three show the same sheet.
 */
class Sheets private constructor(
    val count: Int,
    private val sizeOf: (Int) -> Pair<Float, Float>,
    private val drawOn: (Int, Graphics2D) -> Unit,
    private val linksOn: (Int) -> List<com.innovation313.roshankhata.desktop.gfx.RectF> = { emptyList() }
) {
    /** The links to write over page [i] (the DOWNLOAD pill), in points from the top left. */
    fun links(i: Int): List<com.innovation313.roshankhata.desktop.gfx.RectF> = linksOn(i)

    fun width(i: Int): Float = sizeOf(i).first
    fun height(i: Int): Float = sizeOf(i).second

    /** Page [i] on white, [scale] pixels per point. No alpha: a JPEG in the PDF has none. */
    fun picture(i: Int, scale: Float): BufferedImage {
        val img = BufferedImage(maxOf(1, (width(i) * scale).toInt()), maxOf(1, (height(i) * scale).toInt()), BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        try {
            g.color = Color.WHITE
            g.fillRect(0, 0, img.width, img.height)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.scale(scale.toDouble(), scale.toDouble())
            drawOn(i, g)
        } finally {
            g.dispose()
        }
        return img
    }

    companion object {
        /** Never more pages than this from one Printable: a sheet that never says "no such page" stops here. */
        private const val MOST = 2000

        fun of(p: Printable): Sheets = if (p is DocumentPrint) of(p.doc) else {
            val format = StatementPrint.a4()
            // Statements know their own page count (21 Oct 2026); only other sheets are counted by drawing.
            val known = when (p) { is StatementPrint -> p.pageCount(); is AllStatements -> p.pageCount(); else -> null }
            // Others are counted by drawing each page once on a scrap: a Printable only says it has no
            // more pages by being asked for one (Java's own printing finds the end the same way).
            val n = known ?: run {
                val scrap = BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB)
                var c = 0
                while (c < MOST) {
                    val g = scrap.createGraphics()
                    val r = try { p.print(g, format, c) } finally { g.dispose() }
                    if (r != Printable.PAGE_EXISTS) break
                    c++
                }
                c
            }
            Sheets(n, { format.width.toFloat() to format.height.toFloat() }, drawOn = { i, g -> p.print(g, format, i) })
        }

        fun of(doc: PdfDocument): Sheets = Sheets(
            doc.finished.size,
            { i -> doc.finished[i].info.pageWidth.toFloat() to doc.finished[i].info.pageHeight.toFloat() },
            { i, g -> doc.finished[i].canvas.replay(g) },
            { i -> doc.finished[i].canvas.links.toList() }
        )
    }
}

/**
 * Sheets kept as PDF files in Documents\Roshan Khata. Each page goes in as a
 * picture at about 250 dpi ([SCALE] pixels a point), so the file looks exactly as
 * the screen and the printer show it, Urdu and the designs' artwork included;
 * the price is that its words cannot be selected (the owner's choice, 20 Oct).
 */
object PdfFiles {
    /** 3.5 pixels a point, about 250 dots an inch on paper: crisp text and cards (it was 2.5, 180 dpi). */
    const val SCALE = 3.5f

    /** Documents\Roshan Khata, made if missing; the home folder when Documents is not there. */
    fun folder(): File {
        val home = File(System.getProperty("user.home"))
        // With OneDrive's folder backup on, Windows' real Documents is OneDrive\Documents and user.home\Documents is a stale
        // empty folder (8 Nov 2026 review, L136).
        val oneDrive = listOf("OneDrive", "OneDriveConsumer", "OneDriveCommercial").mapNotNull { System.getenv(it) }
            .map { File(it, "Documents") }.firstOrNull { it.isDirectory }
        val docs = oneDrive ?: File(home, "Documents").takeIf { it.isDirectory } ?: home
        return File(docs, "Roshan Khata").apply { mkdirs() }
    }

    /** "INV-000001_2026-10-20.pdf"; a second one that day "…(2).pdf", never over the first. */
    fun next(title: String, dir: File = folder(), now: Date = Date()): File {
        val clean = title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim()
            .ifEmpty { "Roshan Khata" }.take(80)
        val base = clean + "_" + SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(now)
        var file = File(dir, "$base.pdf")
        var k = 2
        while (file.exists()) file = File(dir, "$base ($k).pdf").also { k++ }
        return file
    }

    /** Every page as a picture on a page of its own size; written whole or not at all. */
    fun write(sheets: Sheets, file: File, scale: Float = SCALE) = writeWhole(file) { part ->
        // Pages kept in a temporary file, not in memory (21 Oct 2026): every customer's statement as one
        // PDF ran out of memory on a 4 GB laptop.
        PDDocument(org.apache.pdfbox.io.IOUtils.createTempFileOnlyStreamCache()).use { pdf ->
            for (i in 0 until sheets.count) {
                val w = sheets.width(i)
                val h = sheets.height(i)
                val page = PDPage(PDRectangle(w, h))
                pdf.addPage(page)
                // The DOWNLOAD pill's place was noted when the page was drawn: a link is written over it (8 Nov 2026, L162:
                // the page is a picture, so the button was not tappable in the shop's WhatsApp PDF).
                val pills = sheets.links(i)
                val picture = sheets.picture(i, scale)
                val image = JPEGFactory.createFromImage(pdf, picture, 0.92f)
                PDPageContentStream(pdf, page).use { it.drawImage(image, 0f, 0f, w, h) }
                val annots = mutableListOf<org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation>()
                for (r in pills) {
                    val link = org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink()
                    link.rectangle = PDRectangle(r.left, h - r.bottom, r.width(), r.height())
                    link.action = org.apache.pdfbox.pdmodel.interactive.action.PDActionURI().also { it.uri = com.innovation313.roshankhata.desktop.invoice.PdfBranding.STORE_URL }
                    link.borderStyle = org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary().also { it.width = 0f }
                    annots.add(link)
                }
                if (annots.isNotEmpty()) page.annotations = annots
            }
            pdf.save(part)
        }
    }
}

/**
 * Windows' Explorer at [file] with the file chosen, so it can be dragged into a chat or a mail (25 Oct
 * 2026: an invoice for WhatsApp); its folder alone where that cannot run. Two arguments on purpose:
 * Windows' own form is `explorer /select, "C:\path with spaces\file.pdf"`, and Java quotes only the path,
 * for its spaces — one argument "/select,C:\…" would be quoted whole, a form Explorer does not take.
 */
fun showInFolder(file: File) {
    Thread({
        val windows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
        val chosen = windows && runCatching { ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start() }.isSuccess
        if (!chosen) runCatching { java.awt.Desktop.getDesktop().open(file.parentFile) }
    }, "show-in-folder").start()
}

/** What the preview window shows: the sheet and its name. Set by [StatementPrint.show]. */
object Preview {
    /** [seal]: the words on the Roshan Khata seal this sheet was just drawn with, to play it landing. */
    class Request(val printable: Printable, val title: String, val seal: com.innovation313.roshankhata.data.SealMark.Mark? = null)

    var request by mutableStateOf<Request?>(null)
        private set

    fun open(printable: Printable, title: String) {
        // Only a document drawn with the seal (an invoice and its kin, made just now for this preview) plays it; any
        // other sheet forgets what the invoice pages on screen last drew, so it never lands on the wrong paper.
        val seal = if (printable is DocumentPrint) com.innovation313.roshankhata.data.SealMark.take(maxAgeMs = 5_000L)
        else { com.innovation313.roshankhata.data.SealMark.clear(); null }
        request = Request(printable, title, seal)
    }
    fun close() { request = null }

    /** One drawing thread: a Printable is drawn by one caller at a time, as a printer would. */
    val drawing = Executors.newSingleThreadExecutor { r -> Thread(r, "sheet-drawing").apply { isDaemon = true } }.asCoroutineDispatcher()
}

/** [printable]'s pages, or [LoadState.Failed] when it cannot be drawn: never an endless ring or the window's error box. */
internal suspend fun sheetsOf(printable: Printable): LoadState<Sheets> =
    loadOrFail("Preview") { withContext(Preview.drawing) { Sheets.of(printable) } }

/** What the preview last did: its words, whether they are bad news, and the file a click on them opens. */
internal class PreviewNote {
    var text by mutableStateOf<String?>(null)
        private set
    var bad by mutableStateOf(false)
        private set
    var file by mutableStateOf<File?>(null)
        private set

    /** A new try forgets the last one whole (22 Dec 2026, the audit: a failed second save was green and opened the first file). */
    fun clear() { text = null; bad = false; file = null }
    fun saved(kept: File, words: String) { file = kept; text = words; bad = false }
    fun failed(words: String) { file = null; text = words; bad = true }
}

/** The preview's keys (Ctrl with +, -, 0, P, S): what they do is set by what is on screen. */
private class PreviewKeys {
    var zoomIn: () -> Unit = {}
    var zoomOut: () -> Unit = {}
    var fit: () -> Unit = {}
    var print: () -> Unit = {}
    var save: () -> Unit = {}

    fun take(e: androidx.compose.ui.input.key.KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown || !e.isCtrlPressed) return false
        when (e.key) {
            Key.Equals, Key.Plus, Key.NumPadAdd -> zoomIn()
            Key.Minus, Key.NumPadSubtract -> zoomOut()
            Key.Zero, Key.NumPad0 -> fit()
            Key.P -> print()
            Key.S -> save()
            else -> return false
        }
        return true
    }
}

/** The preview window, whenever a sheet was asked for. Placed once, in the book's window. */
@Composable
fun PreviewHost(images: com.innovation313.roshankhata.desktop.invoice.ProfileImages? = null) {
    val req = Preview.request ?: return
    androidx.compose.runtime.key(req) {
        val keys = remember { PreviewKeys() }
        val esc = escCloses { Preview.close() }
        AppDialog(
            onCloseRequest = { Preview.close() },
            onPreviewKeyEvent = { e -> keys.take(e) || esc(e) },
            title = req.title,
            state = rememberDialogState(width = fitW(860.dp), height = fitH(900.dp))
        ) {
            PreviewContent(req, keys, images)
        }
    }
}

/** "Could not save the PDF: ..." without the system's own English after it (R7a-33). */
internal fun pdfNotSaved(said: String): String = said.trim().trimEnd(':', '\uFF1A', ' ') + "."

@Composable
private fun PreviewContent(req: Preview.Request, keys: PreviewKeys, images: com.innovation313.roshankhata.desktop.invoice.ProfileImages? = null) {
    val c = LocalRoshanColors.current
    val scope = rememberCoroutineScope()
    var load by remember { mutableStateOf<LoadState<Sheets>>(LoadState.Reading) }
    val sheets = (load as? LoadState.Ready)?.value
    var zoom by remember { mutableFloatStateOf(1f) }
    var busy by remember { mutableStateOf(false) }
    val note = remember { PreviewNote() }
    val printFailed = word(W.print_failed)
    /** The pages' room, in dp: what the Fit choice fills. */
    var room by remember { mutableFloatStateOf(0f) }
    val failedWord = pdfNotSaved(word(W.pc_pdf_failed, ""))
    val copiedWord = word(W.pdf_file_copied)
    val copyFailedWord = word(W.copy_failed_clip)
    val savedWord = word(W.report_saved_to, "%s")
    var stamp by remember { mutableStateOf<com.innovation313.roshankhata.data.SealMark.Mark?>(null) }
    val densityNow = LocalDensity.current.density
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(req) {
        load = sheetsOf(req.printable)
        val made = (load as? LoadState.Ready)?.value ?: return@LaunchedEffect
        // The seal is pressed onto the last page where it is printed (11 Nov 2026): that page is brought up with the
        // seal in the middle of the window, and the stamp lands on it once the page's picture is there.
        val seal = req.seal?.takeIf { it.placed && made.count > 0 } ?: return@LaunchedEffect
        val last = made.count - 1
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
        val viewport = listState.layoutInfo.viewportSize.height
        val sealAt = made.height(last) * seal.y * zoom * densityNow
        listState.scrollToItem(last, (sealAt - viewport / 2f).toInt().coerceAtLeast(0))
        stamp = seal
    }

    fun openFile(f: File) {
        // The PDF in Windows' own viewer (Edge, Acrobat...), to send on or read in full.
        Thread({ runCatching { java.awt.Desktop.getDesktop().open(f) } }, "pdf-open").start()
    }

    fun zoomBy(step: Float) { zoom = (zoom + step).coerceIn(0.5f, 2.5f) }
    // The widest page as wide as the window lets it be.
    fun fit() {
        val widest = sheets?.let { s -> (0 until s.count).maxOfOrNull { s.width(it) } } ?: return
        if (room > 48f) zoom = ((room - 48f) / widest).coerceIn(0.5f, 2.5f)
    }
    fun print() {
        if (sheets == null) return
        note.clear()
        runCatching { StatementPrint.printDialog(req.printable, req.title) { note.failed(printFailed) } }
            .onFailure { DeskKit.note("Print", it); note.failed(printFailed) }
    }
    fun save() {
        val s = sheets ?: return
        if (busy) return
        busy = true
        note.clear()
        scope.launch {
            val file = withContext(Dispatchers.IO) { PdfFiles.next(req.title) }
            val result = runCatching { withContext(Preview.drawing) { PdfFiles.write(s, file) } }
            busy = false
            result.onSuccess {
                note.saved(file, savedWord.replace("%s", file.absolutePath))
                openFile(file)
            }.onFailure {
                // The system's own English stood in the middle of an Urdu sentence (R7a-33): it goes to the log.
                DeskKit.note("Save PDF", it)
                note.failed(failedWord)
            }
        }
    }
    androidx.compose.runtime.SideEffect {
        keys.zoomIn = { zoomBy(0.25f) }; keys.zoomOut = { zoomBy(-0.25f) }; keys.fit = { fit() }
        keys.print = { print() }; keys.save = { save() }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        // One line while it fits; at large text the title goes above and the buttons wrap, Save PDF always there (D02).
        ButtonBand(
            Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 16.dp, vertical = 10.dp), gap = 10.dp,
            start = { Text(req.title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        ) {
            SignButton("−", word(W.zoom_out)) { zoomBy(-0.25f) }
            Text("${(zoom * 100).toInt()}%", color = c.inkSoft, fontSize = 13.sp)
            SignButton("+", word(W.zoom_in)) { zoomBy(0.25f) }
            FluentButton(word(W.zoom_fit), { fit() }, kind = ButtonKind.SUBTLE, enabled = sheets != null)
            // Only once the pages are there: a sheet still being laid out was sent to the printer half made.
            FluentButton(word(W.print_short), { print() }, enabled = sheets != null)
            FluentButton(word(W.pc_pdf_open_folder), { Thread({ runCatching { java.awt.Desktop.getDesktop().open(PdfFiles.folder()) } }, "pdf-folder").start() })
            FluentButton(word(W.pc_pdf_save), { save() }, kind = ButtonKind.ACCENT, enabled = sheets != null && !busy)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        note.text?.let { said ->
            val file = note.file
            Row(
                Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.weight(1f).then(if (file != null) Modifier.press { openFile(file) } else Modifier)) { StatusText(said, bad = note.bad) }
                // The saved PDF for a chat or a mail: Ctrl+V there (22 Dec 2026).
                if (file != null) FluentButton(word(W.pdf_copy_file), {
                    scope.launch { if (withContext(Dispatchers.IO) { copyFile(file) }) note.saved(file, copiedWord) else note.failed(copyFailedWord) }
                }, kind = ButtonKind.SUBTLE)
            }
        }
        HorizontalDivider(color = Look.line)
        val s = sheets
        if (load is LoadState.Failed) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { StatusText(word(W.sheet_failed), bad = true) }
        } else if (s == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(10.dp))
                    Text(word(W.pc_pdf_making), color = c.textMuted, fontSize = 13.sp)
                }
            }
        } else {
            val density = LocalDensity.current.density
            // Wider than the window when zoomed in, the pages scroll sideways too (Marhala 4, part 8 — the audit:
            // past about 140% the page was cut at the window's edge with no way to see the rest).
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val across0 = maxWidth.value
            androidx.compose.runtime.SideEffect { room = across0 }
            val widest = ((0 until s.count).maxOfOrNull { s.width(it) } ?: 595f) * zoom
            val across = maxOf(maxWidth, (widest + 32f).dp)
            Box(Modifier.fillMaxSize().horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            LazyColumn(
                Modifier.width(across).fillMaxHeight(),
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp)
            ) {
                items(s.count) { i ->
                    val w = s.width(i) * zoom
                    val h = s.height(i) * zoom
                    var page by remember(i, zoom) { mutableStateOf<LoadState<ImageBitmap>>(LoadState.Reading) }
                    LaunchedEffect(i, zoom) {
                        // Drawn as sharp as the screen shows it, one page at a time, only when scrolled to. A page that
                        // cannot be drawn (no memory for a high zoom) says so in its place; Close goes on working.
                        page = loadOrFail("Preview page") { withContext(Preview.drawing) { s.picture(i, zoom * density).toComposeImageBitmap() } }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(w.dp, h.dp).background(androidx.compose.ui.graphics.Color.White)
                                .border(1.dp, Look.line),
                            contentAlignment = Alignment.Center
                        ) {
                            val p = (page as? LoadState.Ready)?.value
                            if (page is LoadState.Failed) StatusText(word(W.sheet_failed), bad = true)
                            else if (p == null) CircularProgressIndicator(Modifier.size(28.dp))
                            else Image(p, contentDescription = null, modifier = Modifier.size(w.dp, h.dp))
                            val m = stamp
                            if (p != null && m != null && i == s.count - 1) {
                                val own = remember(m) {
                                    if (!m.own) null
                                    else images?.file(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.STAMP)?.takeIf { it.isFile }
                                        ?.let { f -> runCatching { javax.imageio.ImageIO.read(f)?.toComposeImageBitmap() }.getOrNull() }
                                }
                                StampMoment(m, own, w.dp, h.dp) { stamp = null }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(word(W.pdf_stmt_page, i + 1, s.count), color = c.textMuted, fontSize = 12.sp)
                    }
                }
            }
            }
            }
        }
    }
    }
}

/** A square button that shows a sign ("+"), named for a screen reader and in its hover tip by [tip]. */
@Composable
private fun SignButton(sign: String, tip: String, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    HoverTip(tip) {
        Box(
            Modifier.size(32.dp).background(Look.control, Look.ctl).border(1.dp, Look.edge, Look.ctl).press(Look.ctl, name = tip, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Text(sign, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
    }
}
