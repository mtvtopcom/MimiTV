package com.mimitv.data.scraper

import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import com.mimitv.data.model.VideoSource
import com.mimitv.data.source.ContentSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SourceScraperContract 标准化规则测试。
 */
class SourceScraperContractTest {

    @Test
    fun `normalizePage 会过滤无效文章并补全详情地址`() {
        val page = ScrapedPage(
            totalPages = 0,
            page = 0,
            articles = listOf(
                ScrapedArticle(
                    archiveId = " 286700 ",
                    title = " 测试标题 ",
                    url = "",
                    coverImage = " ",
                    author = " ",
                    publishDate = " ",
                    categories = "分类A, 分类B , 分类A"
                ),
                ScrapedArticle(
                    archiveId = "",
                    title = "无效文章",
                    url = "https://invalid.example.com",
                    coverImage = "",
                    author = "",
                    publishDate = ""
                ),
                ScrapedArticle(
                    archiveId = "286700",
                    title = "重复ID",
                    url = "https://dup.example.com",
                    coverImage = "",
                    author = "",
                    publishDate = ""
                )
            ),
            categories = listOf(
                ScrapedCategory(name = "分类A", path = "/cat/1/"),
                ScrapedCategory(name = "分类A", path = "/cat/1"),
                ScrapedCategory(name = "广告", path = "https://ad.example.com")
            )
        )

        val normalized = SourceScraperContract.normalizePage(
            source = ContentSource.EXAMPLE,
            baseUrl = "https://domain.example.com",
            page = page
        )

        assertEquals(1, normalized.page)
        assertEquals(1, normalized.totalPages)
        assertEquals(1, normalized.articles.size)
        assertEquals("286700", normalized.articles.first().archiveId)
        assertEquals("https://domain.example.com/demo/286700", normalized.articles.first().url)
        assertEquals("分类A,分类B", normalized.articles.first().categories)
        assertEquals(1, normalized.categories.size)
        assertEquals("/cat/1", normalized.categories.first().path)
    }

    @Test
    fun `normalizeDetail 会过滤不可播视频并统一类型`() {
        val detail = ScrapedDetail(
            images = listOf(
                " https://img.example.com/cover.jpg ",
                "data:image/png;base64,AAAA",
                "https://img.example.com/cover.jpg"
            ),
            videos = listOf(
                VideoSource(url = " https://video.example.com/a.m3u8 ", type = ""),
                VideoSource(url = "https://video.example.com/b.mp4", type = "video/mp4"),
                VideoSource(url = "ftp://video.example.com/c.m3u8", type = VIDEO_TYPE_HLS),
                VideoSource(url = "https://video.example.com/a.m3u8", type = "application/x-mpegURL")
            ),
            description = " 描述文本 ",
            categories = "分类A, , 分类B,分类A"
        )

        val normalized = SourceScraperContract.normalizeDetail(detail)

        assertEquals(listOf("https://img.example.com/cover.jpg"), normalized.images)
        assertEquals(2, normalized.videos.size)
        assertEquals("https://video.example.com/a.m3u8", normalized.videos[0].url)
        assertEquals(VIDEO_TYPE_HLS, normalized.videos[0].type)
        assertEquals("https://video.example.com/b.mp4", normalized.videos[1].url)
        assertEquals(VIDEO_TYPE_MP4, normalized.videos[1].type)
        assertEquals("描述文本", normalized.description)
        assertEquals("分类A,分类B", normalized.categories)
    }

    @Test
    fun `normalizeVideos 保持输入顺序并按地址去重`() {
        val normalized = SourceScraperContract.normalizeVideos(
            listOf(
                VideoSource(url = "https://video.example.com/1.m3u8", type = VIDEO_TYPE_HLS),
                VideoSource(url = "https://video.example.com/2.mp4", type = VIDEO_TYPE_MP4),
                VideoSource(url = "https://video.example.com/1.m3u8", type = VIDEO_TYPE_HLS)
            )
        )

        assertEquals(2, normalized.size)
        assertEquals("https://video.example.com/1.m3u8", normalized[0].url)
        assertEquals("https://video.example.com/2.mp4", normalized[1].url)
        assertTrue(normalized.map { it.url }.distinct().size == normalized.size)
    }
}
