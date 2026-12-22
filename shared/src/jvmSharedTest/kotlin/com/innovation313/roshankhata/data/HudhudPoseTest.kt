package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudVoiceMode.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** One pose for each thing he does, read from the same steady look as the halo and the words (22 Dec 2026, BC-1594). */
class HudhudPoseTest {

    private val moods = AnswerCard.Mood.values().toList() + null
    private val flags = listOf(false, true)

    @Test fun everyPhaseAndMoodHasExactlyOnePose() {
        for (m in moods) for (typing in flags) for (good in flags) for (trouble in flags) {
            assertEquals(HudhudPose.TALKING, HudhudPose.of(Phase.SPEAKING, m, typing, good, trouble))
            assertEquals(HudhudPose.LISTENING, HudhudPose.of(Phase.LISTENING, m, typing, good, trouble))
            assertEquals(HudhudPose.THINKING, HudhudPose.of(Phase.THINKING, m, typing, good, trouble))
        }
        assertEquals(HudhudPose.IDLE, HudhudPose.of(Phase.IDLE, null))
        assertEquals(HudhudPose.IDLE, HudhudPose.of(Phase.IDLE, AnswerCard.Mood.CALM))
        assertEquals("good news rests once its moment is over", HudhudPose.IDLE, HudhudPose.of(Phase.IDLE, AnswerCard.Mood.GOOD))
        assertEquals(HudhudPose.ALERT, HudhudPose.of(Phase.IDLE, AnswerCard.Mood.CARE))
    }

    @Test fun listeningOnlyWhenMicOpenOrTyping() {
        for (p in Phase.values()) for (m in moods) for (typing in flags) for (good in flags) for (trouble in flags) {
            if (p == Phase.LISTENING || typing) continue
            assertNotEquals("$p $m", HudhudPose.LISTENING, HudhudPose.of(p, m, typing, good, trouble))
        }
        assertEquals(HudhudPose.LISTENING, HudhudPose.of(Phase.IDLE, null, typing = true))
    }

    @Test fun troubleShowsAlertNotIdle() {
        for (m in moods) assertEquals(HudhudPose.ALERT, HudhudPose.of(Phase.IDLE, m, trouble = true))
    }

    @Test fun speakingBeatsHappy() {
        assertEquals(HudhudPose.TALKING, HudhudPose.of(Phase.SPEAKING, AnswerCard.Mood.GOOD, goodMoment = true))
        assertEquals(HudhudPose.HAPPY, HudhudPose.of(Phase.IDLE, AnswerCard.Mood.GOOD, goodMoment = true))
    }
}
