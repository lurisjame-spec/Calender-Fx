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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.example.domain.model.EconomicEvent
import com.example.domain.model.ImpactLevel
import com.example.ui.calendar.currencyAccentColor
import com.example.ui.calendar.parseMetricNumber
import com.example.ui.components.ImpactFolderBadge
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailSheet(
    event: EconomicEvent,
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    nowEpochMs: Long,
    onDismiss: () -> Unit,
    onToggleAlert: (Boolean) -> Unit
) {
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
                text = if (language == AppLanguage.MYANMAR && event.titleMy.isNotBlank()) event.titleMy else event.title,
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

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "DETAILS",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (language == AppLanguage.MYANMAR && event.descriptionMy.isNotBlank()) event.descriptionMy else event.descriptionEn,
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
