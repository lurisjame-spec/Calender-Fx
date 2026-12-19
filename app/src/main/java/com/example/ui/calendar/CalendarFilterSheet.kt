package com.example.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppLanguage
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactLevel
import com.example.ui.CalendarFilterState
import com.example.ui.components.ImpactFolderBadge
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily

val MAJOR_FX_CURRENCIES = listOf("USD", "EUR", "GBP", "JPY", "AUD", "NZD", "CAD", "CHF", "CNY")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarFilterSheet(
    filter: CalendarFilterState,
    availableCurrencies: List<String>,
    language: AppLanguage,
    onToggleCurrency: (String) -> Unit,
    onSetCurrencies: (Set<String>) -> Unit,
    onToggleImpact: (ImpactLevel) -> Unit,
    onSetImpacts: (Set<ImpactLevel>) -> Unit,
    onSelectCategory: (EventCategory?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currencyList = (MAJOR_FX_CURRENCIES + availableCurrencies).distinct()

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
                Text(
                    text = if (language == AppLanguage.MYANMAR) "ပြက္ခဒိန် စစ်ထုတ်မှုများ" else "CALENDAR FILTERS",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.0.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("filter_sheet_reset_button")
                ) {
                    Text("Reset All")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "EXPECTED IMPACT",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImpactLevel.entries.forEach { impact ->
                    val selected = filter.selectedImpacts.isEmpty() || impact in filter.selectedImpacts
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { onToggleImpact(impact) }
                            .testTag("filter_impact_${impact.name.lowercase()}"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else AurumTheme.colors.borderSubtle
                        )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            ImpactFolderBadge(impact = impact)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = impact.labelEn,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else AurumTheme.colors.textMuted
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onSetImpacts(setOf(ImpactLevel.HIGH)) }) {
                    Text("High Only", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { onSetImpacts(setOf(ImpactLevel.HIGH, ImpactLevel.MEDIUM)) }) {
                    Text("High + Med", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { onSetImpacts(emptySet()) }) {
                    Text("Show All", style = MaterialTheme.typography.labelMedium)
                }
            }

            HorizontalDivider(color = AurumTheme.colors.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CURRENCIES",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = AurumTheme.colors.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onSetCurrencies(emptySet()) }) {
                        Text("All", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = { onSetCurrencies(setOf("USD")) }) {
                        Text("USD", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = { onSetCurrencies(setOf("USD", "EUR", "GBP", "JPY")) }) {
                        Text("G4", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                currencyList.forEach { code ->
                    val isSelected = filter.selectedCurrencies.isEmpty() || code in filter.selectedCurrencies
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { onToggleCurrency(code) }
                            .testTag("filter_currency_${code.lowercase()}"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else AurumTheme.colors.borderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        currencyAccentColor(code),
                                        RoundedCornerShape(50)
                                    )
                            )
                            Text(
                                text = code,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else AurumTheme.colors.textMuted
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = AurumTheme.colors.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

            Text(
                text = "EVENT CATEGORY",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = filter.selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All Categories") },
                    colors = filterSheetChipColors()
                )
                EventCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = filter.selectedCategory == cat,
                        onClick = { onSelectCategory(if (filter.selectedCategory == cat) null else cat) },
                        label = { Text(if (language == AppLanguage.MYANMAR) cat.labelMy else cat.labelEn) },
                        colors = filterSheetChipColors()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("filter_sheet_apply_button")
                ) {
                    Text("Apply")
                }
            }
        }
    }
}

@Composable
private fun filterSheetChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
