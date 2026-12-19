package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.HistoricalRelease
import com.example.domain.model.MarketQuote
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun TreasuryYieldBarChart(
    quotes: List<MarketQuote>,
    modifier: Modifier = Modifier
) {
    val us2y = quotes.find { it.symbol == "US2Y" }?.value
    val us10y = quotes.find { it.symbol == "US10Y" }?.value
    val real10y = quotes.find { it.symbol == "US10Y_REAL" }?.value

    val items = listOf(
        Triple("2Y NOM", us2y, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
        Triple("10Y NOM", us10y, MaterialTheme.colorScheme.primary),
        Triple("10Y TIPS", real10y, AurumTheme.colors.live)
    )
    val values = items.mapNotNull { it.second }
    if (values.isEmpty()) {
        Text(
            text = "Treasury yield curve awaiting initial live sync.",
            style = MaterialTheme.typography.bodySmall,
            color = AurumTheme.colors.textMuted,
            modifier = modifier.padding(vertical = 8.dp)
        )
        return
    }

    val maxVal = (values.maxOrNull() ?: 5.0).coerceAtLeast(1.0) * 1.18
    val gridColor = AurumTheme.colors.borderSubtle
    val spread = if (us10y != null && us2y != null) (us10y - us2y) * 100.0 else null

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "U.S. TREASURY CURVE SNAPSHOT",
                style = MaterialTheme.typography.labelSmall,
                color = AurumTheme.colors.textMuted
            )
            if (spread != null) {
                val spreadColor = if (spread >= 0) AurumTheme.colors.bullish else AurumTheme.colors.bearish
                Text(
                    text = String.format(Locale.US, "2s10s: %+.0f bps", spread),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = spreadColor
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val h = size.height
            val w = size.width
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            listOf(0.25f, 0.6f, 1.0f).forEach { frac ->
                val y = h * frac
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f,
                    pathEffect = if (frac < 1.0f) dash else null
                )
            }
            val slotW = w / items.size
            val barW = slotW * 0.42f
            items.forEachIndexed { idx, (_, value, color) ->
                if (value != null && value >= 0.0) {
                    val barH = ((value / maxVal) * (h - 8f)).toFloat().coerceAtLeast(6f)
                    val x = slotW * idx + (slotW - barW) / 2f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEach { (label, value, color) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = value?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (value != null) color else AurumTheme.colors.textMuted
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumTheme.colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
fun HistoricalSeriesChart(
    releases: List<HistoricalRelease>,
    modifier: Modifier = Modifier
) {
    val chronological = releases.reversed()
    val numericPoints = chronological.mapNotNull { rel ->
        rel.actual?.replace(",", "")?.toDoubleOrNull()?.let { rel to it }
    }
    if (numericPoints.size < 2) {
        Text(
            text = "Sync online to plot verified historical BLS series observations.",
            style = MaterialTheme.typography.bodySmall,
            color = AurumTheme.colors.textMuted,
            modifier = modifier.padding(vertical = 18.dp)
        )
        return
    }

    val minVal = numericPoints.minOf { it.second }
    val maxVal = numericPoints.maxOf { it.second }
    val span = (maxVal - minVal).takeIf { it > 0.0001 } ?: 1.0
    val lineColor = MaterialTheme.colorScheme.primary
    val bgNodeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = AurumTheme.colors.borderSubtle

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format(Locale.US, "HIGH %.2f", maxVal),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )
            Text(
                text = String.format(Locale.US, "LOW %.2f", minVal),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val w = size.width
            val h = size.height
            val padX = 14f
            val padY = 16f
            val usableW = (w - padX * 2).coerceAtLeast(1f)
            val usableH = (h - padY * 2).coerceAtLeast(1f)

            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = padY + usableH * frac
                drawLine(gridColor, Offset(padX, y), Offset(w - padX, y), 1f, pathEffect = if (frac < 1f) dash else null)
            }

            val path = Path()
            val coords = numericPoints.mapIndexed { idx, (_, value) ->
                val x = padX + (idx.toFloat() / (numericPoints.size - 1)) * usableW
                val normY = ((value - minVal) / span).toFloat()
                val y = padY + usableH * (1f - normY)
                Offset(x, y)
            }

            coords.forEachIndexed { idx, pt ->
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }

            // Soft gold area fill
            val fillPath = Path().apply {
                addPath(path)
                lineTo(coords.last().x, h - padY)
                lineTo(coords.first().x, h - padY)
                close()
            }
            drawPath(fillPath, color = lineColor.copy(alpha = 0.12f))
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )

            coords.forEachIndexed { idx, pt ->
                val isLast = idx == coords.lastIndex
                drawCircle(color = bgNodeColor, radius = if (isLast) 8f else 5.5f, center = pt)
                drawCircle(color = lineColor, radius = if (isLast) 5.5f else 3.5f, center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = numericPoints.first().first.releaseDate,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = AurumTheme.colors.textMuted
            )
            Text(
                text = numericPoints.last().first.releaseDate,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = lineColor
            )
        }
    }
}
