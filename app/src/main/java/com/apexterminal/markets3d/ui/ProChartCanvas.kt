package com.apexterminal.markets3d.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexterminal.markets3d.data.CandleBar
import com.apexterminal.markets3d.data.TechnicalAnalytics
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Institutional-grade interactive 2D Candlestick & Area Chart with touch crosshair scrubbing,
 * live SMA-20, SMA-50, Bollinger Bands envelope, Volume histogram, and RSI-14 / MACD oscillators.
 */
@Composable
fun ProFinancialChart(
    bars: List<CandleBar>,
    analytics: TechnicalAnalytics,
    isCandlestickMode: Boolean,
    showSma20: Boolean,
    showSma50: Boolean,
    showBollinger: Boolean,
    showOscillators: Boolean,
    isYield: Boolean = false,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(bars) { mutableStateOf<Int?>(null) }

    if (bars.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(TerminalColors.Surface)
                .border(1.dp, TerminalColors.Border, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Awaiting live OHLCV market bars...",
                color = TerminalColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
        }
        return
    }

    val activeBar = selectedIdx?.let { bars.getOrNull(it) } ?: bars.last()
    val overallUp = bars.last().close >= bars.first().open

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TerminalColors.Surface)
            .border(1.dp, TerminalColors.Border, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        // Crosshair / Latest OHLCV Telemetry HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeBar.label.ifBlank { "LIVE BAR" },
                color = TerminalColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OhlcBadge("O", Formatters.rawPrice(activeBar.open, isYield))
                OhlcBadge("H", Formatters.rawPrice(activeBar.high, isYield), TerminalColors.Emerald)
                OhlcBadge("L", Formatters.rawPrice(activeBar.low, isYield), TerminalColors.Crimson)
                OhlcBadge("C", Formatters.rawPrice(activeBar.close, isYield), Color.White)
            }
        }

        // Main Price + Overlays + Volume Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(225.dp)
                .pointerInput(bars) {
                    detectTapGestures { pos ->
                        val idx = ((pos.x / size.width.coerceAtLeast(1)) * bars.size).toInt().coerceIn(0, bars.lastIndex)
                        selectedIdx = if (selectedIdx == idx) null else idx
                    }
                }
                .pointerInput(bars) {
                    detectHorizontalDragGestures(
                        onDragEnd = { selectedIdx = null },
                        onDragCancel = { selectedIdx = null }
                    ) { change, _ ->
                        val idx = ((change.position.x / size.width.coerceAtLeast(1)) * bars.size).toInt().coerceIn(0, bars.lastIndex)
                        selectedIdx = idx
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val priceBottom = h * 0.78f
                val volTop = h * 0.80f

                var minP = bars.minOf { it.low }
                var maxP = bars.maxOf { it.high }
                if (showBollinger) {
                    analytics.bollingerLower.filterNotNull().minOrNull()?.let { minP = min(minP, it) }
                    analytics.bollingerUpper.filterNotNull().maxOrNull()?.let { maxP = max(maxP, it) }
                }
                val pad = (maxP - minP) * 0.06
                minP -= pad
                maxP += pad
                val range = (maxP - minP).coerceAtLeast(1e-6)
                val maxVol = bars.maxOf { it.volume }.coerceAtLeast(1.0)

                fun yForPrice(p: Double): Float = (priceBottom - ((p - minP) / range).toFloat() * (priceBottom - 8f))
                val stepX = w / bars.size.toFloat()

                // Horizontal subtle grid lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                for (g in 0..3) {
                    val gy = 8f + (priceBottom - 8f) * g / 3f
                    drawLine(
                        color = TerminalColors.Border.copy(alpha = 0.65f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f,
                        pathEffect = dash
                    )
                }

                // Bollinger Bands Shaded Envelope
                if (showBollinger && analytics.bollingerUpper.size == bars.size) {
                    val upperPath = Path()
                    val lowerPath = Path()
                    var uStarted = false
                    var lStarted = false
                    for (i in bars.indices) {
                        val x = (i + 0.5f) * stepX
                        analytics.bollingerUpper[i]?.let { u ->
                            val y = yForPrice(u)
                            if (!uStarted) { upperPath.moveTo(x, y); uStarted = true } else upperPath.lineTo(x, y)
                        }
                        analytics.bollingerLower[i]?.let { l ->
                            val y = yForPrice(l)
                            if (!lStarted) { lowerPath.moveTo(x, y); lStarted = true } else lowerPath.lineTo(x, y)
                        }
                    }
                    if (uStarted) drawPath(upperPath, TerminalColors.Violet.copy(alpha = 0.65f), style = Stroke(1.3f))
                    if (lStarted) drawPath(lowerPath, TerminalColors.Violet.copy(alpha = 0.65f), style = Stroke(1.3f))
                }

                // Volume histogram bars
                for (i in bars.indices) {
                    val b = bars[i]
                    if (b.volume <= 0.0) continue
                    val x = i * stepX
                    val vh = ((b.volume / maxVol).toFloat() * (h - volTop)).coerceAtLeast(2f)
                    val up = b.close >= b.open
                    drawRect(
                        color = (if (up) TerminalColors.Emerald else TerminalColors.Crimson).copy(alpha = 0.34f),
                        topLeft = Offset(x + stepX * 0.12f, h - vh),
                        size = Size((stepX * 0.76f).coerceAtLeast(1.5f), vh)
                    )
                }

                if (isCandlestickMode) {
                    val bodyW = (stepX * 0.68f).coerceIn(2f, 12f)
                    for (i in bars.indices) {
                        val b = bars[i]
                        val cx = (i + 0.5f) * stepX
                        val isUp = b.close >= b.open
                        val col = if (isUp) TerminalColors.Emerald else TerminalColors.Crimson
                        val yHigh = yForPrice(b.high)
                        val yLow = yForPrice(b.low)
                        val yOpen = yForPrice(b.open)
                        val yClose = yForPrice(b.close)
                        drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 1.5f)
                        val top = min(yOpen, yClose)
                        val bot = max(yOpen, yClose).coerceAtLeast(top + 1.8f)
                        drawRect(col, topLeft = Offset(cx - bodyW / 2f, top), size = Size(bodyW, bot - top))
                    }
                } else {
                    // Pro Glowing Area Chart
                    val lineCol = if (overallUp) TerminalColors.Emerald else TerminalColors.Crimson
                    val linePath = Path()
                    val fillPath = Path()
                    for (i in bars.indices) {
                        val x = (i + 0.5f) * stepX
                        val y = yForPrice(bars[i].close)
                        if (i == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, priceBottom)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo((bars.lastIndex + 0.5f) * stepX, priceBottom)
                    fillPath.close()
                    drawPath(
                        fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineCol.copy(alpha = 0.28f), Color.Transparent),
                            startY = 0f,
                            endY = priceBottom
                        )
                    )
                    drawPath(linePath, color = lineCol, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
                }

                // SMA 20 & SMA 50 overlays
                if (showSma20) drawOverlayLine(analytics.sma20, stepX, ::yForPrice, TerminalColors.Cyan, 1.8f)
                if (showSma50) drawOverlayLine(analytics.sma50, stepX, ::yForPrice, TerminalColors.Amber, 1.8f)

                // Interactive Crosshair
                selectedIdx?.let { idx ->
                    val b = bars[idx]
                    val cx = (idx + 0.5f) * stepX
                    val cy = yForPrice(b.close)
                    drawLine(TerminalColors.Amber.copy(alpha = 0.7f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.4f, pathEffect = dash)
                    drawLine(TerminalColors.Amber.copy(alpha = 0.55f), Offset(0f, cy), Offset(w, cy), strokeWidth = 1.2f, pathEffect = dash)
                    drawCircle(TerminalColors.Amber, radius = 5f, center = Offset(cx, cy))
                }
            }
        }

        // Sub-Chart Oscillators: RSI(14) + MACD(12,26,9)
        if (showOscillators && analytics.rsi14.any { it != null }) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "RSI(14): ${analytics.latestRsi?.let { String.format(Locale.US, "%.1f", it) } ?: "--"}",
                    color = TerminalColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "MACD(12,26,9): ${analytics.latestMacd?.let { String.format(Locale.US, "%+.2f", it) } ?: "--"}",
                    color = TerminalColors.Amber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(Modifier.height(4.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF080C14))
            ) {
                val w = size.width
                val h = size.height
                val n = analytics.rsi14.size.coerceAtLeast(1)
                val stepX = w / n.toFloat()
                val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)

                // Overbought (70) & Oversold (30) lines
                val y70 = h * 0.30f
                val y30 = h * 0.70f
                drawLine(TerminalColors.Crimson.copy(alpha = 0.4f), Offset(0f, y70), Offset(w, y70), 1f, pathEffect = dash)
                drawLine(TerminalColors.Emerald.copy(alpha = 0.4f), Offset(0f, y30), Offset(w, y30), 1f, pathEffect = dash)

                // MACD Histogram subtle overlay
                val maxHist = analytics.macdHistogram.filterNotNull().maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1e-6) ?: 1.0
                for (i in analytics.macdHistogram.indices) {
                    val v = analytics.macdHistogram[i] ?: continue
                    val norm = (v / maxHist).toFloat().coerceIn(-1f, 1f)
                    val barH = kotlin.math.abs(norm) * (h * 0.38f)
                    val col = if (v >= 0) TerminalColors.Emerald.copy(alpha = 0.35f) else TerminalColors.Crimson.copy(alpha = 0.35f)
                    val topY = if (v >= 0) h * 0.5f - barH else h * 0.5f
                    drawRect(col, topLeft = Offset(i * stepX, topY), size = Size((stepX * 0.7f).coerceAtLeast(1.5f), barH))
                }

                // RSI Line
                val rsiPath = Path()
                var started = false
                for (i in analytics.rsi14.indices) {
                    val r = analytics.rsi14[i] ?: continue
                    val x = (i + 0.5f) * stepX
                    val y = h - ((r.coerceIn(0.0, 100.0) / 100.0).toFloat() * h)
                    if (!started) { rsiPath.moveTo(x, y); started = true } else rsiPath.lineTo(x, y)
                }
                if (started) drawPath(rsiPath, TerminalColors.Cyan, style = Stroke(2.0f))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOverlayLine(
    series: List<Double?>,
    stepX: Float,
    yForPrice: (Double) -> Float,
    color: Color,
    width: Float
) {
    val path = Path()
    var started = false
    for (i in series.indices) {
        val v = series[i] ?: continue
        val x = (i + 0.5f) * stepX
        val y = yForPrice(v)
        if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
    }
    if (started) drawPath(path, color = color, style = Stroke(width = width))
}

@Composable
private fun OhlcBadge(label: String, value: String, valueColor: Color = TerminalColors.TextPrimary) {
    Row {
        Text("$label ", color = TerminalColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        Text(value, color = valueColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

/**
 * Technical Analyst Consensus Semi-Circle Gauge (Strong Sell -> Strong Buy).
 */
@Composable
fun TechnicalGaugeCard(
    signalLabel: String,
    score: Float,
    modifier: Modifier = Modifier
) {
    val color = when {
        score >= 0.12f -> TerminalColors.Emerald
        score <= -0.12f -> TerminalColors.Crimson
        else -> TerminalColors.Amber
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(TerminalColors.Surface)
            .border(1.dp, TerminalColors.Border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "QUANT TECHNICAL SIGNAL",
            color = TerminalColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .width(150.dp)
                .height(82.dp)
        ) {
            val arcSize = Size(size.width - 16f, (size.width - 16f))
            val topLeft = Offset(8f, 10f)
            val stroke = Stroke(width = 14f, cap = StrokeCap.Round)
            drawArc(TerminalColors.Crimson, 180f, 36f, false, topLeft, arcSize, style = stroke)
            drawArc(Color(0xFFFF7043), 218f, 34f, false, topLeft, arcSize, style = stroke)
            drawArc(TerminalColors.Amber, 254f, 32f, false, topLeft, arcSize, style = stroke)
            drawArc(Color(0xFF69F0AE), 288f, 34f, false, topLeft, arcSize, style = stroke)
            drawArc(TerminalColors.Emerald, 324f, 36f, false, topLeft, arcSize, style = stroke)

            // Needle angle: -1 -> 180 deg, 0 -> 270 deg, +1 -> 360 deg
            val clamped = score.coerceIn(-1f, 1f)
            val angleRad = ((270.0 + clamped * 84.0) * PI / 180.0)
            val cx = size.width / 2f
            val cy = 10f + arcSize.height / 2f
            val r = arcSize.width * 0.42f
            val nx = cx + (r * cos(angleRad)).toFloat()
            val ny = cy + (r * sin(angleRad)).toFloat()
            drawLine(Color.White, Offset(cx, cy), Offset(nx, ny), strokeWidth = 4f, cap = StrokeCap.Round)
            drawCircle(color, radius = 7f, center = Offset(cx, cy))
        }
        Text(
            text = signalLabel,
            color = color,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = String.format(Locale.US, "Score: %+.2f  (Analytical Only)", score),
            color = TerminalColors.TextMuted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}
