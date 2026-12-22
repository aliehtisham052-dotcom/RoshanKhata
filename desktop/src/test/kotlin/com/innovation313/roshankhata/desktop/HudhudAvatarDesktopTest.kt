package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.HudhudPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hudhud's picture on the computer's panel (22 Dec 2026): his pose follows the work and the answer, and each pose has its drawing. */
class HudhudAvatarDesktopTest {

    @Test
    fun hisPoseFollowsTheWorkAndThenTheAnswer() {
        assertEquals(HudhudPose.IDLE, HudhudDeskPose.of(false, AnswerCard.Mood.CALM, false))
        assertEquals(HudhudPose.THINKING, HudhudDeskPose.of(true, AnswerCard.Mood.CARE, true))
        assertEquals(HudhudPose.HAPPY, HudhudDeskPose.of(false, AnswerCard.Mood.GOOD, true))
        assertEquals("the glad moment passes", HudhudPose.IDLE, HudhudDeskPose.of(false, AnswerCard.Mood.GOOD, false))
        assertEquals(HudhudPose.ALERT, HudhudDeskPose.of(false, AnswerCard.Mood.CARE, false))
        assertTrue(HudhudDeskPose.GLAD_MS in 1_000L..2_000L)
    }

    @Test
    fun everyPoseHasItsPictureInTheProgram() {
        for (pose in HudhudPose.values()) {
            val path = HudhudDeskPose.picture(pose)
            assertNotNull("$path is not in the program", javaClass.classLoader.getResource(path))
        }
    }
}
