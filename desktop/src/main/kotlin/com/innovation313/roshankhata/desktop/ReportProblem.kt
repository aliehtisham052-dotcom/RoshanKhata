package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A crash on the computer written down (20 Oct), the phone's CrashLog: any
 * thread's uncaught exception goes to `logs/errors.log` in the app's folder
 * with the time and the app version, kept to its last 200 KB. Nothing is
 * sent anywhere; the Report a problem window shows it to the owner, who
 * decides what leaves the computer. Compose's own window error dialog is
 * untouched: this only makes sure the record survives it.
 */
object CrashLog {
    private const val KEEP = 200 * 1024

    fun file(home: File) = File(home, "logs/errors.log")

    fun install(home: File) {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { write(home, "Thread ${t.name}", e) }
            before?.uncaughtException(t, e)
        }
    }

    @Synchronized
    fun write(home: File, where: String, e: Throwable) {
        val f = file(home)
        f.parentFile?.mkdirs()
        // Each message cleaned, as the phone's (3 Nov 2026 audit, L25): the report sends this file's newest record,
        // and a message can carry what was typed — a phone number, an amount, a name in a path.
        val sw = com.innovation313.roshankhata.data.LogText.trace(e)
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(Date())
        val entry = "=== $stamp  v${UpdateCheck.installed() ?: "dev"}  $where\n$sw\n"
        val old = if (f.isFile) f.readText(Charsets.UTF_8) else ""
        val text = (old + entry).let { if (it.length > KEEP) it.takeLast(KEEP) else it }
        f.writeText(text, Charsets.UTF_8)
    }

    /** How old a record may be and still be sent: an old crash, long mended, went with every report (22 Dec 2026, H5-11). */
    private const val SEND_MS = 7L * 24 * 60 * 60 * 1000 // 24 h on purpose

    /** The newest record, or null when nothing crashed in the last week. */
    fun latest(home: File, now: Long = System.currentTimeMillis()): String? {
        val f = file(home)
        if (!f.isFile) return null
        val text = f.readText(Charsets.UTF_8)
        val i = text.lastIndexOf("=== ")
        if (i < 0) return null
        // "=== 2026-12-22 09:15:00  v…": a head that cannot be read is not held back.
        val at = runCatching { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).parse(text.substring(i + 4).take(19)).time }.getOrNull()
        return if (at != null && now - at > SEND_MS) null else text.substring(i).take(6000)
    }
}

/**
 * The computer's side of the phone's ProblemReport.deviceContext: version, Windows, Java, and how many entries the book has
 * as a bare count (H5-07b, the owner's yes 22 Dec 2026; null: not known). Nothing else of the book.
 */
fun pcContext(entries: Int? = null): String = buildString {
    appendLine("---")
    appendLine("App version: ${UpdateCheck.installed() ?: "dev"} (Windows)")
    appendLine("Windows: ${System.getProperty("os.name")} ${System.getProperty("os.version")} ${System.getProperty("os.arch")}")
    appendLine("Java: ${System.getProperty("java.version")}")
    appendLine("Entries: ${entries ?: "not known"}")
    appendLine("---")
}

/**
 * The phone's Report a problem on the computer: what kind, what happened,
 * then the whole report shown as it will be sent — the owner reads every
 * line — and two ways out: the computer's mail program (a mailto link with
 * everything filled in) or the clipboard, to paste into WhatsApp or any
 * mail. The support address is written out for a computer with no mail set up.
 */
@Composable
fun ReportProblemDialog(words: Words, home: File, entryCount: suspend () -> Int? = { null }, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val kinds = listOf(W.report_kind_wrong_number, W.report_kind_crash, W.report_kind_lost, W.report_kind_confusing, W.report_kind_suggestion, W.report_kind_other)
    var kind by remember { mutableStateOf(kinds.last()) }
    var text by remember { mutableStateOf("") }
    var told by remember { mutableStateOf<String?>(null) }
    val crash = remember { runCatching { CrashLog.latest(home) }.getOrNull() }
    var entries by remember { mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        entries = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { entryCount() }.getOrNull() }
    }

    fun body(): String = buildString {
        appendLine(text.trim())
        appendLine()
        append(pcContext(entries))
        if (crash != null) { appendLine(); appendLine(words.text(W.report_crash_included_pc)); appendLine(crash) }
    }
    fun subject() = words.text(W.report_subject, words.text(kind))

    val empty = word(W.report_empty)
    val noMail = word(W.report_no_mail_pc)
    // In the app's frame (Marhala 4, part 10): the two ways out in its foot, always in sight.
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = word(W.report_problem), state = rememberDialogState(width = fitW(640.dp), height = fitH(760.dp))) {
        DialogFrame(word(W.report_problem), subtitle = word(W.report_problem_sub), onClose = onClose, footerStart = {
            // What Copy or Open mail did, beside the buttons, where it is seen (not at the foot of the scrolling body).
            told?.let { Text(it, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2) }
        }, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
            FluentButton(word(W.report_copy), {
                if (text.isBlank()) told = empty
                else {
                    // "Copied" only when it was: another program can hold the clipboard, and old text was pasted instead.
                    told = words.text(if (copyText(subject() + "\n\n" + body())) W.report_copied else W.copy_failed_clip)
                }
            }, kind = ButtonKind.STANDARD)
            FluentButton(word(W.report_open_mail), {
                if (text.isBlank()) told = empty
                else {
                    // A long report overran what a mailto link can carry and "no mail program" was said (m89): the mail gets the
                    // first part, the whole report goes to the clipboard to paste, and the owner is told so.
                    val full = body()
                    val head = "mailto:innovation313.support@gmail.com?subject=" + enc(subject()) + "&body="
                    val part = mailPart(full, MAIL_LINK_MAX - head.length)
                    val cut = part.length < full.length
                    val uri = head + enc(if (cut) "$part…" else full)
                    val copied = !cut || copyText(subject() + "\n\n" + full)
                    told = if (runCatching { java.awt.Desktop.getDesktop().mail(URI(uri)) }.isSuccess) (if (cut) words.text(if (copied) W.report_copied else W.copy_failed_clip) else null) else noMail
                }
            }, kind = ButtonKind.ACCENT)
        }) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(word(W.report_what_kind), color = c.ink, fontWeight = FontWeight.Bold)
                kinds.forEach { k ->
                    // The round button and its words are one choice: one Tab stop, read out together.
                    Row(Modifier.clip(Look.ctl).press(Look.ctl, role = androidx.compose.ui.semantics.Role.RadioButton, selected = kind == k) { kind = k }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(kind == k, null)
                        Text(word(k), Modifier.padding(horizontal = 8.dp, vertical = 6.dp), color = c.ink, fontSize = 14.sp)
                    }
                }
                Text(word(W.report_describe), color = c.ink, fontWeight = FontWeight.Bold)
                Outlined(text, { text = it; told = null }, placeholder = { Text(word(W.report_hint)) }, minLines = 4, modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp))
                Text(word(W.report_pc_privacy), color = c.textMuted, fontSize = 12.sp)
                // Everything that will be sent, as it will be sent (the audit: 1,200 letters of the error were shown
                // and up to 6,000 went).
                Text(pcContext(entries) + (crash?.let { "\n" + words.text(W.report_crash_included_pc) + "\n" + it } ?: ""),
                    Modifier.fillMaxWidth().background(Look.subtle, Look.ctl).padding(10.dp), color = c.textMuted, fontSize = 11.sp)
            }
        }
    }
}

/** The longest mailto link a Windows mail program surely opens (about 2,000 letters), escaped, with room for the "…". */
private const val MAIL_LINK_MAX = 1_900

/**
 * As much of [full] from its start as fits in [room] letters once escaped, whole characters only (R6b-45): the count was of the
 * letters before escaping, an Urdu one becomes six, and some 350 of them passed what the link can carry.
 */
internal fun mailPart(full: String, room: Int): String {
    var used = 0
    var i = 0
    while (i < full.length) {
        val next = full.offsetByCodePoints(i, 1)
        used += enc(full.substring(i, next)).length
        if (used > room) break
        i = next
    }
    return full.substring(0, i)
}

/** RFC 3986 escaping for a mailto part: spaces as %20, newlines as %0A (URLEncoder's + would arrive as plus signs). */
private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("%0D%0A", "%0A")
