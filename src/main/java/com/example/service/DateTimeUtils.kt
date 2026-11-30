package com.example.service

import androidx.compose.runtime.Immutable
import com.example.data.local.EventConfigEntity
import com.example.data.model.CountdownStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class CountdownStatus {
    HIDDEN,
    UNCONFIGURED,
    UPCOMING,
    EVENT_DAY_LIVE
}

enum class DateFormatPreference(val displayName: String, val pattern: String) {
    MEDIUM_MMM_DD_YYYY("MMM DD, YYYY", "MMM dd, yyyy"),
    ISO_YYYY_MM_DD("YYYY-MM-DD (ISO)", "yyyy-MM-dd"),
    US_MM_DD_YYYY("MM/DD/YYYY", "MM/dd/yyyy"),
    EU_DD_MM_YYYY("DD/MM/YYYY", "dd/MM/yyyy");

    companion object {
        fun fromStored(raw: String?): DateFormatPreference {
            return entries.firstOrNull { it.name == raw?.trim() } ?: MEDIUM_MMM_DD_YYYY
        }
    }
}

@Immutable
data class CountdownSnapshot(
    val status: CountdownStatus,
    val title: String,
    val subtitle: String,
    val style: CountdownStyle,
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
    val targetScheduleSummary: String,
    val timezoneLabel: String
)

object DateTimeUtils {
    val DEFAULT_TIMEZONE_ID: String
        get() = TimeZone.getDefault().id.takeIf { it.isNotBlank() } ?: "UTC"

    fun resolveTimeZone(tzId: String?): TimeZone {
        val id = tzId?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_TIMEZONE_ID
        val tz = TimeZone.getTimeZone(id)
        return if (tz.id == "GMT" && !id.equals("GMT", ignoreCase = true) && !id.equals("UTC", ignoreCase = true)) {
            TimeZone.getTimeZone(DEFAULT_TIMEZONE_ID)
        } else {
            tz
        }
    }

    fun shortTimezoneAbbreviation(tzId: String?): String {
        val tz = resolveTimeZone(tzId)
        return tz.getDisplayName(tz.inDaylightTime(Date()), TimeZone.SHORT, Locale.US)
            .takeIf { it.isNotBlank() } ?: tz.id
    }

    fun formatTimezoneBadge(tzId: String?): String {
        val tz = resolveTimeZone(tzId)
        val abbr = shortTimezoneAbbreviation(tz.id)
        return if (abbr == tz.id) tz.id else "$abbr (${tz.id})"
    }

    fun formatTime(
        timestampMs: Long,
        tzId: String? = null,
        use24Hour: Boolean = false
    ): String {
        val pattern = if (use24Hour) "HH:mm" else "hh:mm a"
        val fmt = SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = resolveTimeZone(tzId)
        }
        return fmt.format(Date(timestampMs)).uppercase(Locale.US)
    }

    fun formatTime12h(timestampMs: Long, tzId: String? = null): String =
        formatTime(timestampMs, tzId, use24Hour = false)

    fun formatDateTime(
        timestampMs: Long,
        tzId: String? = null,
        use24Hour: Boolean = false,
        dateStyle: DateFormatPreference = DateFormatPreference.MEDIUM_MMM_DD_YYYY
    ): String {
        val timePattern = if (use24Hour) "HH:mm" else "hh:mm a"
        val fmt = SimpleDateFormat("${dateStyle.pattern} · $timePattern", Locale.US).apply {
            timeZone = resolveTimeZone(tzId)
        }
        return fmt.format(Date(timestampMs))
    }

    fun formatDateTime12h(timestampMs: Long, tzId: String? = null): String =
        formatDateTime(timestampMs, tzId, use24Hour = false)

    fun formatShortDateTime(
        timestampMs: Long,
        tzId: String? = null,
        use24Hour: Boolean = false
    ): String {
        val timePattern = if (use24Hour) "HH:mm" else "hh:mm a"
        val fmt = SimpleDateFormat("MMM dd · $timePattern", Locale.US).apply {
            timeZone = resolveTimeZone(tzId)
        }
        return fmt.format(Date(timestampMs))
    }

    fun formatShortDateTime12h(timestampMs: Long, tzId: String? = null): String =
        formatShortDateTime(timestampMs, tzId, use24Hour = false)

    fun formatDatePretty(
        yyyyMmDd: String,
        tzId: String? = null,
        dateStyle: DateFormatPreference = DateFormatPreference.MEDIUM_MMM_DD_YYYY
    ): String {
        val parts = parseDateYyyyMmDd(yyyyMmDd) ?: return yyyyMmDd
        val tz = resolveTimeZone(tzId)
        val cal = Calendar.getInstance(tz).apply {
            set(parts.first, parts.second - 1, parts.third, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val pattern = when (dateStyle) {
            DateFormatPreference.MEDIUM_MMM_DD_YYYY -> "EEE, MMM dd, yyyy"
            else -> dateStyle.pattern
        }
        val fmt = SimpleDateFormat(pattern, Locale.US).apply { timeZone = tz }
        return fmt.format(cal.time)
    }

    /**
     * Parses YYYY-MM-DD cleanly into (year, month 1..12, day 1..31).
     */
    fun parseDateYyyyMmDd(raw: String?): Triple<Int, Int, Int>? {
        val cleaned = raw?.trim().orEmpty()
        val match = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""").matchEntire(cleaned) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        if (year !in 2020..2100 || month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return try {
            cal.time
            Triple(year, month, day)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses either 12-hour ("02:30 PM", "12:00 AM") or 24-hour ("14:30") input into (hour24 0..23, minute 0..59).
     */
    fun parseTimeToHour24Minute(raw: String?): Pair<Int, Int>? {
        val cleaned = raw?.trim()?.uppercase(Locale.US).orEmpty()
        if (cleaned.isBlank()) return null

        val amPmMatch = Regex("""^(\d{1,2}):(\d{2})\s*(AM|PM)$""").matchEntire(cleaned)
        if (amPmMatch != null) {
            val h12 = amPmMatch.groupValues[1].toIntOrNull() ?: return null
            val min = amPmMatch.groupValues[2].toIntOrNull() ?: return null
            val period = amPmMatch.groupValues[3]
            if (h12 !in 1..12 || min !in 0..59) return null
            val h24 = when {
                period == "AM" && h12 == 12 -> 0
                period == "AM" -> h12
                period == "PM" && h12 == 12 -> 12
                else -> h12 + 12
            }
            return h24 to min
        }

        val h24Match = Regex("""^(\d{1,2}):(\d{2})(?::\d{2})?$""").matchEntire(cleaned)
        if (h24Match != null) {
            val h24 = h24Match.groupValues[1].toIntOrNull() ?: return null
            val min = h24Match.groupValues[2].toIntOrNull() ?: return null
            if (h24 !in 0..23 || min !in 0..59) return null
            return h24 to min
        }
        return null
    }

    fun formatHourMinTo12h(hour24: Int, minute: Int): String {
        val period = if (hour24 < 12) "AM" else "PM"
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, minute.coerceIn(0, 59), period)
    }

    fun formatHourMin(hour24: Int, minute: Int, use24Hour: Boolean = false): String {
        return if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hour24.coerceIn(0, 23), minute.coerceIn(0, 59))
        } else {
            formatHourMinTo12h(hour24, minute)
        }
    }

    fun normalizeTo12HourDisplay(raw: String?): String {
        val parsed = parseTimeToHour24Minute(raw) ?: return ""
        return formatHourMinTo12h(parsed.first, parsed.second)
    }

    fun formatTimeForConfig(raw: String?, use24Hour: Boolean): String {
        val parsed = parseTimeToHour24Minute(raw) ?: return ""
        return formatHourMin(parsed.first, parsed.second, use24Hour)
    }

    fun formatScheduleSummary(config: EventConfigEntity?): String {
        if (config == null || config.isDateTba || config.eventDate.isBlank()) {
            return "Schedule: To Be Announced (TBA)"
        }
        val dateStyle = DateFormatPreference.fromStored(config.dateFormatStyle)
        val prettyDate = formatDatePretty(config.eventDate, config.eventTimezone, dateStyle)
        val start = formatTimeForConfig(config.startTime, config.use24HourTime)
        val end = formatTimeForConfig(config.endTime, config.use24HourTime)
        val tzShort = shortTimezoneAbbreviation(config.eventTimezone)
        return buildString {
            append(prettyDate)
            if (start.isNotBlank()) {
                append(" · $start")
                if (end.isNotBlank()) append(" – $end")
                append(" $tzShort")
            }
        }
    }

    fun computeTargetEpochMillis(
        eventDateYyyyMmDd: String,
        eventTimeRaw: String,
        timezoneId: String? = null
    ): Long? {
        val dateParts = parseDateYyyyMmDd(eventDateYyyyMmDd) ?: return null
        val timeParts = parseTimeToHour24Minute(eventTimeRaw) ?: return null
        val tz = resolveTimeZone(timezoneId)
        val cal = Calendar.getInstance(tz).apply {
            isLenient = false
            set(Calendar.YEAR, dateParts.first)
            set(Calendar.MONTH, dateParts.second - 1)
            set(Calendar.DAY_OF_MONTH, dateParts.third)
            set(Calendar.HOUR_OF_DAY, timeParts.first)
            set(Calendar.MINUTE, timeParts.second)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun computeCountdownSnapshot(
        config: EventConfigEntity?,
        nowMs: Long = System.currentTimeMillis()
    ): CountdownSnapshot {
        val style = config?.countdownStyle?.let { raw ->
            CountdownStyle.entries.firstOrNull { it.name == raw }
        } ?: CountdownStyle.EXECUTIVE_GRID
        val title = config?.countdownTitle?.takeIf { it.isNotBlank() }
            ?: config?.eventTitle?.takeIf { it.isNotBlank() }
            ?: "Your Event Name"
        val subtitle = config?.countdownSubtitle?.trim().orEmpty()
        val tzLabel = formatTimezoneBadge(config?.eventTimezone)

        if (config != null && !config.isCountdownVisible) {
            return CountdownSnapshot(
                status = CountdownStatus.HIDDEN,
                title = title,
                subtitle = subtitle,
                style = style,
                days = 0,
                hours = 0,
                minutes = 0,
                seconds = 0,
                targetScheduleSummary = "",
                timezoneLabel = tzLabel
            )
        }

        val activeTimeRaw = config?.countdownTime?.takeIf { it.isNotBlank() }
            ?: config?.startTime?.takeIf { it.isNotBlank() }
            ?: ""

        if (config == null || config.isDateTba || config.eventDate.isBlank() || activeTimeRaw.isBlank()) {
            return CountdownSnapshot(
                status = CountdownStatus.UNCONFIGURED,
                title = title,
                subtitle = subtitle,
                style = style,
                days = 0,
                hours = 0,
                minutes = 0,
                seconds = 0,
                targetScheduleSummary = "Set an event date and start time in Event Setup",
                timezoneLabel = tzLabel
            )
        }

        val targetMs = computeTargetEpochMillis(config.eventDate, activeTimeRaw, config.eventTimezone)
            ?: return CountdownSnapshot(
                status = CountdownStatus.UNCONFIGURED,
                title = title,
                subtitle = subtitle,
                style = style,
                days = 0,
                hours = 0,
                minutes = 0,
                seconds = 0,
                targetScheduleSummary = "Set a valid event date (YYYY-MM-DD) & time",
                timezoneLabel = tzLabel
            )

        val dateStyle = DateFormatPreference.fromStored(config.dateFormatStyle)
        val prettyDate = formatDatePretty(config.eventDate, config.eventTimezone, dateStyle)
        val formattedTime = formatTimeForConfig(activeTimeRaw, config.use24HourTime)
        val summary = "$prettyDate · $formattedTime"

        val diffMs = targetMs - nowMs
        if (diffMs <= 0L) {
            return CountdownSnapshot(
                status = CountdownStatus.EVENT_DAY_LIVE,
                title = title,
                subtitle = subtitle,
                style = style,
                days = 0,
                hours = 0,
                minutes = 0,
                seconds = 0,
                targetScheduleSummary = summary,
                timezoneLabel = tzLabel
            )
        }

        val totalSeconds = diffMs / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L

        return CountdownSnapshot(
            status = CountdownStatus.UPCOMING,
            title = title,
            subtitle = subtitle,
            style = style,
            days = days,
            hours = hours,
            minutes = minutes,
            seconds = seconds,
            targetScheduleSummary = summary,
            timezoneLabel = tzLabel
        )
    }
}

