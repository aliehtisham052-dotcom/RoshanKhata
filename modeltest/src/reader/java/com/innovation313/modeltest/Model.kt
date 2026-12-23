package com.innovation313.modeltest

/** What the native layer says after each call: jni.cpp's one head line and then the model's own text. */
data class Told(val status: String, val tokensIn: Int, val tokensOut: Int, val msRead: Double, val msWrite: Double, val error: String, val text: String) {
    val ok get() = status == "OK"

    companion object {
        fun of(bytes: ByteArray): Told {
            val s = String(bytes, Charsets.UTF_8)
            val f = s.substringBefore('\n').split('\t', limit = 6)
            if (f.size < 6) return Told("FAILED", 0, 0, 0.0, 0.0, "no answer from the native code", "")
            return Told(f[0], f[1].toIntOrNull() ?: 0, f[2].toIntOrNull() ?: 0, f[3].toDoubleOrNull() ?: 0.0, f[4].toDoubleOrNull() ?: 0.0, f[5], s.substringAfter('\n', ""))
        }
    }
}

/** A loaded model that reads one sentence at a time. Every call but [stop] waits, so none is made on the screen's thread. */
interface Model {
    fun open(fd: Int, progress: (Float) -> Unit): Told
    /** [keep]: a file that holds the shared text as read; taken when it fits, written when not. Null: always read anew. */
    fun prime(prefix: String, grammar: String, threads: Int, maxOut: Int, keep: String?, progress: (Float) -> Unit): Told
    fun ask(rest: String, limitMs: Long): Told
    /** A few words of the model's own about [prompt] alone, held to [grammar]; nothing of the shared text is read for it. */
    fun tell(prompt: String, grammar: String, maxOut: Int, limitMs: Long): Told
    fun describe(): String
    /** The chat template inside the open file; empty for none. */
    fun template(): String
    /** From any thread: ends the running call after its current step. */
    fun stop()
    fun clearStop()
    fun close()
}

/** llama.cpp through src/main/cpp/jni.cpp. */
class ModelNative(private val libDir: String) : Model {
    fun interface Listener { fun onProgress(part: Float) }

    private val handle: Long

    init {
        System.loadLibrary("modeltest")
        handle = create()
    }

    override fun open(fd: Int, progress: (Float) -> Unit) = Told.of(open(handle, libDir.toByteArray(), fd, Listener(progress)))
    override fun prime(prefix: String, grammar: String, threads: Int, maxOut: Int, keep: String?, progress: (Float) -> Unit) =
        Told.of(prime(handle, prefix.toByteArray(), grammar.toByteArray(), threads, maxOut, keep.orEmpty().toByteArray(), Listener(progress)))
    override fun ask(rest: String, limitMs: Long) = Told.of(ask(handle, rest.toByteArray(), limitMs))
    override fun tell(prompt: String, grammar: String, maxOut: Int, limitMs: Long) = Told.of(tell(handle, prompt.toByteArray(), grammar.toByteArray(), maxOut, limitMs))
    override fun describe() = String(describe(handle), Charsets.UTF_8)
    override fun template() = String(template(handle), Charsets.UTF_8)
    override fun stop() = stop(handle)
    override fun clearStop() = clearStop(handle)
    override fun close() = close(handle)

    private external fun create(): Long
    private external fun open(handle: Long, libDir: ByteArray, fd: Int, listener: Listener): ByteArray
    private external fun prime(handle: Long, prefix: ByteArray, grammar: ByteArray, threads: Int, maxOut: Int, keep: ByteArray, listener: Listener): ByteArray
    private external fun ask(handle: Long, rest: ByteArray, limitMs: Long): ByteArray
    private external fun tell(handle: Long, prompt: ByteArray, grammar: ByteArray, maxOut: Int, limitMs: Long): ByteArray
    private external fun describe(handle: Long): ByteArray
    private external fun template(handle: Long): ByteArray
    private external fun stop(handle: Long)
    private external fun clearStop(handle: Long)
    private external fun close(handle: Long)
}
