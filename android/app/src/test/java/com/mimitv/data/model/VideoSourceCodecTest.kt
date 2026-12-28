package com.mimitv.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 视频列表 JSON 编解码单元测试
 * 覆盖多视频往返、空列表、旧版单视频数据兼容和损坏数据容错
 */
class VideoSourceCodecTest {

    private val hlsVideo = VideoSource(url = "https://cdn.example.com/a/index.m3u8?auth_key=1-0-0-x&v=2", type = VIDEO_TYPE_HLS)
    private val mp4Video = VideoSource(url = "https://cdn.example.com/b.mp4", type = VIDEO_TYPE_MP4)

    @Test
    fun `多个视频编码后再解码保持内容和顺序不变`() {
        val videos = listOf(hlsVideo, mp4Video, hlsVideo.copy(url = "https://cdn.example.com/c/index.m3u8"))

        val decoded = VideoSourceCodec.decode(VideoSourceCodec.encode(videos))

        assertEquals(videos, decoded)
    }

    @Test
    fun `空列表编码为空数组且可解码回空列表`() {
        assertEquals("[]", VideoSourceCodec.encode(emptyList()))
        assertTrue(VideoSourceCodec.decode("[]").isEmpty())
    }

    @Test
    fun `编码结果是包含 url 和 type 的 JSON 数组`() {
        assertEquals(
            """[{"url":"https://cdn.example.com/b.mp4","type":"mp4"}]""",
            VideoSourceCodec.encode(listOf(mp4Video))
        )
    }

    @Test
    fun `videos 列为空时用旧版单视频列组成一个视频`() {
        val decoded = VideoSourceCodec.decode(json = "", legacyUrl = mp4Video.url, legacyType = VIDEO_TYPE_MP4)

        assertEquals(listOf(mp4Video), decoded)
    }

    @Test
    fun `旧版视频类型为空时按 hls 处理`() {
        val decoded = VideoSourceCodec.decode(json = "", legacyUrl = hlsVideo.url, legacyType = "")

        assertEquals(listOf(hlsVideo), decoded)
    }

    @Test
    fun `videos 列和旧版视频列都为空时没有视频`() {
        assertTrue(VideoSourceCodec.decode(json = "").isEmpty())
        assertTrue(VideoSourceCodec.decode(json = "  ", legacyUrl = "  ").isEmpty())
    }

    @Test
    fun `videos 列有内容时忽略旧版单视频列`() {
        val decoded = VideoSourceCodec.decode(
            json = VideoSourceCodec.encode(listOf(hlsVideo, mp4Video)),
            legacyUrl = "https://legacy.example.com/old.m3u8",
            legacyType = VIDEO_TYPE_HLS
        )

        assertEquals(listOf(hlsVideo, mp4Video), decoded)
    }

    @Test
    fun `解码时跳过没有地址的元素并为缺失的类型补 hls`() {
        val json = """[{"url":"","type":"mp4"},{"type":"hls"},{"url":"https://cdn.example.com/x.m3u8"}]"""

        val decoded = VideoSourceCodec.decode(json)

        assertEquals(listOf(VideoSource("https://cdn.example.com/x.m3u8", VIDEO_TYPE_HLS)), decoded)
    }

    @Test
    fun `数据损坏时返回空列表而不是抛出异常`() {
        assertTrue(VideoSourceCodec.decode("not json").isEmpty())
        assertTrue(VideoSourceCodec.decode("""{"url":"https://cdn.example.com/x.m3u8"}""").isEmpty())
        assertTrue(VideoSourceCodec.decode("[1,2,3]").isEmpty())
    }
}
