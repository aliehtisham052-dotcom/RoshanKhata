package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** BC-2879: a red cross stood beside "Live sync joined", so the step that failed said it had worked. Both platforms. */
class FailedStepWordsTest {

    private val steps = listOf(
        W.restore_step_checked to W.restore_step_checked_failed, W.restore_step_kept to W.restore_step_kept_failed,
        W.restore_step_replaced to W.restore_step_replaced_failed, W.restore_step_photos to W.restore_step_photos_failed,
        W.restore_step_joined to W.restore_step_joined_failed
    )

    @Test fun `a failed step reads as failed, the others as they were`() {
        val run = RestoreRun(listOf("Kept", "Joined"), listOf("So it can be undone", null), null, listOf("Not kept", "Not joined"))
        run.done(0); run.start(1)
        assertEquals("Joined", run.label(1))
        run.failRunning()
        assertEquals("Kept", run.label(0))
        assertEquals("So it can be undone", run.detail(0))
        assertEquals("Not joined", run.label(1))
        run.failed(0)
        assertEquals("Not kept", run.label(0))
        assertNull(run.detail(0))
    }

    /** BC-2887: a restore that stopped at its first step still listed "Book replaced" under "Not restored". */
    @Test fun `a step never reached does not read as done when it is over`() {
        val run = RestoreRun(listOf("Kept", "Replaced", "Joined"), listOf(null, null, "Every device"), null, listOf("Not kept", "Not replaced", "Not joined"))
        run.start(0)
        assertEquals("Joined", run.label(2))
        run.failed(0)
        run.finish("Not restored", null)
        assertEquals(listOf("Not kept", "Not replaced", "Not joined"), run.labels.indices.map { run.label(it) })
        assertNull(run.detail(2))
        val phone = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }
        assertTrue(File(phone, "app/src/main/java/com/innovation313/roshankhata/ui/RestoreSteps.kt").readText().substringAfter("fun finish(").substringBefore("crossFade(title").contains("StepMark.State.WAIT"))
    }

    @Test fun `every step has a second wording in each of the nine languages`() {
        val english = desktopWords(Locale.ENGLISH)
        for (tag in listOf("en", "ur", "ur-Latn", "sd", "hi", "bn", "fa", "ar", "in")) {
            val words = desktopWords(Locale.forLanguageTag(tag))
            for ((done, failed) in steps) {
                assertNotEquals("$tag $done", words.text(done), words.text(failed))
                if (tag != "en") assertNotEquals("$tag $failed is not translated", english.text(failed), words.text(failed))
            }
        }
    }

    /** The phone's screens hand every step of a restore both wordings; only a shop's row, a bare name, has one. */
    @Test fun `the phone gives each restore step its failed words`() {
        val app = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }
        for (name in listOf("BackupActivity.kt", "SnapshotsActivity.kt")) {
            val made = File(app, "app/src/main/java/com/innovation313/roshankhata/$name").readLines()
                .filter { it.contains("RestoreSteps.Step(getString(R.string.restore_step_") }
            assertTrue(name, made.size >= 3)
            for (line in made) {
                val step = Regex("R\\.string\\.(restore_step_\\w+)").find(line)!!.groupValues[1]
                assertTrue("$name: $line", line.contains("failed = getString(R.string.${step}_failed)"))
            }
        }
    }
}
