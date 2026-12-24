package com.innovation313.roshankhata.data

/**
 * Hudhud's pose, from what he is doing (22 Dec 2026, BC-1594): one pure rule, the computer's panel's since the phone draws him from his parts
 * (wp33: [HudhudActing], [HudhudActChoice]). The phone's sheet used to
 * set the pose in fourteen places while the halo, the status words and the button followed the steady look
 * ([HudhudVoiceMode.Shown]), so he could cup his ear with the microphone closed. Now the pose is asked here from the same look.
 */
enum class HudhudPose {
    IDLE, LISTENING, THINKING, TALKING, HAPPY, ALERT;

    companion object {
        /**
         * [phase]: the look on the screen. [mood]: how the answer on show sits with the shop (null: none yet). [typing]: the owner is
         * writing to him. [goodMoment]: the short glad moment after good news, or after a tap on him. [trouble]: the last thing did
         * not work (nothing heard, the microphone refused or busy). What he is doing now comes before how he feels about it.
         */
        fun of(
            phase: HudhudVoiceMode.Phase, mood: AnswerCard.Mood?, typing: Boolean = false, goodMoment: Boolean = false, trouble: Boolean = false
        ): HudhudPose = when {
            phase == HudhudVoiceMode.Phase.SPEAKING -> TALKING
            phase == HudhudVoiceMode.Phase.LISTENING -> LISTENING
            phase == HudhudVoiceMode.Phase.THINKING -> THINKING
            goodMoment -> HAPPY
            typing -> LISTENING
            trouble -> ALERT
            mood == AnswerCard.Mood.CARE -> ALERT
            else -> IDLE
        }
    }
}
