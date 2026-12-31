package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [HudhudMeant] (31 Dec 2026, BC-3930 to BC-3944): a whole question read by the roles of all its words. Every class has sentences of its own
 * in more than one script, and near neighbours that must keep the reading they had. All sentences, names and goods are made up here; none is
 * the owner's own (those are counted by [HudhudOwnerSetTest]).
 */
class HudhudMeantTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Ali Raza", "Bashir Ahmad", "Tariq Butt", "Naeem Khan").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP", "Sugar").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val topics by lazy { HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur")) }

    private fun read(s: String, before: Hudhud.Ask? = null) = Hudhud.understand(s, names, topics, null, goods, before)
    private fun core(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> core(a.ask); is Hudhud.Ask.Now -> core(a.ask); else -> a }

    /** Every line of [rows] is "sentence => reading" ([HudhudShown]); all that differ are told at once. */
    private fun held(rows: String) {
        val wrong = rows.trimIndent().lines().filter { it.isNotBlank() }.mapNotNull { l ->
            val (said, want) = l.split(" => ")
            val got = HudhudShown.of(read(said))
            if (got == want) null else "$said: $got, not $want"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** None of these may be read as [never]. */
    private fun never(never: String, vararg said: String) {
        val wrong = said.filter { HudhudShown.of(read(it)).startsWith(never) }
        assertTrue("read as $never: $wrong", wrong.isEmpty())
    }

    private val today = VoiceQuestion.Window.TODAY
    private val yesterday = VoiceQuestion.Window.YESTERDAY

    /** BC-3930. */
    @Test fun `a thing pointed at and not named is asked for`() {
        held("""
            yahi item kaun kaun lete hain => NeedGoods
            is product par munafa kitna hai => NeedGoods
            is saman ki sale kitni hui => NeedGoods
            is maal ka paisa kis kis se lena baqi hai => NeedGoods
            اس چیز پر کتنا منافع ہے => NeedGoods
            یہ مال کس کس نے لیا => NeedGoods
            इस चीज़ पर कितना मुनाफा है => NeedGoods
        """)
        assertEquals(Hudhud.Ask.NeedGoods(Hudhud.GoodsFacet.BUYERS), core(read("is maal ka paisa kis kis se lena baqi hai")))
        held("""
            ye cheez kaise add karun => Help:screen_products
            ye maal kab aaya => Deliveries
            is Urea ka rate kya hai => Goods:PRICE
            kitna munafa hai => Figure:PROFIT_MONTH
            kis kis se paise lene hain => Figure:TO_GET
        """)
        // The product the talk is on answers "this".
        val urea = Hudhud.Ask.Goods(listOf(100L), Hudhud.GoodsFacet.OVERVIEW)
        assertTrue(core(read("is cheez ka stock kitna hai", urea)) !is Hudhud.Ask.NeedGoods)
    }

    /** BC-3931: which way the money went. */
    @Test fun `who paid us and whom we paid are two sides`() {
        for (s in listOf("aaj kitne gahakon ne qarz lautaya", "آج کس نے ادھار چکایا", "آج کس کس سے پیسے ملے", "आज किसने उधार चुकाया", "Aaj kis kis ne qarza utaara"))
            assertEquals(s, Hudhud.Ask.Collected(today), core(read(s)))
        for (s in listOf("kal kis kis ne udhaar chukaya", "Kal kisne baqaya wapas kiya")) assertEquals(s, Hudhud.Ask.Collected(yesterday), core(read(s)))
        for (s in listOf("aaj kis ko raqam lautayi", "آج کس کو رقم بھیجی", "Aaj kisko payment bheji")) assertEquals(s, Hudhud.Ask.Activity(today), core(read(s)))
        assertEquals(Hudhud.Ask.Activity(yesterday), core(read("Kal maine kis ko qarz wapas kiya")))
        assertEquals(Hudhud.Ask.Cashbook(today), core(read("aaj bahar gaya hua cash")))
        // What is still owed, credit given, a man's own payment, and a "not" are other questions.
        held("""
            kis se paise lene hain => Figure:TO_GET
            kis ko paise dene hain => Figure:TO_GIVE
            aaj kis ne udhaar liya => Activity
            kal kis ko udhaar diya => Activity
            Bashir ne udhaar chukaya => Parties
        """)
        never("Collected", "aaj kis ne udhaar wapas nahi kiya", "kis se paise milenge", "aaj kis ko udhaar chukaya", "kis se paise lene hain", "kal kis ko qarz wapas kiya")
        never("Activity", "aaj kis ne qarz lautaya", "kis ko paise bhejne hain", "aaj kis se paise mile", "kal kis ne udhaar chukaya", "kis ko paise dene hain")
    }

    /** BC-3932. */
    @Test fun `a debt's words that do not ask who owes`() {
        held("""
            kis ne parson dene ka wada kiya hai => NeedName:PROMISE
            sab se acha paise dene wala kaun hai => Rank:QUICKEST_PAYER:null
            kis gahak par aitbaar karun => Help:intro_radar
            naya udhaar likhna hai => Help:screen_khata
            wasooli likhni hai => Help:screen_khata
            purane khaate dikhao => Help:screen_aging
            kis ki date guzar gayi hai => Figure:NOT_PAID
        """)
        never("Figure", "kis ne kabhi udhaar nahi liya", "naqad khareedne wale gahak kaun hain", "kis ne pehli baar udhaar liya", "is ka kul kitna hai")
        // Which date is asked back, with both to tap.
        assertTrue(core(read("kis ki date guzar gayi hai")) is Hudhud.Ask.DidYouMean)
        held("""
            kis ka hisaab baqi hai => Figure:TO_GET
            purana udhaar kis ka hai => Help:screen_aging
            Bashir par bharosa kar sakta hun => Parties
            sab se zyada udhaar kis ka hai => Figure:WHO_OWES_MOST
            kis ne paise nahi diye => Figure:NOT_PAID
        """)
    }

    /** BC-3933. */
    @Test fun `which month or day was the best is no customer`() {
        held("""
            kaun sa hafta sab se acha raha => Help:screen_insights
            Konsa saal behtar tha => Help:screen_insights
            kis mahine sab se zyada bikri hui => Help:screen_sales_report
            kaun se din sab se kam sale hoti hai => Help:screen_sales_report
            kis tareekh ko sab se zyada paise aane hain => Help:screen_cashflow
            کون سا مہینہ سب سے اچھا رہا => Help:screen_insights
            कौन सा महीना सबसे अच्छा रहा => Help:screen_insights
            kaun sa mahina chal raha hai => Clock
        """)
        held("""
            is mahine sab se zyada kya bika => TopGoods
            kis mahine sab se zyada udhaar diya => Activity
            is mahine ki sale => Figure:SALES_MONTH
            sab se zyada udhaar kis par hai => Figure:WHO_OWES_MOST
        """)
        never("Help", "kaun sa gahak sab se acha hai", "kis din Bashir ne paise diye")
    }

    /** BC-3934. */
    @Test fun `tomorrow's money is not the whole debt nor yesterday's`() {
        held("""
            parson kitne paise dene hain => Help:screen_cashflow
            kal kitni raqam aani hai => Help:screen_cashflow
            aane wale cheque aur bill => Help:screen_cashflow
            پرسوں کتنے پیسے آنے ہیں => Help:screen_cashflow
            कल कितने पैसे देने हैं => Help:screen_cashflow
        """)
        held("""
            kal kitne paise aaye the => Collected
            kal kitne paise mile => Collected
            kitne paise dene hain => Figure:TO_GIVE
            kitne paise lene hain => Figure:TO_GET
            کل کتنے روپے لینے ہیں => Figure:TO_GET
            kal kis ko paise dene hain => Figure:TO_GIVE
        """)
    }

    /** BC-3935. */
    @Test fun `closing the day has its page`() {
        held("""
            din ki closing kaise karte hain => Help:intro_cashbook
            dukan band karne se pehle kya karun => Help:intro_cashbook
            closing kaise karni hai => Help:intro_cashbook
            کلوزنگ کیسے کروں => Help:intro_cashbook
            क्लोजिंग कैसे करूं => Help:intro_cashbook
            cash zyada lag raha hai check karo => Drawer
        """)
        assertEquals(Hudhud.Ask.Cashbook(yesterday), core(read("Kal closing kitni thi")))
        held("""
            aaj ki closing batao => Drawer
            galla batao => Drawer
            awaaz band karo => Voice
        """)
        never("Help:intro_cashbook", "dukan kab band hoti hai", "khata band karna hai", "awaaz band karo", "aaj ki closing batao")
    }

    /** BC-3936. */
    @Test fun `a reminder goes to the thing it is of`() {
        held("""
            qist ka reminder laga do => Help:intro_plans
            cheque ka reminder set karo => Help:intro_cheques
            backup ki yaad dahani laga do => Help:faq_backup
            قسط کی یاد دہانی لگا دو => Help:intro_plans
            किस्त का रिमाइंडर लगाओ => Help:intro_plans
            qist tabdeel karni hai => Help:intro_plans
            kis kis ne qist nahi di => Status:PLANS
        """)
        held("""
            Bashir ko cheque ki yaad dahani bhejo => Record
            aaj kis ko yaad dahani bhejni hai => Remind
            reminder lagao => Help:intro_followup
            backup kab hua => BackupStatus
            qist kab hai => Status:PLANS
        """)
    }

    /** BC-3937. */
    @Test fun `goods going old and the papers of a sale`() {
        held("""
            sab se pehle kaun si cheez bechni chahiye => Figure:EXPIRING
            kaun sa item jaldi nikalna chahiye => Figure:EXPIRING
            purani dawaiyan dikhao => Figure:EXPIRING
            expiry ka reminder kaise lagaun => Help:intro_expiry
            کون سا مال پہلے بیچنا چاہیے => Figure:EXPIRING
            कौन सा माल जल्दी बेचना चाहिए => Figure:EXPIRING
            is mahine kitna maal khareeda => Deliveries
            sab se mehngi cheez kaun si hai => Help:screen_rates
            kharid aur sale ka farq kya hai => Figure:PROFIT_MONTH
            maal ki qeemat kaise lagaun => Help:screen_products
            stock ginne ke baad farq kaise sahi karun => Help:screen_products
            return kaise likhte hain => Help:intro_counter
            purani raseed kaise dekhun => Help:intro_documents
            is gahak ka bill dikhao => Help:intro_documents
            kaun si dawai purani ho rahi hai => Figure:EXPIRING
            nayi scheme ki photo banao => Help:screen_posters
        """)
        held("""
            kaun sa maal kam hai => Status:LOW_STOCK
            kaun sa maal mangwana hai => Status:LOW_STOCK
            kaun sa maal zyada bikta hai => TopGoods
            purana udhaar kis ka hai => Help:screen_aging
            sab se sasta supplier kaun hai => Cheapest:ALL
        """)
        never("Figure:EXPIRING", "purane maal ka rate kya hai", "kaun sa maal kam hai", "purane gahak dikhao", "kaun sa maal pehle aaya tha")
    }

    /** BC-3938. */
    @Test fun `the book wanted back is no goods returned`() {
        held("""
            hisaab gum ho gaya wapas chahiye => Help:faq_restore
            kal wala khata wapas lao => Help:faq_snapshot
            pichli halat par wapas le jao => Help:faq_snapshot
            snapshot kya cheez hai => Help:faq_snapshot
            ڈیٹا کھو گیا => Help:faq_restore
            डेटा गायब हो गया => Help:faq_restore
        """)
        never("Help", "aaj kitna maal wapas aaya", "kal kaun sa maal wapas hua", "cheque kho gaya", "kal ka hisaab dikhao", "Bashir ne paise wapas kiye")
    }

    /** BC-3939. */
    @Test fun `the staff's own questions`() {
        held("""
            staff ne aaj kitni sale ki => Counter
            naukar ko nikal do => Help:intro_staff
            mulazim se advance ke paise wapas lene hain => Status:STAFF
            kaun sa worker acha kaam karta hai => Status:STAFF
            मुलाज़िम को हटा दो => Help:intro_staff
        """)
        held("""
            kitne mulazim hain => Count:STAFF:null
            mulazim ki tankhwah kitni hai => Status:STAFF
            customer ko hata do => Help:faq_delete
            aaj kitni sale hui => Figure:SALES_TODAY
            gahak se paise lene hain => Figure:TO_GET
        """)
    }

    /** BC-3940. */
    @Test fun `one shop of several`() {
        held("""
            kaun si dukan mein faida zyada hai => Help:faq_business
            konsi branch achi chal rahi hai => Help:faq_business
            kis dukan ki sale kam hai => Help:faq_business
            کون سی دکان زیادہ چل رہی ہے => Help:faq_business
            कौन सी दुकान में नुकसान है => Help:faq_business
        """)
        never("Help:faq_business", "kis dukan se maal liya tha", "dukan ka address kya hai", "dukan ki sale kitni hai", "dukan ka munafa kitna hai", "kaun sa maal zyada bikta hai")
    }

    /** BC-3941. */
    @Test fun `where the spending goes and how the business is`() {
        for (s in listOf("kharche kahan kam karun", "kharche mein sab se zyada kis cheez par gaya", "خرچہ کہاں کم ہو سکتا ہے", "खर्चा कहां कम हो सकता है", "is mahine kharcha kam hai ya zyada"))
            assertEquals(s, Hudhud.Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH, spent = true), core(read(s)))
        held("""
            karobar ki sehat kaisi hai => Help:screen_insights
            dukaan theek chal rahi hai ya nahi => Help:screen_insights
            Aaj dhandha kaisa raha => Period:SALES
            is hafte karobar kitna hua => Period:SALES
            Kal ka lena dena dikhao => Activity
            is hafte ka trend batao => Trend
            Aaj kaun sa item zyada nikla => TopGoods
            kis cheez ki maang zyada hai => TopGoods
            recovery barh rahi hai ya ghat rahi hai => Collected
            kin ka khata barabar hai => Tally:CUSTOMERS_ZERO
            کس کا حساب صاف ہے => Tally:CUSTOMERS_ZERO
        """)
        held("""
            lena dena batao => Status:BOOK
            kharcha kahan likhte hain => Help:intro_cashbook
            aaj kis ne hisaab saaf kiya => Activity
            aaj ka kharcha => Cashbook
            aaj mausam kaisa hai => OffTopic
            aap ki sehat kaisi hai => Chat:HOW_ARE_YOU
        """)
    }

    /** BC-3942. */
    @Test fun `the lock, the data and a thing written twice`() {
        held("""
            password hata do => Help:faq_lock
            app ko mehfooz kaise rakhun => Help:faq_lock
            apna khata mehfooz kaise rakhun => Help:faq_backup
            لاک ہٹا دو => Help:faq_lock
            लॉक हटा दो => Help:faq_lock
            ek hi naam do baar aa raha hai => Help:screen_duplicates
            same naam ke do gahak hain ek kaise karun => Help:screen_duplicates
            entry do baar ho gayi => Help:faq_delete
        """)
        held("""
            entry hata do => Help:faq_delete
            aaj kitni entries hui => Count:ENTRIES:TODAY
            lock lagana hai => Help:faq_lock
            ghalti ho gayi => Chat:SORRY
            mera data kahan hai => About:PRIVACY
        """)
    }

    /** BC-3943. */
    @Test fun `talk that asks nothing yet`() {
        held("""
            mujhe ek sawal poochna hai => Chat:ADDRESS
            mujhe aur baat poochni hai => Chat:ADDRESS
            hamein ye nahi chahiye => Chat:ADDRESS
            مجھے کچھ اور پوچھنا ہے => Chat:ADDRESS
            मुझे कुछ और पूछना है => Chat:ADDRESS
            asaan lafzon mein samjhao => Voice
        """)
        held("""
            mera naam kya hai => About:OWNER_NAME
            aap kaun ho => Chat:WHO_ARE_YOU
            mujhe urea chahiye => Goods:OVERVIEW
            kitne baje hain => Clock
        """)
        never("Chat:WHO_ARE_YOU", "kaun si cheez purani ho rahi hai", "kaun sa mulazim zyada mehnat karta hai", "kaun sa maal theek nahi")
    }

    /** BC-3944: a phone writes the first word with a capital; the day it says is the day still. */
    @Test fun `a capital first letter changes no day`() {
        for (s in listOf("aaj paise kitne gaye", "kal ki bikri kitni hui", "aaj kitni wasooli hui", "kal kitna munafa hua", "aaj sale kitni hai", "kal kya kya bika"))

            assertEquals(s, HudhudShown.of(read(s)), HudhudShown.of(read(s.replaceFirstChar { it.uppercase() })))
        assertEquals(Hudhud.Ask.TopGoods(yesterday), core(read("kal kya kya bika")))
    }

    /** Nothing here writes, names a man or guesses a figure. */
    @Test fun `the last look opens no entry and no account`() {
        for (s in listOf("Bashir ko 500 diye", "Tariq se 300 liye", "Naeem ka khata", "Ali Raza ko raqam bheji")) {
            val a = core(read(s))
            assertEquals(s, null, HudhudMeant.of(s, a, null) { true })
        }
    }
}
