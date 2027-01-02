package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.AnswerCard.Mood
import com.innovation313.roshankhata.data.AnswerCard.Row
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.screens.ReportPeriod
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.NameSearch
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Hudhud's answers (12 Nov 2026): what each [Hudhud.Ask] comes to, read from the open shop's book by the very rule
 * the screen it names reads it with — the sale by [KhataDao.salesTotalBetween] over the day and the month Insights
 * uses, the profit by [Profit.thisMonth], what is to get and to give by [PartyTotals] as Home adds it up, the drawer
 * by [DayCloseMath.drawerByTheBooks] as Close the day, the backup by the bell's own notes — so Hudhud and the screen
 * he names can never disagree. Every answer only READS. A figure behind the REPORTS right is not shown to a cashier;
 * he is told who can see it instead.
 */
object AnswerBook {

    /** A help page Hudhud can point to: a question from Help, or a feature's first-open sheet. */
    /**
     * [gate] is the screen whose own gate the page tells ([AnswerGate.pageLimit]): the screen it opens, or — for the
     * pages that only say where a screen is (`open = null`) — that screen's class.
     */
    class Page(val key: String, val title: String, val body: String, val open: ScreenId?, val gate: ScreenId? = open)

    val PAGES: List<Page> by lazy {
        listOf(
            Page("faq_backup", W.faq_q_backup, W.faq_a_backup, ScreenId.BACKUP),
            Page("faq_restore", W.faq_q_restore, W.faq_a_restore, ScreenId.BACKUP),
            Page("faq_business", W.faq_q_business, W.faq_a_business, ScreenId.BUSINESS_SWITCH),
            Page("faq_snapshot", W.faq_q_snapshot, W.faq_a_snapshot, ScreenId.SNAPSHOTS),
            Page("faq_lock", W.faq_q_lock, W.faq_a_lock, null),
            Page("faq_hide", W.faq_q_hide, W.faq_a_hide, null),
            Page("faq_percent", W.faq_q_percent, W.faq_a_percent, ScreenId.CALCULATOR),
            Page("faq_delete", W.faq_q_delete, W.faq_a_delete, ScreenId.RECYCLE_BIN),
            Page("faq_language", W.faq_q_language, W.faq_a_language, ScreenId.LANGUAGE),
            Page("faq_data", W.faq_q_data, W.faq_a_data, null)
        ) + FEATURES.map { Page(FEATURE + it.key, it.title, it.body, it.screen) } + listOf(
            // 13 Nov 2026 (Brain v2): every screen the owner may ask for by name, with its own title and words, so
            // "invoice kahan hai" or "rate list kholo" opens it — those without a first-open sheet of their own.
            Page("screen_khata", W.coach_title_nav_khata, W.coach_desc_nav_khata, ScreenId.KHATA),
            Page("screen_bills", W.coach_title_bills, W.coach_desc_bills, ScreenId.BILLS),
            Page("screen_products", W.coach_title_products, W.coach_desc_products, ScreenId.PRODUCTS),
            Page("screen_insights", W.coach_title_insights, W.coach_desc_insights, ScreenId.INSIGHTS),
            Page("screen_card", W.coach_title_bizcard, W.coach_desc_bizcard, ScreenId.BUSINESS_CARD),
            Page("screen_calc", W.coach_title_calc, W.coach_desc_calc, ScreenId.CALCULATOR),
            Page("screen_zakat", W.tile_zakat, W.zakat_subtitle, ScreenId.ZAKAT),
            Page("screen_rates", W.rate_list_title, W.rate_list_subtitle, ScreenId.RATE_LIST),
            Page("screen_purchase_rates", W.sr_title, W.sr_subtitle, ScreenId.SUPPLIER_RATES),
            Page("screen_cashflow", W.cf_title, W.cf_subtitle, ScreenId.CASH_FLOW),
            Page("screen_sales_report", W.sales_report_title, W.sales_report_title, ScreenId.SALES_REPORT),
            Page("screen_posters", W.poster_title, W.poster_subtitle, ScreenId.POSTER),
            Page("screen_seasons", W.tile_seasons, W.season_subtitle, ScreenId.SEASONS),
            Page("screen_schemes", W.schemes_title, W.schemes_subtitle, ScreenId.SCHEMES),
            Page("screen_audit", W.audit_title, W.audit_subtitle, ScreenId.AUDIT),
            Page("screen_lapsed", W.lapsed_title, W.lapsed_title, ScreenId.LAPSED),
            Page("screen_aging", W.aging_title, W.aging_title, ScreenId.AGING),
            Page("screen_bin", W.tile_bin, W.faq_a_delete, ScreenId.RECYCLE_BIN),
            // 14 Nov 2026 (#32): the six screens that had no how-to page, by the owner's tiers. The OPEN tier (Help,
            // Mera Khata, Payment voice) says what the screen is and where it is, and opens it; the screen asks its own
            // gate (AccessUi), so Hudhud only points. The NEVER tier (Duplicates, Helper's phone, Heir Access) only
            // says where it is and what it does — `open = null`, he never opens it: a merge, a copy of the whole book
            // and an heir's key are the owner's own taps. Their words are the screens' own sentences (already in nine
            // languages) put together in hudhud_page_*, so the page says what the screen says. The titles are also
            // names and shop words, so Hudhud.isFeaturePage keeps them out of the feature words.
            Page("screen_duplicates", W.duplicate_customers, W.hudhud_page_duplicates, null, ScreenId.DUPLICATE_CUSTOMERS),
            Page("screen_help", W.help_support, W.hudhud_page_help, ScreenId.HELP),
            Page("screen_mera_khata", W.mera_khata_title, W.mera_khata_help, ScreenId.MERA_KHATA),
            Page("screen_payment_voice", W.paisa_title, W.hudhud_page_paisa, ScreenId.PAYMENT_VOICE),
            Page("screen_viewer", W.viewer_menu, W.hudhud_page_viewer, null, ScreenId.VIEWER),
            Page("screen_waris", W.waris_title, W.hudhud_page_waris, null, ScreenId.WARIS),
            // The shop's side of the khata link (the customer's side is screen_mera_khata): where to send it and what the
            // customer gets. It opens the Khata list, where the customer is picked, as the customer QR's page does. A
            // "how do I send a link" question was otherwise taken to Mera Khata, the page for receiving one.
            Page("faq_khata_link", W.clink_menu, W.hudhud_page_khata_link, ScreenId.KHATA),
            // BC-1542 (19 Dec 2026): the shop's profile — name, phone, address, logo, signature, stamp — had no page, so "dukan ka logo
            // kaise lagate hain" opened the percent or the business page. It opens the Business Profile, which says what it holds. The
            // morning greeting's switch (More → Morning greeting) had none either: "subah ka salaam band karo" was read as a salaam.
            // The greeting is a sheet, not a screen: the page only says where it is (`open = null`).
            Page("screen_profile", W.business_profile, W.hudhud_page_profile, ScreenId.BUSINESS_SETTINGS),
            Page("screen_greeting", W.hudhud_greet_title, W.hudhud_page_greeting, null)
        )
    }

    /**
     * The feature sheets' pages (the phone's first-open sheets, FeatureIntro.Topic, in its order): each sheet's key, title
     * and body words, and the page Hudhud opens for it. Shared, so the computer's Hudhud knows the same pages; the phone's
     * HudhudFeaturePagesTest holds this list to FeatureIntro.Topic (the same keys, words and order), so a sheet added
     * there fails the build's tests until it is added here with its page.
     */
    class Feature(val key: String, val title: String, val body: String, val screen: ScreenId)

    val FEATURES: List<Feature> = listOf(
        Feature("counter", W.pos_title, W.intro_counter_body, ScreenId.COUNTER_SALE),
        Feature("documents", W.documents_title, W.intro_documents_body, ScreenId.INVOICES),
        Feature("cashbook", W.coach_title_nav_cashbook, W.intro_cashbook_body, ScreenId.CASHBOOK),
        Feature("cheques", W.coach_title_nav_cheques, W.intro_cheques_body, ScreenId.CHEQUES),
        Feature("customer_qr", W.customer_qr, W.intro_qr_body, ScreenId.KHATA),
        Feature("staff", W.staff_title, W.intro_staff_body, ScreenId.STAFF),
        Feature("plans", W.coach_title_nav_plans, W.intro_plans_body, ScreenId.PLANS),
        Feature("followup", W.followup_title, W.intro_followup_body, ScreenId.FOLLOW_UP),
        Feature("backup", W.coach_title_backup, W.intro_backup_body, ScreenId.BACKUP),
        Feature("orders", W.po_title, W.intro_orders_body, ScreenId.ORDERS),
        Feature("expiry", W.coach_title_stock, W.intro_expiry_body, ScreenId.EXPIRING),
        Feature("radar", W.radar_title, W.intro_radar_body, ScreenId.FOLLOW_UP)
    )

    /**
     * The help pages as Hudhud matches a question against them: each in the app's language and in English, and in
     * both Urdu scripts when the app speaks Urdu (people type Roman Urdu on an Urdu phone, and the other way round).
     */
    fun topics(context: AnswerEnv): List<Hudhud.Topic> {
        val app = context.locale
        val tongues = buildList {
            add(context)
            add(localized(context, Locale.ENGLISH))
            if (app.language == "ur") {
                add(localized(context, Locale("ur")))
                add(localized(context, Locale.forLanguageTag("ur-Latn")))
            }
        }
        return PAGES.map { p ->
            Hudhud.Topic(
                p.key,
                tongues.joinToString(" ") { it.getString(p.title) },
                tongues.joinToString(" ") { it.getString(p.body) },
                // A feature's or a screen's title is never a customer's name; a question's may be (محفوظ, "keep"), and so
                // may the title of a screen called what a person is (Waris, Madad): one rule, shared with the tests.
                feature = Hudhud.isFeaturePage(p.key)
            )
        }
    }

    private fun localized(context: AnswerEnv, locale: Locale): AnswerEnv = context.inLanguage(locale)

    /** What Hudhud says when his sheet opens. */
    fun hello(context: AnswerEnv) = AnswerCard(
        Mood.CALM,
        label = greeting(context), greets = true,
        lines = listOf(context.getString(W.hudhud_hello)),
        spoken = { w -> spokenGreeting(w) + " " + w.getString(W.hudhud_hello) }
    )

    /**
     * His own introduction when his face is tapped (13 Nov 2026, the owner: "tap karein to wo bole, main Hudhud hoon,
     * aap mujh se poochhein"): who he is and to ask; the day's first time with the greeting and the owner's name.
     */
    fun intro(context: AnswerEnv, greet: Boolean): AnswerCard {
        // The first time he meets the owner (14 Nov 2026, the owner: "data mehfooz hai, ye bhi bataye — professionally,
        // har baat pe nahi"): once, that the book stays on this phone; after that only when asked ("data mehfooz hai?").
        val privacy = context.privacyDue()
        if (privacy) context.privacyTold()
        return AnswerCard(
            Mood.CALM,
            label = greeting(context), greets = true,
            lines = listOfNotNull(context.getString(W.hudhud_intro), if (privacy) context.getString(W.hudhud_privacy_once) else null),
            spoken = { w ->
                (if (greet) spokenGreeting(w) + " " else "") + w.getString(W.hudhud_intro) +
                    (if (privacy) " " + w.getString(W.hudhud_privacy_once) else "")
            }
        )
    }

    /**
     * What he says when the book could not be read: that, in words ([HudhudReadFailure.words]) — never "I could not find this",
     * which says the book was read and held nothing. The platforms show it for any exception an answer let through
     * (the phone's sheet, the computer's panel), which is why no read in this layer is caught on its own (stage 7, F2).
     */
    fun failed(context: AnswerEnv) = AnswerCard(Mood.CARE, lines = listOf(HudhudReadFailure.words { context.getString(it) }))

    suspend fun answer(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask, parties: List<PartyWithBalance>): AnswerCard {
        val card = read(context, dao, ask, parties)
        // Live sync's freshness (F1): said once, on the whole card, never on the halves of a Both or the inside of a guess.
        if (!readsFigures(ask) || card.choice) return card
        val seen = HudhudReadFailure.bestEffort<Long?>(null) { context.syncSeenAt() }
        return syncNote(context, seen)?.let { card.copy(syncNote = it) } ?: card
    }

    /** [answer] without the sync line: the halves of a Both and the inside of a guess are read through it. */
    internal suspend fun read(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask, parties: List<PartyWithBalance>): AnswerCard {
        // The one door every ask passes before the book is read (15 Nov 2026): a span he cannot give is never read as
        // another, however the ask came (a chip, an answer repeated, a question carried on).
        val within = Hudhud.keepWithinReach(ask)
        return answerOf(context, dao, within, parties).let { if (it.ask == null) it.copy(ask = within) else it }
    }

    // ------------------------------------------------------------------------------------- F1: live sync's freshness line

    /** A paired device not heard from for longer than this: a figure answer says when the last sync was (F1, 19 Dec 2026). */
    const val SYNC_STALE_MS = 30 * 60_000L

    /**
     * The newest moment a paired device was heard from, from live sync's own state ([LiveSync.state], read only): null when live
     * sync is off, no device is paired (a one-device shop) or none was ever heard from. The platforms' [AnswerEnv.syncSeenAt].
     */
    fun syncSeenOf(state: LiveSync.State?): Long? = state?.takeIf { it.on }?.peers?.mapNotNull { it.seen }?.maxOrNull()

    /**
     * The one line under a figure answer when the other devices' entries may be missing (F1): the last sync [seen] longer ago than
     * [SYNC_STALE_MS] by the answers' own clock ([AnswerEnv.now]); null when fresh, never synced, or no device is paired. Minutes
     * under an hour, hours under two days, else days. Polite and plain: it says what the figure holds, no blame, no hedge.
     */
    fun syncNote(c: AnswerEnv, seen: Long?): String? {
        if (seen == null || seen <= 0L) return null
        val age = c.now() - seen
        if (age <= SYNC_STALE_MS) return null
        val minutes = age / 60_000L
        val hours = minutes / 60L
        val ago = when {
            hours < 1 -> c.quantity(WP.hudhud_sync_minutes, minutes.toInt(), minutes.toInt())
            hours < 48 -> c.quantity(WP.hudhud_sync_hours, hours.toInt(), hours.toInt())
            else -> (hours / 24L).toInt().let { d -> c.quantity(WP.radar_days, d, d) }
        }
        return c.getString(W.hudhud_sync_stale, ago)
    }

    /**
     * The readings whose answer reads the book's money, goods or status (F1): only these carry the sync line. Help, talk, the
     * clock, the app's own settings and counts, look and voice changes, and every question back never do.
     */
    fun readsFigures(ask: Hudhud.Ask): Boolean {
        // Written without "Hudhud.Ask.<kind> ->" on purpose: HudhudRolesTableTest finds each kind's dispatch line in this file by it.
        val inner = (ask as? Hudhud.Ask.Now)?.ask ?: (ask as? Hudhud.Ask.Guessed)?.ask
        if (inner != null) return readsFigures(inner)
        if (ask is Hudhud.Ask.Both) return readsFigures(ask.first) || readsFigures(ask.second)
        if (ask is Hudhud.Ask.Compare) return readsFigures(ask.first) || readsFigures(ask.second)
        if (ask is Hudhud.Ask.Meant) return ask.meaning.door == "book"
        return ask::class in FIGURE_ASKS || ask == Hudhud.Ask.Today || ask == Hudhud.Ask.Drawer || ask == Hudhud.Ask.Qarz
    }

    private val FIGURE_ASKS = setOf(
        Hudhud.Ask.Figure::class, Hudhud.Ask.Period::class, Hudhud.Ask.Moved::class, Hudhud.Ask.Parties::class, Hudhud.Ask.Person::class,
        Hudhud.Ask.Goods::class, Hudhud.Ask.Status::class, Hudhud.Ask.Deliveries::class, Hudhud.Ask.Activity::class,
        Hudhud.Ask.Collected::class, Hudhud.Ask.Cashbook::class, Hudhud.Ask.Returns::class, Hudhud.Ask.Counter::class,
        Hudhud.Ask.TopGoods::class, Hudhud.Ask.Rank::class, Hudhud.Ask.Tally::class, Hudhud.Ask.Cheque::class, Hudhud.Ask.Limit::class,
        Hudhud.Ask.Cheapest::class, Hudhud.Ask.OnDays::class, Hudhud.Ask.Why::class, Hudhud.Ask.Took::class, Hudhud.Ask.Trend::class,
        Hudhud.Ask.WhenPays::class, Hudhud.Ask.Record::class
    )

    private suspend fun answerOf(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask, parties: List<PartyWithBalance>): AnswerCard =
        when (ask) {
            is Hudhud.Ask.Figure -> figure(context, dao, ask.kind, parties)
            is Hudhud.Ask.Period -> period(context, dao, ask.measure, ask.window)
            is Hudhud.Ask.Moved -> moved(context, dao, ask.ids, ask.window, ask.got, parties)
            is Hudhud.Ask.Entry -> entry(context, ask, parties)
            is Hudhud.Ask.WhenPays -> whenPays(context, dao, ask.ids, parties)
            Hudhud.Ask.Today -> today(context, dao, parties)
            is Hudhud.Ask.Parties -> named(context, ask.ids, parties)
            is Hudhud.Ask.Help -> help(context, ask.key)
            Hudhud.Ask.BackupStatus -> sealNote(context, dao, backup(context))
            Hudhud.Ask.Drawer -> drawer(context, dao)
            // S3.4 (19 Dec 2026): a greeting is answered in one short line (the salaam back and what to ask, together).
            Hudhud.Ask.Salaam -> AnswerCard(
                Mood.GOOD,
                lines = listOf(addressed(context, W.hudhud_salaam_reply) + " " + context.getString(W.hudhud_hello))
            )
            Hudhud.Ask.Hello -> AnswerCard(Mood.CALM, lines = listOf(context.getString(W.hudhud_hello)))
            Hudhud.Ask.Abilities -> abilities(context)
            is Hudhud.Ask.Chat -> chat(context, ask)
            Hudhud.Ask.Unknown -> unknown(context)
            is Hudhud.Ask.OffTopic -> offTopic(context, ask)
            // Brain v2 (13 Nov 2026): the wider knowledge, each by its screen's own rule (AnswerFacts).
            is Hudhud.Ask.Person -> AnswerFacts.person(context, dao, ask.ids, ask.facet, parties, ask.window)
            is Hudhud.Ask.Goods -> if (ask.margin) AnswerSmallSums.margin(context, dao, ask.ids) else AnswerFacts.goods(context, dao, ask.ids, ask.facet, ask.window)
            is Hudhud.Ask.Shop -> AnswerFacts.shop(context, ask.facet)
            is Hudhud.Ask.About -> AnswerFacts.about(context, ask.topic, parties)
            Hudhud.Ask.Clock -> AnswerFacts.clock(context)
            is Hudhud.Ask.Count -> AnswerFacts.count(context, dao, ask.thing, ask.window, parties)
            is Hudhud.Ask.Status -> AnswerFacts.status(context, dao, ask.of, parties, ask.cheques)
            is Hudhud.Ask.Deliveries -> AnswerFacts.deliveries(context, dao, ask.window)
            is Hudhud.Ask.Activity -> AnswerFacts.activity(context, dao, ask.window)
            is Hudhud.Ask.Collected -> AnswerFacts.collected(context, dao, ask.window)
            is Hudhud.Ask.NeedName -> AnswerFacts.needName(context, dao, ask.facet, parties, ask.heard)
            is Hudhud.Ask.Cashbook -> if (ask.spent) AnswerSmallSums.expenses(context, dao, ask.window, ask.kind) else AnswerFacts.cashbook(context, dao, ask.window)
            is Hudhud.Ask.Returns -> AnswerFacts.returns(context, dao, ask.window)
            is Hudhud.Ask.Counter -> if (ask.average) AnswerSmallSums.average(context, dao, ask.window) else AnswerCounterFacts.answer(context, dao, ask)
            is Hudhud.Ask.Act -> act(context, ask.move)
            is Hudhud.Ask.Voice -> voiceChange(context, ask.change)
            is Hudhud.Ask.TopGoods -> AnswerFacts.topGoods(context, dao, ask.window)
            Hudhud.Ask.Qarz -> AnswerFacts.qarz(context, dao, parties)
            Hudhud.Ask.Automations -> AnswerFacts.automations(context)
            is Hudhud.Ask.NeedGoods -> AnswerFacts.needGoods(context, dao, ask.facet, ask.code)
            is Hudhud.Ask.Paper -> AnswerFacts.paper(context, dao, ask.of, ask.ids, parties)
            // Said, the name is only offered (16 Nov 2026, audit S-05): it is kept once the card's Save is tapped.
            is Hudhud.Ask.CallMe -> if (ask.save) callMe(context, ask.name) else callMeOffer(context, ask.name)
            is Hudhud.Ask.OnDays -> onDays(context, dao, ask, parties)
            is Hudhud.Ask.Both -> both(context, dao, ask, parties)
            is Hudhud.Ask.Compare -> compare(context, dao, ask)
            // "Why" about a figure of the book (16 Nov 2026, audit T8): facts only, by the figures' own rules.
            is Hudhud.Ask.Why -> AnswerWhy.answer(context, dao, ask)
            // The business advisor (25 Nov 2026, plan H5): the sales trend, whom to chase first, the next 30 days — REPORTS.
            is Hudhud.Ask.Trend -> AnswerAdvisor.trend(context, dao, ask)
            is Hudhud.Ask.Advise -> AnswerAdvisor.advise(context, dao, ask, parties)
            // Business knowledge and the plan's limits (Marhala 9, 26 Nov 2026): no book is read.
            is Hudhud.Ask.Knowledge -> AnswerKnowledge.answer(context, ask)
            is Hudhud.Ask.Entries -> entries(context, ask, parties)
            // A customer and a product in one question, and talk about past chats (17 Nov 2026, audit L004).
            is Hudhud.Ask.Took -> AnswerQ.took(context, dao, ask, parties)
            // Round 4 (4 Dec 2026): the D57/D59 rankings (REPORTS) and the D61 counts (the customers' counts REPORTS, the goods' open).
            is Hudhud.Ask.Rank -> AnswerFacts.rank(context, dao, ask.q, ask.goods, parties)
            is Hudhud.Ask.Tally -> AnswerFacts.tally(context, dao, ask.q, ask.goods, parties)
            // Wave 2 (4 Dec 2026): D63 cheque validity / kind, D58 limit room / advice / habit, D60 the cheapest supplier — REPORTS.
            is Hudhud.Ask.Cheque -> AnswerFacts.cheque(context, dao, ask, parties)
            is Hudhud.Ask.Limit -> AnswerFacts.limit(context, dao, ask, parties)
            is Hudhud.Ask.Cheapest -> AnswerFacts.cheapest(context, dao, ask)
            // 7 Dec 2026: an account asked to be deleted is told where (Hudhud deletes nothing, BC-805); the owner's notebook read (BC-807).
            is Hudhud.Ask.Remove -> AnswerFacts.remove(context, ask.ids, parties)
            is Hudhud.Ask.Notebook -> AnswerFacts.notebook(context, ask, parties)
            // Track A (19 Dec 2026): whether an account of a name exists; the account offered as a tap, never opened by itself.
            is Hudhud.Ask.Exists -> exists(context, ask, parties)
            // Track E (19 Dec 2026): whom to remind today (Follow-up's list), what to order (the Orders screen's low-stock lines).
            // RV1 4.4 (19 Dec 2026, the lead's choice): "kis se paise maangun?" and "pehle kis se paise maangun?" are one intent and get
            // ONE list — the chase list (dues by age, the Radar's late first), the very card of Advise(CHASE). Follow-up's own day list stays
            // on its screen (the card's Open).
            Hudhud.Ask.Remind -> AnswerAdvisor.advise(context, dao, Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE), parties)
            is Hudhud.Ask.Reorder -> AnswerAhead.reorder(context, dao, ask, parties)
            Hudhud.Ask.NoHistory -> AnswerQ.noHistory(context)
            // The understanding model's reading (2 Jan 2027): an existing question, a plan over the book, or a record; each behind its own gate.
            is Hudhud.Ask.Meant -> MeantAnswer.answer(context, dao, ask, parties)
            is Hudhud.Ask.Look -> look(context, ask.request)
            is Hudhud.Ask.LookDone -> lookDone(context, ask.made)
            // D62 (wave 2): days away over a span split absent / paid leave / half day, and a month's pay of everyone with nobody named.
            is Hudhud.Ask.Record -> when {
                ask.facet == Hudhud.RecordFacet.ATTENDANCE && ask.window != null && ask.window != VoiceQuestion.Window.TODAY &&
                    ask.window != VoiceQuestion.Window.YESTERDAY -> AnswerFacts.leaves(context, dao, ask.ids, ask.window)
                ask.facet == Hudhud.RecordFacet.STAFF_PAY && ask.ids.isEmpty() -> AnswerFacts.staffMonth(context, dao, ask.window)
                else -> AnswerRecordFacts.answer(context, dao, ask, parties)
            }
            // A span he cannot give: the card says so and offers the spans he can. A question about how the book stands
            // now that came with a span is answered as today, the card saying so first (15 Nov 2026).
            is Hudhud.Ask.SpanLimit -> spanLimit(context, ask)
            is Hudhud.Ask.Now -> now(context, dao, ask.ask, parties)
            // Tell, never ask (13 Nov 2026): a guess is answered, with what it was taken as over the card; "did you
            // mean" answers its first meaning the same way and offers the others as chips.
            is Hudhud.Ask.Guessed -> guessed(context, dao, ask.ask, parties, emptyList(), correctable = true)
            // Asked first, never answered (D15): what the sentence left uncertain — which way the money runs.
            is Hudhud.Ask.DidYouMean -> if (ask.unsure != null) unsure(context, dao, ask, parties)
            else ask.options.firstOrNull()?.let { guessed(context, dao, it, parties, ask.options.drop(1)) } ?: unknown(context)
        }

    /**
     * "Call me Ali bhai" / "mera naam Ali hai" (14 Nov 2026, the owner's check log): what he is told to call the owner is
     * kept on this phone only (HudhudPrefs, as his voice settings keep it — never in the book, a backup or a sync), and
     * the card says it back, so a wrong hearing is seen at once and mended by saying it again.
     */
    private fun callMe(context: AnswerEnv, name: String): AnswerCard {
        if (!AnswerGate.hudhud()) return nameRefused(context)     // the Save of a card the owner left open, too
        context.setCallMe(name)
        val kept = context.callMe() ?: return unknown(context)
        return AnswerCard(
            Mood.GOOD, label = kept,
            lines = listOf(context.getString(W.hudhud_owner_named, Format.isolate(kept))),
            openLabel = W.hudhud_settings, voiceSettings = true
        )
    }

    /**
     * The one asking may not change what Hudhud calls the owner (23 Dec 2026, BC-2601): a cashier at a counter, or a counter nobody has
     * signed in to. The gate is his settings' own ([AnswerGate.hudhud]), where the same name is typed; the owner's own device, the
     * owner signed in and a manager pass. The name heard is not said back.
     */
    private fun nameRefused(context: AnswerEnv): AnswerCard =
        AnswerCard(Mood.CALM, lines = listOf(context.getString(W.hudhud_name_refused)))

    /**
     * "Mera naam Ehtisham hai" (16 Nov 2026, audit T15 / S-05): a name heard is never kept at once — a misheard word would be
     * what he calls the owner from then on. The card says what it would keep, and its Save chip ([Hudhud.Ask.CallMe] with
     * save) keeps it; the card that follows is [callMe]'s, so the owner sees it was kept.
     */
    private fun callMeOffer(context: AnswerEnv, name: String): AnswerCard {
        if (!AnswerGate.hudhud()) return nameRefused(context)
        val keep = Hudhud.Ask.CallMe(name, save = true)
        return AnswerCard(
            Mood.CALM, label = name,
            lines = listOf(context.getString(W.hudhud_call_me_confirm, Format.isolate(name))),
            options = listOf(keep), optionLabels = mapOf(keep to context.getString(W.save))
        )
    }

    // ---------------------------------------------------------------------------- a day named, two questions, two spans

    /** The words of a day or a month named outright: "16 Nov 2026", or "November 2026" for a whole month. */
    private fun daysWords(d: VoiceQuestion.Dated, from: Long): String =
        DateWords.format(if (oneDay(d)) "d MMM yyyy" else "MMMM yyyy", from)

    /**
     * What was done in a day or a month named outright that is TODAY or THIS month is the day so far or the month so far
     * (MonthWindow, D15-19, BC-1300, BC-1360, BC-1361), as "aaj ki sale" and "this month's sale" read them; any other day or month
     * is its own whole span.
     */
    private fun soFar(span: Pair<Long, Long>, context: AnswerEnv): Pair<Long, Long> = MonthWindow.soFar(span, context.now())

    /** A day, not a whole month: a day of the month, the day before yesterday, the last such weekday. */
    private fun oneDay(d: VoiceQuestion.Dated): Boolean = d.month == null || d.day != null

    /**
     * A sale, a profit, money in, the day's dealings or one customer's paid or taken over a day or a month named outright
     * (16 Nov 2026, audit T31): the same calls as the span asks over [Hudhud.span] of the day — the sale by
     * [KhataDao.salesTotalBetween] (opened on the sales report over those days), the profit by Insights' rule (this month's and
     * last month's exactly as Insights says them), money in and the day's dealings by [AnswerFacts]'s own readers, a customer's
     * lines by [moved]'s rule — each behind its own gate. A day not yet come is said so, never answered with a figure.
     */
    private suspend fun onDays(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.OnDays, parties: List<PartyWithBalance>): AnswerCard {
        val span = Hudhud.span(ask.days, context.now())
            ?: return AnswerCard(Mood.CALM, lines = listOf(context.getString(W.hudhud_date_ahead)))
        val (from, to) = span
        val words = daysWords(ask.days, from)
        return when (ask.of) {
            Hudhud.DatedOf.SALES -> {
                val label = context.getString(W.hudhud_sales_on, words)
                if (!AnswerGate.reports()) return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.hudhud_owner_only)))
                val (sf, st) = soFar(span, context)
                saleSum(context, dao, W.hudhud_sales_on, label, sf, st, ScreenId.SALES_REPORT)
                    .copy(openWith = OpenWith.SalesDays(sf, DayMath.startOfDay(st - 1)))
            }
            Hudhud.DatedOf.PROFIT -> {
                val label = context.getString(W.hudhud_profit_on, words)
                if (!AnswerGate.reports()) return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.hudhud_owner_only)))
                when (span) {
                    Hudhud.span(VoiceQuestion.Window.THIS_MONTH, context.now()) -> profit(context, W.hudhud_profit_on, label, monthProfit(context, dao, VoiceQuestion.Window.THIS_MONTH), ScreenId.INSIGHTS)
                    Hudhud.span(VoiceQuestion.Window.LAST_MONTH, context.now()) -> profit(context, W.hudhud_profit_on, label, monthProfit(context, dao, VoiceQuestion.Window.LAST_MONTH), ScreenId.INSIGHTS)
                    else -> soFar(span, context).let { (pf, pt) -> profit(context, W.hudhud_profit_on, label, Profit.between(dao, pf, pt), null) }
                }
            }
            Hudhud.DatedOf.COLLECTED -> AnswerFacts.collected(context, dao, null,
                AnswerFacts.Over(context.getString(W.hudhud_t_collected) dot words, span, oneDay(ask.days)))
            Hudhud.DatedOf.ACTIVITY -> AnswerFacts.activity(context, dao, null,
                AnswerFacts.Over(context.getString(W.hudhud_t_activity) dot words, span, oneDay(ask.days)))
            Hudhud.DatedOf.PAID, Hudhud.DatedOf.TOOK -> soFar(span, context).let { (mf, mt) -> movedOver(context, dao, ask.ids, mf, mt, words, ask.of == Hudhud.DatedOf.PAID, parties) }
        }
    }

    /**
     * Two questions in one sentence (16 Nov 2026, audit T32): each half answered by its own reader behind its own gate, the two
     * put on one card — each heading with its figure, then its lines; the button is the first half's that has one.
     */
    private suspend fun both(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Both, parties: List<PartyWithBalance>): AnswerCard {
        // Three spans come as a Both inside a Both (BC-804): every part is its own half, so none is cut by the halves' line cap.
        val halves = partsOf(ask).map { read(context, dao, it, parties) }
        // Every part refused for this role (8 Dec 2026, BC-820): the refusal said once under the parts' names, not once per part.
        val refusal = halves.firstOrNull()?.let { refusedOnly(context, it) }
        if (halves.size > 1 && refusal != null && halves.all { refusedOnly(context, it) == refusal }) {
            return AnswerCard(Mood.CALM, label = halves.mapNotNull { it.label }.dotted().ifBlank { null },
                lines = listOf(refusal), ask = ask)
        }
        // A part with no figure and one line of its own ("Yesterday's sale" / "Nothing was sold in these days.") beside parts that
        // have a figure is said in their shape, on one line: "Yesterday's sale: Nothing was sold in these days." (BC-820). A refusal
        // keeps its own line, and a card whose parts all have none stays as it was.
        val shaped = halves.any { it.figure != null }
        val lines = ArrayList<String>()
        for (h in halves) {
            val one = h.figure == null && h.rows.isEmpty() && h.lines.size == 1 && !h.label.isNullOrBlank() && refusedOnly(context, h) == null
            if (shaped && one) {
                lines += h.label + ": " + h.lines.first()
                continue
            }
            listOfNotNull(h.label, h.figure).joinToString(": ").takeIf { it.isNotBlank() }?.let { lines += it }
            lines += h.lines.take(MAX_NEXT)
        }
        val opener = halves.firstOrNull { it.open != null || it.openParty != null }
        return AnswerCard(
            Mood.CALM, lines = lines, rows = AnswerCard.joinRows(halves, TOP), choice = halves.any { it.choice },
            open = opener?.open, openParty = opener?.openParty, openWith = opener?.openWith, openLabel = opener?.openLabel,
            secrets = halves.flatMap { it.secrets }, quiet = halves.any { it.quiet }, ask = ask
        )
    }

    /** The refusal [card] says and nothing else (no figure, no rows, one line: owner or manager only, or owner only); else null. */
    private fun refusedOnly(context: AnswerEnv, card: AnswerCard): String? {
        if (card.figure != null || card.rows.isNotEmpty() || card.lines.size != 1) return null
        val line = card.lines.first()
        return line.takeIf { it == context.getString(W.hudhud_owner_only) || it == context.getString(W.hudhud_owner_only_exact) }
    }

    /** The questions of a [Hudhud.Ask.Both], a Both inside it taken apart, in the order said. */
    private fun partsOf(a: Hudhud.Ask): List<Hudhud.Ask> = if (a is Hudhud.Ask.Both) partsOf(a.first) + partsOf(a.second) else listOf(a)

    /**
     * A sale or a profit over two spans and the difference, first less second, with its sign (16 Nov 2026, audit T32): each
     * figure by the very rule its own card uses ([spanFigure]); a figure not known (a profit with no cost) gives no difference —
     * no third figure is ever made up. Only the owner or a manager sees it, as each figure alone.
     */
    private suspend fun compare(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Compare): AnswerCard {
        val title = context.getString(W.hudhud_compare_title)
        if (!AnswerGate.reports()) return AnswerCard(Mood.CALM, label = title, lines = listOf(context.getString(W.hudhud_owner_only)))
        val one = spanFigure(context, dao, ask.first) ?: return unknown(context)
        val two = spanFigure(context, dao, ask.second) ?: return unknown(context)
        val lines = listOf(one, two).map { (label, v) -> label + ": " + (v?.let { money(it) } ?: "—") }
        val a = one.second
        val b = two.second
        if (a == null || b == null) {
            return AnswerCard(Mood.CALM, label = title, lines = lines + context.getString(W.hudhud_compare_unknown), money = true)
        }
        val diff = a - b
        val signed = (if (Money.isPositive(diff)) "+" else "") + money(diff)
        // A month still running beside a whole one (R8b-24): said, and no warning for a month that has days to come.
        val running = listOf(ask.first, ask.second).mapNotNull { (it as? Hudhud.Ask.Period)?.window }.firstOrNull { it in STILL_RUNNING }
        return AnswerCard(
            if (running == null && diff < 0 && !Money.isZero(diff)) Mood.CARE else Mood.CALM, label = title, figure = signed,
            // The warning that a span is still running stands first: it is never behind "Details" (BC-1560).
            lines = listOfNotNull(running?.let { context.getString(W.hudhud_compare_running, context.getString(windowWord(it))) }) +
                lines + (context.getString(W.z_variance) + ": " + signed), money = true
        )
    }

    private val STILL_RUNNING = setOf(VoiceQuestion.Window.TODAY, VoiceQuestion.Window.THIS_WEEK, VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.Window.THIS_YEAR)

    /** One side of a comparison: its card's heading and its figure, or null figure when it is not known (a profit with no cost). */
    private suspend fun spanFigure(context: AnswerEnv, dao: KhataDao, a: Hudhud.Ask): Pair<String, Double?>? = when (a) {
        is Hudhud.Ask.Period -> {
            val label = context.getString(periodLabel(a.measure, a.window))
            val (from, to) = MonthWindow.done(a.window, context.now())     // what was done: today and this month so far (BC-1360/1361)
            label to when (a.measure) {
                // this month's sales: the month so far (MonthWindow, D15-19), the figure [period]'s card says
                Hudhud.Measure.SALES -> MonthWindow.done(a.window, context.now()).let { (f, t) -> dao.salesTotalBetween(f, t) }
                Hudhud.Measure.PROFIT -> when (a.window) {
                    VoiceQuestion.Window.THIS_MONTH -> monthProfit(context, dao, VoiceQuestion.Window.THIS_MONTH)
                    VoiceQuestion.Window.LAST_MONTH -> monthProfit(context, dao, VoiceQuestion.Window.LAST_MONTH)
                    else -> Profit.between(dao, from, to)
                }.let { r -> if (r.isEmpty) null else r.grossProfit }
            }
        }
        is Hudhud.Ask.OnDays -> {
            val sales = a.of == Hudhud.DatedOf.SALES
            val span = Hudhud.span(a.days, context.now())
            if (span == null) {
                context.getString(W.hudhud_date_ahead) to null
            } else {
                val (from, to) = span
                val label = context.getString(if (sales) W.hudhud_sales_on else W.hudhud_profit_on, daysWords(a.days, from))
                label to if (sales) soFar(span, context).let { (f, t) -> dao.salesTotalBetween(f, t) } else soFar(span, context).let { (f, t) -> Profit.between(dao, f, t) }.let { r -> if (r.isEmpty) null else r.grossProfit }
            }
        }
        else -> null
    }

    /** [ask] answered as a guess: the card says what it was taken as, the [others] are chips, and nothing is said aloud. */
    private suspend fun guessed(
        context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask, parties: List<PartyWithBalance>, others: List<Hudhud.Ask>,
        correctable: Boolean = false
    ): AnswerCard {
        val inner = read(context, dao, ask, parties)
        val took = chipLabel(context, ask) ?: inner.label ?: ""
        // S15 (19 Dec 2026): a guess with no other meaning of its own always carries "Ye nahi?" — one tap says the guess was wrong;
        // the platforms put the sentence's other readings behind it ([chipsFor]), else the screens' own questions.
        val options = if (correctable && others.isEmpty()) listOf(NOT_THIS) else others
        return inner.copy(
            tookAs = context.getString(W.hudhud_took_as, Format.isolate(took)),
            quiet = true,
            options = options,
            optionLabels = if (options == listOf(NOT_THIS)) inner.optionLabels + (NOT_THIS to context.getString(W.hudhud_chip_not_this)) else inner.optionLabels,
            ask = ask
        )
    }

    /**
     * "Ye nahi?" under a guess (S15): an empty choice of meanings, so a tap is a miss of the guess, answered by [chipsFor] with the
     * sentence's other readings (or the screens' questions), never a figure.
     */
    val NOT_THIS: Hudhud.Ask = Hudhud.Ask.DidYouMean(emptyList())

    /**
     * D15 (the owner, 25 Nov 2026; Marhala 1): which way the money runs was not said ("Kitna qarz baqi hai", "Kis ki payment late
     * ho gayi"), so he asks one question first — "Paise lene hain ya dene?" — and answers nothing: each side is a chip in the shop's own
     * words ("Mujhe lene hain" / "Mujhe dene hain"), and a tap asks that side's figure through its own gate. Built as [spanLimit]'s card
     * and [pick]'s question: a question only the owner or a manager may see is offered to nobody else, and says so.
     */
    private suspend fun unsure(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.DidYouMean, parties: List<PartyWithBalance>): AnswerCard {
        if (ask.unsure == Hudhud.Unsure.KIND) return askKind(context, ask)
        if (ask.unsure == Hudhud.Unsure.PERSON) return whichMan(context, ask, parties)
        if (ask.unsure == Hudhud.Unsure.AMOUNT) return oneOrMore(context, ask)
        if (HudhudDialogue.meant(ask)) return MeantAnswer.choice(context, dao, ask, parties)
        // A side asked of one entry, or of the entries one figure splits into (BC-931: "Rafiq 500,600" answered "two sums").
        if (ask.options.isNotEmpty() && ask.options.all { it is Hudhud.Ask.Entry || it is Hudhud.Ask.Entries }) return entrySide(context, ask, parties)
        val question = context.getString(W.hudhud_ask_side)
        if (!AnswerGate.reports() && ask.options.any { needsReports(it) }) {
            return AnswerCard(Mood.CALM, label = question, lines = listOf(context.getString(W.hudhud_owner_only)))
        }
        val labels = LinkedHashMap<Hudhud.Ask, String>()
        for (a in ask.options) sideChipLabel(context, a)?.let { labels[a] = it }
        return AnswerCard(
            Mood.CALM, label = question,
            options = ask.options.filter { it in labels }, optionLabels = labels,
            spoken = { w -> w.getString(W.hudhud_ask_side) }
        )
    }

    /**
     * Whether a card waits for one of its answers to be tapped (23 Dec 2026, BC-2747, the owner's rule): what a sentence left uncertain
     * ("diye ya liye?"), which of the people or goods named ([AnswerCard.choice]), or a name to be kept. While it waits, a platform
     * offers those answers alone and a way out; the general questions come back with the next answer. [options]: the card's own.
     */
    fun waitsForChoice(ask: Hudhud.Ask?, options: List<Hudhud.Ask>, choice: Boolean): Boolean =
        choice || (options.isNotEmpty() && ((ask as? Hudhud.Ask.DidYouMean)?.unsure != null || options.all { it is Hudhud.Ask.CallMe }))

    /**
     * The kind gate's question back (Marhala 3, 14 Dec 2026, [HudhudKind], the owner's O8): "Hisaab dekhna hai, mashwara chahiye, ya
     * baat kar rahe hain?" — nothing answered, nothing of the book read; each reading the words could be is a chip, opened only when
     * tapped (a new turn). A chip with no words of its own is left out.
     */
    private fun askKind(context: AnswerEnv, ask: Hudhud.Ask.DidYouMean): AnswerCard {
        val question = context.getString(W.hudhud_ask_kind)
        val labels = LinkedHashMap<Hudhud.Ask, String>()
        for (a in ask.options) chipLabel(context, a)?.let { labels[a] = it }
        return AnswerCard(
            Mood.CALM, label = question,
            options = ask.options.filter { it in labels }, optionLabels = labels,
            spoken = { w -> w.getString(W.hudhud_ask_kind) }
        )
    }

    /**
     * D44.1 (the owner, 2 Dec 2026, BC-588): a name and an amount with no way said ("Ali Raza 500") is asked which way first —
     * "500 — diye ya liye?" — with the man it names under the question and the khata's own two ways as chips ("Main Ne Diya" /
     * "Main Ne Liya", [W.i_gave] / [W.i_got]). Nothing is written: a tap answers that [Hudhud.Ask.Entry] through [entry], which opens his
     * form filled in on that way (or the picker of the men it could be), as a said entry does. A helper's read-only phone is told
     * it cannot write, as [entry] tells it, and offered no chip.
     */
    private fun entrySide(context: AnswerEnv, ask: Hudhud.Ask.DidYouMean, parties: List<PartyWithBalance>): AnswerCard {
        // Each option's entry: one entry, or the first of the entries one figure split into (BC-931), whose sums are said together.
        val firsts = ask.options.map { o -> (o as? Hudhud.Ask.Entry) ?: (o as Hudhud.Ask.Entries).entries.first() }
        val amount = (ask.options.first() as? Hudhud.Ask.Entries)?.entries?.joinToString(" + ") { Format.moneyLtr(it.amount) }
            // Two ways of two sums (BC-2982: a part paid, or the rest to be written): both are in the question, and each chip says its own.
            ?: firsts.map { it.amount }.distinct().joinToString(" / ") { Format.moneyLtr(it) }
        val apart = ask.options.all { it is Hudhud.Ask.Entry } && firsts.map { it.amount }.distinct().size > 1
        val question = context.getString(W.hudhud_ask_entry_side, amount)
        if (context.viewer()) return AnswerCard(Mood.CALM, label = question, lines = listOf(context.getString(W.viewer_refused)))
        val labels = LinkedHashMap<Hudhud.Ask, String>()
        for ((o, e) in ask.options.zip(firsts)) labels[o] = context.getString(if (e.isGiven) W.i_gave else W.i_got)
            .let { way -> if (apart) listOf(way, Format.moneyLtr(e.amount)).dotted() else way }
        // The man it names, when the words name one of the book; several are asked after the tap, by [entry]'s question (BC-930).
        val named = firsts.first().ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }.singleOrNull()
        return AnswerCard(
            Mood.CALM, label = question, lines = listOfNotNull(named?.name),
            // No words of its own to say: the amount is money, so the voice reads the card by [speech]'s rule (hidden balances hide it).
            options = ask.options, optionLabels = labels
        )
    }

    /**
     * BC-930 (the owner, 12 Dec 2026): an entry whose words fit two or more men of the book ("Saleem ko 500 diye" with a Saleem Raza and
     * a Saleem Butt) asks which man first, as a name asked of a paper does (BC-876): the men, each a row, and what was said under the
     * question (the way and the amount, or the goods). Nothing is drafted: a row's tap answers that man's own entry ([entry], one man:
     * its form filled in, still waiting for Save). A cashier sees no balance in the rows (D46, BC-815, [pick]'s rule); a helper's
     * read-only phone is told it cannot write, as [entry] tells it.
     */
    private fun whichMan(context: AnswerEnv, ask: Hudhud.Ask.DidYouMean, parties: List<PartyWithBalance>): AnswerCard {
        val label = context.getString(W.hudhud_pick_party)
        if (context.viewer()) return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.viewer_refused)))
        val asked = ask.men.firstOrNull()?.let { man -> ask.options.firstOrNull()?.let { askedEntry(it, man) } }
        val said = asked?.let { e ->
            listOf(context.getString(if (e.isGiven) W.i_gave else W.i_got), if (e.priced) money(e.amount) else Format.isolate(e.goods.orEmpty()))
                .filter { it.isNotBlank() }.dotted()
        }
        val figures = AnswerGate.reports()
        val rows = ask.men.zip(ask.options).mapNotNull { (id, option) ->
            parties.firstOrNull { it.id == id }?.let { p ->
                Row(p.id, p.name, if (figures) money(abs(p.balance)) else "", if (figures) side(context, p.balance) else null, ask = option)
            }
        }
        if (rows.isEmpty()) return unknown(context)
        return AnswerCard(Mood.CALM, label = label, lines = listOfNotNull(said), rows = rows, money = true, quiet = true, choice = true)
    }

    /** The entry [man] is asked for in a "which man" option ([whichMan]): the entry itself, or the one of several narrowed to him. */
    private fun askedEntry(a: Hudhud.Ask, man: Long): Hudhud.Ask.Entry? = when (a) {
        is Hudhud.Ask.Entry -> a.takeIf { it.ids == listOf(man) }
        is Hudhud.Ask.Entries -> a.entries.firstOrNull { it.ids == listOf(man) }
        is Hudhud.Ask.DidYouMean -> a.options.firstNotNullOfOrNull { askedEntry(it, man) }
        else -> null
    }

    /**
     * BC-931 (the owner, 12 Dec 2026): a figure written with a thousands comma that may be two sums ("Rafiq ko 500,600 diye") is asked
     * first — "ek raqam (Rs 500,600) ya do (Rs 500 aur Rs 600)?" — with the two readings as chips: the one sum, and the sums apart (each
     * its own entry). Nothing is drafted until he taps one; either tap may still ask which man ([whichMan]) or which way ([entrySide]).
     */
    private fun oneOrMore(context: AnswerEnv, ask: Hudhud.Ask.DidYouMean): AnswerCard {
        val one = ask.figures.firstOrNull()
        val parts = ask.figures.drop(1)
        if (one == null || parts.size < 2 || ask.options.size < 2) return unknown(context)
        val apart = parts.map { Format.moneyLtr(it) }
        val question = if (apart.size == 2) context.getString(W.hudhud_ask_one_or_two, Format.moneyLtr(one), apart[0], apart[1])
            else context.getString(W.hudhud_ask_one_or_parts, Format.moneyLtr(one), apart.joinToString(" + "))
        if (context.viewer()) return AnswerCard(Mood.CALM, label = question, lines = listOf(context.getString(W.viewer_refused)))
        val labels = LinkedHashMap<Hudhud.Ask, String>()
        labels[ask.options[0]] = Format.moneyLtr(one)
        labels[ask.options[1]] = apart.joinToString(" + ")
        // No words of its own to say: the figures are money, so the voice reads the card by [speech]'s rule, as [entrySide].
        return AnswerCard(Mood.CALM, label = question, options = ask.options.take(2), optionLabels = labels)
    }

    /** A side's chip in the shop's words: the shop's to get (or who has not paid), its to give; null for anything else. */
    private fun sideChipLabel(c: AnswerEnv, a: Hudhud.Ask): String? = when ((a as? Hudhud.Ask.Figure)?.kind) {
        VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.NOT_PAID -> c.getString(W.i_have_to_get)
        VoiceQuestion.Kind.TO_GIVE -> c.getString(W.i_have_to_give)
        else -> null
    }

    // ------------------------------------------------------------------------------------------ spans he cannot give

    /**
     * A question about how the book stands now that came with a span ("pichle saal kitne customers", "Ali ka hisaab last
     * month") (15 Nov 2026): the book keeps no earlier standing of these, so [ask] is answered as it stands today and the
     * card says so first — the span left out in silence read as that span's own figure.
     */
    private suspend fun now(context: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask, parties: List<PartyWithBalance>): AnswerCard {
        val inner = answerOf(context, dao, ask, parties)
        return inner.copy(lines = listOf(context.getString(W.hudhud_span_now)) + inner.lines)
    }

    /**
     * A span of days he cannot give for this question ([Hudhud.Ask.SpanLimit]): the card says so and offers the same
     * question over the spans he can give, each a tap with its span in its words ([AnswerCard.optionLabels]). A question only
     * the owner or a manager may see is offered to nobody else, and says so as the figure itself would.
     */
    private fun spanLimit(context: AnswerEnv, ask: Hudhud.Ask.SpanLimit): AnswerCard {
        val title = context.getString(W.hudhud_span_title)
        if (!AnswerGate.reports() && ask.options.any { needsReports(it) }) {
            return AnswerCard(Mood.CALM, label = title, lines = listOf(context.getString(W.hudhud_owner_only)))
        }
        val words = if (ask.long) W.hudhud_span_sums else W.hudhud_span_rows
        val labels = LinkedHashMap<Hudhud.Ask, String>()
        for (a in ask.options) spanChipLabel(context, a)?.let { labels[a] = it }
        // S4 (19 Dec 2026): at most three spans offered. The spans run shortest first; asked for a long span, the shortest goes.
        val offered = ask.options.filter { it in labels }.let { if (it.size > MAX_CHOICES) it.drop(it.size - MAX_CHOICES) else it }
        return AnswerCard(
            Mood.CALM, label = title, lines = listOf(context.getString(words)),
            options = offered, optionLabels = labels.filterKeys { it in offered },
            spoken = { w -> w.getString(words) }
        )
    }

    /** The question's own name without any span, for the chips that offer it over several (15 Nov 2026). */
    private fun spanQuestion(c: AnswerEnv, a: Hudhud.Ask): String? = when (a) {
        is Hudhud.Ask.Deliveries -> c.getString(W.hudhud_t_deliveries)
        is Hudhud.Ask.Activity -> c.getString(W.hudhud_t_activity)
        is Hudhud.Ask.Collected -> c.getString(W.hudhud_t_collected)
        is Hudhud.Ask.Cashbook -> c.getString(if (a.spent) W.hudhud_t_spent else W.hudhud_t_cashbook)
        is Hudhud.Ask.Returns -> c.getString(W.hudhud_t_returns)
        is Hudhud.Ask.TopGoods -> c.getString(W.hudhud_t_top_goods)
        is Hudhud.Ask.Counter -> if (a.average) c.getString(W.hudhud_t_average) else AnswerCounterFacts.titleOf(c, a.facet)
        is Hudhud.Ask.Moved -> c.getString(if (a.got) W.i_got else W.i_gave)
        is Hudhud.Ask.Goods -> if (a.facet == Hudhud.GoodsFacet.SOLD) c.getString(W.hudhud_l_sold) else null
        is Hudhud.Ask.Trend -> c.getString(W.hudhud_t_trend)
        else -> null
    }

    /** A chip's words for [a] over its span: the sales, profit and counts already say theirs, the rest get it after their name. */
    private fun spanChipLabel(c: AnswerEnv, a: Hudhud.Ask): String? {
        if (a is Hudhud.Ask.Figure || a is Hudhud.Ask.Period || a is Hudhud.Ask.Count) return chipLabel(c, a)
        val name = spanQuestion(c, a) ?: return null
        val w = Hudhud.spanOf(a) ?: return name
        return name dot c.getString(windowWord(w))
    }

    // ------------------------------------------------------------------------------------------ the look

    /** Where a look setting stands now: the text size's level or the theme's mode (reading only). */
    private fun lookValue(context: AnswerEnv, setting: HudhudLook.Setting): Int = when (setting) {
        HudhudLook.Setting.SIZE -> context.lookValue(setting)
        HudhudLook.Setting.THEME -> context.lookValue(setting)
    }

    /** The setting's own name, as the More list writes it. */
    private fun lookName(setting: HudhudLook.Setting): String =
        if (setting == HudhudLook.Setting.SIZE) W.text_size else W.theme

    /** One value's own word, as the More list writes it (the numbers are held equal to TextSize's and ThemeMode's). */
    private fun lookWord(setting: HudhudLook.Setting, value: Int): String = when (setting) {
        HudhudLook.Setting.SIZE -> when (value) {
            HudhudLook.SIZE_SMALL -> W.text_size_small
            HudhudLook.SIZE_NORMAL -> W.text_size_normal
            HudhudLook.SIZE_LARGE -> W.text_size_large
            else -> W.text_size_largest
        }
        HudhudLook.Setting.THEME -> when (value) {
            HudhudLook.THEME_LIGHT -> W.theme_light
            HudhudLook.THEME_DARK -> W.theme_dark
            else -> W.theme_system
        }
    }

    /** What an order for the look comes to, by where the setting stands: a change is handed to the sheet, the rest are told. */
    private fun look(context: AnswerEnv, request: HudhudLook.Request): AnswerCard {
        val setting = request.setting
        val name = context.getString(lookName(setting))
        return when (val plan = HudhudLook.plan(request, lookValue(context, setting))) {
            // Not shown here: the screen is rebuilt by it, and the new screen's sheet shows the card (lookDone).
            is HudhudLook.Plan.Change -> AnswerCard(Mood.CALM, label = name, look = plan.made, quiet = true)
            is HudhudLook.Plan.Same -> AnswerCard(
                Mood.CALM, label = name, figure = context.getString(lookWord(setting, plan.value)),
                lines = listOf(context.getString(W.hudhud_look_already))
            )
            is HudhudLook.Plan.Limit -> AnswerCard(
                Mood.CALM, label = name, figure = context.getString(lookWord(setting, plan.value)),
                lines = listOf(context.getString(if (plan.bigger) W.hudhud_look_largest else W.hudhud_look_smallest))
            )
            is HudhudLook.Plan.Show -> AnswerCard(Mood.CALM, label = name, figure = context.getString(lookWord(setting, plan.value)))
        }
    }

    /**
     * The card of a change that was made, shown by the sheet the rebuilt screen opens (or by the one that made it, when the
     * screen did not rebuild): what it is now, what it was, and an Undo — unless this is the Undo, which is told as taken back.
     */
    private fun lookDone(context: AnswerEnv, made: HudhudLook.Made): AnswerCard {
        val setting = made.setting
        return AnswerCard(
            Mood.CALM,
            label = context.getString(lookName(setting)),
            // What the phone says now, not what the order said: the card never claims a value the phone is not at.
            figure = context.getString(lookWord(setting, lookValue(context, setting))),
            lines = listOf(
                if (made.undone) context.getString(W.hudhud_look_taken_back)
                else context.getString(W.hudhud_look_was, context.getString(lookWord(setting, made.from)))
            ),
            lookUndo = if (made.undone) null else made.reversed()
        )
    }

    /** One of his acts: the sheet plays it; the card says it in a word. */
    /**
     * A change to how he speaks (14 Nov 2026): the sheet makes it ([AnswerCard.voice]) and the card says it in one line;
     * "again" is answered by the sheet with the last answer (this line only when there is none yet).
     */
    private fun voiceChange(context: AnswerEnv, change: Hudhud.VoiceChange): AnswerCard = AnswerCard(
        Mood.CALM,
        lines = listOf(context.getString(
            when (change) {
                Hudhud.VoiceChange.AGAIN -> W.hudhud_v_again_none
                Hudhud.VoiceChange.SLOWER -> W.hudhud_v_slower
                Hudhud.VoiceChange.FASTER -> W.hudhud_v_faster
                Hudhud.VoiceChange.QUIET -> W.hudhud_v_quiet
                Hudhud.VoiceChange.OFF -> W.hudhud_v_off
                Hudhud.VoiceChange.ON -> W.hudhud_v_on
                Hudhud.VoiceChange.VOLUME -> W.hudhud_v_volume
            }
        )),
        quiet = change == Hudhud.VoiceChange.QUIET || change == Hudhud.VoiceChange.OFF || change == Hudhud.VoiceChange.VOLUME,
        voice = change
    )

    private fun act(context: AnswerEnv, move: Hudhud.Move): AnswerCard = AnswerCard(
        Mood.GOOD,
        lines = listOf(context.getString(
            when (move) {
                Hudhud.Move.FLY -> W.hudhud_act_fly
                Hudhud.Move.DANCE -> W.hudhud_act_dance
                Hudhud.Move.JUMP -> W.hudhud_act_jump
            }
        )),
        act = move
    )

    /**
     * What he can tell (13 Nov 2026, the owner: "aap kya bata sakte ho" — the list): what this person may see of it,
     * as lines; the chips under the card ask each of them in a tap. Said aloud, one sentence pointing at the list.
     */
    private fun abilities(context: AnswerEnv): AnswerCard {
        val reports = AnswerGate.reports()
        val lines = ArrayList<String>()
        lines += context.getString(W.hudhud_can_intro)
        if (reports) {
            lines += "\u2022 " + context.getString(W.hudhud_can_dues)
            lines += "\u2022 " + context.getString(W.hudhud_can_sales)
            lines += "\u2022 " + context.getString(W.hudhud_can_drawer)
            if (context.radarOn()) lines += "\u2022 " + context.getString(W.hudhud_can_pay)
        }
        if (!context.viewer()) lines += "\u2022 " + context.getString(W.hudhud_can_entry)
        // 13 Nov 2026 (Brain v2): a customer's facts, goods, what happened, the shop and the day.
        lines += "\u2022 " + context.getString(W.hudhud_can_people)
        lines += "\u2022 " + context.getString(W.hudhud_can_goods)
        if (reports) lines += "\u2022 " + context.getString(W.hudhud_can_book)
        lines += "\u2022 " + context.getString(W.hudhud_can_shop)
        // What he can be told about his own voice (22 Dec 2026, BC-1600: he knew "again", "slower" and "quiet" and never said so), beside
        // the other thing he changes himself: one line for both, so the card keeps to its length.
        lines += "\u2022 " + context.getString(W.hudhud_can_look) + (if (context.hasVoice) ". " + context.getString(W.hudhud_can_voice) else "")
        lines += "\u2022 " + context.getString(W.hudhud_can_more)
        lines += "\u2022 " + context.getString(W.hudhud_can_chat)
        return AnswerCard(Mood.GOOD, lines = lines)
    }

    /**
     * A little talk (13 Nov 2026, the owner: haal chaal, "bade pyaar se"): a warm short reply that turns back to the
     * shop. A salaam with it is answered first.
     */
    private fun chat(context: AnswerEnv, ask: Hudhud.Ask.Chat): AnswerCard {
        fun words(w: AnswerEnv): String {
            val reply = when (ask.talk) {
                // The owner's warm wording ("Alhamdulillah, …") is the full mode's; elsewhere the plain one (22 Dec 2026, BC-1592).
                Hudhud.Talk.HOW_ARE_YOU -> w.getString(if (w.faithMode().devotional) W.hudhud_chat_how_warm else W.hudhud_chat_how)
                Hudhud.Talk.WHO_ARE_YOU -> w.getString(W.hudhud_chat_who)
                Hudhud.Talk.THANKS -> w.getString(W.hudhud_chat_thanks)
                Hudhud.Talk.BYE -> w.getString(if (w.faithMode().devotional) W.hudhud_chat_bye_warm else W.hudhud_chat_bye)
                Hudhud.Talk.DOING -> w.getString(W.hudhud_chat_doing)
                Hudhud.Talk.CHAT -> w.getString(W.hudhud_chat_small)
                Hudhud.Talk.SORRY -> w.getString(W.hudhud_chat_sorry)
                Hudhud.Talk.SCOLD -> w.getString(W.hudhud_chat_scold)
                Hudhud.Talk.LOW -> w.getString(W.hudhud_chat_low)
                Hudhud.Talk.WISH -> w.getString(W.hudhud_chat_wish)
                Hudhud.Talk.PRAISE -> w.getString(W.hudhud_chat_praise)
                Hudhud.Talk.FINE -> w.getString(W.hudhud_chat_fine)
                Hudhud.Talk.CAN_TALK -> w.getString(W.hudhud_chat_can_talk)
                // His own greeting back, at any hour and in every country, then the offer; the day's summary is the chip under it.
                Hudhud.Talk.MORNING -> closed(called(w, w.getString(W.hudhud_greet_morning))) + " " + w.getString(W.hudhud_chat_morning)
                // Only called ("bhai jaan", "Hudhud"): he answers to it, with the owner's name when he gave one.
                Hudhud.Talk.ADDRESS -> addressed(w, W.hudhud_chat_address)
            }
            return (if (ask.salaam) addressed(w, W.hudhud_salaam_reply) + " " else "") + reply
        }
        val mood = when (ask.talk) {
            Hudhud.Talk.WHO_ARE_YOU, Hudhud.Talk.BYE, Hudhud.Talk.ADDRESS, Hudhud.Talk.CAN_TALK,
            Hudhud.Talk.DOING, Hudhud.Talk.CHAT, Hudhud.Talk.SORRY, Hudhud.Talk.SCOLD, Hudhud.Talk.LOW -> Mood.CALM
            else -> Mood.GOOD
        }
        return AnswerCard(mood, lines = listOf(words(context)), spoken = { w -> words(w) })
    }

    /**
     * A reply that turns to the owner by the name he gave ("Ji, Ali bhai. Farmaiye.", 13 Nov 2026); the words alone
     * when he gave none. [words] has the name's place as its first argument, and a form of its own without it.
     */
    private fun addressed(w: AnswerEnv, words: String): String {
        val name = w.callMe() ?: return w.getString(words)
        val named = when (words) {
            W.hudhud_chat_address -> W.hudhud_chat_address_named
            W.hudhud_salaam_reply -> W.hudhud_salaam_reply_named
            else -> return w.getString(words)
        }
        return w.getString(named, Format.isolate(name))
    }

    /**
     * What he does not know: one line, said whole, that the nearest questions he can answer are the chips under it
     * ([Hudhud.suggest], from the words he was given).
     */
    internal fun unknown(context: AnswerEnv) = AnswerCard(Mood.CALM, lines = listOf(context.getString(W.hudhud_unknown)))

    /**
     * Off the book (16 Nov 2026, audit T7): a sum opens the calculator (with the calculator's own answer when it was written
     * with signs: "2+2 = 4"); any other topic is refused plainly, with what he can tell offered as a chip. Never an entry.
     */
    private fun offTopic(context: AnswerEnv, ask: Hudhud.Ask.OffTopic): AnswerCard = when (ask.why) {
        Hudhud.OffTopicWhy.SUM -> AnswerCard(
            Mood.CALM,
            label = ask.sum?.let { Format.ltr(it) },
            figure = ask.result?.let { Format.ltr(com.innovation313.roshankhata.ui.Calc.trim(it)) },
            lines = listOf(context.getString(W.hudhud_sum_here)),
            open = ScreenId.CALCULATOR
        )
        Hudhud.OffTopicWhy.GENERAL -> AnswerCard(
            Mood.CALM,
            lines = listOf(context.getString(W.hudhud_off_topic)),
            options = listOf(Hudhud.Ask.Abilities)
        )
    }

    /** The words each of VoiceQuestion's figures goes by. */
    fun labelOf(kind: VoiceQuestion.Kind): String = when (kind) {
        VoiceQuestion.Kind.PROFIT_MONTH -> W.vq_profit_month
        VoiceQuestion.Kind.EXPIRING -> W.vq_expiring
        VoiceQuestion.Kind.NOT_PAID -> W.vq_not_paid
        VoiceQuestion.Kind.WHO_OWES_MOST -> W.vq_who_owes_most
        VoiceQuestion.Kind.WHO_OWES_LEAST -> W.vq_who_owes_least
        VoiceQuestion.Kind.SALES_TODAY -> W.vq_sales_today
        VoiceQuestion.Kind.SALES_MONTH -> W.vq_sales_month
        VoiceQuestion.Kind.TO_GIVE -> W.vq_to_give
        VoiceQuestion.Kind.TO_GET -> W.vq_to_get
    }

    // ---------------------------------------------------------------------------------------------- the figures

    private suspend fun figure(
        context: AnswerEnv, dao: KhataDao, kind: VoiceQuestion.Kind, parties: List<PartyWithBalance>
    ): AnswerCard {
        val labelRes = labelOf(kind)
        val label = context.getString(labelRes)
        // A cashier asking today's sale is told his own counter tickets (17 Nov 2026, the owner's T5), never the shop's.
        val own = AnswerGate.ownSalesOnly()
        if (own != null && kind == VoiceQuestion.Kind.SALES_TODAY) return ownSales(context, dao, own)
        if (!AnswerGate.reports()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.hudhud_owner_only)))
        }
        // The day and the month by the one rule (MonthWindow, D15-19, BC-1300, BC-1361): the day so far and the month start up to
        // now, as the Insights page it opens on reads them ('Given today', F92; the month, F93).
        val (dayStart, dayEnd) = MonthWindow.today(context.now())
        val (monthStart, monthEnd) = MonthWindow.thisMonth(context.now())
        return when (kind) {
            // Opened on Insights, where today's sale and this month's stand by the same sum and windows; the sales
            // report opens on a period of its own and could show another figure.
            VoiceQuestion.Kind.SALES_TODAY -> saleSum(context, dao, labelRes, label, dayStart, dayEnd, ScreenId.INSIGHTS)
            VoiceQuestion.Kind.SALES_MONTH -> saleSum(context, dao, labelRes, label, monthStart, monthEnd, ScreenId.INSIGHTS)
            // A book with nobody in it has no record to sum (Marhala 6, BC-375): said in words, never "Rs 0". With people in
            // it, a sum of nought is the true figure (every account settled).
            VoiceQuestion.Kind.TO_GET -> if (parties.isEmpty()) noRecord(label, context.getString(W.voice_no_party), ScreenId.KHATA)
                else sum(labelRes, label, PartyTotals.of(parties.map { it.balance }).get, ScreenId.KHATA, calm = true)
            VoiceQuestion.Kind.TO_GIVE -> if (parties.isEmpty()) noRecord(label, context.getString(W.voice_no_party), ScreenId.KHATA)
                else sum(labelRes, label, PartyTotals.of(parties.map { it.balance }).give, ScreenId.KHATA, calm = true)
                    .copy(rows = owedRows(context, dao, parties))
            VoiceQuestion.Kind.PROFIT_MONTH -> profit(context, labelRes, label, monthProfit(context, dao, VoiceQuestion.Window.THIS_MONTH), ScreenId.INSIGHTS)
            VoiceQuestion.Kind.WHO_OWES_MOST -> {
                val top = HudhudAdviceRules.owedMost(parties, TOP) { it.balance }
                if (top.isEmpty()) {
                    AnswerCard(Mood.GOOD, label = label, lines = listOf(context.getString(W.vq_nobody)))
                } else {
                    val first = top.first()
                    AnswerCard(
                        Mood.CALM, label = label,
                        rows = top.map { Row(it.id, it.name, money(it.balance), null) },
                        open = ScreenId.KHATA, money = true
                    )
                }
            }
            // The other end of the same list (14 Nov 2026, the owner's check logs: "kisi ne ... sab se kam dene hain"): the
            // smallest balance still owed to the shop, the same accounts and the same rule as who owes the most.
            VoiceQuestion.Kind.WHO_OWES_LEAST -> {
                val low = parties.filter { Money.isPositive(it.balance) }.sortedBy { it.balance }.take(TOP)
                if (low.isEmpty()) {
                    AnswerCard(Mood.GOOD, label = label, lines = listOf(context.getString(W.vq_nobody)))
                } else {
                    AnswerCard(
                        Mood.CALM, label = label,
                        rows = low.map { Row(it.id, it.name, money(it.balance), null) },
                        open = ScreenId.KHATA, money = true
                    )
                }
            }
            VoiceQuestion.Kind.NOT_PAID -> AnswerCard(Mood.CALM, label = label,
                lines = listOf(context.getString(W.vq_not_paid_body)), open = ScreenId.FOLLOW_UP)
            VoiceQuestion.Kind.EXPIRING -> AnswerCard(Mood.CALM, label = label,
                lines = listOf(context.getString(W.vq_expiring_body)), open = ScreenId.EXPIRING)
        }
    }

    /** Whom the shop has to give (BC-3802): the longest waiting first, each with the amount and the days of its oldest unpaid piece. */
    private suspend fun owedRows(context: AnswerEnv, dao: KhataDao, parties: List<PartyWithBalance>): List<Row> {
        val now = context.now()
        return Aging.compute(parties, LedgerLines.agingMoves(dao, parties), now).payable
            .sortedBy { it.oldest ?: Long.MAX_VALUE }.take(TOP)
            .map { r ->
                val days = r.oldest?.let { DayMath.daysBetween(it, now) }?.coerceAtLeast(0)
                Row(r.partyId, r.name, money(r.balance), days?.let { context.quantity(WP.radar_days, it, it) })
            }
    }

    /** A profit with its heading, as Insights says it: its share of the sales it stands on, or that none is known. */
    /**
     * This month's or last month's profit exactly as [Profit.thisMonth] and [Profit.lastMonth] read it (this month so far, last
     * month whole: MonthWindow, D15-19, BC-1360), but on the env's clock ([AnswerEnv.now]), so a held clock holds the month too.
     */
    private suspend fun monthProfit(context: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window): Profit.ProfitReport =
        MonthWindow.done(window, context.now()).let { (from, to) -> Profit.between(dao, from, to) }

    private fun profit(context: AnswerEnv, labelRes: String, label: String, r: Profit.ProfitReport, open: ScreenId?): AnswerCard =
        if (r.isEmpty) {
            AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.insights_profit_none)), open = open)
        } else {
            AnswerCard(
                if (r.grossProfit < 0) Mood.CARE else Mood.GOOD,
                label = label,
                figure = money(r.grossProfit),
                lines = listOfNotNull(r.coveragePercent?.let { context.getString(W.insights_profit_coverage, it) }),
                open = open,
                money = true
            )
        }

    // ------------------------------------------------------------------------------------------ spans of days

    /**
     * A sale or a profit over a span of days (12 Nov 2026): the sale by [KhataDao.salesTotalBetween], opened on the
     * sales report over the very same days (its revenue is that sum: SalesRuleTest); the profit by Insights' own rule
     * ([Profit.between]), opened on Insights where it shows the figure (this month's and last month's) — a day's or a
     * week's profit is on no screen, so that card has no button.
     */
    private suspend fun period(context: AnswerEnv, dao: KhataDao, measure: Hudhud.Measure, window: VoiceQuestion.Window): AnswerCard {
        val labelRes = periodLabel(measure, window)
        val label = context.getString(labelRes)
        if (!AnswerGate.reports()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.hudhud_owner_only)))
        }
        // What was done today and this month is the day so far and the month so far (MonthWindow, D15-19, BC-1360, BC-1361), the sale
        // and the profit alike, as the sales report's Today and Month periods and Insights read them.
        val (from, to) = MonthWindow.done(window, context.now())
        return when (measure) {
            Hudhud.Measure.SALES -> saleSum(context, dao, labelRes, label, from, to, ScreenId.SALES_REPORT)
                .copy(openWith = salesReportDays(window, from, to, if (window == VoiceQuestion.Window.ALL_TIME) dao.firstSaleAt() else null))
            Hudhud.Measure.PROFIT -> when (window) {
                VoiceQuestion.Window.THIS_MONTH -> profit(context, labelRes, label, monthProfit(context, dao, VoiceQuestion.Window.THIS_MONTH), ScreenId.INSIGHTS)
                VoiceQuestion.Window.LAST_MONTH -> profit(context, labelRes, label, monthProfit(context, dao, VoiceQuestion.Window.LAST_MONTH), ScreenId.INSIGHTS)
                else -> profit(context, labelRes, label, Profit.between(dao, from, to), null)
            }
        }
    }

    /** The sales report's own period for a span, or its first and last day as the range picker gives them. */
    private fun salesReportDays(window: VoiceQuestion.Window, from: Long, to: Long, firstSale: Long? = null): OpenWith = when (window) {
        VoiceQuestion.Window.TODAY -> OpenWith.SalesPeriod(ReportPeriod.TODAY.name)
        VoiceQuestion.Window.THIS_WEEK -> OpenWith.SalesPeriod(ReportPeriod.WEEK.name)
        VoiceQuestion.Window.THIS_MONTH -> OpenWith.SalesPeriod(ReportPeriod.MONTH.name)
        else -> OpenWith.SalesDays(firstSale?.let { DayMath.startOfDay(it) } ?: from, DayMath.startOfDay(to - 1))
    }

    /** The heading of a sale or a profit over a span. */
    internal fun periodLabel(measure: Hudhud.Measure, window: VoiceQuestion.Window): String = when (measure) {
        Hudhud.Measure.SALES -> when (window) {
            VoiceQuestion.Window.TODAY -> W.vq_sales_today
            VoiceQuestion.Window.YESTERDAY -> W.hudhud_sales_yesterday
            VoiceQuestion.Window.THIS_WEEK -> W.hudhud_sales_week
            VoiceQuestion.Window.LAST_WEEK -> W.hudhud_sales_last_week
            VoiceQuestion.Window.THIS_MONTH -> W.vq_sales_month
            VoiceQuestion.Window.LAST_MONTH -> W.hudhud_sales_last_month
            VoiceQuestion.Window.LAST_6_MONTHS -> W.hudhud_sales_6_months
            VoiceQuestion.Window.THIS_YEAR -> W.hudhud_sales_this_year
            VoiceQuestion.Window.LAST_YEAR -> W.hudhud_sales_last_year
            VoiceQuestion.Window.ALL_TIME -> W.hudhud_sales_all_time
        }
        Hudhud.Measure.PROFIT -> when (window) {
            VoiceQuestion.Window.TODAY -> W.hudhud_profit_today
            VoiceQuestion.Window.YESTERDAY -> W.hudhud_profit_yesterday
            VoiceQuestion.Window.THIS_WEEK -> W.hudhud_profit_week
            VoiceQuestion.Window.LAST_WEEK -> W.hudhud_profit_last_week
            VoiceQuestion.Window.THIS_MONTH -> W.vq_profit_month
            VoiceQuestion.Window.LAST_MONTH -> W.hudhud_profit_last_month
            VoiceQuestion.Window.LAST_6_MONTHS -> W.hudhud_profit_6_months
            VoiceQuestion.Window.THIS_YEAR -> W.hudhud_profit_this_year
            VoiceQuestion.Window.LAST_YEAR -> W.hudhud_profit_last_year
            VoiceQuestion.Window.ALL_TIME -> W.hudhud_profit_all_time
        }
    }

    /** A span of days in the date filter's own words. */
    internal fun windowWord(window: VoiceQuestion.Window): String = when (window) {
        VoiceQuestion.Window.TODAY -> W.range_today
        VoiceQuestion.Window.YESTERDAY -> W.range_yesterday
        VoiceQuestion.Window.THIS_WEEK -> W.range_this_week
        VoiceQuestion.Window.LAST_WEEK -> W.range_week
        VoiceQuestion.Window.THIS_MONTH -> W.range_this_month
        VoiceQuestion.Window.LAST_MONTH -> W.range_month
        VoiceQuestion.Window.LAST_6_MONTHS -> W.hudhud_win_6_months
        VoiceQuestion.Window.THIS_YEAR -> W.hudhud_win_this_year
        VoiceQuestion.Window.LAST_YEAR -> W.hudhud_win_last_year
        VoiceQuestion.Window.ALL_TIME -> W.hudhud_win_all_time
    }

    /**
     * What one customer paid ([got]) or took over a span ("Ali ne kal kitna diya"): his own live lines in it, I got or
     * I gave, every one as his page shows it (a paid-now sale's payment and a loan included: money that moved).
     */
    private suspend fun moved(
        context: AnswerEnv, dao: KhataDao, ids: List<Long>, window: VoiceQuestion.Window, got: Boolean,
        parties: List<PartyWithBalance>
    ): AnswerCard {
        val (from, to) = MonthWindow.done(window, context.now())     // money that moved: so far (BC-1360/1361)
        return movedOver(context, dao, ids, from, to, context.getString(windowWord(window)), got, parties) { Hudhud.Ask.Moved(listOf(it), window, got) }
    }

    /** [moved] over [from, to), the span said in [words] (16 Nov 2026: also a day or a month named outright, audit T31). */
    private suspend fun movedOver(
        context: AnswerEnv, dao: KhataDao, ids: List<Long>, from: Long, to: Long, words: String, got: Boolean,
        parties: List<PartyWithBalance>, again: ((Long) -> Hudhud.Ask)? = null
    ): AnswerCard {
        val found = ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
        if (found.isEmpty()) return unknown(context)
        if (found.size > 1) return pick(context, found, again = again)
        val p = found.first()
        // An opening balance (schema 45) is owed from before the book: nothing he paid or took in these days (17 Nov 2026).
        val moves = LedgerLines.of(dao, listOf(p.id))
            .filter { it.timestamp >= from && it.timestamp < to && it.isGiven == !got && !it.isOpening }
            // What a customer PAID is money: goods he brought back are none (R8b-05). What he took, and a supplier's own rows, stay goods and money alike.
            .let { l -> if (got && p.isCustomer && l.isNotEmpty()) dao.moneyEntryIds(p.id).toSet().let { ids -> l.filter { it.id in ids } } else l }
        val way = if (got) W.i_got else W.i_gave
        // Nothing of his in these days (Marhala 6, BC-376): no record, said in words — not "Rs 0".
        if (moves.isEmpty()) {
            return AnswerCard(
                Mood.CALM, label = p.name,
                lines = listOf(context.getString(way) dot words, context.getString(W.hudhud_activity_none)),
                openParty = p.id
            )
        }
        val total = moves.sumOf { it.amount }
        // What the shop paid or took from a supplier is its money (BC-864, as his balance, BC-828): the sum only with REPORTS;
        // a cashier is told how many entries there were.
        if (!balanceShown(p)) {
            return AnswerCard(Mood.CALM, label = p.name,
                lines = listOf(context.getString(way) dot words, AnswerFacts.line(context, W.hudhud_l_entries, moves.size.toString())),
                openParty = p.id)
        }
        // A supplier "given" may be money or goods sent back: the two are said apart (R8b-05).
        val cash = if (got || p.isCustomer) total else dao.moneyEntryIds(p.id).toSet().let { ids -> moves.filter { it.id in ids }.sumOf { it.amount } }
        val apart = if (!Money.isPositive(total - cash)) emptyList() else listOf(
            AnswerFacts.line(context, W.payment_method_cash, money(cash)), AnswerFacts.line(context, W.hudhud_l_returned_worth, money(total - cash))
        )
        return AnswerCard(
            Mood.CALM,
            label = p.name,
            figure = money(total),
            lines = listOf(context.getString(way) dot words) + apart,
            openParty = p.id,
            money = true
        )
    }

    // ---------------------------------------------------------------------------------------------- an entry

    /**
     * An entry said as a fact ("Ali ko 500 diye"): nothing is written here. The card says what was understood — who,
     * how much, which way — and its button opens his page with the form filled in, where every check the form makes
     * (the credit limit above all) still runs and the owner presses Save, as voice entry does. When the words could be
     * several customers, or none, each is offered nearest first; a read-only phone is told it cannot write.
     */
    private fun entry(context: AnswerEnv, ask: Hudhud.Ask.Entry, parties: List<PartyWithBalance>): AnswerCard {
        val way = context.getString(if (ask.isGiven) W.i_gave else W.i_got)
        // Goods said with a count and no price (BC-808): no amount on the card or in the form (it asks), the goods said beside the way.
        val figure = if (ask.priced) money(ask.amount) else null
        val said = listOfNotNull(way, ask.goods)
        if (context.viewer()) {
            return AnswerCard(Mood.CALM, label = way, figure = figure, lines = listOf(context.getString(W.viewer_refused)))
        }
        if (parties.isEmpty()) {
            return AnswerCard(Mood.CALM, label = way, figure = figure,
                lines = listOf(context.getString(W.voice_no_party)), open = ScreenId.KHATA)
        }
        val found = ask.ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
        // Two or more men the words fit (BC-930, the owner's decision of 12 Dec 2026): which one is asked first, nothing pre-filled —
        // the same question Hudhud asks ([Hudhud.personFirst]), here for an entry that reached the card another way (the side's tap).
        if (found.size > 1) (Hudhud.personFirst(ask.copy(ids = found.map { it.id })) as? Hudhud.Ask.DidYouMean)?.let { return whichMan(context, it, parties) }
        if (found.size == 1) {
            val p = found.first()
            return AnswerCard(
                Mood.CALM,
                label = p.name,
                figure = figure,
                // A price of each one said is not "no price said" (BC-825): the card asks for the total in its own words.
                lines = said + context.getString(entryLine(ask)),
                openParty = p.id,
                // The day the sentence said ("kal", "12/11"), never in the future (16 Nov 2026).
                openWith = entryForm(ask.amount, ask.isGiven, ask.day?.let { Hudhud.entryTime(it) }, ask.goods),
                openLabel = W.hudhud_fill_entry,
                money = ask.priced
            )
        }
        // As voice entry's own picker: the names the words recognise, else the whole book nearest the words first
        // (recent dealings first among equals); one tap opens the form filled in for the one chosen.
        // Said to or from "the supplier" with none named (BC-802): the book's suppliers only, never a customer nearest a word.
        val pool = if (ask.suppliers) parties.filter { !it.isCustomer } else parties
        if (found.isEmpty() && ask.suppliers && pool.isEmpty()) {
            return AnswerCard(Mood.CALM, label = way, figure = figure,
                lines = listOf(context.getString(W.hudhud_entry_no_supplier)), open = ScreenId.KHATA)
        }
        val choices = found.ifEmpty {
            NameSearch.rankSpoken(pool.sortedByDescending { it.lastActivity }, ask.nameWords) { it.name }.take(PICK)
        }
        // D46 (the owner, 2 Dec 2026: a cashier sees only the asked customer's balance; BC-815): a choice of several people shows
        // each one's balance only with REPORTS; without it a row names the man only. A supplier's balance is the shop's payable
        // (BC-814), a customer's is his own: neither is the one asked when several are offered.
        val figures = AnswerGate.reports()
        return AnswerCard(
            Mood.CALM,
            // Said to or from "the supplier" (BC-802), the question asks which supplier, never which customer (8 Dec 2026, BC-819).
            label = context.getString(if (ask.suppliers) W.voice_which_supplier else W.voice_which_party,
                if (ask.priced) Format.moneyLtr(ask.amount) else Format.isolate(ask.goods.orEmpty())),
            lines = said,
            rows = choices.map {
                Row(it.id, it.name, if (figures) money(abs(it.balance)) else "", if (figures) side(context, it.balance) else null,
                    amount = ask.amount, isGiven = ask.isGiven, time = ask.day?.let { d -> Hudhud.entryTime(d) }, note = ask.goods)
            },
            // The men the name named are a choice, never cut (BC-795); the nearest of the whole book (none named) are a ranking.
            money = true, quiet = true, choice = found.isNotEmpty()
        )
    }

    /** What opens the customer's entry form filled in: voice entry's own extras. */
    /**
     * Two entries said in one sentence ([Hudhud.Ask.Entries], 16 Nov 2026): "Ali ko 500 diye aur Bashir se 300 liye" was one wrong
     * entry. He fills one at a time: the card lists each entry, and each row — the customer the words name, or the ones they could
     * be — opens that customer's form filled in with that entry's amount, way and day. Nothing is written; a helper's read-only
     * phone is told it cannot write, as for one entry.
     */
    private fun entries(context: AnswerEnv, ask: Hudhud.Ask.Entries, parties: List<PartyWithBalance>): AnswerCard {
        val label = context.getString(W.hudhud_l_entries)
        if (context.viewer()) return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.viewer_refused)))
        val lines = ArrayList<String>()
        lines += context.getString(W.hudhud_entry_one_at_a_time)
        val rows = ArrayList<Row>()
        for (e in ask.entries) {
            val way = context.getString(if (e.isGiven) W.i_gave else W.i_got)
            val found = e.ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
            val choices = found.ifEmpty {
                NameSearch.rankSpoken(parties.sortedByDescending { it.lastActivity }, e.nameWords) { it.name }.take(TWO_PICK)
            }
            val time = e.day?.let { Hudhud.entryTime(it) }
            // Goods with no price said (BC-808): the goods in place of an amount; the form asks for the amount.
            val what = if (e.priced) money(e.amount) else Format.isolate(e.goods.orEmpty())
            lines += way dot what dot found.singleOrNull()?.let { Format.isolate(it.name) } dot
                time?.let { Format.dateOnly(it) }
            for (p in choices) {
                rows += Row(p.id, p.name, if (e.priced) money(e.amount) else "", listOfNotNull(way, e.goods).dotted(),
                    amount = e.amount, isGiven = e.isGiven, time = time, note = e.goods)
            }
        }
        return AnswerCard(Mood.CALM, label = label, lines = lines, rows = rows, money = true, quiet = true)
    }

    /** Customers offered for each of two entries whose words name nobody surely. */
    private const val TWO_PICK = 3

    /** The card's last line for one entry: check and save; no price said, type it; a price of each one said, type the total (BC-825). */
    internal fun entryLine(ask: Hudhud.Ask.Entry): String = when {
        ask.priced -> W.hudhud_entry_check
        ask.rate -> W.hudhud_entry_rate_said
        else -> W.hudhud_entry_no_amount
    }

    fun entryForm(amount: Double, isGiven: Boolean, time: Long? = null, note: String? = null): OpenWith =
        OpenWith.EntryForm(amount, isGiven, time, note)

    // ------------------------------------------------------------------------------------- when he will pay

    /**
     * "Ali kab dega?" by the Payment Radar, by its own rules: only for the owner and a manager (REPORTS), only where
     * the Radar is on (never on a helper's phone), only for customers; the reading from his own lines, his promised day
     * and the promises he was given (PromiseLog), against the shop's normal — the reasons RadarUi gives on his page. He
     * says aloud only the likely days, never the judgement: a customer may be standing at the counter. With no name,
     * who is in his usual paying days today (the morning list's rule).
     */
    private suspend fun whenPays(context: AnswerEnv, dao: KhataDao, ids: List<Long>, parties: List<PartyWithBalance>): AnswerCard {
        val label = context.getString(W.radar_title)
        if (!AnswerGate.reports()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.hudhud_owner_only)))
        }
        if (!context.radarOn()) return AnswerCard(Mood.CALM, label = label, lines = listOf(context.getString(W.radar_state_off)))
        val now = context.now()
        if (ids.isEmpty()) {
            val promises = dao.observePromises().first().associate { it.partyId to it.due }
            val likely = PaymentRadar.likelyNow(LedgerLines.owingOf(dao, parties), context.radarShopDays(dao), promises, now)
            val rows = parties.filter { it.id in likely }.sortedByDescending { it.balance }.take(TOP)
            // BC-1483 (19 Dec 2026): who usually pays about now is an estimate of the Radar, and its heading says so.
            val heading = context.getString(W.hudhud_t_likely_andaza)
            if (rows.isEmpty()) {
                return AnswerCard(Mood.CALM, label = heading, lines = listOf(context.getString(W.hudhud_likely_none)),
                    open = ScreenId.FOLLOW_UP)
            }
            return AnswerCard(
                Mood.GOOD, label = heading,
                rows = rows.map { Row(it.id, it.name, money(it.balance), null) },
                open = ScreenId.FOLLOW_UP
            )
        }
        val found = ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
        if (found.isEmpty()) return unknown(context)
        if (found.size > 1) return pick(context, found)
        val p = found.first()
        if (!p.isCustomer) {
            return AnswerCard(Mood.CALM, label = p.name, figure = money(abs(p.balance)),
                lines = listOf(side(context, p.balance), context.getString(W.hudhud_radar_customers)),
                openParty = p.id, money = true)
        }
        val promise = dao.getParty(p.id)?.harvestPromise
        // A promise history that cannot be read is no empty history: a customer who broke three promises would read as clean.
        val promises = PromiseLog.of(dao.promiseLog(p.id))
        val r = PaymentRadar.read(LedgerLines.of(dao, listOf(p.id)), now, context.radarShopDays(dao), promise, promises)
        val from = r.nextFrom
        val to = r.nextTo
        // Track E (19 Dec 2026): the window is an estimate and says so in its own line ("Andaza: …"); with no window the card says
        // plainly that no date can be estimated. A date is never made up.
        fun likely(w: AnswerEnv): String? =
            if (from != null && to != null) w.getString(W.hudhud_andaza_pay, shortDay(from), shortDay(to)) else null
        val mood = when (r.light) {
            PaymentRadar.Light.GREEN -> Mood.GOOD
            PaymentRadar.Light.AMBER, PaymentRadar.Light.RED -> Mood.CARE
            PaymentRadar.Light.NONE -> Mood.CALM
        }
        return AnswerCard(
            mood,
            label = p.name,
            lines = listOfNotNull(likely(context) ?: context.getString(W.hudhud_andaza_none),
                context.radarReasons(r, promise, context.toneThatWorked(p.id, r.balance))),
            openParty = p.id,
            spoken = { w -> p.name + ": " + (likely(w) ?: w.getString(W.hudhud_andaza_none)) }
        )
    }

    private fun shortDay(t: Long) = DateWords.format("d MMM", t)

    /**
     * Several customers the words could be: each offered, his page a tap away. For the private note (14 Nov 2026) a tap
     * asks for that one's note instead — the note is what was asked, and Hudhud tells it, he does not open a page.
     */
    internal fun pick(context: AnswerEnv, found: List<PartyWithBalance>, facet: Hudhud.Facet? = null, again: ((Long) -> Hudhud.Ask)? = null): AnswerCard {
        // D46 (BC-815): none of the several is the one asked yet; his balance is shown once he is chosen (a cashier: the name only).
        val figures = AnswerGate.reports()
        return AnswerCard(
            Mood.CALM,
            label = context.getString(W.hudhud_pick_party),
            rows = found.map {
                Row(it.id, it.name, if (figures) money(abs(it.balance)) else "", if (figures) side(context, it.balance) else null,
                    // The tap asks on what was asked, of that one man (R8b-26): his last payment, not only his page.
                    ask = again?.invoke(it.id) ?: facet?.let { f -> Hudhud.Ask.Person(listOf(it.id), f) })
            },
            quiet = true,
            choice = true
        )
    }

    // ------------------------------------------------------------------------------------------------ today

    /**
     * What needs the owner today, under the morning's greeting: whom to remind (Follow-up's own rule, the 9 o'clock
     * notice's: [Automations.collect]; the first three named, with who is in his usual paying days where the Radar is
     * the owner's to see) and the bell's own rows (HomeAlerts, less "the app was updated"). Said aloud, it is the
     * greeting and one line of counts — never an amount.
     */
    private suspend fun today(context: AnswerEnv, dao: KhataDao, parties: List<PartyWithBalance>): AnswerCard {
        val now = context.now()
        val radar = AnswerGate.reports() && context.radarOn()
        // Neither read is caught (stage 7, F2): a bell that failed to compute is not "nothing is waiting", and a failed list of whom
        // to remind is not "nobody". The platform tells the failure instead.
        val collect = if (context.viewer()) null else Automations.collect(dao, context.remindedToday(now), now, radar = radar)
        // The cash flow's gap ("the week of 12 Dec is short by Rs 164,000") is the shop's money: only with REPORTS (D46, BC-828).
        val alerts = context.alerts(dao).filter { it.kind != AnswerAlert.Kind.UPDATED && (it.kind != AnswerAlert.Kind.CASHFLOW || AnswerGate.reports()) }
        val remind = collect?.count ?: 0
        // What needs the owner today beyond the bell (25 Nov 2026, plan H5): a promised payment due, a shelf running out; two at most.
        val advice = AnswerAdvisor.needsToday(context, dao, parties, now)
        val lines = ArrayList<String>()
        if (remind > 0) lines += context.quantity(WP.hudhud_greet_remind, remind, remind)
        advice.forEach { lines += "• " + it }
        alerts.forEach { lines += "• " + it.title }
        if (lines.isEmpty()) lines += context.getString(W.hudhud_greet_clear)
        val likely = collect?.likelyIds.orEmpty()
        // D46 (BC-815): whom to remind, by name; each one's balance only with REPORTS (a cashier was asked about nobody).
        val figures = AnswerGate.reports()
        val rows = collect?.top.orEmpty().map {
            Row(it.id, it.name, if (figures) money(it.balance) else "", if (it.id in likely) context.getString(W.radar_likely_now) else null)
        }
        return AnswerCard(
            if (remind == 0 && alerts.isEmpty() && advice.isEmpty()) Mood.GOOD else Mood.CALM,
            label = greeting(context, now), greets = true,
            lines = lines,
            rows = rows,
            open = when {
                remind > 0 -> ScreenId.FOLLOW_UP
                alerts.isNotEmpty() -> ScreenId.ALERTS
                else -> null
            },
            spoken = { w -> spokenGreeting(w, now) + " " + headline(w, remind, alerts.size) }
        )
    }

    /**
     * The morning bubble's line on Home (counts only, never an amount: balances may be hidden): whom to remind today,
     * else how many rows the bell has, else that nothing is waiting. [bell] is the bell's own count.
     */
    suspend fun greetingLine(context: AnswerEnv, dao: KhataDao, bell: Int): String {
        val now = context.now()
        // A failed read is no "0 to remind": it goes up, and Home (which catches it) simply shows no bubble today (stage 7, F2).
        val remind = if (context.viewer()) 0 else Automations.collect(dao, context.remindedToday(now), now).count
        return headline(context, remind, bell)
    }

    private fun headline(context: AnswerEnv, remind: Int, bell: Int): String = when {
        remind > 0 -> context.quantity(WP.hudhud_greet_remind, remind, remind)
        bell > 0 -> context.quantity(WP.hudhud_greet_alerts, bell, bell)
        else -> context.getString(W.hudhud_greet_clear)
    }

    /**
     * The greeting by the shop's country and the hour ([Hudhud.greeting], the owner's rule), with what the owner asked
     * to be called when he gave it ("Assalam-o-Alaikum, Ali bhai!", 13 Nov 2026).
     */
    fun greeting(context: AnswerEnv, now: Long = context.now()): String {
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        val word = context.getString(
            when (Hudhud.greeting(context.profile.country(), hour, GreetingStyle.of(context.profile.country(), context.faithMode()))) {
                Hudhud.Greeting.SALAAM -> W.hudhud_greet_salaam
                Hudhud.Greeting.MORNING -> W.hudhud_greet_morning
                Hudhud.Greeting.AFTERNOON -> W.hudhud_greet_afternoon
                Hudhud.Greeting.EVENING -> W.hudhud_greet_evening
            }
        )
        return called(context, word)
    }

    /** The greeting [word] with the owner's name when he gave one. */
    private fun called(context: AnswerEnv, word: String): String {
        val name = context.callMe() ?: return word
        return context.getString(W.hudhud_greet_named, word.trimEnd('!', '\uFF01', ' '), Format.isolate(name))
    }

    /**
     * [greeting] for the voice: ended as a sentence. In the right-to-left languages the written one with a name has no mark of its own
     * (22 Dec 2026, BC-1596: beside a name in Latin letters the "!" stood in front of it, "!Kamran"), and without a stop he would run
     * straight into what he says next.
     */
    private fun spokenGreeting(context: AnswerEnv, now: Long = context.now()): String =
        closed(greeting(context, now))

    /** [greeting] ended as a sentence, for words that follow it. */
    private fun closed(greeting: String): String = greeting.trimEnd().let { g -> if (g.last() in "!\uFF01.\u06D4\u0964") g else "$g!" }

    /** An amount with its heading: glad of more than nothing unless it is what the shop owes ([calm]). */
    /** [user]'s own counter sales today (the owner's T5): his tickets' total and count; the shop's total stays the owner's. */
    private suspend fun ownSales(context: AnswerEnv, dao: KhataDao, user: String): AnswerCard {
        val (dayStart, dayEnd) = MonthWindow.today(context.now())     // the day so far, as the shop's own (BC-1361)
        val total = dao.salesTotalByUser(user, dayStart, dayEnd)
        val count = dao.salesCountByUser(user, dayStart, dayEnd)
        return AnswerCard(
            if (Money.isPositive(total)) Mood.GOOD else Mood.CALM,
            label = context.getString(W.hudhud_own_sales_label),
            figure = money(total),
            lines = listOf(
                context.getString(W.hudhud_own_sales_count, count),
                context.getString(W.hudhud_own_sales_shop)
            ),
            open = ScreenId.SHIFT,
            money = true
        )
    }

    /**
     * A sale over [from, to) by [KhataDao.salesTotalBetween] — or, when the span holds no sale at all
     * ([KhataDao.salesCountBetween], the same rows), "Nothing was sold in these days" (Marhala 6, NO_DATA, BC-374): a new shop
     * asking this month's sale is told there is no record, never "Rs 0". A sale written at nought (goods at no price) is a
     * record, and its "Rs 0" stands.
     */
    private suspend fun saleSum(
        context: AnswerEnv, dao: KhataDao, labelRes: String, label: String, from: Long, to: Long, open: ScreenId
    ): AnswerCard =
        if (dao.salesCountBetween(from, to) == 0) noRecord(label, context.getString(W.hudhud_top_goods_none), open)
        else sum(labelRes, label, dao.salesTotalBetween(from, to), open)

    /** No record of what was asked, said in [words] under its heading — no figure, nothing said as money (NO_DATA). */
    internal fun noRecord(label: String?, words: String, open: ScreenId?) =
        AnswerCard(Mood.CALM, label = label, lines = listOf(words), open = open)

    private fun sum(labelRes: String, label: String, value: Double, open: ScreenId, calm: Boolean = false) = AnswerCard(
        if (!calm && Money.isPositive(value)) Mood.GOOD else Mood.CALM,
        label = label,
        figure = money(value),
        open = open,
        money = true
    )

    // -------------------------------------------------------------------------------------- customers by name

    private fun named(context: AnswerEnv, ids: List<Long>, parties: List<PartyWithBalance>): AnswerCard {
        val byId = parties.associateBy { it.id }
        val found = ids.mapNotNull { byId[it] }
        if (found.isEmpty()) return unknown(context)
        if (found.size == 1) {
            val p = found.first()
            // A supplier's balance is the shop's payable, a shop figure (BC-828, as BC-814): only with REPORTS. A customer asked by
            // name is told to everyone who may open the sheet (D46: the asked customer's balance, needed to collect).
            if (!balanceShown(p)) {
                return AnswerCard(Mood.CALM, label = p.name, lines = listOf(context.getString(W.hudhud_owner_only)), openParty = p.id)
            }
            return AnswerCard(
                Mood.CALM,
                label = p.name,
                figure = money(abs(p.balance)),
                lines = listOf(side(context, p.balance)),
                openParty = p.id,
                money = true
            )
        }
        return pick(context, found)
    }

    /**
     * Whether the book holds an account of a name (master plan v2 track A, 19 Dec 2026): "Kya Adnan Aslam ka khata hai?". One man found:
     * "Ji, Adnan Aslam ka khata hai." and his account OFFERED as a tap ([AnswerCard.options]; the tap asks his balance, whose card has
     * its Open button) — nothing opens by itself, no figure is told. Two or more: each a row to tap, no figure. None: "not found", in
     * the words said, with near names offered as taps (never confirmed as the man asked). A man the asker may not see in the book by
     * name ([balanceShown]: a supplier, the shop's payable, only with REPORTS) is neither confirmed nor denied: for such an asker the
     * "not found" line says it looked among the customers, which is what it did.
     */
    private fun exists(c: AnswerEnv, ask: Hudhud.Ask.Exists, parties: List<PartyWithBalance>): AnswerCard {
        val byId = parties.associateBy { it.id }
        val found = ask.ids.distinct().mapNotNull { byId[it] }.filter(::balanceShown)
        if (found.size == 1) {
            val p = found.single()
            val open = Hudhud.Ask.Parties(listOf(p.id))
            return AnswerCard(
                Mood.CALM,
                lines = listOf(c.getString(W.hudhud_exists_yes, Format.isolate(p.name))),
                options = listOf(open),
                optionLabels = mapOf(open to c.getString(W.hudhud_exists_open, Format.isolate(p.name))),
                ask = ask
            )
        }
        if (found.size > 1) {
            return AnswerCard(
                Mood.CALM,
                lines = listOf(c.getString(W.hudhud_exists_many)),
                rows = found.map { Row(it.id, it.name, "", null, ask = Hudhud.Ask.Parties(listOf(it.id))) },
                choice = true,
                ask = ask
            )
        }
        val none = c.getString(if (AnswerGate.reports()) W.hudhud_exists_none else W.hudhud_exists_none_customer, Format.isolate(ask.said))
        val near = ask.near.distinct().filter { it !in ask.ids }.mapNotNull { byId[it] }.filter(::balanceShown)
        val offered = near.map { Hudhud.Ask.Parties(listOf(it.id)) }
        return AnswerCard(
            Mood.CALM,
            lines = listOf(none) + (if (near.isEmpty()) emptyList() else listOf(c.getString(W.hudhud_exists_near))),
            options = offered,
            optionLabels = near.associate { Hudhud.Ask.Parties(listOf(it.id)) to it.name },
            ask = ask
        )
    }

    /**
     * Whether one asked man's balance may be told (D46, BC-828): a customer's to everyone who may open the sheet; a supplier's (what the
     * shop owes him, its payable) only with REPORTS, as the supplier picker's rows (BC-814).
     */
    internal fun balanceShown(p: PartyWithBalance): Boolean = p.isCustomer || AnswerGate.reports()

    /** Which way a balance runs, said to the owner as "you": Hudhud's own words, not the lists' labels, which say "I" (RK-242). */
    internal fun side(context: AnswerEnv, balance: Double): String = context.getString(
        when {
            Money.isPositive(balance) -> W.hudhud_side_get
            Money.isNegative(balance) -> W.hudhud_side_give
            else -> W.settled
        }
    )

    // ------------------------------------------------------------------------------------- backup and drawer

    /**
     * The backup as the bell judges it: another phone's, a failed one, none, a week old, or in order. The owner's alone (D18, decided 13 Dec 2026,
     * built 15 Dec 2026, batch F1), as the Backup screen is (Access.OWNER_ONLY holds BACKUP): a manager and a cashier are told only the owner
     * can see it, with no day and no state of a copy.
     */
    private fun backup(context: AnswerEnv): AnswerCard {
        val label = context.getString(W.coach_title_backup)
        if (!AnswerGate.backup()) return AnswerFacts.ownerExact(context, label)
        val last = context.lastBackupAt()
        val other = context.otherPhoneAt()
        val failed = context.backupFailedAt()
        fun care(title: String, sub: String) = AnswerCard(
            Mood.CARE, label = label, lines = listOf(title, sub), open = ScreenId.BACKUP
        )
        return when {
            other > last -> care(context.getString(W.notif_backup_other_phone_title), context.getString(W.na_backup_other_phone_sub))
            failed > last -> care(context.getString(W.notif_backup_failed_title), context.getString(W.na_backup_failed_sub))
            last == 0L -> care(context.getString(W.na_backup_never), context.getString(W.na_backup_sub))
            else -> {
                val days = ((context.now() - last) / DAY_MS).toInt()
                if (days >= OLD_BACKUP_DAYS) {
                    care(context.getString(W.na_backup, days.toString()), context.getString(W.na_backup_sub))
                } else {
                    val line = context.getString(W.business_last_backup, Format.dateOnly(last))
                    AnswerCard(Mood.GOOD, label = label, lines = listOf(line), open = ScreenId.BACKUP)
                }
            }
        }
    }

    /**
     * The book seal's newest day under the backup's own answer (24 Nov 2026, the catalog's last book_seals columns): "Book
     * seal: <when> · N entries sealed", read from the newest seal's day and count alone ([KhataDao.latestSealHead], a [SealStamp]: never its
     * leaves, its digests or its signed tokens, which are not even read into memory, BC-1274). Told to who may open the Seal screen (the
     * owner: it hangs off Backup, which only the owner opens; settings() asks, the same owner-only level as [AnswerGate.backup] that the
     * backup's own answer asks since D18), and only when the book has a
     * seal. It says what was written and when, never that anything is proved: the phone's clock dates it, the time services'
     * answers are the Seal screen's to show. Nothing is added for a cashier, a manager or a book that was never sealed.
     */
    private suspend fun sealNote(context: AnswerEnv, dao: KhataDao, card: AnswerCard): AnswerCard {
        if (!AnswerGate.settings()) return card
        val head = HudhudReadFailure.bestEffort<SealStamp?>(null) { dao.latestSealHead() } ?: return card
        val line = AnswerFacts.line(context, W.muhar_title, AnswerFacts.whenOf(context, head.sealedAt)) dot
            context.quantity(WP.muhar_entries, head.leafCount, head.leafCount)
        return card.copy(lines = card.lines + line)
    }

    /**
     * What should be in the drawer now, by Close the day's own rule, and since when it is counted. Behind REPORTS like
     * every figure: told to a cashier before he counts, the expected cash says how much could go missing unseen.
     */
    private suspend fun drawer(context: AnswerEnv, dao: KhataDao): AnswerCard {
        if (!AnswerGate.reports()) {
            return AnswerCard(Mood.CALM, label = context.getString(W.z_expected),
                lines = listOf(context.getString(W.hudhud_owner_only)))
        }
        val f = DayCloseMath.drawerByTheBooks(dao, context.now())
        val last = f.last
        val since = if (last == null) context.getString(W.dayclose_since_first)
        else context.getString(W.dayclose_since_last, Format.dateTime(last.closedAt))
        val expected = f.expected
        return AnswerCard(
            Mood.CALM,
            label = context.getString(W.z_expected),
            figure = money(expected),
            lines = listOf(since),
            open = ScreenId.CASHBOOK,
            money = true
        )
    }

    // ---------------------------------------------------------------------------------------------- help

    private fun help(context: AnswerEnv, key: String): AnswerCard {
        val page = PAGES.firstOrNull { it.key == key } ?: return unknown(context)
        val limit = AnswerGate.pageLimit(context, page.gate)
        return AnswerCard(
            Mood.CALM,
            label = context.getString(page.title),
            lines = listOf(context.getString(page.body)) + listOfNotNull(limit?.let { context.getString(it) }),
            open = page.open,
            // Said in full when short, else its first sentences and that the rest is on the screen (13 Nov 2026); the
            // limit is said after it either way (15 Nov 2026).
            // A page whose text has no full stop (a title) was read into the limit as one sentence (23 Dec 2026, BC-2606).
            spoken = { w ->
                val said = HudhudSpeech.upTo(w.getString(page.body), SAY_HELP, w.getString(W.hudhud_more_on_screen))
                if (limit == null) said else endWith(said, sentenceEnd(w)) + " " + w.getString(limit)
            }
        )
    }

    // ------------------------------------------------------------------------------------------ chips

    /** A chip's words for [ask] (13 Nov 2026: next steps, "did you mean", the day's own questions); null: no chip. */
    fun chipLabel(c: AnswerEnv, ask: Hudhud.Ask): String? = when (ask) {
        is Hudhud.Ask.Figure -> c.getString(labelOf(ask.kind))
        is Hudhud.Ask.Period -> c.getString(periodLabel(ask.measure, ask.window))
        is Hudhud.Ask.Trend -> c.getString(W.hudhud_t_trend)
        is Hudhud.Ask.Advise -> c.getString(AnswerAdvisor.titleOf(ask.of))
        is Hudhud.Ask.Knowledge -> AnswerKnowledge.chipLabel(c, ask)
        Hudhud.Ask.Abilities -> c.getString(W.hudhud_chip_abilities)
        Hudhud.Ask.Today -> c.getString(W.hudhud_chip_today)
        Hudhud.Ask.BackupStatus -> c.getString(W.hudhud_chip_backup)
        Hudhud.Ask.Drawer -> c.getString(W.hudhud_chip_drawer)
        is Hudhud.Ask.WhenPays -> c.getString(if (ask.ids.isEmpty()) W.hudhud_chip_likely else W.hudhud_chip_when_pays)
        is Hudhud.Ask.Chat -> if (ask.talk == Hudhud.Talk.WHO_ARE_YOU) c.getString(W.hudhud_chip_who) else null
        is Hudhud.Ask.About -> when (ask.topic) {
            Hudhud.AboutTopic.OWNER_NAME -> c.getString(W.hudhud_chip_my_name)
            Hudhud.AboutTopic.MAKER -> c.getString(W.hudhud_chip_maker)
            Hudhud.AboutTopic.PRIVACY -> c.getString(W.hudhud_chip_privacy)
            Hudhud.AboutTopic.TAWHEED -> c.getString(W.hudhud_chip_tawheed)
            Hudhud.AboutTopic.HAMD -> c.getString(W.hudhud_chip_hamd)
            Hudhud.AboutTopic.RISALAT -> c.getString(W.hudhud_chip_risalat)
            // The app's own history and his story (14 Nov 2026). The first day of the work has no chip of its own: the
            // journey's card says it.
            Hudhud.AboutTopic.HOOPOE_STORY -> c.getString(W.hudhud_chip_story)
            Hudhud.AboutTopic.APP_PUBLISHED -> c.getString(W.hudhud_chip_published)
            Hudhud.AboutTopic.HUDHUD_ADDED -> c.getString(W.hudhud_chip_hudhud_added)
            Hudhud.AboutTopic.APP_JOURNEY -> c.getString(W.hudhud_chip_history)
            else -> null
        }
        is Hudhud.Ask.Shop -> when (ask.facet) {
            Hudhud.ShopFacet.NAME -> c.getString(W.business_name)
            Hudhud.ShopFacet.PHONE -> c.getString(W.hudhud_chip_shop_phone)
            Hudhud.ShopFacet.ALL -> c.getString(W.hudhud_chip_shop)
            else -> null
        }
        is Hudhud.Ask.NeedName -> c.getString(W.hudhud_chip_someone)
        is Hudhud.Ask.Cashbook -> c.getString(if (ask.spent) W.hudhud_t_spent else W.hudhud_chip_cashbook)
        is Hudhud.Ask.Returns -> c.getString(W.hudhud_chip_returns)
        is Hudhud.Ask.Guessed -> chipLabel(c, ask.ask)
        is Hudhud.Ask.Now -> chipLabel(c, ask.ask)
        // S15: a choice of meanings offered as one chip is "Ye nahi?" — the other readings of a guess.
        is Hudhud.Ask.DidYouMean -> if (ask.unsure == null) c.getString(W.hudhud_chip_not_this) else null
        // A span he cannot give, taken as the question it was asked of ("Taken as: Goods that came in").
        is Hudhud.Ask.SpanLimit -> ask.options.firstOrNull()?.let { spanQuestion(c, it) }
        Hudhud.Ask.Clock -> c.getString(W.hudhud_chip_date)
        is Hudhud.Ask.Parties -> if (ask.ids.size == 1) c.getString(W.hudhud_l_balance) else null
        is Hudhud.Ask.Person -> c.getString(
            when (ask.facet) {
                Hudhud.Facet.PHONE -> W.hudhud_l_phone
                Hudhud.Facet.DETAILS -> W.hudhud_chip_details
                Hudhud.Facet.LAST_PAYMENT -> W.hudhud_l_last_payment
                Hudhud.Facet.LAST_ENTRY -> W.hudhud_l_last_entry
                Hudhud.Facet.SINCE -> W.hudhud_l_since
                Hudhud.Facet.LIMIT -> W.credit_limit
                Hudhud.Facet.PROMISE -> W.hudhud_l_promise
                Hudhud.Facet.ENTRIES -> W.hudhud_l_entries
                Hudhud.Facet.NOTE -> W.party_note_label
            }
        )
        is Hudhud.Ask.Goods -> c.getString(
            when (ask.facet) {
                Hudhud.GoodsFacet.OVERVIEW -> W.hudhud_chip_details
                Hudhud.GoodsFacet.PRICE -> W.hudhud_l_price
                Hudhud.GoodsFacet.STOCK -> W.hudhud_l_stock
                Hudhud.GoodsFacet.COST -> if (ask.margin) W.hudhud_kn_k201_title else W.hudhud_l_cost
                Hudhud.GoodsFacet.SUPPLIERS -> W.hudhud_chip_suppliers
                Hudhud.GoodsFacet.LAST_IN -> W.hudhud_l_last_in
                Hudhud.GoodsFacet.BUYERS -> W.hudhud_chip_buyers
                Hudhud.GoodsFacet.SOLD -> W.hudhud_chip_sold
                Hudhud.GoodsFacet.COVER -> W.hudhud_chip_cover
                Hudhud.GoodsFacet.LABEL -> W.hudhud_l_reg
                Hudhud.GoodsFacet.BARCODE -> W.csv_col_barcode
                Hudhud.GoodsFacet.PACK -> W.hudhud_l_pack
                Hudhud.GoodsFacet.TAX -> W.product_tax_rate
                Hudhud.GoodsFacet.SHELF -> W.hudhud_l_shelf
                Hudhud.GoodsFacet.ADDED -> W.hudhud_l_added
                Hudhud.GoodsFacet.BATCHES -> W.inspector_count_batches
                Hudhud.GoodsFacet.SCHEME -> W.schemes_title
            }
        )
        is Hudhud.Ask.Count -> {
            val title = when (ask.thing) {
                Hudhud.Thing.CUSTOMERS -> W.hudhud_t_customers
                Hudhud.Thing.SUPPLIERS -> W.hudhud_t_suppliers
                Hudhud.Thing.PRODUCTS -> W.tile_products
                Hudhud.Thing.STAFF -> W.hudhud_t_staff
                Hudhud.Thing.ENTRIES -> W.hudhud_l_entries
                Hudhud.Thing.INVOICES -> W.invoices
                Hudhud.Thing.BILLS -> W.supplier_bills
                Hudhud.Thing.TICKETS -> W.hudhud_t_tickets
                Hudhud.Thing.CALCULATIONS -> W.hudhud_t_calculations
                Hudhud.Thing.APP_OPENS -> W.hudhud_t_app_opens
            }
            val w = ask.window
            if (w == null) c.getString(title) else c.getString(title) dot c.getString(windowWord(w))
        }
        is Hudhud.Ask.Status -> c.getString(
            when (ask.of) {
                Hudhud.StatusOf.CHEQUES -> W.cheques
                Hudhud.StatusOf.PLANS -> W.nav_plans
                Hudhud.StatusOf.BILLS -> W.supplier_bills
                Hudhud.StatusOf.LOW_STOCK -> W.hudhud_t_low
                Hudhud.StatusOf.BOOK -> W.hudhud_chip_book
                Hudhud.StatusOf.STAFF -> W.hudhud_t_salary
                Hudhud.StatusOf.INVOICES -> W.hudhud_t_invoices_due
            }
        )
        is Hudhud.Ask.Paper -> c.getString(
            when (ask.of) {
                Hudhud.PaperOf.BILL -> W.hudhud_t_last_bill
                Hudhud.PaperOf.ORDER -> W.hudhud_t_last_order
                Hudhud.PaperOf.INVOICE -> W.hudhud_t_last_invoice
                Hudhud.PaperOf.SCHEMES -> W.schemes_title
            }
        )
        is Hudhud.Ask.Deliveries -> c.getString(W.hudhud_t_deliveries)
        is Hudhud.Ask.Activity -> c.getString(W.hudhud_chip_activity)
        is Hudhud.Ask.Collected -> c.getString(W.hudhud_chip_collected)
        is Hudhud.Ask.TopGoods -> c.getString(W.hudhud_t_top_goods)
        Hudhud.Ask.Qarz -> c.getString(W.hudhud_t_qarz)
        Hudhud.Ask.Automations -> c.getString(W.auto_title)
        // Track E (19 Dec 2026).
        Hudhud.Ask.Remind -> c.getString(W.hudhud_chip_remind)
        is Hudhud.Ask.Reorder -> c.getString(if (ask.draft) W.hudhud_t_order_draft else W.hudhud_chip_reorder)
        // The names are the card's to give ([MeantAnswer.labels]); a chip alone says the question without them.
        is Hudhud.Ask.Meant -> MeantWords.line(c, ask, MeantWords.Names.NONE)
        is Hudhud.Ask.OffTopic -> null
        // A value of the look as a chip: "Text size Large", "Theme Dark" (the others, a step and "show", have none).
        is Hudhud.Ask.Look -> when (val r = ask.request) {
            is HudhudLook.Request.SizeTo -> lookChip(c, r.setting, r.level)
            is HudhudLook.Request.ThemeTo -> lookChip(c, r.setting, r.mode)
            else -> null
        }
        else -> null
    }

    private fun lookChip(c: AnswerEnv, setting: HudhudLook.Setting, value: Int): String =
        c.getString(lookName(setting)) + " " + c.getString(lookWord(setting, value))

    /** The look's other values as questions, one tap each: asked after a card about the setting. */
    private fun lookChips(c: AnswerEnv, setting: HudhudLook.Setting): List<Hudhud.Ask> =
        HudhudLook.others(setting, lookValue(c, setting)).map {
            Hudhud.Ask.Look(if (setting == HudhudLook.Setting.SIZE) HudhudLook.Request.SizeTo(it) else HudhudLook.Request.ThemeTo(it))
        }

    /**
     * The Personal tab's questions (14 Nov 2026, the owner: "personal tab ho, highlight na ho; personal cheezein personal hi
     * rahein"): Hudhud's own story and the three of faith. They are on that quiet tab only: no main chip, no card, no
     * notification and no screen leads to them, and the shop's figures are never beside them.
     */
    fun personalChips(): List<Hudhud.Ask> = listOf(
        Hudhud.Ask.About(Hudhud.AboutTopic.HOOPOE_STORY), Hudhud.Ask.About(Hudhud.AboutTopic.TAWHEED),
        Hudhud.Ask.About(Hudhud.AboutTopic.HAMD), Hudhud.Ask.About(Hudhud.AboutTopic.RISALAT)
    )

    /**
     * The chips under an answer, on every platform (13 Nov 2026, the owner: "kehne wala jo keyword de raha hai, us hisaab se
     * suggestion de"; shared 16 Nov 2026): for a guess ([guessed]), the other meanings its words could have, then what
     * follows the guess; for words he could not place, the nearest meanings he knows; else what follows the answer. [options]
     * are the card's own "did you mean" chips.
     */
    fun chipsFor(
        c: AnswerEnv, heard: String, ask: Hudhud.Ask?, options: List<Hudhud.Ask>, guessed: Boolean,
        names: List<Hudhud.Name>, products: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String,
        /** The app's context (S18, [HudhudContext]); null: no re-ranking, no cap, no situation chips (today's lists, role-filtered). */
        ctx: HudhudContext? = null,
        /** The talk as it stands for this turn (the repeat penalty of [ranked]). */
        state: HudhudDialogue.State? = null
    ): List<Hudhud.Ask> {
        if (ask == null) return emptyList()
        // RV1 4.3 (19 Dec 2026): every chip passes the role rule of [next] — a cashier is never shown a question he may not open.
        val raw = chipsOf(c, heard, ask, options, guessed, names, products, topics, language)
        // "Ye nahi?" under a guess: the sentence's other readings behind one tap (S15); with none, the tap shows the screens' questions.
        val alternates = if (guessed) Hudhud.suggest(heard, names, topics, language, products, skip = ask).filter { allowed(c, it) } else emptyList()
        fun mended(a: Hudhud.Ask) = if (a == NOT_THIS && alternates.isNotEmpty()) Hudhud.Ask.DidYouMean(alternates) else a
        // The not-this tap itself (an empty choice): the screens' own questions, the manual route.
        if (ask is Hudhud.Ask.DidYouMean && ask.unsure == null && ask.options.isEmpty()) {
            return contextChips(c, ctx ?: HudhudContext(HudhudContext.Screen.HOME, hour = -1))
        }
        // Without the app's context the lists keep today's order, only role-filtered.
        val base = raw.map(::mended).filter { allowed(c, it) }.distinct()
        if (ctx == null) return base
        // With it: the card's own choices first and whole; the rest ranked (S18) after the worry's questions, cut to three in all.
        val own = options.map(::mended).filter { allowed(c, it) }.distinct()
        val situation = if (ask == Hudhud.Ask.Unknown || guessed) situation(heard, ctx).filter { allowed(c, it) } else emptyList()
        val rest = (situation + base).filter { it !in own }.distinct()
            // S6: a refusal or words not placed with nothing else to offer shows the screen's own questions, never an empty row.
            .ifEmpty { if (ask is Hudhud.Ask.OffTopic || ask == Hudhud.Ask.Unknown) contextChips(c, ctx) else emptyList() }
        return own + ranked(c, ctx, state, rest, max = maxOf(0, MAX_CHOICES - own.size))
    }

    /** The chips as they were made before S18 (the kind gate's offer, the card's options, suggestions, next steps), unfiltered. */
    private fun chipsOf(
        c: AnswerEnv, heard: String, ask: Hudhud.Ask, options: List<Hudhud.Ask>, guessed: Boolean,
        names: List<Hudhud.Name>, products: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String
    ): List<Hudhud.Ask> {
        // The kind gate (Marhala 3): on a turn of a kind that may not open a name (a meaning, talk...), the chips read no name either —
        // the sentence is never read again with the whole book — but ONE chip may offer the account its words named ("Danish ka
        // khata?", the owner's O2), opened only when tapped.
        val kd = Hudhud.kindOf(heard, names, products)
        if (kd != null && !kd.data) {
            val offer = Hudhud.offerOf(heard, names, products, kd)
            val rest = when {
                ask == Hudhud.Ask.Unknown -> Hudhud.suggest(heard, emptyList(), topics, language, emptyList())
                guessed -> options + Hudhud.suggest(heard, emptyList(), topics, language, emptyList(), skip = ask) + next(c, ask)
                else -> options + next(c, ask)
            }
            return (listOfNotNull(offer) + rest).distinct()
        }
        return when {
            ask == Hudhud.Ask.Unknown -> Hudhud.suggest(heard, names, topics, language, products)
            guessed -> options + Hudhud.suggest(heard, names, topics, language, products, skip = ask) + next(c, ask)
            else -> options + next(c, ask)
        }
    }

    // ------------------------------------------------------------------------------------- restate-first and the one offer (track A)

    /**
     * The words around the card for [frame]'s restate line and offer (master plan v2 track A), in [c]'s language: what was understood
     * ([restateText]) and the offer's tail ([offerText]). Null when the frame has neither. Both platforms draw and say exactly these,
     * the screen in the app's language and the voice in its own ([HudhudReply.shown], [HudhudReply.speech]).
     */
    fun extras(c: AnswerEnv, ask: Hudhud.Ask, frame: HudhudReply.Frame): HudhudReply.Extras? {
        val u = frame.understood
        val o = frame.offer
        // Only an answer that says what it understood rests on something (never a clamp, the guide or a repeat), said in full.
        val basis = if (u != null && frame.speak == HudhudReply.Speak.FULL) basisOf(ask) else null
        if (u == null && o == null) return null
        return HudhudReply.Extras(u?.let { restateText(c, it) }, o?.let { offerText(c, ask, it) }, basis?.let { c.getString(it) })
    }

    /**
     * The one line on what a figure rests on, where its bare number is easily taken for more than it is (22 Dec 2026, BC-2103): this app's
     * profit is BEFORE the expenses, a sale is not cash in hand, and what is to get or to give is not the two set against each other.
     * It holds no figure and no name, so it stays outside the card and an amount kept hidden stays hidden. Null: nothing to add.
     */
    internal fun basisOf(ask: Hudhud.Ask): String? = when (ask) {
        is Hudhud.Ask.Now -> basisOf(ask.ask)
        is Hudhud.Ask.Period -> if (ask.measure == Hudhud.Measure.PROFIT) W.hudhud_basis_profit else W.hudhud_basis_sales
        is Hudhud.Ask.Figure -> when (ask.kind) {
            VoiceQuestion.Kind.PROFIT_MONTH -> W.hudhud_basis_profit
            VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> W.hudhud_basis_sales
            VoiceQuestion.Kind.TO_GET -> W.hudhud_basis_get
            VoiceQuestion.Kind.TO_GIVE -> W.hudhud_basis_give
            else -> null
        }
        else -> null
    }

    /**
     * The restate line in words (track A): the template of [u]'s kind with the resolved name and the reading's own chip words
     * ([chipLabel]); a topic with no chip words, or a man with no name, says nothing (null) — a line is never made up.
     */
    fun restateText(c: AnswerEnv, u: HudhudReply.Understood): String? {
        val name = u.name?.let { Format.isolate(it) }
        // A topic with no chip words is said by the card's own heading (S1.1); a man's fact never by it (the heading holds his name).
        val topic = u.topic?.let { chipLabel(c, it) ?: u.label?.takeIf { l -> u.kind == HudhudReply.Restate.TOPIC && l.none { it.isDigit() } } }?.let(::plain)
        return when (u.kind) {
            HudhudReply.Restate.BALANCE, HudhudReply.Restate.EXISTS, HudhudReply.Restate.NAME -> name?.let { c.getString(u.kind.key, it) }
            HudhudReply.Restate.ABOUT -> when {
                name == null -> null
                topic == null -> c.getString(HudhudReply.Restate.NAME.key, name)
                else -> c.getString(u.kind.key, name, topic)
            }
            HudhudReply.Restate.TOPIC -> topic?.let { c.getString(u.kind.key, it) }
        }
    }

    /** The offer's tail (track A): an account found is offered to be shown; any other offer by its chip words. */
    fun offerText(c: AnswerEnv, ask: Hudhud.Ask, offer: Hudhud.Ask): String? =
        if (ask is Hudhud.Ask.Exists) c.getString(W.hudhud_offer_open)
        else if (offer is Hudhud.Ask.Reorder && offer.draft) c.getString(W.hudhud_offer_draft)
        else chipLabel(c, offer)?.let(::plain)?.let { c.getString(W.hudhud_offer_more, it) }

    /** Chip words without the question mark or full stop at their end, to stand inside a sentence. */
    private fun plain(s: String): String? = s.trim().trimEnd('?', '\u061F', '.', '\u06D4', '।', '!').trim().takeIf { it.isNotEmpty() }

    /**
     * The ONE next step offered after an answer (track A, "next-step offer"): only where the app has the reader for it, and only what
     * [next] would offer this asker anyway (its role filter: a figure behind REPORTS is never offered to a cashier). An account found
     * by an existence question is offered to be shown ([exists]'s own tap, among the card's [options]). Null: nothing is offered, and "haan" takes nothing.
     */
    fun offerFor(c: AnswerEnv, ask: Hudhud.Ask, options: List<Hudhud.Ask>, card: AnswerCard? = null): Hudhud.Ask? {
        // BC-1485 (19 Dec 2026): after a true zero ("nothing is low") no next step is offered — its answer would be another zero.
        if (card != null && zeroState(c, card)) return null
        if (ask is Hudhud.Ask.Exists) {
            return options.singleOrNull()?.takeIf { o -> o is Hudhud.Ask.Parties && o.ids.singleOrNull()?.let { it in ask.ids } == true }
        }
        val want = offerOf(ask) ?: return null
        return next(c, ask).firstOrNull { it == want }?.takeIf { chipLabel(c, it) != null }
    }

    /** A card that is a true zero of the book's state ([HudhudCoordinator.STATE_ZERO]): no figure, no rows, one of those lines. */
    internal fun zeroState(c: AnswerEnv, card: AnswerCard): Boolean {
        if (card.figure != null || card.rows.isNotEmpty() || card.lines.isEmpty()) return false
        val zero = HudhudCoordinator.STATE_ZERO.map { k -> c.getString(k).trim() }.toSet()
        return card.lines.any { it.trim() in zero }
    }

    /** The offer table: after this reading, this one (each also among [next]'s chips). */
    private fun offerOf(ask: Hudhud.Ask): Hudhud.Ask? = when (ask) {
        is Hudhud.Ask.Parties -> ask.ids.singleOrNull()?.let { Hudhud.Ask.Person(listOf(it), Hudhud.Facet.LAST_PAYMENT) }
        is Hudhud.Ask.Person -> ask.ids.singleOrNull()?.let { Hudhud.Ask.Parties(listOf(it)) }
        is Hudhud.Ask.Goods -> ask.ids.singleOrNull()?.let { id ->
            when (ask.facet) {
                Hudhud.GoodsFacet.PRICE -> Hudhud.Ask.Goods(listOf(id), Hudhud.GoodsFacet.STOCK)
                Hudhud.GoodsFacet.STOCK -> Hudhud.Ask.Goods(listOf(id), Hudhud.GoodsFacet.PRICE)
                else -> null
            }
        }
        // Track E (19 Dec 2026): the low shelf offers what to order; the order list offers its draft (opened only by the card's button).
        is Hudhud.Ask.Status -> if (ask.of == Hudhud.StatusOf.LOW_STOCK) Hudhud.Ask.Reorder() else null
        is Hudhud.Ask.Reorder -> if (ask.draft) null else Hudhud.Ask.Reorder(draft = true)
        is Hudhud.Ask.Figure -> when (ask.kind) {
            VoiceQuestion.Kind.SALES_TODAY -> Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.YESTERDAY)
            VoiceQuestion.Kind.SALES_MONTH -> Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.LAST_MONTH)
            VoiceQuestion.Kind.PROFIT_MONTH -> Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH)
            VoiceQuestion.Kind.TO_GET -> Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST)
            else -> null
        }
        else -> null
    }

    /**
     * The questions he always knows, as chips (shared 16 Nov 2026, the phone's sheet and the computer's panel): what he can
     * tell first, today's, then the figures only for those who may see them (REPORTS), the Radar's where it is on.
     */
    fun usualChips(c: AnswerEnv): List<Hudhud.Ask> {
        val reports = AnswerGate.reports()
        return buildList {
            add(Hudhud.Ask.Abilities)
            add(Hudhud.Ask.Today)
            if (reports) add(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
            if (reports && c.radarOn()) add(Hudhud.Ask.WhenPays(emptyList()))
            if (reports) add(Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST))
            if (reports) add(Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY))
            if (AnswerGate.backup()) add(Hudhud.Ask.BackupStatus)
            if (reports) {
                add(Hudhud.Ask.Drawer)
                add(Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH))
                add(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
                add(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE))
                add(Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID))
                add(Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING))
            }
            add(Hudhud.Ask.Status(Hudhud.StatusOf.BOOK))
            add(Hudhud.Ask.Clock)
        }
    }

    /**
     * Whether the talk carries on from [taken] (what was asked, a guess counted as what it was taken for), so "uska number?"
     * or "aur kal?" read against it: not a list offered ("whose?"), a change to his voice or the look, a name to keep, a span
     * he cannot give, nor a matter of faith or his own story ([reverent]: a detour, the shop's talk goes on from before it).
     */
    fun carriesOn(taken: Hudhud.Ask, reverent: Boolean): Boolean = HudhudDialogue.carries(taken, reverent)

    // ------------------------------------------------------------------------------------- the shared turn (RV1 6.1)

    /** The book's side of one turn ([HudhudTurn.plan]) from a platform's [c]: its words, the owner's name for himself, the role, the offer. */
    fun turnEnv(c: AnswerEnv): HudhudTurn.Env = object : HudhudTurn.Env {
        override fun text(key: String): String = c.getString(key)
        override fun callMe(): String? = c.callMe()
        override val reports: Boolean get() = AnswerGate.reports()
        override fun offer(ask: Hudhud.Ask, card: AnswerCard): Hudhud.Ask? = offerFor(c, ask, card.options, card)
        override fun extras(ask: Hudhud.Ask, frame: HudhudReply.Frame): HudhudReply.Extras? = extras(c, ask, frame)
    }

    /**
     * The chips under the answer [card] of [ask] in [frame], on both platforms: the frame's own first, then the card's choices and the
     * re-ranked rest ([chipsFor] with the app's context [ctx] and the talk [here]).
     */
    fun turnChips(
        c: AnswerEnv, ctx: HudhudContext?, heard: String, ask: Hudhud.Ask?, card: AnswerCard, frame: HudhudReply.Frame,
        names: List<Hudhud.Name>, products: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String,
        here: HudhudDialogue.State?
    ): List<Hudhud.Ask> = HudhudReply.chips(
        frame,
        chipsFor(c, heard, ask, card.options, card.tookAs != null || frame.otherWay, names, products, topics, language, ctx, here),
        card.options
    )

    /** The manual route's chips for a third miss (S7) and the empty box (S6): [contextChips], or the usual ones with no context. */
    fun manualChips(c: AnswerEnv, ctx: HudhudContext?): List<Hudhud.Ask> =
        if (ctx != null) contextChips(c, ctx) else usualChips(c).filter { allowed(c, it) }.take(MAX_CHOICES)

    // ------------------------------------------------------------------------------------- S18: the role rule, ranking, the situation

    /** At most this many chips of a choice or a suggestion (S4: never more than three). */
    const val MAX_CHOICES = 3

    /**
     * RV1 4.3 (19 Dec 2026): whether [a] may be offered to the one asking as a chip — [next]'s own rule (a figure behind REPORTS only
     * to those who may see the shop's figures, the owner's pages only to the owner), now applied to every list [chipsFor] returns, so a
     * suggestion or a guess's alternate can never offer a cashier a question he may not open.
     */
    internal fun allowed(c: AnswerEnv, a: Hudhud.Ask): Boolean =
        (AnswerGate.reports() || !needsReports(a)) && (AnswerGate.staff() || !needsOwner(a)) && !(c.viewer() && aboutStaff(a))

    /**
     * S18 layer 4 (RV1 6.3): [list] re-ranked by the app's context and cut to [max]. Score = its place in [list] (the reading's order,
     * first highest) + 1 when the bell has it now ([HudhudContext.alerts]) + 1 for the day's close between 19:00 and 23:59 (today's
     * summary, the drawer, the cashbook, today's money in and dealings) + 1 for the screen's own questions (Insights: the figures) - 2
     * for the reading just answered ([HudhudDialogue.State.last]: never offered again at once). A stable sort: equal scores keep their
     * order. Pure; reads no book (the alerts were read on open).
     */
    fun ranked(c: AnswerEnv, ctx: HudhudContext, state: HudhudDialogue.State?, list: List<Hudhud.Ask>, max: Int = MAX_CHOICES): List<Hudhud.Ask> {
        val n = list.size.coerceAtLeast(1)
        val evening = ctx.hour in 19..23
        return list.distinct().withIndex().sortedByDescending { (i, a) ->
            var s = (n - i).toDouble() / n
            if (a in ctx.alerts) s += 1.0
            if (evening && a in DAY_CLOSE) s += 1.0
            if (ctx.screen == HudhudContext.Screen.INSIGHTS && (a is Hudhud.Ask.Figure || a is Hudhud.Ask.Period || a is Hudhud.Ask.Trend)) s += 1.0
            if (state?.last != null && a == state.last) s -= 2.0
            s
        }.map { it.value }.take(max.coerceAtLeast(0))
    }

    /** The day's close, which an evening question leans to. */
    private val DAY_CLOSE: Set<Hudhud.Ask> = setOf(
        Hudhud.Ask.Today, Hudhud.Ask.Drawer, Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY),
        Hudhud.Ask.Collected(VoiceQuestion.Window.TODAY), Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY)
    )

    /**
     * The empty box and the manual route (S6 with S18's empty box, one feature; S7 step 3): three questions fitted to the screen and the
     * hour — the bell's own first, then the ones he always knows — each one he may open.
     */
    fun contextChips(c: AnswerEnv, ctx: HudhudContext): List<Hudhud.Ask> =
        ranked(c, ctx, null, (ctx.alerts + usualChips(c)).distinct().filter { allowed(c, it) })

    /**
     * S18 layer 3 (RV1 6.3): a worry said in place of a question, answered by the questions behind it — each kept only when the bell
     * shows its data is there ([HudhudContext.alerts]), so a suggestion is never an empty answer. "Paise nahi aa rahe" -> whom to chase
     * first and who usually pays now (a late payer on the bell); "maal kam hai" -> what to order and the low shelf (low stock on the
     * bell); "hisaab gadbad" -> the drawer and today's dealings (the drawer on the bell). Fired only for words not placed or a guess.
     */
    internal fun situation(heard: String, ctx: HudhudContext): List<Hudhud.Ask> {
        val text = VoiceQuestion.normalise(heard)
        if (text.isEmpty()) return emptyList()
        return WORRIES.filter { w -> VoiceQuestion.saysAny(text, w.words) && w.needs in ctx.alerts }.flatMap { it.asks }.distinct()
    }

    /** A worry: its words (nine languages where written; sd/ar/fa/bn/in not native-verified, D17), the alert it needs, its questions. */
    private class Worry(val words: List<String>, val needs: Hudhud.Ask, val asks: List<Hudhud.Ask>)

    private val WORRIES: List<Worry> by lazy { listOf(
        Worry(listOf("paise nahi aa rahe", "paisa nahi aa raha", "paise nahi mil rahe", "payment nahi aa rahi", "wasooli nahi ho rahi",
            "udhaar wapas nahi aa raha", "پیسے نہیں آ رہے", "پیسہ نہیں آ رہا", "وصولی نہیں ہو رہی", "पैसे नहीं आ रहे", "पैसा नहीं आ रहा",
            "money is not coming", "not getting paid", "payments are not coming", "پئسا نه پيا اچن", "টাকা আসছে না", "المال لا يأتي",
            "پول نمی‌آید", "پول نمی آید", "uang tidak masuk"),
            Hudhud.Ask.WhenPays(emptyList()),
            listOf(Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE), Hudhud.Ask.WhenPays(emptyList()))),
        Worry(listOf("maal kam hai", "maal khatam", "stock kam hai", "maal kam ho gaya", "مال کم ہے", "مال ختم", "माल कम है", "माल खत्म",
            "stock is low", "running out of stock", "مال گهٽ آهي", "মাল কম", "المخزون قليل", "موجودی کم است", "stok menipis"),
            Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK),
            listOf(Hudhud.Ask.Reorder(), Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK))),
        Worry(listOf("hisaab gadbad", "hisab gadbad", "hisaab ghalat lag raha", "hisaab nahi mil raha", "حساب گڑبڑ", "حساب نہیں مل رہا",
            "हिसाब गड़बड़", "हिसाब नहीं मिल रहा", "accounts do not match", "something is wrong with the accounts", "حساب گڙٻڙ",
            "হিসাব মিলছে না", "الحساب لا يتطابق", "حساب جور نیست", "hitungan tidak cocok"),
            Hudhud.Ask.Drawer,
            listOf(Hudhud.Ask.Drawer, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY)))
    ) }

    /**
     * What to ask next after [ask] (13 Nov 2026, the owner: "recommendation automatically pick kare"): the questions
     * that follow from this answer, each one tap — about the same customer or product, the same figure on another day,
     * or the page beside it. Figures behind REPORTS are offered only to those who may see them.
     */
    fun next(c: AnswerEnv, ask: Hudhud.Ask): List<Hudhud.Ask> {
        val reports = AnswerGate.reports()
        val radar = reports && c.radarOn()
        val today = VoiceQuestion.Window.TODAY
        fun person(id: Long, f: Hudhud.Facet) = Hudhud.Ask.Person(listOf(id), f)
        val out: List<Hudhud.Ask> = when (ask) {
            is Hudhud.Ask.Parties -> ask.ids.singleOrNull()?.let { id ->
                listOfNotNull(person(id, Hudhud.Facet.PHONE), person(id, Hudhud.Facet.LAST_PAYMENT),
                    if (radar) Hudhud.Ask.WhenPays(listOf(id)) else null, person(id, Hudhud.Facet.DETAILS))
            }.orEmpty()
            is Hudhud.Ask.Person -> ask.ids.singleOrNull()?.let { id ->
                listOf(Hudhud.Ask.Parties(listOf(id))) + listOf(
                    Hudhud.Facet.PHONE, Hudhud.Facet.LAST_PAYMENT, Hudhud.Facet.LIMIT, Hudhud.Facet.PROMISE, Hudhud.Facet.DETAILS
                ).filter { it != ask.facet }.map { person(id, it) }
            }.orEmpty()
            is Hudhud.Ask.WhenPays -> ask.ids.singleOrNull()?.let { id ->
                listOf(Hudhud.Ask.Parties(listOf(id)), person(id, Hudhud.Facet.LAST_PAYMENT), person(id, Hudhud.Facet.PROMISE))
            } ?: listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID))
            is Hudhud.Ask.Moved -> ask.ids.singleOrNull()?.let { id -> listOf(Hudhud.Ask.Parties(listOf(id)), person(id, Hudhud.Facet.LAST_PAYMENT)) }.orEmpty()
            // An account found by an existence question (track A): the card's own tap shows it; then his number and last payment.
            is Hudhud.Ask.Exists -> ask.ids.singleOrNull()?.let { id -> listOf(person(id, Hudhud.Facet.PHONE), person(id, Hudhud.Facet.LAST_PAYMENT)) }.orEmpty()
            is Hudhud.Ask.Goods -> ask.ids.singleOrNull()?.let { id ->
                listOf(Hudhud.GoodsFacet.PRICE, Hudhud.GoodsFacet.STOCK, Hudhud.GoodsFacet.COVER, Hudhud.GoodsFacet.SUPPLIERS, Hudhud.GoodsFacet.BUYERS, Hudhud.GoodsFacet.LAST_IN)
                    .filter { it != ask.facet }.map { Hudhud.Ask.Goods(listOf(id), it) }
            }.orEmpty()
            is Hudhud.Ask.Figure -> when (ask.kind) {
                VoiceQuestion.Kind.SALES_TODAY -> listOf(Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.YESTERDAY),
                    Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH), Hudhud.Ask.Collected(today), Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH))
                VoiceQuestion.Kind.SALES_MONTH -> listOf(Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.LAST_MONTH),
                    Hudhud.Ask.TopGoods(VoiceQuestion.Window.THIS_MONTH), Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH),
                    Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
                VoiceQuestion.Kind.PROFIT_MONTH -> listOf(Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH),
                    Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH))
                VoiceQuestion.Kind.TO_GET -> listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), Hudhud.Ask.WhenPays(emptyList()),
                    Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID))
                VoiceQuestion.Kind.TO_GIVE -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.BILLS), Hudhud.Ask.Deliveries())
                VoiceQuestion.Kind.WHO_OWES_MOST -> listOf(Hudhud.Ask.WhenPays(emptyList()), Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID),
                    Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
                VoiceQuestion.Kind.NOT_PAID -> listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), Hudhud.Ask.WhenPays(emptyList()))
                VoiceQuestion.Kind.WHO_OWES_LEAST -> listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
                VoiceQuestion.Kind.EXPIRING -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), Hudhud.Ask.Deliveries())
            }
            is Hudhud.Ask.Period -> if (ask.measure == Hudhud.Measure.SALES) {
                listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH))
            } else {
                listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH))
            }
            is Hudhud.Ask.Count -> when (ask.thing) {
                Hudhud.Thing.INVOICES -> listOf(Hudhud.Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.YESTERDAY),
                    Hudhud.Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.THIS_MONTH), Hudhud.Ask.Activity(today))
                Hudhud.Thing.BILLS -> listOf(Hudhud.Ask.Deliveries(), Hudhud.Ask.Status(Hudhud.StatusOf.BILLS))
                Hudhud.Thing.APP_OPENS -> listOf(Hudhud.Ask.Count(Hudhud.Thing.CALCULATIONS, today), Hudhud.Ask.Activity(today))
                Hudhud.Thing.CALCULATIONS -> listOf(Hudhud.Ask.Count(Hudhud.Thing.APP_OPENS, today), Hudhud.Ask.Activity(today))
                Hudhud.Thing.CUSTOMERS -> listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST),
                    Hudhud.Ask.Count(Hudhud.Thing.SUPPLIERS))
                Hudhud.Thing.SUPPLIERS -> listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE), Hudhud.Ask.Status(Hudhud.StatusOf.BILLS),
                    Hudhud.Ask.Count(Hudhud.Thing.CUSTOMERS))
                Hudhud.Thing.PRODUCTS -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING))
                Hudhud.Thing.STAFF -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.STAFF))
                Hudhud.Thing.ENTRIES -> listOf(Hudhud.Ask.Activity(today), Hudhud.Ask.Collected(today))
                Hudhud.Thing.TICKETS -> listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Hudhud.Ask.Collected(today))
            }
            is Hudhud.Ask.Status -> when (ask.of) {
                Hudhud.StatusOf.CHEQUES -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.PLANS), Hudhud.Ask.Collected(today))
                Hudhud.StatusOf.PLANS -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES), Hudhud.Ask.WhenPays(emptyList()))
                Hudhud.StatusOf.BILLS -> listOf(Hudhud.Ask.Deliveries(), Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE))
                // Track E: the low shelf leads to what to order (the Orders screen's own lines; REPORTS, left out below for the rest).
                Hudhud.StatusOf.LOW_STOCK -> listOf(Hudhud.Ask.Reorder(), Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING), Hudhud.Ask.Deliveries())
                Hudhud.StatusOf.BOOK -> listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), Hudhud.Ask.Activity(today), Hudhud.Ask.BackupStatus)
                Hudhud.StatusOf.STAFF -> listOf(Hudhud.Ask.Count(Hudhud.Thing.STAFF), Hudhud.Ask.Activity(today))
                Hudhud.StatusOf.INVOICES -> listOf(Hudhud.Ask.Count(Hudhud.Thing.INVOICES), Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
            }
            is Hudhud.Ask.Deliveries -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.BILLS), Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK))
            // Track E (19 Dec 2026): whom to remind leads to who usually pays now and the chase; the order list to its draft and the shelf.
            // The chase card answers both (RV1 4.4): the chase's own next steps, never the same list again.
            Hudhud.Ask.Remind -> return next(c, Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE))
            is Hudhud.Ask.Reorder -> if (ask.draft) listOf(Hudhud.Ask.Reorder(), Hudhud.Ask.Paper(Hudhud.PaperOf.ORDER))
                else listOf(Hudhud.Ask.Reorder(draft = true), Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK))
            // The advisor's three lead to each other and to the figure behind them (the filter below leaves the REPORTS ones to REPORTS).
            is Hudhud.Ask.Trend -> listOf(Hudhud.Ask.Why(Hudhud.WhyOf.SALES, ask.window), Hudhud.Ask.TopGoods(ask.window),
                Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE))
            is Hudhud.Ask.Advise -> when (ask.of) {
                Hudhud.AdviseOf.CHASE ->
                    listOf(Hudhud.Ask.WhenPays(emptyList()), Hudhud.Ask.Advise(Hudhud.AdviseOf.NEXT_30), Hudhud.Ask.Trend(VoiceQuestion.Window.THIS_MONTH))
                Hudhud.AdviseOf.NEXT_30 ->
                    listOf(Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE), Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES), Hudhud.Ask.Trend(VoiceQuestion.Window.THIS_MONTH))
                // A customer's three facts lead to his own reading and the chase; the share and the joke to whom to chase first.
                Hudhud.AdviseOf.MORE_CREDIT -> listOfNotNull(ask.ids.singleOrNull()?.let { Hudhud.Ask.WhenPays(listOf(it)) },
                    Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE))
                Hudhud.AdviseOf.LAPSED -> listOf(Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.BIGGEST_BUYER)), Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE))
                Hudhud.AdviseOf.CONCENTRATION, Hudhud.AdviseOf.MAGIC ->
                    listOf(Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE), Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
            }
            is Hudhud.Ask.Activity -> listOf(Hudhud.Ask.Collected(today), Hudhud.Ask.Deliveries(today), Hudhud.Ask.Count(Hudhud.Thing.INVOICES, today))
            is Hudhud.Ask.Collected -> listOf(Hudhud.Ask.Activity(today), Hudhud.Ask.Drawer, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
            Hudhud.Ask.Clock -> listOf(Hudhud.Ask.Today, Hudhud.Ask.Activity(today))
            is Hudhud.Ask.Chat -> if (ask.talk == Hudhud.Talk.WHO_ARE_YOU) {
                listOf(Hudhud.Ask.Abilities, Hudhud.Ask.About(Hudhud.AboutTopic.MAKER), Hudhud.Ask.About(Hudhud.AboutTopic.HUDHUD_ADDED),
                    Hudhud.Ask.About(Hudhud.AboutTopic.PRIVACY))
            } else if (ask.talk == Hudhud.Talk.MORNING) {
                listOf(Hudhud.Ask.Today, Hudhud.Ask.Abilities)
            } else {
                listOf(Hudhud.Ask.Abilities, Hudhud.Ask.Today)
            }
            is Hudhud.Ask.About -> when (ask.topic) {
                // Faith and the hoopoe's story lead nowhere (14 Nov 2026, the owner: "personal cheezein personal hi rahein"):
                // they are the Personal tab's, and the tab's own chips are what the sheet shows while one of them is up. They
                // never bring the shop's figures into it, and no main chip leads to them.
                Hudhud.AboutTopic.TAWHEED, Hudhud.AboutTopic.HAMD, Hudhud.AboutTopic.RISALAT, Hudhud.AboutTopic.HOOPOE_STORY,
                Hudhud.AboutTopic.PROPHET_ASKED -> emptyList()
                // Who Prophet Sulaiman (peace be upon him) was (BC-1281, D15-21): the hoopoe's own story card, already shipped (BC-1202).
                Hudhud.AboutTopic.PROPHET_SULAIMAN -> listOf(Hudhud.Ask.About(Hudhud.AboutTopic.HOOPOE_STORY))
                // The app's own dates lead to each other (the card asked for is taken out by the filter below).
                Hudhud.AboutTopic.APP_STARTED, Hudhud.AboutTopic.APP_PUBLISHED, Hudhud.AboutTopic.HUDHUD_ADDED, Hudhud.AboutTopic.APP_JOURNEY ->
                    listOf(Hudhud.Ask.About(Hudhud.AboutTopic.APP_JOURNEY), Hudhud.Ask.About(Hudhud.AboutTopic.APP_PUBLISHED),
                        Hudhud.Ask.About(Hudhud.AboutTopic.HUDHUD_ADDED), Hudhud.Ask.Abilities)
                else -> listOf(Hudhud.Ask.Abilities, Hudhud.Ask.Chat(Hudhud.Talk.WHO_ARE_YOU), Hudhud.Ask.About(Hudhud.AboutTopic.PRIVACY))
            }
            is Hudhud.Ask.Shop -> listOf(Hudhud.Ask.Shop(Hudhud.ShopFacet.ALL), Hudhud.Ask.Status(Hudhud.StatusOf.BOOK))
            Hudhud.Ask.Today -> listOf(Hudhud.Ask.Activity(today), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Hudhud.Ask.Collected(today))
            Hudhud.Ask.BackupStatus -> listOf(Hudhud.Ask.Status(Hudhud.StatusOf.BOOK))
            Hudhud.Ask.Drawer -> listOf(Hudhud.Ask.Collected(today), Hudhud.Ask.Activity(today))
            Hudhud.Ask.Abilities -> listOf(Hudhud.Ask.Today, Hudhud.Ask.Clock, Hudhud.Ask.Status(Hudhud.StatusOf.BOOK))
            is Hudhud.Ask.Cashbook -> listOf(Hudhud.Ask.Drawer, Hudhud.Ask.Collected(today), Hudhud.Ask.Activity(today))
            is Hudhud.Ask.Returns -> listOf(Hudhud.Ask.Count(Hudhud.Thing.TICKETS, today), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
            is Hudhud.Ask.NeedName -> listOf(Hudhud.Ask.Count(Hudhud.Thing.CUSTOMERS), Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST))
            is Hudhud.Ask.Act -> listOf(Hudhud.Ask.Abilities, Hudhud.Ask.Today)
            is Hudhud.Ask.Guessed -> return next(c, ask.ask)
            is Hudhud.Ask.Now -> return next(c, ask.ask)
            is Hudhud.Ask.Look -> lookChips(c, ask.request.setting)
            is Hudhud.Ask.LookDone -> lookChips(c, ask.made.setting)
            is Hudhud.Ask.Knowledge -> AnswerKnowledge.next(ask)
            else -> emptyList()
        }
        val owner = AnswerGate.staff()
        return out.filter { a -> a != ask && (reports || !needsReports(a)) && (owner || !needsOwner(a)) && !(c.viewer() && aboutStaff(a)) }.distinct().take(MAX_NEXT)
    }

    /**
     * A question whose answer only the owner may see: who works here and what each is owed (Staff is the owner's screen), and the backup's
     * state (D18: the Backup screen is the owner's).
     */
    private fun needsOwner(a: Hudhud.Ask): Boolean = when (a) {
        Hudhud.Ask.BackupStatus -> true
        is Hudhud.Ask.Guessed -> needsOwner(a.ask)
        is Hudhud.Ask.Now -> needsOwner(a.ask)
        is Hudhud.Ask.DidYouMean -> a.options.any { needsOwner(it) }
        is Hudhud.Ask.Status -> a.of == Hudhud.StatusOf.STAFF
        is Hudhud.Ask.Count -> a.thing == Hudhud.Thing.STAFF
        is Hudhud.Ask.Record -> a.facet in STAFF_FACETS
        is Hudhud.Ask.Meant -> MeantAnswer.needsOwner(a)
        else -> false
    }

    /** The staff's pay and days, which a helper's read-only copy is not told either (BC-1610): not offered there as a chip. */
    private fun aboutStaff(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Guessed -> aboutStaff(a.ask)
        is Hudhud.Ask.Now -> aboutStaff(a.ask)
        is Hudhud.Ask.DidYouMean -> a.options.any { aboutStaff(it) }
        is Hudhud.Ask.Status -> a.of == Hudhud.StatusOf.STAFF
        is Hudhud.Ask.Record -> a.facet in STAFF_FACETS
        is Hudhud.Ask.Meant -> a.meaning.about == "staff" || a.meaning.card == "r_commission"
        else -> false
    }

    /** The records that are the staff's own: pay, what was paid, who was away, who they are (Staff is the owner's screen). */
    private val STAFF_FACETS = setOf(Hudhud.RecordFacet.STAFF_PAY, Hudhud.RecordFacet.STAFF_PAID, Hudhud.RecordFacet.ATTENDANCE, Hudhud.RecordFacet.STAFF_PERSON)

    /** A question whose answer is a figure only the owner or a manager may see. */
    private fun needsReports(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Figure, is Hudhud.Ask.Period, is Hudhud.Ask.Collected, is Hudhud.Ask.Activity, Hudhud.Ask.Drawer,
        is Hudhud.Ask.WhenPays, is Hudhud.Ask.Cashbook, is Hudhud.Ask.TopGoods, Hudhud.Ask.Qarz, is Hudhud.Ask.Counter -> true
        is Hudhud.Ask.Status -> a.of == Hudhud.StatusOf.STAFF
        is Hudhud.Ask.Record -> a.facet in STAFF_FACETS
        is Hudhud.Ask.Goods -> a.facet == Hudhud.GoodsFacet.COST || a.facet == Hudhud.GoodsFacet.SUPPLIERS || a.facet == Hudhud.GoodsFacet.SOLD || a.facet == Hudhud.GoodsFacet.COVER
        is Hudhud.Ask.Now -> needsReports(a.ask)
        is Hudhud.Ask.Guessed -> needsReports(a.ask)
        // A choice of meanings is the asker's only when every meaning in it is (S15's "Ye nahi?" holds the other readings).
        is Hudhud.Ask.DidYouMean -> a.options.any { needsReports(it) }
        is Hudhud.Ask.OnDays -> a.of != Hudhud.DatedOf.PAID && a.of != Hudhud.DatedOf.TOOK
        is Hudhud.Ask.Compare, is Hudhud.Ask.Why, is Hudhud.Ask.Trend, is Hudhud.Ask.Advise, is Hudhud.Ask.Rank -> true
        // Track E: who owes and is due (Follow-up), quantities from the sales and the supplier's name (Orders).
        Hudhud.Ask.Remind, is Hudhud.Ask.Reorder -> true
        is Hudhud.Ask.Meant -> MeantAnswer.needsReports(a)
        // Wave 2 (D46): a cheque's amount and date, a customer's limit and pace, suppliers' rates are shop figures.
        is Hudhud.Ask.Cheque, is Hudhud.Ask.Limit, is Hudhud.Ask.Cheapest -> true
        // The customers' counts are the shop's (D46); the goods' counts are the Products page's, open to all.
        is Hudhud.Ask.Tally -> a.q.of == VoiceQuestion.TallyOf.CUSTOMERS_TO_GET || a.q.of == VoiceQuestion.TallyOf.CUSTOMERS_ZERO
        is Hudhud.Ask.Both -> needsReports(a.first) || needsReports(a.second)
        else -> false
    }

    /**
     * The day's own questions, first among his chips when the sheet opens (13 Nov 2026): what the bell has now — a
     * cheque or a plan due, a bill, low stock, the drawer, the backup, a late payer — asked in one tap.
     */
    suspend fun suggested(c: AnswerEnv, dao: KhataDao): List<Hudhud.Ask> {
        val reports = AnswerGate.reports()
        // The chips only: with no bell read there are no day's chips, and nothing is said of the day (stage 7, F2: best effort, named).
        val alerts = HudhudReadFailure.bestEffort(emptyList()) { c.alerts(dao) }
        return alerts.mapNotNull { a ->
            when (a.kind) {
                AnswerAlert.Kind.CHEQUE -> Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES)
                AnswerAlert.Kind.PLAN -> Hudhud.Ask.Status(Hudhud.StatusOf.PLANS)
                AnswerAlert.Kind.BILL -> Hudhud.Ask.Status(Hudhud.StatusOf.BILLS)
                AnswerAlert.Kind.STOCK -> Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK)
                AnswerAlert.Kind.EXPIRING -> if (reports) Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING) else null
                AnswerAlert.Kind.DRAWER -> if (reports) Hudhud.Ask.Drawer else null
                AnswerAlert.Kind.BACKUP, AnswerAlert.Kind.BACKUP_FAILED, AnswerAlert.Kind.BACKUP_OTHER_PHONE -> if (AnswerGate.backup()) Hudhud.Ask.BackupStatus else null
                AnswerAlert.Kind.LATE -> if (reports && c.radarOn()) Hudhud.Ask.WhenPays(emptyList()) else null
                else -> null
            }
        }.distinct().take(MAX_NEXT - 1)
    }

    // ------------------------------------------------------------------------------------------ the voice

    /** What [speech] said of a card: its words, and whether amounts were left out for the hidden balance. */
    class Speech(val text: String, val leftOutMoney: Boolean)

    /**
     * What he says for [a], with [w] a context in the voice's language (13 Nov 2026, the owner: "jo cheez confirm hai
     * usko complete bolna chahiye… jo doubtful hai us par chup rahe"): its own words when it has them
     * ([AnswerCard.spoken]); else the whole card — the heading with its figure, every line, every row (the name, its
     * figure, what it is) — less what is never said aloud: the [AnswerCard.secrets] (said to be on the screen), and every
     * amount while Home's balance is hidden ([hideMoney]: a customer may be standing at the counter). Null for a quiet
     * answer (a guess, a choice) and when nothing but a heading would be left.
     */
    fun speech(w: AnswerEnv, a: AnswerCard, hideMoney: Boolean): Speech? = speechOf(
        w, a.quiet, a.spoken?.let { own -> { own(w) } }, a.label, a.figure, a.money, a.lines,
        a.rows.map { SpokenRow(it.name, it.figure, it.sub) }, a.secrets, hideMoney
    )

    /** A row as [speechOf] reads it: the name, its figure and what it is. */
    class SpokenRow(val name: String, val figure: String, val sub: String?)

    /**
     * [speech] over a card's parts, so a platform that keeps its own card (the phone's sheet makes a few cards of its own)
     * says it by the one rule: [spoken] is the card's own words already made in the voice's language.
     */
    fun speechOf(
        w: AnswerEnv, quiet: Boolean, spoken: (() -> String)?, label: String?, figure: String?, money: Boolean,
        lines: List<String>, rows: List<SpokenRow>, secrets: List<String>, hideMoney: Boolean
    ): Speech? {
        if (quiet) return null
        spoken?.let { own ->
            val text = HudhudReadFailure.bestEffort<String?>(null) { own() }?.takeIf { it.isNotBlank() } ?: return null
            return Speech(sayable(w, text), false)
        }
        val onScreen = w.getString(W.hudhud_on_screen).trimEnd('.', '\u06D4', '\u0964', '!')
        var leftOut = false
        // Every part said aloud passes the secret filter, a row's NAME too (25 Nov 2026, BC-283: a batch number named its
        // row and was said aloud while the card listed it as a secret).
        fun masked(text: String): String {
            var t = HudhudSpeech.clean(text)
            for (secret in secrets) {
                val v = HudhudSpeech.clean(secret)
                // A secret only where it stands whole: batch "12" is no part of "120 bags" (R8b-25).
                if (v.isNotEmpty()) t = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(v) + "(?![\\p{L}\\p{N}])").replace(t) { onScreen }
            }
            return t
        }
        fun said(text: String?): String? {
            if (text.isNullOrBlank()) return null
            val t = masked(text)
            if (hideMoney && hasMoney(t)) {
                leftOut = true
                return null
            }
            return t.takeIf { it.isNotBlank() }
        }
        val parts = ArrayList<String>()
        val saidLabel = said(label)
        val saidFigure = if (money && hideMoney && figure != null) { leftOut = true; null } else said(figure)
        when {
            saidLabel != null && saidFigure != null -> parts += "$saidLabel: $saidFigure"
            saidLabel != null -> parts += saidLabel
            saidFigure != null -> parts += saidFigure
        }
        lines.forEach { line -> said(line)?.let { parts += it } }
        for (r in rows) {
            val bits = listOfNotNull(masked(r.name).takeIf { it.isNotBlank() }, said(r.figure), said(r.sub))
            if (bits.isNotEmpty()) parts += bits.joinToString(", ")
        }
        // Only the heading is left (its figure and lines were amounts): nothing worth saying.
        if (parts.isEmpty() || (leftOut && parts.size == 1 && saidLabel != null && saidFigure == null)) return null
        val stop = sentenceEnd(w)
        return Speech(sayable(w, parts.joinToString(" ") { endWith(it, stop) }), leftOut)
    }

    /**
     * S11.3 (19 Dec 2026): the signs a voice cannot say, said in words of the voice's language — an arrow of a menu path ("More →
     * Backup") as ", then", a multiplication sign as "times", a division sign as "divided by" — and a bullet or a marker sign dropped.
     * Only the SPEECH changes; the screen keeps its signs.
     */
    internal fun sayable(w: AnswerEnv, text: String): String {
        if (text.none { it in UNSAID }) return text
        var t = ARROW.replace(text) { ", " + w.getString(W.hudhud_say_then) + " " }
        t = TIMES_SIGN.replace(t) { " " + w.getString(W.hudhud_say_times) + " " }
        t = DIVIDE_SIGN.replace(t) { " " + w.getString(W.hudhud_say_divided) + " " }
        t = BULLET.replace(t) { it.groupValues[1] }
        return MARKS.replace(t, "")
    }

    private const val UNSAID = "\u2192\u2190\u00D7\u00F7\u2022\u2191\u2193\u25B8\u25B2\u25BC\u2605\u2606"
    private val ARROW = Regex("\\s*[\u2192\u2190]\\s*")
    private val TIMES_SIGN = Regex("\\s*\u00D7\\s*")
    private val DIVIDE_SIGN = Regex("\\s*\u00F7\\s*")
    private val BULLET = Regex("(^|\\s)\u2022\\s*")
    private val MARKS = Regex("[\u2191\u2193\u25B8\u25B2\u25BC\u2605\u2606]")

    /** An amount written as the screens write money: the book's sign with a figure. */
    private fun hasMoney(text: String): Boolean {
        val sign = Currency.symbol.trim()
        return sign.isNotEmpty() && text.contains(sign) && text.any { it.isDigit() }
    }

    /**
     * The full stop of the voice's language: Urdu's, Hindi's and Bengali's own; the others' the Latin one — and Urdu
     * written in Latin letters (Roman Urdu) the Latin one too.
     */
    private fun sentenceEnd(w: AnswerEnv): String {
        val locale = w.locale
        if (locale.script == "Latn") return "."
        return when (locale.language) {
            "ur" -> "\u06D4"
            "hi", "bn" -> "\u0964"
            else -> "."
        }
    }

    private fun endWith(part: String, stop: String): String {
        val t = part.trim().trimEnd(',', ';', ':')
        return if (t.isEmpty() || t.last() in ENDS) t else t + stop
    }

    private val ENDS = setOf('.', '!', '?', '\u061F', '\u06D4', '\u0964', '\u2026')

    // ------------------------------------------------------------------------------------------ the words

    /** A figure as every screen writes it: the minus outside the left-to-right seal, as Insights writes it. */
    fun money(v: Double): String = (if (v < 0) "\u2212" else "") + Format.moneyLtr(v)

    /** A feature sheet's page key begins so; a question-and-answer page's with "faq_". */
    private const val FEATURE = "intro_"
    private const val TOP = 5
    /** Next-step chips under an answer. */
    private const val MAX_NEXT = 4
    /** Customers offered for an entry whose name was not made out: voice entry's picker, cut to a card's length. */
    private const val PICK = 6
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val OLD_BACKUP_DAYS = 7
    /** How much of a help page is said aloud before "the rest is on the screen". */
    private const val SAY_HELP = 320
}
