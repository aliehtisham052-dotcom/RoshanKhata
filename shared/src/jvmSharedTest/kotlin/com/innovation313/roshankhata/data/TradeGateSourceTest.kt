// Plan item 5B, batch B8, domain Q (what is shown by trade): the phone's gate (TradeFeatures) and the computer's (TradeKit, and the assistant's own on the computer)
// say the same: crop seasons, the spray advice and the inspector's details belong to the agri shop (the inspector's also to the medical one); seasons only where the
// country farms by Rabi and Kharif. The app and desktop files are not in this module, so this reads their sources, as PlatformsFailLoudSourceTest does.
// One repro is @Ignore'd (BC-1314): the computer reads a trade that was never chosen as agri; the phone does not (the owner's decision of 10 Nov 2026).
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
        assertTrue(text(kit).contains("val seasons: Boolean get() = key == \"AGRI\" && com.innovation313.roshankhata.data.ShopCountry.current.seasons"))
        assertTrue("the assistant on the computer asks the same two things", text(pane).contains("== \"AGRI\" && ShopCountry.current.seasons"))
    }

    @Test
    fun `the spray advice is the agri shop's and the inspector's details the agri and medical shops'`() {
        assertTrue(text(phone).contains("fun sprayAdvice(context: Context): Boolean = chosen(context) == Trade.AGRI"))
        assertTrue(text(kit).contains("val sprayAdvice: Boolean get() = key == \"AGRI\""))
        assertTrue(text(phone).contains("when (chosen(context)) { Trade.AGRI, Trade.MEDICAL -> true; else -> false }"))
        assertTrue(text(kit).contains("val inspector: Boolean get() = key == \"AGRI\" || key == \"MEDICAL\""))
    }

    /**
     * BC-1314. The phone reads a trade that was never chosen as no trade (no seasons, no spray advice: 10 Nov 2026, a friend's phone showed Rabi and Kharif on a shop that is
     * not agri). The computer's TradeKit.of and the assistant's seasons() still say "a book that never chose is AGRI, as on the phone" - which is no longer true of the phone.
     * The computer asks for the trade at the first opening, so the gap shows only until it is chosen (or for the assistant while that question is open).
     */
    @Ignore("BC-1314: the computer reads an unchosen trade as agri; the phone does not; fails today")
    @Test
    fun `a trade that was never chosen is no trade on the computer as on the phone`() {
        assertFalse(text(kit).contains("key = Trades.of(stored) ?: \"AGRI\""))
        assertFalse(text(pane).contains("(Trades.of(settings.tradeKey()) ?: \"AGRI\") == \"AGRI\""))
    }
}
