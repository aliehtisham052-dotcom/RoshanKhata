package com.innovation313.roshankhata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.RateList
import com.innovation313.roshankhata.data.Trade
import com.innovation313.roshankhata.ui.LogoDesigns
import com.innovation313.roshankhata.ui.RateListImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * A shop's Urdu name stands in its own room on every made logo (BC-2881, 23 Dec 2026): in Nastaliq it was drawn over the
 * trade's picture and into the gold ring. The same logo is drawn with the name and with a name of one full stop, and where
 * the picture and the ring are the two must be the same, pixel by pixel. Invented names.
 */
@RunWith(AndroidJUnit4::class)
class LogoInkOnDeviceTest {

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun aTallNameKeepsOffThePictureAndTheRing() {
        val out = ArrayList<String>()
        // The picture's box and, for the round designs, the radius from which the ring begins, in thousandths.
        val rooms = mapOf(
            LogoDesigns.Style.RING to Triple(300, 115, 430f), LogoDesigns.Style.OUTLINE to Triple(310, 115, 445f),
            LogoDesigns.Style.SHIELD to Triple(330, 110, 0f), LogoDesigns.Style.URDU to Triple(0, 0, 430f)
        )
        for (name in NAMES) for ((style, room) in rooms) {
            val (cy, half, ring) = room
            val with = LogoDesigns.draw(context, spec(context, style, name), 500)
            val without = LogoDesigns.draw(context, spec(context, style, "."), 500)
            var touched = 0
            for (y in 0 until 500) for (x in 0 until 500) {
                val dx = x * 2 - 500f
                val inPicture = half > 0 && kotlin.math.abs(dx) < half && kotlin.math.abs(y * 2 - cy) < half
                val inRing = ring > 0f && dx * dx + (y * 2 - 500f) * (y * 2 - 500f) > ring * ring
                if ((inPicture || inRing) && with.getPixel(x, y) != without.getPixel(x, y)) touched++
            }
            if (touched > 0) out += "$style [$name]: $touched points"
        }
        assertTrue(out.joinToString("\n"), out.isEmpty())
    }

    @Test
    fun pricesReadRightToLeftEndUnderEachOther() {
        val page = prices(context)
        // Under the head, in the left column: where each row's ink ends.
        val ends = ArrayList<Int>()
        var y = page.height / 2
        var inRow = false
        var end = 0
        while (y < page.height - 100) {
            val last = (56 until 330).lastOrNull { x -> Color.luminance(page.getPixel(x, y)) < 0.03f }
            if (last != null) { inRow = true; end = maxOf(end, last) } else if (inRow) { ends += end; end = 0; inRow = false }
            y++
        }
        assertTrue("$ends", ends.size >= 2)
        assertTrue("the last digits stand apart: $ends", ends.max() - ends.min() <= 6)
    }

    companion object {
        private val NAMES = listOf("گجر ٹریکٹر گیلری", "النور ایگری اسٹور", "کھگہ گھی مرچ ایجنسی", "علی کمپنی")

        private fun spec(c: Context, style: LogoDesigns.Style, urdu: String) = LogoDesigns.Spec(
            style, LogoDesigns.palettes(c, Trade.AGRI)[0], LogoDesigns.Show.URDU, "Sample Traders", urdu, c.getString(Trade.AGRI.exampleRes), Trade.AGRI
        )

        /** Every design with two tall Urdu names, and the two-line designs with a name kept in Urdu alone. */
        fun sheet(c: Context): Bitmap {
            val made = NAMES.take(2).flatMap { n -> LogoDesigns.Style.values().map { LogoDesigns.draw(c, spec(c, it, n), 260) } } +
                LogoDesigns.Style.values().filter { it != LogoDesigns.Style.URDU }.map {
                    LogoDesigns.draw(c, spec(c, it, NAMES[0]).copy(name = NAMES[0], show = LogoDesigns.Show.NAME), 260)
                }
            val sheet = Bitmap.createBitmap(4 * 270, (made.size + 3) / 4 * 270, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet).apply { drawColor(Color.LTGRAY) }
            made.forEachIndexed { i, b -> canvas.drawBitmap(b, i % 4 * 270f + 5, i / 4 * 270f + 5, null) }
            return sheet
        }

        /** The price list of a made-up shop in Urdu. */
        fun prices(c: Context): Bitmap {
            val config = android.content.res.Configuration(c.resources.configuration).apply { setLocale(Locale.forLanguageTag("ur")) }
            val urdu = c.createConfigurationContext(config)
            val rows = listOf(12_800.0, 950.0, 46_500.0, 75.0).mapIndexed { i, p ->
                RateList.Row(i + 1L, if (i % 2 == 0) "ڈی اے پی" else "Sample Spray", null, "bag", p, null)
            }
            val plan = RateListImage.plan(urdu, RateListImage.Input(NAMES[1], "0300 1234567", null, urdu.getString(R.string.rate_list_title), "23", rows,
                RateList.Columns(cash = true, credit = false), false, null))
            assertEquals(1, plan.pages.size)
            return RateListImage.draw(plan, 0)
        }
    }
}
