package com.innovation313.modeltest

/**
 * The files the tests are about, by the SHA-256 their pages show (huggingface.co/unsloth: stored copies of 21 Dec, 15 Oct, 14 Dec and
 * 23 Dec 2026), and what each asks of a phone.
 */
object KnownFiles {
    /** [limits]: the time limits offered for it, the first by itself. [workingMb]: memory beyond the file. [big]: over the public app's 500 MB. */
    class Known(val file: String, val title: String, val limits: List<Int>, val workingMb: Long, val big: Boolean = false)

    private val SMALL = listOf(12, 30)
    private val BIG = listOf(45, 90)
    private val BY_SHA = mapOf(
        "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a" to Known("Qwen3-0.6B-Q4_K_M.gguf", "Qwen 0.6B", SMALL, 600),
        "619917ae92f61eb6515a7070e944a0a7c2b198a2cf6536386f475485188a36ff" to Known("Qwen3.5-0.8B-IQ4_XS.gguf", "Qwen 0.8B", SMALL, 600),
        // Plain Q4_K_M: llama.cpp has its fast path for this phone's kind of ARM core, as for Q4_0, and it is the more exact of the two.
        "aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223" to Known("Qwen3.5-2B-Q4_K_M.gguf", "Qwen 2B", BIG, 800, big = true),
        "cd70221bebaee0503e0f6717e174250cd7825aa88438b3aabec9ad55731d9bb1" to Known("Qwen3.5-2B-Q4_0.gguf", "Qwen 2B Q4_0", BIG, 800, big = true)
    )

    fun of(sha256: String): Known? = BY_SHA[sha256.lowercase()]

    /** The published name of a file with this fingerprint, or null: another file, or a newer upload under the same name. */
    fun nameOf(sha256: String): String? = of(sha256)?.file

    /** [of], or what a file nobody described here is given: careful numbers by its size, and the name it carries. */
    fun orBySize(sha256: String, bytes: Long, name: String): Known = of(sha256)
        ?: (bytes > 700_000_000L).let { big -> Known(name, name.removeSuffix(".gguf").take(24), if (big) BIG else SMALL, if (big) 1000 else 600, big) }
}
