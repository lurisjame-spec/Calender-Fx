package com.example.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.domain.model.ApiProviderStatus
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AppTimezone
import com.example.domain.model.UserPreferencesState
import com.example.notifications.NotificationHelper
import com.example.ui.components.SectionLabel
import com.example.ui.components.TerminalCard
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun SettingsScreen(
    strings: AurumStrings,
    prefs: UserPreferencesState,
    providerStatuses: List<ApiProviderStatus>,
    lastFullSyncMs: Long?,
    nowEpochMs: Long,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onTimezoneChange: (AppTimezone) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onTogglePref: (String, Boolean) -> Unit,
    onSurpriseThresholdChange: (Double) -> Unit,
    onSyncIntervalChange: (Int) -> Unit,
    onManualSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var notifGranted by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    val calendarStatuses = remember(providerStatuses) {
        providerStatuses.filter {
            it.name.contains("Biquote", ignoreCase = true) ||
                it.name.contains("FairEconomy", ignoreCase = true) ||
                it.name.contains("BLS", ignoreCase = true) ||
                it.name.contains("Gold 1Y", ignoreCase = true) ||
                it.name.contains("DXY 1Y", ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header with Back Arrow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to calendar",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = strings.navSettings.uppercase(),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 1.2.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 0.75.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Timezone Conversion
            item {
                TerminalCard {
                    SectionLabel(
                        title = strings.timezoneLabel,
                        trailing = {
                            Text(
                                text = TimezoneUtils.formatTime(nowEpochMs, prefs.timezone),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    AppTimezone.entries.forEach { tz ->
                        FilterChip(
                            selected = prefs.timezone == tz,
                            onClick = { onTimezoneChange(tz) },
                            label = { Text(if (prefs.language == AppLanguage.MYANMAR) tz.labelMy else tz.labelEn) },
                            colors = settingsChipColors(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_tz_${tz.id}")
                        )
                    }
                }
            }

            // Language & Theme
            item {
                TerminalCard {
                    SectionLabel(title = strings.languageLabel)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = prefs.language == lang,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.label) },
                                colors = settingsChipColors(),
                                modifier = Modifier.testTag("settings_lang_${lang.code}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SectionLabel(title = strings.themeLabel)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onThemeChange(mode) },
                                label = { Text(if (prefs.language == AppLanguage.MYANMAR) mode.labelMy else mode.labelEn) },
                                colors = settingsChipColors(),
                                modifier = Modifier.testTag("settings_theme_${mode.id}")
                            )
                        }
                    }
                }
            }

            // Notification Preferences
            item {
                TerminalCard {
                    SectionLabel(title = strings.notificationsTitle)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Enable Android Notification Permission")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    SettingToggleRow("High Impact Only", prefs.highImpactOnlyAlerts) { onTogglePref("highImpactOnly", it) }
                    SettingToggleRow("USD Events Only", prefs.usdOnlyAlerts) { onTogglePref("usdOnly", it) }
                    HorizontalDivider(color = AurumTheme.colors.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                    SettingToggleRow("60 minutes before", prefs.alert60m) { onTogglePref("a60m", it) }
                    SettingToggleRow("30 minutes before", prefs.alert30m) { onTogglePref("a30m", it) }
                    SettingToggleRow("15 minutes before", prefs.alert15m) { onTogglePref("a15m", it) }
                    SettingToggleRow("5 minutes before", prefs.alert5m) { onTogglePref("a5m", it) }
                    SettingToggleRow("At release time", prefs.alertOnRelease) { onTogglePref("onRelease", it) }
                    HorizontalDivider(color = AurumTheme.colors.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                    SettingToggleRow("Macro Surprise Alerts", prefs.alertMacroSurprise) { onTogglePref("macroSurprise", it) }
                    if (prefs.alertMacroSurprise) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.1, 0.2, 0.5, 1.0).forEach { threshold ->
                                FilterChip(
                                    selected = prefs.surpriseThresholdPct == threshold,
                                    onClick = { onSurpriseThresholdChange(threshold) },
                                    label = { Text("$threshold%") },
                                    colors = settingsChipColors()
                                )
                            }
                        }
                    }
                }
            }

            // Sync Settings
            item {
                TerminalCard {
                    SectionLabel(
                        title = strings.syncSettingsTitle,
                        trailing = {
                            Text(
                                text = TimezoneUtils.formatRelativeAge(lastFullSyncMs, nowEpochMs),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = AurumTheme.colors.textMuted
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 6, 12, 24).forEach { hrs ->
                            FilterChip(
                                selected = prefs.syncIntervalHours == hrs,
                                onClick = { onSyncIntervalChange(hrs) },
                                label = { Text("${hrs}h") },
                                colors = settingsChipColors()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onManualSync,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sync_now_button")
                    ) {
                        Text("Sync Live Calendar Now")
                    }
                }
            }

            // Live Calendar Feed Health
            item {
                TerminalCard {
                    SectionLabel(title = "CALENDAR DATA FEEDS")
                    Spacer(modifier = Modifier.height(8.dp))
                    val displayList = if (calendarStatuses.isNotEmpty()) calendarStatuses else providerStatuses
                    if (displayList.isEmpty()) {
                        Text(
                            text = "Tap Sync Live Calendar Now to inspect feed status.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AurumTheme.colors.textMuted
                        )
                    } else {
                        displayList.forEachIndexed { idx, status ->
                            val iconColor = when {
                                !status.isConfigured -> AurumTheme.colors.mixed
                                status.lastError != null -> AurumTheme.colors.bearish
                                status.lastSyncEpochMs != null -> AurumTheme.colors.bullish
                                else -> AurumTheme.colors.neutral
                            }
                            val icon = when {
                                !status.isConfigured -> Icons.Rounded.SettingsEthernet
                                status.lastError != null -> Icons.Rounded.ErrorOutline
                                else -> Icons.Rounded.CheckCircle
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(status.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(status.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = status.lastError ?: if (status.lastSyncEpochMs != null) {
                                            "${status.endpointSummary} · ${TimezoneUtils.formatRelativeAge(status.lastSyncEpochMs, nowEpochMs)}"
                                        } else {
                                            status.endpointSummary
                                        },
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = iconColor
                                    )
                                }
                            }
                            if (idx < displayList.lastIndex) {
                                HorizontalDivider(color = AurumTheme.colors.borderSubtle)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = AurumTheme.colors.borderSubtle)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.aboutTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = AurumTheme.colors.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Primary live feed: Biquote multi-currency economic calendar API (keyless, Actual/Forecast/Previous/Revised across USD, EUR, GBP, JPY, AUD, NZD, CAD, CHF, CNY). Fallback: FairEconomy weekly JSON export (5-min rate-limit guard). Official U.S. release baseline: U.S. BLS API.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumTheme.colors.textMuted
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun settingsChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
