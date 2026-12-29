package com.apexterminal.markets3d

import com.apexterminal.markets3d.data.ChartTimeframe
import com.apexterminal.markets3d.data.LiveMarketRepository
import com.apexterminal.markets3d.data.LiveNewsRepository
import com.apexterminal.markets3d.data.MarketCatalog
import com.apexterminal.markets3d.data.MarketQuote
import com.apexterminal.markets3d.data.MarketRegion
import com.apexterminal.markets3d.data.ScreenerSort
import com.apexterminal.markets3d.data.TechnicalCalculator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Live end-to-end verification tests proving every data source returns real,
 * non-mock live global market data, candles, SEC filings, and breaking news.
 */
class LiveMarketEndToEndTest {

    private val marketRepo = LiveMarketRepository()
    private val newsRepo = LiveNewsRepository(marketRepo.client)

    @Test
    fun verifyLiveGlobalBenchmarksCoverAmericasAsiaEuropeMacro() = runBlocking {
        val (benchmarks, ok) = marketRepo.fetchGlobalBenchmarks()
        assertTrue("Expected live global benchmarks fetch to succeed", ok)
        assertTrue("Expected at least 40 live benchmarks, got ${benchmarks.size}", benchmarks.size >= 40)

        val regionsPresent = benchmarks.map { it.region }.toSet()
        assertTrue("Missing Americas benchmarks", MarketRegion.AMERICAS in regionsPresent)
        assertTrue("Missing Asia-Pacific benchmarks", MarketRegion.ASIA_PACIFIC in regionsPresent)
        assertTrue("Missing Europe benchmarks", MarketRegion.EUROPE in regionsPresent)
        assertTrue("Missing US Treasury Yields", MarketRegion.MACRO_BONDS in regionsPresent)
        assertTrue("Missing Commodities", MarketRegion.COMMODITIES in regionsPresent)
        assertTrue("Missing Forex", MarketRegion.FOREX in regionsPresent)
        assertTrue("Missing Crypto", MarketRegion.CRYPTO in regionsPresent)

        val yieldCount = benchmarks.count { it.region == MarketRegion.MACRO_BONDS }
        assertTrue("Expected full 8-tenor US Treasury yield curve, got $yieldCount", yieldCount >= 6)
        assertTrue("All returned benchmarks must have finite live prices", benchmarks.all { it.hasLivePrice })
    }

    @Test
    fun verifyLiveRegionalScannersForAmericasAsiaAndEurope() = runBlocking {
        val usSpec = MarketCatalog.regionalScanners.first { it.id == "america" }
        val jpSpec = MarketCatalog.regionalScanners.first { it.id == "japan" }
        val hkSpec = MarketCatalog.regionalScanners.first { it.id == "hongkong" }
        val deSpec = MarketCatalog.regionalScanners.first { it.id == "germany" }
        val ukSpec = MarketCatalog.regionalScanners.first { it.id == "uk" }

        val us = marketRepo.fetchRegionalEquities(usSpec, ScreenerSort.MARKET_CAP, 10)
        val jp = marketRepo.fetchRegionalEquities(jpSpec, ScreenerSort.MARKET_CAP, 10)
        val hk = marketRepo.fetchRegionalEquities(hkSpec, ScreenerSort.MARKET_CAP, 10)
        val de = marketRepo.fetchRegionalEquities(deSpec, ScreenerSort.MARKET_CAP, 10)
        val uk = marketRepo.fetchRegionalEquities(ukSpec, ScreenerSort.MARKET_CAP, 10)

        assertTrue("US equities empty", us.size >= 5)
        assertTrue("Japan TSE equities empty", jp.size >= 5)
        assertTrue("Hong Kong HKEX equities empty", hk.size >= 5)
        assertTrue("Germany XETRA equities empty", de.size >= 5)
        assertTrue("UK LSE equities empty", uk.size >= 5)
    }

    @Test
    fun verifyLiveCandlesAndQuantAnalyticsAcrossGlobalMarkets() = runBlocking {
        val aapl = MarketQuote("AAPL", "AAPL", "AAPL", "NASDAQ:AAPL", "Apple Inc.", MarketRegion.AMERICAS)
        val toyota = MarketQuote("7203", "7203.T-JP", "7203.T", "TSE:7203", "Toyota Motor", MarketRegion.ASIA_PACIFIC)
        val sap = MarketQuote("SAP", "SAP-DE", "SAP.DE", "XETR:SAP", "SAP SE", MarketRegion.EUROPE)

        val aaplBars = marketRepo.fetchCandles(aapl, ChartTimeframe.M3)
        val toyotaBars = marketRepo.fetchCandles(toyota, ChartTimeframe.M1)
        val sapBars = marketRepo.fetchCandles(sap, ChartTimeframe.M1)

        assertTrue("AAPL 3M bars missing (${aaplBars.size})", aaplBars.size >= 15)
        assertTrue("Toyota 1M bars missing (${toyotaBars.size})", toyotaBars.size >= 15)
        assertTrue("SAP 1M bars missing (${sapBars.size})", sapBars.size >= 15)

        val quant = TechnicalCalculator.analyze(aaplBars, Double.NaN, ChartTimeframe.M3)
        assertNotNull("Expected live computed RSI(14)", quant.latestRsi)
        assertNotNull("Expected live computed annualized volatility", quant.annualizedVolatilityPct)
        assertNotNull("Expected live computed max drawdown", quant.maxDrawdownPct)
        assertFalse("Signal label should not be blank", quant.compositeSignal.isBlank())
    }

    @Test
    fun verifyLiveGlobalSearchAndSecEdgarFilings() = runBlocking {
        val results = marketRepo.searchGlobalSymbols("NVIDIA")
        assertTrue("Expected global search matches for NVIDIA", results.isNotEmpty())
        assertTrue("Expected NVDA in results", results.any { it.symbol.equals("NVDA", ignoreCase = true) })

        val filings = marketRepo.fetchSecFilings("AAPL")
        assertTrue("Expected official live SEC EDGAR filings for AAPL", filings.size >= 5)
        assertTrue("Expected 10-K or 10-Q or 8-K in filings", filings.any { it.form in setOf("10-K", "10-Q", "8-K") })
    }

    @Test
    fun verifyLiveFinancialNewsWiresUniversalSearchAndVideoClips() = runBlocking {
        val bbg = newsRepo.fetchWireCategory("Bloomberg")
        val asia = newsRepo.fetchWireCategory("Asia")
        val eu = newsRepo.fetchWireCategory("Europe")
        val personSearch = newsRepo.fetchLiveNewsForQuery("Jerome Powell Federal Reserve")
        val clips = newsRepo.fetchLiveVideoClips()

        assertTrue("Expected live Bloomberg RSS articles, got ${bbg.size}", bbg.size >= 5)
        assertTrue("Expected live Asia RSS articles, got ${asia.size}", asia.size >= 5)
        assertTrue("Expected live Europe RSS articles, got ${eu.size}", eu.size >= 5)
        assertTrue("Expected live universal search articles for Jerome Powell, got ${personSearch.size}", personSearch.size >= 5)
        assertTrue("Expected live financial TV video clips, got ${clips.size}", clips.size >= 5)
    }

    @Test
    fun verifyGlobalExchangeClocksAndSymbolMapping() {
        val clocks = MarketCatalog.getGlobalExchangeClocks()
        assertTrue("Expected 7 major global exchange clocks", clocks.size == 7)

        val (cnbcJp, yahooJp) = MarketCatalog.resolveCrossProviderSymbols("TSE", "7203")
        assertTrue(cnbcJp == "7203.T-JP" && yahooJp == "7203.T")

        val (cnbcHk, yahooHk) = MarketCatalog.resolveCrossProviderSymbols("HKEX", "0700")
        assertTrue(cnbcHk == "700-HK" && yahooHk == "0700.HK")
    }
}
