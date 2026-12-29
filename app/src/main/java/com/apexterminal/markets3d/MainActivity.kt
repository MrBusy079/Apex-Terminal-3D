package com.apexterminal.markets3d

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apexterminal.markets3d.ui.ApexTerminalTheme
import com.apexterminal.markets3d.ui.GlobalCommandSearchOverlay
import com.apexterminal.markets3d.ui.LiveTickerTape
import com.apexterminal.markets3d.ui.LiveTvScreen
import com.apexterminal.markets3d.ui.Markets3DLabScreen
import com.apexterminal.markets3d.ui.MonoTabular
import com.apexterminal.markets3d.ui.StockDetailScreen
import com.apexterminal.markets3d.ui.TerminalColors
import com.apexterminal.markets3d.ui.TerminalOverviewScreen
import com.apexterminal.markets3d.ui.UniversalNewsScreen
import com.apexterminal.markets3d.ui.WatchlistAlertsScreen
import com.apexterminal.markets3d.viewmodel.TerminalTab
import com.apexterminal.markets3d.viewmodel.TerminalViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApexTerminalTheme {
                ApexTerminalRoot()
            }
        }
    }
}

@Composable
private fun ApexTerminalRoot(vm: TerminalViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()

    // Handle hardware back cleanly for Search & Stock Detail screens
    BackHandler(enabled = state.stockDetail != null || state.isSearchOpen) {
        when {
            state.stockDetail != null -> vm.closeStockDetail()
            state.isSearchOpen -> vm.closeGlobalSearch()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        when {
            state.stockDetail != null -> {
                val detail = state.stockDetail!!
                StockDetailScreen(
                    state = detail,
                    isWatched = vm.isInWatchlist(detail.quote),
                    onBack = { vm.closeStockDetail() },
                    onToggleWatch = { vm.toggleWatchlist(detail.quote) },
                    onSelectTimeframe = { vm.selectDetailTimeframe(it) },
                    onAddAlert = { target, above -> vm.addPriceAlert(detail.quote, target, above) }
                )
            }

            state.isSearchOpen -> {
                GlobalCommandSearchOverlay(
                    query = state.searchQuery,
                    isSearching = state.isSearching,
                    results = state.searchResults,
                    benchmarks = state.benchmarks,
                    isWatched = { vm.isInWatchlist(it) },
                    onQueryChange = { vm.updateSearchQuery(it) },
                    onToggleWatch = { vm.toggleWatchlist(it) },
                    onSelectQuote = { vm.openStockDetail(it) },
                    onSearchNewsForQuery = { q ->
                        vm.closeGlobalSearch()
                        vm.selectTab(TerminalTab.NEWS)
                        vm.searchUniversalNews(q)
                    },
                    onClose = { vm.closeGlobalSearch() }
                )
            }

            else -> {
                Scaffold(
                    containerColor = TerminalColors.Background,
                    topBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TerminalTopCommandBar(
                                lastSync = state.feedHealth.lastSyncTime,
                                isRefreshing = state.isRefreshing,
                                onOpenSearch = { vm.openGlobalSearch() },
                                onRefresh = { vm.refreshAllLiveData(isManual = true) }
                            )
                            if (state.activeTab != TerminalTab.LIVE_TV) {
                                LiveTickerTape(
                                    quotes = state.benchmarks,
                                    onSelectQuote = { vm.openStockDetail(it) }
                                )
                            }
                        }
                    },
                    bottomBar = {
                        TerminalBottomNavBar(
                            activeTab = state.activeTab,
                            onSelectTab = { vm.selectTab(it) }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (state.activeTab) {
                            TerminalTab.OVERVIEW -> TerminalOverviewScreen(
                                state = state,
                                isWatched = { vm.isInWatchlist(it) },
                                onSelectRegion = { vm.selectOverviewRegion(it) },
                                onSelectQuote = { vm.openStockDetail(it) },
                                onToggleWatch = { vm.toggleWatchlist(it) },
                                onOpenNewsTab = { vm.selectTab(TerminalTab.NEWS) },
                                onOpen3DLabTab = { vm.selectTab(TerminalTab.LAB_3D) },
                                onRefresh = { vm.refreshAllLiveData(isManual = true) }
                            )

                            TerminalTab.LAB_3D -> Markets3DLabScreen(
                                state = state,
                                isWatched = { vm.isInWatchlist(it) },
                                onSelectScanner = { spec, sort -> vm.loadScreener(spec, sort) },
                                onSelectQuote = { vm.openStockDetail(it) },
                                onToggleWatch = { vm.toggleWatchlist(it) }
                            )

                            TerminalTab.LIVE_TV -> LiveTvScreen(
                                selectedChannel = state.selectedTvChannel,
                                videoClips = state.videoClips,
                                benchmarks = state.benchmarks,
                                onSelectChannel = { vm.selectTvChannel(it) },
                                onSelectQuote = { vm.openStockDetail(it) },
                                onRefreshClips = { vm.loadVideoClips() }
                            )

                            TerminalTab.NEWS -> UniversalNewsScreen(
                                state = state,
                                onSelectCategory = { vm.loadNewsWire(it) },
                                onSearchNews = { vm.searchUniversalNews(it) },
                                onSelectCustomFeed = { vm.selectCustomNewsFeed(it) },
                                onAddCustomFeed = { lbl, target, isRss -> vm.addCustomNewsFeed(lbl, target, isRss) },
                                onRemoveCustomFeed = { vm.removeCustomNewsFeed(it) }
                            )

                            TerminalTab.WATCHLIST -> WatchlistAlertsScreen(
                                state = state,
                                onSelectQuote = { vm.openStockDetail(it) },
                                onToggleWatch = { vm.toggleWatchlist(it) },
                                onOpenSearch = { vm.openGlobalSearch() },
                                onRemoveAlert = { vm.removePriceAlert(it) },
                                onSetRefreshSeconds = { vm.setRefreshInterval(it) },
                                onRefreshNow = { vm.refreshAllLiveData(isManual = true) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalTopCommandBar(
    lastSync: String,
    isRefreshing: Boolean,
    onOpenSearch: () -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TerminalColors.Surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(TerminalColors.Emerald))
                Text(
                    text = "APEX TERMINAL",
                    color = TerminalColors.Amber,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "3D",
                    color = TerminalColors.Cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TerminalColors.CyanDim)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            Text(
                text = "LIVE ANALYTICS ONLY • SYNC $lastSync",
                color = TerminalColors.TextMuted,
                fontSize = 9.sp,
                style = MonoTabular
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TerminalColors.SurfaceElevated)
                    .border(1.dp, TerminalColors.BorderBright, RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Search", tint = TerminalColors.Amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("CMD / SEARCH", color = TerminalColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }

            IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                if (isRefreshing) {
                    CircularProgressIndicator(color = TerminalColors.Amber, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh Live Feeds", tint = TerminalColors.Cyan, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun TerminalBottomNavBar(
    activeTab: TerminalTab,
    onSelectTab: (TerminalTab) -> Unit
) {
    val navItems: List<Triple<TerminalTab, ImageVector, String>> = listOf(
        Triple(TerminalTab.OVERVIEW, Icons.Filled.ShowChart, "TERMINAL"),
        Triple(TerminalTab.LAB_3D, Icons.Filled.Public, "3D LAB"),
        Triple(TerminalTab.LIVE_TV, Icons.Filled.LiveTv, "LIVE TV"),
        Triple(TerminalTab.NEWS, Icons.Filled.Newspaper, "NEWS"),
        Triple(TerminalTab.WATCHLIST, Icons.Filled.Bookmark, "WATCH")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF080B12))
            .border(width = 0.5.dp, color = TerminalColors.Border)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for ((tab, icon, label) in navItems) {
            val active = tab == activeTab
            val color = when {
                active && tab == TerminalTab.LAB_3D -> TerminalColors.Cyan
                active && tab == TerminalTab.LIVE_TV -> TerminalColors.Crimson
                active -> TerminalColors.Amber
                else -> TerminalColors.TextMuted
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(21.dp))
                Text(
                    text = label,
                    color = color,
                    fontSize = 9.sp,
                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
