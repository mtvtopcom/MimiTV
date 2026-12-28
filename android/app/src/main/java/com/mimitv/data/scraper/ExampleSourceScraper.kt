package com.mimitv.data.scraper

import android.content.Context
import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import com.mimitv.data.model.VideoSource
import com.mimitv.data.source.ContentSource

/**
 * 示例数据源抓取器（公开仓库默认源）。
 *
 * 不依赖任何私有站点规则，输出固定演示数据，便于开源仓库直接运行与二次开发。
 */
internal object ExampleSourceScraper : SourceScraper {

    override val source: ContentSource = ContentSource.EXAMPLE

    private const val BASE_URL = "https://example.com"
    private const val PAGE_SIZE = 6

    private val demoArticles: List<ScrapedArticle> = listOf(
        ScrapedArticle(
            archiveId = "demo001",
            title = "示例视频 01 - HLS 单视频",
            url = "$BASE_URL/demo/demo001",
            coverImage = "https://picsum.photos/id/1011/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,风景"
        ),
        ScrapedArticle(
            archiveId = "demo002",
            title = "示例视频 02 - MP4 单视频",
            url = "$BASE_URL/demo/demo002",
            coverImage = "https://picsum.photos/id/1025/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,动物"
        ),
        ScrapedArticle(
            archiveId = "demo003",
            title = "示例视频 03 - 多视频切换",
            url = "$BASE_URL/demo/demo003",
            coverImage = "https://picsum.photos/id/1043/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,多视频"
        ),
        ScrapedArticle(
            archiveId = "demo004",
            title = "示例视频 04 - 仅图文详情",
            url = "$BASE_URL/demo/demo004",
            coverImage = "https://picsum.photos/id/1062/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,图文"
        ),
        ScrapedArticle(
            archiveId = "demo005",
            title = "示例视频 05 - HLS + MP4 混合",
            url = "$BASE_URL/demo/demo005",
            coverImage = "https://picsum.photos/id/1074/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,混合"
        ),
        ScrapedArticle(
            archiveId = "demo006",
            title = "示例视频 06 - 列表分页样例",
            url = "$BASE_URL/demo/demo006",
            coverImage = "https://picsum.photos/id/1084/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,分页"
        ),
        ScrapedArticle(
            archiveId = "demo007",
            title = "示例视频 07 - 第二页数据",
            url = "$BASE_URL/demo/demo007",
            coverImage = "https://picsum.photos/id/1080/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,分页"
        ),
        ScrapedArticle(
            archiveId = "demo008",
            title = "示例视频 08 - 第二页数据",
            url = "$BASE_URL/demo/demo008",
            coverImage = "https://picsum.photos/id/1069/1280/720",
            author = "MimiTV",
            publishDate = "2026-12-28",
            categories = "示例,分页"
        )
    )

    private val detailById: Map<String, ScrapedDetail> = mapOf(
        "demo001" to ScrapedDetail(
            images = listOf(
                "https://picsum.photos/id/1011/1600/900",
                "https://picsum.photos/id/1012/1600/900"
            ),
            videos = listOf(
                VideoSource(
                    url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    type = VIDEO_TYPE_HLS
                )
            ),
            description = "示例源：HLS 单视频播放样例。",
            categories = "示例,风景"
        ),
        "demo002" to ScrapedDetail(
            images = listOf(
                "https://picsum.photos/id/1025/1600/900",
                "https://picsum.photos/id/1035/1600/900"
            ),
            videos = listOf(
                VideoSource(
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                    type = VIDEO_TYPE_MP4
                )
            ),
            description = "示例源：MP4 单视频播放样例。",
            categories = "示例,动物"
        ),
        "demo003" to ScrapedDetail(
            images = listOf(
                "https://picsum.photos/id/1043/1600/900"
            ),
            videos = listOf(
                VideoSource(
                    url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    type = VIDEO_TYPE_HLS
                ),
                VideoSource(
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                    type = VIDEO_TYPE_MP4
                )
            ),
            description = "示例源：多视频切换样例（控制条上一个/下一个）。",
            categories = "示例,多视频"
        ),
        "demo004" to ScrapedDetail(
            images = listOf(
                "https://picsum.photos/id/1062/1600/900",
                "https://picsum.photos/id/1063/1600/900"
            ),
            videos = emptyList(),
            description = "示例源：仅图文详情样例（无可播视频）。",
            categories = "示例,图文"
        ),
        "demo005" to ScrapedDetail(
            images = listOf(
                "https://picsum.photos/id/1074/1600/900"
            ),
            videos = listOf(
                VideoSource(
                    url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    type = VIDEO_TYPE_HLS
                ),
                VideoSource(
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                    type = VIDEO_TYPE_MP4
                )
            ),
            description = "示例源：HLS 与 MP4 混合视频样例。",
            categories = "示例,混合"
        ),
        "demo006" to ScrapedDetail(
            images = listOf(
                "https://picsum.photos/id/1084/1600/900"
            ),
            videos = listOf(
                VideoSource(
                    url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    type = VIDEO_TYPE_HLS
                )
            ),
            description = "示例源：第一页末尾分页样例。",
            categories = "示例,分页"
        ),
        "demo007" to ScrapedDetail(
            images = listOf("https://picsum.photos/id/1080/1600/900"),
            videos = listOf(
                VideoSource(
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    type = VIDEO_TYPE_MP4
                )
            ),
            description = "示例源：第二页数据样例 1。",
            categories = "示例,分页"
        ),
        "demo008" to ScrapedDetail(
            images = listOf("https://picsum.photos/id/1069/1600/900"),
            videos = listOf(
                VideoSource(
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                    type = VIDEO_TYPE_MP4
                )
            ),
            description = "示例源：第二页数据样例 2。",
            categories = "示例,分页"
        )
    )

    override fun init(context: Context) = Unit

    override fun currentBaseUrl(): String = BASE_URL

    override suspend fun fetchListPage(page: Int, categoryPath: String): ScrapedPage? {
        val currentPage = page.coerceAtLeast(1)
        val start = (currentPage - 1) * PAGE_SIZE
        if (start >= demoArticles.size) return null
        val endExclusive = (start + PAGE_SIZE).coerceAtMost(demoArticles.size)
        val totalPages = (demoArticles.size + PAGE_SIZE - 1) / PAGE_SIZE
        return ScrapedPage(
            totalPages = totalPages,
            page = currentPage,
            articles = demoArticles.subList(start, endExclusive),
            categories = emptyList()
        )
    }

    override suspend fun fetchDetail(archiveId: String): ScrapedDetail? =
        detailById[archiveId.trim()]

    override suspend fun refreshVideoSources(archiveId: String): List<VideoSource>? =
        detailById[archiveId.trim()]?.videos?.takeIf { it.isNotEmpty() }

    override fun isVideoUrlStale(videoUrl: String): Boolean = false
}
