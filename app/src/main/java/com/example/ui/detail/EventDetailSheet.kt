package com.example.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTimezone
import com.example.domain.model.DailyMarketBar
import com.example.domain.model.EconomicEvent
import com.example.domain.model.ImpactLevel
import com.example.domain.model.NewsImpactRecord
import com.example.ui.AiBriefUiState
import com.example.ui.calendar.currencyAccentColor
import com.example.ui.calendar.parseMetricNumber
import com.example.ui.components.ImpactFolderBadge
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailSheet(
    event: EconomicEvent,
    impactRecord: NewsImpactRecord?,
    aiState: AiBriefUiState,
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    nowEpochMs: Long,
    onDismiss: () -> Unit,
    onToggleAlert: (Boolean) -> Unit,
    onGenerateAiBrief: () -> Unit
) {
    val isMy = language == AppLanguage.MYANMAR
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeLabel = when (event.timeMode) {
        "tentative" -> "Tentative Time"
        "date", "notime" -> "All Day Release"
        else -> TimezoneUtils.formatDateTime(event.releaseTimeEpochMs, timezone)
    }
    val utcRef = TimezoneUtils.formatDateTime(event.releaseTimeEpochMs, AppTimezone.UTC)
    val actNum = parseMetricNumber(event.actualValue)
    val fcstNum = parseMetricNumber(event.forecastValue)
    val actualColor = when {
        actNum == null -> AurumTheme.colors.textMuted
        fcstNum == null -> AurumTheme.colors.live
        actNum > fcstNum -> AurumTheme.colors.bullish
        actNum < fcstNum -> AurumTheme.colors.bearish
        else -> MaterialTheme.colorScheme.onSurface
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImpactFolderBadge(impact = event.impact)
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(currencyAccentColor(event.currency), CircleShape)
                    )
                    Text(
                        text = "${event.currency} · ${event.country} · ${event.impact.labelEn}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (event.timeMode == "exact") {
                    Text(
                        text = TimezoneUtils.formatCountdown(event.releaseTimeEpochMs, nowEpochMs),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isMy && event.titleMy.isNotBlank()) event.titleMy else event.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = timeLabel + if (timezone != AppTimezone.UTC && event.timeMode == "exact") "  ($utcRef)" else "",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = AurumTheme.colors.textMuted
            )

            if (!event.isLiveVerified && event.releaseTimeEpochMs > nowEpochMs) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AurumTheme.colors.mixedBg,
                    border = BorderStroke(0.6.dp, AurumTheme.colors.mixed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isMy) {
                            "ခန့်မှန်းရက်စွဲ/အချိန် (${event.source}) — Live Calendar API မှ တရားဝင်ထုတ်ပြန်ပါက အလိုအလျောက် Update လုပ်ပေးပါမည်။"
                        } else {
                            "Estimated official agency schedule (${event.source}) — exact date & time updates automatically once published by the live calendar feed."
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = AurumTheme.colors.mixed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, AurumTheme.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DetailMetricCell(strings.actual, event.actualValue ?: "—", actualColor, Modifier.weight(1f))
                    DetailMetricCell(strings.forecast, event.forecastValue ?: "—", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    DetailMetricCell(strings.previous, event.previousValue ?: "—", MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                    DetailMetricCell(strings.revised, event.previousRevisedValue ?: "—", AurumTheme.colors.mixed, Modifier.weight(1f))
                }
            }

            // Gold & DXY Observed Reaction + Cause & Reason Section
            if (impactRecord != null && (impactRecord.xauBar != null || impactRecord.dxyBar != null || event.releaseTimeEpochMs <= nowEpochMs)) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (isMy) "GOLD (XAUUSD) & DXY တုံ့ပြန်မှု (${impactRecord.sessionDateIso})" else "GOLD (XAUUSD) & DXY REACTION (${impactRecord.sessionDateIso})",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SessionBarDetailCard(
                        title = "XAUUSD (Gold)",
                        bar = impactRecord.xauBar,
                        isGold = true,
                        modifier = Modifier.weight(1f)
                    )
                    SessionBarDetailCard(
                        title = "DXY (Dollar Index)",
                        bar = impactRecord.dxyBar,
                        isGold = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, AurumTheme.colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isMy) "အတက်အကျ အကြောင်းအရင်း" else "WHY GOLD & DXY MOVED",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isMy) impactRecord.reasonMy else impactRecord.reasonEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (impactRecord.coDriverTitles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = (if (isMy) "တစ်ရက်တည်း အတူထွက်သော သတင်းများ: " else "Same-day co-drivers: ") +
                                    impactRecord.coDriverTitles.joinToString(" · "),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = AurumTheme.colors.mixed
                            )
                        }
                        if (!impactRecord.matchedOnExactDay && (impactRecord.xauBar != null || impactRecord.dxyBar != null)) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isMy) {
                                    "ရုံးပိတ်ရက်ထွက်သတင်းဖြစ်သဖြင့် နောက်ဆက်တွဲ trading session (${impactRecord.sessionDateIso}) နှင့် တွဲဖက်ဖော်ပြထားပါသည်။"
                                } else {
                                    "Released on a weekend/holiday; paired with next active trading session (${impactRecord.sessionDateIso})."
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = AurumTheme.colors.textMuted
                            )
                        }
                    }
                }
            }

            // Optional AI Deep Explanation
            if (event.impact != ImpactLevel.HOLIDAY) {
                Spacer(modifier = Modifier.height(14.dp))
                when (aiState) {
                    is AiBriefUiState.Idle -> {
                        OutlinedButton(
                            onClick = onGenerateAiBrief,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_ai_brief_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.generateAiCommentary,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    is AiBriefUiState.Loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                            Text(strings.regeneratingAi, style = MaterialTheme.typography.bodySmall, color = AurumTheme.colors.textMuted)
                        }
                    }
                    is AiBriefUiState.Success -> {
                        val brief = aiState.brief
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${strings.aiCommentaryTitle} · ${brief.modelUsed}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(brief.headline, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(brief.transmissionMechanism, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (brief.watchPoints.isNotBlank()) {
                                    Text(
                                        text = "Watch: ${brief.watchPoints}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AurumTheme.colors.live
                                    )
                                }
                                Text(
                                    text = strings.aiDisclaimer,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 8.sp,
                                    color = AurumTheme.colors.textMuted
                                )
                            }
                        }
                    }
                    is AiBriefUiState.Error -> {
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = AurumTheme.colors.bearish
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "DETAILS",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isMy && event.descriptionMy.isNotBlank()) event.descriptionMy else event.descriptionEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Source: ${event.source} · Type: ${event.eventType.replaceFirstChar { it.uppercase() }} · Category: ${event.category.labelEn}",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )

            if (event.impact != ImpactLevel.HOLIDAY) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = AurumTheme.colors.borderSubtle)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.releaseAlert, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Notify before release according to Settings rules",
                            style = MaterialTheme.typography.bodySmall,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                    Switch(
                        checked = event.alertEnabled,
                        onCheckedChange = onToggleAlert,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("detail_alert_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("detail_close_button")
            ) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun SessionBarDetailCard(
    title: String,
    bar: DailyMarketBar?,
    isGold: Boolean,
    modifier: Modifier = Modifier
) {
    val chg = bar?.dailyChange
    val isUp = chg?.let { it >= 0.0 }
    val fg = when (isUp) {
        true -> AurumTheme.colors.bullish
        false -> AurumTheme.colors.bearish
        null -> AurumTheme.colors.textMuted
    }
    val bg = when (isUp) {
        true -> AurumTheme.colors.bullishBg
        false -> AurumTheme.colors.bearishBg
        null -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.75.dp, fg.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = AurumTheme.colors.textMuted
            )
            Spacer(modifier = Modifier.height(3.dp))
            if (bar == null) {
                Text("No bar synced", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = AurumTheme.colors.textMuted)
            } else {
                val changeStr = chg?.let {
                    if (isGold) String.format(Locale.US, "%s$%.2f", if (it >= 0) "+" else "-", abs(it))
                    else String.format(Locale.US, "%+.2f", it)
                } ?: "—"
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isUp != null) {
                        Icon(
                            imageVector = if (isUp) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(changeStr, fontFamily = JetBrainsMonoFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
                }
                bar.dailyChangePct?.let {
                    Text(String.format(Locale.US, "%+.2f%%", it), fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = fg)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isGold) String.format(Locale.US, "C $%.1f · H $%.1f · L $%.1f", bar.close, bar.high, bar.low)
                    else String.format(Locale.US, "C %.2f · H %.2f · L %.2f", bar.close, bar.high, bar.low),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.sp,
                    color = AurumTheme.colors.textMuted
                )
                Text(
                    text = bar.source,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 7.sp,
                    color = AurumTheme.colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun DetailMetricCell(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = AurumTheme.colors.textMuted
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
