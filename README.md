# Apex Terminal 3D — Live Global Market Intelligence & 3D Analytics APK

**Apex Terminal 3D** is a native Android (`Kotlin` + `Jetpack Compose` + `Media3 ExoPlayer`) Bloomberg-inspired global market analytics terminal engineered with **100% live real-time feeds**, **interactive 3D market visualizations**, **native 1080p HLS Live Financial TV**, and a **Universal Real-Time News & Custom RSS Engine**.

> **Purely Analytical Terminal — Zero Trade Execution**: Stock purchasing, order entry, and brokerage execution are permanently unavailable by design. Zero mock or dummy figures anywhere.

## Download APK

- **Direct Download (Signed Android APK v1.0.0, 15 MB, Android 8.0+ / API 26–35)**: [Download Apex-Terminal-3D-v1.0.0.apk](https://github.com/MrBusy079/Apex-Terminal-3D/raw/main/releases/Apex-Terminal-3D-v1.0.0.apk)
- **GitHub Releases**: [Apex-Terminal-3D Releases](https://github.com/MrBusy079/Apex-Terminal-3D/releases/tag/v1.0.0)

## Key Capabilities

### 1. 100% Live Global Markets (Zero Mock Data, Multi-Provider Redundancy)
- **Americas**: S&P 500, NASDAQ Composite, Dow Jones 30, Russell 2000, VIX, TSX (Canada), Bovespa (Brazil), IPC (Mexico) + US NYSE/NASDAQ Screener
- **Asia-Pacific**: Nikkei 225, Hang Seng, Shanghai Composite, Shenzhen, KOSPI, Taiwan Weighted, NIFTY 50, ASX 200, Straits Times + Live Scanners across Japan (TSE), Hong Kong (HKEX), China (SSE/SZSE), South Korea (KRX), Taiwan (TWSE), India (NSE), and Australia (ASX)
- **Europe**: FTSE 100, DAX 40, CAC 40, Euro STOXX 50, Swiss SMI, AEX Amsterdam, IBEX 35, FTSE MIB + Live Scanners across UK (LSE), Germany (XETRA), France (Euronext), and Switzerland (SIX)
- **Macro & Multi-Asset**: Full 8-tenor **US Treasury Yield Curve** (`1M`, `3M`, `6M`, `1Y`, `2Y`, `5Y`, `10Y`, `30Y` with 2Y–10Y inversion spread), **Commodities Futures** (Gold, Silver, WTI, Brent, Natural Gas, Copper, Wheat, Corn), **Global FX & DXY**, and **24/7 Crypto** (BTC, ETH, SOL)
- **Live World Exchange Session Clocks**: New York, London, Frankfurt, Tokyo, Hong Kong, Shanghai, Sydney (`OPEN` / `PRE-MKT` / `AFTER-HRS` / `CLOSED`)

### 2. Interactive 3D Market Visualization Engine
Hardware-accelerated native 3D perspective camera with directional shading, painter's-algorithm depth sorting, 360° touch orbit, pinch-to-zoom, and tap-to-inspect hit-testing:
- **3D Global Exchange Globe**: Rotating holographic Earth with geo-pinned live 3D market spires across Americas, Europe, and Asia-Pacific
- **3D Volumetric Market Skyline**: Interactive Manhattan-style 3D cityscape of live equities across 12 global exchanges
- **3D Candlestick & Volume Terrain**: Rotatable 3D OHLCV candlesticks, rear 3D volume depth pillars, and floating 3D SMA-20 trend rail inside every stock terminal
- **3D US Treasury Yield Curve Surface**: Volumetric yield surface across all 8 tenors with real-time 2Y–10Y spread inversion alert

### 3. Deep Bloomberg-Grade Stock & Asset Analytics Terminal
Tap any stock, index, bond, commodity, FX pair, or crypto anywhere in the app:
- Interactive **2D Candlesticks / 2D Area / 3D Volumetric Terrain** across **7 live timeframes (`1D`, `5D`, `1M`, `3M`, `6M`, `1Y`, `5Y`)**
- Touch crosshair OHLCV scrubbing + live computed overlays: **SMA 20**, **SMA 50**, **Bollinger Bands (20, 2σ)**, **RSI (14)**, and **MACD (12, 26, 9)**
- **Quantitative Risk Engine**: Technical Signal Arc Gauge, Annualized Log-Return Volatility, Max Peak-to-Trough Drawdown, Period Return, and Sharpe Proxy computed strictly from real historical OHLCV bars
- **Complete Fundamentals** + **Extended Hours (`PRE-MKT` / `AFTER-HRS`)** + **Official Live SEC EDGAR Filings (`10-K`, `10-Q`, `8-K`, `Form 4`, `DEF 14A`)** + **Dedicated Per-Stock Live News**

### 4. Native 1080p HLS Live Financial TV Hub
Built with AndroidX **Media3 ExoPlayer** (`HLS` + fullscreen landscape + lower-third scrolling ticker tape):
- **Bloomberg TV US**, **Bloomberg TV Europe**, **Bloomberg TV Asia**, **Bloomberg Originals**, **Bloomberg Quicktake**, **Yahoo Finance Live**, and **CNA Asia Business**
- Latest live broadcast interviews & clips from official Bloomberg TV, CNBC TV, and Yahoo Finance feeds

### 5. Universal Live News Wire & Custom Feed Manager
- Concurrent live RSS/RDF/Atom aggregation from **Bloomberg** (Markets, Tech, Economics, Politics, Wealth), **CNBC** (Top, Markets, World, Asia, Europe, Earnings), **Wall Street Journal**, **Financial Times**, **MarketWatch**, **Nikkei Asia**, and **Seeking Alpha**
- **Universal Live Search for ANY Person, Company, Stock, or Event** via live Google News RSS
- **Pin Custom People, Topics & Direct RSS/Atom URLs** permanently into your personal wire bar

## Building From Source

```bash
./gradlew testReleaseUnitTest
./gradlew assembleRelease
```
