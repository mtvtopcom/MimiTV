package com.mimitv.data.scraper

import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import com.mimitv.data.source.ContentSource
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 通用模板抓取器单元测试。
 */
class TemplateSourceScraperTest {

    private val definition = TemplateSourceDefinition(
        source = ContentSource.EXAMPLE,
        baseUrl = "https://template.example.com",
        listPathBuilder = { page, categoryPath ->
            val base = categoryPath.ifBlank { "/" }
            if (page <= 1) base else "$base?page=$page"
        },
        detailPathBuilder = { archiveId -> "/v/$archiveId" },
        archiveIdRegex = Regex("^/v/([A-Za-z0-9_-]+)$"),
        categoryPathRegex = Regex("^/cat/\\d+$"),
        selectors = TemplateSourceSelectors(
            listCardSelector = "#cards .video-card",
            listCardLinkSelector = "a.video-link[href]",
            listCardTitleSelector = ".video-title",
            listCardCoverSelector = "img.video-cover",
            listCardCategorySelector = ".video-tag",
            navigationLinkSelector = "#sidebar a.nav-item[href]",
            paginationLinkSelector = ".pagination a[href]",
            detailImageSelector = "img.detail-image[src]",
            detailVideoSelector = "video[src], video source[src]",
            detailDescriptionSelector = ".description",
            detailCategorySelector = ".meta a.category"
        ),
        isVideoUrlStale = { url -> "expired=true" in url }
    )

    private val scraper = TemplateSourceScraper(definition)

    @Test
    fun `模板列表页能解析文章分类与分页`() {
        val doc = Jsoup.parse(readTestResource("template/template_list_page.html"))
        val page = scraper.parseListPage(doc = doc, currentPage = 1, categoryPath = "/cat/10")

        assertEquals(2, page.articles.size)
        assertEquals("abc123", page.articles[0].archiveId)
        assertEquals("模板标题一", page.articles[0].title)
        assertEquals("https://template.example.com/v/abc123", page.articles[0].url)
        assertEquals("https://template.example.com/images/cover1.jpg", page.articles[0].coverImage)
        assertEquals("综合,热播", page.articles[0].categories)
        assertEquals("https://cdn.template.example.com/cover2.png", page.articles[1].coverImage)

        assertEquals(2, page.categories.size)
        assertEquals("/cat/10", page.categories[0].path)
        assertEquals("综合热榜", page.categories[0].name)
        assertEquals("/cat/20", page.categories[1].path)
        assertEquals(3, page.totalPages)
        assertEquals(1, page.page)
    }

    @Test
    fun `模板详情页能解析图片视频描述和分类`() {
        val doc = Jsoup.parse(readTestResource("template/template_detail_page.html"))
        val detail = scraper.parseDetailPage(doc)

        assertEquals(
            listOf(
                "https://template.example.com/images/detail1.jpg",
                "https://cdn.template.example.com/detail2.jpg"
            ),
            detail.images
        )
        assertEquals(2, detail.videos.size)
        assertEquals("https://template.example.com/streams/main/index.m3u8", detail.videos[0].url)
        assertEquals(VIDEO_TYPE_HLS, detail.videos[0].type)
        assertEquals("https://cdn.template.example.com/backup/video.mp4", detail.videos[1].url)
        assertEquals(VIDEO_TYPE_MP4, detail.videos[1].type)
        assertEquals("这是模板详情描述文本。", detail.description)
        assertEquals("综合热榜,本周精选", detail.categories)
    }

    @Test
    fun `模板过期策略可注入`() {
        assertTrue(scraper.isVideoUrlStale("https://cdn.example.com/a.m3u8?expired=true"))
        assertFalse(scraper.isVideoUrlStale("https://cdn.example.com/a.m3u8"))
    }
}
