package com.innovation313.roshankhata.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-137: a picture on a shared screen has a name; the app's own icon on About stands over its name in words. */
class EveryImageNamedTest {
    @Test
    fun noPictureIsSilent() {
        val silent = SharedScreenSource.all.flatMap { (name, code) ->
            val calls = SharedScreenSource.calls(code, "Image")
            calls.forEach { assertTrue(name, it.contains("contentDescription =")) }
            calls.filter { it.contains("contentDescription = null") }.map { name }
        }
        assertEquals(listOf("AboutScreen.kt"), silent)
    }
}
