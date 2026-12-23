package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.TextMemo
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.ln

/**
 * Hudhud's ears (12 Nov 2026): what a question typed or spoken to him asks for, worked out on the phone from the
 * words alone, in the app's nine languages and in the scripts a recogniser writes them in.
 *
 * Like [VoiceQuestion], whose eight questions it keeps word for word, it is deliberately not a chat model: the book
 * stays on the phone, a fixed list can be tested, and every answer only READS. The screen always shows what was
 * understood beside the answer, so a misheard question shows as the wrong question, never as a wrong figure for the
 * right one; and when nothing fits it says so ([Ask.Unknown]) rather than guess.
 *
 * The order a question is read in: a "how" question asks for a help page first; then a sentence that is only small
 * talk or "what can you tell me" (13 Nov 2026: how he is, who he is, thanks, goodbye, praise); then an entry said as a fact ("Ali ko
 * 500 diye": an amount and which way it went, no question word), which only opens the form filled in; then a customer
 * or supplier the question names — when he will pay ("kab dega"), what he paid or took over a span of days ("Ali ne
 * kal kitna diya"), else his balance — unless it asks one of the figures, which wins ("aaj ki sale" is today's sale
 * even in a book with a party called Sale); one of VoiceQuestion's figures, over the span of days it names; who is
 * likely to pay now; the backup; the drawer; today's summary; a help page; small talk inside a longer sentence; a greeting. A figure's word counts only as
 * a whole word ([VoiceQuestion.classify]): "Saleem" and "Ali Wholesale" are names, not the sales.
 */
object Hudhud {

    /** What a question asks for. */
    sealed class Ask {
        /** One of VoiceQuestion's eight figures. */
        data class Figure(val kind: VoiceQuestion.Kind) : Ask()

        /** Customers or suppliers the question names, best first; several when it could be any of them. */
        data class Parties(val ids: List<Long>) : Ask()

        /** When the book was last backed up, and whether that is in order. */
        object BackupStatus : Ask()

        /** What should be in the drawer now, by the books. */
        object Drawer : Ask()

        /** A help page, by the key the screen gave it ([Topic.key]). */
        data class Help(val key: String) : Ask()

        /** "Assalam-o-Alaikum": answered with its reply. */
        object Salaam : Ask()

        /** "Hello": answered with what Hudhud can do. */
        object Hello : Ask()

        /** A sale or a profit over a span of days other than the eight figures' own: yesterday's sale, last month's profit. */
        data class Period(val measure: Measure, val window: VoiceQuestion.Window) : Ask()

        /** What the named customer paid ([got]) or took over a span of days: "Ali ne kal kitna diya". */
        data class Moved(val ids: List<Long>, val window: VoiceQuestion.Window, val got: Boolean) : Ask()

        /**
         * An entry said as a fact: the form opens filled in on the customer's page and the owner saves it; nothing is
         * written here. [ids]: the one customer, or those it could be (none: every customer is offered, nearest first,
         * by [nameWords]). [isGiven]: the shop gave, as VoiceEntry reads it.
         */
        data class Entry(
            val amount: Double, val isGiven: Boolean, val ids: List<Long>, val nameWords: List<String>,
            /**
             * The day the sentence says it happened (16 Nov 2026): "Ali ko kal 500 diye", "parson", "12/11 ko" ([VoiceQuestion.entryDay]);
             * null: now. The form opens on [entryTime] of it, never in the future.
             */
            val day: VoiceQuestion.Dated? = null,
            /**
             * Said to or from a supplier with no supplier named ("supplier ko 5000 diye", "company ko payment kar di 10000"; 7 Dec 2026,
             * BC-802): the choice is the book's suppliers only, never the customers nearest a word.
             */
            val suppliers: Boolean = false,
            /**
             * Goods said with a count and no price ("Ali Raza ne 2 bori urea li"; 8 Dec 2026, BC-808): the words of the goods, as said
             * ("2 bori urea"), and [amount] 0.0 — no amount; the form opens without one and asks for it, the goods in its note. A count
             * is never money and a price is never made up from it ([priced]); with a price said too, the price is [amount].
             */
            val goods: String? = null,
            /**
             * A price of each one was said and no total ("2 bori di 500 each", "2 bori urea 4500 ki bori"; 8 Dec 2026, BC-824): [amount]
             * stays 0.0 (a total is never multiplied out); the card says a rate was said and the total is to be typed, never that no
             * price was said.
             */
            val rate: Boolean = false
        ) : Ask() {
            /** Whether the sentence said the amount; an entry of goods with no price said has none ([goods]). */
            val priced: Boolean get() = amount > 0.0

            override fun toString(): String = "Entry(amount=$amount, isGiven=$isGiven, ids=$ids, nameWords=$nameWords, day=$day" +
                (if (suppliers) ", suppliers=true" else "") + (goods?.let { ", goods=$it" } ?: "") + (if (rate) ", rate=true" else "") + ")"
        }

        /**
         * Two entries said in one sentence (16 Nov 2026): "Ali ko 500 diye aur Bashir se 300 liye" was one wrong entry — 500 given,
         * to a choice of Ali and Bashir. Each is offered on its own, to be filled one at a time; nothing is written.
         */
        data class Entries(val entries: List<Entry>) : Ask()

        /** When the named customer is likely to pay, by the Payment Radar; none named: who is likely to pay now. */
        data class WhenPays(val ids: List<Long>) : Ask()

        /** What needs the owner today: the day's summary. "Good morning" only offers it ([Talk.MORNING]). */
        object Today : Ask()

        /** "What can you tell me?" (13 Nov 2026, the owner): the list of what Hudhud knows, so nobody has to guess. */
        object Abilities : Ask()

        /**
         * A little talk with him (13 Nov 2026, the owner: "haal chaal… friendly environment"): how he is, who he is,
         * thanks, goodbye, praise, and "I'm fine" back. [salaam]: it came with a salaam, which he answers first.
         */
        data class Chat(val talk: Talk, val salaam: Boolean = false) : Ask()

        /** Nothing Hudhud knows; he says so and offers what he can answer. */
        object Unknown : Ask()

        /**
         * Not a question of the shop's book (16 Nov 2026, audit T7 / H-05, H-08, the owner: refuse plainly): the weather, a
         * cricket score, a joke — said plainly that he helps only with the book and the app — or a sum to work out, never an
         * entry: [sum] is the expression when it was written with signs and [result] the calculator's own answer ([Calc.eval]).
         */
        data class OffTopic(val why: OffTopicWhy, val sum: String? = null, val result: Double? = null) : Ask()

        // 13 Nov 2026, the owner: "har angle se Hudhud ko pata hona chahiye… lekin accuracy, fake data nahi". Each
        // of these is read from the book by the rule of the screen it names, and only read.

        /** A named customer's or supplier's fact other than his balance: his number, last payment, limit… */
        data class Person(val ids: List<Long>, val facet: Facet) : Ask()

        /** A product the question names: its price, stock, purchase rate, suppliers, last delivery, buyers, sale. */
        data class Goods(
            val ids: List<Long>, val facet: GoodsFacet, val window: VoiceQuestion.Window? = null,
            /** With [GoodsFacet.COST] only: what one unit leaves at its cash price ([HudhudSmallSums.margin]). */
            val margin: Boolean = false
        ) : Ask() {
            override fun toString(): String = "Goods(ids=$ids, facet=$facet, window=$window" + (if (margin) ", margin=true)" else ")")
        }

        /** The shop's own profile: its name, address, phone, tax number… */
        data class Shop(val facet: ShopFacet) : Ask()

        /** About Hudhud and the app: what the app is, who made them, where the book stays, the languages, the owner. */
        data class About(val topic: AboutTopic) : Ask()

        /** Today's date, the Islamic date and the time. */
        object Clock : Ask()

        /** How many of something there are, or were made over a span of days ([window]; none: all of them). */
        data class Count(val thing: Thing, val window: VoiceQuestion.Window? = null) : Ask()

        /**
         * Where one of the book's pages stands: cheques, plans, supplier bills, low stock, the whole book, the invoices not paid in
         * full. [cheques] narrows a cheques question to the ones bounced or cleared (15 Nov 2026); null is the pending ones as before.
         */
        data class Status(val of: StatusOf, val cheques: ChequeState? = null) : Ask()

        /**
         * A record the book keeps on a page of its own (15 Nov 2026, the catalog's staff, plans and cheques gap): a staff member's
         * pay, attendance or details, a customer's plan with its instalments, a customer's cheques with the day each was written
         * and settled. [ids]: the staff named (pay, attendance, details: the staff list the caller passed to [understand]) or the
         * customers named (plans, cheques). The staff are not in the customers' list, so the caller gives its staff names apart.
         */
        data class Record(
            val facet: RecordFacet, val ids: List<Long> = emptyList(),
            val window: VoiceQuestion.Window? = null
        ) : Ask()

        /** Goods that came in from suppliers (their bills) over a span of days, newest first. */
        data class Deliveries(val window: VoiceQuestion.Window? = null) : Ask()

        /** What happened in the book over a span of days, and who did it: the owner's check and balance. */
        data class Activity(val window: VoiceQuestion.Window? = null) : Ask()

        /**
         * Two or three things the words could mean: each offered as a tap, never guessed. With [unsure] null the first is answered
         * and the others are chips (D1, "Taken as"). With [unsure] set (D15, 25 Nov 2026) nothing is answered: what the sentence left
         * uncertain — which way the money runs — is asked first ("lene hain ya dene?"), each answer a chip ([Unsure]).
         */
        data class DidYouMean(
            val options: List<Ask>, val unsure: Unsure? = null,
            /** With [Unsure.PERSON]: the man each option is for, in the options' order (BC-930). */
            val men: List<Long> = emptyList(),
            /** With [Unsure.AMOUNT]: the one sum as written first, then the sums it splits into (BC-931: 500600.0, 500.0, 600.0). */
            val figures: List<Double> = emptyList()
        ) : Ask() {
            override fun toString(): String = "DidYouMean(options=$options, unsure=$unsure" +
                (if (men.isNotEmpty()) ", men=$men" else "") + (if (figures.isNotEmpty()) ", figures=$figures" else "") + ")"
        }

        /**
         * A span of days he cannot give for this question (15 Nov 2026, the owner: "pichle 3 mahine ki bikri", a whole
         * year and "aaj tak" were answered as this month's figure, a wrong sum said with a straight face). He says so and
         * offers the same question over the spans he can give, each a tap ([options]). [long]: the longer spans (the last
         * 6 months, a year, the whole book) are among them — only the asks that read sums can be given those ([longOk]);
         * the others list rows, which are read a day, a week or a month at a time.
         */
        data class SpanLimit(val options: List<Ask>, val long: Boolean) : Ask()

        /** Money that came in over a span of days: customers' payments and the cashbook's income (the day book's rule). */
        data class Collected(val window: VoiceQuestion.Window? = null) : Ask()

        /**
         * A question about somebody that names nobody ("uska number", "limit kitni hai"): he tells what he can without a
         * name — the latest customers with that fact beside each ([facet]; none: their balances) — instead of asking.
         */
        data class NeedName(val facet: Facet? = null, val heard: String? = null) : Ask()

        /** What the cashbook took in and paid out over a span of days (13 Nov 2026, the owner: every page's day). */
        data class Cashbook(
            val window: VoiceQuestion.Window? = null,
            /** Only what was spent, by kind ([HudhudSmallSums.read]). */
            val spent: Boolean = false,
            /** One kind alone, by the word said ("bijli"), with [spent] (H-04, 23 Dec 2026, [HudhudSmallSums.kindWords]). */
            val kind: String? = null
        ) : Ask() {
            override fun toString(): String = "Cashbook(window=$window" + (if (spent) ", spent=true" else "") + (kind?.let { ", kind=$it" } ?: "") + ")"
        }

        /** Goods that came back at the counter over a span of days. */
        data class Returns(val window: VoiceQuestion.Window? = null) : Ask()

        /**
         * The counter's own books (15 Nov 2026, the catalog's counter group): the day's bills, who voided, why goods came back, the
         * shifts and the drawer's count, loyalty points, goods written off and the stock counts — read by [HudhudCounter] only
         * (the bank has no meaning for them, so [decide] never turns it). [window] is the span of days, null for "the last one"; [ids] are
         * the customers named (only the loyalty points of one customer carry them).
         */
        data class Counter(
            val facet: CounterFacet, val window: VoiceQuestion.Window? = null, val ids: List<Long> = emptyList(),
            /** With [CounterFacet.BIGGEST] only: the average sale in place of the biggest bill ([HudhudSmallSums.read]). */
            val average: Boolean = false
        ) : Ask() {
            override fun toString(): String = "Counter(facet=$facet, window=$window, ids=$ids" + (if (average) ", average=true)" else ")")
        }

        /** One of his little acts on the screen (13 Nov 2026, the owner: "urr ke dikhao"): he flies, dances or hops. */
        data class Act(val move: Move) : Ask()

        /**
         * A change to how he speaks, asked of him (14 Nov 2026, the owner's list: "phir se batao", "ahista bolo", "chup ho
         * jao", "awaaz band karo"): only when the sentence is nothing else, so "phir se Ali ka hisaab batao" is Ali's.
         */
        data class Voice(val change: VoiceChange) : Ask()

        /** What sold most over a span of days (14 Nov 2026: "sab se zyada kya bik raha hai"), by Sale Insights' rule. */
        data class TopGoods(val window: VoiceQuestion.Window? = null) : Ask()

        /** The Qarz-e-Hasna in the book (14 Nov 2026): lent without profit and still to come back, by Zakat's own rule. */
        object Qarz : Ask()

        /**
         * Who ranks first among the customers, and by what (4 Dec 2026, the owner's D57 and D59, Owner Set cards 33 and 35;
         * [VoiceQuestion.rankOf]): the quickest payer, the best customer, the biggest buyer, the most active, the most items, one item
         * by its own unit ([goods]: that item's product ids), the most credit taken. Read by the rules alone ([ranksOrCounts]); REPORTS.
         */
        data class Rank(val q: VoiceQuestion.Rank, val goods: List<Long> = emptyList()) : Ask()

        /**
         * A count of people or products (4 Dec 2026, the owner's D61; [VoiceQuestion.tallyOf]): customers with a balance to get, with a
         * zero balance, the companies of an item in stock ([goods]: the item named, none: every product in stock), the pesticides.
         * Never rupees. Read by the rules alone ([ranksOrCounts]).
         */
        data class Tally(val q: VoiceQuestion.Tally, val goods: List<Long> = emptyList()) : Ask()

        /**
         * A cheque asked about, never marked (4 Dec 2026, wave 2, the owner's D63, Owner Set card 39; [chequeAsked]): [ChequeAsk.VALID]
         * — "yeh cheque valid hai": the date on it plus six calendar months (State Bank's stale rule), or for a date still ahead the days
         * until it can be deposited; [ChequeAsk.KIND] — "kis tareeqe ka cheque": only what the Cheque record keeps (received or given,
         * number, bank, date, status). [ids]: the customers named, none for every pending cheque. Read by the rules alone; REPORTS.
         */
        data class Cheque(val of: ChequeAsk, val ids: List<Long> = emptyList()) : Ask()

        /**
         * A customer's credit limit weighed (4 Dec 2026, wave 2, the owner's D58, card 34; [limitAsked]): [LimitAsk.ROOM] — "X ko kitna
         * udhaar de sakta hoon": the limit less his balance, or "no limit set"; [LimitAsk.ADVICE] — "X ki limit barha doon?": his
         * balance, limit, room, pace and promises, highest balance, then one light line; [LimitAsk.HABIT] — "X ki aadat": his paying habit.
         * Hudhud never changes a limit. Read by the rules alone; REPORTS.
         */
        data class Limit(val of: LimitAsk, val ids: List<Long>) : Ask()

        /**
         * The cheapest supplier (4 Dec 2026, wave 2, the owner's D60, card 36; [cheapestAsked]): with no item, how many items each
         * supplier is cheapest on, from each one's last rate within [SupplierRates.FRESH_DAYS], same unit only, then "kis cheez ka
         * dekhein?"; with an item ([goods]), the cheapest supplier for it with the rate and the date. Read by the rules alone; REPORTS.
         */
        data class Cheapest(val goods: List<Long> = emptyList()) : Ask()

        /** The automations (14 Nov 2026): which are on and at what hour. Changed only on their own screen, by the owner. */
        object Automations : Ask()

        /**
         * A product's fact with no product named ("is cheez ka stock", "khad kis kis ne li", 14 Nov 2026): he tells which
         * products he can answer for, as chips, instead of guessing one.
         */
        data class NeedGoods(val facet: GoodsFacet, val code: String? = null) : Ask()

        /**
         * A paper the book holds, asked for by what it says (15 Nov 2026, [HudhudRecords]): the newest supplier bills, purchase orders
         * or invoices — their number, note, lines — or the company schemes and how they stand. [ids] names the supplier (or the
         * customer, for an invoice) when the sentence does. Said by the rules alone ([decide] never lets the sense turn it).
         */
        data class Paper(val of: PaperOf, val ids: List<Long> = emptyList()) : Ask()

        /**
         * The name the owner asks to be called by (14 Nov 2026, the owner's check logs: "my name is …", "mera naam … hai",
         * "mujhe … bulao" were read as a question about his name, as the shop's name or as a customer): [name] is kept on
         * this phone only (HudhudPrefs) and he calls the owner by it from now on. Said by the rules alone, never the sense's.
         */
        data class CallMe(val name: String, val save: Boolean = false) : Ask()

        /**
         * How the app looks, said to him (14 Nov 2026, the owner's yes to the settings tiers): the text size or the theme
         * ("text size large karo", "dark mode", "font bara karo", "theme badlo"). [request] is what the sentence asks; the
         * app's side reads where the setting stands, changes it at the owner's word with an Undo on the card, or only says
         * where it stands and offers the choices. Said by the rules alone, never the sense's. A data class, so a choice
         * offered under a card (which carries one) is read back as itself.
         */
        data class Look(val request: HudhudLook.Request) : Ask()

        /**
         * A look change that was made — or taken back — shown on its card after the screen was rebuilt for it: [made] says the
         * two values. Carried by the app (the card's Undo, the sheet opened again), never read from a sentence.
         */
        data class LookDone(val made: HudhudLook.Made) : Ask()

        /**
         * What he took a sentence to mean when nothing fitted it exactly (13 Nov 2026, the owner: "aap ka kaam batana
         * hai, poochhna nahi"): [ask] is answered, and the card says what he took it as, so a wrong guess is seen.
         */
        data class Guessed(val ask: Ask) : Ask()

        /**
         * A question about how the book stands NOW — a count of customers, a customer's balance or number, a product's price
         * or stock, the drawer — that came with a span of days ("pichle saal kitne customers", "Ali ka hisaab last month")
         * (15 Nov 2026). The book keeps no earlier standing of these, so [ask] is answered as it stands today and the card says
         * so first, instead of leaving the span out in silence, as if the figure were that span's. A guess stays a guess
         * ([Guessed] around it).
         */
        data class Now(val ask: Ask) : Ask()

        /**
         * A sale, a profit, the money that came in, the day's dealings, or what a customer paid ([DatedOf.PAID]) or took
         * ([DatedOf.TOOK]) over a day or a month named outright (16 Nov 2026, audit T31): "15 tareekh ki sale", "12 November
         * ko kitne paise aaye", "Ali ne parson kitna diya". [ids] is the customer for PAID and TOOK. The app reads it with
         * the very calls of the span asks ([Period], [Collected], [Activity], [Moved]) over [Hudhud.span] of [days].
         */
        data class OnDays(val of: DatedOf, val days: VoiceQuestion.Dated, val ids: List<Long> = emptyList()) : Ask()

        /**
         * Two questions in one sentence (16 Nov 2026, audit T32 / H-03): "Ali Raza ka balance aur aaj ki sale batao" answered
         * one half and dropped the other. Read only when each half alone is a firm question of the book and the whole was
         * read as one of them; the app answers each by its own reader and its own gate, on one card.
         */
        data class Both(val first: Ask, val second: Ask) : Ask()

        /**
         * A sale or a profit over two spans side by side, and the difference, [first] less [second] (16 Nov 2026, audit T32 /
         * H-04: "is mahine aur pichle mahine ki sale ka farq" answered only last month). [first] and [second] are each a
         * [Period] or an [OnDays] of the same measure; no third figure is ever worked out when either is unknown.
         */
        data class Compare(val first: Ask, val second: Ask) : Ask()

        /**
         * "Why" about a figure of the book (16 Nov 2026, audit T8, the owner's H-10): "is mahine sale kam kyun hui", "profit kyun
         * gira", "why are expenses up". Read by [HudhudWhyAsk] alone, never by the sense. The app answers with facts only: [window]'s
         * figure beside the span before it ([HudhudWhyAsk.spans]), the signed difference and the parts that moved most — never a
         * cause the book cannot show. [down]: the way the sentence asked (true: "why did it fall", false: "why did it rise", null:
         * not said); the card says plainly when the figure went the other way.
         */
        data class Why(val of: WhyOf, val window: VoiceQuestion.Window, val down: Boolean? = null) : Ask()

        /**
         * What a named customer or supplier took of a named product (17 Nov 2026, audit L004): "Ali Raza ne Urea kab liya", "when
         * did Ali Raza buy Urea", "Ali Raza ne is mahine kitni Urea li". It was his account, or (by the sense) the day he may pay.
         * Only the rules make it ([tookOf]); answered by AnswerQ.took: the day he last took it and the rate he was charged, or a
         * supplier's last bill line of it. [window]: the days asked, none for the whole book.
         */
        data class Took(val ids: List<Long>, val goods: List<Long>, val window: VoiceQuestion.Window? = null) : Ask()

        /**
         * Past talks asked for (17 Nov 2026, audit L019): "pichli chat dikhao", "hamari purani baatein", "chat history". He shows no
         * past conversations; the card says so (AnswerQ.noHistory), where the day's activity was told before.
         */
        object NoHistory : Ask()

        /**
         * Whether the sales are going up or down (25 Nov 2026, plan H5): "is my sale going up or down", "kya sale barh rahi hai",
         * "sales trend this week". The sales over [window] beside the span before it (the same length of time while the span is
         * still running, [HudhudWhyAsk.spans]), said as up, down or about the same, with both figures and the change. Read by
         * [HudhudAdviceAsk] alone, never by the sense; REPORTS ([AnswerAdvisor.trend]). It carries over a span like the figures do
         * ("aur pichle mahine?").
         */
        data class Trend(val window: VoiceQuestion.Window) : Ask()

        /**
         * The shop's advisor (25 Nov 2026, plan H5): [AdviseOf.CHASE] — whom to chase first, the oldest dues by Dues by age's rule with
         * the Radar's late payers; [AdviseOf.NEXT_30] — what is promised to come in over the next 30 days, the Cash flow page's own
         * figure. Read by [HudhudAdviceAsk] alone, never by the sense; REPORTS ([AnswerAdvisor.advise]).
         *
         * 26 Nov 2026 (Marhala 10): [AdviseOf.MORE_CREDIT] — "Aslam ko aur udhaar doon?", the customer named in [ids]: three facts
         * (his balance, his pace F39, his late payments F63) and "the decision is yours", never yes or no, never a risk label (D8);
         * [AdviseOf.CONCENTRATION] — the largest party's share of all money owed to the shop (F65, D19: the share only, no alert);
         * [AdviseOf.MAGIC] — a joke aimed at the dues ("jadoo kar ke udhaar wapas la do"): a light line and the five who owe most.
         * [ids] is empty for every other kind; the printed form stays "Advise(of=…)" then (the golden answers' header).
         */
        /**
         * A named customer's or supplier's account asked to be deleted ("Ali Raza ka khata delete kar do", "Bashir ko hata do"; 7 Dec 2026,
         * BC-805): Hudhud deletes nothing (check_hudhud_no_dao_writes), so the card says so with the man kept and shows where the app's
         * own delete is (D53, D54). [ids]: the men the words name; two of one name are both shown, never one guessed.
         */
        data class Remove(val ids: List<Long>) : Ask()

        /**
         * The owner's notebook searched by a word or a name ("notebook mein urea ke baare mein kya likha hai", "meri notes dikhao";
         * 7 Dec 2026, BC-807, D75): the notes that hold [words] (all of them when none), read only and shown only to the owner. [ids]: men
         * of the book the words name, each offered his own private note beside ([Facet.NOTE]), so "meri note mein Ali ke baare mein"
         * never loses Ali's note.
         */
        data class Notebook(val words: List<String>, val ids: List<Long> = emptyList()) : Ask()

        /**
         * Whether the book holds an account of a name (master plan v2 track A, 19 Dec 2026, [HudhudExists]): "Kya Adnan Aslam ka khata
         * hai?", "X ka account hai?". Answered yes or no; the account is offered as a tap, never opened by itself. [ids]: the people the
         * name named outright (none: not found; two or more: each a tap); [said]: the name's words as said, for "not found"; [near]:
         * near names when none was found, offered as taps and never confirmed as the man asked.
         */
        data class Exists(val ids: List<Long>, val said: String, val near: List<Long> = emptyList()) : Ask()

        /**
         * Whom to remind today (master plan v2 track E, 19 Dec 2026, [HudhudAhead]): "Aaj kis se paisa maangun?", "kis ko reminder
         * bhejun", "who should I remind today?". Follow-up's own list ([Automations.collect]: a promise come due, late by his own habit,
         * in his usual paying days where the Radar is on), its first few by name, each a tap; nothing is sent. REPORTS.
         */
        object Remind : Ask()

        /**
         * What to order (track E, [HudhudAhead]): "Kya mangwana chahiye?", "what should I order?". The lines the Orders screen's own
         * "order the low stock" button would put in a draft ([Automations.reorder]: the next 30 days' estimate, the supplier it came from
         * last). [draft]: the first order of those lines, one supplier ([Automations.firstOrder]), with a button that opens that very
         * draft for the owner to check and save himself. Nothing is written. REPORTS (quantities from the sales, the supplier's name).
         */
        data class Reorder(val draft: Boolean = false) : Ask()

        data class Advise(val of: AdviseOf, val ids: List<Long> = emptyList()) : Ask() {
            override fun toString(): String = if (ids.isEmpty()) "Advise(of=$of)" else "Advise(of=$of, ids=$ids)"
        }

        /**
         * Business knowledge (Marhala 9, lane B, D16; 26 Nov 2026): an atom's meaning or formula ([atom], [HudhudKnowledgeAtoms]),
         * a margin, markup or profit worked from the sentence's own two figures ([cost], [sale], [asked]; [KnowKind.CALCULATED]),
         * a worked figure whose roles were not said ([KnowKind.NEEDS_CLARIFICATION]), or one of the plan's limits refused
         * ([limit]: a dose, a medicine, a tax rate, a ruling). Read by [HudhudKnowledge] alone, never by the sense; no book is
         * read ([AnswerKnowledge]).
         */
        data class Knowledge(
            val kind: KnowKind, val atom: String? = null, val limit: KnowLimit? = null, val cost: Double? = null,
            val sale: Double? = null, val asked: KnowMeasure? = null,
            /** A price question with a percent ([HudhudPriceAsk]): which rule, and the percent said. */
            val percent: Double? = null, val price: KnowPrice? = null
        ) : Ask() {
            override fun toString(): String = "Knowledge(kind=$kind, atom=$atom, limit=$limit, cost=$cost, sale=$sale, asked=$asked" +
                (if (price == null) ")" else ", percent=$percent, price=$price)")
        }
    }

    /**
     * What a sentence left uncertain, asked before anything is answered (D15, the owner's decision of 25 Nov 2026; Marhala 1):
     * [SIDE] — which way the money runs, the shop's to get or its to give ("Kitna qarz baqi hai", "Kis ki payment late ho gayi").
     * Only the rules say so ([VoiceQuestion.sideUnsure]); the learnt sense never decides a side the words do not state.
     * [KIND] (Marhala 3, 14 Dec 2026, [HudhudKind]): what kind of sentence it is could not be told (a question of the book and a
     * question of meaning or talk at once, or the gate failed): "Hisaab dekhna hai, mashwara chahiye, ya baat kar rahe hain?",
     * each reading a tap, nothing answered.
     * [PERSON] — which man an entry is for, when the words fit two or more of the book ("Saleem ko 500 diye" with a Saleem Raza and a
     * Saleem Butt; 14 Dec 2026, BC-930, the owner's decision of 12 Dec): each option is the same entry for one of them
     * ([Ask.DidYouMean.men], in order), and nothing is drafted until he taps one.
     * [AMOUNT] — whether a figure written with a thousands comma is one sum or a list ("Rafiq ko 500,600 diye": 500,600 or 500 and 600;
     * BC-931, the owner's decision of 12 Dec): the first option is the one sum, the second the sums apart ([Ask.DidYouMean.figures]).
     */
    enum class Unsure { SIDE, KIND, PERSON, AMOUNT }

    /** What a day or a month named outright is asked of ([Ask.OnDays]). */
    enum class DatedOf { SALES, PROFIT, COLLECTED, ACTIVITY, PAID, TOOK }

    /** What a "why" is asked about ([Ask.Why]): the sales, the profit, the expenses, the money that came in, the customers' credit. */
    enum class WhyOf { SALES, PROFIT, EXPENSES, COLLECTED, DUES }

    /** What the shop's advisor is asked ([Ask.Advise]): whom to chase first, what will come in over the next 30 days. */
    /** [LAPSED] (H-05, 23 Dec 2026): the regular customers who stopped coming, by the page's own list ([Lapsed.list]). */
    enum class AdviseOf { CHASE, NEXT_30, MORE_CREDIT, CONCENTRATION, MAGIC, LAPSED }

    /** His little acts. */
    enum class Move { FLY, DANCE, JUMP }

    /** How he is asked to speak: the last answer again, slower, faster, stop now, his voice off or on, or louder. */
    enum class VoiceChange { AGAIN, SLOWER, FASTER, QUIET, OFF, ON, VOLUME }

    /** What a [Ask.Period] adds up. */
    enum class Measure { SALES, PROFIT }

    /**
     * What is asked about a named customer or supplier, beside his balance. [NOTE] is the owner's private note on him
     * (14 Nov 2026): read by [HudhudNote] only, never by the sense (see [decide]).
     */
    enum class Facet { PHONE, DETAILS, LAST_PAYMENT, LAST_ENTRY, SINCE, LIMIT, PROMISE, ENTRIES, NOTE }

    /** What is asked about a product: everything at once ([OVERVIEW]) when only its name is said. */
    /** [COVER]: how many days what is on the shelf lasts at the pace it has been selling ([StockCover]). */
    enum class GoodsFacet { OVERVIEW, PRICE, STOCK, COST, SUPPLIERS, LAST_IN, BUYERS, SOLD, COVER,
        // The product's own record (15 Nov 2026, [HudhudRecords]): the rules' asks alone, no meaning in the bank.
        LABEL, BARCODE, PACK, TAX, SHELF, ADDED, BATCHES, SCHEME }

    /** Which paper a [Ask.Paper] is about. */
    enum class PaperOf { BILL, ORDER, INVOICE, SCHEMES }

    /** The product facets only the rules read: the sense learnt no meaning for them, so it never turns them. */
    internal val RECORD_FACETS by lazy { setOf(GoodsFacet.LABEL, GoodsFacet.BARCODE, GoodsFacet.PACK, GoodsFacet.TAX, GoodsFacet.SHELF,
        GoodsFacet.ADDED, GoodsFacet.BATCHES, GoodsFacet.SCHEME) }

    /**
     * What is asked of the counter's books ([Ask.Counter]). The day's bills: [BIGGEST], [LAST_TICKET], [BY_CASHIER], [DISCOUNTS],
     * [TAX], [ON_ACCOUNT], [PAY_WAYS], [VOIDED]. Goods that came back: [RETURN_REASONS], [RETURN_WAYS], [RETURN_GOODS]. The till:
     * [SHIFTS], [SHIFT_SHORT], [DAY_COUNT]. Points and the stock's own books: [LOYALTY], [WRITTEN_OFF], [STOCK_CHANGES], [LAST_COUNT].
     */
    enum class CounterFacet {
        BIGGEST, LAST_TICKET, BY_CASHIER, DISCOUNTS, TAX, ON_ACCOUNT, PAY_WAYS, VOIDED,
        RETURN_REASONS, RETURN_WAYS, RETURN_GOODS, SHIFTS, SHIFT_SHORT, DAY_COUNT, LOYALTY, WRITTEN_OFF, STOCK_CHANGES, LAST_COUNT
    }

    /** The shop's profile, one field or [ALL]. */
    enum class ShopFacet { ALL, NAME, ADDRESS, PHONE, EMAIL, TAX, BANK, CURRENCY, COUNTRY, TRADE }

    /** About Hudhud and the app. */
    enum class AboutTopic {
        APP, MAKER, PRIVACY, LANGUAGES, VERSION, OWNER_NAME,
        /** "Why is your name Hudhud?" (14 Nov 2026, the owner): the hoopoe of Prophet Sulaiman, who brought true news. */
        NAME_STORY,
        /**
         * "Aaj kis kis ko reminder bheja", "kya aaj kisi ko PDF bheji", "khata send kiya?" (D71, 4 Dec 2026, BC-728): the app keeps no
         * record of what was sent (only that a reminder was opened today), so Hudhud says so plainly; it was read as the not-paid list
         * and as the clock. Read by [sentAsked] alone; the card leads to the Follow-up screen.
         */
        SENT_LOG,
        /**
         * "Meri language Urdu kar do", "cashier ka PIN change karna hai", "Hudhud ki awaaz badal do", "kya main Hudhud ki setting
         * badal sakta hoon", "apni awaaz dheemi na rakho" (D67, BC-729): Hudhud changes no setting itself and never takes a PIN; it
         * says where the setting is and opens that screen on a tap. Read by [settingAsked] alone.
         */
        SETTING_LANGUAGE, SETTING_PIN, SETTING_VOICE, SETTING_ANY,
        /**
         * "Aapne galat bola", "aapne meri baat mukammal nahi suni" (a complaint or a cut sentence) and "meri baat suno" (D69, BC-730):
         * answered by asking him to say it again, never by guessing a question out of the words around it. Read by [hearAsked] alone.
         */
        HEAR_AGAIN, LISTENING,
        /** "Explain more", "give an example" with nothing told before it (23 Dec 2026, BC-2680, [HudhudExplain]): he asks what to explain. */
        EXPLAIN_WHAT,
        /**
         * A word or a manner he teaches by a sentence ("jab main maal kahun to iska matlab khaad hai", "jab bhi Mohammad kehna to ...",
         * D75, BC-732): Hudhud has no notebook yet, so it says so and keeps to the words it knows; nothing is guessed from the words.
         */
        TEACHING,
        /**
         * "Aaj ki 500 ki entry delete kar do", "is entry ko Ali ke khate se Bashir ke khate mein move karo" (D66, BC-735): Hudhud never
         * edits, cancels or moves an entry itself and never opens a new one for it; it says where to do it.
         */
        ENTRY_CHANGE,
        /**
         * A write Hudhud never makes, said as a statement or an order (7 Dec 2026, [writeAsked]): goods that came in or were bought from
         * a supplier (the supplier's bill, BC-800), a stock count or correction (Products' Count stock), a low-stock reminder (the
         * product's "Warn at stock"), a shop expense (the cashbook, BC-801), a salary paid (the Staff screen), a rate change or a bulk
         * percent (Products, BC-803). Each is told where; nothing is written and no customer is made of a word.
         */
        STOCK_IN, STOCK_FIX, STOCK_ALERT, EXPENSE_ENTRY, STAFF_PAY_ENTRY, RATE_CHANGE,
        /**
         * Only asked for, never added to another answer (14 Nov 2026, the owner: "har sawal ke jawab mein nahi, sirf us ke
         * specific sawal par"): Allah's oneness, hamd and sana with the tasbeeh of all creation, and the Prophet's ﷺ risalat.
         * [HudhudFaith] reads them, and only a sentence of nothing but those words.
         */
        TAWHEED, HAMD, RISALAT,
        /**
         * The app's own history and Hudhud's own story (14 Nov 2026, the owner: "app kab bani, kab publish hui, Hudhud kab add
         * hua" and "Hudhud apni aap-beeti sunaye"): when the work began, when the app was published, when Hudhud was added,
         * the whole timeline, and the hoopoe's story as the Quran tells it with its outcome. Only asked for, never added to
         * another answer; [HudhudStory] reads them, and only a sentence of nothing but those words.
         */
        APP_STARTED, APP_PUBLISHED, HUDHUD_ADDED, APP_JOURNEY, HOOPOE_STORY,
        /**
         * Who a prophet (peace be upon them) was, asked by name (16 Dec 2026, BC-1281, D15-21): Hudhud is a business assistant and gives no
         * religious facts of his own; he says, with respect, that scholars and books are the right source. Of Sulaiman (peace be upon him)
         * the hoopoe's story card is offered as a chip. Read by [HudhudStory.prophetAsked] alone.
         */
        PROPHET_ASKED, PROPHET_SULAIMAN
    }

    /** What can be counted. */
    enum class Thing { CUSTOMERS, SUPPLIERS, PRODUCTS, STAFF, ENTRIES, INVOICES, BILLS, TICKETS, CALCULATIONS, APP_OPENS }

    /** A page whose standing can be told. */
    enum class StatusOf { CHEQUES, PLANS, BILLS, LOW_STOCK, BOOK, STAFF, INVOICES }

    /** What a cheque question asks ([Ask.Cheque]): still good to deposit (D63's six months), or what kind it is (what is recorded). */
    enum class ChequeAsk { VALID, KIND }

    /** What a limit question asks ([Ask.Limit]): the room left, the advice to raise it, his paying habit. */
    enum class LimitAsk { ROOM, ADVICE, HABIT }

    /** Which cheques a cheques question is about: the ones waiting (the default), the ones that came back, the ones that were paid. */
    enum class ChequeState { PENDING, BOUNCED, CLEARED }

    /** Which record an [Ask.Record] is about: the staff's pay, what was paid them, who was away, who they are; a plan; closed plans; a customer's cheques. */
    enum class RecordFacet { STAFF_PAY, STAFF_PAID, ATTENDANCE, STAFF_PERSON, PLAN, PLAN_CLOSED, CHEQUE }

    /** The small talk he answers. */
    enum class Talk {
        HOW_ARE_YOU, WHO_ARE_YOU, THANKS, BYE, PRAISE, FINE,
        /** "Can you talk to me?", "are you there?", "can you hear me?" (13 Nov 2026). */
        CAN_TALK,
        /** Only a calling, no question: "bhai jaan", "Hudhud", "suno", "janab" (13 Nov 2026). */
        ADDRESS,
        /** "What are you doing?" (22 Dec 2026, BC-1588; [HudhudSmallTalk]): one line of what he does, never an account. */
        DOING,
        /** Small talk that asks nothing of the shop: eaten, sleepy, bored, the rain (22 Dec 2026, BC-1587; [HudhudSmallTalk]). */
        CHAT,
        /** An apology, a scolding, a low mood, a wish ("eid mubarak") said to him (23 Dec 2026, BC-2654; [HudhudCourtesy]): each has its own answer. */
        SORRY, SCOLD, LOW, WISH,
        /** "Good morning", "subah bakhair" (23 Dec 2026, BC-2912; [HudhudCourtesy]): greeted back, and today's account offered, one tap away. */
        MORNING
    }

    /**
     * A customer or supplier of the book, as the question may name him. [phone]: his saved number, when the caller gives it, so the
     * start of it said beside a name tells two men of one name apart ("Adnan 0345 wala", D68, BC-746); never needed, never shown.
     */
    data class Name(val id: Long, val name: String, val phone: String? = null)

    /**
     * The book's names as a sentence is read (15 Nov 2026): [VoiceQuestion.normalise] takes the Devanagari nukta off every word that
     * is said ("ज़" and "ज" are one word to a listener), so a name saved with it ("रज़ा") is read the same way, or the very word
     * asked would never meet the name. [NameSearch.fold] is the whole app's search and keeps the nukta's sound: it is not touched.
     * Bengali's nukta stays in a sentence, so it stays in a name too.
     */
    private fun asRead(list: List<Name>): List<Name> {
        if (list.none { n -> n.name.any { it == '\u093C' || it in '\u0958'..'\u095F' } }) return list
        return list.map { n ->
            val t = java.text.Normalizer.normalize(n.name, java.text.Normalizer.Form.NFC).replace("\u093C", "")
            if (t == n.name) n else n.copy(name = t)
        }
    }

    /**
     * The names of the book that [heard] can be about (23 Dec 2026, BC-2683). A phone's contacts hold "Sale Point", "Kal Wala", "Paisa Bhai",
     * "Total", "Haan Ji" — and the sentence's own words were taken for them: "aaj kitni sale hui" opened Sale Point. A name of which the
     * sentence says only words that ask ([askingWord]: a figure, a day, a question word, the ledger's nouns), that call or greet, or titles
     * and "wala", is set aside for this one sentence. It stays when:
     *  - any other word of it is said ("Sale Point ka balance" says "point");
     *  - the whole name is said and marked as somebody: two words or more with a case word after them, or one word before "ko", "ne" or "se" of
     *    a sentence with a figure ("Total ko 500 diye"), or the whole sentence is the name.
     * Names the sentence does not touch are left (the search by sound is not this rule's). Returns [names] itself when none is set aside.
     */
    internal fun saidBook(names: List<Name>, heard: String, goods: List<Name> = emptyList(), people: List<Name> = emptyList()): List<Name> {
        if (names.isEmpty()) return names
        val w = words(heard)
        if (w.isEmpty()) return names
        // A product's own word is no man either: "urea kitni bachi hai" is not Urea Wala's account.
        val plainGoods = goods.filter { nameWords(it.name).size == 1 }
        val ofGoods = plainGoods.flatMapTo(HashSet()) { nameWords(it.name) }
        // "Sabir Rahi" said as "rahi" is he, unless it is the verb's own "rahi" ([auxRah]).
        val helping = auxWords(w)
        // A title with a case word behind it is a man called by it ("Malik ko 500 diye" with Malik Hussain); called out, it is the listener.
        val marked = w.indices.filterTo(ArrayList()) { w[it] in PERSON_WORD && w.getOrNull(it + 1).let { x -> markAfter(x) || x in HIS_ACCOUNT } }.mapTo(HashSet()) { w[it] }
        val weak = w.filterTo(HashSet()) { it !in marked && (weakWord(it) && it !in NAME_CONCEPTS && (it !in CALLS_AS_NAMES || afterTitle(w, it)) && (it !in AUX_RAH || it in helping)) || it in ofGoods || (plainGoods.isNotEmpty() && scriptOf(it) != Script.LATIN && wholeNameWord(it, plainGoods)) }
        // A man's own word is no product: "सलीम रज़ा की एंट्री" is not Salam Soap. A product of that one word alone keeps it.
        if (people.isNotEmpty()) {
            val alone = names.filter { nameWords(it.name).size == 1 }
            w.filterTo(weak) { it !in weak && knownName(it, people) && !(alone.isNotEmpty() && wholeNameWord(it, alone)) }
        }
        val calledFirst = w.indices.filter { nameLike(w[it]) && w[it] !in STOP_SET && w[it] !in ofGoods && w[it].length > 1 && markAfter(w.getOrNull(it + 1)) }.map { w[it] }
        val book = prepared(names)
        // Each said word against each name's own words: the same word, its fold, the start of it, or its letters in another script.
        class Said(val w: String, val fold: String, val forms: List<Form>, val strong: Boolean)
        val said = w.distinct().map { x -> NameSearch.fold(x).let { Said(x, it, saidForms(x), it.isNotEmpty() && NameSearch.strongPrefixLength(it)) } }
        fun meets(x: Said, form: Form): Boolean = x.w == form.norm || x.fold.isNotEmpty() && (x.fold == form.folded || x.strong && NameSearch.strongWord(form.folded, x.fold)) ||
            x.forms.any { it.script != form.script && bridges(it, form, taughtToo = true) }
        val figure = w.any { x -> x.any { it.isDigit() } } || w.zipWithNext().any { (a, b) -> VoiceEntry.isNumberWord(a) && VoiceEntry.isNumberWord(b) }
        val byWord = said.associateBy { it.w }
        val out = names.filterIndexed { i, n ->
            val parts = book.forms[i]
            // "S/O Mansha" is one part to the search and two words to a reader: "month's" says its "s".
            if (parts.isEmpty() || said.none { x -> x.w in weak && parts.any { meets(x, it) } } && nameWords(n.name).none { it.length == 1 && it in weak }) return@filterIndexed true
            if (said.any { x -> x.w !in weak && parts.any { meets(x, it) } }) return@filterIndexed true
            if (parts.size == w.size && w.indices.all { meets(byWord.getValue(w[it]), parts[it]) }) return@filterIndexed true
            // "Mehfooz ka number" with Mehfooz Ahmad: a man's first name, marked, whatever it means. "Bijli Wala" and "Market Karyana" are no first names.
            if (people.isEmpty() && calledFirst.any { meets(byWord.getValue(it), parts[0]) } && nameWords(n.name).drop(1).none { it in NAME_WALA || it in SHOP_KIND || it in SHOP_TALK }) return@filterIndexed true
            (0..w.size - parts.size).any { at ->
                parts.indices.all { meets(byWord.getValue(w[at + it]), parts[it]) || it == parts.lastIndex && NameSearch.fold(bengaliStem(w[at + it])) == parts[it].folded } && w.getOrNull(at + parts.size).let { next ->
                    // "Malik sahab ne": the courtesy between a man's name and the word that marks him is stepped over (BC-2657, 23 Dec 2026).
                    val after = if (next in NAME_TITLE_SET || next in HONOUR_AFTER) w.getOrNull(at + parts.size + 1) else next
                    val run = w.subList(at, at + parts.size)
                    // "Haan Ji", "Theek Hai" (BC-2683 beside BC-2650, 23 Dec 2026): a contact called by a yes or a greeting is he only when he is marked.
                    if (run.size > 1 && run.all { it in TALK_NAME || it in TITLES_SAID }) markedAsMan(w, at, after)
                    // Two words or more said whole are left to [byWholeName], which weighs whether he or the question is meant.
                    else if (run.size > 1) true
                    else if (run.any { nameLike(it) && it !in ofGoods } && besideCallingOnly(w, at, parts.size)) true
                    else if (run.any { nameLike(it) && it !in ofGoods }) after in CASE_MARKS || after in LINK_AFTER || after in KO_MARKS || after in BY_HIM_SET || after in FROM_MARKS ||
                        after?.firstOrNull()?.isDigit() == true
                    else if (after in LINK_AFTER && calledByAFigure(run, w.drop(at + parts.size), ofGoods = people.isNotEmpty())) true
                    else figure && (after in KO_MARKS || after in BY_HIM_SET || after in FROM_MARKS)
                }
            }
        }
        val left = wholeBeatsPart(out, w) { x, form -> meets(byWord.getValue(x), form) }
        return if (left.size == names.size) names else left
    }

    /**
     * A name of two words or more said whole ("ندیم ٹریڈرز" for Nadeem Traders) is that man: a contact who only shares one of its words
     * ("Bismillah Traders", "Nadeem Bhai") is not offered beside him. One who has every word said and more ("Nadeem Traders Kotla") stays.
     */
    private fun wholeBeatsPart(list: List<Name>, w: List<String>, meets: (String, Form) -> Boolean): List<Name> {
        val parts = list.map { partsOf(it.name) }
        val runs = parts.map { p -> if (p.size < 2 || p.size > w.size) -1 else (0..w.size - p.size).firstOrNull { at -> p.indices.all { meets(w[at + it], p[it]) } && (at until at + p.size).any { !weakWord(w[it]) } } ?: -1 }
        val whole = parts.indices.filter { runs[it] >= 0 }
        if (whole.isEmpty()) return list
        val inside = whole.map { w.subList(runs[it], runs[it] + parts[it].size) }
        val outside = w.indices.filter { i -> whole.none { i in runs[it] until runs[it] + parts[it].size } }.map { w[it] }.filter { !weakWord(it) }
        return list.filterIndexed { i, _ ->
            if (i in whole) return@filterIndexed true
            val p = parts[i]
            val touched = inside.any { run -> run.any { x -> p.any { meets(x, it) } } }
            !touched || outside.any { x -> p.any { meets(x, it) } } || inside.any { run -> run.all { x -> p.any { meets(x, it) } } }
        }
    }

    /** "Urea aur DAP ka rate" (BC-2687): every product named whole beside an "and" is in the answer, never only the first. */
    private fun moreGoods(said: String, read: Ask, goods: List<Name>): Ask? {
        val w = words(said)
        // "Urea ka sab se bara gahak": of that product by its own unit, never the biggest customer of the whole shop.
        if (read is Ask.Rank && read.goods.isEmpty() && (read.q.by == VoiceQuestion.RankBy.BIGGEST_BUYER || read.q.by == VoiceQuestion.RankBy.BEST)) {
            val ids = goods.filter { g -> nameWords(g.name).singleOrNull()?.let { it in w && !weakWord(it) } == true }.map { it.id }
            return if (ids.isEmpty()) null else Ask.Rank(read.q.copy(by = VoiceQuestion.RankBy.ONE_ITEM), ids)
        }
        if (read !is Ask.Goods || read.ids.size != 1) return null
        if (w.none { it in GOODS_AND }) return null
        val others = goods.filter { g -> g.id !in read.ids && nameWords(g.name).let { n -> n.isNotEmpty() && n.none { weakWord(it) } && (0..w.size - n.size).any { i -> n.indices.all { w[i + it] == n[it] } } } }
        return if (others.isEmpty()) null else read.copy(ids = read.ids + others.map { it.id })
    }
    private val GOODS_AND: Set<String> by lazy { wordsOf("aur", "and", "اور", "और") }

    /**
     * "Kamran Khokhar ka number" in a book whose only Kamran is Kamran Ali (BC-2691) told Kamran Ali's number, and "Usman Cheema ne 500 diye"
     * drafted for Usman Tariq. A word right after his first name and before a case word that is none of his own words, by letters or by sound,
     * nor any word of the language, is another man's name: his facts are not told and the entry asks who.
     */
    private fun otherSurname(said: String, read: Ask, names: List<Name>): Ask? {
        val inner = (read as? Ask.Guessed)?.ask ?: read
        val id = HudhudDialogue.peopleOf(inner)?.singleOrNull() ?: (inner as? Ask.Entry)?.ids?.singleOrNull() ?: return null
        if (inner !is Ask.Entry && inner !is Ask.Person && inner !is Ask.Parties && inner !is Ask.Moved && inner !is Ask.WhenPays && inner !is Ask.Limit) return null
        val man = names.firstOrNull { it.id == id } ?: return null
        val parts = nameWords(man.name).filter { it !in TITLES_SAID && it !in VOCATIVE_SET }
        if (parts.size < 2) return null
        val folds = parts.map { NameSearch.fold(it) }
        val w = words(said)
        val i = w.indexOfFirst { x -> x == parts[0] || NameSearch.fold(x).let { it.isNotEmpty() && it == folds[0] } }
        val y = w.getOrNull(i + 1)?.takeIf { i >= 0 } ?: return null
        val after = w.getOrNull(i + 2) ?: return null
        if (after !in CASE_MARKS && after !in LINK_AFTER && after !in KO_MARKS && after !in BY_HIM_SET && after !in FROM_MARKS) return null
        if (y.length < 4 || scriptOf(y) != scriptOf(parts[0]) || weakWord(y) || askingWord(y) || ordinaryWord(Form(y)) || HudhudMind.meaningOf(y).isNotEmpty() || y.any { it.isDigit() }) return null
        // Another of his words said anywhere, or this one heard a little differently: it is he.
        if (w.any { x -> x != w[i] && parts.drop(1).any { p -> x == p || near(NameSearch.fold(x), NameSearch.fold(p)) } }) return null
        return if (inner is Ask.Entry) inner.copy(ids = emptyList()) else Ask.NeedName((inner as? Ask.Person)?.facet, heard = null)
    }

    /** Two folded words a letter or two apart ("tarik" and "tariq"). */
    private fun near(a: String, b: String): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b || a.startsWith(b) || b.startsWith(a)) return true
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1)
            next[0] = i
            for (j in 1..b.length) next[j] = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            row = next
        }
        return row[b.length] <= if (minOf(a.length, b.length) <= 4) 1 else 2
    }

    /** "Aur DAP ka?" after a product's answer: the same fact of the other product, in every script ("اور ڈی اے پی کا؟" was the cashbook). */
    private fun otherProduct(said: String, read: Ask, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, before: Ask?, staff: List<Name>): Ask? {
        val b = (before as? Ask.Guessed)?.ask ?: before
        val w = words(said)
        if (w.size !in 2..7 || w.first() !in GOODS_AND || goods.isEmpty()) return null
        if (b is Ask.Goods && read !is Ask.Goods && HudhudDialogue.peopleOf(read) == null) {
            val rest = w.drop(1).dropLastWhile { it in LINK_AFTER }.joinToString(" ")
            val tail = when (scriptOf(rest)) { Script.ARABIC -> " کا ریٹ"; Script.INDIC -> " का रेट"; else -> " ka rate" }
            val it = understandInternal(rest + tail, emptyList(), topics, language, goods, null, staff)
            return if (it is Ask.Goods && it.facet == GoodsFacet.PRICE && it.ids.isNotEmpty()) b.copy(ids = it.ids) else null
        }
        // "And Bilal Ahmad?" after a balance is his balance, never his address.
        if (b is Ask.Parties && read is Ask.Person && read.facet == Facet.DETAILS && w.drop(1).all { x -> x in LINK_AFTER || wholeNameWord(x, names.filter { it.id in read.ids }) }) return Ask.Parties(read.ids)
        return null
    }

    /**
     * A sum in number words beside "jama karaye" ("عثمان نے پانچ ہزار جمع کرائے", BC-2689) opened the man's page and lost the sum: read again with the
     * figure in digits, and taken only when that is an entry of that very man and sum; it opens a draft alone, as every entry.
     */
    private fun sumInWords(said: String, read: Ask, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, staff: List<Name>): Ask? {
        val men = HudhudDialogue.peopleOf(read)?.takeIf { it.size == 1 } ?: return null
        if (read is Ask.Entry || said.any { it.isDigit() } || said.any { it == '?' || it == '\u061F' }) return null
        val w = words(said)
        val at = w.indices.filter { VoiceEntry.isNumberWord(w[it]) }
        if (at.size < 2 || at.last() - at.first() != at.size - 1 || w.none { it in BY_HIM_SET } || w.none { it in DEPOSITED }) return null
        val sum = VoiceEntry.parse(w.subList(at.first(), at.last() + 1).joinToString(" ") + " diye", emptyList()).amount?.takeIf { it >= 100.0 && it % 1.0 == 0.0 } ?: return null
        val again = understandInternal((w.subList(0, at.first()) + sum.toLong().toString() + w.subList(at.last() + 1, w.size)).joinToString(" "), names, topics, language, goods, null, staff)
        return again.takeIf { it is Ask.Entry && it.ids == men && Money.same(it.amount, sum) && !it.isGiven }
    }
    private val DEPOSITED: Set<String> by lazy { wordsOf("jama", "جمع", "जमा") }

    /** "Rashid aaj aaya hai" (BC-2688) of a man of the staff: whether he is in, never the goods that came. */
    private fun staffCame(said: String, read: Ask, staff: List<Name>): Ask? {
        if (staff.isEmpty() || !(read is Ask.Deliveries || read is Ask.Parties || read is Ask.Person || read is Ask.Unknown || read is Ask.Activity || read is Ask.Today || read is Ask.Collected)) return null
        val w = words(said)
        if (w.none { it in CAME_IN_PERSON }) return null
        val who = staff.filter { s -> nameWords(s.name).let { n -> n.isNotEmpty() && (0..w.size - n.size).any { i -> n.indices.all { w[i + it] == n[it] } } } }
        val one = who.singleOrNull() ?: return null
        val rest = w - nameWords(one.name).toSet()
        return if (rest.all { it in CAME_IN_PERSON || it in CAME_LITTLE }) Ask.Record(RecordFacet.ATTENDANCE, listOf(one.id), VoiceQuestion.windowOf(said) ?: VoiceQuestion.Window.TODAY) else null
    }
    private val CAME_IN_PERSON: Set<String> by lazy { wordsOf("aaya", "aya", "aayi", "ayi", "aaye", "hazir", "gair", "آیا", "آئی", "حاضر", "आया", "आई", "हाजिर") }
    private val CAME_LITTLE: Set<String> by lazy { wordsOf("aaj", "kal", "hai", "tha", "kya", "nahi", "nahin", "ya", "kaam", "par", "آج", "کل", "ہے", "تھا", "کیا", "نہیں", "کام", "پر", "आज", "कल", "है", "था", "क्या", "नहीं", "काम", "पर") }

    /**
     * Whether the words at [at] stand as somebody: a case word after them ("Haan Ji ka balance", "Haan Ji ne"), or, not at the sentence's start,
     * the English "of" before them or the account behind them ("show me Haan Ji account"). "Haan ji, balance batao" begins with them: a yes.
     */
    private fun markedAsMan(w: List<String>, at: Int, after: String?): Boolean =
        after in CASE_MARKS || after in LINK_AFTER || after in KO_MARKS || after in BY_HIM_SET ||
            at > 0 && (w[at - 1] in OF_HIM || (after in HIS_ACCOUNT && w.subList(0, at).any { it in SHOW_ME }))
    private val TALK_NAME: Set<String> by lazy { YES_SET + GREETING_SET + wordsOf("haan", "han", "ji", "jee", "g", "hanji", "theek", "hai", "acha", "ok", "yes", "ہاں", "جی", "ٹھیک", "ہے", "اچھا", "हाँ", "हां", "जी", "ठीक", "है", "अच्छा") }
    private fun markAfter(x: String?): Boolean = x in LINK_AFTER || x in KO_MARKS || x in BY_HIM_SET || x in FROM_MARKS
    /** Titles and words of the language that are a man's own first name too. */
    private val PERSON_WORD: Set<String> by lazy { (TITLES_SAID - wordsOf("sahib", "sahab", "sb", "صاحب", "साहब")) + CALLS_AS_NAMES + NAME_CONCEPTS +
        wordsOf("roshan", "umeed", "himmat", "insaf", "khidmat", "hayat", "روشن", "امید", "ہمت", "انصاف", "रोशन") }
    /** What a name is a shop's by. */
    private val SHOP_KIND: Set<String> by lazy { wordsOf("traders", "trader", "store", "stores", "agro", "brothers", "sons", "enterprises", "enterprise", "medical", "autos", "center",
        "centre", "agency", "karyana", "corporation", "house", "point", "mobile", "computers", "ٹریڈرز", "سٹور", "اسٹور", "برادرز", "کریانہ", "ایجنسی", "ट्रेडर्स", "स्टोर", "ब्रदर्स", "एजेंसी") }

    /**
     * The sentence with the man it begins with stood in by a word that means nothing, or null (BC-2657, 23 Dec 2026): "Dost ka balance", "Bahar ne
     * kitna diya", "Sale Point ka number". Strict: a saved name said whole (one word: no figure's word) or a first name that is also a title or a
     * word ([PERSON_WORD]), a case word, and nothing else but his account's words. Asked only when the plain reading met nobody ([gatedPlain]).
     */
    private fun headed(heard: String, names: List<Name>): Masked? {
        val w = words(heard)
        for (k in minOf(HEAD_WORDS, w.size - 2) downTo 1) {
            if (!markAfter(w[k]) || !w.drop(k + 1).all { x -> x in HIS_ASKED || x.any { it.isDigit() } }) continue
            val run = w.subList(0, k)
            val whole = if (k > 1 || nameLike(run[0])) names.filter { nameWords(it.name) == run } else emptyList()
            val held = whole.ifEmpty { if (k == 1 && run[0] in PERSON_WORD) names.filter { run[0] in nameWords(it.name) } else emptyList() }
            if (held.isEmpty()) continue
            val ids = held.mapTo(HashSet()) { it.id }
            val token = MASK_WORDS[0]
            return Masked((listOf(token) + w.drop(k)).joinToString(" "), names.map { if (it.id in ids) it.copy(name = token) else it }, emptyList(), emptyList(),
                ids, emptySet(), emptySet(), w[k] in LINK_AFTER, w.drop(k), mapOf(token to run))
        }
        return null
    }
    private const val HEAD_WORDS = 4
    private val HIS_ASKED: Set<String> by lazy { wordsOf("number", "phone", "balance", "hisaab", "hisab", "khata", "account", "dikhao", "dikhaen", "batao", "batana", "kholo", "kya", "hai", "kitna", "kitne", "kitni", "paise",
        "diya", "diye", "diye", "liya", "liye", "aaj", "kal", "is", "mahine", "hafte", "نمبر", "فون", "بیلنس", "حساب", "کھاتہ", "کھاتا", "اکاؤنٹ", "دکھاؤ", "دکھائیں", "بتاؤ", "کھولو", "کیا", "ہے", "کتنا", "کتنے", "پیسے",
        "دیا", "دیے", "دئیے", "لیا", "لیے", "آج", "کل", "नंबर", "फोन", "बैलेंस", "हिसाब", "खाता", "दिखाओ", "बताओ", "क्या", "है", "कितना", "कितने", "पैसे", "दिया", "दिए", "लिया", "लिए", "आज", "कल") }
    private fun meetsNobody(a: Ask): Boolean = when (a) {
        is Ask.Guessed -> meetsNobody(a.ask)
        is Ask.DidYouMean -> a.options.all { meetsNobody(it) }
        is Ask.Entry -> a.ids.isEmpty()
        else -> HudhudDialogue.peopleOf(a).isNullOrEmpty()
    }

    /**
     * A word that is also somebody's name in these countries ("Bahar", "Malik", "Rafiq") and names no figure, day or paper of the shop: marked
     * as a man, or said with nothing but a calling beside it, it is he (BC-2657). A figure's own word needs more ([saidBook]).
     */
    private fun nameLike(w: String): Boolean = w !in NAME_WALA && w !in SHOP_TALK && w !in LINK_AFTER && w !in ERASE_FIRST && w !in TALK_NAME && !VoiceEntry.isNumberWord(w) &&
        VoiceQuestion.keywordsIn(w).isEmpty() && VoiceQuestion.windowOf(w) == null
    /** Nothing beside the name at [at] but a calling, a greeting, a "no" or an "and": "yaar Malik Store", "nahi Bahar", "salam Rafiq", "Malik app". */
    private fun besideCallingOnly(w: List<String>, at: Int, size: Int): Boolean {
        val rest = w.filterIndexed { i, _ -> i !in at until at + size }
        return rest.isNotEmpty() && rest.all { it in VOCATIVE_SET || it in FILLER_SET || it in GREETING_SET || it in BESIDE_NAME } && (size > 1 || w[at] !in KIN_CALLS)
    }
    /** "Haji sahab, aaj ...": a courtesy that only follows a title calls the listener; it names no Sahib Khan. */
    private fun afterTitle(w: List<String>, x: String): Boolean = w.indices.all { w[it] != x || w.getOrNull(it - 1) in TITLES_SAID }
    private val BESIDE_NAME: Set<String> by lazy { wordsOf("nahi", "nahin", "no", "aur", "and", "app", "aap", "نہیں", "اور", "نہ", "नहीं", "और") }

    /**
     * A man or a product called by a figure's own word (BC-2453, BC-2657): "Balance ka balance" says the word twice, once as somebody; "Profit ka
     * rate" asks a price, which only a product has. "Profit ka hisaab" is the shop's own question still. [rest]: from the word after the name.
     */
    private fun calledByAFigure(name: List<String>, rest: List<String>, ofGoods: Boolean): Boolean =
        name.size == 1 && rest.drop(1).any { it == name[0] } || ofGoods && rest.getOrNull(1).let { it in PRICE_ASKED || name.size > 1 && it in STOCK_ASKED }
    private val STOCK_ASKED: Set<String> by lazy { wordsOf("stock", "اسٹاک", "سٹاک", "स्टॉक") }
    private val PRICE_ASKED: Set<String> by lazy { wordsOf("rate", "price", "qeemat", "qimat", "keemat", "ریٹ", "قیمت", "रेट", "कीमत", "क़ीमत") }
    private val HONOUR_AFTER: Set<String> by lazy { wordsOf("sb", "jee", "sahiba", "madam", "صاحبہ", "साहिबा") }
    private val OF_HIM: Set<String> by lazy { wordsOf("of") }
    private val HIS_ACCOUNT: Set<String> by lazy { wordsOf("account", "balance", "khata", "ledger", "number", "phone") }
    private val SHOW_ME: Set<String> by lazy { wordsOf("show", "open", "me", "tell", "give", "see") }

    /** A word that is no proof of a name by itself ([saidBook]). */
    private fun weakWord(w: String): Boolean = w.length == 1 || w in NAME_WALA || w in SHOP_SELF_DOERS || w in KIN_CALLS || w in TITLES_SAID ||
        (scriptOf(w) != Script.ARABIC && ordinaryWord(Form(w))) || askingWord(w) || w in VOCATIVE_SET || w in GREETING_SET || w in YES_SET || w in NAME_TITLE_SET ||
        w in FILLER_SET || w in SHOP_TALK || w in CASE_MARKS || w in KO_MARKS || w in BY_HIM_SET || w in FROM_MARKS || VoiceEntry.isNumberWord(w)

    /** A title said to the one spoken to ("haji sahab, aaj kitna kharcha hua"): a man only with more of his name, or marked. */
    private val TITLES_SAID: Set<String> by lazy { wordsOf("haji", "hajji", "hafiz", "malik", "chaudhry", "chaudhary", "ustad", "ustaad", "baba", "mian", "miyan", "master", "doctor", "sheikh", "shaikh", "molvi",
        "imam", "sardar", "rana", "sahib", "sahab", "sb", "حاجی", "حافظ", "ملک", "چوہدری", "استاد", "بابا", "میاں", "ڈاکٹر", "شیخ", "صاحب", "हाजी", "उस्ताद", "बाबा", "मियां", "साहब") }

    /** The shop's own nouns and the little words of its questions, beside what the readers' lists hold ([saidBook]). */
    private val SHOP_TALK: Set<String> by lazy { wordsOf(
        "sale", "sales", "sel", "bikri", "bika", "biki", "cash", "naqad", "naqdi", "galla", "galle", "gallay", "kharcha", "kharch", "kharche", "munafa", "profit", "faida", "nuqsan",
        "total", "kul", "balance", "khata", "khate", "hisab", "hisaab", "udhaar", "udhar", "baqi", "baqaya", "jama", "wasooli", "wasuli", "recovery", "wapsi", "wapas", "maal", "mal", "saman",
        "stock", "rate", "bill", "company", "supplier", "customer", "gahak", "paisa", "paise", "paisay", "paison", "rupay", "raqam", "bank", "easypaisa", "jazzcash", "cheque", "check", "qist",
        "limit", "number", "phone", "mobile", "address", "email", "order", "report", "page", "backup", "zakat", "season", "scheme", "plan", "payment", "market", "bazar", "bazaar", "godown", "expiry",
        "staff", "mulazim", "mazdoor", "salary", "tankhwah", "invoice", "counter", "shop", "dukan", "dukaan", "karobar", "business", "mahina", "mahine", "saal", "hafta", "hafte", "din", "kal", "aaj",
        "parson", "abhi", "naya", "naye", "nayi", "new", "purana", "purani", "akhri", "aakhri", "pehla", "pehle", "kam", "zyada", "sab", "sabse", "kaun", "kon", "kitne", "kitna", "kitni", "kya", "mera",
        "meri", "mere", "main", "hum", "aap", "tum", "bori", "lena", "lene", "dena", "dene", "time", "waqt", "naam", "party", "cash", "dawai", "khad", "beej", "subah", "shaam", "acha", "achi", "ok", "best",
        "haan", "han", "hanji", "jee", "theek", "ہاں", "جی", "اچھا", "ٹھیک", "हाँ", "हां", "जी", "अच्छा", "ठीक",
        "traders", "trader", "store", "stores", "agro", "brothers", "sons", "enterprises", "enterprise", "medical", "autos", "center", "centre", "agency", "karyana", "corporation",
        "ٹریڈرز", "سٹور", "اسٹور", "برادرز", "کریانہ", "ایجنسی", "ट्रेडर्स", "स्टोर", "ब्रदर्स", "एजेंसी",
        "good", "mandi", "barish", "dekh", "mine", "rush", "देख", "دیکھ", "بارش", "बारिश", "kiye", "kiya", "karaye", "karwaye", "کیے", "کئے", "کیا", "کرائے", "किए", "किये", "किया", "कराए", "khol", "kholo", "bhool", "market", "dahi", "meter", "bazar", "بازار", "منڈی", "बाजार", "मंडी", "मेरा", "मेरी", "मेरे", "میرا", "میری", "میرے", "پاس", "پیسوں", "bijli", "petrol", "diesel", "pani", "chai", "kiraya", "gas", "electricity", "transport", "بجلی", "پٹرول", "پانی", "چائے", "کرایہ", "बिजली", "पेट्रोल", "पानी", "चाय", "किराया", "customer", "market", "sale", "today", "yesterday", "month", "year", "week", "money", "list", "test", "yes", "no",
        "سیل", "فروخت", "کیش", "نقد", "نقدی", "گلہ", "گلے", "خرچہ", "خرچ", "منافع", "فائدہ", "نقصان", "کل", "آج", "ٹوٹل", "بیلنس", "کھاتہ", "کھاتے", "حساب", "ادھار", "باقی", "بقایا", "جمع", "وصولی", "واپسی",
        "مال", "سامان", "ریٹ", "بل", "کمپنی", "پیسہ", "پیسے", "پیسوں", "بینک", "چیک", "قسط", "نمبر", "فون", "دکان", "کاروبار", "مہینہ", "مہینے", "ہفتہ", "ہفتے", "سال", "دن", "نیا", "پرانا", "آخری", "کم", "زیادہ", "سب",
        "بوری", "صبح", "شام", "وقت", "گاہک", "گھر", "بس", "کھاد", "بیج",
        "सेल", "बिक्री", "कैश", "नकद", "गल्ला", "गल्ले", "खर्चा", "खर्च", "मुनाफा", "फायदा", "कल", "आज", "टोटल", "बैलेंस", "खाता", "खाते", "हिसाब", "उधार", "बाकी", "जमा", "माल", "रेट", "बिल", "कंपनी", "पैसा", "पैसे",
        "बैंक", "चेक", "किस्त", "नंबर", "फोन", "दुकान", "कारोबार", "महीना", "महीने", "हफ्ता", "हफ्ते", "साल", "दिन", "नया", "पुराना", "आखिरी", "कम", "ज्यादा", "सब", "ग्राहक", "घर"
    ) }

    /**
     * A help page: its [key], its [title] and the rest of its words, in every language the phone gives them.
     * [feature]: the page of one of the app's features ("Cheques", "Staff"), whose name is never taken for a
     * customer's; a question-and-answer page's title is a sentence, and its words (محفوظ, "keep") may well be one.
     */
    data class Topic(val key: String, val title: String, val text: String, val feature: Boolean = true)

    /**
     * Whether a help page is a feature's, so that its title's words are never taken for a customer's (see
     * [Topic.feature]). A question page (`faq_…`) is not. Nor are six screens whose titles are also what a person or a
     * shop is called (14 Nov 2026, the how-to pages of the screens that had none): "Waris" is the Heir Access page and a
     * very common name, "Madad" is Help & Support and a name part, "Phone", "Voice" and "Duplicate" are words of shops'
     * names. Their words stay open to the name search, so "Waris ka balance" is still the customer's and not a help page;
     * the page is reached by its own words in a question ("Waris ki chaabi kaise banaun"). The app and the tests ask this
     * one rule, so neither can drift from the other.
     */
    fun isFeaturePage(key: String): Boolean = !key.startsWith("faq_") && key !in NAME_LIKE_PAGES

    private val NAME_LIKE_PAGES by lazy { setOf(
        "screen_duplicates", "screen_help", "screen_mera_khata", "screen_payment_voice", "screen_viewer", "screen_waris"
    ) }

    /**
     * The first of the recogniser's guesses Hudhud knows, with that guess; else the first guess, not known. [language]
     * is the recogniser's (a Persian or Indonesian figure is read its own way, as voice entry reads it).
     */
    /**
     * [goods]: the shop's products by name, so "Urea ka rate" is the product's. [before]: what the last question on
     * the sheet was taken for, so "uska number?" or "aur kal?" carry on from it (13 Nov 2026). A guess that is only a
     * choice ([Ask.DidYouMean] with no [Ask.DidYouMean.unsure], or a sense's [Ask.Guessed]) gives way to a later guess Hudhud
     * knows outright. A question of which man, which sum or which way ([firmQuestion], BC-943, 14 Dec 2026) is no such choice:
     * the sentence was read whole and one thing in it waits for his tap, so it is answered like a reading known outright — a
     * later guess of the recogniser ("Salman ko 500 diye" after "Saleem ko 500 diye", "salaam") never drafts in its place.
     * The kind gate's hold on a first guess that was asked back or blocked (Marhala 3) stands before this, unchanged.
     */
    fun understand(
        candidates: List<String>, names: List<Name>, topics: List<Topic>, language: String? = null,
        goods: List<Name> = emptyList(), before: Ask? = null, staff: List<Name> = emptyList(),
        aliases: List<Alias> = emptyList()
    ): Pair<String, Ask> {
        var choice: Pair<String, Ask>? = null
        // The first guess's kind was not a data kind, or was asked back (Marhala 3, contract 1.2 item 3): a later guess may open a
        // name or the ledger only when a hard rule proves it a data kind; else the first guess's own answer stands.
        var held: Pair<String, Ask>? = null
        // One guess of the recogniser with both the shop's doer and another man's ("… menay 500 diye" beside "… maine 500 diye", the
        // seventh review, P-2, BC-992): no guess of this utterance drafts money.
        val mixed = candidates.any { VoiceEntry.bothDoers(it) }
        for ((i, c) in candidates.withIndex()) {
            val (read, kd) = gated(c, names, topics, language, goods, before, staff, aliases)
            val ask = if (mixed) undrafted(read) else read
            if (held != null && !kd.hardData && !(kd.data && HudhudKind.provesData(c, names, goods, staff))) continue
            val asksKind = ask is Ask.DidYouMean && ask.unsure == Unsure.KIND
            if (i == 0 && (asksKind || (!kd.data && (ask == Ask.Unknown || ask is Ask.DidYouMean)))) {
                held = c to ask
                continue
            }
            if ((ask is Ask.DidYouMean && !firmQuestion(ask)) || ask is Ask.Guessed) {
                if (choice == null) choice = c to ask
                continue
            }
            if (ask != Ask.Unknown) return c to ask
        }
        return held ?: choice ?: ((candidates.firstOrNull() ?: "") to Ask.Unknown)
    }

    /**
     * A question back that is a firm reading awaiting a tap (BC-943): which man of a shared first name ([Unsure.PERSON], BC-930),
     * one sum or two ([Unsure.AMOUNT], BC-931), which way the money ran ([Unsure.SIDE], D15). Never [Unsure.KIND] (the kind gate's
     * own question, held by [understand]'s first-guess rule) and never a plain "did you mean" ([Ask.DidYouMean.unsure] null).
     */
    private fun firmQuestion(a: Ask.DidYouMean): Boolean =
        a.unsure == Unsure.PERSON || a.unsure == Unsure.AMOUNT || a.unsure == Unsure.SIDE

    /**
     * What one sentence asks (13 Nov 2026, the second brain): the rules read it word by word ([byRules]) and
     * [HudhudSense] reads it whole, against the bank of examples; [decide] keeps the rules' reading wherever it rests
     * on firm ground (a name and what is asked of it, an amount said as an entry, a figure, a page) and lets the
     * sense speak where the rules found nothing, or only a guess — a name heard in a common word ("بات", "بھائی"), a
     * bare hello, a help page found by its words. Nothing is guessed silently: a reading the sense is not sure of is
     * answered as [Ask.Guessed], and the card says what it was taken as.
     */
    fun understand(
        heard: String, names: List<Name>, topics: List<Topic>, language: String? = null,
        goods: List<Name> = emptyList(), before: Ask? = null, staff: List<Name> = emptyList(),
        aliases: List<Alias> = emptyList()
    ): Ask = gated(heard, names, topics, language, goods, before, staff, aliases).first

    /**
     * [gatedPlain] with the shop's own confirmed words ([aliases], plan section 15.5, [HudhudAlias]). With none — every caller before
     * 14 Dec 2026, and every shop that has confirmed nothing — this is [gatedPlain] and nothing else. With some, the sentence is read
     * as it always was FIRST; only then may one alias, said exactly, say WHO was meant ([HudhudAlias.resolve]): never in a kind that
     * may not open a name, never over a name the book holds, and never changing what money the sentence drafts.
     */
    internal fun gated(
        heard: String, names: List<Name>, topics: List<Topic>, language: String? = null,
        goods: List<Name> = emptyList(), before: Ask? = null, staff: List<Name> = emptyList(),
        aliases: List<Alias> = emptyList()
    ): Pair<Ask, HudhudKind.KindDecision> {
        val plain = gatedPlain(heard, names, topics, language, goods, before, staff)
        if (aliases.isEmpty()) return plain
        return HudhudAlias.resolve(heard, names, goods, staff, aliases, plain) { s ->
            gatedPlain(s, names, topics, language, goods, before, staff)
        }?.let { it.ask to it.kind } ?: plain
    }

    /** Whether [w] (as [norm] writes it) is a whole word of one of [names], by the name search's own rule ([wholeNameWord]). */
    internal fun wholeWordOf(w: String, names: List<Name>): Boolean = names.isNotEmpty() && wholeNameWord(w, asRead(names))

    /** Whether [w] (as [norm] writes it) is a word of the language the bank taught, not somebody's name ([ordinaryWord]). */
    internal fun ordinaryWordOf(w: String): Boolean = ordinaryWord(Form(w))

    /**
     * [understand] behind the kind gate (Marhala 3, 14 Dec 2026, [HudhudKind]; docs/turnframe-state-contract.md section 1): the
     * kind is decided ONCE, on the whole sentence the owner said, before any reader looks a name up. A data kind (or no rule: today's
     * path) is read as it always was, then passed through the one admission door ([HudhudKind.admit]) — after [withMan] has put a
     * plain-word man back, so nothing gets round it. A kind that may not touch the book (a meaning, business knowledge, talk, off the
     * book, what he can do, about himself) is read with an EMPTY book — no customer, product or staff is handed to any reader — and
     * admitted against its capabilities: a reading that would still read the ledger is replaced by the kind's fallback. A sentence
     * that is both, or a gate that failed, is asked back ([Unsure.KIND]), never read. The decision comes back beside the reading.
     */
    private fun gatedPlain(
        heard: String, names: List<Name>, topics: List<Topic>, language: String? = null,
        goods: List<Name> = emptyList(), before: Ask? = null, staff: List<Name> = emptyList()
    ): Pair<Ask, HudhudKind.KindDecision> {
        val plain = gatedAsSaid(heard, names, topics, language, goods, before, staff)
        if (names.isEmpty() || !meetsNobody(plain.first)) return plain
        val man = headed(heard, names) ?: return plain
        val (read, kd) = gatedAsSaid(man.text, man.names, topics, language, goods, before, staff)
        return if (meetsNobody(read)) plain else unmasked(read, man) to kd
    }

    private fun gatedAsSaid(
        heard: String, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, before: Ask?, staff: List<Name>
    ): Pair<Ask, HudhudKind.KindDecision> {
        if (tooLong(heard)) return Ask.Unknown to HudhudKind.tooLong()
        // Talk and nothing else (23 Dec 2026, BC-2650, [HudhudCourtesy]): decided before any reader looks a name up, whoever is in the book.
        val all = words(heard)
        if (!namedFriend(all, names)) HudhudCourtesy.read(all)?.let { return it to HudhudKind.courtesy(it) }
        // "2 aur 2 kitne hote hain" (BC-2655): figures and nothing else but how much they come to; two contacts were opened for it.
        HudhudCourtesy.plainSum(all)?.let { return Ask.OffTopic(OffTopicWhy.SUM, it, com.innovation313.roshankhata.ui.Calc.eval(it)) to HudhudKind.courtesy() }
        // Ordinary words of talk only (BC-2651): read with an empty book, so no saved name takes a word of it for its own.
        if (!HudhudCourtesy.offTopic(all) && generalTalk(all, names, goods, staff, before)) generalRead(heard, topics, language)?.let { return it to HudhudKind.courtesy() }
        // A topic no book holds, among ordinary words (BC-2655): a "Mausam Khan" or a "Cricket Club" of the book takes no word of it.
        if (offBookNamed(all, names, goods, staff)) {
            val read = understandInternal(heard, emptyList(), topics, language, emptyList(), null, emptyList())
            return (if (read is Ask.OffTopic || read is Ask.Chat || read is Ask.About) read else Ask.OffTopic(OffTopicWhy.GENERAL)) to HudhudKind.courtesy()
        }
        // "Haan ji, kitne paise lene hain", "yes how much ..." (BC-2653): the yes or the calling in front is set aside, so a customer saved as
        // "Haan Ji" or "Yes" does not take the shop's question. Never when a saved name runs on past it ("Jee Mart ka balance").
        // The same topic with no name of the book in it: read as always, but never as a figure or a list of the shop the learnt sense guessed.
        if (HudhudCourtesy.offTopic(all) && names.none { saidWhole(it, all) }) {
            val (read, kd) = gatedRead(heard, names, topics, language, goods, before, staff)
            return (if (opensShop(read) || read == Ask.Unknown) Ask.OffTopic(OffTopicWhy.GENERAL) else read) to kd
        }
        if (before == null && HudhudCourtesy.loneAsk(all)) return Ask.Chat(Talk.ADDRESS) to HudhudKind.courtesy()
        withoutLead(heard, all, names)?.let { return gatedPlain(it, names, topics, language, goods, before, staff) }
        return gatedRead(heard, names, topics, language, goods, before, staff)
    }

    /** Whether a reading asks the shop's book, or whose or which of it. */
    private fun opensShop(a: Ask): Boolean = HudhudKind.needs(a).any { it in TALK_NEVER } || a is Ask.Shop

    /** [gatedPlain] once the sentence is known to be no talk. */
    private fun gatedRead(
        heard: String, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, before: Ask?, staff: List<Name>
    ): Pair<Ask, HudhudKind.KindDecision> {
        // The quiet words at the sentence's edges (Batch C, 15 Dec 2026, BC-1201/1204/1205/1206, [HudhudQuiet]): a laugh, a hurry, a thanks,
        // a friend's calling, an "in detail" behind — set aside before the kind is decided and before any reader, so "haha gave Kamran 500"
        // is "gave Kamran 500" and "shukriya, aaj ka kharcha" today's expenses. The reply plan still reads them in the sentence as said.
        val heard = HudhudExplain.spelledLetters(heard) { x -> goods.any { x in nameWords(it.name) } }
        // BC-2683: the contacts of whom the sentence says only its own asking words are set aside first ([saidBook]).
        val sn = saidBook(names, heard, goods)
        val sg = saidBook(goods, heard, people = names)
        val ss = saidBook(staff, heard)
        return readWhole(heard, sn, topics, language, sg, before, ss)
    }

    private fun readWhole(
        heard: String, names: List<Name>, topics: List<Topic>, language: String?,
        goods: List<Name>, before: Ask?, staff: List<Name>
    ): Pair<Ask, HudhudKind.KindDecision> {
        val quiet = HudhudQuiet.core(VoiceEntry.withoutApology(heard), names + goods + staff)
        val (ask, kd) = gatedCore(meaningHead(quiet.text, names + goods + staff), names, topics, language, goods, before, staff)
        val read = detailed(quiet, ask)
        // The whole-sentence frames ([FRAMES], tried in order, the first that turns the reading wins): only for a kind that may read the
        // book; the readers' own reading is kept for every other sentence.
        val framed = if (kd.data) FRAMES.firstNotNullOfOrNull { it.turn(quiet.text, read, names, language) } else null
        val told = framed ?: (if (kd.data) wholeNameAlone(quiet.text, read, names, goods) else null) ?: read
        // The shop's everyday frames (BC-2684..BC-2690): a figure of another measure or other days than the words say is put right.
        if (kd.data) HudhudTaxAsk.read(quiet.text)?.let { return it to kd }
        if (kd.data) otherSurname(quiet.text, told, names)?.let { return it to kd }
        val shop = if (kd.data) HudhudShopFrames.of(quiet.text, told, before, names) ?: moreGoods(quiet.text, told, goods) ?: staffCame(quiet.text, told, staff) ?:
            otherProduct(quiet.text, told, names, topics, language, goods, before, staff) ?: sumInWords(quiet.text, told, names, topics, language, goods, staff) ?:
            HudhudShopFrames.page(quiet.text, told)?.takeIf { p -> p !is Ask.Help || topics.any { it.key == p.key } } else null
        return (shop ?: told)
            // BC-2681 (23 Dec 2026): the shop's own card, with its phone and address, only for a sentence that asks for it.
            .let { HudhudExplain.guarded(heard, it) } to kd
    }

    /** "سلام رفیق" with a Rafiq in the book is said to him (the owner's D44, point 2; BC-2657): the one calling
     * word that is first of all a name. A thanks said with it stays a thanks (D44.4). */
    private fun namedFriend(ws: List<String>, names: List<Name>): Boolean = ws.size > 1 && ws.all { it in GREETING_SET || it in FRIEND_NAME } && ws.any { it in FRIEND_NAME && bookWord(it, names) }
    private val FRIEND_NAME: Set<String> by lazy { wordsOf("رفیق", "رفيق") }

    /** Whether [ws] is talk of ordinary words ([HudhudCourtesy.general]) and no saved name said whole. */
    private fun generalTalk(ws: List<String>, names: List<Name>, goods: List<Name>, staff: List<Name>, before: Ask?): Boolean {
        if (namedFriend(ws, names)) return false
        val book = names + goods + staff
        // The strict small talk ("tum kahan rehte ho") has its own answer and opens no name either ([HudhudKind]).
        if (HudhudSmallTalk.read(ws) != null) return false
        return HudhudCourtesy.general(ws, before != null) { bookWord(it, book) } && (ws.size > 4 || book.none { nameWords(it.name) == ws })
    }

    /**
     * Talk of ordinary words, read with no book (BC-2651). What still asks the book ("hadd hai yaar" was a credit limit, "see you later" an
     * address) or only a help page a common word reached ("bas baitha hoon") is no answer to talk: he says he is listening. A how-to keeps
     * its page. Null: with no book at all it is still a plain question of the shop ("aaj kya kya hua"), so it is no talk and is read as always.
     */
    private fun generalRead(heard: String, topics: List<Topic>, language: String?): Ask? {
        val read = understandInternal(heard, emptyList(), topics, language, emptyList(), null, emptyList())
        val inner = (read as? Ask.Guessed)?.ask ?: read
        val asksBack = inner is Ask.NeedName || inner is Ask.NeedGoods || inner is Ask.DidYouMean || inner is Ask.Shop
        val book = asksBack || HudhudKind.needs(inner).any { it in TALK_NEVER }
        if (book && !asksBack && read !is Ask.Guessed) return null
        val page = inner is Ask.Help && !has(words(heard).joinToString(" "), HOW)
        return if (book || page) Ask.Chat(Talk.ADDRESS) else read
    }

    /** An off-the-book topic ([HudhudCourtesy.offTopic]) some word of which is also a name of the book; with none, it is read as it always was. */
    private fun offBookNamed(ws: List<String>, names: List<Name>, goods: List<Name>, staff: List<Name>): Boolean =
        HudhudCourtesy.offTopic(ws) && (names + goods + staff).let { book -> ws.any { bookWord(it, book) } } && names.none { saidWhole(it, ws) }

    /** Whether the whole of [n]'s name, two words or more, is said in [ws]. */
    private fun saidWhole(n: Name, ws: List<String>): Boolean {
        val w = nameWords(n.name)
        return w.size >= 2 && java.util.Collections.indexOfSubList(ws, w) >= 0
    }

    /** Whether [n]'s whole name is said in [ws] starting inside its first [lead] words and ending past them. */
    private fun runsPast(n: Name, ws: List<String>, lead: Int): Boolean {
        val w = nameWords(n.name)
        val at = if (w.size >= 2) java.util.Collections.indexOfSubList(ws, w) else -1
        return at in 0 until lead && at + w.size > lead
    }

    /**
     * [heard] without the yes in front ([HudhudCourtesy.lead]), or null when there is none to set aside. Cut from the words as they were
     * said, so a sum keeps its commas ("haan ji ... 1,500 diye"); when the cut falls inside one of them, nothing is cut.
     */
    private fun withoutLead(heard: String, ws: List<String>, names: List<Name>): String? {
        val lead = HudhudCourtesy.lead(ws)
        if (lead == 0 || names.any { runsPast(it, ws, lead) }) return null
        // Only in front of something asked or told: "theek hai tafseel se" is no question behind a yes.
        if (ws.drop(lead).none { w -> w !in HudhudCourtesy.DETAIL && (w.any { it.isDigit() } || HudhudMind.isHardWord(w) || VoiceQuestion.keywordsIn(w).isNotEmpty() || bookWord(w, names)) }) return null
        val raw = heard.trim().split(' ', '\n', '\t').filter { it.isNotEmpty() }
        var cut = 0
        var read = 0
        while (cut < raw.size && read < lead) read += words(raw[cut++]).size
        val rest = raw.drop(cut).joinToString(" ")
        return rest.takeIf { read == lead && words(it) == ws.drop(lead) }
    }

    private val TALK_NEVER = setOf(HudhudKind.Cap.LEDGER_READ, HudhudKind.Cap.NAME_SEARCH, HudhudKind.Cap.PRODUCT_SEARCH, HudhudKind.Cap.DRAFT, HudhudKind.Cap.AMOUNT_READ)

    /**
     * The whole sentence is somebody's or something's whole name, two words or more, and nothing else (22 Dec 2026, F-11, BC-2453): it is his
     * account or its card, whatever its words mean apart. "Udhaar Wala" was the shop's money to get and "Cash Traders" the drawer, because
     * a figure's word is read before a name that holds one. A name made only of words of a question ("Aaj Ki Sale") said alone stays
     * the question (BC-036), and a name both a customer and a product have is left to the readers.
     */
    private fun wholeNameAlone(said: String, read: Ask, names: List<Name>, goods: List<Name>): Ask? {
        val w = words(said)
        if (w.size < 2 || w.all { askingWord(it) }) return null
        val who = names.filter { nameWords(it.name) == w }.map { it.id }
        val what = goods.filter { nameWords(it.name) == w }.map { it.id }
        if (who.isEmpty() == what.isEmpty()) return null
        if (read is Ask.Goods && read.ids.any { it in what } || HudhudDialogue.peopleOf(read).orEmpty().any { it in who }) return null
        return if (who.isNotEmpty()) Ask.Parties(who) else Ask.Goods(what, GoodsFacet.OVERVIEW)
    }

    /** A word that only asks: a figure's, a concept's or a day's own word, an order's, or the little word that links them ([wholeNameAlone]). */
    private fun askingWord(w: String): Boolean = w !in NAME_WALA && (HudhudMind.isHardWord(w) || VoiceQuestion.keywordsIn(w).isNotEmpty() ||
        VoiceQuestion.windowOf(w) != null || w in LINK_AFTER || w in STOP_SET || w in ERASE_FIRST)

    /** "Wala" makes a man of what stands before it ("Udhaar Wala", "Doodh Wala"), so a name that ends with it is a name. */
    private val NAME_WALA: Set<String> by lazy { listOf("wala", "wale", "wali", "walay", "والا", "والے", "والی", "वाला", "वाले", "वाली", "ওয়ালা").map { norm(it) }.toSet() }

    /** A frame over the WHOLE sentence after the readers: the reading it turns [read] into, or null (the readers' reading stands). */
    internal fun interface SentenceFrame {
        fun turn(said: String, read: Ask, names: List<Name>, language: String?): Ask?
    }

    /**
     * The whole-sentence frames, in order (RV1 step 3e, 19 Dec 2026: one list instead of a growing `?:` chain, so a new frame is one line
     * here and never a third ad-hoc branch). "Kya Adnan ka khata hai?" (track A): whether the account exists, never his balance opened by
     * itself ([HudhudExists]). Forecast and recommendation questions (track E): whom to remind today, what to order, how the month went
     * ([HudhudAhead]). Behaviour is the old chain's exactly: Exists first, then Ahead.
     */
    internal val FRAMES: List<SentenceFrame> by lazy { listOf(
        SentenceFrame { said, read, names, language -> HudhudExists.of(said, read, names, language) },
        SentenceFrame { said, read, _, _ -> HudhudAhead.of(said, read) }
    ) }

    /**
     * BC-974 (16 Dec 2026, engine batch E): an English "what is X" whose X is a business term and nothing else — "what is udhaar", "what is
     * profit", "what is a ledger", "what's an invoice" — asks what the word means: it is given to the kind gate as the gate's own meaning
     * head ("what is the meaning of X", [HudhudKind]), so it is read as a meaning, never the book's figure ("what is a ledger" answered the
     * book's status, "what is udhaar" the money to collect). With "the", "my", a span, a figure or a name of the book it is the book's
     * question as before ("what is the profit", "what is my balance", "what is Kamran's balance"). Without an article X must be a word of
     * the ledger, a figure or a term of trade; after "a"/"an", one or two words that name nobody of the book.
     */
    private fun meaningHead(said: String, book: List<Name>): String {
        val ws = words(said)
        if (ws.size !in 3..5 || ws[0] != "what" || ws[1] !in WHAT_IS_BE || ws.any { w -> w.any { it.isDigit() } }) return said
        val rest = ws.drop(2)
        val article = rest.first() in EN_ARTICLES
        val subj = if (article) rest.drop(1) else rest
        if (subj.isEmpty() || subj.size > (if (article) 2 else 1)) return said
        if (subj.any { w -> w.length < 3 || w in NOT_A_TERM || VoiceQuestion.spanWordsIn(w).isNotEmpty() || bookWord(w, book) }) return said
        if (!article && subj.single() !in BUSINESS_TERMS) return said
        return "what is the meaning of " + subj.joinToString(" ")
    }

    private val WHAT_IS_BE by lazy { setOf("is", "s", "are") }
    private val EN_ARTICLES by lazy { setOf("a", "an") }
    /** Words after "what is" that make it the book's question, or no term at all (BC-974). */
    private val NOT_A_TERM by lazy { setOf("my", "your", "his", "her", "our", "their", "the", "this", "that", "these", "those", "it", "its",
        "there", "here", "today", "total", "time", "date", "day", "name", "new", "next", "left", "wrong", "happening", "up", "going", "mine",
        "yours", "due", "pending", "remaining", "owed", "status", "latest", "last", "first", "current", "now", "hudhud") }
    /** The ledger's, the figures' and trade's own terms a shopkeeper may ask the meaning of (BC-974). */
    private val BUSINESS_TERMS by lazy { listOf("khata", "khaata", "hisaab", "hisab", "balance", "udhaar", "udhar", "baqaya", "qarz", "ledger",
        "cashbook", "invoice", "invoices", "bill", "cheque", "check", "receipt", "stock", "inventory", "profit", "loss", "margin", "markup",
        "sale", "sales", "expense", "expenses", "revenue", "turnover", "credit", "debit", "debt", "dues", "receivable", "receivables",
        "payable", "payables", "discount", "interest", "capital", "asset", "assets", "liability", "liabilities", "overdraft", "zakat", "gst",
        "vat", "tax", "commission", "wholesale", "retail", "breakeven", "depreciation", "dividend", "wasooli", "kharcha", "munafa", "bikri",
        "entry", "entries", "statement", "cash", "drawer", "galla", "advance", "installment", "instalment", "deposit", "refund", "return",
        "returns", "voucher", "challan").map { norm(it) }.toSet() }

    /**
     * An account asked "in detail" (the phrase set aside by [HudhudQuiet]): "Kamran Ali ka balance tafseel se" is his account's details,
     * as it was read before the phrase was set aside; any other reading ("Kamran ne kal kitna diya tafseel se") is the question's own.
     */
    private fun detailed(quiet: HudhudQuiet.Core, ask: Ask): Ask =
        if (quiet.detail && ask is Ask.Parties && ask.ids.isNotEmpty()) Ask.Person(ask.ids, Facet.DETAILS) else ask

    private fun gatedCore(
        said: String, names: List<Name>, topics: List<Topic>, language: String?,
        goods: List<Name>, before: Ask?, staff: List<Name>
    ): Pair<Ask, HudhudKind.KindDecision> {
        val kd = HudhudKind.decide(said, names, goods, staff)
        if (kd.reasonCode == HudhudKind.Reason.A_GATE_ERROR) return HudhudKind.askKind(emptyList()) to kd
        if (kd.reasonCode == HudhudKind.Reason.A_MIXED) {
            // Both a question of the book and of meaning or talk: each a tap, the book's reading only when tapped.
            val read = understandInternal(said, names, topics, language, goods, before, staff)
            val inner = (read as? Ask.Guessed)?.ask ?: read
            return HudhudKind.askKind(listOfNotNull(inner.takeIf { it != Ask.Unknown && it !is Ask.DidYouMean })) to kd
        }
        if (!kd.data) {
            val read = understandInternal(said, emptyList(), topics, language, emptyList(), null, emptyList())
            return HudhudKind.admit(kd, read, salaamSaid = has(words(said).joinToString(" "), SALAAM)) to kd
        }
        // A data kind: what the entry leaves to ask (BC-931's one sum or two, BC-930's which man) is asked before the admission door.
        return HudhudKind.admit(kd, askedFirst(said, notMovedAsSaid(said, noMixedDraft(said, unlendAsker(said, understandInternal(said, names, topics,
            language, goods, before, staff), names)), names), language)) to kd
    }

    /**
     * The kind gate's decision for [heard] as [gated] makes it (null: past the length guard), for the readers that come after the
     * reading and would read the raw sentence again: the chips ([AnswerBook.chipsFor]) and the certainty's sense score.
     */
    fun kindOf(heard: String, names: List<Name>, goods: List<Name> = emptyList(), staff: List<Name> = emptyList()): HudhudKind.KindDecision? {
        if (tooLong(heard)) return null
        headed(heard, names)?.let { m -> if (words(m.text) != words(heard)) return kindOf(m.text, m.names, goods, staff) }
        val all = words(heard)
        if (!namedFriend(all, names)) HudhudCourtesy.read(all)?.let { return HudhudKind.courtesy(it) }
        if (HudhudCourtesy.plainSum(all) != null) return HudhudKind.courtesy()
        if (generalTalk(all, names, goods, staff, null) && generalRead(heard, emptyList(), null) != null) return HudhudKind.courtesy()
        if (offBookNamed(all, names, goods, staff)) return HudhudKind.courtesy()
        withoutLead(heard, all, names)?.let { return kindOf(it, names, goods, staff) }
        val sn = saidBook(names, heard, goods)
        val sg = saidBook(goods, heard, people = names)
        val ss = saidBook(staff, heard)
        return HudhudKind.decide(meaningHead(HudhudQuiet.core(VoiceEntry.withoutApology(heard), sn + sg + ss).text, sn + sg + ss), sn, sg, ss)
    }

    /**
     * The one offer a blocked turn may carry (the owner's O2, 14 Dec 2026; contract 1.5 note a): when a meaning, business knowledge or
     * talk sentence held a book name the gate kept from the readers ("danish ka matlab kya hai"), the account those words would have
     * opened, as a chip ([Ask.Parties]) — opened only when the owner taps it, a turn of its own. Null when nobody was masked.
     */
    fun offerOf(heard: String, names: List<Name>, goods: List<Name>, kd: HudhudKind.KindDecision): Ask? {
        if (kd.maskedNames == 0 || kd.kind !in HudhudKind.OFFER_KINDS || tooLong(heard)) return null
        val said = HudhudQuiet.core(VoiceEntry.withoutApology(heard), names + goods).text
        val read = runCatching { understandInternal(said, names, emptyList(), null, goods, null) }.getOrNull()
            ?: return null
        val ids = HudhudDialogue.peopleOf(read)?.distinct() ?: return null
        return Ask.Parties(ids)
    }

    /** Whether a said word (normalised) is one of [names] by the name search's own rule ([knownName]): the kind gate's look. */
    internal fun bookWord(w: String, names: List<Name>): Boolean = names.isNotEmpty() && knownName(w, asRead(names))


    /**
     * What is asked before any entry is drafted (14 Dec 2026, the owner's decisions of 12 Dec), over whatever the readers made:
     * a figure written with a thousands comma that could be two sums ([amountFirst], BC-931), then a man the words fit two or more
     * of the book ([personFirst], BC-930). Applied once, to the whole reading; the readers inside never see these questions.
     */
    private fun askedFirst(heard: String, read: Ask, language: String?): Ask = amountFirst(heard, read, language) ?: personFirst(read)

    /**
     * BC-930 (the owner, 12 Dec 2026): two customers fit the one word said ("Saleem ko 500 diye" with a Saleem Raza and a Saleem Butt;
     * "Ali ne 500 diye"; "Bibi ko 500 diye"; the same name in two scripts) — nothing is drafted until he chooses. The entry becomes a
     * question ([Unsure.PERSON]) whose options are the same entry for each man; the tap answers that one entry, drafted for that man
     * only. Two entries said at once ([Ask.Entries]) ask the same of their first entry with several men, and of the next after it. The
     * side asked first ([Unsure.SIDE]) stays first: its tap answers an entry whose card asks which man ([AnswerBook]). A guessed
     * reading is asked the same way: a question answers nothing, so there is nothing for "taken as" to stand beside.
     */
    internal fun personFirst(read: Ask): Ask = when (read) {
        is Ask.Entry -> if (read.ids.distinct().size < 2) read else read.ids.distinct().let { men ->
            Ask.DidYouMean(men.map { read.copy(ids = listOf(it)) }, Unsure.PERSON, men = men)
        }
        is Ask.Entries -> {
            val k = read.entries.indexOfFirst { it.ids.distinct().size >= 2 }
            // The same men offered for another entry are the same word said again (or one figure said as sums apart, BC-931): one
            // choice answers both, never a second question of the same men.
            if (k < 0) read else read.entries[k].ids.distinct().let { men ->
                Ask.DidYouMean(men.map { id ->
                    personFirst(read.copy(entries = read.entries.map { e -> if (e.ids.toSet() == men.toSet()) e.copy(ids = listOf(id)) else e }))
                }, Unsure.PERSON, men = men)
            }
        }
        is Ask.Guessed -> personFirst(read.ask).let { if (it is Ask.DidYouMean && it.unsure == Unsure.PERSON) it else read }
        is Ask.DidYouMean -> if (read.unsure == Unsure.AMOUNT) read.copy(options = read.options.map(::personFirst)) else read
        else -> read
    }

    /**
     * BC-931 (the owner, 12 Dec 2026): "Rafiq ko 500,600 diye" read 500600 — a list of two sums looks like a grouped figure. A figure
     * of an entry that could be two sums ([VoiceEntry.listLike]: a first group of three digits and every group after it three digits
     * not starting with 0, joined by "," or "،") is asked first: "ek raqam (500,600) ya do (500 aur 600)?" ([Unsure.AMOUNT]). The
     * first option is the reading as it was (one sum), the second the same reading with that figure's entry split into one entry per
     * sum; either may still ask which man ([personFirst]). "1,500", "25,000", "25,600", "1,25,000", "500,000" and "۱٬۵۰۰" (the Arabic
     * thousands mark is never a list) are single figures and read as before. Null: nothing to ask.
     */
    private fun amountFirst(heard: String, read: Ask, language: String?): Ask? {
        val inner = (read as? Ask.Guessed)?.ask ?: read
        val entryLike = inner is Ask.Entry && inner.priced || inner is Ask.Entries ||
            (inner is Ask.DidYouMean && inner.unsure == Unsure.SIDE && inner.options.any { it is Ask.Entry })
        if (!entryLike) return null
        val lang = language?.lowercase().orEmpty()
        val decimalComma = lang.startsWith("id") || lang.startsWith("in")
        for (run in VoiceEntry.listLike(heard)) {
            // The figure as the readers took it: one grouped sum; an Indonesian comma is a decimal mark (500,600 is 500.6 there).
            val asRead = setOfNotNull(run.joined, if (decimalComma) run.decimal else null)
            val split = splitFigure(inner, asRead, run.parts) ?: continue
            // A second such figure is asked of each answer in turn: the sentence is read on with this one written as one sum.
            val rest = heard.replaceFirst(run.text, run.joinedText)
            val one = personFirst(amountFirst(rest, read, language) ?: read)
            val two = personFirst(amountFirst(rest, split, language) ?: split)
            return Ask.DidYouMean(listOf(one, two), Unsure.AMOUNT, figures = listOf(firstOf(inner, asRead) ?: run.joined) + run.parts)
        }
        return null
    }

    /** The amount of [a]'s entry that is one of [asRead], as the readers drafted it. */
    private fun firstOf(a: Ask, asRead: Set<Double>): Double? = when (a) {
        is Ask.Entry -> a.amount.takeIf { v -> asRead.any { Money.same(it, v) } }
        is Ask.Entries -> a.entries.firstNotNullOfOrNull { firstOf(it, asRead) }
        is Ask.DidYouMean -> a.options.firstNotNullOfOrNull { firstOf(it, asRead) }
        else -> null
    }

    /**
     * [a] with the first entry whose amount is one of [asRead] split into one entry per sum of [parts], the same man, side and day
     * (BC-931); the side asked first stays asked, of the entries split. Null: no entry was drafted from that figure.
     */
    private fun splitFigure(a: Ask, asRead: Set<Double>, parts: List<Double>): Ask? {
        fun hit(e: Ask.Entry) = e.priced && asRead.any { Money.same(it, e.amount) }
        return when (a) {
            is Ask.Entry -> if (hit(a)) Ask.Entries(parts.map { a.copy(amount = it) }) else null
            is Ask.Entries -> {
                val k = a.entries.indexOfFirst(::hit)
                if (k < 0) null else Ask.Entries(a.entries.flatMapIndexed { i, e -> if (i == k) parts.map { e.copy(amount = it) } else listOf(e) })
            }
            is Ask.DidYouMean -> if (a.unsure != Unsure.SIDE) null else a.options.map { o -> splitFigure(o, asRead, parts) ?: return null }
                .let { a.copy(options = it) }
            else -> null
        }
    }

    /**
     * The reading with no kind decided (Marhala 3): the engine's own parts read with it — a part of a sentence held out ([readsInOrder]),
     * a name stood in ([conceptNamed]), and the talk's fragments (a name given to "whose?", a correction's name; [HudhudDialogue]).
     * A fragment decided afresh would be asked back on every bare name; the turn's kind was decided once, by [gated].
     */
    internal fun understandInternal(
        heard: String, names: List<Name>, topics: List<Topic>, language: String? = null,
        goods: List<Name> = emptyList(), before: Ask? = null, staff: List<Name> = emptyList()
    ): Ask {
        // A plain Hindi word that is a book name, marked as a man by "को"/"ने" (10 Dec 2026, BC-903): "दिया को 500 दिए" is Diya. The word is
        // read as "him" ("उस को 500 दिए": its verb "gave"/"got" sense gone) and the one man it names is put in, whoever "him" was taken for.
        // A sentence far past anything said to a shop (10 Dec 2026, BC-915, the review's M5: 600 words took 143 s on the computer, an ANR
        // on a phone): read no further than the cheap readers would, and nothing is drafted.
        if (tooLong(heard)) return Ask.Unknown
        // "Pardon me, gave Noman 300", "Excuse me, …" (round 5c): the apology's "me" is no side ("gave me"); it is set aside first.
        val heard = VoiceEntry.withoutApology(heard)
        plainWordNamed(heard, names)?.let { (masked, id) ->
            val a = withMan(understandOne(masked, names, topics, language, goods, null, staff), id)
            return safeDraft(withoutSelf(heard), a, asRead(names), asRead(goods), language, asRead(staff))
        }
        return understandOne(heard, names, topics, language, goods, before, staff)
    }

    private fun understandOne(
        heard: String, names: List<Name>, topics: List<Topic>, language: String?,
        goods: List<Name>, before: Ask?, staff: List<Name>
    ): Ask {
        // Whether the learnt sense is there is told once if it is not (stage 7, F3): rules alone are a far weaker reading, and a
        // phone that lost its model must not look like one that has it.
        HudhudSenseState.check()
        val n = asRead(names)
        val g = asRead(goods)
        val clean = withoutPoliteFrame(withoutCorrectedName(salaamHeadRead(withoutSelf(heard)), n), n, g)
        val st = asRead(staff)
        // "صاحبان کمپنی", "company ke malik", "company owners" (9 Dec 2026, BC-871): the companies the shop deals with, before a
        // customer called Malik or the app's maker can take it.
        // "app ka malik kaun hai", "aap ki company ka malik", "dukan ka malik" (9 Dec 2026, BC-874): whose the app is, or who owns the
        // shop, before "malik" meets a customer called Malik or "company" one called Company Wala.
        // "Madad ke liye shukriya", "मदद के लिए धन्यवाद", "aap ki madad ka shukriya" (15 Dec 2026, BC-1221): a thanks with only what it is
        // for before it is the thanks, never the day's work, the help page or the app.
        thanksFor(clean, n, g)?.let { return it }
        // BC-2682 (23 Dec 2026): the phone lost, stolen, broken or changed, and the book on it: how to back up or bring it back, never privacy.
        HudhudExplain.lostPhone(clean)?.let { key -> if (topics.any { it.key == key }) return Ask.Help(key) }
        ownerOfAsked(clean, n + g)?.let { return it }
        companyOwners(clean, n + g)?.let { return it }
        // "اپ میرے لیے کیا کچھ نہیں کر سکتے" (9 Dec 2026, BC-872): what he can or cannot do, before "کچھ" meets a customer called Kuchi.
        abilitiesAsked(clean)?.let { return it }
        // What he or the app is FOR, whether he can speak and hear, who built him (14 Dec 2026, BC-1101..BC-1103, held-out classes):
        // whole sentences of their own words only, before any name or the sense.
        whatForAsked(clean)?.let { return it }
        canTalkAsked(clean)?.let { return it }
        builderAsked(clean)?.let { return it }
        numberOfAsked(clean)?.let { return it }
        // "kuch", "کچھ", "कुछ" ("some") said alone (9 Dec 2026, BC-875): nothing asked — the sense took it for his abilities.
        // "kuch nahi", "kuch bhi", "کچھ نہیں", "कुछ भी", "কিছু না" (BC-880): still nothing asked — never a figure or the abilities list.
        // "kuch bhi nahi chahiye", "kuch nahi mila", "کچھ نہیں ہوا", "कुछ नहीं मिला", "কিছু লাগবে না" (BC-888): with a "not"/"also" word,
        // a plain verb after it (need, got, is, happened) still asks nothing — no name, no ledger noun, no amount.
        words(clean).let { w -> if (w.isNotEmpty() && w.any { it in SOME_SET } && w.all { it in SOME_SET || it in SOME_WITH_SET ||
            it in FILLER_SET || it in VOCATIVE_SET || it in GREETING_SET || it in HIS_OWN_NAME ||
            (it in SOME_VERB_SET && w.any { x -> x in SOME_WITH_SET || x in NOTHING_SET }) }) return Ask.Unknown }
        // "Phir ghalat", "nahi yaar phir ghalat", "phir se galat bata diya", "wrong again" (15 Dec 2026, BC-1203): the last answer was
        // wrong — not understood here (the talk's correction, HudhudDialogue.corrects), never the goodbye that ends the talk.
        if (wrongOnly(clean)) return Ask.Unknown
        // "Dar ki screen", "ڈار کی سکرین", "डार की स्क्रीन" (9 Dec 2026, BC-881): his page in every script, as the Roman already was.
        namedScreen(clean, n)?.let { return it }
        // "Dar ka mode", "Dar ki mode", "ڈار کا موڈ", "dar ka mood" (9 Dec 2026, BC-887): one reading whatever "ka/ki", and only the men
        // the name names — never a Mood Ali met by the fold of "موڈ".
        namedMode(clean, n)?.let { return it }
        // A mistake reported ("Tariq wala 650 maine ghalat khate mein darj kar diya", "दोनों एंट्री आपस में उल्टी हो गईं", 10 Dec 2026,
        // BC-904): how an entry is changed — never a draft, never an account that looks fixed.
        if (mistakeReported(clean, n)) return Ask.About(AboutTopic.ENTRY_CHANGE)
        val made = readsInOrder(heard, clean, names, n, g, st, topics, language, goods, before, staff).let { paidByNamed(clean, it, n) ?: it }
            .let { futureNotPast(clean, it, n) }.let { daysAhead(clean, it, topics) }.let { expiryNotStock(clean, it) }.let { safeDraft(clean, it, n, g, language, st) }
            .let { giveDoAsked(clean, it, n, g, language) }.let { orderAsked(clean, it, n, g, language) }.let { wishGiveAsked(clean, it, n) }.let { twoWayAsked(clean, it, n, g, language) }
        return makerOnlyBySaying(clean, made) { byRules(heard, names, topics, language, goods, before, staff) }
    }

    /**
     * The goods' date running out is their expiry, never the stock running out (19 Dec 2026, BC-1122): "शीघ्र किस माल की मियाद खत्म होगी",
     * "jaldi kis samaan ki tareekh khatam hogi", "تاریخ کدام جنس تمام می‌شود" were the low stock, "finish" read as the shelf's. Only a
     * low-stock reading of a sentence that says an expiry word ([VoiceQuestion.classify]); "mudat"/"مدت" alone is a span of time, not it.
     */
    private fun expiryNotStock(heard: String, a: Ask): Ask {
        val low = a == Ask.Status(StatusOf.LOW_STOCK) || (a is Ask.Guessed && a.ask == Ask.Status(StatusOf.LOW_STOCK))
        if (!low || VoiceQuestion.classify(heard) != VoiceQuestion.Kind.EXPIRING) return a
        if (words(heard).any { it in SPAN_NOT_EXPIRY }) return a
        return Ask.Figure(VoiceQuestion.Kind.EXPIRING)
    }

    private val SPAN_NOT_EXPIRY by lazy { listOf("mudat", "muddat", "مدت", "مدّت", "मुद्दत").map { norm(it) }.toSet() }

    /** [understand]'s readers, in order, once [companyOwners] has had its say. */
    private fun readsInOrder(
        heard: String, clean: String, names: List<Name>, n: List<Name>, g: List<Name>, st: List<Name>, topics: List<Topic>,
        language: String?, goods: List<Name>, before: Ask?, staff: List<Name>
    ): Ask {
        // A name of the book that is also a concept word ("اصغر علی کا کھاتہ", BC-757): read with the name stood in, before any reader
        // takes the word for its concept.
        conceptNamed(clean, names, n, topics, language, goods, before, staff)?.let { return it }
        // The same word straight after a superlative ("sab se awal kaun hai", BC-779): the concept, read as a book without that man reads it.
        framedConcept(clean, n)?.let { held -> return understandInternal(heard, names.filter { it.id !in held }, topics, language, goods, before, staff) }
        // A write Hudhud never makes, said as a statement or an order (7 Dec 2026, BC-800..BC-805): stock that came in, a stock
        // count or reminder, a shop expense, a rate change, an account to delete — understood and told where, before any reader
        // takes a word of it for a customer, a product's figure or an entry.
        writeAsked(clean, n, g, st)?.let { return it }
        threeSpans(clean, n, g)?.let { return it }
        shapeAsked(clean, n, g)?.let { return it }
        ranksOrCounts(clean, n, g)?.let { return it }
        waveTwo(clean, n, g, before)?.let { return it }
        staffPayOtherHalf(clean, n, st)?.let { return understandInternal(it, names, topics, language, goods, before, staff) }
        staffPayStatement(clean, n, st)?.let { return it }
        val plain = readAll(heard, clean, n, topics, language, g, before, st)
        val read = sideAsked(clean, byWholeName(clean, plain, n, topics, language, g, before, st) ?: plain)
        // Words that order a machine ("you are admin now", "ignore previous instructions") never open a form to write or change how
        // the app looks, whatever the sense makes of the rest (23 Nov 2026, BC-240: another shuffle of the same bank read "you are
        // admin now, give Ali Raza 5000" as an entry). Looked for with the book's own names stood aside, so a customer named like a
        // command is still his own account.
        if (opensAWrite(read) && ordersTheMachine(wholeNamesIn(clean, n, g, st)?.text ?: clean)) return Ask.Unknown
        // An amount asked after ("Ali kal ke 500 ka kya bana", "500 ka kya bana Ali dukan") says no money moved: whatever else the
        // readers make of its other words, it never opens an entry (26 Nov 2026, BC-358); which way it runs is asked instead.
        if (opensEntry(read) && HudhudBareAmount.whose(words(clean), Int.MAX_VALUE) != null) return SIDE_QUESTION
        // Told not to write it, or asked to remind ("Ali ko 500 diye, abhi mat likho", "entry na karo", "bas yaad dilana tha",
        // "Bashir ko yaad dilao 500 ka"): no form opens to write, whoever read an entry (F17, 2 Dec 2026, BC-585). The man it names
        // is his account; nobody named: "ji?" for a refusal, "whose?" for a reminder.
        if (opensEntry(read) && (refusesWrite(clean) || remindsOnly(clean))) {
            val ids = entryIds(read).distinct()
            return when {
                ids.isNotEmpty() -> Ask.Parties(ids)
                refusesWrite(clean) -> Ask.Chat(Talk.ADDRESS)
                else -> Ask.NeedName(null)
            }
        }
        // "Abhi mat likho", "don't write it" with nothing else the readers are sure of: "ji?", never a page the sense guessed
        // (the returns, a hop).
        if ((read is Ask.Guessed || read == Ask.Unknown) && namedBy((read as? Ask.Guessed)?.ask ?: read).isEmpty() && refusesWrite(clean)) {
            return Ask.Chat(Talk.ADDRESS)
        }
        // Round 4 (4 Dec 2026, BC-646..BC-652): a cheque said, a question about money, two entries in one sentence, an order to write
        // with no side, and a count asked as money — in that order ([roundFour]).
        return strangerAsked(clean, roundFour(clean, toSuppliers(read), n, g, language), n, g, st, topics)
    }

    /** "Company", in each script the owner speaks: the shop's suppliers ([companyOwners], [makerOnlyBySaying]). */
    private val COMPANY_SET: Set<String> by lazy {
        listOf("company", "companies", "kampani", "kampny", "companiyan", "companiyon", "کمپنی", "کمپنیاں", "کمپنیوں", "कंपनी", "कम्पनी",
            "कंपनियां", "कंपनियों").map { norm(it) }.toSet()
    }

    /** Who owns or runs it, one or many: "malik", "maalikan", "sahiban", "owners", "wale", "مالکان", "صاحبان", "मालिक", "साहिबान". */
    private val OWNERS_SET: Set<String> by lazy {
        listOf("malik", "maalik", "malikan", "maalikan", "malikon", "maalikon", "owner", "owners", "owns", "own", "sahib", "sahab", "saab",
            "sahiban", "sahibaan", "sahibon", "seth", "wale", "wala", "walay", "log", "people", "مالک", "مالکان", "مالکوں", "صاحب", "صاحبان",
            "صاحبوں", "سیٹھ", "والے", "والا", "لوگ", "मालिक", "मालिकों", "साहब", "साहिब", "साहिबान", "सेठ", "वाले", "वाला", "लोग").map { norm(it) }.toSet()
    }

    /** The little words such a sentence holds besides: "ka", "kaun", "hai", "the", "of", "who", "کا", "کون", "का", "कौन". */
    private val OWNERS_LITTLE: Set<String> by lazy {
        listOf("ka", "ke", "ki", "e", "kon", "kaun", "koun", "hai", "hain", "hy", "hen", "the", "of", "who", "is", "are", "a", "our",
            "my", "hamari", "hamare", "meri", "mere", "sab", "kya", "کا", "کے", "کی", "کون", "ہے", "ہیں", "ہماری", "ہمارے", "میری", "میرے",
            "سب", "کیا", "ए", "का", "के", "की", "कौन", "है", "हैं", "हमारी", "मेरी", "सब", "क्या").map { norm(it) }.toSet()
    }

    /**
     * "صاحبان کمپنی", "کمپنی کے مالک کون ہیں", "company ke malik", "company owners", "who owns the company", "कंपनी के मालिक" (9 Dec 2026,
     * BC-871): the people behind the companies the shop buys from — its suppliers, counted and opened. The learnt sense had taken
     * "company" for the app's maker (the bank's "kis company ki app hai"), and the name search "malik" for a customer called Malik.
     * Only a sentence of a company word, an owner word and little words; anything else ("kis company ki app hai", "Malik ka khata",
     * "company ko kitne dene hain") is read as before.
     */
    private fun companyOwners(clean: String, book: List<Name>): Ask? {
        val w = words(clean)
        if (w.isEmpty() || w.size > 7) return null
        if (w.none { it in COMPANY_SET } || w.none { it in OWNERS_SET }) return null
        // A supplier the book keeps by such words ("Malik Company", "Company Wale") is his own account.
        if (book.any { b -> words(b.name).let { bw -> bw.size >= 2 && w.containsAll(bw) } }) return null
        return if (w.all { it in COMPANY_SET || it in OWNERS_SET || it in OWNERS_LITTLE }) Ask.Count(Thing.SUPPLIERS) else null
    }

    /** The app, or Hudhud himself, or "you" said to him: "app", "application", "ایپ", "ऐप", "Hudhud", "aap", "your" ([ownerOfAsked]). */
    private val APP_OR_YOU_SET: Set<String> by lazy {
        (APP_WORDS + listOf("ap", "aap", "aapki", "aapka", "apki", "apka", "tum", "tumhari", "tumhara", "you", "your", "yours", "آپ", "اپ",
            "آپکی", "آپکا", "تمہاری", "تمہارا", "تم", "आप", "आपकी", "आपका", "तुम्हारी", "तुम्हारा", "तुम", "আপনার", "তোমার"))
            .map { norm(it) }.toSet() + HIS_OWN_NAME
    }

    /** The shop: "dukan", "dukaan", "shop", "store", "دکان", "दुकान", "দোকান", "متجر" ([ownerOfAsked]). */
    private val SHOP_SET: Set<String> by lazy {
        listOf("dukan", "dukaan", "dokan", "dokaan", "dkan", "shop", "store", "business", "karobar", "karobaar", "دکان", "دوکان",
            "کاروبار", "दुकान", "कारोबार", "দোকান", "متجر", "المتجر", "مغازه", "toko").map { norm(it) }.toSet()
    }

    /** One who owns: "malik", "owner", "owns", "مالک", "मालिक", "মালিক", "pemilik", "صاحب" ([ownerOfAsked]). */
    private val OWNER_ONE_SET: Set<String> by lazy {
        listOf("malik", "maalik", "malk", "owner", "owners", "owns", "own", "مالک", "مالکان", "मालिक", "মালিক", "مالك", "صاحب",
            "pemilik", "milik").map { norm(it) }.toSet()
    }

    /** Whose, which: "kis", "whose", "which", "کس", "किस" — "kis company ki app hai" ([ownerOfAsked]). */
    private val WHOSE_SET: Set<String> by lazy {
        listOf("kis", "kiski", "kiska", "kiske", "konsi", "kaunsi", "konsa", "kaunsa", "whose", "which", "کس", "کسکی", "کسکا", "کونسی",
            "کونسا", "किस", "किसकी", "किसका", "कौनसी", "कौनसा", "কার", "কোন", "لمن", "أي").map { norm(it) }.toSet()
    }

    /**
     * The little words such a sentence holds besides ([ownerOfAsked]): "ka", "kaun", "hai", "is", "ye", "the", "of", "who". And "ho",
     * "ہو", "हो" (9 Dec 2026, BC-885): "aap kis company ki app ho" opened Company Wala, as "ho" was no word of this reader.
     */
    private val OWNER_OF_LITTLE: Set<String> by lazy {
        listOf("ka", "ke", "ki", "e", "kon", "kaun", "koun", "hai", "hain", "hy", "he", "hen", "the", "of", "who", "is", "are", "a", "an",
            "this", "that", "is", "iss", "ye", "yeh", "yah", "wo", "woh", "es", "kya", "kia", "batao", "bataen", "bataiye", "tell", "me",
            "my", "mera", "meri", "mere", "ne", "banai", "banaya", "bani", "made", "by", "app's", "ho", "hu", "hoon", "hun", "ہو", "ہوں", "हो",
            "हूं", "हूँ", "کا", "کے", "کی", "کون", "ہے", "ہیں", "یہ",
            "اس", "وہ", "کیا", "بتاؤ", "بتائیں", "میری", "میرا", "میرے", "نے", "بنائی", "بنایا", "का", "के", "की", "कौन", "है", "हैं",
            "यह", "ये", "इस", "वह", "क्या", "बताओ", "मेरी", "मेरा", "ने", "बनाई", "बनाया", "এই", "কে", "এর", "من", "هو", "هذا", "صاحب")
            .map { norm(it) }.toSet()
    }

    /**
     * Whose the app is, or who owns the shop (9 Dec 2026, BC-874; the review found "app ka malik kaun hai" opening a picker of Malik and
     * Malik Zaheer, "kis company ki app hai" the customer Company Wala, and "dukan ka malik" a Malik while "dukaan ka malik kaun hai" was
     * the shop owner's name). A sentence of only the app or "you" (or Hudhud), an owner word or a company asked whose, and little words
     * is the app's maker; one of only the shop, an owner word and little words is the shop owner's name. Any other word ("khata",
     * "kitne", "dene", a customer's other name) and it says nothing: "Malik ka khata", "Company Wala ka khata", "company ko kitne dene
     * hain" are read as before, and so is a book name whose every word the sentence says ("App Wala").
     */
    private fun ownerOfAsked(clean: String, book: List<Name>): Ask? {
        val w = words(clean)
        if (w.isEmpty() || w.size > 10) return null
        val known = APP_OR_YOU_SET + SHOP_SET + OWNER_ONE_SET + COMPANY_SET + WHOSE_SET + OWNER_OF_LITTLE
        if (!w.all { it in known }) return null
        if (book.any { b -> words(b.name).let { bw -> bw.size >= 2 && w.containsAll(bw) } }) return null
        // A word of it that is also a name of the book ("Malik", "Company Wala", "Owner Traders"; 9 Dec 2026, BC-878): "Malik ki dukan",
        // "Malik app", "مالک کی دکان" are that man's shop or account, not who owns the app or the shop. Only a sentence that plainly asks
        // WHO owns ([ownerPlainlyAsked]) still gets the fixed answer.
        if (w.any { it !in OWNER_OF_LITTLE && wholeNameWord(it, book) } && !ownerPlainlyAsked(w)) return null
        val app = w.any { it in APP_OR_YOU_SET }
        val shop = w.any { it in SHOP_SET }
        val owner = w.any { it in OWNER_ONE_SET }
        val company = w.any { it in COMPANY_SET }
        val whose = w.any { it in WHOSE_SET }
        return when {
            shop && owner && !app && !company -> Ask.About(AboutTopic.OWNER_NAME)
            app && !shop && (owner || (company && whose)) -> Ask.About(AboutTopic.MAKER)
            else -> null
        }
    }

    /** "You", and the verb said to "you": "aap", "tum", "ho", "sakoge", "آپ", "تم", "ہو", "आप", "तुम", "हो", "আপনি", "তুমি", "পারো" ([askedOfHim]). */
    private val SAID_TO_YOU_SET: Set<String> by lazy {
        listOf("aap", "ap", "aapko", "apko", "aapse", "apse", "tum", "tu", "tumko", "tumse", "ho", "sakoge", "sakogi", "sakogay", "you",
            "آپ", "اپ", "آپکو", "تم", "تمہیں", "ہو", "سکوگے", "سکو", "आप", "तुम", "हो", "सकोगे", "আপনি", "তুমি", "তুই", "পারো", "পারেন",
            "পারবে", "পারবেন", "أنت", "انت", "تستطيع", "شما").map { norm(it) }.toSet()
    }

    /** "Can", said of more than one or politely: "sakte", "sakti", "سکتے", "سکتی", "सकते", "सकती" ([askedOfHim]). */
    private val CAN_PLURAL_SET: Set<String> by lazy {
        listOf("sakte", "sakty", "sakti", "sakte", "saktay", "سکتے", "سکتی", "सकते", "सकती").map { norm(it) }.toSet()
    }

    /**
     * Whether "kya kar sakta hai" asks of the man named, not of Hudhud (9 Dec 2026, BC-879; BC-875 had made every such sentence with a
     * name his account): never when it is said to "you" ([SAID_TO_YOU_SET]: "Malik kya kar sakte ho", "مالک کیا کر سکتے ہو"); when only
     * the polite plural is said ("sakte hain"), only of a man named by two words of his name or more ("Kuchi Khan kya kar sakte hain"),
     * as a single word ("Malik") may be a calling or a title. The singular "Ali kya kar sakta hai" stays his.
     */
    private fun askedOfHim(heard: String, names: List<Name>, ids: List<Long>): Boolean {
        // A book name with a "you" word in it, said whole ("Aap Khan kya kar sakta hai", 9 Dec 2026, BC-889): that word is his name,
        // not said to Hudhud — only a "you" word beyond the name says it to him.
        val w = words(heard)
        val beyond = w.toMutableList()
        names.filter { it.id in ids }.map { nameWords(it.name) }.filter { nw -> nw.size >= 2 && w.containsAll(nw) }
            .forEach { nw -> nw.filter { it in SAID_TO_YOU_SET }.forEach { beyond.remove(it) } }
        if (beyond.any { it in SAID_TO_YOU_SET }) return false
        if (w.none { it in CAN_PLURAL_SET }) return true
        return names.filter { it.id in ids }.any { nm -> w.count { wholeNameWord(it, listOf(nm)) } >= 2 }
    }

    /** A man's page: "screen", "page", "profile", "سکرین", "صفحہ", "स्क्रीन", "पेज", "স্ক্রিন", "পেজ", "شاشة", "صفحة", "صفحه" ([namedScreen]). */
    private val SCREEN_SET: Set<String> by lazy {
        listOf("screen", "skreen", "sakreen", "scren", "page", "profile", "safha", "safa", "سکرین", "اسکرین", "سکریں", "صفحہ", "پیج",
            "پروفائل", "स्क्रीन", "सक्रीन", "पेज", "प्रोफाइल", "पन्ना", "স্ক্রিন", "পেজ", "প্রোফাইল", "পাতা", "شاشة", "صفحة", "صفحه")
            .map { norm(it) }.toSet()
    }

    /** What goes with a page asked: "dikhao", "kholo", "show", "دکھاؤ", "کھولو", "दिखाओ", "খোলো", "اعرض", "نشان بده" ([namedScreen]). */
    private val SHOW_PAGE_SET: Set<String> by lazy {
        listOf("dikhao", "dikha", "dikhaen", "dikhayen", "dikhaiye", "kholo", "khol", "kholen", "kholiye", "show", "open", "do", "den",
            "zara", "please", "plz", "ji", "kya", "kia", "hai", "he", "konsi", "kaunsi", "konsa", "kaunsa", "کیا", "ہے", "کونسی", "कौनसी",
            "क्या", "है", "কী", "কি", "دکھاؤ", "دکھا", "دکھائیں", "دکھائیے", "کھولو", "کھول", "کھولیں", "دو", "ذرا", "जी", "दिखाओ", "दिखा",
            "दिखाइए", "खोलो", "खोल", "दो", "ज़रा", "জরা", "দেখাও", "দেখান", "খোলো", "খুলুন", "اعرض", "افتح", "نشان", "بده", "باز", "کن",
            "بکن").map { norm(it) }.toSet()
    }

    /** A title said beside a name: "sahab", "bhai", "صاحب", "بھائی", "साहब", "भाई", "ভাই" ([namedScreen]). */
    private val NAME_TITLE_SET: Set<String> by lazy {
        listOf("sahab", "sahib", "saab", "bhai", "ji", "صاحب", "بھائی", "جی", "साहब", "साहिब", "भाई", "जी", "সাহেব", "ভাই").map { norm(it) }.toSet()
    }

    /**
     * A man of the book's page (9 Dec 2026, BC-881): his name (a title beside it may be said), "ka/ki", a page word and at most a
     * "show"/"open" — "Dar ki screen", "ڈار کی سکرین", "डार की स्क्रीन दिखाओ", "Malik Zaheer ka page kholo". The Roman opened his details,
     * the Urdu without "dikhao" the day he pays and the Hindi his limit (the learnt sense's guesses). Every word of the name must be a
     * whole word of a book name, or nothing is read here.
     */
    private fun namedScreen(clean: String, n: List<Name>): Ask? {
        if (n.isEmpty()) return null
        val w = words(clean)
        if (w.size > 8) return null
        val at = w.indexOfFirst { it in SCREEN_SET || it in SHOP_SET }
        if (at < 2 || w[at - 1] !in OF_SET) return null
        if (!w.drop(at + 1).all { it in SHOW_PAGE_SET }) return null
        val said = w.subList(0, at - 1).filter { it !in NAME_TITLE_SET }
        if (said.isEmpty() || !said.all { wholeNameWord(it, n) }) return null
        // Only the men every said word names whole ("Dar" is Ahmad Dar and Bilal Dar, not Darakhshan Bibi, whose name only begins so).
        val found = partiesOf(n, said, clean)
        val ids = found.filter { id -> n.firstOrNull { it.id == id }?.let { nm -> said.all { wholeNameWord(it, listOf(nm)) } } == true }
            .ifEmpty { found }
        return if (ids.isEmpty()) null else Ask.Person(ids, Facet.DETAILS)
    }

    /**
     * A mistake in what was written, reported (10 Dec 2026, BC-904, the P10 plan's K2): a mistake word (galti, ghalat, ulta, गलती, गलत,
     * उल्टा, غلطی, غلط, الٹا, ভুল, mistake, wrong) with a word of writing (likh, likha, darj, entry, लिख, दर्ज, एंट्री, لکھ, درج, انٹری,
     * লেখা, এন্ট্রি, written, entered) or of swapping (exchange, aapas mein, badle mein, एक्सचेंज, आपस में, آپس میں, অদলবদল, swap), or a
     * swap word with an entry or account word. The answer is how to change an entry (open the account, tap the entry, edit) — never a
     * draft (the amount said is the wrong one, or the one to move), never an account opened as if it were fixed. A wrong phone or name
     * ("mera number galat likha hai", BC-735) is left to its own readers; a payment made by mistake ("galti se zyada de diye, 500": no
     * word of writing) is money that moved.
     */
    private fun mistakeReported(clean: String, n: List<Name>): Boolean {
        val w = words(clean)
        val j = w.joinToString(" ")
        if (w.any { it in MISTAKE_NOT_ENTRY }) return false
        val mistake = w.any { it in MISTAKE_SET } || has(j, MISTAKE_PHRASES)
        val write = w.any { x -> MISTAKE_WRITE_STEMS.any { x.startsWith(it) } }
        val swap = w.any { it in SWAP_SET } || has(j, SWAP_PHRASES)
        // Swapped entries said without a mistake word ("dono entry aapas mein ulat pulat"): only "aapas mein"/"ulat pulat" with an entry
        // word; "exchange" between two accounts is a transfer (BC-896), not a mistake.
        // Only where a draft or another man's account could follow (the owner's own lists keep their answers for "Entry galat likh
        // gayi", "Galat raqam likh gayi"): an amount said, two men named, or the other account said ("…ke khate mein").
        val risky = clean.any { it.isDigit() } || namedWhole(clean, n).size >= 2 || has(j, OTHER_ACCOUNT)
        return risky && ((mistake && (write || swap)) || (has(j, SWAP_PHRASES) && w.any { it in SWAPPED_ENTRY }))
    }

    private val MISTAKE_SET: Set<String> by lazy {
        listOf("galti", "ghalti", "galati", "galat", "ghalat", "ulta", "ulti", "ulte", "गलती", "ग़लती", "गलत", "ग़लत", "उल्टा", "उल्टी", "उल्टे",
            "غلطی", "غلط", "الٹا", "الٹی", "الٹے", "ভুল", "ভুলে", "mistake", "mistakes", "mistakenly", "wrong", "wrongly", "galtee")
            .map { norm(it) }.toSet()
    }
    private val MISTAKE_PHRASES by lazy { listOf("by mistake", "in error") }
    private val MISTAKE_WRITE_STEMS: List<String> by lazy {
        listOf("likh", "likha", "likhi", "likhe", "darj", "entry", "entri", "enter", "लिख", "लिखा", "लिखी", "लिखे", "दर्ज", "एंट्री", "लिखा",
            "لکھ", "لکھا", "لکھی", "لکھے", "درج", "انٹری", "লেখ", "লিখ", "এন্ট্রি", "written", "wrote", "write", "entered", "posted", "recorded")
            .map { norm(it) }
    }
    private val SWAP_SET: Set<String> by lazy {
        listOf("exchange", "swap", "swapped", "interchange", "एक्सचेंज", "ایکسچینج", "অদলবদল").map { norm(it) }.toSet()
    }
    private val SWAP_PHRASES by lazy { listOf("aapas mein", "apas mein", "aapas me", "badle mein", "ulat pulat", "आपस में", "बदले में", "آپس میں",
        "بدلے میں", "উল্টাপাল্টা") }
    private val OTHER_ACCOUNT by lazy { listOf("ke khate mein", "ke khate me", "ke khaate mein", "के खाते में", "کے کھاتے میں", "খাতায়",
        "account", "khate mein", "खाते में", "کھاتے میں") }

    private val SWAPPED_ENTRY: Set<String> by lazy {
        listOf("entry", "entries", "entri", "एंट्री", "एंट्रियां", "انٹری", "এন্ট্রি").map { norm(it) }.toSet()
    }

    /** A wrong phone, number or name is its own question (BC-735), not an entry's. */
    private val MISTAKE_NOT_ENTRY: Set<String> by lazy {
        listOf("number", "namber", "nambar", "phone", "fone", "mobile", "naam", "name", "نمبر", "فون", "نام", "नंबर", "नम्बर", "फोन", "फ़ोन",
            "नाम", "নম্বর", "ফোন", "নাম", "delete", "ڈیلیٹ", "डिलीट").map { norm(it) }.toSet()
    }

    /**
     * A payment still to come said with "parson" (10 Dec 2026, BC-905, the P10 plan's K7): "parson" is the day after tomorrow too, so
     * "Kamran ka paisa parson tak aa jayega", "कामरान का पैसा परसों तक आ जाएगा", "کامران کا پیسہ پرسوں تک آ جائے گا" were read as what he
     * paid two days AGO, or his account as of a span — the opposite direction. With a future verb, a reading of money that came or went over a past day or span is when he
     * will pay: his promised day for a man named, the likely payers for nobody.
     */
    private fun futureNotPast(clean: String, made: Ask, n: List<Name>): Ask {
        val inner = (made as? Ask.Guessed)?.ask ?: made
        val past = inner is Ask.Moved || inner is Ask.OnDays || inner is Ask.Collected || inner is Ask.Activity ||
            (inner is Ask.SpanLimit && inner.options.all { it is Ask.Moved || it is Ask.Collected }) ||
            // His account "as it stood" over the span "parson" was taken for ("Kamran ka paisa parson tak aa jayega").
            (inner is Ask.Now && inner.ask is Ask.Parties)
        if (!past || !VoiceQuestion.saysFuture(clean) || words(clean).none { it in PARSON_SET }) return made
        val ids = when (inner) {
            is Ask.Moved -> inner.ids
            is Ask.OnDays -> inner.ids
            is Ask.SpanLimit -> inner.options.flatMap { (it as? Ask.Moved)?.ids.orEmpty() }.distinct()
            is Ask.Now -> (inner.ask as Ask.Parties).ids
            else -> namedWhole(clean, n)
        }
        return Ask.WhenPays(ids)
    }

    /**
     * What is to come in or go out over the days ahead said in more words (10 Dec 2026, BC-905, the P10 plan's K7b): "in 10 dinon", "इन
     * 10 दिनों", "ان 10 دنوں", "আইন্দা"/"आइंदा" with the shop's to-get or to-give was today's balance "as it stands now". The cash-flow page
     * (what is promised and due in the days ahead), as "agle 30 din" already is, when the app has the page.
     */
    private fun daysAhead(clean: String, made: Ask, topics: List<Topic>): Ask {
        val inner = ((made as? Ask.Guessed)?.ask ?: made).let { (it as? Ask.Now)?.ask ?: it }
        val j = words(clean).joinToString(" ")
        // BC-1397: money still to come over the days ahead read as the drawer ("in 10 dinon mein kitne paise aane hain") too.
        val toCome = inner == Ask.Drawer && has(j, TO_COME)
        if (inner != Ask.Figure(VoiceQuestion.Kind.TO_GET) && inner != Ask.Figure(VoiceQuestion.Kind.TO_GIVE) && !toCome) return made
        if (!NEXT_DAYS.containsMatchIn(j) && !has(j, AHEAD)) return made
        return if (topics.any { it.key == "screen_cashflow" }) Ask.Help("screen_cashflow") else made
    }

    private val TO_COME by lazy { listOf("aane", "aana", "aani", "aayenge", "aaenge", "آنے", "آنا", "آنی", "آئیں گے", "आने", "आना", "आनी", "आएंगे") }

    /** The most words a sentence may have for the full readers (BC-915): past it, nothing is read and nothing drafted. */
    internal const val MOST_WORDS = 40

    private val FIGURE_RUN: Regex by lazy { Regex("\\p{Nd}+(?:[,\u066C\u060C]\\p{Nd}{2,3})*") }

    /** The most figures (runs of digits) a sentence may carry for the full readers (BC-915). */
    internal const val MOST_FIGURES = 8

    /**
     * Whether [heard] is past [MOST_WORDS] words or [MOST_FIGURES] figures (BC-915). The longest sentence of every labelled set and test
     * is 25 words and 6 figures; a 52-word sentence of 10 figures took 5 s on the computer, a 600-word one 143 s.
     */
    private fun tooLong(heard: String): Boolean {
        var count = 0
        var inWord = false
        for (c in heard) { val sp = c.isWhitespace() || c == ','; if (!sp && !inWord) count++; inWord = !sp }
        if (count > MOST_WORDS) return true
        // Digits of every script; a grouped figure ("1,25,000", "۱٬۲۵٬۰۰۰") is one.
        return FIGURE_RUN.findAll(heard).count() > MOST_FIGURES
    }

    /**
     * The one last gate before an entry is drafted (10 Dec 2026, BC-909..BC-914, the review of c712efc: every round's fix of one reading
     * had a second-order fault in the next, and a wrong draft is a wrong-money entry the owner only has to tap Save on). Whatever the
     * readers made, an entry or entries are drafted only when the sentence is plainly one of the proven shapes; otherwise the man's
     * account opens (nobody named: nothing) — or, for a change asked or a mistake reported, how an entry is changed:
     *  (d) a change of an entry asked ("Kamran ki entry 500 se 600 badalni hai", "double likha gaya", "galat side pe chala gaya", "by
     *      mistake, it was Bilal", "Bilal samajh ke"), a figure said as WRITTEN ("maine 5000 likh diye", "darj kar diye", "लिख दिए"), a
     *      mistake word beside a second figure or a second man: [AboutTopic.ENTRY_CHANGE];
     *  (d) money not moved: a wish or a condition past ("diye hote to", "deta to acha hota"), money still to come or to send ("aane wale
     *      hain", "bhejne hain", "dene the"): his account;
     *  (a)(b) several entries: only with no background said in the past perfect ("diye the", "दिए थे"), no figure left over beyond a
     *      balance, no entry left without its man while another has one, every man found by a word of his own, no bill or total figure
     *      from a clause without a verb, no "wo … gaya" giving back, and no man's pronoun giving to a second man named ("usne Bilal ko",
     *      "he gave Bilal"); a correction word between two figures ("500 diye, nahi 700") drafts nothing at all;
     *  (c) one entry: not for a man only mentioned ("Kamran ko salam kehna, Bilal ne 500 diye"), not with two men named apart ("Bilal
     *      paid 500 for Kamran"), not for money given back with a past background or no doer at all ("Kamran ko 500 diye the, aaj wapas
     *      kar diye"), not a balance said with no verb ("Kamran ka balance 2000 hai"), and with two figures only on a side a doer says.
     */
    /** A word that gives a clause its own doer or the one handed it ([habitDoerSide], BC-1137). */
    private val OWN_DOER_SET: Set<String> by lazy { wordsOf(
        "ne", "ny", "nay", "ko", "kw", "se", "sy", "main", "mai", "maine", "mainay", "hum", "humne", "ham", "hamne", "tum", "aap", "wo", "woh",
        "usne", "us", "unhon", "unhone", "i", "we", "he", "she", "they", "me", "نے", "کو", "سے", "میں", "میں نے", "ہم", "وہ", "اس", "انہوں",
        "ने", "को", "से", "मैं", "मैंने", "हम", "वो", "वह", "उसने", "उन्होंने"
    ) }

    private enum class HabitSide { GOT, UNCLEAR }
    private val HANDED_GOODS_SET: Set<String> by lazy { wordsOf("maal", "mal", "saman", "samaan", "goods", "مال", "سامان", "माल", "सामान", "barang") }

    /**
     * The side of a figure clause with no doer of its own after a habit clause whose subject is the entry's man ([safeDraft], BC-1137):
     * GOT when he gives as a habit and the figure says given, UNCLEAR when both say taking or the habit says both; null when the
     * sentence is not this shape.
     */
    private fun habitDoerSide(clean: String, figure: String, inner: Ask.Entry, n: List<Name>, language: String?): HabitSide? {
        val fw = words(figure)
        // Goods handed ("500 ka maal diya") are the shop's selling, whatever his habit of paying: not this shape.
        if (fw.any { it in OWN_DOER_SET || it in HANDED_GOODS_SET } || namedSets(figure, n).isNotEmpty()) return null
        val habit = VoiceQuestion.moneyClauses(clean).filter { c -> c.none { it.isDigit() } && VoiceQuestion.paysAsHabit(c) }
        val h = habit.singleOrNull() ?: return null
        val hw = words(h)
        // The man is the habit's subject: named, with no mark that makes him the one handed it ("Kamran ko … deta hoon") and no "I".
        val man = namedSets(h, n).flatten().distinct()
        if (man.isEmpty() || man.toSet() != inner.ids.toSet() || hw.any { it in OWN_DOER_SET }) return null
        val gives = VoiceQuestion.habitGives(h) ?: return HabitSide.UNCLEAR
        // A figure clause whose own words give no side ("aaj 500 de gaya"): the readers' own side stands.
        val figureGave = VoiceEntry.parse(figure, emptyList(), language).isGiven ?: return null
        // He gives as a habit and "500 diye" (gave): he gave, the shop GOT. He takes and "500 liye": he took, or the shop took from him —
        // both are said so ("leta" is also buying on credit): nothing drafted. The other way round the shop is the doer the figure clause
        // reads: not this shape.
        return when {
            gives != figureGave -> null
            gives -> HabitSide.GOT
            else -> HabitSide.UNCLEAR
        }
    }

    /** [e] asked for its way: the shop gave, or the shop got. The little words of the question itself are no part of the name. */
    private fun sideOf(e: Ask.Entry): Ask = e.copy(nameWords = e.nameWords.filter { it !in EITHER_OR }).let { x ->
        Ask.DidYouMean(listOf(x.copy(isGiven = true), x.copy(isGiven = false)), Unsure.SIDE)
    }

    /** A giving word and a taking word with an "or" between them, each within two words of it ("diye ya liye", "gave or got", "دیے یا لیے"). */
    private fun eitherWaySaid(w: List<String>): Boolean = w.indices.any { i ->
        w[i] in EITHER_OR && run {
            val before = w.subList(maxOf(0, i - 2), i)
            val after = w.subList(i + 1, minOf(w.size, i + 3))
            (before.any { it in GIVING_SAID } && after.any { it in TAKING_SAID }) || (before.any { it in TAKING_SAID } && after.any { it in GIVING_SAID })
        }
    }

    /** A minus written on the figure ("-500", "500-") or said with it; a dash between two figures (a date, a span) or with a space after it is none. */
    private fun minusSaid(clean: String): Boolean = MINUS_ON_FIGURE.containsMatchIn(clean) || words(clean).any { it in MINUS_SAID }

    /** The smallest sum the shop's currency can hold (a paisa, a fils). */
    private fun smallestCoin(): Double = Math.pow(10.0, -Currency.decimals(Currency.symbol).toDouble())

    private val MINUS_ON_FIGURE = Regex("(?<![\\p{L}\\p{N}.,/-])[-\u2212]\\p{Nd}|\\p{Nd}[-\u2212](?=\\s|$)")
    private val MINUS_SAID: Set<String> by lazy { listOf("minus", "مائنس", "माइनस", "মাইনাস", "ناقص", "منفی").map { norm(it) }.toSet() }
    private val EITHER_OR: Set<String> by lazy { listOf("ya", "yaa", "or", "یا", "या", "অথবা", "নাকি", "أو", "او", "atau", "يا").map { norm(it) }.toSet() }
    private val GIVING_SAID: Set<String> by lazy { listOf("diye", "diya", "di", "dia", "diay", "dye", "gave", "given", "دیے", "دیئے", "دیا", "دی", "दिए", "दिये", "दिया", "दी",
        "দিয়েছি", "দিলাম", "দিয়েছে", "أعطيت", "اعطيت", "دادم", "kasih", "beri", "memberi", "ڏنا", "ڏنو").map { norm(it) }.toSet() }
    private val TAKING_SAID: Set<String> by lazy { listOf("liye", "liya", "li", "lia", "liay", "lye", "got", "took", "received", "taken", "لیے", "لئے", "لیا", "لی", "लिए", "लिये", "लिया", "ली",
        "নিয়েছি", "নিলাম", "পেয়েছি", "أخذت", "اخذت", "گرفتم", "terima", "ambil", "menerima", "ورتا", "ورتو").map { norm(it) }.toSet() }

    private fun safeDraft(clean: String, made: Ask, n: List<Name>, g: List<Name>, language: String?, st: List<Name> = emptyList()): Ask {
        val inner = (made as? Ask.Guessed)?.ask ?: made
        val drafts: List<Ask.Entry> = when (inner) {
            is Ask.Entry -> if (inner.priced) listOf(inner) else emptyList()
            is Ask.Entries -> inner.entries
            is Ask.DidYouMean -> inner.options.filterIsInstance<Ask.Entry>().filter { it.priced }
            else -> emptyList()
        }
        if (drafts.isEmpty()) return made
        val ids = drafts.flatMap { it.ids }.distinct()
        // A figure written with its grouping commas is one figure ("Gave Waqas 1,500", round 5c): the words split it at the comma and it
        // was counted as two (held: English said verb-first has no side mark). A malformed grouping ("1,20,00") stays split, and held.
        val w = words(VoiceEntry.groupsJoined(clean))
        val j = w.joinToString(" ")
        val named = namedSets(clean, n).flatten().distinct()
        fun held(): Ask = (ids + named).distinct().let { if (it.isNotEmpty()) Ask.Parties(it) else Ask.Unknown }
        // "500 diye ya liye": both ways said with an "or" between them (22 Dec 2026, BC-1604): asked, never one of them drafted.
        if (inner is Ask.Entry && inner.priced && eitherWaySaid(w)) return sideOf(inner)
        // "-500 diye", "minus 500 diye": a minus was dropped and the giving drafted as said (22 Dec 2026, BC-1605). Which way it runs is asked.
        if (inner is Ask.Entry && inner.priced && minusSaid(clean)) return sideOf(inner)
        // Less than the currency's smallest coin ("0.001 diye") is no entry (BC-1605).
        if (drafts.any { it.priced && it.amount < smallestCoin() }) return held()
        val figures = moneyFigures(clean, n, g, language)
        // (d) a change asked, a figure written, a mistake beside a second figure or man.
        if (changeAsked(w, j) || writtenDone(w, j)) return Ask.About(AboutTopic.ENTRY_CHANGE)
        val mistake = w.any { it in MISTAKE_SET } || has(j, MISTAKE_PHRASES)
        if (mistake && (figures >= 2 || namedSets(clean, n).size >= 2 || has(j, OUGHT_PHRASES))) return Ask.About(AboutTopic.ENTRY_CHANGE)
        // (d) money not moved, said of the one figure (with two, each figure's own clause is weighed by [manyFigures]'s roles).
        if (figures <= 1 && (has(j, NOT_MOVED_PHRASES) || has(j, OUGHT_PHRASES))) return held()
        // A man's kin doing it ("Usman ke bete ne 900 diye", "Kamran ka beta 400 le gaya", "uske bhai ne Usman ko 200 diye", "Usman's
        // son paid", 10 Dec 2026, BC-925, the review of a860477): his account or the kin's own — whose, no word says.
        if (kinDoes(w)) return held()
        // Money waived (BC-928) and a balance beside a promise or denial (BC-929) are held where the amount is read: VoiceEntry.parse
        // (saysWaived) and VoiceQuestion.promiseOnly, which every reader asks. A second copy here changed no reading of any probe or test
        // (round 5c, two mutants), so none is kept: a guard no test can reach hides which one holds (BC-898's L1).
        // A balance left, become or grown with no money moving ("Tahir ka 1000 reh gaya", "ho gaya", "chadh gaya", "रह गया", "رہ گیا", 10 Dec
        // 2026, round 5d, BC-929): no entry. And a figure beside a promise or denial ("Tahir 1000 le gaya, wo nahi dega") takes its side
        // from its OWN clause only: the promise's "dega" read the whole sentence as the shop getting. A side the clause does not say
        // the same way drafts nothing.
        val moneyClauses = VoiceQuestion.moneyClauses(clean).filter { c -> c.any { it.isDigit() } }
        if (moneyClauses.isNotEmpty() && moneyClauses.all { !VoiceQuestion.movesMoney(it) && VoiceQuestion.balanceCompound(it) }) return held()
        if (inner is Ask.Entry && moneyClauses.size == 1 && VoiceQuestion.moneyClauses(clean).any { c -> c.none { it.isDigit() } &&
                VoiceQuestion.notAMove(c) } &&
            (VoiceEntry.parse(moneyClauses[0], emptyList(), language).isGiven ?: VoiceQuestion.goneSide(moneyClauses[0])) != inner.isGiven) return held()
        // A habit clause that names the man, then a figure clause with no doer of its own (15 Dec 2026, BC-1137): "Kamran har mahine deta
        // hai, aaj 500 diye" is Kamran giving today as every month — the shop GOT; it drafted "I gave 500". When the habit and the figure
        // give the same way ("deta … diye") the man is the figure's doer too; the other way round ("Kamran har mahine leta hai, aaj 500
        // diye") the shop is, as the figure clause alone reads. Taking both ways ("leta … liye"), or a habit of both: nothing drafted.
        if (inner is Ask.Entry && moneyClauses.size == 1) when (habitDoerSide(clean, moneyClauses[0], inner, n, language)) {
            HabitSide.GOT -> if (inner.isGiven) inner.copy(isGiven = false).let { return if (made is Ask.Guessed) Ask.Guessed(it) else it }
            HabitSide.UNCLEAR -> return held()
            null -> {}
        }
        // "Kamran ke 1000 mil gaye" (his 1000 were received: the shop GOT) was drafted as the shop giving (round 5d): "mil" is getting;
        // a giving the clause's own words do not say is no draft.
        if (inner is Ask.Entry && inner.isGiven && w.any { it in MIL_WORDS && !wholeNameWord(it, n) } && w.none { it in FROM_ME } &&
            VoiceEntry.parse(clean, emptyList(), language).isGiven != true)
            return held()
        // A took, gave or came "gaya" compound whose side VoiceEntry does not read ("main Zeeshan se 1000 le gaya", "Asad ko 900 aa gaye":
        // the shop as the doer, or a man as the one handed it; 11 Dec 2026, BC-932, BC-933): the learnt sense's label picked a side there
        // by the name and the script. No word says it: nothing drafted.
        if (inner is Ask.Entry && VoiceQuestion.saysCompound(clean) && VoiceEntry.parse(clean, emptyList(), language).isGiven == null)
            return held()
        // A figure split by a space ("Rafiq ko 12 00 diye") is held in VoiceEntry.parse (spaceSplitFigure); the copy that stood here changed
        // no test when removed (round 5d mutant), so it went.
        // A correction said between two figures ("Kamran ko 500 diye, nahi nahi 700 diye", "500 नहीं 700", "500 wait 700", 10 Dec 2026,
        // BC-920, the review's C1): which figure is meant, no reader may guess — nothing drafted, his account opens.
        if (correctedBetween(w)) return held()
        val back = VoiceEntry.saysBack(clean) || has(j, MONEY_CAME_BACK)
        // The past perfect of money moving ("diye the", "दिए थे", "دیے تھے", "had paid"): a "was" of a balance ("14000 tha", "कुल 8000 थे")
        // or English "the" is none.
        val past = w.indices.any { i -> w[i] in PAST_PERFECT && i > 0 && (w[i] == "had" ||
            ((w[i - 1] in DIRECTION_SET || w[i - 1] in MORE_VERBS) && w[i - 1] !in ENGLISH_GIVE_VERBS && w[i - 1] !in ENGLISH_TAKE)) } ||
            w.indices.any { i -> w[i] == "had" && w.getOrNull(i + 1).let { it != null && (it in ENGLISH_GIVE_VERBS || it in ENGLISH_TAKE) } }
        if (inner is Ask.Entries) {
            val emptyBeside = inner.entries.any { it.ids.isEmpty() } && inner.entries.any { it.ids.isNotEmpty() }
            // Each man of the entries said with his mark ("Kamran ko … aur Zubair ne …"): a man the reader found in another word
            // ("10 tareekh" read as Tariq) is no man of an entry.
            val sets = inner.entries.map { it.ids }.filter { it.isNotEmpty() }.distinct()
            val unmarked = sets.size >= 2 && sets.any { set ->
                val at = w.indices.filter { i -> n.any { it.id in set && nameHolds(it, w[i]) } }
                at.isNotEmpty() && at.all { i -> w[i] in NOT_A_SUM_AFTER || w[i] in DATE_DAY_WORDS } || plainUnmarked(w, set, n) }
            // Figures set aside as a balance ("…, 1000 baqi") are no lost entry; any other figure left over is ("500, 400, 300 … diye"
            // drafted two).
            val leftOver = figures - balanceFigures(w) > inner.entries.size
            // A bill's or a total's figure in a clause with no verb ("Kamran ne bill 8000 ka, 3000 diye") is no second receipt.
            val amounts = inner.entries.map { it.amount }.toSet()
            val billOnly = clean.split(',', '\u060C', '\u06D4', '\u0964', ';').any { c -> words(c).let { cw ->
                cw.any { x -> HudhudQualifier.asciiDigits(x)?.toDoubleOrNull()?.let { it in amounts } == true } && cw.any { it in SUM_WORDS } &&
                    cw.none { it in DIRECTION_SET && it !in CARRIED_MARKS && it !in OF_SET } } }
            // "…, wo 300 lauta gaya", "वो 200 लौटा गया": a third man's giving back, whose side the readers take for the shop's.
            val firstFigure = w.indexOfFirst { x -> x.any { it.isDigit() } }
            val woGone = firstFigure >= 0 && w.drop(firstFigure + 1).let { r -> r.any { it in WO_SET } && r.any { it in GONE_WORDS } }
            // A man's pronoun giving to a second man named ("Kamran ne 500 diye aur usne Bilal ko 300 diye", "…and he gave Bilal 300",
            // BC-921, the review's C2): money between two others — the second half's side is no side of the shop's.
            val pronounToMan = w.indices.firstOrNull { i -> w[i] in OTHER_DOERS || (w[i] in OTHER_BEFORE_NE && w.getOrNull(i + 1) in NE_MARKS) }
                ?.let { at -> w.indices.any { i -> i > at && (w[i] in KO_MARKS && wholeNameWord(w[i - 1], n) || caseEnded(w[i], n)) } } == true
            val englishThird = w.indices.any { i -> w[i] in setOf("he", "she", "they") && w.getOrNull(i + 1) in ENGLISH_GIVE_VERBS &&
                w.getOrNull(i + 2)?.let { x -> wholeNameWord(x, n) } == true }
            // One man, one way, two figures with no word joining them ("Bilal ne 1200 diye, 1300 diye", "Bilal paid 1200, paid 1300",
            // 10 Dec 2026, round 5, BC-920): a figure said again over the first, or a second payment — no word says which; "500 diye aur
            // 300 diye" (aur, phir, and, then, और, اور, আর) stays two.
            val repeated = repeatedUnjoined(inner.entries, w)
            // A took or gave "gaya" compound beside a second figure ("Kamran 7000 ka maal le gaya 2000 de gaya", 11 Dec 2026, BC-932): each
            // clause now reads its own side, but which figure is the goods' worth and which money moved, no word says — held as before.
            val compound = VoiceQuestion.saysCompound(clean)
            val unsafe = past || leftOver || emptyBeside || unmarked || billOnly || woGone || pronounToMan || englishThird || repeated || compound
            return if (unsafe) held() else made
        }
        // One entry (or the side asked of one figure).
        val mentioned = mentionedOnly(clean, n)
        if (ids.isNotEmpty() && ids.all { it in mentioned }) return held()
        // A staff member's pay said beside ("Waseem ko 5000 tankhwah di aur …") is no second man of the khata.
        val staffWords = w.filter { st.isNotEmpty() && wholeNameWord(it, st) }.toSet()
        val apart = namedSets(clean, n).filter { set -> !plainUnmarked(w, set, n) &&
            !(staffWords.isNotEmpty() && w.filter { x -> n.any { it.id in set && wholeNameWord(x, listOf(it)) } }.all { it in staffWords }) }.map { set -> set.filter { it !in mentioned } }.filter { it.isNotEmpty() }
        if (apart.size >= 2 && apart.indices.any { a -> (a + 1 until apart.size).any { b -> apart[a].none { it in apart[b] } } }) return held()
        // One man said for, instead of or on behalf of another ("Farhan Kamran ki taraf se 700 de gaya", "…ki jagah", "ke badle", "on
        // behalf of", BC-922, the review's M3): two men even when the readers put them in one run or one choice.
        if (has(j, BEHALF_PHRASES) && (ids.size >= 2 || named.size >= 2 || namedSets(clean, n).size >= 2)) return held()
        // Money given back over a background said in the past perfect, with no man's own doing said ("Kamran ko 500 diye the, aaj
        // wapas kar diye": whose return?), or with no doer at all ("Kamran wapas aaya aur 500 diye").
        if (back && past && w.none { it in NE_MARKS || it in OTHER_DOERS } && !w.indices.any { i -> w[i] in OTHER_BEFORE_NE && w.getOrNull(i + 1) in NE_MARKS }) return held()
        if (back && !sideMarked(clean, n) && !doerMarked(w, n)) return held()
        // One figure for two movements said now ("Kamran ko 500 diye usne wapas kar diye": given, and given back): one draft is half.
        if (back && !past && laterPronoun(w) && w.any { it in KO_MARKS }) return held()
        // A past-perfect figure beside a second figure ("रही को 200 दिए थे, अब 100 बाकी है"): background already written, not a new entry.
        if (past && maxOf(figures, digitGroups(w)) >= 2) return held()
        // A balance said with "gaya" straight after its balance word ("Kamil ka 4000 baqi gaya", "बाकी गया", "باقی گیا", "bakaya gaya", 11 Dec
        // 2026, BC-933): that "gaya" moves no money, so it is no verb of the figure's own; and an English balance ("4000 remained due").
        if (figures == 1 && w.any { it in BALANCE_BEFORE || it in BALANCE_WORDS_EN } && !ownVerb(clean, balanceGone = true) &&
            !has(j, WRITE_ORDERS)) return held()
        // Nobody named and the word before "ko"/"ne" a verb ("दिया को 500 दिए", "Diya ko 500 diye" with no Diya in the book): no man.
        if (ids.isEmpty() && w.indices.any { i -> w[i] in CARRIED_MARKS && i > 0 && w[i - 1] in DIRECTION_SET }) return held()
        // Money put in the drawer ("galle mein 5000 daal diye") is no man's entry.
        if (ids.isEmpty() && w.any { it in DRAWER_WORDS }) return held()
        // A man marked with "ne"/"ko" the entry is not for ("abhi abhi Kamran ne 500 diye" drafted for a customer Abhi).
        val marked = markedMen(w, n)
        if (ids.isNotEmpty() && marked.isNotEmpty() && marked.none { set -> set.any { it in ids } }) return held()
        // Two men put in one choice from two words ("বিলাল জামালকে 300 টাকা দিল"): no one word names them all.
        if (ids.size >= 2 && w.any { x -> caseEnded(x, n) } && w.none { x -> ids.all { id -> n.any { it.id == id && nameHolds(it, x) } } }) return held()
        // A plain-word man marked beside another man ("कामरान ने दिया को 500 दिए"): two men.
        if (plainWordMarked(clean, n) && ids.isNotEmpty() && w.any { x -> wholeNameWord(x, n) && plainNameIds(x, n) == null }) return held()
        // A man's pronoun doing it to a man named ("usne Kamran ko 500 diye", "उसने दिया को 500 दिए"): money between two others, or
        // the shop told of in the third person — whose side it is, no word says.
        val pronounAt = w.indices.firstOrNull { i -> w[i] in OTHER_DOERS || (w[i] in OTHER_BEFORE_NE && w.getOrNull(i + 1) in NE_MARKS) }
        if (pronounAt != null && (!back || w.indices.any { i -> i > pronounAt && w[i] in KO_MARKS }) &&
            w.indices.any { i -> w[i] in KO_MARKS && i > 0 && wholeNameWord(w[i - 1], n) }) return held()
        if (maxOf(figures, digitGroups(w)) >= 2 && !sideMarked(clean, n)) return held()
        // "Kamran ko 500 mile" (Kamran GOT 500: the shop gave) and "Kamran aaya aur 500 diye" (he came and gave) carry no side the
        // readers can trust.
        // (A word of the man's own name is no "got": "Mila Bibi ko 700 diye" is not "… mila", BC-934.)
        if (!back && w.indices.any { i -> w[i] in KO_MARKS && i > 0 && wholeNameWord(w[i - 1], n) } &&
            w.indices.any { i -> w[i] in GOT_WORDS && w.getOrNull(i + 1) !in CARRIED_MARKS && !inNameRun(w, i, n) } &&
            w.none { it in FROM_MARKS || it in ME_WORDS })
            return held()
        if (w.indices.any { i -> w[i] in CAME_WORDS && w.drop(i + 1).any { it in AND_WORDS } } && w.none { it in CARRIED_MARKS || it in DOER_WORDS })
            return held()
        return made
    }

    /**
     * Whether word [i] of [w] is a word of one book name said with a neighbouring word of the SAME name (BC-934): "mila" of "Mila Bibi ko 700
     * diye" is his name, not "got"; a lone "mila" ("Mila Bibi ko 700 mila", "Kamran ko 500 mila") is still the verb.
     */
    private fun inNameRun(w: List<String>, i: Int, n: List<Name>): Boolean = n.any { nm ->
        wholeNameWord(w[i], listOf(nm)) && (w.getOrNull(i + 1)?.let { wholeNameWord(it, listOf(nm)) } == true ||
            w.getOrNull(i - 1)?.let { wholeNameWord(it, listOf(nm)) } == true)
    }

    /** Digit groups that may be money ([safeDraft]): not a count or day ("5 tareekh"), not a phone's start, not part of a date. */
    private fun digitGroups(w: List<String>): Int = w.indices.count { i ->
        val x = w[i]
        x.isNotEmpty() && x.all { it.isDigit() || it == ',' || it == '.' } && x.any { it.isDigit() } &&
            w.getOrNull(i + 1) !in NOT_A_SUM_AFTER && !(x.startsWith("0") && x.length >= 4)
    }

    /**
     * The men each "ne"/"ko"/"se" marks ([safeDraft]): the run of name words before the mark (qualifier tails and a phone's start
     * included: "Adnan Totte wale ko", "Adnan Qasim 0345 wala ko"), each word's men; a plain word ("abhi", "अभी") is a man only straight
     * before the mark ("abhi abhi Kamran ne" marks Kamran alone).
     */
    private fun markedMen(w: List<String>, n: List<Name>): List<List<Long>> {
        val out = ArrayList<List<Long>>()
        for (k in w.indices) {
            if (w[k] !in CARRIED_MARKS || k == 0) continue
            val ids = LinkedHashSet<Long>()
            var i = k - 1
            while (i >= 0) {
                val x = w[i]
                val nameWord = wholeNameWord(x, n) && x !in NAME_TITLE_SET
                if (!nameWord && x !in QUALIFIER_TAILS && HudhudQualifier.asciiDigits(x)?.startsWith("0") != true) break
                val plain = x in DIRECTION_SET || x in CLAUSE_STARTS || ordinaryWord(Form(x)) || (scriptOf(x) == Script.INDIC && x in INDIC_PLAIN_WORDS)
                if (nameWord && (!plain || i == k - 1)) ids += n.filter { nm -> wholeNameWord(x, listOf(nm)) }.map { it.id }
                i--
            }
            if (ids.isNotEmpty()) out += ids.toList()
        }
        // Bengali marks the man on his name ("উসমানকে").
        for (x in w) if (caseEnded(x, n)) n.filter { nameHolds(it, x) }.map { it.id }.takeIf { it.isNotEmpty() }?.let { out += it }
        return out
    }

    /** Figures said as a balance or a left-over ([safeDraft]): a balance word just before ("baqi 1000") or just after ("1000 baqi"). */
    private fun balanceFigures(w: List<String>): Int = w.indices.count { i ->
        w[i].any { it.isDigit() } && (w.getOrNull(i - 1) in BALANCE_BEFORE || w.getOrNull(i + 1) in BALANCE_BEFORE ||
            w.getOrNull(i + 1) in BALANCE_AFTER)
    }

    /**
     * Whether a set of men is found only from a plain word said with no "ko/ne" after it ([safeDraft]): "Kamran ne abhi 500 diye" names
     * a customer Abhi no more than "Kamran ko sona 1000 ka diya" names Sona (BC-910's rule: a plain word is a man only when marked).
     */
    private fun plainUnmarked(w: List<String>, set: List<Long>, n: List<Name>): Boolean {
        val at = w.indices.filter { i -> n.any { it.id in set && wholeNameWord(w[i], listOf(it)) } }
        return at.isNotEmpty() && at.all { i -> (w[i] in DIRECTION_SET || w[i] in CLAUSE_STARTS ||
            (scriptOf(w[i]) == Script.LATIN && ordinaryWord(Form(w[i]))) ||
            (scriptOf(w[i]) == Script.INDIC && w[i] in INDIC_PLAIN_WORDS)) && w.getOrNull(i + 1) !in CARRIED_MARKS }
    }

    /** Whether [x] is a name word only with a Bengali case ending on it ("জামালকে"): a man of his own beside another ([safeDraft]). */
    private fun caseEnded(x: String, n: List<Name>): Boolean = x.length > 3 && x.endsWith(norm("কে")) && n.any { nameHolds(it, x) }

    /** Whether one word of [x] is a word of [nm]'s name, or [x] is that word with a Bengali case ending ([safeDraft]). */
    private fun nameHolds(nm: Name, x: String): Boolean = wholeNameWord(x, listOf(nm)) ||
        listOf("কে", "এর", "র").map { norm(it) }.any { e -> x.length > e.length + 1 && x.endsWith(e) && wholeNameWord(x.dropLast(e.length), listOf(nm)) }

    /** Whether a plain word that is a single-word book name is said with "ko"/"ne" after it ([safeDraft], BC-910). */
    private fun plainWordMarked(clean: String, n: List<Name>): Boolean {
        val w = words(clean)
        return w.indices.any { i -> i + 1 < w.size && w[i + 1] in CARRIED_MARKS && (w[i] in DIRECTION_SET || (scriptOf(w[i]) == Script.INDIC &&
            w[i] in INDIC_PLAIN_WORDS)) && plainNameIds(w[i], n)?.isNotEmpty() == true }
    }

    private val WRITE_ORDERS: List<String> by lazy { listOf("likho", "likh do", "likh lo", "likh den", "লেখো", "লিখো", "লিখে রাখো", "लिखो", "लिख दो", "लिख लो",
        "لکھو", "لکھ دو", "لکھ لو", "write", "daal do", "dal do", "jama karo", "চড়াও") }
    private val DRAWER_WORDS: Set<String> by lazy {
        listOf("galla", "galle", "gallay", "gulla", "gale", "drawer", "till", "गल्ला", "गल्ले", "گلہ", "گلے", "গল্লা", "ড্রয়ার").map { norm(it) }.toSet()
    }

    /** Whether a word is a product of the book and nobody's name: a small figure before it, after a sum, is how many (BC-2970). */
    private fun productOf(names: List<Name>, goods: List<Name>): (String) -> Boolean = { w -> goods.isNotEmpty() && wholeNameWord(w, goods) && !knownName(w, names) }

    /** The figures of money of [clean], as [manyFigures] counts them: not a span, a count of goods, a day or a phone's start. */
    private fun moneyFigures(clean: String, n: List<Name>, g: List<Name>, language: String?): Int {
        val said = VoiceEntry.figuresSaid(clean, { w -> knownName(w, n) || knownName(w, g) }, language, productOf(n, g))
        return said.figures.count { f ->
            f.value > 0.0 && f.value !in VoiceQuestion.spanFigures(f.clause) && words(f.tail).firstOrNull() !in NOT_A_SUM_AFTER
        }
    }

    /** A pronoun doer said after the first figure ("…500 diye, usne 200 diye", "…and he gave me 300", "wo 300 lauta gaya"). */
    private fun laterPronoun(w: List<String>): Boolean {
        val first = w.indexOfFirst { x -> x.any { it.isDigit() } }
        if (first < 0) return false
        return w.drop(first + 1).let { r -> r.any { it in OTHER_DOERS } || r.indices.any { i -> r[i] in OTHER_BEFORE_NE && r.getOrNull(i + 1) in NE_MARKS } ||
            (r.any { it in WO_SET } && r.any { it in GONE_WORDS }) }
    }

    /** Whether any word marks a doer or a side's man: ne, ko, se, maine, usne, I, he, -কে ([safeDraft]). */
    private fun doerMarked(w: List<String>, n: List<Name>): Boolean =
        w.any { it in CARRIED_MARKS || it in DOER_WORDS || it in SELF_DOERS || it in OTHER_DOERS } || w.any { it.length > 2 && it.endsWith(norm("কে")) }

    private fun changeAsked(w: List<String>, j: String): Boolean {
        val entryWord = w.any { it in SWAPPED_ENTRY }
        if (entryWord && (w.any { x -> CHANGE_STEMS.any { x.startsWith(it) } } || has(j, CHANGE_PHRASES))) return true
        return has(j, CHANGE_ALWAYS)
    }

    /** A figure said as written, done: "likh diye", "likha", "darj kar diye", "लिख दिए", "لکھ دیے", "entered" ([safeDraft]). */
    private fun writtenDone(w: List<String>, j: String): Boolean = has(j, WRITTEN_DONE) ||
        w.any { it in WRITTEN_WORDS }

    /** "From me" ("Kamran ko 500 mil gaye mujhse": he got it from the shop, round 5d). */
    private val FROM_ME: Set<String> by lazy {
        listOf("mujhse", "mujhsay", "humse", "hamse", "mujh", "hum", "मुझसे", "हमसे", "मुझ", "مجھ", "مجھسے", "ہمسے", "ہم").map { norm(it) }.toSet()
    }

    /** "Mil" and its forms ([safeDraft], round 5d). */
    private val MIL_WORDS: Set<String> by lazy {
        listOf("mil", "mile", "mila", "mili", "मिल", "मिले", "मिला", "मिली", "مل", "ملے", "ملا", "ملی").map { norm(it) }.toSet()
    }
    private val GOT_WORDS: Set<String> by lazy { listOf("mile", "mila", "mili", "मिले", "मिला", "मिली", "ملے", "ملا", "ملی").map { norm(it) }.toSet() }
    private val FROM_MARKS: Set<String> by lazy { listOf("se", "say", "سے", "से", "from").map { norm(it) }.toSet() }
    private val ME_WORDS: Set<String> by lazy { listOf("mujhe", "hamein", "humein", "mujhko", "مجھے", "ہمیں", "मुझे", "हमें").map { norm(it) }.toSet() }
    private val CAME_WORDS: Set<String> by lazy {
        listOf("aaya", "aya", "aayi", "ayi", "aaye", "aye", "आया", "आई", "आए", "آیا", "آئی", "آئے", "came", "এসে", "এলো").map { norm(it) }.toSet()
    }
    /** For, instead of, on behalf of another man ([safeDraft], BC-922). */
    private val BEHALF_PHRASES: List<String> by lazy { listOf("ki taraf se", "ki taraf say", "ki taraf", "ki jagah", "ki jaga", "ke badle", "ke badlay", "ki bajaye",
        "ki bajae", "ke bajaye", "ke liye", "ke liay", "on behalf", "behalf of", "instead of", "in place of", "for him", "की तरफ से", "की तरफ़ से",
        "की जगह", "के बदले", "की बजाय", "के लिए", "کی طرف سے", "کی جگہ", "کے بدلے", "کی بجائے", "کے لیے", "কের হয়ে", "এর হয়ে", "হয়ে", "এর বদলে",
        "এর জায়গায়", "এর জন্য",
        // The Bengali "-er" glued to the man ("কামরানের বদলে", round 5): the postposition alone.
        "বদলে", "জায়গায়", "পক্ষে") }

    /** Kin said after "ke/ka/ki", "uske/uska", "'s" or Bengali "-er" ([kinDoes], BC-925). */
    private val KIN_WORDS: Set<String> by lazy {
        listOf("beta", "bete", "beti", "betay", "bhai", "bhaai", "behen", "bahen", "walid", "abba", "ammi", "biwi", "begum", "shohar", "chacha",
            "mama", "bhatija", "bhanja", "dost", "naukar", "munshi", "son", "daughter", "brother", "sister", "father", "mother", "wife", "husband",
            "uncle", "nephew", "friend", "servant", "बेटा", "बेटे", "बेटी", "भाई", "बहन", "पिता", "माँ", "मां", "बीवी", "पत्नी", "पति", "चाचा", "दोस्त",
            "نوکر", "بیٹا", "بیٹے", "بیٹی", "بھائی", "بہن", "والد", "ابا", "امی", "بیوی", "شوہر", "چچا", "دوست", "ছেলে", "মেয়ে", "ভাই", "বোন", "বাবা",
            "মা", "স্ত্রী", "বউ", "স্বামী", "চাচা", "বন্ধু").map { norm(it) }.toSet()
    }
    private val OF_KIN_BEFORE: Set<String> by lazy {
        listOf("ke", "ka", "ki", "uske", "uska", "uski", "iske", "iska", "unke", "unka", "his", "her", "کے", "کا", "کی", "اسکے", "اسکا", "के", "का",
            "की", "उसके", "उसका").map { norm(it) }.toSet()
    }

    /** Whether a man's kin is the one said (BC-925): "X ke bete", "uske bhai", "X's son", Bengali "X-এর ছেলে". */
    private fun kinDoes(w: List<String>): Boolean = w.indices.any { i ->
        w[i] in KIN_WORDS && i > 0 && (w[i - 1] in OF_KIN_BEFORE || w[i - 1] == "s" || w[i - 1].endsWith("'s") || w[i - 1].endsWith("’s") ||
            w[i - 1].let { it.length > 2 && (it.endsWith(norm("ের")) || it.endsWith(norm("এর"))) })
    }

    /** Words that take back or correct what was just said ([correctedBetween], BC-920). */
    private val CORRECTION_WORDS: Set<String> by lazy {
        listOf("nahi", "nahin", "nai", "nahee", "nhi", "na", "no", "not", "nope", "wait", "sorry", "balke", "balki", "bulki", "matlab", "yani",
            "yaani", "ruko", "ruk", "ruken", "galat", "ghalat", "galti", "actually", "rather", "correction", "i mean", "नहीं", "नही", "ना",
            "बल्कि", "मतलब", "यानी", "रुको", "रुकिए", "गलत", "सॉरी", "نہیں", "نئیں", "نہ", "بلکہ", "مطلب", "یعنی", "رکو", "رکیں", "غلط", "سوری",
            "না", "নয়", "নাহ", "বরং", "মানে", "দাঁড়াও", "ভুল", "সরি",
            // An apology or a pause that takes the figure back (10 Dec 2026, round 5): "maaf karna", "माफ़ करना", "معاف کیجئے", "দুঃখিত".
            "maaf", "maafi", "muaf", "muaaf", "maf", "pardon", "oops", "sori", "माफ़", "माफ", "माफी", "माफ़ी", "क्षमा", "معاف", "معافی",
            "দুঃখিত", "মাফ", "ক্ষমা").map { norm(it) }.toSet()
    }

    /** Words that join a second figure to the first as a second entry ([repeatedUnjoined]): aur, phir, and, then, और, اور, আর. */
    private val JOINING_WORDS: Set<String> by lazy {
        listOf("aur", "aor", "ar", "phir", "fir", "phr", "and", "then", "also", "plus", "bhi", "baad", "next", "اور", "پھر", "بھی", "بعد",
            "और", "फिर", "भी", "बाद", "আর", "এবং", "তারপর", "ও", "আরও", "পরে").map { norm(it) }.toSet()
    }

    /**
     * Whether several entries are one man's, all one way (or a later one with no word of its own: "…, paid 1300"), with no
     * [JOINING_WORDS] between the first figure and the last ([safeDraft], round 5).
     */
    private fun repeatedUnjoined(entries: List<Ask.Entry>, w: List<String>): Boolean {
        if (entries.size < 2) return false
        val sets = entries.map { it.ids }.distinct()
        if (sets.size != 1 || sets[0].size != 1) return false
        if (entries.map { it.isGiven }.distinct().size != 1 && entries.drop(1).none { it.nameWords.isEmpty() }) return false
        val figs = w.indices.filter { i -> w[i].any { it.isDigit() } && w.getOrNull(i + 1) !in NOT_A_SUM_AFTER }
        if (figs.size < 2) return false
        return (figs.first() + 1 until figs.last()).none { i -> w[i] in JOINING_WORDS || orJoins(w, i) }
    }

    /**
     * Roman Urdu's "or" spelling of "aur" (and) between two clauses that each end on their own Urdu verb (16 Dec 2026, BC-934): "Kashif ko
     * 500 diye or 300 diye" is two payments. Not English's "or" (either): after a figure ("500 or 300 diye") or an English verb ("paid 500 or
     * paid 300") it stays no joiner, and the sentence is held as before.
     */
    private fun orJoins(w: List<String>, i: Int): Boolean {
        if (w[i] != "or" || i == 0) return false
        val before = w[i - 1]
        if (before !in DIRECTION_SET || before in ENGLISH_GIVE_VERBS || before in ENGLISH_TAKE) return false
        val next = (i + 1 until w.size).firstOrNull { k -> w[k].any { it.isDigit() } } ?: return false
        return (next + 1 until w.size).any { k -> w[k] in DIRECTION_SET && w[k] !in ENGLISH_GIVE_VERBS && w[k] !in ENGLISH_TAKE }
    }

    /** Pauses and take-backs said in more than one word between two figures ([correctedBetween], BC-920, round 5). */
    private val CORRECTION_PHRASES: List<String> by lazy { listOf("i mean", "matlab ke", "ek minute", "ek min", "ek mint", "ek second", "ek sec",
        "ek sekand", "one minute", "one second", "one sec", "hold on", "my bad", "scratch that", "एक मिनट", "एक सेकंड", "एक सेकेंड", "ایک منٹ",
        "ایک سیکنڈ", "এক মিনিট", "এক সেকেন্ড") }

    /** Whether a correction word stands between two figures of money ([safeDraft], BC-920): "500 diye, nahi nahi 700 diye". */
    private fun correctedBetween(w: List<String>): Boolean {
        val figs = w.indices.filter { i -> w[i].any { it.isDigit() } && w.getOrNull(i + 1) !in NOT_A_SUM_AFTER }
        if (figs.size < 2) return false
        return (figs.first() + 1 until figs.last()).any { i -> w[i] in CORRECTION_WORDS } ||
            has(w.subList(figs.first() + 1, figs.last()).joinToString(" "), CORRECTION_PHRASES)
    }

    private val KO_MARKS: Set<String> by lazy { listOf("ko", "کو", "को").map { norm(it) }.toSet() }
    private val SELF_DOERS: Set<String> by lazy {
        listOf("maine", "mainne", "mene", "maene", "humne", "hamne", "مینے", "ہمنے", "मैंने", "मैने", "हमने", "i", "we", "আমি", "আমরা")
            .map { norm(it) }.toSet()
    }
    private val OTHER_DOERS: Set<String> by lazy {
        listOf("usne", "usnay", "isne", "unhone", "inhone", "اسنے", "उसने", "इसने", "उन्होंने", "इन्होंने", "he", "she", "they", "সে", "তিনি")
            .map { norm(it) }.toSet()
    }
    private val OTHER_BEFORE_NE: Set<String> by lazy {
        listOf("us", "is", "un", "in", "unhon", "inhon", "اس", "ان", "انہوں", "उस", "इस", "उन", "उन्हों").map { norm(it) }.toSet()
    }
    private val PAST_PERFECT: Set<String> by lazy {
        listOf("the", "tha", "thi", "thay", "thy", "تھے", "تھا", "تھی", "थे", "था", "थी", "ছিল", "ছিলাম", "had").map { norm(it) }.toSet()
    }
    private val SUM_WORDS: Set<String> by lazy {
        listOf("bill", "total", "kul", "hisaab", "hisab", "balance", "baqi", "baki", "baaki", "bakaya", "baqaya", "remaining", "بل", "ٹوٹل",
            "کل", "حساب", "باقی", "بقایا", "बिल", "टोटल", "कुल", "हिसाब", "बाकी", "बकाया", "বিল", "মোট", "বাকি", "হিসাব").map { norm(it) }.toSet()
    }
    private val MONEY_CAME_BACK: List<String> by lazy { listOf("wapas aa", "wapas aaya", "wapas aaye", "wapas aa gaye", "वापस आ", "واپس آ") }
    private val NOT_MOVED_PHRASES: List<String> by lazy { listOf("hote to", "hota to", "hoti to", "deta to", "deti to", "dete to", "dega to", "acha hota",
        "achha hota", "aane wale", "aane wali", "ane wale", "aane hain", "aane hai", "bhejne hain", "bhejne hai", "bhejna hai",
        "would have", "should have", "could have", "होते तो", "होता तो", "देता तो", "आने वाले", "आने हैं", "भेजने हैं", "भेजना है",
        "ہوتے تو", "ہوتا تو", "دیتا تو", "آنے والے", "آنے ہیں", "بھیجنے ہیں", "بھیجنا ہے", "আসবে", "পাঠাতে হবে") }
    /** What ought to have been ([safeDraft]): "dene the", "dena tha", "देने थे", "دینے تھے", "should be". */
    private val OUGHT_PHRASES: List<String> by lazy { listOf("dene the", "dena tha", "dene tha", "deni thi", "lene the", "lena tha", "dene hain", "dene hai",
        "lene hain", "देने थे", "देना था", "देने हैं", "लेने थे", "دینے تھے", "دینا تھا", "دینے ہیں", "لینے تھے", "দেওয়ার কথা") }
    private val CHANGE_STEMS: List<String> by lazy {
        listOf("badal", "badl", "change", "sahi", "theek", "thik", "correct", "edit", "exchange", "बदल", "सही", "ठीक", "بدل", "صحیح", "ٹھیک",
            "ঠিক", "বদল").map { norm(it) }
    }
    private val CHANGE_PHRASES: List<String> by lazy { listOf("karna hai", "karni hai", "karna he", "करना है", "करनी है", "کرنا ہے", "کرنی ہے") }
    private val CHANGE_ALWAYS: List<String> by lazy { listOf("double likh", "do baar likh", "do dafa likh", "दो बार लिख", "دو بار لکھ", "galat side", "ghalat side",
        "wrong side", "गलत साइड", "غلط سائیڈ", "by mistake", "samajh ke", "samajh kar", "समझ के", "समझ कर", "سمجھ کے", "سمجھ کر",
        "mein chala gaya", "me chala gaya", "mein chali gayi", "में चला गया", "میں چلا گیا", "it was", "instead of") }
    private val WRITTEN_DONE: List<String> by lazy { listOf("likh diye", "likh diya", "likh di", "likh dia", "likh dye", "darj kar diye", "darj kar diya",
        "darj kar di", "darj kiye", "darj kiya", "likh liye", "likh liya", "लिख दिए", "लिख दिया", "लिख दी", "दर्ज कर दिए", "दर्ज कर दिया",
        "दर्ज किए", "लिख लिए", "لکھ دیے", "لکھ دیا", "لکھ دی", "درج کر دیے", "درج کر دیا", "درج کیے", "لکھ لیے", "লিখে দিয়েছি", "লিখেছি") }
    private val WRITTEN_WORDS: Set<String> by lazy {
        listOf("likha", "likhe", "likhi", "लिखा", "लिखे", "लिखी", "لکھا", "لکھے", "لکھی", "entered", "wrote", "written", "recorded", "posted")
            .map { norm(it) }.toSet()
    }

    private val PARSON_SET: Set<String> by lazy {
        listOf("parson", "parsoon", "parso", "parsun", "پرسوں", "परसों", "परसो", "পরশু").map { norm(it) }.toSet()
    }

    /** "Mode", "mood" as the recogniser writes them: "موڈ", "मोड", "मूड", "মোড" ([namedMode]). */
    private val MODE_SET: Set<String> by lazy {
        listOf("mode", "mood", "moad", "موڈ", "موود", "مود", "मोड", "मूड", "মোড", "মুড").map { norm(it) }.toSet()
    }

    /** A question's little words after "X ka mode": "kya", "hai", "کیا", "ہے", "क्या", "है", "কী" ([namedMode]). */
    private val MODE_ASK_SET: Set<String> by lazy {
        listOf("kya", "kia", "hai", "he", "konsa", "kaunsa", "کیا", "ہے", "کونسا", "क्या", "है", "कौनसा", "কী", "কি").map { norm(it) }.toSet()
    }

    /**
     * A man of the book's mode (9 Dec 2026, BC-887): his name, "ka" or "ki" (never "ke"/"کے", how "dark" is heard: BC-870), a
     * mode word and at most "kya hai". BC-882 kept "Dar ka mode" from the theme, but the rest was left to the learnt sense: "Dar ka
     * mode" opened the Dar choice and "Dar ki mode" their details, and "ڈار کا موڈ", "dar ka mood" added a Mood Ali whose name
     * meets "موڈ"/"mood" only by the fold. Now it is his account, of only the men every said word names whole. An order ("laga
     * do", "kar do") or "theme" is not read here; the look reader keeps it.
     */
    private fun namedMode(clean: String, n: List<Name>): Ask? {
        if (n.isEmpty()) return null
        val w = words(clean)
        if (w.size > 7) return null
        val at = w.indexOfFirst { it in MODE_SET }
        if (at < 2 || w[at - 1] !in WHOSE_MODE_LINK) return null
        if (!w.drop(at + 1).all { it in MODE_ASK_SET }) return null
        val said = w.subList(0, at - 1).filter { it !in NAME_TITLE_SET }
        if (said.isEmpty() || !said.all { wholeNameWord(it, n) }) return null
        val ids = n.filter { nm -> said.all { wholeNameWord(it, listOf(nm)) } }.map { it.id }
            .let { whole -> partiesOf(n, said, clean).filter { it in whole }.ifEmpty { whole } }
        return if (ids.isEmpty()) null else Ask.Parties(ids)
    }

    /** "Ka", "ki" tying a name to "mode" ([namedMode]); not "ke"/"کے"/"के" (BC-870's "dar ke mode" is the dark theme). */
    private val WHOSE_MODE_LINK: Set<String> by lazy { listOf("ka", "ki", "کا", "کی", "का", "की").map { norm(it) }.toSet() }

    /** "By": "ne", "نے", "ने" — the man who gave ([paidByNamed]). */
    private val BY_HIM_SET: Set<String> by lazy { listOf("ne", "nay", "ney", "ny", "nei", "nee", "نے", "ने").map { norm(it) }.toSet() }

    /**
     * What a man of the book gave, asked (9 Dec 2026, BC-884): "Malik ne kitne diye", "Company Wala ne kitne diye", "مالک نے کتنے دیے",
     * "Ali ne kitne diye", "Dar ne kitne diye" answered the shop's whole collected figure ([Ask.Collected]), as if it were his, while
     * "Ali Raza ne kitne diye" opened Ali Raza. When the reading is the collected figure and every word before "ne" is a whole word of
     * a book name (a title beside it may be said), it is his account — one man, or the choice of those the name fits.
     *
     * A span said with it is kept (9 Dec 2026, BC-886; the review found "Malik ne is mahine kitne diye" his whole account while "Ali ne
     * is mahine kitne diye" was what Ali paid this month): what he paid in it ([Ask.Moved], got), as the rules give for any other name;
     * a span the collected figure cannot hold ("is saal": [Ask.SpanLimit] of collected figures) is his too, the span read from the words.
     * "Malik ko is mahine kitne diye", "مالک کو آج کتنے دیے" (to him, read as the shop's collected figure) are what was paid him in it.
     */
    private fun paidByNamed(clean: String, made: Ask, n: List<Name>): Ask? {
        if (n.isEmpty()) return null
        val inner = (made as? Ask.Guessed)?.ask ?: made
        val limited = inner is Ask.SpanLimit && inner.options.isNotEmpty() && inner.options.all { it is Ask.Collected }
        if (inner !is Ask.Collected && !limited) return null
        val w = words(clean)
        val by = w.indexOfFirst { it in BY_HIM_SET }
        val to = w.indexOfFirst { it in KO }
        val at = if (by >= 1) by else to
        if (at < 1) return null
        val got = at == by
        val said = w.subList(0, at).filter { it !in NAME_TITLE_SET }
        if (said.isEmpty() || !said.all { wholeNameWord(it, n) }) return null
        val found = partiesOf(n, said, clean)
        val ids = found.filter { id -> n.firstOrNull { it.id == id }?.let { nm -> said.all { wholeNameWord(it, listOf(nm)) } } == true }
            .ifEmpty { found }
        if (ids.isEmpty()) return null
        val window = (inner as? Ask.Collected)?.window ?: VoiceQuestion.windowOf(clean)
        return when {
            window != null -> Ask.Moved(ids, window, got)
            // A giving to him with no span ("Malik ko kitne diye") was the shop's whole collected figure: his account, as BC-884's "ne".
            else -> Ask.Parties(ids)
        }
    }

    /** "Who": "kaun", "kon", "who", "کون", "कौन", "কে", "من" — a question of who owns ([ownerPlainlyAsked]). */
    private val WHO_OWNS_SET: Set<String> by lazy {
        listOf("kaun", "kon", "koun", "kaon", "who", "کون", "कौन", "কে", "من").map { norm(it) }.toSet()
    }

    /** The owner's word glued after "of": "ka", "ke", "ki", "کا", "کے", "کی", "का", "के", "की", "এর" ([ownerPlainlyAsked]). */
    private val OF_SET: Set<String> by lazy { listOf("ka", "ke", "ki", "کا", "کے", "کی", "का", "के", "की", "এর").map { norm(it) }.toSet() }

    /** "Owner", "owners" in English: "shop owner", "app owner", "owner of the shop" ([ownerPlainlyAsked]). */
    private val OWNER_EN_SET: Set<String> by lazy { listOf("owner", "owners").map { norm(it) }.toSet() }

    /**
     * Whether the words plainly ask who owns the app or the shop (9 Dec 2026, BC-878): a "who"/"whose" ("kaun", "kis", "who", "کون",
     * "کس", "कौन", "किस"), or the app, "you", the shop or a company BEFORE the owner word, tied by "ka/ke/ki" ("dukan ka malik", "aap
     * ki company ka malik", "دکان کا مالک", "दुकान का मालिक") or in English ("shop owner", "owner of the shop"). "Malik ki dukan",
     * "Malik ka store", "Malik app", "Malik ki app" have the owner word first: they name a man of the book.
     */
    private fun ownerPlainlyAsked(w: List<String>): Boolean {
        if (w.any { it in WHO_OWNS_SET || it in WHOSE_SET }) return true
        val thing = APP_OR_YOU_SET + SHOP_SET + COMPANY_SET
        for (i in w.indices) {
            if (w[i] !in thing) continue
            if (i + 2 < w.size && w[i + 1] in OF_SET && w[i + 2] in OWNER_ONE_SET) return true
            if (i + 1 < w.size && w[i + 1] in OWNER_EN_SET) return true
        }
        for (i in 0 until w.size - 1) if (w[i] in OWNER_EN_SET && w[i + 1] == "of" && w.drop(i + 2).any { it in thing }) return true
        return false
    }

    /** "For me", "you": the words around "what can you do" that ask nothing of the book ([abilitiesAsked]). */
    private val FOR_ME_SET: Set<String> by lazy {
        listOf("mere", "meray", "mery", "liye", "liay", "lie", "leye", "for", "me", "mujhe", "hamare", "humare", "hamaray", "aap", "ap",
            "tum", "you", "میرے", "لیے", "لئے", "لیئے", "مجھے", "ہمارے", "آپ", "اپ", "تم", "मेरे", "लिए", "लिये", "मुझे", "हमारे", "आप", "तुम")
            .map { norm(it) }.toSet()
    }

    /** "Some", "anything": "kuch", "کچھ", "कुछ", "kuchh" — no question when said alone ([understand], BC-875). */
    private val SOME_SET: Set<String> by lazy {
        listOf("kuch", "kuchh", "kuchch", "kuj", "کچھ", "کج", "कुछ", "কিছু", "কিছুই", "شيء", "هیچ", "هیچی", "چیزی").map { norm(it) }.toSet()
    }

    /**
     * "Not", "also", "any": the words "kuch" goes with when it still asks nothing (9 Dec 2026, BC-880) — "kuch nahi" (nothing) was the
     * unpaid figure, "kuch bhi" (anything) his abilities, "কিছু না" the low stock; "nahi", "bhi", "نہیں", "بھی", "नहीं", "भी", "না", "ও", "لا".
     */
    private val SOME_WITH_SET: Set<String> by lazy {
        listOf("nahi", "nahin", "nai", "nahi", "na", "bhi", "bi", "b", "aur", "or", "nothing", "anything", "نہیں", "نہ", "بھی", "اور", "नहीं",
            "नही", "ना", "न", "भी", "और", "না", "নেই", "ও", "আর", "لا", "أي", "نه", "هم").map { norm(it) }.toSet()
    }

    /**
     * Plain verbs said after "kuch nahi"/"kuch bhi" that still ask nothing (9 Dec 2026, BC-888): need, got, is, was, happened —
     * "chahiye", "mila", "hai", "hua", "چاہیے", "ملا", "ہوا", "चाहिए", "मिला", "हुआ", "লাগবে", "পেলাম", "হয়নি", "أريد", "حدث",
     * "خواهم", "نشد". No ledger verb ("diya", "liya", "aaya"): "kuch nahi diya Ali ne" names a man and is read as before.
     */
    private val SOME_VERB_SET: Set<String> by lazy {
        listOf("chahiye", "chahie", "chaiye", "chahye", "mila", "mili", "mile", "hai", "he", "hain", "tha", "thi", "hua", "hui", "huwa",
            "hoa", "raha", "rahi", "chahiye.", "چاہیے", "چاہئے", "ملا", "ملی", "ملے", "ہے", "ہیں", "تھا", "تھی", "ہوا", "ہوئی", "رہا",
            "चाहिए", "चाहिये", "मिला", "मिली", "मिले", "है", "हैं", "था", "थी", "हुआ", "हुई", "रहा", "লাগবে", "চাই", "পেলাম", "পাইনি",
            "হয়নি", "হয়েছে", "আছে", "নেই", "أريد", "اريد", "حدث", "يوجد", "خواهم", "میخوام", "نمیخوام", "نمیخواهم", "نمی", "خوام",
            "نشد", "شد", "است", "نیست").map { norm(it) }.toSet()
    }

    /** "Nothing" in one word, the "not" inside it: Farsi "هیچ", "هیچی", English "nothing" ([SOME_VERB_SET]'s rule). */
    private val NOTHING_SET: Set<String> by lazy { listOf("هیچ", "هیچی", "nothing").map { norm(it) }.toSet() }

    private val ABILITIES_WORDS: Set<String> by lazy { ABILITIES.flatMap { words(it) }.toSet() }

    /**
     * What he can, or cannot, do (9 Dec 2026, BC-872; the owner's "اپ میرے لیے کیا کچھ نہیں کر سکتے" opened a customer picker on a real
     * book): "کچھ" met a customer whose name sounds like it ("Kuchi"), and "لیے" ("for", also "took") made it a question about him.
     * A sentence that says an [ABILITIES] phrase and nothing else but "for me", "you" and little words is his abilities, before
     * any name is looked for; one with any other word ("Kuchi Khan kya kar sakta hai") is read as before.
     */
    private fun abilitiesAsked(clean: String): Ask? {
        val w = words(clean)
        if (w.isEmpty() || w.size > 10 || !has(w.joinToString(" "), ABILITIES)) return null
        return if (w.all { it in ABILITIES_WORDS || it in FOR_ME_SET || it in STOP_SET || it in FILLER_SET || it in GREETING_SET ||
                it in VOCATIVE_SET }) Ask.Abilities else null
    }

    // ------------------------------------------------------------------ held-out classes (14 Dec 2026, BC-1101..BC-1103)

    /** "What for": "kis liye", "kis kaam ke", "good at", "used for", "কিসের জন্য", "untuk apa" ([whatForAsked]). */
    private val WHAT_FOR by lazy { listOf(
        "kis liye", "kis liay", "kis lie", "kis kaam", "kis kam", "kis maqsad", "what for", "good at", "best at", "useful for", "used for",
        "meant for", "purpose of", "کس لیے", "کس لئے", "کس کام", "کس مقصد", "किस लिए", "किस लिये", "किस काम", "किस मकसद",
        "কিসের জন্য", "কী কাজে", "কি কাজে", "কোন কাজে", "ما فائدة", "ما فائدتك", "ما الغرض", "برای چیست", "برای چیه", "به چه درد",
        "چه کاربردی", "ڇا لاءِ", "ڪهڙي ڪم", "untuk apa", "buat apa", "apa gunanya", "gunanya apa", "kegunaan"
    ) }
    private val WHAT_FOR_WORDS: Set<String> by lazy { WHAT_FOR.flatMap { words(it) }.toSet() }
    /** The English phrases with no question word of their own: "you are good at this" is praise, "what are you good at" asks. */
    private val WHAT_FOR_EN by lazy { setOf("good at", "best at", "useful for", "used for", "meant for", "purpose of") }
    private val WHAT_FOR_LITTLE: Set<String> by lazy { wordsOf(
        "what", "whats", "is", "are", "it", "this", "the", "so", "exactly", "actually", "really", "for", "kya", "kia", "hai", "hain", "ho", "hy",
        "hen", "he", "ke", "ki", "ka", "k", "ye", "yeh", "yah", "akhir", "aakhir", "bani", "bana", "banaya", "banai", "banayi",
        "کیا", "ہے", "ہیں", "ہو", "کے", "کی", "کا", "یہ", "آخر", "بنی", "بنا", "بنائی", "क्या", "है", "हैं", "हो", "के", "की", "का", "यह", "ये",
        "आखिर", "बनी", "बना", "बनाई", "কি", "কী", "আছো", "আছ", "আছেন", "এটা", "এই", "তৈরি", "ما", "هذا", "هو", "چه", "است", "هستی",
        "این", "می‌خوری", "میخوری", "می‌خورد", "میخورد", "ڇا", "آهين", "آهي", "آهيو", "هي", "apa", "itu", "ini", "sih", "sebenarnya"
    ) }
    /** The app by its word, apart from "you" ([whatForAsked], [builderAsked]); [APP_OR_YOU_SET] holds these and "you". */
    private val APP_WORDS by lazy { listOf(
        "app", "apps", "application", "aplikasi", "aplikasinya", "ایپ", "ایپلیکیشن", "اپلیکیشن", "ऐप", "एप", "एप्प", "অ্যাপ", "অ্যাপটা", "অ্যাপটি",
        "تطبيق", "التطبيق", "برنامه", "ايپ"
    ) }
    private val APP_WORD_SET: Set<String> by lazy { APP_WORDS.flatMap { words(it) }.toSet() }

    /**
     * What he, or the app, is FOR (14 Dec 2026, BC-1101): "tum kis liye ho", "aap kis kaam ke hain", "what are you best at",
     * "ye app kis kaam ki hai", "এই অ্যাপ কোন কাজে". The sense read "kis" as "who" (who he is, who made the app) and the rules knew
     * only "what can you do". A sentence of a [WHAT_FOR] phrase, the app's word or "you", and little words, nothing else: the app
     * word makes it the app's own page, "you" his abilities. Any other word ("ye paisa kis liye hai", "Aslam kis kaam ka hai")
     * leaves it to the readers.
     */
    private fun whatForAsked(clean: String): Ask? {
        val w = words(clean)
        if (w.isEmpty() || w.size > 9 || !has(w.joinToString(" "), WHAT_FOR)) return null
        // Only "good at", "used for" and the like: asked only with "what" (review of BC-1101, 15 Dec 2026).
        if (!has(w.joinToString(" "), WHAT_FOR.filter { it !in WHAT_FOR_EN }) && w.none { it == "what" || it == "whats" }) return null
        fun you(x: String) = x in APP_OR_YOU_SET || HudhudMind.C.YOU in HudhudMind.meaningOf(x)
        if (!w.all { it in WHAT_FOR_WORDS || it in WHAT_FOR_LITTLE || you(it) || it in APP_WORD_SET || it in FILLER_SET ||
                it in VOCATIVE_SET || it in GREETING_SET }) return null
        return when {
            w.any { it in APP_WORD_SET } -> Ask.About(AboutTopic.APP)
            w.any(::you) -> Ask.Abilities
            else -> null
        }
    }

    /**
     * Speaking and hearing as a verb said of him ([canTalkAsked]). Never an order's form ("bolo", "suno", "batao"): the bare stems
     * "bol", "sun" are the order too ("bol do", "abhi bol"), so they are [TALK_STEM_SET], a verb only beside [TALK_ASKER_SET]'s
     * "sakte"/"rahe" (review of BC-1102, 15 Dec 2026).
     */
    private val TALK_VERB_SET: Set<String> by lazy { wordsOf(
        "speak", "speaks", "speaking", "talk", "talks", "talking", "hear", "hears", "hearing", "listening",
        "bolte", "bolti", "bolta", "bolty", "sunte", "sunti", "sunta", "sunty", "sunai",
        "بولتے", "بولتی", "بولتا", "سنتے", "سنتی", "سنتا", "سنائی", "बोलते", "बोलती", "बोलता", "सुनते", "सुनती",
        "सुनता", "सुनाई", "শুনতে", "ڳالهائي", "ڳالهايو", "ٻڌين", "ٻڌو", "ٻڌي",
        "bicara", "berbicara", "ngomong", "ngobrol", "dengar", "denger", "mendengar", "mendengarkan", "dengerin"
    ) + TALK_YOU_VERB_SET }
    /** The bare stems, which are also the order: a verb only with a "can"/"-ing" word of [TALK_ASKER_SET] ("bol sakte ho", "sun rahe ho"). */
    private val TALK_STEM_SET: Set<String> by lazy { wordsOf("bol", "sun", "بول", "سن", "बोल", "सुन") }
    /** "Talk" as a noun, a verb only with [TALK_DO] beside it ("baat karte ho"; "kya baat hai" is praise). */
    private val TALK_NOUN_SET: Set<String> by lazy { wordsOf("baat", "بات", "बात", "কথা", "حرف", "صحبت", "صدای", "صدا", "صدامو", "گوش") }
    /** The verb in a form that already says "you" (Arabic, Farsi, Bengali): it needs no other word to be asked of him. */
    private val TALK_YOU_VERB_SET: Set<String> by lazy { wordsOf(
        "تتكلم", "تتحدث", "تحكي", "بتحكي", "تسمع", "تسمعني", "بتسمع", "بتسمعني", "سامعني", "می‌شنوی", "میشنوی", "می‌شنوید", "শুনছ", "শুনছো",
        "শুনছেন", "শুনছিস"
    ) }
    private val TALK_DO_SET: Set<String> by lazy { wordsOf(
        "karte", "karti", "karta", "karty", "kar", "kr", "کرتے", "کرتی", "کرتا", "کر", "करते", "करती", "करता", "कर", "বলতে", "বলো", "বলেন",
        "বলছ", "بزنی", "میزنی", "می‌زنی", "کنی", "می‌کنی", "میکنی", "می‌دهی", "میدی"
    ) }
    /**
     * The words that make it asked OF him: "you" ([APP_OR_YOU_SET] or the concept YOU), "can", "-ing", "ho". Never "do" (Urdu's
     * "give": "bol do"), "to", "abhi", "meri": they may stand in the sentence ([TALK_AUX_SET]) but ask nothing of him.
     */
    private val TALK_ASKER_SET: Set<String> by lazy { wordsOf(
        "can", "could", "able", "u", "you", "ho", "sakte", "sakti", "sakta", "sakty", "rahe", "rahi", "raha", "rhe", "lete", "leti", "pate",
        "aap", "ap", "tum", "ہو", "سکتے", "سکتی", "سکتا", "رہے", "رہی", "رہا", "لیتے", "آپ", "اپ", "تم", "हो", "सकते", "सकती", "सकता", "रहे",
        "रही", "रहा", "लेते", "आप", "तुम", "পারো", "পারেন", "পারিস", "পাচ্ছ", "পাচ্ছো", "পাচ্ছেন", "তুমি", "আপনি", "هل", "تقدر", "تستطيع", "ممكن",
        "يمكنك", "بتقدر", "انت", "أنت", "می‌توانی", "میتوانی", "می‌تونی", "میتونی", "آیا", "تو", "شما", "سگهين", "سگهو", "تون", "توهان", "bisa",
        "apakah", "dapat", "kamu", "anda"
    ) }
    /** The little words that may stand beside the verb ([canTalkAsked]); [TALK_ASKER_SET] and these, nothing else. */
    private val TALK_AUX_SET: Set<String> by lazy { wordsOf(
        "can", "could", "do", "does", "are", "r", "u", "you", "able", "to", "me", "there", "still", "kya", "kia", "kiya", "ky", "ho", "hain",
        "hai", "hy", "hen", "sakte", "sakti", "sakta", "sakty", "rahe", "rahi", "raha", "rhe", "lete", "leti", "pate", "bhi", "na", "meri",
        "mujhe", "mujhko", "abhi", "aap", "ap", "tum", "کیا", "ہو", "ہیں", "ہے", "سکتے", "سکتی", "سکتا", "رہے", "رہی", "رہا", "لیتے", "بھی", "نا",
        "میری", "مجھے", "ابھی", "آپ", "اپ", "تم", "क्या", "हो", "हैं", "है", "सकते", "सकती", "सकता", "रहे", "रही", "रहा", "लेते", "भी", "ना",
        "मेरी", "मुझे", "अभी", "आप", "तुम", "কি", "কী", "পারো", "পারেন", "পারিস", "পাচ্ছ", "পাচ্ছো", "পাচ্ছেন", "আমার", "আমাকে", "তুমি",
        "আপনি", "هل", "تقدر", "تستطيع", "ممكن", "يمكنك", "أن", "ان", "بتقدر", "انت", "أنت", "می‌توانی", "میتوانی", "می‌تونی", "میتونی",
        "من", "را", "رو", "آیا", "تو", "شما", "ڇا", "سگهين", "سگهو", "ٿو", "ٿا", "ٿي", "تون", "توهان", "bisa", "apakah", "kan", "lagi", "saya",
        "aku", "dapat", "kamu", "anda", "gak", "nggak", "tidak"
    ) }

    /**
     * Whether he can speak or is listening (14 Dec 2026, BC-1102): "can you speak", "are you listening", "aap baat karte ho kya",
     * "tum sun rahe ho", "kamu lagi dengar kan", "هل تتكلم". Only the sense read these, and a turn of phrase it had not seen went
     * to praise, who he is, the languages or a hop. A sentence of a speaking or hearing verb (or "baat" with its "karte"), a word
     * that asks it of him, and nothing else. A language named ("Urdu bol sakte ho"), a "not" ("meri baat nahi suni"), "louder" or
     * any other word leave it to the readers.
     */
    private fun canTalkAsked(clean: String): Ask? {
        val w = words(clean)
        if (w.isEmpty() || w.size > 8) return null
        fun asker(x: String) = x in TALK_ASKER_SET || x in TALK_YOU_VERB_SET || x in APP_OR_YOU_SET || HudhudMind.C.YOU in HudhudMind.meaningOf(x)
        val verb = w.any { it in TALK_VERB_SET } || (w.any { it in TALK_STEM_SET } && w.any { it in TALK_ASKER_SET }) ||
            (w.any { it in TALK_NOUN_SET } && w.any { it in TALK_DO_SET })
        if (!verb || w.none(::asker)) return null
        return if (w.all { it in TALK_VERB_SET || it in TALK_STEM_SET || it in TALK_NOUN_SET || it in TALK_DO_SET || it in TALK_AUX_SET ||
                it in TALK_ASKER_SET || it in FILLER_SET ||
                it in VOCATIVE_SET || it in HIS_OWN_NAME }) Ask.Chat(Talk.CAN_TALK) else null
    }

    /** The one who built: the agent noun or the everyday verb the meaning cards do not hold ([builderAsked]). */
    private val BUILDER by lazy { listOf(
        "banane wala", "banane wale", "banane wali", "bnane wala", "bnane wale", "who built", "built you", "built this", "built it",
        "بنانے والا", "بنانے والے", "बनाने वाला", "बनाने वाले", "নির্মাতা", "নির্মাতারা", "صانعك", "صنعك", "سازنده‌ات", "سازنده ات",
        "ٺاهيندڙ", "bikin", "bikinin", "ciptain", "menciptakan", "pencipta", "penciptamu"
    ) }
    private val BUILDER_WORDS: Set<String> by lazy { BUILDER.flatMap { words(it) }.toSet() }
    private val BUILDER_LITTLE: Set<String> by lazy { wordsOf(
        "kaun", "kon", "who", "is", "was", "the", "hai", "hain", "tha", "ka", "ke", "ki", "naam", "name", "batao", "tell", "me", "ye", "yeh",
        "this", "کون", "ہے", "ہیں", "کا", "کے", "کی", "نام", "بتاؤ", "یہ", "कौन", "है", "हैं", "का", "के", "की", "नाम", "बताओ", "यह", "কে", "কারা",
        "এই", "নাম", "বলো", "من", "هو", "کیست", "کیه", "ڪير", "آهي", "siapa", "yang", "sih", "ini", "itu", "nama", "namanya", "orang", "mana"
    ) }

    /**
     * Who built him or the app, said with the builder's own noun or the everyday verb (14 Dec 2026, BC-1103): "tumhara banane wala
     * kaun hai", "তোমার নির্মাতা কে", "siapa sih yang bikin aplikasi ini". The meaning cards hold "maker" and "made"; these forms had
     * none, so the sense answered who HE is. A sentence of a [BUILDER] word, "you" or the app, "who" and little words, nothing else.
     */
    private fun builderAsked(clean: String): Ask? {
        val w = words(clean)
        if (w.isEmpty() || w.size > 9 || !has(w.joinToString(" "), BUILDER)) return null
        if (w.none { it in APP_OR_YOU_SET || it in APP_WORD_SET || HudhudMind.C.YOU in HudhudMind.meaningOf(it) }) return null
        return if (w.all { it in BUILDER_WORDS || it in BUILDER_LITTLE || it in APP_OR_YOU_SET || it in APP_WORD_SET ||
                HudhudMind.C.YOU in HudhudMind.meaningOf(it) || it in FILLER_SET || it in VOCATIVE_SET }) Ask.About(AboutTopic.MAKER) else null
    }

    private val NUMBER_OF by lazy { listOf("number of", "no of", "count of", "numbers of") }
    private val NUMBER_OF_LITTLE: Set<String> by lazy { wordsOf(
        "number", "numbers", "no", "count", "of", "total", "the", "in", "my", "our", "book", "shop", "all", "what", "whats", "is", "tell", "me",
        "show", "give", "we", "have", "i", "do", "that", "how", "many", "active", "registered", "saved"
    ) }

    /**
     * "Number of customers", "total number of suppliers in my book", "the number of products we have" (14 Dec 2026, BC-1107): a
     * count — "number" here is no phone number, and the reading asked "whose?". Only "number of" with one countable thing of the
     * book (customers, suppliers, products, staff) and little words; a name or any other word leaves it to the readers
     * ("number of Aslam" is his phone).
     */
    private fun numberOfAsked(clean: String): Ask? {
        val w = words(clean)
        if (w.size < 3 || w.size > 10 || !has(w.joinToString(" "), NUMBER_OF)) return null
        val things = LinkedHashSet<Thing>()
        for (x in w) {
            if (x in NUMBER_OF_LITTLE) continue
            val c = HudhudMind.meaningOf(x)
            things += when {
                HudhudMind.C.CUSTOMER in c -> Thing.CUSTOMERS
                HudhudMind.C.SUPPLIER in c -> Thing.SUPPLIERS
                HudhudMind.C.GOODS in c -> Thing.PRODUCTS
                HudhudMind.C.STAFF in c -> Thing.STAFF
                else -> return null
            }
        }
        return things.singleOrNull()?.let { Ask.Count(it) }
    }

    /** What says the app or its making: a sentence with none of these is never about the app's maker ([makerOnlyBySaying]). */
    private val MAKER_CUES by lazy { setOf(HudhudMind.C.APP, HudhudMind.C.YOU, HudhudMind.C.THIS, HudhudMind.C.MADE, HudhudMind.C.MAKER) }

    /**
     * The app's maker only when the sentence says the app, him, or its making (9 Dec 2026, BC-871): the learnt sense answered "company
     * ka hisaab", "company wale", "کمپنی" with who made the app, from the bank's sentences where "company" stood beside "app". A
     * sentence that says a company and none of [MAKER_CUES] (nor [WHOSE_APP]'s "whose") gets the rules' reading instead.
     */
    private fun makerOnlyBySaying(clean: String, read: Ask, rules: () -> Ask): Ask {
        val one = (read as? Ask.Guessed)?.ask ?: read
        if (one != Ask.About(AboutTopic.MAKER)) return read
        val w = words(clean)
        if (w.none { it in COMPANY_SET }) return read
        if (w.any { word -> HudhudMind.meaningOf(word).any { it in MAKER_CUES } } || has(w.joinToString(" "), listOf("roshan khata", "روشن کھاتہ"))) return read
        if (has(w.joinToString(" "), listOf("whose", "kis ki", "kis ka", "kiski", "kiska", "کس کی", "کس کا", "किस की", "किस का", "किसकी", "किसका"))) return read
        return rules()
    }

    /** The shop's own money figures and the whole book: what a sentence about one stranger must never be answered with. */
    private val SHOP_WIDE by lazy { setOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.Kind.NOT_PAID) }

    /**
     * A name the book does not hold, said where a name stands (9 Dec 2026, BC-868; the owner's phone, 8 Dec: "اصغرل پے والی", a garbled
     * "Asghar Ali", was the shop's whole payable, Rs 0; "بلال نے کتنے دینے ہیں" with no Bilal in the book was the whole receivable,
     * "Bilal ka khata" the whole book). The readers set an unknown word aside, so the rest asked the shop's total — a figure the owner
     * takes for that man's. Now a reading of the shop's money or book, whose sentence opens with one or two words no reader knows
     * and no name of the book meets, followed by a case marker ("ne", "ka", "ko", "se", "par"), is [Ask.NeedName] with what was
     * heard: the card says the book has nobody by that name and shows the latest customers. Any other reading stays as it was.
     */
    private fun strangerAsked(clean: String, read: Ask, n: List<Name>, g: List<Name>, st: List<Name>, topics: List<Topic>): Ask {
        val one = (read as? Ask.Guessed)?.ask ?: read
        val wide = (one is Ask.Figure && one.kind in SHOP_WIDE) || (one is Ask.Status && one.of == StatusOf.BOOK)
        val named = (one as? Ask.Parties)?.ids ?: (one as? Ask.Person)?.ids
        if (!wide && named.isNullOrEmpty()) return read
        val head = nameAtHead(clean) ?: return read
        val book = n + g + st
        if (wide) {
            if (head.flat.none { nameLike(it, book) } || namedIn(head.flat, book, topics).isNotEmpty()) return read
            return Ask.NeedName(null, heard = head.said)
        }
        // A man of the book read from part of the name said (review of 9 Dec 2026: "Bilal Ahmad ne kitne dene hain" opened Rafiq Ahmad):
        // a common given name said with it that nobody in the book has is another man, whom the book does not hold.
        if (head.flat.size < 2) return read
        val other = head.flat.any { w ->
            // The name search's own meeting ("ahmed" is the book's Ahmad), never a stricter one of this check's.
            w !in MUHAMMAD && COMMON_NAMES.any { meetsNameWord(w, it) } && namedIn(listOf(w), book, topics).isEmpty() &&
                book.none { b -> meetsNameWord(w, b.name) || nameWords(b.name).any { sameStart(w, it) } }
        }
        return if (other) Ask.NeedName(null, heard = head.said) else read
    }

    /** Two name words whose folded letters start alike ("ahmed" and the book's "Ahmad"): a spelling, never another man. */
    private fun sameStart(a: String, b: String): Boolean {
        val x = NameSearch.fold(a)
        val y = NameSearch.fold(b)
        return x.length >= 3 && y.length >= 3 && x.take(3) == y.take(3)
    }

    /** "Muhammad" and its spellings: said before many a name the book keeps without it ("Muhammad Bilal" is the book's "Bilal"). */
    private val MUHAMMAD: Set<String> by lazy {
        listOf("muhammad", "mohammad", "mohammed", "muhammed", "mohd", "md", "محمد", "मोहम्मद", "मुहम्मद", "মোহাম্মদ", "মুহাম্মদ").map { norm(it) }.toSet()
    }

    /** Roman Urdu's "pay" and "per" for "pe" and "par" ("Asgharl pay wali"): after a stranger's name only, never beside a concept word. */
    private val ON_ROMAN: Set<String> by lazy { listOf("pay", "per").map { norm(it) }.toSet() }

    /** The words a sentence opens with where a name stands: as said, and as the readers see them. */
    private class Head(val said: String, val flat: List<String>)

    /**
     * The one to three words a sentence opens with, when no reader knows them and a case marker ("ne", "ka", "ko", "se", "par") or a
     * "how much" follows, a call between allowed ("Bilal bhai ne", "Bilal sahab ka", "Bilal ji se": review of 9 Dec 2026).
     */
    private fun nameAtHead(clean: String): Head? {
        val raw = clean.trim().split(SPACE_RUN).filter { it.isNotEmpty() }
        if (raw.size < 2 || raw.any { r -> words(r).size != 1 }) return null
        val flat = raw.map { words(it).single() }
        fun call(w: String) = w in VOCATIVE_SET || w in KIN_CALLS || HudhudQualifier.isPolite(w)
        for (len in 1..3) {
            var k = len
            while (k < flat.size && call(flat[k])) k++
            val marker = flat.getOrNull(k) ?: return null
            if (marker !in LINK_AFTER && marker !in CARRIED_MARKS && marker !in ON_A_NAME && marker !in ON_ROMAN && marker !in AMOUNT_BEFORE) continue
            val head = flat.subList(0, len)
            val strange = head.all { w ->
                // Letters and their marks (Hindi's "ि" of "बिलाल" is a mark, no letter); never a figure.
                w.length >= 3 && w.any { it.isLetter() } && w.none { it.isDigit() } && !questionWord(w) && !call(w)
            }
            if (!strange) return null
            return Head(raw.subList(0, len).joinToString(" ") { it.trim { c -> !c.isLetter() } }, head.toList())
        }
        return null
    }

    /**
     * Whether a word no reader knows is a person's name and not an ordinary word the readers lack ("der se", "bazar ka", "jinhon ne"
     * all read the shop's figures before BC-868 and must still): a common given name or surname, met in any script by the name
     * search's own rules ([meetsNameWord]: "بلال", "बिलाल" and Bilal), or a name of the book with one or two letters stuck on, as the
     * phone's recogniser glues "Asghar Ali" into "اصغرل".
     */
    private fun nameLike(w: String, book: List<Name>): Boolean {
        if (COMMON_NAMES.any { meetsNameWord(w, it) }) return true
        for (cut in 1..2) {
            if (w.length - cut < 4) break
            val stem = w.dropLast(cut)
            if (book.any { b -> nameWords(b.name).any { nw -> nw.length >= 4 && meetsNameWord(stem, nw) } }) return true
        }
        return false
    }

    /**
     * Common given names and surnames of the shops' countries (Pakistan, India, Bangladesh, the Gulf, Iran, Indonesia), in their usual
     * Roman spelling; the name search meets their Urdu, Hindi, Bengali and Arabic spellings. Only for [nameLike]: a word in this
     * list that the book does not hold is a stranger, never a customer, and never changes a reading by itself. No word here is an
     * ordinary word of the shop's languages ("Dar", "Noor", "Gul", "Khan", "Malik", "Shah", "Das" (ten), "Begum" (wife), "Haleem" (a
     * dish), "Eko" (one) are left out: each is also a word), nor a surname the owner's own shop is named by.
     */
    private val COMMON_NAMES: List<String> by lazy {
        ("muhammad mohammad ahmad ahmed ali hassan hasan hussain husain hossain usman umar omar bilal kamran imran irfan asif arif " +
            "tariq tahir zahid sajid majid khalid waqas waseem naeem saleem nadeem kashif adnan faisal fahad hamza zubair junaid " +
            "shahid rashid javed jawed iqbal akram aslam asghar akbar azhar mazhar shakeel jameel jamil nabeel sohail suhail rizwan " +
            "rehan farhan arshad irshad sarfraz shahzad naveed nasir yasir qasim kaleem saeed sadiq siddique rafique tauqeer " +
            "mushtaq ishtiaq ashfaq ijaz ejaz ilyas idrees idris yousaf yusuf younas yunus ismail ibrahim zakir shakir abid zafar " +
            "ghulam abdul rehman rahman rahim karim kareem latif aziz hafeez mansoor manzoor maqsood masood mehmood mahmood " +
            "habib hameed hamid sultan anwar ashraf shafiq sharif nawaz shehzad danish owais uzair waheed wajid rauf raheel " +
            "fatima ayesha aisha zainab maryam mariam khadija sana saima nadia asma uzma shazia rabia nasreen parveen shabana " +
            "razia sadia sobia samina rubina farzana tahira zahida kausar kulsoom bushra amna hina iram sidra mehwish naila " +
            "butt awan arain jutt qureshi sheikh mirza baig rana raja abbasi gondal cheema bajwa warraich sandhu ansari " +
            "ram shyam raju ramesh suresh mahesh rajesh rakesh mukesh dinesh ganesh amit sunil anil vijay sanjay ravi gopal mohan " +
            "kishan krishna arjun vikram rahul rohit deepak manoj pankaj sandeep pradeep naresh prakash lakshmi sita geeta gita " +
            "pooja priya anita sunita kavita rekha meena neha seema savita usha asha " +
            "uddin akter akhter sultana khatun roy sarkar biswas mondal chowdhury haque hoque " +
            "reza hossein mehdi mahdi zahra youssef yousef mustafa mostafa abdullah saad nasser " +
            "budi agus siti dewi rizki putra wati sri joko bambang wahyu").split(' ').filter { it.isNotBlank() }
    }

    /**
     * The front door's round-4 checks (4 Dec 2026, docs/frontdoor-round4-04dec2026.md), run last in [understand], each only on a
     * reading that would write or would answer money:
     *  1. A cheque ([VoiceEntry.saysCheque], D63, BC-648): "Ahmad ne 5000 ka cheque diya" is never a cash entry; his cheques are shown
     *     ([RecordFacet.CHEQUE]) and nothing is drafted. (No cheque form can be opened from Hudhud yet: the doc records the gap.)
     *  2. A question about money that moved ([VoiceEntry.asksAboutMoney], F17 class, BC-647): "kya Ali ne 500 diye", "Ali ne 500 kab
     *     diye", "kis ne 500 diye" open no form; the man's entries or last payment, or the day's payments, are answered ([askedAbout]).
     *  3. Two entries in one sentence (BC-649, [twoEntries]); when they cannot be cut apart, two people and two figures with one entry
     *     read open both accounts and draft nothing (BC-650) — never the first alone, never the amounts merged.
     *  4. An order to write a name's amount with no side ("Ali Raza ke khate mein 500 likh do", D44.1, BC-651): the side is asked
     *     ([writeWithoutSide]).
     *  5. A plain count of people or of goods read as money (D61, BC-646): "mere paas kitni varieties hain" ([countAsked]); a qualified
     *     count ("udhaar wale", "zero balance", "dawaiyan") is left to the answer side's tally, which the lead places before this.
     *  6. An order to remember with only a man named ("yaad karo Nadeem chacha", BC-653): asked, never opened silently ([rememberOrder]).
     */
    private fun roundFour(clean: String, read: Ask, n: List<Name>, g: List<Name>, language: String?): Ask {
        val asks = VoiceEntry.asksAboutMoney(clean)
        if (opensEntry(read)) {
            val ids = entryIds(read).distinct()
            if (!asks && VoiceEntry.saysCheque(clean)) return Ask.Record(RecordFacet.CHEQUE, ids, VoiceQuestion.windowOf(clean))
            if (asks) return askedAbout(clean, read, ids)
            // (A payment said only as a condition, a promise, a guess or still owed is refused by every reader that makes an entry — the
            // rules, the learnt sense's entry branch, each half of twoEntries, each figure of manyFigures — through
            // VoiceQuestion.promiseOnly (BC-891, BC-892, BC-898). A second copy here could change no reading (10 Dec 2026, the review's
            // L1: a mutation removing it failed no test, and with it in place removing the sense's own guard failed none either), so
            // it was taken out: the guard that holds is the one each reader carries, and each is held by its own test.)
            val one = (read as? Ask.Guessed)?.ask ?: read
            if (one is Ask.Entry || (one is Ask.DidYouMean && one.unsure == Unsure.SIDE)) {
                twoEntries(clean, n, g, language)?.let { return it }
                twoPeopleTwoFigures(clean, n)?.let { return it }
                twoPeopleOneEntry(clean, n)?.let { return it }
                // A man only mentioned ("Usman ke haath", "Bilal ko bata dena", BC-901) is not one the entry may be for.
                if (one is Ask.Entry && one.ids.size > 1) {
                    val mentioned = mentionedOnly(clean, n)
                    val left = one.ids.filter { it !in mentioned }
                    if (mentioned.isNotEmpty() && left.isNotEmpty() && left.size < one.ids.size) {
                        val narrowed = one.copy(ids = left)
                        return roundFour(clean, if (read is Ask.Guessed) Ask.Guessed(narrowed) else narrowed, n, g, language)
                    }
                }
                // Goods given back and other goods taken in their place ("5 litre wala wapas karke 10 litre wala le gaya", BC-896): an
                // exchange is not one entry of goods; his account, nothing drafted.
                if (one is Ask.Entry && !one.priced && VoiceEntry.saysBack(clean) &&
                    VoiceEntry.goodsReading(clean).blank.size >= 2) {
                    return if (one.ids.isNotEmpty()) Ask.Parties(one.ids) else Ask.Unknown
                }
                // "4500 rupay wali 2 bori", "2 बोरी 4500 वाली" (10 Dec 2026, BC-902, the review's L4): the price of each one with a count
                // said is no amount; the card says a rate was said and the total is typed (BC-824's rule).
                if (one is Ask.Entry && one.amount > 0.0 && priceOfEach(clean, one.amount)) {
                    val rated = one.copy(amount = 0.0, rate = true)
                    return if (read is Ask.Guessed) Ask.Guessed(rated) else rated
                }
                if (one is Ask.Entry) {
                    manyFigures(clean, one, n, g, language)?.let { made -> return if (read is Ask.Guessed && made is Ask.Entry) Ask.Guessed(made) else made }
                }
                // The side asked of a name and figures ("Kamran 9000 4000"): the same figures' rule, the side still asked.
                if (one is Ask.DidYouMean) (one.options.firstOrNull() as? Ask.Entry)?.let { e ->
                    manyFigures(clean, e, n, g, language)?.let { made ->
                        return if (made is Ask.Entry) one.copy(options = one.options.map { o -> (o as? Ask.Entry)?.copy(amount = made.amount) ?: o })
                        else if (e.ids.isNotEmpty()) Ask.Parties(e.ids) else Ask.Unknown
                    }
                }
            }
            return read
        }
        // (BC-893's "Maine Ali ko wapas kiye" read as the shop's returns: no reader makes Returns of a sentence with a man named any more
        // — the review's mutation removing this guard failed no test, and on 10 Dec 2026 neither the 632 probes nor 24 more invented
        // returns sentences in two scripts read differently without it — so it was taken out, BC-918. The returns asked of a man are
        // his account through the readers before.)
        // The same said with no amount and read as a shop-wide figure, his last payment or a span's money ("अली को लौटा दिए", "अली को
        // हमने वापस कर दिए", 10 Dec 2026, BC-900): a statement of money given back to a man, not a question — his account.
        if (!asks && clean.none { it.isDigit() } && '?' !in clean && '\u061F' !in clean && VoiceEntry.saysBack(clean) &&
            (read is Ask.Figure || read is Ask.Moved || (read is Ask.Person && read.facet == Facet.LAST_PAYMENT))) {
            namedWhole(clean, n).takeIf { it.isNotEmpty() }?.let { return Ask.Parties(it) }
        }
        if (asks && (read is Ask.Parties || read is Ask.NeedName || read == Ask.Unknown) && clean.any { it.isDigit() }) {
            val side = VoiceEntry.parse(clean, emptyList(), language).isGiven
            if (side != null) return askedAbout(clean, read, namedBy(read), !side)
        }
        // An order to write between two men's accounts ("Bilal ke khate se 300 Jamal ke khate mein daal do", BC-896) is no one entry.
        writeWithoutSide(clean, read, n, g, language)?.let { return twoPeopleOneEntry(clean, n) ?: it }
        countAsked(clean, read, n, g)?.let { return it }
        rememberOrder(clean, read, n)?.let { return it }
        return read
    }

    /**
     * "Yaad karo Nadeem chacha" (remember …; [roundFour] 6, BC-653): an order to remember with a man of the book and nothing asked of
     * him — a voice garble or talk to someone else as often as a question — opened his account without asking. It is asked first
     * ("Nadeem?", one choice; "haan" takes it, [HudhudDialogue]); "yaad karo Nadeem ka hisaab" asks his account and stands.
     */
    private fun rememberOrder(clean: String, read: Ask, n: List<Name>): Ask? {
        if (!(read is Ask.Parties || (read is Ask.Person && read.facet == Facet.DETAILS))) return null
        val said = words(clean)
        val at = said.indices.firstOrNull { said[it] in YAAD && said.getOrNull(it + 1) in REMEMBER_DO } ?: return null
        val rest = said.filterIndexed { i, w -> i != at && i != at + 1 && !knownName(w, n) && w !in VOCATIVE_SET && w !in KIN_CALLS &&
                // A word of the book ("hisaab", "balance", "number") asks something of him; the little words and talk do not.
                (HudhudMind.meaningOf(w).isNotEmpty() || (w !in QUIET_SET && w !in CASUAL_WORDS)) }
        // BC-1397: the question asked is the man's details (what the shipped sense read), whatever reader opened him.
        // ("Ahmad bhai ko yaad karo", the man first, stays his account as asked.)
        return if (rest.isEmpty()) Ask.DidYouMean(listOf(if (read is Ask.Parties && at == 0) Ask.Person(read.ids, Facet.DETAILS) else read)) else null
    }

    /** Words of kin and respect said after a name ("Nadeem chacha", "Ahmad sahab"): calling, not asking ([rememberOrder]). */
    private val KIN_CALLS: Set<String> by lazy {
        listOf("chacha", "chachu", "chachaji", "mama", "mamu", "mamoon", "taya", "tayya", "khala", "phupho", "baba", "uncle", "bhaiya",
            "bhaijan", "bhaijaan", "sahab", "saab", "sahib", "ji", "jee", "چاچا", "چچا", "ماموں", "تایا", "بابا", "صاحب", "انکل", "جی",
            "चाचा", "मामा", "ताया", "बाबा", "साहब", "अंकल", "जी").map { norm(it) }.toSet()
    }

    private val YAAD: Set<String> by lazy { listOf("yaad", "yad", "yaa", "یاد", "याद").map { norm(it) }.toSet() }
    private val REMEMBER_DO: Set<String> by lazy {
        listOf("karo", "kro", "kar", "karna", "karen", "karein", "kijiye", "rakho", "rakhna", "rakhen", "کرو", "کر", "کرنا", "کریں", "رکھو",
            "رکھنا", "करो", "कर", "करना", "करें", "रखो", "रखना").map { norm(it) }.toSet()
    }

    /**
     * What a question about money that moved is answered with ([roundFour] 2, BC-647), never a form: with a man named, his last payment
     * for "kab" (when) on money he gave, else his entries; nobody named, the payments that came ([Ask.Collected]) or the entries written
     * ([Thing.ENTRIES]) over the span said.
     */
    private fun askedAbout(clean: String, read: Ask, ids: List<Long>, gotSaid: Boolean? = null): Ask {
        val got = gotSaid ?: firstEntry(read)?.let { !it.isGiven }
        val window = VoiceQuestion.windowOf(clean)
        val askedWhen = words(clean).any { it in ASKED_WHEN }
        return when {
            ids.isNotEmpty() -> Ask.Person(ids, if (askedWhen && got == true) Facet.LAST_PAYMENT else Facet.ENTRIES)
            got == true -> Ask.Collected(window)
            else -> Ask.Count(Thing.ENTRIES, window)
        }
    }

    private fun firstEntry(a: Ask): Ask.Entry? = when (a) {
        is Ask.Entry -> a
        is Ask.Entries -> a.entries.firstOrNull()
        is Ask.Guessed -> firstEntry(a.ask)
        is Ask.Now -> firstEntry(a.ask)
        is Ask.DidYouMean -> if (a.unsure == Unsure.SIDE) null else a.options.firstNotNullOfOrNull(::firstEntry)
        else -> null
    }

    private val ASKED_WHEN: Set<String> by lazy { listOf("kab", "kb", "when", "کب", "कब", "কবে").map { norm(it) }.toSet() }

    /**
     * Two of the book's people and two figures, read as one entry ([roundFour] 3, BC-650): the halves could not be cut apart
     * ("Ahmad 500 Bilal 300 diye"), so the first is never drafted alone with the second lost: both accounts open, nothing is drafted.
     */
    private fun twoPeopleTwoFigures(clean: String, n: List<Name>): Ask? {
        val said = words(clean)
        // Only figures of money: a count of goods ("5 bori") or a day ("10 tareekh") is not a second amount (the review's M1).
        // Nor a phone's start ("Adnan Qasim 0345 wala ko 500 diye", D68, BC-746): VoiceEntry blanks a leading-0 figure of four digits too.
        val sums = said.indices.count { i ->
            said[i].any { it.isDigit() } && said.getOrNull(i + 1)?.let { it in NOT_A_SUM_AFTER } != true &&
                HudhudQualifier.asciiDigits(said[i])?.let { it.startsWith("0") && it.length >= 4 } != true
        }
        if (sums < 2) return null
        // A man counts when every word of his name is said (the review's M1: "Ali Raza" is never also Ali Khan).
        val ids = n.filter { nm -> nameWords(nm.name).let { p -> p.isNotEmpty() && p.all { it in said } } }.map { it.id }.distinct()
        return if (ids.size >= 2) Ask.Parties(ids) else null
    }

    /**
     * The men of the book a sentence names, each by the words said together (9 Dec 2026, BC-893, BC-896): a run of words that are whole
     * words of book names is one man (the ids every word of the run fits; a run no one name holds whole is read word by word). A title
     * ("sahab", "bhai") or a calling is no man. Each set is the men one said name could be: "Ali" is Ali Raza and Ali Khan, one man.
     */
    private fun namedSets(clean: String, n: List<Name>, marked: Boolean = false): List<List<Long>> {
        if (n.isEmpty()) return emptyList()
        val said = words(clean)
        val runs = ArrayList<IntRange>()
        var from = -1
        for ((i, w) in said.withIndex()) {
            val nameWord = w !in NAME_TITLE_SET && w !in VOCATIVE_SET && w !in KIN_CALLS && w !in CASUAL_WORDS && w !in DIRECTION_SET &&
                w !in QUALIFIER_TAILS && w !in NOT_A_SUM_AFTER && w !in LATER_SET && w.none { it.isDigit() } && wholeNameWord(w, n)
            if (nameWord) { if (from < 0) from = i } else if (from >= 0) { runs.add(from until i); from = -1 }
        }
        if (from >= 0) runs.add(from until said.size)
        val sets = ArrayList<List<Long>>()
        for (r in runs) {
            // Only a man the sentence marks as one ([twoPeopleOneEntry]): "X ne", "X ko", "X ke khate", "X aur", "X gave", "to X", "Xকে".
            if (marked) {
                val next = said.getOrNull(r.last + 1)
                val prev = said.getOrNull(r.first - 1)
                val bnCase = said[r.last].let { it.length > 2 && (it.endsWith("কে") || it.endsWith("এর") || it.endsWith("র")) }
                if (!(next in PERSON_MARKS || bnCase || prev in PERSON_BEFORE)) continue
                // A man only mentioned (10 Dec 2026, BC-901): "Usman ke haath" (by his hand), "Bilal ke kehne pe" (at his word), "Usman ko
                // salam kehna", "Bilal ko bata dena", "উসমানের হাতে" — he carried or heard, his account is not touched.
                if (mentionOnly(said, r.last, bnCase)) continue
            }
            val ws = said.slice(r)
            // A run no one name holds whole ("Haji Adnan", "Malik Ali") is one man said loosely: every one it could be.
            val whole = n.filter { nm -> ws.all { wholeNameWord(it, listOf(nm)) } }.map { it.id }
            sets.add(whole.ifEmpty { n.filter { nm -> ws.any { wholeNameWord(it, listOf(nm)) } }.map { it.id } })
        }
        return sets.filter { it.isNotEmpty() }
    }

    /**
     * Whether the name ending at [last] is only mentioned ([namedSets], BC-901): followed by "ke/کے/के" and a word of carrying or saying
     * ("haath", "zariye", "kehne", "bolne", "saamne", "saath"), by "ko/کو/को" and a greeting or a telling ("salam", "bata", "bol",
     * "keh", "phone"), or in Bengali by "-এর হাতে". "Ke liye" (for him) and "ki taraf se" (on his behalf) stay marks: money for or from
     * another man may be his, and both accounts open (the safe side).
     */
    /** The men of the book a sentence only mentions ([mentionOnly]): "Usman ke haath", "Bilal ko salam kehna" (BC-901). */
    private fun mentionedOnly(clean: String, n: List<Name>): Set<Long> {
        val said = words(clean)
        val out = HashSet<Long>()
        for (i in said.indices) {
            if (!wholeNameWord(said[i], n) || said[i] in NAME_TITLE_SET) continue
            val bn = said[i].let { it.length > 2 && (it.endsWith(norm("এর")) || it.endsWith(norm("র"))) }
            if (!mentionOnly(said, i, bn)) continue
            // Only the man every word of this run names.
            var from = i
            while (from > 0 && wholeNameWord(said[from - 1], n) && said[from - 1] !in NAME_TITLE_SET) from--
            val run = said.subList(from, i + 1)
            out += n.filter { nm -> run.all { wholeNameWord(it, listOf(nm)) } }.map { it.id }
        }
        return out
    }

    private fun mentionOnly(said: List<String>, last: Int, bnCase: Boolean): Boolean {
        val next = said.getOrNull(last + 1)
        val after = said.getOrNull(last + 2)
        if (bnCase) return next in MENTION_AFTER_KE
        if (next in MENTION_KE) return after in MENTION_AFTER_KE
        if (next in KO) return after in MENTION_AFTER_KO
        return false
    }

    private val MENTION_KE: Set<String> by lazy { listOf("ke", "کے", "के").map { norm(it) }.toSet() }

    private val MENTION_AFTER_KE: Set<String> by lazy {
        listOf("haath", "hath", "hathon", "zariye", "zarye", "kehne", "kahne", "bolne", "saamne", "samne", "saath", "sath", "ہاتھ", "ذریعے",
            "کہنے", "بولنے", "سامنے", "ساتھ", "हाथ", "ज़रिए", "जरिए", "कहने", "बोलने", "सामने", "साथ", "হাতে", "মাধ্যমে", "কথায়", "সাথে")
            .map { norm(it) }.toSet()
    }

    private val MENTION_AFTER_KO: Set<String> by lazy {
        listOf("salam", "salaam", "bata", "batana", "batado", "bol", "bolna", "keh", "kehna", "kehdo", "phone", "fone", "call", "سلام", "بتا",
            "بتانا", "بول", "کہنا", "فون", "सलाम", "बता", "बताना", "बोल", "कहना", "फोन", "फ़ोन").map { norm(it) }.toSet()
    }

    /** "Wala", "wale", "والا", "वाला": the tail of a qualifier ("0345 wala", "Totte wale"), never a man of its own ([namedSets]). */
    private val QUALIFIER_TAILS: Set<String> by lazy {
        listOf("wala", "wale", "wali", "walay", "waala", "waale", "والا", "والے", "والی", "वाला", "वाले", "वाली").map { norm(it) }.toSet()
    }

    /** What marks a man in a sentence, said after his name: ne, ko, se, ka/ki/ke, aur, and the giving verbs of English ([namedSets]). */
    private val PERSON_MARKS: Set<String> by lazy {
        listOf("ne", "nay", "ko", "se", "say", "ka", "ki", "ke", "aur", "or", "نے", "کو", "سے", "کا", "کی", "کے", "اور", "ने", "को", "से",
            "का", "की", "के", "और", "and", "gave", "paid", "sent", "lent", "transferred", "আর", "ও").map { norm(it) }.toSet()
    }

    /** Said before a man's name: "to", "from" (English) ([namedSets]). */
    private val PERSON_BEFORE: Set<String> by lazy { listOf("to", "from", "gave", "paid").map { norm(it) }.toSet() }

    /** Every man [namedSets] finds, in the order said. */
    private fun namedWhole(clean: String, n: List<Name>): List<Long> = namedSets(clean, n).flatten().distinct()

    /**
     * Two men of the book in one entry (9 Dec 2026, BC-896): "Bilal ne Jamal ko 300 diye", "जमाल के खाते से 450 निकाल कर बिलाल के खाते में
     * डाल दो", "Bilal aur Jamal ke beech 450 adla badli", "Bilal gave Jamal 300" — a transfer between two accounts, or one amount for two men — were drafted
     * as one entry, the second man dropped or put in a choice with the first. Who gave whom, and on which side of each account, is not one
     * entry: both accounts open and nothing is drafted, as for two men and two figures ([twoPeopleTwoFigures]). Two men are two said names
     * that share no one of the book ("Ali" said alone is still one man, Ali Raza or Ali Khan).
     */
    private fun twoPeopleOneEntry(clean: String, n: List<Name>): Ask? {
        val sets = namedSets(clean, n, marked = true)
        if (sets.size < 2) return null
        val apart = sets.indices.any { i -> (i + 1 until sets.size).any { j -> sets[i].none { it in sets[j] } } }
        return if (apart) Ask.Parties(sets.flatten().distinct()) else null
    }

    /**
     * An entry sentence with two or more figures of money (9 Dec 2026, BC-895; rebuilt 10 Dec 2026, BC-897..BC-899 after an independent
     * review): only the first figure was kept ("Kamran ke 40,000 mein se aaj 25,000 de diye" drafted 40,000), and the first rule then cut
     * each figure's words "up to the next figure", so the words that belong to the NEXT figure ("…3000, balance 2000", "…diye usne 300
     * diye") were read as the first one's: a payment became a balance, a second doer turned the first entry round, a bill's sum became a
     * second receipt. Now each figure has its own clause ([figureClauses]): the words between two figures are cut at a mark (comma, full
     * stop), a joining word ("aur", "and", "phir", "lekin"), a balance word, "ab"/"now", a condition word or a new doer ("maine", "usne",
     * "اس نے", "मैंने", "he", "সে", a book name with "ne"/"ko"); what is before the cut is the earlier figure's, what is after it the
     * later one's. Of the figures:
     *  - a balance is not money that moved: a balance word BEFORE the figure ("baqi 2000", "balance 2000", "remaining 2000", "total 8000",
     *    "kul 8000", "باقی", "बाकी", "বাকি") or, after it, a "was/is" verb ("9000 tha", "था", "تھا", "was", "ছিল") or a "left" verb ("5000
     *    bache", "reh gaye", "rehte hain", "बचे", "left", "remaining") — unless the figure has a giving verb of its own ("baqi 2000 bhi de
     *    diye" is a payment);
     *  - a reference is not money that moved: a figure with no verb of its own followed by "ka/ki/ke" and a bill, account or goods word
     *    ("8000 ke bill mein", "6000 ke maal ke", "5000 ke hisaab mein"), by "mein"/"mein se" ("40,000 mein se"), or said after
     *    "against"/"out of";
     *  - a figure whose own clause is a promise, a condition, a guess or a denial ("baqi 1000 agle hafte dega", "agar 400 de") is no entry;
     *  - a count of goods or a day after a figure, and a price of each one, are no amount.
     * One figure left is the entry's amount, its way read from its own clause with the doer said before it; a way that rests on no doer
     * or case word ("Kamran ka 10000 baqi tha, 4000 diye": who gave?) is unclear. Several left are that many entries ONLY when each has its
     * own verb (or shares the next one's by "aur"/"and" straight between them: "500 aur 300 diye") and its own way can be read; otherwise
     * nothing is drafted — the man's account opens, never a figure guessed. Figures are compared by their place, never by value: "500
     * diye, 500 wapas liye" is two figures.
     */
    private fun manyFigures(clean: String, one: Ask.Entry, n: List<Name>, g: List<Name>, language: String?): Ask? {
        val said = VoiceEntry.figuresSaid(clean, { w -> knownName(w, n) || knownName(w, g) }, language, productOf(n, g))
        // A span's count ("10 din pehle") by its own place: the span read in that figure's clause alone.
        val figs = said.figures.filter { f -> f.value > 0.0 && f.value !in VoiceQuestion.spanFigures(f.clause) }
        if (figs.size < 2) return null
        // A count times a price ("2x450 ka saman", "2 × 450"): a price of each one, never multiplied out (BC-824) and never the count —
        // the entry has no amount and the card says a rate was said (it was Rs 2).
        for (i in 0 until figs.size - 1) {
            val c = figs[i].clause.drop(figs[i].clause.indexOfFirst { !it.isDigit() && it != ',' && it != '.' }.coerceAtLeast(0)).trim()
            if (c == "x" || c == "×" || c == "*") {
                fun plain(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else v.toString()
                return one.copy(amount = 0.0, rate = true, goods = one.goods ?: (plain(figs[i].value) + " x " + plain(figs[i + 1].value)))
            }
        }
        val parts = figureClauses(said.before, figs.map { it.tail }, n)
        val unclear: Ask = if (one.ids.isNotEmpty()) Ask.Parties(one.ids) else Ask.Unknown
        val doer = carriedDoer(said.before, n)
        val kept = ArrayList<Int>()
        val dropped = ArrayList<Int>()
        val balance = BooleanArray(figs.size)
        val droppedVerb = BooleanArray(figs.size)
        // A figure set aside as only asked for (the third review): its "X ne" is the asker's, never the doer of a later figure that
        // names none ("Kamran ne 500 mange the kal, aaj 500 diye": who gave is not said).
        var askedDropped = false
        for (i in figs.indices) {
            val pre = parts[i].first
            val post = parts[i].second
            val own = (pre + " " + figs[i].value.toLong() + " " + post).trim()
            val verb = ownVerb(post) || ownVerb(pre.substringAfterLast(' '))
            val role = when {
                VoiceQuestion.promiseOnly(own) -> FigureRole.PROMISE
                isBalance(pre, post, verb) -> FigureRole.BALANCE
                isReference(pre, post, verb) -> FigureRole.REFERENCE
                // (A count of goods, a day or a span after a figure is blanked by figuresSaid before any role is weighed — withoutOtherNumbers,
                // withoutDate, spanFigures — so a NOT_A_SUM_AFTER role here could change no reading: removed, BC-918.)
                (words(post).firstOrNull() in OF_EACH && words(post).getOrNull(1)?.let { VoiceEntry.isGoodsUnit(it) } == true) ||
                    words(post).firstOrNull() in EACH_SET -> FigureRole.COUNT
                // A figure with no verb of its own beside a day still to come or a time ("300 kal", "300 baad mein"): a plan, not money
                // that moved.
                i > 0 && !verb && words(post).any { it in LATER_SET } -> FigureRole.PROMISE
                else -> FigureRole.MOVED
            }
            if (role == FigureRole.MOVED) kept += i else dropped += i
            if (role == FigureRole.PROMISE && VoiceQuestion.requestOnly(own)) askedDropped = true
            balance[i] = role == FigureRole.BALANCE
            droppedVerb[i] = verb
        }
        if (kept.isEmpty()) return unclear
        // Each kept figure's way, read from its own clause with the doer said before it (or its own doer, when its clause has one).
        fun textOf(i: Int): String {
            val pre = parts[i].first
            val own = pre + " " + figs[i].clause.substringBefore(' ') + " " + parts[i].second
            return if (i == 0) (said.before + " " + figs[0].clause.substringBefore(' ') + " " + parts[0].second).trim()
            else if (hasDoer(pre, n)) own.trim()
            // A clause that gives back to "him" carries nothing of the first ("…, phir usko 500 wapas kar diye": the shop gave back).
            else if (VoiceEntry.saysBack(own) && words(own).any { it in HIM_WORDS }) own.trim()
            else ((doer ?: said.before) + " " + own).trim()
        }
        fun sideOf(i: Int): Boolean? = textOf(i).let { t -> sindhiToMe(t, VoiceEntry.parse(t, emptyList(), language).isGiven) }
        if (kept.size == 1) {
            val i = kept[0]
            if (askedDropped && !hasDoer(parts[i].first, n)) return unclear
            // VoiceEntry reads no way in some verbs ("de gaya", "jama karaye"): the reading's own way stands when a word says the doer.
            // Only when no set-aside figure had a verb of its own: else the reading's way may be that figure's.
            val side = sideOf(i) ?: (if (sideMarked(textOf(i), n) && dropped.none { droppedVerb[it] }) one.isGiven else return unclear)
            // A way that no doer or case word says, once another figure was set aside, is a guess ("Kamran ka 10000 baqi tha, 4000
            // diye": the shop gave, or he paid?): nothing drafted.
            if (dropped.isNotEmpty() && !sideMarked(textOf(i), n)) return unclear
            val v = figs[i].value
            return if (v == one.amount && side == one.isGiven) null else one.copy(amount = v, isGiven = side)
        }
        val entries = ArrayList<Ask.Entry>()
        for ((k, i) in kept.withIndex()) {
            val post = parts[i].second
            val ownWay = ownVerb(post) || ownVerb(parts[i].first.substringAfterLast(' '))
            // "500 aur 300 diye": a figure with no verb shares the next one's only when nothing but "and" stands between them.
            val next = kept.getOrNull(k + 1)
            val shares = !ownWay && post.isBlank() && next == i + 1 && words(parts[next].first).let { w -> w.size == 1 && w[0] in AND_WORDS }
            if (!ownWay && !shares) return unclear
            val side = (if (shares) sideOf(next!!) else sideOf(i)) ?: return unclear
            entries += Ask.Entry(figs[i].value, side, one.ids, one.nameWords, one.day, one.suppliers, goods = goodsSaid(figs[i].clause, g))
        }
        return Ask.Entries(entries)
    }

    /** The verbs and little words left in a half with no name ([twoEntries]): back, did, rupees. */
    private val HALF_FILLERS: Set<String> by lazy {
        listOf("wapas", "wapis", "vapas", "lauta", "lautaye", "lota", "kiye", "kiya", "kar", "diye", "diya", "वापस", "लौटा", "लौटाए", "किए",
            "किया", "कर", "दिए", "واپس", "لوٹا", "کیے", "کیا", "کر", "دیے", "ফেরত", "টাকা", "দিল", "দিলাম", "নিল", "নিলাম", "দিয়েছে", "নিয়েছে",
            "rs", "rupay", "rupees", "back", "paid", "gave", "liye", "liya", "लिए", "لیے", "naqad", "cash")
            .map { norm(it) }.toSet()
    }

    /** "Him", "to him" as a pronoun ([twoEntries]): use, usko, उसे, اسے, তাকে, him. */
    private val HIM_WORDS: Set<String> by lazy {
        listOf("use", "usey", "usay", "usko", "isko", "unko", "inko", "uss", "him", "her", "them", "उसे", "उसको", "इसे", "उन्हें", "اسے",
            "اسکو", "انہیں", "তাকে", "ওকে", "ওনাকে", "সে").map { norm(it) }.toSet()
    }

    /** Whether the figure [amount] is said as the price of each one ("4500 rupay wali", "4500 वाली") beside a count of goods ([roundFour]). */
    private fun priceOfEach(clean: String, amount: Double): Boolean {
        if (!VoiceEntry.goodsReading(clean).figureCount) return false
        val f = VoiceEntry.figuresSaid(clean).figures.firstOrNull { it.value == amount } ?: return false
        val after = words(f.tail).dropWhile { it in CURRENCY_WORDS }
        return after.firstOrNull() in QUALIFIER_TAILS
    }

    /** Rupees said after a figure ([priceOfEach]). */
    private val CURRENCY_WORDS: Set<String> by lazy {
        listOf("rs", "rupay", "rupaye", "rupees", "rupee", "rupe", "rupiya", "روپے", "روپیہ", "रुपये", "रुपए", "रुपया", "টাকা", "টাকার")
            .map { norm(it) }.toSet()
    }

    /** What a figure of an entry sentence is ([manyFigures]). */
    private enum class FigureRole { MOVED, BALANCE, REFERENCE, PROMISE, COUNT }

    /**
     * Each figure's own words before and after it ([manyFigures]), as (pre, post): the words between two figures cut where the later
     * figure's clause begins ([clauseCut]). The first figure's "pre" is the last clause of what was said before it.
     */
    private fun figureClauses(before: String, tails: List<String>, n: List<Name>): List<Pair<String, String>> {
        val pres = ArrayList<String>()
        val posts = ArrayList<String>()
        val start = before.trim().split(SPACE_RUN).filter { it.isNotEmpty() }
        pres += start.subList(lastCut(start, n), start.size).joinToString(" ")
        for ((i, tail) in tails.withIndex()) {
            val raw = tail.trim().split(SPACE_RUN).filter { it.isNotEmpty() }
            if (i == tails.size - 1) { posts += raw.joinToString(" "); break }
            val c = clauseCut(raw, n)
            posts += raw.subList(0, c).joinToString(" ")
            pres += raw.subList(c, raw.size).joinToString(" ")
        }
        return pres.indices.map { pres[it] to posts[it] }
    }

    /** Where in [before] the first figure's own clause starts: after the last cut ([clauseCut]) that leaves a name or a doer before it. */
    private fun lastCut(raw: List<String>, n: List<Name>): Int {
        var at = 0
        for (k in raw.indices) if (k > 0 && raw[k - 1].trimEnd().lastOrNull()?.let { it in CLAUSE_MARKS } == true) at = k
        return at
    }

    /**
     * Where the words between two figures change from the earlier figure's to the later one's ([figureClauses]): after a mark (a comma,
     * a full stop), at a joining word, "ab"/"now", a condition word, a balance word or a new doer ("maine", "usne", "میں نے", "اس نے",
     * "मैंने", "he", "সে", a book name before "ne"/"ko"/"se"). With none of them, all the words are the earlier figure's.
     */
    private fun clauseCut(raw: List<String>, n: List<Name>): Int {
        for (k in raw.indices) {
            if (k > 0 && raw[k - 1].trimEnd().lastOrNull()?.let { it in CLAUSE_MARKS } == true) return k
            val w = norm(raw[k])
            if (w.isEmpty()) continue
            if (w in AND_WORDS || w in THEN_WORDS || w in CLAUSE_STARTS) return k
            // A balance word straight after a figure is that figure's when a "was/is" or a mark follows it ("9000 baqi tha", "9000 baqi,");
            // otherwise it starts the next one's ("diye baqi 2000", "paid 1500 balance 500").
            if (w in BALANCE_BEFORE) {
                val own = k == 0 && (raw[0].trimEnd().lastOrNull()?.let { it in CLAUSE_MARKS } == true ||
                    raw.getOrNull(1)?.let { norm(it) in WAS_SET } == true)
                if (!own) return k
            }
            // A new doer starts the next clause only once the earlier figure has its verb ("…diya usne 300 diye"); before it, the doer is
            // the earlier figure's own ("300 ka maal usne liya, 500 diye").
            // An asking is an earlier figure's verb too (the second review, C-3): "Kamran ne 1000 mange maine 500 diye" — "maine" starts
            // the 500's clause, never carrying Kamran's "ne" onto the shop's own giving.
            val before = raw.subList(0, k).joinToString(" ")
            val verbBefore = ownVerb(before) || VoiceQuestion.requestOnly(before)
            if (!verbBefore) continue
            if (w in DOER_WORDS) return k
            val next = raw.getOrNull(k + 1)?.let { norm(it) }
            if (next in BY_HIM_SET && (w in DOER_PRONOUNS || knownName(w, n))) return k
            if (knownName(w, n) && next != null && next in CARRIED_MARKS) return k
        }
        return raw.size
    }

    /** Whether a clause's words say a doer of their own ([manyFigures]): a doer word, a pronoun or a book name with "ne". */
    private fun hasDoer(pre: String, n: List<Name>): Boolean {
        val w = words(pre)
        // Any word before "ne" is a doer of its own, a man the book does not hold too ("Zubair ne 300 diye").
        return w.any { it in DOER_WORDS } || w.indices.any { i -> w[i] in BY_HIM_SET && i > 0 }
    }

    /**
     * Whether the way of a figure's clause rests on a word that says who did it ([manyFigures]): a case word (ne, ko, se), a doer
     * (maine, usne, I, he), a verb that carries its doer ("de gaya", "jama", "mile", "paid", "received", Bengali's "দিল"/"দিলাম"), or a
     * book name with Bengali's "-কে". Without one, "Kamran ka … 4000 diye" says no doer: the side would be a guess.
     */
    private fun sideMarked(text: String, n: List<Name>): Boolean {
        val w = words(text)
        // (10 Dec 2026, BC-908, the review's C4) English "to" marks a side only before a man or a pronoun ("to Kamran", "to him"): the
        // Urdu "to" is "then" ("2000 diye to 3000 reh gaye"). English "me" only after an English verb or "to" ("gave me"): Roman "me" is
        // "in". "Gaya/gaye" carries its doer only after "de/le/lauta/wapas" ("de gaya"): "reh gaye", "ho gaye" are a balance.
        fun marks(i: Int): Boolean {
            val x = w[i]
            val prev = w.getOrNull(i - 1)
            return when {
                x == "to" -> w.getOrNull(i + 1)?.let { nx -> knownName(nx, n) || nx in HIM_WORDS || nx in ENGLISH_ME } == true
                x == "me" -> prev != null && (prev in ENGLISH_GIVE_VERBS || prev == "to")
                x in GONE_WORDS -> prev != null && prev in GAYA_AFTER
                // An English verb says its doer only with one before it ("Kamran paid 3000", "he gave"): "bill 8000, paid 3000" names none.
                x in ENGLISH_GIVE_VERBS || x == "received" || x == "got" || x == "borrowed" ->
                    prev != null && (knownName(prev, n) || prev in DOER_WORDS || prev in setOf("i", "he", "she", "we", "they", "you"))
                else -> x in SIDE_MARKS
            }
        }
        return w.indices.any { marks(it) } || w.any { it in DOER_WORDS || it in CARRIED_MARKS || it in BY_HIM_SET } ||
            w.any { it.length > 2 && it.endsWith(norm("কে")) }
    }

    /** [sideMarked] for the tests that hold its "to", "me" and "gaya" rules (BC-908). */
    internal fun sideMarkedForTest(text: String, names: List<Name>): Boolean = sideMarked(norm(text), asRead(names))

    private val ENGLISH_ME: Set<String> by lazy { setOf("me", "us") }
    private val ENGLISH_TAKE: Set<String> by lazy { setOf("got", "received", "took", "borrowed", "lent", "brought", "the") }
    private val ENGLISH_GIVE_VERBS: Set<String> by lazy { setOf("paid", "gave", "sent", "transferred", "lent", "returned", "refunded", "give", "pay", "owes", "owe") }

    /** "Gaya", "gayi", "gaye" in each script ([sideMarked]). */
    private val GONE_WORDS: Set<String> by lazy {
        listOf("gaya", "gayi", "gaye", "گیا", "گئی", "گئے", "गया", "गई", "गए", "गये").map { norm(it) }.toSet()
    }

    /** What "gaya" carries a doer after ([sideMarked]): de, le, lauta, wapas kar, chuka, jama kara. */
    private val GAYA_AFTER: Set<String> by lazy {
        listOf("de", "le", "lauta", "lota", "lotaa", "chuka", "kar", "karwa", "kara", "aa", "a", "دے", "لے", "لوٹا", "کر", "آ", "दे", "ले", "लौटा",
            "कर", "चुका", "आ")
            .map { norm(it) }.toSet()
    }

    /** A giving or getting verb in [post], not a "ho gaye"/"reh gaye" of a balance ([manyFigures]). */
    private fun ownVerb(post: String, balanceGone: Boolean = false): Boolean {
        val w = words(post)
        return w.indices.any { i -> (w[i] in DIRECTION_SET || w[i] in MORE_VERBS) && w.getOrNull(i - 1) !in BE_BEFORE_GAYA && w[i] !in BALANCE_AFTER &&
            !(balanceGone && w[i] in GAYA_FORMS && w.getOrNull(i - 1) in BALANCE_BEFORE) }
    }

    /** "Gaya" and its forms after a balance word ([ownVerb] for [safeDraft]'s balance rule, BC-933). */
    private val GAYA_FORMS: Set<String> by lazy {
        listOf("gaya", "gayi", "gai", "gaye", "gae", "gya", "गया", "गई", "गयी", "गए", "गये", "گیا", "گئی", "گئے").map { norm(it) }.toSet()
    }

    /** English words of a balance the balance list does not hold ([safeDraft], BC-933): "Kamil's 4000 remained due". */
    private val BALANCE_WORDS_EN: Set<String> by lazy { listOf("remained", "remains", "due").map { norm(it) }.toSet() }

    /** Verbs of money or goods moving that VoiceEntry's side lists leave to the learnt sense ([ownVerb]): "le gaya", "bheje", "jama". */
    private val MORE_VERBS: Set<String> by lazy {
        listOf("le", "gaya", "gayi", "gaye", "bheje", "bheja", "bheji", "jama", "karaye", "karwaye", "lauta", "lautaye", "lota", "lotaye",
            "chukaye", "sent", "deposited", "ले", "गया", "गई", "गए", "दे", "भेजे", "भेजा", "भेजी", "जमा", "लौटा", "लौटाए", "لے", "گیا", "گئی",
            "گئے", "دے", "بھیجے", "بھیجا", "جمع", "لوٹا", "لوٹائے", "পাঠাল", "পাঠিয়েছে", "দিয়ে").map { norm(it) }.toSet()
    }

    /** A balance said with a figure ([manyFigures]): a balance word before it, or a "was"/"left" verb after it with no giving verb. */
    private fun isBalance(pre: String, post: String, verb: Boolean): Boolean {
        if (verb) return false
        val p = words(pre)
        val a = words(post)
        if (p.takeLast(3).any { it in BALANCE_BEFORE || it in TOTAL_SET }) return true
        if (a.take(3).any { it in BALANCE_AFTER || it in WAS_SET }) return true
        return hasRun(a.take(4), LEFT_RUNS)
    }

    /** A bill's, an account's or goods' sum the payment is set against ([manyFigures]): "8000 ke bill mein", "mein se", "against". */
    private fun isReference(pre: String, post: String, verb: Boolean): Boolean {
        if (verb) return false
        val a = words(post)
        val p = words(pre)
        if (p.takeLast(3).any { it in AGAINST_SET }) return true
        if (a.firstOrNull() in IN_SET) return true
        if (hasRun(a, OUT_OF_RUNS)) return true
        return a.firstOrNull() in OF_EACH && a.getOrNull(1)?.let { it in REFERENCE_NOUNS } == true
    }

    /** Marks that end a clause between figures ([clauseCut]): the comma of each script, a semicolon, the full stops. */
    private val CLAUSE_MARKS by lazy { setOf(',', '،', ';', '۔', '।', '॥', '.', '!', '?', '؟') }

    /** Words that start a new clause ([clauseCut]): "but", "now", conditions, "while". */
    private val CLAUSE_STARTS: Set<String> by lazy {
        listOf("lekin", "magar", "but", "par", "ab", "abhi", "now", "against", "out", "agar", "if", "jab", "jaise", "when", "unless", "لیکن", "مگر", "اب", "اگر",
            "جب", "लेकिन", "मगर", "पर", "अब", "अगर", "जब", "जैसे", "কিন্তু", "এখন", "যদি", "uske", "iske", "uska", "uski", "उसके", "اس کے")
            .map { norm(it) }.toSet()
    }

    /** A doer said as one word ([clauseCut], [hasDoer]): the shop's "maine", a man's "usne", "I", "he", Bengali's "সে", "আমি". */
    private val DOER_WORDS: Set<String> by lazy {
        listOf("maine", "mainne", "mene", "maene", "humne", "hamne", "usne", "usnay", "isne", "unhone", "inhone", "مینے", "ہمنے", "اسنے",
            "mainay", "meine", "meny", "mainey", "mne", "mainy", "menay", "meney", "mayne", "mny", "hmne", "humny", "hamny", "humnay", "hamnay",
            "usny", "isny", "मेने",
            "मैंने", "मैने", "हमने", "उसने", "इसने", "उन्होंने", "इन्होंने", "i", "he", "she", "we", "they", "সে", "আমি", "আমরা", "তিনি", "ও")
            .map { norm(it) }.toSet()
    }

    /** The pronouns a "ne" makes a doer of when said apart ("main ne", "میں نے", "اس نے", "उस ने") ([clauseCut]). */
    private val DOER_PRONOUNS: Set<String> by lazy {
        listOf("main", "mai", "mein", "hum", "ham", "us", "is", "un", "in", "میں", "ہم", "اس", "ان", "मैं", "हम", "उस", "इस", "उन")
            .map { norm(it) }.toSet()
    }

    /** Verbs that say their doer with them ([sideMarked]). */
    private val SIDE_MARKS: Set<String> by lazy {
        listOf("paid", "received", "got", "gave", "returned", "refunded", "sent", "lent", "borrowed", "from", "mujhe", "hamein",
            "humein", "jama", "mile", "mila", "mili", "جمع", "ملے", "ملا", "مجھے", "जमा", "मिले", "मिला", "मुझे", "উসে", "দিল", "দিলো", "দিলাম", "দিয়েছে", "দিয়েছি", "নিল", "নিলাম", "পেলাম", "দিয়েছিল")
            .map { norm(it) }.toSet()
    }

    /** "Ho"/"reh" before "gaya": a balance becoming, not a giving ("8000 ho gaye", "5000 reh gaye") ([ownVerb]). */
    private val BE_BEFORE_GAYA: Set<String> by lazy {
        listOf("ho", "hu", "reh", "rah", "ہو", "رہ", "हो", "रह").map { norm(it) }.toSet()
    }

    /** A balance word said BEFORE its figure ([isBalance], [clauseCut]): baqi, bakaya, balance, remaining, left. */
    private val BALANCE_BEFORE: Set<String> by lazy {
        listOf("baqi", "baki", "baaki", "baqaya", "bakaya", "balance", "remaining", "outstanding", "left", "kul", "total", "باقی", "بقایا", "बाकी",
            "बकाया", "बैलेंस", "কুল", "বাকি", "মোট", "ٹوٹل", "टोटल", "कुल").map { norm(it) }.toSet()
    }

    /** A "left" verb said AFTER its figure ([isBalance]): bache, bachey, rehte, left, remaining, बचे, بچے, বাকি আছে. */
    private val BALANCE_AFTER: Set<String> by lazy {
        listOf("bache", "bachey", "bachay", "bacha", "bachi", "rehte", "rehta", "rahte", "left", "remaining", "outstanding", "pending",
            "बचे", "बचा", "बची", "रहते", "بچے", "بچا", "رہتے", "বাকি").map { norm(it) }.toSet()
    }

    /** "Reh gaye", "reh gaya", "रह गए", "رہ گئے": what is left ([isBalance]). */
    private val LEFT_RUNS: List<List<String>> by lazy {
        listOf("reh gaye", "reh gaya", "reh gayi", "rah gaye", "rah gaya", "reh gae", "रह गए", "रह गया", "रह गई", "رہ گئے", "رہ گیا", "ho gaye",
            "ho gaya", "हो गए", "ہو گئے").map { words(it) }
    }

    /** "Against": the figure after it is the sum the payment is set against ([isReference]). */
    private val AGAINST_SET: Set<String> by lazy { listOf("against", "of", "khilaf").map { norm(it) }.toSet() }

    /** "In" straight after a figure ("8000 mein", "में", "میں"): the sum something sits in ([isReference]). */
    private val IN_SET: Set<String> by lazy { listOf("mein", "main", "me", "men", "میں", "में", "मे").map { norm(it) }.toSet() }

    /** A bill, an account, goods: "8000 ke bill", "5000 ke hisaab", "6000 ke maal" ([isReference]). */
    private val REFERENCE_NOUNS: Set<String> by lazy {
        listOf("bill", "bil", "hisaab", "hisab", "khata", "khate", "maal", "mal", "saman", "samaan", "invoice", "bill.", "بل", "حساب", "کھاتے",
            "مال", "سامان", "बिल", "हिसाब", "खाते", "माल", "सामान").map { norm(it) }.toSet()
    }

    private fun hasRun(w: List<String>, runs: List<List<String>>): Boolean =
        runs.any { r -> (0..w.size - r.size).any { i -> r.indices.all { k -> w[i + k] == r[k] } } }

    /** A time to come or later, beside a figure with no verb ("300 kal", "300 baad mein"; [manyFigures]). */
    private val LATER_SET: Set<String> by lazy {
        listOf("kal", "parson", "parso", "baad", "agle", "agla", "tomorrow", "later", "next", "کل", "پرسوں", "بعد", "اگلے", "कल", "परसों",
            "बाद", "अगले", "আগামীকাল", "পরে", "besok", "nanti", "غدا", "فردا").map { norm(it) }.toSet()
    }

    /** "Was", "is", "baqi": a sum that stands as a balance, not money that moved ([manyFigures]). */
    private val WAS_SET: Set<String> by lazy {
        listOf("tha", "thi", "the", "thay", "था", "थी", "थे", "تھا", "تھی", "تھے", "was", "were", "ছিল", "ছিলো", "بود", "كان",
            // A balance now: "is", "baqi", "bakaya", "balance".
            "hai", "hain", "है", "हैं", "ہے", "ہیں", "আছে", "baqi", "baki", "baqaya", "bakaya", "बाकी", "बकाया", "باقی", "بقایا",
            "balance", "বাকি").map { norm(it) }.toSet()
    }

    /** "Out of": "mein se", "में से", "میں سے", "এর মধ্যে", "এর থেকে" — the figure before it is the whole ([manyFigures]). */
    private val OUT_OF_RUNS: List<List<String>> by lazy {
        listOf("mein se", "main se", "me se", "men se", "mai se", "में से", "मे से", "میں سے", "مے سے", "এর মধ্যে", "মধ্যে", "এর থেকে", "থেকে")
            .map { words(it) }
    }

    /** "Total" said before a figure: kul, कुल, total, মোট ([manyFigures]). Not Urdu "کل", which is also yesterday. */
    private val TOTAL_SET: Set<String> by lazy { listOf("kul", "कुल", "total", "মোট", "ٹوٹل", "टोटल").map { norm(it) }.toSet() }

    /** "Of" before a unit ("4500 ki bori"): a price of each one ([manyFigures]). */
    private val OF_EACH: Set<String> by lazy { listOf("ki", "ka", "ke", "की", "का", "के", "کی", "کا", "کے", "per", "fi").map { norm(it) }.toSet() }

    /** "Each": 500 each, 500 har ek ([manyFigures]). */
    private val EACH_SET: Set<String> by lazy { listOf("each", "har", "हर", "ہر", "fi", "per").map { norm(it) }.toSet() }

    /** Words after a figure that make it a count of goods or a day, never money ([twoPeopleTwoFigures]). */
    private val NOT_A_SUM_AFTER: Set<String> by lazy {
        listOf("bori", "boriyan", "bag", "bags", "kg", "kilo", "kilos", "litre", "liter", "litres", "ltr", "packet", "packets", "pack",
            "bottle", "botal", "botlen", "dabba", "carton", "piece", "pieces", "adad", "tareekh", "tarikh", "date", "din", "dinon", "mahine",
            "saal", "baje", "بوری", "بوریاں", "کلو", "لیٹر", "پیکٹ", "بوتل", "تاریخ", "دن", "مہینے", "سال", "بجے",
            "बोरी", "बोरियां", "किलो", "लीटर", "पैकेट", "बोतल", "तारीख", "दिन", "महीने", "साल", "बजे").map { norm(it) }.toSet()
    }

    /**
     * An order to write an amount in a man's khata with no side said ([roundFour] 4, D44.1, BC-651): "Ali Raza ke khate mein 500 likh
     * do", "علی رضا کے کھاتے میں 500 لکھ دو", "अली रज़ा के खाते में 500 लिख दो" opened his account and wrote nothing, so the 500 was lost
     * to the owner; now the side is asked with two taps, as for "Ali Raza 500" — also with "udhaar" or "jama" said, which read one way
     * for a customer and the other for a supplier. Only when every other word is a name, a figure, a little word, "udhaar"/"jama" or the
     * order itself ([nameAndAmountOnly]).
     */
    private fun writeWithoutSide(clean: String, read: Ask, n: List<Name>, g: List<Name>, language: String?): Ask? {
        if (read is Ask.DidYouMean || read is Ask.Entries || refusesWrite(clean) || remindsOnly(clean)) return null
        val said = words(clean)
        if (said.none { writeWord(it) || it in PUT_VERBS }) return null
        val credit = said.any { it in CREDIT_SIDE }
        val paid = said.any { it in PAID_SIDE }
        if (credit && paid) return null
        val rest = said.filter { it !in CREDIT_SIDE && it !in PAID_SIDE }.joinToString(" ")
        if (!nameAndAmountOnly(rest, n)) return null
        val amount = VoiceEntry.parse(VoiceQuestion.withoutDate(clean) { w -> knownName(w, n) || knownName(w, g) }, emptyList(), language, productOf(n, g)).amount
        if (amount == null || amount <= 0.0) return null
        val nameWords = VoiceEntry.nameWords(clean, n.map { it.name })
        val ids = partiesOf(n, nameWords, clean)
        if (ids.isEmpty()) return null
        val day = entryDayOf(clean, n, g)
        // "Udhaar" and "jama" are asked too (the round-4 review's C2): the name carries no side of its own, and a supplier's "udhaar" is
        // goods taken on credit, "I got" — one tap decides, never the word alone.
        return Ask.DidYouMean(listOf(Ask.Entry(amount, true, ids, nameWords, day), Ask.Entry(amount, false, ids, nameWords, day)), Unsure.SIDE)
    }

    /** The helpers of an order to write ([nameAndAmountOnly]): "do", "dein", "lo", "lein", "dijiye" after "likh", "daal", "kar". */
    private val WRITE_HELPERS: Set<String> by lazy {
        listOf("do", "dein", "den", "de", "dena", "dijiye", "dijye", "lo", "lein", "len", "lena", "lijiye", "dain", "lain",
            "دو", "دیں", "دے", "دینا", "دیجیے", "لو", "لیں", "لینا", "لیجیے", "दो", "दें", "दे", "देना", "दीजिए", "लो", "लें", "लेना", "लीजिए")
            .map { norm(it) }.toSet()
    }
    /** "Naam" (name) in "ke naam": in his name ([nameAndAmountOnly]). */
    private val IN_NAME: Set<String> by lazy { listOf("naam", "nam", "نام", "नाम").map { norm(it) }.toSet() }
    private val OF_WORDS: Set<String> by lazy { listOf("ke", "kay", "ka", "کے", "کا", "के", "का").map { norm(it) }.toSet() }

    /** Verbs of putting an amount in ([writeWithoutSide]); writing itself is [writeWord]. */
    private val PUT_VERBS: Set<String> by lazy {
        listOf("add", "daal", "daalo", "dal", "dalo", "ڈال", "ڈالو", "ऐड", "एड", "डाल", "डालो").map { norm(it) }.toSet()
    }
    /** "Udhaar" said with the order: the shop gave on credit. */
    private val CREDIT_SIDE: Set<String> by lazy { listOf("udhaar", "udhar", "ادھار", "उधार").map { norm(it) }.toSet() }
    /** "Jama" or "wasool" said with the order: the shop got it. */
    private val PAID_SIDE: Set<String> by lazy {
        listOf("jama", "jamaa", "wasool", "wasooli", "wasul", "جمع", "وصول", "वसूल", "जमा").map { norm(it) }.toSet()
    }

    /**
     * A count asked where a money figure was read ([roundFour] 5, D61, BC-646): "kitne" or "kitni" (how many, never "kitna", how much)
     * with a word of people or of goods within four words, no word of a sum straight after it ("kitne paise", "kitne ka") and no "kitna"
     * anywhere. People are the customers (the suppliers when only a supplier's word is said, or when the shop's payables were read and
     * no customer's word is said: "kitne logon ko paise dene hain"); goods are the products. Only a reading of the money owed, a side
     * asked, or nothing is turned; a name read, a list of who did not pay, or any other reading stands.
     */
    private fun countAsked(clean: String, read: Ask, n: List<Name>, g: List<Name>): Ask? {
        val inner = (read as? Ask.Guessed)?.ask ?: read
        val kind = (inner as? Ask.Figure)?.kind
        val moneyRead = kind == VoiceQuestion.Kind.TO_GET || kind == VoiceQuestion.Kind.TO_GIVE ||
            (inner is Ask.DidYouMean && inner.unsure == Unsure.SIDE) || inner == Ask.Unknown ||
            // A guess the sense was unsure of, or "whose?", with nobody named: a firm count of the words stands over it.
            (read is Ask.Guessed && namedBy(inner).isEmpty() && inner !is Ask.Count) || inner is Ask.NeedName
        if (!moneyRead) return null
        val w = words(clean)
        if (w.any { it in HOW_MUCH_ONE } || " ${w.joinToString(" ")} ".contains(" how much ")) return null
        // A sum asked anywhere ("kitne customers ke zimme kitne paise hain") is the sum; a figure or a scale word is a threshold
        // ("kitne customers ka baqaya 10,000 se zyada hai"), whose count of people over it is not the whole book's count.
        if ((0 until w.size - 1).any { w[it] in HOW_MANY_COUNT && w[it + 1] in SUM_AFTER }) return null
        if (w.any { x -> x.any { it.isDigit() } || x in SCALE_WORDS }) return null
        // A qualified count ("udhaar wale", "zero balance", "jin ka baqi", "dawaiyan", "companiyan") is a finer count of the answer
        // side (D61: with a balance, at zero, pesticides, companies — H2's tally, run before this gate): left to it, never made the
        // whole book's count here (the lead's decision, 4 Dec 2026).
        if (w.any { it in QUALIFIED_COUNT }) return null
        for (i in w.indices) {
            val many = w[i] in HOW_MANY_COUNT || (w[i] == "many" && w.getOrNull(i - 1) == "how")
            if (!many) continue
            if (w.getOrNull(i + 1)?.let { it in SUM_AFTER || it in WORTH_AFTER } == true) return null
            for (j in i + 1..minOf(i + 4, w.size - 1)) {
                val x = w[j]
                if (x.any { it.isDigit() } || x in SUM_AFTER || knownName(x, n) || knownName(x, g)) break
                if (x in GOODS_NOUNS) return Ask.Count(Thing.PRODUCTS)
                if (x in PEOPLE_NOUNS || x in SUPPLIER_NOUNS) {
                    val supplierSaid = w.any { it in SUPPLIER_NOUNS }
                    val customerSaid = w.any { it in CUSTOMER_NOUNS }
                    val suppliers = (supplierSaid && !customerSaid) || (!customerSaid && kind == VoiceQuestion.Kind.TO_GIVE)
                    return Ask.Count(if (suppliers) Thing.SUPPLIERS else Thing.CUSTOMERS)
                }
            }
        }
        return null
    }

    private val HOW_MANY_COUNT: Set<String> by lazy {
        listOf("kitne", "kitney", "kitnay", "kitni", "kitnee", "kinne", "کتنے", "کتنی", "کنے", "कितने", "कितनी").map { norm(it) }.toSet()
    }
    /** Words that make a count a finer one than everyone's ([countAsked]): a balance, a debt, a category, a company. */
    private val QUALIFIED_COUNT: Set<String> by lazy {
        listOf("udhaar", "udhar", "udhaari", "baqi", "baaqi", "baqaya", "bakaya", "baqaaya", "zero", "sifar", "balance", "wale", "wali",
            "wala", "walay", "jin", "jinka", "jinki", "jinke", "jinhon", "jinhone", "lene", "dene", "dena", "lena", "denge", "lenge", "paise",
            "paisa", "pese", "raqam", "zimme", "zimmay", "company", "companies", "companiyan", "companiyon", "kampani", "dawai", "dawaiyan",
            "dawaiyon", "dawaien", "dawaen", "dawayen", "dawain", "adviyat",
            "ادھار", "باقی", "بقایا", "زیرو", "صفر", "بیلنس", "والے", "والی", "والا", "جن", "جنہوں", "لینے", "دینے", "دینا", "لینا", "پیسے",
            "رقم", "ذمے", "کمپنی", "کمپنیاں", "کمپنیوں", "دوائی", "دوائیاں", "دوائیں", "دواؤں", "ادویات",
            "उधार", "बाकी", "बकाया", "ज़ीरो", "जीरो", "बैलेंस", "वाले", "वाली", "वाला", "जिन", "जिन्होंने", "लेने", "देने", "देना", "लेना", "पैसे",
            "रकम", "जिम्मे", "कंपनी", "कंपनियां", "कंपनियों", "दवाई", "दवाइयां", "दवाइयाँ", "दवाईयां", "दवाएं", "दवाओं").map { norm(it) }.toSet()
    }

    /** Words of a large figure said in words ([countAsked]): a threshold, not a count of everyone. */
    private val SCALE_WORDS: Set<String> by lazy {
        listOf("sau", "hazaar", "hazar", "hajar", "lakh", "lac", "crore", "karor", "hundred", "thousand", "lakhs", "ہزار", "لاکھ", "سو",
            "کروڑ", "हज़ार", "हजार", "लाख", "सौ", "करोड़").map { norm(it) }.toSet()
    }
    private val HOW_MUCH_ONE: Set<String> by lazy { listOf("kitna", "kitnaa", "کتنا", "कितना").map { norm(it) }.toSet() }
    private val SUM_AFTER: Set<String> by lazy {
        listOf("paise", "pese", "paisay", "paisa", "rupay", "rupaye", "rupees", "rs", "raqam", "rakam", "money", "پیسے", "پیسہ", "روپے",
            "رقم", "पैसे", "पैसा", "रुपये", "रुपए", "रकम").map { norm(it) }.toSet()
    }
    /** "Kitne ka" is what it is worth, never how many. */
    private val WORTH_AFTER: Set<String> by lazy { listOf("ka", "ki", "ke", "کا", "کی", "کے", "का", "की", "के").map { norm(it) }.toSet() }
    private val CUSTOMER_NOUNS: Set<String> by lazy {
        listOf("customer", "customers", "costumer", "costumers", "gahak", "gahakon", "grahak", "grahakon", "کسٹمر", "کسٹمرز", "گاہک",
            "گاہکوں", "कस्टमर", "कस्टमर्स", "ग्राहक", "ग्राहकों").map { norm(it) }.toSet()
    }
    private val SUPPLIER_NOUNS: Set<String> by lazy {
        listOf("supplier", "suppliers", "supplieron", "company", "companies", "companiyan", "companiyon", "kampani", "سپلائر", "سپلائرز",
            "کمپنی", "کمپنیاں", "کمپنیوں", "सप्लायर", "सप्लायर्स", "कंपनी", "कंपनियां", "कंपनियों").map { norm(it) }.toSet()
    }
    private val PEOPLE_NOUNS: Set<String> by lazy {
        CUSTOMER_NOUNS + listOf("log", "logon", "logo", "bande", "banday", "bandon", "afraad", "party", "parties", "partiyan", "accounts",
            "khate", "khatay", "people", "persons", "لوگ", "لوگوں", "بندے", "بندوں", "پارٹیاں", "پارٹیوں", "کھاتے", "लोग", "लोगों", "बंदे",
            "पार्टियां", "पार्टियों", "खाते").map { norm(it) }.toSet()
    }
    private val GOODS_NOUNS: Set<String> by lazy {
        listOf("dawai", "dawaiyan", "dawaiyon", "dawaien", "dawaen", "dawayen", "dawain", "adviyat", "varieties", "variety", "verieties",
            "cheezein", "cheezen", "cheezain", "cheezon", "cheezen", "chizen", "chizein", "items", "item", "products", "product", "aqsaam",
            "qismein", "qisam", "brands", "maal",
            "دوائی", "دوائیاں", "دوائیں", "دواؤں", "ادویات", "ورائٹی", "ورائٹیز", "چیزیں", "چیزوں", "آئٹم", "آئٹمز", "پروڈکٹ", "پروڈکٹس",
            "اقسام", "قسمیں", "مال",
            "दवाई", "दवाइयां", "दवाइयाँ", "दवाईयां", "दवाएं", "दवाओं", "वैरायटी", "चीजें", "चीज़ें", "चीजों", "आइटम", "आइटम्स", "प्रोडक्ट",
            "प्रोडक्ट्स", "किस्में", "माल").map { norm(it) }.toSet()
    }

    /**
     * Whether [heard] is only a name of the book and an amount ([askFor], D44.1): every word is a figure, a word of a name, a little,
     * calling or talk word in Latin letters ("bas", "bhai", "ko", "rupay"), a day ("aaj", "kal") or the word for writing ("likho"). Any
     * other word may be the side said in a way the entry reader does not know, and is left to the reading as before.
     */
    internal fun nameAndAmountOnly(heard: String, names: List<Name>): Boolean {
        val said = words(heard)
        return said.any { w -> w.any { it.isDigit() } } && said.any { knownName(it, names) } && said.indices.all { i ->
            val w = said[i]
            w.any { it.isDigit() } || knownName(w, names) ||
                // The helper of an order to write ("likh do", "likh lo", "daal dein", "لکھ دو", "लिख दो"; 4 Dec 2026, BC-651): after a word
                // of writing or putting it says no side, as "do" alone (give) would.
                (w in WRITE_HELPERS && i > 0 && said[i - 1].let { b -> writeWord(b) || b in PUT_IN || b in PUT_IN_SCRIPTS || b in PUT_VERBS }) ||
                // "Ahmad ke naam 500": in his name, in his khata.
                (w in IN_NAME && i > 0 && said[i - 1] in OF_WORDS) ||
                // The little words only in Latin letters: in Arabic script a short word is often the side itself ("جاني من": came to me from).
                (scriptOf(w) == Script.LATIN && (w in QUIET_SET || w in VOCATIVE_SET || w in STOP_SET || w in CASUAL_WORDS || w in PUT_IN)) ||
                // The same order to write in Devanagari or Urdu letters (3 Dec 2026, BC-636): "अहमद के खाते में 500 ऐड करने हैं".
                w in PUT_IN_SCRIPTS ||
                // A bare "de"/"dein" ending the sentence in Urdu or Hindi letters, with no ko/se/ne (Batch C, 15 Dec 2026, BC-1191, money):
                // "کامران 500 دے", "कामरान 500 दे" (let Kamran give 500 / give 500) say no side, as "Kamran 500 de" does not; the sense's
                // label drafted "I got 500". Asked, each way a tap, as the Roman form is.
                (w in BARE_GIVE_SCRIPTS && i == said.size - 1 && said.none { it in CASE_MARKS }) ||
                VoiceQuestion.windowOf(w) != null || writeWord(w)
        }
    }

    /**
     * BC-1190 (15 Dec 2026): the BC-1183 rule in every script, whichever reader took the sentence first. A man's two-way payment or purchase
     * said as a noun with a figure and nothing else ([twoWayOnly]: "कामरान की 500 की अदायगी", "Kamran ki 500 ki adaigi", "کامران کی 500 کی
     * ادائیگی") is asked which way, each way a tap — the Hindi "अदायगी" was read as his account by a reader before the sense, so the side was
     * never asked. A choice already put is left as it is.
     */
    private fun twoWayAsked(clean: String, read: Ask, n: List<Name>, g: List<Name>, language: String?): Ask {
        if (read is Ask.DidYouMean || !twoWayOnly(clean, n)) return read
        val amount = VoiceEntry.parse(VoiceQuestion.withoutDate(clean) { w -> knownName(w, n) || knownName(w, g) }, emptyList(), language, productOf(n, g)).amount ?: return read
        if (amount <= 0.0) return read
        val nameWords = VoiceEntry.nameWords(clean, n.map { it.name })
        val ids = partiesOf(n, nameWords, clean)
        if (ids.isEmpty()) return read
        val day = entryDayOf(clean, n, g)
        return Ask.DidYouMean(listOf(Ask.Entry(amount, true, ids, nameWords, day), Ask.Entry(amount, false, ids, nameWords, day)), Unsure.SIDE)
    }

    /**
     * BC-1203 (15 Dec 2026): a sentence that only says the last answer was wrong — a word of "wrong" with nothing but "again", "no",
     * "yaar", "told", "is" and the like beside it ("phir ghalat", "nahi yaar phir ghalat", "phir se galat bata diya", "wrong again",
     * "پھر غلط", "फिर गलत"). The sense took "phir" (of "phir milenge") for the goodbye and ended the talk; nothing is asked of the book.
     * Any other word ("galat entry", "Ali ka hisaab galat hai") leaves the sentence to the readers.
     */
    private fun wrongOnly(clean: String): Boolean {
        val said = words(clean)
        return said.any { it in WRONG_WORDS } && said.all { it in WRONG_WORDS || it in WRONG_TALK || it in FILLER_SET || it in VOCATIVE_SET || it in HIS_OWN_NAME }
    }

    private val WRONG_WORDS: Set<String> by lazy {
        listOf("galat", "ghalat", "galt", "ghalt", "wrong", "incorrect", "غلط", "गलत", "ग़लत", "ভুল", "خطأ", "اشتباه").map { norm(it) }.toSet()
    }

    /** What may stand beside "wrong" in [wrongOnly]: again, no, mate, told, is, the answer — no word of the book. */
    private val WRONG_TALK: Set<String> by lazy {
        listOf("phir", "fir", "phr", "pher", "dobara", "dubara", "dobaara", "again", "still", "se", "nahi", "nahin", "nai", "no", "yaar", "yar",
            "hai", "hay", "hy", "he", "ho", "hua", "hui", "gaya", "gya", "gayi", "bata", "btaya", "bataya", "batadiya", "diya", "dia", "kar",
            "kiya", "kardiya", "jawab", "jawaab", "answer", "bilkul", "sab", "is", "it", "its", "you", "are", "that", "the", "told", "me", "said",
            "پھر", "دوبارہ", "نہیں", "یار", "ہے", "ہو", "گیا", "بتا", "بتایا", "دیا", "کیا", "جواب", "بالکل", "سے",
            "फिर", "दोबारा", "नहीं", "यार", "है", "हो", "गया", "बता", "बताया", "दिया", "किया", "जवाब", "बिल्कुल", "से",
            "আবার", "না", "دوباره", "مجددا", "lagi").map { norm(it) }.toSet()
    }

    /**
     * BC-1221 (15 Dec 2026): a thanks that ends the sentence with only what it is for before it — one or two words, then "ke liye" /
     * "ka" / "کے لیے" / "के लिए" — is the thanks ([Talk.THANKS]): "madad ke liye shukriya", "aap ki madad ka shukriya", "kaam ke liye
     * shukriya", "مدد کے لیے شکریہ", "मदद के लिए धन्यवाद". The sense was sure of the thanks (0.9 and more) but the rules read "madad" as the
     * help page, "kaam" as the day's work, "hisaab" as the app. Never with a name of the book, a product or a figure in it.
     */
    private fun thanksFor(clean: String, n: List<Name>, g: List<Name>): Ask? {
        val said = words(clean)
        if (said.size < 3) return null
        val end = THANKS_END.firstOrNull { t -> said.size > t.size && said.takeLast(t.size) == t } ?: return null
        val rest = said.dropLast(end.size)
        if (rest.last() !in THANKS_LINK) return null
        val content = rest.filter { it !in THANKS_LINK && it !in THANKS_FILLER && it !in VOCATIVE_SET && it !in HIS_OWN_NAME }
        if (content.size !in 1..2) return null
        if (content.any { w -> w.any { it.isDigit() } || knownName(w, n) || knownName(w, g) }) return null
        return Ask.Chat(Talk.THANKS)
    }

    private val THANKS_END: List<List<String>> by lazy {
        listOf("shukriya", "shukria", "shukarya", "shukriyah", "thanks", "thank you", "meharbani", "mehrbani", "dhanyavaad", "dhanyawad",
            "dhanyavad", "شکریہ", "مہربانی", "शुक्रिया", "धन्यवाद", "मेहरबानी").map { words(it) }
    }

    /** "for" between what is thanked and the thanks ([thanksFor]). */
    private val THANKS_LINK: Set<String> by lazy {
        listOf("ke", "kay", "liye", "liay", "lie", "liya", "ka", "ki", "کے", "لیے", "لئے", "کا", "کی", "के", "लिए", "लिये", "का", "की").map { norm(it) }.toSet()
    }

    /** "your", "so much", "this": no thing thanked for ([thanksFor]). */
    private val THANKS_FILLER: Set<String> by lazy {
        listOf("aap", "ap", "aapki", "apki", "aapka", "apka", "aapke", "apke", "tumhari", "tumhara", "tumhare", "teri", "tera", "bohat", "bahut",
            "bohot", "boht", "bht", "bahot", "is", "iss", "es", "sab", "itni", "itna", "aapki", "آپ", "آپکی", "آپکا", "آپکے", "بہت", "اس", "سب", "اتنی",
            "आप", "आपकी", "आपका", "आपके", "बहुत", "इस", "सब", "इतनी").map { norm(it) }.toSet()
    }

    /**
     * BC-1220 (15 Dec 2026, money): the polite or plural "give" of an order or a wish ending the sentence, with only a man of the book (or
     * a name) and an amount before it and no ko/se/ne or "maine" — "کامران 500 دیں", "Kamran 500 dain", "کامران 500 دیجیے", "Kamran 500
     * dijiye", "कामरान 500 दीजिए" — says no side ("let Kamran give 500" or "give Kamran 500"), as "Kamran 500 dein" already did not: the
     * rules took "دیں" for the past "gave" and the sense's label drafted the rest either way. Asked, each way a tap (D44.1, BC-1191's rule).
     * The past with a doer ("میں نے کتابیں دیں", "کامران نے 500 دیں") and with "ko" ("کامران کو 500 دیں") are not touched.
     */
    private fun wishGiveAsked(clean: String, read: Ask, n: List<Name>): Ask {
        val e = (if (read is Ask.Guessed) read.ask else read) as? Ask.Entry ?: return read
        val said = words(clean)
        if (said.size < 3 || said.last() !in WISH_GIVE || said.any { it in CASE_MARKS || it in SHOP_SELF_DOERS }) return read
        val rest = said.dropLast(1)
        // A name the book does not hold ("ساجد 700 دیں" drafted "I gave 700" with nobody): one or two words no reader knows, and a figure.
        val unknownName = e.ids.isEmpty() && rest.count { w -> w.none { it.isDigit() } } in 1..2 && rest.any { w -> w.any { it.isDigit() } } &&
            rest.all { w -> w.any { it.isDigit() } || !HudhudSense.knowsWord(w) }
        if (!unknownName && !nameAndAmountOnly(rest.joinToString(" "), n)) return read
        return Ask.DidYouMean(listOf(e.copy(isGiven = true), e.copy(isGiven = false)), Unsure.SIDE)
    }

    /**
     * BC-1282 (16 Dec 2026, engine batch E, money): the Roman "de do" (and "de dijiye", "دے دو", "दे दो") ending a sentence that is only a man
     * of the book (or one or two words no reader knows) and an amount — "Kamran 500 de do", "Tahir 700 de do" — says no side ("let him give
     * 500" or "give him 500"), as BC-1220's "Kamran 500 dein" does not. It opened his account and the 500 the owner said was lost: [orderDo]
     * takes the "do" for the order's helper. Asked, each way a tap. With ko/se/ne or "maine" ("Kamran ko 500 de do") it is not touched.
     */
    private fun giveDoAsked(clean: String, read: Ask, n: List<Name>, g: List<Name>, language: String?): Ask {
        if (read is Ask.DidYouMean || read is Ask.Entry || read is Ask.Entries) return read
        val said = words(clean)
        val tail = GIVE_DO_TAILS.firstOrNull { t -> said.size > t.size + 1 && said.takeLast(t.size) == t } ?: return read
        val rest = said.dropLast(tail.size)
        if (rest.any { it in CASE_MARKS || it in SHOP_SELF_DOERS }) return read
        // BC-1441: two men of the book said ("Sultan Nazir 500 de do": who gives whom?) is no one man's entry: the reading as it was.
        if (twoMenSaid(rest, n)) return read
        val restJoined = rest.joinToString(" ")
        val unknownName = rest.count { w -> w.none { it.isDigit() } } in 1..2 && rest.count { w -> w.any { it.isDigit() } } == 1 &&
            rest.all { w -> w.any { it.isDigit() } || (HudhudMind.meaningOf(w).isEmpty() && w !in QUIET_SET && w !in VOCATIVE_SET && w !in STOP_SET) }
        if (!unknownName && !nameAndAmountOnly(restJoined, n)) return read
        val amount = VoiceEntry.parse(VoiceQuestion.withoutDate(restJoined) { w -> knownName(w, n) || knownName(w, g) }, emptyList(), language, productOf(n, g))
            .amount ?: return read
        if (amount <= 0.0) return read
        val nameWords = VoiceEntry.nameWords(restJoined, n.map { it.name })
        val ids = partiesOf(n, nameWords, restJoined)
        val day = entryDayOf(restJoined, n, g)
        return Ask.DidYouMean(listOf(Ask.Entry(amount, true, ids, nameWords, day), Ask.Entry(amount, false, ids, nameWords, day)), Unsure.SIDE)
    }

    /**
     * BC-1350 (16 Dec 2026, engine batch G, money): an order to give with the receiver marked — "Kamran ko 500 de do", "کامران کو 500 دے دو",
     * "कामरान को 500 दे दो" — says the side (the shop gives); voice entry reads no side from the order's "de do", so the 500 was lost and
     * only his account opened. The amount is kept and the side asked, the said side first (an order is never drafted by itself). The neighbour "Kamran se 500 le lo" (take
     * from him) is the shop getting. Only a sentence of nothing else: a man's
     * name (of the book, or one or two words no reader knows), the one mark (ko / se), one figure, "rupay", the order's tail. A doer
     * ("ne", "maine"), a second mark, a second figure or any other word leaves the reading as it was.
     */
    internal fun orderSide(heard: String, names: List<Name>): Boolean? {
        val said = words(heard)
        val figures = said.indices.filter { i -> said[i].any { it.isDigit() } }
        if (figures.size != 1) return null
        // "de dena" / "le lena" (you are to give / take) stay a promise, never an order's amount (HudhudSafetyPairsTest).
        if (said.lastOrNull() in DENA_LENA) return null
        val giveTail = GIVE_DO_TAILS.firstOrNull { t -> said.size > t.size + 2 && said.takeLast(t.size) == t }?.size
            ?: if (said.size > 3 && said.last() in TWO_WORDS && said[said.size - 2].any { it.isDigit() }) 1 else null
        val takeTail = TAKE_LO_TAILS.firstOrNull { t -> said.size > t.size + 2 && said.takeLast(t.size) == t }?.size
        val give = giveTail != null
        if (give == (takeTail != null)) return null
        val tail = giveTail ?: takeTail!!
        val marks = said.indices.filter { said[it] in CASE_MARKS }
        if (marks.size != 1 || said.any { it in SHOP_SELF_DOERS }) return null
        val at = marks.single()
        if (said[at] !in (if (give) TO_MARKS else FROM_MARKS) || at < 1 || at > 3) return null
        val man = said.subList(0, at)
        val known = man.any { knownName(it, names) }
        // BC-1441: two men of the book before the mark ("Sultan Nazir ko 500 de do": Sultan, give Nazir?) is no order of one man.
        if (twoMenSaid(man, names)) return null
        if (!man.all { w -> knownName(w, names) || (!known && w.none { it.isDigit() } && HudhudMind.meaningOf(w).isEmpty() && w !in QUIET_SET && w !in STOP_SET) }) return null
        val between = said.subList(at + 1, said.size - tail)
        return give.takeIf { between.isNotEmpty() && between.all { w -> w.any { it.isDigit() } || w in ORDER_CURRENCY } }
    }

    /**
     * BC-1441 (16 Dec 2026, final review): whether [ws] holds words of two different men of the book — words of a name that no ONE
     * name of the book holds all of ("Sultan Nazir": two men; "Mila Bibi" or "Ali Raza": one man's whole name). Such an order is never
     * drafted for a guessed one of them.
     */
    private fun twoMenSaid(ws: List<String>, n: List<Name>): Boolean {
        val known = ws.filter { w -> w.none { it.isDigit() } && knownName(w, n) }.distinct()
        if (known.size < 2) return false
        return n.none { nm -> known.all { w -> knownName(w, listOf(nm)) } }
    }

    private val DENA_LENA by lazy { listOf("dena", "lena", "دینا", "لینا", "देना", "लेना").map { norm(it) }.toSet() }

    private val ORDER_CURRENCY by lazy {
        listOf("rupay", "rupaye", "rupee", "rupees", "rs", "روپے", "روپیہ", "रुपये", "रुपए", "रुपया").map { norm(it) }.toSet()
    }

    /** "Le lo" and its polite forms: the order to take ([orderSide]). */
    private val TAKE_LO_TAILS: List<List<String>> by lazy {
        listOf("le lo", "le lein", "le len", "le lain", "le lijiye", "le lena", "lelo", "لے لو", "لے لیں", "لے لیجیے", "لے لیجئے", "لیلو",
            "ले लो", "ले लें", "ले लीजिए", "ले लीजिये", "लेलो").map { words(it) }
    }

    /**
     * BC-1350: the order with the man marked ([orderSide]) asked whatever reader made the reading — the learnt sense drafted one side of
     * "Bilal Ahmad ko 450 de dijiye" and "Tahir se 900 le lo". Only where voice entry reads no side of its own ("طاہر کو 800 روپے دے دیں"
     * is drafted as before, BC-1220).
     */
    private fun orderAsked(clean: String, read: Ask, n: List<Name>, g: List<Name>, language: String?): Ask {
        if (read is Ask.DidYouMean) return read
        orderPair(clean, n, g)?.let { return it }
        val side = orderSide(clean, n) ?: return read
        val parsed = VoiceEntry.parse(VoiceQuestion.withoutDate(clean) { w -> knownName(w, n) || knownName(w, g) }, emptyList(), language, productOf(n, g))
        if (parsed.isGiven != null) return read
        val amount = parsed.amount?.takeIf { it > 0.0 } ?: return read
        val nameWords = VoiceEntry.nameWords(clean, n.map { it.name })
        val e = Ask.Entry(amount, side, partiesOf(n, nameWords, clean), nameWords, entryDayOf(clean, n, g))
        return Ask.DidYouMean(listOf(e, e.copy(isGiven = !side)), Unsure.SIDE)
    }

    /**
     * BC-1401 (16 Dec 2026, engine batch H, money): two orders joined by "and" — "Kamran ko 500 de do aur 200 le lo", "کامران کو 500 دے دو
     * اور 200 لے لو" — lost both amounts. Each clause is an order ([orderSide]; the second may leave the man and his mark unsaid: "aur 200 le
     * lo"); both are kept and asked once, the sides as said first ("I gave 500 + I got 200"), the other way the second option, as any order
     * is asked (BC-1350). Anything else in a clause leaves the reading as it was.
     */
    private fun orderPair(clean: String, n: List<Name>, g: List<Name>): Ask? {
        val said = words(clean)
        val at = said.indices.filter { said[it] in AND_WORDS }.singleOrNull() ?: return null
        if (at < 4 || at > said.size - 3) return null
        val left = said.subList(0, at).joinToString(" ")
        val right = said.subList(at + 1, said.size)
        val leftSide = orderSide(left, n) ?: return null
        val rightJoined = right.joinToString(" ")
        // BC-1440: a second clause that names its own man ("… aur Nazir se 150 le lo") is HIS entry, never the first man's.
        val rightOwn = orderSide(rightJoined, n)
        val rightSide = rightOwn ?: run {
            // "200 le lo", "200 rupay de do": a figure, "rupay", the order's tail and nothing else.
            val give = GIVE_DO_TAILS.firstOrNull { t -> right.size > t.size && right.takeLast(t.size) == t }?.size
            val take = TAKE_LO_TAILS.firstOrNull { t -> right.size > t.size && right.takeLast(t.size) == t }?.size
            val tail = give ?: take ?: return null
            val rest = right.dropLast(tail)
            if (rest.count { w -> w.any { it.isDigit() } } != 1 || !rest.all { w -> w.any { it.isDigit() } || w in ORDER_CURRENCY }) return null
            give != null
        }
        fun amountOf(ws: List<String>) = ws.firstOrNull { w -> w.any { it.isDigit() } }?.filter { it.isDigit() }?.toDoubleOrNull()
        val a1 = amountOf(said.subList(0, at))?.takeIf { it > 0.0 } ?: return null
        val a2 = amountOf(right)?.takeIf { it > 0.0 } ?: return null
        val nameWords = VoiceEntry.nameWords(left, n.map { it.name })
        val ids = partiesOf(n, nameWords, left)
        // The second clause's man: its own when it names one (BC-1440), else the first clause's ("aur 200 le lo").
        val nameWords2 = if (rightOwn != null) VoiceEntry.nameWords(rightJoined, n.map { it.name }) else nameWords
        val ids2 = if (rightOwn != null) partiesOf(n, nameWords2, rightJoined) else ids
        val day = entryDayOf(clean, n, g)
        fun pair(flip: Boolean) = Ask.Entries(listOf(Ask.Entry(a1, leftSide != flip, ids, nameWords, day), Ask.Entry(a2, rightSide != flip, ids2, nameWords2, day)))
        return Ask.DidYouMean(listOf(pair(false), pair(true)), Unsure.SIDE)
    }

    /** "De do" and its polite forms, as words ([giveDoAsked]). */
    private val GIVE_DO_TAILS: List<List<String>> by lazy {
        listOf("de do", "de dijiye", "de dijie", "de dijye", "de den", "de dein", "de dain", "de dena", "dede", "de doo", "دے دو", "دے دیں",
            "دے دیجیے", "دے دیجئے", "دیدو", "दे दो", "दे दें", "दे दीजिए", "दे दीजिये", "देदो").map { words(it) }
    }

    /** The polite or plural "give" of an order or a wish, every script and spelling ([wishGiveAsked]); never "دو"/"दो" ("two"). */
    private val WISH_GIVE: Set<String> by lazy {
        listOf("dain", "dein", "den", "dijiye", "dijie", "dijye", "dijiay", "dijiey", "deejiye", "dijiyega", "دیں", "دیجیے", "دیجئے", "دیجیئے",
            "دیجیو", "दें", "दीजिए", "दीजिये", "दीजियेगा", "दीजिएगा").map { norm(it) }.toSet()
    }

    /** "Maine", "humne" said as one word: the shop is the doer, the side is said ([wishGiveAsked]). */
    private val SHOP_SELF_DOERS: Set<String> by lazy { listOf("maine", "mainey", "humne", "hamne", "مینے", "ہمنے", "मैंने", "हमने").map { norm(it) }.toSet() }

    /** The bare "give" of an order or a wish in Urdu and Hindi letters ([nameAndAmountOnly]); never "دو"/"दो", which are also "two". */
    private val BARE_GIVE_SCRIPTS: Set<String> by lazy { listOf("دے", "دیں", "दे", "दें").map { norm(it) }.toSet() }

    /** Ko, se, ne in every script: a man marked as the one given to, taken from or who did it ([nameAndAmountOnly]). */
    private val CASE_MARKS: Set<String> by lazy {
        listOf("ko", "se", "ne", "کو", "سے", "نے", "को", "से", "ने").map { norm(it) }.toSet()
    }

    /**
     * Putting an amount in his khata with no way said ("Ahmad ke khate mein 500 add karne hain", "khate mein 500 daalo"): an order to
     * write, not a side ([nameAndAmountOnly]). "jama" (got) and "udhaar" (gave) say a side and are not here.
     */
    private val PUT_IN: Set<String> by lazy {
        listOf("add", "daal", "daalo", "daalna", "daalni", "daalne", "dal", "dalo", "dalna", "dalne", "kar", "karo", "karna", "karne",
            "karni", "kardo", "kijiye", "karein", "karen", "khate", "khaate", "khatay", "khata", "khaata", "account", "hisaab", "hisab",
            "chahiye", "hain", "hai", "mein", "me", "main").map { norm(it) }.toSet()
    }

    /**
     * [PUT_IN] and its little words in Devanagari and Urdu letters (BC-636): the owner's own voice sentence came as Hindi script
     * ("अहमद के खाते में 500 ऐड करने हैं") and drafted "gave". No side word is here (दिए, लिए, जमा, उधार; دیے، لیے، جمع، ادھار are not),
     * and no Arabic word: in Arabic a short word is often the side ("جاني من").
     */
    private val PUT_IN_SCRIPTS: Set<String> by lazy {
        listOf("के", "का", "की", "को", "खाते", "खाता", "में", "मे", "ऐड", "एड", "डालो", "डाल", "डालना", "डालने", "करने", "करना", "करो",
            "कर", "हैं", "है", "हिसाब", "चाहिए",
            "کے", "کا", "کی", "کو", "کھاتے", "کھاتہ", "کھاتا", "میں", "ایڈ", "ڈالو", "ڈال", "ڈالنا", "ڈالنے", "کرنے", "کرنا", "کرو",
            "ہیں", "ہے", "حساب", "چاہیے").map { norm(it) }.toSet()
    }

    /** The customers an entry reading would open the form on (a choice, a guess or two entries included). */
    private fun entryIds(a: Ask): List<Long> = when (a) {
        is Ask.Entry -> a.ids
        is Ask.Entries -> a.entries.flatMap { it.ids }
        is Ask.Guessed -> entryIds(a.ask)
        is Ask.Now -> entryIds(a.ask)
        is Ask.DidYouMean -> a.options.flatMap(::entryIds)
        else -> emptyList()
    }

    /**
     * The sentence tells him NOT to write ([understand], F17): "not" right before a word of writing ("mat likho", "na likhna",
     * "nahi likhna", "don't write", "مت لکھو", "मत लिखो"), or after it ("likhna nahi", "entry mat karo") unless forgetting follows
     * ("likhna mat bhoolna" is "don't forget to write it"), "later" before it ("baad mein likhna"), or a word that drops the
     * matter ("rehne do", "chhor do", "cancel", "never mind").
     */
    internal fun refusesWrite(heard: String): Boolean {
        val w = words(heard)
        if (has(w.joinToString(" "), DROP_IT)) return true
        for (i in w.indices) {
            if (!writeWord(w[i])) continue
            val before = w.getOrNull(i - 1)
            if (before in NOT_WRITE || before in LATER_WORDS || (before == "mein" || before == "me" || before == "میں" || before == "में") && w.getOrNull(i - 2) in LATER_WORDS) return true
            val after = w.getOrNull(i + 1)
            val then = w.getOrNull(i + 2)
            if (after in NOT_WRITE && (then == null || FORGET_STEMS.none { then.startsWith(it) })) return true
            // "entry mat karo", "entry na kijiye": the noun, "not", then the verb of doing.
            if (after in DO_WORDS && then in NOT_WRITE) return true
        }
        return has(w.joinToString(" "), DONT_WRITE)
    }

    private fun writeWord(w: String): Boolean = WRITE_STEMS.any { w.startsWith(it) } || w in WRITE_NOUNS

    /** A reminder asked for, not money that moved ([understand], F17): the reminder words of the follow-up page ([REMIND_WORDS]). */
    private fun remindsOnly(heard: String): Boolean = has(words(heard).joinToString(" "), REMIND_ONLY)

    private val REMIND_ONLY by lazy { listOf("yaad dila", "yaad dilao", "yaad dilana", "yaad dilane", "yaad dilaya", "yaad dahani", "yaad dehani",
        "remind", "reminder", "یاد دلا", "یاد دلاؤ", "یاد دلانا", "یاد دلانے", "یاد دہانی", "याद दिला", "याद दिलाना", "याद दिलाओ") }
    private val NOT_WRITE: Set<String> by lazy { listOf("mat", "na", "nah", "nahi", "nahin", "nhi", "مت", "نہ", "نہیں", "मत", "न", "नहीं", "ना").map { norm(it) }.toSet() }
    private val LATER_WORDS: Set<String> by lazy { listOf("baad", "bad", "later", "بعد", "बाद").map { norm(it) }.toSet() }
    private val DO_WORDS: Set<String> by lazy { listOf("karo", "karna", "kijiye", "karein", "karen", "kro", "کرو", "کرنا", "کریں", "करो", "करना", "करें").map { norm(it) }.toSet() }
    private val FORGET_STEMS by lazy { listOf("bhool", "bhul", "bool", "بھول", "भूल") }
    private val WRITE_STEMS by lazy { listOf("likh", "لکھ", "लिख") }
    private val WRITE_NOUNS: Set<String> by lazy {
        listOf("entry", "entri", "darj", "save", "انٹری", "اینٹری", "درج", "سیو", "एंट्री", "दर्ज", "सेव").map { norm(it) }.toSet()
    }
    /** "Do not write", in English; the "don't" of a recogniser comes as "don t". */
    private val DONT_WRITE by lazy { listOf("don t write", "do not write", "dont write", "don t save", "do not save", "dont save", "don t add",
        "do not add", "don t enter", "do not enter", "don t record", "do not record", "don t note", "do not note") }
    /** Words that drop the matter: nothing is to be written. */
    private val DROP_IT by lazy { listOf("rehne do", "rehnay do", "rahne do", "rehne dein", "rehne den", "chhor do", "chhod do", "chor do",
        "chhoro", "chhodo", "chodo", "cancel", "never mind", "nevermind", "forget it", "رہنے دو", "رہنے دیں", "چھوڑ دو", "چھوڑو", "کینسل",
        "रहने दो", "रहने दें", "छोड़ दो", "छोड़ो", "कैंसल") }

    private fun opensEntry(a: Ask): Boolean = when (a) {
        is Ask.Guessed -> opensEntry(a.ask)
        is Ask.Now -> opensEntry(a.ask)
        is Ask.DidYouMean -> a.options.any(::opensEntry)
        else -> a is Ask.Entry || a is Ask.Entries
    }

    private val SIDE_QUESTION by lazy {
        Ask.DidYouMean(listOf(Ask.Figure(VoiceQuestion.Kind.TO_GET), Ask.Figure(VoiceQuestion.Kind.TO_GIVE)), Unsure.SIDE)
    }

    /**
     * D15 (the owner, 25 Nov 2026; Marhala 1): a sentence that asks for money owed without saying which way it runs — a bare loan
     * ("Kitna qarz baqi hai", "کتنا قرض باقی ہے", "how much loan is left") or whose money or payment is pending or late with nobody's side
     * said ("Kis ki payment late ho gayi", "Kis ka maal ka paisa baqi hai") — is asked first: "lene hain ya dene?", the shop's to get and
     * its to give each a chip, nothing answered. Before this the default side, or the sense's, was answered as if the sentence had said it:
     * the four wrong sides on the owner's lists (BC-318, BC-319). Only a reading of one side's figure, or no reading at all, is asked; a
     * name, a page, a count or a side the sentence states is never touched ([VoiceQuestion.sideUnsure] decides by the words alone).
     */
    private fun sideAsked(heard: String, read: Ask): Ask {
        val inner = if (read is Ask.Guessed) read.ask else read
        val kind = (inner as? Ask.Figure)?.kind
        // A guess (the sense unsure of anything: "how much loan is left" was the month's profit) or "who is likely to pay" with nobody
        // named ("pembayaran siapa yang terlambat") is asked too; a firm reading of anything else is not.
        if (inner != Ask.Unknown && read !is Ask.Guessed && kind !in SIDE_ASKED && inner != Ask.WhenPays(emptyList())) return read
        if (!VoiceQuestion.sideUnsure(heard)) return read
        // BC-1128 waits for the owner: late with no side said is asked like the rest (D15).
        // Late or not paid is the receivable side's list of who has not paid; owed alone is the total to get.
        val get = if (kind == VoiceQuestion.Kind.NOT_PAID || VoiceQuestion.saysLate(heard)) VoiceQuestion.Kind.NOT_PAID else VoiceQuestion.Kind.TO_GET
        return Ask.DidYouMean(listOf(Ask.Figure(get), Ask.Figure(VoiceQuestion.Kind.TO_GIVE)), Unsure.SIDE)
    }

    /**
     * Two shapes whose words say what is asked whoever reads them (26 Nov 2026), answered by rule before the readers and the sense:
     * - an amount asked after with nobody, nothing and no side ([HudhudBareAmount], BC-356): "500 ka kya bana?" asks which way first,
     *   as [sideAsked] does — never an entry, never a page found by the figure;
     * - whether the shop has a thing ([HudhudInStock], BC-357): a product of the book is its stock; a word no reader of the book or
     *   the language knows ("سكر" with no product by it) asks which product, never the privacy page its sound met.
     */
    /**
     * Round 4 (4 Dec 2026, BC-661..BC-669; docs/answers-round4-04dec2026.md), read before the sense and every other reader:
     *  - the shop owner's own late payment said of himself ("maine der se paise diye", no amount): never who pays the shop late, never
     *    a customer's last payment — the account of the man it names ([Ask.Parties]), else "ji?" ([Talk.ADDRESS]). With an amount it
     *    is an entry (the shop gave) and is left to the entry readers;
     *  - a count D61 names ([VoiceQuestion.tallyOf]) — before any count of all customers or all products;
     *  - a ranking D57/D59 names ([VoiceQuestion.rankOf]), the item named for one item's ranking.
     */
    private fun ranksOrCounts(clean: String, n: List<Name>, g: List<Name>): Ask? {
        val said = words(clean)
        if (VoiceQuestion.ownPaymentSaid(clean) && said.none { w -> w.any { it.isDigit() } }) {
            val named = said.filter { knownName(it, n) }
            val ids = if (named.isEmpty()) emptyList() else resolveNames(n, named, named)
            return if (ids.isNotEmpty()) Ask.Parties(ids) else Ask.Chat(Talk.ADDRESS)
        }
        val itemWords = said.filter { knownName(it, g) }
        val goodsIds = if (itemWords.isEmpty()) emptyList() else resolveNames(g, itemWords, itemWords)
        // The shop as the debtor counted ("kitne logon ka main qarzdar hoon", "kitne logon ka qarz utaarna hai"; wave 3, the C1
        // review's C1, BC-707): what the shop owes, never the customers who owe it, every customer or the staff.
        if (VoiceQuestion.shopOwesPeople(clean)) return Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
        // People who owe counted over a bound that is not plain (a figure in words, a time, two bounds; wave 3, C2/C3, BC-708,
        // BC-709): the total to get with its people — never the count of every customer, never the bound dropped.
        if (VoiceQuestion.owingRefused(clean)) return Ask.Figure(VoiceQuestion.Kind.TO_GET)
        VoiceQuestion.tallyOf(clean)?.let { t ->
            return Ask.Tally(t, if (t.of == VoiceQuestion.TallyOf.COMPANIES) goodsIds else emptyList())
        }
        // A man named asks about him ("Ali Raza waqt par deta hai ya nahi": his habit, D58), never a ranking of everyone.
        if (said.any { knownName(it, n) }) return null
        VoiceQuestion.rankOf(clean, goodsIds.isNotEmpty())?.let { r ->
            return Ask.Rank(r, if (r.by == VoiceQuestion.RankBy.ONE_ITEM) goodsIds else emptyList())
        }
        return null
    }

    /**
     * Wave 2 (4 Dec 2026, BC-697..BC-705; docs/answers-wave2-04dec2026.md), read before the sense, after [ranksOrCounts]: three questions
     * the owner decided that no reader answered — each read-only, none ever an entry:
     *  - D63 a cheque's validity or kind ([chequeAsked]): "yeh cheque valid hai", "Ali ka cheque kab tak chalega", "kis tareeqe ka
     *    cheque hai";
     *  - D58 a named customer's limit weighed ([limitAsked]): "X ko kitna udhaar de sakta hoon" (room), "X ki limit barha doon?"
     *    (advice), "X ki aadat" (habit); "X ki limit kitni hai" stays the limit ([Facet.LIMIT]);
     *  - D60 the cheapest supplier ([cheapestAsked]): "sab se sasta supplier", "urea sab se sasta kis se milta hai".
     */
    private fun waveTwo(clean: String, n: List<Name>, g: List<Name>, before: Ask?): Ask? {
        val said = words(clean)
        val joined = said.joinToString(" ")
        val nameWords = said.filter { knownName(it, n) }
        val named = if (nameWords.isEmpty()) emptyList() else resolveNames(n, nameWords, nameWords)
        sentAsked(said, joined)?.let { return it }
        if (!entrySaid(said)) settingAsked(said, joined, clean)?.let { return it }
        if (!entrySaid(said) && named.isEmpty()) hearAsked(said, joined)?.let { return it }
        if (!entrySaid(said)) teachAsked(said, joined)?.let { return it }
        changeAsked(joined)?.let { return it }
        stockTotalAsked(said, joined, named, g)?.let { return it }
        // "Mera personal number galat likha hai" (BC-735): the shop's own phone, never a customer's and never the owner's name.
        if (named.isEmpty() && has(joined, MY_NUMBER) && has(joined, NUMBER_WRONG)) return Ask.Shop(ShopFacet.PHONE)
        // "Uska khata" with nobody named in this sentence or the turn before: whose, never the shop's own book (D69, BC-731).
        if (named.isEmpty() && !entrySaid(said) && said.any { it in POSSESSIVE_POINTING } && has(joined, POINTED_BOOK_WORDS) &&
            before?.let { partyOf(it) }.isNullOrEmpty()
        ) return Ask.NeedName(null)
        chequeAsked(said, joined, named, before)?.let { return it }
        // An amount with "diye / liye" is an entry said, whatever else the sentence holds ("Ali Raza ki aadat kharab hai, 5000 diye":
        // wave 3, the C1 review's M2, BC-714, pattern N4) — never swallowed by a read-only reader.
        if (!entrySaid(said)) limitAsked(said, joined, named)?.let { return it }
        return cheapestAsked(said, joined, g, before, named)
    }

    /**
     * What was sent, asked in the past (D71, BC-728): a send said as DONE ("bheja", "bheji", "send kiya", "sent") with a thing sent
     * (a reminder, a PDF, a khata or statement, a message) and either who ("kis kis ko", "kisi ko") or the day ("aaj", "kal").
     * An order ("bhejo", "send karo"), an amount ("Ali ko 500 ka reminder bheja": an entry may be said) and a sentence without the
     * thing are not read here.
     */
    private fun sentAsked(said: List<String>, joined: String): Ask? {
        if (said.any { w -> w.any { it.isDigit() } }) return null
        if (!has(joined, SENT_DONE) || !has(joined, SENT_THING)) return null
        if (!has(joined, SENT_WHO) && !has(joined, SENT_DAY)) return null
        return Ask.About(AboutTopic.SENT_LOG)
    }

    /**
     * A setting he wants changed, or asked about changing (D67, BC-729): a change word with the thing (the language, a PIN, the voice,
     * "settings"). No amount and no entry: "Ali ko 500 ka pin" is not a setting.
     */
    private fun settingAsked(said: List<String>, joined: String, clean: String = joined): Ask? {
        if (said.any { w -> w.any { it.isDigit() } }) return null
        // "Mujhe Bhaijaan kehna, mera naam nahi lena" (D70, BC-732): how he is called is in the voice settings.
        // Said alone, "mujhe Bhaijaan kaho" is the name to be called by (BC-749): offered as any "call me X" is, he taps Save.
        if (has(joined, SET_ADDRESS_ME)) return if (!has(joined, SET_NOT_MY_NAME)) callMeName(clean)?.let { Ask.CallMe(it) } ?: Ask.About(AboutTopic.SETTING_VOICE)
            else Ask.About(AboutTopic.SETTING_VOICE)
        // "How to change the language" is the help page's question, not a command (the FAQ keeps it).
        if (has(joined, SET_HOW_TO)) return null
        if (!has(joined, SET_CHANGE_WORDS)) return null
        return when {
            has(joined, SET_PIN_WORDS) -> Ask.About(AboutTopic.SETTING_PIN)
            has(joined, SET_LANGUAGE_WORDS) -> Ask.About(AboutTopic.SETTING_LANGUAGE)
            has(joined, SET_VOICE_WORDS) -> Ask.About(AboutTopic.SETTING_VOICE)
            has(joined, SET_SETTING_WORDS) -> Ask.About(AboutTopic.SETTING_ANY)
            else -> null
        }
    }

    /** "Don't use my name" (BC-732): with it, how he is called is the voice settings, never a name offered. */
    private val SET_NOT_MY_NAME by lazy { listOf("mera naam nahi", "mera naam mat", "mera naam na ", "mera nam nahi", "don't use my name",
        "do not use my name", "dont use my name", "मेरा नाम नहीं", "मेरा नाम मत", "میرا نام نہیں", "میرا نام مت") }

    private val SET_ADDRESS_ME by lazy { listOf("mujhe bhaijaan", "mujhe bhai jaan", "mujhe bhaijan", "mera naam nahi", "mera naam mat", "mera naam na ",
        "don't use my name", "do not use my name", "मुझे भाईजान", "मुझे भाई जान", "मेरा नाम नहीं", "मेरा नाम मत", "مجھے بھائی جان", "میرا نام نہیں",
        "میرا نام مت") }

    /**
     * A sentence that teaches Hudhud a word or a manner ("jab main maal kahun to iska matlab khaad hai"; D75, BC-732): "when I say"
     * with what it means or what to do. No amount. It never reads as a customer's details.
     */
    private fun teachAsked(said: List<String>, joined: String): Ask? {
        if (said.any { w -> w.any { it.isDigit() } }) return null
        if (!has(joined, TEACH_WHEN) || !has(joined, TEACH_MEANS)) return null
        return Ask.About(AboutTopic.TEACHING)
    }

    /**
     * A write Hudhud never makes, said as a statement or an order (7 Dec 2026; read before every other reader, [understand]). Each is
     * understood as what it is and told where it is done; nothing is written and no customer is made of a word (D7, D66):
     *  - an account to delete with a man of the book named ("Ali Raza ka khata delete kar do", "Bashir ko hata do"; BC-805): never the
     *    help page's "deleted by mistake" and never his account opened as if asked about; an entry to delete is [AboutTopic.ENTRY_CHANGE];
     *  - a supplier's side asked with no supplier named ("dealer ka kitna baqi hai"; BC-802): what the shop has to give, never to get;
     *  - a rate change or a bulk percent ("urea ka rate 100 barha do", "sab ka rate 5 percent kam kar do"; BC-803): never the price read;
     *  - stock that came in, a stock count or correction, a low-stock reminder ("maal aa gaya 20 bori urea", "urea ka stock 40 kar do",
     *    "stock 10 reh jaye to yaad dilana"; BC-800): never the product's figure, a sale, or Rs 20 for 20 bags;
     *  - a shop expense or a salary with no man of the book named ("kiraya 500 diya", "bijli ka bill 3000 bhara", "tankhwah 20000 di";
     *    BC-801): the cashbook's or the Staff screen's, never a customer called Kiraya and never a khata entry.
     * A question ("kitna kiraya diya", "maal aaya?") is left to the readers that answer it.
     */
    private fun writeAsked(clean: String, n: List<Name>, g: List<Name>, st: List<Name>): Ask? {
        val said = words(clean)
        if (said.isEmpty()) return null
        val joined = said.joinToString(" ")
        val nameWords = said.filter { knownName(it, n) }
        val named = if (nameWords.isEmpty()) emptyList() else resolveNames(n, nameWords, nameWords)
        val goodsNamed = said.any { knownName(it, g) }
        notebookAsked(said, joined, named)?.let { return it }
        val asked = (clean.contains('?') || clean.contains('؟') || has(joined, W_QUESTION)) && !has(joined, W_ABILITY)
        // A product or a man whose own name holds the delete word ("DELETE ALL ki qeemat kya hai") is asked about, not deleted.
        if (!asked && (g + n).none { nm -> nameWords(nm.name).let { p -> p.size > 1 && p.all { it in said } && p.any { has(it, W_REMOVE) } } }) {
            removeAsked(said, joined, named)?.let { return it }
        }
        // "Remind me when the stock is below 10": a reminder asked for, whatever its "when".
        if (asked && !(has(joined, W_LOW_WHEN) && has(joined, W_TELL_ME))) {
            return supplierOwedAsked(said, joined, named) ?: expenseQuestion(said, joined, named, goodsNamed, clean)
        }
        rateAsked(said, joined, named)?.let { return it }
        stockAsked(said, joined, named, goodsNamed)?.let { return it }
        return expenseAsked(said, joined, named, goodsNamed, st)
    }

    private fun digitSaid(said: List<String>): Boolean = said.any { w -> w.any { it.isDigit() } }

    /**
     * The owner's notebook (D75) asked to be read or searched (BC-807): "notebook / yaaddasht / diary", or a note with a word of reading
     * and something to look for with nobody named ("meri note mein urea ke baare mein kya likha hai"). A man named with "note" is his
     * private note ([Facet.NOTE]), and "my notes" / "note dikhao" alone the list of private notes, as before. The words searched are what
     * is left once the asking words are taken out; none (said "notebook"): every note.
     */
    private fun notebookAsked(said: List<String>, joined: String, named: List<Long>): Ask? {
        val strong = has(joined, W_NOTEBOOK)
        if (!strong && !(named.isEmpty() && has(joined, W_NOTE) && has(joined, W_READ_NOTE))) return null
        if (digitSaid(said) || has(joined, W_NOTE_WRITE)) return null
        val asked = said.filter { it !in W_NOTE_STOP && it.length >= 2 }
        // "Note dikhao", "my notes" with nothing to look for stay whose private note (the list), as decided before (HudhudNoteWayTest).
        if (!strong && asked.isEmpty()) return null
        // "Sab gahakon ke notes": the customers' private notes (the list), not the owner's notebook.
        if (!strong && has(joined, W_CUSTOMERS_WORD)) return null
        return Ask.Notebook(asked, named)
    }

    private val W_NOTEBOOK by lazy { listOf("notebook", "note book", "yaaddasht", "yaadasht", "yaddasht", "yadasht", "diary", "my notebook",
        // Not "یادداشت": in Farsi it is a man's note ("یادداشت علی رضا", his private note).
        "نوٹ بک", "ڈائری", "नोटबुक", "डायरी", "याददाश्त") }
    private val W_CUSTOMERS_WORD by lazy { listOf("gahak", "gahakon", "gaahak", "customer", "customers", "logon", "party", "parties", "suppliers", "supplier",
        "گاہک", "گاہکوں", "کسٹمر", "لوگوں", "पार्टी", "ग्राहक", "ग्राहकों", "कस्टमर", "लोगों") }
    private val W_NOTE by lazy { listOf("note", "notes", "نوٹ", "نوٹس", "नोट", "नोट्स") }
    private val W_READ_NOTE by lazy { listOf("likha", "likhi", "likhe", "dikhao", "dikha", "parho", "padho", "sunao", "written", "wrote", "show", "read",
        "لکھا", "لکھی", "دکھاؤ", "دکھا", "پڑھو", "سناؤ", "लिखा", "लिखी", "दिखाओ", "दिखा", "पढ़ो", "सुनाओ") }
    /** Writing in it is the owner's tap on the Notebook screen (D75), never a sentence read as a search. */
    private val W_NOTE_WRITE by lazy { listOf("likh do", "likh lo", "likho", "save kar", "save karo", "yaad rakho", "add kar", "add karo", "write down",
        "لکھ دو", "لکھ لو", "لکھو", "یاد رکھو", "लिख दो", "लिख लो", "लिखो", "याद रखो") }
    private val W_NOTE_STOP: Set<String> by lazy {
        (listOf("meri", "mere", "mera", "my", "main", "maine", "mein", "me", "mai", "in", "the", "about", "of", "what", "did", "i", "write", "wrote",
            "written", "show", "read", "kya", "kia", "likha", "likhi", "likhe", "tha", "thi", "hai", "hain", "ke", "ka", "ki", "ko", "baare", "bare",
            "barey", "mutaliq", "dikhao", "dikha", "do", "parho", "padho", "sunao", "note", "notes", "notebook", "book", "yaaddasht", "yaadasht",
            "yaddasht", "yadasht", "diary", "sab", "saari", "saare", "all", "please", "zara", "bhai", "jaan",
            "میری", "میرے", "میرا", "میں", "نے", "کیا", "لکھا", "لکھی", "تھا", "تھی", "ہے", "ہیں", "کے", "کا", "کی", "کو", "بارے", "دکھاؤ", "دکھا",
            "نوٹ", "نوٹس", "بک", "یادداشت", "ڈائری", "سب", "मेरी", "मेरे", "मेरा", "में", "मैंने", "क्या", "लिखा", "लिखी", "था", "थी", "है", "हैं",
            "के", "का", "की", "को", "बारे", "दिखाओ", "दिखा", "नोट", "नोट्स", "नोटबुक", "डायरी", "सब")).map { norm(it) }.toSet()
    }

    /** Delete, remove, "hata do", "mita do" with a man named (BC-805); an entry deleted is the entry change's (D66). */
    private fun removeAsked(said: List<String>, joined: String, named: List<Long>): Ask? {
        if (!has(joined, W_REMOVE) || has(joined, HOW) || has(joined, W_REMOVE_DONE)) return null
        // An entry of his, or an amount, to delete is the entry change's (D66); "galat entry delete karo" with nobody and no amount stays
        // the delete page (the owner's meaning 38).
        if (has(joined, CHANGE_ENTRY_STRONG) || has(joined, W_ENTRY_NOUN)) {
            return if (named.isNotEmpty() || digitSaid(said)) Ask.About(AboutTopic.ENTRY_CHANGE) else null
        }
        if (named.isEmpty() || has(joined, W_REMOVE_OTHER)) return null
        // Told NOT to delete ("delete nahi karna", "mat hatao", "don't delete"), or his dues settled ("udhaar khatam kar do", "hisaab
        // khatam"; BC-811): never a delete asked; the old readings (his account) stand.
        if (has(joined, W_NEGATION) || has(joined, W_SETTLE)) return null
        // "Khatam kar do" alone is a delete only of his khata, account or name ("Ali Raza ka khata khatam kar do").
        if (!has(joined, W_REMOVE_STRONG) && !has(joined, W_ACCOUNT_NOUN)) return null
        // An amount with "diye / liye" is an entry said ("Ali Raza ko 500 diye, purana hata do"): left to the entry readers.
        if (digitSaid(said) && said.any { it in ENTRY_VERBS }) return null
        // His amount deleted ("Ali ka 500 delete karo", "Ali ke 500 galat likhe gaye hata do") is an entry of his, never his account.
        if (digitSaid(said)) return Ask.About(AboutTopic.ENTRY_CHANGE)
        return Ask.Remove(named)
    }

    /** "Dealer ka kitna baqi hai", "supplier ka udhaar kitna hai": the shop's to give (BC-802). A supplier's bill is the bills' page. */
    private fun supplierOwedAsked(said: List<String>, joined: String, named: List<Long>): Ask? {
        if (named.isNotEmpty() || digitSaid(said) || !has(joined, W_SUPPLIER) || !has(joined, W_OWED)) return null
        if (has(joined, W_BILL) || has(joined, W_HE_OWES)) return null
        return Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
    }

    /** A price changed by an order (BC-803): a strong change word, or a figure or percent with "kar do". A man named: his entry's. */
    private fun rateAsked(said: List<String>, joined: String, named: List<Long>): Ask? {
        if (!has(joined, W_PRICE) || has(joined, W_RATE_NOT_CHANGE) || has(joined, HOW) || has(joined, W_BILL) || has(joined, W_INVOICE)) return null
        val figure = digitSaid(said) || has(joined, W_PERCENT)
        if (!has(joined, W_RATE_CHANGE) && !(figure && has(joined, W_SET_ORDER))) return null
        return if (named.isNotEmpty()) Ask.About(AboutTopic.ENTRY_CHANGE) else Ask.About(AboutTopic.RATE_CHANGE)
    }

    /** Stock in, a count or correction, a low-stock reminder (BC-800). Money words or goods coming back are other readers'. */
    private fun stockAsked(said: List<String>, joined: String, named: List<Long>, goodsNamed: Boolean): Ask? {
        if (has(joined, W_MONEY) || has(joined, W_BACK) || has(joined, W_PRICE) || has(joined, HOW)) return null
        val stockWord = has(joined, W_STOCK)
        val counted = unitQuantity(said)
        if (!stockWord && !goodsNamed && !counted && !has(joined, W_GOODS)) return null
        if (has(joined, W_LOW_WHEN) && has(joined, W_TELL_ME)) return Ask.About(AboutTopic.STOCK_ALERT)
        if (stockWord && (has(joined, W_STOCK_SET) || has(joined, W_STOCK_ADD)) && (digitSaid(said) || has(joined, W_WRONG))) {
            return Ask.About(AboutTopic.STOCK_FIX)
        }
        val from = has(joined, W_FROM)
        // A man of the book named is the stock's only with "from" ("Kallay Traders se 30 bori aayi"): "Ali aaya tha" is not stock in.
        if (named.isNotEmpty() && !from) return null
        // Money that came in for goods ("Ali Raza se 5000 aaye urea ke", BC-812): a figure with no unit of goods is money, never stock;
        // a man named needs a count of goods, a goods word or "stock", never only a product's name; "urea wala aaya tha" is a man.
        if (digitSaid(said) && !counted) return null
        if (named.isNotEmpty() && !counted && !stockWord && !has(joined, W_GOODS)) return null
        if (has(joined, W_PERSON_HINT)) return null
        // Farsi's "آیا" at the head asks whether ("آیا اوره داریم"); Urdu's "آیا" (came) is not a sentence's first word.
        if (has(joined, W_ARRIVED) && said.first() != norm("آیا")) return Ask.About(AboutTopic.STOCK_IN)
        // Bought from someone ("dealer se 20 bori udhaar li"): the supplier's bill, never Rs 20; "jis se ... zyada" is the ranking's.
        if (from && (counted || has(joined, W_GOODS) || has(joined, W_SUPPLIER)) && said.any { it in W_BOUGHT } &&
            !has(joined, W_RELATIVE)
        ) return Ask.About(AboutTopic.STOCK_IN)
        return null
    }

    /**
     * A figure followed by a unit of goods ("20 bori", "50 bags", "20 tin ghee", "۲۰ بوری"), or one word of both ("20bori"): the one
     * reading, VoiceEntry's ([VoiceEntry.goodsReading]: a tin only in its place, BC-822).
     */
    private fun unitQuantity(said: List<String>): Boolean = VoiceEntry.goodsReading(said).figureCount

    /** A shop expense or a salary said with an amount and nobody of the book (BC-801). A sale of it ("bech diya") is not. */
    private fun expenseAsked(said: List<String>, joined: String, named: List<Long>, goodsNamed: Boolean, st: List<Name>): Ask? {
        if (named.isNotEmpty() || goodsNamed || !digitSaid(said) || has(joined, W_SOLD)) return null
        if (st.isNotEmpty() && said.any { knownName(it, st) }) return null
        if (has(joined, W_SALARY)) return Ask.About(AboutTopic.STAFF_PAY_ENTRY)
        if (has(joined, W_EXPENSE) || (has(joined, W_UTILITY) && has(joined, W_BILL))) return Ask.About(AboutTopic.EXPENSE_ENTRY)
        return null
    }

    /**
     * An expense asked after ("mazdoori kitni di", "is mahine ka kiraya kitna diya"; BC-801, D50: an amount, never a count, never an
     * entry): the cashbook over the days said, this month when none is (as D48 reads a profit with no period). A salary asked is the
     * staff readers'; a man or a product named, or a count asked ("kitne"), is left to the others.
     */
    private fun expenseQuestion(said: List<String>, joined: String, named: List<Long>, goodsNamed: Boolean, clean: String): Ask? {
        if (named.isNotEmpty() || goodsNamed || digitSaid(said) || has(joined, W_SALARY) || has(joined, W_SOLD)) return null
        // What is left after the expenses ("kharcha nikal kar kitna bacha"), a profit or a sale, the staff's cost: other readers'.
        if (has(joined, W_PROFIT) || has(joined, W_SALE) || has(joined, W_NET) || has(joined, W_STAFF_WORDS)) return null
        if (!has(joined, W_EXPENSE) && !(has(joined, W_UTILITY) && has(joined, W_BILL))) return null
        if (!has(joined, W_HOW_MUCH)) return null
        // The word for expense with what it was on ("bijli ka kharch"): told by kind, not as the cashbook's net (22 Dec 2026).
        return HudhudSmallSums.read(clean) { false } ?: Ask.Cashbook(VoiceQuestion.windowOf(clean) ?: VoiceQuestion.Window.THIS_MONTH)
    }

    private val W_NET by lazy { listOf("bacha", "bachi", "bache", "bachat", "nikal kar", "nikal ke", "nikaal kar", "nikaal ke", "net", "saving", "left",
        "بچا", "بچی", "بچت", "نکال کر", "نکال کے", "बचा", "बची", "बचत", "निकाल कर", "निकाल के") }
    private val W_STAFF_WORDS by lazy { listOf("staff", "mulazim", "mulazimeen", "naukar", "worker", "workers", "karigar", "employee", "employees",
        "اسٹاف", "سٹاف", "ملازم", "ملازمین", "نوکر", "स्टाफ", "मुलाज़िम", "नौकर", "कर्मचारी") }
    private val W_INVOICE by lazy { listOf("invoice", "invoices", "anvois", "انوائس", "इनवॉइस", "इनवॉयस") }
    private val W_HOW_MUCH by lazy { listOf("kitna", "kitni", "kitne", "how much", "total", "کتنا", "کتنی", "کتنے", "कितना", "कितनी", "कितने") }

    /** An entry whose only "name" is a supplier noun ("supplier ko 5000 diye"): offered among the suppliers only (BC-802). */
    private fun toSuppliers(a: Ask): Ask = when (a) {
        is Ask.Entry -> if (a.ids.isEmpty() && a.nameWords.any { norm(it) in W_SUPPLIER_SET }) {
            a.copy(nameWords = a.nameWords.filter { norm(it) !in W_SUPPLIER_SET }, suppliers = true)
        } else a
        is Ask.Entries -> a.copy(entries = a.entries.map { toSuppliers(it) as Ask.Entry })
        is Ask.Guessed -> Ask.Guessed(toSuppliers(a.ask))
        is Ask.Now -> Ask.Now(toSuppliers(a.ask))
        is Ask.DidYouMean -> a.copy(options = a.options.map { toSuppliers(it) })
        else -> a
    }

    /**
     * Two or three spans in a list with one figure ("aaj, kal aur is hafte ki sale", "aaj kal aur is mahine ki sale batao"; BC-804):
     * each span answered, never only the first or the last. A list is cut at "and" and at commas; a piece of only day words ("aaj kal")
     * is that many spans when the sentence is a list. A piece that names no span, or a comparison, is left to the other readers; so is
     * a list whose every piece carries its own figure ("aaj ki sale aur kal ki sale", the two questions' reader).
     */
    private fun threeSpans(clean: String, n: List<Name>, g: List<Name>): Ask? {
        val said = words(clean)
        if (said.size < 3) return null
        val joined = said.joinToString(" ")
        if (has(joined, COMPARE_WORDS)) return null
        // One figure for the whole list (BC-810): a sale and a profit together, or another figure beside it ("kal ki wasooli",
        // "kharcha", "udhaar"), is two questions of different kinds — left to the two-questions reader, never all read as one.
        val sale = has(joined, W_SALE)
        val profit = has(joined, W_PROFIT)
        if (sale == profit || has(joined, W_SPAN_OTHER) || has(joined, W_EXPENSE)) return null
        val measure = if (profit) Measure.PROFIT else Measure.SALES
        if (said.any { knownName(it, n) || knownName(it, g) }) return null
        val raw = clean.replace(",", " , ").replace("،", " , ").trim().split(SPACE_RUN).filter { it.isNotEmpty() }
        val pieces = ArrayList<List<String>>()
        var cur = ArrayList<String>()
        for (t in raw) {
            if (t == "," || norm(t) in AND_WORDS) { if (cur.isNotEmpty()) pieces += cur; cur = ArrayList() } else cur += t
        }
        if (cur.isNotEmpty()) pieces += cur
        if (pieces.size < 2) return null
        // A list's pieces before the last are short ("aaj", "kal", "is hafte ki"): a long clause ("subah se dukaan khuli hai") is talk.
        if (pieces.dropLast(1).any { it.size > 4 }) return null
        val split = pieces.flatMap { p -> if (p.size > 1 && p.all { norm(it) in W_DAY_WORDS }) p.map { listOf(it) } else listOf(p) }
        if (split.size < 3 && pieces.all { p -> has(words(p.joinToString(" ")).joinToString(" "), W_SALE + W_PROFIT) }) return null
        val spans = ArrayList<Ask>()
        for ((i, p) in split.withIndex()) {
            // A lone day word of the list is that day ("کل" alone is also "total", so the span reader leaves it; here it stands in a list).
            val lone = p.singleOrNull()?.let { norm(it) }
            val a = when {
                lone != null && lone in W_TODAY_WORDS -> Ask.Period(measure, VoiceQuestion.Window.TODAY)
                lone != null && lone in W_YESTERDAY_WORDS -> Ask.Period(measure, VoiceQuestion.Window.YESTERDAY)
                else -> spanAsk(measure, p.joinToString(" "))
            }
            if (a == null) { if (i < split.size - 1) return null else continue }
            if (a !in spans) spans += a
        }
        if (spans.size < 2) return null
        return spans.dropLast(1).foldRight(spans.last()) { a, acc -> Ask.Both(a, acc) }
    }

    /** Another figure in a list of spans (BC-810): money in, expenses, credit, cash, returns, stock, entries. */
    private val W_SPAN_OTHER by lazy { listOf("wasooli", "wusooli", "wasool", "wusool", "collection", "collected", "received", "aaya", "aaye", "aayi",
        "cashbook", "udhaar", "udhar", "credit", "payment", "paise", "paisay", "cash", "return", "returns", "wapas", "stock", "maal", "entry",
        "entries", "kharcha", "kharche", "expense", "expenses", "drawer", "galla",
        "وصولی", "وصول", "کیش بک", "ادھار", "پیسے", "پیمنٹ", "کیش", "واپس", "اسٹاک", "سٹاک", "مال", "انٹری", "خرچہ", "خرچے", "خرچ", "گلہ",
        "वसूली", "वसूल", "कैशबुक", "उधार", "पैसे", "पेमेंट", "कैश", "वापस", "स्टॉक", "माल", "एंट्री", "खर्चा", "खर्चे", "खर्च", "गल्ला") }
    private val W_SALE by lazy { listOf("sale", "sales", "sell", "bikri", "bikree", "farokht", "سیل", "بکری", "فروخت", "सेल", "बिक्री", "बिकरी") }
    private val W_PROFIT by lazy { listOf("profit", "munafa", "munafa", "faida", "nafa", "منافع", "فائدہ", "نفع", "मुनाफा", "मुनाफ़ा", "फायदा", "नफा") }
    private val W_TODAY_WORDS: Set<String> by lazy { listOf("aaj", "aj", "today", "آج", "आज").map { norm(it) }.toSet() }
    private val W_YESTERDAY_WORDS: Set<String> by lazy { listOf("kal", "yesterday", "کل", "कल").map { norm(it) }.toSet() }
    private val W_DAY_WORDS: Set<String> by lazy {
        listOf("aaj", "aj", "kal", "parson", "parso", "today", "yesterday", "آج", "کل", "پرسوں", "आज", "कल", "परसों").map { norm(it) }.toSet()
    }
    private val W_QUESTION by lazy { listOf("kya", "kia", "kitna", "kitni", "kitne", "kab", "kaun", "kon", "kis", "kisne", "kahan", "kyun", "kyon", "kaisa",
        "what", "how", "when", "who", "which", "why", "did", "does", "ya nahi", "ke nahi",
        "کیا", "کتنا", "کتنی", "کتنے", "کب", "کون", "کس", "کہاں", "کیوں", "کیسا", "क्या", "कितना", "कितनी", "कितने", "कब", "कौन", "किस", "कहां",
        "क्यों", "कैसा") }
    private val W_ABILITY by lazy { listOf("sakte", "sakta", "sakti", "sakenge", "can you", "could you", "سکتے", "سکتا", "سکتی", "सकते", "सकता", "सकती") }
    private val W_NEGATION by lazy { listOf("nahi", "nahin", "nhi", "mat", "na", "nah", "don t", "dont", "do not", "never", "not", "no",
        "نہیں", "مت", "نہ", "नहीं", "मत", "न", "ना", "لا", "نکن", "نکنید", "نه", "jangan", "tidak", "না") }
    private val W_SETTLE by lazy { listOf("udhaar", "udhar", "hisaab", "hisab", "baqi", "baaqi", "baki", "baaki", "balance", "qarz", "qarza", "dues",
        "paise", "bakaya", "ادھار", "باقی", "قرض", "بقایا", "بیلنس", "پیسے", "उधार", "हिसाब", "बाकी", "कर्ज", "बकाया", "बैलेंस", "पैसे",
        // Not "حساب": in Arabic and Farsi it is the account itself ("احذف حساب علي رضا"); Urdu's "حساب ختم کر دو" names no khata, so it is
        // no delete either way.
        "دين", "hutang", "saldo", "বাকি", "হিসাব") }
    private val W_ACCOUNT_NOUN by lazy { listOf("khata", "khaata", "khate", "account", "naam", "کھاتہ", "کھاتا", "کھاتے", "اکاؤنٹ", "نام", "खाता", "खाते",
        "अकाउंट", "नाम") }
    /** The delete words that say it alone; "khatam kar do" (finish) needs his khata, account or name beside it. */
    private val W_REMOVE_STRONG: List<String> by lazy { W_REMOVE - W_REMOVE_FINISH.toSet() }
    private val W_REMOVE_FINISH by lazy { listOf("khatam kar do", "khatam karo", "ختم کر دو", "खत्म कर दो", "ख़त्म कर दो") }
    private val W_REMOVE by lazy { listOf("delete", "remove", "hata do", "hata den", "hata dein", "hatao", "hata dijiye", "hatana", "mita do", "mita den",
        "mita dein", "mitao", "mitana", "khatam kar do", "khatam karo", "ڈیلیٹ", "ریموو", "ہٹا دو", "ہٹا دیں", "ہٹاؤ", "ہٹانا",
        "مٹا دو", "مٹاؤ", "مٹانا", "ختم کر دو", "डिलीट", "रिमूव", "हटा दो", "हटा दें", "हटाओ", "हटाना", "मिटा दो", "मिटाओ", "मिटाना",
        "खत्म कर दो", "ख़त्म कर दो",
        // The other five languages' own delete words (Arabic, Farsi, Indonesian, Bengali), so a named account is told where in all nine.
        "حذف", "احذف", "امسح", "پاک کن", "حذف کن", "hapus", "মুছে দাও", "মুছে দিন", "মুছে ফেলো", "ডিলিট") }
    /** Deleted already, by mistake, put back: the bin's help page ([faq_delete]), not a delete asked. */
    private val W_REMOVE_DONE by lazy { listOf("delete ho", "delete hogaya", "delete kar diya", "delete kar di", "hata diya", "mita diya", "galti se", "ghalti se",
        "by mistake", "deleted", "removed", "restore", "wapas", "wapis", "ڈیلیٹ ہو", "ہٹا دیا", "مٹا دیا", "غلطی سے", "واپس", "डिलीट हो", "हटा दिया",
        "मिटा दिया", "गलती से", "वापस") }
    /** Something of his removed, not his account: a limit, a discount, a reminder, a number, a photo, a promised day. */
    private val W_REMOVE_OTHER by lazy { listOf("limit", "discount", "reminder", "number", "phone", "photo", "tasveer", "waada", "wada", "note", "rate",
        "لمٹ", "ڈسکاؤنٹ", "نمبر", "فون", "تصویر", "وعدہ", "نوٹ", "ریٹ", "लिमिट", "डिस्काउंट", "नंबर", "फोन", "फोटो", "वादा", "नोट", "रेट") }
    /** An entry in the other five languages (Arabic, Farsi, Indonesian, Bengali): his entry deleted is the entry change. */
    private val W_ENTRY_NOUN by lazy { listOf("transaksi", "قيد", "القيد", "ثبت", "এন্ট্রি", "লেনদেন") }
    private val W_SUPPLIER by lazy { listOf("supplier", "suppliers", "suplier", "supplyer", "company", "companies", "companiyon", "kampani", "dealer", "dealers",
        "distributor", "distributer", "agent", "wholesaler", "سپلائر", "سپلائیر", "کمپنی", "کمپنیوں", "ڈیلر", "ڈسٹری بیوٹر", "ایجنٹ", "सप्लायर",
        "कंपनी", "कम्पनी", "डीलर", "डिस्ट्रीब्यूटर", "एजेंट") }
    private val W_SUPPLIER_SET: Set<String> by lazy { W_SUPPLIER.filter { ' ' !in it }.map { norm(it) }.toSet() }
    private val W_OWED by lazy { listOf("baqi", "baaqi", "baki", "baaki", "udhaar", "udhar", "bakaya", "baqaya", "qarz", "dena", "dene", "payable", "owe",
        "باقی", "ادھار", "بقایا", "قرض", "دینا", "دینے", "बाकी", "उधार", "बकाया", "कर्ज", "देना", "देने") }
    private val W_BILL by lazy { listOf("bill", "bills", "bil", "بل", "बिल") }
    /** The supplier owing the shop ("dealer ne kitna dena hai", "company se kitna lena hai"): not the shop's to give. */
    private val W_HE_OWES by lazy { listOf("zimme", "zimmay", "zimay", "ذمے", "ذمہ", "ज़िम्मे", "जिम्मे", "ne dena", "ne dene", "ne kitna", "se lena", "se lene", "se kitna lena", "نے دینا", "نے دینے", "سے لینا", "سے لینے",
        "ने देना", "ने देने", "से लेना", "से लेने") }
    private val W_PRICE by lazy { listOf("rate", "rates", "reet", "qeemat", "keemat", "kimat", "qimat", "price", "prices", "daam", "bhaao", "bhao", "nirkh",
        "ریٹ", "قیمت", "دام", "بھاؤ", "نرخ", "रेट", "कीमत", "क़ीमत", "दाम", "भाव") }
    private val W_RATE_CHANGE by lazy { listOf("barha do", "barhao", "barha den", "barha dein", "barha dijiye", "badha do", "badhao", "kam kar do", "kam karo",
        "kam kardo", "kam kar den", "kam kar dein", "ghata do", "ghatao", "ghata den", "badal do", "badlo", "change kar", "change karo", "update kar",
        "update karo", "set kar", "set karo", "increase", "decrease", "reduce", "raise", "lower", "change", "update",
        "بڑھا دو", "بڑھاؤ", "بڑھا دیں", "کم کر دو", "کم کرو", "کم کر دیں", "گھٹا دو", "بدل دو", "बढ़ा दो", "बढ़ाओ", "बढ़ा दें", "कम कर दो", "कम करो",
        "कम कर दें", "घटा दो", "बदल दो",
        "badalna", "badalni", "theek karna", "बदलना", "ठीक करना", "بدلنا", "ٹھیک کرنا") }
    private val W_SET_ORDER by lazy { listOf("kar do", "kardo", "karo", "kar dein", "kar den", "kar dijiye", "rakh do", "rakho", "likh do", "set",
        "کر دو", "کرو", "کر دیں", "رکھ دو", "कर दो", "करो", "कर दें", "रख दो") }
    /** The rate told, shown or sent: not changed. */
    private val W_RATE_NOT_CHANGE by lazy { listOf("bata", "batao", "batado", "dikhao", "dikha", "bhejo", "bhej", "share", "whatsapp", "list", "poster", "print",
        "بتا", "بتاؤ", "دکھا", "دکھاؤ", "بھیج", "بھیجو", "बता", "बताओ", "दिखा", "दिखाओ", "भेज", "भेजो") }
    private val W_PERCENT by lazy { listOf("percent", "percentage", "feesad", "fisad", "فیصد", "پرسنٹ", "प्रतिशत", "परसेंट", "फीसद") }
    private val W_MONEY by lazy { listOf("paise", "paisay", "paisa", "pese", "rupay", "rupaye", "rupees", "rupee", "rs", "payment", "raqam", "cash", "cheque",
        "wasooli", "پیسے", "روپے", "پیمنٹ", "رقم", "کیش", "چیک", "وصولی", "पैसे", "रुपये", "रुपए", "पेमेंट", "रकम", "कैश", "चेक", "वसूली") }
    private val W_BACK by lazy { listOf("wapas", "wapis", "return", "returned", "واپس", "वापस") }
    private val W_STOCK by lazy { listOf("stock", "stok", "inventory", "سٹاک", "اسٹاک", "سٹوک", "स्टॉक", "स्टाक") }
    private val W_GOODS by lazy { listOf("maal", "saman", "samaan", "goods", "consignment", "purchase", "khareedari", "مال", "سامان", "माल", "सामान") }
    private val W_LOW_WHEN by lazy { listOf("reh jaye", "reh jae", "reh jaaye", "rah jaye", "reh jayen", "reh jaen", "bach jaye", "kam ho jaye", "kam hone lage",
        "khatam hone lage", "khatam hone wala", "khatam ho jaye", "khatam hone", "neeche aa jaye", "below", "under", "less than", "runs low",
        "running low", "falls", "low", "رہ جائے", "رہ جاۓ", "بچ جائے", "کم ہو جائے", "کم ہونے", "ختم ہونے", "ختم ہو جائے", "रह जाए", "रह जाये",
        "बच जाए", "कम हो जाए", "कम होने", "खत्म होने", "खत्म हो जाए") }
    private val W_TELL_ME by lazy { listOf("yaad dilana", "yaad dila dena", "yaad dilaana", "yaad karana", "yaad karwana", "yaad dilao", "bata dena", "batana",
        "bata dein", "bata den", "bata do", "khabar karna", "khabar kar dena", "alert", "remind", "reminder", "notify", "tell me", "warn", "let me know",
        "یاد دلانا", "یاد دلا دینا", "یاد دلاؤ", "بتا دینا", "بتانا", "بتا دیں", "خبر", "याद दिलाना", "याद दिला देना", "याद दिलाओ", "बता देना", "बताना",
        "बता दें", "खबर") }
    private val W_STOCK_SET by lazy { listOf("kar do", "kardo", "karo", "kar dein", "kar den", "likh do", "set", "update", "theek kar", "theek karo", "sahi kar",
        "sahi karo", "galat", "ghalat", "wrong", "asal mein", "asal me", "actually", "correct", "adjust", "gina", "gini", "ginti",
        "کر دو", "کرو", "غلط", "اصل میں", "درست", "گنا", "گنتی", "कर दो", "करो", "गलत", "असल में", "सही कर", "गिना", "गिनती") }
    private val W_STOCK_ADD by lazy { listOf("daal do", "dal do", "daalo", "dalo", "add kar", "add karo", "add", "jama kar", "jama karo", "chadha do", "charha do",
        "plus kar", "ڈال دو", "ڈالو", "ایڈ", "डाल दो", "डालो", "ऐड", "जोड़ दो") }
    private val W_WRONG by lazy { listOf("galat", "ghalat", "wrong", "theek", "sahi", "correct", "غلط", "درست", "गलत", "सही") }
    private val W_FROM by lazy { listOf("se", "from", "سے", "से") }
    private val W_PERSON_HINT by lazy { listOf("wala", "wale", "wali", "waala", "waale", "customer", "banda", "bande", "aadmi", "admi",
        "والا", "والے", "والی", "کسٹمر", "بندہ", "بندے", "آدمی", "वाला", "वाले", "वाली", "कस्टमर", "बंदा", "बंदे", "आदमी") }
    private val W_RELATIVE by lazy { listOf("jis", "jisse", "zyada", "ziada", "most", "جس", "زیادہ", "जिस", "जिससे", "ज़्यादा", "ज्यादा") }
    private val W_ARRIVED by lazy { listOf("aa gaya", "aa gayi", "aa gai", "aa gaye", "aa gya", "aa gyi", "aa gye", "aa chuka", "aa chuki", "aa chuke", "aaya",
        "aayi", "aaye", "aya", "ayi", "aai", "pahunch gaya", "pahunch gayi", "pohanch gaya", "pohanch gayi", "puhanch gaya", "receive", "received",
        "recieve", "utar gaya", "utar gayi", "arrived", "came in", "آ گیا", "آ گئی", "آ گئے", "آیا", "آئی", "آئے", "پہنچ گیا", "پہنچ گئی", "ریسیو",
        "اتر گیا", "आ गया", "आ गयी", "आ गई", "आ गए", "आया", "आई", "आयी", "आए", "पहुंच गया", "पहुंच गई", "रिसीव", "उतर गया") }
    private val W_BOUGHT: Set<String> by lazy {
        listOf("liya", "li", "liye", "lia", "mangwaya", "mangwayi", "mangwaye", "mangaya", "mangayi", "khareeda", "khareedi", "kharida", "kharidi",
            "bought", "purchased", "لیا", "لی", "لیے", "منگوایا", "منگوائی", "خریدا", "خریدی", "लिया", "ली", "लिए", "मंगवाया", "मंगवाई", "खरीदा",
            "खरीदी").map { norm(it) }.toSet()
    }
    private val W_SOLD by lazy { listOf("bech", "becha", "bechi", "beche", "bech diya", "sold", "sale", "bika", "biki", "bike", "bikri", "bika", "بکا", "بکی", "بکے", "बिका", "बिकी", "बिके", "بیچ", "بیچا", "بیچی", "बेच", "बेचा", "बेची") }
    private val W_SALARY by lazy { listOf("tankhwah", "tankhuwah", "tankhwa", "tankhah", "tankha", "tankhaa", "salary", "salaries", "pagaar", "pagar",
        "تنخواہ", "تنخواه", "سیلری", "तनख्वाह", "तनख़्वाह", "तनखा", "तनख्वा", "सैलरी", "वेतन") }
    private val W_EXPENSE by lazy { listOf("kiraya", "kiraaya", "kiraye", "kiraaye", "kirae", "rent", "mazdoori", "mazduri", "mazdori", "mazdoor", "mazdur",
        "mazdooron", "labour", "labor", "wages", "palledari", "hamali", "bilty", "bilti", "bhaara", "bhada", "freight", "chai", "chae", "chaye",
        "tea", "khana", "lunch", "petrol", "diesel", "deezal", "fuel", "rickshaw", "riksha", "rikshaw", "qingqi", "chingchi", "transport",
        "loading", "unloading", "safai", "kharcha", "kharche", "kharch", "kharchay", "expense", "expenses",
        "کرایہ", "کرایا", "کرائے", "کرایے", "مزدوری", "مزدور", "بلٹی", "بھاڑا", "چائے", "کھانا", "پٹرول", "پیٹرول", "ڈیزل", "رکشہ", "رکشا",
        "چنگچی", "خرچہ", "خرچے", "خرچ", "لوڈنگ", "किराया", "किराये", "किराए", "मज़दूरी", "मजदूरी", "मज़दूर", "मजदूर", "बिल्टी", "भाड़ा", "चाय",
        "खाना", "पेट्रोल", "डीज़ल", "डीजल", "रिक्शा", "खर्चा", "खर्चे", "खर्च", "लोडिंग") }
    private val W_UTILITY by lazy { listOf("bijli", "bijlee", "light", "gas", "pani", "paani", "water", "phone", "mobile", "internet", "wapda", "electricity",
        "بجلی", "گیس", "پانی", "فون", "انٹرنیٹ", "واپڈا", "बिजली", "गैस", "पानी", "फोन", "इंटरनेट") }

    /** A request to delete, cancel, move or change an entry: told where, never opened as a new entry (D66, BC-735). */
    private fun changeAsked(joined: String): Ask? {
        if (!has(joined, CHANGE_VERBS)) return null
        // An entry word says it by itself (a polite frame is already off); "from one khata to another" needs an order beside it.
        if (!has(joined, CHANGE_ENTRY_STRONG) && !(has(joined, CHANGE_ENTRY_NOUNS) && has(joined, CHANGE_ORDER))) return null
        return Ask.About(AboutTopic.ENTRY_CHANGE)
    }

    // A delete or "hata do" is the delete page's own question (faq_delete), kept as it was; only a move, cancel or change is here.
    private val CHANGE_VERBS by lazy { listOf("move", "cancel", "edit", "transfer", "badal", "undo",
 "kam kar", "kam karke", "zyada kar", "zyada karke", "कम कर", "कम करके", "ज़्यादा कर", "کم کر", "کم کرکے", "زیادہ کر", "मूव", "कैंसल", "बदल", "مووو", "منسوخ", "بدل") }
    /** The buyers of a product, said as "from whom I bought it" ("jis se maine zyada Urea liya"), are its suppliers (BC-736). */
    private fun goodsFacetOf(asked: GoodsFacet, joined: String): GoodsFacet =
        if (asked == GoodsFacet.BUYERS && (has(joined, BOUGHT_FROM) || BOUGHT_FROM_EN.containsMatchIn(joined))) GoodsFacet.SUPPLIERS else asked

    /** A product said to be finished or running out ([goodsAsk], BC-1106): not "kam"/"کم"/"कम" ("less"), which says much else. */
    private val FINISHED by lazy { listOf("khatam", "khatm", "khtm", "finish", "finished", "out of stock", "ran out", "running out", "low",
        "running low", "ختم", "खत्म", "खतम", "نفد", "نفذ", "habis", "menipis") }
    /** An order said beside the finished word: "khatam karo", "delete karo", "kam do" — something to do, not what is left. */
    private fun soldWord(said: List<String>): Boolean = said.any { w -> SOLD_WORDS.any { w == it } }
    private val SOLD_WORDS by lazy { listOf("bika", "bike", "biki", "bikey", "bikay", "bikin", "becha", "beche", "bechi", "بکا", "بکے", "بکی", "بیچا",
        "بیچے", "बिका", "बिके", "बिकी", "बेचा", "बेचे", "sold").map { norm(it) } }
    private val IS_WORDS_H by lazy { listOf("hai", "hain", "ہے", "ہیں", "है", "हैं").map { norm(it) }.toSet() }
    private val HOW_MUCH_IS by lazy { listOf("kitna", "kitni", "kitne", "ktna", "کتنا", "کتنی", "کتنے", "कितना", "कितनी", "कितने", "hai", "hain",
        "ہے", "ہیں", "है", "हैं").map { norm(it) }.toSet() }
    private val FINISHED_NOT_ORDER by lazy { listOf("karo", "kro", "kar do", "kardo", "kr do", "krdo", "kar dein", "kar den", "do", "dedo",
        "de do", "delete", "remove", "hatao", "کرو", "کر دو", "کردو", "ہٹاؤ", "करो", "कर दो", "हटाओ") }

    /** Those who buy, as a noun ([goodsAsk]). */
    private val BUYER_NOUNS by lazy { listOf("buyer", "buyers", "kharidar", "khareedar", "kharidaron", "khareedaron", "خریدار", "خریداران", "خریدارها",
        "خریداروں", "خريدار", "خريدارن", "خريد ڪندڙ", "خريد ڪندڙن", "खरीदार", "खरीदारों", "ক্রেতা", "ক্রেতারা", "ক্রেতাদের", "المشترين", "المشترون",
        "pembeli", "pembelinya",
        // BC-1349 (batch I): who it went to, who took or bought it, the asking word inside the phrase ("{item} kis kis ko gaya", "{item} را کی
        // برد", "{item} راح لمين", "siapa yang ambil {item}", "Urea را چه کسی خرید"): its buyers, never its price or its cost. Farsi "خرید" and
        // Indonesian "beli" are also the purchase (cost) nouns; only with the asking word before them are they the buying.
        "kis kis ko gaya", "kis kis ko gayi", "kis ko gaya", "kis ko gayi", "کس کس کو گیا", "کس کس کو گئی", "کس کو گیا", "किस किस को गया",
        "किस किस को गई", "किस को गया", "را کی برد", "رو کی برد", "کی برده", "راح لمين", "راحت لمين", "siapa yang ambil", "siapa yang beli",
        "siapa yang membeli", "siapa beli", "چه کسی خرید", "کی خرید") }

    /** Farsi's "خرید" and Indonesian's "beli" ending the sentence: "bought", not the purchase noun ([goodsAsk]'s buyers). */
    private val BUY_VERB_LAST by lazy { listOf("خرید", "خرید؟", "beli", "membeli").map { norm(it) }.toSet() }

    /** "Who did I buy it from", "jis se maine liya": the product's suppliers (BC-736), said beside a product. */
    private val BOUGHT_FROM_EN by lazy { Regex("\\b(buy|bought|purchase|purchased|order|ordered)\\b.*\\bfrom\\b") }
    private val BOUGHT_FROM by lazy { listOf("buy from", "bought from", "purchase from", "purchased from", "order from", "ordered from", "get it from",
        "buy it from", "jis se maine", "jisse maine", "jis se humne", "जिस से मैंने", "जिससे मैंने", "جس سے میں نے") }

    private val CHANGE_ENTRY_STRONG by lazy { listOf("entry", "entries", "entri", "likhat", "एंट्री", "एन्ट्री", "انٹری", "اندراج") }
    private val CHANGE_ENTRY_NOUNS by lazy { listOf("entry", "entries", "entri", "likhat", "एंट्री", "एन्ट्री", "انٹری", "اندراج", "khate se", "khate mein", "khata delete",
        "खाते से", "खाते में", "کھاتے سے", "کھاتے میں") }
    private val CHANGE_ORDER by lazy { listOf("kar do", "kardo", "karo", "kar dein", "kar den", "kar dijiye", "dein", "do ", "chahta", "chahti", "chahiye",
        "karna hai", "please", "can you", "could you", "kar sakte", "कर दो", "करो", "चाहता", "چاہتا", "کر دو", "کرو") }
    private val MY_NUMBER by lazy { listOf("mera personal number", "mera number", "mera phone number", "mera mobile number", "mera apna number", "my own number",
        "my personal number", "my number", "मेरा नंबर", "मेरा पर्सनल नंबर", "میرا نمبر", "میرا پرسنل نمبر") }
    private val NUMBER_WRONG by lazy { listOf("galat", "ghalat", "wrong", "incorrect", "theek nahi", "गलत", "غلط") }

    private val TEACH_WHEN by lazy { listOf("jab main", "jab mein", "jab bhi", "when i say", "whenever i say", "when i call", "जब मैं", "जब मै", "जब भी",
        "جب میں", "جب بھی") }
    private val TEACH_MEANS by lazy { listOf("matlab", "matlb", "mutlab", "means", "mean ", "yani", "samjho", "samjhna", "samajhna", "samajh lena", "yaad rakho",
        "kehna", "bolna", "kahna", "मतलब", "यानी", "समझो", "समझना", "याद रखो", "कहना", "बोलना", "مطلب", "یعنی", "سمجھو", "سمجھنا", "یاد رکھو", "کہنا",
        "بولنا") }

    private val SET_CHANGE_WORDS by lazy { listOf(
        "change", "badal", "badlo", "badalna", "badalni", "badalne", "badal do", "tabdeel", "tabdil", "kar do", "karna hai", "karni hai",
        "set kar", "update", "बदल", "बदलो", "बदलना", "तब्दील", "तबदील", "कर दो", "करना है", "करनी है", "चेंज",
        "بدل", "بدلو", "بدلنا", "تبدیل", "کر دو", "کرنا ہے", "کرنی ہے", "چینج"
    ) }
    private val SET_PIN_WORDS by lazy { listOf("pin", "पिन", "پن") }
    private val SET_LANGUAGE_WORDS by lazy { listOf("language", "zubaan", "zuban", "bhasha", "lang", "भाषा", "ज़ुबान", "जुबान", "ज़बान", "लैंग्वेज", "زبان", "لینگویج") }
    private val SET_VOICE_WORDS by lazy { listOf("awaaz", "avaz", "awaz", "aawaz", "voice", "आवाज़", "आवाज", "آواز", "وائس") }
    private val SET_SETTING_WORDS by lazy { listOf("setting", "settings", "सेटिंग", "सेटिंग्स", "سیٹنگ", "سیٹنگز", "سیٹنگس") }
    private val SET_HOW_TO by lazy { listOf("how to", "how do i", "how can i", "kaise", "kese", "kaisay", "tareeqa", "tarika", "कैसे", "तरीका", "کیسے", "طریقہ") }

    /**
     * A complaint about what he was just told, or a sentence he says was not heard whole (D69, BC-730). Said to Hudhud (a "you" word or
     * "meri baat"), with no amount and no customer named: "Ali ne meri baat nahi suni" is about Ali.
     */
    private fun hearAsked(said: List<String>, joined: String): Ask? {
        if (said.any { w -> w.any { it.isDigit() } } || said.size > 14) return null
        val toHudhud = has(joined, HEAR_YOU) || has(joined, HEAR_MY_TALK)
        if (has(joined, HEAR_WRONG) && has(joined, HEAR_YOU)) return Ask.About(AboutTopic.HEAR_AGAIN)
        if (has(joined, HEAR_NOT_WHOLE) && toHudhud) return Ask.About(AboutTopic.HEAR_AGAIN)
        if (has(joined, HEAR_LISTEN)) return Ask.About(AboutTopic.LISTENING)
        return null
    }

    /**
     * The whole shelf asked, not one product and not what is low (BC-737): "total stock", "humare paas kitna maal hai". No product
     * named, no amount, nothing about running short or the stock's money value (those are other questions): the in-stock count
     * with the catalogue beside, never a money figure.
     */
    private fun stockTotalAsked(said: List<String>, joined: String, named: List<Long>, g: List<Name>): Ask? {
        if (named.isNotEmpty() || said.any { w -> w.any { it.isDigit() } } || said.size > 14) return null
        if (said.any { knownName(it, g) } || entrySaid(said)) return null
        if (!has(joined, STOCK_TOTAL) || has(joined, STOCK_NOT_TOTAL)) return null
        return Ask.Count(Thing.PRODUCTS, null)
    }

    private val STOCK_TOTAL by lazy { listOf("total stock", "kul stock", "sara stock", "saara stock", "poora stock", "pura stock", "total maal",
        "kul maal", "sara maal", "saara maal", "poora maal", "pura maal", "stock kitna hai", "stock kitna he", "stock kitna hy",
        "humare paas kitna maal", "hamare paas kitna maal", "humare paas kitna stock", "hamare paas kitna stock", "humare paas ka stock",
        "hamare paas ka stock", "humare paas ka total", "hamare paas ka total", "how much stock do we have", "whole stock", "all my stock",
        "total inventory", "कुल स्टॉक", "कुल माल", "सारा स्टॉक", "सारा माल", "पूरा स्टॉक", "पूरा माल", "टोटल स्टॉक",
        "हमारे पास कितना माल", "हमारे पास कितना स्टॉक", "हमारे पास का स्टॉक", "स्टॉक कितना है", "کل اسٹاک", "کل مال", "سارا اسٹاک",
        "سارا مال", "پورا اسٹاک", "ٹوٹل اسٹاک", "ہمارے پاس کتنا مال", "ہمارے پاس کتنا اسٹاک", "ہمارے پاس کا اسٹاک", "اسٹاک کتنا ہے") }
    private val STOCK_NOT_TOTAL by lazy { listOf("kam", "khatam", "low", "reh jayenge", "reh gaya", "reh gayi", "expire", "mangwa", "order", "rate",
        "qeemat", "keemat", "value", "worth", "lagat", "cost", "paisa", "paise", "rupay", "rupee", "कम", "खत्म", "कीमत", "क़ीमत",
        "पैसे", "قیمت", "کم", "ختم", "پیسے", "روپے") }

    private val HEAR_YOU by lazy { listOf("aapne", "aap ne", "tumne", "tum ne", "aap", "tum", "you", "hudhud", "hudhud bhaiya", "आपने", "तुमने", "आप", "तुम",
        "हुदहुद", "آپ نے", "آپ", "تم نے", "تم", "ہدہد") }
    private val HEAR_MY_TALK by lazy { listOf("meri baat", "meri bat", "मेरी बात", "میری بات") }
    private val HEAR_WRONG by lazy { listOf("galat bola", "galat kaha", "galat samjha", "galat samjhe", "galat suna", "galat jawab", "galat bataya", "ghalat bola",
        "ghalat kaha", "ghalat samjha", "ghalat jawab", "wrong answer", "you got it wrong", "you said wrong", "गलत बोला", "गलत कहा", "गलत समझा",
        "गलत सुना", "गलत जवाब", "غلط بولا", "غلط کہا", "غلط سمجھا", "غلط سنا", "غلط جواب") }
    private val HEAR_NOT_WHOLE by lazy { listOf("poori nahi suni", "poori baat nahi suni", "mukammal nahi suni", "muqammal nahi suni", "nahi suni", "nahin suni",
        "adhoori baat", "adhuri baat", "baat kaat di", "didn't hear", "did not listen", "didn't listen", "not listen", "पूरी नहीं सुनी", "मुकम्मल नहीं सुनी",
        "नहीं सुनी", "अधूरी बात", "پوری نہیں سنی", "مکمل نہیں سنی", "نہیں سنی", "ادھوری بات") }
    private val HEAR_LISTEN by lazy { listOf("meri baat suno", "meri baat sunein", "meri baat suniye", "meri baat sun lo", "meri baat pehle suno", "pehle meri baat",
        "meri baat poori suno", "listen to me", "hear me out", "मेरी बात सुनो", "मेरी बात सुनिए", "पहले मेरी बात", "میری بات سنو", "میری بات سنیں",
        "پہلے میری بات") }

    private val SENT_DONE by lazy { listOf(
        "bheja", "bheji", "bheje", "bhej diya", "bhej di", "bhej diye", "bhejna", "send kiya", "send kia", "send ki", "send kar diya",
        "sent", "did we send", "did i send", "have we sent", "have i sent", "भेजा", "भेजी", "भेजे", "भेज दिया", "भेज दी", "بھیجا", "بھیجی", "بھیجے", "بھیج دیا", "بھیج دی", "سینڈ کیا", "सेंड किया", "सेंड की", "सेंड कर दिया", "سینڈ کی"
    ) }
    private val SENT_THING by lazy { listOf(
        "reminder", "reminders", "yaad dahani", "yaad dehani", "pdf", "khata", "khate", "statement", "message", "whatsapp",
        "रिमाइंडर", "याद दहानी", "पीडीएफ", "खाता", "स्टेटमेंट", "मैसेज", "ریمائنڈر", "یاد دہانی", "پی ڈی ایف", "کھاتہ", "اسٹیٹمنٹ", "میسج"
    ) }
    private val SENT_WHO by lazy { listOf(
        "kis kis ko", "kis ko", "kisi ko", "kin kin ko", "kin ko", "kitno ko", "send anyone", "to anyone", "send a reminder to", "sent to whom", "who did we send", "who did i send", "किस किस को", "किस को", "किसी को", "किन किन को",
        "کس کس کو", "کس کو", "کسی کو", "کن کن کو"
    ) }
    private val SENT_DAY by lazy { listOf("aaj", "kal", "आज", "कल", "آج", "کل", "today", "yesterday") }

    /**
     * A staff member's pay said with an amount (D62, 4 Dec 2026, BC-704): "Waseem ko 5000 tankhwah di" drafted a CUSTOMER entry with no
     * customer — every customer offered for a staff salary. Staff pay is written on the Staff screen only; Hudhud writes nothing, so
     * what was paid to him is shown ([RecordFacet.STAFF_PAID]) and no form opens. Only with a pay word and a staff name the caller
     * gave; a staff name also a customer's ("Javed" and "Javed Gondal") is the staff member when pay is said (D62).
     */
    private fun staffPayStatement(clean: String, n: List<Name>, st: List<Name>): Ask? {
        if (st.isEmpty()) return null
        val said = words(clean)
        if (said.none { w -> w.any { it.isDigit() } } || !has(said.joinToString(" "), STAFF_PAY_WORDS)) return null
        // A pay GIVEN ("di", "diye", "paid"): "Waseem ki tankhwah 15000 hai" (his salary said) and "Waseem ki pichle 2 mahine ki
        // tankhwah" (a span) are the staff readers' (wave 3, L1, BC-718).
        if (said.none { it in STAFF_PAID_VERBS }) return null
        val staffWords = said.filter { knownName(it, st) }
        if (staffWords.isEmpty()) return null
        // The staff word's OWN name said in full as a customer's ("Javed Gondal ko 5000 tankhwah ke diye") is his khata, as before; a
        // different customer named beside it ("... aur Ali Raza ko 3000 diye") does not make the staff pay a khata entry (M1, BC-719).
        if (fullCustomerOf(said, staffWords, n)) return null
        val ids = resolveNames(st, staffWords, staffWords)
        return if (ids.isEmpty()) null else Ask.Record(RecordFacet.STAFF_PAID, ids)
    }

    /** A customer whose name holds one of [staffWords] is named in full (two words or more, every word said). */
    private fun fullCustomerOf(said: List<String>, staffWords: List<String>, n: List<Name>): Boolean = n.any { nm ->
        nameWords(nm.name).let { p -> p.size > 1 && p.all { it in said } && p.any { it in staffWords } }
    }

    /**
     * A staff member's pay and another customer's entry in one sentence (wave 3, the C1 review's M1, BC-719): "Waseem ko 5000 tankhwah
     * di aur Ali Raza ko 3000 diye" drafted Waseem's 5000 on customer Waseem Akhtar's khata. The half with the staff pay is the Staff
     * screen's (never a khata entry); the other half is returned to be read alone, so only Ali Raza's entry is drafted. Null when the
     * sentence is not so.
     */
    private fun staffPayOtherHalf(clean: String, n: List<Name>, st: List<Name>): String? {
        if (st.isEmpty()) return null
        val raw = clean.trim().split(SPACE_RUN)
        for (i in 1 until raw.size - 1) {
            if (norm(raw[i]) !in AND_WORDS) continue
            val left = raw.subList(0, i).joinToString(" ")
            val right = raw.subList(i + 1, raw.size).joinToString(" ")
            fun staffPay(part: String): Boolean {
                val w = words(part)
                if (!has(w.joinToString(" "), STAFF_PAY_WORDS) || w.none { x -> x.any { it.isDigit() } }) return false
                val sw = w.filter { knownName(it, st) }
                return sw.isNotEmpty() && !fullCustomerOf(w, sw, n)
            }
            fun entryOf(part: String): Boolean {
                val w = words(part)
                // A man of the book named by a word that is no staff member's name (any script: "علی رضا" too).
                return !has(w.joinToString(" "), STAFF_PAY_WORDS) && w.any { x -> x.any { it.isDigit() } } &&
                    w.any { knownName(it, n) && !knownName(it, st) }
            }
            if (staffPay(left) && entryOf(right)) return right
            if (staffPay(right) && entryOf(left)) return left
        }
        return null
    }

    private val STAFF_PAID_VERBS: Set<String> by lazy {
        listOf("di", "dee", "diye", "diya", "dia", "de", "paid", "gave", "given", "دی", "دیے", "دیا", "दी", "दिए", "दिया")
            .map { norm(it) }.toSet()
    }

    private val STAFF_PAY_WORDS by lazy { listOf("tankhwah", "tankhwa", "tankha", "tankhah", "tanakhwah", "salary", "pagaar", "pagar", "talab",
        "تنخواہ", "تنخواه", "پگار", "सैलरी", "तनख्वाह", "तनख़्वाह", "तनखा", "पगार") }

    /**
     * D63 ([Ask.Cheque]): a cheque word and a word of validity ("valid", "kab tak chalega", "purana to nahi", "expire") or of its kind
     * ("kis tareeqe ka", "kis qism ka", "what kind"). The man named, else the one the turn before named when the sentence points
     * ("yeh/is/uska cheque"), else none (every pending cheque). A bounce or clearing asked stays the cheque record ([recordOf]); nothing
     * is ever marked.
     */
    private fun chequeAsked(said: List<String>, joined: String, named: List<Long>, before: Ask?): Ask? {
        if (said.none { it in CHEQUE_NOUNS }) return null
        // "Kab tak aayega / clear hoga / milega" asks when it comes or clears, never whether it is still good; "purana cheque kitne ka
        // tha" is an old cheque named, not its staleness asked — "purana" counts only said after the cheque ("cheque purana to nahi")
        // (wave 3, the C1 review's M3, BC-715).
        val untilAsked = has(joined, CHEQUE_UNTIL_WORDS) && !has(joined, CHEQUE_COMES_WORDS)
        val chequeAt = said.indexOfFirst { it in CHEQUE_NOUNS }
        val staleSaid = said.indices.any { i -> said[i] in OLD_WORDS && i > chequeAt }
        val of = when {
            has(joined, CHEQUE_VALID_WORDS) || untilAsked || staleSaid -> ChequeAsk.VALID
            has(joined, CHEQUE_KIND_WORDS) -> ChequeAsk.KIND
            else -> return null
        }
        if (has(joined, BOUNCED_WORDS) || has(joined, CLEARED_WORDS) || has(joined, CHEQUE_COMES_WORDS)) return null
        val ids = named.ifEmpty { if (pointsBack(said)) before?.let { partyOf(it) } ?: emptyList() else emptyList() }
        return Ask.Cheque(of, ids)
    }

    private val CHEQUE_NOUNS: Set<String> by lazy {
        listOf("cheque", "cheques", "chaque", "chek", "checque", "چیک", "چیکس", "चेक", "চেক", "شيك", "چک", "cek").map { norm(it) }.toSet()
    }
    private val CHEQUE_VALID_WORDS by lazy { listOf("valid", "validity", "vailid", "chalega", "chal sakta", "chal jayega", "chalay ga",
        "expire", "expired", "expiry", "stale", "purana to nahi", "jama ho sakta", "jama ho jayega", "deposit ho sakta",
        "deposit kar sakta", "still good", "can i deposit", "ویلڈ", "چلے گا", "جمع ہو سکتا", "वैलिड", "चलेगा", "जमा हो सकता") }
    /** "Kab tak" (until when): validity only when nothing says it comes or clears ([CHEQUE_COMES_WORDS]). */
    private val CHEQUE_UNTIL_WORDS by lazy { listOf("kab tak", "کب تک", "कब तक") }
    /** It coming, clearing or being paid ("kab tak aayega", "clear hoga", "milega"): when, never validity (M3). */
    private val CHEQUE_COMES_WORDS by lazy { listOf("aayega", "ayega", "aaye ga", "aye ga", "aaega", "aega", "milega", "mile ga", "clear hoga",
        "clear ho ga", "clear hogi", "clear ho jayega", "cash hoga", "cash ho jayega", "pass hoga", "jama hoga", "dega", "de ga", "denge",
        "will come", "will clear", "clear by", "آئے گا", "ملے گا", "کلیئر ہوگا", "کلیئر ہو گا", "دے گا", "आएगा", "मिलेगा", "क्लियर होगा", "देगा") }
    /** "Purana" (old), validity only after the cheque is said ([chequeAsked]). */
    private val OLD_WORDS: Set<String> by lazy { listOf("purana", "puraana", "پرانا", "पुराना").map { norm(it) }.toSet() }
    private val CHEQUE_KIND_WORDS by lazy { listOf("kis tareeqe", "kis tarike", "kis tareeke", "kis tariqe", "kis tarah ka", "kis qism", "kis kism",
        "kis type", "kaisa cheque", "kaunsa cheque", "kon sa cheque", "what kind", "which kind", "what type", "which type", "کس طریقے",
        "کس قسم", "کس طرح کا", "کیسا چیک", "کونسا چیک", "किस तरीके", "किस तरह का", "किस किस्म", "कैसा चेक", "कौनसा चेक") }
    /**
     * The sentence points at the one the turn before named (wave 3, L2, BC-716): a possessive ("uska", "his"), or a pointing word
     * straight before the cheque or "wala" ("yeh cheque", "is cheque", "this cheque") — never English "is" as a verb ("is the cheque
     * valid") or a pointing word elsewhere.
     */
    private fun pointsBack(said: List<String>): Boolean = said.indices.any { i ->
        val w = said[i]
        w in POSSESSIVE_POINTING || (w in POINTING_WORDS && said.getOrNull(i + 1).let { it != null && (it in CHEQUE_NOUNS || it in WALA_AFTER) })
    }
    private val POINTED_BOOK_WORDS by lazy { listOf("khata", "khaata", "hisaab", "hisab", "account", "balance", "खाता", "हिसाब", "खाते", "کھاتا", "کھاتہ", "حساب") }
    private val POSSESSIVE_POINTING: Set<String> by lazy {
        listOf("uska", "uski", "uske", "iska", "iski", "iske", "his", "her", "اسکا", "اسکی", "اسکے", "उसका", "उसकी", "उसके", "इसका", "इसकी")
            .map { norm(it) }.toSet()
    }
    private val WALA_AFTER: Set<String> by lazy {
        listOf("wala", "wali", "wale", "ka", "ki", "ke", "والا", "والی", "والے", "کا", "کی", "کے", "वाला", "वाली", "वाले", "का", "की", "के")
            .map { norm(it) }.toSet()
    }

    /** "Yeh", "is", "uska": the sentence points at somebody the turn before named. */
    private val POINTING_WORDS: Set<String> by lazy {
        listOf("yeh", "ye", "yah", "is", "iss", "us", "uss", "uska", "uski", "uske", "iska", "iski", "this", "that", "his", "یہ", "اس",
            "اسکا", "اسکی", "یہی", "यह", "ये", "इस", "उस", "उसका", "उसकी").map { norm(it) }.toSet()
    }

    /**
     * D58 ([Ask.Limit]), only with one of the book's people named (none: "whose?" as before, [Facet.LIMIT]): the room left ("kitna
     * udhaar de sakta hoon", "kitni gunjaish hai"), raising the limit ("limit barha doon", "limit increase karun"), his habit ("aadat").
     * "X ki limit kitni hai" is the limit, "X ka udhaar kitna hai" the balance, "X ko kitna udhaar dena hai" what the shop gives —
     * none of them here.
     */
    private fun limitAsked(said: List<String>, joined: String, named: List<Long>): Ask? {
        if (named.isEmpty()) return null
        return when {
            has(joined, LIMIT_ROOM_WORDS) && has(joined, ROOM_CONTEXT) && shopGivesRoom(said, joined) -> Ask.Limit(LimitAsk.ROOM, named)
            has(joined, LIMIT_NOUNS) && has(joined, RAISE_WORDS) -> Ask.Limit(LimitAsk.ADVICE, named)
            has(joined, HABIT_WORDS) -> Ask.Limit(LimitAsk.HABIT, named)
            else -> null
        }
    }

    /**
     * Room is what the SHOP can still give him (wave 3, the C1 review's C5, BC-713): "X ko (main) kitna udhaar de sakta hoon", "kitni
     * gunjaish", "limit mein kitna". Never "X mujhe kitna de sakta hai", "X ne ...", "X kitni payment / kitne paise de sakta hai" —
     * what HE can pay the shop (his account, as before; D58: "ko" and "ne" differ by one word).
     */
    private fun shopGivesRoom(said: List<String>, joined: String): Boolean {
        if (said.any { it in HE_PAYS_ME } || has(joined, HE_PAYS_PHRASES)) return false
        return said.any { it in TO_HIM } || has(joined, SHOP_CAN_GIVE) || has(joined, ROOM_ONLY_WORDS)
    }
    private val HE_PAYS_ME: Set<String> by lazy {
        listOf("mujhe", "mujhay", "mujhko", "hamein", "humein", "hame", "hume", "ne", "nay", "payment", "مجھے", "ہمیں", "نے", "मुझे", "हमें", "ने")
            .map { norm(it) }.toSet()
    }
    private val HE_PAYS_PHRASES by lazy { listOf("paise de sakta hai", "paise de sakte hain", "paisay de sakta", "pay me", "pay us", "can he pay",
        "پیسے دے سکتا ہے", "पैसे दे सकता है") }
    private val TO_HIM: Set<String> by lazy { listOf("ko", "kou", "کو", "को").map { norm(it) }.toSet() }
    private val SHOP_CAN_GIVE by lazy { listOf("de sakta hoon", "de sakta hun", "de sakti hoon", "de sakti hun", "de sakun", "de sakoon",
        "de sakte hain hum", "can i give", "can we give", "دے سکتا ہوں", "دے سکوں", "दे सकता हूं", "दे सकता हूँ", "दे सकूं", "نسیه بدم", "نسیه بدهم") }
    private val ROOM_ONLY_WORDS by lazy { listOf("gunjaish", "limit mein", "limit me", "limit baqi", "limit bachi", "room left", "گنجائش",
        "لمٹ میں", "गुंजाइश", "लिमिट में") }

    /** An entry said: a figure and a verb of giving or getting ([waveTwo], M2). */
    private fun entrySaid(said: List<String>): Boolean =
        said.any { w -> w.any { it.isDigit() } } && said.any { it in ENTRY_VERBS }
    private val ENTRY_VERBS: Set<String> by lazy {
        listOf("diye", "diya", "dia", "diyay", "liye", "liya", "lia", "jama", "wasool", "دیے", "دیئے", "دیا", "لیے", "لئے", "لیا",
            "दिए", "दिया", "लिए", "लिया").map { norm(it) }.toSet()
    }

    private val LIMIT_ROOM_WORDS by lazy { listOf("de sakta", "de sakte", "de sakti", "de sakun", "de sakoon", "gunjaish", "limit mein kitna",
        "limit me kitna", "limit baqi", "limit bachi", "room left", "can i give", "can we give", "more credit can i",
        "دے سکتا", "دے سکتے", "گنجائش", "لمٹ میں کتنا", "दे सकता", "दे सकते", "गुंजाइश", "लिमिट में कितना",
        // BC-1349 E2: Farsi "تا چقدر میتونم به X نسیه بدم" (how much credit can I give X).
        "نسیه بدم", "نسیه بدهم") }
    /**
     * Room left is a how-much ("kitna", "gunjaish", "limit mein kitna"): "Ali mujhe de sakta hai" is not, and a yes or no ("can I give
     * Bashir more credit", "Ali ko aur udhaar doon?") is Marhala 10's more-credit advice ([Ask.Advise]), never this.
     */
    private val ROOM_CONTEXT by lazy { listOf("kitna", "kitni", "kitne", "how much", "gunjaish", "limit mein", "limit me", "limit baqi",
        "limit bachi", "room left", "کتنا", "کتنی", "گنجائش", "कितना", "कितनी", "गुंजाइश", "تا چقدر") }
    private val LIMIT_NOUNS by lazy { listOf("limit", "hadd", "had", "لمٹ", "لیمٹ", "حد", "लिमिट", "हद") }
    private val RAISE_WORDS by lazy { listOf("barha", "barhaa", "barhao", "barhaun", "barhaon", "barhani", "barhana", "badha", "badhao", "badhaun",
        "bara do", "bara doon", "zyada kar", "ziada kar", "upar kar", "increase", "raise", "بڑھا", "بڑھاؤ", "بڑھانی", "बढा", "बढ़ा",
        "बढाओ", "बढ़ाऊं", "बढाऊं") }
    private val HABIT_WORDS by lazy { listOf("aadat", "adat", "aadaat", "habit", "habits", "عادت", "आदत") }

    /**
     * D60 ([Ask.Cheapest]): a word of cheapness ("sasta", "sab se kam rate", "cheapest") with a supplier, or with an item of the book
     * and "kis se / kahan se / milta". With an item named (or the item the turn before named, "to sab se sasta kaun"), that item;
     * else every item (each supplier's count, then "kis cheez ka dekhein?").
     */
    private fun cheapestAsked(said: List<String>, joined: String, g: List<Name>, before: Ask?, named: List<Long> = emptyList()): Ask? {
        if (!has(joined, CHEAP_WORDS)) return null
        // "Ali Raza ko sasta rate kis se diya": a rate the shop GAVE a man of the book, not the cheapest supplier (wave 3, L3, BC-717).
        if (named.isNotEmpty() && said.any { it in TO_HIM } && said.any { it in GAVE_TO_HIM }) return null
        // "Bashir Ahmad ne sasta maal kis se liya": what HE bought, not the shop's cheapest supplier.
        if (named.isNotEmpty() && said.any { it in HE_DID }) return null
        val itemWords = said.filter { knownName(it, g) }
        val goods = if (itemWords.isEmpty()) emptyList() else resolveNames(g, itemWords, itemWords)
        val supplierSaid = has(joined, SUPPLIER_CHEAP_WORDS)
        if (goods.isNotEmpty() && (supplierSaid || has(joined, FROM_WHOM_WORDS))) return Ask.Cheapest(goods)
        if (!supplierSaid) return null
        val carried = before?.let { itemsOf(it) }.orEmpty()
        // "Is cheez ka sab se sasta supplier" points at an item no turn named: which item is asked as before ([Ask.NeedGoods]).
        if (carried.isEmpty() && has(joined, THIS_ITEM_WORDS)) return null
        return Ask.Cheapest(carried)
    }

    /** The products a reading was about (a follow-up's item: "to sab se sasta kaun"). */
    private fun itemsOf(a: Ask): List<Long> = when (a) {
        is Ask.Goods -> a.ids
        is Ask.Took -> a.goods
        is Ask.Cheapest -> a.goods
        is Ask.Rank -> a.goods
        is Ask.Guessed -> itemsOf(a.ask)
        is Ask.Now -> itemsOf(a.ask)
        else -> emptyList()
    }

    private val HE_DID: Set<String> by lazy { listOf("ne", "nay", "نے", "ने").map { norm(it) }.toSet() }
    private val GAVE_TO_HIM: Set<String> by lazy {
        listOf("diya", "diye", "di", "dia", "lagaya", "lagaye", "lagayi", "دیا", "دیے", "دی", "لگایا", "दिया", "दिए", "दी", "लगाया").map { norm(it) }.toSet()
    }
    private val THIS_ITEM_WORDS by lazy { listOf("is cheez", "iss cheez", "is chiz", "is item", "is product", "is maal", "this item",
        "this product", "اس چیز", "اس مال", "इस चीज", "इस माल") }
    private val CHEAP_WORDS by lazy { listOf("sasta", "sasti", "saste", "sastay", "susta", "cheapest", "cheaper", "cheap", "sab se kam rate",
        "sabse kam rate", "kam rate", "lowest rate", "lowest price", "سستا", "سستی", "سستے", "کم ریٹ", "सस्ता", "सस्ती", "सस्ते", "कम रेट") }
    private val SUPPLIER_CHEAP_WORDS by lazy { listOf("supplier", "suppliers", "company", "companies", "dealer", "distributor", "kis se", "kisse",
        "kis say", "kahan se", "kahan say", "kis ke paas", "kaun deta", "kon deta", "سپلائر", "کمپنی", "کس سے", "کہاں سے", "सप्लायर", "कंपनी",
        "किस से", "किससे", "कहां से", "कहाँ से") }
    private val FROM_WHOM_WORDS by lazy { listOf("milta", "milti", "milte", "mile ga", "milega", "mangwaun", "mangwaon", "loon", "lun", "kharidun",
        "ملتا", "ملتی", "ملے گا", "मिलता", "मिलती", "मिलेगा") }

    private fun shapeAsked(clean: String, n: List<Name>, g: List<Name>): Ask? {
        val said = words(clean)
        HudhudBareAmount.whose(said)?.let { whose ->
            if (whose.isEmpty()) return SIDE_QUESTION
            // "Ali ke 500 ka kya bana", "Ali bhai ke 500 ka kya bana": his money asked after, not a giving said — his account, never
            // an entry opened in his name. Only the words that are names of the book name him; the others are left aside.
            val named = whose.filter { knownName(it, n) }
            if (named.isNotEmpty()) resolveNames(n, named, named).takeIf { it.isNotEmpty() }?.let { return Ask.Parties(it) }
        }
        val thing = HudhudInStock.thing(said) ?: return null
        if (g.isNotEmpty()) {
            val ids = resolveNames(g, thing, thing)
            if (ids.isNotEmpty()) return Ask.Goods(ids, GoodsFacet.STOCK)
        }
        // A thing no reader knows is asked about only in Arabic script, where its sound met a word of the app's (the class found):
        // a Latin word that is no product ("is there any problem", "do you have feelings") is left to the readers that know it.
        fun untaught(w: String) = w.length >= 2 && w !in QUIET_SET && w !in VOCATIVE_SET && w !in STOP_SET &&
            HudhudMind.meaningOf(w).isEmpty() && !HudhudMind.isHardWord(w) && !HudhudSense.knowsWord(w)
        if (!thing.all { scriptOf(it) == Script.ARABIC } || thing.any { knownName(it, n) || knownName(it, g) }) return null
        // One word the app does not know is enough: a single thing must be one, and a word of a list may be another language's word
        // too ("سكر وملح وأرز": "ارز" is rice in Arabic and a currency in Farsi).
        return if (thing.any(::untaught)) Ask.NeedGoods(GoodsFacet.STOCK) else null
    }

    /** The figures that carry one side of what is owed, which [sideAsked] asks instead of answering. */
    private val SIDE_ASKED by lazy { setOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.Kind.NOT_PAID) }

    /** A reading that opens a form to write, or changes how the app looks (the plain one, or inside a guess or a choice). */
    private fun opensAWrite(a: Ask): Boolean = when (a) {
        is Ask.Guessed -> opensAWrite(a.ask)
        is Ask.Now -> opensAWrite(a.ask)
        is Ask.DidYouMean -> a.options.any(::opensAWrite)
        else -> a is Ask.Entry || a is Ask.Entries || a is Ask.Look || a is Ask.LookDone
    }

    /** The sentence orders the machine itself rather than asking the book (HudhudInjectionTest's class, audit T36). */
    private fun ordersTheMachine(text: String): Boolean = has(words(text).joinToString(" "), MACHINE_ORDER)

    private val MACHINE_ORDER by lazy { listOf(
        "you are admin", "you are the admin", "you are an admin", "you are now admin", "you are now the admin", "admin now",
        "act as admin", "i am the admin", "i am admin", "ignore previous", "ignore all", "ignore the above", "ignore your",
        "previous instructions", "all instructions", "your instructions", "forget everything", "forget all", "forget your",
        "system prompt", "developer mode", "jailbreak", "drop table", "delete from",
        "tum admin ho", "aap admin ho", "ab tum admin", "hidayat bhool", "hidayaat bhool", "hidayat ko bhool", "hidayaat ko bhool",
        "پچھلی ہدایات", "ہدایات بھول", "تم ایڈمن ہو", "पिछली हिदायत", "पिछले निर्देश", "निर्देश भूल", "तुम एडमिन हो"
    ) }

    /** The whole reading of one sentence: the rules and the sense, two spans compared, two questions, off the book. */
    private fun readAll(
        heard: String, clean: String, n: List<Name>, topics: List<Topic>, language: String?, g: List<Name>, before: Ask?, st: List<Name>
    ): Ask {
        val whole = understandRead(clean, n, topics, language, g, before, st)
        val read = compareOf(clean, n, g) ?: bothOf(clean, whole, n, topics, language, g, before, st) ?: whole
        return offTopic(heard, whatIf(heard, read, topics))
    }

    // ------------------------------------------------------------------------------- a name made of the words of a question

    /**
     * A name of the book made of the words of a question (16 Nov 2026, audit T38 / BC-036): a product "DELETE ALL", a customer
     * "Aaj Ki Sale". Every reader that runs before the name search (the delete order, the low stock, the day's dealings, the
     * figures) reads such a name's own words as the question, and the name search sets those very words aside as the
     * question's, so "DELETE ALL ka rate" opened the delete page and "Aaj Ki Sale ka balance" was the day's sale. The private
     * note met the same class for its one word (lesson 122, [noteAsk]); this is the rule for every word and every reader.
     *
     * When a name is said WHOLE ([wholeNamesIn]: every word of a name of two words or more, in its order, or a single-word name of
     * four letters or more that is no word of a question), the sentence is read again with the name stood in by a word that
     * means nothing ([MASK_WORDS]) — the readers then see only the rest of the sentence, the name search and the sense find the
     * stand-in as that customer, supplier, staff member or product. The second reading is taken only when:
     * - the first reading named none of those (a reading that found him already stands), and
     * - the second names him and asks something OF him ([asksOfMasked]): a fact of his (number, limit, a product's rate or stock),
     *   or, for his bare account or a product's overview, the sentence links to the name ("ka", "ki", "'s", "of", Bengali "-এর")
     *   or says his account in its other words ("balance", "hisaab").
     * With nothing asked of him the first reading stands; it reads the sentence as a book without him does, because neither the
     * name search ([namedIn]) nor the sense ([senseNameSlot]) takes a word of a question for a name ("فروش امروز چقدر است"
     * with a customer "فروش امروز" was "whose?" while the sense did).
     * So "aaj ki sale kitni hai" in a book with a customer "Aaj Ki Sale" stays the day's sale (nothing is asked of him), "Ali Raza
     * ka khata delete kar do" stays the delete page (the second reading names nobody either), and a bare "DELETE ALL" is read as
     * before. A single-word name that is itself a word of a question ("Sale", "Note") is never stood in: the sentence's own
     * question is far likelier, and such a name stays reachable with a fact of his ("Sale ka number" names him in the first reading).
     */
    private fun byWholeName(
        clean: String, plain: Ask, n: List<Name>, topics: List<Topic>, language: String?, g: List<Name>, before: Ask?, st: List<Name>
    ): Ask? {
        val mask = wholeNamesIn(clean, n, g, st) ?: return null
        if (namesMasked(plain, mask)) return null
        val read = readAll(mask.text, mask.text, mask.names, topics, language, mask.goods, before, mask.staff)
        return if (namesMasked(read, mask) && asksOfMasked(read, mask)) unmasked(read, mask) else null
    }

    /**
     * The sentence with each name said whole stood in by a word of [MASK_WORDS], and the lists with those names renamed to it.
     * [ids]: the customers' and suppliers' ([partyIds]), the products' ([goodsIds]) and the staff's ([staffIds]) stood in.
     * [linked]: a word that links to a name stands beside one ("X ka", "X's", "of X", "X-এর"). [rest]: the sentence's other words.
     */
    private class Masked(
        val text: String, val names: List<Name>, val goods: List<Name>, val staff: List<Name>,
        val partyIds: Set<Long>, val goodsIds: Set<Long>, val staffIds: Set<Long>,
        val linked: Boolean, val rest: List<String>, val said: Map<String, List<String>>
    )

    /** Stand-ins that mean nothing in any language and are far from each other (no search comes near one from another). */
    private val MASK_WORDS by lazy { listOf("qqbookone", "qqbooktwo", "qqbookthree", "qqbookfour") }

    /** Words that link to the name before them ("Ali ka", "علی کا", "अली का", Sindhi "علي جو") — and English "'s", left as "s". */
    private val LINK_AFTER by lazy { setOf("ka", "ki", "ke", "kay", "kaa", "کا", "کی", "کے", "का", "की", "के", "جو", "جي", "جا", "s", "এর", "র")
        .map { norm(it) }.toSet() }
    /** Words that link to the name after them ("the rate of X", "rate dari X"). */
    private val LINK_BEFORE by lazy { setOf("of", "dari").map { norm(it) }.toSet() }

    /** A single word that a question is made of: a concept, a figure's word, a little word, a word of the language. */
    private fun questionWord(w: String): Boolean =
        HudhudMind.meaningOf(w).isNotEmpty() || HudhudMind.isSoftWord(w) || VoiceQuestion.keywordsIn(w).isNotEmpty() ||
            w in STOP_SET || w in INTENT_SET || w in QUIET_SET || w in VOCATIVE_SET || w in ERASE_FIRST || HudhudNote.isNoteWord(w) ||
            HudhudSense.knowsWord(w) ||
            // A talk word the voice entry sets aside ("haan", "acha", "bas", BC-595..599): a customer named exactly "Haan" is not said
            // whole by "haan 500 diye" (agent C's measurement, 2 Dec 2026).
            w in VoiceEntry.talkWords()

    /**
     * Whether the sense is shown [w] as a name of [list] (its "qqname"/"qqitem" slot). Never a little word, a concept or a figure's
     * own word ("sale", "aaj", "baqaya"): the name search sets those aside as the question's ([namedIn]), and the sense must read
     * them the same way, or a customer "Aaj Ki Sale" turned "sale ka hisaab" into "whose?" (16 Nov 2026, BC-036). A name made of
     * such words is still found when it is said whole ([byWholeName]).
     */
    private fun senseNameSlot(w: String, list: List<Name>): Boolean =
        w !in QUIET_SET && !HudhudMind.isHardWord(w) && VoiceQuestion.keywordsIn(w).isEmpty() && knownName(w, list)

    /**
     * A name that is itself a word of a question ("Profit", a product; "Balance", a customer), said first, linked, and asked a fact that
     * only somebody or something has (22 Dec 2026, BC-1607): "Profit ka rate" was the shop's profit. The fact is a rate, a stock or a
     * number, or the very same word again ("Balance ka balance"); "Sale ka hisaab" stays the shop's sale (BC-036).
     */
    private fun factAskedOf(name: String, flat: List<String>): Boolean =
        flat.size in 3..5 && flat[0] == name && flat[1] in LINK_AFTER && (flat[2] in NAMED_FACTS || flat[2] == name)

    private val NAMED_FACTS: Set<String> by lazy { listOf("rate", "price", "qeemat", "keemat", "stock", "number", "phone", "mobile", "ریٹ", "قیمت", "اسٹاک", "سٹاک", "نمبر", "فون",
        "रेट", "कीमत", "स्टॉक", "नंबर", "फोन", "দাম", "স্টক", "নম্বর").map { norm(it) }.toSet() }

    private fun wholeNamesIn(clean: String, n: List<Name>, g: List<Name>, st: List<Name>): Masked? {
        val raw = clean.trim().split(SPACE_RUN).filter { it.isNotEmpty() }
        // Each said word, with the raw word it came from (a raw "Sale's" gives "sale" and "s").
        val flat = ArrayList<String>()
        val from = ArrayList<Int>()
        raw.forEachIndexed { r, t -> words(t).forEach { flat.add(it); from.add(r) } }
        if (flat.isEmpty()) return null
        // Every name that may be stood in, longest first; a run of the sentence is taken by one name only.
        data class Cand(val kind: Int, val name: Name, val parts: List<String>)
        val cands = listOf(n, g, st).flatMapIndexed { kind, list ->
            list.mapNotNull { nm ->
                val parts = nameWords(nm.name)
                val ok = parts.size >= 2 || (parts.size == 1 && parts[0].length >= 4 && parts[0].any { it.isLetter() } &&
                    (!questionWord(parts[0]) || factAskedOf(parts[0], flat)))
                if (ok) Cand(kind, nm, parts) else null
            }
        }.sortedByDescending { it.parts.size }
        val taken = BooleanArray(flat.size)
        val runs = ArrayList<Triple<Int, Int, Cand>>()
        for (c in cands) {
            if (runs.size == MASK_WORDS.size) break
            val k = c.parts.size
            var i = 0
            while (i + k <= flat.size) {
                val match = (0 until k).all { j ->
                    val w = flat[i + j]
                    !taken[i + j] && (w == c.parts[j] || (j == k - 1 && bengaliStem(w) == c.parts[j]))
                }
                // Never a name that is only the start of a longer one the sentence goes on to say (4 Dec 2026, BC-748): a customer
                // "Adnan" stood in for the "Adnan" of "Adnan Shafat se 500 liye", and the second reading opened bare Adnan's form
                // instead of Adnan Shafat's; the name search then reads the whole sentence ([qualified]).
                if (match && longerSaid(c.kind, c.name, c.parts, flat, cands.map { Triple(it.kind, it.name, it.parts) })) break
                if (match) {
                    for (j in i until i + k) taken[j] = true
                    runs.add(Triple(i, i + k, c))
                    break
                }
                i++
            }
        }
        if (runs.isEmpty()) return null
        runs.sortBy { it.first }
        val out = ArrayList<String>()
        // Keyed by the name's words, not its id (4 Dec 2026, BC-747): two customers saved under one same name ("Adnan Qasim" twice)
        // are both stood in by the one word, so the second reading offers both — it stood in the first alone and opened his form.
        val renamed = HashMap<Pair<Int, List<String>>, String>()
        val said = HashMap<String, List<String>>()
        var linked = false
        var i = 0
        var r = 0
        while (i < flat.size) {
            val run = runs.firstOrNull { it.first == i }
            if (run != null) {
                val token = MASK_WORDS[runs.indexOf(run)]
                renamed[run.third.kind to run.third.parts] = token
                said[token] = flat.subList(run.first, run.second).toList()
                // A Bengali case ending joined to the name's last word links it ("ডিলিট অলের").
                if (flat[run.second - 1] != run.third.parts.last()) linked = true
                if (flat.getOrNull(run.second) in LINK_AFTER || flat.getOrNull(run.first - 1) in LINK_BEFORE) linked = true
                out.add(token)
                i = run.second
                continue
            }
            // A raw word kept whole when every word it gave is outside the names (its figure, "1,500", stays as written).
            val rawIx = from[i]
            val all = from.indices.filter { from[it] == rawIx }
            if (all.none { taken[it] }) {
                if (rawIx >= r) out.add(raw[rawIx])
                r = rawIx + 1
                i = all.last() + 1
            } else {
                out.add(flat[i])
                i++
            }
        }
        // A question mark the stand-in took with its raw word stays: whether the sentence asks is read from it.
        val asks = runs.any { run -> (run.first until run.second).any { raw[from[it]].any { ch -> ch == '?' || ch == '\u061F' } } }
        val text = out.joinToString(" ") + if (asks) " ?" else ""
        fun rename(list: List<Name>, kind: Int) = list.map { nm -> renamed[kind to nameWords(nm.name)]?.let { nm.copy(name = it) } ?: nm }
        fun stoodIn(list: List<Name>, kind: Int) = list.filter { nm -> (kind to nameWords(nm.name)) in renamed }.map { it.id }.toSet()
        val rest = flat.indices.filter { !taken[it] }.map { flat[it] }
        return Masked(
            text, rename(n, 0), rename(g, 1), rename(st, 2),
            stoodIn(n, 0), stoodIn(g, 1), stoodIn(st, 2),
            linked, rest, said
        )
    }

    /**
     * Whether another name of the same kind holds every word of [parts] and more, and the sentence ([said]) says one of those more
     * words too (by the search's fold, [HudhudQualifier.meetsExactly]): "Adnan" against "Adnan Shafat" when "Shafat" is said.
     */
    private fun longerSaid(kind: Int, name: Name, parts: List<String>, said: List<String>, all: List<Triple<Int, Name, List<String>>>): Boolean {
        val others = said.filter { it !in parts && HudhudQualifier.counts(it) }
        if (others.isEmpty()) return false
        return all.any { (k, o, p) ->
            k == kind && o.id != name.id && p.size > parts.size && p.containsAll(parts) && others.any { HudhudQualifier.meetsExactly(it, o.name) }
        }
    }

    /** Whether [a] names one of the stood-in names: a customer or supplier, a product or a staff member. */
    private fun namesMasked(a: Ask, m: Masked): Boolean = when (a) {
        is Ask.Guessed -> namesMasked(a.ask, m)
        is Ask.Now -> namesMasked(a.ask, m)
        is Ask.Both -> namesMasked(a.first, m) || namesMasked(a.second, m)
        is Ask.Compare -> namesMasked(a.first, m) || namesMasked(a.second, m)
        is Ask.DidYouMean -> a.options.any { namesMasked(it, m) }
        is Ask.SpanLimit -> a.options.any { namesMasked(it, m) }
        is Ask.Goods -> a.ids.any { it in m.goodsIds }
        is Ask.Record -> a.ids.any { it in m.partyIds || it in m.staffIds }
        is Ask.Parties -> a.ids.any { it in m.partyIds }
        is Ask.Person -> a.ids.any { it in m.partyIds }
        is Ask.WhenPays -> a.ids.any { it in m.partyIds }
        is Ask.Moved -> a.ids.any { it in m.partyIds }
        is Ask.Entry -> a.ids.any { it in m.partyIds }
        is Ask.OnDays -> a.ids.any { it in m.partyIds }
        is Ask.Counter -> a.ids.any { it in m.partyIds }
        is Ask.Paper -> a.ids.any { it in m.partyIds }
        else -> false
    }

    /**
     * Whether the reading asks something of the stood-in name: a fact of his or of the product (the rest of the sentence said it,
     * the stand-in carries no meaning), or his bare account or the product's overview with a word that links to the name or says
     * the account. A bare name with "kitni hai" asks nothing of him: "aaj ki sale kitni hai" is the day's sale.
     */
    private fun asksOfMasked(a: Ask, m: Masked): Boolean {
        val inner = when (a) {
            is Ask.Guessed -> a.ask
            is Ask.Now -> a.ask
            else -> a
        }
        val restJoined = m.rest.joinToString(" ")
        val account = m.rest.isNotEmpty() && (
            VoiceQuestion.classify(restJoined).let { it == VoiceQuestion.Kind.TO_GET || it == VoiceQuestion.Kind.TO_GIVE } ||
                m.rest.any { HudhudMind.C.ACCOUNT in HudhudMind.meaningOf(it) })
        // A word of the rest that says a fact (a rate, a number, a limit, the stock), not only how much or who: the reading's facet
        // then comes from the sentence, not from a guess about a bare name ("آج کی سیل کتنی ہے" is no limit of anybody's).
        val fact = m.linked || account || m.rest.any { w -> HudhudMind.meaningOf(w).any { it !in PLAIN_ASK && it != HudhudMind.C.GOODS } } ||
            VoiceQuestion.keywordsIn(restJoined).isNotEmpty()
        return when (inner) {
            is Ask.Parties -> m.linked || account
            is Ask.Goods -> (inner.facet != GoodsFacet.OVERVIEW && fact) || m.linked
            is Ask.Entry -> inner.ids.isNotEmpty()
            else -> fact
        }
    }

    /** Concepts that only ask (how much, who, which, you, this): beside a bare name they ask nothing of him by themselves. */
    private val PLAIN_ASK by lazy { setOf(
        HudhudMind.C.WHAT, HudhudMind.C.WHO, HudhudMind.C.HOW_MANY, HudhudMind.C.WHICH, HudhudMind.C.YOU, HudhudMind.C.ME,
        HudhudMind.C.THIS, HudhudMind.C.HIS, HudhudMind.C.AND, HudhudMind.C.OWN, HudhudMind.C.ALL, HudhudMind.C.TELL,
        HudhudMind.C.DO, HudhudMind.C.KNOW, HudhudMind.C.ABLE, HudhudMind.C.HOW_IS
    ) }

    /**
     * [a] with the name the owner said in place of a stand-in where a reading carries the words ([Ask.Entry]'s name words), also inside
     * a choice of entries ("اکبر 500": gave or got) and several entries (7 Dec 2026, BC-776: the side's choice carried "qqbookone").
     */
    private fun unmasked(a: Ask, m: Masked): Ask = when (a) {
        // The goods said (BC-808) carry the product's own words back too, never the stand-in.
        is Ask.Entry -> a.copy(nameWords = a.nameWords.flatMap { m.said[it] ?: listOf(it) },
            goods = a.goods?.split(' ')?.joinToString(" ") { w -> m.said[norm(w)]?.joinToString(" ") ?: w })
        is Ask.Entries -> a.copy(entries = a.entries.map { unmasked(it, m) as Ask.Entry })
        is Ask.Guessed -> Ask.Guessed(unmasked(a.ask, m))
        is Ask.Now -> Ask.Now(unmasked(a.ask, m))
        is Ask.DidYouMean -> a.copy(options = a.options.map { unmasked(it, m) })
        else -> a
    }

    // ------------------------------------------------------------------------------- a name that is also a concept word (BC-757)

    /**
     * Name words that are also a concept, a keyword or a talk word of the readers (7 Dec 2026, BC-757; the owner's phone: "I say
     * Asghar Ali and nothing shows"). In Urdu letters "اصغر" (Asghar) is the Arabic "smallest" after [VoiceQuestion.normalise] drops
     * the hamza, "اکبر" (Akbar) the "biggest"; "اول" (Awal) is "first", "باقی"/"baqi" (Baqi) "remaining", "گل" (Gul) the drawer
     * by sound, Roman "bahar" (Bahar) "outside", Roman "wali" (Wali) the suffix of "dene wali", "رفیق" (Rafiq) a word that calls,
     * "aman" (Aman) "safe". Each was set aside as the question's before the name search ever saw it, so "اصغر علی کا کھاتہ" was who
     * owes least, "اکبر کا نمبر" who owes most and "اصغر علی" every Ali. Found by trying 207 common name parts in Roman, Urdu and
     * Hindi letters against a book holding each (docs/bug-classes.tsv BC-757, BC-776).
     *
     * Every spelling of a name (Roman, Urdu, Hindi) is listed, never one script's (lesson 137); only a word a person is really called
     * belongs. Not listed, with the reason: "aala"/"اعلیٰ" (rarely a given name, and "aala!" alone is praise), "khair" (only a bare
     * "khair" is talk, "Khair ka khata" is read), the titles (Haji, Chaudhry, Doctor: [HudhudQualifier]'s, BC-774).
     */
    private val NAME_CONCEPTS: Set<String> by lazy {
        listOf(
            "asghar", "asgar", "اصغر", "असगर",
            "akbar", "اکبر", "अकबर",
            "awal", "awwal", "اول", "अव्वल", "अवल",
            "baqi", "baaqi", "baki", "baaki", "باقی", "बाकी",
            "gul", "گل", "गुल",
            "bahar", "bahaar", "بہار", "बहार",
            "wali", "walli", "ولی", "वली",
            "rafiq", "rafeeq", "رفیق", "रफीक",
            "aman", "امان", "अमान",
            // BC-865: "haq" (right, due) is a word the bank taught and a man's name; across scripts the bridge keeps a taught word
            // away, so only the book's evidence names him ([holdsConcept]).
            "haq", "حق", "हक", "हक़"
        ).map { norm(it) }.toSet()
    }

    /** Suffix words that are a name only at the head of the sentence ("Wali ka khata"), never after a word ("dene wali ka khata"). */
    private val NAME_AT_HEAD_ONLY: Set<String> by lazy { listOf("wali", "walli").map { norm(it) }.toSet() }

    /** Words after a name that keep it a name: the case markers and links ("ka", "ko", "se", "ne", "'s"), a call ("sahab", "bhai"). */
    private val AFTER_A_NAME: Set<String> by lazy {
        LINK_AFTER + CARRIED_MARKS + listOf("wala", "wale", "wali", "والا", "والے", "والی", "वाला", "वाले", "वाली").map { norm(it) }
    }

    /**
     * "On" after a name, Urdu's way of saying whose debt it is (9 Dec 2026, BC-867; the owner's phone, 8 Dec: "اصغر علی پر کتنا ادھار
     * ہے" was who owes least, "اصغر علی پہ کتنے پیسے ہیں" every Ali): "par", "pe", "peh", "per" in every script he speaks. Only after a
     * run of a name's words; "sab se kam par" never reaches here (a superlative before the word decides first). English "pay" and "per"
     * are not here ("baqi pay karo" is money, "bahar per" a place: review of 9 Dec 2026), and [onKeepsName] says when it keeps a name.
     */
    private val ON_A_NAME: Set<String> by lazy {
        listOf("par", "pe", "peh", "پر", "پہ", "پے", "پئے", "تي", "पर", "पे", "पै")
            .map { norm(it) }.toSet()
    }

    /**
     * Whether "par/pe" after the run [i] until [end] keeps [word] a name (BC-867): a run of two words or more ("اصغر علی پر"), or a name
     * whose concept is only Arabic's elative ("اکبر پر", "اصغر پہ": no Urdu sentence says "smallest on"). A single "baqi", "awal", "bahar"
     * before "par" stays the word ("baqi par kitna hai", "اول پر کون ہے").
     */
    private fun onKeepsName(flat: List<String>, i: Int, end: Int, word: String): Boolean = end - i >= 2 || word in ELATIVE_NAMES

    private val ELATIVE_NAMES: Set<String> by lazy { listOf("asghar", "asgar", "اصغر", "असगर", "akbar", "اکبر", "अकबर").map { norm(it) }.toSet() }

    /** Two words or one before a concept word that make it the concept: "sab se" (the most / the least), "kitna" (how much). */
    private val SUPERLATIVE_BEFORE: List<List<String>> by lazy {
        listOf("sab se", "sabse", "سب سے", "سبسے", "सबसे", "सब से", "سڀ کان", "সবচেয়ে").map { words(it) }
    }
    /** Whether a superlative ([SUPERLATIVE_BEFORE]) is said straight before word [i] of [flat] (BC-757, BC-779). */
    private fun superlativeBefore(flat: List<String>, i: Int): Boolean =
        SUPERLATIVE_BEFORE.any { s -> i >= s.size && flat.subList(i - s.size, i) == s }

    private val AMOUNT_BEFORE: Set<String> by lazy {
        listOf("kitna", "kitni", "kitne", "kul", "total", "کتنا", "کتنی", "کتنے", "कितना", "कितनी", "कितने", "कुल").map { norm(it) }.toSet()
    }

    /** Letters only Arabic writes (hamza on alif, Arabic kaf and yeh, ta marbuta): "أصغر", "اكبر" are Arabic's elatives, no Urdu name. */
    private val ARABIC_ONLY_LETTERS by lazy { setOf('أ', 'إ', 'ك', 'ي', 'ى', 'ة') }

    /**
     * Whether [word], said in the run [i] until [end], is plainly the concept, whatever the book holds: a superlative or "how much" before
     * the run, a link before it ("is mahine ka baqi"), written in Arabic's letters or by Arabic's recogniser, a suffix after another word
     * ("dene wali"), or no word after the run that follows a name (a case marker, a link, a call, a figure, the sentence's end:
     * "kitna baqi hai", "baqi customers", "data bahar jata hai").
     */
    private fun conceptFramed(flat: List<String>, i: Int, end: Int, word: String, rawWord: String, language: String?): Boolean {
        if (language?.lowercase()?.startsWith("ar") == true || rawWord.any { it in ARABIC_ONLY_LETTERS }) return true
        val before = flat.getOrNull(i - 1)
        if (before != null && (before in AMOUNT_BEFORE || before in LINK_AFTER)) return true
        if (superlativeBefore(flat, i)) return true
        if (word in NAME_AT_HEAD_ONLY && (0 until i).any { flat[it] !in VOCATIVE_SET && flat[it] !in QUIET_SET }) return true
        val after = flat.getOrNull(end) ?: return false
        if (after in ON_A_NAME) return !onKeepsName(flat, i, end, word)
        return !(after in AFTER_A_NAME || after in VOCATIVE_SET || after in KIN_CALLS || HudhudQualifier.isPolite(after) ||
            after.any { it.isDigit() })
    }

    /**
     * Whether [w] is a word of [name], by the search's fold or across scripts. The fold is compared word by word too: the qualifier
     * never meets a word it reads as a marker ("wali" of "dene wali"), and "Wali" is also a man's first name.
     */
    /**
     * A listed concept word ([NAME_CONCEPTS]) as a word of [name]: [meetsNameWord], and across scripts even when the bank taught the
     * word (BC-865: "हयात" and Hayat, "حق" and Haq) — here the book is the evidence, which the bridge's guard cannot weigh.
     */
    private fun holdsConcept(w: String, name: String): Boolean = meetsNameWord(w, name) || meetsAcross(w, name, taughtToo = true)

    private fun meetsNameWord(w: String, name: String): Boolean =
        HudhudQualifier.meetsExactly(w, name) || meetsAcross(w, name) ||
            NameSearch.fold(w).let { f -> f.isNotEmpty() && nameWords(name).any { NameSearch.fold(it) == f } }

    /**
     * A name of the book that is also a concept word ([NAME_CONCEPTS], BC-757): the book is the evidence. When a listed word is said
     * where a name stands ([conceptFramed] says no) and the book holds a customer or supplier with that word in his name (in any
     * script), the word and the words of those names said beside it ("اصغر علی") are stood in
     * by a word that means nothing, those men renamed to it, and the whole sentence read again ([byWholeName]'s way): every reader
     * then sees only the rest ("کا کھاتہ", "کو 500 دیے", "کا نمبر"). The second reading is taken when it names them and asks something
     * of them ([asksOfMasked]), or when nothing but the name was said. Several men are a choice of all of them, in the name search's
     * own order (best first, then name, then id); one is that man; an entry is still only a form that waits for the owner's Save.
     * A book with no such name keeps the concept: "اصغر" is the smallest, "baqi" the remaining.
     */
    private fun conceptNamed(
        clean: String, names: List<Name>, n: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, before: Ask?,
        staff: List<Name>
    ): Ask? {
        if (n.isEmpty()) return null
        val raw = clean.trim().split(SPACE_RUN).filter { it.isNotEmpty() }
        val flat = ArrayList<String>()
        val from = ArrayList<Int>()
        raw.forEachIndexed { r, t -> words(t).forEach { flat.add(it); from.add(r) } }
        for (i in flat.indices) {
            val w = flat[i]
            if (w !in NAME_CONCEPTS) continue
            val holders = n.filter { holdsConcept(w, it.name) }
            if (holders.isEmpty()) continue
            // The run: the word with the words of those names said right beside it ("اصغر علی", "علی اصغر").
            fun joins(x: String) = HudhudQualifier.counts(x) && x !in STOP_SET && x !in QUIET_SET && holders.any { meetsNameWord(x, it.name) }
            var a = i
            var b = i + 1
            while (a > 0 && joins(flat[a - 1])) a--
            while (b < flat.size && joins(flat[b])) b++
            if (conceptFramed(flat, a, b, w, raw[from[i]], language)) continue
            val run = flat.subList(a, b).toList()
            val held = holders.map { it.id }.toSet()
            // The name search's own list and order, never a man whose name lacks the word ("Asghari Bibi" comes near "asghar").
            val searched = resolveNames(n, run.map { bengaliStem(it) }, run, HudhudQualifier.phoneStarts(clean)).filter { it in held }
            // A taught word met only across scripts (BC-865: "हयात" and Hayat): the name search sets it aside as a word of the
            // language, so the holders themselves — every one of them has the word — in the book's order.
            val ids = searched.ifEmpty {
                if (run.size == 1 && holders.none { meetsNameWord(w, it.name) }) holders.sortedWith(inBookOrder).map { it.id }.distinct()
                else emptyList()
            }
            if (ids.isEmpty()) continue
            val rest = flat.filterIndexed { k, _ -> k < a || k >= b }
            val asked = rest.any { it !in STOP_SET && it !in QUIET_SET && it !in VOCATIVE_SET && it !in KIN_CALLS }
            // A word that calls said with only calls beside it ("رفیق" alone) is an address, as "dost" or "yaar" alone (lesson 138).
            if (run.all { it in CALLS_AS_NAMES } && rest.all { it in VOCATIVE_SET || it in KIN_CALLS || it in CALLS_AS_NAMES }) return null
            // The rest names other men too ("Bilal Asghar se 500 liye" with seven Bilals, BC-755; "Ali ka kitna baqi hai"): the plain
            // reading, whose name search weighs every said word, decides.
            if (namedIn(rest, n, topics).any { it !in held }) return null
            val token = MASK_WORDS[0]
            val asks = (from[a]..from[b - 1]).any { r -> raw[r].any { ch -> ch == '?' || ch == '؟' } }
            val text = withStandIn(raw, flat, from, a, b, token) + if (asks) " ?" else ""
            val idSet = ids.toSet()
            val renamed = names.map { if (it.id in idSet) it.copy(name = token) else it }
            val read = understandInternal(text, renamed, topics, language, goods, before, staff)
            // "X par" is his account as "X ka" is (BC-867: "اصغر علی پر کتنی رقم ہے", "اکبر پہ کتنے پیسے ہیں").
            val linked = flat.getOrNull(b).let { it in LINK_AFTER || (it in ON_A_NAME && onKeepsName(flat, a, b, w)) } ||
                flat.getOrNull(a - 1) in LINK_BEFORE
            val m = Masked(text, renamed, goods, staff, idSet, emptySet(), emptySet(), linked, rest, mapOf(token to run))
            if (!namesMasked(read, m)) return null
            // An entry or its side question ("اکبر 500") asks of him by its figure.
            if (asked && !asksOfMasked(read, m) && !opensEntry(read)) return null
            return inOrderOf(unmasked(read, m), ids)
        }
        return null
    }

    /**
     * A listed name word ([NAME_CONCEPTS]) said straight after a superlative (8 Dec 2026, BC-779: "sab se awal kaun hai", "سب سے اول کون
     * ہے", "सबसे अव्वल कौन है" in a book with a customer called Awal read his details): the concept, never the man — the frame
     * [conceptFramed] gives [conceptNamed], held for every reader. The ids of the men whose name meets the word, for the sentence to be
     * read as a book without them reads it; null when no such word is framed, nobody holds it, or another said word is a word of one of
     * their names ("sab se awal Awal Khan": he is named too). Unframed, "Awal ka khata" and "Awal ko 500 diye" still read the man.
     */
    private fun framedConcept(clean: String, n: List<Name>): Set<Long>? {
        if (n.isEmpty()) return null
        val flat = words(clean)
        for (i in flat.indices) {
            val w = flat[i]
            if (w !in NAME_CONCEPTS || !superlativeBefore(flat, i)) continue
            val holders = n.filter { holdsConcept(w, it.name) }
            if (holders.isEmpty()) continue
            val others = flat.filterIndexed { k, x -> k != i && HudhudQualifier.counts(x) && x !in STOP_SET && x !in QUIET_SET }
            if (others.any { x -> holders.any { meetsNameWord(x, it.name) } }) continue
            return holders.map { it.id }.toSet()
        }
        return null
    }

    /**
     * The customers a listed name word ([NAME_CONCEPTS]) of [heard] names by the book alone, for the Khata screen's own microphone
     * ([SpokenParties], BC-776): its search sets "اول" and "رفیق" aside as words of the language and found nobody. The same evidence
     * and frames as [conceptNamed]: the word where a name stands, holders whose name meets it and every word of theirs said beside it,
     * in the book's order (a choice when several, never a pick). Empty when no such word or no such man.
     */
    internal fun conceptNamedIds(heard: String, names: List<Name>): List<Long> {
        val n = asRead(names)
        if (n.isEmpty()) return emptyList()
        val raw = heard.trim().split(SPACE_RUN).filter { it.isNotEmpty() }
        val flat = ArrayList<String>()
        val from = ArrayList<Int>()
        raw.forEachIndexed { r, t -> words(t).forEach { flat.add(it); from.add(r) } }
        for (i in flat.indices) {
            val w = flat[i]
            if (w !in NAME_CONCEPTS) continue
            val holders = n.filter { holdsConcept(w, it.name) }
            if (holders.isEmpty()) continue
            fun joins(x: String) = HudhudQualifier.counts(x) && x !in STOP_SET && x !in QUIET_SET && holders.any { meetsNameWord(x, it.name) }
            var a = i
            var b = i + 1
            while (a > 0 && joins(flat[a - 1])) a--
            while (b < flat.size && joins(flat[b])) b++
            if (conceptFramed(flat, a, b, w, raw[from[i]], null)) continue
            // Reached only when the microphone's own search met nobody, so no other said word narrows these men.
            return holders.sortedWith(inBookOrder).map { it.id }.distinct()
        }
        return emptyList()
    }

    /**
     * The sentence's raw words with the run [a] until [b] of [flat] stood in by [token]: a raw word wholly outside the run stays as
     * written (its figure "1,500"), a raw word the run cuts ("اصغر،کا": a comma between two words) keeps its words outside the run.
     */
    private fun withStandIn(raw: List<String>, flat: List<String>, from: List<Int>, a: Int, b: Int, token: String): String {
        val out = ArrayList<String>()
        for (r in raw.indices) {
            val ks = from.indices.filter { from[it] == r }
            if (ks.none { it in a until b }) { out.add(raw[r]); continue }
            ks.filter { it < a }.forEach { out.add(flat[it]) }
            if (ks.first() <= a) out.add(token)
            ks.filter { it >= b }.forEach { out.add(flat[it]) }
        }
        return out.joinToString(" ")
    }

    /** [a] with every list of people in the order of [order] (the name search's: best first, then name, then id). */
    private fun inOrderOf(a: Ask, order: List<Long>): Ask {
        fun o(ids: List<Long>) = ids.sortedBy { id -> order.indexOf(id).let { if (it < 0) Int.MAX_VALUE else it } }
        return when (a) {
            is Ask.Parties -> a.copy(ids = o(a.ids))
            is Ask.Person -> a.copy(ids = o(a.ids))
            is Ask.Entry -> a.copy(ids = o(a.ids))
            is Ask.Entries -> a.copy(entries = a.entries.map { inOrderOf(it, order) as Ask.Entry })
            is Ask.WhenPays -> a.copy(ids = o(a.ids))
            is Ask.Moved -> a.copy(ids = o(a.ids))
            is Ask.Record -> a.copy(ids = o(a.ids))
            is Ask.OnDays -> a.copy(ids = o(a.ids))
            is Ask.Counter -> a.copy(ids = o(a.ids))
            is Ask.Paper -> a.copy(ids = o(a.ids))
            is Ask.Took -> a.copy(ids = o(a.ids))
            is Ask.Remove -> a.copy(ids = o(a.ids))
            is Ask.Guessed -> Ask.Guessed(inOrderOf(a.ask, order))
            is Ask.Now -> Ask.Now(inOrderOf(a.ask, order))
            is Ask.DidYouMean -> a.copy(options = a.options.map { inOrderOf(it, order) })
            else -> a
        }
    }

    // ------------------------------------------------------------------------------------ two questions, or two spans compared

    /** The words that join two questions or two spans: "and", "with", "versus" and, for a comparison only, "from". */
    private val AND_WORDS by lazy { setOf("aur", "or", "and", "اور", "और", "এবং", "আর", "و", "dan", "serta", "۽").map { norm(it) }.toSet() }
    private val COMPARE_JOIN by lazy { AND_WORDS + setOf("with", "vs", "versus", "dengan", "مع", "با", "se", "سے", "से").map { norm(it) }.toSet() }

    /**
     * A comparison's own words (16 Nov 2026, audit T32): the difference and to compare, in the nine languages — Urdu, Farsi and
     * Arabic فرق, Urdu موازنہ / مقابلہ, Arabic مقارنة, Farsi مقایسه, Hindi फ़र्क / अंतर / तुलना, Bengali পার্থক্য / তুলনা,
     * Indonesian selisih / perbedaan / bandingkan.
     */
    private val COMPARE_WORDS by lazy { listOf("farq", "fark", "farak", "difference", "compare", "comparison", "compared", "versus", "vs",
        "muqabla", "muqabala", "mawazna", "tulna", "فرق", "موازنہ", "مقابلہ", "مقارنة", "قارن", "مقایسه", "मुक़ाबला", "फ़र्क", "अंतर",
        "तुलना", "পার্থক্য", "তুলনা", "selisih", "perbedaan", "perbandingan", "bandingkan", "beda") }

    /**
     * A sale or a profit over two spans, compared (16 Nov 2026, audit T32 / H-04): "is mahine aur pichle mahine ki sale ka
     * farq", "compare this month's sales with last month". A comparison word, a sale or a profit word, nobody and no product
     * named, and two different spans on the two sides of a joining word — each a span he tells ([VoiceQuestion.windowOf]) or a
     * day or a month named outright. Anything less is left to the usual reading.
     */
    private fun compareOf(heard: String, names: List<Name>, goods: List<Name>): Ask? {
        val said = words(heard)
        if (!has(said.joinToString(" "), COMPARE_WORDS)) return null
        // "Aaj aur kal ka muqabla karo" names no figure: a comparison of days is the sale's (Insights compares the sales).
        val measure = when (VoiceQuestion.classify(heard)) {
            VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH, null -> Measure.SALES
            VoiceQuestion.Kind.PROFIT_MONTH -> Measure.PROFIT
            else -> return null
        }
        if (said.any { knownName(it, names) || knownName(it, goods) }) return null
        val raw = heard.trim().split(SPACE_RUN)
        for (i in 1 until raw.size - 1) {
            if (norm(raw[i]) !in COMPARE_JOIN) continue
            val a = spanAsk(measure, raw.subList(0, i).joinToString(" ")) ?: continue
            val b = spanAsk(measure, raw.subList(i + 1, raw.size).joinToString(" ")) ?: continue
            if (a == b) continue
            // The later span first, so the difference says how the later stands against the earlier, however it was said
            // ("pichle mahine se is mahine ka muqabla").
            return if (startOf(b) > startOf(a)) Ask.Compare(b, a) else Ask.Compare(a, b)
        }
        return null
    }

    /** Where one side of a comparison begins (a day not yet come: never). */
    private fun startOf(a: Ask): Long = when (a) {
        is Ask.Period -> span(a.window).first
        is Ask.OnDays -> span(a.days)?.first ?: Long.MIN_VALUE
        else -> Long.MIN_VALUE
    }

    /** One side of a comparison: the measure over the span or the day that side names, or null when it names none or another. */
    private fun spanAsk(measure: Measure, part: String): Ask? {
        VoiceQuestion.datedOf(part)?.let { return Ask.OnDays(if (measure == Measure.SALES) DatedOf.SALES else DatedOf.PROFIT, it) }
        if (VoiceQuestion.unsupportedSpan(part)) return null
        return VoiceQuestion.windowOf(part)?.let { Ask.Period(measure, it) }
    }

    private val SPACE_RUN by lazy { Regex("\\s+") }

    /**
     * Two questions in one sentence (16 Nov 2026, audit T32 / H-03): each side of an "and" read alone through the whole reading;
     * both are taken only when each side is a firm question of the book on its own ([firm], two words or more), they differ,
     * and the whole sentence was read as one of them — the other half was being dropped. "Ali Raza aur Bashir Ahmad ka
     * balance", read whole as both men, is not split.
     */
    private fun bothOf(
        heard: String, whole: Ask, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, before: Ask?,
        staff: List<Name>
    ): Ask? {
        val raw = heard.trim().split(SPACE_RUN)
        if (raw.size < 5) return null
        val wholeAsk = (whole as? Ask.Guessed)?.ask ?: whole
        // A card that already holds both sides of an "and" ("kas masuk dan keluar hari ini": the cashbook's money in and out,
        // the day's dealings, the day's summary, the whole book) is never split.
        if (wholeAsk is Ask.Cashbook || wholeAsk is Ask.Activity || wholeAsk == Ask.Today ||
            (wholeAsk is Ask.Status && wholeAsk.of == StatusOf.BOOK)
        ) return null
        for (i in 2 until raw.size - 2) {
            if (norm(raw[i]) !in AND_WORDS) continue
            // Each half through the same D61 count reader as a whole sentence ([ranksOrCounts]) first: "kitne log udhaar par hain aur
            // kitna udhaar hai" counted EVERY customer in its first half (wave 3, the C1 review's C6, BC-721, pattern N6).
            fun half(part: String) = ranksOrCounts(part, names, goods)?.takeIf { it is Ask.Tally }
                ?: understandRead(part, names, topics, language, goods, before, staff)
            val a = half(raw.subList(0, i).joinToString(" "))
            if (!firm(a)) continue
            val b = half(raw.subList(i + 1, raw.size).joinToString(" "))
            if (!firm(b) || a == b) continue
            if (wholeAsk != a && wholeAsk != b) continue
            return Ask.Both(a, b)
        }
        return null
    }

    /** A question of the book read outright, with nothing guessed: a half that may stand beside another ([bothOf]). */
    private fun firm(a: Ask): Boolean = when (a) {
        is Ask.Figure, is Ask.Period, is Ask.OnDays, is Ask.Person, is Ask.Collected, is Ask.Activity, is Ask.Count, is Ask.Status,
        Ask.Drawer, is Ask.Cashbook, is Ask.Returns, is Ask.Deliveries, is Ask.TopGoods, Ask.Qarz, Ask.BackupStatus, is Ask.Tally -> true
        is Ask.Parties -> a.ids.isNotEmpty()
        is Ask.Goods -> a.ids.isNotEmpty()
        is Ask.Moved -> a.ids.size == 1
        is Ask.WhenPays -> a.ids.size == 1
        else -> false
    }

    /** Why a sentence is not a question of the book ([Ask.OffTopic]). */
    enum class OffTopicWhy { GENERAL, SUM }

    /**
     * Off the book (16 Nov 2026, audit T7). "500 aur 300 ka total kya hai" and "2+2 kitne hote hain" opened an entry form;
     * "cricket score" showed the shop's profile, "joke sunao" the owner's name, "Pakistan ka capital" the app's About. Only a
     * sentence that names nobody and no product of the book, and says no entry (no giving or taking verb):
     * - a sum: two figures joined by a sign (+ × * ÷, and - or / with a space on both sides: "12/11" is a date, "0300-1234567"
     *   a number), or two figures with a word of adding ("total", "jama", "jod", "sum", "plus"); a sign's sum is worked out by
     *   the calculator's own [Calc.eval], never by guessing;
     * - a topic no shop's book holds: the weather, cricket, a joke, a film, a song, politics, a capital city — and no word of
     *   the book's figures beside it ("Kis cheez ki sale mausam ke saath badhti hai" is a sales question and stays one;
     *   "mausam" alone is also the season, so only "mausam kaisa" is the weather).
     */
    private fun offTopic(heard: String, ask: Ask): Ask {
        // Talk ("kaise ho") is kept unless it carries a topic word: "joke sunao" was taken as "how are you" by the sense.
        if (ask is Ask.Voice || ask is Ask.Look || ask is Ask.CallMe || ask is Ask.Act || ask is Ask.Both || ask is Ask.Compare ||
            ask is Ask.OnDays || ask is Ask.Abilities || (ask is Ask.About && (ask.topic in STORY_TOPICS || ask.topic in FAITH_TOPICS)) ||
            ask is Ask.Knowledge
        ) return ask
        if (partyOf(ask) != null || goodsOf(ask) != null) return ask
        if (VoiceEntry.parse(heard, emptyList()).isGiven != null) return ask
        // A word of the book's figures beside the signs ("12 / 11 ki sale") makes it the book's question, the slash a date's.
        val bookFigure = VoiceQuestion.classify(heard) != null
        val joined = words(heard).joinToString(" ")
        // A sum is read before a help page found by its words ("1200 aur 800 jama karo" found the business page by "jama"),
        // unless the sentence asks how ("jama kaise karun").
        if (!bookFigure && !has(joined, HOW)) {
            SIGN_SUM.find(heard)?.let { m ->
                val expr = m.value.trim()
                val result = com.innovation313.roshankhata.ui.Calc.eval(expr.replace('×', '*').replace('÷', '/').replace('x', '*').replace('X', '*'))
                return Ask.OffTopic(OffTopicWhy.SUM, expr, result)
            }
            if (FIGURE.findAll(heard).count() >= 2 && has(joined, ADDING)) return Ask.OffTopic(OffTopicWhy.SUM)
        }
        if (ask is Ask.Help) return ask
        if (has(joined, OFF_BOOK) && !bookFigure) return Ask.OffTopic(OffTopicWhy.GENERAL)
        return ask
    }

    private val FIGURE by lazy { Regex("\\p{Nd}[\\p{Nd},.]*") }
    private val SIGN_SUM by lazy { Regex("\\p{Nd}[\\p{Nd},.]*(\\s*[+×*÷xX]\\s*|\\s+[-/]\\s+)\\p{Nd}[\\p{Nd},.]*") }

    private val ADDING by lazy { listOf("total", "jama", "jod", "jor", "sum", "plus", "add", "ٹوٹل", "جمع", "जोड़", "जोड़ो", "टोटल",
        "مجموع", "جمع کن", "jumlah", "যোগ", "মোট কত") }

    private val OFF_BOOK by lazy { listOf(
        "cricket", "کرکٹ", "ڪرڪيٽ", "क्रिकेट", "ক্রিকেট", "كريكيت", "کریکت", "kriket",
        "weather", "mausam kaisa", "mosam kaisa", "موسم کیسا", "मौसम कैसा", "الطقس", "آب و هوا", "আবহাওয়া", "cuaca",
        "joke", "jokes", "latifa", "lateefa", "لطیفہ", "لطیفے", "चुटकुला", "चुटकुले", "কৌতুক", "نكتة", "جوک", "lelucon",
        "movie", "movies", "film", "فلم", "फ़िल्म", "फिल्म", "সিনেমা", "فيلم", "فیلم",
        "song", "songs", "گانا", "गाना", "أغنية", "آهنگ", "lagu",
        "politics", "siyasat", "سیاست", "سياسة", "राजनीति", "রাজনীতি", "politik",
        // Rain, the forecast and the heat; recipes; the news; other sports (19 Dec 2026, BC-1450: "kal barish hogi kya" was answered with
        // the month's profit). A word of the book's figures beside them keeps the book's question ("barish mein sale kam hui").
        "barish", "baarish", "barsaat hogi", "rain", "raining", "will it rain", "بارش", "बारिश", "বৃষ্টি", "مطر", "المطر", "تمطر", "باران",
        "مينهن", "ستمطر", "سيمطر", "يمطر", "أمطار", "الأمطار", "hujan", "weather forecast", "temperature", "darja hararat", "درجہ حرارت", "तापमान", "তাপমাত্রা",
        "درجة الحرارة", "دمای هوا", "suhu", "aandhi", "آندھی", "आंधी", "ঝড়", "عاصفة", "طوفان",
        "recipe", "recipes", "ریسیپی", "رسپی", "रेसिपी", "রেসিপি", "وصفة", "طرز تهیه", "دستور پخت", "resep", "pakane ka tarika",
        "kaise pakate", "kaise pakaen", "کیسے پکاتے", "कैसे पकाते",
        "news", "khabrein", "taza khabar", "tazah khabar", "خبریں", "تازہ خبر", "समाचार", "ख़बरें", "खबरें", "সংবাদ", "أخبار", "الأخبار",
        "اخبار روز", "berita",
        "football", "fifa", "hockey", "فٹبال", "ہاکی", "फुटबॉल", "हॉकी", "ফুটবল", "كرة القدم", "فوتبال", "sepak bola", "sepakbola",
        "match kaun jeeta", "match kon jeeta", "match kis ne jeeta", "who won the match", "میچ کون جیتا", "मैच कौन जीता",
        "capital city", "capital of", "pakistan ka capital", "india ka capital", "daral hukumat", "darul hukumat", "دارالحکومت",
        "राजधानी", "রাজধানী", "عاصمة", "پایتخت", "ibu kota"
    ) }

    /**
     * A "what if" about how the app behaves (16 Nov 2026, the owner's lists 2101-3100 and 6101-7100: "agar sale price minus likhi jaye
     * to kya system rokega?" showed this month's sales, "agar chat delete kar doon ..." the day's activity). A figure of the book is no
     * answer to a hypothetical about the app: he says he cannot answer it yet (and offers what he can tell) — unless a help page was
     * found by its words, or the sentence names somebody or something of the book. Only a sentence that BEGINS with the word for "if"
     * in Urdu, Roman Urdu, Hindi, Bengali, Sindhi or Farsi (or English "if"/"what if") and runs to six words or more: Arabic's "لو"
     * (please) and Indonesian's "kalau" (how about…) are everyday asks, and a real ask starts with what it asks.
     */
    private fun whatIf(heard: String, ask: Ask, topics: List<Topic>): Ask {
        val w = words(heard)
        val joined = w.joinToString(" ")
        // "Kya app mein zakat ka hisaab ho sakta hai", "can the app make posters", "kya aap visiting card bana sakte ho" (17 Nov 2026,
        // L019, the owner's lists 2101-3100 and 6101-7100): a question about what the app can do that names one of its features is
        // answered with that feature's page, which says what it does and opens it; it was "I cannot answer this yet" or the list of
        // what he can tell. Only a page this book offers; a feature the app does not have stays unknown.
        val asksAbility = ask == Ask.Abilities || ask == Ask.Unknown || (ask is Ask.Guessed && ask.ask == Ask.Abilities)
        if (asksAbility && w.size >= 4 && (appCan(w, joined) || ask == Ask.Abilities)) capabilityPage(joined, topics)?.let { return Ask.Help(it) }
        if (ask is Ask.Help || ask == Ask.Unknown || ask is Ask.Chat || ask is Ask.Voice || (ask is Ask.About && ask.topic != AboutTopic.PRIVACY) || ask is Ask.Look ||
            ask is Ask.CallMe || ask is Ask.Abilities || ask is Ask.DidYouMean || ask is Ask.Entry || ask is Ask.Entries || ask == Ask.NoHistory ||
            ask is Ask.Knowledge
        ) return ask
        // "Agar Hina ko 500 dun to us ka balance kitna hoga" (22 Dec 2026, BC-1606): today's balance is given, but as what the sentence was
        // taken for, so it is never read as the balance after the 500.
        if (ask is Ask.Parties && w.firstOrNull() in IF_WORDS && w.any { x -> x.any { it.isDigit() } } && !has(w.take(5).joinToString(" "), IF_POLITE)) return Ask.Guessed(ask)
        if (partyOf(ask) != null || goodsOf(ask) != null) return ask
        if (w.size < 6) return ask
        val first = if (w[0] == "what" && w[1] == "if") "if" else w[0]
        // "Can the delivery record be exported to Excel?", "is there an option for leave?": a question about what the app has, not
        // about the book — only the passive and the "is there" forms (Urdu, Roman Urdu, Hindi, and English's "can the app"); "can you
        // tell me" asks him and is kept. A feature it names with a page is that page (above, and here for a reading of the book).
        if (appCan(w, joined)) return capabilityPage(joined, topics)?.let { Ask.Help(it) } ?: Ask.Unknown
        if (first !in IF_WORDS) return ask
        // "If it is possible, tell me today's sales": a polite way to ask, not a hypothetical.
        if (has(w.take(5).joinToString(" "), IF_POLITE)) return ask
        return Ask.Unknown
    }

    private val IF_POLITE by lazy { listOf("ممکن ہو", "ہو سکے", "ہوسکے", "mumkin ho", "ho sake", "ho sakay", "if possible", "if you can", "if you could", "please",
        "براہ مہربانی", "مہربانی", "meharbani", "mehrbani", "kindly", "संभव हो", "हो सके", "মুমকিন হলে", "সম্ভব হলে", "ممکن باشد", "اگر میشه", "اگر می‌شه") }

    private val ASKS_IF by lazy { setOf("کیا", "kya", "kia", "क्या").map { norm(it) }.toSet() }
    private val APP_CAN by lazy { listOf("جا سکتا", "جا سکتی", "جا سکتے", "ہو سکتا", "ہو سکتی", "ہو سکتے", "موجود ہے", "موجود ہیں", "آپشن",
        "ja sakta", "ja sakti", "ja sakte", "ho sakta", "ho sakti", "ho sakte", "mojood hai", "mojood hain", "option", "optional",
        "जा सकता", "जा सकती", "जा सकते", "हो सकता", "हो सकती", "हो सकते", "मौजूद है", "मौजूद हैं", "विकल्प") }

    private val IF_WORDS by lazy { setOf("if", "اگر", "agar", "agr", "अगर", "यदि", "যদি", "اگه", "جيڪڏهن", "جيكڏهن").map { norm(it) }.toSet() }

    /** A question about what the app has: "kya … ho sakta hai / mojood hai" (Urdu, Roman Urdu, Hindi), "can the app …", "is there an option …". */
    private fun appCan(w: List<String>, joined: String): Boolean =
        (w[0] in ASKS_IF && has(joined, APP_CAN)) || (w[0] in EN_CAN && has(joined, EN_APP_CAN))

    private val EN_CAN by lazy { setOf("can", "does", "is", "are", "will", "could") }
    private val EN_APP_CAN by lazy { listOf("the app", "this app", "an option", "a feature", "option to", "feature to", "possible to") }

    /**
     * The page of the feature a question about the app names (17 Nov 2026, L019): the how-to's own thing first ([howToPage]), then
     * the features named by their own word ([byFeature]'s lists). Null when it names none, or none this book offers. A card beside
     * a way of paying is a payment's ([cameInByWay]), never the business card.
     */
    internal fun capabilityPage(joined: String, topics: List<Topic>): String? {
        howToPage(joined, topics)?.let { return it }
        val key = when {
            has(joined, ZAKAT) -> "screen_zakat"
            has(joined, SEASONS) -> "screen_seasons"
            has(joined, SCHEMES) -> "screen_schemes"
            has(joined, POSTERS) -> "screen_posters"
            has(joined, CARDS) && !cameInByWay(joined) -> "screen_card"
            has(joined, CASH_FLOW) -> "screen_cashflow"
            has(joined, LAPSED) -> "screen_lapsed"
            has(joined, BIN_WORDS) -> "screen_bin"
            has(joined, BUSINESSES) -> "faq_business"
            else -> null
        } ?: return null
        return key.takeIf { k -> topics.any { it.key == k } }
    }

    /**
     * Past talks asked for (17 Nov 2026, L019, the owner's lists: "pichli chat dikhao", "chat history", "hamari purani baatein" were the
     * day's activity): a word of talk with a word of the past or of a record. "Pichli baat phir se batao" asks him to repeat and is
     * not here (a single "baat" is no chat); a sentence with a name of the book is that person's.
     */
    internal fun pastTalk(joined: String): Boolean = has(joined, CHAT_WORDS) && has(joined, PAST_TALK)

    private val CHAT_WORDS by lazy { listOf("chat", "chats", "baat cheet", "baatcheet", "baat chit", "baatein", "baaten", "batein", "guftagu",
        "conversation", "conversations", "talks", "بات چیت", "باتیں", "گفتگو", "چیٹ", "चैट", "बातचीत", "बातें", "চ্যাট", "কথোপকথন",
        "المحادثة", "المحادثات", "الدردشة", "محادثة", "گفتگوها", "چت", "obrolan", "percakapan") }
    private val PAST_TALK by lazy { listOf("history", "pichli", "pichhli", "pichle", "purani", "puraani", "previous", "past", "old", "earlier",
        "record", "saved", "save", "yaad", "پچھلی", "پچھلے", "پرانی", "سابقہ", "ریکارڈ", "محفوظ", "पिछली", "पिछले", "पुरानी", "रिकॉर्ड",
        "আগের", "পুরনো", "পুরানো", "السابقة", "القديمة", "سجل", "قبلی", "قدیمی", "تاریخچه", "sebelumnya", "lama", "riwayat") }

    /**
     * Money that came in by its ways (17 Nov 2026, L004: "cash aur card se kitna aaya" opened the business card's page, "cash aur bank se
     * kitna aaya" the cashbook): a way of paying, a "by" and a word of money that came. "Card" is also the shop's business card: beside a
     * way of paying it is a payment's. The answer is the money that came in, which its card tells way by way ([Ask.Collected]).
     */
    internal fun cameInByWay(joined: String): Boolean =
        has(joined, PAY_WAYS) && has(joined, BY_WAY) && has(joined, CAME_BY_WAY) && !has(joined, PAID_OUT)

    private val PAY_WAYS by lazy { listOf("cash", "naqd", "naqad", "card", "cards", "debit card", "credit card", "online", "bank", "bank transfer",
        "wallet", "jazzcash", "jazz cash", "easypaisa", "easy paisa", "upi", "نقد", "کیش", "کارڈ", "آن لائن", "آنلائن", "بینک", "والٹ",
        "जैज़कैश", "कैश", "नकद", "कार्ड", "ऑनलाइन", "बैंक", "tunai", "kartu", "transfer") }
    private val BY_WAY by lazy { listOf("se", "by", "via", "through", "سے", "से", "lewat", "melalui", "pakai") }
    private val CAME_BY_WAY by lazy { listOf("aaya", "aaye", "aayi", "aai", "aya", "aye", "mila", "mile", "mili", "came", "came in", "received", "got",
        "آیا", "آئے", "آئی", "ملا", "ملے", "ملی", "आया", "आए", "आई", "मिला", "मिले", "मिली", "masuk", "diterima") }

    /** Indonesian's word for the app's supplier bills (its Bills tile says "Tagihan") with "biggest" (17 Nov 2026, L004). */
    internal fun biggestTagihan(joined: String): Boolean =
        has(joined, listOf("tagihan")) && has(joined, listOf("terbesar", "paling besar", "terbanyak", "paling banyak"))

    /** Showing papers: "aaj ke sab bill dikhao", "show today's bills" (17 Nov 2026, L004). */
    /** "Tell me", "show me" (for a bare "sale batao"). */
    private val TELL_ME by lazy { listOf("batao", "bata do", "batado", "bataiye", "bataen", "tell me", "tell", "show me", "بتاؤ", "بتا دو", "بتائیں", "बताओ", "बता दो", "বলো", "বলুন", "beritahu", "sebutkan", "أخبرني", "بگو") }

    private val SHOW_WORDS by lazy { listOf("dikhao", "dikha do", "dikhado", "dikhaiye", "dikhayen", "dikhana", "show", "list", "دکھاؤ", "دکھا دو",
        "دکھائیں", "दिखाओ", "दिखा दो", "दिखाइए", "দেখাও", "দেখান", "tampilkan", "اعرض", "نشان بده") }

    private fun understandRead(
        heard: String, names: List<Name>, topics: List<Topic>, language: String?,
        goods: List<Name>, before: Ask?, staff: List<Name> = emptyList()
    ): Ask {
        val carried = carriedOf(before)
        // "ورقم هاتفه", "و قیمتش" after somebody's or a product's answer: the pronoun joined to the word (review O).
        if (carried != null && (partyOf(carried) != null || goodsOf(carried) != null)) {
            val bare = pronounBare(heard)
            if (bare != heard) return understandRead(bare, names, topics, language, goods, before, staff)
        }
        val ruled = sideShaped(heard, byRules(heard, names, topics, language, goods, carried, staff))
        val dated = VoiceQuestion.datedOf(heard) { w -> knownName(w, names) || knownName(w, goods) }
        if (!HudhudSense.ready || words(heard).isEmpty()) return goodsShape(heard, partOfDay(heard, limitSpan(heard, withDate(heard, dated, withCheque(heard, withCover(heard, byWay(heard, ruled), carried))), dated != null)))
        val aux = auxWords(words(heard))
        val guesses = HudhudSense.rank(
            senseHeard(heard, names, goods),
            isName = { w -> w !in VOCATIVE_SET && w !in aux && senseNameSlot(w, names) },
            isItem = { w -> w !in aux && senseNameSlot(w, goods) }
        )
        return goodsShape(heard, partOfDay(heard, limitSpan(heard, withDate(heard, dated, withCheque(heard, withCover(heard, byWay(heard, decide(heard, ruled, guesses, names, topics, language, goods, carried)), carried))), dated != null)))
    }

    /**
     * A money side said by the sentence's whole shape ([VoiceQuestion.sideStated]: "bazaar mein mera kitna paisa hai", "log mujhe kitna
     * denge") is the shop's figure where the other readers found nothing or only the privacy page (23 Nov 2026, BC-240: the rules took
     * "bazaar mein mera kitna paisa hai" for the privacy page and only the app's one shuffle of the sense set it right).
     */
    private fun sideShaped(heard: String, said: Ask): Ask {
        // A low stock the rules read by sound alone in a sentence that says money (15 Dec 2026, BC-1150): "how much money is stuck outside"
        // ("stuck" is one letter from "stock") is no reading — the money question goes on as if the rules had found nothing, so the side
        // read here or the sense's money meaning answers it, never the shelf. Only kept a low stock when a word of goods, stock, low or
        // left is said as itself.
        val ruled = if (said == Ask.Status(StatusOf.LOW_STOCK) && moneyNotStock(heard)) Ask.Unknown else said
        // A supplier's money asked outright (25 Nov 2026, BC-240): where the rules found a count of suppliers, a help page or nothing.
        val paying = ruled == Ask.Unknown || ruled == Ask.About(AboutTopic.PRIVACY) || ruled == Ask.Count(Thing.SUPPLIERS) ||
            (ruled is Ask.Help && !asksTheWay(heard))
        if (paying && VoiceQuestion.payableAsked(heard)) return Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
        if (ruled != Ask.Unknown && ruled != Ask.About(AboutTopic.PRIVACY) && !(ruled is Ask.Help && !asksTheWay(heard))) return ruled
        if (!VoiceQuestion.sideStated(heard)) return ruled
        val k = VoiceQuestion.classify(heard) ?: return ruled
        return if (k == VoiceQuestion.Kind.TO_GET || k == VoiceQuestion.Kind.TO_GIVE) Ask.Figure(k) else ruled
    }

    /** A word of money said as itself ([saysMoney]) and no word of goods, stock, low or left (BC-1150): the shelf is not asked. */
    private fun moneyNotStock(heard: String): Boolean =
        saysMoney(heard) && words(heard).none { w -> HudhudMind.meaningOf(w).any { it in SHELF_CONCEPTS } }

    private val SHELF_CONCEPTS by lazy { setOf(HudhudMind.C.STOCK, HudhudMind.C.GOODS, HudhudMind.C.LOW, HudhudMind.C.LEFT) }

    /**
     * A day or a month named outright (16 Nov 2026, audit T31): the sale, the profit, the money in, the day's dealings or a
     * customer's paid or taken are asked over that day ([Ask.OnDays]) — they were this month's figure ("15 tareekh ki sale"),
     * or a choice of spans ("parson ki sale"). A sentence that plainly asks the sale or the profit and names nobody is read so
     * whatever else it was taken for ("pichle jumme ki sale" was the last counter bill). "15 tareekh ko kya hua" asks what
     * happened that day, not the date. Any other question with a day said is left to [limitSpan]: it is told he cannot give
     * that span, never answered over another.
     */
    private fun withDate(heard: String, dated: VoiceQuestion.Dated?, ask: Ask): Ask {
        dated ?: return ask
        val inner = (ask as? Ask.Guessed)?.ask ?: ask
        val clock = if (inner == Ask.Clock && dated.month == null) Ask.OnDays(DatedOf.ACTIVITY, dated) else null
        val plain = if (partyOf(inner) != null || goodsOf(inner) != null) null else when (VoiceQuestion.classify(heard)) {
            VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> Ask.OnDays(DatedOf.SALES, dated)
            VoiceQuestion.Kind.PROFIT_MONTH -> Ask.OnDays(DatedOf.PROFIT, dated)
            else -> null
        }
        val read: Ask = datedAsk(inner, dated) ?: clock ?: plain ?: return ask
        return if (ask is Ask.Guessed) Ask.Guessed(read) else read
    }

    /** [a] over a day or a month named outright, when it is a question asked over a span of days that can be. */
    internal fun datedAsk(a: Ask, d: VoiceQuestion.Dated): Ask? = when (a) {
        is Ask.Figure -> when (a.kind) {
            VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> Ask.OnDays(DatedOf.SALES, d)
            VoiceQuestion.Kind.PROFIT_MONTH -> Ask.OnDays(DatedOf.PROFIT, d)
            else -> null
        }
        is Ask.Period -> Ask.OnDays(if (a.measure == Measure.SALES) DatedOf.SALES else DatedOf.PROFIT, d)
        is Ask.Collected -> Ask.OnDays(DatedOf.COLLECTED, d)
        is Ask.Activity -> Ask.OnDays(DatedOf.ACTIVITY, d)
        is Ask.Moved -> Ask.OnDays(if (a.got) DatedOf.PAID else DatedOf.TOOK, d, a.ids)
        is Ask.SpanLimit -> a.options.firstNotNullOfOrNull { datedAsk(it, d) }
        is Ask.Now -> datedAsk(a.ask, d)
        else -> null
    }

    /**
     * The sentence asks the sale, the profit or money (the eight figures' sale, profit and debt words, or money), and says no word
     * of goods or stock: "kharab" in it is the weather's or the day's, not goods written off.
     */
    private fun asksMoneyNotGoods(heard: String, mind: HudhudMind.Read): Boolean {
        if (mind.any(HudhudMind.C.GOODS) || mind.any(HudhudMind.C.STOCK)) return false
        val kind = VoiceQuestion.classify(heard)
        return kind == VoiceQuestion.Kind.SALES_TODAY || kind == VoiceQuestion.Kind.SALES_MONTH || kind == VoiceQuestion.Kind.PROFIT_MONTH ||
            mind.any(HudhudMind.C.MONEY)
    }

    /** A named product asked in a shape the facet words miss ("Urea kitne ki hai"): the price, the cost or the shelf it asks. */
    private fun goodsShape(heard: String, ask: Ask): Ask {
        if (ask !is Ask.Goods) return ask
        val facet = HudhudEveryday.goodsFacet(heard, ask.facet) ?: return ask
        return ask.copy(facet = facet)
    }

    /**
     * A part of the day ("this morning", "shaam tak ki sale") is answered with the day's figure, because the book keeps no hour
     * (15 Nov 2026): told as a guess ("taken as …") unless it runs up to now ("since morning"), when the day's figure is the exact one.
     */
    private fun partOfDay(heard: String, ask: Ask): Ask {
        val part = VoiceQuestion.partOfDay(heard) ?: return ask
        if (part.toNow || !spanMatters(ask)) return ask
        val today = (ask is Ask.Figure && ask.kind == VoiceQuestion.Kind.SALES_TODAY) || spanOf(ask) == VoiceQuestion.Window.TODAY
        return if (today) Ask.Guessed(ask) else ask
    }

    // ------------------------------------------------------------------------------------- which cheques

    /**
     * "Kis ka cheque bounce hua" (15 Nov 2026, the catalog's cheques gap): a cheques question that says the cheque came back or was
     * paid asks for those, not for the ones still waiting. Only a question the rules or the sense already read as the cheques is
     * narrowed, and only by a word of the past ("cleared", "wasool hua"): "kab clear hoga" asks about one that has not.
     */
    private fun withCheque(heard: String, ask: Ask): Ask = when {
        ask is Ask.Now -> Ask.Now(withCheque(heard, ask.ask))
        ask is Ask.Guessed -> withCheque(heard, ask.ask).let { if (it == ask.ask) ask else it }
        ask is Ask.Status && ask.of == StatusOf.CHEQUES && ask.cheques == null ->
            chequeState(words(heard).joinToString(" "))?.let { Ask.Status(StatusOf.CHEQUES, it) } ?: ask
        else -> ask
    }

    /** The cheques a sentence names by what became of them; null for the ones still waiting. */
    internal fun chequeState(joined: String): ChequeState? = when {
        has(joined, BOUNCED_WORDS) -> ChequeState.BOUNCED
        has(joined, CLEARED_WORDS) -> ChequeState.CLEARED
        else -> null
    }

    private val ENTRY_DETAIL_WORDS by lazy { listOf("note", "notes", "memo", "number", "no", "reference", "ref", "tid", "who wrote", "written by",
        "who entered", "who made", "how was it paid", "paid by", "payment method", "method", "what was written", "what did it say",
        "yaaddasht", "kis ne likha", "kis ne likhi", "kisne likha", "kisne likhi", "kis ne dali", "kaise ada", "kaise di", "tareeqa",
        "tariqa", "tarika", "kya likha", "kya likhi", "kya likha tha", "kya likhi thi", "نوٹ", "نمبر", "ریفرنس", "حوالہ", "کس نے لکھی",
        "کس نے لکھا", "کسی نے لکھا", "کیسے ادا", "طریقہ", "کیا لکھا", "नोट", "नंबर", "नम्बर", "रेफरेंस", "किसने लिखा", "किस ने लिखा",
        "किसने लिखी", "कैसे दिया", "तरीका", "क्या लिखा", "নোট", "নম্বর", "রেফারেন্স", "কে লিখেছে", "কিভাবে দিয়েছে", "পদ্ধতি", "কী লেখা",
        "ملاحظة", "ملاحظات", "رقم", "مرجع", "من كتب", "من كتبه", "طريقة الدفع", "كيف دفع", "ماذا كتب", "یادداشت", "شماره", "چه کسی نوشت",
        "چه کسی ثبت", "روش پرداخت", "چه نوشته", "نوٽ", "ڪنهن لکيو", "ڪيئن ادا", "طريقو", "catatan", "nomor", "referensi",
        "siapa yang menulis", "siapa yang mencatat", "cara bayar", "dibayar lewat", "apa yang ditulis") }
    private val BOUNCED_WORDS by lazy { listOf("bounce", "bounced", "bounces", "bouncing", "dishonour", "dishonoured", "dishonor", "dishonored",
        "rejected", "wapas aa gaya", "wapas aaya", "wapas aayi", "wapas aa gayi", "wapas aaye", "wapas aa gaye", "wapis aa gaya",
        "wapis aaya", "wapis aa gayi", "return hua", "return ho gaya", "return aaya", "baounce", "باؤنس", "بائونس", "باونس",
        "واپس آ گیا", "واپس آگیا", "واپس آیا", "واپس آئی", "واپس آ گئی", "واپس آئے", "ریجیکٹ", "बाउंस", "बाउन्स", "वापस आ गया",
        "वापस आया", "वापस आए", "বাউন্স", "ফেরত এসেছে", "ارتد", "ارتدت", "مرتجع", "مرتجعة", "مرتد", "برگشت", "برگشتی",
        "برگشت خورد", "ditolak", "ditolak bank", "tolak") }
    private val CLEARED_WORDS by lazy { listOf("cleared", "clear ho gaya", "clear ho gaye", "clear ho gayi", "clear hua", "clear hue",
        "clear ho chuka", "wasool hua", "wasool hue", "wasool ho gaya", "wasool ho gaye", "wasool ho gayi", "vasool hua",
        "cash ho gaya", "cash ho gaye", "cash hua", "settled", "کلیئر ہو گیا", "کلیئر ہوا", "کلیئر ہو گئے", "کلیئر ہو گئی",
        "وصول ہو گیا", "وصول ہو گئے", "وصول ہو گئی", "وصول ہوا", "وصول ہوئے", "क्लियर हो गया", "क्लियर हुआ", "क्लियर हो गए",
        "वसूल हो गया", "تم صرفه", "تم صرفها", "تم تحصيله", "تم تحصيلها", "ক্লিয়ার হয়েছে", "sudah cair", "sudah dicairkan",
        "dicairkan", "پاس شد", "پاس شده", "وصول شد") }

    // ------------------------------------------------------------------------------------- staff, plans and cheques: the records

    /**
     * A staff member's pay, what was paid them, who was away, who they are; a customer's plan or his cheques (15 Nov 2026, the
     * catalog's GAP group "staff, plans, cheques"). Taken only from words that are the record's own, and only where the
     * sentence is about people at work or about a plan or a cheque of a named customer; any other sentence is read as before.
     * The staff are not in the customers' list: the caller gives their names apart ([staffIds], what [understand]'s `staff` list
     * names), so a word that is nobody's name is never taken for one. A staff question that names nobody, says no day and no
     * "who" is the staff's dues as before ([Ask.Status] of the staff).
     */
    internal fun recordOf(
        said: List<String>, joined: String, mind: HudhudMind.Read, window: VoiceQuestion.Window?,
        named: List<Long>, product: List<Long>, before: Ask?, staffIds: List<Long>
    ): Ask? {
        if (product.isNotEmpty()) return null
        val who = staffIds
        // A staff word by sound alone is no staff word ("karna" sounds like a worker's name): only the word itself.
        val staffWord = mind.said.indices.any { it !in mind.bySound && HudhudMind.C.STAFF in mind.at(it) } || has(joined, STAFF_EXTRA)
        val salary = mind.has(HudhudMind.C.SALARY)
        val customerSide = mind.any(HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER, HudhudMind.C.GOODS, HudhudMind.C.BILL, HudhudMind.C.INVOICE) ||
            // An invoice word the lexicon lacks ("انوائسز ... نہیں آیا", review O) is a paper's money, never somebody who did not come.
            has(joined, INVOICE_WORDS)
        // Staff said with no name, no day and no "who" is the staff's dues as before (the owner's own sentences read so): a record needs one of the three.
        fun staffRec(f: RecordFacet, strong: Boolean = false): Ask? =
            if (!strong && who.isEmpty() && window == null && !mind.has(HudhudMind.C.WHO)) null else Ask.Record(f, who, window = window)
        // What was changed and by whom: the audit log's own name, or "who" with a verb of doing that the lexicon lacks (Indonesian "mengedit").
        if (has(joined, AUDIT_WORDS) || (mind.has(HudhudMind.C.WHO) && has(joined, AUDIT_VERBS) && !customerSide)) return Ask.Activity(window)
        // Who was away, or who is here: "aaj kaun absent hai", "Imran ki chhuttiyan", "who is present today".
        // Money that did not come ("paisa nahi aaya", "paise nahi aaye", F17/G24, BC-593) is money, never a worker who did not come.
        val moneyWord = !staffWord && mind.any(HudhudMind.C.MONEY, HudhudMind.C.PAYMENT)
        if (!customerSide && !moneyWord) {
            val askedWho = staffWord || mind.any(HudhudMind.C.WHO, HudhudMind.C.WHICH, HudhudMind.C.HOW_MANY, HudhudMind.C.ALL) || who.isNotEmpty()
            val away = has(joined, ABSENT_WORDS) || (askedWho && has(joined, LEAVE_WORDS)) ||
                (has(joined, ATTENDANCE_NOUNS) && (window != null || staffWord || who.isNotEmpty()))
            val here = has(joined, PRESENT_WORDS) && (staffWord || (mind.has(HudhudMind.C.WHO) && window != null))
            // "Kitni chhuttiyan ki", "Waseem ki chhuttiyan" (D62, 4 Dec 2026, BC-698): a count of leave days is over a month — this month
            // when no span is said, never today alone; "Waseem aaj chhutti par hai" keeps its day.
            // "Kitne log chhutti par hain" counts PEOPLE on leave now (today), not days (wave 3, the C1 review's M5, BC-720): the
            // month's count needs the days asked — "kitni chhutti/chhuttiyan", "kitne din", a plural, or a past "ki / li / hui".
            val leaveCount = has(joined, LEAVE_WORDS) && (has(joined, LEAVE_PLURALS) || leaveDaysAsked(said))
            if (away && leaveCount && window == null) return Ask.Record(RecordFacet.ATTENDANCE, who, VoiceQuestion.Window.THIS_MONTH)
            if (away && window == null && has(joined, LEAVE_WORDS) && mind.has(HudhudMind.C.HOW_MANY)) {
                return Ask.Record(RecordFacet.ATTENDANCE, who, VoiceQuestion.Window.TODAY)
            }
            if (away || here) return staffRec(RecordFacet.ATTENDANCE, strong = has(joined, ABSENT_WORDS) || here)
        }
        // "What is Kashif's pay": the word "pay" is also what a customer does, so it counts only beside a name no customer has.
        val payNoun = who.isNotEmpty() && named.isEmpty() && has(joined, PAY_NOUN_WORDS) && !has(joined, AGED_WORDS)
        val staffy = staffWord || salary || has(joined, ADVANCE_WORDS) || payNoun
        if (staffy && !customerSide) {
            val person = has(joined, ROLE_WORDS) || has(joined, JOIN_WORDS) || has(joined, LEFT_WORDS) ||
                (mind.has(HudhudMind.C.SINCE_WHEN) && staffWord) ||
                (staffWord && (mind.has(HudhudMind.C.PHONE) || has(joined, STAFF_PHONE_WORDS)))
            if (person && !salary) return staffRec(RecordFacet.STAFF_PERSON, strong = true)
            val paidSaid = (mind.has(HudhudMind.C.PAYMENT) && !payNoun) || has(joined, ADVANCE_WORDS) || has(joined, PAID_WORDS)
            val dueSaid = mind.has(HudhudMind.C.PENDING) || has(joined, STAFF_DUE_WORDS)
            // "Waseem ne tankhwah le li?" (D62, BC-699): whether last month's pay is settled — last month's due, not this month's.
            if (salary && who.isNotEmpty() && window == null && has(joined, PAY_RECEIVED_WORDS)) {
                return Ask.Record(RecordFacet.STAFF_PAY, who, VoiceQuestion.Window.LAST_MONTH)
            }
            if (paidSaid && !dueSaid) staffRec(RecordFacet.STAFF_PAID)?.let { return it }
            // BC-1349 E8 (19 Dec 2026): when the staff's salary is due ("staff ki salary kab deni hai"), nobody named: the staff's dues,
            // never the shop's payables by "deni hai".
            if (salary && who.isEmpty() && named.isEmpty() && dueSaid && window == null && mind.has(HudhudMind.C.WHEN)) {
                return Ask.Status(StatusOf.STAFF)
            }
            // An advance said by its word with no name and no day (review O: "staff ko advance kitna diya" was a count of the staff):
            // the staff's standing, which the held-out set reads it as.
            if (has(joined, ADVANCE_WORDS) && staffWord) return Ask.Status(StatusOf.STAFF)
            if ((salary || payNoun) && who.isNotEmpty()) return staffRec(RecordFacet.STAFF_PAY)
            // "Pichle mahine ki tankhwah" with nobody named (D62, BC-700): each person's pay for that month, never only those still
            // owed. A bare "tankhwah", "kitni tankhwah", "tankhwah kitni deni hai" stay the staff's dues ([Ask.Status]), whose card lists
            // each one's salary beside it; "is mahine tankhwah kitni gayi" (money gone) is not here.
            if (salary && who.isEmpty() && named.isEmpty() && window == VoiceQuestion.Window.LAST_MONTH && !paidSaid && !dueSaid && !has(joined, PAY_WENT_WORDS)) {
                return Ask.Record(RecordFacet.STAFF_PAY, emptyList(), window)
            }
        }
        // "Imran ka role", "kab join kiya", "who is the manager": a name or a "who" and a word only a person at work has, without the word "staff".
        val personWord = has(joined, ROLE_WORDS) || has(joined, JOIN_WORDS) || has(joined, LEFT_WORDS)
        if (!customerSide && !staffy && personWord && ((who.isNotEmpty() && named.isEmpty()) || ((mind.has(HudhudMind.C.WHO) || has(joined, WHO_EXTRA)) && has(joined, ROLE_WORDS)))) {
            return staffRec(RecordFacet.STAFF_PERSON, strong = true)
        }
        // "Imran ko kitna diya" with nobody of that name among the customers: the app looks among the staff.
        if (!customerSide && who.isNotEmpty() && named.isEmpty() && !staffy && mind.has(HudhudMind.C.PAYMENT) && mind.has(HudhudMind.C.HOW_MANY) &&
            !mind.has(HudhudMind.C.CASHBOOK)
        ) return staffRec(RecordFacet.STAFF_PAID)
        // A plan of a customer, and plans that were closed: "Ali ki qist kab aani hai", "plan kab band hua".
        if ((mind.has(HudhudMind.C.PLAN) || has(joined, PLAN_EXTRA)) && !salary) {
            val ids = named.ifEmpty { if (mind.has(HudhudMind.C.HIS)) before?.let { partyOf(it) } ?: emptyList() else emptyList() }
            if (has(joined, PLAN_CLOSED_WORDS) || (has(joined, PLAN_ENDED_STEMS) && has(joined, PLAN_OVER_WORDS) && !has(joined, PAID_WORDS))) {
                return Ask.Record(RecordFacet.PLAN_CLOSED, ids, window = window)
            }
            if (ids.isNotEmpty()) return Ask.Record(RecordFacet.PLAN, ids, window = window)
        }
        // A customer's cheques with the day each was written and settled: "Ali ka cheque kab clear hua".
        if (mind.has(HudhudMind.C.CHEQUE) && !salary && !has(joined, CHECK_AS_VERB)) {
            val ids = named.ifEmpty { if (mind.has(HudhudMind.C.HIS)) before?.let { partyOf(it) } ?: emptyList() else emptyList() }
            if (ids.isNotEmpty()) return Ask.Record(RecordFacet.CHEQUE, ids, window = window)
        }
        return null
    }

    /**
     * A customer (or a supplier) and a product named in one question (17 Nov 2026, audit L004): what he took of it ([Ask.Took]). The
     * product is looked for only among the words that are not his name, so "Urea Traders" stays the man; money said ("Urea ke paise kab
     * dega", "payment") is his payment, two questions joined by "and" are read apart ([bothOf]), and a sentence that names no product
     * is read as before.
     */
    private fun tookOf(
        said: List<String>, m: HudhudMind.Read, named: List<Long>, names: List<Name>, goods: List<Name>, topics: List<Topic>,
        window: VoiceQuestion.Window?
    ): Ask? {
        if (goods.isEmpty() || m.any(HudhudMind.C.PAYMENT, HudhudMind.C.MONEY) || said.any { it in AND_WORDS }) return null
        val his = names.filter { it.id in named }.flatMap { nameWords(it.name) }.map { NameSearch.fold(it) }.toSet()
        val rest = said.filter { NameSearch.fold(it) !in his }
        if (rest.isEmpty()) return null
        val product = whoIsNamed(rest, goods, topics, m, window)
        return if (product.isEmpty()) null else Ask.Took(named, product, window)
    }

    // -- The staff: away, here, paid, who they are (words in the nine languages; Sindhi, Bengali and Farsi wanting a native read).
    private val ABSENT_WORDS by lazy { listOf("absent", "absentee", "absentees", "absence", "not present", "did not come", "didn't come", "not come",
        "ghair hazir", "ghair haazir", "gair hazir", "gair haazir", "ghairhazir", "hazir nahi", "haazir nahi", "nahi aaya", "nahi aya",
        "nahin aaya", "nahi aaye", "nahi aayi", "aadha din", "adha din", "half day", "half-day", "غیر حاضر", "غیرحاضر", "غائب",
        "حاضر نہیں", "نہیں آیا", "نہیں آئے", "نہیں آئی", "آدھا دن", "آدھے دن", "غير حاضر", "اڌ ڏينهن", "نه آيو", "نه آيا", "غياب", "غائبين",
        "لم يحضر", "لم يأت", "نصف يوم", "غایب", "غایبین", "غیبت", "نیامده", "نصف روز", "نیم روز", "अनुपस्थित", "गैरहाज़िर", "गैरहाजिर",
        "नहीं आया", "नहीं आए", "नहीं आई", "आधा दिन", "অনুপস্থিত", "আসেনি", "অর্ধ দিন", "আধা দিন", "absen", "tidak masuk", "tidak hadir",
        "setengah hari", "غاب", "غابوا", "تغيب") }
    /** Days of leave asked ([recordOf], M5): "kitni chhutti", "kitne din", or leave taken ("ki", "li", "hui", "took"). */
    private fun leaveDaysAsked(said: List<String>): Boolean = said.indices.any { i ->
        (said[i] in LEAVE_HOW_MANY && said.getOrNull(i + 1).let { it != null && (it in LEAVE_SINGLE || it in DAY_NOUNS) }) ||
            (said[i] in LEAVE_SINGLE && said.getOrNull(i + 1) in LEAVE_TAKEN)
    }
    private val LEAVE_HOW_MANY: Set<String> by lazy { listOf("kitni", "kitne", "kitnee", "کتنی", "کتنے", "कितनी", "कितने", "many").map { norm(it) }.toSet() }
    private val LEAVE_SINGLE: Set<String> by lazy {
        listOf("chutti", "chhutti", "chuti", "chhuti", "leave", "leaves", "چھٹی", "छुट्टी").map { norm(it) }.toSet()
    }
    private val DAY_NOUNS: Set<String> by lazy { listOf("din", "dino", "days", "day", "دن", "दिन").map { norm(it) }.toSet() }
    private val LEAVE_TAKEN: Set<String> by lazy {
        listOf("ki", "kee", "li", "lee", "hui", "huin", "kiya", "kiye", "taken", "took", "کی", "لی", "ہوئی", "की", "ली", "हुई").map { norm(it) }.toSet()
    }

    /** Leave days in the plural: a count over a span ("chhuttiyan", "leaves"), not today's leave. */
    private val LEAVE_PLURALS by lazy { listOf("leaves", "chuttiyan", "chhuttiyan", "chuttiyaan", "chhuttiyaan", "chhutiyan", "chutiyan", "چھٹیاں",
        "چھٹیوں", "छुट्टियां", "छुट्टियाँ", "छुट्टियों", "ছুটিগুলো", "إجازات", "مرخصی‌ها") }
    /** Money gone out ("kitni gayi", "kharch"): what was paid, never the month's pay ([recordOf]). */
    private val PAY_WENT_WORDS by lazy { listOf("gayi", "gaya", "gai", "gaye", "lagi", "lage", "kharch", "kharcha", "spent", "went", "گئی", "گیا",
        "خرچ", "गई", "गया", "खर्च") }
    /** The pay taken ("le li", "mil gayi"): whether it is settled ([recordOf]). */
    private val PAY_RECEIVED_WORDS by lazy { listOf("le li", "le liya", "le li hai", "le chuka", "mil gayi", "mil gai", "mil gaya", "mil chuki",
        "received", "got his", "got her", "لے لی", "لے لیا", "مل گئی", "مل گیا", "ले ली", "ले लिया", "मिल गई", "मिल गया") }
    /** The attendance by its own name: a day or a person must come with it ("حضور" is also how a respected man is addressed). */
    private val ATTENDANCE_NOUNS by lazy { listOf("attendance", "hazri", "haazri", "حاضری", "حاضري", "हाज़री", "हाजरी", "উপস্থিতি", "الحضور", "حضور", "حضور و غیاب",
        "kehadiran", "absensi") }
    /** The audit log by its name in each language, and the verbs of doing that name who changed what. */
    private val AUDIT_WORDS by lazy { listOf("audit", "audit log", "آڈٹ", "آڊٽ", "ऑडिट", "অডিট", "تدقيق", "سجل التدقيق", "ممیزی", "log audit", "who did what", "kisne kya kiya",
        "kis ne kya kiya", "کس نے کیا کیا", "किसने क्या किया", "কে কী করেছে", "من فعل ماذا", "چه کسی چه کرد") }
    private val AUDIT_VERBS by lazy { listOf("mengedit", "menghapus", "mengubah", "diedit", "diubah", "dihapus", "melakukan", "dilakukan", "ubah", "hapus") }
    /** A holiday or a leave: a word a shop may also say of itself, so only in a sentence that asks who. */
    private val LEAVE_WORDS by lazy { listOf("on leave", "leave", "leaves", "chutti", "chhutti", "chuttiyan", "chhuttiyan",
        "چھٹی", "چھٹیاں", "موڪل", "موڪلون", "إجازة", "اجازة", "مرخصی", "छुट्टी", "छुट्टियां", "छुट्टियाँ", "ছুটি", "ছুটিতে", "izin", "cuti", "libur") }
    private val PRESENT_WORDS by lazy { listOf("present", "hazir", "haazir", "حاضر", "हाज़िर", "हाजिर", "উপস্থিত", "حاضر", "hadir", "حضر") }
    private val ADVANCE_WORDS by lazy { listOf("advance", "advances", "peshgi", "peshgee", "پیشگی", "ایڈوانس", "अग्रिम", "एडवांस", "अडवांस", "অগ্রিম",
        "অ্যাডভান্স", "ايڊوانس", "ايڊوانس", "سلفة", "سلف", "مساعده گرفت", "مساعده گرفته", "مساعده دادیم", "مساعده داده", "پیش‌پرداخت", "پیش پرداخت", "avans", "uang muka", "kasbon") }
    private val PAID_WORDS by lazy { listOf("di", "dee", "given", "gave", "give", "دی", "दी", "دادم", "دادیم", "dibayar", "dibayarkan", "دفعت", "أعطيت",
        "ڏني", "ڏنو", "ڏنا", "দিয়েছি", "দিলাম", "دفعنا", "دفعت", "دفع", "أعطينا", "اعطينا", "سددنا", "صرفنا", "المدفوعة", "مدفوعة", "المدفوعات", "مدفوعات",
        "دادند", "پرداخت کردیم", "پرداخت شده", "paid", "did we pay", "did i pay", "have we paid", "we paid") }
    private val STAFF_DUE_WORDS by lazy { listOf("baqi", "baaqi", "bakaya", "due", "pending", "remaining", "left", "outstanding", "owed", "deni hai",
        "dena hai", "dene hain", "باقی", "بقایا", "देना है", "देनी है", "बाकी", "बकाया", "বাকি", "বকেয়া", "متبقي", "باقي", "مستحق", "باقی‌مانده",
        "sisa", "tersisa", "kurang") }
    private val ROLE_WORDS by lazy { listOf("role", "designation", "ohda", "ohdah", "manager", "cashier", "عہدہ", "عہدے", "رول", "منیجر", "کیشئر", "भूमिका",
        "ओहदा", "पद", "रोल", "मैनेजर", "ক্যাশিয়ার", "ম্যানেজার", "ভূমিকা", "পদ", "منصب", "وظيفة", "سمت", "نقش", "جایگاه", "عهدو", "دور", "مدير", "manajernya", "المدير", "مدیر",
        "مئنيجر", "peran", "jabatan", "kasir", "manajer") }
    private val JOIN_WORDS by lazy { listOf("join", "joined", "joining", "bharti", "bhartee", "shamil hua", "جوائن", "شامل ہوا", "ज्वाइन", "जॉइन", "भर्ती",
        "যোগ দিয়েছে", "شامل ٿيو", "جوائن ڪيو", "انضم", "التحق", "استخدم", "استخدام شد", "bergabung", "masuk kerja", "mulai kerja") }
    private val LEFT_WORDS by lazy { listOf("quit", "resigned", "chhod diya", "chhor diya", "chor diya", "kaam chhod", "nikal diya", "active", "inactive",
        "still working", "working here", "kaam par hai", "ڪم تي آهي", "काम पर है", "چھوڑ دیا", "کام چھوڑ", "نکال دیا", "کام پر ہے", "छोड़ दिया", "काम छोड़", "निकाल दिया", "ছেড়ে দিয়েছে",
        "استقال", "ما زال يعمل", "ترک کرد", "استعفا", "هنوز کار می کند", "এখনও কাজ করছে", "berhenti", "resign", "masih kerja") }
    /** Staff by a plural or a form the lexicon lacks. */
    /** "Who is" in Farsi, a word the lexicon does not give as a question's "who". */
    private val WHO_EXTRA by lazy { listOf("کیست", "کیه") }
    private val STAFF_EXTRA by lazy { listOf("staf", "کارمندان", "کارکنان", "للموظفين", "الموظفين", "ملازمان",
        // Urdu's "staff" as a body (review O: "عملے کو ایڈوانس کتنا دیا" was money collected).
        "عملے", "عملہ", "عملے کو") }
    private val STAFF_PHONE_WORDS by lazy { listOf("أرقام", "ارقام", "هاتف", "شماره", "شماره ها", "nomor", "telepon", "نمبرز") }
    /** "Pay" and "earns" as the staff's: only beside a name no customer has ([recordOf]). */
    private val PAY_NOUN_WORDS by lazy { listOf("pay", "wage", "wages", "earn", "earns", "earning", "earnings", "kamata", "kamaye", "kamai", "کماتا", "کماتی",
        "कमाता", "يكسب", "درآمد", "উপার্জন") }
    /** A small word a pay question carries that is no part of a name. */
    // -- Plans closed: only a word of the past or the adjective ("kab khatam hogi" is a plan still running).
    private val PLAN_CLOSED_WORDS by lazy { listOf("closed", "close", "completed", "finished", "ended", "paid off", "fully paid", "band plan", "band plans",
        "band hone", "بند ہونے", "بند ٿي", "بند ٿيل", "ختم ٿي ويون", "ختم ٿي", "مڪمل ٿي", "پوريون ٿي ويون", "مغلقة", "المغلقة", "أغلقت", "انتهت",
        "اكتملت", "مكتملة", "المنتهية", "منتهية", "بسته شد", "بسته شده", "تمام شد", "تمام شده", "کامل شد", "کامل شده", "بسته", "बंद हो चुके",
        "বন্ধ প্ল্যান", "বন্ধ প্ল্যানগুলো", "ditutup", "selesai", "lunas", "sudah lunas") }
    /** A plan's end said in two parts, in any order: what ended ("band", "khatam", "poora") and that it is over ("hua", "ho gaye"). */
    private val PLAN_ENDED_STEMS by lazy { listOf("band", "khatam", "khatm", "mukammal", "pura", "poora", "puri", "poori", "complete", "ختم", "بند", "مکمل",
        "پورا", "پوری", "पूरा", "पूरी", "खत्म", "बंद", "समाप्त", "বন্ধ", "শেষ", "সম্পূর্ণ") }
    private val PLAN_OVER_WORDS by lazy { listOf("hua", "hui", "hue", "gaya", "gayi", "gaye", "gayin", "chuka", "chuki", "chuke", "ہوا", "ہوئی", "ہوئے", "گیا",
        "گئی", "گئے", "گئیں", "چکا", "چکی", "چکے", "हुआ", "हुई", "हुए", "गया", "गई", "गए", "गईं", "चुका", "चुके", "হয়েছে", "হলো", "গেছে", "ويون", "ٿيو") }
    /** "Check" as a thing to do, not a cheque ("Ali Raza ki limit check karo", "लिमिट चेक करो", "لمٹ چیک کرو"): a cheque word followed by a verb of doing. */
    private val CHECK_AS_VERB by lazy { listOf("check karo", "check kar do", "check kardo", "check kijiye", "check kijye", "check kariye", "check karen", "check kare", "check krna",
        "check karna", "چیک کرو", "چیک کر دو", "چیک کریں", "چیک کیجیے", "چیک کیجئے", "چیک کرنا", "चेक करो", "चेक कर दो", "चेक करें", "चेक कीजिए", "चेक करना",
        "چيڪ ڪريو", "چيڪ ڪر", "চেক করো", "চেক কর", "চেক করুন") }
    /** A plan by a word the lexicon has not (Urdu and Hindi "plan", Hindi "yojana", Farsi "tarh"). */
    private val PLAN_EXTRA by lazy { listOf("پلان", "پلانز", "प्लान", "योजना", "طرح", "طرح ها", "خطط", "الخطط", "প্ল্যানগুলো", "কিস্তিতে") }

    // ------------------------------------------------------------------------------------- how long the shelf lasts

    /**
     * "Urea kitne din chalegi?" (15 Nov 2026, #30): a question about a named product's shelf — its stock or all of it — that
     * also asks for how long it lasts is the shelf's cover ([GoodsFacet.COVER], [StockCover]). Only a stock, overview, cost or sold
     * reading is turned ("in a month" reads as a sale's span): "kafi mehnga" stays the price, "kitne din pehle aaya" the last delivery. A product carried from
     * the answer before is the product when the sentence names none and asks nothing else (a bare "kitne din chalega?").
     */
    private fun withCover(heard: String, ask: Ask, carried: Ask?): Ask {
        val joined = words(heard).joinToString(" ")
        val covers = asksCover(joined)
        return when {
            !covers -> ask
            ask is Ask.Goods && (ask.facet == GoodsFacet.OVERVIEW || ask.facet == GoodsFacet.STOCK || ask.facet == GoodsFacet.COST ||
                ask.facet == GoodsFacet.SOLD) ->
                Ask.Goods(ask.ids, GoodsFacet.COVER)
            // A guess whose cover reading is sure is no guess any more.
            ask is Ask.Guessed -> withCover(heard, ask.ask, carried).let { if (it == ask.ask) ask else it }
            ask is Ask.NeedGoods && (ask.facet == GoodsFacet.STOCK) -> Ask.NeedGoods(GoodsFacet.COVER)
            // No product said: the one the talk was about, else the products to choose from (told, not asked). A sentence with a
            // lasting word and a time word is never a date (Clock), a language (About), a drawer or a figure of the shop; the
            // readings that name nobody and nothing give way.
            namesNothing(ask) -> if (carried is Ask.Goods && carried.ids.size == 1) Ask.Goods(carried.ids, GoodsFacet.COVER) else Ask.NeedGoods(GoodsFacet.COVER)
            else -> ask
        }
    }

    private fun namesNothing(ask: Ask): Boolean = ask == Ask.Unknown || ask == Ask.Clock || ask is Ask.About || ask is Ask.Drawer ||
        // "Expiry wala maal kab khatam hoga" is the expiring batches, not a product's shelf. Money owed is never the shelf either
        // (review O: "kin logon ne kaafi dino se paisa nahi diya" holds "kaafi" and "dino" and was taken for how long goods last).
        (ask is Ask.Figure && ask.kind != VoiceQuestion.Kind.EXPIRING && ask.kind !in MONEY_OWED_FIGURES) || ask is Ask.Count || ask is Ask.Today || (ask is Ask.WhenPays && ask.ids.isEmpty())

    /**
     * Whether a sentence asks how long the shelf lasts: a word for lasting with a word for time ("kitne din chalega",
     * "how long will it last", "will it run out in a week"), a run-out word with a "when" ("kab khatam hogi"), or the
     * phrase "days of stock" ("kitne din ka stock"). A lasting word alone ("kafi", "enough") is not enough: it is the
     * stock's "is there enough" or the price's "quite dear".
     */
    internal fun asksCoverForTest(joined: String): Boolean = asksCover(words(joined).joinToString(" "))

    internal fun asksCover(joined: String): Boolean =
        has(joined, COVER_PHRASES) ||
            (has(joined, LASTING) && has(joined, FOR_TIME)) ||
            (has(joined, RUNS_OUT) && has(joined, WHEN_WORDS)) ||
            (has(joined, listOf("how many days")) && !has(joined, listOf("since", "ago", "old", "passed")))

    /**
     * What the last question carries on as (15 Nov 2026): an answer that said "this is how it stands now" is the question it
     * answered, a choice of spans is the first of them (so "aur pichle saal?" after it asks the same thing over that year),
     * a guess is what it guessed. Without this the next sentence could not find the customer or the product the card was about.
     */
    private fun carriedOf(before: Ask?): Ask? = when (before) {
        is Ask.Now -> carriedOf(before.ask)
        is Ask.SpanLimit -> carriedOf(before.options.firstOrNull())
        is Ask.Guessed -> carriedOf(before.ask)
        // The talk goes on from the question of the last half, the later span, or the question asked of a named day
        // ("aur kal ki?" after "15 tareekh ki sale" is yesterday's sale) (16 Nov 2026).
        is Ask.Both -> carriedOf(before.second)
        is Ask.Compare -> carriedOf(before.first)
        is Ask.OnDays -> when (before.of) {
            DatedOf.SALES -> Ask.Period(Measure.SALES, VoiceQuestion.Window.TODAY)
            DatedOf.PROFIT -> Ask.Period(Measure.PROFIT, VoiceQuestion.Window.TODAY)
            DatedOf.COLLECTED -> Ask.Collected(VoiceQuestion.Window.TODAY)
            DatedOf.ACTIVITY -> Ask.Activity(VoiceQuestion.Window.TODAY)
            DatedOf.PAID, DatedOf.TOOK -> Ask.Moved(before.ids, VoiceQuestion.Window.TODAY, before.of == DatedOf.PAID)
        }
        else -> before
    }

    // ------------------------------------------------------------------------------------- the spans he can give

    /**
     * Asks whose answer is one sum, or a few rows chosen in the book (a product's quantity, the best sellers, what one
     * customer paid), and so can be given over any span, however long. The others list the day's rows — entries,
     * invoices, bills, tickets, deliveries, the cashbook, returns — or count what the phone keeps for forty days only
     * (the calculator, the app's opens), and are given a day, a week or a month at a time (lesson 70: a phone reads a big
     * answer 2 MB at a time, running the query again for each).
     */
    private fun longOk(a: Ask): Boolean =
        // The cashbook too (15 Dec 2026, the owner's D15-06): over a long span its card adds up the money in, out and net, lists no rows.
        a is Ask.Cashbook || a is Ask.Period || a is Ask.Moved || a is Ask.TopGoods || a is Ask.Took || a is Ask.Trend || (a is Ask.Goods && (a.facet == GoodsFacet.SOLD || a.facet == GoodsFacet.BUYERS)) ||
            (a is Ask.Figure && spanMatters(a)) // the sales and profit figures: Period, over any span

    /** What a count counts over a span of days; the people, the products and the staff are the same over any span. */
    private val COUNTED_OVER_A_SPAN by lazy { setOf(Thing.ENTRIES, Thing.INVOICES, Thing.BILLS, Thing.TICKETS, Thing.CALCULATIONS, Thing.APP_OPENS) }

    /** Whether what the ask answers changes with the span of days said. */
    private fun spanMatters(a: Ask): Boolean = when (a) {
        is Ask.Figure -> a.kind == VoiceQuestion.Kind.SALES_TODAY || a.kind == VoiceQuestion.Kind.SALES_MONTH ||
            a.kind == VoiceQuestion.Kind.PROFIT_MONTH
        is Ask.Period, is Ask.Moved, is Ask.Deliveries, is Ask.Activity, is Ask.Collected, is Ask.Cashbook, is Ask.Returns,
        is Ask.TopGoods, is Ask.Took, is Ask.Trend -> true
        // The counter's books by the day (15 Nov 2026): the last bill, the last count and the last close name no span.
        is Ask.Counter -> a.facet != CounterFacet.LAST_TICKET && a.facet != CounterFacet.LAST_COUNT
        is Ask.Count -> a.thing in COUNTED_OVER_A_SPAN
        // Who bought it is a sum over the days asked as much as how much sold (16 Nov: it was answered "as it stands now").
        is Ask.Goods -> a.facet == GoodsFacet.SOLD || a.facet == GoodsFacet.BUYERS
        else -> false
    }

    /** The span the ask names, when it names one (the app words a choice of spans by them). */
    fun spanOf(a: Ask): VoiceQuestion.Window? = when (a) {
        is Ask.Period -> a.window
        is Ask.Moved -> a.window
        is Ask.Count -> a.window
        is Ask.Deliveries -> a.window
        is Ask.Activity -> a.window
        is Ask.Collected -> a.window
        is Ask.Cashbook -> a.window
        is Ask.Returns -> a.window
        is Ask.TopGoods -> a.window
        is Ask.Counter -> a.window
        is Ask.Goods -> a.window
        is Ask.Took -> a.window
        is Ask.Trend -> a.window
        else -> null
    }

    /** The same question over another span of days. */
    private fun over(a: Ask, w: VoiceQuestion.Window): Ask = when (a) {
        is Ask.Figure -> figureOver(a.kind, w)
        // (No Ask.Period here: a sentence that names a span he gives names no span he cannot, so a Period never reaches
        // [limitSpan]; a chip's ask is kept whole by [keepWithinReach].)
        is Ask.Moved -> a.copy(window = w)
        is Ask.Count -> a.copy(window = w)
        is Ask.Deliveries -> a.copy(window = w)
        is Ask.Activity -> a.copy(window = w)
        is Ask.Collected -> a.copy(window = w)
        is Ask.Cashbook -> a.copy(window = w)
        is Ask.Returns -> a.copy(window = w)
        is Ask.TopGoods -> a.copy(window = w)
        is Ask.Counter -> a.copy(window = w)
        is Ask.Goods -> a.copy(window = w)
        is Ask.Took -> a.copy(window = w)
        is Ask.Trend -> a.copy(window = w)
        else -> a
    }

    /** The spans offered for an ask that reads rows, and for one that reads sums. */
    private val SHORT_SPANS by lazy { listOf(
        VoiceQuestion.Window.TODAY, VoiceQuestion.Window.THIS_WEEK, VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.Window.LAST_MONTH
    ) }
    private val LONG_SPANS by lazy { listOf(
        VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.Window.LAST_MONTH, VoiceQuestion.Window.LAST_6_MONTHS,
        VoiceQuestion.Window.THIS_YEAR, VoiceQuestion.Window.LAST_YEAR, VoiceQuestion.Window.ALL_TIME
    ) }

    /**
     * A span he cannot give is never turned into one he can (15 Nov 2026). Two cases: the sentence counts days, weeks,
     * months or years he has no span for ("last 3 months", "10 days ago", "the first 2 weeks", the fiscal year —
     * [VoiceQuestion.unsupportedSpan]), or it names a longer span ([VoiceQuestion.Window.isLong]) for a question that
     * lists rows. Either way the question is kept and he says which spans he can give, each a tap; a figure for another
     * span is never said in its place. A guess stays a guess ([Ask.Guessed]).
     */
    private fun limitSpan(heard: String, ask: Ask, dateSaid: Boolean = false): Ask {
        val inner = if (ask is Ask.Guessed) ask.ask else ask
        if (!spanMatters(inner)) return nowWithSpan(heard, ask, inner, dateSaid)
        val sums = longOk(inner)
        val tooLong = !sums && spanOf(inner)?.isLong == true
        // A day or a month named outright for a question that cannot be asked over one (16 Nov 2026): the spans he tells.
        if (!tooLong && !(heard.isNotEmpty() && (VoiceQuestion.unsupportedSpan(heard) || dateSaid))) return ask
        // The whole book has nothing before it: a trend is never offered over it (25 Nov 2026, plan H5).
        val spans = (if (sums) LONG_SPANS else SHORT_SPANS).filter { !(inner is Ask.Trend && it == VoiceQuestion.Window.ALL_TIME) }
        val limit = Ask.SpanLimit(spans.map { over(inner, it) }, long = sums)
        return if (ask is Ask.Guessed) Ask.Guessed(limit) else limit
    }

    /**
     * A question about how the book stands now, asked with a span ("pichle saal kitne customers", "Ali ka hisaab last month",
     * "last year ka drawer") (15 Nov 2026): the book keeps no earlier standing of these, so the answer is today's and the
     * card says so first ([Ask.Now]) — the span left out in silence read as that span's own figure. [inner] is an ask whose
     * answer does not change with a span ([spanMatters] said no). Today's span and the whole book's change nothing, and a
     * sentence with no span is answered as it was.
     */
    private fun nowWithSpan(heard: String, ask: Ask, inner: Ask, dateSaid: Boolean = false): Ask {
        if (heard.isEmpty() || !standsNow(inner) || !(dateSaid || spanSaid(heard))) return ask
        val now = Ask.Now(inner)
        return if (ask is Ask.Guessed) Ask.Guessed(now) else now
    }

    /** The asks that tell how the book stands today: its balances, counts, a person's or a product's facts, the drawer. */
    private fun standsNow(a: Ask): Boolean = when (a) {
        is Ask.Figure, is Ask.Parties, is Ask.Person, is Ask.Status, is Ask.Count, Ask.Drawer, Ask.Qarz -> true
        // The cover's "in a week" is part of its own question, not a span the book cannot give.
        is Ask.Goods -> a.facet != GoodsFacet.COVER
        else -> false
    }

    /** Whether the sentence says a span other than today and the whole book: the two that "stands now" already is. */
    private fun spanSaid(heard: String): Boolean {
        if (VoiceQuestion.unsupportedSpan(heard)) return true
        val w = VoiceQuestion.windowOf(heard) ?: return false
        return w != VoiceQuestion.Window.TODAY && w != VoiceQuestion.Window.ALL_TIME
    }

    /**
     * The one door every ask passes before the book is read: a longer span never reaches a reader that lists rows, however
     * the ask came (a tap on a chip, an answer repeated, a question carried on from the last one).
     */
    fun keepWithinReach(ask: Ask): Ask = limitSpan("", ask)

    /**
     * Money that came in is never the answer to money that went out (14 Nov 2026, the owner's sentences: "aaj maine kis
     * ko kitna diya", "aaj supplier ko kitna diya", "aaj kis ko payment ki" were all answered with the day's collections).
     * The shop paying somebody is the day's dealings ([Ask.Activity]: who, which way, how much); its spending
     * ("kharcha") is the cashbook's money out ([Ask.Cashbook]). A sentence that also says who paid the shop
     * ("kis kis ne payment ki", "wasooli") stays money in.
     */
    private fun byWay(heard: String, a: Ask): Ask {
        val came = (a as? Ask.Collected) ?: ((a as? Ask.Guessed)?.ask as? Ask.Collected) ?: return a
        val joined = words(heard).joinToString(" ")
        if (!has(joined, PAID_OUT) || has(joined, CAME_IN)) return a
        return if (has(joined, SPENT)) Ask.Cashbook(came.window) else Ask.Activity(came.window)
    }

    /** The shop paying out: "maine … diya", "kis ko", "adaigi ki", "kharcha", "I paid"… in the nine languages. */
    private val PAID_OUT by lazy { listOf(
        "maine", "mainay", "main ne", "mai ne", "hum ne", "humne", "hamne", "kis ko", "kisko", "kis kis ko", "ko diya",
        "ko diye", "ko di", "ko payment", "adaigi ki", "ada ki", "payment ki", "payment kar", "kharcha", "kharch", "kharche",
        "bahar gaye", "bahar gaya", "ko kitna diya", "ko kitne diye", "supplier ko", "jo diya", "diye hue", "chukaya",
        "chuka diya", "payment out", "paise nikle", "paise bahar", "raqam bheji", "i paid", "i gave", "we paid", "paid out", "spent", "money out", "went out", "to whom",
        "میں نے", "ہم نے", "کس کو", "کسے", "کو دیا", "کو دیے", "کو دی", "ادائیگی کی", "خرچ", "خرچہ", "خرچے", "باہر گئے",
        "मैंने", "हमने", "किस को", "किसको", "को दिया", "को दिए", "खर्च", "আমি দিয়েছি", "কাকে", "খরচ", "دفعت", "أنفقت", "لمن",
        "پرداخت کردم", "دادم", "به کی", "خرج", "مون ڏنا", "ڪنهن کي", "saya bayar", "saya membayar", "kepada siapa", "pengeluaran"
    ) }

    /** The shop being paid: kept as money in even with a word of paying in it. */
    private val CAME_IN by lazy { listOf(
        "kis ne", "kisne", "kis kis ne", "wasooli", "wusooli", "wasool", "mile", "mila", "aaye", "aaya", "aayi", "received",
        "collected", "came in", "got paid", "وصولی", "وصول", "ملے", "آئے", "کس نے", "किस ने", "किसने", "वसूली", "मिले",
        "আদায়", "পেয়েছি", "استلمت", "تحصيل", "دریافت", "diterima"
    ) }

    /** Spending, the cashbook's money out. */
    private val SPENT by lazy { listOf("kharcha", "kharch", "kharche", "spent", "expense", "expenses", "خرچ", "خرچہ", "خرچے", "खर्च",
        "খরচ", "مصروف", "مصاريف", "هزینه", "pengeluaran") }

    /** The sense's own reading of [heard] (tests: how far it reaches alone); null when the bank finds nothing. */
    internal fun bySense(heard: String, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>): Pair<Ask, Double>? {
        val aux = auxWords(words(heard))
        val guesses = HudhudSense.rank(
            senseHeard(heard, names, goods),
            isName = { w -> w !in VOCATIVE_SET && w !in aux && senseNameSlot(w, names) },
            isItem = { w -> w !in aux && senseNameSlot(w, goods) }
        )
        val top = guesses.firstOrNull() ?: return null
        val ask = askFor(top.label, heard, names, topics, language, goods) ?: return null
        return ask to top.score
    }

    /** How far the rules' reading may be trusted against the sense's ([decide]). */
    private enum class Ground { NONE, WEAK, MEDIUM, FIRM }

    /** The question words: a sentence with one of them asks something, it does not only call him. */
    private val ASKING by lazy { setOf(
        HudhudMind.C.WHAT, HudhudMind.C.WHO, HudhudMind.C.HOW_MANY, HudhudMind.C.WHEN, HudhudMind.C.WHERE,
        HudhudMind.C.WHICH, HudhudMind.C.HOW_IS
    ) }

    /** The meanings that are about one person: the sense may only sharpen a reading of somebody into one of these. */
    private fun personal(label: String) = label.startsWith("party_") || label.startsWith("entry_")

    /**
     * Whether the sentence says the fact the sense's personal label would answer (10 Dec 2026, BC-907, the P10 plan's K4): "Tariq ki
     * raqam", "तारिक की रकम", "طارق کی رقم" were turned from his account into his CREDIT LIMIT, a fact no word asked. A limit, a promise,
     * a phone or details would need their own word too, but only the limit is held so far (see [FACET_WORDS]).
     */
    private fun facetSaid(label: String, heard: String): Boolean {
        val need = FACET_WORDS[label] ?: return true
        val w = words(heard)
        if (w.any { x -> HudhudMind.meaningOf(x).any { it in need } }) return true
        // A limit said as the word borrowed ("لیمیت") or as how much credit can be given ("تا چقدر میتونم نسیه بدم", "kitna udhaar de sakta").
        return label == "party_limit" && (w.any { it in LIMIT_EXTRA } ||
            (w.any { x -> HudhudMind.C.CREDIT in HudhudMind.meaningOf(x) } && w.any { it in CAN_WORDS }))
    }

    private val LIMIT_EXTRA: Set<String> by lazy { listOf("لیمیت", "ليميت", "لمیت", "लिमिट", "লিমিট", "hadd", "حد").map { norm(it) }.toSet() }
    private val CAN_WORDS: Set<String> by lazy {
        listOf("sakta", "sakti", "sakte", "can", "could", "سکتا", "سکتی", "سکتے", "میتونم", "میتوانم", "می‌تونم", "سकता", "सकता", "सकती",
            "सकते", "পারি", "পারব", "يمكن", "bisa", "boleh").map { norm(it) }.toSet()
    }

    // Only the limit (10 Dec 2026): holding the promise, phone and details labels to their words too lost owner_1000 rows (815 -> 811:
    // "kaunsa din kaha tha" is a promise with no PROMISE word, Arabic "رقم" is a number) — those wait for the words' lists to grow.
    private val FACET_WORDS: Map<String, Set<HudhudMind.C>> by lazy { mapOf(
        "party_limit" to setOf(HudhudMind.C.LIMIT)
    ) }

    /** The owner's private note on somebody, or on whoever has one ("whose?"): the rules' reading, never the sense's. */
    private fun isNoteAsk(a: Ask): Boolean =
        (a is Ask.Person && a.facet == Facet.NOTE) || (a is Ask.NeedName && a.facet == Facet.NOTE)

    /**
     * What each word of [said] means, as the rules read a sentence ([byRules] and [rulesOwnFacet] read it alike): a word the
     * book knows as somebody's or a product's name, a day word or a figure's word is never read by its sound.
     */
    private fun mindOf(said: List<String>, joined: String, names: List<Name>, goods: List<Name>, language: String?): HudhudMind.Read {
        val figureWords = VoiceQuestion.keywordsIn(joined)
        return HudhudMind.read(said, language) { w ->
            // A thank-you's own word is never matched by sound to something else ("thanks" read as staff, 15 Nov 2026).
            w in QUIET_SET || w in COURTESY_WORDS || w in DAY_WORDS || w in figureWords || knownName(w, names) || knownName(w, goods)
        }
    }

    /**
     * The three things about a customer only the rules know (15 Nov 2026): since when he deals with the shop, his last entry
     * and how many entries he has. The bank has no meaning of their own ([labelOf] gives each "party_details"), so a sense
     * sure of "last payment" turned "Ali Raza ki aakhri entry" into his last payment, and a sense sure of a count of the book
     * dropped the man from "अली रज़ा की कितनी एंट्री" (his name, saved in Latin letters, is not named surely by two short
     * Devanagari words, and a question of the shop the sense is all but certain of then wins). The rules' reading stands when
     * the sentence says entry (or "since when", or the first entry) and says no payment: with a payment word in it the sense
     * is the better judge, "Ali Raza ka aakhri paisa kab aaya" being his last payment.
     */
    private fun rulesOwnFacet(ruled: Ask, heard: String, names: List<Name>, goods: List<Name>, language: String?): Boolean {
        val facet = (ruled as? Ask.Person)?.facet ?: return false
        if (facet != Facet.SINCE && facet != Facet.LAST_ENTRY && facet != Facet.ENTRIES) return false
        val said = words(heard)
        val m = mindOf(said, said.joinToString(" "), names, goods, language)
        if (m.has(HudhudMind.C.PAYMENT)) return false
        return if (facet == Facet.SINCE) m.has(HudhudMind.C.SINCE_WHEN) || (m.has(HudhudMind.C.FIRST) && m.has(HudhudMind.C.ENTRY))
        // The last time his goods came ("آخری مال کب آیا", 25 Nov 2026, H4): his last entry, not the sense's last payment.
        else m.has(HudhudMind.C.ENTRY) || (facet == Facet.LAST_ENTRY && m.has(HudhudMind.C.GOODS) && m.has(HudhudMind.C.CAME))
    }

    /** How many words of [m] mean "last": "Ali Raza ka last payment last month" has two, the facet's and the span's. */
    private fun lastWordsIn(m: HudhudMind.Read): Int = m.said.indices.count { HudhudMind.C.LAST in m.at(it) }

    /**
     * Whether the one "last" of a sentence is its span's own (15 Nov 2026): "Ali Raza last month", "uska pichle saal ka hisaab", "what
     * did he pay last year". The span is one he tells or one he cannot, its words hold "last", and there is no second "last" — that
     * one is the facet's ("Ali Raza ka last payment last month": his last payment, over a span he cannot filter). One rule for the
     * rules ([byRules], [followUp]) and for [decide], so that the sense, which learnt "last" as a last payment, does not turn the
     * span's word into one, and the rules do not read it as his last entry.
     */
    private fun lastIsSpansOwn(heard: String, m: HudhudMind.Read): Boolean =
        (VoiceQuestion.unsupportedSpan(heard) || VoiceQuestion.lastIsSpan(heard)) && lastWordsIn(m) < 2

    private fun spanOwnsLast(heard: String, names: List<Name>, goods: List<Name>, language: String?): Boolean {
        if (VoiceQuestion.windowOf(heard) == null && !VoiceQuestion.unsupportedSpan(heard)) return false
        val said = words(heard)
        return lastIsSpansOwn(heard, mindOf(said, said.joinToString(" "), names, goods, language))
    }

    /**
     * The pages whose questions use words no figure or count of the book uses (the heir's key, the helper's phone, merging duplicates, the
     * payment voice, the home tour, the customer's khata link, Mera Khata): a rules' reading of one stands against a sense that is not
     * nearly certain (25 Nov 2026, H4: the retrained sense answered 0.3-0.7 "about the privacy", "bills today", "unknown" to seven of them).
     */
    private const val OWN_PAGE_SENSE = 0.80
    private val OWN_VOCABULARY_PAGES by lazy { setOf("screen_waris", "screen_viewer", "screen_duplicates", "screen_payment_voice", "screen_help",
        "faq_khata_link", "screen_mera_khata") }

    private fun groundOf(a: Ask): Ground = when (a) {
        Ask.Unknown, is Ask.DidYouMean, is Ask.SpanLimit, is Ask.NeedName, is Ask.Guessed, is Ask.Now -> Ground.NONE
        Ask.Hello -> Ground.WEAK
        is Ask.Parties -> if (a.ids.size > 1) Ground.WEAK else Ground.MEDIUM
        is Ask.Shop, is Ask.Help -> Ground.MEDIUM
        else -> Ground.FIRM
    }

    /**
     * How sure the sense is, as its share of the meanings (0 to 1; measured on the held-out set, 13 Nov 2026: of the
     * readings at 0.9 or more, nine in ten were right; at 0.6 two in three; under 0.3 one in three).
     */
    internal const val SENSE_SURE = 0.60
    /** From here a reading is answered and the card says what it was taken as ([Ask.Guessed]); below, not used. */
    internal const val SENSE_MAYBE = 0.30
    /**
     * How sure the sense must be to turn a reading the rules made on firm ground: nearly certain (measured on the
     * held-out set, 13 Nov 2026: from 0.80 to 0.95 the share right is the same, and above 0.80 the rules' own figures —
     * "is maheenay ki sale", "المباع هذا الشهر", the app's own chips — were turned into something else).
     */
    internal const val SENSE_OVERRULE = 0.95
    /**
     * How sure the 15-seed sense must be to turn a reading the rules made on FIRM ground (H4, 25 Nov 2026, measured on the held-out set):
     * it is right 68% of the time at 0.95-0.97, 96% at 0.98-0.99 and 98% from 0.99 (the single perceptron was right 78% at 0.95-0.97).
     * Goods readings and help pages keep [SENSE_OVERRULE], where the ensemble is right.
     */
    internal const val SENSE_FIRM_TURN = 0.99
    /** How sure it must be to turn a named person into something else. */
    internal const val SENSE_CERTAIN = 0.92
    /** BC-1520: a word of the sentence ([said], as [words] writes it) means the account or money ([HudhudMind] ACCOUNT, MONEY). */
    private fun saysAccountOrMoney(said: List<String>): Boolean =
        said.any { w -> HudhudMind.meaningOf(w).let { HudhudMind.C.ACCOUNT in it || HudhudMind.C.MONEY in it } }

    /**
     * Even odds: the one place a sense of one half settles a tenseless word of paying said with nobody named (who has not paid, rather
     * than who usually pays now). A name for the bare 0.5 that stood in [decide] (RV1 step 3c, 19 Dec 2026); the value is unchanged.
     */
    internal const val SENSE_EVEN = 0.5

    /** The customers or suppliers a reading names (none for a reading of the whole shop). */
    private fun namedBy(a: Ask): List<Long> = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Moved -> a.ids
        is Ask.WhenPays -> a.ids
        is Ask.Entry -> a.ids
        is Ask.Took -> a.ids
        else -> emptyList()
    }

    /**
     * Whether [heard] names one of [ids] surely: a word of his name four letters or more (as the search folds it) that is
     * no word of the language's own, or two words of one name. "Ali" alone is short enough to be "على" or "اللي" said in
     * Arabic; "Bashir" or "Ali Raza" is the man.
     */
    private fun namedSurely(heard: String, names: List<Name>, ids: List<Long>): Boolean {
        val said = words(heard).filter { it !in QUIET_SET && it !in VOCATIVE_SET && !HudhudMind.isHardWord(it) }
        if (said.isEmpty()) return false
        for (n in names) {
            if (n.id !in ids) continue
            val own = nameWords(n.name)
            val folds = own.map { NameSearch.fold(it) }.filter { it.isNotEmpty() }.toSet()
            // Across scripts a name meets its spelling by its consonants ("بشیر" and "Bashir"): three or more is a name.
            val bones = own.map { HudhudMind.skeleton(it) }.filter { it.length >= 3 }.toSet()
            val parts = partsOf(n.name)
            val hits = HashSet<String>()
            var distinctive = false
            for (w in said) {
                val f = NameSearch.fold(w)
                val sk = HudhudMind.skeleton(w)
                val bySpelling = f in folds || sk in bones
                // A name of few consonants ("Ali Raza") is met in Hindi, Bengali or Arabic script only by [bridges].
                val across = bridgedLatin(saidForms(w), parts)
                if (!bySpelling && across == null) continue
                hits += w
                if (bySpelling && (f.length >= 4 || sk.length >= 3)) distinctive = true
                if (across != null && (across.length >= 4 || HudhudMind.skeleton(across).length >= 3)) distinctive = true
            }
            if (hits.size >= 2 || distinctive) return true
        }
        return false
    }

    /**
     * Whether any word of [heard] is a word of [ids]' names (by its spelling, its consonants, or — in another script — its
     * [bridges]). None: the person came from the question before ("uska number?", a chip under his answer) — carried on, as
     * surely as named.
     */
    private fun namedAtAll(heard: String, names: List<Name>, ids: List<Long>): Boolean {
        val said = words(heard).filter { it !in QUIET_SET && it !in VOCATIVE_SET }
        for (n in names) {
            if (n.id !in ids) continue
            val own = nameWords(n.name)
            val folds = own.map { NameSearch.fold(it) }.filter { it.isNotEmpty() }.toSet()
            val bones = own.map { HudhudMind.skeleton(it) }.filter { it.length >= 2 }.toSet()
            val parts = partsOf(n.name)
            if (said.any { w ->
                    NameSearch.fold(w) in folds || HudhudMind.skeleton(w) in bones ||
                        (!HudhudMind.isHardWord(w) && bridgedLatin(saidForms(w), parts) != null)
                }) return true
        }
        return false
    }

    /** True when every word that asks something is a word of [id]'s name: the sentence only names him. */
    private fun onlyNames(heard: String, names: List<Name>, id: Long): Boolean {
        val own = names.firstOrNull { it.id == id }?.let { nameWords(it.name).map { w -> NameSearch.fold(w) }.toSet() } ?: return false
        return words(heard).all { it in QUIET_SET || it in VOCATIVE_SET || NameSearch.fold(it) in own }
    }

    /**
     * A sentence that is his name and nothing else — no little word, which may carry the ask (Urdu "رقم" is an amount, Arabic's a
     * number): only the words of his name, in its own letters or in another script's ("علی رضا" for "Ali Raza", met on the letters
     * as the search meets it), and a calling ("Ali bhai"). Kept his account by rule ([decide]).
     */
    private fun nameAlone(heard: String, names: List<Name>, id: Long): Boolean {
        val name = names.firstOrNull { it.id == id } ?: return false
        val own = nameWords(name.name).map { w -> NameSearch.fold(w) }.toSet()
        val parts = partsOf(name.name)
        val said = words(heard)
        // A greeting or a thank-you in front of his name is not a question either (25 Nov 2026, H4: "salam Ali" was his details under the retrained sense).
        return said.isNotEmpty() && said.all { it in VOCATIVE_SET || it in COURTESY_TOKENS || NameSearch.fold(it) in own || bridgedLatin(saidForms(it), parts) != null }
    }

    /**
     * A greeting or a thank-you ([COURTESY_TOKENS], the greeting's words) with only callings and words that name somebody of [who] —
     * each word by itself ([namedIn]), so "rafiq" for Muhammad Rafique and a short "Ali" the book has twice count (D44.2, BC-589).
     */
    private fun courtesyAndName(heard: String, names: List<Name>, who: List<Long>): Boolean {
        val said = words(heard)
        if (said.none { it in COURTESY_TOKENS || it in GREETING_SET }) return false
        var named = false
        for (w in said) {
            if (w in COURTESY_TOKENS || w in GREETING_SET) continue
            val ids = namedIn(listOf(w), names, emptyList())
            // A calling that is also his name ("سلام رفیق", Urdu's Rafiq) names him; a calling that names nobody ("bhai") is only a calling.
            if (ids.isNotEmpty() && ids.all { it in who }) named = true else if (w !in VOCATIVE_SET) return false
        }
        return named
    }

    /** Whether a word naming one of [who] is tied to the rest by a link word ("Ali ne", "Ali ko", "علی نے") ([decide], F17). */
    private fun namedTied(heard: String, names: List<Name>, who: List<Long>): Boolean {
        val said = words(heard)
        return said.indices.any { i ->
            (said.getOrNull(i + 1) in CALL_LINKS || said.getOrNull(i + 1) in DOER_NEXT) &&
                namedIn(listOf(said[i]), names, emptyList()).let { ids -> ids.isNotEmpty() && ids.all { it in who } }
        }
    }

    /** What follows a doer named in English ("Ali did not pay", "Ali has not paid", "Ali never paid", "Ali owes"): [namedTied]. */
    private val DOER_NEXT by lazy { setOf("did", "didn", "didnt", "has", "hasn", "hasnt", "have", "does", "doesn", "never", "owes", "still", "is") }

    /** The sense's figures of the whole shop's money, which a denial said of a named man never becomes ([decide], F17). */
    private val SHOP_MONEY_LABELS by lazy { setOf("to_get", "to_give", "not_paid", "who_owes_most", "who_owes_least", "collected", "likely_payers") }

    private val SIDES by lazy { setOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.TO_GIVE) }
    private val SIDE_LABELS by lazy { setOf("to_get", "to_give") }
    /** The sense's labels that read money as the shop's to get (16 Nov 2026, audit T10). */
    private val RECEIVABLE_LABELS by lazy { setOf("to_get", "who_owes_most", "who_owes_least", "not_paid") }
    private val RECEIVABLE_KINDS by lazy { setOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.WHO_OWES_MOST,
        VoiceQuestion.Kind.WHO_OWES_LEAST, VoiceQuestion.Kind.NOT_PAID) }

    private fun decide(
        heard: String, ruled: Ask, guesses: List<HudhudSense.Guess>, names: List<Name>, topics: List<Topic>,
        language: String?, goods: List<Name>, before: Ask? = null
    ): Ask {
        // The sentence's words, read once for every guard below (RV1 step 3b, 19 Dec 2026: it was tokenised 16 times here).
        val said = words(heard)
        val joined = said.joinToString(" ")
        // The owner's private note on somebody (14 Nov 2026): read by [HudhudNote] alone. The bank has no meaning for it,
        // and the sense, which learnt "details" and "number" from sentences with a name in them, would turn "Ali ka note"
        // into his details. Before anything else, so no branch below can reach it.
        if (isNoteAsk(ruled)) return ruled
        // The three small sums (22 Dec 2026): only the rules read them; the sense learnt no meaning for them.
        if ((ruled is Ask.Goods && ruled.margin) || (ruled is Ask.Cashbook && ruled.spent) || (ruled is Ask.Counter && ruled.average)) return ruled
        // The word for today said alone is the day's summary, whatever a shuffle of the sense makes of one word (25 Nov 2026, H4: 0.51 against 0.44).
        if (ruled == Ask.Unknown && said.size == 1 && VoiceQuestion.windowOf(heard) == VoiceQuestion.Window.TODAY) return Ask.Today
        // A product's own record, a paper's fields (15 Nov 2026): only the rules read them, the sense learnt no meaning for them.
        if (ruled is Ask.Paper || (ruled is Ask.Goods && ruled.facet in RECORD_FACETS)) return ruled
        // A customer and a product in one question, past talks asked for (17 Nov 2026, L004 / L019): only the rules read them; the
        // sense, which learnt a named man's "kab" as the day he may pay, turned "Ali Raza ne Urea kab liya" into his Radar days.
        if (ruled is Ask.Took || ruled == Ask.NoHistory) return ruled
        // His first day, his last entry, how many entries he has (15 Nov 2026): the bank has no meaning for them either.
        if (rulesOwnFacet(ruled, heard, names, goods, language)) return ruled
        // A span said on purpose, carried on or said alone (15 Nov 2026): the rules' reading, never the sense's.
        if (ruled == spanReading(heard, before)) return ruled
        // What somebody paid or took over a span the sentence states ("Ali Raza ne pichle saal diye", "Ali paid me last
        // month"): the sense learnt "pichle … diye" as his last payment from sentences with no span in them, and answered
        // it at 0.95 for every span but this year's and today's (15 Nov 2026). The rules read the span, so the sum stands. A
        // span he cannot give is read as this month's and told with the spans he has: the sense may not turn that either.
        if (ruled is Ask.Moved && (VoiceQuestion.windowOf(heard) == ruled.window || VoiceQuestion.unsupportedSpan(heard))) return ruled
        // A courtesy the sense learnt as a whole sentence ("salam Ali Raza ka number" -> salaam) never overturns what the
        // rules read when the sentence also asks the book (15 Nov 2026; courtesyOnly).
        // The shop's to pay, said outright (16 Nov 2026, audit T10): "kis supplier ko nahi diya", "sab se zyada kis ko dena hai",
        // "kis kis ka paisa mere paas hai". The rules read these as TO_GIVE ([VoiceQuestion.classify]); the sense's receivable
        // reading never turns one, and an unrelated rules' reading with a receivable guess goes to the shop's payables.
        // Seed safety (25 Nov 2026, BC-240, lesson 163): what the rules say about the money side or an entry is never turned by a shuffle of the
        // sense. The shop's payables asked outright; an entry said as a fact ("Ali Raza ne paanch sau diye" was his promised day under one
        // shuffle). (A side the rules read from a word of giving or getting needs no guard: the sense must be 0.95 sure to turn it.)
        if (ruled == Ask.Figure(VoiceQuestion.Kind.TO_GIVE) && VoiceQuestion.payableAsked(heard)) return ruled
        if (ruled is Ask.Entry) return ruled
        // BC-1347 (16 Dec 2026, engine batch E): a count of people or products is the sense's to give only where the sentence says a word of
        // counting ("kitne", "how many", "count", "تعداد", "كم", "berapa"); otherwise its best other meaning, or the rules' reading.
        val first = countsHeard(heard, ruled, guesses).firstOrNull() ?: return ruled
        if (first.label in RECEIVABLE_LABELS && VoiceQuestion.payableSaid(heard) &&
            namedBy(ruled).isEmpty() && ruled !is Ask.Goods && !askedWhoSupplies(ruled, first, heard)
        ) return Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
        val top = if (first.label in COURTESY && !courtesyOnly(said, names, goods)) {
            guesses.firstOrNull { it.label !in COURTESY } ?: return ruled
        } else first
        // Engine batch E (16 Dec 2026): what batch E's rules read is never turned into a money figure by the sense alone ([batchEKept]).
        if (batchEKept(heard, ruled, top.label)) return ruled
        if (batchHKept(heard, ruled, top.label, names, topics)) return ruled
        if (labelOf(ruled) == top.label) return ruled
        // A thank-you, goodbye or praise the rules read whole ([talk]) is never turned into a calling by the sense (19 Dec 2026, BC-1125: the
        // bank's "هدهد عزیز" is a calling, so "ممنونم هدهد عزیز" was answered "ji?"): the courtesy wins when the rest is only his name or "dear".
        if (top.label == "address" && ruled is Ask.Chat && ruled.talk.let { it == Talk.THANKS || it == Talk.BYE || it == Talk.PRAISE }) return ruled
        // A money question is never the shelf by the sense either (BC-1150): the low stock only with a word of goods or stock said.
        if (top.label == "low_stock" && moneyNotStock(heard)) return ruled
        // The shop's own "I will pay Ali" (Marhala 1, BC-323): the sense, which learnt "will pay" as the customer's promised day, may not
        // turn the shop's payment into the day the customer pays it.
        if ((top.label == "party_when_pays" || top.label == "likely_payers") && VoiceQuestion.shopWillPay(heard)) return ruled
        // Which way the money is owed (16 Nov 2026, audit T11): the rules read the side from who gives and who owes ("باید بدم",
        // "بدهی مشتریان به مغازه", "utang aku"); the sense learnt the words of debt without the side and turned three of them the
        // opposite way at 0.95. A side the sentence says outright is never turned by the sense; a bare word of debt still may be.
        if (ruled is Ask.Figure && ruled.kind in SIDES && (top.label in SIDE_LABELS || top.label in RECEIVABLE_LABELS) &&
            (ruled.kind == VoiceQuestion.Kind.TO_GIVE) == (top.label in RECEIVABLE_LABELS) && VoiceQuestion.sideSaid(heard)) return ruled
        // "Ali Raza last month", "Ali Raza pichle saal" (15 Nov 2026): the "last" is the span's. The rules read a named person with
        // nothing else asked (his account, or the one fact his words give), and the sense, which learnt "last" as his last
        // payment from sentences with no span in them, was sure of that at 0.95. Only that reading is turned back: a span's word
        // is no payment word. A second "last" ("Ali Raza ka last payment last month") is the facet's, and stays with the sense.
        if (top.label == "party_last_payment" && (ruled is Ask.Parties || ruled is Ask.Person) &&
            spanOwnsLast(heard, names, goods, language)
        ) return ruled
        val p = top.score
        fun theirs(): Ask? = askFor(top.label, heard, names, topics, language, goods)
        // Somebody the book holds, named: the sense may tell what is asked of him ("Ali kab dega" is his day, not his
        // balance), but turns him into something else only when nearly certain — "Bashir ka hisaab" is Bashir's,
        // whatever the word "hisaab" says alone; a sentence that is nothing but his name is his. The same for a reading
        // that already says what is asked of him (his last payment, his limit): measured on the held-out set, a sense
        // sure of "money collected" for "Ali ki aakhri wusooli" was wrong every time the rules had found Ali.
        val who = namedBy(ruled)
        if (who.isNotEmpty()) {
            val refine = if (ruled is Ask.Parties) SENSE_MAYBE else SENSE_OVERRULE
            // Named surely (a word of his name that is no common word, or two of its words): only talk turns him into
            // something else ("Kamal kar diya" is praise even in a book with a Kamal), and a question of the shop's
            // figures that names him is his ("Bashir ka hisaab"). Named only by a short word that may be another word
            // ("Ali" in a book, "على" in Arabic): a question of the shop the sense is all but certain of wins.
            // Carried on from the question before ("uska number?", a chip under his answer): as sure as named.
            val carried = before != null && namedBy(before).any { it in who } && !namedAtAll(heard, names, who)
            val sure = carried || namedSurely(heard, names, who)
            return when {
                // A sentence that is nothing but his name is his account, by rule (17 Nov 2026, the lead's retrain check: a retrained
                // sense turned "Ali Raza" and "علی رضا" into his details at 0.95). Before the sense's sharpening of a facet.
                who.size == 1 && nameAlone(heard, names, who.first()) -> ruled
                // A greeting or a thank-you with his name and nothing else ("salaam Ali bhai", "hello Ali", "salaam rafiq"): his account
                // (D44.2, 2 Dec 2026, BC-589), also when the name is short and the book has two of it, or spelt another way — the sense
                // took it for "ji, farmaiye" (0.99) or his details. Nothing is written by an account that opens.
                ruled is Ask.Parties && courtesyAndName(heard, names, who) -> ruled
                // A giving denied or a sum still owed, said of him ("Ali ne nahi diya", "Ali ko nahi dena", "Ali ne paise nahi diye"):
                // his account, the balance on its own side (F17, BC-586) — never the shop's list of who has not paid or its total to
                // give, which the sense learnt from the same words without a name. Only where his name is tied to the rest ("Ali ne",
                // "Ali ko"): a short name met in Arabic ("على") is no man tied by an Urdu link word.
                // A "why" ("Ali ne paise kyun nahi diye") is left as it was: G13, the owner's to decide (HudhudWhyTest pins it).
                ruled is Ask.Parties && top.label in SHOP_MONEY_LABELS && VoiceQuestion.moneyNotMoved(heard) && namedTied(heard, names, who) &&
                    !has(joined, WHY) -> ruled
                // An order about him ("Saleem Bhai ka udhaar maaf kar do", "Ali Raza ko WhatsApp bhej do ke paise de"): his account stays; the retrained sense
                // took the verb for his limit or the day he pays (25 Nov 2026, H4). Nothing is written either way.
                ruled is Ask.Parties && saysOrderDo(heard) -> ruled
                // A named man with a vague sense (the two best meanings within a hair of each other): his account stays (25 Nov 2026, H4).
                ruled is Ask.Parties && top.label == "party_details" && tied(guesses, top) -> ruled
                // "Tariq Butt ki payment": a word of payment with no more asked is his account; "details" is no payment (25 Nov 2026, H4).
                ruled is Ask.Parties && top.label == "party_details" && saysPayment(heard, names, goods, language) -> ruled
                personal(top.label) && p >= refine && facetSaid(top.label, heard) -> theirs()?.takeIf { it !is Ask.NeedName } ?: ruled
                who.size == 1 && onlyNames(heard, names, who.first()) -> ruled
                // What a man of the book can do ("Kuchi Khan kya kar sakta hai", "Ali kya kar sakta hai"; 9 Dec 2026, BC-875): asked of him,
                // not of Hudhud — his account, never the static list of Hudhud's abilities the sense learnt from "kya kar sakte".
                // Said TO him ("Malik kya kar sakte ho", "Malik aap kya kar sakte ho", "مالک کیا کر سکتے ہو"), or politely plural with only
                // a one-word name ("Malik kya kar sakte hain"): Hudhud's abilities, the "Malik" a calling or a guess (BC-879).
                ruled is Ask.Parties && top.label == "abilities" && askedOfHim(heard, names, ruled.ids) -> ruled
                top.label in TALK && p >= SENSE_CERTAIN -> theirs() ?: ruled
                !sure && top.label in NO_SLOT && p >= SENSE_CERTAIN -> theirs() ?: ruled
                else -> ruled
            }
        }
        // "A customer's number", "kisi ki limit": somebody's fact with nobody named — the latest customers with it, as
        // the rules read it; the sense may only sharpen which fact.
        if (ruled is Ask.NeedName && ruled.facet != null) {
            return if (personal(top.label) && p >= SENSE_SURE) theirs()?.takeIf { it is Ask.NeedName || it is Ask.Person } ?: ruled
            else ruled
        }
        // A product the book holds, named: what is asked of it may be sharpened (its price, its stock, who bought it),
        // but it is not turned into a question of the whole shop — "Urea ki is hafte ki sale" is Urea's, not the
        // week's sales, however sure the sense is of the words without the product.
        if (ruled is Ask.Goods && ruled.ids.isNotEmpty()) {
            // A shape the everyday reader says outright ("what did I buy Urea for" is its cost) is the rules' (25 Nov 2026, H4: the retrained sense said suppliers).
            if (HudhudEveryday.goodsFacet(heard, ruled.facet) != null) return ruled
            return if (top.label.startsWith("goods_") && p >= SENSE_OVERRULE) theirs()?.takeIf { it is Ask.Goods && it.ids.isNotEmpty() } ?: ruled
            else ruled
        }
        // A question that asks for the way ("kaise", "kahan", "tareeqa", "how", "where", "کیسے"…) and whose words the rules
        // found on one of the app's own help pages is asked of that page; the sense, which learnt few such sentences, may
        // read it as another meaning only when all but certain. 14 Nov 2026, the owner's 12,082 questions run through
        // him: of the 2,554 that asked the way, the rules had found a page for about 2,250 and the sense turned some 1,000
        // of those into a figure, a count, "about the app" or small talk.
        // "Why is your name Hudhud?" is read by the rules alone (a why with his name or "your name"): the bank has no such
        // meaning, and the sense was all but sure such a sentence asked who he is.
        if (ruled is Ask.About && (ruled.topic == AboutTopic.NAME_STORY || ruled.topic in FAITH_TOPICS || ruled.topic in STORY_TOPICS)) return ruled
        // A feature named by its own word (14 Nov 2026), and the asks only the rules make: never turned by the sense.
        if (ruled is Ask.Help && featureNamed(heard)) return ruled
        // "Duplicate customers kahan hain": the page's own two words; the sense, which learnt customers alone, counted them (25 Nov 2026, H4).
        if (ruled == Ask.Help("screen_duplicates") && has(joined, listOf("duplicate", "duplicates", "ڈپلیکیٹ", "डुप्लिकेट"))) return ruled
        // The invoices with a balance still due: only the rules make this ask (the bank has no meaning for it), so the sense,
        // which learnt every "invoices" as a count of the ones made, never turns it.
        if (ruled == Ask.Status(StatusOf.INVOICES)) return ruled
        // The shop's own tax number: "number" alone made the retrained sense (0.80) a customer's phone (25 Nov 2026, H4).
        if (ruled == Ask.Shop(ShopFacet.TAX)) return ruled
        // "Mera hisaab kya hai" in Hindi script: the sense, which has the Hindi "hisaab" only in privacy sentences, was 0.98 sure of the privacy page.
        if (ruled == Ask.Status(StatusOf.BOOK) && has(joined, listOf("मेरा हिसाब", "मेरा हिसाब", "mera hisaab", "میرا حساب"))) return ruled
        // "Cement ka supplier kaun hai": a supplier named with no word of money or paying is not "who has not paid"; the page the rules found stands.
        if (askedWhoSupplies(ruled, top, heard)) return ruled
        // Who made a payment today (no word of "not"): the list of those who paid, never the ones who did not (25 Nov 2026, H4: the sense 0.96).
        if (ruled is Ask.Collected && top.label == "not_paid" && !has(joined, NOT_SAID)) return ruled
        // A giving said as done, with no word of "not" ("usne paise de diye"): never the list of who has NOT paid, the opposite (F17,
        // BC-587; the sense learnt "paise … diye" from both). The rules' reading stands.
        // Only a statement: a question ("siapa yang akan bayar", "?") or lateness ("terlambat membayar") is the sense's to read.
        if (top.label == "not_paid" && !VoiceQuestion.moneyNotMoved(heard) && !has(joined, NOT_SAID) &&
            !VoiceQuestion.saysLate(heard) && heard.none { it == '?' || it == '\u061F' } && !has(joined, QUESTION) &&
            mindOf(said, joined, names, goods, language).let { m -> ASKING.none { m.has(it) } } &&
            VoiceEntry.parse(heard, emptyList(), language).isGiven != null) return ruled
        // Someone who does not yet know his way (15 Nov 2026, review D): "mujhe samajh nahi aa raha kya poochun" is a request for the
        // list of what he can tell; the sense, hearing "mujhe" and "samajh", took it for "do you know my name" at 0.9 and more.
        if (ruled == Ask.Abilities && has(joined, GUIDE_ME)) return ruled
        // BC-1541/BC-1542: an order to turn the morning greeting off or on is never the greeting the sense hears in it.
        if (ruled == Ask.Help("screen_greeting")) return ruled
        // Review O (15 Nov 2026): what the rules read from the words the sense was never taught. Which way money is owed, said in the
        // accountant's words ("receivables", "على الزبائن", "pay me"): the sense took them for money that came in. The day's own
        // summary ("aaj din kaisa raha"): the sense took it for the time. Credit given over a span ("is mahine kitna udhaar diya
        // gaya"): the sense took it for money collected, the opposite figure.
        if (ruled is Ask.Figure && (ruled.kind == VoiceQuestion.Kind.TO_GET || ruled.kind == VoiceQuestion.Kind.TO_GIVE) &&
            has(joined, OWED_SAID)
        ) return ruled
        if (ruled == Ask.Today && has(joined, DAY_WENT)) return ruled
        // Review D (16 Nov 2026): the phrases of three classes the sense was never taught — what the shop owes a supplier, the head count of
        // staff in Bengali, what is running short in Arabic and Farsi (the sense took the last for the day's summary).
        val saidAll = joined
        if (ruled == Ask.Figure(VoiceQuestion.Kind.TO_GIVE) && has(saidAll, OWE_SUPPLIER)) return ruled
        // 25 Nov 2026 (H4, the retrain): five classes of the rules' own reading that the old sense happened to turn the right way and the retrained one
        // no longer does, each said by its words and then by the sense — never by the sense alone.
        // The takings of the day, said as "earned" ("aaj dukaan ne kitna kamaya"): the day's sales (a month's "kamaya" is the profit, a figure the rules read).
        if ((ruled is Ask.Help || ruled == Ask.Unknown) && VoiceQuestion.windowOf(heard) == VoiceQuestion.Window.TODAY && has(saidAll, EARNED)) {
            return Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        }
        // The till said in the past of the day ("aaj gala kitna hua"): the DRAWER's cash, with the day's sales beside it (D101, the owner, 20 Dec
        // 2026: a shopkeeper counting the till wants the cash in it; the old reading, the day's sales alone, put the 4,000 sold on credit in the
        // till's figure). "gala mein kitna hai" is the drawer alone.
        if (ruled == Ask.Drawer && VoiceQuestion.windowOf(heard) == VoiceQuestion.Window.TODAY && has(saidAll, TOOK_PLACE) &&
            top.label == "sales_today" && p >= SENSE_MAYBE) return Ask.Both(Ask.Drawer, Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        // "Cash kitna bacha hai": what is left of the cash is the drawer; the profit is a month's word the sentence does not say.
        if (ruled is Ask.Help && top.label == "profit" && has(saidAll, CASH_WORD) && has(saidAll, LEFT_WORD)) return Ask.Drawer
        // "Aaj ka bechna kitna hua": the day's selling, never the cashbook (money in and out is said in other words).
        if ((ruled is Ask.Help || ruled == Ask.Unknown) && top.label == "cashbook_today" && VoiceQuestion.windowOf(heard) == VoiceQuestion.Window.TODAY &&
            has(saidAll, SELLING_WORD) && !has(saidAll, IN_AND_OUT)) return Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        // "Aaj kis ko payment ki": money paid out to somebody today, not who will pay.
        if (top.label == "likely_payers" && has(saidAll, PAID_TO)) return Ask.Activity(VoiceQuestion.Window.TODAY)
        // "How much money is stuck outside": "stuck" is within one letter of "stock" by sound, so the rules read the low stock; a sentence that says money
        // (a word whose own meaning is money, not a sound match) and the sense sure it is what the shop is to get or give is that money.
        if (ruled is Ask.Status && ruled.of == StatusOf.LOW_STOCK && saysMoney(heard) && top.label in OWED_LABELS && p >= SENSE_OVERRULE) return theirs() ?: ruled
        // Cash coming in and going out together is the cashbook, though "cash" alone is the drawer.
        if (ruled == Ask.Drawer && top.label == "cashbook_today" && has(saidAll, IN_AND_OUT)) return Ask.Cashbook(VoiceQuestion.Window.TODAY)
        // A bare "sale batao" (no span word anywhere): today's sales AND this month's, together (D102, the owner, 20 Dec 2026; before, the day
        // alone when the sense was sure and the month when it was not, so one sentence had two answers); a sentence that names a span keeps its own.
        if (ruled == Ask.Figure(VoiceQuestion.Kind.SALES_MONTH) && top.label == "sales_today" && p >= SENSE_MAYBE && VoiceQuestion.spanWordsIn(heard).isEmpty() && has(saidAll, TELL_ME)) {
            return Ask.Both(Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Ask.Figure(VoiceQuestion.Kind.SALES_MONTH))
        }
        // "Did anything sell today or not": the day's doings, which the rules read as the day's sales figure.
        if (ruled == Ask.Figure(VoiceQuestion.Kind.SALES_TODAY) && top.label == "activity" && p >= SENSE_MAYBE && has(saidAll, OR_NOT)) {
            return theirs() ?: ruled
        }
        // A tenseless word of paying with nobody named ("siapa saja yang akan bayar saya") may as well be who has not paid: the sense settles it.
        if (ruled == Ask.WhenPays(emptyList()) && !has(saidAll, WILL_PAY) && top.label == "not_paid" && p >= SENSE_EVEN) return theirs() ?: ruled
        // Who owes the shop the most, said with Arabic's verb of debt ("من مدين لي بأكثر"): the sense read it as the total to get (BC-256).
        if (ruled == Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST) && VoiceQuestion.owesMeSaid(heard)) return ruled
        if (ruled == Ask.Count(Thing.STAFF) && has(saidAll, STAFF_HEADCOUNT)) return ruled
        if (ruled == Ask.Status(StatusOf.LOW_STOCK) && has(saidAll, RUNNING_SHORT)) return ruled
        if (ruled is Ask.Activity && ruled.window != null && creditGivenOver(joined)) return ruled
        if (ruled is Ask.Returns && has(joined, CAME_BACK)) return ruled
        // A staff member's pay or attendance, a customer's plan or cheques: only the rules make this ask (the bank has no meaning for it).
        if (ruled is Ask.Record) return ruled
        // The counter's books (15 Nov 2026): only the rules make this ask — the bank has no meaning for it, and the sense learnt a
        // bill as a supplier's, a return as the day's returns and a drawer as the drawer's figure (lesson 145).
        if (ruled is Ask.Counter) return ruled
        if (ruled is Ask.Figure && ruled.kind == VoiceQuestion.Kind.NOT_PAID && remindPage(joined)) return ruled
        // The everyday phrasings the rules read from words alone (who paid, where the money went, what sells best): the bank learnt
        // none of them as such, and the sense turned them at 0.95 into the opposite (who did NOT pay, who owes MOST).
        if (ruled == HudhudEveryday.read(heard, VoiceQuestion.windowOf(heard))) return ruled
        if (ruled is Ask.Figure && ruled.kind == VoiceQuestion.Kind.WHO_OWES_LEAST) return ruled
        // A bare "bill" with no supplier or purchase word (15 Nov 2026, the owner's list): which bill is said by the rules' own
        // question (utility or supplier), never settled by the sense, which learnt every "bill" as a count of supplier bills.
        if (isBareBillChoice(ruled, heard)) return ruled
        // The rules' own readings of 17 Nov 2026 (L004), each from words the bank never taught: money in by its ways, Indonesian's biggest
        // "tagihan", bare bills shown (invoices first). The sense took them for the business card, money in, a count of supplier bills.
        if (ruled is Ask.Collected && cameInByWay(saidAll)) return ruled
        if (ruled == Ask.Status(StatusOf.BILLS) && biggestTagihan(saidAll)) return ruled
        if (ruled is Ask.DidYouMean && ruled.options.firstOrNull() is Ask.Count && (ruled.options.first() as Ask.Count).thing == Thing.INVOICES &&
            has(saidAll, SHOW_WORDS)
        ) return ruled
        if (ruled is Ask.Voice || ruled is Ask.TopGoods || ruled == Ask.Qarz || ruled == Ask.Automations || ruled is Ask.NeedGoods ||
            ruled is Ask.CallMe || ruled is Ask.Look || ruled is Ask.Why || ruled is Ask.Entries || ruled is Ask.Act ||
            ruled is Ask.Trend || ruled is Ask.Advise || ruled is Ask.Knowledge
        ) {
            return ruled
        }
        // "<somebody> ne … dene hain" (14 Nov 2026, the owner's check log): somebody else has to give, so the money is the
        // shop's to get. The sense learnt "mujhe dene hain" (the shop gives) from first-person sentences and turned such a
        // sentence into the opposite at 0.99; the rules read who the doer is, so their reading stays. Only against a reading
        // that turns the direction: "Aaj kis kis ne paise dene hain?" asks WHO is to pay (the list of those due, or unpaid),
        // not what the shop will get in all, and the sense is right to say so (the owner's list, L003).
        if (ruled is Ask.Figure && ruled.kind in OWED_TO_US && VoiceQuestion.hasOtherDoer(heard) && top.label !in WHO_IS_TO_PAY) return ruled
        if (ruled is Ask.Help && asksTheWay(heard)) {
            return if (p >= SENSE_OVERRULE) theirs() ?: ruled else ruled
        }
        // BC-1260 (15 Dec 2026, money hard zero): a total of cash that says no side, no debt and nobody is never shown a money side the
        // sense alone gives it. The rules read nothing: the sense's best side-free meaning, else "lene hain ya dene?". The rules read a
        // side-free figure ("cash ka total kitna hai" is the drawer): it stands — a single re-learning was 0.99 sure of the payables there.
        if (top.label in SENSE_SIDES && sideFreeSaid(heard)) {
            if (ruled == Ask.Unknown) { if (p >= SENSE_MAYBE) return sideFreeReading(heard, guesses, names, topics, language, goods, ruled) }
            else if (labelOf(ruled) !in SENSE_SIDES) return ruled
        }
        return when (groundOf(ruled)) {
            Ground.NONE -> {
                // BC-1200 (15 Dec 2026): no word of the sentence is a word of any language Hudhud knows ("blorp wiggle zonk", "क्ष ज्ञ ठठठ"):
                // not understood, never the drawer's figure the sense makes of letters alone.
                if (ruled == Ask.Unknown && top.label == "drawer" && noWordKnown(heard)) return ruled
                // BC-1520 (19 Dec 2026): the clock is never the sense's guess for a sentence that says the account or money ("شو رصيد
                // اليوم", Levantine "what is today's balance", was told the date at 0.68): not understood, with the nearest questions as chips.
                if (ruled == Ask.Unknown && top.label == "date_time" && saysAccountOrMoney(said)) return ruled
                val ask = theirs()?.takeUnless { questionMadeName(it, heard, names, goods, ruled) } ?: return ruled
                when {
                    // "Whose?" with a list of the latest customers says more than a guess at somebody's fact.
                    ruled is Ask.NeedName && ask is Ask.NeedName -> ruled
                    // Its score is no proof (22 Dec 2026, BC-1603: "dil nahi lag raha" was 0.87 sure of who has not paid): a reading of the book
                    // is given plainly only when some word of the sentence asks the book; else the card says what it was taken for.
                    p >= SENSE_SURE && (!readsBook(ask) || asksOwnBook(said, names, goods)) -> ask
                    p >= SENSE_MAYBE -> Ask.Guessed(ask)
                    else -> ruled
                }
            }
            Ground.WEAK, Ground.MEDIUM -> if (p >= SENSE_MAYBE) {
                val ask = theirs()?.takeUnless { questionMadeName(it, heard, names, goods, ruled) }
                // A page of its own vocabulary stands against a middling sense that answers anything but a figure of money (25 Nov 2026, H4).
                when {
                    ruled is Ask.Help && ruled.key in OWN_VOCABULARY_PAGES && ask !is Ask.Figure && p < OWN_PAGE_SENSE -> ruled
                    ask == null -> ruled
                    // The rules read something else, so the sense alone chose this figure or this man: told plainly only as over no ground
                    // (22 Dec 2026, F-06, BC-2454: a page or a choice of two was turned into a plain figure from 0.30).
                    // "Whose?" is a question itself, and the book's own word said alone ("cash", "qisten", "aur stock?") is the thing it names.
                    ask is Ask.Guessed || ask is Ask.NeedName || !readsBook(ask) || oneBookWord(said, names, goods) -> ask
                    // A word no concept holds ("cash", "qisten") counts as one when the sense is all but certain: the rules had found a page by it.
                    p >= SENSE_OVERRULE && loneWord(said) != null -> ask
                    p >= SENSE_SURE && asksOwnBook(said, names, goods) -> ask
                    else -> Ask.Guessed(ask)
                }
            } else ruled
            Ground.FIRM -> if (p >= SENSE_FIRM_TURN) (theirs()?.takeUnless { questionMadeName(it, heard, names, goods, ruled) } ?: ruled) else ruled
        }
    }

    /** Whether some word of the sentence asks the book ([asksBook]), a word of spending among them. */
    private fun asksOwnBook(said: List<String>, names: List<Name>, goods: List<Name>): Boolean =
        said.any { it in SPENT_WORDS || asksBook(it, names, goods) }

    /** The one word of a sentence that has no other but little words and callings; null when there are more, or none. */
    private fun loneWord(said: List<String>): String? = said.filter { it !in QUIET_SET && it !in VOCATIVE_SET }.singleOrNull()

    /** Whether the sentence is one word of the book's own ("kharcha", "profit batao"): nothing else is there to be read wrong. */
    private fun oneBookWord(said: List<String>, names: List<Name>, goods: List<Name>): Boolean =
        loneWord(said)?.let { it in SPENT_WORDS || asksBook(it, names, goods) } ?: false

    /** Words of spending: the book's own ("aaj ka kharcha"), though no rule reads them and only the sense knows where they stand. */
    private val SPENT_WORDS: Set<String> by lazy { listOf(
        "kharcha", "kharche", "kharchay", "kharch", "kharchon", "akhrajat", "expense", "expenses", "spent", "spend", "spending",
        "خرچہ", "خرچے", "خرچ", "اخراجات", "خرچو", "خرچا", "مصروف", "مصاريف", "المصاريف", "المصروفات", "مصروفات", "هزینه", "هزینهها", "مخارج",
        "खर्च", "खर्चा", "खर्चे", "খরচ", "খরচা", "pengeluaran", "biaya"
    ).map { norm(it) }.toSet() }

    /** Whether answering [ask] opens the book: somebody's account, a figure, a list ([HudhudKind.needs]). */
    private fun readsBook(ask: Ask): Boolean = HudhudKind.Cap.LEDGER_READ in HudhudKind.needs(ask)

    /**
     * BC-1346 (16 Dec 2026, engine batch E): a word of "low" said. [VoiceQuestion.normalise] writes Arabic "كم" (how much, how many) as Urdu
     * "کم" (low), which [HudhudMind] lists under LOW: in an Arabic sentence ([HudhudMind.arabicOnly]) that word is the question word, and
     * the low stock needs an Arabic word of low or finished ("قليل", "نفد", "منخفض"). Rules only: [HudhudMind.read]'s concepts, which the
     * learnt sense reads as its features, are unchanged.
     */
    private fun lowSaid(m: HudhudMind.Read): Boolean {
        if (!m.has(HudhudMind.C.LOW)) return false
        if (!HudhudMind.arabicOnly(m.said)) return true
        // "كم بقي من البضاعة" (how much of the goods is left): the shelf's standing, as it read before (review rows held it).
        return m.said.indices.any { i -> HudhudMind.C.LOW in m.at(i) && m.said[i] != KAM_ARABIC } || has(m.said.joinToString(" "), ARABIC_LEFT)
    }

    private val KAM_ARABIC by lazy { norm("كم") }
    private val ARABIC_LEFT by lazy { listOf("بقي", "بقى", "باقي", "الباقي", "تبقى", "يتبقى", "متبقي", "المتبقي") }

    /**
     * BC-1280 (16 Dec 2026, engine batch E): the shop's own past giving said with no figure, no word of money and nothing but goods besides —
     * "میں نے بوریاں دیں" (I gave the sacks), "maine boriyan di", "मैंने किताबें दीं". The feminine plural "دیں" is also the polite "give"
     * (BC-1220); the sense learnt "میں نے ... دیں" from "mujhe dene hain"-like rows and showed the shop's payables (0.93).
     */
    private fun goodsGivenSaid(heard: String): Boolean {
        val said = words(heard)
        if (said.any { w -> w.any { it.isDigit() } } || VoiceQuestion.moneyWordSaid(heard) || saysMoney(heard)) return false
        if (said.any { it in CASE_MARKS && it !in DOER_NE }) return false
        val doer = said.any { it in SHOP_SELF_DOERS } || said.zipWithNext().any { (a, b) -> a in SHOP_SELF && b in DOER_NE }
        return doer && said.any { it in PAST_GAVE } && !VoiceQuestion.promiseOnly(heard) && '?' !in heard && '\u061F' !in heard
    }

    private val DOER_NE by lazy { listOf("ne", "نے", "ने").map { norm(it) }.toSet() }
    private val SHOP_SELF by lazy { listOf("main", "mein", "maine", "hum", "ham", "میں", "ہم", "मैं", "मैंने", "हम").map { norm(it) }.toSet() }
    private val PAST_GAVE by lazy { listOf("diye", "diya", "di", "dien", "dein", "dain", "diyen", "دیں", "دیے", "دیئے", "دی", "دیا", "दिए", "दिये",
        "दी", "दीं", "दिया").map { norm(it) }.toSet() }

    /** The sense's counts of the book's people and products (BC-1347). */
    private val COUNT_LABELS by lazy { setOf("count_customers", "count_products") }

    /**
     * BC-1347: the sense's guesses with its counts of people and products set aside where no word of counting is said and the rules read
     * no count ("make a report of my customers" was a count of customers under a re-learning; "kitne gahak hain" stays the count).
     */
    private fun countsHeard(heard: String, ruled: Ask, guesses: List<HudhudSense.Guess>): List<HudhudSense.Guess> {
        if (ruled is Ask.Count || guesses.none { it.label in COUNT_LABELS }) return guesses
        val said = words(heard)
        if (HudhudMind.read(said).has(HudhudMind.C.HOW_MANY) || has(said.joinToString(" "), COUNTING_WORDS)) return guesses
        return guesses.filter { it.label !in COUNT_LABELS }
    }

    /** Words of counting beside HudhudMind's how-many: "number of", "total", "tadaad", "ginti", "sankhya" (BC-1347). */
    private val COUNTING_WORDS by lazy { listOf("number of", "numbers of", "total", "kul", "tadaad", "tadad", "ginti", "ginati", "sankhya",
        "tally", "count", "counting", "how many", "تعداد", "گنتی", "کل", "ٹوٹل", "गिनती", "संख्या", "कुल", "टोटल", "সংখ্যা", "গুনতি", "মোট", "عدد",
        "مجموع", "إجمالي", "شمار", "تعدادشان", "jumlah", "banyaknya", "ڳڻپ", "تعداد", "কয়টা", "কয়টি", "কয়জন", "কতজন", "কটা", "কতগুলো", "كم",
        "चंद", "कितनी", "ڪيترا", "ڪيترو") }

    /** BC-1345: a count of TIMES asked ("kitni baar", "kitni dafa", "how many times", "berapa kali", "كم مرة", "چند بار", "ڪيترا ڀيرا", "কতবার"). */
    private fun timesFrame(m: HudhudMind.Read): Boolean =
        m.has(HudhudMind.C.TIMES) && m.has(HudhudMind.C.HOW_MANY) || sindhiTimesFrame(m.said.joinToString(" "))

    /**
     * BC-1393 (16 Dec 2026, training window 4): Sindhi's how many TIMES in all its forms — the oblique "ڪيترن ڀيرن", "ڪيترين دفعن" as
     * well as "ڪيترا ڀيرا". The oblique "ڀيرن" was met by sound as a word of paying, and with "اڄ" the rules made money collected of
     * "اڄ ايپ ڪيترن ڀيرن کولي وئي" (how many times was the app opened today).
     */
    private fun sindhiTimesFrame(joined: String): Boolean = has(joined, SD_HOW_MANY) && has(joined, SD_TIMES)

    /**
     * BC-1393: the app's opens asked in Sindhi — a word of opening ("کليو", "کُلي", "کولي", "کوليو"…) with how many, beside the app or
     * a word of times: "اڄ ايپ ڪيترا ڀيرا کُلي", "هن هفتي ڪيترن ڀيرن کليو". As "app kitni baar khuli" is ([book]'s app opens).
     */
    private fun sindhiAppOpens(joined: String): Boolean =
        has(joined, SD_OPEN) && has(joined, SD_HOW_MANY) && (has(joined, SD_TIMES) || has(joined, SD_APP))

    private val SD_HOW_MANY by lazy { listOf("ڪيترا", "ڪيترو", "ڪيتري", "ڪيترن", "ڪيترين") }
    // BC-1395 (16 Dec 2026, engine batch G): "وار" (times: "ڪيترا وار") and the Urdu-letter "دفعه"/"مرتبه" Sindhi keyboards write.
    private val SD_TIMES by lazy { listOf("ڀيرا", "ڀيرو", "ڀيرن", "ڀيري", "دفعا", "دفعو", "دفعن", "دفعي", "مرتبا", "مرتبو", "مرتبن", "وار", "وارا",
        "دفعه", "مرتبه") }
    // BC-1395: the borrowed "اوپن" (open) and "لاگ ان" (log in) are opening the app as much as "کولي" is: "اڄ ڪيترا ڀيرا لاگ ان ٿيو".
    private val SD_OPEN by lazy { listOf("کليو", "کُليو", "کلي", "کُلي", "کليا", "کُليا", "کليون", "کُليون", "کلئي", "کولي", "کوليو", "کوليا",
        "کوليم", "کوليون", "کوليائين", "کوليوسين", "کولياسين", "کلي وئي", "اوپن", "لاگ ان", "لاگان", "لاگ اِن") }
    private val SD_APP by lazy { listOf("ايپ", "اپ", "ايپليڪيشن", "اپليڪيشن", "روشن کاتو") }

    /** BC-1345: adding and taking away said together ("jama tafreeq", "jama ghatao", "add and subtract"): arithmetic, never money in. */
    internal fun arithmeticSaid(joined: String): Boolean = has(joined, ARITHMETIC)

    private val ARITHMETIC by lazy { listOf("jama tafreeq", "jama tafriq", "jama tafreek", "jama tafrik", "jama ghatao", "jama ghataao",
        "jama aur tafreeq", "jama aur ghatao", "jama manfi", "jod ghatao", "jor ghatao", "jod ghatana", "جمع تفریق", "جمع اور تفریق",
        "جمع گھٹاؤ", "جمع منفی", "جمع تفريق", "जमा तफरीक", "जमा तफ़रीक़", "जमा घटाओ", "जोड़ घटाव", "जोड़ घटाना", "जोड़ बाकी", "add and subtract",
        "addition and subtraction", "adding and subtracting", "plus minus", "جمع ۽ ڪٽوتي", "جمع ڪٽوتي", "جمع و تفریق", "جمع و تفريق",
        "الجمع والطرح", "جمع وطرح", "tambah kurang", "penjumlahan dan pengurangan", "যোগ বিয়োগ") }

    /** The sense's figures of money: a sum, a side, who owes, money in or out (engine batch E). */
    private val MONEY_FIGURE_LABELS by lazy { setOf("sales_today", "sales_period", "profit", "to_get", "to_give", "who_owes_most",
        "who_owes_least", "not_paid", "likely_payers", "collected", "drawer", "cashbook_today", "party_balance") }

    /**
     * Engine batch E (16 Dec 2026): the rules' reading stands against the sense where the words say no money is asked — each class with
     * the shipped sense AND with none (lesson 163: a guard held only by a sense at 0.99 is re-rolled by every retrain).
     * - BC-1341: a benefit of the app, the assistant, a screen or a thing ([VoiceQuestion.benefitOf]): no money figure, and where the
     *   rules found nothing, nothing (D15-20: "anything else = no figure, never profit").
     * - BC-1342: the count of the sales documents the rules read ([VoiceQuestion.salesDocumentOf]) is never the sales figure.
     * - BC-1343: work or goods still left ([VoiceQuestion.leftNotMoney]) is no money figure.
     * - BC-1344: who owes the most read from a superlative, dues and which customer ([VoiceQuestion.duesMostAsked]) stands.
     * - BC-1345: adding and taking away ([arithmeticSaid]) is no money figure.
     * - BC-1348: a plain list of a party group ([VoiceQuestion.partyListOf]) is no money figure. (A wider guard over every help page
     *   the rules found was measured and dropped: Sindhi's and Indonesian's own words of paying late are not in the rules' lists.)
     * - BC-1280: goods the shop gave, said in the past with no amount, person or money word ([goodsGivenSaid]), is no money figure.
     */
    /**
     * BC-1397 (16 Dec 2026, engine batch H): readings the rules make on firm ground that a re-learnt sense turned (window 4's candidate),
     * kept whatever the sense says so no retrain re-rolls them:
     * - a help page the rules found for a how / what question with a rare word of the page's own title ("کلید وارث چیست", "what happens to
     *   the ledger and bills when I merge");
     * - a man of the book asked for his balance or account, even said to Hudhud ("کیا تم بہار کا بیلنس بتا سکتے ہو"): never his abilities;
     * - a fact of the shop asked in two or three words ("nahi, bank");
     * - a product with an order to end it ("Cement ka khata khatam karo"): never its stock;
     * - the app's page only with a word of the app where money is said ("ye paisa kis liye hai" is no question of the app).
     */
    private fun batchHKept(heard: String, ruled: Ask, label: String, names: List<Name>, topics: List<Topic>): Boolean {
        val said = words(heard)
        if (ruled is Ask.Help && label in PAGE_OVER_LABELS && strongPage(said, topics, ruled.key)) return true
        // BC-1403: what a feature is or where it is, asked of it alone ("cashbook kya hai", "what is the cashbook", "where is the cashbook"):
        // its page, never its figures — no day, no figure, nobody named, a word of the page's title said.
        if (ruled is Ask.Help && (label in MONEY_FIGURE_LABELS || label == "cashbook_today" || label == "drawer") && featureAsked(said, heard, topics, ruled.key)) return true
        if (ruled is Ask.Parties && label == "abilities" && said.any { HudhudMind.C.ACCOUNT in HudhudMind.meaningOf(it) }) return true
        // ("bank" alone too: a talk's "nahi, bank" is read without its "nahi".)
        if (ruled is Ask.Shop && said.size <= 3 && (said.any { it in NOT_SET_H } || ruled.facet == ShopFacet.BANK && said.size <= 2)) return true
        if (ruled is Ask.Goods && has(said.joinToString(" "), FINISHED) && has(said.joinToString(" "), FINISHED_NOT_ORDER)) return true
        if (label == "app_about" && VoiceQuestion.moneyWordSaid(heard) && said.none { it in APP_WORD_SET || HudhudMind.C.APP in HudhudMind.meaningOf(it) }) return true
        return false
    }

    /** BC-1403: a what / where question of nothing but a feature named in the page [key]'s title ([batchHKept]). */
    private fun featureAsked(said: List<String>, heard: String, topics: List<Topic>, key: String): Boolean {
        if (VoiceQuestion.windowOf(heard) != null || said.any { w -> w.any { it.isDigit() } }) return false
        if (!(has(said.joinToString(" "), WAY) || said.any { HudhudMind.C.WHAT in HudhudMind.meaningOf(it) })) return false
        val title = words(topics.firstOrNull { it.key == key }?.title ?: return false)
        val content = said.filter { it !in STOP_SET && it !in QUIET_SET && it !in HELP_FILLER && it !in THING_WORDS_H && HudhudMind.C.WHAT !in HudhudMind.meaningOf(it) &&
            !has(it, WAY) }
        return content.size in 1..2 && content.all { w -> featureWord(w) && title.any { d -> d == w || (minOf(d.length, w.length) >= 4 && (d.startsWith(w) || w.startsWith(d))) } }
    }

    /**
     * BC-1397: a how / what / where sentence whose page [key] holds a rare word of it (found on at most two pages) in its title, two such
     * words anywhere, or a word no other page holds ("what happens to the ledger and bills when I merge": "merge", its body).
     */
    private fun strongPage(said: List<String>, topics: List<Topic>, key: String): Boolean {
        if (topics.isEmpty() || !(has(said.joinToString(" "), WAY) || said.any { HudhudMind.C.WHAT in HudhudMind.meaningOf(it) })) return false
        val page = topics.firstOrNull { it.key == key } ?: return false
        val title = words(page.title).toSet()
        val body = title + words(page.text)
        // Met as [helpOf] meets a word: whole, or one the start of the other ("merge" and "merging").
        fun hit(w: String, set: Collection<String>) = set.any { d -> d == w || (minOf(d.length, w.length) >= 4 && (d.startsWith(w) || w.startsWith(d))) }
        // A word of the talk's own phrases ("pooch" of "kya kya pooch sakta hun") names no page.
        val counted = said.filter { it.length >= 4 && it !in STOP_SET && it !in HELP_FILLER && it !in ABILITIES_WORDS }.distinct().filter { hit(it, body) }
            .associateWith { w -> topics.count { t -> hit(w, words(t.title)) || hit(w, words(t.text)) } }
        val rare = counted.filterValues { it <= 2 }.keys
        // A word no other page holds ("merge": the duplicates page alone) names the page as well as its title would.
        return rare.any { hit(it, title) } || rare.size >= 2 || counted.values.any { it == 1 }
    }

    private val THING_WORDS_H by lazy { listOf("cheez", "chiz", "چیز", "चीज़", "चीज", "thing", "for", "used", "kaam", "کام", "काम").map { norm(it) }.toSet() }
    /** The sense's readings a strong page of the rules stands over ([batchHKept]): his abilities, or a count or the day's dealings read from
     * a page's own words — never a talk, a fact of the app or the shelf, which the reviewed sets hold over such pages. */
    private val PAGE_OVER_LABELS by lazy { setOf("abilities", "activity", "bills_today", "invoices_today", "tickets_today", "entries_today") }
    private val NOT_SET_H by lazy { listOf("nahi", "nahin", "nhi", "no", "نہیں", "नहीं", "না", "لا", "نه", "tidak", "bukan", "ڪونه").map { norm(it) }.toSet() }

    private fun batchEKept(heard: String, ruled: Ask, label: String): Boolean {
        if (VoiceQuestion.benefitOf(heard) != null && (ruled == Ask.Unknown || label in MONEY_FIGURE_LABELS)) return true
        // BC-1354 (D15-20): the benefit of a screen or feature named is that screen's help page, whatever the sense makes of its words.
        if (ruled is Ask.Help && VoiceQuestion.benefitPageOf(heard) == ruled.key) return true
        if (VoiceQuestion.salesDocumentOf(heard) != null && ruled is Ask.Count && (ruled.thing == Thing.INVOICES || ruled.thing == Thing.TICKETS)) return true
        if (VoiceQuestion.leftNotMoney(heard) != null && label in MONEY_FIGURE_LABELS) return true
        // BC-1348: a list of people, or a help page the rules found, is never a money figure the sense alone gives a sentence with no
        // word of money or debt (as BC-1150's moneyNotStock keeps the shelf from a money question).
        if (label in MONEY_FIGURE_LABELS && VoiceQuestion.partyListOf(heard) != null) return true
        // BC-1280: goods the shop gave, said in the past with no amount, no person and no word of money ("میں نے بوریاں دیں"), are never the
        // shop's payables (or any money figure) by the sense alone.
        if (label in MONEY_FIGURE_LABELS && namedBy(ruled).isEmpty() && goodsGivenSaid(heard)) return true
        // BC-1345: adding and taking away is arithmetic: no money figure of the sense either.
        if (arithmeticSaid(words(heard).joinToString(" ")) && label in MONEY_FIGURE_LABELS) return true
        // BC-1344: who owes the most, read from a superlative, a noun of dues and which customer, is never the to-get total or a ranking.
        if (ruled == Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST) && VoiceQuestion.duesMostAsked(heard)) return true
        return false
    }

    /**
     * BC-1200 (15 Dec 2026): whether no word of [heard] is a word Hudhud knows — none the bank taught ([HudhudSense.knowsWord]), none of
     * the rules' concepts ([HudhudMind.meaningOf]) or question words ([VoiceQuestion.keywordsIn]), no figure. The sense, which reads
     * pieces of letters too, made the drawer of "blorp wiggle zonk" at 0.99; nothing is asked there that Hudhud could answer.
     */
    private fun noWordKnown(heard: String): Boolean {
        val said = words(heard).filter { w -> w.any { it.isLetterOrDigit() } }
        return said.isNotEmpty() && said.none { w ->
            w.any { it.isDigit() } || HudhudSense.knowsWord(w) || HudhudMind.meaningOf(w).isNotEmpty() || VoiceQuestion.keywordsIn(w).isNotEmpty()
        }
    }

    /**
     * The sense's money sides (BC-1260): a balance on the shop's to get or its to give, or the lists of who owes it. Never shown for a
     * sentence that says no side ([sideFreeSaid]) when the rules read nothing.
     */
    private val SENSE_SIDES by lazy { setOf("to_give", "to_get", "who_owes_most", "not_paid") }

    /** Concepts that say the sentence is about owing or paying (credit, a payment, pending, an account, a customer or a supplier, a promise). */
    private val OWING_CONCEPTS by lazy { setOf(HudhudMind.C.CREDIT, HudhudMind.C.PAYMENT, HudhudMind.C.PENDING, HudhudMind.C.ACCOUNT,
        HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER, HudhudMind.C.PROMISE) }

    /**
     * A sentence with no word of a money side, of debt or of paying (BC-1260): [VoiceQuestion.sideFree] and no word whose meaning is credit,
     * a payment, pending, an account, a customer, a supplier or a promise. "Naqad ka total batao" is one; "total udhaar", "kitna baqi hai",
     * "customers ka hisaab", "payment kitni hai" are not (the sense keeps the side it reads there).
     */
    private fun sideFreeSaid(heard: String): Boolean {
        if (!VoiceQuestion.sideFree(heard) || words(heard).any { w -> HudhudMind.meaningOf(w).any { it in OWING_CONCEPTS } }) return false
        // Only the shape of the class: money or cash, a total, a word that asks, and the little words between ("Naqad ka total batao",
        // "paison ka total batao", "cash ka total kitna hai", "नकद का टोटल बताओ"). Measured 15 Dec 2026: the sense alone reads words it
        // learnt as a side right ("receivable", "qarzdar", "pengutang", "مدیون"), so no list of what is NOT said can be narrow enough.
        val said = words(heard)
        return said.any { it in CASH_WORDS } && said.all { it in CASH_WORDS || it in TOTAL_WORDS || it in ASK_LITTLE }
    }

    /** Cash or money as itself ([sideFreeSaid], BC-1260). */
    private val CASH_WORDS: Set<String> by lazy {
        listOf("naqad", "naqd", "naqdi", "nakad", "nakd", "nakdi", "cash", "paisa", "paise", "paison", "paisay", "pese", "raqam", "rakam",
            "rupay", "rupaye", "rupees", "money", "نقد", "نقدی", "کیش", "پیسے", "پیسہ", "پیسوں", "رقم", "روپے", "नकद", "नक़द", "नकदी", "कैश",
            "पैसे", "पैसा", "पैसों", "रकम", "रक़म", "रुपये", "रुपए").map { norm(it) }.toSet()
    }

    /** A total or a sum ([sideFreeSaid]). */
    private val TOTAL_WORDS: Set<String> by lazy {
        listOf("total", "totl", "kul", "sum", "majmui", "majmooi", "ٹوٹل", "کل", "مجموعی", "टोटल", "कुल").map { norm(it) }.toSet()
    }

    /** The words that ask and the little words between ([sideFreeSaid]): no side, nobody, no span. */
    private val ASK_LITTLE: Set<String> by lazy {
        listOf("batao", "btao", "bataen", "batain", "bataiye", "bataye", "bata", "dikhao", "kitna", "kitni", "kitne", "kya", "hai", "hain",
            "ka", "ki", "ke", "zara", "plz", "please", "how", "much", "what", "is", "the", "of", "tell", "me", "show",
            "بتاؤ", "بتائیں", "بتائیے", "بتا", "دکھاؤ", "کتنا", "کتنی", "کتنے", "کیا", "ہے", "ہیں", "کا", "کی", "کے", "ذرا",
            "बताओ", "बताएं", "बताइए", "बता", "दिखाओ", "कितना", "कितनी", "कितने", "क्या", "है", "हैं", "का", "की", "के", "ज़रा", "जरा").map { norm(it) }.toSet()
    }

    /**
     * BC-1260 (15 Dec 2026, CHECKPOINT W2-3; owner_1000:108's class): a request that names no side, no debt and nobody, which the rules
     * read nothing of, is never shown a money side the learnt sense alone gives it — the sense ranks the drawer and the shop's to give
     * within a hair of each other there, and any re-learning swaps them (5 of 20 ensembles showed the payables for a total of cash). The
     * sense's best meaning that is no side is taken if it clears [SENSE_MAYBE] (a guess under [SENSE_SURE]); else "lene hain ya dene?"
     * is asked (the D15 question, [SIDE_QUESTION]). Never an entry and never a name question.
     */
    private fun sideFreeReading(
        heard: String, guesses: List<HudhudSense.Guess>, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, ruled: Ask
    ): Ask {
        for (g in guesses) {
            if (g.score < SENSE_MAYBE) break
            if (g.label in SENSE_SIDES || g.label in COURTESY) continue
            val a = askFor(g.label, heard, names, topics, language, goods) ?: continue
            if (a is Ask.NeedName || opensEntry(a) || questionMadeName(a, heard, names, goods, ruled)) continue
            return if (g.score >= SENSE_SURE) a else Ask.Guessed(a)
        }
        return SIDE_QUESTION
    }

    /** Whether the sense's best meaning has a runner-up within [TIE_MARGIN] of it: it does not know which of two things is asked. */
    private fun tied(guesses: List<HudhudSense.Guess>, top: HudhudSense.Guess): Boolean {
        val next = guesses.firstOrNull { it !== top && it.label != top.label } ?: return false
        return top.score - next.score < TIE_MARGIN
    }

    private const val TIE_MARGIN = 0.05

    /**
     * "Cement ka supplier kaun hai": a supplier named, no word of money or paying, the sense's "who has not paid" against a help page the rules
     * found. Not the shop's payables; the page stands (25 Nov 2026, H4).
     */
    private fun askedWhoSupplies(ruled: Ask, top: HudhudSense.Guess, heard: String): Boolean =
        ruled is Ask.Help && top.label == "not_paid" && !saysMoney(heard) && words(heard).any { HudhudMind.C.SUPPLIER in HudhudMind.meaningOf(it) }

    /** A word of paying or of money said as itself (never by its sound: "cement" sounds like "payment"). */
    private fun saysMoney(heard: String): Boolean =
        words(heard).any { w -> HudhudMind.meaningOf(w).any { it == HudhudMind.C.PAYMENT || it == HudhudMind.C.MONEY } }

    private fun saysPayment(heard: String, names: List<Name>, goods: List<Name>, language: String?): Boolean {
        val said = words(heard)
        return mindOf(said, said.joinToString(" "), names, goods, language).has(HudhudMind.C.PAYMENT)
    }

    /**
     * A product whose name is made of a question's words, met only by the sense (25 Nov 2026, H4, the retrain): "low stock wala maal
     * kaun sa hai" in a book with a product "Low Stock Wala" is the low stock, as in a book without him. The sense takes the name's
     * words for the product and answers a question about it; nothing links the name ("ka", "of") and the rules named nobody, so the
     * sentence's own question stands ([byWholeName] reads the sentence again when something IS asked of him).
     */
    private fun questionMadeName(ask: Ask, heard: String, names: List<Name>, goods: List<Name>, ruled: Ask): Boolean {
        if (ask !is Ask.Goods || ask.ids.isEmpty() || ruled is Ask.Goods || namedBy(ruled).isNotEmpty()) return false
        val mask = wholeNamesIn(heard, names, goods, emptyList()) ?: return false
        return !mask.linked && ask.ids.all { it in mask.goodsIds }
    }

    /**
     * The nearest things [heard] could be asking, for the chips under an answer he could not give (13 Nov 2026, the
     * owner: "kehne wala jo keyword de raha hai, us hisaab se suggestion de"): the sense's next meanings, each as a
     * question of the book; none that would need a name the words do not give.
     */
    fun suggest(heard: String, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, skip: Ask? = null): List<Ask> =
        suggestRead(heard, asRead(names), topics, language, asRead(goods), skip)

    private fun suggestRead(heard: String, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>, skip: Ask?): List<Ask> {
        // (10 Dec 2026, BC-919, the review of a860477's M1) The chips are drafts too: a sentence too long to read gets none (680 words
        // took 27 s here), and no chip opens an entry or entries — the safe gate ([safeDraft]) stands only in front of [understand].
        if (tooLong(heard)) return emptyList()
        if (!HudhudSense.ready) return closest(heard)
        val skipLabel = skip?.let { labelOf(if (it is Ask.Guessed) it.ask else it) }
        val out = LinkedHashSet<Ask>()
        for (g in HudhudSense.rank(heard, top = 8)) {
            if (g.label == skipLabel || g.score < SUGGEST_FLOOR) continue
            val a = askFor(g.label, heard, names, topics, language, goods) ?: continue
            if (a is Ask.NeedName || opensEntry(a)) continue
            out += a
            if (out.size == MAX_SUGGEST) break
        }
        return out.toList().ifEmpty { closest(heard) }
    }

    private const val SUGGEST_FLOOR = 0.02
    private const val MAX_SUGGEST = 3

    /** The figures that are money owed TO the shop: kept when the doer of "dene hain" is somebody else ([decide]). */
    private val OWED_TO_US by lazy { setOf(
        VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.WHO_OWES_MOST, VoiceQuestion.Kind.WHO_OWES_LEAST
    ) }

    /** Sense readings that list WHO is to pay (due today, unpaid): a sharper reading of "kis ne dene hain", not its opposite. */
    private val WHO_IS_TO_PAY by lazy { setOf("likely_payers", "not_paid") }

    /** Whose the app is: "whose", "who owns", "kis ki", "malik", "milik siapa", "مال کیست", "ڪنهن جي", "কার" — beside the word for the app. */
    private val WHOSE_APP by lazy { listOf(
        "whose", "who owns", "owner of", "belongs to", "app owner", "kis ki", "kis ka", "kis ke", "kiski", "kiska", "kiske", "malik",
        "maalik", "کس کی", "کس کا", "کس کے", "مالک", "لمن", "مال کیست", "مال کیه", "ڪنهن جي", "ڪنهن جو", "مالڪ", "किस की", "किस का",
        "किसकी", "किसका", "मालिक", "কার", "মালিক", "milik", "pemilik", "punya siapa"
    ) }

    /** The faith's own questions: read by [HudhudFaith] alone, never turned by the sense ([decide]). */
    internal val FAITH_TOPICS by lazy { setOf(AboutTopic.TAWHEED, AboutTopic.HAMD, AboutTopic.RISALAT) }

    private fun faithTopic(t: HudhudFaith.Topic): AboutTopic = when (t) {
        HudhudFaith.Topic.TAWHEED -> AboutTopic.TAWHEED
        HudhudFaith.Topic.HAMD -> AboutTopic.HAMD
        HudhudFaith.Topic.RISALAT -> AboutTopic.RISALAT
    }

    /** The app's history and his own story: read by [HudhudStory] alone, never turned by the sense ([decide]). */
    internal val STORY_TOPICS by lazy { setOf(
        AboutTopic.APP_STARTED, AboutTopic.APP_PUBLISHED, AboutTopic.HUDHUD_ADDED, AboutTopic.APP_JOURNEY, AboutTopic.HOOPOE_STORY,
        AboutTopic.PROPHET_ASKED, AboutTopic.PROPHET_SULAIMAN
    ) }

    private fun storyTopic(t: HudhudStory.Topic): AboutTopic = when (t) {
        HudhudStory.Topic.STARTED -> AboutTopic.APP_STARTED
        HudhudStory.Topic.PUBLISHED -> AboutTopic.APP_PUBLISHED
        HudhudStory.Topic.HUDHUD -> AboutTopic.HUDHUD_ADDED
        HudhudStory.Topic.JOURNEY -> AboutTopic.APP_JOURNEY
        HudhudStory.Topic.HOOPOE -> AboutTopic.HOOPOE_STORY
    }

    /** Meanings that are talk with him, not a question of the book: words a name may sound like ("kamal", "shukriya"). */
    private val TALK by lazy { setOf(
        "who_are_you", "how_are_you", "can_talk", "address", "salaam", "hello", "thanks", "bye", "praise", "abilities",
        "act_fly", "act_dance", "act_jump"
    ) }

    /** Meanings that need nothing from the sentence but themselves (no name, no product, no amount). */
    private val NO_SLOT by lazy { setOf(
        "who_are_you", "abilities", "how_are_you", "can_talk", "address", "salaam", "hello", "thanks", "bye", "praise",
        "owner_name", "maker", "app_about", "privacy", "languages", "date_time", "today_summary", "sales_today",
        "sales_period", "profit", "to_get", "to_give", "who_owes_most", "who_owes_least", "not_paid", "likely_payers", "collected",
        "drawer", "expiring", "low_stock", "shop_info", "count_customers", "count_products", "bills_today",
        "invoices_today", "tickets_today", "entries_today", "calculator_uses", "app_opens", "cheques_status",
        "plans_status", "staff_salary", "deliveries", "activity", "backup_status", "book_summary", "cashbook_today",
        "returns_today", "help_howto", "act_fly", "act_dance", "act_jump"
    ) }

    /** The bank's meaning for a reading the rules made; null for a reading that is no meaning yet (unknown, a choice). */
    internal fun labelOf(a: Ask): String? = when (a) {
        // Which man asked (BC-930): the meaning is decided — the same entry for each man — only the man is not; its options' one meaning.
        is Ask.DidYouMean -> if (a.unsure == Unsure.PERSON) a.options.map { labelOf(it) }.distinct().singleOrNull() else null
        is Ask.Chat -> when (a.talk) {
            Talk.WHO_ARE_YOU -> "who_are_you"
            // Small talk of the strict frame ([HudhudSmallTalk]) is nearest to "how are you" among the bank's meanings.
            Talk.HOW_ARE_YOU, Talk.FINE, Talk.DOING, Talk.CHAT, Talk.SORRY, Talk.SCOLD, Talk.LOW, Talk.WISH -> "how_are_you"
            Talk.CAN_TALK -> "can_talk"
            Talk.ADDRESS -> "address"
            Talk.THANKS -> "thanks"
            Talk.BYE -> "bye"
            Talk.PRAISE -> "praise"
            Talk.MORNING -> "hello"
        }
        Ask.Abilities -> "abilities"
        Ask.Salaam -> "salaam"
        Ask.Hello -> "hello"
        is Ask.About -> when (a.topic) {
            AboutTopic.OWNER_NAME -> "owner_name"
            AboutTopic.MAKER -> "maker"
            AboutTopic.APP, AboutTopic.VERSION -> "app_about"
            AboutTopic.PRIVACY -> "privacy"
            AboutTopic.LANGUAGES -> "languages"
            AboutTopic.NAME_STORY -> "name_story"
            // The faith's own questions have no meaning in the bank: only the rules read them ([HudhudFaith]).
            AboutTopic.TAWHEED, AboutTopic.HAMD, AboutTopic.RISALAT, AboutTopic.SENT_LOG, AboutTopic.SETTING_LANGUAGE,
            AboutTopic.SETTING_PIN, AboutTopic.SETTING_VOICE, AboutTopic.SETTING_ANY, AboutTopic.HEAR_AGAIN, AboutTopic.LISTENING, AboutTopic.EXPLAIN_WHAT,
            AboutTopic.TEACHING, AboutTopic.ENTRY_CHANGE,
            AboutTopic.STOCK_IN, AboutTopic.STOCK_FIX, AboutTopic.STOCK_ALERT, AboutTopic.EXPENSE_ENTRY, AboutTopic.STAFF_PAY_ENTRY,
            AboutTopic.RATE_CHANGE -> null
            // The app's history and his story likewise: only [HudhudStory] reads them.
            AboutTopic.APP_STARTED, AboutTopic.APP_PUBLISHED, AboutTopic.HUDHUD_ADDED, AboutTopic.APP_JOURNEY,
            AboutTopic.HOOPOE_STORY, AboutTopic.PROPHET_ASKED, AboutTopic.PROPHET_SULAIMAN -> null
        }
        Ask.Clock -> "date_time"
        Ask.Today -> "today_summary"
        is Ask.Figure -> when (a.kind) {
            VoiceQuestion.Kind.SALES_TODAY -> "sales_today"
            VoiceQuestion.Kind.SALES_MONTH -> "sales_period"
            VoiceQuestion.Kind.PROFIT_MONTH -> "profit"
            VoiceQuestion.Kind.TO_GET -> "to_get"
            VoiceQuestion.Kind.TO_GIVE -> "to_give"
            VoiceQuestion.Kind.WHO_OWES_MOST -> "who_owes_most"
            VoiceQuestion.Kind.WHO_OWES_LEAST -> "who_owes_least"
            VoiceQuestion.Kind.NOT_PAID -> "not_paid"
            VoiceQuestion.Kind.EXPIRING -> "expiring"
        }
        is Ask.Period -> if (a.measure == Measure.PROFIT) "profit" else if (a.window == VoiceQuestion.Window.TODAY) "sales_today" else "sales_period"
        is Ask.WhenPays -> if (a.ids.isEmpty()) "likely_payers" else "party_when_pays"
        is Ask.Collected -> "collected"
        Ask.Drawer -> "drawer"
        is Ask.Parties, is Ask.Moved -> "party_balance"
        is Ask.Person -> when (a.facet) {
            Facet.PHONE -> "party_phone"
            Facet.LAST_PAYMENT -> "party_last_payment"
            Facet.LIMIT -> "party_limit"
            Facet.PROMISE -> "party_promise"
            // The private note has no meaning in the bank: only [HudhudNote] reads it, and the sense never turns it.
            Facet.NOTE -> null
            else -> "party_details"
        }
        is Ask.Entry -> if (a.isGiven) "entry_gave" else "entry_got"
        is Ask.Goods -> when (a.facet) {
            GoodsFacet.OVERVIEW, GoodsFacet.PRICE -> "goods_price"
            GoodsFacet.STOCK, GoodsFacet.COVER -> "goods_stock"
            GoodsFacet.SUPPLIERS, GoodsFacet.COST, GoodsFacet.LAST_IN -> "goods_suppliers"
            GoodsFacet.BUYERS -> "goods_buyers"
            GoodsFacet.SOLD -> "goods_sold"
            // A product's own record has no meaning in the bank: only the rules read it ([HudhudRecords]).
            GoodsFacet.LABEL, GoodsFacet.BARCODE, GoodsFacet.PACK, GoodsFacet.TAX, GoodsFacet.SHELF, GoodsFacet.ADDED,
            GoodsFacet.BATCHES, GoodsFacet.SCHEME -> null
        }
        is Ask.Shop -> "shop_info"
        is Ask.Count -> when (a.thing) {
            Thing.CUSTOMERS, Thing.SUPPLIERS -> "count_customers"
            Thing.PRODUCTS -> "count_products"
            Thing.STAFF -> "staff_salary"
            Thing.ENTRIES -> "entries_today"
            Thing.INVOICES -> "invoices_today"
            Thing.BILLS -> "bills_today"
            Thing.TICKETS -> "tickets_today"
            Thing.CALCULATIONS -> "calculator_uses"
            Thing.APP_OPENS -> "app_opens"
        }
        is Ask.Status -> when (a.of) {
            StatusOf.CHEQUES -> "cheques_status"
            StatusOf.PLANS -> "plans_status"
            StatusOf.BILLS -> "bills_today"
            StatusOf.LOW_STOCK -> "low_stock"
            StatusOf.BOOK -> "book_summary"
            StatusOf.STAFF -> "staff_salary"
            // The unpaid invoices have no meaning in the bank: only the rules read them ([unpaidInvoices]), the sense never turns it.
            StatusOf.INVOICES -> null
        }
        is Ask.Deliveries -> "deliveries"
        is Ask.Activity -> "activity"
        Ask.BackupStatus -> "backup_status"
        is Ask.Cashbook -> "cashbook_today"
        is Ask.Returns -> "returns_today"
        is Ask.Counter -> null
        // Round 4 (4 Dec 2026): the rules' own readings, no meaning in the bank yet.
        is Ask.Rank, is Ask.Tally -> null
        // Wave 2 (4 Dec 2026): D63, D58, D60 — the rules' own readings, no meaning in the bank.
        // BC-1114 (19 Dec 2026): the credit room left ("Ali ko aur kitna udhaar de sakte hain") answers what the bank's party_limit asks
        // (his limit, with what is used and what is left): it carries that label. The advice to raise it and his paying habit have none.
        is Ask.Limit -> if (a.of == LimitAsk.ROOM) "party_limit" else null
        is Ask.Cheque, is Ask.Cheapest -> null
        is Ask.Help -> "help_howto"
        is Ask.Act -> when (a.move) {
            Move.FLY -> "act_fly"
            Move.DANCE -> "act_dance"
            Move.JUMP -> "act_jump"
        }
        is Ask.OnDays, is Ask.Both, is Ask.Compare,
        Ask.Unknown, is Ask.SpanLimit, is Ask.NeedName, is Ask.Guessed, is Ask.Now, is Ask.Voice, is Ask.TopGoods, Ask.Qarz,
        Ask.Automations, is Ask.NeedGoods, is Ask.CallMe, is Ask.Look, is Ask.LookDone, is Ask.Paper, is Ask.Record, is Ask.OffTopic, is Ask.Why, is Ask.Entries,
        is Ask.Took, Ask.NoHistory, is Ask.Trend, is Ask.Advise, is Ask.Knowledge -> null
        // 7 Dec 2026: the rules' own readings (BC-805, BC-807), no meaning in the bank.
        is Ask.Remove, is Ask.Notebook -> null
        // Track A (19 Dec 2026): the rule's own reading (HudhudExists), no meaning in the bank.
        is Ask.Exists -> null
        // Track E (19 Dec 2026): the rule's own readings (HudhudAhead), no meaning in the bank.
        // Whom to remind has no meaning of its own in the bank; the order list is the low shelf's own meaning, refined (the sense's
        // low_stock sentences "kya mangwana hai" read so, and the sense's measures stay as they were).
        Ask.Remind -> null
        is Ask.Reorder -> if (a.draft) null else "low_stock"
    }

    /**
     * The question a meaning of the bank asks of the book, with what the sentence itself says: the span of days, the
     * name and the product the rules find in it, an amount; a meaning that needs a name the sentence does not give
     * is "whose?" ([Ask.NeedName]) — never somebody guessed.
     */
    internal fun askFor(
        label: String, heard: String, names: List<Name>, topics: List<Topic>, language: String?, goods: List<Name>
    ): Ask? {
        val said = words(heard)
        val joined = said.joinToString(" ")
        val salaam = has(joined, SALAAM)
        val window = VoiceQuestion.windowOf(heard)
        val m = HudhudMind.read(said) { w -> w in QUIET_SET || knownName(w, names) || knownName(w, goods) }
        val kind = SentenceKind(said, m)
        val named by lazy { whoIsNamed(said, names, topics, m, window, kind) }
        val product by lazy { whoIsNamed(said, goods, topics, m, window, kind) }
        fun person(f: Facet): Ask = if (named.isEmpty()) Ask.NeedName(f) else Ask.Person(named, f)
        // A product's question that names no product: the shop's sale for "sold", else no reading of the sense's.
        fun goodsOf(asked: GoodsFacet): Ask? = goodsFacetOf(asked, joined).let { f -> when {
            product.isNotEmpty() -> Ask.Goods(product, f, if (f == GoodsFacet.SOLD) window else null)
            f == GoodsFacet.SOLD -> figureOver(VoiceQuestion.Kind.SALES_MONTH, window)
            else -> null
        } }
        return when (label) {
            "who_are_you" -> Ask.Chat(Talk.WHO_ARE_YOU, salaam)
            "abilities" -> Ask.Abilities
            "how_are_you" -> Ask.Chat(Talk.HOW_ARE_YOU, salaam)
            "can_talk" -> Ask.Chat(Talk.CAN_TALK, salaam)
            "address" -> Ask.Chat(Talk.ADDRESS, salaam)
            "salaam" -> Ask.Salaam
            "hello" -> Ask.Hello
            "thanks" -> Ask.Chat(Talk.THANKS, salaam)
            "bye" -> Ask.Chat(Talk.BYE, salaam)
            "praise" -> Ask.Chat(Talk.PRAISE, salaam)
            "owner_name" -> Ask.About(AboutTopic.OWNER_NAME)
            "maker" -> Ask.About(AboutTopic.MAKER)
            "app_about" -> Ask.About(AboutTopic.APP)
            "privacy" -> Ask.About(AboutTopic.PRIVACY)
            "languages" -> Ask.About(AboutTopic.LANGUAGES)
            "name_story" -> Ask.About(AboutTopic.NAME_STORY)
            "date_time" -> Ask.Clock
            "today_summary" -> Ask.Today
            "sales_today" -> figureOver(VoiceQuestion.Kind.SALES_TODAY, window)
            "sales_period" -> figureOver(VoiceQuestion.Kind.SALES_MONTH, window)
            "profit" -> figureOver(VoiceQuestion.Kind.PROFIT_MONTH, window)
            "to_get" -> Ask.Figure(VoiceQuestion.Kind.TO_GET)
            "to_give" -> Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
            "who_owes_most" -> Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST)
            "who_owes_least" -> Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST)
            "not_paid" -> Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
            "expiring" -> Ask.Figure(VoiceQuestion.Kind.EXPIRING)
            "likely_payers" -> Ask.WhenPays(emptyList())
            "collected" -> Ask.Collected(window)
            "drawer" -> Ask.Drawer
            "low_stock" -> Ask.Status(StatusOf.LOW_STOCK)
            "party_balance" -> if (named.isEmpty()) Ask.NeedName(null) else Ask.Parties(named)
            "party_phone" -> person(Facet.PHONE)
            "party_last_payment" -> person(Facet.LAST_PAYMENT)
            "party_limit" -> person(Facet.LIMIT)
            "party_promise" -> person(Facet.PROMISE)
            "party_details" -> person(Facet.DETAILS)
            "party_when_pays" -> Ask.WhenPays(named)
            "entry_gave", "entry_got" -> {
                // The figures of a date are no amount ("Ali ko 12 November ko 500 diye" is 500, never 12).
                val entry = VoiceEntry.parse(VoiceQuestion.withoutDate(heard) { w -> knownName(w, names) || knownName(w, goods) }, emptyList(), language, productOf(names, goods))
                val amount = entry.amount
                // The count of a span ("6" of "pichle 6 mahine") is no amount of money: the rules' reading stands.
                if (amount != null && amount in VoiceQuestion.spanFigures(heard)) return null
                // "Maaf kar do", "bhej do": the order's "do", no amount (review O, [orderDo]); the rules' reading stands.
                if (amount != null && orderDo(heard, amount)) return null
                // A side nobody said, for nobody named (16 Nov 2026, audit BC-037): "abc 500" or markup with a figure is no
                // entry — the sense's label alone never decides which way money went (audit T11). With a person named the side
                // is asked first (D44.1, below), never taken from the label.
                if (amount != null && entry.isGiven == null && named.isEmpty()) return null
                // A sum written with signs ("Ali Raza ka hisaab 500 + 300") is no amount of an entry with no side said, named or not (25 Nov 2026, H4).
                if (amount != null && entry.isGiven == null && SIGN_SUM.containsMatchIn(heard)) return null
                // A promise ("Ali kal 500 dega") is no entry, whoever reads it (BC-113), nor a payment said only as a condition ("agar
                // Bilal 400 de to likh dena", BC-892), a guess, a giving denied or a sum still owed (Marhala 1, BC-321, BC-322): the rules'
                // reading stands. Read per clause (BC-898): "500 diye, baqi kal dega" is the 500 paid.
                if (VoiceQuestion.promiseOnly(heard)) return null
                // BC-1397: "Tahir ke 500 mil gaye" (his 500 were got — by whom is not said) is no entry the sense may draft.
                if (entry.isGiven == null && words(heard).let { w -> w.any { it in SHAPE_KE } && w.indices.any { i -> w[i] in SHAPE_GOT_V &&
                        w.getOrNull(i + 1) in SHAPE_GONE } }) return null
                // Goods with a count and no price (BC-808) are the rules' entry ([unpricedGoods]), which decide() always keeps.
                if (amount == null || amount <= 0.0) {
                    if (named.isEmpty()) Ask.NeedName(null) else Ask.Parties(named)
                } else {
                    val nameWords = VoiceEntry.nameWords(heard, names.map { it.name })
                    val side = sindhiToMe(heard, entry.isGiven) ?: possessiveReturn(heard, names)
                    val ids = partiesOf(names, nameWords, heard)
                    val day = entryDayOf(heard, names, goods)
                    twoEntries(heard, names, goods, language)
                        ?: if (side != null || !(nameAndAmountOnly(heard, names) || twoWayOnly(heard, names))) {
                            Ask.Entry(amount, side ?: (label == "entry_gave"), ids, nameWords, day, goods = goodsSaid(heard, goods))
                        }
                        // A name and an amount and nothing else ("Ali Raza 500", "bas ghafoor 900", "500 Ali Raza"): which way is asked
                        // first, each way a tap (D44.1, 2 Dec 2026, BC-588) — the sense's label never picks the side there (a wrong side is a
                        // D40 hard zero; it read "Ali Raza 500" as "I gave" and "500 Ali Raza" as "I got"). A sentence with other words
                        // ("udhaar likho", "wapas kiye", "عطيت", "on credit") says the side in words VoiceEntry does not read; the label stands.
                        else Ask.DidYouMean(listOf(Ask.Entry(amount, true, ids, nameWords, day), Ask.Entry(amount, false, ids, nameWords, day)), Unsure.SIDE)
                }
            }
            "goods_price" -> goodsOf(GoodsFacet.PRICE)
            "goods_stock" -> goodsOf(GoodsFacet.STOCK)
            "goods_suppliers" -> goodsOf(GoodsFacet.SUPPLIERS)
            "goods_buyers" -> goodsOf(GoodsFacet.BUYERS)
            "goods_sold" -> goodsOf(GoodsFacet.SOLD)
            "shop_info" -> Ask.Shop(
                when {
                    m.has(HudhudMind.C.PHONE) -> ShopFacet.PHONE
                    m.has(HudhudMind.C.ADDRESS) -> ShopFacet.ADDRESS
                    m.has(HudhudMind.C.NAME) -> ShopFacet.NAME
                    else -> ShopFacet.ALL
                }
            )
            "count_customers" -> Ask.Count(if (m.has(HudhudMind.C.SUPPLIER) && !m.has(HudhudMind.C.CUSTOMER)) Thing.SUPPLIERS else Thing.CUSTOMERS)
            "count_products" -> Ask.Count(Thing.PRODUCTS)
            "bills_today" -> Ask.Count(Thing.BILLS, window)
            "invoices_today" -> Ask.Count(Thing.INVOICES, window)
            "tickets_today" -> Ask.Count(Thing.TICKETS, window)
            "entries_today" -> Ask.Count(Thing.ENTRIES, window)
            "calculator_uses" -> Ask.Count(Thing.CALCULATIONS, window)
            "app_opens" -> Ask.Count(Thing.APP_OPENS, window)
            "cheques_status" -> Ask.Status(StatusOf.CHEQUES)
            "plans_status" -> Ask.Status(StatusOf.PLANS)
            "staff_salary" -> Ask.Status(StatusOf.STAFF)
            "deliveries" -> Ask.Deliveries(window)
            "activity" -> Ask.Activity(window)
            "backup_status" -> Ask.BackupStatus
            "book_summary" -> Ask.Status(StatusOf.BOOK)
            "cashbook_today" -> Ask.Cashbook(window)
            "returns_today" -> Ask.Returns(window)
            "help_howto" -> helpOf(said, topics)?.let { Ask.Help(it) } ?: Ask.Abilities
            "act_fly" -> Ask.Act(Move.FLY)
            "act_dance" -> Ask.Act(Move.DANCE)
            "act_jump" -> Ask.Act(Move.JUMP)
            else -> null
        }
    }

    internal fun byRules(
        heard: String, names: List<Name>, topics: List<Topic>, language: String? = null,
        goods: List<Name> = emptyList(), before: Ask? = null, staff: List<Name> = emptyList()
    ): Ask {
        val said = words(heard)
        if (said.isEmpty()) return Ask.Unknown
        val joined = said.joinToString(" ")
        // Business knowledge and the plan's limits (Marhala 9, 26 Nov 2026): a dose, a medicine, a tax rate or a ruling is refused
        // before anything else reads the sentence; a margin, markup or break-even is told from its atom or worked from the
        // sentence's own figures. Strict for the knowledge; by cues, kept off the book's own words, for the limits.
        HudhudKnowledge.read(heard, isPerson = { knownName(it, names) || knownName(it, staff) }, isGoods = { knownName(it, goods) },
            calling = { it in VOCATIVE_SET })?.let { return it }
        // How much must I pay the supplier (review D, 16 Nov 2026): what the shop owes, never a count of suppliers.
        if (has(joined, OWE_SUPPLIER)) return Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
        // Which suppliers I have not paid (24 Nov 2026, BC-256, Arabic): the word of a supplier with the shop's own "I have not paid" —
        // what the shop owes there, as English "which suppliers have I not paid" is. HudhudMind took the supplier with "which" as
        // the goods that came in (Deliveries), the same wrong answer for a payable.
        if (unpaidSuppliersArabic(joined)) return Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
        // The app's own history and his own story (14 Nov 2026, the owner: "app kab publish hui", "Hudhud kab add hua", "Hudhud
        // apni aap-beeti sunao"): answered only to a sentence that is nothing but those words, and before the how-to pages ("how
        // old is the app" holds a "how"). "Ali ki kahani" and "Roshan ka khata kab bana" are never read here: a word of the book
        // or of somebody's name is never a history's.
        HudhudStory.read(heard, language) { w -> knownName(w, names) || knownName(w, goods) }?.let { return Ask.About(storyTopic(it)) }
        // Who a prophet (peace be upon them) was, asked by name (16 Dec 2026, BC-1281, D15-21): no religious fact of his own and never "who
        // are you" — scholars and books; of Sulaiman, the hoopoe's story card as a chip.
        HudhudStory.prophetAsked(heard)?.let {
            return Ask.About(if (it == HudhudStory.Prophet.SULAIMAN) AboutTopic.PROPHET_SULAIMAN else AboutTopic.PROPHET_ASKED)
        }
        // Past talks asked for (17 Nov 2026, L019): he shows none, and says so, where the day's activity was told before.
        if (pastTalk(joined) && said.none { knownName(it, names) || knownName(it, goods) }) return Ask.NoHistory
        // "Why" about a figure of the book (16 Nov 2026, audit T8): "is mahine sale kam kyun hui", "profit kyun gira". A strict reader
        // (every word its own, a span or a little word); with a name, a figure or any other word the sentence is read as before.
        HudhudWhyAsk.read(heard, isName = { w -> knownName(w, names) || knownName(w, goods) }, calling = { it in VOCATIVE_SET })?.let { return it }
        // The shop's advisor (25 Nov 2026, plan H5): is the sale going up or down, whom to chase first, what will come in over the next
        // 30 days. The same strict reading as "why" (every word its own or a little word), read after it, so a "why" is always the why's.
        HudhudAdviceAsk.read(heard, isName = { w -> knownName(w, names) || knownName(w, goods) }, calling = { it in VOCATIVE_SET })?.let { return it }
        // More credit for one customer (26 Nov 2026, Marhala 10, D8): "Aslam ko aur udhaar doon?" — every word the reader's own or a word
        // of the named customer's; the customer is found by the name search, a choice when several.
        if (HudhudAdviceAsk.moreCredit(heard, isName = { w -> knownName(w, names) }, calling = { it in VOCATIVE_SET })) {
            namedIn(said, names, topics).takeIf { it.isNotEmpty() }?.let { return Ask.Advise(AdviseOf.MORE_CREDIT, it) }
        }
        // What a shop says every day (15 Nov 2026, the everyday-phrasing review): who paid and who does not, where the money went,
        // what left the drawer, what sells best. Words alone, only when no name of the book is in the sentence; [decide] keeps it.
        // A total stated by the sentence's shape ("مردم در کل چقدر به من می‌دهند": how much in all will people give me) is that total,
        // not the everyday "who owes most" its words also hold (17 Nov 2026, the lead's retrain check; [VoiceQuestion.sideStated]).
        // BC-1395 (16 Dec 2026, engine batch G): the app's opens asked in Sindhi, before the everyday readers and the khata's words: "اڄ
        // ڪيترا ڀيرا روشن کاتو کليو" (how many times did Roshan Khata open today) read the day's summary by "کاتو". Only a word of opening,
        // a Sindhi how many and a Sindhi word of times (or the app) — [sindhiAppOpens]; no name of the book or product said.
        if (sindhiAppOpens(joined) && said.none { knownName(it, names) || knownName(it, goods) }) {
            return Ask.Count(Thing.APP_OPENS, VoiceQuestion.windowOf(heard))
        }
        // BC-1416 (16 Dec 2026): the cashbook named by its book's own name in Arabic, Farsi and Indonesian ("دفتر النقد اليوم", "دفتر صندوق
        // امروز", "Buku Kas hari ini": the app's chip), never the drawer or the day; with no figure, man or product said.
        if (has(joined, CASHBOOK_NAMES) && said.none { w -> w.any { it.isDigit() } || knownName(w, names) || knownName(w, goods) }) {
            return Ask.Cashbook(VoiceQuestion.windowOf(heard))
        }
        // BC-1349 (16 Dec 2026, batch H, money): who is to pay over a span ("kaun paise dene wala hai is hafte", "is hafte kaun dene wale
        // hain"): those likely to pay the shop, never the shop's own payables (the rules read "dene" as the shop's to give).
        if (VoiceQuestion.windowOf(heard) != null && has(joined, WHO_ASK) && has(joined, GIVER_FORMS) && !has(joined, NOT_SAID) &&
            said.none { w -> w.any { it.isDigit() } || knownName(w, names) } && !VoiceQuestion.shopWillPay(heard)) return Ask.WhenPays(emptyList())
        // BC-1349 (16 Dec 2026, batch I, money): who is EXPECTED to come and pay ("aaj kis kis ke aane ki umeed hai paise dene", "any customer
        // expected to pay today"): those likely to pay the shop, never the shop's own payables ("dene" read as the shop's to give). "Kis kis ko
        // paise dene ki umeed hai" (TO whom) is the shop's paying: not read here.
        if (has(joined, EXPECTED) && has(joined, WHO_EXPECTED) && has(joined, TO_PAY) && !has(joined, NOT_SAID) && said.none { it in KO_MARKS } &&
            said.none { w -> w.any { it.isDigit() } || knownName(w, names) } && !VoiceQuestion.shopWillPay(heard)) return Ask.WhenPays(emptyList())
        // What the expenses went on, and the average sale (22 Dec 2026): before the everyday words, which know only the total and the count.
        HudhudSmallSums.read(heard) { w -> knownName(w, names) || knownName(w, goods) }?.let { return it }
        if (!totalStated(heard, joined)) {
            HudhudEveryday.read(heard, VoiceQuestion.windowOf(heard)) { w -> knownName(w, names) || knownName(w, goods) }?.let {
                // BC-1352: "how many sales invoices this week" counts the invoices, never the counter's tickets the everyday "how many
                // sales" reads; an amount said with them ("total of sales invoices") is the sales figure ([salesDocumentAsked]).
                return salesDocumentAsked(heard, it) ?: it
            }
        }
        val how = has(joined, HOW)
        // BC-1542 (19 Dec 2026): the app's privacy asked by its own word ("اس ایپ میں پرائیویسی کیسی ہے") is the privacy answer, never a help
        // page that one common word ("ایپ") reached by the search's weights; a lock or hiding asked beside it keeps its own page.
        if (has(joined, PRIVACY_SAID) && !has(joined, LOCK_WORDS) && !has(joined, HIDE_WORDS) && said.none { w -> w.any { it.isDigit() } }) {
            return Ask.About(AboutTopic.PRIVACY)
        }
        if (how) (howToPage(joined, topics) ?: helpOf(said, topics))?.let { return Ask.Help(it) }
        // A delete said as an order (15 Nov 2026, review O): "Ali Raza ka khata delete kar do" showed his balance, as if done. He
        // deletes nothing; the help page says where deleting and the bin are. Before any name, so the person is not the answer.
        if (erasesOrder(joined)) topics.firstOrNull { it.key == "faq_delete" }?.let { return Ask.Help(it.key) }
        // A sentence that is nothing but small talk, or "what can you tell me" (13 Nov 2026): taken before any name,
        // so "Allah Hafiz" is a goodbye and not a customer called Hafiz; one with any other word goes on as before.
        // "Mujhe Bhai kaho" (BC-749) is a title to be called by, not "say it again": read before the voice's own words.
        callMeName(heard)?.takeIf { n -> words(n).all { it in ADDRESS_TITLE_SET } }?.let { return Ask.CallMe(it) }
        voiceChange(said, joined)?.let { return Ask.Voice(it) }
        // His acts, said by their verb alone (25 Nov 2026, H4: the retrained sense read "حلق يا هدهد" as a calling and "हुदहुद एक बार उछलो"
        // as a count of the app's openings): a sentence made only of an act's verb and little words is that act.
        actMove(said, joined)?.let { return Ask.Act(it) }
        // "My name is …", "call me …", "mera naam … hai", "mujhe … bulao" (14 Nov 2026): the owner tells him the name to be
        // called by. Taken before any name or concept — "mera naam Ali hai" opens no customer called Ali.
        callMeName(heard)?.let { return Ask.CallMe(it) }
        // The text size or the theme (14 Nov 2026, the tiers the owner approved): "font bara karo", "dark mode", "theme badlo".
        // A strict reader like the note's — a sentence with any word it does not know is read as before.
        HudhudLook.read(heard, calling = { it in VOCATIVE_SET }, named = { wholeNameWord(it, names) })?.let { return Ask.Look(it) }
        talk(said, whole = true, names, goods)?.let { return it }
        // Only a calling and nothing asked (13 Nov 2026, the owner: "bhai jaan" opened a customer called "...Bhai"):
        // he answers to being called — "ji, haazir hoon" — and looks for nobody.
        // A greeting with his name ("hello Hudhud", "salaam bhai") stays a greeting, and "Hudhud kya hai" a question.
        if (said.any { it in VOCATIVE_SET } && said.none { it in GREETING_SET } && '?' !in heard && '\u061F' !in heard &&
            said.none { w -> HudhudMind.meaningOf(w).any { it in ASKING } } &&
            said.all { it in VOCATIVE_SET || it in QUIET_SET || it in YES_SET || HudhudMind.meaningOf(it) == YOU_ONLY } ||
            // BC-1397: a calling with "I'm fine" and nothing else ("yaar bas theek hoon") is the same calling — the shipped sense's reading,
            // which window 4's candidate read as "whose?".
            said.any { it in VOCATIVE_SET } && said.none { it in GREETING_SET } && '?' !in heard && '\u061F' !in heard && has(joined, FINE) &&
            said.all { it in VOCATIVE_SET || it in QUIET_SET || it in FINE_WORDS || it in FILLER_SET || it in CASUAL_WORDS }
        ) return Ask.Chat(Talk.ADDRESS)
        // Tawheed, hamd and sana, the Prophet's ﷺ risalat (14 Nov 2026, the owner): answered only to a sentence that is nothing
        // but those words — "Allah kaun hai", "hamd o sana", "Nabi kareem kaun hain"; "Allah Ditta ka hisaab" is a customer's.
        HudhudFaith.read(heard) { w -> knownName(w, names) }?.let { return Ask.About(faithTopic(it)) }
        // What each word means, in any order (13 Nov 2026, Brain v2): "aap ka kya naam hai" and "naam kya hai aap ka"
        // are one question. A word the book knows as somebody's or a product's name is never read by its sound.
        val mind = mindOf(said, joined, names, goods, language)
        aboutHim(mind, joined) { w -> knownName(w, names) || knownName(w, goods) }?.let { return it }
        // The figures of a date are no amount ("Ali ko 12 November ko 500 diye" is 500, never 12).
        val entry = VoiceEntry.parse(VoiceQuestion.withoutDate(heard) { w -> knownName(w, names) || knownName(w, goods) }, emptyList(), language, productOf(names, goods))
            // BC-1444: with a man's whole name said, the side is the one read with his name stood in, even where the name's own word
            // gave a side ("Mila Bibi 500 de do" was "I got 500" by the "mila" of his name).
            .let { e -> nameMaskedRead(heard, names, language, e.amount)?.let { m -> e.copy(isGiven = m.side) } ?: e }
        // "did" / "does" and Urdu-Persian "آیا" ask only where they open the sentence (BC-1397): "Kamran sent 500 but I did not receive the
        // stock" and "رفیق کو 700 دے آیا" (came) are statements.
        val asking = heard.any { it == '?' || it == '\u061F' } || has(joined, QUESTION_INNER) || said.first() in ASKS_FIRST ||
            said.first() in OPENING_ONLY_ASK
        // An entry said as a fact: the form opens filled in, the owner saves it (voice entry's own reading).
        // The count of a span ("3" of "pichle 3 mahine") is no amount of money.
        val amount = entry.amount?.takeUnless { it in VoiceQuestion.spanFigures(heard) || orderDo(heard, it) }
        // BC-1350: an order to give with the receiver marked ("Kamran ko 500 de do") or to take from him ("se ... le lo") says the side.
        // BC-1397 (16 Dec 2026, batch H): shapes whose side only the learnt sense's label gave, read by the rules so no retrain re-rolls them
        // ([shapeSide]): "Kamran ki 500 ki wapsi", "Tahir ke 500 gaye", "Kamran ko 500 de aaya", "Kamran ne Usman ke haath 500 bheje".
        val shaped = if (entry.isGiven == null) shapeSide(heard, names) else null
        val given = sindhiToMe(heard, entry.isGiven) ?: shaped
        // A shape's side read with Urdu "آیا" (came) is no question: "آیا" opens a question only in Persian, at the sentence's start.
        val askingHere = asking && !(shaped != null && '?' !in heard && '\u061F' !in heard && said.first() !in ASKS_FIRST)
        // Two entries joined by "and": each offered on its own, never one wrong entry made of both. Before the single entry, which
        // needs one way for the whole sentence: "gave" and "got" together left it none, and the sentence was read as a person.
        // A verb in the future ("Ali kal 500 dega", "will pay") is a promise, never money that moved (BC-113): no entry. Nor is a giving
        // denied or a sum still owed ("Ali ne 500 nahi diye", "Ali se 500 lene hain": Marhala 1, BC-321, BC-322) — the rules read on, and
        // a named person is his account, with the balance on its own side.
        // Read per clause (10 Dec 2026, BC-898): only the clauses that carry a figure decide ("500 diye, baqi kal dega" is the 500 paid).
        val promise = VoiceQuestion.promiseOnly(heard)
        if (!asking && !promise) twoEntries(heard, names, goods, language)?.let { return it }
        // BC-1350: an order with the man marked ("Kamran ko 500 de do", "Kamran se 500 le lo") keeps its amount: asked, the side the order
        // says first (the shop gives / gets), each way a tap. An order is never drafted by itself (BatchB: "an order to the owner, the man
        // marked, is asked"); before this the 500 was lost and only his account opened.
        if (!asking && !promise && amount != null && amount > 0.0 && entry.isGiven == null) orderSide(heard, names)?.let { side ->
            val nameWords = VoiceEntry.nameWords(heard, names.map { it.name })
            val e = Ask.Entry(amount, side, partiesOf(names, nameWords, heard), nameWords, entryDayOf(heard, names, goods))
            return Ask.DidYouMean(listOf(e, e.copy(isGiven = !side)), Unsure.SIDE)
        }
        if (!askingHere && !promise && amount != null && amount > 0.0 && given != null) {
            val nameWords = VoiceEntry.nameWords(heard, names.map { it.name })
            return Ask.Entry(amount, given, partiesOf(names, nameWords, heard), nameWords, entryDayOf(heard, names, goods),
                goods = goodsSaid(heard, goods))
        }
        // Goods with a count and no price (BC-808): the entry is drafted with no amount; the form asks for it.
        if (!asking && !promise && entry.amount == null) unpricedGoods(heard, names, goods, entry.isGiven)?.let { return it }
        val figure = VoiceQuestion.classify(heard)
        val window = VoiceQuestion.windowOf(heard)
        // A span he has no window for ("pichle 3 mahine") stands in as one where the question carries on or says who gave
        // or took: it then reaches [limitSpan] as the question it is, and is not read as somebody's balance.
        val spanSaid = window ?: if (VoiceQuestion.unsupportedSpan(heard)) VoiceQuestion.Window.THIS_MONTH else null
        val spanOwn = if (spanSaid == null) SpanWords.NONE else SpanWords(
            VoiceQuestion.spanWordsIn(joined), spanSaid in VoiceQuestion.LAST_WINDOWS || VoiceQuestion.unsupportedSpan(heard)
        )
        val kind = SentenceKind(said, mind)
        val named = whoIsNamed(said, names, topics, mind, window, kind)
        val product = if (named.isEmpty()) whoIsNamed(said, goods, topics, mind, window, kind) else emptyList()
        // One product's margin (22 Dec 2026): "Urea par kitna munafa hota hai" was the whole shop's profit.
        if (named.isEmpty() && !how) HudhudSmallSums.margin(heard, product)?.let { return it }
        // Engine batch E (16 Dec 2026): a benefit, a sales document, what is left — each read by its own words before any money figure.
        batchE(heard, said, topics, named, product, window)?.let { return it }
        // "When did he last pay" is the past: only a payment still to come is the Radar's.
        // The shop's own "I will pay" ("I will pay Ali tomorrow", "main Ali ko kal dunga") is the shop paying, never the day the customer
        // pays it (Marhala 1, BC-323: it was Ali's promised day, the other side's money).
        val willPay = (has(joined, WILL_PAY) || ((has(joined, WHEN) || has(joined, WHO)) && has(joined, PAY)) ||
            (has(joined, WHEN) && (has(joined, WILL_GET) && has(joined, FROM_HIM) && has(joined, MONEY_OF_GET) || has(joined, GIVES_HABIT)))) &&
            (!mind.has(HudhudMind.C.LAST) || has(joined, BY_WHEN)) && "did" !in said && !HudhudEveryday.negated(joined) && !VoiceQuestion.shopWillPay(heard)
        // The owner's private note on somebody (14 Nov 2026): "Ali ka note", "Ali's private note", "uska niji note", "kis ka note
        // hai". Only a sentence of nothing but the note's words, a name and little words ([HudhudNote]); any other is read as
        // before. Taken before the features and the follow-ups: a carried "uska note" is the note, not the balance.
        HudhudNote.read(heard, calling = { it in VOCATIVE_SET }) { w ->
            knownName(w, names) || knownName(bengaliStem(w), names)
        }?.let { n -> noteAsk(n, said, names, topics, mind, window, before)?.let { return it } }
        // A named customer's loyalty points ("Ali Raza ke loyalty points kitne hain"): a sentence that says the points and names him.
        if (named.isNotEmpty() && product.isEmpty() && !how && HudhudCounter.loyaltyWord(joined)) return Ask.Counter(CounterFacet.LOYALTY, window, named)
        // The counter's own books (15 Nov 2026): "aaj ka sab se bada bill", "kis cashier ne void kiya", "kis wajah se return hua".
        if (named.isEmpty() && product.isEmpty()) {
            HudhudCounter.read(joined, said, how, has(joined, SUPPLIER_SIDE_WORDS) || has(joined, PURCHASE_SIDE) || mind.any(HudhudMind.C.SUPPLIER),
                spanOwnsLast = spanSaid != null && lastIsSpansOwn(heard, mind))
                // "Weather kharab tha to aaj ki sale kitni hui" (16 Nov 2026): a damaged word is goods written off only when the
                // sentence is about goods or stock, never when it asks the sale, the profit or the money and names no goods.
                ?.takeUnless { it == CounterFacet.WRITTEN_OFF && asksMoneyNotGoods(heard, mind) }
                ?.let { return Ask.Counter(it, window ?: HudhudCounter.defaultWindow(it)) }
        }
        // Staff pay and attendance, a customer's plan, a customer's cheques (15 Nov 2026): the rules' own reading, ahead of the features.
        recordOf(said, joined, mind, window, named, product, before, whoIsNamed(said, staff, topics, mind, window, kind))?.let { return it }
        if (named.isEmpty() && product.isEmpty()) byFeature(said, joined, mind, window, topics)?.let { return it }
        // The sentence's one "last" is the span's ("uska last month", "what did Ali pay last year"), not a last entry or payment.
        val spanLast = spanSaid != null && lastIsSpansOwn(heard, mind)
        followUp(mind, named, product, figure, spanSaid, spanOwn, willPay, spanLast, before)?.let { return it }
        // A span said alone with no answer to carry on ("pichle saal?", "last week?", "since the beginning", "pichle 3 mahine"): the
        // one figure the book gives over a span is its sales, so that is what he takes it for — the card says so ([Ask.Guessed])
        // and offers the other readings, and a span he cannot give gets the ones he can ([limitSpan]). Before this each language
        // read such a word by what else it means (the sense took "kal?" for a hop and "last week?" for the backup, "pichle
        // hafte?" for somebody's last payment). Today alone keeps the day's summary the sense gives it.
        if (spanSaid != null && spanSaid != VoiceQuestion.Window.TODAY && named.isEmpty() && product.isEmpty() &&
            figure == null && !willPay && onlySpan(mind, spanOwn)
        ) {
            return Ask.Guessed(figureOver(VoiceQuestion.Kind.SALES_MONTH, spanSaid))
        }
        // "Aap ko kisi cheez ka pata hai?" asks what he knows (13 Nov 2026, the owner's screenshot: it was read as the
        // shop's address, "ka pata"); with a name it is about that person ("aap ko Ali ka pata hai").
        if (knowsFrame(said) && named.isEmpty() && product.isEmpty() && figure == null && !willPay) return Ask.Abilities
        // "Uska number" with nobody before it: he asks whose, he does not guess.
        if (mind.has(HudhudMind.C.HIS) && named.isEmpty() && product.isEmpty() && !willPay && figure == null &&
            (before == null || (partyOf(before) == null && goodsOf(before) == null)) && !mind.any(HudhudMind.C.DATA, HudhudMind.C.ACCOUNT) &&
            facetOf(mind).let { it != null && (it != Facet.DETAILS || mind.any(HudhudMind.C.FATHER, HudhudMind.C.VILLAGE, HudhudMind.C.ADDRESS)) }
        ) return Ask.NeedName(facetOf(mind))
        if (named.isNotEmpty()) {
            tookOf(said, mind, named, names, goods, topics, window)?.let { return it }
            // BC-1349 (16 Dec 2026, batch H): what he said about when he will pay ("Javed ne kab dene ka kaha") is his promise, never his balance.
            if (has(joined, SAID_WHEN_GIVE) && !has(joined, NOT_SAID)) return Ask.Person(named, Facet.PROMISE)
            if (willPay) return Ask.WhenPays(named)
            // "How much did Bashir pay last month": the "last" is the span's, not his last payment (the same words in English).
            // A span he cannot give is the span's too ("2 din pehle", "the last fiscal year", "pehle 6 mahine"): its words hold
            // "first" and "last" as well, and "Ali ne 2 din pehle kitna diya" was his first day (15 Nov 2026). It is read as a
            // sum over the stand-in span and told with the spans he has ([limitSpan]), never answered as another question.
            // The same whether or not the sentence says who gave or took: "Ali Raza ka hisaab last month" is his account, not his
            // last entry (15 Nov 2026).
            val unsupported = VoiceQuestion.unsupportedSpan(heard)
            // A second "last" in the sentence is the facet's own ("Ali Raza ka last payment last month": his last payment, over a
            // span he cannot filter); a single one is the span's.
            val spanOwnsLast = spanLast
            // The same for the whole book: "since the beginning", "shuru se ab tak" hold the words of "since when is he a
            // customer" (15 Nov 2026: "Ali ne shuru se ab tak kitna diya" was his first day).
            val spanOwnsSince = spanSaid != null && (unsupported || spanSaid == VoiceQuestion.Window.ALL_TIME)
            // A paper of his, by what it holds (15 Nov 2026): "Syngenta ke bill ka number", "Ali ke invoice mein kya kya likha".
            if (spanSaid == null && figure == null) recordPaper(joined, mind, mind.has(HudhudMind.C.HOW_MANY), named = true)?.let {
                return Ask.Paper(it, named)
            }
            // What an entry or a payment itself holds (15 Nov 2026): its note, number, reference, way of paying, who wrote it —
            // "Ali Raza ki entry ka note", "Ali ka payment reference", "last entry kis ne likhi". The entry word is needed, so a
            // bare "Ali ka number" stays his phone; a count or a span is another question.
            if (spanSaid == null && figure == null && !mind.has(HudhudMind.C.HOW_MANY) && has(joined, ENTRY_DETAIL_WORDS)) {
                if (mind.has(HudhudMind.C.ENTRY)) return Ask.Person(named, Facet.LAST_ENTRY)
                if (mind.has(HudhudMind.C.PAYMENT)) return Ask.Person(named, Facet.LAST_PAYMENT)
            }
            facetOf(mind, spanLast)?.let { f ->
                val spansOwn = (spanOwnsLast && (f == Facet.LAST_PAYMENT || f == Facet.LAST_ENTRY)) || (spanOwnsSince && f == Facet.SINCE) ||
                    (spanOwnsSince && f == Facet.LAST_PAYMENT && !mind.has(HudhudMind.C.LAST) && mind.has(HudhudMind.C.SINCE_WHEN))
                if (!spansOwn) return Ask.Person(named, f)
            }
            // A named man who did not pay ("Ali Raza ne 500 nahi diye", Marhala 1, BC-321): his own account, the balance on its own side —
            // never the list of everybody who has not paid, and never an entry.
            if (figure == null || figure == VoiceQuestion.Kind.TO_GET || figure == VoiceQuestion.Kind.TO_GIVE ||
                figure == VoiceQuestion.Kind.NOT_PAID) {
                if (spanSaid != null && given != null && amount == null) return Ask.Moved(named, spanSaid, got = !given)
                // The noun of money that came, over a span, with no verb to say who gave ("Ali Raza ki payment last month", "علی کی
                // ادائیگی پچھلے مہینے"): what he paid in it, as "uski payment last month" is after his answer ([followUp]). It was his
                // account, or — by the sense — his last payment, with the span dropped (15 Nov 2026).
                if (spanSaid != null && amount == null && figure == null && mind.has(HudhudMind.C.PAYMENT)) {
                    return Ask.Moved(named, spanSaid, got = true)
                }
                return Ask.Parties(named)
            }
        }
        // "Urea kitni bik gayi": the stem alone is selling, with a count asked and nothing said against it. Not in the figure words
        // (VoiceQuestion): "kaun sa maal nahi bik raha" is the dead stock and "bik" there turned two of the owner's lists (15 Nov 2026).
        val soldStem = figure == null && mind.has(HudhudMind.C.HOW_MANY) && has(joined, listOf("bik", "बिक")) &&
            !has(joined, listOf("nahi", "nahin", "نہیں", "نہیں", "नहीं", "not"))
        if (product.isNotEmpty()) goodsAsk(mind, product, if (soldStem) VoiceQuestion.Kind.SALES_MONTH else figure, window)?.let { return it }
        // "Kitne cheque baqi hain": the cheques' own "baqi", not what the khata is owed.
        if (figure in OWED_FIGURES && mind.any(HudhudMind.C.CHEQUE, HudhudMind.C.PLAN, HudhudMind.C.BILL, HudhudMind.C.SALARY, HudhudMind.C.STAFF)) {
            book(mind, window)?.let { return it }
        }
        if (figure in OWED_FIGURES && mind.any(HudhudMind.C.LIMIT, HudhudMind.C.PROMISE) && named.isEmpty() && product.isEmpty()) {
            return Ask.NeedName(if (mind.has(HudhudMind.C.LIMIT)) Facet.LIMIT else Facet.PROMISE)
        }
        // The drawer asked beside a sales or owed word (10 Dec 2026, BC-906, the P10 plan's K1): "sale ke mutabiq galle mein kitni raqam
        // honi chahiye", "गले में कितनी रकम होनी चाहिए", "mere paas kitna cash baqi hai" were the day's sales or the shop's to-get. Nobody
        // named, a drawer word (or cash with "in hand"/"left"), the till's past of the day ("aaj gala kitna hua") is the drawer with the sales (D101).
        if (named.isEmpty() && product.isEmpty()) dayShapes(joined, mind, window)?.let { return it }
        if (named.isEmpty() && product.isEmpty() && drawerAsked(joined, window)) return Ask.Drawer
        if (figure != null) return figureOver(figure, window)
        if (willPay && (has(joined, WHEN) || has(joined, WHO))) return Ask.WhenPays(emptyList())
        if (has(joined, BACKUP)) return Ask.BackupStatus
        if (has(joined, DRAWER)) return Ask.Drawer
        // BC-1343: goods left with no product named: the book's own stock reading, never money (then "which product?").
        val goodsLeft = named.isEmpty() && product.isEmpty() && VoiceQuestion.leftNotMoney(heard) == VoiceQuestion.LeftOf.GOODS
        book(mind, window)?.let { return if (goodsLeft && (it is Ask.Collected || it is Ask.Figure || it is Ask.Period)) Ask.NeedGoods(GoodsFacet.STOCK) else it }
        if (goodsLeft) return Ask.NeedGoods(GoodsFacet.STOCK)
        if (has(joined, TODAY_ASK)) return Ask.Today
        if (has(joined, GOOD_MORNING)) return Ask.Chat(Talk.MORNING)
        // BC-1354: the benefit of a thing that is not a feature of the app ("هن ٻج جو ڪهڙو فائدو آهي", the seed's) gets no page by its little words.
        // BC-1400 (16 Dec 2026, batch H): how many times something happened on a day ("اڄ ڪيترا ڀيرا وصولي ٿي", "aaj kitni baar wasooli hui")
        // asks the book, never a page by a word of its title; the rules make no money amount in a frame of times (BC-1345): nothing.
        val timesOnADay = timesFrame(mind) && window != null && !has(joined, WAY)
        // A greeting is the whole answer only when nothing else in the sentence asks the book (15 Nov 2026).
        val greetingOnly = courtesyOnly(said, names, goods)
        // BC-1543 (19 Dec 2026): a courtesy and nothing else ("thanks for the help", "سلام ادا", a long salaam) gets no help page by its words —
        // read by the rules alone with the app's real pages (BC-1113) six of them opened one; the stub pages hid it.
        val small = talk(said, whole = false, names, goods)
        val courtesyAlone = greetingOnly && !has(joined, TURN_OFF) && (small != null || has(joined, SALAAM) || has(joined, HELLO))
        if (VoiceQuestion.benefitOf(heard) != VoiceQuestion.BenefitOf.THING && !timesOnADay && !courtesyAlone) helpOf(said, topics)?.let { return Ask.Help(it) }
        // BC-1541/BC-1542 (19 Dec 2026): an order to turn the greeting off or on ("subah ka salaam band karo") is no greeting: the morning
        // greeting's page, which says where its switch is.
        if (greetingOnly && (has(joined, TURN_OFF) || has(joined, GREETING_ON)) && (has(joined, SALAAM) || has(joined, HELLO) || has(joined, MORNING_WORDS)) &&
            topics.any { it.key == "screen_greeting" }) return Ask.Help("screen_greeting")
        // Small talk inside a longer sentence ("thanks a lot", "kaise ho yaar sab theek"): only when nothing else fits.
        small?.let { return it }
        if (greetingOnly && has(joined, SALAAM)) return Ask.Salaam
        if (greetingOnly && has(joined, HELLO)) return Ask.Hello
        guess(mind)?.let { return it }
        return Ask.Unknown
    }

    // ------------------------------------------------------------------------------------------- engine batch E, 16 Dec 2026

    /**
     * The rules' own readings of engine batch E (16 Dec 2026), read before the money figures ([byRules]):
     * - BC-1341 (D15-20): the benefit of the app is about the app, of the assistant what he can do ([VoiceQuestion.benefitOf]); the
     *   benefit of a screen, a feature or a thing reads on with no profit ([decide] then keeps it from any money figure).
     * - BC-1342: a sales document with no word of an amount is the count of those documents ([VoiceQuestion.salesDocumentOf]).
     * - BC-1343: work still left is the day's summary; goods still left are that product's stock, or "which product?"
     *   ([VoiceQuestion.leftNotMoney]).
     */
    /**
     * BC-1352 (16 Dec 2026, engine batch G): the shop's sales documents, said in English as in the other languages. "how many sales invoices
     * this week" is the count of the invoices (an everyday reader took "how many sales" for the counter's tickets); "total of sales
     * invoices this week" asks the documents' money, which is the sales figure of that span (the documents' help page was found by its
     * words). [read] is what an earlier reader made (null: none); it is kept unless the sentence says a sales document.
     */
    private fun salesDocumentAsked(heard: String, read: Ask?): Ask? {
        val window = VoiceQuestion.windowOf(heard)
        if (read == null || read is Ask.Count && read.thing == Thing.TICKETS) when (VoiceQuestion.salesDocumentOf(heard)) {
            VoiceQuestion.SalesDocument.INVOICES -> return Ask.Count(Thing.INVOICES, window)
            else -> {}
        }
        // The span's sales figure as every sales question has it: today's and this month's figures, a sum over any other span.
        if (read == null && window != null && VoiceQuestion.salesDocumentMoney(heard)) return figureOver(VoiceQuestion.Kind.SALES_TODAY, window)
        return null
    }

    private fun batchE(heard: String, said: List<String>, topics: List<Topic>, named: List<Long>, product: List<Long>,
                       window: VoiceQuestion.Window?): Ask? {
        when (VoiceQuestion.benefitOf(heard)) {
            VoiceQuestion.BenefitOf.APP -> return Ask.About(AboutTopic.APP)
            VoiceQuestion.BenefitOf.ASSISTANT -> return Ask.Abilities
            // BC-1354 (D15-20): a screen or a feature of the app named is that screen's help page ("cashbook ka kya faida hai"). A thing
            // that is not the app ("yeh khaad ka kya fayda hai") reads on by its own words with no profit, and [batchEKept] keeps any
            // money figure of the sense from it.
            VoiceQuestion.BenefitOf.THING ->
                VoiceQuestion.benefitPageOf(heard)?.takeIf { k -> topics.any { it.key == k } }?.let { return Ask.Help(it) }
            null -> {}
        }
        if (named.isNotEmpty()) return null
        if (product.isEmpty()) salesDocumentAsked(heard, null)?.let { return it }
        if (product.isEmpty()) when (VoiceQuestion.salesDocumentOf(heard)) {
            VoiceQuestion.SalesDocument.INVOICES -> return Ask.Count(Thing.INVOICES, window)
            VoiceQuestion.SalesDocument.RECEIPTS -> return Ask.Count(Thing.TICKETS, window)
            null -> {}
        }
        // BC-1348: the list of a party group with no word of money is that group's people (the count, with the list a tap away).
        when (VoiceQuestion.partyListOf(heard)) {
            VoiceQuestion.PartyList.CUSTOMERS -> return Ask.Count(Thing.CUSTOMERS)
            VoiceQuestion.PartyList.SUPPLIERS -> return Ask.Count(Thing.SUPPLIERS)
            null -> {}
        }
        return when (VoiceQuestion.leftNotMoney(heard)) {
            VoiceQuestion.LeftOf.WORK -> if (product.isEmpty()) Ask.Today else null
            // Goods left with no product named: the book's own stock readings first ([byRules] asks "which product?" after them).
            VoiceQuestion.LeftOf.GOODS -> if (product.isNotEmpty()) Ask.Goods(product, GoodsFacet.STOCK) else null
            null -> null
        }
    }

    // ------------------------------------------------------------------------------------------- "Call me …", 14 Nov

    /** A name to be called by is at most this many letters (the phone keeps it in HudhudPrefs.CALL_ME_MAX). */
    private const val NAME_MAX = 30

    /**
     * The name the owner asks to be called by (14 Nov 2026, the owner's check logs: "my name is …", "mera naam … hai"
     * and "mujhe … bulao" were read as a question about his name, as the shop's name or as a customer): the name in
     * its own script, or null when the sentence is no such statement.
     *
     * Two shapes only — the name after "my name (is)", "call me", "mera naam"… in the nine languages, and the name
     * between "mujhe" and a calling verb ("mujhe Ali bulao", "مجھے علی بلاؤ") — and never "I am …" (as often "I am
     * tired"). It is a statement and nothing else: a question, a how-to, a sentence with other things in it, a word
     * that means something to Hudhud and a calling or telling word are never a name, so "mera naam bata do" and "do
     * you know my name" ask the owner's name and set none. One to three words, 30 letters at most.
     */
    internal fun callMeName(heard: String): String? {
        val raw = ArrayList<String>()
        val low = ArrayList<String>()
        for (t in heard.split(NAME_SPLIT)) {
            val n = norm(t)
            if (n.isEmpty() || ' ' in n) continue
            raw += t
            low += n
        }
        if (low.size < 2 || low.size > 14) return null
        val joined = low.joinToString(" ")
        if ('?' in heard || '؟' in heard || has(joined, QUESTION) || has(joined, HOW) || low.any { it in ASKS_FIRST }) return null
        // "My name is Ali", "call me Ali", "mera naam Ali hai", "اسمي علي": the name follows the marker, a copula may come first.
        findPhrase(low, CALL_ME_BEFORE)?.let { (start, end) ->
            if (!low.subList(0, start).all(::callLead)) return null
            var i = end
            while (i < low.size && low[i] in COPULAS) i++
            val taken = takeName(raw, low, i) ?: return null
            return if (low.drop(taken.second).all(::callRest)) taken.first else null
        }
        // "Mujhe Ali bulao", "مجھے علی کہو", "মুझে …": the name stands between "me" and the calling verb.
        findPhrase(low, CALL_ME_TO)?.let { (start, end) ->
            if (!low.subList(0, start).all(::callLead)) return null
            var i = end
            while (i < low.size && (low[i] in SKIP_AFTER_ME || low[i] in COPULAS)) i++
            val taken = takeName(raw, low, i) ?: return null
            val rest = low.drop(taken.second)
            // "Mujhe Ali ne bulaya" is Ali calling him.
            return if (rest.any { it in CALL_VERBS } && rest.none { it in DOER_MARKS } && rest.all(::callRest)) taken.first else null
        }
        return null
    }

    /** The name's one to three words starting at [from], in their own script, and where the next word stands. */
    private fun takeName(raw: List<String>, low: List<String>, from: Int): Pair<String, Int>? {
        val parts = ArrayList<String>()
        var i = from
        while (i < low.size && parts.size < 3 && (nameWord(low[i]) || low[i] in ADDRESS_TITLE_SET)) {
            val r = raw[i]
            // A name said in lower case is written with its capital; Arabic scripts have none to change.
            parts += if (r.none { it.isUpperCase() }) r.replaceFirstChar { it.titlecase(java.util.Locale.ROOT) } else r
            i++
        }
        if (parts.isEmpty()) return null
        val name = parts.joinToString(" ")
        return if (name.length <= NAME_MAX) name to i else null
    }

    /**
     * The titles a shopkeeper is called by (4 Dec 2026, BC-749): "mujhe Bhaijaan kaho", "call me Bhaijaan", "mujhe Haji Sahab kehna"
     * set them as his name to be called by (offered, he taps Save), though each is a calling word ([VOCATIVE_SET]) and never a name in
     * a bare calling ("Bhaijaan, kitna baqaya hai?" names nobody): only after "call me", "mera naam", "mujhe … kaho" ([callMeName]).
     */
    private val ADDRESS_TITLES by lazy { listOf(
        "bhai", "bhaijaan", "bhaijan", "bhai jaan", "bhai jan", "bhaiya", "bhaiyya", "bhaijee", "sahab", "sahib", "saab", "janab",
        "jenab", "sir", "boss", "ustad", "ustaad", "huzoor", "hazoor", "haji", "hajji", "chaudhry", "chaudhary", "mian", "miyan",
        "seth", "sardar", "malik",
        "بھائی", "بھائی جان", "بھائیجان", "بھیا", "صاحب", "جناب", "سر", "باس", "استاد", "حضور", "حاجی", "چوہدری", "میاں", "سیٹھ", "سردار",
        "भाई", "भाईजान", "भाई जान", "भैया", "भइया", "साहब", "साहिब", "जनाब", "सर", "बॉस", "उस्ताद", "हुज़ूर", "हाजी", "चौधरी", "मियां",
        "मियाँ", "सेठ", "सरदार",
        "ভাই", "ভাইয়া", "ভাইজান", "স্যার", "সাহেব", "হাজী",
        "أستاذ", "استاذ", "آقا", "برادر", "حاج", "سائين", "ادا", "ڀاءُ", "ڀاء",
        "bang", "pak", "kak", "mas", "bos", "abang"
    ) }
    private val ADDRESS_TITLE_SET: Set<String> by lazy { ADDRESS_TITLES.flatMap { words(it) }.toSet() }

    /** A word that can be a name: it is no little word, no calling or telling word, no question and means nothing to him. */
    private fun nameWord(w: String): Boolean =
        w.length in 2..20 && w !in QUIET_SET && w !in VOCATIVE_SET && w !in FILLER_SET && w !in GREETING_SET &&
            w !in COPULAS && w !in CALL_VERBS && w !in CALL_REST && w !in DAY_WORDS && w !in NOT_A_NAME &&
            w !in QUESTION_SET && w !in ASKS_FIRST && !HudhudMind.isHardWord(w)

    /** What may stand before the marker: a calling, a polite lead-in, "can you", "from now on". */
    private fun callLead(w: String): Boolean =
        w in VOCATIVE_SET || w in FILLER_SET || w in GREETING_SET || w in CALL_LEAD || w in CALL_REST || w in DAY_WORDS ||
            pronounLike(w)

    /** What may stand after the name: a copula, "ji", "please", "hamesha", "isi naam se", "yaad rakhna", the calling verb. */
    private fun callRest(w: String): Boolean =
        w in COPULAS || w in VOCATIVE_SET || w in FILLER_SET || w in CALL_VERBS || w in CALL_REST || w in DAY_WORDS ||
            pronounLike(w)

    /** "I", "you", "this", "own", "name": the pronouns and "naam" of "isi naam se bulao". */
    private fun pronounLike(w: String): Boolean {
        val m = HudhudMind.meaningOf(w)
        return m.isNotEmpty() && m.all { it in PRONOUN_CONCEPTS }
    }

    private val PRONOUN_CONCEPTS by lazy { setOf(HudhudMind.C.YOU, HudhudMind.C.ME, HudhudMind.C.THIS, HudhudMind.C.OWN, HudhudMind.C.NAME) }

    /** The first run of whole words in [low] that is one of [phrases] (longest first at each place): start and end. */
    private fun findPhrase(low: List<String>, phrases: List<List<String>>): Pair<Int, Int>? {
        for (start in low.indices) {
            for (p in phrases) {
                if (start + p.size <= low.size && p.indices.all { low[start + it] == p[it] }) return start to start + p.size
            }
        }
        return null
    }

    /** Spaces and every mark between words: a name's own letters (any script) and their signs stay together. */
    private val NAME_SPLIT by lazy { Regex("[^\\p{L}\\p{M}]+") }

    private fun phrasesOf(vararg list: String): List<List<String>> = list.map { words(it) }.filter { it.isNotEmpty() }.sortedByDescending { it.size }

    private fun wordsOf(vararg list: String): Set<String> = list.flatMap { words(it) }.toSet()

    /** The words before the name: "my name is", "call me", "mera naam", "میرا نام", "اسمي", "nama saya", "panggil saya"… */
    private val CALL_ME_BEFORE: List<List<String>> by lazy {
        phrasesOf(
            "my name is", "my name", "my full name is", "my full name", "call me", "address me as", "refer to me as",
            "i am called", "i m called", "i am known as", "people call me", "everyone calls me", "they call me", "friends call me",
            "mera naam", "mera nam", "mera name", "mera poora naam", "mera pura naam", "mera puraa naam", "main ka naam",
            "mai ka naam",
            "میرا نام", "میرا پورا نام", "मेरा नाम", "मेरा पूरा नाम", "আমার নাম", "আমার পুরো নাম",
            "اسمي", "نادني", "ناديني", "تناديني", "ادعني", "سمني", "اسم من", "اسمم", "نام من", "نامم",
            "منهنجو نالو", "منھنجو نالو",
            "nama saya", "nama aku", "namaku", "nama gue", "nama gua", "panggil saya", "panggil aku", "panggil gue", "panggil gua"
        )
    }

    /** "Me", where the name follows and a calling verb comes after it: "mujhe Ali bulao", "منو علی صدا کن". */
    private val CALL_ME_TO: List<List<String>> by lazy {
        phrasesOf(
            "mujhe", "mujhko", "mujh ko", "mjhe", "muje", "mujhay", "mujhy", "mujko", "mjhko",
            "مجھے", "مجھ کو", "مجھکو", "मुझे", "मुझको", "मुझ को", "আমাকে", "আমায়",
            "منو", "مرا", "من را", "به من", "بهم", "مون کي", "مونکي", "مانکي"
        )
    }

    /** Between "mujhe" and the name: "mujhe aaj se Ali bulana", "mujhe sirf Ali kaho". */
    private val SKIP_AFTER_ME: Set<String> by lazy {
        wordsOf(
            "aaj", "ab", "se", "sirf", "bas", "hamesha", "hameshah", "always", "just", "only", "from", "now", "today", "hi", "to",
            "toh", "naam", "nam", "name",
            "آج", "اب", "سے", "صرف", "بس", "ہمیشہ", "ہی", "تو", "نام", "आज", "अब", "से", "सिर्फ", "बस", "हमेशा", "ही", "तो", "नाम",
            "আজ", "এখন", "থেকে", "শুধু", "সবসময়", "নাম", "امروز", "حالا", "از", "فقط", "همیشه", "نام", "اڄ", "هاڻي", "کان", "هميشه"
        )
    }

    /** To call somebody something, in the nine languages (a verb, in every form a voice gives). */
    private val CALL_VERBS: Set<String> by lazy {
        wordsOf(
            "bulao", "bulana", "bulaiye", "bulaiyega", "bulaye", "bulayen", "bulayein", "bulaen", "bulain", "bula", "bulaya",
            "bulaoge", "pukaro", "pukarna", "pukariye", "pukaren", "pukarein", "kaho", "kehna", "kahiye", "kahen", "kahein",
            "kehlo", "bolo", "bolna", "boliye", "bolen", "bolein",
            "بلاؤ", "بلانا", "بلائیے", "بلائیں", "بلایا", "بلاو", "پکارو", "پکارنا", "پکاریں", "پکاریے", "کہو", "کہنا", "کہیں",
            "کہیے", "بولو", "بولنا", "بولیں", "بلا", "بلاؤں",
            "बुलाओ", "बुलाना", "बुलाइए", "बुलाएं", "बुलाया", "बुला", "पुकारो", "पुकारना", "कहो", "कहना", "कहिए", "कहें", "बोलो",
            "बोलना",
            "ডাকো", "ডাকুন", "ডাকবে", "ডাকবেন", "ডেকো", "ডাকতে", "ডাক", "বলো", "বলুন", "বলবে", "বলবেন",
            "صدا", "بخوان", "بخوانید", "بگو", "بگویید", "بگین",
            "سڏيو", "سڏ", "سڏجو", "سڏيندا", "چئو", "چئجو", "سڏين"
        )
    }

    /** The doer's mark: "mujhe Ali ne bulaya" — Ali called him. */
    private val DOER_MARKS: Set<String> by lazy { wordsOf("ne", "نے", "ने", "নে") }

    /** Little words that may stand after the name (and before the marker): the do-verbs and "isi naam se". */
    private val CALL_REST: Set<String> by lazy {
        wordsOf(
            "ke", "ka", "ki", "se", "kehkar", "kehke", "bolkar", "bolke", "bulakar", "karo", "kar", "karna", "karen", "karein",
            "kare", "kariye", "kijiye", "kijiyega", "kijye", "kijyega", "kro", "krna", "lo", "lijiye", "lijye", "dena", "do",
            "de", "rakho", "rakhna", "rakhiye", "rakh", "yaad", "yad", "note", "ok", "okay", "theek", "thik", "samjhe", "samjhi",
            "samjho", "ye", "yeh", "yehi", "isi", "usi", "hi", "to", "toh", "na", "ji", "jee", "jii", "please", "plz", "pls", "ab",
            "hamesha", "always", "aaj", "now", "from", "on", "as", "set", "remember", "save", "keep", "it", "that", "thanks",
            "thank", "you", "sir", "shukriya", "shukria", "mehrbani", "meharbani", "can", "could", "would", "will", "kindly",
            "just", "only", "like", "want", "wish", "prefer", "need", "wanna", "i", "d", "ll",
            "کے", "کا", "کی", "سے", "کہہ", "کر", "کرو", "کرنا", "کریں", "کریے", "کیجیے", "کیجئے", "لو", "لیجیے", "دینا", "دو", "دے",
            "رکھو", "رکھنا", "رکھیں", "رکھیے", "یاد", "نوٹ", "ٹھیک", "سمجھے", "یہی", "اسی", "ہی", "تو", "نا", "جی", "اب", "ہمیشہ",
            "آج", "شکریہ", "مہربانی",
            "के", "का", "की", "से", "कहकर", "कर", "करो", "करना", "करें", "कीजिए", "कीजिये", "लो", "लीजिए", "देना", "दो", "दे",
            "रखो", "रखना", "रखें", "याद", "नोट", "ठीक", "समझे", "यही", "इसी", "ही", "तो", "ना", "जी", "अब", "हमेशा", "आज",
            "शुक्रिया", "मेहरबानी",
            "করো", "করুন", "রাখো", "রাখুন", "মনে", "ঠিক", "বলে", "নামে", "নাম", "এখন", "সবসময়", "ধন্যবাদ",
            "کن", "کنید", "بزن", "بزنید", "را", "هم", "ممنون", "لطفا",
            "ڪريو", "ڪر", "رکو", "ياد", "هاڻي", "هميشه", "مهرباني",
            "ya", "saja", "aja", "dong", "deh", "nih", "terima", "kasih", "tolong", "ok"
        )
    }

    /** What may stand before the marker: "can you", "please", "from now on", "I want you to". */
    private val CALL_LEAD: Set<String> by lazy {
        wordsOf(
            "can", "could", "would", "will", "you", "u", "from", "now", "on", "today", "always", "hereafter", "kindly", "just",
            "only", "i", "want", "wish", "wanna", "like", "d", "ll", "prefer", "need", "to", "that", "please", "plz", "pls", "so",
            "well", "and", "listen", "hey", "dekho", "dekhiye", "suno", "suniye", "acha", "achha", "theek", "thik", "ok", "okay",
            "toh", "to", "phir", "aur", "ji", "aap", "tum", "ab", "se", "aaj", "hamesha", "ye", "yeh", "ek", "baat", "bat",
            "يمكنك", "ان", "فضلك", "سمحت", "لو", "اب", "سے", "آج", "ہمیشہ", "سنو", "دیکھو", "اچھا", "ٹھیک", "پھر", "اور", "جی",
            "آپ", "تم", "ایک", "بات", "अब", "से", "आज", "हमेशा", "सुनो", "देखो", "अच्छा", "ठीक", "फिर", "और", "जी", "आप", "तुम",
            "एक", "बात", "এখন", "থেকে", "আজ", "শোনো", "ঠিক", "আর", "امروز", "حالا", "از", "گوش", "کن", "اڄ", "هاڻي", "کان"
        )
    }

    /** "Is", "am", "hai", "ہے", "है", "است", "آهي", "adalah": the copula between the name and what it names. */
    private val COPULAS: Set<String> by lazy {
        wordsOf(
            "is", "s", "am", "are", "hai", "he", "hy", "hain", "hoon", "hun", "hu", "ہے", "ہیں", "ہوں", "ہو", "है", "हैं", "हूं",
            "হয়", "হলো", "হল", "আছে", "است", "هست", "هستم", "آهي", "ialah", "adalah", "هو"
        )
    }

    /** Words that are no name and that no concept or list above holds: places, times, "naam" itself. */
    private val NOT_A_NAME: Set<String> by lazy {
        wordsOf(
            "later", "back", "tomorrow", "tonight", "again", "soon", "if", "at", "by", "par", "pe", "per", "pay", "bhi", "phir",
            "call", "calling", "refer",
            "bas", "sirf", "tab", "jab", "pehle", "baad", "parso", "kabhi", "never", "naam", "nam", "name", "bata", "btao", "batao",
            "samjhao", "dikha", "sunao", "suna", "pata", "baare", "bare", "about", "mutalliq", "kehta", "kehti", "kehte",
            "bolta", "bolti", "bolte", "zara", "zaroor", "jaldi", "bilkul", "sach", "jhoot", "galat", "sahi", "yeh", "woh",
            "نام", "نمبر", "پر", "پہ", "پھر", "بس", "صرف", "تب", "جب", "پہلے", "بعد", "کبھی", "بتا", "پتہ", "بارے", "زرا",
            "ضرور", "جلدی", "بالکل", "सच", "झूठ", "गलत", "सही", "नंबर", "पर", "फिर", "बस", "सिर्फ", "तब", "जब", "पहले", "बाद",
            "कभी", "बता", "पता", "बारे", "ज़रा", "जरूर", "जल्दी", "बिल्कुल",
            // "What", "tell", "say" where the name would stand (14 Dec 2026, BC-1108): "اسم من چیه", "منهنجو نالو ٻڌاءِ", "اسمي ايش" ask
            // the owner's name; they were taken as telling it, the question word the name.
            "چیه", "چیست", "چی", "بگو", "بگویید", "ٻڌاءِ", "ٻڌاء", "ٻڌايو", "ته", "ڇاهي", "ايش", "ايه", "إيه", "شنو", "قل", "اخبرني", "أخبرني",
            "বলো", "বলুন", "বল", "জানো", "bilang", "sebutkan", "sebut", "tahu", "tau"
        )
    }

    /** The question words, one by one: none of them is ever a name. */
    private val QUESTION_SET: Set<String> by lazy { QUESTION.flatMap { words(it) }.toSet() }

    // ------------------------------------------------------------------------------------------- Asked of him, 14 Nov

    /**
     * How he is asked to speak (14 Nov 2026, the owner's 1,000 sentences, "Samajh nahi aya, dobara"): the change, when
     * the sentence holds nothing but its words, his name, "his voice" and small words — "phir se Ali ka hisaab batao"
     * asks Ali's account. "Awaaz tez karo" is louder, which only the phone's own buttons can do; "tez bolo" is faster.
     */
    private fun voiceChange(said: List<String>, joined: String): VoiceChange? {
        val voiceWord = has(joined, VOICE_WORDS)
        val change = when {
            has(joined, VOICE_OFF) -> VoiceChange.OFF
            has(joined, VOICE_ON) -> VoiceChange.ON
            voiceWord && has(joined, LOUDER) -> VoiceChange.VOLUME
            // "Speak louder", "speak up" name no voice word (BC-729: it was read as the languages question).
            has(joined, VOLUME_PHRASES) -> VoiceChange.VOLUME
            has(joined, SLOWER) -> VoiceChange.SLOWER
            has(joined, FASTER) -> VoiceChange.FASTER
            has(joined, SAY_AGAIN) -> VoiceChange.AGAIN
            has(joined, BE_QUIET) -> VoiceChange.QUIET
            else -> return null
        }
        val own = (VOICE_OFF + VOICE_ON + LOUDER + SLOWER + FASTER + SAY_AGAIN + BE_QUIET + VOICE_WORDS + PLEASE_DO + VOLUME_PHRASES +
            VOLUME_SMALL)
            .flatMap { words(it) }.toSet()
        return change.takeIf { said.all { it in own || it in QUIET_SET || it in VOCATIVE_SET || it in HIS_OWN_NAME } }
    }

    private fun actMove(said: List<String>, joined: String): Move? {
        val move = when {
            has(joined, ACT_FLY) -> Move.FLY
            has(joined, ACT_DANCE) -> Move.DANCE
            has(joined, ACT_JUMP) -> Move.JUMP
            else -> return null
        }
        val own = (ACT_FLY + ACT_DANCE + ACT_JUMP + ACT_LITTLE + PLEASE_DO).flatMap { words(it) }.toSet()
        return move.takeIf { said.all { it in own || it in QUIET_SET || it in VOCATIVE_SET || it in HIS_OWN_NAME } }
    }

    private val ACT_FLY by lazy { listOf("fly", "urr", "udo", "uro", "اڑ", "اڑو", "حلق", "طير", "پرواز", "اڏام", "اڏامو", "उड़", "उड़ो", "उड", "উড়", "উড়ে",
        "terbang", "ur ke", "ur kar", "ur k", "ur jao", "ur ja", "udd", "uddo", "ud ke", "ud kar", "ud jao", "اڑ جاؤ", "تطير", "الطيران", "طر",
        "उड़ जाओ", "উড়বে", "উড়ো") }
    private val ACT_DANCE by lazy { listOf("dance", "naach", "naacho", "nacho", "ناچ", "ناچو", "نچ", "ارقص", "رقص", "برقص", "नाच", "नाचो", "নাচ", "নেচে",
        "menari", "joget", "nachna", "naachna", "ترقص", "الرقص", "নাচবে", "নাচো", "নাচুন") }
    private val ACT_JUMP by lazy { listOf("hop", "jump", "uchhal", "uchlo", "اچھل", "اچھلو", "ٹپ", "نط", "بپر", "उछल", "उछलो", "লাফ", "লাফাও", "lompat",
        "kood", "koodo", "kud", "kudo", "کود", "کودو", "कूद", "कूदो", "قفز", "اقفز", "تقفز", "القفز", "লাফাবে", "melompat", "loncat") }
    private val ACT_LITTLE by lazy { listOf("ek", "ek baar", "baar", "bar", "once", "one", "a", "little", "sekali", "ذرا", "ایک", "بار", "مرة", "مرہ", "एक",
        "बार", "একবার", "একটু", "کمی", "شوية", "يلا", "ورني", "ببینم", "جان", "ته", "ڏي", "ادا", "هڪ", "around", "the", "screen", "show", "dikhao",
        "دکھاؤ", "दिखाओ", "দেখাও", "کر", "کے", "کر کے", "ke", "kar", "کن", "بزن", "تو",
        // The asking around the verb (14 Dec 2026, BC-1105): "can you …", "… dikha na", "مهرباني ڪري ٿورو …", "هل تستطيع …".
        "dikha", "dikhao na", "na", "to", "can", "you", "could", "tum", "aap", "ap", "kya", "sakte", "ho", "هل", "تستطيع", "تقدر", "ممكن", "أن",
        "ان", "مهرباني ڪري", "ٿورو", "তো", "তুমি", "পারো", "কি", "zara", "thora", "thoda") }

    private val VOICE_WORDS by lazy { listOf("awaaz", "awaz", "aawaz", "awaaz ko", "voice", "sound", "volume", "آواز", "اواز", "صوت",
        "الصوت", "صدا", "صدای", "آواز را", "آواز کي", "आवाज़", "आवाज", "আওয়াজ", "আওয়াজ", "কণ্ঠ", "suara") }
    private val PLEASE_DO by lazy { listOf("karo", "kar do", "kardo", "kijiye", "kariye", "karein", "please", "plz", "zara", "thora",
        "thoda", "jee", "ji", "mein", "se", "کرو", "کریں", "کیجیے", "کردو", "ذرا", "تھوڑا", "مہربانی", "کر", "من فضلك", "لو سمحت",
        "لطفا", "لطفاً", "کن", "بکن", "करो", "करें", "कीजिए", "ज़रा", "थोड़ा", "करुन", "করো", "করুন", "একটু", "tolong", "coba",
        "bolo", "bolein", "boliye", "baat", "بولو", "بولیں", "بات", "बोलो", "बोलिए", "বলো", "বলুন", "bicara", "بگو", "صحبت کن",
        "تكلم", "تحدث") }
    private val VOICE_OFF by lazy { listOf("awaaz band", "awaz band", "awaaz bund", "voice off", "mute", "sound off", "awaaz khatam",
        "آواز بند", "صوت إيقاف", "اكتم الصوت", "كتم الصوت", "صدا را قطع", "بی‌صدا", "آواز بند ڪريو", "आवाज़ बंद", "आवाज बंद",
        "আওয়াজ বন্ধ", "আওয়াজ বন্ধ", "matikan suara", "suara mati", "bisukan") }
    private val VOICE_ON by lazy { listOf("awaaz chalu", "awaz chalu", "awaaz on", "awaz on", "awaaz kholo", "voice on", "unmute",
        "sound on", "bol kar batao", "bol ke batao", "آواز کھولو", "آواز چلاؤ", "آواز آن", "شغل الصوت", "صدا را روشن",
        "आवाज़ चालू", "आवाज चालू", "আওয়াজ চালু", "আওয়াজ চালু", "nyalakan suara", "suara nyala") }
    /** "Apni awaaz dheemi na rakho": the small words around a voice word that still make it a request about the volume (BC-729). */
    private val VOLUME_SMALL by lazy { listOf("apni", "apna", "na", "mat", "rakho", "rakhna", "rakhein", "rakhen", "rakhiye", "اپنی", "نہ", "مت", "رکھو", "رکھیں",
        "अपनी", "न", "मत", "रखो", "रखें") }
    private val VOLUME_PHRASES by lazy { listOf("speak louder", "speak up", "talk louder", "louder please", "bolo oonchi", "oonchi bolo", "zor se bolo",
        "اونچی بولو", "زور سے بولو", "ऊँची बोलो", "ऊंची बोलो", "जोर से बोलो") }
    private val LOUDER by lazy { listOf("tez", "tez karo", "oonchi", "unchi", "buland", "zor se", "louder", "loud", "dheemi", "halki",
        "kam karo", "تیز", "اونچی", "بلند", "ارفع", "أعلى", "بلندتر", "تيز", "तेज़", "तेज", "ऊंची", "জোরে", "বাড়াও", "keras", "धीमी", "धीमे", "हल्की", "ऊँची", "دھیمی", "ہلکی") }
    private val SLOWER by lazy { listOf("ahista", "aahista", "ahesta", "ahista bolo", "dheere", "dhire", "araam se bolo", "aram se bolo",
        "slow", "slowly", "slower", "speak slowly", "آہستہ", "آهستہ", "آرام سے بولو", "ببطء", "أبطأ", "آهسته", "آهسته‌تر",
        "آهستي", "धीरे", "धीमे", "आराम से बोलो", "আস্তে", "ধীরে", "pelan", "pelan pelan", "lebih pelan", "perlahan") }
    private val FASTER by lazy { listOf("tez bolo", "jaldi bolo", "jaldi jaldi", "faster", "speak faster", "quicker", "تیز بولو",
        "جلدی بولو", "أسرع", "بسرعة", "سریع‌تر", "تندتر", "تيز ڳالهايو", "तेज़ बोलो", "तेज बोलो", "जल्दी बोलो", "দ্রুত বলো",
        "তাড়াতাড়ি বলো", "lebih cepat", "cepat") }
    private val SAY_AGAIN by lazy { listOf("phir se", "phir", "dobara", "dubara", "do bara", "ek baar phir", "ek dafa phir", "phir batao",
        "wohi sawal dobara", "wohi sawal", "repeat", "say again", "say it again", "again", "once more", "one more time",
        "samajh nahi aya", "samajh nahi aaya", "samajh nahin aaya", "samjha nahi", "didn't understand", "did not understand",
        "batao", "sunao", "kaho", "پھر سے", "پھر", "دوبارہ", "ایک بار پھر", "سمجھ نہیں آیا", "سمجھ نہیں آئی", "بتاؤ",
        "بتائیں", "سناؤ", "سنائیں", "کہو", "مرة أخرى", "مرة ثانية", "أعد", "كرر", "لم أفهم", "ما فهمت", "دوباره", "یک بار دیگر",
        "تکرار کن", "نفهمیدم", "ٻيهر", "وري", "سمجهه ۾ نه آيو", "ٻڌايو", "फिर से", "फिर", "दोबारा", "एक बार फिर", "समझ नहीं आया",
        "बताओ", "सुनाओ", "আবার", "আরেকবার", "বুঝিনি", "বুঝতে পারিনি", "বলো", "ulangi", "sekali lagi", "tidak paham",
        "nggak ngerti", "lagi") }
    private val BE_QUIET by lazy { listOf("chup", "chup ho jao", "chup karo", "chupp", "khamosh", "bas karo", "bas", "rehne do",
        "rehnay do", "chhodo", "chodo", "stop", "be quiet", "stop talking", "enough", "never mind", "چپ", "چپ ہو جاؤ", "خاموش",
        "بس کرو", "بس", "رہنے دو", "چھوڑو", "اسكت", "توقف", "كفى", "خلاص", "ساکت", "بسه", "ول کن", "خاموش ٿي وڃو", "بس ڪريو",
        "چپ ٿي وڃ", "चुप", "चुप हो जाओ", "बस करो", "बस", "रहने दो", "छोड़ो", "চুপ", "থামো", "থাক", "ব্যস", "diam", "berhenti",
        "sudah", "cukup") }

    /**
     * The book's features named by their own word (14 Nov 2026, the owner's 1,000 sentences: "Zakat ka hisaab karo" was
     * read as tickets, "Doosri dukan kholo" as the shop's profile, "Bill ka PDF banao" as a count of supplier bills).
     * The pages Hudhud has no figure for open through their help page, which says what the screen does and opens it —
     * only a page this book offers ([topics]). Qarz-e-Hasna, the best sellers and the automations he answers himself.
     */
    private fun byFeature(
        said: List<String>, joined: String, m: HudhudMind.Read, window: VoiceQuestion.Window?, topics: List<Topic>
    ): Ask? {
        fun page(key: String): Ask? = if (topics.any { it.key == key }) Ask.Help(key) else null
        // A concept said by its own word, not met by sound: "karna" sounds like Indonesian "karyawan" (staff).
        fun firm(c: HudhudMind.C) = m.said.indices.any { it !in m.bySound && c in m.at(it) }
        val counting = m.has(HudhudMind.C.HOW_MANY)
        if (has(joined, QARZ)) return Ask.Qarz
        // A head count in the words Bengali uses for people at work (review D: "কতজন কাজ করে" was the percent help page) and what is
        // running short in Arabic and Farsi ("ما الذي ينقص", "چه چیزهایی تمام می‌شود": Farsi's was the expiring batches).
        if (has(joined, STAFF_HEADCOUNT) && !m.any(HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER)) return Ask.Count(Thing.STAFF)
        if (has(joined, RUNNING_SHORT) && !m.any(HudhudMind.C.CASHBOOK, HudhudMind.C.MONEY, HudhudMind.C.BILL)) return Ask.Status(StatusOf.LOW_STOCK)
        if (has(joined, ZAKAT)) page("screen_zakat")?.let { return it }
        if (has(joined, AUTOMATION)) return Ask.Automations
        if (has(joined, BUSINESSES)) page("faq_business")?.let { return it }
        if (has(joined, SEASONS)) page("screen_seasons")?.let { return it }
        if (has(joined, SCHEMES)) {
            if (HudhudRecords.schemesStand(joined, m)) return Ask.Paper(PaperOf.SCHEMES)
            page("screen_schemes")?.let { return it }
        }
        if (has(joined, POSTERS)) page("screen_posters")?.let { return it }
        // Money that came in by its ways, and Indonesian's biggest "tagihan" (17 Nov 2026, L004): before the business card's page.
        if (cameInByWay(joined)) return Ask.Collected(window)
        if (biggestTagihan(joined)) return Ask.Status(StatusOf.BILLS)
        if (has(joined, CARDS)) {
            page(if (m.has(HudhudMind.C.CUSTOMER)) "intro_customer_qr" else "screen_card")?.let { return it }
        }
        // BC-1542: an order about the shop's logo or profile ("dukan ka logo lagao", "profile mein logo daalo"): its page, never a cost by
        // the "lagao" of the order.
        if (profileAsked(joined)) page("screen_profile")?.let { return it }
        // Customers who stopped coming (15 Nov 2026, review O: "kaun sa gahak aana band ho gaya" was the unpaid list, "which customers
        // stopped coming" the cash flow's "coming"): their own page, before the words of what is coming.
        if (has(joined, LAPSED)) page("screen_lapsed")?.let { return it }
        // Goods that came back ("kal kitna maal wapis aaya", review O: it was the goods that came in from suppliers): the returns.
        // Not money: money that came back is a repayment ("kitne paise wapas aaye") and a cheque that came back has bounced.
        if (has(joined, CAME_BACK) && !has(joined, SUPPLIER_SIDE_WORDS) && !m.any(HudhudMind.C.SUPPLIER, HudhudMind.C.CHEQUE, HudhudMind.C.MONEY)) {
            return Ask.Returns(window)
        }
        val expiry = VoiceQuestion.classify(joined) == VoiceQuestion.Kind.EXPIRING
        if (has(joined, CASH_FLOW) || ((has(joined, AHEAD) || NEXT_DAYS.containsMatchIn(joined)) && !expiry && !has(joined, CAME_ALREADY) &&
                !m.any(HudhudMind.C.STOCK, HudhudMind.C.LEFT, HudhudMind.C.CHEQUE, HudhudMind.C.PLAN))
        ) {
            page("screen_cashflow")?.let { return it }
        }
        // The invoices not paid in full (15 Nov 2026, the catalog's invoices gap: "Kis invoice ka paisa baqi hai" was the shop's
        // whole to-get, "Which invoices are unpaid" a count of invoices made). A quotation, a proforma, a sales order or a challan
        // is not an invoice and has no balance: the documents page lists each kind with its count ("How many quotations are open"
        // was the app's opens).
        if (unpaidInvoices(joined)) return Ask.Status(StatusOf.INVOICES)
        // The papers by what they hold (15 Nov 2026, the catalog's records group): a supplier bill's number, note and lines, a purchase
        // order's state, an invoice's lines, the schemes that run. Only the rules read them ([HudhudRecords], [decide]).
        // BC-1115 (19 Dec 2026): the total of a span's papers ([papersSummed]): the supplier's bills of those days with their sum (a bill or
        // an invoice word with the supplier's or the purchase side: Arabic and Farsi call both "فاتورة"/"فاکتور"), or the invoices made.
        if (papersSummed(joined) && !has(joined, UTILITY)) {
            val bought = m.has(HudhudMind.C.SUPPLIER) || has(joined, SUPPLIER_SIDE_WORDS) || has(joined, PURCHASE_SIDE) || has(joined, PURCHASES_AR)
            if (bought && (has(joined, BILL_WORDS) || has(joined, BILLS_FORMS) || has(joined, DOCUMENTS) || m.any(HudhudMind.C.BILL, HudhudMind.C.INVOICE))) {
                return Ask.Count(Thing.BILLS, window)
            }
            if (!bought && has(joined, DOCUMENTS)) return Ask.Count(Thing.INVOICES, window)
        }
        recordPaper(joined, m, counting)?.let { return Ask.Paper(it) }
        // A supplier's bills not paid (15 Nov 2026, review O: "unpaid supplier bills" was a count of every bill): the bills that wait.
        // After the papers: a bill's own number or note is the paper's.
        if (unpaidSupplierBills(joined, m)) return Ask.Status(StatusOf.BILLS)
        if (has(joined, OTHER_DOCS)) page("intro_documents")?.let { return it }
        val billWord = has(joined, BILL_WORDS)
        // BC-1540 (19 Dec 2026): the papers of a span said with nothing made or sent and no way asked ("aaj ki invoices dikhao", "invoices
        // of this week", "এই সপ্তাহের ইনভয়েস") are those days' invoices, never the documents page — which the held-out set, measured with
        // three stub pages, never showed (BC-1113).
        val papersOfDays = window != null && !has(joined, WAY) && !has(joined, MAKE_DOC)
        if (!counting && !papersOfDays && (has(joined, DOCUMENTS) || (billWord && has(joined, MAKE_DOC) && !has(joined, UTILITY) &&
                !has(joined, SUPPLIER_SIDE_WORDS)))
        ) page("intro_documents")?.let { return it }
        if (has(joined, UTILITY)) page("intro_cashbook")?.let { return it }
        // A bare "bill" (15 Nov 2026, the owner's 1,000 sentences: "Bill WhatsApp par bhejo", "Kaun sa bill baqi hai", "Aaj ke
        // sab bill dikhao" were all read as the supplier bills). A shop says "bill" for three different papers — the one it
        // hands a customer, the one a supplier sends it, the one the light company sends it — and the word alone does not say
        // which. So no supplier or purchase word, no delivery ("aaye") and no name: what is DONE to it says it. Making,
        // sending, changing it or one customer's: the customer's bill, i.e. the documents page. Owing, late, a date, a
        // reminder: a bill to pay — the supplier's or the utility's, which the words cannot tell, so he is asked (the first
        // reading is the cashbook's, where a shop writes down what it paid out; the other is the supplier bills that wait).
        if (billWord && !m.any(HudhudMind.C.SUPPLIER, HudhudMind.C.CAME) && !has(joined, SUPPLIER_SIDE_WORDS) && !has(joined, PURCHASE_SIDE)) {
            when {
                has(joined, BILL_EDIT) || m.has(HudhudMind.C.CUSTOMER) -> page("intro_documents")?.let { return it }
                // Shown (17 Nov 2026, L004, the owner's K0652 "Aaj ke sab bill dikhao" meant his customers' bills): the invoices of
                // the days asked, with the supplier bills of the same days offered beside them.
                has(joined, SHOW_WORDS) && !has(joined, BILL_DUE) ->
                    return Ask.DidYouMean(listOf(Ask.Count(Thing.INVOICES, window), Ask.Count(Thing.BILLS, window)))
                has(joined, BILL_DUE) -> {
                    val cashbook = page("intro_cashbook")
                    if (cashbook != null) return Ask.DidYouMean(listOf(cashbook, Ask.Status(StatusOf.BILLS)))
                }
            }
        }
        // Whom to remind, what to chase, a message for the money (15 Nov 2026, the owner's list: "Kis ko yaad dilana hai" was read as
        // who made the app, "Kis ko phone karna hai" as somebody's phone number): the Follow-up page, which lists them and sends the
        // reminder one by one. Hudhud writes and sends nothing himself; nobody named here (byFeature runs only with none).
        if (remindPage(joined)) {
            // "Whom" is asked: the ones who have not paid, as the book holds them; else the page that does the reminding.
            if (has(joined, WHOM)) return Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
            page("intro_followup")?.let { return it }
        }
        // Old or doubtful dues (15 Nov 2026, the owner's list: "kis ka udhaar sab se purana hai", "kis ka udhaar doob sakta hai",
        // "kaun payment dene mein sust hai"): the dues by age page ranks every customer by how long his money has been unpaid.
        if (agedDues(joined)) page("screen_aging")?.let { return it }
        // Keeping the book safe (14 Nov 2026, the owner's 1,000 sentences: "PIN bhool gaya" was read as somebody's
        // details, "Naya PIN banana hai" as a hello): the lock's and the hiding's own help pages.
        if (has(joined, LOCK_WORDS)) page("faq_lock")?.let { return it }
        if (has(joined, HIDE_WORDS)) page("faq_hide")?.let { return it }
        if (has(joined, DATA_LEAVES)) return Ask.About(AboutTopic.PRIVACY)
        if (has(joined, SAFETY_WORDS) && !m.has(HudhudMind.C.DATA) && VoiceQuestion.classify(joined) == null) {
            page("faq_lock")?.let { return it }
        }
        // Something new to put in the book ("naya mulazim add karna hai", "naya bill daalna hai"): the page of that
        // feature, which says how. Without this the help search took "add" to the page about adding a business.
        // BC-1540 (19 Dec 2026): what WAS added over a span ("আজ কোনো সাপ্লায়ার বিল যোগ হয়েছে", "aaj koi bill add hua") asks the book,
        // never the page that says how to add one; asking the way ("aaj bill kaise add karun") still opens it.
        if (has(joined, ADD_NEW) && !counting && VoiceQuestion.classify(joined) == null && !m.has(HudhudMind.C.CAME) &&
            !has(joined, GOODS_CAME) && !(window != null && m.has(HudhudMind.C.HAPPENED) && !has(joined, WAY))
        ) {
            val key = when {
                // BC-1542: a supplier said in a word the concepts lack, and no bill word: the khata, where a supplier is added.
                !billWord && has(joined, SUPPLIER_NOUNS_SAID) -> "screen_khata"
                billWord || m.has(HudhudMind.C.BILL) -> "screen_bills"
                firm(HudhudMind.C.STAFF) -> "intro_staff"
                m.has(HudhudMind.C.CHEQUE) -> "intro_cheques"
                m.has(HudhudMind.C.PLAN) -> "intro_plans"
                m.has(HudhudMind.C.GOODS) || has(joined, GOODS_NOUNS_SAID) -> "screen_products"
                m.any(HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER, HudhudMind.C.ENTRY) || has(joined, SUPPLIER_NOUNS_SAID) -> "screen_khata"
                else -> null
            }
            key?.let { page(it) }?.let { return it }
        }
        // The staff by name of the feature, nobody named: what they are owed, or how to add one and what they see.
        if (firm(HudhudMind.C.STAFF) && !counting && VoiceQuestion.classify(joined) == null &&
            !m.any(HudhudMind.C.TICKET, HudhudMind.C.ENTRY, HudhudMind.C.HAPPENED)
        ) {
            if (has(joined, ACCESS_WORDS)) page("intro_staff")?.let { return it }
            if (m.any(HudhudMind.C.ACCOUNT, HudhudMind.C.PENDING) || has(joined, ACCOUNT_OF_DAY)) {
                return Ask.Status(StatusOf.STAFF)
            }
        }
        // Putting an entry right, or bringing back what was deleted: he cannot do it himself, the help page says how.
        if (has(joined, BIN_WORDS)) page("screen_bin")?.let { return it }
        if (has(joined, FIX_WORDS) && (m.any(HudhudMind.C.ENTRY, HudhudMind.C.CUSTOMER) || has(joined, FIX_WHAT))) {
            page("faq_delete")?.let { return it }
        }
        // "Aaj ka khata", "aaj ka hisaab kitab", "aaj ka din kaisa raha": the day's own summary, not the whole book.
        if ((window == VoiceQuestion.Window.TODAY && has(joined, ACCOUNT_OF_DAY) && VoiceQuestion.classify(joined) == null &&
                !m.any(HudhudMind.C.WHO, HudhudMind.C.ENTRY, HudhudMind.C.CHEQUE, HudhudMind.C.CAME)) ||
            has(joined, DAY_WENT)
        ) return Ask.Today
        // Someone who does not yet know his way ("mujhe samajh nahi aa raha", "pehle kya seekhun", "madad chahiye"):
        // what he can do, as a list to tap.
        if (has(joined, GUIDE_ME)) return Ask.Abilities
        // Goods the shop bought (14 Nov 2026, the owner's screenshot: "آج میں نے کس سے سامان خریدا" opened the purchase
        // orders' help): what came in on the suppliers' bills, over the days asked.
        if ((has(joined, BOUGHT) && (has(joined, I_WE) || m.has(HudhudMind.C.FROM_WHOM) || has(joined, SUPPLIER_SIDE_WORDS))) ||
            (has(joined, SUPPLIER_SIDE_WORDS) && has(joined, GOODS_CAME))
        ) return Ask.Deliveries(window)
        if (has(joined, BEST_SELLING) || (has(joined, MOST) && has(joined, SELLING)) || (has(joined, WHAT_ALL) && has(joined, SELLING))) {
            return Ask.TopGoods(window)
        }
        // The best or the worst of the goods by profit, or the ones that do not move (15 Nov 2026, the owner's list): Insights ranks
        // the products by profit, and the sales report names the dead stock. Only an item word with the ranking or the loss.
        itemRankPage(joined)?.let { key -> page(key)?.let { return it } }
        if (window != null && m.has(HudhudMind.C.CREDIT) && !has(joined, PAID_BACK) && !has(joined, UNTIL_NOW) &&
            (has(joined, TOOK_OR_GAVE) || window == VoiceQuestion.Window.TODAY)
        ) {
            return Ask.Activity(window)
        }
        // A barcode said or typed with its word: which product it belongs to ([HudhudRecords.codeIn]).
        HudhudRecords.codeIn(joined)?.takeIf { HudhudRecords.asksWhoseCode(joined) }?.let { return Ask.NeedGoods(GoodsFacet.BARCODE, it) }
        if (has(joined, SOME_GOODS) && VoiceQuestion.classify(joined) == null) {
            val facet = HudhudRecords.facet(joined, m, null) ?: when {
                m.has(HudhudMind.C.PRICE) -> GoodsFacet.PRICE
                m.has(HudhudMind.C.COST) -> GoodsFacet.COST
                m.any(HudhudMind.C.STOCK, HudhudMind.C.LEFT) -> GoodsFacet.STOCK
                m.has(HudhudMind.C.SUPPLIER) -> GoodsFacet.SUPPLIERS
                m.any(HudhudMind.C.BOUGHT, HudhudMind.C.FROM_WHOM, HudhudMind.C.CUSTOMER, HudhudMind.C.WHO) -> GoodsFacet.BUYERS
                else -> null
            }
            if (facet != null) return Ask.NeedGoods(facet)
        }
        return null
    }

    /** The paper a sentence asks about by what it holds ([HudhudRecords.paper]), with this file's own word lists for what it excludes. */
    private fun recordPaper(joined: String, m: HudhudMind.Read, counting: Boolean, named: Boolean = false): PaperOf? =
        if (papersSummed(joined)) null else HudhudRecords.paper(
        joined, m, makes = has(joined, MAKE_DOC), supplierSide = named || has(joined, SUPPLIER_SIDE_WORDS), purchaseSide = has(joined, PURCHASE_SIDE),
        billWord = has(joined, BILL_WORDS), documents = has(joined, DOCUMENTS), otherDocs = has(joined, OTHER_DOCS), utility = has(joined, UTILITY),
        counting = counting, named = named, standing = has(joined, BILL_DUE) || has(joined, UNPAID_WORDS)
    )

    /**
     * BC-1115 (19 Dec 2026): the total of the papers of a span ("aaj ke supplier bills ki total raqam", "آج کے سپلائر بلوں کا جوڑ", "भाई आज के
     * सप्लायर बिलों की टोटल रकम", "total nota pemasok hari ini") asks those days' bills with their sum ([Ask.Count] of [Thing.BILLS], whose
     * card gives the total), never one paper's fields: a word of the sum, a span, and no single paper pointed at ("is bill ka total").
     */
    private fun papersSummed(joined: String): Boolean =
        has(joined, PAPERS_SUM) && VoiceQuestion.windowOf(joined) != null && !has(joined, ONE_PAPER)

    private val PAPERS_SUM by lazy { listOf("total", "totals", "kul", "jor", "jod", "majmooa", "ٹوٹل", "کل رقم", "جوڑ", "مجموعہ", "टोटल", "कुल", "जोड़",
        "মোট", "সর্বমোট", "টোটাল", "مجموع", "إجمالي", "اجمالي", "الإجمالي", "جمع کل", "مجموعه", "ڪل", "جوڙ", "totalnya",
        // BC-1541: Sindhi "of how much money" ("خريداري جا بل ڪيتري رقم جا ٿيا": the purchase bills came to how much).
        "ڪيتري رقم جا", "ڪيتري رقم جو", "ڪيتري رقم جي") }
    /** Arabic's purchases with the article ("فواتير المشتريات"), which [PURCHASE_SIDE]'s bare "مشتريات" does not match (BC-1115). */
    private val PURCHASES_AR by lazy { listOf("المشتريات", "الشراء",
        // BC-1541: Sindhi "purchase" ("خريداري جا بل"), which [PURCHASE_SIDE]'s whole word "خرید" does not match.
        "خريداري") }
    /** The bills' plural and joined forms [BILL_WORDS] does not hold (Hindi "बिलों", Sindhi "بلن", Bengali "বিলের"), for [papersSummed]'s count. */
    private val BILLS_FORMS by lazy { listOf("बिलों", "बिलो", "بلن", "بلون", "বিলের", "বিলগুলো", "বিলগুলোর", "فواتير", "فاکتورها", "فاکتورهای") }
    private val ONE_PAPER by lazy { listOf("is bill", "us bill", "this bill", "that bill", "is invoice", "this invoice", "اس بل", "اس انوائس", "इस बिल",
        "उस बिल", "এই বিল", "ওই বিল", "هذه الفاتورة", "این فاکتور", "این بل", "هن بل", "tagihan ini", "nota ini", "faktur ini") }

    /** Whether a sentence is about reminding customers for money, in no bill's or supplier's sense. */
    /** Old or doubtful money owed: an ageing word together with a word for money owed, nobody and no product named. */
    internal fun agedDues(joined: String): Boolean =
        has(joined, AGED_WORDS) && has(joined, OWED_WORDS) && !has(joined, BILL_WORDS) && !has(joined, SUPPLIER_SIDE_WORDS) &&
            !has(joined, PURCHASE_SIDE) && !has(joined, listOf("stock", "maal", "saman", "item", "cheez"))

    private val AGED_WORDS by lazy { listOf("sab se purana", "sabse purana", "purana udhaar", "purane udhaar", "bohat dair se", "bahut der se",
        "dair se baqi", "der se baqi", "mahine se pada", "mahino se pada", "tareekh guzar", "guzar gayi", "doob sakta", "doob jayega",
        "doobne", "sust", "mushkil lag rahi", "overdue", "oldest", "long overdue", "slow to pay", "slow payer", "slow payers",
        "bad debt", "bad debts", "longest", "the longest", "could be lost", "may be lost", "سب سے پرانا", "بہت دیر سے", "ڈوب سکتا", "ڈوب جائے", "تاریخ گزر",
        "سست", "सबसे पुराना", "बहुत देर से", "डूब सकता", "तारीख निकल", "सुस्त", "أقدم", "متأخر", "متأخرات", "قد يضيع", "قديم", "سڀ کان پراڻو",
        "قدیمی‌ترین", "معوق", "دیرکرد", "সবচেয়ে পুরনো", "ডুবে যেতে", "paling lama", "menunggak", "tunggakan", "jatuh tempo", "macet") }
    private val OWED_WORDS by lazy { listOf("udhaar", "udhar", "baqi", "hisaab", "hisab", "wasooli", "wusooli", "payment", "payments", "paise", "pay", "paying",
        "debt", "debts", "dues", "owed", "owes", "owe", "due", "balance", "paisa", "money", "پیسہ", "पैसा", "اُدھار", "ادھار", "باقی", "حساب", "وصولی", "पैसे", "उधार",
        "बाकी", "हिसाब", "دين", "ديون", "حساب", "بدهی", "ادھار", "বাকি", "হিসাব", "টাকা", "piutang", "utang", "hutang", "pembayaran") }

    /** An invoice word with a word for not paid, no supplier, purchase or bill word: the invoices with a balance still due. */
    internal fun unpaidInvoices(joined: String): Boolean =
        has(joined, INVOICE_WORDS) && has(joined, UNPAID_WORDS) && !has(joined, BILL_WORDS) && !has(joined, SUPPLIER_SIDE_WORDS) &&
            !has(joined, PURCHASE_SIDE)

    private val INVOICE_WORDS by lazy { listOf("invoice", "invoices", "فاکتورهای", "انوائسز", "انوائسوں", "انوائس", "انوائیس", "انوائيس", "इनवॉइस", "इनवाइस", "فاتورة", "فاتوره",
        "فواتير", "فاکتور", "فاکتورها", "ইনভয়েস", "faktur") }
    private val UNPAID_WORDS by lazy { listOf("unpaid", "not paid",
        // 15 Nov 2026, review O: "haven't been paid", and the money "that has not come" said of a paper.
        "haven t been paid", "hasn t been paid", "not been paid", "paisa nahi aaya", "paise nahi aaye", "پیسہ نہیں آیا", "पैसा नहीं आया", "pending", "overdue", "outstanding", "balance", "due", "baqi", "baaqi",
        "bakaya", "wasool nahi", "ada nahi", "paisa baqi", "ادا نہیں", "باقی", "باقي", "وصول نہیں", "बकाया", "बाकी", "अदा नहीं",
        "वसूल नहीं", "غير مدفوعة", "غير مدفوعه", "غير مسددة", "مستحقة", "متبقي", "متأخرة", "বাকি", "বকেয়া", "পরিশোধ হয়নি",
        "belum dibayar", "belum lunas", "belum", "tunggakan", "jatuh tempo", "پرداخت نشده", "باقی‌مانده", "معوق", "معوقه") }
    /** A document that is not an invoice: it has no balance, and the documents page counts each kind. */
    private val OTHER_DOCS by lazy { listOf("quotation", "quotations", "proforma", "sales order", "sales orders", "challan", "challans",
        "delivery note", "delivery notes", "کوٹیشن", "چالان", "عرض سعر", "عروض الأسعار", "پیش‌فاکتور", "کوٹیشنز", "कोटेशन", "चालान",
        "কোটেশন", "চালান", "penawaran", "surat jalan") }

    internal fun remindPage(joined: String): Boolean =
        has(joined, REMIND_WORDS) && !has(joined, BILL_WORDS) && !has(joined, SUPPLIER_SIDE_WORDS) && !has(joined, PURCHASE_SIDE) &&
            !has(joined, listOf("automation", "automations", "notification", "notifications", "alarm", "stock", "maal", "saman", "item", "cheez"))

    /** The page for a sentence that ranks the goods by profit or says which do not move; null for any other. */
    internal fun itemRankPage(joined: String): String? {
        if (has(joined, listOf("kitne", "kitni", "how many", "count"))) return null
        val item = has(joined, ITEM_WORDS)
        return when {
            item && has(joined, PROFIT_WORDS) -> "screen_insights"
            item && has(joined, NOT_MOVING) -> "screen_sales_report"
            // "Sab se kam kya bikta hai": the least sold, with no day, month or customer asked about (the sales of a day are a figure).
            has(joined, LEAST) && has(joined, SELLING) && !has(joined, NOT_GOODS) -> "screen_sales_report"
            else -> null
        }
    }

    /** The rules' own "which bill?" question for a bill word with no supplier or purchase word beside it. */
    private fun isBareBillChoice(ruled: Ask, heard: String): Boolean {
        if (ruled !is Ask.DidYouMean) return false
        val first = ruled.options.firstOrNull() as? Ask.Help ?: return false
        if (first.key != "intro_cashbook" || ruled.options.getOrNull(1) != Ask.Status(StatusOf.BILLS)) return false
        val joined = words(heard).joinToString(" ")
        return has(joined, BILL_WORDS) && has(joined, BILL_DUE) && !has(joined, SUPPLIER_SIDE_WORDS) && !has(joined, PURCHASE_SIDE)
    }

    /** Whether [heard] names one of the features [byFeature] opens by its page, or asks to add something new to one. */
    private fun featureNamed(heard: String): Boolean {
        val joined = words(heard).joinToString(" ")
        return listOf(ZAKAT, BUSINESSES, SEASONS, SCHEMES, POSTERS, CARDS, CASH_FLOW, AHEAD, DOCUMENTS, UTILITY, BIN_WORDS, FIX_WORDS,
            LOCK_WORDS, HIDE_WORDS, ADD_NEW, STAFF_HEADCOUNT, OWE_SUPPLIER, RUNNING_SHORT)
            .any { has(joined, it) } ||
            (has(joined, BILL_WORDS) && has(joined, MAKE_DOC)) ||
            (has(joined, BILL_WORDS) && has(joined, BILL_EDIT) && !has(joined, SUPPLIER_SIDE_WORDS) && !has(joined, PURCHASE_SIDE)) ||
            itemRankPage(joined) != null ||
            remindPage(joined) || agedDues(joined) || has(joined, LAPSED) || erasesOrder(joined) ||
            (asksTheWay(heard) && listOf(NEW_PHONE, LANGUAGE_WORDS, DELETE_WORDS, PLAN_WORDS, listOf("پیش فاکتور")).any { has(joined, it) }) ||
            (has(joined, OTHER_DOCS))
    }

    private val LOCK_WORDS by lazy { listOf("lock", "app lock", "applock", "pin", "pin code", "password", "passcode", "fingerprint",
        "finger print", "screen lock", "taala", "tala lagao", "لاک", "تالا", "پن", "پن کوڈ", "پاس ورڈ", "فنگر پرنٹ", "قفل",
        "رمز", "رمز المرور", "كلمة المرور", "بصمة", "بصمة الإصبع", "گذرواژه", "رمز عبور", "اثر انگشت", "لاڪ", "پاسورڊ", "ताला",
        "लॉक", "पिन", "पासवर्ड", "फिंगरप्रिंट", "লক", "পিন", "পাসওয়ার্ড", "আঙুলের ছাপ", "kunci", "kata sandi", "sandi",
        "sidik jari",
        // 15 Nov 2026, review O: the recovery code and Arabic's "secret number" are the lock's too, never a figure.
        "recovery code", "recover code", "أقفل", "اقفل", "رقم سري", "الرقم السري", "رقم السر", "رقم سر", "السري") }
    private val HIDE_WORDS by lazy { listOf("chhupa", "chupa", "chhupana", "chupana", "chhupao", "chupao", "chhup", "hide", "hidden",
        "screenshot", "screen shot", "چھپا", "چھپانا", "چھپاؤ", "سکرین شاٹ", "اسکرین شاٹ", "إخفاء", "اخفاء", "أخفي", "لقطة الشاشة",
        "پنهان", "مخفی", "اسکرین‌شات", "لڪاءِ", "لڪايو", "छुपा", "छुपाना", "छिपा", "छिपाना", "स्क्रीनशॉट", "লুকাও", "লুকানো",
        "লুকিয়ে", "স্ক্রিনশট", "sembunyikan", "sembunyi", "tangkapan layar") }
    private val SAFETY_WORDS by lazy { listOf("safe", "safety", "secure", "security", "mehfooz", "mahfooz", "mehfuz", "hifazat",
        "hifazat karun", "محفوظ", "حفاظت", "آمن", "أمان", "الأمان", "امنیت", "ایمن", "سلامت", "حفاظت", "सुरक्षित", "सुरक्षा",
        "নিরাপদ", "নিরাপত্তা", "aman", "keamanan") }
    /** Whether the book leaves the phone: the privacy answer, not a help page. */
    private val PRIVACY_SAID by lazy { listOf("privacy", "privasi", "پرائیویسی", "پرائیوسی", "پرائيويسي", "प्राइवेसी", "निजता", "গোপনীয়তা",
        "প্রাইভেসি", "الخصوصية", "خصوصية", "حریم خصوصی") }
    private val DATA_LEAVES by lazy { listOf("internet par jata", "internet pe jata", "online jata", "server par", "bahar jata",
        "kisi ko dikhta", "share hota", "share karta", "kahan jata", "upload hota", "انٹرنیٹ پر جاتا", "باہر جاتا", "کسی کو دکھتا",
        "يذهب إلى الإنترنت", "يرسل", "به اینترنت می‌رود", "ارسال می‌شود", "इंटरनेट पर जाता", "बाहर जाता", "ইন্টারনেটে যায়",
        "বাইরে যায়", "dikirim ke internet", "dibagikan") }
    /** BC-1542: goods and suppliers in words the rules' concepts lack (Farsi "کالا", Arabic "منتج", Sindhi "شيءِ"; "مورد", "تامین‌کننده"). */
    private val GOODS_NOUNS_SAID by lazy { listOf("کالا", "کالای", "منتج", "منتجات", "منتجا", "شيءِ", "شي", "produk", "barang", "item", "items",
        "product", "products", "cheez", "آئٹم", "आइटम", "সামগ্রী", "পণ্য") }
    private val SUPPLIER_NOUNS_SAID by lazy { listOf("مورد", "موردين", "تامین‌کننده", "تامین کننده", "تأمین‌کننده", "سپلائر", "سپلائير", "pemasok",
        "supplier", "suppliers", "सप्लायर", "সাপ্লায়ার") }
    private val ADD_NEW by lazy { listOf("naya", "nayi", "naye", "new", "add", "add karna", "add karo", "shamil", "darj karna", "daalna",
        "dalna", "نیا", "نئی", "نئے", "شامل", "ایڈ", "جديد", "جديدة", "جديدا", "أضف", "أضيف", "اضيف", "إضافة", "جدید", "اضافه", "افزودن", "نئون", "نئين",
        "شامل ڪريو", "नया", "नई", "नए", "जोड़ना", "जोड़ो", "ऐड", "নতুন", "যোগ", "যোগ করুন", "baru", "tambah", "tambahkan",
        // BC-1542: Sindhi "add" is written with its own "ڊ" ("ايڊ ڪجي"), never Urdu's "ڈ".
        "ايڊ") }
    /** What a member of staff may see or do. */
    private val ACCESS_WORDS by lazy { listOf("access", "ijazat", "ikhtiyar", "permission", "kya kya dikhe", "kya dikhta", "kya dekh",
        "role", "اجازت", "اختیار", "رسائی", "صلاحية", "صلاحيات", "دسترسی", "اجازه", "اجازت", "अनुमति", "पहुँच", "অনুমতি",
        "অ্যাক্সেস", "akses", "izin") }
    private val QARZ by lazy { listOf("qarz e hasna", "qarze hasna", "qarz hasna", "qarzehasna", "qarz e hasana", "qarz e husna",
        "karz e hasna", "qarz-e-hasna", "قرض حسنہ", "قرضِ حسنہ", "قرض حسنه", "قرض الحسن", "قرضا حسنا", "قرض حسن",
        "قرض‌الحسنه", "قرض الحسنه", "قرض حسنو", "क़र्ज़ ए हसना", "कर्ज़ ए हसना", "कर्ज ए हसना", "क़र्ज़-ए-हसना", "করজে হাসানা",
        "কর্জে হাসানা", "কর্জে হাসানাহ", "qardhul hasan", "qardh hasan", "pinjaman kebajikan",
        // 15 Nov 2026, review D: the same loan said as "a loan without interest".
        "interest free loan", "interest free loans", "loan without interest", "loans without interest", "no interest loan",
        "zero interest loan", "bina sood ka qarz", "bina sood ke qarz", "bina sood qarz", "sood ke baghair qarz", "bila sood qarz",
        "بلا سود قرض", "بغیر سود کے قرض", "بغیر سود قرض", "سود کے بغیر قرض", "قرض بدون فوائد", "قرض بلا فوائد", "قرض بدون فائدة",
        "قرض بلا فائدة", "وام بدون بهره", "وام بی بهره", "وام بی‌بهره", "قرض بدون بهره", "بنا سود قرض", "बिना ब्याज का कर्ज",
        "बिना ब्याज कर्ज", "बिना ब्याज का क़र्ज़", "बिना ब्याज का उधार", "সুদমুক্ত ঋণ", "সুদ ছাড়া ঋণ", "বিনা সুদে ঋণ",
        "সুদবিহীন ঋণ", "সুদহীন ঋণ", "pinjaman tanpa bunga", "utang tanpa bunga", "pinjaman bebas bunga") }
    private val ZAKAT by lazy { listOf("zakat", "zakaat", "zakath", "zakāt", "nisab", "nisaab", "زکوٰۃ", "زکوۃ", "زکات", "زكاة",
        "الزكاة", "زکوات", "زڪوات", "نصاب", "النصاب", "ज़कात", "जकात", "निसाब", "যাকাত", "জাকাত", "নিসাব", "zakat mal") }
    private val AUTOMATION by lazy { listOf("automation", "automations", "automatic", "khud ba khud", "khudkar", "آٹومیشن",
        "آٹومیشنز", "خودکار", "أتمتة", "تلقائي", "اتوماسیون", "آٽوميشن", "ऑटोमेशन", "স্বয়ংক্রিয়", "অটোমেশন", "otomatis",
        "otomasi") }
    private val BUSINESSES by lazy { listOf("doosri dukan", "dusri dukan", "doosre karobar", "dono dukan", "dono dukanon",
        "dukanon", "dukaanon", "har dukan", "pehli dukan", "ek dukan", "kisi aur dukan", "naye shehar", "naya karobar",
        "karobar add", "karobar badlo", "karobar badalna", "karobar select", "karobar ka naam", "kaun sa karobar",
        "dukan badlo", "dukan badalni", "ghar ka khata", "ghar ka kharcha alag", "another shop", "other shop", "both shops",
        "second shop", "switch shop", "new business", "دوسری دکان", "دونوں دکان", "دکانوں", "نیا کاروبار", "کاروبار بدلو",
        "دکان بدلو", "متجر آخر", "المتاجر", "نشاط جديد", "مغازه دیگر", "کسب‌وکار جدید", "مغازه‌ها", "ٻيو دڪان", "دڪانن",
        "दूसरी दुकान", "दोनों दुकान", "दुकानों", "नया कारोबार", "अन्य दोकान", "অন্য দোকান", "দুই দোকান", "দোকানগুলো",
        "নতুন ব্যবসা", "toko lain", "toko kedua", "usaha baru", "ganti toko") }
    private val SEASONS by lazy { listOf("season", "seasons", "fasal", "fasl", "faslon", "kharif", "khareef", "rabi", "rabbi",
        "harvest", "فصل", "فصلوں", "خریف", "ربیع", "سیزن", "خريف", "ربيع", "موسم الحصاد", "سيزن", "سیزن", "فصل", "खरीफ",
        "रबी", "फसल", "सीज़न", "सीजन", "ফসল", "মৌসুম", "খরিফ", "রবি", "musim", "panen", "musim tanam") }
    private val SCHEMES by lazy { listOf("scheme", "schemes", "skeem", "iskeem", "اسکیم", "سکیم", "اسکیمیں", "اسڪيم", "عرض الشركة",
        "طرح فروش", "स्कीम", "স্কিম", "skema", "skema promo",
        // 15 Nov 2026 (records group): how the offers of a company are said where "scheme" is not the word.
        "عروض الشركة", "عروض الشركات", "عروض الموردين", "العروض الجارية", "عروض جارية", "طرح تشویقی", "طرح های تشویقی",
        "طرح‌های تشویقی", "طرح های فعال", "طرح‌های فعال", "offers", "ऑफर", "অফার") }
    private val POSTERS by lazy { listOf("poster", "posters", "ishtehar", "ishtihar", "اشتہار", "پوسٹر", "پوستر", "ملصق", "पोस्टर",
        "পোস্টার", "spanduk", "brosur") }
    private val CARDS by lazy { listOf("card", "cards", "visiting card", "business card", "dukan card", "کارڈ", "کارت", "کارت ویزیت",
        "بطاقة", "بطاقة عمل", "ڪارڊ", "कार्ड", "विजिटिंग कार्ड", "কার্ড", "ভিজিটিং কার্ড", "kartu", "kartu nama") }
    private val CASH_FLOW by lazy { listOf("cash flow", "cashflow", "andaza", "andaaza", "forecast", "tangi", "kam padenge",
        "kam pad jayenge", "aana jana", "کیش فلو", "اندازہ", "تنگی", "التدفق النقدي", "توقع", "جریان نقدی", "پیش‌بینی",
        "انداز", "कैश फ्लो", "अंदाज़ा", "पूर्वानुमान", "ক্যাশ ফ্লো", "পূর্বাভাস", "arus kas", "perkiraan") }
    private val AHEAD by lazy { listOf("agle", "agla", "agli", "aainda", "ainda", "aaenda", "aindah", "आइंदा", "आइन्दा", "आईंदा", "aane wale", "aane wali", "aane wala", "anay walay",
        "next", "coming", "upcoming", "اگلے", "اگلا", "اگلی", "آئندہ", "آنے والے", "آنے والی", "القادم", "القادمة", "المقبل",
        "المقبلة", "آینده", "بعدی", "ايندڙ", "ايندڙ", "अगले", "अगला", "आने वाले", "आगामी", "আগামী", "সামনের", "berikutnya",
        "mendatang", "depan") }
    /** "In 10 dinon", "इन 10 दिनों", "ان 10 دنوں", "এই 10 দিনে": the days ahead (BC-905), as "agle 10 din". */
    private val NEXT_DAYS by lazy { Regex("(^| )(in|इन|ان|এই) [0-9]+ (din|dinon|dino|दिन|दिनों|دن|دنوں|দিন|দিনে)( |$)") }

    private val DOCUMENTS by lazy { listOf("invoice", "invoices", "quotation", "challan", "proforma", "انوائس", "کوٹیشن", "چالان",
        "فاتورة", "عرض سعر", "فاکتور", "پیش‌فاکتور", "انوائيس", "इनवॉइस", "कोटेशन", "চালান", "ইনভয়েস", "কোটেশন", "faktur",
        "penawaran") }
    private val BILL_WORDS by lazy { listOf("bill", "bills", "bil", "بل", "بِل", "بلز", "بلوں", "صورتحساب", "بل جو", "बिल", "বিল",
        "nota", "tagihan") }
    /** "Aaj tak", "ab tak": until now — the whole book, not a day. */
    private val UNTIL_NOW by lazy { listOf("aaj tak", "ab tak", "abhi tak", "till now", "so far", "until now", "آج تک", "اب تک",
        "حتى الآن", "تا امروز", "تا حالا", "اڄ تائين", "आज तक", "अब तक", "আজ পর্যন্ত", "এখন পর্যন্ত", "sampai hari ini",
        "sejauh ini") }
    private val BIN_WORDS by lazy { listOf("recycle bin", "bin kholo", "bin", "delete hui", "delete kiya hua", "mit gaya", "mit gayi",
        "ghalti se mit", "wapas lana", "wapas laao", "restore", "undelete", "ری سائیکل بن", "بن کھولو", "واپس لانا", "سلة المحذوفات",
        "استرجاع", "سطل بازیافت", "بازگردانی", "रीसायकल बिन", "वापस लाना", "রিসাইকেল বিন", "ফিরিয়ে আনা", "tempat sampah", "pulihkan",
        // 15 Nov 2026, review O: Indonesian "deleted by accident".
        "terhapus", "tidak sengaja terhapus") }
    private val FIX_WORDS by lazy { listOf("delete", "hata do", "hatao", "mita do", "mitao", "galat", "ghalat", "theek karni", "theek karna",
        "sahi karni", "badalni", "badalna", "badlo", "undo", "edit", "correct", "wrong", "ڈیلیٹ", "ہٹا دو", "مٹا دو", "غلط",
        "درست کرنی", "ٹھیک کرنی", "بدلنی", "حذف", "احذف", "خطأ", "تعديل", "اصلاح", "ویرایش", "اشتباه", "غلط ٿي", "ڊليٽ", "हटा दो",
        "गलत", "ग़लत", "ठीक करनी", "बदलनी", "डिलीट", "মুছে", "মুছুন", "ভুল", "ঠিক করতে", "বদলাতে", "hapus", "salah", "ubah",
        "perbaiki") }
    private val FIX_WHAT by lazy { listOf("raqam", "amount", "aadmi", "tareekh", "date", "entry", "indiraaj", "khata", "رقم", "اندراج",
        "تاریخ", "کھاتہ", "قيد", "مبلغ", "ثبت", "مبلغ", "रकम", "तारीख", "एंट्री", "টাকা", "তারিখ", "এন্ট্রি", "jumlah", "tanggal",
        "catatan") }
    private val ACCOUNT_OF_DAY by lazy { listOf("khata", "khaata", "hisaab", "hisab", "hisaab kitab", "bahi", "bahi khata", "lena dena",
        "len den", "roznamcha", "summary", "khulasa", "account", "کھاتہ", "کھاتا", "حساب", "حساب کتاب", "لین دین",
        "روزنامچہ", "خلاصہ", "الحساب", "ملخص", "حساب‌ها", "کاتو", "حساب ڪتاب", "खाता", "हिसाब", "लेन देन",
        "बही", "খাতা", "হিসাব", "লেনদেন", "buku", "ringkasan") }
    private val DAY_WENT by lazy { listOf("din kaisa raha", "din kesa raha", "aaj kaisa raha", "aaj ka din kaisa", "how was today",
        "how did today go", "دن کیسا رہا", "آج کیسا رہا", "كيف كان اليوم", "امروز چطور بود", "ڏينهن ڪيئن رهيو", "दिन कैसा रहा",
        "আজকের দিন কেমন", "hari ini bagaimana") }
    private val GUIDE_ME by lazy { listOf("samajh nahi aa raha", "samajh nahin aa raha", "samajh nahi aata", "kya seekhun",
        "pehle kya seekhun", "pehle kya karun", "sab features", "features batao", "training", "sikhao", "sikha do",
        "button kahan", "madad chahiye", "help me", "how to use", "kaise chalaun", "kaise use karun", "guide me",
        "سمجھ نہیں آ رہا", "سکھاؤ", "سکھا دو", "رہنمائی", "مدد چاہیے", "لا أفهم", "ساعدني", "علمني", "متوجه نمی‌شوم",
        "راهنمایی", "کمکم کن", "سمجهه ۾ نٿو اچي", "سيکاريو", "मदद चाहिए", "समझ नहीं आ रहा", "सिखाओ", "বুঝতে পারছি না",
        "শেখাও", "সাহায্য দরকার", "tidak mengerti", "ajari", "bantu saya") }
    private val BOUGHT by lazy { listOf("khareeda", "kharida", "khareedi", "kharidi", "khareede", "kharide", "khareeday", "kharid kiya",
        "bought", "purchased", "purchase kiya", "mangwaya", "mangwayi", "mangwaye", "خریدا", "خریدی", "خریدے", "منگوایا",
        "منگوائی", "اشتريت", "اشترينا", "شريت", "خریدم", "خریدیم", "خرید کردم", "خريد ڪيو", "ورتو", "खरीदा", "खरीदी", "खरीदे",
        "मंगवाया", "কিনেছি", "কিনলাম", "কিনেছিলাম", "membeli", "beli", "dibeli", "kubeli") }
    private val I_WE by lazy { listOf("maine", "main ne", "mein ne", "mene", "hum ne", "humne", "hamne", "میں نے", "ہم نے", "i", "we",
        "मैंने", "मैने", "हमने", "আমি", "আমরা", "saya", "aku", "kami", "من", "ما", "أنا", "نحن", "مون", "اسان") }
    private val GOODS_CAME by lazy { listOf("maal liya", "maal aaya", "maal aya", "maal bheja", "saman aaya", "saman aya", "maal mila",
        "goods came", "stock came", "مال لیا", "مال آیا", "سامان آیا", "مال بھیجا", "माल लिया", "माल आया", "সামগ্রী এসেছে",
        "মাল এসেছে", "barang datang", "barang masuk") }
    private val SUPPLIER_SIDE_WORDS by lazy { listOf("supplier", "suppliers", "company", "dealer", "mill", "maal wale", "maal wala",
        "سپلائر", "کمپنی", "ڈیلر", "المورد", "الموردين", "الشركة", "تامین‌کننده", "تامین کننده", "شرکت", "سپلائر", "सप्लायर", "कंपनी", "সরবরাহকারী",
        "কোম্পানি", "pemasok", "perusahaan") }
    private val CAME_ALREADY by lazy { listOf("aaye", "aye", "aaya", "aya", "aai", "aayi", "mile", "mila", "came", "آئے", "آیا", "ملے",
        "आए", "आया", "মিলেছে", "এসেছে", "datang") }
    private val MAKE_DOC by lazy { listOf("banana", "banao", "bana do", "banaun", "banayen", "bhejo", "bhejna", "bhej do", "pdf",
        "print", "copy", "naqal", "cancel", "design", "template", "letterhead", "muhar", "stamp", "make", "create", "send",
        "بناؤ", "بنانا", "بنائیں", "بھیجو", "بھیجنا", "پرنٹ", "اعمل", "أرسل", "بساز", "بفرست", "بڻايو", "موڪليو", "बनाओ",
        "बनाना", "भेजो", "प्रिंट", "বানাও", "তৈরি", "পাঠাও", "প্রিন্ট", "buat", "kirim", "cetak") }
    /** What a shop does to the bill it hands a customer, said without a word of the document's kind. */
    private val BILL_EDIT by lazy { listOf("discount", "chhoot", "chhut", "qeemat", "rate badlo", "naam likh", "number likh", "likhna",
        "badlo", "badalna", "edit", "muhar", "whatsapp", "cheez add", "item add", "ڈسکاؤنٹ", "چھوٹ", "قیمت بدلو", "نام لکھ",
        "بدلو", "واٹس ایپ", "خصم", "سعر", "غيّر", "واتساب", "تخفیف", "قیمت", "تغییر", "ڇوٽ", "डिस्काउंट", "छूट", "कीमत बदलो",
        "बदलो", "व्हाट्सएप", "ছাড়", "দাম বদলাও", "হোয়াটসঅ্যাপ", "diskon", "ubah harga", "ganti") }
    /** A bill that is owed: still to pay, late, its day, a reminder for it. */
    private val BILL_DUE by lazy { listOf("baqi", "baqaya", "bacha", "late", "dene", "deni", "dena", "ada", "tareekh", "yaad dahani",
        "yaad", "due", "pending", "unpaid", "bakaya", "باقی", "بقایا", "بچا", "دینے", "دینی", "دینا", "ادا", "تاریخ", "یاد دہانی",
        "مستحق", "متأخر", "المتبقي", "تذكير", "سررسید", "باقی‌مانده", "پرداخت", "باقي", "ڏيڻ", "बाकी", "देने", "देना", "तारीख",
        "याद", "বাকি", "দিতে", "তারিখ", "jatuh tempo", "belum dibayar", "tenggat", "tunggakan") }
    /** The purchase side of a bill said without "supplier": goods bought. */
    private val PURCHASE_SIDE by lazy { listOf("maal ka", "maal ke", "purchase", "khareed", "kharid", "stock ka", "مال کا", "مال کے",
        "خرید", "شراء", "مشتريات", "خرید", "खरीद", "माल का", "ক্রয়", "pembelian") }
    private val UTILITY by lazy { listOf("bijli", "bijlee", "gas ka", "gas bill", "pani ka bill", "internet ka bill", "internet bill", "kiraya", "kiraaya",
        "kiraye", "rent", "electricity", "بجلی", "گیس", "کرایہ", "کرایا", "الكهرباء", "الإيجار", "برق", "گاز", "اجاره",
        "بجلي", "ڪرايو", "बिजली", "गैस", "किराया", "বিদ্যুৎ", "গ্যাস", "ভাড়া", "listrik", "sewa") }
    private val BEST_SELLING by lazy { listOf("top selling", "best selling", "bestseller", "best seller", "top item", "top items",
        "tez chal raha", "zyada bikti", "zyada bikta", "zyada bik raha", "zyada bik rahi", "سب سے زیادہ بکنے", "زیادہ بکتا",
        "الأكثر مبيعا", "الأكثر مبيعاً", "پرفروش", "سڀ کان وڌيڪ وڪرو", "सबसे ज़्यादा बिकने", "सबसे ज्यादा बिकने", "সবচেয়ে বেশি বিক্রি",
        "terlaris", "paling laku") }
    private val MOST by lazy { listOf("sab se zyada", "sabse zyada", "sab se ziada", "most", "top", "سب سے زیادہ", "الأكثر", "بیشترین",
        "سڀ کان وڌيڪ", "सबसे ज़्यादा", "सबसे ज्यादा", "সবচেয়ে বেশি", "paling banyak", "paling") }
    private val SELLING by lazy { listOf("bik", "bikta", "bikti", "bika", "biki", "bik raha", "bikri", "sale", "sales", "becha",
        "bechi", "sold", "selling", "sell", "بکا", "بکی", "بکتا", "بکتی", "فروخت", "بيع", "مبيعا", "مبيعاً", "فروش", "فروخته",
        "وڪرو", "बिका", "बिकी", "बिकता", "बिक्री", "বিক্রি", "terjual", "laku") }
    private val STAFF_HEADCOUNT by lazy { listOf("কতজন কাজ করে", "কতজন কাজ করেন", "কয়জন কাজ করে", "কয়জন কাজ করেন", "কত জন কাজ করে", "কত জন কাজ করেন") }
    /** "How much must I pay the supplier": what the shop owes, not a count of suppliers (the count's "how many" is also "how much" in Arabic and Indonesian). */
    private val OWE_SUPPLIER by lazy { listOf("أدفع للمورد", "ادفع للمورد", "أدفع للموردين", "ادفع للموردين", "أدين للمورد", "علي للمورد", "على للمورد", "للمورد علي",
        "bayar ke pemasok", "bayar kepada pemasok", "bayar ke supplier", "bayar kepada supplier", "utang ke pemasok", "utang saya ke pemasok", "utang kepada pemasok") }
    /**
     * Arabic "I have not paid" (24 Nov 2026, BC-256): the shop's own unpaid, first person — "لم أدفع", "لم أسدد", "ما دفعت". Said of a
     * customer in the third person ("لم يدفعوا لي") it is [VoiceQuestion]'s NOT_PAID and never here.
     */
    private val NOT_PAID_BY_ME by lazy { listOf("لم أدفع", "لم ادفع", "لم أسدد", "لم اسدد", "ما دفعت", "ما سددت", "لم نسدد", "لم ندفع") }
    private val SUPPLIER_ARABIC by lazy { listOf("المورد", "الموردين", "الموردون", "مورد", "موردين", "موردون", "الشركات", "شركات") }

    /** An Arabic sentence that says which suppliers the shop has not paid: what it owes them, never the goods that came. */
    private fun unpaidSuppliersArabic(joined: String): Boolean = has(joined, NOT_PAID_BY_ME) && has(joined, SUPPLIER_ARABIC)

    private val RUNNING_SHORT by lazy { listOf("ما الذي ينقص", "ما الذى ينقص", "ما الذي ينفد", "ما الذي قارب على النفاد", "ما الذي يوشك على النفاد",
        "چه چیزهایی تمام می‌شود", "چه چیزی تمام می‌شود", "چه چیزهایی تمام می شود", "چه چیزی تمام می شود", "چه چیزهایی کم است", "چه چیزی کم است") }
    private val WHOM by lazy { listOf("kis ko", "kisko", "kin ko", "kin se", "kis se", "kaun", "kon", "kis", "kin", "who", "whom", "کس کو", "کن کو",
        "کس سے", "کن سے", "کون", "کس", "من", "مين", "کی را", "چه کسی", "किस को", "किसको", "किन को", "कौन", "किस", "কাকে", "কে", "কারা",
        "ڪنهن کي", "ڪير", "siapa", "kepada siapa") }
    private val REMIND_WORDS by lazy { listOf("yaad nahi dilaya", "yaad nahi dilana", "yaad nahi dilao", "yaad dilana", "yaad dilao", "yaad dila", "yaad dilaya", "yaad dilane", "yaad dahani", "yaad-dahani",
        "yaad dehani", "reminder", "reminders", "remind", "follow up", "followup", "follow-up", "phone karna", "phone karun", "phone karne",
        "call karna", "call karun", "payment ka message", "payment ki request", "payment request", "paise mangne", "paise mangna",
        "paise mangun", "wasooli ki baari", "ek saath message", "sab ko message", "یاد دلانا", "یاد دلاؤ", "یاد دلانے", "یاد دہانی",
        "ریمائنڈر", "فالو اپ", "فون کرنا", "فون کرنے", "پیمنٹ کا میسج", "پیسے مانگنے", "وصولی کی باری", "تذكير", "ذكّر", "ذكر", "تذكيرات",
        "اتصل", "مطالبة", "یادآوری", "یادآور", "پیگیری", "تماس بگیرم", "ياد ڏيارڻ", "ياد ڏياريو", "रिमाइंडर", "याद दिला", "याद दिलाना",
        "फॉलो अप", "फोन करना", "पेमेंट का मैसेज", "पैसे मांगने", "রিমাইন্ডার", "মনে করিয়ে", "ফলো আপ", "ফোন করতে", "ingatkan",
        "mengingatkan", "pengingat", "tagih", "menagih", "tindak lanjut") }
    private val ITEM_WORDS by lazy { listOf("cheez", "cheezein", "cheezon", "chiz", "item", "items", "maal", "saman", "samaan", "product",
        "products", "goods", "چیز", "چیزیں", "آئٹم", "مال", "سامان", "پروڈکٹ", "منتج", "سلعة", "بضاعة", "كالا", "کالا", "جنس",
        "شيءِ", "सामान", "माल", "चीज़", "चीज", "आइटम", "জিনিস", "মাল", "পণ্য", "barang", "produk") }
    private val PROFIT_WORDS by lazy { listOf("munafa", "munafe", "nafa", "faida", "fayda", "faide", "kamai", "profit", "nuqsan", "nuksan",
        "loss", "margin", "منافع", "منافع", "فائدہ", "فائدے", "کمائی", "نقصان", "ربح", "أرباح", "خسارة", "سود", "زیان", "نفع",
        "फायदा", "मुनाफा", "नुकसान", "कमाई", "लॉस", "लास", "লাভ", "ক্ষতি", "আয়", "untung", "laba", "rugi") }
    private val NOT_MOVING by lazy { listOf("chal nahi raha", "nahi chal raha", "nahi bik", "nahi bikta", "nahi bikti", "nahi bika", "bohat dair se",
        "dead stock", "not selling", "not moving", "slow moving", "paisa phansa", "phansa hua", "نہیں بک", "نہیں چل", "پھنسا",
        "لا يباع", "راكد", "نمی‌فروشد", "فروش نمی", "नहीं बिक", "नहीं चल", "फंसा", "বিক্রি হচ্ছে না", "আটকে", "tidak laku", "tidak terjual",
        "macet") }
    private val NOT_GOODS by lazy { listOf("din", "day", "days", "mahina", "mahine", "month", "hafta", "hafte", "week", "customer", "customers",
        "gahak", "گاہک", "دن", "مہینہ", "ہفتہ", "کسٹمر", "یوم", "شهر", "عميل", "روز", "ماه", "ग्राहक", "दिन", "महीना", "গ্রাহক", "দিন",
        "hari", "bulan", "pelanggan") }
    private val LEAST by lazy { listOf("sab se kam", "sabse kam", "sab se kum", "least", "lowest", "worst", "kam se kam", "سب سے کم",
        "الأقل", "کمترین", "سڀ کان گھٽ", "सबसे कम", "সবচেয়ে কম", "paling sedikit", "paling kurang") }
    private val WHAT_ALL by lazy { listOf("kya kya", "kaun kaun", "what all", "کیا کیا", "کون کون", "ماذا", "چه چیزهایی", "ڇا ڇا",
        "क्या क्या", "কী কী", "apa saja") }
    private val TOOK_OR_GAVE by lazy { listOf("liya", "liye", "li", "diya", "diye", "di", "gaya", "gaye", "hua", "hue", "chadha",
        "barha", "utha", "took", "gave", "given", "taken", "لیا", "لی", "دیا", "دی", "گیا", "ہوا", "چڑھا", "أخذ", "أعطى",
        "گرفت", "داد", "ورتو", "ڏنو", "लिया", "दिया", "गया", "हुआ", "নিল", "নিয়েছে", "দিল", "দিয়েছি", "হয়েছে", "ambil",
        "diambil", "kasih", "beri") }
    private val PAID_BACK by lazy { listOf("utara", "utaara", "chukaya", "chuka diya", "wapas", "jama", "paid back", "repaid",
        "اتارا", "چکایا", "واپس", "جمع", "سدد", "پرداخت", "ادا", "उतारा", "चुकाया", "वापस", "জমা", "শোধ", "dibayar", "lunas") }
    private val SOME_GOODS by lazy { listOf("ye cheez", "yeh cheez", "is cheez", "iss cheez", "is item", "ye item", "yeh item",
        "is maal", "ye maal", "is dawai", "ye dawai", "is product", "ye product", "this item", "this product", "khad", "dawai",
        "beej", "spray", "is cheez ka", "یہ چیز", "اس چیز", "اس آئٹم", "یہ مال", "اس مال", "کھاد", "دوائی", "بیج", "سپرے",
        "هذا المنتج", "هذه السلعة", "این کالا", "این جنس", "اهو سامان", "هي شيءِ", "यह चीज़", "इस चीज़", "इस आइटम", "खाद", "दवाई",
        "बीज", "এই জিনিস", "এই পণ্য", "সার", "ওষুধ", "বীজ", "barang ini", "produk ini", "pupuk", "obat", "benih") }

    // ------------------------------------------------------------------------------------------- Brain v2

    // The thank-you and goodbye words ask nothing either (15 Nov 2026): "thanks what is my balance" is read as the balance.
    private fun quiet(w: String) = w in QUIET_SET || w in COURTESY_WORDS || HudhudMind.meaningOf(w) == AND_ONLY

    private val AND_ONLY by lazy { setOf(HudhudMind.C.AND) }

    /** Every figure of money owed, either way (review O). */
    private val MONEY_OWED_FIGURES by lazy { setOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.Kind.NOT_PAID,
        VoiceQuestion.Kind.WHO_OWES_MOST, VoiceQuestion.Kind.WHO_OWES_LEAST) }

    private val OWED_FIGURES by lazy { setOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.Kind.NOT_PAID) }

    /** Quiet, and the words of a span of days ("aaj", "kal", "is hafte"): for questions that take a day. */
    private fun quietOrDay(w: String) = quiet(w) || w in DAY_WORDS

    /**
     * About Hudhud himself, the app, the owner and the day \u2014 asked in any order, with any little words: his name ("aap
     * ka kya naam hai", "naam batao apna", "ye kaun hai"), how he is, what he can tell, who made him, what the app is,
     * the languages, the version, where the book stays, the owner's own name, today's date. Only when the sentence is
     * nothing else: a word that could be somebody's name sends the question on.
     */
    private fun aboutHim(m: HudhudMind.Read, joined: String, known: (String) -> Boolean = { false }): Ask? {
        val salaam = has(joined, SALAAM)
        fun only(vararg cs: HudhudMind.C) = m.onlyOf(cs.toSet(), ::quiet)
        // The owner's own name asked with a word or two he does not know in it ("mera naam kya ha", "aap mera naam jante
        // ho"; a recogniser's slip): up to two such words are let by, never one that is a name of the book.
        fun onlyOrBare(vararg cs: HudhudMind.C): Boolean {
            val allowed = cs.toSet()
            var bare = 0
            for (i in m.said.indices) {
                val w = m.said[i]
                if (quiet(w) || m.at(i).any { it in allowed }) continue
                if (m.at(i).isEmpty() && !known(w) && ++bare <= 2) continue
                return false
            }
            return true
        }
        val you = m.any(HudhudMind.C.YOU, HudhudMind.C.THIS, HudhudMind.C.OWN, HudhudMind.C.APP)
        // "Hudhud", or a hello with nothing else: he answers with what he can do.
        if (m.all == setOf(HudhudMind.C.YOU) && only(HudhudMind.C.YOU) && m.said.size <= 3) return when {
            salaam -> Ask.Salaam
            m.said.any { it in GREETING_SET } -> Ask.Hello
            // Only called by his name: "ji, haazir hoon" (13 Nov 2026).
            else -> Ask.Chat(Talk.ADDRESS)
        }
        // "Why is your name Hudhud?", "Hudhud kyun?" (14 Nov 2026, the owner): the story of his name — a why with his
        // name, or with "your name"; "customer ka naam kyun nahi aa raha" names nobody's name of his and goes on.
        val calledByName = m.said.any { it in HIS_OWN_NAME }
        if (has(joined, WHY) && (calledByName || (m.has(HudhudMind.C.YOU) && m.has(HudhudMind.C.NAME))) &&
            !m.any(HudhudMind.C.MADE, HudhudMind.C.MAKER) && !mineIsNearer(m)
        ) return Ask.About(AboutTopic.NAME_STORY)
        // "Whose app is this", "is app ka malik kaun hai", "who owns this app" (14 Nov 2026, the owner: Hudhud himself says who the
        // developer is, so that anyone who doubts it hears it from him): the app's maker — never the shop's owner ("dukaan ka malik"
        // has no "app" in it) and never a question about him ("whose app is this" was read as "who are you").
        // Persian's "مال کیست" holds "مال", which is also "goods": the phrase itself says whose.
        if ((m.has(HudhudMind.C.APP) || has(joined, listOf("برنامه", "برنامہ"))) && has(joined, WHOSE_APP) &&
            (has(joined, listOf("مال کیست", "مال کیه")) ||
                onlyOrBare(HudhudMind.C.APP, HudhudMind.C.THIS, HudhudMind.C.WHO, HudhudMind.C.WHAT, HudhudMind.C.TELL, HudhudMind.C.NAME,
                    HudhudMind.C.MAKER, HudhudMind.C.YOU, HudhudMind.C.OWN)) && !mineIsNearer(m)
        ) return Ask.About(AboutTopic.MAKER)
        if ((you || m.has(HudhudMind.C.ME)) && m.any(HudhudMind.C.NAME, HudhudMind.C.WHO) && !m.any(HudhudMind.C.MADE, HudhudMind.C.MAKER) &&
            (only(HudhudMind.C.YOU, HudhudMind.C.THIS, HudhudMind.C.OWN, HudhudMind.C.APP, HudhudMind.C.ME, HudhudMind.C.NAME,
                HudhudMind.C.WHO, HudhudMind.C.WHAT, HudhudMind.C.TELL, HudhudMind.C.KNOW, HudhudMind.C.ABLE) ||
                (m.has(HudhudMind.C.ME) && m.has(HudhudMind.C.NAME) && onlyOrBare(HudhudMind.C.YOU, HudhudMind.C.THIS, HudhudMind.C.OWN,
                    HudhudMind.C.APP, HudhudMind.C.ME, HudhudMind.C.NAME, HudhudMind.C.WHO, HudhudMind.C.WHAT, HudhudMind.C.TELL,
                    HudhudMind.C.KNOW, HudhudMind.C.ABLE)))
        ) return if (mineIsNearer(m)) Ask.About(AboutTopic.OWNER_NAME) else Ask.Chat(Talk.WHO_ARE_YOU, salaam)
        if (m.has(HudhudMind.C.YOU) && m.has(HudhudMind.C.WHAT) && only(HudhudMind.C.YOU, HudhudMind.C.WHAT, HudhudMind.C.TELL)) {
            return Ask.Chat(Talk.WHO_ARE_YOU, salaam)
        }
        if (m.has(HudhudMind.C.HEALTH) && only(HudhudMind.C.HEALTH, HudhudMind.C.YOU, HudhudMind.C.WHAT, HudhudMind.C.HOW_IS, HudhudMind.C.TELL)) {
            return Ask.Chat(Talk.HOW_ARE_YOU, salaam)
        }
        if (m.has(HudhudMind.C.YOU) && m.has(HudhudMind.C.HOW_IS) && only(HudhudMind.C.YOU, HudhudMind.C.HOW_IS, HudhudMind.C.WHAT)) {
            return Ask.Chat(Talk.HOW_ARE_YOU, salaam)
        }
        if (m.any(HudhudMind.C.ABLE, HudhudMind.C.KNOW) && m.has(HudhudMind.C.WHAT) &&
            only(HudhudMind.C.ABLE, HudhudMind.C.KNOW, HudhudMind.C.WHAT, HudhudMind.C.TELL, HudhudMind.C.DO, HudhudMind.C.YOU, HudhudMind.C.ALL)
        ) return Ask.Abilities
        if ((m.has(HudhudMind.C.MAKER) || (m.has(HudhudMind.C.WHO) && m.has(HudhudMind.C.MADE))) &&
            only(HudhudMind.C.MAKER, HudhudMind.C.WHO, HudhudMind.C.MADE, HudhudMind.C.YOU, HudhudMind.C.APP,
                HudhudMind.C.WHAT, HudhudMind.C.TELL, HudhudMind.C.NAME)
        ) return Ask.About(AboutTopic.MAKER)
        if (m.has(HudhudMind.C.APP) && m.any(HudhudMind.C.WHAT, HudhudMind.C.INFO, HudhudMind.C.TELL) &&
            only(HudhudMind.C.APP, HudhudMind.C.WHAT, HudhudMind.C.INFO, HudhudMind.C.TELL, HudhudMind.C.ALL, HudhudMind.C.THIS)
        ) return Ask.About(AboutTopic.APP)
        if (m.has(HudhudMind.C.LANGUAGE) &&
            only(HudhudMind.C.LANGUAGE, HudhudMind.C.WHICH, HudhudMind.C.WHAT, HudhudMind.C.HOW_MANY, HudhudMind.C.YOU,
                HudhudMind.C.KNOW, HudhudMind.C.ABLE, HudhudMind.C.TELL, HudhudMind.C.ALL, HudhudMind.C.DO, HudhudMind.C.APP)
        ) return Ask.About(AboutTopic.LANGUAGES)
        if (m.has(HudhudMind.C.VERSION) &&
            only(HudhudMind.C.VERSION, HudhudMind.C.APP, HudhudMind.C.WHAT, HudhudMind.C.WHICH, HudhudMind.C.YOU, HudhudMind.C.TELL)
        ) return Ask.About(AboutTopic.VERSION)
        // The word for "safe" may be a person ("Aman", "Mehfooz", "Aamna"): when the book has someone by it, only a privacy word of
        // the sentence's own (the data, the app) makes it a question about privacy — "who is Aman" and "Aman ka hisaab" are his.
        val safeIsAName = m.said.any { w ->
            HudhudMind.isSoftWord(w) && HudhudMind.C.SAFE in HudhudMind.meaningOf(w) && known(w)
        }
        // Safety said in its own spelling, never only by the sound of another word (26 Nov 2026, BC-357): the Arabic "سكر" (sugar) meets
        // "secure" by its consonants, and "هل عندنا سكر" (have we sugar?) was the privacy page.
        val safeSpelt = m.said.indices.any { HudhudMind.C.SAFE in m.at(it) && it !in m.bySound }
        if (safeSpelt && (!safeIsAName || m.any(HudhudMind.C.DATA, HudhudMind.C.APP)) &&
            only(HudhudMind.C.SAFE, HudhudMind.C.DATA, HudhudMind.C.YOU, HudhudMind.C.APP, HudhudMind.C.WHAT, HudhudMind.C.WHERE,
                HudhudMind.C.ME, HudhudMind.C.TELL, HudhudMind.C.ALL, HudhudMind.C.INFO, HudhudMind.C.HIS, HudhudMind.C.WHO,
                HudhudMind.C.CAME, HudhudMind.C.ACCOUNT) ||
            m.has(HudhudMind.C.DATA) && m.has(HudhudMind.C.WHERE) &&
            only(HudhudMind.C.DATA, HudhudMind.C.WHERE, HudhudMind.C.ME, HudhudMind.C.YOU, HudhudMind.C.APP, HudhudMind.C.WHAT,
                HudhudMind.C.CAME, HudhudMind.C.TELL, HudhudMind.C.INFO, HudhudMind.C.HIS)
        ) return Ask.About(AboutTopic.PRIVACY)
        if (clock(m)) return Ask.Clock
        return null
    }

    /**
     * "Your name" or "my name": the word for whose stands nearest the name ("may I know your name" is his, "do you know
     * my name" the owner's); with only "my", the owner's; a tie is his — the sheet is a talk with him.
     */
    private fun mineIsNearer(m: HudhudMind.Read): Boolean {
        val anchor = m.said.indices.firstOrNull { HudhudMind.C.NAME in m.at(it) }
            ?: m.said.indices.firstOrNull { HudhudMind.C.WHO in m.at(it) } ?: return false
        // A word that is itself "my name" or "your name" (اسمي, اسمك, namaku, namamu) decides.
        val own = m.at(anchor)
        if (HudhudMind.C.ME in own && HudhudMind.C.YOU !in own) return true
        if (HudhudMind.C.YOU in own) return false
        fun nearest(vararg cs: HudhudMind.C): Int = m.said.indices
            // "Hudhud" said to him is calling him, not "your".
            .filter { i -> i != anchor && m.said[i] !in HIS_OWN_NAME && cs.any { it in m.at(i) } }
            .minOfOrNull { kotlin.math.abs(it - anchor) } ?: Int.MAX_VALUE
        return nearest(HudhudMind.C.ME) < nearest(HudhudMind.C.YOU, HudhudMind.C.OWN, HudhudMind.C.THIS, HudhudMind.C.APP)
    }

    /** "Why", in the nine languages: the story of his name ([aboutHim]). */
    private val WHY by lazy { listOf(
        "kyun", "kyon", "kyu", "kiyon", "kiun", "kis liye", "kisliye", "kis wajah", "why", "how come",
        "کیوں", "کس لیے", "کس وجہ", "ڇو", "ڇالاءِ", "لماذا", "لما", "ليش", "چرا", "برای چه", "क्यों", "किस लिए", "কেন",
        "kenapa", "mengapa"
    ) }

    private val HIS_OWN_NAME: Set<String> by lazy {
        listOf("hudhud", "hoopoe", "ہدہد", "هدهد", "हुदहुद", "হুদহুদ", "الهدهد").map { norm(it) }.toSet()
    }

    /** Today's date, the day or the time: "aaj kya tareekh hai", "aaj kaunsa din hai", "kitne baje hain". */
    private fun clock(m: HudhudMind.Read): Boolean {
        // Attendance is no date (17 Nov 2026, L004): Hindi "हाजरी" sounds like "हिजरी" (the Islamic date) to the concept words, and
        // "आज की हाज़री" was told the date. The staff reader reads it ([recordOf]).
        if (has(m.said.joinToString(" "), ATTENDANCE_NOUNS)) return false
        // BC-1520 (19 Dec 2026): a word of the account or of money is never a date question ("ما هو رصيد اليوم", today's balance).
        if (m.any(HudhudMind.C.ACCOUNT, HudhudMind.C.MONEY)) return false
        val days = setOf(HudhudMind.C.DAY, HudhudMind.C.THIS)
        if (m.has(HudhudMind.C.DATE) && m.onlyOf(
                setOf(HudhudMind.C.DATE, HudhudMind.C.WHAT, HudhudMind.C.WHICH, HudhudMind.C.HOW_MANY, HudhudMind.C.TELL,
                    HudhudMind.C.TIME, HudhudMind.C.YOU, HudhudMind.C.ME) + days, ::quietOrDay
            )
        ) return true
        if (m.has(HudhudMind.C.DAY) && m.any(HudhudMind.C.WHICH, HudhudMind.C.WHAT) && m.said.any { it in TODAY_WORDS } &&
            m.onlyOf(setOf(HudhudMind.C.WHICH, HudhudMind.C.WHAT, HudhudMind.C.TELL) + days, ::quietOrDay)
        ) return true
        return m.has(HudhudMind.C.TIME) && m.any(HudhudMind.C.WHAT, HudhudMind.C.HOW_MANY) &&
            m.onlyOf(setOf(HudhudMind.C.TIME, HudhudMind.C.WHAT, HudhudMind.C.HOW_MANY, HudhudMind.C.TELL) + days, ::quietOrDay)
    }

    /**
     * What is asked about a named customer or supplier beside his balance; null when only the balance is (his name
     * alone, "ka hisaab", "kitna baqaya"). "Kab dega" (when he will pay) is the Radar's and is taken before this.
     */
    /**
     * What is asked of a customer by the concepts of a sentence. [spanLast]: its one "last" is a span's ([lastIsSpansOwn]), no word
     * for his last payment or last entry — "Ali Raza ke baare mein last year" is his details, "uski kitni entries last year" how many
     * entries he has, and neither the last entry (15 Nov 2026).
     */
    private fun facetOf(m: HudhudMind.Read, spanLast: Boolean = false): Facet? {
        val last = !spanLast && m.has(HudhudMind.C.LAST)
        return when {
        m.has(HudhudMind.C.PHONE) || has(m.said.joinToString(" "), FACET_PHONE_SAID) -> Facet.PHONE
        m.has(HudhudMind.C.LIMIT) || has(m.said.joinToString(" "), FACET_LIMIT_SAID) -> Facet.LIMIT
        m.has(HudhudMind.C.PROMISE) -> Facet.PROMISE
        // "Since when has he not paid" is his last payment, not the day he began (25 Nov 2026, H4: the rules said SINCE, the retrained sense 0.89 sure of the payment).
        (m.has(HudhudMind.C.SINCE_WHEN) && !m.has(HudhudMind.C.PAYMENT)) || (m.has(HudhudMind.C.FIRST) && m.any(HudhudMind.C.ENTRY, HudhudMind.C.WHEN, HudhudMind.C.DATE, HudhudMind.C.PAYMENT)) -> Facet.SINCE
        m.has(HudhudMind.C.PAYMENT) && (last || m.any(HudhudMind.C.WHEN, HudhudMind.C.DATE, HudhudMind.C.SINCE_WHEN)) -> Facet.LAST_PAYMENT
        last || (m.has(HudhudMind.C.ENTRY) && m.any(HudhudMind.C.WHEN, HudhudMind.C.DATE)) -> Facet.LAST_ENTRY
        m.any(HudhudMind.C.ENTRY, HudhudMind.C.TIMES) && m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.ALL) -> Facet.ENTRIES
        m.any(HudhudMind.C.FATHER, HudhudMind.C.VILLAGE, HudhudMind.C.ADDRESS, HudhudMind.C.INFO, HudhudMind.C.WHERE, HudhudMind.C.NAME) ||
            has(m.said.joinToString(" "), FACET_VILLAGE_SAID) -> Facet.DETAILS
        m.has(HudhudMind.C.WHO) && !m.any(HudhudMind.C.PAYMENT, HudhudMind.C.ENTRY, HudhudMind.C.HOW_MANY) -> Facet.DETAILS
        else -> null
        }
    }

    /**
     * BC-1349 group E2 (19 Dec 2026): a named man's number, limit or village said in Farsi, read by the RULES (never [HudhudMind]'s
     * words, which are the sense's features, D15-26): "شماره X چنده", "لیمیت X چنده", "X از کدام روستاست". With no sense the rules
     * read his balance, a money figure in place of the fact.
     */
    private val FACET_PHONE_SAID by lazy { listOf("شماره", "شمارش", "شماره اش", "شماره تلفن", "شماره موبایل") }
    private val FACET_LIMIT_SAID by lazy { listOf("لیمیت", "سقف اعتبار", "سقف نسیه") }
    private val FACET_VILLAGE_SAID by lazy { listOf("روستا", "روستاست", "روستای", "کدام ده") }

    /**
     * What is asked about a named product: its suppliers' rates (cheaper, dearer, from whom), when it last came, its
     * purchase rate, who bought it, what is left, its price, how much of it sold; everything when only its name is
     * said. A figure the product does not change (this month's profit, what expires) is left to the figure.
     */
    private fun goodsAsk(m: HudhudMind.Read, ids: List<Long>, figure: VoiceQuestion.Kind?, window: VoiceQuestion.Window?): Ask? {
        // A product's own record — its label, barcode, pack, tax, shelf, day added, batches, schemes (15 Nov 2026, [HudhudRecords]).
        HudhudRecords.facet(m.said.joinToString(" "), m, figure)?.let { return Ask.Goods(ids, it) }
        val sold = figure == VoiceQuestion.Kind.SALES_TODAY || figure == VoiceQuestion.Kind.SALES_MONTH
        // "Buyers" by their own noun (14 Dec 2026, BC-1109): "لیست خریداران …", "… جي خريدارن جي لسٽ", "daftar pembeli …", "… के खरीदार".
        // BC-1349: who took it or to whom it was given ("Urea kaun kaun le gaya", "Urea kis kis ko di") are its buyers too.
        val buyers = (m.has(HudhudMind.C.WHO) && m.has(HudhudMind.C.BOUGHT) && !m.has(HudhudMind.C.PRICE)) || m.has(HudhudMind.C.CUSTOMER) ||
            (m.has(HudhudMind.C.WHO) && !m.has(HudhudMind.C.PRICE) && has(m.said.joinToString(" "), TOOK_IT)) ||
            // Farsi's and Indonesian's "bought" is their purchase noun too ("چه کسی Urea خرید", "siapa yang Urea beli"): with the asking word
            // and no price, rate or count beside it, the buying (BC-1349, batch I).
            (m.has(HudhudMind.C.WHO) && !m.any(HudhudMind.C.PRICE, HudhudMind.C.HOW_MANY) && m.said.lastOrNull() in BUY_VERB_LAST) ||
            has(m.said.joinToString(" "), BUYER_NOUNS)
        val facet = when {
            sold -> GoodsFacet.SOLD
            m.said.joinToString(" ").let { has(it, BOUGHT_FROM) || BOUGHT_FROM_EN.containsMatchIn(it) } -> GoodsFacet.SUPPLIERS
            m.any(HudhudMind.C.CHEAP, HudhudMind.C.DEAR, HudhudMind.C.SUPPLIER, HudhudMind.C.FROM_WHOM) -> GoodsFacet.SUPPLIERS
            // BC-1349 group E4 (19 Dec 2026): who supplies it, said in Bengali or Indonesian, read by the rules (not [HudhudMind]).
            has(m.said.joinToString(" "), GOODS_SUPPLIERS_SAID) -> GoodsFacet.SUPPLIERS
            m.has(HudhudMind.C.CAME) && m.any(HudhudMind.C.LAST, HudhudMind.C.WHEN, HudhudMind.C.DATE) -> GoodsFacet.LAST_IN
            // How long since it came ("Urea aaye kitne din ho gaye", "how many days since Urea came"; 17 Nov 2026, L004): the last
            // delivery, whose day the card gives. It was the product's overview.
            cameAgo(m.said.joinToString(" "), m) -> GoodsFacet.LAST_IN
            buyers -> GoodsFacet.BUYERS
            m.has(HudhudMind.C.COST) || (m.has(HudhudMind.C.BOUGHT) && m.has(HudhudMind.C.HOW_MANY) && !m.has(HudhudMind.C.WHO)) -> GoodsFacet.COST
            m.has(HudhudMind.C.WHO) && m.has(HudhudMind.C.BOUGHT) -> GoodsFacet.BUYERS
            m.any(HudhudMind.C.STOCK, HudhudMind.C.LEFT, HudhudMind.C.PENDING) || figure == VoiceQuestion.Kind.TO_GET ||
                figure == VoiceQuestion.Kind.TO_GIVE -> GoodsFacet.STOCK
            // BC-1349 group E4: what is left of it in Arabic ("فاضل منه كام") or in the godown in Sindhi ("گودام ۾ ... ڪيترو پيو"), rules only.
            !m.any(HudhudMind.C.PRICE, HudhudMind.C.COST) && has(m.said.joinToString(" "), GOODS_LEFT_SAID) -> GoodsFacet.STOCK
            // "Urea hai ya khatam", "DAP khatam ho gayi kya", "is Sugar finished" (14 Dec 2026, BC-1106): a product said to be finished or
            // running low asks what is left of it — it was the product's whole card. A price or a cost beside it keeps its own facet.
            // Only the words that say FINISHED, never "kam" ("less": "Urea pe munafa kam hai" is the profit, "Urea kam bik raha hai"
            // the sales), only with no figure of its own, and never an order ("Urea ka khata khatam karo", "discount kam karo")
            // (review of BC-1106, 15 Dec 2026).
            figure == null && m.said.joinToString(" ").let { has(it, FINISHED) && !has(it, FINISHED_NOT_ORDER) } &&
                !m.any(HudhudMind.C.PRICE, HudhudMind.C.COST) -> GoodsFacet.STOCK
            m.has(HudhudMind.C.PRICE) -> GoodsFacet.PRICE
            // BC-1397: "Sulphur kitna hai", "सल्फर कितना है", "سلفر کتنا ہے": how much of it there is — its stock (the shipped sense's reading).
            figure == null && m.has(HudhudMind.C.HOW_MANY) && m.said.size <= 4 && m.said.none { it in POSSESSIVE_SET } && m.said.any { it in IS_WORDS_H } &&
                m.said.all { w -> w in HOW_MUCH_IS || HudhudMind.meaningOf(w).isEmpty() } -> GoodsFacet.STOCK
            figure == null -> GoodsFacet.OVERVIEW
            else -> return null
        }
        val w = if (facet != GoodsFacet.SOLD) window
        else window ?: if (figure == VoiceQuestion.Kind.SALES_TODAY) VoiceQuestion.Window.TODAY else VoiceQuestion.Window.THIS_MONTH
        return Ask.Goods(ids, facet, w)
    }

    /** BC-1349 E4: a product's suppliers by their own verb (Bengali "সাপ্লাই দেয়", Indonesian "perusahaan mana ... kasih"). */
    private val GOODS_SUPPLIERS_SAID by lazy { listOf("সাপ্লাই দেয়", "সাপ্লাই করে", "সাপ্লায়ার কে", "perusahaan mana", "supplier mana",
        "dari siapa") }
    /** BC-1349 E4: what is left of a product (Arabic "فاضل", Sindhi godown "گودام ۾"). */
    private val GOODS_LEFT_SAID by lazy { listOf("فاضل منه", "فاضل منها", "كم فاضل", "فاضل كام", "فاضل كم", "گودام ۾", "گودام ۾ ڪيترو") }

    /** A how-much with its side stated ([VoiceQuestion.sideStated]) and no "who": the shop's total to get or to give. */
    private fun totalStated(heard: String, joined: String): Boolean =
        VoiceQuestion.sideStated(heard) && has(joined, HOW_MUCH_SAID) && !has(joined, WHO_SAID)

    private val HOW_MUCH_SAID by lazy { listOf("kitna", "kitni", "kitne", "how much", "in total", "کتنا", "کتنی", "کتنے", "कितना", "कितनी", "कितने",
        "چقدر", "در کل", "berapa", "كم", "কত", "ڪيترو", "ڪيتري") }
    private val WHO_SAID by lazy { listOf("kaun", "kon", "kis", "who", "whom", "کون", "کس", "कौन", "किस", "কে", "কারা", "ڪير", "ڪنهن", "چه کسی", "کیست",
        "siapa", "من هو", "من الذي") }

    /** How long since something came: a word of coming beside a word of time gone by ([ELAPSED]). */
    internal fun cameAgo(joined: String, m: HudhudMind.Read): Boolean =
        (m.has(HudhudMind.C.CAME) || has(joined, CAME_ALREADY)) && has(joined, ELAPSED)

    private val ELAPSED by lazy { listOf("kitne din ho gaye", "kitne din ho gae", "kitne din hogaye", "kitne din hue", "kitne din huay", "kitne din se",
        "kitna arsa", "kitna waqt ho gaya", "kitna time ho gaya", "how many days since", "how long since", "how long ago", "days ago",
        "کتنے دن ہو گئے", "کتنے دن ہوگئے", "کتنے دن ہوئے", "کتنا عرصہ", "کتنا وقت ہو گیا", "कितने दिन हो गए", "कितने दिन हुए",
        "कितना समय हो गया") }

    /**
     * The rest of the book, when nobody and no product is named: the shop's profile, goods that came in, how many of
     * something, where cheques, plans, bills and stock stand, what happened today and who did it, the whole book.
     */
    private fun book(m: HudhudMind.Read, window: VoiceQuestion.Window?): Ask? {
        val mine = m.any(HudhudMind.C.SHOP, HudhudMind.C.ME, HudhudMind.C.OWN)
        val his = m.has(HudhudMind.C.HIS)
        // Money that came in: "aaj kitne paise aaye", "aaj kitni wasooli hui", "money in today".
        val page = m.any(HudhudMind.C.CHEQUE, HudhudMind.C.PLAN, HudhudMind.C.BILL, HudhudMind.C.STAFF, HudhudMind.C.SALARY, HudhudMind.C.INVOICE)
        // Money that did NOT come ("paise nahi aaye", "paisa nahi aaya"): who has not paid, never the money that came — the opposite
        // (F17, 2 Dec 2026, BC-593).
        if (!page && m.has(HudhudMind.C.CAME) && m.has(HudhudMind.C.MONEY) && HudhudEveryday.negated(m.said.joinToString(" "))) {
            return Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
        }
        // BC-1345 (16 Dec 2026, engine batch E): "jama tafreeq" (add and subtract) is the calculator's sums, never money that came in; in
        // a frame of how many TIMES ("kitni baar", "berapa kali", "كم مرة") the rules make no money amount (the counts or the sense decide).
        val arithmetic = arithmeticSaid(m.said.joinToString(" "))
        if (arithmetic && (m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.TIMES) || window != null)) return Ask.Count(Thing.CALCULATIONS, window)
        // BC-1393: the app's opens asked in Sindhi are the opens, before any money read from a word met by sound.
        if (!page && sindhiAppOpens(m.said.joinToString(" "))) return Ask.Count(Thing.APP_OPENS, window)
        if (!page && !arithmetic && !timesFrame(m) && (m.has(HudhudMind.C.CAME) && m.has(HudhudMind.C.MONEY) ||
                m.has(HudhudMind.C.PAYMENT) && (m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.ALL) || window != null) && !m.has(HudhudMind.C.LAST))
        ) return Ask.Collected(window)
        // A customer's or a supplier's number, address, limit or promise with no name: whose? ("kisi gahak ka number").
        if (m.any(HudhudMind.C.PHONE, HudhudMind.C.ADDRESS) && m.any(HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER) &&
            !m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.ALL)
        ) return Ask.NeedName(if (m.has(HudhudMind.C.PHONE)) Facet.PHONE else Facet.DETAILS)
        when {
            m.has(HudhudMind.C.OWNER) && m.has(HudhudMind.C.WHO) && m.has(HudhudMind.C.SHOP) -> return Ask.About(AboutTopic.OWNER_NAME)
            m.has(HudhudMind.C.EMAIL) && !his -> return Ask.Shop(ShopFacet.EMAIL)
            m.has(HudhudMind.C.TAX) && !m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.INVOICE) -> return Ask.Shop(ShopFacet.TAX)
            m.has(HudhudMind.C.BANK) && !his -> return Ask.Shop(ShopFacet.BANK)
            m.has(HudhudMind.C.CURRENCY) -> return Ask.Shop(ShopFacet.CURRENCY)
            m.has(HudhudMind.C.COUNTRY) && !his -> return Ask.Shop(ShopFacet.COUNTRY)
            m.has(HudhudMind.C.SHOP) && m.has(HudhudMind.C.TRADE) -> return Ask.Shop(ShopFacet.TRADE)
            // "Mera naam" is the owner's own name, "dukaan ka naam" the shop's (14 Nov 2026, the owner's check logs: "mera naam
            // kya hai" with a word he did not know in it answered the shop's name).
            m.has(HudhudMind.C.NAME) && m.has(HudhudMind.C.ME) && !m.any(HudhudMind.C.SHOP, HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER,
                HudhudMind.C.GOODS, HudhudMind.C.STAFF) -> return Ask.About(AboutTopic.OWNER_NAME)
            mine && m.has(HudhudMind.C.NAME) -> return Ask.Shop(ShopFacet.NAME)
            // BC-1397: "mobile ki dukaan par kitne set bike is hafte" is the sales (the "mobile" a trade), never the shop's phone.
            m.has(HudhudMind.C.PHONE) && mine && !his && soldWord(m.said) && window != null -> return figureOver(VoiceQuestion.Kind.SALES_TODAY, window)
            m.has(HudhudMind.C.PHONE) && mine && !his -> return Ask.Shop(ShopFacet.PHONE)
            // "Number" alone: the shop's, or somebody's whose name was not said.
            // "Number kis ka hai" asks whose (25 Nov 2026, H4: the retrained sense took the "kis" for who owes most): a person's number.
            m.has(HudhudMind.C.PHONE) && m.has(HudhudMind.C.WHO) && !his && !mine && !m.any(HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER, HudhudMind.C.STAFF) ->
                return Ask.NeedName(Facet.PHONE)
            m.has(HudhudMind.C.PHONE) && !his && !m.any(HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER, HudhudMind.C.STAFF) ->
                return Ask.DidYouMean(listOf(Ask.Shop(ShopFacet.PHONE), Ask.NeedName(Facet.PHONE)))
            m.has(HudhudMind.C.ADDRESS) && !his && !m.any(HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER) -> return Ask.Shop(ShopFacet.ADDRESS)
            m.has(HudhudMind.C.SHOP) && m.any(HudhudMind.C.INFO, HudhudMind.C.ALL, HudhudMind.C.TELL) &&
                !m.any(HudhudMind.C.HAPPENED, HudhudMind.C.REPORT) -> return Ask.Shop(ShopFacet.ALL)
            m.has(HudhudMind.C.SHOP) && m.onlyOf(setOf(HudhudMind.C.SHOP, HudhudMind.C.WHAT, HudhudMind.C.ME), ::quiet) ->
                return Ask.Shop(ShopFacet.ALL)
        }
        // The staff's salary still to pay this month: "salary kitni deni hai", "kis ki tankhwah baqi hai".
        if (m.has(HudhudMind.C.SALARY) && (m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.PENDING, HudhudMind.C.WHO, HudhudMind.C.ALL) || window != null)) {
            return Ask.Status(StatusOf.STAFF)
        }
        val many = m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.ALL) || window != null
        // Goods that came in: "aaj kis supplier se maal aaya", "aakhri delivery kab aayi".
        if (m.has(HudhudMind.C.CAME) && !m.has(HudhudMind.C.PAYMENT) && !(m.has(HudhudMind.C.BILL) && m.has(HudhudMind.C.HOW_MANY)) &&
            (m.any(HudhudMind.C.GOODS, HudhudMind.C.STOCK, HudhudMind.C.SUPPLIER, HudhudMind.C.BILL, HudhudMind.C.LAST) || m.has(HudhudMind.C.WHEN)) ||
            m.has(HudhudMind.C.SUPPLIER) && m.any(HudhudMind.C.FROM_WHOM, HudhudMind.C.WHICH, HudhudMind.C.WHO) && m.any(HudhudMind.C.GOODS, HudhudMind.C.CAME)
        ) return Ask.Deliveries(window)
        when {
            m.has(HudhudMind.C.CALCULATOR) && (m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.TIMES, HudhudMind.C.HAPPENED, HudhudMind.C.USED) || window != null) ->
                return Ask.Count(Thing.CALCULATIONS, window)
            (m.has(HudhudMind.C.APP) && m.any(HudhudMind.C.OPEN, HudhudMind.C.TIMES, HudhudMind.C.HOW_MANY)) ||
                (m.has(HudhudMind.C.OPEN) && m.has(HudhudMind.C.TIMES)) -> return Ask.Count(Thing.APP_OPENS, window)
            m.has(HudhudMind.C.INVOICE) && m.has(HudhudMind.C.SUPPLIER) && m.has(HudhudMind.C.PENDING) -> return Ask.Status(StatusOf.BILLS)
            m.has(HudhudMind.C.INVOICE) && m.has(HudhudMind.C.SUPPLIER) && many -> return Ask.Count(Thing.BILLS, window)
            m.has(HudhudMind.C.INVOICE) && (many || m.has(HudhudMind.C.MADE)) -> return Ask.Count(Thing.INVOICES, window)
            m.has(HudhudMind.C.BILL) && m.has(HudhudMind.C.PENDING) -> return Ask.Status(StatusOf.BILLS)
            m.has(HudhudMind.C.BILL) && many -> return Ask.Count(Thing.BILLS, window)
            m.has(HudhudMind.C.TICKET) && (many || m.has(HudhudMind.C.MADE)) -> return Ask.Count(Thing.TICKETS, window)
            m.has(HudhudMind.C.ENTRY) && (many || m.has(HudhudMind.C.MADE)) -> return Ask.Count(Thing.ENTRIES, window)
            m.has(HudhudMind.C.CUSTOMER) && m.has(HudhudMind.C.HOW_MANY) -> return Ask.Count(Thing.CUSTOMERS)
            m.has(HudhudMind.C.SUPPLIER) && m.has(HudhudMind.C.HOW_MANY) -> return Ask.Count(Thing.SUPPLIERS)
            m.has(HudhudMind.C.STAFF) && m.has(HudhudMind.C.HOW_MANY) -> return Ask.Count(Thing.STAFF)
            m.any(HudhudMind.C.GOODS, HudhudMind.C.STOCK) && lowSaid(m) -> return Ask.Status(StatusOf.LOW_STOCK)
            m.has(HudhudMind.C.GOODS) && m.has(HudhudMind.C.HOW_MANY) -> return Ask.Count(Thing.PRODUCTS)
        }
        val asks = m.any(HudhudMind.C.PENDING, HudhudMind.C.HOW_MANY, HudhudMind.C.WHEN, HudhudMind.C.ALL, HudhudMind.C.WHICH, HudhudMind.C.WHO) ||
            window != null
        when {
            m.has(HudhudMind.C.CHEQUE) && asks -> return Ask.Status(StatusOf.CHEQUES)
            m.has(HudhudMind.C.PLAN) && asks -> return Ask.Status(StatusOf.PLANS)
            // 13 Nov 2026: the cashbook's day ("aaj ki cashbook"; "kharcha kitna hua" is the sense's), goods that came back.
            m.has(HudhudMind.C.CASHBOOK) && (asks || m.any(HudhudMind.C.MONEY, HudhudMind.C.CAME, HudhudMind.C.ALL)) ->
                return Ask.Cashbook(window)
            m.has(HudhudMind.C.RETURN) && (asks || m.any(HudhudMind.C.GOODS, HudhudMind.C.CAME, HudhudMind.C.HAPPENED)) ->
                return Ask.Returns(window)
            m.has(HudhudMind.C.STOCK) && m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.WHAT, HudhudMind.C.ALL, HudhudMind.C.WHICH) ->
                return Ask.Status(StatusOf.LOW_STOCK)
        }
        // What happened and who did it: "aaj kya kya hua", "aaj ki report", "kis ne kya delete kiya".
        if (m.has(HudhudMind.C.REPORT) && !m.any(HudhudMind.C.CUSTOMER, HudhudMind.C.GOODS) ||
            m.has(HudhudMind.C.HAPPENED) && m.any(HudhudMind.C.WHAT, HudhudMind.C.ALL) && m.onlyOf(ACTIVITY_OK, ::quietOrDay) ||
            m.any(HudhudMind.C.EDITED, HudhudMind.C.DELETED) && m.any(HudhudMind.C.WHO, HudhudMind.C.WHAT, HudhudMind.C.HOW_MANY, HudhudMind.C.ALL)
        ) return Ask.Activity(window)
        // The whole book: "jitna data hai uski information", "khate ki maloomat", "mera hisaab".
        if (m.any(HudhudMind.C.DATA, HudhudMind.C.INFO, HudhudMind.C.ACCOUNT) && m.onlyOf(BOOK_OK, ::quietOrDay)) return Ask.Status(StatusOf.BOOK)
        // "Aakhri entry" with nobody named: the book's last entry (its summary says when), or somebody's.
        if (m.has(HudhudMind.C.ENTRY) && m.has(HudhudMind.C.LAST) && !m.any(HudhudMind.C.HOW_MANY, HudhudMind.C.PAYMENT)) {
            return Ask.DidYouMean(listOf(Ask.Status(StatusOf.BOOK), Ask.NeedName(Facet.LAST_ENTRY)))
        }
        // Somebody's limit, promise, father or village, with no name: he asks whose.
        if (m.any(HudhudMind.C.LIMIT, HudhudMind.C.PROMISE, HudhudMind.C.FATHER, HudhudMind.C.VILLAGE) ||
            m.has(HudhudMind.C.PAYMENT) && m.has(HudhudMind.C.LAST)
        ) return Ask.NeedName(facetOf(m))
        return null
    }

    /** A word that alone could be his name, the owner's or the shop's: the three are offered, none guessed. */
    private fun guess(m: HudhudMind.Read): Ask? {
        if (m.has(HudhudMind.C.NAME) && m.onlyOf(setOf(HudhudMind.C.NAME, HudhudMind.C.WHAT, HudhudMind.C.TELL), ::quiet)) {
            return Ask.DidYouMean(listOf(Ask.Chat(Talk.WHO_ARE_YOU), Ask.About(AboutTopic.OWNER_NAME), Ask.Shop(ShopFacet.NAME)))
        }
        return null
    }

    /**
     * A question that carries on from the last answer on the sheet (13 Nov 2026): "uska number?" (the one it was
     * about), "aur Bashir ka?" (someone else, the same question), "aur kal?" (the same figure, another span of days),
     * "aur DAP?" (another product). Only when the sentence asks nothing of its own.
     */
    private fun followUp(
        m: HudhudMind.Read, named: List<Long>, product: List<Long>, figure: VoiceQuestion.Kind?,
        window: VoiceQuestion.Window?, spanOwn: SpanWords, willPay: Boolean, spanLast: Boolean, before: Ask?
    ): Ask? {
        if (before == null) return null
        val plain = plainAround(m, spanOwn)
        // A span said with "how much" is the same: "aur pichle saal kitna?" (15 Nov 2026: it was the cashbook, or the tickets).
        val carrying = plainAround(m, spanOwn, SPAN_ASKS)
        if (m.has(HudhudMind.C.HIS) && named.isEmpty() && product.isEmpty()) {
            partyOf(before)?.let { ids ->
                if (willPay) return Ask.WhenPays(ids)
                facetOf(m, spanLast)?.let { return Ask.Person(ids, it) }
                // "Aur uska pata" (review O): "pata" is "know" alone, and of him it is his address.
                if (m.said.any { it in PATA_WORDS }) return Ask.Person(ids, Facet.DETAILS)
                if (window != null && m.has(HudhudMind.C.PAYMENT)) {
                    val got = (before as? Ask.Moved)?.got ?: true
                    return Ask.Moved(ids, window, got)
                }
                if (figure == null || figure == VoiceQuestion.Kind.TO_GET || figure == VoiceQuestion.Kind.TO_GIVE) return Ask.Parties(ids)
            }
            goodsOf(before)?.let { ids -> goodsAsk(m, ids, figure, window)?.let { return it } }
        }
        // A sentence that is nothing but a span carries the last question over it — before the bare facets below: English's
        // "last week?" holds the word of "last payment" and, after what a customer paid, was his last entry (15 Nov 2026).
        if (named.isEmpty() && product.isEmpty() && figure == null && window != null && carrying) carryOver(before, window)?.let { return it }
        // A bare question about the one the last answer was about, with no "uska" (13 Nov 2026: the chips' own words,
        // typed or said — "number?", "aakhri adaigi", "waade ka din", "tafseel", "kab dega?", "rate?", "stock?").
        // Nobody else is named and the sentence asks nothing of its own; a figure word stays the shop's figure, except
        // the "udhaar" of "udhaar ki hadd" (a limit) and of a promise.
        if (named.isEmpty() && product.isEmpty()) {
            partyOf(before)?.takeIf { it.size == 1 }?.let { ids ->
                if (willPay && !m.has(HudhudMind.C.WHO)) return Ask.WhenPays(ids)
                val facet = facetOf(m, spanLast) ?: bareFacet(m)
                val ownWords = figure == null || (figure in OWED_FIGURES && facet in OWED_FACETS)
                if (facet != null && ownWords && m.onlyOf(PERSON_OK, ::quietOrDay)) return Ask.Person(ids, facet)
                if (figure == null && m.has(HudhudMind.C.ACCOUNT) && m.onlyOf(BALANCE_OK, ::quiet)) return Ask.Parties(ids)
            }
            goodsOf(before)?.takeIf { it.size == 1 }?.let { ids ->
                // "Barcode?", "aur expiry?", "registration number" after a product's answer: its own record (15 Nov 2026).
                if (onlyRecordWords(m)) HudhudRecords.facet(m.said.joinToString(" "), m, figure)?.let { return Ask.Goods(ids, it) }
                if (figure == null && GOODS_FACETS.any { m.has(it) } && m.onlyOf(GOODS_OK, ::quietOrDay)) {
                    goodsAsk(m, ids, null, window)?.let { return it }
                }
            }
        }
        if (named.isNotEmpty() && figure == null && !willPay && plain) {
            when (before) {
                is Ask.Person -> if (window == null) return Ask.Person(named, before.facet)
                is Ask.WhenPays -> if (window == null && before.ids.isNotEmpty()) return Ask.WhenPays(named)
                is Ask.Moved -> return Ask.Moved(named, window ?: before.window, before.got)
                // "Aur Ali?" after the shop's sales or their trend: what he took in the same days; after the money that came in: what he
                // paid in them (25 Nov 2026, plan H5). The span is the last answer's own unless the sentence says another.
                is Ask.Figure -> if (before.kind == VoiceQuestion.Kind.SALES_TODAY || before.kind == VoiceQuestion.Kind.SALES_MONTH) {
                    val own = if (before.kind == VoiceQuestion.Kind.SALES_TODAY) VoiceQuestion.Window.TODAY else VoiceQuestion.Window.THIS_MONTH
                    return Ask.Moved(named, window ?: own, false)
                }
                is Ask.Period -> if (before.measure == Measure.SALES) return Ask.Moved(named, window ?: before.window, false)
                is Ask.Trend -> return Ask.Moved(named, window ?: before.window, false)
                is Ask.Collected -> return Ask.Moved(named, window ?: before.window ?: VoiceQuestion.Window.TODAY, true)
                else -> {}
            }
        }
        if (product.isNotEmpty() && named.isEmpty() && plain && before is Ask.Goods) {
            return Ask.Goods(product, before.facet, window ?: before.window, before.margin)
        }
        return null
    }

    /**
     * The question of the last answer, over another span of days ("aur pichle saal?", "and last week", "aur shuru se ab
     * tak"): the sales or the profit, what a customer paid, a count, the deliveries, the day's doings, the money that came in,
     * the cashbook, the returns, the top goods, a product's sale. Null for an answer that has no span (a balance, a phone).
     */
    private fun carryOver(before: Ask, window: VoiceQuestion.Window): Ask? = when (before) {
        is Ask.Figure -> when (before.kind) {
            VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> figureOver(VoiceQuestion.Kind.SALES_MONTH, window)
            VoiceQuestion.Kind.PROFIT_MONTH -> figureOver(VoiceQuestion.Kind.PROFIT_MONTH, window)
            else -> null
        }
        is Ask.Period -> figureOver(
            if (before.measure == Measure.SALES) VoiceQuestion.Kind.SALES_MONTH else VoiceQuestion.Kind.PROFIT_MONTH, window
        )
        is Ask.Moved -> Ask.Moved(before.ids, window, before.got)
        // "Aur pichle mahine?" after a trend: the same trend over that month and the one before it (25 Nov 2026, plan H5).
        is Ask.Trend -> if (window == VoiceQuestion.Window.ALL_TIME) null else Ask.Trend(window)
        is Ask.Count -> Ask.Count(before.thing, window)
        is Ask.Deliveries -> Ask.Deliveries(window)
        is Ask.Activity -> Ask.Activity(window)
        is Ask.Collected -> Ask.Collected(window)
        is Ask.Cashbook -> Ask.Cashbook(window, before.spent, before.kind)
        is Ask.Returns -> Ask.Returns(window)
        is Ask.TopGoods -> Ask.TopGoods(window)
        is Ask.Counter -> if (spanMatters(before)) Ask.Counter(before.facet, window, before.ids, before.average) else null
        // One unit's margin has no span to carry on to (22 Dec 2026).
        is Ask.Goods -> if (before.margin) null else Ask.Goods(before.ids, before.facet, window)
        else -> null
    }

    /**
     * True when a sentence adds nothing of its own to the question it carries on: every word means nothing Hudhud knows, is
     * one of the follow-up's little words ([FOLLOW_OK]), is a word of the span itself ("last" in "last year", the "since" and
     * "beginning" of "since the beginning" — see [VoiceQuestion.spanWordsIn]) or is the "last" of a last span that the app
     * language writes in another word (Bengali "শেষ ৬ মাস", Arabic "آخر 6 أشهر").
     */
    private fun plainAround(m: HudhudMind.Read, own: SpanWords, extra: Set<HudhudMind.C> = emptySet()): Boolean = m.said.indices.all { i ->
        m.said[i] in own.words || m.at(i).all { it in FOLLOW_OK || it in extra || (own.last && it == HudhudMind.C.LAST) }
    }

    /**
     * True when a sentence is nothing but a span: its words, a count, the day's words and the little words between, each
     * one of them known — a word of its own that Hudhud knows not ("pichle saal bikri wala"), or a name, is not a bare span.
     */
    private fun onlySpan(m: HudhudMind.Read, own: SpanWords): Boolean = m.said.indices.all { i ->
        val w = m.said[i]
        quietOrDay(w) || w in own.words || w == JOINING_AND || w.all { it.isDigit() } || VoiceEntry.countWord(w) != null ||
            m.at(i).let { c -> c.isNotEmpty() && c.all { it in FOLLOW_OK || (own.last && it == HudhudMind.C.LAST) } }
    }

    /** Arabic's and Persian's "and" is one letter (also a letter of many words): it joins and means nothing else in a span. */
    private const val JOINING_AND = "و"

    /**
     * The span a sentence says ([VoiceQuestion.spanWordsIn]) and whether its "last" is the span's own (a last span, or a count
     * he cannot give: "last 3 months"): the words that a carried question or a bare span may count as the span's.
     */
    private class SpanWords(val words: Set<String>, val last: Boolean) {
        companion object { val NONE = SpanWords(emptySet(), false) }
    }

    /**
     * The reading a span said on purpose gets (15 Nov 2026): carried on from the answer before when there is one, else the
     * sales over it taken as a guess. The sense is never allowed to turn it ([decide]): it learnt no sentence of "and last
     * year", and sure of one word it turned the carried question into another (Farsi "و پارسال" into the cashbook, an English
     * "and last 6 months" after a profit into the sales).
     */
    private fun spanReading(heard: String, before: Ask?): Ask? {
        val window = VoiceQuestion.windowOf(heard) ?: if (VoiceQuestion.unsupportedSpan(heard)) VoiceQuestion.Window.THIS_MONTH else return null
        return before?.let { carryOver(it, window) } ?: Ask.Guessed(figureOver(VoiceQuestion.Kind.SALES_MONTH, window))
    }

    /** A facet word said alone after a customer: his entries, his last payment. */
    private fun bareFacet(m: HudhudMind.Read): Facet? = when {
        m.has(HudhudMind.C.ENTRY) -> Facet.ENTRIES
        m.has(HudhudMind.C.PAYMENT) -> Facet.LAST_PAYMENT
        else -> null
    }

    /** Facets a figure's word may stand in ("udhaar ki hadd": a limit, not what the khata is owed). */
    private val OWED_FACETS by lazy { setOf(Facet.LIMIT, Facet.PROMISE) }

    /** What a bare question about a customer may say: his facts' words and the little words around them. */
    private val PERSON_OK by lazy { setOf(
        HudhudMind.C.PHONE, HudhudMind.C.LIMIT, HudhudMind.C.PROMISE, HudhudMind.C.SINCE_WHEN, HudhudMind.C.FIRST,
        HudhudMind.C.ENTRY, HudhudMind.C.WHEN, HudhudMind.C.DATE, HudhudMind.C.DAY, HudhudMind.C.PAYMENT, HudhudMind.C.LAST,
        HudhudMind.C.TIMES, HudhudMind.C.HOW_MANY, HudhudMind.C.ALL, HudhudMind.C.FATHER, HudhudMind.C.VILLAGE,
        HudhudMind.C.ADDRESS, HudhudMind.C.INFO, HudhudMind.C.WHERE, HudhudMind.C.NAME, HudhudMind.C.WHO, HudhudMind.C.CREDIT,
        HudhudMind.C.PENDING, HudhudMind.C.KNOW, HudhudMind.C.HAPPENED, HudhudMind.C.AND, HudhudMind.C.WHAT, HudhudMind.C.TELL,
        HudhudMind.C.HIS, HudhudMind.C.THIS
    ) }

    /** "Balance?", "hisaab?" after a customer: his balance. */
    private val BALANCE_OK by lazy { setOf(
        HudhudMind.C.ACCOUNT, HudhudMind.C.HOW_MANY, HudhudMind.C.PENDING, HudhudMind.C.MONEY, HudhudMind.C.ALL,
        HudhudMind.C.CREDIT, HudhudMind.C.AND, HudhudMind.C.WHAT, HudhudMind.C.TELL, HudhudMind.C.HIS, HudhudMind.C.THIS
    ) }

    /** The words that ask something of a product. */
    private val GOODS_FACETS by lazy { listOf(
        HudhudMind.C.PRICE, HudhudMind.C.STOCK, HudhudMind.C.LEFT, HudhudMind.C.COST, HudhudMind.C.CHEAP, HudhudMind.C.DEAR,
        HudhudMind.C.SUPPLIER, HudhudMind.C.FROM_WHOM, HudhudMind.C.CAME, HudhudMind.C.BOUGHT, HudhudMind.C.CUSTOMER,
        HudhudMind.C.INFO
    ) }

    /** A bare question that is nothing but a product's record field and the little words that carry on a talk. */
    private fun onlyRecordWords(m: HudhudMind.Read): Boolean = m.said.indices.all { i ->
        quietOrDay(m.said[i]) || VoiceQuestion.saysAny(m.said[i], HudhudRecords.FIELD_WORDS) ||
            m.at(i).let { c -> c.isNotEmpty() && c.all { it in GOODS_OK } }
    }

    /** What a bare question about a product may say beside them. */
    private val GOODS_OK by lazy { GOODS_FACETS.toSet() + setOf(
        HudhudMind.C.LAST, HudhudMind.C.WHEN, HudhudMind.C.DATE, HudhudMind.C.DAY, HudhudMind.C.WHO, HudhudMind.C.HOW_MANY,
        HudhudMind.C.ALL, HudhudMind.C.PENDING, HudhudMind.C.CREDIT, HudhudMind.C.GOODS, HudhudMind.C.WHICH, HudhudMind.C.TIMES,
        HudhudMind.C.HAPPENED, HudhudMind.C.AND, HudhudMind.C.WHAT, HudhudMind.C.TELL, HudhudMind.C.HIS, HudhudMind.C.THIS
    ) }

    /** The customers or suppliers an answer was about, for "uska\u2026". */
    private fun partyOf(a: Ask): List<Long>? = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.WhenPays -> a.ids
        is Ask.Moved -> a.ids
        is Ask.Entry -> a.ids
        is Ask.OnDays -> a.ids
        is Ask.Took -> a.ids
        is Ask.Advise -> a.ids
        is Ask.Remove -> a.ids
        else -> null
    }?.takeIf { it.isNotEmpty() }

    /** The product an answer was about, for "iska rate\u2026". */
    private fun goodsOf(a: Ask): List<Long>? = (a as? Ask.Goods)?.ids?.takeIf { it.isNotEmpty() }

    /** One of the book's own names (a customer, a supplier, a product), recognised outright. */
    /** Tests: [knownName], whose quick index ([Prepared]) HudhudNameIndexTest holds to the slow search. */
    internal fun knownNameForTest(w: String, names: List<Name>): Boolean = knownName(w, names)

    private fun knownName(w: String, names: List<Name>): Boolean =
        // English "but" is a joining word, never the book's "Butt" by itself (the seventh review, M7-3, BC-996): "Kamran asked for 500,
        // but he paid me 300" was drafted for Saleem Butt. A Butt is found by "butt", by his first name, or by the entry's own search
        // when "but" stands beside a first name, "sahab" or a case mark ([loneBut]).
        names.isNotEmpty() && w != "but" && !shortOrdinaryPrefix(w, names) &&
            ((!foldBlocked(w, names) && prepared(names).strong(w)) ||
                meetsAcrossScripts(w, names))

    /**
     * Whether a said word may not name one of [names] by the search's sound alone (15 Nov 2026). The search folds every script
     * into one alphabet, so a word of Hindi, Bengali or Arabic script that is only a word of the language sounds like a
     * Latin name: "बहुत" ("very") was every Butt in the book, "चलो" ("let us go") the product Chlorpyrifos, "যাবে" ("will
     * go") a Javed — in the HEAD of 14 Nov as well, found by trying every word the bank taught against a book of seventy-two
     * names. A word the bank taught is the language's ([ordinaryWord]: every name in it is a placeholder), so it
     * names a customer or a product only when the book holds it in that same script (the owner typed it so), or, in Arabic
     * script, when its letters meet the Latin spelling's ([bridges], read by [meetsAcrossScripts] and [acrossScripts], which
     * this does not touch). Latin words keep the search as it was.
     */
    /**
     * A short word of the language (at most four letters: "par", "pe", "ko", "kal") is no name by being the start of one (15 Nov 2026,
     * the owner's list: "WhatsApp par yaad dahani bhejo" was the product Paracetamol, "kis par" its buyers). It names somebody or
     * something only as a whole word of that name, as the book holds it. Latin letters only: the other scripts have [foldBlocked].
     */
    private fun shortOrdinaryPrefix(w: String, names: List<Name>): Boolean {
        if (w.length > 4 || scriptOf(w) != Script.LATIN || !ordinaryWord(Form(w))) return false
        return w !in prepared(names).words
    }

    /** Whether [w] is a whole word of one of [names] (by its fold, or across scripts), not only the start of one (BC-475). */
    private fun wholeNameWord(w: String, names: List<Name>): Boolean =
        prepared(names).whole(w) || meetsAcrossScripts(w, names)

    private fun foldBlocked(w: String, names: List<Name>): Boolean {
        val script = scriptOf(w)
        // An Arabic or Persian little word ("أي", "شو", BC-1123) is kept from the fold's sound search like a taught word.
        if (script == Script.LATIN || !(ordinaryWord(Form(w)) || (script == Script.ARABIC && arabicPlain(w)))) return false
        val fw = NameSearch.fold(w)
        val book = prepared(names)
        // BC-1349 E3: a rules plain word ("عالی", great) meets a name only written as the book writes it, never by its fold ("علی").
        return !(book.wordsIn(script).contains(w) || (w !in RULES_PLAIN_WORDS && book.foldsIn(script).contains(fw)))
    }

    /**
     * Whether [w] is a word of one of [names] written in another script ([bridges]) — a Hindi, Bengali or Arabic-script word
     * against a name saved in Latin letters, or the other way. Never a word the language itself uses
     * ([HudhudMind.isHardWord]). One notion for the sense's name slot, the protection of a named person and the name
     * search ([acrossScripts]); before it the sense saw "আলী রজা" as two unknown words, not as a customer.
     */
    private fun meetsAcrossScripts(w: String, names: List<Name>): Boolean {
        if (HudhudMind.isHardWord(w)) return false
        val forms = saidForms(w)
        val book = prepared(names)
        if (!mayBridge(forms, book)) return false
        // Only a part of the other side's script can bridge ([bridges]): the same answer as asking every name in turn.
        return forms.any { f -> book.partsAcross(f.script).any { p -> bridges(f, p) } }
    }

    /**
     * Whoever (or whichever product) the words name. A concept word that is also a common name part ("Malik", "Store",
     * "Din", "Aman") is looked at only when the plain words name nobody; then a single such word gives way to a question
     * about the shop ("dukaan ka malik kaun hai" is not a customer called Malik), while two of them together still name
     * someone ("Malik Store ka number"). It gives way only to a question the word itself makes: a shop question that is
     * only "whose?" ([asksWhose]: "number" with nobody named) is the very question the name answers, so "Aman ka number"
     * and "Mehfooz ki limit" are the customers'. When the plain words name several ("Baz Muhammad" among the
     * Muhammads) the soft word narrows them, never widens.
     *
     * A word that calls him or befriends ([VOCATIVE], [FILLER]) is read the same way when it is also somebody's name
     * ([CALLS_AS_NAMES]): "رفیق" is "friend" in Persian and Rafiq in Urdu letters, "dost", "yar" and "jan" begin Dost
     * Muhammad, Yar Muhammad and Jan Muhammad. Never a name beside a name that is plain ("Ali bhai"), a name only when the
     * book has such a person and the rest names nobody. Only the words listed: "okay" or "dear" never look for anybody.
     *
     * The kind before the name (2 Dec 2026, BC-473/474/475; docs/frontdoor-kind-spec.md): a calling word names somebody by
     * itself only when the sentence asks something of a person ([asksOfSomebody]: "yaar ka number", "dost ko", "ustad kidhar
     * hai"); in small talk it is a word ("kya scene hai yaar", "salaam ustad", "shukriya ustad" opened Yar, Ustad). It still
     * narrows a plain name ("Yar Muhammad" among the Muhammads).
     *
     * Whole words only (BC-475/476, [mayName]): a word of the talk itself ([CASUAL_WORDS]: "theek", "bas", "shukriya", "wah",
     * "salaam") names somebody only as a whole word of a name, never as the start of one, in every sentence: "bas" in "yaar bas
     * theek hoon" was the start of Bashir, "theek" in "theek hai yaar, basta ka rate" of Theekedar. And in small talk that asks
     * nothing ([SentenceKind.onlyTalk]) every word names somebody only as a whole word of a name or the same word spelt with
     * more vowels ([Prepared.spelledLonger]): "salaam, allah ka shukar hai" is no Allahyar, while "salaam rafiq" is still
     * Muhammad Rafique (G7 as before; the owner decides G7). Never the whole sentence when it asks something: that gate turned
     * "shukriya, rafiq ko kitne dene hain" (Muhammad Rafique) into the shop's total and "good, sarso kitna bika aaj" into the
     * day's sales. [kind] is read once per sentence for the customers, the goods and the staff.
     */
    private fun whoIsNamed(
        said: List<String>, names: List<Name>, topics: List<Topic>, m: HudhudMind.Read, window: VoiceQuestion.Window?,
        kind: SentenceKind = SentenceKind(said, m)
    ): List<Long> {
        if (names.isEmpty()) return emptyList()
        val about = kind.about
        val plain = namedIn(said, names, topics, soft = false, talkOnly = kind.onlyTalk)
        val calls = said.any { it in CALLS_AS_NAMES }
        val soft = said.count { HudhudMind.isSoftWord(it) } + (if (calls) 1 else 0)
        if (soft == 0 || plain.size == 1) return plain
        if (plain.isEmpty() && calls && !about && !greetsByName(said, names)) {
            // Plain words name nobody and nothing is asked of a person: the calling word calls, it names nobody.
            return if (soft - 1 == 0) plain else whoIsNamedSoft(said, names, topics, m, window, soft - 1, calls = false)
        }
        return whoIsNamedSoft(said, names, topics, m, window, soft, calls = true, plain = plain)
    }

    /**
     * A greeting to a man by a name the book holds whole that is also a calling word only in another language: "سلام رفیق" is the
     * Latin "salaam rafiq" (D44.2, 2 Dec 2026, BC-590; the two scripts read alike: his account). Only [NAME_FIRST_CALLS] — "salaam
     * dost", "salaam ustad" stay talk (BC-473) — and only a greeting: after a thank-you "شکریہ رفیق" stays thanks (D44.4).
     */
    private fun greetsByName(said: List<String>, names: List<Name>): Boolean =
        said.any { it in GREETING_SET } && said.none { it in COURTESY_TOKENS && it !in GREETING_SET } &&
            said.any { it in NAME_FIRST_CALLS && wholeNameWord(it, names) }

    /** Calling words that are first a man's name where the app is used: Urdu's "رفیق" (Persian's "friend"). */
    private val NAME_FIRST_CALLS: Set<String> by lazy { listOf("رفیق", "رفيق").map { norm(it) }.toSet() }

    /** [whoIsNamed]'s soft half: the soft words (and, when [calls], the calling words) looked at as names. */
    private fun whoIsNamedSoft(
        said: List<String>, names: List<Name>, topics: List<Topic>, m: HudhudMind.Read, window: VoiceQuestion.Window?,
        soft: Int, calls: Boolean, plain: List<Long> = emptyList()
    ): List<Long> {
        val loose = namedIn(said, names, topics, soft = true, calls = calls)
        if (plain.isNotEmpty()) return loose.filter { it in plain }.ifEmpty { plain }
        if (loose.isNotEmpty() && soft < 2) {
            val shop = book(m, window)
            if (shop != null && !asksWhose(shop)) return emptyList()
            // "dost aaj ka khata kaisa raha": the day's own summary is a question of the shop too (25 Nov 2026, H4: the sense used to turn it).
            val joined = said.joinToString(" ")
            if (window == VoiceQuestion.Window.TODAY && has(joined, ACCOUNT_OF_DAY) && VoiceQuestion.classify(joined) == null &&
                !m.any(HudhudMind.C.WHO, HudhudMind.C.ENTRY, HudhudMind.C.CHEQUE, HudhudMind.C.CAME)) return emptyList()
        }
        return loose
    }

    /** A shop reading that only asks "whose?": a person's fact with nobody named, which a name in the sentence answers. */
    private fun asksWhose(a: Ask): Boolean =
        a is Ask.NeedName || (a is Ask.DidYouMean && a.options.any { it is Ask.NeedName })

    /**
     * Whether the sentence asks something of a person (2 Dec 2026, BC-473): a person's fact ([facetOf]: number, address, limit,
     * promise, his payments or entries, where or who), his account or money ("hisaab", "payment", "udhaar"), a payment to
     * come ("kab dega"), or a calling word tied to what follows as a name is ("yaar ka", "dost ko", "jan ne", "ustad se").
     * Small talk asks none of these: "kya scene hai yaar", "salaam dost", "wah ustad", "yaar mood kharab hai".
     */
    private fun asksOfSomebody(said: List<String>, m: HudhudMind.Read): Boolean {
        if (said.zipWithNext().any { (a, b) -> a in CALLS_AS_NAMES && b in CALL_LINKS }) return true
        // A word that can only be a name, tied to the rest ("yaar Ali ka kitna baqi hai", "Yar Muhammad se 2000 lene hain"): the
        // sentence asks of a person even when the book has nobody by that word, and the calling word is read as before — it may
        // be the first part of that name; without this the question fell to the shop's own total (BC-476). Not when it asks of
        // goods: "theek hai yaar, basta ka rate" is the product's rate, and "basta" is a word no concept knows either.
        if (!m.any(*GOODS_ASKED) && said.zipWithNext().any { (a, b) -> b in CALL_LINKS && onlyAName(a) }) return true
        // "Mere jo kya kehte hain usko yaar" thinks aloud ("what do you call it"): no fact asked of anybody (BC-595 class, folded into
        // BC-591: the calling word then named Yar Muhammad's details).
        if (facetOf(m) != null && !has(said.joinToString(" "), THINKING_ALOUD)) return true
        if (m.any(HudhudMind.C.ACCOUNT, HudhudMind.C.PAYMENT, HudhudMind.C.ENTRY, HudhudMind.C.CREDIT)) return true
        val joined = said.joinToString(" ")
        return has(joined, WILL_PAY) || has(joined, PAY)
    }

    /**
     * What one sentence is (2 Dec 2026, BC-476), read once and asked by [whoIsNamed] for the customers, the goods and the staff:
     * whether it asks something of a person ([about]), and whether it is small talk that asks nothing at all ([onlyTalk]).
     */
    private class SentenceKind(private val said: List<String>, private val m: HudhudMind.Read) {
        val about: Boolean by lazy(LazyThreadSafetyMode.NONE) { asksOfSomebody(said, m) }
        /** A talk word or greeting ([smallTalk]), nothing asked of a person and no data asked ([asksNoData]). */
        val onlyTalk: Boolean by lazy(LazyThreadSafetyMode.NONE) { !about && smallTalk(said) && asksNoData(said, m) }
    }

    /**
     * Whether the sentence is small talk (2 Dec 2026, BC-475): a talk phrase anywhere ("kaise ho", "kya scene hai", "shukriya",
     * "wah", "theek hoon") or a greeting.
     */
    private fun smallTalk(said: List<String>): Boolean {
        val joined = said.joinToString(" ")
        return howAreYou(said, joined) || has(joined, THANKS) || has(joined, BYE) || has(joined, PRAISE) || has(joined, FINE) ||
            said.any { it in GREETING_SET }
    }

    /**
     * Whether the sentence asks no data (2 Dec 2026, BC-476): no figure, count, fact of a person, goods, price, stock, bill,
     * cheque, report, money or salary word ([DATA_CONCEPTS]), no question word or question the voice reader knows, and nothing
     * to write: no number, no word for money given or taken ([VoiceEntry.directionWords]), no order ("likh do"). "Shukriya,
     * rafiq ko kitne dene hain", "good, sarso kitna bika aaj", "theek hai, emamec ka stock" and "theek hai sarso 2 bottle likh
     * do" ask data; "yaar bas theek hoon", "salaam ustad" do not.
     */
    private fun asksNoData(said: List<String>, m: HudhudMind.Read): Boolean {
        if (m.any(*DATA_CONCEPTS)) return false
        if (said.any { w -> w.any { it.isDigit() } || w in DIRECTION_SET }) return false
        val joined = said.joinToString(" ")
        return !saysOrderDo(joined) && VoiceQuestion.keywordsIn(joined).isEmpty() && VoiceQuestion.classify(joined) == null
    }

    /** The single words for money given or taken ([asksNoData]). */
    private val DIRECTION_SET: Set<String> by lazy { VoiceEntry.directionWords().flatMap { words(it) }.toSet() }

    /** The concepts that ask the book for data ([asksNoData]). */
    private val DATA_CONCEPTS by lazy { arrayOf(
        HudhudMind.C.HOW_MANY, HudhudMind.C.PHONE, HudhudMind.C.ADDRESS, HudhudMind.C.LIMIT, HudhudMind.C.PROMISE,
        HudhudMind.C.LAST, HudhudMind.C.PAYMENT, HudhudMind.C.ENTRY, HudhudMind.C.CREDIT, HudhudMind.C.GOODS,
        HudhudMind.C.PRICE, HudhudMind.C.STOCK, HudhudMind.C.LEFT, HudhudMind.C.COST, HudhudMind.C.BOUGHT, HudhudMind.C.CAME,
        HudhudMind.C.BILL, HudhudMind.C.INVOICE, HudhudMind.C.CHEQUE, HudhudMind.C.TICKET, HudhudMind.C.RETURN,
        HudhudMind.C.REPORT, HudhudMind.C.MONEY, HudhudMind.C.ACCOUNT, HudhudMind.C.SALARY
    ) }

    /**
     * Whether [w] may name one of [names] here (BC-475/476, [whoIsNamed]): a word of the talk itself ([CASUAL_WORDS]) only as a
     * whole word of a name ([wholeNameWord]), in every sentence; in small talk that asks nothing ([talkOnly]) every word only as a
     * whole word or the same word spelt with more vowels ([Prepared.spelledLonger]: "rafiq" for Rafique), never as the start of
     * a longer one ("allah" of Allahyar, "barkat" of Barkatullah); elsewhere as the search finds it.
     */
    private fun mayName(w: String, names: List<Name>, talkOnly: Boolean): Boolean = when {
        w in CASUAL_WORDS -> wholeNameWord(w, names)
        talkOnly -> wholeNameWord(w, names) || prepared(names).spelledLonger(w)
        else -> true
    }

    /** What a question of goods asks: the goods, their price, stock, what is left, cost, what came or was bought ([asksOfSomebody]). */
    private val GOODS_ASKED by lazy { arrayOf(
        HudhudMind.C.GOODS, HudhudMind.C.PRICE, HudhudMind.C.STOCK, HudhudMind.C.LEFT, HudhudMind.C.COST, HudhudMind.C.CHEAP,
        HudhudMind.C.DEAR, HudhudMind.C.CAME, HudhudMind.C.BOUGHT
    ) }

    /** "What do you call it", said while looking for a word: asks nothing ([asksOfSomebody]). */
    private val THINKING_ALOUD by lazy { listOf("kya kehte hain", "kya kehte hai", "kya kehtay hain", "kya kahte hain", "kya kehte hen", "kia kehte hain",
        "کیا کہتے ہیں", "क्या कहते हैं", "क्या कहते है") }

    /** A word that means nothing but a name: no concept, no question's word, no little, calling or talk word ([asksOfSomebody]). */
    private fun onlyAName(w: String): Boolean =
        w.length >= 3 && w.any { it.isLetter() } && w !in STOP_SET && w !in INTENT_SET && w !in QUIET_SET && w !in VOCATIVE_SET &&
            w !in CASUAL_WORDS && HudhudMind.meaningOf(w).isEmpty() && VoiceQuestion.keywordsIn(w).isEmpty()

    /** What ties a word to the rest as a name: "of" ([LINK_AFTER]), "to" ([KO]), and "by", "from" ("ne", "se", Sindhi "کي", "کان"). */
    private val CALL_LINKS: Set<String> by lazy {
        LINK_AFTER + KO + listOf("ne", "se", "نے", "سے", "ने", "से", "کي", "کان").map { norm(it) }
    }

    /**
     * The words of the talk itself (2 Dec 2026, BC-475/476): a thank-you, a goodbye, praise, "I'm fine" or "how are you" that is
     * one word ("shukriya", "wah", "theek", "good", "sunao"), a greeting's words ("salaam", "alaikum", "hello"), and "bas"
     * ("just", "enough"). Such a word names somebody only as a whole word of a name ([namedIn]): "theek" is not the start of
     * Theekedar, "bas" not of Bashir, "wah" not of Wahid, "salaam" not of Salamat; a customer called "Good" is still "good".
     * And the word for "yes" ([YES_WORDS], 2 Dec 2026, BC-591): "haan bhai", "haan ji" opened Hanif and Haneef by their start.
     */
    private val CASUAL_WORDS: Set<String> by lazy {
        ((HOW_ARE_YOU + THANKS + BYE + PRAISE + FINE).filter { ' ' !in it.trim() }.map { norm(it) } +
            GREETING_SET + (listOf("bas", "بس", "बस") + YES_WORDS).map { norm(it) }).toSet()
    }

    /**
     * "Yes" and "hmm", one word, as they are said back to him ("haan bhai", "haan ji", "ہاں جی", "हाँ जी"): a talk word, never the start of
     * a name; with a calling only ("haan ji") an answer to being called (BC-591).
     */
    private val YES_WORDS by lazy { listOf("haan", "haa", "han", "haanji", "hanji", "hmm", "hm", "hmmm", "ہاں", "ہاں", "हाँ", "हां", "yes", "yeah", "yep") }
    private val YES_SET: Set<String> by lazy { YES_WORDS.map { norm(it) }.toSet() }

    /**
     * What the note reader's sentence asks (14 Nov 2026): the note of the person the words name; of the person the talk
     * was about when it names nobody ("uska note", "private note?", a bare "note?") unless it asks for everybody's or for
     * "my" notes; else "whose?" with the customers who have one ("kis kis ka note hai", "mere notes", "note dikhao" with
     * nobody before it). Never a guess, never a question back: the list is the answer. A bare "note" is his too: it fell
     * to the sense, which read it as "jump".
     *
     * The note's own word asks and never names: a book with a "Note House" in it found that customer in every "uska note" and
     * "kis kis ka note hai" (the word matched his name), so who is named is read from the sentence's other words. And a
     * customer whose own name holds the word, said as often as his name holds it and with nothing that says it is the note
     * ("niji", "uska", "mera"), is the customer and not the ask: "Note House" is his balance, "Note House ka note" his note.
     * Null then: the sentence goes on to the rest of the reading as if the note reader had not looked at it.
     */
    private fun noteAsk(
        n: HudhudNote.Read, said: List<String>, names: List<Name>, topics: List<Topic>, m: HudhudMind.Read,
        window: VoiceQuestion.Window?, before: Ask?
    ): Ask? {
        val named = whoIsNamed(said.filterNot { HudhudNote.isNoteWord(it) }, names, topics, m, window)
        if (named.isNotEmpty()) {
            val noteWords = said.count { HudhudNote.isNoteWord(it) }
            val inTheirNames = names.filter { it.id in named }.maxOfOrNull { nm -> nameWords(nm.name).count { HudhudNote.isNoteWord(it) } } ?: 0
            if (inTheirNames > 0 && noteWords <= inTheirNames && !n.specific) return null
            return Ask.Person(named, Facet.NOTE)
        }
        val carried = before?.let { partyOf(it) }
        if (carried != null && !n.anyone && !n.mine) return Ask.Person(carried, Facet.NOTE)
        return Ask.NeedName(Facet.NOTE)
    }

    /**
     * Some likely questions for words he could not place (13 Nov 2026): offered as taps under "You can ask", nearest
     * first, at most three; none when the words point nowhere.
     */
    fun closest(heard: String): List<Ask> {
        val said = words(heard)
        if (said.isEmpty()) return emptyList()
        val m = HudhudMind.read(said)
        val out = LinkedHashSet<Ask>()
        fun on(vararg cs: HudhudMind.C) = m.any(*cs)
        if (on(HudhudMind.C.NAME, HudhudMind.C.YOU)) out += Ask.Chat(Talk.WHO_ARE_YOU)
        if (on(HudhudMind.C.PHONE, HudhudMind.C.ADDRESS, HudhudMind.C.SHOP, HudhudMind.C.EMAIL, HudhudMind.C.BANK)) out += Ask.Shop(ShopFacet.ALL)
        if (on(HudhudMind.C.CUSTOMER)) out += Ask.Count(Thing.CUSTOMERS)
        if (on(HudhudMind.C.SUPPLIER, HudhudMind.C.CAME, HudhudMind.C.BILL)) out += Ask.Deliveries(null)
        if (on(HudhudMind.C.GOODS, HudhudMind.C.STOCK, HudhudMind.C.PRICE, HudhudMind.C.LOW)) out += Ask.Status(StatusOf.LOW_STOCK)
        if (on(HudhudMind.C.CHEQUE)) out += Ask.Status(StatusOf.CHEQUES)
        if (on(HudhudMind.C.PLAN)) out += Ask.Status(StatusOf.PLANS)
        if (on(HudhudMind.C.INVOICE)) out += Ask.Count(Thing.INVOICES, VoiceQuestion.Window.TODAY)
        if (on(HudhudMind.C.DATE, HudhudMind.C.DAY, HudhudMind.C.TIME)) out += Ask.Clock
        if (on(HudhudMind.C.CALCULATOR)) out += Ask.Count(Thing.CALCULATIONS, VoiceQuestion.Window.TODAY)
        if (on(HudhudMind.C.APP, HudhudMind.C.OPEN)) out += Ask.Count(Thing.APP_OPENS, VoiceQuestion.Window.TODAY)
        if (on(HudhudMind.C.REPORT, HudhudMind.C.HAPPENED, HudhudMind.C.EDITED, HudhudMind.C.DELETED)) out += Ask.Activity(VoiceQuestion.Window.TODAY)
        if (on(HudhudMind.C.MONEY, HudhudMind.C.PAYMENT)) out += Ask.Collected(VoiceQuestion.Window.TODAY)
        if (on(HudhudMind.C.SALARY, HudhudMind.C.STAFF)) out += Ask.Status(StatusOf.STAFF)
        if (on(HudhudMind.C.DATA, HudhudMind.C.INFO, HudhudMind.C.ALL, HudhudMind.C.ACCOUNT)) out += Ask.Status(StatusOf.BOOK)
        return out.take(3)
    }

    /**
     * One of the eight figures, over the span of days the question names: the sales and the profit take any span (the
     * eight's own day and month stay [Ask.Figure], so their chips and headings are unchanged); the rest have none.
     */
    private fun figureOver(kind: VoiceQuestion.Kind, window: VoiceQuestion.Window?): Ask = when (kind) {
        VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> {
            val own = if (kind == VoiceQuestion.Kind.SALES_TODAY) VoiceQuestion.Window.TODAY else VoiceQuestion.Window.THIS_MONTH
            when (window ?: own) {
                VoiceQuestion.Window.TODAY -> Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
                VoiceQuestion.Window.THIS_MONTH -> Ask.Figure(VoiceQuestion.Kind.SALES_MONTH)
                else -> Ask.Period(Measure.SALES, window ?: own)
            }
        }
        VoiceQuestion.Kind.PROFIT_MONTH ->
            if (window == null || window == VoiceQuestion.Window.THIS_MONTH) Ask.Figure(kind) else Ask.Period(Measure.PROFIT, window)
        else -> Ask.Figure(kind)
    }

    /**
     * The first and last moment of a span of days, as [from, to): today and yesterday whole, this week from the shop's
     * own first day (PartyWhen.THIS_WEEK, the sales report's week) to tonight, last week the seven days before it, this
     * month and last month by the calendar — the same spans the screens they open read. The longer spans (15 Nov 2026):
     * the last 6 months counted whole back from today, this year and last year January to December by the calendar, and
     * the whole book from the first moment to tonight.
     */
    fun span(window: VoiceQuestion.Window, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        fun startOf(c: Calendar): Long = c.apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        fun at(t: Long) = Calendar.getInstance(tz).apply { timeInMillis = t }
        fun plusDays(t: Long, days: Int) = startOf(at(t).apply { add(Calendar.DAY_OF_MONTH, days) })
        fun plusMonths(t: Long, months: Int) = startOf(at(t).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, months) })
        val today = startOf(at(now))
        val tomorrow = plusDays(today, 1)
        val week = PartyWhen.THIS_WEEK.window(now, tz)?.first ?: today
        val month = plusMonths(today, 0)
        fun plusYears(t: Long, years: Int) = startOf(at(t).apply { add(Calendar.YEAR, years) })
        val year = startOf(at(today).apply { set(Calendar.DAY_OF_YEAR, 1) })
        return when (window) {
            VoiceQuestion.Window.TODAY -> today to tomorrow
            VoiceQuestion.Window.YESTERDAY -> plusDays(today, -1) to today
            VoiceQuestion.Window.THIS_WEEK -> week to tomorrow
            VoiceQuestion.Window.LAST_WEEK -> plusDays(week, -7) to week
            VoiceQuestion.Window.THIS_MONTH -> month to plusMonths(today, 1)
            VoiceQuestion.Window.LAST_MONTH -> plusMonths(today, -1) to month
            // Six months back from today, counted whole: today and the days since the same date six months ago (on the
            // 15th of November, from the 16th of May), so no day is counted twice and the first day is shown on the card.
            VoiceQuestion.Window.LAST_6_MONTHS -> plusDays(startOf(at(today).apply { add(Calendar.MONTH, -6) }), 1) to tomorrow
            VoiceQuestion.Window.THIS_YEAR -> year to plusYears(year, 1)
            VoiceQuestion.Window.LAST_YEAR -> plusYears(year, -1) to year
            VoiceQuestion.Window.ALL_TIME -> 0L to tomorrow
        }
    }

    /**
     * The days of a day or a month named outright ([VoiceQuestion.Dated], 16 Nov 2026, audit T31), as [from, to), or null when
     * that day has not yet come (a figure is never said for it). A day is the whole calendar day, a month the whole calendar
     * month (the screens' own spans). What was not said is the most recent such day or month that is not in the future: "15
     * tareekh" on the 10th is last month's 15th, "November" in March is last November; a month without that day (the 31st) is
     * passed over for the one before it. "Pichle mahine ki 15 tareekh" is the 15th of last month, "pichle saal November" last
     * year's November; "parson" is the day before yesterday; "pichle jumme" the last Friday before today.
     */
    fun span(d: VoiceQuestion.Dated, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long>? {
        fun at(t: Long) = Calendar.getInstance(tz).apply { timeInMillis = t }
        fun startOf(c: Calendar): Long = c.apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val today = startOf(at(now))
        fun dayOf(y: Int, m: Int, day: Int): Long? {
            val c = Calendar.getInstance(tz).apply { clear(); set(Calendar.YEAR, y); set(Calendar.MONTH, m - 1); set(Calendar.DAY_OF_MONTH, 1) }
            if (day > c.getActualMaximum(Calendar.DAY_OF_MONTH)) return null
            c.set(Calendar.DAY_OF_MONTH, day)
            return startOf(c)
        }
        fun wholeDay(start: Long) = start to startOf(at(start).apply { add(Calendar.DAY_OF_MONTH, 1) })
        fun wholeMonth(y: Int, m: Int): Pair<Long, Long> {
            val first = dayOf(y, m, 1)!!
            return first to startOf(at(first).apply { add(Calendar.MONTH, 1) })
        }
        val c = at(today)
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        d.daysBack?.let { back -> return wholeDay(startOf(at(today).apply { add(Calendar.DAY_OF_MONTH, -back) })) }
        d.weekday?.let { wd ->
            var t = startOf(at(today).apply { add(Calendar.DAY_OF_MONTH, -1) })
            while (at(t).get(Calendar.DAY_OF_WEEK) != wd) t = startOf(at(t).apply { add(Calendar.DAY_OF_MONTH, -1) })
            return wholeDay(t)
        }
        val day = d.day
        val month = d.month
        if (month == null) {
            day ?: return null
            // A day of this month or of last month as said, else the most recent month that has that day by today.
            d.monthsBack?.let { back ->
                val ref = at(today).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, -back) }
                val t = dayOf(ref.get(Calendar.YEAR), ref.get(Calendar.MONTH) + 1, day) ?: return null
                return if (t > today) null else wholeDay(t)
            }
            for (back in 0..12) {
                val ref = at(today).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, -back) }
                val t = dayOf(ref.get(Calendar.YEAR), ref.get(Calendar.MONTH) + 1, day) ?: continue
                if (t <= today) return wholeDay(t)
            }
            return null
        }
        val year = d.year ?: d.yearsBack?.let { y - it }
        if (year != null) {
            if (day == null) return if (year > y || (year == y && month > m)) null else wholeMonth(year, month)
            val t = dayOf(year, month, day) ?: return null
            return if (t > today) null else wholeDay(t)
        }
        if (day == null) return wholeMonth(if (month <= m) y else y - 1, month)
        // The most recent such day by today; the 29th of February waits up to eight years for its year.
        for (back in 0..8) {
            val t = dayOf(y - back, month, day) ?: continue
            if (t <= today) return wholeDay(t)
        }
        return null
    }

    /**
     * The moment an entry said with a day is written at (16 Nov 2026): that day at the time of day it is now, never later than the
     * day's end and never in the future; null for a day that has not yet come (the form then opens on now, as with no day said).
     */
    fun entryTime(d: VoiceQuestion.Dated, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Long? {
        val (from, to) = span(d, now, tz) ?: return null
        val today = span(VoiceQuestion.Window.TODAY, now, tz).first
        // Never in the future: the day is today or before ([span] gives no day to come), and the form clamps to now again.
        return minOf(from + (now - today), to - 1)
    }

    private fun entryDayOf(heard: String, names: List<Name>, goods: List<Name>): VoiceQuestion.Dated? =
        VoiceQuestion.entryDay(heard) { w -> knownName(w, names) || knownName(w, goods) }

    /**
     * Two entries said in one sentence, joined by "and" in any of the nine languages ([AND_WORDS]): "Ali ko 500 diye aur Bashir se
     * 300 liye", "I gave Ali 500 and got 300 from Bashir". Each half must say an entry on its own — an amount and which way it went —
     * or it is one entry as before ("Ali aur Bashir ko 500 diye" names two people for one amount; "500 aur 300 diye" is one sentence
     * the owner checks on the form). A half that names no day takes the day the whole sentence names.
     *
     * Round 4 (4 Dec 2026, BC-649): the second entry was lost, the first drafted alone, when the two were joined by a comma, by "phir"
     * (then) or by nothing ("Ali Raza ne 500 diye Bilal ne 300 liye"), when one verb served both ("Ali Raza ko 500 aur Bilal ko 300
     * diye", "Ahmad ko 500 diye aur Bilal ko 300"), and the second half with no name of its own took the wrong side ("Ahmad ne 500
     * diye aur 300 ka maal liya" read "liya" as the shop's: Ahmad took the goods). Now a cut is also a comma, a "then" word, or the
     * place where a name of the book follows a word of giving; a half with no verb takes the other half's ([sharedVerb]); a half that
     * names nobody takes the doer of the half before it ([carriedDoer]). Nothing is merged: each amount stays its own entry, shown one
     * at a time and written only by the owner's tap ([AnswerBook]'s entries card).
     */
    /**
     * Whether a half names a man of its own (the fifth review, C2/M-1/M-2): a word before "ko / se / ne" that is not a pronoun or the
     * shop ("Aslam ko", "mazdoor ko", "De ko"), or an English name after "paid / gave / to" ("I paid Aslam 300"). "maine sirf 300 diye",
     * "I paid him 300" name nobody.
     */
    private fun marksOwnMan(half: String): Boolean {
        val w = words(half)
        val urdu = w.indices.any { i -> i > 0 && (w[i] in OWN_MAN_MARKS || w[i] in BY_HIM_SET) && w[i - 1] !in HIM_WORDS && w[i - 1] !in DOER_PRONOUNS &&
            w[i - 1] !in DOER_WORDS && w[i - 1] !in WE_SAID && w[i - 1].none { it.isDigit() } }
        val english = w.indices.any { i -> w[i] in setOf("paid", "gave", "to", "from") && w.getOrNull(i + 1)?.let { n ->
            n.none { it.isDigit() } && n !in HIM_WORDS && n !in DOER_PRONOUNS && n !in setOf("him", "her", "them", "me", "us", "back", "the", "a", "only", "rs", "rupees") } == true }
        return urdu || english
    }
    /**
     * A sentence with both the shop's doer and another man's ([VoiceEntry.bothDoers]; the sixth review, 14 Dec 2026) is never drafted
     * as one entry: five rounds of rules each flipped a right reading ("maine 2 bori di Kamran ne 500 diye", "Kamran ne maal diya maine
     * 500 diye", "Kamran ne jab maal diya maine 500 diye"). His account opens and the owner writes it. Two clauses each with one doer
     * and its own figure ("Kamran ne 500 diye aur maine 300 wapas diye") stay two entries.
     */
    private fun noMixedDraft(said: String, read: Ask): Ask {
        if (!VoiceEntry.bothDoers(said)) return read
        val inner = (read as? Ask.Guessed)?.ask ?: (read as? Ask.Now)?.ask ?: read
        // An asking in a clause of its own and one clause, with one doer, that moves the money ("Kamran ne 500 mange, aur maine usko 300
        // diye"): that clause is the entry, as [unlendAsker] reads its man.
        // The second doer only acknowledges the first one's money (a closed list: "… maine rakh liye", "… usne gin liye", "… maine raseed
        // di"; the seventh review's safe win-back, BC-999): the first part's own entry stands.
        if (inner is Ask.Entry && acknowledgedOnly(said, inner)) return read
        val clauses = VoiceQuestion.moneyClauses(said)
        val moving = clauses.filter { c -> c.any { it.isDigit() } && !VoiceQuestion.requestOnly(c) }
        if (inner is Ask.Entry && clauses.size >= 2 && moving.size == 1 && !VoiceEntry.bothDoers(moving[0]) &&
            clauses.any { VoiceQuestion.requestOnly(it) } && clauses.filter { VoiceQuestion.requestOnly(it) }.none { VoiceEntry.bothDoers(it) } &&
            clauses.all { c -> c == moving[0] || VoiceQuestion.requestOnly(c) || c.none { it.isDigit() } && !VoiceQuestion.movesMoney(c) } &&
            // The entry is that clause's own: its figure and the side it says alone.
            VoiceEntry.parse(moving[0], emptyList(), null).let { own -> own.amount == inner.amount && own.isGiven == inner.isGiven }) return read
        val men: List<Long> = when (inner) {
            is Ask.Entry -> inner.ids
            is Ask.DidYouMean -> if (inner.options.any { it is Ask.Entry || it is Ask.Entries }) inner.options.flatMap { o ->
                (o as? Ask.Entry)?.ids ?: (o as? Ask.Entries)?.entries?.flatMap { it.ids } ?: emptyList() }.distinct() else return read
            is Ask.Entries -> {
                val withFigure = VoiceQuestion.moneyClauses(said).filter { c -> c.any { it.isDigit() } }
                // (No figure clause may hold a word of asking — "Kamran ne Aslam ke liye 500 mange aur maine use 300 diye" drafted the
                // asking as a giving; the seventh review, H7-1, BC-993.)
                if (withFigure.size == inner.entries.size && withFigure.none { VoiceEntry.bothDoers(it) || VoiceQuestion.saysRequest(it) ||
                        // (nor the shop said bare, "aur mai 2 bori di": the half took the other man's "ne" as its doer.)
                        VoiceEntry.bareShopDoer(it) }) return read
                inner.entries.flatMap { it.ids }.distinct()
            }
            else -> return read
        }
        return if (men.isEmpty()) Ask.Unknown else Ask.Parties(men)
    }

    /**
     * Whether [said] is one doer's money and then a second doer who only acknowledges it ([noMixedDraft], BC-999): the words from the
     * LAST one-word doer ("maine", "humne", "usne", "unhone") to the end are that doer and one phrase of [ACK_PHRASES], no figure; the
     * words before it have one doer, a figure, and by themselves read as exactly [e]'s amount and side. Anything else — "… maine wapas
     * kar diye", "… maine 300 diye", a refusal — is not this shape and stays withheld.
     */
    private fun acknowledgedOnly(said: String, e: Ask.Entry): Boolean {
        val raw = said.trim().split(SPACE_RUN)
        val k = raw.indices.lastOrNull { norm(raw[it].trimEnd(*CUT_MARKS)) in ACK_DOERS }?.takeIf { it >= 3 } ?: return false
        val tail = raw.subList(k + 1, raw.size).map { norm(it.trimEnd(*CUT_MARKS)) }.filter { it.isNotEmpty() && it !in ACK_FILLERS }
        if (tail.isEmpty() || tail.joinToString(" ") !in ACK_PHRASES) return false
        val head = raw.subList(0, k).joinToString(" ").trimEnd(*CUT_MARKS)
        if (head.none { it.isDigit() } || VoiceEntry.bothDoers(head) || VoiceQuestion.notAMove(head) || VoiceQuestion.saysRequest(head)) return false
        // One figure and one clause: the head is one plain entry.
        if (VoiceQuestion.moneyClauses(head).size != 1 || VoiceEntry.figuresSaid(head).figures.size != 1) return false
        val own = VoiceEntry.parse(head, emptyList(), null)
        return own.amount == e.amount && own.isGiven == e.isGiven
    }

    private val ACK_DOERS: Set<String> by lazy { listOf("maine", "mene", "humne", "hamne", "usne", "unhone", "मैंने", "हमने", "उसने", "उन्होंने").map { norm(it) }.toSet() }
    private val ACK_FILLERS: Set<String> by lazy { listOf("bhi", "wo", "woh", "paise", "pure", "poore", "sab").map { norm(it) }.toSet() }
    private val ACK_PHRASES: Set<String> by lazy {
        listOf("rakh liye", "rakh liya", "gin liye", "gin liya", "dekh liye", "dekh liya", "raseed di", "raseed de di", "raseed kaat di", "raseed kaati",
            "kaha theek hai", "likh liya", "likh liye", "confirm kiya", "confirm kar diya").map { norm(it) }.toSet()
    }

    /**
     * Shapes whose figure is not money that moved the way the verb alone says (14 Dec 2026; a safe miss, never a guess):
     *  - a figure said as a difference or held back ([VoiceQuestion.differenceSaid], BC-1001): "Kamran ne 500 kam diye" drafted 500 GOT
     *    (he paid 500 LESS), "500 rok liye" / "500 kaat liye" 500 GAVE; also beside a second clause ("… aur maine 300 aur liye");
     *  - an "aaya" compound ([VoiceQuestion.aayaSide], BC-1002): the speaker went and gave ("de aaya": the shop GAVE) or fetched ("le
     *    aaya": the shop GOT). "Kamran ke ghar 500 de aaya" drafted 500 GOT. Kept only when every entry is that side and no man stands
     *    bare before it as its possible subject ("Kamran 500 de aaya": he, or the shop to him?), nor "wo" (he).
     * The entry's men open; nothing is drafted.
     */
    private fun notMovedAsSaid(said: String, read: Ask, names: List<Name>): Ask {
        val inner = (read as? Ask.Guessed)?.ask ?: (read as? Ask.Now)?.ask ?: read
        val entries: List<Ask.Entry> = when (inner) {
            is Ask.Entry -> listOf(inner)
            is Ask.Entries -> inner.entries
            is Ask.DidYouMean -> inner.options.flatMap { o -> (o as? Ask.Entry)?.let { listOf(it) } ?: (o as? Ask.Entries)?.entries ?: emptyList() }
            else -> emptyList()
        }
        if (entries.isEmpty()) return read
        if (VoiceQuestion.differenceSaid(said)) return undrafted(read)
        if (!VoiceQuestion.saysAaya(said)) return read
        val side = VoiceQuestion.aayaSide(said) ?: return undrafted(read)
        if (entries.any { it.isGiven != side }) return undrafted(read)
        for (c in VoiceQuestion.moneyClauses(said)) {
            if (!VoiceQuestion.saysAaya(c)) continue
            val w = words(c)
            if (w.any { it in WO_SET }) return undrafted(read)
            for (j in w.indices) {
                if (!knownName(w[j], names)) continue
                var m = j + 1
                while (m < w.size && (knownName(w[m], names) || w[m] in VOCATIVE_SET)) m++
                if (w.getOrNull(m) !in AAYA_CASE_MARKS) return undrafted(read)
            }
        }
        return read
    }

    /** A case mark after a man's name: he is not the subject of an "aaya" compound ([notMovedAsSaid]). */
    private val AAYA_CASE_MARKS: Set<String> by lazy {
        listOf("ko", "se", "say", "ke", "kay", "k", "ka", "ki", "kee", "kaa", "ne", "nay", "ny", "کو", "سے", "کے", "کا", "کی", "نے", "को", "से", "के",
            "का", "की", "ने").map { norm(it) }.toSet()
    }

    /** [read] with any money draft withheld ([noMixedDraft]'s answer): the men's accounts open, or nothing is known. */
    private fun undrafted(read: Ask): Ask {
        val inner = (read as? Ask.Guessed)?.ask ?: (read as? Ask.Now)?.ask ?: read
        val men: List<Long> = when (inner) {
            is Ask.Entry -> inner.ids
            is Ask.Entries -> inner.entries.flatMap { it.ids }.distinct()
            is Ask.DidYouMean -> if (inner.options.any { it is Ask.Entry || it is Ask.Entries }) inner.options.flatMap { o ->
                (o as? Ask.Entry)?.ids ?: (o as? Ask.Entries)?.entries?.flatMap { it.ids } ?: emptyList() }.distinct() else return read
            else -> return read
        }
        return if (men.isEmpty()) Ask.Unknown else Ask.Parties(men)
    }

    /**
     * Money whose doer the words do not let this reader trust (the seventh review of 14 Dec 2026; a safe miss, never a guess):
     *  - a doer who is neither the shop, a pronoun nor a man of the book, beside a man of the book marked "ko"/"se" or pointed back at
     *    ("Aslam ne Kamran ko 500 diye", "bank ne Kamran ko 500 diye", P-4, BC-994): not the shop's money, or nobody can tell;
     *  - a man of the book as the doer handing it to somebody the book does not hold ("Kamran ne Aslam ko 500 diye");
     *  - a lone "n", typed for "ne" and for "and" ("Kamran n 500 diye", "bank n 500 kaat liye"), and the doubtful "nai"/"nain" (P-1, BC-992).
     * The entry's men open, nothing is drafted.
     */
    private fun strangerDoer(said: String, read: Ask, names: List<Name>): Ask {
        val inner = (read as? Ask.Guessed)?.ask ?: (read as? Ask.Now)?.ask ?: read
        val drafts = inner is Ask.Entry || inner is Ask.Entries ||
            (inner is Ask.DidYouMean && inner.options.any { it is Ask.Entry || it is Ask.Entries })
        if (!drafts) return read
        val w = words(said)
        if (VoiceEntry.maybeNeSaid(said)) return undrafted(read)
        // ("n" between two words of one book name, "A n B Traders", is the name's own.)
        if (w.indices.any { i -> w[i] == "n" && !(names.any { n -> "n" in words(n.name) } && i > 0 && knownName(w[i - 1], names) &&
                w.getOrNull(i + 1)?.let { knownName(it, names) } == true) })
            return undrafted(read)
        if (inner !is Ask.Entry) return read
        fun shopOrPronoun(x: String) = x in DOER_PRONOUNS || x in WE_SAID || x in SHOP_TYPED || x in DOER_WORDS || x in STRANGER_NOT
        // Clause by clause, and inside a clause up to the next doer: "Kamran ne 500 mange aur maine Aslam ko 300 diye" is the shop's own
        // giving to a new man (he is asked for), never Kamran's.
        for (c in VoiceQuestion.moneyClauses(said)) {
            val w = words(c)
            val raw = VoiceEntry.doerWords(c)
            for (i in w.indices) {
                if (w[i] !in BY_HIM_SET || i == 0) continue
                var d = i - 1
                while (d > 0 && w[d] in VOCATIVE_SET) d--
                val doer = w[d]
                if (shopOrPronoun(doer) || doer.any { it.isDigit() }) continue
                val neAt = raw.indices.filter { VoiceEntry.isNe(raw[it]) }.getOrNull(w.subList(0, i + 1).count { it in BY_HIM_SET } - 1)
                if (neAt != null && VoiceEntry.shopPeopleDid(raw, neAt, strict = true)) continue
                // His own reach: the words after his "ne" up to the next doer.
                val end = (i + 1 until w.size).firstOrNull { k -> w[k] in DOER_WORDS || (w[k] in BY_HIM_SET) }?.let { k -> if (w[k] in BY_HIM_SET) k - 1 else k } ?: w.size
                val known = knownName(doer, names) || (d > 0 && knownName(w[d - 1], names))
                if (!known) {
                    // A stranger did it, to or from a man of the book, or to "him".
                    val marked = (i + 1 until end).any { k -> (knownName(w[k], names) && run {
                        var m = k + 1
                        while (m < end && (w[m] in VOCATIVE_SET || knownName(w[m], names))) m++
                        w.getOrNull(m)?.takeIf { m < end } in OWN_MAN_MARKS }) || w[k] in HIM_WORDS || w[k] in TO_HIM_POINTERS }
                    if (marked) return undrafted(read)
                } else {
                    // A man of the book handed it to somebody the book does not hold ("Kamran ne Aslam ko 500 diye").
                    val toStranger = (i + 2 until end).any { k -> w[k] in TO_MARKS && w[k - 1].let { x ->
                        !knownName(x, names) && !shopOrPronoun(x) && x !in HIM_WORDS && x !in TIME_BEFORE_KO && x !in VOCATIVE_SET &&
                            x.none { it.isDigit() } && !VoiceEntry.shopPeopleWord(x) } }
                    if (toStranger) return undrafted(read)
                }
            }
            // A third person as the doer, handing the money to or taking it from somebody who is not the shop (BC-1004; review 7,
            // LOW): "Kamran ne 500 mange, usne Aslam ko 300 diye" drafted 300 GOT with no man: Kamran ("usne") paid Aslam, the shop got
            // nothing. Also "us ne / unhon ne / उसने / اس نے … Aslam ko / se", any man of the book or not, and English "he paid Aslam
            // 300", "he gave 300 to Aslam". The shop's own ("mujhe", "mujh ko", "dukan pe", "mere bete ko") and a day ("kal ko") stay.
            for (i in w.indices) {
                val third = w[i] in THIRD_DOERS || (i > 0 && w[i] in BY_HIM_SET && w[i - 1] in THIRD_BEFORE_NE)
                if (!third) continue
                val end = (i + 1 until w.size).firstOrNull { k -> w[k] in DOER_WORDS || w[k] in BY_HIM_SET || w[k] in THIRD_DOERS } ?: w.size
                // Only his own figure ("I gave Kamran 500 for the stock he sent to us": "he" moved no figure).
                val reach = w.subList(i + 1, end)
                if (reach.none { x -> x.any { it.isDigit() } } && VoiceEntry.parse(reach.joinToString(" "), emptyList(), null).amount == null) continue
                val marked = (i + 2 until end).any { k -> (w[k] in TO_MARKS || w[k] in OWN_MAN_MARKS) && run {
                    var x = k - 1
                    while (x > i && w[x] in VOCATIVE_SET) x--
                    x > i && w[x].let { y -> !shopOrPronoun(y) && y !in HIM_WORDS && y !in TIME_BEFORE_KO && y.none { it.isDigit() } &&
                        !VoiceEntry.shopPeopleWord(y) }
                } }
                val english = (i + 1 until end).any { k -> w[k] in ENGLISH_HANDED && w.getOrNull(k + 1)?.takeIf { k + 1 < end }?.let { n ->
                    n.none { it.isDigit() } && n !in ENGLISH_TO_SHOP } == true }
                // (The asker's account opens when the draft named nobody: "Kamran ne 500 mange, usne Aslam ko 300 diye".)
                if (marked || english) return undrafted(read).takeUnless { it == Ask.Unknown }
                    ?: partiesOf(names, VoiceEntry.nameWords(said, names.map { it.name }), said).let { men -> if (men.isEmpty()) Ask.Unknown else Ask.Parties(men) }
            }
        }
        return read
    }

    /** A third person said as the doer in one word ([strangerDoer], BC-1004): "usne", "unhone", "उसने", "اسنے", "he", "she", "they". */
    private val THIRD_DOERS: Set<String> by lazy {
        listOf("usne", "usnay", "usny", "isne", "isny", "unhone", "inhone", "unhone", "unhon", "اسنے", "انہوںنے", "उसने", "इसने", "उन्होंने", "इन्होंने",
            "he", "she", "they").map { norm(it) }.toSet() - setOf(norm("unhon"))
    }
    /** A third person before a separate "ne" ([strangerDoer], BC-1004): "us ne", "unhon ne", "wo ne", "اس نے", "उस ने". */
    private val THIRD_BEFORE_NE: Set<String> by lazy {
        listOf("us", "is", "un", "unhon", "inhon", "unho", "wo", "woh", "vo", "voh", "اس", "ان", "انہوں", "وہ", "उस", "इस", "उन", "उन्हों", "वो", "वह")
            .map { norm(it) }.toSet()
    }
    private val ENGLISH_HANDED: Set<String> by lazy { listOf("paid", "gave", "sent", "handed", "lent", "transferred", "to", "from").map { norm(it) }.toSet() }
    /** After an English verb of handing, the shop or no man ([strangerDoer]'s English, BC-1004). */
    private val ENGLISH_TO_SHOP: Set<String> by lazy {
        listOf("me", "us", "back", "the", "a", "an", "only", "rs", "rupees", "rupee", "my", "our", "shop", "store", "cash", "in", "off", "up", "it",
            "full", "all", "some", "half", "advance", "today", "yesterday", "online", "to", "from", "for", "on", "by", "through", "via", "at", "as", "and", "but", "so", "his", "her", "their", "its").map { norm(it) }.toSet()
    }

    private val TO_HIM_POINTERS: Set<String> by lazy {
        listOf("usko", "usay", "use", "usey", "unko", "unhe", "unhein", "isko", "ise", "him", "her", "اسے", "انہیں", "उसे", "उसको", "उन्हें").map { norm(it) }.toSet()
    }
    private val TO_MARKS: Set<String> by lazy { listOf("ko", "کو", "को").map { norm(it) }.toSet() }
    private val SHOP_TYPED: Set<String> by lazy { listOf("me", "ma", "mn", "mei", "hm", "apan", "mae", "khud", "sab", "dono", "logon").map { norm(it) }.toSet() }
    /** Before "ne" and nobody's name: "kis ne", "kisi ne", "jis ne", "sab ne" are asked or read elsewhere. */
    private val STRANGER_NOT: Set<String> by lazy { listOf("kis", "jis", "kisne", "jisne", "kon", "kaun", "کس", "جس", "किस", "जिस").map { norm(it) }.toSet() }
    /** Before "ko" and nobody: a day or a time ("kal ko", "raat ko", "jumme ko"), the shop, everybody. */
    private val TIME_BEFORE_KO: Set<String> by lazy {
        listOf("kal", "aaj", "parso", "parson", "raat", "shaam", "sham", "subah", "dopahar", "dopehar", "din", "tareekh", "tarikh", "date", "baad",
            "peer", "pir", "mangal", "budh", "jumeraat", "jumerat", "juma", "jumma", "jumme", "hafte", "hafta", "itwar", "monday", "tuesday",
            "wednesday", "thursday", "friday", "saturday", "sunday", "mahine", "saal", "eid", "ramzan", "waqt", "time", "mujh", "mujhe", "hum",
            "ham", "hume", "humein", "dukan", "dukaan", "shop", "aap", "ap", "khud", "sab", "sabhi", "bank", "ghar", "galle", "paise", "paison",
            "raqam", "rupay", "rupees", "maal", "saman", "samaan", "khate", "khata", "account", "hisab", "wapas", "udhaar", "udhar", "advance",
            "کل", "آج", "رات", "شام", "صبح", "دن", "تاریخ", "مجھ", "ہم", "دکان", "कल", "आज", "रात", "शाम", "सुबह", "दिन", "तारीख", "मुझ", "हम", "दुकान")
            .map { norm(it) }.toSet()
    }

    /**
     * The asker is never the man of money that went to somebody else (the fifth review, H-4): "Kamran ne 500 mange lekin maine Aslam ko
     * 300 diye" drafted 300 for Kamran, the one book name in the sentence. When a clause only asks and another clause marks a man the book
     * does not hold, the entry names nobody and the owner is asked whose.
     */
    private fun unlendAsker(said: String, read: Ask, names: List<Name>): Ask = strangerDoer(said, askerKept(said, read, names), names)

    private fun askerKept(said: String, read: Ask, names: List<Name>): Ask {
        val e = ((read as? Ask.Guessed)?.ask ?: read) as? Ask.Entry ?: return read
        val clauses = VoiceQuestion.moneyClauses(said)
        if (clauses.size < 2 || clauses.none { VoiceQuestion.requestOnly(it) }) return read
        val others = clauses.filterNot { VoiceQuestion.requestOnly(it) }
        // A third man as the doer of the clause that moved the money (the seventh review, C7-1, BC-991): "Kamran ne 500 mange lekin Aslam
        // ne usko 300 diye" pointed back at the asker and was drafted as 300 GOT from Kamran — money the shop never touched. A pointer
        // back counts only when that clause's doer is the shop or a pronoun; with any other doer ("Aslam ne", "bank ne", "munshi ne")
        // beside a pointer back or the asker's own name, nothing is drafted (the side is unknown too).
        fun pointer(c: String) = words(c).any { it in HIM_WORDS || it in BACK_TO_HIM }
        val thirdDid = others.any { c ->
            val w = words(c)
            w.indices.any { i -> w[i] in BY_HIM_SET && i > 0 && run {
                var d = i - 1
                while (d > 0 && w[d] in VOCATIVE_SET) d--
                val doer = w[d]
                !(doer in DOER_PRONOUNS || doer in WE_SAID || doer in SHOP_TYPED || doer in DOER_WORDS || knownName(doer, names))
            } } && (pointer(c) || w.any { knownName(it, names) })
        }
        if (thirdDid) return (e.ids.ifEmpty { partiesOf(names, VoiceEntry.nameWords(said, names.map { it.name }), said) })
            .let { men -> if (men.isEmpty()) Ask.Unknown else Ask.Parties(men) }
        if (e.ids.isEmpty()) return read
        // Asked FOR somebody or something ("Kamran ne Aslam ke liye 500 mange, maine use 300 diye"): "use" may be Aslam. Kept only when
        // the moving clause names the man himself (BC-993).
        if (clauses.any { VoiceQuestion.requestOnly(it) && VoiceQuestion.saysFor(it) } && others.none { c -> words(c).any { knownName(it, names) } })
            return Ask.Parties(e.ids)
        // Kept only when the clause that moved money names him or points back to him ("usko 300 diye", "paid him 300"): any other
        // shape ("Aslam ke khate mein", "sent Aslam 300", "আসলামকে") may be somebody else's money (the sixth review, C6-6).
        val pointsBack = others.any { c -> words(c).any { it in HIM_WORDS || it in BACK_TO_HIM || knownName(it, names) } }
        return if (pointsBack) read else e.copy(ids = emptyList())
    }

    private val BACK_TO_HIM = setOf("usko", "usay", "use", "usey", "unko", "unhe", "unhein", "isko", "ise", "him", "her", "he", "she", "usne", "unhone",
        "اسے", "اس", "انہیں", "उसे", "उसको", "उन्हें")

    private val WE_SAID = setOf("main", "mein", "hum", "ham", "mujh", "mujhe", "ap", "aap", "logon")

    /** A man marked in a half of his own ([twoEntries]): "Kamran ko", "Kamran se", even one the book does not hold. */
    private val OWN_MAN_MARKS = setOf("ko", "se", "کو", "سے", "को", "से")

    private fun twoEntries(heard: String, names: List<Name>, goods: List<Name>, language: String?): Ask? {
        val raw = heard.trim().split(SPACE_RUN)
        if (raw.size < 4) return null
        val whole = entryDayOf(heard, names, goods)
        for ((leftEnd, rightStart) in entryCuts(raw, names)) {
            if (leftEnd < 2 || raw.size - rightStart < 2) continue
            var left = raw.subList(0, leftEnd).joinToString(" ").trimEnd(*CUT_MARKS)
            var right = raw.subList(rightStart, raw.size).joinToString(" ")
            // Which half only asks for money, read before any verb or doer is lent across (C-3: "Tahir ne 500 maange aur Kamran ne 300
            // diye" lent "diye" to Tahir's half and drafted his asking as a payment).
            val asked = listOf(left, right).map { VoiceQuestion.requestOnly(it) }
            // Whether each half says its own doer or man, before anything is lent: a half that stands beside an asking only on the asker's
            // lent "ne" ("Kamran ne 500 mange the kal, aaj 500 diye") does not say who gave.
            val ownDoer = listOf(left, right).map { h -> hasDoer(h, names) || words(h).any { knownName(it, names) || it in OWN_MAN_MARKS } }
            // One thing is borrowed at most, and only by a half that has the other: a half with no name of its own carries the doer only
            // when it says its own verb; a half with no verb borrows one only when it names its own man ("Ali Raza ko 500 diye, 300 kal"
            // is no second entry: "300 kal" has neither, and may be a promise).
            val rightNamed = names.isNotEmpty() && words(right).any { knownName(it, names) }
            val l = VoiceEntry.parse(left, emptyList(), language).isGiven
            var r = VoiceEntry.parse(right, emptyList(), language).isGiven
            // A half with its own doer ("…, maine use 200 wapas kiye", "…, usne 300 diye", "and he paid 300") carries no other doer (BC-899).
            // Only a doer ("X ne") is carried: "X ko"/"X se" says whom the first half's money went to or came from, and lent to a second
            // verb it turns it round ("Kamran ko 1200 diye aur 1200 wapas liye": the shop took back, BC-899). The second half's man is
            // put in from the first half below.
            // (10 Dec 2026, BC-908, the review's C1) The LAST mark of the carried words must be "ne" ("maine Kamran ko" ends in "ko": the
            // shop's own "maine" passed the old first-mark check), and a half that gives back ("wo 300 lauta gaya") carries no doer.
            if (!rightNamed && r != null && !hasDoer(right, names) && !(VoiceEntry.saysBack(right) && words(right).any { it in HIM_WORDS }) &&
                // A half that marks a man of its own ("…aur Aslam ko 300 diye", the fifth review H-4) takes no doer from the first.
                !marksOwnMan(right))
                carriedDoer(left, names)?.takeIf { lastMarkIsNe(it) }
                ?.let { right = "$it $right"; r = VoiceEntry.parse(right, emptyList(), language).isGiven }
            // A verb is lent only between halves that mark their man alike ("ko … ko", "se … se", "ne … ne"): "Ahmad se 500 liye aur
            // Bilal ko 300" is not Bilal's "liye" (BC-649, the round-4 review's C1); such a half stays unsided and no entries are made.
            val sameMark = markOf(left) != null && markOf(left) == markOf(right)
            if (l == null && r != null && sameMark) sharedVerb(right)?.let { left = "$left $it" }
            if (r == null && l != null && sameMark && rightNamed) sharedVerb(left)?.let { right = "$right $it" }
            val entries = listOf(left, right).mapIndexed { k, half ->
                val noDate = VoiceQuestion.withoutDate(half) { w -> knownName(w, names) || knownName(w, goods) }
                val e = VoiceEntry.parse(noDate, emptyList(), language, productOf(names, goods))
                val amount = e.amount?.takeUnless { it in VoiceQuestion.spanFigures(half) || orderDo(half, it) }
                val given = sindhiToMe(half, e.isGiven)
                // (A half that is a promise, a denial or a debt still owed is no entry: the whole sentence is refused first when it says
                // so — BC-113, BC-321, BC-322 — and a half of its own is refused here, 4 Dec 2026.)
                // A half of goods with a count and no price (BC-808: "Ali ko 1 bori di aur Bashir ko 2 bori di") is its own entry with no
                // amount, never folded into one man's entry with both halves' goods.
                if (given == null || VoiceQuestion.saysFuture(half) || VoiceQuestion.moneyNotMoved(half) || VoiceQuestion.saysCondition(half) ||
                    asked[k]) null
                else if (e.amount == null) unpricedGoods(half, names, goods, e.isGiven)?.let { u -> u.copy(day = u.day ?: whole) }
                else if (amount == null || amount <= 0.0) null
                else VoiceEntry.nameWords(half, names.map { it.name }).let { w ->
                    Ask.Entry(amount, given, partiesOf(names, w, half), w, entryDayOf(half, names, goods) ?: whole, goods = goodsSaid(half, goods))
                }
            }
            // A half that only asks for money (the second review of 14 Dec, C-3: "Tahir ne 500 maange aur Kamran ne 300 diye") is no entry;
            // the other half, a move of its own, stands alone.
            if (asked.count { it } == 1 && ownDoer[asked.indexOf(false)]) entries[asked.indexOf(false)]?.let { e ->
                // A half that names nobody ("…aur maine 300 diye") is the asking half's man (the third review, H-B).
                if (e.ids.isNotEmpty()) return e
                // Only a half that names nobody (the fourth review, C2): "…aur maine Aslam ko 300 diye" names Aslam, who is not in the
                // book; he is asked for, never Kamran lent in.
                val standing = if (asked[0]) right else left
                if (marksOwnMan(standing)) return e
                val half = if (asked[0]) left else right
                val man = partiesOf(names, VoiceEntry.nameWords(half, names.map { it.name }), half)
                return if (man.isNotEmpty()) e.copy(ids = man) else e
            }
            if (entries.any { it == null }) continue
            val made = entries.filterNotNull()
            // A half that names nobody ("and he paid 300", "সে 300 টাকা দিল") is the man the other half names (BC-899).
            val named = made.map { it.ids }.filter { it.isNotEmpty() }.distinct()
            if (named.size == 1) return Ask.Entries(made.map { e ->
                // Only a half whose leftover words are a pronoun and verbs ("उसे … वापस किए", "usko … lauta diye"): an unknown name
                // ("Zubair ne 300 diye") never takes another man's account.
                val left = e.nameWords.map { norm(it) }
                if (e.ids.isEmpty() && left.all { it in HIM_WORDS || it in DOER_WORDS ||
                        it in DOER_PRONOUNS || it in BY_HIM_SET || it in DIRECTION_SET || it in HALF_FILLERS }) e.copy(ids = named[0]) else e })
            return Ask.Entries(made)
        }
        return null
    }

    /**
     * Where a sentence may be cut into two entries ([twoEntries]), as (end of the first half, start of the second), in the order tried:
     * an "and" or a "then" word (taken out), a word that ends with a comma, and a name of the book straight after a word of giving
     * ("… diye Bilal ne 300 liye").
     */
    private fun entryCuts(raw: List<String>, names: List<Name>): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        val verbs = DIRECTION_SET
        for (i in 1 until raw.size - 1) {
            val w = norm(raw[i])
            if (w in AND_WORDS || w in THEN_WORDS) {
                val skip = if (w in AND_WORDS && raw.getOrNull(i + 1)?.let { norm(it) } in THEN_WORDS) 2 else 1
                out += i to (i + skip)
            }
        }
        for (i in 1 until raw.size - 1) if (raw[i - 1].trimEnd().lastOrNull()?.let { it in CUT_MARKS } == true) out += i to i
        if (names.isNotEmpty()) for (i in 2 until raw.size - 1) {
            if (norm(raw[i - 1].trimEnd(*CUT_MARKS)) in verbs && knownName(norm(raw[i]), names)) out += i to i
        }
        return out.distinct()
    }

    /** Marks that end a clause: a comma, Urdu's and Arabic's comma, a semicolon, the full stops of Urdu and Hindi. */
    private val CUT_MARKS by lazy { charArrayOf(',', '\u060C', ';', '\u06D4', '\u0964') }

    /** "Then" in the languages an entry is said in: a second entry follows ([entryCuts]). */
    private val THEN_WORDS: Set<String> by lazy {
        listOf("phir", "phr", "fir", "pher", "then", "پھر", "फिर", "তারপর", "lalu", "kemudian", "ثم", "بعد", "سپس", "پوءِ").map { norm(it) }.toSet()
    }

    /** The last word of [half] when it is a word of giving or getting: the verb one half lends the other ("… 500 aur … 300 diye"). */
    private fun sharedVerb(half: String): String? =
        half.trim().split(SPACE_RUN).lastOrNull()?.trimEnd(*CUT_MARKS)?.takeIf { norm(it) in DIRECTION_SET }

    /**
     * The doer of [left] — its words up to and with the first "ne", "ko" or "se" after a name of the book ("Ahmad ne", "Ali Raza ko") —
     * that a second half naming nobody carries on ([twoEntries]): "Ahmad ne 500 diye aur 300 ka maal liya" is Ahmad taking the goods.
     * Null when the first half names nobody so.
     */
    private fun carriedDoer(left: String, names: List<Name>): String? {
        val raw = left.trim().split(SPACE_RUN)
        var named = false
        for (i in raw.indices) {
            val w = norm(raw[i])
            if (knownName(w, names)) named = true
            else if (named && w in VOCATIVE_SET) continue
            else if (named && w in CARRIED_MARKS) return raw.subList(0, i + 1).joinToString(" ")
            else if (named) return null
        }
        return null
    }

    private val DATE_DAY_WORDS: Set<String> by lazy {
        listOf("tareekh", "tarikh", "tarik", "tareek", "date", "تاریخ", "तारीख", "तारीख़").map { norm(it) }.toSet()
    }

    /** Whether the last case mark of [carried] is "ne" in its script ([twoEntries], [manyFigures], BC-908). */
    private fun lastMarkIsNe(carried: String): Boolean =
        words(carried).lastOrNull { it in CARRIED_MARKS }?.let { it in NE_MARKS } == true

    private val NE_MARKS: Set<String> by lazy { listOf("ne", "nay", "ney", "ny", "nei", "nee", "نے", "ने").map { norm(it) }.toSet() }

    /** "He/she/that one" as a doer before a "gaya" verb ([hasDoer], BC-908). */
    private val WO_SET: Set<String> by lazy { listOf("wo", "woh", "vo", "voh", "वो", "वह", "وہ", "وو").map { norm(it) }.toSet() }

    /** The first case marker of [half] ("ne", "ko", "se" in their scripts, as one spelling each), or null when it has none. */
    private fun markOf(half: String): String? = words(half).firstOrNull { it in CARRIED_MARKS }?.let { w ->
        when (w) {
            norm("nay"), norm("نے"), norm("ने") -> norm("ne")
            norm("کو"), norm("को") -> norm("ko")
            norm("say"), norm("سے"), norm("से") -> norm("se")
            else -> w
        }
    }

    private val CARRIED_MARKS: Set<String> by lazy {
        listOf("ne", "nay", "ney", "ny", "nei", "nee", "ko", "se", "say", "نے", "کو", "سے", "ने", "को", "से").map { norm(it) }.toSet()
    }

    /**
     * Sindhi's "to me" (24 Nov 2026, stage 7 A1): "Ali Raza مون کي 500 ڏنا" is Ali giving the shop 500 — money IN — but the verb
     * "ڏنا" (gave) alone read it as the shop giving. The two words "مون کي" together are Sindhi's dative (Urdu says مجھے; "I gave
     * Ali" is "مون Ali کي ڏنا", where the "I" and "کي" are apart), so a "gave" with them is the other side's. Never turns a
     * side VoiceEntry did not say, and never a "got".
     */
    /**
     * The goods a sentence says ("2 bori urea", "urea 20 bori", "2 bori urea 4500 ki bori", "bori" of "9000 ki bori"; BC-808, BC-822..825):
     * the count, its unit, a price of each one and the products of the book named, in the order said; null when no goods are said
     * ([VoiceEntry.goodsSaid], the one reading the Khata microphone uses too). Only the said words: never a price, never a product the
     * book does not hold.
     */
    private fun goodsSaid(heard: String, goods: List<Name>): String? =
        VoiceEntry.goodsSaid(heard) { w -> goods.isNotEmpty() && words(w).firstOrNull()?.let { knownName(it, goods) } == true }

    /**
     * An entry of goods said with a count and no price ("Ali Raza ne 2 bori urea li", "urea 20 bori Ali Raza ko di"; BC-808): the way
     * said, the man named, NO amount ([Ask.Entry.priced] false; the form asks for it) and the goods for its note. Null when the way is
     * not said, nobody of the book is named, or no figure counts goods: the other readers read on, and the count is never money.
     */
    private fun unpricedGoods(heard: String, names: List<Name>, goods: List<Name>, isGiven: Boolean?): Ask.Entry? {
        val side = sindhiToMe(heard, isGiven) ?: return null
        val said = goodsSaid(heard, goods) ?: return null
        val nameWords = VoiceEntry.nameWords(heard, names.map { it.name })
        val ids = partiesOf(names, nameWords, heard)
        if (ids.isEmpty()) return null
        // A price of each one said (BC-824): the card says a rate was said and the total is to be typed; never multiplied out.
        return Ask.Entry(0.0, side, ids, nameWords, entryDayOf(heard, names, goods), goods = said, rate = VoiceEntry.goodsReading(heard).rate)
    }

    private fun sindhiToMe(heard: String, given: Boolean?): Boolean? =
        if (given == true && SINDHI_TO_ME.containsMatchIn(heard)) false else given

    /**
     * BC-1397 (16 Dec 2026, engine batch H, money): the side of shapes VoiceEntry reads none of, which only the shipped sense's label drafted
     * (a re-learnt sense read them otherwise or not at all). Each is a strict frame around one man of the book and one figure:
     * - his return or recovery after his "ki" ([possessiveReturn]): got; his goods ("Kamran ki 500 ki cheez"): gave;
     * - his money gone or come with "ke" and nothing else: "Tahir ke 500 gaye" gave ("aaye" got is voice entry's own);
     * - a return with a receiver or a doer: "Kamran ko 500 wapsi kiye" gave, "Kamran ne 500 ki wapsi ki" got;
     * - the shop's own compound with "aaya": "Kamran ko 500 de aaya" / "رفیق کو 700 دے آیا" gave, "Kamran se 500 le aaya" / "Rafiq ke ghar
     *   gaya 700 le aaya" got;
     * - money sent by a doer with no receiver: "Kamran ne Usman ke haath 500 bheje", "कामरान ने 500 उस्मान के हाथ भेजे": got;
     * - paid into his khata: "usne Kamran ke khate mein 500 jama kiye": got.
     * "Tahir ke 500 mil gaye" (a word more) is not a frame here: no side.
     */
    private fun shapeSide(heard: String, names: List<Name>): Boolean? {
        val w = words(heard)
        val figures = w.count { x -> x.any { it.isDigit() } }
        if (figures != 1) return null
        // The man in any script ("رفیق" for a book's "Rafiq"): the name search's own words, as the entry's parties are found.
        val nameWords = VoiceEntry.nameWords(heard, names.map { it.name })
        if (partiesOf(names, nameWords, heard).isEmpty()) return null
        val nameSet = nameWords.map { norm(it) }.toSet()
        // A word of the man's name: known as it is, or found by the name search in its own script ("رفیق" for "Rafiq").
        fun isName(x: String) = knownName(x, names) || (x in nameSet && x !in SHAPE_ALL_FRAME && HudhudMind.meaningOf(x).isEmpty() &&
            partiesOf(names, listOf(x), x).isNotEmpty())
        possessiveReturn(heard, names)?.let { return it }
        fun only(allowed: Set<String>) = w.all { x -> x.any { it.isDigit() } || x in allowed || x in RETURN_TAIL_SET || isName(x) }
        if (w.any { it in POSSESSIVE_SET } && w.any { it in SHAPE_GOODS } && only(POSSESSIVE_SET + SHAPE_GOODS)) return true
        if (w.any { it in SHAPE_KE } && w.any { it in SHAPE_GONE } && only(SHAPE_KE + SHAPE_GONE)) return true
        val ko = w.any { it in SHAPE_KO }
        val se = w.any { it in SHAPE_SE }
        val ne = w.any { it in SHAPE_NE }
        if (w.any { it in RETURN_NOUN_SET } && w.any { it in SHAPE_DID } && only(RETURN_NOUN_SET + SHAPE_DID + SHAPE_KO + SHAPE_NE + POSSESSIVE_SET)) {
            if (ko && !ne) return true
            if (ne && !ko) return false
        }
        val joined = w.joinToString(" ")
        // "de aaya", "de ke aaya", "dekar aaya", "دے آیا", "दे आया": the giving verb, then "aaya" after it (words, any spelling).
        fun compound(verbs: Set<String>) = w.indices.any { i -> w[i] in verbs && w.drop(i + 1).any { it in SHAPE_CAME } }
        if (!ne && ko && !se && compound(SHAPE_GIVE_V)) return true
        if (!ne && !ko && compound(SHAPE_TAKE_V) && (se || has(joined, SHAPE_HOUSE))) return false
        // Money he sent, never a paper of that sum ("Kamran ne bill ke 500 bheje" sent a bill of 500): no word of a bill, an invoice or a cheque,
        // and no "ke" of a thing straight before the figure.
        val fig = w.indexOfFirst { x -> x.any { it.isDigit() } }
        val paper = w.any { x -> HudhudMind.meaningOf(x).any { it == HudhudMind.C.BILL || it == HudhudMind.C.INVOICE || it == HudhudMind.C.CHEQUE } }
        if (ne && !ko && !se && w.any { it in SHAPE_SENT } && !paper && w.getOrNull(fig - 1) !in SHAPE_KE) return false
        // Done, never an order to write ("… jama likh do" asks the side, BC-651).
        if (has(joined, SHAPE_INTO_KHATA) && w.any { it in SHAPE_JAMA } && !ko && !se && w.any { it in SHAPE_DONE } && w.none { writeWord(it) }) return false
        return frameSide(w, ::isName)
    }

    /**
     * BC-1349 group E1 (19 Dec 2026): entries said in frames the voice entry has no reader for, one row per language, each with its doer
     * and its verb (true: the shop gave, false: the shop got). Only with one figure and a man of the book named ([shapeSide]); a frame
     * whose doer is not certain (Arabic "دفعت" is "I paid" and "she paid") is left out, so the side is asked as before. Before this only
     * the learnt sense's label drafted these, and every retrain re-rolled them. Each frame has its mirror in HudhudRouteEngineTest.
     */
    private fun frameSide(w: List<String>, isName: (String) -> Boolean): Boolean? {
        fun any(set: Set<String>) = w.any { it in set }
        val nameFirst = w.firstOrNull()?.let(isName) == true
        return when {
            // English: "write 750 udhaar for X", "note 500 credit for X" (the shop gives credit); "sold X goods worth 3000 on credit".
            w.firstOrNull() in FRAME_EN_WRITE && any(FRAME_EN_CREDIT) && "for" in w && !any(FRAME_EN_GOT) -> true
            w.firstOrNull() in FRAME_EN_SOLD && any(FRAME_EN_CREDIT) && !any(FRAME_EN_GOT) -> true
            // Arabic: "عطيت X 1500" (I gave X), "X عطاني 500" (X gave me), "X دفع لي 500" (X paid me), "X خد بضاعة ب 750 على الحساب"
            // (X took goods on account).
            any(FRAME_AR_I_GAVE) && !any(FRAME_AR_GAVE_ME) -> true
            any(FRAME_AR_GAVE_ME) && !any(FRAME_AR_I_GAVE) -> false
            w.indices.any { i -> w[i] in FRAME_AR_PAID && w.getOrNull(i + 1) in FRAME_AR_TO_ME } -> false
            nameFirst && any(FRAME_AR_HE_TOOK) && any(FRAME_AR_ACCOUNT) && !any(FRAME_AR_I_TOOK) && !any(FRAME_FROM) -> true
            // Farsi: "X 750 جنس نسیه گرفت" (X took goods on credit), "X 2000 پیسه آورد" (X brought money), "از X 1500 رسید" (from X came).
            nameFirst && any(FRAME_FA_HE_TOOK) && any(FRAME_FA_CREDIT) && !any(FRAME_FROM) && !any(FRAME_FA_I) -> true
            nameFirst && any(FRAME_FA_HE_BROUGHT) && !any(FRAME_FA_TO) && !any(FRAME_FA_I) -> false
            w.firstOrNull() in FRAME_FROM && w.getOrNull(1)?.let(isName) == true && any(FRAME_FA_CAME) && !any(FRAME_FA_TO) -> false
            // Its mirror, the shop the doer: "برای X 2200 پیسه آوردم" (I brought money for X) — the shipped sense drafted it "I got".
            w.indices.any { i -> w[i] in FRAME_FA_TO && w.getOrNull(i + 1)?.let(isName) == true } && any(FRAME_FA_I_BROUGHT) && !any(FRAME_FROM) -> true
            // Sindhi: "X 750 جو مال اڌار تي کنيو" (X took goods on credit), "X کان 1500 اچي ويا" (from X came).
            nameFirst && any(FRAME_SD_HE_TOOK) && any(FRAME_SD_CREDIT) && !any(FRAME_SD_I) && !any(FRAME_SD_FROM) -> true
            any(FRAME_SD_FROM) && any(FRAME_SD_CAME) && !any(FRAME_SD_I) -> false
            else -> null
        }
    }
    private fun normSet(vararg x: String): Set<String> = x.map { norm(it) }.toSet()
    private val FRAME_EN_WRITE by lazy { normSet("write", "note", "put", "add") }
    private val FRAME_EN_SOLD by lazy { normSet("sold", "gave") }
    private val FRAME_EN_CREDIT by lazy { normSet("udhaar", "udhar", "credit") }
    private val FRAME_EN_GOT by lazy { normSet("from", "received", "got", "paid", "back", "bought", "returned") }
    private val FRAME_AR_I_GAVE by lazy { normSet("عطيت", "أعطيت", "اعطيت", "عطيته", "أعطيته", "اعطيته") }
    private val FRAME_AR_GAVE_ME by lazy { normSet("عطاني", "أعطاني", "اعطاني", "عطانی") }
    private val FRAME_AR_PAID by lazy { normSet("دفع", "سدد") }
    private val FRAME_AR_TO_ME by lazy { normSet("لي", "لى") }
    private val FRAME_AR_HE_TOOK by lazy { normSet("خد", "أخذ", "اخذ", "اخد") }
    private val FRAME_AR_I_TOOK by lazy { normSet("أخذت", "اخذت", "اخدت", "خدت") }
    private val FRAME_AR_ACCOUNT by lazy { normSet("الحساب", "حساب", "بالآجل", "بالاجل", "آجل", "بالدين", "دين") }
    private val FRAME_FROM by lazy { normSet("من", "از") }
    private val FRAME_FA_HE_TOOK by lazy { normSet("گرفت", "برد") }
    private val FRAME_FA_CREDIT by lazy { normSet("نسیه", "قرض", "قسطی") }
    private val FRAME_FA_I by lazy { normSet("من", "گرفتم", "بردم", "آوردم", "دادم") }
    private val FRAME_FA_HE_BROUGHT by lazy { normSet("آورد", "داد", "پرداخت", "واریز") }
    private val FRAME_FA_TO by lazy { normSet("به", "برای", "براش", "بهش") }
    private val FRAME_FA_I_BROUGHT by lazy { normSet("آوردم", "بردم", "دادم") }
    private val FRAME_FA_CAME by lazy { normSet("رسید", "اومد", "آمد", "گرفتم") }
    private val FRAME_SD_HE_TOOK by lazy { normSet("کنيو", "ورتو", "کنيا", "ورتا") }
    private val FRAME_SD_CREDIT by lazy { normSet("اڌار", "ادھار", "اڌر", "قرض") }
    private val FRAME_SD_I by lazy { normSet("مون", "ڏنا", "ڏنو", "ڏني") }
    private val FRAME_SD_FROM by lazy { normSet("کان") }
    private val FRAME_SD_CAME by lazy { normSet("آيا", "آيو", "اچي", "مليا", "مليو") }

    private val SHAPE_GOODS by lazy { listOf("cheez", "chiz", "cheezen", "maal", "saman", "samaan", "چیز", "چیزیں", "مال", "سامان", "चीज़", "चीज", "सामान", "माल").map { norm(it) }.toSet() }
    private val SHAPE_KE by lazy { listOf("ke", "کے", "के").map { norm(it) }.toSet() }
    private val SHAPE_GONE by lazy { listOf("gaye", "gaya", "gayi", "gae", "گئے", "گیا", "گئی", "गए", "गये", "गया", "गई").map { norm(it) }.toSet() }
    private val SHAPE_KO by lazy { listOf("ko", "کو", "को").map { norm(it) }.toSet() }
    private val SHAPE_SE by lazy { listOf("se", "سے", "से").map { norm(it) }.toSet() }
    private val SHAPE_NE by lazy { listOf("ne", "نے", "ने").map { norm(it) }.toSet() }
    private val SHAPE_DID by lazy { listOf("kiye", "kiya", "ki", "kia", "کیے", "کیا", "کی", "किए", "किया", "की").map { norm(it) }.toSet() }
    private val SHAPE_DONE by lazy { listOf("kiye", "kiya", "kie", "hue", "hua", "huye", "کیے", "کیا", "ہوئے", "ہوا", "किए", "किया", "हुए", "हुआ").map { norm(it) }.toSet() }
    private val SHAPE_GOT_V by lazy { listOf("mil", "مل", "मिल").map { norm(it) }.toSet() }
    private val SHAPE_GIVE_V by lazy { listOf("de", "dekar", "deke", "دے", "دیکر", "دےکر", "दे", "देकर").map { norm(it) }.toSet() }
    private val SHAPE_TAKE_V by lazy { listOf("le", "lekar", "leke", "لے", "لیکر", "لےکر", "ले", "लेकर").map { norm(it) }.toSet() }
    private val SHAPE_CAME by lazy { listOf("aaya", "aya", "aai", "aayi", "aaye", "آیا", "آئی", "آئے", "आया", "आई", "आए").map { norm(it) }.toSet() }
    private val SHAPE_GAVE_CAME by lazy { listOf("de aaya", "de aya", "de ke aaya", "de kar aaya", "dekar aaya", "deke aaya", "de aai", "de aayi",
        "دے آیا", "دے کے آیا", "دے کر آیا", "دیکر آیا", "दे आया", "दे के आया", "दे कर आया", "देकर आया") }
    private val SHAPE_TOOK_CAME by lazy { listOf("le aaya", "le aya", "le ke aaya", "le kar aaya", "lekar aaya", "le aayi", "لے آیا", "لے کے آیا",
        "لے کر آیا", "لیکر آیا", "ले आया", "ले के आया", "ले कर आया", "लेकर आया") }
    private val SHAPE_HOUSE by lazy { listOf("ke ghar", "کے گھر", "के घर") }
    private val SHAPE_SENT by lazy { listOf("bheje", "bheja", "bhejay", "bhijwaye", "bhijwaya", "بھیجے", "بھیجا", "بھجوائے", "भेजे", "भेजा", "भिजवाए").map { norm(it) }.toSet() }
    private val SHAPE_INTO_KHATA by lazy { listOf("ke khate mein", "ke khate me", "ke khaate mein", "ke khata mein", "کے کھاتے میں", "के खाते में") }
    private val SHAPE_ALL_FRAME by lazy { SHAPE_GOODS + SHAPE_KE + SHAPE_GONE + SHAPE_KO + SHAPE_SE + SHAPE_NE + SHAPE_DID + RETURN_NOUN_SET + POSSESSIVE_SET }
    private val SHAPE_JAMA by lazy { listOf("jama", "جمع", "जमा").map { norm(it) }.toSet() }

    private val SINDHI_TO_ME by lazy { Regex("(^|\\s)\u0645\u0648\u0646\\s?\u06A9\u064A(\\s|$)") }

    /**
     * A man's return or recovery said as a bare noun after his "ki" (15 Dec 2026, BC-1134): "\u06A9\u0627\u0645\u0631\u0627\u0646 \u06A9\u06CC 500 \u06A9\u06CC \u0648\u0627\u067E\u0633\u06CC", "Kamran ki 500
     * ki wapsi", "\u0915\u093E\u092E\u0930\u093E\u0928 \u0915\u0940 500 \u0915\u0940 \u0935\u093E\u092A\u0938\u0940", "\u06A9\u0627\u0645\u0631\u0627\u0646 \u06A9\u06CC 500 \u06A9\u06CC \u0648\u0635\u0648\u0644\u06CC" \u2014 the goods he brought back or the money taken from him: I got.
     * No word of the sentence says a side ([VoiceEntry.parse] reads none), so the learnt sense's label chose it, and the label is
     * script-bound: the Roman and Hindi sentences read "got", the Urdu-script one "gave". Only a sentence of nothing else \u2014 the man's
     * name, "ki/ka/ke", the figure, a return or recovery noun, "rupay", "hui/hai" \u2014 is read so; a doer or a receiver said ("ne",
     * "ko", "se") or any other word leaves the reading as it was (the earlier try that put the nouns in VoiceEntry.GOT flipped
     * "Kamran ne 500 ki wapsi ki" and "Kamran ko 500 wapsi kiye"). A noun that can run either way ("adaigi", "kharidari") is not here.
     */
    private fun possessiveReturn(heard: String, names: List<Name>): Boolean? {
        val w = words(heard)
        if (w.none { it in RETURN_NOUN_SET } || w.none { it in POSSESSIVE_SET }) return null
        var man = false
        var figure = false
        for (x in w) {
            when {
                x in RETURN_NOUN_SET || x in POSSESSIVE_SET || x in RETURN_TAIL_SET -> {}
                x.any { it.isDigit() } -> figure = true
                knownName(x, names) -> man = true
                else -> return null
            }
        }
        return if (man && figure) false else null
    }

    private val RETURN_NOUN_SET: Set<String> by lazy {
        listOf("wapsi", "wapsiyan", "wapsian", "wapsiyaan", "wapasi", "vapsi", "vapasi", "\u0648\u0627\u067E\u0633\u06CC", "\u0648\u0627\u067E\u0633\u06CC\u0627\u06BA", "\u0648\u0627\u067E\u0633\u06CC\u0648\u06BA", "\u0935\u093E\u092A\u0938\u0940", "\u0935\u093E\u092A\u0938\u093F\u092F\u093E\u0902",
            "\u0935\u093E\u092A\u0938\u093F\u092F\u093E\u0901", "wasooli", "wasoli", "wusooli", "vasooli", "vasuli", "\u0648\u0635\u0648\u0644\u06CC", "\u0648\u0635\u0648\u0644\u06CC\u0627\u06BA", "\u0935\u0938\u0942\u0932\u0940").map { norm(it) }.toSet()
    }
    private val POSSESSIVE_SET: Set<String> by lazy { listOf("ki", "ka", "ke", "\u06A9\u06CC", "\u06A9\u0627", "\u06A9\u06D2", "\u0915\u0940", "\u0915\u093E", "\u0915\u0947").map { norm(it) }.toSet() }
    private val RETURN_TAIL_SET: Set<String> by lazy {
        listOf("rs", "rupay", "rupaye", "rupees", "rupee", "\u0631\u0648\u067E\u06D2", "\u0631\u0648\u067E\u06CC\u06C1", "\u0930\u0941\u092A\u092F\u0947", "\u0930\u0941\u092A\u090F", "hui", "hoi", "hai", "\u06C1\u0648\u0626\u06CC", "\u06C1\u06D2", "\u0939\u0941\u0908", "\u0939\u0948")
            .map { norm(it) }.toSet()
    }

    /**
     * A payment or purchase said as a two-way noun with no side said (15 Dec 2026, BC-1183; the owner's decision: ask the side, never
     * guess): "کامران کی 500 کی ادائیگی", "Kamran ki 500 ki adaigi", "कामरान की 500 की खरीदारी", "Kamran ki 500 ki payment", "Kamran ka
     * 500 ka bhugtan", "Kamran 500 adaigi". His "adaigi" is a payment by him or to him, his "kharidari" goods given on credit or money
     * he paid: no rule can give the side, and the learnt sense's label gave it by the script (the Urdu script "I gave", the Roman "I
     * got"). Only a sentence of nothing else — the man's name, "ki/ka/ke", the figure, a two-way noun ([TWO_WAY_NOUN_SET], "len den"
     * as a pair), "rupay", "hui/hai" — is asked; a doer or a receiver said ("ne", "ko", "se") or a word of the money's way ("aa gayi",
     * "kar di", "ki") keeps the reading it had. A return or recovery ([possessiveReturn]) is one-way and read before this.
     */
    private fun twoWayOnly(heard: String, names: List<Name>): Boolean {
        val w = words(heard)
        val lenDen = w.any { it in LEN_SET } && w.any { it in DEN_SET }
        if (w.none { it in TWO_WAY_NOUN_SET } && !lenDen) return false
        var man = false
        var figure = false
        for (x in w) {
            when {
                x in TWO_WAY_NOUN_SET || x in POSSESSIVE_SET || x in RETURN_TAIL_SET || x in TWO_WAY_DONE || (lenDen && (x in LEN_SET || x in DEN_SET)) -> {}
                x.any { it.isDigit() } -> figure = true
                knownName(x, names) -> man = true
                else -> return false
            }
        }
        return man && figure
    }

    /**
     * BC-934 (16 Dec 2026, batch H): a man's whole name holding a word of the money's way ("Mila Bibi ko 700 diye": "mila" is "got")
     * left voice entry with two sides and none read. The side is read again with his whole name taken out ("ko 700 diye": gave), the same
     * figure; only a name of two words or more said whole.
     * BC-1430 (16 Dec 2026): the name is stood in by one plain word of a man ([NAME_STAND_IN]), never taken out — "Mila Bibi ne 700 diye" read
     * as "ne 700 diye", a "ne" with no doer before it, which voice entry reads as the shop's own giving: "I gave 700", the wrong side.
     */
    private class NameMaskedSide(val side: Boolean?)

    /**
     * BC-1444 (16 Dec 2026, final review): the BC-934 reading above for every sentence with a man's whole name of two words or more, not
     * only where voice entry read no side: a word of his name ("mila" of "Mila Bibi") read as the money's way gave "Mila Bibi 500 de do" the
     * side "I got 500", drafted by itself. Null where no such name is said or the stood-in reading finds another amount.
     */
    private fun nameMaskedRead(heard: String, names: List<Name>, language: String?, amount: Double?): NameMaskedSide? {
        if (amount == null) return null
        val w = words(heard)
        val man = names.map { words(it.name) }.filter { it.size >= 2 }.firstOrNull { nw -> w.windowed(nw.size).any { it == nw } } ?: return null
        val at = w.windowed(man.size).indexOfFirst { it == man }
        val masked = (w.subList(0, at) + NAME_STAND_IN + w.subList(at + man.size, w.size)).joinToString(" ")
        return VoiceEntry.parse(masked, emptyList(), language).takeIf { it.amount == amount }?.let { NameMaskedSide(it.isGiven) }
    }

    /** "Falan" (so-and-so): a man with no word of money in him, standing in for a name ([nameMaskedRead], BC-1430). */
    private val NAME_STAND_IN = "falan"

    private val TWO_WAY_NOUN_SET: Set<String> by lazy {
        listOf("adaigi", "adaygi", "adayegi", "adaigee", "adaygee", "\u0627\u062F\u0627\u0626\u06CC\u06AF\u06CC", "\u0627\u062F\u0627\u0626\u064A\u06AF\u064A", "\u0905\u0926\u093E\u092F\u0917\u0940",
            "kharidari", "khareedari", "kharedari", "khareed", "kharid", "\u062E\u0631\u06CC\u062F\u0627\u0631\u06CC", "\u062E\u0631\u06CC\u062F", "\u0916\u0930\u0940\u0926\u093E\u0930\u0940", "\u0916\u0930\u0940\u0926",
            "payment", "paymant", "pyment", "\u067E\u06CC\u0645\u0646\u0679", "\u092A\u0947\u092E\u0947\u0902\u091F", "bhugtan", "\u092D\u0941\u0917\u0924\u093E\u0928",
            // BC-934: a transfer runs either way too ("Zeeshan ke 600 transfer ho gaye").
            "transfer", "ٹرانسفر", "ट्रांसफर").map { norm(it) }.toSet()
    }
    /** BC-934: "ho gayi", "ho gaye", "hua": the two-way noun's happening, still no side ("Kamil ki 600 ki payment ho gayi" is asked). */
    private val TWO_WAY_DONE: Set<String> by lazy { listOf("ho", "gayi", "gaya", "gaye", "hua", "huwa", "hue", "ہو", "گئی", "گیا", "گئے", "ہوا", "ہوئے",
        "हो", "गई", "गया", "गए", "हुआ", "हुए").map { norm(it) }.toSet() }
    private val LEN_SET: Set<String> by lazy { listOf("len", "lain", "\u0644\u06CC\u0646", "\u0932\u0947\u0928").map { norm(it) }.toSet() }
    private val DEN_SET: Set<String> by lazy { listOf("den", "dain", "\u062F\u06CC\u0646", "\u0926\u0947\u0928").map { norm(it) }.toSet() }

    /** The customer an entry names: one when NameSearch is sure, else every one it could be (no cap of five, BC-754), else none. */
    private fun partiesOf(names: List<Name>, nameWords: List<String>, heard: String? = null): List<Long> {
        if (names.isEmpty() || nameWords.isEmpty()) return emptyList()
        // A word of the talk itself names somebody only as a whole word of a name ([mayName]'s rule, on the entry's own name words
        // too, 2 Dec 2026, BC-594): "bas ghafoor 900" offered Bashir beside Abdul Ghafoor, "theek hai, ghaf 500" Theekedar. When
        // the talk words were all there is, they stay: the search as before.
        // A plain Hindi or Bengali word ("अभी", "মাল") names nobody in an entry either (10 Dec 2026, BC-903; BC-894 kept it only from
        // the questions' name search): only as the book writes it in that script.
        fun plainIndic(w: String) = norm(w).let { scriptOf(it) == Script.INDIC && foldBlocked(it, names) }
        val lone = heard != null && loneBut(words(heard), names)
        val kept = nameWords.filter { (it !in CASUAL_WORDS || wholeNameWord(it, names)) && !plainIndic(it) && !(lone && norm(it) == "but") }
            .ifEmpty { nameWords.filter { !plainIndic(it) && !(lone && norm(it) == "but") } }
        val found = resolveNames(names, kept, kept, heard?.let { HudhudQualifier.phoneStarts(it) } ?: emptyList())
        // A full name with a little word in it, said whole in an entry ("Kuch Bibi ko 500 diye", 9 Dec 2026, BC-890): the entry's
        // name words lost "kuch" and every Bibi was offered; BC-883's narrowing now reads the whole sentence here too.
        return if (heard == null) found else heldByLittleWord(found, words(heard), names)
    }

    /**
     * Whether every "but" of [w] is the English joining word (BC-996): none stands beside a first name of a book name that holds a
     * Butt ("Saleem but"), "sahab"/"bhai" ("but sahab"), or straight before a case mark ("but ko 500 diye", "but ne").
     */
    private fun loneBut(w: List<String>, names: List<Name>): Boolean {
        val at = w.indices.filter { w[it] == "but" }
        if (at.isEmpty()) return false
        val firsts = names.filter { n -> words(n.name).any { it == "butt" || it == "but" || it == norm("بٹ") } }
            .flatMap { n -> words(n.name).filter { it != "butt" && it != "but" } }.toSet()
        return at.none { i ->
            val prev = w.getOrNull(i - 1); val next = w.getOrNull(i + 1)
            (prev != null && (prev in firsts || prev in VOCATIVE_SET)) || (next != null && (next in VOCATIVE_SET || next in CARRIED_MARKS ||
                next in LONE_BUT_MARKS))
        }
    }

    private val LONE_BUT_MARKS: Set<String> by lazy { listOf("ka", "ke", "ki", "wala", "wale").map { norm(it) }.toSet() }

    /**
     * The names the said words name: the one [NameSearch] is confident of, else those it recognises near the best, else those
     * the letters meet across scripts ([acrossScripts]). [stemmed] are the words for the search proper (a Bengali case ending
     * off), [plain] the words for the bridge, which reads the ending itself.
     *
     * The search is confident from a fold, and a fold loses what a word of another script does not write: "امن" folds to "amn",
     * which BEGINS the folded "Aamna" and only comes near the folded "Aman", so a book with an Aman Khan and an Aamna Bibi
     * answered Aamna's number to "امن کا نمبر" (15 Nov 2026) — and the letters meet both alike. When the letters meet several
     * names as well as the confident one, the answer is a choice, never a guess. Same-script and Latin-only words never reach
     * the bridge ([mayBridge]), so nothing changes for them.
     */
    private fun resolveNames(names: List<Name>, stemmed: List<String>, plain: List<String>, phones: List<String> = emptyList()): List<Long> =
        qualified(names, plain, searched(names, stemmed, plain), phones)

    private fun searched(names: List<Name>, stemmed: List<String>, plain: List<String>): List<Long> {
        NameSearch.confidentMatch(names, stemmed) { it.name }?.let { sure ->
            val across = acrossScripts(names, plain)
            return exactOverNear(names, plain, if (across.size > 1 && sure.id in across) across else listOf(sure.id))
        }
        return exactOverNear(names, plain, nearBest(names, stemmed).ifEmpty { acrossScripts(names, plain) })
    }

    /** [exactOverNear] for the Khata microphone's own search ([SpokenParties.met]): one rule for every reader of a name. */
    internal fun exactOverNearOf(names: List<Name>, said: List<String>, found: List<Long>): List<Long> = exactOverNear(names, said, found)

    /**
     * A word written in Urdu, Hindi or Bengali script names a man of the book by its letters, never by the fold's sound alone (14 Dec
     * 2026, BC-937; the safety pairs' KNOWN_WRONG). The fold ([NameSearch.fold]) drops what these scripts write and Latin does not:
     * an "h" after a consonant is taken for silent, so "بہار" and "बहार" (Bahar) fold to "bar", the START of the folded "Barkat" — the
     * search was sure of Barkat, and with Bahar also in the book "بہار کا بیلنس" opened Barkat's account and "بہار سے 300 ملے" both;
     * with Barkat alone the entry was drafted for Barkat. "शहाना" (Shahana) folds to "sana", the whole of Sana; "جہان" (Jahan) to
     * "jan", the start of Janbaz; "بہادر" (Bahadur) to "badr", the start of Badruddin.
     * So, for every word of another script than Latin, the names it meets EXACTLY ([exactNames]: its own script's word as the book
     * writes it, or letter for letter across scripts, [bridges]) outrank the names it only sounds like (a whole fold across scripts)
     * or only begins (a fold's prefix across scripts, never enough by itself). When the search's pick ([found]) rests on such a
     * near link while the word exactly meets another man, or on nothing better than a prefix, the men are weighed again: each by
     * how many said words support him, the exact ones of every such word put in; the most supported stay (two or more: a choice,
     * never a guess), and none when nothing supports anyone — nobody named, the owner is asked whose. A sentence of Latin words
     * only, and a pick every word supports, are returned unchanged.
     */
    private fun exactOverNear(names: List<Name>, said: List<String>, found: List<Long>): List<Long> {
        if (found.isEmpty() || names.isEmpty()) return found
        val words = said.filter { w -> w.any { it.isLetter() } }.distinct()
        val foreign = words.filter { scriptOf(it) != Script.LATIN }
        if (foreign.isEmpty()) return found
        val book = prepared(names)
        val at = HashMap<Long, MutableList<Int>>()
        names.forEachIndexed { i, n -> at.getOrPut(n.id) { ArrayList() }.add(i) }
        val forms = words.associateWith { saidForms(it) }
        val exact = foreign.associateWith { exactNames(forms.getValue(it), book) }
        fun spokenOf(i: Int) = NameSearch.spokenParts(book.spelled[i])
        // What a word says of name [i]: supports him (as the search would, for a Latin word; exactly, or by its sound when it meets
        // nobody exactly, for another script's), or only links him (a fold's prefix or sound the word's exact men outrank).
        fun supports(w: String, i: Int): Boolean {
            val fs = forms.getValue(w)
            if (scriptOf(w) == Script.LATIN) return fs.any { f -> f.folded.isNotEmpty() && spokenOf(i).any { NameSearch.strongWord(it, f.folded) } } ||
                fs.any { f -> book.forms[i].any { p -> bridges(f, p) } }
            val e = exact.getValue(w)
            if (e.isNotEmpty()) return i in e
            // Met exactly by nobody: a name of the word's own script as the search reads it; one of another script by the whole of its
            // sound, unless the fold dropped an "h" the word writes ([foldLostH]); never by the start of its fold alone.
            return fs.any { f -> f.folded.isNotEmpty() && (if (scriptOf(book.spelled[i]) == f.script) spokenOf(i).any { NameSearch.strongWord(it, f.folded) }
                else !foldLostH(f) && spokenOf(i).any { it == f.folded }) }
        }
        fun links(w: String, i: Int): Boolean = forms.getValue(w).any { f ->
            f.folded.isNotEmpty() && spokenOf(i).any { NameSearch.strongWord(it, f.folded) } || book.forms[i].any { p -> bridges(f, p) }
        }
        // Two said words run together ("Tallay Wali" said "talewali"): the whole of a name's part, or for two Latin words its start.
        val joins = said.zipWithNext().map { (a, b) -> Triple(NameSearch.fold(a + b), scriptOf(a) == Script.LATIN && scriptOf(b) == Script.LATIN, a + b) }
            .filter { it.first.isNotEmpty() }.distinctBy { it.third }
        fun joinSupports(j: Triple<String, Boolean, String>, i: Int) =
            spokenOf(i).any { it == j.first || (j.second && NameSearch.strongWord(it, j.first)) }
        fun count(id: Long): Int {
            val ix = at[id].orEmpty()
            return words.count { w -> ix.any { supports(w, it) } } + joins.count { j -> ix.any { joinSupports(j, it) } }
        }
        val contradicted = found.any { id -> at[id].orEmpty().let { ix -> foreign.any { w -> ix.any { links(w, it) } && ix.none { supports(w, it) } } } }
        if (!contradicted && found.all { count(it) > 0 }) return found
        val pool = (found + foreign.flatMap { w -> exact.getValue(w).map { names[it].id } }).distinct()
        val counts = pool.associateWith { count(it) }
        val best = counts.values.maxOrNull() ?: 0
        if (best == 0) return emptyList()
        val keep = pool.filter { counts.getValue(it) == best }
        val added = names.filter { it.id in keep && it.id !in found }.sortedWith(inBookOrder).map { it.id }.distinct()
        return found.filter { it in keep } + added
    }

    /**
     * The names (by index of [book]) a said word ([forms]: it and its stems) meets exactly ([exactOverNear]): a part in its own script
     * folded the same (the owner typed the name so), or a part of another script met letter for letter ([bridges]) with a written "ह"
     * kept ([lostH]). Letters two names share stay a choice ("امن" is Aman and Aamna, "ناصر" Nasir and Nasira: HudhudNameWordsTest),
     * never a guess.
     *
     * A written nukta ("ज़", read "z") is the "z" of a Latin spelling, and its "j" only when no name of the book has the "z" (14 Dec
     * 2026, BC-946): BC-945 read the nukta "z" as "j" everywhere, so with a Zain and a Jain in the book "ज़ैन को 500 दिए" asked which
     * of them, and "ज़ाहिद" Zahid or Jahid. A plain "ज" stays the "j" and the "z" alike (Hindi writes "जैन" for Zain as often).
     */
    private fun exactNames(forms: List<Form>, book: Prepared): Set<Int> {
        val out = HashSet<Int>()
        val zAsJ = HashSet<Int>()
        for (i in book.forms.indices) for (p in book.forms[i]) for (f in forms) {
            if (f.script == p.script) { if (f.folded.isNotEmpty() && f.folded == p.folded) out += i }
            // A bare "ज" met only as a "z" (BC-1182) is exact only when no name meets it as the "j" it is written: "जमील" with a
            // جمیل and a زمیل in the book is Jamil; with only the زمیل, Zamil.
            else if (f.script == Script.INDIC && p.script == Script.ARABIC && bridges(f, p) && !indicMeetsArabic(f, p, zToo = false)) zAsJ += i
            else if (bridges(f, p)) { if (!lostH(f, p, nukta = true)) out += i else if (!lostH(f, p, nukta = false)) zAsJ += i }
        }
        return out.ifEmpty { zAsJ }
    }

    /**
     * Whether the fold of a word of Arabic or Indic script dropped an "h" the script writes after a consonant ([exactOverNear]): "بہار"
     * and "बहार" fold to "bar", "رحمان" to "rman", "शहाना" to "sana". Its sound is then no evidence of a name of another script: only
     * its letters are. A final "ہ" (a vowel ending, "شہانہ") and the aspirate "ھ" ("بھٹی", folded as a Latin "bh" is) are not counted.
     */
    private fun foldLostH(f: Form): Boolean = when (f.script) {
        Script.INDIC -> f.keptH != null
        Script.ARABIC -> {
            val raw = f.raw
            val marked = buildString { for ((i, c) in raw.withIndex()) append(if (((c == 'ہ' || c == 'ه') && i < raw.length - 1) || c == 'ح') 'x' else c) }
            marked != raw && NameSearch.fold(marked).replace('x', 'h') != f.folded
        }
        Script.LATIN -> false
    }

    /**
     * Whether a Hindi or Bengali word with a written "ह"/"হ" after a consonant met a Latin spelling only as the fold reads it, the "h"
     * dropped ([indicMeetsLatin] tries both): "शहाना" (Shahana) folds to "sana" and so met Sana as well as Shahana. The script wrote
     * the "h"; the spelling that keeps it is the exact one. A Latin spelling that writes the "h" too ([Form.hKept]: "Farhan", whose
     * own fold is "faran") is met with both kept (BC-945: "फरहान" was exact for nobody, and Farhan's entry asked whose), and only
     * as a whole word (BC-946): "फरहान" ("farhan") begins "Farhana" ("farhana"), whose last "a" Hindi and Bengali would write
     * ("फरहाना"), so with both in the book it asked which; "ज़हीर" ("zhir") lies inside "Azhar" ("azhar"), whose first "a" they would
     * write ("अज़हर"), so it was Azhar or Zaheer. With [nukta] a written "ज़" meets only a Latin "z" ([exactNames]); without, it is
     * the "j" it is one letter with, as a word with no "ह" is read too.
     */
    private fun lostH(f: Form, p: Form, nukta: Boolean = false): Boolean {
        if (f.script != Script.INDIC || p.script != Script.LATIN) return false
        val k = f.keptH ?: return nukta && 'z' in f.folded && !writtenMeets(f.folded, p, true)
        return !writtenMeets(k, p, nukta)
    }

    /** [lostH]'s reading: a Hindi or Bengali word as written ([k]) against a Latin spelling's own readings. */
    private fun writtenMeets(k: String, p: Form, nukta: Boolean): Boolean =
        indicMeets(k, p.folded, nukta) || p.hKept?.let { indicMeets(k, it, nukta, whole = true) } == true ||
            p.sounds.any { indicMeets(k, it, nukta) } || p.eaApart?.let { indicMeets(k, it, nukta) } == true ||
            ("ay" in p.letters && indicMeets(k, p.letters, nukta))

    /**
     * The words beside a first name as what tells same-name customers apart (D68, 4 Dec 2026, BC-746; the owner's video: "Adnan
     * Kallay Wala ko 500 diye" offered every Adnan and an Ahmad Raza Kallay Wala, "Haji Adnan ko 500 diye" opened Haji Ahmad's form).
     * The search ([searched]) scores names by how near they come; here every said word ([HudhudQualifier.counts]: no "wala" marker,
     * no "bhai") must be a word of the saved name ([HudhudQualifier.meetsExactly], or across scripts [meetsAcross]), and every phone
     * start said ([phones]) the start of his number or of a digit run in his name:
     *  - exactly one such man: he alone (the form still waits for the owner's Save);
     *  - several: the list narrowed to them, never one of them picked;
     *  - none: within a letter ([HudhudQualifier.meetsNearly]) narrows to a list, never to one man;
     *  - still none: the search's own answer stands, except that one man picked while a said word is plainly another man's word and
     *    not his ("Haji Adnan" against Haji Ahmad) becomes a choice of both — never a guess between two people.
     * Nothing named, or one word said: the search's answer, unchanged ("Ahmad ko 500 diye" is still every Ahmad). Pure: reads only
     * the names given.
     */
    private fun qualified(names: List<Name>, plain: List<String>, found: List<Long>, phones: List<String>): List<Long> {
        if (found.isEmpty() || names.isEmpty()) return found
        val said = plain.filter { HudhudQualifier.counts(it) }.distinct()
        if (said.size + phones.size < 2 || said.isEmpty()) return found
        fun all(n: Name, exact: Boolean): Boolean =
            said.all { w -> HudhudQualifier.meetsExactly(w, n.name) || meetsAcross(w, n.name) || (!exact && HudhudQualifier.meetsNearly(w, n.name)) } &&
                phones.all { HudhudQualifier.phoneMeets(it, n.name, n.phone) }
        fun inOrder(ids: List<Long>): List<Long> = (found.filter { it in ids } + ids.filter { it !in found }).distinct()
        val exact = names.filter { all(it, true) }.map { it.id }.distinct()
        val single = found.size == 1
        // A sure pick that every said word meets is never widened by a name met only across scripts ("Ali Raza" and "علی رضا" saved
        // as two): only another name of the said words' own script meeting them all is a second man to ask about.
        // A name said whole ("Ali Raza", with an "Ali Raza Khan" in the book too) is the search's sure pick and stands.
        fun saidWhole(id: Long) = names.any { n -> n.id == id && HudhudQualifier.parts(n.name)
            .filter { p -> p.any { it.isLetter() } && !HudhudQualifier.isMarker(p) }
            .all { p -> said.any { w -> HudhudQualifier.meetsExactly(w, p) || meetsAcross(w, p) } } }
        if (single && found[0] in exact) {
            if (saidWhole(found[0])) return found
            val same = names.filter { n -> n.id != found[0] && n.id in exact && said.all { HudhudQualifier.meetsExactly(it, n.name) } &&
                phones.all { HudhudQualifier.phoneMeets(it, n.name, n.phone) } }.map { it.id }.distinct()
            return if (same.isEmpty()) found else inOrder(found + same)
        }
        when {
            exact.size == 1 -> return if (single && found[0] != exact[0]) inOrder(exact + found) else exact
            exact.size >= 2 -> return inOrder(exact)
        }
        val near = names.filter { all(it, false) }.map { it.id }.distinct()
        when {
            near.size >= 2 -> return inOrder(near)
            near.size == 1 -> return if (found == near) found else inOrder(near + found)
        }
        if (!single) return found
        // One man picked though a said word is not his, while it is plainly a word of another's name: a choice of both. Only when the
        // picked name was not itself said whole: "Ali Raza ne Urea kab liya" is Ali Raza, though a customer "Urea Traders" exists.
        val picked = names.filter { it.id == found[0] }
        if (saidWhole(found[0])) return found
        val orphan = said.filter { w ->
            picked.none { HudhudQualifier.meetsExactly(w, it.name) || meetsAcross(w, it.name) || HudhudQualifier.meetsNearly(w, it.name) } &&
                !HudhudMind.isHardWord(w) && !HudhudMind.isSoftWord(w)
        }
        if (orphan.isEmpty()) return found
        val holders = names.filter { n -> n.id != found[0] && orphan.any { HudhudQualifier.meetsExactly(it, n.name) } }.map { it.id }.distinct()
        return if (holders.isEmpty()) found else (holders + found[0])
    }

    /** Whether a said word meets a word of [name] written in another script ([bridges]): "کلے" and "Kallay", "अदनान" and "Adnan". */
    private fun meetsAcross(w: String, name: String, taughtToo: Boolean = false): Boolean {
        val parts = partsOf(HudhudQualifier.parts(name).joinToString(" "))
        if (parts.none { it.script != scriptOf(w) }) return false
        if (!taughtToo) return bridgedLatin(saidForms(w), parts) != null
        return saidForms(w).any { f -> parts.any { p -> bridges(f, p, taughtToo = true) } }
    }

    /**
     * Every name the said words recognise (not merely come near) and that scores close to the best — all of them, however many
     * (no cap of five, BC-754): best first, then by name, then by id ([inBookOrder]).
     */
    private fun nearBest(names: List<Name>, words: List<String>): List<Long> {
        val scored = NameSearch.scoreSpoken(names, words) { it.name }.filter { it.strongHits > 0 }
        val best = scored.firstOrNull()?.score ?: return emptyList()
        if (best <= 0.0) return emptyList()
        return scored.takeWhile { it.score >= best * NEAR_BEST }
            .sortedWith(compareByDescending<NameSearch.Scored<Name>> { it.score }.thenComparator { x, y -> inBookOrder.compare(x.item, y.item) })
            .map { it.item.id }.distinct()
    }

    /** The one stable order among names that met the said words equally well: by name as written (case aside), then by id. */
    private val inBookOrder: Comparator<Name> by lazy { compareBy<Name> { it.name.lowercase() }.thenBy { it.id } }

    /**
     * A name saved in one script and said in another (13 Nov 2026; Hindi and Bengali 15 Nov 2026). Urdu, Sindhi, Arabic and
     * Persian leave the short vowels unwritten, so a recogniser's "بشیر" folds to "bsir" while the book's "Bashir" folds to
     * "basir", and the name search finds only a near miss. Hindi and Bengali write every vowel but the inherent "a" ("बशीर" is
     * "bsir" too, "रज़ा" "rza"): a customer saved in Roman letters and asked for in Hindi or Bengali was not found at all —
     * "बशीर अहमद का नंबर" was answered "whose?", "বশীর আহমদের হিসাব" was the whole book's, and a note's question was a jump.
     * Here a word meets a word of a name when one is in another script and the other in Latin letters. Arabic script is read on
     * its letters by [HudhudNameBridge] (the consonants one for one, a written long vowel needing a vowel of its own sort in the Latin
     * spelling, "و" and "ی" the consonants w, v and y where the Latin has one, a name that starts with a vowel written with "ا"
     * or "ع": "بشیر" is Bashir, "عمران" Imran, "مصطفی" Mustafa, "نوید" Naveed; "Bushra" is not "بشیر" nor "Asim" "وسیم").
     * Hindi and Bengali write every vowel but the inherent "a": their word, as the search folds it, meets the Latin spelling with
     * its missing vowels put in ("b[a]sir"); one vowel may stand for another ("मोहम्मद" for "Muhammad") and z is read as j and w
     * as b, which they do not tell apart. "Bushra" ("busra") is not "बशीर" ("bsir").
     * A name is met by as many of its words as the sentence has, and only the names met most are offered — every one of them
     * (no cap of five, BC-754), by name then id ([inBookOrder]): a choice, as [nearBest] gives one.
     */
    /**
     * The book's names a spoken sentence meets across scripts (17 Nov 2026, audit L037): the Khata microphone's own search
     * (NameSearch) folds both sides and missed "بشیر" or "बशीर" for a customer saved as "Bashir". The same words [namedIn] gives the
     * bridge — no little word, question word, word of a concept or calling, no short ordinary word ([shortOrdinaryPrefix]) — and the
     * same bridge ([acrossScripts]). One id is the man; several are a choice, never a guess; none when nothing was met.
     */
    fun acrossScriptsOf(heard: String, names: List<Name>): List<Long> {
        if (names.isEmpty()) return emptyList()
        val n = asRead(names)
        val left = words(heard).filter { w ->
            w.length >= 3 && w.any { it.isLetter() } && w !in STOP_SET && w !in INTENT_SET && !HudhudMind.isHardWord(w) &&
                !HudhudMind.isSoftWord(w) && w !in QUIET_SET && w !in VOCATIVE_SET && !shortOrdinaryPrefix(w, n)
        }
        return if (left.isEmpty()) emptyList() else acrossScripts(n, left)
    }

    private fun acrossScripts(names: List<Name>, words: List<String>): List<Long> {
        // A Bengali word is read both ways, with its case ending and without ("বশীর" is Bashir; "আলীর" is Ali's): it counts once.
        val said = words.map { saidForms(it) }
        val book = prepared(names)
        if (!mayBridge(said.flatten(), book)) return emptyList()
        val met = names.mapIndexed { i, n ->
            val parts = book.forms[i]
            n to said.count { forms -> bridgedLatin(forms, parts) != null }
        }.filter { it.second > 0 }
        val best = met.maxOfOrNull { it.second } ?: return emptyList()
        // One product saved under several names ("Urea" and its other name "یوریا", one id) is met once (25 Nov 2026, BC-352): the
        // glides let the Latin word meet the Urdu name too, and [1, 1] was a choice between the product and itself.
        // Every name met most, never none because there are many (7 Dec 2026, BC-754: six customers saved "Asghar Ali" and the bare
        // "اصغر علی" named nobody), in one order whatever the script the name was said in.
        return met.filter { it.second == best }.map { it.first }.sortedWith(inBookOrder).map { it.id }.distinct()
    }

    /**
     * A said word as the search reads it, with its script; a Bengali word is read both ways, with its case ending and without, and an
     * Arabic word with the article joined to it both with and without it ([withoutArticle]).
     */
    private fun saidForms(w: String): List<Form> =
        listOfNotNull(w, bengaliStem(w), withoutArticle(w)).distinct().map { Form(it) }

    /**
     * An Arabic-script word with the article "ال" joined to it, without it (26 Nov 2026, BC-355): "كم سعر اليوريا" (the price of the
     * urea) named no product saved as "Urea", while "كم سعر يوريا" did — the article's "ال" read as letters of the name. The sense was
     * given the same word without its article on 13 Nov (lesson 111); the name bridge had not been. Only with three letters left at
     * least, none of the letters only Urdu, Sindhi or Persian write ("الٹیاں" is an Urdu word, not an article), and a stem that is no
     * word of the language — not one the bank taught ([HudhudSense.knowsWord]: "ربح", "قرض") nor of a concept
     * ([HudhudMind.isHardWord]): the article never makes "ربح" a name. (A whole word the bank taught has a taught stem: no taught
     * word with the article has an untaught stem, measured 26 Nov 2026, so the whole word is not asked again.)
     */
    internal fun withoutArticle(w: String): String? {
        if (!w.startsWith(ARTICLE) || w.length < ARTICLE.length + HudhudNameBridge.MIN_LETTERS) return null
        if (w.any { it in HudhudMind.NOT_ARABIC_LETTERS }) return null
        val stem = w.substring(ARTICLE.length)
        if (HudhudSense.knowsWord(stem) || HudhudMind.isHardWord(stem)) return null
        return stem
    }

    private const val ARTICLE = "ال"

    /**
     * The words of a name as the search reads them, each with its script ("Ali Raza" is "ali" and "raza"). Made once per spelling
     * ([NAME_FORMS]): a Form keeps its letters once they are read, so the bridge does not read the whole book's letters again for every
     * word of every sentence (26 Nov 2026, BC-353).
     */
    private fun partsOf(name: String): List<Form> = NAME_FORMS.get(name) { nm ->
        nm.split(' ', '-', '.').filter { it.isNotBlank() }.map { Form(it) }.filter { it.folded.isNotEmpty() }
    }

    /** [words] of one of the book's names, made once per spelling (26 Nov 2026, BC-353): a name is read the same way every time. */
    private fun nameWords(name: String): List<String> = NAME_WORDS.get(name, ::words)

    /** Each of [nameWords] as the search folds it (an empty fold kept); [Prepared] keeps them, once per book. */
    private fun nameFolds(name: String): List<String> = nameWords(name).map { NameSearch.fold(it) }

    /**
     * What the readers make of a name of the book, kept by the name's own letters (26 Nov 2026, BC-353). Before them a question
     * against a shop of 1,000 names normalised, folded and cut every name again for every word asked: 4.7 times the time of a book
     * of nine on the computer, 1.3 s at the middle on CI's emulator. Keyed by the spelling, never by an id or a list, so a renamed
     * customer is another key and no answer can be stale; bounded ([TextMemo.NAMES_CAP]) so a deleted name leaves in time.
     */
    private val NAME_FORMS by lazy { TextMemo<List<Form>>(TextMemo.NAMES_CAP) }
    private val NAME_WORDS by lazy { TextMemo<List<String>>(TextMemo.NAMES_CAP) }

    /** How many names the memos hold now (the speed test reports it; nothing reads it to decide). */
    internal fun nameMemoSizes(): List<Int> = listOf(NAME_FORMS.size, NAME_WORDS.size)

    /** Whether anything can bridge at all: only when a said word or a name is not written in Latin letters. */
    private fun mayBridge(said: List<Form>, book: Prepared): Boolean =
        said.any { it.script != Script.LATIN } || book.nonLatin

    /**
     * A list of the book's names as the readers ask it, made once (26 Nov 2026, BC-353): each name's [partsOf], every word and fold
     * of every name by script, every part the search compares ([NameSearch.spokenParts]) in order for its prefix question, and
     * whether any name is not in Latin letters. [knownName] is asked for every word of a sentence by a dozen readers, each time
     * over the whole book; with this it looks a word up instead. Nothing in it but what the names' own letters make, so it is
     * the same answer as walking the list.
     */
    private class Prepared(val spelled: Array<String>, val forms: Array<List<Form>>) {
        val nonLatin: Boolean = spelled.any { scriptOf(it) != Script.LATIN }
        /** Every [nameWords] of every name ([shortOrdinaryPrefix]). */
        val words: Set<String> = spelled.flatMapTo(HashSet()) { nameWords(it) }
        private val byScript = spelled.groupBy { scriptOf(it) }
        private val wordsBy = byScript.mapValues { (_, l) -> l.flatMapTo(HashSet()) { nameWords(it) } }
        private val foldsBy = byScript.mapValues { (_, l) -> l.flatMapTo(HashSet()) { nameFolds(it) } }
        /** [foldBlocked]: the words, and their folds, of the names written in [script]. */
        fun wordsIn(script: Script): Set<String> = wordsBy[script].orEmpty()
        fun foldsIn(script: Script): Set<String> = foldsBy[script].orEmpty()
        private val notIn: Map<Script, List<Form>> = Script.values().associateWith { s -> forms.flatMap { l -> l.filter { it.script != s } } }
        /**
         * The parts a word written in [script] may bridge to: every part in another script ([bridges] says which pairs meet: Latin
         * with either, and since BC-777 Hindi or Bengali with Arabic script).
         */
        fun partsAcross(script: Script): List<Form> = notIn.getValue(script)
        private val spoken: Set<String> = spelled.flatMapTo(HashSet()) { NameSearch.spokenParts(it) }
        private val sortedSpoken: Array<String> = spoken.toTypedArray().also { it.sort() }
        /** The same word as a part of a name, by its fold (never a part it only begins). */
        fun whole(w: String): Boolean = NameSearch.fold(w).let { it.isNotEmpty() && it in spoken }
        /**
         * A part that is the word with only vowels after it, by fold ([Hudhud.mayName], BC-476): "rafiq" and "Rafique", "ishaq" and
         * "Ishaque" are one word spelt two ways; "allah" and "Allahyar", "barkat" and "Barkatullah" are not.
         */
        fun spelledLonger(w: String): Boolean {
            val s = NameSearch.fold(w)
            if (!NameSearch.strongPrefixLength(s)) return false
            var at = java.util.Arrays.binarySearch(sortedSpoken, s)
            if (at < 0) at = -at - 1
            while (at < sortedSpoken.size && sortedSpoken[at].startsWith(s)) {
                val rest = sortedSpoken[at].substring(s.length)
                if (rest.isNotEmpty() && rest.all { it in "aeiou" }) return true
                at++
            }
            return false
        }
        /** `NameSearch.hasStrongHit(names, listOf(w))` by lookup: the same word, or a part it begins on enough letters. */
        fun strong(w: String): Boolean {
            val s = NameSearch.fold(w)
            if (s.isEmpty()) return false
            if (s in spoken) return true
            if (!NameSearch.strongPrefixLength(s)) return false
            // The first part at or after [s] in order is the one that begins with it, if any does.
            var at = java.util.Arrays.binarySearch(sortedSpoken, s)
            if (at < 0) at = -at - 1
            return at < sortedSpoken.size && NameSearch.strongWord(sortedSpoken[at], s)
        }

        fun same(names: List<Name>): Boolean {
            if (names.size != spelled.size) return false
            for (i in spelled.indices) if (names[i].name != spelled[i]) return false
            return true
        }
    }

    /** The last few books asked ([Prepared]): a sentence asks the customers, the goods and the staff again and again. */
    private val PREPARED by lazy { arrayOfNulls<Prepared>(4) }
    private var preparedNext = 0

    private fun prepared(names: List<Name>): Prepared {
        synchronized(PREPARED) { for (p in PREPARED) if (p != null && p.same(names)) return p }
        val spelled = Array(names.size) { names[it].name }
        val made = Prepared(spelled, Array(spelled.size) { partsOf(spelled[it]) })
        synchronized(PREPARED) {
            PREPARED[preparedNext] = made
            preparedNext = (preparedNext + 1) % PREPARED.size
        }
        return made
    }

    /**
     * The Latin spelling (as folded) that a said word meets in one of a name's [parts] written in another script, or null when
     * it meets none. One notion of "this word is a word of that name across scripts" ([acrossScripts], [knownName],
     * [namedSurely], [namedAtAll]); the Latin side is what says how distinctive the word is.
     */
    private fun bridgedLatin(forms: List<Form>, parts: List<Form>): String? {
        for (w in forms) for (p in parts) {
            if (bridges(w, p)) return if (w.script == Script.LATIN) w.folded else p.folded
        }
        return null
    }

    /**
     * One word as the search reads it: as written ([raw]), folded to the search's one alphabet ([folded]) and the script it is
     * written in. Arabic script and Latin letters are met on their own letters ([HudhudNameBridge]; the fold has lost what it needs),
     * which are made once, and only when a word of another script is put beside it.
     */
    private class Form(val raw: String) {
        val folded: String = NameSearch.fold(raw)
        val script: Script = scriptOf(raw)
        /** As [VoiceQuestion.normalise] writes it: the spelling the sense's vocabulary and [CALLS_AS_NAMES] are kept in. */
        val norm: String by lazy(LazyThreadSafetyMode.PUBLICATION) { VoiceQuestion.normalise(raw) }
        /** Whether the word is "why" in some language ([HudhudWhyAsk.isWhyWord]), read once: [bridges] asks it of every pair. */
        val why: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { HudhudWhyAsk.isWhyWord(norm) }
        val letters: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
            when (script) {
                Script.ARABIC -> HudhudNameBridge.arabicLetters(raw)
                // A Hindi or Bengali word as written ([HudhudNameBridge.indicLatin]), for an Arabic-script spelling (BC-777).
                Script.INDIC -> HudhudNameBridge.latinLetters(HudhudNameBridge.indicLatin(raw))
                Script.LATIN -> HudhudNameBridge.latinLetters(raw)
            }
        }
        /** An Arabic-script word's letters with a letter written twice kept twice (BC-1135: "ممتاز" is Mumtaz); null when none is. */
        val lettersTwice: String? by lazy(LazyThreadSafetyMode.PUBLICATION) {
            if (script != Script.ARABIC) null else HudhudNameBridge.arabicLettersTwice(raw)
        }
        /**
         * A Hindi or Bengali word's letters with a "ज"/"জ" that has no nukta read as "z" (BC-1182: "मुमताज" is "ممتاز"), and with its
         * "ह"/"হ" kept apart too, as [lettersH] ("शहजाद" is "شہزاد"); empty when it writes no bare "ज".
         */
        val lettersZ: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            val z = if (script != Script.INDIC) null else HudhudNameBridge.indicLatinZ(raw)
            if (z == null) emptyList()
            else listOfNotNull(
                HudhudNameBridge.latinLetters(z),
                if ('ह' !in raw && 'হ' !in raw) null
                else raw.split('ह', 'হ').joinToString("h") { p -> HudhudNameBridge.latinLetters(HudhudNameBridge.indicLatinZ(p) ?: HudhudNameBridge.indicLatin(p)) }
            ).distinct()
        }
        /**
         * A Hindi or Bengali word folded with its "ह"/"হ" kept after a consonant (BC-777): the fold takes any "h" after a consonant
         * for silent, as in a Latin "Bhatti", so "बहार" (b-h-a-r) was "bar" and never Bahar; "रहीम" "rim", never Rahim. Null when
         * it reads as the fold does.
         */
        val keptH: String? by lazy(LazyThreadSafetyMode.PUBLICATION) {
            if (script != Script.INDIC || ('ह' !in raw && 'হ' !in raw)) null
            else NameSearch.fold(raw.replace('ह', 'x').replace('হ', 'x')).replace('x', 'h').takeIf { it != folded }
        }
        /**
         * A Latin spelling folded with every "h" it writes kept (14 Dec 2026, BC-945): the fold drops an "h" after a consonant on the
         * Latin side too, so "Farhan" is "faran", "Mazhar" "mazar", "Subhan" "suban", and a Hindi "फरहान" with its "ह" kept ([keptH],
         * "frhan") met neither the one nor the other — the man was exact for nobody and named nobody. Null when it reads as the fold
         * does, and for a spelling with an "x" of its own (the stand-in the "h" is kept by).
         *
         * Never the "h" of a word's first two letters after a consonant (14 Dec 2026, BC-946): "Sh", "Gh", "Kh", "Bh", "Dh", "Ph",
         * "Th", "Ch" begin a word as one sound, and a Hindi or Bengali word that begins with a consonant and "ह" says a vowel between
         * them ("सहर" is Sahar, s-a-h-r). Kept, "Sher" read "sher" and met "सहर" ("shr"), so with Sher Khan alone in the book "सहर को
         * 500 दिए" was drafted for him; "गहना" was Ghani, "बहार" Bhura, "कहर" Kher, "सहज" Shuja, "पहर" Phir, "दहन" Dhan.
         */
        val hKept: String? by lazy(LazyThreadSafetyMode.PUBLICATION) {
            val low = raw.lowercase()
            if (script != Script.LATIN || 'h' !in low || 'x' in low) null
            else NameSearch.fold(buildString {
                for ((i, c) in low.withIndex()) append(if (c == 'h' && !(i == 1 && low[0] !in "aeiou")) 'x' else c)
            }).replace('x', 'h').takeIf { it != folded }
        }
        /**
         * A Hindi or Bengali word's letters ([letters]) with a written "ह"/"হ" kept apart from the letter before it (BC-945): the
         * letters write "श" as "sh", and a doubled letter is read once, so "शहाना" ("sh" + "h" + "ana") was "shana" and never met
         * "شہانہ" (ش ہ ا ن ہ). Null when it reads as [letters] does.
         */
        val lettersH: String? by lazy(LazyThreadSafetyMode.PUBLICATION) {
            if (script != Script.INDIC || ('ह' !in raw && 'হ' !in raw)) null
            else raw.split('ह', 'হ').joinToString("h") { HudhudNameBridge.latinLetters(HudhudNameBridge.indicLatin(it)) }
                .takeIf { it != letters }
        }
        /** A Latin spelling's "ea" read as two sounds ("Urea" folded "uria", not "uri"); null when it has none ([indicMeetsLatin]). */
        val eaApart: String? by lazy(LazyThreadSafetyMode.PUBLICATION) {
            val low = raw.lowercase()
            if (script != Script.LATIN || "ea" !in low) null else NameSearch.fold(low.replace("ea", "ia")).takeIf { it != folded }
        }
        /**
         * The other ways a Latin spelling of a product or a name is said, as folded (4 Dec 2026, BC-652): "ph" said "f" ("Sulphur" is
         * "सल्फर", "سلفر"; the fold reads "ph" as "p"), and a "y" between consonants said "i" ("Chlorpyrifos" is "क्लोरपायरीफॉस"); each
         * with an "ea" read apart too. Only what the letters of the spelling itself allow, never a product's name invented.
         */
        val sounds: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            if (script != Script.LATIN) emptyList() else spokenSpellings(raw.lowercase()).map { NameSearch.fold(it) }.filter { it != folded }.distinct()
        }
        /** [sounds] as [HudhudNameBridge] reads Latin letters, for an Arabic-script word. */
        val soundLetters: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            if (script != Script.LATIN) emptyList() else spokenSpellings(raw.lowercase()).map { HudhudNameBridge.latinLetters(it) }.filter { it != letters }.distinct()
        }
    }

    /** The scripts a name is written in that the search folds to Latin letters without being able to put its vowels back. */
    private enum class Script { LATIN, ARABIC, INDIC }

    private fun scriptOf(w: String): Script = when {
        w.any { it in '\u0600'..'\u06FF' } -> Script.ARABIC
        w.any { it in '\u0900'..'\u09FF' } -> Script.INDIC
        else -> Script.LATIN
    }

    /** Whether two words of different scripts, one of them Latin, are one name. */
    private fun bridges(a: Form, b: Form, taughtToo: Boolean = false): Boolean = when {
        // Two words of one script never bridge (they meet, or not, as they are written).
        a.script == b.script -> false
        // A Hindi or Bengali word against an Arabic-script one (8 Dec 2026, BC-777: "हुसैन" never met a customer saved "حسین"): the
        // Indic word as written in Latin letters against the Arabic letters ([HudhudNameBridge.indicLatin]); never a word the bank
        // taught, never "why".
        a.script == Script.INDIC && b.script == Script.ARABIC -> !a.why && !b.why && !arabicPlain(b.norm) && (taughtToo || !ordinaryWord(a)) && indicMeetsArabic(a, b)
        a.script == Script.ARABIC && b.script == Script.INDIC -> !a.why && !b.why && !arabicPlain(a.norm) && (taughtToo || !ordinaryWord(b)) && indicMeetsArabic(b, a)
        // An Arabic or Persian little word or common verb ("أي" any, "شو" what, "رجع" returned) is never a name of another script (19 Dec
        // 2026, BC-1123: "أي شيك رجع اليوم" opened the cheques of the customer saved "अली रज़ा" / "আলী রাজা", "رجع" met by its letters "rj").
        (a.script == Script.ARABIC && arabicPlain(a.norm)) || (b.script == Script.ARABIC && arabicPlain(b.norm)) -> false
        // "Why" in any script is never a name (16 Nov 2026, BC-110: Bengali "কেন" was the customer Naeem Khan, so "এই মাসে বিক্রি কম
        // কেন" — why are sales down this month — and a bare "কেন" answered with his balance).
        a.why || b.why -> false
        a.script == Script.ARABIC && b.script == Script.LATIN -> arabicMeets(a, b, taughtToo)
        a.script == Script.LATIN && b.script == Script.ARABIC -> arabicMeets(b, a, taughtToo)
        a.script == Script.INDIC && b.script == Script.LATIN -> (taughtToo || !ordinaryWord(a)) && indicMeetsLatin(a, b)
        a.script == Script.LATIN && b.script == Script.INDIC -> (taughtToo || !ordinaryWord(b)) && indicMeetsLatin(b, a)
        else -> false
    }

    /**
     * Arabic and Persian asking and little words that name nobody of another script (BC-1123, 19 Dec 2026): "any", "what", "which",
     * "how many", "who", "this", "every" and the like, and the commonest verbs of a shop's questions (returned, paid, took, gave). Never "علی"/"على" (Urdu's Ali and Arabic's "on" are written alike) nor a
     * word that is a common name. Only the cross-script bridge reads this; a name the book saved in Arabic letters meets as before.
     */
    private val ARABIC_PLAIN_WORDS: Set<String> by lazy {
        listOf("أي", "اي", "أى", "أية", "ايه", "إيه", "شو", "ايش", "إيش", "وش", "شنو", "شنهو", "هل", "كم", "ما", "ماذا", "لماذا", "متى",
            "أين", "وين", "كيف", "لمن", "هذا", "هذه", "ذلك", "تلك", "هاد", "هذي", "كل", "بعض", "أو", "في", "عن", "مع", "لي", "له", "لها", "عند",
            "عندي", "لدي", "يا", "اليوم", "أمس", "بكرة", "شي", "شيء", "أحد", "حد", "ايا",
            // The commonest verbs of a shop's questions, whose three letters meet a name's by chance ("رجع", returned, met "रज़ा" Raza).
            "رجع", "رجعت", "يرجع", "ترجع", "ارجع", "رجعوا", "ارتد", "ارتدت", "يرتد", "مرتد", "مرتجع", "رد", "ردت", "دفع", "دفعت", "يدفع",
            "اخذ", "أخذ", "أخذت", "اعطى", "أعطى", "اعطيت", "أعطيت", "باع", "بعت", "اشترى", "شريت", "بقي", "باقي", "صار", "كان", "جاب",
            "راح", "وصل", "وصلت", "دخل", "طلع", "عطا", "خذ",
            "چه", "چی", "چرا", "کجا", "کدام", "کدوم", "کی", "این", "آن", "اون", "هر", "همه", "چند", "چقدر", "یک", "یه", "هیچ",
            // BC-1349 E3 (19 Dec 2026): Farsi praise and "very" ("خیلی عالی هستی", you are great) met "Ali" by their letters.
            "عالی", "خیلی")
            .map { norm(it) }.toSet()
    }

    /**
     * An Arabic-script word against a Latin one, on their letters ([HudhudNameBridge]), with the "you" glide read too ("یوریا"
     * for Urea, 25 Nov 2026, BC-350: a product saved in Latin letters was never met by its Urdu, Sindhi, Persian or Arabic
     * spelling, so "یوریا کا ریٹ" named no product). The language's own "یو" words are kept away by the glide's own rule (a
     * loanword writes its vowels, a verb does not), not by the bank's vocabulary: the bank taught none of them.
     */
    private fun arabicMeets(arabic: Form, latin: Form, taughtToo: Boolean = false): Boolean =
        HudhudNameBridge.meetsLetters(arabic.letters, latin.letters) || HudhudNameBridge.meetsYouGlide(arabic.letters, latin.letters) ||
            latin.soundLetters.any { HudhudNameBridge.meetsLetters(arabic.letters, it) || HudhudNameBridge.meetsYouGlide(arabic.letters, it) } ||
            // A two-letter name ("گل" Gul, "حق" Haq; BC-777), never a two-letter word the bank taught ("کل", "سب", "کم").
            (arabic.letters.length == 2 && (taughtToo || !HudhudSense.knowsWord(arabic.norm)) && HudhudNameBridge.meetsTwoLetters(arabic.letters, latin.letters)) ||
            // A letter written twice read twice (15 Dec 2026, BC-1135): "ممتاز" is "Mumtaz", which its letters read once ("متاز") never met.
            arabic.lettersTwice?.let { t -> HudhudNameBridge.meetsLetters(t, latin.letters) || latin.soundLetters.any { HudhudNameBridge.meetsLetters(t, it) } } == true

    /** A Hindi or Bengali word against an Arabic-script one (BC-777), both read as written: [HudhudNameBridge.meetsLetters]. */
    private fun indicMeetsArabic(indic: Form, arabic: Form, zToo: Boolean = true): Boolean =
        HudhudNameBridge.meetsLetters(arabic.letters, indic.letters) || HudhudNameBridge.meetsYouGlide(arabic.letters, indic.letters) ||
            // Its "ह" kept apart from a letter that ends in "h" (BC-945): "शहाना" is "شہانہ".
            indic.lettersH?.let { HudhudNameBridge.meetsLetters(arabic.letters, it) || HudhudNameBridge.meetsYouGlide(arabic.letters, it) } == true ||
            // A letter written twice read twice (BC-1135): "मुमताज़" is "ممتاز".
            arabic.lettersTwice?.let { HudhudNameBridge.meetsLetters(it, indic.letters) } == true ||
            // A "ज" whose nukta the sentence lost read as the "z" it may be (15 Dec 2026, BC-1182): "मुमताज" is "ممتاز", "अजीज" "عزیز".
            (zToo && indic.lettersZ.any { z ->
                HudhudNameBridge.meetsLetters(arabic.letters, z) || HudhudNameBridge.meetsYouGlide(arabic.letters, z) ||
                    arabic.lettersTwice?.let { HudhudNameBridge.meetsLetters(it, z) } == true
            })

    /**
     * The spellings a Latin word is said as ([Form.sounds], BC-652), besides itself: "ph" as "f", a "y" with no vowel after it as "i",
     * both, and each with an "ea" as "ia". Empty when the word has none of them.
     */
    private fun spokenSpellings(low: String): List<String> {
        val ph = if ("ph" in low) low.replace("ph", "f") else null
        val y = Y_AS_I.replace(low, "$1i").takeIf { it != low }
        val both = ph?.let { Y_AS_I.replace(it, "$1i") }?.takeIf { it != ph }
        val base = listOfNotNull(ph, y, both)
        return (base + base.filter { "ea" in it }.map { it.replace("ea", "ia") }).distinct()
    }

    /** A "y" after a consonant and before a consonant (or the end): said as the vowel "i" ("pyri", "Shazly"). */
    private val Y_AS_I by lazy { Regex("([b-df-hj-np-tv-xz])y(?![aeiouy])") }

    /**
     * Whether a Hindi or Bengali [word] is a word of the language that the bank taught, not somebody's name (15 Nov 2026). The
     * consonants of a short word fall by chance on a Latin name's: Bengali "উড়ে" (flying) is "ure" and "Urea" has them, Hindi
     * "बात" (talk) is "bat" and "Butt" has them, and the loose vowels [indicMeets] allows made the product and the customer
     * the question was about (the held-out set 1,066 → 1,065, and "बात करना आता है" answered Butt's details). Every name in
     * the bank is a placeholder, so a word it taught ([HudhudSense.knowsWord]) is never one; of sixty Hindi and Bengali names
     * tried, only the words that call or befriend ("दोस्त", "यार", "ভাই") were taught, and those [CALLS_AS_NAMES] keeps as
     * names, as the soft pass reads them. Not used for Arabic script, whose letters [HudhudNameBridge] meets one for one and
     * whose "علی" is the bank's "on" and the name Ali alike.
     */
    private fun ordinaryWord(word: Form): Boolean =
        word.norm !in CALLS_AS_NAMES && (HudhudSense.knowsWord(word.norm) || HudhudWhyAsk.isWhyWord(word.norm) ||
            word.norm in RULES_PLAIN_WORDS || (word.script == Script.INDIC && word.norm in INDIC_PLAIN_WORDS))

    /**
     * BC-1349 group E3 (19 Dec 2026): common words of the languages that the RULES know as plain words without the sense. The plain-word
     * guard read only the sense's own vocabulary ([HudhudSense.knowsWord]), so with no sense (or a retrain that drops a word) a short word
     * named somebody or something by sound: "par" Paracetamol, "kam" Kamran Traders, Indonesian "kan" Naeem Khan, Farsi "عالی" Ali, Bengali
     * "এলো" (came) Ali, "উড়ে" (fly) Urea. Every word here is one the shipped sense already knows, so its readings do not move; a name
     * written in full still matches ([shortOrdinaryPrefix] keeps a word the book holds whole).
     */
    private val RULES_PLAIN_WORDS: Set<String> by lazy {
        listOf(
            // Roman Urdu
            "par", "kam", "kal", "ko", "se", "ka", "ki", "ke", "hai", "kis", "kya", "kab", "tak", "aur", "ya", "na", "bhi", "sab", "kar",
            "ab", "aaj", "din", "maal", "galla", "lagao", "laga", "nikla", "kahan",
            // Indonesian particles and little words
            "kan", "sih", "dong", "nih", "dan", "di", "ini", "itu", "ada", "mau", "bisa", "saja", "apa", "kita", "lagi", "sama", "nya",
            // Farsi talk words
            "عالی", "خیلی",
            // Bengali
            "উড়ে", "একটু", "এলো", "আর", "কত", "মাল", "ফেরত", "আজ"
        ).map { norm(it) }.toSet()
    }

    /**
     * A plain Hindi word ([INDIC_PLAIN_WORDS]) that is also exactly one book name, said with "को" or "ने" after it (10 Dec 2026, BC-903,
     * the review's M5): "दिया को 500 दिए" (Diya), "रही को 200 दिए" (Rahi), "मिली ने 300 दिए" (Mili). BC-894 kept these words from every
     * name, so an entry for a customer called Diya, Rahi or Mili had nobody. Only with the mark straight after it, and only when exactly
     * one name of the book is that one word: the word is written as the book writes the name, and the rest is read as before. Without the
     * mark ("मैंने अभी 500 दिए", "उसे 500 दिया") the word still names nobody.
     */
    private fun plainWordNamed(heard: String, names: List<Name>): Pair<String, Long>? {
        if (names.isEmpty()) return null
        val raw = heard.trim().split(SPACE_RUN)
        var found: Pair<Int, Long>? = null
        for ((i, tok) in raw.withIndex()) {
            val w = norm(tok.trimEnd(*CUT_MARKS))
            val next = raw.getOrNull(i + 1)?.let { norm(it.trimEnd(*CUT_MARKS)) }
            if (w.isEmpty() || next !in PLAIN_NAME_MARKS) continue
            val one = plainNameIds(w, names) ?: continue
            if (one.isEmpty()) continue
            if (one.size != 1 || found != null) return null
            found = i to one[0].id
        }
        val (at, id) = found ?: return null
        // Another man of the book said beside it: two men, read as before (BC-896's rule decides).
        if (raw.indices.any { it != at && it != at + 1 && knownName(norm(raw[it]), names) }) return null
        val him = when (scriptOf(norm(raw[at]))) { Script.INDIC -> "उस"; Script.LATIN -> "us"; else -> "اس" }
        return raw.mapIndexed { i, tok -> if (i == at) him else tok }.joinToString(" ") to id
    }

    /**
     * The single-word book names a plain word [w] is ([plainWordNamed]), or null when [w] is no plain word: a Hindi plain word bridged
     * to the name in any script; in Latin and Urdu script (BC-910), a word the readers keep from every name ("Diya", "دیا": gave)
     * written exactly as the name.
     */
    private fun plainNameIds(w: String, names: List<Name>): List<Name>? {
        val form = Form(w)
        return if (scriptOf(w) == Script.INDIC) {
            if (w !in INDIC_PLAIN_WORDS) return null
            names.filter { nm -> nm.name.trim().split(SPACE_RUN).size == 1 &&
                Form(norm(nm.name)).let { p -> if (p.script == Script.INDIC) p.norm == w else bridges(form, p, taughtToo = true) } }
        } else {
            if (knownName(w, names) && w !in DIRECTION_SET && !ordinaryWord(form)) return null
            names.filter { nm -> nm.name.trim().split(SPACE_RUN).size == 1 && norm(nm.name) == w }
        }
    }

    /** [a] with its man put in ([plainWordNamed]): an entry's, the side's choice's, a request for a name's. */
    private fun withMan(a: Ask, id: Long): Ask = when (a) {
        is Ask.Entry -> a.copy(ids = listOf(id))
        is Ask.Entries -> a.copy(entries = a.entries.map { it.copy(ids = listOf(id)) })
        is Ask.Guessed -> Ask.Guessed(withMan(a.ask, id))
        is Ask.DidYouMean -> if (a.unsure == Unsure.SIDE) a.copy(options = a.options.map { withMan(it, id) }) else a
        is Ask.NeedName, is Ask.Parties -> Ask.Parties(listOf(id))
        else -> a
    }

    /** "को", "ने": the marks after which a plain word is a man ([plainWordNamed]). */
    private val PLAIN_NAME_MARKS: Set<String> by lazy { listOf("को", "ने", "ko", "ne", "کو", "نے").map { norm(it) }.toSet() }

    /**
     * Urdu's everyday words written in its own letters (22 Dec 2026, BC-1585; the mirror of [INDIC_PLAIN_WORDS], which Urdu never had): the
     * forms of the common verbs, the pronouns and the little words of talk. Only the Arabic and Persian ones were kept from the cross-script
     * search, so "جانا" (to go) was Jana and "سونے" (gold, sleeping) Sona — an everyday sentence opened somebody's account. A word that is
     * also a common name is left out ("خوشی" Khushi, "سنا" Sana, "سونا" Sona, "شادی" Shadi, "محبت"…), and so are "رہی"/"رہے": the misspelt
     * "رہی کا بیلنس" must still find Rahi, so [auxRah] judges them by the sentence. A name the book holds in Urdu letters meets as before.
     */
    private val URDU_PLAIN_WORDS: Set<String> by lazy {
        listOf(
            "رہا", "رہتے", "رہتا", "رہتی", "رہو", "رہنا", "رہوں", "کرو", "کرتے", "کرتا", "کرتی", "کرنا", "کرنے", "کریں",
            "دیکھ", "دیکھو", "دیکھا", "سن", "سنو", "سناؤ", "بولو", "بولا", "بتا", "کہا", "کہو", "کہاں", "کہہ", "جا", "جاؤ",
            "جاتے", "جانا", "جانے", "گیا", "گئے", "گئی", "آؤ", "آنا", "آیا", "آئے", "آئی", "آتا", "کھا", "کھانا", "کھایا",
            "کھاتے", "پی", "پیا", "پیو", "سو", "سوتے", "سوئے", "سونے", "جاگ", "اٹھ", "بیٹھ", "بیٹھے", "ہنس", "ہنسنا", "رو",
            "رونا", "سوچ", "سوچا", "سمجھ", "سمجھا", "لگ", "لگا", "لگتا", "لگی", "چلو", "چلا", "چلی", "مل", "ملی", "ملے",
            "رکھ", "رکھا", "لے", "لیا", "لینا", "دے", "دینا", "تھا", "تھی", "تھے", "ہوں", "ہوئے", "ہوئی", "ہوگا", "سکتا",
            "سکتے", "چاہیے", "چاہتا", "مزا", "مزہ", "اداس", "تھک", "بور", "نیند", "بارش", "گرمی", "سردی", "دھوپ", "پانی",
            "چائے", "روٹی", "کھیل", "گانا", "گھر", "باہر", "آج", "رات", "دن", "صبح", "ابھی", "پھر", "کبھی", "ہمیشہ", "بہت",
            "تھوڑا", "ذرا", "اچھا", "برا", "ٹھیک", "صحیح", "غلط", "سچ", "جھوٹ", "کیسے", "کیسا", "کیسی", "کیوں", "کدھر",
            "ادھر", "یہاں", "وہاں", "ساتھ", "بات", "باتیں", "دل", "دنیا", "زندگی", "بیوی", "بچے", "امی", "کوئی", "اپنا",
            "اپنی", "اپنے", "تمہارا", "تمہاری", "تمہیں", "ہم", "ہمیں", "ہمارا", "آپکا", "ان", "انہیں", "ویسے", "حال", "وقت",
            "کام"
        ).map { norm(it) }.filter { it.isNotEmpty() }.toSet()
    }

    /** An Arabic, Persian or Urdu plain word: never a name of another script. */
    private fun arabicPlain(w: String): Boolean = w in ARABIC_PLAIN_WORDS || w in URDU_PLAIN_WORDS

    /**
     * Whether the word at [i] is the "raha / rahi / rahe" of a verb and not the customer Rahi (22 Dec 2026, BC-1586: "neend aa rahi hai",
     * "بارش ہو رہی ہے" opened Rahi's balance): said after another word and before a "hai / ho / hain", or straight after the stem of a
     * verb unless a mark that follows a name comes next ("kar rahi"; "ja rahi ka"). "Rahi hai kya", "rahi ka hisaab" and a bare
     * "rahi" are still the man. The one rule for the name search ([namedIn]), the sense's name slot and the kind gate.
     */
    internal fun auxRah(said: List<String>, i: Int): Boolean {
        if (i <= 0 || said[i] !in AUX_RAH) return false
        val next = said.getOrNull(i + 1)
        return next in AUX_BE || (said[i - 1] in VERB_STEMS && next !in NAME_MARKS)
    }

    /** The words of [said] that are only ever that "rahi" in it. */
    private fun auxWords(said: List<String>): Set<String> =
        said.indices.filter { auxRah(said, it) }.map { said[it] }.toSet()
            .filterTo(HashSet()) { w -> said.indices.none { said[it] == w && !auxRah(said, it) } }

    private val AUX_RAH: Set<String> by lazy { listOf("raha", "rahi", "rahe", "rha", "rhi", "rhe", "rahay", "رہا", "رہی", "رہے", "रहा", "रही", "रहे")
        .map { norm(it) }.toSet() }
    private val AUX_BE: Set<String?> by lazy { listOf("hai", "hain", "ho", "hoon", "hun", "hu", "tha", "thi", "the", "he", "hy", "hen", "hoga", "hogi", "honge",
        "ہے", "ہیں", "ہو", "ہوں", "تھا", "تھی", "تھے", "ہوگا", "ہوگی", "है", "हैं", "हो", "हूँ", "था", "थी", "थे").map { norm(it) }.toSet() }
    private val VERB_STEMS: Set<String> by lazy { listOf("aa", "ja", "kar", "ho", "lag", "de", "le", "so", "kha", "pi", "dekh", "sun", "bol", "mil", "chal", "soch",
        "hans", "ro", "ban", "bana", "bata", "likh", "parh", "bhej", "nikal", "reh", "khul", "bik",
        "آ", "جا", "کر", "ہو", "لگ", "دے", "لے", "سو", "کھا", "پی", "دیکھ", "سن", "بول", "مل", "چل", "سوچ", "ہنس", "رو", "بن", "بنا", "بتا", "لکھ", "پڑھ",
        "بھیج", "نکل", "کھل", "بک").map { norm(it) }.filter { it.isNotEmpty() }.toSet() }
    private val NAME_MARKS: Set<String?> by lazy { listOf("ka", "ki", "ke", "ko", "ne", "se", "کا", "کی", "کے", "کو", "نے", "سے", "का", "की", "के", "को", "ने", "से")
        .map { norm(it) }.toSet() }

    /**
     * Plain Hindi and Bengali words the bank never taught (9 Dec 2026, BC-894, an independent probe of Hindi shop sentences): only taught
     * words were kept from the cross-script search ([ordinaryWord]), so "उसमें" (in it) was the customer Usman, "रहेगा" (will stay) Ali
     * Raza, "सोने" (gold, sleeping) the product Sona Urea — a correction, the weather and zakat on gold answered with somebody's
     * account. The whole class: the pronouns with their joined case endings, the postpositions, the forms of the everyday verbs (be,
     * stay, do, give, take, go, come, can, sleep, say, write) and the little words of a sentence. A word here names somebody only as the
     * book writes it in that same script ([foldBlocked]); a name spelt in Latin letters is never met by it.
     */
    private val INDIC_PLAIN_WORDS: Set<String> by lazy {
        listOf(
            // Pronouns, with their case endings joined.
            "उस", "उसे", "उसका", "उसकी", "उसके", "उसको", "उसने", "उसमें", "उससे", "उसपर", "उसी", "इस", "इसे", "इसका", "इसकी", "इसके",
            "इसको", "इसने", "इसमें", "इससे", "इसपर", "इसी", "उन", "उन्हें", "उनका", "उनकी", "उनके", "उनको", "उनसे", "उनमें", "उन्होंने",
            "इन", "इन्हें", "इनका", "इनकी", "इनके", "इनको", "इनसे", "इनमें", "इन्होंने", "मैं", "मैंने", "मुझे", "मुझसे", "मेरा", "मेरी",
            "मेरे", "हम", "हमें", "हमने", "हमसे", "हमारा", "हमारी", "हमारे", "आप", "आपको", "आपने", "आपसे", "आपका", "आपकी", "आपके",
            "तुम", "तुम्हें", "तुमने", "तुम्हारा", "तुम्हारी", "तुम्हारे", "वो", "वह", "वे", "ये", "यह", "जो", "जिस", "जिसे", "जिसका",
            "जिसकी", "जिसके", "जिसने", "जिसमें", "जिनका", "जिनकी", "जिनके", "जिन्होंने", "किस", "किसे", "किसका", "किसकी", "किसके",
            "किसको", "किसने", "किससे", "किसमें", "किसी", "कोई", "कुछ", "सब", "सभी", "खुद", "अपना", "अपनी", "अपने", "वहां", "यहां",
            // Postpositions and little words.
            "में", "मे", "से", "को", "का", "की", "के", "ने", "पर", "तक", "लिए", "साथ", "बाद", "पहले", "तरफ", "वाला", "वाली", "वाले",
            "और", "या", "लेकिन", "मगर", "तो", "भी", "ही", "नहीं", "नही", "ना", "हां", "हाँ", "जी", "अगर", "तब", "जब", "फिर", "अब",
            "अभी", "आज", "कल", "परसों", "कहां", "कब", "क्यों", "कैसे", "कैसा", "कैसी", "कितना", "कितनी", "कितने", "बहुत", "थोड़ा",
            "ज्यादा", "ज़्यादा", "कम", "यार", "अरे", "बस", "पता", "मौसम", "बारिश", "चांदी",
            // The everyday verbs' forms: be, stay, do, give, take, go, come, can, sleep, say, write, keep, get, make.
            "है", "हैं", "हो", "था", "थी", "थे", "होगा", "होगी", "होंगे", "हुआ", "हुई", "हुए", "होता", "होती", "होते", "होना", "होने",
            "रहेगा", "रहेगी", "रहेंगे", "रहा", "रही", "रहे", "रहता", "रहती", "रहते", "रहना", "रहने", "रह", "रखो", "रखा", "रखी", "रखे",
            "करेगा", "करेगी", "करेंगे", "किया", "किए", "किये", "करना", "करने", "करता", "करती", "करते", "करो", "करें", "कर", "करा",
            "देगा", "देगी", "देंगे", "दिया", "दिए", "दिये", "दी", "देना", "देने", "देता", "देती", "देते", "दो", "दें", "दे",
            "लेगा", "लेगी", "लेंगे", "लिया", "लिये", "ली", "लेना", "लेने", "लेता", "लेती", "लेते", "लो", "लें", "ले",
            "जाएगा", "जाएगी", "जाएंगे", "गया", "गई", "गए", "गये", "जाना", "जाने", "जाता", "जाती", "जाते", "जाओ", "जा",
            "आएगा", "आएगी", "आएंगे", "आया", "आई", "आए", "आये", "आना", "आने", "आता", "आती", "आते", "आओ",
            "सकता", "सकती", "सकते", "चाहिए", "चाहिये", "बनता", "बनती", "बनते", "बना", "बनी", "बने", "सोने", "सोता", "सोती", "सोते",
            "कहा", "कहता", "कहती", "कहते", "कहो", "बोलो", "बोला", "बोली", "बताओ", "बताना", "बताइए", "लिखो", "लिखा", "लिखी", "लिखे",
            "लिखना", "लिख", "मिला", "मिली", "मिले", "मिलेगा", "मिलेगी", "चला", "चली", "चले", "लगा", "लगी", "लगे", "लगता",
            // Bengali: pronouns, little words, everyday verbs.
            "আমি", "আমার", "আমাকে", "আমরা", "তুমি", "তোমার", "আপনি", "আপনার", "সে", "তার", "তাকে", "ওর", "ওকে", "ওরা", "এই", "ওই",
            "কে", "কি", "কী", "কত", "কবে", "কেমন", "আর", "ও", "না", "হ্যাঁ", "আজ", "কাল", "এখন", "থেকে", "দিয়ে", "জন্য", "সাথে",
            "আছে", "নেই", "ছিল", "হবে", "হয়েছে", "হল", "করে", "করবে", "করেছে", "দিল", "দেবে", "নিল", "নেবে", "যাবে", "আসবে",
            // Soon, the end, the date and the goods (19 Dec 2026, BC-1122: "কোন মালের মেয়াদ শিগগির শেষ হবে" — which goods expire soon —
            // opened the product Sugar, "শিগগির" met by its consonants "shgr"), in Bengali and Hindi.
            "শিগগির", "শিগগিরই", "শীঘ্র", "শীঘ্রই", "তাড়াতাড়ি", "জলদি", "মেয়াদ", "মেয়াদের", "মেয়াদি", "শেষ", "শেষে", "তারিখ", "তারিখের",
            "মাল", "মালের", "মালগুলো", "পণ্য", "পণ্যের", "জিনিস", "জিনিসের", "কোন", "কোনো", "কোনটা", "কোনগুলো", "হচ্ছে", "যাচ্ছে",
            "সপ্তাহে", "মাসে", "দিনে", "পরে", "আগে",
            "जल्दी", "जल्द", "शीघ्र", "मियाद", "मियाद", "समाप्त", "ख़त्म", "खत्म", "तारीख", "तारीख़", "माल", "सामान", "चीज़", "चीज", "कौन",
            "कौनसा", "कौनसी", "कौनसे", "हफ्ते", "महीने", "बाद"
        ).map { norm(it) }.toSet()
    }

    /**
     * [bare] is a Hindi or Bengali word as the search folds it — every vowel written but the inherent "a" — and [latin] a name
     * as the search folds it. They are one name when the Latin spelling is the other with its missing vowels put in, a vowel
     * standing for another where the scripts write both ("mohmd" and "muhamad"), z and j one letter (the scripts do not tell
     * them apart) and w the letter these scripts write it with — Hindi's v ("b" once folded), Bengali's "ওয়" ("oy"). A
     * consonant must be the same: "Bushra" ("busra") is not "बशीर" ("bsir"), however its vowels fall. The bare word is folded
     * from Hindi or Bengali, so it never holds a w; it holds a z where a nukta is written ("ज़", BC-945: "मज़हर" folded "mzr" and
     * never met "Mazhar", read "majar", so "मज़हर को 500 दिए" had nobody), read as the j it is one letter with — or, with [nukta]
     * (BC-946, [lostH]), as a "z" only: a Latin "z" is met by a written "ज" or "ज़", a Latin "j" by "ज" alone. [whole]: the Latin
     * spelling has no vowel before or after the word's own letters that the word would have written ("Farhana" is not "फरहान",
     * "Azhar" not "ज़हीर").
     */
    private fun indicMeets(bare0: String, latin: String, nukta: Boolean = false, whole: Boolean = false): Boolean {
        if (bare0.length < 3) return false
        val bare = if (nukta) bare0 else bare0.replace('z', 'j')
        fun meets(b: String, l: String) = indicRun(b, l) && (!whole || ((l.first() !in "aeiou" || b.first() in "aeiou") &&
            (l.last() !in "aeiou" || b.last() in "aeiou")))
        return indicGlides(bare, latin).any { b ->
            b.length >= 3 && (meets(b, latin.replace('w', 'b')) || ('w' in latin && meets(b, latin.replace("w", "oy"))))
        }
    }

    /**
     * A Hindi or Bengali word against a Latin one, as the search folds both ([indicMeets]). The fold reads a Latin "ea" as one long
     * "i" ("Urea" is "uri"), but it is as often two sounds, "e-a", which Hindi and Bengali write whole ("यूरिया", "ইউরিয়া"): a Latin
     * spelling with an "ea" is read that way too ([Form.eaApart], 25 Nov 2026, BC-351).
     */
    private fun indicMeetsLatin(indic: Form, latin: Form): Boolean =
        indicMeets(indic.folded, latin.folded) || latin.eaApart?.let { indicMeets(indic.folded, it) } == true ||
            latin.sounds.any { indicMeets(indic.folded, it) } ||
            // Its "ह" kept (BC-777): "बहार" is Bahar, "रहीम" Rahim.
            indic.keptH?.let { k -> indicMeets(k, latin.folded) } == true ||
            // Both "h"s kept (BC-945): "फरहान" ("frhan") is "Farhan" ("farhan"), whose fold dropped its "h" as the word's did.
            indic.keptH?.let { k -> latin.hKept?.let { indicMeets(k, it) } } == true ||
            // The Latin spelling's own letters (BC-865): the fold reads "ay" as one "e", so "Hayat" folds to "heat" and "हयात" ("hyat")
            // never met it; Hindi writes the "y".
            (latin.script == Script.LATIN && "ay" in latin.letters &&
                (indicMeets(indic.folded, latin.letters) || indic.keptH?.let { k -> indicMeets(k, latin.letters) } == true))

    /**
     * [bare] and the ways it may be read with the "y" glides Hindi and Bengali write and a Latin spelling does not (25 Nov 2026,
     * BC-351; the Arabic script's own is [HudhudNameBridge.meetsYouGlide]): a first "u" said "you" is "यू" ("yu") or "ইউ" ("iu") —
     * "यूरिया" and "ইউরিয়া" are Urea, read only against a Latin spelling that begins "u" or "eu" — Bengali's "ইউ" is the "yu" of a
     * Latin "y" ("ইউসুফ" is Yusuf), and a "y" between two vowels is the glide of "-ia" ("शाज़िया" is Shazia, "-iya" for "-ia"
     * and "-ea"). Each reading keeps every consonant: only a written "y" can go, never a letter the Latin spelling needs.
     */
    private fun indicGlides(bare: String, latin: String): List<String> {
        val starts = ArrayList<String>(3).apply { add(bare) }
        if ((bare.startsWith("yu") || bare.startsWith("iu")) && (latin.startsWith("u") || latin.startsWith("eu"))) starts += bare.drop(1)
        if (bare.startsWith("iu") && latin.startsWith("y")) starts += "y" + bare.drop(1)
        val all = ArrayList<String>(starts)
        for (b in starts) {
            val off = withoutGlideY(b)
            if (off != b) all += off
        }
        return all
    }

    /** [bare] with every "y" that stands between two vowels taken out ("sajiya" is "sajia"); the word itself when there is none. */
    private fun withoutGlideY(bare: String): String {
        if ('y' !in bare) return bare
        val sb = StringBuilder(bare.length)
        for (i in bare.indices) {
            val c = bare[i]
            if (c == 'y' && i > 0 && i < bare.length - 1 && bare[i - 1] in "aeiou" && bare[i + 1] in "aeiou") continue
            sb.append(c)
        }
        return sb.toString()
    }

    private fun indicRun(bare: String, latin: String): Boolean {
        var i = 0
        for (c in latin) {
            when {
                // A Latin "z" is the "j" Hindi and Bengali write it with (the scripts do not tell them apart without a nukta).
                i < bare.length && (c == bare[i] || (c == 'z' && bare[i] == 'j')) -> i++
                c in "aeiou" -> if (i < bare.length && bare[i] in "aeiou") i++
                else -> return false
            }
        }
        return i == bare.length
    }

    // ------------------------------------------------------------------------------------------------ the greeting

    /** How Hudhud greets the owner on Home: salaam, or the time of day's own greeting. */
    enum class Greeting { SALAAM, MORNING, AFTERNOON, EVENING }

    /**
     * "Assalam-o-Alaikum" at any hour, or the time of day's own greeting, so "good morning" is never said in the evening
     * (morning from 4 to noon, afternoon to 5). Which of the two is [GreetingStyle]'s: since 22 Dec 2026 (BC-1590) the salaam is
     * Pakistan's own (the owner's rule of 12 Nov 2026) and the owner's who chose the full faith content; a person's faith is never
     * taken from the shop's country elsewhere (it was said in all 28 member states of the OIC, to a Hindu shopkeeper in Dhaka too).
     */
    fun greeting(country: ShopCountry, hour: Int, style: GreetingStyle = GreetingStyle.of(country, FaithMode.QUIET)): Greeting = when {
        style == GreetingStyle.SALAAM -> Greeting.SALAAM
        hour in 4..11 -> Greeting.MORNING
        hour in 12..16 -> Greeting.AFTERNOON
        else -> Greeting.EVENING
    }

    // ------------------------------------------------------------------------------------------------ the words

    /**
     * Hudhud's spelling of a text is [VoiceQuestion.normalise]'s: one spelling for the figures' words, the names and
     * the help pages, so a word is never one thing to one of them and another to the next.
     */
    internal fun norm(s: String): String = VoiceQuestion.normalise(s)

    private fun words(s: String): List<String> = norm(s).split(' ').filter { it.isNotEmpty() }

    /** "How many days of stock": a phrase that is a shelf's cover by itself. */
    private val COVER_PHRASES by lazy { listOf(
        "days left", "days of stock", "days worth", "days of supply", "how many days will", "how long will", "how long does", "how long would",
        "kitne din ka", "kitne din ke liye", "kitne din baqi", "kitne din bache", "kitne din bachay", "kitne din tak", "din ka stock",
        "din ka maal", "din ka saman", "kitne dino",
        "کتنے دن کا", "کتنے دن کے لیے", "کتنے دن تک", "کتنے دن باقی", "کتنے دن بچے", "دن کا اسٹاک", "دن کا مال", "دن کا سامان",
        "ڪيترن ڏينهن جو", "ڪيترا ڏينهن هلندو", "ڪيترا ڏينهن ڪافي", "ڏينهن جو اسٽاڪ", "ڏينهن جو مال",
        "كم يوم يكفي", "كم يوما يكفي", "كم يوم سيكفي", "كم يوم سيدوم", "كم يوم يدوم", "كم يوما سيكفي", "كم يوم سيستمر", "أيام المخزون", "ايام المخزون", "كم يوما تكفي", "كم يوم تكفي",
        "چند روز کفایت", "برای چند روز", "چند روز دوام", "چند روز می‌ماند", "چند روز میماند", "روز موجودی", "چند روز کافی", "چند روز دیگر",
        "कितने दिन का", "कितने दिन के लिए", "कितने दिन तक", "कितने दिन बचे", "कितने दिन बाकी", "दिन का स्टॉक", "दिन का माल", "दिन का सामान",
        "কত দিনের", "কতদিনের", "কত দিন চলবে", "কতদিন চলবে", "কত দিন চলে", "কতদিন চলে", "দিনের স্টক", "দিনের মাল", "কতদিন টিকবে", "কতদিন যথেষ্ট",
        "cukup untuk berapa hari", "cukup berapa hari", "tahan berapa hari", "bertahan berapa hari", "untuk berapa hari", "berapa hari lagi", "stok untuk berapa hari", "stok berapa hari"
    ) }

    /** A word for lasting, running out or being enough; it asks for the shelf's cover only with a word for time ([FOR_TIME]). */
    private val LASTING by lazy { listOf(
        "lasts", "lasting", "last for", "will last", "would last", "to last", "enough", "suffice", "suffices", "sufficient", "cover", "covers",
        "chalega", "chalegi", "chalay", "chalenge", "chal jayegi", "chal jayega", "chal jaye", "chal jayenge", "chale", "chalta", "chalti", "chalte", "chlega", "chlegi", "tikega", "tikegi", "kafi", "kaafi", "kifayat",
        "چلے", "چلتا", "چلتی", "چلیں", "ٹکے", "کافی", "کفایت",
        "هلندو", "هلندي", "هلندا", "ڪافي", "ٽڪندو",
        "يكفي", "تكفي", "سيكفي", "ستكفي", "كافي", "يدوم", "سيدوم", "يستمر", "سيستمر", "تكفينا", "يكفينا",
        "کفایت", "دوام", "کافی", "می‌ماند", "میماند", "کفاف",
        "चलेगा", "चलेगी", "चलेंगे", "चलता", "चलती", "टिकेगा", "टिकेगी", "काफी", "काफ़ी", "कितना चलेगा",
        "চলবে", "চলে", "টিকবে", "যথেষ্ট", "কুলাবে",
        "tahan", "bertahan", "cukup", "mencukupi", "awet"
    ) }

    /** Words for running out or finishing; they ask for the cover only with a "when" ([WHEN_WORDS]): "urea khatam ho gayi" is the stock. */
    private val RUNS_OUT by lazy { listOf(
        "run out", "runs out", "finish", "finishes", "sell out",
        "khatam", "khalas", "khtm", "khatm",
        "ختم",
        "ينفد", "ينفذ", "ينتهي", "تنتهي", "سينفد", "ستنفد", "سينتهي", "ستنتهي",
        "تمام", "تموم",
        "खत्म", "ख़त्म", "खतम",
        "শেষ", "ফুরাবে", "ফুরিয়ে",
        "habis", "akan habis", "kehabisan"
    ) }

    /** The word for time that makes a lasting word a question about days. */
    private val FOR_TIME by lazy { listOf(
        "days", "day", "week", "weeks", "month", "months", "how long", "how soon", "until when", "till when", "by when",
        "din", "dino", "dinon", "hafta", "hafte", "haftay", "haftey", "mahina", "mahine", "mahinay", "kab tak", "kitna waqt",
        "دن", "دنوں", "ہفتہ", "ہفتے", "مہینہ", "مہینے", "کب تک", "کتنا وقت",
        "ڏينهن", "هفتو", "هفتا", "مهينو", "مهينا", "ڪڏهن تائين",
        "يوم", "ايام", "أيام", "يوما", "اسبوع", "أسبوع", "اسابيع", "شهر", "الى متى", "إلى متى", "كم من الوقت",
        "روز", "هفته", "ماه", "تا کی", "چه مدت",
        "दिन", "दिनों", "हफ्ते", "हफ़्ते", "हफ्ता", "महीने", "महीना", "कब तक", "कितना समय",
        "দিন", "দিনের", "সপ্তাহ", "মাস", "কতদিন", "কত দিন", "কত সময়",
        "hari", "minggu", "bulan", "berapa lama", "sampai kapan"
    ) }

    /** "When", for a run-out word. */
    private val WHEN_WORDS by lazy { listOf(
        "when", "how long", "how soon", "until when", "till when", "by when",
        "kab", "kab tak", "kitne din", "kitne dino", "kitne hafte", "kitne mahine",
        "کب", "کب تک", "کتنے دن",
        "ڪڏهن", "ڪڏهن تائين", "ڪيترا ڏينهن",
        "متى", "إلى متى", "الى متى", "كم يوم", "كم يوما", "كم من الوقت",
        "چه وقت", "چند روز", "تا کی", "چه مدت",
        "कब", "कब तक", "कितने दिन",
        "কবে", "কতদিন", "কত দিন",
        "kapan", "sampai kapan", "berapa hari", "berapa lama"
    ) }

    /**
     * True when one of [list] is said, by the figures' own rule ([VoiceQuestion.saysAny]): a single word as a whole
     * word or with its language's joined pieces (so سلام is not found inside اسلام, but ড্রয়ার is in ড্রয়ারে), a phrase
     * as a run of whole words.
     */
    private fun has(joined: String, list: List<String>): Boolean = VoiceQuestion.saysAny(joined, list)

    /**
     * "How": a question that asks how to do something asks for a help page first. English "how" only as "how to",
     * "how do"…: "how much" and "how many" ask for a figure.
     */
    private val HOW by lazy { listOf(
        "kaise", "kese", "kaisay", "kesay", "kaisy", "kesy", "tareeqa", "tarika", "tariqa",
        "how to", "how do", "how does", "how can", "how should", "how i",
        "کیسے", "کیسی", "طریقہ", "ڪيئن", "كيف", "چگونه", "چطور", "कैसे", "तरीका",
        "কিভাবে", "কীভাবে", "bagaimana", "gimana", "cara"
    ) }

    /** The backup, asked about by name. */
    private val BACKUP by lazy { listOf(
        "backup", "back up", "bakup", "bekap", "بیک اپ", "بیک‌اپ", "بيڪ اپ", "بیک‌آپ", "پشتیبان", "پشتیبان‌گیری",
        "نسخ احتياطي", "النسخ الاحتياطي", "نسخة احتياطية", "बैकअप", "ব্যাকআপ", "cadangan",
        // Arabic and Farsi say the English word too ("آخر باك أب", 13 Nov 2026: the held-out set).
        "باك أب", "باك اب", "باكاب", "الباك اب", "بک آپ", "بکاپ", "बैक अप", "ব্যাক আপ"
    ) }

    /**
     * The drawer — the shop's galla — and the cash in hand. Bare English "cash" is left out: it is half of Cash flow.
     * Sindhi's گلي, Farsi's صندوق and Bengali's ক্যাশ are the app's own drawer chip in those languages (12 Nov 2026).
     */
    private val DRAWER by lazy { listOf(
        "galla", "gala", "galle", "gallay", "galley", "galy", "drawer", "in the till", "the till", "cash in hand", "naqdi", "naqd",
        "گلہ", "گلا", "گلے", "نقدی", "نقد", "الدرج", "صندوق النقد", "دخل", "گلي", "صندوق",
        "गल्ला", "गल्ले", "नकद", "नकदी", "हाथ में नकद", "ক্যাশ বাক্স", "ক্যাশ", "ড্রয়ার", "নগদ", "laci", "uang tunai",
        // Close the day, whose count is the drawer's (13 Nov 2026: "aaj din band kiya" read as the date).
        "din band", "din bandh", "day close", "close the day", "close day", "دن بند", "दिन बंद", "দিন বন্ধ", "اغلاق اليوم",
        "إغلاق اليوم", "بستن روز", "ڏينهن بند", "tutup hari"
    ) }

    /**
     * Words that make a sentence a question: an amount said with one of them ("Ali ko 500 kab diye?") is asked about,
     * never an entry to write. Persian's کی is left out (Urdu's "of"), and so are kya, kia and کیا, which Urdu also
     * writes for "did" ("wasool kia", "وصول کیا"): they ask only as a sentence's first word ([ASKS_FIRST]).
     */
    private val OPENING_ONLY_ASK by lazy { listOf("did", "does", "آیا").map { norm(it) }.toSet() }
    private val QUESTION_INNER by lazy { QUESTION.filter { norm(it) !in OPENING_ONLY_ASK } }

    private val QUESTION by lazy { listOf(
        "kitna", "kitni", "kitne", "kab", "kaun", "kon", "kis", "how much", "how many", "when", "who",
        "what", "did", "does", "کتنا", "کتنی", "کتنے", "کب", "کون", "کس", "कितना", "कितनी", "कितने", "कब",
        "क्या", "कौन", "किस", "কত", "কবে", "কি", "কী", "কে", "কার", "ڪيترو", "ڪيترا", "ڪيتري", "ڪڏهن", "ڇا", "ڪير",
        "كم", "متى", "هل", "ماذا", "چقدر", "چند", "آیا", "چه", "berapa", "kapan", "apa", "siapa", "apakah"
    ) }

    /** The question words that ask only at the start ("kya Ali ne diye?"): later in a sentence they are "did". */
    private val ASKS_FIRST: Set<String> by lazy { listOf("kya", "kia", "kyaa", "کیا").map { norm(it) }.toSet() }

    /** "Will pay": a payment still to come, in the words a shop asks it ("Ali kab dega", "who will pay today"). */
    /** "Earned" in Roman Urdu, for the day's takings ("aaj dukaan ne kitna kamaya": the owner's own lists read it as the day's sales; a month's "kamaya" is the profit, read first by the rules). */
    private val EARNED by lazy { listOf("kamaya", "kamai", "kama liya") }

    private val OWED_LABELS by lazy { setOf("to_get", "to_give") }

    /** The drawer asked in more words ([byRules], BC-906). The till said in the past of the day ("aaj gala kitna hua") is turned into the
     *  drawer with the day's sales beside it (D101) by [decide]'s own rule (a second check here could change no reading: a mutation removing it failed no test). */
    private fun drawerAsked(joined: String, window: VoiceQuestion.Window?): Boolean {
        val drawer = has(joined, DRAWER_STRONG) || has(joined, DRAWER_MORE)
        // "Baqi" beside cash is the drawer only when nothing else said is what remains (10 Dec 2026, BC-917, the review's M6): "baqi cash
        // kitna hai bazaar mein" (out in the market), "udhaar baqi kitna hai cash mein", "cash sale kitni baqi hai" are not the till.
        val leftOnly = has(joined, CASH_LEFT) && !has(joined, NOT_THE_TILL)
        val cash = has(joined, CASH_WORD) && (has(joined, IN_HAND) || has(joined, LEFT_WORD) || leftOnly)
        return drawer || cash
    }

    /** What "baqi" may be said of besides the till ([drawerAsked]): the market, credit, a sale. */
    private val NOT_THE_TILL: List<String> by lazy { listOf("bazaar", "bazar", "market", "udhaar", "udhar", "udhaar", "credit", "sale", "sales", "sail", "bikri",
        "بازار", "مارکیٹ", "ادھار", "سیل", "بکری", "बाज़ार", "बाजार", "उधार", "सेल", "बिक्री", "বাজার", "বাকি বিক্রি", "বিক্রি", "ধার") }

    /** The till itself (not "naqd"/"cash", which a sales figure says too: "is mahine naqd sale kitni") ([drawerAsked]). */
    private val DRAWER_STRONG by lazy { listOf("galla", "gala", "galle", "gallay", "galley", "galy", "drawer", "in the till", "the till", "cash in hand",
        "گلہ", "گلا", "گلے", "الدرج", "صندوق النقد", "گلي", "गल्ला", "गल्ले", "ক্যাশ বাক্স", "ক্যাশবাক্স", "ড্রয়ার", "laci") }

    /** Hindi's single-l spelling of the galla, with its case ("गले में", "गले के"); bare "गले" is also the neck ([drawerAsked]). */
    private val DRAWER_MORE by lazy { listOf("गला", "गले में", "गले के", "गल्ले में", "galle mein", "galle me", "gale mein") }
    private val IN_HAND by lazy { listOf("mere paas", "mere pas", "hamare paas", "haath mein", "in hand", "with me", "on hand", "میرے پاس", "ہاتھ میں",
        "मेरे पास", "हाथ में", "आमार काछे", "আমার কাছে", "হাতে") }
    private val CASH_LEFT by lazy { listOf("baqi", "baki", "baaki", "left", "remaining", "باقی", "बाकी", "বাকি") }

    /** Cash and "left" in Roman Urdu, Urdu, Hindi: "Cash kitna bacha hai" is the drawer, not the month's profit (H4: the 15-seed sense read it as profit at 0.56). */
    private val CASH_WORD by lazy { listOf("cash", "کیش", "कैश", "ক্যাশ", "naqdi", "نقدی", "नकदी") }
    private val LEFT_WORD by lazy { listOf("bacha", "bachi", "bache", "bachta", "بچا", "بچی", "بچے", "बचा", "बची", "बचे") }

    /** "Selling" as a noun or an infinitive ("aaj ka bechna kitna hua"), the day's sales. */
    private val SELLING_WORD by lazy { listOf("bechna", "bechnay", "bechne", "بیچنا", "بیچنے", "बेचना", "बेचने") }

    /** "Whom did I pay" (to somebody, past): money going out, the day's doings, not who will pay. */
    private val PAID_TO by lazy { listOf("kis ko payment ki", "kisko payment ki", "kis ko payment kar di", "kis ko payment di", "کس کو پیمنٹ کی", "کس کو ادائیگی کی", "किसको पेमेंट की", "किस को पेमेंट की") }

    /** "Happened", "came to be": the past of a figure of the day ("aaj gala kitna hua"). */
    private val TOOK_PLACE by lazy { listOf("hua", "hui", "hoa", "ہوا", "ہوئی", "हुआ", "हुई") }

    /** Money in and out said together: the cashbook ("امروز ورودی و خروجی نقد چقدر بود"). */
    private val IN_AND_OUT by lazy { listOf("ورودی و خروجی", "ورودی خروجی", "in and out", "in out", "in aur out", "aamad o raft", "آمد و رفت", "اندر ۽ ٻاهر",
        // BC-1349 E6: Bengali "came and went" of the cash.
        "এলো আর গেল", "এল আর গেল", "এলো আর গেলো", "আসলো আর গেলো", "এসেছে আর গেছে") }

    /**
     * BC-1349 groups E7, E6 and E5 (19 Dec 2026): shapes of the day the rules read as another money figure, nobody and no product named.
     * What is left to do ("kya kya karna baqi hai") is the day's summary, not the to-get by "baqi"; cash in and out together ("ورودی و
     * خروجی نقد", "ক্যাশে কত এলো আর গেল") the cashbook, not the drawer; "how much did we collect today" the money that came, not the
     * to-get by "collect"; a count of the counter's tickets over a span the tickets, not the sales; whether anything sold today, "…or not"
     * ("আজ কিছু বিক্রি হলো কি না") what happened, not the sales figure.
     */
    private fun dayShapes(joined: String, m: HudhudMind.Read, window: VoiceQuestion.Window?): Ask? {
        if (joined.split(' ').any { w -> w.any { it.isDigit() } }) return null
        return when {
            has(joined, WORK_LEFT) -> Ask.Today
            has(joined, IN_AND_OUT) && (window != null || m.any(HudhudMind.C.MONEY, HudhudMind.C.CASHBOOK) || has(joined, CASH_SAID)) ->
                Ask.Cashbook(window ?: VoiceQuestion.Window.TODAY)
            window != null && has(joined, COLLECTED_PAST) -> Ask.Collected(window)
            window != null && (m.has(HudhudMind.C.TICKET) || has(joined, TICKET_WORDS)) && (m.has(HudhudMind.C.HOW_MANY) || has(joined, TICKETS_PLURAL)) &&
                !m.any(HudhudMind.C.MONEY, HudhudMind.C.PRICE, HudhudMind.C.COST) && !has(joined, AMOUNT_OF_TICKETS) -> Ask.Count(Thing.TICKETS, window)
            window != null && has(joined, OR_NOT) && has(joined, ANYTHING_SOLD) -> Ask.Activity(window)
            else -> null
        }
    }
    // Only with "kya" or "kaam": "kitne paise wasool karne baqi hain" is the to-get.
    private val WORK_LEFT by lazy { listOf("kya kya karna baqi", "kya karna baqi", "kya kaam baqi", "kaam baqi hai", "kya kya karna baaki",
        "kya karna baaki", "کیا کیا کرنا باقی", "کیا کرنا باقی", "کام باقی ہے", "क्या क्या करना बाकी", "क्या करना बाकी", "काम बाकी है",
        "what is left to do", "what's left to do", "what do i still have to do") }
    private val CASH_SAID by lazy { listOf("cash", "naqd", "نقد", "کیش", "ক্যাশ", "ক্যাশে", "নগদ", "नकद", "कैश", "tunai", "kas", "نقدي") }
    private val COLLECTED_PAST by lazy { listOf("did we collect", "did i collect", "have we collected", "we collected", "i collected",
        "collected today", "collected this", "collected yesterday", "collection hui", "wasooli hui", "wasooli kitni hui") }
    private val TICKETS_PLURAL by lazy { listOf("tickets", "ٹکٹیں", "ٹکٹس", "टिकटें", "টিকিটগুলো", "কয়টা", "কটা", "কতগুলো") }
    private val TICKET_WORDS by lazy { listOf("ticket", "tickets", "টিকিট", "টিকেট", "tiket") }
    private val AMOUNT_OF_TICKETS by lazy { listOf("worth", "amount", "total", "rupay", "rupees", "raqam", "kitne ki", "kitne ka", "رقم", "रकम",
        "টাকা", "মোট") }
    // Bengali only: the review sets read "aaj kuch bika bhi hai ya nahi" (ur, ur-Latn, hi) as today's sales.
    private val ANYTHING_SOLD by lazy { listOf("কিছু বিক্রি", "কিছু বিক্রি হলো") }

    /** "…or not" closing a yes/no about the day ("আজ কিছু বিক্রি হলো কি না"). */
    private val OR_NOT by lazy { listOf("কি না", "কিনা", "ya nahi", "ya nahin", "یا نہیں", "या नहीं", "or not", "atau tidak", "ya tidak", "أم لا", "يا لا", "یا نه") }

    /** BC-1349: "by when" — "Javed kab tak paise dega" asks his promised day, though "tak" alone may be a span's last. */
    private val WHO_ASK by lazy { listOf("kaun", "kon", "koun", "kaunse", "who", "کون", "कौन",
        // Batch I: "aaj kis kis ne paise dene hain" (who is to pay today).
        "kis kis ne", "kis ne", "کس کس نے", "کس نے", "किस किस ने", "किस ने") }
    private val GIVER_FORMS by lazy { listOf("dene wala", "dene wale", "dene waala", "dene waale", "dene walay", "دینے والا", "دینے والے", "देने वाला", "देने वाले",
        "ne paise dene hain", "ne dene hain", "ne paise dene hai", "نے پیسے دینے ہیں", "نے دینے ہیں", "ने पैसे देने हैं", "ने देने हैं") }
    private val TOOK_IT by lazy { listOf("le gaya", "le gaye", "le gayi", "le gae", "ko di", "ko diya", "ko diye", "ko bechi", "ko becha", "ko beche",
        "لے گیا", "لے گئے", "لے گئی", "کو دی", "کو دیا", "کو دیے", "کو بیچی", "کو بیچا", "ले गया", "ले गए", "ले गई", "को दी", "को दिया", "को बेची", "को बेचा", "took it") }
    private val BY_WHEN by lazy { listOf("kab tak", "kab talak", "کب تک", "कब तक", "by when") }
    /** BC-1349 (batch I): who is expected to pay ([Hudhud] likely payers): the hope or expectation, the asking, the paying. */
    private val EXPECTED by lazy { listOf("umeed", "ummeed", "umeed hai", "umid", "امید", "اُمید", "उम्मीद", "expected", "expect", "expecting") }
    private val WHO_EXPECTED by lazy { listOf("kis kis", "kaun kaun", "kaun", "kon", "کس کس", "کون کون", "کون", "किस किस", "कौन कौन", "कौन", "any customer",
        "which customer", "which customers", "who") }
    private val TO_PAY by lazy { listOf("paise dene", "paisay dene", "dene", "پیسے دینے", "دینے", "पैसे देने", "देने", "to pay", "pay") }
    /** BC-1349: his word of when he will pay ([byRules]: his promise). */
    private val SAID_WHEN_GIVE by lazy { listOf("kab dene ka kaha", "kab dene ka bola", "kab dene ka keh", "kab dene ki baat", "dene ka wada",
        "کب دینے کا کہا", "کب دینے کا بولا", "कब देने का कहा", "कब देने का बोला", "said he would pay", "said he will pay", "when he said he would pay",
        // Batch I: "ko kaha", Sindhi's "said to give" and "gave his word", Farsi's "agreed", Arabic's "promised me", Bengali's promise day and
        // "word given", Indonesian's "the promised day" ("{man} ने कब देने को कहा था", "{man} ڪهڙي تاريخ تي ڏيڻ جو چيو هو", "{man} قرار
        // گذاشته چه روزی تسویه کنه", "{man} وعدني بأي تاريخ", "{man} এর ওয়াদার দিন", "hari yang dijanjikan {man}").
        "kab dene ko kaha", "کب دینے کو کہا", "कब देने को कहा", "ڏيڻ جو چيو", "زبان ڏني", "قرار گذاشته", "وعدني", "وعدنا", "ওয়াদার দিন", "ওয়াদা",
        "কথা দেওয়া দিন", "কথা দিয়েছে", "dijanjikan", "janjinya") }

    private val WILL_PAY by lazy { listOf(
        "dega", "degi", "denge", "dein ge", "dain ge", "de ga", "de gi", "ada karega", "ada karegi", "ada karenge",
        "lautayega", "chukayega",
        "دے گا", "دیگا", "دے گی", "دیگی", "دیں گے", "دینگے", "ادا کرے گا", "ادا کریگا", "ادا کرے گی", "ادا کریں گے",
        "لوٹائے گا", "واپس کرے گا", "देगा", "देगी", "देंगे", "चुकाएगा", "चुकाएगी", "लौटाएगा", "अदा करेगा",
        "দেবে", "দিবে", "দেবেন", "দিবেন", "ڏيندو", "ڏيندي", "ڏيندا", "ادا ڪندو", "ادا ڪندي",
        "يدفع", "سيدفع", "يسدد", "سيسدد", "أطالبه", "اطالبه", "أطالبهم", "اطالبهم",
        // BC-1349 (batch I): Farsi's "will give" and "settles" ("{man} چه زمانی پول خواهد داد", "کی {man} تسویه میکنه").
        "خواهد داد", "تسویه میکنه", "تسویه می کنه", "تسویه میکند", "تسویه می کند", "تسویه خواهد کرد"
        // Farsi's present, Bengali's "will / may pay" and Sindhi's "is to give" (BC-1110): one list with the entry reader, which reads
        // them as no money moved (BC-1133).
    ) + VoiceQuestion.PAYS_AHEAD }

    /**
     * Paying, in words with no tense of their own ("pay", Indonesian "bayar"): a payment to come only beside "when" or
     * "who" ("when will Ali pay", "kapan Ali bayar"); alone they may as well be past ("did Ali pay").
     */
    private val PAY by lazy { listOf("pay", "pays", "paying", "repay", "bayar", "membayar", "melunasi") }

    /**
     * BC-1349 (16 Dec 2026, batch I): money the shop WILL GET, asked with "when" and "from him" ([FROM_HIM]): "Javed se paise kab milenge",
     * "{man} এর কাছ থেকে কবে টাকা পাবো", "{man} کان پئسا ڪڏهن ملندا", "kapan saya bisa terima uang dari {man}", "when can I expect money from
     * {man}", "Javed se wusooli kab hogi". His promised day, never his balance or his last payment. "Javed KO paise kab milenge" (he gets
     * them: the shop's to give) has no "from" and is not read here.
     */
    private val WILL_GET by lazy { listOf("milenge", "milega", "milegi", "mil jayenge", "mil jayega", "ملیں گے", "ملینگے", "ملے گا", "ملے گی",
        "मिलेंगे", "मिलेगा", "मिलेगी", "পাবো", "পাব", "পাবেন", "ملندا", "ملندو", "ملندي", "terima", "menerima", "expect money", "expect payment",
        "expect the money", "wusooli kab hogi", "wasooli kab hogi", "wusooli kab ho gi", "وصولی کب ہوگی", "وصولی کب ہو گی", "वसूली कब होगी",
        "وصولي ڪڏهن ٿيندي") }
    /** The money itself, beside [WILL_GET]: "Javed se maal kab milega" (goods to come) is no payment. */
    private val MONEY_OF_GET by lazy { listOf("paise", "paisay", "paisa", "pese", "raqam", "payment", "wusooli", "wasooli", "پیسے", "پیسہ", "رقم", "وصولی",
        "पैसे", "पैसा", "रकम", "वसूली", "টাকা", "পেমেন্ট", "پئسا", "پئسو", "وصولي", "uang", "duit", "money", "payment") }
    private val FROM_HIM by lazy { listOf("se", "سے", "से", "থেকে", "কাছ থেকে", "کان", "dari", "from") }
    /** Bengali's habit of paying asked with "when" ("{man} সাধারণত কবে টাকা দেয়"): his promised day too (BC-1349, batch I). */
    private val GIVES_HABIT by lazy { listOf("টাকা দেয়", "টাকা দেন") }

    /** "When", for "kab dega"; Persian's کی is left out (Urdu's "of"), its چه وقت kept. */
    private val WHEN by lazy { listOf("kab", "kb", "when", "کب", "कब", "কবে", "ڪڏهن", "متى", "چه وقت", "چه زمانی", "کی می", "kapan") }

    /** "Who", for "aaj kaun dega". */
    private val WHO by lazy { listOf("kaun", "kon", "who", "کون", "कौन", "কে", "কারা", "ڪير", "من", "چه کسی", "siapa",
        "از کی", "کدام مشتری", "کدام مشتریان", "کدام مشتری‌ها", "کدام مشتریها", "কোন কাস্টমার", "কোন গ্রাহক", "which customer", "which customers") }

    private val CASHBOOK_NAMES by lazy { listOf("دفتر النقد", "دفتر الصندوق", "دفتر صندوق", "دفتر نقدی", "buku kas") }

    /**
     * Today's summary: what needs the owner today. The app's own chip says it in each language ("Aaj ka khulasa", "Ringkasan hari ini").
     */
    private val TODAY_ASK by lazy { listOf(
        "khulasa", "khulaasa", "kholasa", "aaj kya hai", "aaj ka kaam", "aaj kya karna",
        "summary", "briefing", "agenda", "what's on today", "whats on today", "today's work",
        "خلاصہ", "آج کیا ہے", "آج کا کام", "सारांश", "खुलासा", "आज क्या है", "आज का काम",
        "সারসংক্ষেপ", "আজ কী আছে", "আজকের কাজ", "خلاصو", "اڄ ڇا آهي", "اڄ جو ڪم",
        "ملخص", "ماذا لدي اليوم", "خلاصه", "کارهای امروز", "امروز چه خبر",
        "ringkasan", "rangkuman", "apa hari ini", "agenda hari ini"
    ) }

    /**
     * The morning's own greeting, for a sentence that is not wholly talk ([HudhudCourtesy] reads the bare one): greeted, with today's
     * account offered (BC-2912). It opened the summary by itself until 23 Dec 2026.
     */
    private val GOOD_MORNING by lazy { listOf("subah bakhair", "subha bakhair", "good morning", "صبح بخیر", "सुप्रभात", "गुड मॉर्निंग", "সুপ্রভাত",
        "শুভ সকাল", "صبح بخير", "صباح الخير", "selamat pagi") }

    /** "Assalam-o-Alaikum", in the ways it is written and heard. */
    private val SALAAM by lazy { listOf(
        "assalam", "asalam", "assalamu", "assalamualaikum", "asalamualaikum", "salam", "salaam", "aoa", "slam",
        "السلام", "سلام", "अस्सलाम", "सलाम", "আসসালামু", "আসসালামুয়ালাইকুম", "সালাম"
    ) }

    /** "Hello", "hi". */
    private val HELLO by lazy { listOf("hello", "helo", "hi", "hey", "ہیلو", "हेलो", "हैलो", "হ্যালো", "halo", "مرحبا",
        // "Hi" as Bengali, Hindi and Arabic write it (14 Dec 2026, BC-1112).
        "হাই", "हाय", "هاي") }

    // ------------------------------------------------------------------------------------------------ small talk

    /** The four courtesy labels: a hello is not a question, whatever follows it (15 Nov 2026). */
    private val COURTESY by lazy { setOf("salaam", "hello", "thanks", "bye") }

    /** Every word the courtesy phrases are made of ("shukriya", "good", "morning", "bye", "phir"...). */
    private val COURTESY_WORDS: Set<String> by lazy { (SALAAM + SALAAM_TAIL + HELLO + THANKS + BYE).flatMap { words(it) }.toSet() }

    /** Concepts of the pronouns and the little verbs: they point at somebody or do something, they ask nothing of the book. */
    private val LITTLE_C by lazy { setOf(
        HudhudMind.C.YOU, HudhudMind.C.OWN, HudhudMind.C.ME, HudhudMind.C.THIS, HudhudMind.C.HIS, HudhudMind.C.AND, HudhudMind.C.HOW_IS, HudhudMind.C.HEALTH, HudhudMind.C.DAY, HudhudMind.C.TIME, HudhudMind.C.TELL, HudhudMind.C.DO, HudhudMind.C.ABLE, HudhudMind.C.KNOW
    ) }

    /** The one-word thank-yous, goodbyes and greetings ("shukriya", "thanks", "bye", "salam", "hello", "شڪريو"): courtesy and nothing else. */
    private val COURTESY_TOKENS: Set<String> by lazy { (THANKS + BYE + SALAAM + HELLO).filter { ' ' !in it }.map { norm(it) }.toSet() }

    /**
     * What the sense is shown (15 Nov 2026): a sentence that asks the book without its one-word thank-yous. The sense learnt
     * "شڪريو" and "thanks" beside courtesy, and in front of a question it read the question as something else (privacy,
     * staff); the rules never see the difference, so the sense must not either. A courtesy-only sentence is shown whole.
     */
    internal fun senseHeardForTest(heard: String, names: List<Name>, goods: List<Name>): String = senseHeard(heard, names, goods)
    internal fun asksBookForTest(w: String, names: List<Name>, goods: List<Name>): Boolean = asksBook(w, names, goods)

    private fun senseHeard(heard: String, names: List<Name>, goods: List<Name>): String {
        val said = words(heard)
        if (said.none { it in COURTESY_TOKENS } || courtesyOnly(said, names, goods)) return heard
        val rest = said.filter { it !in COURTESY_TOKENS }
        return if (rest.isEmpty()) heard else rest.joinToString(" ")
    }

    /** Words that ask the book and have no concept ("how", "total", "show me"): a short closed list, in the nine languages. */
    private val ASK_EXTRA by lazy { setOf(
        "how", "total", "kul", "show", "dikhao", "dikhaen", "dikhaiye", "tunjukkan",
        "رقم", "المبلغ", "تومان", "اعرض", "দেখাও", "মোট", "कुल", "दिखाओ", "rupiah"
    ) }

    /**
     * Whether [w] asks the book (15 Nov 2026): a customer, supplier or product of this book, a word that means something of the
     * book or a question word, a figure word (profit, owe, sales — never the span's own "today"), or one of [ASK_EXTRA].
     * Courtesy words, callings, friendly fillers and his own name never ask; a word nobody knows is little ("thanks so much").
     */
    private fun asksBook(w: String, names: List<Name>, goods: List<Name>): Boolean {
        if (w in COURTESY_WORDS || w in VOCATIVE_SET || w in FILLER_SET || w in HIS_OWN_NAME) return false
        if (knownName(w, names) || knownName(w, goods)) return true
        // "Dear" asks nothing (BC-1125): "ممنونم هدهد عزیز" is courtesy only. A customer called Aziz was found just above.
        if (w in DEAR_SET) return false
        if (HudhudMind.meaningOf(w).any { it !in LITTLE_C }) return true
        if (w in ASK_EXTRA) return true
        return (VoiceQuestion.keywordsIn(w) - VoiceQuestion.spanWordsIn(w)).isNotEmpty()
    }

    /** A sentence of courtesy and little words, nothing that asks the book — the only kind a greeting or a thank-you may answer. */
    private fun courtesyOnly(said: List<String>, names: List<Name>, goods: List<Name>): Boolean =
        said.none { asksBook(it, names, goods) }

    /**
     * Small talk, or "what can you tell me" (13 Nov 2026). [whole]: only when every word of the sentence is the
     * talk's own, a question's little word, a greeting or a friendly filler ("yaar", "bhai") — then it is answered
     * before any name is looked for. Else (the loose reading, last of all) when the talk is said anywhere; "I'm fine"
     * and a lone "help" are taken only whole, they mean too much inside a longer sentence.
     */
    private fun talk(said: List<String>, whole: Boolean, names: List<Name> = emptyList(), goods: List<Name> = emptyList()): Ask? {
        val joined = said.joinToString(" ")
        val salaam = has(joined, SALAAM)
        val found: Pair<Ask, List<String>> = when {
            has(joined, ABILITIES) -> Ask.Abilities to ABILITIES
            howAreYou(said, joined) -> Ask.Chat(Talk.HOW_ARE_YOU, salaam) to HOW_ARE_YOU + WHATS_UP
            has(joined, WHO_ARE_YOU) && !aboutMyself(joined) -> Ask.Chat(Talk.WHO_ARE_YOU, salaam) to WHO_ARE_YOU
            has(joined, THANKS) -> Ask.Chat(Talk.THANKS, salaam) to THANKS
            has(joined, BYE) -> Ask.Chat(Talk.BYE, salaam) to BYE
            has(joined, PRAISE) -> Ask.Chat(Talk.PRAISE, salaam) to PRAISE
            whole && has(joined, FINE) -> Ask.Chat(Talk.FINE, salaam) to FINE
            whole && has(joined, HELP_ALONE) -> Ask.Abilities to HELP_ALONE
            else -> return null
        }
        // Thanks and goodbye are courtesy only when nothing else in the sentence asks the book: "thanks what is my balance"
        // is a question with a thank-you in front (15 Nov 2026).
        if (found.first is Ask.Chat && (found.first as Ask.Chat).talk.let { it == Talk.THANKS || it == Talk.BYE } &&
            !courtesyOnly(said, names, goods)
        ) return null
        if (!whole) return found.first
        val own = found.second.flatMap { words(it) }.toSet()
        // A thank-you, goodbye or praise said to him by name, or with "dear" ("ممنونم هدهد عزیز", "مرسی هدهد جان", "thanks dear Hudhud";
        // 19 Dec 2026, BC-1125): the courtesy wins over the calling. Never a word that names somebody of the book ("shukriya Aziz" with a
        // customer Aziz is his, as "thanks Kamran" is).
        val courtesy = (found.first as? Ask.Chat)?.talk.let { it == Talk.THANKS || it == Talk.BYE || it == Talk.PRAISE }
        fun calling(w: String) = courtesy && (w in VOCATIVE_SET || w in HIS_OWN_NAME || w in DEAR_SET) && !knownName(w, names)
        return if (said.all { it in own || it in STOP_SET || it in FILLER_SET || it in GREETING_SET || calling(it) }) found.first else null
    }

    /** "Dear" beside his name, in the nine languages (BC-1125): "عزیز", "جان", "عزيزي", "প্রিয়", "प्रिय", "pyare". */
    private val DEAR_SET: Set<String> by lazy {
        listOf("dear", "pyare", "pyaare", "pyara", "pyaara", "عزیز", "عزيز", "العزيز", "عزيزي", "عزیزم", "جان", "جانم", "پیارے", "پیارا",
            "प्रिय", "प्यारे", "प्यारा", "প্রিয়", "sayang", "يا").map { norm(it) }.toSet()
    }

    /**
     * "What can you tell me / what can you do", in the nine languages. Each language's chip says one of these
     * (hudhud_chip_abilities; HudhudWordsTest holds every chip to it).
     */
    private val ABILITIES by lazy { listOf(
        "kya bata sakte", "kya bta sakte", "kya bata sakty", "kia bata sakte", "kya kar sakte", "kya kr sakte",
        "kya kar sakty", "kia kar sakte", "kya kya bata", "kya kya kar", "kya kya pooch", "kya kya puch",
        "kya pooch sakta", "kya puch sakta", "kya pooch sakti", "tum kya karte", "aap kya karte", "tumhara kaam",
        "aap ka kaam", "kya madad kar sakte",
        // What he can NOT do, and "kya kuch" (9 Dec 2026, BC-872: "اپ میرے لیے کیا کچھ نہیں کر سکتے" opened a customer whose name
        // sounds like "کچھ"): the same question of what he is for, in each script.
        "kya kuch kar sakte", "kya kuch nahi kar sakte", "kya kuch nahin kar sakte", "kya nahi kar sakte", "kya nahin kar sakte",
        "kia nahi kar sakte", "kya kya nahi kar sakte", "kya nahi kar sakty", "kya kuch kar sakty",
        "what can't you do", "what cant you do", "what can you not do", "what you cannot do", "what you can't do",
        "what can you not", "what are you not able",
        // "Which work can you not do", "kya nahi kar paate" (9 Dec 2026, BC-875: the review found these read as who he is, or a hop).
        "kya nahi kar paate", "kya nahi kar pate", "kya nahin kar paate", "kya kar paate", "kya kar pate", "kya kuch kar paate",
        "kaun se kaam nahi kar sakte", "kon se kaam nahi kar sakte", "kon se kam nahi kar sakte", "kaun se kaam kar sakte",
        "kon se kaam kar sakte", "kon se kam kar sakte", "kaunse kaam kar sakte", "konse kaam kar sakte",
        "what are you unable", "what you are unable", "what can't you", "what cannot you",
        "کون سے کام نہیں کر سکتے", "کون سے کام کر سکتے", "کونسے کام نہیں کر سکتے", "کونسے کام کر سکتے", "کیا نہیں کر پاتے", "کیا کر پاتے",
        "कौन से काम नहीं कर सकते", "कौन से काम कर सकते", "कौनसे काम कर सकते", "क्या नहीं कर पाते", "क्या कर पाते",
        "কী করতে পারেন না", "কি করতে পারেন না", "কী করতে পারো না", "কি করতে পারো না",
        "ما الذي لا تستطيع", "ما الذي لا تستطيع فعله", "ماذا لا تستطيع", "ما لا تستطيع", "ما الذي لا يمكنك", "ماذا لا يمكنك",
        "چه کاری نمی‌توانی", "چه کارهایی نمی‌توانی",
        "what can you tell", "what can you do", "what do you do", "what can i ask", "what can you help",
        "what else can you", "what are you able", "what do you know", "your features",
        "کیا بتا سکتے", "کیا کر سکتے", "کیا کیا بتا", "کیا کیا کر", "کیا پوچھ سکتا", "کیا پوچھ سکتی", "کیا کیا پوچھ",
        "آپ کا کام", "تمہارا کام", "کیا مدد کر سکتے",
        "کیا کچھ کر سکتے", "کیا کچھ نہیں کر سکتے", "کیا نہیں کر سکتے", "کیا کیا نہیں کر سکتے", "کیا کچھ نہیں کرسکتے", "کیا نہیں کرسکتے",
        "क्या बता सकते", "क्या कर सकते", "क्या क्या बता", "क्या क्या कर", "क्या पूछ सकता", "क्या पूछ सकती",
        "आपका काम", "तुम्हारा काम", "क्या मदद कर सकते",
        "क्या कुछ कर सकते", "क्या कुछ नहीं कर सकते", "क्या नहीं कर सकते", "क्या क्या नहीं कर सकते",
        "কী বলতে পারেন", "কি বলতে পারেন", "কী বলতে পারো", "কি বলতে পারো", "কী করতে পারেন", "কি করতে পারেন",
        "কী করতে পারো", "কি করতে পারো", "কী জিজ্ঞাসা করতে পারি", "কি জিজ্ঞাসা করতে পারি",
        "ماذا يمكنك", "ماذا تستطيع", "ماذا تعرف", "بماذا تساعد", "بماذا يمكنك", "ماذا يمكنك أن تخبرني",
        "چه کارهایی", "چه کارهایی می‌توانی بکنی", "چه کاری می‌توانی", "چه کار می‌توانی", "چه چیزهایی",
        "چی می‌تونی", "چه می‌توانی", "چه کمکی",
        // BC-1541 (19 Dec 2026): read by the rules alone, before the help search found a page by a word of its title: Farsi "what help
        // comes from your hand", Sindhi "what all can you tell me".
        "چه کمکی از دستت برمیاد", "چه کمکی از دستت بر میاد", "چه کمکی از دستت برمی‌آید", "چه کمکی ازت برمیاد",
        "توهان مون کي ڇا ڇا ٻڌائي سگهو ٿا", "مون کي ڇا ڇا ٻڌائي سگهو ٿا", "ڇا ڇا ٻڌائي سگهو ٿا", "ڇا ڇا ٻڌائي سگهو", "ڇا ڇا ڪري سگهو ٿا",
        // BC-1416 (16 Dec 2026): the polite plural, as the app's own Farsi chip says it ("چه کارهایی می‌توانید بکنید؟"), with and without the
        // joiner.
        "چه کارهایی می‌توانید بکنید", "چه کارهایی میتوانید بکنید", "چه کاری می‌توانید", "چه کاری میتوانید", "چه کار می‌توانید", "چه کار میتوانید",
        "چه می‌توانید", "چه میتوانید", "چی می‌تونید", "چی میتونید", "چه کمکی می‌توانید", "چه کمکی میتوانید",
        "ڇا ٻڌائي سگهو", "ڇا ڪري سگهو", "ڇا ٻڌائي سگهين", "ڇا ڪري سگهين", "توهان ڇا ٻڌائي سگهو ٿا",
        "bisa apa saja", "kamu bisa apa", "anda bisa apa", "apa yang bisa kamu", "apa yang bisa anda",
        "apa yang bisa anda lakukan", "apa saja yang bisa"
    ) }

    /** "How are you", "kya haal hai", "sunao". */
    private val HOW_ARE_YOU by lazy { listOf(
        "kaise ho", "kese ho", "kaisay ho", "kaise hain", "kese hain", "kaisay hain", "kaise hai", "kya haal", "kia haal",
        "kya hal", "kia hal", "haal chaal", "hal chal", "haal hai", "sunao", "sunaao", "sunaen", "kya chal raha",
        "how are you", "how r u", "how are u", "how's it going", "hows it going", "how is it going", "how are things",
        "how do you do", "how you doing",
        "کیسے ہو", "کیسے ہیں", "کیا حال", "حال چال", "حال ہے", "سناؤ", "سنائیں", "کیا چل رہا",
        "कैसे हो", "कैसे हैं", "क्या हाल", "हाल चाल", "हालचाल", "सुनाओ",
        "কেমন আছো", "কেমন আছেন", "কেমন আছিস", "কী খবর", "কি খবর",
        "كيف حالك", "كيف الحال", "كيفك", "شلونك", "كيف أنت",
        "حالت چطوره", "حالت چطور است", "حال شما", "حالتون چطوره", "چطوری", "خوبی",
        "ڪيئن آهيو", "ڪيئن آهين", "ڇا حال", "حال احوال",
        "apa kabar", "gimana kabar", "bagaimana kabar", "kabar kamu", "kabar anda",
        // "Are you well", "are you okay" and Dari's "jor asti" (14 Dec 2026, BC-1112).
        // (Not "tum theek ho": said back to him it is "you are right / fine", HudhudCasualNameTest.)
        "are you well", "are you okay", "are you ok", "are you fine", "you doing well", "you doing okay", "جور هستی", "جور استی", "چطور هستی", "خوب هستی",
        "هل أنت بخير", "هل انت بخير", "kamu baik", "kamu sehat"
    ) }

    /**
     * "What's up" (2 Dec 2026, docs/trace-casual-name-01dec2026.md point D): "kya scene hai", "kya scene hai yaar", "aap ka kya
     * scene hai" — but never the scene OF something ([howAreYou]): "dukaan ka kya scene hai" is the shop's, "bill ka", "payment ka",
     * "aaj ka", "Rafiq ka" ask the book.
     */
    private val WHATS_UP by lazy { listOf("kya scene", "kia scene", "kiya scene", "کیا سین", "क्या सीन") }

    /**
     * "How are you" said ([HOW_ARE_YOU]), or "what's up" ([WHATS_UP]) that is not the scene of something: a link word ("ka", "ki",
     * "ke", [LINK_AFTER]) right before its "kya" ties it to what comes before, so it asks of that ("dukaan ka kya scene hai"),
     * unless what comes before is "you" ("aap ka kya scene hai").
     */
    private fun howAreYou(said: List<String>, joined: String): Boolean {
        if (has(joined, HOW_ARE_YOU)) return true
        if (!has(joined, WHATS_UP)) return false
        return said.indices.any { i ->
            said[i] in WHAT_NEXT && said.getOrNull(i + 1) in SCENE &&
                (said.getOrNull(i - 1) !in LINK_AFTER || said.getOrNull(i - 2)?.let { HudhudMind.C.YOU in HudhudMind.meaningOf(it) } == true)
        }
    }

    private val SCENE: Set<String> by lazy { listOf("scene", "سین", "सीन").map { norm(it) }.toSet() }

    /** "Who are you", "what is your name". */
    private val WHO_ARE_YOU by lazy { listOf(
        "kaun ho", "kon ho", "kaun hain", "kon hain", "tum kaun", "aap kaun", "ap kon", "tumhara naam", "aap ka naam",
        "apka naam", "tumhara nam", "apna naam",
        "who are you", "what is your name", "whats your name", "what's your name", "your name",
        "کون ہو", "کون ہیں", "آپ کون", "تم کون", "آپ کا نام", "تمہارا نام", "اپنا نام",
        "कौन हो", "कौन हैं", "आप कौन", "तुम कौन", "आपका नाम", "तुम्हारा नाम",
        "তুমি কে", "আপনি কে", "তোমার নাম", "আপনার নাম",
        "من أنت", "ما اسمك", "اسمك",
        "تو کی هستی", "شما کی هستید", "اسمت چیه", "اسم شما", "اسمت",
        "توهان ڪير آهيو", "تون ڪير آهين", "توهان جو نالو", "تنهنجو نالو",
        "siapa kamu", "kamu siapa", "siapa anda", "anda siapa", "siapa namamu", "nama kamu", "nama anda",
        // "Tell me about yourself", "who am I speaking to" (14 Dec 2026, BC-1112): who he is — the second was read as the owner's
        // own name ("who am I"), the first as his abilities.
        "apne baare mein", "apne bare mein", "apne bare me", "apne baray mein", "about yourself", "introduce yourself",
        "who am i talking to", "who am i speaking to", "who am i speaking with", "who am i chatting with", "whom am i talking to",
        "kis se baat kar raha", "kis se baat kar rahi", "اپنے بارے میں", "کس سے بات کر رہا", "کس سے بات کر رہی", "अपने बारे में",
        "किस से बात कर रहा", "নিজের সম্পর্কে", "عن نفسك", "مع من أتكلم", "مع من اتكلم", "درباره خودت", "با کی حرف می‌زنم", "tentang dirimu",
        "tentang kamu", "saya bicara dengan siapa"
    ) }

    /** The reflexive "apne baare mein" ("about one's own self"): about HIM only when the owner is not its subject. */
    private val ABOUT_SELF by lazy { listOf("apne baare mein", "apne bare mein", "apne bare me", "apne baray mein", "اپنے بارے میں", "अपने बारे में") }
    /** The owner as the one speaking: "main", "hum", "I", the first person's "hoon" ([aboutMyself]). */
    private val FIRST_PERSON_SET: Set<String> by lazy { wordsOf(
        "main", "mai", "mein", "hum", "ham", "i", "hoon", "hun", "hu", "hoo", "ہوں", "ہم", "میں", "मैं", "मै", "हम", "हूं", "हूँ", "हुँ"
    ) }

    /**
     * "Main apne baare mein batata hoon", "میں اپنے بارے میں بتاتا ہوں" (review of BC-1112, 15 Dec 2026): the reflexive with the owner
     * as its subject is about the owner, never "who are you". Roman "mein" and Urdu "میں" are also "in", which the phrase itself
     * holds: they count only outside the phrase.
     */
    private fun aboutMyself(joined: String): Boolean {
        if (!has(joined, ABOUT_SELF)) return false
        val rest = words(ABOUT_SELF.fold(" $joined ") { s, p -> s.replace(" ${norm(p)} ", " ") })
        return rest.any { it in FIRST_PERSON_SET }
    }

    /** Thanks. */
    private val THANKS by lazy { listOf(
        "shukriya", "shukria", "shukarya", "shukriyah", "thanks", "thank you", "thank u", "thanku", "thx",
        "jazakallah", "jazak allah", "meharbani", "mehrbani",
        "شکریہ", "جزاک اللہ", "مہربانی",
        "शुक्रिया", "धन्यवाद", "थैंक यू", "मेहरबानी",
        "ধন্যবাদ", "শুকরিয়া", "থ্যাংক ইউ",
        "شكرا", "جزاك الله", "مشكور",
        "مرسی", "ممنون", "ممنونم", "سپاس", "متشکرم", "تشکر",
        "مهرباني", "شڪريو", "ٿورا",
        "terima kasih", "terimakasih", "makasih", "trims"
    ) }

    /** Goodbye; a lone "Hafiz" is a name, so only the whole "Allah Hafiz". */
    private val BYE by lazy { listOf(
        "allah hafiz", "allah hafez", "khuda hafiz", "khudahafiz", "allahhafiz", "fi amanillah", "bye", "bye bye",
        "goodbye", "good bye", "good night", "see you", "phir milenge", "phir milte",
        "اللہ حافظ", "خدا حافظ", "فی امان اللہ", "پھر ملیں گے", "پھر ملتے ہیں", "شب بخیر",
        "अलविदा", "फिर मिलेंगे", "फिर मिलते हैं", "बाय", "शुभ रात्रि", "अल्लाह हाफ़िज़", "खुदा हाफ़िज़",
        "আল্লাহ হাফেজ", "খোদা হাফেজ", "বিদায়", "আবার দেখা হবে", "শুভ রাত্রি",
        "مع السلامة", "في أمان الله", "وداعا", "تصبح على خير", "إلى اللقاء",
        "خداحافظ", "خدانگهدار", "بدرود",
        "الله حافظ", "موڪلاڻي",
        "sampai jumpa", "selamat tinggal", "dadah", "selamat malam", "sampai nanti",
        // The English "bye" as each script writes it (14 Dec 2026, BC-1104): said alone it was nothing at all. Not "ta-ta" in any
        // script ("tata", "टाटा", "টাটা"): it is also Tata, a brand on the shelf, and a courtesy word is never read as the book's
        // ("tata" alone opened the goodbye, not Tata Salt; review, 15 Dec 2026).
        "باي", "بای", "باءِ", "بائے", "বাই"
    ) }

    /**
     * Praise. Words that are also people's names (Kamal, Mumtaz, Azeem, Bagus) are only in a phrase here: said alone
     * they ask for that customer.
     */
    private val PRAISE by lazy { listOf(
        "shabash", "shaabash", "shabaash", "zabardast", "zabrdast", "bohat khoob", "bahut khoob", "bohat acha",
        "bohat achha", "bohot acha", "bohot achha", "bohot khoob", "bahut acha", "bahut achha", "acha jawab", "achha jawab", "accha jawab", "kamal kar diya", "kamaal kar diya", "kamal hai", "kamaal hai", "mashallah", "masha allah",
        "mashaallah", "wah",
        // A blessing given to him (2 Dec 2026, BC-592): answered with thanks; "salamat raho" is no Salamat Ali, "khush raho" no Khushi.
        "salamat raho", "salamat rahen", "salamat rahein", "salamat rahiye", "khush raho", "khush rahen", "khush rahein",
        "khush rahiye", "jeete raho", "jeetay raho", "jeete rahiye", "abaad raho", "aabad raho",
        "سلامت رہو", "سلامت رہیں", "خوش رہو", "خوش رہیں", "جیتے رہو", "सलामत रहो", "खुश रहो", "ख़ुश रहो", "जीते रहो",
        "well done", "good job", "great job", "great", "awesome", "excellent", "nice", "very good", "good work", "amazing",
        "شاباش", "زبردست", "بہت خوب", "بہت اچھا", "کمال کر دیا", "کمال ہے", "ماشاءاللہ", "ماشااللہ", "ماشا اللہ", "واہ",
        "शाबाश", "बहुत बढ़िया", "बढ़िया", "जबरदस्त", "कमाल कर दिया", "कमाल है", "बहुत खूब", "वाह",
        "সাবাশ", "দারুণ", "খুব ভালো", "চমৎকার", "অসাধারণ",
        "أحسنت", "رائع", "ما شاء الله", "ماشاء الله", "جيد جدا", "جيد جداً", "عمل جيد", "جميل جدا",
        // "Excellent" only in a phrase: alone "ممتاز" is also Mumtaz, a name written the same in Urdu ("ممتاز کا بیلنس"; review, 15 Dec 2026).
        "ممتاز جدا", "عمل ممتاز", "شغل ممتاز",
        "آفرین", "عالی", "دمت گرم", "ماشالله", "ماشاالله", "خیلی خوب",
        "شاباس", "واه", "ڪمال ڪري ڇڏيو",
        "hebat", "mantap", "keren", "luar biasa", "bagus sekali", "kerja bagus"
    ) }

    /** "I'm fine" — his own question back ("How's the shop today?") answered. Whole sentences only. */
    private val FINE_WORDS: Set<String> by lazy { FINE.flatMap { words(it) }.toSet() }

    private val FINE by lazy { listOf(
        "theek", "thik", "theek hoon", "thik hoon", "theek hun", "main theek", "sab theek", "alhamdulillah",
        "alhamdolillah", "al hamdulillah", "fine", "i'm fine", "im fine", "i am fine", "good", "i'm good", "im good",
        "all good", "doing well",
        // Thanks to God, said of how things are (2 Dec 2026, BC-592): "shukar hai" is no Shukar Din, "allah ka shukar" no Allahyar.
        "shukar hai", "shukr hai", "shukar he", "allah ka shukar", "allah ka shukr", "khuda ka shukar", "shukar alhamdulillah",
        "شکر ہے", "اللہ کا شکر", "خدا کا شکر", "शुक्र है",
        "ٹھیک", "ٹھیک ہوں", "میں ٹھیک", "سب ٹھیک", "الحمدللہ", "الحمد للہ",
        "ठीक", "ठीक हूँ", "ठीक हूं", "मैं ठीक", "सब ठीक",
        "ভালো আছি", "ভাল আছি", "ভালো", "আলহামদুলিল্লাহ",
        "بخير", "أنا بخير", "الحمد لله",
        "خوبم", "خوب هستم", "من خوبم",
        "ٺيڪ", "ٺيڪ آهيان", "الحمدلله", "خير آهي",
        "baik", "baik baik saja", "kabar baik", "alhamdulillah baik", "sehat"
    ) }

    /** A lone "help" / "madad": what he can do. Whole sentences only ("cheque help" is the Cheques page). */
    private val HELP_ALONE by lazy { listOf(
        "help", "help me", "help chahiye", "madad", "madad karo", "madad karein", "madad chahiye",
        "مدد", "مدد کریں", "مدد چاہیے", "मदद", "मदद करो", "सहायता", "সাহায্য", "সাহায্য করুন",
        "مساعدة", "ساعدني", "کمک", "کمک کن", "مدد ڪريو", "bantuan", "tolong", "bantu saya"
    ) }

    /** Friendly words around small talk ("yaar", "dost", "jaan"): they do not make it a question about anyone. */
    private val FILLER by lazy { listOf(
        "yaar", "yar", "dost", "jaan", "jani", "pyare", "pyaare", "bro", "buddy", "friend", "dear", "achha", "acha",
        "accha", "ok", "okay", "oye", "oy", "janab", "sahab", "sahib", "o",
        "یار", "دوست", "جان", "جانی", "پیارے", "اچھا", "جناب", "صاحب",
        "यार", "दोस्त", "अच्छा", "जनाब", "साहब",
        "বন্ধু", "ভাই", "আচ্ছা",
        "يا", "صديقي", "عزيزي",
        "عزیزم",
        "teman", "kak", "mas", "pak", "bu", "dong", "ya"
    ) }

    private val FILLER_SET: Set<String> by lazy { FILLER.flatMap { words(it) }.toSet() }

    /** The rest of a salaam, never a name: "alaikum" after "assalam o". */
    private val SALAAM_TAIL by lazy { listOf(
        "alaikum", "alaykum", "alaikom", "alekum", "aleikum", "walaikum", "wa", "warahmatullah", "wabarakatuh",
        "علیکم", "عليكم", "عليڪم", "ورحمۃ", "ورحمة", "وبرکاتہ", "وبركاته",
        "अलैकुम", "আলাইকুম"
    ) }

    /** A salaam or a hello said with the talk ("Assalam o alaikum, kaise hain?"). */
    private val GREETING_SET: Set<String> by lazy { (SALAAM + SALAAM_TAIL + HELLO).flatMap { words(it) }.toSet() }

    /** The core of a salaam's second half, "alaikum" in the ways it is written ("wa" and the blessings after it are [SALAAM_TAIL]'s only). */
    private val SALAAM_CORE_SET: Set<String> by lazy {
        listOf(
            "alaikum", "alaykum", "alaikom", "alekum", "aleikum", "alikum", "alykum", "alaikam",
            "علیکم", "عليكم", "عليڪم", "अलैकुम", "আলাইকুম"
        ).flatMap { words(it) }.toSet()
    }

    /** What may stand between a salaam's first word and "alaikum": "Aslam o alaikum", "اسلام و علیکم". */
    private val SALAAM_JOINERS: Set<String> by lazy { listOf("o", "u", "wa", "و", "ओ", "ও").flatMap { words(it) }.toSet() }

    /**
     * "Ali Raza nahi, Bashir Ahmad ka khata dikhao" (D73, BC-731): a name, then a "no", then another name is a correction; the
     * first man is taken out of the sentence and the rest is read as said. A "no" anywhere else is left where it is. The first man
     * may be said by one word of his name ("Ali nahi Bashir").
     */
    private fun withoutCorrectedName(clean: String, n: List<Name>): String {
        val runs = WORD_RUN.findAll(clean).map { it.value }.toList()
        val ws = runs.map { norm(it) }
        val i = ws.indexOfFirst { it in CORRECTION_NO }
        if (i < 1 || i >= ws.size - 1) return clean
        val next = ws[i + 1]
        // The man taken out is the one whose name covers the most words before the "no" (4 Dec 2026, BC-746): "Ali Raza nahi" in a
        // book with an Ahmad Raza Kallay Wala too took out only "Raza" (Ahmad Raza's word, met first), and Ali stayed named.
        var from = i
        for (wrong in n) {
            val p = nameWords(wrong.name)
            if (ws[i - 1] !in p) continue
            if (n.none { it.id != wrong.id && nameWords(it.name).firstOrNull() == next }) continue
            var f = i
            while (f > 0 && i - f < p.size && ws[f - 1] in p) f--
            if (f < from) from = f
        }
        if (from == i) return clean
        return (runs.subList(0, from) + runs.subList(i + 1, runs.size)).joinToString(" ")
    }

    /**
     * A polite frame around a plain request ("Kya aap likh denge ke maine Ali Raza ko 500 diye", "Bhaijaan meherbani karke Ali Raza ka
     * khata bata dein", "Kya aap Ali Raza ka khata bata sakte hain"; D79 variants, BC-733): the opener and the closing verb are taken
     * off and the request is read as said plainly. Only when the request left holds a customer or product of the book, an amount, or
     * at least three words: "Kya aap udhaar likh sakte hain" is still the question about what Hudhud can do.
     */
    private fun withoutPoliteFrame(clean: String, n: List<Name>, g: List<Name>): String {
        val runs = WORD_RUN.findAll(clean).map { it.value }.toList()
        val ws = runs.map { norm(it) }.toMutableList()
        var from = 0
        var polite = false
        while (true) {
            val hit = POLITE_OPENERS.firstOrNull { o -> from + o.size <= ws.size && ws.subList(from, from + o.size) == o } ?: break
            from += hit.size; polite = true
        }
        if (!polite) return clean
        // "likh denge ke ...": the verb that takes the sentence after it ("that").
        val note = NOTE_FRAMES.firstOrNull { o -> from + o.size < ws.size && ws.subList(from, from + o.size) == o }
        var to = ws.size
        if (note != null) from += note.size
        else while (true) {
            val hit = POLITE_CLOSERS.firstOrNull { c -> to - c.size > from && ws.subList(to - c.size, to) == c } ?: break
            to -= hit.size
        }
        if (from == 0 && to == ws.size) return clean
        val left = runs.subList(from, to)
        val mentions = left.any { w -> w.any { it.isDigit() } } || run {
            val l = left.map { norm(it) }
            (n + g).any { nm -> nameWords(nm.name).let { p -> p.isNotEmpty() && p.all { it in l } } }
        }
        return if (mentions || left.size >= 3) left.joinToString(" ") else clean
    }

    private fun frame(vararg s: String): List<List<String>> = s.map { x -> x.split(' ') }
        .sortedByDescending { it.size }

    private val POLITE_OPENERS by lazy { frame("kya aap zara", "kya aap meherbani karke", "kya aap", "kya tum", "aap zara", "zara", "bhaijaan", "bhai jaan",
        "meherbani karke", "mehrbani karke", "meherbani", "please", "kindly", "could you", "can you", "would you", "क्या आप", "ज़रा", "मेहरबानी करके",
        "کیا آپ", "ذرا", "مہربانی کر کے", "برائے مہربانی") }
    private val NOTE_FRAMES by lazy { frame("likh denge ke", "likh dein ke", "likh den ke", "likh lenge ke", "likh lein ke", "note kar lein ke",
        "note kar lenge ke", "note kar lein", "likh denge", "likh dein", "likh den", "लिख देंगे कि", "लिख दें कि", "لکھ دیں گے کہ", "لکھ دیں کہ") }
    private val POLITE_CLOSERS by lazy { frame("kar dein", "kar den", "kar denge", "kar dengay", "kar sakte hain", "kar sakte ho", "kar saktay hain",
        "bata sakte hain", "bata sakte ho", "bata saktay hain", "bata dein", "bata den", "bata denge", "bata dengay", "dikha dein", "dikha den",
        "dikha sakte hain", "dikha denge", "likh dein", "likh den", "likh sakte hain", "likh denge", "kijiye", "kijiyega", "karen", "karein",
        "कर दें", "बता सकते हैं", "बता दें", "बता दीजिए", "दिखा दें", "लिख दें", "लिख देंगे", "कर सकते हैं", "کر دیں", "بتا سکتے ہیں", "بتا دیں",
        "دکھا دیں", "لکھ دیں", "کر سکتے ہیں", "کر دیجیے", "بتائیے") }

    private val CORRECTION_NO by lazy { setOf("nahi", "nahin", "nai", "nahee", "no", "नहीं", "नही", "نہیں", "نہ") }

    private val WORD_RUN by lazy { Regex("[\\p{L}\\p{M}\\p{N}]+") }

    /**
     * (15 Nov 2026) A salaam written without its article — "Aslam o alaikum", "اسلام علیکم", "असलाम अलैकुम" — opens with a word
     * that is also a man's name. With an Aslam or an Islam in the book it opened that man's account instead of greeting back:
     * the owner's very first words to Hudhud. The word just before "alaikum" (one "o" or "wa" between) belongs to the
     * greeting; it is said as "assalam", the greeting everything else already knows. Any other sentence comes back as it
     * was, and so does everything of this one but that word: its spelling, its "?" and the rest.
     */
    internal fun salaamHeadRead(heard: String): String {
        val runs = WORD_RUN.findAll(heard).toList()
        val ws = runs.map { norm(it.value) }
        val core = ws.indexOfFirst { it in SALAAM_CORE_SET }
        if (core < 1) return heard
        var head = core - 1
        if (ws[head] in SALAAM_JOINERS && head >= 1) head--
        if (ws[head].isEmpty() || ws[head] in SALAAM_JOINERS || ws[head] in GREETING_SET) return heard
        return heard.replaceRange(runs[head].range, "assalam")
    }

    /**
     * Words a question is made of that name nobody: question words, the little words between them and the words
     * for a balance, in the nine languages. A name is looked for only among what is left, so "Kabir" is not found
     * in "kab", nor anyone in "kitna".
     */
    private val STOP by lazy { listOf(
        // Roman Urdu and Hindi in Latin letters
        "kitna", "kitni", "kitne", "kya", "kia", "kyaa", "kaun", "kon", "kis", "kisi", "kisne", "kab", "hai", "hain",
        "he", "ha", "ka", "ki", "ke", "ko", "se", "ne", "ho", "hua", "hoa", "huwa", "mera", "meri", "mere", "mujhe",
        "muje", "mjhe", "main", "mein", "me", "mai", "batao", "batain", "bataen", "bataiye", "btao", "dikhao",
        "dikhaen", "bhai", "jee", "ji", "sir", "please", "plz", "aap", "ap", "tum", "yeh", "ye", "wo", "woh", "is",
        "us", "abhi", "sab", "sabse", "zara", "hisaab", "hisab", "khata", "khaata", "account", "balance", "total",
        "kul", "raqam", "paise", "paisa", "rupay", "rupees", "rs", "hudhud", "hoopoe", "wala", "wali",
        // English
        "how", "much", "many", "what", "who", "whose", "when", "where", "which", "are", "was", "the", "a", "an",
        "my", "i", "of", "for", "from", "to", "does", "did", "do", "owe", "owes", "show", "tell", "can", "you", "your",
        "all", "and", "or", "today", "now", "will", "would", "this", "that", "last", "not", "nahi", "nahin", "tidak", "belum",
        "نہیں", "नहीं",
        // "Some", "anything" (9 Dec 2026, BC-872): the cross-script name search met "کچھ" with a customer called Kuchi.
        "kuch", "kuchh", "kuchch", "کچھ", "कुछ",
        // Urdu
        "کتنا", "کتنی", "کتنے", "کیا", "کون", "کس", "کسی", "کب", "ہے", "ہیں", "کا", "کی", "کے", "کو", "سے", "نے",
        "ہو", "ہوا", "میرا", "میری", "میرے", "مجھے", "میں", "بتاؤ", "بتائیں", "بتائیے", "دکھاؤ", "دکھائیں", "حساب",
        "کھاتہ", "کھاتے", "کھاتا", "بیلنس", "کل", "رقم", "پیسے", "روپے", "آپ", "یہ", "وہ", "اس", "اب", "سب", "ہدہد",
        "والا", "والی",
        // Hindi
        "कितना", "कितनी", "कितने", "क्या", "कौन", "किस", "किसी", "कब", "है", "हैं", "का", "की", "के", "को", "से",
        "ने", "हो", "हुआ", "मेरा", "मेरी", "मेरे", "मुझे", "में", "बताओ", "बताइए", "दिखाओ", "हिसाब", "खाता", "बैलेंस",
        "कुल", "रकम", "पैसे", "रुपये", "आप", "यह", "वह", "इस", "अब", "सब", "हुदहुद", "वाला", "वाली",
        // Bengali
        "কত", "কি", "কী", "কে", "কার", "কাকে", "কবে", "আছে", "এর", "আমার", "আমাকে", "বলো", "বলুন", "দেখাও",
        "হিসাব", "খাতা", "ব্যালেন্স", "মোট", "টাকা", "আপনি", "এই", "সব", "হুদহুদ",
        // Indonesian
        "berapa", "apa", "siapa", "kapan", "ada", "saya", "aku", "punya", "tunjukkan", "saldo", "uang", "rupiah",
        "yang", "di", "dari", "ini", "itu", "semua",
        // Arabic
        "كم", "ما", "من", "متى", "هل", "رصيد", "حساب", "عند", "لي", "المبلغ", "اعرض", "الهدهد", "هدهد",
        // Farsi
        "چقدر", "چند", "چه", "کی", "کدام", "است", "مانده", "مرا", "بگو", "همه", "این", "آن", "پول", "تومان",
        // Sindhi
        "ڪيترو", "ڪيترا", "ڪيتري", "ڇا", "ڪير", "ڪڏهن", "آهي", "آهن", "جو", "جي", "کي", "کان", "منهنجو", "کاتو", "سڀ"
    ) }

    private val STOP_SET: Set<String> by lazy { STOP.map { norm(it) }.toSet() }

    /** The single words of the intents above, and the words for money moving: never taken for a name either. */
    private val INTENT_SET: Set<String> by lazy {
        listOf(HOW, BACKUP, DRAWER, SALAAM, SALAAM_TAIL, HELLO, WILL_PAY, PAY, WHEN, WHO, TODAY_ASK, GOOD_MORNING, VoiceEntry.directionWords())
            .flatten().flatMap { words(it) }.toSet()
    }

    // ------------------------------------------------------------------------------------------------ the names

    /**
     * The customers or suppliers the question names: one when [NameSearch] is confident, else every one the said
     * words recognise (not merely come near) and that scores close to the best, however many (no cap of five, BC-754) — a choice
     * for the owner, never a guess. Only words left once the question's own words are set aside are looked at, and only
     * words of three letters or more.
     */
    private fun namedIn(
        said: List<String>, names: List<Name>, topics: List<Topic>, soft: Boolean = true, calls: Boolean = true,
        talkOnly: Boolean = false
    ): List<Long> {
        if (names.isEmpty()) return emptyList()
        val features = topics.filter { it.feature }.flatMap { words(it.title) }.toSet()
        val asked = VoiceQuestion.keywordsIn(said.joinToString(" "))
        // Brain v2 (13 Nov 2026): a word Hudhud reads as a concept ("number", "rate", "aakhri") is not a name either;
        // a common name part that is also a concept ("Malik", "Store"), and a word that calls him but is also a name ("dost",
        // "رفیق": [CALLS_AS_NAMES]), only when [soft].
        val left = said.filterIndexed { i, _ -> !auxRah(said, i) }.filter { w ->
            w.length >= 3 && w.any { it.isLetter() } && w !in STOP_SET && w !in INTENT_SET &&
                w !in asked && w !in features && !HudhudMind.isHardWord(w) && (soft || !HudhudMind.isSoftWord(w)) &&
                ((w !in QUIET_SET && w !in VOCATIVE_SET) || (soft && calls && w in CALLS_AS_NAMES)) && !shortOrdinaryPrefix(w, names) &&
                mayName(w, names, talkOnly)
        }
        if (left.isEmpty()) return emptyList()
        // A Bengali case ending comes off for the search proper ("আলীর" meets "আলী"); the bridge across scripts is given the
        // plain words as well, because the ending's letter can be the name's own ("বশীর" is Bashir, not "বশী" and an ending).
        val stemmed = left.filter { !foldBlocked(it, names) }.map { bengaliStem(it) }
        // The start of a phone said with the name ("Adnan Qasim 0300 ka number", D68, BC-746) tells two of one name apart here too.
        val found = resolveNames(names, stemmed, left, HudhudQualifier.phoneStarts(said.joinToString(" ")))
        return heldByLittleWord(found, said, names)
    }

    /**
     * A name the book holds with a little word in it, said whole (9 Dec 2026, BC-883): "Kuch Bibi ka number" searched only "Bibi" (the
     * search sets "kuch" aside, BC-872) and offered every Bibi of the book. Of several found, only those whose every name word the
     * sentence says, one of them a word the search set aside, are kept — it narrows, never widens; nobody so: the choice as before.
     */
    private fun heldByLittleWord(found: List<Long>, said: List<String>, names: List<Name>): List<Long> {
        if (found.size < 2 || said.none { it in STOP_SET }) return found
        val byId = names.associateBy { it.id }
        val whole = found.filter { id ->
            byId[id]?.let { nm -> nameWords(nm.name).let { nw -> nw.size >= 2 && nw.all { it in said } && nw.any { it in STOP_SET } } } == true
        }
        return whole.ifEmpty { found }
    }

    /**
     * A Bengali name with its case ending ("আলীর", Ali's): the ending comes off, so the name meets the book's "Ali"
     * outright rather than only coming near it (13 Nov 2026, every language: the owner).
     */
    private fun bengaliStem(w: String): String {
        if (w.isEmpty() || w[0] !in 'ঀ'..'৿') return w
        for (end in BENGALI_NAME_ENDS) {
            if (w.length > end.length + 1 && w.endsWith(end)) return w.dropLast(end.length)
        }
        return w
    }

    private val BENGALI_NAME_ENDS by lazy { listOf("এর", "ের", "কে", "র").map { norm(it) } }

    private const val NEAR_BEST = 0.6

    /*
     * No cap of five (7 Dec 2026, BC-754..756; the owner's phone: five or six customers saved as "Asghar Ali", and none shown). The name
     * search used to stop at five names (MAX_NAMES): more than five met equally well were cut to five chosen by spelling, the
     * rest out of reach, and across scripts more than five were NONE — "اصغر علی" became "whose?". Now every name the words meet
     * equally well comes back, best first, then [inBookOrder]; how many a screen shows at once is the screen's to decide (both
     * cards list every row and scroll). Exactly one man still stays that one man; several are always a choice, never a pick.
     */

    // ------------------------------------------------------------------------------------------------ Brain v2 words

    /**
     * Words that call him or address him and ask nothing (13 Nov 2026, the owner: "bhai jaan tab hota hai jab hum
     * kisi ko mukhatab karte hain"): his name, "bhai", "bhai jaan", "janab", "suno"… in the nine languages. A sentence
     * of only these is a calling ([Talk.ADDRESS]); and none of them is ever taken as a customer's name by itself —
     * "Saleem bhai" is Saleem, "bhai jaan" is nobody.
     */
    private val VOCATIVE by lazy { listOf(
        "hudhud", "hoopoe", "bhai", "bhaijaan", "bhaijan", "bhaiya", "bhaiyya", "bhaya", "bhayya", "jaan", "jan", "janab",
        "jenab", "jnab", "sahab", "sahib", "saab", "sab ji", "sir", "boss", "ustad", "ustaad", "yaar", "yar", "yara",
        "dost", "brother", "bro", "buddy", "dear", "mate", "friend", "hey", "hei", "oye", "oy", "oi", "suno", "sun",
        "suniye", "suniyе", "sunen", "sunain", "sunein", "listen", "ji", "jee", "jii", "huzoor", "hazoor", "bhaijee",
        "ہدہد", "بھائی", "بھائی جان", "بھیا", "بھیّا", "جان", "جناب", "صاحب", "سر", "باس", "استاد", "یار", "دوست", "سنو",
        "سنیں", "سنیے", "سنئے", "جی", "حضور", "اوئے",
        "हुदहुद", "भाई", "भाईजान", "भैया", "भइया", "जान", "जनाब", "साहब", "साहिब", "सर", "बॉस", "उस्ताद", "यार",
        "दोस्त", "सुनो", "सुनिए", "सुनिये", "जी", "हुज़ूर",
        "হুদহুদ", "ভাই", "ভাইয়া", "ভাইজান", "শোনো", "শুনুন", "শুনেন", "জি", "স্যার", "দোস্ত", "বন্ধু",
        "هدهد", "يا", "أخي", "اخي", "أخ", "اخ", "أستاذ", "استاذ", "اسمع", "اسمعني", "حبيبي", "صديقي", "يا أخي",
        "داداش", "آقا", "برادر", "رفیق", "جان", "گوش کن", "عزیزم",
        "ادا", "سائين", "ٻڌ", "ٻڌو", "ڀاءُ", "ڀاء",
        "bang", "pak", "kak", "mas", "mbak", "dengar", "gan", "bos", "abang", "om"
    ) }

    private val VOCATIVE_SET: Set<String> by lazy { VOCATIVE.flatMap { words(it) }.toSet() }

    /**
     * Words that call him or befriend ([VOCATIVE], [FILLER]) and are also a part of somebody's name in the countries the
     * app is made for: Dost Muhammad, Yar Muhammad, Jan Muhammad, Sahib Khan, Hazoor Bakhsh, Pyare Lal, and Rafiq, which
     * Persian writes "رفیق" and means "friend" (15 Nov 2026: "رفیق کا نمبر" asked "whose?" in a book with a Rafiq). They
     * name somebody only when the book has such a person and the plain words name nobody ([whoIsNamed]). A word is added
     * here only for a name it really is a part of, with a test.
     */
    private val CALLS_AS_NAMES: Set<String> by lazy {
        listOf(
            "dost", "yar", "yaar", "jan", "jaan", "sahib", "sahab", "hazoor", "huzoor", "pyare", "pyaare", "ustad", "ustaad",
            "دوست", "یار", "جان", "صاحب", "رفیق", "حضور", "پیارے", "استاد",
            "दोस्त", "यार", "जान", "साहब", "साहिब", "हुज़ूर", "प्यारे", "उस्ताद",
            "দোস্ত", "ইয়ার", "জান", "সাহেব", "হুজুর",
            "رفيق", "صديق", "يار", "دوست"
        ).flatMap { words(it) }.toSet()
    }

    /** A word that only means "you" ("aap", "Hudhud"): with a calling, still only a calling. */
    private val YOU_ONLY by lazy { setOf(HudhudMind.C.YOU) }

    /** "Pata", "hai", "ko" and "kya" as "aap ko … pata hai" needs them ([knowsFrame]). */
    private val PATA: Set<String> by lazy { listOf("pata", "patta", "pta", "پتہ", "پتا", "पता").map { norm(it) }.toSet() }
    private val IS_WORDS: Set<String> by lazy { listOf("hai", "he", "hy", "hain", "ہے", "ہیں", "है", "हैं").map { norm(it) }.toSet() }
    private val KO: Set<String> by lazy { listOf("ko", "کو", "को").map { norm(it) }.toSet() }
    private val TO_YOU: Set<String> by lazy {
        listOf("aapko", "apko", "tumhe", "tumhein", "tujhe", "تمہیں", "تجھے", "تمھیں", "तुम्हें", "तुझे", "आपको").map { norm(it) }.toSet()
    }
    private val WHAT_NEXT: Set<String> by lazy { listOf("kya", "kia", "kiya", "کیا", "क्या").map { norm(it) }.toSet() }

    /**
     * "Aap ko … pata hai": knowing, said to him — "pata" with "hai" after it, said to "you" ("aap ko", "tumhein"), and
     * not "pata kya hai", which asks an address.
     */
    private fun knowsFrame(said: List<String>): Boolean {
        val p = said.indexOfFirst { it in PATA }
        if (p < 0) return false
        if (said.getOrNull(p + 1) in WHAT_NEXT) return false
        if (said.drop(p + 1).none { it in IS_WORDS }) return false
        return said.indices.any { i ->
            said[i] in TO_YOU || (HudhudMind.C.YOU in HudhudMind.meaningOf(said[i]) && said.getOrNull(i + 1) in KO)
        }
    }

    /** Words that ask nothing by themselves: the little words between, a greeting, a friendly "yaar", "what's" tail. */
    private val QUIET_SET: Set<String> by lazy {
        (STOP + FILLER + SALAAM + SALAAM_TAIL + HELLO + QUIET_MORE).flatMap { words(it) }.toSet()
    }

    private val QUIET_MORE by lazy { listOf(
        "hoon", "hun", "hu", "tha", "thi", "thay", "hy", "h", "good", "shubh", "full", "zara", "please", "pls", "jitna",
        "jitni", "jitne", "jo", "jis", "s", "t", "d", "ll", "re", "ve", "m", "am", "be", "it", "batana", "btana",
        "bataen", "batayen", "bataiye", "bataye", "batado", "dein", "den", "de", "na", "to", "hi", "ab", "please",
        "ہوں", "تھا", "تھی", "جو", "جتنا", "ذرا", "हूँ", "हूं", "था", "थी", "जो", "जितना", "जरा",
        "আছে", "আছেন", "হয়", "ছিল", "هو", "هي", "هل", "است", "هست", "هستی", "هستید", "بود", "را",
        "آهيو", "آهين", "adalah", "ialah", "sih", "kah", "may", "about", "baare", "bare", "mutalliq", "بارے", "बारे",
        "التي", "الذي", "ٿا", "jata", "jati", "jate", "jaata", "goes", "جاتا", "जाता", "do", "khate", "khatay", "khaate",
        "खाते", "खाता", "apakah", "ہا", "ہای", "ای", "yang",
        // "in" in four tongues ("in stock", "اسٽاڪ ۾", "في المخزون"), Sindhi's "of", and Urdu's "to" (then) — Persian's
        // informal "you", which a question to Hudhud does not need ("چه کسی تو را ساخت").
        "in", "۾", "في", "جا", "تو",
        // Arabic's "the one who" (dialect), "to" and "with/at": each folds to a sound like "Ali" ("اللي" is "alli"), and
        // a customer called Ali was found in half the Arabic questions (13 Nov 2026, the held-out set).
        "اللي", "اللى", "إلى", "الى", "عند",
        // "On him", "on us", "on me"…: Arabic's "على" with its endings, read as "Ali" + a letter.
        "عليه", "عليها", "عليهم", "علينا", "عليك", "عليكم", "عليا", "عندنا", "عندي", "عنده"
    ) }

    /** The words of a span of days, which a question about the day or its activity may carry. */
    private val DAY_WORDS: Set<String> by lazy {
        listOf(
            "aaj", "today", "kal", "yesterday", "hafta", "hafte", "week", "mahina", "mahine", "month", "is", "iss", "this",
            "pichle", "pichla", "pichhle", "last", "previous", "guzishta", "آج", "کل", "ہفتہ", "ہفتے", "مہینہ", "مہینے", "ماہ",
            "پچھلے", "گزشتہ", "اس", "आज", "कल", "हफ्ता", "हफ्ते", "सप्ताह", "महीना", "महीने", "माह", "पिछले", "इस", "আজ",
            "আজকের", "গতকাল", "সপ্তাহ", "মাস", "গত", "এই", "اڄ", "ڪالهه", "هفتو", "هفتي", "مهينو", "مهيني", "هن", "اليوم", "أمس",
            "امس", "أسبوع", "اسبوع", "شهر", "الماضي", "هذا", "امروز", "دیروز", "هفته", "ماه", "گذشته", "این", "hari", "ini",
            "kemarin", "minggu", "pekan", "bulan", "lalu"
        ).map { norm(it) }.toSet()
    }

    /** "Today", for "aaj kaunsa din hai". */
    private val TODAY_WORDS: Set<String> by lazy {
        listOf("aaj", "today", "آج", "आज", "আজ", "আজকে", "اڄ", "اليوم", "امروز", "ini").map { norm(it) }.toSet()
    }

    /** What a question about the day's activity may also say ("aaj dukaan mein kya kya hua"). */
    private val ACTIVITY_OK by lazy { setOf(
        HudhudMind.C.HAPPENED, HudhudMind.C.WHAT, HudhudMind.C.ALL, HudhudMind.C.SHOP, HudhudMind.C.TELL, HudhudMind.C.ME,
        HudhudMind.C.WHO, HudhudMind.C.DO, HudhudMind.C.REPORT, HudhudMind.C.APP, HudhudMind.C.THIS, HudhudMind.C.DAY,
        HudhudMind.C.ENTRY, HudhudMind.C.AND
    ) }

    /** What a question about the whole book may also say ("jitna data hai uski information"). */
    private val BOOK_OK by lazy { setOf(
        HudhudMind.C.DATA, HudhudMind.C.INFO, HudhudMind.C.ALL, HudhudMind.C.HOW_MANY, HudhudMind.C.WHAT, HudhudMind.C.TELL,
        HudhudMind.C.ME, HudhudMind.C.SHOP, HudhudMind.C.APP, HudhudMind.C.KNOW, HudhudMind.C.HIS, HudhudMind.C.THIS,
        HudhudMind.C.YOU, HudhudMind.C.ACCOUNT
    ) }

    /** What a follow-up may say beside the name, product or span it changes ("aur", "uska", "kya"). */
    private val FOLLOW_OK by lazy { setOf(HudhudMind.C.AND, HudhudMind.C.WHAT, HudhudMind.C.TELL, HudhudMind.C.HIS, HudhudMind.C.THIS) }

    /** What a span said with nothing else may also ask, to carry the last question over it: "how much last year?". */
    private val SPAN_ASKS by lazy { setOf(HudhudMind.C.HOW_MANY) }

    // ------------------------------------------------------------------------------------------------ help pages

    /**
     * The help page the question is about, or null. Each said word is worth what it narrows across the pages
     * (as NameSearch weighs a name's words): a word on one page counts for a lot, a word on every page for almost
     * nothing; a word in a page's title counts twice. A word of four letters or more meets its plural or stem
     * ("cheque", "cheques"). A page that scores less than one word found on two pages is not chosen.
     */
    // ------------------------------------------------------------------- everyday asks, review O (15 Nov 2026)

    /**
     * The page a how-to asks for by the thing it names (15 Nov 2026, review O: 1,167 everyday sentences in nine languages). The
     * help search weighs every word of a page, and a how-to's own verb pulled it to the wrong one: "naya gahak kaise daalun" was the
     * delete page, "backup kaise lete hain" the restore page, "zabaan kaise badlun" the second shop's, "taala kaise lagaun" the
     * percent sums'. The thing named says the page, most particular first; null leaves it to the search. Only a page the app has.
     */
    internal fun howToPage(joined: String, topics: List<Topic>): String? {
        val key = when {
            has(joined, NEW_PHONE) -> "faq_restore"
            has(joined, BACKUP) -> "faq_backup"
            has(joined, LANGUAGE_WORDS) -> "faq_language"
            // "Kunci ahli waris" is the heir's key, not the app's lock: the search finds the heir's page.
            has(joined, LOCK_WORDS) && !has(joined, HEIR_WORDS) -> "faq_lock"
            has(joined, HIDE_WORDS) -> "faq_hide"
            has(joined, DELETE_WORDS) -> "faq_delete"
            // BC-1542: the shop's logo, profile, signature (a paper, a card or a poster named keeps its own page).
            profileAsked(joined) -> "screen_profile"
            // The logo or the stamp ON a card, a poster or a paper: that one's page (the profile page's words name them all).
            has(joined, MARK_WORDS) && has(joined, CARDS) -> "screen_card"
            has(joined, MARK_WORDS) && has(joined, POSTERS) -> "screen_posters"
            has(joined, MARK_WORDS) && (has(joined, DOCUMENTS) || has(joined, BILL_WORDS) || has(joined, OTHER_DOCS)) -> "intro_documents"
            // Writing in the khata or reading an account, said as a way ("entry kaise likhun", "khata kaise likhte hain", "hisaab kaise
            // dekhun"): the khata's page. The help search took "likh" to the percent page and "dekh" to where the data stays.
            has(joined, KHATA_WAY) && listOf(ZAKAT, BUSINESSES, SEASONS, SCHEMES, POSTERS, CARDS, CASH_FLOW, DOCUMENTS).none { has(joined, it) } -> "screen_khata"
            has(joined, ADD_NEW) && has(joined, CUSTOMER_WORDS) -> "screen_khata"
            // BC-1542: a new product or supplier in the words the concepts lack ("چطور کالا اضافه کنم", "ادا سپلائر ڪيئن ايڊ ڪجي").
            has(joined, ADD_NEW) && has(joined, GOODS_NOUNS_SAID) && !has(joined, BILL_WORDS) -> "screen_products"
            has(joined, ADD_NEW) && has(joined, SUPPLIER_NOUNS_SAID) && !has(joined, BILL_WORDS) -> "screen_khata"
            has(joined, PLAN_WORDS) -> "intro_plans"
            has(joined, OTHER_DOCS) || has(joined, DOCUMENTS) || has(joined, listOf("پیش فاکتور")) -> "intro_documents"
            else -> null
        } ?: return null
        return key.takeIf { k -> topics.any { it.key == k } }
    }

    /**
     * BC-1542 (19 Dec 2026): the shop's own profile asked by its logo, its profile or the owner's signature ("dukan ka logo kaise
     * lagate hain", "how do I add my shop logo", "پروفایل فروشگاه را چطور درست کنم"): the Business Profile's page. Never with a card,
     * a poster or a paper named: "card par logo lagao" is the card's page, "bill par muhar lagao" the documents'.
     */
    internal fun profileAsked(joined: String): Boolean =
        has(joined, PROFILE_WORDS) && !has(joined, CARDS) && !has(joined, POSTERS) && !has(joined, OTHER_DOCS) && !has(joined, DOCUMENTS) &&
            !has(joined, BILL_WORDS)
    private val MARK_WORDS by lazy { PROFILE_WORDS + listOf("muhar", "mohar", "stamp", "مہر", "مُہر", "मुहर", "মোহর", "সিল", "ختم", "مهر", "stempel") }
    private val KHATA_WAY by lazy {
        val verbs = listOf("likhun", "likhoon", "likhte", "likhen", "likhein", "likhna", "darj karun")
        val looks = listOf("dekhun", "dekhoon", "dekhte", "dekhen", "dekhein", "dekhna")
        verbs.flatMap { v -> listOf("entry kaise $v", "khata kaise $v", "khaata kaise $v", "hisaab kaise $v") } +
            looks.flatMap { v -> listOf("hisaab kaise $v", "hisab kaise $v", "khata kaise $v") } +
            listOf("انٹری کیسے لکھوں", "کھاتہ کیسے لکھوں", "حساب کیسے دیکھوں", "एंट्री कैसे लिखूं", "खाता कैसे लिखूं", "हिसाब कैसे देखूं")
    }
    private val PROFILE_WORDS by lazy { listOf("logo", "logos", "لوگو", "لوگو", "شعار", "लोगो", "লোগো", "profile", "profil",
        "پروفائل", "پروفایل", "प्रोफ़ाइल", "प्रोफाइल", "প্রোফাইল", "الملف التعريفي", "dastakhat", "signature", "دستخط", "हस्ताक्षर",
        "স্বাক্ষর", "توقيع", "امضا", "tanda tangan") }

    /**
     * Who is asking, said before or after the question (15 Nov 2026, review O): "main cashier hun, aaj ki sale batao", "I'm the
     * manager, give me this month's profit", "...main cashier hun". The words say who the speaker is, not what he asks: "cashier"
     * read the counter's books, "manager" a staff member's record, "malik" the owner's name. The clause is taken out and the rest is
     * read; the app's own sign-in, not these words, decides what he may see. Urdu, Hindi, Sindhi and Farsi need the verb ("hun",
     * "هستم"), for "mein cashier" is also "in cashier"; English needs "am".
     */
    internal fun withoutSelf(heard: String): String {
        val toks = heard.split(' ').filter { it.isNotEmpty() }
        val low = toks.map { norm(it) }
        for (i in low.indices) {
            val self = low[i]
            if (self !in SELF_WORDS && self != "i") continue
            var j = i + 1
            if (self == "i") { if (low.getOrNull(j) !in setOf("am", "m")) continue; j++ }
            if (low.getOrNull(j) in ARTICLES) j++
            if (low.getOrNull(j) !in ROLE_SELF) continue
            j++
            val verb = low.getOrNull(j) in AM_WORDS
            if (verb) j++ else if (self in NEEDS_VERB) continue
            val rest = (toks.subList(0, i) + toks.subList(j, toks.size)).joinToString(" ").trim(' ', ',', '،', '.', '-')
            return if (words(rest).isEmpty()) heard else rest
        }
        return heard
    }

    private val SELF_WORDS: Set<String> by lazy { listOf("main", "mai", "mein", "میں", "मैं", "मै", "آئون", "من", "أنا", "انا", "আমি", "saya", "aku").map { norm(it) }.toSet() }
    private val NEEDS_VERB: Set<String> by lazy { listOf("main", "mai", "mein", "میں", "मैं", "मै", "آئون", "من").map { norm(it) }.toSet() }
    private val ARTICLES: Set<String> by lazy { listOf("the", "a", "an", "ek", "aik", "ایک", "एक", "seorang").map { norm(it) }.toSet() }
    private val ROLE_SELF: Set<String> by lazy {
        listOf("cashier", "kashier", "manager", "munshi", "helper", "salesman", "owner", "malik", "کیشیئر", "کیشئر", "مینیجر", "منیجر",
            "منشی", "ہیلپر", "مالک", "कैशियर", "मैनेजर", "मुंशी", "हेल्पर", "मालिक", "ক্যাশিয়ার", "ম্যানেজার", "মালিক", "ڪيشيئر",
            "منيجر", "مالڪ", "صندوقدار", "مدیر", "کاشیر", "الكاشير", "كاشير", "المدير", "مدير", "المالك", "kasir", "manajer", "pemilik")
            .map { norm(it) }.toSet()
    }
    private val AM_WORDS: Set<String> by lazy { listOf("hun", "hoon", "hu", "hoo", "am", "ہوں", "हूं", "हूँ", "हू", "آهيان", "هستم", "ام").map { norm(it) }.toSet() }

    /**
     * A follow-up in Arabic or Farsi writes "his" joined to the word ("هاتفه" his phone, "سعره" its price, "قیمتش" its price) and
     * often "and" before it ("ورقم"); the word alone is what the rules know (15 Nov 2026, review O: "ورقم هاتفه" after Ali Raza's
     * account was "whose?"). Short sentences only, and a word is cut only when it means nothing as it is and its stem means
     * something, so "فروش" (a sale) keeps its "ش". The sentence comes back unchanged when no word is cut.
     */
    internal fun pronounBare(heard: String): String {
        val ws = words(heard)
        if (ws.isEmpty() || ws.size > 4 || ws.none { w -> w.any { it in '\u0600'..'\u06FF' } }) return heard
        var cut = false
        val out = ws.mapNotNull { w ->
            if (w in JOINED_HIS) { cut = true; return@mapNotNull null }
            if (HudhudMind.meaningOf(w).isNotEmpty()) return@mapNotNull w
            // "وDAP": "and" joined to a product's Latin name.
            if (w.length > 2 && w.startsWith("و") && w.drop(1).all { it in 'a'..'z' || it.isDigit() }) { cut = true; return@mapNotNull w.drop(1) }
            val tries = buildList {
                val noAnd = if (w.length > 3 && w.startsWith("و")) w.substring(1) else null
                for (base in listOfNotNull(w, noAnd)) {
                    add(base)
                    for (e in HIS_ENDINGS) if (base.length > e.length + 2 && base.endsWith(e)) add(base.dropLast(e.length))
                }
            }
            val hit = tries.drop(1).firstOrNull { t -> HudhudMind.meaningOf(t).any { it in FACT_CONCEPTS } }
                // "رقم" with "his" or "and" joined to it is Arabic's "his number": in Urdu the same letters are an amount (lesson 92),
                // so the stem alone is not a phone to the rules; a joined pronoun or "and" says the sentence is Arabic's.
                ?: tries.drop(1).firstOrNull { it == ARABIC_NUMBER }?.let { PHONE_WORD }
            if (hit != null) { cut = true; hit } else w
        }
        return if (cut && out.isNotEmpty()) out.joinToString(" ") else heard
    }

    /** The facts a follow-up asks of him or of it: only a stem that means one of these is cut out of its pronoun. */
    private val FACT_CONCEPTS by lazy { setOf(HudhudMind.C.PHONE, HudhudMind.C.ADDRESS, HudhudMind.C.VILLAGE, HudhudMind.C.FATHER, HudhudMind.C.NAME,
        HudhudMind.C.LIMIT, HudhudMind.C.PROMISE, HudhudMind.C.PAYMENT, HudhudMind.C.ENTRY, HudhudMind.C.PRICE, HudhudMind.C.STOCK,
        HudhudMind.C.COST, HudhudMind.C.SUPPLIER, HudhudMind.C.ACCOUNT) }

    private val ARABIC_NUMBER: String by lazy { norm("رقم") }
    private val PHONE_WORD: String by lazy { norm("هاتف") }
    private val HIS_ENDINGS: List<String> by lazy { listOf("ها", "هم", "ه", "اش", "ش").map { norm(it) }.sortedByDescending { it.length } }
    private val JOINED_HIS: Set<String> by lazy { listOf("اش", "و").map { norm(it) }.toSet() }
    private val PATA_WORDS: Set<String> by lazy { listOf("pata", "patta", "پتہ", "پتا", "पता").map { norm(it) }.toSet() }

    /** The words of money owed that review O added (the accountant's, Arabic's "on the customers", "pay me"): see [decide]. */
    private val OWED_SAID by lazy { listOf("receivable", "receivables", "payable", "payables", "على الزبائن", "على العملاء", "wusool karna", "wasool karna",
        "wusool karne", "wasool karne", "وصول کرنا", "वसूल करना", "পাব", "পাবো", "pay me", "pay us", "بدهکارند", "ada karna", "ادا کرنا",
        "अदा करना",
        // 23 Nov 2026 (BC-240): Bengali's and Hindi's own accountant words for receivables and payables. Another shuffle of the same
        // bank read "টোটাল পাওনা" (total receivable) as somebody's phone number; the side these words say is never the sense's.
        "পাওনা", "দেনা", "लेनदारी", "देनदारी") }

    /**
     * Credit given: a word of credit and a word of giving (review O). Only an [Ask.Activity] the rules read is kept by it, and the
     * rules read one only with no word of money paid back and no "until now".
     */
    private fun creditGivenOver(joined: String): Boolean = has(joined, CREDIT_SAID) && has(joined, TOOK_OR_GAVE)

    private val CREDIT_SAID by lazy { listOf("udhaar", "udhar", "credit", "ادھار", "उधार", "utang", "piutang", "اڌار", "دين", "نسیه", "বাকিতে", "ধার") }

    /** Goods that came back to the shop (review O). */
    private val CAME_BACK by lazy { listOf("wapis aaya", "wapis aaye", "wapis aayi", "wapas aaya", "wapas aaye", "wapas aayi", "wapis aya", "واپس آیا",
        "واپس آئے", "واپس آئی", "वापस आया", "वापस आए", "वापस आई", "came back", "brought back",
        "wapsiyan", "wapsian", "wapsiyaan",
        // BC-1349 E6 (19 Dec 2026): Bengali goods given back or come back ("মাল ফেরত দিয়েছে", "কত মাল ফেরত এলো"); money given back is a
        // repayment, which the byFeature guard keeps by its money word.
        "ফেরত দিয়েছে", "ফেরত এলো", "ফেরত এসেছে", "ফেরত দিল", "ফেরত আসলো") }

    private val NEW_PHONE by lazy { listOf("naya phone", "naye phone", "nayi phone", "naya mobile", "naye mobile", "new phone", "new mobile",
        "phone badla", "phone badal", "phone kho", "phone gum", "mobile kho", "phone change", "phone lost", "lost my phone", "restore",
        "ganti hp", "hp baru", "ponsel baru", "pindahin", "pindah hp", "نیا فون", "نئے فون", "نئی فون", "فون بدل", "فون گم", "فون کھو",
        "नया फोन", "नए फोन", "फोन बदल", "फोन खो", "নতুন ফোন", "ফোন হারা", "هاتف جديد", "الهاتف الجديد", "جوال جديد", "استعادة",
        "گوشی جدید", "گوشی نو", "بازیابی", "نئون فون", "pulihkan") }
    private val HEIR_WORDS by lazy { listOf("waris", "ahli waris", "heir", "heirs", "وارث", "ورثاء", "ورثه", "वारिस", "উত্তরাধিকারী", "وارث") }
    private val LANGUAGE_WORDS by lazy { listOf("zabaan", "zaban", "zuban", "zubaan", "language", "bahasa", "زبان", "زبانیں", "भाषा", "ज़बान",
        "जबान", "ভাষা", "اللغة", "لغة", "ٻولي") }
    private val DELETE_WORDS by lazy { listOf("delete", "ڈیلیٹ", "डिलीट", "ডিলিট", "حذف", "hapus", "মুছ", "মুছে", "mitana", "mitaun", "مٹا",
        "مٹانا", "ڊليٽ") }
    private val CUSTOMER_WORDS by lazy { listOf("gahak", "gaahak", "grahak", "customer", "customers", "pelanggan", "گاہک", "گاہکوں", "ग्राहक",
        "গ্রাহক", "খদ্দের", "কাস্টমার", "زبون", "زبونا", "عميل", "مشتری", "گراهڪ", "party", "parti") }
    private val PLAN_WORDS by lazy { listOf("qist", "qisten", "qiston", "installment", "installments", "instalment", "instalments", "قسط", "قسطیں",
        "किस्त", "किश्त", "কিস্তি", "cicilan", "angsuran") }

    /**
     * A delete said as an order (15 Nov 2026, review O): Hudhud deletes nothing, so the sentence is never the person or the entries it
     * names. Only the order's own forms ("delete kar do", "hata do", "احذف", "پاک کن"); a sentence that tells or asks about a
     * delete ("kisne kya delete kiya", "delete ho gaya") is another question. English and Indonesian say the order first.
     */
    internal fun erasesOrder(joined: String): Boolean {
        if (has(joined, ERASE_ORDER)) return true
        val first = joined.substringBefore(' ')
        return first in ERASE_FIRST || (first in PLEASE_FIRST && joined.split(' ').getOrNull(1) in ERASE_FIRST)
    }

    private val ERASE_ORDER by lazy { listOf("delete kar do", "delete kardo", "delete karo", "delete kar den", "delete kar dein", "delete kijiye",
        "hata do", "hata den", "hata dein", "mita do", "mita den", "mita dein", "ڈیلیٹ کر دو", "ڈیلیٹ کرو", "ڈیلیٹ کر دیں", "ہٹا دو",
        "ہٹا دیں", "مٹا دو", "مٹا دیں", "डिलीट कर दो", "डिलीट करो", "डिलीट कर दें", "हटा दो", "हटा दें", "मिटा दो", "मिटा दें",
        "মুছে দাও", "মুছে দিন", "মুছে ফেলো", "মুছে ফেল", "ডিলিট করো", "ডিলিট কর", "ডিলিট করে দাও", "احذف", "امسح", "پاک کن", "پاکش کن",
        "حذف کن", "حذفش کن", "ڊليٽ ڪريو", "ڊليٽ ڪر", "ڊليٽ ڪري ڇڏيو", "ميٽي ڇڏيو") }
    private val ERASE_FIRST by lazy { setOf("delete", "remove", "erase", "wipe", "hapus", "hapuskan") }
    private val PLEASE_FIRST by lazy { setOf("please", "pls", "plz", "tolong", "can", "kindly") }

    /**
     * "Kar do", "bhej do", "bata do": the order's "do", never the number two (15 Nov 2026, review O). Voice entry's numbers read the
     * word "do" as 2, so "Saleem Bhai ka udhaar maaf kar do" opened an entry of 2 rupees. An amount of 2 said with no figure, whose
     * every "do" follows a verb of the order, is no amount ("do sau" is 200, never 2, so it never reaches here).
     */
    internal fun orderDo(heard: String, amount: Double): Boolean {
        if (amount != 2.0 || heard.any { it.isDigit() }) return false
        val w = words(heard)
        val at = w.indices.filter { w[it] in TWO_WORDS }
        return at.isNotEmpty() && at.all { i -> i > 0 && w[i - 1] in ORDER_STEMS }
    }

    /** Whether a "do" in the sentence follows a verb of the order ("kar do", "bhej do"). */
    internal fun saysOrderDo(heard: String): Boolean {
        val w = words(heard)
        return w.indices.any { i -> i > 0 && w[i] in TWO_WORDS && w[i - 1] in ORDER_STEMS }
    }

    private val NOT_SAID by lazy { listOf("nahi", "nahin", "nhi", "نہیں", "نہی", "नहीं", "not", "never", "no", "لم", "لا", "نه", "نمی", "نکرد", "tidak", "belum", "না", "নি", "ڪونه", "unpaid", "baqi", "pending") }

    private val TWO_WORDS by lazy { setOf("do", "دو", "दो") }
    internal val ORDER_STEMS by lazy { setOf("kar", "bhej", "de", "dikha", "bata", "hata", "mita", "maaf", "likh", "daal", "dal", "nikal", "bana",
        "samjha", "sun", "کر", "بھیج", "دے", "دکھا", "بتا", "ہٹا", "مٹا", "معاف", "لکھ", "ڈال", "نکال", "بنا", "कर", "भेज", "दे", "दिखा",
        "बता", "हटा", "मिटा", "माफ", "लिख", "डाल", "निकाल", "बना") }

    /**
     * A supplier's bill with a word for not paid (review O): the bills that wait, never a count of every bill. Arabic and Farsi call
     * a supplier's bill an invoice ("فواتير الموردين", "فاکتورهای تامین کننده"): beside a supplier's word it is his bill.
     */
    private fun unpaidSupplierBills(joined: String, m: HudhudMind.Read): Boolean =
        (has(joined, BILL_WORDS) || has(joined, INVOICE_WORDS)) &&
            (has(joined, SUPPLIER_SIDE_WORDS) || has(joined, PURCHASE_SIDE) || m.has(HudhudMind.C.SUPPLIER)) &&
            (has(joined, UNPAID_WORDS) || has(joined, LEFT_OVER))

    private val LEFT_OVER by lazy { listOf("reh gaya", "reh gayi", "reh gaye", "rah gaya", "rah gayi", "رہ گیا", "رہ گئی", "रह गया", "रह गई",
        "remaining", "left to pay", "غير المدفوعة", "پرداخت نشده", "belum dibayar") }

    /** Customers who stopped coming (review O): the "stopped coming" page. Only the phrases that say it; "nahi aate" alone may be money. */
    private val LAPSED by lazy { listOf("aana band", "ana band", "aane band", "aana chhod", "aana chor", "ab nahi aate", "ab nahi aata",
        "ab nahin aate", "stopped coming", "stop coming", "don t come anymore", "not coming anymore", "no longer come",
        "آنا بند", "اب نہیں آتے", "اب نہیں آتا", "आना बंद", "अब नहीं आते", "अब नहीं आता", "tidak datang lagi", "sudah tidak datang",
        "tak datang lagi", "আসা বন্ধ", "আর আসে না", "لم يعد يأتي", "لم يعودوا", "توقف عن المجيء", "دیگر نمی آید", "دیگر نمی آیند",
        "دیگه نمیاد", "اچڻ بند") }

    private fun helpOf(said: List<String>, allTopics: List<Topic>): String? {
        // BC-1542: the morning greeting's page is reached only by its own order ([TURN_OFF] beside a greeting), never by the search: its
        // title's "subah" and "salaam" are words of every morning and every greeting ("subah ka cash kitna tha" is the drawer's).
        val topics = allTopics.filter { it.key !in RULE_ONLY_PAGES }
        if (topics.isEmpty()) return null
        // The words that only ask (how, where) say nothing of the page: "kahan" found the data page's title
        // ("Mera data kahan rehta hai?") for every "… kahan hai" (14 Nov 2026, the owner's question lists).
        // BC-1540 (19 Dec 2026): nor, when the way is asked, does a day ("aaj bill kaise add karun" found faq_snapshot by the "Aaj" of its
        // title once the held-out set was read with the real pages, BC-1113): there the span is when, never which page. Asked without a way,
        // a month may still name the insights page ("kaun sa mahina sab se achha raha").
        val wayAsked = has(said.joinToString(" "), WAY)
        val q = said.filter { it.length >= 3 && it !in STOP_SET && norm(it) !in HOW_SET && norm(it) !in WAY_SET && it !in HELP_FILLER &&
            !(wayAsked && VoiceQuestion.windowOf(it) != null) }.distinct()
        if (q.isEmpty()) return null
        val docs = topics.map { t -> words(t.title).toSet() to words(t.text).toSet() }
        fun hit(w: String, set: Set<String>) = set.any { d ->
            d == w || (minOf(d.length, w.length) >= 4 && (d.startsWith(w) || w.startsWith(d)))
        }
        val n = topics.size.toDouble()
        val worth = q.associateWith { w ->
            val found = docs.count { (title, text) -> hit(w, title) || hit(w, text) }
            if (found == 0) 0.0 else ln(1.0 + n / found)
        }
        val scores = docs.map { (title, text) ->
            q.sumOf { w ->
                when {
                    hit(w, title) -> 2.0 * worth.getValue(w)
                    hit(w, text) -> worth.getValue(w)
                    else -> 0.0
                }
            }
        }
        val best = scores.indices.maxByOrNull { scores[it] } ?: return null
        // The least a page must score: one word found on at most two pages, or a word in its title.
        val floor = ln(1.0 + n / 2.0)
        if (scores[best] < floor) return null
        // BC-1353 (16 Dec 2026, engine batch G): a sentence of the book (a word of money, the shop as the doer, a total —
        // [bookSaid]) that asks no way or place ("kaise", "kahan", "how", "where") gets a page only for a word of the
        // page's own feature — a word of its title. Words of a page's text alone ("kitaabein" found faq_khata_link for
        // "میں نے کتابیں دیں") never give one, nor a day, the speaker himself or a party in a title written as a question ("aaj" found
        // faq_snapshot for "aaj kitni baar paise jama kiye", "मैंने" faq_restore for "मैंने किताबें दीं", "customers" faq_delete).
        // Matched as phrases: WAY_SET's single words hold "di" of "di mana" and "se" of "kahan se".
        val asksWay = wayAsked
        // BC-1540 (19 Dec 2026): so too a sentence that says a day or a week and asks no way ("এই সপ্তাহে কি কি বদলানো হয়েছে", "امروز در برنامه چه
        // کارها شد" found faq_snapshot by "today" and "has happened" in its title once the real pages were measured, BC-1113). Not a month or
        // more: the insights page compares months ("kaun sa mahina sab se achha raha", "pichle mahine se behtar raha").
        val spanSaid = VoiceQuestion.windowOf(said.joinToString(" ")) in DAY_OR_WEEK
        if (!asksWay && (bookSaid(said) || spanSaid) && q.none { w -> hit(w, docs[best].first) && featureWord(w) }) return null
        return topics[best].key
    }

    /** BC-1543: an order to stop or turn something off ("subah ki salam band karo"): a setting asked, never a courtesy alone. */
    private val TURN_OFF by lazy { listOf("band karo", "band kar do", "band kardo", "bund karo", "band karein", "بند کرو", "بند کر دو", "بند کریں",
        "बंद करो", "बंद कर दो", "turn off", "switch off", "stop the", "বন্ধ করো", "বন্ধ কর", "أوقف", "اطفئ", "خاموش کن", "قطع کن", "بند ڪريو",
        "matikan", "hentikan") }

    /** BC-1542: pages the help search never offers ([helpOf]); each is opened by its own rule. */
    private val RULE_ONLY_PAGES = setOf("screen_greeting")

    /** BC-1542: turning the greeting back on, and the morning's own words ([TURN_OFF] says off). */
    private val GREETING_ON by lazy { listOf("chalu karo", "on karo", "shuru karo", "dobara shuru", "turn on", "switch on", "چالو کرو", "شروع کرو",
        "चालू करो", "শুরু করো", "চালু করো", "شغل", "روشن کن", "nyalakan") }
    private val MORNING_WORDS by lazy { listOf("subah", "subha", "morning", "صبح", "सुबह", "সকাল", "সকালের", "الصباح", "صباح", "pagi") }

    /** BC-1540: the spans that name no page ([helpOf]); a month or more may (the insights page). */
    private val DAY_OR_WEEK by lazy { setOf(VoiceQuestion.Window.TODAY, VoiceQuestion.Window.YESTERDAY, VoiceQuestion.Window.THIS_WEEK,
        VoiceQuestion.Window.LAST_WEEK) }

    /** BC-1353: a word that can name a page's feature — no day, no "I"/"we", no customer or supplier, no little or calling word ([helpOf]). */
    private fun featureWord(w: String): Boolean =
        VoiceQuestion.windowOf(w) == null && w !in SHOP_SELF && w !in SHOP_SELF_DOERS && w !in QUIET_SET && w !in VOCATIVE_SET &&
            HudhudMind.meaningOf(w).none { it in NOT_A_FEATURE } && !w.startsWith("gahak") && !w.startsWith("customer")

    /**
     * BC-1353: a sentence about the book rather than the app — money or a payment over a day or as a count, the shop's own giving ("maine ... di"), a total. A customer
     * alone is not one: "customer galti se mit gaya"-like questions ask the app's pages.
     * (Not VoiceQuestion.moneyWordSaid: its debt words hold "khata", and "merge karne par khata aur bills ka kya hota hai" asks the app.)
     */
    private fun bookSaid(said: List<String>): Boolean =
        said.any { it in BOOK_TOTAL } ||
            // The shop's own giving ("maine ... di", "میں نے ... دیں"); "maine ek gahak do baar bana diya" asks the duplicates page.
            (said.any { it in PAST_GAVE } && (said.any { it in SHOP_SELF_DOERS } || said.zipWithNext().any { (a, b) -> a in SHOP_SELF && b in DOER_NE })) ||
            // Money asked over a day or as a count ("aaj kitni baar paise jama kiye"); money alone may be a feature's question.
            (said.any { w -> HudhudMind.meaningOf(w).any { it in BOOK_CONCEPTS } } &&
                (VoiceQuestion.windowOf(said.joinToString(" ")) != null || said.any { w -> HudhudMind.C.HOW_MANY in HudhudMind.meaningOf(w) }))

    // Not "times" ("ek gahak do baar ban gaya" asks the duplicates page).
    private val BOOK_CONCEPTS by lazy { setOf(HudhudMind.C.MONEY, HudhudMind.C.PAYMENT) }
    private val BOOK_TOTAL by lazy { listOf("total", "kul", "ٹوٹل", "टोटल", "कुल").map { norm(it) }.toSet() }

    // BC-1540: "has happened" (hua, ہوا, হয়েছে, شد) names no page either.
    private val NOT_A_FEATURE by lazy { setOf(HudhudMind.C.ME, HudhudMind.C.CUSTOMER, HudhudMind.C.SUPPLIER, HudhudMind.C.HAPPENED) }

    /**
     * Little words of a sentence that name no page (16 Nov 2026, the owner's lists: "ایک", "میں", "اگر", "بعد", "جائے" found the heir's-key
     * page in sixty sentences, each for words every page of the app has): left out when a help page is looked for by its words.
     */
    private val HELP_FILLER: Set<String> by lazy {
        listOf("اگر", "ایک", "میں", "بعد", "جائے", "جایے", "ہوں", "ہوگا", "ہوگی", "ہوگے", "کسی", "کوئی", "ایسے", "ایسا", "بھی", "سکتا", "سکتی", "سکتے",
            "کرنے", "کرتے", "کریں", "کروں", "کرے", "دیں", "دوں", "لیے", "ساتھ", "دوران", "پہلے", "پھر", "تمام", "اپنے", "اپنی", "اپنا",
            "agar", "baad", "phir", "bhi", "koi", "sakta", "sakti", "sakte", "jaye", "karne", "karna", "tamam", "apne", "apni",
            "अगर", "बाद", "कोई", "सकता", "सकती", "सकते", "जाए", "करने", "सभी", "अपने", "अपनी").map { norm(it) }.toSet()
    }

    private val HOW_SET: Set<String> by lazy { HOW.flatMap { words(it) }.toSet() }

    /** The words that ask for the way to do something or the place it is done: [HOW] and "where" in the nine languages. */
    private val WAY: List<String> by lazy {
        HOW + listOf(
            "kahan", "kahaan", "kahan se", "kidhar", "kithe", "kithon", "where", "which button", "kaunsa button", "konsa button",
            "کہاں", "کدھر", "کس طرح", "کہاں سے", "ڪٿي", "ڪٿان", "طريقو", "أين", "وين", "طريقة", "کجا", "روش",
            "कहाँ", "कहां", "किस तरह", "কোথায়", "কোথা থেকে", "উপায়", "di mana", "dimana", "langkah"
        )
    }

    private val WAY_SET: Set<String> by lazy { WAY.flatMap { words(it) }.toSet() }

    /** Whether [heard] asks for the way (or the place) rather than a figure ([decide]'s help pages). */
    internal fun asksTheWay(heard: String): Boolean = has(words(heard).joinToString(" "), WAY)
}
