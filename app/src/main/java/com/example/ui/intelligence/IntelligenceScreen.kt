package com.example.ui.intelligence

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.domain.intelligence.GoldIntelligenceEngine
import com.example.domain.intelligence.MacroSurpriseDetector
import com.example.domain.intelligence.RealYieldSpreadSnapshot
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTimezone
import com.example.domain.model.EconomicEvent
import com.example.domain.model.ImpactLevel
import com.example.domain.model.MarketQuote
import com.example.ui.AiBriefUiState
import com.example.ui.components.GoldPressureChip
import com.example.ui.components.ImpactBars
import com.example.ui.components.SectionLabel
import com.example.ui.components.SurpriseBadge
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalNoticeBanner
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun IntelligenceScreen(
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    surpriseThresholdPct: Double,
    events: List<EconomicEvent>,
    quotes: List<MarketQuote>,
    selectedEventId: String?,
    aiStateMap: Map<String, AiBriefUiState>,
    onSelectEvent: (String) -> Unit,
    onGenerateAi: (EconomicEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusEvents = remember(events) {
        events.filter { it.impact == ImpactLevel.HIGH }.take(14)
            .ifEmpty { events.take(10) }
    }
    val selectedEvent = remember(focusEvents, selectedEventId) {
        focusEvents.find { it.id == selectedEventId } ?: focusEvents.firstOrNull()
    }
    val analysis = remember(selectedEvent, quotes) {
        selectedEvent?.let { GoldIntelligenceEngine.analyze(it, quotes) }
    }
    val surprise = remember(selectedEvent, surpriseThresholdPct) {
        selectedEvent?.let { MacroSurpriseDetector.evaluate(it, surpriseThresholdPct) }
    }
    val realVsBe = remember(quotes) {
        MacroSurpriseDetector.computeRealVsBreakeven(quotes)
    }
    val aiState = selectedEvent?.let { aiStateMap[it.id] } ?: AiBriefUiState.Idle

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "GOLD IMPACT INTELLIGENCE",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 1.2.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            TerminalNoticeBanner(
                text = strings.analyticalOnlyBanner,
                accent = MaterialTheme.colorScheme.primary,
                background = MaterialTheme.colorScheme.primaryContainer
            )
        }

        // Event Picker Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                focusEvents.forEach { ev ->
                    val isSelected = ev.id == selectedEvent?.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectEvent(ev.id) },
                        label = {
                            Text(
                                text = ev.title.take(22),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier.testTag("intel_chip_${ev.id}")
                    )
                }
            }
        }

        if (selectedEvent != null && analysis != null) {
            // Classification Hero Card
            item {
                TerminalCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpactBars(selectedEvent.impact)
                            Text(
                                text = selectedEvent.category.labelEn.uppercase(),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = TimezoneUtils.formatDateTime(selectedEvent.releaseTimeEpochMs, timezone),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (language == AppLanguage.MYANMAR) selectedEvent.titleMy else selectedEvent.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GoldPressureChip(pressure = analysis.pressure, language = language)
                        if (surprise != null) {
                            SurpriseBadge(result = surprise, showBasis = true)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = analysis.surpriseSummary,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = analysis.confidenceNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumTheme.colors.textMuted
                    )
                }
            }

            // Real Yield vs Breakeven Inflation Decomposition
            item {
                RealYieldDecompositionCard(snapshot = realVsBe)
            }

            // 1. Historical & Release Facts
            item {
                AnalysisBulletCard(
                    title = strings.factsSectionTitle,
                    items = analysis.historicalFacts,
                    accent = AurumTheme.colors.live
                )
            }

            // 2. Economic Interpretation
            item {
                AnalysisBulletCard(
                    title = strings.interpretationSectionTitle,
                    items = analysis.economicInterpretation,
                    accent = MaterialTheme.colorScheme.primary
                )
            }

            // 3. Observed Market Reaction
            item {
                AnalysisBulletCard(
                    title = strings.observedReactionTitle,
                    items = analysis.observedMarketReaction.ifEmpty {
                        listOf("No live cross-asset quotes synced yet. Tap Sync on Monitor or configure MARKET_PROXY_BASE_URL.")
                    },
                    accent = AurumTheme.colors.bullish
                )
            }

            // Missing Data Notices
            if (analysis.missingDataNotices.isNotEmpty()) {
                item {
                    AnalysisBulletCard(
                        title = strings.missingDataTitle,
                        items = analysis.missingDataNotices,
                        accent = AurumTheme.colors.mixed
                    )
                }
            }

            // 4. AI-Generated Commentary (Firebase AI Logic)
            item {
                TerminalCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                    SectionLabel(title = strings.aiCommentaryTitle)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.aiDisclaimer,
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumTheme.colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    when (aiState) {
                        is AiBriefUiState.Idle -> {
                            Button(
                                onClick = { onGenerateAi(selectedEvent) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("generate_ai_brief_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.generateAiCommentary)
                            }
                        }
                        is AiBriefUiState.Loading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(strings.regeneratingAi, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is AiBriefUiState.Error -> {
                            TerminalNoticeBanner(
                                text = aiState.message,
                                accent = AurumTheme.colors.bearish,
                                background = AurumTheme.colors.bearishBg
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onGenerateAi(selectedEvent) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Retry AI Brief")
                            }
                        }
                        is AiBriefUiState.Success -> {
                            val b = aiState.brief
                            Text(
                                text = b.headline,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = b.transmissionMechanism,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (b.bullCaseDrivers.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "POTENTIAL BULLISH GOLD SCENARIOS",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AurumTheme.colors.bullish
                                )
                                b.bullCaseDrivers.forEach { d ->
                                    Text("• $d", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (b.bearCaseDrivers.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "POTENTIAL BEARISH GOLD SCENARIOS",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AurumTheme.colors.bearish
                                )
                                b.bearCaseDrivers.forEach { d ->
                                    Text("• $d", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (b.watchPoints.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "WATCH POINTS: ${b.watchPoints}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (b.dataGapNote.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Data Gap Note: ${b.dataGapNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AurumTheme.colors.mixed
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Generated by ${b.modelUsed} via Firebase AI Logic",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = AurumTheme.colors.textMuted
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AnalysisBulletCard(
    title: String,
    items: List<String>,
    accent: androidx.compose.ui.graphics.Color
) {
    TerminalCard {
        Text(
            text = title.uppercase(),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            letterSpacing = 0.7.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        items.forEach { line ->
            Row(modifier = Modifier.padding(bottom = 5.dp)) {
                Text("▪ ", color = accent, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun RealYieldDecompositionCard(snapshot: RealYieldSpreadSnapshot) {
    TerminalCard(modifier = Modifier.testTag("real_yield_breakeven_card")) {
        SectionLabel(title = "REAL YIELD VS BREAKEVEN")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "10Y Nominal = 10Y Real Yield (TIPS) + 10Y Breakeven Inflation",
            style = MaterialTheme.typography.bodySmall,
            color = AurumTheme.colors.textMuted
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpreadStatColumn("10Y NOM", snapshot.nominal10y?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—", Modifier.weight(1f))
            SpreadStatColumn("10Y TIPS", snapshot.real10yTips?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—", Modifier.weight(1f), AurumTheme.colors.live)
            SpreadStatColumn("BREAKEVEN", snapshot.effectiveBreakeven?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—", Modifier.weight(1f), MaterialTheme.colorScheme.primary)
            SpreadStatColumn("REAL POL.", snapshot.realPolicyRate?.let { String.format(Locale.US, "%+.2f%%", it) } ?: "—", Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Source: ${snapshot.sourceSummary}" + (snapshot.fedFundsUpper?.let { String.format(Locale.US, " · Fed Funds Upper %.2f%%", it) } ?: ""),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = AurumTheme.colors.textMuted
        )
    }
}

@Composable
private fun SpreadStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = AurumTheme.colors.textMuted,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1
        )
    }
}
