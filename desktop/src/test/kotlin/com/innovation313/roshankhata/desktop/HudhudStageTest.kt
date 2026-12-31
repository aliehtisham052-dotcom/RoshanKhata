package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.words.ProvideWords
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** The page of Hudhud's panel as it is drawn (31 Dec 2026): he stands under the card, the light turns gold while he looks, his shadow is on the ground. */
class HudhudStageTest {

    /** Where he stood while the page was up: once it closes he is told that he has no room. */
    private class Stood(val feetX: Float, val feetY: Float, val side: Float)

    private class Drawn(val px: PixelMap, val words: Rect, val chips: Rect, val foot: Rect, val him: Stood)

    /** The page [high] dp high, its words [words] dp; every part an empty box, so all that is drawn is the page and he. */
    private fun draw(high: Int, words: Int, busy: Boolean = false, dark: Boolean = false): Drawn {
        var at = Rect.Zero
        var row = Rect.Zero
        var foot = Rect.Zero
        lateinit var him: HudhudOnPage
        val card = AnswerCard(AnswerCard.Mood.CALM)
        val scene = ImageComposeScene(width = 560, height = high, density = Density(1f)) {
            DeskTheme(dark = dark) { ProvideWords(desktopWords(Locale.US)) {
                val light = rememberHudhudLight()
                him = rememberHudhudOnPage(busy, card, null, light)
                HudhudPage(
                    him, light, busy,
                    head = { Box(Modifier.fillMaxWidth().height(52.dp)) },
                    words = { Box(Modifier.fillMaxWidth().height(words.dp).onGloballyPositioned { at = it.boundsInRoot() }) },
                    chips = { Box(Modifier.fillMaxWidth().height(42.dp).onGloballyPositioned { row = it.boundsInRoot() }) },
                    foot = { Box(Modifier.fillMaxWidth().height(74.dp).onGloballyPositioned { foot = it.boundsInRoot() }) }
                )
            } }
        }
        try {
            scene.render(0)
            repeat(30) { n -> Thread.sleep(60); scene.render(100_000_000L + n * 60_000_000L) }
            return Drawn(scene.render(2_000_000_000L).toComposeImageBitmap().toPixelMap(), at, row, foot, Stood(him.feetX, him.feetY, him.side))
        } finally { scene.close() }
    }

    @Test
    fun `he stands under the card and over the chips, in the middle`() {
        for ((high, words) in listOf(760 to 120, 680 to 250, 560 to 230)) {
            val d = draw(high, words)
            val top = d.him.feetY - d.him.side * HudhudRoom.SOLE
            assertTrue("$high: he is there", d.him.side > 0f)
            assertTrue("$high: under the card", top >= d.words.bottom)
            assertTrue("$high: over the chips", d.him.feetY <= d.chips.top && d.chips.bottom <= d.foot.top)
            assertEquals(280f, d.him.feetX, 0.5f)
            // His green waistcoat, in the middle of his square: darker than any page or light.
            val chest = d.px[280, (top + d.him.side * 0.62f).toInt()]
            assertTrue("$high: he is drawn ($chest)", chest.red + chest.green + chest.blue < 1.8f)
        }
    }

    @Test
    fun `with no room he is gone and the page is bare`() {
        val d = draw(320, 300)
        assertEquals(0f, d.him.side)
        assertTrue("the words end over the chips", d.words.bottom <= d.chips.top)
        val left = d.px[20, 200]
        val middle = d.px[280, 200]
        assertEquals("no light and no bird", left.red, middle.red, 0.02f)
    }

    @Test
    fun `gold goes round him while he looks, by day and by night`() {
        for (dark in listOf(false, true)) {
            val rest = draw(760, 120, busy = false, dark = dark).px
            val looks = draw(760, 120, busy = true, dark = dark).px
            // Gold is far less blue than red; the most of it anywhere on the page.
            fun gold(p: PixelMap): Float = (190..480 step 10).maxOf { y -> (0..559 step 10).filter { it < 110 || it > 450 }.maxOf { x -> p[x, y].red - p[x, y].blue } }
            assertTrue("dark $dark: ${gold(looks)} over ${gold(rest)}", gold(looks) > gold(rest) + 0.04f)
        }
    }

    /** The owner's word of 31 Dec 2026: no Personal tab on the front; it is there only while his own questions are open. */
    @Test
    fun `the Personal tab is not on the front, and is reached from his settings`() {
        val pane = DeskSource.of("HudhudPane.kt")
        assertEquals("the tab is in one place", 1, Regex("""W\.hudhud_tab_personal\b""").findAll(pane).count())
        assertTrue("only while his own questions are open", Regex("""if \(his\) WrapRow \{\s*FluentPill\(word\(W\.hudhud_tab_ask\).*\s*FluentPill\(word\(W\.hudhud_tab_personal\)""").containsMatchIn(pane))
        assertTrue("and only where the owner keeps them", pane.contains("val his = personal && faith.showsPersonal"))
        assertTrue("closed when the panel opens", pane.contains("var personal by remember(env) { mutableStateOf(false) }"))
        assertTrue("his settings open them", pane.contains("if (faith.showsPersonal) FluentButton(word(W.hudhud_about), { personal = true; settings = false }"))
    }

    @Test
    fun `the settings hold what the panel's foot held, behind the same gates`() {
        val settings = DeskSource.part("HudhudPane.kt", "if (settings) Column(", "} else HudhudPage(")
        for (part in listOf("FaithChoice(faith, pickFaith)", "if (aliases != null && DeskAliases.mayTeach()) AliasListSection(", "LessOfHim { less -> Gates.need(Access.Permission.HUDHUD)"))
            assertTrue(part, settings.contains(part))
        val front = DeskSource.part("HudhudPane.kt", "} else HudhudPage(", "\n}\n")
        assertFalse("not on the front too", front.contains("AliasListSection(") || front.contains("LessOfHim"))
        assertTrue("Ctrl+Enter still sends", DeskSource.function("HudhudPane.kt", "fun RoundSend(").contains("answer?.add(read)"))
    }

    @Test
    fun `the panel's pictures are in the program and point the way of the page`() {
        for (icon in listOf("ic_hudhud_send", "ic_arrow_back", "ic_tune", "ic_close")) assertTrue(icon, TileIcons.xml(icon, dark = false)!!.contains("pathData"))
        assertTrue(MIRRORED_ICONS.containsAll(listOf("ic_hudhud_send", "ic_arrow_back")))
    }
}
