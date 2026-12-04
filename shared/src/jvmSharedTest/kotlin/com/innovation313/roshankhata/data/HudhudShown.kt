package com.innovation313.roshankhata.data

/**
 * A reading as the owner's lists and the review sets name it: "Figure:TO_GET", "Help:screen_zakat", "Voice".
 * One spelling for every test that compares readings (lesson 128: no second copy).
 */
object HudhudShown {
    fun of(a: Hudhud.Ask): String = when (a) {
        is Hudhud.Ask.Guessed -> of(a.ask)
        // "As it stands now" (15 Nov 2026) only adds a note to the card; what was understood is the ask inside it.
        is Hudhud.Ask.Now -> of(a.ask)
        // A question asked first (D15) answers nothing: it is spelt as what it asks ("Unsure:SIDE"), never as its first chip.
        is Hudhud.Ask.DidYouMean -> a.unsure?.let { "Unsure:$it" } ?: a.options.firstOrNull()?.let { of(it) } ?: "DidYouMean"
        is Hudhud.Ask.Help -> "Help:" + a.key
        is Hudhud.Ask.Figure -> "Figure:" + a.kind
        is Hudhud.Ask.Count -> "Count:" + a.thing + ":" + a.window
        // Round 4 (4 Dec 2026): a ranking says its measure and days, a count its kind, so a gold row holds the meaning, not only the kind.
        is Hudhud.Ask.Rank -> "Rank:" + a.q.by + ":" + a.q.window
        // Wave 2 (4 Dec 2026): a threshold count says its side and figure ("Tally:CUSTOMERS_TO_GET:>10000"); none, as before.
        is Hudhud.Ask.Tally -> "Tally:" + a.q.of + (a.q.amount?.let { ":" + (if (a.q.above) ">" else "<") + (if (a.q.inclusive) "=" else "") + it.toLong() } ?: "")
        // Wave 2: D63 cheque validity / what is recorded, D58 limit room / advice / habit, D60 the cheapest supplier.
        is Hudhud.Ask.Cheque -> "Cheque:" + a.of
        is Hudhud.Ask.Limit -> "Limit:" + a.of
        is Hudhud.Ask.Cheapest -> "Cheapest:" + (if (a.goods.isEmpty()) "ALL" else "ITEM")
        is Hudhud.Ask.Status -> "Status:" + a.of
        is Hudhud.Ask.Person -> "Person:" + a.facet
        is Hudhud.Ask.Goods -> "Goods:" + a.facet
        is Hudhud.Ask.Shop -> "Shop:" + a.facet
        is Hudhud.Ask.About -> "About:" + a.topic
        is Hudhud.Ask.Chat -> "Chat:" + a.talk
        is Hudhud.Ask.NeedName -> "NeedName:" + a.facet
        is Hudhud.Ask.Period -> "Period:" + a.measure
        else -> a.javaClass.simpleName
    }
}
