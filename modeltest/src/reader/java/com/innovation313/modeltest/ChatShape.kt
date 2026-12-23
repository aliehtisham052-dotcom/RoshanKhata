package com.innovation313.modeltest

/**
 * How a model wants a talk written, known by the chat template inside its own file. Only shapes that were read and tested are here; a
 * file with another template is refused with its reason, because a prompt in the wrong shape gives answers that say nothing about
 * the model.
 */
enum class ChatShape(
    private val mark: String, private val open: (String) -> String, private val close: String,
    /** Opens the model's turn with its thinking switched off, as the template itself writes it. */
    private val answer: String
) {
    /** Qwen3 and Qwen3.5: the bake-off's own text (v2b_prompt.to_qwen_prompt). */
    CHATML("<|im_start|>", { "<|im_start|>$it\n" }, "<|im_end|>\n", "<|im_start|>assistant\n<think>\n\n</think>\n\n"),
    /** Gemma 4 (llama.cpp models/templates/google-gemma-4-31B-it.jinja). Not tried with a real file yet. */
    GEMMA4("<|turn>", { "<|turn>" + (if (it == "assistant") "model" else it) + "\n" }, "<turn|>\n", "<|turn>model\n<|channel>thought\n<channel|>");

    /** The bake-off's talk ([messages]: role and text) as a prompt: the shared part, what stands before a sentence, what after it. */
    fun prompt(messages: List<Pair<String, String>>, grammar: String, labels: Map<String, String>, maxOut: Int) = Prompt(
        messages.joinToString("") { (role, text) -> open(role) + text + close }, open("user"), close + answer, grammar, labels, maxOut
    )

    /** One request and nothing before it. */
    fun single(rules: String, text: String): String = open("system") + rules + close + open("user") + text + close + answer

    companion object {
        fun of(template: String): ChatShape? = values().singleOrNull { it.mark in template }
    }
}
