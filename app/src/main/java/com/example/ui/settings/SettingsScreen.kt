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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.ui.ProxyTestUiState
import com.example.ui.components.SectionLabel
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalNoticeBanner
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun SettingsScreen(
    strings: AurumStrings,
    prefs: UserPreferencesState,
    providerStatuses: List<ApiProviderStatus>,
    proxyTestState: ProxyTestUiState,
    lastFullSyncMs: Long?,
    nowEpochMs: Long,
    onLanguageChange: (AppLanguage) -> Unit,
    onTimezoneChange: (AppTimezone) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onTogglePref: (String, Boolean) -> Unit,
    onSurpriseThresholdChange: (Double) -> Unit,
    onSaveProxyUrl: (String) -> Unit,
    onTestProxyUrl: (String) -> Unit,
    onClearProxyTestState: () -> Unit,
    onSyncIntervalChange: (Int) -> Unit,
    onManualSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var notifGranted by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }
    var proxyInput by remember(prefs.customProxyBaseUrl) { mutableStateOf(prefs.customProxyBaseUrl) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = strings.navSettings.uppercase(),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 1.2.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Language & Appearance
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
        }

        // Notification Preferences & Permission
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
                SettingToggleRow("CPI / Core PCE Alerts", prefs.alertCpiPce) { onTogglePref("cpiPce", it) }
                SettingToggleRow("Nonfarm Payrolls (NFP) Alerts", prefs.alertNfp) { onTogglePref("nfp", it) }
                SettingToggleRow("FOMC Rate / Minutes Alerts", prefs.alertFomc) { onTogglePref("fomc", it) }
                SettingToggleRow("Jerome Powell Speech Alerts", prefs.alertPowell) { onTogglePref("powell", it) }
                HorizontalDivider(color = AurumTheme.colors.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                Text(
                    text = "PRE-RELEASE & RESULT TRIGGERS",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = AurumTheme.colors.textMuted
                )
                SettingToggleRow("60 minutes before", prefs.alert60m) { onTogglePref("a60m", it) }
                SettingToggleRow("30 minutes before", prefs.alert30m) { onTogglePref("a30m", it) }
                SettingToggleRow("15 minutes before", prefs.alert15m) { onTogglePref("a15m", it) }
                SettingToggleRow("5 minutes before", prefs.alert5m) { onTogglePref("a5m", it) }
                SettingToggleRow("At release window open", prefs.alertOnRelease) { onTogglePref("onRelease", it) }
                HorizontalDivider(color = AurumTheme.colors.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                SettingToggleRow("Macro Surprise Alerts", prefs.alertMacroSurprise) { onTogglePref("macroSurprise", it) }
                if (prefs.alertMacroSurprise) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "SURPRISE THRESHOLD (Δ vs Fcst / Prev)",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = AurumTheme.colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.1, 0.2, 0.5, 1.0).forEach { threshold ->
                            FilterChip(
                                selected = prefs.surpriseThresholdPct == threshold,
                                onClick = { onSurpriseThresholdChange(threshold) },
                                label = { Text("$threshold%") },
                                colors = settingsChipColors(),
                                modifier = Modifier.testTag("settings_surprise_${threshold.toString().replace(".", "_")}")
                            )
                        }
                    }
                }
            }
        }

        // Live Market Proxy URL (public HTTPS endpoint only — no API keys stored in app)
        item {
            TerminalCard {
                SectionLabel(title = "LIVE MARKET PROXY URL")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Point to your deployed HTTPS proxy (/proxy/cloudflare-worker) for live XAUUSD, DXY, T10YIE & DFEDTARU. Keep all vendor API keys strictly inside Worker secrets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AurumTheme.colors.textMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = proxyInput,
                    onValueChange = {
                        proxyInput = it
                        if (proxyTestState !is ProxyTestUiState.Idle) onClearProxyTestState()
                    },
                    label = { Text("Public HTTPS Proxy Base URL") },
                    placeholder = { Text("https://aurum-market-proxy.example.workers.dev") },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = AurumTheme.colors.borderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("settings_proxy_url_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveProxyUrl(proxyInput) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_proxy_save_button")
                    ) {
                        Text("Save URL")
                    }
                    OutlinedButton(
                        onClick = { onTestProxyUrl(proxyInput) },
                        enabled = proxyTestState !is ProxyTestUiState.Testing,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_proxy_test_button")
                    ) {
                        if (proxyTestState is ProxyTestUiState.Testing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testing")
                        } else {
                            Text("Test Proxy")
                        }
                    }
                }
                when (proxyTestState) {
                    is ProxyTestUiState.Success -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        TerminalNoticeBanner(
                            text = proxyTestState.message,
                            accent = AurumTheme.colors.bullish,
                            background = AurumTheme.colors.bullishBg
                        )
                    }
                    is ProxyTestUiState.Error -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        TerminalNoticeBanner(
                            text = proxyTestState.message,
                            accent = AurumTheme.colors.bearish,
                            background = AurumTheme.colors.bearishBg
                        )
                    }
                    else -> Unit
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
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sync_now_button")
                ) {
                    Text("Run Full Data Sync Now")
                }
            }
        }

        // API Provider Status
        item {
            TerminalCard {
                SectionLabel(title = strings.apiStatusTitle)
                Spacer(modifier = Modifier.height(8.dp))
                if (providerStatuses.isEmpty()) {
                    Text(
                        text = "Sync once to inspect live provider health.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumTheme.colors.textMuted
                    )
                } else {
                    providerStatuses.forEachIndexed { idx, status ->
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
                                    text = status.lastError ?: if (!status.isConfigured) {
                                        "Optional — ${status.endpointSummary}"
                                    } else {
                                        "Synced ${TimezoneUtils.formatRelativeAge(status.lastSyncEpochMs, nowEpochMs)}"
                                    },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = iconColor
                                )
                            }
                        }
                        if (idx < providerStatuses.lastIndex) {
                            HorizontalDivider(color = AurumTheme.colors.borderSubtle)
                        }
                    }
                }
            }
        }

        // Data Sources & About
        item {
            TerminalCard {
                SectionLabel(title = strings.dataSourcesTitle)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• U.S. Dept. of the Treasury (Daily Par & TIPS Real Yield Curves)\n" +
                        "• U.S. Bureau of Labor Statistics (Public Data API v1/v2)\n" +
                        "• Federal Reserve Board (Official Monetary Policy & Speeches RSS)\n" +
                        "• Optional: FRED API (DTWEXBGS, T10YIE, DFEDTARU), BEA API\n" +
                        "• Live XAUUSD/DXY Proxy: /proxy/cloudflare-worker (HTTPS)\n" +
                        "• AI Commentary: Gemini via Firebase AI Logic (App Check)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    text = "Aurum Intelligence is an analytical macroeconomic terminal for Gold (XAUUSD) traders. It does not execute trades or issue Buy/Sell signals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AurumTheme.colors.textMuted
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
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
