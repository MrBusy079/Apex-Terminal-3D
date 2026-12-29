package com.apexterminal.markets3d.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexterminal.markets3d.data.ChartTimeframe
import com.apexterminal.markets3d.data.MarketQuote
import com.apexterminal.markets3d.engine3d.CandlestickTerrain3D
import com.apexterminal.markets3d.viewmodel.StockDetailState
import java.util.Locale

/**
 * Full-Screen Bloomberg-Grade Analytical Stock & Asset Terminal.
 * Strictly Read-Only Analytical Intelligence (Zero Trade / Order Execution).
 */
@Composable
fun StockDetailScreen(
    state: StockDetailState,
    isWatched: Boolean,
    onBack: () -> Unit,
    onToggleWatch: () -> Unit,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onAddAlert: (Double, Boolean) -> Unit
) {
    val context = LocalContext.current
    val quote = state.quote
    var chartMode by remember { mutableIntStateOf(0) } // 0 = 2D Candles, 1 = 2D Area, 2 = 3D Terrain
    var showSma20 by remember { mutableStateOf(true) }
    var showSma50 by remember { mutableStateOf(true) }
    var showBollinger by remember { mutableStateOf(false) }
    var showOscillators by remember { mutableStateOf(true) }
    var detailTab by remember { mutableIntStateOf(0) } // 0 = Quant & Fundamentals, 1 = Live News, 2 = SEC Filings
    var showAlertDialog by remember { mutableStateOf(false) }

    val accent = if (quote.isPositive) TerminalColors.Emerald else TerminalColors.Crimson

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
    ) {
        // Top Command Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TerminalColors.Surface)
                .border(0.5.dp, TerminalColors.Border)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TerminalColors.TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(quote.symbol, color = TerminalColors.Amber, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, style = MonoTabular)
                    Text(
                        text = "${quote.exchange} • ${quote.currency}",
                        color = TerminalColors.Cyan,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(quote.name, color = TerminalColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { showAlertDialog = true }) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = "Price Alert", tint = TerminalColors.Cyan)
            }
            IconButton(onClick = onToggleWatch) {
                Icon(
                    imageVector = if (isWatched) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Watchlist",
                    tint = if (isWatched) TerminalColors.Amber else TerminalColors.TextSecondary
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hero Live Price + Read-Only Analytical Notice
            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = Formatters.price(quote.price, quote.isYield, quote.currency),
                            color = TerminalColors.TextPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MonoTabular
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${Formatters.signedChange(quote.change)} (${Formatters.signedPct(quote.changePercent)})",
                                color = accent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                style = MonoTabular
                            )
                            if (quote.sourceProvider.isNotBlank()) {
                                Text(
                                    text = quote.sourceProvider,
                                    color = TerminalColors.Emerald,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(TerminalColors.EmeraldDim)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (quote.extendedPrice.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${quote.extendedLabel.ifBlank { "EXT" }}: ${quote.extendedPrice} (${quote.extendedChangePct})",
                                color = TerminalColors.Amber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = MonoTabular
                            )
                        }
                    }

                    // Strict Read-Only Analytical Stamp (No Trading / No Buying)
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(TerminalColors.SurfaceElevated)
                            .border(1.dp, TerminalColors.BorderBright, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text("ANALYTICAL MODE", color = TerminalColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text("NO TRADE EXECUTION", color = TerminalColors.TextMuted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            // Chart Mode Switcher (2D Candles / 2D Area / 3D Volumetric Terrain) + Timeframe Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModePill("2D CANDLES", chartMode == 0, TerminalColors.Amber, Modifier.weight(1f)) { chartMode = 0 }
                    ModePill("2D AREA", chartMode == 1, TerminalColors.Amber, Modifier.weight(1f)) { chartMode = 1 }
                    ModePill("3D TERRAIN", chartMode == 2, TerminalColors.Cyan, Modifier.weight(1f)) { chartMode = 2 }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (tf in ChartTimeframe.entries) {
                        val active = tf == state.timeframe
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) TerminalColors.Amber else TerminalColors.Surface)
                                .border(1.dp, if (active) TerminalColors.Amber else TerminalColors.Border, RoundedCornerShape(7.dp))
                                .clickable { onSelectTimeframe(tf) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf.label,
                                color = if (active) Color.Black else TerminalColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Interactive 2D Pro Chart OR 3D Volumetric Candlestick Terrain
            item {
                if (state.isLoadingChart) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(TerminalColors.Surface)
                            .border(1.dp, TerminalColors.Border, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = TerminalColors.Amber, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.height(8.dp))
                            Text("Streaming live ${state.timeframe.label} OHLCV bars...", color = TerminalColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                } else if (chartMode == 2) {
                    CandlestickTerrain3D(
                        bars = state.candles,
                        sma20 = state.analytics.sma20
                    )
                } else {
                    ProFinancialChart(
                        bars = state.candles,
                        analytics = state.analytics,
                        isCandlestickMode = chartMode == 0,
                        showSma20 = showSma20,
                        showSma50 = showSma50,
                        showBollinger = showBollinger,
                        showOscillators = showOscillators,
                        isYield = quote.isYield
                    )
                }

                // Technical Indicator Overlay Toggles
                if (chartMode != 2) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OverlayChip("SMA 20", showSma20, TerminalColors.Cyan) { showSma20 = !showSma20 }
                        OverlayChip("SMA 50", showSma50, TerminalColors.Amber) { showSma50 = !showSma50 }
                        OverlayChip("BOLLINGER", showBollinger, TerminalColors.Violet) { showBollinger = !showBollinger }
                        OverlayChip("RSI / MACD", showOscillators, TerminalColors.Emerald) { showOscillators = !showOscillators }
                    }
                }
            }

            // Analytical Sub-Tabs: QUANT & FUNDAMENTALS | LIVE NEWS | SEC FILINGS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModePill("QUANT & STATS", detailTab == 0, TerminalColors.Amber, Modifier.weight(1f)) { detailTab = 0 }
                    ModePill("LIVE NEWS (${state.news.size})", detailTab == 1, TerminalColors.Cyan, Modifier.weight(1f)) { detailTab = 1 }
                    ModePill("SEC (${state.secFilings.size})", detailTab == 2, TerminalColors.Emerald, Modifier.weight(1f)) { detailTab = 2 }
                }
            }

            when (detailTab) {
                0 -> {
                    // Technical Signal Gauge + Real Computed Quant Risk Metrics
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TechnicalGaugeCard(
                                signalLabel = state.analytics.compositeSignal,
                                score = state.analytics.compositeScore,
                                modifier = Modifier.weight(1f)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(TerminalColors.Surface)
                                    .border(1.dp, TerminalColors.Border, RoundedCornerShape(14.dp))
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("LIVE RISK ANALYTICS", color = TerminalColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                MetricLine("Period Return", state.analytics.periodReturnPct?.let { Formatters.signedPct(it) } ?: "--")
                                MetricLine("Ann. Volatility", state.analytics.annualizedVolatilityPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--")
                                MetricLine("Max Drawdown", state.analytics.maxDrawdownPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--")
                                MetricLine("Sharpe Proxy", state.analytics.sharpeProxy?.let { String.format(Locale.US, "%.2f", it) } ?: "--")
                                MetricLine("RSI (14)", (state.analytics.latestRsi ?: quote.rsi14.takeUnless { it.isNaN() })?.let { String.format(Locale.US, "%.1f", it) } ?: "--")
                            }
                        }
                    }

                    // Range Bars (Day Range & 52-Week Range)
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(TerminalColors.Surface)
                                .border(1.dp, TerminalColors.Border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("PRICE RANGE DIAGNOSTICS", color = TerminalColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            RangeProgressBar("DAY RANGE", quote.low, quote.high, quote.price, quote.isYield)
                            RangeProgressBar("52-WEEK RANGE", quote.week52Low, quote.week52High, quote.price, quote.isYield)
                        }
                    }

                    // Full Fundamentals Matrix
                    item {
                        val metrics = listOf(
                            "Open" to Formatters.rawPrice(quote.open, quote.isYield),
                            "Prev Close" to Formatters.rawPrice(quote.prevClose, quote.isYield),
                            "Day High" to Formatters.rawPrice(quote.high, quote.isYield),
                            "Day Low" to Formatters.rawPrice(quote.low, quote.isYield),
                            "Volume" to Formatters.compactVolume(quote.volume),
                            "Market Cap" to quote.marketCapFormatted.ifBlank { "--" },
                            "P/E Ratio" to if (!quote.peRatio.isNaN()) String.format(Locale.US, "%.2f", quote.peRatio) else "--",
                            "EPS (TTM)" to if (!quote.eps.isNaN()) String.format(Locale.US, "%.2f", quote.eps) else "--",
                            "Beta (1Y)" to if (!quote.beta.isNaN()) String.format(Locale.US, "%.2f", quote.beta) else "--",
                            "Div Yield" to quote.dividendYield.ifBlank { "--" },
                            "Debt / Equity" to quote.debtToEquity.ifBlank { "--" },
                            "Sector" to quote.sector.ifBlank { quote.region.label }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(TerminalColors.Surface)
                                .border(1.dp, TerminalColors.Border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("INSTITUTIONAL FUNDAMENTALS", color = TerminalColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            metrics.chunked(2).forEach { pair ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { (k, v) ->
                                        MetricLine(k, v, modifier = Modifier.weight(1f))
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (state.isLoadingNews) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = TerminalColors.Cyan, modifier = Modifier.size(26.dp))
                            }
                        }
                    } else if (state.news.isEmpty()) {
                        item {
                            Text(
                                "No recent live headlines returned for ${quote.symbol}.",
                                color = TerminalColors.TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(state.news, key = { it.id }) { art ->
                            NewsArticleCard(article = art)
                        }
                    }
                }

                2 -> {
                    if (state.isLoadingFilings) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = TerminalColors.Emerald, modifier = Modifier.size(26.dp))
                            }
                        }
                    } else if (state.secFilings.isEmpty()) {
                        item {
                            Text(
                                "SEC EDGAR filings apply to US SEC-registered public equities. International exchanges and indices report via local regulators.",
                                color = TerminalColors.TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(state.secFilings, key = { it.accessionNumber }) { f ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TerminalColors.Surface)
                                    .border(1.dp, TerminalColors.Border, RoundedCornerShape(10.dp))
                                    .clickable { Formatters.openExternalUrl(context, f.documentUrl) }
                                    .padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, tint = TerminalColors.Emerald, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "FORM ${f.form}",
                                            color = TerminalColors.Amber,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text("Filed ${f.filingDate}", color = TerminalColors.TextSecondary, fontSize = 11.sp, style = MonoTabular)
                                    }
                                    Text(f.description, color = TerminalColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("OPEN →", color = TerminalColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(22.dp)) }
        }
    }

    if (showAlertDialog) {
        CreatePriceAlertDialog(
            quote = quote,
            onDismiss = { showAlertDialog = false },
            onSave = { target, above ->
                onAddAlert(target, above)
                showAlertDialog = false
            }
        )
    }
}

@Composable
private fun ModePill(
    label: String,
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) color.copy(alpha = 0.20f) else TerminalColors.Surface)
            .border(1.dp, if (active) color else TerminalColors.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) color else TerminalColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}

@Composable
private fun OverlayChip(label: String, active: Boolean, color: Color, onClick: () -> Unit) {
    Text(
        text = if (active) "✓ $label" else label,
        color = if (active) color else TerminalColors.TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) color.copy(alpha = 0.16f) else TerminalColors.Surface)
            .border(1.dp, if (active) color else TerminalColors.Border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    )
}

@Composable
private fun MetricLine(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TerminalColors.TextMuted, fontSize = 11.sp, maxLines = 1)
        Text(value, color = TerminalColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = MonoTabular, maxLines = 1)
    }
}

@Composable
private fun RangeProgressBar(label: String, low: Double, high: Double, current: Double, isYield: Boolean) {
    val valid = !low.isNaN() && !high.isNaN() && !current.isNaN() && high > low
    val fraction = if (valid) ((current - low) / (high - low)).toFloat().coerceIn(0f, 1f) else 0.5f
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TerminalColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Text(
                text = "${Formatters.rawPrice(low, isYield)}  —  ${Formatters.rawPrice(high, isYield)}",
                color = TerminalColors.TextPrimary,
                fontSize = 10.sp,
                style = MonoTabular
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(TerminalColors.SurfaceElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(TerminalColors.Amber)
            )
        }
    }
}

@Composable
private fun CreatePriceAlertDialog(
    quote: MarketQuote,
    onDismiss: () -> Unit,
    onSave: (Double, Boolean) -> Unit
) {
    var input by remember { mutableStateOf(if (quote.hasLivePrice) String.format(Locale.US, "%.2f", quote.price) else "") }
    var above by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TerminalColors.SurfaceElevated,
        title = {
            Text("Analytical Price Alert • ${quote.symbol}", color = TerminalColors.Amber, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Highlight when live price crosses threshold (analytical monitor only):", color = TerminalColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModePill("ABOVE (≥)", above, TerminalColors.Emerald, Modifier.weight(1f)) { above = true }
                    ModePill("BELOW (≤)", !above, TerminalColors.Crimson, Modifier.weight(1f)) { above = false }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Target Price") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TerminalColors.Amber,
                        focusedTextColor = TerminalColors.TextPrimary,
                        unfocusedTextColor = TerminalColors.TextPrimary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                input.toDoubleOrNull()?.let { onSave(it, above) }
            }) {
                Text("SET ALERT", color = TerminalColors.Amber, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TerminalColors.TextSecondary)
            }
        }
    )
}
