package com.example.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.data.remote.BlsApiService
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
    allReleases: List<HistoricalRelease>,
    selectedSeries: String,
    onSelectSeries: (String) -> Unit,
    modifier: Modifier = Modifier
) {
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
            Spacer(modifier = Modifier.height(8.dp))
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
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
