package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.innovation313.roshankhata.data.HudhudMoments
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.words.ProvideWords
import com.innovation313.roshankhata.words.desktopWords
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale

/** Where Hudhud comes by himself on the computer (31 Dec 2026): how often, where, and where never. Names are invented. */
class HudhudGuestTest {
    private lateinit var dir: File

    @Before
    fun open() { dir = Files.createTempDirectory("rk-hudhud-guest").toFile() }

    @After
    fun close() {
        DeskGuests.attach(null)
        dir.deleteRecursively()
    }

    private fun prefs() = AppPrefs(File(dir, "app.properties"))

    @Test
    fun `he comes nowhere before a settings file is there`() {
        DeskGuests.attach(null)
        for (p in HudhudMoments.Place.entries) assertFalse(p.name, DeskGuests.comes(p))
    }

    @Test
    fun `a daily place is come to once a day, and the file remembers it`() {
        DeskGuests.attach(prefs())
        assertTrue(DeskGuests.comes(HudhudMoments.Place.MORNING))
        DeskGuests.came(HudhudMoments.Place.MORNING)
        assertFalse(DeskGuests.comes(HudhudMoments.Place.MORNING))
        assertTrue("another place has its own day", DeskGuests.comes(HudhudMoments.Place.DUE))
        DeskGuests.attach(prefs())
        assertFalse("after a restart too", DeskGuests.comes(HudhudMoments.Place.MORNING))
        DeskGuests.came(HudhudMoments.Place.BACKUP)
        assertTrue("one that is not daily is not counted", DeskGuests.comes(HudhudMoments.Place.BACKUP))
    }

    @Test
    fun `less of him leaves only the places he is part of, and is kept`() {
        DeskGuests.attach(prefs())
        DeskGuests.showLess(true)
        DeskGuests.attach(prefs())
        assertTrue(DeskGuests.less)
        for (p in HudhudMoments.Place.entries) assertEquals(p.name, p.stays, DeskGuests.comes(p))
    }

    @Test
    fun `an account is cleared only by the payment just written, for the customer who paid`() {
        fun who(id: Long, customer: Boolean, balance: Double) = PartyWithBalance(id, "Test Customer", null, customer, null, balance, 0L)
        val visits = DeskVisits()
        assertFalse("nobody paid", visits.cleared(who(1, true, 0.0)))
        visits.paid = 1L to Money.minor(500.0)
        assertTrue(visits.cleared(who(1, true, 0.0)))
        assertFalse("something is left", visits.cleared(who(1, true, 200.0)))
        assertFalse("another customer", visits.cleared(who(2, true, 0.0)))
        assertFalse("a supplier", visits.cleared(who(1, false, 0.0)))
        visits.paid = 1L to 0L
        assertFalse("nothing was owed", visits.cleared(who(1, true, 0.0)))
    }

    @Test
    fun `he stands at the start side, in both directions`() {
        DeskGuests.attach(prefs())
        for (rtl in listOf(false, true)) {
            val scene = ImageComposeScene(width = 600, height = 160, density = Density(1f)) {
                DeskTheme(dark = false) { ProvideWords(desktopWords(Locale.US)) {
                    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        Box(Modifier.fillMaxSize().background(Color.White)) { HudhudGuest(HudhudMoments.Place.HELP) }
                    }
                } }
            }
            try {
                scene.render(0)
                repeat(5) { n -> Thread.sleep(200); scene.render(200_000_000L + n * 100_000_000L) }
                val px = scene.render(900_000_000L).toComposeImageBitmap().toPixelMap()
                val inked = (0 until px.width).filter { x -> (0 until px.height).any { y -> px[x, y] != Color.White } }
                assertTrue("he is drawn (rtl $rtl)", inked.size > 20)
                if (rtl) assertTrue("${inked.first()}", inked.first() >= 600 - GUEST_DP - 24) else assertTrue("${inked.last()}", inked.last() <= GUEST_DP + 24)
            } finally { scene.close() }
        }
    }

    @Test
    fun `every place is on its page, and none is on a form, a bill, a lock or a print`() {
        val at = mapOf(
            "Fluent.kt" to listOf("EMPTY", "BACKUP"), "KhataCustomer.kt" to listOf("CLEARED"), "HudhudGuest.kt" to listOf("MORNING", "DUE", "GUIDE"),
            "ChequesPane.kt" to listOf("DUE"), "RecordsPanes.kt" to listOf("DUE"), "RestoreSteps.kt" to listOf("BACKUP"), "HelpPane.kt" to listOf("HELP")
        )
        for ((file, places) in at) for (p in places) assertTrue("$file: $p", DeskSource.of(file).contains("HudhudMoments.Place.$p"))
        val home = File(DeskSource.module, "src/main/kotlin")
        val found = home.walkTopDown().filter { it.name.endsWith(".kt") && it.readText().contains("HudhudGuest(") }.map { it.name }.toSet()
        assertEquals("a new place is weighed first (HudhudMoments)", at.keys, found)
        // The row is shown only when no entry form opens with it, and a backup is nodded at only when it ended well.
        val main = DeskSource.of("Main.kt")
        assertTrue(main.contains("visits.guide = if (form == null) id else null"))
        assertTrue(main.contains("guest = said.ok)"))
        assertTrue(DeskSource.of("RestoreSteps.kt").contains("run.states.all { it == RestoreRun.State.DONE }"))
    }

    @Test
    fun `his lines are short and hold no figure, in all nine languages`() {
        for (tag in listOf("en", "ur", "ur-Latn", "sd", "ar", "fa", "hi", "bn", "in")) {
            val words = desktopWords(Locale.forLanguageTag(tag))
            for (k in listOf("hud_desk_morning", "hud_desk_due", "hud_desk_cleared")) {
                val said = words.textRaw(k)
                assertTrue("$tag $k: $said", said.length in 5..70)
                assertFalse("$tag $k: $said", said.any { it.isDigit() || it == '%' })
            }
        }
    }
}
