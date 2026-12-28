package com.mimitv.data.scraper

import android.content.Context
import com.mimitv.data.model.VideoSource
import com.mimitv.data.source.ContentSource
import com.mimitv.data.source.SourcePreferences

/**
 * 内容抓取路由中心。
 *
 * 对外提供统一抓取入口，对内通过 [SourceScraper] 注册表分发到具体站点实现。
 */
object ContentScraperHub {

    @Volatile
    private var currentSource: ContentSource = ContentSource.EXAMPLE

    private var sourcePreferences: SourcePreferences? = null

    @Volatile
    private var scrapersById: Map<String, SourceScraper> = emptyMap()

    /**
     * 初始化：读取上次选择的内容源，并初始化所有已注册抓取器
     * 需在 Application.onCreate 中调用
     * @param context 任意 Context
     */
    fun init(context: Context) {
        BuiltInSourceScrapers.initFolderSources(context)
        reloadScrapers()
        val prefs = SourcePreferences(context)
        sourcePreferences = prefs
        val savedSource = prefs.getCurrentSource()
        currentSource = scraperOfId(savedSource.id)?.source ?: ContentSource.EXAMPLE
        scrapersById.values.forEach { scraper -> scraper.init(context) }
    }

    /** 当前内容源 */
    fun currentSource(): ContentSource = currentSource

    /** 当前可选内容源 */
    fun availableSources(): List<ContentSource> {
        ensureScrapersLoaded()
        return scrapersById.values.map { it.source }.ifEmpty { listOf(ContentSource.EXAMPLE) }
    }

    /**
     * 切换内容源并持久化
     * @param source 目标源
     */
    fun setSource(source: ContentSource) {
        ensureScrapersLoaded()
        if (source == currentSource) return
        require(scraperOfId(source.id) != null) { "未注册的数据源: ${source.id}" }
        currentSource = source
        sourcePreferences?.setCurrentSource(source)
    }

    /** 当前源站根地址（不含尾斜杠） */
    fun currentBaseUrl(): String = scraperOf().currentBaseUrl()

    /**
     * 抓取当前源列表页
     * @param page 页码（1 起始）
     * @param categoryPath 二级分类列表页的站内路径；空串表示「全部」。仅 [ContentSource.hasCategoryPages] 的源使用
     */
    suspend fun fetchListPage(page: Int, categoryPath: String = ""): ScrapedPage? =
        scraperOf().fetchListPage(page = page, categoryPath = categoryPath)?.let { scraped ->
            SourceScraperContract.normalizePage(currentSource, currentBaseUrl(), scraped)
        }

    /**
     * 抓取当前源详情页
     * @param archiveId 文章 ID
     */
    suspend fun fetchDetail(archiveId: String): ScrapedDetail? =
        scraperOf().fetchDetail(archiveId)?.let(SourceScraperContract::normalizeDetail)

    /**
     * 刷新当前源视频地址
     * @param archiveId 文章 ID
     */
    suspend fun refreshVideoSources(archiveId: String): List<VideoSource>? =
        scraperOf().refreshVideoSources(archiveId)
            ?.let(SourceScraperContract::normalizeVideos)
            ?.takeIf { it.isNotEmpty() }

    /**
     * 判断视频地址是否过期（按当前源规则）
     * @param videoUrl 视频地址
     */
    fun isVideoUrlStale(videoUrl: String): Boolean = scraperOf().isVideoUrlStale(videoUrl)

    private fun scraperOf(source: ContentSource = currentSource): SourceScraper =
        scraperOfId(source.id) ?: error("未注册的数据源: ${source.id}")

    private fun scraperOfId(sourceId: String): SourceScraper? {
        ensureScrapersLoaded()
        return scrapersById[sourceId]
    }

    private fun ensureScrapersLoaded() {
        if (scrapersById.isEmpty()) {
            reloadScrapers()
        }
    }

    private fun reloadScrapers() {
        val allScrapers = BuiltInSourceScrapers.all()
        val customSources = allScrapers.map { it.source }.filter { it.id != ContentSource.EXAMPLE.id }
        ContentSource.registerCustomSources(customSources)
        scrapersById = allScrapers.associateBy { it.source.id }
    }
}
