package com.apexterminal.markets3d.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Universal Live Financial & Breaking News Engine.
 * Streams real-time RSS 2.0, RDF 1.0 (Nikkei Asia), and Atom (YouTube & custom feeds)
 * across Bloomberg, CNBC, WSJ, FT, MarketWatch, Nikkei Asia, Seeking Alpha,
 * dynamic Google News search for ANY stock/person/topic on Earth, and user-added RSS URLs.
 */
class LiveNewsRepository(
    private val client: OkHttpClient = LiveMarketRepository.defaultHttpClient()
) {
    companion object {
        private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
    }

    /**
     * Concurrently fetches real-time breaking news across official global financial RSS wires.
     */
    suspend fun fetchWireCategory(category: String = "All"): List<NewsArticle> = coroutineScope {
        val wires = when (category) {
            "All" -> MarketCatalog.rssWires.filter {
                it.id in setOf("bbg_markets", "bbg_tech", "cnbc_top", "cnbc_markets", "cnbc_asia", "cnbc_europe", "wsj_markets", "ft_markets", "mw_top", "nikkei_asia")
            }
            "Bloomberg" -> MarketCatalog.rssWires.filter { it.category == "Bloomberg" }
            "Americas" -> MarketCatalog.rssWires.filter { it.category == "Americas" || it.id == "bbg_markets" }
            "Asia" -> MarketCatalog.rssWires.filter { it.category == "Asia" }
            "Europe" -> MarketCatalog.rssWires.filter { it.category == "Europe" }
            "Earnings" -> MarketCatalog.rssWires.filter { it.category == "Earnings" || it.id == "bbg_tech" }
            "Global" -> MarketCatalog.rssWires.filter { it.category == "Global" || it.id == "bbg_econ" }
            else -> MarketCatalog.rssWires.take(6)
        }
        val results = wires.map { spec ->
            async(Dispatchers.IO) { fetchAndParseRss(spec.url, spec.name, spec.category) }
        }.awaitAll().flatten()

        deduplicateAndSort(results).take(80)
    }

    /**
     * Universal Live News Search for ANY stock ticker, company, CEO, politician, economist,
     * central bank, country, or custom query via Google News Live RSS.
     */
    suspend fun fetchLiveNewsForQuery(query: String, categoryLabel: String = "Live Search"): List<NewsArticle> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return@withContext emptyList()
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://news.google.com/rss/search?q=$encoded&hl=en-US&gl=US&ceid=US:en"
            deduplicateAndSort(fetchAndParseRss(url, "Live Wire", categoryLabel)).take(50)
        }

    /**
     * Dedicated live news feed for any clicked stock or global index.
     */
    suspend fun fetchNewsForStock(quote: MarketQuote): List<NewsArticle> = withContext(Dispatchers.IO) {
        val cleanName = quote.name
            .replace("Index", "", ignoreCase = true)
            .replace("Inc.", "", ignoreCase = true)
            .replace("Corp.", "", ignoreCase = true)
            .replace("Limited", "", ignoreCase = true)
            .replace("PLC", "", ignoreCase = true)
            .trim()
        val query = if (quote.symbol.length in 1..5 && !quote.symbol.startsWith(".")) {
            "${quote.symbol} OR \"$cleanName\" stock market"
        } else {
            "\"$cleanName\" market"
        }
        fetchLiveNewsForQuery(query, quote.symbol)
    }

    /**
     * Streams live articles from ANY user-supplied RSS/Atom URL or tracked person/topic.
     */
    suspend fun fetchCustomFeed(feed: CustomNewsFeed): List<NewsArticle> = withContext(Dispatchers.IO) {
        if (feed.isDirectRssUrl) {
            deduplicateAndSort(fetchAndParseRss(feed.queryOrUrl.trim(), feed.label, "Custom RSS")).take(50)
        } else {
            fetchLiveNewsForQuery(feed.queryOrUrl, feed.label)
        }
    }

    /**
     * Fetches the latest live financial broadcast clips from Bloomberg TV, CNBC TV, and Yahoo Finance YouTube feeds.
     */
    suspend fun fetchLiveVideoClips(): List<VideoClip> = coroutineScope {
        val results = MarketCatalog.youtubeVideoFeeds.map { (channelName, feedUrl) ->
            async(Dispatchers.IO) { fetchYouTubeAtomClips(feedUrl, channelName) }
        }.awaitAll().flatten()
        results.sortedByDescending { it.publishedMillis }.take(30)
    }

    internal fun fetchAndParseRss(url: String, defaultSource: String, category: String): List<NewsArticle> {
        val xml = executeGet(url) ?: return emptyList()
        return parseRssOrAtomXml(xml, defaultSource, category)
    }

    internal fun parseRssOrAtomXml(rawXml: String, defaultSource: String, category: String): List<NewsArticle> {
        val out = ArrayList<NewsArticle>()
        try {
            val cleanedXml = sanitizeXml(rawXml)
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isCoalescing = true
            }
            val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(cleanedXml)))
            val items = collectElementsByLocalNames(doc.documentElement, setOf("item", "entry"))

            for (el in items) {
                var title = ""
                var summary = ""
                var link = ""
                var pubDate = ""
                var source = defaultSource
                var imageUrl = ""

                val children = el.childNodes
                for (i in 0 until children.length) {
                    val node = children.item(i)
                    if (node.nodeType != Node.ELEMENT_NODE) continue
                    val child = node as Element
                    val local = (child.localName ?: child.nodeName).substringAfter(":").lowercase(Locale.US)
                    when (local) {
                        "title" -> if (title.isBlank()) title = child.textContent.orEmpty().trim()
                        "description", "summary" -> if (summary.isBlank()) {
                            val rawDesc = child.textContent.orEmpty()
                            if (imageUrl.isBlank()) extractFirstImgUrl(rawDesc)?.let { imageUrl = it }
                            summary = cleanHtmlText(rawDesc)
                        }
                        "link" -> {
                            val href = child.getAttribute("href")
                            if (href.startsWith("http")) {
                                link = href
                            } else {
                                val t = child.textContent.orEmpty().trim()
                                if (t.startsWith("http")) link = t
                            }
                        }
                        "pubdate", "published", "updated", "date" -> if (pubDate.isBlank()) {
                            pubDate = child.textContent.orEmpty().trim()
                        }
                        "source" -> {
                            val s = child.textContent.orEmpty().trim()
                            if (s.isNotBlank()) source = s
                        }
                        "content", "thumbnail", "enclosure" -> if (imageUrl.isBlank()) {
                            val u = child.getAttribute("url")
                            if (u.startsWith("http://") || u.startsWith("https://")) {
                                imageUrl = u
                            }
                        }
                    }
                }

                val cleanTitle = cleanHtmlText(title)
                val cleanLink = link.trim()
                if (cleanTitle.isNotBlank() && cleanLink.startsWith("http")) {
                    var finalTitle = cleanTitle
                    var finalSource = source
                    if (finalSource == "Live Wire" && finalTitle.contains(" - ")) {
                        val idx = finalTitle.lastIndexOf(" - ")
                        val candidateSource = finalTitle.substring(idx + 3).trim()
                        if (candidateSource.length in 2..42) {
                            finalSource = candidateSource
                            finalTitle = finalTitle.substring(0, idx).trim()
                        }
                    }
                    val millis = parseDateMillis(pubDate)
                    out.add(
                        NewsArticle(
                            id = "${cleanLink.hashCode()}_${finalTitle.hashCode()}",
                            title = finalTitle,
                            summary = if (summary == finalTitle) "" else summary.take(280),
                            url = cleanLink,
                            source = finalSource,
                            category = category,
                            publishedLabel = formatRelativeTime(millis),
                            publishedMillis = millis,
                            imageUrl = imageUrl
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun fetchYouTubeAtomClips(url: String, channelName: String): List<VideoClip> {
        val rawXml = executeGet(url) ?: return emptyList()
        val out = ArrayList<VideoClip>()
        try {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isCoalescing = true
            }
            val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(sanitizeXml(rawXml))))
            val entries = collectElementsByLocalNames(doc.documentElement, setOf("entry"))

            for (entry in entries) {
                var videoId = ""
                var title = ""
                var published = ""
                var thumb = ""

                val descendants = entry.getElementsByTagName("*")
                for (i in 0 until descendants.length) {
                    val el = descendants.item(i) as? Element ?: continue
                    val local = (el.localName ?: el.nodeName).substringAfter(":").lowercase(Locale.US)
                    when (local) {
                        "videoid" -> if (videoId.isBlank()) videoId = el.textContent.orEmpty().trim()
                        "title" -> if (title.isBlank()) title = el.textContent.orEmpty().trim()
                        "published" -> if (published.isBlank()) published = el.textContent.orEmpty().trim()
                        "thumbnail" -> if (thumb.isBlank()) {
                            val u = el.getAttribute("url")
                            if (u.startsWith("http")) thumb = u
                        }
                    }
                }
                if (videoId.isNotBlank() && title.isNotBlank()) {
                    val millis = parseDateMillis(published)
                    out.add(
                        VideoClip(
                            id = videoId,
                            title = cleanHtmlText(title),
                            channel = channelName,
                            publishedLabel = formatRelativeTime(millis),
                            publishedMillis = millis,
                            thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                            watchUrl = "https://www.youtube.com/watch?v=$videoId"
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun collectElementsByLocalNames(root: Element?, names: Set<String>): List<Element> {
        if (root == null) return emptyList()
        val list = ArrayList<Element>()
        val all = root.getElementsByTagName("*")
        for (i in 0 until all.length) {
            val el = all.item(i) as? Element ?: continue
            val local = (el.localName ?: el.nodeName).substringAfter(":").lowercase(Locale.US)
            if (local in names) list.add(el)
        }
        return list
    }

    private fun sanitizeXml(raw: String): String {
        val noBom = raw.trimStart('\uFEFF').trim()
        val startIdx = noBom.indexOf('<')
        return if (startIdx > 0) noBom.substring(startIdx) else noBom
    }

    private fun deduplicateAndSort(items: List<NewsArticle>): List<NewsArticle> {
        val seenTitles = HashSet<String>()
        return items
            .sortedByDescending { it.publishedMillis }
            .filter { art ->
                val norm = art.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(48)
                norm.isNotBlank() && seenTitles.add(norm)
            }
    }

    private fun extractFirstImgUrl(html: String): String? {
        val match = Regex("""<img[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)
    }

    private fun cleanHtmlText(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&#8217;", "'")
            .replace("&#8216;", "'")
            .replace("&#8220;", "\"")
            .replace("&#8221;", "\"")
            .replace("&#8211;", "-")
            .replace("&#8212;", "—")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun parseDateMillis(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        val cleaned = raw.trim()
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US).apply {
                    if (p.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis()
    }

    private fun formatRelativeTime(millis: Long): String {
        val diffSec = ((System.currentTimeMillis() - millis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60 -> "JUST NOW"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            diffSec < 86400 -> "${diffSec / 3600}h ago"
            diffSec < 604800 -> "${diffSec / 86400}d ago"
            else -> SimpleDateFormat("MMM d", Locale.US).format(Date(millis))
        }
    }

    private fun executeGet(url: String): String? {
        return try {
            val req = Request.Builder().url(url).header("User-Agent", UA).build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
