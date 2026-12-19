package com.example.ui.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AurumStrings
import com.example.core.time.TimezoneUtils
import com.example.domain.intelligence.GoldIntelligenceEngine
import com.example.domain.intelligence.MacroSurpriseDetector
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTimezone
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventJournalEntry
import com.example.domain.model.MarketQuote
import com.example.ui.components.GoldPressureChip
import com.example.ui.components.ImpactBars
import com.example.ui.components.SurpriseBadge
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily

private val REACTION_TAGS = listOf(
    "Bullish Spike",
    "Bearish Drop",
    "Whipsaw",
    "Muted",
    "Fade / Reversal"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailSheet(
    event: EconomicEvent,
    quotes: List<MarketQuote>,
    journalEntry: EventJournalEntry?,
    surpriseThresholdPct: Double,
    strings: AurumStrings,
    language: AppLanguage,
    timezone: AppTimezone,
    nowEpochMs: Long,
    onDismiss: () -> Unit,
    onToggleAlert: (Boolean) -> Unit,
    onSaveJournal: (reactionTag: String, spreadNote: String, takeawayNote: String) -> Unit,
    onDeleteJournal: () -> Unit,
    onOpenInIntelligence: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val analysis = remember(event, quotes) { GoldIntelligenceEngine.analyze(event, quotes) }
    val surprise = remember(event, surpriseThresholdPct) {
        MacroSurpriseDetector.evaluate(event, surpriseThresholdPct)
    }

    var selectedTag by remember(event.id, journalEntry?.updatedAtEpochMs) {
        mutableStateOf(journalEntry?.observedReactionTag ?: REACTION_TAGS.first())
    }
    var spreadNote by remember(event.id, journalEntry?.updatedAtEpochMs) {
        mutableStateOf(journalEntry?.spreadSlippageNote.orEmpty())
    }
    var takeawayNote by remember(event.id, journalEntry?.updatedAtEpochMs) {
        mutableStateOf(journalEntry?.takeawayNote.orEmpty())
    }
    var journalSavedFlash by remember(event.id) { mutableStateOf(false) }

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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImpactBars(event.impact)
                    Text(
                        text = "${event.countryCode} · ${event.currency} · ${event.impact.labelEn}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = TimezoneUtils.formatCountdown(event.releaseTimeEpochMs, nowEpochMs),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (language == AppLanguage.MYANMAR) event.titleMy else event.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${TimezoneUtils.formatDateTime(event.releaseTimeEpochMs, timezone)} · ${event.source}",
                style = MaterialTheme.typography.bodySmall,
                color = AurumTheme.colors.textMuted
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox(strings.actual, event.actualValue ?: "—", Modifier.weight(1f), highlight = event.actualValue != null)
                MetricBox(strings.forecast, event.forecastValue ?: "—", Modifier.weight(1f))
                MetricBox(strings.previous, event.previousValue ?: "—", Modifier.weight(1f))
                MetricBox(strings.revised, event.previousRevisedValue ?: "—", Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))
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
                text = if (language == AppLanguage.MYANMAR) event.descriptionMy else event.descriptionEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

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
                        text = "Schedule pre-release & release window notifications",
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

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = AurumTheme.colors.borderSubtle)
            Spacer(modifier = Modifier.height(12.dp))

            // Post-News Review & Volatility Journal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (language == AppLanguage.MYANMAR) "ပွဲအပြီး Review နှင့် မှတ်တမ်း" else "POST-NEWS VOLATILITY JOURNAL",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.8.sp
                )
                if (journalEntry != null) {
                    TextButton(
                        onClick = {
                            onDeleteJournal()
                            spreadNote = ""
                            takeawayNote = ""
                            journalSavedFlash = false
                        },
                        modifier = Modifier.testTag("journal_delete_button")
                    ) {
                        Text("Delete", color = AurumTheme.colors.bearish, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                REACTION_TAGS.forEach { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = {
                            selectedTag = tag
                            journalSavedFlash = false
                        },
                        label = { Text(tag, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier.testTag("journal_tag_${tag.lowercase().replace(" ", "_").replace("/", "")}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = spreadNote,
                onValueChange = {
                    spreadNote = it
                    journalSavedFlash = false
                },
                label = { Text("Spread / Slippage Observed") },
                placeholder = { Text("e.g. XAU spread widened to $1.40 for 2m") },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = AurumTheme.colors.borderSubtle
                ),
                modifier = Modifier.fillMaxWidth().testTag("journal_spread_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = takeawayNote,
                onValueChange = {
                    takeawayNote = it
                    journalSavedFlash = false
                },
                label = { Text("Volatility Takeaway / Execution Note") },
                placeholder = { Text("e.g. Initial spike faded once 10Y real yield reversed.") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = AurumTheme.colors.borderSubtle
                ),
                modifier = Modifier.fillMaxWidth().testTag("journal_takeaway_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (journalSavedFlash) "Saved to local journal." else "Stored locally in Room database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (journalSavedFlash) AurumTheme.colors.bullish else AurumTheme.colors.textMuted,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        onSaveJournal(selectedTag, spreadNote, takeawayNote)
                        journalSavedFlash = true
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(48.dp).testTag("journal_save_button")
                ) {
                    Text(if (journalEntry != null) "Update Note" else "Save Note")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Close")
                }
                Button(
                    onClick = onOpenInIntelligence,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("detail_open_intel_button")
                ) {
                    Text("Open Full Intel")
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(label.uppercase(), fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = AurumTheme.colors.textMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (highlight) AurumTheme.colors.live else MaterialTheme.colorScheme.onSurface
        )
    }
}
