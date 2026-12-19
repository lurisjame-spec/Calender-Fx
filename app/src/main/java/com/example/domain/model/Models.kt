package com.example.domain.model

enum class EventCategory(val labelEn: String, val labelMy: String) {
    INFLATION("Inflation", "ငွေကြေးဖောင်းပွမှု"),
    EMPLOYMENT("Employment", "အလုပ်အကိုင်"),
    FEDERAL_RESERVE("Federal Reserve", "ဗဟိုဘဏ် (Fed)"),
    ECONOMIC_GROWTH("Growth", "စီးပွားရေးတိုးတက်မှု"),
    TREASURY_BOND("Treasury & Bonds", "ဘဏ္ဍာရေးစာချုပ်များ"),
    GEOPOLITICAL("Central Banks", "ဗဟိုဘဏ်နှင့် ပထဝီနိုင်ငံရေး")
}

enum class ImpactLevel(val rank: Int, val labelEn: String, val labelMy: String) {
    HIGH(3, "HIGH", "အကျိုးသက်ရောက်မှုမြင့်"),
    MEDIUM(2, "MED", "အလယ်အလတ်"),
    LOW(1, "LOW", "နိမ့်"),
    HOLIDAY(0, "HOL", "အားလပ်ရက်")
}

enum class GoldPressure(val labelEn: String, val labelMy: String) {
    POTENTIAL_BULLISH("Potential Bullish Gold Pressure", "ရွှေဈေးတက်နိုင်ချေ ဖိအား"),
    POTENTIAL_BEARISH("Potential Bearish Gold Pressure", "ရွှေဈေးကျနိုင်ချေ ဖိအား"),
    MIXED_UNCERTAIN("Mixed / Uncertain", "ရောနှော / မသေချာ"),
    AWAITING_REACTION("Awaiting Market Reaction", "ဈေးကွက်တုံ့ပြန်မှု စောင့်ဆိုင်းနေ")
}

enum class CalendarViewMode {
    DAILY, WEEKLY, MONTHLY, ALL
}

enum class AppLanguage(val code: String, val label: String) {
    ENGLISH("en", "English"),
    MYANMAR("my", "မြန်မာ (Burmese)")
}

enum class AppTimezone(val id: String, val labelEn: String, val labelMy: String, val zoneIdString: String) {
    UTC("UTC", "UTC (Coordinated Universal Time)", "UTC အချိန်", "UTC"),
    MYANMAR("MMT", "Myanmar Time (UTC+6:30)", "မြန်မာစံတော်ချိန် (UTC+6:30)", "Asia/Yangon"),
    MALAYSIA("MYT", "Malaysia Time (UTC+8)", "မလေးရှားစံတော်ချိန် (UTC+8)", "Asia/Kuala_Lumpur"),
    DEVICE_LOCAL("LOCAL", "Device Local Time", "စက်တွင်းဒေသအချိန်", "")
}

enum class AppThemeMode(val id: String, val labelEn: String, val labelMy: String) {
    AMOLED_DARK("dark", "AMOLED Black", "AMOLED အနက်"),
    INSTITUTIONAL_LIGHT("light", "Institutional Light", "အလင်းရောင်မုဒ်")
}

enum class DataFreshness(val labelEn: String, val labelMy: String) {
    LIVE("LIVE", "တိုက်ရိုက်"),
    CACHED("CACHED", "သိမ်းဆည်းပြီး"),
    OUTDATED("OUTDATED", "နောက်ကျနေ"),
    SCHEDULED("SCHEDULED", "ဇယားဝင်"),
    UNCONFIGURED("NOT CONFIGURED", "မသတ်မှတ်ရသေး"),
    UNAVAILABLE("UNAVAILABLE", "မရရှိနိုင်")
}

enum class GoldMarketStatus(val labelEn: String, val labelMy: String) {
    OPEN("OPEN (24h Spot)", "ဖွင့်ထားသည်"),
    WEEKEND_CLOSED("CLOSED (Weekend)", "ပိတ်ထားသည် (စနေ/တနင်္ဂနွေ)"),
    DAILY_BREAK("MAINTENANCE BREAK", "ခေတ္တနားချိန်")
}

data class EconomicEvent(
    val id: String,
    val seriesCode: String,
    val title: String,
    val titleMy: String,
    val country: String,
    val countryCode: String,
    val currency: String,
    val category: EventCategory,
    val impact: ImpactLevel,
    val releaseTimeEpochMs: Long,
    val actualValue: String?,
    val forecastValue: String?,
    val previousValue: String?,
    val previousRevisedValue: String?,
    val unit: String,
    val descriptionEn: String,
    val descriptionMy: String,
    val source: String,
    val isLiveVerified: Boolean,
    val observedXauReaction: String?,
    val observedDxyReaction: String?,
    val observedUs10yReaction: String?,
    val observedRealYieldReaction: String?,
    val lastSyncedEpochMs: Long,
    val alertEnabled: Boolean = false,
    val timeMode: String = "exact",
    val eventType: String = "indicator"
)

data class MarketQuote(
    val symbol: String,
    val displayName: String,
    val value: Double?,
    val unitSuffix: String,
    val dailyChange: Double?,
    val dailyChangePercent: Double?,
    val source: String,
    val observationDate: String?,
    val lastUpdatedEpochMs: Long?,
    val freshness: DataFreshness,
    val configurationHint: String? = null
)

data class HistoricalRelease(
    val id: String,
    val seriesCode: String,
    val eventTitle: String,
    val releaseDate: String,
    val releaseEpochMs: Long,
    val actual: String?,
    val forecast: String?,
    val previous: String?,
    val unit: String,
    val surpriseNumeric: Double?,
    val xauBefore: Double?,
    val xauAfter5m: Double?,
    val xauAfter15m: Double?,
    val xauAfter30m: Double?,
    val xauAfter60m: Double?,
    val source: String,
    val hasIntradayMarketData: Boolean
)

data class FedAnnouncement(
    val id: String,
    val title: String,
    val summary: String,
    val publishedEpochMs: Long,
    val feedType: String,
    val url: String,
    val source: String
)

data class GoldImpactAnalysis(
    val eventId: String,
    val pressure: GoldPressure,
    val confidenceNote: String,
    val surpriseSummary: String,
    val historicalFacts: List<String>,
    val economicInterpretation: List<String>,
    val observedMarketReaction: List<String>,
    val missingDataNotices: List<String>
)

data class ApiProviderStatus(
    val name: String,
    val role: String,
    val requiresKey: Boolean,
    val isConfigured: Boolean,
    val lastSyncEpochMs: Long?,
    val lastError: String?,
    val endpointSummary: String
)

data class EventJournalEntry(
    val eventId: String,
    val eventTitle: String,
    val seriesCode: String,
    val observedReactionTag: String,
    val spreadSlippageNote: String,
    val takeawayNote: String,
    val updatedAtEpochMs: Long
)

data class UserPreferencesState(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val timezone: AppTimezone = AppTimezone.DEVICE_LOCAL,
    val themeMode: AppThemeMode = AppThemeMode.AMOLED_DARK,
    val highImpactOnlyAlerts: Boolean = true,
    val usdOnlyAlerts: Boolean = true,
    val alertCpiPce: Boolean = true,
    val alertNfp: Boolean = true,
    val alertFomc: Boolean = true,
    val alertPowell: Boolean = true,
    val alert60m: Boolean = true,
    val alert30m: Boolean = false,
    val alert15m: Boolean = true,
    val alert5m: Boolean = true,
    val alertOnRelease: Boolean = true,
    val alertMacroSurprise: Boolean = true,
    val surpriseThresholdPct: Double = 0.2,
    val customProxyBaseUrl: String = "",
    val syncIntervalHours: Int = 6,
    val autoSyncOnReconnect: Boolean = true,
    val defaultCurrency: String = "USD",
    val defaultCountry: String = "US",
    val defaultImpact: ImpactLevel = ImpactLevel.HIGH
)

data class DailyMarketBar(
    val id: String,
    val symbol: String,
    val dateIso: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val dailyChange: Double?,
    val dailyChangePct: Double?,
    val source: String,
    val fetchedAtEpochMs: Long
) {
    val intradayRange: Double get() = (high - low).coerceAtLeast(0.0)
}

enum class ImpactSortMode {
    NEWEST, BIGGEST_GOLD_MOVE, BIGGEST_DXY_MOVE
}

enum class ImpactDirectionFilter {
    ALL, GOLD_UP, GOLD_DOWN, DXY_UP, DXY_DOWN, USD_HIGH
}

data class NewsImpactRecord(
    val event: EconomicEvent,
    val sessionDateIso: String,
    val xauBar: DailyMarketBar?,
    val dxyBar: DailyMarketBar?,
    val matchedOnExactDay: Boolean,
    val coDriverCount: Int,
    val coDriverTitles: List<String>,
    val surpriseTag: String?,
    val surpriseIsHotOrBeat: Boolean?,
    val reasonEn: String,
    val reasonMy: String
) {
    val absGoldChangePct: Double get() = kotlin.math.abs(xauBar?.dailyChangePct ?: -1.0)
    val absDxyChangePct: Double get() = kotlin.math.abs(dxyBar?.dailyChangePct ?: -1.0)
}

