package com.mimitv.data.scraper

import android.content.Context
import com.mimitv.data.model.VideoSource
import com.mimitv.data.source.ContentSource

/**
 * 数据源标准化抓取接口。
 *
 * 新增数据源时，只需要实现本接口并注册到 [ContentScraperHub] 即可接入播放链路：
 * 列表 -> 详情 -> 视频刷新 -> 播放器。
 */
interface SourceScraper {

    /** 当前抓取器对应的数据源。 */
    val source: ContentSource

    /**
     * 初始化抓取器（恢复持久化配置、初始化客户端等）。
     *
     * @param context 任意 Context
     */
    fun init(context: Context)

    /**
     * 当前抓取器正在使用的根地址（不含尾斜杠）。
     */
    fun currentBaseUrl(): String

    /**
     * 抓取列表页。
     *
     * @param page 页码（1 起始）
     * @param categoryPath 分类列表页路径；空串表示「全部」
     * @return 解析结果；失败时返回 null
     */
    suspend fun fetchListPage(page: Int, categoryPath: String = ""): ScrapedPage?

    /**
     * 抓取详情页。
     *
     * @param archiveId 文章 ID
     * @return 详情结果；失败时返回 null
     */
    suspend fun fetchDetail(archiveId: String): ScrapedDetail?

    /**
     * 重新抓取视频地址。
     *
     * @param archiveId 文章 ID
     * @return 最新视频列表；失败或没有视频时返回 null
     */
    suspend fun refreshVideoSources(archiveId: String): List<VideoSource>?

    /**
     * 判断视频地址是否过期。
     *
     * @param videoUrl 视频地址
     * @return true 表示需要重新抓取
     */
    fun isVideoUrlStale(videoUrl: String): Boolean
}
