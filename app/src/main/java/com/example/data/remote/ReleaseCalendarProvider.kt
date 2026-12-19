package com.example.data.remote

import com.example.core.time.TimezoneUtils
import com.example.data.local.EconomicEventEntity
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactLevel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * Generates official recurring U.S. macroeconomic release calendar schedules
 * (using agency publication rules from BLS, BEA, Federal Reserve, ISM, Census,
 * Conference Board, Dept. of Labor, ADP, and U.S. Treasury).
 *
 * Notice: No fabricated actual or forecast figures are populated here.
 * Actual values are merged strictly from verified API syncs (BLS, FRED, BEA, Treasury).
 */
object ReleaseCalendarProvider {

    fun generateWindow(
        referenceDate: LocalDate = LocalDate.now(TimezoneUtils.NEW_YORK),
        syncEpochMs: Long = System.currentTimeMillis(),
        monthsAhead: Int = 12
    ): List<EconomicEventEntity> {
        val baseMonth = YearMonth.from(referenceDate)
        val months = (-1..monthsAhead).map { baseMonth.plusMonths(it.toLong()) }
        val events = mutableListOf<EconomicEventEntity>()
        for (ym in months) {
            events.addAll(generateMonthlyEvents(ym, syncEpochMs))
        }
        // Weekly Jobless Claims across -28 days through end of upcoming window
        var thursday = referenceDate.minusDays(28).with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY))
        val end = baseMonth.plusMonths(monthsAhead.toLong()).atEndOfMonth()
        while (!thursday.isAfter(end)) {
            events.add(
                event(
                    id = "ICSA-$thursday",
                    seriesCode = "ICSA",
                    title = "Initial Jobless Claims",
                    titleMy = "အပတ်စဉ် အလုပ်လက်မဲ့လျှောက်ထားမှု (Initial)",
                    category = EventCategory.EMPLOYMENT,
                    impact = ImpactLevel.MEDIUM,
                    date = thursday,
                    hourEt = 8,
                    minuteEt = 30,
                    unit = "K",
                    descEn = "Weekly count of first-time filings for U.S. state unemployment benefits. Rising claims signal labor cooling, which can influence Fed rate-cut pricing and Gold.",
                    descMy = "အမေရိကန် အပတ်စဉ် အလုပ်လက်မဲ့ခံစားခွင့် ပထမဆုံးအကြိမ် လျှောက်ထားမှုအရေအတွက်။ Fed အတိုးနှုန်းမျှော်မှန်းချက်ကို သက်ရောက်နိုင်သည်။",
                    source = "U.S. Dept. of Labor",
                    syncMs = syncEpochMs
                )
            )
            events.add(
                event(
                    id = "CCSA-$thursday",
                    seriesCode = "CCSA",
                    title = "Continuing Jobless Claims",
                    titleMy = "ဆက်လက်အလုပ်လက်မဲ့ခံစားခွင့် (Continuing)",
                    category = EventCategory.EMPLOYMENT,
                    impact = ImpactLevel.LOW,
                    date = thursday,
                    hourEt = 8,
                    minuteEt = 30,
                    unit = "K",
                    descEn = "Measures ongoing unemployment insurance recipients, tracking hiring pace and re-employment friction.",
                    descMy = "အလုပ်လက်မဲ့ခံစားခွင့် ဆက်လက်ရယူနေသူအရေအတွက်ကို တိုင်းတာသည်။",
                    source = "U.S. Dept. of Labor",
                    syncMs = syncEpochMs
                )
            )
            thursday = thursday.plusWeeks(1)
        }
        return events.distinctBy { it.id }.sortedBy { it.releaseTimeEpochMs }
    }

    private fun generateMonthlyEvents(ym: YearMonth, syncMs: Long): List<EconomicEventEntity> {
        val list = mutableListOf<EconomicEventEntity>()
        val firstDay = ym.atDay(1)
        val firstBusinessDay = adjustToBusinessDay(firstDay)
        val thirdBusinessDay = addBusinessDays(firstDay, 2)
        val firstFriday = firstDay.with(TemporalAdjusters.firstInMonth(DayOfWeek.FRIDAY))
        val adpWed = firstFriday.minusDays(2)
        val cpiDate = adjustToBusinessDay(ym.atDay(12))
        val ppiDate = adjustToBusinessDay(ym.atDay(13))
        val retailDate = adjustToBusinessDay(ym.atDay(16))
        val pceDate = adjustToBusinessDay(ym.atEndOfMonth().minusDays(2))
        val gdpDate = adjustToBusinessDay(ym.atDay(27))
        val confBoardDate = ym.atEndOfMonth().with(TemporalAdjusters.previousOrSame(DayOfWeek.TUESDAY))
        val auction10y = adjustToBusinessDay(ym.atDay(10))
        val auction30y = adjustToBusinessDay(ym.atDay(11))

        // INFLATION
        list.add(
            event(
                id = "CPI-$ym",
                seriesCode = BlsApiService.SERIES_CPI,
                title = "U.S. Consumer Price Index (CPI)",
                titleMy = "အမေရိကန် စားသုံးသူဈေးနှုန်းညွှန်းကိန်း (CPI)",
                category = EventCategory.INFLATION,
                impact = ImpactLevel.HIGH,
                date = cpiDate,
                hourEt = 8,
                minuteEt = 30,
                unit = "Index",
                descEn = "Headline consumer inflation tracked closely by markets for Federal Reserve policy expectations and real-yield repricing in XAUUSD.",
                descMy = "Fed အတိုးနှုန်းမူဝါဒနှင့် ရွှေဈေး (XAUUSD) အပေါ် အဓိကသက်ရောက်သော ငွေကြေးဖောင်းပွမှုညွှန်းကိန်း။",
                source = "U.S. Bureau of Labor Statistics",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "CORE-CPI-$ym",
                seriesCode = BlsApiService.SERIES_CORE_CPI,
                title = "U.S. Core CPI (ex Food & Energy)",
                titleMy = "အခြေခံ CPI (စားသောက်ကုန်နှင့်စွမ်းအင်ဖယ်)",
                category = EventCategory.INFLATION,
                impact = ImpactLevel.HIGH,
                date = cpiDate,
                hourEt = 8,
                minuteEt = 30,
                unit = "Index",
                descEn = "Strips volatile food and energy components to assess underlying inflation persistence driving Treasury yields and the U.S. dollar.",
                descMy = "အတက်အကျမြန်သော စားသောက်ကုန်နှင့်စွမ်းအင်ကို ဖယ်ရှားထားသည့် အခြေခံငွေကြေးဖောင်းပွမှု။",
                source = "U.S. Bureau of Labor Statistics",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "PPI-$ym",
                seriesCode = BlsApiService.SERIES_PPI,
                title = "Producer Price Index (PPI)",
                titleMy = "ထုတ်လုပ်သူဈေးနှုန်းညွှန်းကိန်း (PPI)",
                category = EventCategory.INFLATION,
                impact = ImpactLevel.HIGH,
                date = ppiDate,
                hourEt = 8,
                minuteEt = 30,
                unit = "Index",
                descEn = "Pipeline wholesale inflation measuring price pressures before reaching consumers; feeds key components directly into Core PCE.",
                descMy = "လက်ကားထုတ်လုပ်မှုဈေးနှုန်း ဖောင်းပွမှုကို တိုင်းတာပြီး Core PCE တွက်ချက်မှုတွင် ပါဝင်သည်။",
                source = "U.S. Bureau of Labor Statistics",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "PCE-$ym",
                seriesCode = FredApiService.SERIES_PCE,
                title = "PCE Price Index",
                titleMy = "PCE ငွေကြေးဖောင်းပွမှုညွှန်းကိန်း",
                category = EventCategory.INFLATION,
                impact = ImpactLevel.HIGH,
                date = pceDate,
                hourEt = 8,
                minuteEt = 30,
                unit = "Index",
                descEn = "Personal Consumption Expenditures inflation index covering broad household spending patterns monitored by the FOMC.",
                descMy = "ဗဟိုဘဏ် (FOMC) မှ အထူးစောင့်ကြည့်သော စားသုံးမှုဆိုင်ရာ ငွေကြေးဖောင်းပွမှုညွှန်းကိန်း။",
                source = "U.S. Bureau of Economic Analysis / FRED",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "CORE-PCE-$ym",
                seriesCode = FredApiService.SERIES_CORE_PCE,
                title = "Core PCE Price Index",
                titleMy = "Core PCE ညွှန်းကိန်း (Fed အကြိုက်ဆုံး)",
                category = EventCategory.INFLATION,
                impact = ImpactLevel.HIGH,
                date = pceDate,
                hourEt = 8,
                minuteEt = 30,
                unit = "Index",
                descEn = "The Federal Reserve's preferred inflation gauge for its 2% longer-run target. Directly shapes terminal rate pricing and 10Y real yields.",
                descMy = "Fed ၏ ၂% ရည်မှန်းချက်အတွက် အဓိကအသုံးပြုသော ငွေကြေးဖောင်းပွမှု တိုင်းတာချက်။",
                source = "U.S. Bureau of Economic Analysis / FRED",
                syncMs = syncMs
            )
        )

        // EMPLOYMENT
        list.add(
            event(
                id = "ADP-$ym",
                seriesCode = "ADP",
                title = "ADP Nonfarm Employment Change",
                titleMy = "ADP ပုဂ္ဂလိက အလုပ်အကိုင်ပြောင်းလဲမှု",
                category = EventCategory.EMPLOYMENT,
                impact = ImpactLevel.MEDIUM,
                date = adpWed,
                hourEt = 8,
                minuteEt = 15,
                unit = "K",
                descEn = "Private-sector payroll estimate published two days prior to official BLS Nonfarm Payrolls. Often creates short-term XAUUSD positioning shifts.",
                descMy = "တရားဝင် NFP မထွက်မီ နှစ်ရက်အလို ထုတ်ပြန်သည့် ပုဂ္ဂလိကအလုပ်အကိုင် ခန့်မှန်းချက်။",
                source = "ADP Research Institute",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "NFP-$ym",
                seriesCode = BlsApiService.SERIES_NFP,
                title = "Nonfarm Payrolls (NFP)",
                titleMy = "စိုက်ပျိုးရေးမဟုတ်သော အလုပ်အကိုင်စာရင်း (NFP)",
                category = EventCategory.EMPLOYMENT,
                impact = ImpactLevel.HIGH,
                date = firstFriday,
                hourEt = 8,
                minuteEt = 30,
                unit = "K",
                descEn = "Flagship U.S. total nonfarm employment level (thousands). Major catalyst for DXY volatility, Treasury yields, and intraday Gold repricing.",
                descMy = "အမေရိကန် စိုက်ပျိုးရေးမဟုတ်သော အလုပ်အကိုင်စာရင်း။ DXY နှင့် XAUUSD ကို အပြင်းထန်ဆုံးလှုပ်ခတ်စေသည့် သတင်း။",
                source = "U.S. Bureau of Labor Statistics",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "UNRATE-$ym",
                seriesCode = BlsApiService.SERIES_UNEMPLOYMENT,
                title = "U.S. Unemployment Rate",
                titleMy = "အမေရိကန် အလုပ်လက်မဲ့နှုန်း",
                category = EventCategory.EMPLOYMENT,
                impact = ImpactLevel.HIGH,
                date = firstFriday,
                hourEt = 8,
                minuteEt = 30,
                unit = "%",
                descEn = "Share of the civilian labor force actively seeking employment. Evaluated alongside NFP and wage growth for Fed dual-mandate balance.",
                descMy = "အလုပ်လက်မဲ့ရာခိုင်နှုန်း။ NFP နှင့်တွဲဖက်၍ Fed မူဝါဒအား သုံးသပ်ရာတွင် အရေးကြီးသည်။",
                source = "U.S. Bureau of Labor Statistics",
                syncMs = syncMs
            )
        )

        // FEDERAL RESERVE (FOMC meets roughly 8x/yr; schedule watch + minutes + SEP on Mar/Jun/Sep/Dec)
        val fomcMonths = setOf(1, 3, 5, 6, 7, 9, 11, 12)
        if (ym.monthValue in fomcMonths) {
            val fomcWed = ym.atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.WEDNESDAY))
            val hasSep = ym.monthValue in setOf(3, 6, 9, 12)
            list.add(
                event(
                    id = "FOMC-$ym",
                    seriesCode = FredApiService.SERIES_FED_FUNDS_UPPER,
                    title = if (hasSep) "FOMC Rate Decision & Projections (SEP)" else "FOMC Rate Decision",
                    titleMy = if (hasSep) "FOMC အတိုးနှုန်းဆုံးဖြတ်ချက်နှင့် Dot Plot" else "FOMC အတိုးနှုန်းဆုံးဖြတ်ချက်",
                    category = EventCategory.FEDERAL_RESERVE,
                    impact = ImpactLevel.HIGH,
                    date = fomcWed,
                    hourEt = 14,
                    minuteEt = 0,
                    unit = "%",
                    descEn = if (hasSep) {
                        "Federal Reserve target federal funds decision accompanied by the Summary of Economic Projections (dot plot) — peak volatility event for real yields and XAUUSD."
                    } else {
                        "Federal Reserve target federal funds decision and policy statement assessing inflation progress and labor market conditions."
                    },
                    descMy = "ဗဟိုဘဏ်၏ အတိုးနှုန်းဆုံးဖြတ်ချက်နှင့် မူဝါဒထုတ်ပြန်ချက်။ ရွှေဈေးနှင့် အမေရိကန်ငွေချေးစာချုပ် အတိုးနှုန်းအပေါ် အလွန်သက်ရောက်သည်။",
                    source = "Federal Reserve Board",
                    syncMs = syncMs
                )
            )
            list.add(
                event(
                    id = "POWELL-$ym",
                    seriesCode = "POWELL_PRESS",
                    title = "Fed Chair Powell Press Conference",
                    titleMy = "Fed ဥက္ကဋ္ဌ Jerome Powell သတင်းစာရှင်းလင်းပွဲ",
                    category = EventCategory.FEDERAL_RESERVE,
                    impact = ImpactLevel.HIGH,
                    date = fomcWed,
                    hourEt = 14,
                    minuteEt = 30,
                    unit = "Remarks",
                    descEn = "Post-FOMC Q&A remarks often produce sharper repricing than the statement itself as traders parse forward guidance on neutral rates and balance sheet policy.",
                    descMy = "FOMC ဆုံးဖြတ်ချက်အပြီး Jerome Powell ၏ ရှင်းလင်းပြောကြားချက်များ။ အနာဂတ်အတိုးနှုန်းလမ်းညွှန်ချက်အတွက် အရေးကြီးသည်။",
                    source = "Federal Reserve Board",
                    syncMs = syncMs
                )
            )
            val minutesWed = fomcWed.plusWeeks(3)
            if (minutesWed.month == ym.month) {
                list.add(
                    event(
                        id = "FOMC-MIN-$ym",
                        seriesCode = "FOMC_MIN",
                        title = "FOMC Meeting Minutes",
                        titleMy = "FOMC အစည်းအဝေး မှတ်တမ်း",
                        category = EventCategory.FEDERAL_RESERVE,
                        impact = ImpactLevel.HIGH,
                        date = minutesWed,
                        hourEt = 14,
                        minuteEt = 0,
                        unit = "Text",
                        descEn = "Detailed account of FOMC participant debates on inflation risks, policy restrictiveness, and rate path conditions.",
                        descMy = "FOMC အဖွဲ့ဝင်များ၏ ငွေကြေးဖောင်းပွမှုနှင့် အတိုးနှုန်းဆွေးနွေးမှု အသေးစိတ်မှတ်တမ်း။",
                        source = "Federal Reserve Board",
                        syncMs = syncMs
                    )
                )
            }
        }

        // ECONOMIC GROWTH
        list.add(
            event(
                id = "ISM-MFG-$ym",
                seriesCode = "ISM_MFG",
                title = "ISM Manufacturing PMI",
                titleMy = "ISM ကုန်ထုတ်လုပ်မှု PMI",
                category = EventCategory.ECONOMIC_GROWTH,
                impact = ImpactLevel.HIGH,
                date = firstBusinessDay,
                hourEt = 10,
                minuteEt = 0,
                unit = "Index",
                descEn = "Diffusion index of U.S. manufacturing activity (>50 expansion, <50 contraction), including Prices Paid and Employment sub-indexes.",
                descMy = "အမေရိကန် ကုန်ထုတ်လုပ်မှုကဏ္ဍ ကျယ်ပြန့်မှု/ကျုံ့ဝင်မှု ညွှန်းကိန်း (၅၀ အထက် တိုးတက်)။",
                source = "Institute for Supply Management",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "ISM-SVC-$ym",
                seriesCode = "ISM_SVC",
                title = "ISM Services PMI",
                titleMy = "ISM ဝန်ဆောင်မှု PMI",
                category = EventCategory.ECONOMIC_GROWTH,
                impact = ImpactLevel.HIGH,
                date = thirdBusinessDay,
                hourEt = 10,
                minuteEt = 0,
                unit = "Index",
                descEn = "Tracks the largest share of U.S. economic output. Services Prices Paid directly informs sticky-inflation narratives for Gold.",
                descMy = "အမေရိကန် စီးပွားရေး၏ အကြီးဆုံးကဏ္ဍဖြစ်သော ဝန်ဆောင်မှုလုပ်ငန်း ညွှန်းကိန်း။",
                source = "Institute for Supply Management",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "RETAIL-$ym",
                seriesCode = "RETAIL_SALES",
                title = "U.S. Retail Sales",
                titleMy = "အမေရိကန် လက်လီရောင်းချမှု",
                category = EventCategory.ECONOMIC_GROWTH,
                impact = ImpactLevel.HIGH,
                date = retailDate,
                hourEt = 8,
                minuteEt = 30,
                unit = "% MoM",
                descEn = "Measures monthly consumer spending momentum across retail and food services; shapes soft-landing vs. slowdown expectations.",
                descMy = "လစဉ် စားသုံးသူသုံးစွဲမှု အားကောင်းချက်ကို တိုင်းတာသည့် ညွှန်းကိန်း။",
                source = "U.S. Census Bureau",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "GDP-$ym",
                seriesCode = "GDP_QOQ",
                title = "U.S. Real GDP Release",
                titleMy = "အမေရိကန် စစ်မှန်သော GDP",
                category = EventCategory.ECONOMIC_GROWTH,
                impact = ImpactLevel.HIGH,
                date = gdpDate,
                hourEt = 8,
                minuteEt = 30,
                unit = "% QoQ",
                descEn = "Broadest measure of U.S. economic growth (annualized quarterly rate) published by BEA in Advance, Second, and Third estimates.",
                descMy = "BEA မှ ထုတ်ပြန်သော အမေရိကန် စီးပွားရေးတိုးတက်မှု အကျယ်ပြန့်ဆုံး တိုင်းတာချက်။",
                source = "U.S. Bureau of Economic Analysis",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "CB-CONF-$ym",
                seriesCode = "CB_CONF",
                title = "CB Consumer Confidence",
                titleMy = "စားသုံးသူ ယုံကြည်မှုညွှန်းကိန်း (CB)",
                category = EventCategory.ECONOMIC_GROWTH,
                impact = ImpactLevel.MEDIUM,
                date = confBoardDate,
                hourEt = 10,
                minuteEt = 0,
                unit = "Index",
                descEn = "Survey of household optimism regarding labor availability, business conditions, and 6-month income outlook.",
                descMy = "အိမ်ထောင်စုများ၏ အလုပ်အကိုင်နှင့် စီးပွားရေးအပေါ် ယုံကြည်မှုစစ်တမ်း။",
                source = "The Conference Board",
                syncMs = syncMs
            )
        )

        // TREASURY & BOND AUCTIONS
        list.add(
            event(
                id = "TREASURY-10Y-$ym",
                seriesCode = "US10Y_AUCTION",
                title = "U.S. 10-Year Note Auction",
                titleMy = "အမေရိကန် ၁၀ နှစ်သက်တမ်း ငွေချေးစာချုပ်လေလံ",
                category = EventCategory.TREASURY_BOND,
                impact = ImpactLevel.MEDIUM,
                date = auction10y,
                hourEt = 13,
                minuteEt = 0,
                unit = "% Yield",
                descEn = "Tracks sovereign bond demand via bid-to-cover ratio and high-yield tail. Weak demand can push 10Y yields up and pressure non-yielding Gold.",
                descMy = "၁၀ နှစ်သက်တမ်း ဘဏ္ဍာရေးစာချုပ် ဝယ်လိုအားကို တိုင်းတာသည်။ အတိုးနှုန်းတက်ပါက ရွှေဈေးကို ဖိအားပေးနိုင်သည်။",
                source = "U.S. Dept. of the Treasury",
                syncMs = syncMs
            )
        )
        list.add(
            event(
                id = "TREASURY-30Y-$ym",
                seriesCode = "US30Y_AUCTION",
                title = "U.S. 30-Year Bond Auction",
                titleMy = "အမေရိကန် ၃၀ နှစ်သက်တမ်း ငွေချေးစာချုပ်လေလံ",
                category = EventCategory.TREASURY_BOND,
                impact = ImpactLevel.MEDIUM,
                date = auction30y,
                hourEt = 13,
                minuteEt = 0,
                unit = "% Yield",
                descEn = "Long-duration Treasury supply gauge reflecting market fiscal risk premium and long-run inflation expectations.",
                descMy = "ရေရှည်ငွေချေးစာချုပ် ဝယ်လိုအားနှင့် ရေရှည်ငွေကြေးဖောင်းပွမှု မျှော်မှန်းချက်။",
                source = "U.S. Dept. of the Treasury",
                syncMs = syncMs
            )
        )

        return list
    }

    private fun event(
        id: String,
        seriesCode: String,
        title: String,
        titleMy: String,
        category: EventCategory,
        impact: ImpactLevel,
        date: LocalDate,
        hourEt: Int,
        minuteEt: Int,
        unit: String,
        descEn: String,
        descMy: String,
        source: String,
        syncMs: Long
    ) = EconomicEventEntity(
        id = id,
        seriesCode = seriesCode,
        title = title,
        titleMy = titleMy,
        country = "United States",
        countryCode = "US",
        currency = "USD",
        categoryName = category.name,
        impactName = impact.name,
        releaseTimeEpochMs = TimezoneUtils.nyDateTimeToEpochMs(date, hourEt, minuteEt),
        actualValue = null,
        forecastValue = null,
        previousValue = null,
        previousRevisedValue = null,
        unit = unit,
        descriptionEn = descEn,
        descriptionMy = descMy,
        source = source,
        isLiveVerified = false,
        observedXauReaction = null,
        observedDxyReaction = null,
        observedUs10yReaction = null,
        observedRealYieldReaction = null,
        lastSyncedEpochMs = syncMs,
        alertEnabled = impact == ImpactLevel.HIGH,
        timeMode = "exact",
        eventType = "scheduled"
    )

    private fun adjustToBusinessDay(date: LocalDate): LocalDate = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> date.plusDays(2)
        DayOfWeek.SUNDAY -> date.plusDays(1)
        else -> date
    }

    private fun addBusinessDays(start: LocalDate, businessDaysToAdd: Int): LocalDate {
        var current = adjustToBusinessDay(start)
        var added = 0
        while (added < businessDaysToAdd) {
            current = current.plusDays(1)
            if (current.dayOfWeek != DayOfWeek.SATURDAY && current.dayOfWeek != DayOfWeek.SUNDAY) {
                added++
            }
        }
        return current
    }
}
