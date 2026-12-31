package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How far his beak is open while he speaks (wp33, 23 Dec 2026). From the best the phone gives:
 *  1. the sound itself ([Sound]): Android hands the app a copy of the voice before it is played (onAudioAvailable, Android 7+), so its
 *     loudness is known for every moment;
 *  2. the words alone ([word]): the engine says when a word begins (onRangeStart, Android 8+, not every engine);
 *  3. neither: the beak stays a little open and still. It is never moved to a guess: a beak out of time looks worse than a quiet one.
 */
object HudhudLips {

    const val STEP_MS = 40
    /** Open and still, when the phone gives neither sound nor words. */
    const val UNKNOWN = 0.22f

    /** How loud each [STEP_MS] of the voice is, 0 to 1. Filled on the engine's own thread, read by the drawing. */
    class Sound(private val rate: Int, private val channels: Int = 1) {
        private val each = (rate.toLong() * STEP_MS / 1000).toInt().coerceAtLeast(1) * channels.coerceAtLeast(1)
        @Volatile private var loud = FloatArray(256)
        @Volatile var steps = 0
            private set
        private var sum = 0.0
        private var n = 0
        private var half = -1

        /** The next piece of 16-bit sound. */
        fun add(pcm: ByteArray) {
            var i = 0
            if (half >= 0 && pcm.isNotEmpty()) { sample((half or (pcm[0].toInt() shl 8)).toShort()); half = -1; i = 1 }
            while (i + 1 < pcm.size) { sample(((pcm[i].toInt() and 0xff) or (pcm[i + 1].toInt() shl 8)).toShort()); i += 2 }
            if (i < pcm.size) half = pcm[i].toInt() and 0xff
        }

        private fun sample(s: Short) {
            val v = s / 32_768.0
            sum += v * v
            if (++n < each) return
            val rms = sqrt(sum / n)
            sum = 0.0; n = 0
            if (steps == loud.size) loud = loud.copyOf(steps * 2)
            loud[steps] = open(rms)
            steps++
        }

        /** How far his beak is open [ms] into the sound; 0 past what has come. */
        fun at(ms: Long): Float {
            val x = (ms.toFloat() / STEP_MS - 0.5f).coerceAtLeast(0f)
            val i = x.toInt()
            if (i >= steps) return 0f
            val here = beat(i)
            val next = if (i + 1 < steps) beat(i + 1) else 0f
            return here + (next - here) * (x - i)
        }

        /**
         * Between the quietest and the loudest of the moments about it (31 Dec 2026, BC-3951): a voice that reads aloud falls only some
         * 10 dB between two syllables, so on loudness alone the beak stood open from the first word to the last. So it shuts between the
         * syllables and opens on each, the wider the louder the voice is there.
         */
        private fun beat(i: Int): Float {
            val all = loud
            var low = 1f; var high = 0f
            for (n in maxOf(0, i - ABOUT)..minOf(steps - 1, i + ABOUT)) { low = minOf(low, all[n]); high = maxOf(high, all[n]) }
            if (high < SOUND) return 0f
            // a sound that is held (a long vowel, his call's one note) stays open: there is nothing to beat
            val beats = ((high - low) / SWING).coerceAtMost(1f)
            // the quiet quarter between two syllables is shut, the loud end of one wide
            val part = if (high > low) (((all[i] - low) / (high - low) - 0.25f) / 0.6f).coerceIn(0f, 1f) else 1f
            return (all[i] * (1f - beats) + part * (0.45f + 0.55f * high) * beats).coerceIn(0f, 1f)
        }
    }

    /** From loudness to opening: silence (-42 dB) shut, a full voice (-12 dB) wide. */
    fun open(rms: Double): Float = if (rms <= 0.0) 0f else ((20 * log10(rms) + 42) / 30).toFloat().coerceIn(0f, 1f)

    /** The opening [ms] after a word of [letters] letters began: one opening for each two or three letters, less each time, then shut. */
    fun word(ms: Long, letters: Int): Float {
        val beats = ((letters + 1) / 3).coerceIn(1, 4)
        val part = ms / WORD_BEAT_MS
        if (ms < 0 || part >= beats) return 0f
        return (0.85f - 0.12f * part) * sin(PI * (ms % WORD_BEAT_MS) / WORD_BEAT_MS).toFloat()
    }

    private const val WORD_BEAT_MS = 170L

    /**
     * His beak's clock over one answer: the sound of each piece as the engine makes it ([begin], [add]: on the engine's own thread), when that piece
     * is heard ([started]), and the words' beginnings ([word]), which also set the clock right. [at] is asked by the drawing.
     */
    class Mouth {
        private class Piece(val sound: Sound, val rate: Int)

        private val pieces = LinkedHashMap<String, Piece>()
        private var saying: String? = null
        private var from = 0L
        private var wordAt = -1L
        private var letters = 0

        /** Nothing is said any more; what was made for it is let go. */
        @Synchronized fun clear() { pieces.clear(); saying = null; wordAt = -1L }

        /** Piece [id] is being made: [rate] samples a second of 16-bit sound; any other kind of sound is not read. */
        @Synchronized fun begin(id: String, rate: Int, channels: Int, bits16: Boolean) {
            if (!bits16 || rate <= 0) return
            // An engine that never says "started" cannot fill the memory.
            while (pieces.size >= KEPT) pieces.remove(pieces.keys.first())
            pieces[id] = Piece(Sound(rate, channels), rate)
        }

        /** His bird's call sounds from [now]: the beak opens with each note of it. */
        @Synchronized fun call(samples: ShortArray, rate: Int, now: Long) {
            val sound = Sound(rate)
            sound.add(HudhudChirp.bytes(samples))
            pieces[CALL] = Piece(sound, rate)
            saying = CALL
            from = now
            wordAt = -1L
        }

        fun add(id: String, pcm: ByteArray) { synchronized(this) { pieces[id] }?.sound?.add(pcm) }

        @Synchronized fun started(id: String, now: Long) { saying = id; from = now + LATE_MS; wordAt = -1L }

        /** A word of [size] letters begins, [frame] samples into its piece (0: the engine did not say). */
        @Synchronized fun word(id: String, now: Long, size: Int, frame: Int) {
            if (saying != id) return
            wordAt = now
            letters = size
            val rate = pieces[id]?.rate ?: return
            val said = now - frame * 1000L / rate
            if (frame > 0 && kotlin.math.abs(said - from) < TRUST_MS) from = said
        }

        /** How far his beak is open [now], 0 to 1; 0 while nothing is said. */
        @Synchronized fun at(now: Long): Float {
            val id = saying ?: return 0f
            val sound = pieces[id]?.sound
            if (sound != null && sound.steps > 0) return if (now < from) 0f else sound.at(now - from)
            if (wordAt >= 0L) return word(now - wordAt, letters)
            // The first word may only just be coming.
            return if (now - from < WAIT_MS) 0f else UNKNOWN
        }
    }

    /** So many steps to each side are about a moment (a syllable and the one after it); quieter than [SOUND] is silence; from [SWING] on the voice beats. */
    private const val ABOUT = 6
    private const val SOUND = 0.12f
    private const val SWING = 0.2f
    /** From the engine's "started" to the first sound out of the phone: it says so as it hands the sound over. A word's own mark sets it right. */
    const val LATE_MS = 90L
    private const val KEPT = 6
    private const val CALL = "call"
    private const val TRUST_MS = 1_500L
    private const val WAIT_MS = 500L
}
