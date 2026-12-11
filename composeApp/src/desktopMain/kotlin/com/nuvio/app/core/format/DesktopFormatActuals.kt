package com.nuvio.app.core.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields
import java.util.Locale

internal actual fun formatDateSkeleton(isoDate: String, localeTag: String, skeleton: String): String {
    val date = runCatching { LocalDate.parse(isoDate.trim()) }.getOrNull() ?: return isoDate
    val locale = runCatching { Locale.forLanguageTag(localeTag) }.getOrDefault(Locale.getDefault())
    val pattern = when (skeleton) {
        "dMMMy" -> "d MMM y"
        "dMMM" -> "d MMM"
        "dMMMMy" -> "d MMMM y"
        "dMMMM" -> "d MMMM"
        else -> "d MMM y"
    }
    return runCatching {
        date.format(DateTimeFormatter.ofPattern(pattern, locale))
    }.getOrDefault(isoDate)
}

internal actual fun firstDayOfWeek(): Int {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek.value
    return if (first == 7) 1 else first + 1
}

actual fun formatLocalDateTime(epochMs: Long): String = runCatching {
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
}.getOrDefault("")

actual fun formatLocalTime(epochMs: Long): String = runCatching {
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
}.getOrDefault("")

internal actual fun formatCalendarDate(
    isoDate: String,
    localeTag: String,
    includeYear: Boolean,
    abbreviatedMonth: Boolean,
): String = formatDateSkeleton(
    isoDate = isoDate,
    localeTag = localeTag,
    skeleton = calendarDateSkeleton(includeYear, abbreviatedMonth),
)
