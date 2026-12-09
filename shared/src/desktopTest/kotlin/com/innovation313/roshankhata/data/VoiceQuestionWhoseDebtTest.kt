package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whose debt a question asks about comes from the grammar, not from a keyword list (2 Dec 2026, BC-620..BC-624;
 * docs/frontdoor-fix-whose-debt-02dec2026.md). "X ke zimme" is X's debt (the shop's to GET), "mere zimme" the shop's own (to GIVE);
 * a supplier's balance runs either way (the owner pays an advance, the goods cost less, the supplier owes him), so the word
 * "supplier" never decides the side when the grammar says it. Every name and sentence here is invented.
 */
class VoiceQuestionWhoseDebtTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"))
    private val plain = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Kamran Traders"))
    private val withSuppliers = listOf(
        Hudhud.Name(21, "Ali Raza"), Hudhud.Name(22, "Zubair Seeds Company"), Hudhud.Name(23, "Faisal Agro Supplier"), Hudhud.Name(24, "Ustad Karim")
    )

    private fun read(s: String, names: List<Hudhud.Name> = plain): Ask = Hudhud.understand(s, names, emptyList(), null, goods = goods)

    private fun bothBooks(s: String): List<Ask> = listOf(read(s, plain), read(s, withSuppliers))

    private val get = Ask.Figure(Kind.TO_GET)
    private val give = Ask.Figure(Kind.TO_GIVE)

    // ---------------------------------------------------------------------------------------------- BC-620: X ke zimme = X owes

    private val othersOwe = listOf(
        "mere suppliers ke zimme kitne paise hain", "suppliers ke zimme kitne paise hain", "supplier ke zimme kitna hai",
        "supplier ke zimme kitni raqam hai", "company ke zimme kitne paise hain", "hamare suppliers ke zimme kitna paisa hai",
        "suppliers de zimme kitne paise hain", "suppliers ke zimme advance ke kitne paise hain", "kis supplier ke zimme paise hain",
        "mere suppliers ke zimme kitne paise dene hain",
        "customers ke zimme kitne paise hain", "customers ke zimme kitni raqam hai", "customer ke zimme kitna paisa hai",
        "gahakon ke zimme kitne paise hain", "logon ke zimme kitne paise hain", "kis ke zimme kitne paise hain",
        "mere customers ke zimme kitne paise hain", "bazaar walon ke zimme kitne paise hain",
        // voice garbles and spellings
        "customers ke zimmay kitne paise hain", "customers ke zime kitne paise hain", "customers ke zimmey kitne paise hain",
        "customers ke jimme kitne paise hain", "customers ke zimma kitne paise hain", "customers k zimme kitne paise hain",
        "suppliers ke zimme kitne pese hain", "supplier ke zimay kitne paise", "customer ke zimmay kitni raqam he",
        // Urdu and Hindi letters
        "کسٹمرز کے ذمے کتنے پیسے ہیں", "گاہکوں کے ذمے کتنی رقم ہے", "سپلائرز کے ذمے کتنے پیسے ہیں", "کمپنی کے ذمے کتنے پیسے ہیں",
        "کس کے ذمے کتنے پیسے ہیں", "ग्राहकों के ज़िम्मे कितने पैसे हैं", "सप्लायर्स के ज़िम्मे कितने पैसे हैं", "किस के ज़िम्मे कितने पैसे हैं",
        "कस्टमर्स के जिम्मे कितनी रकम है"
    )

    @Test fun `X ke zimme is what X owes the shop - the shop's to get, in every script`() {
        for (s in othersOwe) {
            assertEquals(s, Kind.TO_GET, VoiceQuestion.classify(s))
            assertTrue(s, VoiceQuestion.sideSaid(s))
            assertFalse("never the shop's payables: $s", VoiceQuestion.payableSaid(s))
            assertFalse(s, VoiceQuestion.payableAsked(s))
            for (a in bothBooks(s)) assertEquals(s, get, a)
        }
    }

    @Test fun `the word supplier never turns the suppliers' own debt into the shop's payables`() {
        // HEAD read every one of these as the shop's TO_GIVE (a hard zero: the wrong side).
        for (s in listOf("mere suppliers ke zimme kitne paise hain", "سپلائرز کے ذمے کتنے پیسے ہیں", "सप्लायर्स के ज़िम्मे कितने पैसे हैं",
            "company ke zimme kitne paise hain", "Zubair Seeds Company ke zimme kitne paise hain")) {
            for (a in bothBooks(s)) assertNotEquals(s, give, a)
        }
        // A supplier who owes and has not paid is who has not paid the shop, never the shop's payable ("not paid" to a supplier).
        for (s in listOf("kis supplier ke zimme paise hain jo nahi diye", "suppliers ke zimme ke paise nahi diye")) {
            assertEquals(s, Kind.NOT_PAID, VoiceQuestion.classify(s))
            assertFalse(s, VoiceQuestion.payableSaid(s))
        }
        // "supplier ke zimme kitna hai" was a count of suppliers (sideShaped's payable door); it is money, the suppliers' debt.
        assertEquals(get, read("supplier ke zimme kitna hai"))
    }

    @Test fun `most and least of who owes, said with zimme`() {
        assertEquals(Kind.WHO_OWES_MOST, VoiceQuestion.classify("kis ke zimme sab se zyada paise hain"))
        assertEquals(Kind.WHO_OWES_MOST, VoiceQuestion.classify("sab se zyada paise kis ke zimme hain"))
        assertEquals(Kind.WHO_OWES_LEAST, VoiceQuestion.classify("kis ke zimme sab se kam paise hain"))
        assertEquals(Ask.Figure(Kind.WHO_OWES_LEAST), read("kis ke zimme sab se kam paise hain"))
        assertEquals(Kind.WHO_OWES_MOST, VoiceQuestion.classify("کس کے ذمّے سب سے زیادہ پیسے ہیں"))
    }

    @Test fun `a named man ke zimme is still his own account`() {
        assertEquals(Ask.Parties(listOf(1L)), read("Ali Raza ke zimme kitne paise hain"))
        assertEquals(Ask.Parties(listOf(2L)), read("Bashir ke zimme kitna hai"))
        assertEquals(Ask.Parties(listOf(3L)), read("Kamran Traders ke zimme kitne paise hain"))
        // The same words in a book with no Kamran: never the shop's payables, and since BC-868 never the shop's whole receivable either
        // (the owner takes a total for that man's): the book has nobody by that name, and the latest customers are shown.
        assertEquals(Ask.NeedName(null, heard = "Kamran Traders"), read("Kamran Traders ke zimme kitne paise hain", withSuppliers))
    }

    @Test fun `a pronoun before zimme names nobody - the grammar leaves the sentence as it was`() {
        for (s in listOf("us ke zimme kitne paise hain", "aap ke zimme kitne paise hain", "uske zimme kitne paise hain", "is ke zimme kitna hai",
            "اس کے ذمے کتنے پیسے ہیں", "उस के ज़िम्मे कितने पैसे हैं")) {
            assertNull(s, VoiceQuestion.zimmeOwes(VoiceQuestion.normalise(s)))
            assertNull(s, VoiceQuestion.grammarOwes(VoiceQuestion.normalise(s)))
        }
    }

    // ------------------------------------------------------------------------------------------------ mere zimme = the shop owes

    private val shopOwes = listOf(
        "mere zimme kitne paise hain", "mere zimme suppliers ke kitne paise hain", "mere zimme kis kis ke paise hain", "mere zimmay kitna hai",
        "mere zime kitne paise hain", "meray zimme kitni raqam hai", "hamare zimme kitne paise hain", "humare zimme kul kitna baqi hai",
        "saade zimme kinne paise ne", "sade zimme kitne paise hain", "apne zimme kitne paise hain", "suppliers ke paise mere zimme kitne hain",
        "company ka kitna paisa mere zimme hai", "mere zimme kitne pese hain", "mere zime kitne pesay hain",
        // a voice garble with an extra "ke": still "my" before the link
        "mere ke zimme kitne paise hain", "hamare ke zimme kitni raqam hai",
        "میرے ذمے کتنے پیسے ہیں", "ہمارے ذمے کتنی رقم ہے", "میرے ذمّے سپلائرز کے کتنے پیسے ہیں",
        "मेरे ज़िम्मे कितने पैसे हैं", "हमारे ज़िम्मे कितनी रकम है", "मेरे जिम्मे कितना बाकी है"
    )

    @Test fun `mere zimme is the shop's own debt - to give, in every script and Punjabi`() {
        for (s in shopOwes) {
            assertEquals(s, Kind.TO_GIVE, VoiceQuestion.classify(s))
            assertTrue(s, VoiceQuestion.sideSaid(s))
            assertTrue(s, VoiceQuestion.payableSaid(s))
            for (a in bothBooks(s)) assertEquals(s, give, a)
        }
        // HEAD read "humare zimme kul kitna baqi hai" as TO_GET (the bare "baqi") and Punjabi "saade zimme" as the not-paid list.
        assertEquals(give, read("humare zimme kul kitna baqi hai"))
        assertEquals(give, read("saade zimme kinne paise ne"))
    }

    // -------------------------------------------------------------------------------------------- BC-621: mera (zaati) udhaar

    @Test fun `mera zaati udhaar is what the owner owes`() {
        for (s in listOf("mera zaati udhaar kitna hai", "mera zati udhar kitna hai", "mera udhaar kitna hai", "mera udhar kitna hai",
            "mera apna udhaar kitna hai", "hamara udhaar kitna hai", "humara udhaar kitna baqi hai", "mera zaati qarz kitna hai",
            "mera zaati karz kitna hai", "mera qarza kitna baqi hai",
            "میرا ادھار کتنا ہے", "میرا ذاتی ادھار کتنا ہے", "ہمارا ادھار کتنا ہے", "मेरा उधार कितना है", "मेरा ज़ाती उधार कितना है")) {
            assertEquals(s, Kind.TO_GIVE, VoiceQuestion.classify(s))
            assertTrue(s, VoiceQuestion.sideSaid(s))
            assertEquals(s, give, read(s))
        }
    }

    @Test fun `my money out on credit is what others owe - never the owner's own debt`() {
        for (s in listOf("mere paise udhaar hain kitne", "mere kitne paise udhaar par hain", "mera paisa udhaar par kitna hai",
            "mera udhaar par diya maal kitna hai", "mera udhaar logon par kitna hai", "mera udhaar kis kis par hai",
            "mera udhaar wapas kab milega", "mera udhaar customers ke paas kitna hai", "mera udhaar kitna lena hai",
            "logon ke paas mera kitna udhaar hai", "mera qarz logon par kitna hai")) {
            assertEquals(s, Kind.TO_GET, VoiceQuestion.classify(s))
            assertFalse(s, VoiceQuestion.payableSaid(s))
            assertEquals(s, get, read(s))
        }
        // A holder after it ("ke paas"): the share of the credit out with one party, the advisor's question — never the owner's debt.
        for (s in listOf("mera udhaar kitna ek customer ke paas hai", "mera udhaar ek hi party ke paas kitna hai")) {
            assertNotEquals(s, VoiceQuestion.Owes.SHOP, VoiceQuestion.grammarOwes(VoiceQuestion.normalise(s)))
            assertNotEquals(s, Kind.TO_GIVE, VoiceQuestion.classify(s))
            assertNotEquals(s, give, read(s))
        }
    }

    // ------------------------------------------------------------------------------------- BC-623: the shop as doer of a loan

    @Test fun `maine qarz liya is the shop's debt and maine qarz diya money lent`() {
        for (s in listOf("maine kitna karz liya hai", "maine kitna qarz liya hai", "maine kitna qarza liya", "humne kitna qarz liya hai",
            "maine kitna udhaar liya hai", "maine kitna maal udhaar liya", "maine kitni raqam udhaar li", "میں نے کتنا قرض لیا ہے",
            "मैंने कितना कर्ज लिया है")) {
            assertEquals(s, Kind.TO_GIVE, VoiceQuestion.classify(s))
            assertEquals(s, give, read(s))
        }
        for (s in listOf("maine kitna qarz diya hai", "humne logon ko kitna qarz diya", "maine kitna udhaar diya hai",
            "maine kitni raqam udhaar di", "میں نے کتنا قرض دیا ہے", "मैंने कितना कर्ज दिया है")) {
            assertEquals(s, Kind.TO_GET, VoiceQuestion.classify(s))
            assertEquals(s, get, read(s))
        }
    }

    @Test fun `a loan with nobody or somebody else as doer keeps its reading`() {
        // No doer: the side is still asked (BC-318). Somebody else borrowed: the shop's to get. A named man: his account.
        assertTrue(read("kitna qarz liya hai") is Ask.DidYouMean)
        assertEquals(get, read("kis ne kitna qarz liya hai"))
        assertEquals(Ask.Parties(listOf(1L)), read("Ali ne kitna qarz liya"))
        assertNull(VoiceQuestion.grammarOwes(VoiceQuestion.normalise("kis ne kitna qarz liya hai")))
        assertFalse(read("maine qarz-e-hasna kitna diya") is Ask.Figure)
        assertNull(VoiceQuestion.grammarOwes(VoiceQuestion.normalise("maine qarz-e-hasna kitna diya")))
    }

    // ----------------------------------------------------------------------- BC-622: how much (money) vs how many (a count)

    @Test fun `how many people is a count, how much money is a figure`() {
        assertEquals(Ask.Count(Hudhud.Thing.CUSTOMERS), read("kitne customers hain"))
        // D61 (wave 2, BC-695): how many customers owe is the customers with a balance, never every customer (the count it was).
        assertEquals(Ask.Tally(VoiceQuestion.Tally(VoiceQuestion.TallyOf.CUSTOMERS_TO_GET)), read("kitne customers ke zimme paise hain"))
        assertNull(VoiceQuestion.classify("kitne customers ke zimme paise hain"))
        assertTrue(VoiceQuestion.countsPeople(VoiceQuestion.normalise("kitne customers ke zimme paise hain")))
        // A count asked, and still never the shop's payables by the word "supplier".
        assertFalse(VoiceQuestion.payableSaid("kitne suppliers ke zimme paise hain"))
        assertNotEquals(give, read("kitne suppliers ke zimme paise hain"))
        // Both asked: the sum.
        assertFalse(VoiceQuestion.countsPeople(VoiceQuestion.normalise("kitne customers ke zimme kitne paise hain")))
        assertEquals(get, read("kitne customers ke zimme kitne paise hain"))
        for (s in listOf("customers ke zimme kitne paise hain", "customers ke zimme kitni raqam hai", "کسٹمرز کے ذمے کتنے پیسے ہیں")) {
            assertEquals(s, get, read(s))
        }
    }

    // -------------------------------------------------------------------- BC-624: money held by a party is what it owes

    @Test fun `money with a party is what the party owes`() {
        for (s in listOf("customers ke paas kitne paise hain", "customers ke paas kitni raqam hai", "gahakon ke paas kitne paise hain",
            "customers par kitni raqam hai", "customers pe kitne paise hain", "suppliers ke paas kitne paise hain",
            "company ke paas kitne paise hain", "suppliers ke upar kitne paise hain", "customers ke upar kitna paisa hai",
            "کسٹمرز کے پاس کتنے پیسے ہیں", "सप्लायर्स के पास कितने पैसे हैं")) {
            assertEquals(s, Kind.TO_GET, VoiceQuestion.classify(s))
            assertFalse(s, VoiceQuestion.payableSaid(s))
            assertEquals(s, get, read(s))
        }
    }

    @Test fun `a place or the shop's own hand is no holder, and a side said outright wins`() {
        for (s in listOf("dukaan ke paas kitne paise hain", "mere paas kitne paise hain")) {
            assertNull(s, VoiceQuestion.grammarOwes(VoiceQuestion.normalise(s)))
            assertNotEquals(s, get, read(s))
        }
        assertNull(VoiceQuestion.grammarOwes(VoiceQuestion.normalise("suppliers ke paas kitne paise dene hain")))
        // Goods with a party are no money: "customers ke paas kitna maal hai" is no debt.
        assertNull(VoiceQuestion.grammarOwes(VoiceQuestion.normalise("customers ke paas kitna maal hai")))
        assertEquals(give, read("suppliers ke paas kitne paise dene hain"))
    }

    // ------------------------------------------------------------------------------- those who pay late owe the shop (D49)

    @Test fun `those who pay late are customers who owe - not paid, never the shop's to give`() {
        for (s in listOf("customers late to pay", "der se paise dene wale", "der se dene wale customer", "jo late dete hain",
            "late dene wale kaun hain", "kaun kaun der se paise deta hai", "der se dene wale kitne hain", "دیر سے پیسے دینے والے",
            "देर से पैसे देने वाले")) {
            assertEquals(s, Kind.NOT_PAID, VoiceQuestion.classify(s))
            assertFalse(s, VoiceQuestion.payableSaid(s))
            assertEquals(s, Ask.Figure(Kind.NOT_PAID), read(s))
        }
        // The shop as the one who pays late is no late payer of the shop's.
        for (s in listOf("mujhe late dene hain", "maine der se paise diye", "i pay late")) assertFalse(s, VoiceQuestion.latePayers(VoiceQuestion.normalise(s)))
        assertEquals(give, read("mujhe late dene hain"))
        // A payer with no lateness is no late payer: "paise dene wale kaun hain" stays who owes the shop.
        assertFalse(VoiceQuestion.latePayers(VoiceQuestion.normalise("paise dene wale kaun hain")))
        assertEquals(Kind.TO_GET, VoiceQuestion.classify("paise dene wale kaun hain"))
    }

    // ---------------------------------------------------------------------------------------------- what must not move

    @Test fun `side readings decided before stay as they were`() {
        val held = mapOf(
            "supplier ka baqaya kitna hai" to give, "suppliers ke kitne paise dene hain" to give, "supplier se kitne lene hain" to get,
            "customers se kitne paise lene hain" to get, "kis kis ne mera paisa dena hai" to get, "log mujhe kitna denge" to get,
            "kis supplier ko nahi diya" to give, "logon ke paas mere kitne paise hain" to get, "mere upar kitna qarza hai" to give,
            "mujh par kitna qarz hai" to give, "sab se zyada kis ko dena hai" to give, "kul adaigi kitni baqi hai" to give,
            "mujhe kitne paise dene hain" to give, "mujhe kitne paise lene hain" to get, "mera qarz kitna hai" to give,
            // D44 (M4): a calling word with "kitne paise dene hain" is the shop's total to give.
            "ustad kitne paise dene hain" to give
        )
        for ((s, a) in held) assertEquals(s, a, read(s))
        assertTrue(read("kitna qarz baqi hai") is Ask.DidYouMean)
        assertEquals(Ask.Count(Hudhud.Thing.SUPPLIERS), read("kitne suppliers hain"))
    }
}
