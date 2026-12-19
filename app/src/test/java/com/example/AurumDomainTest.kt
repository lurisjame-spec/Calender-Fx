package com.example

import com.example.core.time.SessionName
import com.example.core.time.TimezoneUtils
import com.example.core.time.TradingSessionUtils
import com.example.data.remote.ReleaseCalendarProvider
import com.example.domain.intelligence.GoldIntelligenceEngine
import com.example.domain.intelligence.MacroSurpriseDetector
import com.example.domain.intelligence.SurpriseDirection
import com.example.domain.model.AppTimezone
import com.example.domain.model.DataFreshness
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.GoldMarketStatus
import com.example.domain.model.GoldPressure
import com.example.domain.model.ImpactLevel
import com.example.domain.model.MarketQuote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AurumDomainTest {

    @Test
    fun timezoneConversionRespectsUsDst() {
        // Winter (EST = UTC-5): 08:30 ET == 13:30 UTC == 20:00 MMT (+6:30) == 21:30 MYT (+8)
        val winterEpoch = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 1, 15), 8, 30)
        assertEquals("13:30", TimezoneUtils.formatTime(winterEpoch, AppTimezone.UTC))
        assertEquals("20:00", TimezoneUtils.formatTime(winterEpoch, AppTimezone.MYANMAR))
        assertEquals("21:30", TimezoneUtils.formatTime(winterEpoch, AppTimezone.MALAYSIA))

        // Summer (EDT = UTC-4): 08:30 ET == 12:30 UTC == 19:00 MMT (+6:30) == 20:30 MYT (+8)
        val summerEpoch = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 7, 15), 8, 30)
        assertEquals("12:30", TimezoneUtils.formatTime(summerEpoch, AppTimezone.UTC))
        assertEquals("19:00", TimezoneUtils.formatTime(summerEpoch, AppTimezone.MYANMAR))
        assertEquals("20:30", TimezoneUtils.formatTime(summerEpoch, AppTimezone.MALAYSIA))
    }

    @Test
    fun goldMarketStatusDetectsWeekendAndDailyBreak() {
        val saturdayEpoch = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 12, 19), 12, 0)
        assertEquals(GoldMarketStatus.WEEKEND_CLOSED, TimezoneUtils.getGoldMarketStatus(saturdayEpoch))

        val breakEpoch = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 12, 16), 17, 15)
        assertEquals(GoldMarketStatus.DAILY_BREAK, TimezoneUtils.getGoldMarketStatus(breakEpoch))

        val openEpoch = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 12, 16), 10, 0)
        assertEquals(GoldMarketStatus.OPEN, TimezoneUtils.getGoldMarketStatus(openEpoch))
    }

    @Test
    fun releaseCalendarCoversAllRequiredCategoriesWithoutDuplicates() {
        val events = ReleaseCalendarProvider.generateWindow(LocalDate.of(2026, 12, 19))
        assertEquals(events.size, events.map { it.id }.toSet().size)
        val cats = events.map { it.categoryName }.toSet()
        assertTrue(cats.contains(EventCategory.INFLATION.name))
        assertTrue(cats.contains(EventCategory.EMPLOYMENT.name))
        assertTrue(cats.contains(EventCategory.FEDERAL_RESERVE.name))
        assertTrue(cats.contains(EventCategory.ECONOMIC_GROWTH.name))
        assertTrue(cats.contains(EventCategory.TREASURY_BOND.name))
    }

    @Test
    fun intelligenceEngineAwaitsReactionWhenDataMissing() {
        val event = sampleEvent(actual = null, forecast = null)
        val analysis = GoldIntelligenceEngine.analyze(event, emptyList())
        assertEquals(GoldPressure.AWAITING_REACTION, analysis.pressure)
        assertTrue(analysis.missingDataNotices.isNotEmpty())
    }

    @Test
    fun intelligenceEngineFlagsBullishWhenCoolerInflationAndLowerRealYieldsAlign() {
        val event = sampleEvent(actual = "2.6", forecast = "2.8")
        val quotes = listOf(
            MarketQuote("US10Y_REAL", "US 10Y Real", 1.85, "%", -0.06, -3.1, "Treasury", "2026-12-18", 1L, DataFreshness.LIVE),
            MarketQuote("US10Y", "US 10Y", 4.15, "%", -0.05, -1.2, "Treasury", "2026-12-18", 1L, DataFreshness.LIVE)
        )
        val analysis = GoldIntelligenceEngine.analyze(event, quotes)
        assertEquals(GoldPressure.POTENTIAL_BULLISH, analysis.pressure)
    }

    @Test
    fun intelligenceEngineFlagsMixedWhenInflationAndRealYieldConflict() {
        val event = sampleEvent(actual = "2.6", forecast = "2.8")
        val quotes = listOf(
            MarketQuote("US10Y_REAL", "US 10Y Real", 2.02, "%", +0.08, +4.1, "Treasury", "2026-12-18", 1L, DataFreshness.LIVE)
        )
        val analysis = GoldIntelligenceEngine.analyze(event, quotes)
        assertEquals(GoldPressure.MIXED_UNCERTAIN, analysis.pressure)
    }

    @Test
    fun tradingSessionsDetectOverlapAndTimezoneConversion() {
        // Wednesday Jan 14, 2026 at 09:00 ET = 14:00 UTC (both London 14:00 GMT and NY 09:00 EST active)
        val winterOverlap = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 1, 14), 9, 0)
        val winterSnap = TradingSessionUtils.computeSnapshot(AppTimezone.MYANMAR, winterOverlap)
        assertFalse(winterSnap.isWeekendClosed)
        assertTrue(winterSnap.isLondonNyOverlap)
        assertTrue(winterSnap.sessions.first { it.session == SessionName.LONDON }.isActive)
        assertTrue(winterSnap.sessions.first { it.session == SessionName.NEW_YORK }.isActive)
        assertTrue(winterSnap.overlapLocalWindow.startsWith("19:30–23:00"))

        // Wednesday Jul 15, 2026 at 09:00 ET = 13:00 UTC (both London 14:00 BST and NY 09:00 EDT active)
        val summerOverlap = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 7, 15), 9, 0)
        val summerSnap = TradingSessionUtils.computeSnapshot(AppTimezone.MALAYSIA, summerOverlap)
        assertTrue(summerSnap.isLondonNyOverlap)
        assertTrue(summerSnap.overlapLocalWindow.startsWith("20:00–23:30"))

        // Saturday Dec 19, 2026 -> closed
        val weekendEpoch = TimezoneUtils.nyDateTimeToEpochMs(LocalDate.of(2026, 12, 19), 10, 0)
        val weekendSnap = TradingSessionUtils.computeSnapshot(AppTimezone.UTC, weekendEpoch)
        assertTrue(weekendSnap.isWeekendClosed)
        assertFalse(weekendSnap.isLondonNyOverlap)
    }

    @Test
    fun macroSurpriseDetectorClassifiesInflationAndPayrolls() {
        assertNull(MacroSurpriseDetector.evaluate(sampleEvent(actual = null, forecast = "2.8")))

        val hotCpi = MacroSurpriseDetector.evaluate(sampleEvent(actual = "3.1", forecast = "2.8"), 0.2)
        assertNotNull(hotCpi)
        assertEquals(SurpriseDirection.HOT_UPSIDE, hotCpi!!.direction)
        assertTrue(hotCpi.isSignificantAlert)

        val coolCpi = MacroSurpriseDetector.evaluate(sampleEvent(actual = "2.5", forecast = "2.8"), 0.2)
        assertNotNull(coolCpi)
        assertEquals(SurpriseDirection.COOL_DOWNSIDE, coolCpi!!.direction)
        assertTrue(coolCpi.isSignificantAlert)

        val nfpBeat = sampleEvent(actual = "240", forecast = "180").copy(
            seriesCode = "CES0000000001",
            category = EventCategory.EMPLOYMENT,
            unit = "K"
        )
        val nfpRes = MacroSurpriseDetector.evaluate(nfpBeat, 0.2)
        assertNotNull(nfpRes)
        assertEquals(SurpriseDirection.BEAT, nfpRes!!.direction)
        assertTrue(nfpRes.isSignificantAlert)
        assertTrue(nfpRes.badgeText.contains("K"))
    }

    @Test
    fun realVsBreakevenPrefersFredAndFallsBackToDerived() {
        val treasuryOnly = listOf(
            MarketQuote("US10Y", "10Y", 4.30, "%", null, null, "Treasury", "2026-12-18", 1L, DataFreshness.LIVE),
            MarketQuote("US10Y_REAL", "10Y TIPS", 2.00, "%", null, null, "Treasury", "2026-12-18", 1L, DataFreshness.LIVE)
        )
        val derived = MacroSurpriseDetector.computeRealVsBreakeven(treasuryOnly)
        assertEquals(2.30, derived.effectiveBreakeven!!, 0.001)
        assertTrue(derived.sourceSummary.contains("Derived"))

        val withFred = treasuryOnly + listOf(
            MarketQuote("T10YIE", "10Y BE", 2.35, "%", null, null, "FRED", "2026-12-18", 1L, DataFreshness.LIVE),
            MarketQuote("DFEDTARU", "FF Upper", 4.50, "%", null, null, "FRED", "2026-12-18", 1L, DataFreshness.LIVE)
        )
        val fredSnap = MacroSurpriseDetector.computeRealVsBreakeven(withFred)
        assertEquals(2.35, fredSnap.effectiveBreakeven!!, 0.001)
        assertEquals(2.15, fredSnap.realPolicyRate!!, 0.001)
        assertTrue(fredSnap.sourceSummary.contains("FRED"))
    }

    private fun sampleEvent(actual: String?, forecast: String?) = EconomicEvent(
        id = "CPI-TEST",
        seriesCode = "CUUR0000SA0",
        title = "U.S. CPI",
        titleMy = "CPI",
        country = "United States",
        countryCode = "US",
        currency = "USD",
        category = EventCategory.INFLATION,
        impact = ImpactLevel.HIGH,
        releaseTimeEpochMs = 1_797_600_000_000L,
        actualValue = actual,
        forecastValue = forecast,
        previousValue = "2.7",
        previousRevisedValue = null,
        unit = "%",
        descriptionEn = "CPI test",
        descriptionMy = "CPI test",
        source = "BLS",
        isLiveVerified = true,
        observedXauReaction = null,
        observedDxyReaction = null,
        observedUs10yReaction = null,
        observedRealYieldReaction = null,
        lastSyncedEpochMs = 1L
    )
}
