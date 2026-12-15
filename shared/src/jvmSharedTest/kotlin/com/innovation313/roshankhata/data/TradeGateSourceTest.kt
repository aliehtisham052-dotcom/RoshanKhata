// Plan item 5B, batch B8, domain Q (what is shown by trade): the phone's gate (TradeFeatures) and the computer's (TradeKit, and the assistant's own on the computer)
// say the same: crop seasons, the spray advice and the inspector's details belong to the agri shop (the inspector's also to the medical one); seasons only where the
// country farms by Rabi and Kharif. The app and desktop files are not in this module, so this reads their sources, as PlatformsFailLoudSourceTest does.
// BC-1314 (fixed 15 Dec 2026, batch F2): the computer's screens read a trade that was never chosen as no trade, as the phone does (the owner's decision of
// 10 Nov 2026). One repro is @Ignore'd (BC-1330): the computer's assistant (HudhudPane, frozen for a training run) still reads it as agri.
package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import java.io.File

class TradeGateSourceTest {

    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "app/src/main/java").isDirectory && File(it, "desktop/src/main/kotlin").isDirectory }

    private fun text(rel: String) = File(root, rel).readText().replace("\r\n", "\n")

    private val phone = "app/src/main/java/com/innovation313/roshankhata/data/TradeFeatures.kt"
    private val kit = "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/TradeKit.kt"
    private val pane = "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/HudhudPane.kt"

    @Test
    fun `seasons are an agri shop's in a country that has them, on the phone and on the computer`() {
        assertTrue(text(phone).contains("fun seasons(context: Context): Boolean = chosen(context) == Trade.AGRI && ShopCountry.current.seasons"))
        assertTrue(text(kit).contains("val seasons: Boolean get() = chosen == \"AGRI\" && com.innovation313.roshankhata.data.ShopCountry.current.seasons"))
        assertTrue("the assistant on the computer asks the same two things", text(pane).contains("== \"AGRI\" && ShopCountry.current.seasons"))
    }

    @Test
    fun `the spray advice is the agri shop's and the inspector's details the agri and medical shops'`() {
        assertTrue(text(phone).contains("fun sprayAdvice(context: Context): Boolean = chosen(context) == Trade.AGRI"))
        assertTrue(text(kit).contains("val sprayAdvice: Boolean get() = chosen == \"AGRI\""))
        assertTrue(text(phone).contains("when (chosen(context)) { Trade.AGRI, Trade.MEDICAL -> true; else -> false }"))
        assertTrue(text(kit).contains("val inspector: Boolean get() = chosen == \"AGRI\" || chosen == \"MEDICAL\""))
    }

    /**
     * BC-1314 (fixed 15 Dec 2026, batch F2). The phone reads a trade that was never chosen as no trade (no seasons, no spray advice, no inspector's details:
     * 10 Nov 2026, a friend's phone showed Rabi and Kharif on a shop that is not agri). The computer's TradeKit now keeps two things apart, as the phone does:
     * the words of a trade (`key`, agri for a book that never chose, as Trade.current) and the trade the owner chose (`chosen`, null until he picks one),
     * and every gate asks `chosen`. The register's style is the chosen trade's too (the phone's RegisterStyle.of(BusinessProfile.trade), PLAIN when none).
     * Invented: a new book, trade not yet chosen: no Seasons section, no season row, no spray advice and a plain register, on the phone and the computer.
     */
    @Test
    fun `a trade that was never chosen is no trade on the computer's screens as on the phone`() {
        val kitText = text(kit)
        assertTrue(kitText.contains("chosen = Trades.of(stored),"))
        assertFalse("no gate reads the words' key", Regex("""val (seasons|sprayAdvice|inspector): Boolean get\(\) = key ==""").containsMatchIn(kitText))
        assertTrue(text(phone).contains("private fun chosen(context: Context): Trade? = BusinessProfile.trade(context)"))
        for (pane in listOf("RegisterPane.kt", "StockPane.kt")) {
            val src = text("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/$pane")
            assertTrue("$pane: the register's style is the chosen trade's", src.contains("RegisterStyle.of(LocalTrade.current.chosen)"))
            assertFalse(pane, src.contains("RegisterStyle.of(LocalTrade.current.key)"))
        }
    }

    /**
     * BC-1330 (OPEN, found 15 Dec 2026 in batch F2). The computer's assistant asks its own copy of the gate (HudhudPane.seasons and tradeLabel), which still
     * reads a trade never chosen as agri; HudhudPane is frozen for a training run, so the fix waits: `Trades.of(settings.tradeKey()) == "AGRI"` without
     * the `?: "AGRI"`. Invented: a new book, trade not yet chosen: the computer's screens show no season, its assistant tells the season on an entry.
     */
    @Ignore("BC-1330: HudhudPane.seasons() still reads a trade never chosen as agri; the engine is frozen for a training run")
    @Test
    fun `the computer's assistant reads a trade never chosen as no trade`() {
        assertFalse(text(pane).contains("(Trades.of(settings.tradeKey()) ?: \"AGRI\") == \"AGRI\""))
    }
}
