package com.mimitv.data.source

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ContentSource 路径与解析单元测试
 */
class ContentSourceTest {

    @Test
    fun `fromId 未知值回退到示例源`() {
        assertEquals(ContentSource.EXAMPLE, ContentSource.fromId(null))
        assertEquals(ContentSource.EXAMPLE, ContentSource.fromId("unknown"))
        assertEquals(ContentSource.EXAMPLE, ContentSource.fromId("example"))
    }

    @Test
    fun `relativePath 与 detailUrl 按源生成`() {
        assertEquals("/demo/286700", ContentSource.EXAMPLE.relativePath("286700"))
        assertEquals(
            "https://example.com/demo/286700",
            ContentSource.EXAMPLE.detailUrl("https://example.com", "286700")
        )
    }

    @Test
    fun `注册私有源后可被解析并出现在可选列表`() {
        val privateSource = ContentSource.create(
            id = "private_demo",
            displayName = "私有源演示",
            hasCategoryPages = true,
            relativePathTemplate = "/video/{id}",
            detailPathTemplate = "/video/{id}"
        )
        ContentSource.registerCustomSources(listOf(privateSource))

        try {
            assertEquals(privateSource, ContentSource.fromId("private_demo"))
            assertEquals("/video/abc001", privateSource.relativePath("abc001"))
            assertEquals(
                "https://private.example.com/video/abc001",
                privateSource.detailUrl("https://private.example.com", "abc001")
            )
            assertEquals(
                listOf(ContentSource.EXAMPLE, privateSource),
                ContentSource.availableSources()
            )
        } finally {
            ContentSource.registerCustomSources(emptyList())
        }
    }
}
