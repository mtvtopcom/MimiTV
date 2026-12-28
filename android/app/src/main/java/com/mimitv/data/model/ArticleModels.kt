package com.mimitv.data.model

import com.google.gson.annotations.SerializedName

/**
 * 文章列表项模型
 * 对应后端 API 的 ArticleListItem
 */
data class ArticleListItem(
    val id: Int,
    @SerializedName("archive_id") val archiveId: String,
    val title: String,
    @SerializedName("cover_image") val coverImage: String,
    val author: String,
    @SerializedName("publish_date") val publishDate: String,
    val categories: String,
    @SerializedName("has_video") val hasVideo: Boolean
)

/** 视频类型：HLS（m3u8）流媒体 */
const val VIDEO_TYPE_HLS = "hls"

/** 视频类型：MP4 直链 */
const val VIDEO_TYPE_MP4 = "mp4"

/**
 * 单个视频源
 * @property url 播放地址
 * @property type 视频类型，[VIDEO_TYPE_HLS] 或 [VIDEO_TYPE_MP4]
 */
data class VideoSource(
    val url: String,
    val type: String
)

/**
 * 文章详情模型
 * 包含图片列表和全部视频（一篇文章可有多个视频，按页面出现顺序排列）
 */
data class ArticleDetail(
    val id: Int,
    @SerializedName("archive_id") val archiveId: String,
    val title: String,
    @SerializedName("cover_image") val coverImage: String,
    val author: String,
    @SerializedName("publish_date") val publishDate: String,
    val categories: String,
    val description: String,
    val images: List<String>,
    val videos: List<VideoSource>
)

/**
 * 分页响应模型
 */
data class PaginatedResponse(
    val total: Int,
    val page: Int,
    @SerializedName("page_size") val pageSize: Int,
    @SerializedName("total_pages") val totalPages: Int,
    val items: List<ArticleListItem>
)

/**
 * 分类列表响应
 */
data class CategoriesResponse(
    val categories: List<String>
)
