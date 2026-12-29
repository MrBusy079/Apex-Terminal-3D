package com.apexterminal.markets3d.data

import kotlinx.serialization.Serializable

enum class MarketRegion(val label: String, val shortLabel: String) {
    AMERICAS("Americas", "US / AMER"),
    ASIA_PACIFIC("Asia-Pacific", "ASIA"),
    EUROPE("Europe", "EUROPE"),
    MACRO_BONDS("Bonds & Yields", "YIELDS"),
    COMMODITIES("Commodities", "CMDTY"),
    FOREX("Foreign Exchange", "FX"),
    CRYPTO("Digital Assets", "CRYPTO")
}

enum class ScreenerSort(val label: String, val tvSortField: String, val ascending: Boolean) {
    MARKET_CAP("Mega Cap", "market_cap_basic", false),
    TOP_GAINERS("Top Gainers", "change", false),
    TOP_LOSERS("Top Losers", "change", true),
    MOST_ACTIVE("Most Active", "volume", false),
    STRONG_BUY("Strong Tech", "Recommend.All", false),
    OVERSOLD_RSI("Oversold RSI", "RSI", true)
}

enum class ChartTimeframe(
    val label: String,
    val cnbcKey: String,
    val yahooRange: String,
    val yahooInterval: String
) {
    D1("1D", "1D", "1d", "5m"),
    D5("5D", "5D", "5d", "15m"),
    M1("1M", "1M", "1mo", "1d"),
    M3("3M", "3M", "3mo", "1d"),
    M6("6M", "6M", "6mo", "1d"),
    Y1("1Y", "1Y", "1y", "1d"),
    Y5("5Y", "5Y", "5y", "1wk")
}

@Serializable
data class MarketQuote(
    val symbol: String,
    val cnbcSymbol: String,
    val yahooSymbol: String,
    val tvSymbol: String = "",
    val name: String,
    val region: MarketRegion,
    val country: String = "",
    val exchange: String = "",
    val currency: String = "USD",
    val sector: String = "",
    val price: Double = Double.NaN,
    val change: Double = Double.NaN,
    val changePercent: Double = Double.NaN,
    val open: Double = Double.NaN,
    val high: Double = Double.NaN,
    val low: Double = Double.NaN,
    val prevClose: Double = Double.NaN,
    val volume: Long = 0L,
    val marketCap: Double = Double.NaN,
    val marketCapFormatted: String = "",
    val peRatio: Double = Double.NaN,
    val eps: Double = Double.NaN,
    val beta: Double = Double.NaN,
    val dividendYield: String = "",
    val week52High: Double = Double.NaN,
    val week52Low: Double = Double.NaN,
    val debtToEquity: String = "",
    val rsi14: Double = Double.NaN,
    val macd: Double = Double.NaN,
    val sma20: Double = Double.NaN,
    val sma50: Double = Double.NaN,
    val sma200: Double = Double.NaN,
    val techRating: Double = Double.NaN,
    val marketStatus: String = "",
    val extendedPrice: String = "",
    val extendedChangePct: String = "",
    val extendedLabel: String = "",
    val lastUpdated: String = "",
    val sourceProvider: String = "",
    val isYield: Boolean = false,
    val lat: Double = Double.NaN,
    val lon: Double = Double.NaN
) {
    val hasLivePrice: Boolean get() = !price.isNaN() && price.isFinite()
    val isPositive: Boolean get() = if (!changePercent.isNaN()) changePercent >= 0.0 else if (!change.isNaN()) change >= 0.0 else true
    val uniqueKey: String get() = tvSymbol.ifBlank { cnbcSymbol.ifBlank { symbol } }
}

data class CandleBar(
    val timestampMillis: Long,
    val label: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

data class TechnicalAnalytics(
    val sma20: List<Double?> = emptyList(),
    val sma50: List<Double?> = emptyList(),
    val bollingerUpper: List<Double?> = emptyList(),
    val bollingerLower: List<Double?> = emptyList(),
    val rsi14: List<Double?> = emptyList(),
    val macdLine: List<Double?> = emptyList(),
    val macdSignal: List<Double?> = emptyList(),
    val macdHistogram: List<Double?> = emptyList(),
    val latestRsi: Double? = null,
    val latestMacd: Double? = null,
    val latestMacdSignal: Double? = null,
    val annualizedVolatilityPct: Double? = null,
    val maxDrawdownPct: Double? = null,
    val periodReturnPct: Double? = null,
    val sharpeProxy: Double? = null,
    val compositeScore: Float = 0f,
    val compositeSignal: String = "NEUTRAL"
)

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val url: String,
    val source: String,
    val category: String,
    val publishedLabel: String,
    val publishedMillis: Long,
    val imageUrl: String = ""
)

@Serializable
data class CustomNewsFeed(
    val id: String,
    val label: String,
    val queryOrUrl: String,
    val isDirectRssUrl: Boolean = false
)

@Serializable
data class PriceAlertRule(
    val id: String,
    val symbolKey: String,
    val displaySymbol: String,
    val targetPrice: Double,
    val above: Boolean
)

data class LiveTvChannel(
    val id: String,
    val name: String,
    val shortName: String,
    val region: String,
    val tagline: String,
    val hlsUrl: String,
    val accentColorHex: Long
)

data class VideoClip(
    val id: String,
    val title: String,
    val channel: String,
    val publishedLabel: String,
    val publishedMillis: Long,
    val thumbnailUrl: String,
    val watchUrl: String
)

data class SecFiling(
    val accessionNumber: String,
    val form: String,
    val filingDate: String,
    val reportDate: String,
    val description: String,
    val documentUrl: String
)

data class ExchangeClockStatus(
    val city: String,
    val exchangeCode: String,
    val region: MarketRegion,
    val localTime: String,
    val status: String,
    val isOpen: Boolean
)

data class LiveFeedHealth(
    val cnbcStatus: String = "CONNECTING",
    val tradingViewStatus: String = "CONNECTING",
    val newsWireStatus: String = "CONNECTING",
    val lastSyncTime: String = "--:--:--"
)
