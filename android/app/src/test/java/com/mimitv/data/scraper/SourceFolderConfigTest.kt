package com.mimitv.data.scraper

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * 校验仓库 `sources/` 下真实的 source.json，使用与 App 相同的加载与抓取代码。
 *
 * 联网校验默认跳过，通过环境变量 [LIVE_SOURCE_ENV] 指定站点文件夹名后执行。
 */
class SourceFolderConfigTest {

    private val sourcesDir = File("../../sources")

    @Test
    fun `全部站点配置都能被加载且 id 不重复`() {
        val scrapers = configFiles().map { file ->
            val scraper = SourceFolderLoader.parseSource(file.parentFile.name, file.readText())
            assertNotNull("配置无效: ${file.path}（检查必填字段、正则、保留 id example）", scraper)
            scraper!!
        }
        val ids = scrapers.map { it.source.id }
        assertEquals("存在重复的源 id: $ids", ids.distinct(), ids)
    }

    @Test
    fun `保留 id 与缺少必填字段的配置会被拒绝`() {
        val template = File(sourcesDir, "_example/source.json").readText()

        assertNotNull(SourceFolderLoader.parseSource("ok", template))
        assertNull(SourceFolderLoader.parseSource("reserved", template.replace("\"mysite\"", "\"example\"")))
        assertNull(SourceFolderLoader.parseSource("missing", template.replace("archiveIdRegex", "unknownField")))
        assertNull(SourceFolderLoader.parseSource("broken", "{ not json"))
    }

    @Test
    fun `联网校验指定站点的列表、翻页、分类与视频`() = runBlocking {
        val folderName = System.getenv(LIVE_SOURCE_ENV).orEmpty()
        assumeTrue("未设置 $LIVE_SOURCE_ENV，跳过联网校验", folderName.isNotBlank())

        val json = File(sourcesDir, "$folderName/source.json").readText()
        val scraper = requireNotNull(SourceFolderLoader.parseSource(folderName, json)) { "配置无效: $folderName" }

        val firstPage = requireNotNull(scraper.fetchListPage(1)) { "列表页请求失败" }
        println("列表页: ${firstPage.articles.size} 条，共 ${firstPage.totalPages} 页，分类 ${firstPage.categories.size} 个")
        firstPage.articles.take(SAMPLE_SIZE).forEach { println("  ${it.archiveId} | ${it.title} | 封面 ${it.coverImage}") }
        assertTrue("列表页没有解析到文章，检查 listCard* 选择器与 archiveIdRegex", firstPage.articles.isNotEmpty())
        assertTrue("所有文章都没有封面，检查 listCardCover*", firstPage.articles.any { it.coverImage.isNotBlank() })

        if (firstPage.totalPages > 1) {
            val secondPage = requireNotNull(scraper.fetchListPage(2)) { "第 2 页请求失败" }
            assertTrue(
                "第 2 页没有新内容，检查 listPathPattern",
                secondPage.articles.any { article -> firstPage.articles.none { it.archiveId == article.archiveId } }
            )
        } else {
            println("提示: 只识别到 1 页，若站点实际有多页，检查 paginationLinkSelector")
        }

        if (scraper.source.hasCategoryPages) {
            assertTrue("没有解析到分类，检查 navigationLinkSelector", firstPage.categories.isNotEmpty())
            val category = firstPage.categories.first()
            val categoryPage = requireNotNull(scraper.fetchListPage(1, category.path)) { "分类页请求失败: ${category.path}" }
            println("分类「${category.name}」: ${categoryPage.articles.size} 条")
            assertTrue("分类页没有解析到文章: ${category.path}", categoryPage.articles.isNotEmpty())
        }

        val videos = firstPage.articles.take(SAMPLE_SIZE).flatMap { article ->
            val detail = scraper.fetchDetail(article.archiveId)
            println("详情 ${article.archiveId}: 视频 ${detail?.videos.orEmpty().map { "${it.type} ${it.url}" }}")
            detail?.videos.orEmpty()
        }
        assertTrue("前 $SAMPLE_SIZE 篇详情都没有解析到视频，检查 detailVideo*", videos.isNotEmpty())
    }

    /** 与打包规则一致：只取一级子文件夹，忽略下划线开头的模板。 */
    private fun configFiles(): List<File> =
        sourcesDir.listFiles().orEmpty()
            .filter { it.isDirectory && !it.name.startsWith("_") }
            .map { File(it, "source.json") }
            .filter { it.isFile }

    private companion object {
        private const val LIVE_SOURCE_ENV = "MIMITV_LIVE_SOURCE"
        private const val SAMPLE_SIZE = 3
    }
}
