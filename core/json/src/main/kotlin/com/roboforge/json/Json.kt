package com.roboforge.json

/**
 * Small JSON reader and writer. Values are Map<String, Any?>, List<Any?>, String, Double, Boolean or null.
 * Kept dependency-free so the project format can be unit tested on any JVM.
 */
object Json {
    private const val MAX_DEPTH = 64

    class ParseException(message: String) : IllegalArgumentException(message)

    fun write(value: Any?): String = StringBuilder().also { write(it, value, 0) }.toString()

    private fun write(out: StringBuilder, value: Any?, depth: Int) {
        require(depth <= MAX_DEPTH) { "JSON nesting too deep" }
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(value)
            is Int, is Long -> out.append(value)
            is Number -> {
                val d = value.toDouble()
                require(d.isFinite()) { "JSON cannot store $d" }
                if (value is Float) out.append(value) else out.append(d)
            }
            is String -> writeString(out, value)
            is Map<*, *> -> {
                out.append('{')
                value.entries.forEachIndexed { i, e ->
                    if (i > 0) out.append(',')
                    writeString(out, e.key.toString())
                    out.append(':')
                    write(out, e.value, depth + 1)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                value.forEachIndexed { i, v ->
                    if (i > 0) out.append(',')
                    write(out, v, depth + 1)
                }
                out.append(']')
            }
            else -> throw IllegalArgumentException("Unsupported JSON value: ${value::class.simpleName}")
        }
    }

    private fun writeString(out: StringBuilder, s: String) {
        out.append('"')
        for (c in s) when (c) {
            '"' -> out.append("\\\"")
            '\\' -> out.append("\\\\")
            '\n' -> out.append("\\n")
            '\r' -> out.append("\\r")
            '\t' -> out.append("\\t")
            else -> if (c < ' ') out.append("\\u").append(c.code.toString(16).padStart(4, '0')) else out.append(c)
        }
        out.append('"')
    }

    fun parse(text: String): Any? {
        val p = Parser(text)
        val v = p.value(0)
        p.skipSpace()
        if (p.pos != text.length) p.fail("Unexpected trailing content")
        return v
    }

    private class Parser(val s: String) {
        var pos = 0

        fun fail(message: String): Nothing = throw ParseException("$message at position $pos")

        fun skipSpace() {
            while (pos < s.length && s[pos] in " \t\r\n") pos++
        }

        fun value(depth: Int): Any? {
            if (depth > MAX_DEPTH) fail("Nesting too deep")
            skipSpace()
            if (pos >= s.length) fail("Unexpected end")
            return when (s[pos]) {
                '{' -> obj(depth)
                '[' -> array(depth)
                '"' -> string()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> number()
            }
        }

        private fun literal(word: String, result: Any?): Any? {
            if (!s.startsWith(word, pos)) fail("Invalid literal")
            pos += word.length
            return result
        }

        private fun obj(depth: Int): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            pos++
            skipSpace()
            if (take('}')) return map
            while (true) {
                skipSpace()
                if (pos >= s.length || s[pos] != '"') fail("Expected a key")
                val key = string()
                skipSpace()
                if (!take(':')) fail("Expected ':'")
                map[key] = value(depth + 1)
                skipSpace()
                if (take('}')) return map
                if (!take(',')) fail("Expected ',' or '}'")
            }
        }

        private fun array(depth: Int): List<Any?> {
            val list = ArrayList<Any?>()
            pos++
            skipSpace()
            if (take(']')) return list
            while (true) {
                list.add(value(depth + 1))
                skipSpace()
                if (take(']')) return list
                if (!take(',')) fail("Expected ',' or ']'")
            }
        }

        private fun take(c: Char): Boolean {
            if (pos < s.length && s[pos] == c) {
                pos++
                return true
            }
            return false
        }

        private fun string(): String {
            pos++
            val b = StringBuilder()
            while (true) {
                if (pos >= s.length) fail("Unterminated string")
                val c = s[pos++]
                if (c == '"') return b.toString()
                if (c != '\\') {
                    b.append(c)
                    continue
                }
                if (pos >= s.length) fail("Unterminated escape")
                when (val e = s[pos++]) {
                    '"', '\\', '/' -> b.append(e)
                    'n' -> b.append('\n')
                    'r' -> b.append('\r')
                    't' -> b.append('\t')
                    'b' -> b.append('\b')
                    'f' -> b.append('\u000C')
                    'u' -> {
                        if (pos + 4 > s.length) fail("Bad unicode escape")
                        val code = s.substring(pos, pos + 4).toIntOrNull(16) ?: fail("Bad unicode escape")
                        b.append(code.toChar())
                        pos += 4
                    }
                    else -> fail("Bad escape")
                }
            }
        }

        private fun number(): Double {
            val start = pos
            while (pos < s.length && s[pos] in "+-0123456789.eE") pos++
            val n = s.substring(start, pos).toDoubleOrNull() ?: fail("Invalid number")
            if (!n.isFinite()) fail("Number out of range")
            return n
        }
    }
}
