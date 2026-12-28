package com.mimitv.ui.player

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mimitv.data.model.ArticleDetail
import com.mimitv.data.model.VideoSource
import com.mimitv.data.repository.ArticleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "PlayerViewModel"

/** 文章中没有可播放视频时的提示 */
internal const val NO_VIDEO_MESSAGE = "该内容没有可播放的视频"

/**
 * 播放器 UI 状态
 */
sealed interface PlayerUiState {
    /** 正在读取文章的视频列表 */
    data object Loading : PlayerUiState

    /** 视频列表就绪，[videos] 至少有一个视频 */
    data class Ready(val videos: List<VideoSource>) : PlayerUiState

    /** 读取失败或文章没有视频 */
    data class Error(val message: String) : PlayerUiState
}

/**
 * 将文章详情读取结果转换为播放器 UI 状态
 * @param result 仓库返回的文章详情
 * @return 有视频为 [PlayerUiState.Ready]，无视频或读取失败为 [PlayerUiState.Error]
 */
internal fun resolvePlayerUiState(result: Result<ArticleDetail>): PlayerUiState {
    val detail = result.getOrElse { error ->
        return PlayerUiState.Error("视频加载失败: ${error.localizedMessage}")
    }
    return if (detail.videos.isEmpty()) {
        PlayerUiState.Error(NO_VIDEO_MESSAGE)
    } else {
        PlayerUiState.Ready(detail.videos)
    }
}

/**
 * 播放器 ViewModel
 * 按文章归档ID读取该文章的全部视频（优先本地缓存，缓存里的视频链接已过期则先重新抓取），供播放器在多个视频间切换
 */
class PlayerViewModel(private val repository: ArticleRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<PlayerUiState>(PlayerUiState.Loading)
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    /** 已发起加载的文章ID，避免重组时重复请求 */
    private var loadedArchiveId: String? = null

    /** 本次打开播放器是否已刷新过视频链接，避免链接反复被拒绝时无限刷新 */
    private var hasRefreshedVideos = false

    /**
     * 加载文章的视频列表；同一篇文章只加载一次
     * @param archiveId 文章归档ID
     */
    fun load(archiveId: String) {
        if (loadedArchiveId == archiveId) return
        loadedArchiveId = archiveId
        viewModelScope.launch {
            _uiState.value = PlayerUiState.Loading
            _uiState.value = resolvePlayerUiState(
                repository.getArticleDetail(archiveId, refreshStaleVideos = true)
            )
        }
    }

    /**
     * 播放被源站拒绝（视频链接过期）后重新抓取文章的视频链接，并同步更新当前状态；每次打开播放器最多刷新一次
     * @param archiveId 文章归档ID
     * @return 最新的全部视频；已刷新过、抓取失败或页面没有视频时返回 null
     */
    suspend fun refreshVideos(archiveId: String): List<VideoSource>? {
        if (hasRefreshedVideos) return null
        hasRefreshedVideos = true
        val freshVideos = try {
            repository.refreshVideoSources(archiveId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "刷新视频链接失败: $archiveId", e)
            null
        } ?: return null
        _uiState.value = PlayerUiState.Ready(freshVideos)
        return freshVideos
    }
}
