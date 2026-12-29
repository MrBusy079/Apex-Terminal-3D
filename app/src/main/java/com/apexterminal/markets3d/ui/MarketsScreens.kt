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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexterminal.markets3d.data.CustomNewsFeed
import com.apexterminal.markets3d.data.MarketCatalog
import com.apexterminal.markets3d.data.MarketQuote
import com.apexterminal.markets3d.data.MarketRegion
import com.apexterminal.markets3d.data.RegionalMarketSpec
import com.apexterminal.markets3d.data.ScreenerSort
import com.apexterminal.markets3d.engine3d.GlobalMarketGlobe3D
import com.apexterminal.markets3d.engine3d.MarketSkyline3D
import com.apexterminal.markets3d.engine3d.YieldCurve3DSurface
import com.apexterminal.markets3d.viewmodel.TerminalUiState
import java.util.Locale

/**
 * TAB 1: TERMINAL OVERVIEW
 * Global exchange clocks, interactive 3D Global Market Globe, regional benchmark grids
 * (Americas, Asia-Pacific, Europe, Yields, Commodities, FX, Crypto), regional blue-chip movers,
 * and breaking global financial wire.
 */
@Composable
fun TerminalOverviewScreen(
    state: TerminalUiState,
    isWatched: (MarketQuote) -> Boolean,
    onSelectRegion: (MarketRegion) -> Unit,
    onSelectQuote: (MarketQuote) -> Unit,
    onToggleWatch: (MarketQuote) -> Unit,
    onOpenNewsTab: () -> Unit,
    onOpen3DLabTab: () -> Unit,
    onRefresh: () -> Unit
) {
    val regionBenchmarks = remember(state.benchmarks, state.selectedOverviewRegion) {
        state.benchmarks.filter { it.region == state.selectedOverviewRegion }
    }
    val regionEquities = when (state.selectedOverviewRegion) {
        MarketRegion.AMERICAS -> state.americasLeaders
        MarketRegion.ASIA_PACIFIC -> state.asiaLeaders
        MarketRegion.EUROPE -> state.europeLeaders
        else -> emptyList()
    }
    val yieldQuotes = remember(state.benchmarks) {
        state.benchmarks.filter { it.region == MarketRegion.MACRO_BONDS }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Triggered Analytical Alert Banner (if any)
        if (state.triggeredAlerts.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TerminalColors.AmberDim)
                        .border(1.dp, TerminalColors.Amber, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("⚡ PRICE ALERT TRIGGERED", color = TerminalColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                    state.triggeredAlerts.forEach { msg ->
                        Text(msg, color = TerminalColors.TextPrimary, fontSize = 12.sp, style = MonoTabular)
                    }
                }
            }
        }

        // Network notice if offline
        if (state.statusNotice != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TerminalColors.CrimsonDim)
                        .border(1.dp, TerminalColors.Crimson, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.statusNotice, color = TerminalColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Text(
                        "RETRY",
                        color = TerminalColors.Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.clickable(onClick = onRefresh).padding(start = 8.dp)
                    )
                }
            }
        }

        // Live Global Financial Hub Session Clocks
        item {
            GlobalExchangeClockStrip(clocks = state.exchangeClocks)
        }

        // Interactive 3D Global Market Globe Hero
        item {
            Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                GlobalMarketGlobe3D(
                    indices = state.benchmarks,
                    height = 290.dp,
                    onSelectIndex = onSelectQuote
                )
            }
        }

        // Region / Asset Class Selector Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                for (reg in MarketRegion.entries) {
                    val active = reg == state.selectedOverviewRegion
                    Text(
                        text = reg.shortLabel,
                        color = if (active) Color.Black else TerminalColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) TerminalColors.Amber else TerminalColors.Surface)
                            .border(1.dp, if (active) TerminalColors.Amber else TerminalColors.Border, RoundedCornerShape(8.dp))
                            .clickable { onSelectRegion(reg) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Section Header for Selected Region Benchmarks
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE ${state.selectedOverviewRegion.label.uppercase()} BENCHMARKS",
                    color = TerminalColors.Amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "OPEN 3D LAB →",
                    color = TerminalColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable(onClick = onOpen3DLabTab)
                )
            }
        }

        // Show 3D Treasury Yield Curve automatically when Yields tab is selected!
        if (state.selectedOverviewRegion == MarketRegion.MACRO_BONDS && yieldQuotes.size >= 2) {
            item {
                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                    YieldCurve3DSurface(yieldQuotes = yieldQuotes, height = 250.dp)
                }
            }
        }

        // 2-Column Live Benchmark Grid
        if (state.isInitialLoading && regionBenchmarks.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TerminalColors.Amber, modifier = Modifier.size(28.dp))
                }
            }
        } else {
            val rows = regionBenchmarks.chunked(2)
            items(rows) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BenchmarkGridCard(
                        quote = pair[0],
                        onClick = { onSelectQuote(pair[0]) },
                        modifier = Modifier.weight(1f)
                    )
                    if (pair.size > 1) {
                        BenchmarkGridCard(
                            quote = pair[1],
                            onClick = { onSelectQuote(pair[1]) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Live Regional Top Equities Leaderboard (Americas, Asia-Pacific, or Europe)
        if (regionEquities.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.selectedOverviewRegion.label.uppercase()} LIVE EQUITY LEADERS",
                        color = TerminalColors.Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${regionEquities.size} LIVE",
                        color = TerminalColors.Emerald,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            items(regionEquities.take(15), key = { "lead_${it.uniqueKey}" }) { q ->
                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                    EquityTerminalRow(
                        quote = q,
                        isWatched = isWatched(q),
                        onToggleWatch = { onToggleWatch(q) },
                        onClick = { onSelectQuote(q) }
                    )
                }
            }
        }

        // Breaking Wire Preview
        if (state.newsArticles.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BREAKING GLOBAL FINANCIAL WIRE",
                        color = TerminalColors.Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "ALL WIRES & SEARCH →",
                        color = TerminalColors.Cyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.clickable(onClick = onOpenNewsTab)
                    )
                }
            }
            items(state.newsArticles.take(5), key = { "ov_news_${it.id}" }) { art ->
                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                    NewsArticleCard(article = art)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

/**
 * TAB 2: INTERACTIVE 3D LAB & GLOBAL 12-EXCHANGE SCREENER
 * Switch between 3D Market Skyline Cityscape, Full-Screen 3D Globe, and 3D Treasury Yield Curve,
 * backed by live TradingView scanners across US, Japan, HK, China, Korea, Taiwan, India, Australia,
 * UK, Germany, France, and Switzerland.
 */
@Composable
fun Markets3DLabScreen(
    state: TerminalUiState,
    isWatched: (MarketQuote) -> Boolean,
    onSelectScanner: (RegionalMarketSpec, ScreenerSort) -> Unit,
    onSelectQuote: (MarketQuote) -> Unit,
    onToggleWatch: (MarketQuote) -> Unit
) {
    var labMode by remember { mutableIntStateOf(0) } // 0 = 3D Skyline, 1 = 3D Globe, 2 = 3D Yield Curve
    val yieldQuotes = remember(state.benchmarks) { state.benchmarks.filter { it.region == MarketRegion.MACRO_BONDS } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LabTabChip("3D SKYLINE", labMode == 0, TerminalColors.Amber, Modifier.weight(1f)) { labMode = 0 }
                LabTabChip("3D GLOBE", labMode == 1, TerminalColors.Cyan, Modifier.weight(1f)) { labMode = 1 }
                LabTabChip("3D YIELDS", labMode == 2, TerminalColors.Emerald, Modifier.weight(1f)) { labMode = 2 }
            }
        }

        // Active Interactive 3D Viewport
        item {
            when (labMode) {
                0 -> MarketSkyline3D(
                    stocks = state.screenerStocks,
                    regionTitle = "${state.selectedScannerSpec.label.uppercase()} • ${state.selectedScreenerSort.label.uppercase()}",
                    height = 330.dp,
                    onSelectStock = onSelectQuote
                )
                1 -> GlobalMarketGlobe3D(
                    indices = state.benchmarks,
                    height = 360.dp,
                    onSelectIndex = onSelectQuote
                )
                2 -> YieldCurve3DSurface(
                    yieldQuotes = yieldQuotes,
                    height = 330.dp
                )
            }
        }

        // 12 Global Exchange Selector (Americas, Asia-Pacific, Europe)
        item {
            Text(
                text = "SELECT GLOBAL EXCHANGE (AMERICAS • ASIA • EUROPE)",
                color = TerminalColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (spec in MarketCatalog.regionalScanners) {
                    val active = spec.id == state.selectedScannerSpec.id
                    Text(
                        text = spec.label,
                        color = if (active) Color.Black else TerminalColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (active) TerminalColors.Cyan else TerminalColors.Surface)
                            .border(1.dp, if (active) TerminalColors.Cyan else TerminalColors.Border, RoundedCornerShape(7.dp))
                            .clickable { onSelectScanner(spec, state.selectedScreenerSort) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Quantitative Screener Sort Selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (sort in ScreenerSort.entries) {
                    val active = sort == state.selectedScreenerSort
                    Text(
                        text = sort.label.uppercase(),
                        color = if (active) TerminalColors.Amber else TerminalColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) TerminalColors.AmberDim else TerminalColors.Surface)
                            .border(1.dp, if (active) TerminalColors.Amber else TerminalColors.Border, RoundedCornerShape(6.dp))
                            .clickable { onSelectScanner(state.selectedScannerSpec, sort) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (state.isLoadingScreener) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TerminalColors.Cyan, modifier = Modifier.size(26.dp))
                }
            }
        } else {
            items(state.screenerStocks, key = { "scr_${it.uniqueKey}" }) { q ->
                EquityTerminalRow(
                    quote = q,
                    isWatched = isWatched(q),
                    onToggleWatch = { onToggleWatch(q) },
                    onClick = { onSelectQuote(q) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

/**
 * TAB 4: UNIVERSAL LIVE NEWS WIRE & CUSTOM FEED MANAGER
 * Aggregates Bloomberg, CNBC, WSJ, FT, MarketWatch, Nikkei Asia, Seeking Alpha,
 * PLUS instant live search for ANY person, company, stock, or event via Google News RSS,
 * PLUS user-pinned custom people/topics/direct RSS/Atom URLs persisted locally!
 */
@Composable
fun UniversalNewsScreen(
    state: TerminalUiState,
    onSelectCategory: (String) -> Unit,
    onSearchNews: (String) -> Unit,
    onSelectCustomFeed: (CustomNewsFeed) -> Unit,
    onAddCustomFeed: (String, String, Boolean) -> Unit,
    onRemoveCustomFeed: (String) -> Unit
) {
    var searchInput by remember(state.activeNewsSearchQuery) { mutableStateOf(state.activeNewsSearchQuery) }
    var showAddDialog by remember { mutableStateOf(false) }

    val categories = listOf("All", "Bloomberg", "Americas", "Asia", "Europe", "Earnings", "Global")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Universal Live News Search Input (for ANYBODY, ANY COMPANY, ANY TOPIC!)
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchInput,
                    onValueChange = { searchInput = it },
                    placeholder = {
                        Text(
                            "Live news for ANY person, stock, CEO, or topic...",
                            fontSize = 12.sp,
                            color = TerminalColors.TextMuted
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TerminalColors.Amber) },
                    trailingIcon = {
                        if (searchInput.isNotEmpty()) {
                            IconButton(onClick = {
                                searchInput = ""
                                onSelectCategory(state.selectedNewsCategory)
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = TerminalColors.TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchNews(searchInput) }),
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
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TerminalColors.Amber)
                        .clickable { onSearchNews(searchInput) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("GO", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                }
            }
        }

        // Standard Financial News Wire Categories
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (cat in categories) {
                    val active = state.activeCustomFeed == null && state.activeNewsSearchQuery.isBlank() && state.selectedNewsCategory == cat
                    Text(
                        text = cat.uppercase(),
                        color = if (active) Color.Black else TerminalColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (active) TerminalColors.Amber else TerminalColors.Surface)
                            .border(1.dp, if (active) TerminalColors.Amber else TerminalColors.Border, RoundedCornerShape(7.dp))
                            .clickable { onSelectCategory(cat) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Custom Tracked People, Topics & Direct RSS Feeds Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRACKED PEOPLE, TOPICS & CUSTOM RSS FEEDS",
                    color = TerminalColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(TerminalColors.CyanDim)
                        .border(1.dp, TerminalColors.Cyan, RoundedCornerShape(6.dp))
                        .clickable { showAddDialog = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = TerminalColors.Cyan, modifier = Modifier.size(13.dp))
                    Text("ADD FEED / PERSON", color = TerminalColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (feed in state.customNewsFeeds) {
                    val active = state.activeCustomFeed?.id == feed.id
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) TerminalColors.CyanDim else TerminalColors.Surface)
                            .border(1.dp, if (active) TerminalColors.Cyan else TerminalColors.Border, RoundedCornerShape(8.dp))
                            .clickable { onSelectCustomFeed(feed) }
                            .padding(start = 9.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (feed.isDirectRssUrl) Icons.Filled.RssFeed else Icons.Filled.Public,
                            contentDescription = null,
                            tint = if (active) TerminalColors.Cyan else TerminalColors.TextMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = feed.label,
                            color = if (active) TerminalColors.Cyan else TerminalColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove feed",
                            tint = TerminalColors.TextMuted,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { onRemoveCustomFeed(feed.id) }
                        )
                    }
                }
            }
        }

        // Active Feed Banner
        item {
            val activeLabel = when {
                state.activeNewsSearchQuery.isNotBlank() -> "LIVE SEARCH: \"${state.activeNewsSearchQuery.uppercase()}\""
                state.activeCustomFeed != null -> "CUSTOM LIVE FEED: ${state.activeCustomFeed.label.uppercase()}"
                else -> "LIVE WIRE: ${state.selectedNewsCategory.uppercase()} (${state.newsArticles.size} STORIES)"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(activeLabel, color = TerminalColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                if (state.activeNewsSearchQuery.isNotBlank()) {
                    Text(
                        text = "+ PIN AS LIVE TAB",
                        color = TerminalColors.Emerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.clickable {
                            onAddCustomFeed(state.activeNewsSearchQuery, state.activeNewsSearchQuery, false)
                        }
                    )
                }
            }
        }

        if (state.isLoadingNews) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TerminalColors.Amber, modifier = Modifier.size(28.dp))
                }
            }
        } else if (state.newsArticles.isEmpty()) {
            item {
                Text(
                    text = "No live articles matched right now. Try another search term or RSS feed URL.",
                    color = TerminalColors.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            items(state.newsArticles, key = { it.id }) { art ->
                NewsArticleCard(article = art)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddDialog) {
        AddCustomNewsFeedDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { label, target, isRss ->
                onAddCustomFeed(label, target, isRss)
                showAddDialog = false
            }
        )
    }
}

/**
 * TAB 5: GLOBAL WATCHLIST, ANALYTICAL ALERTS & LIVE FEED DIAGNOSTICS
 * Strictly Read-Only Analytics — Zero Brokerage / Zero Trade Execution.
 */
@Composable
fun WatchlistAlertsScreen(
    state: TerminalUiState,
    onSelectQuote: (MarketQuote) -> Unit,
    onToggleWatch: (MarketQuote) -> Unit,
    onOpenSearch: () -> Unit,
    onRemoveAlert: (String) -> Unit,
    onSetRefreshSeconds: (Int) -> Unit,
    onRefreshNow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Explicit Read-Only Analytical Guarantee Card
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TerminalColors.SurfaceElevated)
                    .border(1.dp, TerminalColors.Cyan.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = TerminalColors.Cyan, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "PURE ANALYTICAL INTELLIGENCE TERMINAL",
                        color = TerminalColors.Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        "Stock purchasing, trading, and brokerage execution are permanently unavailable. 100% live market data — zero mock or dummy figures.",
                        color = TerminalColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // Watchlist Header + Add Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "GLOBAL WATCHLIST (${state.watchlist.size})",
                    color = TerminalColors.Amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(TerminalColors.AmberDim)
                        .border(1.dp, TerminalColors.Amber, RoundedCornerShape(7.dp))
                        .clickable(onClick = onOpenSearch)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = TerminalColors.Amber, modifier = Modifier.size(14.dp))
                    Text("ADD SYMBOL", color = TerminalColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }

        items(state.watchlist, key = { "wl_${it.uniqueKey}" }) { q ->
            EquityTerminalRow(
                quote = q,
                isWatched = true,
                onToggleWatch = { onToggleWatch(q) },
                onClick = { onSelectQuote(q) }
            )
        }

        // Analytical Price Alerts Section
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                "ANALYTICAL PRICE THRESHOLD ALERTS (${state.alerts.size})",
                color = TerminalColors.Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
            if (state.alerts.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Open any stock or index and tap the bell icon to monitor a live target price threshold.",
                    color = TerminalColors.TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        items(state.alerts, key = { it.id }) { alert ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TerminalColors.Surface)
                    .border(1.dp, TerminalColors.Border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = TerminalColors.Amber, modifier = Modifier.size(18.dp))
                    Column {
                        Text(alert.displaySymbol, color = TerminalColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, style = MonoTabular)
                        Text(
                            text = "Alert when price ${if (alert.above) "≥" else "≤"} ${String.format(Locale.US, "%.2f", alert.targetPrice)}",
                            color = TerminalColors.TextSecondary,
                            fontSize = 11.sp,
                            style = MonoTabular
                        )
                    }
                }
                IconButton(onClick = { onRemoveAlert(alert.id) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete alert", tint = TerminalColors.Crimson)
                }
            }
        }

        // Live Polling Interval & Multi-Provider Feed Telemetry Diagnostics
        item {
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TerminalColors.Surface)
                    .border(1.dp, TerminalColors.Border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("LIVE FEED TELEMETRY & POLLING", color = TerminalColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Row(
                        modifier = Modifier.clickable(onClick = onRefreshNow),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = TerminalColors.Cyan, modifier = Modifier.size(14.dp))
                        Text("SYNC NOW", color = TerminalColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    for ((sec, lbl) in listOf(10 to "10s", 20 to "20s", 30 to "30s", 60 to "60s", 0 to "MANUAL")) {
                        val active = state.refreshIntervalSec == sec
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) TerminalColors.Amber else TerminalColors.SurfaceElevated)
                                .clickable { onSetRefreshSeconds(sec) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (active) Color.Black else TerminalColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                FeedHealthRow("CNBC Real-Time Global Quotes & OHLCV", state.feedHealth.cnbcStatus)
                FeedHealthRow("TradingView 12-Market Regional Scanners", state.feedHealth.tradingViewStatus)
                FeedHealthRow("Global Financial RSS & Google News Wire", state.feedHealth.newsWireStatus)
                FeedHealthRow("Last Live Telemetry Sync", state.feedHealth.lastSyncTime)
            }
        }

        item { Spacer(Modifier.height(18.dp)) }
    }
}

@Composable
private fun FeedHealthRow(label: String, status: String) {
    val ok = status.startsWith("LIVE")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TerminalColors.TextSecondary, fontSize = 11.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (ok) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(TerminalColors.Emerald))
            }
            Text(
                status,
                color = if (ok) TerminalColors.Emerald else TerminalColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                style = MonoTabular
            )
        }
    }
}

@Composable
private fun LabTabChip(label: String, active: Boolean, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) color.copy(alpha = 0.22f) else TerminalColors.Surface)
            .border(1.dp, if (active) color else TerminalColors.Border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) color else TerminalColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun AddCustomNewsFeedDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, Boolean) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var isDirectRss by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TerminalColors.SurfaceElevated,
        title = {
            Text("Add Live News Feed / Person", color = TerminalColors.Amber, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Track live real-time news for ANY person, CEO, company, stock, or paste ANY direct RSS/Atom feed URL.",
                    color = TerminalColors.TextSecondary,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabTabChip("PERSON / TOPIC", !isDirectRss, TerminalColors.Amber, Modifier.weight(1f)) { isDirectRss = false }
                    LabTabChip("DIRECT RSS URL", isDirectRss, TerminalColors.Cyan, Modifier.weight(1f)) { isDirectRss = true }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Tab Label (e.g. Warren Buffett, OPEC, Reuters)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TerminalColors.Amber,
                        focusedTextColor = TerminalColors.TextPrimary,
                        unfocusedTextColor = TerminalColors.TextPrimary
                    )
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = {
                        Text(if (isDirectRss) "https://example.com/rss.xml" else "Search Query (e.g. \"Jensen Huang\" OR NVDA)")
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TerminalColors.Cyan,
                        focusedTextColor = TerminalColors.TextPrimary,
                        unfocusedTextColor = TerminalColors.TextPrimary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (target.isNotBlank()) onAdd(label, target, isDirectRss)
            }) {
                Text("PIN LIVE FEED", color = TerminalColors.Amber, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TerminalColors.TextSecondary)
            }
        }
    )
}
