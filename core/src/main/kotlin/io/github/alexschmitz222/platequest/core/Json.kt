// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** Thrown for malformed JSON or JSON of an unexpected shape. */
class JsonException(message: String) : Exception(message)

/**
 * Minimal JSON reader and writer, so that `core/` needs no library.
 * Values are `Map<String, Any?>`, `List<Any?>`, `String`, `Double`, `Boolean` or `null`.
 */
object Json {
    /** Far more than any file of the app needs; without a limit a crafted file ends in a stack overflow. */
    private const val MAX_DEPTH = 100

    /** Whole numbers of up to this many digits are exact as a `Double`. */
    private const val MAX_PLAIN_DIGITS = 15

    fun parse(text: String): Any? {
        val p = Reader(text)
        val value = p.value()
        p.skipWs()
        if (!p.atEnd()) p.fail("unexpected trailing text")
        return value
    }

    fun write(value: Any?, indent: Int = 0): String = StringBuilder().also { write(it, value, indent, 0) }.toString()

    private fun write(out: StringBuilder, v: Any?, indent: Int, level: Int) {
        fun newline(l: Int) { if (indent > 0) out.append('\n').append(" ".repeat(indent * l)) }
        when (v) {
            null -> out.append("null")
            is String -> quote(out, v)
            is Boolean -> out.append(v)
            is Int, is Long -> out.append(v)
            is Double -> out.append(if (v == Math.rint(v) && Math.abs(v) < 1e15) v.toLong().toString() else v.toString())
            is Map<*, *> -> {
                if (v.isEmpty()) { out.append("{}"); return }
                out.append('{')
                v.entries.forEachIndexed { i, e ->
                    if (i > 0) out.append(',')
                    newline(level + 1)
                    quote(out, e.key as String); out.append(if (indent > 0) ": " else ":")
                    write(out, e.value, indent, level + 1)
                }
                newline(level); out.append('}')
            }
            is List<*> -> {
                if (v.isEmpty()) { out.append("[]"); return }
                out.append('[')
                v.forEachIndexed { i, e ->
                    if (i > 0) out.append(',')
                    newline(level + 1)
                    write(out, e, indent, level + 1)
                }
                newline(level); out.append(']')
            }
            else -> throw IllegalArgumentException("cannot write ${v::class.simpleName}")
        }
    }

    private fun quote(out: StringBuilder, s: String) {
        out.append('"')
        for (c in s) when {
            c == '"' -> out.append("\\\"")
            c == '\\' -> out.append("\\\\")
            c == '\n' -> out.append("\\n")
            c == '\r' -> out.append("\\r")
            c == '\t' -> out.append("\\t")
            c < ' ' -> out.append("\\u%04x".format(c.code))
            else -> out.append(c)
        }
        out.append('"')
    }

    private class Reader(val s: String) {
        var i = 0
        var depth = 0
        fun atEnd() = i >= s.length
        fun fail(msg: String): Nothing = throw JsonException("$msg at position $i")
        // Most characters looked at here are plain ones, for which the full test is slow.
        fun skipWs() { while (i < s.length && (s[i] == ' ' || s[i] == '\n' || (s[i] !in '!'..'~' && s[i].isWhitespace()))) i++ }

        fun value(): Any? {
            skipWs()
            if (atEnd()) fail("unexpected end")
            return when (val c = s[i]) {
                '{' -> nested { obj() }
                '[' -> nested { arr() }
                '"' -> str()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) num() else fail("unexpected '$c'")
            }
        }

        inline fun <T> nested(read: () -> T): T {
            if (++depth > MAX_DEPTH) fail("nested too deeply")
            return read().also { depth-- }
        }

        fun literal(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) fail("invalid literal")
            i += word.length; return v
        }

        /** Whole numbers, which is nearly all of the map data, are read digit by digit; everything else in [anyNum]. */
        fun num(): Double {
            val first = if (s[i] == '-') i + 1 else i
            var end = first
            var value = 0L
            while (end < s.length && s[end] in '0'..'9' && end - first < MAX_PLAIN_DIGITS) value = value * 10 + (s[end++] - '0')
            val negative = first > i
            // "-0" is a value of its own as a Double.
            val plain = end > first && !(negative && value == 0L) && (end == s.length || s[end] == ',' || s[end] == ']' || s[end] == '}' || s[end] == '\n')
            if (!plain) return anyNum()
            i = end
            return (if (negative) -value else value).toDouble()
        }

        fun anyNum(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            return s.substring(start, i).toDoubleOrNull() ?: run { i = start; fail("invalid number") }
        }

        /** Where the next backslash is, from [i] on; found once, not again for every string. */
        var escape = -1

        fun str(): String {
            i++
            if (escape < i) escape = s.indexOf('\\', i).let { if (it < 0) s.length else it }
            val end = s.indexOf('"', i)
            // Without an escape in it the string stands in the text as it is.
            if (end in i until escape) return s.substring(i, end).also { i = end + 1 }
            val sb = StringBuilder()
            while (true) {
                if (atEnd()) fail("unterminated string")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (atEnd()) fail("unterminated escape")
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'n' -> sb.append('\n'); 'r' -> sb.append('\r'); 't' -> sb.append('\t')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000c')
                            'u' -> {
                                val hex = s.substring(i, minOf(i + 4, s.length))
                                if (hex.length < 4) fail("invalid unicode escape")
                                sb.append((hex.toIntOrNull(16) ?: fail("invalid unicode escape")).toChar())
                                i += 4
                            }
                            else -> fail("invalid escape")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        fun arr(): List<Any?> {
            i++
            val out = mutableListOf<Any?>()
            skipWs()
            if (!atEnd() && s[i] == ']') { i++; return out }
            while (true) {
                out += value(); skipWs()
                if (atEnd()) fail("unterminated array")
                when (s[i++]) { ',' -> {}; ']' -> return out; else -> { i--; fail("expected ',' or ']'") } }
            }
        }

        fun obj(): Map<String, Any?> {
            i++
            val out = linkedMapOf<String, Any?>()
            skipWs()
            if (!atEnd() && s[i] == '}') { i++; return out }
            while (true) {
                skipWs()
                if (atEnd() || s[i] != '"') fail("expected a key")
                val key = str(); skipWs()
                if (atEnd() || s[i] != ':') fail("expected ':'")
                i++
                out[key] = value(); skipWs()
                if (atEnd()) fail("unterminated object")
                when (s[i++]) { ',' -> {}; '}' -> return out; else -> { i--; fail("expected ',' or '}'") } }
            }
        }
    }
}
