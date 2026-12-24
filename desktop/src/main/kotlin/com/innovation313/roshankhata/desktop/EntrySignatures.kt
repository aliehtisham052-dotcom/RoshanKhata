package com.innovation313.roshankhata.desktop

import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * A customer's signature on one entry, on the computer (Marhala 4, part 6; the phone's EntrySignature since
 * 6 Oct): proof for the day someone says "I never took that". Filed by entry number, one folder per shop
 * (entry ids repeat across shops), so no database column is needed. Kept on this computer only — the text
 * backup carries no pictures, which the form says (`sig_hint_pc`).
 */
object EntrySignatures {
    fun dir(home: File, businessId: Long): File = File(home, if (businessId == 1L) "entry_signatures" else "entry_signatures_b$businessId")

    fun file(home: File, businessId: Long, entryId: Long): File = File(dir(home, businessId), "sig_$entryId.png")

    fun load(home: File, businessId: Long, entryId: Long): BufferedImage? =
        file(home, businessId, entryId).takeIf { it.isFile }?.let { f -> runCatching { ImageIO.read(f) }.getOrNull() }

    /** When it was signed (the file's time), or null. */
    fun signedAt(home: File, businessId: Long, entryId: Long): Long? =
        file(home, businessId, entryId).takeIf { it.isFile }?.lastModified()?.takeIf { it > 0 }

    /**
     * Written whole, then put in the old one's place in one move (22 Dec 2026, RK-057: the old proof was deleted first, so
     * a full disk left neither). False when it could not be saved: the old signature is still there. Never throws, so a
     * caller asks the answer and says it.
     */
    fun save(home: File, businessId: Long, entryId: Long, picture: BufferedImage): Boolean {
        val f = file(home, businessId, entryId)
        val tmp = File(f.parentFile, f.name + ".tmp")
        return try {
            f.parentFile?.mkdirs()
            check(ImageIO.write(picture, "png", tmp)) { "no PNG writer" }
            replaceAtomically(tmp, f)
            // That move keeps the version before, for the app's settings; a signature taken off or over is not kept in a second file.
            File(f.path + ".bak").delete()
            true
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }

    private val NAMED = Regex("sig_(\\d+)\\.png")

    /** Entry number to its uid, for the signatures kept here: asked just before a restore replaces the book (C18). */
    suspend fun before(dao: com.innovation313.roshankhata.data.KhataDao, home: File, businessId: Long): Map<Long, String> {
        val signed = kept(home, businessId).keys
        if (signed.isEmpty()) return emptyMap()
        return dao.entryUids().mapNotNull { r -> r.uid?.takeIf { r.id in signed }?.let { r.id to it } }.toMap()
    }

    /**
     * Each signature put back on its own entry after a restore (22 Dec 2026, H4-09; the phone's ImageReattach): they are filed
     * by entry number and the restored book numbers its entries anew, so one customer's signature showed on another's receipt.
     * Moved through names of their own, so two that change places never meet. One whose entry is not in this book goes to the
     * folder "unmatched" beside them: nothing is deleted. Returns how many sit with their entry.
     */
    suspend fun after(dao: com.innovation313.roshankhata.data.KhataDao, home: File, businessId: Long, before: Map<Long, String>): Int {
        val folder = dir(home, businessId)
        // Left by a run that was cut off: whose they are is no longer known.
        folder.listFiles { f -> f.name.endsWith(MOVING) }?.forEach { setAside(folder, it) }
        val files = kept(home, businessId)
        if (files.isEmpty()) return 0
        val now = dao.entryUids().mapNotNull { r -> r.uid?.let { it to r.id } }.toMap()
        val moving = files.map { (id, f) ->
            val aside = File(folder, f.name + MOVING)
            java.nio.file.Files.move(f.toPath(), aside.toPath())
            aside to before[id]?.let { now[it] }
        }
        var placed = 0
        for ((aside, id) in moving) {
            if (id == null) setAside(folder, aside)
            else { java.nio.file.Files.move(aside.toPath(), file(home, businessId, id).toPath()); placed++ }
        }
        return placed
    }

    private const val MOVING = ".moving"

    private fun kept(home: File, businessId: Long): Map<Long, File> = dir(home, businessId).listFiles().orEmpty()
        .mapNotNull { f -> NAMED.matchEntire(f.name)?.groupValues?.get(1)?.toLongOrNull()?.let { it to f } }.toMap()

    private fun setAside(folder: File, f: File) {
        val unmatched = File(folder, "unmatched").apply { mkdirs() }
        val name = f.name.removeSuffix(MOVING).removeSuffix(".png")
        var to = File(unmatched, "$name.png")
        var n = 2
        while (to.exists()) to = File(unmatched, "${name}_${n++}.png")
        java.nio.file.Files.move(f.toPath(), to.toPath())
    }

    /**
     * [block], a permanent delete, then the signatures of the entries it took out of the book (23 Dec 2026, R6b-43, BC-3425):
     * his entries, bill photos and face went and his signature stayed on the disk. One that had no entry before is left.
     */
    suspend fun <T> purging(dao: com.innovation313.roshankhata.data.KhataDao, home: File, businessId: Long, block: suspend () -> T): T {
        val signed = kept(home, businessId)
        if (signed.isEmpty()) return block()
        val had = dao.entryUids().mapTo(HashSet()) { it.id }
        val result = block()
        val left = runCatching { dao.entryUids().mapTo(HashSet()) { it.id } }.getOrNull() ?: return result
        for ((id, f) in signed) if (id in had && id !in left) f.delete()
        return result
    }

    fun delete(home: File, businessId: Long, entryId: Long) { file(home, businessId, entryId).delete() }

    /**
     * The strokes drawn on the pad as a picture of the pad's own size: dark ink on nothing (it sits on the
     * receipt's white), round ends. [strokes] are points in the pad's pixels.
     */
    fun picture(strokes: List<List<Pair<Float, Float>>>, width: Int, height: Int, ink: Float): BufferedImage {
        val img = BufferedImage(width.coerceAtLeast(1), height.coerceAtLeast(1), BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            g.color = Color(0x1B, 0x1B, 0x1B)
            g.stroke = BasicStroke(ink, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            for (s in strokes) {
                if (s.size == 1) {
                    val (x, y) = s[0]
                    g.fill(java.awt.geom.Ellipse2D.Float(x - ink / 2, y - ink / 2, ink, ink))
                    continue
                }
                val path = java.awt.geom.Path2D.Float()
                path.moveTo(s[0].first, s[0].second)
                for (k in 1 until s.size) path.lineTo(s[k].first, s[k].second)
                g.draw(path)
            }
        } finally {
            g.dispose()
        }
        return img
    }
}
