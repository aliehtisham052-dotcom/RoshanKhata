package com.innovation313.roshankhata.data
import java.io.File
object Probe2 {
    fun show(a: Hudhud.Ask): String = when (a) {
        is Hudhud.Ask.Entry -> "Entry(${a.amount.toLong()},${if (a.isGiven) "GAVE" else "GOT"},${a.ids}${if (a.priced) "" else ",unpriced"})"
        is Hudhud.Ask.Entries -> "Entries[" + a.entries.joinToString(";") { show(it) } + "]"
        is Hudhud.Ask.Guessed -> "Guessed<" + show(a.ask) + ">"
        is Hudhud.Ask.Now -> "Now<" + show(a.ask) + ">"
        is Hudhud.Ask.DidYouMean -> "DYM:${a.unsure}{" + a.options.joinToString(" | ") { show(it) } + "}"
        is Hudhud.Ask.Both -> "Both{" + show(a.first) + " & " + show(a.second) + "}"
        else -> a.toString().take(110)
    }
    @JvmStatic fun main(args: Array<String>) {
        val m = requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found (cwd must be <repo>/shared)" }
        HudhudSense.use(m)
        var book = args[0].split(",").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
        for (s in File(args[1]).readLines()) {
            if (s.isBlank() || s.startsWith("#")) { println(s); continue }
            if (s.startsWith("@book ")) { book = s.removePrefix("@book ").split(",").mapIndexed { i, n -> Hudhud.Name(i + 1L, n.trim()) }; println(s); continue }
            val out = try {
                if (" || " in s) { val (c, a) = Hudhud.understand(s.split(" || "), book, emptyList(), null, emptyList(), null, emptyList()); "[$c] " + show(a) }
                else show(Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList()))
            } catch (e: Throwable) { "EXC $e" }
            println("$s\t=> $out")
        }
    }
}
