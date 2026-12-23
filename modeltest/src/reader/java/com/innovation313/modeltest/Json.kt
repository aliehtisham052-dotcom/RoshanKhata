package com.innovation313.modeltest

/**
 * A small strict JSON reader for the model's one-line answer. Strict on purpose, as the bake-off's json.loads is: Android's own
 * JSONObject takes unquoted words and single quotes, and would call a broken answer a good one. Objects are maps, arrays are
 * lists; anything malformed is null.
 */
object Json {
    private class Bad : RuntimeException()

    fun read(text: String): Any? = try {
        Reader(text).whole()
    } catch (_: Bad) {
        null
    }

    private class Reader(private val s: String) {
        private var i = 0

        fun whole(): Any? = value(0).also { blank(); if (i != s.length) throw Bad() }

        private fun blank() { while (i < s.length && s[i] in " \t\r\n") i++ }

        private fun take(c: Char) { blank(); if (i >= s.length || s[i] != c) throw Bad(); i++ }

        private fun peek(): Char { blank(); return if (i < s.length) s[i] else throw Bad() }

        private fun value(depth: Int): Any {
            if (depth > 8) throw Bad()
            return when (peek()) {
                '{' -> obj(depth)
                '[' -> list(depth)
                '"' -> string()
                else -> number()
            }
        }

        private fun obj(depth: Int): Map<String, Any> {
            val m = LinkedHashMap<String, Any>()
            take('{')
            if (peek() == '}') { i++; return m }
            while (true) {
                if (peek() != '"') throw Bad()
                val k = string()
                take(':')
                m[k] = value(depth + 1)
                if (peek() == ',') { i++; continue }
                take('}')
                return m
            }
        }

        private fun list(depth: Int): List<Any> {
            val l = ArrayList<Any>()
            take('[')
            if (peek() == ']') { i++; return l }
            while (true) {
                l += value(depth + 1)
                if (peek() == ',') { i++; continue }
                take(']')
                return l
            }
        }

        private fun string(): String {
            i++
            val b = StringBuilder()
            while (true) {
                val c = s.getOrNull(i++) ?: throw Bad()
                when {
                    c == '"' -> return b.toString()
                    c < ' ' -> throw Bad()
                    c != '\\' -> b.append(c)
                    else -> when (val e = s.getOrNull(i++) ?: throw Bad()) {
                        '"', '\\', '/' -> b.append(e)
                        'b' -> b.append('\b')
                        'f' -> b.append('\u000C')
                        'n' -> b.append('\n')
                        'r' -> b.append('\r')
                        't' -> b.append('\t')
                        'u' -> {
                            val h = s.substring(i, minOf(i + 4, s.length))
                            if (!Regex("[0-9a-fA-F]{4}").matches(h)) throw Bad()
                            b.append(h.toInt(16).toChar()); i += 4
                        }
                        else -> throw Bad()
                    }
                }
            }
        }

        /** A number, true, false and null have no place in the answer: read so that the field checks can refuse them by name. */
        private fun number(): Any {
            val m = Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][-+]?[0-9]+)?|true|false|null").matchAt(s, i) ?: throw Bad()
            i = m.range.last + 1
            return Other
        }
    }

    object Other
}
