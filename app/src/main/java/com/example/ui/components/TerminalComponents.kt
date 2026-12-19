package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.intelligence.MacroSurpriseResult
import com.example.domain.intelligence.SurpriseDirection
import com.example.domain.model.AppLanguage
import com.example.domain.model.DataFreshness
import com.example.domain.model.GoldPressure
import com.example.domain.model.ImpactLevel
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.ImpactHigh
import com.example.ui.theme.ImpactHoliday
import com.example.ui.theme.ImpactLow
import com.example.ui.theme.ImpactMedium
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun TerminalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = AurumTheme.colors.borderSubtle,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content
        )
    }
}

@Composable
fun SectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(12.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.0.sp
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun ImpactBars(impact: ImpactLevel, modifier: Modifier = Modifier) {
    val activeColor = when (impact) {
        ImpactLevel.HIGH -> ImpactHigh
        ImpactLevel.MEDIUM -> ImpactMedium
        ImpactLevel.LOW -> ImpactLow
        ImpactLevel.HOLIDAY -> ImpactHoliday
    }
    val inactiveColor = AurumTheme.colors.borderSubtle
    val desc = "Impact ${impact.labelEn}"
    Row(
        modifier = modifier.semantics { contentDescription = desc },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(modifier = Modifier.width(3.dp).height(6.dp).background(activeColor, RoundedCornerShape(1.dp)))
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(9.dp)
                .background(if (impact.rank >= 2) activeColor else inactiveColor, RoundedCornerShape(1.dp))
        )
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(13.dp)
                .background(if (impact.rank >= 3) activeColor else inactiveColor, RoundedCornerShape(1.dp))
        )
    }
}

@Composable
fun ImpactFolderBadge(impact: ImpactLevel, modifier: Modifier = Modifier) {
    val bgColor = when (impact) {
        ImpactLevel.HIGH -> ImpactHigh
        ImpactLevel.MEDIUM -> ImpactMedium
        ImpactLevel.LOW -> ImpactLow
        ImpactLevel.HOLIDAY -> ImpactHoliday
    }
    val desc = "Impact ${impact.labelEn}"
    Column(
        modifier = modifier
            .semantics { contentDescription = desc }
            .width(15.dp)
    ) {
        Box(
            modifier = Modifier
                .width(7.dp)
                .height(2.5.dp)
                .background(bgColor, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
        )
        Box(
            modifier = Modifier
                .width(15.dp)
                .height(10.dp)
                .background(bgColor, RoundedCornerShape(topEnd = 2.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
        )
    }
}

@Composable
fun FreshnessBadge(
    freshness: DataFreshness,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = when (freshness) {
        DataFreshness.LIVE -> AurumTheme.colors.live to AurumTheme.colors.liveBg
        DataFreshness.CACHED -> AurumTheme.colors.mixed to AurumTheme.colors.mixedBg
        DataFreshness.OUTDATED -> AurumTheme.colors.bearish to AurumTheme.colors.bearishBg
        DataFreshness.SCHEDULED -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        DataFreshness.UNCONFIGURED, DataFreshness.UNAVAILABLE -> AurumTheme.colors.neutral to AurumTheme.colors.neutralBg
    }
    val label = if (language == AppLanguage.MYANMAR) freshness.labelMy else freshness.labelEn
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.5.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (freshness == DataFreshness.LIVE) {
            Box(modifier = Modifier.size(5.dp).background(fg, CircleShape))
        }
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun GoldPressureChip(
    pressure: GoldPressure,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val (fg, bg, icon) = when (pressure) {
        GoldPressure.POTENTIAL_BULLISH -> Triple(AurumTheme.colors.bullish, AurumTheme.colors.bullishBg, Icons.AutoMirrored.Rounded.TrendingUp)
        GoldPressure.POTENTIAL_BEARISH -> Triple(AurumTheme.colors.bearish, AurumTheme.colors.bearishBg, Icons.AutoMirrored.Rounded.TrendingDown)
        GoldPressure.MIXED_UNCERTAIN -> Triple(AurumTheme.colors.mixed, AurumTheme.colors.mixedBg, Icons.AutoMirrored.Rounded.TrendingFlat)
        GoldPressure.AWAITING_REACTION -> Triple(AurumTheme.colors.neutral, AurumTheme.colors.neutralBg, Icons.Rounded.Schedule)
    }
    val label = if (language == AppLanguage.MYANMAR) pressure.labelMy else pressure.labelEn
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TerminalNoticeBanner(
    text: String,
    accent: Color = AurumTheme.colors.mixed,
    background: Color = AurumTheme.colors.mixedBg,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(0.75.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(imageVector = Icons.Rounded.Info, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = accent)
    }
}

@Composable
fun SurpriseBadge(
    result: MacroSurpriseResult,
    showBasis: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = when (result.direction) {
        SurpriseDirection.HOT_UPSIDE -> AurumTheme.colors.bearish to AurumTheme.colors.bearishBg
        SurpriseDirection.COOL_DOWNSIDE -> AurumTheme.colors.bullish to AurumTheme.colors.bullishBg
        SurpriseDirection.BEAT -> AurumTheme.colors.mixed to AurumTheme.colors.mixedBg
        SurpriseDirection.MISS -> AurumTheme.colors.live to AurumTheme.colors.liveBg
        SurpriseDirection.INLINE -> AurumTheme.colors.neutral to AurumTheme.colors.neutralBg
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.75.dp, fg.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = if (showBasis) "${result.badgeText} ${result.basisLabel}" else result.badgeText,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
