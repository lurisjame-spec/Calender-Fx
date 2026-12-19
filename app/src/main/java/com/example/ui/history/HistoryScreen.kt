package com.example.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.data.remote.BlsApiService
import com.example.domain.model.AppTimezone
import com.example.domain.model.EventJournalEntry
import com.example.domain.model.HistoricalRelease
import com.example.ui.components.HistoricalSeriesChart
import com.example.ui.components.SectionLabel
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalNoticeBanner
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

private val SERIES_OPTIONS = listOf(
    BlsApiService.SERIES_CPI to "CPI",
    BlsApiService.SERIES_CORE_CPI to "Core CPI",
    BlsApiService.SERIES_NFP to "NFP",
    BlsApiService.SERIES_UNEMPLOYMENT to "Unemp %",
    BlsApiService.SERIES_PPI to "PPI"
)

@Composable
fun HistoryScreen(
    strings: AurumStrings,
    timezone: AppTimezone,
    allReleases: List<HistoricalRelease>,
    journalEntries: List<EventJournalEntry>,
    selectedSeries: String,
    onSelectSeries: (String) -> Unit,
    onOpenEventDetail: (String) -> Unit,
    onDeleteJournalEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = BLS Series, 1 = Event Journal
    var rangeLimit by remember { mutableIntStateOf(12) }

    val filtered = remember(allReleases, selectedSeries, rangeLimit) {
        allReleases.filter { it.seriesCode == selectedSeries }.take(rangeLimit)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = strings.historyTitle,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 1.2.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "BLS Series",
                    1 to "Event Journal (${journalEntries.size})"
                ).forEach { (idx, label) ->
                    val selected = activeTab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { activeTab = idx }
                            .testTag(if (idx == 0) "history_tab_bls" else "history_tab_journal"),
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
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            item {
                TerminalNoticeBanner(
                    text = strings.intradayUnavailable,
                    accent = AurumTheme.colors.mixed,
                    background = AurumTheme.colors.mixedBg
                )
            }

            // Series Selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SERIES_OPTIONS.forEach { (code, label) ->
                        FilterChip(
                            selected = selectedSeries == code,
                            onClick = { onSelectSeries(code) },
                            label = { Text(label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.testTag("history_series_$code")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6 to "6 Months", 12 to "12 Months").forEach { (count, label) ->
                        FilterChip(
                            selected = rangeLimit == count,
                            onClick = { rangeLimit = count },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        )
                    }
                }
            }

            // Verified Historical Chart
            item {
                TerminalCard {
                    SectionLabel(
                        title = SERIES_OPTIONS.find { it.first == selectedSeries }?.second ?: selectedSeries,
                        trailing = {
                            Text(
                                text = "U.S. BLS VERIFIED",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = AurumTheme.colors.live
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HistoricalSeriesChart(releases = filtered)
                }
            }

            // Table Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PERIOD", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, modifier = Modifier.weight(1.2f))
                    Text("ACTUAL", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text("PRIOR", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text("Δ MoM", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                    Text("XAU 15m", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
                }
            }

            if (filtered.isEmpty()) {
                item {
                    TerminalCard {
                        Text(
                            text = "No historical observations cached yet. Connect to the internet and tap Sync on Monitor to pull verified U.S. BLS series.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { row ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, AurumTheme.colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.2f)) {
                                Text(
                                    text = row.releaseDate,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Fcst: ${row.forecast ?: "N/A"}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    color = AurumTheme.colors.textMuted
                                )
                            }
                            Text(
                                text = row.actual ?: "—",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = row.previous ?: "—",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                            val delta = row.surpriseNumeric
                            Text(
                                text = delta?.let { String.format(Locale.US, "%+.2f", it) } ?: "—",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = when {
                                    delta == null -> AurumTheme.colors.textMuted
                                    delta > 0 -> AurumTheme.colors.mixed
                                    delta < 0 -> AurumTheme.colors.bullish
                                    else -> AurumTheme.colors.neutral
                                },
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.9f)
                            )
                            Text(
                                text = row.xauAfter15m?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = if (row.hasIntradayMarketData) AurumTheme.colors.live else AurumTheme.colors.textMuted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(56.dp)
                            )
                        }
                    }
                }
            }
        } else {
            if (journalEntries.isEmpty()) {
                item {
                    TerminalCard {
                        Text(
                            text = "No post-news reviews logged yet. Open any economic event and record spread, reaction tag, and volatility takeaway.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                }
            } else {
                items(journalEntries, key = { it.eventId }) { entry ->
                    TerminalCard(
                        onClick = { onOpenEventDetail(entry.eventId) },
                        modifier = Modifier.testTag("journal_card_${entry.eventId}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.eventTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = entry.observedReactionTag.ifBlank { "Note" },
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = TimezoneUtils.formatDateTime(entry.updatedAtEpochMs, timezone),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.sp,
                                        color = AurumTheme.colors.textMuted
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteJournalEntry(entry.eventId) },
                                modifier = Modifier.testTag("journal_list_delete_${entry.eventId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete journal note",
                                    tint = AurumTheme.colors.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (entry.spreadSlippageNote.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Spread/Slippage: ${entry.spreadSlippageNote}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = AurumTheme.colors.mixed
                            )
                        }
                        if (entry.takeawayNote.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.takeawayNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
