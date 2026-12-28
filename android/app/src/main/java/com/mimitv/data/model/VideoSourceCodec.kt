package com.mimitv.data.model

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * 视频列表与数据库文本列之间的 JSON 编解码
 * 数据库 `videos` 列保存形如 `[{"url":"...","type":"hls"}]` 的 JSON 数组
 */
object VideoSourceCodec {

    private const val KEY_URL = "url"
    private const val KEY_TYPE = "type"

    /**
     * 将视频列表编码为 JSON 文本
     * @param videos 视频列表
     * @return JSON 数组文本，空列表编码为 `[]`
     */
    fun encode(videos: List<VideoSource>): String {
        val array = JsonArray()
        videos.forEach { video ->
            array.add(
                JsonObject().apply {
                    addProperty(KEY_URL, video.url)
                    addProperty(KEY_TYPE, video.type)
                }
            )
        }
        return array.toString()
    }

    /**
     * 将 JSON 文本解码为视频列表，兼容旧版本只保存单个视频的数据
     *
     * - [json] 非空：按 JSON 数组解码，跳过没有地址的元素，格式损坏时返回空列表
     * - [json] 为空（旧版本数据，尚未抓取多视频）：用旧版单视频列的值组成只含一个视频的列表
     *
     * @param json `videos` 列的值
     * @param legacyUrl 旧版 `video_url` 列的值
     * @param legacyType 旧版 `video_type` 列的值
     * @return 视频列表
     */
    fun decode(json: String, legacyUrl: String = "", legacyType: String = ""): List<VideoSource> {
        if (json.isBlank()) {
            if (legacyUrl.isBlank()) return emptyList()
            return listOf(VideoSource(url = legacyUrl, type = legacyType.ifBlank { VIDEO_TYPE_HLS }))
        }
        return try {
            JsonParser.parseString(json).asJsonArray.mapNotNull { element ->
                val video = element.asJsonObject
                val url = video.get(KEY_URL)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                if (url.isBlank()) return@mapNotNull null
                val type = video.get(KEY_TYPE)?.takeIf { it.isJsonPrimitive }?.asString
                VideoSource(url = url, type = type?.takeIf { it.isNotBlank() } ?: VIDEO_TYPE_HLS)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
