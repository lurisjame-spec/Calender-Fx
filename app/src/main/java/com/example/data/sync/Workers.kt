package com.example.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.AurumApplication
import com.example.core.time.TimezoneUtils
import com.example.domain.model.EconomicEvent
import com.example.domain.model.ImpactLevel
import com.example.domain.model.UserPreferencesState
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as AurumApplication).container
        val summary = container.repository.synchronizeAll()
        val prefs = container.preferences.preferencesFlow.first()
        val events = container.database.eventDao().getAllOnce().map {
            EconomicEvent(
                id = it.id, seriesCode = it.seriesCode, title = it.title, titleMy = it.titleMy,
                country = it.country, countryCode = it.countryCode, currency = it.currency,
                category = com.example.domain.model.EventCategory.entries.find { c -> c.name == it.categoryName } ?: com.example.domain.model.EventCategory.ECONOMIC_GROWTH,
                impact = ImpactLevel.entries.find { im -> im.name == it.impactName } ?: ImpactLevel.MEDIUM,
                releaseTimeEpochMs = it.releaseTimeEpochMs, actualValue = it.actualValue,
                forecastValue = it.forecastValue, previousValue = it.previousValue,
                previousRevisedValue = it.previousRevisedValue, unit = it.unit,
                descriptionEn = it.descriptionEn, descriptionMy = it.descriptionMy,
                source = it.source, isLiveVerified = it.isLiveVerified,
                observedXauReaction = it.observedXauReaction, observedDxyReaction = it.observedDxyReaction,
                observedUs10yReaction = it.observedUs10yReaction, observedRealYieldReaction = it.observedRealYieldReaction,
                lastSyncedEpochMs = it.lastSyncedEpochMs, alertEnabled = it.alertEnabled
            )
        }
        AlertScheduler.scheduleUpcomingAlerts(applicationContext, events, prefs)
        return if (summary.isOffline) Result.retry() else Result.success()
    }
}

class EventAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val eventId = inputData.getString("event_id") ?: return Result.failure()
        val triggerType = inputData.getString("trigger_type") ?: "ALERT"
        val title = inputData.getString("title") ?: "Gold Macro Alert"
        val body = inputData.getString("body") ?: "Upcoming economic release."
        val isRelease = inputData.getBoolean("is_release", false)

        val container = (applicationContext as AurumApplication).container
        NotificationHelper.sendDeduplicatedAlert(
            context = applicationContext,
            database = container.database,
            eventId = eventId,
            triggerType = triggerType,
            title = title,
            body = body,
            channelId = if (isRelease) NotificationHelper.CHANNEL_RELEASES else NotificationHelper.CHANNEL_ALERTS
        )
        return Result.success()
    }
}

object AlertScheduler {
    private const val PERIODIC_SYNC_WORK = "aurum_periodic_sync"

    fun configurePeriodicSync(context: Context, intervalHours: Int) {
        val wm = try {
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<SyncWorker>(intervalHours.toLong().coerceAtLeast(1L), TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(
            PERIODIC_SYNC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun scheduleUpcomingAlerts(
        context: Context,
        events: List<EconomicEvent>,
        prefs: UserPreferencesState
    ) {
        val wm = try {
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            return
        }
        val now = System.currentTimeMillis()
        val maxLookahead = now + TimeUnit.DAYS.toMillis(7)

        val offsets = buildList {
            if (prefs.alert60m) add(60L to "PRE_60M")
            if (prefs.alert30m) add(30L to "PRE_30M")
            if (prefs.alert15m) add(15L to "PRE_15M")
            if (prefs.alert5m) add(5L to "PRE_5M")
            if (prefs.alertOnRelease) add(0L to "ON_RELEASE")
        }

        events.filter { it.releaseTimeEpochMs in now..maxLookahead }.forEach { event ->
            if (!shouldAlertFor(event, prefs)) return@forEach
            val timeStr = TimezoneUtils.formatDateTime(event.releaseTimeEpochMs, prefs.timezone)
            offsets.forEach { (minutesBefore, tag) ->
                val triggerAt = event.releaseTimeEpochMs - TimeUnit.MINUTES.toMillis(minutesBefore)
                val delayMs = triggerAt - now
                if (delayMs > 10_000L) {
                    val label = if (minutesBefore == 0L) {
                        "Release Window Open: ${event.title}"
                    } else {
                        "In ${minutesBefore}m: ${event.title}"
                    }
                    val body = "${event.impact.labelEn} · ${event.currency} · Scheduled $timeStr (${event.source})"
                    val req = OneTimeWorkRequestBuilder<EventAlertWorker>()
                        .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                        .setInputData(
                            workDataOf(
                                "event_id" to event.id,
                                "trigger_type" to tag,
                                "title" to label,
                                "body" to body,
                                "is_release" to (minutesBefore == 0L)
                            )
                        )
                        .build()
                    wm.enqueueUniqueWork(
                        "alert_${event.id}_$tag",
                        ExistingWorkPolicy.KEEP,
                        req
                    )
                }
            }
        }
    }

    private fun shouldAlertFor(event: EconomicEvent, prefs: UserPreferencesState): Boolean {
        if (event.alertEnabled) return true
        if (prefs.highImpactOnlyAlerts && event.impact != ImpactLevel.HIGH) return false
        if (prefs.usdOnlyAlerts && event.currency != "USD") return false
        val t = event.title.uppercase()
        return when {
            "CPI" in t || "PCE" in t -> prefs.alertCpiPce
            "PAYROLL" in t || "NFP" in t -> prefs.alertNfp
            "POWELL" in t -> prefs.alertPowell
            "FOMC" in t -> prefs.alertFomc
            else -> prefs.highImpactOnlyAlerts && event.impact == ImpactLevel.HIGH
        }
    }
}
