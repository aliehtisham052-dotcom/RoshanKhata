package com.innovation313.roshankhata.screens

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-283: a box of several lines lets Tab go on to the next control. */
class MultiLineTabLeavesTest {
    @Test
    fun aBoxIsOneLineOrLetsTabGo() = SharedScreenSource.all.forEach { (name, code) ->
        for (call in SharedScreenSource.calls(code, "OutlinedTextField"))
            assertTrue("$name: ${call.take(90)}", call.contains("singleLine = true") || call.contains("tabLeaves()"))
    }
}
