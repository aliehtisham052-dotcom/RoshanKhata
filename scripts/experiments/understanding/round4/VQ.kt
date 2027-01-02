package com.innovation313.roshankhata.data
import java.text.Normalizer
import java.util.Locale
object VoiceQuestion {
    private val MARKS = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640\\u0300-\\u036F]")
    private val PUNCT = Regex("[\\p{Punct}،؟۔!?\u0964\u0965\u061B]")
    private val SPACES = Regex("[\\s\u00A0]+") // a figure pasted from the app carries a no-break space
    internal fun normalise(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(MARKS, "").replace('\u200C', ' ').replace('\u200D', ' ')
        .replace("\u09DF", "\u09AF\u09BC").replace("\u09DC", "\u09A1\u09BC").replace("\u09DD", "\u09A2\u09BC")
        .lowercase(Locale.ROOT)
        .replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('ه', 'ہ').replace('ة', 'ہ').replace('\u06D5', 'ہ')
        .replace("\u093C", "") // Devanagari nukta: ज़ and ज are one word to a listener
        .replace('\u0901', '\u0902') // Devanagari chandrabindu and anusvara: हूँ and हूं are one word
        .replace(PUNCT, " ")
        .replace(SPACES, " ").trim()
}
