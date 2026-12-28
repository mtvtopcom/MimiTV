package com.mimitv.ui.player

import com.mimitv.data.model.ArticleDetail
import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import com.mimitv.data.model.VideoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 播放器 UI 状态转换单元测试
 * 覆盖多视频就绪、无视频提示和读取失败提示
 */
class PlayerUiStateTest {

    private fun detail(videos: List<VideoSource>) = ArticleDetail(
        id = 0,
        archiveId = "1",
        title = "t",
        coverImage = "",
        author = "",
        publishDate = "",
        categories = "",
        description = "",
        images = emptyList(),
        videos = videos
    )

    @Test
    fun `文章有多个视频时就绪并保留全部视频和顺序`() {
        val videos = listOf(
            VideoSource("https://cdn.example.com/1.m3u8", VIDEO_TYPE_HLS),
            VideoSource("https://cdn.example.com/2.mp4", VIDEO_TYPE_MP4),
            VideoSource("https://cdn.example.com/3.m3u8", VIDEO_TYPE_HLS)
        )

        val state = resolvePlayerUiState(Result.success(detail(videos)))

        assertEquals(PlayerUiState.Ready(videos), state)
    }

    @Test
    fun `文章没有视频时提示没有可播放的视频`() {
        val state = resolvePlayerUiState(Result.success(detail(emptyList())))

        assertEquals(PlayerUiState.Error(NO_VIDEO_MESSAGE), state)
    }

    @Test
    fun `读取详情失败时提示失败原因`() {
        val state = resolvePlayerUiState(Result.failure(IllegalStateException("网络不可用")))

        assertTrue(state is PlayerUiState.Error)
        assertEquals("视频加载失败: 网络不可用", (state as PlayerUiState.Error).message)
    }
}
