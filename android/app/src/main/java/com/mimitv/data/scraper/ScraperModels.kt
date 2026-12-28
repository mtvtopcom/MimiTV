package com.mimitv.data.scraper

import com.mimitv.data.model.ArticleListItem
import com.mimitv.data.model.VideoSource

/**
 * 爬虫解析出的列表页文章基础信息（标准化接口字段）。
 *
 * 约束：
 * - [archiveId] 不能为空，且在同一页内唯一
 * - [title] 不能为空
 * - [url] 必须是可请求的详情页完整地址；为空时由契约层补全
 * - [categories] 多分类时用逗号分隔
 */
data class ScrapedArticle(
    val archiveId: String,
    val title: String,
    val url: String,
    val coverImage: String,
    val author: String,
    val publishDate: String,
    val categories: String = ""
) {
    /**
     * 转换为 App 通用的 ArticleListItem
     * @param seqId 序列号（用于列表排序）
     */
    fun toListItem(seqId: Int): ArticleListItem = ArticleListItem(
        id = seqId,
        archiveId = archiveId,
        title = title,
        coverImage = coverImage,
        author = author,
        publishDate = publishDate,
        categories = categories,
        hasVideo = true
    )
}

/**
 * 爬虫解析出的详情页完整数据（标准化接口字段）。
 *
 * 约束：
 * - [videos] 中每个视频都必须有可请求 URL 与类型（hls/mp4）
 * - [images] 建议放完整的 http(s) 地址
 * - [description]/[categories] 允许为空串，但不能为 null
 *
 * @property videos 详情页中的全部视频（按页面出现顺序，没有视频时为空）
 */
data class ScrapedDetail(
    val images: List<String>,
    val videos: List<VideoSource>,
    val description: String,
    val categories: String
)

/**
 * 源站导航里的二级分类（标准化接口字段）。
 *
 * 约束：
 * - [name] 分类展示名（不可为空）
 * - [path] 站内路径（建议以 `/` 开头）
 *
 * @property name 分类名称（如「日本无码」）
 * @property path 分类列表页的站内路径（如 /cat/270）
 */
data class ScrapedCategory(
    val name: String,
    val path: String
)

/**
 * 爬虫分页结果（标准化接口字段）。
 *
 * 约束：
 * - [page] 从 1 开始
 * - [totalPages] 不小于 [page]
 * - [articles] 仅包含当前页的文章，按页面顺序
 *
 * @property categories 页面导航里解析出的二级分类（按站点顺序）；站点没有分类导航或页面不含导航时为空
 */
data class ScrapedPage(
    val totalPages: Int,
    val page: Int,
    val articles: List<ScrapedArticle>,
    val categories: List<ScrapedCategory> = emptyList()
)
