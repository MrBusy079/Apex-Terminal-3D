package com.apexterminal.markets3d.data

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class RegionalMarketSpec(
    val id: String,
    val label: String,
    val tvEndpoint: String,
    val region: MarketRegion,
    val country: String
)

data class RssWireSpec(
    val id: String,
    val name: String,
    val category: String,
    val url: String
)

/**
 * Verified catalog of live global market symbols (Americas, Asia-Pacific, Europe,
 * US Treasury Yield Curve, Commodities, FX, Crypto), live 1080p HLS TV channels,
 * financial news RSS wires, and global exchange session clocks.
 */
object MarketCatalog {

    val globalBenchmarkTemplates: List<MarketQuote> = listOf(
        // AMERICAS INDICES (with exact exchange geo-coordinates for the 3D Globe)
        MarketQuote("SPX", ".SPX", "^GSPC", "SP:SPX", "S&P 500", MarketRegion.AMERICAS, "US", "NYSE/NASDAQ", "USD", lat = 40.7128, lon = -74.0060),
        MarketQuote("IXIC", ".IXIC", "^IXIC", "NASDAQ:IXIC", "NASDAQ Composite", MarketRegion.AMERICAS, "US", "NASDAQ", "USD", lat = 40.7569, lon = -73.9865),
        MarketQuote("DJI", ".DJI", "^DJI", "DJ:DJI", "Dow Jones 30", MarketRegion.AMERICAS, "US", "NYSE", "USD", lat = 40.7069, lon = -74.0113),
        MarketQuote("RUT", ".RUT", "^RUT", "TVC:RUT", "Russell 2000", MarketRegion.AMERICAS, "US", "RUSSELL", "USD", lat = 41.8781, lon = -87.6298),
        MarketQuote("VIX", ".VIX", "^VIX", "TVC:VIX", "CBOE Volatility (VIX)", MarketRegion.AMERICAS, "US", "CBOE", "USD", lat = 41.8789, lon = -87.6359),
        MarketQuote("TSX", ".GSPTSE", "^GSPTSE", "TSX:TSX", "S&P/TSX Composite", MarketRegion.AMERICAS, "Canada", "TSX", "CAD", lat = 43.6532, lon = -79.3832),
        MarketQuote("BVSP", ".BVSP", "^BVSP", "BMFBOVESPA:IBOV", "Brazil Bovespa", MarketRegion.AMERICAS, "Brazil", "B3", "BRL", lat = -23.5505, lon = -46.6333),
        MarketQuote("MXX", ".MXX", "^MXX", "BMV:ME", "Mexico IPC", MarketRegion.AMERICAS, "Mexico", "BMV", "MXN", lat = 19.4326, lon = -99.1332),

        // ASIA-PACIFIC INDICES
        MarketQuote("N225", ".N225", "^N225", "TVC:NI225", "Nikkei 225", MarketRegion.ASIA_PACIFIC, "Japan", "TSE", "JPY", lat = 35.6762, lon = 139.6503),
        MarketQuote("HSI", ".HSI", "^HSI", "HSI:HSI", "Hang Seng Index", MarketRegion.ASIA_PACIFIC, "Hong Kong", "HKEX", "HKD", lat = 22.3193, lon = 114.1694),
        MarketQuote("SSEC", ".SSEC", "000001.SS", "SSE:000001", "Shanghai Composite", MarketRegion.ASIA_PACIFIC, "China", "SSE", "CNY", lat = 31.2304, lon = 121.4737),
        MarketQuote("SZI", ".SZI", "399001.SZ", "SZSE:399001", "Shenzhen Component", MarketRegion.ASIA_PACIFIC, "China", "SZSE", "CNY", lat = 22.5431, lon = 114.0579),
        MarketQuote("KS11", ".KS11", "^KS11", "KRX:KOSPI", "KOSPI Composite", MarketRegion.ASIA_PACIFIC, "South Korea", "KRX", "KRW", lat = 37.5665, lon = 126.9780),
        MarketQuote("TWII", ".TWII", "^TWII", "TWSE:TAIEX", "Taiwan Weighted", MarketRegion.ASIA_PACIFIC, "Taiwan", "TWSE", "TWD", lat = 25.0330, lon = 121.5654),
        MarketQuote("NSEI", ".NSEI", "^NSEI", "NSE:NIFTY", "NIFTY 50 India", MarketRegion.ASIA_PACIFIC, "India", "NSE", "INR", lat = 19.0760, lon = 72.8777),
        MarketQuote("AXJO", ".AXJO", "^AXJO", "ASX:XJO", "S&P/ASX 200", MarketRegion.ASIA_PACIFIC, "Australia", "ASX", "AUD", lat = -33.8688, lon = 151.2093),
        MarketQuote("STI", ".STI", "^STI", "SGX:STI", "Straits Times Index", MarketRegion.ASIA_PACIFIC, "Singapore", "SGX", "SGD", lat = 1.3521, lon = 103.8198),

        // EUROPEAN INDICES
        MarketQuote("FTSE", ".FTSE", "^FTSE", "TVC:UKX", "FTSE 100 UK", MarketRegion.EUROPE, "UK", "LSE", "GBP", lat = 51.5074, lon = -0.1278),
        MarketQuote("DAX", ".GDAXI", "^GDAXI", "XETR:DAX", "Germany DAX 40", MarketRegion.EUROPE, "Germany", "XETRA", "EUR", lat = 50.1109, lon = 8.6821),
        MarketQuote("CAC40", ".FCHI", "^FCHI", "EURONEXT:PX1", "France CAC 40", MarketRegion.EUROPE, "France", "EURONEXT", "EUR", lat = 48.8566, lon = 2.3522),
        MarketQuote("STOXX50", ".STOXX50E", "^STOXX50E", "TVC:SX5E", "Euro STOXX 50", MarketRegion.EUROPE, "Eurozone", "STOXX", "EUR", lat = 50.8503, lon = 4.3517),
        MarketQuote("SMI", ".SSMI", "^SSMI", "SIX:SMI", "Swiss Market Index", MarketRegion.EUROPE, "Switzerland", "SIX", "CHF", lat = 47.3769, lon = 8.5417),
        MarketQuote("AEX", ".AEX", "^AEX", "EURONEXT:AEX", "Amsterdam AEX", MarketRegion.EUROPE, "Netherlands", "EURONEXT", "EUR", lat = 52.3676, lon = 4.9041),
        MarketQuote("IBEX", ".IBEX", "^IBEX", "BME:IBC", "Spain IBEX 35", MarketRegion.EUROPE, "Spain", "BME", "EUR", lat = 40.4168, lon = -3.7038),
        MarketQuote("FTMIB", ".FTMIB", "FTSEMIB.MI", "MIL:FTSEMIB", "Italy FTSE MIB", MarketRegion.EUROPE, "Italy", "MIL", "EUR", lat = 45.4642, lon = 9.1900),

        // US TREASURY YIELD CURVE (8 TENORS FOR 3D YIELD CURVE SURFACE)
        MarketQuote("US1M", "US1M", "^IRX", "TVC:US01MY", "US 1-Month Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),
        MarketQuote("US3M", "US3M", "^IRX", "TVC:US03MY", "US 3-Month Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),
        MarketQuote("US6M", "US6M", "^IRX", "TVC:US06MY", "US 6-Month Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),
        MarketQuote("US1Y", "US1Y", "^IRX", "TVC:US01Y", "US 1-Year Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),
        MarketQuote("US2Y", "US2Y", "^FVX", "TVC:US02Y", "US 2-Year Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),
        MarketQuote("US5Y", "US5Y", "^FVX", "TVC:US05Y", "US 5-Year Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),
        MarketQuote("US10Y", "US10Y", "^TNX", "TVC:US10Y", "US 10-Year Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),
        MarketQuote("US30Y", "US30Y", "^TYX", "TVC:US30Y", "US 30-Year Yield", MarketRegion.MACRO_BONDS, "US", "TREASURY", "%", isYield = true),

        // COMMODITIES FUTURES
        MarketQuote("GOLD", "@GC.1", "GC=F", "COMEX:GC1!", "Gold Futures (COMEX)", MarketRegion.COMMODITIES, "Global", "COMEX", "USD"),
        MarketQuote("SILVER", "@SI.1", "SI=F", "COMEX:SI1!", "Silver Futures", MarketRegion.COMMODITIES, "Global", "COMEX", "USD"),
        MarketQuote("WTI", "@CL.1", "CL=F", "NYMEX:CL1!", "WTI Crude Oil", MarketRegion.COMMODITIES, "Global", "NYMEX", "USD"),
        MarketQuote("BRENT", "@LCO.1", "BZ=F", "ICE:BRN1!", "Brent Crude Oil", MarketRegion.COMMODITIES, "Global", "ICE", "USD"),
        MarketQuote("NATGAS", "@NG.1", "NG=F", "NYMEX:NG1!", "Natural Gas", MarketRegion.COMMODITIES, "Global", "NYMEX", "USD"),
        MarketQuote("COPPER", "@HG.1", "HG=F", "COMEX:HG1!", "Copper Futures", MarketRegion.COMMODITIES, "Global", "COMEX", "USD"),
        MarketQuote("WHEAT", "@W.1", "ZW=F", "CBOT:ZW1!", "Wheat Futures", MarketRegion.COMMODITIES, "Global", "CBOT", "USD"),
        MarketQuote("CORN", "@C.1", "ZC=F", "CBOT:ZC1!", "Corn Futures", MarketRegion.COMMODITIES, "Global", "CBOT", "USD"),

        // GLOBAL FOREX & DOLLAR INDEX
        MarketQuote("DXY", ".DXY", "DX-Y.NYB", "TVC:DXY", "US Dollar Index (DXY)", MarketRegion.FOREX, "US", "ICE", "USD"),
        MarketQuote("EUR/USD", "EUR=", "EURUSD=X", "FX:EURUSD", "Euro / US Dollar", MarketRegion.FOREX, "FX", "FOREX", "USD"),
        MarketQuote("GBP/USD", "GBP=", "GBPUSD=X", "FX:GBPUSD", "British Pound / USD", MarketRegion.FOREX, "FX", "FOREX", "USD"),
        MarketQuote("USD/JPY", "JPY=", "JPY=X", "FX:USDJPY", "US Dollar / Japanese Yen", MarketRegion.FOREX, "FX", "FOREX", "JPY"),
        MarketQuote("USD/CHF", "CHF=", "CHF=X", "FX:USDCHF", "US Dollar / Swiss Franc", MarketRegion.FOREX, "FX", "FOREX", "CHF"),
        MarketQuote("AUD/USD", "AUD=", "AUDUSD=X", "FX:AUDUSD", "Australian Dollar / USD", MarketRegion.FOREX, "FX", "FOREX", "USD"),
        MarketQuote("USD/CAD", "CAD=", "CAD=X", "FX:USDCAD", "US Dollar / Canadian Dollar", MarketRegion.FOREX, "FX", "FOREX", "CAD"),
        MarketQuote("USD/CNY", "CNY=", "CNY=X", "FX:USDCNY", "US Dollar / Chinese Yuan", MarketRegion.FOREX, "FX", "FOREX", "CNY"),
        MarketQuote("USD/HKD", "HKD=", "HKD=X", "FX:USDHKD", "US Dollar / Hong Kong Dollar", MarketRegion.FOREX, "FX", "FOREX", "HKD"),

        // 24/7 DIGITAL ASSETS
        MarketQuote("BTC", "BTC.CM=", "BTC-USD", "BITSTAMP:BTCUSD", "Bitcoin (BTC/USD)", MarketRegion.CRYPTO, "Global", "24/7", "USD"),
        MarketQuote("ETH", "ETH.CM=", "ETH-USD", "BITSTAMP:ETHUSD", "Ethereum (ETH/USD)", MarketRegion.CRYPTO, "Global", "24/7", "USD"),
        MarketQuote("SOL", "SOL.CM=", "SOL-USD", "KRAKEN:SOLUSD", "Solana (SOL/USD)", MarketRegion.CRYPTO, "Global", "24/7", "USD")
    )

    val regionalScanners: List<RegionalMarketSpec> = listOf(
        RegionalMarketSpec("america", "US Equities", "america", MarketRegion.AMERICAS, "US"),
        RegionalMarketSpec("japan", "Japan (TSE)", "japan", MarketRegion.ASIA_PACIFIC, "Japan"),
        RegionalMarketSpec("hongkong", "Hong Kong (HKEX)", "hongkong", MarketRegion.ASIA_PACIFIC, "Hong Kong"),
        RegionalMarketSpec("china", "China (SSE/SZSE)", "china", MarketRegion.ASIA_PACIFIC, "China"),
        RegionalMarketSpec("korea", "South Korea (KRX)", "korea", MarketRegion.ASIA_PACIFIC, "South Korea"),
        RegionalMarketSpec("taiwan", "Taiwan (TWSE)", "taiwan", MarketRegion.ASIA_PACIFIC, "Taiwan"),
        RegionalMarketSpec("india", "India (NSE/BSE)", "india", MarketRegion.ASIA_PACIFIC, "India"),
        RegionalMarketSpec("australia", "Australia (ASX)", "australia", MarketRegion.ASIA_PACIFIC, "Australia"),
        RegionalMarketSpec("uk", "UK (LSE)", "uk", MarketRegion.EUROPE, "UK"),
        RegionalMarketSpec("germany", "Germany (XETRA)", "germany", MarketRegion.EUROPE, "Germany"),
        RegionalMarketSpec("france", "France (Euronext)", "france", MarketRegion.EUROPE, "France"),
        RegionalMarketSpec("switzerland", "Switzerland (SIX)", "switzerland", MarketRegion.EUROPE, "Switzerland")
    )

    /**
     * Verified live 1080p/720p HLS streams for Bloomberg TV, Yahoo Finance Live, and CNA Asia.
     */
    val liveTvChannels: List<LiveTvChannel> = listOf(
        LiveTvChannel(
            id = "bloomberg_us",
            name = "Bloomberg TV US",
            shortName = "BBG US",
            region = "Americas",
            tagline = "Live Wall Street Surveillance, Fed & Global Markets (1080p HLS)",
            hlsUrl = "https://www.bloomberg.com/media-manifest/streams/phoenix-us.m3u8",
            accentColorHex = 0xFFFF9F0A
        ),
        LiveTvChannel(
            id = "bloomberg_eu",
            name = "Bloomberg TV Europe",
            shortName = "BBG EU",
            region = "Europe",
            tagline = "Live London, Frankfurt & ECB Market Coverage (720p HLS)",
            hlsUrl = "https://www.bloomberg.com/media-manifest/streams/eu-event.m3u8",
            accentColorHex = 0xFF38BDF8
        ),
        LiveTvChannel(
            id = "bloomberg_asia",
            name = "Bloomberg TV Asia",
            shortName = "BBG ASIA",
            region = "Asia-Pacific",
            tagline = "Live Tokyo, Hong Kong, Singapore & APAC Trading Desk (720p HLS)",
            hlsUrl = "https://www.bloomberg.com/media-manifest/streams/asia-event.m3u8",
            accentColorHex = 0xFF00E676
        ),
        LiveTvChannel(
            id = "bloomberg_orig",
            name = "Bloomberg Originals",
            shortName = "BBG ORIG",
            region = "Global",
            tagline = "Deep-Dive Financial Investigations & Market Documentaries",
            hlsUrl = "https://www.bloomberg.com/media-manifest/streams/us.m3u8",
            accentColorHex = 0xFFA855F7
        ),
        LiveTvChannel(
            id = "bloomberg_qt",
            name = "Bloomberg Quicktake",
            shortName = "QUICKTAKE",
            region = "Global",
            tagline = "24/7 Breaking Global Business & Geopolitics Stream",
            hlsUrl = "https://www.bloomberg.com/media-manifest/streams/qt.m3u8",
            accentColorHex = 0xFFF59E0B
        ),
        LiveTvChannel(
            id = "yahoo_finance",
            name = "Yahoo Finance Live",
            shortName = "YAHOO FIN",
            region = "Americas",
            tagline = "Live Market Open, Earnings Reactions & Analyst Desk",
            hlsUrl = "https://d1ewctnvcwvvvu.cloudfront.net/playlist.m3u8",
            accentColorHex = 0xFF8B5CF6
        ),
        LiveTvChannel(
            id = "cna_asia",
            name = "CNA Asia Business",
            shortName = "CNA ASIA",
            region = "Asia-Pacific",
            tagline = "24/7 Live Asian Economic & Market Broadcast from Singapore",
            hlsUrl = "https://d2e1asnsl7br7b.cloudfront.net/7782e205e72f43aeb4a48ec97f66ebbe/index.m3u8",
            accentColorHex = 0xFFEF4444
        )
    )

    /**
     * Verified live financial news RSS wires (all tested HTTP 200 OK).
     */
    val rssWires: List<RssWireSpec> = listOf(
        RssWireSpec("bbg_markets", "Bloomberg Markets", "Bloomberg", "https://feeds.bloomberg.com/markets/news.rss"),
        RssWireSpec("bbg_tech", "Bloomberg Tech", "Bloomberg", "https://feeds.bloomberg.com/technology/news.rss"),
        RssWireSpec("bbg_econ", "Bloomberg Economics", "Bloomberg", "https://feeds.bloomberg.com/economics/news.rss"),
        RssWireSpec("bbg_wealth", "Bloomberg Wealth", "Bloomberg", "https://feeds.bloomberg.com/wealth/news.rss"),
        RssWireSpec("bbg_politics", "Bloomberg Politics", "Bloomberg", "https://feeds.bloomberg.com/politics/news.rss"),
        RssWireSpec("cnbc_top", "CNBC Top News", "Americas", "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114"),
        RssWireSpec("cnbc_markets", "CNBC Markets", "Americas", "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=20910258"),
        RssWireSpec("cnbc_earnings", "CNBC Earnings", "Earnings", "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=15839135"),
        RssWireSpec("cnbc_world", "CNBC World", "Global", "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100727362"),
        RssWireSpec("cnbc_asia", "CNBC Asia", "Asia", "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=19832390"),
        RssWireSpec("nikkei_asia", "Nikkei Asia", "Asia", "https://asia.nikkei.com/rss/feed/nar"),
        RssWireSpec("cnbc_europe", "CNBC Europe", "Europe", "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=19794221"),
        RssWireSpec("ft_markets", "Financial Times", "Europe", "https://www.ft.com/markets?format=rss"),
        RssWireSpec("wsj_markets", "WSJ Markets", "Americas", "https://feeds.content.dowjones.io/public/rss/RSSMarketsMain"),
        RssWireSpec("wsj_world", "WSJ World", "Global", "https://feeds.content.dowjones.io/public/rss/RSSWorldNews"),
        RssWireSpec("mw_top", "MarketWatch", "Americas", "https://feeds.content.dowjones.io/public/rss/mw_topstories"),
        RssWireSpec("sa_breaking", "Seeking Alpha", "Earnings", "https://seekingalpha.com/market_currents.xml")
    )

    val youtubeVideoFeeds: List<Pair<String, String>> = listOf(
        "Bloomberg TV" to "https://www.youtube.com/feeds/videos.xml?channel_id=UCIALMKvObZNtJ6AmdCLP7Lg",
        "CNBC TV" to "https://www.youtube.com/feeds/videos.xml?channel_id=UCvJJ_dzjViJCoLf5uKUTwoA",
        "Yahoo Finance" to "https://www.youtube.com/feeds/videos.xml?channel_id=UCEAZeUIeJs0IjQiqTCdVSIg"
    )

    /**
     * Maps any TradingView exchange:symbol pair cleanly into exact CNBC & Yahoo Finance symbols
     * so live quotes and charts work seamlessly across Americas, Asia-Pacific, and Europe.
     */
    fun resolveCrossProviderSymbols(exchange: String, rawSymbol: String): Pair<String, String> {
        val sym = rawSymbol.trim().uppercase()
        val ex = exchange.trim().uppercase()
        return when (ex) {
            "NASDAQ", "NYSE", "AMEX", "ARCA", "BATS", "OTC" -> sym to sym.replace(".", "-")
            "TSE", "JPX", "NAG", "FSE" -> "${sym}.T-JP" to "${sym}.T"
            "HKEX" -> {
                val stripped = sym.trimStart('0').ifEmpty { sym }
                val padded4 = stripped.padStart(4, '0')
                "${stripped}-HK" to "${padded4}.HK"
            }
            "SSE" -> "${sym}-CN" to "${sym}.SS"
            "SZSE" -> "${sym}-CN" to "${sym}.SZ"
            "KRX" -> "${sym}-KR" to "${sym}.KS"
            "TWSE", "TPEX" -> "${sym}-TW" to "${sym}.TW"
            "NSE", "BSE" -> "${sym}-IN" to "${sym}.NS"
            "ASX" -> "${sym}-AU" to "${sym}.AX"
            "LSE" -> "${sym}-GB" to "${sym}.L"
            "XETR", "FWB", "GETTEX", "DUS" -> "${sym}-DE" to "${sym}.DE"
            "EURONEXT" -> "${sym}-FR" to "${sym}.PA"
            "SIX", "BX" -> "${sym}-CH" to "${sym}.SW"
            "TSX" -> "${sym}-CA" to "${sym}.TO"
            "MIL" -> "${sym}-IT" to "${sym}.MI"
            "BME" -> "${sym}-ES" to "${sym}.MC"
            else -> sym to sym
        }
    }

    fun inferRegionFromExchange(exchange: String): MarketRegion {
        return when (exchange.trim().uppercase()) {
            "TSE", "JPX", "NAG", "HKEX", "SSE", "SZSE", "KRX", "TWSE", "TPEX", "NSE", "BSE", "ASX", "SGX", "SET" -> MarketRegion.ASIA_PACIFIC
            "LSE", "XETR", "FWB", "GETTEX", "DUS", "EURONEXT", "SIX", "BX", "MIL", "BME", "OMX", "STOXX" -> MarketRegion.EUROPE
            "BINANCE", "COINBASE", "KRAKEN", "BITSTAMP", "CRYPTO" -> MarketRegion.CRYPTO
            "FX", "FX_IDC", "OANDA", "FOREX" -> MarketRegion.FOREX
            "COMEX", "NYMEX", "CBOT", "ICE" -> MarketRegion.COMMODITIES
            else -> MarketRegion.AMERICAS
        }
    }

    /**
     * Computes live real-time market session status for the world's major financial centers.
     */
    fun getGlobalExchangeClocks(): List<ExchangeClockStatus> {
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        data class Hub(
            val city: String,
            val code: String,
            val region: MarketRegion,
            val zone: String,
            val openH: Int, val openM: Int,
            val closeH: Int, val closeM: Int,
            val preH: Int? = null, val postH: Int? = null
        )
        val hubs = listOf(
            Hub("New York", "NYSE", MarketRegion.AMERICAS, "America/New_York", 9, 30, 16, 0, preH = 4, postH = 20),
            Hub("London", "LSE", MarketRegion.EUROPE, "Europe/London", 8, 0, 16, 30),
            Hub("Frankfurt", "XETRA", MarketRegion.EUROPE, "Europe/Berlin", 9, 0, 17, 30),
            Hub("Tokyo", "TSE", MarketRegion.ASIA_PACIFIC, "Asia/Tokyo", 9, 0, 15, 30),
            Hub("Hong Kong", "HKEX", MarketRegion.ASIA_PACIFIC, "Asia/Hong_Kong", 9, 30, 16, 0),
            Hub("Shanghai", "SSE", MarketRegion.ASIA_PACIFIC, "Asia/Shanghai", 9, 30, 15, 0),
            Hub("Sydney", "ASX", MarketRegion.ASIA_PACIFIC, "Australia/Sydney", 10, 0, 16, 0)
        )
        return hubs.map { h ->
            val now = ZonedDateTime.now(ZoneId.of(h.zone))
            val isWeekend = now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY
            val t = now.toLocalTime()
            val openT = LocalTime.of(h.openH, h.openM)
            val closeT = LocalTime.of(h.closeH, h.closeM)
            val (status, open) = when {
                isWeekend -> "CLOSED" to false
                !t.isBefore(openT) && t.isBefore(closeT) -> "OPEN" to true
                h.preH != null && !t.isBefore(LocalTime.of(h.preH, 0)) && t.isBefore(openT) -> "PRE-MKT" to false
                h.postH != null && !t.isBefore(closeT) && t.isBefore(LocalTime.of(h.postH, 0)) -> "AFTER-HRS" to false
                else -> "CLOSED" to false
            }
            ExchangeClockStatus(
                city = h.city,
                exchangeCode = h.code,
                region = h.region,
                localTime = now.format(fmt),
                status = status,
                isOpen = open
            )
        }
    }
}
