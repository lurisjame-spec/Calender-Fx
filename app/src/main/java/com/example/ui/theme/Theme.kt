package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AurumSemanticColors(
    val bullish: Color,
    val bullishBg: Color,
    val bearish: Color,
    val bearishBg: Color,
    val mixed: Color,
    val mixedBg: Color,
    val live: Color,
    val liveBg: Color,
    val neutral: Color,
    val neutralBg: Color,
    val goldHighlight: Color,
    val borderSubtle: Color,
    val textMuted: Color
)

private val DarkSemanticColors = AurumSemanticColors(
    bullish = SignalBullish,
    bullishBg = SignalBullishBg,
    bearish = SignalBearish,
    bearishBg = SignalBearishBg,
    mixed = SignalMixed,
    mixedBg = SignalMixedBg,
    live = SignalLive,
    liveBg = SignalLiveBg,
    neutral = SignalNeutral,
    neutralBg = SignalNeutralBg,
    goldHighlight = ChampagneGold,
    borderSubtle = TerminalBorder,
    textMuted = TerminalTextMuted
)

private val LightSemanticColors = AurumSemanticColors(
    bullish = Color(0xFF157A49),
    bullishBg = Color(0xFFE1F3EA),
    bearish = Color(0xFFB42B2B),
    bearishBg = Color(0xFFFBE6E6),
    mixed = Color(0xFF9C6607),
    mixedBg = Color(0xFFFAF0DB),
    live = Color(0xFF0E7471),
    liveBg = Color(0xFFDDF1F0),
    neutral = Color(0xFF565D6A),
    neutralBg = Color(0xFFEAECEF),
    goldHighlight = Color(0xFF8E6D08),
    borderSubtle = LightBorder,
    textMuted = Color(0xFF6B707B)
)

val LocalAurumColors = staticCompositionLocalOf { DarkSemanticColors }

private val AmoledColorScheme = darkColorScheme(
    primary = BullionGold,
    onPrimary = Color(0xFF161100),
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = GoldOnContainer,
    secondary = ChampagneGold,
    onSecondary = Color(0xFF1A1402),
    secondaryContainer = ObsidianHigh,
    onSecondaryContainer = TerminalTextPrimary,
    tertiary = SignalLive,
    onTertiary = Color(0xFF042020),
    background = AmoledBlack,
    onBackground = TerminalTextPrimary,
    surface = ObsidianSurface,
    onSurface = TerminalTextPrimary,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = TerminalTextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = ObsidianLow,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianHigh,
    surfaceContainerHighest = ObsidianHighest,
    outline = TerminalBorderStrong,
    outlineVariant = TerminalBorder,
    error = SignalBearish,
    onError = Color(0xFF2E0808)
)

private val LightColorScheme = lightColorScheme(
    primary = LightGoldPrimary,
    onPrimary = Color.White,
    primaryContainer = LightGoldContainer,
    onPrimaryContainer = Color(0xFF2A1E00),
    secondary = AntiqueGold,
    onSecondary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightContainer,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightContainer,
    surfaceContainerHigh = LightContainerHigh,
    surfaceContainerHighest = LightContainerHigh,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = Color(0xFFB42B2B),
    onError = Color.White
)

private val AurumShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun AurumIntelligenceTheme(
    darkTheme: Boolean = true,
    isMyanmar: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AmoledColorScheme else LightColorScheme
    val semantics = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val typography = buildAurumTypography(isMyanmar = isMyanmar)

    CompositionLocalProvider(LocalAurumColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AurumShapes,
            content = content
        )
    }
}

object AurumTheme {
    val colors: AurumSemanticColors
        @Composable get() = LocalAurumColors.current
}
