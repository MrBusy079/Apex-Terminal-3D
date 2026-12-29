package com.apexterminal.markets3d.data

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure quantitative analytics engine computing real technical indicators and
 * risk statistics directly from live OHLCV candlestick bars. Zero fabricated values.
 */
object TechnicalCalculator {

    fun analyze(
        bars: List<CandleBar>,
        externalTechRating: Double = Double.NaN,
        timeframe: ChartTimeframe = ChartTimeframe.M3
    ): TechnicalAnalytics {
        if (bars.size < 3) return TechnicalAnalytics()
        val closes = bars.map { it.close }
        val n = closes.size

        val sma20 = computeSma(closes, 20)
        val sma50 = computeSma(closes, 50)
        val (bbUpper, bbLower) = computeBollinger(closes, 20, 2.0)
        val rsi14 = computeRsi(closes, 14)
        val (macdLine, macdSignal, macdHist) = computeMacd(closes)

        val firstClose = closes.firstOrNull { it > 0.0 } ?: closes.first()
        val lastClose = closes.last()
        val periodReturnPct = if (firstClose > 0.0) ((lastClose - firstClose) / firstClose) * 100.0 else null

        // Max Peak-to-Trough Drawdown
        var runningPeak = Double.NEGATIVE_INFINITY
        var maxDd = 0.0
        for (c in closes) {
            if (c > runningPeak) runningPeak = c
            if (runningPeak > 0.0) {
                val dd = ((c - runningPeak) / runningPeak) * 100.0
                if (dd < maxDd) maxDd = dd
            }
        }

        // Annualized log-return volatility and Sharpe proxy
        val logReturns = ArrayList<Double>(n - 1)
        for (i in 1 until n) {
            if (closes[i - 1] > 0.0 && closes[i] > 0.0) {
                logReturns.add(ln(closes[i] / closes[i - 1]))
            }
        }
        val annualFactor = when (timeframe) {
            ChartTimeframe.D1 -> 252.0 * 78.0
            ChartTimeframe.D5 -> 252.0 * 26.0
            ChartTimeframe.Y5 -> 52.0
            else -> 252.0
        }
        var annualizedVol: Double? = null
        var sharpeProxy: Double? = null
        if (logReturns.size >= 5) {
            val mean = logReturns.average()
            val variance = logReturns.sumOf { (it - mean).pow(2) } / (logReturns.size - 1)
            val std = sqrt(variance)
            annualizedVol = std * sqrt(annualFactor) * 100.0
            if (std > 1e-9) {
                val annReturn = mean * annualFactor
                val riskFree = 0.045
                sharpeProxy = (annReturn - riskFree) / (std * sqrt(annualFactor))
            }
        }

        val latestRsi = rsi14.lastOrNull { it != null }
        val latestMacd = macdLine.lastOrNull { it != null }
        val latestMacdSig = macdSignal.lastOrNull { it != null }
        val latestSma20 = sma20.lastOrNull { it != null }
        val latestSma50 = sma50.lastOrNull { it != null }

        // Composite signal score (-1..+1): blend TradingView rating if available with real candle indicators
        val score = if (!externalTechRating.isNaN() && externalTechRating.isFinite()) {
            externalTechRating.toFloat().coerceIn(-1f, 1f)
        } else {
            var sum = 0f
            var weight = 0f
            if (latestSma20 != null) {
                sum += if (lastClose > latestSma20) 0.35f else -0.35f
                weight += 0.35f
            }
            if (latestSma50 != null) {
                sum += if (lastClose > latestSma50) 0.35f else -0.35f
                weight += 0.35f
            }
            if (latestRsi != null) {
                sum += when {
                    latestRsi < 30 -> 0.4f
                    latestRsi < 45 -> 0.15f
                    latestRsi > 70 -> -0.4f
                    latestRsi > 55 -> -0.15f
                    else -> 0f
                }
                weight += 0.4f
            }
            if (latestMacd != null && latestMacdSig != null) {
                sum += if (latestMacd > latestMacdSig) 0.35f else -0.35f
                weight += 0.35f
            }
            if (weight > 0f) (sum / weight).coerceIn(-1f, 1f) else 0f
        }

        val signalLabel = when {
            score >= 0.45f -> "STRONG BUY"
            score >= 0.12f -> "BUY"
            score <= -0.45f -> "STRONG SELL"
            score <= -0.12f -> "SELL"
            else -> "NEUTRAL"
        }

        return TechnicalAnalytics(
            sma20 = sma20,
            sma50 = sma50,
            bollingerUpper = bbUpper,
            bollingerLower = bbLower,
            rsi14 = rsi14,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHistogram = macdHist,
            latestRsi = latestRsi,
            latestMacd = latestMacd,
            latestMacdSignal = latestMacdSig,
            annualizedVolatilityPct = annualizedVol,
            maxDrawdownPct = maxDd,
            periodReturnPct = periodReturnPct,
            sharpeProxy = sharpeProxy,
            compositeScore = score,
            compositeSignal = signalLabel
        )
    }

    fun computeSma(values: List<Double>, period: Int): List<Double?> {
        if (values.isEmpty() || period <= 0) return emptyList()
        val out = MutableList<Double?>(values.size) { null }
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) out[i] = sum / period
        }
        return out
    }

    fun computeEma(values: List<Double>, period: Int): List<Double?> {
        if (values.size < period || period <= 0) return List(values.size) { null }
        val out = MutableList<Double?>(values.size) { null }
        val k = 2.0 / (period + 1.0)
        var ema = values.take(period).average()
        out[period - 1] = ema
        for (i in period until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            out[i] = ema
        }
        return out
    }

    fun computeBollinger(
        values: List<Double>,
        period: Int = 20,
        stdMult: Double = 2.0
    ): Pair<List<Double?>, List<Double?>> {
        val upper = MutableList<Double?>(values.size) { null }
        val lower = MutableList<Double?>(values.size) { null }
        if (values.size < period) return upper to lower
        for (i in (period - 1) until values.size) {
            var sum = 0.0
            for (j in (i - period + 1)..i) sum += values[j]
            val mean = sum / period
            var sq = 0.0
            for (j in (i - period + 1)..i) {
                val d = values[j] - mean
                sq += d * d
            }
            val std = sqrt(sq / period)
            upper[i] = mean + stdMult * std
            lower[i] = mean - stdMult * std
        }
        return upper to lower
    }

    fun computeRsi(values: List<Double>, period: Int = 14): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (values.size <= period) return out
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val delta = values[i] - values[i - 1]
            if (delta >= 0) gainSum += delta else lossSum += abs(delta)
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        out[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        for (i in (period + 1) until values.size) {
            val delta = values[i] - values[i - 1]
            val gain = if (delta > 0) delta else 0.0
            val loss = if (delta < 0) -delta else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            out[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return out
    }

    fun computeMacd(values: List<Double>): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val ema12 = computeEma(values, 12)
        val ema26 = computeEma(values, 26)
        val macd = MutableList<Double?>(values.size) { null }
        val nonNullMacd = ArrayList<Double>()
        val nonNullIndices = ArrayList<Int>()
        for (i in values.indices) {
            val e12 = ema12[i]
            val e26 = ema26[i]
            if (e12 != null && e26 != null) {
                val m = e12 - e26
                macd[i] = m
                nonNullMacd.add(m)
                nonNullIndices.add(i)
            }
        }
        val signal = MutableList<Double?>(values.size) { null }
        val hist = MutableList<Double?>(values.size) { null }
        val sigValues = computeEma(nonNullMacd, 9)
        for (idx in nonNullIndices.indices) {
            val origIdx = nonNullIndices[idx]
            val s = sigValues[idx]
            val m = macd[origIdx]
            if (s != null && m != null) {
                signal[origIdx] = s
                hist[origIdx] = m - s
            }
        }
        return Triple(macd, signal, hist)
    }
}
