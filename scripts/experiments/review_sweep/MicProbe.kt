package com.innovation313.roshankhata.data
import java.io.File
object MicProbe {
    @JvmStatic fun main(args: Array<String>) {
        val m = requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }
        HudhudSense.use(m)
        var book = args[0].split(",").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
        for (s0 in File(args[1]).readLines()) {
            if (s0.isBlank() || s0.startsWith("#")) { println(s0); continue }
            if (s0.startsWith("@book ")) { book = s0.removePrefix("@book ").split(",").mapIndexed { i, n -> Hudhud.Name(i + 1L, n.trim()) }; println(s0); continue }
            val s = if (" || " in s0) s0.split(" || ")[0] else s0
            val out = try {
                val parsed = VoiceEntry.parse(s, book.map { it.name }, null)
                val goods = if (parsed.question) null else VoiceEntry.goodsSaid(s)
                if ((parsed.amount == null || parsed.amount!! <= 0.0) && (goods == null || parsed.isGiven == null)) "NOAMOUNT"
                else if (VoiceQuestion.laterMoneyOnly(s)) "FUTURE"
                else if (VoiceQuestion.moneyNotMoved(s)) "NOTMOVED"
                else {
                    val met = SpokenParties.met(s, book, VoiceEntry.nameWords(s, book.map { it.name }))
                    val id = if (met.sure) met.ids.singleOrNull() else null
                    val d = KhataMicDraft.agreed(s, book, parsed.amount?.takeIf { it > 0.0 }, parsed.isGiven, id, null)
                    val side = if (d.agreed) parsed.isGiven else null
                    "MIC(${d.amount?.toLong()},${when (side) { true -> "GAVE"; false -> "GOT"; else -> "-" }},${id ?: "pick"}${if (goods != null) ",goods" else ""})"
                }
            } catch (e: Throwable) { "EXC $e" }
            println("$s0\t=> $out")
        }
    }
}
