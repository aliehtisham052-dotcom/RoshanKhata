package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The phone's microphone code (it compiles only in CI) read as SOURCE, for what the review of 85cd8d2 found (7 Dec 2026) and the pure
 * rules cannot reach (HudhudListen's own are HudhudMicFlowTest):
 *  - BC-792: a tap on the microphone while the answer's voice was still being got ready (voice.plan, the card asked again in the
 *    voice's language) cancelled only the wait for the screen; the plan came back, his voice spoke into the open microphone, its end
 *    was taken for a finished answer, the re-open found the microphone busy and the conversation ended. Every way to the microphone
 *    and every way the turn is taken from his voice goes through `silence()` (both jobs and the voice), and he counts as talking
 *    from the start of `say()`.
 *  - BC-794: `syncAction(stopping = true)` after a start that failed at once drew Stop over nothing.
 *  - BC-790/791/793 in HudhudEars: words before ready, the ready wait, and IGNORED written only for anomalies.
 */
class HudhudMicSheetSourceTest {

    private val root: File = listOf("../app/src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val sheet = File(root, "com/innovation313/roshankhata/ui/HudhudSheet.kt").readText()
    private val ears = File(root, "com/innovation313/roshankhata/ui/HudhudEars.kt").readText()

    /** The body of the first `fun <name>(` in [text], from its "{" to the matching "}". */
    private fun body(text: String, name: String): String {
        val at = Regex("\\bfun $name\\(").find(text)?.range?.first ?: error("no fun $name")
        val open = text.indexOf('{', text.indexOf(')', at))
        var depth = 0
        for (i in open until text.length) {
            when (text[i]) {
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return text.substring(open, i + 1) }
            }
        }
        error("unbalanced $name")
    }

    /** The names of the functions [text] declares around every place [needle] stands. */
    private fun functionsWith(text: String, needle: String): Set<String> {
        val decl = Regex("\\bfun (\\w+)\\(")
        return Regex(Regex.escape(needle)).findAll(text).map { m ->
            decl.findAll(text.substring(0, m.range.first)).last().groupValues[1]
        }.toSet()
    }

    @Test fun `silence stops both waits and the voice`() {
        val b = body(sheet, "silence")
        assertTrue(b.contains("speakJob?.cancel()") && b.contains("voiceJob?.cancel()") && b.contains("hush()"))
    }

    @Test fun `the voice's two waits are cancelled only by silence, by closing, or by a new wait of their own`() {
        assertEquals(setOf("silence", "close", "sayWhenHere"), functionsWith(sheet, "speakJob?.cancel()"))
        assertEquals(setOf("silence", "close", "say"), functionsWith(sheet, "voiceJob?.cancel()"))
    }

    @Test fun `the microphone opens only after everything that could still speak is stopped`() {
        val tap = body(sheet, "listen")
        assertTrue("the tap reads whether he speaks before stopping him", tap.indexOf("val cutSpeech = talking") in 0 until tap.indexOf("silence()"))
        val hear = body(sheet, "hearMyself")
        val stop = hear.indexOf("silence()")
        assertTrue("hearMyself stops the voice before ears.start", stop >= 0 && stop < hear.indexOf("ears.start("))
        assertTrue(hear.contains("voiceJob?.isActive == true") && hear.contains("speakJob?.isActive == true") && hear.contains("talking"))
        // A new question, a chip or a typed one (all through answer) takes the turn from the last answer's voice too.
        assertTrue(body(sheet, "answer").contains("silence()"))
    }

    @Test fun `he is talking from the start of say, and every early way out of it puts that back`() {
        val say = body(sheet, "say")
        val hush = say.indexOf("hush()")
        val mark = say.indexOf("talking = true")
        assertTrue("talking = true after the hush and before the voice job", hush in 0 until mark && mark < say.indexOf("voiceJob = "))
        val job = say.substring(say.indexOf("voiceJob = "))
        val outs = Regex("return@launch").findAll(job).toList()
        // 22 Dec 2026: a fifth, the phone's voice that never came back with a plan (HudhudListen.VOICE_WAIT_MS).
        // 24 Dec 2026: a sixth, the choice of names: it goes on to speak its question (BC-3800).
        assertEquals(6, outs.size)
        for (o in outs) {
            val before = job.substring(maxOf(0, o.range.first - 160), o.range.first)
            assertTrue("a way out of say() leaves him talking: …$before", before.contains("notSaying()") || before.contains("speakNow(a, plan.words.getString(R.string.hudhud_which_one), plan)"))
        }
        assertTrue(job.contains("speakNow(a, speech.text, plan)"))
    }

    /**
     * BC-794, kept through the voice conversation (8 Dec 2026): the round button's Stop follows the steady look, never an
     * assumption; the look is told the ears' own state (or the box's), and drops to idle at once when listening stops outside
     * a conversation (HudhudVoiceMode.showAtOnce) — a start that failed at once never leaves Stop over nothing.
     */
    @Test fun `the round button shows Stop only while the ears really listen`() {
        assertTrue("no Stop by assumption", !sheet.contains("syncAction(stopping"))
        assertTrue(body(sheet, "syncAction").contains("HudhudVoiceMode.showsStop(look.shown)"))
        assertTrue(body(sheet, "hearMyself").contains("refresh(byTap = !again)"))
        val r = body(sheet, "refresh")
        assertTrue(r.contains("HudhudVoiceMode.showAtOnce(byTap, want, conversing)") && r.contains("micBusy = ears.listening || boxUp"))
    }

    /** 22 Dec 2026 (MIC-3, BC-1598, BC-1599): his voice and a settings sheet never stand over an open microphone; a lost voice or sound ends. */
    @Test fun `the microphone is let go before he speaks, and a voice or a sound that is lost ends the talk`() {
        val say = body(sheet, "say")
        assertTrue(say.indexOf("takeTurnFromMic()") in 0 until say.indexOf("voiceJob = "))
        assertTrue(body(sheet, "openSettings").contains("takeTurnFromMic()"))
        assertEquals("settings open by one way", setOf("openSettings"), functionsWith(sheet, "HudhudVoiceSheet.show(host"))
        assertTrue(say.contains("withTimeoutOrNull(HudhudListen.VOICE_WAIT_MS)"))
        val now = body(sheet, "speakNow")
        assertTrue(now.contains("HudhudListen.speechLongest(") && now.contains("override fun onInterrupted()"))
        val taken = body(sheet, "soundTaken")
        assertTrue(taken.contains("silence()") && taken.contains("endConversation(END_FAULT)") && taken.contains("ears.cancel(HudhudEars.CANCEL_SOUND)"))
        // Google's box opens from the owner's own tap only: never from a fault by itself.
        assertTrue(body(sheet, "heardNothing").contains("HudhudListen.troubleCard("))
        assertTrue(!body(sheet, "onTrouble").contains("googleBox()"))
    }

    @Test fun `the ears follow the table for words before ready, the ready wait and the report`() {
        val step = body(ears, "step")
        assertTrue(step.contains("HudhudListen.reportIgnored(state, event)") && step.contains("MicNote.IGNORED"))
        assertEquals("IGNORED is written only in step", 1, Regex("MicNote\\.IGNORED").findAll(ears).count())
        // Words handed over before the ready call are heard (the step to HEARING from ARMING).
        assertTrue(body(ears, "heardWords").contains("state == HudhudListen.MicState.ARMING"))
        // The ready wait: posted after startListening, ended in every way out.
        val listen = body(ears, "listen")
        assertTrue(listen.contains("main.postDelayed(wait, HudhudListen.READY_WAIT_MS)"))
        assertTrue(listen.contains("HudhudListen.readyWaitOver(state)"))
        assertTrue(listen.indexOf("r.startListening(request)") in 0 until listen.indexOf("READY_WAIT_MS"))
        for (f in listOf("drop", "cancel", "heardWords", "nothing", "failed")) assertTrue("$f ends the ready wait", body(ears, f).contains("stopReadyWait()"))
        val ready = listen.substring(listen.indexOf("override fun onReadyForSpeech"))
        assertTrue("onReadyForSpeech ends the ready wait", ready.substring(0, ready.indexOf("override fun onBeginningOfSpeech")).contains("stopReadyWait()"))
        val partial = listen.substring(listen.indexOf("override fun onPartialResults"))
        assertTrue("words before ready start the watch", partial.substring(0, partial.indexOf("override fun onEvent")).contains("startWatch(r)"))
    }
}
