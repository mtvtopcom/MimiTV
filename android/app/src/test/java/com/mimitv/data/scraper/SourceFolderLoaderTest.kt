package com.mimitv.data.scraper

import com.google.gson.Gson
import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [SourceFolderLoader] JSON 解析单元测试。
 *
 * 不依赖 Android Context，直接测试 JSON → 配置模型的映射。
 */
class SourceFolderLoaderTest {

    private val gson = Gson()

    @Test
    fun `完整 source json 能正确解析全部字段`() {
        val json = """
        {
          "id": "test_site",
          "displayName": "测试站",
          "baseUrl": "https://test.example.com",
          "hasCategoryPages": true,
          "paths": {
            "relativePathTemplate": "/article/{id}",
            "detailPathTemplate": "/article/{id}",
            "listPathPattern": "{category}?page={page}",
            "detailPathPattern": "/article/{id}",
            "archiveIdRegex": "^/article/([A-Za-z0-9]+)${'$'}",
            "categoryPathRegex": "^/cat/\\d+${'$'}"
          },
          "selectors": {
            "listCardSelector": ".card",
            "listCardLinkSelector": "a",
            "listCardTitleSelector": "h3",
            "listCardCoverSelector": "img",
            "listCardCoverAttr": "data-src",
            "navigationLinkSelector": ".nav a",
            "paginationLinkSelector": ".pager a",
            "detailVideoSelector": "video source",
            "detailVideoAttr": "src",
            "detailVideoTypeAttr": "type",
            "detailDescriptionSelector": ".desc"
          },
          "options": {
            "defaultVideoType": "mp4",
            "connectTimeoutMs": 5000,
            "userAgent": "CustomBot/1.0"
          },
          "customScraper": ""
        }
        """.trimIndent()

        val config = gson.fromJson(json, SourceJsonConfig::class.java)

        assertEquals("test_site", config.id)
        assertEquals("测试站", config.displayName)
        assertEquals("https://test.example.com", config.baseUrl)
        assertEquals(true, config.hasCategoryPages)

        val paths = config.paths!!
        assertEquals("/article/{id}", paths.relativePathTemplate)
        assertEquals("{category}?page={page}", paths.listPathPattern)
        assertEquals("^/article/([A-Za-z0-9]+)\$", paths.archiveIdRegex)

        val selectors = config.selectors!!
        assertEquals(".card", selectors.listCardSelector)
        assertEquals("data-src", selectors.listCardCoverAttr)
        assertEquals(".nav a", selectors.navigationLinkSelector)

        val options = config.options!!
        assertEquals("mp4", options.defaultVideoType)
        assertEquals(5000, options.connectTimeoutMs)
        assertEquals("CustomBot/1.0", options.userAgent)

        assertEquals("", config.customScraper)
    }

    @Test
    fun `最小化 source json 只需必填字段`() {
        val json = """
        {
          "id": "minimal",
          "displayName": "最小配置源",
          "baseUrl": "https://minimal.example.com",
          "paths": {
            "relativePathTemplate": "/v/{id}",
            "listPathPattern": "/list?page={page}",
            "detailPathPattern": "/v/{id}",
            "archiveIdRegex": "^/v/(\\d+)${'$'}"
          }
        }
        """.trimIndent()

        val config = gson.fromJson(json, SourceJsonConfig::class.java)

        assertEquals("minimal", config.id)
        assertEquals("最小配置源", config.displayName)
        assertNull(config.hasCategoryPages)
        assertNull(config.selectors)
        assertNull(config.options)
        assertNull(config.customScraper)
        assertNotNull(config.paths)
    }

    @Test
    fun `缺少 id 的 json 解析后 id 为 null`() {
        val json = """
        {
          "displayName": "无ID源",
          "baseUrl": "https://no-id.example.com",
          "paths": {
            "relativePathTemplate": "/v/{id}",
            "listPathPattern": "/list?page={page}",
            "detailPathPattern": "/v/{id}",
            "archiveIdRegex": "^/v/(\\d+)${'$'}"
          }
        }
        """.trimIndent()

        val config = gson.fromJson(json, SourceJsonConfig::class.java)
        assertNull(config.id)
    }

    @Test
    fun `customScraper 非空时应优先使用`() {
        val json = """
        {
          "id": "custom",
          "displayName": "自定义源",
          "baseUrl": "https://custom.example.com",
          "customScraper": "com.mimitv.custom.MyCustomScraper"
        }
        """.trimIndent()

        val config = gson.fromJson(json, SourceJsonConfig::class.java)
        assertEquals("com.mimitv.custom.MyCustomScraper", config.customScraper)
    }

    @Test
    fun `selectors 字段全部可选有默认值`() {
        val config = SourceSelectorsJson()

        assertNull(config.listCardSelector)
        assertNull(config.listCardLinkSelector)
        assertNull(config.listCardTitleSelector)
        assertNull(config.listCardCoverSelector)
        assertNull(config.listCardCoverAttr)
        assertNull(config.detailVideoSelector)
    }

    @Test
    fun `options 字段全部可选有默认值`() {
        val config = SourceOptionsJson()

        assertNull(config.defaultVideoType)
        assertNull(config.connectTimeoutMs)
        assertNull(config.userAgent)
    }

    @Test
    fun `示例 source json 可以正确解析`() {
        val json = readTestResource("source_folder/example_source.json")
        val config = gson.fromJson(json, SourceJsonConfig::class.java)

        assertEquals("example", config.id)
        assertEquals("示例源", config.displayName)
        assertEquals("https://example.com", config.baseUrl)
        assertEquals(false, config.hasCategoryPages)
        assertNotNull(config.paths)
        assertNotNull(config.selectors)
        assertNotNull(config.options)
    }
}
