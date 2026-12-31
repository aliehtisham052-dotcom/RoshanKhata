package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The phone's side of the voice conversation (8 Dec 2026; it compiles only in CI) read as SOURCE, for what the pure rules
 * (HudhudVoiceModeTest) cannot reach: that the recogniser's glue asks THOSE rules at every session end, that the sheet's look
 * has one writer, and the owner's "premium mic" ask — the round button's pressed state, its listening state, the halo, and
 * the still path when the phone's animations are off.
 */
class HudhudVoiceSheetSourceTest {

    private val app: File = listOf("../app/src/main", "app/src/main").map(::File).first { it.isDirectory }
    private fun read(path: String) = File(app, path).readText()
    private val ui = "java/com/innovation313/roshankhata/ui/"
    private val sheet = read(ui + "HudhudSheet.kt")
    private val ears = read(ui + "HudhudEars.kt")
    private val ring = read(ui + "HudhudVoiceRing.kt")
    private val focus = read(ui + "HudhudFocus.kt")
    private val layout = read("res/layout/sheet_hudhud.xml")
    private val button = read("res/drawable/bg_hudhud_mic.xml")
    private val press = read("res/animator/hudhud_mic_press.xml")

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

    /** The XML element that declares [id], from its "<" to its end. */
    private fun element(xml: String, id: String): String {
        val at = xml.indexOf("android:id=\"@+id/$id\"")
        assertTrue("no $id", at >= 0)
        val start = xml.lastIndexOf('<', at)
        return xml.substring(start, xml.indexOf('>', at) + 1)
    }

    // ------------------------------------------------------------------------------- the recogniser's glue

    @Test fun `every session the recogniser ends goes through the one turn rule, and its errors through the one error rule`() {
        val goesOn = body(ears, "turnGoesOn")
        assertTrue(goesOn.contains("HudhudVoiceMode.afterSessionEnd("))
        assertTrue("the sheet is told nothing new: the table's CARRY", goesOn.contains("step(HudhudListen.MicEvent.CARRY)"))
        val listen = body(ears, "listen")
        // onError, onResults and the end of a segmented session each ask turnGoesOn; the old one-shot carry is gone.
        for (cb in listOf("override fun onError", "override fun onResults", "override fun onEndOfSegmentedSession")) {
            val from = listen.indexOf(cb)
            assertTrue(cb, from >= 0)
            val next = listen.indexOf("override fun ", from + cb.length).let { if (it < 0) listen.length else it }
            assertTrue("$cb asks turnGoesOn", listen.substring(from, next).contains("turnGoesOn(r, "))
        }
        assertTrue(listen.contains("HudhudVoiceMode.afterError("))
        assertFalse("the 7 Dec one-shot carry is not asked any more", ears.contains("HudhudListen.carryOn("))
        // A busy or lost recogniser is made anew once, and the turn's watch goes on with it.
        val fresh = body(ears, "freshAgain")
        assertTrue(fresh.contains("HudhudVoiceMode.FRESH_RETRY_MS") && fresh.contains("newTurn = false") && fresh.contains("startWatch(r)"))
    }

    @Test fun `the time between two sessions is not silence, and a carried session does not restart the quiet clock`() {
        val listen = body(ears, "listen")
        val ready = listen.substring(listen.indexOf("override fun onReadyForSpeech"), listen.indexOf("override fun onBeginningOfSpeech"))
        assertTrue(ready.contains("HudhudVoiceMode.resumeQuiet(readyAt, heardQuiet)"))
        val carry = body(ears, "carry")
        assertFalse("carry keeps the quiet clock", carry.contains("changedAt ="))
        assertTrue(carry.contains("heardQuiet ="))
    }

    @Test fun `Android 13's segmented session is asked only behind the API check, and its two callbacks are handled`() {
        val seg = ears.substring(ears.indexOf("private fun segmentedIntent") - 120, ears.indexOf("private fun segmentedIntent"))
        assertTrue("@RequiresApi(33) on segmentedIntent", seg.contains("@RequiresApi(33)"))
        assertTrue(body(ears, "segmentedIntent").contains("RecognizerIntent.EXTRA_SEGMENTED_SESSION"))
        val listen = body(ears, "listen")
        assertTrue(listen.contains("HudhudVoiceMode.segmented(Build.VERSION.SDK_INT, onDevice) && Build.VERSION.SDK_INT >= 33"))
        assertTrue(listen.contains("override fun onSegmentResults(segmentResults: Bundle)"))
        assertTrue(listen.contains("override fun onEndOfSegmentedSession()"))
        // A segment is joined to the turn's words, never replaces them.
        val segBody = listen.substring(listen.indexOf("override fun onSegmentResults"), listen.indexOf("override fun onEndOfSegmentedSession"))
        assertTrue(segBody.contains("HudhudListen.joined(before, seg)"))
    }

    // ------------------------------------------------------------------------------- words on the screen always get an answer

    /**
     * The owner (8 Dec 2026): "the words are written on top, but no result follows". Every way the phone could end a turn
     * that has words without answering them goes through "words win": the fault and the silent end (failed, nothing), the
     * error rule's WORDS way; a new turn never carries the last turn's words; a tap while thinking cannot reach the job.
     */
    @Test fun `every ending of a turn with words hands the words over`() {
        for (f in listOf("failed", "nothing")) {
            val b = body(ears, f)
            val win = b.indexOf("HudhudVoiceMode.wordsWin(")
            assertTrue("$f asks wordsWin first", win in 0 until b.indexOf("step(HudhudListen.MicEvent."))
            assertTrue("$f hands the words over", b.contains("heardWords(listOf(so))") && b.contains("MicNote.WORDS_KEPT"))
        }
        val listen = body(ears, "listen")
        val words = listen.substring(listen.indexOf("HudhudVoiceMode.ErrorWay.WORDS ->"))
        assertTrue(words.substring(0, words.indexOf("HudhudVoiceMode.ErrorWay.FAULT")).contains("endWith(so)"))
        val start = body(ears, "start")
        assertTrue("a new turn starts with no words", start.indexOf("heardSoFar = null") in start.indexOf("cancel()") until start.indexOf("step(HudhudListen.MicEvent.ARM)"))
        // The sheet: heard words go straight to a question.
        val heard = sheet.substring(sheet.indexOf("override fun onHeard"), sheet.indexOf("override fun onTrouble"))
        assertTrue(heard.contains("question(guesses, spoken = true)"))
    }

    @Test fun `a question always ends in one card, or in a report line saying who stopped it`() {
        val answer = body(sheet, "answer")
        assertTrue(answer.contains("MicNote.QUESTION") && answer.contains("MicNote.ANSWER,") && answer.contains("MicNote.ANSWER_COUNT"))
        assertTrue(answer.contains("MicNote.ANSWER_LOST"))
        // A slow answer (review, 8 Dec 2026): after ANSWER_WAIT_MS only a note — the answer is never cancelled for being slow, so
        // the real card still comes; only the job's own catch shows the failure card.
        assertTrue(answer.contains("view.postDelayed(late, HudhudVoiceMode.ANSWER_WAIT_MS)"))
        val late = answer.substring(answer.indexOf("val late = Runnable"), answer.indexOf("view.postDelayed(late, "))
        assertTrue(late.contains("note(R.string.hudhud_thinking)") && late.contains("MicNote.ANSWER_SLOW"))
        assertFalse("a slow answer is not cancelled", late.contains("cancel()") || late.contains("show("))
        assertTrue(answer.contains("Answered(heardFirst, null, HudhudBook.failed(ctx), emptyList())"))
        // The kind is noted where the card is shown, before a change of look leaves this sheet.
        assertTrue(answer.indexOf("cardShown = true") in 0 until answer.indexOf("result.answer.look?.let"))
        // Every stop of the job says who; the tap's KEEP (thinking) returns before anything is stopped.
        assertEquals(0, Regex("job\\?\\.cancel\\(\\)").findAll(sheet).count())
        val tap = body(sheet, "listen")
        assertTrue(tap.indexOf("HudhudVoiceMode.Tap.KEEP -> { refresh(byTap = true); return }") in 0 until tap.indexOf("hearMyself("))
        // Every cancel of a listening by the sheet says why.
        assertEquals(0, Regex("ears\\.cancel\\(\\)").findAll(sheet).count())
    }

    // ------------------------------------------------------------------------------- the review of 8 Dec 2026

    @Test fun `in the background the conversation ends, the microphone is let go and the focus is given back`() {
        assertTrue(body(sheet, "start").contains("host.lifecycle.addObserver(lifeWatch)"))
        assertTrue(body(sheet, "close").contains("host.lifecycle.removeObserver(lifeWatch)"))
        val watch = sheet.substring(sheet.indexOf("val lifeWatch"), sheet.indexOf("val lifeWatch") + 500)
        assertTrue(watch.contains("Lifecycle.Event.ON_STOP -> inBackground()") && watch.contains("Lifecycle.Event.ON_RESUME -> { view.removeCallbacks(awayTooLong); refresh() }"))
        val bg = body(sheet, "inBackground")
        for (k in listOf("endConversation(END_NOT_REOPENED)", "ears.open -> ears.stop()", "ears.cancel(HudhudEars.CANCEL_BACKGROUND)", "focus.release()"))
            assertTrue(k, bg.contains(k))
        // BC-2741: he does not talk on over the owner's music once he is left. He may finish only while he is really heard, the sound is
        // his and the shade shows him with its stop, and never past the limit; the sound is given back only once he is quiet.
        assertTrue(Regex("if \\(sounding && focus\\.granted\\) \\{[\\s\\S]*sign\\.standing[\\s\\S]*!up[\\s\\S]*stopSpeaking\\(\\)[\\s\\S]*awayTooLong, SpeakingSign\\.AWAY_MS\\)[\\s\\S]*\\} else \\{\\s*stopSpeaking\\(\\)").containsMatchIn(bg))
        assertTrue(bg.contains("if (!sounding) focus.release()"))
        // The halo's frame clock stops with the window, not only with the view.
        assertTrue(body(ring, "onWindowVisibilityChanged").contains("syncMotion()"))
        assertTrue(body(ring, "syncMotion").contains("windowVisibility == VISIBLE"))
    }

    private val sign = read(ui + "SpeakingSign.kt")

    @Test fun `the shade says that he speaks and never what he says`() {
        // BC-2745: only a kind of answer goes to the shade: the flow has no place for a word, and the sheet gives it none.
        assertEquals(1, Regex("sign\\.speaking\\(").findAll(sheet).count())
        assertTrue(sheet.contains("sign.speaking(if (a.money || a.rows.isNotEmpty()) SpeakingFlow.Kind.KHATA else SpeakingFlow.Kind.OTHER, longest)"))
        assertFalse("no text goes in", Regex("fun (speaking|put)\\([^)]*(String|CharSequence|Answer)").containsMatchIn(sign + read(ui + "SpeakingFlow.kt")))
        assertEquals("every word is one of the app's fixed ones", setOf("hudhud_name", "hudhud_sign_khata", "hudhud_sign_answer", "hudhud_speaking", "followup_queue_stop", "hudhud_sign_channel", "hudhud_sign_channel_desc"),
            Regex("R\\.string\\.(\\w+)").findAll(sign).map { it.groupValues[1] }.toSet())
        assertTrue(sign.contains("setVisibility(Notification.VISIBILITY_PRIVATE)") && sign.contains("setPublicVersion("))
        for (d in listOf("values", "values-ur", "values-b+ur+Latn", "values-hi", "values-ar", "values-fa", "values-sd", "values-bn", "values-in")) {
            val words = read("res/$d/strings.xml")
            for (k in listOf("hudhud_sign_khata", "hudhud_sign_answer")) {
                val line = Regex("name=\"$k\">([^<]*)<").find(words)!!.groupValues[1]
                assertFalse("$d $k has a place for a name or a figure", line.contains('%') || line.any { it.isDigit() })
            }
        }
    }

    @Test fun `the shade's sign goes with the voice, makes no sound, and asks for nothing new`() {
        assertTrue(body(sheet, "hush").contains("sign.quiet()") && body(sheet, "ended").contains("sign.quiet()") && body(sheet, "close").contains("sign.quiet()"))
        val take = body(sign, "take")
        assertTrue("the session goes before the notification", take.indexOf("s.release()") in 0 until take.indexOf("cancel(ID)"))
        assertTrue(sign.contains("IMPORTANCE_LOW") && sign.contains("setSound(null, null)") && sign.contains("enableVibration(false)"))
        assertTrue(sign.contains("setTimeoutAfter(longestMs)"))
        val manifest = read("AndroidManifest.xml")
        assertFalse(manifest.contains("android.permission.FOREGROUND_SERVICE") && !Regex("<uses-permission[^>]*FOREGROUND_SERVICE[^>]*tools:node=\"remove\"").containsMatchIn(manifest))
        assertTrue(Regex("SpeakingStopReceiver\"\\s*android:exported=\"false\"").containsMatchIn(manifest))
    }

    /** 31 Dec 2026, the film the owner approved: the page while he listens and looks, and what never leaves it. */
    @Test fun `the owner's words stand on the page while he listens, and a question back is never taken away`() {
        val live = body(sheet, "showLive")
        assertTrue("which Saleem? stays in sight", live.contains("val waits = choices.visibility == View.VISIBLE") && Regex("val (hears|looks) = [^\n]*&& !waits").findAll(live).count() == 2)
        assertTrue("only while the microphone is really open", live.contains("ears.listening"))
        assertTrue("a quick answer never blinks", live.contains("liveOn || late") && live.contains("LIVE_AFTER_MS"))
        assertTrue(body(sheet, "refresh").contains("showLive()"))
        val show = body(sheet, "show")
        assertTrue("the card is back with its answer", show.indexOf("liveWords = null") in 0 until show.indexOf("showLive()"))
        assertTrue(element(layout, "hudLive").contains("android:importantForAccessibility=\"noHideDescendants\""))
        assertTrue(body(sheet, "close").let { it.contains("removeCallbacks(liveSoon)") && it.contains("removeCallbacks(arriveNow)") })
    }

    @Test fun `the Personal tab opens from his settings alone`() {
        assertTrue(body(sheet, "styleTabs").contains("if (mayPersonal && personal) View.VISIBLE else View.GONE"))
        assertTrue(element(read("res/layout/sheet_hudhud_voice.xml"), "btnHudAbout").contains("android:visibility=\"gone\""))
    }

    @Test fun `every new card is read from its top`() {
        val show = body(sheet, "show")
        assertTrue(show.indexOf("scroll.scrollTo(0, 0)") > show.indexOf("last = a"))
    }

    @Test fun `the header never changes height from turn to turn`() {
        assertFalse("no hint line of its own", layout.contains("tvHudHint") || sheet.contains("tvHint"))
        val state = element(layout, "tvHudState")
        assertTrue(state.contains("android:lines=\"1\"") && state.contains("android:ellipsize=\"end\""))
        // At large text two lines, always two: set with the room, never with the word (HudhudSheet.fit).
        assertEquals(1, Regex("tvState\\.setLines\\(").findAll(sheet).count())
        assertTrue(body(sheet, "fit").contains("tvState.setLines(HudhudSheetSize.stateLines(scale))"))
    }

    @Test fun `one end of a session re-opens at most once, and a fresh start of an old turn does nothing`() {
        val listen = body(ears, "listen")
        for (cb in listOf("override fun onError(error: Int) {", "override fun onResults(results: Bundle?) {", "override fun onEndOfSegmentedSession() {")) {
            val at = listen.indexOf(cb)
            assertTrue(cb, at >= 0 && listen.substring(at, at + 160).contains("recognizer !== r || rearming"))
        }
        val again = body(ears, "again")
        assertTrue(again.indexOf("rearming = true") in 0 until again.indexOf("main.postDelayed"))
        assertTrue(again.substring(again.indexOf("main.postDelayed")).contains("rearming = false"))
        val cancel = body(ears, "cancel")
        assertTrue(cancel.contains("freshPending?.let { main.removeCallbacks(it) }") && cancel.contains("rearming = false"))
        val fresh = body(ears, "freshAgain")
        assertTrue(fresh.contains("val turn = turnId") && fresh.contains("turn != turnId") && fresh.contains("freshPending = go"))
        assertTrue(body(ears, "start").contains("turnId++"))
    }

    @Test fun `a session the owner did not ask for ends calmly, its length counts from ready, and the watch is the conversation's`() {
        val listen = body(ears, "listen")
        assertTrue(listen.contains("sessions > 1 || autoTurn"))
        assertTrue(body(ears, "start").contains("autoTurn = again"))
        val nothingWay = listen.substring(listen.indexOf("HudhudVoiceMode.ErrorWay.NOTHING ->"))
        assertTrue(nothingWay.substring(0, nothingWay.indexOf("HudhudVoiceMode.ErrorWay.FAULT")).contains("nothing()"))
        val ready = listen.substring(listen.indexOf("override fun onReadyForSpeech"), listen.indexOf("override fun onBeginningOfSpeech"))
        assertTrue(ready.contains("sessionAt = readyAt"))
        assertTrue(body(ears, "startWatch").contains("HudhudVoiceMode.watch(t, openedAt, firstWordAt, changedAt, so)"))
        assertFalse(ears.contains("HudhudListen.watch("))
    }

    // ------------------------------------------------------------------------------- the sheet

    @Test fun `the look has one writer, and the button, the halo, the hint and the focus follow what is shown`() {
        assertEquals("only refresh writes the status line", 1, Regex("tvState\\.text\\s*=").findAll(sheet).count())
        assertFalse("no second way to set the status", sheet.contains("fun setState("))
        val r = body(sheet, "refresh")
        for (k in listOf("look.offer(", "voiceRing.show(shown", "HudhudVoiceMode.status(shown, armed = ears.open || boxUp", "puppet.doing(HudhudActing.doingOf(shown))", "syncAction()",
            "focus.hold(HudhudVoiceMode.holdsFocus(shown, conversing, resumed, sounding))", "HudhudVoiceMode.speakingNow(talking, voiceJob?.isActive == true, speakJob?.isActive == true, resumed)",
            "btnMic.alpha = if (shown == HudhudVoiceMode.Phase.THINKING) THINKING_ALPHA else 1f"))
            assertTrue(k, r.contains(k))
        assertTrue("a refresh that must wait asks again", r.contains("view.postDelayed(lookAgain, wait)"))
        val close = body(sheet, "close")
        assertTrue(close.contains("focus.release()") && close.contains("view.removeCallbacks(lookAgain)"))
        // "Thinking" is the answer job's own life.
        assertTrue(body(sheet, "answer").contains("task.invokeOnCompletion"))
    }

    @Test fun `a tap is read by what the owner saw, and only the owner's tap plays the ready call`() {
        val tap = body(sheet, "listen")
        assertTrue(tap.contains("HudhudVoiceMode.tap(look.shown, ears.listening || boxUp, working = job?.isActive == true)"))
        assertTrue(tap.indexOf("HudhudVoiceMode.Tap.FINISH -> { finishByTap(); return }") in 0 until tap.indexOf("val cutSpeech = talking"))
        assertTrue(body(sheet, "hearMyself").contains("HudhudVoiceMode.readyCall(again, voiceOn)"))
        // The conversation's end says why in the report, and the turn limit is said on the card.
        assertTrue(body(sheet, "endConversation").contains("MicNote.CONVERSATION_END"))
        assertTrue(body(sheet, "mayListenAgain").contains("note(R.string.hudhud_conversation_wait)"))
        // MIC-8: a card he does not say (three Kamrans to choose from, a guess) ends the talk with one written line, never on his greeting.
        assertTrue(Regex("last\\?\\.quiet == true && last !== helloCard[^\n]*note\\(R\\.string\\.hudhud_conversation_wait\\)").containsMatchIn(body(sheet, "settle")))
    }

    @Test fun `while his voice goes on into the next listening, the pose does not flick to a mood in between`() {
        val settle = body(sheet, "settle")
        val going = settle.indexOf("listenSoon(spokenToEnd)")
        assertTrue(going >= 0 && settle.substring(going).contains("return"))
        // The look says "listening" through the breath (rearming), and what he does is asked from the look alone (22 Dec 2026).
        assertEquals("one writer of what he is doing", 1, Regex("puppet\\.doing\\(").findAll(sheet).count())
        assertFalse(settle.contains("puppet."))
    }

    // ------------------------------------------------------------------------------- Hudhud himself (wp33)

    private val puppet = read(ui + "HudhudPuppetView.kt")

    @Test fun `what he does comes from what was asked and from the card, and his thought is told as soon as it is known`() {
        val show = body(sheet, "show")
        assertTrue(show.contains("val acted = HudhudActChoice.of(") && show.contains("puppet.play(acted)") && show.contains("moodOf(a.mood), a.figure, a.rows.size, a.choice, a.reverent, a.greets"))
        val answer = body(sheet, "answer")
        assertTrue(answer.indexOf("puppet.think(HudhudActing.Thought.ANY)") in 0 until answer.indexOf("puppet.think(HudhudActChoice.thought(ask))"))
        assertTrue("before the book is read", answer.indexOf("puppet.think(HudhudActChoice.thought(ask))") < answer.indexOf("HudhudBook.answerCard("))
        assertTrue(answer.contains("asked = result.ask"))
        // Outside the answer only what is not about a figure: a finger on him (one tap flies him across, two there and back, three make him dance; by a
        // matter of faith a nod, and what he was at in the air ends), the flight he was asked for, a thing that did not work, and his flight in as the sheet
        // opens with the salaam after it (31 Dec 2026).
        assertEquals(9, Regex("puppet\\.play\\(").findAll(sheet).count())
    }

    @Test fun `he is read off the main thread, moves only where he is seen, and is never mirrored`() {
        assertTrue(puppet.substringAfter("worker.execute {").substringBefore("main.post").contains("read(pack, it, low)"))
        assertTrue(puppet.contains("catch (e: OutOfMemoryError)"))
        val moves = puppet.substringAfter("private fun moves(): Boolean =").substringBefore("\n")
        for (w in listOf("isAttachedToWindow", "isShown", "windowVisibility == VISIBLE", "Motion.enabled(context)")) assertTrue(w, moves.contains(w))
        assertTrue(body(puppet, "onDetachedFromWindow").contains("halt()"))
        assertTrue(element(layout, "hudSky").contains("android:layoutDirection=\"ltr\""))
        assertFalse(sheet.contains("scaleX = -1f") || puppet.contains("LAYOUT_DIRECTION_RTL"))
        // A screen reader hears one name: his own, not his picture's or the title's too.
        assertTrue(element(layout, "hudStage").contains("android:contentDescription=\"@string/hudhud_name\""))
        for (id in listOf("hudPuppet", "tvHudName", "hudGround", "hudShadow")) assertTrue(id, element(layout, id).contains("android:importantForAccessibility=\"no\""))
    }

    @Test fun `the phone and the computer show the same pictures, and no other drawing of him is left`() {
        val res = File(app, "res")
        for (d in res.listFiles().orEmpty()) for (f in d.list().orEmpty()) assertFalse("${d.name}/$f", f.startsWith("hudhud_") && f.endsWith(".webp") && f != "hudhud_face.webp")
        assertFalse(listOf("../desktop/src/main/resources/bird", "desktop/src/main/resources/bird").map(::File).any { it.isDirectory })
        val desk = listOf("../desktop/build.gradle.kts", "desktop/build.gradle.kts").map(::File).first { it.isFile }.readText()
        assertTrue(desk.contains("bird.pack") && !desk.contains("bird/*.webp"))
    }

    @Test fun `nothing waits for a call that does not sound`() {
        // R8a-01: a static track is ready only once its sound is written.
        val hold = read(ui + "HudhudChirpPlayer.kt").substringAfter("internal fun hold(")
        assertTrue(hold.indexOf("track.write(") in 0 until hold.indexOf("STATE_INITIALIZED) return"))
        assertTrue(body(sheet, "called").contains("else ears.hurry("))
        val called = body(read(ui + "HudhudVoice.kt"), "called")
        assertTrue(called.contains("main.removeCallbacks(go)") && called.contains("go.run()"))
        // A start that comes after its answer was stopped opens no beak, and every end shuts it.
        val voice = read(ui + "HudhudVoice.kt")
        assertTrue(voice.contains("if (utteranceId != null && ours(utteranceId)) mouth.started(utteranceId, now)"))
        for (f in listOf("finish", "failedTry", "stopNow", "shutdown")) assertTrue(f, body(voice, f).contains("mouth.clear()"))
    }

    // ------------------------------------------------------------------------------- the premium microphone (the owner, 8 Dec 07:11)

    @Test fun `the round button has a pressed state - a round ripple, a small sink, and a listening state with the gold ring`() {
        val mic = element(layout, "btnHudMic")
        assertTrue(mic.contains("android:background=\"@drawable/bg_hudhud_mic\""))
        assertTrue(mic.contains("android:stateListAnimator=\"@animator/hudhud_mic_press\""))
        // The ripple is masked to the circle, and the activated (listening) look exists.
        assertTrue(button.trimStart().let { it.contains("<ripple") } && button.contains("@android:id/mask"))
        assertTrue(button.contains("android:state_activated=\"true\"") && button.contains("@color/gold_on_dark"))
        // Pressed: both scales below 1; released: back to 1.
        val pressed = press.substring(press.indexOf("android:state_pressed=\"true\""), press.indexOf("</item>"))
        assertEquals(2, Regex("android:valueTo=\"0\\.9\\d*\"").findAll(pressed).count())
        assertTrue(pressed.contains("scaleX") && pressed.contains("scaleY"))
        assertEquals(2, Regex("android:valueTo=\"1\"").findAll(press.substring(press.indexOf("</item>"))).count())
        // The sheet sets the listening look, and nothing else scales the button (the press owns its size).
        assertTrue(body(sheet, "syncAction").contains("btnMic.isActivated = next == Action.STOP"))
        assertFalse("the button no longer swells with the voice", sheet.contains("btnMic.scaleX"))
        assertFalse(sheet.contains("btnMic.animate().scaleX"))
    }

    @Test fun `the halo sits behind the button, the right size, and has a still path when animations are off`() {
        val ringAt = layout.indexOf("@+id/hudVoiceRing")
        assertTrue("the halo is drawn first, under the button", ringAt in 0 until layout.indexOf("@+id/btnHudMic"))
        assertTrue(element(layout, "hudVoiceRing").contains("android:importantForAccessibility=\"no\""))
        assertTrue(ring.contains("BUTTON_SHARE = 56f / 76f"))
        // Moves only while something shows, it is on screen and the phone lets things move.
        val motion = body(ring, "syncMotion")
        assertTrue(motion.contains("Motion.enabled(context)") && motion.contains("isAttachedToWindow") && motion.contains("isShown"))
        assertTrue(body(ring, "onDetachedFromWindow").contains("stopMotion()"))
        // Every look has a still drawing (no clock): the ring at half way, the arc in place, the waves spread.
        val draw = body(ring, "onDraw")
        assertTrue(draw.contains("if (moving) t else 0.5f") && draw.contains("if (moving) (t + i.toFloat() / WAVES) % 1f else"))
        // The button's picture change is still too with animations off.
        val sync = body(sheet, "syncAction")
        assertTrue(sync.indexOf("!Motion.enabled(ctx)") in 0 until sync.indexOf("ValueAnimator.ofInt"))
    }

    @Test fun `the sheet has one height, one place to stand, and buttons a finger can take`() {
        assertTrue(sheet.contains("sheet.behavior.maxHeight =") && sheet.contains("HudhudSheetSize.height("))
        assertFalse("nothing eases the height any more", sheet.contains("SheetEase"))
        assertTrue(layout.contains("@+id/hudGround\"") && !layout.contains("hudPerch"))
        for (b in listOf("btnHudVoice", "btnHudSettings", "btnHudClose", "btnHudReplay")) {
            val e = element(layout, b)
            assertTrue(b, e.contains("android:layout_width=\"48dp\"") && e.contains("android:layout_height=\"48dp\""))
        }
        assertTrue(element(layout, "hudMicBox").contains("android:layout_width=\"72dp\""))
        // The word of what he is doing keeps its line, outside the part that scrolls.
        assertTrue(layout.indexOf("@+id/tvHudState") in 0 until layout.indexOf("<androidx.core.widget.NestedScrollView"))
        assertTrue("the Personal tab is never there by itself", element(layout, "hudTabs").contains("android:visibility=\"gone\""))
    }

    @Test fun `the halo has its own colours by day and by night, and focus never touches a volume`() {
        val day = read("res/values/colors.xml")
        val night = read("res/values-night/colors.xml")
        for (c in listOf("hudhud_voice_listen", "hudhud_voice_think", "hudhud_voice_speak")) {
            assertTrue("$c by day", day.contains("<color name=\"$c\">"))
            assertTrue("$c by night", night.contains("<color name=\"$c\">"))
        }
        assertFalse(focus.contains("setStreamVolume") || focus.contains("adjustStreamVolume") || focus.contains("setStreamMute"))
        assertTrue(focus.contains("AUDIOFOCUS_GAIN_TRANSIENT") && focus.contains("USAGE_ASSISTANT"))
    }
}
