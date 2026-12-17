package com.roboforge.json

import org.junit.Assert.assertEquals
import org.junit.Test

class JsonTest {
    @Test fun roundTrip() {
        val value = mapOf("a" to listOf(1.5, -2.0, true, null), "b" to "quote \" slash \\ newline \n tab \t nul \u0001 é")
        assertEquals(value, Json.parse(Json.write(value)))
    }

    @Test(expected = Json.ParseException::class) fun rejectsTrailingText() { Json.parse("{} x") }

    @Test(expected = Json.ParseException::class) fun rejectsDeepNesting() { Json.parse("[".repeat(10_000)) }

    @Test(expected = Json.ParseException::class) fun rejectsTruncated() { Json.parse("{\"a\":\"abc") }

    @Test(expected = IllegalArgumentException::class) fun refusesNaN() { Json.write(listOf(Float.NaN)) }
}
