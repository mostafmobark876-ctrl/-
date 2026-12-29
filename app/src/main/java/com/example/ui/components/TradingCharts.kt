package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.formatPrice
import com.example.domain.model.OhlcCandle
import com.example.domain.model.VolatilityLevel
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberRisk
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanAi
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SparklineChart(
    prices: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
) {
    val lineColor = if (isPositive) EmeraldBull else CrimsonBear
    Canvas(modifier = modifier) {
        if (prices.size < 2) return@Canvas
        val minVal = prices.minOrNull() ?: 0.0
        val maxVal = prices.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).coerceAtLeast(minVal * 0.001 + 1e-9)

        val stepX = size.width / (prices.size - 1).coerceAtLeast(1)
        val path = Path()
        val fillPath = Path()

        prices.forEachIndexed { index, price ->
            val x = index * stepX
            val normalizedY = ((price - minVal) / range).toFloat()
            val y = size.height - (normalizedY * size.height * 0.85f) - (size.height * 0.075f)
            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
fun InteractiveCandleRiskChart(
    candles: List<OhlcCandle>,
    sparklineFallback: List<Double>,
    currentPrice: Double,
    entryPrice: Double,
    stopLossPrice: Double,
    takeProfitPrice: Double,
    modifier: Modifier = Modifier,
) {
    val allValues = buildList {
        if (candles.isNotEmpty()) {
            candles.forEach { add(it.high); add(it.low) }
        } else {
            addAll(sparklineFallback)
        }
        add(currentPrice)
        if (entryPrice > 0.0) add(entryPrice)
        if (stopLossPrice > 0.0) add(stopLossPrice)
        if (takeProfitPrice > 0.0) add(takeProfitPrice)
    }
    val rawMin = allValues.minOrNull() ?: (currentPrice * 0.95)
    val rawMax = allValues.maxOrNull() ?: (currentPrice * 1.05)
    val padding = ((rawMax - rawMin) * 0.08).coerceAtLeast(currentPrice * 0.005)
    val minPrice = rawMin - padding
    val maxPrice = rawMax + padding
    val priceRange = (maxPrice - minPrice).coerceAtLeast(1e-6)

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateCard)
                .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 12.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val h = size.height
                val w = size.width
                fun yFor(price: Double): Float {
                    val norm = ((price - minPrice) / priceRange).toFloat().coerceIn(0f, 1f)
                    return h - (norm * h)
                }

                // Subtle horizontal grid lines
                val gridEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                for (i in 1..3) {
                    val gy = h * (i / 4f)
                    drawLine(
                        color = SlateBorder.copy(alpha = 0.6f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = gridEffect,
                    )
                }

                // Risk zone shading between Entry and SL/TP
                if (entryPrice > 0.0 && stopLossPrice > 0.0) {
                    val yEntry = yFor(entryPrice)
                    val ySl = yFor(stopLossPrice)
                    drawRect(
                        color = CrimsonBear.copy(alpha = 0.09f),
                        topLeft = Offset(0f, minOf(yEntry, ySl)),
                        size = Size(w, kotlin.math.abs(ySl - yEntry)),
                    )
                }
                if (entryPrice > 0.0 && takeProfitPrice > 0.0) {
                    val yEntry = yFor(entryPrice)
                    val yTp = yFor(takeProfitPrice)
                    drawRect(
                        color = EmeraldBull.copy(alpha = 0.09f),
                        topLeft = Offset(0f, minOf(yEntry, yTp)),
                        size = Size(w, kotlin.math.abs(yTp - yEntry)),
                    )
                }

                // Candles or fallback smooth line
                if (candles.size >= 4) {
                    val count = candles.size
                    val slotW = w / count
                    val bodyW = (slotW * 0.56f).coerceIn(3f, 18f)
                    candles.forEachIndexed { idx, c ->
                        val cx = idx * slotW + slotW / 2f
                        val isBull = c.close >= c.open
                        val color = if (isBull) EmeraldBull else CrimsonBear
                        val yHigh = yFor(c.high)
                        val yLow = yFor(c.low)
                        val yOpen = yFor(c.open)
                        val yClose = yFor(c.close)
                        drawLine(
                            color = color,
                            start = Offset(cx, yHigh),
                            end = Offset(cx, yLow),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                        val top = minOf(yOpen, yClose)
                        val bodyH = kotlin.math.abs(yClose - yOpen).coerceAtLeast(2f)
                        drawRect(
                            color = color,
                            topLeft = Offset(cx - bodyW / 2f, top),
                            size = Size(bodyW, bodyH),
                        )
                    }
                } else if (sparklineFallback.size >= 2) {
                    val step = w / (sparklineFallback.size - 1)
                    val path = Path()
                    sparklineFallback.forEachIndexed { idx, p ->
                        val x = idx * step
                        val y = yFor(p)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = CyanAi,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                // Overlay horizontal SL, Entry, TP lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                if (stopLossPrice > 0.0) {
                    val y = yFor(stopLossPrice)
                    drawLine(
                        color = CrimsonBear,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.8.dp.toPx(),
                        pathEffect = dash,
                    )
                }
                if (takeProfitPrice > 0.0) {
                    val y = yFor(takeProfitPrice)
                    drawLine(
                        color = EmeraldBull,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.8.dp.toPx(),
                        pathEffect = dash,
                    )
                }
                if (entryPrice > 0.0) {
                    val y = yFor(entryPrice)
                    drawLine(
                        color = TextPrimary.copy(alpha = 0.85f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.3.dp.toPx(),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ChartLegendPill(label = "وقف الخسارة", value = formatPrice(stopLossPrice), color = CrimsonBear)
            ChartLegendPill(label = "الدخول", value = formatPrice(entryPrice), color = TextPrimary)
            ChartLegendPill(label = "جني الأرباح", value = formatPrice(takeProfitPrice), color = EmeraldBull)
        }
    }
}

@Composable
private fun ChartLegendPill(label: String, value: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(text = value, style = NumericSmallStyle, color = color)
    }
}

@Composable
fun VolatilityBadge(level: VolatilityLevel, modifier: Modifier = Modifier) {
    val (bg, fg) = when (level) {
        VolatilityLevel.LOW -> EmeraldContainer to EmeraldBull
        VolatilityLevel.MEDIUM -> CyanContainer to CyanAi
        VolatilityLevel.HIGH -> AmberContainer to AmberRisk
        VolatilityLevel.EXTREME -> CrimsonContainer to CrimsonBear
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Text(
            text = "تقلب ${level.labelAr}",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun RiskRangeProgressBar(
    stopLossPrice: Double,
    currentPrice: Double,
    takeProfitPrice: Double,
    modifier: Modifier = Modifier,
) {
    val minBound = minOf(stopLossPrice, takeProfitPrice)
    val maxBound = maxOf(stopLossPrice, takeProfitPrice)
    val range = (maxBound - minBound).coerceAtLeast(1e-6)
    val isLong = takeProfitPrice >= stopLossPrice
    val progress = if (isLong) {
        ((currentPrice - stopLossPrice) / range).toFloat().coerceIn(0f, 1f)
    } else {
        ((stopLossPrice - currentPrice) / range).toFloat().coerceIn(0f, 1f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(CrimsonBear.copy(alpha = 0.55f), AmberRisk.copy(alpha = 0.45f), EmeraldBull.copy(alpha = 0.65f))
                    )
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = (size.width * progress).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
                drawCircle(
                    color = TextPrimary,
                    radius = 4.dp.toPx(),
                    center = Offset(x, size.height / 2f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("SL ${formatPrice(stopLossPrice)}", style = NumericSmallStyle, color = CrimsonBear)
            Text("TP ${formatPrice(takeProfitPrice)}", style = NumericSmallStyle, color = EmeraldBull)
        }
    }
}
