package com.example.domain.intelligence

import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.MarketQuote
import java.util.Locale
import kotlin.math.abs

enum class SurpriseDirection(val label: String) {
    HOT_UPSIDE("HOT"),
    COOL_DOWNSIDE("COOL"),
    BEAT("BEAT"),
    MISS("MISS"),
    INLINE("IN-LINE")
}

data class MacroSurpriseResult(
    val direction: SurpriseDirection,
    val badgeText: String,
    val deltaNumeric: Double,
    val basisLabel: String,
    val isSignificantAlert: Boolean
)

data class RealYieldSpreadSnapshot(
    val nominal10y: Double?,
    val real10yTips: Double?,
    val breakeven10yFred: Double?,
    val impliedBreakeven10y: Double?,
    val effectiveBreakeven: Double?,
    val fedFundsUpper: Double?,
    val realPolicyRate: Double?,
    val sourceSummary: String
)

object MacroSurpriseDetector {

    /**
     * Evaluates Actual vs Forecast (preferred) or Actual vs Previous (fallback when forecast
     * provider is unconfigured) to detect significant macro surprises for Gold traders.
     */
    fun evaluate(event: EconomicEvent, thresholdPercent: Double = 0.2): MacroSurpriseResult? {
        val actual = parseNum(event.actualValue) ?: return null
        val forecast = parseNum(event.forecastValue)
        val previous = parseNum(event.previousValue)

        val baseline = forecast ?: previous ?: return null
        val basis = if (forecast != null) "vs Fcst" else "vs Prev"
        val delta = actual - baseline
        val absDelta = abs(delta)

        val isPercentSeries = event.unit.contains("%")
        val relativePct = if (baseline != 0.0) (absDelta / abs(baseline)) * 100.0 else absDelta

        // Significance threshold varies sensibly by series unit
        val isSignificant = when {
            event.seriesCode == "CES0000000001" -> absDelta >= 40.0 // >=40k payroll swing
            event.seriesCode == "LNS14000000" -> absDelta >= 0.2   // >=0.2 pp unemployment shift
            isPercentSeries -> absDelta >= thresholdPercent
            else -> relativePct >= thresholdPercent
        }

        val direction = when {
            !isSignificant && absDelta < 0.01 -> SurpriseDirection.INLINE
            event.category == EventCategory.INFLATION ->
                if (delta > 0) SurpriseDirection.HOT_UPSIDE else if (delta < 0) SurpriseDirection.COOL_DOWNSIDE else SurpriseDirection.INLINE
            event.seriesCode == "LNS14000000" ->
                if (delta > 0) SurpriseDirection.COOL_DOWNSIDE else if (delta < 0) SurpriseDirection.HOT_UPSIDE else SurpriseDirection.INLINE
            else ->
                if (delta > 0) SurpriseDirection.BEAT else if (delta < 0) SurpriseDirection.MISS else SurpriseDirection.INLINE
        }

        val badge = if (event.seriesCode == "CES0000000001") {
            String.format(Locale.US, "%s %+.0fK", direction.label, delta)
        } else {
            String.format(Locale.US, "%s %+.2f", direction.label, delta)
        }

        return MacroSurpriseResult(
            direction = direction,
            badgeText = badge,
            deltaNumeric = delta,
            basisLabel = basis,
            isSignificantAlert = isSignificant
        )
    }

    /**
     * Decomposes Nominal 10Y = Real 10Y (TIPS) + Implied 10Y Breakeven Inflation,
     * preferring live FRED T10YIE when configured and deriving mathematically from
     * official U.S. Treasury Nominal - TIPS Real Yield otherwise (clearly labeled).
     */
    fun computeRealVsBreakeven(quotes: List<MarketQuote>): RealYieldSpreadSnapshot {
        val nominal10y = quotes.find { it.symbol == "US10Y" }?.value
        val real10y = quotes.find { it.symbol == "US10Y_REAL" }?.value
        val fredBreakeven = quotes.find { it.symbol == "T10YIE" }?.value
        val fedFunds = quotes.find { it.symbol == "DFEDTARU" }?.value

        val impliedBe = if (nominal10y != null && real10y != null) nominal10y - real10y else null
        val effectiveBe = fredBreakeven ?: impliedBe
        val realPolicy = if (fedFunds != null && effectiveBe != null) fedFunds - effectiveBe else null

        val sourceSummary = when {
            fredBreakeven != null -> "Treasury TIPS + FRED T10YIE"
            impliedBe != null -> "Derived from U.S. Treasury (10Y Nom − 10Y TIPS)"
            else -> "Awaiting Treasury yield sync"
        }

        return RealYieldSpreadSnapshot(
            nominal10y = nominal10y,
            real10yTips = real10y,
            breakeven10yFred = fredBreakeven,
            impliedBreakeven10y = impliedBe,
            effectiveBreakeven = effectiveBe,
            fedFundsUpper = fedFunds,
            realPolicyRate = realPolicy,
            sourceSummary = sourceSummary
        )
    }

    private fun parseNum(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        return raw.replace(",", "").replace("%", "").replace("$", "").trim().toDoubleOrNull()
    }
}
