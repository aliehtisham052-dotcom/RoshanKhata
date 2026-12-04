package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.AboutTopic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * D67 / BC-729 (the owner's cards 66 and 67, 4 Dec 2026): "meri language Urdu kar do" listed the languages, "cashier ka pin change
 * karna hai" was a guessed Abilities, "kya main Hudhud ki setting change kar sakta hoon" an Activity report and "apni awaaz dheemi na
 * rakho" "who are you". Each now says where the setting is (a tap opens the screen); nothing is changed and no PIN is taken.
 * Through Hudhud.understand (pattern N6); invented names.
 */
class HudhudSettingDoorTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"))
    private val goods = listOf(Hudhud.Name(100, "Urea"))
    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())
    private fun about(t: AboutTopic) = Ask.About(t)

    @Test fun `changing the language is the language door, in four scripts`() {
        for (s in listOf("meri language English se Urdu kar do", "language badal do", "zubaan change karni hai", "I want to change the language",
            "मेरी भाषा इंग्लिश से उर्दू कर दो", "मेरी लैंग्वेज चेंज करनी है", "میری زبان انگلش سے اردو کر دو", "زبان تبدیل کرنی ہے"))
            assertEquals(s, about(AboutTopic.SETTING_LANGUAGE), read(s))
    }

    @Test fun `changing a PIN is the PIN door and never takes a PIN`() {
        for (s in listOf("mera cashier ka pin change karna hai", "pin badal do", "change the cashier pin", "मेरे कैशियर का पिन चेंज करना है",
            "کیشیئر کا پن تبدیل کرنا ہے"))
            assertEquals(s, about(AboutTopic.SETTING_PIN), read(s))
    }

    @Test fun `the voice and settings questions have their own doors`() {
        for (s in listOf("Hudhud ki awaaz badal do", "meri awaaz change kar do", "change your voice", "हुदहुद की आवाज़ बदल दो", "ہدہد کی آواز بدل دو"))
            assertEquals(s, about(AboutTopic.SETTING_VOICE), read(s))
        for (s in listOf("kya main hudhud ki setting change kar sakta hoon", "can I change the settings", "सेटिंग चेंज करनी है", "سیٹنگ تبدیل کرنی ہے"))
            assertEquals(s, about(AboutTopic.SETTING_ANY), read(s))
    }

    @Test fun `how loud Hudhud speaks is the volume answer, never who are you or the languages`() {
        for (s in listOf("apni awaaz dheemi na rakho", "awaaz oonchi karo", "speak louder", "speak up", "आवाज़ धीमी मत रखो", "آواز دھیمی نہ رکھو"))
            assertEquals(s, Ask.Voice(Hudhud.VoiceChange.VOLUME), read(s))
    }

    @Test fun `how to change the language stays the help page question`() {
        assertNotEquals(about(AboutTopic.SETTING_LANGUAGE), read("how to change the language"))
        assertNotEquals(about(AboutTopic.SETTING_PIN), read("pin kaise badalte hain"))
    }

    @Test fun `the neighbours keep their own readings`() {
        // The languages the app knows, an entry with an amount, a customer, the clock: none of them is a setting.
        assertEquals(about(AboutTopic.LANGUAGES), read("tumhein kaun kaun si languages aati hain"))
        for (s in listOf("Ali Raza ko 500 diye", "Ali Raza ka khata dikhao", "kya time hua hai", "aaj ki sale batao"))
            for (t in listOf(AboutTopic.SETTING_LANGUAGE, AboutTopic.SETTING_PIN, AboutTopic.SETTING_VOICE, AboutTopic.SETTING_ANY))
                assertNotEquals(s, about(t), read(s))
    }
}
