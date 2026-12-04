package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.AboutTopic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * D69 / BC-730 (the owner's card 64, 4 Dec 2026): "Hudhud bhaiya aapne galat bola hai" and "aapne meri baat mukammal nahi suni" were
 * answered "ji?" or a guessed question. A complaint or a cut sentence is answered by asking him to say it again; "meri baat suno" says
 * Hudhud is listening. Through Hudhud.understand (pattern N6); invented names.
 */
class HudhudHearAgainTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"))
    private val goods = listOf(Hudhud.Name(100, "Urea"))
    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())

    @Test fun `a complaint or a cut sentence is answered by asking him to say it again`() {
        for (s in listOf("Hudhud bhaiya aapne galat bola hai", "aapne galat jawab diya", "aapne meri baat mukammal nahi suni", "aap ne meri baat poori nahi suni",
            "you got it wrong", "you didn't listen to me", "हुदहुद भैया आपने गलत बोला है", "आपने मेरी बात मुकम्मल नहीं सुनी", "آپ نے غلط کہا ہے", "آپ نے میری بات مکمل نہیں سنی"))
            assertEquals(s, Ask.About(AboutTopic.HEAR_AGAIN), read(s))
    }

    @Test fun `meri baat suno says Hudhud is listening`() {
        for (s in listOf("bhaiya meri baat suno", "pehle meri baat suno", "listen to me", "पहले मेरी बात सुनो", "میری بات سنو"))
            assertEquals(s, Ask.About(AboutTopic.LISTENING), read(s))
    }

    @Test fun `a sentence about someone else, or with an amount, is not a complaint to Hudhud`() {
        for (s in listOf("Ali Raza ne meri baat nahi suni", "Ali Raza ko 500 diye", "Ali Raza ka khata dikhao", "aaj ki sale batao"))
            for (t in listOf(AboutTopic.HEAR_AGAIN, AboutTopic.LISTENING)) assertNotEquals(s, Ask.About(t), read(s))
    }
}
