package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.layout
import com.innovation313.roshankhata.screens.RoshanPalette
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The rail's groups (Marhala 2, the owner's mockup of 25 Oct 2026): Home on its
 * own, Every day and Sales & stock always open, then Reports, Tools and More
 * folded ([folds]) behind one row each — their picture ([icon] on [tile], painted
 * in [ink] when it is one of the phone's one-colour glyphs), name and count.
 */
enum class Group(val word: String, val folds: Boolean = false, val icon: String? = null, val tile: String? = null, val ink: String? = null) {
    HOME(W.nav_home),
    DAILY(W.home_sec_daily),
    SALES(W.rail_sales_stock),
    REPORTS(W.rail_reports, folds = true, icon = "ic_pdf_doc", tile = "tile_insights_bg", ink = "fi_blue_b"),
    TOOLS(W.home_section_tools, folds = true, icon = "ic_tune", tile = "tile_card_bg", ink = "fi_violet_b"),
    MORE(W.more_options, folds = true, icon = "ic_tile_settings", tile = "tile_settings_bg")
}

/**
 * The parts of the book the computer has, in the rail's order (the owner's mockup of 25 Oct 2026).
 * [icon] and [tile]: the phone's picture for the place and the tint behind it — its two-tone Home tile
 * where it has one, else one of its one-colour glyphs painted in [ink] (the tile's own hue), so no two
 * places wear the same picture (25 Oct 2026, the audit: eleven shared one).
 */
enum class Section(val word: String, val icon: String, val tile: String, val group: Group, val ink: String? = null) {
    HOME(W.nav_home, "ic_menu_home", "tile_khata_bg", Group.HOME),
    KHATA(W.nav_khata, "ic_tile_khata", "tile_khata_bg", Group.DAILY),
    CASHBOOK(W.nav_cashbook, "ic_tile_cashbook", "tile_cashbook_bg", Group.DAILY),
    CHEQUES(W.nav_cheques, "ic_tile_cheques", "tile_cheques_bg", Group.DAILY),
    BILLS(W.supplier_bills, "ic_tile_bills", "tile_bills_bg", Group.DAILY),
    FOLLOWUP(W.followup_title, "ic_tile_followup", "tile_followup_bg", Group.DAILY),
    PLANS(W.nav_plans, "ic_tile_plans", "tile_plans_bg", Group.DAILY),
    COUNTER(W.pos_title, "ic_qr_scan", "tile_cashbook_bg", Group.SALES, ink = "fi_green_b"),
    PRODUCTS(W.tile_products, "ic_tile_products", "tile_bills_bg", Group.SALES),
    RATES(W.rate_list_title, "ic_tile_price_list", "tile_calc_bg", Group.SALES),
    BUY_RATES(W.sr_title, "ic_tile_supplier_rates", "tile_zakat_bg", Group.SALES),
    INVENTORY(W.inventory_title, "ic_feature_stock", "tile_stock_bg", Group.SALES, ink = "fi_orange_b"),
    EXPIRY(W.tile_expiry, "ic_tile_expiring", "tile_stock_bg", Group.SALES),
    STOCK(W.inspector_title, "ic_register_stock", "tile_backup_bg", Group.SALES, ink = "fi_teal_b"),
    ORDERS(W.po_title, "ic_truck", "tile_bills_bg", Group.SALES, ink = "fi_gold_b"),
    // Work taken in, for the trades that mend and stitch (schema 47): TradeKit.shows hides it from the others.
    JOBS(W.tool_jobs, "ic_tile_jobs", "tile_stock_bg", Group.SALES),
    // Documents since 29 Oct 2026 (schema 40): the invoice and the four documents before it, under the invoice tile.
    INVOICES(W.documents_title, "ic_tile_invoice", "tile_invoice_bg", Group.SALES),
    REPORT(W.ledger_report_title, "ic_list_all", "tile_khata_bg", Group.REPORTS, ink = "fi_green_b"),
    REGISTER(W.register_title, "ic_register_sales", "tile_invoice_bg", Group.REPORTS, ink = "fi_pink_b"),
    SALES(W.sales_report_title, "ic_tile_sales", "tile_insights_bg", Group.REPORTS),
    INSIGHTS(W.insights_title, "ic_tile_insights", "tile_insights_bg", Group.REPORTS),
    AGING(W.aging_title, "ic_calendar", "tile_followup_bg", Group.REPORTS, ink = "fi_green_b"),
    CASHFLOW(W.cf_title, "ic_tile_cashflow", "tile_insights_bg", Group.REPORTS),
    CALC(W.calculator, "ic_tile_calc", "tile_calc_bg", Group.TOOLS),
    ZAKAT(W.tile_zakat, "ic_tile_zakat", "tile_zakat_bg", Group.TOOLS),
    CARD(W.biz_card, "ic_tile_card", "tile_card_bg", Group.TOOLS),
    POSTER(W.poster_title, "ic_tile_poster", "tile_plans_bg", Group.TOOLS),
    STAFF(W.staff_title, "ic_people", "tile_card_bg", Group.MORE, ink = "fi_violet_b"),
    SCHEMES(W.schemes_title, "ic_seal_stamp", "tile_zakat_bg", Group.MORE, ink = "fi_gold_b"),
    SEASONS(W.season_title, "ic_tile_season", "tile_plans_bg", Group.MORE),
    DUPLICATES(W.duplicate_customers, "ic_menu_duplicate", "tile_card_bg", Group.MORE),
    DAILY(W.snapshots_title, "ic_tile_backup", "tile_backup_bg", Group.MORE),
    AUDIT(W.audit_title, "ic_shield_check", "tile_cheques_bg", Group.MORE, ink = "fi_teal_b"),
    HELP(W.help_support, "ic_menu_help", "tile_insights_bg", Group.MORE),
    SHOP(W.business_profile, "ic_storefront", "tile_settings_bg", Group.MORE, ink = "fi_green_b")
}

/**
 * Pages that do one job, shown as one page with tabs (Marhala 3, the audit's table: "pages that do each
 * other's work"; the rail went from 34 rows to 25). The first of each list is the page the rail names
 * and opens; the others are its tabs and leave the rail. A tab is still a Section of its own, so the bell,
 * Home and the gates reach it as before: opening one shows its page with that tab chosen.
 */
object PageTabs {
    private val groups: List<List<Section>> = listOf(
        listOf(Section.BILLS, Section.BUY_RATES, Section.SCHEMES),
        listOf(Section.FOLLOWUP, Section.AGING),
        listOf(Section.PRODUCTS, Section.RATES),
        listOf(Section.INVENTORY, Section.EXPIRY, Section.STOCK),
        listOf(Section.SALES, Section.INSIGHTS),
        listOf(Section.REPORT, Section.REGISTER),
        listOf(Section.STAFF, Section.AUDIT)
    )

    /** The page that holds [s]: its first tab, or [s] itself when it stands alone. */
    fun hostOf(s: Section): Section = groups.firstOrNull { s in it }?.first() ?: s

    /** The tabs of the page that holds [s], in order (one item when it stands alone). */
    fun of(s: Section): List<Section> = groups.firstOrNull { s in it } ?: listOf(s)

    /** True when [s] has a row of its own in the rail. */
    fun inRail(s: Section): Boolean = hostOf(s) == s

    /** What the rail calls the page that [host] opens: the merged pages by what they hold now. */
    fun railWord(host: Section): String = when (host) {
        Section.PRODUCTS -> W.rail_products_prices
        Section.INVENTORY -> W.rail_stock_expiry
        else -> host.word
    }
}

/** The tabs of a merged page above it, as pills; the open one chosen. Nothing for a page that stands alone. */
@Composable
fun PageTabRow(current: Section, onPick: (Section) -> Unit) {
    val trade = LocalTrade.current
    val tabs = PageTabs.of(current).filter { trade.shows(it) }
    if (tabs.size < 2) return
    PillRow(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp)) {
        tabs.forEach { t -> FluentPill(word(t.word), t == current) { if (t != current) onPick(t) } }
    }
}

/** True when the app is drawn dark: the owner's Theme choice, not only the computer's. */
@Composable
fun isDark(): Boolean = LocalRoshanColors.current.pageBg == RoshanPalette.dark.pageBg

/**
 * The computer's few colours beyond the shared palette (the mockup of 20 Oct):
 * card edges, the open row's fill, the Home balance card. Light and dark, as
 * the phone's values and values-night.
 */
object Look {
    /** Dividers and card edges: quiet on purpose, they only group (no contrast rule for decoration). */
    val line: Color @Composable get() = if (isDark()) Color(0xFF2E3431) else Color(0xFFDDEDDB)
    /**
     * The edge of something to click (a pill, an outlined button): at least 3:1 on the
     * page, the card and the rail (WCAG 1.4.11; 1.28:1 before 1.8.3). LookContrastTest holds it.
     */
    val edge: Color @Composable get() = if (isDark()) LookPalette.EDGE_DARK else LookPalette.EDGE_LIGHT
    /** A chosen pill's fill and its words: the phone's deep green by day; by night the light green, 8.9:1 on the card. */
    val pickedFill: Color @Composable get() = LookPalette.PICKED
    val onPicked: Color @Composable get() = LookPalette.ON_PICKED_DARK
    /** What a hovered control is washed with (Motion.kt's [press]). */
    val hover: Color @Composable get() = if (isDark()) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
    /** The open section and the chosen row (brand_green_soft, day and night). */
    val chosen: Color @Composable get() = if (isDark()) LookPalette.ACCENT_TINT_DARK else Color(0xFFD6F5D4)
    val rail: Color @Composable get() = if (isDark()) LookPalette.RAIL_DARK else LookPalette.RAIL_LIGHT
    /** The rail's edge against the page (the mockup's pale green line). */
    val railEdge: Color @Composable get() = if (isDark()) Color(0xFF26302A) else Color(0xFFCFE6CC)
    /** The rail's group names: a dark olive by day, a pale green by night (6.5:1 and 9:1 on the rail). */
    val groupText: Color @Composable get() = if (isDark()) LookPalette.GROUP_TEXT_DARK else LookPalette.GROUP_TEXT_LIGHT
    /** The Net balance card: brand_green_dark with the gold label, as on the phone. */
    val hero = Color(0xFF06180D)
    val heroLabel = Color(0xFFE9C46A)
    val gold = Color(0xFFD4A02A)
    /** The phone's gold edge round its chosen and primary controls (the approved mockup of 25 Oct 2026). */
    val goldEdge = Color(0xFFF3C552)

    // ---- Surfaces: the phone's own (25 Oct 2026, the owner's chosen mockup; RoshanPalette's page and card) ----
    /** The page behind everything: the phone's warm off-white by day. */
    val base: Color @Composable get() = if (isDark()) Color(0xFF121513) else Color(0xFFF0FDEF)
    /** A card or dialog (layer). */
    val layer: Color @Composable get() = if (isDark()) Color(0xFF1E2220) else Color(0xFFFFFFFF)
    /** The content area behind the cards: the page colour, as on the phone. */
    val layerAlt: Color @Composable get() = if (isDark()) Color(0xFF171A18) else Color(0xFFF0FDEF)
    /** A quiet fill: an unchosen pill, a table's header row. */
    val subtle: Color @Composable get() = if (isDark()) Color(0xFF2A2F2C) else Color(0xFFE3F4E1)
    /** A text box's fill. */
    val control: Color @Composable get() = if (isDark()) Color(0xFF232825) else Color(0xFFFFFFFF)
    /** A card's 1 px edge (decoration, under the contrast rule's floor on purpose). */
    val strokeCard: Color @Composable get() = if (isDark()) Color(0xFF2E3431) else Color(0xFFD3E6D1)
    /** The accent: the phone's deep green by day, the light green by night. */
    /** The chosen green (2 Jan 2027, the owner's pick): a fill with dark words, never text and never a figure of money. */
    val action: Color @Composable get() = LocalRoshanColors.current.action
    val onAction: Color @Composable get() = LocalRoshanColors.current.onAction
    val actionEdge: Color @Composable get() = LocalRoshanColors.current.actionEdge
    val accent: Color @Composable get() = if (isDark()) Color(0xFF7FD1A3) else Color(0xFF1B5E3A)
    val onAccent: Color @Composable get() = if (isDark()) Color(0xFF0B2A1A) else Color.White
    /** The keyboard ring's inner line, seen on an accent fill: gold by day, the dark ink on the night's light green. */
    val ringOnFill: Color @Composable get() = if (isDark()) LookPalette.ON_PICKED_DARK else goldEdge
    /** Tints behind an icon or a figure: green, red (will get), blue (will give), amber (a warning). */
    val accentTint: Color @Composable get() = if (isDark()) LookPalette.ACCENT_TINT_DARK else Color(0xFFD6F5D4)
    val getTint: Color @Composable get() = if (isDark()) Color(0xFF3A2824) else Color(0xFFFBEAE6)
    val giveTint: Color @Composable get() = if (isDark()) LookPalette.GIVE_TINT_DARK else Color(0xFFE8EDF2)
    val warnTint: Color @Composable get() = if (isDark()) LookPalette.WARN_TINT_DARK else Color(0xFFF3EEDD)
    /** The blue of "you will give" on the mockups (RoshanPalette's iOwe is a teal; the figures keep that, the tints use this). */
    val give: Color @Composable get() = if (isDark()) Color(0xFF7CC9D8) else Color(0xFF0F6CBD)
    /**
     * "I gave" and "I got" (and the cashbook's Money in / out), under white words: the phone's red and green by day; by
     * night the same two hues lighter, for the dark ones sank into the dark card (the owner's yes, 23 Dec 2026).
     */
    val gaveFill: Color @Composable get() = if (isDark()) LookPalette.GAVE_FILL_DARK else LocalRoshanColors.current.gaveFill
    val gotFill: Color @Composable get() = if (isDark()) LookPalette.GOT_FILL_DARK else LocalRoshanColors.current.brandGreen
    val warn: Color @Composable get() = if (isDark()) Color(0xFFF2C66D) else Color(0xFF7A5C10)

    // The mockup's tool and face colours (Marhala 4, 25 Oct 2026: the Khata page's tool buttons and the parties'
    // initials), each an ink on its own tint, day and night; LookContrastTest measures every pair (4.5:1).
    val tabTrack: Color @Composable get() = if (isDark()) Color(0xFF222826) else Color(0xFFD9F2D7)
    val violet: Color @Composable get() = if (isDark()) LookPalette.VIOLET_DARK else LookPalette.VIOLET_LIGHT
    val violetTint: Color @Composable get() = if (isDark()) LookPalette.VIOLET_TINT_DARK else LookPalette.VIOLET_TINT_LIGHT
    val slate: Color @Composable get() = if (isDark()) LookPalette.SLATE_DARK else LookPalette.SLATE_LIGHT
    val slateTint: Color @Composable get() = if (isDark()) LookPalette.SLATE_TINT_DARK else LookPalette.SLATE_TINT_LIGHT
    val clay: Color @Composable get() = if (isDark()) LookPalette.CLAY_DARK else LookPalette.CLAY_LIGHT
    val clayTint: Color @Composable get() = if (isDark()) LookPalette.CLAY_TINT_DARK else LookPalette.CLAY_TINT_LIGHT
    val leaf: Color @Composable get() = if (isDark()) LookPalette.LEAF_DARK else LookPalette.LEAF_LIGHT
    val leafTint: Color @Composable get() = if (isDark()) LookPalette.LEAF_TINT_DARK else LookPalette.LEAF_TINT_LIGHT
    val rose: Color @Composable get() = if (isDark()) LookPalette.ROSE_DARK else LookPalette.ROSE_LIGHT
    val roseTint: Color @Composable get() = if (isDark()) LookPalette.ROSE_TINT_DARK else LookPalette.ROSE_TINT_LIGHT
    val olive: Color @Composable get() = if (isDark()) LookPalette.OLIVE_DARK else LookPalette.OLIVE_LIGHT
    val oliveTint: Color @Composable get() = if (isDark()) LookPalette.OLIVE_TINT_DARK else LookPalette.OLIVE_TINT_LIGHT

    /** A party's own initials colours, by its id (never its place in a list): fill and ink. */
    @Composable
    fun avatar(id: Long): Pair<Color, Color> {
        val all = listOf(accentTint to accent, violetTint to violet, clayTint to clay, slateTint to slate, oliveTint to olive, warnTint to warn)
        return all[((id % all.size).toInt() + all.size) % all.size]
    }

    /** The phone's corners: 8 for a control, 12 for a card or dialog. */
    val ctl = RoundedCornerShape(8.dp)
    val card = RoundedCornerShape(12.dp)
}

/** Look's measured colours as plain values, for LookContrastTest. */
object LookPalette {
    val EDGE_LIGHT = Color(0xFF858585)
    val EDGE_DARK = Color(0xFF8C8C8C)
    val PICKED = Color(0xFF10FF06)
    val ON_PICKED_DARK = Color(0xFF06140A)
    val RAIL_LIGHT = Color(0xFFE6F8E4)
    val RAIL_DARK = Color(0xFF161917)
    val GROUP_TEXT_LIGHT = Color(0xFF3F6032)
    val GROUP_TEXT_DARK = Color(0xFF9CC5A8)
    /** Home's green card's halves: a soft red and a soft green, 5:1 and 5.9:1 on their pills (Marhala 2). */
    val GAVE_FILL_DARK = Color(0xFFB84545)
    val GOT_FILL_DARK = Color(0xFF2E7D52)
    val HERO_GET = Color(0xFFFFB4AD)
    val HERO_GIVE = Color(0xFF9EE6B8)
    // The Khata page's tools and faces (Marhala 4): ink on tint, 5.3:1 to 8.3:1 day and night.
    val VIOLET_LIGHT = Color(0xFF085C22); val VIOLET_TINT_LIGHT = Color(0xFFCDF6CB)
    val VIOLET_DARK = Color(0xFFC4B8E8); val VIOLET_TINT_DARK = Color(0xFF2C2838)
    val SLATE_LIGHT = Color(0xFF085C22); val SLATE_TINT_LIGHT = Color(0xFFCDF6CB)
    val SLATE_DARK = Color(0xFFA4C0E0); val SLATE_TINT_DARK = Color(0xFF232C35)
    val CLAY_LIGHT = Color(0xFF085C22); val CLAY_TINT_LIGHT = Color(0xFFCDF6CB)
    val CLAY_DARK = Color(0xFFE8A882); val CLAY_TINT_DARK = Color(0xFF3A2A22)
    val LEAF_LIGHT = Color(0xFF085C22); val LEAF_TINT_LIGHT = Color(0xFFCDF6CB)
    val LEAF_DARK = Color(0xFF7FD1B9); val LEAF_TINT_DARK = Color(0xFF1C3329)
    val ROSE_LIGHT = Color(0xFF8C3A3A); val ROSE_TINT_LIGHT = Color(0xFFF2E9E9)
    val ROSE_DARK = Color(0xFFE8A0A0); val ROSE_TINT_DARK = Color(0xFF382424)
    val OLIVE_LIGHT = Color(0xFF085C22); val OLIVE_TINT_LIGHT = Color(0xFFCDF6CB)
    val OLIVE_DARK = Color(0xFFB8D6A4); val OLIVE_TINT_DARK = Color(0xFF26301F)
    // The phone's khata, insights and bills tints by night (22 Dec 2026): the night values had drifted from the phone's;
    // PhoneWindowsPaletteTest reads both.
    val ACCENT_TINT_DARK = Color(0xFF1F3528)
    val GIVE_TINT_DARK = Color(0xFF232C35)
    val WARN_TINT_DARK = Color(0xFF3A3322)
}

/** The phone's tile picture on its own tint, [size] across. */
@Composable
fun TileBadge(s: Section, size: Int = 34, glyph: Int = 22) = PictureBadge(s.icon, s.tile, s.ink, size, glyph)

/**
 * A picture on its tint, [size] across: one of the phone's two-tone tiles as drawn, or, with [ink],
 * one of its one-colour (white) glyphs painted in that colour (white on a pale tint would vanish).
 */
@Composable
fun PictureBadge(icon: String, tile: String, ink: String?, size: Int, glyph: Int) {
    val c = LocalRoshanColors.current
    val dark = isDark()
    Box(
        Modifier.size(size.dp).background(TileIcons.color(tile, dark) ?: c.pageBg, RoundedCornerShape((size / 4).dp)),
        contentAlignment = Alignment.Center
    ) {
        if (ink != null) Glyph(icon, TileIcons.color(ink, dark) ?: c.ink, glyph)
        else tileIcon(icon)?.let { Image(it, contentDescription = null, modifier = Modifier.size(glyph.dp)) }
    }
}

/**
 * The rail on the start side (Marhala 2, the owner's mockup of 25 Oct 2026):
 * Home, then Every day and Sales & stock under their names, then Reports, Tools
 * and More folded behind one row each (their picture, name and count). A folded
 * group opens when one of its pages is chosen from anywhere (the bell, Home's
 * actions) and the owner may fold it again; folded, it is marked while it holds
 * the open page. Each row is 36 dp with the place's own picture; the open one is
 * deep green with a gold edge. [badges]: a count beside a section.
 */
@Composable
fun SectionRail(
    current: Section, onPick: (Section) -> Unit, modifier: Modifier = Modifier, badges: Map<Section, Int> = emptyMap(),
    /** Fixed above the groups: the shop's card (Marhala 2). */
    top: @Composable () -> Unit = {}
) {
    val opened = remember { androidx.compose.runtime.mutableStateMapOf<Group, Boolean>() }
    // The open page is a merged page's tab (Marhala 3): the rail marks the page that holds it.
    val shown = PageTabs.hostOf(current)
    androidx.compose.runtime.LaunchedEffect(shown) { if (shown.group.folds) opened[shown.group] = true }
    // Scrolls: thirty-four places outgrow a 768-row laptop at 125% display scale.
    // The phone's rail (the owner's mockup, 25 Oct 2026): its own pale green ground with an edge, a scrollbar
    // that says there is more below, the chosen row deep green with a gold edge.
    val railScroll = rememberScrollState()
    // 212 dp, wider with large text so the names are read (D09, [railWidth]).
    Box(modifier.layout { m, k ->
        val wide = railWidth(212.dp.roundToPx(), fontScale, if (k.hasBoundedWidth) k.maxWidth else 0)
        val p = m.measure(k.copy(minWidth = wide, maxWidth = wide))
        layout(p.width, p.height) { p.placeRelative(0, 0) }
    }.fillMaxHeight().background(Look.rail)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().padding(start = 8.dp, end = 9.dp, top = 8.dp, bottom = 4.dp)) { top() }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().verticalScroll(railScroll).padding(horizontal = 8.dp, vertical = 4.dp)) {
                val trade = LocalTrade.current
                var firstFold = true
                Group.entries.forEach { g ->
                    val inGroup = Section.entries.filter { it.group == g && trade.shows(it) && PageTabs.inRail(it) }
                    if (inGroup.isEmpty()) return@forEach
                    when {
                        g == Group.HOME -> {}
                        g.folds -> {
                            // One quiet line above the folded groups, as the mockup.
                            if (firstFold) { Spacer(Modifier.height(6.dp)); HorizontalDivider(color = Look.line); Spacer(Modifier.height(4.dp)); firstFold = false }
                            val open = opened[g] == true
                            GroupRow(g, inGroup.size, open, holdsOpenPage = !open && shown.group == g) { opened[g] = !open }
                            if (!open) return@forEach
                        }
                        else -> Text(
                            word(g.word).uppercase(),
                            Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                            color = Look.groupText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = spacedLetters(word(g.word), 0.5f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    inGroup.forEach { s ->
                        // A folded group's pages sit a step in from its row.
                        Box(if (g.folds) Modifier.padding(start = 10.dp) else Modifier) { RailRow(s, s == shown, badges[s] ?: 0) { onPick(s) } }
                    }
                }
                }
                androidx.compose.foundation.VerticalScrollbar(
                    androidx.compose.foundation.rememberScrollbarAdapter(railScroll),
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 1.dp),
                    style = deskScrollbarStyle()
                )
            }
        }
        // The rail's edge against the page, the whole height.
        Box(Modifier.align(Alignment.CenterEnd).width(1.dp).fillMaxHeight().background(Look.railEdge))
    }
}

@Composable
private fun RailRow(s: Section, on: Boolean, badge: Int, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(Look.ctl)
            .background(eased(if (on) Look.pickedFill else Color.Transparent))
            .then(if (on) Modifier.border(1.dp, Look.actionEdge, Look.ctl) else Modifier)
            .press(Look.ctl, wash = if (on) Color.Black.copy(alpha = 0.12f) else Look.hover, selected = on, onClick = onClick)
            .atLeastTall(36.dp)
            .padding(start = 10.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The place's own picture, small, on its own tint.
        TileBadge(s, 22, 14)
        Spacer(Modifier.width(12.dp))
        Text(
            word(PageTabs.railWord(s)),
            Modifier.weight(1f),
            color = if (on) Look.onPicked else c.ink,
            fontSize = 14.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badge > 0) {
            Text(
                if (badge > 9999) "9999+" else badge.toString(),
                color = if (on) Look.onPicked else if (s == Section.FOLLOWUP) c.owedToMe else c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * A folded group's row (the mockup's Reports · Tools · More): its picture, its name, how many pages it
 * holds and a chevron that turns down while open. [holdsOpenPage]: folded over the open page, it wears
 * the chosen tint so the owner still sees where he is.
 */
@Composable
private fun GroupRow(g: Group, count: Int, open: Boolean, holdsOpenPage: Boolean, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    val state = word(if (open) W.state_open else W.state_closed)
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(Look.ctl)
            .background(eased(if (holdsOpenPage) Look.chosen else Color.Transparent))
            .semantics { stateDescription = state }
            .press(Look.ctl, onClick = onClick)
            .atLeastTall(36.dp)
            .padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PictureBadge(g.icon ?: "ic_tile_settings", g.tile ?: "tile_settings_bg", g.ink, 22, 14)
        Spacer(Modifier.width(12.dp))
        Text(
            word(g.word), Modifier.weight(1f), color = c.ink, fontSize = 14.sp,
            fontWeight = if (holdsOpenPage) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            count.toString(),
            Modifier.clip(RoundedCornerShape(10.dp)).background(Look.subtle).padding(horizontal = 7.dp, vertical = 1.dp),
            color = c.inkSoft, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(6.dp))
        Glyph(if (open) "ic_chevron_down" else "ic_chevron_right", c.inkSoft, 14)
    }
}

/**
 * A filled button in [fill] with white bold words: Fluent's 32 dp control with
 * 4 dp corners (Material's 40 dp pill before 1.10.0). [fill] is kept for the
 * red You gave / green You got pair.
 */
@Composable
fun FillButton(text: String, fill: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = Look.ctl,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = Modifier.atLeastTall(32.dp),
        border = if (enabled && fill == Look.action) androidx.compose.foundation.BorderStroke(1.dp, Look.actionEdge) else null,
        // The words take the colour the fill can carry (31 Oct 2026): white was written on every fill, and by night the
        // accent is a light green (#7FD1A3) — Save on an "I got" entry read 1.82:1. White keeps 4.5:1 up to a fill
        // luminance of 0.18; a lighter fill gets the dark ink Look.onAction.
        colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = if (fill.luminance() > 0.18f) Look.onAction else Color.White)
    ) { Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, softWrap = false) }
}

/** Two choices side by side, the chosen one filled — the phone's toggle, as a Fluent segmented control. */
@Composable
fun TwoWay(first: String, second: String, firstOn: Boolean, onPick: (Boolean) -> Unit) {
    val c = LocalRoshanColors.current
    Row(Modifier.clip(RoundedCornerShape(6.dp)).background(Look.subtle).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(first to true, second to false).forEach { (label, isFirst) ->
            val on = isFirst == firstOn
            Text(
                label,
                // Shares the row when both do not fit (a long word at the largest text), and says it was shortened.
                Modifier.weight(1f, fill = false).clip(Look.ctl).background(eased(if (on) Look.pickedFill else Color.Transparent))
                    .then(if (on) Modifier.border(1.dp, Look.actionEdge, Look.ctl) else Modifier)
                    .press(Look.ctl, wash = if (on) Color.Black.copy(alpha = 0.12f) else Look.hover, selected = on) { onPick(isFirst) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                color = if (on) Look.onPicked else c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A page's title and the line under it (Fluent's page head, 1.10.0). */
@Composable
fun PaneTitle(title: String, subtitle: String?) {
    // Inside the window its top row draws the title (Marhala 2).
    val head = LocalPageHead.current
    if (head != null) {
        androidx.compose.runtime.SideEffect { head.title = title; head.subtitle = subtitle; head.actions = null }
        return
    }
    val c = LocalRoshanColors.current
    Column {
        Text(title, color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        subtitle?.let { Text(it, color = c.inkSoft, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

/**
 * A day picked on Material's calendar. The picker speaks UTC midnights; the
 * book keeps the start of that day on this computer's clock, so "today" in
 * Pakistan stays today. [initial] is any moment on the day to start from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPicker(
    initial: Long?, onPick: (startOfDay: Long) -> Unit, onDismiss: () -> Unit, title: String? = null,
    /** The last day that may be chosen (a moment on it), or null for any day: an entry is never written ahead of today. */
    latest: Long? = null,
    /** The first day that may be chosen (a moment on it), or null for any day: a month's attendance stays in that month. */
    earliest: Long? = null
) {
    val zone = ZoneId.systemDefault()
    // Material's own dialog, so it says itself that one is open: F2 opened a form under the calendar (BC-075's gap).
    DisposableEffect(Unit) { OpenDialogs.opened(); onDispose { OpenDialogs.closed() } }
    // The picker's days are UTC midnights; the last allowed one is the latest day's own date there.
    val lastUtc = latest?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val firstUtc = earliest?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (initial?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: LocalDate.now(zone))
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : androidx.compose.material3.SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                (lastUtc == null || utcTimeMillis <= lastUtc) && (firstUtc == null || utcTimeMillis >= firstUtc)
            override fun isSelectableYear(year: Int): Boolean =
                (lastUtc == null || year <= Instant.ofEpochMilli(lastUtc).atZone(ZoneOffset.UTC).year) &&
                    (firstUtc == null || year >= Instant.ofEpochMilli(firstUtc).atZone(ZoneOffset.UTC).year)
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                val utc = state.selectedDateMillis
                if (utc == null) onDismiss()
                else onPick(Instant.ofEpochMilli(utc).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli())
            }) { Text(word(W.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(word(W.cancel)) } }
    ) {
        if (title == null) DatePicker(state)
        else DatePicker(state, title = { Text(title, Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) })
    }
}

/**
 * A failed save in the user's own language, the technical reason kept in brackets for support
 * (21 Oct 2026, the nine-language review: "sale refused: ..." reached Hindi and Arabic screens raw).
 */
fun failText(words: com.innovation313.roshankhata.words.Words, e: Throwable): String =
    if (e is com.innovation313.roshankhata.data.EditRefused) words.text(when (e.why) {
        com.innovation313.roshankhata.data.EditRefused.Why.GONE -> W.edit_refused_gone
        com.innovation313.roshankhata.data.EditRefused.Why.CHANGED -> W.edit_refused_changed
    })
    else words.text(W.action_failed_detail, e.message ?: e.javaClass.simpleName)
