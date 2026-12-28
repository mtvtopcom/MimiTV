package com.mimitv.data.scraper

import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import com.mimitv.data.model.VideoSource
import com.mimitv.data.source.ContentSource

/**
 * 数据源输出契约标准化。
 *
 * 用于约束并清洗各站点抓取结果，保证 Repository/播放器消费到的数据格式一致。
 */
internal object SourceScraperContract {

    /**
     * 标准化列表页输出。
     *
     * - 页码至少为 1，总页数至少不小于当前页
     * - 文章必须有 archiveId 与 title，且按 archiveId 去重
     * - 文章 URL 为空时自动补全为详情页 URL
     * - 分类名与分类路径去空白并去重
     */
    fun normalizePage(source: ContentSource, baseUrl: String, page: ScrapedPage): ScrapedPage {
        val normalizedPage = page.page.coerceAtLeast(1)
        val normalizedArticles = page.articles
            .mapNotNull { normalizeArticle(source, baseUrl, it) }
            .distinctBy { it.archiveId }
        val normalizedCategories = page.categories
            .mapNotNull(::normalizeCategory)
            .distinctBy { it.path }
            .distinctBy { it.name }

        return page.copy(
            totalPages = page.totalPages.coerceAtLeast(normalizedPage),
            page = normalizedPage,
            articles = normalizedArticles,
            categories = normalizedCategories
        )
    }

    /**
     * 标准化详情页输出。
     *
     * - 图片地址去空白、去重，仅保留可请求的 http(s) 地址
     * - 视频地址通过 [normalizeVideos] 统一类型和合法性
     * - 分类文本统一为逗号分隔且去重
     */
    fun normalizeDetail(detail: ScrapedDetail): ScrapedDetail = detail.copy(
        images = detail.images
            .map(String::trim)
            .filter(::isHttpUrl)
            .distinct(),
        videos = normalizeVideos(detail.videos),
        description = detail.description.trim(),
        categories = normalizeCategoryText(detail.categories)
    )

    /**
     * 标准化视频列表。
     *
     * - 仅保留可请求的 http(s) 地址
     * - 视频类型统一为 [VIDEO_TYPE_HLS]/[VIDEO_TYPE_MP4]
     * - 按地址去重并保持顺序
     */
    fun normalizeVideos(videos: List<VideoSource>): List<VideoSource> =
        videos.mapNotNull(::normalizeVideo).distinctBy { it.url }

    private fun normalizeArticle(
        source: ContentSource,
        baseUrl: String,
        article: ScrapedArticle
    ): ScrapedArticle? {
        val archiveId = article.archiveId.trim()
        val title = article.title.trim()
        if (archiveId.isBlank() || title.isBlank()) return null

        val url = article.url.trim().ifBlank { source.detailUrl(baseUrl, archiveId) }
        return ScrapedArticle(
            archiveId = archiveId,
            title = title,
            url = url,
            coverImage = article.coverImage.trim(),
            author = article.author.trim(),
            publishDate = article.publishDate.trim(),
            categories = normalizeCategoryText(article.categories)
        )
    }

    private fun normalizeCategory(category: ScrapedCategory): ScrapedCategory? {
        val name = category.name.trim()
        val path = category.path.trim()
        if (name.isBlank() || path.isBlank() || !path.startsWith('/')) return null

        val normalizedPath = if (path.length > 1) path.trimEnd('/') else path
        return ScrapedCategory(name = name, path = normalizedPath)
    }

    private fun normalizeVideo(video: VideoSource): VideoSource? {
        val url = video.url.trim()
        if (!isHttpUrl(url)) return null

        val type = normalizeVideoType(video.type, url) ?: return null
        return VideoSource(url = url, type = type)
    }

    private fun normalizeVideoType(type: String, url: String): String? {
        val normalizedType = type.trim().lowercase()
        return when {
            normalizedType == VIDEO_TYPE_HLS || "mpegurl" in normalizedType || "m3u8" in normalizedType -> VIDEO_TYPE_HLS
            normalizedType == VIDEO_TYPE_MP4 || "mp4" in normalizedType -> VIDEO_TYPE_MP4
            ".m3u8" in url.lowercase() -> VIDEO_TYPE_HLS
            ".mp4" in url.lowercase() -> VIDEO_TYPE_MP4
            else -> null
        }
    }

    private fun normalizeCategoryText(value: String): String =
        value.split(",")
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(",")

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)
}
