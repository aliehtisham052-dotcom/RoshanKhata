package com.innovation313.roshankhata.data

import java.io.IOException
import java.nio.ByteBuffer
import java.util.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sums of [MeaningModel], held to Python's (scripts/hudhud_model/export.py) on a made-up model of a few KB. */
class MeaningModelTest {

    @Test fun everyAnswerIsPythonsAnswer() {
        val model = MeaningTiny.model()
        for (c in MeaningTiny.cases) {
            val r = model.read(c.now, c.previous, c.offered, c.role)
            assertEquals(c.now, c.reads.map { it.first }, r.reads.map { MeaningTiny.words(it.meaning) })
            for ((a, b) in c.reads.zip(r.reads)) assertEquals(c.now, a.second, b.p, 0.001f)
            assertEquals(c.now, c.act, r.act)
            assertEquals(c.now, c.tone, r.tone)
            assertArrayEquals(c.now, c.place.toFloatArray(), r.vector, 0.001f)
        }
    }

    @Test fun theSameBitsWithOneThreadOrFour() {
        val one = MeaningTiny.model(1)
        for (threads in 2..4) {
            val many = MeaningTiny.model(threads)
            try {
                for (c in MeaningTiny.cases) {
                    val a = one.read(c.now, c.previous, c.offered, c.role)
                    val b = many.read(c.now, c.previous, c.offered, c.role)
                    assertArrayEquals(a.vector, b.vector, 0f)
                    assertEquals(a.reads, b.reads)
                }
            } finally { many.close() }
        }
    }

    @Test fun aSentenceIsReadTheSameWhateverWasReadBefore() {
        val model = MeaningTiny.model()
        val first = model.read(MeaningTiny.cases[0].now).vector
        for (c in MeaningTiny.cases) model.read(c.now, c.previous, c.offered, c.role)
        assertArrayEquals(first, model.read(MeaningTiny.cases[0].now).vector, 0f)
    }

    @Test fun neverTwoReadingsWithTheSameAnswer() {
        val model = MeaningTiny.model()
        val rows = setOf("who", "which", "list")
        for (c in MeaningTiny.cases) {
            val r = model.read(c.now, c.previous, c.offered, c.role).reads
            assertTrue(r.size in 1..6)
            assertEquals(r.size, r.map { it.meaning.copy(want = if (it.meaning.want in rows) "rows" else it.meaning.want) }.toSet().size)
            assertEquals(r, r.sortedByDescending { it.p })
            assertTrue(r.sumOf { it.p.toDouble() } <= 1.00001)
        }
    }

    @Test fun aSentenceWithNothingBeforeItStartsATalk() =
        assertTrue(MeaningTiny.cases.all { MeaningTiny.model().read(it.now).act == "new" })

    @Test fun bothLoopsGiveTheSameWholeNumber() {
        val r = Random(7)
        for (n in listOf(1, 2, 15, 16, 17, 384, 1536)) {
            val a = ByteArray(n).also { r.nextBytes(it) }
            val b = ByteArray(n).also { r.nextBytes(it) }
            val want = a.indices.sumOf { a[it] * b[it] }
            assertEquals(want to want, MeaningModel.dots(a, b))
        }
        val low = ByteArray(1536) { -127 }
        assertEquals(1536 * 127 * 127, MeaningModel.dots(low, low).first)
    }

    @Test fun theCurvesAreTheKnownCurves() {
        for (i in -160..0) { val x = i / 2f; assertEquals(Math.exp(x.toDouble()), MeaningModel.exp(x).toDouble(), 2e-7) }
        assertEquals(1f, MeaningModel.exp(0f), 0f)
        for ((x, y) in listOf(0.0 to 0.0, 1.0 to 0.8413447, -1.0 to -0.1586553, 2.5 to 2.4844758, -3.0 to -0.0040497, 9.0 to 9.0, -9.0 to 0.0))
            assertEquals(y, MeaningModel.gelu(x.toFloat()).toDouble(), 3e-6)
    }

    @Test fun aBufferIsReadLikeAStreamAndNotMoved() {
        val b = ByteBuffer.wrap(MeaningTiny.bytes())
        val c = MeaningTiny.cases[1]
        assertArrayEquals(MeaningTiny.model().read(c.now).vector, MeaningModel.load(b, 1).read(c.now).vector, 0f)
        assertEquals(0, b.position())
    }

    @Test fun aFileThatIsNotWholeIsRefused() {
        val good = MeaningTiny.bytes()
        assertThrows(IOException::class.java) { MeaningModel.load(ByteArray(0).inputStream()) }
        assertThrows(IOException::class.java) { MeaningModel.load(good.copyOf(good.size / 2).inputStream()) }
        assertThrows(IOException::class.java) { MeaningModel.load(good.copyOf().also { it[0] = 'X'.code.toByte() }.inputStream()) }
        assertThrows(IOException::class.java) { MeaningModel.load(good.copyOf().also { it[8] = 9 }.inputStream()) }
        // One weight changed by one: only the seal can tell.
        assertThrows(IOException::class.java) { MeaningModel.load(good.copyOf().also { it[good.size * 3 / 4] = (it[good.size * 3 / 4] + 1).toByte() }.inputStream()) }
    }
}
