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
