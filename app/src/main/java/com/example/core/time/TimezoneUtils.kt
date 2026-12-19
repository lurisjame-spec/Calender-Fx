package com.example.core.time

import com.example.domain.model.AppTimezone
import com.example.domain.model.GoldMarketStatus
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimezoneUtils {
    val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val DATE_FMT = DateTimeFormatter.ofPattern("EEE, MMM dd", Locale.US)
    private val DATE_SHORT_FMT = DateTimeFormatter.ofPattern("MMM dd", Locale.US)
    private val FULL_DATE_TIME_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm", Locale.US)
    private val MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

    fun resolveZoneId(timezone: AppTimezone): ZoneId {
        return when (timezone) {
            AppTimezone.UTC -> ZoneId.of("UTC")
            AppTimezone.MYANMAR -> ZoneId.of("Asia/Yangon")
            AppTimezone.MALAYSIA -> ZoneId.of("Asia/Kuala_Lumpur")
            AppTimezone.DEVICE_LOCAL -> ZoneId.systemDefault()
        }
    }

    fun zoneShortLabel(timezone: AppTimezone): String {
        return when (timezone) {
            AppTimezone.UTC -> "UTC"
            AppTimezone.MYANMAR -> "MMT"
            AppTimezone.MALAYSIA -> "MYT"
            AppTimezone.DEVICE_LOCAL -> ZoneId.systemDefault().id.substringAfterLast('/').take(4).uppercase(Locale.US)
        }
    }

    /**
     * Converts a US Eastern release date & time to UTC epoch millis, respecting US Daylight Saving Time.
     */
    fun nyDateTimeToEpochMs(date: LocalDate, hour: Int, minute: Int): Long {
        return ZonedDateTime.of(date, LocalTime.of(hour, minute), NEW_YORK).toInstant().toEpochMilli()
    }

    fun formatTime(epochMs: Long, timezone: AppTimezone): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(resolveZoneId(timezone))
        return TIME_FMT.format(zdt)
    }

    fun formatDate(epochMs: Long, timezone: AppTimezone): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(resolveZoneId(timezone))
        return DATE_FMT.format(zdt)
    }

    fun formatShortDate(epochMs: Long, timezone: AppTimezone): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(resolveZoneId(timezone))
        return DATE_SHORT_FMT.format(zdt)
    }

    fun formatDateTime(epochMs: Long, timezone: AppTimezone): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(resolveZoneId(timezone))
        return "${FULL_DATE_TIME_FMT.format(zdt)} ${zoneShortLabel(timezone)}"
    }

    fun formatMonthYear(date: LocalDate): String = MONTH_YEAR_FMT.format(date)

    fun toLocalDate(epochMs: Long, timezone: AppTimezone): LocalDate {
        return Instant.ofEpochMilli(epochMs).atZone(resolveZoneId(timezone)).toLocalDate()
    }

    fun formatCountdown(targetEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
        val diffMs = targetEpochMs - nowEpochMs
        if (diffMs <= 0L) return "RELEASED"
        val duration = Duration.ofMillis(diffMs)
        val days = duration.toDays()
        val hours = duration.toHours() % 24
        val minutes = duration.toMinutes() % 60
        val seconds = duration.seconds % 60
        return when {
            days > 0 -> String.format(Locale.US, "%dd %02dh %02dm", days, hours, minutes)
            hours > 0 -> String.format(Locale.US, "%02dh %02dm %02ds", hours, minutes, seconds)
            else -> String.format(Locale.US, "%02dm %02ds", minutes, seconds)
        }
    }

    fun formatRelativeAge(epochMs: Long?, nowEpochMs: Long = System.currentTimeMillis()): String {
        if (epochMs == null || epochMs <= 0L) return "Never synced"
        val diffMin = ((nowEpochMs - epochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1 -> "Just now"
            diffMin < 60 -> "${diffMin}m ago"
            diffMin < 1440 -> "${diffMin / 60}h ago"
            else -> "${diffMin / 1440}d ago"
        }
    }

    /**
     * Spot Gold (XAUUSD) trades Sunday 18:00 ET to Friday 17:00 ET with daily break 17:00-18:00 ET.
     */
    fun getGoldMarketStatus(nowEpochMs: Long = System.currentTimeMillis()): GoldMarketStatus {
        val nyNow = Instant.ofEpochMilli(nowEpochMs).atZone(NEW_YORK)
        val dow = nyNow.dayOfWeek
        val hour = nyNow.hour
        return when {
            dow == DayOfWeek.SATURDAY -> GoldMarketStatus.WEEKEND_CLOSED
            dow == DayOfWeek.FRIDAY && hour >= 17 -> GoldMarketStatus.WEEKEND_CLOSED
            dow == DayOfWeek.SUNDAY && hour < 18 -> GoldMarketStatus.WEEKEND_CLOSED
            hour == 17 -> GoldMarketStatus.DAILY_BREAK
            else -> GoldMarketStatus.OPEN
        }
    }
}
