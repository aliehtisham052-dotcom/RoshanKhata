// Plan item 5B, batch B8, domain Q: F121 which seasons the Seasons page shows and when a season starts and ends, F125 the Rabi/Kharif season a ranking reads (the assistant's
// "this season"), which must start the same day as the season book's, and the countries that keep seasons at all. Plain Kotlin: no book, no Room.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.SeasonBook.Crop
import com.innovation313.roshankhata.data.SeasonBook.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SeasonRuleFiguresTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0, s: Int = 0, ms: Int = 0): Long =
        Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, h, min, s); set(Calendar.MILLISECOND, ms) }.timeInMillis

    /** By hand: Oct-Dec is Rabi of that year, Jan-Mar Rabi of the year before, Apr-Sep Kharif; the edges are the first moment of Oct and Apr. */
    @Test
    fun theSeasonOfAMomentIsDecidedAtTheFirstMomentOfAprilAndOctober() {
        assertEquals(Season(Crop.KHARIF, 2026), SeasonBook.seasonOf(at(2026, 9, 30, 23, 59, 59, 999), utc))
        assertEquals(Season(Crop.RABI, 2026), SeasonBook.seasonOf(at(2026, 10, 1), utc))
        assertEquals(Season(Crop.RABI, 2026), SeasonBook.seasonOf(at(2026, 12, 31, 23, 59, 59, 999), utc))
        assertEquals("January belongs to the Rabi sown the year before", Season(Crop.RABI, 2026), SeasonBook.seasonOf(at(2027, 1, 1), utc))
        assertEquals(Season(Crop.RABI, 2026), SeasonBook.seasonOf(at(2027, 3, 31, 23, 59, 59, 999), utc))
        assertEquals(Season(Crop.KHARIF, 2027), SeasonBook.seasonOf(at(2027, 4, 1), utc))
        assertEquals("a season starts on 1 October or 1 April", at(2026, 10, 1), SeasonBook.seasonStart(Season(Crop.RABI, 2026), utc))
        assertEquals(at(2027, 4, 1), SeasonBook.seasonStart(Season(Crop.KHARIF, 2027), utc))
        assertEquals("the harvest's window ends 31 May after a Rabi", at(2027, 5, 31, 23, 59, 59), SeasonBook.harvestEnd(Season(Crop.RABI, 2026), utc))
        assertEquals("and 30 November after a Kharif", at(2026, 11, 30, 23, 59, 59), SeasonBook.harvestEnd(Season(Crop.KHARIF, 2026), utc))
    }

    /** F121: the page shows the season running now and the one before it, whatever day of it. */
    @Test
    fun thePageShowsTheSeasonRunningAndTheOneBefore() {
        assertEquals(Season(Crop.KHARIF, 2026), SeasonBook.window(at(2026, 12, 15, 12), utc))
        assertEquals("in February the running season is Rabi 2026, the one before is Kharif 2026", Season(Crop.KHARIF, 2026), SeasonBook.window(at(2027, 2, 15, 12), utc))
        assertEquals("on 30 September the running one is Kharif 2026 and the one before is Rabi 2025", Season(Crop.RABI, 2025), SeasonBook.window(at(2026, 9, 30, 12), utc))
        assertEquals("on 1 October Rabi 2026 has begun and Kharif 2026 is the one before", Season(Crop.KHARIF, 2026), SeasonBook.window(at(2026, 10, 1), utc))
        assertEquals(2, SeasonBook.SHOWN_SEASONS)
    }

    /** F125: the assistant's "this season" begins the day the season book's does, in every month of two years, and is Rabi in the same months. */
    @Test
    fun theRankingsSeasonIsTheSeasonBooksSeason() {
        for (year in 2026..2027) for (month in 1..12) {
            for (probe in listOf(at(year, month, 1), at(year, month, 15, 13, 30), at(year, month, 28, 23, 59, 59, 999))) {
                val book = SeasonBook.seasonOf(probe, utc)
                val ranking = HudhudRanks.season(probe, utc)
                assertEquals("$year-$month: starts with the book's season", SeasonBook.seasonStart(book, utc), ranking.from)
                assertEquals("$year-$month: Rabi when the book says Rabi", book.crop == Crop.RABI, ranking.rabi)
                assertTrue("it reads up to the end of the day it was asked on", ranking.to > probe && ranking.to - probe <= 24L * 60 * 60 * 1000)
            }
        }
    }

    /** Only the countries that farm by Rabi and Kharif keep seasons: a shop elsewhere is never told one. */
    @Test
    fun onlyPakistanAndIndiaKeepSeasons() {
        assertEquals(listOf(ShopCountry.PAKISTAN, ShopCountry.INDIA), ShopCountry.entries.filter { it.seasons })
    }
}
