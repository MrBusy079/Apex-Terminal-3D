package com.apexterminal.markets3d.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Multi-provider LIVE market data repository.
 * Sources (zero API keys required, zero mock data):
 *  1. CNBC Real-Time Quote & Intraday/Historical OHLCV Chart API (US, Asia, Europe, Bonds, Commodities, FX, Crypto)
 *  2. TradingView Global & Regional Exchange Scanners + Symbol Search v3 (12 global stock markets + technicals)
 *  3. Yahoo Finance v8 Chart API (automatic chart & international quote fallback)
 *  4. SEC EDGAR Official Company Filings API (10-K, 10-Q, 8-K, Form 4)
 *  5. Kraken Public Crypto Ticker API & Frankfurter/ECB Live FX API (supplementary live feeds)
 */
class LiveMarketRepository(
    val client: OkHttpClient = defaultHttpClient()
) {
    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private const val BROWSER_UA = "Mozilla/5.0"
        private const val SEC_UA = "ApexTerminal3D/1.0 (markets-analytics@apexterminal.app)"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    @Volatile
    private var secTickerToCikCache: Map<String, String>? = null

    /**
     * Fetches ALL 53 live global benchmarks (Americas, Asia-Pacific, Europe indices,
     * 8-tenor US Treasury Yield Curve, Commodities, FX, Crypto) in one real-time batch.
     */
    suspend fun fetchGlobalBenchmarks(): Pair<List<MarketQuote>, Boolean> = withContext(Dispatchers.IO) {
        val templates = MarketCatalog.globalBenchmarkTemplates
        val symbolParam = templates.joinToString("|") { it.cnbcSymbol }
        val url = "https://quote.cnbc.com/quote-html-webservice/restQuote/symbolType/symbol" +
            "?symbols=${URLEncoder.encode(symbolParam, "UTF-8")}" +
            "&requestMethod=itv&noform=1&partnerId=2&fund=1&exthrs=1&output=json&events=1"

        val byCnbc = HashMap<String, JSONObject>()
        var cnbcOk = false
        try {
            val body = executeGet(url)
            if (!body.isNullOrBlank()) {
                val root = JSONObject(body)
                val quotesArr = root.optJSONObject("FormattedQuoteResult")?.optJSONArray("FormattedQuote")
                if (quotesArr != null) {
                    for (i in 0 until quotesArr.length()) {
                        val obj = quotesArr.optJSONObject(i) ?: continue
                        val sym = obj.optString("symbol")
                        if (sym.isNotBlank()) byCnbc[sym] = obj
                    }
                    cnbcOk = byCnbc.isNotEmpty()
                }
            }
        } catch (_: Exception) {
            cnbcOk = false
        }

        val merged = templates.mapNotNull { tmpl ->
            val obj = byCnbc[tmpl.cnbcSymbol]
            if (obj != null) {
                parseCnbcQuote(obj, tmpl)
            } else {
                null
            }
        }.filter { it.hasLivePrice }

        // If CNBC failed completely (e.g. carrier hiccup), fall back to TradingView global + Kraken + Frankfurter
        if (merged.isEmpty()) {
            val fallback = fetchBenchmarksFallback(templates)
            return@withContext fallback to fallback.isNotEmpty()
        }

        // Enrich any missing crypto live prices via Kraken if needed
        val hasCrypto = merged.any { it.region == MarketRegion.CRYPTO }
        val finalQuotes = if (!hasCrypto) {
            merged + fetchKrakenCryptoFallback()
        } else {
            merged
        }
        finalQuotes to cnbcOk
    }

    private fun fetchBenchmarksFallback(templates: List<MarketQuote>): List<MarketQuote> {
        val out = ArrayList<MarketQuote>()
        try {
            val tvTickers = templates.mapNotNull { it.tvSymbol.takeIf(String::isNotBlank) }
            val payload = JSONObject().apply {
                put("symbols", JSONObject().put("tickers", JSONArray(tvTickers)))
                put("columns", JSONArray(listOf("name", "close", "change", "change_abs", "volume", "open", "high", "low")))
            }
            val resp = executePost("https://scanner.tradingview.com/global/scan", payload.toString())
            if (!resp.isNullOrBlank()) {
                val data = JSONObject(resp).optJSONArray("data")
                val map = HashMap<String, JSONArray>()
                if (data != null) {
                    for (i in 0 until data.length()) {
                        val row = data.optJSONObject(i) ?: continue
                        val s = row.optString("s")
                        val d = row.optJSONArray("d")
                        if (s.isNotBlank() && d != null) map[s] = d
                    }
                }
                for (tmpl in templates) {
                    val d = map[tmpl.tvSymbol] ?: continue
                    val close = d.optDouble(1, Double.NaN)
                    if (close.isNaN()) continue
                    out.add(
                        tmpl.copy(
                            price = close,
                            changePercent = d.optDouble(2, Double.NaN),
                            change = d.optDouble(3, Double.NaN),
                            volume = d.optLong(4, 0L),
                            open = d.optDouble(5, Double.NaN),
                            high = d.optDouble(6, Double.NaN),
                            low = d.optDouble(7, Double.NaN),
                            sourceProvider = "TRADINGVIEW LIVE"
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun fetchKrakenCryptoFallback(): List<MarketQuote> {
        val out = ArrayList<MarketQuote>()
        try {
            val body = executeGet("https://api.kraken.com/0/public/Ticker?pair=XBTUSD,ETHUSD,SOLUSD") ?: return out
            val res = JSONObject(body).optJSONObject("result") ?: return out
            val pairs = listOf(
                Triple("XXBTZUSD", "BTC", "Bitcoin (BTC/USD)"),
                Triple("XETHZUSD", "ETH", "Ethereum (ETH/USD)"),
                Triple("SOLUSD", "SOL", "Solana (SOL/USD)")
            )
            for ((k, sym, name) in pairs) {
                val obj = res.optJSONObject(k) ?: continue
                val last = obj.optJSONArray("c")?.optString(0)?.toDoubleOrNull() ?: continue
                val open = obj.optString("o").toDoubleOrNull() ?: last
                val chg = last - open
                val chgPct = if (open > 0) (chg / open) * 100.0 else 0.0
                val high = obj.optJSONArray("h")?.optString(0)?.toDoubleOrNull() ?: Double.NaN
                val low = obj.optJSONArray("l")?.optString(0)?.toDoubleOrNull() ?: Double.NaN
                val vol = obj.optJSONArray("v")?.optString(1)?.toDoubleOrNull()?.toLong() ?: 0L
                out.add(
                    MarketQuote(
                        symbol = sym,
                        cnbcSymbol = "$sym.CM=",
                        yahooSymbol = "$sym-USD",
                        tvSymbol = "KRAKEN:${sym}USD",
                        name = name,
                        region = MarketRegion.CRYPTO,
                        country = "Global",
                        exchange = "KRAKEN 24/7",
                        currency = "USD",
                        price = last,
                        change = chg,
                        changePercent = chgPct,
                        open = open,
                        high = high,
                        low = low,
                        volume = vol,
                        marketStatus = "24/7 LIVE",
                        sourceProvider = "KRAKEN LIVE"
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    /**
     * Fetches live equities from any TradingView regional market scanner (US, Japan, HK, China,
     * Korea, Taiwan, India, Australia, UK, Germany, France, Switzerland) with primary-exchange filtering.
     */
    suspend fun fetchRegionalEquities(
        spec: RegionalMarketSpec,
        sort: ScreenerSort = ScreenerSort.MARKET_CAP,
        limit: Int = 30
    ): List<MarketQuote> = withContext(Dispatchers.IO) {
        val filters = JSONArray().apply {
            put(JSONObject().apply {
                put("left", "type")
                put("operation", "in_range")
                put("right", JSONArray(listOf("stock", "dr")))
            })
            put(JSONObject().apply {
                put("left", "close")
                put("operation", "greater")
                put("right", 0)
            })
            // Primary domestic exchange & currency filters so we surface authentic local blue chips
            when (spec.tvEndpoint) {
                "america" -> {
                    put(JSONObject().apply {
                        put("left", "exchange")
                        put("operation", "in_range")
                        put("right", JSONArray(listOf("NASDAQ", "NYSE")))
                    })
                    if (sort != ScreenerSort.MARKET_CAP) {
                        put(JSONObject().apply {
                            put("left", "market_cap_basic")
                            put("operation", "greater")
                            put("right", 2_000_000_000L)
                        })
                    }
                }
                "japan" -> put(JSONObject().apply {
                    put("left", "exchange"); put("operation", "equal"); put("right", "TSE")
                })
                "hongkong" -> {
                    put(JSONObject().apply {
                        put("left", "exchange"); put("operation", "equal"); put("right", "HKEX")
                    })
                    put(JSONObject().apply {
                        put("left", "currency"); put("operation", "equal"); put("right", "HKD")
                    })
                }
                "china" -> put(JSONObject().apply {
                    put("left", "exchange"); put("operation", "in_range"); put("right", JSONArray(listOf("SSE", "SZSE")))
                })
                "korea" -> put(JSONObject().apply {
                    put("left", "exchange"); put("operation", "equal"); put("right", "KRX")
                })
                "taiwan" -> put(JSONObject().apply {
                    put("left", "exchange"); put("operation", "equal"); put("right", "TWSE")
                })
                "india" -> put(JSONObject().apply {
                    put("left", "exchange"); put("operation", "equal"); put("right", "NSE")
                })
                "australia" -> put(JSONObject().apply {
                    put("left", "exchange"); put("operation", "equal"); put("right", "ASX")
                })
                "uk" -> {
                    put(JSONObject().apply {
                        put("left", "exchange"); put("operation", "equal"); put("right", "LSE")
                    })
                    put(JSONObject().apply {
                        put("left", "currency"); put("operation", "in_range"); put("right", JSONArray(listOf("GBX", "GBP")))
                    })
                }
                "germany" -> {
                    put(JSONObject().apply {
                        put("left", "exchange"); put("operation", "equal"); put("right", "XETR")
                    })
                    put(JSONObject().apply {
                        put("left", "country"); put("operation", "equal"); put("right", "Germany")
                    })
                }
                "france" -> put(JSONObject().apply {
                    put("left", "exchange"); put("operation", "equal"); put("right", "EURONEXT")
                })
                "switzerland" -> {
                    put(JSONObject().apply {
                        put("left", "exchange"); put("operation", "equal"); put("right", "SIX")
                    })
                    put(JSONObject().apply {
                        put("left", "currency"); put("operation", "equal"); put("right", "CHF")
                    })
                }
            }
            if (sort == ScreenerSort.OVERSOLD_RSI) {
                put(JSONObject().apply {
                    put("left", "RSI")
                    put("operation", "in_range")
                    put("right", JSONArray(listOf(5, 45)))
                })
            }
            if (sort == ScreenerSort.TOP_GAINERS || sort == ScreenerSort.TOP_LOSERS || sort == ScreenerSort.STRONG_BUY) {
                put(JSONObject().apply {
                    put("left", "volume")
                    put("operation", "greater")
                    put("right", 200_000)
                })
            }
        }

        val columns = listOf(
            "name", "description", "close", "change", "change_abs", "volume",
            "market_cap_basic", "price_earnings_ttm", "earnings_per_share_basic_ttm",
            "dividend_yield_recent", "Recommend.All", "RSI", "MACD.macd",
            "SMA20", "SMA50", "SMA200", "sector", "exchange", "currency",
            "price_52_week_high", "price_52_week_low", "beta_1_year", "open", "high", "low"
        )

        val payload = JSONObject().apply {
            put("filter", filters)
            put("options", JSONObject().put("lang", "en"))
            put("markets", JSONArray(listOf(spec.tvEndpoint)))
            put("symbols", JSONObject().put("query", JSONObject().put("types", JSONArray())).put("tickers", JSONArray()))
            put("columns", JSONArray(columns))
            put("sort", JSONObject().apply {
                put("sortBy", sort.tvSortField)
                put("sortOrder", if (sort.ascending) "asc" else "desc")
            })
            put("range", JSONArray(listOf(0, limit + 10)))
        }

        val out = ArrayList<MarketQuote>()
        val seen = HashSet<String>()
        try {
            val resp = executePost("https://scanner.tradingview.com/${spec.tvEndpoint}/scan", payload.toString())
            if (!resp.isNullOrBlank()) {
                val arr = JSONObject(resp).optJSONArray("data")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val row = arr.optJSONObject(i) ?: continue
                        val tvSym = row.optString("s")
                        val d = row.optJSONArray("d") ?: continue
                        val ticker = d.optString(0).trim()
                        if (ticker.isBlank() || !seen.add(ticker)) continue
                        val price = d.optDouble(2, Double.NaN)
                        if (price.isNaN() || price <= 0.0) continue
                        val exchange = d.optString(17).ifBlank { tvSym.substringBefore(":") }
                        val (cnbcSym, yahooSym) = MarketCatalog.resolveCrossProviderSymbols(exchange, ticker)
                        val mcap = d.optDouble(6, Double.NaN)
                        val divYield = d.optDouble(9, Double.NaN)

                        out.add(
                            MarketQuote(
                                symbol = ticker,
                                cnbcSymbol = cnbcSym,
                                yahooSymbol = yahooSym,
                                tvSymbol = tvSym,
                                name = d.optString(1).ifBlank { ticker },
                                region = spec.region,
                                country = spec.country,
                                exchange = exchange,
                                currency = d.optString(18).ifBlank { "USD" },
                                sector = d.optString(16),
                                price = price,
                                changePercent = d.optDouble(3, Double.NaN),
                                change = d.optDouble(4, Double.NaN),
                                volume = d.optLong(5, 0L),
                                marketCap = mcap,
                                marketCapFormatted = formatCompactNumber(mcap),
                                peRatio = d.optDouble(7, Double.NaN),
                                eps = d.optDouble(8, Double.NaN),
                                dividendYield = if (!divYield.isNaN() && divYield > 0) String.format(Locale.US, "%.2f%%", divYield) else "",
                                techRating = d.optDouble(10, Double.NaN),
                                rsi14 = d.optDouble(11, Double.NaN),
                                macd = d.optDouble(12, Double.NaN),
                                sma20 = d.optDouble(13, Double.NaN),
                                sma50 = d.optDouble(14, Double.NaN),
                                sma200 = d.optDouble(15, Double.NaN),
                                week52High = d.optDouble(19, Double.NaN),
                                week52Low = d.optDouble(20, Double.NaN),
                                beta = d.optDouble(21, Double.NaN),
                                open = d.optDouble(22, Double.NaN),
                                high = d.optDouble(23, Double.NaN),
                                low = d.optDouble(24, Double.NaN),
                                sourceProvider = "TRADINGVIEW LIVE"
                            )
                        )
                        if (out.size >= limit) break
                    }
                }
            }
        } catch (_: Exception) {
        }
        out
    }

    /**
     * Concurrently fetches live regional leaders for Asia-Pacific or Europe across all their major exchanges.
     */
    suspend fun fetchContinentLeaders(region: MarketRegion, sort: ScreenerSort = ScreenerSort.MARKET_CAP): List<MarketQuote> =
        coroutineScope {
            val specs = MarketCatalog.regionalScanners.filter { it.region == region }
            val perMarket = if (specs.size <= 1) 30 else 8
            val lists = specs.map { spec ->
                async { fetchRegionalEquities(spec, sort, perMarket) }
            }.awaitAll()
            val combined = lists.flatten()
            when (sort) {
                ScreenerSort.TOP_GAINERS -> combined.sortedByDescending { if (it.changePercent.isNaN()) -999.0 else it.changePercent }
                ScreenerSort.TOP_LOSERS -> combined.sortedBy { if (it.changePercent.isNaN()) 999.0 else it.changePercent }
                ScreenerSort.MOST_ACTIVE -> combined.sortedByDescending { it.volume }
                ScreenerSort.STRONG_BUY -> combined.sortedByDescending { if (it.techRating.isNaN()) -9.0 else it.techRating }
                ScreenerSort.OVERSOLD_RSI -> combined.sortedBy { if (it.rsi14.isNaN()) 999.0 else it.rsi14 }
                ScreenerSort.MARKET_CAP -> combined
            }
        }

    /**
     * Enriches any clicked stock/index/commodity with full live CNBC fundamentals + extended hours
     * AND live TradingView technical indicators, with Yahoo Finance automatic fallback.
     */
    suspend fun fetchEnrichedQuote(base: MarketQuote): MarketQuote = withContext(Dispatchers.IO) {
        var result = base
        // 1. Live CNBC Quote for extended hours, debt/equity, P/E, EPS, 52W, live timestamp
        if (base.cnbcSymbol.isNotBlank()) {
            try {
                val url = "https://quote.cnbc.com/quote-html-webservice/restQuote/symbolType/symbol" +
                    "?symbols=${URLEncoder.encode(base.cnbcSymbol, "UTF-8")}" +
                    "&requestMethod=itv&noform=1&partnerId=2&fund=1&exthrs=1&output=json&events=1"
                val body = executeGet(url)
                if (!body.isNullOrBlank()) {
                    val obj = JSONObject(body)
                        .optJSONObject("FormattedQuoteResult")
                        ?.optJSONArray("FormattedQuote")
                        ?.optJSONObject(0)
                    if (obj != null) {
                        val parsed = parseCnbcQuote(obj, result)
                        if (parsed.hasLivePrice) {
                            result = mergeQuotes(parsed, result)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 2. Live TradingView technicals & fundamentals enrichment if tvSymbol exists
        if (result.tvSymbol.isNotBlank()) {
            try {
                val payload = JSONObject().apply {
                    put("symbols", JSONObject().put("tickers", JSONArray(listOf(result.tvSymbol))))
                    put(
                        "columns",
                        JSONArray(
                            listOf(
                                "close", "change", "change_abs", "volume", "market_cap_basic",
                                "price_earnings_ttm", "earnings_per_share_basic_ttm", "Recommend.All",
                                "RSI", "MACD.macd", "SMA20", "SMA50", "SMA200", "sector",
                                "price_52_week_high", "price_52_week_low", "beta_1_year", "open", "high", "low"
                            )
                        )
                    )
                }
                val resp = executePost("https://scanner.tradingview.com/global/scan", payload.toString())
                if (!resp.isNullOrBlank()) {
                    val d = JSONObject(resp).optJSONArray("data")?.optJSONObject(0)?.optJSONArray("d")
                    if (d != null) {
                        val tvPrice = d.optDouble(0, Double.NaN)
                        result = result.copy(
                            price = if (result.hasLivePrice) result.price else tvPrice,
                            changePercent = if (!result.changePercent.isNaN()) result.changePercent else d.optDouble(1, Double.NaN),
                            change = if (!result.change.isNaN()) result.change else d.optDouble(2, Double.NaN),
                            volume = if (result.volume > 0L) result.volume else d.optLong(3, 0L),
                            marketCap = if (!result.marketCap.isNaN()) result.marketCap else d.optDouble(4, Double.NaN),
                            marketCapFormatted = result.marketCapFormatted.ifBlank { formatCompactNumber(d.optDouble(4, Double.NaN)) },
                            peRatio = if (!result.peRatio.isNaN()) result.peRatio else d.optDouble(5, Double.NaN),
                            eps = if (!result.eps.isNaN()) result.eps else d.optDouble(6, Double.NaN),
                            techRating = d.optDouble(7, result.techRating),
                            rsi14 = d.optDouble(8, result.rsi14),
                            macd = d.optDouble(9, result.macd),
                            sma20 = d.optDouble(10, result.sma20),
                            sma50 = d.optDouble(11, result.sma50),
                            sma200 = d.optDouble(12, result.sma200),
                            sector = result.sector.ifBlank { d.optString(13) },
                            week52High = if (!result.week52High.isNaN()) result.week52High else d.optDouble(14, Double.NaN),
                            week52Low = if (!result.week52Low.isNaN()) result.week52Low else d.optDouble(15, Double.NaN),
                            beta = if (!result.beta.isNaN()) result.beta else d.optDouble(16, Double.NaN),
                            open = if (!result.open.isNaN()) result.open else d.optDouble(17, Double.NaN),
                            high = if (!result.high.isNaN()) result.high else d.optDouble(18, Double.NaN),
                            low = if (!result.low.isNaN()) result.low else d.optDouble(19, Double.NaN),
                            sourceProvider = result.sourceProvider.ifBlank { "TRADINGVIEW LIVE" }
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 3. Yahoo Finance quote fallback if still missing live price
        if (!result.hasLivePrice && result.yahooSymbol.isNotBlank()) {
            try {
                val yUrl = "https://query1.finance.yahoo.com/v8/finance/chart/${URLEncoder.encode(result.yahooSymbol, "UTF-8")}?interval=1d&range=5d"
                val body = executeGet(yUrl)
                if (!body.isNullOrBlank()) {
                    val meta = JSONObject(body).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)?.optJSONObject("meta")
                    if (meta != null) {
                        val price = meta.optDouble("regularMarketPrice", Double.NaN)
                        val prev = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", Double.NaN))
                        val chg = if (!price.isNaN() && !prev.isNaN()) price - prev else Double.NaN
                        val chgPct = if (!chg.isNaN() && prev > 0) (chg / prev) * 100.0 else Double.NaN
                        if (!price.isNaN()) {
                            result = result.copy(
                                price = price,
                                prevClose = prev,
                                change = chg,
                                changePercent = chgPct,
                                high = meta.optDouble("regularMarketDayHigh", result.high),
                                low = meta.optDouble("regularMarketDayLow", result.low),
                                volume = meta.optLong("regularMarketVolume", result.volume),
                                week52High = meta.optDouble("fiftyTwoWeekHigh", result.week52High),
                                week52Low = meta.optDouble("fiftyTwoWeekLow", result.week52Low),
                                currency = meta.optString("currency").ifBlank { result.currency },
                                sourceProvider = "YAHOO LIVE"
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        result
    }

    /**
     * Fetches LIVE OHLCV candlestick bars for any timeframe (1D..5Y).
     * Tries CNBC Harmony Chart API first, then transparently falls back to Yahoo Finance v8 Chart API.
     */
    suspend fun fetchCandles(quote: MarketQuote, timeframe: ChartTimeframe): List<CandleBar> = withContext(Dispatchers.IO) {
        // 1. Primary: CNBC Live Chart API
        if (quote.cnbcSymbol.isNotBlank()) {
            val cnbcBars = fetchCnbcCandles(quote.cnbcSymbol, timeframe)
            if (cnbcBars.size >= 3) return@withContext cnbcBars
        }
        // 2. Fallback: Yahoo Finance v8 Chart API (works for international stocks like 005930.KS, 7203.T, 0700.HK, etc.)
        if (quote.yahooSymbol.isNotBlank()) {
            val yahooBars = fetchYahooCandles(quote.yahooSymbol, timeframe)
            if (yahooBars.size >= 3) return@withContext yahooBars
        }
        emptyList()
    }

    private fun fetchCnbcCandles(cnbcSymbol: String, timeframe: ChartTimeframe): List<CandleBar> {
        val out = ArrayList<CandleBar>()
        try {
            val url = "https://ts-api.cnbc.com/harmony/app/charts/${timeframe.cnbcKey}.json?symbol=${URLEncoder.encode(cnbcSymbol, "UTF-8")}"
            val body = executeGet(url) ?: return out
            val bars = JSONObject(body).optJSONObject("barData")?.optJSONArray("priceBars") ?: return out
            val timeFmt = if (timeframe == ChartTimeframe.D1 || timeframe == ChartTimeframe.D5) {
                SimpleDateFormat("MMM d HH:mm", Locale.US)
            } else {
                SimpleDateFormat("MMM d, yy", Locale.US)
            }
            for (i in 0 until bars.length()) {
                val b = bars.optJSONObject(i) ?: continue
                val close = parseFlexibleDouble(b.optString("close"))
                if (close.isNaN()) continue
                val open = parseFlexibleDouble(b.optString("open")).let { if (it.isNaN()) close else it }
                val high = parseFlexibleDouble(b.optString("high")).let { if (it.isNaN()) maxOf(open, close) else it }
                val low = parseFlexibleDouble(b.optString("low")).let { if (it.isNaN()) minOf(open, close) else it }
                val ts = b.optLong("tradeTimeinMills", 0L)
                val vol = b.optDouble("volume", 0.0).let { if (it.isNaN()) 0.0 else it }
                val label = if (ts > 0L) timeFmt.format(Date(ts)) else b.optString("tradeTime")
                out.add(CandleBar(ts, label, open, high, low, close, vol))
            }
        } catch (_: Exception) {
        }
        return downsampleBars(out, 180)
    }

    private fun fetchYahooCandles(yahooSymbol: String, timeframe: ChartTimeframe): List<CandleBar> {
        val out = ArrayList<CandleBar>()
        try {
            val url = "https://query1.finance.yahoo.com/v8/finance/chart/${URLEncoder.encode(yahooSymbol, "UTF-8")}" +
                "?range=${timeframe.yahooRange}&interval=${timeframe.yahooInterval}"
            val body = executeGet(url) ?: return out
            val res = JSONObject(body).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0) ?: return out
            val timestamps = res.optJSONArray("timestamp") ?: return out
            val quoteObj = res.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0) ?: return out
            val opens = quoteObj.optJSONArray("open")
            val highs = quoteObj.optJSONArray("high")
            val lows = quoteObj.optJSONArray("low")
            val closes = quoteObj.optJSONArray("close")
            val vols = quoteObj.optJSONArray("volume")
            val timeFmt = if (timeframe == ChartTimeframe.D1 || timeframe == ChartTimeframe.D5) {
                SimpleDateFormat("MMM d HH:mm", Locale.US)
            } else {
                SimpleDateFormat("MMM d, yy", Locale.US)
            }
            for (i in 0 until timestamps.length()) {
                val close = closes?.optDouble(i, Double.NaN) ?: Double.NaN
                if (close.isNaN()) continue
                val open = opens?.optDouble(i, close).let { if (it == null || it.isNaN()) close else it }
                val high = highs?.optDouble(i, maxOf(open, close)).let { if (it == null || it.isNaN()) maxOf(open, close) else it }
                val low = lows?.optDouble(i, minOf(open, close)).let { if (it == null || it.isNaN()) minOf(open, close) else it }
                val vol = vols?.optDouble(i, 0.0).let { if (it == null || it.isNaN()) 0.0 else it }
                val ts = timestamps.optLong(i, 0L) * 1000L
                val label = if (ts > 0L) timeFmt.format(Date(ts)) else ""
                out.add(CandleBar(ts, label, open, high, low, close, vol))
            }
        } catch (_: Exception) {
        }
        return downsampleBars(out, 180)
    }

    private fun downsampleBars(bars: List<CandleBar>, maxPoints: Int): List<CandleBar> {
        if (bars.size <= maxPoints) return bars
        val step = bars.size.toDouble() / maxPoints
        val sampled = ArrayList<CandleBar>(maxPoints)
        for (i in 0 until maxPoints) {
            val start = (i * step).toInt().coerceIn(0, bars.lastIndex)
            val end = (((i + 1) * step).toInt() - 1).coerceIn(start, bars.lastIndex)
            val slice = bars.subList(start, end + 1)
            sampled.add(
                CandleBar(
                    timestampMillis = slice.last().timestampMillis,
                    label = slice.last().label,
                    open = slice.first().open,
                    high = slice.maxOf { it.high },
                    low = slice.minOf { it.low },
                    close = slice.last().close,
                    volume = slice.sumOf { it.volume }
                )
            )
        }
        return sampled
    }

    /**
     * Global live symbol search across ALL world exchanges (Americas, Asia, Europe, ETFs, Indices, Crypto, FX)
     * powered by TradingView Symbol Search v3, enriched immediately with live TradingView quotes!
     */
    suspend fun searchGlobalSymbols(query: String): List<MarketQuote> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 1) return@withContext emptyList()
        val out = ArrayList<MarketQuote>()
        try {
            val url = "https://symbol-search.tradingview.com/symbol_search/v3/" +
                "?text=${URLEncoder.encode(clean, "UTF-8")}&hl=0&exchange=&lang=en&domain=production&sort_by_country=US"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_UA)
                .header("Origin", "https://www.tradingview.com")
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            } ?: return@withContext out

            val syms = JSONObject(body).optJSONArray("symbols") ?: return@withContext out
            val tvTickers = ArrayList<String>()
            val candidates = ArrayList<MarketQuote>()
            val seen = HashSet<String>()

            for (i in 0 until minOf(syms.length(), 25)) {
                val obj = syms.optJSONObject(i) ?: continue
                val sym = stripHtml(obj.optString("symbol")).trim()
                val desc = stripHtml(obj.optString("description")).trim()
                val exch = obj.optString("exchange").trim()
                val country = obj.optString("country").trim()
                val currency = obj.optString("currency_code").ifBlank { "USD" }
                if (sym.isBlank() || exch.isBlank()) continue
                val tvKey = "$exch:$sym"
                if (!seen.add(tvKey)) continue
                val (cnbcSym, yahooSym) = MarketCatalog.resolveCrossProviderSymbols(exch, sym)
                tvTickers.add(tvKey)
                candidates.add(
                    MarketQuote(
                        symbol = sym,
                        cnbcSymbol = cnbcSym,
                        yahooSymbol = yahooSym,
                        tvSymbol = tvKey,
                        name = desc.ifBlank { sym },
                        region = MarketCatalog.inferRegionFromExchange(exch),
                        country = country,
                        exchange = exch,
                        currency = currency,
                        sourceProvider = "TRADINGVIEW LIVE"
                    )
                )
            }

            // Enrich search results with live prices in one batch call!
            if (tvTickers.isNotEmpty()) {
                val payload = JSONObject().apply {
                    put("symbols", JSONObject().put("tickers", JSONArray(tvTickers)))
                    put("columns", JSONArray(listOf("close", "change", "change_abs", "volume", "market_cap_basic", "RSI", "Recommend.All")))
                }
                val scanResp = executePost("https://scanner.tradingview.com/global/scan", payload.toString())
                val priceMap = HashMap<String, JSONArray>()
                if (!scanResp.isNullOrBlank()) {
                    val data = JSONObject(scanResp).optJSONArray("data")
                    if (data != null) {
                        for (i in 0 until data.length()) {
                            val row = data.optJSONObject(i) ?: continue
                            val s = row.optString("s")
                            val d = row.optJSONArray("d")
                            if (s.isNotBlank() && d != null) priceMap[s] = d
                        }
                    }
                }
                for (c in candidates) {
                    val d = priceMap[c.tvSymbol]
                    if (d != null) {
                        val p = d.optDouble(0, Double.NaN)
                        val mcap = d.optDouble(4, Double.NaN)
                        out.add(
                            c.copy(
                                price = p,
                                changePercent = d.optDouble(1, Double.NaN),
                                change = d.optDouble(2, Double.NaN),
                                volume = d.optLong(3, 0L),
                                marketCap = mcap,
                                marketCapFormatted = formatCompactNumber(mcap),
                                rsi14 = d.optDouble(5, Double.NaN),
                                techRating = d.optDouble(6, Double.NaN)
                            )
                        )
                    } else {
                        out.add(c)
                    }
                }
            }
        } catch (_: Exception) {
        }
        out
    }

    /**
     * Fetches official live SEC EDGAR filings (10-K, 10-Q, 8-K, Form 4, DEF 14A) for any US-listed equity.
     */
    suspend fun fetchSecFilings(ticker: String): List<SecFiling> = withContext(Dispatchers.IO) {
        val clean = ticker.trim().uppercase().substringBefore(".")
        if (clean.isBlank() || clean.startsWith(".") || clean.startsWith("@")) return@withContext emptyList()
        val out = ArrayList<SecFiling>()
        try {
            val cikMap = getOrLoadSecCikMap()
            val cik = cikMap[clean] ?: return@withContext emptyList()
            val paddedCik = cik.padStart(10, '0')
            val url = "https://data.sec.gov/submissions/CIK$paddedCik.json"
            val req = Request.Builder().url(url).header("User-Agent", SEC_UA).build()
            val body = client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            } ?: return@withContext emptyList()

            val recent = JSONObject(body).optJSONObject("filings")?.optJSONObject("recent") ?: return@withContext emptyList()
            val forms = recent.optJSONArray("form") ?: return@withContext emptyList()
            val filingDates = recent.optJSONArray("filingDate")
            val reportDates = recent.optJSONArray("reportDate")
            val accNums = recent.optJSONArray("accessionNumber")
            val primaryDocs = recent.optJSONArray("primaryDocument")
            val descriptions = recent.optJSONArray("primaryDocDescription")

            val importantForms = setOf("10-K", "10-Q", "8-K", "DEF 14A", "4", "S-1", "20-F", "6-K")
            val cikNoZeros = cik.trimStart('0').ifBlank { cik }

            for (i in 0 until forms.length()) {
                val form = forms.optString(i)
                if (form !in importantForms) continue
                val acc = accNums?.optString(i).orEmpty()
                val accClean = acc.replace("-", "")
                val doc = primaryDocs?.optString(i).orEmpty()
                val docUrl = if (accClean.isNotBlank() && doc.isNotBlank()) {
                    "https://www.sec.gov/Archives/edgar/data/$cikNoZeros/$accClean/$doc"
                } else {
                    "https://www.sec.gov/edgar/browse/?CIK=$paddedCik"
                }
                out.add(
                    SecFiling(
                        accessionNumber = acc,
                        form = form,
                        filingDate = filingDates?.optString(i).orEmpty(),
                        reportDate = reportDates?.optString(i).orEmpty(),
                        description = descriptions?.optString(i).orEmpty().ifBlank { "SEC Form $form Filing" },
                        documentUrl = docUrl
                    )
                )
                if (out.size >= 18) break
            }
        } catch (_: Exception) {
        }
        out
    }

    private fun getOrLoadSecCikMap(): Map<String, String> {
        secTickerToCikCache?.let { return it }
        val map = HashMap<String, String>()
        try {
            val req = Request.Builder()
                .url("https://www.sec.gov/files/company_tickers.json")
                .header("User-Agent", SEC_UA)
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
            if (!body.isNullOrBlank()) {
                val root = JSONObject(body)
                val keys = root.keys()
                while (keys.hasNext()) {
                    val obj = root.optJSONObject(keys.next()) ?: continue
                    val t = obj.optString("ticker").uppercase()
                    val cik = obj.optLong("cik_str", -1L)
                    if (t.isNotBlank() && cik > 0) map[t] = cik.toString()
                }
            }
        } catch (_: Exception) {
        }
        if (map.isNotEmpty()) secTickerToCikCache = map
        return map
    }

    /**
     * Batch-refreshes an arbitrary user watchlist across Americas, Asia, Europe, Indices, FX, Crypto
     * in two fast batched calls (CNBC real-time + TradingView global scanner).
     */
    suspend fun refreshWatchlist(watchlist: List<MarketQuote>): List<MarketQuote> = withContext(Dispatchers.IO) {
        if (watchlist.isEmpty()) return@withContext emptyList()
        val cnbcMap = HashMap<String, JSONObject>()
        val tvMap = HashMap<String, JSONArray>()

        // 1. Batched CNBC live quote fetch
        val cnbcSyms = watchlist.mapNotNull { it.cnbcSymbol.takeIf(String::isNotBlank) }.distinct()
        if (cnbcSyms.isNotEmpty()) {
            try {
                val url = "https://quote.cnbc.com/quote-html-webservice/restQuote/symbolType/symbol" +
                    "?symbols=${URLEncoder.encode(cnbcSyms.joinToString("|"), "UTF-8")}" +
                    "&requestMethod=itv&noform=1&partnerId=2&fund=1&exthrs=1&output=json&events=1"
                val body = executeGet(url)
                if (!body.isNullOrBlank()) {
                    val arr = JSONObject(body).optJSONObject("FormattedQuoteResult")?.optJSONArray("FormattedQuote")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val s = o.optString("symbol")
                            if (s.isNotBlank()) cnbcMap[s] = o
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 2. Batched TradingView live quote & technicals fetch
        val tvSyms = watchlist.mapNotNull { it.tvSymbol.takeIf(String::isNotBlank) }.distinct()
        if (tvSyms.isNotEmpty()) {
            try {
                val payload = JSONObject().apply {
                    put("symbols", JSONObject().put("tickers", JSONArray(tvSyms)))
                    put("columns", JSONArray(listOf("close", "change", "change_abs", "volume", "market_cap_basic", "RSI", "Recommend.All", "price_earnings_ttm")))
                }
                val resp = executePost("https://scanner.tradingview.com/global/scan", payload.toString())
                if (!resp.isNullOrBlank()) {
                    val arr = JSONObject(resp).optJSONArray("data")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val row = arr.optJSONObject(i) ?: continue
                            val s = row.optString("s")
                            val d = row.optJSONArray("d")
                            if (s.isNotBlank() && d != null) tvMap[s] = d
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        watchlist.map { item ->
            var updated = item
            cnbcMap[item.cnbcSymbol]?.let { obj ->
                val p = parseCnbcQuote(obj, updated)
                if (p.hasLivePrice) updated = mergeQuotes(p, updated)
            }
            tvMap[item.tvSymbol]?.let { d ->
                val tvPrice = d.optDouble(0, Double.NaN)
                val tvMcap = d.optDouble(4, Double.NaN)
                updated = updated.copy(
                    price = if (updated.hasLivePrice) updated.price else tvPrice,
                    changePercent = if (!updated.changePercent.isNaN()) updated.changePercent else d.optDouble(1, Double.NaN),
                    change = if (!updated.change.isNaN()) updated.change else d.optDouble(2, Double.NaN),
                    volume = if (updated.volume > 0L) updated.volume else d.optLong(3, 0L),
                    marketCap = if (!updated.marketCap.isNaN()) updated.marketCap else tvMcap,
                    marketCapFormatted = updated.marketCapFormatted.ifBlank { formatCompactNumber(tvMcap) },
                    rsi14 = d.optDouble(5, updated.rsi14),
                    techRating = d.optDouble(6, updated.techRating),
                    peRatio = if (!updated.peRatio.isNaN()) updated.peRatio else d.optDouble(7, Double.NaN),
                    sourceProvider = updated.sourceProvider.ifBlank { "TRADINGVIEW LIVE" }
                )
            }
            updated
        }
    }

    private fun parseCnbcQuote(obj: JSONObject, base: MarketQuote): MarketQuote {
        val last = parseFlexibleDouble(obj.optString("last"))
        val change = parseFlexibleDouble(obj.optString("change"))
        val changePct = parseFlexibleDouble(obj.optString("change_pct"))
        val open = parseFlexibleDouble(obj.optString("open"))
        val high = parseFlexibleDouble(obj.optString("high"))
        val low = parseFlexibleDouble(obj.optString("low"))
        val prev = parseFlexibleDouble(obj.optString("previous_day_closing"))
        val vol = parseFlexibleDouble(obj.optString("volume")).let { if (it.isNaN()) base.volume else it.toLong() }
        val pe = parseFlexibleDouble(obj.optString("pe"))
        val eps = parseFlexibleDouble(obj.optString("eps"))
        val beta = parseFlexibleDouble(obj.optString("beta"))
        val hi52 = parseFlexibleDouble(obj.optString("yrhiprice"))
        val lo52 = parseFlexibleDouble(obj.optString("yrloprice"))
        val mcapView = obj.optString("mktcapView").takeUnless { it == "null" }.orEmpty()
        val divYield = obj.optString("dividendyield").takeUnless { it == "null" }.orEmpty()
        val debtEq = obj.optString("DEBTEQTYQ").takeUnless { it == "null" }.orEmpty()
        val mktStatus = obj.optString("curmktstatus").takeUnless { it == "null" }.orEmpty()
        val lastTime = obj.optString("last_time").takeUnless { it == "null" }.orEmpty()
        val ext = obj.optJSONObject("ExtendedMktQuote")
        val extPrice = ext?.optString("last").orEmpty()
        val extPct = ext?.optString("change_pct").orEmpty()
        val extType = when (ext?.optString("type")) {
            "PRE_MKT" -> "PRE-MKT"
            "POST_MKT" -> "AFTER-HRS"
            else -> ext?.optString("type").orEmpty()
        }

        return base.copy(
            name = base.name.ifBlank { obj.optString("name") },
            exchange = base.exchange.ifBlank { obj.optString("exchange") },
            currency = base.currency.ifBlank { obj.optString("currencyCode").ifBlank { "USD" } },
            price = if (!last.isNaN()) last else base.price,
            change = if (!change.isNaN()) change else base.change,
            changePercent = if (!changePct.isNaN()) changePct else base.changePercent,
            open = if (!open.isNaN()) open else base.open,
            high = if (!high.isNaN()) high else base.high,
            low = if (!low.isNaN()) low else base.low,
            prevClose = if (!prev.isNaN()) prev else base.prevClose,
            volume = vol,
            marketCapFormatted = mcapView.ifBlank { base.marketCapFormatted },
            peRatio = if (!pe.isNaN()) pe else base.peRatio,
            eps = if (!eps.isNaN()) eps else base.eps,
            beta = if (!beta.isNaN()) beta else base.beta,
            dividendYield = divYield.ifBlank { base.dividendYield },
            week52High = if (!hi52.isNaN()) hi52 else base.week52High,
            week52Low = if (!lo52.isNaN()) lo52 else base.week52Low,
            debtToEquity = debtEq.ifBlank { base.debtToEquity },
            marketStatus = mktStatus.ifBlank { base.marketStatus },
            extendedPrice = extPrice,
            extendedChangePct = extPct,
            extendedLabel = extType,
            lastUpdated = lastTime.ifBlank { base.lastUpdated },
            sourceProvider = "CNBC LIVE"
        )
    }

    private fun mergeQuotes(primary: MarketQuote, secondary: MarketQuote): MarketQuote = primary.copy(
        marketCap = if (!primary.marketCap.isNaN()) primary.marketCap else secondary.marketCap,
        marketCapFormatted = primary.marketCapFormatted.ifBlank { secondary.marketCapFormatted },
        sector = primary.sector.ifBlank { secondary.sector },
        rsi14 = if (!primary.rsi14.isNaN()) primary.rsi14 else secondary.rsi14,
        macd = if (!primary.macd.isNaN()) primary.macd else secondary.macd,
        sma20 = if (!primary.sma20.isNaN()) primary.sma20 else secondary.sma20,
        sma50 = if (!primary.sma50.isNaN()) primary.sma50 else secondary.sma50,
        sma200 = if (!primary.sma200.isNaN()) primary.sma200 else secondary.sma200,
        techRating = if (!primary.techRating.isNaN()) primary.techRating else secondary.techRating
    )

    private fun executeGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .build()
        return client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }

    private fun executePost(url: String, jsonBody: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .post(jsonBody.toRequestBody(JSON_MEDIA))
            .build()
        return client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }

    private fun parseFlexibleDouble(raw: String?): Double {
        if (raw.isNullOrBlank() || raw == "null" || raw == "UNCH" || raw == "--") return Double.NaN
        val cleaned = raw.replace(",", "")
            .replace("%", "")
            .replace("+", "")
            .replace("$", "")
            .trim()
        return cleaned.toDoubleOrNull() ?: Double.NaN
    }

    private fun stripHtml(s: String): String =
        s.replace(Regex("<[^>]*>"), "")

    fun formatCompactNumber(v: Double): String {
        if (v.isNaN() || !v.isFinite() || v == 0.0) return ""
        val a = abs(v)
        return when {
            a >= 1e12 -> String.format(Locale.US, "%.2fT", v / 1e12)
            a >= 1e9 -> String.format(Locale.US, "%.2fB", v / 1e9)
            a >= 1e6 -> String.format(Locale.US, "%.2fM", v / 1e6)
            a >= 1e3 -> String.format(Locale.US, "%.1fK", v / 1e3)
            else -> String.format(Locale.US, "%.0f", v)
        }
    }
}
