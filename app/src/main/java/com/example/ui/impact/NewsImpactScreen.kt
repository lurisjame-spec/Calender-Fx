package com.example.ui.impact

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTimezone
import com.example.domain.model.DailyMarketBar
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactDirectionFilter
import com.example.domain.model.ImpactLevel
import com.example.domain.model.ImpactSortMode
import com.example.domain.model.NewsImpactRecord
import com.example.ui.NewsImpactFilterState
import com.example.ui.calendar.currencyAccentColor
import com.example.ui.calendar.parseMetricNumber
import com.example.ui.components.ImpactFolderBadge
import com.example.ui.components.SectionLabel
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalNoticeBanner
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val MONTH_LABEL_FMT = DateTimeFormatter.ofPattern("MMM yy", Locale.US)

@Composable
fun NewsImpactScreen(
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    records: List<NewsImpactRecord>,
    dailyBars: List<DailyMarketBar>,
    filter: NewsImpactFilterState,
    isSyncingFullYear: Boolean,
    syncStatusMessage: String?,
    isOffline: Boolean,
    onMonthChange: (String?) -> Unit,
    onDirectionChange: (ImpactDirectionFilter) -> Unit,
    onCategoryChange: (EventCategory?) -> Unit,
    onSortChange: (ImpactSortMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onResetFilters: () -> Unit,
    onSyncFullYear: () -> Unit,
    onOpenSettings: () -> Unit,
    onEventClick: (EconomicEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val isMy = language == AppLanguage.MYANMAR
    var showSearch by remember { mutableStateOf(false) }
    var chartMode by remember { mutableIntStateOf(0) } // 0=Both, 1=XAU, 2=DXY

    val xauBars = remember(dailyBars) {
        dailyBars.filter { it.symbol == "XAUUSD" }.sortedBy { it.dateIso }
    }
    val dxyBars = remember(dailyBars) {
        dailyBars.filter { it.symbol == "DXY" }.sortedBy { it.dateIso }
    }

    // Automatically trigger full-year sync once if history hasn't been pulled yet & online
    var autoTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val monthSpan = records.map { it.sessionDateIso.take(7) }.distinct().size
        if (!autoTriggered && !isOffline && !isSyncingFullYear && (xauBars.size < 20 || monthSpan < 3)) {
            autoTriggered = true
            onSyncFullYear()
        }
    }

    val monthCounts = remember(records) {
        records.groupingBy { it.sessionDateIso.take(7) }
            .eachCount()
            .entries
            .sortedByDescending { it.key }
    }

    val filtered = remember(records, filter) {
        val q = filter.searchQuery.trim()
        val list = records.filter { rec ->
            val matchMonth = filter.selectedMonthKey == null || rec.sessionDateIso.startsWith(filter.selectedMonthKey)
            val matchCat = filter.selectedCategory == null || rec.event.category == filter.selectedCategory
            val matchDir = when (filter.directionFilter) {
                ImpactDirectionFilter.ALL -> true
                ImpactDirectionFilter.GOLD_UP -> (rec.xauBar?.dailyChange ?: 0.0) > 0.0
                ImpactDirectionFilter.GOLD_DOWN -> (rec.xauBar?.dailyChange ?: 0.0) < 0.0
                ImpactDirectionFilter.DXY_UP -> (rec.dxyBar?.dailyChange ?: 0.0) > 0.0
                ImpactDirectionFilter.DXY_DOWN -> (rec.dxyBar?.dailyChange ?: 0.0) < 0.0
                ImpactDirectionFilter.USD_HIGH -> rec.event.currency == "USD" && rec.event.impact == ImpactLevel.HIGH
            }
            val matchSearch = q.isEmpty() ||
                rec.event.title.contains(q, ignoreCase = true) ||
                rec.event.currency.contains(q, ignoreCase = true) ||
                rec.reasonEn.contains(q, ignoreCase = true) ||
                rec.reasonMy.contains(q, ignoreCase = true)
            matchMonth && matchCat && matchDir && matchSearch
        }
        when (filter.sortMode) {
            ImpactSortMode.NEWEST -> list.sortedByDescending { it.event.releaseTimeEpochMs }
            ImpactSortMode.BIGGEST_GOLD_MOVE -> list.sortedByDescending { it.absGoldChangePct }
            ImpactSortMode.BIGGEST_DXY_MOVE -> list.sortedByDescending { it.absDxyChangePct }
        }
    }

    // KPI summaries computed across the active filtered scope
    val maxGoldUp = remember(filtered) {
        filtered.filter { (it.xauBar?.dailyChange ?: 0.0) > 0.0 }
            .maxByOrNull { it.xauBar?.dailyChangePct ?: 0.0 }
    }
    val maxGoldDown = remember(filtered) {
        filtered.filter { (it.xauBar?.dailyChange ?: 0.0) < 0.0 }
            .minByOrNull { it.xauBar?.dailyChangePct ?: 0.0 }
    }

    val hasActiveFilter = filter.selectedMonthKey != null ||
        filter.directionFilter != ImpactDirectionFilter.ALL ||
        filter.selectedCategory != null ||
        filter.searchQuery.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. Compact Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isMy) "၁ နှစ်စာ သတင်းသက်ရောက်မှု" else "1Y NEWS IMPACT",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (xauBars.isNotEmpty()) AurumTheme.colors.liveBg else AurumTheme.colors.neutralBg)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (xauBars.isNotEmpty()) "${xauBars.size}D" else "NO BARS",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (xauBars.isNotEmpty()) AurumTheme.colors.live else AurumTheme.colors.neutral
                        )
                    }
                }
                Text(
                    text = if (isMy) {
                        "Gold & DXY (${filtered.size} သတင်း) · နေ့စဉ် session ပြောင်းလဲမှု"
                    } else {
                        "Gold & DXY (${filtered.size} events) · Daily session moves"
                    },
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = AurumTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = { showSearch = !showSearch },
                modifier = Modifier.testTag("impact_search_toggle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search impacts",
                    tint = if (showSearch || filter.searchQuery.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onSyncFullYear,
                enabled = !isSyncingFullYear,
                modifier = Modifier.testTag("impact_sync_1y_button")
            ) {
                if (isSyncingFullYear) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sync 1 year impact history",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("impact_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.navSettings,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(visible = isSyncingFullYear) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                if (!syncStatusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = syncStatusMessage,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSearch || filter.searchQuery.isNotEmpty()) {
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        if (isMy) "CPI, NFP, FOMC, Powell ရှာရန်…" else "Search CPI, NFP, FOMC, Gold drop…",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = AurumTheme.colors.borderSubtle,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("impact_search_input")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isOffline) {
                item(key = "offline_banner") {
                    TerminalNoticeBanner(
                        text = strings.offlineBanner,
                        accent = AurumTheme.colors.mixed,
                        background = AurumTheme.colors.mixedBg
                    )
                }
            }

            // Prompt banner if 1-year data hasn't been loaded yet
            if ((xauBars.isEmpty() || monthCounts.size < 3) && !isSyncingFullYear) {
                item(key = "sync_cta") {
                    TerminalCard(
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ) {
                        Text(
                            text = if (isMy) {
                                "တစ်နှစ်လုံးစာ သတင်းများနှင့် Gold / DXY အတက်အကျကို ဒေါင်းလုဒ်လုပ်ရန်"
                            } else {
                                "Download Full 1-Year News & Gold/DXY History"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isMy) {
                                "Biquote Calendar (၁၂ လ) နှင့် Stooq / Yahoo Finance နေ့စဉ် XAUUSD, DXY ဒေတာများကို တိုက်ရိုက်ချိတ်ဆက်ယူပါမည်။"
                            } else {
                                "Fetches 4 quarterly calendar windows (Biquote) plus real 1Y daily XAUUSD & DXY closes (Stooq / Yahoo Finance)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onSyncFullYear,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("impact_download_1y_cta")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isMy) "၁ နှစ်စာ ဒေတာအပြည့် ယူမည်" else "Load Full 1Y Impact Data")
                        }
                    }
                }
            }

            // 2. 1-Year Summary KPI Strip
            item(key = "kpi_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImpactKpiTile(
                        label = if (isMy) "စုစုပေါင်း" else "EVENTS",
                        value = "${filtered.size}",
                        sub = if (filter.selectedMonthKey == null) "1Y Window" else formatMonthKey(filter.selectedMonthKey),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(0.85f)
                    )
                    ImpactKpiTile(
                        label = if (isMy) "အများဆုံးတက်" else "MAX GOLD ↑",
                        value = maxGoldUp?.xauBar?.dailyChange?.let { String.format(Locale.US, "+$%.0f", it) } ?: "—",
                        sub = maxGoldUp?.let { "${it.sessionDateIso.takeLast(5)} ${it.event.title.take(10)}" } ?: "N/A",
                        accent = AurumTheme.colors.bullish,
                        modifier = Modifier
                            .weight(1.1f)
                            .clickable(enabled = maxGoldUp != null) { maxGoldUp?.let { onEventClick(it.event) } }
                    )
                    ImpactKpiTile(
                        label = if (isMy) "အများဆုံးကျ" else "MAX GOLD ↓",
                        value = maxGoldDown?.xauBar?.dailyChange?.let { String.format(Locale.US, "-$%.0f", abs(it)) } ?: "—",
                        sub = maxGoldDown?.let { "${it.sessionDateIso.takeLast(5)} ${it.event.title.take(10)}" } ?: "N/A",
                        accent = AurumTheme.colors.bearish,
                        modifier = Modifier
                            .weight(1.1f)
                            .clickable(enabled = maxGoldDown != null) { maxGoldDown?.let { onEventClick(it.event) } }
                    )
                }
            }

            // 3. 1-Year Gold vs DXY Dual Line Chart
            if (xauBars.size >= 5 || dxyBars.size >= 5) {
                item(key = "dual_chart") {
                    OneYearGoldDxyChartCard(
                        xauBars = xauBars,
                        dxyBars = dxyBars,
                        chartMode = chartMode,
                        onChartModeChange = { chartMode = it },
                        isMy = isMy
                    )
                }
            }

            // 4. Month Filter Strip (Full Year broken down month by month)
            if (monthCounts.isNotEmpty()) {
                item(key = "month_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = filter.selectedMonthKey == null,
                            onClick = { onMonthChange(null) },
                            label = {
                                Text(
                                    text = if (isMy) "၁ နှစ်လုံး (${records.size})" else "All 1Y (${records.size})",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            },
                            colors = impactChipColors(),
                            modifier = Modifier.testTag("impact_month_all")
                        )
                        monthCounts.forEach { (ymKey, cnt) ->
                            FilterChip(
                                selected = filter.selectedMonthKey == ymKey,
                                onClick = { onMonthChange(ymKey) },
                                label = {
                                    Text(
                                        text = "${formatMonthKey(ymKey)} ($cnt)",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                },
                                colors = impactChipColors(),
                                modifier = Modifier.testTag("impact_month_$ymKey")
                            )
                        }
                    }
                }
            }

            // 5. Direction + Sort Filter Strip
            item(key = "direction_sort_chips") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dirOptions = listOf(
                            ImpactDirectionFilter.ALL to (if (isMy) "အားလုံး" else "All"),
                            ImpactDirectionFilter.USD_HIGH to "USD High",
                            ImpactDirectionFilter.GOLD_UP to (if (isMy) "Gold တက် ↑" else "Gold ↑"),
                            ImpactDirectionFilter.GOLD_DOWN to (if (isMy) "Gold ကျ ↓" else "Gold ↓"),
                            ImpactDirectionFilter.DXY_UP to (if (isMy) "DXY တက် ↑" else "DXY ↑"),
                            ImpactDirectionFilter.DXY_DOWN to (if (isMy) "DXY ကျ ↓" else "DXY ↓")
                        )
                        dirOptions.forEach { (dir, label) ->
                            FilterChip(
                                selected = filter.directionFilter == dir,
                                onClick = { onDirectionChange(dir) },
                                label = { Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, maxLines = 1) },
                                colors = impactChipColors(),
                                modifier = Modifier.testTag("impact_dir_${dir.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sortOptions = listOf(
                            ImpactSortMode.NEWEST to (if (isMy) "နောက်ဆုံး" else "Newest"),
                            ImpactSortMode.BIGGEST_GOLD_MOVE to (if (isMy) "Gold အကြီးဆုံး" else "Top Gold Move"),
                            ImpactSortMode.BIGGEST_DXY_MOVE to (if (isMy) "DXY အကြီးဆုံး" else "Top DXY Move")
                        )
                        sortOptions.forEach { (mode, label) ->
                            FilterChip(
                                selected = filter.sortMode == mode,
                                onClick = { onSortChange(mode) },
                                label = { Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("impact_sort_${mode.name.lowercase()}")
                            )
                        }
                        if (hasActiveFilter) {
                            TextButton(onClick = onResetFilters) {
                                Text(strings.clearFilters, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            // 6. Transparency Disclaimer Note
            item(key = "methodology_note") {
                Text(
                    text = if (isMy) {
                        "မှတ်ချက် — Gold နှင့် DXY အတက်အကျသည် ထိုသတင်းထွက်သည့် နေ့စဉ် session (close-to-close) ပြောင်းလဲမှုဖြစ်ပြီး တစ်ရက်တည်း သတင်းများစွာထွက်ပါက ပူးတွဲသက်ရောက်မှုကို ဖော်ပြထားပါသည်။"
                    } else {
                        "Note: Gold & DXY moves reflect verified release-day session changes (close-to-close). Co-driving releases on the same trading day are listed explicitly."
                    },
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = AurumTheme.colors.textMuted,
                    lineHeight = 13.sp,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }

            // 7. Impact Event Cards
            if (filtered.isEmpty()) {
                item(key = "empty_impacts") {
                    TerminalCard {
                        Text(
                            text = if (isMy) {
                                "ရွေးချယ်ထားသော စစ်ထုတ်မှုနှင့် ကိုက်ညီသော သတင်းမရှိသေးပါ။ ညာဘက်အပေါ် Refresh ကို နှိပ်၍ ၁ နှစ်စာ ဒေတာ ရယူပါ။"
                            } else {
                                "No released high/medium-impact events match these filters yet. Tap Refresh above to download 1-year data."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                }
            } else {
                items(filtered, key = { it.event.id }) { record ->
                    NewsImpactEventCard(
                        record = record,
                        isMy = isMy,
                        timezone = timezone,
                        onClick = { onEventClick(record.event) }
                    )
                }
            }

            item(key = "impact_footer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ImpactKpiTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, AurumTheme.colors.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = AurumTheme.colors.textMuted,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = sub,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.sp,
                color = AurumTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OneYearGoldDxyChartCard(
    xauBars: List<DailyMarketBar>,
    dxyBars: List<DailyMarketBar>,
    chartMode: Int,
    onChartModeChange: (Int) -> Unit,
    isMy: Boolean
) {
    val goldColor = MaterialTheme.colorScheme.primary
    val dxyColor = AurumTheme.colors.live
    val gridColor = AurumTheme.colors.borderSubtle

    val latestXau = xauBars.lastOrNull()
    val latestDxy = dxyBars.lastOrNull()
    val xauMin = xauBars.minOfOrNull { it.low }
    val xauMax = xauBars.maxOfOrNull { it.high }
    val dxyMin = dxyBars.minOfOrNull { it.low }
    val dxyMax = dxyBars.maxOfOrNull { it.high }

    TerminalCard {
        SectionLabel(
            title = if (isMy) "၁ နှစ်စာ GOLD vs DXY လမ်းကြောင်း" else "1Y GOLD vs DXY TREND",
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0 to "BOTH", 1 to "XAU", 2 to "DXY").forEach { (idx, lbl) ->
                        val active = chartMode == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                                .border(
                                    0.75.dp,
                                    if (active) MaterialTheme.colorScheme.primary else AurumTheme.colors.borderSubtle,
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable { onChartModeChange(idx) }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = lbl,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.primary else AurumTheme.colors.textMuted
                            )
                        }
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (chartMode != 2 && latestXau != null) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(7.dp).background(goldColor, CircleShape))
                        Text("XAUUSD", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted)
                    }
                    Text(
                        text = String.format(Locale.US, "$%.2f", latestXau.close),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = goldColor
                    )
                    if (xauMin != null && xauMax != null) {
                        Text(
                            text = String.format(Locale.US, "1Y: $%.0f–$%.0f", xauMin, xauMax),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                }
            }
            if (chartMode != 1 && latestDxy != null) {
                Column(horizontalAlignment = if (chartMode == 0) Alignment.End else Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(7.dp).background(dxyColor, CircleShape))
                        Text("DXY", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted)
                    }
                    Text(
                        text = String.format(Locale.US, "%.2f", latestDxy.close),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = dxyColor
                    )
                    if (dxyMin != null && dxyMax != null) {
                        Text(
                            text = String.format(Locale.US, "1Y: %.1f–%.1f", dxyMin, dxyMax),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            val w = size.width
            val h = size.height
            val padTop = 8f
            val padBot = 10f
            val chartH = (h - padTop - padBot).coerceAtLeast(1f)

            // Horizontal hairline grid
            for (g in 0..3) {
                val y = padTop + chartH * (g / 3f)
                drawLine(color = gridColor.copy(alpha = 0.45f), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
            }

            fun drawSeries(bars: List<DailyMarketBar>, color: Color, fillArea: Boolean) {
                if (bars.size < 2) return
                val minVal = bars.minOf { it.close }
                val maxVal = bars.maxOf { it.close }
                val span = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
                val path = Path()
                bars.forEachIndexed { idx, bar ->
                    val x = (idx.toFloat() / (bars.size - 1).toFloat()) * w
                    val norm = ((bar.close - minVal) / span).toFloat()
                    val y = padTop + chartH * (1f - norm)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                if (fillArea) {
                    val fillPath = Path().apply {
                        addPath(path)
                        lineTo(w, h - padBot)
                        lineTo(0f, h - padBot)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.22f), Color.Transparent),
                            startY = padTop,
                            endY = h
                        )
                    )
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
            }

            if (chartMode == 0 || chartMode == 2) {
                drawSeries(dxyBars, dxyColor, fillArea = chartMode == 2)
            }
            if (chartMode == 0 || chartMode == 1) {
                drawSeries(xauBars, goldColor, fillArea = true)
            }
        }

        val srcLine = listOfNotNull(latestXau?.source, latestDxy?.source).distinct().joinToString(" · ")
        if (srcLine.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = srcLine,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 8.sp,
                color = AurumTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NewsImpactEventCard(
    record: NewsImpactRecord,
    isMy: Boolean,
    timezone: AppTimezone,
    onClick: () -> Unit
) {
    val ev = record.event
    val actNum = parseMetricNumber(ev.actualValue)
    val fcstNum = parseMetricNumber(ev.forecastValue)
    val actualColor = when {
        actNum == null -> AurumTheme.colors.textMuted
        fcstNum == null -> AurumTheme.colors.live
        actNum > fcstNum -> AurumTheme.colors.bullish
        actNum < fcstNum -> AurumTheme.colors.bearish
        else -> MaterialTheme.colorScheme.onSurface
    }

    TerminalCard(
        onClick = onClick,
        modifier = Modifier.testTag("impact_card_${ev.id}")
    ) {
        // Row 1: Date + Currency + Impact Folder + Co-driver pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = record.sessionDateIso,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = TimezoneUtils.formatTime(ev.releaseTimeEpochMs, timezone),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = AurumTheme.colors.textMuted
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(currencyAccentColor(ev.currency), CircleShape)
                )
                Text(
                    text = ev.currency,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ImpactFolderBadge(impact = ev.impact)
            }

            if (record.surpriseTag != null) {
                val (fg, bg) = when (record.surpriseIsHotOrBeat) {
                    true -> AurumTheme.colors.bearish to AurumTheme.colors.bearishBg
                    false -> AurumTheme.colors.bullish to AurumTheme.colors.bullishBg
                    null -> AurumTheme.colors.neutral to AurumTheme.colors.neutralBg
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(bg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = record.surpriseTag,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        // Row 2: Event Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (isMy && ev.titleMy.isNotBlank()) ev.titleMy else ev.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (record.coDriverCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "+${record.coDriverCount}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = AurumTheme.colors.textMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        // Row 3: Actual / Forecast / Previous compact bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricInline("ACT", ev.actualValue ?: "—", actualColor)
            MetricInline("FCST", ev.forecastValue ?: "—", MaterialTheme.colorScheme.onSurfaceVariant)
            MetricInline("PREV", ev.previousValue ?: "—", AurumTheme.colors.textMuted)
        }

        Spacer(modifier = Modifier.height(8.dp))
        // Row 4: Gold & DXY Reaction Side-by-Side Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReactionPillTile(
                assetLabel = "GOLD (XAUUSD)",
                changeText = record.xauBar?.dailyChange?.let {
                    String.format(Locale.US, "%s$%.2f", if (it >= 0) "+" else "-", abs(it))
                } ?: "N/A",
                pctText = record.xauBar?.dailyChangePct?.let {
                    String.format(Locale.US, "%+.2f%%", it)
                },
                rangeText = record.xauBar?.let {
                    String.format(Locale.US, "Rng $%.1f", it.intradayRange)
                },
                isPositive = record.xauBar?.dailyChange?.let { it >= 0.0 },
                modifier = Modifier.weight(1f)
            )
            ReactionPillTile(
                assetLabel = "DOLLAR INDEX (DXY)",
                changeText = record.dxyBar?.dailyChange?.let {
                    String.format(Locale.US, "%+.2f", it)
                } ?: "N/A",
                pctText = record.dxyBar?.dailyChangePct?.let {
                    String.format(Locale.US, "%+.2f%%", it)
                },
                rangeText = record.dxyBar?.let {
                    String.format(Locale.US, "Rng %.2f", it.intradayRange)
                },
                isPositive = record.dxyBar?.dailyChange?.let { it >= 0.0 },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = AurumTheme.colors.borderSubtle.copy(alpha = 0.7f), thickness = 0.5.dp)
        Spacer(modifier = Modifier.height(6.dp))

        // Row 5: Cause & Reason Explanation
        Text(
            text = if (isMy) "အကြောင်းအရင်း" else "REASON",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (isMy) record.reasonMy else record.reasonEn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun MetricInline(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = AurumTheme.colors.textMuted
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun ReactionPillTile(
    assetLabel: String,
    changeText: String,
    pctText: String?,
    rangeText: String?,
    isPositive: Boolean?,
    modifier: Modifier = Modifier
) {
    val fg = when (isPositive) {
        true -> AurumTheme.colors.bullish
        false -> AurumTheme.colors.bearish
        null -> AurumTheme.colors.textMuted
    }
    val bg = when (isPositive) {
        true -> AurumTheme.colors.bullishBg
        false -> AurumTheme.colors.bearishBg
        null -> MaterialTheme.colorScheme.surfaceContainer
    }
    val icon = when (isPositive) {
        true -> Icons.AutoMirrored.Rounded.TrendingUp
        false -> Icons.AutoMirrored.Rounded.TrendingDown
        null -> null
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(0.6.dp, fg.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
            Text(
                text = assetLabel,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = AurumTheme.colors.textMuted,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = changeText,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = pctText ?: "—",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = fg.copy(alpha = 0.9f),
                    maxLines = 1
                )
                if (rangeText != null) {
                    Text(
                        text = rangeText,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 8.sp,
                        color = AurumTheme.colors.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun formatMonthKey(ymKey: String): String {
    return try {
        val ym = YearMonth.parse(ymKey)
        MONTH_LABEL_FMT.format(ym)
    } catch (_: Exception) {
        ymKey
    }
}

@Composable
private fun impactChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
