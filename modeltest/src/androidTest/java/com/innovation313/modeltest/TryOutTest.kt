package com.innovation313.modeltest

import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The built app on a real Android with models of random numbers (tools/tryout.sh): only that it works, never how well it reads. */
@RunWith(AndroidJUnit4::class)
class TryOutTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private fun asset(n: String) = app.assets.open(n).use { it.readBytes().toString(Charsets.UTF_8) }

    @Test fun theScreenOpensAndCloses() {
        val i = Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val a = InstrumentationRegistry.getInstrumentation().startActivitySync(i)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertFalse(a.isFinishing)
        a.finish()
    }

    @Test fun aQwen3FileLoadsAnswersAndStops() = tryOut("random-qwen3.gguf")
    @Test fun aQwen35FileLoadsAnswersAndStops() = tryOut("random-qwen35.gguf")

    private fun tryOut(name: String) {
        val labels = asset("labels.tsv").lines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
        val prompt = Prompt(asset("prompt.txt"), asset("prompt_before.txt"), asset("prompt_after.txt"), asset("grammar.gbnf"), labels, 40)   // random numbers never end a sentence by themselves
        val engine = EngineToday(app.assets.open("sense.bin").use { it.readBytes() }, asset("pages.tsv"), asset("book.tsv"))
        assertEquals("entry_got", engine.read("Karim ne 500 diye").meaning)
        val s = Session(ModelNative(app.applicationInfo.nativeLibraryDir), engine, prompt)
        ParcelFileDescriptor.open(File("/data/local/tmp/$name"), ParcelFileDescriptor.MODE_READ_ONLY).use { f ->
            val wrong = s.load(f.fd, 2) { _, _ -> }
            assertNull(wrong?.error, wrong)
        }
        val p = s.ask("Karim ne 500 diye", 60_000)
        assertTrue(p.told.toString(), p.told.text.startsWith("{"))
        assertEquals("TIMEOUT", s.ask("Karim ne 500 diye", 1).told.status)
        s.stop()
        assertEquals("STOPPED", s.ask("Karim ne 500 diye", 60_000).told.status)
        s.begin()
        assertEquals("the same answer after a stop", p.told.text, s.ask("Karim ne 500 diye", 60_000).told.text)
        s.close()
    }
}
