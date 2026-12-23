package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.ProvideWords
import com.innovation313.roshankhata.words.desktopWords
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * The computer's pages with the text at 130% (the app's own Largest) and at twice its size, on the owner's shortest window (1093 x 535 dp; 22 Dec 2026,
 * the layout audit had no such picture): build/screen-proof/large-*.png. Two rules are checked by themselves: at the
 * normal size a dialog's foot is pixel for pixel the Row it was, and with large text every button is whole and in sight.
 * Made-up shop only.
 */
@OptIn(ExperimentalComposeUiApi::class)
class LargeTextProofTest {

    private val dir = File("build/screen-proof")
    private val now = ProofClock.now // BC-2642: the same time of day in every run

    @Before
    fun onWindows() {
        Assume.assumeTrue("screen proofs are drawn on Windows", System.getProperty("os.name").orEmpty().startsWith("Windows"))
        dir.mkdirs()
    }

    private fun draw(width: Int, height: Int, density: Density, lang: String = "en", waits: Int = 0, content: @Composable () -> Unit): ByteArray {
        val before = Locale.getDefault()
        val locale = Locale.forLanguageTag(lang).also { Locale.setDefault(it) }
        val rtl = com.innovation313.roshankhata.ui.BidiPort.isRtlLocale(locale)
        val words = desktopWords(locale)
        val scene = ImageComposeScene(width = width, height = height, density = density) {
            DeskTheme(dark = false) {
                ProvideWords(words) {
                    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        Box(Modifier.fillMaxSize().background(LocalRoshanColors.current.surface)) { content() }
                    }
                }
            }
        }
        try {
            scene.render(0); scene.render(16_000_000)
            repeat(waits) { n -> Thread.sleep(400); scene.render(250_000_000L + n * 100_000_000L) }
            scene.render(900_000_000L)
            return scene.render(1_500_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
        } finally {
            scene.close()
            Locale.setDefault(before)
        }
    }

    private fun keep(name: String, png: ByteArray) {
        val f = File(dir, "$name.png").also { it.writeBytes(png) }
        assertTrue("$name looks empty: ${f.length()}", f.length() > 6_000)
    }

    @Composable
    private fun threeButtons() {
        FluentButton("Cancel", {}, kind = ButtonKind.STANDARD)
        FluentButton("Delete one side", {}, kind = ButtonKind.DANGER)
        FluentButton("Save", {}, kind = ButtonKind.ACCENT, icon = "ic_check_plain")
    }

    @Test
    fun `at the normal size the foot is pixel for pixel the Row it was`() {
        val starts = listOf<(@Composable () -> Unit)?>(
            null,
            { FluentButton("Delete", {}, kind = ButtonKind.DANGER) },
            { Text("A title that is far too long for what the buttons leave of this dialog's own width", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        )
        for (lang in listOf("en", "ur")) for (scale in listOf(1f, 1.25f)) starts.forEachIndexed { n, start ->
            val pad = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)
            val was = draw(700, 120, Density(scale), lang) {
                Row(pad, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (start != null) Box(Modifier.weight(1f)) { start() } else androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    threeButtons()
                }
            }
            val now = draw(700, 120, Density(scale), lang) { ButtonBand(pad, start = start) { threeButtons() } }
            assertArrayEquals("start $n at $scale in $lang", was, now)
        }
    }

    @Test
    fun `at the normal size a row of buttons in a card, and a list row, are pixel for pixel the Row they were`() {
        for (lang in listOf("en", "ur")) for (scale in listOf(1f, 1.25f)) {
            val was = draw(700, 80, Density(scale), lang) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { threeButtons() } }
            assertArrayEquals("card $scale $lang", was, draw(700, 80, Density(scale), lang) { WrapRow { threeButtons() } })
            val pad = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            val row = draw(700, 80, Density(scale), lang) {
                Row(pad, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) { Text("Test Customer", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("S-000013", fontSize = 12.sp) }
                    Text("Rs 12,500", fontSize = 13.sp, maxLines = 1, softWrap = false)
                    threeButtons()
                }
            }
            assertArrayEquals("list $scale $lang", row, draw(700, 80, Density(scale), lang) {
                ButtonBand(pad, gap = 10.dp, start = { Column { Text("Test Customer", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("S-000013", fontSize = 12.sp) } }) {
                    Text("Rs 12,500", fontSize = 13.sp, maxLines = 1, softWrap = false)
                    threeButtons()
                }
            })
        }
    }

    @Test
    fun `with large text every button of a foot is whole and in sight`() {
        for (scale in listOf(1.3f, 1.5f, 2f)) {
            val boxes = mutableMapOf<Int, List<Float>>()
            val labels = listOf("Delete", "Cancel", "Open the invoice", "Print receipt", "Save the entry")
            draw(512, 400, Density(1f, scale)) {
                fun seen(i: Int) = Modifier.onGloballyPositioned { p ->
                    val at = p.positionInRoot()
                    boxes[i] = listOf(at.x, at.y, at.x + p.size.width, at.y + p.size.height)
                }
                ButtonBand(Modifier.fillMaxWidth(), start = { FluentButton(labels[0], {}, seen(0), kind = ButtonKind.DANGER) }) {
                    for (i in 1..4) FluentButton(labels[i], {}, seen(i))
                }
            }
            assertEquals("at $scale", 5, boxes.size)
            for ((i, b) in boxes) {
                assertTrue("$i is inside at $scale: $b", b[0] >= 0f && b[2] <= 512f && b[3] <= 400f)
                // Every letter is some width of its own: a squeezed button would be only its padding.
                assertTrue("$i is whole at $scale: $b", b[2] - b[0] > 28f + labels[i].length * 5f * scale)
            }
            val all = boxes.values.toList()
            for (i in all.indices) for (j in i + 1 until all.size) {
                val (p, q) = all[i] to all[j]
                assertTrue("two buttons on each other at $scale", p[2] <= q[0] || q[2] <= p[0] || p[3] <= q[1] || q[3] <= p[1])
            }
        }
    }

    @Test
    fun `the pages and dialogs that had no room draw with large text`() {
        val home = java.nio.file.Files.createTempDirectory("rk-proof-large").toFile()
        val db = com.innovation313.roshankhata.data.DesktopDatabase.open(home.resolve("khata.db"))
        val dao = db.khataDao()
        try {
            val ticket = com.innovation313.roshankhata.data.CounterDraft()
            kotlinx.coroutines.runBlocking {
                val a = dao.insertParty(com.innovation313.roshankhata.data.Party(name = "Muhammad Aslam", phone = "03000000001", isCustomer = true))
                val sup = dao.insertParty(com.innovation313.roshankhata.data.Party(name = "Sample Seeds Co.", phone = "03000000004", isCustomer = false))
                dao.insertCheque(com.innovation313.roshankhata.data.Cheque(partyId = a, amount = 1_250_000.0, isReceived = true, chequeNumber = "0048213", bankName = "HBL", dueDate = now + 86_400_000L))
                dao.insertCashEntry(com.innovation313.roshankhata.data.CashEntry(amount = 1_250_000.0, isIncome = true, category = "Counter sale", note = "Walk-in", timestamp = now - 3_600_000L))
                val conf = dao.insertProduct(com.innovation313.roshankhata.data.Product(name = "Confidor 250 ml", nameKey = "confidor 250 ml", normalisedName = "confidor 250 ml", category = "Pesticide", company = "Bayer", defaultUnit = "bottle", salePrice = 12500.0, creditPrice = 13500.0))
                dao.insertSupplierBill(
                    null, com.innovation313.roshankhata.data.SupplierBill(partyId = sup, billNumber = "SB-1042", billDate = now - 86_400_000L, totalAmount = 0.0),
                    listOf(com.innovation313.roshankhata.data.BillItem(billId = 0, productName = "Confidor 250 ml", batchNumber = "CF-2410", expiryDate = now + 18 * 86_400_000L, quantity = 24.0, unit = "bottle", rate = 700.0, productId = conf))
                )
                dao.productsOnce().first { it.id == conf }.let { ticket.add(it, 24.0, qty = 14.0) }
            }
            val parties = kotlinx.coroutines.runBlocking { dao.partiesWithBalanceOnce() }
            val words = desktopWords(Locale.ENGLISH)

            /** The rail beside [page] in the 1093 x 535 dp window. */
            fun page(name: String, section: Section, scale: Float, lang: String = "en", window: Pair<Int, Int> = 1366 to 669, dots: Float = 1.25f, page: @Composable () -> Unit) =
                keep("large-$name-${(scale * 100).toInt()}-$lang", draw(window.first, window.second, Density(dots, scale), lang, waits = 3) {
                    Row(Modifier.fillMaxSize().background(LocalRoshanColors.current.pageBg)) {
                        SectionRail(section, {})
                        val head = remember { PageHead() }
                        Column(Modifier.weight(1f)) {
                            AppHeader(
                                head = head, backupAt = now - 3 * 3_600_000L, backupOld = false,
                                onBackup = {}, onPhone = {}, alerts = 3, onAlerts = {}, menu = emptyList(), onAddParty = {}
                            )
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                CompositionLocalProvider(LocalPageHead provides head) { page() }
                            }
                        }
                    }
                })
            // The counter at the normal size too: a laptop's ticket gives the rate and the total more of its width.
            for (scale in listOf(1f, 1.3f, 2f)) page("counter", Section.COUNTER, scale) {
                CounterSalePane(dao, parties, words, rtl = false, shopName = "Al-Noor Agri Store", currency = "Rs", reload = 0, onChanged = {}, onReceipt = {}, keys = KeyActions(), draft = ticket)
            }
            // The smallest window the app allows (900 x 520), at the normal size: the ticket's names stand over their boxes.
            page("small-counter", Section.COUNTER, 1f, window = 900 to 488, dots = 1f) {
                CounterSalePane(dao, parties, words, rtl = false, shopName = "Al-Noor Agri Store", currency = "Rs", reload = 0, onChanged = {}, onReceipt = {}, keys = KeyActions(), draft = ticket)
            }
            page("small-products", Section.PRODUCTS, 1f, window = 900 to 488, dots = 1f) { ProductsPane(dao, words) }
            for (scale in listOf(1.3f, 2f)) {
                page("cashbook", Section.CASHBOOK, scale) { CashbookPane(dao, home) }
                page("cheques", Section.CHEQUES, scale) { ChequesPane(dao, parties, words, home) {} }
                page("bills", Section.BILLS, scale) { BillsPane(dao, parties, words, home) {} }
                page("products", Section.PRODUCTS, scale) { ProductsPane(dao, words) }
                page("stock", Section.STOCK, scale) { InventoryPane(dao, words, reload = 0) {} }
                page("ratelist", Section.RATES, scale) { RateListPane(dao, words, rtl = false, shopName = "Al-Noor Agri Store") }

                for (lang in listOf("en", "ur", "in")) {
                    val tag = "${(scale * 100).toInt()}-$lang"
                    val d = Density(1.25f, scale)
                    keep("large-dialog-entry-$tag", draw(750, 629, d, lang, waits = 2) {
                        EntryEditor(
                            partyId = parties.first().id, partyName = "Muhammad Aslam", isGiven = true, existing = null,
                            onSave = {}, onCancel = {}, onDelete = {}, onPrint = {}, isCustomer = true, dao = dao
                        )
                    })
                    keep("large-dialog-tour-$tag", draw(775, 525, d, lang) { TourWindowContent(onDone = {}) })
                    keep("large-dialog-lock-$tag", draw(650, 575, d, lang) { AppLockSettings(AppPrefs(home.resolve("app.properties"))) {} })
                    keep("large-lockscreen-$tag", draw(1366, 669, d, lang) { LockScreen(AppPrefs(home.resolve("app.properties"))) {} })
                }
            }
        } finally {
            db.close()
            home.deleteRecursively()
        }
    }
}
