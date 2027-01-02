package com.innovation313.roshankhata.data

/** What reads a sentence for [MeantRead]: the model of this process ([MeantModel]), or a test's own. */
interface MeantSense {
    /** Null: there is no model, it is not ready, or it failed. The rules then answer alone. */
    fun read(text: String, previous: String, offered: String, role: String, names: ShopNames): Meaning.Reading?
    /** The device is slow: asked only where the rules are not sure. */
    val onlyUnsure: Boolean get() = false
}

/**
 * The one understanding model of this process (2 Jan 2027): loaded once, when the assistant first opens, off the screen's thread, and let go
 * when the device asks for its memory back. One reading at a time. A file that is missing, damaged or too big for the memory left is tried
 * once: the rules answer alone from then on, as they did before there was a model.
 */
object MeantModel : MeantSense {

    /** So many first readings are timed, and an average above this is too slow to wait for with every question. */
    const val TIMED = 5
    const val SLOW_MS = 900L

    @Volatile private var model: MeaningModel? = null
    @Volatile private var given = false
    @Volatile private var slow = false
    private var timeIt = false
    private var times = 0
    private var spent = 0L
    private var reader: MeaningReader? = null
    private var readerOf: ShopNames? = null

    override val onlyUnsure: Boolean get() = slow

    /** Whether it is in memory and can be read now. */
    val ready: Boolean get() = model != null

    /** Loads it unless it is here or could not be loaded before. Never on a screen's own thread. [timed]: a phone, whose first readings are timed. */
    fun prepare(timed: Boolean, load: () -> MeaningModel?) {
        if (model != null || given) return
        synchronized(this) {
            if (model != null || given) return
            timeIt = timed
            model = try { load() } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
            if (model == null) given = true
        }
    }

    /** Lets its memory go; the next opening of the assistant loads it again. Waits for a reading that is running: never on a screen's own thread. */
    @Synchronized
    fun release() {
        val m = model ?: return
        model = null
        reader = null
        readerOf = null
        m.close()
    }

    override fun read(text: String, previous: String, offered: String, role: String, names: ShopNames): Meaning.Reading? {
        // Not loaded yet: this question is not kept waiting for it.
        if (model == null) return null
        return synchronized(this) {
            val m = model ?: return null
            val r = reader.takeIf { same(readerOf, names) } ?: MeaningReader(m, names).also { reader = it; readerOf = names }
            val at = System.nanoTime()
            r.read(text, previous, offered, role).also { timed((System.nanoTime() - at) / 1_000_000) }
        }
    }

    private fun timed(ms: Long) {
        if (!timeIt || times >= TIMED) return
        times++
        spent += ms
        if (times == TIMED) slow = tooSlow(spent)
    }

    internal fun tooSlow(spent: Long): Boolean = spent / TIMED > SLOW_MS

    private fun same(a: ShopNames?, b: ShopNames): Boolean =
        a != null && (a === b || a.people == b.people && a.goods == b.goods && a.companies == b.companies && a.villages == b.villages && a.staff == b.staff)
}
