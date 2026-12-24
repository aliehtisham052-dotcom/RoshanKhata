package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.desktop.card.CardTemplates
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.math.abs

/**
 * The card the owner saves, sees and prints is one card (BC-3250): the print and the preview gave the design a larger
 * card instead of drawing it larger, so on paper every word was 57% of its size and a 0.62 inch QR did not scan.
 */
class CardPaperTest {
    private val shop = CardTemplates.CardData(
        name = "Demo Traders", type = "General store", owner = "Kamran Sample", phone = "0300 0000001", address = "Main Bazar, Sample Town",
        footer = "", whatsapp = "0300 0000001", email = "shop@example.com", web = "", tagline = "Home delivery", qrMessage = "Salam"
    )

    @Before fun fonts() {
        val tmp = Files.createTempDirectory("rk-card-paper").toFile()
        CardTemplates.init(Context(desktopWords(Locale.ENGLISH), FileShopSettings(File(tmp, "s.properties")), ProfileImages(tmp), false))
    }

    @Test fun `the preview and the paper are the saved picture, only sharper`() {
        for (t in CardTemplates.all) {
            val saved = CardDraw.image(t, shop)
            assertEquals(1200 to 700, saved.width to saved.height)
            val seen = CardDraw.preview(t, shop)
            assertEquals(1800 to 1050, seen.width to seen.height)
            assertTrue("${t.id}: the preview is not the saved card", apart(saved, seen, saved.width) < 6.0)
            val paper = CardDraw.paper(t, shop)
            assertEquals("3.5 x 2 inches, not stretched", 2100 to 1200, paper.width to paper.height)
            // The paper's card is 25 of 1225 px wider than the saved one; its words are the same size on the same lines.
            assertTrue("${t.id}: the printed card is not the card", apart(CardDraw.image(t, shop, across = CardDraw.PAPER_W), paper, CardDraw.PAPER_W) < 6.0)
        }
    }

    /** How far two drawings of one card are apart, in steps of 255, each brought to a coarse grid. */
    private fun apart(a: BufferedImage, b: BufferedImage, w: Int): Double {
        val gw = w / 25; val gh = 28
        fun grid(i: BufferedImage) = BufferedImage(gw, gh, BufferedImage.TYPE_INT_RGB).also { g ->
            for (y in 0 until gh) for (x in 0 until gw) {
                val x0 = x * i.width / gw; val x1 = (x + 1) * i.width / gw; val y0 = y * i.height / gh; val y1 = (y + 1) * i.height / gh
                var r = 0L; var gr = 0L; var bl = 0L
                for (yy in y0 until y1) for (xx in x0 until x1) { val c = i.getRGB(xx, yy); r += c shr 16 and 255; gr += c shr 8 and 255; bl += c and 255 }
                val n = (x1 - x0).toLong() * (y1 - y0)
                g.setRGB(x, y, ((r / n).toInt() shl 16) or ((gr / n).toInt() shl 8) or (bl / n).toInt())
            }
        }
        val p = grid(a); val q = grid(b)
        var most = 0.0
        for (y in 0 until gh) for (x in 0 until gw) {
            val c = p.getRGB(x, y); val d = q.getRGB(x, y)
            most += abs((c shr 8 and 255) - (d shr 8 and 255))
        }
        return most / (gw * gh)
    }
}
