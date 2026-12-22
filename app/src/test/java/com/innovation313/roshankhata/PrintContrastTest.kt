package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** RK-275, W4-19 (22 Dec 2026): the address on a Minimal Slate bill was 2.65:1. Every design's small print, read from its palette. */
class PrintContrastTest {

    private fun lum(c: Int): Double {
        fun ch(v: Int) = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * ch(c shr 16 and 255) + 0.7152 * ch(c shr 8 and 255) + 0.0722 * ch(c and 255)
    }
    private fun ratio(a: Int, b: Int): Double { val (x, y) = listOf(lum(a), lum(b)).sortedDescending(); return (x + 0.05) / (y + 0.05) }
    private val white = 0xFFFFFF

    @Test fun `small print is at least 4,5 to 1 on whatever it stands on`() {
        val source = PhoneDSource.kt("data/InvoicePdfExport.kt")
        val standIn = Regex("""val onPrimaryMuted: Int = 0xFF([0-9A-F]{6})""").find(PhoneDSource.kt("data/InvoiceTemplateKit.kt"))!!.groupValues[1].toInt(16)
        val palettes = Regex("""InvoiceTemplateKit\.Palette\((.*?)\n        \)""", RegexOption.DOT_MATCHES_ALL).findAll(source).map { it.groupValues[1] }.toList()
        assertEquals(9, palettes.size)
        palettes.forEachIndexed { i, text ->
            fun colour(name: String): Int? = Regex("""(?<!\w)$name = (0xFF([0-9A-F]{6})|Color\.WHITE)""").find(text)
                ?.let { m -> m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt(16) ?: white }
            val page = colour("pageBackground") ?: white
            val sub = colour("onPrimaryMuted") ?: standIn
            val band = if (text.contains("bandFilled = false")) listOf(page) else listOfNotNull(colour("primary"), colour("primaryMid"), colour("primaryEnd"))
            for (under in band) assertTrue("design ${i + 1}: address ${ratio(sub, under)}", ratio(sub, under) >= 4.5)
            for (under in listOf(page, colour("boxFill")!!)) {
                assertTrue("design ${i + 1}: labels ${ratio(colour("muted")!!, under)}", ratio(colour("muted")!!, under) >= 4.5)
                assertTrue("design ${i + 1}: ink", ratio(colour("ink")!!, under) >= 4.5)
            }
        }
    }

    @Test fun `the pale card lines are not back`() {
        val cards = PhoneDSource.kt("ui/CardTemplates.kt")
        fun hex(s: String) = s.toInt(16)
        fun has(card: String, colour: String, on: String, floor: Double = 4.5) {
            assertTrue("$card has #$colour", PhoneDSource.body(cards, card).contains("#$colour"))
            assertTrue("$card ${ratio(hex(colour), hex(on))}", ratio(hex(colour), hex(on)) >= floor)
        }
        has("salon", "7A5C10", "FFF9F3"); has("fieldCard", "8A5422", "F7F6F2"); has("kiryana", "854F0B", "FFFFFF")
        has("dairy", "3B6D11", "FFFFFF"); has("dairy", "2F5A0C", "FFFFFF"); has("glass", "12704F", "FFFFFF")
    }
}
