package com.innovation313.roshankhata.screens

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-128: a read that fails is said, never drawn as an empty day or as loading for ever. */
class ScreensFailLoudSourceTest {
    @Test
    fun aFailureIsAValueOfItsOwn() = runBlocking {
        assertEquals(Read.Ready(4), readOf { 4 })
        assertEquals(Read.Failed, readOf<Int> { throw IllegalStateException("disk") })
        assertEquals(listOf(Read.Ready(1)), flowOf(1).asRead().toList())
        assertEquals(listOf(Read.Ready(1), Read.Failed), flow { emit(1); throw IllegalStateException("disk") }.asRead().toList())
    }

    @Test(expected = CancellationException::class)
    fun aPageLeftIsNotAFailure() { runBlocking { readOf<Int> { throw CancellationException("left") } } }

    @Test
    fun everyReadingPageDrawsIt() {
        for (name in listOf("DayBookScreen.kt", "LapsedScreen.kt", "AgingScreen.kt", "SalesReportScreen.kt", "OrdersScreen.kt", "AuditScreen.kt", "ShiftScreen.kt")) {
            val code = SharedScreenSource.all.getValue(name)
            assertTrue(name, code.contains("ReadBox(") && code.contains("again++"))
            assertFalse("$name draws bare dots", code.contains("Text(\"…\""))
        }
    }

    @Test
    fun aDayIsHandedOnOnlyWhenRead() {
        val code = SharedScreenSource.all.getValue("DayBookScreen.kt")
        assertTrue(code.contains("if (got is Read.Ready) onLoaded("))
        assertEquals(1, Regex("""(?<!val )\bonLoaded\(""").findAll(code).count())
    }
}
