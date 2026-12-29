package com.apexterminal.markets3d.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.terminalDataStore by preferencesDataStore(name = "apex_terminal_prefs")

/**
 * Local persistence for personal Watchlist, Custom Tracked People/Topics/RSS Feeds,
 * Price Alert Rules (analytical-only), and Live Refresh Cadence.
 */
class TerminalPreferences(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val KEY_WATCHLIST = stringPreferencesKey("watchlist_quotes_v1")
        private val KEY_CUSTOM_FEEDS = stringPreferencesKey("custom_news_feeds_v1")
        private val KEY_ALERTS = stringPreferencesKey("price_alerts_v1")
        private val KEY_REFRESH_SEC = intPreferencesKey("refresh_interval_sec_v1")

        val defaultWatchlist: List<MarketQuote> = listOf(
            MarketQuote("AAPL", "AAPL", "AAPL", "NASDAQ:AAPL", "Apple Inc.", MarketRegion.AMERICAS, "US", "NASDAQ", "USD"),
            MarketQuote("NVDA", "NVDA", "NVDA", "NASDAQ:NVDA", "NVIDIA Corp.", MarketRegion.AMERICAS, "US", "NASDAQ", "USD"),
            MarketQuote("MSFT", "MSFT", "MSFT", "NASDAQ:MSFT", "Microsoft Corp.", MarketRegion.AMERICAS, "US", "NASDAQ", "USD"),
            MarketQuote("7203", "7203.T-JP", "7203.T", "TSE:7203", "Toyota Motor Corp.", MarketRegion.ASIA_PACIFIC, "Japan", "TSE", "JPY"),
            MarketQuote("700", "700-HK", "0700.HK", "HKEX:700", "Tencent Holdings", MarketRegion.ASIA_PACIFIC, "Hong Kong", "HKEX", "HKD"),
            MarketQuote("2330", "2330-TW", "2330.TW", "TWSE:2330", "TSMC", MarketRegion.ASIA_PACIFIC, "Taiwan", "TWSE", "TWD"),
            MarketQuote("ASML", "ASML-NL", "ASML.AS", "EURONEXT:ASML", "ASML Holding N.V.", MarketRegion.EUROPE, "Netherlands", "EURONEXT", "EUR"),
            MarketQuote("SAP", "SAP-DE", "SAP.DE", "XETR:SAP", "SAP SE", MarketRegion.EUROPE, "Germany", "XETRA", "EUR"),
            MarketQuote("SHEL", "SHEL-GB", "SHEL.L", "LSE:SHEL", "Shell plc", MarketRegion.EUROPE, "UK", "LSE", "GBX")
        )

        val defaultCustomFeeds: List<CustomNewsFeed> = listOf(
            CustomNewsFeed("fed_powell", "Federal Reserve", "Federal Reserve interest rates Jerome Powell", false),
            CustomNewsFeed("ai_semis", "AI & Chips", "NVIDIA TSMC semiconductors artificial intelligence stocks", false),
            CustomNewsFeed("boj_asia", "Asia Central Banks", "Bank of Japan PBOC Nikkei Hang Seng", false),
            CustomNewsFeed("ecb_europe", "ECB & Europe", "European Central Bank FTSE DAX inflation", false)
        )
    }

    val watchlistFlow: Flow<List<MarketQuote>> = context.terminalDataStore.data.map { prefs ->
        val raw = prefs[KEY_WATCHLIST]
        if (raw.isNullOrBlank()) {
            defaultWatchlist
        } else {
            try {
                json.decodeFromString<List<MarketQuote>>(raw)
            } catch (_: Exception) {
                defaultWatchlist
            }
        }
    }

    val customFeedsFlow: Flow<List<CustomNewsFeed>> = context.terminalDataStore.data.map { prefs ->
        val raw = prefs[KEY_CUSTOM_FEEDS]
        if (raw.isNullOrBlank()) {
            defaultCustomFeeds
        } else {
            try {
                json.decodeFromString<List<CustomNewsFeed>>(raw)
            } catch (_: Exception) {
                defaultCustomFeeds
            }
        }
    }

    val alertsFlow: Flow<List<PriceAlertRule>> = context.terminalDataStore.data.map { prefs ->
        val raw = prefs[KEY_ALERTS]
        if (raw.isNullOrBlank()) emptyList() else try {
            json.decodeFromString<List<PriceAlertRule>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    val refreshSecondsFlow: Flow<Int> = context.terminalDataStore.data.map { prefs ->
        prefs[KEY_REFRESH_SEC] ?: 20
    }

    suspend fun saveWatchlist(list: List<MarketQuote>) {
        context.terminalDataStore.edit { prefs ->
            prefs[KEY_WATCHLIST] = json.encodeToString(list)
        }
    }

    suspend fun saveCustomFeeds(feeds: List<CustomNewsFeed>) {
        context.terminalDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_FEEDS] = json.encodeToString(feeds)
        }
    }

    suspend fun saveAlerts(alerts: List<PriceAlertRule>) {
        context.terminalDataStore.edit { prefs ->
            prefs[KEY_ALERTS] = json.encodeToString(alerts)
        }
    }

    suspend fun setRefreshSeconds(sec: Int) {
        context.terminalDataStore.edit { prefs ->
            prefs[KEY_REFRESH_SEC] = sec
        }
    }
}
