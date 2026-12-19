package com.example.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.domain.intelligence.MacroSurpriseDetector
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTimezone
import com.example.domain.model.CalendarViewMode
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactLevel
import com.example.ui.CalendarFilterState
import com.example.ui.components.ImpactBars
import com.example.ui.components.SurpriseBadge
import com.example.ui.components.TerminalCard
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.time.LocalDate

@Composable
fun CalendarScreen(
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    surpriseThresholdPct: Double,
    events: List<EconomicEvent>,
    filter: CalendarFilterState,
    nowEpochMs: Long,
    onViewModeChange: (CalendarViewMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (EventCategory?) -> Unit,
    onImpactChange: (ImpactLevel?) -> Unit,
    onResetFilters: () -> Unit,
    onEventClick: (EconomicEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayLocal = remember(timezone, nowEpochMs / 60_000L) {
        TimezoneUtils.toLocalDate(nowEpochMs, timezone)
    }

    val filteredEvents = remember(events, filter, timezone, todayLocal) {
        events.filter { ev ->
            val evDate = TimezoneUtils.toLocalDate(ev.releaseTimeEpochMs, timezone)
            val inRange = when (filter.viewMode) {
                CalendarViewMode.DAILY -> evDate == todayLocal
                CalendarViewMode.WEEKLY -> !evDate.isBefore(todayLocal.minusDays(1)) && !evDate.isAfter(todayLocal.plusDays(7))
                CalendarViewMode.MONTHLY -> !evDate.isBefore(todayLocal.minusDays(7)) && !evDate.isAfter(todayLocal.plusDays(35))
            }
            val matchesCat = filter.selectedCategory == null || ev.category == filter.selectedCategory
            val matchesImp = filter.selectedImpact == null || ev.impact == filter.selectedImpact
            val matchesSearch = filter.searchQuery.isBlank() ||
                ev.title.contains(filter.searchQuery, ignoreCase = true) ||
                ev.titleMy.contains(filter.searchQuery, ignoreCase = true) ||
                ev.source.contains(filter.searchQuery, ignoreCase = true) ||
                ev.seriesCode.contains(filter.searchQuery, ignoreCase = true)
            inRange && matchesCat && matchesImp && matchesSearch
        }
    }

    val groupedByDate: Map<LocalDate, List<EconomicEvent>> = remember(filteredEvents, timezone) {
        filteredEvents.groupBy { TimezoneUtils.toLocalDate(it.releaseTimeEpochMs, timezone) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            // Header + View Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = strings.navCalendar.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 1.2.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "US / USD · ${TimezoneUtils.zoneShortLabel(timezone)} (DST-aware)",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = AurumTheme.colors.textMuted
                    )
                }
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier.testTag("calendar_reset_filters_button")
                ) {
                    Text(strings.clearFilters, style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Daily / Weekly / Monthly segmented bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalendarViewMode.entries.forEach { mode ->
                    val selected = filter.viewMode == mode
                    val label = when (mode) {
                        CalendarViewMode.DAILY -> strings.daily
                        CalendarViewMode.WEEKLY -> strings.weekly
                        CalendarViewMode.MONTHLY -> strings.monthly
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { onViewModeChange(mode) }
                            .testTag("calendar_mode_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else AurumTheme.colors.borderSubtle
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Search Field
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchEventsPlaceholder, style = MaterialTheme.typography.bodySmall) },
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
                    .testTag("calendar_search_input")
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Impact + Category Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filter.selectedImpact == null,
                    onClick = { onImpactChange(null) },
                    label = { Text(strings.allImpact, maxLines = 1) },
                    colors = chipColors()
                )
                ImpactLevel.entries.forEach { imp ->
                    FilterChip(
                        selected = filter.selectedImpact == imp,
                        onClick = { onImpactChange(if (filter.selectedImpact == imp) null else imp) },
                        label = { Text(imp.labelEn, maxLines = 1) },
                        colors = chipColors()
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                FilterChip(
                    selected = filter.selectedCategory == null,
                    onClick = { onCategoryChange(null) },
                    label = { Text(strings.allCategories, maxLines = 1) },
                    colors = chipColors()
                )
                EventCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = filter.selectedCategory == cat,
                        onClick = { onCategoryChange(if (filter.selectedCategory == cat) null else cat) },
                        label = { Text(if (language == AppLanguage.MYANMAR) cat.labelMy else cat.labelEn, maxLines = 1) },
                        colors = chipColors()
                    )
                }
            }

            // Table Header Strip
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TIME", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, modifier = Modifier.width(56.dp))
                Text("EVENT", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, modifier = Modifier.weight(1f))
                Text("ACT", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                Text("FCST", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
                Text("PREV", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
            }
        }

        // Scrollable Grouped Calendar Events
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (groupedByDate.isEmpty()) {
                item {
                    TerminalCard {
                        Text(
                            text = strings.noUpcomingEvents,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                }
            } else {
                groupedByDate.forEach { (date, dayEvents) ->
                    item(key = "header_$date") {
                        val isToday = date == todayLocal
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${date.dayOfWeek.name.take(3)}, ${date.month.name.take(3)} ${date.dayOfMonth}" + if (isToday) " · TODAY" else "",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${dayEvents.size} events",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = AurumTheme.colors.textMuted
                            )
                        }
                    }
                    items(dayEvents, key = { it.id }) { event ->
                        CalendarTableRow(
                            event = event,
                            language = language,
                            timezone = timezone,
                            surpriseThresholdPct = surpriseThresholdPct,
                            nowEpochMs = nowEpochMs,
                            onClick = { onEventClick(event) }
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun CalendarTableRow(
    event: EconomicEvent,
    language: AppLanguage,
    timezone: AppTimezone,
    surpriseThresholdPct: Double,
    nowEpochMs: Long,
    onClick: () -> Unit
) {
    val isPast = event.releaseTimeEpochMs <= nowEpochMs
    val surprise = remember(event, surpriseThresholdPct) {
        MacroSurpriseDetector.evaluate(event, surpriseThresholdPct)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("calendar_row_${event.id}"),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, AurumTheme.colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.width(56.dp)) {
                Text(
                    text = TimezoneUtils.formatTime(event.releaseTimeEpochMs, timezone),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPast) AurumTheme.colors.textMuted else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = event.currency,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            ImpactBars(event.impact)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (language == AppLanguage.MYANMAR) event.titleMy else event.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isPast) event.source else TimezoneUtils.formatCountdown(event.releaseTimeEpochMs, nowEpochMs),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = if (isPast) AurumTheme.colors.textMuted else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (surprise != null) {
                        SurpriseBadge(result = surprise)
                    }
                }
            }
            Text(
                text = event.actualValue ?: "—",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (event.actualValue != null) AurumTheme.colors.live else AurumTheme.colors.textMuted,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(48.dp)
            )
            Text(
                text = event.forecastValue ?: "—",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = AurumTheme.colors.textMuted,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(46.dp)
            )
            Text(
                text = event.previousValue ?: "—",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(48.dp)
            )
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
