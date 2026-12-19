package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AppTimezone
import com.example.domain.model.ImpactLevel
import com.example.domain.model.UserPreferencesState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aurumDataStore: DataStore<Preferences> by preferencesDataStore(name = "aurum_preferences")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val TIMEZONE = stringPreferencesKey("timezone")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIGH_IMPACT_ONLY_ALERTS = booleanPreferencesKey("high_impact_only_alerts")
        val USD_ONLY_ALERTS = booleanPreferencesKey("usd_only_alerts")
        val ALERT_CPI_PCE = booleanPreferencesKey("alert_cpi_pce")
        val ALERT_NFP = booleanPreferencesKey("alert_nfp")
        val ALERT_FOMC = booleanPreferencesKey("alert_fomc")
        val ALERT_POWELL = booleanPreferencesKey("alert_powell")
        val ALERT_60M = booleanPreferencesKey("alert_60m")
        val ALERT_30M = booleanPreferencesKey("alert_30m")
        val ALERT_15M = booleanPreferencesKey("alert_15m")
        val ALERT_5M = booleanPreferencesKey("alert_5m")
        val ALERT_ON_RELEASE = booleanPreferencesKey("alert_on_release")
        val ALERT_MACRO_SURPRISE = booleanPreferencesKey("alert_macro_surprise")
        val SURPRISE_THRESHOLD_PCT = doublePreferencesKey("surprise_threshold_pct")
        val CUSTOM_PROXY_BASE_URL = stringPreferencesKey("custom_proxy_base_url")
        val SYNC_INTERVAL_HOURS = intPreferencesKey("sync_interval_hours")
        val AUTO_SYNC_RECONNECT = booleanPreferencesKey("auto_sync_reconnect")
        val LAST_FULL_SYNC_MS = longPreferencesKey("last_full_sync_ms")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val DEFAULT_COUNTRY = stringPreferencesKey("default_country")
        val DEFAULT_IMPACT = stringPreferencesKey("default_impact")
    }

    val preferencesFlow: Flow<UserPreferencesState> = context.aurumDataStore.data.map { prefs ->
        UserPreferencesState(
            language = AppLanguage.entries.find { it.code == prefs[Keys.LANGUAGE] } ?: AppLanguage.ENGLISH,
            timezone = AppTimezone.entries.find { it.id == prefs[Keys.TIMEZONE] } ?: AppTimezone.DEVICE_LOCAL,
            themeMode = AppThemeMode.entries.find { it.id == prefs[Keys.THEME_MODE] } ?: AppThemeMode.AMOLED_DARK,
            highImpactOnlyAlerts = prefs[Keys.HIGH_IMPACT_ONLY_ALERTS] ?: true,
            usdOnlyAlerts = prefs[Keys.USD_ONLY_ALERTS] ?: true,
            alertCpiPce = prefs[Keys.ALERT_CPI_PCE] ?: true,
            alertNfp = prefs[Keys.ALERT_NFP] ?: true,
            alertFomc = prefs[Keys.ALERT_FOMC] ?: true,
            alertPowell = prefs[Keys.ALERT_POWELL] ?: true,
            alert60m = prefs[Keys.ALERT_60M] ?: true,
            alert30m = prefs[Keys.ALERT_30M] ?: false,
            alert15m = prefs[Keys.ALERT_15M] ?: true,
            alert5m = prefs[Keys.ALERT_5M] ?: true,
            alertOnRelease = prefs[Keys.ALERT_ON_RELEASE] ?: true,
            alertMacroSurprise = prefs[Keys.ALERT_MACRO_SURPRISE] ?: true,
            surpriseThresholdPct = prefs[Keys.SURPRISE_THRESHOLD_PCT] ?: 0.2,
            customProxyBaseUrl = prefs[Keys.CUSTOM_PROXY_BASE_URL].orEmpty(),
            syncIntervalHours = prefs[Keys.SYNC_INTERVAL_HOURS] ?: 6,
            autoSyncOnReconnect = prefs[Keys.AUTO_SYNC_RECONNECT] ?: true,
            defaultCurrency = prefs[Keys.DEFAULT_CURRENCY] ?: "USD",
            defaultCountry = prefs[Keys.DEFAULT_COUNTRY] ?: "US",
            defaultImpact = ImpactLevel.entries.find { it.name == prefs[Keys.DEFAULT_IMPACT] } ?: ImpactLevel.HIGH
        )
    }

    val lastFullSyncFlow: Flow<Long?> = context.aurumDataStore.data.map { it[Keys.LAST_FULL_SYNC_MS] }

    suspend fun setLanguage(language: AppLanguage) {
        context.aurumDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setTimezone(timezone: AppTimezone) {
        context.aurumDataStore.edit { it[Keys.TIMEZONE] = timezone.id }
    }

    suspend fun setThemeMode(themeMode: AppThemeMode) {
        context.aurumDataStore.edit { it[Keys.THEME_MODE] = themeMode.id }
    }

    suspend fun setSyncIntervalHours(hours: Int) {
        context.aurumDataStore.edit { it[Keys.SYNC_INTERVAL_HOURS] = hours.coerceIn(1, 24) }
    }

    suspend fun setLastFullSync(epochMs: Long) {
        context.aurumDataStore.edit { it[Keys.LAST_FULL_SYNC_MS] = epochMs }
    }

    suspend fun setDefaultImpact(impact: ImpactLevel) {
        context.aurumDataStore.edit { it[Keys.DEFAULT_IMPACT] = impact.name }
    }

    suspend fun setCustomProxyBaseUrl(url: String) {
        context.aurumDataStore.edit { it[Keys.CUSTOM_PROXY_BASE_URL] = url.trim() }
    }

    suspend fun setSurpriseThresholdPct(threshold: Double) {
        context.aurumDataStore.edit { it[Keys.SURPRISE_THRESHOLD_PCT] = threshold.coerceIn(0.05, 5.0) }
    }

    suspend fun updateBoolean(keyName: String, value: Boolean) {
        context.aurumDataStore.edit { prefs ->
            when (keyName) {
                "highImpactOnly" -> prefs[Keys.HIGH_IMPACT_ONLY_ALERTS] = value
                "usdOnly" -> prefs[Keys.USD_ONLY_ALERTS] = value
                "cpiPce" -> prefs[Keys.ALERT_CPI_PCE] = value
                "nfp" -> prefs[Keys.ALERT_NFP] = value
                "fomc" -> prefs[Keys.ALERT_FOMC] = value
                "powell" -> prefs[Keys.ALERT_POWELL] = value
                "a60m" -> prefs[Keys.ALERT_60M] = value
                "a30m" -> prefs[Keys.ALERT_30M] = value
                "a15m" -> prefs[Keys.ALERT_15M] = value
                "a5m" -> prefs[Keys.ALERT_5M] = value
                "onRelease" -> prefs[Keys.ALERT_ON_RELEASE] = value
                "macroSurprise" -> prefs[Keys.ALERT_MACRO_SURPRISE] = value
                "autoSyncReconnect" -> prefs[Keys.AUTO_SYNC_RECONNECT] = value
            }
        }
    }
}
