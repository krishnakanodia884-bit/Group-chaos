package com.groupchaos.app.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DISPLAY_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.US)

private val SHORT_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

fun formatTimestamp(epochMillis: Long): String {
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DISPLAY_FORMATTER)
        .uppercase(Locale.US)
}

fun formatShortTime(epochMillis: Long): String {
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(SHORT_TIME_FORMATTER)
        .uppercase(Locale.US)
}
