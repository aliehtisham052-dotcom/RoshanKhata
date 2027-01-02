package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.BookRecords
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.Meaning
import com.innovation313.roshankhata.words.W

/**
 * What the phone's card and the computer's card draw alike of the option rows and the pictures (2 Jan 2027, AnswerCard.optionCard and
 * AnswerCard.pictures): which glyph a choice wears, in what order the rows stand once one is opened, what a picture is called and what
 * stays hidden. Pure; the drawing is each platform's own (ui/HudhudCards.kt, desktop/HudhudCardsDesk.kt).
 */
object HudhudCardLook {

    /** The glyph on a choice's green tile, by what it asks. */
    enum class Glyph { GET, TIME, GOODS, ASK }

    fun glyph(ask: Hudhud.Ask): Glyph = when (ask) {
        is Hudhud.Ask.Guessed -> glyph(ask.ask)
        is Hudhud.Ask.Now -> glyph(ask.ask)
        is Hudhud.Ask.Meant -> glyph(ask.meaning)
        is Hudhud.Ask.Parties, is Hudhud.Ask.Figure, is Hudhud.Ask.Qarz, is Hudhud.Ask.Limit -> Glyph.GET
        is Hudhud.Ask.Person -> when (ask.facet) {
            Hudhud.Facet.LAST_PAYMENT, Hudhud.Facet.LAST_ENTRY, Hudhud.Facet.SINCE, Hudhud.Facet.PROMISE, Hudhud.Facet.ENTRIES -> Glyph.TIME
            else -> Glyph.ASK
        }
        is Hudhud.Ask.Moved -> if (ask.got) Glyph.TIME else Glyph.GOODS
        is Hudhud.Ask.WhenPays, is Hudhud.Ask.OnDays, is Hudhud.Ask.Clock, is Hudhud.Ask.Activity -> Glyph.TIME
        is Hudhud.Ask.Goods, is Hudhud.Ask.Took, is Hudhud.Ask.TopGoods, is Hudhud.Ask.Deliveries, is Hudhud.Ask.Reorder, is Hudhud.Ask.Cheapest,
        is Hudhud.Ask.NeedGoods, is Hudhud.Ask.Returns -> Glyph.GOODS
        else -> Glyph.ASK
    }

    /** The same of the understanding model's own reading: the last time or a day first, then goods, then money owed. */
    fun glyph(m: Meaning): Glyph = when {
        m.door != "book" && m.door != "do" -> Glyph.ASK
        m.want == "date" || m.pick == "last" || m.about == "promise" -> Glyph.TIME
        m.about in GOODS -> Glyph.GOODS
        m.about in OWED -> Glyph.GET
        else -> Glyph.ASK
    }

    private val GOODS = setOf("sale", "purchase", "stock", "expiry", "price", "return", "order")
    private val OWED = setOf("balance", "payment", "cash")

    /** The small line under the choices' heading: the card's own, else [usual]. */
    fun hint(lines: List<String>, usual: String): String = lines.filter { it.isNotBlank() }.joinToString("\n").ifEmpty { usual }

    /** The rows under the opened one, in the order they were offered; all of them while none is open. */
    fun <T> rest(options: List<T>, opened: T?): List<T> = options.distinct().filter { it != opened }

    /** The one customer's own picture a card is about, drawn beside his name; null: the pictures are rows. */
    fun person(pictures: List<BookRecords.Picture>): BookRecords.Picture? =
        pictures.singleOrNull()?.takeIf { it.kind == BookRecords.PictureOf.PERSON }

    /** What a picture is of, as a word key: the app's own words for it. */
    fun kindWord(kind: BookRecords.PictureOf): String = when (kind) {
        BookRecords.PictureOf.PERSON -> W.party_photo
        BookRecords.PictureOf.ENTRY, BookRecords.PictureOf.BILL -> W.bill_photo_label
        BookRecords.PictureOf.CHEQUE -> W.cheque_photo
        BookRecords.PictureOf.CASH -> W.cash_photo
    }

    /** A row's first line: whose face it is, else what the picture is of, in the words [say] gives for a key. */
    fun title(p: BookRecords.Picture, say: (String) -> String): String =
        p.who?.takeIf { p.kind == BookRecords.PictureOf.PERSON && it.isNotBlank() }?.let(Format::isolate) ?: say(kindWord(p.kind))

    /** A row's second line: the entry's own number where it has one, its day, and whose it is where the card's pictures are of more than one person. Null: nothing to say. */
    fun sub(p: BookRecords.Picture, all: List<BookRecords.Picture>): String? {
        val whose = p.who?.takeIf { p.kind != BookRecords.PictureOf.PERSON && it.isNotBlank() && all.mapNotNull { a -> a.who }.distinct().size > 1 }
        return listOfNotNull(p.number?.trim()?.takeIf { it.isNotEmpty() }?.let(Format::ltr), p.at?.let(Format::dateOnly), whose?.let(Format::isolate)).takeIf { it.isNotEmpty() }?.dotted()
    }

    /** The one dialog title of a picture shown large. */
    fun large(p: BookRecords.Picture, say: (String) -> String): String =
        listOfNotNull(title(p, say), p.at?.let(Format::dateOnly)).dotted()

    /** Whether [label] says only the name already written large over the lines. */
    fun sameName(label: String?, name: String?): Boolean =
        label != null && name != null && Format.unsealed(label).trim() == Format.unsealed(name).trim()

    /** Hidden money, as the balance on Home is: dots, never its length. */
    const val MASK = "\u2022 \u2022 \u2022"

    /** [text] with every amount in it as [MASK]: the shop's sign and the figure after it. Names, days and counts stay. */
    fun hide(text: String, sign: String = Currency.symbol): String =
        if (sign.isBlank()) text
        else Regex(Regex.escape(sign) + "[\\s\u00A0\u200E\u200F\u2066-\u2069]*[0-9\u0660-\u0669\u06F0-\u06F9][0-9\u0660-\u0669\u06F0-\u06F9.,\u066B\u066C]*(?<![.,])")
            .replace(text) { MASK }

    /** So many pictures are drawn at once; "More" shows as many again, so a book of hundreds is never read whole for one card. */
    const val AT_ONCE = 6
}
