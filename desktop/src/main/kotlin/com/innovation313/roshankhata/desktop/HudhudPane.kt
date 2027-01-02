package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.staffNames
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AliasStore
import com.innovation313.roshankhata.data.AnswerAlert
import com.innovation313.roshankhata.data.AnswerBook
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.AnswerEnv
import com.innovation313.roshankhata.data.AnswerGate
import com.innovation313.roshankhata.data.AnswerProfile
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.Automations
import com.innovation313.roshankhata.data.DayCloseMath
import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.CustomerFaith
import com.innovation313.roshankhata.data.FaithMode
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudAliasRead
import com.innovation313.roshankhata.data.HudhudContext
import com.innovation313.roshankhata.data.HudhudTurn
import com.innovation313.roshankhata.data.HudhudAliasWords
import com.innovation313.roshankhata.data.HudhudDialogue
import com.innovation313.roshankhata.data.HudhudKept
import com.innovation313.roshankhata.data.HudhudLook
import com.innovation313.roshankhata.data.HudhudReadFailure
import com.innovation313.roshankhata.data.HudhudReply
import com.innovation313.roshankhata.data.HudhudSense
import com.innovation313.roshankhata.data.HudhudSenseState
import com.innovation313.roshankhata.data.HudhudUtterance
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerAlerts
import com.innovation313.roshankhata.data.MeantAnswer
import com.innovation313.roshankhata.data.MeantBook
import com.innovation313.roshankhata.data.MeantModel
import com.innovation313.roshankhata.data.MeantPlaces
import com.innovation313.roshankhata.data.MeantRead
import com.innovation313.roshankhata.data.MeantSession
import com.innovation313.roshankhata.data.MeantStore
import com.innovation313.roshankhata.data.OpenWith
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PaymentRadar
import com.innovation313.roshankhata.data.ProductFind
import com.innovation313.roshankhata.data.ReminderLadder
import com.innovation313.roshankhata.data.ScreenId
import com.innovation313.roshankhata.data.SeasonBook
import com.innovation313.roshankhata.data.ShopCalendar
import com.innovation313.roshankhata.data.ShopCountry
import com.innovation313.roshankhata.data.taxLabelFor
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.ReportPeriod
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.desktopWords
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.data.HudhudShort

/**
 * Hudhud on the computer (16 Nov 2026, audit T23): the shop's assistant, typed. What a question means is read by the same
 * shared reader as on the phone ([Hudhud.understand]) and answered by the same shared answers ([AnswerBook]) behind the same
 * gate ([AnswerGate] over [Access]: a cashier signed in sees no money figure, as on the phone). Only the panel is the
 * computer's own (31 Dec 2026, the film the owner approved): one quiet page, the answer's card at the top, he under it on his ground
 * ([HudhudPage], [HudhudRoom]), the chips under him and a round box to type in. What is not asked every day (his own questions, matters of
 * faith, the shop's words, less of him) waits behind the settings button.
 *
 * No voice here (decided 16 Nov 2026, the audit's T24: Windows has no free offline voice for Urdu, Sindhi, Farsi or
 * Bengali, and no free offline recogniser for them): the first card says once that the answer is written. A card that asks
 * him to change how he speaks, to change the look or to fly is answered with that same line, never acted on here.
 *
 * Nothing is written to the book from here (scripts/check_hudhud_readonly.py holds this file too): a row opens the
 * customer's page, a button opens a page, the entry form is only filled in — the owner saves on the page that has its checks.
 */

/**
 * What a page opens on, in the computer's terms (17 Nov 2026): each is a start its pane already takes, so a card's button
 * opens the page on what the card said — the phone's [OpenWith] extras, turned by [HudhudDeskEnv.startOf]. The entry form
 * filled in ([OpenWith.EntryForm]) is the customer's page's own (HudhudPanel's onParty), not one of these.
 */
sealed interface DeskStart {
    /** The sales report on one of its own periods. */
    data class SalesPeriod(val period: ReportPeriod) : DeskStart
    /** The sales report from [firstDay] to [lastDay], each a day's first moment (its range picker's own values). */
    data class SalesDays(val firstDay: Long, val lastDay: Long) : DeskStart
    /** The cashbook's day report on [day], a DayCloseMath day number (the phone's day book on that day). */
    data class DayReport(val day: Long) : DeskStart
    /** Who bought a product (Products' own Who bought window). */
    data class Buyers(val productId: Long) : DeskStart
    /** The Orders pane with its low-stock draft open, unsaved (the morning notice's own start; track E, 19 Dec 2026). */
    object LowOrder : DeskStart
}

/**
 * What the computer's screens ask of the owner's choice in matters of faith (22 Dec 2026, BC-2450): whether a message to a customer may use
 * its words, whether its posters are offered ([CustomerFaith]). The choice itself stays in this computer's app.properties, read here at
 * each question, so a change in Hudhud's panel is followed at once. Before a file is attached (a test): the rule for one who never chose.
 */
object DeskFaith {
    private var prefs: AppPrefs? = null
    fun attach(p: AppPrefs) { prefs = p }
    private val mode: FaithMode get() = FaithMode.of(prefs?.prop(HudhudDeskEnv.KEY_FAITH))
    val customerWords: Boolean get() = CustomerFaith.words(ShopCountry.current, mode)
    val posters: Boolean get() = CustomerFaith.posters(ShopCountry.current, mode)
}

/** The computer's [AnswerEnv]: its words, this computer's settings file and the open business's own files. */
class HudhudDeskEnv(
    appWords: Words,
    override val locale: Locale,
    private val settings: FileShopSettings,
    private val prefs: AppPrefs,
    private val business: Long,
    private val reminders: ReminderStore,
    /** This computer's own counts of app opens and calculator sums (null: none kept, as in a test that names none). */
    private val usage: UsageCounts? = null,
    /**
     * The bell's rows the window already worked out (17 Nov 2026, audit L027): Hudhud reads the same list the bell shows,
     * live sync's rows included, instead of reading the whole book again; null until the window has one (then, and in a
     * test that names none, he works it out himself).
     */
    private val bell: () -> List<LedgerAlerts.Alert>? = { null },
    /** Live sync's freshness (F1): the newest moment a paired device was heard from ([AnswerBook.syncSeenOf]); null: none. */
    private val syncSeen: suspend () -> Long? = { null }
) : AnswerEnv {

    /**
     * The answers' words as the computer says them ([DeskWords]): the shared answers name the phone's words ("on this phone");
     * where the computer has its own twin ("on this computer") it is said instead (17 Nov 2026).
     */
    override val words: Words = DeskWords.of(appWords)

    override fun inLanguage(locale: Locale): AnswerEnv = HudhudDeskEnv(desktopWords(locale), locale, settings, prefs, business, reminders, usage, syncSeen = syncSeen)

    override fun callMe(): String? = prefs.prop(KEY_CALL_ME)?.trim()?.takeIf { it.isNotEmpty() }

    override fun setCallMe(name: String) {
        // As the phone keeps it (HudhudPrefs.CALL_ME_MAX): what he is told to call the owner, on this computer only.
        val kept = name.trim().take(CALL_ME_MAX)
        if (kept.isNotEmpty()) prefs.setProp(KEY_CALL_ME, kept)
    }

    override fun privacyDue(): Boolean = prefs.prop(KEY_PRIVACY) != "true"
    override fun privacyTold() = prefs.setProp(KEY_PRIVACY, "true")
    // Matters of faith and his own story (22 Dec 2026, [FaithMode]): this computer's own choice, never in a backup.
    override fun faithMode(): FaithMode = FaithMode.of(prefs.prop(KEY_FAITH))
    override fun setFaithMode(mode: FaithMode) {
        prefs.setProp(KEY_FAITH, mode.name)
        prefs.setProp(KEY_FAITH_OFFER, "true")
    }
    override fun faithOfferDue(): Boolean = prefs.prop(KEY_FAITH_OFFER) != "true"
    override fun faithOfferTold() = prefs.setProp(KEY_FAITH_OFFER, "true")
    override fun radarOn(): Boolean = RadarDesk.on
    /** Home's eye is closed: no picture and no amount beside one is drawn on his card (2 Jan 2027, the phone's BalancePrivacy). */
    fun balancesHidden(): Boolean = prefs.balancesHidden()
    /** The computer never holds a helper's read-only copy. */
    override fun viewer(): Boolean = false

    override fun lookValue(setting: HudhudLook.Setting): Int = when (setting) {
        // The computer's four steps are the phone's four (TEXT_FACTORS), the same order as HudhudLook's levels.
        HudhudLook.Setting.SIZE -> prefs.textSize()
        HudhudLook.Setting.THEME -> when (prefs.theme()) {
            ThemeChoice.LIGHT -> HudhudLook.THEME_LIGHT
            ThemeChoice.DARK -> HudhudLook.THEME_DARK
            ThemeChoice.SYSTEM -> HudhudLook.THEME_SYSTEM
        }
    }

    override val profile: AnswerProfile = object : AnswerProfile {
        // Each as the phone's BusinessProfile returns it: a blank field is no field.
        private fun String?.kept() = this?.takeIf { it.isNotBlank() }
        override fun businessName() = settings.businessName().kept()
        override fun businessNameUrdu() = settings.businessNameUrdu().kept()
        override fun businessAddress() = settings.businessAddress().kept()
        override fun businessPhone() = settings.businessPhone().kept()
        override fun businessEmail() = settings.businessEmail().kept()
        override fun strn() = settings.strn().kept()
        // The phone's BusinessProfile.taxLabel, as the computer's invoices word it (invoice/Context.kt).
        override fun taxLabel(): String = when (val country = settings.country()) {
            ShopCountry.PAKISTAN -> "STRN"
            ShopCountry.OTHER -> words.text(W.tax_number_label)
            else -> country.taxLabelFor(words.text(W.tax_number_label))
        }
        override fun termsAndConditions() = settings.termsAndConditions().kept()
        override fun currency() = settings.currency()
        override fun country() = settings.country()
        override fun calendar(): ShopCalendar.Kind = settings.calendar()
        override fun trade() = settings.tradeKey().kept()
        override fun bankName() = settings.bankName().kept()
        override fun bankAccountTitle() = settings.bankAccountTitle().kept()
        override fun bankIban() = settings.bankIban().kept()
        override fun bankJazzCash() = settings.bankJazzCash().kept()
        override fun otherTradeName() = settings.otherTradeName().kept()
        override fun otherTradeItems() = settings.otherTradeItems().kept()
        override fun photoOnStatement(): Boolean = settings.photoOnStatement()
        override fun sealChoice(): com.innovation313.roshankhata.data.SealChoice = settings.sealChoice()
        override fun paymentOnReminder(): Boolean = settings.paymentOnReminder()
    }

    /**
     * The phone's Trade.label: the trade's own word, an Other shop's own name. Asked only for a trade the book stores (the shop card's
     * profile.trade() is null until one is chosen, BC-1330, as the phone's BusinessProfile.trade); a stored key it cannot read takes the words'
     * trade (agri), as the phone's Trade.of does, and is never called chosen anywhere (seasons() below asks the chosen trade).
     */
    override fun tradeLabel(key: String): String {
        val k = Trades.of(key) ?: "AGRI"
        if (k == "OTHER") settings.otherTradeName()?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching { words.text("trade_" + k.lowercase()) }.getOrDefault(k)
    }

    /**
     * TradeKit.seasons: an agri shop in a country that has crop seasons. A book whose owner never chose a trade is NO trade (BC-1330, 16 Dec
     * 2026; BC-1314's rule, the owner's decision of 10 Nov 2026): no season on an entry, as the computer's screens (TradeKit.chosen) and the phone.
     */
    override fun seasons(): Boolean = Trades.of(settings.tradeKey()) == "AGRI" && ShopCountry.current.seasons

    /** SeasonsPane.seasonName's words. */
    override fun seasonName(season: SeasonBook.Season): String =
        if (season.crop == SeasonBook.Crop.RABI) words.text(W.season_rabi, season.year, (season.year + 1) % 100)
        else words.text(W.season_kharif, season.year)

    override fun appVersion(): String? = UpdateCheck.installed()
    /** Not claimed: the computer's build has no store to be another of. */
    override fun testBuild(): Boolean = false
    /**
     * The computer's own counts (17 Nov 2026, [UsageCounts]: counted from the day this build first ran, on this computer
     * only, nothing of the book); none kept, none is said — never a made-up figure.
     */
    override fun usageCount(thing: Hudhud.Thing, from: Long, to: Long): Int = when (thing) {
        Hudhud.Thing.CALCULATIONS -> usage?.count(UsageCounts.What.CALCULATIONS, from, to) ?: 0
        Hudhud.Thing.APP_OPENS -> usage?.count(UsageCounts.What.APP_OPENS, from, to) ?: 0
        else -> 0
    }
    override fun usageSince(): Long? = usage?.since()
    override fun lastBackupAt(): Long = prefs.lastSavedBackup(business) ?: 0L
    override fun otherPhoneAt(): Long = 0L
    override suspend fun syncSeenAt(): Long? = syncSeen()
    override fun backupFailedAt(): Long = 0L

    /** The bell's rows by the shared rule (LedgerAlerts), as the computer's bell lists them. */
    override suspend fun alerts(dao: KhataDao): List<AnswerAlert> =
        (bell() ?: LedgerAlerts.compute(words, dao, { Format.moneyLtr(it) })).map { AnswerAlert(kindOf(it.kind), it.title) }

    override fun remindedToday(now: Long): Set<Long> = reminders.openedToday(now)
    override suspend fun radarShopDays(dao: KhataDao): Int? = RadarDesk.shopDays(dao)
    // The Radar dialog's own rule (Radar.kt): one text, so Hudhud and the dialog can never word the reasons apart.
    override fun radarReasons(reading: PaymentRadar.Reading, promise: Long?, tone: Int): String = radarReasonsText(words, reading, promise, tone)
    override fun toneThatWorked(partyId: Long, balance: Double): Int =
        ReminderLadder.learned(reminders.state(partyId), balance, System.currentTimeMillis())
    override fun automationSettings(): Automations.Settings = DesktopAutomationSettings(prefs, business)
    override fun screenNeeds(screen: ScreenId): Access.Permission? = sectionOf(screen)?.need()

    companion object {
        private const val KEY_CALL_ME = "hudhud_call_me"
        private const val KEY_PRIVACY = "hudhud_privacy_told"
        internal const val KEY_FAITH = "hudhud_faith_mode"
        private const val KEY_FAITH_OFFER = "hudhud_faith_offer_told"
        private const val CALL_ME_MAX = 30

        /** The bell's kinds by name. No else: a kind added to the bell does not build until Hudhud names it. */
        fun kindOf(k: LedgerAlerts.Kind): AnswerAlert.Kind = when (k) {
            LedgerAlerts.Kind.CHEQUE -> AnswerAlert.Kind.CHEQUE
            LedgerAlerts.Kind.PLAN -> AnswerAlert.Kind.PLAN
            LedgerAlerts.Kind.BILL -> AnswerAlert.Kind.BILL
            LedgerAlerts.Kind.EXPIRING -> AnswerAlert.Kind.EXPIRING
            LedgerAlerts.Kind.STOCK -> AnswerAlert.Kind.STOCK
            LedgerAlerts.Kind.DRAWER -> AnswerAlert.Kind.DRAWER
            LedgerAlerts.Kind.CASHFLOW -> AnswerAlert.Kind.CASHFLOW
            LedgerAlerts.Kind.SYNC -> AnswerAlert.Kind.SYNC
        }

        /**
         * The computer's page for an answer's page; null where the computer has none (the bell, Mera Khata, Payment voice,
         * Waris, the helper's phone…): the card then has no button. No else: a page added to ScreenId does not build here
         * until the computer says where it is.
         */
        fun sectionOf(id: ScreenId): Section? = when (id) {
            ScreenId.ABOUT -> Section.HELP
            ScreenId.AGING -> Section.AGING
            ScreenId.ALERTS -> null
            ScreenId.AUDIT -> Section.AUDIT
            ScreenId.BACKUP -> Section.DAILY
            ScreenId.BILLS -> Section.BILLS
            ScreenId.BUSINESS_CARD -> Section.CARD
            ScreenId.BUSINESS_SETTINGS -> Section.SHOP
            ScreenId.BUSINESS_SWITCH -> null
            ScreenId.CALCULATOR -> Section.CALC
            ScreenId.CASH_FLOW -> Section.CASHFLOW
            ScreenId.CASHBOOK -> Section.CASHBOOK
            ScreenId.CHEQUES -> Section.CHEQUES
            ScreenId.COUNTER_SALE -> Section.COUNTER
            ScreenId.DAY_BOOK -> Section.CASHBOOK
            ScreenId.DUPLICATE_CUSTOMERS -> Section.DUPLICATES
            ScreenId.EXPIRING -> Section.EXPIRY
            ScreenId.FOLLOW_UP -> Section.FOLLOWUP
            ScreenId.HELP -> Section.HELP
            ScreenId.INSIGHTS -> Section.INSIGHTS
            ScreenId.INVOICES -> Section.INVOICES
            ScreenId.KHATA -> Section.KHATA
            ScreenId.LANGUAGE -> null
            ScreenId.LAPSED -> Section.INSIGHTS
            ScreenId.MERA_KHATA -> null
            ScreenId.ORDERS -> Section.ORDERS
            ScreenId.PAYMENT_VOICE -> null
            ScreenId.PLANS -> Section.PLANS
            ScreenId.POSTER -> Section.POSTER
            ScreenId.PRODUCT_CUSTOMERS -> Section.PRODUCTS
            ScreenId.PRODUCTS -> Section.PRODUCTS
            ScreenId.RATE_LIST -> Section.RATES
            ScreenId.RECYCLE_BIN -> null
            ScreenId.SALES_REPORT -> Section.SALES
            ScreenId.SCHEMES -> Section.SCHEMES
            ScreenId.SEASONS -> Section.SEASONS
            ScreenId.SHIFT -> Section.COUNTER
            ScreenId.SNAPSHOTS -> Section.DAILY
            ScreenId.STAFF -> Section.STAFF
            ScreenId.SUPPLIER_RATES -> Section.BUY_RATES
            ScreenId.VIEWER -> null
            ScreenId.WARIS -> null
            ScreenId.ZAKAT -> Section.ZAKAT
        }

        /**
         * What the computer's page opens on for a card's [OpenWith] (17 Nov 2026: the panel opened every page plain, so "is
         * hafte ki sale" opened today's report and "Urea kis ne li" the whole product list). No else: an OpenWith added in
         * :shared does not build here until the computer says what its page opens on. Null: the page as usual.
         */
        fun startOf(openWith: OpenWith?): DeskStart? = when (openWith) {
            null -> null
            is OpenWith.SalesPeriod -> ReportPeriod.values().firstOrNull { it.name == openWith.period }?.let { DeskStart.SalesPeriod(it) }
            is OpenWith.SalesDays -> DeskStart.SalesDays(openWith.firstDay, openWith.lastDay)
            is OpenWith.Day -> DeskStart.DayReport(DayCloseMath.dayOf(openWith.day))
            is OpenWith.ProductBuyers -> DeskStart.Buyers(openWith.productId)
            // The customer's page with his entry form filled in: HudhudPanel's onParty carries it.
            is OpenWith.EntryForm -> null
            OpenWith.LowOrder -> DeskStart.LowOrder
        }

        /** The page a [DeskStart] belongs to: it is taken only there, and let go of when another page is opened. */
        fun sectionFor(start: DeskStart): Section = when (start) {
            is DeskStart.SalesPeriod, is DeskStart.SalesDays -> Section.SALES
            is DeskStart.DayReport -> Section.CASHBOOK
            is DeskStart.Buyers -> Section.PRODUCTS
            DeskStart.LowOrder -> Section.ORDERS
        }

        @Volatile
        private var senseSet = false

        /**
         * Hudhud's learnt sense on the computer: the phone's model when the build carries it as a resource
         * (/hudhud/sense.bin); without it he reads by his rules alone, as the shared tests do without a model.
         * A resource that is missing or will not read is not silent (24 Nov 2026, BC-254/BC-256): the load goes through
         * [HudhudSenseState] as the phone's does, and the one line it says lands in errors.log (not a crash).
         */
        fun useSense() {
            if (senseSet) return
            senseSet = true
            HudhudSenseState.sink = { line ->
                runCatching { CrashLog.write(DesktopDatabase.home(), "Hudhud's sense (not a crash: he went on by his rules)", IllegalStateException(line)) }
            }
            HudhudSense.useModel(HudhudSenseState.reading("/hudhud/sense.bin") {
                HudhudDeskEnv::class.java.getResourceAsStream("/hudhud/sense.bin")?.use { it.readBytes() }
            })
            HudhudUtterance.useModel { HudhudDeskEnv::class.java.getResourceAsStream("/hudhud/kind.bin")?.use { it.readBytes() } }
        }

        /**
         * A card made for the phone's voice, look or acts, on the computer: the written line instead (he neither speaks, nor
         * changes the window's look, nor flies here). Any other card as it is. Asked to fly, he says that he does it on the phone (22 Dec
         * 2026): the line about writing was no answer to it.
         */
        fun forDesk(card: AnswerCard, words: Words): AnswerCard =
            if (card.act != null) {
                AnswerCard(AnswerCard.Mood.CALM, lines = listOf(words.text(W.hudhud_act_on_phone)), ask = card.ask)
            } else if (card.voice != null || card.look != null || card.lookUndo != null) {
                AnswerCard(AnswerCard.Mood.CALM, lines = listOf(words.text(W.hudhud_intro_pc)), ask = card.ask)
            } else if (phoneOnly(card.ask)) {
                card.copy(lines = listOf(words.text(W.hudhud_page_on_phone)) + card.lines)
            } else card

        /** A how-to of something only the phone has (23 Dec 2026, BC-2607): its "More, then…" is on no screen here, so the card says so first. */
        private fun phoneOnly(ask: Hudhud.Ask?): Boolean {
            val key = (ask as? Hudhud.Ask.Help)?.key ?: return false
            val page = AnswerBook.PAGES.firstOrNull { it.key == key } ?: return false
            return key == "screen_greeting" || (page.open ?: page.gate) in setOf(ScreenId.PAYMENT_VOICE, ScreenId.VIEWER, ScreenId.WARIS)
        }

        /**
         * The first card: the greeting, that the answers are written here, and — the first time only — that the book stays
         * on this computer (the phone's line said once with his introduction, AnswerBook.intro; here in the computer's words,
         * hudhud_privacy_once_pc through [DeskWords], 17 Nov 2026). After that only when asked ("data mehfooz hai?").
         */
        fun opening(env: AnswerEnv): AnswerCard {
            val privacy = env.privacyDue()
            if (privacy) env.privacyTold()
            return AnswerCard(
                AnswerCard.Mood.CALM, label = AnswerBook.greeting(env),
                lines = listOfNotNull(env.getString(W.hudhud_intro_pc), if (privacy) env.getString(W.hudhud_privacy_once) else null),
                greets = true
            )
        }

        /** A list of chips with their words: each once, each in its own words or the card's ([AnswerCard.optionLabels]). */
        fun labelled(env: AnswerEnv, asks: List<Hudhud.Ask>, card: AnswerCard?): List<Pair<Hudhud.Ask, String>> {
            val out = LinkedHashMap<Hudhud.Ask, String>()
            for (a in asks) {
                if (a in out) continue
                (card?.optionLabels?.get(a) ?: AnswerBook.chipLabel(env, a))?.let { out[a] = it }
            }
            return out.toList()
        }
    }
}

/**
 * Hudhud's panel: the card, he under it, the chips, and the box to type in. [onOpen] opens a page, on what the card said when it
 * said something ([DeskStart]: the sales report's days, the day report's day, a product's buyers), [onParty] a customer's
 * page (with his entry form filled in when the card offers that: [OpenWith.EntryForm]), [onAutomations] the automations' window.
 */
@Composable
fun HudhudPanel(
    dao: KhataDao,
    parties: List<PartyWithBalance>,
    env: HudhudDeskEnv,
    onOpen: (Section, DeskStart?) -> Unit,
    onParty: (Long, OpenWith.EntryForm?) -> Unit,
    onAutomations: () -> Unit,
    onClose: () -> Unit,
    /**
     * The open business's own words (plan 15.5, wired 14 Dec 2026; [DeskAliases.store]): read with each typed question, offered
     * after a which-man tap, asked again after six months, listed under the panel. Null: none read and none offered.
     */
    aliases: AliasStore? = null,
    /** What the owner's clicks on the understanding model's rows taught ([DeskMeant.store]). Null: nothing is learnt and nothing read. */
    learnt: MeantStore? = null,
    /** What the panel opens on in place of his greeting; null in the app, always. */
    first: DeskFirst? = null
) {
    val c = LocalRoshanColors.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var asked by remember { mutableStateOf(first?.asked) }
    // The question of the answer on show: it stays over its own answer until the next one is there, or he is seen to be looking.
    var askedBefore by remember { mutableStateOf<String?>(null) }
    // His settings, in the panel's own place.
    var settings by remember { mutableStateOf(false) }
    // The reading on show, so a tap on a which-man row knows its question (the offer to remember the word).
    var shownAsk by remember { mutableStateOf<Hudhud.Ask?>(null) }
    // "'X' taken as NAME" for an answer a shop's word named the man in, and the shop's-words question under the card.
    var takenLine by remember { mutableStateOf<String?>(null) }
    var aliasCard by remember { mutableStateOf<HudhudAliasRead.Card?>(null) }
    var aliasReply by remember { mutableStateOf<String?>(null) }
    var aliasBusy by remember { mutableStateOf(false) }
    var card by remember(env) { mutableStateOf(first?.card ?: HudhudDeskEnv.opening(env)) }
    var chips by remember { mutableStateOf<List<Pair<Hudhud.Ask, String>>>(emptyList()) }
    // The card waits for one of its answers ("diye ya liye?"): only those and a way out are offered (BC-2747, the phone's rule).
    var waiting by remember { mutableStateOf(false) }
    // The choices on show as rows and the one that is open (2 Jan 2027, HudhudCardsDesk); [inRow]: a row's answer is being worked out.
    var choosing by remember(env) { mutableStateOf(first?.choosing) }
    var inRow by remember { mutableStateOf(false) }
    // The talk (Marhala 7, the phone's own rule): ended by another business, another person signed in, ten quiet minutes, a greeting.
    // The panel is handed the open business's own DAO: another business is another DAO, so the talk is filed by it.
    var talk by remember(dao) { mutableStateOf(HudhudDialogue.State()) }
    // The last answer that was an answer, for "dobara bolo" (the phone's lastReal): the card again, as it was — unless it was a miss
    // (BC-1170: then the reply plan's guide, HudhudReply.GUIDE, the phone's rule).
    // Only for the person and the book it was given to (BC-1612): a cashier who signs in is never shown the owner's card again.
    val lastReal = remember { HudhudKept<AnswerCard>() }
    // Matters of faith: how much is shown here, and whether the chips are the quiet Personal ones.
    var faith by remember(env) { mutableStateOf(env.faithMode()) }
    var personal by remember(env) { mutableStateOf(false) }
    var offering by remember { mutableStateOf(false) }
    // The reply plan (HudhudReply, 15 Dec 2026, the phone's own): its lead line over the card and tail line under it, and the
    // answer's chips before this one (the last sentence's choices, which CALM and GUIDE offer again).
    var lead by remember { mutableStateOf<String?>(null) }
    var tail by remember { mutableStateOf<String?>(null) }
    var lastNext by remember { mutableStateOf<List<Hudhud.Ask>>(emptyList()) }
    fun bookNow(): Long = System.identityHashCode(dao).toLong()
    fun whoNow(): String = HudhudDialogue.who(Access.account(Access.current), AnswerGate.reports(), AnswerGate.staff())
    fun talkNow() = HudhudDialogue.current(talk, bookNow(), whoNow(), System.currentTimeMillis())
    var busy by remember { mutableStateOf(false) }
    var products by remember { mutableStateOf<List<Hudhud.Name>>(emptyList()) }
    var staff by remember { mutableStateOf<List<Hudhud.Name>>(emptyList()) }
    val names = remember(parties) { parties.map { Hudhud.Name(it.id, it.name, it.phone) } }
    val topics = remember(env) { AnswerBook.topics(env) }
    val language = env.locale.toLanguageTag()
    // The talk as the understanding model's side keeps it (2 Jan 2027, MeantRead), and the companies and villages of the book.
    val meant = remember(dao) { MeantSession() }
    var places by remember(dao) { mutableStateOf(MeantPlaces()) }

    // The shop's products and staff names, read from the book. A read that FAILS is no empty list (24 Nov 2026, BC-256): he
    // would answer "I could not find this" against a book that looked empty. It says so with the failure card, and the next
    // question reads the book again before it is answered.
    var bookRead by remember { mutableStateOf(false) }
    // The bell's own questions read when the panel opened: the app's context for the chips (S18, HudhudContext), ids only.
    var alerts by remember { mutableStateOf(emptyList<Hudhud.Ask>()) }
    fun context(): HudhudContext = HudhudContext(HudhudContext.Screen.DESK,
        hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), alerts = alerts)
    suspend fun readBook(): Boolean = try {
        products = withContext(Dispatchers.IO) {
            dao.productsOnce().flatMap { p -> listOf(Hudhud.Name(p.id, p.name)) + ProductFind.otherNamesOf(p.otherNames).map { Hudhud.Name(p.id, it) } }
        }
        staff = withContext(Dispatchers.IO) {
            if (AnswerGate.staff()) Hudhud.staffNames(dao.staffCardsOnce()) else emptyList()
        }
        true
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    LaunchedEffect(dao) {
        HudhudDeskEnv.useSense()
        AppScope.launch { DeskMeant.prepare() }
        // Looks at the sense now, so a missing model is written down when the panel opens, not at the first question.
        withContext(Dispatchers.Default) { HudhudSenseState.check() }
        bookRead = readBook()
        places = withContext(Dispatchers.IO) { HudhudReadFailure.bestEffort(MeantPlaces()) { MeantAnswer.places(dao) } }
        if (!bookRead) card = AnswerBook.failed(env)
        // The day's own questions first (what the bell has), then the ones he always knows. A row of chips may stay empty.
        val day = withContext(Dispatchers.IO) { HudhudReadFailure.bestEffort(emptyList<Hudhud.Ask>()) { AnswerBook.suggested(env, dao) } }
        alerts = day
        chips = HudhudDeskEnv.labelled(env, day + AnswerBook.usualChips(env), null)
    }

    /**
     * One question: its words, and how it was read (typed: read now, with the shop's words; a chip or a row: known already).
     * [tap]: the which-man question and the man tapped in it, when this is that tap (the answer may offer to remember the word).
     * [none]: "none of these" clicked; under the model's rows the rest of what it could have been comes first, once ([MeantSession.none]).
     * [choice]: the row of his card it was clicked in: the question asked stays over the card, and the answer opens in that row.
     */
    fun ask(words: String, known: Hudhud.Ask?, tap: Pair<Hudhud.Ask, Long>? = null, choice: Hudhud.Ask? = null, none: Boolean = false) {
        if (busy || words.isBlank()) return
        busy = true
        askedBefore = asked
        inRow = choice != null && choosing != null
        if (!inRow) asked = words
        takenLine = null
        aliasCard = null
        aliasReply = null
        offering = false
        val state = talkNow()
        val choices = choosing?.ask ?: shownAsk
        scope.launch {
            if (!bookRead) bookRead = readBook()
            if (!bookRead) {
                // The old answer's lines and choices do not stay under the failure (R8c-28).
                card = AnswerBook.failed(env)
                choosing = null
                waiting = false
                shownAsk = null
                lead = null
                tail = null
                busy = false
                return@launch
            }
            val result: PanelAnswer? = try {
                val now = System.currentTimeMillis()
                val read = if (none) HudhudAliasRead.Result(words, withContext(Dispatchers.Default) { meant.none(choices) })
                else if (known != null) {
                    // A row of the model's card clicked teaches what such a sentence means here: the owner's click alone.
                    withContext(Dispatchers.IO) { meant.tapped(known, words)?.let { (place, row) -> if (DeskAliases.mayTeach()) learnt?.learn(place, row, now) } }
                    HudhudAliasRead.Result(words, known)
                } else {
                    // The list is read from its file on IO; the sentence is read on Default (never the window's thread).
                    val usable = aliases?.let { s -> withContext(Dispatchers.IO) { s.usable(now, names, products) } }.orEmpty()
                    withContext(Dispatchers.Default) {
                        // The rules read it first, and then the two decide who answers; without the model it is the rules alone.
                        val customers = parties.associate { it.id to it.isCustomer }
                        meant.learnt = learnt?.let { it::of }
                        MeantRead.read(MeantRead.Said(listOf(words), topics, language, state, usable, now), MeantBook(names, products, staff, places, customers::get), meant, MeantModel)
                    }
                }
                val q = read.ask
                // A word that named the man, or put him first in a which-man question: marked used (at most one write a day) on the
                // app's own scope, so closing the panel does not lose it.
                val used = read.taken ?: read.first
                if (used != null && aliases != null) AppScope.launch(Dispatchers.IO) { aliases.touch(used.id, now) }
                val again = (q as? Hudhud.Ask.Voice)?.change == Hudhud.VoiceChange.AGAIN
                val kept = if (again) lastReal.of(bookNow(), whoNow()) else null
                val book = if (kept != null) null else withContext(Dispatchers.IO) {
                    // "Forget what you learnt": said to be done only once it is; for anyone else the page about it.
                    if (MeantRead.forgets(q) && DeskAliases.mayTeach() && learnt?.forget() == true) MeantAnswer.forgotten(env)
                    else AnswerBook.answer(env, dao, q, parties)
                }
                book?.let { b -> withContext(Dispatchers.Default) { meant.shown(b) } }
                val before = lastNext
                // The reply plan (shared with the phone's sheet): read beside the reading, never fed back; the card is the book's own.
                val here = context()
                val reply = withContext(Dispatchers.Default) {
                    // The phone's one shared turn (HudhudTurn.plan, RV1 6.1). Mood words and the act are read from what he typed; a chip or
                    // a row clicked says none. "Say it again" (no card of its own) only decides whether that was a miss.
                    HudhudTurn.plan(AnswerBook.turnEnv(env), if (known == null) words else "", known == null, q, book, state, before,
                        names, products, language, AnswerBook.manualChips(env, here)) { k, a -> if (a == null) env.getString(k) else env.getString(k, a) }
                }
                val sig = reply.sig
                val frame = reply.frame
                val shown = reply.shown
                val answer = when {
                    frame.replaces -> shown.card
                    kept != null -> kept
                    else -> requireNotNull(book)
                }
                val next = withContext(Dispatchers.Default) {
                    AnswerBook.turnChips(env, here, words, q, answer, frame, names, products, topics, language, state)
                }
                // The shop's-words question under the card: the owner's alone; the list read on IO.
                val question = if (aliases == null || !DeskAliases.mayTeach()) null else withContext(Dispatchers.IO) {
                    runCatching { HudhudAliasRead.cardAfter(tap, read.heard, names, products, staff, aliases, now) }.getOrNull()
                }
                // What the talk is about now, so "uska number?" carries on (the phone's own rule).
                talk = HudhudReply.after(state, q, answer.reverent, System.currentTimeMillis(), sig, frame, answer.figure)
                // The guide is no answer to show again: "dobara" after it is still the guide.
                if (answer.voice == null && !frame.replaces) lastReal.keep(answer, bookNow(), whoNow())
                PanelAnswer(HudhudDeskEnv.forDesk(answer, env.words), next, q, read.taken, question, shown.lead, shown.tail)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (result == null) {
                waiting = false
                choosing = null
                card = AnswerBook.failed(env)
                chips = HudhudDeskEnv.labelled(env, AnswerBook.usualChips(env), null)
                shownAsk = null
                lead = null
                tail = null
                lastNext = emptyList()
            } else {
                card = result.card
                lead = result.lead
                tail = result.tail
                lastNext = result.next
                shownAsk = (result.ask as? Hudhud.Ask.Guessed)?.ask ?: result.ask
                choosing = when {
                    result.card.optionCard -> DeskChoosing(result.card, shownAsk)
                    choice != null -> choosing?.copy(opened = choice)
                    else -> null
                }
                // Choices drawn as rows in the card are not offered a second time under it.
                waiting = !result.card.optionCard && AnswerBook.waitsForChoice(shownAsk, result.card.options, result.card.choice)
                chips = HudhudDeskEnv.labelled(env, if (waiting) result.card.options else result.next + AnswerBook.usualChips(env), result.card)
                takenLine = result.taken?.let { HudhudAliasWords.takenAs(env.words, it, Format::isolate) }
                aliasCard = result.aliasCard
                // The Personal questions follow a matter of faith where he chose to see them; elsewhere they are offered once, quietly.
                personal = result.card.reverent && faith.showsPersonal
                // It changes one of his settings: not offered to a cashier (22 Dec 2026).
                if (result.card.reverent && !faith.showsPersonal && AnswerGate.hudhud() && env.faithOfferDue()) {
                    env.faithOfferTold()
                    offering = true
                }
            }
            busy = false
        }
    }

    /** A row of the card tapped: in a which-man question (BC-930), the man it names is this answer's tap. */
    fun row(a: Hudhud.Ask, words: String, party: Long) {
        val q = shownAsk
        val tap = if (q is Hudhud.Ask.DidYouMean && q.unsure == Hudhud.Unsure.PERSON && party in q.men) q to party else null
        ask(words, a, tap)
    }

    /** The opened choice closed: the same choices again, none of them open. */
    fun fold() {
        val c = choosing ?: return
        if (busy) return
        choosing = c.copy(opened = null)
        card = c.card
        shownAsk = c.ask
        waiting = false
        lead = null
        tail = null
        takenLine = null
        aliasCard = null
    }

    /** Yes under the card: the golden set (seconds, the full set on the computer) on the app's own scope, off the window's thread. */
    fun aliasYes(q: HudhudAliasRead.Card) {
        val store = aliases ?: return
        if (aliasBusy || aliasCard !== q) return
        if (!DeskAliases.mayTeach()) { aliasCard = null; return }
        aliasBusy = true
        val work = AppScope.async(Dispatchers.Default) { HudhudAliasRead.yes(store, q, System.currentTimeMillis()) }
        scope.launch {
            val r = work.await()
            aliasBusy = false
            if (aliasCard === q) aliasReply = HudhudAliasRead.yesText(env.words, q, r, Format::isolate)
        }
    }

    /** No under the card: an offer keeps nothing; "is 'X' still NAME?" answered no deletes the word, off the window's thread. */
    fun aliasNo(q: HudhudAliasRead.Card) {
        val store = aliases ?: return
        if (aliasBusy || aliasCard !== q) return
        aliasCard = null
        if (q is HudhudAliasRead.Card.Again && DeskAliases.mayTeach()) AppScope.launch(Dispatchers.IO) { HudhudAliasRead.no(store, q) }
    }

    fun send() {
        val t = input.trim()
        // While an answer is being worked out the words stay in the box (22 Dec 2026, W4-11: Enter took them away unanswered).
        if (t.isEmpty() || busy) return
        input = ""
        ask(t, null)
    }

    // A quick answer takes the place of the one before; only a question that takes its time shows him looking, so nothing flickers.
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        if (busy) delay(LOOKING_AFTER_MS)
        slow = busy
    }
    // The choices stay in sight while one of them is worked out (the phone's rule).
    val looking = busy && slow && !inRow
    val question = if (busy && !slow) askedBefore else asked
    // On a counter a cashier needs a manager's or the owner's PIN, as for the phone's Hudhud settings (22 Dec 2026).
    val pickFaith: (FaithMode) -> Unit = { mode ->
        Gates.need(Access.Permission.HUDHUD) { env.setFaithMode(mode); faith = mode; if (!mode.showsPersonal) personal = false }
    }
    // His own questions are open only when they were asked for, and only where the owner keeps them (31 Dec 2026).
    val his = personal && faith.showsPersonal
    val shownChips = if (his) HudhudDeskEnv.labelled(env, AnswerBook.personalChips(), null) else if (waiting || choosing != null) emptyList() else chips
    var allChips by remember(shownChips) { mutableStateOf(false) }
    val light = rememberHudhudLight()
    val him = rememberHudhudOnPage(busy, card, shownAsk, light, faith = personal && faith.showsPersonal || card.reverent)
    // A new answer is read from its top.
    val scroll = rememberScrollState()
    LaunchedEffect(card, looking) { scroll.scrollTo(0) }
    // This panel's head is the dialog's one title and ✕, as DialogFrame's is.
    OwnDialogHead()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = maxOf(24.dp, (maxWidth - HudhudRoom.WIDEST_DP.dp) / 2)
        val stand = HudhudRoom.chipsStand(maxHeight.value, LocalDensity.current.fontScale)
        val chipRow: @Composable () -> Unit = {
            HudhudChips(shownChips, his, question == null, allChips, { allChips = true }, { personal = it }) { a, label -> ask(label, a) }
        }
        if (settings) Column(Modifier.fillMaxSize().background(Look.layer)) {
            PanelHead(word(W.hudhud_settings), onBack = { settings = false }, onSettings = null, onClose = onClose)
            ScrollBox(Modifier.weight(1f).fillMaxWidth(), padding = PaddingValues(start = side, end = side, top = 12.dp, bottom = 20.dp), spacing = 14) {
                if (faith.showsPersonal) FluentButton(word(W.hudhud_about), { personal = true; settings = false }, icon = "ic_ask_chat")
                FaithChoice(faith, pickFaith)
                // The shop's words (P155-4): the owner's own list.
                if (aliases != null && DeskAliases.mayTeach()) AliasListSection(aliases, env.words, names, products, staff)
                LessOfHim { less -> Gates.need(Access.Permission.HUDHUD) { DeskGuests.showLess(less) } }
            }
        } else HudhudPage(
            him, light, busy,
            head = { PanelHead(word(W.hudhud_name), onBack = null, onSettings = { settings = true }, onClose = onClose) },
            words = {
                ScrollBox(Modifier.fillMaxWidth(), state = scroll, padding = PaddingValues(start = side, end = side, top = 8.dp, bottom = 14.dp), spacing = 10) {
                    if (looking) {
                        Text(question.orEmpty(), Modifier.fillMaxWidth(), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(word(W.hudhud_thinking), Modifier.fillMaxWidth(), color = Look.warn, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        return@ScrollBox
                    }
                    question?.let {
                        Text(word(W.hudhud_you_asked, Format.isolate(it)), Modifier.fillMaxWidth(), color = c.inkSoft, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                    takenLine?.let { Text(it, color = c.brandGreenText, fontSize = 12.sp) }
                    // The reply plan's lines (HudhudReply): over and under the card, never inside it.
                    lead?.let { Text(it, color = c.ink, fontSize = 14.sp) }
                    if (saidPlainly(card)) GreetingWords(card)
                    else AnswerCardView(
                        card, env, choosing, onOpen, onParty, onAutomations,
                        onPick = { a, label -> ask(label, a, choice = a) },
                        // "None of these": the next step is his own "I did not understand", asked as any chip is.
                        onNone = { label -> ask(label, Hudhud.Ask.Unknown, none = true) }, onFold = { fold() }
                    ) { a, words, party -> row(a, words, party) }
                    // Straight under the question, before anything else: its answers and "leave it", never a general question among them.
                    if (waiting) {
                        WrapRow(Modifier.fillMaxWidth(), lineGap = 8.dp) {
                            chips.forEach { (a, label) -> HudhudChip(label) { ask(label, a) } }
                            val leave = word(W.cancel)
                            HudhudChip(leave) { ask(leave, Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)) }
                        }
                    }
                    tail?.let { Text(it, color = c.textMuted, fontSize = 13.sp) }
                    aliasCard?.let { q ->
                        AliasAskRow(HudhudAliasRead.text(env.words, q, Format::isolate), aliasReply, aliasBusy, { aliasYes(q) }, { aliasNo(q) })
                    }
                    if (offering) {
                        Text(word(W.hudhud_faith_offer_pc), color = c.textMuted, fontSize = 13.sp)
                        FluentButton(word(W.hudhud_faith_offer_yes), {
                            Gates.need(Access.Permission.HUDHUD) {
                                env.setFaithMode(FaithMode.REVEALED)
                                faith = FaithMode.REVEALED
                                personal = true
                                offering = false
                            }
                        }, kind = ButtonKind.SUBTLE)
                        // The offer names this choice as the one below it; at any other time it is in his settings.
                        FaithChoice(faith, pickFaith)
                    }
                    if (!stand) chipRow()
                }
            },
            chips = { if (stand && shownChips.isNotEmpty()) ScrollBox(Modifier.fillMaxWidth(), padding = PaddingValues(start = side, end = side, top = 4.dp, bottom = 4.dp)) { chipRow() } },
            foot = {
                FluentField(
                    input, { input = it },
                    modifier = Modifier.fillMaxWidth().padding(start = side, end = side, top = 8.dp, bottom = 18.dp),
                    placeholder = word(W.hudhud_ask),
                    singleLine = true,
                    keyboardActions = KeyboardActions(onDone = { send() }),
                    trailing = { RoundSend(enabled = !busy && input.isNotBlank()) { send() } },
                    round = true
                )
            }
        )
    }
}

/** How long a question may take before he is shown looking: a shorter wait is not seen as one. */
private const val LOOKING_AFTER_MS = 180L

/** The panel's one line at the top: the title in the middle, the way back (from his settings) at its start, his settings and the ✕ at its end. */
@Composable
private fun PanelHead(title: String, onBack: (() -> Unit)?, onSettings: (() -> Unit)?, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    // The ✕ asks first when a form in the panel holds typing, as Esc does (L005).
    val close = guardedClose(onClose)
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(72.dp)) { if (onBack != null) HeadButton("ic_arrow_back", word(W.back), onBack) }
        Text(title, Modifier.weight(1f), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.width(72.dp), horizontalArrangement = Arrangement.End) {
            if (onSettings != null) HeadButton("ic_tune", word(W.hudhud_settings), onSettings)
            HeadButton("ic_close", word(W.close), close)
        }
    }
}

/** A quiet round button of the head: one glyph, named for the keyboard, the screen reader and the hover tip. */
@Composable
private fun HeadButton(icon: String, name: String, onClick: () -> Unit) {
    HoverTip(name) {
        Box(Modifier.size(36.dp).press(CircleShape, name = name, onClick = onClick), contentAlignment = Alignment.Center) {
            Glyph(icon, LocalRoshanColors.current.inkSoft, if (icon == "ic_close") 14 else 18)
        }
    }
}

/** Send, round, inside the end of the box. It is the panel's answer to Ctrl+Enter, as the accent button of a dialog's foot is. */
@Composable
private fun RoundSend(enabled: Boolean, onClick: () -> Unit) {
    val answer = LocalDialogChrome.current?.answer
    val click = rememberUpdatedState(if (enabled) onClick else null)
    DisposableEffect(answer) {
        val read = { click.value }
        answer?.add(read)
        onDispose { answer?.remove(read) }
    }
    val name = word(W.hudhud_send)
    HoverTip(name) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(eased(if (enabled) Look.action else Look.subtle))
                .then(if (enabled) Modifier.border(1.dp, Look.actionEdge, CircleShape) else Modifier)
                .press(CircleShape, wash = Color.Black.copy(alpha = 0.14f), enabled = enabled, name = name, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Glyph("ic_hudhud_send", if (enabled) Look.onAction else LocalRoshanColors.current.textMuted, 17) }
    }
}

/** A question to choose, on his page: round, the card's own fill and edge, so it is seen on the page by day and by night. */
@Composable
private fun HudhudChip(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier.clip(CircleShape).background(Look.layer).border(1.dp, Look.strokeCard, CircleShape).press(CircleShape, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = LocalRoshanColors.current.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
    )
}

/**
 * The questions offered: four while he only greets, three under an answer, the rest behind "More" (BC-2951, the phone's rule); they wrap, and none
 * stands past the edge. The two tabs, the shop's questions and [his] own, are there only while his own are open (31 Dec 2026, the owner's word).
 */
@Composable
private fun HudhudChips(
    chips: List<Pair<Hudhud.Ask, String>>, his: Boolean, greeting: Boolean, all: Boolean, onAll: () -> Unit,
    onPersonal: (Boolean) -> Unit, onAsk: (Hudhud.Ask, String) -> Unit
) {
    if (chips.isEmpty()) return
    val few = if (greeting) com.innovation313.roshankhata.ui.ChipRows.OPENING else com.innovation313.roshankhata.ui.ChipRows.ANSWER
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (his) WrapRow {
            FluentPill(word(W.hudhud_tab_ask), false) { onPersonal(false) }
            FluentPill(word(W.hudhud_tab_personal), true) { onPersonal(true) }
        }
        WrapRow(lineGap = 8.dp) {
            (if (all) chips else chips.take(few)).forEach { (a, label) -> HudhudChip(label) { onAsk(a, label) } }
            if (!all && chips.size > few) HudhudChip(word(W.more_options), onAll)
        }
    }
}

/** A greeting and nothing more: it is said to the owner, large and in the middle, and stands in no card. */
private fun saidPlainly(card: AnswerCard): Boolean =
    card.greets && !card.optionCard && card.pictures.isEmpty() && card.figure == null && card.tookAs == null && card.rows.isEmpty() && card.verses.isEmpty() &&
        card.open == null && card.openParty == null && !card.automations

@Composable
private fun GreetingWords(card: AnswerCard) {
    val c = LocalRoshanColors.current
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        card.label?.let { Text(it, Modifier.fillMaxWidth(), color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
        card.lines.forEach { Text(it, Modifier.fillMaxWidth(), color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center) }
    }
}

/** Matters of faith and his own story, on this computer ([FaithMode], the phone's row in his settings): folded away until asked for. */
@Composable
private fun FaithChoice(now: FaithMode, onPick: (FaithMode) -> Unit) {
    val c = LocalRoshanColors.current
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FluentButton(word(W.hudhud_faith_mode_title), { open = !open }, kind = ButtonKind.SUBTLE)
        if (open) {
            Text(word(W.hudhud_faith_choose), color = c.textMuted, fontSize = 12.sp)
            PillRow(Modifier.fillMaxWidth()) {
                FluentPill(word(W.hudhud_faith_mode_quiet), now == FaithMode.QUIET) { onPick(FaithMode.QUIET) }
                FluentPill(word(W.hudhud_faith_mode_tab), now == FaithMode.REVEALED) { onPick(FaithMode.REVEALED) }
                FluentPill(word(W.hudhud_faith_mode_full), now == FaithMode.FULL) { onPick(FaithMode.FULL) }
            }
            // What the one picked does, in a line; the rest only where it is so (the phone's own words, its settings sheet).
            Text(
                listOfNotNull(
                    word(when (now) { FaithMode.QUIET -> W.hudhud_faith_quiet_line; FaithMode.REVEALED -> W.hudhud_faith_tab_line; FaithMode.FULL -> W.hudhud_faith_full_line }),
                    if (ShopCountry.current != ShopCountry.PAKISTAN) word(W.hudhud_faith_abroad) else null, word(W.hudhud_faith_device_pc)
                ).joinToString(" "), color = c.textMuted, fontSize = 12.sp
            )
        }
    }
}

/** A question answered: the card, the chips after it, what it was read as, the word that named the man, the question under it. */
private class PanelAnswer(
    val card: AnswerCard, val next: List<Hudhud.Ask>, val ask: Hudhud.Ask,
    val taken: com.innovation313.roshankhata.data.Alias?, val aliasCard: HudhudAliasRead.Card?,
    /** The reply plan's lead and tail lines, in the app's language (null: none). */
    val lead: String? = null, val tail: String? = null
)

/** The card's frame, and in it the answer; with choices as rows the answer stands in the one that was clicked ([HudhudChoiceRows]). */
@Composable
private fun AnswerCardView(
    card: AnswerCard,
    env: HudhudDeskEnv,
    choosing: DeskChoosing?,
    onOpen: (Section, DeskStart?) -> Unit,
    onParty: (Long, OpenWith.EntryForm?) -> Unit,
    onAutomations: () -> Unit,
    onPick: (Hudhud.Ask, String) -> Unit,
    onNone: (String) -> Unit,
    onFold: () -> Unit,
    onAsk: (Hudhud.Ask, String, Long) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().shadow(6.dp, shape, clip = false).clip(shape).background(Look.layer).border(1.dp, Look.strokeCard, shape).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val answer: @Composable () -> Unit = { AnswerCardWords(card, env, onOpen, onParty, onAutomations, onAsk) }
        if (choosing != null) HudhudChoiceRows(choosing, env, onPick, onNone, onFold, answer) else answer()
    }
}

/** What the card says: what it was taken as, the heading and figure, its lines, pictures, verses and rows, and its one button. */
@Composable
private fun AnswerCardWords(
    card: AnswerCard,
    env: HudhudDeskEnv,
    onOpen: (Section, DeskStart?) -> Unit,
    onParty: (Long, OpenWith.EntryForm?) -> Unit,
    onAutomations: () -> Unit,
    /** A row that answers a question when clicked: its question, its words, and the customer it names (0: none). */
    onAsk: (Hudhud.Ask, String, Long) -> Unit
) {
    val c = LocalRoshanColors.current
    val figureColour = when (card.mood) {
        AnswerCard.Mood.GOOD -> c.brandGreenText
        AnswerCard.Mood.CARE -> Look.warn
        AnswerCard.Mood.CALM -> c.ink
    }
    // Home's eye closed: a card of pictures draws neither them nor an amount (the other cards are as they were).
    val hidden = card.pictures.isNotEmpty() && env.balancesHidden()
    val face = com.innovation313.roshankhata.ui.HudhudCardLook.person(card.pictures)
    fun shy(text: String) = if (hidden) com.innovation313.roshankhata.ui.HudhudCardLook.hide(text) else text
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        card.tookAs?.let { Text(it, color = c.textMuted, fontSize = 12.sp) }
        if (face != null) {
            val whose = card.openParty ?: face.whoId
            HudhudPersonPicture(card, face, hidden, whose?.let { id -> { onParty(id, card.openWith as? OpenWith.EntryForm) } })
            return@Column
        }
        if (card.pictures.isNotEmpty()) HudhudPictureRows(card, hidden)
        // The day's greeting is said to him, not a heading over figures (BC-1596).
        card.label?.takeUnless { card.optionCard || card.pictures.isNotEmpty() }?.let {
            if (card.greets) Text(it, color = c.ink, fontSize = 16.sp)
            else Text(it, color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        card.figure?.let { Text(if (hidden && card.money) com.innovation313.roshankhata.ui.HudhudCardLook.MASK else it, color = figureColour, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
        // The short part first; "Details" opens the rest in place (BC-1560).
        // The choices' heading has the card's own lines under it (HudhudChoiceRows).
        val lines = if (card.optionCard) emptyList() else card.lines
        val short = HudhudShort.of(card.label, lines, card.ask, card.mood == AnswerCard.Mood.CARE, card.choice, card.openParty != null)
        var all by remember(card) { mutableStateOf(false) }
        // Under a figure that needs care the first line says why ("5 din se late"): an amber dot stands before it, and the words say it too.
        val why = card.mood == AnswerCard.Mood.CARE && card.figure != null
        (if (all) lines else short.lines).map(::shy).forEachIndexed { i, line ->
            if (why && i == 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).background(Look.gold, CircleShape))
                Text(line, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            } else Text(line, color = c.ink, fontSize = 14.sp)
        }
        if (!all && short.folded > 0) {
            val more = plural(WP.hudhud_details_more, short.folded, short.folded)
            Text(
                word(W.hudhud_details), Modifier.clip(Look.ctl).clickable { all = true }.padding(vertical = 6.dp).semantics { contentDescription = more },
                color = c.brandGreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        if (card.verses.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(Look.ctl).background(Look.subtle).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                card.verses.forEach { v ->
                    // The Quran's Arabic always reads right to left, whatever the window's language.
                    Text(
                        v.arabic, Modifier.fillMaxWidth(), color = c.ink, fontSize = 18.sp,
                        style = TextStyle(textDirection = TextDirection.Rtl), textAlign = TextAlign.Start
                    )
                    Text(v.surah + " " + v.ref, color = c.textMuted, fontSize = 12.sp)
                }
            }
            card.verseNote?.let { Text(it, color = c.textMuted, fontSize = 12.sp) }
        }
        card.rows.forEach { r ->
            // Read into locals: properties of a class from another module are not smart-cast.
            val rowAsk = r.ask
            val screen = r.open?.let { HudhudDeskEnv.sectionOf(it) }
            val entry = r.amount?.let { OpenWith.EntryForm(it, r.isGiven, r.time, r.note) }
            val go: (() -> Unit)? = when {
                rowAsk != null -> { -> onAsk(rowAsk, r.name, r.partyId) }
                r.partyId > 0 -> { -> onParty(r.partyId, entry) }
                screen != null -> { -> onOpen(screen, null) }
                else -> null
            }
            Row(
                Modifier.fillMaxWidth().clip(Look.ctl).then(if (go != null) Modifier.press(Look.ctl, onClick = go) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    r.sub?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
                if (r.figure.isNotEmpty()) Text(r.figure, color = c.ink, fontSize = 14.sp, maxLines = 1, softWrap = false)
            }
        }
        // The card's one button: the customer's page (with the entry form filled in when offered), the page it comes from,
        // or the automations' window. None for a page the computer does not have, nor for his voice settings (no voice here).
        val open = card.open?.let { HudhudDeskEnv.sectionOf(it) }
        val party = card.openParty
        val form = card.openWith as? OpenWith.EntryForm
        val action: (() -> Unit)? = when {
            party != null -> { -> onParty(party, form) }
            card.automations -> onAutomations
            open != null -> { -> onOpen(open, HudhudDeskEnv.startOf(card.openWith)) }
            else -> null
        }
        if (action != null && !card.voiceSettings && !card.optionCard) {
            Box(
                Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 44.dp).clip(Look.card).background(Look.action).border(1.dp, Look.actionEdge, Look.card)
                    .press(Look.card, wash = Color.Black.copy(alpha = 0.14f), onClick = action).padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(word(card.openLabel ?: W.vq_open), color = Look.onAction, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
