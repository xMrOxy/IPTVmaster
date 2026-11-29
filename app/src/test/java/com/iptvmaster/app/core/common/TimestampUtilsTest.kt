package com.iptvmaster.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimestampUtilsTest {

    private val expectedNov27Millis = 1_795_784_700_000L

    @Test
    fun parseXmltvTimestamp_normalizesTimezonesToUtcMillis() {
        assertEquals(expectedNov27Millis, TimestampUtils.parseXmltvTimestamp("20261127130500 +0000"))
        assertEquals(expectedNov27Millis, TimestampUtils.parseXmltvTimestamp("20261127140500 +01:00"))
        assertEquals(expectedNov27Millis, TimestampUtils.parseXmltvTimestamp("20261127080500 -05:00"))
        assertEquals(expectedNov27Millis, TimestampUtils.parseXmltvTimestamp("20261127130500Z"))
        assertEquals(expectedNov27Millis, TimestampUtils.parseXmltvTimestamp("20261127130500"))
        assertEquals(expectedNov27Millis, TimestampUtils.parseEpgTimestampToMillis("2026-11-27 13:05:00"))
    }

    @Test
    fun parseXmltvTimestamp_returnsNullForInvalidInputs() {
        assertNull(TimestampUtils.parseXmltvTimestamp(null))
        assertNull(TimestampUtils.parseXmltvTimestamp(""))
        assertNull(TimestampUtils.parseXmltvTimestamp("   "))
        assertNull(TimestampUtils.parseXmltvTimestamp("invalid"))
        assertNull(TimestampUtils.parseXmltvTimestamp("20261399000000"))
        assertNull(TimestampUtils.parseXmltvTimestamp("20260230120000 +0000"))
        assertNull(TimestampUtils.parseXmltvTimestamp("20261127130500 +25:00"))
    }

    @Test
    fun parseEpochSecondsToMillis_parsesPositiveStringsAndLongs() {
        assertEquals(expectedNov27Millis, TimestampUtils.parseEpochSecondsToMillis("1795784700"))
        assertEquals(expectedNov27Millis, TimestampUtils.parseEpochSecondsToMillis(1_795_784_700L))
        assertNull(TimestampUtils.parseEpochSecondsToMillis(""))
        assertNull(TimestampUtils.parseEpochSecondsToMillis("0"))
        assertNull(TimestampUtils.parseEpochSecondsToMillis("-5"))
        assertNull(TimestampUtils.parseEpochSecondsToMillis(null as String?))
        assertNull(TimestampUtils.parseEpochSecondsToMillis(0L))
        assertNull(TimestampUtils.parseEpochSecondsToMillis(null as Long?))
    }

    @Test
    fun formatDuration_formatsHoursMinutesAndSeconds() {
        assertEquals("0:00", TimestampUtils.formatDuration(0L))
        assertEquals("0:45", TimestampUtils.formatDuration(45_000L))
        assertEquals("5:03", TimestampUtils.formatDuration(303_000L))
        assertEquals("1h 30m", TimestampUtils.formatDuration(5_400_000L))
    }
}
