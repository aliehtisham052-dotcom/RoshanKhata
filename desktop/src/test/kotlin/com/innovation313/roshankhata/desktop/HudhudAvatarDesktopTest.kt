package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudPicture
import com.innovation313.roshankhata.data.HudhudRig
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Hudhud on the computer (24 Dec 2026): the phone's pictures are in the program, and each is drawn in its place. */
class HudhudAvatarDesktopTest {
    private val side = 256

    private fun drawn(a: HudhudActing): Bitmap {
        val s = Surface.makeRasterN32Premul(side, side)
        val c: Canvas = s.canvas
        c.scale(side / 512f, side / 512f)
        HudhudDesk.draw(c, a.pose, HudhudRig(), FloatArray(HudhudRig.CORNERS * 2))
        return Bitmap.makeFromImage(s.makeImageSnapshot())
    }

    @Test
    fun everyPictureIsInTheProgram() {
        for (p in HudhudPicture.entries) assertNotNull("${p.file} is not in the program", HudhudDesk.bytes(p))
    }

    /** Also leaves a sheet of every moment of every act, for the eye: build/screen-proof, which the desktop-test release shows. */
    @Test
    fun heIsWholeAtEveryMomentOfEveryAct() {
        val dir = File("build/screen-proof").apply { mkdirs() }
        for (act in HudhudActing.Act.entries) {
            val a = HudhudActing(3)
            a.doing(if (act == HudhudActing.Act.TAP) HudhudActing.Doing.REST else HudhudActing.Doing.SPEAK)
            if (act == HudhudActing.Act.TAP) { a.play(act); repeat(60) { a.step(50f) } }
            a.play(act)
            val sheet = Surface.makeRasterN32Premul(12 * 128, 6 * 128)
            sheet.canvas.clear(0xFFF1F4F2.toInt())
            for (i in 0 until 72) {
                a.say(if (i / 4 % 3 == 2) 0f else 0.3f + 0.4f * (i % 2))
                a.step(34f)
                val b = drawn(a)
                // his waistcoat is always there and whole: no gap opens in him while one picture becomes the next
                val body = b.getAlphaf((136 + a.pose.aside / 2f).toInt(), (150 - a.pose.rise / 2f).toInt())
                assertTrue("$act at ${i * 34} ms: a hole in him ($body)", body > 0.97f)
                sheet.canvas.drawImageRect(Image.makeFromBitmap(b), org.jetbrains.skia.Rect.makeXYWH(i % 12 * 128f, i / 12 * 128f, 128f, 128f))
            }
            sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG, 100)?.let { File(dir, "bird-${act.name.lowercase()}.png").writeBytes(it.bytes) }
        }
    }
}
