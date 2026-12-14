package com.innovation313.roshankhata.data
import java.io.File
/**
 * Plan section 15.5 (14 Dec 2026): every corpus sentence that says "Kamran" is said again with "Pappu" (a confirmed alias of
 * Kamran) and read three ways: the original (the real name), the new sentence with no alias (plain), and with the alias. The alias
 * reading must be one of the other two: the real name's reading (resolved) or the plain one (held). OTHER lines are faults.
 * Run like Probe2 (README.md): `... AliasProbe "<default book>" corpus.txt`. Also times the golden gate on this computer.
 */
object AliasProbe {
    @JvmStatic fun main(args: Array<String>) {
        HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()))
        var book = args[0].split(",").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
        var n = 0; var same = 0; var kept = 0; var other = 0; var draftOther = 0; var heldDraft = 0
        val t0 = System.nanoTime()
        for (s in File(args[1]).readLines()) {
            if (s.isBlank() || s.startsWith("#")) continue
            if (s.startsWith("@book ")) { book = s.removePrefix("@book ").split(",").mapIndexed { i, x -> Hudhud.Name(i + 1L, x.trim()) }; continue }
            if (" || " in s) continue
            val target = book.firstOrNull { it.name == "Kamran" } ?: continue
            if (!Regex("\\bKamran\\b").containsMatchIn(s) || s.contains("Kamran's")) continue
            val said = s.replace(Regex("\\bKamran\\b"), "Pappu")
            val alias = Alias(1L, AliasKind.PARTY, target.id, "pappu", "Pappu", target.name, 0L, 0L, 0L, true)
            val orig = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())
            val plain = Hudhud.understand(said, book, emptyList(), null, emptyList(), null, emptyList())
            val got = Hudhud.understand(said, book, emptyList(), null, emptyList(), null, emptyList(), listOf(alias))
            n++
            when {
                got == orig -> same++
                got == plain -> { kept++; if (Probe2.show(orig).contains("Entry(") && orig != plain) heldDraft++ }
                else -> { other++; val d = Probe2.show(got).contains("Entry("); if (d) draftOther++; println("OTHER\t$said\n\torig  ${Probe2.show(orig)}\n\tplain ${Probe2.show(plain)}\n\tgot   ${Probe2.show(got)}") }
            }
        }
        println("# sentences $n: as-the-real-name $same, plain-kept $kept (of them the real name would draft differently: $heldDraft), other $other (with a draft: $draftOther); ${(System.nanoTime() - t0) / 1_000_000} ms")
        val g0 = System.nanoTime(); val v = HudhudAliasGate.check("pappu", AliasKind.PARTY); val g1 = System.nanoTime()
        val v2 = HudhudAliasGate.check("ko", AliasKind.PARTY); val g2 = System.nanoTime()
        val v3 = HudhudAliasGate.check("ko", AliasKind.PARTY, full = false); val g3 = System.nanoTime()
        println("# gate full pappu ${(g1 - g0) / 1_000_000} ms $v; full ko ${(g2 - g1) / 1_000_000} ms $v2; quick ko ${(g3 - g2) / 1_000_000} ms $v3")
    }
}
