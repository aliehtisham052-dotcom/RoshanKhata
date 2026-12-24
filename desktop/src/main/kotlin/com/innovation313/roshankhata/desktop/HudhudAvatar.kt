package com.innovation313.roshankhata.desktop

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.HudhudPose
import com.innovation313.roshankhata.data.HudhudVoiceMode
import kotlinx.coroutines.delay

/**
 * Hudhud himself on the computer's panel (22 Dec 2026): small, in one place, in the pose of what he is doing — thinking while the book is
 * read, glad a moment after good news, concerned while there is something to see to. The rule is [HudhudPose]; the six
 * drawings are the program's own (resources/bird), since wp33 the phone draws him from his parts, cut from them (scripts/bird/build_parts.py). No perch, no flight and no voice here: those are the phone's.
 */
object HudhudDeskPose {
    const val GLAD_MS = 1_400L
    const val FADE_MS = 160
    const val SIZE_DP = 56

    /** The pose: [busy] a question being worked out, [mood] the card on show, [glad] the moment after good news. */
    fun of(busy: Boolean, mood: AnswerCard.Mood?, glad: Boolean): HudhudPose = HudhudPose.of(
        if (busy) HudhudVoiceMode.Phase.THINKING else HudhudVoiceMode.Phase.IDLE, mood, goodMoment = glad
    )

    /** Its picture among the program's own resources. */
    fun picture(pose: HudhudPose): String = "bird/hudhud_" + pose.name.lowercase() + ".webp"
}

/** [card]: the answer on show (a new one with good news is glad again). He says nothing to a screen reader: the answer does. */
@Composable
fun HudhudAvatar(busy: Boolean, card: AnswerCard, modifier: Modifier = Modifier) {
    var glad by remember { mutableStateOf(false) }
    LaunchedEffect(card) {
        glad = card.mood == AnswerCard.Mood.GOOD
        if (glad) {
            delay(HudhudDeskPose.GLAD_MS)
            glad = false
        }
    }
    Crossfade(HudhudDeskPose.of(busy, card.mood, glad), modifier.size(HudhudDeskPose.SIZE_DP.dp), tween(HudhudDeskPose.FADE_MS), label = "hudhud") { pose ->
        Image(painterResource(HudhudDeskPose.picture(pose)), contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}
