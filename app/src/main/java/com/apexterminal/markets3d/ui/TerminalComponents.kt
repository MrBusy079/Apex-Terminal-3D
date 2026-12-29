package com.apexterminal.markets3d.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.apexterminal.markets3d.data.ExchangeClockStatus
import com.apexterminal.markets3d.data.MarketQuote
import com.apexterminal.markets3d.data.NewsArticle
import java.util.Locale

/**
 * Continuous live scrolling global ticker tape across Americas, Asia, Europe, Commodities, Bonds, FX, Crypto.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiveTickerTape(
    quotes: List<MarketQuote>,
    onSelectQuote: (MarketQuote) -> Unit,
    modifier: Modifier = Modifier
) {
    val tapeItems = quotes.filter { it.hasLivePrice }.take(28)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF080C14))
            .border(width = 0.5.dp, color = TerminalColors.Border)
            .padding(vertical = 6.dp)
    ) {
        if (tapeItems.isEmpty()) {
            Text(
                text = "● CONNECTING TO LIVE GLOBAL MARKET FEEDS (AMERICAS • ASIA • EUROPE • MACRO)...",
                color = TerminalColors.Amber,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(iterations = Int.MAX_VALUE, velocity = 46.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                for (q in tapeItems) {
                    val col = if (q.isPositive) TerminalColors.Emerald else TerminalColors.Crimson
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onSelectQuote(q) }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = q.symbol,
                            color = TerminalColors.Amber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = MonoTabular
                        )
                        Text(
                            text = Formatters.rawPrice(q.price, q.isYield),
                            color = TerminalColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = MonoTabular
                        )
                        Text(
                            text = Formatters.signedPct(q.changePercent),
                            color = col,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = MonoTabular
                        )
                    }
                }
            }
        }
    }
}

/**
 * Live world financial center trading session clock bar (NY, London, Frankfurt, Tokyo, HK, Shanghai, Sydney).
 */
@Composable
fun GlobalExchangeClockStrip(
    clocks: List<ExchangeClockStatus>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (c in clocks) {
            val dotColor = when {
                c.isOpen -> TerminalColors.Emerald
                c.status == "PRE-MKT" || c.status == "AFTER-HRS" -> TerminalColors.Amber
                else -> TerminalColors.TextMuted
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TerminalColors.Surface)
                    .border(1.dp, if (c.isOpen) TerminalColors.Emerald.copy(alpha = 0.45f) else TerminalColors.Border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.city.uppercase(), color = TerminalColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text(c.localTime, color = TerminalColors.TextSecondary, fontSize = 10.sp, style = MonoTabular)
                    }
                    Text(c.status, color = dotColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

/**
 * Bloomberg-style dark glass benchmark card for global indices, bonds, commodities, FX, and crypto.
 */
@Composable
fun BenchmarkGridCard(
    quote: MarketQuote,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (quote.isPositive) TerminalColors.Emerald else TerminalColors.Crimson
    val bgTint = if (quote.isPositive) TerminalColors.EmeraldDim else TerminalColors.CrimsonDim
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(TerminalColors.Surface)
            .border(1.dp, TerminalColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = quote.symbol,
                color = TerminalColors.Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                style = MonoTabular
            )
            Text(
                text = quote.country.ifBlank { quote.exchange },
                color = TerminalColors.TextMuted,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = quote.name,
            color = TerminalColors.TextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = Formatters.rawPrice(quote.price, quote.isYield),
            color = TerminalColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            style = MonoTabular
        )
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = Formatters.signedChange(quote.change),
                color = accent,
                fontSize = 10.sp,
                style = MonoTabular
            )
            Text(
                text = Formatters.signedPct(quote.changePercent),
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                style = MonoTabular,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(bgTint)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Dense institutional stock row used across regional leaderboards, global screener, search, and watchlist.
 */
@Composable
fun EquityTerminalRow(
    quote: MarketQuote,
    isWatched: Boolean,
    onToggleWatch: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (quote.isPositive) TerminalColors.Emerald else TerminalColors.Crimson
    val pillBg = if (quote.isPositive) TerminalColors.EmeraldDim else TerminalColors.CrimsonDim

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(TerminalColors.Surface)
            .border(1.dp, TerminalColors.Border, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleWatch,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = if (isWatched) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = "Watchlist",
                tint = if (isWatched) TerminalColors.Amber else TerminalColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = quote.symbol,
                    color = TerminalColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = MonoTabular
                )
                Text(
                    text = quote.exchange.ifBlank { quote.country },
                    color = TerminalColors.Cyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TerminalColors.CyanDim)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
                if (!quote.rsi14.isNaN()) {
                    val rsiCol = when {
                        quote.rsi14 < 32 -> TerminalColors.Emerald
                        quote.rsi14 > 70 -> TerminalColors.Crimson
                        else -> TerminalColors.TextMuted
                    }
                    Text(
                        text = String.format(Locale.US, "RSI %.0f", quote.rsi14),
                        color = rsiCol,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Text(
                text = quote.name,
                color = TerminalColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (quote.marketCapFormatted.isNotBlank() || quote.volume > 0L) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (quote.marketCapFormatted.isNotBlank()) {
                        Text("MCap ${quote.marketCapFormatted}", color = TerminalColors.TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (quote.volume > 0L) {
                        Text("Vol ${Formatters.compactVolume(quote.volume)}", color = TerminalColors.TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (!quote.peRatio.isNaN() && quote.peRatio > 0) {
                        Text(String.format(Locale.US, "P/E %.1f", quote.peRatio), color = TerminalColors.TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = Formatters.price(quote.price, quote.isYield, quote.currency),
                color = TerminalColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                style = MonoTabular
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = Formatters.signedPct(quote.changePercent),
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = MonoTabular,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(pillBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Real-time news wire card supporting Bloomberg, CNBC, WSJ, FT, Nikkei Asia, MarketWatch, and live search results.
 */
@Composable
fun NewsArticleCard(
    article: NewsArticle,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TerminalColors.Surface)
            .border(1.dp, TerminalColors.Border, RoundedCornerShape(12.dp))
            .clickable { Formatters.openExternalUrl(context, article.url) }
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = article.source.uppercase(),
                    color = TerminalColors.Amber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TerminalColors.AmberDim)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
                Text(
                    text = article.publishedLabel,
                    color = TerminalColors.TextMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = article.title,
                color = TerminalColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 19.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (article.summary.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = article.summary,
                    color = TerminalColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (article.imageUrl.isNotBlank()) {
            AsyncImage(
                model = article.imageUrl,
                contentDescription = article.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TerminalColors.SurfaceElevated)
            )
        }
    }
}

/**
 * Full-screen Bloomberg Command & Global Symbol/News Search Overlay.
 */
@Composable
fun GlobalCommandSearchOverlay(
    query: String,
    isSearching: Boolean,
    results: List<MarketQuote>,
    benchmarks: List<MarketQuote>,
    isWatched: (MarketQuote) -> Boolean,
    onQueryChange: (String) -> Unit,
    onToggleWatch: (MarketQuote) -> Unit,
    onSelectQuote: (MarketQuote) -> Unit,
    onSearchNewsForQuery: (String) -> Unit,
    onClose: () -> Unit
) {
    val localMatches = if (query.isBlank()) benchmarks.take(10) else {
        val q = query.trim().lowercase(Locale.US)
        benchmarks.filter {
            it.symbol.lowercase(Locale.US).contains(q) ||
                it.name.lowercase(Locale.US).contains(q) ||
                it.country.lowercase(Locale.US).contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        "Search ANY ticker, company, index, or person (AAPL, 7203, SAP, Powell)...",
                        fontSize = 12.sp,
                        color = TerminalColors.TextMuted
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TerminalColors.Amber) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = TerminalColors.TextSecondary)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TerminalColors.Amber,
                    unfocusedBorderColor = TerminalColors.BorderBright,
                    focusedTextColor = TerminalColors.TextPrimary,
                    unfocusedTextColor = TerminalColors.TextPrimary,
                    focusedContainerColor = TerminalColors.Surface,
                    unfocusedContainerColor = TerminalColors.Surface
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = TerminalColors.TextPrimary)
            }
        }

        if (query.trim().length >= 2) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TerminalColors.AmberDim)
                    .border(1.dp, TerminalColors.Amber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .clickable { onSearchNewsForQuery(query.trim()) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Newspaper, contentDescription = null, tint = TerminalColors.Amber, modifier = Modifier.size(18.dp))
                Text(
                    text = "STREAM LIVE BREAKING NEWS FOR \"${query.trim().uppercase()}\" →",
                    color = TerminalColors.Amber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        if (isSearching) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TerminalColors.Amber, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Querying live global exchanges...", color = TerminalColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (results.isNotEmpty()) {
                item {
                    Text(
                        "LIVE GLOBAL EXCHANGE MATCHES (${results.size})",
                        color = TerminalColors.Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                items(results, key = { "sr_${it.uniqueKey}" }) { q ->
                    EquityTerminalRow(
                        quote = q,
                        isWatched = isWatched(q),
                        onToggleWatch = { onToggleWatch(q) },
                        onClick = { onSelectQuote(q) }
                    )
                }
                item { HorizontalDivider(color = TerminalColors.Border, modifier = Modifier.padding(vertical = 6.dp)) }
            }
            if (localMatches.isNotEmpty()) {
                item {
                    Text(
                        if (query.isBlank()) "GLOBAL BENCHMARKS & MACRO" else "MATCHING INDICES & MACRO",
                        color = TerminalColors.Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                items(localMatches, key = { "lm_${it.uniqueKey}" }) { q ->
                    EquityTerminalRow(
                        quote = q,
                        isWatched = isWatched(q),
                        onToggleWatch = { onToggleWatch(q) },
                        onClick = { onSelectQuote(q) }
                    )
                }
            }
        }
    }
}
