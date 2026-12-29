// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JsonTest {
    @Test fun `parses nested values`() {
        val v = Json.parse(""" {"a":[1,2.5,"x",true,null],"b":{"c":"d"}} """) as Map<*, *>
        assertEquals(listOf(1.0, 2.5, "x", true, null), v["a"])
        assertEquals(mapOf("c" to "d"), v["b"])
    }

    @Test fun `string escapes and umlauts`() =
        assertEquals("Ü\"\n€", Json.parse("\"Ü\\\"\\n\\u20ac\""))

    @Test fun `strings with and without escapes next to each other`() {
        val texts = listOf("", "plain", "Ü €", "a\"b", "\\", "end\\", "\\\"", "\n", "after", "")
        assertEquals<Any?>(texts, Json.parse(Json.write(texts)))
        assertEquals(mapOf("a\\b" to "c", "d" to "e\"", "f" to "g"), Json.parse("""{"a\\b":"c","d":"e\"","f":"g"}"""))
        for (bad in listOf("\"abc\\\"", "[\"a\", \"b]", "\"\\x\"")) assertFailsWith<JsonException>(bad) { Json.parse(bad) }
    }

    @Test fun `numbers are read as Kotlin reads them`() {
        val numbers = listOf(
            "0", "-0", "7", "-7", "007", "1735700000000", "999999999999999", "-999999999999999", "1000000000000000", "9007199254740993",
            "123456789012345678901234567890", "1.5", "-0.25", "1e3", "1E-3", "12.", "-1.0e+2",
        )
        for (n in numbers) {
            assertEquals<Any?>(n.toDouble(), Json.parse(n), n)
            for (end in listOf("", " ", "\n", "\t", "\r\n")) assertEquals<Any?>(listOf(n.toDouble(), mapOf("k" to n.toDouble())), Json.parse("[$n$end,{\"k\":$n$end}]"), n)
        }
        for (bad in listOf("-", "--1", "1-2", "1.2.3", "+1", "1e", "12a", "[1 2]")) assertFailsWith<JsonException>(bad) { Json.parse(bad) }
    }

    @Test fun `round trip`() {
        val v = mapOf("k" to listOf("ä\"\\\t", 3, null, mapOf("x" to false)), "e" to emptyList<Any>())
        val back = Json.parse(Json.write(v, 2))
        assertEquals(Json.parse(Json.write(v)), back)
    }

    @Test fun `limits how deep values are nested`() {
        assertEquals(listOf<Any?>(emptyMap<String, Any?>()), Json.parse("[{}]"))
        Json.parse("[".repeat(100) + "]".repeat(100))
        // One after the other is not nested.
        Json.parse("[" + List(1000) { "[[]]" }.joinToString(",") + "]")
        for (deep in listOf("[".repeat(101) + "]".repeat(101), "[".repeat(100_000), "{\"a\":".repeat(100_000)))
            assertFailsWith<JsonException> { Json.parse(deep) }
    }

    @Test fun `rejects broken input`() {
        for (bad in listOf("", "{", "[1,]", "{\"a\" 1}", "\"abc", "tru", "1 2", "{\"a\":1,}"))
            assertFailsWith<JsonException>(bad) { Json.parse(bad) }
    }
}
