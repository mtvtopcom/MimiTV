package com.mimitv.ui.player

import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VideoSource
import com.mimitv.data.repository.ArticleRepository
import com.mimitv.data.repository.FakeCachedArticleDao
import com.mimitv.data.repository.FakeSourceCategoryDao
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/**
 * [PlayerViewModel.refreshVideos] 单元测试
 * 覆盖播放被源站拒绝后刷新视频链接：同步状态、每次打开播放器最多刷新一次、抓取失败不崩溃
 */
class PlayerViewModelTest {

    private companion object {
        const val ARCHIVE_ID = "287079"
    }

    private val freshVideos = listOf(
        VideoSource("https://hls.example.com/a/a.m3u8?auth_key=1-0-0-x", VIDEO_TYPE_HLS),
        VideoSource("https://hls.example.com/b/b.m3u8?auth_key=1-0-0-y", VIDEO_TYPE_HLS)
    )

    @Test
    fun `刷新成功时返回最新的全部视频并同步播放器状态`() = runBlocking {
        val viewModel = newViewModel(RemoteStub { freshVideos })

        val videos = viewModel.refreshVideos(ARCHIVE_ID)

        assertEquals(freshVideos, videos)
        assertEquals(PlayerUiState.Ready(freshVideos), viewModel.uiState.value)
    }

    @Test
    fun `每次打开播放器最多刷新一次，再次刷新直接返回空且不请求源站`() = runBlocking {
        val remote = RemoteStub { freshVideos }
        val viewModel = newViewModel(remote)
        viewModel.refreshVideos(ARCHIVE_ID)

        assertNull(viewModel.refreshVideos(ARCHIVE_ID))
        assertEquals(1, remote.requests.size)
    }

    @Test
    fun `抓取失败时返回空，状态保持不变且不再重试`() = runBlocking {
        val remote = RemoteStub { null }
        val viewModel = newViewModel(remote)

        assertNull(viewModel.refreshVideos(ARCHIVE_ID))
        assertEquals(PlayerUiState.Loading, viewModel.uiState.value)
        assertNull(viewModel.refreshVideos(ARCHIVE_ID))
        assertEquals(1, remote.requests.size)
    }

    @Test
    fun `抓取抛出异常时返回空而不是让播放器崩溃`() = runBlocking {
        val viewModel = newViewModel(RemoteStub { error("网络异常") })

        assertNull(viewModel.refreshVideos(ARCHIVE_ID))
        assertEquals(PlayerUiState.Loading, viewModel.uiState.value)
    }

    private fun newViewModel(remote: RemoteStub) = PlayerViewModel(
        ArticleRepository(
            cachedArticleDao = FakeCachedArticleDao(),
            sourceCategoryDao = FakeSourceCategoryDao(),
            fetchListPage = { _, _ -> null },
            fetchDetail = { null },
            fetchVideoSources = remote::fetchVideoSources
        )
    )

    /**
     * 源站假实现：刷新视频链接时记录请求并返回 [respond] 的结果
     * @param respond 生成源站响应；返回 null 模拟请求失败，抛出异常模拟意外错误
     */
    private class RemoteStub(private val respond: () -> List<VideoSource>?) {
        val requests = CopyOnWriteArrayList<String>()

        suspend fun fetchVideoSources(archiveId: String): List<VideoSource>? {
            requests.add(archiveId)
            return respond()
        }
    }
}
