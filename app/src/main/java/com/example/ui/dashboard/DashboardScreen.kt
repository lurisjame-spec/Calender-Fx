package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.SessionSnapshot
import com.example.core.time.TimezoneUtils
import com.example.core.time.TradingSessionUtils
import com.example.domain.intelligence.MacroSurpriseDetector
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTimezone
import com.example.domain.model.DataFreshness
import com.example.domain.model.EconomicEvent
import com.example.domain.model.FedAnnouncement
import com.example.domain.model.GoldMarketStatus
import com.example.domain.model.ImpactLevel
import com.example.domain.model.MarketQuote
import com.example.ui.components.FreshnessBadge
import com.example.ui.components.ImpactBars
import com.example.ui.components.SectionLabel
import com.example.ui.components.SurpriseBadge
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalNoticeBanner
import com.example.ui.components.TreasuryYieldBarChart
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun DashboardScreen(
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    surpriseThresholdPct: Double,
    quotes: List<MarketQuote>,
    events: List<EconomicEvent>,
    fedAnnouncements: List<FedAnnouncement>,
    isSyncing: Boolean,
    isOffline: Boolean,
    lastFullSyncMs: Long?,
    nowEpochMs: Long,
    onSyncClick: () -> Unit,
    onEventClick: (EconomicEvent) -> Unit,
    onAnalyzeClick: (EconomicEvent) -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketStatus = remember(nowEpochMs / 60_000L) { TimezoneUtils.getGoldMarketStatus(nowEpochMs) }
    val sessionSnapshot = remember(timezone, nowEpochMs / 60_000L) {
        TradingSessionUtils.computeSnapshot(timezone, nowEpochMs)
    }
    val realVsBreakeven = remember(quotes) {
        MacroSurpriseDetector.computeRealVsBreakeven(quotes)
    }
    val upcomingHighUsd = remember(events, nowEpochMs / 60_000L) {
        events.filter {
            it.currency == "USD" &&
                it.impact == ImpactLevel.HIGH &&
                it.releaseTimeEpochMs >= nowEpochMs - 3_600_000L
        }.take(6)
    }
    val nextSpotlight = upcomingHighUsd.firstOrNull { it.releaseTimeEpochMs > nowEpochMs }
    val xauQuote = quotes.find { it.symbol == "XAUUSD" }
    val dxyQuote = quotes.find { it.symbol == "DXY" }
    val us10y = quotes.find { it.symbol == "US10Y" }
    val us2y = quotes.find { it.symbol == "US2Y" }
    val real10y = quotes.find { it.symbol == "US10Y_REAL" }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Terminal Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appName,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MarketStatusPill(status = marketStatus, language = language)
                        Text(
                            text = "${TimezoneUtils.zoneShortLabel(timezone)} · ${TimezoneUtils.formatRelativeAge(lastFullSyncMs, nowEpochMs)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = AurumTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onSyncClick,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("dashboard_sync_button")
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (isOffline) {
            item {
                TerminalNoticeBanner(
                    text = strings.offlineBanner,
                    accent = AurumTheme.colors.mixed,
                    background = AurumTheme.colors.mixedBg
                )
            }
        }

        // Market Monitor Hero Row: XAUUSD & DXY
        item {
            SectionLabel(
                title = strings.marketMonitorTitle,
                trailing = {
                    Text(
                        text = "XAUUSD / MACRO",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = AurumTheme.colors.textMuted
                    )
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryQuoteCard(
                    label = "XAU/USD",
                    quote = xauQuote,
                    language = language,
                    strings = strings,
                    onClick = onOpenSettingsClick,
                    modifier = Modifier.weight(1f)
                )
                PrimaryQuoteCard(
                    label = "DXY INDEX",
                    quote = dxyQuote,
                    language = language,
                    strings = strings,
                    onClick = onOpenSettingsClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live Treasury Yields + Curve Chart (Keyless Official U.S. Treasury Feed)
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "U.S. TREASURY & REAL YIELDS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FreshnessBadge(
                        freshness = us10y?.freshness ?: DataFreshness.UNAVAILABLE,
                        language = language
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    YieldMiniTile("US 10Y", us10y, Modifier.weight(1f))
                    YieldMiniTile("US 2Y", us2y, Modifier.weight(1f))
                    YieldMiniTile("REAL 10Y", real10y, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactSpreadTile(
                        label = "10Y BREAKEVEN",
                        valueText = realVsBreakeven.effectiveBreakeven?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—",
                        subText = if (realVsBreakeven.breakeven10yFred != null) "FRED T10YIE" else "10Y − TIPS",
                        modifier = Modifier.weight(1f)
                    )
                    CompactSpreadTile(
                        label = "REAL POLICY",
                        valueText = realVsBreakeven.realPolicyRate?.let { String.format(Locale.US, "%+.2f%%", it) } ?: "—",
                        subText = realVsBreakeven.fedFundsUpper?.let { String.format(Locale.US, "FF %.2f%%", it) } ?: "FRED DFEDTARU",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))
                TreasuryYieldBarChart(quotes = quotes)
                Text(
                    text = realVsBreakeven.sourceSummary + (us10y?.observationDate?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = AurumTheme.colors.textMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        // Gold Trading Session & Overlap Tracker
        item {
            SessionTrackerCard(
                snapshot = sessionSnapshot,
                language = language,
                timezone = timezone
            )
        }

        // Next High-Impact USD Event Spotlight
        if (nextSpotlight != null) {
            item {
                TerminalCard(
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onAnalyzeClick(nextSpotlight) },
                    modifier = Modifier.testTag("spotlight_event_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpactBars(nextSpotlight.impact)
                            Text(
                                text = "NEXT HIGH-IMPACT USD",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = TimezoneUtils.formatCountdown(nextSpotlight.releaseTimeEpochMs, nowEpochMs),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (language == AppLanguage.MYANMAR) nextSpotlight.titleMy else nextSpotlight.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${TimezoneUtils.formatDateTime(nextSpotlight.releaseTimeEpochMs, timezone)} · ${nextSpotlight.source}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Inspect",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Upcoming High-Impact USD Events List
        item {
            SectionLabel(title = strings.upcomingHighImpact)
        }
        if (upcomingHighUsd.isEmpty()) {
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
            items(upcomingHighUsd, key = { it.id }) { event ->
                CompactEventRow(
                    event = event,
                    language = language,
                    timezone = timezone,
                    surpriseThresholdPct = surpriseThresholdPct,
                    nowEpochMs = nowEpochMs,
                    onClick = { onEventClick(event) }
                )
            }
        }

        // Federal Reserve Wire (Live RSS)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionLabel(title = strings.fedAnnouncements)
        }
        if (fedAnnouncements.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "Federal Reserve RSS wire awaiting online sync (federalreserve.gov).",
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumTheme.colors.textMuted
                    )
                }
            }
        } else {
            items(fedAnnouncements.take(5), key = { it.id }) { item ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.feedType,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = TimezoneUtils.formatShortDate(item.publishedEpochMs, timezone),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.summary.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun MarketStatusPill(status: GoldMarketStatus, language: AppLanguage) {
    val (fg, bg) = when (status) {
        GoldMarketStatus.OPEN -> AurumTheme.colors.bullish to AurumTheme.colors.bullishBg
        GoldMarketStatus.DAILY_BREAK -> AurumTheme.colors.mixed to AurumTheme.colors.mixedBg
        GoldMarketStatus.WEEKEND_CLOSED -> AurumTheme.colors.neutral to AurumTheme.colors.neutralBg
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.5.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = if (language == AppLanguage.MYANMAR) status.labelMy else status.labelEn,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
private fun PrimaryQuoteCard(
    label: String,
    quote: MarketQuote?,
    language: AppLanguage,
    strings: AurumStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TerminalCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FreshnessBadge(
                freshness = quote?.freshness ?: DataFreshness.UNCONFIGURED,
                language = language
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (quote?.value != null) {
            Text(
                text = if (label.startsWith("XAU")) {
                    String.format(Locale.US, "$%,.2f", quote.value)
                } else {
                    String.format(Locale.US, "%.2f", quote.value)
                },
                fontFamily = JetBrainsMonoFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            val chg = quote.dailyChange
            val pct = quote.dailyChangePercent
            if (chg != null) {
                val color = if (chg >= 0) AurumTheme.colors.bullish else AurumTheme.colors.bearish
                Text(
                    text = String.format(Locale.US, "%+.2f (%+.2f%%)", chg, pct ?: 0.0),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = color
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = quote.source,
                style = MaterialTheme.typography.bodySmall,
                color = AurumTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = "—",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = AurumTheme.colors.textMuted
            )
            Text(
                text = strings.providerNotConfigured,
                style = MaterialTheme.typography.labelSmall,
                color = AurumTheme.colors.mixed,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap to inspect setup",
                style = MaterialTheme.typography.bodySmall,
                color = AurumTheme.colors.textMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun YieldMiniTile(label: String, quote: MarketQuote?, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, AurumTheme.colors.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.sp,
                color = AurumTheme.colors.textMuted
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = quote?.value?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (label.startsWith("REAL")) AurumTheme.colors.live else MaterialTheme.colorScheme.onSurface
            )
            val chg = quote?.dailyChange
            Text(
                text = chg?.let { String.format(Locale.US, "%+.0f bps", it * 100.0) } ?: "pending",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = when {
                    chg == null -> AurumTheme.colors.textMuted
                    chg > 0 -> AurumTheme.colors.bearish
                    chg < 0 -> AurumTheme.colors.bullish
                    else -> AurumTheme.colors.neutral
                }
            )
        }
    }
}

@Composable
private fun CompactSpreadTile(
    label: String,
    valueText: String,
    subText: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, AurumTheme.colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = AurumTheme.colors.textMuted,
                    maxLines = 1
                )
                Text(
                    text = subText,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SessionTrackerCard(
    snapshot: SessionSnapshot,
    language: AppLanguage,
    timezone: AppTimezone
) {
    TerminalCard(
        borderColor = if (snapshot.isLondonNyOverlap) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        } else {
            AurumTheme.colors.borderSubtle
        },
        modifier = Modifier.testTag("session_tracker_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (language == AppLanguage.MYANMAR) "ရွှေဈေးကွက် Session နှင့် Overlap" else "GOLD TRADING SESSIONS",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (language == AppLanguage.MYANMAR) snapshot.activeLiquidityLabelMy else snapshot.activeLiquidityLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (snapshot.isLondonNyOverlap) MaterialTheme.colorScheme.primary else AurumTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val (fg, bg) = when {
                snapshot.isWeekendClosed -> AurumTheme.colors.neutral to AurumTheme.colors.neutralBg
                snapshot.isLondonNyOverlap -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
                else -> AurumTheme.colors.live to AurumTheme.colors.liveBg
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(bg)
                    .border(0.75.dp, fg.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = when {
                        snapshot.isWeekendClosed -> "CLOSED"
                        snapshot.isLondonNyOverlap -> "OVERLAP LIVE"
                        else -> TimezoneUtils.zoneShortLabel(timezone)
                    },
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        snapshot.sessions.forEach { win ->
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (win.isActive) AurumTheme.colors.bullish else AurumTheme.colors.borderSubtle
                                )
                        )
                        Text(
                            text = if (language == AppLanguage.MYANMAR) win.session.labelMy else win.session.labelEn,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (win.isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (win.isActive) MaterialTheme.colorScheme.onSurface else AurumTheme.colors.textMuted
                        )
                    }
                    Text(
                        text = "${win.openLocalText}–${win.closeLocalText}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = if (win.isActive) FontWeight.Bold else FontWeight.Normal,
                        color = if (win.isActive) MaterialTheme.colorScheme.primary else AurumTheme.colors.textMuted
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    if (win.isActive && win.progressFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(win.progressFraction.coerceIn(0.03f, 1f))
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (snapshot.isLondonNyOverlap && win.session != com.example.core.time.SessionName.ASIA) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        AurumTheme.colors.bullish
                                    }
                                )
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 0.75.dp)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LDN–NY OVERLAP",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = AurumTheme.colors.textMuted
                )
                Text(
                    text = snapshot.overlapLocalWindow,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = snapshot.overlapCountdownText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (snapshot.isLondonNyOverlap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactEventRow(
    event: EconomicEvent,
    language: AppLanguage,
    timezone: AppTimezone,
    surpriseThresholdPct: Double,
    nowEpochMs: Long,
    onClick: () -> Unit
) {
    val surprise = remember(event, surpriseThresholdPct) {
        MacroSurpriseDetector.evaluate(event, surpriseThresholdPct)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dashboard_event_${event.id}"),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, AurumTheme.colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.width(64.dp)) {
                Text(
                    text = TimezoneUtils.formatShortDate(event.releaseTimeEpochMs, timezone),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = AurumTheme.colors.textMuted
                )
                Text(
                    text = TimezoneUtils.formatTime(event.releaseTimeEpochMs, timezone),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            ImpactBars(event.impact)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (language == AppLanguage.MYANMAR) event.titleMy else event.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = TimezoneUtils.formatCountdown(event.releaseTimeEpochMs, nowEpochMs),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (surprise != null) {
                        SurpriseBadge(result = surprise)
                    }
                }
            }
            Icon(
                imageVector = if (event.alertEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                contentDescription = "Alert status",
                tint = if (event.alertEnabled) MaterialTheme.colorScheme.primary else AurumTheme.colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
