package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.EscPos
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.LineBreakMeasurer
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.image.BufferedImage
import java.text.AttributedString
import javax.print.DocFlavor
import javax.print.PrintServiceLookup
import javax.print.SimpleDoc

/**
 * A receipt on the shop's thermal printer (Phase 9e), the phone's way: the
 * receipt is drawn as a picture 58 mm wide and sent as ESC/POS raster bytes
 * (the shared EscPos, unit-tested), so Urdu, Arabic, Hindi and Bengali come
 * out as they read on screen — the printer's own font is never asked to
 * shape a script it does not know.
 *
 * On Windows the printer is the one installed with its driver (USB or
 * Bluetooth "POS-58", "XP-58" and the like); the bytes go through the
 * spooler unchanged (raw), which is what these printers expect.
 */
object ThermalReceipt {

    /** One line of the receipt: text, how big, bold, and whether it is the figure (centred, large). */
    class Line(
        val text: String, val size: Float = 22f, val bold: Boolean = false, val centre: Boolean = false,
        /** A figure at the far side of the roll, the text at the reading side (a receipt's sums). */
        val amount: String? = null,
        /** Two thin lines across the roll above it (the total). */
        val doubleRule: Boolean = false
    )

    /**
     * A receipt on its way to the printer (21 Oct 2026): its lines, and
     * whether the cash drawer opens with it — a counter sale paid at least
     * partly in cash, when the drawer setting is on.
     */
    /**
     * One receipt to print. [direct]: a counter ticket goes straight to the
     * printer used last when Windows still has it (23 Oct 2026, the review: the
     * busiest button asked which printer every time, while the drawer opened on
     * the remembered one without asking); the counter's settings change it.
     */
    class Job(val lines: List<Line>, val cash: Boolean = false, val direct: Boolean = false) {
        private val drawer = java.util.concurrent.atomic.AtomicBoolean(cash)

        /**
         * Whether the drawer is still to be opened for this receipt: once, by whichever way takes it first, and never without
         * cash. A box dismissed twice before it was off the screen (Esc and a click) opened it twice (24 Dec 2026, BC-3314).
         */
        fun takeDrawer(): Boolean = drawer.getAndSet(false)
    }

    /**
     * This computer's receipt printer (21 Oct 2026, kept in app.properties —
     * the printer belongs to the computer, not to the book): an 80 mm roll
     * instead of 58 mm, the shop's logo at the top, and the cash drawer wired
     * to the printer opened on a cash sale.
     */
    data class Settings(
        val wide: Boolean = false, val logo: Boolean = false, val drawer: Boolean = false,
        /** The drawer wired to the socket's other line (pin 5 in place of 2): drawers and printers of two makers differ (22 Dec 2026). */
        val otherPin: Boolean = false,
        /** A longer push (200 ms in place of 50) for a stiff or weak drawer. */
        val longPulse: Boolean = false,
        /** A sound for a scanned code ([Beeper]). */
        val beep: Boolean = true
    ) {
        val width: Int get() = if (wide) EscPos.WIDTH_80MM else EscPos.WIDTH_58MM
    }

    private const val MARGIN = 8

    /** The height a total's double rule takes above it. */
    private const val RULE_ROOM = 14

    /** The logo's box at the top of the roll: at most this tall, and 60% of the roll across. */
    private const val LOGO_HEIGHT = 120

    /**
     * The receipt as black on white, [width] dots across (58 mm by default),
     * as tall as it needs; the shop's [logo], when given, centred at the top
     * and dithered ([EscPos.dither]) so a coloured logo prints as dots.
     */
    fun image(lines: List<Line>, rtl: Boolean, width: Int = EscPos.WIDTH_58MM, logo: BufferedImage? = null): BufferedImage {
        val frc = FontRenderContext(null, true, true)
        val wrap = width - 2 * MARGIN
        // Lay out first (wrapping long names and notes), then draw on a canvas of the right height.
        val figures: Map<Line, TextLayout> = lines.mapNotNull { line ->
            line.amount?.takeIf { it.isNotEmpty() }?.let { a ->
                val font = Font(PrintFonts.family, if (line.bold) Font.BOLD else Font.PLAIN, 1).deriveFont(line.size)
                line to TextLayout(PrintFonts.attributed(com.innovation313.roshankhata.data.Digits.forPrint(a), font, rtl).iterator, frc)
            }
        }.toMap()
        // Read right to left the sums end under each other's last digit too (BC-2884): the widest keeps the roll's edge.
        val widest = figures.values.maxOfOrNull { it.advance } ?: 0f
        val laid = lines.flatMap { line ->
            if (line.text.isEmpty()) return@flatMap listOf<Pair<TextLayout?, Line>>(null to line)
            val font = Font(PrintFonts.family, if (line.bold) Font.BOLD else Font.PLAIN, 1).deriveFont(line.size)
            // A face per run (R56): a name in another script than the app's prints, not as boxes.
            val text = PrintFonts.attributed(com.innovation313.roshankhata.data.Digits.forPrint(line.text), font, rtl)
            val measurer = LineBreakMeasurer(text.iterator, frc)
            // Beside a figure the words wrap in the room it leaves, a third of the roll at least.
            val room = (figures[line]?.let { maxOf(wrap - (if (rtl) widest else it.advance) - 12f, wrap / 3f) } ?: wrap.toFloat())
            buildList<Pair<TextLayout?, Line>> { while (measurer.position < line.text.length) add(measurer.nextLayout(room) to line) }
        }
        // The figure stands on its line's last row; a rule above stands over the first.
        val lastRow = laid.withIndex().associate { (i, row) -> row.second to i }
        val firstRow = laid.withIndex().reversed().associate { (i, row) -> row.second to i }
        val mark = logo?.let { printable(it, (width * 0.6).toInt(), LOGO_HEIGHT) }
        val top = mark?.let { it.height + 10 } ?: 0
        val height = MARGIN * 2 + top + laid.sumOf { (layout, line) -> lineHeight(layout, line) } + laid.map { it.second }.distinct().count { it.doubleRule } * RULE_ROOM + 8
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF)
        g.color = Color.WHITE
        g.fillRect(0, 0, width, height)
        mark?.let { g.drawImage(it, (width - it.width) / 2, MARGIN, null) }
        g.color = Color.BLACK
        var y = (MARGIN + top).toFloat()
        laid.forEachIndexed { row, (layout, line) ->
            if (layout == null) {
                // An empty line is a rule across the roll.
                g.fillRect(MARGIN, (y + 6).toInt(), wrap, 2)
            } else {
                if (line.doubleRule && firstRow[line] == row) {
                    g.fillRect(MARGIN, (y + 4).toInt(), wrap, 2)
                    g.fillRect(MARGIN, (y + 8).toInt(), wrap, 2)
                    y += RULE_ROOM
                }
                y += layout.ascent
                val w = layout.advance
                val x = when {
                    line.centre -> (width - w) / 2f
                    rtl -> width - MARGIN - w
                    else -> MARGIN.toFloat()
                }
                layout.draw(g, x, y)
                if (lastRow[line] == row) figures[line]?.let { f -> f.draw(g, if (rtl) MARGIN + widest - f.advance else width - MARGIN - f.advance, y) }
                y += layout.descent + layout.leading
                return@forEachIndexed
            }
            y += lineHeight(null, line)
        }
        g.dispose()
        return img
    }

    private fun lineHeight(layout: TextLayout?, line: Line): Int =
        if (layout == null) 14 else kotlin.math.ceil(layout.ascent + layout.descent + layout.leading).toInt()

    /** The logo scaled into [maxW] x [maxH] (never enlarged), on paper, then dithered to dots. */
    fun printable(logo: BufferedImage, maxW: Int, maxH: Int): BufferedImage {
        val scale = minOf(1.0, maxW.toDouble() / logo.width, maxH.toDouble() / logo.height)
        val w = (logo.width * scale).toInt().coerceAtLeast(1)
        val h = (logo.height * scale).toInt().coerceAtLeast(1)
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.drawImage(logo, 0, 0, w, h, null)
        g.dispose()
        val px = IntArray(w * h)
        out.getRGB(0, 0, w, h, px, 0, w)
        out.setRGB(0, 0, w, h, EscPos.dither(px, w, h), 0, w)
        return out
    }

    /**
     * The printer's bytes: the picture at the roll's width ([settings]), the
     * logo on top when it is on and the shop has one, and the drawer's pulse
     * first when [cash] and the drawer setting is on.
     */
    fun bytes(lines: List<Line>, rtl: Boolean, settings: Settings = Settings(), logo: BufferedImage? = null, cash: Boolean = false): ByteArray {
        val img = image(lines, rtl, settings.width, logo.takeIf { settings.logo })
        val px = IntArray(img.width * img.height)
        img.getRGB(0, 0, img.width, img.height, px, 0, img.width)
        val paper = EscPos.raster(px, img.width, img.height)
        return if (cash && settings.drawer) pulse(settings) + paper else paper
    }

    /** ESC p m t1 t2 for this computer's drawer: the usual one is the shared [EscPos.DRAWER_KICK]; t1 counts in 2 ms. */
    fun pulse(settings: Settings): ByteArray = EscPos.DRAWER_KICK.copyOf().also { b ->
        if (settings.otherPin) b[2] = 1
        if (settings.longPulse) b[3] = 100
    }

    /** The drawer opened with no receipt (a cash sale rung up without printing): its pulse alone. */
    fun openDrawer(printer: String, settings: Settings = Settings()): Boolean = send(printer, pulse(settings))

    /** The page that shows a printer is set right: the shop, today's words, and a rule to both edges of the roll. */
    fun testLines(words: com.innovation313.roshankhata.words.Words, shop: String): List<Line> = listOf(
        Line(shop, 26f, bold = true, centre = true), Line(words.text(W.printer_test), 22f, centre = true), Line(""),
        Line(words.text(W.printer_test_says), 20f), Line(com.innovation313.roshankhata.ui.Format.dateTime(System.currentTimeMillis()), 18f, centre = true), Line("")
    )

    /** What stands in a printer's way before a word is sent to it; [waiting]: how many older jobs it holds. */
    enum class Trouble { OFF, NO_PAPER, STUCK, WAITING }
    class State(val trouble: Trouble, val waiting: Int = 0)

    /**
     * What Windows knows of the named printer (22 Dec 2026, BC-2205): a printer that was off took the receipt into its queue
     * and said nothing, the cashier pressed again, and four came out when it was switched on. Null: nothing is said against
     * it, which is all many a cheap printer's driver ever says, so only the paper is proof. May wait on the network: off the
     * window's thread.
     */
    fun state(printer: String): State? = runCatching {
        PrintServiceLookup.lookupPrintServices(null, null).firstOrNull { it.name == printer }?.let { stateOf(it.attributes) }
    }.getOrNull()

    fun stateOf(a: javax.print.attribute.AttributeSet): State? {
        val reasons = (a.get(javax.print.attribute.standard.PrinterStateReasons::class.java) as? javax.print.attribute.standard.PrinterStateReasons)?.keys.orEmpty().toSet()
        val off = a.get(javax.print.attribute.standard.PrinterIsAcceptingJobs::class.java) == javax.print.attribute.standard.PrinterIsAcceptingJobs.NOT_ACCEPTING_JOBS
        val stopped = a.get(javax.print.attribute.standard.PrinterState::class.java) == javax.print.attribute.standard.PrinterState.STOPPED
        val waiting = (a.get(javax.print.attribute.standard.QueuedJobCount::class.java) as? javax.print.attribute.standard.QueuedJobCount)?.value ?: 0
        return when {
            javax.print.attribute.standard.PrinterStateReason.MEDIA_EMPTY in reasons -> State(Trouble.NO_PAPER, waiting)
            reasons.any { it in JAMMED } -> State(Trouble.STUCK, waiting)
            off || reasons.any { it in GONE } -> State(Trouble.OFF, waiting)
            stopped -> State(Trouble.STUCK, waiting)
            // One is the receipt before this one, still printing.
            waiting >= 2 -> State(Trouble.WAITING, waiting)
            else -> null
        }
    }

    private val JAMMED = setOf(javax.print.attribute.standard.PrinterStateReason.MEDIA_JAM, javax.print.attribute.standard.PrinterStateReason.COVER_OPEN,
        javax.print.attribute.standard.PrinterStateReason.DOOR_OPEN)
    private val GONE = setOf(javax.print.attribute.standard.PrinterStateReason.SHUTDOWN, javax.print.attribute.standard.PrinterStateReason.TIMED_OUT,
        javax.print.attribute.standard.PrinterStateReason.CONNECTING_TO_DEVICE)

    fun troubleWords(words: com.innovation313.roshankhata.words.Words, s: State): String = when (s.trouble) {
        Trouble.OFF -> words.text(W.printer_is_off)
        Trouble.NO_PAPER -> words.text(W.printer_no_paper)
        Trouble.STUCK -> words.text(W.printer_stuck)
        Trouble.WAITING -> words.text(W.printer_waiting, s.waiting)
    }

    fun printers(): List<String> = PrintServiceLookup.lookupPrintServices(null, null).map { it.name }

    /** The bytes to the named printer, raw. False when it is not there or refused them. */
    fun send(printer: String, data: ByteArray): Boolean = runCatching {
        val service = PrintServiceLookup.lookupPrintServices(null, null).firstOrNull { it.name == printer } ?: return false
        service.createPrintJob().print(SimpleDoc(data, DocFlavor.BYTE_ARRAY.AUTOSENSE, null), null)
        true
    }.getOrDefault(false)

    // A small file beside the books, not java.util.prefs: the MSI's trimmed Java runtime
    // carries only the modules listed in desktop/build.gradle.kts, and java.prefs is not one.
    private val lastFile get() = java.io.File(com.innovation313.roshankhata.data.DesktopDatabase.home(), "receipt_printer.txt")
    var lastPrinter: String?
        get() = runCatching { lastFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.trim()?.ifEmpty { null } }.getOrNull()
        set(value) { runCatching { if (value == null) lastFile.delete() else lastFile.writeText(value, Charsets.UTF_8) } }
}

/**
 * The printers Windows knows, the one used last on top and marked; Save as picture on the start side. In the
 * app's frame (Marhala 4): each printer a row with its glyph, as PickDialog draws a choice.
 */
@Composable
fun PrinterChoiceDialog(names: List<String>, onCancel: () -> Unit, onSavePicture: (() -> Unit)? = null, onPick: (String) -> Unit) {
    val c = LocalRoshanColors.current
    val last = ThermalReceipt.lastPrinter
    val title = word(W.print_choose)
    val shown = names.sortedByDescending { it == last }
    AppDialog(onCloseRequest = onCancel, title = title,
        state = androidx.compose.ui.window.rememberDialogState(width = fitW(480.dp), height = fitH((210 + 49 * shown.size.coerceAtLeast(1)).dp))) {
        DialogFrame(title, onClose = onCancel, footerStart = {
            if (onSavePicture != null) FluentButton(word(W.receipt_save_picture), onSavePicture, kind = ButtonKind.STANDARD, icon = "ic_download")
        }, footer = { CancelButton(onCancel, kind = ButtonKind.STANDARD) }) {
            if (shown.isEmpty()) Text(word(W.print_failed), color = c.owedToMe, fontSize = 14.sp)
            Column {
                shown.forEachIndexed { i, n ->
                    val on = n == last
                    Row(
                        Modifier.fillMaxWidth().clip(Look.ctl)
                            .background(if (on) Look.accentTint else androidx.compose.ui.graphics.Color.Transparent)
                            .press(Look.ctl, selected = on) { onPick(n) }.padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Glyph("ic_print", if (on) Look.accent else c.inkSoft, 16)
                        Text(n, Modifier.weight(1f), color = c.ink, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (on) Glyph("ic_check_plain", Look.accent, 16)
                    }
                    if (i < shown.lastIndex) Rule()
                }
            }
        }
    }
}
