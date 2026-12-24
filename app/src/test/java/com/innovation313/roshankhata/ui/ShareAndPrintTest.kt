package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.AppSource
import com.innovation313.roshankhata.data.CacheSweep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** What leaves the phone: a file of its own for each share (BC-3268), one send at a time to the printer (BC-3262, BC-3263). */
class ShareAndPrintTest {
    @Test fun `two papers of one name are two files, and an old one goes with its folder`() {
        val cache = Files.createTempDirectory("rk-share").toFile()
        try {
            val a = ShareFiles.fresh(cache, "statements", "Statement_Kamran.pdf").apply { writeText("the first Kamran") }
            val b = ShareFiles.fresh(cache, "statements", "Statement_Kamran.pdf").apply { writeText("the second Kamran") }
            assertNotEquals(a.path, b.path)
            assertEquals("the one being read is not replaced", "the first Kamran", a.readText())
            assertEquals(a.name, b.name)
            val now = System.currentTimeMillis()
            a.setLastModified(now - 200_000_000L)
            CacheSweep.sweep(cache, now - 86_400_000L, now)
            assertFalse(a.exists())
            assertTrue(b.exists())
            CacheSweep.sweep(cache, now + 60_000L, now)
            assertFalse("its folder too", b.parentFile!!.exists())
            assertTrue("never the shared folder itself", cache.resolve("statements").isDirectory)
        } finally { cache.deleteRecursively() }
    }

    @Test fun `a ticket waits until the drawer's pulse has let go of the printer`() {
        val inside = AtomicInteger(); val most = AtomicInteger()
        (1..4).map {
            thread { ReceiptPrinter.oneAtATime { most.accumulateAndGet(inside.incrementAndGet(), ::maxOf); Thread.sleep(20); inside.decrementAndGet() } }
        }.forEach { it.join() }
        assertEquals(1, most.get())
        assertTrue(AppSource.text("ui/ReceiptPrinter.kt").contains("fun send(device: BluetoothDevice, data: ByteArray) = oneAtATime { sendNow(device, data) }"))
    }

    @Test fun `a second tap on Print sends no second ticket, and a ticket that failed can be sent again`() {
        val s = AppSource.text("ui/TextReceipt.kt")
        assertTrue(AppSource.inOrder(s, "if (!onTheWay.add(words)) return@send", "scope.launch {", "invokeOnCompletion { onTheWay.remove(words) }"))
        assertTrue("the logo is read inside the try", AppSource.inOrder(s, "var bmp: Bitmap? = null\n                    try {", "BusinessProfile.loadLogo(appContext)", "picture(words", "catch (e: Exception) { false }"))
    }

    @Test fun `a video is made off the screen's thread and one that is not whole is a failure`() {
        for (f in listOf("ui/PosterVideo.kt", "ui/CardVideo.kt")) {
            val s = AppSource.text(f)
            assertTrue(f, AppSource.inOrder(s, "withContext(Dispatchers.Default) {", "VideoFile(", ".use { video ->", "video.finish("))
            assertFalse(f, s.contains("MediaCodec."))
        }
        val finish = AppSource.body(AppSource.text("ui/VideoFile.kt"), "fun finish(frames: Int)")
        assertTrue(finish.contains("if (!drain(codec, true)) throw") && finish.contains("muxer?.stop()"))
        assertFalse("the file's end is not swallowed", finish.contains("runCatching"))
        assertTrue(AppSource.inOrder(AppSource.text("PosterActivity.kt"), "if (cancelled) { base.recycle(); return null }", "PosterVideo.make("))
    }

    @Test fun `the card is laid out off the screen's thread, each drawing has its own brushes, a signature keeps its shape`() {
        val card = AppSource.text("BusinessCardActivity.kt")
        assertTrue(AppSource.inOrder(card, "private fun render()", "withContext(Dispatchers.Default) { tpl.leftOut(data) }", "preview.show(tpl, data)"))
        assertTrue(card.contains("withContext(Dispatchers.Default) { CardVideo.moves(tpl, data) }"))
        assertFalse(Regex("\\n    private val \\w+ = (Text)?Paint\\(").containsMatchIn(AppSource.text("ui/PosterMotion.kt").substringBefore("class Cache")))
        assertTrue(AppSource.text("data/PdfExport.kt").contains("InvoiceTemplateKit.drawBitmapFit(c, signature,"))
    }

    @Test fun `no picture is offered to another app without asking whether it was written`() {
        for (f in listOf("PosterActivity.kt", "BusinessCardActivity.kt", "RateListActivity.kt", "EntryDetailActivity.kt", "WarisActivity.kt"))
            assertTrue(f, AppSource.text(f).contains("ShareFiles.png("))
        assertTrue(AppSource.body(AppSource.text("ui/ShareFiles.kt"), "fun png(picture: Bitmap, file: File)").contains("if (!whole) { file.delete(); throw"))
    }

    @Test fun `a report without a seal is not stamped with another paper's, a page not drawn says so`() {
        assertTrue(AppSource.body(AppSource.text("ui/PdfShare.kt"), "fun shareDirect(").contains("SealMark.clear()"))
        val p = AppSource.text("PdfPreviewActivity.kt")
        assertTrue(p.contains("R.string.pdf_gone_make_again") && p.contains("PageWords(getString(R.string.pdf_page_not_shown)"))
        assertTrue("a file opened after the screen left is closed", p.contains("if (!kept) { runCatching { r.close() }; runCatching { d.close() } }"))
    }
}
