package com.example.domain.intelligence

import com.example.core.time.TimezoneUtils
import com.example.domain.model.DailyMarketBar
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactLevel
import com.example.domain.model.NewsImpactRecord
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/**
 * Deterministic macroeconomic impact pairing & bilingual explanation engine.
 * Pairs released economic events with real daily Gold (XAUUSD) and Dollar Index (DXY)
 * session bars and produces transparent, objective EN + MY cause-and-effect explanations.
 *
 * Strictly analytical: never fabricates prices and never issues Buy/Sell recommendations.
 */
object NewsImpactReasonEngine {

    private val DXY_WEIGHT_NOTE_EN = mapOf(
        "EUR" to "EUR makes up ~57.6% of the DXY basket",
        "JPY" to "JPY makes up ~13.6% of the DXY basket",
        "GBP" to "GBP makes up ~11.9% of the DXY basket",
        "CAD" to "CAD makes up ~9.1% of the DXY basket",
        "CHF" to "CHF makes up ~3.6% of the DXY basket"
    )

    private val DXY_WEIGHT_NOTE_MY = mapOf(
        "EUR" to "EUR သည် DXY ခြင်းတောင်း၏ ~57.6% ပါဝင်သောကြောင့်",
        "JPY" to "JPY သည် DXY ခြင်းတောင်း၏ ~13.6% ပါဝင်သောကြောင့်",
        "GBP" to "GBP သည် DXY ခြင်းတောင်း၏ ~11.9% ပါဝင်သောကြောင့်",
        "CAD" to "CAD သည် DXY ခြင်းတောင်း၏ ~9.1% ပါဝင်သောကြောင့်",
        "CHF" to "CHF သည် DXY ခြင်းတောင်း၏ ~3.6% ပါဝင်သောကြောင့်"
    )

    fun buildRecords(
        events: List<EconomicEvent>,
        dailyBars: List<DailyMarketBar>,
        nowEpochMs: Long = System.currentTimeMillis(),
        lookbackDays: Long = 366L
    ): List<NewsImpactRecord> {
        val cutoffMs = nowEpochMs - lookbackDays * 86_400_000L
        val xauByDate = dailyBars
            .filter { it.symbol == "XAUUSD" }
            .associateBy { LocalDate.parse(it.dateIso) }
        val dxyByDate = dailyBars
            .filter { it.symbol == "DXY" }
            .associateBy { LocalDate.parse(it.dateIso) }

        val candidateEvents = events.filter { ev ->
            ev.releaseTimeEpochMs in cutoffMs..nowEpochMs &&
                ev.impact != ImpactLevel.HOLIDAY &&
                (ev.impact == ImpactLevel.HIGH || ev.impact == ImpactLevel.MEDIUM)
        }.sortedByDescending { it.releaseTimeEpochMs }

        if (candidateEvents.isEmpty()) return emptyList()

        // Group by New York trading session date to accurately identify co-driving releases
        val bySessionDate = candidateEvents.groupBy { ev ->
            Instant.ofEpochMilli(ev.releaseTimeEpochMs).atZone(TimezoneUtils.NEW_YORK).toLocalDate()
        }

        return candidateEvents.map { ev ->
            val evSessionDate = Instant.ofEpochMilli(ev.releaseTimeEpochMs)
                .atZone(TimezoneUtils.NEW_YORK)
                .toLocalDate()

            val (xauBar, xauExact) = findNearestSessionBar(evSessionDate, xauByDate)
            val (dxyBar, dxyExact) = findNearestSessionBar(evSessionDate, dxyByDate)
            val sessionDateIso = xauBar?.dateIso ?: dxyBar?.dateIso ?: evSessionDate.toString()

            val peers = bySessionDate[evSessionDate].orEmpty()
                .filter { it.id != ev.id && (it.impact == ImpactLevel.HIGH || ev.impact == ImpactLevel.MEDIUM) }
                .sortedByDescending { it.impact.rank }
            val coDriverTitles = peers.map { "${it.currency} ${it.title}" }

            buildSingleRecord(
                event = ev,
                sessionDateIso = sessionDateIso,
                xauBar = xauBar,
                dxyBar = dxyBar,
                matchedOnExactDay = xauExact || dxyExact,
                coDriverTitles = coDriverTitles
            )
        }
    }

    fun buildForEvent(
        event: EconomicEvent,
        allEvents: List<EconomicEvent>,
        dailyBars: List<DailyMarketBar>
    ): NewsImpactRecord {
        val xauByDate = dailyBars.filter { it.symbol == "XAUUSD" }.associateBy { LocalDate.parse(it.dateIso) }
        val dxyByDate = dailyBars.filter { it.symbol == "DXY" }.associateBy { LocalDate.parse(it.dateIso) }
        val evSessionDate = Instant.ofEpochMilli(event.releaseTimeEpochMs)
            .atZone(TimezoneUtils.NEW_YORK)
            .toLocalDate()
        val (xauBar, xauExact) = findNearestSessionBar(evSessionDate, xauByDate)
        val (dxyBar, dxyExact) = findNearestSessionBar(evSessionDate, dxyByDate)
        val peers = allEvents.filter { other ->
            other.id != event.id &&
                other.impact != ImpactLevel.HOLIDAY &&
                Instant.ofEpochMilli(other.releaseTimeEpochMs).atZone(TimezoneUtils.NEW_YORK).toLocalDate() == evSessionDate
        }.sortedByDescending { it.impact.rank }
            .map { "${it.currency} ${it.title}" }

        return buildSingleRecord(
            event = event,
            sessionDateIso = xauBar?.dateIso ?: dxyBar?.dateIso ?: evSessionDate.toString(),
            xauBar = xauBar,
            dxyBar = dxyBar,
            matchedOnExactDay = xauExact || dxyExact,
            coDriverTitles = peers
        )
    }

    private fun buildSingleRecord(
        event: EconomicEvent,
        sessionDateIso: String,
        xauBar: DailyMarketBar?,
        dxyBar: DailyMarketBar?,
        matchedOnExactDay: Boolean,
        coDriverTitles: List<String>
    ): NewsImpactRecord {
        val actNum = parseNumber(event.actualValue)
        val fcstNum = parseNumber(event.forecastValue)
        val prevNum = parseNumber(event.previousValue)
        val isInverted = isInvertedIndicator(event.title)

        val delta = when {
            actNum != null && fcstNum != null -> actNum - fcstNum
            actNum != null && prevNum != null -> actNum - prevNum
            else -> null
        }
        val usingForecast = actNum != null && fcstNum != null

        val surprise = classifySurprise(event, delta, usingForecast, isInverted)
        val reasonEn = buildReasonEn(event, surprise, xauBar, dxyBar, coDriverTitles, usingForecast, isInverted)
        val reasonMy = buildReasonMy(event, surprise, xauBar, dxyBar, coDriverTitles, usingForecast, isInverted)

        return NewsImpactRecord(
            event = event,
            sessionDateIso = sessionDateIso,
            xauBar = xauBar,
            dxyBar = dxyBar,
            matchedOnExactDay = matchedOnExactDay,
            coDriverCount = coDriverTitles.size,
            coDriverTitles = coDriverTitles.take(4),
            surpriseTag = surprise.tag,
            surpriseIsHotOrBeat = surprise.isUsdBullish,
            reasonEn = reasonEn,
            reasonMy = reasonMy
        )
    }

    private fun findNearestSessionBar(
        releaseDate: LocalDate,
        barsByDate: Map<LocalDate, DailyMarketBar>
    ): Pair<DailyMarketBar?, Boolean> {
        barsByDate[releaseDate]?.let { return it to true }
        // Weekend / holiday releases spill into the next trading session (up to +4 days)
        for (offset in 1..4) {
            barsByDate[releaseDate.plusDays(offset.toLong())]?.let { return it to false }
        }
        return null to false
    }

    private data class SurpriseClassification(
        val tag: String?,
        val basisEn: String,
        val basisMy: String,
        val isUsdBullish: Boolean?, // true = hawkish/stronger USD bias, false = dovish/weaker USD bias, null = inline/unknown
        val isInline: Boolean
    )

    private fun classifySurprise(
        event: EconomicEvent,
        delta: Double?,
        usingForecast: Boolean,
        isInverted: Boolean
    ): SurpriseClassification {
        if (delta == null) {
            return SurpriseClassification(
                tag = null,
                basisEn = "no numeric surprise available",
                basisMy = "ကိန်းဂဏန်း နှိုင်းယှဉ်ချက် မရရှိသေးပါ",
                isUsdBullish = null,
                isInline = false
            )
        }
        val tol = if (abs(delta) < 1.0) 0.01 else 0.05
        if (abs(delta) <= tol) {
            return SurpriseClassification(
                tag = "INLINE",
                basisEn = if (usingForecast) "matched forecast" else "unchanged vs prior",
                basisMy = if (usingForecast) "ခန့်မှန်းချက်နှင့် တူညီ" else "ယခင်တန်ဖိုးနှင့် မပြောင်းလဲ",
                isUsdBullish = null,
                isInline = true
            )
        }

        val unitSuffix = when {
            event.actualValue?.contains("%") == true -> "%"
            event.actualValue?.endsWith("K", ignoreCase = true) == true -> "K"
            event.actualValue?.endsWith("M", ignoreCase = true) == true -> "M"
            event.actualValue?.endsWith("B", ignoreCase = true) == true -> "B"
            else -> ""
        }
        val signedDelta = formatSigned(delta) + unitSuffix

        val higherIsUsdBullish = !isInverted
        val usdBullish = if (delta > 0) higherIsUsdBullish else !higherIsUsdBullish

        val tagPrefix = when (event.category) {
            EventCategory.INFLATION -> if (delta > 0) "HOT" else "COOL"
            else -> if (delta > 0) {
                if (isInverted) "WEAK" else "BEAT"
            } else {
                if (isInverted) "STRONG" else "MISS"
            }
        }
        val tag = "$tagPrefix $signedDelta"
        val cmpEn = if (usingForecast) {
            if (delta > 0) "above forecast ($signedDelta)" else "below forecast ($signedDelta)"
        } else {
            if (delta > 0) "above prior ($signedDelta)" else "below prior ($signedDelta)"
        }
        val cmpMy = if (usingForecast) {
            if (delta > 0) "ခန့်မှန်းချက်ထက် $signedDelta ပိုမြင့်" else "ခန့်မှန်းချက်ထက် $signedDelta ပိုနိမ့်"
        } else {
            if (delta > 0) "ယခင်လထက် $signedDelta ပိုမြင့်" else "ယခင်လထက် $signedDelta ပိုနိမ့်"
        }
        return SurpriseClassification(
            tag = tag,
            basisEn = cmpEn,
            basisMy = cmpMy,
            isUsdBullish = usdBullish,
            isInline = false
        )
    }

    private fun buildReasonEn(
        event: EconomicEvent,
        surprise: SurpriseClassification,
        xauBar: DailyMarketBar?,
        dxyBar: DailyMarketBar?,
        coDriverTitles: List<String>,
        usingForecast: Boolean,
        isInverted: Boolean
    ): String {
        val parts = mutableListOf<String>()
        val xauChg = xauBar?.dailyChange
        val xauPct = xauBar?.dailyChangePct
        val dxyChg = dxyBar?.dailyChange
        val dxyPct = dxyBar?.dailyChangePct

        // Sentence 1: Print fact
        val act = event.actualValue ?: "pending"
        val refLabel = if (usingForecast) "vs ${event.forecastValue} fcst" else event.previousValue?.let { "vs $it prev" }.orEmpty()
        if (surprise.tag != null) {
            parts.add("${event.currency} ${event.title} printed $act ($refLabel, ${surprise.basisEn}).")
        } else {
            parts.add("${event.currency} ${event.title} released on session day.")
        }

        // Sentence 2: Actual Gold & DXY move + macro transmission reason
        val moveSummary = buildMoveSummaryEn(xauChg, xauPct, dxyChg, dxyPct)
        val goldDir = xauChg?.let { if (it > 0.5) 1 else if (it < -0.5) -1 else 0 }
        val dxyDir = dxyChg?.let { if (it > 0.05) 1 else if (it < -0.05) -1 else 0 }

        val driverReason = when {
            event.currency == "USD" -> usdTransmissionEn(event, surprise, goldDir, dxyDir, isInverted)
            else -> fxBasketTransmissionEn(event, surprise, goldDir, dxyDir)
        }
        if (moveSummary.isNotBlank()) {
            parts.add("$moveSummary $driverReason")
        } else {
            parts.add(driverReason)
        }

        // Sentence 3: Co-driver transparency
        if (coDriverTitles.isNotEmpty()) {
            val shown = coDriverTitles.take(2).joinToString(", ")
            val more = if (coDriverTitles.size > 2) " +${coDriverTitles.size - 2} more" else ""
            parts.add("Same-day co-drivers: $shown$more.")
        }
        return parts.joinToString(" ")
    }

    private fun usdTransmissionEn(
        event: EconomicEvent,
        surprise: SurpriseClassification,
        goldDir: Int?,
        dxyDir: Int?,
        isInverted: Boolean
    ): String {
        val usdBias = surprise.isUsdBullish
        return when {
            usdBias == true && goldDir == -1 && dxyDir == 1 ->
                when (event.category) {
                    EventCategory.INFLATION ->
                        "Hotter US inflation lifted hawkish Fed & real-yield expectations, boosting DXY and pressuring non-yielding Gold lower."
                    EventCategory.EMPLOYMENT ->
                        if (isInverted) "Tighter labor data kept Fed rate-cut pricing cautious, lifting DXY and weighing on Gold."
                        else "Stronger US jobs/wages reinforced Fed rate-hold expectations, lifting DXY and pushing Gold down."
                    EventCategory.FEDERAL_RESERVE ->
                        "Hawkish Fed tone pushed yields and DXY higher, increasing opportunity cost and pressuring Gold."
                    else ->
                        "Stronger US macro data supported USD/yields and pushed Gold lower on the session."
                }
            usdBias == false && goldDir == 1 && dxyDir == -1 ->
                when (event.category) {
                    EventCategory.INFLATION ->
                        "Cooler US inflation boosted Fed rate-cut odds, softening DXY and real yields to lift Gold."
                    EventCategory.EMPLOYMENT ->
                        if (isInverted) "Softer labor conditions raised Fed easing expectations, pulling DXY lower and supporting Gold."
                        else "Weaker US labor data cooled rate-hike/hold risk, weakening DXY and driving Gold higher."
                    EventCategory.FEDERAL_RESERVE ->
                        "Dovish Fed signaling lowered yield expectations and DXY, fueling a rally in Gold."
                    else ->
                        "Softer US economic momentum weighed on DXY and helped lift Gold."
                }
            usdBias == true && goldDir == 1 ->
                "Despite USD-supportive data, Gold finished higher — indicating inflation-hedge demand, safe-haven flows, or positioning outweighed headline yield pressure."
            usdBias == false && goldDir == -1 ->
                "Despite softer headline data, Gold ended lower — profit-taking, revised prior figures, or offsetting macro flows dominated the close."
            surprise.isInline && goldDir != null ->
                "In-line reading kept surprise muted; session moves were likely led by sub-components, revisions, or broader yield/risk flows."
            else ->
                when (event.category) {
                    EventCategory.INFLATION -> "Inflation releases typically drive Gold inversely via TIPS real yields and DXY."
                    EventCategory.EMPLOYMENT -> "Labor data drives Fed rate-path expectations, affecting both DXY and Gold."
                    EventCategory.FEDERAL_RESERVE -> "Markets reprice terminal rates and liquidity expectations around Fed events."
                    else -> "Tracks US growth momentum and its impact on USD and Treasury yields."
                }
        }
    }

    private fun fxBasketTransmissionEn(
        event: EconomicEvent,
        surprise: SurpriseClassification,
        goldDir: Int?,
        dxyDir: Int?
    ): String {
        val weight = DXY_WEIGHT_NOTE_EN[event.currency]
        val base = when {
            weight != null && surprise.isUsdBullish == true && dxyDir == -1 ->
                "Stronger ${event.currency} data lifted the currency against USD ($weight), pulling DXY down"
            weight != null && surprise.isUsdBullish == false && dxyDir == 1 ->
                "Weaker ${event.currency} data weighed on the currency ($weight), pushing DXY higher"
            weight != null ->
                "$weight, so surprises spill directly into DXY"
            else ->
                "${event.currency} macro news affects global risk sentiment and USD flows"
        }
        val goldTail = when (goldDir) {
            1 -> " and helping Gold climb."
            -1 -> " while Gold finished lower."
            else -> "."
        }
        return if (base.endsWith("down") || base.endsWith("higher")) "$base$goldTail" else "$base."
    }

    private fun buildReasonMy(
        event: EconomicEvent,
        surprise: SurpriseClassification,
        xauBar: DailyMarketBar?,
        dxyBar: DailyMarketBar?,
        coDriverTitles: List<String>,
        usingForecast: Boolean,
        isInverted: Boolean
    ): String {
        val parts = mutableListOf<String>()
        val xauChg = xauBar?.dailyChange
        val xauPct = xauBar?.dailyChangePct
        val dxyChg = dxyBar?.dailyChange
        val dxyPct = dxyBar?.dailyChangePct

        val act = event.actualValue ?: "မထွက်သေး"
        val refLabel = if (usingForecast) "ခန့်မှန်း ${event.forecastValue}" else event.previousValue?.let { "ယခင် $it" }.orEmpty()
        if (surprise.tag != null) {
            parts.add("${event.currency} ${event.title} သည် $act ထွက်ရှိခဲ့ပြီး ($refLabel ထက် ${surprise.basisMy})။")
        } else {
            parts.add("${event.currency} ${event.title} သတင်းထွက်ရှိသည့်နေ့ဖြစ်သည်။")
        }

        val moveMy = buildMoveSummaryMy(xauChg, xauPct, dxyChg, dxyPct)
        val goldDir = xauChg?.let { if (it > 0.5) 1 else if (it < -0.5) -1 else 0 }
        val dxyDir = dxyChg?.let { if (it > 0.05) 1 else if (it < -0.05) -1 else 0 }

        val reason = if (event.currency == "USD") {
            usdTransmissionMy(event, surprise, goldDir, dxyDir, isInverted)
        } else {
            fxBasketTransmissionMy(event, surprise, goldDir, dxyDir)
        }
        if (moveMy.isNotBlank()) {
            parts.add("$moveMy $reason")
        } else {
            parts.add(reason)
        }

        if (coDriverTitles.isNotEmpty()) {
            val shown = coDriverTitles.take(2).joinToString(", ")
            val more = if (coDriverTitles.size > 2) " +${coDriverTitles.size - 2} ခု" else ""
            parts.add("(တစ်ရက်တည်း အတူထွက်သော သတင်းများ: $shown$more)")
        }
        return parts.joinToString(" ")
    }

    private fun usdTransmissionMy(
        event: EconomicEvent,
        surprise: SurpriseClassification,
        goldDir: Int?,
        dxyDir: Int?,
        isInverted: Boolean
    ): String {
        val usdBias = surprise.isUsdBullish
        return when {
            usdBias == true && goldDir == -1 && dxyDir == 1 ->
                when (event.category) {
                    EventCategory.INFLATION ->
                        "အမေရိကန် ငွေကြေးဖောင်းပွမှု ပူပြင်းလာသဖြင့် Fed အတိုးနှုန်းတင်းမာမည့် မျှော်လင့်ချက်ကြောင့် DXY မြင့်တက်ပြီး ရွှေဈေး ဖိအားကျဆင်းခဲ့သည်။"
                    EventCategory.EMPLOYMENT ->
                        if (isInverted) "အလုပ်အကိုင်ဈေးကွက် တောင့်တင်းနေသေးသဖြင့် Fed အတိုးလျှော့ချိန် နောက်ကျနိုင်၍ DXY တက်ပြီး ရွှေဈေး ကျဆင်းခဲ့သည်။"
                        else "အလုပ်အကိုင်/လုပ်ခလစာ အားကောင်းသဖြင့် USD ခိုင်မာလာကာ ရွှေဈေး ပြန်လည်ကျဆင်းခဲ့သည်။"
                    EventCategory.FEDERAL_RESERVE ->
                        "Fed ၏ တင်းမာသော (Hawkish) သဘောထားကြောင့် Yield နှင့် DXY တက်လာပြီး ရွှေကိုင်ထားရန် စရိတ်မြင့်တက်၍ ရွှေဈေး ကျဆင်းခဲ့သည်။"
                    else ->
                        "အမေရိကန် စီးပွားရေးကိန်းဂဏန်း အားကောင်းသဖြင့် DXY မြင့်တက်ပြီး ရွှေဈေး ကျဆင်းခဲ့သည်။"
                }
            usdBias == false && goldDir == 1 && dxyDir == -1 ->
                when (event.category) {
                    EventCategory.INFLATION ->
                        "ငွေကြေးဖောင်းပွမှု အေးလာသဖြင့် Fed အတိုးနှုန်းလျှော့နိုင်ချေ မြင့်တက်လာပြီး DXY ကျဆင်းကာ ရွှေဈေး တက်ခဲ့သည်။"
                    EventCategory.EMPLOYMENT ->
                        if (isInverted) "အလုပ်အကိုင်ဈေးကွက် အားနည်းလာသဖြင့် Fed အတိုးလျှော့ရန် ဖိအားများလာကာ DXY ကျပြီး ရွှေဈေး မြင့်တက်ခဲ့သည်။"
                        else "အလုပ်အကိုင်ကိန်းဂဏန်း အားနည်းသဖြင့် USD ကျဆင်းလာပြီး ရွှေဈေး တက်ခဲ့သည်။"
                    EventCategory.FEDERAL_RESERVE ->
                        "Fed ၏ ပျော့ပျောင်းသော (Dovish) သဘောထားကြောင့် DXY နှင့် အတိုးနှုန်း မျှော်လင့်ချက် ကျဆင်းပြီး ရွှေဈေး မြင့်တက်ခဲ့သည်။"
                    else ->
                        "အမေရိကန် စီးပွားရေးအရှိန် လျော့ကျသဖြင့် DXY အားနည်းပြီး ရွှေဈေး မြင့်တက်ခဲ့သည်။"
                }
            usdBias == true && goldDir == 1 ->
                "USD အားကောင်းစေမည့် သတင်းဖြစ်သော်လည်း ငွေဖောင်းပွမှုကာကွယ်ဝယ်လိုအား (Inflation hedge) သို့မဟုတ် Safe-haven စီးဆင်းမှုများကြောင့် ရွှေဈေး ဆက်တက်ခဲ့သည်။"
            usdBias == false && goldDir == -1 ->
                "သတင်းအားနည်းသော်လည်း အမြတ်ယူရောင်းချမှု (Profit-taking)၊ ယခင်လပြင်ဆင်ချက်များ သို့မဟုတ် အခြားသတင်းသက်ရောက်မှုများကြောင့် ရွှေဈေး ကျဆင်းခဲ့သည်။"
            surprise.isInline && goldDir != null ->
                "ခန့်မှန်းချက်နှင့် တူညီသဖြင့် အတွင်းပိုင်းကိန်းဂဏန်းခွဲများနှင့် ဈေးကွက် Yield စီးဆင်းမှုအပေါ် မူတည်၍ လှုပ်ရှားခဲ့သည်။"
            else ->
                when (event.category) {
                    EventCategory.INFLATION -> "ငွေဖောင်းပွမှုသတင်းသည် Real Yield နှင့် DXY မှတစ်ဆင့် ရွှေဈေးကို ပြောင်းပြန်သက်ရောက်လေ့ရှိသည်။"
                    EventCategory.EMPLOYMENT -> "အလုပ်အကိုင်ဒေတာသည် Fed အတိုးနှုန်းလမ်းကြောင်းကို ပြောင်းလဲစေပြီး DXY နှင့် ရွှေဈေးကို လှုပ်ခတ်စေသည်။"
                    EventCategory.FEDERAL_RESERVE -> "Fed ဆုံးဖြတ်ချက်နှင့် မိန့်ခွန်းများသည် အတိုးနှုန်းမျှော်လင့်ချက်မှတစ်ဆင့် ရွှေဈေးကို အဓိက ဦးဆောင်သည်။"
                    else -> "အမေရိကန် စီးပွားရေးတိုးတက်မှုမှတစ်ဆင့် DXY နှင့် Treasury Yield ကို သက်ရောက်သည်။"
                }
        }
    }

    private fun fxBasketTransmissionMy(
        event: EconomicEvent,
        surprise: SurpriseClassification,
        goldDir: Int?,
        dxyDir: Int?
    ): String {
        val weight = DXY_WEIGHT_NOTE_MY[event.currency]
        val base = when {
            weight != null && surprise.isUsdBullish == true && dxyDir == -1 ->
                "$weight ${event.currency} အားကောင်းလာခြင်းက DXY ကို ကျဆင်းစေခဲ့"
            weight != null && surprise.isUsdBullish == false && dxyDir == 1 ->
                "$weight ${event.currency} အားနည်းလာခြင်းက DXY ကို မြင့်တက်စေခဲ့"
            weight != null ->
                "$weight DXY အပေါ် တိုက်ရိုက်သက်ရောက်မှု ရှိသည်"
            else ->
                "${event.currency} သတင်းသည် ကမ္ဘာ့ဈေးကွက်စိတ်ဓာတ်နှင့် USD စီးဆင်းမှုကို သက်ရောက်သည်"
        }
        val tail = when (goldDir) {
            1 -> " ပြီး ရွှေဈေး တက်ခဲ့သည်။"
            -1 -> " ပြီး ရွှေဈေး ကျခဲ့သည်။"
            else -> "။"
        }
        return if (base.endsWith("စေခဲ့")) "$base$tail" else "$base။"
    }

    private fun buildMoveSummaryEn(xauChg: Double?, xauPct: Double?, dxyChg: Double?, dxyPct: Double?): String {
        val bits = mutableListOf<String>()
        if (xauChg != null) {
            val word = if (xauChg >= 0) "rose" else "fell"
            val pct = xauPct?.let { String.format(Locale.US, " (%+.2f%%)", it) }.orEmpty()
            bits.add(String.format(Locale.US, "Gold %s $%.2f%s", word, abs(xauChg), pct))
        }
        if (dxyChg != null) {
            val word = if (dxyChg >= 0) "rose" else "fell"
            val pct = dxyPct?.let { String.format(Locale.US, " (%+.2f%%)", it) }.orEmpty()
            bits.add(String.format(Locale.US, "DXY %s %.2f%s", word, abs(dxyChg), pct))
        }
        return if (bits.isEmpty()) "" else "Session reaction: ${bits.joinToString(" & ")}."
    }

    private fun buildMoveSummaryMy(xauChg: Double?, xauPct: Double?, dxyChg: Double?, dxyPct: Double?): String {
        val bits = mutableListOf<String>()
        if (xauChg != null) {
            val word = if (xauChg >= 0) "တက်" else "ကျ"
            val pct = xauPct?.let { String.format(Locale.US, " (%+.2f%%)", it) }.orEmpty()
            bits.add(String.format(Locale.US, "ရွှေ $%.2f%s %s", abs(xauChg), pct, word))
        }
        if (dxyChg != null) {
            val word = if (dxyChg >= 0) "တက်" else "ကျ"
            val pct = dxyPct?.let { String.format(Locale.US, " (%+.2f%%)", it) }.orEmpty()
            bits.add(String.format(Locale.US, "DXY %.2f%s %s", abs(dxyChg), pct, word))
        }
        return if (bits.isEmpty()) "" else "ထိုနေ့ဈေးကွက်တွင် ${bits.joinToString("၊ ")}ခဲ့သည်။"
    }

    internal fun isInvertedIndicator(title: String): Boolean {
        val lower = title.lowercase(Locale.US)
        return lower.contains("unemployment") ||
            lower.contains("jobless") ||
            lower.contains("initial claims") ||
            lower.contains("continuing claims") ||
            lower.contains("claimant")
    }

    private fun formatSigned(value: Double): String {
        val absVal = abs(value)
        val sign = if (value >= 0) "+" else "-"
        return when {
            absVal >= 100.0 -> String.format(Locale.US, "%s%.0f", sign, absVal)
            absVal >= 10.0 -> String.format(Locale.US, "%s%.1f", sign, absVal)
            else -> String.format(Locale.US, "%s%.2f", sign, absVal).trimEnd('0').trimEnd('.')
        }
    }

    private fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        return raw.replace(",", "")
            .replace("%", "")
            .replace("$", "")
            .replace("K", "", ignoreCase = true)
            .replace("M", "", ignoreCase = true)
            .replace("B", "", ignoreCase = true)
            .replace("T", "", ignoreCase = true)
            .trim()
            .toDoubleOrNull()
    }
}
