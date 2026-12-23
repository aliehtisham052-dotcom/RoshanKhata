package com.innovation313.modeltest

/** The bake-off's prompt and grammar as tools/prepare.py wrote them, and the longest answer it allows. */
class Prompt(val shared: String, val before: String, val after: String, val grammar: String, val labels: Map<String, String>, val maxOut: Int) {
    fun rest(sentence: String) = before + Rules.clean(sentence) + after

    /** The same with what the last question was ([meaning], and the one [name] it was about): never anything of the book. */
    fun rest(sentence: String, meaning: String?, name: String?): String {
        if (meaning == null || meaning !in labels) return rest(sentence)
        val who = name?.let(Rules::clean)?.takeIf { it.isNotEmpty() }?.let { ", party=$it" }.orEmpty()
        return before + "(question before this one: meaning=$meaning$who)\n" + Rules.clean(sentence) + after
    }
}
