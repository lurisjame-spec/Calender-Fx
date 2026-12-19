package com.example.domain.intelligence

import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.GoldImpactAnalysis
import com.example.domain.model.GoldPressure
import com.example.domain.model.MarketQuote
import java.util.Locale

/**
 * Deterministic macroeconomic intelligence engine for XAUUSD.
 *
 * Core Principle: Never equate a single strong/weak print mechanically with Gold direction.
 * Real yields, Fed policy path expectations, inflation breakevens, and observed price
 * reaction jointly determine net pressure. Clearly separates Facts, Interpretation,
 * Observed Market Reaction, and Missing Data Notices.
 */
object GoldIntelligenceEngine {

    fun analyze(
        event: EconomicEvent,
        quotes: List<MarketQuote>
    ): GoldImpactAnalysis {
        val us10y = quotes.find { it.symbol == "US10Y" }
        val us2y = quotes.find { it.symbol == "US2Y" }
        val real10y = quotes.find { it.symbol == "US10Y_REAL" }
        val dxy = quotes.find { it.symbol == "DXY" }
        val xau = quotes.find { it.symbol == "XAUUSD" }

        val facts = mutableListOf<String>()
        val interpretation = mutableListOf<String>()
        val observed = mutableListOf<String>()
        val missing = mutableListOf<String>()

        // 1. Historical & Release Facts
        facts.add("Series: ${event.title} (${event.source})")
        if (event.actualValue != null) {
            facts.add("Latest verified actual: ${event.actualValue} ${event.unit}".trim())
        } else {
            missing.add("Actual release value pending publication or provider sync.")
        }
        if (event.previousValue != null) {
            facts.add("Prior reading: ${event.previousValue} ${event.unit}".trim())
        }
        if (event.previousRevisedValue != null) {
            facts.add("Revised prior: ${event.previousRevisedValue} ${event.unit}".trim())
        }
        if (event.forecastValue != null) {
            facts.add("Consensus forecast: ${event.forecastValue} ${event.unit}".trim())
        } else {
            missing.add("Consensus forecast requires a licensed economic calendar API.")
        }

        val actualNum = parseNumber(event.actualValue)
        val forecastNum = parseNumber(event.forecastValue)
        val previousNum = parseNumber(event.previousValue)

        val surpriseVsForecast = if (actualNum != null && forecastNum != null) actualNum - forecastNum else null
        val deltaVsPrevious = if (actualNum != null && previousNum != null) actualNum - previousNum else null

        val surpriseSummary = when {
            surpriseVsForecast != null -> {
                val sign = if (surpriseVsForecast >= 0) "+" else ""
                String.format(Locale.US, "Actual vs Forecast: %s%.2f %s", sign, surpriseVsForecast, event.unit)
            }
            deltaVsPrevious != null -> {
                val sign = if (deltaVsPrevious >= 0) "+" else ""
                String.format(Locale.US, "Actual vs Previous: %s%.2f %s (no forecast feed)", sign, deltaVsPrevious, event.unit)
            }
            else -> "Awaiting verified release data to calculate surprise magnitude."
        }

        // 2. Observed Market Reaction & Cross-Asset Context
        if (us10y?.value != null) {
            val chg = us10y.dailyChange?.let { String.format(Locale.US, " (%+.2f pp)", it) }.orEmpty()
            observed.add(String.format(Locale.US, "US 10Y Yield: %.2f%%%s [%s]", us10y.value, chg, us10y.observationDate ?: us10y.source))
        } else {
            missing.add("US 10-Year Treasury Yield not yet synced.")
        }
        if (us2y?.value != null) {
            val chg = us2y.dailyChange?.let { String.format(Locale.US, " (%+.2f pp)", it) }.orEmpty()
            observed.add(String.format(Locale.US, "US 2Y Yield: %.2f%%%s", us2y.value, chg))
        }
        if (real10y?.value != null) {
            val chg = real10y.dailyChange?.let { String.format(Locale.US, " (%+.2f pp)", it) }.orEmpty()
            observed.add(String.format(Locale.US, "US 10Y TIPS Real Yield: %.2f%%%s", real10y.value, chg))
        } else {
            missing.add("Real Yield (TIPS) not yet synced.")
        }
        if (dxy?.value != null) {
            val chg = dxy.dailyChange?.let { String.format(Locale.US, " (%+.2f)", it) }.orEmpty()
            observed.add(String.format(Locale.US, "USD Index (DXY): %.2f%s [%s]", dxy.value, chg, dxy.source))
        } else {
            missing.add("Live DXY quote requires configured market proxy or FRED key.")
        }
        if (xau?.value != null) {
            val chg = xau.dailyChange?.let { String.format(Locale.US, " (%+.2f)", it) }.orEmpty()
            observed.add(String.format(Locale.US, "XAUUSD Spot: $%.2f%s [%s]", xau.value, chg, xau.source))
        } else {
            missing.add("Live XAUUSD tick price requires licensed MARKET_PROXY_BASE_URL.")
        }

        event.observedXauReaction?.let { observed.add("Event XAUUSD Reaction: $it") }
        event.observedDxyReaction?.let { observed.add("Event DXY Reaction: $it") }
        event.observedUs10yReaction?.let { observed.add("Event US10Y Reaction: $it") }
        event.observedRealYieldReaction?.let { observed.add("Event Real Yield Reaction: $it") }

        // 3. Nuanced Economic Interpretation (avoids naive linear rules)
        when (event.category) {
            EventCategory.INFLATION -> {
                interpretation.add("Hotter inflation lifts nominal yields and Fed hawkish pricing (headwind for non-yielding Gold), yet can simultaneously boost inflation-hedge demand — net direction hinges on TIPS real yields.")
                interpretation.add("Cooler inflation typically eases real-yield pressure if markets price earlier Fed easing, though sharp disinflation alongside growth fears behaves differently than a soft-landing print.")
            }
            EventCategory.EMPLOYMENT -> {
                interpretation.add("Labor strength supports USD and rate-hold expectations, while sudden payroll deceleration or rising unemployment increases rate-cut odds and lowers front-end (US 2Y) yields.")
                interpretation.add("Watch prior-month revisions and wages alongside the headline print; conflicting signals often cause whipsaw or mixed Gold price action.")
            }
            EventCategory.FEDERAL_RESERVE -> {
                interpretation.add("Gold responds more to shifts in the expected terminal rate and real-yield path than to the headline rate decision alone.")
                interpretation.add("Hawkish pauses, dot-plot revisions, and balance-sheet commentary frequently override the initial statement reaction.")
            }
            EventCategory.ECONOMIC_GROWTH -> {
                interpretation.add("Growth prints interact with recession hedging: strong growth can pressure Gold via higher real yields, whereas weak growth only boosts Gold sustainably when Fed easing expectations fall faster than inflation expectations.")
            }
            EventCategory.TREASURY_BOND -> {
                interpretation.add("Auction tails (high yield above when-issued) and weak bid-to-cover ratios push term premiums higher, increasing opportunity cost for holding Gold.")
            }
            EventCategory.GEOPOLITICAL -> {
                interpretation.add("Central bank diversification and geopolitical risk premiums can decouple Gold temporarily from USD and real-yield correlations.")
            }
        }

        // 4. Pressure Assessment (strictly gated on real verified signals!)
        val deltaBasis = surpriseVsForecast ?: deltaVsPrevious
        val realYieldChg = real10y?.dailyChange
        val xauChg = xau?.dailyChange

        val pressure = when {
            actualNum == null && realYieldChg == null && xauChg == null -> GoldPressure.AWAITING_REACTION
            deltaBasis == null && realYieldChg != null -> {
                when {
                    realYieldChg <= -0.04 -> GoldPressure.POTENTIAL_BULLISH
                    realYieldChg >= 0.04 -> GoldPressure.POTENTIAL_BEARISH
                    else -> GoldPressure.MIXED_UNCERTAIN
                }
            }
            deltaBasis != null && realYieldChg != null -> {
                val realYieldBullish = realYieldChg <= -0.03
                val realYieldBearish = realYieldChg >= 0.03
                val dataSuggestsEasing = when (event.category) {
                    EventCategory.INFLATION, EventCategory.EMPLOYMENT ->
                        if (event.seriesCode == "LNS14000000") deltaBasis > 0.05 else deltaBasis < 0
                    EventCategory.ECONOMIC_GROWTH -> deltaBasis < 0
                    else -> null
                }
                when {
                    dataSuggestsEasing == true && realYieldBullish -> GoldPressure.POTENTIAL_BULLISH
                    dataSuggestsEasing == false && realYieldBearish -> GoldPressure.POTENTIAL_BEARISH
                    dataSuggestsEasing != null && (realYieldBullish || realYieldBearish) -> GoldPressure.MIXED_UNCERTAIN
                    else -> GoldPressure.MIXED_UNCERTAIN
                }
            }
            deltaBasis != null -> GoldPressure.MIXED_UNCERTAIN
            else -> GoldPressure.AWAITING_REACTION
        }

        val confidenceNote = when (pressure) {
            GoldPressure.AWAITING_REACTION ->
                "Insufficient synchronized release and cross-asset inputs to assess directional pressure."
            GoldPressure.MIXED_UNCERTAIN ->
                "Macro inputs are incomplete or offsetting across real yields, expectations, and observed pricing."
            GoldPressure.POTENTIAL_BULLISH ->
                "Real-yield movement and available release delta align with supportive conditions for Gold — confirm with live market structure."
            GoldPressure.POTENTIAL_BEARISH ->
                "Real-yield movement and available release delta align with near-term headwinds for non-yielding Gold — monitor risk sentiment."
        }

        return GoldImpactAnalysis(
            eventId = event.id,
            pressure = pressure,
            confidenceNote = confidenceNote,
            surpriseSummary = surpriseSummary,
            historicalFacts = facts,
            economicInterpretation = interpretation,
            observedMarketReaction = observed,
            missingDataNotices = missing
        )
    }

    private fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        return raw.replace(",", "").replace("%", "").replace("$", "").trim().toDoubleOrNull()
    }
}
