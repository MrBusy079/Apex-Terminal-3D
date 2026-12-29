package com.apexterminal.markets3d.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apexterminal.markets3d.data.CandleBar
import com.apexterminal.markets3d.data.ChartTimeframe
import com.apexterminal.markets3d.data.CustomNewsFeed
import com.apexterminal.markets3d.data.ExchangeClockStatus
import com.apexterminal.markets3d.data.LiveFeedHealth
import com.apexterminal.markets3d.data.LiveMarketRepository
import com.apexterminal.markets3d.data.LiveNewsRepository
import com.apexterminal.markets3d.data.LiveTvChannel
import com.apexterminal.markets3d.data.MarketCatalog
import com.apexterminal.markets3d.data.MarketQuote
import com.apexterminal.markets3d.data.MarketRegion
import com.apexterminal.markets3d.data.NewsArticle
import com.apexterminal.markets3d.data.PriceAlertRule
import com.apexterminal.markets3d.data.RegionalMarketSpec
import com.apexterminal.markets3d.data.ScreenerSort
import com.apexterminal.markets3d.data.SecFiling
import com.apexterminal.markets3d.data.TechnicalAnalytics
import com.apexterminal.markets3d.data.TechnicalCalculator
import com.apexterminal.markets3d.data.TerminalPreferences
import com.apexterminal.markets3d.data.VideoClip
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class TerminalTab(val label: String) {
    OVERVIEW("Terminal"),
    LAB_3D("3D Lab"),
    LIVE_TV("Live TV"),
    NEWS("News Wire"),
    WATCHLIST("Watchlist")
}

data class StockDetailState(
    val quote: MarketQuote,
    val timeframe: ChartTimeframe = ChartTimeframe.D1,
    val candles: List<CandleBar> = emptyList(),
    val analytics: TechnicalAnalytics = TechnicalAnalytics(),
    val news: List<NewsArticle> = emptyList(),
    val secFilings: List<SecFiling> = emptyList(),
    val isLoadingQuote: Boolean = true,
    val isLoadingChart: Boolean = true,
    val isLoadingNews: Boolean = true,
    val isLoadingFilings: Boolean = true
)

data class TerminalUiState(
    val activeTab: TerminalTab = TerminalTab.OVERVIEW,
    val selectedOverviewRegion: MarketRegion = MarketRegion.AMERICAS,
    val benchmarks: List<MarketQuote> = emptyList(),
    val americasLeaders: List<MarketQuote> = emptyList(),
    val asiaLeaders: List<MarketQuote> = emptyList(),
    val europeLeaders: List<MarketQuote> = emptyList(),
    val selectedScannerSpec: RegionalMarketSpec = MarketCatalog.regionalScanners.first(),
    val selectedScreenerSort: ScreenerSort = ScreenerSort.MARKET_CAP,
    val screenerStocks: List<MarketQuote> = emptyList(),
    val isLoadingScreener: Boolean = false,
    val exchangeClocks: List<ExchangeClockStatus> = MarketCatalog.getGlobalExchangeClocks(),
    val watchlist: List<MarketQuote> = emptyList(),
    val alerts: List<PriceAlertRule> = emptyList(),
    val triggeredAlerts: List<String> = emptyList(),
    val refreshIntervalSec: Int = 20,
    val selectedNewsCategory: String = "All",
    val newsArticles: List<NewsArticle> = emptyList(),
    val isLoadingNews: Boolean = false,
    val customNewsFeeds: List<CustomNewsFeed> = emptyList(),
    val activeCustomFeed: CustomNewsFeed? = null,
    val activeNewsSearchQuery: String = "",
    val selectedTvChannel: LiveTvChannel = MarketCatalog.liveTvChannels.first(),
    val videoClips: List<VideoClip> = emptyList(),
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<MarketQuote> = emptyList(),
    val isSearching: Boolean = false,
    val stockDetail: StockDetailState? = null,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val feedHealth: LiveFeedHealth = LiveFeedHealth(),
    val statusNotice: String? = null
)

class TerminalViewModel(application: Application) : AndroidViewModel(application) {

    private val marketRepo = LiveMarketRepository()
    private val newsRepo = LiveNewsRepository(marketRepo.client)
    private val prefs = TerminalPreferences(application.applicationContext)

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null
    private var searchJob: Job? = null
    private var detailJob: Job? = null
    private var screenerJob: Job? = null
    private var newsJob: Job? = null

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val savedWatchlist = prefs.watchlistFlow.first()
            val savedFeeds = prefs.customFeedsFlow.first()
            val savedAlerts = prefs.alertsFlow.first()
            val savedRefresh = prefs.refreshSecondsFlow.first()

            _uiState.update {
                it.copy(
                    watchlist = savedWatchlist,
                    customNewsFeeds = savedFeeds,
                    alerts = savedAlerts,
                    refreshIntervalSec = savedRefresh
                )
            }

            // Concurrently load ALL live feeds on cold start
            refreshAllLiveData(isManual = false)
            loadScreener(MarketCatalog.regionalScanners.first(), ScreenerSort.MARKET_CAP)
            loadNewsWire("All")
            loadVideoClips()
            startLivePolling(savedRefresh)
        }
    }

    private fun startLivePolling(intervalSec: Int) {
        pollingJob?.cancel()
        if (intervalSec <= 0) return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalSec * 1000L)
                refreshLivePricesTick()
            }
        }
    }

    fun setRefreshInterval(sec: Int) {
        viewModelScope.launch {
            prefs.setRefreshSeconds(sec)
            _uiState.update { it.copy(refreshIntervalSec = sec) }
            startLivePolling(sec)
        }
    }

    fun selectTab(tab: TerminalTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectOverviewRegion(region: MarketRegion) {
        _uiState.update { it.copy(selectedOverviewRegion = region) }
    }

    fun selectTvChannel(channel: LiveTvChannel) {
        _uiState.update { it.copy(selectedTvChannel = channel) }
    }

    fun refreshAllLiveData(isManual: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = isManual) }
            val benchDeferred = async { marketRepo.fetchGlobalBenchmarks() }
            val usDeferred = async { marketRepo.fetchRegionalEquities(MarketCatalog.regionalScanners[0], ScreenerSort.MARKET_CAP, 20) }
            val asiaDeferred = async { marketRepo.fetchContinentLeaders(MarketRegion.ASIA_PACIFIC, ScreenerSort.MARKET_CAP) }
            val euDeferred = async { marketRepo.fetchContinentLeaders(MarketRegion.EUROPE, ScreenerSort.MARKET_CAP) }
            val watchDeferred = async { marketRepo.refreshWatchlist(_uiState.value.watchlist) }

            val (benchmarks, cnbcOk) = benchDeferred.await()
            val us = usDeferred.await()
            val asia = asiaDeferred.await()
            val eu = euDeferred.await()
            val refreshedWatchlist = watchDeferred.await()

            val tvOk = us.isNotEmpty() || asia.isNotEmpty() || eu.isNotEmpty()
            val nowStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            val triggered = evaluateAlerts(_uiState.value.alerts, benchmarks + refreshedWatchlist + us + asia + eu)

            _uiState.update { s ->
                s.copy(
                    benchmarks = if (benchmarks.isNotEmpty()) benchmarks else s.benchmarks,
                    americasLeaders = if (us.isNotEmpty()) us else s.americasLeaders,
                    asiaLeaders = if (asia.isNotEmpty()) asia else s.asiaLeaders,
                    europeLeaders = if (eu.isNotEmpty()) eu else s.europeLeaders,
                    watchlist = if (refreshedWatchlist.isNotEmpty()) refreshedWatchlist else s.watchlist,
                    exchangeClocks = MarketCatalog.getGlobalExchangeClocks(),
                    triggeredAlerts = triggered,
                    isInitialLoading = false,
                    isRefreshing = false,
                    feedHealth = s.feedHealth.copy(
                        cnbcStatus = if (cnbcOk) "LIVE" else "FALLBACK",
                        tradingViewStatus = if (tvOk) "LIVE" else "RETRYING",
                        lastSyncTime = nowStr
                    ),
                    statusNotice = if (benchmarks.isEmpty() && !tvOk) {
                        "Unable to reach live market feeds. Check internet connection and tap Refresh."
                    } else null
                )
            }
        }
    }

    private suspend fun refreshLivePricesTick() {
        val (benchmarks, cnbcOk) = marketRepo.fetchGlobalBenchmarks()
        val refreshedWatchlist = marketRepo.refreshWatchlist(_uiState.value.watchlist)
        val nowStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val triggered = evaluateAlerts(_uiState.value.alerts, benchmarks + refreshedWatchlist)
        _uiState.update { s ->
            s.copy(
                benchmarks = if (benchmarks.isNotEmpty()) benchmarks else s.benchmarks,
                watchlist = if (refreshedWatchlist.isNotEmpty()) refreshedWatchlist else s.watchlist,
                exchangeClocks = MarketCatalog.getGlobalExchangeClocks(),
                triggeredAlerts = triggered,
                feedHealth = s.feedHealth.copy(
                    cnbcStatus = if (cnbcOk) "LIVE" else s.feedHealth.cnbcStatus,
                    lastSyncTime = nowStr
                )
            )
        }
    }

    fun loadScreener(spec: RegionalMarketSpec, sort: ScreenerSort) {
        screenerJob?.cancel()
        screenerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedScannerSpec = spec,
                    selectedScreenerSort = sort,
                    isLoadingScreener = true
                )
            }
            val list = marketRepo.fetchRegionalEquities(spec, sort, 30)
            _uiState.update {
                it.copy(
                    screenerStocks = list,
                    isLoadingScreener = false
                )
            }
        }
    }

    fun loadNewsWire(category: String) {
        newsJob?.cancel()
        newsJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedNewsCategory = category,
                    activeCustomFeed = null,
                    activeNewsSearchQuery = "",
                    isLoadingNews = true
                )
            }
            val articles = newsRepo.fetchWireCategory(category)
            _uiState.update { s ->
                s.copy(
                    newsArticles = articles,
                    isLoadingNews = false,
                    feedHealth = s.feedHealth.copy(
                        newsWireStatus = if (articles.isNotEmpty()) "LIVE (${articles.size})" else "EMPTY"
                    )
                )
            }
        }
    }

    fun searchUniversalNews(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) {
            loadNewsWire(_uiState.value.selectedNewsCategory)
            return
        }
        newsJob?.cancel()
        newsJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeNewsSearchQuery = clean,
                    activeCustomFeed = null,
                    isLoadingNews = true
                )
            }
            val articles = newsRepo.fetchLiveNewsForQuery(clean, "LIVE SEARCH")
            _uiState.update {
                it.copy(
                    newsArticles = articles,
                    isLoadingNews = false
                )
            }
        }
    }

    fun selectCustomNewsFeed(feed: CustomNewsFeed) {
        newsJob?.cancel()
        newsJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeCustomFeed = feed,
                    activeNewsSearchQuery = "",
                    isLoadingNews = true
                )
            }
            val articles = newsRepo.fetchCustomFeed(feed)
            _uiState.update {
                it.copy(
                    newsArticles = articles,
                    isLoadingNews = false
                )
            }
        }
    }

    fun addCustomNewsFeed(label: String, queryOrUrl: String, isDirectRssUrl: Boolean) {
        val cleanLabel = label.trim().ifBlank { queryOrUrl.trim().take(24) }
        val cleanTarget = queryOrUrl.trim()
        if (cleanTarget.isBlank()) return
        val newFeed = CustomNewsFeed(
            id = UUID.randomUUID().toString(),
            label = cleanLabel,
            queryOrUrl = cleanTarget,
            isDirectRssUrl = isDirectRssUrl || cleanTarget.startsWith("http://") || cleanTarget.startsWith("https://")
        )
        viewModelScope.launch {
            val updated = _uiState.value.customNewsFeeds + newFeed
            prefs.saveCustomFeeds(updated)
            _uiState.update { it.copy(customNewsFeeds = updated) }
            selectCustomNewsFeed(newFeed)
        }
    }

    fun removeCustomNewsFeed(feedId: String) {
        viewModelScope.launch {
            val updated = _uiState.value.customNewsFeeds.filterNot { it.id == feedId }
            prefs.saveCustomFeeds(updated)
            val wasActive = _uiState.value.activeCustomFeed?.id == feedId
            _uiState.update { it.copy(customNewsFeeds = updated) }
            if (wasActive) loadNewsWire("All")
        }
    }

    fun loadVideoClips() {
        viewModelScope.launch {
            val clips = newsRepo.fetchLiveVideoClips()
            if (clips.isNotEmpty()) {
                _uiState.update { it.copy(videoClips = clips) }
            }
        }
    }

    fun openGlobalSearch() {
        _uiState.update { it.copy(isSearchOpen = true) }
    }

    fun closeGlobalSearch() {
        _uiState.update { it.copy(isSearchOpen = false, searchQuery = "", searchResults = emptyList(), isSearching = false) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 1) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(280L)
            _uiState.update { it.copy(isSearching = true) }
            val results = marketRepo.searchGlobalSymbols(trimmed)
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun openStockDetail(quote: MarketQuote) {
        detailJob?.cancel()
        _uiState.update {
            it.copy(
                isSearchOpen = false,
                stockDetail = StockDetailState(quote = quote, timeframe = ChartTimeframe.M1)
            )
        }
        detailJob = viewModelScope.launch {
            val enrichedDeferred = async { marketRepo.fetchEnrichedQuote(quote) }
            val candlesDeferred = async { marketRepo.fetchCandles(quote, ChartTimeframe.M1) }
            val newsDeferred = async { newsRepo.fetchNewsForStock(quote) }
            val filingsDeferred = async {
                if (quote.region == MarketRegion.AMERICAS && !quote.symbol.startsWith(".") && !quote.isYield) {
                    marketRepo.fetchSecFilings(quote.symbol)
                } else emptyList()
            }

            val enriched = enrichedDeferred.await()
            val candles = candlesDeferred.await()
            val analytics = TechnicalCalculator.analyze(candles, enriched.techRating, ChartTimeframe.M1)
            _uiState.update { s ->
                s.copy(
                    stockDetail = s.stockDetail?.copy(
                        quote = enriched,
                        candles = candles,
                        analytics = analytics,
                        isLoadingQuote = false,
                        isLoadingChart = false
                    )
                )
            }

            val news = newsDeferred.await()
            val filings = filingsDeferred.await()
            _uiState.update { s ->
                s.copy(
                    stockDetail = s.stockDetail?.copy(
                        news = news,
                        secFilings = filings,
                        isLoadingNews = false,
                        isLoadingFilings = false
                    )
                )
            }
        }
    }

    fun selectDetailTimeframe(tf: ChartTimeframe) {
        val current = _uiState.value.stockDetail ?: return
        _uiState.update { s ->
            s.copy(stockDetail = s.stockDetail?.copy(timeframe = tf, isLoadingChart = true))
        }
        viewModelScope.launch {
            val candles = marketRepo.fetchCandles(current.quote, tf)
            val analytics = TechnicalCalculator.analyze(candles, current.quote.techRating, tf)
            _uiState.update { s ->
                s.copy(
                    stockDetail = s.stockDetail?.copy(
                        candles = candles,
                        analytics = analytics,
                        isLoadingChart = false
                    )
                )
            }
        }
    }

    fun closeStockDetail() {
        detailJob?.cancel()
        _uiState.update { it.copy(stockDetail = null) }
    }

    fun isInWatchlist(quote: MarketQuote): Boolean =
        _uiState.value.watchlist.any { it.uniqueKey == quote.uniqueKey || it.symbol == quote.symbol }

    fun toggleWatchlist(quote: MarketQuote) {
        viewModelScope.launch {
            val cur = _uiState.value.watchlist
            val exists = cur.any { it.uniqueKey == quote.uniqueKey || it.symbol == quote.symbol }
            val updated = if (exists) {
                cur.filterNot { it.uniqueKey == quote.uniqueKey || it.symbol == quote.symbol }
            } else {
                listOf(quote) + cur
            }
            prefs.saveWatchlist(updated)
            _uiState.update { it.copy(watchlist = updated) }
        }
    }

    fun addPriceAlert(quote: MarketQuote, targetPrice: Double, above: Boolean) {
        viewModelScope.launch {
            val rule = PriceAlertRule(
                id = UUID.randomUUID().toString(),
                symbolKey = quote.uniqueKey,
                displaySymbol = quote.symbol,
                targetPrice = targetPrice,
                above = above
            )
            val updated = _uiState.value.alerts + rule
            prefs.saveAlerts(updated)
            _uiState.update { it.copy(alerts = updated) }
        }
    }

    fun removePriceAlert(alertId: String) {
        viewModelScope.launch {
            val updated = _uiState.value.alerts.filterNot { it.id == alertId }
            prefs.saveAlerts(updated)
            _uiState.update { it.copy(alerts = updated) }
        }
    }

    private fun evaluateAlerts(rules: List<PriceAlertRule>, pool: List<MarketQuote>): List<String> {
        if (rules.isEmpty()) return emptyList()
        val byKey = pool.filter { it.hasLivePrice }.associateBy { it.uniqueKey }
        val bySym = pool.filter { it.hasLivePrice }.associateBy { it.symbol }
        val msgs = ArrayList<String>()
        for (r in rules) {
            val q = byKey[r.symbolKey] ?: bySym[r.displaySymbol] ?: continue
            val hit = if (r.above) q.price >= r.targetPrice else q.price <= r.targetPrice
            if (hit) {
                val dir = if (r.above) "≥" else "≤"
                msgs.add("${r.displaySymbol} crossed $dir ${String.format(Locale.US, "%.2f", r.targetPrice)} (Live: ${String.format(Locale.US, "%.2f", q.price)})")
            }
        }
        return msgs
    }
}
