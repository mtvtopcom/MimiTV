package com.mimitv.ui.home

import com.mimitv.data.model.ArticleListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [mergeFetchedWithHistory] 单元测试
 * 覆盖“先展示本地历史数据，源站最新数据抓取完成后合并刷新”的列表合并规则
 */
class HomeArticleMergeTest {

    /** 构造只关心 archiveId 的测试列表项 */
    private fun item(archiveId: String, title: String = "标题$archiveId") = ArticleListItem(
        id = 0,
        archiveId = archiveId,
        title = title,
        coverImage = "",
        author = "",
        publishDate = "",
        categories = "",
        hasVideo = false
    )

    private fun ids(items: List<ArticleListItem>): List<String> = items.map { it.archiveId }

    @Test
    fun `已抓取页排在前面，历史数据中未出现的文章接在后面`() {
        val fetched = listOf(listOf(item("5"), item("4")))
        val history = listOf(item("4"), item("3"), item("2"))

        val merged = mergeFetchedWithHistory(fetched, history)

        assertEquals(listOf("5", "4", "3", "2"), ids(merged))
    }

    @Test
    fun `多页抓取结果按页码顺序排列`() {
        val fetched = listOf(
            listOf(item("9"), item("8")),
            listOf(item("7"), item("6"))
        )

        val merged = mergeFetchedWithHistory(fetched, emptyList())

        assertEquals(listOf("9", "8", "7", "6"), ids(merged))
    }

    @Test
    fun `同一文章重复出现时保留首次出现的位置，列表项key保持唯一`() {
        val fetched = listOf(
            listOf(item("9"), item("8")),
            listOf(item("8"), item("7"))
        )
        val history = listOf(item("7"), item("6"), item("9"))

        val merged = mergeFetchedWithHistory(fetched, history)

        assertEquals(listOf("9", "8", "7", "6"), ids(merged))
    }

    @Test
    fun `重复文章以源站抓取的最新数据为准`() {
        val fetched = listOf(listOf(item("1", title = "新标题")))
        val history = listOf(item("1", title = "旧标题"))

        val merged = mergeFetchedWithHistory(fetched, history)

        assertEquals(1, merged.size)
        assertEquals("新标题", merged.first().title)
    }

    @Test
    fun `尚未抓取源站数据时直接展示历史数据`() {
        val history = listOf(item("3"), item("2"), item("1"))

        val merged = mergeFetchedWithHistory(emptyList(), history)

        assertEquals(listOf("3", "2", "1"), ids(merged))
    }

    @Test
    fun `抓取数据和历史数据都为空时返回空列表`() {
        assertTrue(mergeFetchedWithHistory(emptyList(), emptyList()).isEmpty())
        assertTrue(mergeFetchedWithHistory(listOf(emptyList()), emptyList()).isEmpty())
    }
}
