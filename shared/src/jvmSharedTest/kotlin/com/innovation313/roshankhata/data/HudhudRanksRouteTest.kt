package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.RankBy
import com.innovation313.roshankhata.data.VoiceQuestion.TallyOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 4 through the front door (4 Dec 2026, BC-661..BC-669): what Hudhud.understand makes of the owner's own late payment, the
 * quickest payer, the D57/D59 rankings and the D61 counts, end to end — never only VoiceQuestion's readers (C0's review). Invented
 * names only (lesson 80).
 */
class HudhudRanksRouteTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Nasir Traders"))
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"), Hudhud.Name(102, "Sulphur"))

    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, goods = goods)

    @Test fun `the owner's own late payment is never the late payers, nor a man's last payment`() {
        for (s in listOf("maine der se paise diye", "humne der se paise diye", "maine late payment ki", "main der se paise deta hoon",
            "میں نے دیر سے پیسے دیے", "मैंने देर से पैसे दिए")) assertEquals(s, Ask.Chat(Hudhud.Talk.ADDRESS), read(s))
        assertEquals(Ask.Parties(listOf(3L)), read("maine Nasir Traders ko der se paise diye"))
        assertEquals(Ask.Parties(listOf(1L)), read("maine Ali Raza ko der se paise diye"))
        // Somebody else late is still the not-paid list (D49, BC-624).
        for (s in listOf("der se paise dene wale", "der se dene wale customer", "देर से पैसे देने वाले"))
            assertEquals(s, Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read(s))
    }

    @Test fun `who pays first is the quickest payer, who paid first today is the money in today`() {
        for (s in listOf("kaun sab se pehle paise deta hai", "sab se jaldi wasooli kaun deta hai", "sab se time pe kaun deta hai",
            "सबसे पहले पैसे कौन देता है", "سب سے پہلے پیسے کون دیتا ہے"))
            assertEquals(s, Ask.Rank(VoiceQuestion.Rank(RankBy.QUICKEST_PAYER)), read(s))
        assertFalse(read("aaj sab se pehle kis ne paise diye") is Ask.Rank)
        // A man named asks his own habit (D58), never everyone's ranking.
        assertFalse(read("Ali Raza waqt par deta hai ya nahi") is Ask.Rank)
    }

    @Test fun `the rankings reach the card with their meaning, their item and their days`() {
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.BEST)), read("sab se acha customer kaun hai"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.BIGGEST_BUYER)), read("sab se bara customer kaun hai"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.BIGGEST_BUYER)), read("sab se zyada maal kisne liya"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.MOST_ACTIVE)), read("sab se active customer kaun hai"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.MOST_ITEMS)), read("kis customer ne sab se zyada cheezein li"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.ONE_ITEM), listOf(102L)), read("sulphur sab se zyada kisne liya"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.ONE_ITEM), listOf(100L)), read("urea kaun leta hai"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.MOST_CREDIT, credit = true)), read("kis bande ne sab se zyada udhaar liya"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.MOST_CREDIT, credit = true, window = VoiceQuestion.Window.TODAY)),
            read("aaj sab se zyada udhaar kis ne liya"))
        assertEquals(Ask.Rank(VoiceQuestion.Rank(RankBy.MOST_CREDIT, credit = true, window = VoiceQuestion.Window.THIS_MONTH)),
            read("sab se zyada udhaar is mahine kis ne liya"))
        // Who owes most by his balance is not a ranking of credit taken.
        assertEquals(Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), read("kis ne sab se zyada udhaar lia hua hai"))
    }

    @Test fun `the counts D61 names are counts of their own, never all customers and never rupees`() {
        assertEquals(Ask.Tally(VoiceQuestion.Tally(TallyOf.CUSTOMERS_TO_GET)), read("kitne udhaar wale customer hain"))
        assertEquals(Ask.Tally(VoiceQuestion.Tally(TallyOf.CUSTOMERS_ZERO)), read("kitne zero balance wale customer hain"))
        assertEquals(Ask.Tally(VoiceQuestion.Tally(TallyOf.COMPANIES), listOf(102L)), read("sulphur kitni companiyon ka hai"))
        assertEquals(Ask.Tally(VoiceQuestion.Tally(TallyOf.PESTICIDES)), read("kitni dawaiyan hain"))
        assertEquals(Ask.Tally(VoiceQuestion.Tally(TallyOf.PESTICIDES)), read("कितनी दवाइयां हैं"))
        // The plain counts stay the Count asks.
        assertEquals(Ask.Count(Hudhud.Thing.CUSTOMERS), read("kitne customer hain"))
        assertTrue(read("kitni cheezein stock mein hain") is Ask.Count)
    }
}
