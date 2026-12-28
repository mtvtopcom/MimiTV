package com.mimitv.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * 文章本地缓存实体
 *
 * 以 (source, relative_path) 联合主键去重，各内容源数据互相隔离
 */
@Entity(
    tableName = "cached_articles",
    primaryKeys = ["source", "relative_path"]
)
data class CachedArticleEntity(
    /** 内容源标识（如 example） */
    @ColumnInfo(name = "source")
    val source: String,

    /** 相对路径，如 /demo/abc123 */
    @ColumnInfo(name = "relative_path")
    val relativePath: String,

    /** 文章标题 */
    @ColumnInfo(name = "title")
    val title: String = "",

    /** 封面图链接 */
    @ColumnInfo(name = "cover_image")
    val coverImage: String = "",

    /** 作者 */
    @ColumnInfo(name = "author")
    val author: String = "",

    /** 发布日期（如 2026-12-06） */
    @ColumnInfo(name = "publish_date")
    val publishDate: String = "",

    /** 二级分类 */
    @ColumnInfo(name = "category")
    val category: String,

    /** 文章描述文本 */
    @ColumnInfo(name = "description")
    val description: String,

    /** 图片链接列表，以 JSON 数组字符串存储 */
    @ColumnInfo(name = "images")
    val images: String,

    /** 第一个视频的链接（列表页据此判断是否有视频；完整视频列表见 [videos]） */
    @ColumnInfo(name = "video_url")
    val videoUrl: String,

    /** 第一个视频的类型（hls / mp4） */
    @ColumnInfo(name = "video_type")
    val videoType: String,

    /**
     * 全部视频，以 JSON 数组字符串存储（如 [{"url":"...","type":"hls"}]）
     * 空字符串表示旧版本保存的数据（只有第一个视频），需要重新抓取详情页补全
     */
    @ColumnInfo(name = "videos")
    val videos: String = "",

    /** 缓存时间戳（毫秒） */
    @ColumnInfo(name = "cached_at")
    val cachedAt: Long = System.currentTimeMillis()
)
