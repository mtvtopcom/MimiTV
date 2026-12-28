package com.mimitv.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mimitv.data.model.ArticleDetail
import com.mimitv.data.repository.ArticleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 详情页 UI 状态
 */
data class DetailUiState(
    val article: ArticleDetail? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedImageIndex: Int = 0
)

/**
 * 详情页 ViewModel
 * 管理文章详情数据，包括图片和视频
 * 优先从本地缓存读取，缓存未命中才实时爬取
 */
class DetailViewModel(private val repository: ArticleRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    /**
     * 加载文章详情
     * @param archiveId 归档ID
     */
    fun loadDetail(archiveId: String) {
        viewModelScope.launch {
            _uiState.value = DetailUiState(isLoading = true)

            repository.getArticleDetail(archiveId)
                .onSuccess { detail ->
                    _uiState.value = DetailUiState(article = detail)
                }
                .onFailure { e ->
                    _uiState.value = DetailUiState(
                        error = "加载失败: ${e.localizedMessage}"
                    )
                }
        }
    }

    /**
     * 加载文章详情；已持有同一篇文章时直接复用
     * 从播放器返回详情页时不再重复请求，避免整页重建，并保留已选中的图片
     * @param archiveId 归档ID
     */
    fun loadDetailIfNeeded(archiveId: String) {
        if (_uiState.value.article?.archiveId == archiveId) return
        loadDetail(archiveId)
    }

    /** 选择查看的图片索引 */
    fun selectImage(index: Int) {
        _uiState.value = _uiState.value.copy(selectedImageIndex = index)
    }

    /**
     * 刷新全部视频链接（auth_key 过期时调用）
     * 通过爬虫重新抓取详情页获取新的带时效签名的视频地址
     */
    fun refreshVideos() {
        val article = _uiState.value.article ?: return
        viewModelScope.launch {
            repository.refreshVideoSources(article.archiveId)?.let { videos ->
                _uiState.value = _uiState.value.copy(
                    article = article.copy(videos = videos)
                )
            }
        }
    }

    /**
     * 检查并自动刷新过期的视频链接（任一视频过期即整体刷新）
     */
    fun refreshVideoIfStale() {
        val article = _uiState.value.article ?: return
        if (article.videos.any { repository.isVideoUrlStale(it.url) }) {
            refreshVideos()
        }
    }
}
