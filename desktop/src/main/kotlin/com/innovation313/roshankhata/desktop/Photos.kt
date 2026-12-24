package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import java.awt.FileDialog
import java.awt.Frame
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Photos on the computer (Phase 10): a customer's face for recognition and a
 * supplier bill's picture, the phone's two kinds. They stay on this computer:
 * nothing is uploaded, and — as on the phone — a customer's photo is never
 * printed on a statement.
 *
 * The text backup carries no photos (the owner's rule), so a book restored
 * from the phone has paths to the phone's files; those are shown as missing,
 * never as an error.
 */
object Photos {
    private val cache = object : LinkedHashMap<String, ImageBitmap?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap?>?) = size > 300
    }

    /**
     * One folder of faces per business (R26, 23 Oct 2026): party ids start at 1
     * in every book, so shop B's customer 5 wrote over shop A's customer 5.
     * Business 1 keeps the folder it always had (paths already stored stay
     * right); the others are party_photos_b<id>, the phone's own naming.
     */
    fun partyDir(home: File, businessId: Long) = File(home, if (businessId == 1L) "party_photos" else "party_photos_b$businessId")
    fun partyFile(home: File, businessId: Long, partyId: Long) = File(partyDir(home, businessId), "party_$partyId.jpg")
    /** A new face's own file, so the one before stays until the row names this one ([withFace]). */
    fun newPartyFile(home: File, businessId: Long, partyId: Long, now: Long = System.currentTimeMillis()) = File(partyDir(home, businessId), "party_${partyId}_$now.jpg")
    fun billFile(home: File) = File(home, "bills/bill_${System.currentTimeMillis()}.jpg")

    /**
     * A merged-away customer's face goes to the one who stays (the phone's PartyPhoto.transferOnMerge; Marhala 4, the
     * audit: on the computer it stayed with the binned record), only when that one has none on this computer. File work
     * after the merge's own transaction; harmless to repeat. The binned record keeps its old path, read as missing.
     */
    suspend fun moveOnMerge(dao: com.innovation313.roshankhata.data.KhataDao, home: File, businessId: Long, loserIds: List<Long>, survivorId: Long) {
        val keep = dao.getParty(survivorId) ?: return
        // A network path is never touched, not even to ask whether it is a file (isNetworkPath, 30 Oct 2026).
        if (keep.photoPath?.let { !isNetworkPath(it) && File(it).isFile } == true) return
        for (loserId in loserIds) {
            val from = dao.getParty(loserId)?.photoPath?.takeIf { !isNetworkPath(it) }?.let { File(it) }?.takeIf { it.isFile } ?: continue
            val to = partyFile(home, businessId, survivorId)
            to.parentFile?.mkdirs()
            if (to.exists() && !to.delete()) return
            if (from.renameTo(to)) {
                synchronized(cache) { cache.keys.removeAll { it.startsWith(to.path) || it.startsWith(from.path) } }
                dao.setPartyPhotoPath(keep.id, to.absolutePath)
                return
            }
        }
    }

    /**
     * The pictures a book points at: its entries' and supplier bills' photos, its customers' faces, and since schema 43
     * its cashbook rows' receipts and its cheques.
     */
    suspend fun referenced(dao: com.innovation313.roshankhata.data.KhataDao): Set<String> =
        (dao.entriesWithBillPhoto().map { it.billPhotoPath } + dao.supplierBillsWithPhoto().map { it.photoPath } + dao.partyPhotoPaths() +
            dao.cashWithPhoto().map { it.photoPath } + dao.chequesWithPhoto().map { it.photoPath })
            .filterNotNull().filter { it.isNotBlank() }.toSet()

    /**
     * [source] copied into the bills folder as a new picture for a row (schema 43: a cashbook receipt, a cheque), its
     * path, or null when it is not a picture. The copy is made only when the row is written: a form left leaves
     * nothing behind (the entry form's rule, Marhala 4).
     */
    fun keep(home: File, source: File): String? {
        val target = billFile(home)
        return if (save(source, target)) target.absolutePath else null
    }

    /**
     * A permanent delete, then the pictures it left with no row pointing at them (the phone's BillPhoto.purgingOrphans;
     * Marhala 4, the audit: the computer's bin left them on disk). Compared by the paths this book pointed at before and
     * after, so a cascade (a customer taking his entries with him) is covered. A picture [others] still points at stays —
     * the bills folder is every business's — and nothing goes when another book cannot be read ([others] gives null).
     * Only a picture this app wrote is ever deleted ([ours]): a path that came in a backup may point anywhere.
     */
    suspend fun <T> purgingOrphans(
        dao: com.innovation313.roshankhata.data.KhataDao, home: File, others: suspend () -> Set<String>?, block: suspend () -> T
    ): T {
        val before = referenced(dao)
        val result = block()
        val gone = before - referenced(dao)
        if (gone.isNotEmpty()) {
            val elsewhere = runCatching { others() }.getOrNull() ?: return result
            for (path in gone - elsewhere) {
                val f = File(path)
                // ours first: it refuses a network path before isFile could reach the host.
                if (ours(home, f) && f.isFile) runCatching {
                    if (f.delete()) synchronized(cache) { cache.keys.removeAll { it.startsWith(f.path) } }
                }
            }
        }
        return result
    }

    /**
     * [write] puts a party's row in the book with the face [after] in place of [before]. Written, the old picture goes (as
     * [purgingOrphans] lets one go: only ours, and only when nothing points at it); not written, the new one goes and the
     * old face stands as the row says.
     */
    suspend fun withFace(
        dao: com.innovation313.roshankhata.data.KhataDao, home: File, others: suspend () -> Set<String>?, before: String?, after: String?, write: suspend () -> Boolean
    ): Boolean {
        if (before == after) return write()
        var written = false
        try {
            return purgingOrphans(dao, home, others) { write().also { written = it } }
        } finally {
            if (!written && after != null) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                // Asked of the book: a write cut off after its commit is written all the same.
                val named = runCatching { after in referenced(dao) }.getOrDefault(true)
                val f = File(after)
                if (!named && ours(home, f)) f.delete()
            }
        }
    }

    /** A UNC or other network path (\\host\share, //host/share, \\?\UNC\…) — never read. */
    internal fun isNetworkPath(p: String): Boolean {
        val s = p.trim().replace('/', '\\')
        return s.startsWith("\\\\") || s.startsWith("file:", ignoreCase = true)
    }

    /** True for a picture this app keeps for a book on this computer: in its bills folder or a business's faces folder. */
    internal fun ours(home: File, f: File): Boolean {
        // Resolving a network path's canonical form already reaches the host (30 Oct 2026, the review).
        if (isNetworkPath(f.path)) return false
        val root = runCatching { home.canonicalFile }.getOrNull() ?: return false
        val dir = runCatching { f.canonicalFile.parentFile }.getOrNull() ?: return false
        if (dir.parentFile != root) return false
        return dir.name == "bills" || dir.name == "party_photos" || dir.name.startsWith("party_photos_b")
    }

    /** The owner picks a picture; null when cancelled. */
    fun pick(title: String): File? {
        val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
        startIn(dialog, "Pictures")
        dialog.setFilenameFilter { _, name -> name.lowercase().let { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".bmp") } }
        dialog.file = "*.jpg;*.jpeg;*.png"
        dialog.isVisible = true
        val name = dialog.file ?: return null
        return File(dialog.directory, name)
    }

    /** [source] copied to [target] as a JPEG no larger than [max] on its long side. False when it is not a picture. */
    fun save(source: File, target: File, max: Int = 1600): Boolean {
        val img = runCatching { readUpright(source) }.getOrNull() ?: return false
        val scale = minOf(1.0, max.toDouble() / maxOf(img.width, img.height))
        val w = (img.width * scale).toInt().coerceAtLeast(1)
        val h = (img.height * scale).toInt().coerceAtLeast(1)
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.color = java.awt.Color.WHITE
        g.fillRect(0, 0, w, h)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.drawImage(img, 0, 0, w, h, null)
        g.dispose()
        // The new picture whole beside the old one, then in its place in one move (RK-057): a full disk keeps the old one.
        val tmp = File(target.path + ".tmp")
        val saved = runCatching {
            target.parentFile?.mkdirs()
            check(ImageIO.write(out, "jpg", tmp)) { "no JPEG writer" }
            replaceAtomically(tmp, target)
            // No second copy of an old face beside the new one (the move keeps one, for the app's settings).
            File(target.path + ".bak").delete()
        }.isSuccess
        if (!saved) tmp.delete()
        synchronized(cache) { cache.keys.removeAll { it.startsWith(target.path) } }
        return saved
    }

    /**
     * The picture as it was held when it was taken (RK-244): a phone keeps a photo as the sensor saw it and writes the turn
     * beside it (EXIF), which ImageIO does not read, so a bill photographed upright lay on its side here.
     */
    internal fun readUpright(file: File): BufferedImage? {
        val img = ImageIO.read(file) ?: return null
        return turned(img, runCatching { file.inputStream().buffered().use { exifTurn(it) } }.getOrDefault(1))
    }

    /** The EXIF orientation of a JPEG, 1 to 8; 1 (as it is) for any other file, or one that says nothing. */
    internal fun exifTurn(input: java.io.InputStream): Int {
        val d = java.io.DataInputStream(input)
        try {
            if (d.readUnsignedShort() != 0xFFD8) return 1
            while (true) {
                if (d.readUnsignedByte() != 0xFF) return 1
                var marker = d.readUnsignedByte()
                while (marker == 0xFF) marker = d.readUnsignedByte()
                // The picture itself (SOS) or its end: the turn stands before it, or nowhere.
                if (marker == 0xDA || marker == 0xD9) return 1
                val size = d.readUnsignedShort() - 2
                if (size < 0) return 1
                val block = ByteArray(size).also { d.readFully(it) }
                if (marker == 0xE1 && size > 14 && String(block, 0, 4, Charsets.US_ASCII) == "Exif") return tiffTurn(block, 6)
            }
        } catch (e: java.io.EOFException) {
            return 1
        }
    }

    /** Tag 0x0112 of the first directory in the TIFF header at [at]; 1 when it is not there or not a turn. */
    private fun tiffTurn(b: ByteArray, at: Int): Int {
        val order = if (b[at] == 'I'.code.toByte()) java.nio.ByteOrder.LITTLE_ENDIAN else java.nio.ByteOrder.BIG_ENDIAN
        val buf = java.nio.ByteBuffer.wrap(b).order(order)
        val dir = at.toLong() + buf.getInt(at + 4)
        if (dir < at || dir + 2 > b.size) return 1
        val count = buf.getShort(dir.toInt()).toInt() and 0xFFFF
        for (i in 0 until count) {
            val e = dir.toInt() + 2 + i * 12
            if (e + 12 > b.size) return 1
            if ((buf.getShort(e).toInt() and 0xFFFF) == 0x0112) return (buf.getShort(e + 8).toInt() and 0xFFFF).takeIf { it in 1..8 } ?: 1
        }
        return 1
    }

    /** [img] turned and mirrored as EXIF orientation [turn] says; the same picture for 1. */
    internal fun turned(img: BufferedImage, turn: Int): BufferedImage {
        if (turn !in 2..8) return img
        val w = img.width
        val h = img.height
        // Where the pixel (x, y) goes: (a·x + c·y + e, b·x + d·y + f).
        val t = when (turn) {
            2 -> java.awt.geom.AffineTransform(-1.0, 0.0, 0.0, 1.0, w.toDouble(), 0.0)
            3 -> java.awt.geom.AffineTransform(-1.0, 0.0, 0.0, -1.0, w.toDouble(), h.toDouble())
            4 -> java.awt.geom.AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, h.toDouble())
            5 -> java.awt.geom.AffineTransform(0.0, 1.0, 1.0, 0.0, 0.0, 0.0)
            6 -> java.awt.geom.AffineTransform(0.0, 1.0, -1.0, 0.0, h.toDouble(), 0.0)
            7 -> java.awt.geom.AffineTransform(0.0, -1.0, -1.0, 0.0, h.toDouble(), w.toDouble())
            else -> java.awt.geom.AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, w.toDouble())
        }
        val out = if (turn >= 5) BufferedImage(h, w, BufferedImage.TYPE_INT_RGB) else BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        out.createGraphics().apply { drawImage(img, t, null); dispose() }
        return out
    }

    /**
     * [bitmap] read off the window's thread (8 Nov 2026 review L36: a list of 2,000 faces decoded each on the
     * drawing thread); null until it is ready, at once when it is already cached.
     */
    @androidx.compose.runtime.Composable
    fun rememberBitmap(path: String?, max: Int = 0): ImageBitmap? =
        androidx.compose.runtime.produceState<ImageBitmap?>(null, path, max) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { bitmap(path, max) }
        }.value

    /** The picture at [path] for the screen, or null when it is not on this computer. */
    fun bitmap(path: String?, max: Int = 0): ImageBitmap? {
        val p = path?.takeIf { it.isNotBlank() } ?: return null
        // Never a network path (30 Oct 2026, the security review): a photo path that came in a backup as
        // \\host\share\a.png made Windows connect over SMB on its own and offer the user's password hash, the
        // moment the Khata list drew the face. Pictures this app keeps are always on this computer's disk.
        if (isNetworkPath(p)) return null
        val f = File(p)
        val key = "$p|$max|${f.lastModified()}"
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        val bmp = runCatching {
            if (!f.isFile) return@runCatching null
            val img = readUpright(f) ?: return@runCatching null
            if (max <= 0 || maxOf(img.width, img.height) <= max) img.toComposeImageBitmap()
            else {
                val s = max.toDouble() / maxOf(img.width, img.height)
                val small = BufferedImage((img.width * s).toInt().coerceAtLeast(1), (img.height * s).toInt().coerceAtLeast(1), BufferedImage.TYPE_INT_RGB)
                small.createGraphics().apply {
                    setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                    drawImage(img, 0, 0, small.width, small.height, null); dispose()
                }
                small.toComposeImageBitmap()
            }
        }.getOrNull()
        // A picture that is there and could not be read (an antivirus holds it for a moment) is tried again the next time
        // (23 Dec 2026, R6b-44): remembered, it was "not on this computer" until the app was started again.
        if (bmp != null || !f.isFile) synchronized(cache) { cache[key] = bmp }
        return bmp
    }
}

/**
 * A photo shown large, or the phone's "not on this device" line when its file is elsewhere. [onChange] and [onRemove],
 * when given (a cashbook row's or a cheque's picture, schema 43), are the footer's Change photo and Remove photo.
 */
@Composable
fun PhotoDialog(
    title: String,
    path: String?,
    onChange: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    // Last, so a trailing lambda is still the close (every caller before schema 43 passes it so).
    onClose: () -> Unit
) {
    // Read off the window's thread (RK-244); "not on this computer" is said only once it was looked for.
    val read by androidx.compose.runtime.produceState<Pair<Boolean, ImageBitmap?>>(false to null, path) {
        value = false to null
        value = true to kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Photos.bitmap(path, 1400) }
    }
    val (looked, bmp) = read
    // In the app's frame (Marhala 4), the picture as large as the window allows, whole (never cropped).
    AppDialog(onCloseRequest = onClose, title = title, state = rememberDialogState(width = fitW(900.dp), height = fitH(760.dp))) {
        DialogFrame(title, onClose = onClose, scroll = false, footer = {
            onRemove?.let { FluentButton(word(W.remove_photo), it, kind = ButtonKind.DANGER) }
            onChange?.let { FluentButton(word(W.change_photo), it, kind = ButtonKind.STANDARD, icon = "ic_camera") }
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
        }) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = androidx.compose.ui.Alignment.Center) {
                if (bmp != null) Image(bmp, contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                else if (looked) Text(word(W.bill_photo_missing_pc), color = com.innovation313.roshankhata.screens.LocalRoshanColors.current.inkSoft)
            }
        }
    }
}

/**
 * A form's picture (schema 43: a new cashbook row's receipt, a new cheque): what was chosen as a small preview, and
 * Attach / Change / Remove. Only the chosen file is held; it is copied in when the row is written ([Photos.keep]).
 * A file that is not a picture is refused here, with the phone's words.
 */
@Composable
fun FormPhoto(title: String, source: File?, onChange: (File?) -> Unit) {
    val c = com.innovation313.roshankhata.screens.LocalRoshanColors.current
    var failed by remember { mutableStateOf(false) }
    val bmp = Photos.rememberBitmap(source?.path, 160)
    val scope = rememberSaveScope()
    val reading = rememberSaving()
    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
        ) {
            if (bmp != null) Image(
                bmp, contentDescription = title,
                modifier = Modifier.size(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            FluentButton(word(if (source == null) W.attach_photo else W.change_photo), {
                Photos.pick(title)?.let { f ->
                    reading.run(scope) {
                        val readable = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Photos.bitmap(f.path, 160) != null }
                        if (readable) { failed = false; onChange(f) } else failed = true
                    }
                }
            }, kind = ButtonKind.STANDARD, icon = "ic_camera", enabled = !reading.busy)
            if (source != null) FluentButton(word(W.remove_photo), { failed = false; onChange(null) }, kind = ButtonKind.SUBTLE)
        }
        if (failed) Text(word(W.photo_save_failed), color = c.owedToMe, fontSize = 12.sp)
    }
}
