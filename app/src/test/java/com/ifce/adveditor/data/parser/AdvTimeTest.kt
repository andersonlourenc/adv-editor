package com.ifce.adveditor.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AdvTimeTest {
    @Test
    fun formatPreservesHoursMinutesSecondsAndMilliseconds() {
        assertEquals("01:02:03,004", AdvTime.format(3_723_004L))
    }

    @Test
    fun parseRangeWithoutEndUsesStartTime() {
        assertEquals(5_250L..5_250L, AdvTime.parseRange("00:00:05,250"))
    }

    @Test
    fun formatRangeRejectsEndBeforeStart() {
        assertThrows(IllegalArgumentException::class.java) {
            AdvTime.formatRange(6_000L, 5_000L)
        }
    }
}
