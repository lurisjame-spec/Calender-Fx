package com.example.core.time

import com.example.domain.model.AppTimezone
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class SessionName(val labelEn: String, val labelMy: String, val zoneId: String) {
    ASIA("Tokyo / Asia", "တိုကျို / အာရှ", "Asia/Tokyo"),
    LONDON("London", "လန်ဒန်", "Europe/London"),
    NEW_YORK("New York", "နယူးယောက်", "America/New_York")
}

data class TradingSessionWindow(
    val session: SessionName,
    val isActive: Boolean,
    val openLocalText: String,
    val closeLocalText: String,
    val progressFraction: Float
)

data class SessionSnapshot(
    val isWeekendClosed: Boolean,
    val isLondonNyOverlap: Boolean,
    val overlapLocalWindow: String,
    val overlapCountdownText: String,
    val activeLiquidityLabel: String,
    val activeLiquidityLabelMy: String,
    val sessions: List<TradingSessionWindow>,
    val utcMinuteOfDay: Int
)

object TradingSessionUtils {
    private val TOKYO_ZONE = ZoneId.of("Asia/Tokyo")
    private val LONDON_ZONE = ZoneId.of("Europe/London")
    private val NY_ZONE = ZoneId.of("America/New_York")
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    /**
     * Computes DST-accurate global XAUUSD liquidity sessions & London–NY Overlap window
     * converted cleanly into the user's chosen display timezone (UTC, MMT, MYT, Local).
     */
    fun computeSnapshot(
        targetTimezone: AppTimezone,
        nowEpochMs: Long = System.currentTimeMillis()
    ): SessionSnapshot {
        val nowInstant = Instant.ofEpochMilli(nowEpochMs)
        val displayZone = TimezoneUtils.resolveZoneId(targetTimezone)
        val utcNow = nowInstant.atZone(ZoneId.of("UTC"))
        val marketStatus = TimezoneUtils.getGoldMarketStatus(nowEpochMs)
        val isWeekend = marketStatus.name == "WEEKEND_CLOSED"

        // Standard institutional core session hours in each city's LOCAL zone (DST-aware!)
        val asiaWin = evaluateSession(SessionName.ASIA, TOKYO_ZONE, 9, 0, 18, 0, nowInstant, displayZone, isWeekend)
        val londonWin = evaluateSession(SessionName.LONDON, LONDON_ZONE, 8, 0, 16, 30, nowInstant, displayZone, isWeekend)
        val nyWin = evaluateSession(SessionName.NEW_YORK, NY_ZONE, 8, 0, 17, 0, nowInstant, displayZone, isWeekend)

        val overlapActive = !isWeekend && londonWin.isActive && nyWin.isActive

        // Exact today's London-NY overlap bounds in UTC -> user timezone
        val nyToday = nowInstant.atZone(NY_ZONE).toLocalDate()
        val lonToday = nowInstant.atZone(LONDON_ZONE).toLocalDate()
        val nyOpen = ZonedDateTime.of(nyToday, LocalTime.of(8, 0), NY_ZONE).toInstant()
        val lonClose = ZonedDateTime.of(lonToday, LocalTime.of(16, 30), LONDON_ZONE).toInstant()
        val overlapStart = maxOf(nyOpen, ZonedDateTime.of(lonToday, LocalTime.of(8, 0), LONDON_ZONE).toInstant())
        val overlapEnd = minOf(lonClose, ZonedDateTime.of(nyToday, LocalTime.of(17, 0), NY_ZONE).toInstant())

        val overlapWindowText = if (overlapEnd.isAfter(overlapStart)) {
            "${TIME_FMT.format(overlapStart.atZone(displayZone))}–${TIME_FMT.format(overlapEnd.atZone(displayZone))}"
        } else "—"

        val countdownText = when {
            isWeekend -> "Weekend Closed"
            overlapActive -> "LIVE · ends in ${TimezoneUtils.formatCountdown(overlapEnd.toEpochMilli(), nowEpochMs)}"
            nowInstant.isBefore(overlapStart) -> "In ${TimezoneUtils.formatCountdown(overlapStart.toEpochMilli(), nowEpochMs)}"
            else -> {
                val nextBizDate = nextBusinessDay(nyToday.plusDays(1))
                val nextOverlapStart = ZonedDateTime.of(nextBizDate, LocalTime.of(8, 0), NY_ZONE).toInstant()
                "Next: ${TimezoneUtils.formatCountdown(nextOverlapStart.toEpochMilli(), nowEpochMs)}"
            }
        }

        val (liqEn, liqMy) = when {
            isWeekend -> "Market Closed" to "ဈေးကွက်ပိတ်ထား"
            overlapActive -> "Peak Liquidity (LDN–NY Overlap)" to "အလှုပ်ရှားဆုံး (LDN–NY Overlap)"
            londonWin.isActive || nyWin.isActive -> "High Institutional Flow" to "အဖွဲ့အစည်းကြီး အရောင်းအဝယ်မြင့်"
            asiaWin.isActive -> "Moderate Asian Session" to "အာရှ Session (အလယ်အလတ်)"
            else -> "Low Liquidity Transition" to "လှုပ်ရှားမှုနည်းချိန်"
        }

        val utcMinute = utcNow.hour * 60 + utcNow.minute

        return SessionSnapshot(
            isWeekendClosed = isWeekend,
            isLondonNyOverlap = overlapActive,
            overlapLocalWindow = "$overlapWindowText ${TimezoneUtils.zoneShortLabel(targetTimezone)}",
            overlapCountdownText = countdownText,
            activeLiquidityLabel = liqEn,
            activeLiquidityLabelMy = liqMy,
            sessions = listOf(asiaWin, londonWin, nyWin),
            utcMinuteOfDay = utcMinute
        )
    }

    private fun evaluateSession(
        session: SessionName,
        cityZone: ZoneId,
        openHour: Int,
        openMin: Int,
        closeHour: Int,
        closeMin: Int,
        nowInstant: Instant,
        displayZone: ZoneId,
        isWeekend: Boolean
    ): TradingSessionWindow {
        val cityDate = nowInstant.atZone(cityZone).toLocalDate()
        val start = ZonedDateTime.of(cityDate, LocalTime.of(openHour, openMin), cityZone).toInstant()
        val end = ZonedDateTime.of(cityDate, LocalTime.of(closeHour, closeMin), cityZone).toInstant()
        val active = !isWeekend && !nowInstant.isBefore(start) && nowInstant.isBefore(end)
        val totalSec = Duration.between(start, end).seconds.coerceAtLeast(1L)
        val progress = if (active) {
            (Duration.between(start, nowInstant).seconds.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
        } else 0f

        return TradingSessionWindow(
            session = session,
            isActive = active,
            openLocalText = TIME_FMT.format(start.atZone(displayZone)),
            closeLocalText = TIME_FMT.format(end.atZone(displayZone)),
            progressFraction = progress
        )
    }

    private fun nextBusinessDay(start: LocalDate): LocalDate {
        var d = start
        while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) {
            d = d.plusDays(1)
        }
        return d
    }
}
