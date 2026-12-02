package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR test safety net (the ANR audit of 2 Dec 2026, "Tests to add" 1, 2 and 4; L10), held in its place by a
 * SOURCE check, since the on-device parts run only on CI's emulator:
 *  - the monkey's ANRs are a ratchet that can only go down: scripts/anr_ratchet.txt's "ours" is at or under
 *    [CEILING], and the on-device workflow runs scripts/anr_guards.py (its self-test first) on the monkey's output;
 *  - EveryScreenOpensTest opens every screen under StrictMode (disk, network, slow calls; the app's frames only) and
 *    the main-thread watchdog, and reports each case under the tag anr_guards.py reads;
 *  - the watchdog beats every 16 ms on the main thread and keeps the longest gap.
 * Raising [CEILING] is a decision with a reason written beside it, never a way to make a run pass.
 */
class AnrSafetyNetTest {
    private val repo: File = listOf(File("."), File("..")).first { File(it, "scripts/anr_ratchet.txt").isFile }
    private fun read(path: String) = File(repo, path).readText()
    private val androidTest = "app/src/androidTest/java/com/innovation313/roshankhata/"

    @Test fun `the monkey's ANR ratchet only goes down`() {
        val ours = read("scripts/anr_ratchet.txt").lines().map { it.substringBefore('#').trim() }
            .single { it.startsWith("ours=") }.substringAfter('=').trim().toInt()
        assertTrue("scripts/anr_ratchet.txt ours=$ours is above the ceiling $CEILING: a ratchet only goes down", ours in 0..CEILING)
    }

    @Test fun `the on-device workflow holds the ratchet on the monkey's own output`() {
        val flow = read(".github/workflows/instrumented.yml")
        val step = flow.substringAfter("- name: ANR ratchet (monkey) and StrictMode report", "")
        assertTrue("the ratchet step is in instrumented.yml", step.isNotEmpty())
        val run = step.substringBefore("- name:")
        assertTrue("it runs whatever happened before", run.contains("if: always()"))
        assertTrue("its rules are self-tested first", run.indexOf("anr_guards.py --self-test") in 0 until run.indexOf("--monkey"))
        assertTrue(run.contains("--monkey /tmp/monkey_output.txt") && run.contains("--ratchet scripts/anr_ratchet.txt"))
        assertTrue("nothing turns its failure into a pass", !run.contains("|| true") && !run.contains("continue-on-error"))
        // The file the ratchet reads is the one the monkey writes.
        assertTrue(read("scripts/device-check.sh").contains("> /tmp/monkey_output.txt"))
        val guards = read("scripts/anr_guards.py")
        assertTrue("ours = the app's own package", guards.contains("""OURS = re.compile(r"NOT RESPONDING:\s*" + re.escape(APP))"""))
        assertTrue(guards.contains("""APP = "com.innovation313.""""))
    }

    @Test fun `every screen opens under StrictMode and the watchdog, reported under the tag the workflow reads`() {
        val test = read(androidTest + "EveryScreenOpensTest.kt")
        val case = test.substringAfter("fun opensRotatesAndComesBack() {").substringBefore("private fun openRotateAndComeBack(")
        val strict = case.indexOf("StrictModeWatch().start()")
        val dog = case.indexOf("MainThreadWatchdog().start()")
        val opened = case.indexOf("openRotateAndComeBack(seed)")
        assertTrue("both watches start before the screen opens", strict in 0 until opened && dog in 0 until opened)
        val after = case.substringAfter("} finally {")
        assertTrue("both stop in finally", after.contains("watchdog.stop()") && after.contains("strict.stopAndReport(screen"))
        val watch = read(androidTest + "StrictModeWatch.kt")
        for (detect in listOf(".detectDiskReads()", ".detectDiskWrites()", ".detectNetwork()", ".detectCustomSlowCalls()")) {
            assertTrue("StrictModeWatch misses $detect", watch.contains(detect))
        }
        assertTrue("only the app's frames count", watch.contains("""private const val APP = "com.innovation313.""""))
        assertTrue("report mode until the known lows are fixed", watch.contains("const val FAIL_DEFAULT = false"))
        assertTrue("the old policy is put back", watch.contains("StrictMode.setThreadPolicy(it)"))
        val tag = Regex("""const val TAG = "(\w+)"""").find(watch)?.groupValues?.get(1)
        assertEquals("the tag anr_guards.py reads", "AnrWatch", tag)
        assertTrue(read("scripts/anr_guards.py").contains("""LINE = re.compile(r"AnrWatch[^:]*:\s*(case=.*)$")"""))
    }

    @Test fun `the watchdog beats every 16 ms on the main thread and keeps the longest gap`() {
        val dog = read(androidTest + "MainThreadWatchdog.kt")
        assertTrue(dog.contains("const val PERIOD_MS = 16L"))
        assertTrue("it beats again after each beat", dog.contains("if (running) main.postDelayed(this, periodMs)"))
        assertTrue("the longest gap is kept", dog.contains("if (gap > longest) longest = gap"))
        assertTrue("a gap still open at the stop counts", dog.contains("Result(maxOf(longest, open), periodMs, beats, worstStack)"))
        assertTrue("its own test", File(repo, androidTest + "MainThreadWatchdogTest.kt").isFile)
    }

    private companion object {
        /** 0 on 2 Dec 2026: five green runs read, none with an ANR in the app's own package. */
        const val CEILING = 0
    }
}
