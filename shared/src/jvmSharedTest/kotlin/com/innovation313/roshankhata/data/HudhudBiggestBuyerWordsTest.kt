package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** BC-740: "who bought the most" said with the noun of buying ("khareedari", "khareedne wala") is the biggest buyer, never who owes most. */
class HudhudBiggestBuyerWordsTest {
    @Test fun `the noun of buying asks the biggest buyer`() {
        for (s in listOf("Sab se zyada kis ne khareedari ki", "Sab se zyada khareedne wala customer kaun hai", "सबसे ज्यादा खरीदारी किसने की"))
            assertEquals(s, VoiceQuestion.RankBy.BIGGEST_BUYER, VoiceQuestion.rankOf(s)?.by)
    }
}
