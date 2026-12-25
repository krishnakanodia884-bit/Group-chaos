package com.groupchaos.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZonedDateTime
import java.util.TimeZone

class DateFormatterTest {

    @Test
    fun formatsDisplayTimestampWithUppercaseMeridiem() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            val millis = ZonedDateTime.parse("2026-12-24T19:12:00+05:30").toInstant().toEpochMilli()

            assertEquals("24 DEC, 7:12 PM", formatTimestamp(millis))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun formatsShortTimeWithZeroPaddedHourAndUppercaseMeridiem() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            val morningMillis = ZonedDateTime.parse("2026-12-24T09:05:00+05:30").toInstant().toEpochMilli()
            val eveningMillis = ZonedDateTime.parse("2026-12-24T19:12:00+05:30").toInstant().toEpochMilli()

            assertEquals("09:05 AM", formatShortTime(morningMillis))
            assertEquals("07:12 PM", formatShortTime(eveningMillis))
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
