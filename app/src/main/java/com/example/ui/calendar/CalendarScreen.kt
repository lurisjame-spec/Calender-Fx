package com.example.ui.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTimezone
import com.example.domain.model.CalendarViewMode
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactLevel
import com.example.ui.CalendarFilterState
import com.example.ui.components.ImpactFolderBadge
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalNoticeBanner
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.ImpactHigh
import com.example.ui.theme.ImpactHoliday
import com.example.ui.theme.ImpactLow
import com.example.ui.theme.ImpactMedium
import com.example.ui.theme.JetBrainsMonoFamily
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val RANGE_DAY_FMT = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
private val RANGE_SHORT_FMT = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val RANGE_MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
private val DAY_HEADER_FMT = DateTimeFormatter.ofPattern("EEE MMM d", Locale.US)

@Composable
fun CalendarScreen(
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    events: List<EconomicEvent>,
    filter: CalendarFilterState,
    isSyncing: Boolean,
    isOffline: Boolean,
    syncStatusNote: String?,
    lastFullSyncMs: Long?,
    nowEpochMs: Long,
    onViewModeChange: (CalendarViewMode) -> Unit,
    onShiftPeriod: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleCurrency: (String) -> Unit,
    onSetCurrencies: (Set<String>) -> Unit,
    onToggleImpact: (ImpactLevel) -> Unit,
    onSetImpacts: (Set<ImpactLevel>) -> Unit,
    onCategoryChange: (EventCategory?) -> Unit,
    onResetFilters: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onEventClick: (EconomicEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearch by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val todayLocal = remember(timezone, nowEpochMs / 60_000L) {
        TimezoneUtils.toLocalDate(nowEpochMs, timezone)
    }

    val availableCurrencies = remember(events) {
        events.map { it.currency }.distinct().sorted()
    }

    val weekStart = remember(filter.anchorDate) {
        filter.anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    }
    val weekEnd = remember(weekStart) { weekStart.plusDays(6) }

    val periodLabel = remember(filter.viewMode, filter.anchorDate, weekStart, weekEnd) {
        when (filter.viewMode) {
            CalendarViewMode.DAILY -> RANGE_DAY_FMT.format(filter.anchorDate)
            CalendarViewMode.WEEKLY -> "${RANGE_SHORT_FMT.format(weekStart)} – ${RANGE_SHORT_FMT.format(weekEnd)}, ${weekEnd.year}"
            CalendarViewMode.MONTHLY -> RANGE_MONTH_FMT.format(filter.anchorDate)
            CalendarViewMode.ALL -> "All Loaded Events"
        }
    }

    val filteredEvents = remember(events, filter, timezone, weekStart, weekEnd) {
        events.filter { ev ->
            val evDate = TimezoneUtils.toLocalDate(ev.releaseTimeEpochMs, timezone)
            val inRange = when (filter.viewMode) {
                CalendarViewMode.DAILY -> evDate == filter.anchorDate
                CalendarViewMode.WEEKLY -> !evDate.isBefore(weekStart) && !evDate.isAfter(weekEnd)
                CalendarViewMode.MONTHLY -> evDate.year == filter.anchorDate.year && evDate.month == filter.anchorDate.month
                CalendarViewMode.ALL -> true
            }
            val matchesCurrency = filter.selectedCurrencies.isEmpty() || ev.currency in filter.selectedCurrencies
            val matchesImpact = filter.selectedImpacts.isEmpty() || ev.impact in filter.selectedImpacts
            val matchesCat = filter.selectedCategory == null || ev.category == filter.selectedCategory
            val q = filter.searchQuery.trim()
            val matchesSearch = q.isEmpty() ||
                ev.title.contains(q, ignoreCase = true) ||
                ev.titleMy.contains(q, ignoreCase = true) ||
                ev.currency.contains(q, ignoreCase = true) ||
                ev.country.contains(q, ignoreCase = true) ||
                ev.source.contains(q, ignoreCase = true)
            inRange && matchesCurrency && matchesImpact && matchesCat && matchesSearch
        }
    }

    val nextUpEvent = remember(filteredEvents, nowEpochMs / 15_000L) {
        filteredEvents.firstOrNull {
            it.releaseTimeEpochMs > nowEpochMs && it.timeMode == "exact" && it.impact != ImpactLevel.HOLIDAY
        } ?: filteredEvents.firstOrNull { it.releaseTimeEpochMs > nowEpochMs }
    }

    val groupedByDate: Map<LocalDate, List<EconomicEvent>> = remember(filteredEvents, timezone) {
        filteredEvents.groupBy { TimezoneUtils.toLocalDate(it.releaseTimeEpochMs, timezone) }
    }

    val activeFilterCount = (if (filter.selectedCurrencies.isNotEmpty()) 1 else 0) +
        (if (filter.selectedImpacts.isNotEmpty()) 1 else 0) +
        (if (filter.selectedCategory != null) 1 else 0)

    val liveCount = remember(events) { events.count { it.isLiveVerified } }
    val furthestMonthLabel = remember(events, timezone) {
        events.maxOfOrNull { it.releaseTimeEpochMs }?.let { maxMs ->
            RANGE_MONTH_FMT.format(TimezoneUtils.toLocalDate(maxMs, timezone))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. Compact Top Toolbar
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
                        text = "FX CALENDAR",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 1.2.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isOffline) AurumTheme.colors.mixedBg else if (liveCount > 0) AurumTheme.colors.liveBg else AurumTheme.colors.neutralBg
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .background(
                                        when {
                                            isOffline -> AurumTheme.colors.mixed
                                            liveCount > 0 -> AurumTheme.colors.live
                                            else -> AurumTheme.colors.neutral
                                        },
                                        CircleShape
                                    )
                            )
                            Text(
                                text = when {
                                    isSyncing -> "SYNC"
                                    isOffline -> "CACHED"
                                    liveCount > 0 -> "LIVE $liveCount"
                                    else -> "SCHEDULE"
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isOffline -> AurumTheme.colors.mixed
                                    liveCount > 0 -> AurumTheme.colors.live
                                    else -> AurumTheme.colors.neutral
                                }
                            )
                        }
                    }
                }
                Text(
                    text = "${TimezoneUtils.zoneShortLabel(timezone)} ${TimezoneUtils.formatTime(nowEpochMs, timezone)} · ${filteredEvents.size} events",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = AurumTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = { showSearch = !showSearch },
                modifier = Modifier.testTag("calendar_search_toggle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search events",
                    tint = if (showSearch || filter.searchQuery.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { showFilterSheet = true },
                modifier = Modifier.testTag("calendar_filter_button")
            ) {
                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text("$activeFilterCount", fontSize = 9.sp, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = "Filters",
                        tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onSyncClick,
                enabled = !isSyncing,
                modifier = Modifier.testTag("calendar_sync_button")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = strings.syncNow,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("calendar_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.navSettings,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Slim live sync progress indicator when navigating months or refreshing
        if (isSyncing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        }

        // Optional Offline Banner
        if (isOffline) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                TerminalNoticeBanner(
                    text = strings.offlineBanner,
                    accent = AurumTheme.colors.mixed,
                    background = AurumTheme.colors.mixedBg
                )
            }
        }

        // 2. Date Period Navigation Strip (< Dec 13 – Dec 19, 2026 > Today)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onShiftPeriod(-1) },
                enabled = filter.viewMode != CalendarViewMode.ALL,
                modifier = Modifier.testTag("calendar_prev_period")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous period",
                    tint = if (filter.viewMode != CalendarViewMode.ALL) MaterialTheme.colorScheme.onSurface else AurumTheme.colors.textMuted
                )
            }
            Text(
                text = periodLabel,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onShiftPeriod(1) },
                enabled = filter.viewMode != CalendarViewMode.ALL,
                modifier = Modifier.testTag("calendar_next_period")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next period",
                    tint = if (filter.viewMode != CalendarViewMode.ALL) MaterialTheme.colorScheme.onSurface else AurumTheme.colors.textMuted
                )
            }
            TextButton(
                onClick = onJumpToday,
                modifier = Modifier.testTag("calendar_today_button")
            ) {
                Text(
                    text = "TODAY",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 3. View Mode Segmented Strip (Day | Week | Month | All)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CalendarViewMode.entries.forEach { mode ->
                val selected = filter.viewMode == mode
                val label = when (mode) {
                    CalendarViewMode.DAILY -> strings.daily
                    CalendarViewMode.WEEKLY -> strings.weekly
                    CalendarViewMode.MONTHLY -> strings.monthly
                    CalendarViewMode.ALL -> "All"
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable { onViewModeChange(mode) }
                        .testTag("calendar_mode_${mode.name.lowercase()}"),
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        0.9.dp,
                        if (selected) MaterialTheme.colorScheme.primary else AurumTheme.colors.borderSubtle
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 4. Collapsible Search Box
        AnimatedVisibility(visible = showSearch || filter.searchQuery.isNotEmpty()) {
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search CPI, NFP, ECB, BOE, USD, EUR…", style = MaterialTheme.typography.bodySmall) },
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
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("calendar_search_input")
            )
        }

        // 5. Quick Impact + Currency Filter Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ImpactLevel.entries.forEach { impact ->
                val isSelected = impact in filter.selectedImpacts
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleImpact(impact) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(impactColorOf(impact), CircleShape)
                        )
                    },
                    label = {
                        Text(
                            text = impact.labelEn,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    },
                    colors = compactChipColors(),
                    modifier = Modifier.testTag("quick_impact_${impact.name.lowercase()}")
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(AurumTheme.colors.borderSubtle)
            )
            MAJOR_FX_CURRENCIES.forEach { cur ->
                val isSelected = cur in filter.selectedCurrencies
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleCurrency(cur) },
                    label = {
                        Text(
                            text = cur,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    },
                    colors = compactChipColors(),
                    modifier = Modifier.testTag("quick_currency_${cur.lowercase()}")
                )
            }
            if (activeFilterCount > 0) {
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier.testTag("calendar_reset_filters_button")
                ) {
                    Text(strings.clearFilters, fontSize = 11.sp)
                }
            }
        }

        // 6. Up Next Countdown Strip (Forex Factory style)
        if (nextUpEvent != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 6.dp)
                    .clickable { onEventClick(nextUpEvent) }
                    .testTag("calendar_next_up_banner"),
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "NEXT",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = nextUpEvent.currency,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ImpactFolderBadge(impact = nextUpEvent.impact)
                    Text(
                        text = nextUpEvent.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = TimezoneUtils.formatCountdown(nextUpEvent.releaseTimeEpochMs, nowEpochMs),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }

        // 7. Sticky Forex Factory Table Column Header
        HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("TIME", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AurumTheme.colors.textMuted, modifier = Modifier.width(44.dp))
            Text("CUR", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AurumTheme.colors.textMuted, modifier = Modifier.width(34.dp))
            Text("IMP", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AurumTheme.colors.textMuted, textAlign = TextAlign.Center, modifier = Modifier.width(22.dp))
            Text("EVENT", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AurumTheme.colors.textMuted, modifier = Modifier.weight(1f).padding(start = 6.dp))
            Text("ACT", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
            Text("FCST", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
            Text("PREV", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
        }
        HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 1.dp)

        // 8. Full-Data Calendar Rows Grouped by Day
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (groupedByDate.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(16.dp)) {
                        TerminalCard {
                            Text(
                                text = strings.noUpcomingEvents,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AurumTheme.colors.textMuted
                            )
                            if (activeFilterCount > 0 || filter.searchQuery.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(onClick = onResetFilters) {
                                    Text("Reset Filters")
                                }
                            } else if (syncStatusNote != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = syncStatusNote,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = AurumTheme.colors.textMuted
                                )
                            }
                        }
                    }
                }
            } else {
                groupedByDate.forEach { (date, dayEvents) ->
                    item(key = "day_header_$date") {
                        val isToday = date == todayLocal
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = DAY_HEADER_FMT.format(date).uppercase(Locale.US),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (isToday) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "TODAY",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${dayEvents.size}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = AurumTheme.colors.textMuted
                            )
                        }
                        HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 0.75.dp)
                    }

                    items(dayEvents, key = { it.id }) { event ->
                        ForexFactoryEventRow(
                            event = event,
                            language = language,
                            timezone = timezone,
                            nowEpochMs = nowEpochMs,
                            isNextUp = event.id == nextUpEvent?.id,
                            onClick = { onEventClick(event) }
                        )
                        HorizontalDivider(
                            color = AurumTheme.colors.borderSubtle.copy(alpha = 0.65f),
                            thickness = 0.5.dp
                        )
                    }
                }

                item(key = "calendar_footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Last updated: ${TimezoneUtils.formatRelativeAge(lastFullSyncMs, nowEpochMs)} · Times in ${TimezoneUtils.zoneShortLabel(timezone)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = AurumTheme.colors.textMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Green = Actual > Forecast · Red = Actual < Forecast · * = Prior revised · EST = Agency schedule",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = AurumTheme.colors.textMuted,
                            textAlign = TextAlign.Center
                        )
                        if (furthestMonthLabel != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Upcoming schedule loaded through $furthestMonthLabel",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        CalendarFilterSheet(
            filter = filter,
            availableCurrencies = availableCurrencies,
            language = language,
            onToggleCurrency = onToggleCurrency,
            onSetCurrencies = onSetCurrencies,
            onToggleImpact = onToggleImpact,
            onSetImpacts = onSetImpacts,
            onSelectCategory = onCategoryChange,
            onReset = onResetFilters,
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun ForexFactoryEventRow(
    event: EconomicEvent,
    language: AppLanguage,
    timezone: AppTimezone,
    nowEpochMs: Long,
    isNextUp: Boolean,
    onClick: () -> Unit
) {
    val isPast = event.releaseTimeEpochMs <= nowEpochMs && event.timeMode == "exact"
    val timeText = when (event.timeMode) {
        "tentative" -> "Tent."
        "date", "notime" -> "All Day"
        else -> TimezoneUtils.formatTime(event.releaseTimeEpochMs, timezone)
    }
    val actualColor = evaluateActualColor(event)
    val rowBg = when {
        isNextUp -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        event.impact == ImpactLevel.HOLIDAY -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.background
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(rowBg)
            .then(
                if (isNextUp) {
                    Modifier.border(
                        BorderStroke(0.dp, Color.Transparent)
                    )
                } else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("calendar_row_${event.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // TIME
        Row(
            modifier = Modifier.width(44.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isNextUp) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(18.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(1.dp))
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = timeText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = if (timeText == "All Day" || timeText == "Tent.") 9.sp else 11.sp,
                fontWeight = if (isNextUp) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isNextUp -> MaterialTheme.colorScheme.primary
                    isPast -> AurumTheme.colors.textMuted
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1
            )
        }

        // CUR
        Row(
            modifier = Modifier.width(34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(currencyAccentColor(event.currency), CircleShape)
            )
            Text(
                text = event.currency,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        // IMP (Forex Factory colored folder)
        Box(
            modifier = Modifier.width(22.dp),
            contentAlignment = Alignment.Center
        ) {
            ImpactFolderBadge(impact = event.impact)
        }

        // EVENT TITLE
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (language == AppLanguage.MYANMAR && event.titleMy.isNotBlank()) event.titleMy else event.title,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                fontWeight = if (event.impact == ImpactLevel.HIGH) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    event.impact == ImpactLevel.HOLIDAY -> AurumTheme.colors.textMuted
                    isPast && event.actualValue == null -> AurumTheme.colors.textMuted
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!event.isLiveVerified && event.releaseTimeEpochMs > nowEpochMs) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "EST",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        color = AurumTheme.colors.mixed
                    )
                }
            }
            if (event.alertEnabled && event.releaseTimeEpochMs > nowEpochMs) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = "Alert active",
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        // ACTUAL
        Text(
            text = event.actualValue ?: "—",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = actualColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(46.dp)
        )

        // FORECAST
        Text(
            text = event.forecastValue ?: "—",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            color = AurumTheme.colors.textMuted,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(46.dp)
        )

        // PREVIOUS (asterisk if revised previous exists)
        Text(
            text = event.previousValue?.let { prev ->
                if (event.previousRevisedValue != null) "$prev*" else prev
            } ?: "—",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(46.dp)
        )
    }
}

@Composable
private fun evaluateActualColor(event: EconomicEvent): Color {
    val actNum = parseMetricNumber(event.actualValue) ?: return AurumTheme.colors.textMuted
    val baseNum = parseMetricNumber(event.forecastValue)
        ?: return AurumTheme.colors.live
    return when {
        actNum > baseNum -> AurumTheme.colors.bullish
        actNum < baseNum -> AurumTheme.colors.bearish
        else -> MaterialTheme.colorScheme.onSurface
    }
}

internal fun parseMetricNumber(raw: String?): Double? {
    if (raw.isNullOrBlank()) return null
    val cleaned = raw
        .replace(",", "")
        .replace("%", "")
        .replace("$", "")
        .replace("K", "", ignoreCase = true)
        .replace("M", "", ignoreCase = true)
        .replace("B", "", ignoreCase = true)
        .replace("T", "", ignoreCase = true)
        .trim()
    return cleaned.toDoubleOrNull()
}

private fun impactColorOf(impact: ImpactLevel): Color = when (impact) {
    ImpactLevel.HIGH -> ImpactHigh
    ImpactLevel.MEDIUM -> ImpactMedium
    ImpactLevel.LOW -> ImpactLow
    ImpactLevel.HOLIDAY -> ImpactHoliday
}

@Composable
internal fun currencyAccentColor(currency: String): Color = when (currency.uppercase(Locale.US)) {
    "USD" -> AurumTheme.colors.live
    "EUR" -> Color(0xFF3B82F6)
    "GBP" -> Color(0xFFA855F7)
    "JPY" -> Color(0xFFEF4444)
    "AUD" -> Color(0xFF10B981)
    "NZD" -> Color(0xFF06B6D4)
    "CAD" -> Color(0xFFF97316)
    "CHF" -> Color(0xFFEC4899)
    "CNY" -> Color(0xFFEAB308)
    else -> AurumTheme.colors.neutral
}

@Composable
private fun compactChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
