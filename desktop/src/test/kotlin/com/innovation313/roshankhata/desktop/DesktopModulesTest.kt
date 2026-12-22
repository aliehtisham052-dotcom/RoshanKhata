package com.innovation313.roshankhata.desktop

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-233: the app's own Java carries the Access Bridge; without it no Windows screen reader hears the window. */
class DesktopModulesTest {

    @Test
    fun `the packaged Java names jdk accessibility`() {
        val modules = File(DeskSource.module, "build.gradle.kts").readText().lines().single { it.trim().startsWith("modules(") }
        assertTrue(modules, "\"jdk.accessibility\"" in modules)
        assertTrue("\"jdk.accessibility\"" in DeskSource.of("RuntimeSelfCheck.kt"))
    }
}
