package com.mimitv.data.scraper

import android.content.Context
import android.util.Log
import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import com.mimitv.data.model.VideoSource
import com.mimitv.data.source.ContentSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URI
import java.net.URL

/**
 * 通用数据源模板抓取器（可直接复用）。
 *
 * 使用方式：
 * 1. 按目标站点填写 [TemplateSourceDefinition]
 * 2. 用定义创建 [TemplateSourceScraper]
 * 3. 在 `BuiltInSourceScrapers` 中注册为 [SourceScraper]
 *
 * 该模板只提供通用 HTML 抓取骨架，站点防护逻辑（如 PoW、签名验证）应按需独立封装。
 */
internal class TemplateSourceScraper(
    private val definition: TemplateSourceDefinition
) : SourceScraper {

    override val source: ContentSource = definition.source

    @Volatile
    private var activeBaseUrl: String = definition.baseUrl.trimEnd('/')

    override fun init(context: Context) {
        activeBaseUrl = definition.baseUrl.trimEnd('/')
    }

    override fun currentBaseUrl(): String = activeBaseUrl

    override suspend fun fetchListPage(page: Int, categoryPath: String): ScrapedPage? {
        if (!isValidCategoryPath(categoryPath)) {
            Log.w(TAG, "[$source] 分类路径不合法: $categoryPath")
            return null
        }
        val currentPage = page.coerceAtLeast(1)
        val path = definition.listPathBuilder(currentPage, categoryPath)
        val doc = fetchDocument(path) ?: return null
        return parseListPage(doc, currentPage, categoryPath)
    }

    override suspend fun fetchDetail(archiveId: String): ScrapedDetail? {
        if (archiveId.isBlank()) return null
        val path = definition.detailPathBuilder(archiveId.trim())
        val doc = fetchDocument(path) ?: return null
        return parseDetailPage(doc)
    }

    override suspend fun refreshVideoSources(archiveId: String): List<VideoSource>? =
        fetchDetail(archiveId)?.videos?.takeIf { it.isNotEmpty() }

    override fun isVideoUrlStale(videoUrl: String): Boolean =
        definition.isVideoUrlStale(videoUrl)

    /**
     * 解析列表页（模板可测核心）。
     *
     * @param doc 列表页 HTML
     * @param currentPage 当前页码
     * @param categoryPath 当前分类路径
     */
    internal fun parseListPage(
        doc: Document,
        currentPage: Int,
        categoryPath: String
    ): ScrapedPage {
        val selectors = definition.selectors
        val articles = doc.select(selectors.listCardSelector)
            .mapNotNull { card ->
                val link = card.selectFirst(selectors.listCardLinkSelector)?.attr("href").orEmpty()
                val archiveId = extractArchiveId(link) ?: return@mapNotNull null
                val title = card.selectFirst(selectors.listCardTitleSelector)?.text()?.trim().orEmpty()
                if (title.isBlank()) return@mapNotNull null

                val coverRaw = card.selectFirst(selectors.listCardCoverSelector)
                    ?.attr(selectors.listCardCoverAttr)
                    .orEmpty()
                val categories = if (selectors.listCardCategorySelector.isBlank()) {
                    ""
                } else {
                    card.select(selectors.listCardCategorySelector)
                        .map { it.text().trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(",")
                }

                ScrapedArticle(
                    archiveId = archiveId,
                    title = title,
                    url = absoluteUrl(link).orEmpty(),
                    coverImage = absoluteUrl(coverRaw).orEmpty(),
                    author = "",
                    publishDate = "",
                    categories = categories
                )
            }

        val categories = if (selectors.navigationLinkSelector.isBlank()) {
            emptyList()
        } else {
            doc.select(selectors.navigationLinkSelector).mapNotNull { link ->
                val path = toPath(link.attr("href")) ?: return@mapNotNull null
                if (!isValidCategoryPath(path)) return@mapNotNull null
                val name = link.text().trim()
                if (name.isBlank()) return@mapNotNull null
                ScrapedCategory(name = name, path = path)
            }
        }

        val totalPages = parseTotalPages(doc, selectors.paginationLinkSelector, currentPage, articles.size)

        return SourceScraperContract.normalizePage(
            source = source,
            baseUrl = activeBaseUrl,
            page = ScrapedPage(
                totalPages = totalPages,
                page = currentPage,
                articles = articles,
                categories = categories
            )
        )
    }

    /**
     * 解析详情页（模板可测核心）。
     *
     * @param doc 详情页 HTML
     */
    internal fun parseDetailPage(doc: Document): ScrapedDetail {
        val selectors = definition.selectors
        val images = if (selectors.detailImageSelector.isBlank()) {
            emptyList()
        } else {
            doc.select(selectors.detailImageSelector)
                .mapNotNull { image -> absoluteUrl(image.attr(selectors.detailImageAttr)) }
        }

        val videos = parseVideoSources(doc)
        val description = selectors.detailDescriptionSelector.takeIf { it.isNotBlank() }
            ?.let { selector -> doc.selectFirst(selector)?.text()?.trim().orEmpty() }
            .orEmpty()
        val categories = selectors.detailCategorySelector.takeIf { it.isNotBlank() }
            ?.let { selector ->
                doc.select(selector)
                    .map { it.text().trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(",")
            }
            .orEmpty()

        return SourceScraperContract.normalizeDetail(
            ScrapedDetail(
                images = images,
                videos = videos,
                description = description,
                categories = categories
            )
        )
    }

    private fun parseVideoSources(doc: Document): List<VideoSource> {
        val selectors = definition.selectors
        return doc.select(selectors.detailVideoSelector)
            .mapNotNull { node ->
                val url = absoluteUrl(node.attr(selectors.detailVideoAttr)) ?: return@mapNotNull null
                val type = detectVideoType(url = url, typeAttr = node.attr(selectors.detailVideoTypeAttr))
                    ?: definition.defaultVideoType
                VideoSource(url = url, type = type)
            }
            .let(SourceScraperContract::normalizeVideos)
    }

    private suspend fun fetchDocument(pathOrUrl: String): Document? = withContext(Dispatchers.IO) {
        val targetUrl = absoluteUrl(pathOrUrl) ?: return@withContext null
        runCatching {
            val response = Jsoup.connect(targetUrl)
                .userAgent(definition.userAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Referer", "$activeBaseUrl/")
                .timeout(definition.connectTimeoutMs)
                .maxBodySize(0)
                .ignoreHttpErrors(true)
                .sslSocketFactory(TrustAllCerts.socketFactory())
                .execute()
            if (response.statusCode() !in 200..299) {
                Log.w(TAG, "[$source] 页面状态异常: ${response.statusCode()} $targetUrl")
                return@withContext null
            }
            adoptFinalBaseUrl(response.url().toString())
            response.parse()
        }.onFailure { error ->
            Log.e(TAG, "[$source] 获取页面失败: $targetUrl", error)
        }.getOrNull()
    }

    private fun isValidCategoryPath(path: String): Boolean {
        if (path.isBlank()) return true
        val regex = definition.categoryPathRegex ?: return true
        return regex.matches(path.trim())
    }

    private fun parseTotalPages(
        doc: Document,
        paginationLinkSelector: String,
        currentPage: Int,
        articleCount: Int
    ): Int {
        val maxPage = doc.select(paginationLinkSelector)
            .mapNotNull { link -> parsePageNumber(link.attr("href")) }
            .maxOrNull()
            ?: 1
        return if (articleCount == 0) {
            maxOf(1, currentPage - 1)
        } else {
            maxOf(maxPage, currentPage)
        }
    }

    private fun parsePageNumber(href: String): Int? {
        val byQuery = Regex("[?&]page=(\\d+)").find(href)?.groupValues?.get(1)?.toIntOrNull()
        if (byQuery != null) return byQuery
        return Regex("/(\\d+)/?$").find(href)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun extractArchiveId(href: String): String? {
        val path = toPath(href) ?: return null
        return definition.archiveIdRegex.find(path)?.groupValues?.getOrNull(1)
    }

    private fun detectVideoType(url: String, typeAttr: String): String? {
        val normalizedType = typeAttr.trim().lowercase()
        val normalizedUrl = url.lowercase()
        return when {
            "mpegurl" in normalizedType || "m3u8" in normalizedType || ".m3u8" in normalizedUrl -> VIDEO_TYPE_HLS
            "mp4" in normalizedType || ".mp4" in normalizedUrl -> VIDEO_TYPE_MP4
            else -> null
        }
    }

    private fun absoluteUrl(value: String): String? {
        val raw = value.trim()
        if (raw.isBlank()) return null
        if (raw.startsWith("//")) return "https:$raw"
        return runCatching {
            val uri = URI(raw)
            when {
                uri.isAbsolute -> raw
                else -> URI("$activeBaseUrl/").resolve(uri).toString()
            }
        }.getOrNull()
    }

    private fun toPath(value: String): String? {
        val absolute = absoluteUrl(value) ?: return null
        val uri = runCatching { URI(absolute) }.getOrNull() ?: return null
        val path = uri.path?.trim().orEmpty()
        return when {
            path.isBlank() -> "/"
            path.startsWith("/") -> if (path.length > 1) path.trimEnd('/') else path
            else -> "/$path"
        }
    }

    private fun adoptFinalBaseUrl(url: String) {
        val parsed = runCatching { URL(url) }.getOrNull() ?: return
        if (!parsed.protocol.equals("https", ignoreCase = true)) return
        activeBaseUrl = "${parsed.protocol}://${parsed.authority}"
    }

    companion object {
        private const val TAG = "TemplateSourceScraper"
    }
}

/**
 * 模板抓取器定义。
 *
 * 使用时仅需替换字段，不必改动模板抓取器核心逻辑。
 */
internal data class TemplateSourceDefinition(
    val source: ContentSource,
    val baseUrl: String,
    val listPathBuilder: (page: Int, categoryPath: String) -> String,
    val detailPathBuilder: (archiveId: String) -> String,
    val archiveIdRegex: Regex,
    val selectors: TemplateSourceSelectors,
    val categoryPathRegex: Regex? = null,
    val defaultVideoType: String = VIDEO_TYPE_HLS,
    val connectTimeoutMs: Int = 10_000,
    val userAgent: String = DEFAULT_USER_AGENT,
    val isVideoUrlStale: (String) -> Boolean = { false }
)

/**
 * 模板站点选择器集合。
 */
internal data class TemplateSourceSelectors(
    val listCardSelector: String,
    val listCardLinkSelector: String,
    val listCardTitleSelector: String,
    val listCardCoverSelector: String,
    val listCardCoverAttr: String = "src",
    val listCardCategorySelector: String = "",
    val navigationLinkSelector: String = "",
    val paginationLinkSelector: String = "a[href]",
    val detailImageSelector: String = "",
    val detailImageAttr: String = "src",
    val detailVideoSelector: String = "video[src], video source[src]",
    val detailVideoAttr: String = "src",
    val detailVideoTypeAttr: String = "type",
    val detailDescriptionSelector: String = "",
    val detailCategorySelector: String = ""
)

private const val DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 11; MiTV-MFTR0) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
