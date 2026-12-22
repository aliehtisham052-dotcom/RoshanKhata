package com.innovation313.roshankhata.desktop

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-244: a phone's photo is turned as its EXIF mark says, so a bill does not lie on its side. */
class PhotoOrientationTest {

    /** A JPEG of [w] x [h], its left half dark, with the orientation [turn] written as a phone writes it. */
    private fun jpeg(w: Int, h: Int, turn: Int, order: ByteOrder): ByteArray {
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until w) for (y in 0 until h) img.setRGB(x, y, if (x < w / 2) 0x000000 else 0xFFFFFF)
        val plain = ByteArrayOutputStream().also { javax.imageio.ImageIO.write(img, "jpg", it) }.toByteArray()
        val tiff = ByteBuffer.allocate(26).order(order)
        tiff.put((if (order == ByteOrder.LITTLE_ENDIAN) "II" else "MM").toByteArray()).putShort(42).putInt(8)
        tiff.putShort(1).putShort(0x0112).putShort(3).putInt(1).putShort(turn.toShort()).putShort(0).putInt(0)
        val block = "Exif".toByteArray() + byteArrayOf(0, 0) + tiff.array()
        val size = block.size + 2
        return plain.copyOfRange(0, 2) + byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (size shr 8).toByte(), size.toByte()) + block + plain.copyOfRange(2, plain.size)
    }

    @Test
    fun `the turn is read in both byte orders and is one where there is none`() {
        for (o in listOf(ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN)) for (t in 1..8)
            assertEquals(t, Photos.exifTurn(ByteArrayInputStream(jpeg(16, 8, t, o))))
        assertEquals(1, Photos.exifTurn(ByteArrayInputStream(jpeg(16, 8, 99, ByteOrder.BIG_ENDIAN))))
        assertEquals("not a JPEG", 1, Photos.exifTurn(ByteArrayInputStream("not a picture".toByteArray())))
        assertEquals("cut short", 1, Photos.exifTurn(ByteArrayInputStream(jpeg(16, 8, 6, ByteOrder.BIG_ENDIAN).copyOf(12))))
    }

    @Test
    fun `every turn puts the corner where it belongs`() {
        // One dark pixel at the stored top left; where it stands once the picture is upright.
        val img = BufferedImage(4, 3, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 4) for (y in 0 until 3) img.setRGB(x, y, 0xFFFFFF)
        img.setRGB(0, 0, 0)
        val at = mapOf(1 to (0 to 0), 2 to (3 to 0), 3 to (3 to 2), 4 to (0 to 2), 5 to (0 to 0), 6 to (2 to 0), 7 to (2 to 3), 8 to (0 to 3))
        for ((turn, p) in at) {
            val out = Photos.turned(img, turn)
            assertEquals("turn $turn", if (turn >= 5) 3 to 4 else 4 to 3, out.width to out.height)
            assertEquals("turn $turn", 0, out.getRGB(p.first, p.second) and 0xFFFFFF)
        }
    }

    @Test
    fun `a photo is saved upright`() {
        val dir = Files.createTempDirectory("rk-turn").toFile()
        try {
            val source = File(dir, "bill.jpg").also { it.writeBytes(jpeg(64, 32, 6, ByteOrder.BIG_ENDIAN)) }
            val target = File(dir, "out/bill.jpg")
            assertTrue(Photos.save(source, target))
            val out = javax.imageio.ImageIO.read(target)
            assertEquals(32 to 64, out.width to out.height)
            // The stored left half (dark) is the top once it is turned a quarter to the right.
            assertTrue((out.getRGB(16, 8) and 0xFF) < 60 && (out.getRGB(16, 56) and 0xFF) > 200)
        } finally { dir.deleteRecursively() }
    }
}
