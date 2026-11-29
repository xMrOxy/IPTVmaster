package com.iptvmaster.app.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

object TimestampUtils {

    private val XMLTV_COMPACT_REGEX =
        Regex("""^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})(?:\s*(Z|[+-]\d{2}:?\d{2}))?$""")

    private val ISO_LIKE_REGEX =
        Regex("""^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})(?:\.\d+)?(?:\s*(Z|[+-]\d{2}:?\d{2}))?$""")

    private val LOCAL_HM_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("HH:mm", Locale.getDefault())
    }

    fun parseXmltvTimestamp(raw: String?): Long? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty()) return null

        val match = XMLTV_COMPACT_REGEX.matchEntire(trimmed)
            ?: ISO_LIKE_REGEX.matchEntire(trimmed)
            ?: return null

        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        val hour = match.groupValues[4].toIntOrNull() ?: return null
        val minute = match.groupValues[5].toIntOrNull() ?: return null
        val second = match.groupValues[6].toIntOrNull() ?: return null
        val tzRaw = match.groupValues[7]

        val offsetMinutes = parseTimezoneOffsetMinutes(tzRaw) ?: return null

        return try {
            val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
                isLenient = false
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, second)
                set(Calendar.MILLISECOND, 0)
            }
            calendar.timeInMillis - offsetMinutes * 60_000L
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun parseEpgTimestampToMillis(raw: String?): Long? = parseXmltvTimestamp(raw)

    fun parseEpochSecondsToMillis(raw: String?): Long? =
        raw?.trim()?.toLongOrNull()?.takeIf { it > 0L }?.let { it * 1000L }

    fun parseEpochSecondsToMillis(epochSeconds: Long?): Long? =
        epochSeconds?.takeIf { it > 0L }?.let { it * 1000L }

    fun formatLocalTimeHm(epochMs: Long): String {
        val formatter = LOCAL_HM_FORMATTER.get()
            ?: SimpleDateFormat("HH:mm", Locale.getDefault())
        return formatter.format(Date(epochMs))
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "${hours}h ${minutes}m"
        } else {
            "${minutes}:${seconds.toString().padStart(2, '0')}"
        }
    }

    private fun parseTimezoneOffsetMinutes(tzRaw: String): Int? {
        if (tzRaw.isEmpty() || tzRaw == "Z") return 0
        val sign = when (tzRaw[0]) {
            '+' -> 1
            '-' -> -1
            else -> return null
        }
        val digits = tzRaw.substring(1).replace(":", "")
        if (digits.length != 4) return null
        val hours = digits.substring(0, 2).toIntOrNull() ?: return null
        val minutes = digits.substring(2, 4).toIntOrNull() ?: return null
        if (hours !in 0..23 || minutes !in 0..59) return null
        return sign * (hours * 60 + minutes)
    }
}
