package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.innovation313.roshankhata.data.WifiSync
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phone to computer over the shop's WiFi (20 Oct), the computer's half: a
 * window with a QR code. While it is open the computer listens on one port
 * for a phone that scanned this code (Backup → Send to computer); the book
 * that arrives is kept in this computer's Roshan Khata folder and handed to
 * the usual restore confirmation, so nothing is replaced until the owner
 * says yes. Closing the window stops listening. See data/WifiSync.
 */
object PhoneSync {

    /** This computer's addresses on the local network, WiFi and cable first, virtual adapters last; at most four. */
    fun lanAddresses(): List<String> = runCatching {
        val virtualWords = listOf("virtual", "vmware", "vbox", "hyper-v", "vethernet", "wsl", "docker", "bluetooth", "loopback")
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual && !it.isPointToPoint }
            .sortedBy { n -> if (virtualWords.any { w -> w in (n.displayName ?: n.name).lowercase() }) 1 else 0 }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
            .distinct()
            .take(4)
    }.getOrDefault(emptyList())

    fun computerName(): String = runCatching { InetAddress.getLocalHost().hostName }.getOrNull().orEmpty().take(40)

    /** The pairing as a black-on-white QR picture of [size] pixels. */
    fun qr(text: String, size: Int = 520): BufferedImage {
        // The standard's quiet zone, four modules: with two, on the night card's dark, some phones hunted for the code.
        val hints = mapOf(EncodeHintType.MARGIN to 4, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val img = BufferedImage(m.width, m.height, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until m.height) for (x in 0 until m.width) img.setRGB(x, y, if (m.get(x, y)) 0x000000 else 0xFFFFFF)
        return img
    }

    /** Where a book from the phone is kept before the owner confirms it: this computer's own folder, never the shop's. */
    fun saveIncoming(home: File, book: ByteArray): File = saveIncoming(home) { tmp -> tmp.writeBytes(book) }

    /** The same, for a book that arrived as a file ([from], a live pairing's, 23 Oct 2026): moved in, never read whole. */
    fun saveIncomingFile(home: File, from: File): File = saveIncoming(home) { tmp ->
        tmp.delete()
        if (!from.renameTo(tmp)) { from.copyTo(tmp, overwrite = true); from.delete() }
    }

    private fun saveIncoming(home: File, write: (File) -> Unit): File {
        val dir = File(home, "from-phone").apply { mkdirs() }
        val name = INCOMING_PREFIX + SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.ENGLISH).format(Date()) + ".txt"
        val file = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        write(tmp)
        // Swapped in one step (21 Oct 2026): Windows will not rename over a file, and the old way deleted
        // the old one first — a power cut in between left neither.
        replaceAtomically(tmp, file)
        // Only the newest is kept (R41, 23 Oct 2026: five whole books, PIN hashes included, stayed for
        // ever); it goes too once the owner has answered its question (forgetIncoming).
        dir.listFiles { f -> f.name.startsWith(INCOMING_PREFIX) && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.name }?.drop(1)
            // A big one is read again from its file when its question is answered (R3b-35): it goes at the next opening.
            ?.filter { it.length() <= com.innovation313.roshankhata.data.BackupCodec.pagedFromBytes }?.forEach { it.delete() }
        return file
    }

    /** A half-way book of any road between the devices (rk-phone-, rk-pair-, rk-give-, rk-pull-). */
    private fun isPart(name: String): Boolean = name.startsWith("rk-") && name.endsWith(".part")

    private const val INCOMING_PREFIX = "RoshanKhata_FromPhone_"

    /**
     * A book that arrived from a phone is removed once its question is answered (Replace, Add what is
     * new, a new business, Cancel) or found unreadable: it is the whole book in plain text with the
     * owner's and staff PIN hashes (R41, 23 Oct 2026). Only a file in this computer's own from-phone
     * folder is ever removed — never a backup the owner chose from disk. The answer was already read
     * into memory (Picked.Ready.data), so nothing needs the file afterwards — except a big book read a
     * page at a time (BackupCodec.ParsedBackup.paged, 17 Nov 2026), which the caller does not hand here:
     * it is read again from the file, and goes with [clearIncoming] at the next opening.
     */
    fun forgetIncoming(home: File, file: File) {
        runCatching {
            val dir = File(home, "from-phone").canonicalFile
            if (file.canonicalFile.parentFile == dir && file.name.startsWith(INCOMING_PREFIX)) file.delete()
        }
    }

    /**
     * On opening: nothing waits for an answer yet (the question lives in memory), so every book left
     * in from-phone by a crash or a closed window goes, with any half-written copy (R41).
     */
    fun clearIncoming(home: File) {
        runCatching {
            File(home, "from-phone").listFiles { f ->
                f.isFile && (f.name.startsWith(INCOMING_PREFIX) && f.name.substringAfter(".txt", "?") in listOf("", ".tmp", ".bak") || isPart(f.name))
            }?.forEach { runCatching { it.delete() } }
        }
        // A pairing's book and one given or pulled, each whole and in plain text with the PIN hashes, were removed only by
        // the run that made them: a power cut left them for good (24 Dec 2026, BC-3493).
        runCatching { File(home, "to-phone").listFiles { f -> f.isFile && isPart(f.name) }?.forEach { runCatching { it.delete() } } }
    }
}

/** Where a phone can reach this computer: its addresses, the open port, and both with the secret as the code to scan. */
private class PhoneRoad(val hosts: List<String>, val server: ServerSocket?, val code: ImageBitmap?) {
    companion object {
        /** Slow (network adapters, a name lookup, a port, a picture): never on the window's thread. */
        fun open(secret: String): PhoneRoad {
            val hosts = PhoneSync.lanAddresses()
            val server = runCatching { ServerSocket(0) }.getOrNull()
            val code = if (server == null || hosts.isEmpty()) null else runCatching {
                PhoneSync.qr(WifiSync.pairingText(WifiSync.Pairing(hosts, server.localPort, secret, PhoneSync.computerName()))).toComposeImageBitmap()
            }.getOrNull()
            return PhoneRoad(hosts, server, code)
        }
    }
}

/**
 * The window. [onBook] gets the saved file of a book that arrived whole; the
 * caller shows the restore confirmation. [give] is this computer's book as
 * the phone's backup text, for a phone that asks for it (the window being
 * open is the owner's consent: the secret is on this screen alone).
 */
@Composable
fun PhoneSyncDialog(words: Words, home: File, onClose: () -> Unit, give: (() -> ByteArray?)? = null, giveFile: (() -> File?)? = null, onBook: (File) -> Unit) {
    val c = LocalRoshanColors.current
    val secret = remember { WifiSync.newSecret() }
    // The adapters, the computer's name, the port and the code are made off the window's thread (22 Dec 2026, the audit: with
    // VPN adapters or a slow name lookup the window opened late); null until then.
    var road by remember { mutableStateOf<PhoneRoad?>(null) }
    val held = remember { java.util.concurrent.atomic.AtomicReference<ServerSocket?>(null) }
    val stop = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var status by remember { mutableStateOf(words.text(W.loading_quiet)) }
    var bad by remember { mutableStateOf(false) }
    fun say(key: String, isBad: Boolean) { status = words.text(key); bad = isBad }

    DisposableEffect(Unit) {
        onDispose { stop.set(true); runCatching { held.getAndSet(null)?.close() } }
    }
    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.IO) {
            PhoneRoad.open(secret).also {
                held.set(it.server)
                // Closed while it was being opened: nothing else would close it.
                if (stop.get()) runCatching { it.server?.close() }
            }
        }
        road = r
        val s = r.server ?: run { say(W.wifi_pc_failed, true); return@LaunchedEffect }
        if (r.hosts.isEmpty()) { say(W.wifi_pc_no_network, true); return@LaunchedEffect }
        say(W.wifi_pc_waiting, false)
        // The book is written onto this computer's own folder as it arrives (23 Oct 2026), never held whole.
        val spool = File(home, "from-phone")
        val arrived = withContext(Dispatchers.IO) {
            // A part left by a window closed mid-send, or a power cut, goes first.
            runCatching { spool.listFiles { f -> f.name.startsWith("rk-phone-") && f.name.endsWith(".part") }?.forEach { it.delete() } }
            runCatching { WifiSync.receive(s, secret, { stop.get() }, spool, give, giveFile) }.getOrNull()
        }
        if (arrived != null && stop.get()) runCatching { arrived.delete() }
        if (arrived != null && !stop.get()) {
            val file = withContext(Dispatchers.IO) { runCatching { PhoneSync.saveIncomingFile(home, arrived) }.getOrNull() }
            // It came whole and could not be kept (the disk full): not "could not start listening".
            if (file != null) onBook(file) else { runCatching { arrived.delete() }; say(W.wifi_pc_save_failed, true) }
        }
    }

    // In the app's frame (Marhala 4, part 10): its title once, Close in the foot.
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = word(W.wifi_pc_title), state = rememberDialogState(width = fitW(560.dp), height = fitH(760.dp))) {
        DialogFrame(word(W.wifi_pc_title), onClose = onClose, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
        }) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(word(W.wifi_pc_steps), color = c.ink, fontSize = 14.sp)
                road?.code?.let { Image(it, contentDescription = word(W.wifi_pc_title), modifier = Modifier.size(280.dp)) }
                // Waiting or done in the accent; a failure or no network in red.
                StatusText(status, bad = bad)
                road?.takeIf { it.hosts.isNotEmpty() && it.server != null }?.let { r ->
                    Text(Format.ltr(r.hosts.joinToString("  \u00b7  ") + "  :" + r.server?.localPort), color = c.textMuted, fontSize = 12.sp)
                }
                Text(word(W.wifi_pc_firewall), color = c.textMuted, fontSize = 12.sp)
            }
        }
    }
}
